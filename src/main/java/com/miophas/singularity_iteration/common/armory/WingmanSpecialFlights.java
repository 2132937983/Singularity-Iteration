// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.V3;
import com.miophas.singularity_iteration.common.armory.mind.Tow;
import com.miophas.singularity_iteration.common.armory.mind.Fall;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.network.PacketDistributor;

/** The flights that are no duty (0.1.11.422, out of WingmanEntity): flown by its owner, the rescue of a falling owner, the Clean Slate climb, and the places of a squad finisher. */
public final class WingmanSpecialFlights {
    private final WingmanEntity self;

    WingmanSpecialFlights(WingmanEntity self) { this.self = self; }

    // ---- remote piloting (0.1.11.60, gaze and Iron Man phase P8; WingmanPilot keeps the link)

    /** Pilot speeds (blocks per tick) and acceleration; ticks between two cuts of a blade or a melee weapon at the least. */
    static final double PILOT_SPEED = 0.8, PILOT_SPRINT = 1.6, PILOT_ACCEL = 0.22;
    @Nullable UUID pilot;
    WingmanPilot.Input pilotInput = new WingmanPilot.Input(0, 0, 0, false, 0, 0, false, false);
    private boolean pilotAttackHeld;
    /** 0.1.11.434: ticks until the cut it flies lands: the owner's cuts are the strikes of {@link WingmanMoves} too. */
    private int pilotCut;

    /** 0.1.11.60: the owner flying this Wingman (null: its own AI). */
    @Nullable public UUID pilot() { return pilot; }

    void setPilot(@Nullable UUID who) {
        pilot = who;
        pilotCut = 0;
        self.target = null;
        self.duty.clearOrder();
        pilotInput = new WingmanPilot.Input(0, 0, 0, false, self.gaze.facing(), self.getXRot(), false, false);
    }

    void pilotInput(WingmanPilot.Input input) { pilotInput = input; }

    /** One tick flown by the owner: look, move along the look, attack, boost. */
    void tickPiloted() {
        WingmanPilot.Input in = pilotInput;
        self.gaze.setYaw(in.yaw());
        self.setXRot(in.pitch());
        Vec3 look = Vec3.directionFromRotation(in.pitch(), in.yaw());
        double yaw = Math.toRadians(in.yaw());
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 want = look.scale(in.forward()).add(right.scale(in.strafe())).add(0, in.vertical(), 0);
        if (want.lengthSqr() > 1.0E-4) want = want.normalize().scale(in.sprint() ? PILOT_SPRINT : PILOT_SPEED);
        self.setDeltaMovement(WingmanFlight.accelerate(self.getDeltaMovement(), want, PILOT_ACCEL));
        if (self.horizontalCollision) self.setDeltaMovement(self.getDeltaMovement().add(0, 0.2, 0));
        if (in.use() && self.helm.boostCooldown == 0) self.helm.boost(look);
        boolean pressed = in.attack() && !pilotAttackHeld;
        pilotAttackHeld = in.attack();
        if (pilotCut > 0 && --pilotCut == 0) self.melee.pilotBlow(aimed(look, 3.5));
        else if (in.attack()) pilotAttack(look, pressed);
    }

