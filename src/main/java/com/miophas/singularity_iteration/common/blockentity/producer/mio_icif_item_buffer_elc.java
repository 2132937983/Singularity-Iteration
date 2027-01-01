package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.prefab.inventory.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import com.miophas.singularity_iteration.core.runtime.NeighbourCaps;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.item.IItemBuffer;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.upgrade.IUpgradeAPI;

import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.menu.producer.ItemBufferMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.registry.BlockEntityCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import net.minecraft.util.Mth;

@SuppressWarnings("null")
public class mio_icif_item_buffer_elc extends StatefulBlockEntity implements ItemHandlerContainer, WorldlyContainer, MenuProvider, IItemBuffer, BlockEntityCapabilities.ItemOwner {

    private static final List<Direction> ALL_DIRECTIONS = List.of(Direction.values());

    public static final int SLOT_COUNT = 50;
    public static final int LEFT_CONTENT_SLOTS = 24;
    public static final int RIGHT_CONTENT_SLOTS = 24;
    public static final int UPGRADE_SLOT_1 = 48;
    public static final int UPGRADE_SLOT_2 = 49;

    // Upgrade statistics include the immutable directional projections used by the
    // transfer loops. Rebuild them only when one of the two upgrade slots changes;
    // rebuilding both fromInventory snapshots every tick otherwise allocates on the
    // hot path even when the buffer contents are the only thing changing.
    private MachineUpgradeStats leftUpgradeStats = MachineUpgradeStats.empty();
    private MachineUpgradeStats rightUpgradeStats = MachineUpgradeStats.empty();
    private boolean upgradeStatsDirty = true;

