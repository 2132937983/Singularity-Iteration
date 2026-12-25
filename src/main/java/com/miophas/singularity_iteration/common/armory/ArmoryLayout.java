// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import java.util.ArrayList;
import java.util.List;

/**
 * 0.1.11.445: where everything is in the Armory's window. The window is the hangar seen from its pad: six bays side by side, under
 * them the pieces of the chosen suit and what can be done with it, at the right one page of detail. Pure (java.* only): the menu
 * places its slots by it, the screen draws and clicks by it, and a unit test checks that nothing lies on anything else.
 */
public final class ArmoryLayout {
    private ArmoryLayout() {}

    /** A place in the window. */
    public record Box(int x, int y, int w, int h) {
        public boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public boolean touches(Box b) { return x < b.right() && b.x < right() && y < b.bottom() && b.y < bottom(); }
        public boolean holds(Box b) { return b.x >= x && b.y >= y && b.right() <= right() && b.bottom() <= bottom(); }
    }

    /** It fits the smallest window the game scales to (320 x 240). */
    public static final int W = 316, H = 232;
    public static final int VIEW = 0, MODIFY = 1, SETTINGS = 2, PAGES = 3;

    // ---- the six bays
    public static final int BAYS = 6, BAY_W = 50, BAY_H = 64;
    public static final Box HALL = new Box(7, 18, 302, 66), ENERGY = new Box(182, 5, 127, 9);

    public static Box bay(int i) { return new Box(HALL.x + 1 + i * BAY_W, HALL.y + 1, BAY_W, BAY_H); }

    // ---- the chosen suit
    public static final int PIECES = 6, PIECE_X = 8, PIECE_Y = 99, BATTERY_X = 153, BATTERY_Y = 99, ACTIONS = 4;
    public static final Box NAME = new Box(7, 87, 92, 10), STATE = new Box(100, 87, 70, 10), LINE = new Box(7, 138, 163, 8);

    /** The frame of a piece's slot; the item lies one pixel inside. */
    public static Box piece(int column) { return new Box(PIECE_X - 1 + column * 18, PIECE_Y - 1, 18, 18); }

    /** Charge and wear under a slot. */
    public static Box gauge(int column) { return new Box(PIECE_X + column * 18, PIECE_Y + 18, 16, 4); }

    public static Box action(int i) { return new Box(7 + i * 41, 123, 40, 13); }

    public static final Box BATTERY = new Box(BATTERY_X - 1, BATTERY_Y - 1, 18, 18);
    public static final int INVENTORY_Y = 150, HOTBAR_Y = 208;
    public static final Box INVENTORY = new Box(7, INVENTORY_Y - 1, 162, 76);

    // ---- the page
    public static final Box PAGE = new Box(175, 102, 134, 124);

    /** On the first page, over the floor of the large bay: the suit takes the place of a lost Wingman. */
    public static final Box REINFORCE = new Box(PAGE.x + 83, PAGE.y + 103, 31, 11);

    public static Box tab(int i) { return new Box(PAGE.x + i * 45, 87, 44, 13); }

    // modify
    public static final int MOD_X = PAGE.x + 1, MOD_Y = 202, ROW_H = 12, ROWS = 5;
    public static final Box MOD_SLOT = new Box(MOD_X - 1, MOD_Y - 1, 18, 18), CAPACITY = new Box(PAGE.x, 122, 134, 14),
        INSTALL = new Box(PAGE.x + 21, 201, 50, 13), PRICE = new Box(PAGE.x + 74, 201, 60, 13), WHY = new Box(PAGE.x + 21, 216, 113, 7);

    /** A piece of the chosen suit as a choice of the modify page. */
    public static Box choice(int column) { return new Box(PAGE.x + column * 22 + 1, 102, 21, 18); }

    /** Row {@code i} of what is installed: the core first, then the units. */
    public static Box row(int i) { return new Box(PAGE.x, 138 + i * ROW_H, 134, ROW_H - 1); }

    /** At the right end of a row. */
    public static Box eject(int i) { return new Box(PAGE.right() - 11, 139 + i * ROW_H, 9, 9); }

    /** In the row of the core: opens the table that compares cores. */
    public static final Box COMPARE = new Box(PAGE.right() - 41, 139, 28, 9), TABLE = new Box(PAGE.x, 122, 134, 77);

    // settings
    public static final int UPGRADES = 3, UPGRADE_X = PAGE.x + 1, UPGRADE_Y = 151;
    public static final Box ACCESS_TIP = new Box(PAGE.x, 126, 134, 14), UPGRADE_TEXT = new Box(PAGE.x + 58, 150, 76, 24),
        PLACES = new Box(PAGE.x, 176, 134, 27), OWNER = new Box(PAGE.x, 204, 134, 7), UNBIND = new Box(PAGE.x, 213, 44, 13), UNBIND_TEXT = new Box(PAGE.x + 48, 213, 86, 13);

    public static Box access(int i) { return new Box(PAGE.x + i * 45, 111, 44, 13); }

    public static Box upgrade(int i) { return new Box(UPGRADE_X - 1 + i * 18, UPGRADE_Y - 1, 18, 18); }

    /** Everything a page shows at the same time, for the unit test and for the outlines of the preview. */
    public static List<Box> all(int page, int column) {
        List<Box> out = new ArrayList<>(List.of(HALL, ENERGY, NAME, STATE, LINE, BATTERY, INVENTORY));
        for (int i = 0; i < PIECES; i++) {
            out.add(piece(i));
            out.add(gauge(i));
        }
        for (int i = 0; i < ACTIONS; i++) out.add(action(i));
        for (int i = 0; i < PAGES; i++) out.add(tab(i));
        switch (page) {
            case MODIFY -> {
                for (int i = 0; i < PIECES; i++) out.add(choice(i));
                if (column < 0) out.add(TABLE);
                else {
                    out.add(CAPACITY);
                    for (int i = 0; i < ROWS; i++) out.add(row(i));
                }
                out.addAll(List.of(MOD_SLOT, INSTALL, PRICE, WHY));
            }
            case SETTINGS -> {
                for (int i = 0; i < 3; i++) {
                    out.add(access(i));
                    out.add(upgrade(i));
                }
                out.addAll(List.of(ACCESS_TIP, UPGRADE_TEXT, PLACES, OWNER, UNBIND, UNBIND_TEXT));
            }
            default -> out.add(PAGE);
        }
        return out;
    }
}