    /** The creature in the crosshair within {@code range}, or null. */
    @Nullable
    private LivingEntity aimed(Vec3 look, double range) {
        Vec3 eye = self.getEyePosition(), end = eye.add(look.scale(range));
        var hit = ProjectileUtil.getEntityHitResult(self.level(), self, eye, end, self.getBoundingBox().expandTowards(look.scale(range)).inflate(1),
            e -> e instanceof LivingEntity l && l.isAlive() && !(e instanceof WingmanEntity) && !WingmanFriendly.spares(self.owner, l));   // 0.1.11.307 (S8)
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    /** Attack along the look: a shot, a blade input (on each press) or a melee strike. */
    private void pilotAttack(Vec3 look, boolean pressed) {
        if (self.combat.attackCooldown > 0) return;
        ItemStack weapon = self.getMainHandItem();
        switch (self.combat.weaponKind()) {
            case RANGED -> {
                Vec3 muzzle = self.getEyePosition().add(look.scale(0.6));
                int cooldown = self.guns.fire(weapon, look.scale(20), null);
                if (cooldown >= 0) {
                    self.count(WingmanEntity.DATA_SHOTS);
                    self.combat.attackCooldown = Math.max(2, cooldown);
                    self.show(WingmanEntity.DATA_FIRE_CD, self.combat.attackCooldown);
                    self.upkeep.wear(weapon, EquipmentSlot.MAINHAND, 1);
                } else {
                    self.combat.attackCooldown = 10;
                    self.upkeep.tellEmpty(weapon);
                }
            }
            case BLADE -> {
                if (!pressed) return;   // each click is one input, as for a player (the combo windows decide)
                if (SlashBladeCombat.attack(self, aimed(look, 4.5)) != null) self.slash(WingmanEntity.SLASH_COMBO);
                self.combat.attackCooldown = 2;
            }
            default -> {
                pilotCut = self.melee.pilotStrike();
            }
        }
    }

    // ---- the Clean Slate protocol (0.1.11.59, gaze and Iron Man phase P7; WingmanCleanSlate)

    /** Ticks left until this Wingman bursts (-1: none). */
    int cleanSlate = -1;

    @Nullable private Vec3 slateSlot, slateCentre;

    /** 0.1.11.59: climb for {@code ticks}, then burst into a firework; the suit goes home. */
    void cleanSlate(int ticks) { cleanSlate(ticks, null, null); }

    /** 0.1.11.64: climb to {@code slot} in the ring about {@code centre}, burst after {@code ticks}; the suit goes home. */
    void cleanSlate(int ticks, @Nullable Vec3 slot, @Nullable Vec3 centre) {
        if (self.swap.running()) self.swap.flushSwap();
        rescue = WingmanRescue.Danger.NONE;
        self.duty.clearOrder();
        self.target = null;
        slateSlot = slot;
        slateCentre = centre;
        cleanSlate = Math.max(1, ticks);
    }

    /** 0.1.11.59: true while this Wingman climbs for the Clean Slate protocol. */
    public boolean cleaningSlate() { return cleanSlate >= 0; }

    void tickCleanSlate() {
        Vec3 v = self.getDeltaMovement();
        if (slateSlot != null) {
            // 0.1.11.64: into the ring, then hold there facing its centre
            Vec3 to = slateSlot.subtract(self.position());
            Vec3 want = to.scale(0.25);
            if (want.length() > 1.6) want = want.normalize().scale(1.6);
            self.setDeltaMovement(WingmanFlight.accelerate(v, want, 0.4));
            if (slateCentre != null && to.lengthSqr() < 4) self.gaze.face(slateCentre);
        } else {
            // straight up, faster and faster, the boot thrusters roaring
            self.setDeltaMovement(v.x * 0.8, Math.min(1.4, Math.max(0.2, v.y) + 0.08), v.z * 0.8);
            self.setXRot(-60);
        }
        if (--cleanSlate > 0) return;
        if (self.level() instanceof ServerLevel world) {
            Vec3 at = self.position().add(0, 1.0, 0);
            var burst = new WingmanCleanSlate.Burst(at, WingmanCleanSlate.burst(WingmanCleanSlate.colours(
                List.of(self.getItemBySlot(EquipmentSlot.CHEST), self.getItemBySlot(EquipmentSlot.HEAD), self.getItemBySlot(EquipmentSlot.LEGS), self.getItemBySlot(EquipmentSlot.FEET)))));
            for (ServerPlayer p : world.players())   // only clients with the channel (a vanilla client or a test player has none)
                if (p.distanceToSqr(at) < 256 * 256 && p.connection != null && p.connection.hasChannel(WingmanCleanSlate.Burst.TYPE))
                    PacketDistributor.sendToPlayer(p, burst);
            // 0.1.11.64: a deep blast under the crack; the pieces fly home in straight lines (copies: the items go by secure())
            self.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 6.0F, 0.5F);
            self.sound(at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, 6.0F, 0.8F);
            Vec3 home = ArmoryPieceEntity.homeTarget(world, self.armory, at);
            for (ArmoryPiece p : ArmoryPiece.VALUES) {
                ItemStack stack = self.getItemBySlot(p.slot);
                if (stack.isEmpty()) continue;
                Vec3 from = ArmoryFlight.dockPoint(self, 1.0F, p);
                int ticks = Math.max(14, Math.min(60, (int) (from.distanceTo(home) / 1.6)));
                world.addFreshEntity(ArmoryPieceEntity.straight(world, self, stack.copy(), p, from, home, ticks));
            }
        }
        cleanSlate = -1;
        self.homeward.secure();     // the suit goes home (the Armory, else the owner's inventory)
        self.discard();
    }

