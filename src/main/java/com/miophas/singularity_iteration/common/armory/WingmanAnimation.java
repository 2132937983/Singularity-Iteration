// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.V3;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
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
    private int seenBoosts = Integer.MIN_VALUE, boostAt = -100, tumbleAt = -1000, tumbleWay;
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

    // 0.1.11.58 (P6): battle damage on the client (WingmanPoise#damageLevel); 0.1.11.450: what it looks like is WingmanWear's
    private int damageLevel;

    /** Client: how battered it looks as a whole, 0 to 2. */
    public int damageLevel() { return damageLevel; }

    private void tickDamage() {
        if (self.tickCount % 10 == 0) {
            float worst = 1;
            for (ArmoryPiece p : ArmoryPiece.VALUES) {
                ItemStack s = self.getItemBySlot(p.slot);
                if (!p.isArmor() || !WingmanUpkeep.wears(s)) continue;
                worst = Math.min(worst, (s.getMaxDamage() - s.getDamageValue()) / (float) s.getMaxDamage());
            }
            // 0.1.11.318 (T3): the health left counts too (a suit in good repair that has lost most of its health smokes)
            damageLevel = WingmanPoise.damageLevel(WingmanTension.worst(self.getHealth() / Math.max(1, self.getMaxHealth()), worst));
        }
        // 0.1.11.450: each part by itself; the body eases into it, for a repair or a hit changes it at once
        Frame f = self.frame.parts();
        sense.wornLeft += ((float) f.wear(Frame.Part.LEFT) - sense.wornLeft) * 0.15F;
        sense.wornRight += ((float) f.wear(Frame.Part.RIGHT) - sense.wornRight) * 0.15F;
        sense.wornCore += ((float) f.wear(Frame.Part.CORE) - sense.wornCore) * 0.15F;
        sense.wornArms += ((float) f.wear(Frame.Part.ARMS) - sense.wornArms) * 0.15F;
        sense.wornEyes += ((float) f.wear(Frame.Part.EYES) - sense.wornEyes) * 0.15F;
        int now = plight();
        if (now != sense.plight) {
            // hold taken, or the core runs again: it goes through the whole body
            if (sense.plight == WingmanBearing.HANGS || sense.plight == WingmanBearing.FALLS || sense.plight == WingmanBearing.SITS) body.boost(sense.core);
            sense.plight = now;
        }
    }

    private int plight() {
        int line = self.tow.does();
        if (self.state() == WingmanEntity.DOWNED) return line == WingmanTow.HANGS ? WingmanBearing.HANGS : self.onGround() ? WingmanBearing.SITS : WingmanBearing.FALLS;
        return switch (line) {
            case WingmanTow.HOLDS -> WingmanBearing.HAULS;
            case WingmanTow.FEEDS -> WingmanBearing.GIVES;
            case WingmanTow.DIVES -> WingmanBearing.DIVES;
            case WingmanTow.ARMS -> WingmanBearing.CRADLES;
            default -> WingmanBearing.FREE;
        };
    }

    /** Client: a gravity core drives it, which leaves no light behind. */
    public boolean graviton() { return sense.core == WingmanBearing.GRAVITY; }

    /** Client: true while nothing in it runs: it falls, or hangs on a line until its core starts again. */
    public boolean dead() { return self.state() == WingmanEntity.DOWNED; }

    /** Client: how much the thrusters give now, 0 to 1: one that is worn cuts out in the same beats as the body jerks. */
    public float thrust(float partialTick) {
        if (dead()) return 0;
        float t = animTime(partialTick), weak = Math.max(sense.wornLeft, sense.wornRight);
        return 1 - 0.5F * weak * WingmanBearing.cough(t, weak) - 0.25F * Math.min(sense.wornLeft, sense.wornRight) - 0.2F * sense.wornCore;
    }

    /** Client: 0 to 1, how bright its own lights are: a weak core lets them sink and flutter, a dead one leaves them dark. */
    public float light(float partialTick) {
        if (dead()) return self.tow.does() == WingmanTow.HANGS && Mth.sin(animTime(partialTick) * 0.9F) > 0.93F ? 0.35F : 0.04F;
        float t = animTime(partialTick), core = sense.wornCore;
        if (core < 0.15F) return 1;
        return 1 - core * (0.35F + 0.45F * Mth.clamp(Mth.sin(t * 0.16F) * 2.4F - 1.3F, 0, 1) + (Mth.sin(t * 2.3F) > 0.8F ? 0.2F : 0));
    }

    /** Client: a blow from {@code from} (as the suit has it: x to its right, z ahead). The game tells only the hurt player where one came from. */
    void struck(V3 from) {
        if (from.dot(from) > 1.0E-6) struck = (float) Math.toDegrees(Math.atan2(from.x(), from.z()));
    }

    private float struck;

    // 0.1.11.435: how fast it goes is how far the server says it went. The client's own steps after it are uneven (two packets in one
    // tick, none in the next), and at high speed every short one looked like braking.
    @Nullable private Vec3 heardAt;
    private Vec3 way = Vec3.ZERO, motion = Vec3.ZERO;
    private int packets, silent;
    /** Ticks without a word after which it stands; farther than this in one tick (blocks) it was put there, it did not fly. */
    private static final int SILENCE = 5, PUT = 10;

    /** Client: the server moved it to this place, one tick after the last (it says nothing while it stands). */
    public void heard(double x, double y, double z) {
        Vec3 at = new Vec3(x, y, z);
        if (heardAt != null && at.closerThan(heardAt, PUT)) {
            way = way.add(at.subtract(heardAt));
            packets++;
        }
        heardAt = at;
    }

    private Vec3 motion() {
        if (packets > 0) {
            motion = way.scale(1.0 / packets);
            way = Vec3.ZERO;
            packets = silent = 0;
        } else if (++silent >= SILENCE) motion = Vec3.ZERO;
        return motion;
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
        Vec3 v = motion();
        float going = (float) v.horizontalDistance(), want = down ? 0 : Math.min(1, going * 1.6F);
        flight += (want - flight) * 0.2F;
        float[] frame = WingmanPoise.bodyFrame(down ? 0 : v.x, down ? 0 : v.z, self.yBodyRot);
        ahead += (frame[0] - ahead) * MOVE_SMOOTH;
        right += (frame[1] - right) * MOVE_SMOOTH;
        up += ((down ? 0 : (float) v.y) - up) * MOVE_SMOOTH;
        float was = speed;
        speed = Mth.sqrt(ahead * ahead + right * right);
        push += (speed - was - push) * MOVE_SMOOTH;
        // 0.1.11.51 (F2): the high-speed pose comes and goes over about a second
        prone += (WingmanPoise.proneTarget(ahead, down ? 0 : 1) - prone) * PRONE_SMOOTH;
        turn += (Mth.wrapDegrees(self.yBodyRot - self.yBodyRotO) - turn) * TURN_SMOOTH;   // slow: a snap turn in combat must not snap the bank
        int boosts = self.boostCount();
        if (boosts != seenBoosts) {
            if (seenBoosts != Integer.MIN_VALUE) { boostAt = self.tickCount; body.boost(sense.core); }
            seenBoosts = boosts;
        }
        // 0.1.11.445: a kick aside rolls it over, once the motion says which way it went
        if (self.tickCount - boostAt < 3 && tumbleAt < boostAt && !down && !self.ground()) {
            tumbleWay = WingmanBearing.tumbles(sense.core, ahead, right);
            if (tumbleWay != 0) tumbleAt = self.tickCount;
        }
        if (self.tickCount % 20 == 1 || self.tickCount < 3) sense.core = switch (WingmanKit.core(self)) {
            case SOLAR -> WingmanBearing.SOLAR;
            case PROPULSION -> WingmanBearing.THRUST;
            case GRAVITY -> WingmanBearing.GRAVITY;
            case NONE -> WingmanBearing.PLAIN;
        };
        land += ((down ? 1 : 0) - land) * 0.2F;
        combat += ((self.lockedTargetId() >= 0 ? 1 : 0) - combat) * 0.25F;
        sense.hold = WingmanHold.of(self.getMainHandItem());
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
        sense.shield = self.getOffhandItem().getItem() instanceof ShieldItem && (self.mode() == WingmanMode.CLOSE || sense.hold == WingmanHold.HELD || sense.hold == WingmanHold.EMPTY);
        if (self.hurtTime > hurtO) { body.hurt(struck); struck = 0; }
        hurtO = self.hurtTime;
        // 0.1.11.226 (G3): on foot: the hops, the touch-downs (and how hard), the speed on the floor
        int hopsNow = self.hops();
        if (hopsNow != seenHops) {
            if (seenHops != Integer.MIN_VALUE) { hopAt = self.tickCount; body.hop((hopsNow & 1) != 0); }
            seenHops = hopsNow;
        }
        boolean onFloor = self.onGround();
        double vy = self.getY() - self.yo;
        if (!onFloor) fallSpeed = Math.max(fallSpeed, -vy);
        if (onFloor && !wasOnFloor) { touchAt = self.tickCount; heavyTouch = fallSpeed > HEAVY_TOUCH; fallSpeed = 0; }
        // 0.1.11.324 (escort C2): the feet climbed a step (a step is a lift of up to 0.6 blocks in one tick, floor to floor)
        if (onFloor && wasOnFloor && vy > STEP_RISE && vy < 0.65 && self.tickCount - hopAt > HOP_TICKS) body.climb();
        if (onFloor) fallSpeed = 0;
        wasOnFloor = onFloor;
        footSpeed += (going - footSpeed) * 0.5F;
        // 0.1.11.324 (C5): a hostile near a guard keeps its eyes up (a scan every half second)
        if ((self.tickCount + self.getId()) % 10 == 0) alert = !self.level().getEntitiesOfClass(Mob.class,
            self.getBoundingBox().inflate(WingmanPoise.ALERT_RANGE), m -> m instanceof Enemy && m.isAlive()).isEmpty();
        // 0.1.11.229 (AN1 part 2): the combat actions and a new lock
        int act = self.getEntityData().get(WingmanEntity.DATA_ACTION);
        if (act != seenAction) {
            if (seenAction != Integer.MIN_VALUE) { actionAt = self.tickCount; frozenAtAction = frozen(0); }
            seenAction = act;
        }
        int lock = self.lockedTargetId();
        if (lock != seenLock) {
            if (lock >= 0 && seenLock != Integer.MIN_VALUE) body.lock();
            seenLock = lock;
        }
    }

    int seenAction = Integer.MIN_VALUE, seenLock = Integer.MIN_VALUE, actionAt = -1000;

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
    private float frozen(float partialTick) { return stopBank + (1 - CREEP) * Mth.clamp(self.tickCount + partialTick - stopAt, 0, stopLen); }

    /** Client: the animation clock, the ticks lived less the hit-stops. */
    /** Client: the time its body moves by, which stands still for a moment when a blow lands. */
    public float clock(float partialTick) { return animTime(partialTick); }

    private float animTime(float partialTick) { return self.tickCount + partialTick - frozen(partialTick); }

    /** Client: true during a hit-stop. */
    public boolean stopped(float partialTick) { return self.tickCount + partialTick - stopAt < stopLen; }

    public int actionAt() { return actionAt; }

    // 0.1.11.226 (G3): the client's view of the ground form
    private int seenHops = Integer.MIN_VALUE, hopAt = -1000, touchAt = -1000;
    private boolean wasOnFloor = true, heavyTouch;
    private double fallSpeed;
    private float footSpeed;
    private int hurtO;
    /** 0.1.11.324 (C5): a hostile within {@link WingmanPoise#ALERT_RANGE} blocks. */
    private boolean alert;
    /** Ticks after a hop in which a rise is the hop, not a step. */
    private static final int HOP_TICKS = 5;
    /** A rise in one tick on the floor (blocks) that counts as a step up. */
    static final double STEP_RISE = 0.3;
    /** Falling faster than this (blocks per tick) makes a touch-down a heavy one. */
    static final double HEAVY_TOUCH = 0.6;

    /** Client: 0 .. 1 while firing, smoothed (0.1.10.13). */
    public float recoil(float partialTick) { return Mth.lerp(partialTick, recoilO, recoil); }

    /** 0.1.11.469: how far it has drawn the bow in its hand, as its arms show it; below 0: it does not aim. */
    public float draws(float partialTick) { return Mth.lerp(partialTick, combatO, combat) < 0.5F ? -1 : WingmanBearing.draws(self.tickCount - lastShot + partialTick, shotCooldown); }

    /** Client (0.1.11.434): how it carries itself now ({@link WingmanBearing}); its springs run on to this frame the first time it is asked. */
    public float[] bearing(float partialTick) {
        // 0.1.11.450: a tick that asks for its end (a particle, the flight light) gets the pose of the last frame. It ran the springs on
        // to there, and no frame until the next tick moved them: with the effects on, every Wingman moved twenty times a second.
        if (partialTick >= 1 && body.known()) return body.pose;
        WingmanBearing.Sense s = sense;
        s.time = animTime(partialTick);
        s.ahead = Mth.lerp(partialTick, aheadO, ahead);
        s.right = Mth.lerp(partialTick, rightO, right);
        s.up = Mth.lerp(partialTick, upO, up);
        s.push = Mth.lerp(partialTick, pushO, push);
        s.turn = Mth.lerp(partialTick, turnO, turn);
        s.combat = Mth.lerp(partialTick, combatO, combat);
        s.brace = Mth.lerp(partialTick, braceO, brace);
        s.landed = self.landed() ? 1 : 0;
        s.foot = self.ground() && !self.landed();
        s.onFloor = self.onGround();
        s.touched = self.tickCount - (s.foot ? touchAt : landedAt) + partialTick;
        s.heavy = s.foot && heavyTouch;
        s.pace = s.foot && s.onFloor ? footSpeed : 0;
        s.boosted = self.tickCount - boostAt + partialTick;
        s.shot = self.tickCount - lastShot + partialTick;
        s.cooldown = shotCooldown;
        s.check = self.landed() && s.combat < 0.1F && s.touched > 60 && WingmanPoise.checks(self.getId(), self.tickCount, alert);
        s.cover = s.foot && s.onFloor && s.hold == WingmanHold.RANGED ? self.coverSide() : 0;
        body.step(s);
        return body.pose;
    }

    /** Client (0.1.11.434): the parts of the body as it carries itself, the eyes along {@code yaw} and {@code pitch} (degrees, against the body). */
    public WingmanRig.Part[] parts(float partialTick, float yaw, float pitch) {
        return WingmanBearing.parts(bearing(partialTick), body.stride, animTime(partialTick) + WingmanPoise.phase(self.getId()), yaw, pitch,
            self.getMainArm() == HumanoidArm.LEFT);
    }

    /** Client: the tilt {pitch, roll} of the whole body, degrees. */
    public float[] lean(float partialTick) {
        float[] p = bearing(partialTick), shake = WingmanPoise.damageShake(self.tickCount + partialTick, dead() ? 0 : damageLevel, 1 - landBlend(partialTick));
        return new float[]{p[WingmanMoves.TILT] + shake[0], p[WingmanMoves.ROLL] + shake[1] + jolt(partialTick)[0]};
    }

    /** Client (0.1.11.445): degrees of the roll out of the way it is in, over whatever else it does. */
    public float tumble(float partialTick) { return WingmanBearing.tumble(self.tickCount - tumbleAt + partialTick, tumbleWay); }

    /** 0.1.11.323 (B1, B2, B4): the client's poise per tick: the ready hover, its corrections, the brace. */
    private void tickPoise() {
        readyO = ready;
        ready += ((dead() ? 0 : 1) * (1 - flight) * (1 - combat) * (1 - land) * (1 - prone) - ready) * 0.15F;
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
                SoundSource.NEUTRAL, 0.3F, 1.45F + WingmanPoise.phase(self.getId()) * 0.004F, false);
    }

    /** Client (0.1.11.323, B2): 0..1, how much it hovers ready (no speed, no fight, not landed), interpolated. */
    public float ready(float partialTick) { return Mth.lerp(partialTick, readyO, ready); }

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

    /** Client: 0 (hover) .. 1 (full speed), smoothed. */
    public float flight(float partialTick) { return Mth.lerp(partialTick, flightO, flight); }
    /** Client: 0 (flying) .. 1 (standing on the ground), smoothed. */
    public float landBlend(float partialTick) { return Mth.lerp(partialTick, landO, land); }

    public void tickClient() {
        tickAnimation();
        tickDamage();
    }
}
