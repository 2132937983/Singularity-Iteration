package com.miophas.singularity_iteration.common.menu.base;

import com.miophas.singularity_iteration.common.menu.slot.OutputSlot;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.391 (rewrite roadmap R2): the menu of one machine, written as a list. The constructor names the slots by what they
 * are for ({@link #input}, {@link #output}, {@link #battery}, {@link #upgrades}, {@link #slot}), then {@link #player}; a
 * number for the screen is one field:
 *
 * <pre>{@code public final Value status = value(MaceratorBlockEntity::processStatus);}</pre>
 *
 * The field is read from the machine on the server and from what the server sent on the client, so there is no index to keep
 * the same in three places. Whether the menu stays open, what goes where on a shift-click and what a slot takes come from
 * the machine itself.
 *
 * @param <E> the machine's block entity
 */
public abstract class MachineMenu<E extends BlockEntity> extends mio_icif_base_menu {

    /** The machine on the server, null on the client. */
    @Nullable public final E blockEntity;
    protected final IItemHandler items;
    private int batterySlot = -1;

    /** @param size the number of slots of the machine's inventory ({@code items} is null on the client) */
    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, @Nullable IItemHandler items, int size) {
        super(type, id);
        this.blockEntity = machine;
        this.items = createMenuItemHandler(inventory, size, items, () -> machine);
        addMachineBindingData();
    }

    // ---- the numbers for the screen ----

    /** A number of the machine, sent to the client as a whole int. */
    public static final class Value {
        private int now;
        private Value() {}

        public int get() { return now; }
        /** The number as a switch. */
        public boolean on() { return now != 0; }
        /** The screen shows what the player just set, until the server sends a number. */
        public void show(int value) { now = value; }
    }

    /** A number of the machine beyond the int range. */
    public static final class Wide {
        private final Value low, high;
        private Wide(Value low, Value high) { this.low = low; this.high = high; }

        public long get() { return (long) high.now << 32 | low.now & 0xFFFFFFFFL; }
    }

    /** What a fluid tank of the machine holds. */
    public static final class Tank {
        private final Value id, amount, capacity;
        private Tank(Value id, Value amount, Value capacity) { this.id = id; this.amount = amount; this.capacity = capacity; }

        public int amount() { return amount.now; }
        public int capacity() { return capacity.now; }
        public FluidStack fluid() { return FluidIds.stackOf(id.now, amount.now); }
    }

    private record Source<E>(Value value, ToLongFunction<E> read) {}
    private final List<Source<E>> sources = new ArrayList<>();

    /** A number of the machine; one beyond the int range is sent as the nearest int. */
    protected final Value value(ToLongFunction<E> read) {
        Value value = new Value();
        if (blockEntity != null) sources.add(new Source<>(value, read));
        for (int shift = 0; shift < 32; shift += 16) {   // vanilla sends 16 bits a slot
            int at = shift;
            addDataSlot(new DataSlot() {
                @Override public int get() { return value.now >>> at & 0xFFFF; }
                @Override public void set(int half) { value.now = value.now & ~(0xFFFF << at) | (half & 0xFFFF) << at; }
            });
        }
        return value;
    }

    protected final Value flag(Predicate<E> read) { return value(machine -> read.test(machine) ? 1 : 0); }

    protected final Wide wide(ToLongFunction<E> read) {
        return new Wide(value(machine -> (int) read.applyAsLong(machine)), value(machine -> read.applyAsLong(machine) >> 32));
    }

    protected final Tank tank(Function<E, ? extends IFluidTank> tank) { return tank(m -> tank.apply(m).getFluid(), m -> tank.apply(m).getCapacity()); }

    protected final Tank tank(Function<E, FluidStack> content, ToLongFunction<E> capacity) {
        return new Tank(value(m -> FluidIds.idOf(content.apply(m))), value(m -> content.apply(m).getAmount()), value(capacity));
    }

    /** How much of a bar of {@code pixels} is full. */
    public static int scaled(Value part, Value whole, int pixels) {
        return whole.now <= 0 ? 0 : (int) Math.clamp((long) part.now * pixels / whole.now, 0, pixels);
    }

    private void read() {
        for (Source<E> s : sources) s.value.now = (int) Math.clamp(s.read.applyAsLong(blockEntity), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    @Override
    public void broadcastChanges() {
        read();
        super.broadcastChanges();
    }

    /** The first numbers a new screen gets are the machine's, not zeros. */
    @Override
    public void sendAllDataToRemote() {
        read();
        super.sendAllDataToRemote();
    }

    // ---- the slots, by what they are for ----

    /** Takes what the machine takes there. */
    protected final void input(int index, int x, int y) { slot(index, x, y, stack -> true); }

    /** Takes what the machine takes there and {@code accepts} agrees with. */
    protected final void slot(int index, int x, int y, Predicate<ItemStack> accepts) {
        addSlot(new SlotItemHandler(items, index, x, y) {
            @Override public boolean mayPlace(ItemStack stack) { return accepts.test(stack) && items.isItemValid(index, stack); }
        });
    }

    /** Only gives. */
    protected final void output(int index, int x, int y) { addSlot(new OutputSlot(items, index, x, y)); }

    /** Only gives, and tells who took something (the experience of a furnace). */
    protected final void output(int index, int x, int y, Consumer<Player> taken) {
        addSlot(new OutputSlot(items, index, x, y) {
            @Override public void onTake(Player player, ItemStack stack) {
                super.onTake(player, stack);
                taken.accept(player);
            }
        });
    }

    /** A battery, anything else that gives power, or redstone. */
    protected final void battery(int index, int x, int y) {
        batterySlot = slots.size();
        addSlot(new SlotItemHandler(items, index, x, y) {
            @Override public boolean mayPlace(ItemStack stack) { return isBattery(stack) && items.isItemValid(index, stack); }
            @Override public int getMaxStackSize(ItemStack stack) { return stack.is(Items.REDSTONE) ? 64 : 1; }
        });
    }

    /** {@code count} upgrade slots, in the dock left of the window. */
    protected final void upgrades(int first, int count) {
        for (int i = 0; i < count; i++) addUpgradeSlot(items, first + i, 152, 8 + i * 18);
    }

    /** The player's inventory with its first row at {@code y} and the hotbar at {@code hotbarY}; after the machine's slots. */
    protected final void player(Inventory inventory, int y, int hotbarY) { addPlayerInventory(inventory, y, hotbarY); }

    // ---- what follows from them ----

    @Override protected final int getBatterySlotIndex() { return batterySlot; }

    @Override
    protected boolean isBattery(ItemStack stack) {
        return batterySlot >= 0 && (MioIcifAPI.instance().getItemAPI().isBattery(stack) || stack.is(Items.REDSTONE) || FeMachineBridge.dischargeable(stack));
    }

    /** A machine without slots: a shift-click moves between the inventory and the hotbar, as in the vanilla screens. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !(slots.getFirst().container instanceof Inventory)) return super.quickMoveStack(player, index);
        ItemStack stack = slots.get(index).getItem(), before = stack.copy();
        boolean moved = index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false);
        if (!moved) return ItemStack.EMPTY;
        slots.get(index).setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override public boolean stillValid(Player player) { return isMachineMenuValid(player); }

    /** What a button does; the machine is on the server and the player may use it. */
    protected boolean pressed(E machine, Player player, int button) { return false; }

    @Override
    public final boolean clickMenuButton(Player player, int button) {
        return blockEntity != null && !player.level().isClientSide && !player.isSpectator() && stillValid(player) && pressed(blockEntity, player, button);
    }
}
