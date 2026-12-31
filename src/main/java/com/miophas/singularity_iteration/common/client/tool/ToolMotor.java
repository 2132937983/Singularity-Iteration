// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.tool;

import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_diamond_driller;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_iridium_driller;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_iron_chainsaw;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_iron_driller;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_tool_elc;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * 0.1.11.451: what the motors of the drills and chainsaws in the hands of the players do, for the ear. A motor runs while its
 * player digs and {@link #HOLD} ticks longer, so a tunnel is one sound; it pulls while it bites into a block it is made for.
 */
public final class ToolMotor {
    private ToolMotor() {}

    private static final int HOLD = 8, PART = 2;
    /** The arm of another player starts again every three or four ticks while that player digs. */
    private static final int ARM = 5;
    /** Ticks between two clicks of an empty tool. */
    private static final int CLICK = 40;
    private static final double UP = 1.2;

    private static final class Motor {
        String kind;
        long dug = Long.MIN_VALUE / 2, bit = dug, clicked = dug;
        int variant, arm;
        boolean runs, swings;
    }

    private static final Int2ObjectOpenHashMap<Motor> MOTORS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    public static void report(Minecraft mc, Fleet.Roll roll) {
        long now = mc.level.getGameTime();
        MOTORS.keySet().removeIf((int id) -> mc.level.getEntity(id) == null);
        for (Player p : mc.level.players()) {
            ItemStack tool = p.getMainHandItem();
            String kind = kind(tool.getItem());
            Motor m = MOTORS.get(p.getId());
            if (m != null && !m.kind.equals(kind)) {   // put away
                stop(roll, p, m);
                MOTORS.remove(p.getId());
                m = null;
            }
            if (kind == null) continue;
            if (m == null) {
                MOTORS.put(p.getId(), m = new Motor());
                m.kind = kind;
            }
            boolean near = p.isAlive() && !p.isSpectator() && !p.getAbilities().instabuild && !p.isCreative()
                && p.distanceToSqr(Fleet.listener(mc)) < Fleet.RANGE * Fleet.RANGE;
            BlockState block = !near ? null : p == mc.player ? digs(mc) : digs(p, m);
            boolean fresh = now - m.dug > HOLD;
            if (block != null) {
                m.dug = now;
                m.variant = variant(kind, block);
                if (tool.getItem().getDestroySpeed(tool, block) > 1) m.bit = now;
            }
            if (!near || now - m.dug > HOLD || now < m.dug) { stop(roll, p, m); continue; }
            if (!((mio_icif_tool_elc) tool.getItem()).hasEnoughEnergy(tool)) {
                empty(mc, roll, p, m, now, fresh);
                continue;
            }
            Craft craft = roll.craft(p, PART, kind, UP, SoundSource.PLAYERS, 1);
            if (craft == null) continue;
            craft.variant = m.variant;
            craft.thrust = now - m.bit <= (p == mc.player ? 0 : ARM) ? 1 : 0;
            // The stage takes a body that runs when it first sees it for one that has long been running: one tick at rest, then it starts.
            if (!m.runs && Acoustics.wanted()) craft.running = false;
            m.runs = true;
        }
    }

    private static void stop(Fleet.Roll roll, Player p, Motor m) {
        if (!m.runs) return;
        m.runs = false;
        Craft craft = roll.craft(p, PART, m.kind, UP, SoundSource.PLAYERS, 1);
        if (craft != null) craft.running = false;
    }

    /** The charge gave out at work, or there was none: one click for each try. */
    private static void empty(Minecraft mc, Fleet.Roll roll, Player p, Motor m, long now, boolean fresh) {
        boolean ran = m.runs;
        if (ran) {
            m.runs = false;
            Craft craft = roll.craft(p, PART, m.kind, UP, SoundSource.PLAYERS, 1);
            if (craft != null) { craft.running = false; craft.starved = true; }
        } else if (!fresh || now - m.clicked < CLICK) return;
        m.clicked = now;
        if (ran && Acoustics.wanted()) return;   // the motor that dies says it
        mc.level.playLocalSound(p.getX(), p.getY() + UP, p.getZ(), mio_icif_sounds.TOOL_POWER_EMPTY.get(), SoundSource.PLAYERS, 1, 1, false);
    }

    /** What the own player digs in now. A block that breaks at once is never "being destroyed". */
    @Nullable
    private static BlockState digs(Minecraft mc) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        boolean digs = mc.gameMode.isDestroying() || mc.screen == null && mc.options.keyAttack.isDown()
            && !mc.player.blockActionRestricted(mc.level, pos, mc.gameMode.getPlayerMode()) && state.getDestroyProgress(mc.player, mc.level, pos) >= 1;
        return digs ? state : null;
    }

    /** What another player digs in: the arm that swings starts again before it is through. A single blow does not. */
    @Nullable
    private static BlockState digs(Player p, Motor m) {
        boolean swings = p.swinging && p.swingingArm == InteractionHand.MAIN_HAND, again = swings && m.swings && p.swingTime < m.arm;
        m.swings = swings;
        m.arm = p.swingTime;
        return again && p.pick(p.blockInteractionRange(), 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? p.level().getBlockState(hit.getBlockPos()) : null;
    }

    @Nullable
    private static String kind(Item item) {
        return item instanceof mio_icif_iron_driller ? "drill_iron" : item instanceof mio_icif_diamond_driller ? "drill_diamond"
            : item instanceof mio_icif_iridium_driller ? "drill_iridium" : item instanceof mio_icif_iron_chainsaw ? "chainsaw" : null;
    }

    /** Drill: 0 stone, 1 deepslate, 2 ore, 3 soil. Chainsaw: 0 wood, 1 leaves, wool and the like. */
    private static int variant(String kind, BlockState state) {
        if (kind.equals("chainsaw")) return state.is(BlockTags.LEAVES) || !state.is(BlockTags.MINEABLE_WITH_AXE) ? 1 : 0;
        if (state.is(Tags.Blocks.ORES)) return 2;
        if (state.is(BlockTags.MINEABLE_WITH_SHOVEL)) return 3;
        SoundType sound = state.getSoundType();
        return sound == SoundType.DEEPSLATE || sound == SoundType.DEEPSLATE_BRICKS || sound == SoundType.DEEPSLATE_TILES || sound == SoundType.POLISHED_DEEPSLATE ? 1 : 0;
    }
}
