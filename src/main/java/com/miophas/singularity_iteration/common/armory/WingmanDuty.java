// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Chase;
import com.miophas.singularity_iteration.common.armory.mind.Contact;
import com.miophas.singularity_iteration.common.armory.mind.Evade;
import net.minecraft.nbt.CompoundTag;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import java.util.ArrayList;

/** What a Wingman is there for (0.1.11.422, out of WingmanEntity): its mode, an order, the guard of the place where its owner died, the role in the squad, cease fire and retreat. */
public final class WingmanDuty {
    private final WingmanEntity self;

    WingmanDuty(WingmanEntity self) { this.self = self; }

    int deflectCooldown;
    // 0.1.10.2 quantum command (saved): an order anchors the Wingman at a point instead of the owner (see WingmanOrder)
    WingmanOrder order = WingmanOrder.NONE;
    @Nullable Vec3 orderPos;
    // not saved: the creature of a focus or a protection, and the age of the order
    private int orderTarget = -1, orderAge;

    // ---- 0.1.11.445: who is protected, what comes after a focus, how an order gets on

    /** An order that lasts, to go back to when a focus is over. */
    private record Standing(WingmanOrder order, @Nullable Vec3 pos, @Nullable UUID ward) { }
    /** Ticks a friend may be out of the loaded world before nobody waits for them any more; times a focus leads nowhere before it is given up. */
    private static final int WARD_GONE = 200, TRIES = 3;

    /** The friend of a {@link WingmanOrder#PROTECT} (saved), and what they are called. */
    @Nullable private UUID ward;
    private Component wardName = Component.empty();
    private int wardGone, tries;
    @Nullable private Standing resume;
    /** It has reached the point of a move; it has said that no way leads to its friend. */
    private boolean arrived = true, toldNoWay;
    private final Chase hunt = new Chase();

    /** 0.1.10.2: the current order ({@link WingmanOrder#NONE} without one). */
    public WingmanOrder order() { return order; }
    /** 0.1.10.2: the point of an anchored order, else null. */
    @Nullable public Vec3 orderPos() { return orderPos; }
    /** 0.1.10.2: entity id of the focus target, or of the friend it protects (-1 none). */
    public int orderTargetId() { return orderTarget; }

    /**
     * 0.1.10.2: gives an order. {@code pos}: the point of an anchored order (null: where the Wingman
     * is now); {@code focus}: the target of a focus order, or the friend of a protection (without one it is no order).
     * 0.1.11.445: a focus is soon over; then the order that was in force before it is again.
     */
    public void order(WingmanOrder order, @Nullable Vec3 pos, @Nullable LivingEntity focus) {
        boolean fight = order == WingmanOrder.FOCUS && focus != null, shield = order == WingmanOrder.PROTECT && focus != null;
        if (!order.anchored() && !fight && !shield) order = WingmanOrder.NONE;
        Standing back = !fight || deathGuard ? null : this.order.anchored() || this.order == WingmanOrder.PROTECT ? new Standing(this.order, orderPos, ward) : resume;
        deathGuard = false;   // 0.1.11.43: an order of the owner ends the guard of the place of death
        take(order, order.anchored() ? (pos != null ? pos : self.position()) : null, shield ? focus.getUUID() : null);
        this.orderTarget = fight || shield ? focus.getId() : -1;
        if (shield) wardName = focus.getDisplayName();
        resume = back;
        arrived = order != WingmanOrder.MOVE;
        self.target = fight ? focus : null;
        self.helm.flier.reset();
        fallBackTicks = 0;   // 0.1.11.310 (audit P4): a new order ends a retreat
    }

    private void take(WingmanOrder order, @Nullable Vec3 pos, @Nullable UUID ward) {
        this.order = order;
        this.orderPos = pos;
        this.ward = ward;
        orderAge = wardGone = tries = 0;
        toldNoWay = false;
        hunt.reset();
    }

    /** 0.1.10.2 "form up": the order ends and the tactical mode applies again. */
    public void clearOrder() {
        deathGuard = false;
        fallBackTicks = 0;   // 0.1.11.310: forming up ends a retreat
        take(WingmanOrder.NONE, null, null);
        orderTarget = -1;
        resume = null;
        self.target = null;
        self.helm.flier.reset();
    }

