package com.miophas.singularity_iteration.common.client.screen;

import net.minecraft.client.input.MouseButtonEvent;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc.State;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.ScannerElcMenu;
import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.UuFormat;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Kind;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Row;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail.Target;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The Pattern Scanner's screen. 0.1.11.260: the calm layout, 176 x 240. The window shows what a copy of the item costs as
 * soon as it lies in the slot, and what that price is made of, one level at a time: a click on an input opens it. What the
 * scan itself takes stands below the window.
 */
public class mio_icif_gui_scanner_elc extends mio_icif_screen<ScannerElcMenu> {
    private static final String K = "gui.siteration.scanner.";
    // 0.1.11.264: the machine above (y 15-57): the copper clamp of the block round the item, the data screen, the crystal; the
    // price below it across the whole width
    private static final int WIN_X = 7, WIN_Y = 59, WIN_W = 162, WIN_H = 77, WIN_FILL = 0xFFB9B9B9;
    private static final int TEXT_X = WIN_X + 4, TEXT_W = WIN_W - 8, LINE = 10, ITEM_ROW = 17, COST_ROW = 10, BACK = 11;
    private static final int STATE_Y = 138, BOLT_X = 160, BOLT_Y = 4, SCREEN_X = 62, SCREEN_Y = 19, SHARE_H = 6;
    /** The colours of the inputs in the share bar and beside their rows; EU and the fixed cost have their own. */
    private static final int[] SHARES = {0xFF3F76E4, 0xFFC47840, 0xFF4FA36A, 0xFFB0508F, 0xFF6A6FD0, 0xFF9A8C3A};
    private static final int SHARE_EU = 0xFFF2C14E, SHARE_FEE = 0xFF50575D;
    private static final int BUTTON_W = 38, BUTTON_H = 14, SAVE_X = 91, DISCARD_X = 131, BUTTON_Y = 136;
    private static final int INK = 0x2A2E33, DIM = 0x50575D, GOOD = 0x1F5A3D, WARN = 0x744A00, BAD = 0xA02418;

    private SiButton save, discard;
    private int scroll, shownSerial = -1;

    public mio_icif_gui_scanner_elc(ScannerElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = ScannerElcMenu.GUI_WIDTH;
        this.imageHeight = ScannerElcMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    @Override
    protected void init() {
        super.init();
        save = addRenderableWidget(new SiButton(leftPos + SAVE_X, topPos + BUTTON_Y, BUTTON_W, BUTTON_H, Component.translatable(K + "save"), b -> press(1)));
        discard = addRenderableWidget(new SiButton(leftPos + DISCARD_X, topPos + BUTTON_Y, BUTTON_W, BUTTON_H, Component.translatable(K + "discard"), b -> press(0)));
        save.setTooltip(Tooltip.create(Component.translatable(K + "save.hint")));
        discard.setTooltip(Tooltip.create(Component.translatable(K + "discard.hint")));
        updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    private void updateButtons() {
        save.visible = menu.isScanComplete();
        discard.visible = menu.isScanComplete() || state() == State.FAILED && menu.getProgress() >= menu.getMaxProgress() && menu.getMaxProgress() > 0;
    }

    private State state() {
        State[] all = State.values();
        return all[Math.clamp(menu.getState(), 0, all.length - 1)];
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.x == ScannerElcMenu.BATTERY_X && slot.y == ScannerElcMenu.BATTERY_Y) return SlotSilhouettes.forType(SlotType.BATTERY);
        if (slot.x == ScannerElcMenu.MEMORY_X && slot.y == ScannerElcMenu.MEMORY_Y) return SlotSilhouettes.forType(SlotType.MEMORY);
        return slot.x == ScannerElcMenu.SCANNER_X && slot.y == ScannerElcMenu.SCANNER_Y ? ItemStack.EMPTY : super.slotGhost(slot);
    }

    @Override
    protected void extractMachineBackground(GuiGraphicsExtractor g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        machine(g, x, y, UuMachineArt.time(partialTick));
        for (Slot slot : menu.slots) if (slot.x >= 0) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.getEnergy() / (double) Math.max(1, menu.getMaxEnergy()));
        screen(g, x, y, UuMachineArt.time(partialTick));
        VanillaFrame.inset(g, x + WIN_X, y + WIN_Y, WIN_W, WIN_H, WIN_FILL);
        if (menu.serial() != shownSerial) { shownSerial = menu.serial(); scroll = 0; }
        ScannerDetail d = menu.detail();
        if (d == null) text(g, Component.translatable(K + "empty"), y + WIN_Y + 6, DIM);
        else detail(g, d, mouseX, mouseY);
        status(g, x, y);
    }

