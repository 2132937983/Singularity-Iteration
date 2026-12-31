// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import com.miophas.singularity_iteration.common.client.hud.Roster;
import com.miophas.singularity_iteration.common.client.hud.Visor;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;

/**
 * 0.1.11.58 (gaze and Iron Man phase P6): the Wingman callouts on screen. Up to three subtitle lines (0.1.11.309: under the squad),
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

    private static final Deque<Shown> LINES = ClientState.perSession(new ArrayDeque<>());

    /** A callout from the server. */
    public static void accept(WingmanCallouts.Line line) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        // 0.1.11.317 (T4, T5): its own chirp (it was the order acknowledgement); a kill line none (the kill tone is heard)
        if (FcsClientConfig.wingmanCalloutSound() && !line.kill())
            mc.getSoundManager().play(SimpleSoundInstance.forUI(line.urgent() ? mio_icif_sounds.WINGMAN_RADIO_URGENT.get()
                : mio_icif_sounds.WINGMAN_RADIO.get(), line.urgent() ? 1.4F : 1.9F, (line.urgent() ? 0.4F : 0.25F) * FcsClientConfig.wingmanCalloutVolume()));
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
                    LINES.addLast(new Shown(Component.translatable("callout.mio_icif.wingman.kills", WingmanEntity.callsign(line.who()), n).getString(),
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

    /**
     * Under the roster, or to its right when there is no room. The words come as they are spoken.
     *
     * @param below the y below the roster in units, -1 without one
     */
    public static void draw(HudInk ink, Visor.Frame f, float below) {
        if (LINES.isEmpty()) return;
        float now = SquadClient.ticks + f.partial, size = 6, step = ink.height(size) + 2.5F, bottom = f.view.h() - 84;
        LINES.removeIf(l -> now - l.start() > HOLD + FADE);
        var panel = FcsClientConfig.Panel.SQUAD;
        float x = (float) panel.x() * f.view.w() + 3, top = (float) panel.y() * f.view.h(), y = below < 0 ? top : below + 5;
        if (y + LINES.size() * step > bottom) {
            x += Roster.WIDTH + 14;
            y = top;
        }
        for (Shown l : LINES) {
            float age = now - l.start(), a = age < HOLD ? 1 : Mth.clamp(1 - (age - HOLD) / FADE, 0, 1), mid = y + ink.height(size) / 2;
            int chars = Math.min(l.text().length(), (int) (age * CHARS_PER_TICK) + 1), rgb = l.urgent() ? HudInk.AMBER : HudInk.BLUE;
            // a voice: three strokes that move while it speaks
            boolean speaks = chars < l.text().length();
            for (int k = 0; k < 3; k++) {
                float h = speaks ? 1.2F + 2.4F * Math.abs(Mth.sin(ink.time * 17 + k * 1.9F)) : 1.2F + 0.8F * (k & 1);
                ink.line(x + k * 2.2F, mid - h, x + k * 2.2F, mid + h, 1, rgb, 0.95F * a);
            }
            ink.text(l.text().substring(0, chars), x + 9, y, size, 0, l.urgent() ? HudInk.AMBER : HudInk.REST, 0.95F * a);
            y += step;
        }
    }
}