    // ---- emergency rescue (0.1.11.56, gaze and Iron Man phase P4; WingmanRescue picks the Wingman)

    /** Ticks a falling owner is held after the catch, and the most ticks a rescue flight lasts. */
    static final int CATCH_HOLD = 10, RESCUE_TICKS = 100;
    /** Distance at which the owner is caught. */
    static final double CATCH_REACH = 1.8;
    private WingmanRescue.Danger rescue = WingmanRescue.Danger.NONE;
    private int rescueTicks, holdTicks;
    /** 0.1.11.450: how fast the two still come down. */
    private double sinks;

    /** Where it could catch {@code player}, who falls towards the ground at {@code floor}; null: not before that ground. */
    @Nullable
    Fall.Meet meets(ServerPlayer player, double floor) {
        return Fall.meet(WingmanGround.v3(self.position()), WingmanGround.v3(self.getDeltaMovement()), self.helm.rushing(), WingmanGround.v3(player.position()), falls(player),
            Fall.Law.PLAYER, floor, CATCH_REACH, Fall.AHEAD);
    }

    private static V3 falls(ServerPlayer player) {
        Vec3 v = player.getDeltaMovement();
        return new V3(v.x, WingmanRescue.sinkSpeed(player), v.z);
    }
    private long lastRescue = Long.MIN_VALUE / 2;

    /** 0.1.11.56: true while this Wingman flies a rescue. */
    public boolean rescuing() { return rescue != WingmanRescue.Danger.NONE; }

    /** 0.1.11.450: the game time it may fly another rescue at. */
    long rescueReady() { return Math.max(0, lastRescue + WingmanRescue.COOLDOWN); }
    void rescueReady(long at) { lastRescue = at - WingmanRescue.COOLDOWN; }

    /** 0.1.11.445: it goes home or was shot down: another may rescue the owner. */
    void endRescue() {
        rescue = WingmanRescue.Danger.NONE;
        self.tow.idle();
    }

    /** 0.1.11.56: true when this Wingman can be sent on a rescue for {@code danger} now. */
    boolean canRescue(long now, WingmanRescue.Danger danger) {
        if (self.state() != WingmanEntity.ACTIVE || self.homeward.secured || rescuing() || self.swap.running() || self.passage.running() || pilot != null || now - lastRescue < WingmanRescue.COOLDOWN) return false;
        return danger != WingmanRescue.Danger.LOW_HEALTH || armourPieces() >= 2;   // near death it brings a suit
    }

