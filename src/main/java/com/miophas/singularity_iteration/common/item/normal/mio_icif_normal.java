package com.miophas.singularity_iteration.common.item.normal;

import com.miophas.singularity_iteration.common.registry.PortRegistryKeys;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.crop.CropSeedItem;
import com.miophas.singularity_iteration.common.item.lathe.LatheTurningBlanksItem;
import com.miophas.singularity_iteration.common.item.build.CFSprayerItem;
import com.miophas.singularity_iteration.common.item.build.ObscuratorItem;
import com.miophas.singularity_iteration.common.item.build.PainterItem;
import com.miophas.singularity_iteration.common.item.tools.CropAnalyzerItem;
import com.miophas.singularity_iteration.common.item.tools.WeedingTrowelItem;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_frequency_transmitter;
import com.miophas.singularity_iteration.common.item.crop.enriched.RichSeedItem;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.entity.boat.mio_icif_boat_item;
import com.miophas.singularity_iteration.common.entity.dynamite.mio_icif_dynamite_item;
import com.miophas.singularity_iteration.common.entity.dynamite.mio_icif_remote_item;
import com.miophas.singularity_iteration.common.entity.dynamite.mio_icif_sticky_dynamite_item;
import com.miophas.singularity_iteration.common.entity.mio_icif_entities;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;


