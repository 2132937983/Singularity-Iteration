// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;

/**
 * <p><b>EN:</b> 0.1.11.455: how one network orders its sources: the mode and, for {@code SMART}, the reserve of the storage in
 * percent. {@code SMART} keeps fuel for when it is needed: must-run sources first, then storage above the reserve, then fuel,
 * then the rest of the storage. Fuel charges storage only up to the reserve; the sun and the wind fill the rest. Between the
 * reserve and {@value #BAND} % above it storage neither goes before fuel nor takes from it, so the two do not take turns at the line.
 * 0.1.11.475: with {@code guarded} set (the network has a critical load) the last {@value #EMERGENCY} % of the storage is for those loads.
 * <p><b>ZH:</b> 0.1.11.455：一个电网怎样给电源排次序：模式，以及 {@code SMART} 的储能保留线（百分比）。{@code SMART} 把燃料留到需要时再用：
 * 必须运行的电源 → 保留线以上的储能 → 燃料 → 剩下的储能。燃料只把储能充到保留线，其余由太阳能与风力充满。保留线到其上 {@value #BAND} % 之间，
 * 储能既不先于燃料，也不由燃料充电，所以两者不会在线上来回切换。0.1.11.475：{@code guarded}（电网里有重要负荷）时，储能最后的 {@value #EMERGENCY} % 只留给重要负荷。
 * <p><b>JA:</b> 0.1.11.455：1 つの電力網が電源を並べる方法：モードと、{@code SMART} の蓄電の予備線（パーセント）。{@code SMART} は燃料を必要なときまで
 * 残す：必ず使う電源 → 予備線より上の蓄電 → 燃料 → 残りの蓄電。燃料は予備線までしか充電せず、残りは太陽光と風力が満たす。予備線から上 {@value #BAND} % の間は、
 * 蓄電は燃料より先にならず燃料から充電もされないので、線の上で交互に切り替わらない。0.1.11.475：{@code guarded}（重要な負荷がある電力網）では、蓄電の最後の {@value #EMERGENCY} % を重要な負荷のために残す。
 */
public record DispatchRule(DispatchMode mode, int reserve, boolean guarded) {
    /** 0.1.11.475: below this fill (percent) the storage of a {@link #guarded} network serves only critical loads. */
    public static final int EMERGENCY = 10;
    public static final int BAND = 5, DEFAULT_RESERVE = 50, MIN_RESERVE = 10, MAX_RESERVE = 95, NO_LIMIT = 101;

    public DispatchRule { reserve = Math.clamp(reserve, MIN_RESERVE, MAX_RESERVE); }

    public DispatchRule(DispatchMode mode, int reserve) { this(mode, reserve, false); }

    /** 0.1.11.475: the same rule for a network that has a critical load, or has none. */
    public DispatchRule guard(boolean critical) { return critical == guarded ? this : new DispatchRule(mode, reserve, critical); }

    /**
     * 0.1.11.475: the last priority (0 critical, 1 normal, 2 deferrable) that a source serves. Storage that is almost empty keeps
     * the rest for the critical loads: a turret still fires when the furnaces have stopped. Without a critical load nothing is kept.
     */
    public int lastTier(boolean storage, int fill) { return keeps(storage, fill) ? 0 : 2; }

    public boolean keeps(boolean storage, int fill) { return guarded && mode == DispatchMode.SMART && storage && fill < EMERGENCY; }

    /** The visit order of a source (0 first); {@code fill} is how full a storage block is, in percent. */
    public int rank(boolean storage, boolean fuel, int fill) {
        return switch (mode) {
            case MERIT -> storage ? 2 : fuel ? 1 : 0;
            case ECONOMIC -> storage ? 1 : fuel ? 2 : 0;
            case ROTATION -> storage ? 1 : 0;
            case SMART -> storage ? fill >= reserve + BAND ? 1 : 3 : fuel ? 2 : 0;
        };
    }

    /** False when a source never charges storage. */
    public boolean charges(boolean fuel) { return !(mode == DispatchMode.ECONOMIC && fuel); }

    /** A source charges storage that is less full than this many percent. */
    public int chargeLimit(boolean fuel) { return mode == DispatchMode.SMART && fuel ? reserve : NO_LIMIT; }

    /**
     * 0.1.11.476: the rank of a store for short, high power (a flywheel, a superconducting coil) in every mode: after everything
     * else. So it stays full for the load that no other source can carry.
     */
    public static final int PEAK_RANK = FairShareDistributor.MAX_RANK;
    private static final int PEAK_FULL = 98, PEAK_LEVEL = 45;

    /**
     * 0.1.11.476: how full such a store counts as when it takes energy. Batteries on its line that are half full or more fill it up;
     * emptier ones only share with it. It never charges another store on its own line ({@link #PEAK_GIVES}).
     */
    public static int peakTakes(int fill) { return fill >= PEAK_FULL ? 100 : Math.min(fill, PEAK_LEVEL); }
    public static final int PEAK_GIVES = 0;

    /** The order can change while no port does: such a network does not rest ({@code Settlement}). */
    public boolean restless() { return mode == DispatchMode.ECONOMIC || mode == DispatchMode.SMART; }
}
