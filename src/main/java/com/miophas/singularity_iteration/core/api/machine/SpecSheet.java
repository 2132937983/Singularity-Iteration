package com.miophas.singularity_iteration.core.api.machine;

import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * <b>EN:</b> The technical data of a machine as it leaves the workshop: new, without upgrades (0.1.11.446). A block entity writes each
 * figure once in {@code StatefulBlockEntity#specs}, read from the same constants that its work uses; the item tooltip and the
 * {@code <SiSpecs>} table of the handbook show it. Never write a figure in a text that can stand here. The block entity has no level
 * while it is asked.
 * <p><b>ZH:</b> 一台机器出厂时（全新、无升级）的技术规格。方块实体在 {@code StatefulBlockEntity#specs} 里把每个数值只写一遍，
 * 取自它工作时用的同一批常量；物品提示和手册里的 {@code <SiSpecs>} 表格都由此得出。能写在这里的数值不要写进文字。
 * 询问时方块实体不在任何世界里。
 * <p><b>JA:</b> 機械の出荷時（新品、アップグレードなし）の仕様。ブロックエンティティが {@code StatefulBlockEntity#specs} に、
 * 動作と同じ定数から一度だけ書き、アイテムの説明と手引きの {@code <SiSpecs>} 表がそれを表示する。ここに書ける数値を文章に
 * 書いてはならない。問い合わせの間、ブロックエンティティはどのワールドにもない。
 */
public final class SpecSheet {

    /** The unit of a figure. */
    public enum Unit { COUNT, TICKS, PERCENT, EU, EU_PER_TICK, HU, HU_PER_TICK, HU_PER_SECOND, KU, KU_PER_TICK, MILLIBUCKETS, MILLIBUCKETS_PER_TICK, CELSIUS, BLOCKS, BAR, WATTS_PER_SQUARE_METRE }

    /** How to read a figure. */
    public enum Sense {
        EXACTLY, UP_TO, FROM,
        /** The recipe decides; the figure is the usual one. */
        BY_RECIPE
    }

    /**
     * One figure.
     *
     * @param key the translation key of its name, for example {@code spec.mio_icif.use}
     * @param tier the voltage tier when that is what the row tells, otherwise null
     * @param words the value in words, otherwise null
     * @param main one of the few figures by which a player chooses the machine; the others are a second look
     */
    public record Row(String key, double value, Unit unit, Sense sense, @Nullable ICableTier tier, @Nullable Component words, boolean main) {
        /** Whether there is a figure in it, not a tier or words. */
        public boolean figure() { return tier == null && words == null; }
    }

    private final Map<String, Row> rows = new LinkedHashMap<>();

    private SpecSheet put(Row row) {
        rows.put(row.key(), row);
        return this;
    }

    /** A figure by which a player chooses the machine. A key that is there already gets the new figure in its old place. */
    public SpecSheet main(String key, double value, Unit unit) { return main(key, value, unit, Sense.EXACTLY); }

    public SpecSheet main(String key, double value, Unit unit, Sense sense) { return put(new Row(key, value, unit, sense, null, null, true)); }

    /** A figure for the second look. */
    public SpecSheet detail(String key, double value, Unit unit) { return detail(key, value, unit, Sense.EXACTLY); }

    public SpecSheet detail(String key, double value, Unit unit, Sense sense) { return put(new Row(key, value, unit, sense, null, null, false)); }

    /** The voltage tier of a side of the machine; always a main row, because a wrong one destroys the machine. */
    public SpecSheet voltage(String key, ICableTier tier) { return voltage(key, tier, Sense.EXACTLY); }

    /** {@link Sense#UP_TO} for a source whose tier follows its output. */
    public SpecSheet voltage(String key, ICableTier tier, Sense sense) { return put(new Row(key, tier.getPowerRating(), Unit.EU, sense, tier, null, true)); }

    /** Something that is not one figure ("2 KU per mB"). */
    public SpecSheet words(String key, Component words, boolean main) { return put(new Row(key, 0, Unit.COUNT, Sense.EXACTLY, null, words, main)); }

    /**
     * What a redstone signal does to this machine: {@code rule} is the last word of a {@code spec.mio_icif.redstone.*} key,
     * such as {@code stops}, {@code starts} or {@code ignored}.
     */
    public SpecSheet redstone(String rule) { return words("spec.mio_icif.redstone", Component.translatable("spec.mio_icif.redstone." + rule), false); }

    /** Takes a row of a base class out, when it does not hold for this machine. */
    public SpecSheet without(String... keys) {
        for (String key : keys) rows.remove(key);
        return this;
    }

    public @Nullable Row get(String key) { return rows.get(key); }

    /** The main rows, then the others, each in the order they were written. */
    public List<Row> all() {
        List<Row> out = new ArrayList<>();
        for (Row row : rows.values()) if (row.main()) out.add(row);
        for (Row row : rows.values()) if (!row.main()) out.add(row);
        return out;
    }

    public boolean isEmpty() { return rows.isEmpty(); }
}
