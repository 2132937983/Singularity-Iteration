package com.miophas.singularity_iteration.common.blockentity.kuentity;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.runtime.energy.KineticOutput;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.item.ILatheItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.machine.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.menu.producer.LatheMenu;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.api.energy.IEnergyStorageAccess;
import com.miophas.singularity_iteration.core.api.machine.IMachineUpgradeStats;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.machine.IWorkCompleteCallback;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import java.util.Collections;
import java.util.List;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * Lathe block entity, aligned with IC2 TileEntityLathe (2.2.828 experimental).
 * <ul>
 *   <li>3 slots: tool (0), workpiece (1), output (2). Automation inserts tools and workpieces from any
 *       side and extracts only the output (IC2 InvSlotConsumableClass / InvSlotOutput).</li>
 *   <li>KU buffer of 5000. Every tick: the lathe is active while the buffer is above 250, the buffer
 *       loses 1% (integer part, rounded), then the lathe requests KU from the first adjacent kinetic
 *       source that offers any. Sources that push KU into neighbours fill the buffer too.</li>
 *   <li>A cut (GUI button, position 0-4) needs 500 KU and a tool harder than the workpiece. It thins
 *       the position by 1 (never below 1), gives the workpiece's by-product with its chance, costs the
 *       tool 1 durability (the tool is destroyed at its maximum) and 500 KU.</li>
 * </ul>
 * 0.1.11.460: the three KU figures are half of IC2's, because a motor makes half the KU of an EU: a cut costs the EU it cost.
 */
@SuppressWarnings("null")
public class mio_icif_lathe extends StatefulBlockEntity implements MenuProvider, ItemHandlerContainer, IProducerBlock, BlockEntityCapabilities.ItemOwner, BlockEntityCapabilities.KineticOwner {

    private static final SlotLayout LAYOUT = SlotLayout.builder()
        .tool()
        .input(1)
        .output(1)
        .build();

    // Slots, in builder order: TOOL=0, INPUT=1, OUTPUT=2
    public static final int TOTAL_SLOTS = 3;
    public static final int TOOL_SLOT = 0;
    public static final int LATHE_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;

    public static final int MAX_KU_BUFFER = 5000;
    public static final int KU_COST_PER_OPERATION = 500;
    public static final int ACTIVE_THRESHOLD = 250;
    public static final int POSITION_COUNT = 5;

    protected MachineItemHandler itemHandler;

    /** Automation view: inserts into the tool and workpiece slots, extracts only from the output. */
    private final IItemHandler automationHandler = new IItemHandler() {
        @Override public int getSlots() { return itemHandler.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return itemHandler.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == OUTPUT_SLOT ? stack : itemHandler.insertItem(slot, stack, simulate);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == OUTPUT_SLOT ? itemHandler.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return itemHandler.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot != OUTPUT_SLOT && itemHandler.isItemValid(slot, stack);
        }
    };

    /** Receive-only KU input on every side, for kinetic sources that push into their neighbours. */
    private final IMioIcifCapabilities.IKineticStorage kineticInput = new IMioIcifCapabilities.IKineticStorage() {
        @Override public long getKineticStored() { return kUBuffer; }
        @Override public long getMaxKineticStored() { return MAX_KU_BUFFER; }
        @Override public long receiveKinetic(long maxReceive, boolean simulate) {
            long accepted = Math.min(Math.max(0, maxReceive), MAX_KU_BUFFER - kUBuffer);
            if (accepted <= 0) return 0;
            if (!simulate) {
                kUBuffer += (int) accepted;
                TickMarks.saved(mio_icif_lathe.this);
            }
            return accepted;
        }
        @Override public long extractKinetic(long maxExtract, boolean simulate) { return 0; }
        @Override public boolean canExtractKinetic() { return false; }
        @Override public boolean canReceiveKinetic() { return true; }
        @Override public int getRPM() { return 0; }
        @Override public boolean isOverspeed() { return false; }
        @Override public long getKineticLossPerTick() { return 0; }
        @Override public long getMaxReceive() { return MAX_KU_BUFFER; }
        @Override public long getMaxExtract() { return 0; }
    };

    public int kUBuffer = 0;

    protected boolean active = false;

