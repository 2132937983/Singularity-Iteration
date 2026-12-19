package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_dimension_oil_rig_validator;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The Dimension Oil Rig: twice the oil and twice as often; its columns go round the first one in a square spiral, without end. */
public class mio_icif_dimension_oil_rig_core_entity extends OilRigCoreBlockEntity {
    public static final Numbers NUMBERS = new Numbers(200_000L, "ev", 2_000L, 1_000L, 200, 20);

    private int offsetX = 0;
    private int offsetZ = 0;
    private int offsetMode = 0;
    private int offsetValue = 1;
    private int offsetMoveTimes = 0;
    private boolean offsetFlag = false;
    private boolean offsetUseTwice = false;
    private boolean isFirstRun = true;

    public mio_icif_dimension_oil_rig_core_entity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.DIMENSION_OIL_RIG_CORE.get(), pos, state, NUMBERS, new mio_icif_dimension_oil_rig_validator(),
            "container.mio_icif.dimension_oil_rig_core");
    }

    @Override
    protected BlockPos nextTarget(BlockPos pos) {
        if (offsetFlag) {
            offsetY = 0;
            switch (offsetMode) {
                case 0 -> offsetZ -= 1;
                case 1 -> offsetX -= 1;
                case 2 -> offsetZ += 1;
                case 3 -> offsetX += 1;
                default -> { }
            }
            offsetFlag = false;
        }
        return pos.offset(-offsetX, -2 - offsetY, -offsetZ);
    }

    @Override
    protected void columnDone() {
        if (isFirstRun) {
            isFirstRun = false;
        } else if (offsetMoveTimes + 1 < offsetValue) {
            offsetMoveTimes++;
        } else {
            offsetMoveTimes = 0;
            offsetMode = (offsetMode + 1) % 4;
            if (offsetUseTwice) offsetValue++;
            offsetUseTwice = !offsetUseTwice;
        }
        offsetFlag = true;
    }

    /** For recipe viewers: the Oil Rig's drilling, twice the oil and twice as often. */
    public static List<MachineConversion> conversions() {
        return List.of(OilRigDrilling.conversion(mio_icif_blocks.DIMENSION_OIL_RIG_CORE.get(), NUMBERS));
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        offsetX = s.io("offsetX", offsetX);
        offsetZ = s.io("offsetZ", offsetZ);
        offsetMode = s.io("offsetMode", offsetMode);
        offsetValue = s.io("offsetValue", offsetValue);
        offsetMoveTimes = s.io("offsetMoveTimes", offsetMoveTimes);
        offsetFlag = s.io("offsetFlag", offsetFlag);
        offsetUseTwice = s.io("offsetUseTwice", offsetUseTwice);
        isFirstRun = s.io("isFirstRun", isFirstRun);
    }
}
