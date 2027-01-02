// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.block.GateBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.plan.Net;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): which gear wall and which roof belongs to which Armory, for the running server ({@link Net} has the rules). Put down is connected: the nearest Armory of the same owner within
 * {@link Net#REACH} blocks. Nothing searches the world for it: the blocks say when they come, sleep and go.
 */
public final class House {
    private House() { }

    private static Net net = new Net();
    private static long last;
    private static final Map<GlobalPos, Long> NUMBERS = ServerState.map();
    private static final Map<Long, BlockPos> PLACES = ServerState.map();
    private static final Map<ResourceKey<Level>, Integer> WORLDS = ServerState.map();

    static { ServerState.onStop(() -> { net = new Net(); last = 0; }); }

    private static GlobalPos at(BlockEntity be) { return GlobalPos.of(be.getLevel().dimension(), be.getBlockPos()); }

    /** It is there, and it is {@code owner}'s. Nobody's: it waits until it is somebody's. */
    public static void here(BlockEntity be, @Nullable UUID owner, Net.Kind kind) {
        if (!(be.getLevel() instanceof ServerLevel)) return;
        if (owner == null) { gone(be); return; }
        BlockPos p = be.getBlockPos();
        long id = NUMBERS.computeIfAbsent(at(be), k -> ++last);
        PLACES.put(id, p);
        net.put(new Net.Node(id, owner.getMostSignificantBits() ^ owner.getLeastSignificantBits(), kind, WORLDS.computeIfAbsent(be.getLevel().dimension(), k -> WORLDS.size()), p.getX(), p.getY(), p.getZ()));
        net.wake(id, true);
    }

    /** Its chunk is unloaded: it is still there. */
    public static void sleeps(BlockEntity be) {
        Long id = be.getLevel() instanceof ServerLevel ? NUMBERS.get(at(be)) : null;
        if (id != null) net.wake(id, false);
    }

    /** It was taken away, or it is nobody's any more. */
    public static void gone(BlockEntity be) {
        Long id = be.getLevel() instanceof ServerLevel ? NUMBERS.remove(at(be)) : null;
        if (id == null) return;
        net.remove(id);
        PLACES.remove(id);
    }

    /** The Armory that {@code be} belongs to, when it is awake; null: it stands alone. */
    @Nullable
    public static mio_icif_armory armory(BlockEntity be) {
        Long id = be.getLevel() instanceof ServerLevel ? NUMBERS.get(at(be)) : null;
        long hub = id == null ? 0 : net.hub(id);
        return hub != 0 && net.awake(hub) && be.getLevel().isLoaded(PLACES.get(hub)) && be.getLevel().getBlockEntity(PLACES.get(hub)) instanceof mio_icif_armory a ? a : null;
    }

    /** The other gear walls of the Armory that {@code wall} belongs to. */
    public static List<GearWallBlockEntity> beside(GearWallBlockEntity wall) {
        mio_icif_armory a = armory(wall);
        return a == null ? List.of() : walls(a).stream().filter(w -> w != wall).toList();
    }

    /** Something leaves the base or comes home along this line: the roofs of {@code armory} that are in its way open for so many ticks at least. */
    public static void opens(mio_icif_armory armory, Vec3 from, Vec3 to, int ticks) {
        for (BlockEntity be : around(armory)) if (be instanceof GateBlockEntity g) g.expects(from, to, ticks);
    }

    /** The gear walls of {@code armory} that are awake. */
    public static List<GearWallBlockEntity> walls(mio_icif_armory armory) {
        List<GearWallBlockEntity> out = new ArrayList<>();
        for (BlockEntity be : around(armory)) if (be instanceof GearWallBlockEntity w) out.add(w);
        return out;
    }

    /** 0.1.11.485: a gear wall of {@code armory} is not loaded: what is not found may hang there. */
    public static boolean sleeping(mio_icif_armory armory) {
        Long id = armory.getLevel() instanceof ServerLevel ? NUMBERS.get(at(armory)) : null;
        if (id != null) for (long m : net.members(id)) if (!net.awake(m) && net.kind(m) == Net.Kind.RACK) return true;
        return false;
    }

    private static List<BlockEntity> around(mio_icif_armory armory) {
        Long id = armory.getLevel() instanceof ServerLevel ? NUMBERS.get(at(armory)) : null;
        if (id == null) return List.of();
        List<BlockEntity> out = new ArrayList<>();
        for (long m : net.members(id)) if (net.awake(m) && armory.getLevel().isLoaded(PLACES.get(m)) && armory.getLevel().getBlockEntity(PLACES.get(m)) instanceof BlockEntity be) out.add(be);
        return out;
    }
}
