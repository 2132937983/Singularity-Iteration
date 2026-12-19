// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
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
        Tally w = new Tally();
        boolean core = false;
        Map<SuitModuleType, Integer> tiers = new EnumMap<>(SuitModuleType.class);
        for (ItemStack piece : armor) {
            if (piece == null || piece.isEmpty() || !SuitModules.isSuitPiece(piece)) continue;
            SuitClass c = SuitModules.suitClass(piece);
            if (c == SuitClass.QUANTUM) { w.health += QUANTUM_HP; w.shield += QUANTUM_SHIELD; }
            else if (c == SuitClass.NANO) w.health += NANO_HP;
            if (SuitModules.hasLivingLining(piece)) w.health += LINING_HP;
            if (FrameCores.core(piece) != null) core = true;
            for (SuitModuleType t : SuitModuleType.VALUES) {
                int tier = SuitModules.tier(piece, t.id());
                // 0.1.11.341 (nano audit N-11): a unit switched off on the piece or in the server config gives nothing
                if (tier <= 0 || !NanoConfig.enabled(t)
                    || t.switchable() && !ArmorFeatureState.isEnabled(piece, t.featureKey())) continue;
                tiers.merge(t, tier, Math::max);
            }
        }
        if (core) w.shield += CORE_SHIELD;
        // 0.1.11.341 (N-11): a Mk.II unit gives half as much again (it gave the Mk.I bonus)
        tiers.forEach((type, tier) -> type.wingman().apply(w, tier >= 2 ? 1.5F : 1F));
        return w.profile(List.copyOf(tiers.keySet()));
    }

    /** What one unit changes; {@code k}: 1 for a Mk.I unit, 1.5 for a Mk.II. The text is {@link #effectKey}. */
    @FunctionalInterface
    public interface Effect {
        void apply(Tally wingman, float k);
    }

    /** The effect has its own code in {@link WingmanSuitSynergy}: interceptions of the deflector, charging of the solar skin. */
    public static final Effect OWN_CODE = (w, k) -> {};

    /** The values of a {@link Profile} while the units add to them. */
    public static final class Tally {
        public float health, shield, knock, dodge, repairHeal;
        public float melee = 1, ranged = 1, all = 1, boss = 1, projectile = 1, blast = 1, fire = 1;
        public float scan = 1, caveScan = 1, hunt = 1, aim = 1, fireRate = 1, upkeep = 1, reserve = 1, stagger = 1, charge = 1, foot = 1, boost = 1;
        public long generate;
        public int repairDelay = WingmanSuitSynergy.SELF_REPAIR_DELAY_TICKS;
        public boolean toxin, water, stealth, jammer, recon;

        private Profile profile(List<SuitModuleType> active) {
            return new Profile(health, shield, melee, ranged, all, boss, projectile, blast, fire, Math.min(1, knock), Math.min(0.5F, dodge),
                toxin, water, scan, caveScan, hunt, aim, fireRate, upkeep, reserve, generate, repairDelay, repairHeal, stealth, stagger, charge,
                foot, boost, jammer, recon, active);
        }
    }

    /** The lang key of what module {@code t} does on a Wingman. */
    public static String effectKey(SuitModuleType t) {
        return "gui.mio_icif.wingman.module." + t.id().toLowerCase(Locale.ROOT);
    }
}
