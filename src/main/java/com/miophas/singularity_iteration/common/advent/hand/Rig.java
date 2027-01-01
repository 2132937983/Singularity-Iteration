// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 0.1.11.464: what one thing in the hand is like to handle: the pace of its motor, of its switch and of its stroke, and how the arms of the game hold it ({@link Hold}) where no body
 * moves with it ({@code client.armament.Puppet}). 0.1.11.469: its shape is not told here any more; that is the model in {@code armament/}.
 */
public record Rig(String item, Motor motor, Hold hold) {
    /** What drives it: how long the motor takes to run up and down, its turns in a second, the pace of its switch and of its stroke, its weight, and the time of a blow. */
    public record Motor(float up, float down, float turns, float open, float snap, float mass, float blow) {
        Motor runs(float up, float down, float turns) { return new Motor(up, down, turns, open, snap, mass, blow); }
        Motor turns(float turns) { return new Motor(up, down, turns, open, snap, mass, blow); }
        Motor open(float open) { return new Motor(up, down, turns, open, snap, mass, blow); }
        Motor snap(float snap) { return new Motor(up, down, turns, open, snap, mass, blow); }
        Motor mass(float mass) { return new Motor(up, down, turns, open, snap, mass, blow); }
        Motor blow(float blow) { return new Motor(up, down, turns, open, snap, mass, blow); }
    }

    private static final Motor USUAL = new Motor(0.25F, 0.5F, 6, 0.35F, 0.3F, 1, 0.3F);
    private static final Map<String, Rig> ALL = new HashMap<>();

    private static void of(Hold hold, Motor motor, String... items) { for (String item : items) ALL.put(item, new Rig(item, motor, hold)); }

