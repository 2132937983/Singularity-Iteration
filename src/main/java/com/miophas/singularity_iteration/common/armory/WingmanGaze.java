// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where a Wingman looks (0.1.11.422, out of WingmanEntity): the head first, the body after it, the stare at a new enemy and the watch over its sector. */
public final class WingmanGaze {
    private final WingmanEntity self;

    WingmanGaze(WingmanEntity self) { this.self = self; }

    /** 0.1.11.52 (P0): ticks of the stare at a newly locked enemy, the rest between two stares, the head turn in a fight. */
    static final int GLARE = 6, GLARE_REST = 40;
    static final float GAZE_TURN = 45.0F;
    int glareTicks, lastGlare = -GLARE_REST;

    /** 0.1.11.52: ticks of the stare left (0 when none). */
    int glareTicks() { return glareTicks; }

    /** Degrees between the current look and the direction to {@code at}. */
    double facingError(Vec3 at) {
        Vec3 d = at.subtract(self.getEyePosition());
        float yaw = yawOf(d);
        float pitch = pitchOf(d);
        return Math.abs(Mth.wrapDegrees(yaw - facing())) + Math.abs(pitch - self.getXRot());
    }

    /** Turns toward {@code at} by at most {@code maxStep} degrees per tick (no snapping). */
    void faceSmooth(Vec3 at, float maxStep) {
        Vec3 d = at.subtract(self.getEyePosition());
        float yaw = yawOf(d);
        float pitch = pitchOf(d);
        float dy = Mth.clamp(Mth.wrapDegrees(yaw - facing()), -maxStep, maxStep);
        setYaw(facing() + dy);
        self.setXRot(self.getXRot() + Mth.clamp(pitch - self.getXRot(), -maxStep, maxStep));
    }

    /** Without a target the Wingman looks where it flies, or slowly the way its owner looks when it hovers. */
    void faceFlight(Vec3 v, @Nullable ServerPlayer player) {
        if (self.target != null) return;
        if (v.horizontalDistanceSqr() > 0.02) faceSmooth(self.getEyePosition().add(v.x, 0, v.z), 20);
        else if (player != null) watch(player, WingmanPoise.TURN_WATCH);   // 0.1.11.323 (B3): it turned with the owner's view
    }

    // ---- the watch (0.1.11.323, escort audit B3, decision "outward sectors")
    //
    // A Wingman that hovers or stands at its place looks out along its own sector, outward from the formation (front pair 30
    // degrees off the heading, outer pair 75), and sweeps its head 25 degrees to each side with pauses; an untargeted hostile
    // within 16 blocks turns its head at once; every 8 to 15 seconds it looks back at its owner for half a second.

    private int watchThreatId = -1, watchScanAt, ownerLookUntil = -1, ownerLookAt = -1;

    void watch(ServerPlayer player, float rate) {
        if (self.tickCount >= watchScanAt) {
            watchScanAt = self.tickCount + WingmanPoise.THREAT_SCAN;
            LivingEntity near = null;
            double best = WingmanPoise.THREAT_RANGE * WingmanPoise.THREAT_RANGE;
            for (Mob m : self.level().getEntitiesOfClass(Mob.class,
                    self.getBoundingBox().inflate(WingmanPoise.THREAT_RANGE), e -> e instanceof Enemy && e.isAlive())) {
                double d = m.distanceToSqr(self);
                if (d < best && self.hasLineOfSight(m)) { best = d; near = m; }
            }
            watchThreatId = near == null ? -1 : near.getId();
        }
        if (ownerLookAt < 0) ownerLookAt = self.tickCount + WingmanPoise.OWNER_LOOK_MIN + self.getRandom().nextInt(WingmanPoise.OWNER_LOOK_MAX - WingmanPoise.OWNER_LOOK_MIN);
        if (self.tickCount >= ownerLookAt) {
            ownerLookUntil = self.tickCount + WingmanPoise.OWNER_LOOK_TICKS;
            ownerLookAt = self.tickCount + WingmanPoise.OWNER_LOOK_MIN + self.getRandom().nextInt(WingmanPoise.OWNER_LOOK_MAX - WingmanPoise.OWNER_LOOK_MIN);
        }
        Entity threat = watchThreatId < 0 ? null : self.level().getEntity(watchThreatId);
        float want, pitch = self.getXRot() * 0.8F;
        if (threat != null && threat.isAlive()) {
            Vec3 d = threat.getEyePosition().subtract(self.getEyePosition());
            want = yawOf(d);
            pitch = pitchOf(d);
            rate = WingmanPoise.TURN_THREAT;
        } else if (self.tickCount < ownerLookUntil) {
            Vec3 d = player.getEyePosition().subtract(self.getEyePosition());
            want = yawOf(d);
        } else {
            float heading = Float.isNaN(self.formation.formationYaw) ? player.getYRot() : self.formation.formationYaw;
            want = WingmanPoise.watchYaw(heading, self.slot, self.level().getGameTime());
        }
        setYaw(facing() + Mth.clamp(Mth.wrapDegrees(want - facing()), -rate, rate));
        self.setXRot(Mth.clamp(pitch, -60, 60));
    }

    /** The yaw and the pitch, degrees, along {@code d}. */
    static float yawOf(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }

    static float pitchOf(Vec3 d) { return (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))); }

    void face(Vec3 at) {
        Vec3 d = at.subtract(self.getEyePosition());
        setYaw(yawOf(d));
        self.setXRot(pitchOf(d));
    }

    /**
     * The way the Wingman looks and aims (its head). 0.1.11.47 (motion audit M4): the head turns first, the body follows at
     * {@link #BODY_TURN} degrees per tick (before, both snapped together, up to 45 degrees in a tick of combat).
     */
    float facing() { return self.yHeadRot; }

    /** Most degrees per tick the body turns after the head. */
    static final float BODY_TURN = 18.0F;

    /** 0.1.11.52 (P0): most degrees between the head and the body (the body is pulled along beyond it). */
    static final float NECK = 75.0F;

    void setYaw(float yaw) {
        self.yHeadRot = yaw;
        float body = self.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - self.getYRot()), -BODY_TURN, BODY_TURN);
        float neck = Mth.wrapDegrees(yaw - body);
        if (Math.abs(neck) > NECK) body = yaw - Math.copySign(NECK, neck);
        self.setYRot(body);
        self.yBodyRot = body;
    }
}
