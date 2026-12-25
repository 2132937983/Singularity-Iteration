package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.block.Block;

/**
 * 0.1.11.446: the settings that a player took from one machine: the values, and the words for them as the machine gave them.
 *
 * @param name the player's name for it; empty: the name of the machine
 * @param machine the id of the block it comes from
 */
public record SettingsRecord(String name, ResourceLocation machine, List<Line> lines) {
    public static final int MAX_LINES = 32, MAX_NAME = 32;
    /**
     * The largest value of a line; a filter with an item in each of its 42 places is about 11,000. Items with much data (books, full
     * boxes) as a filter can be larger: such a line is left out, as a card too large for the network would end the connection.
     */
    static final int MAX_VALUE_BYTES = 24_576;

    /**
     * @param key {@link SettingSheet.Setting#key}
     * @param used false when the player took this line out of the record
     */
    public record Line(String key, Tag value, Component shown, boolean used) {
        static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("key").forGetter(Line::key),
            ExtraCodecs.converter(NbtOps.INSTANCE).fieldOf("value").forGetter(Line::value),
            ComponentSerialization.CODEC.fieldOf("shown").forGetter(Line::shown),
            Codec.BOOL.optionalFieldOf("used", true).forGetter(Line::used)).apply(i, Line::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(128), Line::key,
            ByteBufCodecs.tagCodec(() -> NbtAccounter.create(8L * MAX_VALUE_BYTES)), Line::value,
            ComponentSerialization.STREAM_CODEC, Line::shown,
            ByteBufCodecs.BOOL, Line::used, Line::new);

        public Component title() { return Component.translatable(key); }
    }

    public static final Codec<SettingsRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.optionalFieldOf("name", "").forGetter(SettingsRecord::name),
        ResourceLocation.CODEC.fieldOf("machine").forGetter(SettingsRecord::machine),
        Line.CODEC.listOf(0, MAX_LINES).fieldOf("lines").forGetter(SettingsRecord::lines)).apply(i, SettingsRecord::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SettingsRecord> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.stringUtf8(MAX_NAME), SettingsRecord::name,
        ResourceLocation.STREAM_CODEC, SettingsRecord::machine,
        Line.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LINES)), SettingsRecord::lines, SettingsRecord::new);

    public SettingsRecord {
        lines = List.copyOf(lines);
        if (name.length() > MAX_NAME) name = name.substring(0, MAX_NAME);
    }

    /** What {@code machine} is set to now; without lines when it has no settings. */
    public static SettingsRecord of(StatefulBlockEntity machine) { return read(machine, SettingSheet.Setting::value); }

    /** What a new machine of the same kind is set to. */
    public static SettingsRecord initial(StatefulBlockEntity machine) { return read(machine, SettingSheet.Setting::initial); }

    private static SettingsRecord read(StatefulBlockEntity machine, Function<SettingSheet.Setting, Tag> which) {
        List<Line> lines = new ArrayList<>();
        for (SettingSheet.Setting s : machine.settingSheet().all()) {
            if (lines.size() == MAX_LINES) break;
            Tag value = which.apply(s).copy();
            if (value.sizeInBytes() <= MAX_VALUE_BYTES) lines.add(new Line(s.key(), value, s.shown(value), true));
        }
        return new SettingsRecord("", BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()), lines);
    }

    public boolean isEmpty() { return lines.isEmpty(); }

    /** The number of lines that are pasted. */
    public int used() { return (int) lines.stream().filter(Line::used).count(); }

    public Component title() { return name.isEmpty() ? machineName() : Component.literal(name); }

    public Component machineName() {
        Block block = BuiltInRegistries.BLOCK.getOptional(machine).orElse(null);
        return block == null ? Component.literal(machine.toString()) : block.getName();
    }

    public SettingsRecord named(String text) { return new SettingsRecord(text.strip(), machine, lines); }

    /** The line {@code index} in or out of the record. */
    public SettingsRecord toggled(int index) {
        if (index < 0 || index >= lines.size()) return this;
        List<Line> next = new ArrayList<>(lines);
        Line old = next.get(index);
        next.set(index, new Line(old.key, old.value, old.shown, !old.used));
        return new SettingsRecord(name, machine, next);
    }
}
