// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import java.util.LinkedHashMap;
import java.util.Map;

/** 0.1.12 (FORGE): which items have a model of the new equipment: the last part of the item id, the file {@code armament/<file>.arms}, and how it is held ({@code kinesis.Hold}). */
public record Issue(String item, String file, String hold) {
    private static final Map<String, Issue> ALL = new LinkedHashMap<>();

    private static void of(String hold, String... pairs) { for (int i = 0; i < pairs.length; i += 2) ALL.put(pairs[i], new Issue(pairs[i], pairs[i + 1], hold)); }

    static {
        of("drill", "item_tool_iron_driller", "drill", "item_tool_diamond_driller", "diamond_drill", "item_tool_iridium_driller", "iridium_drill");
        of("saw", "item_tool_iron_chainsaw", "chainsaw");
        of("wrench", "item_tool_wrench_elc", "wrench");
        of("scanner", "item_tool_ov_scanner", "scanner");
        of("saber", "item_tool_nanosaber", "nano_saber", "item_tool_quantum_sword", "quantum_saber");
        of("rifle", "item_tool_laser_miner", "laser");
        of("bow", "item_tool_nano_bow", "bow");
        of("shield", "item_tool_steel_shield", "shield");
        // what is swung, pushed in, turned or pressed by hand, and what came of it with a motor
        of("axe", "item_tool_bronze_pickaxe", "pickaxe", "item_tool_bronze_axe", "axe", "item_tool_bronze_hoe", "hoe", "item_tool_hammer", "hammer");
        of("shovel", "item_tool_bronze_shovel", "shovel");
        of("push", "item_tool_wooden_treetap", "treetap", "item_weeding_trowel", "trowel", "item_tool_treetap_elc", "sap_pump");
        of("turn", "item_tool_wrench", "hand_wrench");
        of("shears", "item_tool_cutter", "cutter");
        of("till", "item_tool_iron_hoe", "tiller");
        of("rod", "item_electric_fishing_rod", "rod");
    }

    public static Map<String, Issue> all() { return java.util.Collections.unmodifiableMap(ALL); }

    /** {@code path}: of the item id. Null: none of ours. */
    public static Issue of(String path) { return ALL.get(path.substring(path.lastIndexOf('/') + 1)); }
}
