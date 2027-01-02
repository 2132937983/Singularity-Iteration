package com.miophas.singularity_iteration.common;

import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;

import com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactors;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.registry.mio_icif_capacities;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.menu.tool.mio_icif_tool_menus;

import com.miophas.singularity_iteration.common.effect.mio_icif_effects;
import com.miophas.singularity_iteration.core.runtime.energy.grid.GridEventHandler;
import com.miophas.singularity_iteration.common.network.mio_icif_Network;
import com.miophas.singularity_iteration.common.particle.mio_icif_Particles;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_IngredientTypes;
import com.miophas.singularity_iteration.common.world.feature.mio_icif_foliage_placers;
import com.miophas.singularity_iteration.common.world.feature.mio_icif_tree_decorators;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_electric_hoe;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_iridium_driller;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import com.miophas.singularity_iteration.common.item.lathe.mio_icif_lathe_items;
import com.miophas.singularity_iteration.common.item.mio_icif_creativeTabs;
import com.miophas.singularity_iteration.common.entity.mio_icif_entities;
import com.miophas.singularity_iteration.common.entity.villager.mio_icif_villagers;

import org.slf4j.Logger;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import com.mojang.logging.LogUtils;

import com.miophas.singularity_iteration.common.lattice.LatticeSubjects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import com.miophas.singularity_iteration.common.advancement.CleanEnergy;
import com.miophas.singularity_iteration.common.armory.ArmoryRegistry;
import com.miophas.singularity_iteration.common.bastion.block.BastionRegistry;
import com.miophas.singularity_iteration.common.bootstrap.CommonCoreBootstrap;
import com.miophas.singularity_iteration.common.builder.BuilderRegistry;
import com.miophas.singularity_iteration.common.command.BondsCommand;
import com.miophas.singularity_iteration.common.command.BountyCommand;
import com.miophas.singularity_iteration.common.command.ChunkLoaderCommand;
import com.miophas.singularity_iteration.common.command.GridCommand;
import com.miophas.singularity_iteration.common.command.MarketAuditCommand;
import com.miophas.singularity_iteration.common.command.MarketToolsCommand;
import com.miophas.singularity_iteration.common.command.PerfCommand;
import com.miophas.singularity_iteration.common.command.WingmanCommand;
import com.miophas.singularity_iteration.common.command.ReactorAuditCommand;
import com.miophas.singularity_iteration.common.command.ScannerPriceCommand;
import com.miophas.singularity_iteration.common.command.ToggleCommand;
import com.miophas.singularity_iteration.common.command.WealthCommand;
import com.miophas.singularity_iteration.common.compat.slashblade.SiSlashBlade;
import com.miophas.singularity_iteration.common.energy.ChunkLoaderPolicy;
import com.miophas.singularity_iteration.common.energy.GridRulesPacket;
import com.miophas.singularity_iteration.common.energy.OwnedChunkTickets;
import com.miophas.singularity_iteration.common.entity.dynamite.mio_icif_dynamite_item;
import com.miophas.singularity_iteration.common.entity.dynamite.mio_icif_sticky_dynamite_item;
import com.miophas.singularity_iteration.common.event.CropRegistryEvent;
import com.miophas.singularity_iteration.common.integration.EnderIOFarmIntegration;
import com.miophas.singularity_iteration.common.integration.ae2.Ae2Plugin;
import com.miophas.singularity_iteration.common.item.LargeStacks;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cell;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_scrapbox;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_thorium_scrapbox;
import com.miophas.singularity_iteration.common.item.tools.CropAnalyzerItem;
import com.miophas.singularity_iteration.common.item.tools.OreScannerItem;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_steel_shield;
import com.miophas.singularity_iteration.common.logistics.LogisticsRegistry;
import com.miophas.singularity_iteration.common.processing.PipeRecoveryCommand;
import com.miophas.singularity_iteration.common.processing.UuPricing;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.core.runtime.crop.CropGrowthMath;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.facility.EnergyFacilities;
import com.miophas.singularity_iteration.core.runtime.multiblock.SiteWatch;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.processing.AutomationPacing;
import com.miophas.singularity_iteration.core.runtime.processing.MachineSleep;
import java.lang.reflect.Method;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * <p><b>EN:</b> Mod entry point of Singularity Iteration ({@code mio_icif}; must match
 * {@code META-INF/neoforge.mods.toml}). The constructor registers all registries on the mod event
 * bus: blocks, items, block entities, menus, sounds, data components, armory, builder and logistics.
 * It also registers the network payloads, the capabilities and the core services. Client-only
 * setup is in {@code Singularity_Iteration_Client}.
 * <p><b>ZH:</b> 奇点迭代的模组入口（{@code mio_icif}，必须与 {@code META-INF/neoforge.mods.toml} 一致）。构造函数在模组事件总线上注册所有注册表
 * （方块、物品、方块实体、菜单、音效、数据组件、军械库、建造机、物流）、网络数据包、能力与核心服务。仅客户端的初始化位于 {@code Singularity_Iteration_Client}。
 * <p><b>JA:</b> 奇点迭代の MOD 入口（{@code mio_icif}。{@code META-INF/neoforge.mods.toml} と一致させる）。コンストラクタは MOD イベントバス上で、
 * すべてのレジストリ（ブロック、アイテム、ブロックエンティティ、メニュー、音、データコンポーネント、武装庫、ビルダー、物流）、
 * ネットワークのペイロード、ケイパビリティ、コアサービスを登録する。クライアント専用の初期化は {@code Singularity_Iteration_Client} にある。
 */
