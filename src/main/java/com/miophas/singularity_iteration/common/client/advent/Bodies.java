// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.advent.Follow;
import com.miophas.singularity_iteration.common.client.armament.Stage;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 0.1.11.463: the bodies of those who are being dressed, as they are drawn. A layer on the model notes where the joints are, after
 * everything that poses it (vanilla, the flight pose, the gun pose, other mods). Who is not drawn (the own body in first person,
 * somebody behind the camera) gets a body worked out from his yaw, his steps and his flight.
 */
public final class Bodies {
    private Bodies() {}

    private static final class Worn {
        final Body body = new Body();
        final Matrix4f[] joint = new Matrix4f[6], bone = new Matrix4f[Bone.ALL.length];
        boolean bends;
        final Follow follow = new Follow();
        long frame = -10;
        int tick = -1;
        double ground = Double.NEGATIVE_INFINITY;

        Worn() {
            for (int i = 0; i < 6; i++) joint[i] = new Matrix4f();
            for (int i = 0; i < bone.length; i++) bone[i] = new Matrix4f();
        }
    }

    private static final EntityState<Worn> WORN = EntityState.perLife();
    private static final Matrix4f M = new Matrix4f();
    private static final PoseStack PARTS = new PoseStack();

    private static Worn worn(Entity e) { return WORN.getOrCreate(e, Worn::new); }

    /** From a layer on the model of {@code e}, while it is drawn in the level. Costs nothing for who is not being dressed. */
    public static void note(HumanoidModel<?> model, PoseStack pose, LivingEntity e, float partial) {
        if (!Fittings.dressing(e) || !Fittings.inLevel() || IrisCompat.isShadowPass()) return;
        Worn w = worn(e);
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), at = e.getPosition(partial);
        M.translation((float) (cam.x - at.x), (float) (cam.y - at.y), (float) (cam.z - at.z)).mul(pose.last().pose());
        ModelPart[] parts = {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        for (int i = 0; i < 6; i++) {
            PARTS.pushPose();
            parts[i].translateAndRotate(PARTS);
            M.mul(PARTS.last().pose(), w.joint[i]);
            PARTS.popPose();
        }
        w.bends = Stage.bones(e, model, M, w.bone);                              // 0.1.11.469: what lies on a forearm goes with the forearm
        w.frame = Fittings.frame();
    }

    /** Once a tick for each wearer that is being dressed. */
    static void tick(Entity e) {
        Worn w = worn(e);
        if (w.tick == e.tickCount) return;
        w.tick = e.tickCount;
        w.follow.step(e.getX(), e.getY(), e.getZ());
        Vec3 from = e.position().add(0, 0.2, 0);
        HitResult hit = e.level().clip(new ClipContext(from, from.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
        w.ground = hit.getType() == HitResult.Type.MISS ? Double.NEGATIVE_INFINITY : hit.getLocation().y;
    }

    /** The body of {@code e} now, in blocks round its feet. It is used up at once: the next call for the same wearer writes over it. */
    public static Body of(Entity e, float partial) {
        Worn w = worn(e);
        Body b = w.body;
        b.bends = Fittings.frame() - w.frame <= 2 && w.bends;
        if (Fittings.frame() - w.frame <= 2) for (int i = 0; i < 6; i++) b.joint[i].set(w.joint[i]);
        else guess(e, partial, b);
        if (b.bends) for (int i = 0; i < b.bone.length; i++) b.bone[i].set(w.bone[i]);
        b.settle();
        b.floor = (float) (w.ground - Mth.lerp(partial, e.yOld, e.getY()));
        w.follow.trail(partial, b.trail);
        w.follow.flow(partial, b.flow);
        return b;
    }

    private static final float[][] PIVOT = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9F, 12, 0}, {1.9F, 12, 0}};

    private static void guess(Entity e, float partial, Body b) {
        float yaw = e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : e.getYRot(), pitch = 0, swing = 0, step = 0, look = 0;
        if (e instanceof LivingEntity l) {
            step = l.walkAnimation.position(partial) * 0.6662F;
            swing = Math.min(1, l.walkAnimation.speed(partial));
            look = Mth.lerp(partial, e.xRotO, e.getXRot()) * Mth.DEG_TO_RAD;
            if (l instanceof Player p && Flyers.inManeuver(p)) {
                pitch = Curve.clamp(Flyers.throttleOf(p, partial)) * 1.15F;
                swing = 0;
                look -= pitch;
            } else if (l.isVisuallySwimming() || l.isFallFlying()) {
                pitch = 1.45F;
                look = -1;
            }
        }
        float mid = e.getBbHeight() * 0.55F;
        for (int i = 0; i < 6; i++) {
            b.joint[i].identity().translate(0, mid, 0).rotateY((float) Math.PI - yaw * Mth.DEG_TO_RAD).rotateX(-pitch).translate(0, -mid, 0)
                .scale(-Body.SCALE, -Body.SCALE, Body.SCALE).translate(0, -1.501F, 0).translate(PIVOT[i][0] / 16, PIVOT[i][1] / 16, PIVOT[i][2] / 16);
            float turn = switch (i) {
                case 0 -> look;
                case 2, 5 -> Mth.cos(step + Mth.PI) * swing * (i == 2 ? 1F : 1.4F);
                case 3, 4 -> Mth.cos(step) * swing * (i == 3 ? 1F : 1.4F);
                default -> 0;
            };
            if (turn != 0) b.joint[i].rotateX(turn);
        }
    }
}
