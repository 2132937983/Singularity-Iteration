// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;


import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * <p><b>EN:</b> A real tie between two blocks (public API since 0.1.11.482). The view draws it only while a player looks at one
 * of them. Report what you know, not what stands close.
 * <p><b>ZH:</b> 两个方块之间真实存在的联系（0.1.11.482 起的公开 API）。只有玩家注视其中一个时才会画出来。只报告确知的联系，不要因为离得近就报。
 * <p><b>JA:</b> 二つのブロックの実在するつながり（0.1.11.482 からの公開 API）。片方を見ている間だけ描く。近いからではなく、分かっていることだけを書く。
 *
 * @param kind what the other block is to this one / 对方是这个方块的什么 / 相手はこのブロックにとって何か
 * @param medium what goes along the tie / 沿着联系流动的东西 / つながりを流れるもの
 * @param to the other block / 对方的位置 / 相手の位置
 * @param name its name; empty: the name of the block there / 对方的名字，留空则用那里方块的名字 / 相手の名前。空ならその場所のブロック名
 * @param load how much of what the tie can carry goes through it, 0 to 1, or -1 when nobody knows / 占可承载量的比例，0 到 1，未知为 -1 / 運べる量に対する割合（0〜1）。不明なら -1
 * @param blocked nothing can go through it now / 现在走不通 / 今は通れない
 * @param route the places where the way turns, on the way out from this block; for FED_BY ties that follow each other, from the end of the one before. Empty: a straight line
 *     / 路线转弯的地方，从这个方块往外排；连续的 FED_BY 联系从上一条的终点开始。留空则画直线
 *     / 経路の曲がり角。このブロックから外へ順に書く。続く FED_BY は前のつながりの終点から始まる。空なら直線
 */
public record LatticeRelation(Kind kind, Medium medium, BlockPos to, Component name, double load, boolean blocked, List<BlockPos> route) {
    /**
     * <p><b>EN:</b> A route keeps at most this many blocks. <p><b>ZH:</b> 一条路线最多保留这么多个方块。 <p><b>JA:</b> 経路が保持する最大ブロック数。
     */
    public static final int ROUTE = 128;

    /**
     * <p><b>EN:</b> What the other block is to this one. <p><b>ZH:</b> 对方是这个方块的什么。 <p><b>JA:</b> 相手はこのブロックにとって何か。
     */
    public enum Kind {
        /**
         * <p><b>EN:</b> It gives to this block. <p><b>ZH:</b> 供给这个方块。 <p><b>JA:</b> このブロックへ渡す。
         */
        FED_BY,
        /**
         * <p><b>EN:</b> It gets from this block. <p><b>ZH:</b> 从这个方块获取。 <p><b>JA:</b> このブロックから受け取る。
         */
        FEEDS,
        /**
         * <p><b>EN:</b> It is the whole that this block is a part of. <p><b>ZH:</b> 这个方块所属的整体。 <p><b>JA:</b> このブロックが属する全体。
         */
        PART_OF,
        /**
         * <p><b>EN:</b> This block gives it orders. <p><b>ZH:</b> 受这个方块控制。 <p><b>JA:</b> このブロックが指示する相手。
         */
        CONTROLS
    }

    /**
     * <p><b>EN:</b> What goes along a tie. <p><b>ZH:</b> 沿着联系流动的东西。 <p><b>JA:</b> つながりを流れるもの。
     */
    public enum Medium {
        /**
         * <p><b>EN:</b> Energy units. <p><b>ZH:</b> 电能（EU）。 <p><b>JA:</b> 電力（EU）。
         */
        ENERGY,
        /**
         * <p><b>EN:</b> Items. <p><b>ZH:</b> 物品。 <p><b>JA:</b> アイテム。
         */
        ITEMS,
        /**
         * <p><b>EN:</b> Fluids. <p><b>ZH:</b> 流体。 <p><b>JA:</b> 液体。
         */
        FLUID,
        /**
         * <p><b>EN:</b> Heat. <p><b>ZH:</b> 热能。 <p><b>JA:</b> 熱。
         */
        HEAT,
        /**
         * <p><b>EN:</b> Rotation. <p><b>ZH:</b> 动能。 <p><b>JA:</b> 動力。
         */
        KINETIC,
        /**
         * <p><b>EN:</b> Nothing: it only belongs together. <p><b>ZH:</b> 没有东西流动，只是归属。 <p><b>JA:</b> 何も流れない。所属だけ。
         */
        NONE
    }

    /**
     * <p><b>EN:</b> Keeps the first {@link #ROUTE} blocks of the route. <p><b>ZH:</b> 只保留路线的前 {@link #ROUTE} 个方块。
     * <p><b>JA:</b> 経路は最初の {@link #ROUTE} ブロックだけを残す。
     */
    public LatticeRelation {
        to = to.immutable();
        route = route.size() > ROUTE ? List.copyOf(route.subList(0, ROUTE)) : List.copyOf(route);
        load = load < 0 || Double.isNaN(load) ? -1 : Math.min(1, load);
    }

    /**
     * <p><b>EN:</b> A tie with nothing known but that it exists. <p><b>ZH:</b> 只知道存在的联系。 <p><b>JA:</b> あることだけが分かっているつながり。
     */
    public static LatticeRelation of(Kind kind, Medium medium, BlockPos to) { return new LatticeRelation(kind, medium, to, Component.empty(), -1, false, List.of()); }
}
