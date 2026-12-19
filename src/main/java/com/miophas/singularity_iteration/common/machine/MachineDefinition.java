package com.miophas.singularity_iteration.common.machine;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.371 (architecture audit P3): what one machine is, in one place: its block entity, server tick, title, menu,
 * states, comparator signal and sound. {@link StandardMachineBlock} reads it. The registry path and the hardness are only
 * in the block registration (0.1.11.415; they were here a second time).
 *
 * <p>Start with {@link #of} and add what the machine needs. The methods change this definition and return it: call them
 * only where the machine tables are written.
 *
 * <p>0.1.11.415: the title and the menu are here ({@link #menu}), and the block entity asks its block for them
 * ({@code MachineMenuBlock}); a machine that names none here answers with its block entity's own ones.
 */
public final class MachineDefinition<E extends BlockEntity> {
    /** The comparator signal of a placed machine, 0..15. */
    @FunctionalInterface
    public interface Comparator<E extends BlockEntity> {
        int signal(E machine);
    }

    /** Makes the menu of a placed machine on the server; normally the menu's constructor. */
    @FunctionalInterface
    public interface Menu<E extends BlockEntity> {
        AbstractContainerMenu create(int id, Inventory inventory, E machine);
    }

    /** The items of a machine that drop when its block is removed. */
    @FunctionalInterface
    public interface Spill<E extends BlockEntity> {
        IItemHandler items(E machine);
    }

    private final Supplier<? extends BlockEntityType<E>> type;
    private final BlockEntityTicker<E> ticker;
    private @Nullable String title;
    private @Nullable Menu<E> menu;
    private boolean opens = true, sendsPos;
    private @Nullable Comparator<E> comparator;
    private @Nullable Supplier<SoundEvent> loopSound;
    private List<BooleanProperty> states = List.of(StandardMachineBlock.LIT);
    private DirectionProperty facing = StandardMachineBlock.FACING;
    private @Nullable Spill<E> spills;

    private MachineDefinition(Supplier<? extends BlockEntityType<E>> type, BlockEntityTicker<E> ticker) {
        this.type = type;
        this.ticker = ticker;
    }

    /** A machine with a {@code lit} state that faces four ways; its tick runs on the server only. */
    public static <E extends BlockEntity> MachineDefinition<E> of(Supplier<? extends BlockEntityType<E>> type, BlockEntityTicker<E> ticker) {
        return new MachineDefinition<>(type, ticker);
    }

    /** Its screen title (a translation key) and the menu a click opens. */
    public MachineDefinition<E> menu(String titleKey, Menu<E> opened) {
        title = titleKey;
        menu = opened;
        return this;
    }

    /** A title, but no menu. */
    public MachineDefinition<E> title(String titleKey) {
        title = titleKey;
        return this;
    }

    /** A click does nothing. */
    public MachineDefinition<E> noMenu() {
        opens = false;
        return this;
    }

    /** The menu is opened with the block position: for menus whose client side reads it. */
    public MachineDefinition<E> openedWithPos() {
        sendsPos = true;
        return this;
    }

    public MachineDefinition<E> comparator(Comparator<E> signal) {
        comparator = signal;
        return this;
    }

    /** The running sound; without it the machine sound table gives one, or the machine is silent. */
    public MachineDefinition<E> sound(Supplier<SoundEvent> loop) {
        loopSound = loop;
        return this;
    }

    /** No on/off state: the block has only its facing. */
    public MachineDefinition<E> noStates() {
        states = List.of();
        return this;
    }

    /** Uses these on/off states, all off at first, instead of {@code lit}. */
    public MachineDefinition<E> states(BooleanProperty... on) {
        states = List.of(on);
        return this;
    }

    /** The machine can face up and down too; placed, its front is toward the player's look. */
    public MachineDefinition<E> sixWay() {
        facing = BlockStateProperties.FACING;
        return this;
    }

    /** Drops these items on removal: for a block entity whose inventory the base block does not find by its kind. */
    public MachineDefinition<E> spilling(Spill<E> items) {
        spills = items;
        return this;
    }

    public Supplier<? extends BlockEntityType<E>> type() { return type; }
    public BlockEntityTicker<E> ticker() { return ticker; }
    /** False when a click does nothing. */
    public boolean opens() { return opens; }
    public boolean sendsPos() { return sendsPos; }
    public @Nullable Comparator<E> comparator() { return comparator; }
    public @Nullable Supplier<SoundEvent> loopSound() { return loopSound; }
    public List<BooleanProperty> states() { return states; }
    public DirectionProperty facing() { return facing; }

    /** The block registered for this machine (0.1.11.415: looked up from its block entity type). */
    public Block block() {
        return type.get().getValidBlocks().iterator().next();
    }

    /** The registry path of {@link #block}, e.g. {@code producer/block_powder_elc}. */
    public String id() {
        return BuiltInRegistries.BLOCK.getKey(block()).getPath();
    }

    /** The items {@code entity} drops on removal when this definition names them, else null. */
    public @Nullable IItemHandler spillsOf(@Nullable BlockEntity entity) {
        E machine = machine(entity);
        return machine == null || spills == null ? null : spills.items(machine);
    }

    /** The comparator signal of {@code entity} when it is this machine's block entity, else 0. */
    public int signalOf(@Nullable BlockEntity entity) {
        E machine = machine(entity);
        return machine == null || comparator == null ? 0 : comparator.signal(machine);
    }

    /** What a click on {@code entity} opens when it is this machine's block entity, else null. */
    public @Nullable MenuProvider menuOf(@Nullable BlockEntity entity) {
        return opens && machine(entity) instanceof MenuProvider provider ? provider : null;
    }

    /** The title named here, or null. */
    @Nullable Component title() {
        return title == null ? null : Component.translatable(title);
    }

    /** A new menu for {@code entity}, or null when this definition makes none for it. */
    @Nullable AbstractContainerMenu create(int id, Inventory inventory, BlockEntity entity) {
        E machine = machine(entity);
        return machine == null || menu == null ? null : menu.create(id, inventory, machine);
    }

    @SuppressWarnings("unchecked")
    private @Nullable E machine(@Nullable BlockEntity entity) {
        return entity != null && entity.getType() == type.get() ? (E) entity : null;
    }

    /** {@code max} times the share of non-empty slots, rounded down (0 for a handler with no slots). */
    public static int filledSlots(IItemHandler items, int max) {
        int slots = items.getSlots(), filled = 0;
        for (int i = 0; i < slots; i++) if (!items.getStackInSlot(i).isEmpty()) filled++;
        return slots == 0 ? 0 : filled * max / slots;
    }
}
