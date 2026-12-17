package com.miophas.singularity_iteration.core.runtime.machine.builder;

import com.miophas.singularity_iteration.core.api.machine.builder.IGeneratorBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IHeatMachineBuilder;
import com.miophas.singularity_iteration.core.api.machine.builder.IKineticMachineBuilder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

/**
 * The callbacks that the generator, heat and kinetic builders take, by block entity type (0.1.11.386). The base classes of
 * {@code core.prefab} run them on the server. Before, the builders took them and nothing ever ran them.
 */
public record MachineEvents(
        @Nullable IGeneratorBuilder.GenerationCallback generationStart,
        @Nullable IGeneratorBuilder.GenerationCallback generate,
        @Nullable IGeneratorBuilder.FuelConsumeCallback fuel,
        @Nullable IHeatMachineBuilder.HeatCallback heat,
        @Nullable IHeatMachineBuilder.OverheatCallback overheat,
        @Nullable IKineticMachineBuilder.KineticCallback kinetic,
        @Nullable IKineticMachineBuilder.RotorBreakCallback rotorBreak) {

    private static final Map<BlockEntityType<?>, MachineEvents> BY_TYPE = new ConcurrentHashMap<>();
    private static final MachineEvents NONE = new MachineEvents(null, null, null, null, null, null, null);

    static void register(BlockEntityType<?> type, MachineEvents events) {
        if (events.equals(NONE)) BY_TYPE.remove(type);
        else BY_TYPE.put(type, events);
    }

    private static MachineEvents of(BlockEntity be) {
        return BY_TYPE.isEmpty() || be.getLevel() == null || be.getLevel().isClientSide ? NONE : BY_TYPE.getOrDefault(be.getType(), NONE);
    }

    /** A generator made {@code amount} EU this tick; {@code first}: it made none in the tick before. */
    public static void generated(BlockEntity be, long amount, boolean first) {
        MachineEvents e = of(be);
        if (first && e.generationStart != null) e.generationStart.onGenerate(be.getLevel(), be.getBlockPos(), amount);
        if (e.generate != null && amount > 0) e.generate.onGenerate(be.getLevel(), be.getBlockPos(), amount);
    }

    /** A generator took one {@code fuel} that burns for {@code ticks}. */
    public static void fuelUsed(BlockEntity be, ItemStack fuel, int ticks) {
        MachineEvents e = of(be);
        if (e.fuel != null) e.fuel.onFuelConsume(be.getLevel(), be.getBlockPos(), fuel, ticks);
    }

    /** A heat machine made {@code amount} HU. */
    public static void heated(BlockEntity be, long amount) {
        MachineEvents e = of(be);
        if (e.heat != null && amount > 0) e.heat.onHeatGenerate(be.getLevel(), be.getBlockPos(), amount);
    }

    /** A heat machine became too hot. */
    public static void overheated(BlockEntity be, long stored, long max) {
        MachineEvents e = of(be);
        if (e.overheat != null) e.overheat.onOverheat(be.getLevel(), be.getBlockPos(), stored, max);
    }

    /** A kinetic machine made {@code amount} KU. */
    public static void turned(BlockEntity be, long amount) {
        MachineEvents e = of(be);
        if (e.kinetic != null && amount > 0) e.kinetic.onKineticGenerate(be.getLevel(), be.getBlockPos(), amount);
    }

    /** The rotor of a kinetic machine broke; {@code rotor} is what it was. */
    public static void rotorBroke(BlockEntity be, ItemStack rotor) {
        MachineEvents e = of(be);
        if (e.rotorBreak != null) e.rotorBreak.onRotorBreak(be.getLevel(), be.getBlockPos(), rotor);
    }
}
