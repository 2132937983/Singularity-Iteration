// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanTension;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 0.1.11.318 (Wingman review 3, T6, demo choice A): the heat of a long fight, on the owner's own client only. Kills, combos,
 * hits and staggers of their Wingmen warm it ({@link WingmanTension}); after a quiet spell it cools. The lock marker and the
 * light trails of their Wingmen brighten with it, and the squad finisher's charge sounds a higher note at every fifth
 * (0.1.11.453), the last one with a gold strip on the squad HUD.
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

    private static void cue(Minecraft mc, int step) {
        if (step > 0) mc.getSoundManager().play(SimpleSoundInstance.forUI(mio_icif_sounds.COMBAT_LINK.get(step - 1).get(), 1.0F, step == WingmanTension.LINKS ? 1.0F : 0.7F));
    }
}
