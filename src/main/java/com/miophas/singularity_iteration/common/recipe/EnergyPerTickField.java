package com.miophas.singularity_iteration.common.recipe;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;

/**
 * The energy per tick of a recipe file: {@code energypertick}. Some files spell it {@code energyPerTick}; the field is optional,
 * so the other spelling used to give the default without a word. Since 0.1.11.412 every type reads both.
 */
public final class EnergyPerTickField {
    private EnergyPerTickField() {}

    /** Reads either spelling, else {@code missing}; writes {@code energypertick}, and nothing for {@code missing}. */
    public static MapCodec<Integer> lower(int missing) {
        return Codec.mapPair(Codec.INT.optionalFieldOf("energypertick"), Codec.INT.optionalFieldOf("energyPerTick")).xmap(
            read -> read.getFirst().or(read::getSecond).orElse(missing),
            value -> Pair.of(value == missing ? Optional.empty() : Optional.of(value), Optional.empty()));
    }
}
