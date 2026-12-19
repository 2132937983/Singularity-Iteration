package com.miophas.singularity_iteration.core.api.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Generator query API.
 *
 * <p>Gives queries for generator fuel, burn state and energy generation.
 * It was split from IMachineAPI to follow the single responsibility principle.
 */
public interface IGeneratorQueryAPI {

    /**
     * Checks if the generator is burning fuel.
     */
    boolean isGeneratorBurning(Level world, BlockPos pos);

    /**
     * Gets the remaining burn time of the current fuel.
     *
     * @return the remaining burn time (ticks)
     */
    int getGeneratorBurnTime(Level world, BlockPos pos);

    /**
     * Gets the total burn time of the current fuel.
     *
     * @return the total burn time (ticks)
     */
    int getGeneratorBurnDuration(Level world, BlockPos pos);

    /**
     * Gets the energy generation rate of the generator.
     *
     * @return the generation rate (EU/tick)
     */
    long getGeneratorEnergyRate(Level world, BlockPos pos);

    /**
     * Gets the item in the fuel slot of the generator.
     */
    ItemStack getGeneratorFuelSlot(Level world, BlockPos pos);

    /**
     * Adds fuel to the fuel slot of the generator. The fuel that is there stays.
     *
     * <p><b>EN:</b> All or nothing: on false the machine is unchanged and you keep the stack. Since 0.1.11.423; before, a part could go in and the rest was lost.
     * <p><b>ZH:</b> 要么全部放进去，要么什么都不改：返回 false 时机器没有变化，物品仍在你手里。从 0.1.11.423 起如此；在那之前可能只放进去一部分，剩下的就丢了。
     * <p><b>JA:</b> 全部入るか、何も変わらないか。false のとき機械は変わらず、スタックは呼び出し側に残る。0.1.11.423 以降。以前は一部だけ入り、残りが失われることがあった。
     *
     * @return true if all of the stack went in
     */
    boolean setGeneratorFuelSlot(Level world, BlockPos pos, ItemStack stack);
}
