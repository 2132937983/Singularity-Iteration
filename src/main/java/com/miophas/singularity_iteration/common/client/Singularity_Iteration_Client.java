package com.miophas.singularity_iteration.common.client;

import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.menu.tool.DiagnosisPacket;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsoleSyncPacket;
import com.miophas.singularity_iteration.common.energy.GridRulesPacket;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import com.miophas.singularity_iteration.common.client.item.DynamicCellColorProvider;
import com.miophas.singularity_iteration.common.client.item.DynamicCellFluidProperty;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.client.item.BatteryEnergyProperty;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.client.item.NanoSaberActiveProperty;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import com.miophas.singularity_iteration.common.client.render.mio_icif_EnergyBulletRenderer;
import com.miophas.singularity_iteration.common.client.render.mio_icif_IC_TNT_Renderer;
import com.miophas.singularity_iteration.common.client.render.mio_icif_LaserBullet;
import com.miophas.singularity_iteration.common.client.render.mio_icif_PlasmaBullet;
import com.miophas.singularity_iteration.common.client.render.mio_icif_Nuke_Renderer;
import com.miophas.singularity_iteration.common.client.render.mio_icif_RotorRender;
import com.miophas.singularity_iteration.common.client.render.mio_icif_WaterRotorRender;
import com.miophas.singularity_iteration.common.client.render.mio_icif_dynamite_renderer;
import com.miophas.singularity_iteration.common.client.render.mio_icif_sticky_dynamite_renderer;
import com.miophas.singularity_iteration.common.client.render.mio_icif_RocketRenderer;
import com.miophas.singularity_iteration.common.client.render.entity.mio_icif_boat_renderer;
import com.miophas.singularity_iteration.common.entity.mio_icif_entities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.client.renderer.BiomeColors;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.block.MachineContents;
import com.miophas.singularity_iteration.common.block.pipe.FluidPipeBlock;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;
import com.miophas.singularity_iteration.common.client.guide.GuideMeIntegration;
import com.miophas.singularity_iteration.common.client.handheld.Handling;
import java.util.Map;
import java.util.List;
import java.util.IdentityHashMap;
import com.miophas.singularity_iteration.common.client.item.LaserGunPose;
import com.miophas.singularity_iteration.common.client.item.NanoBowClient;
import com.miophas.singularity_iteration.common.client.molecular.MolecularTransformerRenderer;
import com.miophas.singularity_iteration.common.client.ponder.PonderIntegration;
import com.miophas.singularity_iteration.common.client.render.AdvancedMinerRenderer;
import com.miophas.singularity_iteration.common.client.render.BakedArmorItemRenderer;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.render.DisguiseModels;
import com.miophas.singularity_iteration.common.client.render.FusionPlasmaRenderer;
import com.miophas.singularity_iteration.common.client.render.MinerRigRenderer;
import com.miophas.singularity_iteration.common.client.render.ResinCollectorRenderer;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.render.TesuRelayRenderer;
import com.miophas.singularity_iteration.common.client.render.WirelessTransmissionNodeRenderer;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_screens;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors;
import com.miophas.singularity_iteration.common.item.reactor.ReactorConfigCardItem;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactors;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_nano_bow;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_quantum_sword;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import java.lang.reflect.Field;
import net.minecraft.client.model.BoatModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.registries.DeferredItem;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Singularity_Iteration.MOD_ID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings({"null"})
public class Singularity_Iteration_Client {
    public Singularity_Iteration_Client(ModContainer container, IEventBus modEventBus) {
        mio_icif_screens.register(modEventBus);
        // what the server told classes both sides have
        ClientState.onSessionEnd(GridRulesPacket::forget);
        ClientState.onSessionEnd(ArmoryConsoleSyncPacket::forget);      // 0.1.11.466: the suits of the last world are not those of this one
        ClientState.onSessionEnd(SuitSensorData::clear);
        ClientState.onLevelEnd(DiagnosisPacket::forget);
        ClientState.onLevelEnd(SettingsPackets::forget);
        ClientState.onLevelEnd(MeterHudPacket::forget);
        // 0.1.8.0: the manual is a code-built GuideME guide (reactor simulator tag); only with GuideME loaded
        if (ModList.get().isLoaded("guideme")) {
            GuideMeIntegration.register();
        }
        // 0.1.8.0: Create ponder scenes; only with the Ponder library (bundled in Create 6)
        if (ModList.get().isLoaded("ponder")) {
            // 0.1.11.359: an incompatible Ponder version must not stop the game (as for AE2 and SlashBlade)
            try {
                PonderIntegration.register();
            } catch (LinkageError | RuntimeException e) {
                LogUtils.getLogger().warn("Ponder scenes not registered (incompatible Ponder version?)", e);
            }
        }
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        container.registerConfig(ModConfig.Type.CLIENT,
            FcsClientConfig.SPEC);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        SuitKeyframes.init();   // 0.1.11.229: the suited player's keyframes, when GeckoLib is installed
        // Some client setup code
        Singularity_Iteration.LOGGER.debug("HELLO FROM CLIENT SETUP");
        // 0.1.9.1: registry lookup for the machine contents of crafting remainders on the client side
        MachineContents.clientLookup =
            () -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.registryAccess();
        
        // Register the battery energy property. The battery texture changes with the energy level.
    ResourceLocation energyProperty = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "energy_level");
        BatteryEnergyProperty propertyFunction = new BatteryEnergyProperty();
        
