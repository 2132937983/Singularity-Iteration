// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.tools.NanoBowMode;
import com.miophas.singularity_iteration.common.item.tools.NanoBowPackets;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 0.1.11.354 (bow modes): the Nano Bow's mode by the crosshair while it is held: the mode's icon in its colour, and drawn, the
 * three steps of the draw (the overcharge a fourth, white), the rapid rate, the frame's nine slots filling. The sniper's
 * draw closes in a dark scope with a reticle that tightens and locks, and a range; the explosive draw reddens the edges.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class NanoBowHud {
    private NanoBowHud() {}

    /** 7×7 icons of the modes, row by row ('#' set), in {@link NanoBowMode} order (the wheel uses them too). */
    public static final String[] ICONS = {
        "......." + "....#.." + ".....#." + "#######" + ".....#." + "....#.." + ".......",
        "......." + "#..#..." + ".#..#.." + "..#..#." + ".#..#.." + "#..#..." + ".......",
        "...##.." + "..##..." + ".#####." + "...##.." + "..##..." + ".##...." + "#......",
        "...#..." + ".#####." + ".#...#." + "###.###" + ".#...#." + ".#####." + "...#...",
        "#######" + "#.#.#.#" + "#######" + "#.#.#.#" + "#######" + "#.#.#.#" + "#######",
        "#..#..#" + ".#.#.#." + "..###.." + "#######" + "..###.." + ".#.#.#." + "#..#..#",
    };

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nano_bow_mode"),
            NanoBowHud::render);
    }

    static void icon(GuiGraphicsExtractor g, String icon, int x, int y, int rgb) {
        for (int i = 0; i < 49; i++) if (icon.charAt(i) == '#') g.fill(x + i % 7, y + i / 7, x + i % 7 + 1, y + i / 7 + 1, rgb);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        ItemStack bow = NanoBowPackets.heldBow(player);
        if (bow.isEmpty()) return;
        NanoBowMode mode = NanoBowMode.of(bow);
        boolean drawing = player.isUsingItem() && player.getUseItem() == bow;
        int ticks = drawing ? player.getTicksUsingItem() : 0;
        float partial = delta.getGameTimeDeltaPartialTick(true);
        int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;
        int rgb = 0xFF000000 | mode.color;

        if (drawing && mode == NanoBowMode.SNIPER) scope(g, mc, player, ticks + partial, w, h);
        if (drawing && mode == NanoBowMode.EXPLOSIVE) {
            float p = Mth.clamp((ticks + partial) / mode.fullTicks, 0, 1);
            float beat = 0.5F + 0.5F * Mth.sin((ticks + partial) * (0.6F + p * 1.4F));
            int a = Math.round(60 * p * (0.5F + 0.5F * beat));
            edge(g, w, h, a << 24 | 0xFF2A1A, 18);
        }

        int x = cx + 9, y = cy + 7;
        icon(g, ICONS[mode.ordinal()], x, y, rgb);
        Font font = mc.font;
        if (!drawing) return;
        if (mode == NanoBowMode.RAPID) {
            int rate = NanoBowMode.rapidRate(ticks);
            if (rate > 0) g.text(font, rate + "/s", x + 10, y, rgb, true);
            return;
        }
        if (mode == NanoBowMode.FRAME) {
            int loaded = NanoBowMode.frameArrows(ticks);
            for (int i = 0; i < 9; i++) {
                int sx = x + 10 + (i % 3) * 4, sy = y - 1 + (i / 3) * 3;
                g.fill(sx, sy, sx + 3, sy + 2, i < loaded ? rgb : 0x60FFFFFF);
            }
            return;
        }
        int step = mode.step(ticks);
        for (int i = 0; i < 3; i++) g.fill(x + i * 4, y + 9, x + i * 4 + 3, y + 10, i < step ? rgb : 0x60FFFFFF);
        if (mode == NanoBowMode.NORMAL && mio_icif_nano_bow.overcharged(ticks)) g.fill(x + 12, y + 9, x + 15, y + 10, 0xFFFFFFFF);
        if (mode.needsFull() && step == 3 && mode != NanoBowMode.SNIPER)
            g.text(font, Component.translatable("hud.siteration.nano_bow.ready"), x + 10, y, rgb, true);
    }

    /** Dark bands at the edges, {@code size} px deep, fading inward. */
    private static void edge(GuiGraphicsExtractor g, int w, int h, int argb, int size) {
        int clear = argb & 0x00FFFFFF;
        g.fillGradient(0, 0, w, size, argb, clear);
        g.fillGradient(0, h - size, w, h, clear, argb);
        for (int i = 0; i < size; i++) {
            int a = Math.round((argb >>> 24) * (1 - i / (float) size));
            g.fill(i, 0, i + 1, h, a << 24 | clear);
            g.fill(w - i - 1, 0, w - i, h, a << 24 | clear);
        }
    }

    /** The sniper's scope: dark closing in, a reticle tightening to a lock ring, the range to what the crosshair is on. */
    private static void scope(GuiGraphicsExtractor g, Minecraft mc, LocalPlayer player, float ticks, int w, int h) {
        float p = Mth.clamp(ticks / NanoBowMode.SNIPER.fullTicks, 0, 1);
        boolean locked = p >= 1;
        // the heart: the dark breathes a little while steadying
        float beat = locked ? 0 : 0.5F + 0.5F * Mth.sin(ticks * 0.8F);
        int a = Math.round(170 * p + 25 * beat * p);
        edge(g, w, h, a << 24 | 0x04080C, Math.round(Math.min(w, h) * 0.22F));
        int cx = w / 2, cy = h / 2;
        int gap = Math.round(14 - 9 * p), len = 6;
        int ink = locked ? 0xFFFFFFFF : 0xB0EEF6FF;
        g.fill(cx - gap - len, cy, cx - gap, cy + 1, ink);
        g.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + 1, ink);
        g.fill(cx, cy - gap - len, cx + 1, cy - gap, ink);
        g.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + len, ink);
        if (locked) {
            int r = gap + 3;
            for (int i = 0; i < 48; i++) {
                double t = i / 48.0 * Math.PI * 2;
                int px = cx + (int) Math.round(Math.cos(t) * r), py = cy + (int) Math.round(Math.sin(t) * r);
                g.fill(px, py, px + 1, py + 1, ink);
            }
        }
        HitResult hit = player.pick(256, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), false);
        String range = hit.getType() == HitResult.Type.MISS ? "--" : String.valueOf(Math.round(hit.getLocation().distanceTo(player.getEyePosition())));
        Component line = Component.translatable(locked ? "hud.siteration.nano_bow.locked" : "hud.siteration.nano_bow.steady",
            range, Math.round(p * 100));
        g.text(mc.font, line, cx + 24, cy - 12, ink, true);
    }
}
