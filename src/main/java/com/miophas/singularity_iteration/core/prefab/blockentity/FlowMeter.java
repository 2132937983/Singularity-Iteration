package com.miophas.singularity_iteration.core.prefab.blockentity;

/**
 * <p><b>EN:</b> How much moved in the last whole second (0.1.11.448), for a machine that moves things and counts nothing. It is
 * not saved and allocates nothing.
 * <p><b>ZH:</b> 上一个整秒内移动了多少（0.1.11.448），用于只搬运、不计数的机器。不保存，也不分配对象。
 * <p><b>JA:</b> 直前の 1 秒間に動いた量（0.1.11.448）。運ぶだけで数えない機械のためのもの。保存せず、オブジェクトも作らない。
 */
public final class FlowMeter {
    private static final int WINDOW = 20;
    private long second = Long.MIN_VALUE;
    private long now, last;

    /**
     * <b>EN:</b> {@code amount} moved at the game time {@code time}. <b>ZH:</b> 在游戏时间 {@code time} 移动了 {@code amount}。
     * <b>JA:</b> ゲーム時刻 {@code time} に {@code amount} が動いた。
     */
    public void add(long time, long amount) {
        if (amount <= 0) return;
        turn(time);
        now += amount;
    }

    /**
     * <b>EN:</b> The mean of a tick. <b>ZH:</b> 每 tick 的平均值。<b>JA:</b> 1 tick あたりの平均。
     */
    public double perTick(long time) {
        turn(time);
        // The running second counts as soon as it holds more than the last one: a start is heard at once.
        return Math.max(last, now) / (double) WINDOW;
    }

    private void turn(long time) {
        long at = Math.floorDiv(time, WINDOW);
        if (at == second) return;
        last = at == second + 1 ? now : 0;
        now = 0;
        second = at;
    }
}
