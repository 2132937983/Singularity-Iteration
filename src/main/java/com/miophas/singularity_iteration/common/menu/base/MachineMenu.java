package com.miophas.singularity_iteration.common.menu.base;

import net.minecraft.world.item.Equipable;
import com.miophas.singularity_iteration.core.api.item.IElectricToolItem;
import com.miophas.singularity_iteration.common.util.WorldSounds;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrades;
import com.miophas.singularity_iteration.common.menu.slot.OutputSlot;
import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import com.miophas.singularity_iteration.common.network.mio_icif_KeyboardManager;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.upgrade.IUpgradeAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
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
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;
import com.mojang.datafixers.util.Pair;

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
public abstract class MachineMenu<E extends BlockEntity> extends AbstractContainerMenu {

    /** The machine on the server, null on the client. */
    @Nullable public final E blockEntity;
    /** Where the machine is; null on the client of a menu whose constructor is not told (its screen does not ask). */
    @Nullable public BlockPos blockPos;
    protected final IItemHandler items;
    /** The first upgrade slot of the dock left of the window, which keeps the window's corner free for inventory sorting mods; the others below it. */
    public static final int DOCK_SLOT_X = -21, DOCK_SLOT_Y = 8;
    private final Level level;
    @Nullable private final Function<E, IItemHandler> find;
    private final List<Consumer<E>> sources = new ArrayList<>();
    private final List<Preference> preferred = new ArrayList<>();
    /** The slots that a battery goes into. */
    private final List<Integer> power = new ArrayList<>();
    private int batterySlot = -1, chargeSlot = -1, armourSlot = -1, firstUpgrade = -1, lastUpgrade = -1, docked;
    private Predicate<ItemStack> gives = stack -> false, takes = stack -> false;

    /** Where the machine is and, sent after it, the number of its block entity type plus 1; with both the client finds it. */
    private final Wide place = wide(machine -> machine.getBlockPos().asLong());
    private final Value kind = value(machine -> machine.isRemoved() ? 0 : BuiltInRegistries.BLOCK_ENTITY_TYPE.getId(machine.getType()) + 1);
    private final Values overclock = values(OverclockInfo.NUMBERS, OverclockInfo::read);

    private record Preference(Predicate<ItemStack> of, int first, int end) {}

