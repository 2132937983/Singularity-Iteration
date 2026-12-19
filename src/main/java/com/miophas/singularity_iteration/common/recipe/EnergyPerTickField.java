package com.miophas.singularity_iteration.common.recipe;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;

/**
 * The energy per tick of a recipe file. Most recipe types spell the field {@code energypertick}, two {@code energyPerTick}; the
 * field is optional, so the other spelling gave the default without a word. Since 0.1.11.412 every type reads both.
 */
public final class EnergyPerTickField {
    private EnergyPerTickField() {}

    private static final String LOWER = "energypertick", CAMEL = "energyPerTick";

    public static MapCodec<Integer> lower(int missing) { return of(LOWER, CAMEL, missing); }

    public static MapCodec<Integer> camel(int missing) { return of(CAMEL, LOWER, missing); }

    /** Reads {@code own}, else {@code other}, else {@code missing}; writes {@code own}, and nothing for {@code missing}. */
    private static MapCodec<Integer> of(String own, String other, int missing) {
        return Codec.mapPair(Codec.INT.optionalFieldOf(own), Codec.INT.optionalFieldOf(other)).xmap(
            read -> read.getFirst().or(read::getSecond).orElse(missing),
            value -> Pair.of(value == missing ? Optional.empty() : Optional.of(value), Optional.empty()));
    }
}
