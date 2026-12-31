// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoPart;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

/**
 * Suit-module and Frame Core linkages for deployed Wingmen:
 * <ul>
 *   <li><b>Max Health scaling</b>: Living Nano Lining (+2.5 HP/piece) and Resonance Field (+4/+8 HP)
 *       raise the Wingman's durability above its base 20 HP.</li>
 *   <li><b>Out-of-combat self-repair</b>: Nano/Quantum Wingmen regenerate HP after 5 s out of combat
 *       at a modest EU cost (doubled with Living Nano Lining or Bio-Stim); any other Wingman mends enough to fight on after it
 *       broke off badly hurt (0.1.11.433).</li>
 *   <li><b>Solar recharging</b>: Solar Array Frame Cores and Solar Skin recharge the Wingman's suit
 *       and sortie reserve under open sky.</li>
 *   <li><b>Weapon power direct feed</b>: Electric weapons draw charge directly from the Wingman's
 *       suit battery / sortie reserve instead of stalling out.</li>
 *   <li><b>Point-defense &amp; damage reduction</b>: Deflector widens the intercept range, shortens its
 *       interval and adds intercept charges (4, 6, 8; 0.1.11.304); Resonance Field scales damage taken (x0.85, x0.75).</li>
 * </ul>
 */
public final class WingmanSuitSynergy {
    private WingmanSuitSynergy() {}

    private static final ResourceLocation HP_MOD_ID = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_suit_hp");
    /** Out-of-combat delay before self-repair starts (5 seconds). */
    public static final int SELF_REPAIR_DELAY_TICKS = 100;
    /** 0.1.11.433: the same for one that broke off badly hurt. */
    public static final int MEND_DELAY_TICKS = 40;
    /** EU paid per self-repair pulse (1/s). */
    public static final long SELF_REPAIR_EU = 160L;
    /** Base and Deflector-boosted point-defense intercept radii (blocks). */
    public static final double BASE_INTERCEPT_RADIUS = 5.0;
    public static final double DEFLECTOR_INTERCEPT_RADIUS = 7.5;
    public static final double DEFLECTOR_MK2_INTERCEPT_RADIUS = 8.5;

    private static final ResourceLocation SHIELD_MOD_ID = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_suit_shield");
    private static final ResourceLocation KNOCK_MOD_ID = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_suit_knockback");
    /** 0.1.11.312 (P6): ticks without a hit before the shield comes back, and the EU per point of it. */
    public static final int SHIELD_DELAY_TICKS = 80;
    public static final long SHIELD_EU = 300L;