    // ---- the window

    /** The lines about the price, below the name. */
    private record Line(Component left, Component right, int ink) {}

    private List<Line> head(ScannerDetail d) {
        List<Line> lines = new ArrayList<>();
        Component none = Component.empty();
        if (!d.kind().priced()) {
            boolean forbidden = d.kind().ordinal() >= Kind.DENIED.ordinal();
            lines.add(new Line(Component.translatable(K + (forbidden ? "cannot_copy" : "no_price")), none, BAD));
            return lines;
        }
        Component price = Component.translatable(K + "mb", UuFormat.mb(d.price()));
        int ink = d.calculated() > 0 || d.kind() == Kind.SAVED ? WARN : GOOD;
        if (menu.depth() == 0) {
            lines.add(new Line(Component.translatable(K + "copy_price"), price, ink));
            lines.add(new Line(Component.translatable(K + "copy_eu", UuFormat.eu(d.copyEu())), MinerReadout.time((int) Math.min(Integer.MAX_VALUE, UuCopyCost.seconds(d.price()))), DIM));
        } else {
            lines.add(new Line(Component.translatable(K + (d.target().isFluid() ? "fluid_price" : "unit_price")), price, ink));
            if (!d.target().isFluid())
                lines.add(new Line(Component.translatable(K + (d.copyable() ? "copyable" : "input_only")), none, d.copyable() ? DIM : WARN));
        }
        if (d.calculated() > 0) lines.add(new Line(Component.translatable(K + "now", UuFormat.mb(d.calculated())), none, WARN));
        if (d.kind() == Kind.MINIMUM && d.recipeCost() > 0) {
            lines.add(new Line(Component.translatable(K + "recipe_cost", UuFormat.mb(d.recipeCost())), none, WARN));
            lines.add(new Line(Component.translatable(K + "minimum", UuFormat.mb(d.price())), none, WARN));
        }
        return lines;
    }

    /** Where the rows begin, relative to the panel. */
    private int listY(ScannerDetail d) { return WIN_Y + 4 + (1 + notes(d).size()) * LINE + (d.kind().priced() ? LINE : 0) + (shares(d) ? SHARE_H + 2 : 0) + 3; }

    private int listH(ScannerDetail d) { return WIN_Y + WIN_H - 1 - listY(d); }

    private static boolean hasList(ScannerDetail d) { return !d.rows().isEmpty(); }

    /** The rows below the inputs. */
    private static ScannerDetail costsFor, notesFor;
    private static List<Line> costsMemo;
    private static List<Component> notesMemo;

    /** 0.1.11.299: made once a detail (several times a frame before). */
    private static List<Line> costs(ScannerDetail d) {
        if (d != costsFor) { costsFor = d; costsMemo = makeCosts(d); }
        return costsMemo;
    }

    private static List<Component> notes(ScannerDetail d) {
        if (d != notesFor) { notesFor = d; notesMemo = makeNotes(d); }
        return notesMemo;
    }

