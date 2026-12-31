// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/**
 * 0.1.11.453: what the wearer alone hears of a suit that gives off its heat: the pressure goes, the coolant runs, the valve closes.
 * It says nothing that is not so: a nano suit that overheated, until its bursts unlock, and the dark after the totality of an eclipse.
 */
public final class SuitCooling {
    private SuitCooling() {}

    /** Ticks that the alarm, or the end of the totality, has for itself. */
    private static final int AFTER = 14;
    private static final int PART = 5;
    private static int hot;

    public static void report(Minecraft mc, Fleet.Roll roll) {
        float left = left(mc.player);
        hot = left > 0 ? hot + 1 : 0;
        if (hot <= AFTER) return;
        Craft craft = roll.craft(mc.player, PART, "suit_cooling", 1.2, SoundSource.PLAYERS, 1);
        if (craft != null) craft.thrust = left;
    }

    /** What is left to cool, 0 to 1. */
    private static float left(LocalPlayer player) {
        if (!player.isAlive()) return 0;
        var nano = NanoClient.sync();
        if (nano != null && nano.overheated()) return Mth.clamp((nano.heat() - nano.resumeHeat()) / Math.max(1, nano.heatCap() - nano.resumeHeat()), 0.01F, 1);
        SuitProfile profile = FrameCores.eclipse(player) ? SuitProfile.existing(player) : null;
        return profile == null ? 0 : profile.totality.darkLeft(player.level().getGameTime()) / (float) Totality.DARK;
    }
}
