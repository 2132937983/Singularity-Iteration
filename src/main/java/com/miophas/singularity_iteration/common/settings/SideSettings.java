package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** 0.1.11.446: the settings that name sides of a block (sides of the world), the same on machines and on pipes. */
public final class SideSettings {
    private SideSettings() {}

    /** The sides that it gives to, the first one first; {@code set} may leave out a side that it cannot use. */
    public static void order(SettingSheet out, List<Direction> now, Consumer<List<Direction>> set) {
        out.data("setting.mio_icif.side_order", new IntArrayTag(now.stream().map(Direction::get3DDataValue).toList()), new IntArrayTag(new int[0]), tag -> {
            if (!(tag instanceof IntArrayTag values)) return;
            List<Direction> next = new ArrayList<>();
            for (int value : values.getAsIntArray())
                if (value >= 0 && value < 6 && !next.contains(Direction.from3DDataValue(value))) next.add(Direction.from3DDataValue(value));
            set.accept(next);
        }, tag -> {
            List<Direction> sides = new ArrayList<>();
            for (int value : ((IntArrayTag) tag).getAsIntArray()) sides.add(Direction.from3DDataValue(value));
            return names(sides, " > ");
        });
    }

    /** The sides that the player closed; {@code set} gets each side that changes, and whether it is closed now. */
    public static void closed(SettingSheet out, Predicate<Direction> now, SideSwitch set) {
        int closed = 0;
        for (Direction side : Direction.values()) if (now.test(side)) closed |= 1 << side.get3DDataValue();
        out.choice("setting.mio_icif.closed_sides", closed, 0, 64, next -> {
            for (Direction side : Direction.values()) {
                boolean close = (next >> side.get3DDataValue() & 1) != 0;
                if (close != now.test(side)) set.set(side, close);
            }
        }, mask -> {
            List<Direction> sides = new ArrayList<>();
            for (Direction side : Direction.values()) if ((mask >> side.get3DDataValue() & 1) != 0) sides.add(side);
            return names(sides, " ");
        });
    }

    @FunctionalInterface
    public interface SideSwitch { void set(Direction side, boolean closed); }

    private static Component names(List<Direction> sides, String between) {
        if (sides.isEmpty()) return Component.literal("\u2014");
        MutableComponent text = Component.empty();
        for (int i = 0; i < sides.size(); i++) {
            if (i > 0) text.append(between);
            text.append(Component.translatable("item.mio_icif.upgrade.direction." + sides.get(i).getName()));
        }
        return text;
    }
}