    private static List<Line> makeCosts(ScannerDetail d) {
        List<Line> out = new ArrayList<>();
        if (!d.kind().priced()) return out;
        if (d.eu() > 0) out.add(new Line(Component.translatable(K + "eu", UuFormat.eu(d.eu())), Component.literal(UuFormat.mb(d.euCost())), INK));
        out.add(new Line(Component.translatable(K + "fee"), Component.literal(UuFormat.mb(d.fee())), INK));
        if (d.outputs() > 1) {
            out.add(new Line(Component.translatable(K + "total"), Component.literal(UuFormat.mb(d.total())), INK));
            out.add(new Line(Component.translatable(K + "each", d.outputs()), Component.literal(UuFormat.mb(d.total() / d.outputs())), GOOD));
        }
        return out;
    }

    private static int contentH(ScannerDetail d) { return 1 + d.rows().size() * ITEM_ROW + costs(d).size() * COST_ROW; }

    /** 0.1.11.299: texts split into lines, kept until the detail or the language changes (they were split each frame). */
    private final java.util.Map<Component, List<FormattedCharSequence>> split = new java.util.HashMap<>();
    private Object splitFor, splitLanguage;

    private List<FormattedCharSequence> lines(Component c) {
        Object language = net.minecraft.locale.Language.getInstance();
        if (splitFor != menu.detail() || splitLanguage != language || split.size() > 64) {
            splitFor = menu.detail();
            splitLanguage = language;
            split.clear();
        }
        return split.computeIfAbsent(c, k -> font.split(k, TEXT_W));
    }

    private void text(GuiGraphicsExtractor g, Component c, int y, int ink) {
        for (FormattedCharSequence line : lines(c)) {
            if (y + 8 > topPos + WIN_Y + WIN_H - 1) return;
            g.text(font, line, leftPos + TEXT_X, y, GuiInk.text(ink), false);
            y += LINE;
        }
    }

    /** The lines below the first two: a saved price that differs, a minimum above the recipes. */
    private static List<Component> makeNotes(ScannerDetail d) {
        List<Component> out = new ArrayList<>();
        if (!d.kind().priced()) return out;
        if (d.calculated() > 0) out.add(Component.translatable(K + "now", UuFormat.mb(d.calculated())));
        if (d.kind() == Kind.MINIMUM && d.recipeCost() > 0)
            out.add(Component.translatable(K + "recipe_cost", UuFormat.mb(d.recipeCost())).append("  ").append(Component.translatable(K + "minimum", UuFormat.mb(d.price()))));
        return out;
    }

    private static boolean shares(ScannerDetail d) { return d.kind().priced() && !d.rows().isEmpty(); }

