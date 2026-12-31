// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.util;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 0.1.11.451: the recordings of hand work (tools, cables, service, boxes, cells). All of them go out at the neutral volume (how
 * loud each is stands in the acoustics data) with a little pitch variation. Server side: everybody near hears them, the one who
 * did it too; on a client nothing happens.
 */
public final class WorldSounds {
    private WorldSounds() {}

    private static final EntityState<Map<SoundEvent, Long>> LAST = EntityState.perLife();

    /** At a block. */
    public static void at(Level level, BlockPos pos, Supplier<SoundEvent> sound) {
        if (!level.isClientSide) level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, 1.0F, varied(level));
    }

    /** From a player: what is in the hand or on the head. */
    public static void by(Player player, Supplier<SoundEvent> sound) {
        Level level = player.level();
        if (!level.isClientSide) level.playSound(null, player.getX(), player.getY(0.6), player.getZ(), sound.get(), SoundSource.PLAYERS, 1.0F, varied(level));
    }

    /** {@link #by}, but not again within {@code gap} ticks: a held use key asks again every 4 ticks. */
    public static void spaced(Player player, Supplier<SoundEvent> sound, int gap) {
        if (player.level().isClientSide) return;
        long now = player.level().getGameTime();
        Map<SoundEvent, Long> last = LAST.getOrCreate(player, HashMap::new);
        Long before = last.get(sound.get());
        if (before != null && now >= before && now - before < gap) return;
        last.put(sound.get(), now);
        by(player, sound);
    }

    /** An electric tool that refuses because it has no charge. */
    public static void noCharge(Player player) { spaced(player, mio_icif_sounds.TOOL_POWER_EMPTY, 40); }

    private static float varied(Level level) { return 0.95F + level.random.nextFloat() * 0.1F; }
}
