// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.energy.facility;

import java.util.Collection;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> Opens and finds the accounts of large buildings (public API since 0.1.11.473). Get it from
 * {@code MioIcifAPI.instance().getEnergyFacilities()}. Server thread only.
 * <p><b>ZH:</b> 开立和查找大型建筑的账户（0.1.11.473 起的公开 API）。用 {@code MioIcifAPI.instance().getEnergyFacilities()} 取得，只能在服务器线程使用。
 * <p><b>JA:</b> 大型建造物の口座を開き、探す（0.1.11.473 からの公開 API）。{@code MioIcifAPI.instance().getEnergyFacilities()} で得る。
 * サーバースレッド専用。
 */
@ApiStatus.NonExtendable
public interface IEnergyFacilities {
    /**
     * <p><b>EN:</b> Gives {@code controller} its account. Call it when the controller loads, with the id that it saved.
     * <p>The account with that id is given if it is free, if it belongs to this position, or if its old controller is gone
     * for certain. Without an id, a released account of the same kind at this position is given back. In every other case a new,
     * empty account is made. Thus a copied controller never gets a copy of the energy. Save the id of the result.
     * <p><b>ZH:</b> 把账户交给 {@code controller}。在控制器加载时调用，并传入它保存的编号。
     * <p>该编号的账户空闲、本来就属于这个位置，或原控制器确认已不存在时，就交出它。没有编号时，取回此位置上同种的已释放账户。
     * 其余情况一律新开空账户，所以被复制的控制器不会得到一份复制的能量。请保存返回账户的编号。
     * <p><b>JA:</b> {@code controller} に口座を渡す。制御装置の読み込み時に、保存した識別子を付けて呼ぶ。
     * <p>その口座が空いている、すでにこの位置のもの、または前の制御装置が確かにない場合に渡す。識別子がなければ、この位置で手放された
     * 同じ種類の口座を返す。それ以外は空の口座を新しく作る。複製した制御装置にエネルギーの複製は渡らない。結果の識別子を保存すること。
     */
    EnergyFacility claim(BlockEntity controller, @Nullable UUID saved, FacilitySpec spec);

    /**
     * <p><b>EN:</b> The account with this id in this dimension, or {@code null}.
     * <p><b>ZH:</b> 此维度中该编号的账户，没有则为 {@code null}。
     * <p><b>JA:</b> このディメンションでその識別子の口座。なければ {@code null}。
     */
    @Nullable EnergyFacility find(ServerLevel level, UUID id);

    /**
     * <p><b>EN:</b> All accounts of a dimension.
     * <p><b>ZH:</b> 一个维度中的所有账户。
     * <p><b>JA:</b> ディメンションのすべての口座。
     */
    Collection<EnergyFacility> all(ServerLevel level);

    /**
     * <p><b>EN:</b> A port that loads again joins the facility it was saved with. False when that facility does not know a port at
     * this position. {@code FacilityPortBlockEntity} calls it.
     * <p><b>ZH:</b> 重新加载的端口回到它保存的设施。该设施不认识此位置的端口时返回 false。{@code FacilityPortBlockEntity} 会自动调用。
     * <p><b>JA:</b> 再び読み込まれたポートを、保存した施設へ戻す。施設がこの位置のポートを知らなければ false。
     * {@code FacilityPortBlockEntity} が呼ぶ。
     */
    boolean resume(BlockEntity port);

    /**
     * <p><b>EN:</b> A port that unloads or is removed: what it moved is booked at once. {@code FacilityPortBlockEntity} calls it.
     * <p><b>ZH:</b> 端口卸载或被拆除时立即结清它的收送。{@code FacilityPortBlockEntity} 会自动调用。
     * <p><b>JA:</b> ポートのアンロードか撤去。動かした分をすぐに記帳する。{@code FacilityPortBlockEntity} が呼ぶ。
     *
     * @param gone true when the block was removed, false when only its chunk unloads
     */
    void suspend(BlockEntity port, boolean gone);
}
