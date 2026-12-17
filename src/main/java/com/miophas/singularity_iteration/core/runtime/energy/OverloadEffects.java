// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.energy.tile.IOverloadHandler;
import com.miophas.singularity_iteration.core.api.energy.tile.IExplosionPowerOverride;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;

import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyConductor;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.SmallBlastField;
import com.miophas.singularity_iteration.core.prefab.blockentity.MachinePresentation;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/** 0.1.11.400: what too much power does to the world: burnt cables and insulation, shocks, and machine blasts. */
final class OverloadEffects {
    private final IndependentSiEnergy engine;

    OverloadEffects(IndependentSiEnergy engine) { this.engine = engine; }

    /**
     * Melts conductors: removes each planned block that still has the planned
     * block type, and plays smoke and sound. The method removes each melted
     * conductor from the conductor index at once, so no later route in this
     * tick uses it.
     *
     * @return the removed positions. The caller must give them to
     *         {@code forget} and {@code apply}.
     */
    Set<BlockPos> fuseConductors(ServerLevel level, WorldGrid grid, Map<BlockPos, ResourceLocation> fusePlan) {
        var removed = new HashSet<BlockPos>();
        var cableBreakSound = MachinePresentation.cableBreakSound();
        for (var fuse : fusePlan.entrySet()) {
            var at = fuse.getKey();
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk == null || !BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(at).getBlock()).equals(fuse.getValue())) continue;
            var melted = chunk.getBlockState(at);
            if (level.removeBlock(at, false)) {
                // 0.1.11.31: the scaffold or wall the cable was laid in stays (it vanished with the cable)
                if (melted.getBlock() instanceof com.miophas.singularity_iteration.core.api.energy.ICableBlock cable)
                    engine.afterCommit(level, at, () -> { for (var stack : cable.meltDrops(melted)) net.minecraft.world.level.block.Block.popResource(level, at, stack); });
                grid.conductors.remove(point(at));
                grid.accessibilityTick = Long.MIN_VALUE;
                engine.topology.changed(level, at); removed.add(at);
                engine.settlement.fusedWires++;
                com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(level, at, "cable_burnt", "burnt");   // 0.1.11.79: "Mind the Current" for players nearby
                double cx = at.getX() + 0.5, cy = at.getY() + 0.5, cz = at.getZ() + 0.5;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, cx, cy, cz, 30, 0.1, 0.1, 0.1, 0.05);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, cx, cy, cz, 15, 0.15, 0.15, 0.15, 0.03);
                if (cableBreakSound != null) {
                    level.playSound(null, at, cableBreakSound, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                }
            }
        }
        return removed;
    }

    /**
     * Removes the insulation of each planned conductor that is still loaded.
     * The block stays.
     *
     * @return the changed positions. The caller forgets them, and the topology
     *         observes them again.
     */
    Set<BlockPos> stripInsulation(ServerLevel level, WorldGrid grid, Map<BlockPos, ResourceLocation> stripPlan) {
        if (!IndependentEnergyMode.enetCableMeltdown()) return Set.of();
        var stripped = new HashSet<BlockPos>();
        for (var entry : stripPlan.entrySet()) {
            var at = entry.getKey();
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk == null) continue;
            var be = chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK);
            if (be instanceof IEnergyConductor conductor) {
                engine.afterCommit(level, be, conductor::removeInsulation);   // 0.1.11.32 (E-2)
                stripped.add(at);
                com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(level, at, "cable_burnt", "burnt");   // 0.1.11.79: burnt insulation counts too
            }
        }
        return stripped;
    }

    /** The (source, sink) pair of a delivery. Shock damage is grouped by this key. */
    record ShockRoute(BlockPos source, BlockPos receiver) { }

    /**
     * 0.1.10.44 (P-1): true when a living, non-spectator entity meets {@code box}. The candidates (entities in or next to a
     * conductor chunk) are collected once per settlement, so a bare-cable grid with nobody near it costs one walk over the
     * entities of the level per settlement instead of a visit of every delivery path. {@code collectShockDamage} still finds
     * the entities of each exposed conductor exactly.
     */
    boolean livingNear(ServerLevel level, WorldGrid grid, AABB box) {
        // 0.1.11.23: the entity sections around the box (it walked every entity of the dimension once per settlement)
        var found = new ArrayList<LivingEntity>(1);
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(LivingEntity.class), box,
            living -> living.isAlive() && !living.isSpectator(), found, 1);
        return !found.isEmpty();
    }

    /**
     * Collects shock damage for living, non-spectator entities within 1.5 blocks
     * of each exposed conductor. It only collects. {@code settle} applies the
     * damage at the end of the settlement.
     *
     * @param shockPlan exposed conductor position to energy above the insulation absorption, in EU
     */
    void collectShockDamage(ServerLevel level, WorldGrid grid, ShockRoute route, Map<BlockPos, Double> shockPlan) {
        if (!IndependentEnergyMode.enetShockDamage()) return;
        for (var entry : shockPlan.entrySet()) {
            var at = entry.getKey();
            double shockEnergy = entry.getValue();
            var origin = net.minecraft.world.phys.Vec3.atCenterOf(at);
            var box = new AABB(origin.x - 1.5, origin.y - 1.5, origin.z - 1.5,
                origin.x + 1.5, origin.y + 1.5, origin.z + 1.5);
            var nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity.isAlive() && !entity.isSpectator());
            for (var entity : nearby) {
                grid.shocks.add(route, entity, shockEnergy);
            }
        }
    }

    /**
     * Maps a packet size in EU to a tier: up to 32 is 0, up to 128 is 1, up to
     * 512 is 2, up to 2048 is 3, up to 8192 is 4, then one tier per factor 4,
     * capped at 13. Note: no code in this class calls this method.
     */
    static int tierFromPower(long power) {
        if (power <= 32) return 0;
        if (power <= 128) return 1;
        if (power <= 512) return 2;
        if (power <= 2048) return 3;
        if (power <= 8192) return 4;
        int tier = 5;
        long threshold = 32768;
        while (threshold < power && tier < 13) { threshold *= 4; tier++; }
        return tier;
    }

    /**
     * Damages and pushes living entities within 6.5 blocks of an exploded sink.
     * {@link SmallBlastField} computes the damage per entity and treats each
     * non-air block (and each unloaded block) as an obstacle. The field is
     * sampled before {@code applySmallBlockBlast} removes blocks.
     */
    static void applySmallEntityBlast(ServerLevel level, BlockPos center) {
        var origin = net.minecraft.world.phys.Vec3.atCenterOf(center);
        var box = new net.minecraft.world.phys.AABB(origin.x - 6.5, origin.y - 6.5, origin.z - 6.5,
            origin.x + 6.5, origin.y + 6.5, origin.z + 6.5);
        var entities = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
            entity -> entity.isAlive() && !entity.isSpectator());
        if (entities.isEmpty()) return;
        // Sample before neighbour destruction: glass and stone shields both
        // obstruct the measured field even when the glass is then removed.
        var field = new SmallBlastField(origin.x, origin.y, origin.z, (x, y, z) -> {
            var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            return chunk == null || !chunk.getBlockState(new BlockPos(x, y, z)).isAir();
        });
        var source = level.damageSources().explosion(null, null);
        for (var entity : entities) {
            int damage = field.damageAt(entity.getX(), entity.getY(), entity.getZ());
            if (damage == 0 || !entity.hurt(source, damage)) continue;
            var direction = entity.position().subtract(origin).normalize();
            entity.setDeltaMovement(entity.getDeltaMovement().add(direction.scale(damage * 0.021875)));
            entity.hurtMarked = true;
        }
    }

    /**
     * Removes weak blocks next to an exploded sink.
     *
     * <p>Candidates are the 18 face and edge neighbours (squared distance 1 or 2).
     * A block is removed when it is breakable and either the registry marks it
     * as measured, or its explosion resistance is in {@code [0, 1]}. Each drop
     * is kept with probability 3/4, from {@code blockDropRandom}.
     *
     * @param removed output: the method adds each removed position
     */
    void applySmallBlockBlast(ServerLevel level, WorldGrid grid, BlockPos center, Set<BlockPos> removed) {
        // Independent block-only hypothesis from frozen material/position
        // observations: the 18 face/edge neighbours, evaluated individually.
        // The resistance cutoff matches the measured vanilla materials. Values
        // between 1 and 1.5 and other modded blocks remain unverified.
        // R25's new 272-block sample retained 207 dirt items, supporting the frozen
        // three-in-four drop hypothesis for this small blast. Vanilla loot
        // rules still decide the item, and doTileDrops remains authoritative.
        // Entity fields run first. Sounds and other strengths remain separate.
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            int distanceSquared = dx * dx + dy * dy + dz * dz;
            // 0 is the center. 3 is a corner. Keep faces (1) and edges (2).
            if (distanceSquared == 0 || distanceSquared > 2) continue;
            var at = center.offset(dx, dy, dz);
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk == null) continue;
            var state = chunk.getBlockState(at);
            if (state.isAir() || state.getDestroySpeed(level, at) < 0) continue;
            var type = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            float resistance = state.getBlock().getExplosionResistance();
            if (!EnergyNodeRegistry.measuredBlast(type)
                    && (!Float.isFinite(resistance) || resistance < 0 || resistance > 1.0F)) continue;
            var drops = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS)
                ? net.minecraft.world.level.block.Block.getDrops(state, level, at,
                    chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK), null, net.minecraft.world.item.ItemStack.EMPTY)
                : List.<net.minecraft.world.item.ItemStack>of();
            if (level.removeBlock(at, false)) {
                grid.conductors.remove(point(at));
                grid.accessibilityTick = Long.MIN_VALUE;
                grid.machines.remove(at); grid.machinesRevision++;
                grid.initialGeneratorContacts.remove(at);
                engine.topology.changed(level, at);
                removed.add(at);
                engine.settlement.blastBlocks++;
                // nextInt(4) != 0 is true for 3 of 4 values: keep 3/4 of the drops.
                for (var drop : drops) if (engine.blockDropRandom.nextInt(4) != 0)
                    net.minecraft.world.level.block.Block.popResource(level, at, drop);
            }
        }
    }

    /**
     * A packet above the limit of {@code sink}: its {@link IOverloadHandler} handles it, or the machine explodes, unless its
     * {@link IExplosionPowerOverride} says no. The blast has one fixed small size.
     */
    void overload(ServerLevel level, WorldGrid grid, Port sink, double packet, Set<BlockPos> removed) {
        var at = sink.position();
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntity(at) != sink.tile() || !chunk.getBlockState(at).equals(sink.state())) return;
        if (sink.tile() instanceof IOverloadHandler handler && handler.onOverload(EnergyNetGlobal.getTierFromPower(packet))) return;
        if (sink.tile() instanceof IExplosionPowerOverride override && !override.shouldExplode()) return;
        if (!level.removeBlock(at, false)) return;
        grid.endpointEdits++;
        grid.machines.remove(at); grid.machinesRevision++;
        grid.initialGeneratorContacts.remove(at);
        engine.topology.changed(level, at);
        removed.add(at);
        engine.settlement.destroyedReceivers++;
        double cx = at.getX() + 0.5, cy = at.getY() + 0.5, cz = at.getZ() + 0.5;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, cx, cy, cz, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, cx, cy, cz, 20, 0.2, 0.2, 0.2, 0.05);
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, 1.0F);
        applySmallEntityBlast(level, at);
        applySmallBlockBlast(level, grid, at, removed);
        // 0.1.10.12: for the reactor accident audit
        OverloadBlastLog.record(level.dimension().location().toString(), at.getX(), at.getY(), at.getZ(), level.getGameTime());
        GridAlarms.record(level, GridAlarms.Type.MACHINE_EXPLODED, at, 0, packet);   // 0.1.10.22 (G7)
        com.miophas.singularity_iteration.core.api.advancement.MioAchievements.at(level, at, "industrial_accident", "machine_exploded");
    }
}
