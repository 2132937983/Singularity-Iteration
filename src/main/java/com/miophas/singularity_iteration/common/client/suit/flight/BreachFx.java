// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FlightImpactClient;
import com.miophas.singularity_iteration.common.client.suit.ManeuverChaseCam;
import com.miophas.singularity_iteration.common.suit.FlightPoseRules;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The moments the sky hears (0.1.11.421): a flyer breaks the barrier (a boom), and what the server tells within 512 blocks, such as
 * another flyer's slipstream, collapse or slam; their thunder follows with the speed of sound. The light is {@link FlightLight}.
 */
@SuppressWarnings("null")
public final class BreachFx {
    private BreachFx() {}

    private record Thunder(long due, Vec3 pos, byte kind, double distance) { }

    private static final List<Thunder> THUNDERS = ClientState.perLevel(new ArrayList<>());

    // ------------------------------------------------------------------ what happens

    /** A flyer crosses the barrier. @param moved its move in the last tick */
    static void boom(Player player, Vec3 moved, boolean local) {
        FlightLight.breach(player, moved);
        if (local) ManeuverChaseCam.kickDistance(2.6F);
        sound(player.level(), player.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, local ? 1.0F : 1.6F, 0.6F);
        FlightImpactClient.jump(player);
        // above 1 the volume only carries further
        sound(player.level(), player.position(), mio_icif_sounds.MANEUVER_BOOM.get(), local ? 1.0F : 2.0F, 0.95F + player.level().random.nextFloat() * 0.1F);
    }

    static void onCue(SuitPackets.PhaseTransitCue cue) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (me == null || mc.level == null) return;
        Vec3 pos = new Vec3(cue.x(), cue.y(), cue.z()), axis = new Vec3(cue.dx(), cue.dy(), cue.dz());
        axis = axis.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : axis.normalize();
        boolean own = cue.entityId() == me.getId(), slam = cue.kind() == ManeuverRules.CUE_GRAVITON_SLAM;
        if (slam) {
            FlyerState s = Flyers.track(cue.entityId());
            s.slamLandTimer = FlightPoseRules.SLAM_LAND_SECONDS;
            s.wasSlamming = false;
            s.slamDiveSec = 0F;
        }
        FlightLight.cue(cue, pos, axis, own);
        if (own) {
            if (cue.kind() != ManeuverRules.CUE_DECOHERENCE_COLLAPSE) return;
            LocalFlight.FLIGHT.endSlipstream();
            FlightImpactClient.brake(me, 0.85F);
            LocalFlight.play(me, mio_icif_sounds.MANEUVER_BOOM, 0.9F, 0.55F);
            return;
        }
        double distance = me.getEyePosition().distanceTo(pos);
        if (distance <= ManeuverRules.TRANSIT_SYNC_RANGE && THUNDERS.size() < 24)
            THUNDERS.add(new Thunder(mc.level.getGameTime() + ManeuverRules.soundDelayTicks(distance), pos, cue.kind(), distance));
    }

    /** The thunder that has arrived; far ones sound from 12 blocks away in their direction. */
    static void thunder(LocalPlayer me) {
        if (THUNDERS.isEmpty()) return;
        long tick = me.level().getGameTime();
        Vec3 eye = me.getEyePosition();
        THUNDERS.removeIf(t -> {
            if (tick < t.due) return false;
            float volume = ManeuverRules.distantThunderVolume(t.distance);
            if (volume <= 0.02F) return true;
            Vec3 to = t.pos.subtract(eye), from = to.lengthSqr() > 1.0 ? eye.add(to.normalize().scale(Math.min(12.0, t.distance))) : t.pos;
            var sound = t.kind == ManeuverRules.CUE_GRAVITON_SLAM ? mio_icif_sounds.RESONANCE_BURST : mio_icif_sounds.MANEUVER_BOOM;
            sound(me.level(), from, sound.get(), volume, ManeuverRules.distantThunderPitch(t.distance));
            return true;
        });
    }

    private static void sound(Level level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }
}