        // Register the standard battery series.
    ItemProperties.register(mio_icif_normal.BAT_LEV0.get(), energyProperty, propertyFunction);
        
        // 注册高级电池系列
        ItemProperties.register(mio_icif_normal.ADVBAT_LEV0.get(), energyProperty, propertyFunction);
        
        // 注册三级电池系列
        ItemProperties.register(mio_icif_normal.CHARGEBAT_LEV0.get(), energyProperty, propertyFunction);
        
        // 注册四级电池系列
        ItemProperties.register(mio_icif_normal.ADVCHARGEBAT_0.get(), energyProperty, propertyFunction);
        
        // 注册五级电池（水晶电池）系列
        ItemProperties.register(mio_icif_normal.CRYSTAL_CHARGEBAT_LEV0.get(), energyProperty, propertyFunction);
        
        // 注册六级电池（羊驼水晶电池）系列
        ItemProperties.register(mio_icif_normal.LAMACRYSTAL_CHARGEBAT_LEV0.get(), energyProperty, propertyFunction);
        
        // 注册能量水晶系列
        ItemProperties.register(mio_icif_normal.CRYSTAL_LEV0.get(), energyProperty, propertyFunction);
        
        // 注册蓝波顿水晶系列
        ItemProperties.register(mio_icif_normal.LAPOTRON_CRYSTAL_LEV0.get(), energyProperty, propertyFunction);

        // 注册METS移植电池系列
        ItemProperties.register(mio_icif_normal.SUPER_LAPOTRON_CRYSTAL.get(), energyProperty, propertyFunction);
        ItemProperties.register(mio_icif_normal.CHARGING_SUPER_LAPOTRON_CRYSTAL.get(), energyProperty, propertyFunction);
        ItemProperties.register(mio_icif_normal.LITHIUM_BATTERY.get(), energyProperty, propertyFunction);
        ItemProperties.register(mio_icif_normal.ADV_LITHIUM_BATTERY.get(), energyProperty, propertyFunction);
        ItemProperties.register(mio_icif_normal.THORIUM_BATTERY.get(), energyProperty, propertyFunction);

