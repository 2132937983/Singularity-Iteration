// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * 0.1.11.240 (SlashBlade collab R2): the stillness between the nano cut and the click, on the wielder's own screen: the
 * colours drain away, all but the orange of the cut ({@code shaders/post/nano_still.json}, run as {@link SingularityLens}
 * is). Off with the warp screen effect option, while a shader pack is in use, and for the session if it fails to load.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class NanoStill {
    private NanoStill() {}

    private static final ResourceLocation CHAIN = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shaders/post/nano_still.json");
    private static PostChain chain;
    private static boolean failed;
    private static int width, height;

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || failed) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float strength = NanoBladeFx.stillness(BladeFxRenderer.ticks() + partial);
        if (strength <= 0.01F || !FcsClientConfig.warpPost() || IrisCompat.shaderPackInUse()) return;
        Minecraft mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        if (chain == null) {
            try {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), target, CHAIN);
                width = height = -1;
            } catch (Exception e) {
                failed = true;
                Singularity_Iteration.LOGGER.warn("Nano cut screen effect off: the post chain did not load", e);
                return;
            }
        }
        if (target.width != width || target.height != height) {
            width = target.width;
            height = target.height;
            chain.resize(width, height);
        }
        chain.setUniform("Strength", strength);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        chain.process(partial);
        target.bindWrite(false);
        RenderSystem.enableDepthTest();
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
                if (chain != null) chain.close();
                chain = null;
                failed = false;
            });
        }
    }
}
