package com.miophas.singularity_iteration.common.item.reactor;

import com.miophas.singularity_iteration.common.registry.PortRegistryKeys;

import com.miophas.singularity_iteration.common.item.component.FuelRodDurability;
import com.miophas.singularity_iteration.common.item.component.ReactorComponentData;
import com.miophas.singularity_iteration.common.reactor.ReactorInventory;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("null")
public class mio_icif_reactors {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Singularity_Iteration.MOD_ID);

    // ????????????
    public static final DeferredItem<mio_icif_heat_exchanger> COLLANT_SIMPLE = ITEMS.register("reactor/item_reactor_collant_simple",
        registryId -> new mio_icif_heat_exchanger(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(10000)), 10000));
    public static final DeferredItem<mio_icif_heat_exchanger> COLLANT_TRIPLE = ITEMS.register("reactor/item_reactor_collant_triple",
        registryId -> new mio_icif_heat_exchanger(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(30000)), 30000));
    public static final DeferredItem<mio_icif_heat_exchanger> COOLANT_SIX = ITEMS.register("reactor/item_reactor_coolant_six",
        registryId -> new mio_icif_heat_exchanger(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(60000)), 60000));

    // ????
    // ???????20000?????????20000
    public static final DeferredItem<mio_icif_redstone_condensator> CONDENSATOR = ITEMS.register("reactor/item_reactor_condensator",
        registryId -> new mio_icif_redstone_condensator(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(20000))));
    // ????????100000?????????20000??????40000
    public static final DeferredItem<mio_icif_lapis_condensator> CONDENSATOR_LAP = ITEMS.register("reactor/item_reactor_condensator_lap",
        registryId -> new mio_icif_lapis_condensator(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(100000))));

    // ????
    // ???????2500????????2???????1
    public static final DeferredItem<mio_icif_basic_heat_switch> HEAT_SWITCH = ITEMS.register("reactor/item_reactor_heat_switch",
        registryId -> new mio_icif_basic_heat_switch(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_basic_heat_switch.MAX_HEAT))));
    public static final DeferredItem<mio_icif_reactor_heat_switch> HEAT_SWITCH_CORE = ITEMS.register("reactor/item_reactor_heat_switch_core",
        registryId -> new mio_icif_reactor_heat_switch(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_reactor_heat_switch.MAX_HEAT))));
    public static final DeferredItem<mio_icif_component_heat_switch> HEAT_SWITCH_SPREAD = ITEMS.register("reactor/item_reactor_heat_switch_spread",
        registryId -> new mio_icif_component_heat_switch(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_component_heat_switch.MAX_HEAT))));
    public static final DeferredItem<mio_icif_advanced_heat_switch> DIAMOND_HEAT_SWITCH = ITEMS.register("reactor/item_reactor_diamond_heat_switch",
        registryId -> new mio_icif_advanced_heat_switch(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_advanced_heat_switch.MAX_HEAT))));

    // ??????10000?????????12/??????????
    public static final DeferredItem<mio_icif_advanced_heat_vent> DIAMOND_VENT = ITEMS.register("reactor/item_reactor_diamond_vent",
        registryId -> new mio_icif_advanced_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_advanced_heat_vent.MAX_HEAT))));

    // 加热元件（IC2 ItemReactorHeatpack(1000,1)）：堆温未满时向四邻元件注入热量
    public static final DeferredItem<mio_icif_heatpack> HEATPACK = ITEMS.register("reactor/item_reactor_heatpack",
        registryId -> new mio_icif_heatpack(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // ??????10000?????????1/???????????
    public static final DeferredItem<mio_icif_basic_heat_vent> VENT = ITEMS.register("reactor/item_reactor_vent",
        registryId -> new mio_icif_basic_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_basic_heat_vent.MAX_HEAT))));

    // ????????????????????????????/??
    public static final DeferredItem<mio_icif_component_heat_vent> VENT_SPREAD = ITEMS.register("reactor/item_reactor_vent_spread",
        registryId -> new mio_icif_component_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(0))));

    // ???????10000?????????5/????????5/??
    public static final DeferredItem<mio_icif_reactor_heat_vent> VENT_CORE = ITEMS.register("reactor/item_reactor_vent_core",
        registryId -> new mio_icif_reactor_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_reactor_heat_vent.MAX_HEAT))));

    // ??????10000?????????10/????????36/??
    public static final DeferredItem<mio_icif_overclocked_heat_vent> OVERCLOCKED_HEAT_VENT = ITEMS.register("reactor/item_reactor_golden_vent",
        registryId -> new mio_icif_overclocked_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(mio_icif_overclocked_heat_vent.MAX_HEAT))));

    // ??????4000?????????36/??????????
    public static final DeferredItem<mio_icif_heat_vent> IRIDIUM_HEAT_VENT = ITEMS.register("reactor/item_reactor_iridium_vent",
        registryId -> new mio_icif_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(4000)),
            4000, 36, 0));
    // ????????4000?????????56/????????72/??
    public static final DeferredItem<mio_icif_heat_vent> IRIDIUM_OVERCLOCKED_HEAT_VENT = ITEMS.register("reactor/item_reactor_iridium_oc_vent",
        registryId -> new mio_icif_heat_vent(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(4000)),
            4000, 56, 72));

    // ????????
    // ?????????+1000?????5%????
    public static final DeferredItem<mio_icif_reactor_plating> PLATE = ITEMS.register("reactor/item_reactor_plate",
        registryId -> new mio_icif_reactor_plating(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 1000, 5));
    // ?????????+500?????10%????
    public static final DeferredItem<mio_icif_reactor_plating> EXPLOSIVE_PLATE = ITEMS.register("reactor/item_reactor_explosive_plate",
        registryId -> new mio_icif_reactor_plating(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 500, 10));
    // IC2 heat plating provides +2000 hull heat. Its custom explosion reduction remains unchanged.
    public static final DeferredItem<mio_icif_reactor_plating> HEAT_PLATE = ITEMS.register("reactor/item_reactor_heat_plate",
        registryId -> new mio_icif_reactor_plating(new Item.Properties().setId(PortRegistryKeys.item(registryId)), 2000, 1));

    // ???????????????????????????
    public static final DeferredItem<Item> URANIUM_SIMPLE_DEPLETED = ITEMS.register("reactor/item_reactor_uranium_simple_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> URANIUM_DUAL_DEPLETED = ITEMS.register("reactor/item_reactor_uranium_dual_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> URANIUM_QUAD_DEPLETED = ITEMS.register("reactor/item_reactor_uranium_quad_deplete", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> MOX_SIMPLE_DEPLETED = ITEMS.register("reactor/item_reactor_mox_simple_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> MOX_DUAL_DEPLETED = ITEMS.register("reactor/item_reactor_mox_dual_deplete", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> MOX_QUAD_DEPLETED = ITEMS.register("reactor/item_reactor_mox_quad_deplete", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));

    // ???- ?????5 EU/t, 4 HU/t, 10000 tick???
    public static final DeferredItem<mio_icif_nuclear_reactor> URANIUM_SIMPLE = ITEMS.register("reactor/item_reactor_uranium_simple",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(20000)),
            20000, 5, 4, mio_icif_nuclear_reactor.FuelRodType.SINGLE, () -> URANIUM_SIMPLE_DEPLETED.get()));

    // IC2 fuel rods all consume one durability per 20-tick reactor cycle.
    public static final DeferredItem<mio_icif_nuclear_reactor> URANIUM_DUAL = ITEMS.register("reactor/item_reactor_uranium_dual",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(20000)),
            20000, 5, 4, mio_icif_nuclear_reactor.FuelRodType.DUAL, () -> URANIUM_DUAL_DEPLETED.get()));

    // Quad rods have the same cycle lifetime; their advantage is output density, not total lifetime.
    public static final DeferredItem<mio_icif_nuclear_reactor> URANIUM_QUAD = ITEMS.register("reactor/item_reactor_uranium_quad",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(20000)),
            20000, 5, 4, mio_icif_nuclear_reactor.FuelRodType.QUAD, () -> URANIUM_QUAD_DEPLETED.get()));

    // ???- MOX????10 EU/t, 8 HU/t, 10000 tick??????????????
    public static final DeferredItem<mio_icif_mox_reactor> MOX_SIMPLE = ITEMS.register("reactor/item_reactor_mox_simple",
        registryId -> new mio_icif_mox_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(10000)),
            10000, 5, 4, mio_icif_nuclear_reactor.FuelRodType.SINGLE, () -> MOX_SIMPLE_DEPLETED.get()));

    // MOX???????
    public static final DeferredItem<mio_icif_mox_reactor> MOX_DUAL = ITEMS.register("reactor/item_reactor_mox_dual",
        registryId -> new mio_icif_mox_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(10000)),
            10000, 5, 4, mio_icif_nuclear_reactor.FuelRodType.DUAL, () -> MOX_DUAL_DEPLETED.get()));

    // MOX???????
    public static final DeferredItem<mio_icif_mox_reactor> MOX_QUAD = ITEMS.register("reactor/item_reactor_mox_quad",
        registryId -> new mio_icif_mox_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(10000)),
            10000, 5, 4, mio_icif_nuclear_reactor.FuelRodType.QUAD, () -> MOX_QUAD_DEPLETED.get()));

    // 0.1.10.36: IC2C steam vents (heat 1100; self / hull pull 12/0, 10/10, 40/72, 24/0). In a steam reactor they make steam
    // from their heat (ReactorCycle STEAM_VENT); in any other reactor they are ordinary vents.
    public static final DeferredItem<mio_icif_steam_vent> STEAM_VENT = ITEMS.register("reactor/item_reactor_steam_vent",
        registryId -> new mio_icif_steam_vent(new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(),
            ReactorComponentData.full(ReactorInventory.STEAM_VENT_HEAT)), ReactorInventory.STEAM_VENT_HEAT, 12, 0));
    public static final DeferredItem<mio_icif_steam_vent> STEAM_VENT_CORE = ITEMS.register("reactor/item_reactor_steam_vent_core",
        registryId -> new mio_icif_steam_vent(new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(),
            ReactorComponentData.full(ReactorInventory.STEAM_VENT_HEAT)), ReactorInventory.STEAM_VENT_HEAT, 10, 10));
    public static final DeferredItem<mio_icif_steam_vent> STEAM_VENT_OVERCLOCKED = ITEMS.register("reactor/item_reactor_steam_vent_overclocked",
        registryId -> new mio_icif_steam_vent(new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(),
            ReactorComponentData.full(ReactorInventory.STEAM_VENT_HEAT)), ReactorInventory.STEAM_VENT_HEAT, 40, 72));
    public static final DeferredItem<mio_icif_steam_vent> STEAM_VENT_ADVANCED = ITEMS.register("reactor/item_reactor_steam_vent_advanced",
        registryId -> new mio_icif_steam_vent(new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(),
            ReactorComponentData.full(ReactorInventory.STEAM_VENT_HEAT)), ReactorInventory.STEAM_VENT_HEAT, 24, 0));

    // 0.1.10.36: proton fuel rods (Industrial Upgrade style): 1.5x the heat of uranium, 40000 cycles; 0.1.10.38: EU like MOX (1x-5x).
    // The energy / heat arguments (15 / 6) are legacy-API values only; ReactorCycle uses the profile of ReactorInventory.
    public static final DeferredItem<Item> PROTON_SIMPLE_DEPLETED = ITEMS.register("reactor/item_reactor_proton_simple_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> PROTON_DUAL_DEPLETED = ITEMS.register("reactor/item_reactor_proton_dual_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<Item> PROTON_QUAD_DEPLETED = ITEMS.register("reactor/item_reactor_proton_quad_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<mio_icif_nuclear_reactor> PROTON_SIMPLE = ITEMS.register("reactor/item_reactor_proton_simple",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(ReactorInventory.PROTON_LIFE)),
            ReactorInventory.PROTON_LIFE, 15, 6, mio_icif_nuclear_reactor.FuelRodType.SINGLE, () -> PROTON_SIMPLE_DEPLETED.get()));
    public static final DeferredItem<mio_icif_nuclear_reactor> PROTON_DUAL = ITEMS.register("reactor/item_reactor_proton_dual",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(ReactorInventory.PROTON_LIFE)),
            ReactorInventory.PROTON_LIFE, 15, 6, mio_icif_nuclear_reactor.FuelRodType.DUAL, () -> PROTON_DUAL_DEPLETED.get()));
    public static final DeferredItem<mio_icif_nuclear_reactor> PROTON_QUAD = ITEMS.register("reactor/item_reactor_proton_quad",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(ReactorInventory.PROTON_LIFE)),
            ReactorInventory.PROTON_LIFE, 15, 6, mio_icif_nuclear_reactor.FuelRodType.QUAD, () -> PROTON_QUAD_DEPLETED.get()));
    // 0.1.10.38: the octuple proton rod (two quads in one slot), its casing and the Proton Shard (Industrial Upgrade's proton:
    // 1 plutonium in the Molecular Transformer)
    public static final DeferredItem<Item> PROTON_OCTUPLE_DEPLETED = ITEMS.register("reactor/item_reactor_proton_octuple_depleted", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(64)));
    public static final DeferredItem<mio_icif_nuclear_reactor> PROTON_OCTUPLE = ITEMS.register("reactor/item_reactor_proton_octuple",
        registryId -> new mio_icif_nuclear_reactor(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.FUEL_ROD_DURABILITY.get(), FuelRodDurability.full(ReactorInventory.PROTON_LIFE)),
            ReactorInventory.PROTON_LIFE, 30, 12, mio_icif_nuclear_reactor.FuelRodType.OCTUPLE, () -> PROTON_OCTUPLE_DEPLETED.get()));
    public static final DeferredItem<Item> PROTON_OCTUPLE_CASING = ITEMS.register("reactor/item_proton_octuple_casing", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(16)));
    public static final DeferredItem<Item> PROTON_SHARD = ITEMS.register("reactor/item_proton_shard", registryId -> new Item(new Item.Properties().setId(PortRegistryKeys.item(registryId))));

    // ?????
    // ????????30000???????????????????????
    public static final DeferredItem<mio_icif_neutron_reflector> REFLECTOR = ITEMS.register("reactor/item_reactor_reflector",
        registryId -> new mio_icif_neutron_reflector(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(30000)), 30000));
    // ????????120000???????????????????????
    public static final DeferredItem<mio_icif_neutron_reflector> THICK_REFLECTOR = ITEMS.register("reactor/item_reactor_thick_reflector",
        registryId -> new mio_icif_neutron_reflector(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(120000)), 120000));
    // 铱中子反射板（IC2 ItemReactorIridiumReflector）：无限耐久，容量 0 即不磨损
    public static final DeferredItem<mio_icif_iridium_reflector> IRIDIUM_REFLECTOR = ITEMS.register("reactor/item_reactor_iridium_reflector",
        registryId -> new mio_icif_iridium_reflector(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(0))));
    // 锂单元（IC2 ItemReactorLithiumCell）：受脉冲按 堆温/3000 增殖，满值后变成氚燃料棒
    public static final DeferredItem<mio_icif_lithium_cell> LITHIUM_CELL = ITEMS.register("reactor/item_reactor_lithium_cell",
        registryId -> new mio_icif_lithium_cell(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(ReactorInventory.LITHIUM_THRESHOLD))));
    // 近衰变同位素棒（IC2 ItemReactorDepletedUranium）：受脉冲按 1 + 堆温/3000 增殖，满值后变成重新浓缩的铀
    public static final DeferredItem<mio_icif_isotope_rod> ISOTOPE_ROD = ITEMS.register("reactor/item_reactor_isotope_rod",
        registryId -> new mio_icif_isotope_rod(
            new Item.Properties().setId(PortRegistryKeys.item(registryId)).component(mio_icif_data_components.REACTOR_COMPONENT_DATA.get(), ReactorComponentData.full(ReactorInventory.ISOTOPE_THRESHOLD))));


    /** 0.1.10.12: the blackbox a failed reactor drops (opens the accident audit). Not a reactor component. */
    public static final DeferredItem<ReactorBlackboxItem> REACTOR_BLACKBOX = ITEMS.register("reactor/item_reactor_blackbox",
        registryId -> new ReactorBlackboxItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1).fireResistant()
            .rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    /** 0.1.11.76: records a reactor layout and projects it onto other reactors as a guide (the card slot of the reactor screens). */
    public static final DeferredItem<ReactorConfigCardItem> REACTOR_CONFIG_CARD = ITEMS.register("reactor/item_reactor_config_card",
        registryId -> new ReactorConfigCardItem(new Item.Properties().setId(PortRegistryKeys.item(registryId)).stacksTo(1)));

    // ??
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}