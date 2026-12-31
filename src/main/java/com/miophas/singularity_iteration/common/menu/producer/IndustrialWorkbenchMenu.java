package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.event.CraftingSounds;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/**
 * The industrial workbench: the crafting grid, 18 slots that refill it, and the hammer's and the cutter's corners. The grid
 * and the result are the workbench's own, so two players at one workbench see the same.
 */
public class IndustrialWorkbenchMenu extends MachineMenu<mio_icif_industrial_workbench> {
    /** The slots of this menu (JEI and EMI ask for them): the result, the grid, the 18 slots. */
    public static final int MENU_SLOT_OUTPUT = 0, MENU_SLOT_GRID_START = 1, MENU_SLOT_GRID_END = 9, MENU_SLOT_BUFFER_START = 10, MENU_SLOT_BUFFER_END = 27;
    public static final int PLAYER_INVENTORY_START = 34, TOTAL_SLOTS = 70;
    /** The slots of the workbench. */
    private static final int GRID = 9, BUFFER_END = 27, HAMMER = 27, CUTTER = 30, SLOTS = 33;

    private final CraftingContainer grid = new Grid();
    private final ResultContainer result;

    public IndustrialWorkbenchMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public IndustrialWorkbenchMenu(int id, Inventory inventory, @Nullable mio_icif_industrial_workbench machine) {
        super(mio_icif_menus.INDUSTRIAL_WORKBENCH_MENU_TYPE.get(), id, inventory, machine, mio_icif_industrial_workbench::getItemHandler, SLOTS);
        result = machine == null ? new ResultContainer() : machine.getCraftResult();
        addSlot(new Slot(result, 0, 124, 61) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public void onTake(Player player, ItemStack stack) { crafted(player); }
        });
        for (int i = 0; i < GRID; i++) addSlot(new Slot(grid, i, 30 + i % 3 * 18, 43 + i / 3 * 18));
        for (int i = GRID; i < BUFFER_END; i++) input(i, 8 + i % 9 * 18, 106 + (i / 9 - 1) * 18);
        tool(HAMMER, 7);
        tool(CUTTER, 91);
        player(inventory, 146, 204);
        slotsChanged(grid);
    }

    /** A tool, what it works on, what comes out. */
    private void tool(int first, int x) {
        input(first, x, 17);
        input(first + 1, x + 18, 17);
        output(first + 2, x + 62, 17, player -> { if (blockEntity != null) worked(first, player); });
    }

    private ItemStack held(int slot) { return items.getStackInSlot(slot); }
    private void put(int slot, ItemStack stack) { ((IItemHandlerModifiable) items).setStackInSlot(slot, stack); }

    @Override
    public void slotsChanged(Container changed) {
        if (blockEntity != null) blockEntity.updateCraftingResult(grid);
    }

    /** One result was taken: pays for it from the grid, leaves what the recipe leaves, refills empty places from the 18 slots. */
    private void crafted(Player player) {
        if (blockEntity == null) return;
        CraftingSounds.crafted(player, grid);
        blockEntity.beginBatchUpdate();
        try {
            ItemStack[] before = new ItemStack[GRID];
            for (int i = 0; i < GRID; i++) before[i] = held(i).copy();
            ItemStack[] left = remainders(player.level());
            for (int i = 0; i < GRID; i++) {
                ItemStack stack = held(i);
                if (stack.isEmpty()) continue;
                stack.shrink(1);
                if (stack.isEmpty()) put(i, left[i].isEmpty() ? refill(before[i]) : left[i]);
                else {
                    put(i, stack);
                    if (!left[i].isEmpty() && !player.getInventory().add(left[i])) player.drop(left[i], false);
                }
            }
            slotsChanged(grid);
        } finally {
            blockEntity.endBatchUpdate();
        }
        broadcastChanges();
    }

    /** What the recipe in the grid leaves in each place (a bucket, a hammer with one use less). */
    private ItemStack[] remainders(Level level) {
        ItemStack[] left = new ItemStack[GRID];
        Arrays.fill(left, ItemStack.EMPTY);
        var placed = grid.asPositionedCraftInput();
        var input = placed.input();   // only the part of the grid in use
        level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).ifPresent(recipe -> {
            var all = recipe.value().getRemainingItems(input);
            for (int i = 0; i < all.size(); i++) left[placed.left() + i % input.width() + 3 * (placed.top() + i / input.width())] = all.get(i).copy();
        });
        return left;
    }

    /** One more of {@code used} out of the 18 slots, or nothing. */
    private ItemStack refill(ItemStack used) {
        for (int i = GRID; i < BUFFER_END; i++) if (ItemStack.isSameItemSameComponents(held(i), used)) return items.extractItem(i, 1, false);
        return ItemStack.EMPTY;
    }

    /** The hammer or the cutter made something: one piece of material and one use of the tool. */
    private void worked(int tool, Player player) {
        CraftingSounds.used(player, held(tool).getItem());
        blockEntity.beginBatchUpdate();
        try {
            items.extractItem(tool + 1, 1, false);
            ItemStack used = held(tool);
            if (used.hasCraftingRemainingItem()) put(tool, used.getCraftingRemainingItem());
            else if (used.isDamageableItem()) {
                used.setDamageValue(used.getDamageValue() + 1);
                put(tool, used.getDamageValue() >= used.getMaxDamage() ? ItemStack.EMPTY : used);
            }
            if (tool == HAMMER) blockEntity.updateLeftCraftingResult(); else blockEntity.updateRightCraftingResult();
        } finally {
            blockEntity.endBatchUpdate();
        }
    }

    /**
     * A result moves only when all of it fits, because the recipe is paid for as a whole; vanilla repeats the call for a
     * shift-click. Other items go to the grid and the 18 slots, then between the inventory and the hotbar.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !slots.get(index).hasItem()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (index == MENU_SLOT_OUTPUT || index == HAMMER + 3 || index == CUTTER + 3) {
            ItemStack made = slot.getItem(), before = made.copy();
            if (blockEntity == null || !fits(made)) return ItemStack.EMPTY;
            moveItemStackTo(made, PLAYER_INVENTORY_START, TOTAL_SLOTS, true);
            slot.onTake(player, before);
            return before;
        }
        if (index < PLAYER_INVENTORY_START) return super.quickMoveStack(player, index);
        ItemStack moved = move(index, MENU_SLOT_GRID_START, MENU_SLOT_BUFFER_END + 1);
        return moved.isEmpty() ? tidy(index) : moved;
    }

    private boolean fits(ItemStack made) {
        int left = made.getCount();
        for (Slot slot : slots.subList(PLAYER_INVENTORY_START, TOTAL_SLOTS)) {
            if (slot.hasItem() && !ItemStack.isSameItemSameComponents(slot.getItem(), made)) continue;
            left -= Math.max(0, Math.min(made.getMaxStackSize(), slot.getMaxStackSize(made)) - slot.getItem().getCount());
        }
        return left <= 0;
    }

    /** Puts what is in the grid into the 18 slots, or into the player's inventory. */
    /** 0.1.11.408: button 0 empties the grid into the player (it was a packet of its own). */
    @Override
    protected boolean pressed(mio_icif_industrial_workbench machine, Player player, int button) {
        if (button != 0) return false;
        clearCraftingGrid(machine, player);
        return true;
    }

    private void clearCraftingGrid(mio_icif_industrial_workbench machine, Player player) {
        machine.clearCraftingGrid(player);
        slotsChanged(grid);
        broadcastChanges();
    }

    /** The workbench's first nine slots as a crafting grid. */
    private final class Grid implements CraftingContainer {
        @Override public int getContainerSize() { return GRID; }
        @Override public int getWidth() { return 3; }
        @Override public int getHeight() { return 3; }
        @Override public boolean isEmpty() { return getItems().stream().allMatch(ItemStack::isEmpty); }
        @Override public List<ItemStack> getItems() { return IntStream.range(0, GRID).mapToObj(this::getItem).toList(); }
        @Override public ItemStack getItem(int slot) { return slot < GRID ? held(slot) : ItemStack.EMPTY; }
        @Override public void setItem(int slot, ItemStack stack) {
            put(slot, stack);
            slotsChanged(this);
        }
        @Override public ItemStack removeItem(int slot, int amount) {
            ItemStack taken = items.extractItem(slot, amount, false);
            if (!taken.isEmpty()) slotsChanged(this);
            return taken;
        }
        @Override public ItemStack removeItemNoUpdate(int slot) {
            ItemStack stack = held(slot);
            put(slot, ItemStack.EMPTY);
            return stack;
        }
        @Override public void clearContent() { for (int i = 0; i < GRID; i++) put(i, ItemStack.EMPTY); }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player player) { return true; }
        @Override public void fillStackedContents(StackedContents contents) { getItems().forEach(contents::accountSimpleStack); }
    }
}
