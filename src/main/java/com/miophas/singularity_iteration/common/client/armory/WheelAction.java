// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.client.bastion.GridSightView;
import com.miophas.singularity_iteration.common.client.bastion.SightView;
import com.miophas.singularity_iteration.common.client.item.NanoBowHud;
import com.miophas.singularity_iteration.common.client.suit.FcsState;
import com.miophas.singularity_iteration.common.item.tools.NanoBowMode;
import com.miophas.singularity_iteration.common.item.tools.NanoBowPackets;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features;
import com.miophas.singularity_iteration.common.client.suit.FcsClient;
import com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen;
import com.miophas.singularity_iteration.common.client.suit.SuitWheel;
import com.miophas.singularity_iteration.common.client.suit.TacticalMapScreen;
import com.miophas.singularity_iteration.common.network.mio_icif_Network;
import java.util.Locale;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Every slot of the command wheel. 0.1.11.230 (key consolidation): the wheel is the one way in to the features that had keys
 * of their own (the tactical map N, the piece call J, the remote pilot U, the jetpack mode K, the HUD H); those keys stay,
 * unbound by default. 0.1.11.313 (wheel rework): three pages ({@link Page#SQUAD}, {@link Page#SUIT},
 * {@link Page#GEAR}, the mouse wheel turns them); every slot runs at once. The favourites fan, the
 * orders fan and "hold here" (now the hold point aimed at the sky) are gone.
 */
@OnlyIn(Dist.CLIENT)
public enum WheelAction implements WheelSlot {
    /** 0.1.11.427: "that one" or "there": a mob in the crosshair is attacked, a friend protected (0.1.11.445), else the place is held; Shift: the area is swept. */
    HERE("order.here", "gui.mio_icif.command.sub.hold_point", ".#####..####...#####..#.......#.......#......###...."),
    /** 0.1.11.427: "back to me" (form up, retreat and escort in one), and again to let them act freely. */
    CLOSE("order.close", "gui.mio_icif.command.sub.close", "..#.....##....#######.##...#..#...#......#..#####"),
    RETURN("squad.return", "gui.mio_icif.command.sub.recall_all", "...#.....###...#####.#######.#...#..#.#.#..#.#.#."),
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
    DEPLOY_ONE("suit.deploy_one", "gui.mio_icif.command.sub.deploy_one", "...#......#......#....#######...#......#......#..."),
    DATALINK("gear.datalink", "gui.mio_icif.command.sub.datalink_on", "......#.....##....###...####..#####.###############"),
    /** 0.1.11.470 (BASTION): the lattice view of what is his. */
    SIGHT("gear.sight", "gui.mio_icif.command.sub.sight", "##...###.....#...#.....###.....#...#.....###...##"),
    /** 0.1.11.478: the grid view: the cables with what goes through them. */
    GRID("gear.grid", "gui.mio_icif.command.sub.grid", "...#......#...#######...#...#######...#......#..."),
    FINISHER("order.finisher", "gui.mio_icif.command.sub.finisher", "...#......#...#######.#####...###...##.##.##...##"),
    // 0.1.11.354 (bow modes): the Nano Bow's six modes, in NanoBowMode order
    BOW_NORMAL("bow.normal", "mio_icif.nano_bow.mode.normal", NanoBowHud.ICONS[0]),
    BOW_RAPID("bow.rapid", "mio_icif.nano_bow.mode.rapid", NanoBowHud.ICONS[1]),
    BOW_CHAIN("bow.chain", "mio_icif.nano_bow.mode.chain", NanoBowHud.ICONS[2]),
    BOW_SNIPER("bow.sniper", "mio_icif.nano_bow.mode.sniper", NanoBowHud.ICONS[3]),
    BOW_FRAME("bow.frame", "mio_icif.nano_bow.mode.frame", NanoBowHud.ICONS[4]),
    BOW_EXPLOSIVE("bow.explosive", "mio_icif.nano_bow.mode.explosive", NanoBowHud.ICONS[5]);

    /**
     * 0.1.11.313: the pages of the wheel (slot 0 at the top, clockwise). 0.1.11.427: a Wingman judges for itself, so the squad
     * page keeps only what it cannot know; stances, roles and cease fire are manual settings of the Armory console.
     */
    public enum Page {
        SQUAD(HERE, CLOSE, FINISHER, DEPLOY_ONE, RETURN),
        SUIT(SUIT_UP, EJECT, PILOT, QUANTUM_RECALL, PIECE_CALL, CLEAN_SLATE),
        GEAR(MAP, HOLO, SIGHT, GRID, JETPACK, DATALINK, HUD, HUD_LAYOUT, PANEL),
        /** 0.1.11.466: the six suits of the paired Armory. */
        ARMS(ArmsWheel::slots),
        /** 0.1.11.354: the Nano Bow's modes, first of the turned pages while the bow is held. */
        BOW(BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE),
        /** 0.1.11.447: the running schemes of the suit. */
        SCHEME(SuitWheel::schemes),
        /** 0.1.11.447: every action the suit can do now; the ring of the second action key. */
        ACTIONS(SuitWheel::actions);

        private final Supplier<List<WheelSlot>> slots;
        Page(WheelAction... slots) {
            List<WheelSlot> fixed = List.of(slots);
            this.slots = () -> fixed;
        }
        Page(Supplier<List<WheelSlot>> slots) { this.slots = slots; }

        public List<WheelSlot> slots() { return slots.get(); }
        /** The pages with orders for Wingmen show who gets them. */
        public boolean squad() { return this == SQUAD || this == SUIT; }

        public String key() { return "gui.mio_icif.command.page." + name().toLowerCase(Locale.ROOT); }

        private static final Page[] RING = {ACTIONS, SCHEME};

        /**
         * The pages the mouse wheel turns through now: the bow first while the Nano Bow is held (0.1.11.354), the schemes while
         * a suit is worn. {@code ring}: the wheel of the action key, which is about the suit alone.
         */
        public static Page[] turn(boolean ring) {
            if (ring) return RING;
            List<Page> out = new ArrayList<>(6);
            if (ArmsWheel.linked()) out.add(ARMS);      // one turn back from the page that opens: the pages after it stay as they were
            if (holdingBow()) out.add(BOW);
            out.add(SQUAD);
            out.add(SUIT);
            if (SuitWheel.wearsSuit()) out.add(SCHEME);
            out.add(GEAR);
            return out.toArray(Page[]::new);
        }
    }

    public final String id, key;
    /** A 7×7 pixel icon, row by row ('#' set). */
    public final String icon;

    WheelAction(String id, String key, String icon) {
        this.id = id;
        this.key = key;
        this.icon = icon.length() >= 49 ? icon.substring(0, 49) : (icon + ".".repeat(49)).substring(0, 49);
    }

    @Override public String sign() { return icon; }
    @Override public Component text(@Nullable CommandWheelClient.Target at) { return Component.translatable(label(at)); }
    /** 0.1.11.311: the charge of the finisher as a gold rim. */
    @Override public float charged() { return this == FINISHER ? SquadClient.finisher().charge() / 100F : 1; }

    /** Items only the entanglement relay gives (a paired remote gives the rest; 0.1.11.310, audit P1, D4). */
    public boolean needsRelay() {
        return switch (this) {
            case SUIT_UP, EJECT, PILOT, CLEAN_SLATE, QUANTUM_RECALL, DATALINK -> true;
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

    /** True when every selected Wingman has been called back (the slot lets them go). */
    private static boolean allClose() {
        List<WingmanCommandPackets.Unit> sel = selected();
        return !sel.isEmpty() && sel.stream().allMatch(u -> u.mode() == WingmanMode.CLOSE.ordinal());
    }

    /** The label now (call back or let go, the data link on or off, recall one or all). */
    public String label() { return label(null); }

    /** {@code at}: what is in the crosshair, or null. */
    public String label(@Nullable CommandWheelClient.Target at) {
        return switch (this) {
            case HERE -> at == null || at.entityId() < 0 ? key : at.friend() ? "gui.mio_icif.command.sub.protect" : "gui.mio_icif.command.sub.focus";
            case PILOT -> PilotClient.piloting() ? "gui.mio_icif.command.sub.pilot_leave" : key;
            case CLOSE -> allClose() ? "gui.mio_icif.command.sub.free" : key;
            case DATALINK -> SquadClient.datalink() ? "gui.mio_icif.command.sub.datalink_off" : key;
            case SIGHT -> SightView.isOpen() ? "gui.mio_icif.command.sub.sight_off" : key;
            case GRID -> GridSightView.isOpen() ? "gui.mio_icif.command.sub.grid_off" : key;
            case RETURN -> SquadClient.selection().isEmpty() ? key : "gui.mio_icif.command.sub.recall_one";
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
        if (this == CLOSE && allClose()) return Component.translatable("gui.mio_icif.command.desc.order_free");
        if (this == GRID && !GridSightView.able()) return Component.translatable("lattice.mio_icif.grid.cannot");
        return Component.translatable("gui.mio_icif.command.desc." + id.replace('.', '_'));
    }

    /** True for what is on now (marked under its label). */
    public boolean current() {
        return switch (this) {
            case CLOSE -> allClose();
            case SIGHT -> SightView.isOpen();
            case GRID -> GridSightView.isOpen();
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
    public static List<WingmanCommandPackets.Unit> selected() {
        var picked = SquadClient.selection();
        List<WingmanCommandPackets.Unit> out = new ArrayList<>();
        for (WingmanCommandPackets.Unit u : SquadClient.orderable()) if (picked.isEmpty() || picked.contains(u.id())) out.add(u);
        return out;
    }

    /** True when the slot works now ({@code orderable}: the selection has a Wingman that takes orders; {@code aimed}: a creature in the crosshair). */
    public boolean enabled(boolean orderable, boolean aimed) {
        if (this == PILOT && PilotClient.piloting()) return true;   // the way back needs no link
        if (needsRelay() && !SquadClient.full()) return false;
        return switch (this) {
            case HERE, CLOSE, RETURN, SUIT_UP, PILOT, CLEAN_SLATE -> orderable;
            case DEPLOY_ONE -> SquadClient.commander();
            case FINISHER -> finisherReady();
            case QUANTUM_RECALL -> SquadClient.recallCooldown() <= 0 && !SquadClient.units().isEmpty();
            case MAP -> FcsState.active(SuitModuleType.HOLOMAP);
            case HOLO -> HoloTable.available();
            case GRID -> GridSightView.able();
            case BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE -> holdingBow();
            default -> true;
        };
    }

    /**
     * Runs the slot (the wheel is closed first by the caller when this opens a screen). {@code shift}: the deployment sends
     * every suit that can fly.
     */
    public void run(CommandWheelClient.Target target, boolean shift) {
        Minecraft mc = Minecraft.getInstance();
        switch (this) {
            case HERE -> {
                if (target.entityId() >= 0) SquadClient.send(target.friend() ? WingmanCommands.A_PROTECT : WingmanCommands.A_FOCUS, 0, null, target.entityId());
                else if (target.sky()) SquadClient.send(WingmanCommands.A_HOLD, 1, null, -1);   // 0.1.11.313: aimed at the sky, each holds where it is
                else SquadClient.send(shift && SquadClient.full() ? WingmanCommands.A_SUPPRESS : WingmanCommands.A_MOVE, 0, target.point(), -1);
            }
            case CLOSE -> SquadClient.send(WingmanCommands.A_MODE, (allClose() ? WingmanMode.AUTO : WingmanMode.CLOSE).ordinal(), null, -1);
            case RETURN -> SquadClient.send(WingmanCommands.A_RETURN, 0, null, -1);
            case SUIT_UP -> SquadClient.send(WingmanCommands.A_SUIT_UP, 0, null, -1);
            case EJECT -> SquadClient.send(WingmanCommands.A_EJECT, 0);
            case PILOT -> PilotClient.toggle();
            case CLEAN_SLATE -> SquadClient.send(WingmanCommands.A_CLEAN_SLATE, 0);
            case QUANTUM_RECALL -> SquadClient.send(WingmanCommands.A_QUANTUM_RECALL, 0);
            case PIECE_CALL -> mc.setScreen(new PieceCallScreen());
            case MAP -> mc.setScreen(new TacticalMapScreen());
            case HOLO -> HoloTable.open();
            case SIGHT -> SightView.toggle();
            case GRID -> GridSightView.toggle();
            case JETPACK -> mio_icif_Network.sendJetpackModeSwitch();
            case HUD -> {
                if (mc.player != null) FcsClient.toggleHud(mc.player);
            }
            case HUD_LAYOUT -> mc.setScreen(new HudLayoutScreen(null));
            case PANEL -> mc.setScreen(new mio_icif_gui_armor_features());
            case DEPLOY_ONE -> SquadClient.send(WingmanCommands.A_DEPLOY, shift ? 1 : 0);
            case DATALINK -> SquadClient.send(WingmanCommands.A_DATALINK, SquadClient.datalink() ? 0 : 1);
            case FINISHER -> SquadClient.send(WingmanCommands.A_FINISHER, 0);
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
            case DEPLOY_ONE -> Component.translatable("message.mio_icif.command.no_link");
            case HOLO -> Component.translatable("message.mio_icif.command.holo_needs_mk2");
            case BOW_NORMAL, BOW_RAPID, BOW_CHAIN, BOW_SNIPER, BOW_FRAME, BOW_EXPLOSIVE -> Component.translatable("message.mio_icif.nano_bow.hold_bow");
            case FINISHER -> SquadClient.finisher().cooldown() > 0
                ? Component.translatable("message.mio_icif.finisher.cooldown", SquadClient.finisher().charge(), SquadClient.finisher().cooldown())
                : Component.translatable("message.mio_icif.finisher.charging", SquadClient.finisher().charge(), 0);
            default -> Component.translatable("message.mio_icif.command.no_unit");
        };
    }
}
