package com.miophas.singularity_iteration.common.multiblock;

import com.miophas.singularity_iteration.common.block.oilrig.OilRigPartBlock;
import net.minecraft.world.level.block.Block;

/**
 * Shape check for the Dimension Oil Rig multiblock.
 *
 * <p>The Dimension Oil Rig has 51 blocks in a 7x8x7 box: the core, 26 modules and
 * 24 frame blocks. The box covers X and Z offsets -3 to +3 and Y offsets -1 to +6.
 * It contains the full Oil Rig shape and adds blocks to it.
 *
 * <p>Layout per layer. X goes to the right. Z goes down (north is at the top).
 * {@code C} is the core at {@code (0, 0, 0)}. {@code M} is a module position.
 * {@code F} is a frame position. The validator does not check the positions marked {@code .}.
 * Each sketch shows X and Z from -3 to +3.
 * <pre>
 *   Y = 6           Y = 5           Y = 3 and 4
 *   . . . . . . .   . . . . . . .   . . . . . . .
 *   . . . . . . .   . . . . . . .   . . . . . . .
 *   . . . . . . .   . . . F . . .   . . . . . . .
 *   . . . F . . .   . . F F F . .   . . . F . . .
 *   . . . . . . .   . . . F . . .   . . . . . . .
 *   . . . . . . .   . . . . . . .   . . . . . . .
 *   . . . . . . .   . . . . . . .   . . . . . . .
 *
 *   Y = 2           Y = 1           Y = 0           Y = -1
 *   . . . . . . .   . . . . . . .   . . . F . . .   . . . . . . .
 *   . . . . . . .   . . . F . . .   . . . . . . .   . M M M M M .
 *   . . . F . . .   . . . F . . .   . . M M M . .   . M . . . M .
 *   . . F M F . .   . F F M F F .   F . M C M . F   . M . . . M .
 *   . . . F . . .   . . . F . . .   . . M M M . .   . M . . . M .
 *   . . . . . . .   . . . F . . .   . . . . . . .   . M M M M M .
 *   . . . . . . .   . . . . . . .   . . . F . . .   . . . . . . .
 * </pre>
 * <p>At Y = -1 the 16 modules form the edge of a 5x5 square. The shape has no facing.
 *
 * <p>Module types. Each module position accepts each module type:
 * <ul>
 *   <li>{@code OilRigPartBlock}: energy input module. At least 1 is necessary.</li>
 *   <li>{@code OilRigPartBlock}: output module for the drill product.
 *       At least 1 is necessary.</li>
 *   <li>{@code mio_icif_block_oil_rig_panel}: panel module. No count rule.</li>
 *   <li>{@code mio_icif_block_oil_rig_base}: base module. No count rule.</li>
 * </ul>
 * <p>Each frame position must hold a {@code mio_icif_block_titanium_drill_frame}.
 *
 * <p>Structure data keys: {@code "inputCount"}, {@code "outputCount"},
 * {@code "panelCount"} and {@code "baseCount"} (all {@code Integer}).
 *
 * <p>This structure is not in the {@code MultiblockControllers} registry.
 * {@code mio_icif_dimension_oil_rig_core_entity} forms it from its tick.
 */
public class mio_icif_dimension_oil_rig_validator extends OilRigShape {
    /**
     * Module positions relative to the core.
     * <ul>
     *   <li>Row 1 and 2: the 8 blocks around the core at Y = 0, as in the Oil Rig.</li>
     *   <li>Row 3: the 2 blocks above the core at Y = +1 and Y = +2, as in the Oil Rig.</li>
     *   <li>Rows 4 to 7: the 16 edge blocks of a 5x5 square at Y = -1.
     *       The center 3x3 of that layer is not checked.</li>
     * </ul>
     */
    private static final int[][] MODULE_OFFSETS = {
        {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
        {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
        {0, 1, 0}, {0, 2, 0},
        {2, -1, 2}, {2, -1, 1}, {2, -1, 0}, {2, -1, -1}, {2, -1, -2},
        {-2, -1, 2}, {-2, -1, 1}, {-2, -1, 0}, {-2, -1, -1}, {-2, -1, -2},
        {1, -1, 2}, {0, -1, 2}, {-1, -1, 2},
        {1, -1, -2}, {0, -1, -2}, {-1, -1, -2}
    };

    /**
     * Frame positions relative to the core.
     * <ul>
     *   <li>Row 1: a column at Y = +3 to +6 above the core.</li>
     *   <li>Row 2: a cross of 4 blocks around the column at Y = +5.</li>
     *   <li>Row 3: 4 blocks at Y = 0, 3 blocks out from the core on each axis.</li>
     *   <li>Row 4: 4 blocks at Y = +1, 2 blocks out from the core on each axis.</li>
     *   <li>Rows 5 and 6: 4 legs of 2 blocks at Y = +1 and +2 on the 4 sides of the
     *       module column, as in the Oil Rig.</li>
     * </ul>
     */
    private static final int[][] SCAFFOLD_OFFSETS = {
        {0, 3, 0}, {0, 4, 0}, {0, 5, 0}, {0, 6, 0},
        {1, 5, 0}, {-1, 5, 0}, {0, 5, 1}, {0, 5, -1},
        {3, 0, 0}, {-3, 0, 0}, {0, 0, 3}, {0, 0, -3},
        {2, 1, 0}, {-2, 1, 0}, {0, 1, 2}, {0, 1, -2},
        {1, 1, 0}, {1, 2, 0}, {-1, 1, 0}, {-1, 2, 0},
        {0, 1, 1}, {0, 2, 1}, {0, 1, -1}, {0, 2, -1}
    };

    public mio_icif_dimension_oil_rig_validator() { super("DimensionOilRig", "Dimension Oil Rig Core", MODULE_OFFSETS, SCAFFOLD_OFFSETS); }

    @Override
    protected boolean isCore(Block block) {
        return block instanceof OilRigPartBlock part && part.part() == OilRigPartBlock.Part.DIMENSION_CORE;
    }
}
