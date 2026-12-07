// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.BladeCore;
import com.miophas.singularity_iteration.common.armory.blade.BladeResources;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.client.suit.VisorHudPrimitives;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 0.1.11.233 (SlashBlade collab B1), 0.1.11.238 (R0): a small card right of the hotbar with the blade's EU, only while a
 * collab blade in the main hand is below {@link CollabBlade#LOW}. The bar turns red when the EU no longer pays a slash art
 * (the blade then uses SlashBlade's own). Reads the synced {@link BladeCore} off the held stack; no SlashBlade class here.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class BladeHud {
    private BladeHud() {}

    static final int W = 132, H = 20;
    private static final int ORANGE = 0xFF7A1F, CYAN = 0x4DE6FF, BLUE_WHITE = 0xBFE0FF, RED = 0xFF4D45, GREY = 0x8A96A3;

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "blade_hud"), BladeHud::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        var stack = mc.player.getMainHandItem();
        CollabBlade kind = CollabBlade.of(stack);
        if (kind == null) return;
        BladeCore c = CollabBlade.core(stack);
        if (c == null || !BladeResources.low(c, kind)) return;
        int x = g.guiWidth() / 2 + 98, y = g.guiHeight() - H - 2;
        draw(g, mc.font, x, y, kind, c);
    }

    private static void draw(GuiGraphicsExtractor g, Font font, int x, int y, CollabBlade kind, BladeCore c) {
        int accent = switch (kind) {
            case NANO -> ORANGE;
            case QUANTUM -> CYAN;
            case SINGULARITY -> BLUE_WHITE;
        };
        VisorHudPrimitives.glassCard(g, x, y, W, H, accent, 0.55F, 0.62F);
        // EU (right of the name, which gives way to it)
        float eu = c.eu() / (float) kind.euMax;
        String euText = c.eu() >= 1_000_000 ? String.format(java.util.Locale.ROOT, "%.1fM EU", c.eu() / 1_000_000.0) : c.eu() >= 1000 ? (c.eu() / 1000) + "k EU" : c.eu() + " EU";
        int euWidth = Math.round(font.width(euText) * 0.75F);
        String name = font.plainSubstrByWidth(Component.translatable("item.siteration." + kind.id).getString(), W - 12 - euWidth);
        g.text(font, name, x + 4, y + 3, 0xFF000000 | accent, false);
        textRight(g, font, euText, x + W - 4, y + 4, GREY);
        bar(g, x + 4, y + 13, W - 8, eu, BladeResources.affordable(c, kind) ? 0xEAF6FF : RED);
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, int w, float share, int rgb) {
        share = Mth.clamp(share, 0, 1);
        g.fill(x, y, x + w, y + 3, 0xA0101820);
        int filled = Math.round(w * share);
        if (filled > 0) {
            g.fill(x, y, x + filled, y + 3, 0xFF000000 | rgb);
            g.fill(x, y, x + filled, y + 1, 0x60FFFFFF);
        }
    }

    private static void textRight(GuiGraphicsExtractor g, Font font, String s, int right, int y, int rgb) {
        g.pose().pushMatrix();
        g.pose().translate(right - font.width(s) * 0.75F, y + 1);
        g.pose().scale(0.75F, 0.75F);
        g.text(font, s, 0, 0, 0xFF000000 | rgb, false);
        g.pose().popMatrix();
    }
}
