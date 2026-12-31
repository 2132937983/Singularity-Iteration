// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.nbt.CompoundTag;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** A Wingman on the ground (0.1.11.422, out of WingmanEntity): the idle landing beside its owner, and the ground form it walks, runs and hops in under low ceilings. */
public final class WingmanFooting {
    private final WingmanEntity self;

    WingmanFooting(WingmanEntity self) { this.self = self; }

    // ---- idle landing (0.1.10.11)
    //
    // With nothing to do for LAND_DELAY ticks (no target, no cargo) while the owner stands on the
    // ground (or at the post of a HOLD / arrived MOVE order), the Wingman sets down on the ground
    // below its post: thrusters off, standing pose, no upkeep change. It stays while the owner
    // stays within LAND_STAY blocks of where they stood; a target, an order, the owner walking off,
    // jumping into flight or gliding make it take off at once.

    private static final int LAND_DELAY = 40;
    /**
     * 0.1.11.324 (escort C5, the choice "land after 5 s, staggered"): out of a formation (it follows its owner, no post) the
     * squad hovers on guard for {@link #LAND_GUARD} ticks, then the front pair sets down and the outer pair
     * {@link #LAND_OUTER_LATER} ticks later. At a post it lands after {@link #LAND_DELAY} as before.
     */
    static final int LAND_GUARD = 100, LAND_OUTER_LATER = 30;

    /** 0.1.11.324 (C5): the quiet ticks before {@code slot} lands beside its owner. */
    static int landDelay(int slot) { return LAND_GUARD + (Math.floorMod(slot, 4) >= 2 ? LAND_OUTER_LATER : 0); }
    /** Distance to the landing spot at which the Wingman stands on it (0.1.11.44: 4 cm, was 25 cm). */
    static final double TOUCHDOWN = 0.04;
    private static final double LAND_STAY = 3.5;
    boolean idleThisTick;
    int quietTicks;
    /** 0.1.11.323 (B4): the tick a bracing Wingman lifts off (-1: none). */
    private int liftAt = -1;
    @Nullable private Vec3 landSpot, landPost, landOwner;

    /** Idle at {@code post}: hover there, or land below it (see above). {@code anchored}: a post of an order. */
    void idle(Vec3 post, ServerPlayer player, boolean anchored) {
        idleThisTick = true;
        quietTicks++;
        if (self.ground() && !self.landed()) {
            // 0.1.11.226 (G3): on foot it walks to its place on the floor and stands there (no landing flight)
            Vec3 spot = groundPost(post, player);
            Vec3 to = spot.subtract(self.position());
            if (self.onGround() && to.horizontalDistanceSqr() < 1.0) {
                self.setDeltaMovement(self.getDeltaMovement().multiply(0.5, 1, 0.5));
                if (quietTicks >= GROUND_SETTLE) { landSpot = null; touchDownOnFoot(player, post, anchored); }
                return;
            }
            quietTicks = Math.min(quietTicks, 1);
            if (anchored) self.helm.steer(spot, WingmanHelm.CRUISE, player);
            else self.helm.follow(post, player);
            return;
        }
        if (self.landed()) {
            boolean stay = anchored ? landPost != null && post.distanceToSqr(landPost) < 2.0 * 2.0
                : landOwner != null && player.position().distanceToSqr(landOwner) < LAND_STAY * LAND_STAY
                    && !player.isFallFlying() && !player.getAbilities().flying;
            // 0.1.11.323 (B4): it lifts once the owner has walked on for a moment (it waited until the owner was 3.5 blocks off),
            // after a brace, the slots one after another
            if (stay && self.formation.ownerWalking >= WingmanPoise.LIFT_AFTER && !anchored && !self.ground()) stay = false;
            if (stay && liftAt < 0) { holdLanded(player); return; }
            if (!self.ground() && liftAt < 0) {
                liftAt = self.tickCount + WingmanPoise.liftDelay(self.slot);
                self.show(WingmanEntity.DATA_BRACE, true);
            }
            if (liftAt >= 0 && self.tickCount < liftAt) { holdLanded(player); return; }
            takeOff();
        }
        int delay = anchored ? LAND_DELAY : landDelay(self.slot);
        boolean wantLand = quietTicks >= delay && self.getPassengers().isEmpty() && (anchored || self.formation.ownerStill >= delay);
        if (wantLand) {
            if (landSpot == null || landPost == null || landPost.distanceToSqr(post) > 1.0) {
                landSpot = findIdleLanding(post);
                landPost = post;
                landOwner = player.position();
            }
            if (landSpot != null) {
                Vec3 to = landSpot.subtract(self.position());
                // 0.1.11.44 (motion audit M0): touch down within 4 cm (the sink below gets it there); it was 25 cm, a visible jump
                if (to.lengthSqr() < TOUCHDOWN * TOUCHDOWN) { touchDown(); holdLanded(player); return; }
                if (to.horizontalDistanceSqr() > 0.4 * 0.4) {
                    // line up above the spot first (with the usual obstacle avoidance) ...
                    self.helm.steer(new Vec3(landSpot.x, Math.max(self.getY(), landSpot.y + 1.2), landSpot.z), WingmanHelm.CRUISE * 0.7, player);
                } else {
                    // ... then sink straight down: the column above the spot was checked free
                    double down = Math.min(0.14, Math.max(Math.min(0.03, -to.y), -to.y * 0.35));
                    self.setDeltaMovement(to.x * 0.4, to.y < 0 ? -down : Math.min(0.1, to.y), to.z * 0.4);
                }
                return;
            }
        }
        if (anchored) self.helm.steer(post, WingmanHelm.CRUISE, player);
        else self.helm.follow(post, player);
    }

