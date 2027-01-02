// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

/**
 * <p><b>EN:</b> The governor of an adjustable generator (public API since 0.1.11.473). It sets the output of the next tick from
 * what the account gave away and from how full it is. It changes no faster than the machine can. It brings the account to a target level
 * without swinging.
 * <p><b>ZH:</b> 可调节发电机的调速器（0.1.11.473 起的公开 API）。它根据账户送出的电量和充满程度决定下一 tick 的出力，变化不快于机器的能力，
 * 让账户平稳地停在目标水平，不会来回振荡。
 * <p><b>JA:</b> 調整できる発電機の調速機（0.1.11.473 からの公開 API）。口座が送った分と蓄えの割合から次の tick の出力を決める。
 * 機械の能力より速くは変えない。口座は振動せずに目標の水準に落ち着く。
 */
public final class LoadFollower {
    private final double target;
    private final int settleTicks;
    private double output, demand;

    /**
     * <p><b>EN:</b> {@code target}: the level to keep, 0 to 1. {@code settleTicks}: the time in which a missing or spare amount is made up
     * for, for example 100.
     * <p><b>ZH:</b> {@code target} 是要保持的充满程度，0 到 1。{@code settleTicks} 是补足缺额或用掉多余的时间，例如 100。
     * <p><b>JA:</b> {@code target}：保つ割合（0〜1）。{@code settleTicks}：不足や余りを埋める時間。例は 100。
     */
    public LoadFollower(double target, int settleTicks) {
        if (!(target >= 0 && target <= 1) || settleTicks < 1) throw new IllegalArgumentException("Level 0..1 and at least one tick required");
        this.target = target;
        this.settleTicks = settleTicks;
    }

    /**
     * <p><b>EN:</b> The output of the next tick in EU, between {@code least} and {@code most}. It differs from the last one by at
     * most {@code ramp}.
     * <p><b>ZH:</b> 下一 tick 的出力（EU），在 {@code least} 与 {@code most} 之间，与上次相差不超过 {@code ramp}。
     * <p><b>JA:</b> 次の tick の出力（EU）。{@code least} と {@code most} の間で、前回との差は {@code ramp} 以内。
     */
    public long next(EnergyFacility facility, long least, long most, long ramp) {
        var flow = facility.lastTick();
        return next(flow.delivered() + flow.consumed() - flow.received(), facility.stored(), facility.capacity(), facility.wantsMore(), least, most, ramp);
    }

    /**
     * <p><b>EN:</b> The same with numbers, for a machine without an account. {@code used}: EU that left in the last tick.
     * {@code short_}: more would have left.
     * <p><b>ZH:</b> 同上，直接给数值，供没有账户的机器使用。{@code used} 是上一 tick 流出的 EU，{@code short_} 表示本可流出更多。
     * <p><b>JA:</b> 同じ計算を数値で行う。口座のない機械用。{@code used}：前の tick に出た EU。{@code short_}：もっと出られた。
     */
    public long next(double used, double stored, double capacity, boolean short_, long least, long most, long ramp) {
        if (least < 0 || most < least || ramp < 0) throw new IllegalArgumentException("0 <= least <= most and ramp >= 0 required");
        demand += (Math.max(0, used) - demand) / 8;   // one busy tick does not move the machine
        double wanted = short_ ? most : demand + (target * capacity - stored) / settleTicks;
        double next = Math.clamp(wanted, output - ramp, output + ramp);
        output = Math.clamp(next, (double) least, (double) most);
        return (long) Math.min(output, most);
    }

    /**
     * <p><b>EN:</b> The output now, in EU per tick.
     * <p><b>ZH:</b> 当前出力，单位 EU/t。
     * <p><b>JA:</b> 現在の出力（EU/t）。
     */
    public double output() { return output; }

    /**
     * <p><b>EN:</b> Sets the output, for example after loading.
     * <p><b>ZH:</b> 设置出力，例如读取存档之后。
     * <p><b>JA:</b> 出力を設定する。読み込み後など。
     */
    public void setOutput(double eu) { output = Math.max(0, eu); demand = output; }
}
