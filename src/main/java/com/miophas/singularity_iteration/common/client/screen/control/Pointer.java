// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.control;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.integration.RecipeLookup;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/**
 * The keyboard for controls that a screen draws itself (0.1.11.446). The arrow keys take the mouse pointer to the next control
 * in that direction, so it lights up and shows its tooltip as always; Enter and Space press it, with Shift as the right button;
 * Page Up and Page Down are the wheel. A text field in use keeps its keys.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Pointer {
    private Pointer() {}

    /** A screen whose controls the arrow keys reach. */
    public interface Host {
        void spots(Spots out);
    }

    /** What a list of rows or a grid has under a point of the screen: its number, or -1. */
    public interface Finder {
        int at(double x, double y);
    }

    /** The places a click does something at, in units of the screen. */
    public static final class Spots {
        private final List<int[]> all = new ArrayList<>();
        private int left, top;

        /** The corner that the next {@link #add} counts from. */
        public Spots from(int x, int y) {
            left = x;
            top = y;
            return this;
        }

        public Spots add(int x, int y, int w, int h) {
            all.add(new int[] {left + x, top + y, w, h});
            return this;
        }

        /** Places as {@code {x, y, width, height, ...}}. */
        public Spots add(int[][] places) {
            for (int[] p : places) add(p[0], p[1], p[2], p[3]);
            return this;
        }

        /** The buttons and fields of {@code screen}. */
        public Spots widgets(Screen screen) {
            for (var child : screen.children())
                if (child instanceof AbstractWidget w && w.visible && w.active) all.add(new int[] {w.getX(), w.getY(), w.getWidth(), w.getHeight()});
            return this;
        }

        /** What {@code finder} knows in this part of the screen: rows of a list, cells of a grid. */
        public Spots scan(int x, int y, int w, int h, Finder finder) {
            Map<Integer, int[]> found = new LinkedHashMap<>();
            for (int py = top + y + 1; py < top + y + h; py += 3) for (int px = left + x + 1; px < left + x + w; px += 3) {
                int id = finder.at(px, py);
                if (id < 0) continue;
                int[] box = found.computeIfAbsent(id, k -> new int[] {Integer.MAX_VALUE, Integer.MAX_VALUE, 0, 0});
                box[0] = Math.min(box[0], px);
                box[1] = Math.min(box[1], py);
                box[2] = Math.max(box[2], px);
                box[3] = Math.max(box[3], py);
            }
            for (int[] box : found.values()) all.add(new int[] {box[0], box[1], box[2] - box[0] + 1, box[3] - box[1] + 1});
            return this;
        }

        public List<int[]> all() { return all; }
    }

    /**
     * The nearest place whose middle lies in the direction ({@code dx}, {@code dy}) of the point, or null; a place to the side
     * counts as three times as far, so the pointer keeps to its row or column. Far more to the side than ahead is not that way.
     */
    public static int[] next(List<int[]> places, double x, double y, int dx, int dy) {
        int[] best = null;
        double least = Double.MAX_VALUE;
        for (int[] p : places) {
            double cx = p[0] + p[2] / 2.0 - x, cy = p[1] + p[3] / 2.0 - y;
            double along = cx * dx + cy * dy, aside = Math.abs(cx * dy) + Math.abs(cy * dx);
            if (along < 1 || aside > 3 * along || along + 3 * aside >= least) continue;
            least = along + 3 * aside;
            best = p;
        }
        return best;
    }

    // where the keys put the pointer, and where the mouse was then: a mouse that moved since has taken over
    private static double atX, atY, mouseX, mouseY;
    private static WeakReference<Screen> on = new WeakReference<>(null);

    private static double scale() {
        var window = Minecraft.getInstance().getWindow();
        return window.getScreenWidth() / (double) Math.max(1, window.getGuiScaledWidth());
    }

    private static boolean ours(Screen screen) {
        var mouse = Minecraft.getInstance().mouseHandler;
        double x = mouse.xpos() / scale(), y = mouse.ypos() / scale();
        return on.get() == screen && (Math.abs(x - atX) < 1.5 && Math.abs(y - atY) < 1.5 || x == mouseX && y == mouseY);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void key(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof Host host) || Fields.focused(screen) != null || (event.getModifiers() & ~GLFW.GLFW_MOD_SHIFT & 0xF) != 0) return;
        int key = event.getKeyCode();
        int dx = key == GLFW.GLFW_KEY_RIGHT ? 1 : key == GLFW.GLFW_KEY_LEFT ? -1 : 0, dy = key == GLFW.GLFW_KEY_DOWN ? 1 : key == GLFW.GLFW_KEY_UP ? -1 : 0;
        if ((dx != 0 || dy != 0) && !RecipeLookup.typing()) {
            Spots spots = new Spots();
            host.spots(spots);
            var mouse = Minecraft.getInstance().mouseHandler;
            double x = mouse.xpos() / scale(), y = mouse.ypos() / scale();
            boolean ours = ours(screen);
            int[] to = next(spots.all, ours ? atX : x, ours ? atY : y, dx, dy);
            if (to != null) {
                on = new WeakReference<>(screen);
                mouseX = x;
                mouseY = y;
                atX = to[0] + to[2] / 2.0;
                atY = to[1] + to[3] / 2.0;
                GLFW.glfwSetCursorPos(Minecraft.getInstance().getWindow().getWindow(), atX * scale(), atY * scale());
            }
            if (!spots.all.isEmpty()) event.setCanceled(true);
        } else if (!ours(screen) || RecipeLookup.typing()) return;
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            int button = (event.getModifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? 1 : 0;
            screen.mouseClicked(atX, atY, button);
            if (Minecraft.getInstance().screen == screen) screen.mouseReleased(atX, atY, button);
            event.setCanceled(true);
        } else if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            screen.mouseScrolled(atX, atY, 0, key == GLFW.GLFW_KEY_PAGE_UP ? 1 : -1);
            event.setCanceled(true);
        }
    }
}
