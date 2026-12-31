// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen;

import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.client.screen.control.Pointer;
import com.miophas.singularity_iteration.common.client.screen.control.Twice;
import com.miophas.singularity_iteration.common.client.screen.panel.PanelStyle;
import com.miophas.singularity_iteration.common.client.screen.widget.SiButton;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 0.1.11.398: a light shell with dark screens in it, drawn anew each frame: the trade screens, the ID card and the grid
 * monitor. Numbers and lists go on a {@link #screen}; slots and settings lie on the shell. The caller gives every element one
 * colour, the one for a dark screen; where the element lies decides how it is drawn: on the shell the text takes the
 * matching dark ink and a button is a grey key, on a screen the button is an outline. Also keeps the click areas, the wheel
 * areas and the tooltip of the frame. All coordinates are relative to the origin given to {@link #begin}.
 */
@OnlyIn(Dist.CLIENT)
public final class ShellUi {
    private record Area(int x, int y, int w, int h, Runnable left, Runnable right, @Nullable DeferredHolder<SoundEvent, SoundEvent> sound, boolean asks) { }

    /** What a grey button with a reason does: it only refuses. */
    private static final Runnable OFF = () -> { };

    private record Wheel(int x, int y, int w, int h, IntConsumer scroll) { }

    private final Font font = Minecraft.getInstance().font;
    private final List<int[]> screens = new ArrayList<>();
    private final List<Area> areas = new ArrayList<>();
    private final List<Wheel> wheels = new ArrayList<>();
    private GuiGraphics g;
    private int ox, oy, mx, my;
    private Component tip, off;
    private final Twice twice = new Twice();
    private @Nullable DeferredHolder<SoundEvent, SoundEvent> sound = mio_icif_sounds.UI_CLICK;
    private boolean answered;

    /** Starts a frame: forgets the areas and the tooltip of the last one. */
    public void begin(GuiGraphics graphics, int originX, int originY, int mouseX, int mouseY) {
        g = graphics;
        ox = originX;
        oy = originY;
        mx = mouseX - originX;
        my = mouseY - originY;
        screens.clear();
        areas.clear();
        wheels.clear();
        tip = null;
        off = null;
        sound = mio_icif_sounds.UI_CLICK;
    }

    // ---- surfaces

    public void shell(int w, int h) { VanillaFrame.panel(g, ox, oy, w, h); }

    /** A dark screen; what is drawn on it later takes its colours. */
    public void screen(int x, int y, int w, int h) {
        if (w < 3 || h < 3) return;
        screens.add(new int[] {x, y, w, h});
        DspUi.screen(g, ox + x, oy + y, w, h);
    }

    private boolean dark(int x, int y) {
        for (int[] s : screens) if (in(x, y, s[0], s[1], s[2], s[3])) return true;
        return false;
    }

    /** {@code colour} (a dark screen's) as it is drawn at the place: itself on a screen, its ink on the shell. */
    private int at(int x, int y, int colour) {
        if (dark(x, y)) return colour;
        return colour == PanelStyle.up() ? SiGuiTheme.GOOD : colour == PanelStyle.down() ? SiGuiTheme.BAD : SiGuiTheme.ink(colour);
    }

    // ---- text

    public void text(String s, int x, int y, int colour) { g.drawString(font, s, ox + x, oy + y, at(x, y, colour), false); }

    public void text(Component c, int x, int y, int colour) { g.drawString(font, c, ox + x, oy + y, at(x, y, colour), false); }

    public void right(String s, int right, int y, int colour) {
        int x = right - font.width(s);
        text(s, x, y, colour);
    }

    /** Text three quarters as large. */
    public void small(String s, int x, int y, int w, int colour) {
        CutText.draw(g, font, s, ox + x, oy + y, w, 0.75F, at(x, y, colour));
    }

    /** A line of at most {@code w}; a longer one ends in an ellipsis and is whole in the tooltip. */
    public void line(String s, int x, int y, int w, int colour) {
        String fit = CutText.fit(font, s, w);
        text(fit, x, y, colour);
        if (!fit.equals(s)) hover(x, y - 1, w, 10, s);
    }

    /** {@code c} broken to {@code w}, down to {@code bottom} (a text cut there is whole in the tooltip); returns the y under the last line. */
    public int lines(Component c, int x, int y, int w, int step, int bottom, int colour) {
        int top = y;
        for (var l : font.split(c, w)) {
            if (y + 8 > bottom) { hover(x, top, w, y - top, c); break; }
            g.drawString(font, l, ox + x, oy + y, at(x, y, colour), false);
            y += step;
        }
        return y;
    }

    // ---- shapes

    public void fill(int x0, int y0, int x1, int y1, int colour) { g.fill(ox + x0, oy + y0, ox + x1, oy + y1, at(x0, y0, colour)); }

    public void outline(int x, int y, int w, int h, int colour) { g.renderOutline(ox + x, oy + y, w, h, at(x, y, colour)); }

    /** Every second row of a list. */
    public void stripe(int row, int x, int y, int w, int h) { if (row % 2 == 0) fill(x, y, x + w, y + h, 0x10FFFFFF); }

    /** The frame of a slot whose item is at (x, y). */
    public void slot(int x, int y) { VanillaFrame.slot(g, ox + x - 1, oy + y - 1); }

    /** The 27 slots of the inventory and the 9 of the hotbar. */
    public void inventory(int x, int y, int hotbarY) {
        for (int i = 0; i < 36; i++) slot(x + i % 9 * 18, i < 27 ? y + i / 9 * 18 : hotbarY);
    }

    // ---- controls

    /**
     * 0.1.11.451: what the next key means, as a sound; null: it is silent, because its work is heard (the server's answer).
     * Without it a key clicks and a click area is silent. A tab, a filter or a choice that is on already is silent.
     */
    public ShellUi sound(@Nullable DeferredHolder<SoundEvent, SoundEvent> meaning) { sound = meaning; return this; }

    /** The key that is pressed asked the server, whose answer is heard: the key itself is silent. Call it where the packet is sent. */
    public void answered() { answered = true; }

    /** The sound for the key that is drawn now; the one after it clicks again. */
    private @Nullable DeferredHolder<SoundEvent, SoundEvent> meant(boolean on) {
        var s = sound;
        sound = mio_icif_sounds.UI_CLICK;
        return on && (s == mio_icif_sounds.UI_TAB || s == mio_icif_sounds.UI_SELECT || s == mio_icif_sounds.UI_FILTER) ? null : s;
    }

    /** 0.1.11.446: why the buttons of this frame that are off are off (a missing permission); null: they say nothing. */
    public void offBecause(@Nullable Component reason) { off = reason; }

    /** A button: a grey key on the shell, an outline on a screen. A label too long for it is whole in the tooltip. */
    public void button(int x, int y, int w, int h, String label, boolean on, boolean enabled, Runnable click) {
        boolean hot = enabled && in(mx, my, x, y, w, h);
        if (font.width(label) > w - 4) hover(x, y, w, h, label);
        if (dark(x + w / 2, y + h / 2)) ConsoleUi.key(g, font, ox + x, oy + y, w, h, label, hot, on ? ConsoleUi.MAIN : ConsoleUi.NORMAL, on, enabled);
        else SiButton.draw(g, ox + x, oy + y, w, h, Component.literal(label), on, hot, enabled);
        var meant = meant(on);
        if (enabled) areas.add(new Area(x, y, w, h, click, null, meant, false));
        else if (off != null) {
            hover(x, y, w, h, off);
            areas.add(new Area(x, y, w, h, OFF, null, mio_icif_sounds.UI_REJECT, false));
        }
    }

    public void button(int x, int y, int w, int h, Component label, boolean on, boolean enabled, Runnable click) {
        button(x, y, w, h, label.getString(), on, enabled, click);
    }

    /** 0.1.11.446: a choice: the left button goes on (+1), the right button and the wheel up back (-1). */
    public void choice(int x, int y, int w, int h, String label, boolean on, boolean enabled, IntConsumer move) {
        var meant = sound == mio_icif_sounds.UI_CLICK ? mio_icif_sounds.UI_SELECT : sound;
        button(x, y, w, h, label, on, enabled, () -> move.accept(1));
        if (!enabled) return;
        areas.set(areas.size() - 1, new Area(x, y, w, h, () -> move.accept(1), () -> move.accept(-1), meant, false));
        wheel(x, y, w, h, by -> {
            answered = false;
            move.accept(by);
            if (meant != null && !answered) UiSound.step();
        });
    }

    /** 0.1.11.446: a button whose work cannot be undone: the first press asks, the second does it ({@link Twice}). {@code key} names what it is done to. */
    public void danger(int x, int y, int w, int h, String label, boolean enabled, Object key, Runnable click) {
        if (!enabled) { button(x, y, w, h, label, false, false, null); return; }
        sound = mio_icif_sounds.UI_CLICK;
        boolean asked = twice.asks(key), hot = in(mx, my, x, y, w, h);
        String shown = asked ? Component.translatable("gui.mio_icif.control.again").getString() : label;
        if (font.width(shown) > w - 4) hover(x, y, w, h, shown);
        if (dark(x + w / 2, y + h / 2)) ConsoleUi.key(g, font, ox + x, oy + y, w, h, shown, hot, asked ? ConsoleUi.WARN : ConsoleUi.NORMAL, asked, true);
        else SiButton.question(g, ox + x, oy + y, w, h, Component.literal(label), asked, hot, true);
        areas.add(new Area(x, y, w, h, () -> { if (twice.press(key)) click.run(); }, null, mio_icif_sounds.UI_CLICK, true));
    }

    /** A click area; null does nothing. */
    public void area(int x, int y, int w, int h, Runnable left, Runnable right) {
        var meant = meant(false);
        areas.add(new Area(x, y, w, h, left, right, meant == mio_icif_sounds.UI_CLICK ? null : meant, false));
    }

    /** A wheel area: {@code scroll} receives +1 (down) or -1 (up). */
    public void wheel(int x, int y, int w, int h, IntConsumer scroll) { wheels.add(new Wheel(x, y, w, h, scroll)); }

    /** Whether the mouse is there: for a text that costs something to make. */
    public boolean over(int x, int y, int w, int h) { return in(mx, my, x, y, w, h); }

    public void hover(int x, int y, int w, int h, String text) { if (in(mx, my, x, y, w, h)) tip = Component.literal(text); }

    public void hover(int x, int y, int w, int h, Component text) { if (in(mx, my, x, y, w, h)) tip = text; }

    private static boolean in(double px, double py, int x, int y, int w, int h) { return px >= x && px < x + w && py >= y && py < y + h; }

    // ---- input and tooltip, in screen coordinates

    public boolean clicked(double mouseX, double mouseY, int button) {
        for (int i = areas.size() - 1; i >= 0; i--) {
            Area a = areas.get(i);
            Runnable action = button == 0 ? a.left : button == 1 ? a.right : null;
            if (action == null || !in(mouseX - ox, mouseY - oy, a.x, a.y, a.w, a.h)) continue;
            if (!a.asks) twice.forget();
            answered = false;
            action.run();
            if (!answered) UiSound.play(a.sound);
            return true;
        }
        twice.forget();
        return false;
    }

    /** The areas of the last frame that a left click reaches. */
    public void spots(Pointer.Spots out) {
        out.from(ox, oy);
        for (Area a : areas) if (a.left != null && a.left != OFF) out.add(a.x, a.y, a.w, a.h);
    }

    public boolean scrolled(double mouseX, double mouseY, double delta) {
        if (delta == 0) return false;
        for (int i = wheels.size() - 1; i >= 0; i--) {
            Wheel w = wheels.get(i);
            if (in(mouseX - ox, mouseY - oy, w.x, w.y, w.w, w.h)) { w.scroll.accept(delta > 0 ? -1 : 1); return true; }
        }
        return false;
    }

    public void tooltip() { if (tip != null) g.renderTooltip(font, font.split(tip, 220), ox + mx, oy + my); }
}
