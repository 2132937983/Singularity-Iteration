package com.miophas.singularity_iteration.common.multiblock;

import com.miophas.singularity_iteration.common.block.oilrig.OilRigPartBlock;
import net.minecraft.world.level.block.Block;

/**
 * Shape check for the Oil Rig multiblock.
 *
 * <p>The Oil Rig has 22 blocks in a 3x6x3 box: the core, 10 modules and
 * 11 frame blocks. The box covers X and Z offsets -1 to +1 and Y offsets 0 to +5.
 *
 * <p>Layout per layer. X goes to the right. Z goes down (north is at the top).
 * {@code C} is the core at {@code (0, 0, 0)}. {@code M} is a module position.
 * {@code F} is a frame position. The validator does not check the positions marked {@code .}.
 * <pre>
 *   Y = 3 to 5    Y = 1 and 2   Y = 0
 *   . . .         . F .         M M M
 *   . F .         F M F         M C M
 *   . . .         . F .         M M M
 * </pre>
 * <p>The shape has no facing.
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
 * {@code mio_icif_oil_rig_core_entity} forms it from its tick.
 */
public class mio_icif_oil_rig_validator extends OilRigShape {
    /**
     * Module positions relative to the core: the 8 blocks around the core at Y = 0,
     * then the 2 blocks above the core at Y = +1 and Y = +2.
     */
    private static final int[][] MODULE_OFFSETS = {
        {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
        {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
        {0, 1, 0}, {0, 2, 0}
    };

    /**
     * Frame positions relative to the core: a column at Y = +3 to +5 above the
     * core, then 4 legs of 2 blocks at Y = +1 and +2 on the 4 sides of the module column.
     */
    private static final int[][] SCAFFOLD_OFFSETS = {
        {0, 3, 0}, {0, 4, 0}, {0, 5, 0},
        {1, 1, 0}, {1, 2, 0}, {-1, 1, 0}, {-1, 2, 0},
        {0, 1, 1}, {0, 2, 1}, {0, 1, -1}, {0, 2, -1}
    };

    public mio_icif_oil_rig_validator() { super("OilRig", "Oil Rig Core", MODULE_OFFSETS, SCAFFOLD_OFFSETS); }

    @Override
    protected boolean isCore(Block block) {
        return block instanceof OilRigPartBlock part && part.part().isCore();   // a Dimension Oil Rig core forms this shape too
    }
}
