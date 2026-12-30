// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * Data component value (0.1.11.447): which units of a piece run in each scheme. The running scheme is not in here: its truth
 * are the switches of the piece. A scheme without an entry is arranged by the suit from the units that are installed.
 *
 * @param active the scheme that the switches of the piece belong to
 * @param custom the unit keys that run in a scheme that the wearer changed by hand, by scheme id
 */
public record SchemeBook(int active, Map<String, List<String>> custom) {
    public static final SchemeBook EMPTY = new SchemeBook(0, Map.of());

    public static final Codec<SchemeBook> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("active", 0).forGetter(SchemeBook::active),
        Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("custom", Map.of()).forGetter(SchemeBook::custom)
    ).apply(i, SchemeBook::new));

    public static final StreamCodec<ByteBuf, SchemeBook> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SchemeBook::active,
        ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), 16), b -> new HashMap<>(b.custom()),
        SchemeBook::new);

    public SchemeBook {
        active = Scheme.byIndex(active).ordinal();
        custom = Map.copyOf(custom);
    }

    public Scheme scheme() { return Scheme.byIndex(active); }

    /** The units that the wearer chose for {@code scheme}, or null when the suit arranges it. */
    @Nullable
    public List<String> units(Scheme scheme) { return custom.get(scheme.id); }

    public SchemeBook at(Scheme scheme) { return new SchemeBook(scheme.ordinal(), custom); }

    /** With the units of one scheme; null leaves it to the suit. */
    public SchemeBook with(Scheme scheme, @Nullable List<String> units) {
        Map<String, List<String>> next = new HashMap<>(custom);
        if (units == null) next.remove(scheme.id); else next.put(scheme.id, List.copyOf(units));
        return new SchemeBook(active, next);
    }

    /** After {@code key} went into the piece ({@code there}) or out of it: a scheme of the wearer's own keeps its other units. */
    public SchemeBook without(String key) {
        Map<String, List<String>> next = new HashMap<>();
        custom.forEach((scheme, units) -> {
            List<String> rest = new ArrayList<>(units);
            rest.remove(key);
            next.put(scheme, rest);
        });
        return new SchemeBook(active, next);
    }
}
