// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.canner;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.canning.CanningRecipeInput;
import com.miophas.singularity_iteration.common.recipe.canner.canning.DynamicCanningRecipe;
import com.miophas.singularity_iteration.common.recipe.canner.mix.MixRecipe;
import com.miophas.singularity_iteration.common.util.FluidContainerSlots;
import com.miophas.singularity_iteration.core.api.item.IFluidCellItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.420: one operation of the canner, worked out from copies: what it takes from the slots and the input tank, and what
 * it gives to the output slot and the output tank. The machine can work when there is one that {@link #fits}, and its end is
 * {@link #commit}. Each mode used to have these rules twice, once to ask and once to do.
 *
 * @param containers items it takes from the container slot
 * @param materials items it takes from the material slot
 * @param made what goes into the output slot, or empty
 * @param drained what leaves the input tank, or empty
 * @param poured what goes into the output tank, or empty
 * @param refill the drained fluid goes into the CF sprayer in the material slot
 */
record CannerOperation(int containers, int materials, ItemStack made, FluidStack drained, FluidStack poured, boolean refill) {
    /** A bucket is filled and emptied whole; the CF sprayer asks for this much at a time. */
    private static final int BUCKET = 1000;

    // ------------------------------------------------------------------ one planner for each mode (null: not possible)

    static @Nullable CannerOperation canning(Object recipe, CanningRecipeInput input, HolderLookup.Provider registries) {
        ItemStack made;
        int cans = 1;
        if (recipe instanceof DynamicCanningRecipe counted) {
            cans = counted.getRequiredCanCount(input);
            made = counted.assemble(input, registries);
        } else if (recipe instanceof CanningRecipe written) {
            made = written.assemble(input, registries);
        } else {
            return null;
        }
        if (made.isEmpty() || cans <= 0 || input.inputCan().getCount() < cans || input.material().isEmpty()) return null;
        return new CannerOperation(cans, 1, made, FluidStack.EMPTY, FluidStack.EMPTY, false);
    }

    static @Nullable CannerOperation emptying(ItemStack container) {
        FluidStack content = content(container);
        // a bucket that gives only a part of its fluid stays
        if (content.isEmpty() || container.getItem() instanceof BucketItem && content.getAmount() < BUCKET) return null;
        ItemStack left = emptied(container);
        // 0.1.10.6: a container of another mod may be used up; buckets and cells always leave one
        if (left.isEmpty() && known(container)) return null;
        return new CannerOperation(1, 0, left.copyWithCount(Math.min(1, left.getCount())), FluidStack.EMPTY, content, false);
    }

    static @Nullable CannerOperation filling(ItemStack container, FluidStack fluid) {
        if (fluid.isEmpty()) return null;
        ItemStack full;
        FluidStack taken;
        if (container.getItem() instanceof IFluidCellItem cell) {
            FluidStack held = cell.getFluid(container);
            int amount = Math.min(cell.getCapacity() - held.getAmount(), fluid.getAmount());
            if (amount <= 0 || cell.isFull(container) || !cell.canHoldFluid(fluid.getFluid())
                || !held.isEmpty() && held.getFluid() != fluid.getFluid()) return null;
            full = container.copyWithCount(1);
            taken = new FluidStack(fluid.getFluid(), amount);
            if (cell.fill(full, taken, true) < amount || cell.fill(full, taken, false) < amount) return null;
        } else if (container.is(Items.BUCKET) && fluid.getAmount() >= BUCKET) {
            Item bucket = fluid.getFluid().getBucket();
            if (bucket == null || bucket == Items.BUCKET || bucket == Items.AIR) return null;
            full = new ItemStack(bucket);
            taken = new FluidStack(fluid.getFluid(), BUCKET);
        } else {
            return null;
        }
        return new CannerOperation(1, 0, full, taken, FluidStack.EMPTY, false);
    }

    /** Construction foam from the tank into a CF sprayer, as in IC2. */
    static @Nullable CannerOperation refilling(CFSprayerItem sprayer, ItemStack stack, FluidStack fluid) {
        if (fluid.getFluid() != mio_icif_fluids.CONSTRUCTIONFOAM.get() || fluid.getAmount() < BUCKET) return null;
        int amount = sprayer.fillFluid(stack.copy(), new FluidStack(fluid.getFluid(), BUCKET));
        return amount <= 0 ? null : new CannerOperation(0, 0, ItemStack.EMPTY, new FluidStack(fluid.getFluid(), amount), FluidStack.EMPTY, true);
    }

    /** As IC2's enriching: the product goes into the container first, what is left into the output tank. The container may be missing. */
    static @Nullable CannerOperation mixing(MixRecipe recipe, ItemStack container) {
        FluidStack needed = recipe.getInputFluid(), rest = recipe.getResultFluid().copy();
        if (needed.isEmpty() || rest.isEmpty()) return null;
        ItemStack made = ItemStack.EMPTY, one = container.copyWithCount(Math.min(1, container.getCount()));
        IFluidHandlerItem handler = one.isEmpty() ? null : one.getCapability(Capabilities.FluidHandler.ITEM);
        int taken = handler == null ? 0 : handler.fill(rest.copy(), FluidAction.SIMULATE);
        if (taken > 0) {
            ItemStack before = one.copy();
            handler.fill(rest.copyWithAmount(taken), FluidAction.EXECUTE);
            rest.shrink(taken);
            // a container that is as it was gives no item
            if (!ItemStack.isSameItemSameComponents(handler.getContainer(), before)) made = handler.getContainer();
        }
        return new CannerOperation(made.isEmpty() ? 0 : 1, recipe.getMaterialCount(), made, needed, rest, false);
    }

    // ------------------------------------------------------------------ several at once

    /** How many of these in a row, at most {@code max}, the slots and the tanks allow; it fits once. */
    int repeats(int max, ItemStack container, ItemStack material, ItemStack output, FluidTank in, FluidTank out) {
        if (refill) return 1;   // the sprayer says each time how much it takes
        int n = max;
        if (containers > 0) n = Math.min(n, container.getCount() / containers);
        if (materials > 0) n = Math.min(n, material.getCount() / materials);
        if (!made.isEmpty()) n = Math.min(n, (made.getMaxStackSize() - output.getCount()) / made.getCount());
        if (!drained.isEmpty()) n = Math.min(n, in.getFluidAmount() / drained.getAmount());
        if (!poured.isEmpty()) n = Math.min(n, (out.getCapacity() - out.getFluidAmount()) / poured.getAmount());
        return Math.max(1, n);
    }

    CannerOperation times(int n) {
        return n == 1 ? this : new CannerOperation(containers * n, materials * n, made.copyWithCount(made.getCount() * n),
            drained.copyWithAmount(drained.getAmount() * n), poured.copyWithAmount(poured.getAmount() * n), false);
    }

    // ------------------------------------------------------------------ the end of the operation

    /** Whether the output slot and both tanks allow it now. */
    boolean fits(ItemStack output, FluidTank in, FluidTank out) {
        boolean room = made.isEmpty() || (output.isEmpty() ? made.getCount() <= made.getMaxStackSize()
            : ItemStack.isSameItemSameComponents(output, made) && output.getCount() + made.getCount() <= output.getMaxStackSize());
        return room && (drained.isEmpty() || same(in.drain(drained, FluidAction.SIMULATE), drained))
            && (poured.isEmpty() || out.fill(poured, FluidAction.SIMULATE) >= poured.getAmount());
    }

    /**
     * Does it: all of it, or nothing when a tank or the sprayer takes another amount than it said. The fluids go first, since
     * only they can refuse; the caller then takes and gives the items.
     */
    boolean commit(FluidTank in, FluidTank out, ItemStack material) {
        FluidStack inBefore = in.getFluid().copy(), outBefore = out.getFluid().copy();
        if ((drained.isEmpty() || same(in.drain(drained, FluidAction.EXECUTE), drained))
            && (poured.isEmpty() || out.fill(poured, FluidAction.EXECUTE) == poured.getAmount())
            && (!refill || material.getItem() instanceof CFSprayerItem sprayer && sprayer.fillFluid(material, drained) == drained.getAmount())) return true;
        in.setFluid(inBefore);
        out.setFluid(outBefore);
        return false;
    }

    private static boolean same(FluidStack got, FluidStack wanted) {
        return !got.isEmpty() && got.getFluid() == wanted.getFluid() && got.getAmount() == wanted.getAmount();
    }

    // ------------------------------------------------------------------ containers

    /** Buckets and fluid cells are known by type; others are asked through the fluid capability. */
    private static boolean known(ItemStack container) {
        return container.getItem() instanceof BucketItem || container.getItem() instanceof IFluidCellItem;
    }

    private static FluidStack content(ItemStack container) {
        if (container.isEmpty()) return FluidStack.EMPTY;
        if (container.getItem() instanceof BucketItem) {
            IFluidHandlerItem handler = container.getCapability(Capabilities.FluidHandler.ITEM);
            return handler == null ? FluidStack.EMPTY : handler.drain(BUCKET, FluidAction.SIMULATE);
        }
        return container.getItem() instanceof IFluidCellItem cell ? cell.getFluid(container) : FluidContainerSlots.peek(container);
    }

    /** What is left of one container after it gave its fluid. */
    private static ItemStack emptied(ItemStack container) {
        if (container.getItem() instanceof BucketItem) return new ItemStack(Items.BUCKET);
        if (container.getItem() instanceof IFluidCellItem cell) return cell.getEmptyContainer(container);
        IFluidHandlerItem handler = container.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        return handler == null || handler.drain(Integer.MAX_VALUE, FluidAction.EXECUTE).isEmpty() ? ItemStack.EMPTY : handler.getContainer();
    }
}
