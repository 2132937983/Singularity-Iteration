// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy.engine;

import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;

/**
 * <p><b>EN:</b> 0.1.11.455: how one network orders its sources: the mode and, for {@code SMART}, the reserve of the storage in
 * percent. {@code SMART} keeps fuel for when it is needed: must-run sources first, then storage above the reserve, then fuel,
 * then the rest of the storage. Fuel charges storage only up to the reserve; the sun and the wind fill the rest. Between the
 * reserve and {@value #BAND} % above it storage neither goes before fuel nor takes from it, so the two do not take turns at the line.
 * <p><b>ZH:</b> 0.1.11.455：一个电网怎样给电源排次序：模式，以及 {@code SMART} 的储能保留线（百分比）。{@code SMART} 把燃料留到需要时再用：
 * 必须运行的电源 → 保留线以上的储能 → 燃料 → 剩下的储能。燃料只把储能充到保留线，其余由太阳能与风力充满。保留线到其上 {@value #BAND} % 之间，
 * 储能既不先于燃料，也不由燃料充电，所以两者不会在线上来回切换。
 * <p><b>JA:</b> 0.1.11.455：1 つの電力網が電源を並べる方法：モードと、{@code SMART} の蓄電の予備線（パーセント）。{@code SMART} は燃料を必要なときまで
 * 残す：必ず使う電源 → 予備線より上の蓄電 → 燃料 → 残りの蓄電。燃料は予備線までしか充電せず、残りは太陽光と風力が満たす。予備線から上 {@value #BAND} % の間は、
 * 蓄電は燃料より先にならず燃料から充電もされないので、線の上で交互に切り替わらない。
 */
public record DispatchRule(DispatchMode mode, int reserve) {
    public static final int BAND = 5, DEFAULT_RESERVE = 50, MIN_RESERVE = 10, MAX_RESERVE = 95, NO_LIMIT = 101;

    public DispatchRule { reserve = Math.clamp(reserve, MIN_RESERVE, MAX_RESERVE); }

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

    /** The order can change while no port does: such a network does not rest ({@code Settlement}). */
    public boolean restless() { return mode == DispatchMode.ECONOMIC || mode == DispatchMode.SMART; }
}