@SuppressWarnings("null")
public class mio_icif_normal {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);

    // 配件与其他

    // CF喷枪 - 建筑泡沫喷枪
    public static final DeferredItem<CFSprayerItem> CF_SPRAYER = ITEMS.register("build/item_cf_sprayer", registryId -> new CFSprayerItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 遮蔽器
    public static final DeferredItem<ObscuratorItem> OBSCURATOR = ITEMS.register("build/item_obscurator", registryId -> new ObscuratorItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 刷子（基础白色刷子）
    public static final DeferredItem<PainterItem> PAINTER = ITEMS.register("build/item_painter", registryId -> new PainterItem(PainterItem.PainterColor.WHITE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 刷子 - 16种颜色（IC2风格建筑工具）
    public static final DeferredItem<PainterItem> PAINTER_WHITE = ITEMS.register("build/item_painter_white", registryId -> new PainterItem(PainterItem.PainterColor.WHITE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_ORANGE = ITEMS.register("build/item_painter_orange", registryId -> new PainterItem(PainterItem.PainterColor.ORANGE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_MAGENTA = ITEMS.register("build/item_painter_magenta", registryId -> new PainterItem(PainterItem.PainterColor.MAGENTA, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_LIGHT_BLUE = ITEMS.register("build/item_painter_light_blue", registryId -> new PainterItem(PainterItem.PainterColor.LIGHT_BLUE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_YELLOW = ITEMS.register("build/item_painter_yellow", registryId -> new PainterItem(PainterItem.PainterColor.YELLOW, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_LIME = ITEMS.register("build/item_painter_lime", registryId -> new PainterItem(PainterItem.PainterColor.LIME, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_PINK = ITEMS.register("build/item_painter_pink", registryId -> new PainterItem(PainterItem.PainterColor.PINK, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_GRAY = ITEMS.register("build/item_painter_gray", registryId -> new PainterItem(PainterItem.PainterColor.GRAY, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_LIGHT_GRAY = ITEMS.register("build/item_painter_light_gray", registryId -> new PainterItem(PainterItem.PainterColor.LIGHT_GRAY, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_CYAN = ITEMS.register("build/item_painter_cyan", registryId -> new PainterItem(PainterItem.PainterColor.CYAN, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_PURPLE = ITEMS.register("build/item_painter_purple", registryId -> new PainterItem(PainterItem.PainterColor.PURPLE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_BLUE = ITEMS.register("build/item_painter_blue", registryId -> new PainterItem(PainterItem.PainterColor.BLUE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_BROWN = ITEMS.register("build/item_painter_brown", registryId -> new PainterItem(PainterItem.PainterColor.BROWN, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_GREEN = ITEMS.register("build/item_painter_green", registryId -> new PainterItem(PainterItem.PainterColor.GREEN, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_RED = ITEMS.register("build/item_painter_red", registryId -> new PainterItem(PainterItem.PainterColor.RED, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<PainterItem> PAINTER_BLACK = ITEMS.register("build/item_painter_black", registryId -> new PainterItem(PainterItem.PainterColor.BLACK, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    public static final DeferredItem<Item> CROP_UNKNOWN = ITEMS.register("normal/crop_unknown", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<mio_icif_boat_item> ENTITY_COAL_BOAT = ITEMS.register("normal/entity_coal_boat", registryId -> new mio_icif_boat_item(new Item.Properties().setId(PortRegistryKeys.item(registryId)), () -> mio_icif_entities.CARBON_BOAT.get()));
    public static final DeferredItem<mio_icif_boat_item> ENTITY_ELECTRIC_BOAT = ITEMS.register("normal/entity_electric_boat", registryId -> new mio_icif_boat_item(new Item.Properties().setId(PortRegistryKeys.item(registryId)), () -> mio_icif_entities.ELECTRIC_BOAT.get()));
    public static final DeferredItem<mio_icif_boat_item> ENTITY_RUBBER_BOAT = ITEMS.register("normal/entity_rubber_boat", registryId -> new mio_icif_boat_item(new Item.Properties().setId(PortRegistryKeys.item(registryId)), () -> mio_icif_entities.RUBBER_BOAT.get()));

    // 二级电池 (高级RE电池 - 对应原版IC2 advanced_re_battery: 100000EU, 256EU/t, Tier 2, 可堆叠)

    public static final DeferredItem<Item> ADVBAT_LEV0 = ITEMS.register("normal/item_advbat_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 100000, 100000, "item_advbat", 256, 16)); // 空电状态（0FE，最低）

    // 四级电池 (高级充电RE电池 - 对应原版IC2 advanced_charging_re_battery: 400000EU, 1024EU/t, Tier 2, 不可堆叠)
    public static final DeferredItem<Item> ADVCHARGEBAT_0 = ITEMS.register("normal/item_advchargebat_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 400000, 400000, "item_advchargebat_lev0", 1024)); // 空电状态（0FE，最低）

    public static final DeferredItem<Item> ADCIRCUIT = ITEMS.register("normal/item_advcircuit", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> ALE = ITEMS.register("normal/item_ale", registryId -> new BoozeItem(BoozeItem.BoozeType.ALE, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BARREL = ITEMS.register("normal/item_barrel", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    

    
    public static final DeferredItem<Item> BAT_LEV0 = ITEMS.register("normal/item_bat_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 10000, 10000, "item_bat", 100, 16)); // 空电状态（0FE，最低）
    public static final DeferredItem<Item> BEER = ITEMS.register("normal/item_beer", registryId -> new BoozeItem(BoozeItem.BoozeType.BEER, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BIOCHAFF = ITEMS.register("normal/item_biochaff", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BLACK_CELL = ITEMS.register("normal/item_black_cell", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BREW = ITEMS.register("normal/item_brew", registryId -> new BoozeItem(BoozeItem.BoozeType.BREW, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> BROKEN_RUBBER_BOAT = ITEMS.register("normal/item_broken_rubber_boat", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CAN = ITEMS.register("normal/item_can", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 三级电池 (充电RE电池 - 对应原版IC2 charging_re_battery: 40000EU, 128EU/t, Tier 1, 不可堆叠)

    public static final DeferredItem<Item> CHARGEBAT_LEV0 = ITEMS.register("normal/item_chargebat_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 40000, 40000, "item_chargebat", 128)); // 空电状态（0FE，最低）
    
    public static final DeferredItem<Item> CIRCUIT = ITEMS.register("normal/item_circuit", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<MugDrinkItem> COFFEE_0 = ITEMS.register("normal/item_coffee_0", registryId -> new MugDrinkItem(MugDrinkItem.MugType.COLD_COFFEE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1)));
    public static final DeferredItem<MugDrinkItem> COFFEE_1 = ITEMS.register("normal/item_coffee_1", registryId -> new MugDrinkItem(MugDrinkItem.MugType.DARK_COFFEE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1)));
    public static final DeferredItem<MugDrinkItem> COFFEE_2 = ITEMS.register("normal/item_coffee_2", registryId -> new MugDrinkItem(MugDrinkItem.MugType.COFFEE, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1)));
    public static final DeferredItem<Item> COIN = ITEMS.register("normal/item_coin", registryId -> new mio_icif_coin(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CONTAIN_MENT_BOX = ITEMS.register("normal/item_contain_ment_box", registryId -> new ContainmentBoxItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));   // 0.1.10.5: a real box

    public static final DeferredItem<Item> CROP_ANALYZER = ITEMS.register("normal/item_crop_analyzer", registryId -> new CropAnalyzerItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 0.1.10.38: the futures panel in hand
    public static final DeferredItem<Item> PORTABLE_FUTURES_TRADER = ITEMS.register("normal/item_portable_futures_trader",
        registryId -> new com.miophas.singularity_iteration.common.item.tools.PortableFuturesTraderItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 作物种子 - 通用种子，通过NBT数据区分植物类型
    // 空种子袋就是没有NBT数据的作物种子
    public static final DeferredItem<Item> CROP_SEED = ITEMS.register("normal/item_crop_seed", registryId -> new CropSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 五级电池 (充电能量水晶 - 对应原版IC2 charging_energy_crystal: 4000000EU, 8192EU/t, Tier 3, 不可堆叠)
    public static final DeferredItem<Item> CRYSTAL_CHARGEBAT_LEV0 = ITEMS.register("normal/item_crystal_chargebat_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 4000000, 4000000, "item_crystal_chargebat", 8192)); // 空电状态（0FE，最低）

    // 能量水晶 (对应原版IC2 energy_crystal: 1000000EU, 2048EU/t, Tier 3, 可堆叠)
    // 0.1.11.158: links TESU relays to a wireless output port or another relay
    public static final DeferredItem<Item> TESU_CONNECTOR = ITEMS.register("normal/item_tesu_connector", registryId -> new TesuConnectorItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> CRYSTAL_LEV0 = ITEMS.register("normal/item_crystal_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 1000000, 1000000, "normal/item_crystal", 2048, 16)); // 空电状态（0FE，最低）


    public static final DeferredItem<Item> DEBUG = ITEMS.register("normal/item_debug", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> DRAGONBLOOD = ITEMS.register("normal/item_dragonblood", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<mio_icif_dynamite_item> DYNAMITE = ITEMS.register("normal/item_dynamite", registryId -> new mio_icif_dynamite_item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(16)));
    public static final DeferredItem<Item> EMPTY_CELL_URAN = ITEMS.register("normal/item_empty_cell_uran", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> EMPTY_FUEL_CAN = ITEMS.register("normal/item_empty_fuel_can", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> EMPTY_MUG = ITEMS.register("normal/item_empty_mug", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FREQ = ITEMS.register("normal/item_freq", registryId -> new mio_icif_frequency_transmitter(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FUEL_CAN = ITEMS.register("normal/item_fuel_can", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> FUEL_ROD = ITEMS.register("normal/item_fuel_rod", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> HOPS = ITEMS.register("normal/item_hops", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> HYDRANT_CELL = ITEMS.register("normal/item_hydrant_cell", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> INDUSTRIAL_DIAMOND = ITEMS.register("normal/item_industrial_diamond", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> INTELLIGENCE = ITEMS.register("normal/item_intelligence", registryId -> new mio_icif_intelligence(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> INVALID_CROP = ITEMS.register("normal/item_invalid_crop", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> MODIFY = ITEMS.register("normal/item_modify", registryId -> new mio_icif_modify(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<LatheTurningBlanksItem> IRON_TURNING_BLANKS = ITEMS.register("normal/item_iron_turning_blanks", registryId -> new LatheTurningBlanksItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), LatheTurningBlanksItem.LatheMaterial.IRON));

    public static final DeferredItem<Item> LAPOTRON_CRYSTAL_LEV0 = ITEMS.register("normal/item_lapotron_crystal_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 10000000, 10000000, "item_lapotron_crystal", 8192, 16)); // 空电状态（0FE，最低）

    // 六级电池 (充电蓝波顿水晶)

    public static final DeferredItem<Item> LAMACRYSTAL_CHARGEBAT_LEV0 = ITEMS.register("normal/item_lamacrystal_chargebat_lev0", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 40000000, 40000000, "item_lamacrystal_chargebat", 32768)); // 空电状态（0FE，最低）


    public static final DeferredItem<Item> MATTER = ITEMS.register("normal/item_matter", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> MOX_QUAD_DEPLETE = ITEMS.register("normal/item_mox_quad_deplete", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 重新浓缩的铀（IC2 NuclearResourceType#re_enriched_uranium）：近衰变同位素棒增殖完成的产物
    public static final DeferredItem<Item> RE_ENRICHED_URANIUM = ITEMS.register("normal/item_re_enriched_uranium", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<MugDrinkItem> RED_MUG = ITEMS.register("normal/item_red_mug", registryId -> new MugDrinkItem(MugDrinkItem.MugType.BLACK_TEA, new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1)));
    public static final DeferredItem<mio_icif_remote_item> REMOTE = ITEMS.register("normal/item_remote", registryId -> new mio_icif_remote_item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> RUM = ITEMS.register("normal/item_rum", registryId -> new BoozeItem(BoozeItem.BoozeType.RUM, new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SCRAP = ITEMS.register("normal/item_scrap", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    /** 0.1.10.28 (X4): the ID card of the exchange (personal account card, delegate card of Trade Terminals). */
    public static final DeferredItem<Item> ID_CARD = ITEMS.register("normal/item_id_card", registryId -> new IdCardItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    /** 0.1.10.42: the Trade Box upgrade kit (a placed basic box becomes an advanced one with its contents). */
    public static final DeferredItem<Item> TRADE_BOX_UPGRADE = ITEMS.register("normal/item_trade_box_upgrade", registryId -> new TradeBoxUpgradeItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SCRAPBOX = ITEMS.register("normal/item_scrapbox", registryId -> new mio_icif_scrapbox(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SLAG = ITEMS.register("normal/item_slag", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // IC2 原版 ItemArmorUtility 无防御，故使用 0 护甲值材料
    /** 0.1.9.0: retired; a legacy shell that turns into a solar skin unit. */
    public static final DeferredItem<Item> SOLAR_HELMET = ITEMS.register("normal/item_solar_helmet",
        registryId -> new com.miophas.singularity_iteration.common.suit.core.LegacyArmor.Shell(com.miophas.singularity_iteration.common.item.armor.MioIcifArmorMaterials.UTILITY,
            net.minecraft.world.item.equipment.ArmorType.HELMET, new Item.Properties().setId(PortRegistryKeys.item(registryId)), com.miophas.singularity_iteration.common.suit.core.LegacyArmor::solarSkin));
    public static final DeferredItem<Item> STATIC_BOOTS = ITEMS.register("normal/item_static_boots", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 蒸汽涡轮（转子）：对齐 IC2——它是消耗品，寿命由配置 rotorlivetime 决定（默认 86400 秒 = 24h），
    // 损耗为 1 点 / 20 tick，因此"耐久上限 = 秒数"。扇叶只是合成它的材料，不消耗。
    public static final DeferredItem<Item> STEAM_TURBIN = ITEMS.register("normal/item_steam_turbin",
            registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).durability(com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_steam_kinetic_generator.ROTOR_LIVETIME_SECONDS)));
    public static final DeferredItem<Item> STEAM_TURBINE_BLADE = ITEMS.register("normal/item_steam_turbine_blade", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<mio_icif_sticky_dynamite_item> STICKY_DYNAMITE = ITEMS.register("normal/item_sticky_dynamite", registryId -> new mio_icif_sticky_dynamite_item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(16)));
    public static final DeferredItem<Item> STUFF = ITEMS.register("normal/item_stuff", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> SU_BAT = ITEMS.register("normal/item_su_bat", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TIN_EMPTY_CAN = ITEMS.register("normal/item_tin_empty_can", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    /** Canned food: fast to eat, 2 hunger + 3.2 saturation, returns the empty can (see TinCanFoodItem). */
    public static final DeferredItem<Item> TIN_FILLED_CAN = ITEMS.register("normal/item_tin_filled_can",
        registryId -> new com.miophas.singularity_iteration.common.item.food.TinCanFoodItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TOOL_MFSU_UPGRADE_KIT = ITEMS.register("normal/item_tool_mfsu_upgrade_kit", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // 0.1.11.170: real toolboxes (they were plain items: no GUI, nothing went in): 9 slots, and 27 for the advanced one
    public static final DeferredItem<Item> TOOLBOX = ITEMS.register("normal/item_toolbox", registryId -> new com.miophas.singularity_iteration.common.item.tools.mio_icif_toolbox(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> TOOLBOX_X = ITEMS.register("normal/item_toolbox_x", registryId -> new com.miophas.singularity_iteration.common.item.tools.mio_icif_toolbox(new Item.Properties().setId(PortRegistryKeys.item(registryId)), com.miophas.singularity_iteration.common.item.tools.mio_icif_toolbox.ADVANCED_SIZE));
    // 0.1.10.36: a reactor component (neutron source) instead of a plain item; the id stays for saves and recipes
    public static final DeferredItem<Item> TRITIUM_CELL = ITEMS.register("normal/item_tritium_cell",
        registryId -> new com.miophas.singularity_iteration.common.item.reactor.mio_icif_tritium_cell(new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(
            com.miophas.singularity_iteration.common.registry.mio_icif_data_components.REACTOR_COMPONENT_DATA.get(),
            com.miophas.singularity_iteration.common.item.component.ReactorComponentData.full(
                com.miophas.singularity_iteration.common.reactor.ReactorInventory.TRITIUM_LIFE))));
    /**
     * 0.1.11.92: deuterium for the fusion reactor. 0.1.11.94: the deuterium fuel rod (the id stays for saves and recipes): canned
     * from unstable hot water into an empty fuel rod; a neutron source in a fission reactor, fuel in the fusion reactor.
     */
    public static final DeferredItem<Item> DEUTERIUM_CELL = ITEMS.register("normal/item_deuterium_cell",
        registryId -> new com.miophas.singularity_iteration.common.item.reactor.mio_icif_deuterium_rod(new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(
            com.miophas.singularity_iteration.common.registry.mio_icif_data_components.REACTOR_COMPONENT_DATA.get(),
            com.miophas.singularity_iteration.common.item.component.ReactorComponentData.full(
                com.miophas.singularity_iteration.common.reactor.ReactorInventory.DEUTERIUM_LIFE))));
    /**
     * 0.1.11.137 (fusion overhaul F5): a frozen neon pellet for the fusion reactor's disruption mitigation (shattered pellet
     * injection): it shatters into the plasma just before a disruption and radiates its heat evenly onto the whole wall.
     */
    public static final DeferredItem<Item> FROZEN_NEON_PELLET = ITEMS.register("normal/item_frozen_neon_pellet", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> URAN_ENRICHED_CELL = ITEMS.register("normal/item_uran_enriched_cell", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> WEED = ITEMS.register("normal/item_weed", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> WEEDEX = ITEMS.register("normal/item_weedex", registryId -> new MatronHerbicideItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> HERBICIDE_MATRON = ITEMS.register("normal/item_herbicide_matron", registryId -> new MatronHerbicideItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> WEEDING_TROWEL = ITEMS.register("normal/item_weeding_trowel", registryId -> new WeedingTrowelItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<LatheTurningBlanksItem> WOODEN_TURNING_BLANKS = ITEMS.register("normal/item_wooden_turning_blanks", registryId -> new LatheTurningBlanksItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), LatheTurningBlanksItem.LatheMaterial.WOOD));
    public static final DeferredItem<Item> YOUNGSTER = ITEMS.register("normal/item_youngster", registryId -> new BoozeItem(BoozeItem.BoozeType.YOUNGSTER, new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // METS 移植材料
    public static final DeferredItem<Item> METS_SUPER_CIRCUIT = ITEMS.register("normal/item_super_circuit", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> METS_LIVING_CIRCUIT = ITEMS.register("normal/item_living_circuit", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> METS_LENS = ITEMS.register("normal/item_lens", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> METS_DIAMOND_LENS = ITEMS.register("normal/item_diamond_lens", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    public static final DeferredItem<Item> METS_FIELD_GENERATOR = ITEMS.register("normal/item_field_generator", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // METS 移植电池
    // 超级兰波顿水晶 - 100,000,000 EU, 8192 EU/t, Tier 5, 不可堆叠
    public static final DeferredItem<Item> SUPER_LAPOTRON_CRYSTAL = ITEMS.register("normal/item_super_lapotron_crystal", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 100000000, 100000000, "item_super_lapotron_crystal", 8192, 1, 16)); // 0.1.10.3: 空时可堆叠 16（默认电量组件保留，旧存档满电不丢）
    // 充电超级兰波顿水晶 - 400,000,000 EU, 8192 EU/t, Tier 5, 不可堆叠
    public static final DeferredItem<Item> CHARGING_SUPER_LAPOTRON_CRYSTAL = ITEMS.register("normal/item_charging_super_lapotron_crystal", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 400000000, 400000000, "item_charging_super_lapotron_crystal", 8192));
    // 锂电池 - 50,000 EU, 128 EU/t, Tier 2, 可堆叠16
    public static final DeferredItem<Item> LITHIUM_BATTERY = ITEMS.register("normal/item_lithium_battery", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 50000, 50000, "item_lithium_battery", 128, 16));
    // 高级锂电池 - 200,000 EU, 128 EU/t, Tier 2, 可堆叠16
    public static final DeferredItem<Item> ADV_LITHIUM_BATTERY = ITEMS.register("normal/item_adv_lithium_battery", registryId -> new mio_icif_bat(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 200000, 200000, "item_adv_lithium_battery", 128, 16));
    // 钍电池 - Integer.MAX_VALUE EU, 9 EU/t, 自动充电
    public static final DeferredItem<Item> THORIUM_BATTERY = ITEMS.register("normal/item_thorium_battery", registryId -> new ThoriumBatteryItem(new Item.Properties().setId(PortRegistryKeys.item(registryId))));
    // API 测试电池 - 纯 IBatteryItem 接口实现的超级蓝波顿水晶
    public static final DeferredItem<Item> SUPER_LAPOTRON_CRYSTAL_API = ITEMS.register("normal/item_super_lapotron_crystal_api", registryId -> new SuperLapotronCrystalAPI(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // 富集作物种子 (支持原版耕地和IC2作物架两种种植方式)
    public static final DeferredItem<Item> SEED_IRON_RICH = ITEMS.register("crop/iron_rich_seed", registryId -> new RichSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_blocks.CROP_IRON_RICH.get(), "ferru"));
    public static final DeferredItem<Item> SEED_COPPER_RICH = ITEMS.register("crop/copper_rich_seed", registryId -> new RichSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_blocks.CROP_COPPER_RICH.get(), "cyprium"));
    public static final DeferredItem<Item> SEED_TIN_RICH = ITEMS.register("crop/tin_rich_seed", registryId -> new RichSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_blocks.CROP_TIN_RICH.get(), "stagnium"));
    public static final DeferredItem<Item> SEED_TITANIUM_RICH = ITEMS.register("crop/titanium_rich_seed", registryId -> new RichSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_blocks.CROP_TITANIUM_RICH.get(), "titanium"));
    public static final DeferredItem<Item> SEED_LEAD_RICH = ITEMS.register("crop/lead_rich_seed", registryId -> new RichSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_blocks.CROP_LEAD_RICH.get(), "plumbiscus"));
    public static final DeferredItem<Item> SEED_URANIUM_RICH = ITEMS.register("crop/uranium_rich_seed", registryId -> new RichSeedItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)), mio_icif_blocks.CROP_URANIUM_RICH.get(), "uranium"));

    //CarryEvent
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }

}