    /**
     * 0.1.11.264: the first line names the item and its price, the second what a copy takes (or, below the item, whether it can be
     * copied) and how it is made; then a bar of what the price is made of, in the colours its rows have beside them.
     */
    private void detail(GuiGraphicsExtractor g, ScannerDetail d, int mouseX, int mouseY) {
        int x = leftPos + TEXT_X, y = topPos + WIN_Y + 4, nameX = x;
        if (menu.depth() > 0) {
            boolean over = overBack(mouseX, mouseY);
            int bx = x - 2, by = y - 2;
            g.fill(bx, by, bx + BACK, by + BACK, VanillaFrame.SHADOW);
            g.fill(bx, by, bx + BACK - 1, by + BACK - 1, VanillaFrame.LIGHT);
            g.fill(bx + 1, by + 1, bx + BACK - 1, by + BACK - 1, over ? 0xFFD8D8E8 : VanillaFrame.PANEL);
            for (int i = 0; i < 4; i++) {
                g.fill(bx + 3 + i, by + 5 - i, bx + 4 + i, by + 6 - i, 0xFF404040);
                g.fill(bx + 3 + i, by + 5 + i, bx + 4 + i, by + 6 + i, 0xFF404040);
            }
            nameX += BACK + 2;
        }
        boolean priced = d.kind().priced(), forbidden = d.kind().ordinal() >= Kind.DENIED.ordinal();
        Component price = priced ? Component.translatable(K + "mb", UuFormat.mb(d.price()))
            : Component.translatable(K + (forbidden ? "cannot_copy" : "no_price"));
        int pw = Math.min(70, font.width(price)), priceInk = !priced ? BAD : d.calculated() > 0 || d.kind() == Kind.SAVED ? WARN : GOOD;
        drawFitted(g, font, d.target().name(), nameX, y, x + TEXT_W - pw - 4 - nameX, INK, false);
        drawFittedRight(g, font, price, x + TEXT_W, y, 70, priceInk, false);
        y += LINE;
        if (!priced) {
            text(g, why(d), y + 1, DIM);
            return;
        }
        Component left = menu.depth() == 0
            ? Component.translatable(K + "copy_eu", UuFormat.eu(d.copyEu())).append("  ").append(MinerReadout.time((int) Math.min(Integer.MAX_VALUE, UuCopyCost.seconds(d.price()))))
            : Component.translatable(K + (d.target().isFluid() ? "fluid_price" : d.copyable() ? "copyable" : "input_only"));
        Component maker = !hasList(d) ? Component.empty() : d.kind() == Kind.MISSING ? Component.translatable(K + "missing")
            : d.outputs() > 1 ? Component.translatable(K + "by_many", d.maker(), d.outputs()) : d.maker();
        int mw = Math.min(TEXT_W / 2, font.width(maker));
        drawFitted(g, font, left, x, y, TEXT_W - mw - 6, menu.depth() > 0 && !d.copyable() ? WARN : DIM, false);
        if (mw > 0) drawFittedRight(g, font, maker, x + TEXT_W, y, TEXT_W / 2, DIM, false);
        y += LINE;
        for (Component note : notes(d)) {
            drawFitted(g, font, note, x, y, TEXT_W, WARN, false);
            y += LINE;
        }
        if (!hasList(d)) {
            text(g, why(d), y + 1, DIM);
            return;
        }
        if (shares(d)) shareBar(g, d, x - 2, y, TEXT_W + 4);
        list(g, d, mouseX, mouseY);
    }

    /** What the price is made of, side by side: the inputs in the order of their rows, then EU, then the fixed cost. */
    private void shareBar(GuiGraphicsExtractor g, ScannerDetail d, int x, int y, int w) {
        double sum = d.total();
        g.fill(x, y, x + w, y + SHARE_H, VanillaFrame.SLOT_DARK);
        if (!(sum > 0)) return;
        List<double[]> parts = new ArrayList<>();
        for (int i = 0; i < d.rows().size(); i++) parts.add(new double[]{d.rows().get(i).cost(), SHARES[i % SHARES.length]});
        if (d.euCost() > 0) parts.add(new double[]{d.euCost(), SHARE_EU});
        parts.add(new double[]{d.fee(), SHARE_FEE});
        int at = x + 1, end = x + w - 1;
        for (int i = 0; i < parts.size() && at < end; i++) {
            int part = i == parts.size() - 1 ? end - at : (int) Math.min(end - at, Math.max(1, Math.round((w - 2) * parts.get(i)[0] / sum)));
            int colour = (int) parts.get(i)[1];
            g.fill(at, y + 1, at + part, y + SHARE_H - 1, colour);
            g.fill(at, y + 1, at + part, y + 2, 0x66FFFFFF);
            at += part;
        }
    }

