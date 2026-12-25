package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/** 0.1.11.446: the settings that are a list: the items of a filter or a pattern, and the names of a list in one line. */
public final class ListSettings {
    private ListSettings() {}

    /** So many entries of a list are in words, the others are a number. */
    private static final int IN_WORDS = 3;

    /**
     * The items that a filter or a pattern shows in {@code count} places; the machine does not hold them. A place shows one item,
     * thus the number of items is not saved. {@code set} gets only the places that change.
     */
    public static void items(SettingSheet out, String key, HolderLookup.Provider registries, int count, IntFunction<ItemStack> get, BiConsumer<Integer, ItemStack> set) {
        ListTag now = new ListTag();
        for (int i = 0; i < count; i++) {
            ItemStack item = get.apply(i);
            if (item.isEmpty()) continue;
            CompoundTag saved = (CompoundTag) item.copyWithCount(1).save(registries);
            saved.remove("count");
            saved.putByte("Slot", (byte) i);
            now.add(saved);
        }
        out.data(key, now, new ListTag(), saved -> {
            if (!(saved instanceof ListTag list)) return;
            ItemStack[] wanted = read(list, count, registries);
            for (int i = 0; i < count; i++) if (!ItemStack.isSameItemSameComponents(get.apply(i), wanted[i])) set.accept(i, wanted[i]);
        }, saved -> {
            List<ItemStack> kinds = new ArrayList<>();
            for (ItemStack item : read((ListTag) saved, count, registries))
                if (!item.isEmpty() && kinds.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, item))) kinds.add(item);
            return list(kinds.stream().map(ItemStack::getHoverName).toList());
        });
    }

    private static ItemStack[] read(ListTag saved, int count, HolderLookup.Provider registries) {
        ItemStack[] items = new ItemStack[count];
        Arrays.fill(items, ItemStack.EMPTY);
        for (int i = 0; i < saved.size() && i < count; i++) {
            CompoundTag one = saved.getCompound(i);
            int slot = one.contains("Slot", Tag.TAG_ANY_NUMERIC) ? one.getInt("Slot") : -1;
            if (slot >= 0 && slot < count) items[slot] = ItemStack.parse(registries, one).map(item -> item.copyWithCount(1)).orElse(ItemStack.EMPTY);
        }
        return items;
    }

    /** At most three of {@code names} and how many more there are; a dash without any. */
    public static Component list(List<? extends Component> names) {
        if (names.isEmpty()) return Component.literal("\u2014");
        MutableComponent text = Component.empty();
        for (int i = 0; i < Math.min(IN_WORDS, names.size()); i++) {
            if (i > 0) text.append(", ");
            text.append(names.get(i));
        }
        if (names.size() > IN_WORDS) text.append(" +" + (names.size() - IN_WORDS));
        return text;
    }
}
