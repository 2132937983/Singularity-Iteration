// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 0.1.11.326 (gun audit G-11): the hit marker. A shot of the player's that lands draws four short white strokes around the
 * crosshair and pings; a kill draws larger red strokes and a deeper cue. No new sound files: a high arrow hit for a hit, a
 * low one with a bass note under it for a kill.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class HitMarkerOverlay {
    private HitMarkerOverlay() {}

    /** How long a marker shows, in ms. */
    static final int HIT_MS = 220, KILL_MS = 420;
    /** Hit pings at most this often, in ms (a fast rifle lands 10 a second). */
    static final int PING_GAP_MS = 90;

    private static long shownAt = -1, pingAt = -1;
    private static boolean kill;

    public static void hit(boolean killed) {
        Minecraft mc = Minecraft.getInstance();
        long now = net.minecraft.util.Util.getMillis();
        // a kill keeps its red marker over the hits that land right after it
        if (killed || !kill || now - shownAt > KILL_MS / 2) {
            kill = killed;
            shownAt = now;
        }
        if (killed) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 0.9F, 0.5F));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.5F));
            pingAt = now;
        } else if (now - pingAt >= PING_GAP_MS) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 1.7F, 0.3F));
            pingAt = now;
        }
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "hit_marker"),
            HitMarkerOverlay::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (shownAt < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        long age = net.minecraft.util.Util.getMillis() - shownAt;
        int life = kill ? KILL_MS : HIT_MS;
        if (age > life) { shownAt = -1; return; }
        float t = age / (float) life;
        int alpha = Math.round(255 * (1 - t * t));
        int rgb = kill ? 0xFF3030 : 0xFFFFFF;
        // the strokes jump out a little at first, then settle
        int gap = (kill ? 4 : 3) + Math.round(2 * (1 - Mth.clamp(age / 60F, 0, 1)));
        int len = kill ? 5 : 3;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int color = alpha << 24 | rgb;
        for (int i = 0; i < len; i++) {
            int d = gap + i;
            g.fill(cx + d, cy + d, cx + d + 1, cy + d + 1, color);
            g.fill(cx - d - 1, cy + d, cx - d, cy + d + 1, color);
            g.fill(cx + d, cy - d - 1, cx + d + 1, cy - d, color);
            g.fill(cx - d - 1, cy - d - 1, cx - d, cy - d, color);
        }
    }
}
