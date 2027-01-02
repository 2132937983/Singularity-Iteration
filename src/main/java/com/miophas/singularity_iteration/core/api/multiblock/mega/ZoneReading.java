// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.multiblock.mega;

/**
 * <p><b>EN:</b> A zone as it is now (public API since 0.1.11.473). {@code cells}: its blocks. {@code good} and {@code wrong}: the blocks
 * that were looked at and fit, or do not. {@code finished}: it was whole once. {@code active}: the zone
 * and all zones it needs are whole.
 * <p><b>ZH:</b> 一个分区的现状（0.1.11.473 起的公开 API）。{@code cells} 是方块总数，{@code good} 与 {@code wrong} 是已检查且符合、不符合的数量，
 * {@code finished} 表示曾经建成，{@code active} 表示它和它依赖的分区全部完好。
 * <p><b>JA:</b> 区画の現在の状態（0.1.11.473 からの公開 API）。{@code cells}：ブロック数。{@code good} と {@code wrong}：確認して合うもの、
 * 合わないもの。{@code finished}：一度そろったことがある。{@code active}：この区画と、必要とする区画がすべてそろっている。
 */
public record ZoneReading(String id, ZoneState state, int cells, int good, int wrong, boolean finished, boolean active) {
    /**
     * <p><b>EN:</b> Whether the zone was finished and nothing speaks against it now: it is whole, or not loaded, or still being
     * looked at. Use it for what lasts, such as storage capacity, and {@link #active} for what works, such as a generator.
     * <p><b>ZH:</b> 分区曾经建成，且现在没有损坏的迹象：完好、未加载或正在检查。持久的东西（如储能容量）用它判断，正在工作的东西（如发电机）
     * 用 {@link #active}。
     * <p><b>JA:</b> 一度完成し、今も問題が見つかっていない区画か。そろっている、読み込まれていない、または確認中。容量のように続くものは
     * これで、発電機のように働くものは {@link #active} で判断する。
     */
    public boolean stands() { return finished && state != ZoneState.DAMAGED && state != ZoneState.BUILDING; }

    /**
     * <p><b>EN:</b> The finished part, 0 to 1.
     * <p><b>ZH:</b> 已完成的比例，0 到 1。
     * <p><b>JA:</b> 完成した割合（0〜1）。
     */
    public double progress() { return cells == 0 ? 1 : (double) good / cells; }
}
