// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.advent.Director;
import com.miophas.singularity_iteration.common.advent.Plan;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.advent.Situation;
import com.miophas.singularity_iteration.common.advent.Tempo;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.463: looks at what goes on round the wearer when a suit is called, and lets the {@link Director} decide how it comes. Server
 * side. What a player saw lately and what he wished for is kept as long as he is here.
 */
public final class SuitCall {
    private SuitCall() {}

    private static final class Memory {
        final Director.Past past = new Director.Past();
        Director.Wish wish = Director.Wish.ADAPTIVE;
        long last = Long.MIN_VALUE / 2;
        /** 0.1.11.466: server ticks until the last piece of a suit that came in peace is on. */
        long until;
        boolean calm;
        /** 0.1.11.469 (KINESIS): the server tick of the last call that a dangerous fall made an emergency. */
        long alarm = Long.MIN_VALUE / 2;
    }

    /** 0.1.11.469 (KINESIS): how a suit comes, and whether the wearer is falling to a hard landing. */
    record Call(Plan plan, boolean danger) { }

    /** Ticks in which a fall that was an emergency is still the same fall: an emergency begins less than this long before the ground. */
    private static final int SAME_FALL = 40;

    private static final Map<UUID, Memory> MEMORY = ServerState.byPlayer();
    private static final float ROOM = 4;

    /** What the player chose in the options. */
    public static void wish(ServerPlayer player, int wish) {
        Director.Wish[] all = Director.Wish.values();
        MEMORY.computeIfAbsent(player.getUUID(), k -> new Memory()).wish = all[Math.floorMod(wish, all.length)];
    }

    /** How a suit comes to {@code wearer} now, and the note that it did. {@code distance}: blocks to where it stands. */
    static Call plan(ServerPlayer owner, LivingEntity wearer, Route route, double distance) {
        Memory m = MEMORY.computeIfAbsent(owner.getUUID(), k -> new Memory());
        long now = owner.server.getTickCount();
        Situation s = look(wearer, distance, (int) Math.min(1_000_000, now - m.last), owner == wearer && now - m.alarm <= SAME_FALL);
        m.last = now;
        Plan plan = Director.plan(s, m.wish, route, m.past, wearer.getRandom().nextInt());
        m.calm = owner == wearer && plan.tempo() != Tempo.COMBAT && plan.tempo() != Tempo.EMERGENCY;
        boolean danger = s.endangered();
        if (owner == wearer && danger && plan.tempo() == Tempo.EMERGENCY) m.alarm = now;
        return new Call(plan, danger);
    }

    /** 0.1.11.466: the suit that {@link #plan} was made for is on its way; the last piece closes in {@code ticks}. */
    static void sent(ServerPlayer owner, long ticks) {
        Memory m = MEMORY.get(owner.getUUID());
        if (m != null && m.calm) m.until = owner.server.getTickCount() + Math.min(400, ticks);
    }

    /** Pieces are coming to {@code player} and there is no fight: the Wingmen stand a little farther off and let them through. */
    static boolean dressing(ServerPlayer player) {
        Memory m = MEMORY.get(player.getUUID());
        return m != null && player.server.getTickCount() < m.until;
    }

    /** 0.1.11.470: somebody fights, or is about to fall hard: what he asks for has to be quick. */
    public static boolean pressed(ServerPlayer player) {
        Situation s = look(player, 0, 0, false);
        return s.fighting() || s.endangered();
    }

    /** The plan of a suit that goes: the same technology, the quiet way. */
    static Plan leave(LivingEntity wearer, Route route) {
        Plan p = Plan.PLAIN.route(route);
        return new Plan(p.route(), p.formation(), p.tempo(), wearer.getRandom().nextInt(), p.settle());
    }

    /** {@code alarmed}: a fall was an emergency a moment ago; it is the same one as long as the wearer is in the air. */
    static Situation look(LivingEntity e, double distance, int since, boolean alarmed) {
        Vec3 v = e.getKnownMovement();
        boolean water = e.isUnderWater(), airborne = !e.onGround() && !e.isInWater() && !e.isPassenger();
        int hurt = e.getLastHurtByMob() == null ? 10_000 : e.tickCount - e.getLastHurtByMobTimestamp();
        int hit = e.getLastHurtMob() == null ? 10_000 : e.tickCount - e.getLastHurtMobTimestamp();
        Ground ground = airborne ? below(e) : Ground.HERE;
        float speed = (float) v.length(), fall = (float) -v.y;
        return new Situation(speed, fall, ground.height, airborne, room(e), water, Math.max(0, Math.min(hurt, hit)),
            e.getHealth() / Math.max(1, e.getMaxHealth()), distance, since, held(e, speed, fall, ground.height) ? 0 : ground.blow, airborne && alarmed);
    }

