package example.sicore;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.facility.FacilityPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A strong source: 64 packets of 32,768 EU a tick, 2,097,152 EU/t. The network takes it for a generator that follows the load: it
 * is used after the sun and the wind and before the batteries.
 */
public final class StationOutput extends FacilityPortBlockEntity implements IGridDispatch {
    static final long PACKET = 32_768;

    public StationOutput(BlockPos pos, BlockState state) {
        super(StationExample.OUTPUT_ENTITY.get(), pos, state, PortMode.OUT, CableTier.LuV, new EnergyPacketPolicy(PACKET, 64, true), 0);
    }
    @Override public DispatchClass dispatchClass() { return DispatchClass.DISPATCHABLE; }
}
