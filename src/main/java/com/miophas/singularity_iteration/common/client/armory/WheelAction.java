// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.client.item.NanoBowHud;
import com.miophas.singularity_iteration.common.client.suit.FcsState;
import com.miophas.singularity_iteration.common.item.tools.NanoBowMode;
import com.miophas.singularity_iteration.common.item.tools.NanoBowPackets;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features;
import com.miophas.singularity_iteration.common.client.suit.FcsClient;
import com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen;
import com.miophas.singularity_iteration.common.client.suit.TacticalMapScreen;
import com.miophas.singularity_iteration.common.network.mio_icif_Network;
import java.util.Locale;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Every slot of the command wheel. 0.1.11.230 (key consolidation): the wheel is the one way in to the features that had keys
 * of their own (the tactical map N, the piece call J, the remote pilot U, the jetpack mode K, the HUD H); those keys stay,
 * unbound by default. 0.1.11.313 (wheel rework): three pages of at most eight slots ({@link Page#SQUAD}, {@link Page#SUIT},
 * {@link Page#GEAR}, the mouse wheel turns them) and the mode sub-page; every slot runs at once. The favourites fan, the
 * orders fan and "hold here" (now the hold point aimed at the sky) are gone.
 */
@OnlyIn(Dist.CLIENT)
public enum WheelAction {
    // the modes and stances count from their ordinals: keep them first and in this order
    MODE_OFFENSIVE("mode.offensive", "gui.mio_icif.wingman.mode.offensive", "......#.....#.....#....#..#.....##......##.....#..#..."),
    MODE_DISPERSAL("mode.dispersal", "gui.mio_icif.wingman.mode.dispersal", "#.....#..........#.....#.#.....#..........#.....#"),
    MODE_ESCORT("mode.escort", "gui.mio_icif.wingman.mode.escort", "########.....##..#..##.###.#.#.#.#...#.#.....#..."),
    RETURN("squad.return", "gui.mio_icif.command.sub.recall_all", "...#.....###...#####.#######.#...#..#.#.#..#.#.#."),
    STANCE_AUTO("stance.auto", "gui.mio_icif.command.sub.stance_auto", "..###...#...#.#.....########.....##.....##.....#"),
    STANCE_AIR("stance.air", "gui.mio_icif.command.sub.stance_air", "...#.....###...#.#.#.#..#..#...#......#......#..."),
    STANCE_GROUND("stance.ground", "gui.mio_icif.command.sub.stance_ground", "...#......#......#...#..#..#.#.#.#...###.....#..."),
    SUIT_UP("suit.swap", "gui.mio_icif.command.sub.suit_up", "##...#####.##########.#####..#####..#####..#####."),
    EJECT("suit.eject", "gui.mio_icif.command.sub.eject", "...#.....###...#.#.#....#...#.....##.....########"),
    PILOT("suit.pilot", "gui.mio_icif.command.sub.pilot", "........#####.##.#.###.###.###.#.##.##.##.#......"),
    CLEAN_SLATE("suit.clean_slate", "gui.mio_icif.command.sub.clean_slate", "#########...###.#.#.##..#..##.#.#.###...#########"),
    PIECE_CALL("suit.piece_call", "gui.mio_icif.command.sub.piece_call", "..###...#####.#######.##...####...###.....#......."),
    QUANTUM_RECALL("suit.recall", "gui.mio_icif.command.sub.quantum_recall", ".####..#....#.#.....##..#..##.###.#.#.#.#...###.."),
    MAP("gear.map", "gui.mio_icif.command.sub.map", "########..#..##..#..########..#..##..#..########"),
    HOLO("gear.holo", "gui.mio_icif.command.sub.holo", "..####..#..##.####.#.#..#.#.#..##..####........"),
    JETPACK("gear.jetpack", "gui.mio_icif.command.sub.jetpack", "...#.....##.....###....####...#####.##.####.#####."),
    HUD("gear.hud", "gui.mio_icif.command.sub.hud", "..........###...#...#.#..#..#.#...#...###........."),
    HUD_LAYOUT("gear.hud_layout", "gui.mio_icif.command.sub.hud_layout", "###.######.###.......###.######.###.......###.###"),
    PANEL("gear.panel", "gui.mio_icif.command.sub.panel", "########.#.#.#########.....##.....##.....########"),
    FOLLOW_SQUAD("squad.follow", "gui.mio_icif.command.sub.follow_squad", "#.....#.#...#...#.#.....#...#.....#.#...#...#.#.."),
    DEPLOY_ONE("suit.deploy_one", "gui.mio_icif.command.sub.deploy_one", "...#......#......#....#######...#......#......#..."),
    DEPLOY_ALL("suit.deploy_all", "gui.mio_icif.command.sub.deploy_all", "...#......#......#....#######...#......#......#..."),
    DATALINK("gear.datalink", "gui.mio_icif.command.sub.datalink_on", "......#.....##....###...####..#####.###############"),
    FORM_UP("order.form_up", "gui.mio_icif.command.sub.form_up", "#.....#.#...#...#.#.....#...#.....#.#...#...#.#.."),
    RETREAT("order.retreat", "gui.mio_icif.command.sub.retreat", "..#.....##....#######.##...#..#...#......#..#####"),
    HOLD_HERE("order.hold_here", "gui.mio_icif.command.sub.hold_here", ".#####..####...#####..#.......#.......#......###...."),
    CEASE("order.cease", "gui.mio_icif.command.sub.cease_fire", "..###...#...#.#...#.##..#..##.#...#.#...#...###.."),
    ROLE("order.role", "gui.mio_icif.command.sub.role_next", ".###...#...#.##....###...####.###...##.....#.#####."),
    FINISHER("order.finisher", "gui.mio_icif.command.sub.finisher", "...#......#...#######.#####...###...##.##.##...##"),
    // 0.1.11.313: the orders of the old sectors, now slots of the squad page
    FOCUS("order.focus", "gui.mio_icif.command.sub.focus", "...#....#####..#...#.##.#.##.#...#..#####....#..."),
    SUPPRESS("order.suppress", "gui.mio_icif.command.sub.suppress", "#..#..#.#.#.#...###..#######..###...#.#.#.#..#..#"),
    HOLD_POINT("order.hold_point", "gui.mio_icif.command.sub.hold_point", ".#####..####...#####..#.......#.......#......###...."),
    MODE_MENU("squad.mode", "gui.mio_icif.command.sub.mode_menu", "..#.#...#####.##...##.#...#.##...##.#####...#.#.."),
    // 0.1.11.354 (bow modes): the Nano Bow's six modes, in NanoBowMode order
    BOW_NORMAL("bow.normal", "mio_icif.nano_bow.mode.normal", NanoBowHud.ICONS[0]),
    BOW_RAPID("bow.rapid", "mio_icif.nano_bow.mode.rapid", NanoBowHud.ICONS[1]),
    BOW_CHAIN("bow.chain", "mio_icif.nano_bow.mode.chain", NanoBowHud.ICONS[2]),
    BOW_SNIPER("bow.sniper", "mio_icif.nano_bow.mode.sniper", NanoBowHud.ICONS[3]),
    BOW_FRAME("bow.frame", "mio_icif.nano_bow.mode.frame", NanoBowHud.ICONS[4]),
    BOW_EXPLOSIVE("bow.explosive", "mio_icif.nano_bow.mode.explosive", NanoBowHud.ICONS[5]);

    /** 0.1.11.313: the pages of the wheel and the mode sub-page, eight slots at most each (slot 0 at the top, clockwise). */
    public enum Page {
        SQUAD(FOCUS, SUPPRESS, HOLD_POINT, FORM_UP, FINISHER, RETREAT, CEASE, MODE_MENU),
        SUIT(SUIT_UP, EJECT, PILOT, QUANTUM_RECALL, PIECE_CALL, CLEAN_SLATE, DEPLOY_ONE, RETURN),
        GEAR(MAP, HOLO, JETPACK, DATALINK, HUD, HUD_LAYOUT, PANEL),
        MODE(MODE_OFFENSIVE, MODE_DISPERSAL, MODE_ESCORT, FOLLOW_SQUAD, STANCE_AUTO, STANCE_AIR, STANCE_GROUND, ROLE),
        /** 0.1.11.354: the Nano Bow's modes, first of the turned pages while the bow is held. */
        BOW(BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE);

        public final List<WheelAction> slots;
        Page(WheelAction... slots) { this.slots = List.of(slots); }

        public String key() { return "gui.mio_icif.command.page." + name().toLowerCase(Locale.ROOT); }

        /** The pages the mouse wheel turns through. */
        public static final Page[] TURN = {SQUAD, SUIT, GEAR};
        private static final Page[] TURN_BOW = {BOW, SQUAD, SUIT, GEAR};

        /** 0.1.11.354: the pages turned now (the bow page first while the Nano Bow is held). */
        public static Page[] turn() { return holdingBow() ? TURN_BOW : TURN; }
    }

    public final String id, key;
    /** A 7×7 pixel icon, row by row ('#' set). */
    public final String icon;

    WheelAction(String id, String key, String icon) {
        this.id = id;
        this.key = key;
        this.icon = icon.length() >= 49 ? icon.substring(0, 49) : (icon + ".".repeat(49)).substring(0, 49);
    }

    /** Items only the entanglement relay gives (a paired remote gives the rest; 0.1.11.310, audit P1, D4). */
    public boolean needsRelay() {
        return switch (this) {
            case SUIT_UP, EJECT, PILOT, CLEAN_SLATE, QUANTUM_RECALL, DATALINK, SUPPRESS -> true;
            default -> false;
        };
    }

    /** 0.1.11.354: the Nano Bow mode of a bow slot, or null. */
    public NanoBowMode bowMode() {
        return ordinal() >= BOW_NORMAL.ordinal() ? NanoBowMode.byId(ordinal() - BOW_NORMAL.ordinal()) : null;
    }

    /** 0.1.11.354: the local player holds a Nano Bow. */
    public static boolean holdingBow() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !NanoBowPackets.heldBow(mc.player).isEmpty();
    }

    /** A step that cannot be taken back, drawn red. */
    public boolean dangerous() { return this == CLEAN_SLATE; }

    /** The label now (cease or free fire, the data link on or off, recall one or all, the finisher's style). */
    public String label() {
        return switch (this) {
            case CEASE -> !selected().isEmpty() && selected().stream().allMatch(WingmanCommandPackets.Unit::holdFire)
                ? "gui.mio_icif.command.sub.free_fire" : key;
            case DATALINK -> SquadClient.datalink() ? "gui.mio_icif.command.sub.datalink_off" : key;
            case ROLE -> SquadClient.selectedUnit() == null ? "gui.mio_icif.command.sub.role_auto" : key;
            case RETURN -> SquadClient.selectedUnit() == null ? key : "gui.mio_icif.command.sub.recall_one";
            default -> key;
        };
    }

    /** The one line under the wheel that says what the slot does. */
    public Component describe() {
        if (this == FINISHER) {
            var f = SquadClient.finisher();
            if (finisherReady() && f.next() >= 0)
                return Component.translatable("gui.mio_icif.command.desc.finisher_ready", Component.translatable("gui.mio_icif.finisher.style." + SquadHud.STYLES[f.next()]));
            return Component.translatable("gui.mio_icif.command.desc.finisher", f.charge());
        }
        if (this == MODE_MENU) {
            WingmanCommandPackets.Unit one = SquadClient.selectedUnit();
            int mode = one != null ? one.mode() : SquadClient.squadMode();
            Component m = mode >= 0 && mode < 3 ? Component.translatable(values()[mode].key) : Component.literal("-");
            return Component.translatable("gui.mio_icif.command.desc.mode_menu", m);
        }
        return Component.translatable("gui.mio_icif.command.desc." + id.replace('.', '_'));
    }

    /** True for the mode or stance the selection has now (marked on the mode page). */
    public boolean current() {
        WingmanCommandPackets.Unit one = SquadClient.selectedUnit();
        return switch (this) {
            case MODE_OFFENSIVE, MODE_DISPERSAL, MODE_ESCORT -> (one != null ? one.mode() : SquadClient.squadMode()) == ordinal();
            default -> bowMode() != null && holdingBow()
                && NanoBowMode.of(NanoBowPackets.heldBow(Minecraft.getInstance().player)) == bowMode();
        };
    }

    /** 0.1.11.311: the finisher is full and off cooldown. */
    static boolean finisherReady() {
        var f = SquadClient.finisher();
        return SquadClient.commander() && f.charge() >= 100 && f.cooldown() == 0;
    }

    /** The orderable Wingmen of the selection. */
    static List<WingmanCommandPackets.Unit> selected() {
        WingmanCommandPackets.Unit one = SquadClient.selectedUnit();
        List<WingmanCommandPackets.Unit> out = new ArrayList<>();
        for (WingmanCommandPackets.Unit u : SquadClient.orderable()) if (one == null || u.id().equals(one.id())) out.add(u);
        return out;
    }

    /** True when the slot works now ({@code orderable}: the selection has a Wingman that takes orders; {@code aimed}: a creature in the crosshair). */
    public boolean enabled(boolean orderable, boolean aimed) {
        if (needsRelay() && !SquadClient.full()) return false;
        return switch (this) {
            case MODE_OFFENSIVE, MODE_DISPERSAL, MODE_ESCORT, RETURN, STANCE_AUTO, STANCE_AIR, STANCE_GROUND, SUIT_UP, PILOT, CLEAN_SLATE,
                 FOLLOW_SQUAD, FORM_UP, RETREAT, HOLD_HERE, CEASE, ROLE, SUPPRESS, HOLD_POINT, MODE_MENU -> orderable;
            case FOCUS -> orderable && aimed;
            case DEPLOY_ONE, DEPLOY_ALL -> SquadClient.commander();
            case FINISHER -> finisherReady();
            case QUANTUM_RECALL -> SquadClient.recallCooldown() <= 0 && !SquadClient.units().isEmpty();
            case MAP -> FcsState.active(SuitModuleType.HOLOMAP);
            case HOLO -> HoloTable.available();
            case BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE -> holdingBow();
            default -> true;
        };
    }

    /**
     * Runs the slot (the wheel is closed first by the caller when this opens a screen). {@code shift}: the deployment sends
     * every suit that can fly.
     */
    public void run(UUID unit, CommandWheelClient.Target target, boolean shift) {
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
            case MAP -> mc.setScreen(new TacticalMapScreen());
            case HOLO -> HoloTable.open();
            case JETPACK -> mio_icif_Network.sendJetpackModeSwitch();
            case HUD -> {
                if (mc.player != null) FcsClient.toggleHud(mc.player);
            }
            case HUD_LAYOUT -> mc.setScreen(new HudLayoutScreen(null));
            case PANEL -> mc.setScreen(new mio_icif_gui_armor_features());
            case FOLLOW_SQUAD -> SquadClient.send(WingmanCommands.A_SQUAD, unit, (byte) 0, null, -1);
            case DEPLOY_ONE, DEPLOY_ALL -> SquadClient.send(WingmanCommands.A_DEPLOY, WingmanCommandPackets.ALL,
                (byte) (this == DEPLOY_ALL || shift ? 1 : 0), null, -1);
            case DATALINK -> SquadClient.send(WingmanCommands.A_DATALINK, WingmanCommandPackets.ALL, (byte) (SquadClient.datalink() ? 0 : 1), null, -1);
            case FORM_UP -> SquadClient.send(WingmanCommands.A_FORM_UP, unit, (byte) 0, null, -1);
            case RETREAT -> SquadClient.send(WingmanCommands.A_RETREAT, unit, (byte) 0, null, -1);
            case HOLD_HERE -> SquadClient.send(WingmanCommands.A_HOLD, unit, (byte) 1, null, -1);
            case CEASE -> SquadClient.send(WingmanCommands.A_CEASE, unit, (byte) (label().equals(key) ? 1 : 0), null, -1);
            case ROLE -> SquadClient.send(WingmanCommands.A_ROLE, unit, (byte) (WingmanCommandPackets.ALL.equals(unit) ? -1 : -2), null, -1);
            case FINISHER -> SquadClient.send(WingmanCommands.A_FINISHER, WingmanCommandPackets.ALL, (byte) 0, null, -1);
            case FOCUS -> SquadClient.send(WingmanCommands.A_FOCUS, unit, (byte) 0, null, target.entityId());
            case SUPPRESS -> SquadClient.send(WingmanCommands.A_SUPPRESS, unit, (byte) 0, target.point(), -1);
            // 0.1.11.313: "hold here" joined the hold point: aimed at the sky, each Wingman holds where it is
            case HOLD_POINT -> {
                if (target.sky()) SquadClient.send(WingmanCommands.A_HOLD, unit, (byte) 1, null, -1);
                else SquadClient.send(WingmanCommands.A_MOVE, unit, (byte) 0, target.point(), -1);
            }
            case MODE_MENU -> { }   // the wheel opens the mode page
            case BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE ->
                PacketDistributor.sendToServer(new NanoBowPackets.Pick((byte) bowMode().ordinal()));
        }
    }

    /** Why the slot does not work now (the line under the wheel, and the action bar). */
    public Component refusal() {
        if (needsRelay() && !SquadClient.full()) return Component.translatable("message.mio_icif.command.needs_relay");
        return switch (this) {
            case MAP -> Component.translatable("gui.mio_icif.tactical_map.need_unit");
            case QUANTUM_RECALL -> SquadClient.units().isEmpty() ? Component.translatable("message.mio_icif.command.no_unit")
                : Component.translatable("gui.mio_icif.command.recall_cd", (SquadClient.recallCooldown() + 19) / 20);
            case DEPLOY_ONE, DEPLOY_ALL -> Component.translatable("message.mio_icif.command.no_link");
            case FOCUS -> selected().isEmpty() ? Component.translatable("message.mio_icif.command.no_unit")
                : Component.translatable("gui.mio_icif.command.need_target");
            case HOLO -> Component.translatable("message.mio_icif.command.holo_needs_mk2");
            case BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE -> Component.translatable("message.mio_icif.nano_bow.hold_bow");
            case FINISHER -> SquadClient.finisher().cooldown() > 0
                ? Component.translatable("message.mio_icif.finisher.cooldown", SquadClient.finisher().charge(), SquadClient.finisher().cooldown())
                : Component.translatable("message.mio_icif.finisher.charging", SquadClient.finisher().charge(), 0);
            default -> Component.translatable("message.mio_icif.command.no_unit");
        };
    }
}
