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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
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
    }

    private static final Map<UUID, Memory> MEMORY = ServerState.byPlayer();
    private static final float ROOM = 4;

    /** What the player chose in the options. */
    public static void wish(ServerPlayer player, int wish) {
        Director.Wish[] all = Director.Wish.values();
        MEMORY.computeIfAbsent(player.getUUID(), k -> new Memory()).wish = all[Math.floorMod(wish, all.length)];
    }

    /** How a suit comes to {@code wearer} now, and the note that it did. {@code distance}: blocks to where it stands. */
    static Plan plan(ServerPlayer owner, LivingEntity wearer, Route route, double distance) {
        Memory m = MEMORY.computeIfAbsent(owner.getUUID(), k -> new Memory());
        long now = owner.server.getTickCount();
        Situation s = look(wearer, distance, (int) Math.min(1_000_000, now - m.last));
        m.last = now;
        Plan plan = Director.plan(s, m.wish, route, m.past, wearer.getRandom().nextInt());
        m.calm = owner == wearer && plan.tempo() != Tempo.COMBAT && plan.tempo() != Tempo.EMERGENCY;
        return plan;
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

    /** The plan of a suit that goes: the same technology, the quiet way. */
    static Plan leave(LivingEntity wearer, Route route) {
        Plan p = Plan.PLAIN.route(route);
        return new Plan(p.route(), p.formation(), p.tempo(), wearer.getRandom().nextInt(), p.settle());
    }

    static Situation look(LivingEntity e, double distance, int since) {
        Vec3 v = e.getKnownMovement();
        boolean water = e.isUnderWater(), airborne = !e.onGround() && !e.isInWater() && !e.isPassenger();
        int hurt = e.getLastHurtByMob() == null ? 10_000 : e.tickCount - e.getLastHurtByMobTimestamp();
        int hit = e.getLastHurtMob() == null ? 10_000 : e.tickCount - e.getLastHurtMobTimestamp();
        return new Situation((float) v.length(), (float) -v.y, airborne ? air(e) : 0, airborne, room(e), water, Math.max(0, Math.min(hurt, hit)),
            e.getHealth() / Math.max(1, e.getMaxHealth()), distance, since);
    }

    /** Blocks of air below the feet, at most 256. */
    private static float air(LivingEntity e) {
        Vec3 from = e.position();
        HitResult hit = e.level().clip(new ClipContext(from, from.add(0, -256, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, e));
        return hit.getType() == HitResult.Type.MISS ? 256 : (float) (from.y - hit.getLocation().y);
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
