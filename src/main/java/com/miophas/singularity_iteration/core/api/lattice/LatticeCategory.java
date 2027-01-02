// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.api.lattice;

/**
 * <p><b>EN:</b> What a block is for (public API since 0.1.11.482). The lattice view groups far blocks by it and chooses its layers.
 * <p><b>ZH:</b> 方块的用途（0.1.11.482 起的公开 API）。晶格视界按它合并远处的方块，也按它分层显示。
 * <p><b>JA:</b> ブロックの用途（0.1.11.482 からの公開 API）。格子ビューは遠くのブロックをこれでまとめ、表示の層もこれで選ぶ。
 */
public enum LatticeCategory {
    /**
     * <p><b>EN:</b> Turns materials into others. <p><b>ZH:</b> 加工材料。 <p><b>JA:</b> 材料を加工する。
     */
    PRODUCTION,
    /**
     * <p><b>EN:</b> Makes, changes or carries energy. <p><b>ZH:</b> 产生、转换或输送能量。 <p><b>JA:</b> エネルギーを作る、変える、運ぶ。
     */
    ENERGY,
    /**
     * <p><b>EN:</b> Keeps energy, items or fluids. <p><b>ZH:</b> 储存能量、物品或流体。 <p><b>JA:</b> エネルギー・アイテム・液体を蓄える。
     */
    STORAGE,
    /**
     * <p><b>EN:</b> Moves items or fluids. <p><b>ZH:</b> 搬运物品或流体。 <p><b>JA:</b> アイテムや液体を運ぶ。
     */
    LOGISTICS,
    /**
     * <p><b>EN:</b> Protects a place. <p><b>ZH:</b> 防御设施。 <p><b>JA:</b> 場所を守る。
     */
    DEFENSE,
    /**
     * <p><b>EN:</b> A part of a large structure. <p><b>ZH:</b> 大型结构的一部分。 <p><b>JA:</b> 大型構造物の一部。
     */
    STRUCTURE,
    /**
     * <p><b>EN:</b> Anything else. <p><b>ZH:</b> 其他。 <p><b>JA:</b> その他。
     */
    OTHER
}
