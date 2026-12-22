// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.nbt.CompoundTag;
import java.util.List;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import java.util.ArrayList;
import net.minecraft.world.entity.monster.Creeper;

/** What a Wingman is there for (0.1.11.422, out of WingmanEntity): its mode, an order, the guard of the place where its owner died, the role in the squad, cease fire and retreat. */
public final class WingmanDuty {
    private final WingmanEntity self;

    WingmanDuty(WingmanEntity self) { this.self = self; }

    int deflectCooldown;
    // 0.1.10.2 quantum command (saved): an order anchors the Wingman at a point instead of the owner (see WingmanOrder)
    WingmanOrder order = WingmanOrder.NONE;
    @Nullable Vec3 orderPos;
    // not saved: the focus target and the age of the order
    private int orderTarget = -1, orderAge;

    /** 0.1.10.2: the current order ({@link WingmanOrder#NONE} without one). */
    public WingmanOrder order() { return order; }
    /** 0.1.10.2: the point of an anchored order, else null. */
    @Nullable public Vec3 orderPos() { return orderPos; }
    /** 0.1.10.2: entity id of the focus target (-1 none). */
    public int orderTargetId() { return orderTarget; }

    /**
     * 0.1.10.2: gives an order. {@code pos}: the point of an anchored order (null: where the Wingman
     * is now); {@code focus}: the target of a focus order (a focus order without a target is no order).
     */
    public void order(WingmanOrder order, @Nullable Vec3 pos, @Nullable LivingEntity focus) {
        if (order == WingmanOrder.FOCUS && focus == null) order = WingmanOrder.NONE;
        deathGuard = false;   // 0.1.11.43: an order of the owner ends the guard of the place of death
        this.order = order;
        this.orderPos = order.anchored() ? (pos != null ? pos : self.position()) : null;
        this.orderTarget = order == WingmanOrder.FOCUS ? focus.getId() : -1;
        orderAge = 0;
        self.target = order == WingmanOrder.FOCUS ? focus : null;
        self.guns.station = null;
        fallBackTicks = 0;   // 0.1.11.310 (audit P4): a new order ends a retreat
    }

