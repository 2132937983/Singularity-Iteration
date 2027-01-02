// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.client.flight.JetpackSoundClient;
import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.advent.Welcome;
import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.bastion.GearWallView;
import com.miophas.singularity_iteration.common.client.handheld.Held;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.item.tools.WrenchRules;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_wrench_elc;
import com.miophas.singularity_iteration.common.kinesis.Body;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import com.miophas.singularity_iteration.common.kinesis.Way;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (KINESIS): one player as the bones of this mod move it. It reads what the player does (how it goes, where it looks, what its hands do) and nothing is sent for
 * it. The game poses its model first; then the two poses are mixed. A flight in maneuver mode, a keyframe of the suit and the putting on of armour have poses of their own:
 * then it goes over into that one within a quarter of a second, and back, and only the elbows and knees of that one are bent here.
 *
 * <p>Only who wears a piece of the three suits, other armour or a pack of ours, or holds one of the new things is moved like this. Everybody else is left to the game.
 */
final class Puppet {
    /** In the world; in a window; the own right hand before the eye; the own left. */
    static final int WORLD = 0, WINDOW = 1, FIRST = 2;
    private static final EntityState<Puppet[]> OF = EntityState.perLife();
    /** Seconds from one pose to the other. */
    private static final float OVER = .25F;
    /** How far a body that sneaks is set down by the game, in the pixels of its model. This one bends its knees instead. */
    private static final float SNEAK = 2 / .9375F;

    Actor actor = new Actor();
    Wield wield = new Wield();
    private final Frame game = new Frame(), own = new Frame(), kept = new Frame(), shown = new Frame();
    private final float[] gear = Shells.still();
    private double time = Double.NaN;
    /** How much of the picture is its own movement; how much of a pose from before a jump is gone. */
    private float mine, loose, over = 1, flight, power, push;
    /** How much each arm is left to the game: left, right. */
    private final float[] lent = new float[2];
    /** The thing in front is led by the left hand: the whole body is its own mirror image. */
    boolean mirrored;
    /** How much higher it is drawn than it stands, pixels. */
    float lift;
    private boolean posed;
    InteractionHand hand = InteractionHand.MAIN_HAND;

    // what the world says of it, tick by tick
    private int tick = Integer.MIN_VALUE, air;
    private Vec3 went = Vec3.ZERO, goes = Vec3.ZERO;
    private float ground;
    private BlockPos machine;

    static Puppet of(Player p, int which) {
        Puppet[] all = OF.getOrCreate(p, () -> new Puppet[4]);
        if (all[which] == null) all[which] = new Puppet();
        return all[which];
    }

    @Nullable
    static Puppet last(LivingEntity p, int which) {
        Puppet[] all = OF.get(p);
        return all == null ? null : all[which];
    }

    // ---------------------------------------------------------------- who is moved
    private static boolean wears(Player p) {
        for (EquipmentSlot s : Worn.SLOTS) {
            String name = SuitGlowLayer.modelOf(p.getItemBySlot(s));
            if (name != null && Arms.suit(name, false) != null || s != EquipmentSlot.HEAD && Worn.wear(p, s) != null) return true;
        }
        return false;
    }

    /** Another mod leads this body. */
    private static boolean leaves(Player p) { return p.isSpectator() || BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getNamespace().equals("slashblade"); }

    /** What the body does instead of standing, walking, falling and flying. */
    private static Way way(Player p, HumanoidModel<?> m, float partial, boolean world) {
        if (p.deathTime > 0) return Way.LIMP;
        if (p.isSleeping()) return Way.SLEEP;
        if (p.isAutoSpinAttack()) return Way.SPIN;
        if (p.isFallFlying()) return Way.GLIDE;
        if (m.riding) return Way.RIDE;
        boolean wet = p.isInWater() || p.isInFluidType((type, height) -> p.canSwimInFluidType(type));
        if (p.isVisuallySwimming()) return wet ? Way.SWIM : Way.CRAWL;
        if (p.onGround() || p.getAbilities().flying || p.isPassenger()) return Way.NONE;
        return wet ? Way.TREAD : world && p.onClimbable() ? Way.CLIMB : Way.NONE;
    }

