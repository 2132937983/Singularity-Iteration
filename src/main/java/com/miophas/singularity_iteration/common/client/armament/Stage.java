// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;

/**
 * 0.1.12 (KINESIS): the player that is being drawn, from the moment its model is posed until it is done. Whatever draws a part of it in between (skin, armour of any mod,
 * things in the hands) finds the bones here.
 */
public final class Stage {
    @Nullable private static Stage now;

    final LivingEntity who;
    final HumanoidModel<?> model;
    final Frame frame;
    final float[] gear;
    /** The body bends: it is not (only) the six stiff parts of the game. */
    final boolean bent;
    /** Its own movement is in the picture, and with it what it holds. */
    final boolean leads;
    final Puppet puppet;

    private Stage(LivingEntity who, HumanoidModel<?> model, Frame frame, float[] gear, Puppet puppet, float own, float loose) {
        this.who = who;
        this.model = model;
        this.frame = frame;
        this.gear = gear;
        this.puppet = puppet;
        leads = own > 0;
        bent = leads || loose > 0;
    }

    /** own: how much of the picture is the movement of {@code puppet}, 0..1; loose: how much the joints of a pose of the game are bent. */
    static void set(LivingEntity who, HumanoidModel<?> model, Frame frame, float[] gear, Puppet puppet, float own, float loose) { now = new Stage(who, model, frame, gear, puppet, own, loose); }

    static void clear() { now = null; }

    private static final Set<HumanoidModel<?>> TOUCHED = Collections.newSetFromMap(new WeakHashMap<>());

    /** The pivots of {@code m} are not where the game left them; it puts back only those that it moves itself, and all players of one kind share a model. */
    static void touch(HumanoidModel<?> m) { TOUCHED.add(m); }

    /** Before the game poses {@code m}. */
    public static void rests(HumanoidModel<?> m) {
        if (TOUCHED.isEmpty() || !TOUCHED.remove(m)) return;
        for (ModelPart p : new ModelPart[]{m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) {
            var at = p.getInitialPose();
            p.setPos(at.x, at.y, at.z);
            p.setRotation(at.xRot, at.yRot, at.zRot);
        }
    }

    /** After the game, flight and the keyframes of a suit have posed a player. {@code busy}: one of the two last has the body. */
    public static void pose(HumanoidModel<?> m, Player p, float partial, float headYaw, float headPitch, boolean busy) {
        Puppet.pose(m, p, partial, headYaw, headPitch, busy);
        if (Arms.wanted()) Worn.covers(m, p);
    }

    /** What is known of {@code who}, while it is drawn. */
    @Nullable
    static Stage of(LivingEntity who) { return now != null && now.who == who ? now : null; }

    /** Who is drawn with {@code m} now; null: nobody that we know of. */
    @Nullable
    static LivingEntity wearer(HumanoidModel<?> m) { return now != null && now.model == m ? now.who : null; }

    /** From the bones of {@code who}, as it is drawn now with {@code m}, into {@code out} ({@link Body#bone}); {@code model}: from the space of the game's model. False: it has only the six parts of the game. */
    public static boolean bones(LivingEntity who, HumanoidModel<?> m, Matrix4f model, Matrix4f[] out) {
        if (now == null || now.who != who || now.model != m || !now.bent) return false;
        Body.bones(now.frame, model, out);
        return true;
    }

    /** The bones that carry what is drawn now with the six parts of the game; null: those parts are all there is. */
    @Nullable
    static Stage bent() { return now != null && now.bent ? now : null; }

    /** A body that the game has posed, read from its six parts. */
    static Frame read(HumanoidModel<?> m, Frame out) {
        read(out, Frame.Joint.HEAD, m.head);
        read(out, Frame.Joint.BODY, m.body);
        read(out, Frame.Joint.RIGHT_ARM, m.rightArm);
        read(out, Frame.Joint.LEFT_ARM, m.leftArm);
        read(out, Frame.Joint.RIGHT_LEG, m.rightLeg);
        read(out, Frame.Joint.LEFT_LEG, m.leftLeg);
        return out.joined();
    }

    private static void read(Frame out, Frame.Joint j, ModelPart p) { out.read(j, p.x, p.y, p.z, p.xRot, p.yRot, p.zRot); }

    /** The six parts stand as near to the bones as they can: what knows nothing of elbows and knees is at least in the right place. */
    static void write(Frame f, HumanoidModel<?> m) {
        float[] v = new float[6];
        write(f.write(Frame.Joint.HEAD, v), m.head);
        write(f.write(Frame.Joint.BODY, v), m.body);
        write(f.write(Frame.Joint.RIGHT_ARM, v), m.rightArm);
        write(f.write(Frame.Joint.LEFT_ARM, v), m.leftArm);
        write(f.write(Frame.Joint.RIGHT_LEG, v), m.rightLeg);
        write(f.write(Frame.Joint.LEFT_LEG, v), m.leftLeg);
    }

    private static void write(float[] v, ModelPart p) {
        p.setPos(v[0], v[1], v[2]);
        p.setRotation(v[3], v[4], v[5]);
    }

    /** The bone that the hand of an arm ends on, for what other mods put into it. */
    static Bone hand(boolean right) { return right ? Bone.HAND_R : Bone.HAND_L; }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Ends {
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        static void before(RenderPlayerEvent.Pre event) { clear(); }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        static void after(RenderPlayerEvent.Post event) { clear(); }
    }
}