    /** A focus is over: back to the order before it, else to its place with the owner. */
    private void over() {
        Standing back = resume;
        clearOrder();
        if (back != null) take(back.order, back.pos, back.ward);
    }

    /** Nothing leads to where it was told to go ({@link WingmanStuck}): it says so and does what it did before. */
    void noWay() {
        if (order == WingmanOrder.NONE) return;
        if (order == WingmanOrder.PROTECT) {   // the friend may come out again
            if (!toldNoWay) WingmanCallouts.say(self, WingmanCallouts.Kind.NO_WAY, () -> !self.isRemoved(), () -> toldNoWay = true);
            return;
        }
        WingmanCallouts.say(self, WingmanCallouts.Kind.NO_WAY);
        if (order == WingmanOrder.FOCUS) over();
        else clearOrder();
    }

    /** A blow of it has told on the enemy of its focus. */
    void landed(long now) {
        hunt.landed(now);
        tries = 0;
    }

    /** The place its order keeps it at, wherever the owner is: the point of an anchored order, or the friend it protects. */
    @Nullable
    Vec3 post() {
        if (order.anchored()) return orderPos;
        LivingEntity who = ward();
        return who == null ? null : who.position();
    }

    /** On its way to the point of a move. */
    boolean underWay() { return !arrived; }

    /** The friend it protects, when they are here and alive. */
    @Nullable
    LivingEntity ward() {
        return order == WingmanOrder.PROTECT && ward != null && self.level() instanceof ServerLevel world && world.getEntity(ward) instanceof LivingEntity who && who.isAlive() ? who : null;
    }

    // ---- the owner's death (0.1.11.43, Wingman audit W4, decision 3 B)
    //
    // When the owner dies in the dimension of the squad, each Wingman holds the place of death (a HOLD order there: it
    // engages what comes near, the dropped items included) instead of flying home. The guard ends when the owner, alive
    // again, comes within DEATH_GUARD_END blocks (the Wingman forms up), when the owner gives an order, or after
    // DEATH_GUARD_TICKS (the Wingman flies home). A respawn in another dimension or a logout sends it home as before.

    /** Ticks a Wingman guards the place of its owner's death (2 minutes). */
    static final int DEATH_GUARD_TICKS = 2400;
    /** Blocks from the place of death within which the returning owner ends the guard. */
    static final double DEATH_GUARD_END = 24;
    boolean deathGuard;
    long guardUntil;

    /** 0.1.11.43: true while this Wingman guards the place of its owner's death. */
    public boolean deathGuard() { return deathGuard; }

    void startDeathGuard(ServerLevel world, ServerPlayer player) {
        self.swap.flushSwap();   // 0.1.11.307 (audit S12): a swap in flight finishes first (else it guards with empty hands)
        order(WingmanOrder.HOLD, player.position(), null);
        deathGuard = true;
        guardUntil = world.getGameTime() + DEATH_GUARD_TICKS;
        if (self.slot == 0) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.death_guard", DEATH_GUARD_TICKS / 1200), false);
    }

    /** One tick of the guard; true when it took the tick (the guard goes on or ended with the flight home). */
    boolean tickDeathGuard(ServerLevel world, @Nullable ServerPlayer player, boolean ownerHere) {
        if (world.getGameTime() > guardUntil) {
            deathGuard = false;
            self.homeward.startReturn(Component.translatable("message.mio_icif.wingman.death_guard_over"));
            return true;
        }
        if (ownerHere && orderPos != null && player.position().distanceToSqr(orderPos) < DEATH_GUARD_END * DEATH_GUARD_END) {
            clearOrder();   // the owner is back: form up
            return false;
        }
        if (player == null || order == WingmanOrder.NONE) return !ownerHere;
        tickOrder(world, player);
        return true;
    }

    // ---- its own judgment (0.1.11.427; since 0.1.11.445 its share of the squad's: WingmanWork)

    void tickAuto(ServerLevel world, ServerPlayer player) { self.work.tick(world, player); }

    private int interceptedAt = Integer.MIN_VALUE / 2;

