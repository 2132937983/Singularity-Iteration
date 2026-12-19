package com.miophas.singularity_iteration.core.api.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Collection;

/**
 * Machine upgrade operations API.
 *
 * <p>Gives methods to install, remove and query upgrade modules.
 * It was split from IMachineAPI to follow the single responsibility principle.
 */
public interface IMachineUpgradeOpsAPI {

    /**
     * Checks if the machine accepts upgrade modules.
     */
    boolean supportsUpgrades(Level world, BlockPos pos);

    /**
     * Gets the upgrade modules that are installed in the machine now.
     */
    Collection<ItemStack> getInstalledUpgrades(Level world, BlockPos pos);

    /**
     * Installs an upgrade module in an empty upgrade slot.
     *
     * <p><b>EN:</b> All or nothing: on false the machine is unchanged and you keep the stack. Since 0.1.11.423; before, a part could go in and the rest was lost.
     * <p><b>ZH:</b> 要么全部放进去，要么什么都不改：返回 false 时机器没有变化，物品仍在你手里。从 0.1.11.423 起如此；在那之前可能只放进去一部分，剩下的就丢了。
     * <p><b>JA:</b> 全部入るか、何も変わらないか。false のとき機械は変わらず、スタックは呼び出し側に残る。0.1.11.423 以降。以前は一部だけ入り、残りが失われることがあった。
     *
     * @return true if the upgrade was installed
     */
    boolean installUpgrade(Level world, BlockPos pos, ItemStack upgrade);

    /**
     * Removes the upgrade module from an upgrade slot. Server side only.
     *
     * @param slot the index inside the upgrade slots (0 = the first upgrade slot), not the container slot index
     * @return the removed upgrade; an empty stack if nothing was removed or on the client
     */
    ItemStack removeUpgrade(Level world, BlockPos pos, int slot);
}
