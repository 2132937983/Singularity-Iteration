package com.miophas.singularity_iteration.common.registry;

import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.processing.ProcessingMachines;
import com.miophas.singularity_iteration.common.block.pipe.FluidPipeBlock;
import com.miophas.singularity_iteration.common.item.transport.FluidPipeItem;
import com.miophas.singularity_iteration.core.api.transport.PipeGrade;
import com.miophas.singularity_iteration.core.api.transport.PipeSize;

import com.miophas.singularity_iteration.common.block.mio_icif_block_electric_light;

import com.miophas.singularity_iteration.common.block.environment.BlockRubberWood;
import com.miophas.singularity_iteration.common.block.environment.BlockStrippedRubberWood;
import com.miophas.singularity_iteration.common.block.environment.mio_icif_have_rub_wood;
import com.miophas.singularity_iteration.common.block.environment.mio_icif_radioactive_block;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.world.feature.WorldGeneration;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;

import java.util.Optional;
import com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_IC_TNT;
import com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_Nuke;
import com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_Reactor_Access_Hatch;
import com.miophas.singularity_iteration.common.block.ore.mio_icif_block_Ore_Lead;
import com.miophas.singularity_iteration.common.block.ore.mio_icif_block_Ore_Uranium;
import com.miophas.singularity_iteration.common.block.pipe.mio_icif_block_pipe_item;
import com.miophas.singularity_iteration.common.block.pipe.mio_icif_block_pipe_water;
import com.miophas.singularity_iteration.common.block.pipe.mio_icif_block_pipe_water_extract;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_alloy_door;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_alloy_glass;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_irradiant_glass_pane;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_bronze;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_fence_iron;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_foam;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_scaffold;
import com.miophas.singularity_iteration.common.block.build.mio_icif_storage_box;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_planks;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_stairs;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_slab;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_fence;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_fence_gate;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_door;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_trapdoor;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_pressure_plate;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_button;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_sign;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_wall_sign;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_hanging_sign;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_rubber_wall_hanging_sign;
import com.miophas.singularity_iteration.common.block.build.mio_icif_bronze_tank;
import com.miophas.singularity_iteration.common.block.build.mio_icif_iron_tank;
import com.miophas.singularity_iteration.common.block.build.mio_icif_titanium_tank;
import com.miophas.singularity_iteration.common.block.build.mio_icif_adviron_tank;
import com.miophas.singularity_iteration.common.block.build.mio_icif_iridium_tank;
import com.miophas.singularity_iteration.common.block.crop.enriched.CopperRichCrop;
import com.miophas.singularity_iteration.common.block.crop.enriched.IronRichCrop;
import com.miophas.singularity_iteration.common.block.crop.enriched.LeadRichCrop;
import com.miophas.singularity_iteration.common.block.crop.enriched.TinRichCrop;
import com.miophas.singularity_iteration.common.block.crop.enriched.TitaniumRichCrop;
import com.miophas.singularity_iteration.common.block.crop.enriched.UraniumRichCrop;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_core;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_base;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_input;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_output;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_oil_rig_panel;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_titanium_drill_frame;
import com.miophas.singularity_iteration.common.block.oilrig.mio_icif_block_dimension_oil_rig_core;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_bat_box;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_batbox_charger;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_cesu_charger;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_mfe_charger;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_mfsu_charger;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_mfsu;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_mfe;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_cesu;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_lesu;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_lesu_charger;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_eesu;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_eesu_charger;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_gesu_core;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_gesu_input_iv;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_gesu_output_iv;
import com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_gesu_output_luv;
import com.miophas.singularity_iteration.common.block.crop.mio_icif_crop_stick;
import com.miophas.singularity_iteration.common.block.crop.mio_icif_crop_stick_upgraded;
import com.miophas.singularity_iteration.common.block.crop.mio_icif_block_weed;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_harvest;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_future_elc;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former_advanced;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_industrial_workbench;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_barrel;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_steam_generator;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_steam_repressurizer;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_solar_distiller;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_condenser;
import com.miophas.singularity_iteration.common.block.kugenerator.mio_icif_block_steam_kinetic_generator;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_canner_elc;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_miner_elc;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_advanced_miner_elc;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_mining_pipe;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_pump_elc;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_redstone_reactor_coolant_injector;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_lapis_reactor_coolant_injector;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_terra_elc;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_teleporter_elc;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer_lTom;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer_mToh;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer_hToe;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer_eTos;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer_iv;
import com.miophas.singularity_iteration.common.block.transformer.mio_icif_block_transformer_luv;
import com.miophas.singularity_iteration.common.blockentity.pipe.mio_icif_pipe_item;
import com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.common.block.kugenerator.mio_icif_Block_Manual_Kinetic_Generator;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_Nuclear_Reactor_Generator;
import com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_reactorvessel;
import com.miophas.singularity_iteration.common.block.reactor.mio_icif_block_reactor_redstone_port;
import com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_Reactor_Fluid_Port;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_Semifluid_Generator;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_geomagnetic_antenna;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_geomagnetic_pedestal;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_Solar_Generator;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_AdvancedSolarPanel;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_HybridSolarPanel;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_UltimateHybridSolarPanel;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_QuantumSolarPanel;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_MetsAdvancedSolarGenerator;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_PhotonResonanceSolarGenerator;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_Block_UltimatePhotonResonanceSolarGenerator;
import com.miophas.singularity_iteration.common.block.energy_converter.mio_icif_block_energy_converter;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@SuppressWarnings("null")
public class mio_icif_blocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Singularity_Iteration.MOD_ID);

    public static final DeferredBlock<FluidPipeBlock> FLUID_PIPE_BRONZE = BLOCKS.register("pipe/fluid_pipe_bronze",
        () -> new FluidPipeBlock(Block.Properties.of().strength(1.0f, 5.0f).sound(SoundType.METAL)
            .noOcclusion().requiresCorrectToolForDrops(), PipeGrade.BRONZE));
    public static final DeferredBlock<FluidPipeBlock> FLUID_PIPE_STEEL = BLOCKS.register("pipe/fluid_pipe_steel",
        () -> new FluidPipeBlock(Block.Properties.of().strength(1.0f, 5.0f).sound(SoundType.METAL)
            .noOcclusion().requiresCorrectToolForDrops(), PipeGrade.STEEL));
    public static final java.util.List<net.neoforged.neoforge.registries.DeferredItem<FluidPipeItem>> FLUID_PIPE_ITEMS = registerFluidPipeItems();

    private static java.util.List<net.neoforged.neoforge.registries.DeferredItem<FluidPipeItem>> registerFluidPipeItems() {
        var items = new java.util.ArrayList<net.neoforged.neoforge.registries.DeferredItem<FluidPipeItem>>();
        for (PipeGrade grade : PipeGrade.values()) for (PipeSize size : PipeSize.values()) {
            items.add(mio_icif_items.ITEMS.register("pipe/fluid_pipe_" + grade.getSerializedName() + "_" + size.getSerializedName(),
                () -> new FluidPipeItem((grade == PipeGrade.BRONZE ? FLUID_PIPE_BRONZE : FLUID_PIPE_STEEL).get(), size)));
        }
        return java.util.List.copyOf(items);
    }

    public static Item fluidPipeItem(PipeGrade grade, PipeSize size) {
        return FLUID_PIPE_ITEMS.get(grade.ordinal() * PipeSize.values().length + size.ordinal()).get();
    }

    private static <T extends Block> void registerBlockItems(String name, DeferredBlock<T> block) {
        // 0.1.9.1: machine items return their stored inventory when used as a crafting material
        mio_icif_items.ITEMS.register(name, () -> new com.miophas.singularity_iteration.common.block.MachineBlockItem(block.get(), new Item.Properties()));
    }

    private static <T extends Block> DeferredBlock<T> registerBlock(String name, Supplier<T> block) {
        DeferredBlock<T> blocks = BLOCKS.register(name, block);
        registerBlockItems(name, blocks);
        return blocks;
    }

    private static <T extends Block> DeferredBlock<T> registerBlockNoItem(String name, Supplier<T> block) {
        return BLOCKS.register(name, block);
    }

    public static final DeferredBlock<Block> BLOCK_ORE_TIN = registerBlock("block_ore_tin", () -> new Block(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BLOCK_TIN = registerBlock("block_tin", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    
    public static final DeferredBlock<mio_icif_block_Ore_Uranium> BLOCK_ORE_URAN = registerBlock("block_ore_uran", () -> new mio_icif_block_Ore_Uranium(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops().randomTicks()));

    public static final DeferredBlock<Block> BLOCK_URAN = registerBlock("block_uranium", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_Ore_Lead> BLOCK_ORE_LEAD = registerBlock("block_ore_lead", () -> new mio_icif_block_Ore_Lead(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops().randomTicks()));

    public static final DeferredBlock<Block> BLOCK_LEAD = registerBlock("block_lead", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    // 注册粗矿块
    public static final DeferredBlock<Block> BLOCK_RAW_TIN = registerBlock("block_raw_tin", () -> new Block(Block.Properties.of().mapColor(MapColor.RAW_IRON).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_RAW_URAN = registerBlock("block_raw_uranium", () -> new Block(Block.Properties.of().mapColor(MapColor.RAW_IRON).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_RAW_LEAD = registerBlock("block_raw_lead", () -> new Block(Block.Properties.of().mapColor(MapColor.RAW_IRON).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_RAW_NIOBIUM = registerBlock("block_raw_niobium", () -> new Block(Block.Properties.of().mapColor(MapColor.RAW_IRON).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_RAW_TITANIUM = registerBlock("block_raw_titanium", () -> new Block(Block.Properties.of().mapColor(MapColor.RAW_IRON).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    // 注册深层矿石变种
    public static final DeferredBlock<Block> BLOCK_ORE_TIN_IN_DEEP = registerBlock("block_ore_tin_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3.0f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BLOCK_ORE_URAN_IN_DEEP = registerBlock("block_ore_uran_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3.0f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().randomTicks()));

    public static final DeferredBlock<Block> BLOCK_ORE_LEAD_IN_DEEP = registerBlock("block_ore_lead_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3.0f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().randomTicks()));

    // 0.1.11.98: silver ore (stone and deepslate, rarer than lead, about as rare as gold), the silver block and the raw silver
    // block. The Shining crop's last stage needs silver ore or a silver block under it; an iron pickaxe mines them.
    public static final DeferredBlock<Block> BLOCK_ORE_SILVER = registerBlock("block_ore_silver", () -> new Block(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_ORE_SILVER_IN_DEEP = registerBlock("block_ore_silver_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_SILVER = registerBlock("block_silver", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_RAW_SILVER = registerBlock("block_raw_silver", () -> new Block(Block.Properties.of().mapColor(MapColor.RAW_IRON).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    // 0.1.10.36: deepslate iridium ore. No world generation: a nuclear blast turns deepslate ores into it. Needs a diamond pickaxe.
    public static final DeferredBlock<Block> BLOCK_ORE_IRIDIUM_IN_DEEP = registerBlock("block_ore_iridium_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));

    // 注册铌矿石
    public static final DeferredBlock<Block> BLOCK_ORE_NIOBIUM = registerBlock("block_ore_niobium", () -> new Block(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_ORE_NIOBIUM_IN_DEEP = registerBlock("block_ore_niobium_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3.0f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_NIOBIUM = registerBlock("block_niobium", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    // 注册钛矿石
    public static final DeferredBlock<Block> BLOCK_ORE_TITANIUM = registerBlock("block_ore_titanium", () -> new Block(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 3.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_ORE_TITANIUM_IN_DEEP = registerBlock("block_ore_titanium_in_deep", () -> new Block(Block.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3.0f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> BLOCK_TITANIUM = registerBlock("block_titanium", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    // 注册基础机器外壳
    public static final DeferredBlock<Block> MACHINE_HULL_BASIC = registerBlock("producer/block_machine_hull_basic", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册高级机器外壳
    public static final DeferredBlock<Block> MACHINE_HULL_ADVANCED = registerBlock("producer/block_machine_hull_advanced", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册火力发电机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> THERMAL_GENERATOR =
        registerBlock("generator/block_thermal_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.THERMAL, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册地热发电机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> GEO_GENERATOR =
        registerBlock("generator/block_geo_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.GEOTHERMAL, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册太阳能发电机方块
    public static final DeferredBlock<mio_icif_Block_Solar_Generator> SOLAR_GENERATOR =
        registerBlock("generator/block_solar_generator", () -> new mio_icif_Block_Solar_Generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    // 注册高级太阳能发电机方块
    public static final DeferredBlock<mio_icif_Block_AdvancedSolarPanel> ADVANCED_SOLAR_PANEL =
        registerBlock("generator/block_advanced_solar_panel", () -> new mio_icif_Block_AdvancedSolarPanel(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    // 注册混合太阳能发电机方块
    public static final DeferredBlock<mio_icif_Block_HybridSolarPanel> HYBRID_SOLAR_PANEL =
        registerBlock("generator/block_hybrid_solar_panel", () -> new mio_icif_Block_HybridSolarPanel(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    // 注册终极混合太阳能发电机方块
    public static final DeferredBlock<mio_icif_Block_UltimateHybridSolarPanel> ULTIMATE_HYBRID_SOLAR_PANEL =
        registerBlock("generator/block_ultimate_hybrid_solar_panel", () -> new mio_icif_Block_UltimateHybridSolarPanel(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    // 注册量子太阳能发电机方块
    public static final DeferredBlock<mio_icif_Block_QuantumSolarPanel> QUANTUM_SOLAR_PANEL =
        registerBlock("generator/block_quantum_solar_panel", () -> new mio_icif_Block_QuantumSolarPanel(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<mio_icif_Block_MetsAdvancedSolarGenerator> METS_ADVANCED_SOLAR_GENERATOR =
        registerBlock("generator/block_mets_advanced_solar_generator", () -> new mio_icif_Block_MetsAdvancedSolarGenerator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<mio_icif_Block_PhotonResonanceSolarGenerator> PHOTON_RESONANCE_SOLAR_GENERATOR =
        registerBlock("generator/block_photon_resonance_solar_generator", () -> new mio_icif_Block_PhotonResonanceSolarGenerator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<mio_icif_Block_UltimatePhotonResonanceSolarGenerator> ULTIMATE_PHOTON_RESONANCE_SOLAR_GENERATOR =
        registerBlock("generator/block_ultimate_photon_resonance_solar_generator", () -> new mio_icif_Block_UltimatePhotonResonanceSolarGenerator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    // 注册量子发电机方块
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> QUANTUM_GENERATOR =
        registerBlock("generator/block_quantum_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.QUANTUM, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册风力发电机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WIND_GENERATOR =
        registerBlock("generator/block_wind_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.WIND, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));   // 0.1.11.169: SCXSYGL's open model

    // 注册水力发电机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WATER_GENERATOR =
        registerBlock("generator/block_water_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.WATER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));   // 0.1.11.169: SCXSYGL's open model

    // 注册半流质发电机方块
    public static final DeferredBlock<mio_icif_Block_Semifluid_Generator> SEMIFLUID_GENERATOR =
        registerBlock("generator/block_semifluid_generator", () -> new mio_icif_Block_Semifluid_Generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册地磁发电机方块
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> GEOMAGNETIC_GENERATOR =
        registerBlock("generator/block_geomagnetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.GEOMAGNETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册地磁发电机天线方块
    public static final DeferredBlock<mio_icif_block_geomagnetic_antenna> GEOMAGNETIC_ANTENNA =
        registerBlock("generator/block_geomagnetic_antenna", () -> new mio_icif_block_geomagnetic_antenna(Block.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 2.5f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册地磁发电机基座方块
    public static final DeferredBlock<mio_icif_block_geomagnetic_pedestal> GEOMAGNETIC_PEDESTAL =
        registerBlock("generator/block_geomagnetic_pedestal", () -> new mio_icif_block_geomagnetic_pedestal(Block.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 2.5f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册柴油发电机方块
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> DIESEL_GENERATOR =
        registerBlock("generator/block_diesel_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.DIESEL, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册电力发热机方块（使用 FE 产生 HU）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> HEAT_GENERATOR_ELC =
        registerBlock("hugenerator/block_heat_generator_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.ELECTRIC_HEAT, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册固体加热机方块（燃烧燃料产生 HU）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> SOLID_HEAT_GENERATOR =
        registerBlock("hugenerator/block_solid_heat_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.SOLID_HEAT, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体加热机方块（燃烧沼气产生 HU）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> FLUID_HEAT_GENERATOR =
        registerBlock("hugenerator/block_fluid_heat_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.FLUID_HEAT, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册放射性同位素温差加热机方块（使用RTG靶丸产生 HU）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> RT_HEAT_GENERATOR =
        registerBlock("hugenerator/block_rt_heat_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.RADIOISOTOPE_HEAT, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册热交换机方块（通过热交换器将热冷却剂或岩浆转化为热能）
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> HEAT_SOURCE_FLUID =
        registerBlock("hugenerator/block_heat_source_fluid", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.HEAT_EXCHANGER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册斯特林发电机方块（使用 HU 产生 FE）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> STIRLING_GENERATOR =
        registerBlock("generator/block_stirling_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.STIRLING, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> DROP_GENERATOR =
        registerBlock("generator/block_drop_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.DROP, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> ADVANCED_DROP_GENERATOR =
        registerBlock("generator/block_advanced_drop_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.ADVANCED_DROP, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> ADVANCED_STIRLING_GENERATOR =
        registerBlock("generator/block_advanced_stirling_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.ADVANCED_STIRLING, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> ADVANCED_SEMIFLUID_GENERATOR =
        registerBlock("generator/block_advanced_semifluid_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.ADVANCED_SEMIFLUID, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 0.1.11.210: the SCXSYGL models of both experience generators are open frames, not full cubes: noOcclusion, or the
    // faces of the blocks beside them are culled and the gaps show through the world
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> EXPERIENCE_GENERATOR =
        registerBlock("generator/block_experience_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.EXPERIENCE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> ADVANCED_EXPERIENCE_GENERATOR =
        registerBlock("generator/block_advanced_experience_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.ADVANCED_EXPERIENCE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));

    // 注册手动动能发电机方法
public static final DeferredBlock<mio_icif_Block_Manual_Kinetic_Generator> MANUAL_KINETIC_GENERATOR =
        registerBlock("kugenerator/block_manual_kinetic_generator", () -> new mio_icif_Block_Manual_Kinetic_Generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册风力动能发生机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WIND_KINETIC_GENERATOR =
        registerBlock("kugenerator/block_wind_kinetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.WIND_KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册水力动能发生机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WATER_KINETIC_GENERATOR =
        registerBlock("kugenerator/block_water_kinetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.WATER_KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册电力动能机方块（使用 FE 产生 KU）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> KINETIC_GENERATOR_ELC =
        registerBlock("kugenerator/block_kinetic_generator_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.ELECTRIC_KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册斯特林动能发生机方块（使用 HU + 水产生 KU + 热水）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> STIRLING_KINETIC_GENERATOR =
        registerBlock("kugenerator/block_stirling_kinetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.HeatKineticMachines.STIRLING_KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册动能发电机方块（将动能转换为电能）
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> KINETIC_GENERATOR =
        registerBlock("generator/block_kinetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> TURBO_KINETIC_GENERATOR =
        registerBlock("generator/block_turbo_kinetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.TURBO_KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> TWIN_TURBO_KINETIC_GENERATOR =
        registerBlock("generator/block_twin_turbo_kinetic_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.TWIN_TURBO_KINETIC, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册放射性同位素温差发电机（RTG）
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> RT_GENERATOR =
        registerBlock("generator/block_rt_generator", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.GeneratorMachines.RTG, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 BatBox 方块
    public static final DeferredBlock<mio_icif_bat_box> BAT_BOX = registerBlock("wiring/block_bat_box", () -> new mio_icif_bat_box(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    
    // 注册充电座方法
public static final DeferredBlock<mio_icif_batbox_charger> BATBOX_CHARGER = registerBlock("wiring/block_batbox_charger", () -> new mio_icif_batbox_charger(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    
    // 注册 CESU 充电座方法
public static final DeferredBlock<mio_icif_cesu_charger> CESU_CHARGER = registerBlock("wiring/block_cesu_charger", () -> new mio_icif_cesu_charger(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    
    // 注册 MFE 充电座方法
public static final DeferredBlock<mio_icif_mfe_charger> MFE_CHARGER = registerBlock("wiring/block_mfe_charger", () -> new mio_icif_mfe_charger(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    
    // 注册 MFSU 充电座方法
public static final DeferredBlock<mio_icif_mfsu_charger> MFSU_CHARGER = registerBlock("wiring/block_mfsu_charger", () -> new mio_icif_mfsu_charger(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    
    // 注册 MFSU 方块
    public static final DeferredBlock<mio_icif_mfsu> MFSU = registerBlock("wiring/block_mfsu", () -> new mio_icif_mfsu(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 MFE 方块
    public static final DeferredBlock<mio_icif_mfe> MFE = registerBlock("wiring/block_mfe", () -> new mio_icif_mfe(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 CESU 方块
    public static final DeferredBlock<mio_icif_cesu> CESU = registerBlock("wiring/block_cesu", () -> new mio_icif_cesu(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 LESU 方块
    public static final DeferredBlock<mio_icif_lesu> LESU = registerBlock("wiring/block_lesu", () -> new mio_icif_lesu(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 LESU 充电座方块
    public static final DeferredBlock<mio_icif_lesu_charger> LESU_CHARGER = registerBlock("wiring/block_lesu_charger", () -> new mio_icif_lesu_charger(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 EESU 方块
    public static final DeferredBlock<mio_icif_eesu> EESU = registerBlock("wiring/block_eesu", () -> new mio_icif_eesu(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 EESU 充电座方块
    public static final DeferredBlock<mio_icif_eesu_charger> EESU_CHARGER = registerBlock("wiring/block_eesu_charger", () -> new mio_icif_eesu_charger(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 GESU 核心方块
    public static final DeferredBlock<mio_icif_gesu_core> GESU_CORE = registerBlock("wiring/block_gesu_core", () -> new mio_icif_gesu_core(Block.Properties.of().mapColor(MapColor.METAL).strength(10.0f, 20.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 GESU 输入模块(IV)方块
    public static final DeferredBlock<mio_icif_gesu_input_iv> GESU_INPUT_IV = registerBlock("wiring/block_gesu_input_iv", () -> new mio_icif_gesu_input_iv(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 GESU 输出模块(IV)方块
    public static final DeferredBlock<mio_icif_gesu_output_iv> GESU_OUTPUT_IV = registerBlock("wiring/block_gesu_output_iv", () -> new mio_icif_gesu_output_iv(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 0.1.11.157: TESU (太级储电罐), the 7 x 7 x 13 storage cylinder (data/mio_icif/multiblock/tesu.json)
    public static final DeferredBlock<Block> TESU_CASING = registerBlock("wiring/block_tesu_casing", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> TESU_CELL = registerBlock("wiring/block_tesu_cell", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().lightLevel(s -> 7)));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuControllerBlock> TESU_CONTROLLER = registerBlock("wiring/block_tesu_controller", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuControllerBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(10.0f, 20.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuPortBlock> TESU_INPUT = registerBlock("wiring/block_tesu_input", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuPortBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops(), false));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuPortBlock> TESU_OUTPUT = registerBlock("wiring/block_tesu_output", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuPortBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops(), true));
    static {
        // 0.1.11.166: the TESU top electrode is gone and the cap's middle is casing; an electrode in a world or an inventory
        // turns into casing, so a TESU built before stays formed.
        net.minecraft.resources.ResourceLocation electrode = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wiring/block_tesu_electrode");
        net.minecraft.resources.ResourceLocation casing = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wiring/block_tesu_casing");
        BLOCKS.addAlias(electrode, casing);
        mio_icif_items.ITEMS.addAlias(electrode, casing);
    }

    // 0.1.11.158: the TESU wireless field: the wireless output port (a port slot) and the relay
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuWirelessBlock> TESU_WIRELESS_PORT = registerBlock("wiring/block_tesu_wireless_port", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuWirelessBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    // 0.1.11.167: the relay is a pylon three blocks tall: this base and the column above it (no item, no drop)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuRelayBlock> TESU_RELAY = registerBlock("wiring/block_tesu_relay", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuRelayBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuRelayColumnBlock> TESU_RELAY_COLUMN = registerBlockNoItem("wiring/block_tesu_relay_column", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuRelayColumnBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));

    // 注册 GESU 输出模块(LuV)方块
    // 0.1.11.206: the GESU and TESU wireless induction ports (players, and for the TESU's machines without the wireless upgrade)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_gesu_induction_port> GESU_INDUCTION_PORT = registerBlock("wiring/block_gesu_induction_port", () -> new com.miophas.singularity_iteration.common.block.energycontainer.mio_icif_gesu_induction_port(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.energycontainer.TesuInductionBlock> TESU_INDUCTION_PORT = registerBlock("wiring/block_tesu_induction_port", () -> new com.miophas.singularity_iteration.common.block.energycontainer.TesuInductionBlock(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 12.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<mio_icif_gesu_output_luv> GESU_OUTPUT_LUV = registerBlock("wiring/block_gesu_output_luv", () -> new mio_icif_gesu_output_luv(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 LV 电线方块（低压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_LV = registerBlock("wiring/cable/block_tin_cable", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.LV));

    // 注册 MV 电线方块（中压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_MV = registerBlock("wiring/cable/block_cable_o", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.MV));

    // 注册 HV 电线方块（高压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_HV = registerBlock("wiring/cable/block_gold_cable", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.HV));

    // 注册 EV 电线方块（超高压）
public static final DeferredBlock<mio_icif_block_wire> WIRE_EV = registerBlock("wiring/cable/block_iron_cable", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.EV));

    // 注册 IV 电线方块（超高电压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_IV = registerBlock("wiring/cable/block_glass_cable", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.IV));

// 注册超导电缆方块（无损、无触电伤害，使用 LuV 电压等级）
    public static final DeferredBlock<mio_icif_block_wire> SUPERCONDUCTING_CABLE = registerBlock("wiring/cable/block_superconducting_cable", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.UNLIMITED, true));

    // 注册 LV 绝缘电线方块（低压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_LV = registerBlock("wiring/cable/block_tin_cable_1", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.LV, true));

    // 注册 MV 绝缘电线方块（中压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_MV = registerBlock("wiring/cable/block_cable", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.MV, true));

    // 注册 HV 绝缘电线方块（高压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_HV = registerBlock("wiring/cable/block_gold_cable_1", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.HV, true));

    // 注册 EV 绝缘电线方块（超高压）
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_EV = registerBlock("wiring/cable/block_iron_cable_1", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.EV, true));
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_HV_2 = registerBlock("wiring/cable/block_gold_cable_2", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.HV, 2));
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_EV_2 = registerBlock("wiring/cable/block_iron_cable_2", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.EV, 2));
    public static final DeferredBlock<mio_icif_block_wire> WIRE_ISOLATION_EV_3 = registerBlock("wiring/cable/block_iron_cable_3", () -> new mio_icif_block_wire(Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(SoundType.WOOL).noOcclusion(), CableTier.EV, 3));

    // 注册 LV-MV 变压器方法
public static final DeferredBlock<mio_icif_block_transformer_lTom> TRANSFORMER_LV_MV = registerBlock("wiring/transformer_lv_mv", () -> new mio_icif_block_transformer_lTom(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 MV-HV 变压器方法
public static final DeferredBlock<mio_icif_block_transformer_mToh> TRANSFORMER_MV_HV = registerBlock("wiring/transformer_mv_hv", () -> new mio_icif_block_transformer_mToh(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 HV-EV 变压器方法
public static final DeferredBlock<mio_icif_block_transformer_hToe> TRANSFORMER_HV_EV = registerBlock("wiring/transformer_hv_ev", () -> new mio_icif_block_transformer_hToe(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册 EV-SC 变压器方法
public static final DeferredBlock<mio_icif_block_transformer_eTos> TRANSFORMER_EV_SC = registerBlock("wiring/transformer_ev_sc", () -> new mio_icif_block_transformer_eTos(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_transformer_iv> TRANSFORMER_IV_LUV = registerBlock("wiring/transformer_iv_luv", () -> new mio_icif_block_transformer_iv(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_transformer_luv> TRANSFORMER_LUV_ZPMV = registerBlock("wiring/transformer_luv_zpmv", () -> new mio_icif_block_transformer_luv(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WIRELESS_POWER_TRANSMISSION_NODE = registerBlock("wiring/block_wireless_power_transmission_node", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.WIRELESS_NODE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().lightLevel(state -> state.getValue(com.miophas.singularity_iteration.common.machine.StandardMachineBlock.LIT) ? 13 : 0)));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_detector> WIRE_DETECTOR = registerBlock("wiring/block_eu_detector_cable", () -> new com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_detector(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5f).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion().lightLevel(state -> state.getValue(com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_detector.ACTIVE) ? 13 : 0)));

    // 0.1.10.22 (G5): protective cables
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_breaker> WIRE_BREAKER = registerBlock("wiring/block_eu_breaker_cable", () -> new com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_breaker(Block.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5f).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_fuse> WIRE_FUSE = registerBlock("wiring/block_eu_fuse_cable", () -> new com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_fuse(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5f).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_splitter> WIRE_SPLITTER = registerBlock("wiring/block_eu_splitter_cable", () -> new com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_wire_splitter(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5f).sound(net.minecraft.world.level.block.SoundType.WOOL).noOcclusion()));

    // 注册电压检测器方块
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> CHECKER = registerBlock("checker/block_checker", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.CHECKER, Block.Properties.of().mapColor(MapColor.METAL).strength(0.5f).sound(mio_icif_sounds.getMachineSoundType()).noOcclusion()));

    // 注册磁化机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> MAGNETIZER =
        registerBlock("producer/block_magnetizer", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.MAGNETIZER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册特斯拉线圈方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> TESLA =
        registerBlock("producer/block_tesla", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.TESLA_COIL, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // Energy management terminal (network monitor and remote switchboard)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_energy_terminal> ENERGY_TERMINAL =
        registerBlock("wiring/block_energy_terminal", () -> new com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_energy_terminal(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion()
            .lightLevel(state -> state.getValue(com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_energy_terminal.ACTIVE) ? 7 : 0)));

    // Laser defence towers (energy turrets; spec and entity type resolved lazily)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower> LASER_DEFENSE_TOWER =
        registerBlock("producer/block_laser_defense_tower", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower(Block.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion(),
            com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower.GROUND, () -> mio_icif_block_entities.LASER_DEFENSE_TOWER_ENTITY_TYPE.get()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower> SKY_PATROL_LASER_TOWER =
        registerBlock("producer/block_sky_patrol_laser_tower", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower(Block.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().noOcclusion(),
            com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower.SKY_PATROL, () -> mio_icif_block_entities.SKY_PATROL_LASER_TOWER_ENTITY_TYPE.get()));

    // 注册作物监管机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> MATRON_ELC =
        registerBlock("producer/block_matron_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.CROP_MATRON, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册作物收割机方法
public static final DeferredBlock<mio_icif_block_harvest> HARVEST_ELC =
        registerBlock("producer/block_harvest_elc", () -> new mio_icif_block_harvest(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册传送机方块
    public static final DeferredBlock<mio_icif_block_teleporter_elc> TELEPORTER_ELC =
        registerBlock("producer/block_teleporter_elc", () -> new mio_icif_block_teleporter_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册基础作物架方法
public static final DeferredBlock<mio_icif_crop_stick> CROP_STICK = registerBlock("crop/stick", () -> new mio_icif_crop_stick(Block.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.WOOD).noCollission()));

    // 注册高级作物架方法
public static final DeferredBlock<mio_icif_crop_stick_upgraded> CROP_STICK_UPGRADED = registerBlock("crop/stick_upgraded", () -> new mio_icif_crop_stick_upgraded(Block.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noCollission()));

    // 注册杂草方块
    public static final DeferredBlock<mio_icif_block_weed> WEED_BLOCK = registerBlock("crop/weed", () -> new mio_icif_block_weed());

 // 注册电方块
    public static final DeferredBlock<StandardMachineBlock> FURNACE_ELC = registerBlock("producer/block_furnace_elc", () -> new StandardMachineBlock(ProcessingMachines.ELECTRIC_FURNACE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.371: from its definition

    // 注册打粉机方法
public static final DeferredBlock<StandardMachineBlock> POWDER_ELC = registerBlock("producer/block_powder_elc", () -> new StandardMachineBlock(ProcessingMachines.MACERATOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.371: from its definition
    public static final DeferredBlock<StandardMachineBlock> POWDER_ADVANCED_ELC = registerBlock("producer/block_powder_advanced_elc", () -> new StandardMachineBlock(ProcessingMachines.ADVANCED_MACERATOR, Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 5.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.371: from its definition

    // 注册洗矿机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WASHER_ELC = registerBlock("producer/block_washer_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.ORE_WASHER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册发酵机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> FERMENTER_ELC = registerBlock("producer/block_fermenter_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.FERMENTER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> OIL_REFINERY_ELC = registerBlock("producer/block_oil_refinery_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.OIL_REFINERY, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册酒桶方块
    public static final DeferredBlock<mio_icif_block_barrel> BARREL = registerBlock("producer/block_barrel", () -> new mio_icif_block_barrel(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0f, 3.0f).sound(SoundType.WOOD)));

    // 注册高炉方块
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> BLAST_FURNACE = registerBlock("producer/block_blast_furnace", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.STEAM_BLAST_FURNACE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> BLAST_FURNACE_ELC = registerBlock("producer/block_blast_furnace_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.BLAST_FURNACE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> BLAST_FURNACE_ADVANCED = registerBlock("producer/block_blast_furnace_advanced", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.ADVANCED_BLAST_FURNACE, Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 5.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册蒸汽机方法
public static final DeferredBlock<mio_icif_block_steam_generator> STEAM_GENERATOR = registerBlock("producer/block_steam_generator", () -> new mio_icif_block_steam_generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册蒸汽再加压机方块
    public static final DeferredBlock<mio_icif_block_steam_repressurizer> STEAM_REPRESSURIZER =
        registerBlock("producer/block_steam_repressurizer", () -> new mio_icif_block_steam_repressurizer(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册太阳能蒸馏机方块
    public static final DeferredBlock<mio_icif_block_solar_distiller> SOLAR_DISTILLER =
        registerBlock("producer/block_solar_distiller", () -> new mio_icif_block_solar_distiller(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册冷凝机方法
public static final DeferredBlock<mio_icif_block_condenser> CONDENSER =
        registerBlock("producer/block_condenser", () -> new mio_icif_block_condenser(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册方块切割机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> BLOCK_CUTTER =
        registerBlock("producer/block_block_cutter", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.BLOCK_CUTTER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册车床方块
    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> LATHE =
        registerBlock("producer/block_lathe", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.LATHE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册蒸汽动能发生机方法
public static final DeferredBlock<mio_icif_block_steam_kinetic_generator> STEAM_KINETIC_GENERATOR = registerBlock("producer/block_steam_kinetic_generator", () -> new mio_icif_block_steam_kinetic_generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册热能离心机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> CENTRIFUGE_ELC = registerBlock("producer/block_centrifuge_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.CENTRIFUGE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册提取机方法
public static final DeferredBlock<StandardMachineBlock> EXTRACTOR_ELC = registerBlock("producer/block_extractor_elc", () -> new StandardMachineBlock(ProcessingMachines.EXTRACTOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.371: from its definition

    // 注册压缩机方法
public static final DeferredBlock<StandardMachineBlock> COMPRESSOR_ELC = registerBlock("producer/block_compressor_elc", () -> new StandardMachineBlock(ProcessingMachines.COMPRESSOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.371: from its definition
    public static final DeferredBlock<StandardMachineBlock> COMPRESSOR_ADVANCED_ELC = registerBlock("producer/block_compressor_advanced_elc", () -> new StandardMachineBlock(ProcessingMachines.ADVANCED_COMPRESSOR, Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 5.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.371: from its definition

    // 注册装罐机方法
public static final DeferredBlock<mio_icif_block_canner_elc> CANNER_ELC = registerBlock("producer/block_canner_elc", () -> new mio_icif_block_canner_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册采矿机方法
public static final DeferredBlock<mio_icif_block_miner_elc> MINER_ELC = registerBlock("producer/block_miner_elc", () -> new mio_icif_block_miner_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册高级采矿机方法
public static final DeferredBlock<mio_icif_block_advanced_miner_elc> ADVANCED_MINER_ELC = registerBlock("producer/block_advanced_miner_elc", () -> new mio_icif_block_advanced_miner_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册泵方法
public static final DeferredBlock<mio_icif_block_pump_elc> PUMP_ELC = registerBlock("producer/block_pump_elc", () -> new mio_icif_block_pump_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册电解机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> ELECTROLYZER = registerBlock("producer/block_electrolyzer_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.ELECTROLYZER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册回收机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> RECYCLER_ELC = registerBlock("producer/block_recycler_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.RECYCLER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册水管道方法
public static final DeferredBlock<mio_icif_block_pipe_water> PIPE_WATER = registerBlock("pipe/block_pipe_water", () -> new mio_icif_block_pipe_water(Block.Properties.of()
        .mapColor(MapColor.METAL)
        .strength(0.5f)
        .sound(SoundType.METAL)
        .noOcclusion()
        .isViewBlocking((state, level, pos) -> false)));

    // 注册抽水管道方块（FACING = 正面 = 输出面；FACING.getOpposite() = 背面 = 抽取面，见 mio_icif_pipe_fluid_extract）
public static final DeferredBlock<mio_icif_block_pipe_water_extract> PIPE_WATER_EXTRACT = registerBlock("pipe/block_pipe_water_extract", () -> new mio_icif_block_pipe_water_extract(Block.Properties.of()
        .mapColor(MapColor.METAL)
        .strength(0.5f)
        .sound(SoundType.METAL)
        .noOcclusion()
        .isViewBlocking((state, level, pos) -> false)));

    // 注册物流管道方块 - 输入型（从连接容器提取物品，输出给运输管道）
    public static final DeferredBlock<mio_icif_block_pipe_item> PIPE_ITEM_INPUT = registerBlock("pipe/block_pipe_item_input", () -> new mio_icif_block_pipe_item(Block.Properties.of()
        .mapColor(MapColor.METAL)
        .strength(0.5f)
        .sound(SoundType.METAL)
        .noOcclusion()
        .isViewBlocking((state, level, pos) -> false), mio_icif_pipe_item.PipeMode.INPUT));

    // 注册物流管道方块 - 运输型（在管道之间传递物品，也可输出给容器）
    public static final DeferredBlock<mio_icif_block_pipe_item> PIPE_ITEM_TRANSPORT = registerBlock("pipe/block_pipe_item", () -> new mio_icif_block_pipe_item(Block.Properties.of()
        .mapColor(MapColor.METAL)
        .strength(0.5f)
        .sound(SoundType.METAL)
        .noOcclusion()
        .isViewBlocking((state, level, pos) -> false), mio_icif_pipe_item.PipeMode.TRANSPORT));

    // 注册橡胶树木头（含树脂提取功能）
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.ResinCollectorBlock> RESIN_COLLECTOR =
        registerBlock("producer/block_resin_collector", () -> new com.miophas.singularity_iteration.common.block.producer.ResinCollectorBlock(
            Block.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.COMPOSTER).noOcclusion()));

    public static final DeferredBlock<BlockRubberWood> BLOCK_RUBBER_TREE = registerBlock("block_rub_wood", () -> new BlockRubberWood(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).randomTicks()));

    // 注册被剥皮的橡胶木木头
    public static final DeferredBlock<BlockStrippedRubberWood> BLOCK_STRIPPED_RUBBER_WOOD = registerBlock("stripped_rubber_wood", () -> new BlockStrippedRubberWood(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD)));

    public static final DeferredBlock<LeavesBlock> BLOCK_RUBBER_LEAF = registerBlock("block_rub_leaves", () -> new LeavesBlock(Block.Properties.of().mapColor(MapColor.PLANT).strength(0.2f).sound(SoundType.GRASS).randomTicks().noOcclusion().isViewBlocking((state, level, pos) -> false)));

    // 有胶橡胶木 - 保留注册但不在创造模式标签页中显示
public static final DeferredBlock<mio_icif_have_rub_wood> BLOCK_HAVE_RUB_WOOD = registerBlockNoItem("block_have_rub_wood", () -> new mio_icif_have_rub_wood(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).randomTicks()));

    // 橡胶树生长器
    public static final TreeGrower RUBBER_TREE_GROWER = new TreeGrower(
        "mio_icif:rubber_tree",
        Optional.empty(),
        Optional.of(WorldGeneration.RUBBER_TREE_KEY),
        Optional.empty()
    );

    // 注册橡胶树树苗
public static final DeferredBlock<SaplingBlock> BLOCK_RUBBER_SAPLING = registerBlock("block_rub_sapling", () -> new SaplingBlock(
        RUBBER_TREE_GROWER,
        Block.Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak().sound(SoundType.GRASS)));

    // 注册期货机方法
public static final DeferredBlock<mio_icif_block_future_elc> FUTURE_ELC =
        registerBlock("producer/block_future_elc", () -> new mio_icif_block_future_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 0.1.10.27 (X2): the Trade Terminal (automated trading for its owner)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_trade_terminal> TRADE_TERMINAL =
        registerBlock("producer/block_trade_terminal", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_trade_terminal(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 0.1.10.42: the Basic and the Advanced Trade Box (sell for the owner without energy)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_trade_box> TRADE_BOX =
        registerBlock("producer/block_trade_box", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_trade_box(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 3.0f).sound(net.minecraft.world.level.block.SoundType.WOOD), false));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_trade_box> TRADE_BOX_ADVANCED =
        registerBlock("producer/block_trade_box_advanced", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_trade_box(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(net.minecraft.world.level.block.SoundType.METAL), true));

    // 注册感应加热机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> INDUCTION_ELC =
        registerBlock("producer/block_induction_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.INDUCTION_FURNACE, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册UU物质生成机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> MATTER_ELC =
        registerBlock("producer/block_matter_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.MATTER_GENERATOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_core> LARGE_FABRICATOR_CORE =
        registerBlock("producer/block_large_fabricator_core", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_core(Block.Properties.of().mapColor(MapColor.METAL).strength(10.0f, 20.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_input_iv> LARGE_FABRICATOR_INPUT_IV =
        registerBlock("producer/block_large_fabricator_input_iv", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_input_iv(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_tank> LARGE_FABRICATOR_TANK =
        registerBlock("producer/block_large_fabricator_tank", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_tank(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_scrap> LARGE_FABRICATOR_SCRAP =
        registerBlock("producer/block_large_fabricator_scrap", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_large_fabricator_scrap(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> NEUTRON_POLYMERIZER =
        registerBlock("producer/block_neutron_polymerizer", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.NEUTRON_POLYMERIZER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().lightLevel(state -> state.getValue(com.miophas.singularity_iteration.common.machine.StandardMachineBlock.LIT) ? 13 : 0)));

    // 注册无限发电机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_unlimit_generator> UNLIMIT_GENERATOR =
        registerBlock("generator/block_unlimit_generator", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_unlimit_generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops().lightLevel(state -> 15)));

    // 0.1.10.11: Creative Generator (debug, creative mode only): unbreakable in survival, no drops
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_creative_generator> CREATIVE_GENERATOR =
        registerBlock("generator/block_creative_generator", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_creative_generator(Block.Properties.of().mapColor(MapColor.COLOR_MAGENTA).strength(-1.0f, 3600000.0f).noLootTable().sound(mio_icif_sounds.getMachineSoundType()).lightLevel(state -> state.getValue(com.miophas.singularity_iteration.common.block.generator.mio_icif_block_creative_generator.ACTIVE) ? 15 : 4)));

    // 注册核反应堆发电机方法
public static final DeferredBlock<mio_icif_Block_Nuclear_Reactor_Generator> NUCLEAR_REACTOR_GENERATOR =
        registerBlock("generator/block_nuclear_reactor_generator", () -> new mio_icif_Block_Nuclear_Reactor_Generator(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册核反应仓方块
    // 0.1.10.36: the steam reactor (IC2 Classic) and its chamber
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.reactor.mio_icif_block_steam_reactor> STEAM_REACTOR =
        registerBlock("generator/block_steam_reactor", () -> new com.miophas.singularity_iteration.common.block.reactor.mio_icif_block_steam_reactor(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    /** 0.1.10.36: steam to EU (the semifluid generator block and screen with steam for fuel). */
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine> STEAM_TURBINE =
        registerBlock("generator/block_steam_turbine", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    // 0.1.10.39: the Steam Tunnel (IC2 Classic's large steam turbine): controller, casing, fluid port, power port
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel> STEAM_TUNNEL =
        registerBlock("generator/block_steam_tunnel", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part.Casing> STEAM_TUNNEL_CASING =
        registerBlock("generator/block_steam_tunnel_casing", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part.Casing(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part.Port> STEAM_TUNNEL_FLUID_PORT =
        registerBlock("generator/block_steam_tunnel_fluid_port", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part.Port(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops(), true));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part.Port> STEAM_TUNNEL_POWER_PORT =
        registerBlock("generator/block_steam_tunnel_power_port", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part.Port(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops(), false));
    // 0.1.10.41: Steam Turbine Rotors, up to three inside a Steam Tunnel (+32 / +64 / +80 / +96 / +128 / +160 EU per step)
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor> STEAM_TURBINE_ROTOR_BRONZE =
        registerBlock("generator/block_steam_turbine_rotor_bronze", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor(Block.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor.Tier.BRONZE));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor> STEAM_TURBINE_ROTOR_IRON =
        registerBlock("generator/block_steam_turbine_rotor_iron", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor.Tier.IRON));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor> STEAM_TURBINE_ROTOR_ADVIRON =
        registerBlock("generator/block_steam_turbine_rotor_adviron", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor(Block.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.5f, 7.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor.Tier.ADVIRON));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor> STEAM_TURBINE_ROTOR_TITANIUM =
        registerBlock("generator/block_steam_turbine_rotor_titanium", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(4.0f, 8.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor.Tier.TITANIUM));
    // 0.1.11.89: the fusion reactor (tokamak) blocks; no function yet, the structure is shown in a sample world first
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_controller> FUSION_CONTROLLER =
        registerBlock("fusion/block_fusion_controller", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_controller(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.92: the controller block
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_CENTRAL_SOLENOID =
        registerBlock("fusion/block_fusion_central_solenoid", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_TOROIDAL_COIL =
        registerBlock("fusion/block_fusion_toroidal_coil", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_POLOIDAL_COIL =
        registerBlock("fusion/block_fusion_poloidal_coil", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_VACUUM_VESSEL =
        registerBlock("fusion/block_fusion_vacuum_vessel", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    /** 0.1.11.139: the diagnostic viewport (in place of a blanket module or a vacuum vessel wall). */
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_VIEWPORT =
        registerBlock("fusion/block_fusion_viewport", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Viewport(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(net.minecraft.world.level.block.SoundType.GLASS).requiresCorrectToolForDrops().noOcclusion().isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_BLANKET =
        registerBlock("fusion/block_fusion_blanket", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_DIVERTOR =
        registerBlock("fusion/block_fusion_divertor", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part> FUSION_CRYOSTAT =
        registerBlock("fusion/block_fusion_cryostat", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing> FUSION_NBI_PORT =
        registerBlock("fusion/block_fusion_nbi_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing> FUSION_ECRH_PORT =
        registerBlock("fusion/block_fusion_ecrh_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing> FUSION_FUEL_PORT =
        registerBlock("fusion/block_fusion_fuel_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.ItemPort(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.97: slots and a screen
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing> FUSION_EXHAUST_PORT =
        registerBlock("fusion/block_fusion_exhaust_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing> FUSION_CRYO_PORT =
        registerBlock("fusion/block_fusion_cryo_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.PowerPort> FUSION_POWER_PORT =
        registerBlock("fusion/block_fusion_power_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.PowerPort(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.92: sends EU
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.Facing> FUSION_MITIGATION_PORT =
        registerBlock("fusion/block_fusion_mitigation_port", () -> new com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_part.ItemPort(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));   // 0.1.11.97: slots and a screen
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor> STEAM_TURBINE_ROTOR_IRIDIUM =
        registerBlock("generator/block_steam_turbine_rotor_iridium", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor(Block.Properties.of().mapColor(MapColor.SNOW).strength(5.0f, 10.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor.Tier.IRIDIUM));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor> STEAM_TURBINE_ROTOR_NETHERITE =
        registerBlock("generator/block_steam_turbine_rotor_netherite", () -> new com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor(Block.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(6.0f, 12.0f).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().noOcclusion(), com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor.Tier.NETHERITE));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.reactor.mio_icif_block_steam_reactor_chamber> STEAM_REACTOR_CHAMBER =
        registerBlock("reactor/block_steam_reactor_chamber", () -> new com.miophas.singularity_iteration.common.block.reactor.mio_icif_block_steam_reactor_chamber(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_Reactor_Chamber> REACTOR_CHAMBER =
        registerBlock("reactor/block_reactor_chamber", () -> new com.miophas.singularity_iteration.common.block.reactor.mio_icif_Block_Reactor_Chamber(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体核反应堆压力容器框架方块
    public static final DeferredBlock<mio_icif_Block_reactorvessel> REACTOR_VESSEL =
        registerBlock("reactor/block_reactor_vessel", () -> new mio_icif_Block_reactorvessel(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 1200.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体核反应堆红石端口方块
    public static final DeferredBlock<mio_icif_block_reactor_redstone_port> REACTOR_REDSTONE_PORT =
        registerBlock("reactor/block_reactor_redstone_port", () -> new mio_icif_block_reactor_redstone_port(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 1200.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体核反应堆流体端口方块
    public static final DeferredBlock<mio_icif_Block_Reactor_Fluid_Port> REACTOR_FLUID_PORT =
        registerBlock("reactor/block_reactor_fluid_port", () -> new mio_icif_Block_Reactor_Fluid_Port(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 1200.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体反应堆访问接口方法
public static final DeferredBlock<mio_icif_Block_Reactor_Access_Hatch> REACTOR_ACCESS_HATCH =
        registerBlock("reactor/block_reactor_access_hatch", () -> new mio_icif_Block_Reactor_Access_Hatch(Block.Properties.of().mapColor(MapColor.METAL).strength(4.0f, 1200.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册金属成型机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former> METAL_FORMER =
        registerBlock("producer/block_metal_former", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_metal_former(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));
    public static final DeferredBlock<mio_icif_block_metal_former_advanced> METAL_FORMER_ADVANCED =
        registerBlock("producer/block_metal_former_advanced", () -> new mio_icif_block_metal_former_advanced(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 5.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册反应堆冷却液注入器方法
public static final DeferredBlock<mio_icif_block_redstone_reactor_coolant_injector> REDSTONE_REACTOR_COOLANT_INJECTOR =
        registerBlock("producer/block_redstone_reactor_coolant_injector", () -> new mio_icif_block_redstone_reactor_coolant_injector(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册青金石反应堆冷却液注入器方块
    public static final DeferredBlock<mio_icif_block_lapis_reactor_coolant_injector> LAPIS_REACTOR_COOLANT_INJECTOR =
        registerBlock("producer/block_lapis_reactor_coolant_injector", () -> new mio_icif_block_lapis_reactor_coolant_injector(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册地形转换机方法
public static final DeferredBlock<mio_icif_block_terra_elc> TERRA_ELC =
        registerBlock("producer/block_terra_elc", () -> new mio_icif_block_terra_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册铁栅栏 - 使用木栅栏的连接逻辑和碰撞箱
    public static final DeferredBlock<mio_icif_block_fence_iron> BLOCK_FENCE_IRON =
        registerBlock("block_fence_iron", () -> new mio_icif_block_fence_iron(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));

    // 注册青铜方块
public static final DeferredBlock<mio_icif_block_bronze> BLOCK_BRONZE =
        registerBlock("block_bronze", () -> new mio_icif_block_bronze(Block.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(5.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    // 注册精炼铁块
    public static final DeferredBlock<Block> BLOCK_ADVIRON =
        registerBlock("block_adviron", () -> new Block(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    // 注册防爆玻璃
    public static final DeferredBlock<mio_icif_block_alloy_glass> BLOCK_ALLOY_GLASS =
        registerBlock("build/block_alloy_glass", () -> new mio_icif_block_alloy_glass(Block.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(5.0f, 6000000.0f).sound(SoundType.GLASS).requiresCorrectToolForDrops().noOcclusion()));

    // 注册光辉玻璃板
    public static final DeferredBlock<mio_icif_block_irradiant_glass_pane> BLOCK_IRRADIANT_GLASS_PANE =
        registerBlock("build/block_irradiant_glass_pane", () -> new mio_icif_block_irradiant_glass_pane(Block.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(3.0f, 3.0f).sound(SoundType.GLASS).requiresCorrectToolForDrops().noOcclusion().isValidSpawn((state, world, pos, entity) -> false).isRedstoneConductor((state, world, pos) -> false).isSuffocating((state, world, pos) -> false).isViewBlocking((state, world, pos) -> false)));

    // 注册防爆石
public static final DeferredBlock<mio_icif_block_alloy_door> BLOCK_ALLOY_DOOR =
        registerBlock("build/block_alloy_door", () -> new mio_icif_block_alloy_door(net.minecraft.world.level.block.state.properties.BlockSetType.IRON, Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6000000.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));

    // 注册工业TNT方块
    public static final DeferredBlock<mio_icif_Block_IC_TNT> IC_TNT =
        registerBlock("reactor/block_ic_tnt", () -> new mio_icif_Block_IC_TNT(Block.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.0f).sound(SoundType.GRASS).noOcclusion()));

    // 注册核弹方块
    public static final DeferredBlock<mio_icif_Block_Nuke> NUKE =
        registerBlock("reactor/block_reactor_nuke", () -> new mio_icif_Block_Nuke(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }

    // 注册采矿机配套方法
public static final DeferredBlock<mio_icif_block_mining_pipe> BLOCK_MINING_PIPE = registerBlock("produce/block_mining_pipe", () -> new mio_icif_block_mining_pipe(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final DeferredBlock<Block> BLOCK_MINING_TIP = registerBlock("produce/block_mining_tip", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_mining_tip(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));

    // 注册辐射方块（核爆炸后留下的受污染方块）
    // 辐射等级 1: 轻度辐射
    public static final DeferredBlock<mio_icif_radioactive_block> BLOCK_RADIATING_DIRT = registerBlock("environment/block_radiating_dirt",
        () -> new mio_icif_radioactive_block(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.DIRT).strength(0.5f, 0.5f).sound(SoundType.GRAVEL).randomTicks(), 1));

    // 辐射等级 2: 中度辐射
    public static final DeferredBlock<mio_icif_radioactive_block> BLOCK_RADIATING_STONE = registerBlock("environment/block_radiating_stone",
        () -> new mio_icif_radioactive_block(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.STONE).strength(2.0f, 2.0f).sound(SoundType.STONE).requiresCorrectToolForDrops().randomTicks(), 2));

    // 辐射等级 3: 重度辐射
    public static final DeferredBlock<mio_icif_radioactive_block> BLOCK_RADIATING_DEEPSLATE = registerBlock("environment/block_radiating_deepslate",
        () -> new mio_icif_radioactive_block(Block.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.DEEPSLATE).strength(3.0f, 3.0f).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().randomTicks(), 3));

    // 注册模式扫描机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_scanner_elc> SCANNER_ELC =
        registerBlock("producer/block_scanner_elc", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_scanner_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册分子重组仪方块
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_molecular_transformer> MOLECULAR_TRANSFORMER =
        registerBlock("producer/block_molecular_transformer", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_molecular_transformer(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册模式存储机方块
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_pattern_storage> PATTERN_STORAGE =
        registerBlock("producer/block_pattern_storage", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_pattern_storage(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册复制机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_replicator_elc> REPLICATOR_ELC =
        registerBlock("producer/block_replicator_elc", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_replicator_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册物品流体复合操作
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> ITEM_BUFFER_ELC =
        registerBlock("producer/block_item_buffer_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.ITEM_BUFFER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册电动分拣机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> SORTER_ELC =
        registerBlock("producer/block_sorter_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.SORTER, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册高级物品分配机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_item_distributor_elc> ITEM_DISTRIBUTOR_ELC =
        registerBlock("producer/block_item_distributor_elc", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_item_distributor_elc(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体分配机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> FLUID_DISTRIBUTOR_ELC =
        registerBlock("producer/block_fluid_distributor_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.FLUID_DISTRIBUTOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册高级流体分配机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> WEIGHTED_FLUID_DISTRIBUTOR_ELC =
        registerBlock("producer/block_weighted_fluid_distributor_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.WEIGHTED_FLUID_DISTRIBUTOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册流体流量调节机方法
public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> FLUID_REGULATOR_ELC =
       registerBlock("producer/block_fluid_regulator_elc", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.FLUID_REGULATOR, Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

public static final DeferredBlock<com.miophas.singularity_iteration.common.machine.StandardMachineBlock> BATCH_CRAFTER =
        registerBlock("producer/block_batch_crafter", () -> new com.miophas.singularity_iteration.common.machine.StandardMachineBlock(com.miophas.singularity_iteration.common.machine.StandardMachines.BATCH_CRAFTER, Block.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

public static final DeferredBlock<com.miophas.singularity_iteration.common.block.producer.mio_icif_block_chunk_loader> CHUNK_LOADER =
        registerBlock("producer/block_chunk_loader", () -> new com.miophas.singularity_iteration.common.block.producer.mio_icif_block_chunk_loader(Block.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 10.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册脚手架方块（对齐 IC2：悬空强度 + 右键加固）
    // 强度 = 从有垂直支撑（地面/固体方块）的脚手架出发，水平悬空的最大格数。
    // 构造参数：(properties, 基础强度, 加固后强度(-1=不可加固), 是否用木棍加固)
// 木脚手架 - 悬空 2 格；+2 木棍 → 加固木脚手架（悬空 5 格）
public static final DeferredBlock<mio_icif_block_scaffold> SCAFFOLD_WOOD =
        registerBlock("build/block_scaffold_wood", () -> new mio_icif_block_scaffold(Block.Properties.of().mapColor(MapColor.WOOD).strength(0.5f).sound(SoundType.WOOD).noOcclusion().randomTicks(), 2, 5, true));

    // 铁脚手架 - 悬空 5 格；+1 铁栅栏 → 加固铁脚手架（悬空 12 格）
public static final DeferredBlock<mio_icif_block_scaffold> SCAFFOLD_IRON =
        registerBlock("build/block_scaffold_iron", () -> new mio_icif_block_scaffold(Block.Properties.of().mapColor(MapColor.METAL).strength(0.8f, 6.0f).sound(SoundType.METAL).noOcclusion().randomTicks().requiresCorrectToolForDrops(), 5, 12, false));

    // 钢脚手架 - 悬空 8 格（项目附加高阶档，不可加固）
public static final DeferredBlock<mio_icif_block_scaffold> SCAFFOLD_STEEL =
        registerBlock("build/block_scaffold_steel", () -> new mio_icif_block_scaffold(Block.Properties.of().mapColor(MapColor.METAL).strength(1.0f, 8.0f).sound(SoundType.METAL).noOcclusion().randomTicks().requiresCorrectToolForDrops(), 8));

    // 碳纤维脚手架 - 悬空 12 格（项目附加最高档，不可加固）
public static final DeferredBlock<mio_icif_block_scaffold> SCAFFOLD_CARBON =
        registerBlock("build/block_scaffold_carbon", () -> new mio_icif_block_scaffold(Block.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.0f, 8.0f).sound(SoundType.METAL).noOcclusion().randomTicks().requiresCorrectToolForDrops(), 12));

    // 注册建筑泡沫方块（对齐 IC2 的 CF 泡沫）
    // 普通泡沫 - 按 IC2 公式在光照下逐步硬化（随机刻），无光时极慢
    // IC2原版特性：未硬化前没有碰撞箱、实体可穿过、破坏不掉落
    public static final DeferredBlock<mio_icif_block_foam> CONSTRUCTION_FOAM =
        registerBlock("build/block_construction_foam", () -> new mio_icif_block_foam(Block.Properties.of().strength(0.01f, 10.0f).noOcclusion().randomTicks().mapColor(MapColor.SAND).sound(SoundType.WOOL), false));

    // 注册 CF 墙（IC2：普通建筑泡沫硬化后的产物）
    public static final DeferredBlock<Block> CONSTRUCTION_FOAM_WALL =
        registerBlock("build/block_cf_wall", () -> new Block(Block.Properties.of().mapColor(MapColor.SAND).strength(1.0f, 10.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    // 注册防爆石方块（IC2 的强化石 / Reinforced Stone）
// 强化泡沫硬化后的产物，防爆（爆炸抗性极高）
    public static final DeferredBlock<Block> CONSTRUCTION_WALL =
        registerBlock("build/block_construction_wall", () -> new Block(Block.Properties.of().mapColor(MapColor.STONE).strength(3.0f, 1200.0f).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    // 注册储物箱方块（IC2风格Storage Box）
// 木质储物箱：27组，可用斧头采集
    public static final DeferredBlock<mio_icif_storage_box> STORAGE_BOX_WOOD =
        registerBlock("build/block_wood_storage", () -> new mio_icif_storage_box(Block.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD), 27, true));
    // 青铜储物箱：45组，需扳手采集
    public static final DeferredBlock<mio_icif_storage_box> STORAGE_BOX_BRONZE =
        registerBlock("build/block_bronze_storage", () -> new mio_icif_storage_box(Block.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(5.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops(), 45, false) {
            @Override
            public String getStorageType() { return "bronze"; }
        });
    // 铁质储物箱：45组，需扳手采集
    public static final DeferredBlock<mio_icif_storage_box> STORAGE_BOX_IRON =
        registerBlock("build/block_iron_storage", () -> new mio_icif_storage_box(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops(), 45, false) {
            @Override
            public String getStorageType() { return "iron"; }
        });
    // 钢制储物箱：63组，需扳手采集
    public static final DeferredBlock<mio_icif_storage_box> STORAGE_BOX_ADVIRON =
        registerBlock("build/block_adviron_storage", () -> new mio_icif_storage_box(Block.Properties.of().mapColor(MapColor.METAL).strength(7.0f, 8.0f).sound(SoundType.METAL).requiresCorrectToolForDrops(), 63, false) {
            @Override
            public String getStorageType() { return "adviron"; }
        });
    // 铱制存储箱：126组，需扳手采集 2列4行（可滚动）
    public static final DeferredBlock<mio_icif_storage_box> STORAGE_BOX_IRIDIUM =
        registerBlock("build/block_iridium_storage", () -> new mio_icif_storage_box(Block.Properties.of().mapColor(MapColor.DIAMOND).strength(10.0f, 1200.0f).sound(SoundType.METAL).requiresCorrectToolForDrops(), 126, false) {
            @Override
            public String getStorageType() { return "iridium"; }
        });
    // 钛制储物箱：84组（对齐METS），需扳手采集 2列4行（可滚动）
    public static final DeferredBlock<mio_icif_storage_box> STORAGE_BOX_TITANIUM =
        registerBlock("build/block_titanium_storage", () -> new mio_icif_storage_box(Block.Properties.of().mapColor(MapColor.METAL).strength(8.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops(), 84, false) {
            @Override
            public String getStorageType() { return "titanium"; }
        });
    // 青铜储罐：16000 mB (16桶)
    public static final DeferredBlock<mio_icif_bronze_tank> BRONZE_TANK =
        registerBlock("build/block_bronze_tank", () -> new mio_icif_bronze_tank(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    // 铁储罐：32000 mB (32桶)
    public static final DeferredBlock<mio_icif_iron_tank> IRON_TANK =
        registerBlock("build/block_iron_tank", () -> new mio_icif_iron_tank(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 8.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    // 钛储罐：64000 mB (64桶)
    public static final DeferredBlock<mio_icif_titanium_tank> TITANIUM_TANK =
        registerBlock("build/block_titanium_tank", () -> new mio_icif_titanium_tank(Block.Properties.of().mapColor(MapColor.METAL).strength(8.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    // 精炼铁(adviron)储罐：128000 mB (128桶)
    public static final DeferredBlock<mio_icif_adviron_tank> ADVIRON_TANK =
        registerBlock("build/block_adviron_tank", () -> new mio_icif_adviron_tank(Block.Properties.of().mapColor(MapColor.METAL).strength(8.0f, 10.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    // 铱储罐：1024000 mB (1024桶)
    public static final DeferredBlock<mio_icif_iridium_tank> IRIDIUM_TANK =
        registerBlock("build/block_iridium_tank", () -> new mio_icif_iridium_tank(Block.Properties.of().mapColor(MapColor.METAL).strength(10.0f, 20.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    // 注册工业工作台方块
public static final DeferredBlock<mio_icif_block_industrial_workbench> INDUSTRIAL_WORKBENCH =
        registerBlock("producer/block_industrial_workbench", () -> new mio_icif_block_industrial_workbench(Block.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 3.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    // 注册能源转换器方块
    public static final DeferredBlock<mio_icif_block_energy_converter> ENERGY_CONVERTER =
        registerBlock("energy_converter/energy_converter", () -> new mio_icif_block_energy_converter(
            Block.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.0f, 3.0f)
                .sound(mio_icif_sounds.getMachineSoundType())
                .requiresCorrectToolForDrops()
        ));

    // 注册电力光源方块（不在创造标签页中显示，仅由电力光源产生器放置）
    public static final DeferredBlock<mio_icif_block_electric_light> ELECTRIC_LIGHT =
        registerBlockNoItem("block_electric_light", () -> new mio_icif_block_electric_light());

    // ========== 橡胶木系列方块 ==========
    // 橡胶木木板
    public static final DeferredBlock<mio_icif_block_rubber_planks> RUBBER_PLANKS =
        registerBlock("build/rubber_planks", () -> new mio_icif_block_rubber_planks());

    // 橡胶木楼梯
    public static final DeferredBlock<mio_icif_block_rubber_stairs> RUBBER_STAIRS =
        registerBlock("build/rubber_stairs", () -> new mio_icif_block_rubber_stairs(RUBBER_PLANKS.get().defaultBlockState()));

    // 橡胶木台阶
    public static final DeferredBlock<mio_icif_block_rubber_slab> RUBBER_SLAB =
        registerBlock("build/rubber_slab", () -> new mio_icif_block_rubber_slab());

    // 橡胶木栅栏
    public static final DeferredBlock<mio_icif_block_rubber_fence> RUBBER_FENCE =
        registerBlock("build/rubber_fence", () -> new mio_icif_block_rubber_fence());

    // 橡胶木栅栏门
    public static final DeferredBlock<mio_icif_block_rubber_fence_gate> RUBBER_FENCE_GATE =
        registerBlock("build/rubber_fence_gate", () -> new mio_icif_block_rubber_fence_gate());

    // 橡胶木门
    public static final DeferredBlock<mio_icif_block_rubber_door> RUBBER_DOOR =
        registerBlock("build/rubber_door", () -> new mio_icif_block_rubber_door());

    // 橡胶木活板门
    public static final DeferredBlock<mio_icif_block_rubber_trapdoor> RUBBER_TRAPDOOR =
        registerBlock("build/rubber_trapdoor", () -> new mio_icif_block_rubber_trapdoor());

    // 橡胶木压力板
    public static final DeferredBlock<mio_icif_block_rubber_pressure_plate> RUBBER_PRESSURE_PLATE =
        registerBlock("build/rubber_pressure_plate", () -> new mio_icif_block_rubber_pressure_plate());

    // 橡胶木按钮
    public static final DeferredBlock<mio_icif_block_rubber_button> RUBBER_BUTTON =
        registerBlock("build/rubber_button", () -> new mio_icif_block_rubber_button());

    // 橡胶木告示牌
    public static final DeferredBlock<mio_icif_block_rubber_sign> RUBBER_SIGN =
        registerBlock("build/rubber_sign", () -> new mio_icif_block_rubber_sign());

    // 橡胶木墙告示牌
    public static final DeferredBlock<mio_icif_block_rubber_wall_sign> RUBBER_WALL_SIGN =
        registerBlockNoItem("build/rubber_wall_sign", () -> new mio_icif_block_rubber_wall_sign());

    // 橡胶木悬挂告示牌
    public static final DeferredBlock<mio_icif_block_rubber_hanging_sign> RUBBER_HANGING_SIGN =
        registerBlock("build/rubber_hanging_sign", () -> new mio_icif_block_rubber_hanging_sign());

    // 橡胶木墙悬挂告示牌
    public static final DeferredBlock<mio_icif_block_rubber_wall_hanging_sign> RUBBER_WALL_HANGING_SIGN =
        registerBlockNoItem("build/rubber_wall_hanging_sign", () -> new mio_icif_block_rubber_wall_hanging_sign());

    // ========== 富集作物 ==========
    public static final DeferredBlock<IronRichCrop> CROP_IRON_RICH = registerBlock("crop/iron_rich_crop", () -> new IronRichCrop(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));
    public static final DeferredBlock<CopperRichCrop> CROP_COPPER_RICH = registerBlock("crop/copper_rich_crop", () -> new CopperRichCrop(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));
    public static final DeferredBlock<TinRichCrop> CROP_TIN_RICH = registerBlock("crop/tin_rich_crop", () -> new TinRichCrop(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));
    public static final DeferredBlock<TitaniumRichCrop> CROP_TITANIUM_RICH = registerBlock("crop/titanium_rich_crop", () -> new TitaniumRichCrop(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));
    public static final DeferredBlock<LeadRichCrop> CROP_LEAD_RICH = registerBlock("crop/lead_rich_crop", () -> new LeadRichCrop(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));
    public static final DeferredBlock<UraniumRichCrop> CROP_URANIUM_RICH = registerBlock("crop/uranium_rich_crop", () -> new UraniumRichCrop(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.WHEAT)));

    // ========== 石油钻机系列方块 ==========
    public static final DeferredBlock<mio_icif_block_oil_rig_core> OIL_RIG_CORE =
        registerBlock("oilrig/block_oil_rig_core", () -> new mio_icif_block_oil_rig_core(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_oil_rig_base> OIL_RIG_BASE =
        registerBlock("oilrig/block_oil_rig_base", () -> new mio_icif_block_oil_rig_base(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_oil_rig_input> OIL_RIG_INPUT =
        registerBlock("oilrig/block_oil_rig_input", () -> new mio_icif_block_oil_rig_input(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_oil_rig_output> OIL_RIG_OUTPUT =
        registerBlock("oilrig/block_oil_rig_output", () -> new mio_icif_block_oil_rig_output(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_oil_rig_panel> OIL_RIG_PANEL =
        registerBlock("oilrig/block_oil_rig_panel", () -> new mio_icif_block_oil_rig_panel(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_titanium_drill_frame> TITANIUM_DRILL_FRAME =
        registerBlock("build/block_scaffold_titanium", () -> new mio_icif_block_titanium_drill_frame(Block.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).sound(SoundType.METAL).noOcclusion().randomTicks().requiresCorrectToolForDrops()));

    public static final DeferredBlock<mio_icif_block_dimension_oil_rig_core> DIMENSION_OIL_RIG_CORE =
        registerBlock("oilrig/block_dimension_oil_rig_core", () -> new mio_icif_block_dimension_oil_rig_core(Block.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(8.0f, 1200.0f).sound(mio_icif_sounds.getMachineSoundType()).requiresCorrectToolForDrops()));

}
