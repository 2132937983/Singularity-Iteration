// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import java.util.HashMap;
import java.util.Map;

/** 0.1.11.469 (FORGE): what is worn without being one of the three suits: {@code armament/<file>.arms}, and the items (the last part of their ids) that are made of it. */
public enum Wear {
    BRONZE("suit_bronze", true, "item_armor_bronze_helmet", "item_armor_bronze_chestplate", "item_armor_bronze_leggings", "item_armor_bronze_boots"),
    HAZMAT("suit_hazmat", true, "item_armor_hazmat_helmet", "item_armor_hazmat_chestplate", "item_armor_hazmat_leggings", "item_armor_hazmat_boots"),
    JET("pack_jet", false, "item_armor_jetpack_electric"), JET_X("pack_jet_x", false, "item_armor_advanced_jetpack"),
    BATTERY("pack_battery", false, "item_armor_batpack"), BATTERY_X("pack_battery_x", false, "item_armor_advbatpack"),
    CRYSTAL("pack_crystal", false, "item_armor_energypack"), LAPOTRON("pack_lapotron", false, "item_armor_lappack"),
    GOGGLES("gear_goggles", false, "item_armor_nightvision_goggles"), MASK("gear_mask", false, "item_armor_diving_mask"), EARMUFFS("gear_earmuffs", false, "item_soundproof_earmuffs");

    private static final Map<String, Wear> OF = new HashMap<>();

    static { for (Wear w : values()) for (String item : w.items) OF.put(item, w); }

    public final String file;
    /** It closes round the body: what of a skin stands out is under it, and its sleeves are before the eye of its wearer. */
    public final boolean closed;
    private final String[] items;

    Wear(String file, boolean closed, String... items) {
        this.file = file;
        this.closed = closed;
        this.items = items;
    }

    /** It lifts its wearer. */
    public boolean flies() { return this == JET || this == JET_X; }

    /** It hangs where a cloak would hang. */
    public boolean pack() { return file.startsWith("pack_"); }

    /** {@code path}: of the item id. Null: none of these. */
    public static Wear of(String path) { return OF.get(path.substring(path.lastIndexOf('/') + 1)); }

    public static Map<String, Wear> all() { return java.util.Collections.unmodifiableMap(OF); }
}