    private int armourPieces() {
        int n = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) if (p.isArmor() && !self.getItemBySlot(p.slot).isEmpty()) n++;
        return n;
    }

    /** 0.1.11.56: starts a rescue of the owner. */
    void startRescue(WingmanRescue.Danger danger, ServerPlayer player) {
        lastRescue = self.level().getGameTime();
        self.duty.clearOrder();
        self.duty.deathGuard = false;
        self.target = null;
        if (danger == WingmanRescue.Danger.LOW_HEALTH) {
            // near death: the suit comes to the owner at once
            if (self.swap.suitUp(player) == null) WingmanCallouts.say(self, WingmanCallouts.Kind.RESCUE_SUIT);
            return;
        }
        rescue = danger;
        rescueTicks = 0;
        holdTicks = 0;
        self.count(WingmanEntity.DATA_BOOSTS);
        self.sound(mio_icif_sounds.WINGMAN_BOOST.get(), 1.0F, 0.8F);
        WingmanCallouts.say(self, WingmanCallouts.Kind.RESCUING, this::rescuing);
    }

    /** One tick of a fall rescue: race to the owner, catch them, hold them, then swap suits when they wear less armour. */
    void tickRescue(@Nullable ServerPlayer player, boolean ownerHere) {
        if (!ownerHere || ++rescueTicks > RESCUE_TICKS || holdTicks == 0 && player.onGround()) { endRescue(); return; }
        self.gaze.face(player.getEyePosition());
        if (holdTicks == 0) {
            // 0.1.11.450: by the law it flies by, with what it can give for a few seconds: it was moved at whatever speed it took, and
            // came through anything; it has to fall with them before it can hold them
            V3 at = WingmanGround.v3(player.position()), fall = falls(player);
            boolean there = self.distanceTo(player) <= CATCH_REACH;
            if (!there || WingmanGround.v3(self.getDeltaMovement()).dist(fall) > Tow.SLIPS * 1.4) {
                self.show(WingmanEntity.DATA_LINE, WingmanTow.pack(WingmanTow.DIVES, player.getId()));
                self.helm.rush(Tow.after(at.add(0, -0.4, 0), fall, Fall.Law.PLAYER), player.position(), player);
                self.gaze.face(player.getEyePosition());
            } else {
                holdTicks = CATCH_HOLD;
                self.show(WingmanEntity.DATA_LINE, WingmanTow.pack(WingmanTow.ARMS, player.getId()));
                sinks = Math.min(0, (fall.y() + self.getDeltaMovement().y) / 2);
                self.log.savedOwner();
                WingmanCallouts.say(self, WingmanCallouts.Kind.CAUGHT, () -> !self.isRemoved() && player.isAlive());
                self.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.WINGMAN_CATCH.get(), SoundSource.PLAYERS, 1.0F, 0.9F);
                holdOwner(player);
            }
            return;
        }
        if (player.onGround() && sinks < 0) {      // the ground was there first: what is left of the fall is what it is
            endRescue();
            return;
        }
        holdOwner(player);
        if (sinks < 0 || --holdTicks > 0) return;
        endRescue();
        // caught: the owner gets the suit when they wear less armour than the Wingman
        if (WingmanRescue.armourPieces(player) < armourPieces() && armourPieces() >= 2 && self.swap.suitUp(player) == null)
            WingmanCallouts.say(self, WingmanCallouts.Kind.RESCUE_SUIT);
    }

    /**
     * Holds the caught owner, the Wingman under them. 0.1.11.450: their fall is slowed, not switched off: the two stop a few blocks
     * farther down, and a catch right above the ground leaves some of the fall.
     */
    private void holdOwner(ServerPlayer player) {
        sinks = Tow.slowed(sinks);
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x * 0.7, sinks, v.z * 0.7);
        player.hurtMarked = true;
        player.fallDistance = (float) Tow.height(sinks);
        if (sinks > -Tow.EASY && !player.hasEffect(MobEffects.SLOW_FALLING)) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false, true));
        Vec3 under = player.position().add(0, -1.2, 0).subtract(self.position());
        self.setDeltaMovement(under.scale(0.5).add(0, sinks, 0));
    }

    // ---- 0.1.11.311 (P8): the squad finisher moves the Wingman

    private Vec3 finisherPost = Vec3.ZERO;
    @Nullable private LivingEntity finisherFace;
    int finisherTicks;

    /** For {@code ticks}, the Wingman dives to {@code post} (fast, flying) and faces {@code face}; the finisher calls it each step. */
    void finisherMove(Vec3 post, @Nullable LivingEntity face, int ticks) {
        finisherPost = post;
        finisherFace = face;
        finisherTicks = Math.max(finisherTicks, ticks);
    }

    /**
     * 0.1.11.318 (T1): this Wingman's own strike in a squad finisher, for the clients: the vanguard slams, the flanker stabs,
     * the others cut; a gun fires; a blade slashes.
     */
    void finisherStrike(LivingEntity on) {
        self.getLookControl().setLookAt(on, 90, 90);
        switch (self.combat.weaponKind()) {
            case RANGED -> self.count(WingmanEntity.DATA_SHOTS);
            case BLADE -> self.slash(2);
            default -> self.act(finisherAction());
        }
    }

    private WingmanStrikes.Action finisherAction() {
        return self.duty.role == WingmanRole.VANGUARD ? WingmanStrikes.Action.SLAM_IMPACT
            : self.duty.role == WingmanRole.FLANKER ? WingmanStrikes.Action.DASH : WingmanStrikes.Action.MELEE_3;
    }

    /** 0.1.11.428: how many ticks before its damage {@link #finisherStrike} begins, so that the blow is seen to land with it. */
    int finisherLead() {
        return switch (self.combat.weaponKind()) { case RANGED, BLADE -> 0; default -> finisherAction().impact; };
    }

    void tickFinisher() {
        finisherTicks--;
        self.footing.setGround(false);
        Vec3 to = finisherPost.subtract(self.position());
        double d = to.length();
        self.setDeltaMovement(d < 0.05 ? Vec3.ZERO : to.scale(Math.min(1.6, d * 0.45) / d));
        self.hurtMarked = true;
        if (finisherFace != null && finisherFace.isAlive()) {
            self.getLookControl().setLookAt(finisherFace, 60, 60);
            self.target = finisherFace;
        }
    }
}
