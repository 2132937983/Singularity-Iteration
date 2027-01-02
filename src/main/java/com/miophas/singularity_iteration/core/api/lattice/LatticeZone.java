// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaSite;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> A part of a large structure as the view draws it: a box with a state (public API since 0.1.11.482). A structure
 * made with {@link MegaSite} gets its zones from {@link #of}.
 * <p><b>ZH:</b> 视界中大型结构的一个分区：带状态的方框（0.1.11.482 起的公开 API）。用 {@link MegaSite} 建造的结构可以用 {@link #of} 得到分区。
 * <p><b>JA:</b> ビューが描く大型構造物の一区画。状態を持つ箱（0.1.11.482 からの公開 API）。{@link MegaSite} の構造物は {@link #of} で区画を得る。
 *
 * @param id unique in the structure / 在结构中唯一 / 構造物の中で一意
 * @param name what the player reads; empty: no words / 玩家看到的名字，留空则不写字 / 表示名。空なら文字なし
 * @param box the blocks it fills / 占据的方块范围 / 占めるブロックの範囲
 * @param state what is known of it / 已知状态 / 分かっている状態
 * @param progress how much of it stands, 0 to 1 / 已完成比例，0 到 1 / 完成した割合（0〜1）
 * @param active it works now / 正在运行 / 稼働中
 */
public record LatticeZone(String id, Component name, BoundingBox box, ZoneState state, double progress, boolean active) {
    /**
     * <p><b>EN:</b> The zone {@code id} of a site as it is now; null when the site has no such zone.
     * <p><b>ZH:</b> 工地中名为 {@code id} 的分区的现状；没有这个分区时为 null。
     * <p><b>JA:</b> サイトの区画 {@code id} の現状。その区画がなければ null。
     */
    public static @Nullable LatticeZone of(MegaSite site, String id, Component name) {
        var reading = site.zone(id);
        var box = site.bounds(id);
        return reading == null || box == null ? null : new LatticeZone(id, name, box, reading.state(), reading.progress(), reading.active());
    }
}
