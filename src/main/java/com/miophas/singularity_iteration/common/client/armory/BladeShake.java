// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 0.1.11.240 (SlashBlade collab R2): a short camera shake from the collab blades' slash arts, weaker with distance and
 * scaled (or turned off) by the impact camera shake option.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class BladeShake {
    private BladeShake() {}

    private static final double RANGE = 24;
    private static float strength;
    private static long start, length;

    /** Shakes by up to {@code degrees} for {@code ticks}, from {@code at}. A weaker shake does not replace a stronger one. */
    public static void add(Vec3 at, float degrees, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float s = degrees * FcsClientConfig.impactShake() * (float) Mth.clamp(1 - mc.player.position().distanceTo(at) / RANGE, 0, 1);
        if (s <= 0.01F || s < now()) return;
        strength = Math.min(s, 4);
        start = System.nanoTime();
        length = ticks * 50_000_000L;
    }

    private static float now() {
        if (strength <= 0) return 0;
        float t = (System.nanoTime() - start) / (float) length;
        if (t < 1) return strength * (1 - t) * (1 - t);
        return strength = 0;
    }

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        float s = now();
        if (s <= 0 || Minecraft.getInstance().isPaused()) return;
        float t = (System.nanoTime() - start) / 1.0E9F;
        event.setPitch(event.getPitch() + s * (Mth.sin(t * 71) * 0.6F + Mth.sin(t * 113 + 1) * 0.4F));
        event.setYaw(event.getYaw() + s * 0.6F * (Mth.sin(t * 83 + 2) * 0.6F + Mth.sin(t * 127) * 0.4F));
        event.setRoll(event.getRoll() + s * 0.5F * Mth.sin(t * 97 + 0.5F));
    }
}
