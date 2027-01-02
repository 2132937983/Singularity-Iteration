// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Hull;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Slices;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.470 (BASTION): the parts of a module that go by themselves ({@link Slices#moves}): shutters, carriers, leaves. They have the picture and the shading of the module they belong
 * to, and the light of the room they stand in ({@link RoomLight}), so that a shutter that is shut cannot be told from the wall.
 */
public final class LiveModule {
    /** A part at rest, in blocks of its module. shade: how much light reaches each corner. */
    private record Piece(ArmsModel.Part part, Matrix4f rest, float[] shade) { }

    private static final Map<String, LiveModule> ALL = ClientState.perReload(new HashMap<>());

    private final Map<String, Piece> pieces = new LinkedHashMap<>();
    private final ResourceLocation skin;

    private LiveModule(Kit.Kind kind) {
        skin = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/block/bastion/" + kind.name() + ".png");
        ArmsModel m = ModuleModel.model(kind);
        if (m == null) return;
        byte[] open = ModuleModel.open(kind);
        Matrix4f[] rest = new Matrix4f[m.parts.size()];
        m.pose(Hull.still(), rest);
        float size = (m.data.containsKey("size") ? m.data.get("size")[0] : 1) / 16;
        int k = 0;
        for (ArmsModel.Part p : m.parts) {
            int from = k;
            k += p.faces.length;
            if (!Slices.moves(p)) continue;
            float[] shade = new float[p.faces.length * 4];
            for (int i = 0; i < shade.length; i++) shade[i] = .55F + .45F * (from * 4 + i < open.length ? open[from * 4 + i] & 255 : 255) / 255F;
            pieces.put(p.name, new Piece(p, new Matrix4f().scale(size).mul(rest[p.index]), shade));
        }
    }

    public static LiveModule of(Kit.Kind kind) { return ALL.computeIfAbsent(kind.name(), n -> new LiveModule(kind)); }

    public VertexConsumer begin(MultiBufferSource buffers) { return buffers.getBuffer(RenderType.entitySolid(skin)); }

    /** place: from the space of the module to that of the pose; x y z: how far the part has gone from where it rests, blocks. */
    public void draw(String name, PoseStack.Pose pose, Matrix4f place, float x, float y, float z, VertexConsumer vc, int light) {
        Piece p = pieces.get(name);
        if (p == null) return;
        Matrix4f at = new Matrix4f(pose.pose()).mul(place).translate(x, y, z).mul(p.rest), turn = new Matrix4f(place).mul(p.rest);
        Vector3f n = new Vector3f();
        for (int i = 0; i < p.part.faces.length; i++) {
            float[] f = p.part.faces[i];
            boolean glows = (p.part.flags[i] & ArmsModel.GLOW) != 0;
            turn.transformDirection(n.set(f[20], f[21], f[22])).normalize();
            for (int c = 0; c < 4; c++) {
                int s = glows ? 255 : Math.round(p.shade[i * 4 + c] * 255);
                vc.addVertex(at, f[c * 5], f[c * 5 + 1], f[c * 5 + 2]).setColor(s, s, s, 255).setUv(f[c * 5 + 3], f[c * 5 + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(glows ? LightTexture.FULL_BRIGHT : light).setNormal(pose, n.x, n.y, n.z);
            }
        }
    }
}
