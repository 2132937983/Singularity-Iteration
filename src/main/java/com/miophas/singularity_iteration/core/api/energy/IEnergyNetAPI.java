// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy;

import java.util.Optional;
import java.util.Set;
import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Public queries used by admitted SI machine builders and addon examples. */
public interface IEnergyNetAPI {
    ICableTier getCableTier(String name);
    ICableTier getDefaultCableTier();
    int cableTierToSourceTier(ICableTier tier);
    boolean hasEnergyTile(Level level, BlockPos pos);
    NodeStats getNodeStats(Level level, BlockPos pos);
    Set<Direction> getConnections(Level level, BlockPos pos);

    /** Re-sample this tile and its neighbours after changing an electrical color. Server thread only. */
    default void conductorColorChanged(BlockEntity tile) {
        throw new UnsupportedOperationException("Energy color notifications are not supported by this provider");
    }

    /** Immutable diagnostics; does not create an engine, load chunks or renew energy budgets. Server thread only. */
    default EnergyDiagnostics diagnostics(ServerLevel level) {
        throw new UnsupportedOperationException("Energy diagnostics are not supported by this provider");
    }

    /**
     * <p><b>EN:</b> 0.1.11.474: the state of the run of cables at {@code cable}: what passed in the last second, the loss, who is
     * on it and what is still wanted. Empty when there is no working cable. It loads no chunk. One call reads every block on the
     * run once, so call it once a second and not every tick. Server thread only.
     * <p><b>ZH:</b> 0.1.11.474：{@code cable} 处这段相连线缆的状态：最近一秒通过的能量、线损、接在上面的方块，以及还缺多少。
     * 没有可用的线缆时为空。不会加载区块。一次调用会把这段线缆上的每个方块读一遍，所以每秒调用一次即可，不要每 tick 调用。仅限服务器线程。
     * <p><b>JA:</b> 0.1.11.474：{@code cable} にあるつながった導線区間の状態：直近 1 秒に流れた量、線路損失、接するブロック、不足分。
     * 使える導線がなければ空。チャンクは読み込まない。1 回で区間の全ブロックを読むので、毎 tick ではなく 1 秒に 1 回呼ぶ。サーバースレッド専用。
     */
    default Optional<GridReading> readGrid(ServerLevel level, BlockPos cable) { return Optional.empty(); }
}
