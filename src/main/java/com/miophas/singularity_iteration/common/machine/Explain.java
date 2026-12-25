package com.miophas.singularity_iteration.common.machine;

import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

/** 0.1.11.446: the usual {@link MachineProblem}s of the machines, for their {@code explain}. */
public final class Explain {
    private Explain() {}

    /** Text keys of what a problem is about: {@code gui.mio_icif.why.about.<key>}. */
    public static Component about(String key, Object... args) { return Component.translatable("gui.mio_icif.why.about." + key, args); }

    public static Component name(ItemLike item) { return new ItemStack(item).getHoverName(); }

    public static Component name(Fluid fluid) { return new FluidStack(fluid, 1).getHoverName(); }

    /** {@code cause} about the item in {@code slot}. */
    public static MachineProblem item(Cause cause, IItemHandler items, int slot) {
        ItemStack stack = items.getStackInSlot(slot);
        MachineProblem problem = MachineProblem.of(cause).at(slot);
        return stack.isEmpty() ? problem : problem.about(stack.getHoverName());
    }

    /** The result has no room: about the first output slot that holds something. */
    public static MachineProblem outputFull(IItemHandler items, int... outputs) {
        for (int slot : outputs) if (!items.getStackInSlot(slot).isEmpty()) return item(Cause.OUTPUT_FULL, items, slot);
        return MachineProblem.of(Cause.OUTPUT_FULL).at(outputs.length > 0 ? outputs[0] : -1);
    }

    /** The input holds {@code have} items of the {@code need} that one operation takes. */
    public static MachineProblem tooFew(IItemHandler items, int slot, int need) {
        return item(Cause.TOO_FEW, items, slot).amount(items.getStackInSlot(slot).getCount(), need, Unit.ITEMS);
    }

    /** Not enough of {@code fluid} in the tank. */
    public static MachineProblem noFluid(Component fluid, long have, long need) {
        return MachineProblem.of(Cause.NO_FLUID).about(fluid).amount(have, need, Unit.MILLIBUCKETS);
    }

    /** The tank has no room for what the machine makes. */
    public static MachineProblem tankFull(FluidTank tank) {
        return MachineProblem.of(Cause.TANK_FULL).about(tank.isEmpty() ? Component.empty() : tank.getFluid().getHoverName())
            .amount(tank.getFluidAmount(), tank.getCapacity(), Unit.MILLIBUCKETS);
    }
}
