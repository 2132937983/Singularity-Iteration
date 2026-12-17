package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.blockentity.MachineConversion;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_panel;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.machine.IMultiblockStructure;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_oil_rig_validator;
import com.miophas.singularity_iteration.common.menu.oilrig.OilRigPanelMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("null")
public class mio_icif_oil_rig_core_entity extends MultiblockEnergyCore {

    private static final long DEFAULT_CAPACITY = 50000L;
    private static final ICableTier TIER = MioIcifAPI.instance().getEnergyNetAPI().getCableTier("hv");

    public static final long ENERGY_PER_DRILL = 1000L;
    public static final long ENERGY_PER_IDLE = 500L;
    public static final int OIL_PER_DRILL = 100;
    public static final int DRILL_INTERVAL = 45;
    public static final double ORE_STRIKE_CHANCE = 0.8, OBSIDIAN_STRIKE_CHANCE = 0.95,
        LOOSE_STRIKE_CHANCE = 0.1, OTHER_STRIKE_CHANCE = 0.2;

    @Nullable
    private IMultiblockStructure multiblockStructure;

    private int tickCounter = 0;
    private boolean needsRevalidation = false;

    private int offsetY = 0;
    private int offsetFlag = 0;
    private boolean isRigFinish = false;
    private boolean haveEnergy = false;

    private BlockPos drillCoord = BlockPos.ZERO;
    /** 0.1.11.383: who placed the rig; its drilling asks claims as this player. */
    private MachineActionOwner actionOwner = MachineActionOwner.legacy(OilRigDrilling.LEGACY_ACTOR);