    /** What belongs to a way: how the game has laid the body, what it sits on, where the ladder is. */
    private void goes(Way way, Player p, float partial, float yaw) {
        Intent in = actor.in;
        in.way = way;
        in.oar[0] = in.oar[1] = -1;
        float flat = p.isFallFlying() ? 0 : p.getSwimAmount(partial);            // also while it gets up again
        if (flat > 0) in.lookDown = Mth.lerp(flat, in.lookDown, p.isInWater() ? -90 : in.lookDown - 90);
        switch (way) {
            case GLIDE -> { float t = p.getFallFlyingTicks() + partial; in.lookDown = Mth.lerp(Math.min(1, t * t / 100), in.lookDown, -90); }
            case SPIN -> in.lookDown = -90;
            case SLEEP, LIMP -> in.lookDown = in.lookLeft = 0;
            case CLIMB -> in.wall = (mirrored ? 1 : -1) * Mth.wrapDegrees(wall(p, yaw) - yaw);
            case RIDE -> {
                in.astride = p.getVehicle() instanceof LivingEntity ? 1 : 0;
                if (p.getVehicle() instanceof Boat boat && boat.getFirstPassenger() == p)
                    for (int s = 0; s < 2; s++) if (boat.getPaddleState(s)) in.oar[mirrored ? 1 - s : s] = boat.getRowingTime(s, partial);
            }
            default -> { }
        }
    }

    /** Where the ladder or the vine is that {@code p} hangs on: the side that is nearest to ahead, as a yaw of the game. */
    private static float wall(Player p, float yaw) {
        BlockState on = p.level().getBlockState(p.getLastClimbablePos().orElse(p.blockPosition()));
        if (on.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return on.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite().toYRot();
        float best = yaw, off = 999;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var side = PipeBlock.PROPERTY_BY_DIRECTION.get(d);
            float turn = Math.abs(Mth.wrapDegrees(d.toYRot() - yaw));
            if (on.hasProperty(side) && on.getValue(side) && turn < off) { best = d.toYRot(); off = turn; }
        }
        return best;
    }

    /**
     * After everything else has posed {@code m}. {@code headYaw}, {@code headPitch}: as the game gives them, degrees. {@code busy}: flight or a keyframe has the body.
     */
    static void pose(HumanoidModel<?> m, Player p, float partial, float headYaw, float headPitch, boolean busy) {
        Stage.clear();
        if (m.young || !(m instanceof PlayerModel<?>)) return;
        boolean world = Fittings.inLevel() || IrisCompat.isShadowPass(), moves = FcsClientConfig.bodyMotion();
        Arms.Thing main = moves ? Arms.thing(p.getMainHandItem()) : null, off = moves ? Arms.thing(p.getOffhandItem()) : null;
        boolean suited = moves && wears(p);
        Puppet it = last(p, world ? WORLD : WINDOW);
        boolean served = world && moves && GearWallView.reach(p, partial) > 0;      // 0.1.11.470
        if (!suited && !served && main == null && off == null && (it == null || it.mine <= 0 && it.loose <= 0)) return;
        if (it == null) it = of(p, world ? WORLD : WINDOW);
        it.step(m, p, partial, headYaw, headPitch, busy, world, suited, main, off);
    }

