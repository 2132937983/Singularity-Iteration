// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.multiblock.mega;

/**
 * <p><b>EN:</b> What is known of a zone of a large building (public API since 0.1.11.473).
 * <p><b>ZH:</b> 大型建筑一个分区的已知状态（0.1.11.473 起的公开 API）。
 * <p><b>JA:</b> 大型建造物の一区画について分かっていること（0.1.11.473 からの公開 API）。
 */
public enum ZoneState {
    /**
     * <p><b>EN:</b> A part of it is not loaded. It counts neither as damaged nor as working.
     * <p><b>ZH:</b> 有一部分没有加载。既不算损坏，也不算在运行。
     * <p><b>JA:</b> 一部が読み込まれていない。損傷とも稼働とも見なさない。
     */
    AWAY,
    /**
     * <p><b>EN:</b> It is loaded and being looked at; this takes a few ticks.
     * <p><b>ZH:</b> 已加载，正在检查，需要几个 tick。
     * <p><b>JA:</b> 読み込み済みで確認中。数 tick かかる。
     */
    CHECKING,
    /**
     * <p><b>EN:</b> It was never complete: blocks are still missing.
     * <p><b>ZH:</b> 从未建成，还缺方块。
     * <p><b>JA:</b> まだ完成したことがなく、ブロックが足りない。
     */
    BUILDING,
    /**
     * <p><b>EN:</b> It was complete and lost blocks.
     * <p><b>ZH:</b> 曾经建成，现在缺了方块。
     * <p><b>JA:</b> 完成していたが、ブロックが欠けた。
     */
    DAMAGED,
    /**
     * <p><b>EN:</b> Every block is there.
     * <p><b>ZH:</b> 方块齐全。
     * <p><b>JA:</b> すべてのブロックがそろっている。
     */
    WHOLE
}