    static {
        // by hand
        of(Hold.lies(68), USUAL, "item_tool_bronze_pickaxe", "item_tool_bronze_axe", "item_tool_bronze_shovel", "item_tool_bronze_hoe");
        of(Hold.lies(68), USUAL.mass(1.4F), "item_tool_hammer");
        of(Hold.lies(58), USUAL.mass(0.8F), "item_tool_cutter");
        of(Hold.lies(58), USUAL.snap(0.35F).mass(0.9F), "item_tool_wrench");
        of(Hold.lies(58), USUAL.snap(0.45F).mass(0.6F), "item_tool_wooden_treetap");
        of(Hold.lies(58), USUAL.snap(0.4F).mass(0.6F), "item_weeding_trowel");
        of(Hold.lies(52), USUAL.snap(0.4F).mass(0.6F), "item_painter");
        of(Hold.sprays(), USUAL.turns(2).mass(0.9F), "item_cf_sprayer");
        of(Hold.lies(90), USUAL.open(0.3F).mass(1.3F), "item_toolbox", "item_toolbox_x");
        of(Hold.lies(90), USUAL.open(0.45F).mass(1.6F), "item_contain_ment_box");
        of(Hold.lies(90), USUAL.mass(1.3F), "item_reactor_blackbox");
        // by motor
        of(Hold.bores(), USUAL.runs(0.28F, 0.616F, 7), "item_tool_iron_driller");
        of(Hold.bores(), USUAL.runs(0.32F, 0.704F, 9).mass(1.1F), "item_tool_diamond_driller");
        of(Hold.bores(), USUAL.runs(0.42F, 0.924F, 11).mass(1.45F), "item_tool_iridium_driller");
        of(Hold.saws(), USUAL.runs(0.3F, 0.7F, 5).open(0.25F).mass(1.3F), "item_tool_iron_chainsaw");
        of(Hold.tills(), USUAL.runs(0.12F, 0.4F, 5).snap(0.45F).mass(1.1F), "item_tool_iron_hoe");
        of(Hold.lies(58), USUAL.runs(0.06F, 0.25F, 3).snap(0.35F).mass(0.8F), "item_tool_wrench_elc");
        of(Hold.lies(58), USUAL.runs(0.06F, 0.3F, 3).snap(0.45F).mass(0.8F), "item_tool_treetap_elc");
        of(Hold.casts(), USUAL.runs(0.15F, 0.3F, 4).open(0.25F).snap(0.35F).mass(0.6F), "item_electric_fishing_rod");
        of(Hold.points(), USUAL.snap(0.35F).mass(0.7F), "item_electric_lighter");
        of(Hold.copies(), USUAL.snap(0.5F).mass(0.8F), "item_obscurator");
        of(Hold.lies(30), USUAL, "item_tool_power_unit", "item_tool_power_unit_small");
        // to strike with and behind
        of(Hold.strikes(), USUAL.blow(0.42F), "item_tool_bronze_sword");
        of(Hold.strikes(), USUAL.blow(0.42F).open(0.42F).mass(0.8F), "item_tool_nanosaber");
        of(Hold.strikes(), USUAL.blow(0.42F).snap(0.32F).mass(0.9F), "item_tool_quantum_sword");
        of(Hold.covers(), USUAL.open(0.22F).snap(0.35F).mass(1.8F), "item_tool_steel_shield");
        // to shoot with
        of(Hold.shoots(6.4F), USUAL.runs(0.2F, 0.6F, 4).mass(1.1F), "item_tool_laser_miner");
        of(Hold.shoots(8), USUAL.runs(0.1F, 0.5F, 6), "item_tool_electric_rifle");
        of(Hold.shoots(8.8F), USUAL.runs(0.1F, 0.5F, 6).mass(1.1F), "item_tool_advanced_electric_rifle");
        of(Hold.shoots(7.2F), USUAL.runs(0.1F, 0.5F, 6).mass(1.2F), "item_tool_tactical_laser_rifle");
        of(Hold.shoots(10.4F), USUAL.runs(0.2F, 0.6F, 3).mass(1.3F), "item_tool_electric_plasma_gun");
        of(Hold.shoots(9.6F), USUAL.runs(0.5F, 1.4F, 1.4F).mass(1.4F), "item_tool_tachyon_disruptor");
        of(Hold.shoots(11.2F), USUAL.runs(0.3F, 0.8F, 2).mass(1.9F), "item_tool_plasma_launcher");
        of(Hold.shoots(11.2F), USUAL.runs(0.5F, 1, 3).mass(1.6F), "item_tool_plasma_air_cannon");
        of(Hold.shoots(2.4F), USUAL.snap(1.1F).mass(2.1F), "item_tool_rocket_launcher");
        of(Hold.draws(), USUAL.open(0.2F).mass(0.7F), "item_tool_nano_bow");
        of(Hold.lies(58), USUAL.mass(0.9F), "item_rocket");
        of(Hold.lies(58), USUAL.mass(0.5F), "item_dynamite", "item_sticky_dynamite");
        // to measure with, to call, to feed
        of(Hold.shows(1), USUAL.snap(0.5F), "item_tool_meter", "item_electric_wireless_manager", "item_tesu_connector", "item_electric_nutrition_supply", "item_electric_first_aid_life_support",
            "item_electric_force_field_generator", "item_freq", "item_armory_remote");
        of(Hold.shows(1), USUAL.snap(0.55F), "item_crop_analyzer");
        of(Hold.shows(1), USUAL.snap(0.6F), "item_geomagnetic_detector");
        of(Hold.listens(), USUAL.snap(0.6F), "item_tool_area_scanner", "item_tool_od_scanner", "item_tool_ov_scanner");
        of(Hold.shows(2), USUAL.snap(0.6F), "item_intelligence");
        of(Hold.shows(2), USUAL.snap(0.5F), "item_portable_futures_trader");
        of(Hold.lies(58), USUAL.runs(0.8F, 3, 1.2F).snap(0.5F).mass(0.7F), "item_tool_windmeter");
        of(Hold.pushes(), USUAL.snap(0.45F).mass(1.1F), "item_remote");
        // what carries an order or a record
        of(Hold.lies(20), USUAL.snap(0.4F).mass(0.4F), "item_settings_card", "item_reactor_config_card", "item_id_card");
        of(Hold.lies(58), USUAL.snap(0.4F).mass(0.5F), "item_modify");
    }

    public static Map<String, Rig> all() { return Collections.unmodifiableMap(ALL); }

    /** {@code item}: as {@code armament.Issue} names it. Null: none of ours. */
    public static Rig of(String item) { return ALL.get(item); }
}
