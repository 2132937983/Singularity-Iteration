// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.armory.CommandWheelClient;
import com.miophas.singularity_iteration.common.client.armory.SquadClient;
import com.miophas.singularity_iteration.common.client.armory.WheelAction;
import com.miophas.singularity_iteration.common.client.armory.WheelSlot;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.suit.SuitControl;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumActions;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The suit in the wheel (0.1.11.447): the page of the schemes, and the ring of every action the suit can do now, which opens
 * while the second action key is held. Both are read from what runs; nothing is set up for them.
 */
public final class SuitWheel {
    private SuitWheel() {}

    public static boolean wearsSuit() {
        Player p = Minecraft.getInstance().player;
        if (p == null) return false;
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) if (SuitModules.isSuitPiece(p.getItemBySlot(slot))) return true;
        return false;
    }

    // ------------------------------------------------------------------ schemes

    /** The four schemes, whether the suit changes them by itself, and the page of the console. */
    public static List<WheelSlot> schemes() {
        List<WheelSlot> out = new ArrayList<>(Scheme.COUNT + 2);
        for (Scheme s : Scheme.VALUES) out.add(new SchemeSlot(s));
        out.add(new AutoSlot());
        out.add(new PageSlot());
        return out;
    }

    private record SchemeSlot(Scheme scheme) implements WheelSlot {
        @Override public String sign() { return DisciplineIcon.sign(scheme.focus); }
        @Override public Component text(@Nullable CommandWheelClient.Target at) { return Component.translatable(scheme.nameKey()); }
        @Override public Component describe() { return Component.translatable(scheme.nameKey() + ".desc"); }
        @Override public boolean current() {
            SuitProfile p = SchemeClient.profile();
            return p != null && p.scheme == scheme;
        }
        @Override public boolean enabled(boolean orderable, boolean aimed) { return wearsSuit(); }
        @Override public Component refusal() { return Component.translatable("suit.mio_icif.denied.no_suit"); }
        @Override public void run(CommandWheelClient.Target target, boolean shift) { if (!current()) SchemeClient.send(SuitControl.Request.scheme(scheme)); }
    }

    private record AutoSlot() implements WheelSlot {
        private static boolean on() {
            SuitProfile p = SchemeClient.profile();
            return p != null && p.reflex(Reflex.SCHEME);
        }
        @Override public String sign() { return "..###...#...#.#.....##..#..##.#...#.#...#...###.."; }
        @Override public Component text(@Nullable CommandWheelClient.Target at) { return Component.translatable(Reflex.SCHEME.nameKey()); }
        @Override public Component describe() { return Component.translatable(Reflex.SCHEME.descKey()); }
        @Override public boolean current() { return on(); }
        @Override public boolean enabled(boolean orderable, boolean aimed) { return wearsSuit(); }
        @Override public Component refusal() { return Component.translatable("suit.mio_icif.denied.no_suit"); }
        @Override public void run(CommandWheelClient.Target target, boolean shift) { SchemeClient.send(SuitControl.Request.reflex(Reflex.SCHEME, !on())); }
    }

    private record PageSlot() implements WheelSlot {
        @Override public String sign() { return WheelAction.PANEL.icon; }
        @Override public Component text(@Nullable CommandWheelClient.Target at) { return Component.translatable("gui.mio_icif.command.sub.suit_page"); }
        @Override public Component describe() { return Component.translatable("gui.mio_icif.command.desc.suit_page"); }
        @Override public boolean enabled(boolean orderable, boolean aimed) { return true; }
        @Override public Component refusal() { return Component.empty(); }
        @Override public void run(CommandWheelClient.Target target, boolean shift) {
            Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features().tab(mio_icif_gui_armor_features.TAB_SUIT));
        }
    }

    // ------------------------------------------------------------------ actions

    /** Every action the wearer can do now, in the order of the running scheme: units, the core, the finisher of the squad. */
    public static List<WheelSlot> actions() {
        var player = Minecraft.getInstance().player;
        List<WheelSlot> out = new ArrayList<>(8);
        if (player == null) return out;
        for (UnitRef u : NanoSuit.availableBursts(player)) out.add(new ActionSlot(u.key()));
        if (NanoClient.actingCore(player) != null) out.add(new ActionSlot(NanoSuit.CORE_BURST));
        if (SquadClient.commander()) out.add(new ActionSlot(NanoSuit.SQUAD_FINISHER));
        return out;
    }

    /** The name of an action: a unit key, the core or the finisher of the squad. */
    public static Component name(String key) {
        if (NanoSuit.SQUAD_FINISHER.equals(key)) return Component.translatable("gui.mio_icif.finisher.name");
        if (NanoSuit.CORE_BURST.equals(key)) {
            var player = Minecraft.getInstance().player;
            return Component.translatable("hud.mio_icif.skill." + (player != null && NanoClient.actingCore(player) == FrameCore.GRAVITON ? "well" : "arc"));
        }
        UnitRef unit = UnitRef.byKey(key);
        if (unit == null) return Component.literal(key);
        if (QuantumActions.isAction(unit)) return Component.translatable(QuantumActions.nameKey(unit));
        return Component.translatable(unit.builtin() != null ? unit.nameKey() + ".action" : unit.nameKey());
    }

    private record ActionSlot(String key) implements WheelSlot {
        @Override public String sign() { return WheelAction.FINISHER.icon; }

        @Override public ItemStack item() {
            if (NanoSuit.SQUAD_FINISHER.equals(key)) return ItemStack.EMPTY;
            if (NanoSuit.CORE_BURST.equals(key)) {
                var player = Minecraft.getInstance().player;
                FrameCore core = player == null ? null : NanoClient.actingCore(player);
                return core == null ? ItemStack.EMPTY : new ItemStack(SuitRegistry.coreItem(core));
            }
            UnitRef unit = UnitRef.byKey(key);
            return unit == null || unit.builtin() == null ? ItemStack.EMPTY : new ItemStack(SuitRegistry.unitItem(unit.builtin()));
        }

        @Override public Component text(@Nullable CommandWheelClient.Target at) { return name(key); }
        @Override public Component describe() { return NanoClient.offer(key).line(); }
        @Override public boolean current() { return NanoClient.offer(key).running(); }
        @Override public float charged() { return NanoClient.offer(key).charged(); }
        @Override public boolean enabled(boolean orderable, boolean aimed) { return NanoClient.offer(key).open(); }
        @Override public Component refusal() { return NanoClient.offer(key).line(); }
        @Override public void run(CommandWheelClient.Target target, boolean shift) { NanoClient.act(NanoClient.RING, key, shift); }
    }
}