    private void step(HumanoidModel<?> m, Player p, float partial, float headYaw, float headPitch, boolean busy, boolean world, boolean suited, @Nullable Arms.Thing main, @Nullable Arms.Thing off) {
        Arrays.fill(meet, 0);
        met = world && FcsClientConfig.bodyMotion() && Fittings.welcome(p, partial, meet, this::struck);
        float handed = world && FcsClientConfig.bodyMotion() ? GearWallView.reach(p, partial) : 0;
        if (handed > 0) {
            int arm = p.getMainArm() == HumanoidArm.RIGHT ? Welcome.ARM_R : Welcome.ARM_L;
            meet[arm] = Math.max(meet[arm], handed);
            met = true;
        }
        boolean ours = (suited || met || main != null || off != null) && !leaves(p), wanted = ours && !busy;
        float dt = advance(world ? (p.tickCount + partial) / 20.0 : Util.getMillis() / 1000.0, wanted), yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
        Stage.read(m, game);
        loose = loose < 0 ? ours && busy ? 1 : 0 : Mth.clamp(loose + (ours && busy ? dt : -dt) / OVER, 0, 1);
        if (loose > 0) game.mix(new Frame().set(game).limber(p.onGround() ? 0 : 26), soft(loose));

        lead(p, main, off);
        Intent in = actor.in;
        Way way = way(p, m, partial, world);
        if (world) moves(p, partial, yaw, Mth.wrapDegrees(p.yBodyRot - p.yBodyRotO) * 20, way); else stands();
        in.lookDown = headPitch;
        in.lookLeft = -headYaw * (mirrored ? -1 : 1);
        in.sneak = p.isCrouching();
        goes(way, p, partial, yaw);
        holds(p, partial, main, off, dt);
        meets(p);
        if (world && thingIsWrench()) reach(p, p.getPosition(partial), new Vector3f(), yaw, 16 / .9375F / p.getScale()); else actor.held = null;
        if (wanted || mine > 0) runs(dt);
        swept(p, partial, dt);

        float w = soft(mine);
        if (w > 0) {
            own.set(actor.body.bones, lift = p.isCrouching() ? SNEAK : 0);
            if (mirrored) own.mirror();
            lend(m, p, dt);
        }
        shown.set(game).mix(own, w);
        if (over < 1) shown.set(new Frame().set(kept).mix(shown, soft(over)));
        if (w > 0) { Stage.write(shown, m); Stage.touch(m); }
        Stage.set(p, m, shown, gear, this, w, loose);
    }

    /** How much head, chest, arms and legs go to meet what comes ({@link Welcome}), left and right as the game has them; whether anything comes. */
    private final float[] meet = new float[6];
    private boolean met;

    /** The body goes to meet its armour, with what it has to spare: hands that hold or do something go on with that, legs that carry it go on walking ({@link Body} sees to that). */
    private void meets(Player p) {
        Intent in = actor.in;
        boolean still = in.way == Way.NONE;
        float hands = !still || p.swinging || p.isUsingItem() || !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty() ? 0 : 1;
        in.meetHead = still ? meet[Welcome.HEAD] : 0;
        in.meetChest = meet[Welcome.CHEST] * hands;
        in.meetArmL = meet[mirrored ? Welcome.ARM_R : Welcome.ARM_L] * hands;
        in.meetArmR = meet[mirrored ? Welcome.ARM_L : Welcome.ARM_R] * hands;
        in.meetLegL = still ? meet[mirrored ? Welcome.LEG_R : Welcome.LEG_L] : 0;
        in.meetLegR = still ? meet[mirrored ? Welcome.LEG_L : Welcome.LEG_R] : 0;
    }

    /** A part has gone home: the body gives way a little. */
    private void struck(Assembly.Part part, float power, boolean ahead) {
        Bone b = part.bone >= 0 ? Bone.ALL[part.bone] : Frame.of(Frame.Joint.ALL[part.joint])[0];
        if (mirrored && b.ordinal() >= Bone.SHOULDER_L.ordinal()) b = Bone.ALL[(b.ordinal() - Bone.SHOULDER_L.ordinal() ^ 1) + Bone.SHOULDER_L.ordinal()];
        actor.body.knock(b, power, ahead ? 1 : -1);
    }

    Frame own() { return own; }

    /** It was drawn a moment ago. */
    boolean fresh(Player p, float partial) { return Math.abs((p.tickCount + partial) / 20.0 - time) < .3; }