@Mod(Singularity_Iteration.MOD_ID)
@SuppressWarnings("null")
public class Singularity_Iteration {
    // Define mod id in a common place for everything to reference
    public static final String MOD_ID = "mio_icif";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public Singularity_Iteration(IEventBus modEventBus, ModContainer modContainer) {
        CommonCoreBootstrap.install(modEventBus);
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        NeoForge.EVENT_BUS.register(this);

        // Register items
        mio_icif_items.register(modEventBus);

        // Register lathe items
        mio_icif_lathe_items.register(modEventBus);

        // Register resources
        mio_icif_resources.register(modEventBus);
        
        // Register tools
        mio_icif_items_tools.register(modEventBus);

        // Register trinkets (Curios API integration) - only if Curios is loaded
        // Use reflection to avoid loading CuriosIntegration class when Curios is not installed
        if (ModList.get().isLoaded("curios")) {
            try {
                Class<?> curiosIntegrationClass = Class.forName("com.miophas.singularity_iteration.common.integration.CuriosIntegration");
                Method registerMethod = curiosIntegrationClass.getMethod("register", IEventBus.class);
                registerMethod.invoke(null, modEventBus);
            } catch (Exception e) {
                LOGGER.error("Failed to register Curios integration", e);
            }
        }

        // Register normal items
        mio_icif_normal.register(modEventBus);

        // Register cells
        mio_icif_cells.register(modEventBus);

        // Register armors
        mio_icif_items_armors.register(modEventBus);

        // Register reactor items
        mio_icif_reactors.register(modEventBus);

        // Register blocks
        mio_icif_blocks.register(modEventBus);
        // Armory (武装庫) system: block, items, entity, menus, data components
        ArmoryRegistry.register(modEventBus);
        CleanEnergy.init(modEventBus);   // 0.1.11.80: clean energy total
        // 0.1.8.0: Blueprint Builder (drone hangar) and Armory Material Interface
        BuilderRegistry.register(modEventBus);
        // 0.1.8.0: Ejector Pipe
        LogisticsRegistry.register(modEventBus);
        SuitRegistry.register(modEventBus);
        BastionRegistry.register(modEventBus);   // 0.1.11.470: what a base is built of
        


        // Register sounds
        mio_icif_sounds.register(modEventBus);
        
        // Register block entities
        mio_icif_block_entities.register(modEventBus);

        // Register menus
        mio_icif_menus.register(modEventBus);

        // Register tool menus (for tools like OD scanner)
        mio_icif_tool_menus.register(modEventBus);

        // Register GUI screens


        // Register creative tabs
        mio_icif_creativeTabs.register(modEventBus);

        // Register custom data components (e.g. BatteryEnergy for stackable crystals)
        mio_icif_data_components.DATA_COMPONENTS.register(modEventBus);

        // Register our mod's ConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Singularity_Iteration_Config.SPEC);
        modEventBus.addListener(this::onConfigReload);
        
        // Register the gatherData method on the mod event bus

        // Register energy capabilities on the mod event bus
        mio_icif_capacities.register(modEventBus);

        // Register recipes
        mio_icif_ModRecipes.register(modEventBus);

        // Register custom ingredient types
        mio_icif_IngredientTypes.register(modEventBus);

        // EN: 0.1.8.2: Ender IO Farming Station plants and harvests crop sticks (reflection; only with Ender IO).
        // ZH: 0.1.8.2：Ender IO 农场站可种植与收获作物架（反射；仅在 Ender IO 存在时）。
        // JA: 0.1.8.2：Ender IO の Farming Station が作物棒に植え、収穫する（リフレクション。Ender IO があるときだけ）。
        if (ModList.get().isLoaded("enderio")) {
            EnderIOFarmIntegration.register(modEventBus);
        }

        // 0.1.11.233: SlashBlade collab blades (resources, Armory charging, charge glow); only with SlashBlade: Resharped
        SiSlashBlade.init(modEventBus);

        // Register tree decorators
        mio_icif_tree_decorators.register(modEventBus);

        // Register foliage placers
        mio_icif_foliage_placers.register(modEventBus);

        // Register fluids
        mio_icif_fluids.register(modEventBus);

        // Register entities
        mio_icif_entities.register(modEventBus);

        // Register network packets
        mio_icif_Network.init(modEventBus);

        // Register villagers
        mio_icif_villagers.register(modEventBus);

        // Register particles
        mio_icif_Particles.register(modEventBus);

        // Register effects
        mio_icif_effects.register(modEventBus);

        // Register the crop registry event handler.

        modEventBus.register(CropRegistryEvent.class);

        // Transitional compatibility remains for endpoints not independently implemented.
        // Removing this call is blocked until their side/packet/ABI adapters exist.
        GridEventHandler.init();
        IndependentSiEnergy.install();
        EnergyFacilities.install();   // 0.1.11.473
        SiteWatch.install();
        UuPricing.install();
        OwnedChunkTickets.install(modEventBus);
        ChunkLoaderPolicy.install();   // 0.1.10.11

        // 初始化 AE2 兼容层
        Ae2Plugin.init(modEventBus);

        // 注册告示牌方块到 BlockEntityType
        modEventBus.addListener(this::onBlockEntityTypeAddBlocks);
    }

