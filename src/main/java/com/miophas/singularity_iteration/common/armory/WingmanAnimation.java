// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import java.util.function.BooleanSupplier;

/** The client's view of a Wingman (0.1.11.422, out of WingmanEntity): what its pose, its effects and its sounds read, filtered once per tick and read with the partial tick. */
public final class WingmanAnimation {
    private final WingmanEntity self;

    WingmanAnimation(WingmanEntity self) { this.self = self; }

    // ------------------------------------------------------------------ client effects

    // 0.1.10.11 client animation state: the flight factor and the landing blend are filtered per
    // tick and read with the partial tick (before, the lean and the arms jumped at every tick with
    // the raw speed of the last tick).
    float flight, flightO, land, landO;
    // 0.1.10.13: combat (a target is locked: the weapon guard, the aim) and the recoil of firing, both
    // filtered per tick like the flight factor; the recoil holds while shots keep coming, so a fast gun
    // gives a steady braced pose instead of a kick every 2 ticks
    float combat, combatO, recoil, recoilO;
    // 0.1.11.434: the velocity in the body frame (ahead, right, up), its change along the ground, the turn rate, and the body on its springs
    private float ahead, aheadO, right, rightO, up, upO, speed, push, pushO, turn, turnO;
    private final WingmanBearing.Sense sense = new WingmanBearing.Sense();
    private final WingmanBearing.Body body = new WingmanBearing.Body();
    private int seenBoosts = Integer.MIN_VALUE, boostAt = -100;
    /** 0.1.11.51 (F2): the smoothed weight of the high-speed pose, and its smoothing per tick. */
    private float prone, proneO;
    static final float PRONE_SMOOTH = 0.12F;
    // 0.1.11.47 (M4): the ticks of the last touchdown and take-off (the cushion, the push-off)
    private boolean wasDown;
    private int landedAt = -100;
    /** Smoothing per tick of the velocity and of the turn rate; the springs of the body do the rest. */
    public static final float MOVE_SMOOTH = 0.6F, TURN_SMOOTH = 0.35F;
    // 0.1.11.323 (escort B2): the ready-hover weight, the station-keeping corrections (start, side, count, next), the brace
    float ready, readyO, brace, braceO;
    private int joltAt = -1000, joltSide = 1, nextJolt = -1;
    private long joltN;
    int seenShots = Integer.MIN_VALUE, lastShot = -100, shotCooldown = 20;
    /** The recoil holds this many ticks after a shot (a gun firing faster keeps a steady braced pose). */
    private static final int RECOIL_HOLD = 8;

    // 0.1.11.52 (P0, decision three A): the idle glances of this Wingman (client), spaced from the other Wingmen's
    final WingmanGlance glance = new WingmanGlance();
    private static final WingmanGlance.Shared GLANCES = new WingmanGlance.Shared();

    /** Client: the idle glance as a head offset {yaw, pitch}, radians (0.1.11.52). */
    public float[] glance(float partialTick) { return glance.offset(partialTick); }

