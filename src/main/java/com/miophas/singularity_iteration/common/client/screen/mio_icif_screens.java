package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceAdvancedMenu;
import com.miophas.singularity_iteration.common.menu.producer.BlastFurnaceMenu;
import static com.miophas.singularity_iteration.common.menu.tool.mio_icif_tool_menus.*;
import static com.miophas.singularity_iteration.common.registry.mio_icif_menus.*;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Which screen shows a menu. */
@SuppressWarnings("null")
public class mio_icif_screens {
    public static void register(IEventBus eventBus) { eventBus.addListener(mio_icif_screens::registerMenuScreens); }

    private static void registerMenuScreens(RegisterMenuScreensEvent event) {
        // the tools; the futures trader uses the panel of the futures machine
        event.register(TOOLBOX_MENU.get(), ToolboxScreen::new);
        event.register(OD_SCANNER_MENU.get(), mio_icif_gui_od_scanner::new);
        event.register(EU_METER_MENU.get(), mio_icif_gui_eu_meter::new);
        event.register(CROP_ANALYZER_MENU.get(), mio_icif_gui_crop_analyzer::new);
        event.register(PORTABLE_FUTURES_MENU.get(), mio_icif_gui_future_elc::new);
        // the blocks
        event.register(THERMAL_GENERATOR_MENU_TYPE.get(), mio_icif_gui_Thermal_Generator::new);
        event.register(BAT_BOX_MENU_TYPE.get(), mio_icif_gui_bat_box::new);
        event.register(FURNACE_ELC_MENU_TYPE.get(), ElectricFurnaceScreen::new);
        event.register(POWDER_ELC_MENU_TYPE.get(), MaceratorScreen::new);
        event.register(POWDER_ADVANCED_ELC_MENU_TYPE.get(), AdvancedMaceratorScreen::new);
        event.register(COMPRESSOR_ADVANCED_ELC_MENU_TYPE.get(), AdvancedCompressorScreen::new);
        event.register(METAL_FORMER_ADVANCED_MENU_TYPE.get(), mio_icif_gui_metal_former_advanced::new);
        event.register(WASHER_ELC_MENU_TYPE.get(), mio_icif_gui_washer_elc::new);
        event.register(FERMENTER_ELC_MENU_TYPE.get(), mio_icif_gui_fermenter_elc::new);
        event.register(OIL_REFINERY_ELC_MENU_TYPE.get(), mio_icif_gui_oil_refinery_elc::new);
        event.<BlastFurnaceMenu, BlastFurnaceScreen<BlastFurnaceMenu>>register(BLAST_FURNACE_MENU_TYPE.get(), BlastFurnaceScreen::plain);
        event.register(BLAST_FURNACE_ELC_MENU_TYPE.get(), ElectricBlastFurnaceScreen::new);
        event.<BlastFurnaceAdvancedMenu, BlastFurnaceScreen<BlastFurnaceAdvancedMenu>>register(BLAST_FURNACE_ADVANCED_MENU_TYPE.get(), BlastFurnaceScreen::advanced);
        event.register(STEAM_GENERATOR_MENU_TYPE.get(), BoilerScreen::new);
        event.register(STEAM_REPRESSURIZER_MENU_TYPE.get(), RepressurizerScreen::new);
        event.register(SOLAR_DISTILLER_MENU_TYPE.get(), mio_icif_gui_solar_distiller::new);
        event.register(CONDENSER_MENU_TYPE.get(), CondenserScreen::new);
        event.register(BLOCK_CUTTER_MENU_TYPE.get(), mio_icif_gui_block_cutter::new);
        event.register(LATHE_MENU_TYPE.get(), LatheScreen::new);
        event.register(STEAM_KINETIC_GENERATOR_MENU_TYPE.get(), SteamKineticScreen::new);
        event.register(CENTRIFUGE_ELC_MENU_TYPE.get(), mio_icif_gui_centrifuge_elc::new);
        event.register(EXTRACTOR_ELC_MENU_TYPE.get(), ExtractorScreen::new);
        event.register(GEO_GENERATOR_MENU_TYPE.get(), GeoScreen::new);
        event.register(SOLAR_GENERATOR_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(GEOMAGNETIC_GENERATOR_MENU_TYPE.get(), MagnetogramScreen::new);
        event.register(DIESEL_GENERATOR_MENU_TYPE.get(), EngineScreen::new);
        event.register(WIND_GENERATOR_MENU_TYPE.get(), mio_icif_gui_wind_generator::new);
        event.register(WATER_GENERATOR_MENU_TYPE.get(), WaterGeneratorScreen::new);
        event.register(SEMIFLUID_GENERATOR_MENU_TYPE.get(), EngineScreen::new);
        event.register(STEAM_TURBINE_MENU_TYPE.get(), SteamTurbineScreen::new);
        event.register(NUCLEAR_REACTOR_GENERATOR_MENU_TYPE.get(), ReactorControlScreen::new);
        event.register(FUSION_CONTROLLER_MENU_TYPE.get(), FusionControllerScreen::new);
        event.register(FUSION_FUEL_PORT_MENU_TYPE.get(), FusionItemPortScreen::new);
        event.register(FUSION_COOLANT_PORT_MENU_TYPE.get(), FusionItemPortScreen::new);
        event.register(HEAT_GENERATOR_ELC_MENU_TYPE.get(), mio_icif_gui_heat_generator_elc::new);
        event.register(SOLID_HEAT_GENERATOR_MENU_TYPE.get(), mio_icif_gui_solid_heat_generator::new);
        event.register(FLUID_HEAT_GENERATOR_MENU_TYPE.get(), mio_icif_gui_fluid_heat_generator::new);
        event.register(RT_HEAT_GENERATOR_MENU_TYPE.get(), RtHeatScreen::new);
        event.register(STIRLING_GENERATOR_MENU_TYPE.get(), StirlingScreen::new);
        event.register(DROP_GENERATOR_MENU_TYPE.get(), IncineratorScreen::new);
        event.register(ADVANCED_DROP_GENERATOR_MENU_TYPE.get(), IncineratorScreen::new);
        event.register(ADVANCED_STIRLING_GENERATOR_MENU_TYPE.get(), StirlingScreen::new);
        event.register(ADVANCED_SEMIFLUID_GENERATOR_MENU_TYPE.get(), EngineScreen::new);
        event.register(EXPERIENCE_GENERATOR_MENU_TYPE.get(), ExperienceScreen::new);
        event.register(ADVANCED_EXPERIENCE_GENERATOR_MENU_TYPE.get(), ExperienceScreen::new);
        event.register(KINETIC_GENERATOR_MENU_TYPE.get(), ShaftScreen::new);
        event.register(TURBO_KINETIC_GENERATOR_MENU_TYPE.get(), ShaftScreen::new);
        event.register(TWIN_TURBO_KINETIC_GENERATOR_MENU_TYPE.get(), ShaftScreen::new);
        event.register(KINETIC_GENERATOR_ELC_MENU_TYPE.get(), mio_icif_gui_kinetic_generator_elc::new);
        event.register(WIND_KINETIC_GENERATOR_MENU_TYPE.get(), mio_icif_gui_wind_kinetic_generator::new);
        event.register(WATER_KINETIC_GENERATOR_MENU_TYPE.get(), WaterRotorScreen::new);
        event.register(STIRLING_KINETIC_GENERATOR_MENU_TYPE.get(), StirlingKineticScreen::new);
        event.register(TRANSFORMER_MENU_TYPE.get(), mio_icif_gui_transformer::new);
        event.register(FUTURE_ELC_MENU_TYPE.get(), mio_icif_gui_future_elc::new);
        event.register(TRADE_TERMINAL_MENU_TYPE.get(), TradeTerminalScreen::new);
        event.register(TRADE_BOX_MENU_TYPE.get(), TradeBoxScreen::new);
        event.register(TRADE_BOX_ADVANCED_MENU_TYPE.get(), TradeBoxScreen::new);
        event.register(HEAT_SOURCE_FLUID_MENU_TYPE.get(), mio_icif_gui_heat_source_fluid::new);
        event.register(COMPRESSOR_ELC_MENU_TYPE.get(), CompressorScreen::new);
        event.register(CANNER_ELC_MENU_TYPE.get(), mio_icif_gui_canner_elc::new);
        event.register(MINER_ELC_MENU_TYPE.get(), MinerScreen::new);
        event.register(ADVANCED_MINER_ELC_MENU_TYPE.get(), AdvancedMinerScreen::new);
        event.register(PUMP_ELC_MENU_TYPE.get(), mio_icif_gui_pump_elc::new);
        event.register(ELECTROLYZER_MENU_TYPE.get(), ElectrolyzerScreen::new);
        event.register(RECYCLER_ELC_MENU_TYPE.get(), mio_icif_gui_recycler_elc::new);
        event.register(INDUCTION_ELC_MENU_TYPE.get(), mio_icif_gui_induction_elc::new);
        event.register(MATTER_ELC_MENU_TYPE.get(), mio_icif_gui_matter_elc::new);
        event.register(NEUTRON_POLYMERIZER_MENU_TYPE.get(), mio_icif_gui_neutron_polymerizer::new);
        event.register(METAL_FORMER_MENU_TYPE.get(), mio_icif_gui_metal_former::new);
        event.register(MATRON_ELC_MENU_TYPE.get(), CropMatronScreen::new);
        event.register(REACTOR_FLUID_PORT_MENU_TYPE.get(), mio_icif_gui_reactor_fluid_port::new);
        event.register(FLUID_REACTOR_MENU_TYPE.get(), mio_icif_gui_nuclear_reactor_fluid::new);
        event.register(REDSTONE_REACTOR_COOLANT_INJECTOR_MENU_TYPE.get(), mio_icif_gui_redstone_reactor_coolant_injector::new);
        event.register(LAPIS_REACTOR_COOLANT_INJECTOR_MENU_TYPE.get(), mio_icif_gui_lapis_reactor_coolant_injector::new);
        event.register(NUKE_MENU_TYPE.get(), mio_icif_gui_nuke::new);
        event.register(RT_GENERATOR_MENU_TYPE.get(), RtgScreen::new);
        event.register(ADVANCED_SOLAR_PANEL_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(HYBRID_SOLAR_PANEL_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(ULTIMATE_HYBRID_SOLAR_PANEL_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(QUANTUM_SOLAR_PANEL_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(METS_ADVANCED_SOLAR_GENERATOR_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(PHOTON_RESONANCE_SOLAR_GENERATOR_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR_MENU_TYPE.get(), SolarPanelScreen::new);
        event.register(QUANTUM_GENERATOR_MENU_TYPE.get(), mio_icif_gui_quantum_generator::new);
        event.register(MAGNETIZER_MENU_TYPE.get(), MagnetizerScreen::new);
        event.register(HARVEST_ELC_MENU_TYPE.get(), HarvesterScreen::new);
        event.register(SCANNER_ELC_MENU_TYPE.get(), mio_icif_gui_scanner_elc::new);
        event.register(MOLECULAR_TRANSFORMER_MENU_TYPE.get(), mio_icif_gui_molecular_transformer::new);
        event.register(PATTERN_STORAGE_MENU_TYPE.get(), mio_icif_gui_pattern_storage::new);
        event.register(REPLICATOR_ELC_MENU_TYPE.get(), mio_icif_gui_replicator_elc::new);
        event.register(RESIN_COLLECTOR_MENU.get(), ResinCollectorScreen::new);
        event.register(STORAGE_BOX_MENU_27.get(), mio_icif_gui_storage_box::new);
        event.register(STORAGE_BOX_MENU_45.get(), mio_icif_gui_storage_box::new);
        event.register(STORAGE_BOX_MENU_63.get(), mio_icif_gui_storage_box::new);
        event.register(STORAGE_BOX_MENU_84.get(), mio_icif_gui_storage_box::new);
        event.register(STORAGE_BOX_MENU_126.get(), mio_icif_gui_storage_box::new);
        event.register(BARREL_MENU_TYPE.get(), BarrelScreen::new);
        event.register(ITEM_BUFFER_MENU_TYPE.get(), ItemBufferScreen::new);
        event.register(SORTER_ELC_MENU_TYPE.get(), mio_icif_gui_sorter_elc::new);
        event.register(ITEM_DISTRIBUTOR_ELC_MENU_TYPE.get(), mio_icif_gui_item_distributor_elc::new);
        event.register(FLUID_DISTRIBUTOR_ELC_MENU_TYPE.get(), mio_icif_gui_fluid_distributor_elc::new);
        event.register(WEIGHTED_FLUID_DISTRIBUTOR_ELC_MENU_TYPE.get(), mio_icif_gui_weighted_fluid_distributor_elc::new);
        event.register(FLUID_REGULATOR_ELC_MENU_TYPE.get(), mio_icif_gui_fluid_regulator_elc::new);
        event.register(INDUSTRIAL_WORKBENCH_MENU_TYPE.get(), IndustrialWorkbenchScreen::new);
        event.register(BATCH_CRAFTER_MENU_TYPE.get(), BatchCrafterScreen::new);
        event.register(ENERGY_TERMINAL_MENU_TYPE.get(), EnergyTerminalScreen::new);
        event.register(LASER_TOWER_MENU_TYPE.get(), LaserTowerScreen::new);
        event.register(CREATIVE_GENERATOR_MENU_TYPE.get(), CreativeGeneratorScreen::new);
        event.register(TESU_OUTPUT_MENU_TYPE.get(), TesuOutputScreen::new);
        event.register(CHUNK_LOADER_MENU_TYPE.get(), mio_icif_gui_chunk_loader::new);
        event.register(GESU_CORE_MENU_TYPE.get(), mio_icif_gui_gesu_core::new);
        event.register(TESU_CONTROLLER_MENU_TYPE.get(), TesuControllerScreen::new);
        event.register(LARGE_FABRICATOR_CORE_MENU_TYPE.get(), mio_icif_gui_large_fabricator_core::new);
        event.register(OIL_RIG_PANEL_MENU_TYPE.get(), mio_icif_gui_oil_rig_panel::new);
    }
}
