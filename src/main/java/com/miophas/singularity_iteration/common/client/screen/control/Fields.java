// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.control;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * 0.1.11.446: the text and number fields of a screen, the same everywhere. While a field has the cursor every key is its own
 * (the inventory key does not close the screen); Enter takes what was typed and leaves the field; Escape gives the old value
 * back and leaves the field, and only the next Escape closes the screen; Tab goes to the next field, Shift-Tab to the one
 * before; a click elsewhere leaves the field and takes what was typed. {@link Entry} is a field that hears of it.
 */
public final class Fields {
    private Fields() {}

    /** A field that sends its value when it is left. */
    public interface Entry {
        /** Escape: the value from before. */
        void undo();
    }

    public static @Nullable EditBox focused(Screen screen) {
        return screen.getFocused() instanceof EditBox box && box.isVisible() ? box : null;
    }

    public static void leave(Screen screen) {
        if (screen.getFocused() instanceof EditBox) screen.setFocused(null);
    }

    /** First in {@code mouseClicked}: true when a field took the click; any other click leaves the field. */
    public static boolean clicked(Screen screen, double mx, double my, int button) {
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof EditBox box) || !box.isVisible() || !box.mouseClicked(mx, my, button)) continue;
            if (screen.getFocused() != box) screen.setFocused(box);
            return true;
        }
        leave(screen);
        return false;
    }

    /** First in {@code keyPressed}. */
    public static boolean key(Screen screen, int key, int scan, int modifiers) {
        EditBox box = focused(screen);
        if (box == null) return false;
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (box instanceof Entry entry) entry.undo();
                leave(screen);
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> leave(screen);
            case GLFW.GLFW_KEY_TAB -> next(screen, box, (modifiers & GLFW.GLFW_MOD_SHIFT) != 0);
            default -> box.keyPressed(key, scan, modifiers);
        }
        return true;
    }

    /** First in {@code keyPressed} of a screen without a menu: as {@link #key}, and the inventory key closes it as it closes a machine. */
    public static boolean plainKey(Screen screen, int key, int scan, int modifiers) {
        if (key(screen, key, scan, modifiers)) return true;
        if (!Minecraft.getInstance().options.keyInventory.matches(key, scan)) return false;
        screen.onClose();
        return true;
    }

    /** First in {@code charTyped}. */
    public static boolean typed(Screen screen, char c, int modifiers) {
        EditBox box = focused(screen);
        if (box == null) return false;
        box.charTyped(c, modifiers);
        return true;
    }

    /** First in {@code mouseScrolled}: the wheel over a number changes it. */
    public static boolean scrolled(Screen screen, double mx, double my, double sx, double sy) {
        for (GuiEventListener child : screen.children())
            if (child instanceof EditBox box && box.isVisible() && box.mouseScrolled(mx, my, sx, sy)) return true;
        return false;
    }

    private static void next(Screen screen, EditBox from, boolean back) {
        var boxes = screen.children().stream().filter(c -> c instanceof EditBox b && b.isVisible() && b.isActive()).map(c -> (EditBox) c)
            .sorted((a, b) -> a.getY() / 8 != b.getY() / 8 ? Integer.compare(a.getY(), b.getY()) : Integer.compare(a.getX(), b.getX())).toList();
        EditBox to = boxes.get(Math.floorMod(boxes.indexOf(from) + (back ? -1 : 1), boxes.size()));
        screen.setFocused(to);
        to.moveCursorToEnd(false);
        to.setHighlightPos(0);
    }
}
