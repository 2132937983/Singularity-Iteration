// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

import net.minecraft.core.BlockPos;

/**
 * <p><b>EN:</b> One port of a facility as it is now (public API since 0.1.11.473).
 * <p><b>ZH:</b> 设施一个端口的现状（0.1.11.473 起的公开 API）。
 * <p><b>JA:</b> 施設のポート一つの現在の状態（0.1.11.473 からの公開 API）。
 *
 * <p><b>EN:</b> {@code loaded}: whether the block is loaded and takes part; the other values are zero if not. {@code delivered} and
 * {@code received}: EU in the last tick. {@code limited}: the account was too empty or too full to give this port all it could
 * move.
 * <p><b>ZH:</b> {@code loaded} 表示方块已加载并参与，否则其余数值为零。{@code delivered}、{@code received} 是上一 tick 送出和收进的 EU。
 * {@code limited} 表示账户余额或空位不够，这个端口没能达到它的上限。
 * <p><b>JA:</b> {@code loaded}：ブロックが読み込まれ、動いているか。違えば他の値はゼロ。{@code delivered} と {@code received}：前の tick の EU。
 * {@code limited}：口座の残高か空きが足りず、このポートが上限まで動かせなかった。
 */
public record PortReading(BlockPos position, PortMode mode, boolean loaded, long outputLimit, long inputLimit,
                          double delivered, double received, boolean limited) { }