    private static void syncVoltageOverloadConfig() {
        IndependentEnergyMode
            .setVoltageOverload(Singularity_Iteration_Config.ENERGY_NET_ENABLE_VOLTAGE_OVERLOAD.get());
        IndependentEnergyMode
            .setLineLossModel(Singularity_Iteration_Config.ENERGY_NET_LINE_LOSS.get());
        IndependentEnergyMode
            .setDispatchMode(Singularity_Iteration_Config.ENERGY_NET_DISPATCH_MODE.get());   // 0.1.10.22
        IndependentEnergyMode
            .setLargeNetworkClearing(Singularity_Iteration_Config.ENERGY_NET_CLEARING.get());   // 0.1.11.472
        IndependentEnergyMode
            .setNaturalPriorities(Singularity_Iteration_Config.ENERGY_NET_NATURAL_PRIORITIES.get());   // 0.1.11.475
        AutomationPacing
            .setEnabled(Singularity_Iteration_Config.AUTOMATION_PACING.get());   // 0.1.10.7
        MachineSleep
            .setEnabled(Singularity_Iteration_Config.MACHINE_SLEEP.get());       // 0.1.10.8
        CropGrowthMath
            .setStrictIc2Rules(Singularity_Iteration_Config.CROPS_STRICT_IC2.get());   // 0.1.10.38
        ChunkLoaderPolicy.configure(   // 0.1.10.11
            Singularity_Iteration_Config.CHUNK_LOADERS_ENABLED.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_MAX_PER_LOADER.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_MAX_PER_PLAYER.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_MAX_LOADERS_PER_PLAYER.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_OFFLINE_MINUTES.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_EU_PER_CHUNK.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_RANDOM_TICKS.get(),
            Singularity_Iteration_Config.CHUNK_LOADERS_OWNER_ONLY_EDIT.get());
        ChunkLoaderPolicy.setGraceMinutes(Singularity_Iteration_Config.CHUNK_LOADERS_GRACE_MINUTES.get());   // 0.1.11.37
    }