    /** Idle landing search: tries {@code post} first, then 4 nearby horizontal offsets if the direct column was blocked (not over fluid). */
    @Nullable
    private Vec3 findIdleLanding(Vec3 post) {
        Vec3 direct = findLanding(post);
        if (direct != null) return direct;
        // Do not step off if directly above water/lava
        Level level = self.level();
        BlockPos start = BlockPos.containing(post);
        for (int dy = 0; dy <= 8; dy++) {
            BlockPos below = start.below(dy + 1);
            if (!level.isLoaded(below)) break;
            if (!level.getFluidState(below).isEmpty()) return null;
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) break;
        }
        for (double[] off : new double[][]{{1.2, 0}, {-1.2, 0}, {0, 1.2}, {0, -1.2}}) {
            Vec3 alt = findLanding(post.add(off[0], 0, off[1]));
            if (alt != null) return alt;
        }
        return null;
    }

    /** Ground below {@code post} within 8 blocks with room for the suit, or null (water, lava, blocked, too deep). */
    @Nullable
    Vec3 findLanding(Vec3 post) {
        Level level = self.level();
        BlockPos start = BlockPos.containing(post);
        for (int dy = 0; dy <= 8; dy++) {
            BlockPos feet = start.below(dy), below = feet.below();
            if (!level.isLoaded(below) || !free(level, feet) || !free(level, feet.above())) return null;
            var floor = level.getBlockState(below).getCollisionShape(level, below);
            if (!floor.isEmpty()) {
                double top = below.getY() + floor.max(Direction.Axis.Y);
                return top > feet.getY() + 0.01 ? null : new Vec3(post.x, top, post.z);
            }
            if (!level.getFluidState(below).isEmpty()) return null;
        }
        return null;
    }

    private static boolean free(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }

    private void touchDown() {
        if (landSpot != null) self.setPos(landSpot.x, landSpot.y, landSpot.z);
        self.setDeltaMovement(Vec3.ZERO);
        self.show(WingmanEntity.DATA_LANDED, true);
        if (self.level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.POOF, self.getX(), self.getY() + 0.05, self.getZ(), 6, 0.25, 0.02, 0.25, 0.02);
            self.sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.5F, 0.8F);
        }
    }

    private void holdLanded(ServerPlayer player) {
        self.setDeltaMovement(Vec3.ZERO);
        // 0.1.11.323 (B3): it watches its sector (it faced the way the owner looks); head level unless it watches a threat
        self.gaze.watch(player, WingmanPoise.TURN_LANDED);
    }

    void takeOff() {
        liftAt = -1;
        self.show(WingmanEntity.DATA_BRACE, false);
        self.show(WingmanEntity.DATA_LANDED, false);
        landSpot = null;
        landPost = null;
        quietTicks = 0;
        if (!self.ground()) self.setDeltaMovement(self.getDeltaMovement().add(0, WingmanPoise.LIFT_SPEED, 0));   // 0.1.11.226: on foot it just walks on; 0.1.11.323: a firmer lift
    }

    // ---- the ground form (0.1.11.226, cave overhaul G3, decisions two B and three A)
    //
    // In a low place (floor to ceiling at most GROUND_SPAN_IN blocks), or in a room with the target standing on the floor,
    // the Wingman sets down and goes on foot: gravity, a walk or a run (a step of one block is climbed by the step height),
    // a jump or a thruster hop up to a higher waypoint, a thruster skate instead of the boost, retreats along the floor and
    // firing stations on the floor. It flies again when the place opens up (above GROUND_SPAN_OUT), when the owner flies fast,
    // or when its target is in the air; the switch waits GROUND_VOTE ticks either way so it does not flicker.

    /** Floor-to-ceiling heights (blocks) under which the Wingman goes on foot, and above which it flies again. */
    static final double GROUND_SPAN_IN = 6.0, GROUND_SPAN_OUT = 8.5;
    /** Ticks a reason to switch must last. */
    static final int GROUND_VOTE = 8;
    /** Walk and run speeds (blocks per tick; 4.4 and 7 m/s) and the acceleration on foot. */
    static final double GROUND_WALK = 0.22, GROUND_RUN = 0.35, GROUND_ACCEL = 0.12, GRAVITY = 0.08;
    /** 0.1.11.324 (C2): the change of speed per tick on foot out of a fight (a walk is reached in about 4 ticks). */
    static final double GROUND_ACCEL_ESCORT = 0.06;
    /** The thruster skate (12 m/s) that closes in on a target farther than {@link #SKATE_FROM} blocks, on foot. */
    static final double GROUND_SKATE = 0.6, SKATE_FROM = 8;
    /** Owner speed (blocks per tick) at which the Wingman takes to the air to keep up. */
    static final double GROUND_OWNER_FAST = 0.33;   // 0.1.11.319 (R5): was 0.6, above its running speed (0.35): it fell behind
    /**
     * 0.1.11.322 (S10): the switch counts the owner's horizontal speed (a sprint-jump's rise counted before) with a margin:
     * on foot it takes off above {@link #GROUND_OWNER_FAST} + 0.03, in the air it sets down only below 0.26.
     */
    static final double GROUND_OWNER_SLOW = 0.26;
    /** 0.1.11.322 (S2): gap to its place (blocks) above which it runs, and under which it walks again. */
    static final double FOOT_RUN_AT = 3.5, FOOT_WALK_AT = 2.0;
    /** 0.1.11.322 (S12): the last bit of the way on foot it covers at this pace, then stands (it crept with sliding feet). */
    static final double FOOT_ARRIVE = 0.1, FOOT_STAND = 0.2;
    boolean footRunning;
    /** 0.1.11.322 (S2): the owner's horizontal velocity carried by this tick's steer on foot (zero outside the follow). */
    Vec3 footCarry = Vec3.ZERO;
    /** Ticks standing still at its place before it settles (landed: the low-power standby). */
    static final int GROUND_SETTLE = 10;
    /** Step height on foot (one block and a little). */
    static final double GROUND_STEP = 1.05;
    private static final ResourceLocation GROUND_STEP_ID = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_ground_step");
    int groundVote, hopCooldown;

    /** 0.1.11.227 (G3b, decision three A): the stance of the command wheel: automatic, always in the air, or on foot. Saved. */
    public static final byte STANCE_AUTO = 0, STANCE_AIR = 1, STANCE_GROUND = 2;
    byte stance = STANCE_AUTO;

    public byte stance() { return stance; }

    public void setStance(byte s) { stance = s < STANCE_AUTO || s > STANCE_GROUND ? STANCE_AUTO : s; groundVote = 0; }

    void setGround(boolean on) {
        if (on == self.ground()) return;
        self.show(WingmanEntity.DATA_GROUND, on);
        groundVote = 0;
        self.nav.reset();
        self.stuck.reset();
        var step = self.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            step.removeModifier(GROUND_STEP_ID);
            if (on) step.addTransientModifier(new AttributeModifier(GROUND_STEP_ID,
                GROUND_STEP - step.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
        }
        if (!on && !self.landed()) self.setDeltaMovement(self.getDeltaMovement().add(0, 0.22, 0));   // back into the air
    }

    /** Decides each tick between flight and the ground form (decision three A: automatic). */
    void updateGround(ServerPlayer player) {
        WingmanSpace.Room room = WingmanSpace.of(self);
        // 0.1.11.319 (R2, R5): in water it swims up into flight (on foot it sank and walked the bottom)
        double pace = self.formation.ownerVelocity.horizontalDistance();
        boolean ownerFast = player.isFallFlying() || self.isInWater() || self.formation.ownerVelocity.y < -0.5
            || pace > (self.ground() ? GROUND_OWNER_FAST + 0.03 : GROUND_OWNER_SLOW);
        boolean targetUp = self.target != null && self.target.isAlive() && !standsOnFloor(self.target);
        boolean low = room.kind().confined() && room.span() <= GROUND_SPAN_IN;
        boolean roomFight = room.kind().confined() && self.target != null && self.target.isAlive() && standsOnFloor(self.target);
        boolean open = !room.kind().confined() || room.span() > GROUND_SPAN_OUT && !roomFight;
        boolean want = self.ground() ? !(open || ownerFast || targetUp) : (low || roomFight) && !ownerFast && !targetUp;
        if (stance == STANCE_AUTO && !WingmanConfig.groundForm()) want = false;   // 0.1.11.228: the config turns the automatic ground form off
        // 0.1.11.227 (G3b): the wheel's stance: always in the air, or on foot (unless the owner flies off fast)
        if (stance == STANCE_AIR) want = false;
        else if (stance == STANCE_GROUND) want = !ownerFast;
        if (self.work.aloft()) want = false;      // 0.1.11.450
        if (want == self.ground()) { groundVote = 0; return; }
        if (++groundVote >= GROUND_VOTE) setGround(want);
    }

    /** One tick of gravity on foot (the Wingman has no vanilla gravity: its travel only moves it by its velocity). */
    void groundPhysics() {
        Vec3 v = self.getDeltaMovement();
        self.setDeltaMovement(v.x, Math.max(-2.0, (v.y - GRAVITY) * 0.98), v.z);
    }

    /** The place on the floor under {@code post} (the formation place is at shoulder height), or at the owner's feet level. */
    Vec3 groundPost(Vec3 post, @Nullable ServerPlayer player) {
        // a post inside a block (an order point under a low ceiling): down to the first place with room for the body
        BlockPos at = BlockPos.containing(post.x, post.y + 0.5, post.z);
        for (int i = 0; i < 8 && !(free(self.level(), at) && free(self.level(), at.above())); i++) at = at.below();
        Vec3 floor = findLanding(new Vec3(post.x, Math.min(post.y + 0.5, at.getY() + 0.5), post.z));
        if (floor != null) return floor;
        return new Vec3(post.x, player != null ? Math.min(post.y, player.getY()) : post.y, post.z);
    }

    private void touchDownOnFoot(ServerPlayer player, Vec3 post, boolean anchored) {
        // 0.1.11.322 (escort audit S1): where it settled and where the owner stood, as a landing from the air keeps them; without
        // them the next tick's stay check failed and it took off again (a land and take-off flicker every 11 ticks)
        landPost = post;
        landOwner = player.position();
        self.setDeltaMovement(Vec3.ZERO);
        self.show(WingmanEntity.DATA_LANDED, true);
        holdLanded(player);
    }

    /**
     * The steer on foot: the horizontal velocity to {@code goal} at a walk (a run in a fight or when far), the vertical one
     * left to gravity; a waypoint above the feet, near, is reached with a jump (up to 1.3 blocks) or a thruster hop (higher),
     * and in a shaft the thrusters lift the Wingman on while the way goes up. A target farther than {@link #SKATE_FROM} blocks
     * is closed in on with the thruster skate ({@link #GROUND_SKATE}), then it runs.
     */
    void steerOnFoot(Vec3 goal, double speed, @Nullable ServerPlayer player, double left) {
        speed *= self.modules.footSpeed();   // 0.1.11.312 (P6): gecko setae
        Vec3 to = goal.subtract(self.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        double dist = flat.length();
        double far = Math.max(left, dist);
        double top = self.target != null && speed >= WingmanHelm.COMBAT - 1.0E-3 && far > SKATE_FROM ? GROUND_SKATE
            : speed >= WingmanHelm.COMBAT - 1.0E-3 || far > 6 ? GROUND_RUN : GROUND_WALK;
        double brake = Math.max(left, dist);
        double pace = left >= 0 ? 0 : footCarry.length();   // along a path it follows the path, not the owner's pace
        if (left >= 0) footCarry = Vec3.ZERO;
        // 0.1.11.322 (S12): the last bit at a walking pace, then it stands (no creep below the walk on sliding feet)
        double fix = brake < FOOT_STAND && pace < 0.05 ? 0 : Math.min(brake, Math.max(FOOT_ARRIVE, Math.min(top, brake * 0.3)));
        Vec3 want = dist < 1.0E-3 ? footCarry : footCarry.add(flat.scale(fix / dist));
        // 0.1.11.322 (S2): with the owner's pace it may go as fast as that pace and a little more, up to the run
        double limit = Math.max(top, Math.min(GROUND_RUN * self.modules.footSpeed(), pace * 1.2 + 0.08));
        if (want.length() > limit) want = want.scale(limit / want.length());
        Vec3 push = self.formation.separation();
        want = want.add(push.x, 0, push.z);
        // 0.1.11.316 (N1): no step into lava or fire, nor off a drop the goal is not down at (the stall then finds a path)
        if (self.onGround() && edgeAhead(want, to.y)) want = Vec3.ZERO;
        Vec3 v = self.getDeltaMovement();
        double ax = want.x - v.x, az = want.z - v.z, a = Math.sqrt(ax * ax + az * az);
        // 0.1.11.324 (escort C2): a calm escort (no target for 2 s) pushes off and plants over a few steps; a fight, and the
        // moments between two targets, keep the quick feet
        double grip = self.getTarget() == null && quietTicks > 40 ? GROUND_ACCEL_ESCORT : GROUND_ACCEL;
        if (a > grip) { ax *= grip / a; az *= grip / a; }
        double vy = v.y;
        // a waypoint's height is where the way goes; a plain goal (a target, a post) counts by the floor under it
        double rise = left >= 0 ? to.y : groundPost(goal, null).y - self.getY();
        if (self.onGround() && hopCooldown == 0 && (rise > 1.2 && dist < 2.5 || self.horizontalCollision && rise > 0.6)) vy = hop(rise);
        else if (!self.onGround() && rise > 0.4 && dist < 2.5 && vy < 0.2) {
            // a shaft or a ledge out of a jump's reach: the thrusters carry it on up
            vy = Math.max(vy, 0.42);
            if (hopCooldown == 0) hopped(true);
        }
        Vec3 nv = new Vec3(v.x + ax, vy, v.z + az);
        self.setDeltaMovement(nv);
        self.gaze.faceFlight(new Vec3(nv.x, 0, nv.z), want, player);
    }

    /** 0.1.11.316 (N1): blocks of drop ahead a Wingman on foot does not walk off unless its goal is that far down. */
    static final double EDGE_DROP = 3.0;

    /**
     * 0.1.11.316 (N1): true when the step ahead along {@code want} leads into lava, fire or another hazard, or off an edge of
     * more than {@link #EDGE_DROP} blocks while the goal is not as far down ({@code rise}: the goal's height above the feet).
     */
    private boolean edgeAhead(Vec3 want, double rise) {
        double flat = Math.sqrt(want.x * want.x + want.z * want.z);
        if (flat < 1.0E-3) return false;
        Vec3 ahead = self.position().add(want.x / flat * 0.7, 0, want.z / flat * 0.7);
        BlockPos at = BlockPos.containing(ahead.x, ahead.y + 1.0E-3, ahead.z);
        for (int dy = -1; dy <= 1; dy++) if (WingmanPathing.dangerous(self.level().getBlockState(at.above(dy)))) return true;
        double drop = WingmanSpace.floorGap(self.level(), ahead);
        if (drop > EDGE_DROP && rise > -drop + 1.0) return true;
        // what it would land on
        if (drop > 0.5) {
            BlockPos below = BlockPos.containing(ahead.x, ahead.y - drop - 0.5, ahead.z);
            if (WingmanPathing.dangerous(self.level().getBlockState(below)) || WingmanPathing.dangerous(self.level().getBlockState(below.above()))) return true;
        }
        return false;
    }

    /** The upward speed of a jump or a thruster hop to {@code rise} blocks above the feet (and the sound, the counter). */
    private double hop(double rise) {
        double h = Mth.clamp(rise + 0.5, 1.0, 7.5);
        boolean thrust = rise > 1.3;
        hopped(thrust);
        return Math.sqrt(2 * GRAVITY * h) * 1.08;
    }

    private void hopped(boolean thrust) {
        hopCooldown = 10;
        self.show(WingmanEntity.DATA_HOPS, ((self.hops() >> 1) + 1 << 1) | (thrust ? 1 : 0));
        if (thrust) {
            self.sound(mio_icif_sounds.WINGMAN_BOOST.get(), 0.6F, 1.15F);
            if (self.level() instanceof ServerLevel world) world.sendParticles(ParticleTypes.POOF, self.getX(), self.getY() + 0.05, self.getZ(), 6, 0.2, 0.02, 0.2, 0.03);
        }
    }

    /** True when {@code e} stands on a floor (its onGround, or a solid block right under its feet: a still mob never updates onGround). */
    boolean standsOnFloor(LivingEntity e) {
        if (e.onGround()) return true;
        BlockPos under = BlockPos.containing(e.getX(), e.getY() - 0.05, e.getZ());
        var shape = self.level().getBlockState(under).getCollisionShape(self.level(), under);
        return !shape.isEmpty() && under.getY() + shape.max(Direction.Axis.Y) >= e.getY() - 0.06;
    }

    void save(CompoundTag tag) { if (stance != STANCE_AUTO) tag.putByte("Stance", stance); }   // 0.1.11.227

    void load(CompoundTag tag) { setStance(tag.getByte("Stance")); }
}
