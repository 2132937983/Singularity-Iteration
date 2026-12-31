// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import net.neoforged.neoforge.common.Tags;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.tags.ItemTags;
import net.minecraft.core.component.DataComponents;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.api.item.ChargePriority;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import java.util.List;
import java.util.ArrayList;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCoreState;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumEvents;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreDataComponents;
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
        if (!Reflex.mesh(player.getHealth() + player.getAbsorptionAmount(), player.getMaxHealth(), amount) || !on(player, Reflex.MESH)) return;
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

    /**
     * Once a second, and after each block the wearer breaks ({@code broke}): the electric tools and weapons in the hands are charged
     * from the suit, whatever energy they speak, for the ticks since the last time.
     */
    static void feed(ServerPlayer player, SuitProfile p, boolean broke) {
        if (!p.reflex(Reflex.FEED) || p.shed || player.isCreative()) return;
        long now = player.level().getGameTime();
        int ticks = (int) Math.max(0, Math.min(20, now - p.fedAt));
        if (ticks == 0) return;
        ItemStack[] pieces = SuitEnergyPool.fullSet(player);
        if (pieces == null) pieces = suitPieces(player);
        if (pieces.length == 0) return;
        long held = SuitEnergyPool.stored(pieces), capacity = 0;
        boolean quantum = false;
        for (ItemStack piece : pieces) {
            if (piece.getItem() instanceof AbstractElectricArmor armor) capacity += armor.getMaxEnergy(piece);
            quantum |= SuitModules.isQuantumPiece(piece);
        }
        if (held <= capacity * (double) Reflex.FEED_FLOOR) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack item = player.getItemInHand(hand);
            if (!takes(item)) continue;
            // the client starts a block again when the tool in the hand changes. It knows the energy of this mod's items
            // (BlockBreakResetMixin); a tool of another mod is charged between two blocks
            if (!broke && player.swinging && !item.has(CoreDataComponents.BATTERY_ENERGY.get())) continue;
            float charge = ArmoryItemEnergy.fraction(item);
            long give = Reflex.feed(held, capacity, charge, ArmoryItemEnergy.room(item), ArmoryItemEnergy.rate(item), quantum, ticks);
            // the suit pays first what the item will take, so nothing is made and nothing is lost
            long paid = give <= 0 ? 0 : SuitEnergyPool.drain(pieces, ArmoryItemEnergy.charge(item, give, true));
            if (paid <= 0) continue;
            ArmoryItemEnergy.charge(item, paid, false);
            p.fedAt = now;
            if (charge < Reflex.FEED_SAY) said(player, Reflex.FEED);
            return;
        }
    }

    private static ItemStack[] suitPieces(ServerPlayer player) {
        List<ItemStack> out = new ArrayList<>(4);
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) if (SuitModules.isSuitPiece(player.getItemBySlot(slot))) out.add(player.getItemBySlot(slot));
        return out.toArray(ItemStack[]::new);
    }

    /** Tools and weapons of any mod that hold energy; no battery, no armor, nothing that the wearer took out of charging. */
    private static boolean takes(ItemStack item) {
        return !item.isEmpty() && item.getCount() == 1 && ChargePriority.of(item) != ChargePriority.OFF && wields(item);
    }

    /** A tool or a weapon, electric or of a kind that may be; no battery and no armor. */
    public static boolean wields(ItemStack item) {
        var api = MioIcifAPI.instance().getItemAPI();
        if (api.isElectricTool(item)) return true;
        return !api.isBattery(item) && !api.isElectricArmor(item) && (item.has(DataComponents.TOOL) || item.is(Tags.Items.TOOLS)
            || item.is(ItemTags.WEAPON_ENCHANTABLE) || item.getItem() instanceof ProjectileWeaponItem);
    }

    /** Every 2 ticks: several hostile shots on their way raise the force field. */
    static void tick(ServerPlayer player) {
        if (player.tickCount % 2 != 0 || !on(player, Reflex.FIELD) || !SuitModules.isActive(player, SuitModuleType.DEFLECTOR)) return;
        QuantumCoreState s = QuantumCore.state(player);
        // 0.1.11.450: in the totality the field costs nothing, as its own check has it (a suit that began it with little left never raised it)
        if (s.fieldOn || !Reflex.fieldHolds(0, s.totality ? Float.MAX_VALUE : s.coherence - QuantumConfig.fieldStartCost(), QuantumCore.max(player))) return;
        if (coming(player, Reflex.FIELD_SHOTS) < Reflex.FIELD_SHOTS) return;
        if (!QuantumActions.fireByReflex(player, SuitModuleType.DEFLECTOR)) return;
        s.fieldQuiet = 0;
        said(player, Reflex.FIELD);
    }

    /** Hostile shots on their way to the wearer within the reach of the field reflex, counted up to {@code enough}. */
    public static int coming(ServerPlayer player, int enough) {
        int coming = 0;
        Vec3 at = player.getBoundingBox().getCenter();
        boolean pvp = QuantumConfig.fieldVsPlayers();
        for (Projectile shot : player.serverLevel().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(Reflex.FIELD_RANGE))) {
            Vec3 v = shot.getDeltaMovement();
            if (v.lengthSqr() < 0.01 || v.dot(at.subtract(shot.position())) <= 0 || QuantumActions.friendly(shot, player, pvp)) continue;
            if (++coming >= enough) break;
        }
        return coming;
    }
}
