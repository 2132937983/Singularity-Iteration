package com.miophas.singularity_iteration.common.multiblock;

import com.miophas.singularity_iteration.common.block.oilrig.OilRigPartBlock;
import com.miophas.singularity_iteration.common.blockentity.oilrig.OilRigCoreBlockEntity;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_base;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_panel;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_titanium_drill_frame;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyPart;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Set;


/**
 * What the two oil rigs check in the same way: a core, modules (at least one input and one output) and titanium frames at
 * fixed offsets. A rig gives the positions and the cores it takes (0.1.11.414: it was two copies of one class).
 */
public abstract class OilRigShape implements mio_icif_multiblock_validator {
    private final int[][] modules, frames;
    private final String name, coreName;

    protected OilRigShape(String name, String coreName, int[][] modules, int[][] frames) {
        this.name = name;
        this.coreName = coreName;
        this.modules = modules;
        this.frames = frames;
    }

    protected abstract boolean isCore(Block block);

    /** The module positions relative to the core. */
    public int[][] modules() { return modules; }

    /**
     * Fails at the first position that does not hold the correct block type; the count rules run only after all
     * positions are correct. It does not check that the chunks are loaded.
     */
    @Override
    public mio_icif_multiblock_validation_result validate(Level level, BlockPos controllerPos) {
        BlockState controllerState = level.getBlockState(controllerPos);
        Block controllerBlock = controllerState.getBlock();

        if (!isCore(controllerBlock)) return mio_icif_multiblock_validation_result.failure("Center must be " + coreName);

        Set<BlockPos> structureBlocks = new HashSet<>();
        structureBlocks.add(controllerPos);

        int inputCount = 0;
        int outputCount = 0;
        int panelCount = 0;
        int baseCount = 0;

        for (int[] offset : modules) {
            BlockPos modulePos = controllerPos.offset(offset[0], offset[1], offset[2]);
            BlockState moduleState = level.getBlockState(modulePos);
            Block moduleBlock = moduleState.getBlock();
            OilRigPartBlock.Part part = moduleBlock instanceof OilRigPartBlock block ? block.part() : null;

            if (part == OilRigPartBlock.Part.INPUT) {
                inputCount++;
                structureBlocks.add(modulePos);
            } else if (part == OilRigPartBlock.Part.OUTPUT) {
                outputCount++;
                structureBlocks.add(modulePos);
            } else if (moduleBlock instanceof mio_icif_block_oil_rig_panel) {
                panelCount++;
                structureBlocks.add(modulePos);
            } else if (moduleBlock instanceof mio_icif_block_oil_rig_base) {
                baseCount++;
                structureBlocks.add(modulePos);
            } else {
                return mio_icif_multiblock_validation_result.failure(
                        "Missing module at offset [" + offset[0] + "," + offset[1] + "," + offset[2] + "]",
                        modulePos, Explain.about("oil_rig_module"));
            }
        }

        for (int[] offset : frames) {
            BlockPos scaffoldPos = controllerPos.offset(offset[0], offset[1], offset[2]);
            BlockState scaffoldState = level.getBlockState(scaffoldPos);
            if (!(scaffoldState.getBlock() instanceof mio_icif_block_titanium_drill_frame)) {
                return mio_icif_multiblock_validation_result.failure(
                        "Missing titanium frame at offset [" + offset[0] + "," + offset[1] + "," + offset[2] + "]",
                        scaffoldPos, mio_icif_blocks.TITANIUM_DRILL_FRAME.get().getName());
            }
            structureBlocks.add(scaffoldPos);
        }

        if (inputCount < 1) {
            return mio_icif_multiblock_validation_result.failure("At least 1 input module required",
                null, Component.translatable("structure.mio_icif.oil_rig.input"));
        }
        if (outputCount < 1) {
            return mio_icif_multiblock_validation_result.failure("At least 1 output module required",
                null, Component.translatable("structure.mio_icif.oil_rig.output"));
        }

        return mio_icif_multiblock_validation_result.builder()
                .setValid(true)
                .addBlocks(structureBlocks)
                .setStructureData("inputCount", inputCount)
                .setStructureData("outputCount", outputCount)
                .setStructureData("panelCount", panelCount)
                .setStructureData("baseCount", baseCount)
                .build();
    }

    /**
     * Connects the core block entity and the module block entities to the structure.
     *
     * <p>The frame blocks have no block entity. This method does not touch them.
     */
    @Override
    public void onStructureFormed(Level level, BlockPos controllerPos, mio_icif_multiblock_manager<?> manager) {
        BlockEntity be = level.getBlockEntity(controllerPos);
        if (be instanceof OilRigCoreBlockEntity core) core.onMultiblockFormed(manager);

        for (int[] offset : modules) {
            BlockPos partPos = controllerPos.offset(offset[0], offset[1], offset[2]);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof MultiblockEnergyPart part) {
                part.setCorePosition(controllerPos);
                part.setStructureCompleted(true);
            }
        }
    }

    /**
     * Resets the core block entity and detaches each module that is still present.
     */
    @Override
    public void onStructureBroken(Level level, BlockPos controllerPos, mio_icif_multiblock_manager<?> manager) {
        BlockEntity be = level.getBlockEntity(controllerPos);
        if (be instanceof OilRigCoreBlockEntity core) core.onMultiblockBroken();

        for (int[] offset : modules) {
            BlockPos partPos = controllerPos.offset(offset[0], offset[1], offset[2]);
            BlockEntity partBe = level.getBlockEntity(partPos);
            if (partBe instanceof MultiblockEnergyPart part) {
                part.detachFromCore();
            }
        }
    }

    @Override
    public String getStructureName() {
        return name;
    }
}
