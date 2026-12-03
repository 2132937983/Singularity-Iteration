// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FcsState;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.230 (key consolidation, decisions one to four A): every item of the command wheel's fans. The wheel is the one way
 * in to the features that had keys of their own (the tactical map N, the piece call J, the remote pilot U, the jetpack mode
 * K, the HUD H); those keys stay, unbound by default. Items of the {@link Group#SQUAD} need an orderable Wingman (and the
 * command link); the {@link Group#GEAR} items work for anyone. Any item can be pinned to the favourites fan
 * ({@link #favorites}, at most {@link #MAX_FAVORITES}, saved in the client config).
 */
@OnlyIn(Dist.CLIENT)
public enum WheelAction {
    // the control fan: the three modes, the way home, the stance (G3b)
    MODE_OFFENSIVE("mode.offensive", "gui.mio_icif.wingman.mode.offensive", 0xFF5238, Group.CONTROL),
    MODE_DISPERSAL("mode.dispersal", "gui.mio_icif.wingman.mode.dispersal", 0xFFB333, Group.CONTROL),
    MODE_ESCORT("mode.escort", "gui.mio_icif.wingman.mode.escort", 0x4DE6FF, Group.CONTROL),
    RETURN("squad.return", "gui.mio_icif.command.sub.return", 0x9B7CFF, Group.CONTROL),
    STANCE_AUTO("stance.auto", "gui.mio_icif.command.sub.stance_auto", 0xC8D2DC, Group.CONTROL),
    STANCE_AIR("stance.air", "gui.mio_icif.command.sub.stance_air", 0x8FD3FF, Group.CONTROL),
    STANCE_GROUND("stance.ground", "gui.mio_icif.command.sub.stance_ground", 0xC9A36B, Group.CONTROL),
    // the suit fan (0.1.11.65) with the piece call and the quantum recall (each a sector or a key of its own before)
    SUIT_UP("suit.swap", "gui.mio_icif.command.sub.suit_up", 0xFFD24D, Group.SUIT),
    EJECT("suit.eject", "gui.mio_icif.command.sub.eject", 0xFF8A3D, Group.SUIT),
    PILOT("suit.pilot", "gui.mio_icif.command.sub.pilot", 0x6FF3D6, Group.SUIT),
    CLEAN_SLATE("suit.clean_slate", "gui.mio_icif.command.sub.clean_slate", 0xFF4D8A, Group.SUIT),
    PIECE_CALL("suit.piece_call", "gui.mio_icif.command.sub.piece_call", 0xB98CFF, Group.SUIT),
    QUANTUM_RECALL("suit.recall", "gui.mio_icif.command.sub.quantum_recall", 0x9B7CFF, Group.SUIT),
    // the gear fan: the suit's own screens and switches
    MAP("gear.map", "gui.mio_icif.command.sub.map", 0x4DE1C1, Group.GEAR),
    HOLO("gear.holo", "gui.mio_icif.command.sub.holo", 0x4DE1C1, Group.GEAR),
    JETPACK("gear.jetpack", "gui.mio_icif.command.sub.jetpack", 0xFFB333, Group.GEAR),
    HUD("gear.hud", "gui.mio_icif.command.sub.hud", 0x8FD3FF, Group.GEAR),
    HUD_LAYOUT("gear.hud_layout", "gui.mio_icif.command.sub.hud_layout", 0x8FD3FF, Group.GEAR),
    PANEL("gear.panel", "gui.mio_icif.command.sub.panel", 0xDDE7EC, Group.GEAR),
    // 0.1.11.310 (Wingman audit batch 4: P2, P4, P15), after the older items (the modes and stances count from their ordinals)
    FOLLOW_SQUAD("squad.follow", "gui.mio_icif.command.sub.follow_squad", 0xB98CFF, Group.CONTROL),
    DEPLOY_ONE("suit.deploy_one", "gui.mio_icif.command.sub.deploy_one", 0x5CFF9A, Group.SUIT),
    DEPLOY_ALL("suit.deploy_all", "gui.mio_icif.command.sub.deploy_all", 0x5CFF9A, Group.SUIT),
    DATALINK("gear.datalink", "gui.mio_icif.command.sub.datalink_on", 0x6FF3D6, Group.GEAR),
    FORM_UP("order.form_up", "gui.mio_icif.command.sub.form_up", 0xB8D8FF, Group.ORDERS),
    RETREAT("order.retreat", "gui.mio_icif.command.sub.retreat", 0xFFB333, Group.ORDERS),
    HOLD_HERE("order.hold_here", "gui.mio_icif.command.sub.hold_here", 0x5CEBFF, Group.ORDERS),
    CEASE("order.cease", "gui.mio_icif.command.sub.cease_fire", 0xFF6A4D, Group.ORDERS),
    ROLE("order.role", "gui.mio_icif.command.sub.role_next", 0xC8D2DC, Group.ORDERS),
    /** 0.1.11.311 (P8): the squad finisher (its label names the style it takes, or the charge). */
    FINISHER("order.finisher", "gui.mio_icif.command.sub.finisher", 0xFFFFFF, Group.ORDERS);

    /** Which fan an item is in (0.1.11.310: ORDERS, the fan of the form-up sector). */
    public enum Group { CONTROL, SUIT, GEAR, ORDERS }

    public static final int MAX_FAVORITES = 3;
    /** Favourites of a new player. */
    public static final List<String> DEFAULT_FAVORITES = List.of("gear.map", "gear.jetpack", "suit.pilot");

    public final String id, key;
    public final int color;
    public final Group group;

    WheelAction(String id, String key, int color, Group group) {
        this.id = id;
        this.key = key;
        this.color = color;
        this.group = group;
    }

    @Nullable
    public static WheelAction byId(String id) {
        for (WheelAction a : values()) if (a.id.equals(id)) return a;
        return null;
    }

    /** The items of a fan in order. */
    public static List<WheelAction> of(Group group) {
        List<WheelAction> out = new ArrayList<>();
        for (WheelAction a : values()) if (a.group == group) out.add(a);
        return out;
    }

    /** The favourites (unknown ids of an older or newer version are left out). */
    public static List<WheelAction> favorites() {
        // 0.1.11.299: made again only when the pinned ids change (the open wheel asked for each item, each frame)
        List<String> ids = FcsClientConfig.wheelFavorites();
        if (ids.equals(favoriteIds)) return favoriteList;
        List<WheelAction> out = new ArrayList<>();
        for (String id : ids) {
            WheelAction a = byId(id);
            if (a != null && !out.contains(a) && out.size() < MAX_FAVORITES) out.add(a);
        }
        favoriteIds = List.copyOf(ids);
        favoriteList = List.copyOf(out);
        return favoriteList;
    }

    private static List<String> favoriteIds;
    private static List<WheelAction> favoriteList = List.of();

    /** Pins or unpins this item; false when the favourites are full. */
    public boolean toggleFavorite() {
        List<String> ids = new ArrayList<>();
        for (WheelAction a : favorites()) ids.add(a.id);
        if (!ids.remove(id)) {
            if (ids.size() >= MAX_FAVORITES) return false;
            ids.add(id);
        }
        FcsClientConfig.setWheelFavorites(ids);
        return true;
    }

    public boolean favorite() { return favorites().contains(this); }

    /** 0.1.11.310 (audit P1, D4): items only the entanglement relay gives (a paired remote gives the rest). */
    public boolean needsRelay() {
        return switch (this) {
            case SUIT_UP, EJECT, PILOT, CLEAN_SLATE, QUANTUM_RECALL, DATALINK -> true;
            default -> false;
        };
    }

    /** 0.1.11.310: the label now (cease or free fire, the data link on or off, one Wingman's role or all automatic). */
    public String label() {
        return switch (this) {
            case CEASE -> !selected().isEmpty() && selected().stream().allMatch(WingmanCommandPackets.Unit::holdFire)
                ? "gui.mio_icif.command.sub.free_fire" : key;
            case DATALINK -> SquadClient.datalink() ? "gui.mio_icif.command.sub.datalink_off" : key;
            case ROLE -> SquadClient.selectedUnit() == null ? "gui.mio_icif.command.sub.role_auto" : key;
            case FINISHER -> finisherReady() && SquadClient.finisher().next() >= 0
                ? "gui.mio_icif.finisher.style." + SquadHud.STYLES[SquadClient.finisher().next()] : key;
            default -> key;
        };
    }

    /** 0.1.11.311: the finisher is full and off cooldown. */
    static boolean finisherReady() {
        var f = SquadClient.finisher();
        return SquadClient.commander() && f.charge() >= 100 && f.cooldown() == 0;
    }

    /** The orderable Wingmen of the selection. */
    private static List<WingmanCommandPackets.Unit> selected() {
        WingmanCommandPackets.Unit one = SquadClient.selectedUnit();
        List<WingmanCommandPackets.Unit> out = new ArrayList<>();
        for (WingmanCommandPackets.Unit u : SquadClient.orderable()) if (one == null || u.id().equals(one.id())) out.add(u);
        return out;
    }

    /** True when the item works now ({@code orderable}: the selection has a Wingman that takes orders). */
    public boolean enabled(boolean orderable) {
        if (needsRelay() && !SquadClient.full()) return false;
        return switch (this) {
            case MODE_OFFENSIVE, MODE_DISPERSAL, MODE_ESCORT, RETURN, STANCE_AUTO, STANCE_AIR, STANCE_GROUND, SUIT_UP, PILOT, CLEAN_SLATE,
                 FOLLOW_SQUAD, FORM_UP, RETREAT, HOLD_HERE, CEASE, ROLE -> orderable;
            case DEPLOY_ONE, DEPLOY_ALL -> SquadClient.commander();
            case FINISHER -> finisherReady();
            case QUANTUM_RECALL -> SquadClient.recallCooldown() <= 0 && !SquadClient.units().isEmpty();
            case MAP -> FcsState.active(SuitModuleType.HOLOMAP);
            case HOLO -> HoloTable.available();
            default -> true;
        };
    }

    /** Runs the item (the wheel is closed first by the caller when this opens a screen). */
    public void run(UUID unit) {
        Minecraft mc = Minecraft.getInstance();
        switch (this) {
            case MODE_OFFENSIVE, MODE_DISPERSAL, MODE_ESCORT -> SquadClient.send(WingmanCommands.A_MODE, unit, (byte) ordinal(), null, -1);
            case RETURN -> SquadClient.send(WingmanCommands.A_RETURN, unit, (byte) 0, null, -1);
            case STANCE_AUTO, STANCE_AIR, STANCE_GROUND ->
                SquadClient.send(WingmanCommands.A_STANCE, unit, (byte) (ordinal() - STANCE_AUTO.ordinal()), null, -1);
            case SUIT_UP -> SquadClient.send(WingmanCommands.A_SUIT_UP, unit, (byte) 0, null, -1);
            case EJECT -> SquadClient.send(WingmanCommands.A_EJECT, WingmanCommandPackets.ALL, (byte) 0, null, -1);
            case PILOT -> SquadClient.send(WingmanCommands.A_PILOT, unit, (byte) 0, null, -1);
            case CLEAN_SLATE -> SquadClient.send(WingmanCommands.A_CLEAN_SLATE, WingmanCommandPackets.ALL, (byte) 0, null, -1);
            case QUANTUM_RECALL -> SquadClient.send(WingmanCommands.A_QUANTUM_RECALL, WingmanCommandPackets.ALL, (byte) 0, null, -1);
            case PIECE_CALL -> mc.setScreen(new PieceCallScreen());
            case MAP -> mc.setScreen(new com.miophas.singularity_iteration.common.client.suit.TacticalMapScreen());
            case HOLO -> HoloTable.open();
            case JETPACK -> com.miophas.singularity_iteration.common.network.mio_icif_Network.sendJetpackModeSwitch();
            case HUD -> {
                if (mc.player != null) com.miophas.singularity_iteration.common.client.suit.FcsClient.toggleHud(mc.player);
            }
            case HUD_LAYOUT -> mc.setScreen(new com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen(null));
            case PANEL -> mc.setScreen(new com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features());
            case FOLLOW_SQUAD -> SquadClient.send(WingmanCommands.A_SQUAD, unit, (byte) 0, null, -1);
            case DEPLOY_ONE, DEPLOY_ALL -> SquadClient.send(WingmanCommands.A_DEPLOY, WingmanCommandPackets.ALL, (byte) (this == DEPLOY_ALL ? 1 : 0), null, -1);
            case DATALINK -> SquadClient.send(WingmanCommands.A_DATALINK, WingmanCommandPackets.ALL, (byte) (SquadClient.datalink() ? 0 : 1), null, -1);
            case FORM_UP -> SquadClient.send(WingmanCommands.A_FORM_UP, unit, (byte) 0, null, -1);
            case RETREAT -> SquadClient.send(WingmanCommands.A_RETREAT, unit, (byte) 0, null, -1);
            case HOLD_HERE -> SquadClient.send(WingmanCommands.A_HOLD, unit, (byte) 1, null, -1);
            case CEASE -> SquadClient.send(WingmanCommands.A_CEASE, unit, (byte) (label().equals(key) ? 1 : 0), null, -1);
            case ROLE -> SquadClient.send(WingmanCommands.A_ROLE, unit, (byte) (WingmanCommandPackets.ALL.equals(unit) ? -1 : -2), null, -1);
            case FINISHER -> SquadClient.send(WingmanCommands.A_FINISHER, WingmanCommandPackets.ALL, (byte) 0, null, -1);
        }
    }

    /** Why the item does not work now (for the action bar). */
    public Component refusal() {
        if (needsRelay() && !SquadClient.full()) return Component.translatable("message.mio_icif.command.needs_relay");
        return switch (this) {
            case MAP -> Component.translatable("gui.mio_icif.tactical_map.need_unit");
            case QUANTUM_RECALL -> Component.translatable("gui.mio_icif.command.recall_cd", (SquadClient.recallCooldown() + 19) / 20);
            case DEPLOY_ONE, DEPLOY_ALL -> Component.translatable("message.mio_icif.command.no_link");
            case FINISHER -> SquadClient.finisher().cooldown() > 0
                ? Component.translatable("message.mio_icif.finisher.cooldown", SquadClient.finisher().charge(), SquadClient.finisher().cooldown())
                : Component.translatable("message.mio_icif.finisher.charging", SquadClient.finisher().charge(), 0);
            default -> Component.translatable("message.mio_icif.command.no_unit");
        };
    }
}
