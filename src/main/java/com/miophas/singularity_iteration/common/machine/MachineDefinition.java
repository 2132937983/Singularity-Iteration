package com.miophas.singularity_iteration.common.machine;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.371 (architecture audit P3): everything about one machine block in one place, so a new machine is one entry
 * instead of a block class plus lines in several central lists. {@link StandardMachineBlock} reads it; the block,
 * the machine sound and the menu check come from it. Registry IDs, block states and saved keys are as before.
 *
 * <p>Start with {@link #of} and add what the machine needs: {@link #comparator}, {@link #sound}, {@link #menu},
 * {@link #noMenu}, {@link #openedWithPos}, {@link #states}, {@link #noStates}, {@link #sixWay}, {@link #spilling}. 0.1.11.376: the comparator is a formula per machine (was: filled slots or none),
 * and the menu can be built by the definition, be absent, or be opened with the block position.
 *
 * @param id         the block's registry path, e.g. {@code producer/block_powder_elc}
 * @param strength   hardness (the registry entry gives the blast resistance)
 * @param type       the block entity type (a supplier: the type is registered after the block)
 * @param factory    creates the block entity
 * @param ticker     the server tick of the block entity (machines do not tick on the client)
 * @param comparator the comparator signal 0..15, or null for none
 * @param loopSound  the running sound, or null when the machine sound table gives it (or the machine is silent)
 * @param menu       the menu a click opens, or null when a click does nothing
 * @param sendsPos   the menu is opened with the block position (menus whose client side reads it)
 * @param states     the on/off block states besides facing, all off at first (0.1.11.377; default {@code lit})
 * @param facing     the facing state: horizontal, or all six directions (0.1.11.379, {@link #sixWay})
 * @param spills     the items dropped when the block is removed, or null for what the base block finds (0.1.11.379)
 */
public record MachineDefinition<E extends BlockEntity>(
    String id,
    float strength,
    Supplier<? extends BlockEntityType<E>> type,
    Factory<E> factory,
    BlockEntityTicker<E> ticker,
    @Nullable Comparator<E> comparator,
    @Nullable Supplier<SoundEvent> loopSound,
    @Nullable Menu<E> menu,
    boolean sendsPos,
    java.util.List<net.minecraft.world.level.block.state.properties.BooleanProperty> states,
    DirectionProperty facing,
    @Nullable Spill<E> spills) {

    @FunctionalInterface
    public interface Factory<E extends BlockEntity> {
        E create(BlockPos pos, BlockState state);
    }

    /** The comparator signal of a placed machine, 0..15. */
    @FunctionalInterface
    public interface Comparator<E extends BlockEntity> {
        int signal(E machine);
    }

    /** The menu of a placed machine, or null when it has none now. */
    @FunctionalInterface
    public interface Menu<E extends BlockEntity> {
        @Nullable MenuProvider provider(E machine);
    }

    /** The items of a machine that drop when its block is removed. */
    @FunctionalInterface
    public interface Spill<E extends BlockEntity> {
        IItemHandler items(E machine);
    }

    /** A machine whose block entity is its own menu, with no comparator signal and no loop sound of its own. */
    public static <E extends BlockEntity> MachineDefinition<E> of(String id, float strength,
            Supplier<? extends BlockEntityType<E>> type, Factory<E> factory, BlockEntityTicker<E> ticker) {
        return new MachineDefinition<>(id, strength, type, factory, ticker, null, null,
            machine -> machine instanceof MenuProvider provider ? provider : null, false, java.util.List.of(StandardMachineBlock.LIT),
            StandardMachineBlock.FACING, null);
    }

    public MachineDefinition<E> comparator(Comparator<E> signal) {
        return new MachineDefinition<>(id, strength, type, factory, ticker, signal, loopSound, menu, sendsPos, states, facing, spills);
    }

    public MachineDefinition<E> sound(Supplier<SoundEvent> loop) {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loop, menu, sendsPos, states, facing, spills);
    }

    public MachineDefinition<E> menu(Menu<E> opens) {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, opens, sendsPos, states, facing, spills);
    }

    public MachineDefinition<E> noMenu() {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, null, sendsPos, states, facing, spills);
    }

    public MachineDefinition<E> openedWithPos() {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, menu, true, states, facing, spills);
    }

    /** No on/off state: the block has only its facing. */
    public MachineDefinition<E> noStates() {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, menu, sendsPos, java.util.List.of(), facing, spills);
    }

    /** Uses these on/off states instead of {@code lit}. */
    public MachineDefinition<E> states(net.minecraft.world.level.block.state.properties.BooleanProperty... on) {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, menu, sendsPos, java.util.List.of(on), facing, spills);
    }

    /** The machine can face up and down too; placed, its front is toward the player's look. */
    public MachineDefinition<E> sixWay() {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, menu, sendsPos, states, BlockStateProperties.FACING, spills);
    }

    /** Drops these items on removal: for a block entity whose inventory the base block does not find by its kind. */
    public MachineDefinition<E> spilling(Spill<E> items) {
        return new MachineDefinition<>(id, strength, type, factory, ticker, comparator, loopSound, menu, sendsPos, states, facing, items);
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

    /** The menu of {@code entity} when it is this machine's block entity, else null. */
    public @Nullable MenuProvider menuOf(@Nullable BlockEntity entity) {
        E machine = machine(entity);
        return machine == null || menu == null ? null : menu.provider(machine);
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