    // ---------------------------------------------------------------- what its owner sees
    /** One hand before the own eye, with {@code thing} in it. The game itself sways the picture with every step. */
    void sees(Player p, Arms.Thing thing, ItemStack stack, InteractionHand hand, boolean left, float partial) {
        mirrored = left;
        this.hand = hand;
        float dt = advance((p.tickCount + partial) / 20.0, true);
        actor.first = true;
        actor.sight.sway = 0;
        moves(p, partial, p.getViewYRot(partial), Mth.wrapDegrees(p.getYRot() - p.yRotO) * 20, Way.NONE);
        actor.in.lookDown = p.getViewXRot(partial);
        actor.in.sneak = p.isCrouching();
        actor.in.taken = !p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).isEmpty();
        uses(p, partial, thing, stack, hand, dt);
        runs(dt);
    }

    private void runs(float dt) {
        if (dt <= 0 && posed) return;
        posed = true;
        for (float left = dt; ; left -= .05F) {
            actor.step(Math.min(left, .05F), 1);
            if (left <= .05F) return;
        }
    }

    static float soft(float x) { float t = Math.max(0, Math.min(1, x)); return t * t * (3 - 2 * t); }

    /** Time goes on, for what is drawn twice in one picture only once. */
    private float advance(double now, boolean wanted) {
        double dt = now - time;
        if (!(dt > -1 && dt < 1)) {                                              // it was out of sight: it begins anew
            actor = new Actor();
            wield = new Wield();
            mine = wanted ? 1 : 0;
            loose = -1;
            over = 1;
            tick = Integer.MIN_VALUE;
            time = now;
            posed = false;
            return 0;
        }
        if (dt <= 0) return 0;
        time = now;
        if (wanted && mine <= 0) { actor = new Actor(); wield = new Wield(); posed = false; }
        mine = Math.max(0, Math.min(1, mine + (float) dt * (wanted ? 1 : -1) / OVER));
        over = Math.min(1, over + (float) dt / OVER);
        return (float) dt;
    }

    /** Which hand leads: the one that is used, else the main one. */
    private void lead(Player p, @Nullable Arms.Thing main, @Nullable Arms.Thing off) {
        boolean second = off != null && (main == null || p.isUsingItem() && p.getUsedItemHand() == InteractionHand.OFF_HAND);
        hand = second ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        boolean left = (main != null || off != null) && second == (p.getMainArm() == HumanoidArm.RIGHT);
        if (left == mirrored) return;
        mirrored = left;
        kept.set(shown);
        over = mine > 0 ? 0 : 1;
    }

    private void holds(Player p, float partial, @Nullable Arms.Thing main, @Nullable Arms.Thing off, float dt) {
        Arms.Thing thing = hand == InteractionHand.MAIN_HAND ? main : off;
        ItemStack stack = p.getItemInHand(hand);
        actor.in.taken = !p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).isEmpty();
        uses(p, partial, thing, stack, hand, dt);
    }

    /** {@link Wield} is told what {@code Held} has seen. */
    void uses(Player p, float partial, @Nullable Arms.Thing thing, ItemStack stack, InteractionHand hand, float dt) {
        Held held = thing == null ? null : Held.of(p, hand, stack, thing, partial);
        if (thing != null && thing.hold().equals("wrench")) aim(p, partial, stack);
        wield.step(dt, actor, held == null ? null : thing, held == null ? null : held.input(), held == null ? null : held.channels());
    }

    /** What does not belong to a body that only its picture is seen of. */
    private void stands() {
        Intent in = actor.in;
        in.left = in.ahead = in.up = in.turning = in.height = 0;
        in.ground = true;
        in.flying = false;
    }

    /** How it goes, in the direction {@code yaw} that it faces; between two ticks as the game moves it. turns: degrees a second, to the right. */
    void moves(Player p, float partial, float yaw, float turns, Way way) {
        Intent in = actor.in;
        if (p.tickCount != tick) {
            boolean next = p.tickCount == tick + 1;
            went = next ? goes : null;
            goes = new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo);
            if (goes.lengthSqr() > 16) goes = Vec3.ZERO;                         // it was put there
            if (went == null) went = goes;
            tick = p.tickCount;
            air = p.onGround() ? 0 : air + 1;
            ground = air == 0 ? 0 : below(p);
        }
        Vec3 v = went.lerp(goes, partial).scale(20 * 16 / .9375 / p.getScale());
        float a = yaw * Mth.DEG_TO_RAD, s = mirrored ? -1 : 1;
        boolean up = way != Way.NONE || air > 0 && (v.y > 20 || air > 2);         // a step down is no fall
        in.left = s * (float) (Math.cos(a) * v.x + Math.sin(a) * v.z);
        in.ahead = (float) (-Math.sin(a) * v.x + Math.cos(a) * v.z);
        in.ground = !up;
        in.up = up ? (float) v.y : 0;
        in.height = up ? ground : 0;
        in.turning = -s * turns;
        // whether another player flies is not told; who stands in the air does
        in.flying = up && way == Way.NONE && (p.getAbilities().flying || push > .05F || p != Minecraft.getInstance().player && air > 8 && Math.abs(goes.y) < .03 && Math.abs(went.y) < .03);
    }

    /** Pixels to the ground, as far as it matters. */
    private static float below(Player p) {
        Vec3 from = p.position();
        HitResult hit = p.level().clip(new ClipContext(from, from.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return (float) ((hit.getType() == HitResult.Type.MISS ? 8 : from.y - hit.getLocation().y) * 16 / .9375 / p.getScale());
    }

    private boolean thingIsWrench() { return wield.thing() != null && wield.thing().hold().equals("wrench"); }

    float[] gear() { return gear; }

    /** What the suit does with itself: swept back in fast flight, open at full power. What a pack does: turn. */
    private void swept(Player p, float partial, float dt) {
        Intent in = actor.in;
        float total = (float) Math.sqrt(in.ahead * in.ahead + in.left * in.left + in.up * in.up);
        Wear pack = Worn.wear(p, EquipmentSlot.CHEST);
        if (pack != null && pack.flies()) {                                       // fans: they turn as hard as they push, and lean the way they have to go
            push += (JetpackSoundClient.throttle(p) - push) * (1 - (float) Math.exp(-dt * 7));
            flight += ((push > .05F ? Math.max(0, Math.min(1, in.ahead / 130)) : 0) - flight) * (1 - (float) Math.exp(-dt * 6));
            power += ((push > .05F ? 1 : 0) - power) * (1 - (float) Math.exp(-dt * 6));
            gear[Gear.SPIN.ordinal()] = (gear[Gear.SPIN.ordinal()] + dt * push * 4.3F) % 1;
            gear[Gear.FLIGHT.ordinal()] = flight;
            gear[Gear.POWER.ordinal()] = power;
            gear[Gear.FOLD.ordinal()] = 1 - power;
            return;
        }
        push = 0;
        boolean still = met || !FcsClientConfig.suitGimmicks();
        float to = still ? 0 : in.way == Way.GLIDE || in.way == Way.SPIN ? 1 : in.way == Way.SWIM ? .5F : Flyers.inManeuver(p) ? Math.max(.35F, Math.min(1, Flyers.throttleOf(p, partial))) : in.flying && !in.ground ? Math.max(.35F, Math.min(1, total / 260)) : 0;
        flight += (to - flight) * (1 - (float) Math.exp(-dt * 6));
        power += ((still ? 0 : Math.max(mine > 0 ? in.work : 0, flight > .7F ? 1 : 0)) - power) * (1 - (float) Math.exp(-dt * 5));
        gear[Gear.FLIGHT.ordinal()] = flight;
        gear[Gear.POWER.ordinal()] = power;
        gear[Gear.FOLD.ordinal()] = 1 - power;
    }

    /** An arm that does something of the game's own (a bow of another mod, food, a punch) does it in the game's way, from this body's shoulder. */
    private void lend(HumanoidModel<?> m, Player p, float dt) {
        boolean led = actor.item != null, both = led && actor.in.hold.both() && (!actor.in.taken || actor.in.hold.name().equals("bow"));
        for (int s = 0; s < 2; s++) {
            boolean right = s == 1, main = right == (p.getMainArm() == HumanoidArm.RIGHT);
            boolean leads = led && right != mirrored;
            boolean gives = !leads && !both && game(m, p, right, main);
            float k = lent[s] = Math.max(0, Math.min(1, lent[s] + dt * (gives ? 9 : -5)));
            if (k <= 0) continue;
            k = soft(k);
            Bone up = right ? Bone.UPPERARM_R : Bone.UPPERARM_L, fore = right ? Bone.FOREARM_R : Bone.FOREARM_L, end = Stage.hand(right);
            for (Bone b : new Bone[]{up, fore, end}) own.turn[b.ordinal()].slerp(game.turn[b.ordinal()], k);
            own.place(up, fore.pivot, own.at[fore.ordinal()]);
            own.place(fore, end.pivot, own.at[end.ordinal()]);
        }
    }

    private static boolean game(HumanoidModel<?> m, Player p, boolean right, boolean main) {
        if (m.attackTime > 0 && (p.swingingArm == InteractionHand.MAIN_HAND) == main) return true;
        HumanoidModel.ArmPose its = right ? m.rightArmPose : m.leftArmPose, other = right ? m.leftArmPose : m.rightArmPose;
        return its != HumanoidModel.ArmPose.EMPTY && its != HumanoidModel.ArmPose.ITEM || other.isTwoHanded();
    }

    // ---------------------------------------------------------------- what the wrench is held at
    private int aimed = Integer.MIN_VALUE;

    /** The ring tells before the click what the click will do; it goes by the rules of the wrench itself. */
    private void aim(Player p, float partial, ItemStack stack) {
        if (p.tickCount == aimed) return;
        aimed = p.tickCount;
        wield.pull = Wield.Pull.NOTHING;
        if (!(p.pick(p.blockInteractionRange(), partial, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos at = hit.getBlockPos();
        var state = p.level().getBlockState(at);
        if (!WrenchRules.dismantlable(state)) return;
        Direction face = hit.getDirection();
        var does = p.level().getBlockEntity(at) instanceof mio_icif_storage_box_entity ? WrenchRules.Action.DISMANTLE
            : WrenchRules.consult(p.level(), at, state, p, WrenchRules.action(state, face, p.isShiftKeyDown(), mio_icif_wrench_elc.dismantlesFromFront(stack)), face);
        wield.pull = switch (does) { case DISMANTLE -> Wield.Pull.OUT; case NONE -> Wield.Pull.NOTHING; default -> Wield.Pull.TURN; };
        if (wield.pull != Wield.Pull.NOTHING) machine = at;
    }

    /** The edges of the machine that the field goes to, in the space of this body. {@code from}: the point of the world that is {@code origin} there; yaw: where the body faces. */
    void reach(Player p, Vec3 from, Vector3f origin, float yaw, float size) {
        actor.bond = machine == null ? 0 : wield.bond();
        if (actor.bond <= .01F) { actor.held = null; return; }
        if (actor.held == null) { actor.held = new Vector3f[6]; for (int i = 0; i < 6; i++) actor.held[i] = new Vector3f(); }
        float a = yaw * Mth.DEG_TO_RAD, sin = Mth.sin(a), cos = Mth.cos(a);
        Vec3 left = Math.abs(cos) > Math.abs(sin) ? new Vec3(Math.signum(cos), 0, 0) : new Vec3(0, 0, Math.signum(sin));        // the side of the block that is left from here
        Vec3 ahead = new Vec3(-left.z, 0, left.x), mid = Vec3.atCenterOf(machine);
        AABB box = new AABB(machine);
        for (int i = 0; i < 6; i++) {
            Vec3 w = mid.add(left.scale((i < 3) != mirrored ? .5 * box.getXsize() : -.5 * box.getXsize())).add(0, .4 - .4 * (i % 3), 0).add(ahead.scale(i % 3 == 1 ? -.15 : -.47)).subtract(from);
            float s = mirrored ? -1 : 1;
            actor.held[i].set(s * (float) (cos * w.x + sin * w.z), (float) w.y, (float) (-sin * w.x + cos * w.z)).mul(size).add(origin);
        }
    }
}
