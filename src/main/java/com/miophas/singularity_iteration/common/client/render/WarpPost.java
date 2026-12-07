// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.ManeuverModeClient;
import com.miophas.singularity_iteration.common.suit.WarpRules;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * 0.1.11.73 (phase warp style phase W3, decision two: made, on by default, can be turned off): the screen effect of the
 * own warp, a post chain ({@code shaders/post/phase_warp.json}) run over the level after it is drawn (before the hand and
 * the HUD): a radial blur out from the centre, the colours split at the edge, a dark violet edge and a lit centre, as
 * strong as {@link WarpRules#postStrength}; the gather before the barrier splits the colours a little and closes the edge
 * in. Option {@code warp_post}; skipped while a shader pack is in use ({@link IrisCompat}) and in the classic style; turned
 * off for the session if the chain fails to load.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class WarpPost {
    private WarpPost() {}

    private static final Identifier CHAIN = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "phase_warp");
    private static final Identifier PARAMS = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/effect/phase_warp_params.png");
    private static final CrossFrameResourcePool TARGETS = new CrossFrameResourcePool(2);
    private static DynamicTexture parameters;
    private static boolean failed;

    @SubscribeEvent
    static void renderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        render(event);
    }

    static void render(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterLevel)) return;
        TARGETS.endFrame();
        if (failed) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !FcsClientConfig.warpPost() || FcsClientConfig.classicFlightFx() || IrisCompat.shaderPackInUse()) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float strength = WarpRules.postStrength(ManeuverModeClient.warpSince(mc.player, partial));
        float gather = ManeuverModeClient.warpGather(mc.player, partial);
        if (strength <= 0.005F && gather <= 0.005F) return;

        if (parameters == null) {
            parameters = new DynamicTexture("siteration:phase_warp_params", 1, 1, true);
            mc.getTextureManager().register(PARAMS, parameters);
        }
        PostChain chain = mc.getShaderManager().getPostChain(CHAIN, Set.of(PostChain.MAIN_TARGET_ID));
        if (chain == null) {
            failed = true;
            return;
        }

        int encodedStrength = Math.round(Mth.clamp(strength, 0F, 1F) * 65535F);
        int encodedGather = Math.round(Mth.clamp(gather, 0F, 1F) * 65535F);
        // RG carry strength and BA carry gather, most-significant byte first.
        parameters.getPixels().setPixel(0, 0, ARGB.color(encodedGather & 255, encodedStrength >> 8,
            encodedStrength & 255, encodedGather >> 8));
        parameters.upload();
        chain.process(mc.getMainRenderTarget(), TARGETS);
    }

    /** Releases transient render targets and allows the chain to load after a resource reload. */
    public static void reset() {
        TARGETS.clear();
        failed = false;
    }

    /** Drops the chain when the resources reload (its shaders and targets are rebuilt from the new ones). */
    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Reload {
        private Reload() {}

        @SubscribeEvent
        static void register(net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) {
            event.addListener(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "warp_post"), (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> reset());
        }
    }
}