    private final StoredItems itemHandler = new StoredItems(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            // 升级槽(48,49): 仅接受 ItemProducing 适用升级 (对齐IC2 getUpgradableProperties={ItemProducing})
            if (slot == UPGRADE_SLOT_1 || slot == UPGRADE_SLOT_2) {
                return isValidBufferUpgrade(stack);
            }
            return true;
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (slot == UPGRADE_SLOT_1 || slot == UPGRADE_SLOT_2) {
                upgradeStatsDirty = true;
            }
            setChanged();
        }
    };

    /**
     * 物品缓冲机可用的升级类型 (对应IC2 UpgradableProperty.ItemProducing):
     * Overclocker(超频)、Ejector(弹出)、Pulling(抽取)。
     * 不接受: Transformer、Energy_storage、Redstone_inverter、Fluid*。
     */
    private static boolean isValidBufferUpgrade(ItemStack stack) {
        if (stack.isEmpty()) return true;
        IUpgradeAPI.UpgradeType t = MioIcifAPI.instance().getUpgradeAPI().getUpgradeType(stack);
        return t == IUpgradeAPI.UpgradeType.OVERCLOCKER
            || t == IUpgradeAPI.UpgradeType.EJECTOR
            || t == IUpgradeAPI.UpgradeType.IMPORT;
    }

    private static final int[] LEFT_SLOTS = new int[LEFT_CONTENT_SLOTS];
    private static final int[] RIGHT_SLOTS = new int[RIGHT_CONTENT_SLOTS];
    private static final int[] ALL_CONTENT_SLOTS = new int[LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS];
    /** What a side sees: the right half first (its own), then the left half (taken from once the right half is empty). */
    private static final int[] SIDE_ORDER = new int[LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS];
    static {
        for (int i = 0; i < RIGHT_CONTENT_SLOTS; i++) SIDE_ORDER[i] = LEFT_CONTENT_SLOTS + i;
        for (int i = 0; i < LEFT_CONTENT_SLOTS; i++) SIDE_ORDER[RIGHT_CONTENT_SLOTS + i] = i;
    }
    static {
        for (int i = 0; i < LEFT_CONTENT_SLOTS; i++) {
            LEFT_SLOTS[i] = i;
        }
        for (int i = 0; i < RIGHT_CONTENT_SLOTS; i++) {
            RIGHT_SLOTS[i] = LEFT_CONTENT_SLOTS + i;
        }
        for (int i = 0; i < LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS; i++) {
            ALL_CONTENT_SLOTS[i] = i;
        }
    }

    public mio_icif_item_buffer_elc(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.ITEM_BUFFER_ELC.get(), pos, state);
    }

    /** It uses no energy. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.slots", LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS, SpecSheet.Unit.COUNT);
        out.detail("spec.mio_icif.upgrades", SLOT_COUNT - UPGRADE_SLOT_1, SpecSheet.Unit.COUNT);
    }

    private void refreshUpgradeStats() {
        if (!upgradeStatsDirty) return;
        leftUpgradeStats = MachineUpgradeStats.fromInventory(itemHandler, UPGRADE_SLOT_1, 1);
        rightUpgradeStats = MachineUpgradeStats.fromInventory(itemHandler, UPGRADE_SLOT_2, 1);
        upgradeStatsDirty = false;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_item_buffer_elc blockEntity) {
        if (level.isClientSide()) return;

        blockEntity.refreshUpgradeStats();

        // 0.1.11.4: both upgrade slots act on all 48 content slots, as in IC2. Slot 1 used to act on the left 24 slots
        // and slot 2 on the right 24 only, and nothing moves items between the halves: with a pulling upgrade in one
        // slot and an ejector in the other, what was pulled in never came out. Pipe access per face is unchanged.
        int contentSlots = LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS;
        MachineUpgradeStats first = blockEntity.leftUpgradeStats, second = blockEntity.rightUpgradeStats;
        if (first.ejectorCount > 0) blockEntity.bufferEjectItems(first, 0, contentSlots);
        if (second.ejectorCount > 0) blockEntity.bufferEjectItems(second, 0, contentSlots);
        if (first.pullingCount > 0) blockEntity.bufferPullItems(first, 0, contentSlots);
        if (second.pullingCount > 0) blockEntity.bufferPullItems(second, 0, contentSlots);
    }

    /** So many kinds lie on the shelves that one sees. */
    public static final int SHELVES = 4;

    /** Game time of the last item that moved (not saved). */
    private long movedAt = Long.MIN_VALUE / 2;

    private void bufferEjectItems(MachineUpgradeStats stats, int slotStart, int slotCount) {
        int maxPerTick = Math.max(1, stats.ejectorCount);
        List<Direction> dirs = stats.getEjectorDirections();
        Iterable<Direction> targetDirs = !dirs.isEmpty() ? dirs : ALL_DIRECTIONS;
        IItemHandler[] neighbours = neighbours(targetDirs);
        for (int i = 0; i < slotCount; i++) {
            int slot = slotStart + i;
            ItemStack stack = itemHandler.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            for (Direction dir : targetDirs) {
                IItemHandler target = neighbours[dir.ordinal()];
                if (target == null) continue;
                if (ItemMoves.push(this, itemHandler, slot, target, maxPerTick) > 0) {
                    movedAt = level.getGameTime();
                    stack = itemHandler.getStackInSlot(slot);
                    if (stack.isEmpty()) break;
                }
            }
        }
    }

    private void bufferPullItems(MachineUpgradeStats stats, int slotStart, int slotCount) {
        int maxPerTick = Math.max(1, stats.pullingCount);
        List<Direction> dirs = stats.getPullingDirections();
        Iterable<Direction> targetDirs = !dirs.isEmpty() ? dirs : ALL_DIRECTIONS;
        IItemHandler[] neighbours = neighbours(targetDirs);
        for (int i = 0; i < slotCount; i++) {
            int slot = slotStart + i;
            ItemStack current = itemHandler.getStackInSlot(slot);
            if (!current.isEmpty() && current.getCount() >= current.getMaxStackSize()) continue;
            for (Direction dir : targetDirs) {
                IItemHandler source = neighbours[dir.ordinal()];
                if (source == null) continue;
                if (ItemMoves.pull(this, source, itemHandler, slot, maxPerTick) > 0) { movedAt = level.getGameTime(); break; }
                // 0.1.11.384: an empty slot takes anything, so this neighbour has nothing to give this tick
                if (current.isEmpty()) neighbours[dir.ordinal()] = null;
            }
        }
    }

    /** 0.1.11.384: the item handlers at {@code sides}, looked up once a run (it was once a slot and side, up to 288 a tick). */
    private IItemHandler[] neighbours(Iterable<Direction> sides) {
        IItemHandler[] found = new IItemHandler[6];
        for (Direction side : sides)
            if (level.isLoaded(worldPosition.relative(side)))
                found[side.ordinal()] = NeighbourCaps.at(this, Capabilities.ItemHandler.BLOCK, worldPosition.relative(side), side.getOpposite());
        return found;
    }

    public ItemStackHandler getItemHandler() {
        return itemHandler;
    }

    /**
     * 0.1.11.164: the comparator signal of the 48 content slots (the upgrade slots do not count), as a vanilla container
     * gives it: 0 when empty, 1 with anything inside, 15 when every slot holds a full stack. Contents changing call
     * {@link #setChanged}, which updates the comparators next to the block.
     */
    public int getComparatorSignal() {
        float fill = 0;
        boolean any = false;
        for (int slot : ALL_CONTENT_SLOTS) {
            ItemStack stack = itemHandler.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            fill += stack.getCount() / (float) Math.min(itemHandler.getSlotLimit(slot), stack.getMaxStackSize());
            any = true;
        }
        return Mth.floor(fill / ALL_CONTENT_SLOTS.length * 14.0F) + (any ? 1 : 0);
    }

    /** The container is these slots; see {@link ItemHandlerContainer}. */
    @Override
    public IItemHandlerModifiable containerItems() { return itemHandler; }

    // 0.1.11.163: the faces follow IC2 (the right half prefers the four sides, the left half prefers no face):
    //  - top and bottom reach all 48 content slots, in and out;
    //  - a side puts items into the right half only, and takes from the right half, or from the left half once the right half
    //    is empty.
    // Before, the top and bottom reached the left half only and the sides the right half only, so the halves never met:
    // items piped in from a side never came out of the bottom (a hopper under the buffer), nor items from the top out of a side.

    private static boolean isContent(int slot) { return slot >= 0 && slot < LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS; }
    private static boolean isRight(int slot) { return slot >= LEFT_CONTENT_SLOTS && slot < LEFT_CONTENT_SLOTS + RIGHT_CONTENT_SLOTS; }

    private boolean rightHalfEmpty() {
        for (int slot : RIGHT_SLOTS) if (!itemHandler.getStackInSlot(slot).isEmpty()) return false;
        return true;
    }

    /** Whether {@code face} (null: inside access) may put items into {@code slot}. */
    private static boolean mayInsertThrough(int slot, @Nullable Direction face) {
        if (!isContent(slot)) return false;
        return face == null || !isSide(face) || isRight(slot);
    }

    /** Whether {@code face} (null: inside access) may take items out of {@code slot}. */
    private boolean mayExtractThrough(int slot, @Nullable Direction face) {
        if (!isContent(slot)) return false;
        return face == null || !isSide(face) || isRight(slot) || rightHalfEmpty();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side != null && isSide(side) ? SIDE_ORDER : ALL_CONTENT_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
        return mayInsertThrough(slot, direction);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        return mayExtractThrough(slot, direction);
    }

    @Override
    public int getMaxStackSize() {
        return 64;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("items", itemHandler);
        if (s.loading()) upgradeStatsDirty = true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.item_buffer");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ItemBufferMenu(containerId, playerInventory, this);
    }

    public IItemHandler getItemHandlerCapability(@Nullable Direction side) {
        if (side == null) return itemHandler;
        return new BufferSidedItemHandler(side);
    }

    private static boolean isSide(Direction dir) {
        return dir == Direction.NORTH || dir == Direction.SOUTH || dir == Direction.EAST || dir == Direction.WEST;
    }

    /**
     * What one face sees: all 48 content slots (a side lists the right half first), with the IC2 rules of
     * {@link #mayInsertThrough} and {@link #mayExtractThrough}. The upgrade slots are never reachable from outside.
     */
    private class BufferSidedItemHandler implements IItemHandler {
        private final Direction face;
        private final int[] slots;

        BufferSidedItemHandler(Direction face) {
            this.face = face;
            this.slots = isSide(face) ? SIDE_ORDER : ALL_CONTENT_SLOTS;
        }

        private int slot(int index) { return index >= 0 && index < slots.length ? slots[index] : -1; }

        @Override
        public int getSlots() {
            return slots.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int index) {
            int slot = slot(index);
            return slot < 0 ? ItemStack.EMPTY : itemHandler.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int index, @NotNull ItemStack stack, boolean simulate) {
            int slot = slot(index);
            if (!mayInsertThrough(slot, face)) return stack;
            return itemHandler.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int index, int amount, boolean simulate) {
            int slot = slot(index);
            if (!mayExtractThrough(slot, face)) return ItemStack.EMPTY;
            return itemHandler.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int index) {
            int slot = slot(index);
            return slot < 0 ? 0 : itemHandler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int index, @NotNull ItemStack stack) {
            int slot = slot(index);
            return mayInsertThrough(slot, face) && itemHandler.isItemValid(slot, stack);
        }
    }

    /** 0.1.11.448: it works while items move. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(level != null && level.getGameTime() - movedAt <= 20);
        // 0.1.11.457: its shelves are seen from outside, at rest too: the first kinds it holds
        List<ItemStack> shelves = new ArrayList<>(SHELVES);
        int used = 0;
        for (int slot : ALL_CONTENT_SLOTS) {
            ItemStack stack = itemHandler.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            used++;
            if (shelves.size() < SHELVES && shelves.stream().noneMatch(s -> s.is(stack.getItem()))) shelves.add(stack);
        }
        if (used == 0) return;
        out.level((double) used / ALL_CONTENT_SLOTS.length);
        out.cells(shelves);
    }
}
