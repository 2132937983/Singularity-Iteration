// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/**
 * 0.1.11.241 (SlashBlade collab R2 to R4): the slash arts' effects on the wielder's own screen, post chains run over the
 * level after it is drawn:
 * <ul>
 *   <li>{@code nano_still}: between the nano cut and the click the colours drain away, all but orange;</li>
 *   <li>{@code quantum_split}: while the paths are open the picture is doubled, and on the click it becomes one;</li>
 *   <li>{@code singularity_dark}: before the black hole bursts all goes dark but a point of light, then it flashes.</li>
 * </ul>
 * Off with the warp screen effect option, while a shader pack is in use, and (each) for the session if it fails to load.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
final class BladeScreen {
    private static final BladeScreen STILL = new BladeScreen("nano_still"), SPLIT = new BladeScreen("quantum_split"),
        DARK = new BladeScreen("singularity_dark");

    private final String name;
    private PostChain chain;
    private boolean failed;
    private int width, height;

    private BladeScreen(String name) { this.name = name; }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || !FcsClientConfig.warpPost() || IrisCompat.shaderPackInUse()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), now = BladeFxRenderer.ticks() + partial;
        float still = NanoBladeFx.stillness(now), split = QuantumBladeFx.split(now), pulse = QuantumBladeFx.pulse(now);
        if (still > 0.01F) STILL.run(partial, c -> c.setUniform("Strength", still));
        if (split > 0.01F || pulse > 0.01F) SPLIT.run(partial, c -> {
            c.setUniform("Strength", split);
            c.setUniform("Pulse", pulse * FcsClientConfig.flashScale());
        });
        SingularityBladeFx.End end = SingularityBladeFx.end(now);
        if (end != null) {
            float flash = FcsClientConfig.flashScale();
            Vec3 rel = end.hole().subtract(event.getCamera().getPosition());
            Vector4f at = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1);
            event.getModelViewMatrix().transform(at);
            event.getProjectionMatrix().transform(at);
            boolean ahead = at.w > 0.05F;
            DARK.run(partial, c -> {
                c.setUniform("Strength", end.dark() * (flash < 0.5F ? 0.45F : 1));
                c.setUniform("Star", ahead ? end.star() * (0.5F + 0.5F * flash) : 0);
                c.setUniform("Flash", end.flash() * flash);
                c.setUniform("Ripple", ahead ? end.ripple() * Math.min(1, FcsClientConfig.impactShake()) : 0);
                c.setUniform("Wave", end.wave());
                c.setUniform("CenterX", ahead ? at.x / at.w * 0.5F + 0.5F : 0.5F);
                c.setUniform("CenterY", ahead ? at.y / at.w * 0.5F + 0.5F : 0.5F);
            });
        }
    }

    private void run(float partial, Consumer<PostChain> uniforms) {
        if (failed) return;
        Minecraft mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        if (chain == null) {
            try {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), target,
                    ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "shaders/post/" + name + ".json"));
                width = height = -1;
            } catch (Exception e) {
                failed = true;
                Singularity_Iteration.LOGGER.warn("Screen effect {} off: the post chain did not load", name, e);
                return;
            }
        }
        if (target.width != width || target.height != height) {
            width = target.width;
            height = target.height;
            chain.resize(width, height);
        }
        uniforms.accept(chain);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        chain.process(partial);
        target.bindWrite(false);
        RenderSystem.enableDepthTest();
    }

    private void reset() {
        if (chain != null) chain.close();
        chain = null;
        failed = false;
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> {
                STILL.reset();
                SPLIT.reset();
                DARK.reset();
            });
        }
    }
}