        // 0.1.11.76: a written reactor config card shows its lit layout grid
        ItemProperties.register(mio_icif_reactors.REACTOR_CONFIG_CARD.get(),
            ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "written"),
            (stack, level, entity, seed) -> ReactorConfigCardItem.layout(stack) != null ? 1F : 0F);

        // 注册METS移植饰品模型属性
        ResourceLocation ringEnergyProperty = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "ring_energy_value");
        if (ModList.get().isLoaded("curios")) {
            try {
                Class<?> curiosIntegrationClass = Class.forName("com.miophas.singularity_iteration.common.integration.CuriosIntegration");
                Field lifeSupportRingField = curiosIntegrationClass.getField("TRINKET_LIFE_SUPPORT_RING");
                DeferredItem<?> lifeSupportRing = (DeferredItem<?>) lifeSupportRingField.get(null);
                Class<?> lifeSupportRingPropertyClass = Class.forName("com.miophas.singularity_iteration.common.client.input.LifeSupportRingProperty");
                @SuppressWarnings("deprecation")
                ItemPropertyFunction lifeSupportRingProperty = (ItemPropertyFunction) lifeSupportRingPropertyClass.getDeclaredConstructor().newInstance();
                ItemProperties.register(lifeSupportRing.get(), ringEnergyProperty, lifeSupportRingProperty);
            } catch (Exception e) {
                Singularity_Iteration.LOGGER.error("Failed to register Life Support Ring property", e);
            }
        }

        Singularity_Iteration.LOGGER.debug("Battery energy property registered successfully");

        // Register the nano saber active property. The texture changes between the on state and the off state.
    ResourceLocation nanoSaberActiveProperty = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "nanosaber_active");
        ItemProperties.register(mio_icif_items_tools.NANO_SABER.get(), nanoSaberActiveProperty, new NanoSaberActiveProperty());
        Singularity_Iteration.LOGGER.debug("Nano Saber active property registered successfully");
        // 0.1.10.4: the quantum sword's 3D model and icon turn red in hyper mode
        ItemProperties.register(mio_icif_items_tools.QUANTUM_SWORD.get(), ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "quantum_sword_hyper"),
            (stack, level, entity, seed) -> mio_icif_quantum_sword.isHyperState(stack) ? 1.0F : 0.0F);

        ResourceLocation cellTypeProperty = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "cell_type");
        ItemProperties.register(mio_icif_cells.CELL_EMPTY.get(), cellTypeProperty, new DynamicCellFluidProperty());
        Singularity_Iteration.LOGGER.debug("Dynamic cell fluid property registered successfully");
    }
    
    @SubscribeEvent
    static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> {
                // 0.1.11.24: a disguise quad of a disguised wire (DisguiseModels moves its tint index up)
                Integer disguise = DisguiseModels.wireTint(level, pos, tint);
                if (disguise != null) return disguise;
                return tint == 0 && level != null && pos != null
                    && level.getBlockEntity(pos) instanceof mio_icif_wire wire
                    ? wire.getCableColor().getTextureDiffuseColor() : 0xFF1D1D21;
            },
            mio_icif_blocks.WIRE_ISOLATION_LV.get(), mio_icif_blocks.WIRE_ISOLATION_MV.get(),
            mio_icif_blocks.WIRE_ISOLATION_HV.get(), mio_icif_blocks.WIRE_ISOLATION_HV_2.get(),
            mio_icif_blocks.WIRE_ISOLATION_EV.get(), mio_icif_blocks.WIRE_ISOLATION_EV_2.get(),
            mio_icif_blocks.WIRE_ISOLATION_EV_3.get(), mio_icif_blocks.WIRE_IV.get());
        event.register((state, level, pos, tint) -> tint == 0
            ? ((FluidPipeBlock) state.getBlock()).grade().color() : -1,
            mio_icif_blocks.FLUID_PIPE_BRONZE.get(), mio_icif_blocks.FLUID_PIPE_STEEL.get());
        // Register the rubber leaf color handler. The leaves use the foliage color of the biome.
    event.register((state, level, pos, tintIndex) -> {
            if (tintIndex != 0) {
                return -1;
            }
            if (level == null || pos == null) {
                // 默认颜色
                return FoliageColor.getDefaultColor();
            }
            // Use the average foliage color of the biome.
            return BiomeColors.getAverageFoliageColor(level, pos);
        }, mio_icif_blocks.BLOCK_RUBBER_LEAF.get());
        Singularity_Iteration.LOGGER.debug("Rubber leaves block color handler registered");
    }

    @SubscribeEvent
    static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        // Cable items use precolored item/generated textures. Their layer0 has
        // tint index 0 too, so registering the block's color-band tint here
        // would multiply the entire inventory icon by black.
        for (var entry : mio_icif_blocks.FLUID_PIPE_ITEMS) {
            event.register((stack, tint) -> tint == 0
                ? ((FluidPipeBlock) entry.get().getBlock()).grade().color() : -1,
                entry.get());
        }
        // 注册橡胶树树叶物品颜色处理器
        event.register((stack, tintIndex) -> {
            if (tintIndex != 0) {
                return -1;
            }
            // 物品栏中显示默认 foliage 颜色
            return FoliageColor.getDefaultColor();
        }, mio_icif_blocks.BLOCK_RUBBER_LEAF.get().asItem());
        Singularity_Iteration.LOGGER.debug("Rubber leaves item color handler registered");

        event.register(new DynamicCellColorProvider(), mio_icif_cells.CELL_EMPTY.get());
        Singularity_Iteration.LOGGER.debug("Dynamic cell color handler registered");
    }

    /** 0.1.10.36: the suit armor glint is a fixed buffer, like the vanilla glints (drawn after the plates under it). */
    @SubscribeEvent
    static void registerRenderBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(SiRenderTypes.SUIT_ARMOR_GLINT);
        // 0.1.11.298: the see-through outlines (no depth test, so drawing them last changes nothing) no longer end the
        // batch of every machine that draws them. The depth-tested glow and veil stay shared: drawn after the water they
        // would vanish behind it.
        event.registerRenderBuffer(SiRenderTypes.XRAY_FILL);
    }

    @SubscribeEvent
    static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> ClientState.reloaded());
        event.registerReloadListener((ResourceManagerReloadListener) Acoustics::reload);
    }

    /**
     * Blockbench armor: nano suit (0.1.7.34), quantum suit (0.1.8.0), and since 0.1.8.3 the
     * advanced quantum chestplate, the heavy quantum (gravity) chestplate and the four solar
     * helmets. One baked geometry per piece, shared by all wearers. The held and dropped item
     * draw the same 3D model; the inventory shows the flat icon (item model "gui" perspective).
     */
    private static void registerNanoArmor(RegisterClientExtensionsEvent event) {
        String[] names = {"nano_helmet", "nano_chestplate", "nano_leggings", "nano_boots",
            "quantum_helmet", "quantum_chestplate", "quantum_leggings", "quantum_boots",
            "advanced_quantum_chestplate", "heavy_quantum_chestplate",
            "solar_helmet", "advanced_solar_helmet", "hybrid_solar_helmet", "ultimate_solar_helmet"};
        Item[] items = {
            mio_icif_items_armors.ARMOR_NANO_HELMET.get(),
            mio_icif_items_armors.ARMOR_NANO_CHESTPLATE.get(),
            mio_icif_items_armors.ARMOR_NANO_LEGGINGS.get(),
            mio_icif_items_armors.ARMOR_NANO_BOOTS.get(),
            mio_icif_items_armors.ARMOR_QUANTUM_HELMET.get(),
            mio_icif_items_armors.ARMOR_QUANTUM_CHESTPLATE.get(),
            mio_icif_items_armors.ARMOR_QUANTUM_LEGGINGS.get(),
            mio_icif_items_armors.ARMOR_QUANTUM_BOOTS.get(),
            mio_icif_items_armors.ARMOR_ADVANCED_QUANTUM_CHESTPLATE.get(),
            mio_icif_items_armors.ARMOR_HEAVY_QUANTUM_CHESTPLATE.get(),
            mio_icif_normal.SOLAR_HELMET.get(),
            mio_icif_items_armors.ARMOR_ADVANCED_SOLAR_HELMET.get(),
            mio_icif_items_armors.ARMOR_HYBRID_SOLAR_HELMET.get(),
            mio_icif_items_armors.ARMOR_ULTIMATE_SOLAR_HELMET.get()};
        for (int i = 0; i < names.length; i++) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "armor_models/" + names[i] + ".json");
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "textures/models/armor/" + names[i] + ".png");
            event.registerItem(new IClientItemExtensions() {
                private BakedArmorModel model;
                private BakedArmorItemRenderer icon;
                @Override
                public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (icon == null) icon = new BakedArmorItemRenderer(id, texture);
                    return icon;
                }
                @Override
                public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                    if (model == null) model = new BakedArmorModel(id);
                    return model.wearer(entity);            // 0.1.10.32: the moving parts follow the wearer
                }
                /** 0.1.8.0 suit palette: layer 0 = plates (primary), layer 1 = light strips (accent) or skipped. */
                @Override
                public int getArmorLayerTintColor(ItemStack stack, LivingEntity entity, ArmorMaterial.Layer layer, int layerIdx, int fallbackColor) {
                    return SuitPalette.tint(stack, layerIdx);
                }
            }, items[i]);
        }
    }

    @SubscribeEvent
    static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        registerNanoArmor(event);
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return ResourceLocation.parse("mio_icif:block/fluids/weed_ex_still"); }
            @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
        }, mio_icif_fluids.WEED_EX_TYPE.get());
        // Register the client extensions for the biogas fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.BIOGAS_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.BIOGAS_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.BIOGAS_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Biogas fluid client extensions registered");

        // Register the client extensions for the hot water fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.HOTWATER_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.HOTWATER_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.HOTWATER_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Hotwater fluid client extensions registered");

        // 0.1.11.94: unstable hot water (hot water's textures, a little darker)
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.UNSTABLE_HOTWATER_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.UNSTABLE_HOTWATER_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.UNSTABLE_HOTWATER_TYPE.get());

        // 注册生物质流体客户端扩展
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.BIOMASS_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.BIOMASS_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.BIOMASS_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Biomass fluid client extensions registered");

        // Register the client extensions for the construction foam fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.CONSTRUCTIONFOAM_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.CONSTRUCTIONFOAM_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.CONSTRUCTIONFOAM_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Construction foam fluid client extensions registered");

        // 注册冷却液流体客户端扩展
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.COOLANT_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.COOLANT_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.COOLANT_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Coolant fluid client extensions registered");

        // 注册蒸馏水流体客户端扩展
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.DISTILLEDWATER_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.DISTILLEDWATER_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.DISTILLEDWATER_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Distilled water fluid client extensions registered");

        // Register the client extensions for the hot coolant fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.HOTCOOLANT_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.HOTCOOLANT_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.HOTCOOLANT_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Hot coolant fluid client extensions registered");

        // Register the client extensions for the pahoehoe lava fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.PAHOEHOELAVA_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.PAHOEHOELAVA_STILL_TEXTURE;
            }
        }, mio_icif_fluids.PAHOEHOELAVA_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Pahoehoe lava fluid client extensions registered");

        // Register the client extensions for the steam fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.STEAM_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.STEAM_STILL_TEXTURE;
            }
        }, mio_icif_fluids.STEAM_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Steam fluid client extensions registered");

        // Register the client extensions for the superheated steam fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.SUPERHEATEDSTEAM_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.SUPERHEATEDSTEAM_STILL_TEXTURE;
            }
        }, mio_icif_fluids.SUPERHEATEDSTEAM_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Superheated steam fluid client extensions registered");

        // Register the client extensions for the UU matter fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.UUMATTER_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.UUMATTER_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.UUMATTER_TYPE.get());
        Singularity_Iteration.LOGGER.debug("UU matter fluid client extensions registered");

        // Register the client extensions for the compressed air fluid.
    event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.AIR_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.AIR_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.AIR_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Air fluid client extensions registered");

        // 注册原油流体客户端扩展
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.CRUDEOIL_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.CRUDEOIL_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.CRUDEOIL_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Crude oil fluid client extensions registered");

        // 注册柴油流体客户端扩展
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return mio_icif_fluids.DIESELOIL_STILL_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return mio_icif_fluids.DIESELOIL_FLOWING_TEXTURE;
            }
        }, mio_icif_fluids.DIESELOIL_TYPE.get());
        Singularity_Iteration.LOGGER.debug("Diesel oil fluid client extensions registered");

        // Every two-handed gun: low-ready carry, shouldered aim when firing, first-person recoil.
        // The item models' hand transforms are anchored on each gun's grip (0.1.7.29).
        // 0.1.11.328 (bow audit B-03): the first-person draw follows the nano bow's 5-tick draw
        // 0.1.11.464: every tool and weapon is a thing in the hand (Handling); these had a way of their own, used when the setting is off
        Map<Item, IClientItemExtensions> older = new IdentityHashMap<>();
        older.put(mio_icif_items_tools.NANO_BOW.get(), NanoBowClient.INSTANCE);
        for (var gun : List.of(mio_icif_items_tools.TOOL_LASER_MINER, mio_icif_items_tools.ELECTRIC_RIFLE, mio_icif_items_tools.ADVANCED_ELECTRIC_RIFLE,
                mio_icif_items_tools.TACTICAL_LASER_RIFLE, mio_icif_items_tools.TACHYON_DISRUPTOR, mio_icif_items_tools.ELECTRIC_PLASMA_GUN,
                mio_icif_items_tools.PLASMA_AIR_CANNON, mio_icif_items_tools.ROCKET_LAUNCHER, mio_icif_items_tools.PLASMA_LAUNCHER))
            older.put(gun.get(), LaserGunPose.INSTANCE);

        // 注册青铜剑客户端扩展 - 设置第三人称手臂姿势为BLOCK（剑的握持姿势）
        older.put(mio_icif_items.TOOL_BRONZE_SWORD.get(), new IClientItemExtensions() {
            @Override
            @Nullable
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return HumanoidModel.ArmPose.BLOCK;
            }
        });
        Singularity_Iteration.LOGGER.debug("Bronze sword client extensions registered");

        // 注册纳米剑客户端扩展 - 设置第三人称手臂姿势为BLOCK（剑的握持姿势）
        older.put(mio_icif_items_tools.NANO_SABER.get(), new IClientItemExtensions() {
            @Override
            @Nullable
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return HumanoidModel.ArmPose.BLOCK;
            }

            /** 0.1.8.5 HF sync (nano myofiber + active saber): the blade trembles at high frequency in first person. */
            @Override
            public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player,
                                                   HumanoidArm arm, ItemStack itemInHand, float partialTick,
                                                   float equipProcess, float swingProcess) {
                if (FcsClientConfig.nanoHfJitter()
                        && NanoClient.hfJitter(player, itemInHand)) {
                    long n = System.nanoTime() / 9_000_000L;           // ~110 Hz pattern, stable within a frame
                    float jx = ((n * 0x9E3779B1L >>> 7) % 1000) / 1000F - 0.5F, jy = ((n * 0x85EBCA77L >>> 9) % 1000) / 1000F - 0.5F;
                    // 0.1.8.6: stronger sync, harder tremble (levels 1..3)
                    float amp = 0.7F + 0.3F * NanoClient.hfLevel();
                    poseStack.translate(jx * 0.006F * amp, jy * 0.006F * amp, 0);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(jx * 0.6F * amp));
                }
                return false;
            }
        });
        Singularity_Iteration.LOGGER.debug("Nano saber client extensions registered");

        // 注册钢制防爆盾客户端扩展 - 举盾姿势
        // 0.1.11.211: the shield is SCXSYGL's riot shield, a JSON model (item_tool_steel_shield.json and its blocking
        // variant), no longer drawn in code: no custom renderer
        older.put(mio_icif_items_tools.STEEL_SHIELD.get(), new IClientItemExtensions() {
            @Override
            @Nullable
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                if (entityLiving.isUsingItem() && entityLiving.getUsedItemHand() == hand) {
                    return HumanoidModel.ArmPose.BLOCK;
                }
                return null;
            }
        });
        Handling.register(event, older, mio_icif_items_tools.NANO_SABER.get());
        Singularity_Iteration.LOGGER.debug("Steel shield client extensions registered");

        // 注册盾牌的 blocking 属性（用于模型切换）
        ItemProperties.register(
            mio_icif_items_tools.STEEL_SHIELD.get(),
            ResourceLocation.withDefaultNamespace("blocking"),
            (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && ItemStack.matches(entity.getUseItem(), stack) ? 1.0F : 0.0F
        );
        Singularity_Iteration.LOGGER.debug("Steel shield blocking property registered");

        // Nano bow draw state (0.1.8.3). The bow is an electric item: every energy sync replaces the
        // held stack, so the old identity test (getUseItem() == stack) flipped between the drawn and
        // the idle model while charging (the bow flickered). The test is now by item, and "pull" is
        // the arrow charge (full at the same tick as the shot power), not the vanilla 20-tick draw.
        ItemProperties.register(
            mio_icif_items_tools.NANO_BOW.get(),
            ResourceLocation.withDefaultNamespace("pull"),
            (stack, level, entity, seed) -> isDrawingNanoBow(entity, stack)
                ? mio_icif_nano_bow.drawProgress(entity.getTicksUsingItem()) : 0.0F
        );
        ItemProperties.register(
            mio_icif_items_tools.NANO_BOW.get(),
            ResourceLocation.withDefaultNamespace("pulling"),
            (stack, level, entity, seed) -> isDrawingNanoBow(entity, stack) ? 1.0F : 0.0F
        );
        Singularity_Iteration.LOGGER.debug("Nano bow draw properties registered");

    }



    /** True while {@code entity} draws a nano bow and {@code stack} is that bow (same item, any stack copy). */
    private static boolean isDrawingNanoBow(@Nullable LivingEntity entity, ItemStack stack) {
        if (entity == null || !entity.isUsingItem()) return false;
        ItemStack used = entity.getUseItem();
        return used.is(mio_icif_items_tools.NANO_BOW.get()) && (used == stack || ItemStack.isSameItem(used, stack));
    }

    @SubscribeEvent
    static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // 0.1.11.139: the fusion reactor's plasma, seen through the diagnostic viewports
        event.registerBlockEntityRenderer(mio_icif_block_entities.FUSION_CONTROLLER_ENTITY_TYPE.get(),
            FusionPlasmaRenderer::new);
        // 0.1.11.213 (MT1 X1): the molecular transformer's chamber (the sample as pixel atoms)
        event.registerBlockEntityRenderer(mio_icif_block_entities.MOLECULAR_TRANSFORMER_ENTITY_TYPE.get(),
            MolecularTransformerRenderer::new);
        // 0.1.8.0: resin collector fluid animation (tray level and stream)
        event.registerBlockEntityRenderer(mio_icif_block_entities.RESIN_COLLECTOR.get(),
            ResinCollectorRenderer::new);
        // 注册风力动能发生机转子渲染器
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.WIND_KINETIC_GENERATOR_ENTITY_TYPE.get(),
            mio_icif_RotorRender::new
        );
        Singularity_Iteration.LOGGER.debug("Wind kinetic generator rotor renderer registered");

        // 注册水力动能发生机转子渲染器
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.WATER_KINETIC_GENERATOR_ENTITY_TYPE.get(),
            mio_icif_WaterRotorRender::new
        );
        Singularity_Iteration.LOGGER.debug("Water kinetic generator rotor renderer registered");

        // Crop plants are rendered in the static chunk mesh via CropModels (no per-frame BER).

        // 注册激光子弹实体渲染器
        event.registerEntityRenderer(
            mio_icif_entities.LASER_BULLET.get(),
            mio_icif_LaserBullet::new
        );
        Singularity_Iteration.LOGGER.debug("Laser bullet entity renderer registered");

        // 注册等离子子弹实体渲染器
        event.registerEntityRenderer(
            mio_icif_entities.PLASMA_BULLET.get(),
            mio_icif_PlasmaBullet::new
        );
        Singularity_Iteration.LOGGER.debug("Plasma bullet entity renderer registered");

        // Register the renderer for the primed industrial TNT entity.
    event.registerEntityRenderer(
            mio_icif_entities.IC_TNT_PRIMED.get(),
            mio_icif_IC_TNT_Renderer::new
        );
        Singularity_Iteration.LOGGER.debug("IC TNT primed entity renderer registered");

        // Register the renderer for the primed nuke entity.
    event.registerEntityRenderer(
            mio_icif_entities.NUKE_PRIMED.get(),
            mio_icif_Nuke_Renderer::new
        );
        Singularity_Iteration.LOGGER.debug("Nuke primed entity renderer registered");

        // 0.1.11.24: disguised foam and wires are drawn by the chunk mesh (DisguiseModels); no block entity renderers

        event.registerBlockEntityRenderer(
            mio_icif_block_entities.WIRELESS_POWER_TRANSMISSION_NODE.get(),
            WirelessTransmissionNodeRenderer::new
        );
        // 0.1.11.159: a powered TESU relay draws the same particle stream from the node it is linked to
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.TESU_RELAY.get(),
            TesuRelayRenderer::new
        );
        Singularity_Iteration.LOGGER.debug("Wireless transmission node renderer registered");

        // 注册基础/高级采矿机工作范围边界渲染器
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.MINER_ELC_ENTITY_TYPE.get(),
            MinerRigRenderer::new   // 0.1.11.254: with the derrick
        );
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.ADVANCED_MINER_ELC_ENTITY_TYPE.get(),
            AdvancedMinerRenderer::new   // 0.1.11.256: with the core and its effects
        );
        Singularity_Iteration.LOGGER.debug("Miner range renderer registered");

        event.registerEntityRenderer(
            mio_icif_entities.ELECTRIC_BOAT.get(),
            context -> new mio_icif_boat_renderer(context, mio_icif_boat_renderer.ELECTRIC_BOAT_LAYER)
        );

        event.registerEntityRenderer(
            mio_icif_entities.RUBBER_BOAT.get(),
            context -> new mio_icif_boat_renderer(context, mio_icif_boat_renderer.RUBBER_BOAT_LAYER)
        );

        event.registerEntityRenderer(
            mio_icif_entities.CARBON_BOAT.get(),
            context -> new mio_icif_boat_renderer(context, mio_icif_boat_renderer.CARBON_BOAT_LAYER)
        );

        event.registerEntityRenderer(
            mio_icif_entities.DYNAMITE_ENTITY.get(),
            mio_icif_dynamite_renderer::new
        );

        event.registerEntityRenderer(
            mio_icif_entities.STICKY_DYNAMITE_ENTITY.get(),
            mio_icif_sticky_dynamite_renderer::new
        );

        event.registerEntityRenderer(
            mio_icif_entities.ENERGY_BULLET.get(),
            mio_icif_EnergyBulletRenderer::new
        );

        event.registerEntityRenderer(
            mio_icif_entities.ROCKET_ENTITY.get(),
            mio_icif_RocketRenderer::new
        );
        // 0.1.11.328: the nano bow's energy arrow is drawn as its light alone (NanoBowClient)
        event.registerEntityRenderer(mio_icif_entities.NANO_ENERGY_ARROW.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(mio_icif_boat_renderer.CARBON_BOAT_LAYER, BoatModel::createBodyModel);
        event.registerLayerDefinition(mio_icif_boat_renderer.RUBBER_BOAT_LAYER, BoatModel::createBodyModel);
        event.registerLayerDefinition(mio_icif_boat_renderer.ELECTRIC_BOAT_LAYER, BoatModel::createBodyModel);
        Singularity_Iteration.LOGGER.debug("Boat layer definitions registered");
    }

}
