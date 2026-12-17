// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;

/**
 * 0.1.11.312 (Wingman audit P6): what a suit gives the Wingman that wears it. The suit class sets its health and shield (a
 * nano piece +{@link #NANO_HP} health, a quantum piece +{@link #QUANTUM_HP} health and +{@link #QUANTUM_SHIELD} shield, a frame
 * core +{@link #CORE_SHIELD} shield), and every module has one effect on a Wingman (before, four of 33 had any). Made from the
 * pieces alone, so the console shows the same numbers before a deployment ({@link #of(Iterable)} on the client too).
 */
public final class WingmanModules {
    private WingmanModules() {}

    public static final float NANO_HP = 3, QUANTUM_HP = 5, QUANTUM_SHIELD = 2.5F, CORE_SHIELD = 5, LINING_HP = 2.5F;

    /**
     * The profile of a suit. Factors are 1 without an effect. {@code scan}: target search range; {@code aim}: the aim time of
     * a shot; {@code fireRate}: the cooldown between shots; {@code upkeep}: the EU of the upkeep; {@code reserve}: the
     * reserve it takes along; {@code repairDelay}: ticks out of combat before it repairs itself; {@code dodge}: the share of
     * hits that miss it.
     */
    public record Profile(float health, float shield, float melee, float ranged, float all, float boss, float projectileTaken,
                          float blastTaken, float fireTaken, float knockbackResist, float dodge, boolean toxinProof, boolean waterproof,
                          float scan, float caveScan, float hunt, float aim, float fireRate, float upkeep, float reserve, long generate,
                          int repairDelay, float repairHeal, boolean stealth, float stagger, float charge, float footSpeed, float boost,
                          boolean jammer, boolean recon, List<SuitModuleType> active) {
        public static final Profile NONE = new Profile(0, 0, 1, 1, 1, 1, 1, 1, 1, 0, 0, false, false, 1, 1, 1, 1, 1, 1, 1, 0,
            WingmanSuitSynergy.SELF_REPAIR_DELAY_TICKS, 0, false, 1, 1, 1, 1, false, false, List.of());
    }

    /** The profile of the armour pieces {@code armor} (any order; weapons and empty stacks are skipped). */
    public static Profile of(Iterable<ItemStack> armor) {
        float health = 0, shield = 0;
        boolean core = false;
        Map<SuitModuleType, Integer> tiers = new EnumMap<>(SuitModuleType.class);
        for (ItemStack piece : armor) {
            if (piece == null || piece.isEmpty() || !SuitModules.isSuitPiece(piece)) continue;
            SuitClass c = SuitModules.suitClass(piece);
            if (c == SuitClass.QUANTUM) { health += QUANTUM_HP; shield += QUANTUM_SHIELD; }
            else if (c == SuitClass.NANO) health += NANO_HP;
            if (SuitModules.hasLivingLining(piece)) health += LINING_HP;
            if (FrameCores.core(piece) != null) core = true;
            for (SuitModuleType t : SuitModuleType.values()) {
                int tier = SuitModules.tier(piece, t.id());
                // 0.1.11.341 (nano audit N-11): a unit switched off on the piece or in the server config gives nothing
                if (tier <= 0 || !NanoConfig.enabled(t)
                    || t.switchable() && !ArmorFeatureState.isEnabled(piece, t.featureKey())) continue;
                tiers.merge(t, tier, Math::max);
            }
        }
        if (core) shield += CORE_SHIELD;
        int resonance = tiers.getOrDefault(SuitModuleType.RESONANCE_FIELD, 0);
        if (resonance >= 2) health += 8; else if (resonance == 1) health += 4;
        float melee = 1, ranged = 1, all = 1, boss = 1, projectile = 1, blast = 1, fire = 1, knock = 0, dodge = 0;
        float scan = 1, caveScan = 1, hunt = 1, aim = 1, fireRate = 1, upkeep = 1, reserve = 1, repairHeal = 0, stagger = 1, charge = 1;
        float foot = 1, boost = 1;
        long generate = 0;
        int repairDelay = WingmanSuitSynergy.SELF_REPAIR_DELAY_TICKS;
        boolean toxin = false, water = false, stealth = false, jammer = false, recon = false;
        for (var en : tiers.entrySet()) {
            SuitModuleType t = en.getKey();
            // 0.1.11.341 (N-11): a Mk.II unit gives half as much again (it gave the Mk.I bonus)
            float k = en.getValue() >= 2 ? 1.5F : 1F;
            switch (t) {
                case ORE_SCANNER -> caveScan *= 1 + 0.25F * k;
                case GRID_TELEMETRY -> upkeep *= 1 - 0.1F * k;
                case ENTITY_ESP -> scan *= 1 + 0.25F * k;
                case BALLISTIC -> ranged *= 1 + 0.15F * k;
                case BLAST_WARNING -> blast *= 1 - 0.4F * k;
                case BEHAVIOR_PREDICTOR -> melee *= 1 + 0.1F * k;
                case HOLOMAP -> scan *= 1 + 0.15F * k;
                case THREAT_SENSOR -> hunt *= 1 + 0.5F * k;
                case SMART_GUIDANCE -> aim *= 1 - 0.3F * k;
                case MYOFIBER -> melee *= 1 + 0.15F * k;
                case THERMOREGULATOR -> fire *= 1 - 0.6F * k;
                case EMP_EMITTER -> stagger *= 1 + 0.25F * k;
                case OPTICAL_CAMO -> stealth = true;
                case TOXIN_FILTER -> toxin = true;
                case MICRO_CAPACITOR -> reserve *= 1 + 0.25F * k;
                case GECKO_SETAE -> foot *= 1 + 0.25F * k;
                case SHOCK_GEL -> knock += 0.5F * k;
                case HEAT_SINK_FINS -> fireRate *= 1 - 0.15F * k;
                case THERMAL_CAMO -> dodge += 0.15F * k;
                case JAMMER -> jammer = true;
                case RECON_CLOUD -> recon = true;
                case KINETIC_MESH -> projectile *= 1 - 0.3F * k;
                case SELF_REPAIR -> { repairDelay = 40; repairHeal += k; }
                case HYDROPHOBIC -> water = true;
                case KINETIC_GENERATOR -> generate += Math.round(200 * k);
                case PHASE_JUMP_DRIVE -> boost *= 1 - 0.5F * k;
                case PHASE_MODULATOR -> boss *= 1 + 0.2F * k;
                case COHERENCE_CAPACITOR -> upkeep *= 1 - 0.2F * k;
                case ENTANGLEMENT_RELAY -> charge *= 1 + 0.5F * k;
                case COMPUTE_CORE -> all *= 1 + 0.08F * k;
                default -> { }   // deflector, resonance field, solar skin: their own code (interceptions, health and damage, charging)
            }
        }
        List<SuitModuleType> active = new ArrayList<>(tiers.keySet());
        return new Profile(health, shield, melee, ranged, all, boss, projectile, blast, fire, Math.min(1, knock), Math.min(0.5F, dodge),
            toxin, water, scan, caveScan, hunt, aim, fireRate, upkeep, reserve, generate, repairDelay, repairHeal, stealth, stagger, charge,
            foot, boost, jammer, recon, List.copyOf(active));
    }

    /** The lang key of what module {@code t} does on a Wingman. */
    public static String effectKey(SuitModuleType t) {
        return "gui.mio_icif.wingman.module." + t.id().toLowerCase(Locale.ROOT);
    }
}