    public mio_icif_lathe(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.LATHE_ENTITY_TYPE.get(), pos, state);
        this.itemHandler = new MachineItemHandler(LAYOUT) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        this.itemHandler.setValidator((slot, stack, slotType) -> mio_icif_lathe.this.isItemValidForSlot(slot, stack));
    }

    /** IC2 updateEntityServer: active state, 1% decay, then the KU request. */
    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_lathe blockEntity) {
        if (level.isClientSide()) return;

        boolean shouldBeActive = blockEntity.kUBuffer > ACTIVE_THRESHOLD;
        if (blockEntity.active != shouldBeActive) {
            blockEntity.active = shouldBeActive;
            blockEntity.updateBlockState();
        }

        // IC2: (int)(kUBuffer - (kUBuffer / 100) + 0.5F), integer division (no decay below 100 KU)
        blockEntity.kUBuffer = (int) (blockEntity.kUBuffer - (blockEntity.kUBuffer / 100) + 0.5F);

        blockEntity.requestKU();

        // 0.1.10.10 (D1): save mark only (setChanged() every tick also updated the six neighbours)
        TickMarks.saved(blockEntity);
    }

    /**
     * IC2 getKU: asks the adjacent sides in order and takes KU from the first source that offers any,
     * at most what the source offers this tick and what the buffer has room for.
     */
    private void requestKU() {
        if (level == null) return;
        for (Direction dir : Direction.values()) {
            IMioIcifCapabilities.IKineticStorage source = kineticNeighbour(dir);
            if (source == null || !source.canExtractKinetic()) continue;
            long bandwidth = Math.min(source.getMaxExtract(), source.extractKinetic(MAX_KU_BUFFER, true));
            if (bandwidth <= 0) continue;
            long diff = Math.min(bandwidth, MAX_KU_BUFFER - kUBuffer);
            if (diff > 0) {
                kUBuffer += (int) Math.max(0, Math.min(diff, source.extractKinetic(diff, false)));
            }
            break;
        }
    }

    @Nullable
    private IMioIcifCapabilities.IKineticStorage kineticNeighbour(Direction dir) {
        return KineticOutput.neighbour(this, dir);
    }

    /**
     * IC2 process: cuts the workpiece at {@code position} (0-4). Sent by the GUI buttons.
     * @return true if the cut was made
     */
    public boolean process(int position) {
        if (position < 0 || position >= POSITION_COUNT) return false;
        if (!canWork(false)) return false;

        ItemStack latheStack = itemHandler.getStackInSlot(LATHE_SLOT);
        ItemStack toolStack = itemHandler.getStackInSlot(TOOL_SLOT);
        ILatheItem l = (ILatheItem) latheStack.getItem();
        ILatheItem.ILatheTool t = (ILatheItem.ILatheTool) toolStack.getItem();

        if (!canAddOutput(l.getOutputItem(latheStack, position))) return false;
        int[] currentState = l.getCurrentState(latheStack);
        if (currentState[position] <= 1) return false;
        l.setState(latheStack, position, currentState[position] - 1);
        if (level != null && level.random.nextFloat() < l.getOutputChance(latheStack, position)) {
            addOutput(l.getOutputItem(latheStack, position));
        }
        t.setCustomDamage(toolStack, t.getCustomDamage(toolStack) + 1);
        if (t.getCustomDamage(toolStack) >= t.getMaxCustomDamage(toolStack)) {
            itemHandler.setStackInSlot(TOOL_SLOT, ItemStack.EMPTY);
        }
        kUBuffer -= KU_COST_PER_OPERATION;

        setChanged();
        return true;
    }

    /**
     * IC2 canWork: a lathe tool and a workpiece are present, the tool is harder than the workpiece,
     * and (unless {@code power}) the buffer holds the KU of one cut.
     */
    public boolean canWork(boolean power) {
        ItemStack toolStack = itemHandler.getStackInSlot(TOOL_SLOT);
        ItemStack latheStack = itemHandler.getStackInSlot(LATHE_SLOT);

        if (toolStack.isEmpty() || !(toolStack.getItem() instanceof ILatheItem.ILatheTool t)) return false;
        if (latheStack.isEmpty() || !(latheStack.getItem() instanceof ILatheItem l)) return false;
        if (kUBuffer < KU_COST_PER_OPERATION && !power) return false;

        return t.getHardness(toolStack) > l.getHardness(latheStack);
    }

    /** IC2 InvSlotOutput.canAdd: the whole stack fits into the output slot. */
    private boolean canAddOutput(ItemStack stack) {
        if (stack.isEmpty()) return true;
        ItemStack current = itemHandler.getStackInSlot(OUTPUT_SLOT);
        int limit = Math.min(stack.getMaxStackSize(), itemHandler.getSlotLimit(OUTPUT_SLOT));
        if (current.isEmpty()) return stack.getCount() <= limit;
        return ItemStack.isSameItemSameComponents(current, stack) && current.getCount() + stack.getCount() <= limit;
    }

    private void addOutput(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack current = itemHandler.getStackInSlot(OUTPUT_SLOT);
        itemHandler.setStackInSlot(OUTPUT_SLOT,
            current.isEmpty() ? stack.copy() : current.copyWithCount(current.getCount() + stack.getCount()));
    }

    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return switch (slot) {
            case TOOL_SLOT -> stack.getItem() instanceof ILatheItem.ILatheTool;
            case LATHE_SLOT -> stack.getItem() instanceof ILatheItem;
            default -> false;
        };
    }

    protected void updateBlockState() {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (state.hasProperty(StandardMachineBlock.LIT)) {
            level.setBlock(worldPosition, state.setValue(
                StandardMachineBlock.LIT, active), 3);
        }
    }

    // ========== Capabilities ==========

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        return automationHandler;
    }

    public IMioIcifCapabilities.IKineticStorage getKineticStorageCapability(@Nullable Direction side) {
        return kineticInput;
    }

    public MachineItemHandler getItemHandler() {
        return itemHandler;
    }

    public boolean isActive() { return active; }

    public int getKUBuffer() { return kUBuffer; }

    public int getMaxKUBuffer() { return MAX_KU_BUFFER; }

    // ==================== Container (spilled on removal, carried by the wrench) ====================

    /** The container is these slots; see {@link ItemHandlerContainer}. */
    @Override
    public IItemHandlerModifiable containerItems() { return itemHandler; }

    // ==================== IProducerBlock API ====================

    @Override
    public void forceStartWork() {
        this.active = true;
    }

    @Override
    public void forceStopWork() {
        this.active = false;
    }

    @Override
    public IMachineUpgradeStats getUpgradeStats() {
        return MachineUpgradeStats.empty();
    }

    @Override
    public int getUpgradeSlotStart() {
        return -1;
    }

    @Override
    public int getUpgradeSlotCount() {
        return 0;
    }

    @Override
    public List<ItemStack> getUpgrades() {
        return Collections.emptyList();
    }

    @Override
    public int getProgress() {
        return 0;
    }

    @Override
    public int getMaxProgress() {
        return 1;
    }

    @Override
    public int getBaseMaxProgress() {
        return 1;
    }

    @Override
    public long getEnergyPerTick() {
        return 0;
    }

    @Override
    public ISlotLayout getSlotLayout() {
        return LAYOUT;
    }

    @Override
    public int getContainerSize() {
        return itemHandler.getSlots();
    }

    @Override
    public IEnergyStorageAccess getEnergyStorage() {
        return null;
    }

    @Override
    public IWorkCompleteCallback getWorkCompleteCallback() {
        return null;
    }

    @Override
    public boolean isWorking() {
        return active;
    }

    @Override
    public long getEffectiveEnergyPerTick() {
        return 0;
    }

    @Override
    public long getTotalProcessed() {
        return 0;
    }

    // ========== NBT ==========

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("items", itemHandler);
        kUBuffer = Math.clamp(s.io("kUBuffer", kUBuffer), 0, MAX_KU_BUFFER);   // an older save may hold twice as much
        active = s.io("active", active);
    }

    // ========== Menu ==========

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.lathe");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new LatheMenu(id, playerInventory, this);
    }

    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.kinetic_per_operation", KU_COST_PER_OPERATION, SpecSheet.Unit.KU);
        out.main("spec.mio_icif.kinetic_buffer", MAX_KU_BUFFER, SpecSheet.Unit.KU);
    }

    /** 0.1.11.446: what keeps the buttons from cutting (the checks of {@link #process}). */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        ItemStack tool = itemHandler.getStackInSlot(TOOL_SLOT), piece = itemHandler.getStackInSlot(LATHE_SLOT);
        if (tool.isEmpty()) out.add(MachineProblem.of(Cause.NO_PART).about(Explain.about("lathe_tool")).at(TOOL_SLOT));
        if (piece.isEmpty()) out.add(MachineProblem.of(Cause.NO_INPUT).about(Explain.about("workpiece")).at(LATHE_SLOT));
        if (tool.getItem() instanceof ILatheItem.ILatheTool t && piece.getItem() instanceof ILatheItem l) {
            if (!canWork(true)) {
                out.add(Explain.item(Cause.WEAK_PART, itemHandler, TOOL_SLOT).amount(t.getHardness(tool), l.getHardness(piece) + 1, Unit.NONE));
            } else {
                int[] left = l.getCurrentState(piece);
                boolean thick = false, room = false;
                for (int i = 0; i < POSITION_COUNT; i++) if (left[i] > 1) {
                    thick = true;
                    room |= canAddOutput(l.getOutputItem(piece, i));
                }
                if (!thick) {
                    out.add(Explain.item(Cause.DONE, itemHandler, LATHE_SLOT));
                    return;
                }
                if (!room) out.add(Explain.outputFull(itemHandler, OUTPUT_SLOT));
            }
        }
        if (kUBuffer < KU_COST_PER_OPERATION) {
            boolean source = false;
            for (Direction side : Direction.values()) source |= kineticNeighbour(side) != null;
            MachineProblem weak = MachineProblem.of(Cause.NO_KINETIC).amount(kUBuffer, KU_COST_PER_OPERATION, Unit.KU);
            out.add(source ? weak : weak.about(Explain.about("no_kinetic_beside")));
        }
    }

    /** 0.1.11.456: what is seen in its window. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.work(itemHandler.getStackInSlot(LATHE_SLOT), ItemStack.EMPTY, 0, 0, true);
    }
}
