// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.item;

import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.NanoBowMode;
import com.miophas.singularity_iteration.common.item.tools.NanoBowPackets;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;

/**
 * The Nano Bow at the aim point while it is held (0.1.11.354, redrawn in 0.1.11.444): the sign of its mode, and drawn, an arc under
 * the crosshair that closes in three steps (the overcharge is a second one outside), the rapid rate, the nine cells of the frame. The
 * sniper draw closes the view in to a reticle that tightens and locks, with the range; the explosive draw reddens the rim.
 */
public final class NanoBowHud {
    private NanoBowHud() {}

    /** 7×7 icons of the modes, row by row ('#' set), in {@link NanoBowMode} order (the command wheel shows them). */
    public static final String[] ICONS = {
        "......." + "....#.." + ".....#." + "#######" + ".....#." + "....#.." + ".......",
        "......." + "#..#..." + ".#..#.." + "..#..#." + ".#..#.." + "#..#..." + ".......",
        "...##.." + "..##..." + ".#####." + "...##.." + "..##..." + ".##...." + "#......",
        "...#..." + ".#####." + ".#...#." + "###.###" + ".#...#." + ".#####." + "...#...",
        "#######" + "#.#.#.#" + "#######" + "#.#.#.#" + "#######" + "#.#.#.#" + "#######",
        "#..#..#" + ".#.#.#." + "..###.." + "#######" + "..###.." + ".#.#.#." + "#..#..#",
    };