    /**
     * 0.1.11.264: the machine. The copper clamp of the block holds the item and its beam runs over it while it scans; the data
     * goes into the screen in the middle, where the item appears cell by cell; the crystal on the right grows its facets.
     */
    private void machine(GuiGraphicsExtractor g, int x, int y, double time) {
        boolean run = state() == State.SCANNING, done = menu.isScanComplete();
        int lift = run ? (int) Math.round(Math.sin(time * 4)) : 0;
        for (int[] leg : new int[][]{{14, 15, 4, 6}, {38, 15, 4, 6}, {16, 51, 4, 6}, {36, 51, 4, 6}, {8, 33, 5, 6}, {43, 33, 5, 6}})
            g.fill(x + leg[0], y + leg[1], x + leg[0] + leg[2], y + leg[1] + leg[3], UuMachineArt.COPPER_DARK);
        g.fill(x + 12, y + 19, x + 44, y + 52, UuMachineArt.COPPER);
        g.fill(x + 12, y + 19, x + 44, y + 20, UuMachineArt.COPPER_LIGHT);
        g.fill(x + 43, y + 20, x + 44, y + 52, UuMachineArt.COPPER_DARK);
        g.fill(x + 12, y + 51, x + 44, y + 52, UuMachineArt.COPPER_DARK);
        g.fill(x + 15, y + 22, x + 41, y + 49, 0xFFB4B4B4);
        g.fill(x + 15, y + 22, x + 41, y + 23, 0xFFDFDFDF);
        ScannerDetail d = menu.detail();
        UuMachineArt.lamp(g, x + 21, y + 44, 0xFF50E080, run || done);
        UuMachineArt.lamp(g, x + 31, y + 44, 0xFFF04030, state() == State.FAILED || state() == State.TRANSFER_ERROR || d != null && !d.kind().priced());
        UuMachineArt.pipe(g, x + 48, x + SCREEN_X - 2, y + 36, 0xFF2A2E32, UuMachineArt.COPPER, run, time);
        UuMachineArt.pipe(g, x + SCREEN_X + 42, x + 116, y + 36, 0xFF2A2E32, UuMachineArt.CYAN, run, time);
        MachineArt.iron(g, x + SCREEN_X - 2, y + SCREEN_Y - 2, 44, 39);
        VanillaFrame.inset(g, x + SCREEN_X, y + SCREEN_Y, 40, 35, UuMachineArt.GLASS);
        // the facets of the crystal and its holder
        double share = done ? 1 : menu.getMaxProgress() > 0 ? menu.getProgress() / (double) menu.getMaxProgress() : 0;
        int[][] facets = {{115, 20}, {135, 20}, {115, 48}, {135, 48}};
        for (int i = 0; i < 4; i++) {
            boolean lit = share > i / 4.0;
            int colour = lit ? (i % 2 == 1 ? UuMachineArt.CRYSTAL_LIGHT : UuMachineArt.CRYSTAL) : 0xFF8D93A0, fx = x + facets[i][0], fy = y + facets[i][1];
            g.fill(fx, fy, fx + 4, fy + 4, colour);
            g.fill(fx + (i % 2 == 1 ? -2 : 4), fy + 1, fx + (i % 2 == 1 ? 0 : 6), fy + 3, colour);
        }
        MachineArt.steel(g, x + 116, y + 24, 22, 24);
        MachineArt.cable(g, x + 138, y + 36, x + 146, y + 36);
        this.lift = lift;
    }

    private int lift;

