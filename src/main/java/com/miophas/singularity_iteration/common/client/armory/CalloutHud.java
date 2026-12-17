// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * 0.1.11.58 (gaze and Iron Man phase P6): the Wingman callouts on screen. Up to three subtitle lines (0.1.11.309: under the squad panel),
 * newest at the bottom: each types itself out (about 50 characters a second), stays {@link #HOLD} ticks and fades;
 * urgent lines are amber. A chirp with each line (client options {@code wingman_callouts}, {@code wingman_callout_sound};
 * with the subtitles off a line goes to the action bar).
 */
public final class CalloutHud {
    private CalloutHud() {}

    static final int MAX_LINES = 3, HOLD = 70, FADE = 15;
    private static final float CHARS_PER_TICK = 2.5F;

    /** 0.1.11.317 (T5): {@code who} the squad label number and {@code kills} the kills merged into a kill line (0: no kill line). */
    private record Shown(String text, boolean urgent, int start, int who, int kills) { }

    private static final Deque<Shown> LINES = new ArrayDeque<>();

    /** A callout from the server. */
    public static void accept(WingmanCallouts.Line line) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        // 0.1.11.317 (T4, T5): its own chirp (it was the order acknowledgement); a kill line none (the kill tone is heard)
        if (FcsClientConfig.wingmanCalloutSound() && !line.kill())
            mc.getSoundManager().play(SimpleSoundInstance.forUI(line.urgent() ? SoundEvents.NOTE_BLOCK_PLING.value()
                : SoundEvents.NOTE_BLOCK_CHIME.value(), line.urgent() ? 1.4F : 1.9F, line.urgent() ? 0.4F : 0.25F));
        if (!FcsClientConfig.wingmanCallouts()) {
            mc.player.displayClientMessage(line.text(), true);
            return;
        }
        // 0.1.11.317 (T5): kills of one Wingman while its kill line is up are one line, "W1: 3 down"
        if (line.kill()) {
            for (Shown l : LINES) {
                if (l.kills() > 0 && l.who() == line.who() && SquadClient.ticks - l.start() < HOLD) {
                    int n = l.kills() + 1;
                    LINES.remove(l);
                    LINES.addLast(new Shown(Component.translatable("callout.mio_icif.wingman.kills", "W" + line.who(), n).getString(),
                        false, SquadClient.ticks, line.who(), n));
                    return;
                }
            }
        }
        LINES.addLast(new Shown(line.text().getString(), line.urgent(), SquadClient.ticks, line.who(), line.kill() ? 1 : 0));
        trim();
    }

    /**
     * 0.1.11.317 (T5): over {@link #MAX_LINES}, the oldest line that is not urgent goes first; an urgent line ("I'm hit, need
     * support") stays its time unless every line is urgent (kill lines pushed it off within a second).
     */
    private static void trim() {
        while (LINES.size() > MAX_LINES) {
            Shown drop = null;
            for (Shown l : LINES) if (!l.urgent()) { drop = l; break; }
            if (drop == null) drop = LINES.peekFirst();
            LINES.remove(drop);
        }
    }

    public static void clear() { LINES.clear(); }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || LINES.isEmpty()) return;
        float now = SquadClient.ticks + delta.getGameTimeDeltaPartialTick(false);
        LINES.removeIf(l -> now - l.start() > HOLD + FADE);
        int x = 10, y = (int) (g.guiHeight() * 0.38F) - 6 - LINES.size() * 10;
        // 0.1.11.309 (audit U1): under the squad panel (the lines covered its cards, HELP and DOWN the first), or right of it
        int bottom = SquadHud.panelBottom;
        if (bottom >= 0) {
            if (bottom + 4 + LINES.size() * 10 <= g.guiHeight() - SquadHud.BOTTOM_ROOM) y = bottom + 4;
            else { x = SquadHud.PANEL_X + SquadHud.PANEL_W + 8; y = SquadHud.PANEL_Y; }
        }
        for (Shown l : LINES) {
            float age = now - l.start();
            float alpha = age < HOLD ? 1F : Mth.clamp(1 - (age - HOLD) / FADE, 0, 1);
            int chars = Math.min(l.text().length(), (int) (age * CHARS_PER_TICK) + 1);
            String typed = l.text().substring(0, chars);
            float w = FcsDraw.width(l.text(), 0.6F);
            g.fill(x - 2, y - 1, (int) (x + w + 6), y + 8, FcsDraw.argb(0x01060C, 0.55F * alpha));
            g.fill(x - 2, y - 1, x - 1, y + 8, FcsDraw.argb(l.urgent() ? 0xFFB347 : 0x5CEBFF, alpha));
            FcsDraw.text(g, "▸ " + typed + (chars < l.text().length() && ((int) age / 3) % 2 == 0 ? "_" : ""), x + 1, y + 1,
                FcsDraw.argb(l.urgent() ? 0xFFC66B : 0x8FE2FF, alpha), 0.6F);
            y += 10;
        }
    }
}
