// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.processing;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Public Minecraft loot and NeoForge break-event boundary; no mining/search/reference algorithm. */
public final class MiningLoot {
    private MiningLoot() { }

    /** 0.1.11.251: how an attempt ended. Only {@link #REMOVED} changed the world. */
    public enum Outcome {
        REMOVED,
        /** Not possible right now (the block changed, the chunk is not loaded, loot is still waiting): try again. */
        RETRY,
        /** This block stays: unbreakable, or its break event was cancelled (a claim, for example). Asked before anything is paid. */
        REFUSED,
        /** The drops do not fit. */
        NO_ROOM,
        /** The machine or its tool cannot pay. */
        UNPAID
    }
    public static boolean capture(ServerLevel level, BlockPos pos, ItemStack tool, MachineActionOwner owner, PendingDrops custody,
                                  Predicate<List<ItemStack>> fits) {
        return capture(level, pos, tool, owner, custody, fits, null);
    }
    public static boolean capture(ServerLevel level, BlockPos pos, ItemStack tool, MachineActionOwner owner, PendingDrops custody,
                                  Predicate<List<ItemStack>> fits, MiningPayment.Permit payment) {
        return capture(level, pos, tool, owner, custody, fits, payment, () -> {});
    }
    public static boolean capture(ServerLevel level, BlockPos pos, ItemStack tool, MachineActionOwner owner, PendingDrops custody,
                                  Predicate<List<ItemStack>> fits, MiningPayment.Permit payment, Runnable accountRemoval) {
        return capture(level, pos, tool, owner, custody, fits, payment, accountRemoval, null);
    }
    /** 0.1.10.36: {@code transform} changes the drops before they are checked and staged (a Mining Laser in Super Heat mode smelts them). */
    public static boolean capture(ServerLevel level, BlockPos pos, ItemStack tool, MachineActionOwner owner, PendingDrops custody,
                                  Predicate<List<ItemStack>> fits, MiningPayment.Permit payment, Runnable accountRemoval,
                                  java.util.function.UnaryOperator<List<ItemStack>> transform) {
        return take(level, pos, tool, owner, custody, fits, payment, accountRemoval, transform) == Outcome.REMOVED;
    }
    /** 0.1.11.251: {@link #capture} with the reason when nothing was removed. */
    public static Outcome take(ServerLevel level, BlockPos pos, ItemStack tool, MachineActionOwner owner, PendingDrops custody,
                               Predicate<List<ItemStack>> fits, MiningPayment.Permit payment, Runnable accountRemoval,
                               java.util.function.UnaryOperator<List<ItemStack>> transform) {
        return take(level, pos, tool, owner, custody, fits, payment, accountRemoval, transform, false);
    }
    /**
     * 0.1.11.256: {@code quiet} leaves out the sound and the particles of the broken block. Hundreds of them a second fill
     * the sound engine, so that nothing else is heard.
     */
    public static Outcome take(ServerLevel level, BlockPos pos, ItemStack tool, MachineActionOwner owner, PendingDrops custody,
                               Predicate<List<ItemStack>> fits, MiningPayment.Permit payment, Runnable accountRemoval,
                               java.util.function.UnaryOperator<List<ItemStack>> transform, boolean quiet) {
        if (!level.getServer().isSameThread() || owner == null || !owner.canAct() || !custody.isEmpty()
                || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                || !level.getWorldBorder().isWithinBounds(pos)) return Outcome.RETRY;
        var state = level.getBlockState(pos);
        if (state.isAir()) return payment == null ? Outcome.REMOVED : Outcome.RETRY;
        if (state.getDestroySpeed(level, pos) < 0) return Outcome.REFUSED;
        var actor = FakePlayerFactory.get(level, owner.actorProfile());
        var oldTool = actor.getMainHandItem().copy(); var oldPosition = actor.position();
        if (!custody.beginWorldChange()) return Outcome.RETRY;
        try {
            actor.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
            actor.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
            var event = new BreakBlockEvent(level, pos, state, actor);
            NeoForge.EVENT_BUS.post(event);
            if (event.isCanceled()) return Outcome.REFUSED;
            if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                    || level.getBlockState(pos) != state) return Outcome.RETRY;
            var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), actor, tool.copy());
            if (transform != null) drops = transform.apply(drops);
            if (drops.size() > PendingDrops.MAX_STACKS) return Outcome.REFUSED;
            if (!fits.test(drops)) return Outcome.NO_ROOM;
            if (level.getBlockState(pos) != state || !custody.stage(drops)) return Outcome.RETRY;
            try {
                if (payment != null && !payment.fund()) { custody.cancel(); return Outcome.UNPAID; }
                // Payment inventory callbacks may invalidate the previously checked world target.
                if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                        || level.getBlockState(pos) != state) { custody.cancel(); return Outcome.RETRY; }
            } catch (RuntimeException | Error failure) {
                // We have not attempted removal. Prepared drops must never escape after a payment/callback failure.
                custody.cancel(); throw failure;
            }
            try {
                if (!(quiet ? remove(level, pos, state, actor) : level.destroyBlock(pos, false, actor))) { custody.cancel(); return Outcome.REFUSED; }
            } catch (RuntimeException failure) {
                if (level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4) && level.getBlockState(pos) == state) custody.cancel();
                else if (payment != null) payment.complete(accountRemoval);
                else accountRemoval.run();
                throw failure;
            }
            if (payment != null) payment.complete(accountRemoval);
            else accountRemoval.run();
            return Outcome.REMOVED;
        } finally {
            try {
                actor.setItemInHand(InteractionHand.MAIN_HAND, oldTool);
                actor.setPos(oldPosition.x, oldPosition.y, oldPosition.z);
            } finally { custody.endWorldChange(); }
        }
    }

    /** {@link net.minecraft.world.level.Level#destroyBlock} without its sound and particles. */
    private static boolean remove(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.entity.Entity actor) {
        if (!level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL)) return false;
        level.gameEvent(net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY, pos, net.minecraft.world.level.gameevent.GameEvent.Context.of(actor, state));
        return true;
    }
}
