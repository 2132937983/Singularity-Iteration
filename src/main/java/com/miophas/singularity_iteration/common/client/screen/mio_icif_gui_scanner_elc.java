package com.miophas.singularity_iteration.common.client.screen;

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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The Pattern Scanner's screen. 0.1.11.260: the calm layout, 176 x 240. The window shows what a copy of the item costs as
 * soon as it lies in the slot, and what that price is made of, one level at a time: a click on an input opens it. What the
 * scan itself takes stands below the window.
 */
@OnlyIn(Dist.CLIENT)
public class mio_icif_gui_scanner_elc extends mio_icif_screen<ScannerElcMenu> {
    private static final String K = "gui.mio_icif.scanner.";
    private static final int WIN_X = 30, WIN_Y = 18, WIN_W = 139, WIN_H = 116, WIN_FILL = 0xFFB9B9B9;
    private static final int TEXT_X = WIN_X + 4, TEXT_W = WIN_W - 8, LINE = 10, ITEM_ROW = 17, COST_ROW = 10, BACK = 11;
    private static final int BAR_X = 13, BAR_Y = 42, BAR_W = 6, BAR_H = 40, STATE_Y = 137, BOLT_X = 160, BOLT_Y = 4;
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
        if (slot.x != ScannerElcMenu.MACHINE_X) return super.slotGhost(slot);
        return slot.y == ScannerElcMenu.BATTERY_Y ? SlotSilhouettes.forType(SlotType.BATTERY)
            : slot.y == ScannerElcMenu.MEMORY_Y ? SlotSilhouettes.forType(SlotType.MEMORY) : ItemStack.EMPTY;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x >= 0) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.getEnergy() / (double) Math.max(1, menu.getMaxEnergy()));
        VanillaFrame.inset(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H, VanillaFrame.SLOT);
        int done = menu.getProgressPixels(BAR_H - 2);
        if (done > 0) g.fill(x + BAR_X + 1, y + BAR_Y + 1, x + BAR_X + BAR_W - 1, y + BAR_Y + 1 + done, 0xFF2F6E4F);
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
    private int listY(ScannerDetail d) { return WIN_Y + 15 + (head(d).size() + 1) * LINE + 2; }

    private int listH(ScannerDetail d) { return WIN_Y + WIN_H - 1 - listY(d); }

    private static boolean hasList(ScannerDetail d) { return !d.rows().isEmpty(); }

    /** The rows below the inputs. */
    private static List<Line> costs(ScannerDetail d) {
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

    private void text(GuiGraphics g, Component c, int y, int ink) {
        for (FormattedCharSequence line : font.split(c, TEXT_W)) {
            if (y + 8 > topPos + WIN_Y + WIN_H - 1) return;
            g.drawString(font, line, leftPos + TEXT_X, y, ink, false);
            y += LINE;
        }
    }

    private void detail(GuiGraphics g, ScannerDetail d, int mouseX, int mouseY) {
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
        drawFitted(g, font, d.target().name(), nameX, y, x + TEXT_W - nameX, INK, false);
        y += LINE + 1;
        for (Line line : head(d)) {
            int rw = font.width(line.right());
            drawFitted(g, font, line.left(), x, y, TEXT_W - (rw > 0 ? rw + 4 : 0), line.ink() == GOOD ? DIM : line.ink(), false);
            if (rw > 0) g.drawString(font, line.right(), x + TEXT_W - rw, y, line.ink(), false);
            y += LINE;
        }
        if (!hasList(d)) {
            text(g, why(d), y + 2, DIM);
            return;
        }
        Component by = d.kind() == Kind.MISSING ? Component.translatable(K + "missing")
            : d.outputs() > 1 ? Component.translatable(K + "by_many", d.maker(), d.outputs()) : d.maker();
        drawFitted(g, font, by, x, y, TEXT_W, d.kind() == Kind.MISSING ? BAD : DIM, false);
        list(g, d, mouseX, mouseY);
    }

    /** Why there is nothing to open. */
    private static Component why(ScannerDetail d) {
        return Component.translatable(K + "why." + d.kind().name().toLowerCase(Locale.ROOT), d.maker());
    }

    private void list(GuiGraphics g, ScannerDetail d, int mouseX, int mouseY) {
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
            icon(g, row.target(), x + 1, y);
            // the arrow
            for (int k = 0; k < 3; k++) {
                g.fill(right - 4 + k, y + 5 + k, right - 3 + k, y + 6 + k, 0xFF50575D);
                g.fill(right - 4 + k, y + 9 - k, right - 3 + k, y + 10 - k, 0xFF50575D);
            }
            String cost = row.cost() > 0 || d.kind() != Kind.MISSING ? UuFormat.mb(row.cost()) : "";
            int cw = font.width(cost);
            g.drawString(font, cost, right - 7 - cw, y + 4, INK, false);
            drawFitted(g, font, row.target().name(), x + 20, y + 4, right - 11 - cw - x - 20, INK, false);
            if (row.count() > 1) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);   // above the item
                String n = String.valueOf(row.count());
                g.drawString(font, n, x + 18 - font.width(n), y + 9, 0xFFFFFF, true);
                g.pose().popPose();
            }
        }
        for (Line line : costs(d)) {
            int rw = font.width(line.right());
            drawFitted(g, font, line.left(), x + 3, y + 1, right - 11 - rw - x - 3, line.ink(), false);
            g.drawString(font, line.right(), right - 7 - rw, y + 1, line.ink(), false);
            y += COST_ROW;
        }
        g.disableScissor();
        if (bar) {
            int thumb = Math.max(8, h * h / all), at = (h - thumb) * scroll / Math.max(1, all - h);
            g.fill(x + w - 3, top, x + w, top + h, 0xFF9A9A9A);
            g.fill(x + w - 3, top + at, x + w, top + at + thumb, 0xFF555555);
        }
    }

    private static void icon(GuiGraphics g, Target target, int x, int y) {
        if (target.isFluid()) VanillaFrame.fluid(g, x, y, 16, 16, target.fluid());
        else g.renderFakeItem(target.item(), x, y);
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
        if (state == State.FAILED && (menu.getPriceSource() == mio_icif_scanner_elc.SOURCE_EXCLUDED || menu.getPriceSource() == mio_icif_scanner_elc.SOURCE_NONE)
            && (d == null || !d.kind().priced())) return "not_scannable";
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

    private void status(GuiGraphics g, int x, int y) {
        int ticks = Math.max(1, menu.getMaxProgress()), left = Math.max(0, ticks - menu.getProgress());
        boolean buttons = save.visible || discard.visible;
        Component state = Component.translatable(K + "state." + stateKey(), menu.getProgress() * 100 / ticks);
        Component time = MinerReadout.time((left + 19) / 20);
        boolean timed = !buttons && (state() == State.SCANNING || state() == State.NO_ENERGY);
        int room = buttons ? (save.visible ? SAVE_X : DISCARD_X) - 12 : 160 - (timed ? font.width(time) + 6 : 0);
        drawFitted(g, font, state, x + 8, y + STATE_Y, room, stateInk(), false);
        if (timed) g.drawString(font, time, x + 168 - font.width(time), y + STATE_Y, DIM, false);
        if (!buttons) drawFitted(g, font, Component.translatable(K + "scan_cost", UuFormat.eu(mio_icif_scanner_elc.TOTAL_ENERGY_COST),
            mio_icif_scanner_elc.DEFAULT_SCAN_TIME / 20), x + 8, y + STATE_Y + 11, 160, DIM, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int row = rowAt(mouseX, mouseY);
            if (row >= 0 || overBack(mouseX, mouseY)) {
                press(row >= 0 ? menu.rowButton(row) : ScannerElcMenu.BACK_BUTTON);
                playClick();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && hoveredSlot.hasItem() || !menu.getCarried().isEmpty()) return;
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        ScannerDetail d = menu.detail();
        List<FormattedCharSequence> tip = new ArrayList<>();
        int row = rowAt(mouseX, mouseY);
        if (hoveredSlot != null) {
            if (hoveredSlot.x == ScannerElcMenu.MACHINE_X && hoveredSlot.y == ScannerElcMenu.SCANNER_Y) add(tip, "slot.item");
            else if (hoveredSlot.x == ScannerElcMenu.MACHINE_X && hoveredSlot.y == ScannerElcMenu.MEMORY_Y) add(tip, "slot.memory");
        } else if (row >= 0) {
            rowTip(tip, d, d.rows().get(row));
        } else if (overBack(mouseX, mouseY)) {
            add(tip, "back");
        } else if (rx >= BOLT_X - 1 && rx < BOLT_X + 10 && ry >= BOLT_Y - 1 && ry < BOLT_Y + 14) {
            tip.add(Component.translatable("gui.mio_icif.pump.tip.energy", menu.getEnergy(), menu.getMaxEnergy()).getVisualOrderText());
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
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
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