    /** 0.1.10.2 "form up": the order ends and the tactical mode applies again. */
    public void clearOrder() {
        deathGuard = false;
        fallBackTicks = 0;   // 0.1.11.310: forming up ends a retreat
        order = WingmanOrder.NONE;
        orderPos = null;
        orderTarget = -1;
        self.target = null;
        self.guns.station = null;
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

    // ---- its own judgment (0.1.11.427)
    //
    // One behaviour in place of the modes offensive, dispersal and escort: the owner no longer picks what the Wingman can see for
    // itself. In this order: stop what flies at the owner; break off when badly hurt (tickWithdraw, an activity of its own);
    // fight, the threats to the owner first and pulling the crowd off an owner who is swarmed; else follow.

    void tickAuto(ServerLevel world, ServerPlayer player) {
        // 0.1.11.305 (A2): the guard of the squad stays by the owner; 0.1.11.426: while nothing goes for the owner, an automatic
        // guard fights too, near the owner (it only looked on)
        boolean guard = role == WingmanRole.GUARD;
        if (guard && (lockedRole() != null || ownerThreatened(player))) { tickClose(world, player); return; }
        // anyone in reach stops a projectile (before, only an escort or the guard did: a squad of three let them all through);
        // one with nothing else to do flies at it
        if (intercept(world, player, self.target == null)) return;
        if (holdFire) { self.target = null; self.footing.idle(self.formation.place(player), player, false); return; }   // 0.1.11.310 (audit P4): cease fire
        // 0.1.11.311 (P9): longer in a boss fight; 0.1.11.432: a guard goes that far too while the stance of what the squad fights is broken
        LivingEntity down = guard ? WingmanStance.rushed(player) : null;
        if (down != null) self.target = down;
        double leash = guard && down == null ? GUARD_LEASH : WingmanBoss.leash(player);
        if (self.targeting.newCall(player) || self.targeting.due(5) || self.targeting.lost(self.target, player, leash)) {
            // 0.1.9.1: threat scoring (owner's call, fusing creepers, attackers, hunters, focus fire)
            self.target = WingmanTactics.select(self, player, player.position(), WingmanConfig.scanRange() * self.targeting.scanFactor(),
                self.targeting.valid(self.target, player, leash) ? self.target : null, e -> self.targeting.valid(e, player, leash));
        }
        if (self.target != null) {
            if (!guard && self.targeting.due(10)) self.targeting.relieve(player);
            self.combat.engage(self.target, player);
        } else self.footing.idle(self.formation.place(player), player, false);
    }

    /** 0.1.11.426: blocks from the owner within which the squad's guard joins a fight; ticks it stays by the owner after a threat. */
    static final double GUARD_LEASH = 16;
    static final int GUARD_STAYS = 60;
    private int threatenedAt = -GUARD_STAYS;

    /** 0.1.11.426: something goes for the owner (a mob near, a blow, a projectile), or did in the last {@link #GUARD_STAYS} ticks. */
    private boolean ownerThreatened(ServerPlayer player) {
        if (self.targeting.nearestThreat(player) != null || player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() < GUARD_STAYS
            || self.targeting.due(5) && self.targeting.hunterOf(player, 10) != null) threatenedAt = self.tickCount;
        return self.tickCount - threatenedAt < GUARD_STAYS;
    }

    private int interceptedAt = Integer.MIN_VALUE / 2;

    boolean interceptedWithin(int ticks) { return self.tickCount - interceptedAt < ticks; }

    /** Shoots down a projectile that flies at the owner within its reach; with {@code chase} it goes for one farther off. True when that took the tick. */
    private boolean intercept(ServerLevel world, ServerPlayer player, boolean chase) {
        Projectile threat = deflectCooldown > 0 || interceptCharge < 1 ? null : self.targeting.nearestThreat(player);   // 0.1.11.304 (C4): the charge
        if (threat == null) return false;
        double radius = WingmanSuitSynergy.interceptRadius(self);
        if (self.distanceToSqr(threat) > radius * radius) {
            if (!chase) return false;
            self.gaze.faceSmooth(threat.position(), 60);
            self.helm.steer(threat.position(), WingmanHelm.COMBAT * 1.3, player);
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
        if (intercept(world, player, true)) return;
        if (holdFire) self.target = null;   // 0.1.11.310: cease fire (projectiles at the owner are still shot down)
        else if (self.targeting.due(5) || self.targeting.lost(self.target, player, 10)) {
            // 0.1.9.1: only the threats at the owner (attackers, hunters, creepers within 10 blocks)
            self.target = WingmanTactics.select(self, player, player.position(), 10, self.targeting.valid(self.target, player, 10) ? self.target : null,
                e -> self.targeting.valid(e, player, 10) && (e instanceof Mob m && (m.getTarget() == player || m.getTarget() == self)   // 0.1.11.307 (C2)
                    || e == player.getLastHurtByMob()
                    || e instanceof Creeper && e.distanceTo(player) < 7));
            // 0.1.8.4: body-block a hostile that closes in on the owner, even before it strikes
            if (self.target == null) self.target = self.targeting.hunterOf(player, 6 * self.modules.hunt());   // 0.1.11.312 (P6): threat sensor
        }
        if (self.target != null) self.combat.engage(self.target, player);
        else self.footing.idle(self.formation.place(player), player, false);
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
    private boolean withdrawn, chased;
    private static final double CHASED_FROM = 10;

    /** True while it keeps out of the fight because it is badly hurt. */
    public boolean withdrawing() { return withdrawn; }

    /** Keeps by the owner while it is badly hurt (or would not live through another blow like the last), unless the owner is as badly off; a squadmate takes the mobs that are on it. */
    boolean tickWithdraw(ServerPlayer player) {
        boolean before = withdrawn;
        float health = self.getHealth(), max = self.getMaxHealth();
        boolean bad = health < max * WITHDRAWN_UNTIL && (before || health < max * WITHDRAW_AT || health <= self.lastBlow);
        withdrawn = bad && self.mode() == WingmanMode.AUTO && !busy() && player.getHealth() >= player.getMaxHealth() * WingmanTactics.OWNER_LOW;
        if (!withdrawn) return false;
        if (!before) {
            self.targeting.assist = null;
            self.guns.station = null;
            self.targeting.handOver(player);
        }
        if (self.level() instanceof ServerLevel world && intercept(world, player, false)) return true;
        // with an enemy near the owner it keeps over their heads (at its place by the owner what had followed it shot it down)
        if (!before || self.targeting.due(5)) chased = !self.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CHASED_FROM), m -> m instanceof Enemy && m.isAlive()).isEmpty();
        if (chased) {
            self.target = null;
            self.helm.steer(self.formation.place(player).add(0, WingmanSpace.headroom(player.level(), player), 0), WingmanHelm.COMBAT, player);
        } else fallBack(player);
        return true;
    }

    // ---- orders (0.1.10.2)

    /** Height of the hold point above the order point, and the spread of the squad around it. */
    private static final double ORDER_HEIGHT = 2.6, ORDER_SPREAD = 2.4;

    /**
     * An order: FOCUS chases its target anywhere in the dimension (within the focus range) and
     * ends when the target is down. MOVE flies to the point (no fighting on the way), then guards it
     * like HOLD: the squad spreads on a small ring above the point and engages the hostile creatures
     * within the hold radius. SUPPRESS patrols a ring above the area and engages everything in the
     * suppression radius. The owner leash and the catch-up jump do not apply.
     */
    void tickOrder(ServerLevel world, ServerPlayer player) {
        orderAge++;
        if (order == WingmanOrder.FOCUS) {
            Entity e = world.getEntity(orderTarget);
            if (!(e instanceof LivingEntity focus) || !focusValid(focus, player)) {
                clearOrder();
                return;
            }
            self.target = focus;
            self.combat.engage(focus, player);
            return;
        }
        Vec3 anchor = orderPos != null ? orderPos : self.position();
        boolean suppress = order == WingmanOrder.SUPPRESS;
        double radius = suppress ? QuantumConfig.suppressRadius()
            : QuantumConfig.holdRadius();
        Vec3 post;
        if (suppress) {
            double a = orderAge * 0.025 + self.slot * Math.PI * 2 / self.slotCount;
            post = anchor.add(Math.cos(a) * radius * 0.65, 5.0, Math.sin(a) * radius * 0.65);
        } else {
            double a = self.slot * Math.PI * 2 / self.slotCount;
            double spread = self.slotCount > 1 ? ORDER_SPREAD : 0;
            post = anchor.add(Math.cos(a) * spread, ORDER_HEIGHT, Math.sin(a) * spread);
        }
        if (self.ground()) post = self.footing.groundPost(post, player);   // 0.1.11.226 (G3): on foot the post is on the floor
        boolean travelling = order == WingmanOrder.MOVE && self.target == null && self.position().distanceToSqr(post) > 6 * 6;
        if (holdFire) self.target = null;   // 0.1.11.310: cease fire holds the place without shooting (a focus order still fights)
        else if (!travelling && (self.tickCount % 5 == 0 || !guards(self.target, player, anchor, radius + 6))) {
            self.target = WingmanTactics.select(self, player, anchor, radius, guards(self.target, player, anchor, radius + 6) ? self.target : null,
                e -> guards(e, player, anchor, radius + 6), anchor);
        }
        if (self.target != null && !travelling) self.combat.engage(self.target, player);
        else if (travelling || suppress) self.helm.steer(post, travelling ? WingmanHelm.COMBAT : WingmanHelm.CRUISE, player);
        else self.footing.idle(post, player, true);   // 0.1.10.11: a quiet HOLD / arrived MOVE post sets down
    }

    /** A valid target near the order point (the owner leash does not apply). */
    private boolean guards(@Nullable LivingEntity e, ServerPlayer player, Vec3 anchor, double radius) {
        return e != null && e.isAlive() && e.level() == self.level() && !e.isRemoved() && e != player
            && !(e instanceof Player) && !(e instanceof WingmanEntity) && e.distanceToSqr(anchor) < radius * radius
            && !player.isAlliedTo(e) && !WingmanFriendly.spares(self.owner, e);   // 0.1.11.307 (S8)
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
    boolean busy() {
        return order != WingmanOrder.NONE || deathGuard || self.swap.running() || self.special.rescuing() || self.special.cleanSlate >= 0;
    }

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

    /** The standing orders for the squad view: 1 cease fire, 2 retreating, 4 role set by the owner; bits 3-5 the rank. */
    byte commandFlags() {
        return (byte) ((holdFire ? 1 : 0) | (fallBackTicks > 0 ? 2 : 0) | (lockedRole() != null ? 4 : 0) | self.rank() << 3 | (self.upkeep.departingSet ? 64 : 0));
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
        if (!order.anchored() || orderPos == null) return;
        tag.putByte("Order", (byte) order.ordinal());
        tag.putDouble("OrderX", orderPos.x);
        tag.putDouble("OrderY", orderPos.y);
        tag.putDouble("OrderZ", orderPos.z);
    }

    void load(CompoundTag tag) {
        deathGuard = tag.getBoolean("DeathGuard");
        guardUntil = tag.getLong("GuardUntil");
        holdFire = tag.getBoolean("HoldFire");
        fallBackTicks = Math.max(0, tag.getInt("FallBack"));
        roleLock = tag.contains("RoleLock") ? WingmanRole.byId(tag.getByte("RoleLock")) : null;
        WingmanOrder saved = tag.contains("Order") ? WingmanOrder.byId(tag.getByte("Order")) : WingmanOrder.NONE;
        boolean anchored = saved.anchored() && tag.contains("OrderX");
        order = anchored ? saved : WingmanOrder.NONE;
        orderPos = anchored ? new Vec3(tag.getDouble("OrderX"), tag.getDouble("OrderY"), tag.getDouble("OrderZ")) : null;
    }
}
