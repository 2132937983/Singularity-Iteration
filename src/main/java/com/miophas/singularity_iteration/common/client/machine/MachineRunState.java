package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.machine.RunProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * <p><b>EN:</b> Client-side view of a machine's running state, read from the block state that the
 * server already syncs ({@code active}, {@code lit}, {@code working} or {@code running}). The
 * property lookup runs once per block and is cached, so a check is one map lookup and one state
 * read: cheap enough for each frame and each tick.
 * <p><b>ZH:</b> 客户端对机器运行状态的视图，直接读取服务器已同步的方块状态（{@code active}、{@code lit}、{@code working} 或 {@code running}）。
 * 属性查找每个方块只做一次并缓存，因此一次检查只是一次映射查找加一次状态读取，足以每帧、每 tick 使用。
 * <p><b>JA:</b> 機械の稼働状態のクライアント側ビュー。サーバーが同期済みのブロックステート（{@code active}、{@code lit}、{@code working}、{@code running}）を読む。
 * プロパティの検索はブロックごとに 1 回でキャッシュするので、1 回の判定はマップ参照 1 回と状態読み取り 1 回で済み、毎フレーム・毎 tick 使える。
 */
@OnlyIn(Dist.CLIENT)
public final class MachineRunState {
    private static final Map<Block, DirectionProperty> FACING = new IdentityHashMap<>();
    private static final DirectionProperty NO_FACING = DirectionProperty.create("si_none_facing");

    /** Animation and sound cycle length shared by parts, lamps and loops (2 s). */
    public static final int CYCLE_TICKS = 40;

    private MachineRunState() {}

    public static boolean isRunning(BlockState state) { return RunProperty.isOn(state); }

    public static boolean hasRunState(BlockState state) { return RunProperty.exists(state); }

    /** Horizontal facing (north when the block has none). */
    public static Direction facing(BlockState state) {
        DirectionProperty p = FACING.computeIfAbsent(state.getBlock(), MachineRunState::findFacing);
        if (p == NO_FACING) return Direction.NORTH;
        Direction d = state.getValue(p);
        return d.getAxis().isHorizontal() ? d : Direction.NORTH;
    }

    /** Per-machine phase offset in ticks, so neighbouring machines do not move in lock-step. */
    public static int phaseOffset(BlockPos pos) {
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        h ^= (h >>> 29);
        return (int) Math.floorMod(h, CYCLE_TICKS);
    }

    private static DirectionProperty findFacing(Block block) {
        for (Property<?> p : block.getStateDefinition().getProperties()) {
            if (p instanceof DirectionProperty dp && p.getName().equals("facing")) return dp;
        }
        return NO_FACING;
    }
}
