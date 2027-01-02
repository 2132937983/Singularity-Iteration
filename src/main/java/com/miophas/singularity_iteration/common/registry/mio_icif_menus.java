package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.common.machine.solar.SolarPanel;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.SemifluidFuels;
import com.miophas.singularity_iteration.common.exchange.TradeBoxRules;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerMenu;
import com.miophas.singularity_iteration.common.machine.mining.MinerMenu;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorMenu;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorMenu;
import com.miophas.singularity_iteration.common.machine.processing.CompressorMenu;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceMenu;
import com.miophas.singularity_iteration.common.machine.processing.ExtractorMenu;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorMenu;
import com.miophas.singularity_iteration.common.menu.fusion.FusionControllerMenu;
import com.miophas.singularity_iteration.common.menu.fusion.FusionItemPortMenu;
import com.miophas.singularity_iteration.common.menu.generator.*;
import com.miophas.singularity_iteration.common.menu.huentity.*;
import com.miophas.singularity_iteration.common.menu.kuentity.*;
import com.miophas.singularity_iteration.common.menu.oilrig.OilRigPanelMenu;
import com.miophas.singularity_iteration.common.menu.producer.*;
import com.miophas.singularity_iteration.common.menu.storage.*;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.common.menu.wiring.SubstationMenu;
import com.miophas.singularity_iteration.common.menu.wiring.TesuOutputMenu;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@SuppressWarnings("null")
public class mio_icif_menus {

    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
        DeferredRegister.create(BuiltInRegistries.MENU, Singularity_Iteration.MOD_ID);

    /** A menu class that several machines share, each under its own type. */
    private interface Shared<M extends AbstractContainerMenu> { M open(MenuType<M> type, int id, Inventory inventory); }

    private static DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> solarPanel(String name, SolarPanel panel) {
        return shared(name, (type, id, inventory) -> new SolarPanelMenu(type, id, inventory, null, panel.chargeSlots));
    }

    private static <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> shared(String name, Shared<M> menu) {
        var type = new AtomicReference<MenuType<M>>();
        return MENU_TYPES.register(name, () -> {
            type.set(new MenuType<>((id, inventory) -> menu.open(type.get(), id, inventory), FeatureFlags.VANILLA_SET));
            return type.get();
        });
    }

    private static <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> menu(String name, MenuType.MenuSupplier<M> menu) {
        return MENU_TYPES.register(name, () -> new MenuType<>(menu, FeatureFlags.VANILLA_SET));
    }

    /** A menu whose client reads what the server wrote when it opened (the machine's place). */
    private static <M extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<M>> opened(String name, IContainerFactory<M> menu) {
        return MENU_TYPES.register(name, () -> IMenuTypeExtension.create(menu));
    }

    /** The fuel of the diesel generator. */
    public static final Predicate<Fluid> DIESEL = fluid -> fluid.isSame(mio_icif_fluids.DIESELOIL.get());
    public static final DeferredHolder<MenuType<?>, MenuType<ResinCollectorMenu>> RESIN_COLLECTOR_MENU = menu("resin_collector", ResinCollectorMenu::new);

