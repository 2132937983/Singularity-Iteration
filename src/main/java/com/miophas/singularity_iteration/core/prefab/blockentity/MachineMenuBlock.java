package com.miophas.singularity_iteration.core.prefab.blockentity;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> A block that knows the title and the menu of its machine (0.1.11.415). The energy, heat and kinetic base
 * block entities ask their block first, so a machine made from a table does not override {@code getDisplayName} and
 * {@code createMenu}. A block entity that overrides them keeps its own answer.
 * <p><b>ZH:</b> 知道自己机器标题和菜单的方块（0.1.11.415）。能量、热能和动能方块实体基类会先询问方块，
 * 所以用表格定义的机器不必重写 {@code getDisplayName} 和 {@code createMenu}。重写了这两个方法的方块实体仍以自己的为准。
 * <p><b>JA:</b> 機械のタイトルとメニューを知っているブロック（0.1.11.415）。エネルギー・熱・運動の基底ブロックエンティティは
 * まずブロックに問い合わせるため、表で定義した機械は {@code getDisplayName} と {@code createMenu} を上書きしなくてよい。
 * 上書きしたブロックエンティティは自身の答えを使う。
 */
public interface MachineMenuBlock {
    /** The screen title of {@code machine}, or null when this block names none. */
    @Nullable Component machineTitle(BlockEntity machine);

    /** A new menu for {@code machine}, or null when it has none. */
    @Nullable AbstractContainerMenu machineMenu(int id, Inventory inventory, BlockEntity machine);

    /** The title from the block of {@code machine}, else the one of {@code fallbackKey}. */
    static Component titleOf(BlockEntity machine, String fallbackKey) {
        Component title = machine.getBlockState().getBlock() instanceof MachineMenuBlock block ? block.machineTitle(machine) : null;
        return title != null ? title : Component.translatable(fallbackKey);
    }

    /** The menu from the block of {@code machine}, else null. */
    static @Nullable AbstractContainerMenu menuOf(int id, Inventory inventory, BlockEntity machine) {
        return machine.getBlockState().getBlock() instanceof MachineMenuBlock block ? block.machineMenu(id, inventory, machine) : null;
    }
}
