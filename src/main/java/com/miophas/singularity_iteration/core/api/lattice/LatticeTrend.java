// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;

/**
 * <p><b>EN:</b> Remembers a value over the last minute and says when it will reach another, when it goes on like that (public API
 * since 0.1.11.482). Use it for {@link LatticeReport#forecast}. It gives no answer before it has seen ten seconds, nor for a value
 * that stands still or moves away: no forecast is better than a wrong one.
 * <p><b>ZH:</b> 记住一个数值最近一分钟的变化，推算照此速度何时到达目标（0.1.11.482 起的公开 API），供 {@link LatticeReport#forecast} 使用。
 * 观察不足十秒、数值不变或背离目标时不给答案：没有预测好过错误的预测。
 * <p><b>JA:</b> 値の直近 1 分の変化を覚え、このままならいつ目標に届くかを答える（0.1.11.482 からの公開 API）。{@link LatticeReport#forecast} に使う。
 * 観察が 10 秒に満たない、値が動かない、目標から遠ざかる場合は答えない。誤った予測より、予測なしがよい。
 */
public final class LatticeTrend {
    private static final int KEPT = 31, STEP = 40, LEAST = 200;
    private final long[] ticks = new long[KEPT];
    private final double[] values = new double[KEPT];
    private int first, count;

    /**
     * <p><b>EN:</b> The value at a game time. Call it as often as you like; one sample is kept every two seconds.
     * <p><b>ZH:</b> 某一游戏时刻的数值。可以随意调用，每两秒只保留一个样本。
     * <p><b>JA:</b> あるゲーム時刻の値。何度呼んでもよい。2 秒に 1 つだけ残す。
     */
    public void add(long gameTime, double value) {
        if (count > 0) {
            long last = ticks[(first + count - 1) % KEPT];
            if (gameTime < last || gameTime - last > STEP * 4) { first = 0; count = 0; }   // the clock went back, or nobody counted for a while
            else if (gameTime - last < STEP) return;
        }
        if (count == KEPT) { first = (first + 1) % KEPT; count--; }
        int at = (first + count++) % KEPT;
        ticks[at] = gameTime;
        values[at] = value;
    }

    /**
     * <p><b>EN:</b> The change a second over the last minute; 0 before there is enough to say.
     * <p><b>ZH:</b> 最近一分钟每秒的变化量；样本不足时为 0。
     * <p><b>JA:</b> 直近 1 分の毎秒の変化。十分な記録がなければ 0。
     */
    public double perSecond() {
        if (count < 2) return 0;
        int last = (first + count - 1) % KEPT;
        long span = ticks[last] - ticks[first];
        return span < LEAST ? 0 : (values[last] - values[first]) * 20 / span;
    }

    /**
     * <p><b>EN:</b> The seconds until the value reaches {@code goal}, or -1 when that cannot be said.
     * <p><b>ZH:</b> 还要多少秒到达 {@code goal}；无法判断时为 -1。
     * <p><b>JA:</b> {@code goal} に届くまでの秒数。分からなければ -1。
     */
    public double secondsTo(double goal) {
        double speed = perSecond();
        if (speed == 0) return -1;
        double seconds = (goal - values[(first + count - 1) % KEPT]) / speed;
        return seconds < 0 ? -1 : seconds;
    }
}
