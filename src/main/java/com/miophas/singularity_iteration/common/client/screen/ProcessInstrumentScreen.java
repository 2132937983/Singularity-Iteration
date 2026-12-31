package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * The window of a processing machine (docs/gui_processing_machines.md): 176 x 240, the machine at work on top with its slots in
 * it where the machine takes and gives ({@link MergedSlots}), its running figures under it, the player's inventory below.
 *
 * <p>0.1.11.455 (PROJECT DYNAMO): the machine stands in the room of its age ({@link Bay}) and moves as the server says that it
 * works ({@link Motion}); the power meter, the time left and the energy of an operation are the server's {@link RunReport}
 * ({@link RunPanel}), the same figures as in Jade, the EU meter and the energy terminal.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public abstract class ProcessInstrumentScreen<T extends ProcessingMenu<?>> extends mio_icif_screen<T> {

    /** RGB (no alpha) for text. */
    public static final int INK = SiGuiTheme.INK, DIM = SiGuiTheme.DIM, RED = SiGuiTheme.BAD, GREEN = SiGuiTheme.GOOD, TEXT = ReadoutPanel.TEXT, MUTED = ReadoutPanel.MUTED;
    public static final int W = 176, H = 240;
    protected static final String K = "gui.mio_icif.process.";
    /** The headline (twice the vanilla font) with its side text, the power meter, the lines under it, an icon button. */
    public static final int HEAD_Y = 100, SIDE_Y = 104, METER_Y = 117, LINE_Y = 128, LINE_H = 10, LINES = 3, ICON = 11;
    /** The machine's room (panel coordinates): under the title, over the headline. */
    public static final int ART_X = 4, ART_Y = 15, ART_W = W - 8, ART_H = 84;

    /** How the machine moves; the synced figures drive it. */
    protected final Motion motion = new Motion();
    private double meter = -1;
    private long lastNanos;

    protected ProcessInstrumentScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    /** Seconds since the last frame (for the moving parts), at most a tenth of a second. */
    private float frameSeconds() {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0 : Math.min(0.1F, (now - lastNanos) / 1e9F);
        lastNanos = now;
        return dt;
    }

    // ---- what a machine says ------------------------------------------------------------------------------------------------

    /** The room it stands in. */
    protected abstract Bay.Era era();

    /** Draws the machine in panel coordinates, one cell a GUI pixel; the slot frames are drawn over it. */
    protected abstract void machine(Rig r, Motion m);

    /** Textures over the machine (fluids), at the panel's corner (x, y); the canvas cannot hold them. */
    protected void overMachine(GuiGraphics g, int x, int y) { }

    /** The large first readout (state, speed or temperature) and its colour (RGB). */
    protected abstract Component headline();
    protected abstract int headlineColour();

    /** A bar beside the headline (0..1, e.g. a rotor speed), or negative for none. */
    protected float headlineBar() { return -1; }

    /** A red mark on that bar (0..1), or negative for none. */
    protected float headlineBarMarker() { return -1; }

    /** The machine's own figures: the lines under the power meter, at most two; the time and the energy follow by themselves. */
    protected abstract List<Component> readouts();

    /** The status code ({@link ProcessStatus}). */
    protected abstract int status();

    /** The stored share of the buffer (0..1) for the energy bolt. */
    protected double energyFraction() {
        long e = Integer.toUnsignedLong(menu.energy.get()), cap = Math.max(1, Integer.toUnsignedLong(menu.maxEnergy.get()));
        return (double) e / cap;
    }

    /** How many icon buttons stand in the column at the upper right corner of the room. */
    protected int buttonCount() { return 0; }

    /** The icon buttons ({@link #iconButton} and the like). */
    protected void drawExtras(GuiGraphics g, int mouseX, int mouseY) { }

    /** The hover text at panel position (rx, ry) of the room (a tank, a part), or null. */
    protected @Nullable List<Component> partTooltip(int rx, int ry) { return null; }

    /** The operation's progress (0..1), as the arrow shows it. */
    protected final double progress() {
        int max = menu.maxProgress.get();
        return max > 0 ? Math.max(0, Math.min(1, (double) menu.progress.get() / max)) : 0;
    }

    protected final boolean running() { return status() == ProcessStatus.RUNNING; }

    // ---- where things are ---------------------------------------------------------------------------------------------------

    protected int boltX() { return MergedSlots.BOLT_X; }
    protected int boltY() { return MergedSlots.BOLT_Y; }
    protected abstract int arrowX();
    protected abstract int arrowY();

    @Override protected int[] recipeArea() { return new int[]{arrowX(), arrowY(), 22, 15}; }
    /** Whether panel position (rx, ry) is on a progress arrow (the induction furnace has two). */
    protected boolean overArrow(int rx, int ry) { return inside(rx, ry, arrowX(), arrowY(), 22, 15); }

    /** Where icon button {@code index} goes (panel coordinates): a column at the upper right corner, the highest index on top. */
    protected int iconButtonX(int index) { return W - 23; }
    protected int iconButtonY(int index) { return 19 + Math.max(0, buttonCount() - 1 - index) * (ICON + 2); }

    protected static boolean batterySlot(Slot slot) { return slot.x == MergedSlots.BATTERY_X && slot.y == MergedSlots.BATTERY_Y; }

    protected static ItemStack itemOf(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    /**
     * 0.1.11.143: the ghost item of an empty machine slot (what goes there), or empty; by default the battery slot's. 0.1.11.151:
     * else the item of the slot's type (the base screen draws it, as a silhouette).
     */
    @Override
    protected ItemStack slotGhost(Slot slot) {
        return batterySlot(slot) ? itemOf("mio_icif:normal/item_chargebat_lev0") : super.slotGhost(slot);
    }

    /** 0.1.11.143: the hover text of an empty machine slot, or null; by default the battery slot's. */
    protected Component slotHint(Slot slot) {
        return batterySlot(slot) ? Component.translatable(K + "slot.battery") : null;
    }

    /** 0.1.11.142: whether a machine slot is drawn (a slot the current mode does not use can hide, frame and all). */
    @Override
    protected boolean slotShown(Slot slot) { return true; }

    /** The text on the right of the headline: operations a second when there are several a tick, the progress, else why it stands. */
    protected Component side() {
        int code = status();
        if (code != ProcessStatus.RUNNING) return statusText(code);
        if (menu.parallelPerSecond.get() > 0)   // 0.1.11.286: several operations a tick
            return Component.translatable(K + "parallel", menu.parallelLastTick.get(), Quantity.exact(menu.parallelPerSecond.get()));
        return Component.literal(Quantity.percent(menu.progress.get(), menu.maxProgress.get()));
    }

    /** The status beside the headline says it. */
    @Override
    protected boolean tellsWaits() { return false; }

    /** "Running", or the cause of the stop in the words that Jade and the strip above the window use. */
    private static Component statusText(int code) {
        MachineProblem.Cause cause = ProcessStatus.cause(code);
        return cause == null ? Component.translatable(K + "status.running") : ProblemText.title(cause);
    }

    @Override
    protected boolean calmChrome() { return true; }

    // ---- drawing ------------------------------------------------------------------------------------------------------------

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        panelButtons.clear();
        float dt = frameSeconds();
        RunReport run = runReport();
        int code = status();
        boolean on = code == ProcessStatus.RUNNING;
        motion.step(dt, on, run == null ? 1 : run.load(), progress(), run == null ? 0 : run.momentum(), ProcessStatus.isFault(code));
        motion.limited = on && run != null && run.limited();
        double share = !on ? 0 : run == null ? -1 : RunPanel.share(run);
        meter = share < 0 ? meter : meter < 0 ? share : meter + (share - meter) * Math.min(1, dt * 6);

        VanillaFrame.panel(g, x, y, W, H);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        var canvas = Bay.canvas(era(), ART_X, ART_Y, ART_W, ART_H, motion.drive);
        machine(new Rig(canvas), motion);
        canvas.draw(g);
        g.pose().popPose();
        overMachine(g, x, y);
        VanillaFrame.bolt(g, x + boltX(), y + boltY(), energyFraction());
        arrows(g, x, y);
        for (Slot s : menu.slots) {
            if (s.x < 0 || s.x > W || !slotShown(s)) continue;   // docked upgrade slots are drawn by the dock
            VanillaFrame.slot(g, x + s.x - 1, y + s.y - 1);
        }
        drawExtras(g, mouseX, mouseY);
        figures(g, x, y, run);
    }

    protected void arrows(GuiGraphics g, int x, int y) { VanillaFrame.arrow(g, x + arrowX(), y + arrowY(), progress()); }

    /** The headline with its side text, the power meter, the lines. */
    private void figures(GuiGraphics g, int x, int y, @Nullable RunReport run) {
        int left = x + 8, right = x + W - 8, code = status();
        Component head = headline(), side = side();
        int sideColour = code == ProcessStatus.RUNNING ? INK : ProcessStatus.isFault(code) ? RED : DIM;
        cutLines.clear();
        // the headline is never cut for the side text: what does not fit beside it goes down as the first line
        boolean sideBelow = 2 * font.width(head) + 8 + font.width(side) > right - left;
        head = fit(head, (right - left) / 2);
        VanillaFrame.bigText(g, head, left, y + HEAD_Y, headlineColour());
        int headEnd = left + 2 * font.width(head), sideX = sideBelow ? right : right - font.width(side);
        if (!sideBelow) g.drawString(font, side, sideX, y + SIDE_Y, sideColour, false);
        float hb = headlineBar();
        if (hb >= 0 && sideX - headEnd > 24) {
            int bx = headEnd + 6, bw = sideX - 6 - bx;
            VanillaFrame.flatBar(g, bx, y + SIDE_Y, bw, hb);
            float mark = headlineBarMarker();
            if (mark >= 0) {
                int mx = bx + Math.round((bw - 1) * Math.min(1, mark));
                g.fill(mx, y + SIDE_Y - 1, mx + 1, y + SIDE_Y + 8, 0xFF000000 | RED);
            }
        }
        RunPanel.meter(g, font, left, y + METER_Y, right - left, meter, motion.warm, run);
        List<Component> lines = new ArrayList<>(readouts());
        Component time = run == null ? null : RunPanel.line(run, font, W - 16);
        if (time != null) lines.add(time);
        if (sideBelow) lines.add(0, side);
        int ty = y + LINE_Y;
        for (int n = 0; n < Math.min(LINES, lines.size()); n++) {
            Component c = lines.get(n), shown = fit(c, W - 16);
            g.drawString(font, shown, left, ty, sideBelow && n == 0 ? sideColour : n == (sideBelow ? 1 : 0) ? TEXT : MUTED, false);
            if (shown != c) cutLines.add(new CutLine(left - x, ty - y, font.width(shown), c));   // 0.1.11.180
            ty += LINE_H;
        }
    }

    // ---- icons --------------------------------------------------------------------------------------------------------------

    /**
     * 0.1.11.141: a small icon button that sends menu button {@code id}; {@code icon}: 7 rows of 7 ('#' drawn), so every icon has
     * the same size. Call it from {@link #drawExtras} every frame.
     */
    public static final String[] ICON_XP = {"..###..", ".#...#.", "#..#..#", "#.###.#", "#..#..#", ".#...#.", "..###.."},
        ICON_FLAME = {"..#....", "..##...", ".###.#.", ".######", "###.###", "##...##", ".#####."},
        ICON_LOCK = {"..###..", ".#...#.", ".#...#.", "#######", "###.###", "###.###", "#######"};
    public static final String[] ICON_CYCLE = {"..###.#", ".#...##", "#...###", "#......", "#.....#", ".#...#.", "..###.."},
        ICON_SWAP = {".....#.", "#######", ".....#.", ".......", ".#.....", "#######", ".#....."};

    protected void iconButton(GuiGraphics g, int index, String[] icon, boolean on, int id, int mouseX, int mouseY, List<Component> tooltip) {
        icon(g, index, icon, on ? 0xFF6B7176 : 0, on, mouseX, mouseY);
        panelButtons.add(new PanelButton(iconButtonX(index), iconButtonY(index), ICON, ICON, id, Kind.PRESS, tooltip));
    }

    /** 0.1.11.451: an icon that switches something on and off; it sounds as every switch. */
    protected void iconSwitch(GuiGraphics g, int index, String[] icon, boolean on, int id, int mouseX, int mouseY, List<Component> tooltip) {
        icon(g, index, icon, on ? 0xFF6B7176 : 0, on, mouseX, mouseY);
        panelButtons.add(new PanelButton(iconButtonX(index), iconButtonY(index), ICON, ICON, id, Kind.SWITCH, tooltip));
    }

    /** 0.1.11.446: an icon that goes through the choices of setting {@code setting} ({@code MachineMenu#stepped}); the tooltip says how. */
    protected void iconChoice(GuiGraphics g, int index, String[] icon, int setting, int mouseX, int mouseY, List<Component> tooltip) {
        icon(g, index, icon, 0, false, mouseX, mouseY);
        List<Component> all = new ArrayList<>(tooltip);
        all.add(Steps.choiceHint().copy().withStyle(ChatFormatting.DARK_GRAY));
        panelButtons.add(new PanelButton(iconButtonX(index), iconButtonY(index), ICON, ICON, setting, Kind.CHOICE, all));
    }

    /** 0.1.11.446: an icon whose work cannot be undone: it turns red and asks for a second click. */
    protected void iconQuestion(GuiGraphics g, int index, String[] icon, int id, int mouseX, int mouseY, List<Component> tooltip) {
        boolean asked = twice.asks(id);
        icon(g, index, icon, asked ? SiGuiTheme.BAD : 0, asked, mouseX, mouseY);
        List<Component> all = new ArrayList<>(tooltip);
        all.add(Component.translatable("gui.mio_icif.control." + (asked ? "again" : "asks")).withStyle(asked ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
        panelButtons.add(new PanelButton(iconButtonX(index), iconButtonY(index), ICON, ICON, id, Kind.QUESTION, all));
    }

    /** The picture on {@code back} (0: none, lighter under the mouse), white when {@code lit}. */
    private void icon(GuiGraphics g, int index, String[] icon, int back, boolean lit, int mouseX, int mouseY) {
        int bx = iconButtonX(index), by = iconButtonY(index);   // 0.1.11.175: a merged screen places them
        boolean hover = inside(mouseX - leftPos, mouseY - topPos, bx, by, ICON, ICON);
        VanillaFrame.inset(g, leftPos + bx - 1, topPos + by - 1, ICON + 2, ICON + 2, VanillaFrame.PANEL);
        if (hover || back != 0) g.fill(leftPos + bx, topPos + by, leftPos + bx + ICON, topPos + by + ICON, back != 0 ? back : 0x60FFFFFF);
        SiButton.picture(g, leftPos + bx + 2, topPos + by + 2, icon, lit ? 0xFFFFFFFF : 0xFF3C4245);
    }

    /** {@code c} cut to {@code maxW} pixels with an ellipsis. */
    protected Component fit(Component c, int maxW) {
        if (font.width(c) <= maxW) return c;
        return Component.literal(CutText.fit(font, c.getString(), maxW)).withStyle(c.getStyle());
    }

    // ---- 0.1.11.113: menu buttons drawn in the panel (flat, no outline) ----

    private enum Kind { PRESS, SWITCH, CHOICE, QUESTION }

    private record PanelButton(int x, int y, int w, int h, int id, Kind kind, List<Component> tooltip) {}

    /** 0.1.11.180: a readout line cut with an ellipsis (panel coordinates of what is drawn), with its whole text. */
    private record CutLine(int x, int y, int w, Component text) {}
    private final ArrayList<CutLine> cutLines = new ArrayList<>();
    private final ArrayList<PanelButton> panelButtons = new ArrayList<>();

    @Override
    public void spots(Pointer.Spots out) {
        super.spots(out);
        for (PanelButton b : panelButtons) out.add(b.x, b.y, b.w, b.h);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        PanelButton b = panelButton(mouseX, mouseY);
        if (b == null || b.kind != Kind.CHOICE && button != 0 || Steps.choice(button) == 0) return super.mouseClicked(mouseX, mouseY, button);
        switch (b.kind) {
            case PRESS, SWITCH -> press(b.id);
            case CHOICE -> step(b.id, Steps.choice(button));
            case QUESTION -> { if (twice.press(b.id)) press(b.id); }
        }
        UiSound.play(b.kind == Kind.SWITCH ? mio_icif_sounds.UI_TOGGLE : b.kind == Kind.CHOICE ? mio_icif_sounds.UI_SELECT : mio_icif_sounds.UI_CLICK);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        PanelButton b = scrollY == 0 ? null : panelButton(mouseX, mouseY);
        if (b == null || b.kind != Kind.CHOICE) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        UiSound.step();
        step(b.id, -Steps.wheel(scrollY));
        return true;
    }

    private @Nullable PanelButton panelButton(double mouseX, double mouseY) {
        for (PanelButton b : panelButtons) if (inside(mouseX - leftPos, mouseY - topPos, b.x, b.y, b.w, b.h)) return b;
        return null;
    }

    protected static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        Slot hs = hoveredSlot;   // 0.1.11.143: what goes in an empty machine slot
        if (hs != null && !hs.hasItem() && hs.y < HEAD_Y && hs.x >= 0 && hs.x <= W && menu.getCarried().isEmpty()) {
            Component hint = slotHint(hs);
            if (hint != null) { g.renderTooltip(font, hint, mouseX, mouseY); return; }
        }
        if (hs != null) return;   // 0.1.11.179: a slot says only its own text
        for (CutLine l : cutLines)   // 0.1.11.180: a readout cut to the narrow panel shows whole under the mouse
            if (inside(rx, ry, l.x, l.y - 1, l.w, 10)) { g.renderTooltip(font, l.text, mouseX, mouseY); return; }
        for (PanelButton b : panelButtons) {
            if (!b.tooltip.isEmpty() && inside(rx, ry, b.x, b.y, b.w, b.h)) {
                g.renderComponentTooltip(this.font, b.tooltip, mouseX, mouseY);
                return;
            }
        }
        RunReport run = runReport();
        if (run != null && inside(rx, ry, 8, METER_Y - 1, W - 16, LINE_Y - METER_Y)) {
            g.renderComponentTooltip(font, RunPanel.details(run, runLimit(run)), mouseX, mouseY);
            return;
        }
        List<Component> part = partTooltip(rx, ry);
        if (part != null) {
            g.renderComponentTooltip(this.font, part, mouseX, mouseY);
        } else if (overArrow(rx, ry)) {   // 0.1.11.120: the arrow is the progress
            g.renderComponentTooltip(this.font, withRecipes(List.of(Component.translatable(K + "tip.progress", menu.progress.get(), menu.maxProgress.get()))), mouseX, mouseY);
        } else if (inside(rx, ry, boltX() - 2, boltY() - 1, 13, 15)) {   // the bolt is the stored energy
            g.renderComponentTooltip(this.font, withPowerLines(List.of(Component.translatable(K + "tip.energy",
                Quantity.exact(Integer.toUnsignedLong(menu.energy.get())),
                Quantity.exact(Integer.toUnsignedLong(menu.maxEnergy.get()))))), mouseX, mouseY);
        }
    }

    protected static String f1(double v) { return String.format(Locale.ROOT, "%.1f", v); }
}