    public static void draw(HudInk ink, Visor.Frame f) {
        ItemStack bow = NanoBowPackets.heldBow(f.player);
        if (bow.isEmpty()) return;
        NanoBowMode mode = NanoBowMode.of(bow);
        boolean drawing = f.player.isUsingItem() && f.player.getUseItem() == bow;
        int whole = drawing ? f.player.getTicksUsingItem() : 0;
        float ticks = drawing ? whole + f.partial : 0, full = Mth.clamp(ticks / Math.max(1, mode.fullTicks), 0, 1), cx = f.cx, cy = f.cy;
        sign(ink, mode, cx + 19, cy + 15, drawing ? 1 : 0.75F);
        if (!drawing) return;
        switch (mode) {
            case RAPID -> {
                int rate = NanoBowMode.rapidRate(whole);
                for (int k = 0; k < 3; k++) {   // it spins up
                    float a = k * HudInk.TAU / 3 + ticks * 0.05F * (1 + rate * 0.5F);
                    ink.arc(cx, cy, 13, a, a + 0.5F + 0.08F * rate, 1.4F, mode.color, 0.9F);
                }
                if (rate > 0) ink.digits(Integer.toString(rate), cx + 27, cy + 12, 6.5F, 0, mode.color, 0.95F);
                return;
            }
            case FRAME -> {
                int loaded = NanoBowMode.frameArrows(whole);
                for (int i = 0; i < 9; i++) {
                    float a = HudInk.PI + (4 - i) * 0.24F;
                    ink.arc(cx, cy, 13, a - 0.09F, a + 0.09F, i < loaded ? 2 : 1, i < loaded ? mode.color : HudInk.DIM, i < loaded ? 0.98F : 0.4F);
                }
                return;
            }
            case SNIPER -> scope(ink, f, full);
            case EXPLOSIVE -> {
                float beat = f.calm ? 0.8F : 0.7F + 0.3F * Mth.sin(ticks * (0.6F + full * 1.4F));
                ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.45F, 1, ink.time, 0.6F, 0x7A1408, 0.6F * full * beat);
            }
            default -> { }
        }
        float r = 13;
        for (int k = 0; k < 3; k++) {
            float mid = HudInk.PI + (1 - k) * 0.74F, part = Mth.clamp(full * 3 - k, 0, 1);
            ink.arc(cx, cy, r, mid - 0.33F, mid + 0.33F, 0.8F, HudInk.DIM, 0.4F);
            if (part > 0) ink.arc(cx, cy, r, mid + 0.33F, mid + 0.33F - 0.66F * part, part < 1 ? 1.2F : 1.8F, mode.color, part < 1 ? 0.7F : 0.98F);
        }
        float since = (ticks - mode.fullTicks) / 20;
        if (full >= 1 && since < 0.3F) ink.circle(cx, cy, r + 8 * (1 - since / 0.3F), 1.2F, HudInk.REST, since / 0.3F);   // it falls into place
        if (mode == NanoBowMode.NORMAL && mio_icif_nano_bow.overcharged(whole)) ink.arc(cx, cy, r + 3, HudInk.PI - 1.07F, HudInk.PI + 1.07F, 1.3F, 0xFFFFFF, 0.95F);
    }

    /** The view closes in; four strokes come together and lock into a ring. */
    private static void scope(HudInk ink, Visor.Frame f, float p) {
        boolean locked = p >= 1;
        float beat = locked || f.calm ? 0 : 0.5F + 0.5F * Mth.sin(ink.time * 14), gap = 30 - 14 * p, tilt = (1 - p) * 0.7F, cx = f.cx, cy = f.cy;
        ink.rim(HudInk.RIM_DARK, 0, 0, HudInk.PI, 0.8F, 1, ink.time, 0.9F, 0x04080C, (0.78F * p + 0.08F * beat * p) * (0.4F + 0.6F * Math.min(1, FcsClientConfig.flashScale())));
        for (int k = 0; k < 4; k++) {
            float a = k * HudInk.PI / 2 + tilt, s = Mth.sin(a), c = -Mth.cos(a);
            ink.line(cx + s * gap, cy + c * gap, cx + s * (gap + 9), cy + c * (gap + 9), 1.2F, HudInk.REST, locked ? 1 : 0.7F);
        }
        if (locked) ink.circle(cx, cy, gap + 4.5F, 1, HudInk.REST, 0.95F);
        HitResult hit = f.player.pick(256, f.partial, false);
        String range = hit.getType() == HitResult.Type.MISS ? "--" : String.valueOf(Math.round(hit.getLocation().distanceTo(f.player.getEyePosition(f.partial))));
        ink.digits(range, cx + 32, cy - 14, 7.5F, 0, locked ? HudInk.BLUE : HudInk.REST, 0.95F);
    }

    /** What the arrows of a mode do. */
    private static void sign(HudInk ink, NanoBowMode mode, float x, float y, float a) {
        int c = mode.color;
        ink.push();
        ink.move(x, y);
        ink.soften(-4, -4, 8, 8, 0.35F);
        switch (mode) {
            case NORMAL -> {
                ink.line(-4, 4, 3.4F, -3.4F, 1.1F, c, a);
                ink.line(3.6F, -3.6F, -0.4F, -3.6F, 1.1F, c, a);
                ink.line(3.6F, -3.6F, 3.6F, 0.4F, 1.1F, c, a);
            }
            case RAPID -> { for (int k = 0; k < 3; k++) {
                ink.line(-4 + k * 2.8F, -3, -1.2F + k * 2.8F, 0, 1.1F, c, a * (0.5F + 0.25F * k));
                ink.line(-1.2F + k * 2.8F, 0, -4 + k * 2.8F, 3, 1.1F, c, a * (0.5F + 0.25F * k));
            } }
            case CHAIN -> {   // from one to the next
                ink.line(-4, 2.6F, -0.6F, -2.6F, 1, c, a);
                ink.line(-0.6F, -2.6F, 1.2F, 2, 1, c, a);
                ink.line(1.2F, 2, 4.2F, -2.2F, 1, c, a);
                for (float[] p : new float[][]{{-4, 2.6F}, {-0.6F, -2.6F}, {1.2F, 2}, {4.2F, -2.2F}}) ink.dot(p[0], p[1], 1.1F, c, a);
            }
            case SNIPER -> {
                ink.circle(0, 0, 3.4F, 1, c, a);
                for (int k = 0; k < 4; k++) ink.line(Mth.sin(k * HudInk.PI / 2) * 2, Mth.cos(k * HudInk.PI / 2) * 2, Mth.sin(k * HudInk.PI / 2) * 5, Mth.cos(k * HudInk.PI / 2) * 5, 1, c, a);
            }
            case FRAME -> { for (int k = 0; k < 9; k++) ink.dot((k % 3 - 1) * 3.3F, (k / 3 - 1) * 3.3F, 1, c, a); }
            case EXPLOSIVE -> { for (int k = 0; k < 8; k++) {
                float s = Mth.sin(k * HudInk.PI / 4), o = Mth.cos(k * HudInk.PI / 4), l = (k & 1) == 0 ? 5 : 3.6F;
                ink.line(s * 1.6F, o * 1.6F, s * l, o * l, 1.1F, c, a);
            } }
        }
        ink.pop();
    }
}
