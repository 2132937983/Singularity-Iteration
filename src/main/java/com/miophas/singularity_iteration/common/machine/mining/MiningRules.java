package com.miophas.singularity_iteration.common.machine.mining;

import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * 0.1.11.374 (architecture audit P3): the block rules both miners share. The two machines mine in different ways (a pipe
 * shaft with tunnels, or a scan of the whole range), but agree on what an ore is and on what no miner may take.
 */
public final class MiningRules {
    private MiningRules() {}

    /** An ore: a vanilla ore tag, the common {@code c:ores} tag, or one of the mod's ores. */
    public static boolean isOre(BlockState state) {
        return state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES) || state.is(BlockTags.COPPER_ORES)
            || state.is(BlockTags.GOLD_ORES) || state.is(BlockTags.REDSTONE_ORES) || state.is(BlockTags.LAPIS_ORES)
            || state.is(BlockTags.DIAMOND_ORES) || state.is(BlockTags.EMERALD_ORES)
            || state.is(Tags.Blocks.ORES)
            || state.is(mio_icif_blocks.BLOCK_ORE_TIN.get()) || state.is(mio_icif_blocks.BLOCK_ORE_URAN.get())
            || state.is(mio_icif_blocks.BLOCK_ORE_LEAD.get());
    }

    /**
     * No miner takes air, bedrock, a block that holds a fluid or one that cannot be broken. "Holds a fluid" includes a
     * waterlogged block: removing it leaves its water, which would run into the mine (before 0.1.11.374 the advanced miner
     * only refused liquid blocks and left a water source in such a hole).
     */
    public static boolean canMine(BlockGetter level, BlockState state, BlockPos pos) {
        return canMineKind(state) && state.getDestroySpeed(level, pos) >= 0;
    }

    /** {@link #canMine} by the kind of block alone (its default hardness), for caches by block state. */
    public static boolean canMineKind(BlockState state) {
        return !state.isAir() && !state.is(Blocks.BEDROCK) && state.getFluidState().isEmpty()
            && state.getBlock().defaultDestroyTime() >= 0;
    }
}
