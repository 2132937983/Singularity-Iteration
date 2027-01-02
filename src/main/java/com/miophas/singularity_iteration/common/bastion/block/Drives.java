// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** 0.1.11.488 (BASTION IV): the drives that are loaded, for the running server. Nobody searches the world for them, and they search it only when a block of a base beside them changed. */
public final class Drives {
    private Drives() { }

    /** Blocks within which a block has to do with an opening: as wide as one may be, and the room beside it. */
    static final int REACH = Opening.WIDEST + Opening.DEEPEST + 1;

    private static final Map<ResourceKey<Level>, Map<BlockPos, DriveBlockEntity>> ALL = ServerState.map();

    static void here(DriveBlockEntity e) { if (e.getLevel() != null && !e.getLevel().isClientSide) ALL.computeIfAbsent(e.getLevel().dimension(), k -> new HashMap<>()).put(e.getBlockPos(), e); }

    static void gone(DriveBlockEntity e) { if (e.getLevel() != null && !e.getLevel().isClientSide && ALL.get(e.getLevel().dimension()) instanceof Map<BlockPos, DriveBlockEntity> m) m.remove(e.getBlockPos(), e); }

    static List<DriveBlockEntity> near(Level level, BlockPos pos, int reach, int up) {
        List<DriveBlockEntity> out = new ArrayList<>();
        Map<BlockPos, DriveBlockEntity> all = ALL.get(level.dimension());
        if (all != null) for (Map.Entry<BlockPos, DriveBlockEntity> e : all.entrySet()) {
            BlockPos p = e.getKey();
            if (Math.abs(p.getX() - pos.getX()) <= reach && Math.abs(p.getZ() - pos.getZ()) <= reach && Math.abs(p.getY() - pos.getY()) <= up) out.add(e.getValue());
        }
        return out;
    }

    /** 0.1.11.491: all of it is there, not only asked for. */
    static boolean loaded(Level level, int x0, int z0, int x1, int z1) {
        for (int x = x0 >> 4; x <= x1 >> 4; x++) for (int z = z0 >> 4; z <= z1 >> 4; z++) if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }

    /** A block of a base came or went: those near it look again at what they open. */
    public static void changed(Level level, BlockPos pos) { if (!level.isClientSide && ALL.containsKey(level.dimension())) for (DriveBlockEntity e : near(level, pos, REACH, REACH)) e.ask(); }

    /** The drive that works the opening of which this block is a part; null: none does. */
    @Nullable
    public static DriveBlockEntity of(Level level, BlockPos pos) {
        Map<BlockPos, DriveBlockEntity> all = ALL.get(level.dimension());
        if (all != null) for (DriveBlockEntity e : all.values()) if (e.leads() && e.opening().holds(pos.getX(), pos.getY(), pos.getZ())) return e;
        return null;
    }
}
