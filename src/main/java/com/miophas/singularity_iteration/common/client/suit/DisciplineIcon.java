// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.suit.rule.Discipline;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import net.minecraft.client.gui.GuiGraphics;

/** The signs of the disciplines and the schemes in the windows, 7 by 7 pixels (0.1.11.447). */
public final class DisciplineIcon {
    private DisciplineIcon() {}

    public static final int SIZE = 7;

    private static final String[][] SIGNS = {
        {"X..X...", ".X..X..", "..X..X.", "...X..X", "..X..X.", ".X..X..", "X..X..."},   // VECTOR: this way
        {"XXXXXXX", "X..X..X", "X..X..X", "X..X..X", ".X.X.X.", "..XXX..", "...X..."},   // BASTION: a shield
        {".......", "..XXX..", ".X...X.", "X..X..X", ".X...X.", "..XXX..", "......."},   // INSIGHT: an eye
        {"..XXX..", ".XX....", "XX.....", "XX.....", "XX.....", ".XX....", "..XXX.."},   // VEIL: hardly a moon
        {"XX...XX", "XX...XX", "..X.X..", "...X...", "..X.X..", "XX...XX", "XX...XX"},   // LINK: a net
        {"..XXXX.", "....XXX", "...X.XX", "..X...X", ".X....X", "X......", "......."}};  // WORKS: a pick

    /** The sign as one string for the wheel ('#' set). */
    public static String sign(Discipline d) { return String.join("", SIGNS[d.ordinal()]).replace('X', '#'); }

    public static void draw(GuiGraphics g, Discipline d, int x, int y, int color) {
        String[] rows = SIGNS[d.ordinal()];
        for (int r = 0; r < SIZE; r++) for (int from = 0; from < SIZE; from++) {
            if (rows[r].charAt(from) != 'X') continue;
            int to = from;
            while (to < SIZE && rows[r].charAt(to) == 'X') to++;
            g.fill(x + from, y + r, x + to, y + r + 1, color);
            from = to;
        }
    }

    /** A scheme has the sign of its first discipline. */
    public static void draw(GuiGraphics g, Scheme s, int x, int y, int color) { draw(g, s.focus, x, y, color); }
}
