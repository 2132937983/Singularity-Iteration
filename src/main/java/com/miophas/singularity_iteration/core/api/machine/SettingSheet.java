package com.miophas.singularity_iteration.core.api.machine;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * <b>EN:</b> The settings of one machine that a player may copy to another one (0.1.11.446). A block entity names each of them once
 * in {@code StatefulBlockEntity#settings}; copy, compare, paste, reset and undo follow from it. A setting is a choice of the player:
 * never put items, energy, fluids, progress, an owner, access rights or a link to a place in it. The key of a setting is its
 * translation key too, and it means the same thing on every machine that has it, thus a setting moves between different machines.
 * <p><b>ZH:</b> 一台机器上允许玩家复制到另一台的设置。方块实体在 {@code StatefulBlockEntity#settings} 里把每项只写一遍，
 * 复制、对比、粘贴、恢复默认和撤销都由它得出。设置只能是玩家的选择：不得放入物品、能量、流体、进度、所有者、权限或指向某处的绑定。
 * 键同时是翻译键，在所有拥有它的机器上含义相同，因此同一项设置可以在不同机器之间传递。
 * <p><b>JA:</b> 他の機械へ写してよい設定の一覧。ブロックエンティティが {@code StatefulBlockEntity#settings} に一度だけ書き、
 * コピー、比較、貼り付け、初期化、取り消しはここから決まる。アイテム、エネルギー、液体、進捗、所有者、権限、場所へのリンクは
 * 入れてはならない。キーは翻訳キーを兼ね、どの機械でも同じ意味を持つ。
 */
public final class SettingSheet {

    /**
     * One setting as it is now.
     *
     * @param key the translation key of its name, for example {@code setting.mio_icif.priority}
     * @param value the value now
     * @param initial the value of a new machine
     * @param write takes a value; it must accept any value of the right kind and correct what is out of range
     * @param show a value in words
     */
    public record Setting(String key, Tag value, Tag initial, Consumer<Tag> write, Function<Tag, Component> show) {
        public Component name() { return Component.translatable(key); }

        /** {@code value} in words; a value of another kind (from an older version) shows as a question mark. */
        public Component shown(Tag value) {
            try {
                return show.apply(value);
            } catch (RuntimeException otherKind) {
                return Component.literal("?");
            }
        }
    }

    private final Map<String, Setting> settings = new LinkedHashMap<>();

    /** On or off. */
    public SettingSheet flag(String key, boolean now, boolean initial, Consumer<Boolean> set) {
        return add(key, ByteTag.valueOf(now), ByteTag.valueOf(initial), number(n -> set.accept(n.byteValue() != 0)),
            t -> Component.translatable(((NumericTag) t).getAsByte() != 0 ? "options.on" : "options.off"));
    }

    /** One of {@code count} choices (0 to count - 1). A value that is no choice of this machine changes nothing. */
    public SettingSheet choice(String key, int now, int initial, int count, IntConsumer set, IntFunction<Component> show) {
        return add(key, IntTag.valueOf(now), IntTag.valueOf(initial), number(n -> {
            if (n.intValue() >= 0 && n.intValue() < count) set.accept(n.intValue());
        }), t -> show.apply(((NumericTag) t).getAsInt()));
    }

    /** A number from {@code min} to {@code max}; a value outside is moved to the nearest end. */
    public SettingSheet number(String key, long now, long initial, long min, long max, LongConsumer set, LongFunction<Component> show) {
        return add(key, LongTag.valueOf(now), LongTag.valueOf(initial), number(n -> set.accept(Math.max(min, Math.min(max, n.longValue())))),
            t -> show.apply(((NumericTag) t).getAsLong()));
    }

    /** Anything else, as NBT: a filter list, the faces of a block. {@code set} must check what it gets. */
    public SettingSheet data(String key, Tag now, Tag initial, Consumer<Tag> set, Function<Tag, Component> show) {
        return add(key, now, initial, set, show);
    }

    /** Takes a setting out that a base class names but that does nothing on this machine. */
    public SettingSheet without(String key) {
        settings.remove(key);
        return this;
    }

    private SettingSheet add(String key, Tag now, Tag initial, Consumer<Tag> write, Function<Tag, Component> show) {
        settings.put(key, new Setting(key, now, initial, write, show));
        return this;
    }

    private static Consumer<Tag> number(Consumer<Number> set) {
        return t -> { if (t instanceof NumericTag n) set.accept(n.getAsNumber()); };
    }

    public Collection<Setting> all() { return Collections.unmodifiableCollection(settings.values()); }

    @Nullable
    public Setting get(String key) { return settings.get(key); }

    public boolean isEmpty() { return settings.isEmpty(); }
}