    /** The data screen and the beam, over the slots (the item in the slot is drawn later, the beam goes over it there). */
    private void screen(GuiGraphicsExtractor g, int x, int y, double time) {
        boolean run = state() == State.SCANNING, done = menu.isScanComplete();
        ScannerDetail d = menu.detail();
        ItemStack item = d == null || d.target().isFluid() ? ItemStack.EMPTY : d.target().item();
        double share = done ? 1 : run && menu.getMaxProgress() > 0 ? menu.getProgress() / (double) menu.getMaxProgress() : 0;
        int sx = x + SCREEN_X + 4, sy = y + SCREEN_Y + 2;
        if (!item.isEmpty()) UuMachineArt.item(g, item, sx, sy, 2, 0);
        g.pose().pushMatrix();
        g.nextStratum();
        int lit = (int) Math.floor(64 * share), flick = (int) Math.floor(time * 8);
        for (int j = 0; j < 8; j++) for (int i = 0; i < 8; i++) {
            int cx = sx + i * 4, cy = sy + j * 4;
            g.fill(cx + 3, cy, cx + 4, cy + 4, UuMachineArt.GLASS);
            g.fill(cx, cy + 3, cx + 3, cy + 4, UuMachineArt.GLASS);
            if (j * 8 + i >= lit || item.isEmpty())
                g.fill(cx, cy, cx + 3, cy + 3, run && UuMachineArt.noise(i + flick, j) > 0.93 ? 0xFF5D727A : item.isEmpty() ? 0xFF2D363D : 0xC82D363D);
        }
        if (done) g.fill(x + 119, y + 28, x + 135, y + 44, ((int) (0x50 + 0x28 * Math.sin(time * 3)) << 24) | 0xEFE6FF);
        if (run) {
            int beam = y + ScannerElcMenu.SCANNER_Y + (int) Math.round(Math.abs((time * 0.7 % 2) - 1) * 15);
            int left = x + ScannerElcMenu.SCANNER_X;
            g.fill(left, beam - 2, left + 16, beam + 3, 0x4DE6AC6F);
            g.fill(left - 3, beam, left + 19, beam + 1, 0xFFFFF3C8);
            g.fill(left - 4 + lift, beam - 1, left - 1 + lift, beam + 2, UuMachineArt.COPPER_DARK);
            g.fill(left + 17 - lift, beam - 1, left + 20 - lift, beam + 2, UuMachineArt.COPPER_DARK);
        }
        g.pose().popMatrix();
    }

    /** Why there is nothing to open. */
    private static Component why(ScannerDetail d) {
        return Component.translatable(K + "why." + d.kind().name().toLowerCase(Locale.ROOT), d.maker());
    }

    private void list(GuiGraphicsExtractor g, ScannerDetail d, int mouseX, int mouseY) {
        int x = leftPos + WIN_X + 1, top = topPos + listY(d), w = WIN_W - 2, h = listH(d), all = contentH(d);
        g.fill(x, top - 1, x + w, top, 0xFF7B7B7B);
        scroll = Math.clamp(scroll, 0, Math.max(0, all - h));
        boolean bar = all > h;
        int right = x + w - (bar ? 5 : 2), hovered = rowAt(mouseX, mouseY), y = top + 1 - scroll;
        g.enableScissor(x, top, x + w, top + h);
        for (int i = 0; i < d.rows().size(); i++, y += ITEM_ROW) {
            if (y + ITEM_ROW <= top || y >= top + h) continue;
            Row row = d.rows().get(i);
            if (i == hovered) g.fill(x, y, right + 1, y + ITEM_ROW, 0xFFDDE2EC);
            if (shares(d)) g.fill(x, y + 1, x + 2, y + ITEM_ROW - 1, SHARES[i % SHARES.length]);
            icon(g, row.target(), x + 3, y);
            // the arrow
            for (int k = 0; k < 3; k++) {
                g.fill(right - 4 + k, y + 5 + k, right - 3 + k, y + 6 + k, 0xFF50575D);
                g.fill(right - 4 + k, y + 9 - k, right - 3 + k, y + 10 - k, 0xFF50575D);
            }
            String cost = row.cost() > 0 || d.kind() != Kind.MISSING ? UuFormat.mb(row.cost()) : "";
            int cw = font.width(cost);
            g.text(font, cost, right - 7 - cw, y + 4, GuiInk.text(INK), false);
            drawFitted(g, font, row.target().name(), x + 22, y + 4, right - 11 - cw - x - 22, INK, false);
            if (row.count() > 1) {
                g.pose().pushMatrix();
                g.nextStratum();   // above the item
                String n = String.valueOf(row.count());
                g.text(font, n, x + 20 - font.width(n), y + 9, 0xFFFFFFFF, true);
                g.pose().popMatrix();
            }
        }
        for (Line line : costs(d)) {
            int rw = font.width(line.right());
            drawFitted(g, font, line.left(), x + 3, y + 1, right - 11 - rw - x - 3, line.ink(), false);
            g.text(font, line.right(), right - 7 - rw, y + 1, GuiInk.text(line.ink()), false);
            y += COST_ROW;
        }
        g.disableScissor();
        if (bar) {
            int thumb = Math.max(8, h * h / all), at = (h - thumb) * scroll / Math.max(1, all - h);
            g.fill(x + w - 3, top, x + w, top + h, 0xFF9A9A9A);
            g.fill(x + w - 3, top + at, x + w, top + at + thumb, 0xFF555555);
        }
    }

