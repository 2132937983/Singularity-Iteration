package com.miophas.singularity_iteration.common.client;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.Singularity_Iteration;

import com.miophas.singularity_iteration.common.block.pipe.FluidPipeBlock;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.registry.mio_icif_items;
import com.miophas.singularity_iteration.common.client.item.DynamicCellColorProvider;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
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
import net.minecraft.resources.Identifier;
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
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Singularity_Iteration.MOD_ID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings({"null"})
public class Singularity_Iteration_Client {
    public Singularity_Iteration_Client(ModContainer container, net.neoforged.bus.api.IEventBus modEventBus) {
        com.miophas.singularity_iteration.common.client.screen.mio_icif_screens.register(modEventBus);
        // 0.1.8.0: the manual is a code-built GuideME guide (reactor simulator tag); only with GuideME loaded
        if (net.neoforged.fml.ModList.get().isLoaded("guideme")) {
            com.miophas.singularity_iteration.common.client.guide.GuideMeIntegration.register();
        }
        // 0.1.8.0: Create ponder scenes; only with the Ponder library (bundled in Create 6)
        if (net.neoforged.fml.ModList.get().isLoaded("ponder")) {
            com.miophas.singularity_iteration.common.client.ponder.PonderIntegration.register();
        }
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT,
            com.miophas.singularity_iteration.common.client.suit.FcsClientConfig.SPEC);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        com.miophas.singularity_iteration.common.client.armory.WingmanKeyframes.init();   // 0.1.11.225: GeckoLib keyframes, when installed
        com.miophas.singularity_iteration.common.client.suit.SuitKeyframes.init();          // 0.1.11.229: the suited player's
        // Some client setup code
        Singularity_Iteration.LOGGER.debug("HELLO FROM CLIENT SETUP");
        // 0.1.9.1: registry lookup for the machine contents of crafting remainders on the client side
        com.miophas.singularity_iteration.common.block.MachineContents.clientLookup =
            () -> Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.registryAccess();
        
    }
    
    @SubscribeEvent
    static void registerBlockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        var wireColor = new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return 0xFF1D1D21;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return level.getBlockEntity(pos) instanceof com.miophas.singularity_iteration.common.blockentity.mio_icif_wire wire
                    ? wire.getCableColor().getTextureDiffuseColor() : color(state);
            }
        };
        event.register(List.of(wireColor),
            mio_icif_blocks.WIRE_ISOLATION_LV.get(), mio_icif_blocks.WIRE_ISOLATION_MV.get(),
            mio_icif_blocks.WIRE_ISOLATION_HV.get(), mio_icif_blocks.WIRE_ISOLATION_HV_2.get(),
            mio_icif_blocks.WIRE_ISOLATION_EV.get(), mio_icif_blocks.WIRE_ISOLATION_EV_2.get(),
            mio_icif_blocks.WIRE_ISOLATION_EV_3.get(), mio_icif_blocks.WIRE_IV.get());
        event.register(List.of(state -> ((FluidPipeBlock) state.getBlock()).grade().color()),
            mio_icif_blocks.FLUID_PIPE_BRONZE.get(), mio_icif_blocks.FLUID_PIPE_STEEL.get());
        event.register(List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return FoliageColor.FOLIAGE_DEFAULT;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return BiomeColors.getAverageFoliageColor(level, pos);
            }
        }), mio_icif_blocks.BLOCK_RUBBER_LEAF.get());
    }

    @SubscribeEvent
    static void registerItemColors(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "dynamic_cell"), DynamicCellColorProvider.CODEC);
        registerItemTint(event, "fluid_pipe", stack -> stack.getItem() instanceof BlockItem item
            && item.getBlock() instanceof FluidPipeBlock pipe ? pipe.grade().color() : -1);
        registerItemTint(event, "rubber_leaves", stack -> FoliageColor.FOLIAGE_DEFAULT);
    }

    private static void registerItemTint(RegisterColorHandlersEvent.ItemTintSources event, String name, ToIntFunction<ItemStack> tint) {
        event.register(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name), new ItemTint(tint).type());
    }

    private static final class ItemTint implements ItemTintSource {
        private final ToIntFunction<ItemStack> color;
        private final MapCodec<ItemTint> codec = MapCodec.unit(this);

        private ItemTint(ToIntFunction<ItemStack> color) {
            this.color = color;
        }

        @Override
        public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity) {
            return color.applyAsInt(stack);
        }

        @Override
        public MapCodec<ItemTint> type() {
            return codec;
        }
    }


    /** 0.1.10.36: the suit armor glint is a fixed buffer, like the vanilla glints (drawn after the plates under it). */
    @SubscribeEvent
    static void registerRenderBuffers(net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(com.miophas.singularity_iteration.common.client.render.SiRenderTypes.SUIT_ARMOR_GLINT);
        // 0.1.11.298: the see-through outlines (no depth test, so drawing them last changes nothing) no longer end the
        // batch of every machine that draws them. The depth-tested glow and veil stay shared: drawn after the water they
        // would vanish behind it.
        event.registerRenderBuffer(com.miophas.singularity_iteration.common.client.render.SiRenderTypes.XRAY_FILL);
    }

    @SubscribeEvent
    static void registerReloadListeners(net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "client_render_cache"), (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            DynamicCellColorProvider.invalidateCache();
            com.miophas.singularity_iteration.common.client.render.BakedArmorModel.invalidate();
            com.miophas.singularity_iteration.common.client.render.CoreAttachmentModel.invalidate();
            com.miophas.singularity_iteration.common.client.suit.QuantumWornMounts.invalidate();
            com.miophas.singularity_iteration.common.client.render.GlowMasks.invalidate();
            com.miophas.singularity_iteration.common.client.molecular.MolecularAtomCache.invalidate();
        });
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
        net.minecraft.world.item.Item[] items = {
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_NANO_HELMET.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_NANO_CHESTPLATE.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_NANO_LEGGINGS.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_NANO_BOOTS.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_QUANTUM_HELMET.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_QUANTUM_CHESTPLATE.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_QUANTUM_LEGGINGS.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_QUANTUM_BOOTS.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_ADVANCED_QUANTUM_CHESTPLATE.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_HEAVY_QUANTUM_CHESTPLATE.get(),
            com.miophas.singularity_iteration.common.item.normal.mio_icif_normal.SOLAR_HELMET.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_ADVANCED_SOLAR_HELMET.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_HYBRID_SOLAR_HELMET.get(),
            com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_ULTIMATE_SOLAR_HELMET.get()};
        for (int i = 0; i < names.length; i++) {
            Identifier id = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "armor_models/" + names[i] + ".json");
            String texture = "textures/models/armor/" + names[i];
            event.registerItem(new IClientItemExtensions() {
                private final java.util.Map<net.minecraft.client.model.Model<?>,
                    com.miophas.singularity_iteration.common.client.render.BakedArmorModel> models = new java.util.IdentityHashMap<>();

                @Override
                public net.minecraft.client.model.Model<?> getHumanoidArmorModel(ItemStack stack,
                        net.minecraft.client.resources.model.EquipmentClientInfo.LayerType type,
                        net.minecraft.client.model.Model original) {
                    if (!(original instanceof HumanoidModel<?> humanoid)) return original;
                    return models.computeIfAbsent(original,
                        ignored -> new com.miophas.singularity_iteration.common.client.render.BakedArmorModel(id, humanoid));
                }

                @Override
                public int getArmorLayerTintColor(ItemStack stack, net.minecraft.client.resources.model.EquipmentClientInfo.Layer layer,
                        int layerIdx, int fallbackColor) {
                    return com.miophas.singularity_iteration.common.suit.SuitPalette.tint(stack, layerIdx);
                }

                @Override
                public Identifier getArmorTexture(ItemStack stack, net.minecraft.client.resources.model.EquipmentClientInfo.LayerType type,
                        net.minecraft.client.resources.model.EquipmentClientInfo.Layer layer, Identifier defaultTexture) {
                    return com.miophas.singularity_iteration.common.suit.SuitPalette.texture(stack, texture,
                        layer.textureId().getPath().endsWith("_accent"));
                }
            }, items[i]);
        }
    }

    @SubscribeEvent
    static void registerSpecialModelRenderer(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event) {
        event.register(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "baked_armor"),
            com.miophas.singularity_iteration.common.client.render.BakedArmorItemRenderer.Unbaked.CODEC);
    }

    @SubscribeEvent
    static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        registerNanoArmor(event);
        // Every two-handed gun: low-ready carry, shouldered aim when firing, first-person recoil.
        // The item models' hand transforms are anchored on each gun's grip (0.1.7.29).
        // 0.1.11.328 (bow audit B-03): the first-person draw follows the nano bow's 5-tick draw
        event.registerItem(com.miophas.singularity_iteration.common.client.item.NanoBowClient.INSTANCE, mio_icif_items_tools.NANO_BOW.get());
        event.registerItem(com.miophas.singularity_iteration.common.client.item.LaserGunPose.INSTANCE,
            mio_icif_items_tools.TOOL_LASER_MINER.get(),
            mio_icif_items_tools.ELECTRIC_RIFLE.get(),
            mio_icif_items_tools.ADVANCED_ELECTRIC_RIFLE.get(),
            mio_icif_items_tools.TACTICAL_LASER_RIFLE.get(),
            mio_icif_items_tools.TACHYON_DISRUPTOR.get(),
            mio_icif_items_tools.ELECTRIC_PLASMA_GUN.get(),
            mio_icif_items_tools.PLASMA_AIR_CANNON.get(),
            mio_icif_items_tools.ROCKET_LAUNCHER.get(),
            mio_icif_items_tools.PLASMA_LAUNCHER.get());   // 0.1.11.325 (gun audit G-07): it was held like a stick and swung

        // 注册青铜剑客户端扩展 - 设置第三人称手臂姿势为BLOCK（剑的握持姿势）
        event.registerItem(new IClientItemExtensions() {
            @Override
            @Nullable
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return HumanoidModel.ArmPose.BLOCK;
            }
        }, mio_icif_items.TOOL_BRONZE_SWORD.get());
        Singularity_Iteration.LOGGER.debug("Bronze sword client extensions registered");

        // 注册纳米剑客户端扩展 - 设置第三人称手臂姿势为BLOCK（剑的握持姿势）
        event.registerItem(new IClientItemExtensions() {
            @Override
            @Nullable
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return HumanoidModel.ArmPose.BLOCK;
            }

            /** 0.1.8.5 HF sync (nano myofiber + active saber): the blade trembles at high frequency in first person. */
            @Override
            public boolean applyForgeHandTransform(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.player.LocalPlayer player,
                                                   net.minecraft.world.entity.HumanoidArm arm, ItemStack itemInHand, float partialTick,
                                                   float equipProcess, float swingProcess) {
                if (com.miophas.singularity_iteration.common.client.suit.FcsClientConfig.nanoHfJitter()
                        && com.miophas.singularity_iteration.common.client.suit.nano.NanoClient.hfJitter(player, itemInHand)) {
                    long n = System.nanoTime() / 9_000_000L;           // ~110 Hz pattern, stable within a frame
                    float jx = ((n * 0x9E3779B1L >>> 7) % 1000) / 1000F - 0.5F, jy = ((n * 0x85EBCA77L >>> 9) % 1000) / 1000F - 0.5F;
                    // 0.1.8.6: stronger sync, harder tremble (levels 1..3)
                    float amp = 0.7F + 0.3F * com.miophas.singularity_iteration.common.client.suit.nano.NanoClient.hfLevel();
                    poseStack.translate(jx * 0.006F * amp, jy * 0.006F * amp, 0);
                    poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(jx * 0.6F * amp));
                }
                return false;
            }
        }, mio_icif_items_tools.NANO_SABER.get());
        Singularity_Iteration.LOGGER.debug("Nano saber client extensions registered");

        // 注册钢制防爆盾客户端扩展 - 举盾姿势
        // 0.1.11.211: the shield is SCXSYGL's riot shield, a JSON model (item_tool_steel_shield.json and its blocking
        // variant), no longer drawn in code: no custom renderer
        event.registerItem(new IClientItemExtensions() {
            @Override
            @Nullable
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                if (entityLiving.isUsingItem() && entityLiving.getUsedItemHand() == hand) {
                    return HumanoidModel.ArmPose.BLOCK;
                }
                return null;
            }
        }, mio_icif_items_tools.STEEL_SHIELD.get());
        Singularity_Iteration.LOGGER.debug("Steel shield client extensions registered");

    }




    @SubscribeEvent
    static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // 0.1.11.139: the fusion reactor's plasma, seen through the diagnostic viewports
        event.registerBlockEntityRenderer(mio_icif_block_entities.FUSION_CONTROLLER_ENTITY_TYPE.get(),
            com.miophas.singularity_iteration.common.client.render.FusionPlasmaRenderer::new);
        // 0.1.11.213 (MT1 X1): the molecular transformer's chamber (the sample as pixel atoms)
        event.registerBlockEntityRenderer(mio_icif_block_entities.MOLECULAR_TRANSFORMER_ENTITY_TYPE.get(),
            com.miophas.singularity_iteration.common.client.molecular.MolecularTransformerRenderer::new);
        // 0.1.8.0: resin collector fluid animation (tray level and stream)
        event.registerBlockEntityRenderer(mio_icif_block_entities.RESIN_COLLECTOR.get(),
            com.miophas.singularity_iteration.common.client.render.ResinCollectorRenderer::new);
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
            com.miophas.singularity_iteration.common.client.render.WirelessTransmissionNodeRenderer::new
        );
        // 0.1.11.159: a powered TESU relay draws the same particle stream from the node it is linked to
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.TESU_RELAY.get(),
            com.miophas.singularity_iteration.common.client.render.TesuRelayRenderer::new
        );
        Singularity_Iteration.LOGGER.debug("Wireless transmission node renderer registered");

        // 注册基础/高级采矿机工作范围边界渲染器
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.MINER_ELC_ENTITY_TYPE.get(),
            com.miophas.singularity_iteration.common.client.render.MinerRigRenderer::new   // 0.1.11.254: with the derrick
        );
        event.registerBlockEntityRenderer(
            mio_icif_block_entities.ADVANCED_MINER_ELC_ENTITY_TYPE.get(),
            com.miophas.singularity_iteration.common.client.render.AdvancedMinerRenderer::new   // 0.1.11.256: with the core and its effects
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
        event.registerEntityRenderer(mio_icif_entities.NANO_ENERGY_ARROW.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(mio_icif_boat_renderer.CARBON_BOAT_LAYER, net.minecraft.client.model.object.boat.BoatModel::createBoatModel);
        event.registerLayerDefinition(mio_icif_boat_renderer.RUBBER_BOAT_LAYER, net.minecraft.client.model.object.boat.BoatModel::createBoatModel);
        event.registerLayerDefinition(mio_icif_boat_renderer.ELECTRIC_BOAT_LAYER, net.minecraft.client.model.object.boat.BoatModel::createBoatModel);
        Singularity_Iteration.LOGGER.debug("Boat layer definitions registered");
    }

}
