// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumEvents;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * What the suit does by itself in a fight (0.1.11.447). Each reflex uses an ability of the wearer with its usual price and
 * cooldown, never on credit, and tells the wearer that it did ({@code FX_REFLEX}). The ones that act on other beings are off
 * until the wearer turns them on ({@link Reflex}).
 */
public final class SuitReflex {
    private SuitReflex() {}

    private static boolean on(ServerPlayer player, Reflex reflex) {
        SuitProfile p = SuitProfile.existing(player);
        return p != null && p.reflex(reflex);
    }

    /** The line in the HUD: which reflex worked. */
    static void said(ServerPlayer player, Reflex reflex) {
        SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_REFLEX, reflex.ordinal(), 0, 0));
    }

    /** Before the damage is worked out: a hit that would take the wearer below half health hardens the mesh. */
    public static void beforeHit(ServerPlayer player, float amount) {
        if (!Reflex.mesh(player.getHealth(), player.getMaxHealth(), amount) || !on(player, Reflex.MESH)) return;
        if (NanoSuit.fireByReflex(player, SuitModuleType.KINETIC_MESH)) said(player, Reflex.MESH);
    }

    /** After every reduction: true when the wearer slipped out of phase and the hit goes through. */
    public static boolean deadlyHit(ServerPlayer player, DamageSource source, float amount) {
        if (!Reflex.lethal(player.getHealth() + player.getAbsorptionAmount(), amount) || !on(player, Reflex.PHASE)) return false;
        if (!QuantumEvents.passesThrough(source) || !QuantumActions.fireByReflex(player, SuitModuleType.PHASE_MODULATOR)) return false;
        said(player, Reflex.PHASE);
        return true;
    }

    /** The camouflage would overheat the suit: true when it stops before that. */
    public static boolean coolDown(ServerPlayer player, float heat, float cap) {
        if (!Reflex.cool(heat, cap) || !on(player, Reflex.COOL)) return false;
        said(player, Reflex.COOL);
        return true;
    }

    /** Every 2 ticks: several hostile shots on their way raise the force field. */
    static void tick(ServerPlayer player) {
        if (player.tickCount % 2 != 0 || !on(player, Reflex.FIELD) || !SuitModules.isActive(player, SuitModuleType.DEFLECTOR)) return;
        int coming = 0;
        Vec3 at = player.getBoundingBox().getCenter();
        boolean pvp = QuantumConfig.fieldVsPlayers();
        for (Projectile shot : player.serverLevel().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(Reflex.FIELD_RANGE))) {
            Vec3 v = shot.getDeltaMovement();
            if (v.lengthSqr() < 0.01 || v.dot(at.subtract(shot.position())) <= 0 || QuantumActions.friendly(shot, player, pvp)) continue;
            if (++coming < Reflex.FIELD_SHOTS) continue;
            if (QuantumActions.fireByReflex(player, SuitModuleType.DEFLECTOR)) said(player, Reflex.FIELD);
            return;
        }
    }
}
