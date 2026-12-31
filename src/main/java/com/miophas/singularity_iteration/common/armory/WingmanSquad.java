// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Ally;
import com.miophas.singularity_iteration.common.armory.mind.Budget;
import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Errand;
import com.miophas.singularity_iteration.common.armory.mind.Evade;
import com.miophas.singularity_iteration.common.armory.mind.Job;
import com.miophas.singularity_iteration.common.armory.mind.Owner;
import com.miophas.singularity_iteration.common.armory.mind.Screen;
import com.miophas.singularity_iteration.common.armory.mind.Shape;
import com.miophas.singularity_iteration.common.armory.mind.SquadMind;
import com.miophas.singularity_iteration.common.armory.mind.Tactics;
import com.miophas.singularity_iteration.common.armory.mind.V3;
import com.miophas.singularity_iteration.common.armory.mind.Watch;
import com.miophas.singularity_iteration.common.armory.mind.Wearer;
import com.miophas.singularity_iteration.common.armory.mind.Wing;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * 0.1.11.445: where the common mind of an owner's squad ({@link SquadMind}) meets the world. Once a tick for all of them it tells the
 * mind who is out, what they see and what flies at the owner; each Wingman then does its share ({@link WingmanWork}). Nothing is
 * decided here.
 */
final class WingmanSquad {
    private static final Logger LOGGER = LogUtils.getLogger();
    /**
     * What the lookout of all squads of a server may cost in one tick, and what their looks aside in flight may (a line of sight or
     * one body moved through the blocks counts 1): with too many Wingmen out each of them looks more seldom, and the tick stays as
     * long as it was. They are apart, so that many who fly do not blind the others.
     */
    static final Budget LOOKOUT = new Budget(150), BUDGET = new Budget(450);
    /** Blocks a Wingman sees, one with a scanner, and the owner. */
    private static final double SEES = 32, SEES_FAR = 40;
    /** After this many ticks without a thought what the squad knew is of no use any more. */
    private static final int STALE = 200;
    /** Blocks round the owner in which shots are looked for, and round a Wingman farther off than that. */
    private static final double SHOTS_NEAR = 20, SHOTS_THERE = 10;

    private static final Map<UUID, WingmanSquad> SQUADS = ServerState.byPlayer();

    SquadMind mind = new SquadMind();
    private Watch watch = new Watch();
    /** 0.1.11.450: how the formation moves, and what the squad knows of its owner's suit. */
    private Wing wing = new Wing();
    final WingmanWearer wearer = new WingmanWearer();
    @Nullable private ResourceKey<Level> dimension;
    private long at = Long.MIN_VALUE / 2, shotsAt = Long.MIN_VALUE / 2;
    private final List<WingmanEntity> here = new ArrayList<>();
    @Nullable private LivingEntity call, attacker;
    private boolean tunnel, shaft, open;

    private final List<Projectile> shots = new ArrayList<>();
    private final List<Evade.Shot> flying = new ArrayList<>();
    private final Map<Integer, Evade.Hit> atOwner = new HashMap<>();
    private Map<Integer, Integer> dealt = Map.of();
    private final Map<Integer, Reach> reaches = new HashMap<>();
    private long searchedAt = Long.MIN_VALUE / 2;

    /** Whether a body gets to a creature nobody sees, and until when that is taken for true. */
    private record Reach(boolean apart, long until) { }

    static WingmanSquad of(ServerPlayer player) { return SQUADS.computeIfAbsent(player.getUUID(), u -> new WingmanSquad()); }

    /** The squad of {@code w} as it is, or null (its owner is gone, or it has never thought). */
    @Nullable static WingmanSquad of(WingmanEntity w) { return w.owner() == null ? null : SQUADS.get(w.owner()); }

