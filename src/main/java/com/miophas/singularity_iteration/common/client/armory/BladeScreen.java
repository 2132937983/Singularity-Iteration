// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ARGB;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;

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
    private static final CrossFrameResourcePool TARGETS = new CrossFrameResourcePool(2);
    private static final BladeScreen STILL = new BladeScreen("nano_still");
    private static final BladeScreen SPLIT = new BladeScreen("quantum_split");
    private static final BladeScreen DARK = new BladeScreen("singularity_dark");

    private final Identifier chainId;
    private final Identifier parameterId;
    private DynamicTexture parameters;
    private boolean failed;

    private BladeScreen(String name) {
        chainId = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name);
        parameterId = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/effect/" + name + "_params.png");
    }

    @SubscribeEvent
    static void renderAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        render(event);
    }

    static void render(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterLevel)) return;
        TARGETS.endFrame();
        if (!FcsClientConfig.warpPost() || IrisCompat.shaderPackInUse()) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), now = BladeFxRenderer.ticks() + partial;
        float still = NanoBladeFx.stillness(now), split = QuantumBladeFx.split(now), pulse = QuantumBladeFx.pulse(now);
        if (still > 0.01F) STILL.run(still);
        if (split > 0.01F || pulse > 0.01F) SPLIT.run(split, pulse * FcsClientConfig.flashScale());
        SingularityBladeFx.End end = SingularityBladeFx.end(now);
        if (end != null) {
            float flash = FcsClientConfig.flashScale();
            Vec3 rel = end.hole().subtract(event.getLevelRenderState().cameraRenderState.pos);
            Vector4f at = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1);
            event.getModelViewMatrix().transform(at);
            event.getLevelRenderState().cameraRenderState.projectionMatrix.transform(at);
            boolean ahead = at.w > 0.05F;
            DARK.run(end.dark() * (flash < 0.5F ? 0.45F : 1),
                ahead ? end.star() * (0.5F + 0.5F * flash) : 0,
                end.flash() * flash,
                ahead ? end.ripple() * Math.min(1, FcsClientConfig.impactShake()) : 0,
                end.wave(),
                ahead ? at.x / at.w * 0.5F + 0.5F : 0.5F,
                ahead ? at.y / at.w * 0.5F + 0.5F : 0.5F);
        }
    }

    private void run(float... values) {
        if (failed) return;
        Minecraft mc = Minecraft.getInstance();
        if (parameters == null) {
            parameters = new DynamicTexture(parameterId.toString(), values.length, 1, true);
            mc.getTextureManager().register(parameterId, parameters);
        }
        PostChain chain = mc.getShaderManager().getPostChain(chainId, Set.of(PostChain.MAIN_TARGET_ID));
        if (chain == null) {
            failed = true;
            return;
        }
        var image = parameters.getPixels();
        for (int i = 0; i < values.length; i++) {
            // The matching shader reads the float's bits from RGBA, from the most significant byte.
            int bits = Float.floatToRawIntBits(values[i]);
            image.setPixel(i, 0, ARGB.color(bits & 255, bits >>> 24, bits >>> 16 & 255, bits >>> 8 & 255));
        }
        parameters.upload();
        chain.process(mc.getMainRenderTarget(), TARGETS);
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        static void reload(AddClientReloadListenersEvent event) {
            event.addListener(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "blade_post"), (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
                TARGETS.clear();
                STILL.failed = SPLIT.failed = DARK.failed = false;
            });
        }
    }
}
