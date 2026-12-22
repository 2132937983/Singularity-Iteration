// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.processing;

import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * <b>EN:</b> Moves of items between a machine and a neighbour, each finished within one call. The machine's own slots are
 * the side that is trusted, so the neighbour is asked once, for real, and not first with a simulation. An item is in one
 * place at any time: it leaves the giver before the taker gets it. A neighbour that throws has the offer written off (it may
 * have it), and an answer that makes no sense counts as "all taken": never sent twice.
 * <p><b>ZH:</b> 机器与相邻方块之间的物品搬运，每次在一个调用里完成。机器自己的槽位是可信的一方，所以对邻居只做一次真实操作，
 * 不先模拟。物品任何时刻只在一处：先离开给出方，再交给接收方。邻居抛异常时，这一份按已送出处理；返回值不合理时也按全部收下处理，
 * 绝不重复发送。
 * <p><b>JA:</b> 機械と隣のブロックの間のアイテム移動。1 回の呼び出しで完結する。機械自身のスロットは信頼できる側なので、
 * 隣には一度だけ本番の操作をし、先にシミュレーションはしない。アイテムは常に一か所にだけある。隣が例外を投げたらその分は
 * 渡したものとし、おかしな返答は「全部受け取った」とみなして二度と送らない。
 */
public final class ItemMoves {
    private ItemMoves() { }

    /** As {@link ItemStack#isSameItemSameComponents}, quick for the usual stacks without data of their own. */
    public static boolean same(ItemStack a, ItemStack b) {
        return a.getItem() == b.getItem()
            && (a.isComponentsPatchEmpty() && b.isComponentsPatchEmpty() || ItemStack.isSameItemSameComponents(a, b));
    }

    /** Up to {@code max} items from the slot of {@code owner} into {@code to}, existing stacks first; returns how many went. */
    public static int push(BlockEntity owner, StoredItems own, int slot, IItemHandler to, int max) {
        ItemStack kind = own.extractItem(slot, max, true), rest;   // a copy: the neighbour may keep and change what it gets
        int offered = kind.getCount();
        if (offered <= 0) return 0;
        Container chest = chest(to);
        try {
            ItemStack offer = own.take(slot, offered);
            rest = chest == null ? ItemHandlerHelper.insertItemStacked(to, offer, false) : put(chest, offer);
        } catch (RuntimeException | Error failure) {
            own.changed(slot);
            throw failure;
        }
        if (rest == null || rest.getCount() > offered || !rest.isEmpty() && !same(kind, rest))
            rest = ItemStack.EMPTY;
        int moved = offered - rest.getCount();
        // a new stack of the same items: the neighbour may still hold the one that it returned
        giveBack(owner, own, slot, kind.copyWithCount(rest.getCount()));
        if (moved > 0) own.changed(slot);
        return moved;
    }

    /** Up to {@code max} items out of {@code from}, in the order of its slots, into the slot of {@code owner}; returns how many came. */
    public static int pull(BlockEntity owner, IItemHandler from, StoredItems own, int slot, int max) {
        int came = 0;
        Container chest = chest(from);
        ItemStack refused = ItemStack.EMPTY;
        for (int i = 0; i < from.getSlots() && came < max; i++) {
            ItemStack there = from.getStackInSlot(i);
            if (there.isEmpty()) continue;
            ItemStack held = own.getStackInSlot(slot), kind = held;
            int wanted = Math.min(max - came, there.getCount());
            if (held.isEmpty()) {
                if (!refused.isEmpty() && same(refused, there)) continue;
                kind = there.copyWithCount(wanted);
                wanted -= own.insertItem(slot, kind, true).getCount();
                if (wanted <= 0) refused = kind;
            } else if (same(held, there)) {
                wanted = Math.min(wanted, Math.min(own.getSlotLimit(slot), held.getMaxStackSize()) - held.getCount());
                if (wanted <= 0) break;   // full
            } else continue;
            if (wanted <= 0) continue;
            ItemStack got;
            if (chest == null) got = from.extractItem(i, wanted, false);
            else {
                got = there.split(wanted);
                chest.setChanged();
            }
            if (got.isEmpty()) continue;
            if (got.getCount() > wanted) got = got.copyWithCount(wanted);   // more than asked: nobody knows what it gave up
            int count = got.getCount();
            if (own.emptied() || same(kind, got)) {
                giveBack(owner, own, slot, got);   // the slot takes this kind and has room for it
                own.changed(slot);
            } else {
                ItemStack rest = own.insertItem(slot, got, false);
                count -= rest.getCount();
                giveBack(owner, own, slot, rest);
            }
            came += count;
        }
        return came;
    }

    /**
     * The chest or barrel behind {@code handler}, else null. The wrapper of NeoForge tells the neighbours twice about every
     * change; here the stacks change in place, as a hopper does it, and the neighbours hear of it once.
     */
    private static @Nullable Container chest(IItemHandler handler) {
        if (handler.getClass() != InvWrapper.class) return null;
        Container inside = ((InvWrapper) handler).getInv();
        Class<?> kind = inside.getClass();
        return kind == BarrelBlockEntity.class || kind == ChestBlockEntity.class || kind == TrappedChestBlockEntity.class
            || kind == CompoundContainer.class ? inside : null;
    }

    /** Stacks of the same kind first, then empty slots; returns what is left. */
    private static ItemStack put(Container chest, ItemStack stack) {
        int limit = Math.min(stack.getMaxStackSize(), chest.getMaxStackSize()), size = chest.getContainerSize(), empty = size;
        boolean grown = false;
        for (int i = 0; i < size && !stack.isEmpty(); i++) {
            ItemStack held = chest.getItem(i);
            if (held.isEmpty()) {
                empty = Math.min(empty, i);
                continue;
            }
            int more = Math.min(limit - held.getCount(), stack.getCount());
            if (more <= 0 || !same(held, stack)) continue;
            held.grow(more);
            stack.shrink(more);
            grown = true;
        }
        for (int i = empty; i < size && !stack.isEmpty(); i++) {
            if (!chest.getItem(i).isEmpty()) continue;
            chest.setItem(i, stack.split(limit));   // tells the neighbours
            grown = false;
        }
        if (grown) chest.setChanged();
        return stack;
    }

    private static void giveBack(BlockEntity owner, StoredItems own, int slot, ItemStack rest) {
        if (rest.isEmpty()) return;
        if (!own.emptied()) own.giveBack(slot, rest);
        else if (owner.getLevel() != null) Block.popResource(owner.getLevel(), owner.getBlockPos(), rest);   // removed meanwhile
    }
}
