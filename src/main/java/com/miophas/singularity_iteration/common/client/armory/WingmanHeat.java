// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanTension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.318 (Wingman review 3, T6, demo choice A): the heat of a long fight, on the owner's own client only. Kills, combos,
 * hits and staggers of their Wingmen warm it ({@link WingmanTension}); after a quiet spell it cools. The lock marker and the
 * light trails of their Wingmen brighten with it, and the squad finisher's charge chimes at 50 % and 75 % and rings a chord
 * (with a gold strip on the squad HUD) when it is full.
 */
@OnlyIn(Dist.CLIENT)
public final class WingmanHeat {
    private WingmanHeat() {}

    private static float heat;
    private static int sinceGain = 1000, lastCharge = -1;

    /** The heat now, 0 to 1. */
    public static float heat() { return heat; }

    static void add(float gain) {
        heat = WingmanTension.heat(heat, gain);
        sinceGain = 0;
    }

    /** How much brighter {@code w}'s marker and trails are: 1 for a Wingman of another player. */
    public static float glow(WingmanEntity w) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getUUID().equals(w.syncedOwner()) ? WingmanTension.glow(heat) : 1;
    }

    static void tick(Minecraft mc) {
        if (mc.level == null) { heat = 0; lastCharge = -1; return; }
        if (sinceGain < 100000) sinceGain++;
        heat = WingmanTension.cool(heat, sinceGain);
        var f = SquadClient.finisher();
        int charge = f.cooldown() > 0 ? 0 : f.charge();
        if (lastCharge >= 0) cue(mc, WingmanTension.chargeCue(lastCharge, charge));
        lastCharge = charge;
    }

    private static void cue(Minecraft mc, int cue) {
        var sounds = mc.getSoundManager();
        switch (cue) {
            case 1 -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0F, 0.45F));
            case 2 -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.19F, 0.5F));
            case 3 -> {   // a major chord and a shimmer
                sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0F, 0.5F));
                sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.26F, 0.45F));
                sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5F, 0.45F));
                sounds.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.6F));
            }
            default -> { }
        }
    }
}