    /** Client: what an idle glance looks at: a creature just hurt, else the nearest one (not a Wingman), or null. */
    @Nullable
    private float[] glancePick() {
        if (self.getRandom().nextFloat() < 0.3F) return null;   // now and then just a look round
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(12),
                e -> e != self && e.isAlive() && !(e instanceof WingmanEntity))) {
            double score = self.distanceToSqr(e) - (e.hurtTime > 0 ? 1000 : 0);
            if (score < bestScore) { bestScore = score; best = e; }
        }
        if (best == null) return null;
        Vec3 d = best.getEyePosition().subtract(self.getEyePosition());
        float yaw = Mth.wrapDegrees(WingmanGaze.yawOf(d) - self.yBodyRot);
        float pitch = WingmanGaze.pitchOf(d);
        return new float[]{yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD};
    }

    // 0.1.11.58 (P6): battle damage on the client: sparks below half durability, smoke and an unsteady flight below a quarter
    private int damageLevel;

    /** Client: the damage level of the worst worn armour piece ({@link WingmanPose#damageLevel}). */
    public int damageLevel() { return damageLevel; }

    /** Client: the unsteady flight of a badly damaged suit, {pitch, roll} degrees. */
    public float[] damageShake(float partialTick) {
        return WingmanPose.damageShake(self.tickCount + partialTick, damageLevel, 1 - landBlend(partialTick));
    }

    /** 0.1.11.62: true when the client draws the classic flight effects (set by the client setup; the client option). */
    public static BooleanSupplier CLASSIC_FX = () -> true;

    private void tickDamageFx() {
        if (self.tickCount % 10 == 0) {
            float worst = 1;
            for (ArmoryPiece p : ArmoryPiece.VALUES) {
                ItemStack s = self.getItemBySlot(p.slot);
                if (!p.isArmor() || !WingmanUpkeep.wears(s)) continue;
                worst = Math.min(worst, (s.getMaxDamage() - s.getDamageValue()) / (float) s.getMaxDamage());
            }
            // 0.1.11.318 (T3): the health left counts too (a suit in good repair that has lost most of its health smokes)
            damageLevel = WingmanPose.damageLevel(WingmanTension.worst(self.getHealth() / Math.max(1, self.getMaxHealth()), worst));
        }
        var r = self.getRandom();
        // 0.1.11.318 (T3): low on flight time, the thrusters cough smoke when they cut out
        if (self.lowPower() && !self.landed() && WingmanTension.flickerOff(self.tickCount, self.getId()) && r.nextBoolean())
            self.level().addParticle(ParticleTypes.SMOKE, self.getX(), self.getY() + 0.1, self.getZ(), 0, -0.04, 0);
        if (damageLevel == 0) return;
        if (r.nextFloat() < (damageLevel == 2 ? 0.2F : 0.08F)) {
            double x = self.getX() + (r.nextDouble() - 0.5) * 0.6, y = self.getY() + 0.6 + r.nextDouble(), z = self.getZ() + (r.nextDouble() - 0.5) * 0.6;
            for (int i = 0; i < 3; i++)
                self.level().addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, (r.nextDouble() - 0.5) * 0.3, r.nextDouble() * 0.2, (r.nextDouble() - 0.5) * 0.3);
        }
        if (damageLevel < 2) return;
        Vec3 v = self.getDeltaMovement();
        if (r.nextBoolean())
            self.level().addParticle(ParticleTypes.SMOKE, self.getX() - v.x * 0.5, self.getY() + 1.1, self.getZ() - v.z * 0.5, -v.x * 0.1, 0.03, -v.z * 0.1);
        if (r.nextFloat() < 0.03F) self.level().addParticle(ParticleTypes.FLAME, self.getX(), self.getY() + 0.1, self.getZ(), 0, -0.05, 0);   // a sputtering thruster
    }

    private void tickAnimation() {
        flightO = flight;
        landO = land;
        aheadO = ahead;
        rightO = right;
        upO = up;
        pushO = push;
        proneO = prone;
        turnO = turn;
        combatO = combat;
        recoilO = recoil;
        boolean down = self.landed();
        if (down != wasDown) {
            if (down) landedAt = self.tickCount;
            wasDown = down;
        }
        double dx = self.getX() - self.xo, dz = self.getZ() - self.zo;
        float want = down ? 0 : (float) Mth.clamp(Math.sqrt(dx * dx + dz * dz) * 1.6, 0, 1);
        flight += (want - flight) * 0.2F;
        float[] frame = WingmanPose.bodyFrame(down ? 0 : dx, down ? 0 : dz, self.yBodyRot);
        ahead += (frame[0] - ahead) * MOVE_SMOOTH;
        right += (frame[1] - right) * MOVE_SMOOTH;
        up += ((down ? 0 : (float) (self.getY() - self.yo)) - up) * MOVE_SMOOTH;
        float was = speed;
        speed = Mth.sqrt(ahead * ahead + right * right);
        push += (speed - was - push) * MOVE_SMOOTH;
        // 0.1.11.51 (F2): the high-speed pose comes and goes over about a second
        prone += (WingmanPose.proneTarget(ahead, down ? 0 : 1) - prone) * PRONE_SMOOTH;
        turn += (Mth.wrapDegrees(self.yBodyRot - self.yBodyRotO) - turn) * TURN_SMOOTH;   // slow: a snap turn in combat must not snap the bank
        int boosts = self.boostCount();
        if (boosts != seenBoosts) {
            if (seenBoosts != Integer.MIN_VALUE) { boostAt = self.tickCount; body.boost(); }
            seenBoosts = boosts;
        }
        land += ((down ? 1 : 0) - land) * 0.2F;
        combat += ((self.lockedTargetId() >= 0 ? 1 : 0) - combat) * 0.25F;
        sense.hold = WingmanPose.holdOf(self.getMainHandItem(), SlashBladeCombat.isBlade(self.getMainHandItem()));
        sense.left = self.getMainArm() == HumanoidArm.LEFT;
        int shots = self.shotCount();
        if (shots != seenShots) {
            shotCooldown = Math.max(2, self.getEntityData().get(WingmanEntity.DATA_FIRE_CD));
            if (seenShots != Integer.MIN_VALUE) {
                lastShot = self.tickCount;
                body.shot(sense.hold, shotCooldown, WingmanGunnery.heavyGun(self.getMainHandItem()));
            }
            seenShots = shots;
        }
        recoil += ((self.tickCount - lastShot <= RECOIL_HOLD ? 1 : 0) - recoil) * 0.35F;
        glance.tick(self.level().getGameTime(), (1 - combat) * (1 - flight) * (1 - prone), self.getRandom(), GLANCES, this::glancePick);
        tickPoise();
        sense.shield = self.getOffhandItem().getItem() instanceof ShieldItem && self.mode() == WingmanMode.CLOSE;
        if (self.hurtTime > hurtO) body.hurt(self.getHurtDir());
        hurtO = self.hurtTime;
        // 0.1.11.226 (G3): on foot: the hops, the touch-downs (and how hard), the speed on the floor
        int hopsNow = self.hops();
        if (hopsNow != seenHops) {
            if (seenHops != Integer.MIN_VALUE) { hopAt = self.tickCount; body.hop(hopThrust = (hopsNow & 1) != 0); }
            seenHops = hopsNow;
        }
        boolean onFloor = self.onGround();
        double vy = self.getY() - self.yo;
        if (!onFloor) fallSpeed = Math.max(fallSpeed, -vy);
        if (onFloor && !wasOnFloor) { touchAt = self.tickCount; heavyTouch = fallSpeed > HEAVY_TOUCH; fallSpeed = 0; }
        // 0.1.11.324 (escort C2): the feet climbed a step (a step is a lift of up to 0.6 blocks in one tick, floor to floor)
        if (onFloor && wasOnFloor && vy > STEP_RISE && vy < 0.65 && sinceHop(0) > WingmanKeyframeChoice.JUMP_TICKS) { stepAt = self.tickCount; body.climb(); }
        if (onFloor) fallSpeed = 0;
        wasOnFloor = onFloor;
        float foot = (float) Math.sqrt((self.getX() - self.xo) * (self.getX() - self.xo) + (self.getZ() - self.zo) * (self.getZ() - self.zo));
        footSpeed += (foot - footSpeed) * 0.5F;
        // 0.1.11.324 (C5): a hostile near a guard keeps its eyes up (a scan every half second)
        if ((self.tickCount + self.getId()) % 10 == 0) alert = !self.level().getEntitiesOfClass(Mob.class,
            self.getBoundingBox().inflate(WingmanKeyframeChoice.ALERT_RANGE), m -> m instanceof Enemy && m.isAlive()).isEmpty();
        // 0.1.11.229 (AN1 part 2): the combat actions and the stare at a new lock, for the animations
        int act = self.getEntityData().get(WingmanEntity.DATA_ACTION);
        if (act != seenAction) {
            if (seenAction != Integer.MIN_VALUE) { actionAt = self.tickCount; frozenAtAction = frozen(0); }
            seenAction = act;
        }
        int lock = self.lockedTargetId();
        if (lock != seenLock) {
            if (lock >= 0 && seenLock != Integer.MIN_VALUE) { glareAt = self.tickCount; body.lock(); }
            seenLock = lock;
        }
    }

    int seenAction = Integer.MIN_VALUE, seenLock = Integer.MIN_VALUE, actionAt = -1000, glareAt = -1000;

    /**
     * Ticks since the last combat action started (client), and the tick it started (the animation restarts on a new one).
     * 0.1.11.302: on the animation clock, so a hit-stop holds it.
     */
    public float sinceAction(float partialTick) { return self.tickCount - actionAt + partialTick - (frozen(partialTick) - frozenAtAction); }

    /** Client (0.1.11.428): the strike under way ({@link WingmanMoves}), or null. A SlashBlade has its own motion. */
    @Nullable
    public WingmanMoves.Move move(float partialTick) {
        WingmanMoves.Move m = self.action().move;
        return m != null && sinceAction(partialTick) < m.end && (m == WingmanMoves.LOW_POWER || m == WingmanMoves.REELED
            || !SlashBladeCombat.isBlade(self.getMainHandItem())) ? m : null;
    }

    // ---- 0.1.11.302 (Wingman combat batch 1): the hit-stop on the clients

    /** 0.1.11.428: how fast the pose still moves in a hit-stop (a held breath, not a dead frame). */
    public static final float CREEP = 0.05F;

    private int stopLen;
    private float stopAt = -1000, stopBank, frozenAtAction;

    /** Client: a blow landed, hold the pose for {@code ticks} (a new stop ends the last one where it is). */
    public void hitStop(int ticks, float partialTick) {
        // 0.1.11.428: the pose is on the target when it stops, though the news of the hit came a little before the blade did
        WingmanMoves.Move m = self.action().move;
        if (m != null) frozenAtAction += Math.max(0, m.hit - sinceAction(partialTick));
        float now = self.tickCount + partialTick;
        stopBank += (1 - CREEP) * Mth.clamp(now - stopAt, 0, stopLen);
        stopAt = now;
        stopLen = Math.max(0, ticks);
    }

    /** Client: ticks the pose has stood still so far (all hit-stops). */
    public float frozen(float partialTick) { return stopBank + (1 - CREEP) * Mth.clamp(self.tickCount + partialTick - stopAt, 0, stopLen); }

    /** Client: the animation clock, the ticks lived less the hit-stops. */
    public float animTime(float partialTick) { return self.tickCount + partialTick - frozen(partialTick); }

    /** Client: true during a hit-stop. */
    public boolean stopped(float partialTick) { return self.tickCount + partialTick - stopAt < stopLen; }

    public int actionAt() { return actionAt; }

    /** Ticks since the last new lock (client), and its tick. */
    public float sinceGlare(float partialTick) { return self.tickCount - glareAt + partialTick; }

    public int glareAt() { return glareAt; }

    // 0.1.11.226 (G3): the client's view of the ground form, for the animations
    private int seenHops = Integer.MIN_VALUE, hopAt = -1000, touchAt = -1000;
    boolean hopThrust, wasOnFloor = true, heavyTouch;
    private double fallSpeed;
    float footSpeed;
    private int hurtO;
    /** 0.1.11.324 (C2, C5): the tick the feet last climbed a step; a hostile within the alert range. */
    private int stepAt = -1000;
    boolean alert;
    /** A rise in one tick on the floor (blocks) that counts as a step up. */
    static final double STEP_RISE = 0.3;
    /** Falling faster than this (blocks per tick) makes a touch-down a heavy one. */
    static final double HEAVY_TOUCH = 0.6;

    /** Ticks since the last hop (client). */
    public float sinceHop(float partialTick) { return self.tickCount - hopAt + partialTick; }

    /** True when the last hop used the thrusters (client). */
    public boolean hopThrust() { return hopThrust; }

    /** Ticks since it last touched the floor (client), and whether that touch-down was heavy. */
    public float sinceTouch(float partialTick) { return self.tickCount - touchAt + partialTick; }

    public boolean heavyTouch() { return heavyTouch; }

    /** Horizontal speed on foot, smoothed (client; blocks per tick). */
    public float footSpeed() { return footSpeed; }

    /** Client (0.1.11.324, C2): ticks since the feet last climbed a step. */
    public float sinceStep(float partialTick) { return self.tickCount - stepAt + partialTick; }

    /** Client (0.1.11.324, C2): the body's turn, degrees per tick (positive to the right), smoothed and interpolated. */
    public float bodyTurn(float partialTick) { return Mth.lerp(partialTick, turnO, turn); }

    /** Client (0.1.11.324, C5): a hostile within {@link WingmanKeyframeChoice#ALERT_RANGE} blocks. */
    public boolean alert() { return alert; }

    /** Client: ticks since the last shot, with the partial tick (0.1.11.46: the draw, the reload, the throw). */
    public float shotAge(float partialTick) { return self.tickCount - lastShot + partialTick; }
    /** Client: the weapon's cooldown at the last shot, ticks. */
    public int shotCooldown() { return shotCooldown; }

    /** Client: 0 (no target) .. 1 (target locked), smoothed (0.1.10.13). */
    public float combat(float partialTick) { return Mth.lerp(partialTick, combatO, combat); }
    /** Client: 0 .. 1 while firing, smoothed (0.1.10.13). */
    public float recoil(float partialTick) { return Mth.lerp(partialTick, recoilO, recoil); }

    /** A landed guard looks over its suit this often and for so long, ticks; not with a hostile near. */
    private static final int CHECK_EVERY = 640, CHECK_TICKS = 46;

    /** Client (0.1.11.434): how it carries itself now ({@link WingmanBearing}); its springs run on to this frame the first time it is asked. */
    public float[] bearing(float partialTick) {
        WingmanBearing.Sense s = sense;
        s.time = animTime(partialTick);
        s.ahead = Mth.lerp(partialTick, aheadO, ahead);
        s.right = Mth.lerp(partialTick, rightO, right);
        s.up = Mth.lerp(partialTick, upO, up);
        s.push = Mth.lerp(partialTick, pushO, push);
        s.turn = bodyTurn(partialTick);
        s.combat = combat(partialTick);
        s.brace = brace(partialTick);
        s.landed = self.landed() ? 1 : 0;
        s.foot = self.ground() && !self.landed();
        s.onFloor = self.onGround();
        s.touched = s.foot ? sinceTouch(partialTick) : sinceLanding(partialTick);
        s.heavy = s.foot && heavyTouch;
        s.pace = s.foot && s.onFloor ? footSpeed : 0;
        s.boosted = boostAge(partialTick);
        s.shot = shotAge(partialTick);
        s.cooldown = shotCooldown;
        s.check = self.landed() && !alert && s.combat < 0.1F && s.touched > 60 && (self.tickCount + self.getId() * 131) % CHECK_EVERY < CHECK_TICKS;
        // behind cover it crouches between shots and leans out a moment before and after each
        s.cover = s.foot && s.onFloor && s.hold == WingmanPose.Hold.RANGED && self.coverSide() != 0;
        s.side = s.cover && (s.shot < 4 || s.cooldown - s.shot <= 8) ? self.coverSide() : 0;
        body.step(s);
        return body.pose;
    }

    /** Client (0.1.11.434): the parts of the body as it carries itself, the eyes along {@code yaw} and {@code pitch} (degrees, against the body). */
    public WingmanRig.Part[] parts(float partialTick, float yaw, float pitch) {
        return WingmanBearing.parts(bearing(partialTick), body.stride, animTime(partialTick) + WingmanPose.phase(self.getId()), yaw, pitch,
            self.getMainArm() == HumanoidArm.LEFT);
    }

    /** Client: the tilt {pitch, roll} of the whole body, degrees. */
    public float[] lean(float partialTick) {
        float[] p = bearing(partialTick), shake = damageShake(partialTick);   // 0.1.11.58 (P6): a badly damaged suit flies unsteadily
        return new float[]{p[WingmanMoves.TILT] + shake[0], p[WingmanMoves.ROLL] + shake[1] + jolt(partialTick)[0]};
    }

    /** 0.1.11.323 (B1, B2, B4): the client's poise per tick: the ready hover, its corrections, the brace. */
    private void tickPoise() {
        readyO = ready;
        ready += ((1 - flight) * (1 - combat) * (1 - land) * (1 - prone) - ready) * 0.15F;
        if (ready > 0.5F) {
            if (nextJolt < 0) nextJolt = self.tickCount + WingmanPoise.gap(self.getId(), joltN) / 2;
            if (self.tickCount >= nextJolt) {
                joltAt = self.tickCount;
                joltSide = WingmanPoise.joltSide(self.getId(), joltN);
                nextJolt = self.tickCount + WingmanPoise.gap(self.getId(), ++joltN);
            }
        } else nextJolt = -1;
        braceO = brace;
        brace += ((self.getEntityData().get(WingmanEntity.DATA_BRACE) ? 1 : 0) - brace) * 0.5F;
        if (brace > 0.05F && braceO <= 0.05F && self.level().isClientSide)   // the engine spools before the lift
            self.level().playLocalSound(self.getX(), self.getY(), self.getZ(), mio_icif_sounds.ARMORY_LAUNCH.get(),
                SoundSource.NEUTRAL, 0.3F, 1.45F + WingmanPose.phase(self.getId()) * 0.004F, false);
    }

    /** Client (0.1.11.323, B2): 0..1, how much it hovers ready (no speed, no fight, not landed), interpolated. */
    public float ready(float partialTick) { return Mth.lerp(partialTick, readyO, ready); }

    /** Client (0.1.11.323, B4): 0..1, the brace before a lift, interpolated. */
    public float brace(float partialTick) { return Mth.lerp(partialTick, braceO, brace); }

    /**
     * Client (0.1.11.323, B2): the station-keeping correction now: {roll degrees, slide blocks to the right, jet pulse 0..1,
     * side}; zero outside the ready hover.
     */
    public float[] jolt(float partialTick) {
        float[] j = WingmanPoise.jolt(self.tickCount - joltAt + partialTick);
        float k = ready(partialTick);
        return new float[]{j[0] * WingmanPoise.JOLT_TILT * joltSide * k, j[1] * WingmanPoise.JOLT_SLIDE * joltSide * k, j[2] * k, joltSide};
    }

    /** Client: weight 0..1 of the high-speed pose (0.1.11.51), interpolated. */
    public float proneBlend(float partialTick) { return Mth.lerp(partialTick, proneO, prone) * (1 - landBlend(partialTick)); }

    /** Client: ticks since the last touchdown, with the partial tick (0.1.11.47: the cushion). */
    public float sinceLanding(float partialTick) { return self.tickCount - landedAt + partialTick; }

    /** Client: ticks since the last thruster boost (with the partial tick), for the leg tuck (0.1.11.45). */
    public float boostAge(float partialTick) {
        return self.tickCount - boostAt + partialTick;
    }

    /** Client: 0 (hover) .. 1 (full speed), smoothed. */
    public float flight(float partialTick) { return Mth.lerp(partialTick, flightO, flight); }
    /** Client: 0 (flying) .. 1 (standing on the ground), smoothed. */
    public float landBlend(float partialTick) { return Mth.lerp(partialTick, landO, land); }
    void tickClient() {
        tickAnimation();
        tickDamageFx();
        // 0.1.10.11: thrusters off on the ground; 0.1.11.62: else than in the classic style, WingmanFx draws them
        if (self.landed() || !CLASSIC_FX.getAsBoolean()) return;
        // boot thrusters: two jets, stronger when the drone climbs or moves fast
        Vec3 v = self.getDeltaMovement();
        double yaw = Math.toRadians(self.yBodyRot);
        double rx = -Math.cos(yaw) * 0.13, rz = -Math.sin(yaw) * 0.13;
        for (int side = -1; side <= 1; side += 2) {
            self.level().addParticle(ArmoryRegistry.THRUST.get(), self.getX() + rx * side, self.getY() + 0.05, self.getZ() + rz * side,
                -v.x * 0.3, -0.22 - Math.max(0, v.y) * 0.4, -v.z * 0.3);
        }
        if (self.tickCount % 3 == 0 && v.lengthSqr() > 0.3) self.level().addParticle(ArmoryRegistry.TRAIL.get(), self.getX(), self.getY() + 0.9, self.getZ(), 0, 0, 0);
    }
}
