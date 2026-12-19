package com.miophas.singularity_iteration.common.blockentity.oilrig;

import net.minecraft.world.level.block.entity.BlockEntityType;
import com.miophas.singularity_iteration.common.multiblock.OilRigShape;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_panel;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.machine.IMultiblockStructure;
import com.miophas.singularity_iteration.core.prefab.blockentity.MultiblockEnergyCore;
import com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_manager;
import com.miophas.singularity_iteration.common.menu.oilrig.OilRigPanelMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("null")
/**
 * The core of the two oil rigs: the structure check, the energy of the input modules, the oil of the output modules, the
 * panel and the owner whose claims it asks. A rig gives its {@link Numbers}, its shape and the path of its drill
 * (0.1.11.414: it was two copies of one class).
 */
public abstract class OilRigCoreBlockEntity extends MultiblockEnergyCore implements OilRigPanelMenu.Rig {

    /** What one rig costs and gives; one drilling step every {@code interval} ticks. */
    public record Numbers(long capacity, String tier, long energyPerDrill, long energyPerIdle, int oilPerDrill, int interval) {}

    private final Numbers numbers;
    private final OilRigShape shape;
    private final String name;

    @Nullable
    private IMultiblockStructure multiblockStructure;

    private int tickCounter = 0;
    private boolean needsRevalidation = false;

    /** Blocks drilled in the current column. */
    protected int offsetY = 0;

    protected boolean isRigFinish = false;
    private boolean haveEnergy = false;

    private BlockPos drillCoord = BlockPos.ZERO;
    /** 0.1.11.383: who placed the rig; its drilling asks claims as this player. */
    private MachineActionOwner actionOwner = MachineActionOwner.legacy(OilRigDrilling.LEGACY_ACTOR);

    protected OilRigCoreBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Numbers numbers, OilRigShape shape, String name) {
        super(pos, state, type, numbers.capacity(), 0, 0, MioIcifAPI.instance().getEnergyNetAPI().getCableTier(numbers.tier()));
        this.numbers = numbers;
        this.shape = shape;
        this.name = name;
    }

    /** The next block to drill, or null when the rig has drilled all of its columns. */
    @Nullable
    protected abstract BlockPos nextTarget(BlockPos pos);

    /** The drill reached bedrock or the world floor: go on with the next column. */
    protected abstract void columnDone();

    public static void tick(Level level, BlockPos pos, BlockState state, OilRigCoreBlockEntity rig) {
        if (level.isClientSide()) return;
        if (rig.needsRevalidation) {
            rig.needsRevalidation = false;
            rig.revalidateAfterLoad(level, pos);
        }
        rig.tickCounter++;
        if (rig.tickCounter % 25 == 0) rig.checkStructureComplete(level, pos);
        if (rig.tickCounter % rig.numbers.interval() == 0 && rig.isStructureComplete()) rig.tryOperate(level, pos);
    }

    private void revalidateAfterLoad(Level level, BlockPos pos) {
        mio_icif_multiblock_manager<?> existing = mio_icif_multiblock_manager.getStructureByController(level, pos);
        if (existing == null || !existing.isValid()) form(level, pos);
    }

    private void form(Level level, BlockPos pos) {
        if (new mio_icif_multiblock_manager<>(pos, shape).tryForm(level)) setChanged();
        else onMultiblockBroken();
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
            form(level, pos);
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

        if (totalEnergy >= numbers.energyPerDrill()) {
            int availableSpace = 0;
            for (mio_icif_oil_rig_output_entity output : outputs) {
                availableSpace += output.fill(new FluidStack(mio_icif_fluids.CRUDEOIL.get(), numbers.oilPerDrill()), IFluidHandler.FluidAction.SIMULATE);
            }
            if (availableSpace <= 0) {
                haveEnergy = true;
                updatePanelInfo(level, pos, false);
                return;
            }
            boolean drilled = tryDrill(level, pos);
            if (drilled) {
                int remaining = numbers.oilPerDrill();
                for (mio_icif_oil_rig_output_entity output : outputs) {
                    if (remaining <= 0) break;
                    int amount = output.fill(new FluidStack(mio_icif_fluids.CRUDEOIL.get(), remaining), IFluidHandler.FluidAction.EXECUTE);
                    remaining -= amount;
                }
                consumeEnergyFromInputs(inputs, numbers.energyPerDrill());
            } else {
                consumeEnergyFromInputs(inputs, numbers.energyPerIdle());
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

    /** One drilling step; true when it struck oil. */
    private boolean tryDrill(Level level, BlockPos pos) {
        BlockPos target = nextTarget(pos);
        if (target == null) return false;
        drillCoord = target;
        // Below the world floor (End, void and skyblock worlds have no bedrock) the column is done too. Without this
        // check the rig drilled void air forever and never moved on.
        if (target.getY() < level.getMinBuildHeight()) {
            columnDone();
            return false;
        }
        BlockState state = level.getBlockState(target);
        offsetY++;
        if (state.isAir()) return false;
        if (state.is(Blocks.BEDROCK)) {
            columnDone();
            return false;
        }
        // 0.1.11.383: claims, unbreakable blocks
        return OilRigDrilling.drill(level, target, state, actionOwner) && Math.random() < OilRigDrilling.strikeChance(state);
    }

    /** The module positions of this rig relative to its core. */
    public int[][] modules() { return shape.modules(); }

    private <T extends BlockEntity> List<T> findModules(Level level, BlockPos pos, Class<T> clazz) {
        List<T> result = new ArrayList<>();
        for (int[] offset : modules()) {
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

    @Override
    public BlockPos getDrillCoordinate() {
        return drillCoord;
    }

    @Override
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
        return Component.translatable(name);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new OilRigPanelMenu(containerId, playerInventory, this);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        offsetY = s.io("offsetY", offsetY);
        isRigFinish = s.io("isRigFinish", isRigFinish);
        haveEnergy = s.io("haveEnergy", haveEnergy);
        s.off(StateIO.PLACE, OilRigDrilling.OWNER_KEY);   // the next placer answers for it
        if (s.loading()) {
            CompoundTag tag = s.tag();
            actionOwner = MachineActionOwner.load(tag, OilRigDrilling.OWNER_KEY, OilRigDrilling.LEGACY_ACTOR);
            if (isStructureComplete()) {
                needsRevalidation = true;
            }
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.put(OilRigDrilling.OWNER_KEY, actionOwner.save());
        }
    }

}