    private static void icon(GuiGraphicsExtractor g, Target target, int x, int y) {
        if (target.isFluid()) VanillaFrame.fluid(g, x, y, 16, 16, target.fluid());
        else g.fakeItem(target.item(), x, y);
    }

    private boolean overBack(double mouseX, double mouseY) {
        double rx = mouseX - leftPos - TEXT_X + 2, ry = mouseY - topPos - WIN_Y - 2;
        return menu.depth() > 0 && rx >= 0 && rx < BACK && ry >= 0 && ry < BACK;
    }

    private boolean overList(double mouseX, double mouseY) {
        ScannerDetail d = menu.detail();
        if (d == null || !hasList(d)) return false;
        double rx = mouseX - leftPos - WIN_X - 1, ry = mouseY - topPos - listY(d);
        return rx >= 0 && rx < WIN_W - 2 && ry >= 0 && ry < listH(d);
    }

    /** The input under the mouse, or -1. */
    private int rowAt(double mouseX, double mouseY) {
        if (!overList(mouseX, mouseY)) return -1;
        ScannerDetail d = menu.detail();
        int i = Math.floorDiv((int) Math.floor(mouseY - topPos - listY(d)) - 1 + scroll, ITEM_ROW);
        return i >= 0 && i < d.rows().size() ? i : -1;
    }

    // ---- below the window

    /** The key of the state: an item that cannot be scanned says so whatever the machine does. */
    private String stateKey() {
        State state = state();
        ScannerDetail d = menu.detail();
        if (state == State.FAILED && d != null && !d.kind().priced()) return "not_scannable";
        return state.name().toLowerCase(Locale.ROOT);
    }

    private int stateInk() {
        return switch (state()) {
            case SCANNING, COMPLETED -> GOOD;
            case IDLE, NO_STORAGE -> DIM;
            case NO_ENERGY, ALREADY_RECORDED -> WARN;
            case FAILED, TRANSFER_ERROR -> BAD;
        };
    }

