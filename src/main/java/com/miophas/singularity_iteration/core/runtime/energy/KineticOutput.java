// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/** Loaded-neighbor KU access; callers own a shared source budget across faces. */
public final class KineticOutput {
    private KineticOutput() { }
    /** @deprecated since 0.1.11.274: always true, the legacy implementation it switched to is gone. */
    @Deprecated(since = "0.1.11.274", forRemoval = true)
    public static boolean enabled() { return true; }
    public static IMioIcifCapabilities.IKineticStorage front(BlockEntity owner) {
        return owner.getBlockState().hasProperty(BlockStateProperties.FACING)
            ? at(owner, owner.getBlockState().getValue(BlockStateProperties.FACING)) : null;
    }
    public static IMioIcifCapabilities.IKineticStorage at(BlockEntity owner, Direction side) {
        if (!(owner.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread() || owner.isRemoved()) return null;
        var pos = owner.getBlockPos().relative(side);
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        var target = NeighbourCaps.get(owner, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, side);
        if (target != null) return target;
        var tile = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
        return tile instanceof IMioIcifCapabilities.IKineticStorage storage ? storage : null;
    }
    /** The KU storage beside {@code owner}; a block that declares none may still have an older interface. Loads no chunk. */
    public static IMioIcifCapabilities.@Nullable IKineticStorage neighbour(BlockEntity owner, Direction side) {
        var declared = NeighbourCaps.get(owner, IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, side);
        var at = owner.getBlockPos().relative(side);
        if (declared != null || owner.getLevel() == null || !owner.getLevel().isLoaded(at)) return declared;
        return MioIcifAPI.instance().getCapabilities().adaptKineticStorage(owner.getLevel().getBlockEntity(at));
    }
    public static long room(IMioIcifCapabilities.IKineticStorage target, int sourceRPM) {
        if (target == null || !target.canReceiveKinetic() || sourceRPM <= target.getRPM()) return 0;
        return Math.max(0, Math.max(0, target.getMaxKineticStored()) - Math.max(0, target.getKineticStored()));
    }
    public static long offer(IMioIcifCapabilities.IKineticStorage target, long available, int sourceRPM) {
        long wanted = Math.min(Math.max(0, available), room(target, sourceRPM));
        if (wanted == 0) return 0;
        long accepted = target.receiveKinetic(wanted, false);
        if (accepted < 0 || accepted > wanted) throw new IllegalStateException("Kinetic receiver violated its accepted-amount contract");
        if (accepted > 0 && target instanceof BlockEntity tile) ContainerToTank.markUnsaved(tile);
        return accepted;
    }
}