    boolean interceptedWithin(int ticks) { return self.tickCount - interceptedAt < ticks; }

    /** It has a charge left to stop a shot with, and nothing else in hand. */
    boolean canIntercept() { return interceptCharge >= 1 && deflectCooldown <= 1 && self.special.pilot == null && !self.swap.running() && self.special.finisherTicks <= 0
        && !self.special.rescuing() && self.special.cleanSlate < 0; }

    /** Stops the shot at the owner that is this Wingman's to stop ({@link WingmanSquad#toStop}); with {@code chase} it flies to meet it. True when that took the tick. */
    boolean intercept(ServerLevel world, WingmanSquad squad, ServerPlayer player, boolean chase) {
        Evade.Hit h = deflectCooldown > 0 || interceptCharge < 1 ? null : squad.toStop(self);   // 0.1.11.304 (C4): the charge
        return h != null && stop(world, squad, h, player, chase);
    }

    /** Stops a shot that is about to hit the friend it protects. */
    private boolean shield(ServerLevel world, WingmanSquad squad, LivingEntity who, ServerPlayer player) {
        if (squad.flying().isEmpty() || deflectCooldown > 0 || !canIntercept()) return false;
        Evade.Hit h = Evade.first(squad.flying(), WingmanGround.v3(who.getBoundingBox().getCenter()), WingmanSquad.moves(who), WingmanTargeting.HIT_WITHIN, WingmanTargeting.HIT_SOON);
        return h != null && stop(world, squad, h, player, true);
    }

