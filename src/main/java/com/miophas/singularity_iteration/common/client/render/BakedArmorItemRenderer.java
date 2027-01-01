// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.armament.Sockets;
import com.miophas.singularity_iteration.common.client.armament.Worn;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A piece of the three suits as an item (0.1.7.35): in the inventory, in a hand, on the ground and in a frame it is the same thing that is worn. The item model
 * ({@code item/armor/*}, {@code parent: builtin/entity}) holds the display transforms; this fits the piece into the unit item cube. 0.1.11.469: a retired piece shows the one it
 * becomes, with the core that is in it ({@link Worn#shown}).
 */
public final class BakedArmorItemRenderer extends BlockEntityWithoutLevelRenderer {
    public BakedArmorItemRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }

    private record Fit(float x, float y, float z, float scale) { }

    private static final Map<Map<String, float[][]>, Fit> FITS = ClientState.perReload(new IdentityHashMap<>());

    private static Fit fit(Map<String, float[][]> geo) {
        float[] lo = {1e9F, 1e9F, 1e9F}, hi = {-1e9F, -1e9F, -1e9F};
        for (Frame.Joint j : Frame.Joint.ALL) for (float[] q : geo.getOrDefault(Assembly.JOINTS.get(j.ordinal()), NONE)) for (int i = 0; i < 20; i++) {
            if (i % 5 > 2) continue;
            float v = q[i] + hangs(j, i % 5);
            lo[i % 5] = Math.min(lo[i % 5], v);
            hi[i % 5] = Math.max(hi[i % 5], v);
        }
        return new Fit((lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2, 0.92F / Math.max(1, Math.max(hi[0] - lo[0], Math.max(hi[1] - lo[1], hi[2] - lo[2]))));
    }

    private static final float[][] NONE = {};

    /** Where a part of the game's model hangs on a body that stands: x, y down from the neck, z behind. */
    private static float hangs(Frame.Joint j, int axis) { return axis == 0 ? j.rest.x : axis == 1 ? 24 - j.rest.y : -j.rest.z; }

    @Override
    public void renderByItem(ItemStack item, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = Worn.shown(item);
        String name = SuitGlowLayer.modelOf(stack);
        Arms.Suit suit = name == null ? null : SuitGlowLayer.model(name).suit(stack, null);
        if (suit == null) return;
        Map<String, float[][]> geo = SuitGlowLayer.model(name).stowedGeometry(stack, null);
        Fit fit = FITS.computeIfAbsent(geo, BakedArmorItemRenderer::fit);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        // model space is y down with the front at -z: turn it 180 deg about x so the front faces the viewer
        pose.scale(fit.scale, -fit.scale, -fit.scale);
        pose.translate(-fit.x, -fit.y, -fit.z);
        VertexConsumer vc = SiRenderTypes.suitFoil(buffers, RenderType.armorCutoutNoCull(Shells.skin(suit)), stack.hasFoil());
        PoseStack.Pose last = pose.last();
        int color = SuitPalette.tint(stack, 0);
        for (Frame.Joint j : Frame.Joint.ALL) for (float[] q : geo.getOrDefault(Assembly.JOINTS.get(j.ordinal()), NONE)) for (int k = 0; k < 20; k += 5)
            vc.addVertex(last, q[k] + hangs(j, 0), q[k + 1] + hangs(j, 1), q[k + 2] + hangs(j, 2)).setColor(color).setUv(q[k + 3], q[k + 4]).setOverlay(overlay)
                .setLight(Shells.lamp(q) ? LightTexture.FULL_BRIGHT : light).setNormal(last, q[20], q[21], q[22]);
        pose.scale(16, 16, 16);
        Sockets.loose(suit, stack, pose.last(), buffers, light);
        pose.popPose();
    }
}
