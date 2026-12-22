// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.ThrustField;
import com.miophas.singularity_iteration.common.client.flight.JetpackSoundClient;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.NozzleDraw;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The jetpack in normal flight, of every player in sight (0.1.11.444): how hard it pushes comes from
 * {@link JetpackSoundClient#throttle}, as the sound; {@link ThrustField} makes light of it at the ports of what is worn. Option
 * {@code motion_fx}. Special Maneuver flight has its own light ({@link FlightLight}).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ThrustLight {
    private ThrustLight() {}

    private static final class Push { float now, was; }

    private static final EntityState<Push> PUSH = EntityState.perLife();
    /** The two ports of an electric jetpack, in pixels of the body as {@link QuantumNozzles} counts them. */
    private static final float ELECTRIC_X = 2.6F, ELECTRIC_Y = 11, ELECTRIC_Z = 4.2F;
    /** Blocks in a pixel of a player, and the height of its neck. */
    private static final float PIXEL = 0.9375F / 16, NECK = 24 * PIXEL;

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!p.level().isClientSide) return;
        float power = !FcsClientConfig.motionFx() || p.isSpectator() || p.isInvisible() || Flyers.inManeuver(p) ? 0 : JetpackSoundClient.throttle(p);
        Push s = PUSH.get(p);
        if (s == null) {
            if (power <= 0) return;
            PUSH.put(p, s = new Push());
        }
        s.was = s.now;
        s.now += (power - s.now) * (power > s.now ? 0.55F : 0.4F);
        if (power <= 0 && s.now < 0.01F && s.was < 0.03F) PUSH.remove(p);
    }

    public static void show(FieldFrame f, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : mc.level.players()) {
            Push s = PUSH.get(p);
            if (s == null || p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            float power = Mth.lerp(partial, s.was, s.now);
            Vec3 at = p.getPosition(partial);
            if (power < 0.02F || f.distanceTo(at.x, at.y, at.z) > 72) continue;
            double yaw = Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
            float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
            float vx = (float) (p.getX() - p.xo), vy = (float) (p.getY() - p.yo), vz = (float) (p.getZ() - p.zo);
            float[] o = new float[3];
            if (!SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST))) {
                for (int side = -1; side <= 1; side += 2) {
                    FieldFrame.onBody(ELECTRIC_X * side * PIXEL, NECK - ELECTRIC_Y * PIXEL, ELECTRIC_Z * PIXEL, cos, sin, o, 0);
                    ThrustField.electric(f, at.x + o[0], at.y + o[1], at.z + o[2], cos, sin, 1, power, vx, vy, vz);
                }
                continue;
            }
            boolean pulls = NozzleDraw.variant(p) == QuantumNozzles.Variant.GRAVITON;
            float coherence = p == mc.player ? QuantumClient.sharpness() : 1;
            if (!pulls) for (QuantumNozzles.Nozzle n : NozzleDraw.worn(p, partial)) {
                if (n.kind() != QuantumNozzles.Kind.MAIN) continue;
                FieldFrame.onBody(n.x() * PIXEL, NECK - n.y() * PIXEL, n.z() * PIXEL, cos, sin, o, 0);
                ThrustField.quantum(f, at.x + o[0], at.y + o[1], at.z + o[2], n.size(), power, coherence, vx, vz, false);
            }
            if (pulls || NozzleDraw.boots(p)) for (int side = -1; side <= 1; side += 2) {
                FieldFrame.onBody(2 * side * PIXEL, 0.02F, 0, cos, sin, o, 0);
                ThrustField.quantum(f, at.x + o[0], at.y + o[1], at.z + o[2], pulls ? 1.5F : 1, power * (pulls ? 1 : 0.6F), coherence, vx, vz, pulls);
            }
        }
    }
}
