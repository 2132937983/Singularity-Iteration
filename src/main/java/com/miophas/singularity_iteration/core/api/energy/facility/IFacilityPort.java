// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> A block entity that connects a facility to the networks around it (public API since 0.1.11.473). Extend
 * {@code FacilityPortBlockEntity} of the prefab package, it does everything below. Only a block entity that cannot extend it
 * implements this interface itself, together with {@code EnergyComponentHost}.
 * <p><b>ZH:</b> 把设施接到周围电网的方块实体（0.1.11.473 起的公开 API）。请继承 prefab 包里的 {@code FacilityPortBlockEntity}，以下全部由它完成。
 * 只有无法继承它的方块实体才自己实现本接口，并同时实现 {@code EnergyComponentHost}。
 * <p><b>JA:</b> 施設をまわりの電力網へつなぐブロックエンティティ（0.1.11.473 からの公開 API）。prefab の {@code FacilityPortBlockEntity} を
 * 継承すれば以下はすべて済む。継承できない場合だけ、{@code EnergyComponentHost} と一緒に自分で実装する。
 */
public interface IFacilityPort {
    /**
     * <p><b>EN:</b> The direction now. It may change at any time; call {@code portsChanged()} of the energy component then.
     * <p><b>ZH:</b> 当前方向。可以随时改变，改变后调用能源组件的 {@code portsChanged()}。
     * <p><b>JA:</b> 現在の向き。いつ変えてもよい。変えたらエネルギー部品の {@code portsChanged()} を呼ぶ。
     */
    PortMode portMode();

    /**
     * <p><b>EN:</b> The most EU per tick that may leave here. Read every tick.
     * <p><b>ZH:</b> 每 tick 最多从这里送出的 EU，每 tick 读取。
     * <p><b>JA:</b> 1 tick にここから出せる最大 EU。毎 tick 読む。
     */
    long outputLimit();

    /**
     * <p><b>EN:</b> The most EU per tick that may enter here. Read every tick.
     * <p><b>ZH:</b> 每 tick 最多从这里收进的 EU，每 tick 读取。
     * <p><b>JA:</b> 1 tick にここへ入れる最大 EU。毎 tick 読む。
     */
    long inputLimit();

    /**
     * <p><b>EN:</b> The facility this port belongs to, or {@code null}. Save it with the block.
     * <p><b>ZH:</b> 此端口所属的设施，没有则为 {@code null}。随方块保存。
     * <p><b>JA:</b> このポートの施設。なければ {@code null}。ブロックと一緒に保存する。
     */
    @Nullable UUID facilityId();

    /**
     * <p><b>EN:</b> Called by the facility when the port joins or leaves it.
     * <p><b>ZH:</b> 端口加入或离开设施时由设施调用。
     * <p><b>JA:</b> ポートが施設に入るとき、出るときに施設が呼ぶ。
     */
    void setFacilityId(@Nullable UUID id);
}
