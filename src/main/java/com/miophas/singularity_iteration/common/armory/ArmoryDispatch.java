// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Berth;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.advent.Course;
import com.miophas.singularity_iteration.common.advent.Plan;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.advent.Tempo;
import org.joml.Vector3f;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.445: sends the pieces of a suit on their way, for every kind of call (to a player, to a companion, from a display pod).
 * A piece is either in its slot or with the entity that carries it: when the world does not take the entity (a protection mod may
 * refuse it), the piece goes back to where it was at once.
 */
final class ArmoryDispatch {
    private ArmoryDispatch() {}

    /** Ticks a client gets to hear of a suit before it moves. */
    private static final int AT_ONCE = 2;

    /** Where a suit is: how a piece is taken out and put back, the block it belongs to, its row there, and its way out. */
    record Origin(Function<ArmoryPiece, ItemStack> take, BiFunction<ArmoryPiece, ItemStack, ItemStack> back, GlobalPos home, int set, Vec3 top,
                  @Nullable ArmoryHangarBlockEntity hall, @Nullable ArmorShowcaseBlockEntity pod) {}

    /** {@code latest}: ticks until the last piece is worn; {@code flight}: the longest way (blocks); {@code went}: the pieces under way; {@code near}: out of a bay, and nothing flies. */
    record Sent(long latest, double flight, List<ArmoryPiece> went, boolean near) {
        int pieces() { return went.size(); }
    }

    /** Pays {@code exact} EU for what really left: less than was reserved when the world refused some of the pieces. */
    static void settle(CustomEUEnergyStorage.InternalPayment payment, mio_icif_armory from, long exact) {
        if (exact == payment.amount()) {
            payment.commit();
            return;
        }
        payment.cancel();
        var rest = from.reserveEnergy(exact);
        if (rest != null) rest.commit();
    }

    /**
     * Puts {@code stack} into the pack of {@code player} and leaves what does not fit in it; true when nothing is left. A dead player
     * takes nothing (the game throws that pack away), and neither does a full pack in creative mode (the game would delete the item).
     */
    static boolean pack(ItemStack stack, @Nullable Player player) {
        if (stack.isEmpty()) return true;
        if (player == null || !player.isAlive() || player.isRemoved()) return false;
        if (player.hasInfiniteMaterials() && player.getInventory().getFreeSlot() < 0) return false;
        player.getInventory().add(stack);
        return stack.isEmpty();
    }

    /** An item that no block takes: to {@code player}, and what does not fit falls down at {@code where}. */
    static void hand(ItemStack stack, @Nullable Player player, Entity where) {
        if (pack(stack, player)) return;
        if (where instanceof Player p) p.drop(stack, false);
        else where.spawnAtLocation(stack);
    }

    /**
     * 0.1.11.463: the suit leaves. What goes on round {@code wearer} (the owner or a companion) decides how long it takes and which
     * way it comes ({@link SuitCall}); nothing that is worn comes off before the piece that replaces it is there.
     */
    static Sent send(ServerPlayer owner, LivingEntity wearer, List<ArmoryPiece> pieces, Origin from) { return send(owner, wearer, pieces, from, 0, 0, HAND); }

    /** 0.1.11.485: where a tool comes to: into the hand, and what is there goes away; or into a free place of the pack, and nothing is moved. 0 to 8: that place of the quick bar when it is free, else another one. */
    static final int HAND = -1, PACK = -2;