    /**
     * @param items the machine's inventory, null without one; the client asks it what a slot takes
     * @param size  the number of its slots
     */
    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine, @Nullable Function<E, IItemHandler> items, int size) {
        super(type, id);
        this.blockEntity = machine;
        this.blockPos = machine == null ? null : machine.getBlockPos();
        this.level = inventory.player.level();
        this.find = items;
        IItemHandler real = machine == null || items == null || level.isClientSide ? null : items.apply(machine);
        this.items = real != null ? real : new ClientItems(size);
    }

    /** A machine without slots. */
    protected MachineMenu(MenuType<?> type, int id, Inventory inventory, @Nullable E machine) { this(type, id, inventory, machine, null, 0); }

    // ---- the machine on the client ----

    /** What the server says is in the slots; the client's world may show something else. The machine there says what fits. */
    private final class ClientItems extends ItemStackHandler {
        ClientItems(int size) { super(size); }

        @Override public boolean isItemValid(int slot, ItemStack stack) {
            IItemHandler real = machineItems();
            return real != null && slot >= 0 && slot < real.getSlots() && real.isItemValid(slot, stack);
        }
        @Override public int getSlotLimit(int slot) {
            IItemHandler real = machineItems();
            return real != null && slot >= 0 && slot < real.getSlots() ? real.getSlotLimit(slot) : 0;
        }
    }

    @Nullable
    private IItemHandler machineItems() {
        E machine = find == null ? null : boundBlockEntity();
        return machine == null ? null : find.apply(machine);
    }

    /** The machine: on the server the one the player opened, on the client the one at its place (null until the numbers are here). */
    @Nullable
    @SuppressWarnings("unchecked")   // the server named its type
    public final E boundBlockEntity() {
        if (!level.isClientSide || kind.now == 0) return level.isClientSide ? null : blockEntity;
        BlockPos at = BlockPos.of(place.get());
        BlockEntity found = level.getChunkSource().getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.FULL, false) instanceof LevelChunk chunk
            ? chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK) : null;
        return found != null && !found.isRemoved() && found.getType() == BuiltInRegistries.BLOCK_ENTITY_TYPE.byId(kind.now - 1) ? (E) found : null;
    }

    /** 0.1.11.151: the type of a slot in its machine's layout (battery, cell, rotor...), or null (a player slot, no layout). */
    @Nullable
    public final SlotType machineSlotType(Slot slot) {
        if (!(slot instanceof SlotItemHandler own)) return null;
        int index = own.getSlotIndex();
        return (own.getItemHandler() == items && level.isClientSide ? machineItems() : own.getItemHandler()) instanceof MachineItemHandler real
            && real.getLayout() != null && index >= 0 && index < real.getSlots() ? real.getLayout().getInternalSlotType(index) : null;
    }

    /** The overclock state of the machine, or null without an overclocker. */
    @Nullable
    public OverclockInfo overclockInfo() { return OverclockInfo.of(overclock); }

    /** Server: the player moved the overclock slider. */
    public final void applyOverclockThrottle(Player player, int percent) {
        if (!player.level().isClientSide && stillValid(player) && blockEntity instanceof AbstractProcessingMachineBlockEntity machine) machine.setOverclockThrottle(percent);
    }

    // ---- the numbers for the screen ----

    /** 0.1.11.471: a number of the machine at its full size, for bars and tips that take either kind. */
    public interface Reading { long amount(); }

    /** A number of the machine, sent to the client as a whole int. */
    public static final class Value implements Reading {
        private int now;
        Value() {}

        public int get() { return now; }
        @Override public long amount() { return now; }
        /** The number as a switch. */
        public boolean on() { return now != 0; }
        /** The screen shows what the player just set, until the server sends a number. */
        public void show(int value) { now = value; }
    }

    /** A number of the machine beyond the int range. */
    public static final class Wide implements Reading {
        private final Value low, high;
        Wide(Value low, Value high) { this.low = low; this.high = high; }

        public long get() { return (long) high.now << 32 | low.now & 0xFFFFFFFFL; }
        @Override public long amount() { return get(); }
        /** The number sent with {@link #real}. */
        public double real() { return Double.longBitsToDouble(get()); }
    }

    /** A row of numbers that the machine works out together. */
    public static final class Values {
        private final int[] now;
        Values(int count) { now = new int[count]; }

        public int get(int i) { return now[i]; }
        public int count() { return now.length; }
        /** Bit {@code i} of the row, 32 to a number. */
        public boolean bit(int i) { return i >= 0 && i < 32 * now.length && (now[i / 32] >>> i & 1) != 0; }
    }

    /** What a fluid tank of the machine holds. */
    public static class Tank {
        private final Value id, amount, capacity;
        Tank(Value id, Value amount, Value capacity) { this.id = id; this.amount = amount; this.capacity = capacity; }

        public int amount() { return amount.now; }
        public int capacity() { return capacity.now; }
        public FluidStack fluid() { return FluidIds.stackOf(id.now, amount.now); }
        /** 0.1.11.455: how full it is, 0..1. */
        public double share() { return capacity.now > 0 ? Math.min(1, amount.now / (double) capacity.now) : 0; }
        public boolean empty() { return amount.now <= 0; }
        /** What is in it by its name, and by its registry path ("" for nothing). */
        public Component name() { return fluid().getHoverName(); }
        public String path() { return empty() ? "" : BuiltInRegistries.FLUID.getKey(fluid().getFluid()).getPath(); }
    }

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

    /** Every number of {@code data}. */
    @Override
    protected final void addDataSlots(ContainerData data) {
        for (int i = 0; i < data.getCount(); i++) {
            int at = i;
            send(() -> data.get(at), now -> data.set(at, now));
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
        power.add(slots.size());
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
        /** 0.1.11.401: the outline of the piece while it is empty, as in the player's inventory screen. */
        @Override public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            return Pair.of(InventoryMenu.BLOCK_ATLAS, switch (worn) {
                case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
                case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
                case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
                default -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
            });
        }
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
        for (int i = 0; i < count; i++) upgrade(first + i, DOCK_SLOT_X, DOCK_SLOT_Y + docked++ * 18, this::isUpgrade);
    }

    /** An upgrade slot elsewhere; the upgrade slots of a menu stand next to each other. */
    protected final void upgrade(int index, int x, int y, Predicate<ItemStack> accepts) {
        if (firstUpgrade < 0) firstUpgrade = slots.size();
        lastUpgrade = slots.size();
        addSlot(new MachineSlot(index, x, y, Integer.MAX_VALUE, accepts) {
            @Override public boolean mayPickup(Player player) {
                return isTransformerUpgrade(getItem()) ? mio_icif_KeyboardManager.mayTakeTransformerUpgrade(player) : super.mayPickup(player);
            }
        });
    }

    /** 0.1.9.1: the Thermal Retention Unit only fits the machines that use it. */
    protected final boolean isUpgrade(ItemStack stack) {
        return stack.getItem() instanceof mio_icif_upgrade upgrade && upgrade.getLocalUpgradeType() == mio_icif_upgrade.UpgradeType.THERMAL_RETENTION
            ? acceptsThermalRetention() : MioIcifAPI.instance().getItemAPI().isUpgrade(stack);
    }

    protected final boolean isBattery(ItemStack stack) { return gives.test(stack); }

    protected boolean acceptsThermalRetention() { return false; }

    protected static boolean isTransformerUpgrade(ItemStack stack) {
        return MioIcifAPI.instance().getUpgradeAPI().getUpgradeType(stack) == IUpgradeAPI.UpgradeType.TRANSFORMER;
    }

    /** The number of upgrade slots in the dock. */
    public final int dockedUpgradeSlots() { return docked; }
    /** Whether the screen says which upgrades fit. */
    public final boolean hasUpgradeHint() { return firstUpgrade >= 0; }
    public final boolean isUpgradeSlot(int index) { return firstUpgrade >= 0 && index >= firstUpgrade && index <= lastUpgrade; }

    /** The upgrades that a slot of this menu takes. */
    public final List<ItemStack> getCompatibleUpgradeHints() {
        return Stream.of(mio_icif_upgrades.OVERCLOCKER_UPGRADE, mio_icif_upgrades.ENERGY_STORAGE_UPGRADE, mio_icif_upgrades.TRANSFORMER_UPGRADE,
                mio_icif_upgrades.EJECTOR_UPGRADE, mio_icif_upgrades.PULLING_UPGRADE, mio_icif_upgrades.FLUID_EJECTOR_UPGRADE,
                mio_icif_upgrades.FLUID_PULLING_UPGRADE, mio_icif_upgrades.REDSTONE_INVERTER_UPGRADE)
            .map(upgrade -> new ItemStack(upgrade.get())).filter(stack -> slots.stream().anyMatch(slot -> isUpgradeSlot(slot.index) && slot.mayPlace(stack))).toList();
    }

    /** The player's inventory with its first row at {@code y} and the hotbar at {@code hotbarY}; after the machine's slots. */
    protected final void player(Inventory inventory, int y, int hotbarY) { player(inventory, 8, y, hotbarY); }

    /** {@link #player(Inventory, int, int)} with its first column at {@code x}. */
    protected final void player(Inventory inventory, int x, int y, int hotbarY) {
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, x + i % 9 * 18, y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, x + i * 18, hotbarY));
    }

    /** A battery that the machine charges: no redstone. */
    protected final void charged(int index, int x, int y) {
        power.add(slots.size());
        single(index, x, y, MioIcifAPI.instance().getItemAPI()::isBattery);
    }

    // ---- what follows from them ----

    @Override
    public void clicked(int index, int button, ClickType type, Player player) {
        if (index >= 0 && index < slots.size() && slots.get(index) instanceof PhantomSlot mark) {
            if (type == ClickType.PICKUP && (button == 0 || button == 1)) mark.onSlotClick(button, player);
        } else {
            List<ItemStack> before = level.isClientSide || blockPos == null ? List.of() : serviced();
            super.clicked(index, button, type, player);
            if (!before.isEmpty()) soundService(before, serviced());
        }
    }

    /** 0.1.11.451: what the upgrade slots hold, then the slots for power. */
    private List<ItemStack> serviced() {
        List<ItemStack> held = new ArrayList<>();
        for (int i = firstUpgrade; i >= 0 && i <= lastUpgrade; i++) held.add(slots.get(i).getItem().copy());
        for (int i : power) held.add(slots.get(i).getItem().copy());
        return held;
    }

    /** An upgrade or a battery that a click of the player put in or took out: one sound for a click, however many it moved. */
    private void soundService(List<ItemStack> before, List<ItemStack> after) {
        int upgrades = firstUpgrade < 0 ? 0 : lastUpgrade - firstUpgrade + 1, more = 0;
        boolean changed = false;
        for (int i = 0; i < upgrades; i++) {
            more += after.get(i).getCount() - before.get(i).getCount();
            changed |= !ItemStack.isSameItem(before.get(i), after.get(i)) || before.get(i).getCount() != after.get(i).getCount();
        }
        if (changed) {
            WorldSounds.at(level, blockPos, more >= 0 ? mio_icif_sounds.SERVICE_MODULE_IN : mio_icif_sounds.SERVICE_MODULE_OUT);
            return;
        }
        for (int i = upgrades; i < before.size(); i++) {
            ItemStack was = before.get(i), now = after.get(i);
            if (ItemStack.isSameItem(was, now)) continue;
            boolean in = isCell(now);
            if (!in && !isCell(was)) continue;
            WorldSounds.at(level, blockPos, in ? mio_icif_sounds.SERVICE_BATTERY_IN : mio_icif_sounds.SERVICE_BATTERY_OUT);
            return;
        }
    }

    /** A battery, not redstone and not a tool or armour that is charged. */
    private static boolean isCell(ItemStack stack) {
        return MioIcifAPI.instance().getItemAPI().isBattery(stack) && !(stack.getItem() instanceof IElectricToolItem) && Equipable.get(stack) == null;
    }

    /**
     * A shift-click out of the machine goes to the player's inventory (armour out of the charge slot is put on); out of the
     * inventory to what {@link #prefer} says, the upgrade, charge and battery slots, then any slot of the machine that takes
     * it. Without machine slots it moves between the inventory and the hotbar, as in the vanilla screens.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || slot instanceof PhantomSlot || !slot.mayPickup(player)) return ItemStack.EMPTY;
        if (!isMachineSlot(0)) return tidy(index);
        ItemStack stack = slot.getItem(), moved = ItemStack.EMPTY;
        if (isMachineSlot(index)) {
            if (index == chargeSlot && armourSlot >= 0) moved = move(index, armourSlot, armourSlot + 4);
            int own = 0;
            while (isMachineSlot(own)) own++;
            return moved.isEmpty() ? move(index, own, slots.size(), true) : moved;
        }
        for (Preference p : preferred) if (moved.isEmpty() && p.of.test(stack)) moved = move(index, p.first, p.end);
        if (moved.isEmpty() && firstUpgrade >= 0 && isUpgrade(stack)) moved = move(index, firstUpgrade, lastUpgrade + 1);
        if (moved.isEmpty() && chargeSlot >= 0 && takes.test(stack)) moved = move(index, chargeSlot, chargeSlot + 1);
        if (moved.isEmpty() && batterySlot >= 0 && gives.test(stack)) moved = move(index, batterySlot, batterySlot + 1);
        for (int first = 0, i = 0; i <= slots.size() && moved.isEmpty(); i++) if (!isMachineSlot(i)) {
            if (first < i) moved = move(index, first, i);
            first = i + 1;
        }
        return moved;
    }

    protected final boolean isMachineSlot(int index) { return index < slots.size() && !(slots.get(index).container instanceof Inventory); }

    /** A shift-click tries the slots from {@code first} to before {@code end} before all others of the machine. */
    protected final void prefer(int first, int end) { prefer(stack -> true, first, end); }

    /** {@link #prefer(int, int)} for some items. */
    protected final void prefer(Predicate<ItemStack> of, int first, int end) { preferred.add(new Preference(of, first, end)); }

    /** Between the player's inventory and the hotbar; the player's 36 slots are the last of the menu. */
    protected final ItemStack tidy(int index) {
        int hotbar = slots.size() - 9;
        return index < hotbar ? move(index, hotbar, slots.size()) : move(index, hotbar - 27, hotbar);
    }

    /** Moves what slot {@code index} holds into the slots from {@code first} to before {@code end}; what it held, or empty when nothing moved. */
    protected final ItemStack move(int index, int first, int end) { return move(index, first, end, false); }

    private ItemStack move(int index, int first, int end, boolean lastFirst) {
        ItemStack stack = slots.get(index).getItem(), before = stack.copy();
        if (!moveItemStackTo(stack, first, end, lastFirst)) return ItemStack.EMPTY;
        slots.get(index).setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        return before;
    }

    /** As vanilla does, but what a slot takes and how many of it counts also for a merge, and the machine hears of every change. */
    @Override
    protected final boolean moveItemStackTo(ItemStack stack, int start, int end, boolean reverse) {
        if (stack.isEmpty() || start < 0 || end > slots.size() || start >= end) return false;
        int before = stack.getCount();
        List<Slot> targets = reverse ? slots.subList(start, end).reversed() : slots.subList(start, end);
        if (stack.isStackable()) for (Slot target : targets) {
            ItemStack there = target.getItem();
            if (stack.isEmpty()) break;
            if (there == stack || there.isEmpty() || !target.mayPlace(stack) || !ItemStack.isSameItemSameComponents(stack, there)) continue;
            int added = Math.min(stack.getCount(), target.getMaxStackSize(there) - there.getCount());
            if (added <= 0) continue;
            stack.shrink(added);
            target.setByPlayer(there.copyWithCount(there.getCount() + added));
        }
        for (Slot target : targets) {
            if (stack.isEmpty()) break;
            int added = target.hasItem() || !target.mayPlace(stack) ? 0 : Math.min(stack.getCount(), target.getMaxStackSize(stack));
            if (added <= 0) continue;
            target.setByPlayer(stack.split(added));
            target.setChanged();
            break;
        }
        return stack.getCount() < before;
    }

    /** The server lets a player use the loaded machine that was opened, never another one at its place. */
    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide) return true;
        if (blockEntity == null || blockEntity.isRemoved() || !player.isAlive() || blockEntity.getLevel() != player.level()
            || !(player.level() instanceof ServerLevel world)) return false;
        BlockPos at = blockEntity.getBlockPos();
        LevelChunk chunk = at.getCenter().distanceToSqr(player.position()) > 64 ? null : world.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        return chunk != null && chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK) == blockEntity;
    }

    /** What a button does; the machine is on the server and the player may use it. */
    protected boolean pressed(E machine, Player player, int button) { return false; }

    /** 0.1.11.446: buttons that carry a number: bit 24, the setting (8 bits), the change (16 bits, two's complement). */
    private static final int STEP = 1 << 24;

    /** The button that changes setting {@code setting} (0 to 255) by {@code by}. */
    public static int step(int setting, int by) { return STEP | setting << 16 | Math.clamp(by, Short.MIN_VALUE, Short.MAX_VALUE) & 0xFFFF; }

    /**
     * 0.1.11.446: a setting changes by {@code by}: one place on in a list of choices (-1: back), or so much of a number. The
     * machine's own setter keeps it in its range. The numbers of the settings are the menu's own.
     */
    protected boolean stepped(E machine, Player player, int setting, int by) { return false; }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        return blockEntity != null && !player.level().isClientSide && !player.isSpectator() && stillValid(player)
            && (button >>> 24 == 1 ? stepped(blockEntity, player, button >> 16 & 0xFF, (short) button) : pressed(blockEntity, player, button));
    }

    // ---- a server whose menu has other slots ----

    /** More stacks than this menu has slots (another version of the mod) threw in vanilla and ended the connection. */
    @Override
    public void initializeContents(int state, List<ItemStack> stacks, ItemStack carried) {
        if (stacks.size() > slots.size()) warn(stacks.size());
        super.initializeContents(state, stacks.subList(0, Math.min(stacks.size(), slots.size())), carried);
    }

    @Override
    public void setItem(int slot, int state, ItemStack stack) {
        if (slot < 0 || slot >= slots.size()) warn(slot + 1); else super.setItem(slot, state, stack);
    }

    private boolean warned;

    private void warn(int wanted) {
        if (!warned) LoggerFactory.getLogger("mio_icif/menu").warn("{} has {} slots but the server synced {}; extra slots ignored", getClass().getSimpleName(), slots.size(), wanted);
        warned = true;
    }
}
