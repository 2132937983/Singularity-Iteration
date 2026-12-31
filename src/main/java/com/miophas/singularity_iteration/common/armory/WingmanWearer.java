// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Wearer;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCoreState;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.450: what the squad knows of the suit its owner wears ({@link Wearer}). It reads what is there and makes nothing: an owner in
 * leather, or without any suit, is one whose suit never fails them.
 */
final class WingmanWearer {
    /** Share of the coherence, and of the heat a suit stands, from which one action more is one too many. */
    private static final double THIN = 0.18, HOT = 0.85;
    /** Ticks after the dark in which there is little in hand; ticks an owner who swings a tool counts as at work. */
    private static final int WAKES = 80, WORKS = 60;
    /** Blocks a tick from which the owner is on the way somewhere. */
    private static final double TRAVELS = 0.17;

    private long darkAt = Long.MIN_VALUE / 2, workedAt = Long.MIN_VALUE / 2;
    private int walks;
    private Wearer last = Wearer.PLAIN;

    /** As it was when the squad thought last. */
    Wearer last() { return last; }

    Wearer look(ServerPlayer player, Vec3 velocity, long now) {
        if (player.swinging || player.containerMenu != player.inventoryMenu) workedAt = now;
        walks = velocity.horizontalDistance() > TRAVELS ? Math.min(walks + 1, 40) : Math.max(0, walks - 2);
        SuitProfile p = SuitProfile.existing(player);
        boolean fights = p != null && p.isFighting(now) || player.tickCount - player.getLastHurtMobTimestamp() < 100 && player.getLastHurtMob() != null
            || player.tickCount - player.getLastHurtByMobTimestamp() < 100 && player.getLastHurtByMob() != null;
        Wearer.Doing doing = fights ? Wearer.Doing.FIGHT : walks > 12 ? Wearer.Doing.TRAVEL : now - workedAt < WORKS ? Wearer.Doing.WORK : Wearer.Doing.REST;
        return last = suit(player, p, doing, now);
    }

    private Wearer suit(ServerPlayer player, SuitProfile p, Wearer.Doing doing, long now) {
        double power = WingmanCharge.share(player);
        boolean hidden = NanoSuit.camoActive(player) || player.isInvisible();
        Wearer.Stage stage = Wearer.Stage.STEADY;
        int left = 0;
        if (p != null && FrameCores.eclipse(player)) {
            Totality.Phase phase = p.totality.phase(now);
            if (phase == Totality.Phase.RUNS) return new Wearer(Wearer.Stage.SURGE, p.totality.left(now), power, hidden, doing);
            if (phase == Totality.Phase.WANES) return new Wearer(Wearer.Stage.WANES, p.totality.left(now), power, hidden, doing);
            if (phase == Totality.Phase.DARK) { stage = Wearer.Stage.DARK; left = p.totality.darkLeft(now); }
        }
        QuantumCoreState q = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        if (q != null && q.decoherentTicks > left && quantum(player)) { stage = Wearer.Stage.DARK; left = q.decoherentTicks; }
        if (stage == Wearer.Stage.DARK) {
            darkAt = now;
            return new Wearer(stage, left, power, hidden, doing);
        }
        if (now - darkAt < WAKES) return new Wearer(Wearer.Stage.WAKES, (int) (WAKES - (now - darkAt)), power, hidden, doing);
        if (q != null && quantum(player) && QuantumCore.corePiece(player) != null && q.coherence < QuantumCore.max(player) * THIN) stage = Wearer.Stage.STRAINED;
        NanoCoreState n = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        if (n != null && NanoSuit.wearsNano(player) && (n.overheated || n.heat > NanoSuit.heatCap(player) * HOT)) stage = Wearer.Stage.STRAINED;
        return new Wearer(stage, 0, power, hidden, doing);
    }

    private static boolean quantum(ServerPlayer player) {
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) if (SuitModules.isQuantumPiece(player.getItemBySlot(slot))) return true;
        return false;
    }
}
