// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.lattice.ILatticeSubject;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: asks a block what it says ({@link LatticeRegistry}), for one player who looks at it, and does what he chose. Whether he may look is asked before ({@link LatticeAccess}). Server
 * thread only. A probe that fails costs its own words and a line in the log, never the machine or the connection.
 */
public final class LatticeReader {
    private LatticeReader() { }

    private static final Set<Class<?>> FAILED = new HashSet<>();
    static { ServerState.onStop(FAILED::clear); }

    /** Null: there is nothing that the lattice can read. */
    public static @Nullable LatticeReading read(ServerPlayer viewer, BlockPos at, boolean deep) {
        BlockEntity be = block(viewer.serverLevel(), at);
        return be == null ? null : write(viewer, be, deep).done(be.getBlockState().getBlock().getName(), LatticeRegistry.category(be), deep && LatticeAccess.mayChange(viewer, be));
    }

    /** The block there, when the lattice can read it. */
    public static @Nullable BlockEntity block(ServerLevel level, BlockPos at) {
        BlockEntity be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
        return be == null || be.isRemoved() || !LatticeRegistry.knows(be) ? null : be;
    }

    private static ReportWriter write(ServerPlayer viewer, BlockEntity be, boolean deep) {
        var report = new ReportWriter(be.getBlockPos(), deep);
        for (var probe : LatticeRegistry.probes(be)) ask(probe.getClass(), be, () -> probe.read(be, report, viewer));
        if (be instanceof ILatticeSubject subject) ask(be.getClass(), be, () -> subject.readLattice(report, viewer));
        return report;
    }

    private static void ask(Class<?> who, BlockEntity be, Runnable read) {
        try {
            read.run();
        } catch (RuntimeException | LinkageError e) {      // an addon made for another version of its own library is no reason to stop the server
            if (FAILED.add(who)) Singularity_Iteration.LOGGER.error("The lattice cannot read {} at {} with {}", be.getClass().getSimpleName(), be.getBlockPos(), who.getSimpleName(), e);
        }
    }

    /** Does what the player chose, when the block still offers it to him. What to tell him; empty: nothing. */
    public static Component act(ServerPlayer player, BlockPos at, String id) {
        BlockEntity be = block(player.serverLevel(), at);
        if (be == null || !LatticeAccess.mayRead(player, be) || !LatticeAccess.mayChange(player, be)) return Component.translatable("lattice.mio_icif.act.cannot");
        var run = write(player, be, true).run(id);
        if (run == null) return Component.translatable("lattice.mio_icif.act.gone");
        var said = new Component[] {Component.empty()};
        ask(be.getClass(), be, () -> said[0] = run.get());
        return said[0] == null ? Component.empty() : said[0];
    }
}
