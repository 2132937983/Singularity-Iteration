package com.miophas.singularity_iteration.common.machine;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.371 (architecture audit P3): everything about one machine block in one place, so a new machine is one entry
 * instead of a block class plus lines in several central lists. {@link StandardMachineBlock} reads it; the block,
 * the machine sound and the menu check come from it. Registry IDs, block states and saved keys are as before.
 *
 * <p>Pilot: the basic and advanced processing machines ({@link com.miophas.singularity_iteration.common.machine.processing.ProcessingMachines}).
 * When it has proved itself it may move to the core API (see the architecture audit).
 *
 * @param id               the block's registry path, e.g. {@code producer/block_powder_elc}
 * @param strength         hardness and blast resistance
 * @param type             the block entity type (a supplier: the type is registered after the block)
 * @param factory          creates the block entity
 * @param ticker           the server tick of the block entity (machines do not tick on the client)
 * @param comparatorByFill the comparator reads the share of non-empty slots (the advanced machines give none)
 * @param loopSound        the running sound, or null for a silent machine
 */
public record MachineDefinition<E extends BlockEntity>(
    String id,
    float strength,
    Supplier<? extends BlockEntityType<E>> type,
    Factory<E> factory,
    BlockEntityTicker<E> ticker,
    boolean comparatorByFill,
    @Nullable Supplier<SoundEvent> loopSound) {

    @FunctionalInterface
    public interface Factory<E extends BlockEntity> {
        E create(BlockPos pos, BlockState state);
    }
}
