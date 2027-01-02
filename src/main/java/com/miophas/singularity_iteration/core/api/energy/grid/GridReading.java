// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.grid;

/**
 * <p><b>EN:</b> 0.1.11.474: the state of one run of cables and of the blocks that touch it. The first three values are averages
 * of the last second. The other values are those of the last settlement. A transformer ends a run: read its other side with a
 * cable there. All values are measured; nothing is estimated.
 * <p><b>ZH:</b> 0.1.11.474：一段相连线缆的状态，以及接在它上面的方块。前三个值是最近一秒的平均值，其余是最近一次结算时的值。
 * 变压器是一段线缆的终点：要看另一侧，请用那一侧的线缆读取。所有数值都是实测的，没有估算。
 * <p><b>JA:</b> 0.1.11.474：つながった導線 1 区間と、それに接するブロックの状態。最初の 3 つは直近 1 秒の平均、残りは最後の精算時の値。
 * 変圧器で区間は終わる：反対側はそちらの導線で読む。値はすべて実測で、推定はない。
 *
 * @param arrived EU a tick that arrived at the receivers / 每 tick 送达的 EU / 1 tick に届いた EU
 * @param lost EU a tick that the cables took / 每 tick 在线上损失的 EU / 1 tick に導線で失われた EU
 * @param packet the highest packet of the second, in EU / 这一秒内最大的能量包（EU） / この 1 秒で最大のパケット（EU）
 * @param packetLimit the highest packet that every cable of the run bears, in EU; infinite without a limit / 整段线缆都承受得住的最大能量包；没有限制时为无穷大 / 区間の全導線が耐える最大パケット。制限がなければ無限大
 * @param cables the number of cables / 线缆数量 / 導線の数
 * @param sources blocks that can send into the run, without storage / 能向这段线缆送电的方块，不含储能 / この区間へ送れるブロック（蓄電を除く）
 * @param loads blocks that take energy from it, without storage / 从这段线缆取电的方块，不含储能 / この区間から受け取るブロック（蓄電を除く）
 * @param stores storage blocks on it; a shared account counts once / 接在上面的储能设备；共享账户只算一次 / 接続された蓄電設備。共有口座は 1 つと数える
 * @param stored EU in those storage blocks / 这些储能设备中的 EU / それらの蓄電量（EU）
 * @param capacity their capacity in EU / 它们的容量（EU） / それらの容量（EU）
 * @param unmet EU a tick that the loads would still have taken / 负载本来还想要的 EU（每 tick） / 負荷がまだ受け取れた EU（1 tick あたり）
 */
public record GridReading(double arrived, double lost, double packet, double packetLimit, int cables, int sources, int loads, int stores,
                          double stored, double capacity, double unmet) {
    /**
     * <p><b>EN:</b> The part of the sent energy that the cables took, from 0 to 1.
     * <p><b>ZH:</b> 送出的能量中损失在线上的比例，0 到 1。
     * <p><b>JA:</b> 送り出したエネルギーのうち導線で失われた割合（0〜1）。
     */
    public double lossShare() { return lost <= 0 ? 0 : lost / (arrived + lost); }

    /**
     * <p><b>EN:</b> How full the storage on the run is, from 0 to 1; 0 without storage.
     * <p><b>ZH:</b> 这段线缆上储能的充满程度，0 到 1；没有储能时为 0。
     * <p><b>JA:</b> この区間の蓄電の充填率（0〜1）。蓄電がなければ 0。
     */
    public double fill() { return capacity <= 0 ? 0 : Math.min(1, stored / capacity); }

    /**
     * <p><b>EN:</b> Whether the loads of the run got everything that they could take.
     * <p><b>ZH:</b> 这段线缆上的负载是否都得到了想要的电力。
     * <p><b>JA:</b> この区間の負荷が必要な電力をすべて得たかどうか。
     */
    public boolean supplied() { return unmet <= Math.max(0.01, 0.001 * arrived); }
}
