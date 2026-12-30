// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.core.api.item.ArmorFeatureInfo;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.LevelRules;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.PowerRules;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.common.suit.rule.UnitLineage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.core.api.item.ArmorCapacityBonus;
import com.miophas.singularity_iteration.core.api.item.EnergySaving;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleRegistry;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;

/**
 * Rules of the suit units: which piece takes which unit, which of them run, what a unit does at this moment and what it costs.
 *
 * <p>0.1.11.447: installing and running are two things. A piece takes every unit that fits its slot, each once; its bay
 * ({@link #bay}) limits how many run at the same time. The switches of the piece say what runs ({@link #running} cuts a load
 * that is too big, so no way of writing them can overload a piece); {@link SuitSchemes} changes them for a whole scheme.
 */
public final class SuitModules {
    private SuitModules() {}

    /** Items that accept upgrade units: the quantum pieces and the helmets made from the quantum helmet. */
    public static final TagKey<Item> QUANTUM_SUIT = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "quantum_suit"));

    /** Station work per unit: 1 second (20 ticks) at 64 EU/t for snappy loadout swaps. */
    public static final int INSTALL_TICKS = 20;
    public static final long INSTALL_EU_PER_TICK = 64;
    /** Drain is collected once a second so the piece is not re-synced every tick. */
    public static final int DRAIN_INTERVAL = 20;

    /** 0.1.8.5: the four nano suit pieces; they take units by lattice points (LP). */
    public static final TagKey<Item> NANO_SUIT = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nano_suit"));

    /** LP that one lattice densifier adds to a nano piece, and the number of densifiers a piece takes. */
    public static final int LATTICE_STEP = 2, LATTICE_MAX_LEVEL = 2;

    /** Quantum pieces: number of units per piece. */
    public static int capacity(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 4;
            case CHEST -> 3;
            case LEGS, FEET -> 2;
            default -> 0;
        };
    }

    /** 0.1.10.0: unit slots that one quantum bay expander adds, and the number of expanders a piece takes. */
    public static final int BAY_STEP = 1, BAY_MAX_LEVEL = 1;
    /** Internal nano lattice points unlocked on a quantum piece once awakened with a Living Nano Lining. */
    public static final int LIVING_LINING_LP = 4;

    /** True when a quantum piece has its internal Living Nano Lining awakened. */
    public static boolean hasLivingLining(ItemStack piece) {
        return isQuantumPiece(piece) && Boolean.TRUE.equals(piece.get(mio_icif_data_components.SUIT_LIVING_LINING.get()));
    }

    /** True when a Living Nano Lining item can be applied to {@code piece}. */
    public static boolean canInstallLivingLining(ItemStack piece) {
        return isQuantumPiece(piece) && slotOf(piece) != null && !hasLivingLining(piece);
    }

    /** Permanently awakens the internal Living Nano Lining on a quantum piece. */
    public static boolean installLivingLining(ItemStack piece) {
        if (!canInstallLivingLining(piece)) return false;
        piece.set(mio_icif_data_components.SUIT_LIVING_LINING.get(), true);
        return true;
    }

    /** Number of worn quantum pieces that have an active Living Nano Lining (0..4). */
    public static int livingLiningCount(Player player) {
        int n = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (hasLivingLining(player.getItemBySlot(slot))) n++;
        }
        return n;
    }

    /** True when {@code unit} is a nano-only unit (routed to the inner Living Nano Lining on a quantum piece). */
    public static boolean isNanoOnly(UnitRef unit) {
        return unit.allows(SuitClass.NANO) && !unit.allows(SuitClass.QUANTUM);
    }

    /** What the running units take of the Living Nano Lining of a quantum piece. */
    public static int liningLatticeUsed(ItemStack piece) {
        return hasLivingLining(piece) ? running(piece).load().innerShown(bay(piece)) : 0;
    }

    /** What the running units take of the outer slots of a quantum piece. */
    public static int quantumUnitsUsed(ItemStack piece) {
        return isQuantumPiece(piece) ? running(piece).load().outerShown(bay(piece)) : 0;
    }

    /**
     * 0.1.10.0: unit slots of a quantum piece: the base of its slot plus its expansion bays.
     * A piece without the bay component has the base count, as before 0.1.10.0.
     */
    public static int capacity(ItemStack piece) {
        EquipmentSlot slot = slotOf(piece);
        return slot == null ? 0 : capacity(slot) + BAY_STEP * bayLevel(piece);
    }

    /** Expansion bay level of a quantum piece, 0..{@link #BAY_MAX_LEVEL}. */
    public static int bayLevel(ItemStack piece) {
        Integer level = piece.isEmpty() ? null : piece.get(mio_icif_data_components.SUIT_BAYS.get());
        return level == null ? 0 : Math.max(0, Math.min(BAY_MAX_LEVEL, level));
    }

    /** True when a quantum bay expander can still be applied to {@code piece}. */
    public static boolean canExpand(ItemStack piece) {
        return isQuantumPiece(piece) && slotOf(piece) != null && bayLevel(piece) < BAY_MAX_LEVEL;
    }

    /** Applies one quantum bay expander (+{@link #BAY_STEP} unit slot). */
    public static boolean expand(ItemStack piece) {
        if (!canExpand(piece)) return false;
        piece.set(mio_icif_data_components.SUIT_BAYS.get(), bayLevel(piece) + 1);
        return true;
    }

    /** Nano pieces (0.1.8.5): base lattice points per piece (head 4, chest 6, legs 4, feet 4). */
    public static int latticeBase(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD, LEGS, FEET -> 4;
            case CHEST -> 6;
            default -> 0;
        };
    }

    /** Densifier level of a nano piece, 0..{@link #LATTICE_MAX_LEVEL}. */
    public static int latticeLevel(ItemStack piece) {
        Integer level = piece.isEmpty() ? null : piece.get(mio_icif_data_components.SUIT_LATTICE.get());
        return level == null ? 0 : Math.max(0, Math.min(LATTICE_MAX_LEVEL, level));
    }

    /** Lattice points of a nano piece (base + densifiers); 0 for any other item. */
    public static int latticeCapacity(ItemStack piece) {
        EquipmentSlot slot = slotOf(piece);
        if (!isNanoPiece(piece) || slot == null) return 0;
        return latticeBase(slot) + LATTICE_STEP * latticeLevel(piece);
    }

    /** Lattice points the running units of a nano piece take. */
    public static int latticeUsed(ItemStack piece) { return isNanoPiece(piece) ? running(piece).load().outer() : 0; }

    /** True when a lattice densifier can still be applied to {@code piece}. */
    public static boolean canDensify(ItemStack piece) {
        return isNanoPiece(piece) && latticeLevel(piece) < LATTICE_MAX_LEVEL;
    }

    /** Applies one lattice densifier (+{@link #LATTICE_STEP} LP). */
    public static boolean densify(ItemStack piece) {
        if (!canDensify(piece)) return false;
        piece.set(mio_icif_data_components.SUIT_LATTICE.get(), latticeLevel(piece) + 1);
        return true;
    }

    /** 0.1.8.5: the suit class of a piece, or null when it takes no units. */
    @Nullable
    public static SuitClass suitClass(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ArmorItem)) return null;
        if (stack.is(QUANTUM_SUIT)) return SuitClass.QUANTUM;
        if (stack.is(NANO_SUIT)) return SuitClass.NANO;
        return null;
    }

    /** A piece that takes units: a quantum piece or (0.1.8.5) a nano piece. */
    public static boolean isSuitPiece(ItemStack stack) {
        return suitClass(stack) != null;
    }

    public static boolean isQuantumPiece(ItemStack stack) {
        return suitClass(stack) == SuitClass.QUANTUM;
    }

    public static boolean isNanoPiece(ItemStack stack) {
        return suitClass(stack) == SuitClass.NANO;
    }

    @Nullable
    public static EquipmentSlot slotOf(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor ? armor.getEquipmentSlot() : null;
    }

    public static InstalledModules installed(ItemStack stack) {
        if (stack.isEmpty()) return InstalledModules.EMPTY;
        InstalledModules value = stack.get(mio_icif_data_components.SUIT_MODULES.get());
        return value == null ? InstalledModules.EMPTY : value;
    }

    public static boolean has(ItemStack stack, SuitModuleType type) {
        return installed(stack).has(type);
    }

    // ------------------------------------------------------------------ what runs (0.1.11.447)

    /** The room for running units: the lattice of a nano piece, the slots of a quantum piece plus its lining. */
    public static LoadRules.Bay bay(ItemStack piece) {
        return isNanoPiece(piece) ? new LoadRules.Bay(latticeCapacity(piece), 0)
            : isQuantumPiece(piece) ? new LoadRules.Bay(capacity(piece), hasLivingLining(piece) ? LIVING_LINING_LP : 0) : NO_BAY;
    }

    private static final LoadRules.Bay NO_BAY = new LoadRules.Bay(0, 0);
    private static final InstalledModules.Running NOTHING = new InstalledModules.Running(null, NO_BAY, false, List.of(), Set.of(), new LoadRules.Load(0, 0, 0));

    /** What runs in a piece: the units whose switch is on, cut to what the bay takes. */
    static InstalledModules.Running running(ItemStack piece) {
        InstalledModules modules = installed(piece);
        if (modules.isEmpty() || !isSuitPiece(piece)) return NOTHING;
        boolean nano = isNanoPiece(piece);
        LoadRules.Bay bay = bay(piece);
        CustomData data = piece.get(DataComponents.CUSTOM_DATA);
        InstalledModules.Running known = modules.running(data, bay, nano);
        if (known != null) return known;
        List<LoadRules.Unit> units = new ArrayList<>();
        Set<String> on = new LinkedHashSet<>();
        for (UnitRef unit : modules.units()) {
            units.add(unit.load(nano));
            if (!unit.switchable() || ArmorFeatureState.isEnabled(piece, unit.featureKey())) on.add(unit.key());
        }
        if (!LoadRules.fits(units, on::contains, bay)) on = LoadRules.trim(units, bay, on::contains, weights(SuitSchemes.book(piece).scheme()));
        return modules.remember(new InstalledModules.Running(data, bay, nano, List.copyOf(units), Collections.unmodifiableSet(on), LoadRules.load(units, on::contains)));
    }

    /** On how many worn pieces the unit runs. */
    public static int runningCount(Player player, SuitModuleType type) {
        int count = 0;
        for (EquipmentSlot slot : type.slotArray()) if (runs(player.getItemBySlot(slot), type.id())) count++;
        return count;
    }

    /** The keys of the units that run in a piece (whether they have work and energy is {@link #state}). */
    public static Set<String> runningKeys(ItemStack piece) { return running(piece).keys(); }

    /** True when the unit is installed in the piece and part of what runs. */
    public static boolean runs(ItemStack piece, String key) { return running(piece).keys().contains(UnitLineage.current(key)); }

    /** True when the unit could run next to what already runs. */
    public static boolean canStart(ItemStack piece, String key) {
        InstalledModules.Running r = running(piece);
        return LoadRules.canStart(r.units(), r.keys()::contains, r.bay(), UnitLineage.current(key));
    }

    static ToIntFunction<String> weights(Scheme scheme) {
        return key -> {
            UnitRef unit = UnitRef.byKey(key);
            return unit == null ? -1 : unit.weight(scheme);
        };
    }

    /** The guard of the switches: a unit that does not fit next to the running ones stays off. */
    static boolean maySwitch(ItemStack piece, String featureKey, boolean enabled) {
        if (!enabled || !featureKey.startsWith("fcs_") || !isSuitPiece(piece)) return true;
        for (UnitRef unit : installed(piece).units()) if (unit.featureKey().equals(featureKey)) return canStart(piece, unit.key());
        return true;
    }

    /** Writes the switches of a piece so that exactly {@code on} runs; the data changes once. */
    static void writeSwitches(ItemStack piece, Set<String> on, Collection<String> drop) {
        CompoundTag tag = piece.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (String old : drop) tag.remove(ArmorFeatureState.FEATURE_PREFIX + "fcs_" + old);
        for (UnitRef unit : installed(piece).units())
            if (unit.switchable()) tag.putBoolean(ArmorFeatureState.FEATURE_PREFIX + unit.featureKey(), on.contains(unit.key()));
        if (tag.isEmpty()) piece.remove(DataComponents.CUSTOM_DATA);
        else piece.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /**
     * Rewrites the ids of units that went into others (0.1.11.447) and returns the items that had their place taken, as they
     * were. Name, enchantments, dye, core, lattice, bays, lining and energy stay. A second call finds nothing to do.
     */
    public static List<ItemStack> migrate(ItemStack piece) {
        InstalledModules modules = installed(piece);
        if (!modules.outdated() || !isSuitPiece(piece)) return List.of();
        InstalledModules mk2 = piece.getOrDefault(mio_icif_data_components.SUIT_MK2.get(), InstalledModules.EMPTY);
        UnitLineage.Result now = UnitLineage.migrate(modules.ids(), mk2.ids());
        Set<String> on = new LinkedHashSet<>();
        for (String id : now.ids()) {
            boolean runs = false;
            for (String old : now.origins().getOrDefault(id, List.of(id))) runs |= ArmorFeatureState.isEnabled(piece, "fcs_" + old);
            UnitRef unit = UnitRef.byKey(id);
            if (unit != null && unit.addon() != null) runs = ArmorFeatureState.isEnabled(piece, unit.featureKey());
            if (runs) on.add(id);
        }
        store(piece, mio_icif_data_components.SUIT_MODULES.get(), new InstalledModules(now.ids()));
        store(piece, mio_icif_data_components.SUIT_MK2.get(), new InstalledModules(List.copyOf(now.mk2())));
        writeSwitches(piece, on, UnitLineage.table().keySet());
        List<ItemStack> back = new ArrayList<>();
        for (UnitLineage.Refund r : now.refunds()) back.add(new ItemStack(SuitRegistry.itemOf(r.id(), r.tier())));
        return back;
    }

    private static void store(ItemStack piece, DataComponentType<InstalledModules> type, InstalledModules value) {
        if (value.isEmpty()) piece.remove(type); else piece.set(type, value);
    }

    /**
     * Result of an install check. WRONG_CLASS: a nano unit on a quantum piece without a lining, or a quantum unit on a nano
     * piece. FULL: a structural unit, which always runs, would not leave room for the ones that are there already.
     */
    public enum InstallCheck { OK, NOT_A_SUIT_PIECE, WRONG_SLOT, ALREADY_INSTALLED, FULL, WRONG_CLASS }

    public static InstallCheck check(ItemStack piece, SuitModuleType type) { return check(piece, UnitRef.of(type)); }
    public static boolean install(ItemStack piece, SuitModuleType type) { return install(piece, UnitRef.of(type)); }
    public static boolean remove(ItemStack piece, SuitModuleType type) { return remove(piece, UnitRef.of(type)); }

    /** 0.1.8.0: install check for both kinds of unit (built-in and addon). Addon units count against the capacity too. */
    public static InstallCheck check(ItemStack piece, UnitRef unit) {
        return check(piece, unit, 1);
    }

    // ------------------------------------------------------------------ Mk.II (0.1.8.6)

    /** Tier of an installed unit: 2 when it is installed as Mk.II, else 1 (0 when it is not installed). */
    public static int tier(ItemStack piece, String key) {
        if (!installed(piece).has(key)) return 0;
        // an id that went into another unit counts as that one, and the higher tier of two such units is the tier now
        InstalledModules mk2 = piece.get(mio_icif_data_components.SUIT_MK2.get());
        return mk2 != null && mk2.has(key) ? 2 : 1;
    }

    /** Tier of a built-in unit on the worn piece that carries it (0 when none). */
    public static int tier(Player player, SuitModuleType type) {
        ItemStack piece = wornPieceWith(player, type);
        return piece.isEmpty() ? 0 : tier(piece, type.id());
    }

    /** True when the check of {@code unit} at {@code tier} on {@code piece} is an in-place Mk.I to Mk.II upgrade. */
    public static boolean isUpgrade(ItemStack piece, UnitRef unit, int tier) {
        return tier > 1 && tier(piece, unit.key()) == 1;
    }

    /**
     * 0.1.8.6: install check for a unit item of {@code tier}. A Mk.II item over the installed Mk.I of the same unit is an
     * upgrade. 0.1.11.447: a full bay does not stop an installation; the unit is stowed then.
     */
    public static InstallCheck check(ItemStack piece, UnitRef unit, int tier) {
        SuitClass suitClass = suitClass(piece);
        if (suitClass == null) return InstallCheck.NOT_A_SUIT_PIECE;
        if (!unit.allows(suitClass) && !(suitClass == SuitClass.QUANTUM && isNanoOnly(unit) && hasLivingLining(piece))) return InstallCheck.WRONG_CLASS;
        EquipmentSlot slot = slotOf(piece);
        if (slot == null || !unit.fits(slot)) return InstallCheck.WRONG_SLOT;
        if (installed(piece).has(unit.key())) return isUpgrade(piece, unit, tier) ? InstallCheck.OK : InstallCheck.ALREADY_INSTALLED;
        return InstallCheck.OK;
    }

    public static boolean install(ItemStack piece, UnitRef unit) {
        return install(piece, unit, 1);
    }

    /** 0.1.8.6: installs (or upgrades to) {@code tier}. The unit runs at once when there is room for it ({@link SuitSchemes#installed}). */
    public static boolean install(ItemStack piece, UnitRef unit, int tier) {
        if (check(piece, unit, tier) != InstallCheck.OK) return false;
        boolean fresh = !installed(piece).has(unit.key());
        boolean arranged = fresh && SuitSchemes.arranged(piece);
        piece.set(mio_icif_data_components.SUIT_MODULES.get(), installed(piece).with(unit.key()));
        if (tier > 1) {
            InstalledModules mk2 = piece.getOrDefault(mio_icif_data_components.SUIT_MK2.get(), InstalledModules.EMPTY);
            piece.set(mio_icif_data_components.SUIT_MK2.get(), mk2.with(unit.key()));
        }
        if (fresh) SuitSchemes.installed(piece, unit, arranged);
        return true;
    }

    public static boolean remove(ItemStack piece, UnitRef unit) {
        InstalledModules modules = installed(piece);
        if (!modules.has(unit.key())) return false;
        boolean arranged = SuitSchemes.arranged(piece);
        store(piece, mio_icif_data_components.SUIT_MODULES.get(), modules.without(unit.key()));
        InstalledModules mk2 = piece.get(mio_icif_data_components.SUIT_MK2.get());
        if (mk2 != null && mk2.has(unit.key())) store(piece, mio_icif_data_components.SUIT_MK2.get(), mk2.without(unit.key()));
        SuitSchemes.removed(piece, unit, arranged);
        return true;
    }

    // ------------------------------------------------------------------ worn state

    /**
     * The worn piece that carries the unit, or EMPTY. 0.1.11.341 (nano audit Q6): with the unit on two pieces the better one
     * works, only once. 0.1.11.447: a piece in which it runs comes before one in which it is stowed, then the tier counts.
     */
    public static ItemStack wornPieceWith(Player player, UnitRef unit) {
        ItemStack best = ItemStack.EMPTY;
        int bestRank = 0;
        String key = unit.key();
        for (EquipmentSlot slot : unit.slots()) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!isSuitPiece(stack)) continue;
            int tier = tier(stack, key);
            if (tier == 0) continue;
            int rank = tier + (runs(stack, key) ? 4 : 0);
            if (rank > bestRank) { best = stack; bestRank = rank; }
        }
        return best;
    }

    public static ItemStack wornPieceWith(Player player, SuitModuleType type) { return wornPieceWith(player, type.ref()); }

    /** A quantum helmet visor (the HUD of the quantum-only sensor units). */
    public static boolean hasVisor(Player player) {
        return isQuantumPiece(player.getItemBySlot(EquipmentSlot.HEAD));
    }

    /**
     * 0.1.8.5: the visor rule of one unit. A quantum visor shows every HUD unit; the nano helmet
     * visor shows the units that the nano suit can carry (blast warning, threat sensor).
     */
    public static boolean hasVisor(Player player, UnitRef unit) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        SuitClass suitClass = suitClass(head);
        return suitClass == SuitClass.QUANTUM || suitClass == SuitClass.NANO && unit.allows(SuitClass.NANO);
    }

    /**
     * What the unit does at this moment, and why when it does nothing (0.1.11.447): the one place that decides it, for built-in
     * and addon units, on both sides.
     */
    public static UnitState state(Player player, UnitRef unit) {
        ItemStack piece = wornPieceWith(player, unit);
        if (piece.isEmpty()) return UnitState.ABSENT;
        if (!unit.enabled()) return UnitState.DISABLED;
        if (!runs(piece, unit.key())) return UnitState.STOWED;
        SuitProfile p = SuitProfile.existing(player);
        if (p != null && p.deploying(unit.key(), player.level().getGameTime())) return UnitState.DEPLOYING;
        if (unit.needsVisor() && !hasVisor(player, unit)) return UnitState.NO_VISOR;
        // 0.1.8.0: a full set shares one energy pool (SuitEnergyPool). 0.1.8.6: the generators run on an empty suit.
        // 0.1.10.5: the drain after Energy Saving (SuitEnergyPool#canPay)
        if (unit.needsPower() && !SuitEnergyPool.canPay(player, piece, Math.max(1, unit.drainPerTick()))) return UnitState.NO_POWER;
        if (p == null) return UnitState.RUNNING;
        if (p.shed && unit.drainPerTick() > 0 && unit.discipline() != null && PowerRules.sheds(unit.discipline())) return UnitState.SHED;
        return unit.duty().met(p.scene) ? UnitState.RUNNING : UnitState.STANDBY;
    }

    public static UnitState state(Player player, SuitModuleType type) { return state(player, type.ref()); }

    /** The unit works: it runs, has energy and (a sensor) a visor. */
    public static boolean isActive(Player player, UnitRef unit) { return state(player, unit).active(); }

    /**
     * 0 when the unit does not work, else the level it works at: its tier, one more while its discipline is in focus
     * ({@code rule.LevelRules}). The numbers of a level are in {@code rule.Figure}.
     */
    public static int level(Player player, SuitModuleType type) {
        // the server reads each unit once a tick (the checks walk the worn set and the energy pool)
        SuitProfile p = SuitProfile.existing(player);
        if (p == null || player.level().isClientSide) return readLevel(player, type, p);
        int known = p.cachedLevel(type.ordinal(), player.level().getGameTime());
        return known >= 0 ? known : p.cacheLevel(type.ordinal(), readLevel(player, type, p));
    }

    private static int readLevel(Player player, SuitModuleType type, @Nullable SuitProfile p) {
        if (!isActive(player, type)) return 0;
        return LevelRules.level(tier(player, type), p != null && p.resonates(player, type.discipline()));
    }

    public static boolean isActive(Player player, SuitModuleType type) { return isActive(player, type.ref()); }

    /**
     * 0.1.8.0 public API: runs the behavior of each active addon unit once per tick (server).
     * Free when no addon unit is registered.
     */
    public static void tickAddons(Player player) {
        if (SuitModuleRegistry.isEmpty()) return;
        for (var entry : SuitModuleRegistry.all()) {
            UnitRef unit = UnitRef.of(entry.spec());
            if (!isActive(player, unit)) continue;
            try {
                entry.behavior().activeTick(player, wornPieceWith(player, unit));
            } catch (RuntimeException e) {
                Singularity_Iteration.LOGGER.error("Addon suit unit {} failed; it stays off for this tick", entry.spec().id(), e);
            }
        }
    }

    public static long energy(ItemStack piece) {
        return piece.getItem() instanceof AbstractElectricArmor armor ? armor.getEnergy(piece) : 0;
    }

    public static long extract(ItemStack piece, long amount) {
        // suit units and Special Maneuver Mode pay through here: Energy Saving applies
        return piece.getItem() instanceof AbstractElectricArmor armor
            ? armor.extractEnergy(piece, EnergySaving.apply(piece, amount)) : 0;
    }

    /**
     * Pays a cost of {@code piece} for the wearer. With a full set the four
     * pieces share the cost (0.1.8.0). Energy Saving of {@code piece} applies.
     */
    public static long extract(Player player, ItemStack piece, long amount) {
        return SuitEnergyPool.pay(player, piece, amount);
    }

    /** Energy available to a cost of {@code piece}: the pool of a full set, else the piece. */
    public static long energy(Player player, ItemStack piece) {
        return SuitEnergyPool.available(player, piece);
    }

    /**
     * 0.1.10.5: true when the wearer can pay a cost of {@code piece} now. Energy Saving of the
     * piece applies, as it does to the payment ({@link SuitEnergyPool#canPay}).
     */
    public static boolean canPay(Player player, ItemStack piece, long amount) {
        return SuitEnergyPool.canPay(player, piece, amount);
    }

    /** 0.1.8.6: drain of one unit per second; a Mk.II unit draws 20 % less (config {@code mk2DrainFactor}). */
    public static long drainPerSecond(SuitModuleType type, int tier) { return drainPerSecond(type.ref(), tier); }

    private static long drainPerSecond(UnitRef unit, int tier) {
        long base = unit.drainPerTick() * DRAIN_INTERVAL;
        return tier >= 2 ? Math.round(base * NanoConfig.mk2DrainFactor()) : base;
    }

    /** Server, once a second: collect the drain of every active unit (shared by a full set), then of the addon units. */
    public static void drain(Player player) {
        for (SuitModuleType type : SuitModuleType.VALUES) drain(player, type.ref());
        if (SuitModuleRegistry.isEmpty()) return;
        for (var entry : SuitModuleRegistry.all()) drain(player, UnitRef.of(entry.spec()));
    }

    private static void drain(Player player, UnitRef unit) {
        // 0.1.11.447: a unit without work stands by and draws nothing
        if (unit.drainPerTick() <= 0 || state(player, unit) != UnitState.RUNNING) return;
        ItemStack piece = wornPieceWith(player, unit);
        extract(player, piece, drainPerSecond(unit, tier(piece, unit.key())));
    }

    // ------------------------------------------------------------------ console features

    static List<ArmorFeatureInfo> features(ItemStack stack) {
        if (!isSuitPiece(stack)) return List.of();
        InstalledModules modules = installed(stack);
        if (modules.ids().isEmpty()) return List.of();
        EquipmentSlot slot = slotOf(stack);
        List<ArmorFeatureInfo> out = new ArrayList<>();
        // 0.1.8.0: addon units get a panel switch as the built-in ones do (0.1.8.5: passive hardware has none)
        for (UnitRef unit : modules.units()) if (unit.switchable()) out.add(new ArmorFeatureInfo(slot, unit.featureKey(), unit.nameKey()));
        return out;
    }

    /** 0.1.8.5: extra EU capacity from the micro-energy lattice of the piece; by its tier, so that a change of the focus never cuts stored energy. */
    public static long capacityBonus(ItemStack stack) {
        if (!stack.has(mio_icif_data_components.SUIT_MODULES.get()) || !isSuitPiece(stack)) return 0;
        return Math.round(Figure.STORAGE.at(tier(stack, SuitModuleType.MICRO_CAPACITOR.id())));
    }

    private static boolean bootstrapped;

    /** Called from the mod constructor. */
    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;
        ArmorFeatures.registerExtension(SuitModules::features);
        ArmorFeatures.registerGuard(SuitModules::maySwitch);
        Figure.source = FigureConfig::of;
        SuitModuleRegistry.setQuery((player, spec) -> isActive(player, UnitRef.of(spec)));
        ArmorCapacityBonus.register(SuitModules::capacityBonus);
        ManeuverMode.bootstrap();
        NanoSuit.bootstrap();
        QuantumCore.bootstrap();   // 0.1.10.0 quantum core view
    }
}
