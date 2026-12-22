// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.Util;

/**
 * 0.1.11.326 (gun audit G-11): the hit marker. A shot of the player's that lands draws four short white strokes around the
 * crosshair and pings; a kill draws larger red strokes and a deeper cue. No new sound files: a high arrow hit for a hit, a
 * low one with a bass note under it for a kill.
 */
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
        long now = Util.getMillis();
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

    /** Four strokes that jump out and settle; a kill sends a ring after them. */
    public static void draw(HudInk ink, Visor.Frame f) {
        if (shownAt < 0) return;
        long age = Util.getMillis() - shownAt;
        int life = kill ? KILL_MS : HIT_MS, rgb = kill ? HudInk.RED : HudInk.REST;
        if (age > life) { shownAt = -1; return; }
        float t = age / (float) life, a = 1 - t * t, jump = 1 - Mth.clamp(age / 70F, 0, 1), from = (kill ? 6 : 4.6F) + 3 * jump, to = from + (kill ? 6.5F : 4);
        for (int k = 0; k < 4; k++) {
            float x = (k & 1) == 0 ? 0.7071F : -0.7071F, y = (k & 2) == 0 ? 0.7071F : -0.7071F;
            ink.line(f.cx + x * from, f.cy + y * from, f.cx + x * to, f.cy + y * to, kill ? 1.7F : 1.3F, rgb, a);
        }
        if (kill) ink.circle(f.cx, f.cy, 9 + 15 * (float) Math.sqrt(t), 1.6F * (1 - t) + 0.4F, rgb, 0.8F * (1 - t));
    }
}
