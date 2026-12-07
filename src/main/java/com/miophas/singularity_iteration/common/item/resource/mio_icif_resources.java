package com.miophas.singularity_iteration.common.item.resource;

import com.miophas.singularity_iteration.common.registry.PortRegistryKeys;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;


@SuppressWarnings("null")
public class mio_icif_resources {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);

    // 材料
    
    public static final DeferredItem<Item> ADVIRON_CASING = ITEMS.register("resource/item_adviron_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ADVIRON_CUTBLADE = ITEMS.register("resource/item_adviron_cutblade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).durability(256)));   // 0.1.11.179: the middle blade (hardness 5), wears in the block cutter
    public static final DeferredItem<Item> ADVIRON_DENSEPLATE = ITEMS.register("resource/item_adviron_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ADVIRON_INGOT = ITEMS.register("resource/item_adviron_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ADVIRON_PLATE = ITEMS.register("resource/item_adviron_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ADVIRON_ROTOR_BLADE = ITEMS.register("resource/item_adviron_rotor_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ADVIRON_SHAFT = ITEMS.register("resource/item_adviron_shaft", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ALLOY_INGOT = ITEMS.register("resource/item_alloy_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ALLOY_PLATE = ITEMS.register("resource/item_alloy_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ASH = ITEMS.register("resource/item_ash", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_CASING = ITEMS.register("resource/item_bronze_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_DENSEPLATE = ITEMS.register("resource/item_bronze_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_DUST = ITEMS.register("resource/item_bronze_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_DUST_SMALL = ITEMS.register("resource/item_bronze_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_PLATE = ITEMS.register("resource/item_bronze_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_ROTOR_BLADE = ITEMS.register("resource/item_bronze_rotor_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BRONZE_SHAFT = ITEMS.register("resource/item_bronze_shaft", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CARBON_PLATE = ITEMS.register("resource/item_carbon_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CARBON_ROTORBLADE = ITEMS.register("resource/item_carbon_rotorblade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CF_DUST = ITEMS.register("resource/item_cf_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CLAY_DUST = ITEMS.register("resource/item_clay_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COAL_BALL = ITEMS.register("resource/item_coal_ball", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COAL_CHUNK = ITEMS.register("resource/item_coal_chunk", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COAL_DUST = ITEMS.register("resource/item_coal_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COAL_FABRE = ITEMS.register("resource/item_coal_fabre", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COAL_MESH = ITEMS.register("resource/item_coal_mesh", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COFFEE_BEAN = ITEMS.register("resource/item_coffee_bean", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COFFEE_DUST = ITEMS.register("resource/item_coffee_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COIL = ITEMS.register("resource/item_coil", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_BOILER = ITEMS.register("resource/item_copper_boiler", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_CASING = ITEMS.register("resource/item_copper_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_DENSEPLATE = ITEMS.register("resource/item_copper_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.register("resource/item_copper_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_DUST_SMALL = ITEMS.register("resource/item_copper_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_ORE_CRUSHED = ITEMS.register("resource/item_copper_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_copper_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> COPPER_PLATE = ITEMS.register("resource/item_copper_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    

    public static final DeferredItem<Item> CRYSTAL_MEMORY = ITEMS.register("resource/item_crystal_memory", registryId -> new mio_icif_memory(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    /** 0.1.11.263: names a Replicator's pattern to AE2; players never get one. */
    public static final DeferredItem<ReplicationPatternItem> REPLICATION_PATTERN = ITEMS.register("resource/item_replication_pattern",
        registryId -> new ReplicationPatternItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1)));
    public static final DeferredItem<Item> CRYSTAL_MEMORY_RAW = ITEMS.register("resource/item_crystal_memory_raw", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> DCP_PLATE = ITEMS.register("resource/item_dcp_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> DIAMOND_CUT_BLADE = ITEMS.register("resource/item_diamond_cut_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).durability(1024)));   // 0.1.11.115: wears in the block cutter
    public static final DeferredItem<Item> DIAMOND_DUST_SMALL = ITEMS.register("resource/item_diamond_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ENDER_PEARL_DUST = ITEMS.register("resource/item_ender_pearl_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> MILK_WART = ITEMS.register("resource/item_milk_wart", registryId -> new MilkWartItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> OIL_BERRY = ITEMS.register("resource/item_oil_berry", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BOBS_BERRY = ITEMS.register("resource/item_bobs_yer_uncle_ranks_berry", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> EMERALD_DUST = ITEMS.register("resource/item_emerald_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> EMERALD_DUST_SMALL = ITEMS.register("resource/item_emerald_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> DIAMOND_DUST = ITEMS.register("resource/item_diamond_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ENERGIUM_DUST = ITEMS.register("resource/item_energium_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FERTILIZER = ITEMS.register("resource/item_fertilizer", registryId -> new MatronFertilizerItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FERTILIZER_MATRON = ITEMS.register("resource/item_fertilizer_matron", registryId -> new MatronFertilizerItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FUEL_COAL_CMPR = ITEMS.register("resource/item_fuel_coal_cmpr", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FUEL_COAL_DUST = ITEMS.register("resource/item_fuel_coal_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FUEL_PLANT_BALL = ITEMS.register("resource/item_fuel_plant_ball", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLDEN_CASING = ITEMS.register("resource/item_golden_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLDEN_DENSEPLATE = ITEMS.register("resource/item_golden_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLDEN_DUST = ITEMS.register("resource/item_golden_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLDEN_DUST_SMALL = ITEMS.register("resource/item_golden_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLDEN_PLATE = ITEMS.register("resource/item_golden_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLD_ORE_CRUSHED = ITEMS.register("resource/item_gold_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GOLD_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_gold_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> GRIN_DUST = ITEMS.register("resource/item_grin_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> HARZ = ITEMS.register("resource/item_harz", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> HEATCONDUCTOR = ITEMS.register("resource/item_heatconductor", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> INGOT_BRONZE = ITEMS.register("resource/item_ingot_bronze", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> INGOT_TIN = ITEMS.register("resource/item_ingot_tin", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRIDIUM = ITEMS.register("resource/item_iridium", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> IRIDIUM_PLATE = ITEMS.register("resource/item_iridium_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> IRON_CASING = ITEMS.register("resource/item_iron_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_CUT_BLADE = ITEMS.register("resource/item_iron_cut_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).durability(64)));   // 0.1.11.115: wears in the block cutter
    public static final DeferredItem<Item> IRON_DENSEPLATE = ITEMS.register("resource/item_iron_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_DUST = ITEMS.register("resource/item_iron_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_DUST_SMALL = ITEMS.register("resource/item_iron_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_ORE_CRUSHED = ITEMS.register("resource/item_iron_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_iron_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_PLATE = ITEMS.register("resource/item_iron_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_ROTOR_BLADE = ITEMS.register("resource/item_iron_rotor_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRON_SHAFT = ITEMS.register("resource/item_iron_shaft", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LAPI_DENSEPLATE = ITEMS.register("resource/item_lapi_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LAPI_DUST = ITEMS.register("resource/item_lapi_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LAPI_DUST_SMALL = ITEMS.register("resource/item_lapi_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LAPI_PLATE = ITEMS.register("resource/item_lapi_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_CASING = ITEMS.register("resource/item_lead_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_DENSEPLATE = ITEMS.register("resource/item_lead_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_DUST = ITEMS.register("resource/item_lead_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_DUST_SMALL = ITEMS.register("resource/item_lead_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_INGOT = ITEMS.register("resource/item_lead_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_ORE_CRUSHED = ITEMS.register("resource/item_lead_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_lead_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_PLATE = ITEMS.register("resource/item_lead_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LITHIUM_DUST = ITEMS.register("resource/item_lithium_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LITHIUM_DUST_SMALL = ITEMS.register("resource/item_lithium_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NETHERRACK_DUST = ITEMS.register("resource/item_netherrack_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> MOTOR = ITEMS.register("resource/item_motor", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // Heads of the Mining Drill and the Chainsaw: the iron plates of their IC2 recipes as a part
    public static final DeferredItem<Item> DRILL_BIT = ITEMS.register("resource/item_drill_bit", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CHAINSAW_BLADE = ITEMS.register("resource/item_chainsaw_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // MOX燃料 - 放射性约为铀238的2-3倍
    public static final DeferredItem<Item> MOX = ITEMS.register("resource/item_mox", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 2.5F));
    public static final DeferredItem<Item> MOX_PELLET = ITEMS.register("resource/item_mox_pellet", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 2.5F));
    public static final DeferredItem<Item> OBSIDIAN_DENSEPLATE = ITEMS.register("resource/item_obsidian_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> OBSIDIAN_DUST = ITEMS.register("resource/item_obsidian_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> OBSIDIAN_DUST_SMALL = ITEMS.register("resource/item_obsidian_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> OBSIDIAN_PLATE = ITEMS.register("resource/item_obsidian_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> PELLET = ITEMS.register("resource/item_pellet", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 钚 - 放射性极强，约为铀238的10-15倍
    public static final DeferredItem<Item> PLUTONIUM = ITEMS.register("resource/item_plutonium", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 15.0F));
    public static final DeferredItem<Item> PLUTONIUM_SMALL = ITEMS.register("resource/item_plutonium_small", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 15.0F));
    // RTG燃料 - 使用钚238，放射性约为铀238的5倍
    public static final DeferredItem<Item> RTG_PELLET = ITEMS.register("resource/item_rtg_pellet", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 5.0F));
    public static final DeferredItem<Item> RUBBER = ITEMS.register("resource/item_rubber", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SHARD_IRIDIUM = ITEMS.register("resource/item_shard_iridium", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 0.1.10.36: dropped by deepslate iridium ore; nine make an iridium shard
    public static final DeferredItem<Item> IRIDIUM_DUST_SMALL = ITEMS.register("resource/item_iridium_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILICONDIOXIDE_DUST = ITEMS.register("resource/item_silicondioxide_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_CASING = ITEMS.register("resource/item_silver_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 0.1.11.153: the silver plate and dense silver plate (the casing had no recipe until then: it is made from the plate)
    public static final DeferredItem<Item> SILVER_PLATE = ITEMS.register("resource/item_silver_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_DENSEPLATE = ITEMS.register("resource/item_silver_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_DUST = ITEMS.register("resource/item_silver_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_DUST_SMALL = ITEMS.register("resource/item_silver_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_INGOT = ITEMS.register("resource/item_silver_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_ORE_CRUSHED = ITEMS.register("resource/item_silver_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_silver_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> STONE_DUST = ITEMS.register("resource/item_stone_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SULFUR_DUST = ITEMS.register("resource/item_sulfur_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SULFUR_DUST_SMALL = ITEMS.register("resource/item_sulfur_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TERRA_WART = ITEMS.register("resource/item_terra_wart", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_CASING = ITEMS.register("resource/item_tin_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_DENSEPLATE = ITEMS.register("resource/item_tin_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_DUST = ITEMS.register("resource/item_tin_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_DUST_SMALL = ITEMS.register("resource/item_tin_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_ORE_CRUSHED = ITEMS.register("resource/item_tin_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_tin_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_PLATE = ITEMS.register("resource/item_tin_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 天然铀 - 放射性基准1.0（铀238为主，包含少量铀235）
    public static final DeferredItem<Item> URAN = ITEMS.register("resource/item_uran", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 1.0F));
    // 浓缩铀235 - 放射性约为铀238的6倍（半衰期更短）
    public static final DeferredItem<Item> URAN_235 = ITEMS.register("resource/item_uran_235", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 6.0F));
    // 铀238 - 放射性基准1.0（半衰期45亿年，放射性较弱）
    public static final DeferredItem<Item> URAN_238 = ITEMS.register("resource/item_uran_238", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 1.0F));
    // 小撮铀235 - 放射性约为铀238的6倍
    public static final DeferredItem<Item> URAN_235_SMALL = ITEMS.register("resource/item_uran_235_small", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 6.0F));
    // 小撮铀238 - 同上
    public static final DeferredItem<Item> URAN_238_SMALL = ITEMS.register("resource/item_uran_238_small", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 1.0F));
    // 粉碎铀矿石 - 放射性约为纯铀的0.3倍（含杂质），手持时不会造成伤害
    public static final DeferredItem<Item> URAN_ORE_CRUSHED = ITEMS.register("resource/item_uran_ore_crushed", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 0.3F, false));
    // 纯净的粉碎铀矿石 - 放射性约为纯铀的0.5倍，手持时不会造成伤害
    public static final DeferredItem<Item> URAN_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_uran_ore_crushed_purified", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 0.5F, false));
    // 铀燃料 - 放射性约为铀238的1.5倍（加工后密度更高）
    public static final DeferredItem<Item> URAN_PELLET = ITEMS.register("resource/item_uran_pellet", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 1.5F));
    public static final DeferredItem<Item> RAW_LEAD = ITEMS.register("resource/item_raw_lead_ore", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> RAW_TIN = ITEMS.register("resource/item_raw_tin_ore", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> RAW_SILVER = ITEMS.register("resource/item_raw_silver_ore", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> RAW_URAN = ITEMS.register("resource/item_raw_uran_ore", registryId -> new mio_icif_nuclear_material(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 0.3F, false));
    public static final DeferredItem<Item> RAW_NIOBIUM = ITEMS.register("resource/item_raw_niobium_ore", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> RAW_TITANIUM = ITEMS.register("resource/item_raw_titanium_ore", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 铌材料
    public static final DeferredItem<Item> NIOBIUM_INGOT = ITEMS.register("resource/item_niobium_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_DUST = ITEMS.register("resource/item_niobium_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_DUST_SMALL = ITEMS.register("resource/item_niobium_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_PLATE = ITEMS.register("resource/item_niobium_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_DENSEPLATE = ITEMS.register("resource/item_niobium_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_CASING = ITEMS.register("resource/item_niobium_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_ORE_CRUSHED = ITEMS.register("resource/item_niobium_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_niobium_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 钛材料
    public static final DeferredItem<Item> TITANIUM_INGOT = ITEMS.register("resource/item_titanium_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_DUST = ITEMS.register("resource/item_titanium_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_DUST_SMALL = ITEMS.register("resource/item_titanium_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_PLATE = ITEMS.register("resource/item_titanium_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_DENSEPLATE = ITEMS.register("resource/item_titanium_denseplate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_CASING = ITEMS.register("resource/item_titanium_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_ORE_CRUSHED = ITEMS.register("resource/item_titanium_ore_crushed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_ORE_CRUSHED_PURIFIED = ITEMS.register("resource/item_titanium_ore_crushed_purified", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 铌钛合金材料
    public static final DeferredItem<Item> NIOBIUM_TITANIUM_INGOT = ITEMS.register("resource/item_niobium_titanium_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_TITANIUM_DUST = ITEMS.register("resource/item_niobium_titanium_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NIOBIUM_TITANIUM_PLATE = ITEMS.register("resource/item_niobium_titanium_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 钍材料
    public static final DeferredItem<Item> THORIUM_DUST = ITEMS.register("resource/item_thorium_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> THORIUM_DUST_SMALL = ITEMS.register("resource/item_thorium_dust_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> THORIUM_SCRAP = ITEMS.register("normal/item_thorium_scrapbox", registryId -> new com.miophas.singularity_iteration.common.item.normal.mio_icif_thorium_scrapbox(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 金属粒
    public static final DeferredItem<Item> COPPER_NUGGET = ITEMS.register("resource/item_copper_nugget", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_NUGGET = ITEMS.register("resource/item_tin_nugget", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TITANIUM_NUGGET = ITEMS.register("resource/item_titanium_nugget", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> LEAD_NUGGET = ITEMS.register("resource/item_lead_nugget", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SILVER_NUGGET = ITEMS.register("resource/item_silver_nugget", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    public static final DeferredItem<Item> WOOD_ROTOR_BLADE = ITEMS.register("resource/item_wood_rotor_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ZIP_COAL_BLOCK = ITEMS.register("resource/item_zip_coal_block", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 新增粉末物品
    public static final DeferredItem<Item> FLINT_DUST = ITEMS.register("resource/item_flint_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CHARCOAL_DUST = ITEMS.register("resource/item_charcoal_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> NITRE_DUST = ITEMS.register("resource/item_nitre_dust", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // ASP - Advanced Solar Panels 物品
    public static final DeferredItem<Item> SUNNARIUM = ITEMS.register("resource/item_sunnarium", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SUNNARIUM_ALLOY = ITEMS.register("resource/item_sunnarium_alloy", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SUNNARIUM_SMALL = ITEMS.register("resource/item_sunnarium_small", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ENRICHED_SUNNARIUM = ITEMS.register("resource/item_enriched_sunnarium", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ENRICHED_SUNNARIUM_ALLOY = ITEMS.register("resource/item_enriched_sunnarium_alloy", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRRADIANT_URANIUM_INGOT = ITEMS.register("resource/item_irradiant_uranium_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRRADIANT_REINFORCED_PLATE = ITEMS.register("resource/item_irradiant_reinforced_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRIDIUMIRON_PLATE = ITEMS.register("resource/item_iridiumiron_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRIDIUMIRON_REINFORCED_PLATE = ITEMS.register("resource/item_iridiumiron_reinforced_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> IRIDIUM_INGOT = ITEMS.register("resource/item_iridium_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> URANIUM_INGOT = ITEMS.register("resource/item_uranium_ingot", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> QUANTUM_CORE = ITEMS.register("resource/item_quantum_core", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> MOLECULAR_TRANSFORMER_CORE = ITEMS.register("resource/item_molecular_transformer_core", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 钛柄
    public static final DeferredItem<Item> METS_TITANIUM_SHAFT = ITEMS.register("resource/item_titanium_shaft", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    
    
    // 超级铱合金锭
    public static final DeferredItem<Item> METS_SUPER_IRIDIUM_ALLOY = ITEMS.register("resource/item_super_iridium_alloy", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 致密超级铱合金板
    public static final DeferredItem<Item> METS_SUPER_IRIDIUM_COMPRESS_PLATE = ITEMS.register("resource/item_super_iridium_compress_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 植物精华
    public static final DeferredItem<Item> METS_PLANT_EXTRACT = ITEMS.register("resource/item_plant_extract", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 纳米活体金属
    public static final DeferredItem<Item> METS_NANO_LIVING_METAL = ITEMS.register("resource/item_nano_living_metal", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 简并态中子板
    public static final DeferredItem<Item> METS_NEUTRON_PLATE = ITEMS.register("resource/item_neutron_plate", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 钛铁合金扇叶
    public static final DeferredItem<Item> TITANIUM_IRON_ROTOR_BLADE = ITEMS.register("resource/item_titanium_iron_alloy_rotor_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 超级铱合金扇叶
    public static final DeferredItem<Item> SUPER_IRIDIUM_ROTOR_BLADE = ITEMS.register("resource/item_super_iridium_alloy_rotor_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    //CarryEvent
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}