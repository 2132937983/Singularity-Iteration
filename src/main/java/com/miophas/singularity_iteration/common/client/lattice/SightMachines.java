// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: the blocks round the eye that the lattice knows by name ({@link LatticeRegistry}), from what the client has anyway: no question goes to the server for them. Looked for once a
 * second; whether the eye reaches them is found out a few at a time, because a machine behind a wall is not told of.
 */
final class SightMachines {
    /** At most so many, the nearest first. */
    private static final int MOST = 512;
    /** Lines of sight that are tried in one tick. */
    private static final int RAYS = 16;

    static final class Machine {
        final BlockPos at;
        final BlockEntity block;
        final LatticeCategory category;
        /** Null: it has none, or it is out. */
        @Nullable MachineStatus lamp;
        /** Nothing is between it and the eye. */
        boolean seen;
        /** Blocks from the eye, at the last search. */
        double away;

        private Machine(BlockEntity block) {
            this.at = block.getBlockPos();
            this.block = block;
            this.category = LatticeRegistry.category(block);
        }

        boolean stands() { return lamp == MachineStatus.NO_POWER || lamp == MachineStatus.BLOCKED; }
    }

    private final Map<BlockPos, Machine> known = new HashMap<>();
    private List<Machine> all = List.of();
    private int next;

    /** The nearest first. */
    List<Machine> all() { return all; }
    @Nullable Machine at(@Nullable BlockPos at) { return at == null ? null : known.get(at); }

    void clear() {
        known.clear();
        all = List.of();
        next = 0;
    }

    void search(Minecraft mc, double range) {
        Vec3 eye = mc.player.getEyePosition();
        List<Machine> found = new ArrayList<>();
        int x0 = Mth.floor(eye.x - range) >> 4, x1 = Mth.floor(eye.x + range) >> 4, z0 = Mth.floor(eye.z - range) >> 4, z1 = Mth.floor(eye.z + range) >> 4;
        for (int cx = x0; cx <= x1; cx++) for (int cz = z0; cz <= z1; cz++) {
            if (!mc.level.hasChunk(cx, cz)) continue;
            for (BlockEntity be : mc.level.getChunk(cx, cz).getBlockEntities().values()) {
                double away = be.getBlockPos().getCenter().distanceTo(eye);
                if (away > range || be.isRemoved() || !LatticeRegistry.knows(be)) continue;
                Machine m = known.get(be.getBlockPos());
                if (m == null || m.block != be) m = new Machine(be);
                m.away = away;
                m.lamp = LatticeRegistry.lamp(be);
                found.add(m);
            }
        }
        found.sort(Comparator.comparingDouble(m -> m.away));
        if (found.size() > MOST) found.subList(MOST, found.size()).clear();
        known.clear();
        for (Machine m : found) known.put(m.at, m);
        all = found;
    }

    /** The next few lines of sight; {@code first}: of all of them, up to the nearest hundred. */
    void look(Minecraft mc, boolean first) {
        int n = Math.min(all.size(), first ? 96 : RAYS);
        for (int i = 0; i < n; i++) {
            Machine m = all.get((first ? i : next++) % all.size());
            m.seen = sees(mc, m.at);
        }
        if (next >= all.size()) next = 0;
    }

    static boolean sees(Minecraft mc, BlockPos at) {
        var hit = mc.level.clip(new ClipContext(mc.player.getEyePosition(), at.getCenter(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(at);
    }
}