    /** 0.1.11.469 (KINESIS): what the wearer comes down on: blocks of air to it, at most {@link #DEEP}, and how much of the blow it gives back. */
    private record Ground(float height, float blow) {
        static final Ground HERE = new Ground(0, 1);
    }

    private static final int DEEP = 256;

    /** What is under the middle and the corners of the feet: whoever comes down on an edge stands on it, whatever lies beside it. */
    private static Ground below(LivingEntity e) {
        double half = Math.max(0, e.getBbWidth() / 2 - 0.01);
        Ground best = new Ground(DEEP, 1);
        for (int i = 0; i < 5; i++) {
            Vec3 from = i == 0 ? e.position() : e.position().add((i & 1) == 0 ? half : -half, 0, i < 3 ? half : -half);
            BlockHitResult hit = e.level().clip(new ClipContext(from, from.add(0, -DEEP, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, e));
            if (hit.getType() == HitResult.Type.MISS) continue;
            float height = (float) (from.y - hit.getLocation().y);
            if (height < best.height) best = new Ground(height, blow(e, hit));
        }
        return best;
    }

    /** The share of the blow of a landing that the game lets through there. */
    private static float blow(LivingEntity e, BlockHitResult hit) {
        BlockPos at = hit.getBlockPos();
        FluidState fluid = e.level().getFluidState(at);
        if (fluid.is(FluidTags.WATER) && hit.getLocation().y <= at.getY() + fluid.getHeight(e.level(), at) + 1e-3) return 0;
        BlockState s = e.level().getBlockState(at);
        if (s.is(Blocks.SLIME_BLOCK)) return e.isSuppressingBounce() ? 1 : 0;
        if (s.is(Blocks.POWDER_SNOW)) return 0;
        if (s.is(Blocks.HAY_BLOCK) || s.is(Blocks.HONEY_BLOCK)) return 0.2F;
        return s.getBlock() instanceof BedBlock ? 0.5F : 1;
    }

    /**
     * The rules of the game let this one down unhurt: flying, or on wings that carry, or with a Slow Falling that lasts to the ground. What
     * a piece of armour would do about the fall does not count: it may be the very piece that comes off in the air.
     */
    private static boolean held(LivingEntity e, float speed, float fall, float height) {
        if (e instanceof Player p && (p.getAbilities().flying || p.getAbilities().invulnerable || p.isSpectator() || !p.level().getGameRules().getBoolean(GameRules.RULE_FALL_DAMAGE))) return true;
        if (e.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE) || e.hasEffect(MobEffects.LEVITATION)) return true;
        if (e.isFallFlying() && (fall <= 0.5F || fall < 0.7F * speed)) return true;      // a steep dive is a fall with wings on
        MobEffectInstance slow = e.getEffect(MobEffects.SLOW_FALLING);
        return slow != null && (slow.isInfiniteDuration() || slow.getDuration() * Math.max(0.4F, fall) >= height);
    }

    /** Free blocks to both sides: a wall on one side is no lack of room, a corridor or a corner is. */
    private static float room(LivingEntity e) {
        Level level = e.level();
        Vec3 from = e.position().add(0, e.getBbHeight() * 0.6, 0);
        float[] free = new float[8];
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            Vec3 to = from.add(Math.sin(a) * ROOM, 0, Math.cos(a) * ROOM);
            HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
            free[i] = hit.getType() == HitResult.Type.MISS ? ROOM : (float) hit.getLocation().distanceTo(from);
        }
        Arrays.sort(free);
        return free[3];
    }

    /** What holds {@code stack} together while it comes. {@code eclipse}: the quantum suit it belongs to has the second shell. */
    public static Route route(ItemStack stack, boolean eclipse) {
        if (SuitModules.isNanoPiece(stack)) return Route.NANO;
        if (SuitModules.isQuantumPiece(stack)) return eclipse ? Route.ECLIPSE : Route.QUANTUM;
        return Route.CARRIER;
    }

    /** The chestplate decides the shell of the whole quantum suit (the client asks the same in {@code SuitShell}). */
    public static boolean eclipse(ItemStack chest) {
        if (!SuitModules.isQuantumPiece(chest) || SuitModules.slotOf(chest) != EquipmentSlot.CHEST) return false;
        FrameCore core = FrameCores.core(chest);
        return core == FrameCore.PROPULSION || core == FrameCore.GRAVITON;
    }

    /** The technology of most of the pieces: the whole call follows it. */
    static Route leading(List<ItemStack> pieces, boolean eclipse) {
        int[] n = new int[Route.values().length];
        for (ItemStack s : pieces) n[route(s, eclipse).ordinal()]++;
        Route best = Route.CARRIER;
        for (Route r : Route.values()) if (r != Route.CARRIER && n[r.ordinal()] > 0 && n[r.ordinal()] >= n[best.ordinal()] || n[r.ordinal()] > n[best.ordinal()]) best = r;
        return best;
    }
}
