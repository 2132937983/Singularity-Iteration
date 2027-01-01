// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armament;

import java.util.LinkedHashMap;
import java.util.Map;

/** 0.1.11.469 (FORGE): which items have a model of the new equipment: the last part of the item id, the file {@code armament/<file>.arms}, and how it is held ({@code kinesis.Hold}). */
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
        of("sword", "item_tool_bronze_sword", "bronze_sword");
        // what sends something out
        of("rifle", "item_tool_electric_rifle", "electric_rifle", "item_tool_advanced_electric_rifle", "advanced_rifle", "item_tool_tactical_laser_rifle", "tactical_rifle", "item_tool_electric_plasma_gun", "plasma_gun", "item_tool_tachyon_disruptor", "disruptor");
        of("cannon", "item_tool_plasma_launcher", "plasma_launcher", "item_tool_plasma_air_cannon", "air_cannon");
        of("shoulder", "item_tool_rocket_launcher", "launcher");
        of("throw", "item_dynamite", "dynamite", "item_sticky_dynamite", "sticky_dynamite");
        of("bear", "item_rocket", "rocket", "item_tool_power_unit", "power_unit", "item_tool_power_unit_small", "power_unit_small");
        // what a place is built and looked after with
        of("spray", "item_cf_sprayer", "sprayer");
        of("roll", "item_painter", "painter");
        of("pistol", "item_electric_lighter", "lighter");
        of("frame", "item_obscurator", "obscurator");
        of("case", "item_toolbox", "toolbox", "item_toolbox_x", "toolbox_x", "item_contain_ment_box", "containment", "item_reactor_blackbox", "blackbox");
        // what measures, calls, feeds or remembers
        of("scanner", "item_tool_area_scanner", "area_scanner", "item_tool_od_scanner", "od_scanner");
        of("gauge", "item_tool_meter", "meter", "item_tool_windmeter", "windmeter", "item_geomagnetic_detector", "compass", "item_crop_analyzer", "crop_analyzer", "item_electric_wireless_manager", "wireless", "item_tesu_connector", "tesu_link",
            "item_electric_nutrition_supply", "feeder", "item_electric_first_aid_life_support", "medic", "item_electric_force_field_generator", "field_unit", "item_freq", "freq", "item_armory_remote", "armory_remote");
        of("plunger", "item_remote", "plunger");
        of("frame", "item_portable_futures_trader", "trader", "item_intelligence", "core");
        of("card", "item_settings_card", "settings_card", "item_reactor_config_card", "reactor_card", "item_id_card", "id_card", "item_modify", "pollen_loop");
    }

    public static Map<String, Issue> all() { return java.util.Collections.unmodifiableMap(ALL); }

    /** {@code path}: of the item id. Null: none of ours. One roller serves all the colours. */
    public static Issue of(String path) {
        String item = path.substring(path.lastIndexOf('/') + 1);
        return ALL.get(item.startsWith("item_painter") ? "item_painter" : item);
    }
}
