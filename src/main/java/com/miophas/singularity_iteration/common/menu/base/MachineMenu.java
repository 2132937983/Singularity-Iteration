package com.miophas.singularity_iteration.common.menu.base;

import com.miophas.singularity_iteration.common.menu.slot.OutputSlot;
import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.runtime.energy.FeMachineBridge;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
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
    /** Where the machine is; null on the client of a menu whose constructor is not told (its screen does not ask). */
    @Nullable public BlockPos blockPos;
    protected final IItemHandler items;
    private final List<int[]> preferred = new ArrayList<>();
    private int batterySlot = -1, chargeSlot = -1, armourSlot = -1;
    private Predicate<ItemStack> gives = stack -> false, takes = stack -> false;

    /** @param size the number of slots of the machine's inventory ({@code items} is null on the client) */
    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, @Nullable IItemHandler items, int size) {
        super(type, id);
        this.blockEntity = machine;
        this.blockPos = machine == null ? null : machine.getBlockPos();
        this.items = createMenuItemHandler(inventory, size, items, () -> machine);
        addMachineBindingData();
    }

    /** A machine without slots. */
    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine) { this(type, id, inventory, machine, (IItemHandler) null, 0); }

    /** @param items the machine's inventory; the client asks it what a slot takes */
    @SuppressWarnings("unchecked")   // the client's machine is of the type the server named
    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, Function<E, IItemHandler> items, int size) {
        super(type, id);
        this.blockEntity = machine;
        this.blockPos = machine == null ? null : machine.getBlockPos();
        this.items = createMenuItemHandler(inventory, size, machine == null ? null : items.apply(machine), () -> machine, tile -> items.apply((E) tile));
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
        /** The number sent with {@link #real}. */
        public double real() { return Double.longBitsToDouble(get()); }
    }

    /** A row of numbers that the machine works out together. */
    public static final class Values {
        private final int[] now;
        private Values(int count) { now = new int[count]; }

        public int get(int i) { return now[i]; }
        public int count() { return now.length; }
        /** Bit {@code i} of the row, 32 to a number. */
        public boolean bit(int i) { return i >= 0 && i < 32 * now.length && (now[i / 32] >>> i & 1) != 0; }
    }

    /** What a fluid tank of the machine holds. */
    public static final class Tank {
        private final Value id, amount, capacity;
        private Tank(Value id, Value amount, Value capacity) { this.id = id; this.amount = amount; this.capacity = capacity; }

        public int amount() { return amount.now; }
        public int capacity() { return capacity.now; }
        public FluidStack fluid() { return FluidIds.stackOf(id.now, amount.now); }
    }

    private final List<Consumer<E>> sources = new ArrayList<>();

    /** A number of the machine; one beyond the int range is sent as the nearest int. */
    protected final Value value(ToLongFunction<E> read) {
        Value value = new Value();
        sources.add(machine -> value.now = (int) Math.clamp(read.applyAsLong(machine), Integer.MIN_VALUE, Integer.MAX_VALUE));
        send(() -> value.now, now -> value.now = now);
        return value;
    }

    /** A row of {@code count} numbers; null from {@code read} leaves them as they are. */
    protected final Values values(int count, Function<E, int[]> read) {
        Values values = new Values(count);
        sources.add(machine -> {
            int[] now = read.apply(machine);
            if (now != null) System.arraycopy(now, 0, values.now, 0, count);
        });
        for (int i = 0; i < count; i++) {
            int at = i;
            send(() -> values.now[at], now -> values.now[at] = now);
        }
        return values;
    }

    private void send(IntSupplier get, IntConsumer set) {
        for (int shift = 0; shift < 32; shift += 16) {   // vanilla sends 16 bits a slot
            int at = shift;
            addDataSlot(new DataSlot() {
                @Override public int get() { return get.getAsInt() >>> at & 0xFFFF; }
                @Override public void set(int half) { set.accept(get.getAsInt() & ~(0xFFFF << at) | (half & 0xFFFF) << at); }
            });
        }
    }

    protected final Value flag(Predicate<E> read) { return value(machine -> read.test(machine) ? 1 : 0); }

    protected final Wide wide(ToLongFunction<E> read) {
        return new Wide(value(machine -> (int) read.applyAsLong(machine)), value(machine -> read.applyAsLong(machine) >> 32));
    }

    /** A number with a fraction, see {@link Wide#real}. */
    protected final Wide real(ToDoubleFunction<E> read) { return wide(machine -> Double.doubleToRawLongBits(read.applyAsDouble(machine))); }

    protected final Tank tank(Function<E, ? extends IFluidTank> tank) { return tank(m -> tank.apply(m).getFluid(), m -> tank.apply(m).getCapacity()); }

    protected final Tank tank(Function<E, FluidStack> content, ToLongFunction<E> capacity) {
        return new Tank(value(m -> FluidIds.idOf(content.apply(m))), value(m -> content.apply(m).getAmount()), value(capacity));
    }

    /** How much of a bar of {@code pixels} is full. */
    public static int scaled(Value part, Value whole, int pixels) {
        return whole.now <= 0 ? 0 : (int) Math.clamp((long) part.now * pixels / whole.now, 0, pixels);
    }

    /** {@link #scaled(Value, Value, int)} of two numbers beyond the int range. */
    public static int scaled(Wide part, Wide whole, int pixels) {
        return whole.get() <= 0 ? 0 : (int) Math.clamp((double) part.get() / whole.get() * pixels, 0, pixels);
    }

    /** Server: reads the machine, before what changed is sent. */
    protected void read() {
        if (blockEntity != null) for (Consumer<E> source : sources) source.accept(blockEntity);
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
    protected final void slot(int index, int x, int y, Predicate<ItemStack> accepts) { addSlot(new MachineSlot(index, x, y, Integer.MAX_VALUE, accepts)); }

    /** {@link #slot} for one item. */
    protected final void single(int index, int x, int y, Predicate<ItemStack> accepts) { addSlot(new MachineSlot(index, x, y, 1, accepts)); }

    /** A slot that takes what the machine takes there and {@code accepts} agrees with, up to {@code limit}. */
    protected class MachineSlot extends SlotItemHandler {
        private final Predicate<ItemStack> accepts;
        private final int limit;

        public MachineSlot(int index, int x, int y, int limit, Predicate<ItemStack> accepts) {
            super(items, index, x, y);
            this.accepts = accepts;
            this.limit = limit;
        }

        @Override public boolean mayPlace(ItemStack stack) { return accepts.test(stack) && super.mayPlace(stack); }
        @Override public int getMaxStackSize() { return Math.min(limit, super.getMaxStackSize()); }
        @Override public int getMaxStackSize(ItemStack stack) { return Math.min(limit, super.getMaxStackSize(stack)); }
    }

    /** {@link #mark(int, int, Function, BiConsumer, BooleanSupplier)} that is always there. */
    protected final void mark(int x, int y, Function<E, ItemStack> get, BiConsumer<E, ItemStack> set) { mark(x, y, get, set, () -> true); }

    /** A mark of one item that the machine keeps (a filter, a pattern); a click with an item sets it and takes nothing. */
    protected final void mark(int x, int y, Function<E, ItemStack> get, BiConsumer<E, ItemStack> set, BooleanSupplier shown) {
        addSlot(new PhantomSlot(slots.size(), x, y, 1) {
            @Override public ItemStack getItem() { return blockEntity == null ? super.getItem() : get.apply(blockEntity); }
            @Override public void set(ItemStack stack) {
                if (blockEntity == null) super.set(stack); else set.accept(blockEntity, stack.copy());
            }
            @Override public boolean isActive() { return shown.getAsBoolean(); }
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
    protected final void battery(int index, int x, int y) { battery(index, x, y, MachineMenu::givesPower, stack -> items.isItemValid(index, stack)); }

    /** A slot for what gives the machine power, as {@code gives} says. */
    protected final void battery(int index, int x, int y, Predicate<ItemStack> gives) { battery(index, x, y, gives, stack -> true); }

    private void battery(int index, int x, int y, Predicate<ItemStack> gives, Predicate<ItemStack> fits) {
        batterySlot = slots.size();
        this.gives = gives;
        power(index, x, y, gives.and(fits));
    }

    /** A slot for what the machine charges, as {@code takes} says. */
    protected final void charge(int index, int x, int y, Predicate<ItemStack> takes) {
        chargeSlot = slots.size();
        this.takes = takes;
        power(index, x, y, takes);
    }

    private void power(int index, int x, int y, Predicate<ItemStack> accepts) {
        addSlot(new SlotItemHandler(items, index, x, y) {
            @Override public boolean mayPlace(ItemStack stack) { return accepts.test(stack); }
            @Override public int getMaxStackSize(ItemStack stack) { return stack.is(Items.REDSTONE) ? 64 : 1; }
        });
    }

    /** A battery, anything else that gives power, or redstone. */
    protected static boolean givesPower(ItemStack stack) {
        return MioIcifAPI.instance().getItemAPI().isBattery(stack) || stack.is(Items.REDSTONE) || FeMachineBridge.dischargeable(stack);
    }

    /** What the player wears: boots, leggings, chestplate, helmet from left to right. Armour taken out of the charge slot goes here first. */
    protected final void armour(Inventory inventory, int x, int y) {
        armourSlot = slots.size();
        EquipmentSlot[] row = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        for (int i = 0; i < 4; i++) worn(inventory, row[i], x + i * 18, y);
    }

    /** One piece of what the player wears. */
    protected final void worn(Inventory inventory, EquipmentSlot place, int x, int y) { addSlot(new ArmourSlot(inventory, place, x, y)); }

    private static final class ArmourSlot extends Slot {
        private final Player player;
        private final EquipmentSlot worn;

        ArmourSlot(Inventory inventory, EquipmentSlot worn, int x, int y) {
            super(inventory, worn.getIndex(36), x, y);
            this.player = inventory.player;
            this.worn = worn;
        }

        @Override public boolean mayPlace(ItemStack stack) { return stack.canEquip(worn, player); }
        @Override public int getMaxStackSize() { return 1; }
        /** As in the player's inventory screen: what is bound stays on, what is put on sounds. */
        @Override public boolean mayPickup(Player taker) {
            return (getItem().isEmpty() || taker.isCreative() || !EnchantmentHelper.has(getItem(), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE))
                && super.mayPickup(taker);
        }
        @Override public void setByPlayer(ItemStack now, ItemStack before) {
            player.onEquipItem(worn, before, now);
            super.setByPlayer(now, before);
        }
    }

    /** {@code count} upgrade slots, in the dock left of the window. */
    protected final void upgrades(int first, int count) {
        for (int i = 0; i < count; i++) addUpgradeSlot(items, first + i, 152, 8 + i * 18);
    }

    /** The player's inventory with its first row at {@code y} and the hotbar at {@code hotbarY}; after the machine's slots. */
    protected final void player(Inventory inventory, int y, int hotbarY) { player(inventory, 8, y, hotbarY); }

    /** {@link #player(Inventory, int, int)} with its first column at {@code x}. */
    protected final void player(Inventory inventory, int x, int y, int hotbarY) {
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, x + i % 9 * 18, y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, x + i * 18, hotbarY));
    }

    /** A battery that the machine charges: no redstone. */
    protected final void charged(int index, int x, int y) { single(index, x, y, MioIcifAPI.instance().getItemAPI()::isBattery); }

    // ---- what follows from them ----

    @Override protected final int getBatterySlotIndex() { return batterySlot; }

    @Override protected final int getChargeSlotIndex() { return chargeSlot; }
    @Override protected final boolean isBattery(ItemStack stack) { return gives.test(stack); }
    @Override protected final boolean isChargeable(ItemStack stack) { return takes.test(stack); }

    @Override
    public void clicked(int index, int button, ClickType type, Player player) {
        if (index >= 0 && index < slots.size() && slots.get(index) instanceof PhantomSlot mark) {
            if (type == ClickType.PICKUP && (button == 0 || button == 1)) mark.onSlotClick(button, player);
        } else super.clicked(index, button, type, player);
    }

    /** A machine without slots: a shift-click moves between the inventory and the hotbar, as in the vanilla screens. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !slots.get(index).mayPickup(player)) return ItemStack.EMPTY;
        if (slots.getFirst().container instanceof Inventory) return tidy(index);
        if (index == chargeSlot && armourSlot >= 0) {
            ItemStack worn = move(index, armourSlot, armourSlot + 4);
            if (!worn.isEmpty()) return worn;
        }
        if (slots.get(index).container instanceof Inventory) for (int[] range : preferred) {
            ItemStack moved = move(index, range[0], range[1]);
            if (!moved.isEmpty()) return moved;
        }
        return super.quickMoveStack(player, index);
    }

    /** A shift-click tries the slots from {@code first} to before {@code end} before all others of the machine. */
    protected final void prefer(int first, int end) { preferred.add(new int[] {first, end}); }

    /** Between the player's inventory and the hotbar; the player's 36 slots are the last of the menu. */
    protected final ItemStack tidy(int index) {
        int hotbar = slots.size() - 9;
        return index < hotbar ? move(index, hotbar, slots.size()) : move(index, hotbar - 27, hotbar);
    }

    /** Moves what slot {@code index} holds into the slots from {@code first} to before {@code end}; what moved, or empty. */
    protected final ItemStack move(int index, int first, int end) {
        ItemStack stack = slots.get(index).getItem(), before = stack.copy();
        if (!moveItemStackTo(stack, first, end, false)) return ItemStack.EMPTY;
        slots.get(index).setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    @Override public boolean stillValid(Player player) { return isMachineMenuValid(player); }

    /** What a button does; the machine is on the server and the player may use it. */
    protected boolean pressed(E machine, Player player, int button) { return false; }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return blockEntity != null && !player.level().isClientSide && !player.isSpectator() && stillValid(player) && pressed(blockEntity, player, button);
    }
}