    /**
     * Updates the module profile ({@link WingmanModules}) and from it the transient health, shield (the absorption cap) and
     * knockback resistance modifiers. 0.1.11.312 (P6): by the suit class too, not the lining and the resonance field alone.
     */
    public static void syncSuitAttributes(WingmanEntity w) {
        List<ItemStack> armor = new ArrayList<>(4);
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) armor.add(w.getItemBySlot(s));
        WingmanModules.Profile p = WingmanModules.of(armor);
        w.setModules(p);
        boolean wasFull = w.getHealth() >= w.getMaxHealth() - 0.1F;
        modifier(w, Attributes.MAX_HEALTH, HP_MOD_ID, p.health());
        if (wasFull && w.getHealth() < w.getMaxHealth()) w.setHealth(w.getMaxHealth());
        if (w.getHealth() > w.getMaxHealth()) w.setHealth(w.getMaxHealth());
        modifier(w, Attributes.MAX_ABSORPTION, SHIELD_MOD_ID, p.shield());
        if (w.getAbsorptionAmount() > p.shield()) w.setAbsorptionAmount(p.shield());
        modifier(w, Attributes.KNOCKBACK_RESISTANCE, KNOCK_MOD_ID, p.knockbackResist());
    }

    private static void modifier(WingmanEntity w, Holder<Attribute> attribute,
                                 ResourceLocation id, double amount) {
        var attr = w.getAttribute(attribute);
        if (attr == null) return;
        AttributeModifier existing = attr.getModifier(id);
        if (amount <= 0.0) {
            if (existing != null) attr.removeModifier(id);
        } else if (existing == null || Math.abs(existing.amount() - amount) > 0.01) {
            attr.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /** 0.1.11.312 (P6): the shield comes back a point a second after {@link #SHIELD_DELAY_TICKS} without a hit, for EU. */
    private static void tickShield(WingmanEntity w) {
        float cap = w.modules().shield();
        if (cap <= 0 || w.getAbsorptionAmount() >= cap || w.tickCount - w.lastHurtTick < SHIELD_DELAY_TICKS) return;
        if (paySuitOrReserve(w, SHIELD_EU)) w.setAbsorptionAmount(Math.min(cap, w.getAbsorptionAmount() + 1));
    }

    /** Once-per-second server tick: solar charging, weapon power feed, and out-of-combat self-repair. */
    public static void tickSecond(WingmanEntity w, ServerLevel world, int outOfCombatTicks) {
        WingmanSkills.scheme(w);
        syncSuitAttributes(w);
        tickSolarRecharge(w, world);
        rechargeWeapon(w, 4_000L);
        tickShield(w);
        // 0.1.11.312 (P6): the kinetic generator charges the reserve while it fights
        long gen = w.modules().generate();
        if (gen > 0 && outOfCombatTicks < 40) {
            long cap = Math.round(WingmanConfig.reserveEu() * w.modules().reserve());
            if (w.upkeep.reserve() < cap) w.upkeep.setReserve(Math.min(cap, w.upkeep.reserve() + gen));
        }
        // 0.1.11.433: one that broke off mends as soon as nothing has hit it for a moment
        if (outOfCombatTicks >= (w.duty.withdrawing() ? Math.min(MEND_DELAY_TICKS, w.modules().repairDelay()) : w.modules().repairDelay())) {
            tickSelfRepair(w, world);
        }
    }

    /** Recharges the Wingman's electric armor and sortie reserve from Solar Array Core / Micro Capacitor (0.1.11.447: the solar skin is part of it). */
    private static void tickSolarRecharge(WingmanEntity w, ServerLevel world) {
        BlockPos pos = w.blockPosition().above();
        if (!world.canSeeSky(pos)) return;
        boolean day = world.isDay() && !world.isRainingAt(pos);           // 0.1.11.342: rain where it stands
        long perTick = 0;
        ItemStack head = w.getItemBySlot(EquipmentSlot.HEAD);
        FrameCore core = FrameCores.core(head);
        if (core != null && core.isSolar()) {
            perTick += day ? core.solarDay() : core.solarNight();
        }
        if (day && NanoPart.SOLAR_SKIN.enabled()) perTick += Math.round(Figure.SUN_EU.at(maxModuleTier(w, SuitModuleType.MICRO_CAPACITOR)));   // the player's numbers
        if (perTick <= 0) return;
        long generated = perTick * 20L;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            if (generated <= 0) break;
            ItemStack piece = w.getItemBySlot(s);
            if (piece.isEmpty()) continue;
            long took = ArmoryItemEnergy.charge(piece, generated, false);
            generated -= took;
        }
        if (generated > 0) {
            long cap = Math.round(WingmanConfig.reserveEu() * w.modules().reserve());   // 0.1.11.447: with the capacitor, as everywhere
            if (cap > 0 && w.upkeep.reserve() < cap) {
                w.upkeep.setReserve(Math.min(cap, w.upkeep.reserve() + generated));
            }
        }
    }

    /** 0.1.11.454: ticks without a repair after which the next one is a new one: it is heard when it begins, not every second. */
    private static final int PATCH_AGAIN = 100;

    /**
     * Self-repairs a Wingman out of combat using suit/reserve EU: a Nano/Quantum suit to the full, 0.1.11.433: any other only
     * while it is badly hurt ({@link WingmanDuty#withdrawing}), enough to go back in. Before, plain armor never mended.
     */
    private static void tickSelfRepair(WingmanEntity w, ServerLevel world) {
        // 0.1.11.450: its parts are patched along with it, and after it is whole again as long as a patch does something for them
        if (w.getHealth() >= w.getMaxHealth() && !w.frame.patchable()) return;
        boolean hasSuit = false;
        boolean hasLining = false;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = w.getItemBySlot(s);
            if (piece.isEmpty() || !SuitModules.isSuitPiece(piece)) continue;
            hasSuit = true;
            if (SuitModules.hasLivingLining(piece)) hasLining = true;
        }
        if (!hasSuit && !w.duty.withdrawing()) return;
        if (!payMending(w, world)) return;
        float heal = (hasLining ? 2.0F : 1.0F) + w.modules().repairHeal();   // 0.1.11.312 (P6): self-repair module
        w.heal(heal);
        w.frame.mend(heal, false);
        if (w.tickCount - w.patchedTick > PATCH_AGAIN) w.sound(mio_icif_sounds.WINGMAN_PATCH.get(), 0.8F, 1.0F);
        w.patchedTick = w.tickCount;
        world.sendParticles(hasLining ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.ELECTRIC_SPARK,
            w.getX(), w.getY() + 1.0, w.getZ(), 3, 0.3, 0.4, 0.3, 0.02);
    }

    /** Feeds EU from a Nano/Quantum Wingman's electric armor / sortie reserve into its held electric weapon. */
    public static boolean rechargeWeapon(WingmanEntity w, long maxEu) {
        if (!hasSuitPiece(w)) return false;
        ItemStack weapon = w.getMainHandItem();
        if (weapon.isEmpty()) return false;
        long room = ArmoryItemEnergy.room(weapon);
        if (room <= 0) return false;
        // 0.1.11.308 (audit C12): the gun never takes the last WEAPON_FLOOR_SECONDS of upkeep (it drained the reserve and the
        // Wingman flew home "out of power" after a few rockets)
        long spare = w.upkeep.suitStored() + w.upkeep.reserve() - weaponFloor();
        long want = Math.min(Math.min(room, maxEu), spare);
        if (want <= 0) return false;
        long drawn = drawSuitOrReserve(w, want);
        if (drawn <= 0) return false;
        long charged = ArmoryItemEnergy.charge(weapon, drawn, false);
        if (charged < drawn) {
            // Return any unused EU to reserve so nothing is wasted; 0.1.11.308 (audit C12): never above the full reserve
            long cap = Math.max(WingmanConfig.reserveEu(), w.upkeep.reserve());
            w.upkeep.setReserve(Math.min(cap, w.upkeep.reserve() + (drawn - charged)));
        }
        return charged > 0;
    }

    /** 0.1.11.308 (audit C12): seconds of upkeep the weapon feed leaves in the suit and the reserve. */
    public static final int WEAPON_FLOOR_SECONDS = 120;

    /** EU the weapon feed leaves for upkeep (at most the full reserve). */
    static long weaponFloor() {
        return Math.min(WingmanConfig.reserveEu(), WingmanConfig.upkeepEuPerSecond() * WEAPON_FLOOR_SECONDS);
    }

    public static boolean hasSuitPiece(WingmanEntity w) {
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = w.getItemBySlot(s);
            if (!piece.isEmpty() && SuitModules.isSuitPiece(piece)) return true;
        }
        return false;
    }

    /** Point-defense intercept radius. */
    public static double interceptRadius(WingmanEntity w) {
        int tier = maxModuleTier(w, SuitModuleType.DEFLECTOR);
        if (tier >= 2) return DEFLECTOR_MK2_INTERCEPT_RADIUS;
        if (tier == 1) return DEFLECTOR_INTERCEPT_RADIUS;
        return BASE_INTERCEPT_RADIUS;
    }

    /** Point-defense intercept cooldown (ticks). */
    public static int interceptCooldown(WingmanEntity w) {
        return maxModuleTier(w, SuitModuleType.DEFLECTOR) > 0 ? 2 : 3;
    }

    /** Incoming damage multiplier from Resonance Field module (1.0 without). */
    public static float damageMultiplier(WingmanEntity w) {
        int tier = maxModuleTier(w, SuitModuleType.RESONANCE_FIELD);
        if (tier >= 2) return 0.75F;
        if (tier == 1) return 0.85F;
        return 1.0F;
    }

    public static boolean hasModule(WingmanEntity w, SuitModuleType type) {
        return maxModuleTier(w, type) > 0;
    }

    /** 0.1.11.304 (C4): the Deflector tier of the suit (0 without, 1, 2 for the Mk II). */
    public static int deflectorTier(WingmanEntity w) { return maxModuleTier(w, SuitModuleType.DEFLECTOR); }

    public static int maxModuleTier(WingmanEntity w, SuitModuleType type) {
        int best = 0;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = w.getItemBySlot(s);
            if (!piece.isEmpty() && SuitModules.runs(piece, type.id())) best = Math.max(best, SuitModules.tier(piece, type.id()));   // 0.1.11.447: what runs
        }
        return best;
    }

    /** Draws up to {@code want} EU from the Wingman's electric armor pool, then its sortie reserve. */
    static long drawSuitOrReserve(WingmanEntity w, long want) {
        if (want <= 0) return 0;
        long drawn = 0;
        var api = MioIcifAPI.instance().getItemAPI();
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            if (drawn >= want) break;
            ItemStack piece = w.getItemBySlot(s);
            if (piece.isEmpty() || !api.isElectricArmor(piece) || SuitEnergyPool.available(w, piece) <= 0) continue;
            drawn += SuitEnergyPool.payPart(w, piece, want - drawn);
        }
        if (drawn < want && w.upkeep.reserve() > 0) {
            long take = Math.min(w.upkeep.reserve(), want - drawn);
            w.upkeep.setReserve(w.upkeep.reserve() - take);
            drawn += take;
        }
        return drawn;
    }

    /** 0.1.11.433: the repair is paid like the flight: by the suit, the reserve, then the Armory; free where the flight is. */
    private static boolean payMending(WingmanEntity w, ServerLevel world) {
        if (WingmanConfig.upkeepEuPerSecond() <= 0 || paySuitOrReserve(w, SELF_REPAIR_EU)) return true;
        mio_icif_armory home = w.loadedArmory(world);
        var payment = home == null ? null : home.reserveEnergy(SELF_REPAIR_EU);
        if (payment == null) return false;
        payment.commit();
        return true;
    }

    /** Pays exactly {@code cost} EU if available across suit + reserve, returning true on success. */
    static boolean paySuitOrReserve(WingmanEntity w, long cost) {
        if (cost <= 0) return true;
        if (w.upkeep.suitStored() + w.upkeep.reserve() < cost) return false;
        return drawSuitOrReserve(w, cost) >= cost;
    }
}