    Ally ally(WingmanEntity w) { return mind.ally(w.getId()); }
    /** The mob the owner calls, or null. */
    @Nullable LivingEntity call() { return call; }
    /** The owner is in a passage too narrow and low to fly beside them. */
    boolean tunnel() { return tunnel; }
    /** 0.1.11.450: walls on all four sides of the owner: a tunnel that stands on its end. */
    boolean shaft() { return shaft; }
    /** The place of number {@code i} by the owner, under the open sky, for {@code w}, who may be none of those that follow. */
    Vec3 seat(WingmanEntity w, ServerPlayer player, int i) {
        fly(w, player, 1, Shape.MOST);
        return WingmanGround.vec(wing.place(i));
    }

    /** How that place moves ({@link Wing#pace}): round a bend not as the owner does. */
    Vec3 pace(int i) { return WingmanGround.vec(wing.pace(i)); }

    /** One tick of the formation, the first time in it that anybody needs it. */
    private void fly(WingmanEntity w, ServerPlayer player, int many, int all) {
        if (flown == at) return;
        flown = at;
        WingmanEntity by = lead == null ? w : lead;
        wing.step(by.formation.moves(player), wearer.last(), many, all, by.helm.land);
    }

    /**
     * Who the squad knows from what its owner does: the one that has been with them longest. Not one that is loaded and stands still
     * because it is out of reach of the game: what it saw last would hold for all.
     */
    @Nullable private WingmanEntity lead;

    private void lead() {
        lead = null;
        for (WingmanEntity w : here) if (at - w.helm.lastTickedAt <= 1 && (lead == null || w.tickCount > lead.tickCount)) lead = w;
        if (lead == null && !here.isEmpty()) lead = here.get(0);
    }

    private long flown = Long.MIN_VALUE / 2;
    List<Evade.Shot> flying() { return flying; }
    /** Somebody of the squad stops the shot {@code id}. */
    boolean dealt(int id) { return dealt.containsKey(id); }
    long now() { return at; }

    /** How the squad carries itself, for its owner's display ({@link WingmanCommandPackets.Squad}). */
    byte posture(long time) {
        if (here.isEmpty() || time - at > 40) return -1;
        for (Contact c : mind.picture.all()) if (!c.sight().is(Contact.Sight.CALM) && !c.sight().is(Contact.Sight.APART)) return (byte) mind.nerve.posture().ordinal();
        return WingmanCommandPackets.Squad.QUIET;
    }

    /** Thinks for this tick, the first time in it that anybody asks; and once more when the owner calls meanwhile. */
    WingmanSquad think(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        if (level.dimension() != dimension || now < at || now - at > STALE) {
            mind = new SquadMind();
            watch = new Watch();
            wing = new Wing();
            flown = Long.MIN_VALUE / 2;
            dimension = level.dimension();
            shotsAt = searchedAt = Long.MIN_VALUE / 2;
            shots.clear();
            reaches.clear();
            call = attacker = null;
        }
        LivingEntity was = call;
        call = calls(player);
        boolean called = call != null && call != was, again = now == at;
        if (again && !called) return this;
        at = now;
        muster(player, level);
        if (watch.due(now)) look(player, player.position(), range(), now);
        else forget(player, level, false);
        if (called && call instanceof Mob m && business(m, player)) {
            mind.picture.see(m.getId(), sight(m, player, call), -1, now);
            mind.tactics.urge();
        }
        LivingEntity hit = player.getLastHurtByMob();
        if (hit != attacker) {
            attacker = hit;
            if (hit instanceof Mob m) felt(m, WingmanGround.v3(player.position()), player);
        }
        mind.nerve.temper(WingmanCommands.temper(player));
        if (!again) wearer.look(player, velocity(), now);
        mind.strays(strays(player, level), open);
        mind.tick(owner(player, player.position()), WingmanBoss.leash(player), now);
        shots(player, level, now);
        places(player);
        SquadRadio.of(player).watch(player, this, here, now);
        WingmanRecorder.tick(player, this);
        return this;
    }

