// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.item.build.ObscuratorItem;
import com.miophas.singularity_iteration.common.item.build.PainterItem;
import com.miophas.singularity_iteration.common.item.tools.AbstractDrill;
import com.miophas.singularity_iteration.common.item.tools.CropAnalyzerItem;
import com.miophas.singularity_iteration.common.item.tools.OreScannerItem;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_area_scanner;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_cutter;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_eu_meter;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_geomagnetic_detector;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_hammer;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_laser_miner;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_quantum_sword;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_windmeter;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.core.api.armor.IHazmatLike;
import com.miophas.singularity_iteration.core.api.item.IJetpackItem;
import com.miophas.singularity_iteration.core.api.item.IWeaponItem;
import com.miophas.singularity_iteration.core.api.item.IWrenchItem;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SpyglassItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.466: what a suit of the Armory is for. It is read from what lies in it, so nobody has to set it up; it names the suit in the
 * wheel and changes nothing that the suit does.
 */
public enum Mission {
    NONE, TOOLS, MINING, BUILDING, EXPLORING, MOBILITY, SKY, GUARD, HAZARD, COMBAT, ALL_ROUND;

    /** What is in the hand, as far as it matters here. */
    enum Hand { EMPTY, OTHER, MINES, BUILDS, SURVEYS, STRIKES, SHOOTS, SHIELDS }

    /** {@code armor}: body pieces; {@code plate}: their armour points; {@code sealed}: every one keeps radiation or poison out. */
    record Kit(Hand main, Hand off, int armor, int plate, boolean flies, boolean sealed, @Nullable Scheme scheme) { }

    /** Armour points from which a suit without a weapon is there to take a beating (a full set of diamond). */
    static final int HEAVY = 20;

    static Mission of(Kit k) {
        if (k.armor == 0) return k.main == Hand.EMPTY && k.off == Hand.EMPTY ? NONE : TOOLS;
        boolean shield = k.main == Hand.SHIELDS || k.off == Hand.SHIELDS;
        switch (k.main == Hand.EMPTY || k.main == Hand.OTHER ? k.off : k.main) {
            case MINES: return MINING;
            case BUILDS: return BUILDING;
            case SURVEYS: return EXPLORING;
            case SHOOTS: return shield ? GUARD : k.flies ? SKY : COMBAT;
            case STRIKES: return shield ? GUARD : COMBAT;
            case SHIELDS: return GUARD;
            default: break;
        }
        if (k.sealed) return HAZARD;
        if (k.scheme == Scheme.WORKS) return BUILDING;
        if (k.scheme == Scheme.STEALTH) return EXPLORING;
        if (k.scheme == Scheme.MOBILITY || k.flies && k.armor < 4) return MOBILITY;
        return k.armor == 4 && k.scheme == null && !k.flies && k.plate >= HEAVY ? GUARD : ALL_ROUND;
    }

    static Hand hand(ItemStack s) {
        if (s.isEmpty()) return Hand.EMPTY;
        Item item = s.getItem();
        if (item instanceof AbstractDrill || item instanceof mio_icif_laser_miner || s.canPerformAction(ItemAbilities.PICKAXE_DIG)) return Hand.MINES;
        if (item instanceof PainterItem || item instanceof CFSprayerItem || item instanceof ObscuratorItem || item instanceof IWrenchItem || item instanceof mio_icif_cutter
            || item instanceof mio_icif_hammer || item instanceof BlockItem || s.canPerformAction(ItemAbilities.SHOVEL_DIG) || s.canPerformAction(ItemAbilities.HOE_DIG)) return Hand.BUILDS;
        if (item instanceof CropAnalyzerItem || item instanceof OreScannerItem || item instanceof mio_icif_area_scanner
            || item instanceof mio_icif_geomagnetic_detector || item instanceof mio_icif_windmeter || item instanceof mio_icif_eu_meter || item instanceof SpyglassItem) return Hand.SURVEYS;
        if (item instanceof ShieldItem || s.canPerformAction(ItemAbilities.SHIELD_BLOCK)) return Hand.SHIELDS;
        if (item instanceof IWeaponItem || item instanceof ProjectileWeaponItem) return Hand.SHOOTS;
        if (item instanceof TridentItem || item instanceof MaceItem || item instanceof mio_icif_nanosaber || item instanceof mio_icif_quantum_sword || s.canPerformAction(ItemAbilities.SWORD_DIG) || s.canPerformAction(ItemAbilities.SWORD_SWEEP)) return Hand.STRIKES;
        return s.canPerformAction(ItemAbilities.AXE_DIG) ? Hand.BUILDS : Hand.OTHER;
    }

    /** What {@code row} is for, its pieces in the order of {@link ArmoryPiece#COLUMNS}. */
    public static Mission of(List<ItemStack> row) {
        Hand main = Hand.EMPTY, off = Hand.EMPTY;
        int armor = 0, plate = 0, sealed = 0;
        boolean flies = false;
        Scheme scheme = null;
        for (int i = 0; i < ArmoryPiece.COLUMNS.length && i < row.size(); i++) {
            ArmoryPiece piece = ArmoryPiece.COLUMNS[i];
            ItemStack s = row.get(i);
            if (s.isEmpty()) continue;
            if (piece == ArmoryPiece.MAINHAND) main = hand(s);
            else if (piece == ArmoryPiece.OFFHAND) off = hand(s);
            else {
                armor++;
                if (s.getItem() instanceof ArmorItem a) plate += a.getDefense();
                if (s.getItem() instanceof IHazmatLike) sealed++;
                if (piece != ArmoryPiece.CHEST) continue;
                flies = s.getItem() instanceof IJetpackItem || s.getItem() instanceof ElytraItem;
                if (SuitModules.isSuitPiece(s)) scheme = SuitSchemes.book(s).scheme();
            }
        }
        return of(new Kit(main, off, armor, plate, flies, armor == 4 && sealed == 4, scheme));
    }

    public String key() { return "gui.mio_icif.command.mission." + name().toLowerCase(Locale.ROOT); }
}
