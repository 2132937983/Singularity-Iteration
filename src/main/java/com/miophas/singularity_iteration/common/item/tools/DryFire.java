// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.325 (gun audit G-12, bow audit B-05): a weapon that cannot fire (no energy, no arrows) clicks dry for its holder and
 * says why on the action bar. Holding the use key asks again every 4 ticks, so the click sounds at most every
 * {@link #GAP} ticks; the action bar line is kept by the server.
 */
public final class DryFire {
    private DryFire() {}

    /** Ticks between two dry clicks. */
    public static final int GAP = 10;
    /** The click: volume and pitch (a quiet, high dispenser fail). */
    public static final float VOLUME = 0.35F, PITCH = 1.8F;

    private static long lastClick = -1000;

    /** Refuses a shot: the click on the holder's client, the reason on its action bar from the server. */
    public static void refuse(Level level, Player player, Component reason) {
        if (!level.isClientSide) {
            player.displayClientMessage(reason, true);
            return;
        }
        long now = level.getGameTime();
        if (!clicks(lastClick, now)) return;
        lastClick = now;
        player.playSound(SoundEvents.DISPENSER_FAIL, VOLUME, PITCH);
    }

    /** True when a click at {@code now} would sound after one at {@code last} (for tests). */
    public static boolean clicks(long last, long now) { return now - last >= GAP || now < last; }
}
