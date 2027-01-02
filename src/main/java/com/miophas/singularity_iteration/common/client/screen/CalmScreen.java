package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.diagnosis.ProblemText;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.function.IntSupplier;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 0.1.11.401: a machine screen without a texture. The panel and the slot frames are drawn from the menu, so a frame is always
 * where its slot is; the screen names its gauges in its constructor (position, numbers, hover text) and draws the rest in
 * {@link #drawParts}. All positions are relative to the panel.
 * <pre>{@code energy(13, 45, menu.energy, menu.maxEnergy);
 * progress(91, 36, menu.progress, menu.maxProgress);}</pre>
 */
@OnlyIn(Dist.CLIENT)
public abstract class CalmScreen<T extends AbstractContainerMenu> extends mio_icif_screen<T> {

    /** RGB of a line that matters less. */
    protected static final int MUTED = ProcessInstrumentScreen.MUTED, TITLE = VanillaFrame.TITLE;

    private interface Painter { void draw(GuiGraphics g, int x, int y); }
    private record Gauge(int x, int y, int w, int h, Painter painter, Supplier<List<Component>> tip) { }
    private final List<Gauge> gauges = new ArrayList<>();
    private int[] frames = new int[0];
    private record Want(int first, int count, ItemStack ghost, Supplier<Component> hint) { }
    private final List<Want> wants = new ArrayList<>();

    protected CalmScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title);
        imageWidth = width;
        imageHeight = height;
    }

    @Override protected final boolean calmChrome() { return true; }

    // ---- the gauges ----

    /** A part of the panel with a hover text (null or empty: none). */
    protected final void hover(int x, int y, int w, int h, Supplier<List<Component>> tip) {
        gauges.add(new Gauge(x, y, w, h, (g, px, py) -> { }, tip));
    }

    /** The energy bolt (9 x 13). */
    protected final void energy(int x, int y, MachineMenu.Reading stored, MachineMenu.Reading capacity) {
        gauges.add(new Gauge(x, y, 9, 13, (g, px, py) -> VanillaFrame.bolt(g, px, py, share(stored, capacity)), energyTip(stored, capacity)));
    }

    protected final Supplier<List<Component>> energyTip(MachineMenu.Reading stored, MachineMenu.Reading capacity) {
        return () -> withPowerLines(List.of(amount(stored.amount(), capacity.amount(), "EU")));
    }

    /** A flame (14 x 14) that burns down with {@code left}. */
    protected final void flame(int x, int y, DoubleSupplier left) {
        gauges.add(new Gauge(x, y, 14, 14, (g, px, py) -> VanillaFrame.flame(g, px, py, left.getAsDouble()),
            () -> List.of(Component.translatable("gui.mio_icif.gauge.fuel", percent(left.getAsDouble())))));
    }

    /** The furnace arrow (22 x 15). */
    protected final void progress(int x, int y, MachineMenu.Value done, MachineMenu.Value needed) {
        gauges.add(new Gauge(x, y, 22, 15, (g, px, py) -> VanillaFrame.arrow(g, px, py, share(done, needed)),
            () -> withRecipes(List.of(Component.translatable("gui.mio_icif.gauge.progress", percent(share(done, needed)))))));
        arrow = new int[]{x, y, 22, 15};
    }

    /** 0.1.11.455: the working part of a drawn machine, with the hover text and the recipe click of the furnace arrow. */
    protected final void work(int x, int y, int w, int h, MachineMenu.Value done, MachineMenu.Value needed) {
        hover(x, y, w, h, () -> withRecipes(List.of(Component.translatable("gui.mio_icif.gauge.progress", percent(share(done, needed))))));
        arrow = new int[]{x, y, w, h};
    }

    private int[] arrow;
    @Override protected final int[] recipeArea() { return arrow; }

    /** A sunk bar that fills from the left with {@code argb}; (w, h) is its outer size. */
    protected final void bar(int x, int y, int w, int h, int argb, DoubleSupplier share, Supplier<List<Component>> tip) {
        gauges.add(new Gauge(x, y, w, h, (g, px, py) -> {
            VanillaFrame.inset(g, px, py, w, h, VanillaFrame.SLOT);
            int fill = (int) Math.round((w - 2) * Math.clamp(share.getAsDouble(), 0, 1));
            if (fill > 0) g.fill(px + 1, py + 1, px + 1 + fill, py + h - 1, argb);
        }, tip));
    }

    /** A tank that lies on its side (its fluid fills it from the left), or stands when it is less than twice as wide as high. */
    protected final void tank(int x, int y, int w, int h, MachineMenu.Tank tank) {
        tank(x, y, w, h, tank::fluid, tank::capacity, Component.translatable("gui.mio_icif.gauge.empty"));
    }

    protected final void tank(int x, int y, int w, int h, Supplier<FluidStack> fluid, IntSupplier capacity,
                              Component emptyName) {
        gauges.add(new Gauge(x, y, w, h, (g, px, py) -> {
            VanillaFrame.inset(g, px, py, w, h, VanillaFrame.SLOT);
            var held = fluid.get();
            double share = capacity.getAsInt() <= 0 ? 0 : Math.min(1, (double) held.getAmount() / capacity.getAsInt());
            int iw = w - 2, ih = h - 2, fw = w > 2 * h ? (int) Math.ceil(iw * share) : iw, fh = w > 2 * h ? ih : (int) Math.ceil(ih * share);
            VanillaFrame.fluid(g, px + 1, py + 1 + ih - fh, fw, fh, held);
        }, () -> {
            var held = fluid.get();
            return List.of(held.isEmpty() ? emptyName : held.getHoverName(), amount(held.getAmount(), capacity.getAsInt(), "mB"));
        }));
    }

    // ---- what a screen draws itself ----

    /** Where the mouse is and the part of the tick, for what a screen draws. */
    protected int pointerX, pointerY;
    protected float partial;

    /** Whether the mouse is over a part of the panel. */
    protected final boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
        double rx = mouseX - leftPos - x, ry = mouseY - topPos - y;
        return rx >= 0 && ry >= 0 && rx < w && ry < h;
    }

    /** A hover text that is not a gauge's; true when it drew one. */
    protected boolean ownTooltip(GuiGraphics g, int mouseX, int mouseY) { return false; }

    /** The name of a side of the block. */
    protected static Component side(Direction side) {
        return Component.translatable("item.mio_icif.upgrade.direction." + side.getName());
    }

    /** Drawn on the panel, under the slot frames (a machine's picture). */
    protected void drawMachine(GuiGraphics g, int x, int y) { }

    /** Drawn over the slot frames and the gauges (lines of text, previews). */
    protected void drawParts(GuiGraphics g, int x, int y) { }

    /** What goes into {@code count} slots of the menu from {@code first}: faintly in the first while it is empty, and as the hover text of each. */
    protected final void wants(int first, int count, ItemStack ghost, Supplier<Component> hint) { wants.add(new Want(first, count, ghost, hint)); }

    protected final void wants(int slot, String item) {
        ItemStack stack = ProcessInstrumentScreen.itemOf(item);
        wants(slot, 1, stack, stack::getHoverName);
    }

    @Override
    protected final ItemStack slotGhost(Slot slot) {
        for (Want want : wants) if (slot.index >= want.first && slot.index < want.first + want.count) return slot.index == want.first ? want.ghost : ItemStack.EMPTY;
        return super.slotGhost(slot);
    }

    /** The hover text of an empty slot, or null. */
    private Component slotHint(Slot slot) {
        for (Want want : wants) if (slot.index >= want.first && slot.index < want.first + want.count) return want.hint.get();
        return menu instanceof MachineMenu<?> machine && machine.machineSlotType(slot) == SlotType.BATTERY
            ? Component.translatable("gui.mio_icif.process.slot.battery") : null;
    }

    /** A large number with its middle at {@code cx}. */
    protected final void bigCentred(GuiGraphics g, Component text, int cx, int y, int rgb) {
        VanillaFrame.bigText(g, text, cx - font.width(text), y, rgb);
    }

    /** {@code text} with its middle at {@code cx}, at most {@code room} wide. */
    protected final void centred(GuiGraphics g, Component text, int cx, int y, int room, int rgb) {
        drawFitted(g, font, text, cx - Math.min(room, font.width(text)) / 2, y, room, rgb, false);
    }

    /** A state in a narrow place: one line, or two small ones when it is longer than {@code room}. */
    protected final void stateLines(GuiGraphics g, Component text, int x, int y, int room, int rgb) {
        if (font.width(text) <= room) { g.drawString(font, text, x, y, rgb, false); return; }
        var lines = font.getSplitter().splitLines(text, (int) (room / 0.75F), Style.EMPTY);
        for (int i = 0; i < Math.min(2, lines.size()); i++) SmallText.draw(g, font, lines.get(i).getString(), x, y - 1 + 8 * i, 0.75F, rgb);
    }

    protected static double share(MachineMenu.Reading part, MachineMenu.Reading whole) {
        return whole.amount() <= 0 ? 0 : Math.clamp((double) part.amount() / whole.amount(), 0, 1);
    }

    /**
     * What the machine does, in a few words: running, or the most urgent reason why not (0.1.11.446: the server's, as the line
     * over the window has it; it was a guess from the energy), or idle. The line over the window then leaves out what only waits.
     */
    protected final Component state(boolean working) {
        stateShown = true;
        if (working) return Component.translatable("gui.mio_icif.process.status.running");
        var answer = diagnosis();
        return answer == null || answer.problems().isEmpty() ? Component.translatable("gui.mio_icif.gauge.idle") : ProblemText.title(answer.problems().getFirst().cause());
    }

    private boolean stateShown;

    @Override
    protected boolean tellsWaits() { return !stateShown; }

    protected static String percent(double share) { return Quantity.percent(share); }

    protected static Component amount(long part, long whole, String unit) {
        return Component.literal(Quantity.exactOf(part, whole, unit));
    }

    // ---- the frame ----

    @Override
    protected final void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        pointerX = mouseX;
        pointerY = mouseY;
        partial = partialTick;
        VanillaFrame.panel(g, leftPos, topPos, imageWidth, imageHeight);
        drawMachine(g, leftPos, topPos);
        if (frames.length < 2 * menu.slots.size()) frames = new int[2 * menu.slots.size()];
        int count = 0;
        for (Slot slot : menu.slots) {   // upgrade slots are in the dock, outside the panel
            if (slot.x < 0 || slot.y < 0 || slot.x >= imageWidth || slot.y >= imageHeight || !slot.isActive() || !slotShown(slot)) continue;
            frames[2 * count] = slot.x;
            frames[2 * count++ + 1] = slot.y;
        }
        VanillaFrame.slots(g, leftPos, topPos, frames, count);
        for (Gauge gauge : gauges) gauge.painter.draw(g, leftPos + gauge.x, topPos + gauge.y);
        drawParts(g, leftPos, topPos);
    }

    @Override
    protected final void renderCustomTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty() || ownTooltip(g, mouseX, mouseY)) return;
        if (hoveredSlot != null) {
            Component hint = hoveredSlot.hasItem() ? null : slotHint(hoveredSlot);
            if (hint != null) g.renderTooltip(font, hint, mouseX, mouseY);
            return;
        }
        int rx = mouseX - leftPos, ry = mouseY - topPos;
        for (Gauge gauge : gauges) {
            if (rx < gauge.x || ry < gauge.y || rx >= gauge.x + gauge.w || ry >= gauge.y + gauge.h) continue;
            List<Component> tip = gauge.tip.get();
            if (tip != null && !tip.isEmpty()) g.renderComponentTooltip(font, tip, mouseX, mouseY);
            return;
        }
    }
}
