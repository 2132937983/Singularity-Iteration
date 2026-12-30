// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.level.block.LiquidBlock;

/**
 * Resonance Deconstruction Field, server side (0.1.8.0).
 *
 * <h2>Specification</h2>
 * <ul>
 *   <li>Active when the unit is installed in the boots or leggings and switched on, the wearer
 *       walks (more than 0.02 blocks per tick horizontally), does not crouch, and may build
 *       (not adventure or spectator mode).</li>
 *   <li>Each tick the field breaks at most {@link Figure#FIELD_BREAK_RATE} blocks, nearest first, in a
 *       sphere of {@link Figure#FIELD_BREAK_RADIUS} blocks around the waist. Blocks below the feet level stay (the
 *       wearer does not fall).</li>
 *   <li>Skipped blocks: air, fluids, unbreakable blocks, blocks harder than
 *       {@link #MAX_HARDNESS}, blocks with a block entity (containers, spawners, machines) and
 *       the block tag {@code mio_icif:resonance_immune}.</li>
 *   <li>Protection: the NeoForge block break event is fired as the wearer (claims can cancel
 *       it) and spawn protection applies.</li>
 *   <li>Drops: as mined with a netherite tool of the right type (pickaxe, shovel, axe, hoe;
 *       no enchantment). They go into the inventory; what does not fit drops at the feet.
 *       Experience orbs appear at the block.</li>
 *   <li>Energy: {@link #BASE_EU} + {@link #EU_PER_HARDNESS} x hardness EU per block from the
 *       suit (the full-set pool applies). Without energy the field stops.</li>
 *   <li>Look (0.1.11.329): {@link ResonancePulse} to the players near the wearer; the vanilla break effect is gone.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class ResonanceField {
    private ResonanceField() {}

    public static final float MAX_HARDNESS = 30.0F;
    public static final long BASE_EU = 60, EU_PER_HARDNESS = 40;
    public static final TagKey<Block> IMMUNE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("mio_icif", "resonance_immune"));

    private static final EntityState<Vec3> LAST = EntityState.perLife();
    /** The places of the sphere by level, nearest first. */
    private static final List<List<BlockPos>> OFFSETS = List.of(offsets(Figure.FIELD_BREAK_RADIUS.base(1)), offsets(Figure.FIELD_BREAK_RADIUS.base(2)),
        offsets(Figure.FIELD_BREAK_RADIUS.base(3)));

    private static List<BlockPos> offsets(double radius) {
        List<BlockPos> out = new ArrayList<>();
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) for (int dy = 0; dy <= 3; dy++) for (int dz = -r; dz <= r; dz++) {
            // centre at the waist (feet + 1): dy 0 = feet layer, dy 3 = above the head
            double cy = dy - 1.0;
            if (dx * dx + cy * cy + dz * dz <= radius * radius) out.add(new BlockPos(dx, dy, dz));
        }
        out.sort((a, b) -> Integer.compare(a.distManhattan(BlockPos.ZERO.above()), b.distManhattan(BlockPos.ZERO.above())));
        return out;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        Vec3 now = player.position();
        Vec3 last = LAST.put(player, now);
        if (last == null || player.isShiftKeyDown() || player.isSpectator() || !player.mayBuild()) return;
        double moved = Math.hypot(now.x - last.x, now.z - last.z);
        if (moved < 0.02 || moved > 4) return;                                // standing, or a teleport
        int tier = SuitModules.level(player, SuitModuleType.RESONANCE_FIELD);
        if (tier <= 0) return;
        ItemStack piece = SuitModules.wornPieceWith(player, SuitModuleType.RESONANCE_FIELD);
        BlockPos feet = player.blockPosition();
        boolean mk2 = tier >= 2;
        int limit = Figure.FIELD_BREAK_RATE.i(tier);
        int broken = 0;
        long[] positions = new long[limit];
        int[] states = new int[limit];
        for (BlockPos off : OFFSETS.get(tier - 1)) {
            if (broken >= limit) break;
            BlockPos pos = feet.offset(off);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() && state.getBlock() instanceof LiquidBlock) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0 || hardness > MAX_HARDNESS || state.hasBlockEntity() || state.is(IMMUNE)) continue;
            long cost = BASE_EU + (long) Math.ceil(hardness * EU_PER_HARDNESS);
            if (!SuitModules.canPay(player, piece, cost)) break;
            if (!level.mayInteract(player, pos) || player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())) continue;
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) continue;
            SuitModules.extract(player, piece, cost);
            shatter(level, player, pos, state);
            positions[broken] = pos.asLong();
            states[broken] = Block.getId(state);
            broken++;
        }
        // 0.1.11.329: the shell, the trembling afterimages, the shards and the sounds are drawn by the clients near the wearer
        // (ResonancePulse); before, a ring of sparks every 3 ticks and the vanilla break of every block
        if (broken > 0 || player.tickCount % ResonancePulse.ALIVE_EVERY == 0 && SuitModules.canPay(player, piece, BASE_EU)) ResonancePulse.send(level, player, mk2, positions, states, broken);
    }

    private static void shatter(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        ItemStack tool = toolFor(state);
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, tool);
        int xp = state.getExpDrop(level, pos, null, player, tool);
        level.removeBlock(pos, false);
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            ItemStack rest = drop.copy();
            if (!player.getInventory().add(rest) && !rest.isEmpty()) Block.popResource(level, player.blockPosition(), rest);
        }
        if (xp > 0) ExperienceOrb.award(level, Vec3.atCenterOf(pos), xp);
    }

    /** A netherite tool of the right type for the drops (no enchantment), else no tool. */
    static ItemStack toolFor(BlockState state) {
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return new ItemStack(Items.NETHERITE_PICKAXE);
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return new ItemStack(Items.NETHERITE_SHOVEL);
        if (state.is(BlockTags.MINEABLE_WITH_AXE)) return new ItemStack(Items.NETHERITE_AXE);
        if (state.is(BlockTags.MINEABLE_WITH_HOE)) return new ItemStack(Items.NETHERITE_HOE);
        return ItemStack.EMPTY;
    }
}
