package com.miophas.singularity_iteration.core.prefab.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * <b>EN:</b> A block entity whose slots are an item handler and that other mods may use as a vanilla {@link Container}
 * (0.1.11.440). Name the slots in {@link #containerItems()}; every method of the container follows from them, with the rules of
 * a chest: a slot that does not exist is empty and takes nothing, and a stack is cut to what its item and
 * {@link #getMaxStackSize()} allow. The slots must report their changes ({@code onContentsChanged} calls {@code setChanged()}).
 * Return slots with a lock and the lock holds here too.
 * <p><b>ZH:</b> 格子由物品处理器提供、又要让其他模组当作原版 {@link Container} 使用的方块实体（0.1.11.440）。在
 * {@link #containerItems()} 里说明用哪些格子，容器的全部方法都由它得出，规则和箱子一样：不存在的格子是空的，也放不进东西；
 * 一叠物品截到物品和 {@link #getMaxStackSize()} 允许的数量。格子变化时必须通知（{@code onContentsChanged} 里调用
 * {@code setChanged()}）。返回带锁的格子，锁在这里同样有效。
 * <p><b>JA:</b> スロットをアイテムハンドラーが持ち、他の MOD からはバニラの {@link Container} として使えるブロックエンティティ
 * （0.1.11.440）。{@link #containerItems()} でスロットを示せば、コンテナのメソッドはすべてそこから決まり、規則はチェストと同じ。
 * 存在しないスロットは空で何も入らず、スタックはアイテムと {@link #getMaxStackSize()} が許す数に切られる。スロットは変化を
 * 知らせること（{@code onContentsChanged} で {@code setChanged()} を呼ぶ）。ロック付きのスロットを返せば、ここでもロックが効く。
 */
public interface ItemHandlerContainer extends Container {
    /**
     * <b>EN:</b> The slots.
     * <p><b>ZH:</b> 格子。
     * <p><b>JA:</b> スロット。
     */
    IItemHandlerModifiable containerItems();

    private static boolean exists(IItemHandler items, int slot) { return slot >= 0 && slot < items.getSlots(); }

    @Override
    default int getContainerSize() { return containerItems().getSlots(); }

    @Override
    default boolean isEmpty() {
        IItemHandler items = containerItems();
        for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    @Override
    default ItemStack getItem(int slot) {
        IItemHandler items = containerItems();
        return exists(items, slot) ? items.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    @Override
    default ItemStack removeItem(int slot, int amount) {
        IItemHandler items = containerItems();
        return amount > 0 && exists(items, slot) ? items.extractItem(slot, amount, false) : ItemStack.EMPTY;
    }

    @Override
    default ItemStack removeItemNoUpdate(int slot) { return removeItem(slot, Integer.MAX_VALUE); }

    @Override
    default void setItem(int slot, ItemStack stack) {
        IItemHandlerModifiable items = containerItems();
        if (!exists(items, slot)) return;
        stack.limitSize(getMaxStackSize(stack));
        items.setStackInSlot(slot, stack);
    }

    @Override
    default void clearContent() {
        IItemHandlerModifiable items = containerItems();
        for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) items.setStackInSlot(i, ItemStack.EMPTY);
    }

    @Override
    default boolean stillValid(Player player) {
        return player != null && this instanceof BlockEntity block && Container.stillValidBlockEntity(block, player);
    }
}
