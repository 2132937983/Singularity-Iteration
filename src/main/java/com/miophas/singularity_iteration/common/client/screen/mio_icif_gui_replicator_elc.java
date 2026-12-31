package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Fields;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.util.Quantity;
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
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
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
import net.minecraft.client.gui.components.Button;

/**
 * The Replicator's screen. 0.1.11.262: the calm layout, 176 x 240. Above the current copy with its progress, below it the
 * queue and what all of it needs. Add shows the patterns in the place of both.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_gui_replicator_elc extends mio_icif_screen<ReplicatorElcMenu> {
    private static final String K = "gui.mio_icif.replicator.", S = "gui.mio_icif.scanner.";
    // 0.1.11.264: the machine chamber above (y 15-60), the queue below it across the whole width
    private static final int WIN_X = 7, WIN_W = 162, TOP_Y = 15, LIST_Y = 62, LIST_H = 50, WIN_FILL = VanillaFrame.WELL;
    private static final int ROW = 16, VISIBLE = 3, BAR_Y = 113, BAR_H = 13, TOTAL_Y = 127, BOLT_X = 160, BOLT_Y = 4;
    private static final int TANK_X = 31, TANK_Y = 18, TANK_W = 12, TANK_H = 36;
    private static final int CHAMBER_X = 54, CHAMBER_Y = 17, CHAMBER_W = 48, CHAMBER_H = 38, TEXT_X = 115, STRIP_Y = 57;
    private static final int GRID_X = WIN_X + 5, GRID_Y = TOP_Y + 15, COLS = 8, GRID_ROWS = 2, PITCH = 18, BACK = 11;
    private static final int AE = 0x4F3486, PRIORITY_Y = 93;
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
        pause = button(31, 36, "pause", b -> act(Action.PAUSE, 0, 0, menu.status.get() == STATUS_PAUSED || paused() ? 0 : 1)).sound(mio_icif_sounds.UI_TOGGLE);
        add = button(69, 40, "add", b -> pick(true));
        up = button(111, 18, null, b -> act(Action.MOVE, 0, selected, -1));
        down = button(131, 18, null, b -> act(Action.MOVE, 0, selected, 1));
        remove = button(151, 18, null, b -> act(Action.REMOVE, 0, selected, 0)).sound(null);   // 0.1.11.451: the machine answers this one and "confirm"
        tip(add, "add.hint");
        tip(up, "up");
        tip(down, "down");
        tip(remove, "remove");
        less = button(7, 14, null, b -> count.step(-1));
        more = button(65, 14, null, b -> count.step(1));
        tip(less, "count.hint");
        tip(more, "count.hint");
        endless = button(81, 44, "endless", b -> noEnd = !noEnd).sound(mio_icif_sounds.UI_TOGGLE);
        tip(endless, "endless.hint");
        confirm = button(127, 42, "confirm", b -> confirm()).sound(null);
        ae = addRenderableWidget(new SiButton(leftPos + 7, topPos + BAR_Y, 22, BAR_H, Component.literal("AE"), b -> show(false, true)));
        tip(ae, "ae.hint");
        lower = priority(82, -1);
        higher = priority(152, 1);
        allow = button(7, 162, null, b -> act(Action.ALLOW, 0, 0, network().enabled() ? 0 : 1)).sound(mio_icif_sounds.UI_TOGGLE);
        tip(allow, "ae.allow.hint");
        count = new NumberBox(font, 1, ReplicationQueue.MAX_COUNT, lastCount);
        count.setX(leftPos + 23);
        count.setY(topPos + BAR_Y);
        count.setWidth(40);
        count.setHeight(BAR_H);
        count.setResponder(text -> lastCount = count.value());
        addRenderableWidget(count);
        if (listing()) act(Action.WATCH, 0, 0, 1);
        update();
    }

    private SiButton priority(int x, int by) {
        SiButton button = addRenderableWidget(new SiButton(leftPos + x, topPos + PRIORITY_Y, 14, BAR_H, Component.empty(),
            b -> act(Action.PRIORITY, 0, 0, Math.clamp(network().priority() + by * Steps.factor(), -NetworkCopies.MAX_PRIORITY, NetworkCopies.MAX_PRIORITY))));
        tip(button, "ae.priority.hint");
        return button;
    }

    private boolean listing() { return picking || settings; }

    private ReplicatorPackets.Network network() {
        return menu.network() != null ? menu.network() : new ReplicatorPackets.Network(menu.containerId, false, false, false, NetworkCopies.DEFAULT_PRIORITY);
    }

    private SiButton button(int x, int w, String key, Button.OnPress press) {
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

    private boolean paused() { return menu.status.get() == STATUS_PAUSED; }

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
        Component full = rows.size() < ReplicationQueue.SIZE ? null : Component.translatable(K + "why.full", ReplicationQueue.SIZE);
        add.because(full);
        Component fixed = at < 0 ? Component.translatable(K + "why.nothing") : own ? null : Component.translatable(K + "why.builder");
        up.because(fixed != null ? fixed : at > 0 ? null : Component.translatable(K + "why.first"));
        down.because(fixed != null ? fixed : at < rows.size() - 1 ? null : Component.translatable(K + "why.last"));
        remove.because(at >= 0 ? null : fixed);
        if (picking && chosenIndex() < 0) chosen = patterns().isEmpty() ? ItemStack.EMPTY : patterns().getFirst().item();
        int i = chosenIndex();
        confirm.because(i < 0 ? Component.translatable(K + "why.no_pattern") : patterns().get(i).price() <= 0 ? Component.translatable(K + "why.no_price") : full);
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
        if (slot.x == ReplicatorElcMenu.CELL_X && slot.y == ReplicatorElcMenu.UU_CELL_Y) return SlotSilhouettes.forType(SlotType.FLUID_INPUT);
        return slot.y == ReplicatorElcMenu.BOTTOM_Y || slot.x == ReplicatorElcMenu.CELL_X ? ItemStack.EMPTY : super.slotGhost(slot);
    }

    // ---- what the window says

    /** The UU of the current copy that is still to be paid, in mB. */
    private double unpaid() { return Math.max(0, menu.priceTenths.get() - menu.paidTenths.get()) / 10.0; }

    /** The UU there is, in mB. */
    private double available() { return menu.fluid.amount() + menu.balanceTenths.get() / 10.0; }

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
            if (row.id() == current && menu.priceTenths.get() > 0) {
                mb -= menu.paidTenths.get() / 10.0;
                ticks -= each * menu.paidTenths.get() / menu.priceTenths.get();
            }
        }
        return new Need(Math.max(0, mb), Math.max(0, ticks), endless);
    }

    private static Component time(double ticks) { return MinerReadout.time((int) Math.min(Integer.MAX_VALUE, Math.ceil(ticks / 20))); }

    private static String statusKey(int status) { return STATUS_KEYS[status >= 0 && status < STATUS_KEYS.length ? status : 0]; }

    private static int statusInk(int status) {
        return switch (status) {
            case STATUS_REPLICATING, STATUS_READY -> SiGuiTheme.GOOD;
            case STATUS_STOPPED -> SiGuiTheme.DIM;
            case STATUS_NO_PATTERN, STATUS_NO_ENERGY, STATUS_OUTPUT_FULL, STATUS_HELD -> SiGuiTheme.BAD;
            default -> SiGuiTheme.WARN;
        };
    }

    /** Time while it runs and the UU lasts for this copy, else how far it is. */
    private Component progress() {
        boolean runs = menu.status.get() == STATUS_REPLICATING || menu.status.get() == STATUS_READY;
        if (!runs) return Component.literal(String.format(Locale.ROOT, "%.1f%%", menu.progress.get() / 100.0));
        if (menu.queue() != null && menu.queue().row() != NETWORK_ROW && available() + 0.05 < unpaid()) return Component.translatable(K + "short");
        return time(Math.max(1, unpaid() * 10 / menu.getSpeed()));
    }

    /** The line below the buttons: what the queue needs, or the speed. */
    private Component total() {
        Need need = need();
        if (settings) return Component.translatable(K + (network().priority() < 0 ? "ae.low" : network().priority() > 0 ? "ae.high" : "ae.same"));
        if (picking) return Component.translatable(K + (noEnd ? "endless.hint" : "count.range"), ReplicationQueue.MAX_COUNT);
        double missing = need.mb() - available();
        if (need.mb() <= 0) return Component.translatable(K + "speed", String.format(Locale.ROOT, "%.2f", menu.getSpeed()), Quantity.exact(menu.power.get()));
        if (missing > 0.05) return Component.translatable(K + "missing", UuFormat.mb(need.mb() / 1000), UuFormat.mb(missing / 1000));
        return Component.translatable(K + (need.endless() > 0 ? "total.counted" : "total"), UuFormat.mb(need.mb() / 1000), time(need.ticks()));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        VanillaFrame.panel(g, x, y, imageWidth, imageHeight);
        for (Slot slot : menu.slots)
            if (slot.x >= 0 && slot.x < imageWidth && (slot.y >= ReplicatorElcMenu.BOTTOM_Y || slot.x <= ReplicatorElcMenu.CELL_X)) VanillaFrame.slot(g, x + slot.x - 1, y + slot.y - 1);
        VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, menu.energy.get() / (double) Math.max(1, menu.maxEnergy.get()));
        if (listing()) picker(g, x, y, mouseX, mouseY);
        else {
            chamber(g, x, y, UuMachineArt.time(partialTick));
            list(g, x, y, mouseX, mouseY);
        }
        boolean warn = settings ? network().priority() >= 0 : !picking && need().mb() - available() > 0.05 || picking && noEnd;
        drawFitted(g, font, total(), x + 8, y + TOTAL_Y, 160, warn ? SiGuiTheme.WARN : SiGuiTheme.DIM, false);
    }

    /** Whether a copy runs now. */
    private boolean running() { return menu.status.get() == STATUS_REPLICATING; }

    /**
     * 0.1.11.264: the machine. UU-matter flows from the tank into the chamber, where the lattice of the block lights up and the
     * item grows from below; the lamps beside it: power, UU-matter, output, AE2. The current copy is named on the right.
     */
    private void chamber(GuiGraphics g, int x, int y, double time) {
        int status = menu.status.get();
        boolean run = running();
        // the tank with its gauge
        MachineArt.steel(g, x + TANK_X - 2, y + TANK_Y - 2, TANK_W + 4, TANK_H + 4);
        VanillaFrame.inset(g, x + TANK_X, y + TANK_Y, TANK_W, TANK_H, 0xFF6E6E6E);
        int amount = menu.fluid.amount(), capacity = Math.max(1, menu.fluid.capacity());
        int level = amount <= 0 ? 0 : Math.max(1, (int) Math.min(TANK_H - 2, (long) amount * (TANK_H - 2) / capacity));
        if (level > 0) {
            VanillaFrame.fluid(g, x + TANK_X + 1, y + TANK_Y + TANK_H - 1 - level, TANK_W - 2, level, new FluidStack(mio_icif_fluids.UUMATTER.get(), 1000));
            if (run) for (int i = 0; i < 4; i++) {
                double q = (time * 0.35 + UuMachineArt.noise(i, 0)) % 1;
                int bx = x + TANK_X + 2 + (int) (UuMachineArt.noise(i, 3) * (TANK_W - 5)), by = y + TANK_Y + TANK_H - 1 - (int) (q * level);
                g.fill(bx, by, bx + 1 + i % 2, by + 1 + i % 2, UuMachineArt.UU_LIGHT);
            }
        }
        for (int k = 1; k <= 4; k++) g.fill(x + TANK_X + TANK_W - 4, y + TANK_Y + k * TANK_H / 5, x + TANK_X + TANK_W - 1, y + TANK_Y + k * TANK_H / 5 + 1, 0xFF282828);
        UuMachineArt.pipe(g, x + 45, x + CHAMBER_X - 1, y + 37, amount > 0 || menu.balanceTenths.get() > 0 ? UuMachineArt.UU_DARK : 0xFF788084, UuMachineArt.UU_LIGHT, run, time);
        // the chamber: the lattice behind, its four emitters, the item in front
        MachineArt.iron(g, x + CHAMBER_X - 2, y + CHAMBER_Y - 2, CHAMBER_W + 4, CHAMBER_H + 4);
        VanillaFrame.inset(g, x + CHAMBER_X, y + CHAMBER_Y, CHAMBER_W, CHAMBER_H, UuMachineArt.GLASS);
        ItemStack item = menu.queue() == null ? ItemStack.EMPTY : menu.queue().current();
        boolean copying = !item.isEmpty() && (run || menu.priceTenths.get() > 0 || status == STATUS_READY || status == STATUS_OUTPUT_FULL);
        int cx = x + CHAMBER_X + CHAMBER_W / 2, cy = y + CHAMBER_Y + CHAMBER_H / 2;
        UuMachineArt.lattice(g, cx, cy, CHAMBER_W / 2 - 2, CHAMBER_H / 2 - 1, run, time);
        for (int[] e : new int[][]{{1, 1}, {CHAMBER_W - 5, 1}, {1, CHAMBER_H - 5}, {CHAMBER_W - 5, CHAMBER_H - 5}}) {
            int ex = x + CHAMBER_X + e[0], ey = y + CHAMBER_Y + e[1];
            g.fill(ex, ey, ex + 4, ey + 4, 0xFFAAB2B6);
            g.fill(ex + 1, ey + 1, ex + 3, ey + 3, run ? UuMachineArt.CYAN : UuMachineArt.TEAL_DARK);
        }
        if (copying) {
            g.fill(cx - 17, cy - 17, cx + 17, cy + 17, 0xB81D2329);
            double progress = status == STATUS_OUTPUT_FULL || status == STATUS_READY && menu.progress.get() >= 10000 ? 1 : menu.progress.get() / 10000.0;
            UuMachineArt.build(g, item, cx - 16, cy - 16, 2, progress, run, UuMachineArt.GLASS, time);
            if (status == STATUS_NO_ENERGY || status == STATUS_REDSTONE || status == STATUS_REMOTE) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 450);
                g.fill(x + CHAMBER_X + 1, y + CHAMBER_Y + 1, x + CHAMBER_X + CHAMBER_W - 1, y + CHAMBER_Y + CHAMBER_H - 1, 0x80000000);
                g.pose().popPose();
            }
        } else {
            // the UU-matter orb of the block, waiting
            for (int j = -5; j <= 5; j++) {
                int w = (int) Math.round(Math.sqrt(30 - j * j));
                if (w > 0) g.fill(cx - w, cy + j, cx + w, cy + j + 1, j < -2 ? 0xFF8A2A8C : UuMachineArt.UU_DARK);
            }
            g.fill(cx - 3, cy - 4, cx - 1, cy - 2, 0xFFBEEBF2);
        }
        // the lamps
        MachineArt.iron(g, x + 105, y + 15, 8, 31);
        boolean uu = amount > 0 || menu.balanceTenths.get() > 0;
        UuMachineArt.lamp(g, x + 107, y + 18, 0xFFFFCF40, menu.energy.get() > 0);
        UuMachineArt.lamp(g, x + 107, y + 25, status == STATUS_NO_UU ? 0xFFF0552F : 0xFFE36BE3, status == STATUS_NO_UU ? ((int) (time * 3)) % 2 == 0 : uu);
        UuMachineArt.lamp(g, x + 107, y + 32, status == STATUS_OUTPUT_FULL ? 0xFFF0552F : 0xFF50D080, status == STATUS_OUTPUT_FULL || run);
        UuMachineArt.lamp(g, x + 107, y + 39, 0xFFA27BFF, menu.network() != null && menu.network().online());
        // what it makes
        int tx = x + TEXT_X, tw = x + 168 - tx;
        Component state = Component.translatable(K + "status." + statusKey(status));
        if (!copying) {
            drawFitted(g, font, state, tx, y + 18, tw, statusInk(status), false);
            if (rows().isEmpty()) drawFitted(g, font, Component.translatable(K + "idle"), tx, y + 28, tw, SiGuiTheme.DIM, false);
        } else {
            drawFitted(g, font, item.getHoverName(), tx, y + 17, tw, SiGuiTheme.INK, false);
            drawFitted(g, font, state, tx, y + 27, tw, statusInk(status), false);
            drawFitted(g, font, Component.literal(UuFormat.mb(menu.paidTenths.get() / 10000.0)), tx, y + 36, tw, SiGuiTheme.INK, false);
            drawFitted(g, font, Component.literal("/ " + UuFormat.mb(price()) + " mB"), tx, y + 45, tw, SiGuiTheme.DIM, false);
        }
        // the progress: UU-matter in segments
        Component left = copying ? progress() : Component.empty();
        int lw = Math.min(64, font.width(left)), bw = copying ? 160 - lw - 4 : 160, fill = copying ? (int) Math.round(bw * Math.min(1, menu.progress.get() / 10000.0)) : 0;
        g.fill(x + 8, y + STRIP_Y, x + 8 + bw, y + STRIP_Y + 3, VanillaFrame.SLOT);
        if (fill > 0) {
            g.fill(x + 8, y + STRIP_Y, x + 8 + fill, y + STRIP_Y + 3, UuMachineArt.UU);
            g.fill(x + 8, y + STRIP_Y, x + 8 + fill, y + STRIP_Y + 1, UuMachineArt.UU_LIGHT);
        }
        for (int i = 4; i < bw; i += 5) g.fill(x + 8 + i, y + STRIP_Y, x + 9 + i, y + STRIP_Y + 3, VanillaFrame.PANEL);
        if (copying) drawFittedRight(g, font, left, x + 168, y + STRIP_Y - 3, 64, SiGuiTheme.DIM, false);
    }

    /** The price of the current copy in buckets: that of its row, as the menu's numbers are cut to 0.1 mB. */
    private double price() {
        if (menu.queue() != null) for (Row row : rows()) if (row.id() == menu.queue().row() && row.price() > 0) return row.price() * (row.network() ? row.total() : 1);
        return menu.priceTenths.get() / 10000.0;
    }

    private void list(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        VanillaFrame.inset(g, x + WIN_X, y + LIST_Y, WIN_W, LIST_H, WIN_FILL);
        List<Row> rows = rows();
        int left = x + WIN_X + 1, top = y + LIST_Y + 1, width = WIN_W - 2;
        if (rows.isEmpty()) {
            int ty = top + 4;
            for (FormattedCharSequence line : font.split(Component.translatable(K + "empty"), width - 8)) {
                g.drawString(font, line, left + 3, ty, SiGuiTheme.DIM, false);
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
            if (menu.queue() != null && row.id() == menu.queue().row()) {
                // how far the row is: its copies made and the current one
                double share = row.network() ? menu.progress.get() / 10000.0
                    : row.endless() ? menu.progress.get() / 10000.0 : (row.made() + menu.progress.get() / 10000.0) / Math.max(1, row.total());
                g.fill(left, ry + ROW - 2, right + 1, ry + ROW, 0xFFA7ADB6);
                g.fill(left, ry + ROW - 2, left + (int) Math.round((right + 1 - left) * Math.min(1, share)), ry + ROW, row.network() ? 0xFF4F3486 : UuMachineArt.UU);
            }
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
            drawFittedRight(g, font, end, right - 2, ry + 4, 56, out ? SiGuiTheme.BAD : SiGuiTheme.INK, false);
            if ((row.builder() || row.network()) && !out) {
                Component tag = row.network() ? Component.literal("AE") : Component.translatable(K + "builder");
                int tagWidth = Math.min(34, font.width(tag));
                tail -= tagWidth + 4;
                drawFitted(g, font, tag, tail, ry + 4, 34, row.network() ? AE : SiGuiTheme.WARN, false);
            }
            drawFitted(g, font, row.item().getHoverName(), left + 20, ry + 4, tail - left - 24, out ? SiGuiTheme.DIM : SiGuiTheme.INK, false);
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
        SiButton.back(g, bx, by, BACK, over);
        Component title = Component.translatable(K + (!settings ? "choose" : !network().enabled() ? "ae.not_allowed" : network().online() ? "ae.online" : "ae.offline"));
        drawFitted(g, font, title, bx + BACK + 3, by + 2, WIN_W - BACK - 12, !settings || !network().enabled() ? SiGuiTheme.INK : network().online() ? SiGuiTheme.GOOD : SiGuiTheme.BAD, false);
        List<Pattern> all = patterns();
        if (all.isEmpty()) {
            int ty = y + GRID_Y + 3;
            for (FormattedCharSequence line : font.split(Component.translatable(K + (menu.patterns() == null ? "loading" : "no_patterns")), WIN_W - 10)) {
                g.drawString(font, line, x + WIN_X + 5, ty, SiGuiTheme.DIM, false);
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
                    g.fill(sx + 11 + k, sy + 2 + k, sx + 12 + k, sy + 3 + k, SiGuiTheme.BAD);
                    g.fill(sx + 15 - k, sy + 2 + k, sx + 16 - k, sy + 3 + k, SiGuiTheme.BAD);
                }
                g.pose().popPose();
            }
        }
        if (gridRows() > GRID_ROWS) scrollBar(g, x + GRID_X + COLS * PITCH + 2, y + GRID_Y, GRID_ROWS * PITCH, gridScroll, GRID_ROWS, gridRows());
        if (settings) {
            drawFitted(g, font, Component.translatable(K + "ae.choose"), x + WIN_X + 4, y + GRID_Y + GRID_ROWS * PITCH + 4, WIN_W - 8, SiGuiTheme.DIM, false);
            priorityLine(g, x, y);
            return;
        }
        if (index < 0) return;
        Pattern p = all.get(index);
        int left = x + WIN_X + 4, ty = y + GRID_Y + GRID_ROWS * PITCH + 4, w = WIN_W - 8;
        drawFitted(g, font, p.item().getHoverName(), left, ty, w, SiGuiTheme.INK, false);
        if (p.price() <= 0) {
            drawFitted(g, font, Component.translatable(S + "no_price"), left, ty + 11, w, SiGuiTheme.BAD, false);
            return;
        }
        double ticks = Math.max(1, UuCopyCost.steps(p.price()) / menu.getSpeed());
        drawFitted(g, font, Component.translatable(K + "each", UuFormat.mb(p.price()), time(ticks)), left, ty + 11, w, SiGuiTheme.DIM, false);
        long n = noEnd ? 1 : count.value();
        drawFitted(g, font, noEnd ? Component.translatable(K + "each.eu", UuFormat.eu(p.eu()))
            : Component.translatable(K + "all", UuFormat.mb(p.price() * n), UuFormat.eu(p.eu() > Long.MAX_VALUE / n ? Long.MAX_VALUE : p.eu() * n)), left, ty + 22, w, SiGuiTheme.INK, false);
    }

    private void priorityLine(GuiGraphics g, int x, int y) {
        drawFitted(g, font, Component.translatable(K + "ae.priority"), x + WIN_X + 4, y + PRIORITY_Y + 3, 46, SiGuiTheme.INK, false);
        String value = String.valueOf(network().priority());
        g.drawString(font, value, x + 124 - font.width(value) / 2, y + PRIORITY_Y + 3, SiGuiTheme.INK, false);
    }

    /** The little pictures on the buttons, and Endless pressed in. */
    private void buttonPictures(GuiGraphics g) {
        if (settings) {
            sign(g, lower, false);
            sign(g, higher, true);
            if (network().enabled()) g.renderOutline(allow.getX(), allow.getY(), allow.getWidth(), BAR_H, SiGuiTheme.GOOD);
            return;
        }
        if (!picking) {
            arrow(g, up, -1);
            arrow(g, down, 1);
            int cx = remove.getX() + remove.getWidth() / 2, cy = remove.getY() + BAR_H / 2, ink = remove.active ? SiGuiTheme.BAD : 0xFF6E6E6E;
            for (int i = -2; i <= 2; i++) {
                g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, ink);
                g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, ink);
            }
            return;
        }
        sign(g, less, false);
        sign(g, more, true);
        if (noEnd) g.renderOutline(endless.getX(), endless.getY(), endless.getWidth(), BAR_H, SiGuiTheme.WARN);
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
    public void spots(Pointer.Spots out) {
        super.spots(out);
        out.scan(WIN_X, LIST_Y, WIN_W, VISIBLE * ROW + 2, this::rowAt).scan(GRID_X, GRID_Y, COLS * PITCH, GRID_ROWS * PITCH, this::patternAt);
        if (listing()) out.add(WIN_X + 2, TOP_Y + 2, BACK, BACK);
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
                UiSound.play(row >= 0 ? mio_icif_sounds.UI_SELECT : pattern >= 0 ? settings ? mio_icif_sounds.UI_TOGGLE : mio_icif_sounds.PATTERN_PICK
                    : mio_icif_sounds.UI_CANCEL);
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
        if (picking && count.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            confirm();
            return true;
        }
        if (Fields.key(this, key, scan, modifiers)) return true;
        if (listing() && key == GLFW.GLFW_KEY_ESCAPE) {
            pick(false);
            return true;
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
            tip.add(Component.translatable("gui.mio_icif.pump.tip.energy", menu.energy.get(), menu.maxEnergy.get()).getVisualOrderText());
            tip.add(speedLine().getVisualOrderText());
        } else if (in(mouseX, mouseY, TANK_X, TANK_Y, TANK_W, TANK_H)) {
            tip.add(mio_icif_fluids.UUMATTER.get().getFluidType().getDescription().getVisualOrderText());
            tip.add(Component.literal(String.format(Locale.ROOT, "%,d / %,d mB", menu.fluid.amount(), menu.fluid.capacity())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            if (menu.balanceTenths.get() > 0) balance(tip);
        } else if (!listing() && in(mouseX, mouseY, 105, 15, 8, 31)) {
            for (String key : new String[]{"lamp.power", "lamp.uu", "lamp.output", "lamp.ae"}) add(tip, key);
        } else if (settings && in(mouseX, mouseY, WIN_X, TOP_Y, WIN_W, 14)) add(tip, !network().enabled() ? "ae.not_allowed.hint" : network().online() ? "ae.online.hint" : "ae.offline.hint");
        else if (!listing() && in(mouseX, mouseY, CHAMBER_X - 2, TOP_Y, 168 - CHAMBER_X, STRIP_Y + 3 - TOP_Y)) currentTip(tip);
        else if (!listing() && in(mouseX, mouseY, 8, TOTAL_Y - 1, 160, 10)) {
            tip.addAll(font.split(total(), 200));
            if (need().mb() > 0) tip.addAll(font.split(Component.translatable(K + "total.hint").withStyle(ChatFormatting.GRAY), 200));
        }
        if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }

    private void add(List<FormattedCharSequence> tip, String key) { tip.addAll(font.split(Component.translatable(K + key), 200)); }

    private Component speedLine() {
        return Component.translatable(K + "speed", String.format(Locale.ROOT, "%.2f", menu.getSpeed()), Quantity.exact(menu.power.get())).withStyle(ChatFormatting.GRAY);
    }

    private void balance(List<FormattedCharSequence> tip) {
        tip.addAll(font.split(Component.translatable(K + "tip.balance", UuFormat.mb(menu.balanceTenths.get() / 10000.0)).withStyle(ChatFormatting.GRAY), 200));
    }

    private void slotTip(List<FormattedCharSequence> tip, Slot slot) {
        if (slot.x == ReplicatorElcMenu.LEFT_X && slot.y == ReplicatorElcMenu.UU_CELL_Y) add(tip, "slot.uu");
        else if (slot.x == ReplicatorElcMenu.MEMORY_X && slot.y == ReplicatorElcMenu.BOTTOM_Y) add(tip, "slot.memory");
    }

    private void currentTip(List<FormattedCharSequence> tip) {
        int status = menu.status.get();
        ItemStack item = menu.queue() == null ? ItemStack.EMPTY : menu.queue().current();
        if (!item.isEmpty()) tip.addAll(font.split(item.getHoverName(), 200));
        tip.add(Component.translatable(K + "status." + statusKey(status)).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (status == STATUS_PAUSED || status == STATUS_PATTERN_PAUSED || status == STATUS_HELD || status == STATUS_NO_UU || status == STATUS_NO_PATTERN)
            tip.addAll(font.split(Component.translatable(K + "detail." + statusKey(status)).withStyle(ChatFormatting.GRAY), 200));
        if (menu.priceTenths.get() > 0 && !item.isEmpty()) tip.add(Component.translatable(K + "tip.paid", UuFormat.mb(menu.paidTenths.get() / 10000.0),
            UuFormat.mb(price())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (menu.balanceTenths.get() > 0) balance(tip);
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
            Component.translatable(K + "overclock.energy", Quantity.exact(eu)));
    }
}
