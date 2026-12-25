package com.miophas.singularity_iteration.core.api.item;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.world.item.ItemStack;

/**
 * <b>EN:</b> An item with technical data of its own (0.1.11.446): a reactor part, a rotor. It writes its figures into the same
 * {@link SpecSheet} as a machine, from the constants that the game calculates with; the tooltip and the handbook show them. The item of
 * a block needs nothing here: its block entity tells the data.
 * <p><b>ZH:</b> 自身带有技术规格的物品，例如反应堆元件和转子。它和机器一样把数值写进 {@link SpecSheet}，取自实际计算所用的常量；
 * 物品提示和手册由此显示。方块物品不需要实现它，规格由方块实体给出。
 * <p><b>JA:</b> それ自体が仕様をもつアイテム（原子炉部品、ローターなど）。機械と同じ {@link SpecSheet} に、実際の計算に使う定数から
 * 数値を書き、アイテムの説明と手引きが表示する。ブロックのアイテムには不要で、ブロックエンティティが仕様を示す。
 */
public interface TechnicalItem {
    /**
     * <b>EN:</b> Writes the figures of {@code stack}. What is left of a used one is not technical data: say it in the tooltip of the item.
     * <p><b>ZH:</b> 写入 {@code stack} 的规格。用过之后剩余多少不属于规格，写在物品自己的提示里。
     * <p><b>JA:</b> {@code stack} の仕様を書く。使用後の残量は仕様ではないので、アイテム自身の説明に書く。
     */
    void specs(ItemStack stack, SpecSheet out);
}
