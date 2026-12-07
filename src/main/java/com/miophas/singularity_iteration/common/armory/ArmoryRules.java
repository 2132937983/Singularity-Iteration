package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Which items the Armory can store and summon, and where they dock.
 *
 * <p>0.1.11.49 (escort and open Armory phase F0, decision one A): the Armory takes the items of every mod; the Connector
 * Kit is gone. Only the items in the item tag {@link #BLACKLIST} ({@code siteration:armory_blacklist}, empty by default, for
 * modpacks) stay out. Armour positions take the items whose body slot matches ({@link Equippable} or the item's own
 * equipment slot); the hands take anything that is not body armour.
 *
 * <p>Decision two A: an item linked by a Connector Kit before 0.1.11.49 keeps its {@link ArmoryLink} component (still
 * registered, read only, no longer shown or written); the slot it names still counts, so a linked foreign item without
 * an equipment slot stays where it was stored.
 */
public final class ArmoryRules {
    private ArmoryRules() {}

    /** Items the Armory does not take (empty by default). */
    public static final TagKey<Item> BLACKLIST =
        TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "armory_blacklist"));

    /** True when the item may be stored in an Armory and flown to its owner. */
    public static boolean isSummonable(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(BLACKLIST);
    }

    /** The body slot an item naturally goes to, or null for hand-held items. */
    @Nullable
    public static EquipmentSlot naturalSlot(ItemStack stack) {
        ArmoryLink legacy = stack.get(ArmoryComponents.LINK.get());
        if (legacy != null) return legacy.pieceOrDefault().slot;
        Equippable equipable = stack.get(DataComponents.EQUIPPABLE);
        if (equipable != null) return equipable.slot();
        return stack.getEquipmentSlot();
    }

    /** True when the item may sit in the given suit position. */
    public static boolean fits(ItemStack stack, ArmoryPiece piece) {
        if (!isSummonable(stack)) return false;
        EquipmentSlot natural = naturalSlot(stack);
        if (piece.isArmor()) return natural == piece.slot;
        // hands take anything that is not body armour (weapons, tools, shields, totems...)
        return natural == null || natural.getType() == EquipmentSlot.Type.HAND || natural == piece.slot;
    }

    // ------------------------------------------------------------------ 0.1.11.291: upgrade numbers
    /** Base buffer and what each energy storage upgrade adds. */
    public static final long BASE_CAPACITY = 1_000_000L, STORAGE_EU = 1_000_000L;
    /** The maintenance may spend this many times the input in one tick (from the buffer). */
    public static final int BUDGET_FACTOR = 4;
    /** Lower bound of the maintenance budget (the 1,024 EU/t from before). */
    public static final long MIN_BUDGET = 1_024L;
    /** At most this many overclockers count for the repair speed (three slots). */
    public static final int MAX_OVERCLOCKERS = 3;

    /** Input EU/t: HV 512, four times more for each transformer upgrade (EV, IV, LuV). */
    public static long inputRating(int transformers) {
        return 512L << (2 * Math.max(0, Math.min(3, transformers)));
    }

    public static long capacity(int storageUpgrades) {
        return BASE_CAPACITY + STORAGE_EU * Math.max(0, storageUpgrades);
    }

    public static long budget(long inputRating) {
        long b = inputRating > Long.MAX_VALUE / BUDGET_FACTOR ? Long.MAX_VALUE : inputRating * BUDGET_FACTOR;
        return Math.max(MIN_BUDGET, b);
    }

    public static int repairPerTick(int overclockers) {
        return 1 << Math.max(0, Math.min(MAX_OVERCLOCKERS, overclockers));
    }
}
