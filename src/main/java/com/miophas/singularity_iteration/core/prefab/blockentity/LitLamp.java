package com.miophas.singularity_iteration.core.prefab.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.362: the lamp of a machine block: on at once when the machine works, off only after {@link #OFF_DELAY} ticks
 * without work.
 *
 * <p><b>EN:</b> Every switch of the lamp is a full block update: clients rebuild the chunk section, and neighbours and the
 * energy topology are told. A machine that sets the lamp straight from its working flag switches it around every operation
 * and whenever power or input arrives unevenly. Keep one instance per block entity and call {@link #sync} once a tick after
 * the work. {@link AbstractProcessingMachineBlockEntity} and {@link AbstractHeatBlockEntity} have one already.
 * <p><b>ZH:</b> 每次开关灯都是一次完整的方块更新：客户端重建区块段，邻居和电网拓扑都会收到通知。直接按工作标志设置指示灯的
 * 机器，每次加工前后、电力或输入断续到达时都会开关。每个方块实体保留一个实例，每刻工作后调用一次 {@link #sync}。
 * {@link AbstractProcessingMachineBlockEntity} 和 {@link AbstractHeatBlockEntity} 已经自带。
 * <p><b>JA:</b> ランプの切り替えは毎回ブロック全体の更新になる（クライアントはチャンクセクションを再構築し、隣接ブロックと
 * 電力網のトポロジーにも通知される）。作業フラグから直接ランプを設定する機械は、加工のたびや電力・入力が途切れるたびに
 * 点滅する。ブロックエンティティごとに一つ持ち、毎 tick 作業の後に {@link #sync} を一度呼ぶ。
 * {@link AbstractProcessingMachineBlockEntity} と {@link AbstractHeatBlockEntity} は既に持っている。
 */
public final class LitLamp {
    /**
     * <p><b>EN:</b> Ticks the lamp stays on after the work stopped.
     * <p><b>ZH:</b> 停工后指示灯继续亮的刻数。
     * <p><b>JA:</b> 作業が止まってからランプが点いたままの tick 数。
     */
    public static final int OFF_DELAY = 20;

    private int idleTicks;

    /**
     * <p><b>EN:</b> Sets {@code lit} on the block at {@code pos} from {@code working}; true when the block state changed.
     * <p><b>ZH:</b> 按 {@code working} 设置 {@code lit}；方块状态改变时返回 true。
     * <p><b>JA:</b> {@code working} に従って {@code lit} を設定する。ブロック状態が変わったら true を返す。
     */
    public boolean sync(Level level, BlockPos pos, BlockState state, BooleanProperty lit, boolean working) {
        boolean on = state.getValue(lit);
        if (working) {
            idleTicks = 0;
            if (on) return false;
        } else if (!on) {
            idleTicks = 0;
            return false;
        } else if (++idleTicks < OFF_DELAY) {
            return false;
        } else {
            idleTicks = 0;
        }
        level.setBlock(pos, state.setValue(lit, !on), 3);
        com.miophas.singularity_iteration.core.runtime.PerfCounters.add(com.miophas.singularity_iteration.core.runtime.PerfCounters.Kind.LIT_FLIPS);
        return true;
    }

    /**
     * <p><b>EN:</b> The block's boolean property named {@code lit}; null when it has none.
     * <p><b>ZH:</b> 方块名为 {@code lit} 的布尔属性；没有时返回 null。
     * <p><b>JA:</b> ブロックの {@code lit} という名前の真偽値プロパティ。無ければ null。
     */
    public static @Nullable BooleanProperty litProperty(BlockState state) {
        for (var property : state.getProperties())
            if (property instanceof BooleanProperty lit && "lit".equals(lit.getName())) return lit;
        return null;
    }
}
