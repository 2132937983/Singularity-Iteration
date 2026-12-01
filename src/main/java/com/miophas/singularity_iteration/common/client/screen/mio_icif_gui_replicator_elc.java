package com.miophas.singularity_iteration.common.client.screen;

import static com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc.*;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.producer.ReplicatorElcMenu;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets.Action;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets.Pattern;
import com.miophas.singularity_iteration.common.network.ReplicatorPackets.Row;
import com.miophas.singularity_iteration.common.processing.NetworkCopies;
import com.miophas.singularity_iteration.common.processing.ReplicationQueue;
import com.miophas.singularity_iteration.common.processing.UuCopyCost;
import com.miophas.singularity_iteration.common.processing.UuFormat;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Replicator's screen. 0.1.11.262: the calm layout, 176 x 240. Above the current copy with its progress, below it the
 * queue and what all of it needs. Add shows the patterns in the place of both.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_replicator_elc extends mio_icif_screen<ReplicatorElcMenu> {
    private static final String K = "gui.mio_icif.replicator.", S = "gui.mio_icif.scanner.";
    private static final int WIN_X = 30, WIN_W = 139, TOP_Y = 18, TOP_H = 33, LIST_Y = 53, LIST_H = 53, WIN_FILL = 0xFFB9B9B9;
    private static final int ROW = 17, VISIBLE = 3, BAR_Y = 108, BAR_H = 13, TOTAL_Y = 124, BOLT_X = 160, BOLT_Y = 4;
    private static final int TANK_X = 10, TANK_Y = 39, TANK_W = 14, TANK_H = 48;
    private static final int GRID_X = WIN_X + 3, GRID_Y = TOP_Y + 15, COLS = 7, GRID_ROWS = 2, PITCH = 18, BACK = 11;
    private static final int INK = 0x2A2E33, DIM = 0x50575D, GOOD = 0x1F5A3D, WARN = 0x744A00, BAD = 0xA02418, AE = 0x4F3486, PRIORITY_Y = 87;
    private static final String[] STATUS_KEYS = {"stopped", "replicating", "ready", "paused", "pattern_paused",
        "no_pattern", "no_uu", "no_energy", "output_full", "held", "redstone", "remote"};

    private SiButton pause, add, up, down, remove, less, more, endless, confirm, ae, lower, higher, allow;
    private NumberBox count;
    /** {@code listing}: the patterns are shown, to choose one or (with {@code settings}) to set up AE2 orders. */
    private boolean picking, settings, noEnd;
    private int selected, scroll, gridScroll;
    /** The pattern that is chosen; kept by its item when the list changes. */
    private ItemStack chosen = ItemStack.EMPTY;
    private long lastCount = 1;

    public mio_icif_gui_replicator_elc(ReplicatorElcMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = ReplicatorElcMenu.GUI_WIDTH;
        this.imageHeight = ReplicatorElcMenu.GUI_HEIGHT;
    }

    @Override
    protected boolean calmChrome() { return true; }

    private void act(int action, int serial, int target, int value) {
        PacketDistributor.sendToServer(new Action(menu.containerId, action, serial, target, value));
    }

    @Override
    protected void init() {
        super.init();
        pause = button(30, 30, "pause", b -> act(Action.PAUSE, 0, 0, menu.getStatus() == STATUS_PAUSED || paused() ? 0 : 1));
        add = button(62, 34, "add", b -> pick(true));
        up = button(98, 22, null, b -> act(Action.MOVE, 0, selected, -1));
        down = button(122, 22, null, b -> act(Action.MOVE, 0, selected, 1));
        remove = button(146, 23, null, b -> act(Action.REMOVE, 0, selected, 0));
        tip(add, "add.hint");
        tip(up, "up");
        tip(down, "down");
        tip(remove, "remove");
        less = button(30, 13, null, b -> count.step(-1));
        more = button(78, 13, null, b -> count.step(1));
        tip(less, "count.hint");
        tip(more, "count.hint");
        endless = button(93, 38, "endless", b -> noEnd = !noEnd);
        tip(endless, "endless.hint");
        confirm = button(133, 36, "confirm", b -> confirm());
        ae = addRenderableWidget(new SiButton(leftPos + 7, topPos + BAR_Y, 20, BAR_H, Component.literal("AE"), b -> show(false, true)));
        tip(ae, "ae.hint");
        lower = priority(82, -1);
        higher = priority(152, 1);
        allow = button(30, 139, null, b -> act(Action.ALLOW, 0, 0, network().enabled() ? 0 : 1));
        tip(allow, "ae.allow.hint");
        count = new NumberBox(font, 1, ReplicationQueue.MAX_COUNT, lastCount);
        count.setX(leftPos + 45);
        count.setY(topPos + BAR_Y);
        count.setWidth(31);
        count.setHeight(BAR_H);
        count.setResponder(text -> lastCount = count.value());
        addRenderableWidget(count);
        if (listing()) act(Action.WATCH, 0, 0, 1);
        update();
    }

    private SiButton priority(int x, int by) {
        SiButton button = addRenderableWidget(new SiButton(leftPos + x, topPos + PRIORITY_Y, 14, BAR_H, Component.empty(),
            b -> act(Action.PRIORITY, 0, 0, Math.clamp(network().priority() + by * (hasShiftDown() ? 10 : 1), -NetworkCopies.MAX_PRIORITY, NetworkCopies.MAX_PRIORITY))));
        tip(button, "ae.priority.hint");
        return button;
    }

    private boolean listing() { return picking || settings; }

    private ReplicatorPackets.Network network() {
        return menu.network() != null ? menu.network() : new ReplicatorPackets.Network(menu.containerId, false, false, false, NetworkCopies.DEFAULT_PRIORITY);
    }

    private SiButton button(int x, int w, String key, net.minecraft.client.gui.components.Button.OnPress press) {
        return addRenderableWidget(new SiButton(leftPos + x, topPos + BAR_Y, w, BAR_H, key == null ? Component.empty() : Component.translatable(K + key), press));
    }

    private static void tip(SiButton button, String key) { button.setTooltip(Tooltip.create(Component.translatable(K + key))); }

    private void pick(boolean show) { show(show, false); }

    private void show(boolean pick, boolean ae) {
        picking = pick;
        settings = ae;
        noEnd = false;
        if (!pick) setFocused(null);
        act(Action.WATCH, 0, 0, listing() ? 1 : 0);
        update();
    }

    private List<Row> rows() { return menu.queue() == null ? List.of() : menu.queue().rows(); }

    private List<Pattern> patterns() { return menu.patterns() == null ? List.of() : menu.patterns().patterns(); }

    private int chosenIndex() {
        List<Pattern> all = patterns();
        for (int i = 0; i < all.size(); i++) if (ItemStack.isSameItemSameComponents(all.get(i).item(), chosen)) return i;
        return -1;
    }

    private void confirm() {
        int i = chosenIndex();
        if (i < 0 || patterns().get(i).price() <= 0) return;
        act(Action.ADD, menu.patterns().serial(), i, noEnd ? ReplicationQueue.ENDLESS : (int) count.value());
        pick(false);
    }

    private boolean paused() { return menu.getStatus() == STATUS_PAUSED; }

    @Override
    protected void containerTick() {
        super.containerTick();
        update();
    }

    private void update() {
        if (pause == null) return;
        if (settings && !network().available()) { show(false, false); return; }
        List<Row> rows = rows().stream().filter(row -> !row.network()).toList();
        int at = -1;
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).id() == selected) at = i;
        if (at < 0) selected = rows.isEmpty() ? 0 : rows.getFirst().id();
        if (at < 0 && !rows.isEmpty()) at = 0;
        boolean own = at >= 0 && !rows.get(at).builder();
        for (SiButton b : new SiButton[]{pause, add, up, down, remove}) b.visible = !listing();
        for (SiButton b : new SiButton[]{less, more, endless, confirm}) b.visible = picking;
        count.visible = picking;
        ae.visible = !listing() && network().available();
        lower.visible = higher.visible = allow.visible = settings;
        lower.active = network().priority() > -NetworkCopies.MAX_PRIORITY;
        higher.active = network().priority() < NetworkCopies.MAX_PRIORITY;
        allow.setMessage(Component.translatable(K + (network().enabled() ? "ae.on" : "ae.off")));
        pause.setMessage(Component.translatable(K + (paused() ? "resume" : "pause")));
        add.active = rows.size() < ReplicationQueue.SIZE;
        up.active = own && at > 0;
        down.active = own && at < rows.size() - 1;
        remove.active = at >= 0;
        if (picking && chosenIndex() < 0) chosen = patterns().isEmpty() ? ItemStack.EMPTY : patterns().getFirst().item();
        int i = chosenIndex();
        confirm.active = i >= 0 && patterns().get(i).price() > 0 && rows.size() < ReplicationQueue.SIZE;
        endless.selected(false);
        count.setEditable(!noEnd);
        less.active = more.active = !noEnd;
        scroll = Math.clamp(scroll, 0, Math.max(0, rows().size() - VISIBLE));
        gridScroll = Math.clamp(gridScroll, 0, Math.max(0, gridRows() - GRID_ROWS));
    }

    private int gridRows() { return (patterns().size() + COLS - 1) / COLS; }

    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.y == ReplicatorElcMenu.BOTTOM_Y && slot.x == ReplicatorElcMenu.LEFT_X) return SlotSilhouettes.forType(SlotType.BATTERY);
        if (slot.y == ReplicatorElcMenu.BOTTOM_Y && slot.x == ReplicatorElcMenu.MEMORY_X) return SlotSilhouettes.forType(SlotType.MEMORY);
        if (slot.x == ReplicatorElcMenu.LEFT_X && slot.y == ReplicatorElcMenu.UU_CELL_Y) return SlotSilhouettes.forType(SlotType.FLUID_INPUT);
        return slot.y == ReplicatorElcMenu.BOTTOM_Y || slot.x == ReplicatorElcMenu.LEFT_X ? ItemStack.EMPTY : super.slotGhost(slot);
    }

    // ---- what the window says

    /** The UU of the current copy that is still to be paid, in mB. */
    private double unpaid() { return Math.max(0, menu.getPriceTenths() - menu.getPaidTenths()) / 10.0; }

    /** The UU there is, in mB. */
    private double available() { return menu.getFluidAmount() + menu.getBalanceTenths() / 10.0; }

    /** What the rows that can be made need, in mB, and how long that takes (ticks); {@code endless}: rows left out of it. */
    private record Need(double mb, double ticks, int endless) {}

    private Need need() {
        double mb = 0, ticks = 0;
        int endless = 0;
        int current = menu.queue() == null ? 0 : menu.queue().row();
        for (Row row : rows()) {
            if (row.issue() != ReplicationQueue.READY && row.id() != current) continue;
            if (row.network()) continue;   // paid by the network
            if (row.endless()) { endless++; continue; }
            double each = Math.max(1, UuCopyCost.steps(row.price()) / menu.getSpeed());
            mb += row.price() * 1000 * row.left();
            ticks += each * row.left();
            if (row.id() == current && menu.getPriceTenths() > 0) {
                mb -= menu.getPaidTenths() / 10.0;
                ticks -= each * menu.getPaidTenths() / menu.getPriceTenths();
            }
        }
        return new Need(Math.max(0, mb), Math.max(0, ticks), endless);
    }

    private static Component time(double ticks) { return MinerReadout.time((int) Math.min(Integer.MAX_VALUE, Math.ceil(ticks / 20))); }

    private static String statusKey(int status) { return STATUS_KEYS[status >= 0 && status < STATUS_KEYS.length ? status : 0]; }

    private static int statusInk(int status) {
        return switch (status) {
            case STATUS_REPLICATING, STATUS_READY -> GOOD;
            case STATUS_STOPPED -> DIM;
            case STATUS_NO_PATTERN, STATUS_NO_ENERGY, STATUS_OUTPUT_FULL, STATUS_HELD -> BAD;
            default -> WARN;
        };
    }

    /** Time while it runs and the UU lasts for this copy, else how far it is. */
    private Component progress() {
        boolean runs = menu.getStatus() == STATUS_REPLICATING || menu.getStatus() == STATUS_READY;
        if (!runs) return Component.literal(String.format(Locale.ROOT, "%.1f%%", menu.getProgress() / 100.0));
        if (menu.queue() != null && menu.queue().row() != NETWORK_ROW && available() + 0.05 < unpaid()) return Component.translatable(K + "short");
        return time(Math.max(1, unpaid() * 10 / menu.getSpeed()));
    }

    /** The line below the buttons: what the queue needs, or the speed. */
    private Component total() {
        Need need = need();
        if (settings) return Component.translatable(K + (network().priority() < 0 ? "ae.low" : network().priority() > 0 ? "ae.high" : "ae.same"));
        if (picking) return Component.translatable(K + (noEnd ? "endless.hint" : "count.range"), ReplicationQueue.MAX_COUNT);
        double missing = need.mb() - available();
        if (need.mb() <= 0) return Component.translatable(K + "speed", String.format(Locale.ROOT, "%.2f", menu.getSpeed()), String.format(Locale.ROOT, "%,d", menu.getPower()));
        if (missing > 0.05) return Component.translatable(K + "missing", UuFormat.mb(need.mb() / 1000), UuFormat.mb(missing / 1000));
        return Component.translatable(K + (need.endless() > 0 ? "total.counted" : "total"), UuFormat.mb(need.mb() / 1000), time(need.ticks()));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots)
            if (slot.x >= 0 && slot.x < imageWidth && !(slot.y < ReplicatorElcMenu.BOTTOM_Y && slot.x > ReplicatorElcMenu.LEFT_X)) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.getEnergy() / (double) Math.max(1, menu.getMaxEnergy()));
        VanillaFrame.inset(g, x + TANK_X, y + TANK_Y, TANK_W, TANK_H, VanillaFrame.SLOT);
        int amount = menu.getFluidAmount(), capacity = Math.max(1, menu.getFluidCapacity());
        int level = amount <= 0 ? 0 : Math.max(1, (int) Math.min(TANK_H - 2, (long) amount * (TANK_H - 2) / capacity));
        if (level > 0) VanillaFrame.fluid(g, x + TANK_X + 1, y + TANK_Y + TANK_H - 1 - level, TANK_W - 2, level, new FluidStack(mio_icif_fluids.UUMATTER.get(), 1000));
        if (listing()) picker(g, x, y, mouseX, mouseY);
        else {
            current(g, x, y);
            list(g, x, y, mouseX, mouseY);
        }
        boolean warn = settings ? network().priority() >= 0 : !picking && need().mb() - available() > 0.05 || picking && noEnd;
        drawFitted(g, font, total(), x + 8, y + TOTAL_Y, 160, warn ? WARN : DIM, false);
    }

    private void current(GuiGraphics g, int x, int y) {
        VanillaFrame.inset(g, x + WIN_X, y + TOP_Y, WIN_W, TOP_H, WIN_FILL);
        int status = menu.getStatus(), right = x + WIN_X + WIN_W - 4;
        Component state = Component.translatable(K + "status." + statusKey(status));
        ItemStack item = menu.queue() == null ? ItemStack.EMPTY : menu.queue().current();
        if (item.isEmpty() || menu.getPriceTenths() <= 0 && menu.getStatus() != STATUS_READY && menu.getStatus() != STATUS_REPLICATING) {
            drawFitted(g, font, state, x + WIN_X + 4, y + TOP_Y + 5, WIN_W - 8, statusInk(status), false);
            if (rows().isEmpty()) drawFitted(g, font, Component.translatable(K + "idle"), x + WIN_X + 4, y + TOP_Y + 17, WIN_W - 8, DIM, false);
            return;
        }
        g.renderFakeItem(item, x + WIN_X + 3, y + TOP_Y + 3);
        drawFitted(g, font, item.getHoverName(), x + 53, y + TOP_Y + 4, right - x - 53, INK, false);
        String paid = UuFormat.mb(menu.getPaidTenths() / 10000.0) + "/" + UuFormat.mb(price());
        int pw = Math.min(font.width(paid), 72);
        drawFitted(g, font, Component.literal(paid), x + 53, y + TOP_Y + 14, 72, DIM, false);
        drawFittedRight(g, font, state, right, y + TOP_Y + 14, right - x - 53 - pw - 4, statusInk(status), false);
        Component left = progress();
        int tw = Math.min(64, font.width(left));
        VanillaFrame.flatBar(g, x + WIN_X + 4, y + TOP_Y + 23, WIN_W - 12 - tw, menu.getProgress() / 10000.0);
        drawFittedRight(g, font, left, right, y + TOP_Y + 23, 64, DIM, false);
    }

    /** The price of the current copy in buckets: that of its row, as the menu's numbers are cut to 0.1 mB. */
    private double price() {
        if (menu.queue() != null) for (Row row : rows()) if (row.id() == menu.queue().row() && row.price() > 0) return row.price() * (row.network() ? row.total() : 1);
        return menu.getPriceTenths() / 10000.0;
    }

    private void list(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        VanillaFrame.inset(g, x + WIN_X, y + LIST_Y, WIN_W, LIST_H, WIN_FILL);
        List<Row> rows = rows();
        int left = x + WIN_X + 1, top = y + LIST_Y + 1, width = WIN_W - 2;
        if (rows.isEmpty()) {
            int ty = top + 4;
            for (FormattedCharSequence line : font.split(Component.translatable(K + "empty"), width - 8)) {
                g.drawString(font, line, left + 3, ty, DIM, false);
                ty += 10;
            }
            return;
        }
        boolean bar = rows.size() > VISIBLE;
        int right = left + width - (bar ? 5 : 2), hovered = rowAt(mouseX, mouseY);
        for (int i = scroll; i < Math.min(rows.size(), scroll + VISIBLE); i++) {
            Row row = rows.get(i);
            int ry = top + (i - scroll) * ROW;
            if (row.id() == selected) g.fill(left, ry, right + 1, ry + ROW, 0xFFDDE2EC);
            else if (i == hovered) g.fill(left, ry, right + 1, ry + ROW, 0xFFCBD0DA);
            g.renderFakeItem(row.item(), left + 1, ry);
            boolean out = row.issue() != ReplicationQueue.READY;
            if (out) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);   // above the item
                g.fill(left + 1, ry, left + 17, ry + 16, 0xA0B9B9B9);
                g.pose().popPose();
            }
            Component end = out ? Component.translatable(K + (row.issue() == ReplicationQueue.NO_PATTERN ? "issue.pattern" : "issue.price"))
                : row.network() ? Component.literal("x" + row.total()) : row.endless() ? Component.translatable(K + "endless") : Component.literal(row.made() + "/" + row.total());
            int ew = Math.min(56, font.width(end)), tail = right - 2 - ew;
            drawFittedRight(g, font, end, right - 2, ry + 5, 56, out ? BAD : INK, false);
            if ((row.builder() || row.network()) && !out) {
                Component tag = row.network() ? Component.literal("AE") : Component.translatable(K + "builder");
                int tagWidth = Math.min(34, font.width(tag));
                tail -= tagWidth + 4;
                drawFitted(g, font, tag, tail, ry + 5, 34, row.network() ? AE : WARN, false);
            }
            drawFitted(g, font, row.item().getHoverName(), left + 20, ry + 5, tail - left - 24, out ? DIM : INK, false);
        }
        if (bar) scrollBar(g, left + width - 3, top, LIST_H - 2, scroll, VISIBLE, rows.size());
    }

    private static void scrollBar(GuiGraphics g, int x, int y, int h, int first, int shown, int all) {
        int thumb = Math.max(6, h * shown / all), at = (h - thumb) * first / Math.max(1, all - shown);
        g.fill(x, y, x + 3, y + h, 0xFF9A9A9A);
        g.fill(x, y + at, x + 3, y + at + thumb, 0xFF555555);
    }

    private void picker(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        VanillaFrame.inset(g, x + WIN_X, y + TOP_Y, WIN_W, LIST_Y + LIST_H - TOP_Y, WIN_FILL);
        int bx = x + WIN_X + 2, by = y + TOP_Y + 2;
        boolean over = overBack(mouseX, mouseY);
        g.fill(bx, by, bx + BACK, by + BACK, VanillaFrame.SHADOW);
        g.fill(bx, by, bx + BACK - 1, by + BACK - 1, VanillaFrame.LIGHT);
        g.fill(bx + 1, by + 1, bx + BACK - 1, by + BACK - 1, over ? 0xFFD8D8E8 : VanillaFrame.PANEL);
        for (int i = 0; i < 4; i++) {
            g.fill(bx + 3 + i, by + 5 - i, bx + 4 + i, by + 6 - i, 0xFF404040);
            g.fill(bx + 3 + i, by + 5 + i, bx + 4 + i, by + 6 + i, 0xFF404040);
        }
        Component title = Component.translatable(K + (!settings ? "choose" : !network().enabled() ? "ae.not_allowed" : network().online() ? "ae.online" : "ae.offline"));
        drawFitted(g, font, title, bx + BACK + 3, by + 2, WIN_W - BACK - 12, !settings || !network().enabled() ? INK : network().online() ? GOOD : BAD, false);
        List<Pattern> all = patterns();
        if (all.isEmpty()) {
            int ty = y + GRID_Y + 3;
            for (FormattedCharSequence line : font.split(Component.translatable(K + (menu.patterns() == null ? "loading" : "no_patterns")), WIN_W - 10)) {
                g.drawString(font, line, x + WIN_X + 5, ty, DIM, false);
                ty += 10;
            }
            if (settings) priorityLine(g, x, y);
            return;
        }
        int index = chosenIndex(), hovered = patternAt(mouseX, mouseY);
        for (int i = gridScroll * COLS; i < Math.min(all.size(), (gridScroll + GRID_ROWS) * COLS); i++) {
            int sx = x + GRID_X + i % COLS * PITCH, sy = y + GRID_Y + (i / COLS - gridScroll) * PITCH;
            VanillaFrame.inset(g, sx, sy, 18, 18, i == index && !settings ? 0xFFE6E6E6 : i == hovered ? 0xFFA8A8A8 : VanillaFrame.SLOT);
            g.renderFakeItem(all.get(i).item(), sx + 1, sy + 1);
            boolean without = all.get(i).price() <= 0, left = settings && !without && !all.get(i).offered();
            if (without || left) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xA08B8B8B);
                if (left) for (int k = 0; k < 5; k++) {
                    g.fill(sx + 11 + k, sy + 2 + k, sx + 12 + k, sy + 3 + k, 0xFFA02418);
                    g.fill(sx + 15 - k, sy + 2 + k, sx + 16 - k, sy + 3 + k, 0xFFA02418);
                }
                g.pose().popPose();
            }
        }
        if (gridRows() > GRID_ROWS) scrollBar(g, x + GRID_X + COLS * PITCH + 2, y + GRID_Y, GRID_ROWS * PITCH, gridScroll, GRID_ROWS, gridRows());
        if (settings) {
            drawFitted(g, font, Component.translatable(K + "ae.choose"), x + WIN_X + 4, y + GRID_Y + GRID_ROWS * PITCH + 4, WIN_W - 8, DIM, false);
            priorityLine(g, x, y);
            return;
        }
        if (index < 0) return;
        Pattern p = all.get(index);
        int left = x + WIN_X + 4, ty = y + GRID_Y + GRID_ROWS * PITCH + 4, w = WIN_W - 8;
        drawFitted(g, font, p.item().getHoverName(), left, ty, w, INK, false);
        if (p.price() <= 0) {
            drawFitted(g, font, Component.translatable(S + "no_price"), left, ty + 11, w, BAD, false);
            return;
        }
        double ticks = Math.max(1, UuCopyCost.steps(p.price()) / menu.getSpeed());
        drawFitted(g, font, Component.translatable(K + "each", UuFormat.mb(p.price()), time(ticks)), left, ty + 11, w, DIM, false);
        long n = noEnd ? 1 : count.value();
        drawFitted(g, font, noEnd ? Component.translatable(K + "each.eu", UuFormat.eu(p.eu()))
            : Component.translatable(K + "all", UuFormat.mb(p.price() * n), UuFormat.eu(p.eu() > Long.MAX_VALUE / n ? Long.MAX_VALUE : p.eu() * n)), left, ty + 22, w, INK, false);
    }

    private void priorityLine(GuiGraphics g, int x, int y) {
        drawFitted(g, font, Component.translatable(K + "ae.priority"), x + WIN_X + 4, y + PRIORITY_Y + 3, 46, INK, false);
        String value = String.valueOf(network().priority());
        g.drawString(font, value, x + 124 - font.width(value) / 2, y + PRIORITY_Y + 3, INK, false);
    }

    /** The little pictures on the buttons, and Endless pressed in. */
    private void buttonPictures(GuiGraphics g) {
        if (settings) {
            sign(g, lower, false);
            sign(g, higher, true);
            if (network().enabled()) g.renderOutline(allow.getX(), allow.getY(), allow.getWidth(), BAR_H, 0xFF1F5A3D);
            return;
        }
        if (!picking) {
            arrow(g, up, -1);
            arrow(g, down, 1);
            int cx = remove.getX() + remove.getWidth() / 2, cy = remove.getY() + BAR_H / 2, ink = remove.active ? 0xFFA02418 : 0xFF6E6E6E;
            for (int i = -2; i <= 2; i++) {
                g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, ink);
                g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, ink);
            }
            return;
        }
        sign(g, less, false);
        sign(g, more, true);
        if (noEnd) g.renderOutline(endless.getX(), endless.getY(), endless.getWidth(), BAR_H, 0xFF744A00);
    }

    private static void sign(GuiGraphics g, SiButton b, boolean plus) {
        int cx = b.getX() + b.getWidth() / 2, cy = b.getY() + BAR_H / 2, ink = b.active ? 0xFF404040 : 0xFF6E6E6E;
        g.fill(cx - 2, cy, cx + 3, cy + 1, ink);
        if (plus) g.fill(cx, cy - 2, cx + 1, cy + 3, ink);
    }

    private static void arrow(GuiGraphics g, SiButton b, int way) {
        int cx = b.getX() + b.getWidth() / 2, cy = b.getY() + BAR_H / 2, ink = b.active ? 0xFF404040 : 0xFF6E6E6E;
        for (int i = 0; i < 4; i++) {
            int ry = way < 0 ? cy - 2 + i : cy + 1 - i;
            g.fill(cx - i, ry, cx + i + 1, ry + 1, ink);
        }
    }

    // ---- the mouse

    private boolean in(double mouseX, double mouseY, int x, int y, int w, int h) {
        double rx = mouseX - leftPos - x, ry = mouseY - topPos - y;
        return rx >= 0 && rx < w && ry >= 0 && ry < h;
    }

    private boolean overBack(double mouseX, double mouseY) { return listing() && in(mouseX, mouseY, WIN_X + 2, TOP_Y + 2, BACK, BACK); }

    private int rowAt(double mouseX, double mouseY) {
        if (listing() || !in(mouseX, mouseY, WIN_X + 1, LIST_Y + 1, WIN_W - 2, VISIBLE * ROW)) return -1;
        int i = scroll + (int) (mouseY - topPos - LIST_Y - 1) / ROW;
        return i < rows().size() ? i : -1;
    }

    private int patternAt(double mouseX, double mouseY) {
        if (!listing() || !in(mouseX, mouseY, GRID_X, GRID_Y, COLS * PITCH, GRID_ROWS * PITCH)) return -1;
        int i = (gridScroll + (int) (mouseY - topPos - GRID_Y) / PITCH) * COLS + (int) (mouseX - leftPos - GRID_X) / PITCH;
        return i < patterns().size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int row = rowAt(mouseX, mouseY), pattern = patternAt(mouseX, mouseY);
            boolean back = overBack(mouseX, mouseY);
            if (row >= 0 && rows().get(row).network()) return true;   // only AE2 can cancel it
            if (row >= 0) selected = rows().get(row).id();
            else if (pattern >= 0 && settings) {
                Pattern p = patterns().get(pattern);
                if (p.price() <= 0) return true;
                act(Action.OFFER, menu.patterns().serial(), pattern, p.offered() ? 0 : 1);
            } else if (pattern >= 0) chosen = patterns().get(pattern).item();
            else if (back) pick(false);
            if (row >= 0 || pattern >= 0) update();
            if (row >= 0 || pattern >= 0 || back) {
                playClick();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int by = (int) Math.signum(scrollY);
        if (!listing() && in(mouseX, mouseY, WIN_X, LIST_Y, WIN_W, LIST_H)) {
            scroll -= by;
            update();
            return true;
        }
        if (listing() && in(mouseX, mouseY, WIN_X, GRID_Y, WIN_W, GRID_ROWS * PITCH)) {
            gridScroll -= by;
            update();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (listing() && key == GLFW.GLFW_KEY_ESCAPE) {
            pick(false);
            return true;
        }
        if (picking && count.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                confirm();
                return true;
            }
            if (count.keyPressed(key, scan, modifiers) || key != GLFW.GLFW_KEY_TAB) return true;   // E must not close the screen
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        buttonPictures(g);
        if (hoveredSlot != null && hoveredSlot.hasItem() || !menu.getCarried().isEmpty()) return;
        List<FormattedCharSequence> tip = new ArrayList<>();
        int row = rowAt(mouseX, mouseY), pattern = patternAt(mouseX, mouseY);
        if (hoveredSlot != null) slotTip(tip, hoveredSlot);
        else if (row >= 0) rowTip(tip, rows().get(row));
        else if (pattern >= 0) {
            Pattern p = patterns().get(pattern);
            if (!settings) {
                g.renderTooltip(font, p.item(), mouseX, mouseY);
                return;
            }
            tip.addAll(font.split(p.item().getHoverName(), 200));
            tip.addAll(font.split(Component.translatable(p.price() <= 0 ? S + "no_price" : K + (p.offered() ? "ae.offered" : "ae.left_out")).withStyle(ChatFormatting.GRAY), 200));
        } else if (overBack(mouseX, mouseY)) add(tip, "back");
        else if (in(mouseX, mouseY, BOLT_X - 1, BOLT_Y - 1, 11, 15)) {
            tip.add(Component.translatable("gui.mio_icif.pump.tip.energy", menu.getEnergy(), menu.getMaxEnergy()).getVisualOrderText());
            tip.add(speedLine().getVisualOrderText());
        } else if (in(mouseX, mouseY, TANK_X, TANK_Y, TANK_W, TANK_H)) {
            tip.add(mio_icif_fluids.UUMATTER.get().getFluidType().getDescription().getVisualOrderText());
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d mB", menu.getFluidAmount(), menu.getFluidCapacity())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            if (menu.getBalanceTenths() > 0) balance(tip);
        } else if (settings && in(mouseX, mouseY, WIN_X, TOP_Y, WIN_W, 14)) add(tip, !network().enabled() ? "ae.not_allowed.hint" : network().online() ? "ae.online.hint" : "ae.offline.hint");
        else if (!listing() && in(mouseX, mouseY, WIN_X, TOP_Y, WIN_W, TOP_H)) currentTip(tip);
        else if (!listing() && in(mouseX, mouseY, 8, TOTAL_Y - 1, 160, 10)) {
            tip.addAll(font.split(total(), 200));
            if (need().mb() > 0) tip.addAll(font.split(Component.translatable(K + "total.hint").withStyle(ChatFormatting.GRAY), 200));
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }

    private void add(List<FormattedCharSequence> tip, String key) { tip.addAll(font.split(Component.translatable(K + key), 200)); }

    private Component speedLine() {
        return Component.translatable(K + "speed", String.format(Locale.ROOT, "%.2f", menu.getSpeed()), String.format(Locale.ROOT, "%,d", menu.getPower())).withStyle(ChatFormatting.GRAY);
    }

    private void balance(List<FormattedCharSequence> tip) {
        tip.addAll(font.split(Component.translatable(K + "tip.balance", UuFormat.mb(menu.getBalanceTenths() / 10000.0)).withStyle(ChatFormatting.GRAY), 200));
    }

    private void slotTip(List<FormattedCharSequence> tip, Slot slot) {
        if (slot.x == ReplicatorElcMenu.LEFT_X && slot.y == ReplicatorElcMenu.UU_CELL_Y) add(tip, "slot.uu");
        else if (slot.x == ReplicatorElcMenu.MEMORY_X && slot.y == ReplicatorElcMenu.BOTTOM_Y) add(tip, "slot.memory");
    }

    private void currentTip(List<FormattedCharSequence> tip) {
        int status = menu.getStatus();
        ItemStack item = menu.queue() == null ? ItemStack.EMPTY : menu.queue().current();
        if (!item.isEmpty()) tip.addAll(font.split(item.getHoverName(), 200));
        tip.add(Component.translatable(K + "status." + statusKey(status)).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (status == STATUS_PAUSED || status == STATUS_PATTERN_PAUSED || status == STATUS_HELD || status == STATUS_NO_UU || status == STATUS_NO_PATTERN)
            tip.addAll(font.split(Component.translatable(K + "detail." + statusKey(status)).withStyle(ChatFormatting.GRAY), 200));
        if (menu.getPriceTenths() > 0 && !item.isEmpty()) tip.add(Component.translatable(K + "tip.paid", UuFormat.mb(menu.getPaidTenths() / 10000.0),
            UuFormat.mb(price())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (menu.getBalanceTenths() > 0) balance(tip);
        tip.add(speedLine().getVisualOrderText());
    }

    private void rowTip(List<FormattedCharSequence> tip, Row row) {
        tip.addAll(font.split(row.item().getHoverName(), 200));
        if (row.network()) {
            tip.addAll(font.split(Component.translatable(K + (row.id() == NETWORK_ROW ? "ae.row" : "ae.row.next")).withStyle(ChatFormatting.LIGHT_PURPLE), 200));
            return;
        }
        if (row.builder()) tip.addAll(font.split(Component.translatable(K + "builder.hint").withStyle(ChatFormatting.GOLD), 200));
        if (row.issue() != ReplicationQueue.READY)
            tip.addAll(font.split(Component.translatable(K + (row.issue() == ReplicationQueue.NO_PATTERN ? "issue.pattern.hint" : "issue.price.hint")).withStyle(ChatFormatting.GOLD), 200));
        if (row.price() > 0) {
            tip.add(Component.translatable(K + "each", UuFormat.mb(row.price()), time(Math.max(1, UuCopyCost.steps(row.price()) / menu.getSpeed())))
                .withStyle(ChatFormatting.GRAY).getVisualOrderText());
            if (!row.endless()) tip.add(Component.translatable(K + "left", row.left(), UuFormat.mb(row.price() * row.left())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (row.endless()) tip.addAll(font.split(Component.translatable(K + "endless.hint").withStyle(ChatFormatting.GRAY), 200));
    }

    @Override
    protected List<Component> overclockLines(int shown, int active, int energyPerTick) {
        double speed = UuCopyCost.speed(shown);
        long eu = Math.round(energyPerTick * speed / UuCopyCost.speed(active));
        return List.of(Component.translatable(K + "overclock", String.format(Locale.ROOT, "%.2f", speed), UuCopyCost.MAX_STEPS),
            Component.translatable(K + "overclock.energy", String.format(Locale.ROOT, "%,d", eu)));
    }
}
