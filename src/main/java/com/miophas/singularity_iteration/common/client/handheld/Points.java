// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.handheld;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.464: where the end of a thing in the hand is in the world, as it was drawn last: there the light of the shot, the beam and the
 * line of the rod begin. The own hand is drawn through another lens than the world: its point is taken over by where it lies on the screen.
 */
public final class Points {
    /** Older than this (ms) it is not where the hand is now. */
    private static final long FRESH = 150;
    private static final Matrix4f WORLD_LENS = new Matrix4f();
    private static boolean world, known;
    static { ClientState.onLevelEnd(() -> known = false); }

    /** From the eye (own hand), or in the world. */
    private Vector3f eye;
    private Vec3 at;
    private long seen, when;

    /** What is drawn now is drawn into the world, and for the eye. */
    static boolean inWorld() { return world && !IrisCompat.isShadowPass(); }

    void clear() { eye = null; at = null; }

    /** Where {@code body} has the end of what it holds; null: nothing of ours, or not drawn. */
    @Nullable
    public static Vec3 of(LivingEntity body, InteractionHand hand) {
        Held h = Held.last(body, hand);
        return h == null || Arms.thing(body.getItemInHand(hand)) == null ? null : h.end.get(body);
    }

    /** 0.1.11.465: the same of its other end: the back of a launcher, the foot of a blade. */
    @Nullable
    public static Vec3 root(LivingEntity body, InteractionHand hand) {
        Held h = Held.last(body, hand);
        return h == null || Arms.thing(body.getItemInHand(hand)) == null ? null : h.root.get(body);
    }

    @Nullable
    Vec3 get(LivingEntity body) {
        Minecraft mc = Minecraft.getInstance();
        boolean own = body == mc.player && mc.options.getCameraType().isFirstPerson();
        if (Util.getMillis() - (own ? seen : when) > FRESH) return null;
        if (!own) return at;
        if (eye == null) return null;
        Camera camera = mc.gameRenderer.getMainCamera();
        Vector3f v = camera.rotation().transform(new Vector3f(eye));
        return camera.getPosition().add(v.x, v.y, v.z);
    }

    /** {@code p}: in the space of {@code pose}, which was used to draw it; false: that was no picture of the world. */
    public boolean mark(PoseStack.Pose pose, Vector3f p, boolean own) {
        Vector3f v = pose.pose().transformPosition(p);
        if (!own) {
            if (!inWorld()) return false;                 // a picture of the body in a window, or its shadow
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            at = cam.add(v.x, v.y, v.z);
            when = Util.getMillis();
            return true;
        }
        if (!known) return false;
        RenderSystem.getModelViewMatrix().transformPosition(v);
        float far = v.length();
        Vector3f screen = RenderSystem.getProjectionMatrix().transformProject(new Vector3f(v));
        Matrix4f back = WORLD_LENS.invert(new Matrix4f());
        Vector3f near = back.transformProject(new Vector3f(screen.x, screen.y, -1)), beyond = back.transformProject(new Vector3f(screen.x, screen.y, 0.5F));
        eye = near.add(beyond.sub(near).normalize(Math.max(0, far - near.length())));
        seen = Util.getMillis();
        return true;
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Lens {
        @SubscribeEvent
        static void stage(RenderLevelStageEvent event) {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                WORLD_LENS.set(event.getProjectionMatrix());
                world = known = true;
            } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) world = false;
        }
    }
}