    public mio_icif_oil_rig_core_entity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.OIL_RIG_CORE.get(), DEFAULT_CAPACITY, 0, 0, TIER);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_oil_rig_core_entity blockEntity) {
        if (level.isClientSide()) return;

        if (blockEntity.needsRevalidation) {
            blockEntity.needsRevalidation = false;
            blockEntity.revalidateAfterLoad(level, pos);
        }

        blockEntity.tickCounter++;
        if (blockEntity.tickCounter % 25 == 0) {
            blockEntity.checkStructureComplete(level, pos);
        }

        if (blockEntity.tickCounter % DRILL_INTERVAL == 0 && blockEntity.isStructureComplete()) {
            blockEntity.tryOperate(level, pos);
        }
    }

    private void revalidateAfterLoad(Level level, BlockPos pos) {
        mio_icif_multiblock_manager<?> existing =
            mio_icif_multiblock_manager.getStructureByController(level, pos);
        if (existing != null && existing.isValid()) {
            return;
        }

        mio_icif_oil_rig_validator validator = new mio_icif_oil_rig_validator();
        mio_icif_multiblock_manager<mio_icif_oil_rig_validator> manager =
            new mio_icif_multiblock_manager<>(pos, validator);
        if (manager.tryForm(level)) {
            setChanged();
        } else {
            onMultiblockBroken();
        }
    }

    private void checkStructureComplete(Level level, BlockPos pos) {
        mio_icif_multiblock_manager<?> manager =
            mio_icif_multiblock_manager.getStructureByController(level, pos);
        if (manager != null) {
            // 0.1.11.3: every fourth check (100 ticks) is the full one. The quick check only sees air at the core and
            // its face neighbours, so a formed rig kept drilling after its drill frames were broken until a reload.
            boolean full = tickCounter % 100 == 0;
            if (!(full ? manager.validateStructureFullIfLoaded(level) : manager.validateStructure(level))) {
                onMultiblockBroken();
            }
        } else {
            mio_icif_oil_rig_validator validator = new mio_icif_oil_rig_validator();
            mio_icif_multiblock_manager<mio_icif_oil_rig_validator> newManager =
                new mio_icif_multiblock_manager<>(pos, validator);
            if (newManager.tryForm(level)) {
                setChanged();
            } else {
                onMultiblockBroken();
            }
        }
    }

    private void tryOperate(Level level, BlockPos pos) {
        List<mio_icif_oil_rig_input_entity> inputs = findModules(level, pos, mio_icif_oil_rig_input_entity.class);
        List<mio_icif_oil_rig_output_entity> outputs = findModules(level, pos, mio_icif_oil_rig_output_entity.class);

        if (inputs.isEmpty() || outputs.isEmpty()) {
            setStructureComplete(false);
            updatePanelInfo(level, pos, false);
            return;
        }

        long totalEnergy = 0;
        for (mio_icif_oil_rig_input_entity input : inputs) {
            totalEnergy += input.getStoredEnergy();
        }

        if (totalEnergy >= ENERGY_PER_DRILL) {
            int availableSpace = 0;
            for (mio_icif_oil_rig_output_entity output : outputs) {
                availableSpace += output.fill(new FluidStack(mio_icif_fluids.CRUDEOIL.get(), OIL_PER_DRILL), IFluidHandler.FluidAction.SIMULATE);
            }
            if (availableSpace <= 0) {
                haveEnergy = true;
                updatePanelInfo(level, pos, false);
                return;
            }
            boolean drilled = tryDrill(level, pos);
            if (drilled) {
                int remaining = OIL_PER_DRILL;
                for (mio_icif_oil_rig_output_entity output : outputs) {
                    if (remaining <= 0) break;
                    int amount = output.fill(new FluidStack(mio_icif_fluids.CRUDEOIL.get(), remaining), IFluidHandler.FluidAction.EXECUTE);
                    remaining -= amount;
                }
                consumeEnergyFromInputs(inputs, ENERGY_PER_DRILL);
            } else {
                consumeEnergyFromInputs(inputs, ENERGY_PER_IDLE);
            }
            updatePanelInfo(level, pos, true);
            haveEnergy = true;
        } else {
            haveEnergy = false;
            updatePanelInfo(level, pos, false);
        }
    }

    private void consumeEnergyFromInputs(List<mio_icif_oil_rig_input_entity> inputs, long amount) {
        long remaining = amount;
        for (mio_icif_oil_rig_input_entity input : inputs) {
            if (remaining <= 0) break;
            long consumed = input.consumeEnergy(remaining, false);
            remaining -= consumed;
        }
    }

    private boolean tryDrill(Level level, BlockPos pos) {
        if (offsetFlag >= 45) {
            isRigFinish = true;
            return false;
        }

        int[] offsets = getOffsetCoord(offsetFlag);
        int ox = offsets[0];
        int oz = offsets[1];

        BlockPos targetPos = pos.offset(ox, -2 - offsetY, oz);
        drillCoord = targetPos;
        // Below the world floor (End, void and skyblock worlds have no bedrock): the column is
        // done. Without this check the cursor never moved and the rig drilled void air forever.
        if (targetPos.getY() < level.getMinBuildHeight()) {
            offsetY = 0;
            offsetFlag++;
            return false;
        }

        BlockState targetState = level.getBlockState(targetPos);
        if (!targetState.isAir()) {
            offsetY++;
            if (targetState.is(Blocks.BEDROCK)) {
                offsetY = 0;
                offsetFlag++;
                return false;
            }

            if (!OilRigDrilling.drill(level, targetPos, targetState, actionOwner)) return false;   // 0.1.11.383: claims, unbreakable blocks

            return Math.random() < strikeChance(targetState);
        }
        offsetY++;
        return false;
    }

    private int[] getOffsetCoord(int flag) {
        flag = Math.max(0, flag);                 // a damaged save can hold a negative cursor
        int scale = flag / 9 + 1;
        int idx = flag % 9;
        int[][] base = {
            {0, 0}, {1, 0}, {-1, 0},
            {0, 1}, {0, -1}, {1, 1},
            {1, -1}, {-1, 1}, {-1, -1}
        };
        return new int[]{base[idx][0] * scale, base[idx][1] * scale};
    }

    /**
     * The chance that drilling {@code state} strikes oil (dense rock and ore often, loose ground rarely).
     * Ore is the {@code c:ores} tag: the old name test ("ore" anywhere in the description id) also took
     * blocks like the rig's own core and other "core" or "more" blocks for ore.
     */
    public static double strikeChance(BlockState state) {
        if (state.is(Tags.Blocks.ORES) || state.is(Blocks.LAVA)) return ORE_STRIKE_CHANCE;
        if (state.is(Blocks.OBSIDIAN)) return OBSIDIAN_STRIKE_CHANCE;
        if (state.is(Blocks.GRAVEL) || state.is(Blocks.SAND)) return LOOSE_STRIKE_CHANCE;
        return OTHER_STRIKE_CHANCE;
    }

    /** For recipe viewers: {@link #OIL_PER_DRILL} mB of crude oil per strike. */
    public static List<MachineConversion> conversions() {
        return List.of(drilling(mio_icif_blocks.OIL_RIG_CORE.get(), OIL_PER_DRILL, DRILL_INTERVAL, ENERGY_PER_DRILL, ENERGY_PER_IDLE));
    }

    /** A rig drilling one block every {@code interval} ticks; shared with the Dimension Oil Rig. */
    public static MachineConversion drilling(ItemLike rig, int oil, int interval, long energy, long idleEnergy) {
        return MachineConversion.of(rig).fluidOut(mio_icif_fluids.CRUDEOIL.get(), oil).time(interval)
            .note("conversion.mio_icif.oil_rig.interval", MachineConversion.seconds(interval))
            .note("conversion.mio_icif.oil_rig.energy", energy, idleEnergy)
            .note("conversion.mio_icif.oil_rig.chance.dense", MachineConversion.percent(ORE_STRIKE_CHANCE), MachineConversion.percent(OBSIDIAN_STRIKE_CHANCE))
            .note("conversion.mio_icif.oil_rig.chance.loose", MachineConversion.percent(LOOSE_STRIKE_CHANCE), MachineConversion.percent(OTHER_STRIKE_CHANCE))
            .build();
    }

    private <T extends BlockEntity> List<T> findModules(Level level, BlockPos pos, Class<T> clazz) {
        List<T> result = new ArrayList<>();
        int[][] offsets = {
            {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
            {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
            {0, 1, 0}, {0, 2, 0}
        };
        for (int[] offset : offsets) {
            BlockPos checkPos = pos.offset(offset[0], offset[1], offset[2]);
            BlockEntity be = level.getBlockEntity(checkPos);
            if (clazz.isInstance(be)) {
                result.add(clazz.cast(be));
            }
        }
        return result;
    }

    private void updatePanelInfo(Level level, BlockPos pos, boolean isWorking) {
        List<mio_icif_oil_rig_panel_entity> panels = findModules(level, pos, mio_icif_oil_rig_panel_entity.class);
        for (mio_icif_oil_rig_panel_entity panel : panels) {
            panel.updateInfo(drillCoord, getCoreState());
            BlockPos panelPos = panel.getBlockPos();
            BlockState panelState = level.getBlockState(panelPos);
            if (panelState.hasProperty(mio_icif_block_oil_rig_panel.LIT)) {
                boolean currentLit = panelState.getValue(mio_icif_block_oil_rig_panel.LIT);
                if (currentLit != isWorking) {
                    level.setBlock(panelPos, panelState.setValue(mio_icif_block_oil_rig_panel.LIT, isWorking), 3);
                }
            }
        }
    }

    public void setActionOwnerFromPlacer(@Nullable LivingEntity placer) {
        actionOwner = MachineActionOwner.fromPlacer(placer);
        setChanged();
    }

    public BlockPos getDrillCoordinate() {
        return drillCoord;
    }

    public int getCoreState() {
        if (!isStructureComplete()) return 1;
        if (!haveEnergy) return -1;
        if (isRigFinish) return 2;
        return 3;
    }

    @Override
    public void onMultiblockFormed(IMultiblockStructure structure) {
        this.multiblockStructure = structure;
        this.setStructureComplete(true);
        if (level != null && !level.isClientSide()) {
            updatePanelInfo(level, worldPosition, false);
        }
        setChanged();
    }

    @Override
    public void onMultiblockBroken() {
        this.multiblockStructure = null;
        this.setStructureComplete(false);
        if (level != null && !level.isClientSide()) {
            updatePanelInfo(level, worldPosition, false);
        }
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.oil_rig_core");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new OilRigPanelMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("offsetY", offsetY);
        tag.putInt("offsetFlag", offsetFlag);
        tag.putBoolean("isRigFinish", isRigFinish);
        tag.putBoolean("haveEnergy", haveEnergy);
        tag.put(OilRigDrilling.OWNER_KEY, actionOwner.save());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("offsetY")) offsetY = tag.getInt("offsetY");
        if (tag.contains("offsetFlag")) offsetFlag = tag.getInt("offsetFlag");
        if (tag.contains("isRigFinish")) isRigFinish = tag.getBoolean("isRigFinish");
        if (tag.contains("haveEnergy")) haveEnergy = tag.getBoolean("haveEnergy");
        actionOwner = MachineActionOwner.load(tag, OilRigDrilling.OWNER_KEY, OilRigDrilling.LEGACY_ACTOR);
        if (isStructureComplete()) {
            needsRevalidation = true;
        }
    }
}