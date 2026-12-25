package com.miophas.singularity_iteration.common.settings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: what a machine settings card holds.
 *
 * @param chosen the record that is pasted, or {@link #FACTORY}
 * @param reach index into {@link #REACHES}: how far round the clicked machine it pastes
 */
public record SettingsCard(List<SettingsRecord> records, int chosen, int reach) {
    public static final int MAX_RECORDS = 6;
    /** The choice that sets a machine back to its first settings. */
    public static final int FACTORY = -1;
    /** Blocks round the clicked machine; 0: only the machine itself. */
    public static final int[] REACHES = {0, 2, 4, 8, 16};
    public static final SettingsCard BLANK = new SettingsCard(List.of(), 0, 0);

    public static final Codec<SettingsCard> CODEC = RecordCodecBuilder.create(i -> i.group(
        SettingsRecord.CODEC.listOf(0, MAX_RECORDS).fieldOf("records").forGetter(SettingsCard::records),
        Codec.INT.optionalFieldOf("chosen", 0).forGetter(SettingsCard::chosen),
        Codec.INT.optionalFieldOf("reach", 0).forGetter(SettingsCard::reach)).apply(i, SettingsCard::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SettingsCard> STREAM_CODEC = StreamCodec.composite(
        SettingsRecord.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_RECORDS)), SettingsCard::records,
        ByteBufCodecs.VAR_INT, SettingsCard::chosen, ByteBufCodecs.VAR_INT, SettingsCard::reach, SettingsCard::new);

    public SettingsCard {
        records = List.copyOf(records);
        chosen = Math.max(FACTORY, Math.min(chosen, Math.max(0, records.size() - 1)));
        reach = Math.max(0, Math.min(reach, REACHES.length - 1));
    }

    /** The record that is pasted; null on a card without one, and for the first settings of a machine. */
    @Nullable
    public SettingsRecord current() { return chosen < 0 || chosen >= records.size() ? null : records.get(chosen); }

    public boolean factory() { return chosen == FACTORY; }

    public int blocks() { return REACHES[reach]; }

    /**
     * Takes a new record and chooses it. One of the same machine without a name of the player's own is replaced; on a full card the
     * oldest record without a name makes room. Null when all of them have names.
     */
    @Nullable
    public SettingsCard with(SettingsRecord record) {
        List<SettingsRecord> next = new ArrayList<>(records);
        int at = -1;
        for (int i = 0; i < next.size(); i++) if (next.get(i).name().isEmpty() && next.get(i).machine().equals(record.machine())) at = i;
        if (at < 0 && next.size() >= MAX_RECORDS)
            for (int i = next.size() - 1; i >= 0; i--) if (next.get(i).name().isEmpty()) at = i;
        if (at < 0 && next.size() >= MAX_RECORDS) return null;
        if (at >= 0) next.remove(at);
        next.add(record);
        return new SettingsCard(next, next.size() - 1, reach);
    }

    public SettingsCard replaced(int index, SettingsRecord record) {
        if (index < 0 || index >= records.size()) return this;
        List<SettingsRecord> next = new ArrayList<>(records);
        next.set(index, record);
        return new SettingsCard(next, chosen, reach);
    }

    public SettingsCard removed(int index) {
        if (index < 0 || index >= records.size()) return this;
        List<SettingsRecord> next = new ArrayList<>(records);
        next.remove(index);
        return new SettingsCard(next, chosen > index ? chosen - 1 : chosen, reach);
    }

    public SettingsCard choosing(int index) { return new SettingsCard(records, index, reach); }

    public SettingsCard reaching(int index) { return new SettingsCard(records, chosen, index); }
}