    private void onConfigReload(ModConfigEvent event) {
        if(event.getConfig().getSpec()!=Singularity_Iteration_Config.SPEC
                ||event instanceof ModConfigEvent.Unloading)return;
        syncVoltageOverloadConfig();
        // 0.1.11.279: the cable tooltip of each client names the server's line loss model
        if (event instanceof ModConfigEvent.Reloading) {
            GridRulesPacket.broadcast();
            UuPricing.configChanged();
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // 0.1.10.16: the coin's large stacks come from optional mixins; report it if they did not apply
        LargeStacks.selfCheck();
        LatticeSubjects.register();   // 0.1.11.482: which blocks the lattice view can read
        NeoForge.EVENT_BUS.addListener(mio_icif_iridium_driller::onGetEnchantmentLevel);
        NeoForge.EVENT_BUS.addListener(mio_icif_steel_shield::onShieldBlock);   // 0.1.11.197 (T4)
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) ->
            CropAnalyzerItem.flushAllBackground());   // 0.1.11.198 (T5, U-17)
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) ->
            OreScannerItem.clearKinds());   // 0.1.11.199 (T5b): ore kinds follow tag reloads
        // 电动锄：自带时运 3（收获作物掉落受时运加成）
        NeoForge.EVENT_BUS.addListener(mio_icif_electric_hoe::onGetEnchantmentLevel);

        // 0.1.11.3: the vanilla dispenser and fire tables are plain maps; common setup runs mods in parallel, so they are
        // written on the main thread (another mod writing them at the same time could drop entries or throw)
        event.enqueueWork(() -> {
            // Register the dispenser behavior for scrap boxes.
            mio_icif_scrapbox.registerDispenserBehavior();
            mio_icif_thorium_scrapbox.registerDispenserBehavior();

            // Register the dispenser behavior for dynamite and sticky dynamite.
            mio_icif_dynamite_item.registerDispenserBehavior();
            mio_icif_sticky_dynamite_item.registerDispenserBehavior();

            // 注册流体单元的发射器行为
            mio_icif_cell.registerDispenserBehaviors();

            // 注册橡胶木系列方块的燃烧属性
            registerRubberWoodFlammability();
        });
    }

    private void registerRubberWoodFlammability() {
        FireBlock fireBlock = (FireBlock) Blocks.FIRE;

        // 原木系列 - 与橡木原木相同的燃烧属性 (encouragement: 5, flammability: 5)
        fireBlock.setFlammable(mio_icif_blocks.BLOCK_RUBBER_TREE.get(), 5, 5);
        fireBlock.setFlammable(mio_icif_blocks.BLOCK_STRIPPED_RUBBER_WOOD.get(), 5, 5);
        // 有胶橡胶木 - 与普通橡胶木相同的燃烧属性
        fireBlock.setFlammable(mio_icif_blocks.BLOCK_HAVE_RUB_WOOD.get(), 5, 5);

        // 树叶 - 与橡木树叶相同的燃烧属性 (encouragement: 30, flammability: 60)
        fireBlock.setFlammable(mio_icif_blocks.BLOCK_RUBBER_LEAF.get(), 30, 60);

        // 木板系列 - 与橡木相同的燃烧属性 (encouragement: 5, flammability: 20)
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_PLANKS.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_STAIRS.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_SLAB.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_FENCE.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_FENCE_GATE.get(), 5, 20);

        // 门、活板门、压力板、按钮 - 相同的燃烧属性
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_DOOR.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_TRAPDOOR.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_PRESSURE_PLATE.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_BUTTON.get(), 5, 20);

        // 告示牌 - 相同的燃烧属性
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_SIGN.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_WALL_SIGN.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_HANGING_SIGN.get(), 5, 20);
        fireBlock.setFlammable(mio_icif_blocks.RUBBER_WALL_HANGING_SIGN.get(), 5, 20);

        LOGGER.info("Registered rubber wood flammability");
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("Server starting for Singularity Iteration");

        // Authoritative UU initialization belongs to UuPricing after recipes are ready.
        // The quarantined predecessor graph is no longer initialized as an alternate authority.
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        ToggleCommand.register(event.getDispatcher());
        PipeRecoveryCommand.register(event.getDispatcher());
        PerfCommand.register(event.getDispatcher());   // 0.1.10.7
        GridCommand.register(event.getDispatcher());   // 0.1.11.30
        ChunkLoaderCommand.register(event.getDispatcher());   // 0.1.10.11
        ReactorAuditCommand.register(event.getDispatcher());  // 0.1.10.12
        MarketAuditCommand.register(event.getDispatcher());   // 0.1.10.21
        MarketToolsCommand.register(event.getDispatcher());   // 0.1.10.25
        WealthCommand.register(event.getDispatcher());   // 0.1.10.42
        BondsCommand.register(event.getDispatcher());   // 0.1.10.43
        BountyCommand.register(event.getDispatcher());   // 0.1.10.26
        ScannerPriceCommand.register(event.getDispatcher());   // 0.1.10.36
        WingmanCommand.register(event.getDispatcher());   // 0.1.11.445
    }

    private void onBlockEntityTypeAddBlocks(BlockEntityTypeAddBlocksEvent event) {
        // 将橡胶木告示牌方块注册到 SIGN BlockEntityType
        event.modify(BlockEntityType.SIGN, 
            mio_icif_blocks.RUBBER_SIGN.get(),
            mio_icif_blocks.RUBBER_WALL_SIGN.get()
        );
        
        // 将橡胶木悬挂告示牌方块注册到 HANGING_SIGN BlockEntityType
        event.modify(BlockEntityType.HANGING_SIGN,
            mio_icif_blocks.RUBBER_HANGING_SIGN.get(),
            mio_icif_blocks.RUBBER_WALL_HANGING_SIGN.get()
        );
        
        LOGGER.info("Registered rubber wood sign blocks to BlockEntityType");
    }

}