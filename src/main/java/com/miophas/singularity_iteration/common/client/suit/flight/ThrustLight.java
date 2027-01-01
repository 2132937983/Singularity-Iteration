// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.armament.Mounts;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.field.ThrustField;
import com.miophas.singularity_iteration.common.client.flight.JetpackSoundClient;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.NozzleDraw;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoFx;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.RcsAllocator;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * The jetpack in normal flight, of every player in sight (0.1.11.444): how hard it pushes comes from
 * {@link JetpackSoundClient#throttle}, as the sound; {@link ThrustField} makes light of it at the ports of what is worn. Option
 * {@code motion_fx}. Special Maneuver flight has its own light ({@link FlightLight}).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ThrustLight {
    private ThrustLight() {}

    private static final class Push { float now, was; boolean posed; }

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

    private static boolean visible(FieldFrame f, Player p) {
        Minecraft mc = Minecraft.getInstance();
        return FcsClientConfig.motionFx() && !p.isInvisible() && !p.isSpectator() && !NanoFx.redrawing()
            && (p != mc.getCameraEntity() || !mc.options.getCameraType().isFirstPerson())
            && f.distanceTo(p.getX(), p.getY(), p.getZ()) <= 72;
    }

    /** Posed ports, in the same eye-relative coordinates as the coherent skin. */
    private static boolean port(LivingEntity who, HumanoidModel<?> model, PoseStack pose, QuantumNozzles.Nozzle n, Vector3f position, Vector3f axis) {
        ModelPart part = switch (n.part()) {
            case BODY -> model.body;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
        };
        if (!part.visible || part.skipDraw) return false;
        boolean jet = Mounts.jet(who, n.name(), position);                       // 0.1.11.469: out of the engine that is there
        if (jet) pose.last().pose().transformPosition(position);
        pose.pushPose();
        Mounts.into(pose, model, part, n.y() / 16);
        var transform = pose.last().pose();
        if (!jet) {
            float x = n.x() / 16, y = n.y() / 16, z = n.z() / 16;
            if (n.kind() == QuantumNozzles.Kind.RCS) {                            // it blows along one axis: out to the face of the plate
                Mounts.Plates on = Mounts.plates(who, model, part);
                if (n.dx() != 0) x = on.out(0, n.dx() > 0 ? 1 : -1, x, y, z);
                else if (n.dy() != 0) y = on.out(1, n.dy() > 0 ? 1 : -1, x, y, z);
                else z = on.out(2, n.dz() > 0 ? 1 : -1, x, y, z);
            }
            transform.transformPosition(x, y, z, position);
        }
        transform.transformDirection(n.dx(), n.dy(), n.dz(), axis).normalize();
        pose.popPose();
        return position.isFinite() && axis.isFinite();
    }

    /** Put the short standing waves on the actual hinge and heel positions, including crouch and stride. */
    public static void quantum(Player p, HumanoidModel<?> model, PoseStack pose, float partial) {
        Push s = PUSH.get(p);
        if (s == null || s.posed) return;
        FieldFrame f = FieldPipeline.open();
        if (f == null || !visible(f, p)) return;
        float power = Mth.lerp(partial, s.was, s.now);
        if (power < .02F) return;
        boolean pulls = NozzleDraw.variant(p) == QuantumNozzles.Variant.GRAVITON;
        boolean boots = NozzleDraw.boots(p);
        float coherence = p == Minecraft.getInstance().player ? QuantumClient.sharpness() : 1;
        Vector3f at = new Vector3f(), axis = new Vector3f();
        for (var n : NozzleDraw.worn(p, partial)) {
            boolean sole = n.name().startsWith("sole_");
            if (!sole && n.kind() != QuantumNozzles.Kind.MAIN && !(pulls && !boots && n.name().equals("gyro"))) continue;
            if (!port(p, model, pose, n, at, axis)) continue;
            ThrustField.quantum(f, f.eyeX + at.x, f.eyeY + at.y, f.eyeZ + at.z, pulls ? 1.5F : n.size(),
                power * (sole && !pulls ? .6F : 1), coherence, (float) (p.getX() - p.xo), (float) (p.getZ() - p.zo), pulls);
        }
        s.posed = true;
        f.light(1);
    }

    /** Short near-field fringes. The long wake and ground wave stay with FlightLight. */
    public static void maneuver(Player p, HumanoidModel<?> model, PoseStack pose, List<QuantumNozzles.Nozzle> nozzles, float[] powers) {
        FieldFrame f = FieldPipeline.open();
        if (f == null || f.detail == 0 || !visible(f, p) || f.distanceTo(p.getX(), p.getY(), p.getZ()) > 36) return;
        float coherence = p == Minecraft.getInstance().player ? QuantumClient.sharpness() : 1;
        Vector3f at = new Vector3f(), axis = new Vector3f();
        for (int i = 0; i < nozzles.size(); i++) {
            var n = nozzles.get(i);
            if (powers[i] <= .02F || n.kind() == QuantumNozzles.Kind.FIELD || !port(p, model, pose, n, at, axis)) continue;
            ThrustField.fringe(f, f.eyeX + at.x, f.eyeY + at.y, f.eyeZ + at.z,
                axis.x, axis.y, axis.z, n.size(), powers[i], coherence);
        }
        f.light(1);
    }

    /** Electric packs and the unposed fallback for players culled outside the view. */
    public static void show(FieldFrame f, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : mc.level.players()) {
            Push s = PUSH.get(p);
            if (s == null) continue;
            if (s.posed) { s.posed = false; continue; }
            if (Flyers.inManeuver(p) || !visible(f, p)) continue;
            float power = Mth.lerp(partial, s.was, s.now);
            Vec3 at = p.getPosition(partial);
            if (power < 0.02F || f.distanceTo(at.x, at.y, at.z) > 72) continue;
            double yaw = Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
            float cos = (float) Math.cos(yaw), sin = (float) Math.sin(yaw);
            float vx = (float) (p.getX() - p.xo), vy = (float) (p.getY() - p.yo), vz = (float) (p.getZ() - p.zo);
            float[] o = new float[3];
            if (!SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST))) {
                var fans = Mounts.fans(p);                                       // 0.1.11.469: out of the fans that are there
                for (Vector3f fan : fans) {
                    FieldFrame.onBody(fan.x, fan.y, -fan.z, cos, sin, o, 0);
                    ThrustField.electric(f, at.x + o[0], at.y + o[1], at.z + o[2], cos, sin, 1, power, vx, vy, vz);
                }
                if (fans.isEmpty()) for (int side = -1; side <= 1; side += 2) {
                    FieldFrame.onBody(ELECTRIC_X * side * PIXEL, NECK - ELECTRIC_Y * PIXEL, ELECTRIC_Z * PIXEL, cos, sin, o, 0);
                    ThrustField.electric(f, at.x + o[0], at.y + o[1], at.z + o[2], cos, sin, 1, power, vx, vy, vz);
                }
                continue;
            }
            boolean pulls = NozzleDraw.variant(p) == QuantumNozzles.Variant.GRAVITON;
            float coherence = p == mc.player ? QuantumClient.sharpness() : 1;
            boolean boots = NozzleDraw.boots(p);
            for (QuantumNozzles.Nozzle n : NozzleDraw.worn(p, partial)) {
                boolean sole = n.name().startsWith("sole_");
                if (!sole && n.kind() != QuantumNozzles.Kind.MAIN && !(pulls && !boots && n.name().equals("gyro"))) continue;
                float[] port = RcsAllocator.bodyPosition(n);
                FieldFrame.onBody(port[0] * PIXEL, NECK - port[1] * PIXEL, port[2] * PIXEL, cos, sin, o, 0);
                ThrustField.quantum(f, at.x + o[0], at.y + o[1], at.z + o[2], pulls ? 1.5F : n.size(),
                    power * (sole && !pulls ? .6F : 1), coherence, vx, vz, pulls);
            }
        }
    }
}
