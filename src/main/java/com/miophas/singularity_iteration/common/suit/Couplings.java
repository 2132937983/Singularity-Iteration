// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.core.api.suit.SuitBandwidth;
import com.miophas.singularity_iteration.core.api.suit.SuitSynergies;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Which couplings work now, built-in and addon ones ({@link SuitSynergies}) by the same rule: both units work. */
public final class Couplings {
    private Couplings() {}

    private static boolean bootstrapped;

    /** The public views: the synergies of addons, and the load of the suit under its old name. */
    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;
        SuitSynergies.setQuery(Couplings::active);
        SuitBandwidth.setView(new SuitBandwidth.View() {
            @Override public int load(Player player) { return sum(player, false); }
            @Override public int budget(Player player) { return sum(player, true); }
        });
    }

    /** Load or room of the worn quantum pieces together. */
    private static int sum(Player player, boolean room) {
        int sum = 0;
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!SuitModules.isQuantumPiece(piece)) continue;
            LoadRules.Bay bay = SuitModules.bay(piece);
            LoadRules.Load load = SuitModules.running(piece).load();
            sum += room ? bay.outer() + bay.inner() : load.outerShown(bay) + load.innerShown(bay);
        }
        return sum;
    }

    public static boolean active(Player player, Coupling c) {
        return QuantumConfig.enabled("synergy." + c.id) && SuitModules.level(player, c.from) > 0 && SuitModules.level(player, c.to) > 0;
    }

    public static boolean active(Player player, String key) {
        Coupling c = Coupling.byId(key);
        if (c != null) return active(player, c);
        var e = SuitSynergies.get(key);
        if (e == null) return false;
        UnitRef a = UnitRef.byKey(e.unitA()), b = UnitRef.byKey(e.unitB());
        return a != null && b != null && !a.key().equals(b.key()) && SuitModules.isActive(player, a) && SuitModules.isActive(player, b);
    }

    /** The two units of a coupling key, or null when a unit is unknown. */
    @Nullable
    public static UnitRef[] units(String key) {
        Coupling c = Coupling.byId(key);
        if (c != null) return new UnitRef[] {c.from.ref(), c.to.ref()};
        var e = SuitSynergies.get(key);
        if (e == null) return null;
        UnitRef a = UnitRef.byKey(e.unitA()), b = UnitRef.byKey(e.unitB());
        return a == null || b == null ? null : new UnitRef[] {a, b};
    }

    public static String nameKey(String key) {
        Coupling c = Coupling.byId(key);
        var e = c == null ? SuitSynergies.get(key) : null;
        return c != null ? c.nameKey() : e != null ? e.nameKey() : key;
    }

    public static int color(String key) {
        Coupling c = Coupling.byId(key);
        return c != null ? c.color() : 0x7FD8FF;
    }

    /** Every coupling key: the built-in ones, then those of addons. */
    public static List<String> allKeys() {
        List<String> out = new ArrayList<>();
        for (Coupling c : Coupling.VALUES) out.add(c.id);
        for (var e : SuitSynergies.all()) out.add(e.id().toString());
        return out;
    }

    /** The keys of the couplings that work now. */
    public static List<String> activeKeys(Player player) {
        List<String> out = new ArrayList<>();
        for (Coupling c : Coupling.VALUES) if (active(player, c)) out.add(c.id);
        for (var e : SuitSynergies.all()) if (active(player, e.id().toString())) out.add(e.id().toString());
        return out;
    }

    /** The keys whose units would both run with {@code running} (the station and the console preview a scheme with it). */
    public static List<String> of(java.util.Collection<String> running) {
        List<String> out = new ArrayList<>();
        for (String key : allKeys()) {
            UnitRef[] u = units(key);
            Coupling c = Coupling.byId(key);
            if (u != null && (c == null || QuantumConfig.enabled("synergy." + c.id)) && running.contains(u[0].key()) && running.contains(u[1].key())) out.add(key);
        }
        return out;
    }
}
