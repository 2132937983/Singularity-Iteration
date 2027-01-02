package sitest.gui;

import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** The windows that the GUI lab shows, each in some state of its machine. */
final class Scenes {
    /** One window: its classes and size, the recorded menu, what the server would say, and the numbers of the state. */
    record Scene(String name, String type, String menu, String block, int w, int h, RunReport run, List<MachineProblem> problems, Map<String, Object> state) {
        LabScreen open() throws Exception { return new LabScreen(type, menu, block, w, h, run, problems, state); }
    }

    private Scenes() { }

    static Map<String, Object> of(Object... pairs) {
        var map = new HashMap<String, Object>();
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    /** The report of a generator that sends {@code power} of {@code rated} EU a tick, with fuel for {@code left} seconds. */
    static RunReport makes(double rated, double power, double left, double momentum) {
        return new RunReport(RunReport.Kind.MAKES, rated, power, rated > 0 ? power / rated : 0, 0, left, 0, 0, momentum, momentum * 0.2, 0, 1_250_000, power, wave(power / Math.max(1, rated)));
    }

    /** A machine at work: rated and received EU a tick, how far it is, the seconds left, the EU of an operation, operations a minute. */
    static RunReport uses(double rated, double power, double progress, double left, double each, double minute, double momentum) {
        return new RunReport(RunReport.Kind.USES, rated, power, rated > 0 ? power / rated : 0, progress, left, each, minute, momentum, momentum * 0.25, 812, 243_600, 0, power < 0.97 * rated, wave(power / Math.max(1, rated)));
    }

    private static byte[] wave(double at) {
        var row = new byte[60];
        for (int i = 0; i < row.length; i++) row[i] = (byte) Math.clamp(Math.round(100 * at * (i < 20 ? i / 20.0 : 1)), 0, 100);
        return row;
    }

    private static Scene plant(String name, String type, String menu, String block, RunReport run, Object... state) {
        return new Scene(name, type, menu, block, 176, 244, run, List.of(), of(state));
    }

    private static Scene heat(String name, String type, String menu, String block, int h, RunReport run, Object... state) {
        return new Scene(name, type, menu, block, 176, h, run, List.of(), of(state));
    }

    /** A machine that works with heat: no EU, only how far it is and how fast. */
    private static RunReport warm(double progress, double left, double minute, double momentum) {
        return new RunReport(RunReport.Kind.USES, 0, 0, left < 0 ? 0 : 1, progress, left, 0, minute, momentum, momentum * 0.25, 41, 0, 0, new byte[0]);
    }

    /** A curve of the chart recorder ({@code Recorder}: a value times 4, a mark in the low bits). */
    static IntUnaryOperator chart(double top, double depth) { return i -> (int) Math.round(top * (1 - depth * (0.5 + 0.5 * Math.sin(i / 9.0)))) * 4; }

    /** Five cabinets as their menu packs them: two lines that give, two that get, one that is off. */
    private static final int[] STATION = {
        -61_440, 15 | 1 << 5 | 2 << 7 | 2 << 10 | 1 << 18, 0, 30_720, 11 | 0 << 5 | 3 << 7 | 15 << 10 | 1 << 18 | 1 << 19, 0,
        24_576, 9 | 1 << 5 | 3 << 7 | 32 << 10 | 1 << 18, 0, 0, 13 | 2 << 5 | 2 << 7 | 1 << 10 | 1 << 18, 0, 0, 7 | 1 << 5 | 3 << 7 | 1 << 10 | 1 << 16 | 1 << 18, 0};

    static List<Scene> power() {
        var out = new ArrayList<Scene>();
        out.add(plant("coal", "mio_icif_gui_Thermal_Generator", "generator.ThermalGeneratorMenu", "generator/block_thermal_generator", makes(20, 17.6, 412, 0.7),
            "firing", 1, "banked", 0, "heat", 880, "output", 1760, "maxOutput", 2000, "burnLeft", 1200, "burnDuration", 1600, "nextBurn", 1600, "energy", 3800, "maxEnergy", 6000,
            "record", (IntUnaryOperator) i -> 0x7F6F5F4F));
        out.add(plant("geo", "GeoScreen", "generator.GeoGeneratorMenu", "generator/block_geo_generator", makes(34.8, 34.8, 180, 0.5),
            "lava", 6200, "maxLava", 8000, "burning", 1, "worldHeat", 480, "sources", 5, "flowing", 6, "depthFactor", 1620, "height", -12, "energy", 14000, "maxEnergy", 24000));
        out.add(plant("diesel", "EngineScreen", "generator.EngineMenu", "generator/block_diesel_generator", makes(180, 164, 260, 0.9),
            "state", 3, "load", 910, "output", 16400, "rated", 18000, "rpm", 1500, "coolant", 850, "fuelFlow", 3400, "efficiency", 940, "fuel", "biodiesel 7200 10000", "cylinders", 6, "energy", 9000, "maxEnergy", 20000));
        out.add(plant("biogas", "EngineScreen", "generator.EngineMenu", "generator/block_semifluid_generator", makes(24, 14, 95, 0.4),
            "state", 2, "load", 420, "output", 1400, "rated", 3200, "rpm", 1500, "coolant", 520, "fuelFlow", 1800, "efficiency", 810, "fuel", "biogas 2200 10000", "cylinders", 2, "energy", 9000, "maxEnergy", 20000));
        out.add(plant("turbine", "SteamTurbineScreen", "generator.SteamTurbineMenu", "generator/block_steam_turbine", makes(96, 91, 40, 0.8),
            "steam", "superheated_steam 11200 16000", "inletTemperature", 420, "inletPressure", 4000, "backPressure", 10, "output", 9100, "euPerMb", 1000, "condensing", 1, "condensed", 91, "quality", 900, "work", 960, "energy", 21000));
        out.add(plant("boiler", "BoilerScreen", "producer.SteamGeneratorMenu", "producer/block_steam_generator", null,
            "water", "distilled_water 7000 10000", "heatTenths", 3742, "lastHeatInput", 100, "inputMB", 2, "outputMB", 200, "pressure", 220, "calcification", 12000, "maxCalcification", 100000, ".lastMouse", new int[] {0, 0}));
        out.add(plant("condenser", "CondenserScreen", "producer.CondenserMenu", "producer/block_condenser", uses(16, 12, 0.6, 3, 40, 20, 0.3),
            "steamAmount", 6200, "distilledAmount", 4100, "progress", 6100, "energy", 70000, "maxEnergy", 100000, "working", 1));
        out.add(plant("repressurizer", "RepressurizerScreen", "producer.SteamRepressurizerMenu", "producer/block_steam_repressurizer", null,
            "input", "superheated_steam 6200 10000", "output", "steam 4100 10000", "heat", 1400, "maxHeat", 2000));
        out.add(plant("steam_kinetic", "SteamKineticScreen", "producer.SteamKineticGeneratorMenu", "producer/block_steam_kinetic_generator", null));
        out.removeLast();
        out.add(plant("steam_kinetic", "SteamKineticScreen", "generator.SteamKineticGeneratorMenu", "producer/block_steam_kinetic_generator", null,
            "steam", "superheated_steam 15000 21000", "water", "distilled_water 300 1000", "hot", 1, "turbine", 1, "working", 1, "condensed", 1, "output", 960, "kuPerMb", 480, "waterlogged", 0, "venting", 0, "throttled", 0, "quality", 910, "life", 830));
        out.add(plant("stirling", "StirlingScreen", "generator.StirlingGeneratorMenu", "generator/block_stirling_generator", makes(50, 41, -1, 0.6),
            "hot", 5600, "cold", 620, "factor", 860, "flow", 860, "ratedHeat", 100, "ratio", 480, "water", 1, "ambient", 180, "energy", 5000, "maxEnergy", 10000));
        out.add(plant("stirling_kinetic", "StirlingKineticScreen", "generator.StirlingKineticGeneratorMenu", "kugenerator/block_stirling_kinetic_generator", null,
            "water", 1500, "hotWater", 600, "capacity", 2000, "hot", 5800, "cold", 640, "factor", 880, "flow", 4400, "output", 880, "rpm", 1320));
        out.add(plant("shaft", "ShaftScreen", "generator.KineticGeneratorMenu", "generator/block_kinetic_generator", makes(675, 180, -1, 0.4),
            "input", 720, "maxInput", 2700, "output", 180, "source", (IntUnaryOperator) i -> i == 0 ? 1 : 1320, "euPerKu", 250, "energy", 60000, "maxEnergy", 100000));
        out.add(plant("turbo", "ShaftScreen", "generator.KineticGeneratorMenu", "generator/block_twin_turbo_kinetic_generator", makes(4860, 1800, -1, 0.8),
            "input", 4000, "maxInput", 10800, "output", 1800, "source", (IntUnaryOperator) i -> i == 0 ? 2 : 0, "euPerKu", 450, "energy", 60000, "maxEnergy", 400000, ".turbo", true));
        out.add(plant("hydro", "WaterGeneratorScreen", "generator.WaterGeneratorMenu", "generator/block_water_generator", makes(16, 12, 77, 0.3),
            "water", 1500, "maxWater", 2000, "output", 12, "faceOutput", 8, "faceSpeed", 1210, "inFront", 1, "source", 1, "energy", 2400, "maxEnergy", 4000));
        out.add(plant("water_rotor", "WaterRotorScreen", "generator.WaterKineticGeneratorMenu", "kugenerator/block_water_kinetic_generator", null,
            "output", 459, "meanOutput", 675, "diameter", 7, "source", 2, "speed", 1100, "inWater", 1, "discCells", 37, "waterCells", 33, "durability", 40000, "maxDurability", 64000, "dayTime", 9000, "moonPhase", 0,
            "cells", (IntUnaryOperator) i -> 0x55555555));
        out.add(plant("wind", "mio_icif_gui_wind_generator", "generator.WindGeneratorMenu", "generator/block_wind_generator", makes(16, 9, -1, 0.3),
            "generating", 1, "output", 9, "wind", 28, "bearing", 60, "height", 104, "obstacles", 3, "energy", 3000, "maxEnergy", 8000, "rose", (IntUnaryOperator) i -> 0x20406010 >>> i % 3));
        out.add(plant("wind_kinetic", "mio_icif_gui_wind_kinetic_generator", "generator.WindKineticGeneratorMenu", "kugenerator/block_wind_kinetic_generator", null,
            "output", 1107, "wind", 41, "worldWind", 48, "bearing", 60, "facing", 2, "stormProtection", 1, "rose", (IntUnaryOperator) i -> 0x20406010 >>> i % 3));
        out.add(plant("incinerator", "IncineratorScreen", "generator.DropGeneratorMenu", "generator/block_drop_generator", makes(30, 27, 60, 0.6),
            "chamber", 862, "working", 1, "fuel", 900, "ash", 20, "efficiency", 930, "production", 9, "output", 9, "energy", 3000, "maxEnergy", 6000, "chart", chart(860, 0.3)));
        out.add(plant("experience", "ExperienceScreen", "generator.ExperienceGeneratorMenu", "generator/block_experience_generator", makes(200, 200, 90, 0.6),
            "stock", 140, "output", 20, "range", 5, "working", 1, "production", 20, "energy", 3000, "maxEnergy", 6000, "chart", chart(20, 0.4)));
        out.add(plant("rtg", "RtgScreen", "generator.RTGeneratorMenu", "generator/block_rt_generator", makes(48, 40, -1, 0.9),
            "base", 32, "pellets", 5, "output", 3200, "coldFactor", 1100, "cold", 2000, "energy", 9000, "maxEnergy", 20000, "chart", chart(320, 0.2)));
        out.add(plant("rtg_heat", "RtHeatScreen", "huentity.RTHeatGeneratorMenu", "hugenerator/block_rt_heat_generator", null,
            "pellets", 4, "output", 24, "chart", chart(24, 0.1)));
        out.add(plant("geomagnetic", "MagnetogramScreen", "generator.GeomagneticGeneratorMenu", "generator/block_geomagnetic_generator", makes(100, 62, -1, 0.3),
            "complete", 1, "output", 62, "disturbance", 620, "kp", 45, "site", 910, "energy", 9000, "maxEnergy", 20000));
        out.add(plant("quantum", "mio_icif_gui_quantum_generator", "generator.QuantumGeneratorMenu", "generator/block_quantum_generator", makes(512, 512, -1, 1),
            "made", 512, "production", 512, "tier", 3, "energy", 9000, "maxEnergy", 20000));
        out.add(plant("solar", "SolarPanelScreen", "generator.SolarPanelMenu", "generator/block_advanced_solar_panel", makes(16, 12, -1, 0),
            "irradiance", 820, "clearSky", 1000, "output", 1200, "rated", 1600, "cellTemperature", 420, "derate", 930, "exposure", 95, "today", 88000, "panels", 1, "stored", 24000L, "capacity", 32000L));
        return out;
    }

    /** The other windows with the numbers of a machine that was just placed. */
    static List<Scene> others() {
        var out = new ArrayList<Scene>();
        out.add(heat("fermenter", "FermenterScreen", "producer.FermenterElcMenu", "producer/block_fermenter_elc", 228, warm(0.62, 15, 2.4, 0.8),
            "working", 1, "heat", 2480, "maxHeat", 4000, "biomassAmount", 6400, "biomassCapacity", 10000, "biogasAmount", 1300, "biogasCapacity", 2000));
        out.add(heat("refinery", "OilRefineryScreen", "producer.OilRefineryElcMenu", "producer/block_oil_refinery_elc", 208, uses(128, 128, 0.5, 0.2, 512, 200, 0.6),
            "working", 1, "progress", 3, "maxProgress", 6, "energy", 9000, "maxEnergy", 12000, "inputFluid", "crude_oil 6200 10000", "outputFluid", "diesel 3400 10000"));
        out.add(heat("blast", "BlastFurnaceScreen", "producer.BlastFurnaceMenu", "producer/block_blast_furnace", 208, warm(0.9, 9, 0.7, 1),
            "heat", 50000, "maxHeat", 50000, "progress", 5400, "maxProgress", 6000, "airAmount", 5200, "airCapacity", 8000,
            ".heat", "=heat", ".maxHeat", "=maxHeat", ".progress", "=progress", ".maxProgress", "=maxProgress", ".air", "=airAmount", ".airCapacity", "=airCapacity"));
        out.add(heat("blast_cold", "BlastFurnaceScreen", "producer.BlastFurnaceMenu", "producer/block_blast_furnace", 208, warm(0, -1, 0, 0),
            "heat", 21000, "maxHeat", 50000, "progress", 0, "maxProgress", 6000, "airAmount", 5200, "airCapacity", 8000,
            ".heat", "=heat", ".maxHeat", "=maxHeat", ".progress", "=progress", ".maxProgress", "=maxProgress", ".air", "=airAmount", ".airCapacity", "=airCapacity"));
        out.add(heat("blast_elc", "ElectricBlastFurnaceScreen", "producer.BlastFurnaceElcMenu", "producer/block_blast_furnace_elc", 208, uses(12800, 12800, 0.6, 0.5, 320000, 48, 0.7),
            "working", 1, "progress", 15, "maxProgress", 25, "energy", 210000, "maxEnergy", 320000));
        out.add(heat("electrolyzer", "ElectrolyzerScreen", "producer.ElectrolyzerElcMenu", "producer/block_electrolyzer_elc", 208, uses(20, 20, 0.4, 0.3, 200, 120, 0.4),
            "status", 1, "energy", 260, "maxEnergy", 400));
        out.add(heat("magnetizer", "MagnetizerScreen", "producer.MagnetizerMenu", "producer/block_magnetizer", 208, null, "working", 1, "energy", 70, "maxEnergy", 100));
        out.add(heat("heater_elc", "ElectricConverterScreen", "huentity.HeatGeneratorElcMenu", "hugenerator/block_heat_generator_elc", 208, uses(160, 120, -1, -1, 0, 0, 0),
            "transmitHeat", 120, "maxHeatEmittedPerTick", 160, "energy", 7000, "maxEnergy", 10000, "working", 1, ".output", "=transmitHeat", ".most", "=maxHeatEmittedPerTick", ".unit", " HU/t"));
        out.add(heat("motor", "ElectricConverterScreen", "kuentity.KineticGeneratorElcMenu", "kugenerator/block_kinetic_generator_elc", 208, uses(240, 240, -1, -1, 0, 0, 0),
            "kineticGeneration", 500, "maxKineticGeneration", 500, "energy", 7000, "maxEnergy", 10000, "working", 1, ".output", "=kineticGeneration", ".most", "=maxKineticGeneration", ".unit", " KU/t"));
        out.add(heat("heater_solid", "SolidHeatGeneratorScreen", "huentity.SolidHeatGeneratorMenu", "hugenerator/block_solid_heat_generator", 208, null, "working", 1, "burnTime", 260, "maxBurnTime", 400));
        out.add(heat("heater_fluid", "FluidHeatGeneratorScreen", "huentity.FluidHeatGeneratorMenu", "hugenerator/block_fluid_heat_generator", 208, null,
            "burnTime", 12, "maxBurnTime", 20, "fuel", "biogas 6200 10000", "transmitHeat", 24, "maxHeatOutput", 32));
        out.add(heat("exchanger", "HeatExchangerScreen", "huentity.HeatSourceFluidMenu", "hugenerator/block_heat_source_fluid", 235, null,
            "inputFluid", "lava 1500 2000", "outputFluid", "pahoehoe_lava 700 2000", "transmitHeat", 128, "maxHeatOutput", 160, "heatStored", 900, "heatCapacity", 2000));
        out.add(new Scene("lathe", "LatheScreen", "producer.LatheMenu", "producer/block_lathe", 176, 166, null, List.of(), of()));
        out.add(new Scene("matron", "CropMatronScreen", "producer.MatronElcMenu", "producer/block_matron_elc", 176, 192, null, List.of(), of()));
        out.add(new Scene("harvester", "HarvesterScreen", "producer.HarvestElcMenu", "producer/block_harvest_elc", 176, 192, null, List.of(), of()));
        out.add(new Scene("injector", "CoolantInjectorScreen", "producer.RedstoneReactorCoolantInjectorMenu", "producer/block_redstone_reactor_coolant_injector", 176, 166, null, List.of(), of()));
        out.add(new Scene("chunk", "ChunkLoaderScreen", "producer.ChunkLoaderMenu", "producer/block_chunk_loader", 176, 212, null, List.of(), of()));
        out.add(new Scene("gesu", "StorageCoreScreen", "storage.GESUCoreMenu", "wiring/block_gesu_core", 176, 196, null, List.of(), of()));
        out.add(new Scene("buffer", "ItemBufferScreen", "producer.ItemBufferMenu", "producer/block_item_buffer_elc", 176, 232, null, List.of(), of()));
        out.add(new Scene("regulator", "FluidRegulatorScreen", "producer.FluidRegulatorElcMenu", "producer/block_fluid_regulator_elc", 176, 184, null, List.of(), of()));
        out.add(new Scene("crafter", "BatchCrafterScreen", "producer.BatchCrafterMenu", "producer/block_batch_crafter", 176, 212, null, List.of(), of()));
        out.add(new Scene("laser", "LaserTowerScreen", "producer.LaserTowerMenu", "producer/block_laser_defense_tower", 176, 212, null, List.of(), of()));
        out.add(new Scene("oilrig", "OilRigScreen", "oilrig.OilRigPanelMenu", "oilrig/block_oil_rig_panel", 176, 166, null, List.of(), of()));
        out.add(new Scene("resin", "ResinCollectorScreen", "producer.ResinCollectorMenu", "producer/block_resin_collector", 176, 149, null, List.of(), of()));
        out.add(new Scene("batbox", "mio_icif_gui_bat_box", "storage.BatBoxMenu", "wiring/block_mfe", 176, 240, null, List.of(), of()));
        out.add(new Scene("substation", "SubstationScreen", "wiring.SubstationMenu", "wiring/block_substation", 176, 199, null, List.of(), of(
            "count", 5, "level", 713, "stored", 21_400_000L, "rows", (IntUnaryOperator) i -> i < 15 ? STATION[i] : 0)));
        out.add(new Scene("distiller", "mio_icif_gui_solar_distiller", "producer.SolarDistillerMenu", "producer/block_solar_distiller", 176, 240, null, List.of(), of()));
        out.add(new Scene("miner", "MinerScreen", "producer.MinerMenu", "producer/block_miner_elc", 176, 240, null, List.of(), of()));
        out.add(new Scene("miner_adv", "AdvancedMinerScreen", "producer.AdvancedMinerMenu", "producer/block_advanced_miner_elc", 176, 240, null, List.of(), of()));
        out.add(new Scene("pump", "mio_icif_gui_pump_elc", "producer.PumpElcMenu", "producer/block_pump_elc", 176, 240, null, List.of(), of()));
        out.add(new Scene("matter", "mio_icif_gui_matter_elc", "producer.MatterElcMenu", "producer/block_matter_elc", 176, 240, null, List.of(), of()));
        out.add(new Scene("neutron", "mio_icif_gui_neutron_polymerizer", "producer.NeutronPolymerizerMenu", "producer/block_neutron_polymerizer", 176, 240, null, List.of(), of()));
        out.add(new Scene("scanner", "mio_icif_gui_scanner_elc", "producer.ScannerElcMenu", "producer/block_scanner_elc", 176, 240, null, List.of(), of()));
        out.add(new Scene("molecular", "mio_icif_gui_molecular_transformer", "producer.MolecularTransformerMenu", "producer/block_molecular_transformer", 176, 240, null, List.of(), of()));
        out.add(new Scene("pattern", "mio_icif_gui_pattern_storage", "producer.PatternStorageMenu", "producer/block_pattern_storage", 176, 240, null, List.of(), of()));
        out.add(new Scene("replicator", "mio_icif_gui_replicator_elc", "producer.ReplicatorElcMenu", "producer/block_replicator_elc", 176, 240, null, List.of(), of()));
        out.add(new Scene("fabricator", "mio_icif_gui_large_fabricator_core", "producer.LargeFabricatorCoreMenu", "producer/block_large_fabricator_core", 176, 240, null, List.of(), of()));
        return out;
    }
}