    private void status(GuiGraphicsExtractor g, int x, int y) {
        int ticks = Math.max(1, menu.getMaxProgress()), left = Math.max(0, ticks - menu.getProgress());
        boolean buttons = save.visible || discard.visible;
        Component state = Component.translatable(K + "state." + stateKey(), menu.getProgress() * 100 / ticks);
        Component time = MinerReadout.time((left + 19) / 20);
        boolean timed = !buttons && (state() == State.SCANNING || state() == State.NO_ENERGY);
        int room = buttons ? (save.visible ? SAVE_X : DISCARD_X) - 12 : 160 - (timed ? font.width(time) + 6 : 0);
        drawFitted(g, font, state, x + 8, y + STATE_Y, room, stateInk(), false);
        if (timed) g.text(font, time, x + 168 - font.width(time), y + STATE_Y, GuiInk.text(DIM), false);
        if (!buttons) drawFitted(g, font, Component.translatable(K + "scan_cost", UuFormat.eu(mio_icif_scanner_elc.TOTAL_ENERGY_COST),
            mio_icif_scanner_elc.DEFAULT_SCAN_TIME / 20), x + 8, y + STATE_Y + 11, 160, DIM, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseEvent, boolean doubleClick) {
        double mouseX = mouseEvent.x();
        double mouseY = mouseEvent.y();
        int button = mouseEvent.button();
        if (button == 0) {
            int row = rowAt(mouseX, mouseY);
            if (row >= 0 || overBack(mouseX, mouseY)) {
                press(row >= 0 ? menu.rowButton(row) : ScannerElcMenu.BACK_BUTTON);
                playClick();
                return true;
            }
        }
        return super.mouseClicked(mouseEvent, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (overList(mouseX, mouseY)) {
            ScannerDetail d = menu.detail();
            scroll = Math.clamp(scroll - (int) Math.round(scrollY * ITEM_ROW), 0, Math.max(0, contentH(d) - listH(d)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && hoveredSlot.hasItem() || !menu.getCarried().isEmpty()) return;
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        ScannerDetail d = menu.detail();
        List<FormattedCharSequence> tip = new ArrayList<>();
        int row = rowAt(mouseX, mouseY);
        if (hoveredSlot != null) {
            if (hoveredSlot.x == ScannerElcMenu.SCANNER_X && hoveredSlot.y == ScannerElcMenu.SCANNER_Y) add(tip, "slot.item");
            else if (hoveredSlot.x == ScannerElcMenu.MEMORY_X && hoveredSlot.y == ScannerElcMenu.MEMORY_Y) add(tip, "slot.memory");
        } else if (row >= 0) {
            rowTip(tip, d, d.rows().get(row));
        } else if (overBack(mouseX, mouseY)) {
            add(tip, "back");
        } else if (rx >= BOLT_X - 1 && rx < BOLT_X + 10 && ry >= BOLT_Y - 1 && ry < BOLT_Y + 14) {
            tip.add(Component.translatable("gui.siteration.pump.tip.energy", menu.getEnergy(), menu.getMaxEnergy()).getVisualOrderText());
        } else if (rx >= 8 && rx < 168 && ry >= STATE_Y && ry < STATE_Y + 20 && !overButton(mouseX, mouseY)) {
            add(tip, "state." + stateKey() + ".hint");
            tip.addAll(font.split(Component.translatable(K + "scan.hint").withStyle(ChatFormatting.GRAY), 200));
        } else if (d != null && rx > WIN_X && rx < WIN_X + WIN_W && ry > WIN_Y && ry < WIN_Y + WIN_H) {
            tip.addAll(font.split(d.target().name(), 200));
            for (Line line : head(d)) tip.addAll(font.split(line.left().copy().append(line.right().getString().isEmpty() ? "" : " · ").append(line.right())
                .withStyle(ChatFormatting.GRAY), 200));
            for (FormattedCharSequence line : font.split(why(d).copy().withStyle(ChatFormatting.GRAY), 200)) tip.add(line);
            if (d.calculated() > 0) tip.addAll(font.split(Component.translatable(K + "now.hint", UuFormat.mb(d.price())).withStyle(ChatFormatting.GOLD), 200));
            if (menu.depth() == 0 && d.kind().priced()) tip.addAll(font.split(Component.translatable(K + "copy.hint").withStyle(ChatFormatting.GRAY), 200));
        }
        if (!tip.isEmpty()) g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
    }

    private boolean overButton(double mouseX, double mouseY) {
        return save.visible && save.isMouseOver(mouseX, mouseY) || discard.visible && discard.isMouseOver(mouseX, mouseY);
    }

    private void add(List<FormattedCharSequence> tip, String key) { tip.addAll(font.split(Component.translatable(K + key), 200)); }

    private void rowTip(List<FormattedCharSequence> tip, ScannerDetail d, Row row) {
        tip.addAll(font.split(row.target().name(), 200));
        if (row.target().isFluid())
            tip.add(Component.translatable(K + "amount", String.format(Locale.ROOT, "%,d", row.count() * 1000)).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (d.kind().priced()) tip.add(Component.translatable(K + "row", row.count(), UuFormat.mb(row.cost() / row.count()), UuFormat.mb(row.cost()))
            .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (row.returns()) tip.addAll(font.split(Component.translatable(K + "returns").withStyle(ChatFormatting.GRAY), 200));
        tip.addAll(font.split(Component.translatable(K + "open").withStyle(ChatFormatting.DARK_GRAY), 200));
    }
}
