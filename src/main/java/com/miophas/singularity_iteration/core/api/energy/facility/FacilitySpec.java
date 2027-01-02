// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * <p><b>EN:</b> What a controller asks for when it claims an account (public API since 0.1.11.473).
 * <p><b>ZH:</b> 控制器认领账户时给出的要求（0.1.11.473 起的公开 API）。
 * <p><b>JA:</b> 制御装置が口座を引き継ぐときの条件（0.1.11.473 からの公開 API）。
 *
 * <p><b>EN:</b> Parameters: {@code type} names the kind of facility, an account is only given to a controller of its kind;
 * {@code capacity} is the capacity of a new account in EU; {@code keepsDelivering} says whether the ports go on while the
 * controller is not loaded. They only move stored energy then, so nothing is made from nothing.
 * <p><b>ZH:</b> 参数：{@code type} 是设施种类，账户只交给同种控制器；{@code capacity} 是新账户的容量（EU）；{@code keepsDelivering}
 * 表示控制器没加载时端口是否继续工作，此时只搬运已有的能量，不会凭空产生。
 * <p><b>JA:</b> 引数：{@code type} は施設の種類で、口座は同じ種類の制御装置にだけ渡す。{@code capacity} は新しい口座の容量（EU）。
 * {@code keepsDelivering} は制御装置が読み込まれていない間もポートを動かすか。その間は蓄えた分だけを動かし、無からは生まれない。
 */
public record FacilitySpec(ResourceLocation type, long capacity, boolean keepsDelivering) {
    /**
     * <p><b>EN:</b> Checks the values.
     * <p><b>ZH:</b> 检查数值。
     * <p><b>JA:</b> 値を確かめる。
     */
    public FacilitySpec {
        Objects.requireNonNull(type, "type");
        if (capacity < 0) throw new IllegalArgumentException("Negative capacity");
    }

    /**
     * <p><b>EN:</b> A facility whose ports go on while the controller is not loaded.
     * <p><b>ZH:</b> 控制器没加载时端口仍继续工作的设施。
     * <p><b>JA:</b> 制御装置が読み込まれていなくてもポートが動く施設。
     */
    public static FacilitySpec of(ResourceLocation type, long capacity) { return new FacilitySpec(type, capacity, true); }
}
