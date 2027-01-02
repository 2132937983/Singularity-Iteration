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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 0.1.11.488 (BASTION IV): the parts of the blocks of a base that move: the same faces with the same picture, in the light of the room ({@link RoomLight}). */
public final class CubePen {
    private CubePen() { }

    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/block/bastion/cube.png");
    private static final RenderType BODY = RenderType.entitySolid(PICTURE);

    public static VertexConsumer begin(MultiBufferSource buffers) { return buffers.getBuffer(BODY); }

    /** place: from the space of the faces to that of the pose, or null for the same. Glass is not drawn here: none of it moves. */
    public static void draw(List<Face> faces, PoseStack.Pose pose, Matrix4f place, VertexConsumer vc, int light) {
        Matrix4f at = place == null ? pose.pose() : new Matrix4f(pose.pose()).mul(place);
        Vector3f n = new Vector3f();
        for (Face f : faces) {
            if (f.what() == Face.CLEAR) continue;
            n.set(Cell.step(f.side(), 0), Cell.step(f.side(), 1), Cell.step(f.side(), 2));
            if (place != null) place.transformDirection(n).normalize();
            boolean lit = f.what() == Face.LIT;
            float[] p = f.p(), t = f.uv(), o = f.open();
            for (int k = 0; k < 4; k++) {
                float own = lit ? 1 : o[k] - 1;
                boolean bright = lit || own > .4F;      // a lamp of its own shines on it
                int s = Math.round(255 * (bright ? Math.min(1, own) : .55F + .45F * Math.min(1, o[k])));
                vc.addVertex(at, p[k * 3], p[k * 3 + 1], p[k * 3 + 2]).setColor(s, s, s, 255).setUv(t[k * 2], t[k * 2 + 1]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(bright ? LightTexture.FULL_BRIGHT : light).setNormal(pose, n.x, n.y, n.z);
            }
        }
    }
}
