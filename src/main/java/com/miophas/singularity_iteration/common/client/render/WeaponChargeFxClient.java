// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.armory.WingmanBurstFx;
import com.miophas.singularity_iteration.common.client.handheld.HandFx;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.tools.WeaponChargeFx;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import com.miophas.singularity_iteration.common.client.item.LaserGunPose;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Client side of {@link WeaponChargeFx} (0.1.8.0): what the client does when it hears of a shot. 0.1.11.465: the flash at the muzzle is drawn by
 * {@link HandFx}: torn flames in the gun's colour where the barrel ends, small for the own eye. It was a star and a ball of light turned to
 * the eye, with a ring of sparks that gathered after the bolt had left. The client options {@code muzzle_flash} and {@code reduced_flashes}
 * control it as before.
 *
 * <p><b>Camera kick.</b> The own shots tip the view up by 0.5, 1 or 1.5 degrees (light, medium, heavy; 0.1.11.327, it
 * was 0.5 to 2.4 with a roll), then it settles in about 150 ms. Only the rendered camera moves; the aim and the
 * player rotation do not. Option {@code recoil_camera} scales it (0 = off).
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class WeaponChargeFxClient {
    private WeaponChargeFxClient() {}

    private static float kick, kickRoll;
    private static long kickStart;

    public static void play(WeaponChargeFx.Shot shot) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(shot.entityId());
        if (!(e instanceof LivingEntity shooter)) return;
        Vec3 look = shooter.getViewVector(1.0F);
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 right = look.cross(up).lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : look.cross(up).normalize();
        Vec3 upv = right.cross(look).normalize();
        boolean firstPerson = shooter == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 muzzle = BeamFx.muzzle(shooter, shot.mainHand(), 1.0F);
        if (shot.kind() == WeaponChargeFx.BLAST) {   // 0.1.11.465
            LaserGunPose.fired(shooter);
            HandFx.blast(shooter, shot.power());
            return;
        }
        boolean spool = shot.kind() == WeaponChargeFx.SPOOL;
        if (!spool) {
            LaserGunPose.fired(shooter);   // 0.1.11.325 (G-01)
            // 0.1.10.31 (S-9): the fist light of a suit gauntlet flashes with the shot
            SuitGlowLayer.fired(shooter, shot.mainHand(), shot.color(), shot.power());
            if (shooter instanceof WingmanEntity w && FcsClientConfig.wingmanFx()) {   // 0.1.11.436: one flash per shot, its own
                WingmanBurstFx.shot(w, shot.power(), shot.color());
                return;
            }
        }
        float p = shot.power();
        HandFx.shot(shooter, shot.mainHand(), p, shot.color(), spool);
        if (spool) return;
        int tier = GunImpact.tier(p);
        // 0.1.11.327 (style C, the user's choice): a heavy gun vents a puff of steam from its side after each shot
        if (tier == GunImpact.HEAVY) {
            Vec3 vent = muzzle.subtract(look.scale(firstPerson ? 0.35 : 0.55)).add(right.scale(shot.mainHand() == (shooter.getMainArm() == HumanoidArm.RIGHT) ? 0.12 : -0.12));
            Vec3 side = right.scale(shot.mainHand() == (shooter.getMainArm() == HumanoidArm.RIGHT) ? 1 : -1);
            for (int i = 0; i < 5; i++) {
                Vec3 v = side.scale(0.05 + 0.04 * mc.level.random.nextDouble()).add(0, 0.03 + 0.03 * mc.level.random.nextDouble(), 0);
                mc.level.addParticle(ParticleTypes.WHITE_SMOKE, vent.x, vent.y, vent.z, v.x, v.y, v.z);
            }
        }
        if (shooter == mc.player) {
            LaserGunPose.ownShot(tier);
            float strength = FcsClientConfig.recoilCamera();
            if (strength > 0) {
                // 0.1.11.327 (the user's choice "restrained at the hand"): the view only tips 0.5 / 1 / 1.5 degrees, no roll; the
                // force is at the target (GunImpactClient)
                kick = (0.5F + 0.5F * tier) * strength;
                kickRoll = 0;
                kickStart = System.nanoTime();
            }
        }
    }

    /** Camera kick of the own shots: quick rise (20 ms), exponential settle (about 150 ms). */
    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (kick <= 0) return;
        float t = (System.nanoTime() - kickStart) / 1.0E9F;
        if (t > 0.4F) { kick = 0; return; }
        float env = Mth.clamp(t / 0.02F, 0, 1) * (float) Math.exp(-t / 0.05F);
        event.setPitch(event.getPitch() - kick * env);
        event.setRoll(event.getRoll() + kickRoll * env);
    }
}
