// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.armament.Actor;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.handheld.Handhelds;
import com.miophas.singularity_iteration.common.client.handheld.Held;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.item.tools.WrenchRules;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_wrench_elc;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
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
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 0.1.12 (KINESIS): one player as the bones of this mod move it. It reads what the player does (how it goes, where it looks, what its hands do) and nothing is sent for
 * it. The game poses its model first; then the two poses are mixed, and while the game's own has to be seen (swimming, riding, sleeping, a flight in maneuver mode, a
 * keyframe of the suit) it goes over into that one within a quarter of a second, and back.
 *
 * <p>Only who wears a piece of the three suits or holds one of the new things is moved like this. Everybody else is left to the game.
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
    private float mine, over = 1, flight, power;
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
        if (!Arms.wanted()) return false;
        for (EquipmentSlot s : Worn.SLOTS) {
            String name = SuitGlowLayer.modelOf(p.getItemBySlot(s));
            if (name != null && Arms.suit(name, false) != null) return true;
        }
        return false;
    }

    /** The game's own pose has to be seen: this body does not know that one yet. */
    private static boolean leaves(Player p, HumanoidModel<?> m, boolean busy) {
        if (busy || m.riding || m.swimAmount > 0 || p.isFallFlying() || p.isAutoSpinAttack() || p.isSleeping() || p.isSpectator() || p.deathTime > 0) return true;
        if (p.getPose() != Pose.STANDING && p.getPose() != Pose.CROUCHING) return true;
        if (p.onClimbable() && !p.onGround() || p.isInWater() && !p.onGround()) return true;
        return Fittings.dressing(p) || BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getNamespace().equals("slashblade");
    }

    /**
     * After everything else has posed {@code m}. {@code headYaw}, {@code headPitch}: as the game gives them, degrees. {@code busy}: flight or a keyframe has the body.
     */
    static void pose(HumanoidModel<?> m, Player p, float partial, float headYaw, float headPitch, boolean busy) {
        Stage.clear();
        if (m.young || !(m instanceof PlayerModel<?>)) return;
        boolean world = Fittings.inLevel() || IrisCompat.isShadowPass();
        Arms.Thing main = Arms.thing(p.getMainHandItem()), off = Arms.thing(p.getOffhandItem());
        boolean suited = wears(p);
        Puppet it = last(p, world ? WORLD : WINDOW);
        if (!suited && main == null && off == null && (it == null || it.mine <= 0)) return;
        if (it == null) it = of(p, world ? WORLD : WINDOW);
        it.step(m, p, partial, headYaw, headPitch, busy, world, suited, main, off);
    }

    private void step(HumanoidModel<?> m, Player p, float partial, float headYaw, float headPitch, boolean busy, boolean world, boolean suited, @Nullable Arms.Thing main, @Nullable Arms.Thing off) {
        boolean wanted = (suited || main != null || off != null) && !leaves(p, m, busy);
        float dt = advance(world ? (p.tickCount + partial) / 20.0 : Util.getMillis() / 1000.0, wanted);
        Stage.read(m, game);

        lead(p, main, off);
        Intent in = actor.in;
        if (world) moves(p, partial, Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), Mth.wrapDegrees(p.yBodyRot - p.yBodyRotO) * 20); else stands();
        in.lookDown = headPitch;
        in.lookLeft = -headYaw * (mirrored ? -1 : 1);
        in.sneak = p.isCrouching();
        holds(p, partial, main, off, dt);
        if (world && thingIsWrench()) reach(p, p.getPosition(partial), new Vector3f(), Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), 16 / .9375F / p.getScale()); else actor.held = null;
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
        Stage.set(p, m, shown, gear, this, w);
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
        moves(p, partial, p.getViewYRot(partial), Mth.wrapDegrees(p.getYRot() - p.yRotO) * 20);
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
        var rig = thing == null ? null : Handhelds.rig(stack);
        Held held = rig == null ? null : Held.of(p, hand, stack, rig, partial);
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
    void moves(Player p, float partial, float yaw, float turns) {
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
        boolean up = air > 0 && (v.y > 20 || air > 2);                           // a step down is no fall
        in.left = s * (float) (Math.cos(a) * v.x + Math.sin(a) * v.z);
        in.ahead = (float) (-Math.sin(a) * v.x + Math.cos(a) * v.z);
        in.ground = !up;
        in.up = up ? (float) v.y : 0;
        in.height = up ? ground : 0;
        in.turning = -s * turns;
        // whether another player flies is not told; who stands in the air does
        in.flying = up && (p.getAbilities().flying || p != Minecraft.getInstance().player && air > 8 && Math.abs(goes.y) < .03 && Math.abs(went.y) < .03);
    }

    /** Pixels to the ground, as far as it matters. */
    private static float below(Player p) {
        Vec3 from = p.position();
        HitResult hit = p.level().clip(new ClipContext(from, from.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return (float) ((hit.getType() == HitResult.Type.MISS ? 8 : from.y - hit.getLocation().y) * 16 / .9375 / p.getScale());
    }

    private boolean thingIsWrench() { return wield.thing() != null && wield.thing().hold().equals("wrench"); }

    /** What the suit does with itself: swept back in fast flight, open at full power. */
    private void swept(Player p, float partial, float dt) {
        Intent in = actor.in;
        float total = (float) Math.sqrt(in.ahead * in.ahead + in.left * in.left + in.up * in.up);
        float to = Flyers.inManeuver(p) ? Math.max(.35F, Math.min(1, Flyers.throttleOf(p, partial))) : in.flying && !in.ground ? Math.max(.35F, Math.min(1, total / 260)) : 0;
        flight += (to - flight) * (1 - (float) Math.exp(-dt * 6));
        power += (Math.max(mine > 0 ? in.work : 0, flight > .7F ? 1 : 0) - power) * (1 - (float) Math.exp(-dt * 5));
        gear[Gear.FLIGHT.ordinal()] = flight;
        gear[Gear.POWER.ordinal()] = power;
        gear[Gear.FOLD.ordinal()] = 1 - power;
    }

    /** An arm that does something of the game's own (a bow of another mod, food, a punch, an older tool) does it in the game's way, from this body's shoulder. */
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
        if (its != HumanoidModel.ArmPose.EMPTY && its != HumanoidModel.ArmPose.ITEM || other.isTwoHanded()) return true;
        return Handhelds.rig(p.getMainHandItem()) != null && Arms.thing(p.getMainHandItem()) == null || Handhelds.rig(p.getOffhandItem()) != null && Arms.thing(p.getOffhandItem()) == null;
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