    /** The owner as the mind sees them; {@code guard}: what the squad keeps (the owner's place, or the point of an order). */
    Owner owner(ServerPlayer player, Vec3 guard) {
        var held = player.getMainHandItem().getItem();
        return new Owner(WingmanGround.v3(player.position()), WingmanGround.v3(velocity()), WingmanGround.v3(guard), WingmanGround.v3(player.getViewVector(1)),
            player.getHealth() / Math.max(1, player.getMaxHealth()), false, held instanceof IWeaponItem || held instanceof ProjectileWeaponItem, wearer.last());
    }

    private Vec3 velocity() { return lead == null ? Vec3.ZERO : lead.formation.ownerVelocity; }

    /** 0.1.11.450: those of the squad that take no jobs: they fall, hang on a line, or fly home by themselves after that. */
    private static List<Errand.Stray> strays(ServerPlayer player, ServerLevel level) {
        List<Errand.Stray> out = null;
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w.level() != level || w.state() == WingmanEntity.ACTIVE || !w.homeward.shotDown || w.homeward.sits()) continue;
            if (out == null) out = new ArrayList<>();
            V3 at = WingmanGround.v3(w.position());
            Errand.Stray.State doing = w.state() == WingmanEntity.RETURNING ? Errand.Stray.State.HOMEWARD : w.tow.hangs() ? Errand.Stray.State.HANGS : Errand.Stray.State.FALLS;
            double floor = doing == Errand.Stray.State.FALLS ? floor(w, at) : at.y();
            out.add(new Errand.Stray(w.getId(), at, WingmanGround.v3(w.getDeltaMovement()), doing, floor, w.tow.holder()));
        }
        return out == null ? List.of() : out;
    }

    /** The height of the ground under {@code at}, looked for 64 blocks down. */
    static double floor(WingmanEntity w, V3 at) {
        double y = at.y();
        for (int i = 0; i < 8; i++) {
            double gap = w.helm.land.below(new V3(at.x(), y, at.z()), WingmanSpace.FLOOR_SCAN);
            y -= gap;
            if (gap < WingmanSpace.FLOOR_SCAN) break;
        }
        return y;
    }

    /** What the owner calls the squad on: what they struck, shook or hold in sight, or a boss whose stance is broken. */
    @Nullable private static LivingEntity calls(ServerPlayer player) {
        LivingEntity down = WingmanStance.rushed(player);
        return down != null ? down : WingmanTargeting.ownerFocus(player);
    }

    // ---- who is there

    private void muster(ServerPlayer player, ServerLevel level) {
        here.clear();
        List<Ally> squad = new ArrayList<>();
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w.level() != level || w.state() != WingmanEntity.ACTIVE) continue;
            Ally a = mind.ally(w.getId());
            a.place = here.size();
            a.kit = w.work.kit();
            a.trait = w.work.trait();
            a.pos = WingmanGround.v3(w.position());
            a.vel = WingmanGround.v3(w.getDeltaMovement());
            a.health = Math.max(0, Math.min(1, w.getHealth() / Math.max(1, w.getMaxHealth())));
            a.dry = w.tickCount < w.upkeep.dryUntil;
            a.endurance = w.upkeep.enduranceSeconds();
            a.stage = w.frame.stage();
            a.linked = w.frame.parts().linked();
            a.tows = w.tow.tows();
            a.gives = WingmanCharge.spare(w, a.job().kind() == Job.Kind.FEED ? WingmanTow.KEEPS : WingmanTow.KEEPS + 0.1) > 0;
            a.free = w.tow.tows() == Contact.NOBODY && w.special.pilot == null && !w.passage.running() && !w.duty.busy() && !w.duty.withdrawing() && !w.duty.retreating() && w.special.finisherTicks <= 0 && !w.duty.holdFire;
            a.only = w.mode() == WingmanMode.CLOSE || w.duty.lockedRole() == WingmanRole.GUARD ? Job.Kind.GUARD : null;
            a.lean = lean(w);
            here.add(w);
            squad.add(a);
        }
        lead();
        mind.muster(squad);
    }

    private static Ally.Lean lean(WingmanEntity w) {
        return w.duty.role() == null ? Ally.Lean.NONE : switch (w.duty.role()) {
            case VANGUARD -> Ally.Lean.VAN;
            case FLANKER -> Ally.Lean.FLANK;
            case SUPPRESSOR -> Ally.Lean.SUPPRESS;
            case GUARD -> Ally.Lean.GUARD;
        };
    }

    // ---- what they see

    private double range() {
        double most = 1;
        for (WingmanEntity w : here) most = Math.max(most, w.targeting.scanFactor());
        return WingmanConfig.scanRange() * most;
    }

    /** A creature as the lookout asks about it. */
    private final class Seen implements Watch.Subject {
        private final Mob mob;
        private final ServerPlayer owner;
        private final boolean heard;

        Seen(Mob mob, ServerPlayer owner) {
            this.mob = mob;
            this.owner = owner;
            LivingEntity prey = mob.getTarget();
            heard = prey != null && WingmanTactics.hunts(mob, owner) && prey.distanceToSqr(mob) < 24 * 24;
        }

        @Override public int id() { return mob.getId(); }
        @Override public V3 middle() { return WingmanGround.v3(mob.getBoundingBox().getCenter()); }
        @Override public V3 head() { return WingmanGround.v3(mob.getEyePosition()); }
        @Override public boolean heard() { return heard; }
        @Override public Contact.Sight sight() {
            Contact.Sight s = asked(mob, null, () -> WingmanSquad.sight(mob, owner, call));
            return s != null && heard && apart(mob) ? s.with(Contact.Sight.APART) : s;
        }
    }

    /**
     * One round of the lookout ({@link Watch}): the creatures within {@code range} of {@code around}, those round the posts some of
     * the squad hold, and, however far, those they know already, the one their owner calls and a boss. Seen, heard (it goes for one of
     * them) or not known.
     */
    void look(ServerPlayer player, Vec3 around, double range, long now) {
        ServerLevel level = player.serverLevel();
        List<Watch.Eye> eyes = new ArrayList<>(here.size() + 1);
        eyes.add(new Watch.Eye(-1, WingmanGround.v3(player.getEyePosition()), SEES));
        Set<Mob> near = new HashSet<>(level.getEntitiesOfClass(Mob.class, new AABB(around, around).inflate(range), m -> business(m, player)));
        for (Contact c : mind.picture.all()) if (level.getEntity(c.id) instanceof Mob m && business(m, player)) near.add(m);
        if (call instanceof Mob m && business(m, player)) near.add(m);
        if (WingmanBoss.near(player) instanceof Mob m && business(m, player)) near.add(m);
        for (WingmanEntity w : here) {
            // 0.1.11.450: what one without a link sees stays with it, and worn sensors do not see as far
            if (w.frame.parts().linked())
                eyes.add(new Watch.Eye(mind.ally(w.getId()).place, WingmanGround.v3(w.getEyePosition()), (w.work.kit().eyes() ? SEES_FAR : SEES) * w.frame.parts().sight()));
            Vec3 post = w.duty.post();
            if (post != null && post.distanceToSqr(around) > 8 * 8)
                near.addAll(level.getEntitiesOfClass(Mob.class, new AABB(post, post).inflate(w.duty.orderRadius() + 6), m -> business(m, player)));
        }
        List<Mob> sorted = new ArrayList<>(near);
        sorted.sort(Comparator.comparingDouble((Mob m) -> m.distanceToSqr(around)).thenComparingInt(Entity::getId));
        List<Seen> all = new ArrayList<>(sorted.size());
        for (Mob m : sorted) all.add(new Seen(m, player));
        watch.round(mind.picture, eyes, all, (a, b) -> clear(level, a, b, player), LOOKOUT, now);
        forget(player, level, true);
        never(level);
        WingmanSpace.Room room = WingmanSpace.measure(level, player);
        AABB box = player.getBoundingBox(), chest = new AABB(box.minX, Math.min(box.maxY - 0.2, box.minY + 1.05), box.minZ, box.maxX, box.maxY, box.maxZ);
        shaft = wide(player, chest, EAST) < 2 && wide(player, chest, SOUTH) < 2;      // a hole one block deep is none
        tunnel = shaft || room.kind() == WingmanSpace.Kind.TUNNEL && (wide(player, box, EAST) < 2 || wide(player, box, SOUTH) < 2);
        open = !tunnel && room.kind() == WingmanSpace.Kind.OPEN && !here.isEmpty() && sky(player);
        reaches.values().removeIf(r -> r.until < now);
    }

    private static boolean clear(Level level, V3 a, V3 b, Entity who) {
        return level.clip(new ClipContext(WingmanGround.vec(a), WingmanGround.vec(b), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who)).getType() == HitResult.Type.MISS;
    }

    private static final Vec3 EAST = new Vec3(1, 0, 0), SOUTH = new Vec3(0, 0, 1);

    /** Blocks the owner could step to both sides along {@code side}, 2 to each at the most. Under 2 is less than 2.6 from wall to wall. */
    private static double wide(ServerPlayer player, AABB box, Vec3 side) {
        return WingmanSpace.sweep(player.level(), player, box, side, 2) + WingmanSpace.sweep(player.level(), player, box, side.scale(-1), 2);
    }

    /** 0.1.11.450: there is room for a round over the owner ({@link Errand#round}). */
    private boolean sky(ServerPlayer player) {
        V3 o = WingmanGround.v3(player.position());
        for (int i = 0; i < 4; i++) if (!here.get(0).helm.land.fits(Errand.round(o, 0, i * 56L, WingmanTow.ROUND))) return false;
        return true;
    }

    /** Strikes from the picture what is dead, and with {@code all} what is no concern of the squad any more (it calmed down, or was tamed). */
    private void forget(ServerPlayer player, ServerLevel level, boolean all) {
        List<Integer> dead = null;
        for (Contact c : mind.picture.all()) {
            Entity e = level.getEntity(c.id);
            if (e instanceof Mob m && m.isAlive() && (!all || business(m, player))) continue;
            if (dead == null) dead = new ArrayList<>();
            dead.add(c.id);
        }
        if (dead != null) for (int id : dead) mind.down(id);
    }

    /** What some of them cannot hurt, with what they hold ({@link WingmanTactics#fits}). */
    private void never(ServerLevel level) {
        List<Mob> odd = new ArrayList<>();
        for (Contact c : mind.picture.all()) if (level.getEntity(c.id) instanceof Mob m && (m instanceof EnderMan || m instanceof WitherBoss || m instanceof EnderDragon)) odd.add(m);
        for (WingmanEntity w : here) {
            Ally a = mind.ally(w.getId());
            a.never = Set.of();
            for (Mob m : odd) {
                boolean shut = a.arm().close() && m != call && !WingmanBoss.open(m) && shooterFor(m);
                if (!shut && WingmanTactics.fits(w, m, m == call)) continue;
                if (a.never.isEmpty()) a.never = new HashSet<>();
                a.never.add(m.getId());
            }
        }
    }

    /** One of the squad can shoot at {@code boss} while blades do not get at it. */
    private boolean shooterFor(Mob boss) {
        for (WingmanEntity w : here) if (!mind.ally(w.getId()).arm().close() && WingmanTactics.fits(w, boss, false)) return true;
        return false;
    }

    /**
     * True when nobody gets to {@code m}: neither straight nor by any way round within {@link WingmanPerception#REACH_NODES} cells from
     * the Wingman nearest to it (behind glass, in a cave of its own). One such search in ten ticks, kept for a while.
     */
    boolean apart(Mob m) {
        Reach r = reaches.get(m.getId());
        if (r != null && r.until >= at) return r.apart;
        WingmanEntity w = null;
        for (WingmanEntity o : here) if (w == null || o.distanceToSqr(m) < w.distanceToSqr(m)) w = o;
        if (w == null) return false;
        Boolean apart = null;
        if (w.distanceToSqr(m) < WingmanNav.DIRECT_MAX * WingmanNav.DIRECT_MAX && WingmanSpace.reaches(w.level(), w, m.position())) apart = false;
        else if (at - searchedAt >= WingmanPerception.REACH_EVERY) {
            searchedAt = at;
            WingmanPathing.Search s = WingmanPathing.search(w.level(), w, m.position(), WingmanSpace.of(w).kind().confined() ? WingmanNav.HEIGHT_COST : 0);
            if (s != null) {
                s.step(WingmanPerception.REACH_NODES);
                WingmanNav.charge(w.level(), s.expanded());
            }
            apart = s == null || s.status() != WingmanPathing.Status.FOUND;
        }
        if (apart == null) return r != null && r.apart;
        reaches.put(m.getId(), new Reach(apart, at + WingmanPerception.REACH_TICKS));
        return apart;
    }

    /** When the last round was: what was seen since then is seen now. */
    long lookedAt() { return watch.at(); }

    // ---- what a creature is to them

    /** {@code e} lives, is in reach of the owner's leash and is nobody the squad must leave in peace. */
    static boolean valid(@Nullable LivingEntity e, ServerPlayer player, double leash) {
        return e instanceof Mob && e.isAlive() && !e.isRemoved() && e.level() == player.level() && !(e instanceof WingmanEntity)
            && e.distanceToSqr(player) < leash * leash && !player.isAlliedTo(e) && !WingmanFriendly.spares(player.getUUID(), e);
    }

    /** {@code e} is the squad's business: an enemy, or a creature that goes for one of them. */
    static boolean concerns(Mob e, ServerPlayer player, @Nullable LivingEntity call) {
        if (!valid(e, player, Double.MAX_VALUE)) return false;
        boolean called = called(e, player, call), fights = struck(e, player) || WingmanTactics.hunts(e, player);
        return (called || fights || e instanceof Enemy && !WingmanTactics.calm(e, player)) && WingmanTactics.meddles(e, called, fights);
    }

    /** {@link #concerns}, as this squad sees it. */
    private boolean business(Mob m, ServerPlayer player) { return asked(m, false, () -> concerns(m, player, call)); }

    /** The kinds of creature that have answered a question with an exception. */
    private static final Map<EntityType<?>, Boolean> BROKEN = ServerState.map();

    /** Asks a creature something. One of another mod may throw at that: the squad then leaves it alone; it must not ground all of them ({@link WingmanFault}). */
    private static <T> T asked(Mob m, T broken, Supplier<T> question) {
        try {
            return question.get();
        } catch (RuntimeException e) {
            if (!FMLEnvironment.production) throw e;
            if (BROKEN.put(m.getType(), true) == null) LOGGER.error("Wingmen leave {} alone: it fails when it is looked at", EntityType.getKey(m.getType()), e);
            return broken;
        }
    }

    private static boolean called(LivingEntity e, ServerPlayer player, @Nullable LivingEntity call) {
        return e == call || e instanceof Enemy && e == player.getLastHurtMob() && player.tickCount - player.getLastHurtMobTimestamp() < 60 && !WingmanTactics.calm(e, player);
    }

    private static boolean struck(LivingEntity e, ServerPlayer player) {
        return e == player.getLastHurtByMob() && player.tickCount - player.getLastHurtByMobTimestamp() < 100;
    }

    /** {@code e} as somebody sees it who looks at it now. */
    static Contact.Sight sight(LivingEntity e, ServerPlayer player, @Nullable LivingEntity call) {
        LivingEntity prey = e instanceof Mob m ? m.getTarget() : null;
        int on = prey == player ? Owner.ID : prey instanceof WingmanEntity w && player.getUUID().equals(w.owner()) ? w.getId() : Contact.NOBODY;
        boolean shoots = e instanceof AbstractSkeleton s ? s.isHolding(i -> i.getItem() instanceof ProjectileWeaponItem)
            : e instanceof RangedAttackMob || e instanceof Blaze || e instanceof Ghast || e instanceof Guardian;
        double hurt = e.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? e.getAttributeValue(Attributes.ATTACK_DAMAGE) : 2;
        if (shoots) hurt = Math.max(4, hurt);
        int marks = shoots ? Contact.Sight.RANGED : 0;
        if (e instanceof Creeper c) {
            marks |= Contact.Sight.BLAST;
            if (c.isIgnited() || c.getSwellDir() > 0) marks |= Contact.Sight.FUSED;
            hurt = 24;
        }
        if (e.isNoGravity() || e instanceof FlyingMob || e instanceof Blaze && !e.onGround() || e instanceof EnderDragon || e instanceof WitherBoss) marks |= Contact.Sight.FLIES;
        if (WingmanBoss.isBoss(e)) marks |= Contact.Sight.BOSS | (WingmanBoss.open(e) ? 0 : Contact.Sight.SHUT);
        if (e.getMaxHealth() >= 60 || hurt >= 9) marks |= Contact.Sight.HEAVY;
        if (called(e, player, call)) marks |= Contact.Sight.CALLED;
        if (struck(e, player)) marks |= Contact.Sight.STRUCK_OWNER;
        if (!(e instanceof Enemy) || WingmanTactics.calm(e, player)) marks |= Contact.Sight.CALM;
        return new Contact.Sight(WingmanGround.v3(e.position()), moves(e), e.getHealth(), e.getMaxHealth(), e.getBbWidth(), e.getBbHeight(), hurt, on, marks);
    }

    /** What {@code e} is worth to {@code w} alone as a target; minus infinity when it is none for it. */
    static double worth(WingmanEntity w, ServerPlayer player, LivingEntity e) {
        WingmanSquad s = SQUADS.get(player.getUUID());
        LivingEntity call = s == null ? null : s.call;
        boolean called = called(e, player, call), fights = struck(e, player) || e instanceof Mob m && WingmanTactics.hunts(m, player);
        if (!WingmanTactics.meddles(e, called, fights) || !WingmanTactics.fits(w, e, called)) return Double.NEGATIVE_INFINITY;
        Ally a = new Ally(w.getId());
        a.kit = w.work.kit();
        a.trait = w.work.trait();
        a.pos = WingmanGround.v3(w.position());
        a.lean = lean(w);
        Vec3 at = player.position();
        Owner owner = new Owner(WingmanGround.v3(at), V3.ZERO, WingmanGround.v3(at), WingmanGround.v3(player.getViewVector(1)), player.getHealth() / Math.max(1, player.getMaxHealth()), false, false);
        return new Tactics().worth(sight(e, player, call), a, List.of(a), owner, WingmanBoss.leash(player));
    }

    /** The way {@code e} made in its last tick (what it means to do is another thing: one that stands presses down all the time). */
    static V3 moves(Entity e) { return new V3(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo).atMost(4); }

    /** A blow of {@code by} on the owner or on one of them, at {@code place}. */
    void felt(@Nullable Entity by, V3 place, ServerPlayer player) {
        if (!(by instanceof Mob m) || !business(m, player)) return;
        Contact c = mind.picture.get(m.getId());
        if (c != null && c.known(at) == Contact.Known.SEEN) mind.picture.struck(m.getId(), at);
        else mind.picture.feltFrom(place, WingmanGround.v3(m.position()).sub(place), at);
        mind.tactics.stir();
    }

    // ---- what flies at the owner, and who stops which

    private void shots(ServerPlayer player, ServerLevel level, long now) {
        if (now - shotsAt >= 2) {
            shotsAt = now;
            Set<Projectile> found = new HashSet<>(level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(SHOTS_NEAR), p -> WingmanTargeting.hostile(p, player)));
            for (WingmanEntity w : here) if (w.distanceToSqr(player) > (SHOTS_NEAR - 4) * (SHOTS_NEAR - 4))
                found.addAll(level.getEntitiesOfClass(Projectile.class, w.getBoundingBox().inflate(SHOTS_THERE), p -> WingmanTargeting.hostile(p, player)));
            shots.clear();
            shots.addAll(found);
            shots.sort(Comparator.comparingInt(Entity::getId));
        }
        flying.clear();
        atOwner.clear();
        dealt = Map.of();
        V3 middle = WingmanGround.v3(player.getBoundingBox().getCenter()), vel = owner(player, player.position()).vel();
        for (Projectile p : shots) {
            Vec3 v = p.getDeltaMovement();
            // one that sticks in a block keeps the speed it came with
            if (p.isRemoved() || p.level() != level || v.lengthSqr() < 0.01 || p.tickCount > 1 && p.getX() == p.xo && p.getY() == p.yo && p.getZ() == p.zo) continue;
            Evade.Shot s = new Evade.Shot(p.getId(), WingmanGround.v3(p.position()), WingmanGround.v3(v), p.getGravity());
            flying.add(s);
            Evade.Hit h = Evade.meets(s, middle, vel, WingmanTargeting.HIT_WITHIN, WingmanTargeting.HIT_SOON);
            if (h != null) atOwner.put(s.id(), h);
        }
        if (atOwner.isEmpty()) return;
        List<Screen.Post> posts = new ArrayList<>();
        for (WingmanEntity w : here) {
            if (!w.duty.canIntercept()) continue;
            // one that fights, or keeps away, stops only what comes within its reach
            Ally a = mind.ally(w.getId());
            double speed = a.free && !a.job().kind().fights() ? a.kit.top() : 0.05;
            posts.add(new Screen.Post(a.id, WingmanGround.v3(w.getEyePosition()), WingmanSuitSynergy.interceptRadius(w), speed, w.duty.interceptCharges()));
        }
        dealt = Screen.deal(new ArrayList<>(atOwner.values()), posts);
    }

    /** The shot {@code w} is to stop first, or null. */
    @Nullable Evade.Hit toStop(WingmanEntity w) {
        Evade.Hit first = null;
        for (Map.Entry<Integer, Integer> e : dealt.entrySet()) {
            if (e.getValue() != w.getId()) continue;
            Evade.Hit h = atOwner.get(e.getKey());
            if (first == null || h.in() < first.in()) first = h;
        }
        return first;
    }

    @Nullable Projectile shot(int id) {
        for (Projectile p : shots) if (p.getId() == id && !p.isRemoved()) return p;
        return null;
    }

    // ---- who follows where

    /**
     * The places beside the owner go to those who follow so that their ways are short and do not cross: each may take the place of
     * another's number. In a narrow passage they follow one behind the other, the way the owner went.
     */
    private void places(ServerPlayer player) {
        List<Ally> following = new ArrayList<>();
        List<WingmanEntity> who = new ArrayList<>();
        for (WingmanEntity w : here) {
            w.formation.column = null;
            if (mind.ally(w.getId()).job().kind() != Job.Kind.ESCORT || w.duty.order() != WingmanOrder.NONE) continue;
            following.add(mind.ally(w.getId()));
            who.add(w);
        }
        if (!here.isEmpty()) fly(here.get(0), player, who.size(), here.size());
        List<V3> places = new ArrayList<>(who.size());
        V3 o = WingmanGround.v3(player.position());
        for (int i = 0; i < who.size(); i++) {
            V3 p = tunnel ? Shape.column(mind.trail, o, i) : null;
            places.add(p != null ? p : wing.place(i));
        }
        for (int i = 0; i < who.size(); i++) {
            int r = who.size() == 1 ? 0 : mind.rank(following.get(i).id, following, places);
            if (r < 0) continue;
            who.get(i).formation.seat = r;
            if (tunnel) who.get(i).formation.column = WingmanGround.vec(places.get(r));
        }
        // who does something else has a place behind them, should it want one
        int next = who.size();
        for (WingmanEntity w : here) if (!who.contains(w)) w.formation.seat = next++;
    }
}
