package com.miophas.singularity_iteration.common.armory;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 0.1.11.307 (wingman audit S5, decision three): the repair after a suit was shot down travels with its gear. Each piece
 * carries the game time its repair ends, so moving the pieces to another suit row, wearing them and sending them out again,
 * or keeping them in the inventory does not skip it. The Armory reads the stamps of each suit.
 */
public final class WingmanRepair {
    private WingmanRepair() {}

    static final String KEY = "mio_icif_repair_until";

    /** Stamps {@code stack} as repaired until game time {@code until} (keeps a later stamp). */
    public static void stamp(ItemStack stack, long until) {
        if (stack.isEmpty() || until <= until(stack)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(KEY, until));
    }

    /** Game time the repair of {@code stack} ends (0: none). */
    public static long until(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return 0;
        return data.copyTag().getLongOr(KEY, 0L);
    }

    /** Ticks left of the repair of {@code stack} at game time {@code now} (0: ready). */
    public static int left(ItemStack stack, long now) {
        long left = until(stack) - now;
        return left > 0 ? (int) Math.min(Integer.MAX_VALUE, left) : 0;
    }

    /** Removes an expired stamp; true when {@code stack} changed. */
    public static boolean clearExpired(ItemStack stack, long now) {
        long until = until(stack);
        if (until == 0 || until > now) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
        return true;
    }

    /** The longest repair left among {@code pieces} at {@code now}. */
    public static int left(Iterable<ItemStack> pieces, long now) {
        int most = 0;
        for (ItemStack s : pieces) most = Math.max(most, left(s, now));
        return most;
    }
}