    /** 0.1.11.470: {@code later}: ticks before the first one leaves, at least; {@code by}: none of them is there before that many ticks. {@code into}: see {@link #HAND}. */
    static Sent send(ServerPlayer owner, LivingEntity wearer, List<ArmoryPiece> pieces, Origin from, int later, long by, int into) {
        ServerLevel to = (ServerLevel) wearer.level();
        boolean same = to.dimension() == from.home.dimension();
        Map<ArmoryPiece, ItemStack> taken = new EnumMap<>(ArmoryPiece.class);
        for (ArmoryPiece p : pieces) {
            ItemStack item = from.take.apply(p);
            if (!item.isEmpty()) taken.put(p, item);
        }
        boolean eclipse = SuitCall.eclipse(taken.getOrDefault(ArmoryPiece.CHEST, wearer.getItemBySlot(EquipmentSlot.CHEST)));
        SuitCall.Call call = SuitCall.plan(owner, wearer, SuitCall.leading(List.copyOf(taken.values()), eclipse), same ? from.top.distanceTo(wearer.position()) : Double.POSITIVE_INFINITY);
        Plan plan = call.plan();
        Tempo tempo = plan.tempo();
        // 0.1.11.470 (BASTION): the suit hangs in a bay and somebody stands before it: it does not fly, it is put on
        Bay bay = from.pod == null || !same || tempo == Tempo.MINIMAL ? null : from.pod.bay();
        if (bay != null && !bay.reaches(wearer)) bay = null;
        int lead = tempo.lead(from.hall == null ? 0 : ArmoryFlight.SEQUENCE_LEAD, call.danger());      // the ring of the hall has to open
        Body body = new Body().standing((float) Math.toRadians(wearer.yBodyRot));
        Vec3 feet = wearer.position(), forward = ArmoryFlight.forward(wearer.yBodyRot);
        List<ArmoryPiece> order = new ArrayList<>();
        for (int i : plan.formation().order()) if (taken.containsKey(ArmoryPiece.VALUES[i])) order.add(ArmoryPiece.VALUES[i]);
        int close = 0;      // ticks from the contact of the first piece to the end of the last
        for (int i = 0; i < order.size(); i++) if (order.get(i).isArmor()) close = i * tempo.stagger + tempo.settle;
        long latest = 0;
        double flight = 0;
        List<ArmoryPiece> went = new ArrayList<>();
        for (ArmoryPiece p : order) {
            ItemStack item = taken.get(p);
            // the chest of somebody in the air holds him at once and shuts over the legs: it takes as long as the rest
            int turn = went.size(), settle = p == ArmoryPiece.CHEST && turn == 0 ? Math.max(tempo.settle, close - tempo.settle / 2) : tempo.settle;
            Route route = p.isArmor() ? SuitCall.route(item, eclipse) : plan.route();
            Plan own = bay == null ? plan.route(route).settle(settle) : Plan.docked(route, tempo, bay.turn(), p.ordinal());
            settle = own.settle();
            Vec3 dock = ArmoryFlight.dockPoint(feet, wearer.getBbHeight(), wearer.yBodyRot, p);
            Vec3 start = ArmoryFlight.launchPoint(dock, from.top, same, p);
            Vector3f meet = Course.meeting(own, p.ordinal(), body, start.subtract(feet).toVector3f(), new Vector3f());
            Vec3 meeting = feet.add(meet.x, meet.y, meet.z);
            ArmoryFlight.Way way = null;
            if (bay == null && from.hall != null && same && from.hall.seat(from.set, p).distanceTo(dock) <= ArmoryFlight.LOCAL_LAUNCH_RANGE) way = from.hall.way(from.set, p, meeting);
            if (way != null) start = way.mouth();
            double length = way != null ? ArmoryFlight.leaveLength(way, meeting, forward, p) : start.distanceTo(meeting) * 1.15;
            int duration = tempo.flight(length), delay = (int) Math.max(Math.max(lead + turn * tempo.stagger, later), by - duration);
            if (bay != null) {      // one line of time for all of them: see Berth
                start = bay.feet();
                length = start.distanceTo(feet);
                delay = AT_ONCE;
                duration = Berth.contact(own.formation(), tempo, p.ordinal());
            }
            ArmoryPieceEntity e = (wearer == owner ? ArmoryPieceEntity.deliver(to, owner, item, p, start, from.home, from.set, delay, duration)
                : ArmoryPieceEntity.deliverTo(to, owner, wearer, item, p, start, from.home, from.set, delay, duration)).by(way).as(own).whole(pieces.size() > 1);
            if (into != HAND && p == ArmoryPiece.MAINHAND) e.packed(into);
            boolean flies;
            try {
                flies = to.addFreshEntity(e);
            } catch (RuntimeException x) {      // a listener of another mod: the item is not lost with it
                Singularity_Iteration.LOGGER.error("[Armory] {} of suit {} cannot fly", p, from.set, x);
                flies = false;
                e.discard();
            }
            if (!flies) {
                hand(from.back.apply(p, e.takeBack()), owner, owner);
                continue;
            }
            went.add(p);
            flight = Math.max(flight, length);
            latest = Math.max(latest, delay + duration + settle);
        }
        if (!went.isEmpty()) SuitCall.sent(owner, latest);
        if (from.pod != null) from.pod.refreshLink();      // what it shows has left
        return new Sent(latest, flight, went, bay != null);
    }
}
