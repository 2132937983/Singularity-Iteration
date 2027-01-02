package example.sicore;

import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.api.energy.facility.PortMode;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.facility.FacilityPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The same account seen as a battery: takes what is spare through five faces and gives through its front when generators are not enough. */
public final class StationStoragePort extends FacilityPortBlockEntity {
    static final long PACKET = 8_192;

    public StationStoragePort(BlockPos pos, BlockState state) {
        super(StationExample.STORAGE_PORT_ENTITY.get(), pos, state, PortMode.BOTH, CableTier.IV, new EnergyPacketPolicy(PACKET, 16, true), 16 * PACKET);
    }
}
