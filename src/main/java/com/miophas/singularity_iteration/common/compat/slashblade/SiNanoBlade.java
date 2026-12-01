// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Timeline;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBladeContent.Variant;
import mods.flammpfeil.slashblade.event.handler.FallHandler;
import mods.flammpfeil.slashblade.registry.combo.ComboState;
import mods.flammpfeil.slashblade.slasharts.Drive;
import mods.flammpfeil.slashblade.util.AttackManager;
import mods.flammpfeil.slashblade.util.KnockBacks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.234 (SlashBlade collab B2): the nano blade's slash art.
 *
 * <ul>
 *   <li><b>Piezo cleave</b> ({@code mio_icif:piezo_cleave}): the piezo stack rings up a standing wave along the line of the
 *       cut (orange antinodes, white nodes), then three cuts follow each other within 8 ticks, flat and at plus and minus
 *       30 degrees: the afterimages of a blade moving faster than the eye. Just: a fourth, vertical critical cut. Super:
 *       six cuts and the wave rung again on the fourth.</li>
 * </ul>
 * The slash art's EU is paid in {@link SiSlashBladeServer#onSlashArt}; the passive is in {@link SiBladePassives}.
 */
final class SiNanoBlade {
    private SiNanoBlade() {}

    static final int ORANGE = 0xFF7A1F, HOT = 0xFFC46B;
    /** Half-wavelengths of the standing wave along the cut. */
    static final int HALF_WAVES = 3;

    /** 0.1.11.239 (R1): the nano cut's own motion ({@code tools/models/nano_sa_motion.py}): the blade's file and the body's. */
    static final ResourceLocation BLADE_MOTION = SiSlashBladeContent.id("combostate/nano_cut.vmd"),
        BODY_MOTION = SiSlashBladeContent.id("combostate/nano_cut_pl.vmd");
    /** Its frames (30 a second): 42 ticks. The cut is on ticks 5 to 7, the blade is sheathed on tick 24. */
    static final int MOTION_FRAMES = 63;

    /** 0.1.11.239 (R1): the motion alone; the nano blade's new slash art (R2) puts its cut and its split on it. */
    static ComboState nanoCut() {
        return ComboState.Builder.newInstance().startAndEnd(0, MOTION_FRAMES).priority(50).motionLoc(BLADE_MOTION)
            .next(user -> SiSlashBladeContent.sb("none"))
            .nextOfTimeout(user -> SiSlashBladeContent.sb("none"))
            .addTickAction(FallHandler::fallDecrease)
            .build();
    }

    static ComboState piezoCleave(Variant v) {
        Timeline t = new Timeline();
        int vFlag = v == Variant.SUPER ? BladeFxPacket.FLAG_SUPER : v == Variant.JUST ? BladeFxPacket.FLAG_JUST : BladeFxPacket.FLAG_NORMAL;
        // the timeline starts at tick 1
        t.put(1, user -> {
            if (user.level() instanceof ServerLevel level) standingWave(level, user, 8.0, vFlag);
            SiSlashBladeContent.sound(user, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 2.0F);
        });
        int cuts = v == Variant.SUPER ? 6 : 3;
        float[] rolls = {0F, 30F, -30F, 15F, -15F, 0F};
        for (int i = 0; i < cuts; i++) {
            final float roll = rolls[i];
            final boolean last = i == cuts - 1;
            t.put(4 + i * (v == Variant.SUPER ? 3 : 4), user -> {
                if (!(user.level() instanceof ServerLevel level)) return;
                AttackManager.doSlash(user, roll, Vec3.ZERO, false, false, 0.6);
                Drive.doSlash(user, roll, 0F, 10, last ? HOT : ORANGE, Vec3.ZERO, false, 0.8, KnockBacks.cancel, 1.8F);
                Vec3 origin = user.getEyePosition().add(0, -0.25, 0);
                int flags = (v == Variant.SUPER ? BladeFxPacket.FLAG_SUPER : 0) | (last ? BladeFxPacket.FLAG_RED_HOT : 0);
                PacketDistributor.sendToPlayersNear(level, null, origin.x, origin.y, origin.z, 64,
                    BladeFxPacket.of(BladeFxPacket.NANO_SLASH, origin, user.getLookAngle(), roll, v == Variant.SUPER ? 3.4F : 3.1F, flags));
                SiSlashBladeContent.sound(user, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 1.7F);
            });
        }
        if (v == Variant.SUPER) t.put(13, user -> {
            if (user.level() instanceof ServerLevel level) standingWave(level, user, 10.0, BladeFxPacket.FLAG_SUPER);
        });
        if (v == Variant.JUST) t.put(16, user -> {
            if (!(user.level() instanceof ServerLevel level)) return;
            Drive.doSlash(user, -90F, 0F, 14, HOT, Vec3.ZERO, true, 1.2, KnockBacks.cancel, 2.0F);
            Vec3 origin = user.getEyePosition().add(0, -0.2, 0);
            PacketDistributor.sendToPlayersNear(level, null, origin.x, origin.y, origin.z, 64,
                BladeFxPacket.of(BladeFxPacket.NANO_SLASH, origin, user.getLookAngle(), -90F, 4.4F, BladeFxPacket.FLAG_JUST));
            SiSlashBladeContent.sound(user, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.4F);
        });
        return SiSlashBladeContent.state(1600, 1659, t, "drive_vertical_end");
    }

    /** Sends the client 3D standing-wave ribbon + node piezo arcs along the user's look. */
    static void standingWave(ServerLevel level, LivingEntity user, double length, int flags) {
        Vec3 look = user.getLookAngle().normalize();
        Vec3 from = user.getEyePosition().add(look.scale(0.8)).add(0, -0.25, 0);
        PacketDistributor.sendToPlayersNear(level, null, from.x, from.y, from.z, 64,
            BladeFxPacket.of(BladeFxPacket.NANO_WAVE, from, look, (float) length, HALF_WAVES, flags));
    }
}
