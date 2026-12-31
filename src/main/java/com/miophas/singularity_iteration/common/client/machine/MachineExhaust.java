// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 0.1.11.455 (PROJECT DYNAMO): what burns smokes, and what runs on steam lets a little of it go, as much as it works: the load
 * is the one that its sound and its window have ({@link MachineVitals}). A machine that is held back by its supply smokes less,
 * one that stands not at all. Close to the player only, out of the top of the block and only when that is free; the particle
 * setting of the game counts.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class MachineExhaust {
    private MachineExhaust() {}

    /** How far it is seen, and at most how many puffs a tick all machines together give. */
    private static final double REACH = 20;
    private static final int MOST = 6;

    /** Puffs a second at full load. */
    private record Puff(SimpleParticleType what, double rate) { }

    private static final Puff SOOT = new Puff(ParticleTypes.SMOKE, 5), THICK = new Puff(ParticleTypes.LARGE_SMOKE, 2.5), STEAM = new Puff(ParticleTypes.WHITE_SMOKE, 4);

    private static final Map<String, Puff> KINDS = Map.ofEntries(
        Map.entry("generator/block_thermal_generator", SOOT), Map.entry("generator/block_semifluid_generator", SOOT),
        Map.entry("generator/block_advanced_semifluid_generator", SOOT), Map.entry("generator/block_diesel_generator", SOOT),
        Map.entry("generator/block_drop_generator", THICK), Map.entry("generator/block_advanced_drop_generator", THICK),
        Map.entry("hugenerator/block_solid_heat_generator", SOOT), Map.entry("hugenerator/block_fluid_heat_generator", SOOT),
        Map.entry("producer/block_blast_furnace", THICK), Map.entry("producer/block_blast_furnace_advanced", THICK),
        Map.entry("producer/block_steam_generator", STEAM), Map.entry("producer/block_steam_kinetic_generator", STEAM),
        Map.entry("generator/block_steam_turbine", STEAM));

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        Vec3 eye = mc.player.getEyePosition();
        int[] left = {MOST};
        Acoustics.eachRunning((at, vitals) -> {
            if (left[0] <= 0 || eye.distanceToSqr(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5) > REACH * REACH) return;
            var kind = KINDS.get(BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).getPath());
            if (kind == null || level.random.nextDouble() >= chance(kind.rate, vitals.load())) return;
            if (level.getBlockState(at.above()).isSolidRender(level, at.above())) return;
            left[0]--;
            puff(level, at, kind.what);
        });
    }

    /** The chance of a puff in one tick; an unknown load counts as full. */
    static double chance(double rate, double load) { return rate / 20 * (load < 0 ? 1 : Math.clamp(load, 0, 1.5)); }

    private static void puff(ClientLevel level, BlockPos at, SimpleParticleType what) {
        RandomSource r = level.random;
        level.addParticle(what, at.getX() + 0.35 + r.nextDouble() * 0.3, at.getY() + 1.02, at.getZ() + 0.35 + r.nextDouble() * 0.3,
            (r.nextDouble() - 0.5) * 0.01, 0.03 + r.nextDouble() * 0.02, (r.nextDouble() - 0.5) * 0.01);
    }
}