    private boolean stop(ServerLevel world, WingmanSquad squad, Evade.Hit h, ServerPlayer player, boolean chase) {
        Projectile threat = squad.shot(h.shot().id());
        if (threat == null) return false;
        double radius = WingmanSuitSynergy.interceptRadius(self);
        // 0.1.11.445: not through a wall
        if (self.distanceToSqr(threat) > radius * radius || !self.helm.land.sees(WingmanGround.v3(self.getEyePosition()), WingmanGround.v3(threat.position()))) {
            if (!chase) return false;
            self.gaze.faceSmooth(threat.position(), 60);
            self.helm.pass(WingmanGround.vec(h.shot().at(h.in() * 0.5)).subtract(0, self.getBbHeight() * 0.5, 0), player);
            return true;
        }
        self.gaze.faceSmooth(threat.position(), 60);
        Vec3 from = self.getEyePosition();
        Vec3 to = threat.position();
        for (int i = 1; i <= 5; i++) {
            Vec3 p = from.lerp(to, i / 5.0);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.04, 0.04, 0.04, 0.02);
        }
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 10, 0.15, 0.15, 0.15, 0.2);
        self.sound(to, SoundEvents.SHIELD_BLOCK, 0.8F, 1.3F);
        // 0.1.11.445: a trident is a weapon, not a shot: it falls down, and its owner can pick it up again
        if (threat instanceof AbstractArrow a && a.pickup == AbstractArrow.Pickup.ALLOWED && a.getPickupItemStackOrigin().getMaxStackSize() == 1)
            a.spawnAtLocation(a.getPickupItemStackOrigin().copy());
        threat.discard();
        interceptCharge -= 1;   // 0.1.11.304 (C4)
        interceptRest = 0;
        interceptedAt = self.tickCount;
        self.act(WingmanStrikes.Action.INTERCEPT);   // 0.1.11.229: the arm snaps up at it
        WingmanCallouts.say(self, WingmanCallouts.Kind.INTERCEPT);
        deflectCooldown = WingmanSuitSynergy.interceptCooldown(self);
        return true;
    }

    /** By the owner: stops projectiles and fights only what goes for the owner or for it (called back, or the squad's guard). */
    void tickClose(ServerLevel world, ServerPlayer player) {
        if (self.mode() == WingmanMode.CLOSE && self.tickCount - closeAt > RETREAT_TICKS && self.targeting.struckSince(player, self.tickCount - closeAt - RETREAT_TICKS)) {
            self.setMode(WingmanMode.AUTO);   // the owner starts a fight: it joins in without being told
            return;
        }
        self.work.tick(world, player);
    }

    private int closeAt = Integer.MIN_VALUE / 2;

    /**
     * 0.1.11.427, "back to me": one order for form up, retreat and escort. It breaks off at once ({@link #retreat}), then stays
     * by its owner until it is let go, or until the owner strikes a hostile mob more than {@link #RETREAT_TICKS} later.
     */
    void close() {
        retreat();
        self.setMode(WingmanMode.CLOSE);
        closeAt = self.tickCount;
    }

    /** Lets it judge for itself again. */
    void free() {
        clearOrder();
        self.setMode(WingmanMode.AUTO);
    }

    // ---- breaking off by itself (0.1.11.427)
    //
    // A Wingman fought until it was shot down (two minutes of repairs), its call for help was all it did about it.
    // 0.1.11.433: its health alone says how long it stays away. It went back in after 8 s, mended or not, could not break off
    // again for 10 s, and was shot down with the health it had left with.

    /** Health fractions at which it breaks off and goes back in; it mends meanwhile ({@link WingmanSuitSynergy}). */
    public static final float WITHDRAW_AT = 0.25F, WITHDRAWN_UNTIL = 0.6F;
    /** 0.1.11.445: the same when its owner wants them careful, or bold. */
    static final float WITHDRAW_CAREFUL = 0.4F, WITHDRAW_BOLD = 0.12F;
    /** Blocks from the owner up to which one with an order goes to them to mend; it takes its order up again after that. */
    private static final double MEND_FROM = 48;
    private boolean withdrawn, chased;
    private static final double CHASED_FROM = 10;

    /** True while it keeps out of the fight because it is badly hurt. */
    public boolean withdrawing() { return withdrawn; }

    /** Keeps by the owner while it is badly hurt (or would not live through another blow like the last), unless the owner is as badly off; a squadmate takes the mobs that are on it. */
    boolean tickWithdraw(ServerPlayer player) {
        boolean before = withdrawn;
        float health = self.getHealth(), max = self.getMaxHealth();
        int temper = WingmanCommands.temper(player);
        float at = temper < 0 ? WITHDRAW_CAREFUL : temper > 0 ? WITHDRAW_BOLD : WITHDRAW_AT;
        boolean bad = health < max * WITHDRAWN_UNTIL && (before || health < max * at || health <= self.lastBlow);
        // 0.1.11.445: one that keeps a post goes to mend too when the owner is not far, and back to its post after that
        boolean free = !busy() || (order.anchored() || order == WingmanOrder.PROTECT) && !engaged() && self.distanceToSqr(player) < MEND_FROM * MEND_FROM;
        withdrawn = bad && self.mode() == WingmanMode.AUTO && free && player.getHealth() >= player.getMaxHealth() * WingmanTactics.OWNER_LOW;
        if (!withdrawn) return false;
        if (!before) {
            self.targeting.assist = null;
            self.helm.flier.reset();
            self.targeting.handOver(player);
            WingmanCallouts.breaksOff(self, this::withdrawing);
        }
        WingmanSquad squad = WingmanSquad.of(player).think(player);
        if (self.work.dodge(squad, squad.ally(self), player)) return true;
        if (self.level() instanceof ServerLevel world && intercept(world, squad, player, false)) return true;
        // with an enemy near the owner it keeps over their heads (at its place by the owner what had followed it shot it down)
        if (!before || self.targeting.due(5)) chased = !self.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CHASED_FROM), m -> m instanceof Enemy && m.isAlive()).isEmpty();
        if (chased) {
            self.target = null;
            self.helm.steer(shelter(squad, player), WingmanHelm.COMBAT, player);
        } else fallBack(player);
        return true;
    }

    /** 0.1.11.445: over the owner's head, on the side away from what threatens. */
    private Vec3 shelter(WingmanSquad squad, ServerPlayer player) {
        Vec3 from = Vec3.ZERO;
        for (Contact c : squad.mind.picture.all()) {
            Vec3 to = WingmanGround.vec(c.where(squad.now())).subtract(player.position()).multiply(1, 0, 1);
            from = from.add(to.scale(1 / Math.max(1, to.lengthSqr())));
        }
        Vec3 off = from.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, player.getYRot()).scale(-1) : from.normalize().scale(-1);
        double side = self.slot % 2 == 0 ? 0.7 : -0.7;
        return player.position().add(off.x * 1.8 - off.z * side, 1.4 + WingmanSpace.headroom(player.level(), player), off.z * 1.8 + off.x * side);
    }

    // ---- orders (0.1.10.2)

    /** Height of the hold point above the order point, and the spread of the squad around it. */
    private static final double ORDER_HEIGHT = 2.6, ORDER_SPREAD = 2.4;

    /**
     * An order: FOCUS chases its target anywhere in the dimension (within the focus range) and
     * ends when the target is down. MOVE flies to the point (no fighting on the way), then guards it
     * like HOLD: the squad spreads on a small ring above the point and engages the hostile creatures
     * within the hold radius. SUPPRESS patrols a ring above the area and engages everything in the
     * suppression radius. PROTECT is a HOLD that goes where a friend goes and stops the shots at them. The owner leash
     * and the catch-up jump do not apply.
     */
    void tickOrder(ServerLevel world, ServerPlayer player) {
        orderAge++;
        if (order == WingmanOrder.FOCUS) { tickFocus(world, player); return; }
        LivingEntity who = order == WingmanOrder.PROTECT ? ward() : null;
        if (order == WingmanOrder.PROTECT) {
            if (who == null) { missing(world, player); return; }
            wardGone = 0;
            orderTarget = who.getId();
            wardName = who.getDisplayName();
        }
        Vec3 anchor = who != null ? who.position() : orderPos != null ? orderPos : self.position();
        boolean suppress = order == WingmanOrder.SUPPRESS;
        double radius = orderRadius();
        Vec3 post;
        if (suppress) {
            double a = orderAge * 0.025 + self.slot * Math.PI * 2 / self.slotCount;
            post = anchor.add(Math.cos(a) * radius * 0.65, 5.0, Math.sin(a) * radius * 0.65);
        } else {
            double a = self.slot * Math.PI * 2 / self.slotCount;
            double spread = self.slotCount > 1 || who != null ? ORDER_SPREAD : 0;
            double up = who == null ? ORDER_HEIGHT : Math.max(0, Math.min(1.4, WingmanSpace.headroom(world, who)));
            post = anchor.add(Math.cos(a) * spread, up, Math.sin(a) * spread);
        }
        if (self.ground()) post = self.footing.groundPost(post, player);   // 0.1.11.226 (G3): on foot the post is on the floor
        double off = self.position().distanceToSqr(post);
        boolean travelling = (order == WingmanOrder.MOVE || who != null) && self.target == null && off > 6 * 6;
        if (!travelling && !arrived && off < 6 * 6) {
            arrived = true;
            WingmanCallouts.say(self, WingmanCallouts.Kind.IN_POSITION);
        }
        if (holdFire) self.target = null;   // 0.1.11.310: cease fire holds the place without shooting (a focus order still fights)
        else if (!travelling && (self.tickCount % 5 == 0 || !guards(self.target, player, anchor, radius + 6))) {
            // 0.1.11.445: shared out with the others by the squad's picture of what is there
            WingmanSquad squad = WingmanSquad.of(player).think(player);
            Contact c = squad.mind.post(squad.ally(self), squad.owner(player, anchor), self.target != null ? radius + 6 : radius);
            self.target = c != null && world.getEntity(c.id) instanceof LivingEntity e && guards(e, player, anchor, radius + 6) ? e : null;
        }
        WingmanSquad squad = WingmanSquad.of(player).think(player);
        if (self.work.dodge(squad, squad.ally(self), player) || intercept(world, squad, player, false) || who != null && shield(world, squad, who, player)) return;
        if (self.target instanceof Mob m && !travelling) self.work.fight(squad, squad.ally(self), m, player);
        else if (travelling || suppress || who != null && off > 2.5 * 2.5) self.helm.steer(post, travelling ? WingmanHelm.COMBAT : WingmanHelm.CRUISE, player);
        else self.footing.idle(post, player, true);   // 0.1.10.11: a quiet HOLD / arrived MOVE post sets down
    }

    /**
     * After the one creature its owner named, until that is down. 0.1.11.445: it says so when it has lost it or cannot get at it
     * (a boss whose stance is closed is waited for), and goes back to the order it had before.
     */
    private void tickFocus(ServerLevel world, ServerPlayer player) {
        Entity e = world.getEntity(orderTarget);
        if (!(e instanceof LivingEntity focus) || !focusValid(focus, player)) {
            if (!(e instanceof LivingEntity gone && gone.isDeadOrDying())) WingmanCallouts.say(self, WingmanCallouts.Kind.LOST_TARGET);
            over();
            return;
        }
        self.target = focus;
        self.combat.engage(focus, player);
        if (order != WingmanOrder.FOCUS || self.gaze.glareTicks > 0 || WingmanBoss.isBoss(focus)) return;
        boolean ranged = self.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED && self.tickCount >= self.upkeep.dryUntil;
        double gap = ranged ? self.guns.shut() : Math.max(0, self.position().distanceTo(focus.position()) - focus.getBbWidth() / 2 - 3);
        if (hunt.futile(focus.getId(), gap, world.getGameTime()) && ++tries >= TRIES) noWay();
    }

    /** The friend is nowhere: down, or gone where it cannot follow. It waits a while where it is. */
    private void missing(ServerLevel world, ServerPlayer player) {
        boolean dead = ward != null && world.getEntity(ward) instanceof LivingEntity l && l.isDeadOrDying();
        self.target = null;
        if (!dead && ++wardGone < WARD_GONE) { self.footing.idle(self.position(), player, true); return; }
        WingmanCallouts.say(self, dead ? WingmanCallouts.Kind.WARD_DOWN : WingmanCallouts.Kind.WARD_LOST, wardName);
        clearOrder();
    }

    /** Blocks round the point of an order within which it fights. */
    double orderRadius() { return order == WingmanOrder.SUPPRESS ? QuantumConfig.suppressRadius() : QuantumConfig.holdRadius(); }

    /** A valid target near the order point (the owner leash does not apply). */
    private boolean guards(@Nullable LivingEntity e, ServerPlayer player, Vec3 anchor, double radius) {
        return e != null && e.distanceToSqr(anchor) < radius * radius && self.targeting.valid(e, player, Double.MAX_VALUE);
    }

    /** A focus target: alive, in this dimension, within the focus range of this Wingman; never a player, a Wingman or an ally. */
    boolean focusValid(LivingEntity e, ServerPlayer player) {
        double range = QuantumConfig.focusRange();
        return e.isAlive() && !e.isRemoved() && e.level() == self.level() && !(e instanceof Player) && !(e instanceof WingmanEntity)
            && e.distanceToSqr(self) < range * range && !player.isAlliedTo(e)
            && !WingmanFriendly.spares(self.owner, e);   // 0.1.11.307 (audit S8): not another player's pet or horse, nor a villager
    }

    /** C4: intercept charges and the rest (ticks without an intercept) before they come back. */
    public static final int INTERCEPT_BASE = 4, INTERCEPT_PER_TIER = 2, INTERCEPT_RECHARGE = 30, INTERCEPT_REST = 20;
    private float interceptCharge = INTERCEPT_BASE;
    private int interceptRest;

    /** C4: the intercept charges of this Wingman's suit: 4, 6 with a Deflector, 8 with a Deflector Mk II. */
    public int interceptMax() {
        return INTERCEPT_BASE + INTERCEPT_PER_TIER * Math.min(2, WingmanSuitSynergy.deflectorTier(self));
    }

    /** C4: whole intercept charges left. */
    public int interceptCharges() { return (int) Math.floor(interceptCharge); }

    /**
     * C4: an intercept spends a charge; after {@link #INTERCEPT_REST} ticks without one they come back, one per {@link
     * #INTERCEPT_RECHARGE} ticks. Out of charges it cannot shoot projectiles down.
     */
    void tickInterceptCharge() {
        if (deflectCooldown > 0) deflectCooldown--;
        int max = interceptMax();
        if (interceptCharge > max) interceptCharge = max;
        if (interceptRest < INTERCEPT_REST) { interceptRest++; return; }
        if (interceptCharge < max) interceptCharge = Math.min(max, interceptCharge + 1F / INTERCEPT_RECHARGE);
    }

    // ---- 0.1.11.305 (Wingman combat A2): roles

    /** The role in the owner's attacking squad (server), or null when this Wingman does not attack (called back, home-bound). */
    @Nullable WingmanRole role;

    @Nullable
    public WingmanRole role() { return role; }

    /** The weight of a weapon for the vanguard choice: heavy 2, a blade 1, else 0. */
    static int heftRank(ItemStack weapon) {
        return switch (WingmanCombat.heftOf(weapon)) { case HEAVY -> 2; case BLADE -> 1; default -> 0; };
    }

    /** True for a Wingman that attacks as one of the squad (and so gets a role). */
    boolean attacking() { return self.state() == WingmanEntity.ACTIVE && self.mode() == WingmanMode.AUTO && self.special.pilot == null && !busy(); }

    /**
     * 0.1.11.307 (audit C4): on an order, guarding the place of death, in a suit swap, a rescue or the Clean Slate: such a
     * Wingman is not one of the attackers (it got the guard or the vanguard role without being in the fight).
     */
    boolean busy() { return order != WingmanOrder.NONE || engaged(); }

    /** In the middle of something that is not to be broken off. */
    private boolean engaged() { return deathGuard || self.swap.running() || self.special.rescuing() || self.special.cleanSlate >= 0; }

    // ---- the owner's standing orders (0.1.11.310, Wingman audit batch 4: P3, P4)

    /** Ticks a retreat lasts: no new targets, in formation by the owner. */
    static final int RETREAT_TICKS = 100;
    /** Cease fire: no target of its own (a focus order still fights, it still shoots down projectiles). */
    boolean holdFire;
    int fallBackTicks;
    /** The role the owner set (null: automatic). */
    @Nullable WingmanRole roleLock;

    public boolean holdFire() { return holdFire; }

    void setHoldFire(boolean on) {
        holdFire = on;
        if (on && order != WingmanOrder.FOCUS) self.target = null;
        if (on) self.targeting.assist = null;
    }

    public boolean retreating() { return fallBackTicks > 0; }

    /** Breaks off: the order ends, no target for {@link #RETREAT_TICKS}, back in formation by the owner. */
    void retreat() {
        clearOrder();
        self.targeting.assist = null;
        fallBackTicks = RETREAT_TICKS;
    }

    void tickRetreat(ServerPlayer player) {
        fallBackTicks--;
        WingmanSquad squad = WingmanSquad.of(player).think(player);
        if (self.work.dodge(squad, squad.ally(self), player) || self.level() instanceof ServerLevel world && intercept(world, squad, player, false)) return;
        fallBack(player);
    }

    private void fallBack(ServerPlayer player) {
        self.target = null;
        Vec3 post = self.formation.place(player);
        if (self.position().distanceToSqr(post) > 3 * 3) self.helm.steer(post, WingmanHelm.COMBAT, player);
        else self.footing.idle(post, player, false);
    }

    @Nullable public WingmanRole roleLock() { return roleLock; }

    /** The role the owner set when it fits the weapon in hand, else null. */
    @Nullable
    WingmanRole lockedRole() { return roleLock != null && fits(roleLock, self.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED) ? roleLock : null; }

    /** True when a Wingman with (or without) a ranged weapon can take {@code r}: melee vanguard or flanker, ranged suppressor, any the guard. */
    public static boolean fits(WingmanRole r, boolean ranged) {
        return r == WingmanRole.GUARD || (ranged ? r == WingmanRole.SUPPRESSOR : r == WingmanRole.VANGUARD || r == WingmanRole.FLANKER);
    }

    void setRoleLock(@Nullable WingmanRole r) {
        roleLock = r;
        if (self.level() instanceof ServerLevel && self.ownerPlayer() != null) updateRole(self.ownerPlayer());
    }

    /** Steps the set role: automatic, then each role that fits the weapon, then automatic again. Returns the new lock. */
    @Nullable
    WingmanRole cycleRoleLock() {
        boolean ranged = self.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED;
        List<WingmanRole> options = new ArrayList<>();
        options.add(null);
        for (WingmanRole r : WingmanRole.VALUES) if (fits(r, ranged)) options.add(r);
        int i = options.indexOf(lockedRole());
        setRoleLock(options.get((i + 1) % options.size()));
        return roleLock;
    }

    /** The standing orders for the squad view: 1 cease fire, 2 retreating, 4 role set by the owner; bits 3-5 the rank; 128 it needs help. */
    byte commandFlags() {
        boolean help = self.getHealth() < self.getMaxHealth() * WingmanConfig.helpAt();
        return (byte) ((holdFire ? 1 : 0) | (fallBackTicks > 0 ? 2 : 0) | (lockedRole() != null ? 4 : 0) | self.rank() << 3 | (self.upkeep.departingSet ? 64 : 0) | (help ? 128 : 0));
    }

    /** Once a second: the roles of the attackers of {@code player}, given out again (they follow the weapons and the squad). */
    void updateRole(ServerPlayer player) {
        if (!attacking()) { role = null; return; }
        // 0.1.11.310 (audit P3, D5): a role the owner set wins while it fits the weapon; the others share out the rest
        if (lockedRole() != null) { role = lockedRole(); return; }
        List<WingmanEntity> squad = new ArrayList<>();
        for (WingmanEntity w : WingmanService.of(player)) if (w.level() == self.level() && w.duty.attacking() && w.duty.lockedRole() == null) squad.add(w);
        List<WingmanRole.Fighter> fighters = new ArrayList<>();
        for (WingmanEntity w : squad) fighters.add(new WingmanRole.Fighter(w.combat.weaponKind() == WingmanCombat.WeaponKind.RANGED, heftRank(w.getMainHandItem())));
        List<WingmanRole> roles = WingmanRole.assign(fighters);
        int me = squad.indexOf(self);
        role = me >= 0 ? roles.get(me) : null;
    }

    /** 0.1.10.2 (absent in older saves: no order); a focus order is not saved. */
    void save(CompoundTag tag) {
        tag.putBoolean("DeathGuard", deathGuard);   // 0.1.11.307 (audit S12): the guard and its end survive an unload
        tag.putLong("GuardUntil", guardUntil);
        if (holdFire) tag.putBoolean("HoldFire", true);             // 0.1.11.310
        if (fallBackTicks > 0) tag.putInt("FallBack", fallBackTicks);   // 0.1.11.320
        if (roleLock != null) tag.putByte("RoleLock", (byte) roleLock.ordinal());
        // 0.1.11.445: during a focus the order it goes back to is the one that is kept
        Standing keep = order == WingmanOrder.FOCUS ? resume : new Standing(order, orderPos, ward);
        if (keep == null) return;
        if (keep.order == WingmanOrder.PROTECT && keep.ward != null) {
            tag.putByte("Order", (byte) keep.order.ordinal());
            tag.putUUID("OrderWard", keep.ward);
        }
        if (!keep.order.anchored() || keep.pos == null) return;
        tag.putByte("Order", (byte) keep.order.ordinal());
        tag.putDouble("OrderX", keep.pos.x);
        tag.putDouble("OrderY", keep.pos.y);
        tag.putDouble("OrderZ", keep.pos.z);
    }

    void load(CompoundTag tag) {
        deathGuard = tag.getBoolean("DeathGuard");
        guardUntil = tag.getLong("GuardUntil");
        holdFire = tag.getBoolean("HoldFire");
        fallBackTicks = Math.max(0, tag.getInt("FallBack"));
        roleLock = tag.contains("RoleLock") ? WingmanRole.byId(tag.getByte("RoleLock")) : null;
        WingmanOrder saved = tag.contains("Order") ? WingmanOrder.byId(tag.getByte("Order")) : WingmanOrder.NONE;
        boolean anchored = saved.anchored() && tag.contains("OrderX"), shields = saved == WingmanOrder.PROTECT && tag.hasUUID("OrderWard");
        take(anchored || shields ? saved : WingmanOrder.NONE, anchored ? new Vec3(tag.getDouble("OrderX"), tag.getDouble("OrderY"), tag.getDouble("OrderZ")) : null,
            shields ? tag.getUUID("OrderWard") : null);
        arrived = true;
    }
}
