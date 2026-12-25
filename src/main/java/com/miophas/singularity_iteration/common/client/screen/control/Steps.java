// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.screen.control;

import com.miophas.singularity_iteration.common.util.Quantity;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 0.1.11.446: how far one press goes, the same for every number of the mod: 1; ten times as far with Shift; a hundred times
 * with Ctrl; a thousand times with both. Before, Shift meant 4, 5, 8, 10 or 64, by the screen. A choice from a short list
 * goes on with the left button or the wheel down, back with the right button or the wheel up.
 */
public final class Steps {
    private static final String K = "gui.mio_icif.control.";

    private Steps() {}

    /** The factor of the keys held now. */
    public static int factor() { return factor(Screen.hasShiftDown(), Screen.hasControlDown()); }

    public static int factor(boolean shift, boolean ctrl) { return (shift ? 10 : 1) * (ctrl ? 100 : 1); }

    /** A wheel turn as a number's change: up is more. */
    public static int wheel(double scroll) { return (int) Math.signum(scroll); }

    /** A click on a choice: on (left), back (right), 0 for another button. */
    public static int choice(int button) { return button == 0 ? 1 : button == 1 ? -1 : 0; }

    /** "Shift x10, Ctrl x100, both x1000". */
    public static Component hint() { return Component.translatable(K + "steps"); }

    /** The same with the smallest and the largest number. */
    public static Component hint(long min, long max) {
        return Component.translatable(K + "range", Quantity.exact(min), Quantity.exact(max)).append("\n").append(hint());
    }

    /** "Left: next, right: previous". */
    public static Component choiceHint() { return Component.translatable(K + "choice"); }
}
