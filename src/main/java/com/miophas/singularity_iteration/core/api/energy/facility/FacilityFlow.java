// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

/**
 * <p><b>EN:</b> What an account did, in EU per tick (public API since 0.1.11.473). All values are measured, none is an estimate.
 * <p><b>ZH:</b> 账户的收支，单位 EU/t（0.1.11.473 起的公开 API）。全部是实测值，没有估算。
 * <p><b>JA:</b> 口座の収支。単位は EU/t（0.1.11.473 からの公開 API）。すべて実測値で、推定はない。
 *
 * <p><b>EN:</b> {@code generated}: made by the facility. {@code consumed}: used by the facility. {@code delivered}: given to the
 * networks. {@code received}: taken from the networks.
 * <p><b>ZH:</b> {@code generated} 设施自己发出的；{@code consumed} 设施自己用掉的；{@code delivered} 送给电网的；{@code received} 从电网收进的。
 * <p><b>JA:</b> {@code generated}：施設が発電した分。{@code consumed}：施設が使った分。{@code delivered}：電力網へ送った分。
 * {@code received}：電力網から受けた分。
 */
public record FacilityFlow(double generated, double consumed, double delivered, double received) {
    /**
     * <p><b>EN:</b> Nothing moved.
     * <p><b>ZH:</b> 没有任何收支。
     * <p><b>JA:</b> 収支なし。
     */
    public static final FacilityFlow NONE = new FacilityFlow(0, 0, 0, 0);

    /**
     * <p><b>EN:</b> The change of the balance in EU per tick.
     * <p><b>ZH:</b> 余额的变化，单位 EU/t。
     * <p><b>JA:</b> 残高の変化（EU/t）。
     */
    public double net() { return generated + received - consumed - delivered; }
}
