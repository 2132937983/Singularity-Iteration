package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_dimension_oil_rig_validator;
import com.miophas.singularity_iteration.common.multiblock.mio_icif_multiblock_validation_result;
import java.util.Arrays;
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
    /** Why the last {@link #form} failed: the wrong block, for the windows. */
    @Nullable
    private mio_icif_multiblock_validation_result lastFailure;

    /** Blocks drilled in the current column. */
    protected int offsetY = 0;

    protected boolean isRigFinish = false;
    private boolean haveEnergy = false;
    /** Not saved: the next step finds it out again. */
    private boolean tanksFull;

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
        var manager = new mio_icif_multiblock_manager<>(pos, shape);
        if (manager.tryForm(level)) setChanged();
        else onMultiblockBroken();
        lastFailure = manager.lastFailure();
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

        if (isRigFinish) {   // 0.1.11.446: a finished rig pays nothing and its panel goes out
            tanksFull = false;
            updatePanelInfo(level, pos, false);
            return;
        }
        inputs.removeIf(mio_icif_oil_rig_input_entity::isRemotelyDisabled);

        long totalEnergy = 0;
        for (mio_icif_oil_rig_input_entity input : inputs) {
            totalEnergy += input.getStoredEnergy();
        }

        if (totalEnergy >= numbers.energyPerDrill()) {
            int availableSpace = 0;
            for (mio_icif_oil_rig_output_entity output : outputs) {
                availableSpace += output.fill(new FluidStack(mio_icif_fluids.CRUDEOIL.get(), numbers.oilPerDrill()), IFluidHandler.FluidAction.SIMULATE);
            }
            tanksFull = availableSpace <= 0;
            if (tanksFull) {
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

    // ------------------------------------------------------------------ 0.1.11.446: what is wrong

    @Override
    protected void explainStructure(List<MachineProblem> out) { out.add(StructureCheck.of(lastFailure)); }

    /** One operation drills one block; the input modules pay for it. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.per_operation", numbers.energyPerDrill(), SpecSheet.Unit.EU);
        out.main("spec.mio_icif.time", numbers.interval(), SpecSheet.Unit.TICKS);
        out.main("spec.mio_icif.oil_per_strike", numbers.oilPerDrill(), SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.per_miss", numbers.energyPerIdle(), SpecSheet.Unit.EU);
        out.words("spec.mio_icif.strike_chance", Component.literal(Quantity.finePercent(OilRigDrilling.LOOSE_STRIKE_CHANCE, 0) + "–"
            + Quantity.finePercent(OilRigDrilling.OBSIDIAN_STRIKE_CHANCE, 0)), false);
    }

    /** The input modules are the load, not the core. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.without("setting.mio_icif.priority");
    }

    /** The conditions of {@link #tryOperate}, in its order. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (level == null || !isStructureComplete()) return;
        if (isRigFinish) {
            out.add(MachineProblem.of(Cause.DONE).about(Explain.about("oil_rig_area")));
            return;
        }
        long energy = 0, oil = 0, room = 0;
        FluidStack strike = new FluidStack(mio_icif_fluids.CRUDEOIL.get(), numbers.oilPerDrill());
        boolean full = true;
        for (int[] offset : modules()) {
            BlockPos at = worldPosition.offset(offset[0], offset[1], offset[2]);
            if (!level.isLoaded(at)) continue;
            BlockEntity module = level.getBlockEntity(at);
            if (module instanceof mio_icif_oil_rig_input_entity input) energy += input.isRemotelyDisabled() ? 0 : input.getStoredEnergy();
            else if (module instanceof mio_icif_oil_rig_output_entity output) {
                oil += output.getFluidAmount();
                room += output.getFluidCapacity();
                if (output.fill(strike, IFluidHandler.FluidAction.SIMULATE) > 0) full = false;
            }
        }
        if (energy < numbers.energyPerDrill()) out.add(MachineProblem.of(Cause.NO_POWER).amount(energy, numbers.energyPerDrill(), Unit.EU));
        if (full) out.add(MachineProblem.of(Cause.TANK_FULL).about(strike.getHoverName()).amount(oil, room, Unit.MILLIBUCKETS));
        if (!actionOwner.canAct()) out.add(MachineProblem.of(Cause.PERMISSION).about(Explain.about("unknown_placer")));
    }

    /** All module positions of both rigs relative to the core (those of the Oil Rig are a part of the other's). */
    private static final int[][] ALL_MODULES = new mio_icif_dimension_oil_rig_validator().modules();

    /** The core, formed or not, that has a module position at {@code module}; the modules themselves do not know their core. */
    @Nullable
    private static OilRigCoreBlockEntity coreOf(Level level, BlockPos module) {
        for (int[] offset : ALL_MODULES) {
            BlockPos at = module.offset(-offset[0], -offset[1], -offset[2]);
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof OilRigCoreBlockEntity core
                    && Arrays.stream(core.modules()).anyMatch(o -> Arrays.equals(o, offset))) return core;
        }
        return null;
    }

    /** Adds what the core of {@code module} says, or that there is no core. */
    static void explainModule(BlockEntity module, List<MachineProblem> out) {
        OilRigCoreBlockEntity core = module.getLevel() == null ? null : coreOf(module.getLevel(), module.getBlockPos());
        if (core == null) out.add(StructureCheck.of("no_core"));
        else StructureCheck.repeat(core, out);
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
        if (isRigFinish) return 2;
        if (!haveEnergy) return -1;
        return tanksFull ? 4 : 3;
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
