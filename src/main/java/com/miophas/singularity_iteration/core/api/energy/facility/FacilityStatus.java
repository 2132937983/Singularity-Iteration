// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

/**
 * <p><b>EN:</b> Whether a facility has its controller (public API since 0.1.11.473).
 * <p><b>ZH:</b> 设施的控制器是否在场（0.1.11.473 起的公开 API）。
 * <p><b>JA:</b> 施設の制御装置があるかどうか（0.1.11.473 からの公開 API）。
 */
public enum FacilityStatus {
    /**
     * <p><b>EN:</b> The controller is loaded and ticks.
     * <p><b>ZH:</b> 控制器已加载并在运行。
     * <p><b>JA:</b> 制御装置が読み込まれ、動いている。
     */
    RUNNING,
    /**
     * <p><b>EN:</b> The chunk of the controller is not loaded. Nothing is generated. The ports that are loaded may still
     * move energy that the account already has, if {@link FacilitySpec#keepsDelivering()} allows it.
     * <p><b>ZH:</b> 控制器所在区块没有加载，不会发电。若 {@link FacilitySpec#keepsDelivering()} 允许，仍加载着的端口可以继续收送账户里已有的能量。
     * <p><b>JA:</b> 制御装置のチャンクが読み込まれていない。発電しない。{@link FacilitySpec#keepsDelivering()} が許せば、読み込まれている
     * ポートは口座にあるエネルギーを動かせる。
     */
    CONTROLLER_AWAY,
    /**
     * <p><b>EN:</b> The controller was removed. The account keeps its energy and every port is closed until a controller
     * claims it again.
     * <p><b>ZH:</b> 控制器被拆除。账户里的能量保留，所有端口关闭，直到有控制器重新认领。
     * <p><b>JA:</b> 制御装置が撤去された。口座のエネルギーは残り、制御装置が再び引き継ぐまで全ポートが閉じる。
     */
    RELEASED
}
