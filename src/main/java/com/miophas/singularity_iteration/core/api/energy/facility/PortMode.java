// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

/**
 * <p><b>EN:</b> Which way a facility port moves energy, seen from the facility (public API since 0.1.11.473).
 * <p><b>ZH:</b> 设施端口的能量方向，以设施为准（0.1.11.473 起的公开 API）。
 * <p><b>JA:</b> 施設ポートのエネルギーの向き。施設から見た向き（0.1.11.473 からの公開 API）。
 */
public enum PortMode {
    /**
     * <p><b>EN:</b> Closed: no energy.
     * <p><b>ZH:</b> 关闭，不传能量。
     * <p><b>JA:</b> 閉。エネルギーは流れない。
     */
    CLOSED,
    /**
     * <p><b>EN:</b> The networks fill the account through this port.
     * <p><b>ZH:</b> 电网经此端口给账户充电。
     * <p><b>JA:</b> 電力網がこのポートから口座へ入れる。
     */
    IN,
    /**
     * <p><b>EN:</b> The account supplies the networks through this port.
     * <p><b>ZH:</b> 账户经此端口向电网供电。
     * <p><b>JA:</b> 口座がこのポートから電力網へ送る。
     */
    OUT,
    /**
     * <p><b>EN:</b> Both ways. The two directions need different faces, as with a storage box.
     * <p><b>ZH:</b> 双向。两个方向要用不同的面，和储电箱一样。
     * <p><b>JA:</b> 双方向。蓄電箱と同じく、向きごとに別の面が要る。
     */
    BOTH;

    /**
     * <p><b>EN:</b> Whether energy can enter here.
     * <p><b>ZH:</b> 能量能否从这里进入。
     * <p><b>JA:</b> ここからエネルギーが入るか。
     */
    public boolean takes() { return this == IN || this == BOTH; }

    /**
     * <p><b>EN:</b> Whether energy can leave here.
     * <p><b>ZH:</b> 能量能否从这里送出。
     * <p><b>JA:</b> ここからエネルギーが出るか。
     */
    public boolean gives() { return this == OUT || this == BOTH; }
}
