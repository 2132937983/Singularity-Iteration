package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.common.blockentity.pipe.FluidPipeBlockEntity;

import com.miophas.singularity_iteration.common.blockentity.mio_icif_Thermal_Generator;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_solid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_fluid_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Kinetic_Generator_elc;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Manual_KineticU_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geo_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_turbo_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_twin_turbo_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geomagnetic_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_experience_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_experience_generator;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.energy_converter.mio_icif_energy_converter_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_batbox_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_batbox_charger_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_mfsu_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_mfe_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_cesu_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_lesu_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_eesu_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_eesu_charger_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_gesu_core_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_gesu_input_iv_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_gesu_output_iv_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_gesu_output_luv_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_lesu_charger_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_cesu_charger_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_mfe_charger_entity;
import com.miophas.singularity_iteration.common.blockentity.batbox.mio_icif_mfsu_charger_entity;
import com.miophas.singularity_iteration.common.blockentity.wiring.mio_icif_wireless_power_transmission_node;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_Semifluid_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_solar_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_AdvancedSolarPanel;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_HybridSolarPanel;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_UltimateHybridSolarPanel;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumSolarPanel;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_MetsAdvancedSolarGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_PhotonResonanceSolarGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_UltimatePhotonResonanceSolarGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_wind_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_water_generator;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_fluid_extract;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_item;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_item_extract;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_default;
import com.miophas.singularity_iteration.common.machine.processing.ElectricFurnaceBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fermenter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_oil_refinery_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_barrel_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_advanced;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_repressurizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_solar_distiller;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_steam_kinetic_generator;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedMaceratorBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_washer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_future_elc;
import com.miophas.singularity_iteration.common.machine.processing.ExtractorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.CompressorBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.AdvancedCompressorBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_canner_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_electrolyzer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_redstone_reactor_coolant_injector;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_lapis_reactor_coolant_injector;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_terra_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_molecular_transformer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import com.miophas.singularity_iteration.common.blockentity.batbox.GesuInductionPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuControllerBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuInductionPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuInputPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuOutputPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuRelayBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuWirelessPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_adviron_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_block_foam_entity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_bronze_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_iridium_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_iron_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_titanium_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.checker.mio_icif_checker;
import com.miophas.singularity_iteration.common.blockentity.crop.mio_icif_crop_entity;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionControllerBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionItemPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionPowerPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelFluidPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelPowerPortBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_creative_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_steam_turbine;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_unlimit_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_dimension_oil_rig_core_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_base_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_core_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_input_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_output_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_panel_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.ResinCollectorBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.TradeBoxBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.TradeTerminalBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_centrifuge_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_harvest_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_induction_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_core_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_input_iv_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_scrap_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_tank_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matron_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_megnetizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_recycler_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_teleporter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_tesla;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_access_hatch;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_chamber;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_fluid_port;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_nuke;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_steam_reactor;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_steam_reactor_chamber;
import com.miophas.singularity_iteration.common.blockentity.transformer.TransformerEntities;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyTerminalBlockEntity;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.mining.MinerBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay;
import java.util.Arrays;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;

