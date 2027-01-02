// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 0.1.11.469 (KINESIS): the number by which the {@link HomeLedger} knows a thing of the Armory again. It is put on when the piece is worn and
 * taken off when it lies in the Armory, so it is only on what is out. It lies in the custom data, as the repair does
 * ({@link WingmanRepair}): every version of the mod reads such an item, and everything else on it stays as it is.
 *
 * <p>Only what never stacks gets one: a stack with a number would not go together with its like any more. The number means nothing by
 * itself. It is drawn anew each time something comes, so an item that was copied with it is at most once at home.
 */
public final class HomeTag {
    private HomeTag() {}

    static final String KEY = "mio_icif_home";

    /** Whether something may carry a number: neither it nor its kind stacks. */
    static boolean numbered(int stacksTo, int kindStacksTo) { return stacksTo == 1 && kindStacksTo == 1; }

    /** A number that nothing else has, never 0. */
    static long draw() {
        long n;
        do n = ThreadLocalRandom.current().nextLong(); while (n == 0);
        return n;
    }

    /** The number in {@code data}, 0: none. */
    static long read(CompoundTag data) { return data.getLong(KEY); }

    /** The number that {@code stack} carries, 0: none. */
    public static long of(ItemStack stack) {
        CustomData data = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
        return data == null || !data.contains(KEY) ? 0 : read(data.copyTag());
    }

    /** Gives {@code stack} a new number and says which; 0: it is one of those that carry none. */
    static long put(ItemStack stack) {
        if (stack.isEmpty() || !numbered(stack.getMaxStackSize(), stack.getItem().getDefaultMaxStackSize())) return 0;
        long n = draw();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(KEY, n));
        return n;
    }

    /** 0.1.11.470 (BASTION): the number of {@code stack}, a new one when it has none yet: a gear wall keeps its place for it, in the wall and out of it. */
    public static long keep(ItemStack stack) {
        long n = of(stack);
        return n != 0 ? n : put(stack);
    }

    /** 0.1.11.480: another number than the one it has: it is a copy, and the other one was there first. */
    public static long renew(ItemStack stack) { return put(stack); }

    /** It is at home, and needs no number there. True when {@code stack} changed. */
    static boolean clear(ItemStack stack) {
        if (of(stack) == 0) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
        return true;
    }
}
