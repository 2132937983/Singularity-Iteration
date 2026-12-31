package com.miophas.singularity_iteration.common.client.screen;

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
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.common.client.energy.PowerReasonText;
import com.miophas.singularity_iteration.common.client.terminal.TerminalSounds;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;

/**
 * 0.1.10.22 (G7): the monitoring panel (SCADA) of the energy management terminal, a full-screen data panel in four tabs.
 * <ul>
 *   <li><b>Overview</b>: generation, consumption, storage and balance; 112 s trends; the generation by dispatch class
 *       (must-run, fuel, storage) under the dispatch mode of the server; the demand and shortfall of critical loads; the
 *       engine time of this network's windows.</li>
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
    private static final int ROW = 18;

    private final Inventory inventory;
    private final ShellUi ui = new ShellUi();
    private final Map<String, ItemStack> icons = new HashMap<>();
    private int tab = Recall.number("grid.page", 0), filter = -1, deviceScroll, alarmScroll, breakerScroll;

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
            default -> protection(g, s);
        }
        ui.tooltip();
    }

    private void header(EnergyNetworkSnapshot s) {
        Component title = Component.translatable(K + "title"), compact = Component.translatable(K + "compact");
        Component scope = Component.translatable(s.global ? "gui.mio_icif.energy_terminal.scope.global" : "gui.mio_icif.energy_terminal.scope.local");
        int cw = font.width(compact) + 12, sw = font.width(scope) + 12, right = width - 18 - cw - sw, tabs = 0;
        for (int i = 0; i < 4; i++) tabs += font.width(Component.translatable(K + "tab." + i)) + 15;
        // 0.1.11.398: no room for everything with long labels: the title goes first (before, the tabs lay under the buttons)
        boolean titled = 20 + font.width(title) + tabs <= right;
        if (titled) ui.text(title, 8, 8, PanelStyle.TEXT);
        int x = titled ? 20 + font.width(title) : 8;
        for (int i = 0; i < 4; i++) {
            Component label = Component.translatable(K + "tab." + i);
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
        String mode = Component.translatable(K + "dispatch." + Math.max(0, Math.min(2, s.dispatchMode))).getString();
        if (x + font.width(mode) <= right) ui.right(mode, right, 8, PanelStyle.DIM);
        else ui.hover(width - 12 - cw - sw, 4, sw, 14, mode);
    }

    // ------------------------------------------------------------------ overview

    private void tile(GuiGraphics g, int x, int y, int w, int h, String label, String value, String sub, float fraction, int colour) {
        ui.screen(x, y, w, h);
        ui.text(label, x + 5, y + 4, PanelStyle.DIM);
        ui.text(value, x + 5, y + 15, colour);
        if (sub != null) ui.line(sub, x + 5, y + 26, w - 10, PanelStyle.DIM);
        if (fraction >= 0) PanelCharts.bar(g, x + 5, y + h - 6, w - 10, 3, fraction, colour, false);
    }

    private void overview(GuiGraphics g, EnergyNetworkSnapshot s) {
        int top = 28, gap = 6, tw = (width - 12 - 3 * gap) / 4, th = 42;
        tile(g, 6, top, tw, th, Component.translatable(K + "generation").getString(), rate(s.generation),
            Component.translatable(K + "of_capacity", rate(s.generationCapacity)).getString(), s.generationRatio(), CATEGORY_COLOUR[0]);
        tile(g, 6 + tw + gap, top, tw, th, Component.translatable(K + "consumption").getString(), rate(s.consumption),
            Component.translatable(K + "of_demand", rate(s.demand)).getString(), s.demandRatio(), CATEGORY_COLOUR[1]);
        tile(g, 6 + 2 * (tw + gap), top, tw, th, Component.translatable(K + "storage").getString(),
            Quantity.finePercent(s.chargeFraction(), 1), Quantity.compact(s.stored) + " / " + Quantity.compact(s.capacity) + " EU",
            s.chargeFraction(), CATEGORY_COLOUR[2]);
        float net = s.generation + s.storageOut - s.consumption - s.storageIn;
        tile(g, 6 + 3 * (tw + gap), top, tw, th, Component.translatable(K + "balance").getString(), (net >= 0 ? "+" : "") + rate(net),
            Component.translatable(K + "storage_flow", rate(s.storageIn), rate(s.storageOut)).getString(), -1, net >= 0 ? PanelStyle.GOOD : PanelStyle.BAD);
        // trends
        int cy = top + th + gap, ch = Math.max(60, height - cy - 70), cw = width * 3 / 5;
        ui.screen(6, cy, cw, ch);
        ui.text(Component.translatable(K + "trend"), 10, cy + 4, PanelStyle.ACCENT);
        float max = 1;
        for (int i = 0; i < EnergyNetworkSnapshot.HISTORY; i++) max = Math.max(max, Math.max(s.genHistory[i], s.useHistory[i]));
        int gx = 10, gy = cy + 16, gw = cw - 50, gh = ch - 22;
        DspUi.area(g, gx, gy, gw, gh, s.genHistory, max * 1.1F, CATEGORY_COLOUR[0]);
        DspUi.area(g, gx, gy, gw, gh, s.useHistory, max * 1.1F, CATEGORY_COLOUR[1]);
        DspUi.line(g, gx, gy, gw, gh, s.chargeHistory, 1F, CATEGORY_COLOUR[2]);
        ui.right(Quantity.compact(max * 1.1F), 6 + cw - 4, gy, PanelStyle.DIM);
        ui.right("0", 6 + cw - 4, gy + gh - 8, PanelStyle.DIM);
        ui.hover(gx, gy, gw, gh, Component.translatable(K + "trend_help"));
        // dispatch stack, critical loads, cost
        int rx = 12 + cw, rw = width - rx - 6;
        ui.screen(rx, cy, rw, ch);
        int y = cy + 4;
        ui.text(Component.translatable(K + "merit"), rx + 4, y, PanelStyle.ACCENT);
        y += 12;
        float supply = Math.max(1F, s.generationMustRun + s.generationFuel + s.storageOut);
        float[] parts = {s.generationMustRun, s.generationFuel, s.storageOut};
        int[] colours = {DspUi.GREEN, DspUi.ORANGE, DspUi.CYAN};
        int bx = rx + 4, bw = rw - 8, at = bx;
        for (int i = 0; i < 3; i++) {
            int len = Math.round(bw * parts[i] / supply);
            if (len > 0) g.fill(at, y, Math.min(bx + bw, at + len), y + 8, colours[i]);
            at += len;
        }
        g.renderOutline(bx - 1, y - 1, bw + 2, 10, PanelStyle.PANEL_LINE);
        y += 12;
        for (int i = 0; i < 3; i++) {
            g.fill(rx + 4, y + 1, rx + 10, y + 7, colours[i]);
            ui.text(Component.translatable(K + "source." + i), rx + 14, y, PanelStyle.TEXT);
            ui.right(rate(parts[i]), rx + rw - 4, y, PanelStyle.DIM);
            y += 10;
        }
        y += 6;
        ui.text(Component.translatable(K + "critical"), rx + 4, y, PanelStyle.ACCENT);
        y += 12;
        boolean short_ = s.criticalShortfall > 0;
        ui.text(Component.translatable(K + "critical_demand", rate(s.criticalDemand)), rx + 4, y, PanelStyle.TEXT);
        y += 10;
        ui.text(short_ ? Component.translatable(K + "critical_short", rate(s.criticalShortfall)) : Component.translatable(K + "critical_ok"),
            rx + 4, y, short_ ? PanelStyle.BAD : PanelStyle.GOOD);
        y += 16;
        ui.text(Component.translatable(K + "cost"), rx + 4, y, PanelStyle.ACCENT);
        y += 12;
        ui.text(Component.translatable(K + "cost_value", String.format(Locale.ROOT, "%.1f", s.costMicros)), rx + 4, y, PanelStyle.TEXT);
        y += 11;
        if (y + 16 < cy + ch) {
            long[] spark = new long[EnergyNetworkSnapshot.HISTORY];
            for (int i = 0; i < spark.length; i++) spark[i] = Math.round(s.costHistory[i] * 10);
            PanelCharts.sparkline(g, rx + 4, y, rw - 8, Math.min(24, cy + ch - y - 4), spark);
            ui.hover(rx + 4, y, rw - 8, 24, Component.translatable(K + "cost_help"));
        }
        // sub-networks or largest consumers below
        int by = cy + ch + gap, bh = height - by - 6;
        ui.screen(6, by, width - 12, bh);
        ui.text(Component.translatable(K + "subnets", s.subnets.size(), s.conductors), 10, by + 4, PanelStyle.ACCENT);
        int col = 0, colW = Math.max(140, (width - 20) / 4);
        int sy = by + 16;
        for (int i = 0; i < s.subnets.size() && sy + 10 <= by + bh; i++) {
            var n = s.subnets.get(i);
            int sx = 10 + col * colW;
            String text = "#" + (i + 1) + " " + rate(n.generation) + " / " + rate(n.consumption) + "  " + NetworkWalker.tierName(n.ratedPacket);
            ui.line(text, sx, sy, colW - 6, PanelStyle.TEXT);
            if (++col * colW + colW > width - 12) { col = 0; sy += 10; }
        }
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
            ui.hover(sx, sy, 10, 10, Component.literal(name(d.blockId()) + "  " + d.pos().toShortString()));
        }
        // buses
        for (int i = 0; i < n; i++) {
            var sn = s.subnets.get(i);
            float load = sn.generation + sn.storageOut <= 0 ? 0 : Math.min(1F, sn.consumption / Math.max(1F, sn.generation + sn.storageOut));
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
                ui.hover(kx, by[i] + 13, 7, 7, Component.literal(name(d.blockId()) + " " + d.pos().toShortString()));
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
        rows.sort((a, b) -> Float.compare(Math.max(b.input(), b.output()), Math.max(a.input(), a.output())));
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
            ui.hover(cName, y, cPrio - cName, ROW, Component.literal(name(d.blockId()) + "  " + d.pos().toShortString()));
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
        if (rows.size() > visible) ui.right((deviceScroll + 1) + "-" + Math.min(rows.size(), deviceScroll + visible) + " / " + rows.size(),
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
            float ratio = b.ratedFlow() <= 0 ? 0 : b.flow() / b.ratedFlow();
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
