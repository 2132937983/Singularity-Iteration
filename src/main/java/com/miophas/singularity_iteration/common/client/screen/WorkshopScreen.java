// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.client.suit.FcsDraw;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.455 (PROJECT DYNAMO): a {@link CalmScreen} whose machine is drawn in the room of its age, round the slots where they
 * always were, with a headline, the meter and one line under it. The gauges are part of the machine; {@link #hover} and
 * {@link #work} give them their hover texts.
 */
@OnlyIn(Dist.CLIENT)
public abstract class WorkshopScreen<T extends AbstractContainerMenu> extends CalmScreen<T> {

    protected static final int WIDTH = 176, ROOM_X = 4, ROOM_Y = 15, ROOM_W = 168, TEXT_X = 8, TEXT_W = 160;
    /** The height of a window with a room of 67 rows: the player's slots start at 126. */
    protected static final int HEIGHT = 208;
    private final Motion motion = new Motion();
    private long lastNanos;
    private double meter = -1;

    protected WorkshopScreen(T menu, Inventory inventory, Component title, int height) { super(menu, inventory, title, WIDTH, height); }

    protected abstract Bay.Era era();
    protected int roomHeight() { return 67; }
    /** Draws the machine in panel coordinates, one cell a GUI pixel; the slot frames are drawn over it. */
    protected abstract void machine(Rig r, Motion m);
    /** Labels on the machine, in panel coordinates (its canvas is open). */
    protected void instruments(GuiGraphics g) { }
    /** Whether it works now, and how far the operation is (0..1). */
    protected abstract boolean working();
    protected double done() { return 0; }
    /** The large figure, and the words beside it. */
    protected abstract Component headline();
    protected Component status() { return state(working()); }
    /** What the machine itself has to say under the meter, before the time left; null for nothing. */
    protected @Nullable Component detail() { return null; }
    /** What the meter shows of a machine without EU, 0..1, and its figures; null for no meter. */
    protected double share() { return done(); }
    protected @Nullable Component figures() { return null; }

    private boolean electric(@Nullable RunReport run) { return run != null && run.rated() > 0; }
    private double load(@Nullable RunReport run) { return electric(run) ? RunPanel.share(run) : 1; }
    private int stripY() { return ROOM_Y + roomHeight() + 2; }

    @Override
    protected final void drawMachine(GuiGraphics g, int x, int y) {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        RunReport run = runReport();
        boolean on = working();
        motion.step(dt, on, on ? load(run) : 0, done(), run == null ? 0 : run.momentum(), false);
        motion.limited = on && run != null && run.limited();
        double shown = Math.clamp(electric(run) ? on ? load(run) : 0 : share(), 0, 1);
        meter = meter < 0 ? shown : meter + (shown - meter) * Math.min(1, dt * 6);
        g.drawManaged(() -> {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            var canvas = Bay.canvas(era(), ROOM_X, ROOM_Y, ROOM_W, roomHeight(), motion.drive);
            machine(new Rig(canvas), motion);
            FcsDraw.beginPixels(canvas);
            try {
                instruments(g);
            } finally {
                FcsDraw.endPixels(g);
            }
            g.pose().popPose();
        });
    }

    @Override
    protected void drawParts(GuiGraphics g, int x, int y) {
        RunReport run = runReport();
        int top = y + stripY();
        Component big = headline(), words = status();
        VanillaFrame.bigText(g, big, x + TEXT_X, top, TITLE);
        int from = 2 * font.width(big) + 6;
        drawFittedRight(g, font, words, x + TEXT_X + TEXT_W, top + 6, TEXT_W - from, working() ? SiGuiTheme.GOOD : MUTED, false);
        Component figures = electric(run) ? RunPanel.figures(run) : figures();
        if (figures != null) RunPanel.meter(g, font, x + TEXT_X, top + 18, TEXT_W, meter, motion.warm, figures, motion.limited);
        Component own = detail(), left = run == null ? null : RunPanel.line(run, font, TEXT_W - (own == null ? 0 : font.width(own) + font.width(" · ")));
        String line = own == null ? left == null ? "" : left.getString() : left == null || font.width(own.getString() + " · " + left.getString()) > TEXT_W ? own.getString() : own.getString() + " · " + left.getString();
        if (!line.isEmpty()) drawFitted(g, font, Component.literal(line), x + TEXT_X, top + 30, TEXT_W, SiGuiTheme.DIM, false);
    }

    /** Every figure of the run over the meter. */
    @Override
    protected boolean ownTooltip(GuiGraphics g, int mouseX, int mouseY) {
        RunReport run = runReport();
        if (run == null || !over(mouseX, mouseY, TEXT_X, stripY() + 17, TEXT_W, 11)) return false;
        g.renderComponentTooltip(font, RunPanel.details(run, runLimit(run)), mouseX, mouseY);
        return true;
    }

    // ---- hover texts of what the machine shows ----

    protected final void energyHover(int x, int y, int w, int h, MachineMenu.Reading stored, MachineMenu.Reading capacity) { hover(x, y, w, h, energyTip(stored, capacity)); }

    protected final void tankHover(int x, int y, int w, int h, MachineMenu.Tank tank) {
        hover(x, y, w, h, () -> List.of(tank.empty() ? Component.translatable("gui.mio_icif.gauge.empty") : tank.name(), amount(tank.amount(), tank.capacity(), "mB")));
    }
}
