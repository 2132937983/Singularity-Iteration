// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine.mining;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/** 0.1.11.448: what a drill is in, as far as one hears it. The order is that of the sounds in {@code acoustics/machines.json}. */
public enum DrilledRock {
    STONE, SOIL, DEEP, ORE;

    public static DrilledRock of(BlockState state) {
        if (MiningRules.isOre(state)) return ORE;
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return SOIL;
        return state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) ? DEEP : STONE;
    }
}