    // ===== Generator =====
    public static final DeferredHolder<MenuType<?>, MenuType<ThermalGeneratorMenu>> THERMAL_GENERATOR_MENU_TYPE = menu("thermal_generator_menu", ThermalGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<GeoGeneratorMenu>> GEO_GENERATOR_MENU_TYPE = menu("geo_generator_menu", GeoGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> SOLAR_GENERATOR_MENU_TYPE = solarPanel("solar_generator_menu", SolarPanel.BASIC);
    public static final DeferredHolder<MenuType<?>, MenuType<GeomagneticGeneratorMenu>> GEOMAGNETIC_GENERATOR_MENU_TYPE = menu("geomagnetic_generator_menu", GeomagneticGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<EngineMenu<?>>> DIESEL_GENERATOR_MENU_TYPE = shared("diesel_generator_menu", (type, id, inventory) -> new EngineMenu<>(type, id, inventory, null, DIESEL));
    public static final DeferredHolder<MenuType<?>, MenuType<WindGeneratorMenu>> WIND_GENERATOR_MENU_TYPE = menu("wind_generator_menu", WindGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<WaterGeneratorMenu>> WATER_GENERATOR_MENU_TYPE = menu("water_generator_menu", WaterGeneratorMenu::new);

    // 0.1.11.15: the engine menu (the old semifluid menu stays the steam turbine's)
    public static final DeferredHolder<MenuType<?>, MenuType<EngineMenu<?>>> SEMIFLUID_GENERATOR_MENU_TYPE = shared("semifluid_generator_menu", (type, id, inventory) -> new EngineMenu<>(type, id, inventory, null, SemifluidFuels::accepts));

    /** 0.1.10.36: the steam turbine (the semifluid generator screen). */
    public static final DeferredHolder<MenuType<?>, MenuType<SteamTurbineMenu>> STEAM_TURBINE_MENU_TYPE = menu("steam_turbine_menu", SteamTurbineMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<StirlingGeneratorMenu<?>>> STIRLING_GENERATOR_MENU_TYPE = shared("stirling_generator_menu", (type, id, inventory) -> new StirlingGeneratorMenu<>(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<KineticGeneratorMenu<?>>> KINETIC_GENERATOR_MENU_TYPE = shared("kinetic_generator_menu", (type, id, inventory) -> new KineticGeneratorMenu<>(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<KineticGeneratorMenu<?>>> TURBO_KINETIC_GENERATOR_MENU_TYPE = shared("turbo_kinetic_generator_menu", (type, id, inventory) -> new KineticGeneratorMenu<>(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<KineticGeneratorMenu<?>>> TWIN_TURBO_KINETIC_GENERATOR_MENU_TYPE = shared("twin_turbo_kinetic_generator_menu", (type, id, inventory) -> new KineticGeneratorMenu<>(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<WindKineticGeneratorMenu>> WIND_KINETIC_GENERATOR_MENU_TYPE = menu("wind_kinetic_generator_menu", WindKineticGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<WaterKineticGeneratorMenu>> WATER_KINETIC_GENERATOR_MENU_TYPE = menu("water_kinetic_generator_menu", WaterKineticGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<StirlingKineticGeneratorMenu>> STIRLING_KINETIC_GENERATOR_MENU_TYPE = menu("stirling_kinetic_generator_menu", StirlingKineticGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SteamKineticGeneratorMenu>> STEAM_KINETIC_GENERATOR_MENU_TYPE = menu("steam_kinetic_generator_menu", SteamKineticGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<NuclearReactorGeneratorMenu>> NUCLEAR_REACTOR_GENERATOR_MENU_TYPE = menu("nuclear_reactor_generator_menu", NuclearReactorGeneratorMenu::new);
    // 0.1.11.92: the fusion reactor controller
    public static final DeferredHolder<MenuType<?>, MenuType<FusionControllerMenu>> FUSION_CONTROLLER_MENU_TYPE = menu("fusion_controller_menu", FusionControllerMenu::new);
    // 0.1.11.97: the fuel injection port and the disruption mitigation port (one menu type each: the client builds the slots)
    public static final DeferredHolder<MenuType<?>, MenuType<FusionItemPortMenu>> FUSION_FUEL_PORT_MENU_TYPE = menu("fusion_fuel_port_menu", FusionItemPortMenu::fuel);
    public static final DeferredHolder<MenuType<?>, MenuType<FusionItemPortMenu>> FUSION_COOLANT_PORT_MENU_TYPE = menu("fusion_mitigation_port_menu", FusionItemPortMenu::coolant);
    public static final DeferredHolder<MenuType<?>, MenuType<ReactorFluidPortMenu>> REACTOR_FLUID_PORT_MENU_TYPE = menu("reactor_fluid_port_menu", ReactorFluidPortMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<FluidReactorMenu>> FLUID_REACTOR_MENU_TYPE = menu("fluid_reactor_menu", FluidReactorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<NukeMenu>> NUKE_MENU_TYPE = menu("nuke_menu", NukeMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<RTGeneratorMenu>> RT_GENERATOR_MENU_TYPE = menu("rt_generator_menu", RTGeneratorMenu::new);

    // ===== Advanced Solar Panels =====
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> ADVANCED_SOLAR_PANEL_MENU_TYPE = solarPanel("advanced_solar_panel_menu", SolarPanel.ADVANCED);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> HYBRID_SOLAR_PANEL_MENU_TYPE = solarPanel("hybrid_solar_panel_menu", SolarPanel.HYBRID);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> ULTIMATE_HYBRID_SOLAR_PANEL_MENU_TYPE = solarPanel("ultimate_hybrid_solar_panel_menu", SolarPanel.ULTIMATE_HYBRID);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> QUANTUM_SOLAR_PANEL_MENU_TYPE = solarPanel("quantum_solar_panel_menu", SolarPanel.QUANTUM);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> METS_ADVANCED_SOLAR_GENERATOR_MENU_TYPE = solarPanel("mets_advanced_solar_generator_menu", SolarPanel.METS_ADVANCED);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> PHOTON_RESONANCE_SOLAR_GENERATOR_MENU_TYPE = solarPanel("photon_resonance_solar_generator_menu", SolarPanel.PHOTON_RESONANCE);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarPanelMenu>> ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR_MENU_TYPE = solarPanel("ultimate_photon_resonance_solar_generator_menu", SolarPanel.ULTIMATE_PHOTON_RESONANCE);
    public static final DeferredHolder<MenuType<?>, MenuType<QuantumGeneratorMenu>> QUANTUM_GENERATOR_MENU_TYPE = menu("quantum_generator_menu", QuantumGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<DropGeneratorMenu>> DROP_GENERATOR_MENU_TYPE = shared("drop_generator_menu", (type, id, inventory) -> new DropGeneratorMenu(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<DropGeneratorMenu>> ADVANCED_DROP_GENERATOR_MENU_TYPE = shared("advanced_drop_generator_menu", (type, id, inventory) -> new DropGeneratorMenu(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<StirlingGeneratorMenu<?>>> ADVANCED_STIRLING_GENERATOR_MENU_TYPE = shared("advanced_stirling_generator_menu", (type, id, inventory) -> new StirlingGeneratorMenu<>(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<EngineMenu<?>>> ADVANCED_SEMIFLUID_GENERATOR_MENU_TYPE = shared("advanced_semifluid_generator_menu", (type, id, inventory) -> new EngineMenu<>(type, id, inventory, null, SemifluidFuels::accepts));
    public static final DeferredHolder<MenuType<?>, MenuType<ExperienceGeneratorMenu>> EXPERIENCE_GENERATOR_MENU_TYPE = shared("experience_generator_menu", (type, id, inventory) -> new ExperienceGeneratorMenu(type, id, inventory, null));
    public static final DeferredHolder<MenuType<?>, MenuType<ExperienceGeneratorMenu>> ADVANCED_EXPERIENCE_GENERATOR_MENU_TYPE = shared("advanced_experience_generator_menu", (type, id, inventory) -> new ExperienceGeneratorMenu(type, id, inventory, null));

    // ===== HUEntity =====
    public static final DeferredHolder<MenuType<?>, MenuType<HeatGeneratorElcMenu>> HEAT_GENERATOR_ELC_MENU_TYPE = menu("heat_generator_elc_menu", HeatGeneratorElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SolidHeatGeneratorMenu>> SOLID_HEAT_GENERATOR_MENU_TYPE = menu("solid_heat_generator_menu", SolidHeatGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<FluidHeatGeneratorMenu>> FLUID_HEAT_GENERATOR_MENU_TYPE = menu("fluid_heat_generator_menu", FluidHeatGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<HeatSourceFluidMenu>> HEAT_SOURCE_FLUID_MENU_TYPE = menu("heat_source_fluid_menu", HeatSourceFluidMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<RTHeatGeneratorMenu>> RT_HEAT_GENERATOR_MENU_TYPE = menu("rt_heat_generator_menu", RTHeatGeneratorMenu::new);

    // ===== KUEntity =====
    public static final DeferredHolder<MenuType<?>, MenuType<KineticGeneratorElcMenu>> KINETIC_GENERATOR_ELC_MENU_TYPE = menu("kinetic_generator_elc_menu", KineticGeneratorElcMenu::new);

    // ===== Producer =====
    public static final DeferredHolder<MenuType<?>, MenuType<ElectricFurnaceMenu>> FURNACE_ELC_MENU_TYPE = menu("furnace_elc_menu", ElectricFurnaceMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MaceratorMenu>> POWDER_ELC_MENU_TYPE = menu("powder_elc_menu", MaceratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<AdvancedMaceratorMenu>> POWDER_ADVANCED_ELC_MENU_TYPE = menu("powder_advanced_elc_menu", AdvancedMaceratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<WasherElcMenu>> WASHER_ELC_MENU_TYPE = menu("washer_elc_menu", WasherElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<FermenterElcMenu>> FERMENTER_ELC_MENU_TYPE = menu("fermenter_elc_menu", FermenterElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<OilRefineryElcMenu>> OIL_REFINERY_ELC_MENU_TYPE = menu("oil_refinery_elc_menu", OilRefineryElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<BlastFurnaceMenu>> BLAST_FURNACE_MENU_TYPE = menu("blast_furnace_menu", BlastFurnaceMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<BlastFurnaceElcMenu>> BLAST_FURNACE_ELC_MENU_TYPE = menu("blast_furnace_elc_menu", BlastFurnaceElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<BlastFurnaceAdvancedMenu>> BLAST_FURNACE_ADVANCED_MENU_TYPE = menu("blast_furnace_advanced_menu", BlastFurnaceAdvancedMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SteamGeneratorMenu>> STEAM_GENERATOR_MENU_TYPE = menu("steam_generator_menu", SteamGeneratorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SteamRepressurizerMenu>> STEAM_REPRESSURIZER_MENU_TYPE = menu("steam_repressurizer_menu", SteamRepressurizerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SolarDistillerMenu>> SOLAR_DISTILLER_MENU_TYPE = menu("solar_distiller_menu", SolarDistillerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<CondenserMenu>> CONDENSER_MENU_TYPE = menu("condenser_menu", CondenserMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<BlockCutterMenu>> BLOCK_CUTTER_MENU_TYPE = menu("block_cutter_menu", BlockCutterMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> LATHE_MENU_TYPE = menu("lathe_menu", LatheMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ExtractorMenu>> EXTRACTOR_ELC_MENU_TYPE = menu("extractor_elc_menu", ExtractorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<CompressorMenu>> COMPRESSOR_ELC_MENU_TYPE = menu("compressor_elc_menu", CompressorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<AdvancedCompressorMenu>> COMPRESSOR_ADVANCED_ELC_MENU_TYPE = menu("compressor_advanced_elc_menu", AdvancedCompressorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<CannerElcMenu>> CANNER_ELC_MENU_TYPE = menu("canner_elc_menu", CannerElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MinerMenu>> MINER_ELC_MENU_TYPE = menu("miner_elc_menu", MinerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<AdvancedMinerMenu>> ADVANCED_MINER_ELC_MENU_TYPE = opened("advanced_miner_elc_menu", AdvancedMinerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<PumpElcMenu>> PUMP_ELC_MENU_TYPE = menu("pump_elc_menu", PumpElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ElectrolyzerElcMenu>> ELECTROLYZER_MENU_TYPE = menu("electrolyzer_menu", ElectrolyzerElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<RecyclerElcMenu>> RECYCLER_ELC_MENU_TYPE = menu("recycler_elc_menu", RecyclerElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<InductionElcMenu>> INDUCTION_ELC_MENU_TYPE = menu("induction_elc_menu", InductionElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MatterElcMenu>> MATTER_ELC_MENU_TYPE = menu("matter_elc_menu", MatterElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<LargeFabricatorCoreMenu>> LARGE_FABRICATOR_CORE_MENU_TYPE = menu("large_fabricator_core_menu", LargeFabricatorCoreMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<NeutronPolymerizerMenu>> NEUTRON_POLYMERIZER_MENU_TYPE = menu("neutron_polymerizer_menu", NeutronPolymerizerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MetalFormerMenu>> METAL_FORMER_MENU_TYPE = menu("metal_former_menu", MetalFormerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MetalFormerAdvancedMenu>> METAL_FORMER_ADVANCED_MENU_TYPE = menu("metal_former_advanced_menu", MetalFormerAdvancedMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<CentrifugeElcMenu>> CENTRIFUGE_ELC_MENU_TYPE = menu("centrifuge_elc_menu", CentrifugeElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<FutureElcMenu>> FUTURE_ELC_MENU_TYPE = menu("future_elc_menu", FutureElcMenu::new);

    /** 0.1.10.27 (X2): the Trade Terminal. */
    public static final DeferredHolder<MenuType<?>, MenuType<TradeTerminalMenu>> TRADE_TERMINAL_MENU_TYPE = menu("trade_terminal_menu", TradeTerminalMenu::new);

    /** 0.1.10.42: the Basic and the Advanced Trade Box (a type per tier: the open buffer carries the position only). */
    public static final DeferredHolder<MenuType<?>, MenuType<TradeBoxMenu>> TRADE_BOX_MENU_TYPE = menu("trade_box_menu", (id, inventory) -> new TradeBoxMenu(id, inventory, TradeBoxRules.BASIC));
    public static final DeferredHolder<MenuType<?>, MenuType<TradeBoxMenu>> TRADE_BOX_ADVANCED_MENU_TYPE = menu("trade_box_advanced_menu", (id, inventory) -> new TradeBoxMenu(id, inventory, TradeBoxRules.ADVANCED));
    public static final DeferredHolder<MenuType<?>, MenuType<RedstoneReactorCoolantInjectorMenu>> REDSTONE_REACTOR_COOLANT_INJECTOR_MENU_TYPE = menu("redstone_reactor_coolant_injector_menu", RedstoneReactorCoolantInjectorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<LapisReactorCoolantInjectorMenu>> LAPIS_REACTOR_COOLANT_INJECTOR_MENU_TYPE = menu("lapis_reactor_coolant_injector_menu", LapisReactorCoolantInjectorMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MagnetizerMenu>> MAGNETIZER_MENU_TYPE = menu("magnetizer_menu", MagnetizerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MatronElcMenu>> MATRON_ELC_MENU_TYPE = menu("matron_elc_menu", MatronElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<HarvestElcMenu>> HARVEST_ELC_MENU_TYPE = menu("harvest_elc_menu", HarvestElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ScannerElcMenu>> SCANNER_ELC_MENU_TYPE = menu("scanner_elc_menu", ScannerElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<MolecularTransformerMenu>> MOLECULAR_TRANSFORMER_MENU_TYPE = menu("molecular_transformer_menu", MolecularTransformerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<PatternStorageMenu>> PATTERN_STORAGE_MENU_TYPE = menu("pattern_storage_menu", PatternStorageMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ReplicatorElcMenu>> REPLICATOR_ELC_MENU_TYPE = menu("replicator_elc_menu", ReplicatorElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ItemBufferMenu>> ITEM_BUFFER_MENU_TYPE = menu("item_buffer_menu", ItemBufferMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<SorterElcMenu>> SORTER_ELC_MENU_TYPE = opened("sorter_elc_menu", SorterElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ItemDistributorElcMenu>> ITEM_DISTRIBUTOR_ELC_MENU_TYPE = opened("item_distributor_elc_menu", ItemDistributorElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<FluidDistributorElcMenu>> FLUID_DISTRIBUTOR_ELC_MENU_TYPE = opened("fluid_distributor_elc_menu", FluidDistributorElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<WeightedFluidDistributorElcMenu>> WEIGHTED_FLUID_DISTRIBUTOR_ELC_MENU_TYPE = opened("weighted_fluid_distributor_elc_menu", WeightedFluidDistributorElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<FluidRegulatorElcMenu>> FLUID_REGULATOR_ELC_MENU_TYPE = opened("fluid_regulator_elc_menu", FluidRegulatorElcMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<BatchCrafterMenu>> BATCH_CRAFTER_MENU_TYPE = opened("batch_crafter_menu", BatchCrafterMenu::new);

    // Energy management terminal
    public static final DeferredHolder<MenuType<?>, MenuType<EnergyTerminalMenu>> ENERGY_TERMINAL_MENU_TYPE = opened("energy_terminal_menu", EnergyTerminalMenu::new);

    // Laser defence towers (both variants share one menu)
    public static final DeferredHolder<MenuType<?>, MenuType<LaserTowerMenu>> LASER_TOWER_MENU_TYPE = menu("laser_tower_menu", LaserTowerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<CreativeGeneratorMenu>> CREATIVE_GENERATOR_MENU_TYPE = menu("creative_generator_menu", CreativeGeneratorMenu::new);

    /** 0.1.11.477: a substation: its bus and its lines. */
    public static final DeferredHolder<MenuType<?>, MenuType<SubstationMenu>> SUBSTATION_MENU_TYPE = menu("substation_menu", SubstationMenu::new);

    // 0.1.11.191: the TESU output port's screen (its output in EU/t)
    public static final DeferredHolder<MenuType<?>, MenuType<TesuOutputMenu>> TESU_OUTPUT_MENU_TYPE = opened("tesu_output_menu", TesuOutputMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<ChunkLoaderMenu>> CHUNK_LOADER_MENU_TYPE = opened("chunk_loader_menu", ChunkLoaderMenu::new);

    // Industrial workbench menu
    public static final DeferredHolder<MenuType<?>, MenuType<IndustrialWorkbenchMenu>> INDUSTRIAL_WORKBENCH_MENU_TYPE = menu("industrial_workbench_menu", IndustrialWorkbenchMenu::new);

    // ===== Storage =====
    public static final DeferredHolder<MenuType<?>, MenuType<BatBoxMenu>> BAT_BOX_MENU_TYPE = menu("bat_box_menu", BatBoxMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<TransformerMenu>> TRANSFORMER_MENU_TYPE = menu("transformer_menu", TransformerMenu::new);
    public static final DeferredHolder<MenuType<?>, MenuType<StorageBoxMenu>> STORAGE_BOX_MENU_27 = menu("storage_box_menu_27", (id, inv) -> new StorageBoxMenu(id, inv, 27));
    public static final DeferredHolder<MenuType<?>, MenuType<StorageBoxMenu>> STORAGE_BOX_MENU_45 = menu("storage_box_menu_45", (id, inv) -> new StorageBoxMenu(id, inv, 45));
    public static final DeferredHolder<MenuType<?>, MenuType<StorageBoxMenu>> STORAGE_BOX_MENU_63 = menu("storage_box_menu_63", (id, inv) -> new StorageBoxMenu(id, inv, 63));
    public static final DeferredHolder<MenuType<?>, MenuType<StorageBoxMenu>> STORAGE_BOX_MENU_84 = menu("storage_box_menu_84", (id, inv) -> new StorageBoxMenu(id, inv, 84));
    public static final DeferredHolder<MenuType<?>, MenuType<StorageBoxMenu>> STORAGE_BOX_MENU_126 = menu("storage_box_menu_126", (id, inv) -> new StorageBoxMenu(id, inv, 126));

    // ===== Barrel =====
    public static final DeferredHolder<MenuType<?>, MenuType<BarrelMenu>> BARREL_MENU_TYPE = menu("barrel_menu", BarrelMenu::new);

    // ===== GESU =====
    public static final DeferredHolder<MenuType<?>, MenuType<GESUCoreMenu>> GESU_CORE_MENU_TYPE = menu("gesu_core_menu", GESUCoreMenu::new);
    /** 0.1.11.157: the TESU controller. */
    public static final DeferredHolder<MenuType<?>, MenuType<TesuControllerMenu>> TESU_CONTROLLER_MENU_TYPE = menu("tesu_controller_menu", TesuControllerMenu::new);

    // ===== OilRig =====
    public static final DeferredHolder<MenuType<?>, MenuType<OilRigPanelMenu>> OIL_RIG_PANEL_MENU_TYPE = menu("oil_rig_panel_menu", OilRigPanelMenu::new);

    public static void register(IEventBus eventBus) {
        MENU_TYPES.register(eventBus);
    }
}