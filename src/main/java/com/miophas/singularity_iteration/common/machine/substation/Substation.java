// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.substation;

import com.miophas.singularity_iteration.common.block.ConnectedFaces;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * 0.1.11.477: the cabinets that stand side by side, found by a walk over their joining faces in loaded chunks and kept until one of
 * them comes, goes or turns. What they do with their energy says {@link HubRule}.
 */
public final class Substation {
    /** A wall of more cabinets works as several stations. */
    public static final int MOST = 32;

    private final List<SubstationBlockEntity> cabinets;
    private boolean valid = true;
    private long turnedAt = Long.MIN_VALUE;
    private double fill;

    private Substation(List<SubstationBlockEntity> cabinets) { this.cabinets = cabinets; }

    /** From above to below, then from north west to south east: a cabinet keeps its number while the station is the same. */
    public List<SubstationBlockEntity> cabinets() { return cabinets; }
    public boolean valid() { return valid; }
    void invalidate() { valid = false; }
    /** How full the bus is: 1 when it holds what the lines need now, more after a large flow ended. */
    public double fill() { return fill; }
    int number() { return System.identityHashCode(this) & Integer.MAX_VALUE; }

    /** The station of {@code start}; every cabinet found is told. */
    static Substation build(ServerLevel level, SubstationBlockEntity start) {
        var found = new ArrayList<SubstationBlockEntity>();
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<SubstationBlockEntity>();
        seen.add(start.getBlockPos());
        queue.add(start);
        while (!queue.isEmpty() && found.size() < MOST) {
            var at = queue.poll();
            found.add(at);
            for (Direction side : Direction.values()) {
                BlockPos next = at.getBlockPos().relative(side);
                if (seen.contains(next) || !level.isLoaded(next) || !SubstationBlock.joins(at.getBlockState(), side, level.getBlockState(next))) continue;
                if (!(level.getBlockEntity(next) instanceof SubstationBlockEntity other) || other.isRemoved() || other.taken()) continue;
                seen.add(next);
                queue.add(other);
            }
        }
        found.sort(Comparator.comparingInt((SubstationBlockEntity c) -> -c.getBlockPos().getY())
            .thenComparingInt(c -> c.getBlockPos().getZ()).thenComparingInt(c -> c.getBlockPos().getX()));
        var station = new Substation(List.copyOf(found));
        for (var cabinet : found) {
            cabinet.join(station);
            // a cabinet that was turned has other neighbours on its bus: its frame shows it
            var state = cabinet.getBlockState();
            var linked = ConnectedFaces.of(state, level, cabinet.getBlockPos());
            if (linked != state) level.setBlock(cabinet.getBlockPos(), linked, 2);
        }
        return station;
    }

    /** One tick, by the first cabinet that asks for it. */
    void turn(ServerLevel level) {
        long now = level.getGameTime();
        if (turnedAt == now) return;
        turnedAt = now;
        for (var cabinet : cabinets) if (cabinet.isRemoved()) { valid = false; return; }
        for (var cabinet : cabinets) cabinet.look(level, now);
        fill = HubRule.turn(cabinets, now);
        for (var cabinet : cabinets) cabinet.turned();
    }

    /** EU on the bus, and what it holds when full. */
    public double stored() {
        double sum = 0;
        for (var cabinet : cabinets) sum += cabinet.stored().toDouble();
        return sum;
    }
}
