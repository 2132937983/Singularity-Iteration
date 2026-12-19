package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_oil_rig_validator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The Oil Rig: 45 columns, nine directions at five growing distances, then it is done. */
public class mio_icif_oil_rig_core_entity extends OilRigCoreBlockEntity {
    public static final Numbers NUMBERS = new Numbers(50_000L, "hv", 1_000L, 500L, 100, 45);
    private static final int COLUMNS = 45;
    private static final int[][] DIRECTIONS = {
        {0, 0}, {1, 0}, {-1, 0},
        {0, 1}, {0, -1}, {1, 1},
        {1, -1}, {-1, 1}, {-1, -1}
    };

    private int offsetFlag = 0;

    public mio_icif_oil_rig_core_entity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.OIL_RIG_CORE.get(), pos, state, NUMBERS, new mio_icif_oil_rig_validator(), "container.mio_icif.oil_rig_core");
    }

    @Nullable
    @Override
    protected BlockPos nextTarget(BlockPos pos) {
        if (offsetFlag >= COLUMNS) {
            isRigFinish = true;
            return null;
        }
        int column = Math.max(0, offsetFlag);                 // a damaged save can hold a negative cursor
        int[] direction = DIRECTIONS[column % 9];
        int distance = column / 9 + 1;
        return pos.offset(direction[0] * distance, -2 - offsetY, direction[1] * distance);
    }

    @Override
    protected void columnDone() {
        offsetY = 0;
        offsetFlag++;
    }

    /** For recipe viewers: the crude oil per strike. */
    public static List<MachineConversion> conversions() {
        return List.of(OilRigDrilling.conversion(mio_icif_blocks.OIL_RIG_CORE.get(), NUMBERS));
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        offsetFlag = s.io("offsetFlag", offsetFlag);
    }
}
