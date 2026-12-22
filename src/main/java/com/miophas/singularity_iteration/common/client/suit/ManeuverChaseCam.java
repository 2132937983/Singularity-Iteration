// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.FlightVfxRules;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * The camera behind a flyer in the Special Maneuver Mode:
 * <ul>
 *   <li><b>It is on a spring.</b> The gathering before the barrier draws it close; a boost, the barrier and the slipstream leave
 *       it behind until it catches up; the air brake lets it run up on the flyer.</li>
 *   <li><b>It stands off the middle in a turn</b>, to the outside and a little lower, so that the wake sweeps across the picture.</li>
 *   <li><b>It trembles only against resistance</b> (0.1.11.444): while the waves pile up before the barrier, and close to the
 *       ground. Past the barrier it is still, and in the slipstream there is nothing left to shake it.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ManeuverChaseCam {
    private ManeuverChaseCam() {}

    private static float springDist = 4.0F;
    private static float catapultKick = 0.0F;
    private static float lateralOffset = 0.0F;
    private static float verticalOffset = 0.0F;
    private static long lastFrameNs = 0L;

    public static void reset() {
        springDist = 4.0F;
        catapultKick = 0.0F;
        lateralOffset = 0.0F;
        verticalOffset = 0.0F;
        lastFrameNs = 0L;
    }

    /** Fires a sudden forward catapult lag impulse so the flyer visibly blasts away from the chase camera. */
    public static void kickDistance(float extraBlocks) {
        float scale = FcsClientConfig.dynamicChaseCam();
        if (scale <= 0.001F) return;
        catapultKick = Math.min(4.6F, catapultKick + extraBlocks * (0.65F + 0.35F * scale));
    }

    @SubscribeEvent
    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        float scale = FcsClientConfig.dynamicChaseCam();
        float slamCrouch = Flyers.localSlamCrouch();
        if (player == null || event.isCameraFlipped() || (!LocalFlight.isFlying() && slamCrouch <= 0.01F) || scale <= 0.001F) {
            springDist = 4.0F;
            catapultKick = 0.0F;
            return;
        }

        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016F : Mth.clamp((nowNs - lastFrameNs) * 1.0E-9F, 1.0E-4F, 0.1F);
        lastFrameNs = nowNs;

        float partial = event.getCamera().getPartialTickTime();
        double mach = Flyers.machOf(player);
        float gather = Flyers.warpGather(player, partial);
        float slip = Flyers.slipBlendOf(player);
        float brake = Flyers.brakeOf(player);
        boolean slamming = LocalFlight.isGravitonSlamming();

        catapultKick *= (1.0F - ManeuverRules.expAlpha(3.4F, dt));
        if (brake > 0.25F) catapultKick *= (1.0F - ManeuverRules.expAlpha(9.0F, dt));

        float baseTarget = FlightVfxRules.chaseCamTargetDistance(mach, gather, slip, brake, scale);
        if (slamming) baseTarget += 1.45F * (0.65F + 0.35F * scale);
        if (slamCrouch > 0.01F) baseTarget = Mth.lerp(slamCrouch, baseTarget, 3.25F);
        float desired = Mth.clamp(baseTarget + catapultKick, 2.75F, 10.2F);
        float followRate = desired > springDist ? 9.5F : (brake > 0.3F || slamCrouch > 0.1F ? 8.5F : 4.2F);
        springDist += (desired - springDist) * ManeuverRules.expAlpha(followRate, dt);
        event.setDistance(springDist);

        // Smooth lateral banking & slight low-angle heroic framing offsets for CameraChaseMixin
        float targetLat = FlightVfxRules.chaseCamLateralOffset(LocalFlight.camYawRate(), mach, scale);
        float targetVert = (0.24F * FlightVfxRules.smoothstep(0.75F, 1.45F, (float) mach)
            + 0.14F * slip - 0.14F * brake + 0.32F * slamCrouch)
            * (0.65F + 0.35F * scale);
        lateralOffset += (targetLat - lateralOffset) * ManeuverRules.expAlpha(6.5F, dt);
        verticalOffset += (targetVert - verticalOffset) * ManeuverRules.expAlpha(5.5F, dt);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        float scale = FcsClientConfig.dynamicChaseCam();
        if (player == null || !LocalFlight.isFlying() || scale <= 0.001F) return;

        float amp = FlightVfxRules.buffetDegrees(Flyers.warpGather(player, (float) event.getPartialTick()), FlightLight.lowness(player), Flyers.slipBlendOf(player), scale);
        if (mc.options.getCameraType().isFirstPerson()) amp *= 0.35F; // keep cockpit HUD crisp
        if (amp <= 0.004F) return;

        double t = (player.tickCount + event.getPartialTick()) * 0.05;
        float dPitch = (float) (Math.sin(t * 119.0) * 0.55 + Math.sin(t * 193.0 + 1.3) * 0.45) * amp;
        float dYaw = (float) (Math.cos(t * 107.0 + 0.7) * 0.50 + Math.sin(t * 179.0) * 0.50) * amp * 0.85F;
        float dRoll = (float) Math.sin(t * 149.0 + 2.1) * amp * 1.15F;
        event.setPitch(event.getPitch() + dPitch);
        event.setYaw(event.getYaw() + dYaw);
        event.setRoll(event.getRoll() + dRoll);
    }

    /**
     * Called from {@code CameraChaseMixin} at the tail of {@link Camera#setup}: applies collision-safe Anthem-style
     * lateral banking &amp; vertical framing offsets in third-person back chase view.
     */
    public static Vec3 computeSafeFramingShift(Camera camera, BlockGetter levelGetter) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !LocalFlight.isFlying() || FcsClientConfig.dynamicChaseCam() <= 0.001F) {
            return Vec3.ZERO;
        }
        if (Math.abs(lateralOffset) < 0.005F && Math.abs(verticalOffset) < 0.005F) {
            return Vec3.ZERO;
        }
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        // Shift camera slightly to the OUTSIDE of the turn (opposite inner lean) and slightly lower for heroic upward framing
        Vec3 shift = new Vec3(
            left.x * lateralOffset - up.x * verticalOffset,
            left.y * lateralOffset - up.y * verticalOffset,
            left.z * lateralOffset - up.z * verticalOffset
        );
        if (!(levelGetter instanceof Level level)) return shift;

        Vec3 from = camera.getPosition();
        Vec3 to = from.add(shift);
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() == HitResult.Type.MISS) return shift;
        double safeFrac = Math.max(0.0, (hit.getLocation().distanceTo(from) - 0.22) / Math.max(1.0E-4, shift.length()));
        return shift.scale(Math.min(1.0, safeFrac));
    }
}
