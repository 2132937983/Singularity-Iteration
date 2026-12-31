package com.miophas.singularity_iteration.common.menu.base;

import java.util.function.IntUnaryOperator;
import net.minecraft.network.chat.Component;

/** The numbers of a menu, made up for a picture of its window ({@code sitest.gui.LabScreen}). */
public final class LabValues {
    private LabValues() { }

    public static MachineMenu.Value value(long n) {
        var v = new MachineMenu.Value();
        v.show((int) Math.clamp(n, Integer.MIN_VALUE, Integer.MAX_VALUE));
        return v;
    }

    public static MachineMenu.Wide wide(long n) { return new MachineMenu.Wide(value((int) n), value((int) (n >> 32))); }

    public static MachineMenu.Values values(int count, IntUnaryOperator at) {
        var row = new MachineMenu.Values(count);
        try {
            var field = MachineMenu.Values.class.getDeclaredField("now");
            field.setAccessible(true);
            var now = (int[]) field.get(row);
            for (int i = 0; i < count; i++) now[i] = at.applyAsInt(i);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return row;
    }

    /** A tank that says its fluid itself, without the game's fluid registry. */
    public static MachineMenu.Tank tank(String path, int amount, int capacity) {
        return new MachineMenu.Tank(value(0), value(amount), value(capacity)) {
            @Override public String path() { return amount > 0 ? path : ""; }
            @Override public Component name() {
                for (String key : new String[] {"fluid_type.mio_icif." + path, "fluid.mio_icif." + path, "block.minecraft." + path})
                    if (net.minecraft.locale.Language.getInstance().has(key)) return Component.translatable(key);
                return Component.literal(path);
            }
        };
    }
}
