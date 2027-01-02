// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.488 (BASTION IV): the parts of the blocks of a base that move: the same faces with the same picture, in the light of the room ({@link RoomLight}). */
public final class CubePen {
    private CubePen() { }

    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/block/bastion/cube.png");
    private static final RenderType BODY = RenderType.entitySolid(PICTURE);

    public static VertexConsumer begin(MultiBufferSource buffers) { return buffers.getBuffer(BODY); }

    /** place: from the space of the faces to that of the pose, or null for the same. Glass is not drawn here: none of it moves. */
    public static void draw(List<Face> faces, PoseStack.Pose pose, Matrix4f place, VertexConsumer vc, int light) { draw(faces, null, 0, pose, place, vc, light); }

    /** wall: the light it had in the wall ({@link WallLight}), or null; keeps: how much of it it has still, 0..1. */
    static void draw(List<Face> faces, @Nullable int[] wall, float keeps, PoseStack.Pose pose, Matrix4f place, VertexConsumer vc, int light) {
        RoomLight.Keeps own = wall != null && keeps > 0 && vc instanceof RoomLight.Keeps k ? k : null;
        int i = -8;
        Matrix4f at = place == null ? pose.pose() : new Matrix4f(pose.pose()).mul(place);
        Vector3f n = new Vector3f();
        for (Face f : faces) {
            i += 8;
            if (f.what() == Face.CLEAR) continue;
            n.set(Cell.step(f.side(), 0), Cell.step(f.side(), 1), Cell.step(f.side(), 2));
            if (place != null) place.transformDirection(n).normalize();
            boolean lit = f.what() == Face.LIT;
            float[] p = f.p(), t = f.uv(), o = f.open();
            for (int k = 0; k < 4; k++) {
                float shines = lit ? 1 : o[k] - 1;
                boolean in = own != null && wall[i + k * 2 + 1] != WallLight.NONE;
                if (in) own.keeps(wall[i + k * 2], wall[i + k * 2 + 1], keeps);
                boolean bright = lit || shines > .4F && !in;      // a lamp of its own shines on it
                int s = Math.round(255 * (bright ? Math.min(1, shines) : .55F + .45F * Math.min(1, o[k])));
                vc.addVertex(at, p[k * 3], p[k * 3 + 1], p[k * 3 + 2]).setColor(s, s, s, 255).setUv(t[k * 2], t[k * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(bright ? LightTexture.FULL_BRIGHT : light).setNormal(pose, n.x, n.y, n.z);
            }
        }
    }
}
