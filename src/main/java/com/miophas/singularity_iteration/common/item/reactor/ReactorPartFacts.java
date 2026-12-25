package com.miophas.singularity_iteration.common.item.reactor;

import com.miophas.singularity_iteration.common.item.component.FuelRodDurability;
import com.miophas.singularity_iteration.common.item.component.ReactorComponentData;
import com.miophas.singularity_iteration.common.reactor.ReactorInventory;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet.Sense;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet.Unit;
import com.miophas.singularity_iteration.core.runtime.reactor.FluidReactorCycle;
import com.miophas.singularity_iteration.core.runtime.reactor.ReactorCycle;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: what a reactor part can do, from the table that the reactor itself calculates with ({@link ReactorInventory}), and what is
 * left of a used one. Before, each part printed the numbers of its own class: a Component Heat Vent said "0 / 0 HU; 0 HU / 20 ticks".
 */
final class ReactorPartFacts {
    private ReactorPartFacts() {}

    private static final String K = "spec.mio_icif.part.", STATE = "tooltip.mio_icif.part.";
    /** The reactor works once in this time, so a figure for one cycle is a figure for one second. */
    private static final int CYCLE_TICKS = 20;
    private static final int COLD_HULL = 0, ANY_HULL = 10_000;
    /** From this share of its heat a part is marked: soon it melts. */
    private static final double HOT = 0.75;

    static void specs(ItemStack stack, SpecSheet out) {
        ReactorCycle.Profile p = ReactorInventory.profile(stack);
        if (p == null) return;
        switch (p.kind()) {
            case FUEL -> {
                int pulses = ReactorCycle.selfPulses(p.cells());
                out.main(K + "alone_eu", ReactorCycle.fuelEnergy(p.cells(), pulses, p.mox(), COLD_HULL, ANY_HULL) * p.euFactor(), Unit.EU_PER_TICK,
                    p.mox() ? Sense.FROM : Sense.EXACTLY);
                out.main(K + "alone_heat", (double) p.cells() * Math.round(ReactorCycle.fuelHeat(1, pulses) * p.heatFactor()), Unit.HU_PER_SECOND);
                life(out, ReactorInventory.fuelLife(stack));
            }
            case CELL, CONDENSATOR -> out.main(K + "capacity", p.capacity(), Unit.HU);
            case VENT, STEAM_VENT -> {
                out.main(K + "vents", p.selfCooling(), Unit.HU_PER_SECOND);
                if (p.kind() == ReactorCycle.Kind.STEAM_VENT)
                    out.main(K + "steam", p.selfCooling() * (double) FluidReactorCycle.HU_OUTPUT_MODIFIER / CYCLE_TICKS, Unit.MILLIBUCKETS_PER_TICK, Sense.UP_TO);
                if (p.hullCooling() > 0) out.main(K + "from_hull", p.hullCooling(), Unit.HU_PER_SECOND);
                out.detail(K + "capacity", p.capacity(), Unit.HU);
            }
            case COMPONENT_VENT -> out.main(K + "vents_each", p.selfCooling(), Unit.HU_PER_SECOND);
            case EXCHANGER -> {
                if (p.adjacentExchange() > 0) out.main(K + "swap_part", p.adjacentExchange(), Unit.HU_PER_SECOND, Sense.UP_TO);
                if (p.hullExchange() > 0) out.main(K + "swap_hull", p.hullExchange(), Unit.HU_PER_SECOND, Sense.UP_TO);
                out.detail(K + "capacity", p.capacity(), Unit.HU);
            }
            case REFLECTOR -> out.main(K + "pulses", p.capacity() == 0 ? Long.MAX_VALUE : p.capacity(), Unit.COUNT);
            case PLATING -> {
                out.words(K + "hull", Component.literal("+" + Quantity.exact(p.extraHull()) + " HU"), true);
                out.words(K + "blast", Component.literal("−" + p.explosionReduction() + "%"), true);
            }
            case HEATPACK -> {
                out.main(K + "heats_each", p.selfCooling(), Unit.HU_PER_SECOND);
                out.main(K + "heats_until", p.capacity(), Unit.HU);
            }
            case LITHIUM, ISOTOPE -> {
                becomes(out, stack);
                out.detail(K + "breeding", p.capacity(), Unit.COUNT);
            }
            case NEUTRON_SOURCE -> {
                life(out, p.capacity());
                if (p.selfCooling() > 0) out.detail(K + "decay_heat", p.selfCooling(), Unit.HU_PER_SECOND);
                becomes(out, stack);
            }
            case INERT -> { }
        }
    }

    private static void life(SpecSheet out, int cycles) { out.main(K + "life", (double) cycles * CYCLE_TICKS, Unit.TICKS); }

    private static void becomes(SpecSheet out, ItemStack stack) {
        var product = ReactorInventory.product(stack);
        if (product != null) out.words(K + "becomes", BuiltInRegistries.ITEM.get(product).getDescription(), true);
    }

    /** What is left of a used part; null for a new one, and for a part that does not wear. */
    static @Nullable Component state(ItemStack stack) {
        ReactorCycle.Profile p = ReactorInventory.profile(stack);
        if (p == null) return null;
        FuelRodDurability fuel = stack.get(mio_icif_data_components.FUEL_ROD_DURABILITY.get());
        if (p.kind() == ReactorCycle.Kind.FUEL) return fuel == null || fuel.remainingUses() >= fuel.maxUses() ? null : left(fuel.remainingUses(), fuel.maxUses());
        ReactorComponentData data = stack.get(mio_icif_data_components.REACTOR_COMPONENT_DATA.get());
        if (data == null || data.storedValue() <= 0 || data.maxValue() <= 0) return null;
        int stored = data.storedValue(), most = data.maxValue();
        if (p.kind() == ReactorCycle.Kind.NEUTRON_SOURCE) return left(most - stored, most);
        if (p.kind() == ReactorCycle.Kind.REFLECTOR)
            return Component.translatable(STATE + "pulses", Quantity.exact(most - stored), Quantity.percent(most - stored, most)).withStyle(ChatFormatting.GREEN);
        if (p.breeding()) return Component.translatable(STATE + "bred", Quantity.percent(stored, most)).withStyle(ChatFormatting.GREEN);
        return Component.translatable(STATE + "heat", Quantity.exactOf(stored, most, "HU"), Quantity.percent(stored, most))
            .withStyle(stored >= most * HOT ? ChatFormatting.RED : ChatFormatting.GOLD);
    }

    private static MutableComponent left(int cycles, int of) {
        return Component.translatable(STATE + "left", Quantity.ticks((double) cycles * CYCLE_TICKS), Quantity.percent(cycles, of)).withStyle(ChatFormatting.GREEN);
    }
}
