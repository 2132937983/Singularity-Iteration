package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import org.jetbrains.annotations.Nullable;
import net.minecraft.ChatFormatting;
import com.miophas.singularity_iteration.common.client.screen.control.Steps;
import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.menu.base.ProcessingMenu;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.miophas.singularity_iteration.common.client.suit.PixelCanvas;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 0.1.11.110 (processing overhaul M3): the instrument screen of a processing machine, as set out in
 * {@code docs/gui_processing_machines.md}. 248 x 204: a paper-white instrument area on top (machine slots on the left, the
 * machine's own moving figure in the middle, a column of readouts on the right, progress and stored energy under it) and a
 * gray inventory area below. No outlines: the slots and bars are flat fills one shade darker than their ground. The colours
 * are the solar overhaul's (the pyranometer screen). A machine draws its figure and gives its readout lines.
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public abstract class ProcessInstrumentScreen<T extends ProcessingMenu<?>> extends mio_icif_screen<T> {

    // ---- the palette (see the spec) ----
    public static final int PAPER = 0xFFF4F6F4, GROUND = 0xFFC9CDCF, SLOT_PAPER = 0xFFD5DAD8, SLOT_GROUND = 0xFFA8ACB1,
        SHELL = 0xFFD5DAD8, CHAMBER = 0xFFE6E9E7, STEEL = SiGuiTheme.DIM, STEEL_LIGHT = 0xFFB9C1BF, TRACK = 0xFFE1E5E3;
    /** RGB (no alpha) for text. */
    public static final int INK = SiGuiTheme.INK, DIM = SiGuiTheme.DIM, BLUE = SiGuiTheme.ACCENT, AMBER = 0xD49A12, RED = SiGuiTheme.BAD, GREEN = SiGuiTheme.GOOD;
    public static final int W = 176, H = 240, SPLIT = 116;   // 0.1.11.180: the vanilla width (was 248)
    /** The figure's centre and the readout column. */
    public static final int FIG_X = 162, FIG_Y = 56, READ_X = 12, READ_W = 226, PROGRESS_Y = 112, ENERGY_Y = 112;
    /**
     * 0.1.11.118: the vanilla layout. The figure window and the readout window (outer edges), the furnace block on the left:
     * the energy bolt between the input and the battery, the progress arrow from the inputs to the outputs.
     */
    public static final int FIG_WIN_X = 82, FIG_WIN_Y = 17, FIG_WIN_W = 160, FIG_WIN_H = 78,
        READ_WIN_X = 8, READ_WIN_Y = 97, READ_WIN_W = 234, READ_WIN_H = 56, BOLT_X = 13, BOLT_Y = 39, ARROW_X = 32, ARROW_Y = 37;   // 0.1.11.141: the arrow centred between input (ends 27) and output (60), the bolt's centre of mass on the slot column
    /**
     * 0.1.11.120: the readouts in the vanilla font (one font pixel a GUI pixel): the headline row (headline, its bar, the
     * status on the right), then up to four lines; the buttons stack in a column on the right of the lines.
     */
    public static final int HEAD_Y = 101, LINE_Y = 112, LINE_H = 10, BUTTON_W = 76, BUTTON_H = 12, TEXT = ReadoutPanel.TEXT;
    protected static final String K = "gui.mio_icif.process.";
    /**
     * 0.1.11.141 (calm layout, docs/gui_processing_machines.md): the flat figure window, the muted third level of text, the
     * rows of the headline (twice the vanilla font), its right-hand text and the readout lines.
     */
    public static final int MUTED = ReadoutPanel.MUTED, CALM_HEAD_Y = 100, CALM_SIDE_Y = 104, CALM_LINE_Y = 122,
        CALM_LINE_H = 12, CALM_LINES = 3, ICON = 11;

    private long lastNanos;

    protected ProcessInstrumentScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = W;
        this.imageHeight = H;
    }

    /** Seconds since the last frame (for the moving parts), at most a tenth of a second. */
    protected final float frameSeconds() {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0 : Math.min(0.1F, (now - lastNanos) / 1e9F);
        lastNanos = now;
        return dt;
    }

    /** Draws the machine's figure around (cx, cy) in GUI coordinates. */
    protected abstract void drawFigure(GuiGraphics g, float cx, float cy, float dt);

    /** The large first readout (state, speed or temperature) and its colour (RGB). */
    protected abstract Component headline();
    protected abstract int headlineColour();

    /** A bar under the headline (0..1, e.g. a rotor speed), or negative for none. */
    protected float headlineBar() { return -1; }

    /** 0.1.11.112: a red mark on the headline bar (0..1, e.g. the pressure the next stroke needs), or negative for none. */
    protected float headlineBarMarker() { return -1; }

    /** 0.1.11.112: the stored share of the buffer (0..1) for the energy bar; by default from the synced energy. */
    protected double energyFraction() {
        long e = Integer.toUnsignedLong(menu.energy.get()), cap = Math.max(1, Integer.toUnsignedLong(menu.maxEnergy.get()));
        return (double) e / cap;
    }

    /** The readout lines under the headline (material, energy, the machine's own figures). */
    protected abstract List<Component> readouts();

    /** The energy of one operation, the power it takes and the time it needs at full power. */
    protected static Component energyLine(long eu, long perTick, long ticks) {
        return Component.translatable(K + "energy_line", Quantity.exact(eu), Quantity.exact(perTick), Quantity.ticks(ticks));
    }

    /** The status code ({@link ProcessStatus}). */
    protected abstract int status();

    /** Tooltip lines when the mouse is over the figure. */
    protected abstract List<Component> figureTooltip();

    /** 0.1.11.118: the figure's scale in its window (the figures were drawn for a radius of about 40). */
    protected float figureScale() { return 0.85F; }

    /** 0.1.11.120: how many buttons the screen stacks on the right of the readout lines (they get the column). */
    protected int buttonCount() { return 0; }

    /** 0.1.11.118: whether the furnace block (energy bolt, progress arrow) is drawn on the left. */
    protected boolean furnaceBlock() { return true; }

    /**
     * 0.1.11.141: the calm layout (the premium-feel review): a flat figure window and flat figure parts, no readout window,
     * the headline twice the font size with the progress or the stop reason beside it, at most three lines under it (the
     * first in the body colour, the rest muted), small icon buttons in the figure window, the title on the left and no lamp
     * or upgrade hint. 0.1.11.143: every processing machine uses it (the old layout stays behind this switch).
     */
    protected boolean calm() { return true; }

    /**
     * 0.1.11.175 (the merged layout, docs/gui_processing_machines.md): the machine draws itself on the panel with its slots in
     * the drawing ({@link #drawMerged}), instead of a separate figure window beside the furnace block on the left. The
     * headline, the readouts and the player's inventory stay as in the calm layout. A merged screen places its own energy
     * bolt and progress arrow ({@link #boltX} and the like), its icon buttons ({@link #iconButtonX}) and its hover texts
     * ({@link #mergedTooltip}). 0.1.11.178: each machine draws itself ({@link #drawMachine}) round its own slot layout
     * ({@link MergedSlots}), as the canner does: the input where the machine takes it, the output at the outlet.
     */
    protected boolean merged() { return true; }   // 0.1.11.176: every processing machine (the canner first, in 0.1.11.175)

    /**
     * 0.1.11.175: draws the merged machine at the panel's corner (x, y), before the slot frames; see {@link #merged}.
     * 0.1.11.178: the machine's own drawing ({@link #drawMachine}) in a pixel canvas over the panel's upper part, then the
     * energy bolt on the battery slot and the progress arrow to the output (the canner draws all of it itself).
     */
    protected void drawMerged(GuiGraphics g, int x, int y, float dt) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        FcsDraw.beginPixels(new PixelCanvas(ART_X, ART_Y, ART_W, ART_H, 0, 0, 1F,
            VanillaFrame.PANEL).flat());
        try {
            drawMachine(g, dt);
        } finally {
            FcsDraw.endPixels(g);
            g.pose().popPose();
        }
        VanillaFrame.bolt(g, x + boltX(), y + boltY(), energyFraction());
        VanillaFrame.arrow(g, x + arrowX(), y + arrowY(), progress());
    }

    /** 0.1.11.178: the area of the machine's drawing (panel coordinates): under the title, over the headline. */
    public static final int ART_X = 4, ART_Y = 15, ART_W = W - 8, ART_H = 84;

    /**
     * 0.1.11.178: draws the machine in panel coordinates, one unit a GUI pixel, with {@link MachineArt} and the {@link FcsDraw}
     * primitives (they go into a flat pixel canvas, later parts over earlier ones; textures cannot); its slots go where the
     * menu put them ({@link MergedSlots}) and their frames are drawn over it. {@code dt}: seconds since the last frame.
     */
    protected void drawMachine(GuiGraphics g, float dt) { }

    /** 0.1.11.178: the operation's progress (0..1), as the arrow shows it. */
    protected final double progress() {
        int max = menu.maxProgress.get();
        return max > 0 ? Math.max(0, Math.min(1, (double) menu.progress.get() / max)) : 0;
    }

    /** 0.1.11.176: the drawing's scale in the figure window (only the old layout draws the figure). */
    protected final float figScale() { return figureScale(); }

    /**
     * 0.1.11.178: the machine's body in a merged screen (panel x, y, w, h), where the mouse shows {@link #figureTooltip}, or
     * null for none.
     */
    protected int[] machineBody() { return null; }

    /**
     * 0.1.11.175: the hover text at panel position (rx, ry) of a merged screen (a tank, a part), or null. By default the
     * machine's text over its body ({@link #machineBody}).
     */
    protected List<Component> mergedTooltip(int rx, int ry) {
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the how-it-works text over the machine's body is hidden for now
        // int[] b = machineBody();
        // return b != null && inside(rx, ry, b[0], b[1], b[2], b[3]) ? figureTooltip() : null;
        return null;
    }

    /** 0.1.11.175: where the energy bolt and the progress arrow are (panel coordinates; their hover texts follow). */
    protected int boltX() { return merged() ? MergedSlots.BOLT_X : BOLT_X; }
    protected int boltY() { return merged() ? MergedSlots.BOLT_Y : BOLT_Y; }
    protected int arrowX() { return ARROW_X; }
    protected int arrowY() { return ARROW_Y; }

    /** 0.1.11.178: whether panel position (rx, ry) is on a progress arrow (the induction furnace has two). */
    @Override protected int[] recipeArea() { return new int[]{arrowX(), arrowY(), 22, 15}; }
    protected boolean overArrow(int rx, int ry) { return inside(rx, ry, arrowX(), arrowY(), 22, 15); }

    /**
     * 0.1.11.175: where icon button {@code index} goes (panel coordinates). 0.1.11.178: in a merged screen a column at the
     * upper right corner of the panel, the highest index on top; else the top right corner of the old figure window.
     */
    protected int iconButtonX(int index) {
        return merged() ? W - 23 : FIG_WIN_X + FIG_WIN_W - 2 - (index + 1) * (ICON + 1) + 1;
    }
    protected int iconButtonY(int index) {
        return merged() ? 19 + Math.max(0, buttonCount() - 1 - index) * (ICON + 2) : FIG_WIN_Y + 2;
    }

    /** 0.1.11.143: the battery slot of the furnace block (lower left); 0.1.11.176: or of the merged screen. */
    protected static boolean batterySlot(Slot slot) {
        return slot.x == 10 && slot.y == 56 || slot.x == MergedSlots.BATTERY_X && slot.y == MergedSlots.BATTERY_Y;
    }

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

    /**
     * 0.1.11.142: a ghost of {@code stack} in an empty slot, as the vanilla armour and smithing slots show what goes there:
     * the item under a wash of the slot's grey. (sx, sy) is the slot's item position (GUI-relative).
     */
    protected void ghost(GuiGraphics g, ItemStack stack, int sx, int sy) {
        VanillaFrame.ghost(g, stack, leftPos + sx, topPos + sy);
    }

    /** 0.1.11.141: drawn after the pixel canvas (textures such as fluids, which the canvas would cover); (cx, cy) as in drawFigure. */
    protected void drawOverFigure(GuiGraphics g, float cx, float cy) { }

    /** 0.1.11.141: a figure coordinate {@code c + d} on the screen (the canvas scales the figure about its centre). */
    protected final int figPx(float c, float d) { return Math.round(c + d * figScale()); }   // 0.1.11.176: the merged window's scale

    /** 0.1.11.141: the text on the right of a calm headline: the progress while running, else the status. */
    protected Component calmSide() {
        int code = status();
        if (code == ProcessStatus.RUNNING && menu.parallelPerSecond.get() > 0)   // 0.1.11.286: several operations a tick
            return Component.translatable(K + "parallel", menu.parallelLastTick.get(),
                Quantity.exact(menu.parallelPerSecond.get()));
        if (code == ProcessStatus.RUNNING) {
            int max = menu.maxProgress.get();
            return Component.literal(Quantity.percent(menu.progress.get(), max));
        }
        return statusText(code);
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
    protected boolean calmChrome() { return calm(); }

    /** Optional extra drawing in the readout column (bars, buttons), below the readouts at {@code y}. */
    protected void drawExtras(GuiGraphics g, int x, int y, int mouseX, int mouseY) { }

    protected float u() { return WindRoseView.u(); }

    protected void text(GuiGraphics g, Component c, float x, float y, int rgb) {
        PumpCrossSection.text(g, c, x, y, rgb, u());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        panelButtons.clear();
        float dt = frameSeconds();
        // 0.1.11.118: the vanilla container look (docs/gui_processing_machines.md)
        VanillaFrame.panel(g, x, y, W, H);
        if (!calm()) {
            VanillaFrame.inset(g, x + FIG_WIN_X, y + FIG_WIN_Y, FIG_WIN_W, FIG_WIN_H, VanillaFrame.SLOT);
            VanillaFrame.inset(g, x + READ_WIN_X, y + READ_WIN_Y, READ_WIN_W, READ_WIN_H, PAPER);
        }
        if (merged()) drawMerged(g, x, y, dt);   // 0.1.11.175: the machine first, its slots on it
        for (Slot s : menu.slots) {
            if (s.x < 0 || s.x > W) continue;   // docked upgrade slots are drawn by the dock
            if (!slotShown(s)) continue;
            VanillaFrame.slot(g, x + s.x - 1, y + s.y - 1);
        }
        if (furnaceBlock() && !merged()) {
            VanillaFrame.bolt(g, x + BOLT_X, y + BOLT_Y, energyFraction());
            int max = menu.maxProgress.get();
            VanillaFrame.arrow(g, x + ARROW_X, y + ARROW_Y, max > 0 ? (double) menu.progress.get() / max : 0);
        }
        if (calm()) { renderCalm(g, x, y, dt, mouseX, mouseY); return; }
        // 0.1.11.118: the figure as pixel art, one cell a GUI pixel, inside its window
        FcsDraw.beginPixels(new PixelCanvas(x + FIG_WIN_X + 1, y + FIG_WIN_Y + 1,
            FIG_WIN_W - 2, FIG_WIN_H - 2, x + FIG_X, y + FIG_Y, figureScale()));
        try {
            drawFigure(g, x + FIG_X, y + FIG_Y, dt);
        } finally {
            FcsDraw.endPixels(g);
        }

        // 0.1.11.120: the readout window in the vanilla look and font
        VanillaFrame.inset(g, x + READ_WIN_X, y + READ_WIN_Y, READ_WIN_W, READ_WIN_H, VanillaFrame.PANEL);
        int left = x + READ_X, right = x + READ_WIN_X + READ_WIN_W - 4;
        int code = status();
        int colour = code == ProcessStatus.RUNNING ? GREEN : ProcessStatus.isFault(code) ? RED : TEXT;
        Component st = statusText(code);
        Component head = fit(headline(), READ_W / 2);
        int headEnd = left + font.width(head);
        st = fit(st, right - headEnd - 8);
        int stX = right - font.width(st);
        g.drawString(font, head, left, y + HEAD_Y, headlineColour(), false);
        g.drawString(font, st, stX, y + HEAD_Y, colour, false);
        float hb = headlineBar();
        if (hb >= 0 && stX - headEnd > 24) {
            int bx = headEnd + 6, bw = stX - 6 - bx;
            furnaceBar(g, bx, y + HEAD_Y, bw, 7, hb);   // 0.1.11.141: on the capitals' rows (was a row low)
            float mark = headlineBarMarker();
            if (mark >= 0) {
                int mx = bx + 1 + Math.round((bw - 2) * Math.min(1, mark));
                g.fill(mx, y + HEAD_Y, mx + 1, y + HEAD_Y + 9, 0xFF000000 | RED);
            }
        }
        int lineW = READ_W - (buttonCount() > 0 ? BUTTON_W + 4 : 0);
        int ty = y + LINE_Y;
        for (Component c : readouts()) {
            if (ty > y + LINE_Y + 3 * LINE_H) break;
            CutText.draw(g, font, c, left, ty, lineW, TEXT);
            ty += LINE_H;
        }
        drawExtras(g, right - BUTTON_W, y + LINE_Y - 1, mouseX, mouseY);
    }

    /** 0.1.11.141: the calm layout (see {@link #calm}). */
    private void renderCalm(GuiGraphics g, int x, int y, float dt, int mouseX, int mouseY) {
        if (!merged()) {   // 0.1.11.175: a merged screen drew its machine already (drawMerged)
            // 0.1.11.142: the figure window sunk into the panel like the slots (the vanilla look; the flat window read as a hole)
            VanillaFrame.inset(g, x + FIG_WIN_X, y + FIG_WIN_Y, FIG_WIN_W, FIG_WIN_H, VanillaFrame.SLOT);
            FcsDraw.beginPixels(new PixelCanvas(x + FIG_WIN_X + 1, y + FIG_WIN_Y + 1,
                FIG_WIN_W - 2, FIG_WIN_H - 2, x + FIG_X, y + FIG_Y, figureScale(), VanillaFrame.SLOT).flat());
            try {
                drawFigure(g, x + FIG_X, y + FIG_Y, dt);
            } finally {
                FcsDraw.endPixels(g);
            }
            drawOverFigure(g, x + FIG_X, y + FIG_Y);
        }

        int left = x + 8, right = x + W - 8;
        int code = status();
        Component side = calmSide();
        int sideColour = code == ProcessStatus.RUNNING ? INK : ProcessStatus.isFault(code) ? RED : DIM;
        // the headline is the main figure and is never cut for the side text: when both do not fit on the row, the side
        // text goes down as the first line (in its colour) and the headline gets the whole row
        Component head = headline();
        boolean sideBelow = 2 * font.width(head) + 8 + font.width(side) > right - left;
        if (sideBelow) head = fit(head, (right - left) / 2);
        else side = fit(side, W / 2);
        int sideX = sideBelow ? right : right - font.width(side);
        g.pose().pushPose();
        g.pose().translate(left, y + CALM_HEAD_Y, 0);
        g.pose().scale(2F, 2F, 1F);
        g.drawString(font, head, 0, 0, headlineColour(), false);
        g.pose().popPose();
        if (!sideBelow) g.drawString(font, side, sideX, y + CALM_SIDE_Y, sideColour, false);
        float hb = headlineBar();
        int headEnd = left + 2 * font.width(head);
        if (hb >= 0 && sideX - headEnd > 24) {
            int bx = headEnd + 6, bw = sideX - 6 - bx;
            VanillaFrame.flatBar(g, bx, y + CALM_SIDE_Y, bw, hb);
            float mark = headlineBarMarker();
            if (mark >= 0) {
                int mx = bx + Math.round((bw - 1) * Math.min(1, mark));
                g.fill(mx, y + CALM_SIDE_Y - 1, mx + 1, y + CALM_SIDE_Y + 8, 0xFF000000 | RED);
            }
        }
        int ty = y + CALM_LINE_Y, n = 0;
        List<Component> lines = new ArrayList<>(readouts());
        if (sideBelow) lines.add(0, side);
        cutLines.clear();
        for (Component c : lines) {
            if (n == CALM_LINES) break;
            int colour = sideBelow && n == 0 ? sideColour : n == (sideBelow ? 1 : 0) ? TEXT : MUTED;
            Component shown = fit(c, W - 16);
            g.drawString(font, shown, left, ty, colour, false);
            if (shown != c) cutLines.add(new CutLine(left - x, ty - y, font.width(shown), c));   // 0.1.11.180
            ty += CALM_LINE_H;
            n++;
        }
        drawExtras(g, right, y + CALM_LINE_Y, mouseX, mouseY);
        // 0.1.11.143: ghosts in the empty machine slots; 0.1.11.151: the base screen draws them (silhouettes), after this
    }

    /**
     * 0.1.11.141: a small flat icon button in the top right corner of the figure window (index 0 rightmost) that sends menu
     * button {@code id}; lighter under the mouse, dark when on. {@code icon}: 7 rows of 7 ('#' drawn), so every icon has
     * the same size (font glyphs such as the arrows come out in different sizes). Call it from {@link #drawExtras} every frame.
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
        if (hover || back != 0) g.fill(leftPos + bx, topPos + by, leftPos + bx + ICON, topPos + by + ICON, back != 0 ? back : 0x30FFFFFF);
        SiButton.picture(g, leftPos + bx + 2, topPos + by + 2, icon, lit ? 0xFFFFFFFF : 0xFF3C4245);
    }

    /** {@code c} cut to {@code maxW} pixels with an ellipsis. */
    protected Component fit(Component c, int maxW) {
        if (font.width(c) <= maxW) return c;
        return Component.literal(CutText.fit(font, c.getString(), maxW)).withStyle(c.getStyle());
    }

    /** 0.1.11.120: a bar like the furnace's: sunk grey track, filled white from the left. */
    protected static void furnaceBar(GuiGraphics g, int x, int y, int w, int h, double fraction) {
        VanillaFrame.inset(g, x, y, w, h, VanillaFrame.SLOT);
        int fill = (int) Math.round((w - 2) * Math.max(0, Math.min(1, fraction)));
        if (fill > 0) g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, VanillaFrame.LIGHT);
    }

    protected static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, int argb) {
        g.fill(x, y, x + w, y + h, TRACK);
        int fill = (int) Math.round(w * Math.max(0, Math.min(1, fraction)));
        if (fill > 0) g.fill(x, y, x + fill, y + h, argb);
    }

    /**
     * 0.1.11.120: a vanilla-like button: raised (white upper left, dark lower right) with dark text, lighter on hover;
     * pressed in (sunk, darker, white text) when on.
     */
    protected void button(GuiGraphics g, int x, int y, int w, int h, Component label, boolean on, boolean hover) {
        SiButton.draw(g, x, y, w, h, label, on, hover, true);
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

    /** Colour of a body at {@code celsius} (RGB with alpha): dark below 500 °C, then red, orange, yellow, pale yellow-white. */
    protected static int glow(double celsius) {
        double[][] stops = {{500, 0x5B, 0x68, 0x67}, {650, 0x8B, 0x1A, 0x10}, {850, 0xC8, 0x3A, 0x10}, {1050, 0xF0, 0x7A, 0x1C},
            {1300, 0xF8, 0xC0, 0x40}, {1600, 0xFF, 0xF0, 0xB8}};
        if (celsius <= stops[0][0]) return SiGuiTheme.DIM;
        for (int i = 1; i < stops.length; i++) {
            if (celsius <= stops[i][0]) {
                double t = (celsius - stops[i - 1][0]) / (stops[i][0] - stops[i - 1][0]);
                int r = (int) Math.round(stops[i - 1][1] + (stops[i][1] - stops[i - 1][1]) * t);
                int gr = (int) Math.round(stops[i - 1][2] + (stops[i][2] - stops[i - 1][2]) * t);
                int b = (int) Math.round(stops[i - 1][3] + (stops[i][3] - stops[i - 1][3]) * t);
                return 0xFF000000 | r << 16 | gr << 8 | b;
            }
        }
        return 0xFFFFF0B8;
    }

    protected static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        Slot hs = hoveredSlot;   // 0.1.11.143: what goes in an empty machine slot
        if (calm() && hs != null && !hs.hasItem() && hs.y <= FIG_WIN_Y + FIG_WIN_H && hs.x >= 0 && hs.x <= W && menu.getCarried().isEmpty()) {
            Component hint = slotHint(hs);
            if (hint != null) { g.renderTooltip(font, hint, mouseX, mouseY); return; }
        }
        // 0.1.11.179: a slot says only its own text (the item's tooltip); a merged machine's body holds slots (the press's
        // charge on its die) and its hover text was drawn over the item's
        if (hs != null) return;
        for (CutLine l : cutLines)   // 0.1.11.180: a readout cut to the narrow panel shows whole under the mouse
            if (inside(rx, ry, l.x, l.y - 1, l.w, 10)) { g.renderTooltip(font, l.text, mouseX, mouseY); return; }
        for (PanelButton b : panelButtons) {
            if (!b.tooltip.isEmpty() && inside(rx, ry, b.x, b.y, b.w, b.h)) {
                g.renderComponentTooltip(this.font, b.tooltip, mouseX, mouseY);
                return;
            }
        }
        List<Component> part = merged() ? mergedTooltip(rx, ry) : null;   // 0.1.11.175
        if (part != null) {
            g.renderComponentTooltip(this.font, part, mouseX, mouseY);
        // EXPLAIN_TIP_HIDDEN (0.1.11.182): the old layout's figure-window text, hidden for now
        // } else if (!merged() && inside(rx, ry, FIG_WIN_X, FIG_WIN_Y, FIG_WIN_W, FIG_WIN_H)) {
        //     g.renderComponentTooltip(this.font, figureTooltip(), mouseX, mouseY);
        } else if (overArrow(rx, ry)) {   // 0.1.11.120: the arrow is the progress (0.1.11.178: any of them)
            g.renderComponentTooltip(this.font, withRecipes(List.of(Component.translatable(K + "tip.progress", menu.progress.get(), menu.maxProgress.get()))), mouseX, mouseY);
        } else if (inside(rx, ry, boltX() - 2, boltY() - 1, 13, 15)) {   // the bolt is the stored energy
            g.renderComponentTooltip(this.font, withPowerLines(List.of(Component.translatable(K + "tip.energy",
                Quantity.exact(Integer.toUnsignedLong(menu.energy.get())),
                Quantity.exact(Integer.toUnsignedLong(menu.maxEnergy.get()))))), mouseX, mouseY);
        }
    }

    // ---- shared figure parts ----

    /** A blade or hammer: a quad from radius r0 to r1, half-widths w0 and w1, at angle a (radians, 0 = right). */
    protected static void blade(GuiGraphics g, float cx, float cy, float a, float r0, float r1, float w0, float w1, int argb) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        FcsDraw.quad(g, cx + c * r0 - s * w0, cy + s * r0 + c * w0, cx + c * r1 - s * w1, cy + s * r1 + c * w1,
            cx + c * r1 + s * w1, cy + s * r1 - c * w1, cx + c * r0 + s * w0, cy + s * r0 - c * w0, argb);
    }

    protected static String f1(double v) { return String.format(Locale.ROOT, "%.1f", v); }
}