@SuppressWarnings("null")
public class mio_icif_block_entities {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Singularity_Iteration.MOD_ID);

    // Energy Block 是抽象基类，不能直接注册为方块实体类型
    // 子类（如 batbox、generator 等）应各自注册自己的 BlockEntityType

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_batbox_entity>> BATBOX = type("batbox", mio_icif_batbox_entity::new, mio_icif_blocks.BAT_BOX);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_batbox_charger_entity>> BATBOX_CHARGER = type("batbox_charger", mio_icif_batbox_charger_entity::new, mio_icif_blocks.BATBOX_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_cesu_charger_entity>> CESU_CHARGER = type("cesu_charger", mio_icif_cesu_charger_entity::new, mio_icif_blocks.CESU_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_mfe_charger_entity>> MFE_CHARGER = type("mfe_charger", mio_icif_mfe_charger_entity::new, mio_icif_blocks.MFE_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_mfsu_charger_entity>> MFSU_CHARGER = type("mfsu_charger", mio_icif_mfsu_charger_entity::new, mio_icif_blocks.MFSU_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_LV_ENTITY_TYPE = wire("wire_lv", CableTier.LV, false, mio_icif_blocks.WIRE_LV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_MV_ENTITY_TYPE = wire("wire_mv", CableTier.MV, false, mio_icif_blocks.WIRE_MV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_HV_ENTITY_TYPE = wire("wire_hv", CableTier.HV, false, mio_icif_blocks.WIRE_HV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_EV_ENTITY_TYPE = wire("wire_ev", CableTier.EV, false, mio_icif_blocks.WIRE_EV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_IV_ENTITY_TYPE = wire("wire_iv", CableTier.IV, false, mio_icif_blocks.WIRE_IV);

    // 注册LuV 电线方块实体类型（超导电缆，使用 mio_icif_wire 实体类）
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_LuV_ENTITY_TYPE =
        BLOCK_ENTITIES.register("wire_luv", () -> {
            BlockEntityType<mio_icif_wire> type = BlockEntityType.Builder.of(
                (pos, state) -> new mio_icif_wire(pos, state, CableTier.UNLIMITED, true), mio_icif_blocks.SUPERCONDUCTING_CABLE.get()).build(null);
            mio_icif_wire.registerWireType(CableTier.LuV, type);
            mio_icif_wire.registerWireType(CableTier.UNLIMITED, type);   // unlimited superconducting cable (0.1.7.32)
            return type;
        });

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_ISOLATION_LV_ENTITY_TYPE = wire("wire_isolation_lv", CableTier.LV, true, mio_icif_blocks.WIRE_ISOLATION_LV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_ISOLATION_MV_ENTITY_TYPE = wire("wire_isolation_mv", CableTier.MV, true, mio_icif_blocks.WIRE_ISOLATION_MV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_ISOLATION_HV_ENTITY_TYPE = wire("wire_isolation_hv", CableTier.HV, true, mio_icif_blocks.WIRE_ISOLATION_HV, mio_icif_blocks.WIRE_ISOLATION_HV_2);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_ISOLATION_EV_ENTITY_TYPE = wire("wire_isolation_ev", CableTier.EV, true, mio_icif_blocks.WIRE_ISOLATION_EV, mio_icif_blocks.WIRE_ISOLATION_EV_2, mio_icif_blocks.WIRE_ISOLATION_EV_3);

    // 废弃线缆类型
    @Deprecated(since = "0.1.7.14")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> WIRE_ENTITY_TYPE = WIRE_LV_ENTITY_TYPE;
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Thermal_Generator>> THERMAL_GENERATOR_ENTITY_TYPE = type("thermal_generator", mio_icif_Thermal_Generator::new, mio_icif_blocks.THERMAL_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_mfsu_entity>> MFSU = type("mfsu", mio_icif_mfsu_entity::new, mio_icif_blocks.MFSU);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_mfe_entity>> MFE = type("mfe", mio_icif_mfe_entity::new, mio_icif_blocks.MFE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_cesu_entity>> CESU = type("cesu", mio_icif_cesu_entity::new, mio_icif_blocks.CESU);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_lesu_entity>> LESU = type("lesu", mio_icif_lesu_entity::new, mio_icif_blocks.LESU);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_lesu_charger_entity>> LESU_CHARGER = type("lesu_charger", mio_icif_lesu_charger_entity::new, mio_icif_blocks.LESU_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_eesu_entity>> EESU = type("eesu", mio_icif_eesu_entity::new, mio_icif_blocks.EESU);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_eesu_charger_entity>> EESU_CHARGER = type("eesu_charger", mio_icif_eesu_charger_entity::new, mio_icif_blocks.EESU_CHARGER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_gesu_core_entity>> GESU_CORE = type("gesu_core", mio_icif_gesu_core_entity::new, mio_icif_blocks.GESU_CORE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_gesu_input_iv_entity>> GESU_INPUT_IV = type("gesu_input_iv", mio_icif_gesu_input_iv_entity::new, mio_icif_blocks.GESU_INPUT_IV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_gesu_output_iv_entity>> GESU_OUTPUT_IV = type("gesu_output_iv", mio_icif_gesu_output_iv_entity::new, mio_icif_blocks.GESU_OUTPUT_IV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_gesu_output_luv_entity>> GESU_OUTPUT_LUV = type("gesu_output_luv", mio_icif_gesu_output_luv_entity::new, mio_icif_blocks.GESU_OUTPUT_LUV);

    // 0.1.11.157: TESU (太级储电罐)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TesuControllerBlockEntity>> TESU_CONTROLLER = type("tesu_controller", TesuControllerBlockEntity::new, mio_icif_blocks.TESU_CONTROLLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TesuInputPortBlockEntity>> TESU_INPUT = type("tesu_input", TesuInputPortBlockEntity::new, mio_icif_blocks.TESU_INPUT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TesuOutputPortBlockEntity>> TESU_OUTPUT = type("tesu_output", TesuOutputPortBlockEntity::new, mio_icif_blocks.TESU_OUTPUT);

    // 0.1.11.158: the TESU wireless field
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TesuWirelessPortBlockEntity>> TESU_WIRELESS_PORT = type("tesu_wireless_port", TesuWirelessPortBlockEntity::new, mio_icif_blocks.TESU_WIRELESS_PORT);
    // 0.1.11.206: the wireless induction ports
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GesuInductionPortBlockEntity>> GESU_INDUCTION_PORT = type("gesu_induction_port", GesuInductionPortBlockEntity::new, mio_icif_blocks.GESU_INDUCTION_PORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TesuInductionPortBlockEntity>> TESU_INDUCTION_PORT = type("tesu_induction_port", TesuInductionPortBlockEntity::new, mio_icif_blocks.TESU_INDUCTION_PORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TesuRelayBlockEntity>> TESU_RELAY = type("tesu_relay", TesuRelayBlockEntity::new, mio_icif_blocks.TESU_RELAY);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wireless_power_transmission_node>> WIRELESS_POWER_TRANSMISSION_NODE = type("wireless_power_transmission_node", mio_icif_wireless_power_transmission_node::new, mio_icif_blocks.WIRELESS_POWER_TRANSMISSION_NODE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndependentSpecialCableBlockEntity>> WIRE_DETECTOR = type("wire_detector", (pos, state) -> new IndependentSpecialCableBlockEntity(mio_icif_block_entities.WIRE_DETECTOR.get(), pos, state, true), mio_icif_blocks.WIRE_DETECTOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndependentSpecialCableBlockEntity>> WIRE_SPLITTER = type("wire_splitter", (pos, state) -> new IndependentSpecialCableBlockEntity(mio_icif_block_entities.WIRE_SPLITTER.get(), pos, state, false), mio_icif_blocks.WIRE_SPLITTER);

    // 0.1.10.22 (G5): protective cables (breaker, fuse)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndependentSpecialCableBlockEntity>> WIRE_BREAKER = type("wire_breaker", (pos, state) -> new IndependentSpecialCableBlockEntity(mio_icif_block_entities.WIRE_BREAKER.get(), pos, state, ProtectionRelay.Kind.BREAKER), mio_icif_blocks.WIRE_BREAKER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndependentSpecialCableBlockEntity>> WIRE_FUSE = type("wire_fuse", (pos, state) -> new IndependentSpecialCableBlockEntity(mio_icif_block_entities.WIRE_FUSE.get(), pos, state, ProtectionRelay.Kind.FUSE), mio_icif_blocks.WIRE_FUSE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectricFurnaceBlockEntity>> FURNACE_ELC_ENTITY_TYPE = type("furnace_elc", ElectricFurnaceBlockEntity::new, mio_icif_blocks.FURNACE_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MaceratorBlockEntity>> POWDER_ELC_ENTITY_TYPE = type("powder_elc", MaceratorBlockEntity::new, mio_icif_blocks.POWDER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedMaceratorBlockEntity>> POWDER_ADVANCED_ELC_ENTITY_TYPE = type("powder_advanced_elc", AdvancedMaceratorBlockEntity::new, mio_icif_blocks.POWDER_ADVANCED_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_washer_elc>> WASHER_ELC_ENTITY_TYPE = type("washer_elc", mio_icif_washer_elc::new, mio_icif_blocks.WASHER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_fermenter_elc>> FERMENTER_ELC_ENTITY_TYPE = type("fermenter_elc", mio_icif_fermenter_elc::new, mio_icif_blocks.FERMENTER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_oil_refinery_elc>> OIL_REFINERY_ELC_ENTITY_TYPE = type("oil_refinery_elc", mio_icif_oil_refinery_elc::new, mio_icif_blocks.OIL_REFINERY_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_blast_furnace>> BLAST_FURNACE_ENTITY_TYPE = type("blast_furnace", mio_icif_blast_furnace::new, mio_icif_blocks.BLAST_FURNACE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_blast_furnace_elc>> BLAST_FURNACE_ELC_ENTITY_TYPE = type("blast_furnace_elc", mio_icif_blast_furnace_elc::new, mio_icif_blocks.BLAST_FURNACE_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_blast_furnace_advanced>> BLAST_FURNACE_ADVANCED_ENTITY_TYPE = type("blast_furnace_advanced", mio_icif_blast_furnace_advanced::new, mio_icif_blocks.BLAST_FURNACE_ADVANCED);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_steam_generator>> STEAM_GENERATOR_ENTITY_TYPE = type("steam_generator", mio_icif_steam_generator::new, mio_icif_blocks.STEAM_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_steam_repressurizer>> STEAM_REPRESSURIZER_ENTITY_TYPE = type("steam_repressurizer", mio_icif_steam_repressurizer::new, mio_icif_blocks.STEAM_REPRESSURIZER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_solar_distiller>> SOLAR_DISTILLER_ENTITY_TYPE = type("solar_distiller", mio_icif_solar_distiller::new, mio_icif_blocks.SOLAR_DISTILLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_condenser>> CONDENSER_ENTITY_TYPE = type("condenser", mio_icif_condenser::new, mio_icif_blocks.CONDENSER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_block_cutter>> BLOCK_CUTTER_ENTITY_TYPE = type("block_cutter", mio_icif_block_cutter::new, mio_icif_blocks.BLOCK_CUTTER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_lathe>> LATHE_ENTITY_TYPE = type("lathe", mio_icif_lathe::new, mio_icif_blocks.LATHE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_steam_kinetic_generator>> STEAM_KINETIC_GENERATOR_ENTITY_TYPE = type("steam_kinetic_generator", mio_icif_steam_kinetic_generator::new, mio_icif_blocks.STEAM_KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExtractorBlockEntity>> EXTRACTOR_ELC_ENTITY_TYPE = type("extractor_elc", ExtractorBlockEntity::new, mio_icif_blocks.EXTRACTOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE_ENTITY_TYPE = type("fluid_pipe", FluidPipeBlockEntity::new, mio_icif_blocks.FLUID_PIPE_BRONZE, mio_icif_blocks.FLUID_PIPE_STEEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_pipe_default>> PIPE_WATER_ENTITY_TYPE = type("pipe_water", mio_icif_block_entities::createLegacyPipeEntity, mio_icif_blocks.PIPE_WATER, mio_icif_blocks.PIPE_WATER_EXTRACT, mio_icif_blocks.PIPE_ITEM_INPUT, mio_icif_blocks.PIPE_ITEM_TRANSPORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_pipe_fluid_extract>> PIPE_WATER_EXTRACT_ENTITY_TYPE = type("pipe_water_extract", mio_icif_pipe_fluid_extract::new, mio_icif_blocks.PIPE_WATER_EXTRACT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_pipe_item_extract>> PIPE_ITEM_INPUT_ENTITY_TYPE = type("pipe_item_input", mio_icif_pipe_item_extract::new, mio_icif_blocks.PIPE_ITEM_INPUT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_pipe_item>> PIPE_ITEM_TRANSPORT_ENTITY_TYPE = type("pipe_item_transport", (pos, state) -> new mio_icif_pipe_item(null, pos, state), mio_icif_blocks.PIPE_ITEM_TRANSPORT);

    /**
     * Migrates pipe block entities saved by versions that assigned every pipe
     * the pipe_water id when their constructor did not receive a type.
     */
    private static mio_icif_pipe_default createLegacyPipeEntity(BlockPos pos, BlockState state) {
        if (state.is(mio_icif_blocks.PIPE_WATER_EXTRACT.get())) {
            return new mio_icif_pipe_fluid_extract(PIPE_WATER_EXTRACT_ENTITY_TYPE.get(), pos, state);
        }
        if (state.is(mio_icif_blocks.PIPE_ITEM_INPUT.get())) {
            return new mio_icif_pipe_item_extract(PIPE_ITEM_INPUT_ENTITY_TYPE.get(), pos, state);
        }
        if (state.is(mio_icif_blocks.PIPE_ITEM_TRANSPORT.get())) {
            return new mio_icif_pipe_item(PIPE_ITEM_TRANSPORT_ENTITY_TYPE.get(), pos, state);
        }
        return new mio_icif_pipe_fluid(PIPE_WATER_ENTITY_TYPE.get(), pos, state);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_geo_generator>> GEO_GENERATOR_ENTITY_TYPE = type("geo_generator", mio_icif_geo_generator::new, mio_icif_blocks.GEO_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_solar_generator>> SOLAR_GENERATOR_ENTITY_TYPE = type("solar_generator", mio_icif_solar_generator::new, mio_icif_blocks.SOLAR_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_AdvancedSolarPanel>> ADVANCED_SOLAR_PANEL_ENTITY_TYPE = type("advanced_solar_panel", mio_icif_AdvancedSolarPanel::new, mio_icif_blocks.ADVANCED_SOLAR_PANEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_HybridSolarPanel>> HYBRID_SOLAR_PANEL_ENTITY_TYPE = type("hybrid_solar_panel", mio_icif_HybridSolarPanel::new, mio_icif_blocks.HYBRID_SOLAR_PANEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_UltimateHybridSolarPanel>> ULTIMATE_HYBRID_SOLAR_PANEL_ENTITY_TYPE = type("ultimate_hybrid_solar_panel", mio_icif_UltimateHybridSolarPanel::new, mio_icif_blocks.ULTIMATE_HYBRID_SOLAR_PANEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_QuantumSolarPanel>> QUANTUM_SOLAR_PANEL_ENTITY_TYPE = type("quantum_solar_panel", mio_icif_QuantumSolarPanel::new, mio_icif_blocks.QUANTUM_SOLAR_PANEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_MetsAdvancedSolarGenerator>> METS_ADVANCED_SOLAR_GENERATOR_ENTITY_TYPE = type("mets_advanced_solar_generator", mio_icif_MetsAdvancedSolarGenerator::new, mio_icif_blocks.METS_ADVANCED_SOLAR_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_PhotonResonanceSolarGenerator>> PHOTON_RESONANCE_SOLAR_GENERATOR_ENTITY_TYPE = type("photon_resonance_solar_generator", mio_icif_PhotonResonanceSolarGenerator::new, mio_icif_blocks.PHOTON_RESONANCE_SOLAR_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_UltimatePhotonResonanceSolarGenerator>> ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR_ENTITY_TYPE = type("ultimate_photon_resonance_solar_generator", mio_icif_UltimatePhotonResonanceSolarGenerator::new, mio_icif_blocks.ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_QuantumGenerator>> QUANTUM_GENERATOR_ENTITY_TYPE = type("quantum_generator", mio_icif_QuantumGenerator::new, mio_icif_blocks.QUANTUM_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wind_generator>> WIND_GENERATOR_ENTITY_TYPE = type("wind_generator", mio_icif_wind_generator::new, mio_icif_blocks.WIND_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_water_generator>> WATER_GENERATOR_ENTITY_TYPE = type("water_generator", mio_icif_water_generator::new, mio_icif_blocks.WATER_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Semifluid_generator>> SEMIFLUID_GENERATOR_ENTITY_TYPE = type("semifluid_generator", mio_icif_Semifluid_generator::new, mio_icif_blocks.SEMIFLUID_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_geomagnetic_generator>> GEOMAGNETIC_GENERATOR_ENTITY_TYPE = type("geomagnetic_generator", mio_icif_geomagnetic_generator::new, mio_icif_blocks.GEOMAGNETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_diesel_generator>> DIESEL_GENERATOR_ENTITY_TYPE = type("diesel_generator", mio_icif_diesel_generator::new, mio_icif_blocks.DIESEL_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_heat_generator_elc>> HEAT_GENERATOR_ELC = type("heat_generator_elc", mio_icif_heat_generator_elc::new, mio_icif_blocks.HEAT_GENERATOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_solid_heat_generator>> SOLID_HEAT_GENERATOR = type("solid_heat_generator", mio_icif_solid_heat_generator::new, mio_icif_blocks.SOLID_HEAT_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_fluid_heat_generator>> FLUID_HEAT_GENERATOR = type("fluid_heat_generator", mio_icif_fluid_heat_generator::new, mio_icif_blocks.FLUID_HEAT_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_stirling_generator>> STIRLING_GENERATOR_ENTITY_TYPE = type("stirling_generator", mio_icif_stirling_generator::new, mio_icif_blocks.STIRLING_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_drop_generator>> DROP_GENERATOR_ENTITY_TYPE = type("drop_generator", mio_icif_drop_generator::new, mio_icif_blocks.DROP_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_advanced_drop_generator>> ADVANCED_DROP_GENERATOR_ENTITY_TYPE = type("advanced_drop_generator", mio_icif_advanced_drop_generator::new, mio_icif_blocks.ADVANCED_DROP_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_advanced_stirling_generator>> ADVANCED_STIRLING_GENERATOR_ENTITY_TYPE = type("advanced_stirling_generator", mio_icif_advanced_stirling_generator::new, mio_icif_blocks.ADVANCED_STIRLING_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_advanced_semifluid_generator>> ADVANCED_SEMIFLUID_GENERATOR_ENTITY_TYPE = type("advanced_semifluid_generator", mio_icif_advanced_semifluid_generator::new, mio_icif_blocks.ADVANCED_SEMIFLUID_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_experience_generator>> EXPERIENCE_GENERATOR_ENTITY_TYPE = type("experience_generator", mio_icif_experience_generator::new, mio_icif_blocks.EXPERIENCE_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_advanced_experience_generator>> ADVANCED_EXPERIENCE_GENERATOR_ENTITY_TYPE = type("advanced_experience_generator", mio_icif_advanced_experience_generator::new, mio_icif_blocks.ADVANCED_EXPERIENCE_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Manual_KineticU_Generator>> MANUAL_KINETIC_GENERATOR_ENTITY_TYPE = type("manual_kinetic_generator", mio_icif_Manual_KineticU_Generator::new, mio_icif_blocks.MANUAL_KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_kinetic_generator>> KINETIC_GENERATOR_ENTITY_TYPE = type("kinetic_generator", mio_icif_kinetic_generator::new, mio_icif_blocks.KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_turbo_kinetic_generator>> TURBO_KINETIC_GENERATOR_ENTITY_TYPE = type("turbo_kinetic_generator", mio_icif_turbo_kinetic_generator::new, mio_icif_blocks.TURBO_KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_twin_turbo_kinetic_generator>> TWIN_TURBO_KINETIC_GENERATOR_ENTITY_TYPE = type("twin_turbo_kinetic_generator", mio_icif_twin_turbo_kinetic_generator::new, mio_icif_blocks.TWIN_TURBO_KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Wind_Kinetic_Generator>> WIND_KINETIC_GENERATOR_ENTITY_TYPE = type("wind_kinetic_generator", (pos, state) -> new mio_icif_Wind_Kinetic_Generator(pos, state, null), mio_icif_blocks.WIND_KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Water_Kinetic_Generator>> WATER_KINETIC_GENERATOR_ENTITY_TYPE = type("water_kinetic_generator", (pos, state) -> new mio_icif_Water_Kinetic_Generator(pos, state, null), mio_icif_blocks.WATER_KINETIC_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Kinetic_Generator_elc>> KINETIC_GENERATOR_ELC_ENTITY_TYPE = type("kinetic_generator_elc", mio_icif_Kinetic_Generator_elc::new, mio_icif_blocks.KINETIC_GENERATOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_Stirling_Kinetic_Generator>> STIRLING_KINETIC_GENERATOR_ENTITY_TYPE = type("stirling_kinetic_generator", mio_icif_Stirling_Kinetic_Generator::new, mio_icif_blocks.STIRLING_KINETIC_GENERATOR);

    // 变压器方块实体类型：工厂统一委托 TransformerEntities，保证放置 / 读档 / 客户端重建得到同一实体类。
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> TRANSFORMER_LV_MV = type("transformer_lv_mv", (pos, state) -> TransformerEntities.create(TransformerEntities.Tier.LV_MV, pos, state), mio_icif_blocks.TRANSFORMER_LV_MV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> TRANSFORMER_MV_HV = type("transformer_mv_hv", (pos, state) -> TransformerEntities.create(TransformerEntities.Tier.MV_HV, pos, state), mio_icif_blocks.TRANSFORMER_MV_HV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> TRANSFORMER_HV_EV = type("transformer_hv_ev", (pos, state) -> TransformerEntities.create(TransformerEntities.Tier.HV_EV, pos, state), mio_icif_blocks.TRANSFORMER_HV_EV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> TRANSFORMER_EV_SC = type("transformer_ev_sc", (pos, state) -> TransformerEntities.create(TransformerEntities.Tier.EV_SC, pos, state), mio_icif_blocks.TRANSFORMER_EV_SC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> TRANSFORMER_IV_LUV = type("transformer_iv_luv", (pos, state) -> TransformerEntities.create(TransformerEntities.Tier.IV_LUV, pos, state), mio_icif_blocks.TRANSFORMER_IV_LUV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> TRANSFORMER_LUV_ZPMV = type("transformer_luv_zpmv", (pos, state) -> TransformerEntities.create(TransformerEntities.Tier.LUV_ZPMV, pos, state), mio_icif_blocks.TRANSFORMER_LUV_ZPMV);

    // 注册变压器 MenuType，所有变压器共用同一GUI

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_checker>> CHECKER_ENTITY_TYPE = type("checker", mio_icif_checker::new, mio_icif_blocks.CHECKER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_future_elc>> FUTURE_ELC_ENTITY_TYPE = type("future_elc", mio_icif_future_elc::new, mio_icif_blocks.FUTURE_ELC);

    // 0.1.10.27 (X2): the Trade Terminal
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradeTerminalBlockEntity>> TRADE_TERMINAL_ENTITY_TYPE = type("trade_terminal", TradeTerminalBlockEntity::new, mio_icif_blocks.TRADE_TERMINAL);

    // 0.1.10.42: the Trade Boxes (one type; the block gives the tier)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradeBoxBlockEntity>> TRADE_BOX_ENTITY_TYPE = type("trade_box", TradeBoxBlockEntity::new, mio_icif_blocks.TRADE_BOX, mio_icif_blocks.TRADE_BOX_ADVANCED);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_heat_source_fluid>> HEAT_SOURCE_FLUID = type("heat_source_fluid", mio_icif_heat_source_fluid::new, mio_icif_blocks.HEAT_SOURCE_FLUID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompressorBlockEntity>> COMPRESSOR_ELC_ENTITY_TYPE = type("compressor_elc", CompressorBlockEntity::new, mio_icif_blocks.COMPRESSOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedCompressorBlockEntity>> COMPRESSOR_ADVANCED_ELC_ENTITY_TYPE = type("compressor_advanced_elc", AdvancedCompressorBlockEntity::new, mio_icif_blocks.COMPRESSOR_ADVANCED_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_canner_elc>> CANNER_ELC_ENTITY_TYPE = type("canner_elc", mio_icif_canner_elc::new, mio_icif_blocks.CANNER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MinerBlockEntity>> MINER_ELC_ENTITY_TYPE = type("miner_elc", MinerBlockEntity::new, mio_icif_blocks.MINER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedMinerBlockEntity>> ADVANCED_MINER_ELC_ENTITY_TYPE = type("advanced_miner_elc", AdvancedMinerBlockEntity::new, mio_icif_blocks.ADVANCED_MINER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_pump_elc>> PUMP_ELC_ENTITY_TYPE = type("pump_elc", mio_icif_pump_elc::new, mio_icif_blocks.PUMP_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_electrolyzer_elc>> ELECTROLYZER = type("electrolyzer", mio_icif_electrolyzer_elc::new, mio_icif_blocks.ELECTROLYZER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_recycler_elc>> RECYCLER_ELC_ENTITY_TYPE = type("recycler_elc", mio_icif_recycler_elc::new, mio_icif_blocks.RECYCLER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_induction_elc>> INDUCTION_ELC_ENTITY_TYPE = type("induction_elc", mio_icif_induction_elc::new, mio_icif_blocks.INDUCTION_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_matter_elc>> MATTER_ELC_ENTITY_TYPE = type("matter_elc", mio_icif_matter_elc::new, mio_icif_blocks.MATTER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_large_fabricator_core_entity>> LARGE_FABRICATOR_CORE = type("large_fabricator_core", mio_icif_large_fabricator_core_entity::new, mio_icif_blocks.LARGE_FABRICATOR_CORE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_large_fabricator_input_iv_entity>> LARGE_FABRICATOR_INPUT_IV = type("large_fabricator_input_iv", mio_icif_large_fabricator_input_iv_entity::new, mio_icif_blocks.LARGE_FABRICATOR_INPUT_IV);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_large_fabricator_tank_entity>> LARGE_FABRICATOR_TANK = type("large_fabricator_tank", mio_icif_large_fabricator_tank_entity::new, mio_icif_blocks.LARGE_FABRICATOR_TANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_large_fabricator_scrap_entity>> LARGE_FABRICATOR_SCRAP = type("large_fabricator_scrap", mio_icif_large_fabricator_scrap_entity::new, mio_icif_blocks.LARGE_FABRICATOR_SCRAP);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_neutron_polymerizer>> NEUTRON_POLYMERIZER_ENTITY_TYPE = type("neutron_polymerizer", mio_icif_neutron_polymerizer::new, mio_icif_blocks.NEUTRON_POLYMERIZER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_unlimit_generator>> UNLIMIT_GENERATOR_ENTITY_TYPE = type("unlimit_generator", mio_icif_unlimit_generator::new, mio_icif_blocks.UNLIMIT_GENERATOR);

    // 0.1.10.11: Creative Generator
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_creative_generator>> CREATIVE_GENERATOR_ENTITY_TYPE = type("creative_generator", mio_icif_creative_generator::new, mio_icif_blocks.CREATIVE_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_metal_former>> METAL_FORMER_ENTITY_TYPE = type("metal_former", mio_icif_metal_former::new, mio_icif_blocks.METAL_FORMER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_metal_former_advanced>> METAL_FORMER_ADVANCED_ENTITY_TYPE = type("metal_former_advanced", mio_icif_metal_former_advanced::new, mio_icif_blocks.METAL_FORMER_ADVANCED);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_centrifuge_elc>> CENTRIFUGE_ELC_ENTITY_TYPE = type("centrifuge_elc", mio_icif_centrifuge_elc::new, mio_icif_blocks.CENTRIFUGE_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_nuclear_reactor_generator>> NUCLEAR_REACTOR_GENERATOR_ENTITY_TYPE = type("nuclear_reactor_generator", mio_icif_nuclear_reactor_generator::new, mio_icif_blocks.NUCLEAR_REACTOR_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_reactor_chamber>> REACTOR_CHAMBER_ENTITY_TYPE = type("reactor_chamber", mio_icif_reactor_chamber::new, mio_icif_blocks.REACTOR_CHAMBER);

    // 0.1.10.36: the steam reactor and its chamber
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_steam_reactor>> STEAM_REACTOR_ENTITY_TYPE = type("steam_reactor", mio_icif_steam_reactor::new, mio_icif_blocks.STEAM_REACTOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_steam_reactor_chamber>> STEAM_REACTOR_CHAMBER_ENTITY_TYPE = type("steam_reactor_chamber", mio_icif_steam_reactor_chamber::new, mio_icif_blocks.STEAM_REACTOR_CHAMBER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_steam_turbine>> STEAM_TURBINE_ENTITY_TYPE = type("steam_turbine", mio_icif_steam_turbine::new, mio_icif_blocks.STEAM_TURBINE);
    // 0.1.10.39: the Steam Tunnel
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTunnelBlockEntity>> STEAM_TUNNEL_ENTITY_TYPE = type("steam_tunnel", SteamTunnelBlockEntity::new, mio_icif_blocks.STEAM_TUNNEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTunnelFluidPortBlockEntity>> STEAM_TUNNEL_FLUID_PORT_ENTITY_TYPE = type("steam_tunnel_fluid_port", SteamTunnelFluidPortBlockEntity::new, mio_icif_blocks.STEAM_TUNNEL_FLUID_PORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTunnelPowerPortBlockEntity>> STEAM_TUNNEL_POWER_PORT_ENTITY_TYPE = type("steam_tunnel_power_port", SteamTunnelPowerPortBlockEntity::new, mio_icif_blocks.STEAM_TUNNEL_POWER_PORT);
    // 0.1.11.92: the fusion reactor's controller and power output port
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FusionControllerBlockEntity>> FUSION_CONTROLLER_ENTITY_TYPE = type("fusion_controller", FusionControllerBlockEntity::new, mio_icif_blocks.FUSION_CONTROLLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FusionPowerPortBlockEntity>> FUSION_POWER_PORT_ENTITY_TYPE = type("fusion_power_port", FusionPowerPortBlockEntity::new, mio_icif_blocks.FUSION_POWER_PORT);
    // 0.1.11.97: the fuel injection port and the disruption mitigation port (slots of their own and a screen)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FusionItemPortBlockEntity>> FUSION_ITEM_PORT_ENTITY_TYPE = type("fusion_item_port", FusionItemPortBlockEntity::new, mio_icif_blocks.FUSION_FUEL_PORT, mio_icif_blocks.FUSION_MITIGATION_PORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_reactor_fluid_port>> REACTOR_FLUID_PORT_ENTITY_TYPE = type("reactor_fluid_port", mio_icif_reactor_fluid_port::new, mio_icif_blocks.REACTOR_FLUID_PORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_reactor_access_hatch>> REACTOR_ACCESS_HATCH_ENTITY_TYPE = type("reactor_access_hatch", mio_icif_reactor_access_hatch::new, mio_icif_blocks.REACTOR_ACCESS_HATCH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_redstone_reactor_coolant_injector>> REDSTONE_REACTOR_COOLANT_INJECTOR_ENTITY_TYPE = type("redstone_reactor_coolant_injector", mio_icif_redstone_reactor_coolant_injector::new, mio_icif_blocks.REDSTONE_REACTOR_COOLANT_INJECTOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_lapis_reactor_coolant_injector>> LAPIS_REACTOR_COOLANT_INJECTOR_ENTITY_TYPE = type("lapis_reactor_coolant_injector", mio_icif_lapis_reactor_coolant_injector::new, mio_icif_blocks.LAPIS_REACTOR_COOLANT_INJECTOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_terra_elc>> TERRA_ELC_ENTITY_TYPE = type("terra_elc", mio_icif_terra_elc::new, mio_icif_blocks.TERRA_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_reactor_nuke>> NUKE_ENTITY_TYPE = type("nuke", mio_icif_reactor_nuke::new, mio_icif_blocks.NUKE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_rt_generator>> RT_GENERATOR_ENTITY_TYPE = type("rt_generator", mio_icif_rt_generator::new, mio_icif_blocks.RT_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_rt_heat_generator>> RT_HEAT_GENERATOR = type("rt_heat_generator", mio_icif_rt_heat_generator::new, mio_icif_blocks.RT_HEAT_GENERATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_megnetizer>> MAGNETIZER_ENTITY_TYPE = type("magnetizer", mio_icif_megnetizer::new, mio_icif_blocks.MAGNETIZER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_tesla>> TESLA_ENTITY_TYPE = type("tesla", mio_icif_tesla::new, mio_icif_blocks.TESLA);

    // Laser defence towers share one entity class, parameterised by spec.
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyTerminalBlockEntity>> ENERGY_TERMINAL = type("energy_terminal", EnergyTerminalBlockEntity::new, mio_icif_blocks.ENERGY_TERMINAL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_laser_tower>> LASER_DEFENSE_TOWER_ENTITY_TYPE = type("laser_defense_tower", (pos, state) -> new mio_icif_laser_tower(mio_icif_block_entities.LASER_DEFENSE_TOWER_ENTITY_TYPE.get(), pos, state, mio_icif_laser_tower.GROUND), mio_icif_blocks.LASER_DEFENSE_TOWER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_laser_tower>> SKY_PATROL_LASER_TOWER_ENTITY_TYPE = type("sky_patrol_laser_tower", (pos, state) -> new mio_icif_laser_tower(mio_icif_block_entities.SKY_PATROL_LASER_TOWER_ENTITY_TYPE.get(), pos, state, mio_icif_laser_tower.SKY_PATROL), mio_icif_blocks.SKY_PATROL_LASER_TOWER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_matron_elc>> MATRON_ELC_ENTITY_TYPE = type("matron_elc", mio_icif_matron_elc::new, mio_icif_blocks.MATRON_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_harvest_elc>> HARVEST_ELC_ENTITY_TYPE = type("harvest_elc", mio_icif_harvest_elc::new, mio_icif_blocks.HARVEST_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_teleporter_elc>> TELEPORTER_ELC_ENTITY_TYPE = type("teleporter_elc", mio_icif_teleporter_elc::new, mio_icif_blocks.TELEPORTER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_crop_entity>> CROP_ENTITY_TYPE = type("crop", mio_icif_crop_entity::new, mio_icif_blocks.CROP_STICK, mio_icif_blocks.CROP_STICK_UPGRADED);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_scanner_elc>> SCANNER_ELC_ENTITY_TYPE = type("scanner_elc", mio_icif_scanner_elc::new, mio_icif_blocks.SCANNER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_molecular_transformer>> MOLECULAR_TRANSFORMER_ENTITY_TYPE = type("molecular_transformer", mio_icif_molecular_transformer::new, mio_icif_blocks.MOLECULAR_TRANSFORMER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_pattern_storage>> PATTERN_STORAGE_ENTITY_TYPE = type("pattern_storage", mio_icif_pattern_storage::new, mio_icif_blocks.PATTERN_STORAGE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_replicator_elc>> REPLICATOR_ELC_ENTITY_TYPE = type("replicator_elc", mio_icif_replicator_elc::new, mio_icif_blocks.REPLICATOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_block_foam_entity>> FOAM_ENTITY_TYPE = type("foam", mio_icif_block_foam_entity::new, mio_icif_blocks.CONSTRUCTION_FOAM);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResinCollectorBlockEntity>> RESIN_COLLECTOR = type("resin_collector", ResinCollectorBlockEntity::new, mio_icif_blocks.RESIN_COLLECTOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_storage_box_entity>> STORAGE_BOX_ENTITY_TYPE = type("storage_box", mio_icif_storage_box_entity::new, mio_icif_blocks.STORAGE_BOX_WOOD, mio_icif_blocks.STORAGE_BOX_BRONZE, mio_icif_blocks.STORAGE_BOX_IRON, mio_icif_blocks.STORAGE_BOX_ADVIRON, mio_icif_blocks.STORAGE_BOX_IRIDIUM, mio_icif_blocks.STORAGE_BOX_TITANIUM);

    // 注册青铜储罐方块实体类型 (16桶 = 16000 mB)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_bronze_tank_entity>> BRONZE_TANK = type("bronze_tank", mio_icif_bronze_tank_entity::new, mio_icif_blocks.BRONZE_TANK);
    // 注册铁储罐方块实体类型 (32桶 = 32000 mB)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_iron_tank_entity>> IRON_TANK = type("iron_tank", mio_icif_iron_tank_entity::new, mio_icif_blocks.IRON_TANK);
    // 注册钛储罐方块实体类型 (64桶 = 64000 mB)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_titanium_tank_entity>> TITANIUM_TANK = type("titanium_tank", mio_icif_titanium_tank_entity::new, mio_icif_blocks.TITANIUM_TANK);
    // 注册精炼铁(adviron)储罐方块实体类型 (128桶 = 128000 mB)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_adviron_tank_entity>> ADVIRON_TANK = type("adviron_tank", mio_icif_adviron_tank_entity::new, mio_icif_blocks.ADVIRON_TANK);
    // 注册铱储罐方块实体类型 (1024桶 = 1024000 mB)
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_iridium_tank_entity>> IRIDIUM_TANK = type("iridium_tank", mio_icif_iridium_tank_entity::new, mio_icif_blocks.IRIDIUM_TANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_barrel_entity>> BARREL = type("barrel", mio_icif_barrel_entity::new, mio_icif_blocks.BARREL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_item_buffer_elc>> ITEM_BUFFER_ELC = type("item_buffer_elc", mio_icif_item_buffer_elc::new, mio_icif_blocks.ITEM_BUFFER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_sorter_elc>> SORTER_ELC = type("sorter_elc", mio_icif_sorter_elc::new, mio_icif_blocks.SORTER_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_item_distributor_elc>> ITEM_DISTRIBUTOR_ELC = type("item_distributor_elc", mio_icif_item_distributor_elc::new, mio_icif_blocks.ITEM_DISTRIBUTOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_fluid_distributor_elc>> FLUID_DISTRIBUTOR_ELC = type("fluid_distributor_elc", mio_icif_fluid_distributor_elc::new, mio_icif_blocks.FLUID_DISTRIBUTOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_weighted_fluid_distributor_elc>> WEIGHTED_FLUID_DISTRIBUTOR_ELC = type("weighted_fluid_distributor_elc", mio_icif_weighted_fluid_distributor_elc::new, mio_icif_blocks.WEIGHTED_FLUID_DISTRIBUTOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_fluid_regulator_elc>> FLUID_REGULATOR_ELC = type("fluid_regulator_elc", mio_icif_fluid_regulator_elc::new, mio_icif_blocks.FLUID_REGULATOR_ELC);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_batch_crafter>> BATCH_CRAFTER = type("batch_crafter", mio_icif_batch_crafter::new, mio_icif_blocks.BATCH_CRAFTER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_chunk_loader>> CHUNK_LOADER = type("chunk_loader", mio_icif_chunk_loader::new, mio_icif_blocks.CHUNK_LOADER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_industrial_workbench>> INDUSTRIAL_WORKBENCH_ENTITY_TYPE = type("industrial_workbench", mio_icif_industrial_workbench::new, mio_icif_blocks.INDUSTRIAL_WORKBENCH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_energy_converter_entity>> ENERGY_CONVERTER_ENTITY_TYPE = type("energy_converter", mio_icif_energy_converter_entity::new, mio_icif_blocks.ENERGY_CONVERTER);

    // ========== 石油钻机方块实体 ==========
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_oil_rig_core_entity>> OIL_RIG_CORE = type("oil_rig_core", mio_icif_oil_rig_core_entity::new, mio_icif_blocks.OIL_RIG_CORE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_oil_rig_base_entity>> OIL_RIG_BASE = type("oil_rig_base", mio_icif_oil_rig_base_entity::new, mio_icif_blocks.OIL_RIG_BASE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_oil_rig_input_entity>> OIL_RIG_INPUT = type("oil_rig_input", mio_icif_oil_rig_input_entity::new, mio_icif_blocks.OIL_RIG_INPUT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_oil_rig_output_entity>> OIL_RIG_OUTPUT = type("oil_rig_output", mio_icif_oil_rig_output_entity::new, mio_icif_blocks.OIL_RIG_OUTPUT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_oil_rig_panel_entity>> OIL_RIG_PANEL = type("oil_rig_panel", mio_icif_oil_rig_panel_entity::new, mio_icif_blocks.OIL_RIG_PANEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_dimension_oil_rig_core_entity>> DIMENSION_OIL_RIG_CORE = type("dimension_oil_rig_core", mio_icif_dimension_oil_rig_core_entity::new, mio_icif_blocks.DIMENSION_OIL_RIG_CORE);

    /** The blocks are read when the game registers the type: they are registered before it. */
    @SafeVarargs
    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> type(String id, BlockEntityType.BlockEntitySupplier<T> make, Supplier<? extends Block>... blocks) {
        return BLOCK_ENTITIES.register(id, () -> BlockEntityType.Builder.of(make, Arrays.stream(blocks).map(Supplier::get).toArray(Block[]::new)).build(null));
    }

    @SafeVarargs
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<mio_icif_wire>> wire(String id, CableTier tier, boolean insulated, Supplier<? extends Block>... blocks) {
        return BLOCK_ENTITIES.register(id, () -> {
            BlockEntityType<mio_icif_wire> type = BlockEntityType.Builder.of((pos, state) -> insulated ? new mio_icif_wire(pos, state, tier, true) : new mio_icif_wire(pos, state, tier),
                Arrays.stream(blocks).map(Supplier::get).toArray(Block[]::new)).build(null);
            if (insulated) mio_icif_wire.registerIsolationWireType(tier, type);
            else mio_icif_wire.registerWireType(tier, type);
            return type;
        });
    }

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
