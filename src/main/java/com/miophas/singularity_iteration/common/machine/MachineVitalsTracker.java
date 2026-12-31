// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_default;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractTankBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractWireBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.448: tells each player what the machines around do ({@link MachineVitals}), twice a second and only what changed. A
 * machine that keeps its load costs nothing but the look at it; machines out of earshot are not looked at.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class MachineVitalsTracker {
    private MachineVitalsTracker() {}

    /** Ticks between two looks, and the distance in chunks. */
    public static final int INTERVAL = 10, CHUNKS = 3;

    /** What a player was told last, by position. */
    private static final class Told {
        ResourceKey<Level> level;
        Long2IntOpenHashMap sent = new Long2IntOpenHashMap();
    }
    private static final EntityState<Told> TOLD = EntityState.kept();
    private static final MachineVitals SCRATCH = new MachineVitals();

    /** The vitals of one machine as they are now, null when it failed. The object is reused by the next call. */
    public static MachineVitals read(StatefulBlockEntity machine) { return read(machine, false); }

    private static MachineVitals read(StatefulBlockEntity machine, boolean watched) {
        try {
            machine.readVitals(SCRATCH);
            if (SCRATCH.status() == null) {
                // The lamp already bridges the short gap between two operations.
                MachineStatus lamp = machine instanceof AbstractEnergyBlockEntity energy ? MachineStatusTracker.sentStatus(energy, watched) : null;
                SCRATCH.status(lamp != null && lamp != MachineStatus.OFF ? lamp : RunProperty.isOn(machine.getBlockState()) ? MachineStatus.RUNNING : MachineStatus.OFF);
            }
            return SCRATCH;
        } catch (RuntimeException broken) {
            return null;   // Its sound must never stop a machine.
        }
    }

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && (player.tickCount + player.getId()) % INTERVAL == 0) tell(player);
    }

    private static void tell(ServerPlayer player) {
        if (player.connection == null || !player.connection.hasChannel(MachineVitalsPacket.TYPE)) return;
        var level = player.serverLevel();
        Told told = TOLD.getOrCreate(player, Told::new);
        if (told.level != level.dimension()) {
            told.level = level.dimension();
            told.sent.clear();
        }
        LongArrayList positions = new LongArrayList();
        IntArrayList vitals = new IntArrayList();
        Long2IntOpenHashMap now = new Long2IntOpenHashMap(told.sent.size());
        int cx = player.chunkPosition().x, cz = player.chunkPosition().z;
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++)
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null || !player.getChunkTrackingView().contains(x, z)) continue;
                for (var entity : chunk.getBlockEntities().values()) {
                    // Cables are the most of all and never sound.
                    if (!(entity instanceof StatefulBlockEntity machine) || machine instanceof AbstractWireBlockEntity || machine.isRemoved()) continue;
                    // Pipes and tanks are many and quiet: only those next to the player.
                    if ((machine instanceof mio_icif_pipe_default || machine instanceof AbstractTankBlockEntity) && Math.max(Math.abs(x - cx), Math.abs(z - cz)) > 1) continue;
                    MachineVitals read = read(machine, true);
                    if (read == null) continue;
                    long at = machine.getBlockPos().asLong();
                    int packed = read.pack();
                    boolean known = told.sent.containsKey(at);
                    // Nothing to tell about a machine that has not run while the player was here, and that shows nothing it holds.
                    if (!known && read.status() == MachineStatus.OFF && read.level() < 0) continue;
                    now.put(at, packed);
                    if (known && told.sent.get(at) == packed) continue;
                    positions.add(at);
                    vitals.add(packed);
                }
            }
        // What is out of reach counts as silent there; coming back, the player is told again.
        int off = SCRATCH.clear().status(MachineStatus.OFF).pack();
        for (var before : told.sent.long2IntEntrySet())
            if (!now.containsKey(before.getLongKey()) && before.getIntValue() != off) {
                positions.add(before.getLongKey());
                vitals.add(off);
            }
        told.sent = now;
        for (int from = 0; from < positions.size(); from += MachineVitalsPacket.MAX_ENTRIES) {
            int to = Math.min(positions.size(), from + MachineVitalsPacket.MAX_ENTRIES);
            PacketDistributor.sendToPlayer(player, new MachineVitalsPacket(positions.subList(from, to).toLongArray(), vitals.subList(from, to).toIntArray()));
        }
    }
}
