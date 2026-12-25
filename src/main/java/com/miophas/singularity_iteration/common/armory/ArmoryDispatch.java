// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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

    /** Where a suit is: how a piece is taken out and put back, the block it belongs to, its row there, and its way out. */
    record Origin(Function<ArmoryPiece, ItemStack> take, BiFunction<ArmoryPiece, ItemStack, ItemStack> back, GlobalPos home, int set, Vec3 top,
                  @Nullable ArmoryHangarBlockEntity hall) {}

    /** {@code latest}: ticks until the last piece is worn; {@code flight}: the longest way (blocks); {@code went}: the pieces under way. */
    record Sent(long latest, double flight, List<ArmoryPiece> went) {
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

    /** {@code lead}: ticks of warning before the first piece. {@code wearer} is the owner or a companion. */
    static Sent send(ServerPlayer owner, LivingEntity wearer, List<ArmoryPiece> pieces, Origin from, int lead) {
        ServerLevel to = (ServerLevel) wearer.level();
        boolean same = to.dimension() == from.home.dimension();
        Vec3 forward = ArmoryFlight.forward(wearer.yBodyRot);
        long latest = 0;
        double flight = 0;
        List<ArmoryPiece> went = new ArrayList<>();
        for (ArmoryPiece p : pieces) {
            ItemStack item = from.take.apply(p);
            if (item.isEmpty()) continue;
            Vec3 dock = ArmoryFlight.dockPoint(wearer.position(), wearer.getBbHeight(), wearer.yBodyRot, p), hold = ArmoryFlight.holdPoint(dock, wearer.yBodyRot);
            ArmoryFlight.Way way = null;
            if (from.hall != null && same && from.hall.seat(from.set, p).distanceTo(dock) <= ArmoryFlight.LOCAL_LAUNCH_RANGE) way = from.hall.way(from.set, p, hold);
            Vec3 start = way != null ? way.mouth() : ArmoryFlight.launchPoint(dock, from.top, same, p);
            double length = way != null ? ArmoryFlight.leaveLength(way, hold, forward, p) : ArmoryFlight.approachLength(start, hold, forward, p);
            int duration = ArmoryFlight.ticksFor(length), delay = lead + went.size() * ArmoryFlight.STAGGER;      // the warning first, then one piece at a time
            ArmoryPieceEntity e = (wearer == owner ? ArmoryPieceEntity.deliver(to, owner, item, p, start, from.home, from.set, delay, duration)
                : ArmoryPieceEntity.deliverTo(to, owner, wearer, item, p, start, from.home, from.set, delay, duration)).by(way);
            if (!to.addFreshEntity(e)) {
                hand(from.back.apply(p, e.takeBack()), owner, owner);
                continue;
            }
            went.add(p);
            flight = Math.max(flight, length);
            latest = Math.max(latest, delay + ArmoryFlight.arrivalTicks(duration));
        }
        return new Sent(latest, flight, went);
    }
}
