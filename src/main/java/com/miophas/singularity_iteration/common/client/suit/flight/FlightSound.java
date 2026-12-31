// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * 0.1.11.451: what the maneuver flight of a player does, for the ear: the own one from the flight itself, others from what is seen of
 * them. The flyer hears the drive through the suit and the wind; who stands below hears a machine that comes and goes.
 */
public final class FlightSound {
    private FlightSound() {}

    public static void report(Minecraft mc, Fleet.Roll roll) {
        float option = FcsClientConfig.jetpackVolume();
        for (Player p : mc.level.players()) {
            if (!Flyers.inManeuver(p) || !p.isAlive() || p.distanceToSqr(Fleet.listener(mc)) > Fleet.RANGE * Fleet.RANGE) continue;
            Craft craft = roll.craft(p, 1, "quantum_flight", 1, SoundSource.PLAYERS, option);
            if (craft == null) continue;
            boolean me = p == mc.player;
            float gather = Flyers.warpGather(p, 1);
            craft.cues = FcsClientConfig.jetpackCues();
            craft.speed = me ? LocalFlight.speed() * 20 : -1;
            craft.thrust = Mth.clamp(Flyers.throttleOf(p, 1) + 0.6F * Flyers.brake(p), 0, 1);
            craft.boost = Flyers.slipBlendOf(p);
            // Before the barrier everything holds its breath, only the field rises.
            craft.field = gather;
            craft.volume *= 1 - 0.6F * gather;
        }
    }
}
