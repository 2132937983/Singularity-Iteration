// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.client.handheld.HandFx;
import com.miophas.singularity_iteration.common.client.handheld.HandheldRenderer;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** 0.1.11.465: a stick of dynamite in the air turns over by the way it was thrown, and comes to lie on its side; its fuse burns. It was a picture that always faced the eye. */
final class Tumble {
    private static final EntityState<Tumble> ALL = EntityState.perLife();
    /** Where the fuse burns, in units of the model. */
    private static final float[] FUSE = {1.35F, 0.85F, -8.6F};
    /** Degrees a tick for something thrown as hard as it can be. */
    private static final float TURNS = 27, HARD = 0.8F;
    private float angle, lies, heading = Float.NaN, seen = Float.NaN;

    /** False: there is no such model, or the models are turned off. */
    static boolean render(Entity e, ItemStack stack, boolean rests, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Tumble t = ALL.getOrCreate(e, Tumble::new);
        float now = e.tickCount + partial, dt = t.seen == t.seen ? Mth.clamp(now - t.seen, 0, 5) : 0;
        t.seen = now;
        Vec3 v = e.getDeltaMovement();
        if (t.heading != t.heading) t.heading = v.horizontalDistanceSqr() > 1.0E-4 ? (float) Math.toDegrees(Math.atan2(v.x, v.z)) : e.getId() * 47 % 360;
        if (rests) t.angle += (Math.round(t.angle / 180) * 180 - t.angle) * (1 - (float) Math.exp(-0.45F * dt));
        else t.angle -= TURNS * Math.min(1, (float) v.length() / HARD) * dt;
        t.lies += ((rests ? 1 : 0) - t.lies) * (1 - (float) Math.exp(-0.6F * dt));
        pose.pushPose();
        pose.translate(0, Mth.lerp(t.lies, e.getBbHeight() / 2, 0.09F), 0);
        pose.mulPose(Axis.YP.rotationDegrees(t.heading + 180 + 35 * t.lies));
        pose.mulPose(Axis.XP.rotationDegrees(t.angle));
        boolean drawn = HandheldRenderer.fly(stack, pose, buffers, light);
        if (drawn) HandFx.fuse(pose.last(), FUSE, e.getId());
        pose.popPose();
        return drawn;
    }
}
