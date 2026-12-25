package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 0.1.11.446: compares a record with a machine and writes it, setting by setting, through the machine's own setters. It never
 * touches items, energy or fluids, because a {@link SettingSheet} has none. Server thread only.
 */
public final class SettingsTransfer {
    private SettingsTransfer() {}

    /** What becomes of one line of a record on one machine. */
    public enum Fate {
        /** It is (or was) changed. */
        CHANGED,
        SAME,
        /** The machine took the nearest value that it can. */
        CORRECTED,
        /** The machine kept its own value. */
        REFUSED,
        /** The machine has no such setting. */
        ABSENT
    }

    /** One line of a comparison or a report. */
    public record Outcome(Component name, Component before, Component after, Fate fate) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Outcome> CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, Outcome::name, ComponentSerialization.TRUSTED_STREAM_CODEC, Outcome::before,
            ComponentSerialization.TRUSTED_STREAM_CODEC, Outcome::after,
            ByteBufCodecs.VAR_INT.map(i -> Fate.values()[Math.floorMod(i, Fate.values().length)], Fate::ordinal), Outcome::fate, Outcome::new);
    }

    /** What {@link #apply} would do, as far as the machine tells beforehand. Changes nothing. */
    public static List<Outcome> compare(StatefulBlockEntity machine, SettingsRecord wanted) {
        SettingSheet sheet = machine.settingSheet();
        List<Outcome> out = new ArrayList<>();
        for (SettingsRecord.Line line : wanted.lines()) {
            if (!line.used()) continue;
            SettingSheet.Setting now = sheet.get(line.key());
            if (now == null) out.add(new Outcome(line.title(), Component.empty(), line.shown(), Fate.ABSENT));
            else out.add(new Outcome(now.name(), now.shown(now.value()), now.shown(line.value()), same(now.value(), line.value()) ? Fate.SAME : Fate.CHANGED));
        }
        return out;
    }

    /** Writes the lines of {@code wanted} that differ, then reads the machine again: the report says what it holds now. */
    public static List<Outcome> apply(StatefulBlockEntity machine, SettingsRecord wanted) {
        SettingSheet before = machine.settingSheet();
        for (SettingsRecord.Line line : wanted.lines()) {
            SettingSheet.Setting now = line.used() ? before.get(line.key()) : null;
            if (now == null || same(now.value(), line.value())) continue;
            try {
                now.write().accept(line.value().copy());
            } catch (RuntimeException e) {   // one bad value must not cost the others
                Singularity_Iteration.LOGGER.warn("{} at {} did not take {} = {}", machine.getClass().getSimpleName(), machine.getBlockPos(), line.key(), line.value(), e);
            }
        }
        SettingSheet after = machine.settingSheet();
        List<Outcome> out = new ArrayList<>();
        for (SettingsRecord.Line line : wanted.lines()) {
            if (!line.used()) continue;
            SettingSheet.Setting was = before.get(line.key()), is = after.get(line.key());
            if (was == null || is == null) {
                out.add(new Outcome(line.title(), Component.empty(), line.shown(), Fate.ABSENT));
                continue;
            }
            Fate fate = same(was.value(), line.value()) ? Fate.SAME : same(is.value(), line.value()) ? Fate.CHANGED
                : same(is.value(), was.value()) ? Fate.REFUSED : Fate.CORRECTED;
            out.add(new Outcome(is.name(), was.shown(was.value()), is.shown(is.value()), fate));
        }
        return out;
    }

    public static boolean changes(List<Outcome> outcomes) {
        return outcomes.stream().anyMatch(o -> o.fate() == Fate.CHANGED || o.fate() == Fate.CORRECTED);
    }

    /** Numbers by their value, whatever tag they are in; anything else as it is. */
    static boolean same(Tag a, Tag b) {
        return a instanceof NumericTag x && b instanceof NumericTag y ? x.getAsLong() == y.getAsLong() && x.getAsDouble() == y.getAsDouble() : a.equals(b);
    }
}
