package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Recall;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Category;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot.Device;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelCharts;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelStyle;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.common.network.EnergyTerminalTogglePacket;
import com.miophas.singularity_iteration.common.network.GridPackets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridHistory;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.GridVerdict;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.area.PlaceMarker;
import com.miophas.singularity_iteration.common.client.energy.GridNoteText;
import com.miophas.singularity_iteration.common.client.energy.PowerReasonText;
import com.miophas.singularity_iteration.common.client.terminal.TerminalSounds;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;

/**
 * 0.1.10.22 (G7): the monitoring panel (SCADA) of the energy management terminal, a full-screen data panel in five tabs.
 * <ul>
 *   <li><b>Overview</b>: generation, consumption, storage and margin; trends of two minutes or two hours; the generation by dispatch class
 *       (must-run, fuel, storage) under the dispatch mode of the server; the demand and shortfall of critical loads; the
 *       engine time of this network's windows.</li>
 *   <li><b>Analysis</b> (0.1.11.474): where the energy comes from and where it goes, the line loss among it, and the limits,
 *       the risks and the advice of {@code GridAnalysis}; a click on a note marks its block in the world.</li>
 *   <li><b>Diagram</b>: a single-line diagram: one bus per sub-network (rows by cable rating), transformers, storage
 *       blocks and open breakers as links between buses, the breakers of each bus with their state.</li>
 *   <li><b>Devices</b>: every device with its flows; the load priority (critical / normal / deferrable) of loads and
 *       storage blocks is set here; generators show their dispatch class; remote on / off.</li>
 *   <li><b>Protection</b>: breakers and fuses (state, flow against the rating, thermal state, settings, reset) and the
 *       alarm log of this network.</li>
 * </ul>
 * It reads the same snapshot as the compact terminal screen (one per second) and swaps back to it without closing the
 * menu.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class GridScadaScreen extends AbstractContainerScreen<EnergyTerminalMenu> implements Pointer.Host {
    private static final String K = "gui.mio_icif.grid_panel.";
    private static final int[] CATEGORY_COLOUR = {DspUi.GREEN, DspUi.ORANGE, DspUi.CYAN, DspUi.VIOLET, 0xFFFFB347};
    private static final int ROW = 18, ANALYSIS = 4;
    /** The pages in the order of their buttons. */
    private static final int[] PAGES = {0, ANALYSIS, 1, 2, 3};

    private final Inventory inventory;
    private final ShellUi ui = new ShellUi();
    private final Map<String, ItemStack> icons = new HashMap<>();
    /** Draws a block as its item; the picture tool, which has no items, puts its own here. */
    interface Picture { void draw(GuiGraphics g, String block, int x, int y); }
    private Picture picture = (g, block, x, y) -> g.renderItem(icon(block), x, y);
    private boolean hours = Recall.number("grid.hours", 0) == 1;
    private int tab = Math.clamp(Recall.number("grid.page", 0), 0, ANALYSIS), filter = -1, deviceScroll, alarmScroll, breakerScroll;

    public GridScadaScreen(EnergyTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.inventory = inventory;
    }

    @Override
    protected void init() {
        super.init();
        imageWidth = width;
        imageHeight = height;
        leftPos = 0;
        topPos = 0;
    }

    // ------------------------------------------------------------------ input

    @Override
    public void removed() {
        super.removed();
        Recall.keep("grid.page", tab);
        Recall.keep("grid.hours", hours ? 1 : 0);
    }

    @Override
    public void onClose() {
        TerminalSounds.left();
        super.onClose();
    }

    @Override
    public void spots(Pointer.Spots out) {
        ui.spots(out.widgets(this));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        return ui.clicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (ui.scrolled(mx, my, sy)) return true;
        int step = (int) -Math.signum(sy);
        if (tab == 2) deviceScroll = Math.max(0, deviceScroll + step);
        if (tab == 3) {
            if (mx < width / 2.0) breakerScroll = Math.max(0, breakerScroll + step);
            else alarmScroll = Math.max(0, alarmScroll + step);
        }
        return true;
    }

    private void send(int kind, BlockPos pos, int value) {
        PacketDistributor.sendToServer(new GridPackets.TerminalAction(menu.containerId, kind, pos, value));
    }

    private ItemStack icon(String blockId) {
        return icons.computeIfAbsent(blockId, id -> {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            return rl == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.BLOCK.get(rl).asItem());
        });
    }

    private String name(String blockId) {
        ItemStack stack = icon(blockId);
        return stack.isEmpty() ? blockId : stack.getHoverName().getString();
    }

    private static String rate(double euPerTick) { return Quantity.compact(euPerTick) + " EU/t"; }

    // ------------------------------------------------------------------ render

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) { }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        ui.begin(g, 0, 0, mx, my);
        ui.shell(width, height);
        EnergyNetworkSnapshot s = menu.snapshot();
        header(s);
        switch (tab) {
            case 0 -> overview(g, s);
            case 1 -> diagram(g, s);
            case 2 -> devices(g, s);
            case ANALYSIS -> analysis(g, s);
            default -> protection(g, s);
        }
        ui.tooltip();
    }

    private void header(EnergyNetworkSnapshot s) {
        Component title = Component.translatable(K + "title"), compact = Component.translatable(K + "compact");
        Component scope = Component.translatable(s.global ? "gui.mio_icif.energy_terminal.scope.global" : "gui.mio_icif.energy_terminal.scope.local");
        int cw = font.width(compact) + 12, sw = font.width(scope) + 12, right = width - 18 - cw - sw, tabs = 0;
        for (int i : PAGES) tabs += font.width(Component.translatable(K + "tab." + i)) + 15;
        // 0.1.11.398: no room for everything with long labels: the title goes first (before, the tabs lay under the buttons)
        boolean titled = 20 + font.width(title) + tabs <= right;
        if (titled) ui.text(title, 8, 8, PanelStyle.TEXT);
        int x = titled ? 20 + font.width(title) : 8;
        // 0.1.11.455: still none (a long language on a narrow window): the longest tab names are cut, the whole name is their tooltip
        int most = Integer.MAX_VALUE;
        for (int over = x + tabs - right; over > 0 && most > 14; ) {
            most = most == Integer.MAX_VALUE ? 80 : most - 1;
            int used = 0;
            for (int i : PAGES) used += Math.min(most, font.width(Component.translatable(K + "tab." + i))) + 15;
            over = x + used - right;
        }
        for (int i : PAGES) {
            Component full = Component.translatable(K + "tab." + i), label = full;
            if (font.width(full) > most) {
                label = Component.literal(font.plainSubstrByWidth(full.getString(), most - font.width("…")).stripTrailing() + "…");
                ui.hover(x, 4, font.width(label) + 12, 14, full);
            }
            int w = font.width(label) + 12;
            final int t = i;
            ui.sound(mio_icif_sounds.UI_TAB).button(x, 4, w, 14, label, tab == i, true, () -> tab = t);
            x += w + 3;
        }
        ui.sound(mio_icif_sounds.UI_CLOSE).button(width - 8 - cw, 4, cw, 14, compact, false, true,
            () -> minecraft.setScreen(new EnergyTerminalScreen(menu, inventory, getTitle())));
        ui.sound(mio_icif_sounds.UI_TOGGLE).button(width - 12 - cw - sw, 4, sw, 14, scope, s.global, true, () -> {
            if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, s.global ? 0 : 1);
        });
    }

    // ------------------------------------------------------------------ overview

    private void tile(GuiGraphics g, int x, int y, int w, int h, String label, String value, String sub, float fraction, int colour) {
        ui.screen(x, y, w, h);
        ui.text(label, x + 5, y + 4, PanelStyle.DIM);
        ui.text(value, x + 5, y + 15, colour);
        if (sub != null) {   // a long one is drawn smaller before it is cut
            if (font.width(sub) <= w - 10) ui.text(sub, x + 5, y + 26, PanelStyle.DIM);
            else {
                ui.small(sub, x + 5, y + 27, w - 10, PanelStyle.DIM);
                ui.hover(x, y, w, h, sub);
            }
        }
        if (fraction >= 0) PanelCharts.bar(g, x + 5, y + h - 6, w - 10, 3, fraction, colour, false);
    }

    /**
     * 0.1.11.455: the state of the network in one sentence ({@link GridVerdict}); a click on one with a place marks it in the
     * world. At the right end: figures that are old, or cables that lead into chunks which are not loaded.
     */
    private void verdict(GuiGraphics g, EnergyNetworkSnapshot s, int y, int h) {
        var v = GridVerdict.of(s);
        var doubt = doubt(s, minecraft);
        int colour = doubt != null && doubt.old ? PanelStyle.DIM : v.bad() ? PanelStyle.BAD : v.kind() == GridVerdict.Kind.DRAINING ? PanelStyle.WARN : PanelStyle.GOOD;
        ui.screen(6, y, width - 12, h);
        g.fill(7, y + 1, 10, y + h - 1, colour);
        String side = doubt == null ? "" : doubt.text.getString();
        if (doubt != null) {
            ui.right(side, width - 11, y + 5, PanelStyle.WARN);
            ui.hover(width - 11 - font.width(side), y, font.width(side), h, doubt.more);
        }
        int room = width - 26 - (side.isEmpty() ? 0 : font.width(side) + 8);
        ui.line(sentence(v), 14, y + 5, room, colour);
        if (v.at() != null && v.kind() != GridVerdict.Kind.NOTHING) {
            ui.area(10, y, room, h, () -> locate(v.at()), null);
            ui.hover(10, y, room, h, Component.translatable(K + "locate", v.at().toShortString()));
        } else ui.hover(10, y, room, h, sentence(v));
    }

    /** Why the figures of a snapshot may not be the whole truth: {@code old}, or a part of the network is not counted or does not run. */
    record Doubt(boolean old, Component text, Component more) { }

    static @Nullable Doubt doubt(EnergyNetworkSnapshot s, @Nullable Minecraft client) {
        long age = client == null || client.level == null || s.gameTime == 0 ? 0 : client.level.getGameTime() - s.gameTime;
        if (age > 60) return new Doubt(true, Component.translatable(K + "old", Quantity.duration(age / 20.0)), Component.translatable(K + "old_tip"));
        if (s.edges > 0) return new Doubt(false, Component.translatable(K + "edges", s.edges), Component.translatable(K + "edges_tip"));
        if (s.truncated) return new Doubt(false, Component.translatable(K + "cut"), Component.translatable(K + "cut_tip"));
        return s.idleConductors > 0 ? new Doubt(false, Component.translatable(K + "idle", s.idleConductors), Component.translatable(K + "idle_tip")) : null;
    }

    /** The verdict in words. */
    static String sentence(GridVerdict v) {
        String eu = rate(v.amount());
        String text = switch (v.kind()) {
            case FAULT -> v.reason() == null || v.reason() == PowerDiagnosis.Reason.LINE_OPEN ? Component.translatable(K + "verdict.open").getString()
                : Component.translatable(K + "verdict.fault", v.devices(), PowerReasonText.reason(v.reason())).getString();
            case HELD -> v.reason() == PowerDiagnosis.Reason.TRANSFORMER_FULL || v.reason() == PowerDiagnosis.Reason.STORAGE_RATE
                ? Component.translatable(K + "verdict.between", eu, PowerReasonText.reason(v.reason())).getString() : Component.translatable(K + "verdict.held", eu, PowerReasonText.reason(v.reason())).getString();
            case CHARGING -> v.seconds() > 0 ? Component.translatable(K + "verdict.charging", eu, Quantity.duration(v.seconds())).getString()
                : Component.translatable(K + "verdict.steady", eu).getString();
            default -> Component.translatable(K + "verdict." + v.kind().name().toLowerCase(Locale.ROOT), eu).getString();
        };
        return v.seconds() >= 0 && (v.kind() == GridVerdict.Kind.SHORT || v.kind() == GridVerdict.Kind.DRAINING)
            ? text + " · " + Component.translatable(K + "verdict.lasts", Quantity.duration(v.seconds())).getString() : text;
    }

    /** Closes the panel and marks the block in the world. */
    private void locate(BlockPos at) {
        onClose();
        PlaceMarker.show(at);
        if (minecraft.player != null) minecraft.player.displayClientMessage(Component.translatable("gui.mio_icif.why.marked", at.getX(), at.getY(), at.getZ()), true);
    }

    /** The order in which this network's sources serve, and the reserve of the smart one: a click goes on, a right click back. */
    private int dispatch(EnergyNetworkSnapshot s, int x, int y, int w) {
        int now = s.dispatchChosen ? s.dispatchMode : -1;
        Component name = Component.translatable(K + "order." + Math.clamp(s.dispatchMode, 0, 3));
        String label = now < 0 ? Component.translatable(K + "order.server", name).getString() : name.getString();
        boolean smart = s.dispatchMode == 3;
        int rw = smart ? Math.min(w / 3, 62) : 0;
        ui.sound(mio_icif_sounds.UI_FILTER).choice(x, y, w - (smart ? rw + 3 : 0), 14, label, s.dispatchChosen, true,
            by -> order(Math.floorMod(now + 1 + by, 5) - 1, s.reserve));
        ui.hover(x, y, w - (smart ? rw + 3 : 0), 14, Component.translatable(K + "order." + Math.clamp(s.dispatchMode, 0, 3) + ".tip"));
        if (smart) {
            ui.sound(mio_icif_sounds.UI_FILTER).choice(x + w - rw, y, rw, 14, Component.translatable(K + "reserve", s.reserve).getString(), false, true,
                by -> order(3, Math.clamp(s.reserve + 5 * by, DispatchRule.MIN_RESERVE, DispatchRule.MAX_RESERVE)));
            ui.hover(x + w - rw, y, rw, 14, Component.translatable(K + "reserve_tip", s.reserve));
        }
        return y + 18;
    }

    private void order(int mode, int reserve) { send(GridPackets.SET_DISPATCH, menu.blockPos == null ? BlockPos.ZERO : menu.blockPos, mode + 1 | reserve << 8); }

    private void overview(GuiGraphics g, EnergyNetworkSnapshot s) {
        verdict(g, s, 26, 18);
        int top = 48, gap = 6, tw = (width - 12 - 3 * gap) / 4, th = 42;
        tile(g, 6, top, tw, th, Component.translatable(K + "generation").getString(), rate(s.generation),
            Component.translatable(K + "of_available", Quantity.compact(s.available), Quantity.compact(s.generationCapacity)).getString(), s.generationRatio(), CATEGORY_COLOUR[0]);
        ui.hover(6, top, tw, th, Component.translatable(K + "generation_tip", rate(s.generation), rate(s.available), rate(s.generationCapacity)));
        if (s.generationCapacity > 0) {   // the mark of what they could send now
            int mark = 11 + Math.round((tw - 10) * Math.clamp((float) (s.available / s.generationCapacity), 0F, 1F));
            g.fill(mark - 1, top + th - 8, mark, top + th - 2, PanelStyle.TEXT);
        }
        tile(g, 6 + tw + gap, top, tw, th, Component.translatable(K + "consumption").getString(), rate(s.consumption),
            Component.translatable(K + "of_demand", rate(s.demand)).getString(), s.demandRatio(), CATEGORY_COLOUR[1]);
        tile(g, 6 + 2 * (tw + gap), top, tw, th, Component.translatable(K + "storage").getString(),
            Quantity.finePercent(s.chargeFraction(), 1), stock(s),
            s.chargeFraction(), CATEGORY_COLOUR[2]);
        ui.hover(6 + 2 * (tw + gap), top, tw, th, Quantity.compact(s.stored) + " / " + Quantity.compact(s.capacity) + " EU");
        // 0.1.11.474: what is left for more machines; it was the sum of all flows, which is always close to zero
        double margin = s.margin();
        tile(g, 6 + 3 * (tw + gap), top, tw, th, Component.translatable(K + "margin").getString(), (margin >= 0.005 ? "+" : "") + rate(Math.abs(margin) < 0.005 ? 0 : margin),
            Component.translatable(K + "loss_flow", Quantity.compact(s.lost), Quantity.compact(s.storageIn), Quantity.compact(s.storageOut)).getString(), -1,
            margin >= 0 ? PanelStyle.GOOD : s.missing > 0 ? PanelStyle.BAD : PanelStyle.WARN);
        ui.hover(6 + 3 * (tw + gap), top, tw, th, Component.translatable(K + "margin_tip", rate(s.available), rate(s.consumption), rate(s.missing), rate(s.lost), Quantity.percent(s.lossShare())));
        // trends: the last two minutes, or the last two hours
        int cy = top + th + gap, ch = Math.max(60, height - cy - gap - 6 - subnetHeight(s)), cw = width * 3 / 5;
        ui.screen(6, cy, cw, ch);
        ui.line(Component.translatable(hours ? K + "trend_hours" : K + "trend").getString(), 10, cy + 4, cw - 12, PanelStyle.ACCENT);
        int points = hours ? s.hours.count : EnergyNetworkSnapshot.HISTORY, all = hours ? GridHistory.POINTS : EnergyNetworkSnapshot.HISTORY;
        float[] made = measured(hours ? s.hours.generation : s.genHistory, points), used = measured(hours ? s.hours.consumption : s.useHistory, points),
            full = measured(hours ? s.hours.charge : s.chargeHistory, points);
        float max = 1;
        for (int i = 0; i < points; i++) max = Math.max(max, Math.max(made[i], used[i]));
        int gx = 10, gy = cy + 16, gw = cw - 14 - font.width(Quantity.compact(max * 1.1F)), gh = ch - 22;
        if (points > 1) {   // minutes that nobody measured stay empty: a line at zero would say that there was no power
            int part = gw * points / all, px = gx + gw - part;
            DspUi.area(g, px, gy, part, gh, made, max * 1.1F, CATEGORY_COLOUR[0]);
            DspUi.area(g, px, gy, part, gh, used, max * 1.1F, CATEGORY_COLOUR[1]);
            DspUi.line(g, px, gy, part, gh, full, 1F, CATEGORY_COLOUR[2]);
        } else ui.line(Component.translatable(K + "trend_wait").getString(), gx, gy + gh / 2 - 4, gw, PanelStyle.DIM);
        ui.right(Quantity.compact(max * 1.1F), 6 + cw - 4, gy, PanelStyle.DIM);
        ui.right("0", 6 + cw - 4, gy + gh - 8, PanelStyle.DIM);
        ui.sound(mio_icif_sounds.UI_FILTER).area(6, cy, cw, ch, () -> hours = !hours, null);
        ui.hover(6, cy, cw, ch, Component.translatable(K + "trend_help"));
        // the order of the sources and what they give, critical loads, cost; what has no room is left out
        int rx = 12 + cw, rw = width - rx - 6, end = cy + ch;
        ui.screen(rx, cy, rw, ch);
        int y = dispatch(s, rx + 4, cy + 4, rw - 8);
        ui.line(Component.translatable(K + "merit").getString(), rx + 4, y, rw - 8, PanelStyle.ACCENT);
        y += 12;
        double supply = Math.max(1, s.generationMustRun + s.generationFuel + s.storageOut);
        double[] parts = {s.generationMustRun, s.generationFuel, s.storageOut};
        int[] colours = {DspUi.GREEN, DspUi.ORANGE, DspUi.CYAN};
        int bx = rx + 4, bw = rw - 8, at = bx;
        for (int i = 0; i < 3; i++) {
            int len = (int) Math.round(bw * parts[i] / supply);
            if (len > 0) g.fill(at, y, Math.min(bx + bw, at + len), y + 8, colours[i]);
            at += len;
        }
        g.renderOutline(bx - 1, y - 1, bw + 2, 10, PanelStyle.PANEL_LINE);
        y += 12;
        for (int i = 0; i < 3; i++) {
            if (y + 10 > end) break;
            g.fill(rx + 4, y + 1, rx + 10, y + 7, colours[i]);
            String gives = rate(parts[i]);
            ui.line(Component.translatable(K + "source." + i).getString(), rx + 14, y, rw - 24 - font.width(gives), PanelStyle.TEXT);
            ui.right(gives, rx + rw - 4, y, PanelStyle.DIM);
            y += 10;
        }
        y += 6;
        boolean costs = false;
        if (y + 30 <= end) {
            ui.line(Component.translatable(K + "critical").getString(), rx + 4, y, rw - 14 - font.width(rate(s.criticalDemand)), PanelStyle.ACCENT);
            ui.right(rate(s.criticalDemand), rx + rw - 4, y, PanelStyle.DIM);
            y += 12;
            boolean short_ = s.criticalShortfall > 0;
            ui.line((short_ ? Component.translatable(K + "critical_short", rate(s.criticalShortfall)) : Component.translatable(K + "critical_ok")).getString(),
                rx + 4, y, rw - 8, short_ ? PanelStyle.BAD : PanelStyle.GOOD);
            y += 16;
            if (y + 40 <= end) {
                costs = true;
                ui.text(Component.translatable(K + "cost"), rx + 4, y, PanelStyle.ACCENT);
                ui.right(Component.translatable(K + "cost_value", String.format(Locale.ROOT, "%.1f", s.costMicros)).getString(), rx + rw - 4, y, PanelStyle.DIM);
                y += 12;
                long[] spark = new long[EnergyNetworkSnapshot.HISTORY];
                for (int i = 0; i < spark.length; i++) spark[i] = Math.round(s.costHistory[i] * 10);
                PanelCharts.sparkline(g, rx + 4, y, rw - 8, Math.min(24, end - y - 4), spark);
                ui.hover(rx + 4, y, rw - 8, 24, Component.translatable(K + "cost_help"));
            }
        }
        subnets(s, cy + ch + gap, !costs);
    }

    private static float[] measured(float[] line, int points) { return points == line.length ? line : Arrays.copyOfRange(line, line.length - points, line.length); }

    private int subnetColumns() { return Math.max(1, (width - 20) / Math.max(140, (width - 20) / 4)); }

    /** The height of the list of sub-networks: as many rows as there are, at most five. */
    private int subnetHeight(EnergyNetworkSnapshot s) {
        int rows = (s.subnets.size() + subnetColumns() - 1) / subnetColumns();
        return 20 + 10 * Math.clamp(rows, 1, 5);
    }

    /** What is stored, and how long it lasts or takes at this flow. */
    private static String stock(EnergyNetworkSnapshot s) {
        double empty = GridVerdict.empty(s), flow = s.storageIn - s.storageOut;
        if (empty >= 0) return Component.translatable(K + "verdict.lasts", Quantity.duration(empty)).getString();
        if (flow > 0.01 && s.capacity > s.stored) return Component.translatable(K + "full_in", Quantity.duration((s.capacity - s.stored) / (flow * 20))).getString();
        return Quantity.compact(s.stored) + " / " + Quantity.compact(s.capacity) + " EU";
    }

    private void subnets(EnergyNetworkSnapshot s, int by, boolean cost) {
        int bh = height - by - 6;
        if (bh < 14) return;
        ui.screen(6, by, width - 12, bh);
        Component head = Component.translatable(K + "subnets", s.subnets.size(), s.conductors);
        ui.text(head, 10, by + 4, PanelStyle.ACCENT);
        if (cost) {
            String text = Component.translatable(K + "cost").getString() + " " + Component.translatable(K + "cost_value", String.format(Locale.ROOT, "%.1f", s.costMicros)).getString();
            if (20 + font.width(head) + font.width(text) < width - 12) {
                ui.right(text, width - 11, by + 4, PanelStyle.DIM);
                ui.hover(width - 11 - font.width(text), by + 3, font.width(text), 10, Component.translatable(K + "cost_help"));
            }
        }
        int col = 0, columns = subnetColumns(), colW = (width - 20) / columns;
        int sy = by + 16;
        for (int i = 0; i < s.subnets.size() && sy + 10 <= by + bh; i++) {
            var n = s.subnets.get(i);
            int sx = 10 + col * colW;
            String text = "#" + (i + 1) + " " + NetworkWalker.tierName(n.ratedPacket) + "  " + Quantity.compact(n.generation) + " → " + Quantity.compact(n.consumption) + " EU/t";
            ui.line(text, sx, sy, colW - 6, PanelStyle.TEXT);
            ui.hover(sx, sy, colW - 6, 10, Component.translatable(K + "subnet_tip", i + 1, n.conductors, n.devices, rate(n.lost),
                n.packetLimit > 0 ? Quantity.compact(n.packetLimit) + " EU" : "∞", Quantity.compact(n.measuredPacket) + " EU"));
            if (++col == columns) { col = 0; sy += 10; }
        }
    }

    // ------------------------------------------------------------------ analysis

    /** One line of a balance: what it is, what flows, and how many of them work. */
    private record Flow(String name, String block, double value, int count, int working, int colour) { }

    /** 0.1.11.474: where the energy comes from, where it goes, and what limits it. Both sums are the same but for what the transformers hold. */
    private void analysis(GuiGraphics g, EnergyNetworkSnapshot s) {
        int top = 28, h = height - 6 - top, gap = 6, w = (width - 12 - 2 * gap) / 3;
        var from = new ArrayList<Flow>();
        from.add(new Flow(Component.translatable(K + "from_storage").getString(), "", s.storageOut, 0, 0, CATEGORY_COLOUR[2]));
        flows(g, s, 6, top, w, h, "from", from, Category.GENERATOR, s.generation + s.storageOut);
        var to = new ArrayList<Flow>();
        to.add(new Flow(Component.translatable(K + "to_storage").getString(), "", s.storageIn, 0, 0, CATEGORY_COLOUR[2]));
        to.add(new Flow(Component.translatable(K + "to_loss").getString(), "", s.lost, 0, 0, PanelStyle.BAD));
        flows(g, s, 6 + w + gap, top, w, h, "to", to, Category.CONSUMER, s.consumption + s.storageIn + s.lost);
        notes(g, s, 6 + 2 * (w + gap), top, width - 12 - 2 * (w + gap), h);
    }

    private void flows(GuiGraphics g, EnergyNetworkSnapshot s, int x, int top, int w, int h, String side, List<Flow> rows, Category category, double total) {
        ui.screen(x, top, w, h);
        String sum = rate(total);
        ui.right(sum, x + w - 4, top + 4, PanelStyle.TEXT);
        ui.line(Component.translatable(K + side).getString(), x + 4, top + 4, w - 12 - font.width(sum), PanelStyle.ACCENT);
        rows.removeIf(row -> !(row.value() > 0.005));
        double rest = category == Category.GENERATOR ? s.generation : s.consumption;
        int kinds = s.groups.size();
        for (var group : s.groups) {
            if (group.category() != category) continue;
            rest -= group.flow();
            rows.add(new Flow(GridNoteText.name(group.blockId()).getString(), group.blockId(), group.flow(), group.count(), group.working(), CATEGORY_COLOUR[category.ordinal()]));
        }
        if (rest > Math.max(0.01, 0.001 * total)) rows.add(new Flow(Component.translatable(K + "rest").getString(), "", rest, 0, 0, PanelStyle.DIM));
        rows.sort((a, b) -> Double.compare(b.value(), a.value()));
        int y = top + 16;
        for (var row : rows) {
            if (y + 20 > top + h) break;
            if (!row.block().isEmpty()) picture.draw(g, row.block(), x + 3, y);
            else g.fill(x + 7, y + 4, x + 15, y + 12, row.colour());
            String value = Quantity.compact(row.value());   // the unit stands in the head of the column
            ui.right(value, x + w - 4, y + 2, PanelStyle.TEXT);
            ui.line((row.count() > 1 ? row.count() + "× " : "") + row.name(), x + 22, y + 2, w - 30 - font.width(value), row.value() > 0 ? PanelStyle.TEXT : PanelStyle.DIM);
            float share = total <= 0 ? 0 : (float) (row.value() / total);
            PanelCharts.bar(g, x + 22, y + 12, w - 26, 3, share, row.colour(), false);
            ui.hover(x, y, w, 20, row.count() > 0 ? Component.translatable(K + "flow_tip", row.name(), row.count(), row.working(), rate(row.value()), Quantity.percent(share))
                : Component.literal(row.name() + "  " + rate(row.value()) + "  " + Quantity.percent(share)));
            y += 20;
        }
        if (rows.isEmpty()) ui.line(Component.translatable(K + (kinds == 0 ? "no_devices" : "no_flow")).getString(), x + 4, y + 2, w - 8, PanelStyle.DIM);
    }

    private void notes(GuiGraphics g, EnergyNetworkSnapshot s, int x, int top, int w, int h) {
        ui.screen(x, top, w, h);
        ui.line(Component.translatable(K + "notes").getString(), x + 4, top + 4, w - 8, PanelStyle.ACCENT);
        int y = top + 17, end = top + h - 4;
        var verdict = GridVerdict.of(s);
        y = ui.lines(Component.literal(sentence(verdict)), x + 8, y, w - 12, 10, end, verdict.bad() ? PanelStyle.BAD : verdict.kind() == GridVerdict.Kind.DRAINING ? PanelStyle.WARN : PanelStyle.GOOD) + 5;
        for (var note : s.notes) {
            if (y + 20 > end) break;
            int from = y;
            y = ui.lines(GridNoteText.line(note), x + 8, y, w - 12, 10, end, GridNoteText.colour(note));
            if (y + 10 <= end) y = ui.lines(GridNoteText.fix(note), x + 8, y, w - 12, 10, end, PanelStyle.DIM);
            g.fill(x + 3, from, x + 5, y - 1, GridNoteText.colour(note));
            if (!note.at().equals(BlockPos.ZERO)) {
                ui.area(x + 1, from, w - 2, y - from, () -> locate(note.at()), null);
                ui.hover(x + 1, from, w - 2, y - from, Component.translatable(K + "locate", note.at().toShortString()));
            }
            y += 5;
        }
        if (s.unchecked > 0 && y + 10 <= end) ui.lines(Component.translatable(K + "unchecked", s.unchecked), x + 8, y, w - 12, 10, end, PanelStyle.DIM);
    }

    // ------------------------------------------------------------------ single-line diagram

    private void diagram(GuiGraphics g, EnergyNetworkSnapshot s) {
        int top = 28, bottom = height - 6;
        ui.screen(6, top, width - 12, bottom - top);
        int n = s.subnets.size();
        if (n == 0) {
            ui.text(Component.translatable(K + "no_network"), (width - font.width(Component.translatable(K + "no_network"))) / 2, height / 2, PanelStyle.DIM);
            return;
        }
        // rows by cable rating, highest first
        List<Long> ratings = new ArrayList<>();
        for (var sn : s.subnets) if (!ratings.contains(sn.ratedPacket)) ratings.add(sn.ratedPacket);
        ratings.sort((a, b) -> Long.compare(b, a));
        int rows = ratings.size();
        int[] rowCount = new int[rows], rowOf = new int[n], colOf = new int[n];
        for (int i = 0; i < n; i++) {
            int r = ratings.indexOf(s.subnets.get(i).ratedPacket);
            rowOf[i] = r;
            colOf[i] = rowCount[r]++;
        }
        int areaH = bottom - top - 20, rowH = Math.max(36, areaH / Math.max(1, rows));
        int[] bx = new int[n], by = new int[n], bw = new int[n];
        for (int i = 0; i < n; i++) {
            int r = rowOf[i], count = rowCount[r];
            int slot = (width - 40) / count;
            bw[i] = Math.max(30, slot - 24);
            bx[i] = 20 + colOf[i] * slot + (slot - bw[i]) / 2;
            by[i] = top + 30 + r * rowH;
        }
        // links: from the device's bus to the other bus, through a symbol
        for (var link : s.links) {
            if (link.device() < 0 || link.device() >= s.devices.size() || link.subnet() < 0 || link.subnet() >= n) continue;
            Device d = s.devices.get(link.device());
            int a = d.subnet(), b = link.subnet();
            if (a < 0 || a >= n) continue;
            int ax = bx[a] + bw[a] / 2, ay = by[a], bx2 = bx[b] + bw[b] / 2, by2 = by[b];
            int midY = (ay + by2) / 2;
            int colour = d.category() == Category.PROTECTION ? PanelStyle.BAD : CATEGORY_COLOUR[Math.min(4, d.category().ordinal())];
            PanelCharts.segment(g, ax, ay, ax, midY, colour);
            PanelCharts.segment(g, ax, midY, bx2, midY, colour);
            PanelCharts.segment(g, bx2, midY, bx2, by2, colour);
            int sx = (ax + bx2) / 2 - 5, sy = midY - 5;
            g.fill(sx, sy, sx + 10, sy + 10, DspUi.BG);
            g.renderOutline(sx, sy, 10, 10, colour);
            String glyph = switch (d.category()) { case TRANSFORMER -> "T"; case STORAGE -> "S"; case PROTECTION -> "X"; default -> "?"; };
            ui.text(glyph, sx + 3, sy + 1, colour);
            if (ui.over(sx, sy, 10, 10)) ui.hover(sx, sy, 10, 10, Component.literal(name(d.blockId()) + "  " + d.pos().toShortString()));
        }
        // buses
        for (int i = 0; i < n; i++) {
            var sn = s.subnets.get(i);
            double load = sn.generation + sn.storageOut <= 0 ? 0 : Math.min(1, sn.consumption / Math.max(1, sn.generation + sn.storageOut));
            int colour = sn.demand > 0 && sn.consumption < sn.demand * 0.95F ? PanelStyle.WARN : PanelStyle.ACCENT;
            g.fill(bx[i], by[i] - 1, bx[i] + bw[i], by[i] + 2, colour);
            String label = "#" + (i + 1) + " " + NetworkWalker.tierName(sn.ratedPacket);
            ui.line(label, bx[i], by[i] - 11, bw[i], PanelStyle.TEXT);
            String flow = rate(sn.generation) + " → " + rate(sn.consumption);
            ui.small(flow, bx[i], by[i] + 5, bw[i], PanelStyle.DIM);
            // breakers of the bus
            int k = 0;
            for (var d : s.devices) {
                if (d.subnet() != i || d.category() != Category.PROTECTION) continue;
                var breaker = breaker(s, d.pos());
                int c = breaker == null ? PanelStyle.DIM : breaker.state() == 0 ? PanelStyle.GOOD : breaker.state() == 1 ? PanelStyle.WARN : PanelStyle.BAD;
                int kx = bx[i] + 2 + k * 9;
                if (kx + 7 > bx[i] + bw[i]) break;
                g.fill(kx, by[i] + 13, kx + 7, by[i] + 20, c);
                if (ui.over(kx, by[i] + 13, 7, 7)) ui.hover(kx, by[i] + 13, 7, 7, Component.literal(name(d.blockId()) + " " + d.pos().toShortString()));
                k++;
            }
            ui.hover(bx[i], by[i] - 12, bw[i], 16, Component.translatable(K + "bus_tip", i + 1, sn.conductors, sn.devices,
                rate(sn.generation), rate(sn.consumption), rate(sn.demand), Quantity.percent(load)));
        }
        ui.line(Component.translatable(K + "legend").getString(), 10, top + 4, width - 20, PanelStyle.DIM);
    }

    private static EnergyNetworkSnapshot.Breaker breaker(EnergyNetworkSnapshot s, BlockPos pos) {
        for (var b : s.breakers) if (b.pos().equals(pos)) return b;
        return null;
    }

    // ------------------------------------------------------------------ devices

    private void devices(GuiGraphics g, EnergyNetworkSnapshot s) {
        int top = 28, bottom = height - 6;
        int x = 6;
        String[] keys = {"all", "generators", "consumers", "storage", "protection"};
        int[] ids = {-1, 0, 1, 2, 4};
        int fx = x;
        for (int i = 0; i < keys.length; i++) {
            Component label = Component.translatable(K + "filter." + keys[i]);
            int w = font.width(label) + 12;
            final int id = ids[i];
            ui.sound(mio_icif_sounds.UI_FILTER).button(fx, top, w, 14, label, filter == id, true, () -> { filter = id; deviceScroll = 0; });
            fx += w + 3;
        }
        int ty = top + 18;
        ui.screen(x, ty, width - 12, bottom - ty);
        List<Device> rows = new ArrayList<>();
        for (var d : s.devices) if (filter < 0 || d.category().ordinal() == filter) rows.add(d);
        rows.sort((a, b) -> Double.compare(Math.max(b.input(), b.output()), Math.max(a.input(), a.output())));
        int visible = (bottom - ty - 16) / ROW;
        deviceScroll = Math.min(deviceScroll, Math.max(0, rows.size() - visible));
        int cName = x + 24, cPrio = width * 45 / 100, cFlow = width * 58 / 100, cRated = width * 72 / 100, cVolt = width * 82 / 100;
        ui.line(Component.translatable(K + "col.device").getString(), cName, ty + 4, cPrio - cName - 4, PanelStyle.DIM);
        ui.line(Component.translatable(K + "col.priority").getString(), cPrio, ty + 4, cFlow - cPrio - 4, PanelStyle.DIM);
        ui.line(Component.translatable(K + "col.flow").getString(), cFlow, ty + 4, cRated - cFlow - 4, PanelStyle.DIM);
        ui.line(Component.translatable(K + "col.rated").getString(), cRated, ty + 4, cVolt - cRated - 4, PanelStyle.DIM);
        ui.text(Component.translatable(K + "col.voltage"), cVolt, ty + 4, PanelStyle.DIM);
        for (int i = 0; i < visible && i + deviceScroll < rows.size(); i++) {
            Device d = rows.get(i + deviceScroll);
            int y = ty + 16 + i * ROW;
            ui.stripe(i, x + 1, y, width - 14, ROW);
            g.fill(x + 1, y, x + 3, y + ROW, CATEGORY_COLOUR[Math.min(4, d.category().ordinal())]);
            g.renderItem(icon(d.blockId()), x + 5, y + 1);
            ui.line(name(d.blockId()), cName, y + 5, cPrio - cName - 6, d.disabled() ? PanelStyle.DIM : PanelStyle.TEXT);
            ui.area(cName, y, cPrio - cName - 6, ROW, () -> locate(d.pos()), null);   // 0.1.11.455: a click shows where it stands
            ui.hover(cName, y, cPrio - cName, ROW, Component.literal(name(d.blockId()) + "\n").append(Component.translatable(K + "locate", d.pos().toShortString())));
            if (d.priority() >= 0) {
                int colour = d.priority() == 0 ? PanelStyle.BAD : d.priority() == 2 ? PanelStyle.DIM : PanelStyle.TEXT;
                Component label = Component.translatable(K + "priority." + d.priority());
                ui.sound(null).choice(cPrio, y + 2, cFlow - cPrio - 8, 14, label.getString(), false, true,
                    by -> send(GridPackets.SET_PRIORITY, d.pos(), Math.floorMod(d.priority() + by, 3)));
                if (d.priority() == 0) g.renderOutline(cPrio, y + 2, cFlow - cPrio - 8, 14, colour);
            } else if (d.dispatch() >= 0) {
                ui.text(Component.translatable(K + "class." + d.dispatch()), cPrio + 2, y + 5,
                    d.dispatch() == 1 ? DspUi.ORANGE : DspUi.GREEN);
            }
            String flow = d.category() == Category.GENERATOR ? rate(d.output())
                : d.category() == Category.STORAGE ? "+" + Quantity.compact(d.input()) + " / -" + Quantity.compact(d.output()) : rate(d.input());
            if (d.category() == Category.PROTECTION) {
                var b = breaker(s, d.pos());
                flow = b == null ? "-" : rate(b.flow());
            }
            ui.text(flow, cFlow, y + 5, PanelStyle.TEXT);
            ui.text(d.category() == Category.STORAGE && d.capacity() > 0
                ? Quantity.percent(d.stored(), d.capacity()) : rate(d.rated()), cRated, y + 5, PanelStyle.DIM);
            ui.text(d.voltage() > 0 ? Quantity.compact(d.voltage()) + " EU/p " + NetworkWalker.tierName(d.voltage()) : "-", cVolt, y + 5, PanelStyle.DIM);
            if (d.switchable()) {
                ui.sound(null).button(width - 52, y + 2, 40, 14, Component.translatable(d.disabled() ? K + "off" : K + "on"), !d.disabled(), true,
                    () -> PacketDistributor.sendToServer(new EnergyTerminalTogglePacket(menu.containerId, d.pos())));
            }
        }
        // 0.1.11.474: of a large network the devices that say most are listed; how many there are is said beside them
        String more = s.deviceCount > s.devices.size() ? Component.translatable(K + "of_all", s.deviceCount).getString() : "";
        if (rows.size() > visible || !more.isEmpty()) ui.right((deviceScroll + 1) + "-" + Math.min(rows.size(), deviceScroll + visible) + " / " + rows.size() + more,
            width - 10, ty + 4, PanelStyle.DIM);
    }

    // ------------------------------------------------------------------ protection and alarms

    private void protection(GuiGraphics g, EnergyNetworkSnapshot s) {
        int top = 28, bottom = height - 6, half = (width - 18) / 2;
        ui.screen(6, top, half, bottom - top);
        ui.text(Component.translatable(K + "breakers", s.breakers.size()), 10, top + 4, PanelStyle.ACCENT);
        int rowH = 30, visible = (bottom - top - 18) / rowH;
        breakerScroll = Math.min(breakerScroll, Math.max(0, s.breakers.size() - visible));
        for (int i = 0; i < visible && i + breakerScroll < s.breakers.size(); i++) {
            var b = s.breakers.get(i + breakerScroll);
            int y = top + 16 + i * rowH;
            ui.stripe(i, 7, y, half - 2, rowH);
            String state = Component.translatable("gui.mio_icif.protection.state." + new String[] {"closed", "tripped", "locked_out", "blown"}[Math.min(3, b.state())]).getString();
            int colour = b.state() == 0 ? PanelStyle.GOOD : b.state() == 1 ? PanelStyle.WARN : PanelStyle.BAD;
            String kind = Component.translatable(b.kind() == 1 ? "block.mio_icif.wiring.block_eu_fuse_cable" : "block.mio_icif.wiring.block_eu_breaker_cable").getString();
            ui.line(kind + "  " + b.pos().toShortString(), 10, y + 2, half - 90, PanelStyle.TEXT);
            ui.right(state, 6 + half - 6, y + 2, colour);
            float ratio = b.ratedFlow() <= 0 ? 0 : (float) (b.flow() / b.ratedFlow());
            int barW = half - 16;
            PanelCharts.bar(g, 10, y + 13, barW, 4, Math.min(1F, ratio / 2F), ratio > 1 ? PanelStyle.BAD : PanelStyle.GOOD, false);
            g.fill(10 + barW / 2, y + 12, 11 + barW / 2, y + 18, PanelStyle.TEXT);   // the rated flow mark (scale 0..2x)
            if (b.heat() > 0) PanelCharts.bar(g, 10, y + 18, barW, 1, b.heat(), PanelStyle.WARN, false);
            String settings = Component.translatable(K + "settings", rate(b.flow()),
                b.ratedFlow() > 0 ? rate(b.ratedFlow()) : Component.translatable("gui.mio_icif.protection.not_set").getString(),
                b.ratedVoltage() > 0 ? Quantity.compact(b.ratedVoltage()) + " EU" : "-", String.format(Locale.ROOT, "%.2f", b.delay() / 20.0)).getString();
            ui.small(settings, 10, y + 21, half - 70, PanelStyle.DIM);
            if (b.kind() == 0 && b.state() != 0) {
                ui.sound(null).button(6 + half - 54, y + 15, 48, 13, Component.translatable("gui.mio_icif.protection.reset"), false, true,
                    () -> send(GridPackets.RESET_PROTECTION, b.pos(), 0));
            }
            ui.hover(10, y, half - 70, rowH, Component.translatable(K + "breaker_tip", b.trips(), Component.translatable(
                "gui.mio_icif.protection.cause." + new String[] {"none", "overload", "short_circuit", "overvoltage"}[Math.min(3, b.cause())]),
                b.reclose() ? Component.translatable("gui.mio_icif.protection.reclose_on") : Component.translatable("gui.mio_icif.protection.reclose_off")));
        }
        if (s.breakers.isEmpty()) ui.line(Component.translatable(K + "no_breakers").getString(), 10, top + 18, half - 10, PanelStyle.DIM);
        int x = 12 + half;
        ui.screen(x, top, half, bottom - top);
        ui.text(Component.translatable(K + "alarms", s.alarms.size()), x + 4, top + 4, PanelStyle.ACCENT);
        int lineH = 20, lines = (bottom - top - 18) / lineH;
        alarmScroll = Math.min(alarmScroll, Math.max(0, s.alarms.size() - lines));
        String[] types = {"trip", "reclose", "lockout", "reset", "fuse", "melt", "insulation", "explosion", "shortfall",
            "loader_grace", "loader_stopped", "loader_restored"};   // 0.1.11.37
        for (int i = 0; i < lines && i + alarmScroll < s.alarms.size(); i++) {
            var a = s.alarms.get(i + alarmScroll);
            int y = top + 16 + i * lineH;
            String type = types[Math.min(types.length - 1, a.type())];
            int colour = switch (type) { case "reclose", "reset", "loader_restored" -> PanelStyle.GOOD; case "trip", "fuse", "shortfall", "loader_grace" -> PanelStyle.WARN; default -> PanelStyle.BAD; };
            long ago = Math.max(0, s.gameTime - a.time()) / 20;
            ui.line(Component.translatable(K + "alarm." + type).getString(), x + 4, y, half - 70, colour);
            ui.right(Component.translatable(K + "ago", Quantity.duration(ago)).getString(), x + half - 4, y, PanelStyle.DIM);
            String detail = a.pos().toShortString();
            if (type.equals("trip") || type.equals("lockout") || type.equals("fuse"))
                detail += " · " + Component.translatable("gui.mio_icif.protection.cause." + new String[] {"none", "overload", "short_circuit", "overvoltage"}[Math.min(3, a.detail())]).getString()
                    + (a.value() > 0 ? " · " + (a.detail() == 3 ? Quantity.compact(a.value()) + " EU" : rate(a.value())) : "");
            else if (type.equals("melt") || type.equals("insulation")) detail += " · " + Component.translatable(K + "count", a.detail()).getString();
            else if (type.equals("shortfall")) {
                // 0.1.11.277: the reason, when the alarm carries one
                var reasons = PowerDiagnosis.Reason.values();
                if (a.detail() > 0 && a.detail() < reasons.length)
                    detail += " · " + PowerReasonText.headline(
                        new PowerDiagnosis.Result(reasons[a.detail()], 0, 0, a.pos(), 0, 0, 0, 0, 0, List.of())).getString();
                detail += " · " + rate(a.value());
            }
            else if (type.equals("explosion") && a.value() > 0) detail += " · " + Quantity.compact(a.value()) + " EU";
            ui.small(detail, x + 4, y + 10, half - 8, PanelStyle.DIM);
        }
        if (s.alarms.isEmpty()) ui.text(Component.translatable(K + "no_alarms"), x + 4, top + 18, PanelStyle.DIM);
    }
}
