// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import com.miophas.singularity_iteration.common.suit.nano.NanoConfig;
import com.miophas.singularity_iteration.core.api.suit.ISuitModuleItem;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleRegistry;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleSpec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.suit.SuitBurstSpec;
import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Duty;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleTraits;

/**
 * One suit upgrade unit: a built-in {@link SuitModuleType} or an addon unit of the public API
 * ({@link SuitModuleSpec}, 0.1.8.0). The station, the rules and the panel use this view, so both
 * kinds behave the same.
 */
public record UnitRef(@Nullable SuitModuleType builtin, @Nullable SuitModuleSpec addon) {
    public static UnitRef of(SuitModuleType type) { return type.ref(); }
    public static UnitRef of(SuitModuleSpec spec) { return new UnitRef(null, spec); }

    /** The unit of a stored key: a built-in id ("ballistic") or a registered addon id ("addon:unit"); null when unknown. */
    @Nullable
    public static UnitRef byKey(String key) {
        SuitModuleType type = SuitModuleType.byId(key);
        if (type != null) return of(type);
        var entry = SuitModuleRegistry.get(key);
        return entry == null ? null : of(entry.spec());
    }

    /** The unit that {@code stack} installs, or null (an addon unit must be registered). */
    @Nullable
    public static UnitRef ofItem(ItemStack stack) {
        if (stack.getItem() instanceof SuitModuleItem item) return of(item.type());
        if (stack.getItem() instanceof ISuitModuleItem item) {
            SuitModuleSpec spec = item.suitModule(stack);
            return spec != null && SuitModuleRegistry.get(spec.key()) != null ? of(spec) : null;
        }
        return null;
    }

    public String key() { return builtin != null ? builtin.id() : addon.key(); }
    public boolean fits(EquipmentSlot slot) { return builtin != null ? builtin.fits(slot) : addon.fits(slot); }
    public long drainPerTick() { return builtin != null ? builtin.drainPerTick() : addon.drainPerTick(); }
    public int color() { return builtin != null ? builtin.color() : addon.color(); }
    public boolean needsVisor() { return builtin != null ? builtin.needsVisor() : addon.needsVisor(); }
    public String featureKey() { return builtin != null ? builtin.featureKey() : addon.featureKey(); }
    public String nameKey() { return builtin != null ? builtin.nameKey() : addon.nameKey(); }
    public String descriptionKey() { return builtin != null ? builtin.descriptionKey() : addon.nameKey() + ".desc"; }

    /** What the unit does, in one sentence. */
    public MutableComponent description() { return Component.translatable(descriptionKey()); }

    /** The discipline of the unit; null for an addon unit (it has no levels). */
    @Nullable public Discipline discipline() { return builtin == null ? null : builtin.discipline(); }
    /** What it needs around it to have work. */
    public Duty duty() { return builtin == null ? Duty.ALWAYS : builtin.blueprint().duty; }
    /** How much a scheme wants the unit; an addon unit is wanted in every scheme, behind the built-in ones. */
    public int weight(Scheme scheme) { return builtin == null ? 1 : builtin.blueprint().weight(scheme); }

    /** This unit in the load of a nano piece or of a quantum piece. */
    public LoadRules.Unit load(boolean nanoPiece) {
        if (builtin != null) return builtin.blueprint().in(nanoPiece);
        boolean nano = allows(SuitClass.NANO), quantum = allows(SuitClass.QUANTUM);
        return new LoadRules.Unit(key(), nanoPiece || !quantum ? latticePoints() : 1,
            nanoPiece || !nano ? LoadRules.Place.OUTER : quantum ? LoadRules.Place.EITHER : LoadRules.Place.INNER, false);
    }

    /** 0.1.8.5: suit classes, lattice points and burst (an addon unit registered without traits is quantum only). */
    public SuitModuleTraits traits() {
        if (builtin != null) return builtin.traits();
        var entry = SuitModuleRegistry.get(addon.key());
        return entry == null ? SuitModuleTraits.QUANTUM_ONLY : entry.traits();
    }
    public int latticePoints() { return traits().latticePoints(); }
    public boolean allows(SuitClass suitClass) { return traits().allows(suitClass); }
    @Nullable public SuitBurstSpec burst() { return traits().burst(); }
    /** False for passive hardware without a panel switch. */
    public boolean switchable() { return builtin == null || builtin.switchable(); }
    /** False for units that work with an empty suit. */
    public boolean needsPower() { return builtin == null || builtin.needsPower(); }
    /** False when the server config switches the unit off (the nano units have a switch). */
    public boolean enabled() { return builtin == null || NanoConfig.enabled(builtin); }

    /** The slots that take the unit. */
    public EquipmentSlot[] slots() {
        if (builtin != null) return builtin.slotArray();
        return addon.slots().stream().sorted((a, b) -> Integer.compare(b.getIndex(), a.getIndex())).toArray(EquipmentSlot[]::new);
    }

    /** A new item of the unit (the station gives it back on removal). */
    public ItemStack unitStack() {
        return unitStack(1);
    }

    /** 0.1.8.6: the item of the unit at {@code tier} (the Mk.II item for an installed Mk.II). */
    public ItemStack unitStack(int tier) {
        if (builtin != null) return new ItemStack(SuitRegistry.unitItem(builtin, tier));
        return new ItemStack(BuiltInRegistries.ITEM.get(addon.unitItem()));
    }
}
