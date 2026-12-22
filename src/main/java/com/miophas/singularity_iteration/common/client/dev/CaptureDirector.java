package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.armory.WingmanStrikes;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.area.AreaPreviewService;
import com.miophas.singularity_iteration.common.armory.ArmoryComponents;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryRegistry;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceCall;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.SlashBladeCombat;
import com.miophas.singularity_iteration.common.armory.WingmanCleanSlate;
import com.miophas.singularity_iteration.common.armory.WingmanCommandPackets;
import com.miophas.singularity_iteration.common.armory.WingmanCommands;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import com.miophas.singularity_iteration.common.armory.WingmanPilot;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.blade.BladeCore;
import com.miophas.singularity_iteration.common.armory.blade.CollabBlade;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.block.wire.WireCasing;
import com.miophas.singularity_iteration.common.block.wire.mio_icif_block_wire;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_block_foam_entity;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionControllerBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_QuantumGenerator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_advanced_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_creative_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_diesel_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_geo_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_nuclear_reactor_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_rt_generator;
import com.miophas.singularity_iteration.common.machine.solar.SolarPanelBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_stirling_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_water_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_rt_heat_generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.WindRoseBuffer;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_steam_kinetic_generator;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_Thermal_Generator;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_condenser;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_molecular_transformer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_neutron_polymerizer;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_generator;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_steam_repressurizer;
import com.miophas.singularity_iteration.common.blockentity.reactor.NukeRadiationZoneManager;
import com.miophas.singularity_iteration.common.blockentity.reactor.mio_icif_reactor_nuke;
import com.miophas.singularity_iteration.common.blockentity.wiring.mio_icif_wireless_power_transmission_node;
import com.miophas.singularity_iteration.common.builder.BlueprintBuilderBlockEntity;
import com.miophas.singularity_iteration.common.builder.BlueprintReader;
import com.miophas.singularity_iteration.common.client.armory.ArmoryScreen;
import com.miophas.singularity_iteration.common.client.armory.ArmoryToastOverlay;
import com.miophas.singularity_iteration.common.client.armory.BladeFxRenderer;
import com.miophas.singularity_iteration.common.client.armory.CommandWheelClient;
import com.miophas.singularity_iteration.common.client.armory.CommandWheelScreen;
import com.miophas.singularity_iteration.common.client.armory.HoloTable;
import com.miophas.singularity_iteration.common.client.armory.PieceCallScreen;
import com.miophas.singularity_iteration.common.client.armory.SquadClient;
import com.miophas.singularity_iteration.common.client.builder.BuilderGhosts;
import com.miophas.singularity_iteration.common.client.integration.jei.JeiBridge;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.render.PhaseBursts;
import com.miophas.singularity_iteration.common.client.screen.EnergyTerminalScreen;
import com.miophas.singularity_iteration.common.client.screen.GridScadaScreen;
import com.miophas.singularity_iteration.common.client.screen.IdCardScreen;
import com.miophas.singularity_iteration.common.client.screen.ProtectionSettingsScreen;
import com.miophas.singularity_iteration.common.client.screen.TradeTerminalScreen;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features;
import com.miophas.singularity_iteration.common.client.split.EntityShatters;
import com.miophas.singularity_iteration.common.client.split.EntitySplits;
import com.miophas.singularity_iteration.common.client.split.EntityTides;
import com.miophas.singularity_iteration.common.client.suit.FcsClient;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FlightImpactClient;
import com.miophas.singularity_iteration.common.client.suit.HoloMap;
import com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen;
import com.miophas.singularity_iteration.common.client.suit.LightTrails;
import com.miophas.singularity_iteration.common.client.suit.NozzleDraw;
import com.miophas.singularity_iteration.common.client.suit.OreScanner;
import com.miophas.singularity_iteration.common.client.suit.QuantumWornMounts;
import com.miophas.singularity_iteration.common.client.suit.SuitKeyframes;
import com.miophas.singularity_iteration.common.energy.ChunkLoaderPolicy;
import com.miophas.singularity_iteration.common.energy.GeomagPhysics;
import com.miophas.singularity_iteration.common.exchange.IdCards;
import com.miophas.singularity_iteration.common.exchange.TerminalPackets;
import com.miophas.singularity_iteration.common.fusion.FusionDemo;
import com.miophas.singularity_iteration.common.fusion.FusionPlasma;
import com.miophas.singularity_iteration.common.item.armor.ArmorFeatureSlots;
import com.miophas.singularity_iteration.common.item.lathe.LatheTurningBlanksItem;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.item.reactor.ReactorConfigCardItem;
import com.miophas.singularity_iteration.common.item.reactor.mio_icif_reactors;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_laser_miner;
import com.miophas.singularity_iteration.common.item.tuning.ITunableItem;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerBlockEntity;
import com.miophas.singularity_iteration.common.menu.generator.FluidReactorMenu;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.network.KeyboardStatePacket;
import com.miophas.singularity_iteration.common.network.mio_icif_KeyboardManager;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import com.miophas.singularity_iteration.common.split.EntitySplitPacket;
import com.miophas.singularity_iteration.common.suit.QuantumModStationBlockEntity;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.item.BatteryAutoCharge;
import com.miophas.singularity_iteration.core.api.item.EnergySaving;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreSounds;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import com.miophas.singularity_iteration.core.runtime.world.WindSim;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Development-only screenshot director (excluded from the release jar).
 *
 * <p>Enabled with {@code -Dsi.capture=<dir>}: creates a flat creative world, builds the
 * showcase scenes on the integrated server, takes screenshots of machines, the Armory,
 * its GUIs, a summon in flight and the Area Preview, then quits.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class CaptureDirector {
    private static final String OUT = System.getProperty("si.capture");
    private static final List<Step> STEPS = new ArrayList<>();
    private static int index, wait;
    private static boolean worldRequested;
    /** GUI-relative point the virtual mouse rests on (null = bottom-left corner). */
    private static int[] hoverGui = {-4000, 4000};

    private static void hover(Minecraft mc, int gx, int gy) {
        double scale = mc.getWindow().getGuiScale();
        double px = 2, py = mc.getWindow().getScreenHeight() - 2;
        if (mc.screen instanceof AbstractContainerScreen<?> acs && gx > -1000) {
            px = (acs.getGuiLeft() + gx) * scale;
            py = (acs.getGuiTop() + gy) * scale;
        }
        try {
            var m = MouseHandler.class.getDeclaredMethod("onMove", long.class, double.class, double.class);
            m.setAccessible(true);
            m.invoke(mc.mouseHandler, mc.getWindow().getWindow(), px, py);
        } catch (ReflectiveOperationException ignored) { }
    }

    private record Step(int delayTicks, Runnable action, BooleanSupplier until) {
        Step(int delayTicks, Runnable action) { this(delayTicks, action, null); }
    }

    /** Waits (up to maxTicks) until the condition holds, then runs nothing. */
    static void until(int maxTicks, BooleanSupplier condition) {
        STEPS.add(new Step(maxTicks, () -> { }, condition));
    }

    private CaptureDirector() {}

    static void client(int delay, Runnable r) { STEPS.add(new Step(delay, r)); }

    static void server(int delay, Consumer<ServerPlayer> r) {
        STEPS.add(new Step(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            var server = mc.getSingleplayerServer();
            if (server == null || mc.player == null) return;
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(uuid);
                if (sp != null) r.accept(sp);
            });
        }));
    }

    private static Runnable film;

    /** Four pictures a tick (of a slowed game: what lies between the ticks shows), {@code each} on the server before it. */
    static void film(String name, int frames, Consumer<ServerPlayer> each) { film(name, frames, 0.24F, each); }

    /** A picture every {@code apart} ticks at the most. */
    static void film(String name, int frames, float apart, Consumer<ServerPlayer> each) {
        int[] f = {0};
        float[] last = {-1};
        client(0, () -> film = () -> {
            Minecraft mc = Minecraft.getInstance();
            float now = mc.player.tickCount + mc.getTimer().getGameTimeDeltaPartialTick(false);
            if (now - last[0] < apart) return;
            last[0] = now - last[0] < 2 * apart ? last[0] + apart : now;
            new File(OUT, "screenshots/" + name + ".png").getParentFile().mkdirs();
            Screenshot.grab(new File(OUT), String.format("%s_%03d.png", name, f[0]), mc.getMainRenderTarget(), c -> { });
            var server = mc.getSingleplayerServer();
            if (server != null && mc.player != null) {
                var uuid = mc.player.getUUID();
                server.execute(() -> { var sp = server.getPlayerList().getPlayer(uuid); if (sp != null) each.accept(sp); });
            }
            if (++f[0] >= frames) film = null;
        });
        until(4000, () -> film == null);
    }

    @SubscribeEvent
    static void onFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) { if (film != null) film.run(); }

    static void shot(int delay, String name) {
        client(delay, () -> {
            Minecraft mc = Minecraft.getInstance();
            File target = new File(OUT, "screenshots/" + name + ".png");
            target.getParentFile().mkdirs();
            Screenshot.grab(new File(OUT), name + ".png", mc.getMainRenderTarget(), c -> { });
            if (Boolean.getBoolean("si.capture.guiBench")) guiBench(mc, name);
        });
    }

    /**
     * 0.1.11.24: with -Dsi.capture.guiBench=true, after each shot with a screen open, the screen is drawn
     * {@code GUI_BENCH_FRAMES} times more (after a warm-up), with a GPU sync before and after, and the time per frame is
     * logged as "[guibench]". The time includes the driver's work on the draw calls, which is what batching saves.
     */
    private static void guiBench(Minecraft mc, String name) {
        if (mc.screen == null) return;
        var g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        int mx = -4000, my = 4000;
        for (int i = 0; i < 60; i++) { mc.screen.render(g, mx, my, 0); g.flush(); }
        org.lwjgl.opengl.GL11.glFinish();
        long[] each = new long[GUI_BENCH_FRAMES];
        for (int i = 0; i < GUI_BENCH_FRAMES; i++) {
            long t = System.nanoTime();
            mc.screen.render(g, mx, my, 0);
            g.flush();
            org.lwjgl.opengl.GL11.glFinish();
            each[i] = System.nanoTime() - t;
        }
        Arrays.sort(each);
        long sum = 0;
        for (long v : each) sum += v;
        org.slf4j.LoggerFactory.getLogger(CaptureDirector.class).info("[guibench] {} ({}) | mean {} us | p50 {} us | p90 {} us",
            name, mc.screen.getClass().getSimpleName(), String.format("%.0f", sum / (double) GUI_BENCH_FRAMES / 1000),
            String.format("%.0f", each[GUI_BENCH_FRAMES / 2] / 1000.0), String.format("%.0f", each[GUI_BENCH_FRAMES * 9 / 10] / 1000.0));
    }

    private static final int GUI_BENCH_FRAMES = 300;

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }

    private static ItemStack item(String id) {
        var key = ResourceLocation.parse(id.contains(":") ? id : "mio_icif:" + id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key));
    }

    private static void place(ServerLevel level, BlockPos pos, String id, Direction facing) {
        BlockState state = block(id).defaultBlockState();
        var p = state.getBlock().getStateDefinition().getProperty("facing");
        if (p instanceof DirectionProperty d && d.getPossibleValues().contains(facing)) state = state.setValue(d, facing);
        level.setBlock(pos, state, 3);
    }

    private static void look(ServerPlayer sp, double x, double y, double z, float yaw, float pitch) {
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
        sp.teleportTo(sp.serverLevel(), x, y, z, yaw, pitch);
    }

    private static final BlockPos ARMORY = new BlockPos(20, -60, 12);

    /** GUI gallery mode: -Dsi.capture.gallery=id1,id2,... opens each machine GUI and screenshots it. */
    private static void gallery(String list) {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            sp.setGameMode(GameType.CREATIVE);
            look(sp, 0.5, -60, -3.5, 0, 0);
        });
        client(5, () -> Minecraft.getInstance().options.hideGui = false);
        String lang = System.getProperty("si.capture.galleryLang");   // 0.1.11.401
        if (lang != null) client(100, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.getLanguageManager().setSelected(lang);
            mc.options.languageCode = lang;
            mc.reloadResourcePacks();
        });
        if (lang != null) client(300, () -> { });
        // ALL: the registry is only populated once the game runs, so the shots are queued from a step
        if ("ALL".equals(list)) client(1, () -> galleryShots(allMenuBlocks()));
        else galleryShots(list.split(","));
    }

    /**
     * JEI review mode: -Dsi.capture.jei=ALL (or uid,uid,...) opens each SI JEI recipe category at GUI
     * scale 3 and screenshots it (tools/jei-capture.init.gradle).
     */
    private static void jeiGallery(String list) {
        if ("TRANSFER".equals(list)) {
            jeiTransferCheck();
            return;
        }
        server(40, sp -> {
            sp.serverLevel().setDayTime(6000);
            sp.setGameMode(GameType.CREATIVE);
            look(sp, 0.5, -60, -3.5, 0, 0);
        });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
        });
        // JEI builds its runtime after the world is joined
        until(600, () -> !JeiBridge.categories("mio_icif").isEmpty());
        client(20, () -> {
            List<ResourceLocation> uids = "ALL".equals(list)
                ? JeiBridge.categories("mio_icif")
                : Arrays.stream(list.split(",")).map(s -> ResourceLocation.parse(s.contains(":") ? s.strip() : "mio_icif:" + s.strip())).toList();
            for (var uid : uids) {
                client(2, () -> JeiBridge.showCategory(uid));
                shot(15, "jei/" + uid.getPath());
                client(1, () -> Minecraft.getInstance().setScreen(null));
            }
            client(10, () -> Minecraft.getInstance().stop());
        });
    }

    /**
     * -Dsi.capture.jei=TRANSFER (0.1.10.14): JEI's crafting "+" on a crafting table and on an Industrial
     * Workbench, with charged and empty batteries and with the right and an uncut turning blank. One line
     * per case goes to jei_transfer.txt ("ok" or the slots JEI finds missing).
     */
    private static void jeiTransferCheck() {
        BlockPos table = new BlockPos(2, -60, 0), bench = new BlockPos(-2, -60, 0);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            sp.setGameMode(GameType.CREATIVE);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 0);
            level.setBlock(table, Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
            level.setBlock(bench, block("producer/block_industrial_workbench").defaultBlockState(), 3);
        });
        until(600, () -> !JeiBridge.categories("mio_icif").isEmpty());
        transferCase(table, "shaped_8_batbox", true, false, false);
        transferCase(table, "shaped_8_batbox", false, false, false);
        transferCase(table, "shaped_9_mfe", true, false, false);
        transferCase(table, "shaped_350_laser_miner", true, false, false);
        transferCase(table, "shaped_350_laser_miner", true, true, false);
        transferCase(bench, "shaped_8_batbox", true, false, true);
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Gives the player one of each input of {@code recipe}, opens the menu at {@code at} and records JEI's verdict. */
    private static void transferCase(BlockPos at, String recipe, boolean charged, boolean uncutBlank, boolean hotbar) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mio_icif", recipe);
        server(5, sp -> {
            sp.closeContainer();
            sp.getInventory().clearContent();
            var holder = sp.serverLevel().getRecipeManager().byKey(id).orElse(null);
            if (holder == null) return;
            int slot = 0;
            for (var ingredient : holder.value().getIngredients()) {
                ItemStack[] options = ingredient.getItems();
                if (options.length == 0) continue;
                ItemStack stack = options[0].copyWithCount(1);
                if (uncutBlank && stack.getItem() instanceof LatheTurningBlanksItem) {
                    stack = new ItemStack(stack.getItem());
                }
                if (charged && stack.getItem() instanceof IBatteryItem) {
                    var items = MioIcifAPI.instance().getItemAPI();
                    items.setBatteryEnergy(stack, items.getBatteryCapacity(stack));
                }
                if (hotbar) sp.getInventory().setItem(slot++, stack);
                else sp.getInventory().add(stack);
            }
            var level = sp.serverLevel();
            if (level.getBlockState(at).is(Blocks.CRAFTING_TABLE)) {
                sp.openMenu(new SimpleMenuProvider((containerId, inventory, player) -> new CraftingMenu(
                    containerId, inventory, ContainerLevelAccess.create(level, at)), Component.literal("Crafting")));
            } else if (level.getBlockEntity(at) instanceof MenuProvider provider) {
                sp.openMenu(provider);
            }
        });
        client(10, () -> {
            var menu = Minecraft.getInstance().player.containerMenu;
            String line = recipe + (charged ? " charged" : " empty") + (uncutBlank ? " uncut-blank" : "") + (hotbar ? " hotbar" : "")
                + " in " + menu.getClass().getSimpleName() + ": "
                + JeiBridge.transferCheck(id) + "\n";
            try {
                Files.writeString(Path.of(OUT, "jei_transfer.txt"), line,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) { }
        });
    }

    private static void galleryShots(String[] ids) {
        for (int i = 0; i < ids.length; i++) {
            // 0.1.11.398: "id#page" opens a page of a screen with pages ("#card": the account of an ID card instead)
            String[] idAndPage = ids[i].strip().split("#");
            String id = idAndPage[0], page = idAndPage.length > 1 ? idAndPage[1] : "";
            BlockPos at = new BlockPos(i * 3, -60, 0);
            server(2, sp -> {
                var level = sp.serverLevel();
                level.setBlock(at, block(id).defaultBlockState(), 3);
                if (!page.isEmpty()) galleryScene(sp, level, at, page);
                if (level.getBlockEntity(at) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity() / 2);
                // 0.1.11.110: -Dsi.capture.galleryInput=item_id puts 32 of it in slot 0 (machines shot while working)
                String input = System.getProperty("si.capture.galleryInput");
                if (input != null && level.getBlockEntity(at) != null) {
                    var handler = level.getBlockEntity(at) instanceof AbstractProcessingMachineBlockEntity pm
                        ? pm.getItemHandler() : null;
                    var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(input));
                    if (handler instanceof IItemHandlerModifiable m) m.setStackInSlot(0, new ItemStack(item, 32));
                    // 0.1.11.115: -Dsi.capture.gallerySlot1=item_id puts one of it in slot 1 (the block cutter's blade)
                    String second = System.getProperty("si.capture.gallerySlot1");
                    if (second != null && handler instanceof IItemHandlerModifiable m2)
                        m2.setStackInSlot(1, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(second))));
                    if (level.getBlockEntity(at) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
                }
                // 0.1.11.401: -Dsi.capture.galleryNbt=file loads the SNBT of the file over the block entity's own saved values
                String nbt = System.getProperty("si.capture.galleryNbt");
                if (nbt != null && level.getBlockEntity(at) != null) try {
                    var saved = level.getBlockEntity(at).saveWithFullMetadata(level.registryAccess());
                    level.getBlockEntity(at).loadWithComponents(saved.merge(TagParser.parseTag(Files.readString(Path.of(nbt)))), level.registryAccess());
                } catch (CommandSyntaxException | IOException e) {
                    throw new IllegalArgumentException(nbt, e);
                }
                // 0.1.11.114: -Dsi.capture.galleryWater=mB fills the machine's tank with water
                Integer water = Integer.getInteger("si.capture.galleryWater");
                if (water != null) {
                    var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, at, null);
                    if (tank != null) tank.fill(new FluidStack(Fluids.WATER, water),
                        IFluidHandler.FluidAction.EXECUTE);
                }
                sp.teleportTo(level, at.getX() + 0.5, -60, at.getZ() - 2.5, 0, 20);
                var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
                level.getBlockState(at).useWithoutItem(level, sp, hit);
                level.sendBlockUpdated(at, level.getBlockState(at), level.getBlockState(at), 3);
                // 0.1.11.403: "#fluid" shows a reactor's fluid screen without its pressure vessel, "#scanner" what an OD scanner finds there
                if (page.equals("fluid") && level.getBlockEntity(at) instanceof mio_icif_nuclear_reactor_generator reactor)
                    sp.openMenu(new SimpleMenuProvider((menuId, inventory, player) ->
                        new FluidReactorMenu(menuId, inventory, reactor), reactor.getDisplayName()));
                if (page.equals("scanner")) {
                    String[] ores = {"iron_ore", "coal_ore", "copper_ore", "gold_ore", "diamond_ore", "redstone_ore", "lapis_ore", "emerald_ore",
                        "deepslate_iron_ore", "nether_quartz_ore", "deepslate_gold_ore", "deepslate_coal_ore"};
                    for (int k = 0; k < 60; k++)
                        level.setBlock(at.offset(k % 7 - 3, -2, k / 7 - 6), BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(ores[k % (1 + k % 12)])).defaultBlockState(), 3);
                    ItemStack scanner = item("item_tool_od_scanner");
                    sp.setItemInHand(InteractionHand.MAIN_HAND, scanner);
                    scanner.use(level, sp, InteractionHand.MAIN_HAND);
                }
                // 0.1.11.401: a block that opens its menu only from useItemOn (the industrial workbench)
                if (sp.containerMenu == sp.inventoryMenu && level.getBlockEntity(at) instanceof MenuProvider menu) sp.openMenu(menu);
            });
            if (!page.isEmpty()) client(10, () -> galleryPage(page));
            client(Integer.getInteger("si.capture.galleryWait", 20), () -> { });   // 0.1.11.110: longer wait on request
            client(1, CaptureDirector::pointerAway);
            shot(1, "gallery/" + id.replace('/', '_') + (page.isEmpty() ? "" : "_" + page));
            server(1, ServerPlayer::closeContainer);
        }
        client(10, () -> {
            // 0.1.11.409: the purple-black check after everything was drawn (scene texture_sweep, or -Dsi.capture.textureReport)
            if (Boolean.getBoolean("si.capture.textureReport") || "texture_sweep".equals(System.getProperty("si.capture.scene")))
                TextureSweep.report(OUT);
            Minecraft.getInstance().stop();
        });
    }

    /** What the page needs to have something to show: an owner, ID cards, or a small grid behind the Energy Terminal. */
    private static void galleryScene(ServerPlayer sp, ServerLevel level, BlockPos at, String page) {
        level.getBlockState(at).getBlock().setPlacedBy(level, at, level.getBlockState(at), sp, ItemStack.EMPTY);
        if (page.startsWith("card") || page.equals("5")) {
            sp.getInventory().setItem(8, new ItemStack(mio_icif_normal.ID_CARD.get(), 16));
            for (String name : List.of("Steve", "Alexandria_Long"))
                IdCards.issue(sp, new GameProfile(
                    UUIDUtil.createOfflinePlayerUUID(name), name), 2, 30);
            sp.getInventory().setItem(0, IdCards.writePersonal(sp));
            sp.getInventory().selected = 0;
            sp.connection.send(new ClientboundSetCarriedItemPacket(0));
        }
        if (!page.startsWith("scada") && !page.equals("protection")) return;
        for (int z = 1; z <= 7; z++) place(level, at.south(z), z == 4 ? "wiring/block_eu_breaker_cable" : "wiring/cable/block_cable", Direction.NORTH);
        place(level, at.offset(1, 0, 2), "wiring/block_cesu", Direction.WEST);
        place(level, at.offset(1, 0, 6), "producer/block_powder_elc", Direction.NORTH);
        place(level, at.offset(-1, 0, 6), "producer/block_compressor_elc", Direction.NORTH);
        place(level, at.offset(1, 0, 3), "generator/block_creative_generator", Direction.NORTH);
        if (level.getBlockEntity(at.offset(1, 0, 2)) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity() / 2);
    }

    /** Puts the pointer in the corner, away from the elements with a tooltip. */
    private static void pointerAway() {
        try {
            for (String axis : List.of("xpos", "ypos")) {
                var f = MouseHandler.class.getDeclaredField(axis);
                f.setAccessible(true);
                f.setDouble(Minecraft.getInstance().mouseHandler, 1);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Turns the open screen to {@code page}; the Trade Terminal gets two orders and a name on its list, so its pages are not empty. */
    private static void galleryPage(String page) {
        var mc = Minecraft.getInstance();
        if (page.startsWith("card")) {
            mc.setScreen(new IdCardScreen());
            page = page.substring(4);
        }
        if (page.equals("protection")) {
            ProtectionSettingsScreen.open(mc.player.blockPosition().south(7));
            return;
        }
        if (page.startsWith("scada") && mc.screen instanceof EnergyTerminalScreen s) {
            mc.setScreen(new GridScadaScreen(s.getMenu(), mc.player.getInventory(), s.getTitle()));
            page = page.substring(5);
        }
        if (mc.screen instanceof TradeTerminalScreen) {
            for (int i = 0; i < 2; i++)
                PacketDistributor.sendToServer(new TerminalPackets.TAction(
                    TerminalPackets.ORDER_SET, -1, "minecraft:wheat", 64, 20, 4 + i));
            PacketDistributor.sendToServer(new TerminalPackets.TAction(
                TerminalPackets.ACCESS_SET, 0, "Steve", 2, 0, 0));
        }
        try {
            Object owner = mc.screen;
            Field tab;
            try {
                tab = owner.getClass().getDeclaredField("tab");
            } catch (NoSuchFieldException e) {
                var panel = owner.getClass().getDeclaredField("panel");
                panel.setAccessible(true);
                owner = panel.get(owner);
                tab = owner.getClass().getDeclaredField("tab");
            }
            tab.setAccessible(true);
            tab.setInt(owner, Integer.parseInt(page));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Every SI block whose block entity opens a menu (GUI review gallery). */
    private static String[] allMenuBlocks() {
        List<String> out = new ArrayList<>();
        for (var e : BuiltInRegistries.BLOCK.entrySet()) {
            var key = e.getKey().location();
            if (!key.getNamespace().equals("mio_icif") || !(e.getValue() instanceof EntityBlock eb)) continue;
            try {
                var be = eb.newBlockEntity(BlockPos.ZERO, e.getValue().defaultBlockState());
                if (be instanceof MenuProvider) out.add(key.getPath());
            } catch (RuntimeException ignored) { }
        }
        Collections.sort(out);
        return out.toArray(String[]::new);
    }

    /** Scene mode: -Dsi.capture.scene=1 shoots the mining-laser poses and the Matrix Core towers in action. */
    private static void scene() {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            ItemStack laser = item("item_tool_laser_miner");
            if (laser.getItem() instanceof IBatteryItem b) b.setEnergy(laser, b.getMaxEnergy(laser));
            sp.setItemInHand(InteractionHand.MAIN_HAND, laser);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -60, 0.5, 180, 0);
        });
        client(5, () -> { Minecraft.getInstance().options.hideGui = false; Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        shot(40, "scene/laser_fp_idle");
        server(1, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
        shot(2, "scene/laser_fp_fire");
        client(20, () -> { Minecraft.getInstance().options.hideGui = true; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(60, "scene/laser_tp_lowready");
        server(1, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
        shot(1, "scene/laser_tp_fire");
        shot(5, "scene/laser_tp_aim");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        server(1, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
        shot(2, "scene/laser_tp_back_fire");
        // side view of a bolt in flight (spawned crossing the view)
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        server(5, sp -> {
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            look(sp, 0.5, -60, 0.5, 180, 0);
        });
        for (int k = 0; k < 2; k++) {
            server(10, sp -> {
                var type = mio_icif_laser_miner.LASER_BULLET_ENTITY;
                var bolt = type.create(sp.serverLevel());
                if (bolt == null) return;
                bolt.setPos(-5, -58.4, -4);
                bolt.shoot(1, 0, 0, 1.2F, 0);
                sp.serverLevel().addFreshEntity(bolt);
            });
            shot(4, "scene/laser_side_" + k);
        }
        // ---- Matrix Core Lightning Towers vs. a pair of zombies
        server(10, sp -> {
            var level = sp.serverLevel();
            level.getServer().getWorldData().setDifficulty(Difficulty.NORMAL);
            place(level, new BlockPos(20, -60, 20), "producer/block_laser_defense_tower", Direction.NORTH);
            place(level, new BlockPos(24, -60, 20), "producer/block_sky_patrol_laser_tower", Direction.NORTH);
            for (var at : new BlockPos[]{new BlockPos(20, -60, 20), new BlockPos(24, -60, 20)})
                if (level.getBlockEntity(at) instanceof mio_icif_laser_tower tower) tower.getEnergyStorageInternal().setStored(400_000);
            for (int i = 0; i < 3; i++) {
                var z = EntityType.ZOMBIE.create(level);
                if (z == null) continue;
                z.moveTo(17.5 + i * 4, -60, 25.5, 180, 0);
                z.setNoAi(true);
                z.setHealth(z.getMaxHealth());
                z.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2000, 4));
                level.addFreshEntity(z);
            }
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            look(sp, 22.5, -58.6, 15.2, 0, 18);
        });
        client(2, () -> { Minecraft.getInstance().options.hideGui = true; Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        shot(40, "scene/tower_idle");
        for (int i = 0; i < 8; i++) shot(3, String.format("scene/tower_fire_%02d", i));
        server(1, sp -> look(sp, 21.2, -59.3, 18.3, -20, 25));
        for (int i = 0; i < 6; i++) shot(3, String.format("scene/tower_close_%02d", i));
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 2 (-Dsi.capture.scene=2): scanner GUI, tuning sliders, reactor liquid cooling, new item models. */
    private static void scene2() {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            String[] ores = {"minecraft:iron_ore", "minecraft:coal_ore", "minecraft:copper_ore", "minecraft:gold_ore", "minecraft:diamond_ore",
                "minecraft:redstone_ore", "minecraft:lapis_ore", "minecraft:emerald_ore", "minecraft:deepslate_iron_ore", "minecraft:nether_quartz_ore"};
            for (int i = 0; i < 60; i++) {
                var b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(ores[i % ores.length]));
                level.setBlock(new BlockPos(-3 + i % 7, -62, -3 + i / 7), b.defaultBlockState(), 3);
            }
            sp.teleportTo(level, 0.5, -60, 0.5, 180, 30);
            ItemStack scanner = item("item_tool_od_scanner");
            sp.setItemInHand(InteractionHand.MAIN_HAND, scanner);
        });
        client(5, () -> Minecraft.getInstance().options.hideGui = false);
        server(5, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
        shot(30, "scene2/od_scanner_gui");
        server(1, ServerPlayer::closeContainer);
        // tachyon tuning sliders
        server(10, sp -> {
            ItemStack gun = item("item_tool_tachyon_disruptor");
            if (gun.getItem() instanceof IBatteryItem b) b.setEnergy(gun, b.getMaxEnergy(gun));
            if (gun.getItem() instanceof ITunableItem t) {
                ITunableItem.set(gun, t.spec(gun, "output"), 150);
                ITunableItem.set(gun, t.spec(gun, "multi"), 2);
                ITunableItem.set(gun, t.spec(gun, "true_damage"), 50);
            }
            sp.setItemInHand(InteractionHand.MAIN_HAND, gun);
        });
        client(10, () -> Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features().select("mainhand")));
        shot(15, "scene2/tachyon_tuning");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        server(2, sp -> sp.setItemInHand(InteractionHand.MAIN_HAND, item("item_trinket_life_support_ring")));
        client(10, () -> Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features().select("mainhand")));
        shot(15, "scene2/ring_tuning");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        // held models: tachyon (third person) and the light generator with a visible light marker
        server(2, sp -> {
            ItemStack gun = item("item_tool_tachyon_disruptor");
            sp.setItemInHand(InteractionHand.MAIN_HAND, gun);
            sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 180, 0);
        });
        client(5, () -> { Minecraft.getInstance().options.hideGui = true; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(30, "scene2/tachyon_held");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        shot(10, "scene2/tachyon_fp");
        server(1, sp -> {
            sp.setItemInHand(InteractionHand.MAIN_HAND, item("item_electric_lighter"));
            sp.serverLevel().setBlock(new BlockPos(0, -59, -2), block("block_electric_light").defaultBlockState(), 3);
            sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 180, 15);
        });
        shot(20, "scene2/lighter_fp");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(10, "scene2/lighter_held");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 3 (0.1.7.22): armour burst purge + segmented assembly, console Armory and Energy sections. */
    private static void scene3() {
        BlockPos armoryAt = new BlockPos(8, -60, 12), showcaseAt = new BlockPos(-4, -60, 4);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[][] suits = {
                    {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                        new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.SHIELD)},
                    {new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.GOLDEN_CHESTPLATE), ItemStack.EMPTY, new ItemStack(Items.GOLDEN_BOOTS), ItemStack.EMPTY, ItemStack.EMPTY}};
                for (int st = 0; st < suits.length; st++)
                    for (int c = 0; c < 6; c++)
                        if (!suits[st][c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), suits[st][c], false);
                armory.rename(sp, 0, "Diamond Mk.II");
                armory.rename(sp, 1, "Parade Gold");
            }
            level.setBlock(showcaseAt, block("producer/block_armor_showcase").defaultBlockState()
                .setValue(ArmorShowcaseBlock.FACING, Direction.EAST), 3);
            var hit = new BlockHitResult(Vec3.atCenterOf(showcaseAt), Direction.UP, showcaseAt, false);
            for (ItemStack stack : new ItemStack[]{new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE),
                    new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS)}) {
                sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
                level.getBlockState(showcaseAt).useItemOn(sp.getMainHandItem(), level, sp, InteractionHand.MAIN_HAND, hit);
            }
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
            remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), armoryAt));
            if (!ArmorFeatureSlots.write(sp, "curio:charm:0", remote)) sp.getInventory().add(remote);
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 0);
            sp.setYBodyRot(0);
            sp.setYHeadRot(0);
        });
        // console: Armory section (Curios-worn remote, suits + showcase)
        client(20, () -> { Minecraft.getInstance().options.hideGui = false;
            Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()
                .tab(mio_icif_gui_armor_features.TAB_ARMORY)); });
        shot(40, "scene3/console_armory");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        // burst purge + exchange with the showcase, then segmented assembly
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        server(5, sp -> ArmoryRemoteService.handle(sp,
            ArmoryRemoteService.SHOWCASE, 0));
        for (int f = 0; f < 45; f++) shot(1, String.format("scene3/burst/f%03d", f));
        for (int f = 0; f < 70; f++) shot(2, String.format("scene3/assembly/f%03d", f));
        shot(20, "scene3/after_exchange");
        // summon the Armory suit (netherite bursts off and flies home to the Armory)
        server(5, sp -> ArmoryRemoteService.handle(sp,
            ArmoryRemoteService.SUMMON, 0));
        for (int f = 0; f < 60; f++) shot(2, String.format("scene3/summon/f%03d", f));
        client(40, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; });
        // energy statistics: electric suit with features on, a crystal belt charging it
        server(5, sp -> {
            sp.setGameMode(GameType.SURVIVAL);
            String[][] suit = {{"HEAD", "armor/item_armor_quantum_helmet"}, {"CHEST", "armor/item_armor_quantum_chestplate"},
                {"LEGS", "armor/item_armor_quantum_leggings"}, {"FEET", "armor/item_armor_nano_boots"}};
            for (String[] p : suit) {
                ItemStack st = item(p[1]);
                if (st.getItem() instanceof IBatteryItem b) b.setEnergy(st, b.getMaxEnergy(st) * 3 / 5);
                for (var f : ArmorFeatures.features(st))
                    if (!f.isMode() && !ArmorFeatures.isEnabled(st, f.featureKey()))
                        ArmorFeatures.toggle(st, f.featureKey());
                sp.setItemSlot(EquipmentSlot.valueOf(p[0]), st);
            }
            ItemStack belt = item("item_trinket_energy_crystal_belt");
            if (belt.getItem() instanceof IBatteryItem b) b.setEnergy(belt, b.getMaxEnergy(belt) / 2);
            ArmorFeatureSlots.write(sp, "curio:belt:0", belt);
            ItemStack laser = item("item_tool_laser_miner");
            if (laser.getItem() instanceof IBatteryItem b) b.setEnergy(laser, b.getMaxEnergy(laser) / 3);
            sp.setItemInHand(InteractionHand.MAIN_HAND, laser);
            sp.setSprinting(true);
        });
        client(160, () -> Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()
            .tab(mio_icif_gui_armor_features.TAB_ENERGY)));
        shot(30, "scene3/console_energy");
        client(2, () -> Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()));
        shot(10, "scene3/console_equip");
        // refined machine models: status slits / indicator LEDs (running = glowing), by night and by day
        client(2, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.hideGui = true; });
        server(5, sp -> {
            var level = sp.serverLevel();
            sp.setGameMode(GameType.CREATIVE);
            String[] ids = {"producer/block_compressor_elc", "producer/block_furnace_elc", "generator/block_geo_generator", "wiring/block_mfsu",
                "producer/block_replicator_elc", "generator/block_solar_generator", "producer/block_powder_elc", "kugenerator/block_wind_kinetic_generator"};
            for (int i = 0; i < ids.length; i++) {
                BlockPos at = new BlockPos(-30 + i, -60, 40);
                place(level, at, ids[i], Direction.NORTH);
                BlockState st = level.getBlockState(at);
                var lit = st.getBlock().getStateDefinition().getProperty("lit");
                if (lit instanceof BooleanProperty b && i % 2 == 0) {
                    level.setBlock(at, st.setValue(b, true), 3);
                    level.removeBlockEntity(at);          // display piece: keep the running look without a ticking machine
                }
            }
            level.setDayTime(18000);
            look(sp, -26.0, -59.4, 37.4, 0, 12);
        });
        shot(40, "scene3/machines_night");
        server(1, sp -> sp.serverLevel().setDayTime(6000));
        shot(20, "scene3/machines_day");
        // energy terminal on a live network: generators (nameplate vs actual), consumers, storage
        BlockPos term = new BlockPos(-30, -60, 61);
        server(5, sp -> {
            var level = sp.serverLevel();
            for (int x = -30; x <= -20; x++) place(level, new BlockPos(x, -60, 60), "wiring/cable/block_cable", Direction.NORTH);
            place(level, term, "wiring/block_energy_terminal", Direction.NORTH);
            place(level, new BlockPos(-29, -60, 59), "generator/block_geo_generator", Direction.NORTH);
            for (int x = -28; x <= -26; x++) place(level, new BlockPos(x, -60, 59), "generator/block_solar_generator", Direction.NORTH);
            place(level, new BlockPos(-25, -60, 59), "wiring/block_mfsu", Direction.NORTH);
            String[] users = {"producer/block_furnace_elc", "producer/block_furnace_elc", "producer/block_powder_elc", "producer/block_compressor_elc", "producer/block_extractor_elc"};
            for (int i = 0; i < users.length; i++) {
                BlockPos at = new BlockPos(-24 + i, -60, 59);
                place(level, at, users[i], Direction.NORTH);
                var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
                if (handler != null) handler.insertItem(0, new ItemStack(i < 2 ? Items.CACTUS : Items.COBBLESTONE, 64), false);
            }
            level.setDayTime(6000);
            look(sp, -25.5, -59, 63.5, 180, 30);
        });
        server(240, sp -> {
            var level = sp.serverLevel();
            var hit = new BlockHitResult(Vec3.atCenterOf(term), Direction.SOUTH, term, false);
            level.getBlockState(term).useWithoutItem(level, sp, hit);
        });
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        shot(60, "scene3/energy_terminal_live");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 4 (0.1.7.23): machine item icons in the inventory (no corner badge). */
    private static void scene4() {
        server(40, sp -> {
            sp.setGameMode(GameType.SURVIVAL);
            String[] ids = {"producer/block_compressor_elc", "producer/block_powder_elc", "producer/block_extractor_elc", "producer/block_furnace_elc",
                "producer/block_induction_elc", "producer/block_recycler_elc", "producer/block_canner_elc", "producer/block_centrifuge_elc",
                "producer/block_magnetizer_elc", "producer/block_metal_former", "producer/block_replicator_elc", "producer/block_scanner_elc",
                "producer/block_pump_elc", "producer/block_miner_elc", "producer/block_teleporter_elc", "producer/block_tesla",
                "generator/block_generator", "generator/block_geo_generator", "generator/block_solar_generator", "generator/block_wind_generator",
                "generator/block_water_generator", "generator/block_nuclear_reactor_generator", "wiring/block_bat_box", "wiring/block_mfe",
                "wiring/block_mfsu", "wiring/transformer_lv_mv", "wiring/block_energy_terminal", "kugenerator/block_wind_kinetic_generator",
                "hugenerator/block_solid_heat_generator", "producer/block_armory", "producer/block_laser_defense_tower", "producer/block_matter_elc",
                "producer/block_washer_elc", "producer/block_electrolyzer_elc", "generator/block_rt_generator", "reactor/block_reactor_chamber"};
            for (int i = 0; i < ids.length && i < 36; i++) sp.getInventory().setItem(i, item(ids[i]));
        });
        client(20, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false;
            mc.setScreen(new InventoryScreen(mc.player)); });
        shot(30, "scene4/inventory_icons");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 5 (0.1.7.24): status lamps (green / blinking amber / red / dark) and the redesigned machine fronts. */
    private static void scene5() {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            // row 1: four furnaces, one per lamp state
            for (int i = 0; i < 4; i++) {
                BlockPos at = new BlockPos(i, -60, 4);
                place(level, at, "producer/block_furnace_elc", Direction.NORTH);
                var items = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
                if (items != null && (i == 0 || i == 1)) items.insertItem(0, new ItemStack(Items.CACTUS, 64), false);
                if (level.getBlockEntity(at) instanceof AbstractEnergyBlockEntity e)
                    e.getEnergyStorageInternal().setStored(i == 0 || i == 2 ? e.getEnergyStorageInternal().getCapacity() : 0);
            }
            // row 2: machine fronts
            String[] ids = {"producer/block_compressor_elc", "producer/block_powder_elc", "producer/block_extractor_elc", "producer/block_centrifuge_elc",
                "producer/block_induction_elc", "producer/block_canner_elc", "producer/block_recycler_elc", "producer/block_electrolyzer_elc",
                "producer/block_washer_elc", "producer/block_metal_former", "producer/block_block_cutter", "producer/block_magnetizer",
                "generator/block_geo_generator", "generator/block_solar_generator", "kugenerator/block_wind_kinetic_generator", "wiring/block_mfsu"};
            for (int i = 0; i < ids.length; i++) place(level, new BlockPos(-6 + i, -60, 9), ids[i], Direction.NORTH);
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            look(sp, 1.5, -59.9, 1.2, 0, 8);
        });
        for (int k = 0; k < 6; k++) server(k == 0 ? 40 : 1, sp -> {
            for (int i = 0; i < 4; i += 2) if (sp.serverLevel().getBlockEntity(new BlockPos(i, -60, 4)) instanceof AbstractEnergyBlockEntity e)
                e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
        });
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        shot(2, "scene5/lamps_a");
        shot(8, "scene5/lamps_b");
        server(1, sp -> sp.serverLevel().setDayTime(18000));
        shot(20, "scene5/lamps_night_a");
        shot(8, "scene5/lamps_night_b");
        server(1, sp -> { sp.serverLevel().setDayTime(6000); look(sp, 1.5, -59.7, 4.3, 0, 6); });
        shot(20, "scene5/fronts_row");
        server(1, sp -> look(sp, -2.5, -59.6, 7.0, 0, 8));
        shot(15, "scene5/fronts_left");
        server(1, sp -> look(sp, 5.5, -59.6, 7.0, 0, 8));
        shot(15, "scene5/fronts_right");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 6 (0.1.7.25): inventory crash check, terminal global mode, detector GUI + HUD, physical fronts, suits, appearance tab, classic look. */
    private static void scene6() {
        BlockPos terminal = new BlockPos(2, -60, 7), suitAt = new BlockPos(30, -60, 30);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            // MV storage -> MV cable -> LV/MV transformer -> LV cable -> machines; terminal on the MV side
            place(level, new BlockPos(0, -60, 6), "wiring/block_cesu", Direction.EAST);   // 128 EU packets: MV cable
            for (int x = 1; x <= 3; x++) place(level, new BlockPos(x, -60, 6), "wiring/cable/block_cable", Direction.NORTH);
            place(level, new BlockPos(4, -60, 6), "wiring/transformer_lv_mv", Direction.WEST);
            for (int x = 5; x <= 7; x++) place(level, new BlockPos(x, -60, 6), "wiring/cable/block_tin_cable", Direction.NORTH);
            place(level, new BlockPos(8, -60, 6), "producer/block_powder_elc", Direction.NORTH);
            place(level, new BlockPos(6, -60, 7), "producer/block_furnace_elc", Direction.NORTH);
            place(level, new BlockPos(5, -60, 5), "producer/block_compressor_elc", Direction.NORTH);
            place(level, terminal, "wiring/block_energy_terminal", Direction.SOUTH);
            var mac = level.getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(8, -60, 6), null);
            if (mac != null) mac.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
            var fur = level.getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(6, -60, 7), null);
            if (fur != null) fur.insertItem(0, new ItemStack(Items.CACTUS, 64), false);
            // physical fronts: storage sockets, kinetic shafts, heat ports
            String[] fronts = {"wiring/block_bat_box", "wiring/block_cesu", "wiring/block_mfe", "wiring/block_mfsu",
                "kugenerator/block_kinetic_generator_elc", "kugenerator/block_stirling_kinetic_generator", "kugenerator/block_wind_kinetic_generator",
                "kugenerator/block_water_kinetic_generator", "hugenerator/block_solid_heat_generator", "hugenerator/block_fluid_heat_generator",
                "hugenerator/block_rt_heat_generator", "hugenerator/block_heat_generator_elc"};
            for (int i = 0; i < fronts.length; i++) place(level, new BlockPos(-4 + i, -60, 14), fronts[i], Direction.NORTH);
            sp.getInventory().setItem(0, item("item_tool_meter"));
            sp.getInventory().selected = 0;
            look(sp, 3.5, -59, 1.5, 0, 25);
        });
        for (int k = 0; k < 120; k++) server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(new BlockPos(0, -60, 6)) instanceof AbstractEnergyBlockEntity e)
                e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
        });
        // 1) inventory screens (crashed before: AreaPreview queried InventoryMenu#getType)
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false;
            mc.setScreen(new InventoryScreen(mc.player)); });
        shot(20, "scene6/inventory_survival");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        server(2, sp -> sp.setGameMode(GameType.CREATIVE));
        client(10, () -> { Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true)); });
        shot(20, "scene6/inventory_creative");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        // 2) energy terminal: local, then global across the transformer
        server(5, sp -> {
            var level = sp.serverLevel();
            var hit = new BlockHitResult(Vec3.atCenterOf(terminal), Direction.NORTH, terminal, false);
            level.getBlockState(terminal).useWithoutItem(level, sp, hit);
        });
        shot(50, "scene6/terminal_local");
        server(1, sp -> sp.containerMenu.clickMenuButton(sp, 1));
        shot(50, "scene6/terminal_global");
        server(1, sp -> { sp.containerMenu.clickMenuButton(sp, 0); sp.closeContainer(); });
        // 3) voltage detector GUI on a bare LV cable
        server(5, sp -> {
            BlockPos cable = new BlockPos(6, -60, 6);
            var hit = new BlockHitResult(Vec3.atCenterOf(cable), Direction.UP, cable, false);
            sp.getMainHandItem().onItemUseFirst(new UseOnContext(sp, InteractionHand.MAIN_HAND, hit));
        });
        shot(80, "scene6/meter_cable");
        server(1, ServerPlayer::closeContainer);
        // 4) smart HUD: holding the detector and aiming at the MV cable
        server(5, sp -> look(sp, 2.5, -60, 5.0, 0, 37));
        shot(40, "scene6/hud_cable");
        server(1, sp -> look(sp, 4.5, -60, 5.0, 0, 37));
        shot(30, "scene6/hud_transformer");
        // 5) physical fronts
        client(1, () -> Minecraft.getInstance().options.hideGui = true);
        server(1, sp -> look(sp, 1.5, -59.4, 10.8, 0, 6));
        shot(25, "scene6/fronts_physical");
        // 6) suits: nano on the player, quantum on an armour stand
        server(1, sp -> {
            var level = sp.serverLevel();
            sp.setItemSlot(EquipmentSlot.HEAD, item("armor/item_armor_nano_helmet"));
            sp.setItemSlot(EquipmentSlot.CHEST, item("armor/item_armor_nano_chestplate"));
            sp.setItemSlot(EquipmentSlot.LEGS, item("armor/item_armor_nano_leggings"));
            sp.setItemSlot(EquipmentSlot.FEET, item("armor/item_armor_nano_boots"));
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var stand = new ArmorStand(level, suitAt.getX() + 1.6, suitAt.getY(), suitAt.getZ() + 0.5);
            stand.moveTo(suitAt.getX() + 1.6, suitAt.getY(), suitAt.getZ() + 0.5, 180, 0);
            stand.setYHeadRot(180); stand.setYBodyRot(180);
            stand.setItemSlot(EquipmentSlot.HEAD, item("armor/item_armor_quantum_helmet"));
            stand.setItemSlot(EquipmentSlot.CHEST, item("armor/item_armor_quantum_chestplate"));
            stand.setItemSlot(EquipmentSlot.LEGS, item("armor/item_armor_quantum_leggings"));
            stand.setItemSlot(EquipmentSlot.FEET, item("armor/item_armor_quantum_boots"));
            try { var m = ArmorStand.class.getDeclaredMethod("setShowArms", boolean.class); m.setAccessible(true); m.invoke(stand, true); } catch (ReflectiveOperationException ignored) { }
            level.addFreshEntity(stand);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.teleportTo(level, suitAt.getX() + 0.5, suitAt.getY(), suitAt.getZ() + 0.5, 180, 10);
            sp.setYBodyRot(180); sp.setYHeadRot(180);
        });
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(40, "scene6/suits_front_day");
        server(1, sp -> sp.serverLevel().setDayTime(18000));
        shot(30, "scene6/suits_front_night");
        server(1, sp -> { sp.teleportTo(sp.serverLevel(), suitAt.getX() + 0.5, suitAt.getY(), suitAt.getZ() + 0.5, 0, 10); sp.setYBodyRot(0); sp.setYHeadRot(0); });
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        shot(30, "scene6/suits_back_night");
        server(1, sp -> { sp.serverLevel().setDayTime(6000); sp.teleportTo(sp.serverLevel(), suitAt.getX() + 0.5, suitAt.getY(), suitAt.getZ() + 0.5, 210, 5);
            sp.setYBodyRot(210); sp.setYHeadRot(210); });
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(30, "scene6/suits_angle_day");
        // 7) Equipment Console appearance tab
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setScreen(new mio_icif_gui_armor_features()
                .tab(mio_icif_gui_armor_features.TAB_APPEARANCE)); });
        shot(30, "scene6/console_appearance");
        // 8) classic look: fronts + suits + icons (0.1.10.24: the only look; the experimental pack and its switch are gone)
        shot(20, "scene6/console_appearance_classic");
        client(2, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.options.hideGui = true; });
        server(1, sp -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); look(sp, 1.5, -59.4, 10.8, 0, 6); });
        shot(25, "scene6/classic_fronts");
        server(1, sp -> look(sp, 3.5, -59.0, 2.8, 0, 20));
        shot(20, "scene6/classic_network");
        server(1, sp -> { sp.getAbilities().flying = false; sp.onUpdateAbilities();
            sp.teleportTo(sp.serverLevel(), suitAt.getX() + 0.5, suitAt.getY(), suitAt.getZ() + 0.5, 210, 5); sp.setYBodyRot(210); sp.setYHeadRot(210); });
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(30, "scene6/classic_suits");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        server(1, sp -> { sp.setGameMode(GameType.SURVIVAL);
            String[] ids = {"producer/block_compressor_elc", "producer/block_powder_elc", "producer/block_furnace_elc", "wiring/block_mfsu",
                "wiring/block_bat_box", "kugenerator/block_wind_kinetic_generator", "hugenerator/block_solid_heat_generator", "generator/block_geo_generator", "wiring/transformer_lv_mv"};
            for (int i = 0; i < ids.length; i++) sp.getInventory().setItem(9 + i, item(ids[i])); });
        client(10, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false;
            mc.setScreen(new InventoryScreen(mc.player)); });
        shot(20, "scene6/classic_icons");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 7 (0.1.7.26): items with the supplied replacement textures, classic suits restored. */
    private static void scene7() {
        String[] ids = {
            "item_electric_fishing_rod",
            "item_electric_wireless_manager",
            "item_geomagnetic_detector",
            "item_rocket",
            "item_tool_advanced_electric_rifle",
            "item_tool_cutter",
            "item_tool_diamond_driller",
            "item_tool_electric_plasma_gun",
            "item_tool_electric_rifle",
            "item_tool_hammer",
            "item_tool_iridium_driller",
            "item_tool_iron_chainsaw",
            "item_tool_iron_driller",
            "item_tool_meter",
            "item_tool_od_scanner",
            "item_tool_ov_scanner",
            "item_tool_plasma_air_cannon",
            "item_tool_power_unit",
            "item_tool_power_unit_small",
            "item_tool_rocket_launcher",
            "item_tool_tactical_laser_rifle",
            "item_tool_treetap_elc",
            "item_tool_windmeter",
            "item_tool_wooden_treetap",
            "item_tool_wrench",
            "item_tool_wrench_elc",
            "item_trinket_energy_crystal_belt",
            "item_trinket_flight_ring",
            "item_trinket_lapotron_crystal_belt",
            "item_trinket_life_support_ring",
            "item_trinket_life_support_ring/item_trinket_life_support_ring_1",
            "item_trinket_life_support_ring/item_trinket_life_support_ring_2",
            "item_trinket_life_support_ring/item_trinket_life_support_ring_3",
            "item_trinket_life_support_ring/item_trinket_life_support_ring_4",
            "reactor/item_reactor_isotope_rod",
            "resource/item_adviron_casing",
            "resource/item_adviron_denseplate",
            "resource/item_adviron_ingot",
            "resource/item_adviron_plate",
            "resource/item_ash",
            "resource/item_bronze_casing",
            "resource/item_bronze_denseplate",
            "resource/item_bronze_dust_small",
            "resource/item_bronze_plate",
            "resource/item_copper_casing",
            "resource/item_copper_denseplate",
            "resource/item_copper_nugget",
            "resource/item_copper_ore_crushed",
            "resource/item_copper_ore_crushed_purified",
            "resource/item_copper_plate",
            "resource/item_gold_ore_crushed",
            "resource/item_gold_ore_crushed_purified",
            "resource/item_golden_casing",
            "resource/item_golden_denseplate",
            "resource/item_golden_plate",
            "resource/item_ingot_bronze",
            "resource/item_ingot_tin",
            "resource/item_iron_casing",
            "resource/item_iron_denseplate",
            "resource/item_iron_ore_crushed",
            "resource/item_iron_ore_crushed_purified",
            "resource/item_iron_plate",
            "resource/item_lapi_denseplate",
            "resource/item_lapi_plate",
            "resource/item_lead_casing",
            "resource/item_lead_denseplate",
            "resource/item_lead_ingot",
            "resource/item_lead_nugget",
            "resource/item_lead_ore_crushed",
            "resource/item_lead_ore_crushed_purified",
            "resource/item_lead_plate",
            "resource/item_niobium_casing",
            "resource/item_niobium_denseplate",
            "resource/item_niobium_ingot",
            "resource/item_niobium_ore_crushed",
            "resource/item_niobium_ore_crushed_purified",
            "resource/item_niobium_plate",
            "resource/item_niobium_titanium_ingot",
            "resource/item_niobium_titanium_plate",
            "resource/item_obsidian_denseplate",
            "resource/item_obsidian_dust_small",
            "resource/item_obsidian_plate",
            "resource/item_raw_lead_ore",
            "resource/item_raw_niobium_ore",
            "resource/item_raw_silver_ore",
            "resource/item_raw_tin_ore",
            "resource/item_raw_titanium_ore",
            "resource/item_silver_casing",
            "resource/item_silver_ingot",
            "resource/item_silver_ore_crushed",
            "resource/item_silver_ore_crushed_purified",
            "resource/item_tin_casing",
            "resource/item_tin_denseplate",
            "resource/item_tin_dust_small",
            "resource/item_tin_nugget",
            "resource/item_tin_ore_crushed",
            "resource/item_tin_ore_crushed_purified",
            "resource/item_tin_plate",
            "resource/item_titanium_casing",
            "resource/item_titanium_denseplate",
            "resource/item_titanium_ingot",
            "resource/item_titanium_nugget",
            "resource/item_titanium_ore_crushed",
            "resource/item_titanium_ore_crushed_purified",
            "resource/item_titanium_plate"};
        BlockPos suitAt = new BlockPos(30, -60, 30);
        for (int page = 0; page * 36 < ids.length; page++) {
            int from = page * 36;
            server(page == 0 ? 40 : 2, sp -> {
                sp.setGameMode(GameType.SURVIVAL);
                sp.getInventory().clearContent();
                for (int i = 0; i < 36 && from + i < ids.length; i++) sp.getInventory().setItem(i, item(ids[from + i]));
            });
            client(10, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false;
                mc.setScreen(new InventoryScreen(mc.player)); });
            String name = "scene7/items_" + page;
            shot(20, name);
            client(2, () -> Minecraft.getInstance().setScreen(null));
        }
        server(1, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            sp.getInventory().clearContent();
            sp.setItemSlot(EquipmentSlot.HEAD, item("armor/item_armor_nano_helmet"));
            sp.setItemSlot(EquipmentSlot.CHEST, item("armor/item_armor_nano_chestplate"));
            sp.setItemSlot(EquipmentSlot.LEGS, item("armor/item_armor_nano_leggings"));
            sp.setItemSlot(EquipmentSlot.FEET, item("armor/item_armor_nano_boots"));
            var stand = new ArmorStand(level, suitAt.getX() + 1.6, suitAt.getY(), suitAt.getZ() + 0.5);
            stand.moveTo(suitAt.getX() + 1.6, suitAt.getY(), suitAt.getZ() + 0.5, 180, 0);
            stand.setYHeadRot(180); stand.setYBodyRot(180);
            stand.setItemSlot(EquipmentSlot.HEAD, item("armor/item_armor_quantum_helmet"));
            stand.setItemSlot(EquipmentSlot.CHEST, item("armor/item_armor_quantum_chestplate"));
            stand.setItemSlot(EquipmentSlot.LEGS, item("armor/item_armor_quantum_leggings"));
            stand.setItemSlot(EquipmentSlot.FEET, item("armor/item_armor_quantum_boots"));
            level.addFreshEntity(stand);
            sp.teleportTo(level, suitAt.getX() + 0.5, suitAt.getY(), suitAt.getZ() + 0.5, 180, 10);
            sp.setYBodyRot(180); sp.setYHeadRot(180);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(40, "scene7/suits_classic");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 8 (0.1.7.27): probe between two transformers, terminal default GLOBAL, Default vs Experimental look (blocks + items). */
    private static void scene8() {
        BlockPos terminal = new BlockPos(4, -60, 7);
        String[] row = {"producer/block_compressor_elc", "producer/block_powder_elc", "producer/block_furnace_elc", "producer/block_extractor_elc",
            "generator/block_geo_generator", "generator/block_solar_generator", "wiring/block_bat_box", "wiring/block_mfsu",
            "kugenerator/block_wind_kinetic_generator", "hugenerator/block_solid_heat_generator"};
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            // CESU - MV cable - transformer - superconducting alloy cable (probe) - transformer - LV cable - machines
            place(level, new BlockPos(0, -60, 6), "wiring/block_cesu", Direction.EAST);
            place(level, new BlockPos(1, -60, 6), "wiring/cable/block_cable", Direction.NORTH);
            place(level, new BlockPos(2, -60, 6), "wiring/transformer_lv_mv", Direction.WEST);
            for (int x = 3; x <= 5; x++) place(level, new BlockPos(x, -60, 6), "wiring/cable/block_superconducting_cable", Direction.NORTH);
            place(level, new BlockPos(6, -60, 6), "wiring/transformer_lv_mv", Direction.EAST);
            place(level, new BlockPos(7, -60, 6), "wiring/cable/block_tin_cable", Direction.NORTH);
            place(level, new BlockPos(8, -60, 6), "producer/block_furnace_elc", Direction.NORTH);
            place(level, new BlockPos(7, -60, 5), "producer/block_powder_elc", Direction.NORTH);
            place(level, terminal, "wiring/block_energy_terminal", Direction.SOUTH);
            var fur = level.getCapability(Capabilities.ItemHandler.BLOCK, new BlockPos(8, -60, 6), null);
            if (fur != null) fur.insertItem(0, new ItemStack(Items.CACTUS, 64), false);
            for (int i = 0; i < row.length; i++) place(level, new BlockPos(-1 + i, -60, 12), row[i], Direction.NORTH);
            sp.getInventory().clearContent();
            sp.getInventory().setItem(0, item("item_tool_meter"));
            for (int i = 0; i < row.length; i++) sp.getInventory().setItem(9 + i, item(row[i]));
            sp.getInventory().selected = 0;
            look(sp, 4.5, -59, 3.0, 0, 25);
        });
        for (int k = 0; k < 60; k++) server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(new BlockPos(0, -60, 6)) instanceof AbstractEnergyBlockEntity e)
                e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
        });
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        // detector on the alloy cable between the two transformers
        server(1, sp -> {
            BlockPos cable = new BlockPos(4, -60, 6);
            var hit = new BlockHitResult(Vec3.atCenterOf(cable), Direction.UP, cable, false);
            sp.getMainHandItem().onItemUseFirst(new UseOnContext(sp, InteractionHand.MAIN_HAND, hit));
        });
        shot(80, "scene8/meter_between_transformers");
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> {
            var level = sp.serverLevel();
            var hit = new BlockHitResult(Vec3.atCenterOf(terminal), Direction.NORTH, terminal, false);
            level.getBlockState(terminal).useWithoutItem(level, sp, hit);
        });
        shot(50, "scene8/terminal_default_global");
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> look(sp, 4.5, -60, 5.0, 0, 37));
        shot(40, "scene8/hud_alloy_cable");
        // Default look: row + inventory
        client(1, () -> Minecraft.getInstance().options.hideGui = true);
        server(1, sp -> look(sp, 3.5, -59.4, 9.0, 0, 8));
        shot(25, "scene8/default_blocks");
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false;
            mc.setScreen(new InventoryScreen(mc.player)); });
        shot(20, "scene8/default_items");
        client(2, () -> { Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()
            .tab(mio_icif_gui_armor_features.TAB_APPEARANCE)); });
        shot(20, "scene8/look_tab_default");
        // 0.1.10.24: the experimental look (built-in pack) is gone, no second set of shots
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 9 (0.1.7.28): advanced miner filter ghost icons while it works, and wrench pick-up keeping its settings. */
    private static void scene9() {
        BlockPos miner = new BlockPos(2, -60, 4);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            place(level, miner, "producer/block_advanced_miner_elc", Direction.NORTH);
            if (level.getBlockEntity(miner) instanceof AdvancedMinerBlockEntity m) {
                m.setFilterStack(0, new ItemStack(Items.DIRT));
                m.setFilterStack(1, new ItemStack(Items.GRASS_BLOCK));
                m.setFilterStack(4, new ItemStack(Items.DIAMOND_ORE));
                m.setWhitelistMode(false);
                m.getItemHandler().insertItem(1, item("item_tool_od_scanner"), false);
                m.getEnergyStorageInternal().setStored(m.getEnergyStorageInternal().getCapacity());
            }
            look(sp, 2.5, -60, 1.5, 0, 20);
            var hit = new BlockHitResult(Vec3.atCenterOf(miner), Direction.NORTH, miner, false);
            level.getBlockState(miner).useWithoutItem(level, sp, hit);
        });
        client(5, () -> Minecraft.getInstance().options.hideGui = false);
        for (int t = 0; t < 6; t++) {
            final int n = t;
            for (int k = 0; k < 40; k++) server(1, sp -> {
                if (sp.serverLevel().getBlockEntity(miner) instanceof AbstractEnergyBlockEntity e)
                    e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
            });
            shot(1, "scene9/miner_gui_t" + n);
        }
        // log server vs client filter state
        client(1, () -> {
            Minecraft mc = Minecraft.getInstance();
            var clientBe = mc.level.getBlockEntity(miner);
            var sb = new StringBuilder("client:");
            if (clientBe instanceof AdvancedMinerBlockEntity m)
                for (int i = 0; i < 6; i++) sb.append(' ').append(m.getFilterStack(i).getItem());
            try { Files.writeString(Path.of(OUT, "scene9_state.txt"), sb + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) { }
        });
        server(1, ServerPlayer::closeContainer);
        // wrench pick-up and re-place two blocks east, then reopen the GUI
        BlockPos again = miner.east(3);
        server(5, sp -> {
            var level = sp.serverLevel();
            ItemStack wrench = item("item_tool_wrench");
            sp.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            try {
                var m = wrench.getItem().getClass().getDeclaredMethod("dismantleBlock", Level.class, BlockPos.class,
                    BlockState.class, Player.class, ItemStack.class, InteractionHand.class);
                m.setAccessible(true);
                m.invoke(wrench.getItem(), level, miner, level.getBlockState(miner), sp, wrench, InteractionHand.MAIN_HAND);
            } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
            ItemStack machine = ItemStack.EMPTY;
            for (var e : level.getEntitiesOfClass(ItemEntity.class, new AABB(miner).inflate(2))) {
                if (e.getItem().is(block("producer/block_advanced_miner_elc").asItem())) { machine = e.getItem().copy(); }
                e.discard();
            }
            sp.setItemInHand(InteractionHand.MAIN_HAND, machine);
            var below = again.below();
            machine.useOn(new UseOnContext(sp, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false)));
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var hit = new BlockHitResult(Vec3.atCenterOf(again), Direction.NORTH, again, false);
            level.getBlockState(again).useWithoutItem(level, sp, hit);
        });
        shot(40, "scene9/miner_gui_after_wrench_replace");
        server(1, ServerPlayer::closeContainer);
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 10 (-Dsi.capture.scene=10): every heavy gun in first person, third person front and back. */
    private static void scene10() {
        String[] guns = {"item_tool_laser_miner", "item_tool_electric_rifle", "item_tool_advanced_electric_rifle",
            "item_tool_tactical_laser_rifle", "item_tool_tachyon_disruptor", "item_tool_electric_plasma_gun",
            "item_tool_plasma_air_cannon", "item_tool_rocket_launcher"};
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -60, 0.5, 150, 0);
        });
        for (String id : guns) {
            server(2, sp -> {
                ItemStack gun = item(id);
                if (gun.getItem() instanceof IBatteryItem b) b.setEnergy(gun, b.getMaxEnergy(gun));
                sp.setItemInHand(InteractionHand.MAIN_HAND, gun);
                sp.getInventory().add(item("item_rocket").copyWithCount(16));
                sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 150, 0);
            });
            // F1 (hideGui) also hides the first-person hand
            client(2, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
            shot(30, "scene10/" + id + "_fp");
            client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
            shot(25, "scene10/" + id + "_tp_front");
            client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            shot(10, "scene10/" + id + "_tp_back");
            server(1, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
            client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            shot(3, "scene10/" + id + "_tp_aim");
            server(1, sp -> sp.getInventory().clearContent());
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 11 (-Dsi.capture.scene=11): canner fills tin cans with a food-component-only item, then a can is eaten. */
    private static void scene11() {
        BlockPos at = new BlockPos(0, -60, 2);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -0.5, 0, 20);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            level.setBlock(at, block("producer/block_canner_elc").defaultBlockState(), 3);
            var be = level.getBlockEntity(at);
            if (be instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
            if (be instanceof AbstractProcessingMachineBlockEntity m
                    && m.getItemHandler() instanceof IItemHandlerModifiable inv) {
                inv.setStackInSlot(0, item("normal/item_tin_empty_can").copyWithCount(32));
                ItemStack modFood = new ItemStack(Items.STICK);   // stands in for another mod's food: food component only
                modFood.set(DataComponents.FOOD,
                    new FoodProperties.Builder().nutrition(6).saturationModifier(0.4F).build());
                modFood.set(DataComponents.CUSTOM_NAME, Component.literal("Mod Larva (food component)"));
                inv.setStackInSlot(2, modFood.copyWithCount(3));
            }
        });
        server(200, sp -> {
            var level = sp.serverLevel();
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
            level.getBlockState(at).useWithoutItem(level, sp, hit);
        });
        client(5, () -> Minecraft.getInstance().options.hideGui = false);
        shot(20, "scene11/canner_mod_food");
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> {
            sp.getInventory().clearContent();
            sp.getFoodData().setFoodLevel(6);
            sp.setItemInHand(InteractionHand.MAIN_HAND, item("normal/item_tin_filled_can").copyWithCount(5));
            sp.startUsingItem(InteractionHand.MAIN_HAND);
        });
        shot(6, "scene11/eating_can");
        shot(20, "scene11/after_one_can");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Real server detonation, negotiated visual packet, hidden-window OpenGL screenshots. */
    private static void nuclearScene(boolean reactor) {
        String directory = reactor ? "reactor_nuclear" : "nuclear";
        client(1, () -> {
            var mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            org.lwjgl.glfw.GLFW.glfwHideWindow(mc.getWindow().getWindow());
        });
        server(40, sp -> {
            sp.serverLevel().setDayTime(6000);
            sp.setGameMode(GameType.CREATIVE);
            look(sp, 0, 12, -96, 0, 10);
        });
        server(30, sp -> {
            var level = sp.serverLevel();
            var at = new BlockPos(0, -60, 64);
            if (reactor) {
                level.setBlock(at, block("generator/block_nuclear_reactor_generator").defaultBlockState(), 3);
                level.setBlock(at.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                var machine = (mio_icif_nuclear_reactor_generator) level.getBlockEntity(at);
                for (int slot = 0; slot < 3; slot++)
                    machine.getItemHandler().insertItem(slot, item("reactor/item_reactor_uranium_quad"), false);
                machine.getHeatStorage().setHeat(9999L);
            } else {
                level.setBlock(at, block("reactor/block_reactor_nuke").defaultBlockState(), 3);
                var nuke = (mio_icif_reactor_nuke) level.getBlockEntity(at);
                nuke.setItem(0, item("reactor/block_ic_tnt").copyWithCount(64));
                mio_icif_reactor_nuke.triggerExplosion(level, at, level.getBlockState(at), nuke);
            }
        });
        if (reactor) server(24, sp -> {
            if (!sp.serverLevel().getBlockState(new BlockPos(0, -60, 64)).isAir())
                throw new IllegalStateException("Reactor failed to overheat in the capture scene");
        });
        shot(5, directory + "/flash");
        shot(90, directory + "/stem_and_shock");
        shot(220, directory + "/rolling_cap");
        server(5, sp -> look(sp, 35, -28, 12, 34, 29));
        shot(700, directory + "/crater");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Scene 12 (-Dsi.capture.scene=12): 0.1.7.32 features - embedded cables, wireless receiver, GESU module, futures, tool traits. */
    private static void scene12() {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            for (int x = 0; x < 4; x++) {
                BlockPos at = new BlockPos(x, -60, 4);
                level.setBlock(at, block("wiring/cable/block_tin_cable_1").defaultBlockState(), 3);
                var st = level.getBlockState(at);
                var casing = new WireCasing[]{WireCasing.NONE, WireCasing.SCAFFOLD, WireCasing.REINFORCED_FOAM, WireCasing.CONSTRUCTION_WALL}[x];
                level.setBlock(at, mio_icif_block_wire.withCasing(st, casing), 3);
            }
            place(level, new BlockPos(6, -60, 4), "wiring/block_wireless_power_transmission_node", Direction.NORTH);
            place(level, new BlockPos(9, -60, 4), "wiring/block_wireless_power_transmission_node", Direction.NORTH);
            place(level, new BlockPos(10, -60, 4), "producer/block_furnace_elc", Direction.NORTH);
            if (level.getBlockEntity(new BlockPos(6, -60, 4)) instanceof mio_icif_wireless_power_transmission_node tx) {
                tx.setTargetPosition(new BlockPos(9, -60, 4));
                tx.getEnergyStorageInternal().setStored(tx.getEnergyStorageInternal().getCapacity());
            }
            look(sp, 5.0, -59.0, 0.5, 0, 25);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(60, "scene12/cables_and_wireless");
        server(5, sp -> {
            var level = sp.serverLevel();
            BlockPos core = new BlockPos(20, -58, 4);
            for (Direction d : Direction.values())
                level.setBlock(core.relative(d), block(d == Direction.UP ? "wiring/block_gesu_output_iv" : "wiring/block_gesu_input_iv").defaultBlockState(), 3);
            level.setBlock(core, block("wiring/block_gesu_core").defaultBlockState(), 3);
            look(sp, 20.5, -60, 1.0, 0, 0);
        });
        server(30, sp -> {
            var level = sp.serverLevel();
            BlockPos module = new BlockPos(20, -58, 3);
            var hit = new BlockHitResult(Vec3.atCenterOf(module), Direction.NORTH, module, false);
            level.getBlockState(module).useWithoutItem(level, sp, hit);
        });
        client(5, () -> Minecraft.getInstance().options.hideGui = false);
        shot(20, "scene12/gesu_module_opens_core_gui");
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> {
            var level = sp.serverLevel();
            BlockPos at = new BlockPos(30, -60, 4);
            place(level, at, "producer/block_future_elc", Direction.NORTH);
            if (level.getBlockEntity(at) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
            look(sp, 30.5, -60, 1.5, 0, 20);
        });
        server(10, sp -> {
            var level = sp.serverLevel();
            BlockPos at = new BlockPos(30, -60, 4);
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
            level.getBlockState(at).useWithoutItem(level, sp, hit);
        });
        shot(30, "scene12/futures_datapack");
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> sp.setItemInHand(InteractionHand.MAIN_HAND, item("item_tool_nanosaber")));
        client(10, () -> Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()));
        client(5, () -> { var sc = Minecraft.getInstance().screen; if (sc != null) for (int i = 0; i < 4; i++) sc.keyPressed(264, 0, 0); });
        shot(20, "scene12/console_tool_traits");
        client(10, () -> Minecraft.getInstance().stop());
    }


    // ------------------------------------------------------------------ scene 13 (0.1.7.33)

    private static ItemStack suitPiece(String path, String... units) {
        ItemStack stack = item(path);
        if (stack.getItem() instanceof AbstractElectricArmor a) a.setEnergy(stack, a.getMaxEnergy(stack));
        for (String u : units) SuitModules.install(stack,
            SuitModuleType.byId(u));
        return stack;
    }

    private static void suitUp(ServerPlayer sp) {
        sp.setItemSlot(EquipmentSlot.HEAD, suitPiece("armor/item_armor_quantum_helmet", "entity_esp", "ballistic", "behavior_predictor", "holomap"));
        sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_quantum_chestplate", "threat_sensor", "blast_warning", "deflector"));
        sp.setItemSlot(EquipmentSlot.LEGS, suitPiece("armor/item_armor_quantum_leggings", "grid_telemetry"));
        sp.setItemSlot(EquipmentSlot.FEET, suitPiece("armor/item_armor_quantum_boots", "ore_scanner"));
    }

    private static <T extends Mob> T mob(ServerLevel level, EntityType<T> type, double x, double y, double z,
                                                                  boolean noAi, ServerPlayer face) {
        T m = type.create(level);
        m.moveTo(x, y, z, 0, 0);
        m.setNoAi(noAi);
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        if (face != null) m.lookAt(EntityAnchorArgument.Anchor.EYES, face.getEyePosition());
        if (face != null) { m.setYBodyRot(m.getYRot()); m.setYHeadRot(m.getYRot()); }
        return m;
    }

    /** Scene 13 (-Dsi.capture.scene=13): FCS HUD, deflector field, Special Maneuver Mode, modification station, layout editor. */
    private static void scene13() {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            // ores under the turf, a small grid, mobs
            int[][] ores = {{2, -62, 6}, {-3, -63, 8}, {4, -63, 10}, {-1, -62, 12}, {6, -62, 4}, {-5, -62, 5}, {1, -63, 3}, {3, -62, 14}};
            String[] kinds = {"minecraft:diamond_ore", "minecraft:gold_ore", "minecraft:iron_ore", "minecraft:redstone_ore", "minecraft:lapis_ore",
                "minecraft:emerald_ore", "minecraft:copper_ore", "minecraft:coal_ore"};
            for (int i = 0; i < ores.length; i++)
                level.setBlock(new BlockPos(ores[i][0], ores[i][1], ores[i][2]),
                    BuiltInRegistries.BLOCK.get(ResourceLocation.parse(kinds[i])).defaultBlockState(), 3);
            place(level, new BlockPos(-4, -60, 9), "generator/block_geo_generator", Direction.EAST);
            place(level, new BlockPos(-3, -60, 9), "wiring/block_mfe", Direction.EAST);
            place(level, new BlockPos(-2, -60, 9), "producer/block_powder_elc", Direction.SOUTH);
            if (level.getBlockEntity(new BlockPos(-3, -60, 9)) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity() / 2);
            look(sp, 0.5, -60, 0.5, 0, 6);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            suitUp(sp);
            var crossbow = new ItemStack(Items.CROSSBOW);
            crossbow.set(DataComponents.CHARGED_PROJECTILES,
                ChargedProjectiles.of(new ItemStack(Items.ARROW)));
            sp.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
            var husk = mob(level, EntityType.HUSK, 3.5, -60, 9.5, true, sp);
            husk.setTarget(sp);
            var husk2 = mob(level, EntityType.HUSK, -1.5, -60, 15.5, true, sp);
            husk2.setTarget(sp);
            mob(level, EntityType.WOLF, 5.5, -60, 6.5, true, sp);
            mob(level, EntityType.COW, -5.5, -60, 12.5, true, null);
            var pig = mob(level, EntityType.PIG, 1.5, -60, 7.5, false, null);
            pig.setDeltaMovement(0.12, 0, 0);
            var tnt = new PrimedTnt(level, 6.5, -60, 12.5, null);
            tnt.setFuse(500);
            level.addFreshEntity(tnt);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(90, "scene13/fcs_hud_overview");
        // telemetry: look at the macerator
        server(5, sp -> sp.teleportTo(sp.serverLevel(), -2.5, -60, 5.0, 0, 14));
        client(45, () -> Singularity_Iteration.LOGGER.warn("[scene13] ores={} first={} telemetryPos={} reply={} hit={}",
            OreScanner.hits().size(),
            OreScanner.hits().isEmpty() ? null : OreScanner.hits().get(0).pos(),
            FcsClient.telemetryPos(),
            MeterHudPacket.latest(), Minecraft.getInstance().hitResult));
        shot(5, "scene13/fcs_grid_telemetry");
        // deflector: hits from three sides, third person front
        server(5, sp -> {
            sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 180, 0);
            sp.serverLevel().getEntitiesOfClass(PrimedTnt.class, sp.getBoundingBox().inflate(40)).forEach(e -> e.discard());
        });
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        for (int i = 0; i < 3; i++) {
            final int k = i;
            server(i == 0 ? 20 : 3, sp -> {
                var level = sp.serverLevel();
                var src = level.getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(30)).stream().findFirst().orElse(null);
                if (src == null) return;
                double[][] at = {{-1.2, 1.1, -1.4}, {1.4, 1.5, -0.6}, {0.2, 0.6, -1.6}};
                src.moveTo(sp.getX() + at[k][0], sp.getY() + at[k][1] - 1, sp.getZ() + at[k][2]);
                sp.invulnerableTime = 0;
                sp.hurt(level.damageSources().mobAttack(src), 6);
            });
        }
        client(1, () -> Singularity_Iteration.LOGGER.warn("[scene13] shield hits on client: {}",
            SuitSensorData.shieldHits().size()));
        shot(3, "scene13/deflector_field");
        // Special Maneuver Mode
        server(30, sp -> {
            var chest = sp.getItemBySlot(EquipmentSlot.CHEST);
            ArmorFeatures.setEnabled(chest, "special_maneuver", true);
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sp.teleportTo(sp.serverLevel(), 0.5, -40, -60.5, 0, -4);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
        });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
        });
        client(20, () -> { var pl = Minecraft.getInstance().player;
            Singularity_Iteration.LOGGER.warn("[scene13] flight: pos={} abilitiesFlying={} maneuver={} speed={}", pl.position(), pl.getAbilities().flying,
                LocalFlight.isFlying(),
                LocalFlight.speed()); });
        shot(2, "scene13/maneuver_flight_back");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        shot(6, "scene13/maneuver_flight_hud");
        client(2, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        // station
        server(20, sp -> {
            var level = sp.serverLevel();
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            BlockPos at = new BlockPos(30, -60, 4);
            place(level, at, "producer/block_quantum_modification_station", Direction.NORTH);
            if (level.getBlockEntity(at) instanceof QuantumModStationBlockEntity st) {
                st.getEnergyStorageInternal().setStored(30_000);
                var h = (IItemHandlerModifiable) st.getItemHandler();
                h.setStackInSlot(1, suitPiece("armor/item_armor_quantum_helmet", "entity_esp", "holomap"));
                h.setStackInSlot(2, new ItemStack(SuitRegistry.unitItem(
                    SuitModuleType.BALLISTIC), 2));
            }
            sp.teleportTo(level, 30.5, -60, 1.6, 0, 28);
        });
        client(3, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = true; });
        shot(40, "scene13/station_block");
        server(2, sp -> {
            var level = sp.serverLevel();
            BlockPos at = new BlockPos(30, -60, 4);
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
            level.getBlockState(at).useWithoutItem(level, sp, hit);
        });
        client(5, () -> Minecraft.getInstance().options.hideGui = false);
        shot(25, "scene13/station_gui");
        server(1, ServerPlayer::closeContainer);
        client(5, () -> Minecraft.getInstance().setScreen(new HudLayoutScreen(null)));
        shot(15, "scene13/hud_layout_editor");
        client(2, () -> Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features().select("chest")));
        shot(15, "scene13/console_maneuver_units");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene 14 (-Dsi.capture.scene=14), 0.1.7.34: ore sonar echo, ballistic arc, blast warning,
     * cube holomap, refined panels, compass off, Special Maneuver Mode (hover, cruise, shock
     * barrier, flight HUD) and the nano suit model and icons.
     */
    private static void scene14() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);   // 0.1.11.63: a lost focus paused the flight
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            int[][] ores = {{2, -62, 6}, {-3, -63, 8}, {4, -63, 10}, {-1, -62, 12}, {6, -62, 4}, {-5, -62, 5}, {1, -63, 3}, {3, -62, 14},
                {-2, -63, 4}, {5, -63, 7}, {0, -62, 9}, {-4, -62, 11}};
            String[] kinds = {"minecraft:diamond_ore", "minecraft:gold_ore", "minecraft:iron_ore", "minecraft:redstone_ore", "minecraft:lapis_ore",
                "minecraft:emerald_ore", "minecraft:copper_ore", "minecraft:coal_ore", "minecraft:diamond_ore", "minecraft:iron_ore",
                "minecraft:gold_ore", "minecraft:redstone_ore"};
            for (int i = 0; i < ores.length; i++)
                level.setBlock(new BlockPos(ores[i][0], ores[i][1], ores[i][2]),
                    BuiltInRegistries.BLOCK.get(ResourceLocation.parse(kinds[i])).defaultBlockState(), 3);
            // structures for the holomap: a walled yard, a tower and a pit
            var bricks = Blocks.STONE_BRICKS.defaultBlockState();
            var glass = Blocks.CYAN_STAINED_GLASS.defaultBlockState();
            for (int x = -9; x <= -3; x++) for (int y = -60; y <= -58; y++) { level.setBlock(new BlockPos(x, y, -6), bricks, 3); level.setBlock(new BlockPos(x, y, -1), bricks, 3); }
            for (int z = -6; z <= -1; z++) for (int y = -60; y <= -58; y++) level.setBlock(new BlockPos(-9, y, z), bricks, 3);
            for (int y = -60; y <= -52; y++) for (int x = 6; x <= 8; x++) for (int z = -5; z <= -3; z++)
                if (x != 7 || z != -4) level.setBlock(new BlockPos(x, y, z), y % 3 == 0 ? glass : bricks, 3);
            for (int x = -2; x <= 2; x++) for (int z = -10; z <= -7; z++) for (int y = -63; y <= -61; y++)
                level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(new BlockPos(0, -63, -9), Blocks.WATER.defaultBlockState(), 3);
            place(level, new BlockPos(-4, -60, 9), "generator/block_geo_generator", Direction.EAST);
            place(level, new BlockPos(-3, -60, 9), "wiring/block_mfe", Direction.EAST);
            place(level, new BlockPos(-2, -60, 9), "producer/block_powder_elc", Direction.SOUTH);
            if (level.getBlockEntity(new BlockPos(-3, -60, 9)) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity() / 2);
            look(sp, 0.5, -60, 0.5, 0, 34);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            suitUp(sp);
            sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SNOWBALL, 16));
            mob(level, EntityType.HUSK, 3.5, -60, 9.5, true, sp).setTarget(sp);
            mob(level, EntityType.WOLF, 5.5, -60, 6.5, true, sp);
            mob(level, EntityType.COW, -5.5, -60, 12.5, true, null);
        });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            FcsClientConfig.setShowCompass(true);
        });
        // ore echo: restart the scanner to fire a fresh pulse, shoot it mid-glitch, mid-wave and after
        client(60, () -> OreScanner.reset());
        shot(8, "scene14/ore_echo_glitch");
        shot(14, "scene14/ore_echo_wave");
        shot(40, "scene14/ore_echo_revealed");
        client(1, () -> Singularity_Iteration.LOGGER.warn("[scene14] ores={} echo={}",
            OreScanner.hits().size(),
            OreScanner.echoProgress()));
        // ballistic: snowball arc, then crossbow lock on the husk
        server(2, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 35, -22));
        shot(25, "scene14/ballistic_arc");
        server(2, sp -> {
            var crossbow = new ItemStack(Items.CROSSBOW);
            crossbow.set(DataComponents.CHARGED_PROJECTILES,
                ChargedProjectiles.of(new ItemStack(Items.ARROW)));
            sp.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
            var husk = sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(30)).stream().findFirst().orElse(null);
            if (husk != null) {
                var d = husk.getEyePosition().subtract(sp.getEyePosition());
                float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
                float pitch = (float) (-Math.toDegrees(Math.atan2(d.y - 0.6, Math.sqrt(d.x * d.x + d.z * d.z))));
                sp.teleportTo(sp.serverLevel(), sp.getX(), sp.getY(), sp.getZ(), yaw, pitch);
            }
        });
        shot(25, "scene14/ballistic_lock");
        // blast warning: one charge in front, one behind the wearer
        server(2, sp -> {
            var level = sp.serverLevel();
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 22);
            var a = new PrimedTnt(level, 2.0, -60, 4.5, null);
            a.setFuse(80);
            level.addFreshEntity(a);
            var b = new PrimedTnt(level, -1.5, -60, -2.0, null);
            b.setFuse(110);
            level.addFreshEntity(b);
        });
        shot(34, "scene14/blast_warning");
        server(1, sp -> sp.serverLevel().getEntitiesOfClass(PrimedTnt.class, sp.getBoundingBox().inflate(40)).forEach(e -> e.discard()));
        // overview with the refined panels and the cube holomap, then the holomap enlarged, then compass off
        server(2, sp -> sp.teleportTo(sp.serverLevel(), -1.5, -60, 3.5, 200, 12));
        shot(40, "scene14/fcs_panels_overview");
        client(1, () -> { if (FcsClientConfig.loaded())
            FcsClientConfig.HOLOMAP_SCALE.set(1.8); });
        shot(10, "scene14/holomap_cube");
        server(2, sp -> sp.teleportTo(sp.serverLevel(), -1.5, -60, 3.5, 120, 12));
        shot(20, "scene14/holomap_cube_turned");
        client(1, () -> {
            if (FcsClientConfig.loaded())
                FcsClientConfig.HOLOMAP_SCALE.set(1.0);
            FcsClientConfig.setShowCompass(false);
        });
        shot(5, "scene14/compass_off");
        client(1, () -> FcsClientConfig.setShowCompass(true));
        client(3, () -> Minecraft.getInstance().setScreen(new HudLayoutScreen(null)));
        shot(12, "scene14/hud_layout_compass_toggle");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        // Special Maneuver Mode: hover (front + back), cruise, shock barrier, flight HUD
        server(10, sp -> {
            var chest = sp.getItemBySlot(EquipmentSlot.CHEST);
            ArmorFeatures.setEnabled(chest, "special_maneuver", true);
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sp.teleportTo(sp.serverLevel(), 0.5, -52, -20.5, 0, 8);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
        });
        client(3, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        client(5, () -> Minecraft.getInstance().options.keyUp.setDown(true));
        shot(14, "scene14/maneuver_hover_front");
        client(1, () -> { Minecraft.getInstance().options.keyUp.setDown(false); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        shot(10, "scene14/maneuver_hover_back");
        server(2, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -40, -60.5, 0, -4));
        client(4, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
        });
        shot(22, "scene14/maneuver_cruise");
        client(1, () -> Singularity_Iteration.LOGGER.warn("[scene14] cruise: flying={} throttle={} speed={}",
            LocalFlight.isFlying(),
            LocalFlight.throttle(),
            LocalFlight.speed()));
        // a gentle turn while the throttle passes the shock barrier: drift, bank and vapour cone
        client(8, () -> { var pl = Minecraft.getInstance().player; pl.setYRot(pl.getYRot() + 6); });
        client(2, () -> { var pl = Minecraft.getInstance().player; pl.setYRot(pl.getYRot() + 6); });
        // 0.1.11.5: the barrier is the measured speed, so wait for it instead of a fixed tick
        until(120, () -> Flyers.supersonic(Minecraft.getInstance().player));
        shot(3, "scene14/maneuver_shock_barrier");
        shot(10, "scene14/maneuver_supersonic");
        // drop below M 0.9 and cross again in first person: the edge flash of the own boom
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.keySprint.setDown(false); });
        until(120, () -> !Flyers.supersonic(Minecraft.getInstance().player));
        client(1, () -> Minecraft.getInstance().options.keySprint.setDown(true));
        until(160, () -> Flyers.supersonic(Minecraft.getInstance().player));
        shot(2, "scene14/maneuver_boom_first_person");
        shot(12, "scene14/maneuver_flight_hud");
        client(1, () -> Singularity_Iteration.LOGGER.warn("[scene14] supersonic: throttle={} speed={}",
            LocalFlight.throttle(),
            LocalFlight.speed()));
        client(2, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        });
        // nano suit
        server(30, sp -> {
            var level = sp.serverLevel();
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack st = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armor/item_armor_nano_" + pieces[i])));
                sp.setItemSlot(slots[i], st);
                sp.getInventory().setItem(i, st.copy());
            }
            sp.teleportTo(level, 20.5, -60, 20.5, 150, 6);
        });
        client(3, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; });
        shot(30, "scene14/nano_suit_front");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), 20.5, -60, 20.5, 210, 6));
        shot(10, "scene14/nano_suit_side");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        shot(10, "scene14/nano_suit_back");
        client(2, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui = false;
            mc.setScreen(new InventoryScreen(mc.player));
        });
        shot(15, "scene14/nano_icons_inventory");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene 15 (-Dsi.capture.scene=15), 0.1.7.35: nano suit 3D item icons and turned boots, Armory
     * GUI tooltips (slot area, energy bar, status line), battery auto-charge and Energy Saving
     * tooltips, the equipment HUD line fading after 3 s, and an Armory delivery in flight.
     */
    private static void scene15() {
        BlockPos armoryAt = new BlockPos(8, -60, 12);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[] suit = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                    new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.SHIELD)};
                for (int c = 0; c < 6; c++) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                armory.rename(sp, 0, "Diamond Mk.II");
            }
            var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            var saving = enchantments.getOrThrow(EnergySaving.KEY);
            String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                ItemStack st = item("armor/item_armor_nano_" + pieces[i]);
                sp.setItemSlot(slots[i], st);
                sp.getInventory().setItem(i, st.copy());
            }
            ItemStack sword = item("item_tool_quantum_sword");
            if (sword.getItem() instanceof IBatteryItem b) b.setEnergy(sword, b.getMaxEnergy(sword) / 2);
            sword.enchant(saving, 5);
            sp.getInventory().setItem(4, sword);
            ItemStack battery = item("normal/item_lapotron_crystal_lev0");
            if (battery.isEmpty()) battery = item("normal/item_crystal_lev0");
            if (battery.getItem() instanceof IBatteryItem b) b.setEnergy(battery, b.getMaxEnergy(battery));
            BatteryAutoCharge.toggle(battery);
            sp.getInventory().setItem(5, battery);
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            book.set(DataComponents.STORED_ENCHANTMENTS,
                new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{ set(saving, 5); }}.toImmutable());
            sp.getInventory().setItem(6, book);
            sp.getInventory().selected = 7;
            sp.teleportTo(level, 8.5, -60, 9.0, 0, 20);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        // Armory GUI: the maintenance tooltip only over the status line
        server(10, sp -> sp.openMenu((mio_icif_armory) sp.serverLevel().getBlockEntity(armoryAt), buf -> buf.writeBlockPos(armoryAt)));
        client(1, () -> hoverGui = new int[]{100, 60});
        shot(30, "scene15/armory_gui_no_tooltip_mid");
        client(1, () -> hoverGui = new int[]{120, 141});
        shot(5, "scene15/armory_gui_status_tooltip");
        client(1, () -> hoverGui = new int[]{80, 132});
        shot(5, "scene15/armory_gui_energy_tooltip");
        client(1, () -> hoverGui = new int[]{30, 30});
        shot(5, "scene15/armory_gui_rename_tooltip");
        client(1, () -> hoverGui = new int[]{-4000, 4000});
        server(1, ServerPlayer::closeContainer);
        // inventory: 3D nano icons, battery and Energy Saving tooltips
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(new InventoryScreen(mc.player)); });
        shot(15, "scene15/nano_icons_3d_inventory");
        client(1, () -> hoverGui = new int[]{8 + 5 * 18 + 8, 150});
        shot(5, "scene15/battery_auto_charge_tooltip");
        client(1, () -> hoverGui = new int[]{8 + 4 * 18 + 8, 150});
        shot(5, "scene15/energy_saving_sword_tooltip");
        client(1, () -> hoverGui = new int[]{8 + 6 * 18 + 8, 150});
        shot(5, "scene15/energy_saving_book_tooltip");
        client(1, () -> { hoverGui = new int[]{-4000, 4000}; Minecraft.getInstance().setScreen(null); });
        // worn nano suit: the boots now face forward
        client(2, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        server(1, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -60, -6.5, 180, 30));
        client(1, () -> Minecraft.getInstance().options.hideGui = true);
        shot(20, "scene15/nano_boots_front");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -60, -6.5, 90, 20));
        shot(10, "scene15/nano_boots_side");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -60, -6.5, 0, 5));
        shot(10, "scene15/nano_suit_back");
        // equipment HUD: the sword line shows, then fades (no burn-in)
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        server(1, sp -> { sp.getInventory().selected = 4; sp.teleportTo(sp.serverLevel(), 0.5, -60, -6.5, 0, 0); });
        client(1, () -> Minecraft.getInstance().player.getInventory().selected = 4);
        shot(20, "scene15/hud_sword_line_shown");
        shot(110, "scene15/hud_sword_line_faded");
        // Armory delivery in flight
        client(1, () -> Minecraft.getInstance().player.getInventory().selected = 7);
        server(5, sp -> {
            sp.getInventory().selected = 7;
            sp.teleportTo(sp.serverLevel(), armoryAt.getX() + 0.5, -60, armoryAt.getZ() - 6.5, 180, 0);
            if (sp.serverLevel().getBlockEntity(armoryAt) instanceof mio_icif_armory armory) armory.summon(sp, 0);
        });
        client(2, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(70, "scene15/armory_delivery_a");
        shot(4, "scene15/armory_delivery_b");
        shot(30, "scene15/armory_delivery_docked");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "15".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene15();
        }
    }

    /**
     * Scene 1136 (-Dsi.capture.scene=1136), 0.1.10.36: the enchantment glint on the baked suit armor (scaled to its
     * 128x128 texture) next to vanilla-model bronze, worn and on armor stands, the first-person arm and the inventory icons;
     * the Miner's Retract button and its tooltip.
     */
    /** Scene 1136: the platform 40 blocks above the spawn point (chunks there are loaded; other places may still generate). */
    private static BlockPos base1136 = BlockPos.ZERO;

    private static BlockPos at1136(int dx, int dy, int dz) { return base1136.offset(dx, dy, dz); }

    private static void scene1136() {
        server(40, sp -> {
            var level = sp.serverLevel();
            base1136 = new BlockPos(sp.getBlockX(), Math.min(level.getMaxBuildHeight() - 24, sp.getBlockY() + 40), sp.getBlockZ());
            level.setDayTime(6000);
            level.setWeatherParameters(6000, 0, false, false);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            for (int x = -8; x <= 10; x++) for (int z = -12; z <= 8; z++)
                level.setBlock(at1136(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            var protection = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.PROTECTION);
            String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            String[] sets = {"bronze", "nano", "quantum", "quantum"};
            for (int s = 0; s < sets.length; s++) {
                BlockPos p = at1136(-3 + s * 2, 0, 0);
                var stand = new ArmorStand(level, p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                stand.setYRot(180); stand.setYBodyRot(180); stand.setYHeadRot(180);
                for (int i = 0; i < 4; i++) {
                    ItemStack st = item("armor/item_armor_" + sets[s] + "_" + pieces[i]);
                    if (s < 3) st.enchant(protection, 4);   // the last quantum stand stays plain, for comparison
                    stand.setItemSlot(slots[i], st);
                }
                level.addFreshEntity(stand);
            }
            sp.getInventory().clearContent();
            for (int i = 0; i < 4; i++) {
                ItemStack st = item("armor/item_armor_quantum_" + pieces[i]);
                st.enchant(protection, 4);
                sp.setItemSlot(slots[i], st);
                ItemStack icon = item("armor/item_armor_" + (i < 2 ? "nano_" : "quantum_") + pieces[i]);
                icon.enchant(protection, 4);
                sp.getInventory().setItem(i, icon);
            }
            ItemStack bronze = item("armor/item_armor_bronze_chestplate");
            bronze.enchant(protection, 4);
            sp.getInventory().setItem(4, bronze);
            sp.getInventory().selected = 8;
            place(level, at1136(6, 0, 4), "producer/block_miner_elc", Direction.NORTH);
            look(sp, base1136.getX() + 0.5, base1136.getY() + 1.0, base1136.getZ() - 4.5, 0, 10);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.player.getInventory().selected = 8; });
        shot(80, "scene1136/glint_stands_a");
        shot(7, "scene1136/glint_stands_b");
        server(1, sp -> look(sp, base1136.getX() + 2.5, base1136.getY() + 0.2, base1136.getZ() - 1.4, 0, 12));
        shot(30, "scene1136/glint_quantum_close");
        server(1, sp -> look(sp, base1136.getX() - 2.5, base1136.getY() + 0.2, base1136.getZ() - 1.4, 0, 12));
        shot(30, "scene1136/glint_bronze_nano_close");
        // first-person arm (empty hand) and the worn suit from the front
        server(1, sp -> { sp.getAbilities().flying = false; sp.onUpdateAbilities();
            sp.teleportTo(sp.serverLevel(), base1136.getX() + 0.5, base1136.getY(), base1136.getZ() - 8.5, 180, 10); });
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.player.getInventory().selected = 8; });
        shot(30, "scene1136/glint_first_person_arm");
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(25, "scene1136/glint_worn_front");
        // inventory: the survival screen shows the worn pieces and the icons
        server(1, sp -> sp.setGameMode(GameType.SURVIVAL));
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.setScreen(new InventoryScreen(mc.player)); });
        shot(20, "scene1136/glint_inventory_icons");
        client(1, () -> Minecraft.getInstance().setScreen(null));
        // the Miner: Retract button and its tooltip
        server(5, sp -> {
            BlockPos miner = at1136(6, 0, 4);
            sp.teleportTo(sp.serverLevel(), miner.getX() + 0.5, miner.getY(), miner.getZ() - 2.5, 0, 30);
            if (sp.serverLevel().getBlockEntity(miner) instanceof MenuProvider menu)
                sp.openMenu(menu, buf -> buf.writeBlockPos(miner));
        });
        client(1, () -> hoverGui = new int[]{-4000, 4000});
        shot(25, "scene1136/miner_gui");
        client(1, () -> hoverGui = new int[]{152, 10});
        shot(10, "scene1136/miner_retract_tooltip");
        client(1, () -> hoverGui = new int[]{-4000, 4000});
        // screenshots are written on a background thread: let them finish before the game stops
        client(80, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "1136".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene1136();
        }
    }

    // ------------------------------------------------------------------ 0.1.11.184 the Blueprint Builder's block hologram

    static {
        if (OUT != null && "ghost".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneGhost();
        }
    }

    private static BlockPos ghostBase = BlockPos.ZERO;

    /** A structure file of the given blocks (relative positions) in the server's schematics folder. */
    private static void ghostFile(String name, Map<BlockPos, BlockState> blocks) {
        List<BlockState> palette = new ArrayList<>();
        ListTag list = new ListTag();
        int sx = 1, sy = 1, sz = 1;
        for (var e : blocks.entrySet()) {
            int i = palette.indexOf(e.getValue());
            if (i < 0) { i = palette.size(); palette.add(e.getValue()); }
            var b = new CompoundTag();
            b.putInt("state", i);
            var pos = new ListTag();
            pos.add(IntTag.valueOf(e.getKey().getX()));
            pos.add(IntTag.valueOf(e.getKey().getY()));
            pos.add(IntTag.valueOf(e.getKey().getZ()));
            b.put("pos", pos);
            list.add(b);
            sx = Math.max(sx, e.getKey().getX() + 1); sy = Math.max(sy, e.getKey().getY() + 1); sz = Math.max(sz, e.getKey().getZ() + 1);
        }
        var root = new CompoundTag();
        var pal = new ListTag();
        for (BlockState st : palette) pal.add(NbtUtils.writeBlockState(st));
        root.put("palette", pal);
        root.put("blocks", list);
        var size = new ListTag();
        size.add(IntTag.valueOf(sx)); size.add(IntTag.valueOf(sy)); size.add(IntTag.valueOf(sz));
        root.put("size", size);
        try {
            var dir = BlueprintReader.folder();
            Files.createDirectories(dir);
            NbtIo.writeCompressed(root, dir.resolve(name));
        } catch (IOException e) {
            note("ghost file " + name + ": " + e);
        }
    }

    /** Loads the schematics file {@code name} into the builder at {@code at} (steps from the first file: load the files in their order). */
    private static void ghostLoad(ServerPlayer sp, BlockPos at, String name) {
        if (!(sp.serverLevel().getBlockEntity(at) instanceof BlueprintBuilderBlockEntity b)) return;
        b.action(sp, BlueprintBuilderBlockEntity.A_STOP, 0);
        int index = b.files().indexOf(name);
        for (int k = 0; k < index; k++) b.action(sp, BlueprintBuilderBlockEntity.A_FILE_NEXT, 0);
        b.action(sp, BlueprintBuilderBlockEntity.A_LOAD, 0);
        note("ghost load " + name + " (index " + index + ", " + b.total() + " blocks)");
    }

    private static final List<Integer> GHOST_FPS = new ArrayList<>();

    /** Records the frame rate each second for {@code seconds}, then notes the mean as {@code label}. */
    private static void ghostFps(String label, int seconds) {
        client(5, () -> GHOST_FPS.clear());   // a lambda: the scene is queued before the field is set
        for (int k = 0; k < seconds; k++) client(20, () -> GHOST_FPS.add(Minecraft.getInstance().getFps()));
        client(1, () -> note("ghost fps " + label + ": " + GHOST_FPS + " mean "
            + GHOST_FPS.stream().mapToInt(Integer::intValue).average().orElse(0)));
    }

    /**
     * Scene "ghost" (-Dsi.capture.scene=ghost), 0.1.11.184: a builder with a small house (part of it already built: only the
     * rest shows as ghosts), in the block, layer and frame views; then a 64 x 24 x 64 block (about 98,000 blocks) with the
     * frame rate in the block view against the frame view.
     */
    private static void sceneGhost() {
        server(40, sp -> {
            var level = sp.serverLevel();
            ghostBase = new BlockPos(sp.getBlockX() + 3, -60, sp.getBlockZ() + 3);
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            Map<BlockPos, BlockState> house = new LinkedHashMap<>();
            for (int x = 0; x < 9; x++) for (int z = 0; z < 7; z++) house.put(new BlockPos(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 1; y <= 4; y++) for (int x = 0; x < 9; x++) for (int z = 0; z < 7; z++) {
                boolean wall = x == 0 || x == 8 || z == 0 || z == 6;
                if (!wall) continue;
                boolean corner = (x == 0 || x == 8) && (z == 0 || z == 6);
                BlockState st = corner ? Blocks.OAK_LOG.defaultBlockState()
                    : y == 2 && (x == 2 || x == 6) ? Blocks.GLASS_PANE.defaultBlockState()
                    : Blocks.OAK_PLANKS.defaultBlockState();
                if (z == 0 && x == 4 && y <= 2) continue;   // the doorway
                house.put(new BlockPos(x, y, z), st);
            }
            for (int x = 0; x < 9; x++) for (int z = 0; z < 7; z++) house.put(new BlockPos(x, 5, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
            for (int x = 1; x < 8; x++) for (int z = 1; z < 6; z++) house.put(new BlockPos(x, 6, z), Blocks.SPRUCE_SLAB.defaultBlockState());
            house.put(new BlockPos(2, 1, 3), Blocks.CRAFTING_TABLE.defaultBlockState());
            house.put(new BlockPos(6, 1, 3), Blocks.FURNACE.defaultBlockState());
            ghostFile("si_ghost_1_house.nbt", house);
            Map<BlockPos, BlockState> big = new LinkedHashMap<>();
            BlockState[] layers = {Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(),
                Blocks.GRANITE.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState()};
            for (int y = 0; y < 24; y++) for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++)
                if ((x + z + y) % 7 != 0) big.put(new BlockPos(x, y, z), layers[(y / 3) % layers.length]);
            ghostFile("si_ghost_2_big.nbt", big);
            for (int x = -2; x <= 70; x++) for (int z = -2; z <= 70; z++) level.setBlock(ghostBase.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            place(level, ghostBase, "producer/block_blueprint_builder", Direction.NORTH);
        });
        server(5, sp -> {
            if (sp.serverLevel().getBlockEntity(ghostBase) instanceof BlueprintBuilderBlockEntity b)
                b.action(sp, BlueprintBuilderBlockEntity.A_REFRESH, 0);
        });
        server(5, sp -> {
            ghostLoad(sp, ghostBase, "si_ghost_1_house.nbt");
            // part of it built already: the floor and the first ring of the walls (only the rest shows)
            var level = sp.serverLevel();
            for (int x = 0; x < 9; x++) for (int z = 0; z < 7; z++) level.setBlock(ghostBase.offset(1 + x, 0, 1 + z), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            look(sp, ghostBase.getX() - 5.5, ghostBase.getY() + 7.5, ghostBase.getZ() - 6.5, -40, 28);
        });
        client(1, () -> BuilderGhosts.mode = BuilderGhosts.BLOCKS);
        shot(80, "ghost_house_blocks");
        client(1, () -> BuilderGhosts.mode = BuilderGhosts.LAYER);
        shot(40, "ghost_house_layer");
        client(1, () -> BuilderGhosts.mode = BuilderGhosts.FRAME);
        shot(20, "ghost_house_frame");
        // the large blueprint: the frame rate with the blocks shown and with the frame only
        client(1, () -> {   // no frame cap, no vsync: the frame rate shows the cost
            Minecraft mc = Minecraft.getInstance();
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.getWindow().updateVsync(false);
        });
        server(5, sp -> {
            ghostLoad(sp, ghostBase, "si_ghost_2_big.nbt");
            look(sp, ghostBase.getX() - 18.5, ghostBase.getY() + 34.5, ghostBase.getZ() - 18.5, -45, 35);
        });
        client(1, () -> BuilderGhosts.mode = BuilderGhosts.FRAME);
        ghostFps("big frame", 6);
        client(1, () -> BuilderGhosts.mode = BuilderGhosts.BLOCKS);
        ghostFps("big blocks (baking)", 3);
        ghostFps("big blocks", 6);
        shot(5, "ghost_big_blocks");
        client(1, () -> BuilderGhosts.mode = BuilderGhosts.LAYER);
        ghostFps("big layer", 4);
        shot(5, "ghost_big_layer");
        client(20, () -> Minecraft.getInstance().stop());
    }

    // ------------------------------------------------------------------ 0.1.10.15 player feedback review

    static {
        if (OUT != null && "feedback".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            feedbackScene();
        }
    }

    /** Chat lines the client received (feedback scene). */
    private static final List<String> CHAT = new ArrayList<>();
    /** Lets the chat show in the feedback screenshots (the other scenes hide it). */
    private static boolean showChat;
    /** Machine sounds that reached the sound engine, after the mute filter (feedback scene). */
    private static int machineSoundsPlayed, playedBefore;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void countMachineSounds(PlaySoundEvent event) {
        if (OUT == null || event.getSound() == null) return;
        var id = event.getSound().getLocation();
        if (id.getNamespace().equals(Singularity_Iteration.MOD_ID) && id.getPath().startsWith("machine.")) machineSoundsPlayed++;
    }

    @SubscribeEvent
    static void recordChat(ClientChatReceivedEvent event) {
        if (OUT != null) CHAT.add(event.getMessage().getString());
    }

    private static void note(String line) {
        Singularity_Iteration.LOGGER.info("[feedback] {}", line);
        try {
            Files.writeString(Path.of(OUT, "feedback.txt"), line + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) { }
    }

    /** Machine sound instances the sound engine is playing now. */
    private static int activeMachineSounds() {
        try {
            var engineField = SoundManager.class.getDeclaredField("soundEngine");
            engineField.setAccessible(true);
            Object engine = engineField.get(Minecraft.getInstance().getSoundManager());
            var channels = SoundEngine.class.getDeclaredField("instanceToChannel");
            channels.setAccessible(true);
            int n = 0;
            for (Object o : ((Map<?, ?>) channels.get(engine)).keySet()) {
                var id = ((SoundInstance) o).getLocation();
                if (id.getNamespace().equals(Singularity_Iteration.MOD_ID) && id.getPath().startsWith("machine.")) n++;
            }
            return n;
        } catch (ReflectiveOperationException e) {
            return -1;
        }
    }

    private static void soundPhase(String phase, boolean expectSound) {
        int played = machineSoundsPlayed - playedBefore, active = activeMachineSounds();
        boolean ok = expectSound ? active > 0 : active == 0 && played == 0;
        var head = Minecraft.getInstance().player.getItemBySlot(EquipmentSlot.HEAD);
        note((ok ? "PASS " : "FAIL ") + phase + ": head slot " + (head.isEmpty() ? "empty" : head.getItem()) + ", playing " + active + " machine sounds, " + played + " new machine sounds since the phase began, muted "
            + MachineSoundManager.muted() + "; " + MachineSoundManager.describe());
    }

    /** The job-finished chime from the server, next to the player (what a finishing machine sends). */
    private static void chime(ServerPlayer sp) {
        sp.serverLevel().playSound(null, sp.blockPosition(), CoreSounds.MACHINE_COMPLETE.get(),
            SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** Puts {@code stack} into the Curios head slot (reflection: Curios is optional). False without Curios. */
    private static boolean curiosHead(ServerPlayer sp, ItemStack stack) {
        if (!ModList.get().isLoaded("curios")) return false;
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object inventory = ((Optional<?>) api.getMethod("getCuriosInventory", LivingEntity.class).invoke(null, sp)).orElseThrow();
            Object handler = ((Optional<?>) Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler")
                .getMethod("getStacksHandler", String.class).invoke(inventory, "head")).orElseThrow();
            Object stacks = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler").getMethod("getStacks").invoke(handler);
            ((IItemHandlerModifiable) stacks).setStackInSlot(0, stack);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            note("FAIL Curios head slot: " + e);
            return false;
        }
    }

    /** The menu slot holding a Transformer Upgrade, or -1. */
    private static int transformerSlot() {
        var menu = Minecraft.getInstance().player.containerMenu;
        for (int i = 0; i < menu.slots.size(); i++) if (menu.getSlot(i).getItem().is(item("upgrade/transformer_upgrade").getItem())) return i;
        return -1;
    }

    private static void sendSafetyKey(boolean down) {
        int state = down ? 1 << mio_icif_KeyboardManager.KEY_SAFETY : 0;
        mio_icif_KeyboardManager.processKeyUpdate(Minecraft.getInstance().player, state);
        PacketDistributor.sendToServer(new KeyboardStatePacket(state));
    }

    /**
     * -Dsi.capture.scene=feedback (0.1.10.15): the in-game pass over the player-feedback fixes that GameTests
     * cannot see. Machine sound muting by the config toggle, by the earmuffs in the helmet slot and (with
     * Curios installed) in the Curios head slot; the chat line when a Transformer Upgrade refuses a click,
     * and the click that works with the Safety Key; the cable icons. Results go to feedback.txt, with
     * screenshots under feedback/.
     */
    private static void feedbackScene() {
        BlockPos fab = new BlockPos(1, -60, 3), gen = new BlockPos(2, -60, 3), furnace = new BlockPos(-1, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            // survival: the inventory screen shows the armor slots (creative opens the creative inventory)
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 15);
            level.setBlock(fab, block("producer/block_matter_elc").defaultBlockState(), 3);
            level.setBlock(gen, block("generator/block_creative_generator").defaultBlockState(), 3);
            if (level.getBlockEntity(gen) instanceof mio_icif_creative_generator g) g.configure(100_000L, true);
            level.setBlock(furnace, block("producer/block_furnace_elc").defaultBlockState(), 3);
            if (level.getBlockEntity(furnace) instanceof AbstractProcessingMachineBlockEntity m) {
                var slots = m.getItemHandler();
                ItemStack upgrade = item("upgrade/transformer_upgrade");
                for (int i = 0; i < slots.getSlots(); i++) {
                    if (slots.getStackInSlot(i).isEmpty() && slots.isItemValid(i, upgrade)) { slots.insertItem(i, upgrade, false); break; }
                }
            }
            sp.getInventory().clearContent();
            String[] cables = {"wiring/cable/block_gold_cable", "wiring/cable/block_gold_cable_1", "wiring/cable/block_gold_cable_2",
                "wiring/cable/block_iron_cable", "wiring/cable/block_iron_cable_1", "wiring/cable/block_iron_cable_2", "wiring/cable/block_iron_cable_3"};
            for (int i = 0; i < cables.length; i++) sp.getInventory().setItem(i, item(cables[i]));
            sp.getInventory().setItem(8, item("armor/item_soundproof_earmuffs"));
            sp.getInventory().selected = 7;
        });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.options.showSubtitles().set(true);
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            FcsClientConfig.MACHINE_SOUNDS.set(true);
            note("Curios installed: " + ModList.get().isLoaded("curios"));
        });
        // ---- cable icons: gold (HV) bare, 1x, 2x; iron (EV) bare, 1x, 2x, 3x; slot 9 the earmuffs
        shot(40, "feedback/cable_icons_hotbar");
        // ---- machine sounds: a running Mass Fabricator two blocks away
        client(1, () -> playedBefore = machineSoundsPlayed);
        client(100, () -> soundPhase("baseline (machine_sounds on, no earmuffs)", true));
        shot(1, "feedback/sounds_1_baseline");
        client(1, () -> FcsClientConfig.MACHINE_SOUNDS.set(false));
        client(20, () -> playedBefore = machineSoundsPlayed);
        server(1, CaptureDirector::chime);
        client(60, () -> soundPhase("machine_sounds = false (loops and a server chime)", false));
        shot(1, "feedback/sounds_2_toggle_off");
        client(1, () -> FcsClientConfig.MACHINE_SOUNDS.set(true));
        client(1, () -> playedBefore = machineSoundsPlayed);
        client(80, () -> soundPhase("machine_sounds back on", true));
        server(1, sp -> sp.setItemSlot(EquipmentSlot.HEAD, item("armor/item_soundproof_earmuffs")));
        client(20, () -> playedBefore = machineSoundsPlayed);
        server(1, CaptureDirector::chime);
        client(60, () -> soundPhase("earmuffs in the helmet slot (loops and a server chime)", false));
        shot(1, "feedback/sounds_3_earmuffs_helmet");
        client(1, () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(10, "feedback/earmuffs_helmet_inventory");
        client(1, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(10, "feedback/earmuffs_worn_front");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        server(1, sp -> sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
        client(1, () -> playedBefore = machineSoundsPlayed);
        client(80, () -> soundPhase("earmuffs taken off", true));
        server(1, sp -> { if (!curiosHead(sp, item("armor/item_soundproof_earmuffs"))) note("SKIP Curios head slot: Curios is not installed"); });
        client(20, () -> playedBefore = machineSoundsPlayed);
        server(1, CaptureDirector::chime);
        client(60, () -> {
            if (ModList.get().isLoaded("curios")) soundPhase("earmuffs in the Curios head slot (loops and a server chime)", false);
        });
        shot(1, "feedback/sounds_4_earmuffs_curios");
        server(1, sp -> curiosHead(sp, ItemStack.EMPTY));
        client(1, () -> playedBefore = machineSoundsPlayed);
        client(80, () -> {
            if (ModList.get().isLoaded("curios")) soundPhase("earmuffs out of the Curios head slot", true);
        });
        // ---- Transformer Upgrade: a click without the Safety Key is refused with a chat line
        client(1, () -> { showChat = true; CHAT.clear(); });
        server(1, sp -> { if (sp.serverLevel().getBlockEntity(furnace) instanceof MenuProvider p) sp.openMenu(p); });
        client(10, () -> {
            Minecraft mc = Minecraft.getInstance();
            int slot = transformerSlot();
            if (slot < 0) { note("FAIL no Transformer Upgrade slot in " + mc.player.containerMenu.getClass().getSimpleName()); return; }
            mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot, 0, ClickType.PICKUP, mc.player);
        });
        client(10, () -> {
            var menu = Minecraft.getInstance().player.containerMenu;
            boolean kept = transformerSlot() >= 0 && menu.getCarried().isEmpty();
            boolean told = CHAT.stream().anyMatch(s -> s.contains("Safety Key"));
            note((kept && told ? "PASS " : "FAIL ") + "click without the Safety Key: upgrade kept " + kept + ", chat " + CHAT);
        });
        client(1, () -> Minecraft.getInstance().player.closeContainer());
        shot(5, "feedback/transformer_refused_chat");
        // with the Safety Key held the same click takes it
        client(1, () -> sendSafetyKey(true));
        server(2, sp -> { if (sp.serverLevel().getBlockEntity(furnace) instanceof MenuProvider p) sp.openMenu(p); });
        client(10, () -> {
            Minecraft mc = Minecraft.getInstance();
            int slot = transformerSlot();
            if (slot >= 0) mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot, 0, ClickType.PICKUP, mc.player);
        });
        client(10, () -> {
            var carried = Minecraft.getInstance().player.containerMenu.getCarried();
            boolean taken = carried.is(item("upgrade/transformer_upgrade").getItem());
            note((taken ? "PASS " : "FAIL ") + "click with the Safety Key: carried " + carried);
        });
        client(1, () -> { sendSafetyKey(false); Minecraft.getInstance().player.closeContainer(); showChat = false; });
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "holo" (-Dsi.capture.scene=holo), 0.1.11.5: the tactical holomap in three places (open yard, by a wall, inside a
     * roofed bunker with a lava pool and a pit) with creatures above, below, behind a wall and out of range. Shot at the
     * enlarged holomap scale for before/after comparisons.
     */
    private static void sceneHolo() {
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            var bricks = Blocks.STONE_BRICKS.defaultBlockState();
            var stone = Blocks.STONE.defaultBlockState();
            var air = Blocks.AIR.defaultBlockState();
            // open yard: an L wall and a tower (west), a pit with water (north)
            for (int x = -9; x <= -3; x++) for (int y = -60; y <= -58; y++) level.setBlock(new BlockPos(x, y, -6), bricks, 3);
            for (int z = -6; z <= -1; z++) for (int y = -60; y <= -58; y++) level.setBlock(new BlockPos(-9, y, z), bricks, 3);
            for (int y = -60; y <= -54; y++) for (int x = 6; x <= 8; x++) for (int z = -5; z <= -3; z++) level.setBlock(new BlockPos(x, y, z), bricks, 3);
            for (int x = -2; x <= 2; x++) for (int z = -10; z <= -7; z++) for (int y = -63; y <= -61; y++) level.setBlock(new BlockPos(x, y, z), air, 3);
            level.setBlock(new BlockPos(0, -63, -9), Blocks.WATER.defaultBlockState(), 3);
            // bunker at x 30..44, z -7..7: stone shell, roof at -55, a lava pool and a 3-deep pit inside, a ledge
            for (int x = 30; x <= 44; x++) for (int z = -7; z <= 7; z++) {
                level.setBlock(new BlockPos(x, -55, z), stone, 3);
                for (int y = -60; y <= -56; y++) if (x == 30 || x == 44 || z == -7 || z == 7) level.setBlock(new BlockPos(x, y, z), stone, 3);
            }
            for (int y = -60; y <= -58; y++) level.setBlock(new BlockPos(30, y, 0), air, 3);   // doorway
            for (int x = 39; x <= 41; x++) for (int z = 2; z <= 4; z++) level.setBlock(new BlockPos(x, -61, z), Blocks.LAVA.defaultBlockState(), 3);
            for (int x = 35; x <= 37; x++) for (int z = -5; z <= -3; z++) for (int y = -63; y <= -61; y++) level.setBlock(new BlockPos(x, y, z), air, 3);
            for (int x = 41; x <= 43; x++) for (int z = -6; z <= -4; z++) for (int y = -60; y <= -58; y++) level.setBlock(new BlockPos(x, y, z), stone, 3);
            for (int z = -2; z <= 2; z++) for (int y = -60; y <= -57; y++) level.setBlock(new BlockPos(38, y, z), bricks, 3);   // inner wall
            look(sp, 0.5, -60, 0.5, 0, 20);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            suitUp(sp);
            // yard creatures: a husk ahead, a wolf, a cow, a zombie on the tower (above), a skeleton in the pit (below), a far creeper
            mob(level, EntityType.HUSK, 3.5, -60, 7.5, true, sp);
            mob(level, EntityType.WOLF, 5.5, -60, 3.5, true, sp);
            mob(level, EntityType.COW, -5.5, -60, 9.5, true, null);
            mob(level, EntityType.ZOMBIE, 7.5, -53, -3.5, true, sp);
            mob(level, EntityType.SKELETON, 0.5, -63, -8.5, true, sp);
            mob(level, EntityType.CREEPER, 0.5, -60, 19.5, true, sp);
            // bunker creatures: a zombie behind the inner wall, a skeleton in the pit, a spider on the ledge
            mob(level, EntityType.ZOMBIE, 41.5, -60, 0.5, true, null);
            mob(level, EntityType.SKELETON, 36.5, -63, -3.5, true, null);
            mob(level, EntityType.SPIDER, 42.5, -57, -4.5, true, null);
        });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            if (FcsClientConfig.loaded())
                FcsClientConfig.HOLOMAP_SCALE.set(1.8);
        });
        server(40, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 0, 15));
        shot(30, "holo/1_yard");
        server(2, sp -> sp.teleportTo(sp.serverLevel(), -7.5, -60, -3.5, 300, 10));
        shot(30, "holo/2_wall");
        server(2, sp -> sp.teleportTo(sp.serverLevel(), 33.5, -60, 0.5, 270, 10));
        shot(40, "holo/3_bunker");
        // 0.1.11.5: the detail view (held key), zoomed, then a steeper elevation
        client(1, () -> { FcsClient.forceDetail = true;
            HoloMap.resetDetailView(); });
        shot(10, "holo/4_detail_bunker");
        client(1, () -> { for (int i = 0; i < 3; i++) HoloMap.scroll(1, false); });
        shot(10, "holo/5_detail_zoom");
        client(1, () -> { for (int i = 0; i < 5; i++) HoloMap.scroll(1, true); });
        shot(10, "holo/6_detail_tilt");
        client(1, () -> { FcsClient.forceDetail = false;
            HoloMap.resetDetailView(); });
        // 0.1.11.5: passive: no hostile left, the small map goes away after its linger time
        server(2, sp -> {
            sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 0, 15);
            sp.serverLevel().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(80),
                m -> m instanceof Enemy).forEach(m -> m.discard());
        });
        shot(120, "holo/7_passive_hidden");
        client(1, () -> { if (FcsClientConfig.loaded())
            FcsClientConfig.HOLOMAP_SCALE.set(1.0); });
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "mt" (-Dsi.capture.scene=mt), 0.1.11.6: the Molecular Transformer screen with its observation window. A
     * transformer is fed a fixed number of EU per tick (the buffer is set each tick, the machine spends it all) and shot
     * in each process class: transmutation in three phases, lattice, a continuous molecular run, an anomalous recipe,
     * low power and idle.
     */
    private static void sceneMt() {
        BlockPos at = new BlockPos(0, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(at, block("producer/block_molecular_transformer").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
        });
        server(5, sp -> {
            var level = sp.serverLevel();
            var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
            level.getBlockState(at).useWithoutItem(level, sp, hit);
        });
        mtLoad(at, "minecraft:iron_ingot");
        mtFeed(at, 32768, 30);
        shot(1, "mt/1_nuclear_ionise");
        mtFeed(at, 32768, 95);
        shot(1, "mt/2_nuclear_transmute");
        mtFeed(at, 32768, 125);
        shot(1, "mt/3_nuclear_deposit");
        mtLoad(at, "minecraft:coal");
        mtFeed(at, 32768, 150);
        shot(1, "mt/4_lattice");
        mtLoad(at, "minecraft:netherrack");
        mtFeed(at, 32768, 12);
        shot(1, "mt/5_molecular_continuous");
        mtLoad(at, "minecraft:wither_skeleton_skull");
        mtFeed(at, 1_200_000, 50);
        shot(1, "mt/6_exotic");
        mtLoad(at, "minecraft:iron_ingot");
        mtFeed(at, 32768, 75);
        mtFeed(at, 4096, 60);
        shot(1, "mt/7_low_power");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_molecular_transformer mt
                && mt.getItemHandler() instanceof IItemHandlerModifiable h) h.setStackInSlot(0, ItemStack.EMPTY);
        });
        shot(30, "mt/8_idle");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Puts 64 of {@code id} in the transformer's input and empties the output. */
    private static void mtLoad(BlockPos at, String id) {
        server(2, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_molecular_transformer mt
                && mt.getItemHandler() instanceof IItemHandlerModifiable h) {
                h.setStackInSlot(0, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), 64));
                h.setStackInSlot(1, ItemStack.EMPTY);
            }
        });
    }

    /** Sets the transformer's buffer to {@code perTick} EU on each of the next {@code ticks} ticks, then logs its state. */
    private static void mtFeed(BlockPos at, long perTick, int ticks) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                if (sp.serverLevel().getBlockEntity(at) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(perTick);
            });
        }
        server(0, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_molecular_transformer mt) {
                Singularity_Iteration.LOGGER.warn("[mt] progress={} working={} recipeEU={} euPerTick={} in={} out={}", mt.getRecipePercent(), mt.isWorking(), mt.getRecipeEU(), mt.getLastEnergyPerTick(),
                    mt.getItemHandler().getStackInSlot(0), mt.getItemHandler().getStackInSlot(1));
            }
        });
    }

    /**
     * Scene "pump" (-Dsi.capture.scene=pump), 0.1.11.7: the pump screen. A lava pool deeper in the middle is surveyed and
     * drained (keep level set), then turned into water (an infinite pool), then a second pump discharges lava into a pit.
     */
    private static void scenePump() {
        BlockPos pump = new BlockPos(6, -61, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            for (int z = 4; z <= 12; z++) {
                int depth = 1 + (z >= 6 && z <= 10 ? 1 : 0) + (z >= 7 && z <= 9 ? 1 : 0);
                for (int x = 3; x <= 9; x++) for (int y = -61; y > -61 - depth; y--)
                    level.setBlock(new BlockPos(x, y, z), Blocks.LAVA.defaultBlockState(), 3);
            }
            level.setBlock(pump, block("producer/block_pump_elc").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.SOUTH), 3);
            sp.teleportTo(level, 6.5, -60, -1.5, 0, 30);
        });
        server(5, sp -> openAt(sp, pump));
        pumpFeed(pump, 60);
        shot(1, "pump/1_lava_pool");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(pump) instanceof mio_icif_pump_elc p)
                for (int i = 0; i < 4; i++) p.handleButton(5);                     // keep 40 buckets
        });
        pumpFeed(pump, 240);
        shot(1, "pump/2_lava_draining");
        server(1, sp -> {
            var level = sp.serverLevel();
            // the same basin, refilled with water (lava left in it would turn to obsidian where the water touches it)
            for (int z = 4; z <= 12; z++) {
                int depth = 1 + (z >= 6 && z <= 10 ? 1 : 0) + (z >= 7 && z <= 9 ? 1 : 0);
                for (int x = 3; x <= 9; x++) for (int y = -61; y > -61 - depth; y--)
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
            for (int z = 4; z <= 12; z++) {
                int depth = 1 + (z >= 6 && z <= 10 ? 1 : 0) + (z >= 7 && z <= 9 ? 1 : 0);
                for (int x = 3; x <= 9; x++) for (int y = -61; y > -61 - depth; y--)
                    level.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState(), 3);
            }
        });
        pumpFeed(pump, 160);
        shot(1, "pump/3_water_infinite");
        // a second pump pours lava into an empty pit (lava does not spread into new sources, so the fill stays visible)
        BlockPos pump2 = new BlockPos(24, -60, 6);
        server(2, sp -> {
            var level = sp.serverLevel();
            sp.closeContainer();
            for (int x = 21; x <= 27; x++) for (int z = 4; z <= 8; z++) for (int y = -61; y >= -63; y--)
                level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pump2, block("producer/block_pump_elc").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN), 3);
            if (level.getBlockEntity(pump2) instanceof mio_icif_pump_elc p) {
                p.handleButton(0);
                p.handleButton(8);
                p.getFluidHandler().fill(new FluidStack(Fluids.LAVA, 8000),
                    IFluidHandler.FluidAction.EXECUTE);
            }
            sp.teleportTo(level, 24.5, -60, 1.5, 0, 30);
        });
        server(5, sp -> openAt(sp, pump2));
        pumpFeed(pump2, 120);
        shot(1, "pump/4_discharge");
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static void openAt(ServerPlayer sp, BlockPos at) {
        var level = sp.serverLevel();
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
        level.getBlockState(at).useWithoutItem(level, sp, hit);
    }

    /** Keeps the pump's small buffer full for {@code ticks} ticks. */
    private static void pumpFeed(BlockPos at, int ticks) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                if (sp.serverLevel().getBlockEntity(at) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(20);
                // a pipe that takes the pumped fluid away (the tank never fills up and stalls the pump)
                if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_pump_elc p
                        && !p.discharging())
                    p.getFluidHandler().drain(8000, IFluidHandler.FluidAction.EXECUTE);
            });
        }
    }

    /**
     * Scene "poly" (-Dsi.capture.scene=poly), 0.1.11.8: the Particle Polymerizer screen. Iron ingots on a chain to neutron
     * plate, shot in each of the three steps (the job progress is set directly, a step takes 75 s), then coal to diamond,
     * then idle.
     */
    private static void scenePoly() {
        BlockPos at = new BlockPos(0, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(at, block("producer/block_neutron_polymerizer").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
            polyInput(sp, at, new ItemStack(Items.IRON_INGOT, 16));
        });
        server(5, sp -> openAt(sp, at));
        server(2, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_neutron_polymerizer p) {
                p.cycleTarget();
                p.cycleTarget();                                                    // nano living metal, then neutron plate
            }
        });
        polyFeed(at, 50);
        polyJob(at, 600);
        polyFeed(at, 6);
        shot(1, "poly/1_chain_step1");
        polyJob(at, 1500 + 800);
        polyFeed(at, 6);
        shot(1, "poly/2_chain_step2");
        polyJob(at, 3000 + 1100);
        polyFeed(at, 25);
        shot(1, "poly/3_neutron_plate");
        server(1, sp -> polyInput(sp, at, new ItemStack(Items.COAL, 16)));
        polyFeed(at, 4);
        polyJob(at, 900);
        polyFeed(at, 6);
        shot(1, "poly/4_coal_diamond");
        server(1, sp -> polyInput(sp, at, ItemStack.EMPTY));
        polyFeed(at, 20);
        shot(1, "poly/5_idle");
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static void polyInput(ServerPlayer sp, BlockPos at, ItemStack stack) {
        if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_neutron_polymerizer p
                && p.getItemHandler() instanceof IItemHandlerModifiable h)
            h.setStackInSlot(p.getSlotLayout().getInputSlots()[0], stack);
    }

    /** Sets the job progress (a step takes 1500 ticks; the scene jumps through them). */
    private static void polyJob(BlockPos at, double ticks) {
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_neutron_polymerizer p) {
                try {
                    var f = p.getClass().getDeclaredField("jobProgress");
                    f.setAccessible(true);
                    f.setDouble(p, ticks);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        });
    }

    private static void polyFeed(BlockPos at, int ticks) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                if (sp.serverLevel().getBlockEntity(at) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(2_304_000L);
            });
        }
    }

    /**
     * Scene "reactor" (-Dsi.capture.scene=reactor), 0.1.11.21: the control room. A nine-column reactor (six chambers)
     * with quad uranium rods and golden vents, the hull started at 55 % with the trip at 70 %, run for 40 cycles.
     */
    private static void sceneReactor() {
        BlockPos core = new BlockPos(0, -57, 6);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(core, block("generator/block_nuclear_reactor_generator").defaultBlockState(), 3);
            for (Direction d : Direction.values()) level.setBlock(core.relative(d), block("reactor/block_reactor_chamber").defaultBlockState(), 3);
            level.setBlock(core.east(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -57, 2.5, 0, 10);
        });
        server(25, sp -> {
            if (!(sp.serverLevel().getBlockEntity(core) instanceof mio_icif_nuclear_reactor_generator r)) return;
            var quad = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor/item_reactor_uranium_quad"));
            var vent = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor/item_reactor_golden_vent"));
            int[][] rods = {{1, 1}, {1, 4}, {1, 7}, {4, 1}, {4, 4}, {4, 7}};
            for (int[] rc : rods) {
                r.getItemHandler().insertItem(rc[0] * 9 + rc[1], new ItemStack(quad), false);
                for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                    int row = rc[0] + d[0], col = rc[1] + d[1];
                    if (row >= 0 && row < 6 && col >= 0 && col < 9) r.getItemHandler().insertItem(row * 9 + col, new ItemStack(vent), false);
                }
            }
            r.setScramSetpoint(70);
            r.getHeatStorage().setHeat(5500);
        });
        server(1, sp -> openAt(sp, core));
        server(800, sp -> {});
        shot(1, "reactor/1_control_room");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(core) instanceof mio_icif_nuclear_reactor_generator r) r.scram();
        });
        server(60, sp -> {});
        shot(1, "reactor/2_tripped");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "reactor_card" (-Dsi.capture.scene=reactor_card), 0.1.11.76: the reactor config card. Reactor A (nine columns)
     * gets a layout and a blank card is imported; reactor B gets the card exported (faded parts, a wrong part in red),
     * then the fill; a steam reactor shows the same controls on the fluid screen.
     */
    private static void sceneReactorCard() {
        BlockPos a = new BlockPos(0, -57, 6), b = new BlockPos(5, -57, 6), s = new BlockPos(10, -57, 6);
        ResourceLocation quadId = ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor/item_reactor_uranium_quad");
        ResourceLocation ventId = ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor/item_reactor_golden_vent");
        int[][] rods = {{1, 1}, {1, 4}, {1, 7}, {4, 1}, {4, 4}, {4, 7}};
        Consumer<ServerPlayer> cardIn = sp -> {
            var m = sp.containerMenu;
            var inv = sp.getInventory();
            for (int i = 0; i < inv.items.size(); i++)
                if (inv.items.get(i).getItem() instanceof ReactorConfigCardItem) {
                    m.getSlot(m.slots.size() - 1).set(inv.removeItemNoUpdate(i));
                    return;
                }
        };
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            for (BlockPos core : new BlockPos[] {a, b}) {
                level.setBlock(core, block("generator/block_nuclear_reactor_generator").defaultBlockState(), 3);
                for (Direction d : Direction.values()) level.setBlock(core.relative(d), block("reactor/block_reactor_chamber").defaultBlockState(), 3);
            }
            level.setBlock(s, block("generator/block_steam_reactor").defaultBlockState(), 3);
            for (Direction d : Direction.values()) level.setBlock(s.relative(d), block("reactor/block_steam_reactor_chamber").defaultBlockState(), 3);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 2.5, -57, 2.5, 0, 10);
            sp.getInventory().clearContent();
            sp.getInventory().add(new ItemStack(mio_icif_reactors.REACTOR_CONFIG_CARD.get()));
        });
        server(25, sp -> {
            if (!(sp.serverLevel().getBlockEntity(a) instanceof mio_icif_nuclear_reactor_generator r)) return;
            for (int[] rc : rods) {
                r.getItemHandler().insertItem(rc[0] * 9 + rc[1], new ItemStack(BuiltInRegistries.ITEM.get(quadId)), false);
                for (int[] d : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                    int row = rc[0] + d[0], col = rc[1] + d[1];
                    if (row >= 0 && row < 6 && col >= 0 && col < 9) r.getItemHandler().insertItem(row * 9 + col, new ItemStack(BuiltInRegistries.ITEM.get(ventId)), false);
                }
            }
        });
        // 1: import on reactor A (the status line reports it)
        server(1, sp -> openAt(sp, a));
        server(20, sp -> { cardIn.accept(sp); sp.containerMenu.clickMenuButton(sp, 20); });
        client(1, () -> hoverGui = new int[]{17, 248});   // over the import button
        shot(20, "reactor_card/1_import");
        // 2: export on reactor B: faded parts; one real rod, one wrong part (a vent where a rod goes)
        client(1, () -> hoverGui = new int[]{-4000, 4000});
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> {
            if (sp.serverLevel().getBlockEntity(b) instanceof mio_icif_nuclear_reactor_generator r) {
                r.getItemHandler().insertItem(13, new ItemStack(BuiltInRegistries.ITEM.get(quadId)), false);
                r.getItemHandler().insertItem(10, new ItemStack(BuiltInRegistries.ITEM.get(ventId)), false);
            }
            openAt(sp, b);
        });
        server(20, sp -> {
            cardIn.accept(sp);
            sp.containerMenu.clickMenuButton(sp, 21);
            sp.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(quadId), 3));
            sp.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(ventId), 12));
        });
        client(1, () -> hoverGui = new int[]{14 + 4 * 18 + 8, 20 + 4 * 18 + 8});   // over the faded rod at row 4, column 4
        shot(20, "reactor_card/2_export");
        client(1, () -> hoverGui = new int[]{14 + 18 + 8, 20 + 18 + 8});   // over the wrong part
        shot(5, "reactor_card/2b_wrong_part");
        // 3: fill from the inventory (3 rods, 12 vents: not enough for all)
        client(1, () -> hoverGui = new int[]{53, 248});   // over the fill button
        server(1, sp -> sp.containerMenu.clickMenuButton(sp, 23));
        shot(20, "reactor_card/3_fill");
        // 4: the steam reactor's fluid screen with the card exported
        client(1, () -> hoverGui = new int[]{-4000, 4000});
        server(1, ServerPlayer::closeContainer);
        server(5, sp -> openAt(sp, s));
        server(20, sp -> { cardIn.accept(sp); sp.containerMenu.clickMenuButton(sp, 21); });
        shot(20, "reactor_card/4_steam_export");
        client(1, () -> hoverGui = new int[]{13, 192});   // over the import button of the fluid screen
        shot(5, "reactor_card/5_steam_tooltip");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "fusion_coils" (-Dsi.capture.scene=fusion_coils), 0.1.11.94: the tokamak as laid out, cold: the east column of
     * ports (disruption mitigation, cryogenic, exhaust), a corner toroidal coil's outer leg (closed at y = +-2), the coil faces
     * (narrow edge, copper sides, cross-section on top) and the whole torus.
     */
    private static void sceneFusionCoils() {
        BlockPos c = new BlockPos(30, -55, 10);   // as in "fusion": the torus's centre at (18, -55, 6)
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            look(sp, 44.5, -45, 28.5, 130, 16);
        });
        server(20, sp -> {
            FusionDemo.placeStructure(sp.serverLevel(), c);
            FusionDemo.equip(sp.serverLevel(), c, false);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); hoverGui = null; mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(80, "fusion_coils/1_overview");
        server(1, sp -> look(sp, 35.5, -54, 6.5, 129, 8));
        shot(40, "fusion_coils/2_east_ports");
        server(1, sp -> look(sp, 31.5, -55, -6.5, 45, 0));
        shot(40, "fusion_coils/3_corner_coil");
        server(1, sp -> look(sp, 33.5, -48, -9.5, 40, 35));
        shot(40, "fusion_coils/4_corner_from_above");
        server(1, sp -> look(sp, 18.5, -44, 25.5, 180, 40));
        shot(40, "fusion_coils/5_south_side");
        client(80, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "fusion" (-Dsi.capture.scene=fusion), 0.1.11.93: the tokamak demonstration of the sample world
     * ({@code FusionDemo}): the reactor ready and cold, its instructions, then the lever is pulled and the controller screen is
     * shot in each stage (magnet cooling, solenoid charging, heating, ignition, full power), then the running reactor from
     * outside and the GESU it charges. Each shot logs the controller's values ("[fusioncapture]").
     */
    /**
     * Scene "fusion_meltdown", 0.1.11.137: the demonstration tokamak burning, then its blanket overheated: the default
     * meltdown (the magnets' stored energy as an ordinary blast, a contaminated zone) from outside, before and after.
     */
    /**
     * Scene "fusion_fx", 0.1.11.139: the plasma through the demonstration's east viewports: the breakdown, the plasma growing,
     * the burn, then a disruption (a toroidal field coil block broken) and its collapse; and the viewports from outside.
     */
    /**
     * Scene "fusion_ctm", 0.1.11.140: the connected model (ConnectedModel): 3 x 3 walls of the vacuum vessel, the viewport, the
     * blanket, the toroidal and the poloidal field coil side by side (with a lone block before each), an L of vessel walls and a
     * 2 x 2 x 2 vessel block for the corners; then the tokamak.
     */
    private static void sceneFusionCtm() {
        String[] names = {"vacuum_vessel", "viewport", "blanket", "toroidal_coil", "poloidal_coil"};
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            sp.setGameMode(GameType.CREATIVE);
            for (int i = 0; i < names.length; i++) {
                var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "fusion/block_fusion_" + names[i]));
                int x0 = -40 + i * 5;
                for (int dx = 0; dx < 3; dx++)
                    for (int dy = 0; dy < 3; dy++) level.setBlock(new BlockPos(x0 + dx, -60 + dy, -30), block.defaultBlockState(), 3);
                level.setBlock(new BlockPos(x0 + 1, -60, -26), block.defaultBlockState(), 3);   // a lone one in front
            }
            var vessel = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "fusion/block_fusion_vacuum_vessel"));
            for (int k = 0; k < 4; k++) { level.setBlock(new BlockPos(-14 + k, -60, -30), vessel.defaultBlockState(), 3); level.setBlock(new BlockPos(-14, -60, -30 + k), vessel.defaultBlockState(), 3); }
            for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++)
                level.setBlock(new BlockPos(-8 + dx, -60 + dy, -30 + dz), vessel.defaultBlockState(), 3);
            look(sp, -29, -58.5, -21, 180, 12);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(60, "fusion_ctm/1_walls");
        server(1, sp -> look(sp, -37.5, -58.5, -25.5, 180, 10));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(30, "fusion_ctm/2_vessel_viewport_close");
        server(1, sp -> look(sp, -26.5, -58.5, -25.5, 180, 10));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(30, "fusion_ctm/3_coils_close");
        server(1, sp -> look(sp, -9, -57, -24, 200, 30));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(30, "fusion_ctm/4_corners");
        server(1, sp -> {
            FusionDemo.placeStructure(sp.serverLevel(), new BlockPos(30, -55, 10));
            look(sp, 44.5, -45, 28.5, 130, 16);
        });
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(80, "fusion_ctm/5_tokamak");
        server(1, sp -> look(sp, 33.0, -53, 9, 120, 8));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(30, "fusion_ctm/6_tokamak_close");
        client(40, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "viewport_ctm", 0.1.11.149: the diagnostic viewport's connected texture: a 3 x 3 wall, a ring of 8 (the middle
     * missing), an L of three and a lone viewport, before two rows of vacuum vessel blocks (seen through the glass); from the
     * front, at an angle and close up. Waits for the world (the first server step of a scene is skipped while there is no player).
     */
    private static void sceneViewportCtm() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        until(600, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().getSingleplayerServer() != null);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            sp.setGameMode(GameType.CREATIVE);
            var viewport = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "fusion/block_fusion_viewport")).defaultBlockState();
            var vessel = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "fusion/block_fusion_vacuum_vessel")).defaultBlockState();
            BlockPos o = new BlockPos(0, -60, -20);
            for (int dx = 0; dx < 3; dx++)
                for (int dy = 0; dy < 3; dy++) {
                    level.setBlock(o.offset(dx, dy, 0), viewport, 3);                                 // the 3 x 3 wall
                    if (dx != 1 || dy != 1) level.setBlock(o.offset(4 + dx, dy, 0), viewport, 3);    // the ring of 8
                }
            for (BlockPos p : new BlockPos[] {o.offset(8, 0, 0), o.offset(9, 0, 0), o.offset(8, 1, 0), o.offset(11, 0, 0)})
                level.setBlock(p, viewport, 3);                                                          // the L and the lone one
            for (int x = -1; x <= 12; x++)
                for (int y = 0; y < 2; y++) level.setBlock(o.offset(x, y, -3), vessel, 3);              // behind the glass
            look(sp, 6.0, -59, -11, 180, 8);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        client(60, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "viewport_ctm/1_front");
        server(1, sp -> look(sp, 14.5, -58, -13, 140, 12));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "viewport_ctm/2_angle");
        server(1, sp -> look(sp, 1.5, -59.6, -16.0, 180, 2));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "viewport_ctm/3_close");
        client(40, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "slot_silhouettes", 0.1.11.151: the empty slots of machines show what goes there, as vanilla's armour slots: each
     * machine placed, its screen opened by a right click (as a player opens it) and shot: the condenser (vents, battery), the
     * canner, the electric furnace, the heat generator (coils), the steam kinetic generator (turbine), the RTG (pellets), the wind
     * kinetic generator (rotor), the fluid heat generator (cells), the miner (drill, scanner) and the fusion fuel injection port.
     */
    private static void sceneSlotSilhouettes() {
        String[][] machines = {
            {"condenser", "producer/block_condenser"},
            {"canner", "producer/block_canner_elc"},
            {"furnace", "producer/block_furnace_elc"},
            {"heat_generator", "hugenerator/block_heat_generator_elc", "heat_generator/block_heat_generator_elc"},
            {"steam_kinetic", "kugenerator/block_steam_kinetic_generator", "kinetic_generator/block_steam_kinetic_generator",
                "producer/block_steam_kinetic_generator", "block_steam_kinetic_generator"},
            {"rtg", "generator/block_rt_generator"},
            {"wind", "kugenerator/block_wind_kinetic_generator", "kinetic_generator/block_wind_kinetic_generator"},
            {"fluid_heat", "hugenerator/block_fluid_heat_generator", "heat_generator/block_fluid_heat_generator"},
            {"miner", "producer/block_miner_elc", "block_miner_elc"},
            {"fusion_fuel_port", "fusion/block_fusion_fuel_port"}};
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        until(600, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().getSingleplayerServer() != null);
        server(40, sp -> {
            sp.serverLevel().setDayTime(6000);
            sp.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, sp.serverLevel().getServer());
            sp.setGameMode(GameType.CREATIVE);
        });
        for (int i = 0; i < machines.length; i++) {
            String[] m = machines[i];
            BlockPos at = new BlockPos(3 * i, -60, 6);
            server(5, sp -> {
                var level = sp.serverLevel();
                Block block = null;
                for (int k = 1; k < m.length && block == null; k++) {
                    var id = ResourceLocation.fromNamespaceAndPath("mio_icif", m[k]);
                    if (BuiltInRegistries.BLOCK.containsKey(id)) block = BuiltInRegistries.BLOCK.get(id);
                }
                if (block == null) { Singularity_Iteration.LOGGER.warn("Capture: no block for {}", m[0]); return; }
                level.setBlock(at, block.defaultBlockState(), 3);
                look(sp, at.getX() + 0.5, -60, at.getZ() - 2.5, 0, 20);
                var hit = new BlockHitResult(at.getCenter(), Direction.NORTH, at, false);
                level.getBlockState(at).useWithoutItem(level, sp, hit);
            });
            client(25, () -> { CaptureDirector.hoverGui = null; });
            shot(1, "slot_silhouettes/" + (i + 1) + "_" + m[0]);
            client(1, () -> { if (Minecraft.getInstance().player != null) Minecraft.getInstance().player.closeContainer(); });
        }
        client(40, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "solar_models", 0.1.11.154: the eight solar panels with SCXSYGL's models, fronts to the camera, three cells apart;
     * behind them a grid of four advanced panels (left to right) with one cable to an MFSU, and a grid of four METS panels
     * (front to back) with cables under their wings. From the front, from the side, at an angle, the grids, and the screen of a
     * panel in a grid (the shared storage).
     */
    private static void sceneSolarModels() {
        String[] panels = {"block_solar_generator", "block_advanced_solar_panel", "block_hybrid_solar_panel", "block_ultimate_hybrid_solar_panel",
            "block_quantum_solar_panel", "block_mets_advanced_solar_generator", "block_photon_resonance_solar_generator",
            "block_ultimate_photon_resonance_solar_generator"};
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        until(600, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().getSingleplayerServer() != null);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            sp.setGameMode(GameType.CREATIVE);
            Function<String, Block> block = path ->
                BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
            var facing = BlockStateProperties.HORIZONTAL_FACING;
            var south = Direction.SOUTH;
            for (int i = 0; i < panels.length; i++)
                level.setBlock(new BlockPos(3 * i, -60, -20), block.apply("generator/" + panels[i]).defaultBlockState().setValue(facing, south), 3);
            // the advanced grid: left to right, one cable to an MFSU
            for (int i = 0; i < 4; i++)
                level.setBlock(new BlockPos(i, -60, -27), block.apply("generator/block_advanced_solar_panel").defaultBlockState().setValue(facing, south), 3);
            level.setBlock(new BlockPos(4, -60, -27), block.apply("wiring/cable/block_glass_cable").defaultBlockState(), 3);
            level.setBlock(new BlockPos(5, -60, -27), block.apply("wiring/block_mfsu").defaultBlockState(), 3);
            // the METS grid: front to back, cables under the wings on one side
            for (int i = 0; i < 4; i++) {
                level.setBlock(new BlockPos(12, -60, -30 + i), block.apply("generator/block_mets_advanced_solar_generator").defaultBlockState().setValue(facing, south), 3);
                level.setBlock(new BlockPos(13, -60, -30 + i), block.apply("wiring/cable/block_glass_cable").defaultBlockState(), 3);
            }
            look(sp, 10.5, -57.5, -11.5, 180, 14);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        client(60, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "solar_models/1_front");
        server(1, sp -> look(sp, -6.5, -58.0, -19.5, 270, 12));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "solar_models/2_side");
        server(1, sp -> look(sp, 4.5, -57.0, -14.5, 210, 22));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "solar_models/3_angle_left");
        server(1, sp -> look(sp, 18.5, -57.0, -14.5, 150, 22));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "solar_models/4_angle_right");
        server(1, sp -> look(sp, 7.5, -56.5, -21.0, 160, 30));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "solar_models/5_grids");
        server(1, sp -> {
            var level = sp.serverLevel();
            BlockPos at = new BlockPos(1, -60, -27);
            look(sp, 1.5, -60, -24.5, 180, 20);
            var hit = new BlockHitResult(at.getCenter(), Direction.SOUTH, at, false);
            level.getBlockState(at).useWithoutItem(level, sp, hit);
        });
        client(30, () -> { CaptureDirector.hoverGui = null; Minecraft.getInstance().options.hideGui = false; });
        shot(1, "solar_models/6_grid_screen");
        client(40, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "tesu_preview", 0.1.11.157: the TESU (太级储电罐) structure from data/mio_icif/multiblock/tesu.json, built with the
     * placeholder blocks of the sample world (machine hull, reinforced glass, redstone blocks as cells, the GESU core and modules,
     * a lightning rod), and a cutaway with the front-right quarter removed; from the front, at an angle and from above.
     */
    private static void sceneTesuPreview() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        until(600, () -> Minecraft.getInstance().player != null && Minecraft.getInstance().getSingleplayerServer() != null);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            sp.setGameMode(GameType.CREATIVE);
            Function<String, BlockState> block = id ->
                BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
            try (var in = CaptureDirector.class.getResourceAsStream("/data/mio_icif/multiblock/tesu.json")) {
                var layout = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                BlockPos full = new BlockPos(0, -60, -30), cut = new BlockPos(12, -60, -30);
                for (var e : layout.getAsJsonArray("blocks")) {
                    var b = e.getAsJsonArray();
                    int x = b.get(0).getAsInt(), y = b.get(1).getAsInt(), z = b.get(2).getAsInt();
                    String role = b.get(3).getAsString();
                    // 0.1.11.157: the real TESU blocks (the sample world still has placeholders)
                    var state = switch (role) {
                        case "casing" -> block.apply("mio_icif:wiring/block_tesu_casing");
                        case "glass" -> block.apply("mio_icif:build/block_alloy_glass");
                        case "cell" -> block.apply("mio_icif:wiring/block_tesu_cell");
                        case "controller" -> block.apply("mio_icif:wiring/block_tesu_controller")
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
                        case "port" -> block.apply(z == 0 || z == 4 ? "mio_icif:wiring/block_tesu_output" : "mio_icif:wiring/block_tesu_input");
                        default -> throw new IllegalStateException("unknown TESU role " + role);   // 0.1.11.166: no electrode
                    };
                    // the front (local z = 0) faces south, towards the camera
                    level.setBlock(full.offset(6 - x, y, 6 - z), state, 3);
                    if (!(x >= 3 && z <= 3)) level.setBlock(cut.offset(6 - x, y, 6 - z), state, 3);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            look(sp, 9.5, -56, -6.5, 180, 12);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        client(60, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "tesu_preview/1_front");
        server(1, sp -> look(sp, -6.5, -52, -10.5, 220, 22));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "tesu_preview/2_angle");
        server(1, sp -> look(sp, 22.5, -52, -14.5, 130, 25));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "tesu_preview/3_cutaway");
        server(1, sp -> look(sp, 3.5, -38, -21.5, 180, 65));
        client(30, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(1, "tesu_preview/4_above");
        // the controller's screen once the structure has formed (it checks every second)
        server(40, sp -> {
            var level = sp.serverLevel();
            BlockPos at = new BlockPos(3, -59, -24);   // the controller: local (3, 1, 0) turned to face south
            look(sp, 3.5, -60, -21.5, 180, 15);
            level.getBlockState(at).useWithoutItem(level, sp, new BlockHitResult(at.getCenter(), Direction.SOUTH, at, false));
        });
        client(30, () -> { CaptureDirector.hoverGui = null; Minecraft.getInstance().options.hideGui = false; });
        shot(1, "tesu_preview/5_screen");
        client(40, () -> Minecraft.getInstance().stop());
    }

    private static void sceneFusionFx() {
        BlockPos c = new BlockPos(30, -55, 10);
        var ref = new AtomicReference<FusionControllerBlockEntity>();
        var lever = new AtomicReference<BlockPos>();
        Function<FusionPlasma.State, BooleanSupplier> reached =
            st -> () -> ref.get() != null && ref.get().plasma().state() == st;
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(18000);   // night: the glow reads better
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            sp.setGameMode(GameType.CREATIVE);
            look(sp, 32.5, -55, 6.5, 90, 0);
        });
        server(20, sp -> {
            var level = sp.serverLevel();
            FusionDemo.placeStructure(level, c);
            lever.set(FusionDemo.equip(level, c, false));
            if (level.getBlockEntity(c) instanceof FusionControllerBlockEntity f) ref.set(f);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        until(400, () -> ref.get() != null && ref.get().isFormed());
        server(1, sp -> look(sp, 32.5, -55, 6.5, 90, 0));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(20, "fusion_fx/1_viewports_cold");
        server(1, sp -> FusionDemo.lever(sp.serverLevel(), lever.get(), true));
        until(2400, reached.apply(FusionPlasma.State.HEATING));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(4, "fusion_fx/2_breakdown");
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(36, "fusion_fx/3_growing");
        until(1200, reached.apply(FusionPlasma.State.BURNING));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(200, "fusion_fx/4_burning");
        server(1, sp -> look(sp, 44.5, -45, 28.5, 130, 16));
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(30, "fusion_fx/5_outside_night");
        server(1, sp -> look(sp, 32.5, -55, 6.5, 90, 0));
        // a toroidal field coil block broken: the structure goes, the plasma disrupts
        server(20, sp -> {
            var level = sp.serverLevel();
            BlockPos centre = new BlockPos(18, -55, 6);
            for (BlockPos p : BlockPos.betweenClosed(centre.offset(-13, -6, -13), centre.offset(13, 6, 13)))
                if (level.getBlockState(p).is(mio_icif_blocks.FUSION_TOROIDAL_COIL.get()) && p.getX() < 10) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    break;
                }
        });
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(3, "fusion_fx/6_disruption_flare");
        client(1, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
        shot(12, "fusion_fx/7_disruption_collapse");
        client(60, () -> Minecraft.getInstance().stop());
    }

    private static void sceneFusionMeltdown() {
        BlockPos c = new BlockPos(30, -55, 10);
        var ref = new AtomicReference<FusionControllerBlockEntity>();
        var lever = new AtomicReference<BlockPos>();
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            sp.setGameMode(GameType.CREATIVE);
            look(sp, 44.5, -45, 28.5, 130, 16);
        });
        server(20, sp -> {
            var level = sp.serverLevel();
            FusionDemo.placeStructure(level, c);
            lever.set(FusionDemo.equip(level, c, false));
            if (level.getBlockEntity(c) instanceof FusionControllerBlockEntity f) ref.set(f);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        until(400, () -> ref.get() != null && ref.get().isFormed());
        server(1, sp -> FusionDemo.lever(sp.serverLevel(), lever.get(), true));
        until(3000, () -> ref.get() != null && ref.get().plasma().state() == FusionPlasma.State.BURNING);
        server(40, sp -> look(sp, 44.5, -45, 28.5, 130, 16));
        shot(10, "fusion_meltdown/1_burning");
        server(1, sp -> {
            ref.get().devOverheat();
            org.slf4j.LoggerFactory.getLogger(CaptureDirector.class).info("[fusioncapture] overheat | hull {}/{} | formed {}", ref.get().hull(), ref.get().maxHull(), ref.get().isFormed());
        });
        server(1, sp -> org.slf4j.LoggerFactory.getLogger(CaptureDirector.class).info("[fusioncapture] next tick | hull {}/{} | removed {} | block {}",
            ref.get().hull(), ref.get().maxHull(), ref.get().isRemoved(), sp.serverLevel().getBlockState(c).getBlock()));
        server(60, sp -> {
            var level = sp.serverLevel();
            BlockPos centre = new BlockPos(18, -55, 6);
            org.slf4j.LoggerFactory.getLogger(CaptureDirector.class).info("[fusioncapture] meltdown | console {} | radiation at centre {} | zone {}",
                level.getBlockState(c).getBlock(), String.format("%.2f",
                    NukeRadiationZoneManager.getRadiationIntensity(level, centre)),
                NukeRadiationZoneManager.isInRadiationZone(level, centre.offset(40, 0, 0)));
            look(sp, 44.5, -45, 28.5, 130, 16);
        });
        shot(20, "fusion_meltdown/2_after");
        server(1, sp -> look(sp, 18.5, -40, 6.5, 0, 89));
        shot(30, "fusion_meltdown/3_crater_from_above");
        client(80, () -> Minecraft.getInstance().stop());
    }

    private static void sceneFusion() {
        BlockPos c = new BlockPos(30, -55, 10);   // the structure stands on the grass (y -61) from x 6 to 30, z -6 to 18
        BlockPos gesu = new BlockPos(22, -59, -9);
        var ref = new AtomicReference<FusionControllerBlockEntity>();
        var lever = new AtomicReference<BlockPos>();
        Function<FusionPlasma.State, BooleanSupplier> reached =
            s -> () -> ref.get() != null && ref.get().plasma().state() == s;
        Consumer<String> log = name -> {
            var f = ref.get();
            if (f == null) return;
            org.slf4j.LoggerFactory.getLogger(CaptureDirector.class).info("[fusioncapture] {} | state {} | {} keV | fusion {} | output {} | stored {} | buffer {} | D {} | T {} | hull {}/{}",
                name, f.plasma().state(), String.format("%.2f", f.plasma().kev()), f.plasma().lastFusion(), f.output(), f.screenValues()[5], f.buffer(),
                f.deuterium(), f.tritium(), f.hull(), f.maxHull());
        };
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setWeatherParameters(6000, 0, false, false);
            sp.getAbilities().mayfly = true;
            look(sp, 44.5, -45, 28.5, 130, 16);
        });
        server(20, sp -> {
            var level = sp.serverLevel();
            FusionDemo.placeStructure(level, c);
            lever.set(FusionDemo.equip(level, c, true));
            if (level.getBlockEntity(c) instanceof FusionControllerBlockEntity f) ref.set(f);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        until(400, () -> ref.get() != null && ref.get().isFormed());
        shot(80, "fusion/1_overview_cold");
        server(1, sp -> look(sp, 33.0, -59.6, 18.1, 180, 12));
        shot(40, "fusion/2_instructions");
        server(1, sp -> look(sp, 37.5, -53, 17.5, 135, 11));
        shot(30, "fusion/3_controller_lever_supply");
        // the lever is pulled; the controller screen from here on
        server(1, sp -> {
            FusionDemo.lever(sp.serverLevel(), lever.get(), true);
            look(sp, 32.5, -55, 10.5, 90, 0);
        });
        server(5, sp -> openAt(sp, c));
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        until(100, reached.apply(FusionPlasma.State.COOLING));
        client(100, () -> log.accept("4_cooling"));
        shot(1, "fusion/4_gui_cooling");
        until(900, reached.apply(FusionPlasma.State.CHARGING));
        client(40, () -> log.accept("5_charging"));
        shot(1, "fusion/5_gui_charging");
        until(900, reached.apply(FusionPlasma.State.HEATING));
        client(30, () -> log.accept("6_heating"));
        shot(1, "fusion/6_gui_heating");
        until(1200, reached.apply(FusionPlasma.State.BURNING));
        client(5, () -> log.accept("7_ignition"));
        shot(1, "fusion/7_gui_ignition");
        until(2400, () -> ref.get() != null && ref.get().output() >= FusionPlasma.FULL_POWER);
        client(40, () -> log.accept("8_full_power"));
        shot(1, "fusion/8_gui_full_power");
        // 0.1.11.133: the plasma's power balance over the readouts
        client(1, () -> hoverGui = new int[]{176 + 40, 95 + 20});   // 0.1.11.138: the readout window
        shot(5, "fusion/8b_gui_balance");
        client(1, () -> hoverGui = new int[]{176 + 120, 18 + 36});   // the right-hand plasma
        shot(5, "fusion/8c_gui_figure_tip");
        client(1, () -> hoverGui = new int[]{-4000, 4000});
        // outside, running
        // without a screen the virtual mouse would turn the camera when the game grabs the mouse again: park it
        server(1, ServerPlayer::closeContainer);
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); hoverGui = null; mc.setScreen(null); mc.options.hideGui = true; });
        server(10, sp -> look(sp, 44.5, -45, 28.5, 130, 16));
        server(30, sp -> look(sp, 44.5, -45, 28.5, 130, 16));
        shot(10, "fusion/9_overview_running");
        server(1, sp -> look(sp, 27.5, -56, -13.5, 45, 14));
        server(30, sp -> look(sp, 27.5, -56, -13.5, 45, 14));
        shot(10, "fusion/10_output_gesu");
        server(1, sp -> { look(sp, 24.5, -58.5, -12.5, 30, 10); openAt(sp, gesu); });
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        client(30, () -> log.accept("11_gesu"));
        shot(1, "fusion/11_gesu_gui");
        server(1, ServerPlayer::closeContainer);
        client(80, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "disguise" (-Dsi.capture.scene=disguise), 0.1.11.24: disguised construction foam and disguised wires, as the
     * chunk mesh now draws them. A row of foam as stone, glass, grass, oak leaves and bricks; foamlogged tin cables
     * disguised as planks and grass, a bare one; behind them a 32 x 12 wall of disguised foam and a layer of disguised
     * cables. Logs the frame rate ("[disguisebench]", no frame cap, no vsync) looking at the wall.
     */
    private static void sceneDisguise() {
        String[] looks = {"stone", "glass", "grass_block", "oak_leaves", "bricks"};
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            var foam = block("build/block_construction_foam");
            var disguised = (BooleanProperty) foam.getStateDefinition().getProperty("disguised");
            for (int i = 0; i < looks.length; i++) disguiseFoam(level, new BlockPos(i * 2, -60, 6), foam, disguised, looks[i]);
            String[] wires = {"oak_planks", "grass_block", null};
            for (int i = 0; i < wires.length; i++) disguiseWire(level, new BlockPos(11 + i * 2, -60, 6), wires[i]);
            for (int x = -12; x < 20; x++) for (int y = 0; y < 12; y++) {
                disguiseFoam(level, new BlockPos(x, -60 + y, 14), foam, disguised, (x + y) % 3 == 0 ? "glass" : "stone");
                disguiseWire(level, new BlockPos(x, -60 + y, 15), "oak_planks");
            }
            look(sp, 4.5, -59, 1.5, 0, 5);
        });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            mc.getWindow().updateVsync(false);
        });
        client(60, () -> Minecraft.getInstance().setScreen(null));
        shot(40, "disguise/1_row");
        for (int k = 0; k < 3; k++) client(40, () -> org.slf4j.LoggerFactory.getLogger(CaptureDirector.class).info("[disguisebench] fps {}", Minecraft.getInstance().getFps()));
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static void disguiseFoam(ServerLevel level, BlockPos at, Block foam, BooleanProperty disguised, String look) {
        level.setBlock(at, foam.defaultBlockState().setValue(disguised, true), 3);
        if (level.getBlockEntity(at) instanceof mio_icif_block_foam_entity f)
            f.setDisguisedBlockId(ResourceLocation.withDefaultNamespace(look));
    }

    private static void disguiseWire(ServerLevel level, BlockPos at, String look) {
        var state = block("wiring/cable/block_tin_cable_1").defaultBlockState();
        // 0.1.11.33: a disguise needs foam (casing); without a look the cable stays bare
        if (look != null) state = mio_icif_block_wire.withCasing(state, WireCasing.DISGUISED_FOAM);
        level.setBlock(at, state, 3);
        if (look != null && level.getBlockEntity(at) instanceof mio_icif_wire w)
            w.setDisguisedBlockId(ResourceLocation.withDefaultNamespace(look));
    }

    static {
        if (OUT != null && "disguise".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneDisguise();
        }
    }

    /**
     * Scene "cables" (-Dsi.capture.scene=cables), 0.1.11.25: every wire block as a short run with a branch, in daylight,
     * close and from above; then the cable items and other redrawn items in the survival inventory.
     */
    private static BlockPos superconductorAt;

    private static void sceneCables() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            int i = 0;
            for (Block b : BuiltInRegistries.BLOCK) {
                if (!(b instanceof mio_icif_block_wire)) continue;
                int col = i % 6, row = i / 6;
                int bx = col * 4 - 10, bz = 4 + row * 3;
                for (int x = 0; x < 3; x++) level.setBlock(new BlockPos(bx + x, -60, bz), b.defaultBlockState(), 3);
                level.setBlock(new BlockPos(bx + 1, -60, bz + 1), b.defaultBlockState(), 3);
                level.setBlock(new BlockPos(bx + 1, -59, bz), b.defaultBlockState(), 3);
                if (BuiltInRegistries.BLOCK.getKey(b).getPath().equals("wiring/cable/block_superconducting_cable")) superconductorAt = new BlockPos(bx + 1, -60, bz);
                i++;
            }
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -55.5, 2.0, 0, 55);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(80, "cables/1_overview");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), -6.5, -58.3, 2.6, 0, 35));
        shot(40, "cables/2_close_left");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), 5.5, -58.3, 2.6, 0, 35));
        shot(40, "cables/3_close_right");
        server(1, sp -> { if (superconductorAt != null) sp.teleportTo(sp.serverLevel(), superconductorAt.getX() + 0.5, -58.6, superconductorAt.getZ() - 1.6, 0, 40); });
        shot(40, "cables/5_superconducting");
        // 0.1.11.33: every casing value on an insulated tin cable (the disguised ones look like stone), and a detector
        // cable under wet foam and set
        server(1, sp -> {
            var level = sp.serverLevel();
            var values = WireCasing.values();
            for (int i = 0; i < values.length + 2; i++) {
                boolean detector = i >= values.length;
                var casing = detector ? (i == values.length ? WireCasing.FOAM : WireCasing.CF_WALL) : values[i];
                var at = new BlockPos(-11 + i * 2, -60, -2);
                level.setBlock(at, mio_icif_block_wire.withCasing(block(detector ? "wiring/block_eu_detector_cable" : "wiring/cable/block_tin_cable_1").defaultBlockState(), casing), 3);
                if (casing.disguised && level.getBlockEntity(at) instanceof mio_icif_wire w)
                    w.setDisguisedBlockId(ResourceLocation.withDefaultNamespace("stone"));
            }
            sp.teleportTo(level, 0.5, -56.5, -13.5, 0, 22);
        });
        shot(40, "cables/6_casings");
        String[][] pages = {
            {"wiring/cable/block_tin_cable", "wiring/cable/block_tin_cable_1", "wiring/cable/block_cable_o", "wiring/cable/block_cable",
             "wiring/cable/block_gold_cable", "wiring/cable/block_gold_cable_1", "wiring/cable/block_gold_cable_2", "wiring/cable/block_iron_cable",
             "wiring/cable/block_iron_cable_1", "wiring/cable/block_iron_cable_2", "wiring/cable/block_iron_cable_3", "wiring/cable/block_glass_cable",
             "wiring/cable/block_superconducting_cable", "wiring/cable/block_eu_detector_cable", "wiring/cable/block_eu_splitter_cable",
             "wiring/cable/block_eu_fuse_cable", "wiring/cable/block_eu_breaker_cable", "build/item_cf_sprayer", "reactor/item_reactor_isotope_rod",
             "item_tool_od_scanner", "item_tool_ov_scanner", "item_tool_meter", "item_tool_wooden_treetap"}};
        client(1, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
        });
        server(1, sp -> {
            sp.getInventory().clearContent();
            int slot = 0;
            for (String id : pages[0]) {
                var stack = item(id);
                if (stack.isEmpty()) continue;
                sp.getInventory().setItem(slot++, stack);
            }
        });
        client(10, () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(20, "cables/4_inventory");
        // 0.1.11.30: the tooltip of the bare tin cable (hotbar slot 0), then the meter HUD on a powered cable
        client(1, () -> hoverGui = new int[]{8 + 8, 142 + 8});
        shot(10, "cables/7_tooltip");
        client(1, () -> { hoverGui = new int[]{-4000, 4000}; Minecraft.getInstance().setScreen(null); });
        server(1, sp -> {
            var level = sp.serverLevel();
            level.setBlock(new BlockPos(30, -60, 10), block("generator/block_thermal_generator").defaultBlockState(), 3);
            if (level.getBlockEntity(new BlockPos(30, -60, 10)) instanceof mio_icif_Thermal_Generator g)
                ((IItemHandlerModifiable) g.getItemHandler()).setStackInSlot(0, new ItemStack(Items.COAL, 64));
            for (int x = 31; x <= 35; x++) level.setBlock(new BlockPos(x, -60, 10), block("wiring/cable/block_tin_cable").defaultBlockState(), 3);
            place(level, new BlockPos(36, -60, 10), "wiring/block_bat_box", Direction.EAST);   // output away from the cable
            sp.getInventory().setItem(0, item("item_tool_meter"));
            sp.getInventory().selected = 0;
            sp.teleportTo(level, 33.5, -59.0, 8.0, 0, 40);
        });
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.player.getInventory().selected = 0; mc.options.hideGui = false; });
        shot(80, "cables/8_meter_hud");
        // 0.1.11.34: the settings of a new breaker in a tin line: flow not set, voltage following the line (32 EU)
        BlockPos breakerAt = new BlockPos(0, -60, 8);
        server(1, sp -> {
            var level = sp.serverLevel();
            level.setBlock(breakerAt.west(), block("wiring/cable/block_tin_cable_1").defaultBlockState(), 3);
            level.setBlock(breakerAt, block("wiring/block_eu_breaker_cable").defaultBlockState(), 3);
            level.setBlock(breakerAt.east(), block("wiring/cable/block_tin_cable_1").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -59, 6.5, 0, 30);
        });
        client(20, () -> ProtectionSettingsScreen.open(breakerAt));
        shot(30, "cables/9_protection");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "cables".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneCables();
        }
    }

    /** Scene "chunkloader" (-Dsi.capture.scene=chunkloader), 0.1.11.35: the chunk loader's map in the Nether (one grey before). */
    private static void sceneChunkLoader() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos at = new BlockPos(8, 70, 8);
        server(40, sp -> {
            var nether = sp.server.getLevel(Level.NETHER);
            sp.setGameMode(GameType.CREATIVE);
            sp.teleportTo(nether, at.getX() + 0.5, at.getY() + 2, at.getZ() - 1.5, 0, 40);
        });
        server(60, sp -> {
            var nether = sp.serverLevel();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) nether.setBlock(at.offset(x, -1, z), Blocks.NETHERRACK.defaultBlockState(), 3);
            nether.setBlock(at, block("producer/block_chunk_loader").defaultBlockState(), 3);
            if (nether.getBlockEntity(at) instanceof MenuProvider provider) sp.openMenu(provider, buf -> buf.writeBlockPos(at));
        });
        shot(60, "chunkloader/1_nether_map");
        // 0.1.11.38: the overworld map: a 3 x 3 loading, its running ring, two selected chunks waiting over a limit of 9
        BlockPos home = new BlockPos(8, -60, 8);
        client(1, () -> Minecraft.getInstance().setScreen(null));
        server(20, sp -> {
            var level = sp.server.overworld();
            sp.teleportTo(level, home.getX() + 0.5, home.getY() + 2, home.getZ() - 1.5, 0, 40);
        });
        server(40, sp -> {
            var level = sp.serverLevel();
            ChunkLoaderPolicy.configure(true, 9, 0, 0, -1, 1.0, true, false);
            level.setBlock(home, block("producer/block_chunk_loader").defaultBlockState(), 3);
            if (level.getBlockEntity(home) instanceof mio_icif_chunk_loader loader) {
                loader.getEnergyStorageInternal().setStored(2500);
                loader.selectArea(-1, -1, 1, 1, true);
                loader.selectArea(3, -3, 3, -2, true);
                sp.openMenu(loader, buf -> buf.writeBlockPos(home));
            }
        });
        shot(60, "chunkloader/2_overworld_map");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "chunkloader".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneChunkLoader();
        }
    }

    /**
     * Scene "wingman" (-Dsi.capture.scene=wingman), 0.1.11.39: the console's Armory page with suit 0 out as a Wingman ("Out"
     * row, the Wingman row and the count against the server limit).
     */
    private static void sceneWingman() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(8, -60, 12);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(level, 2.5, -60, 2.5, 0, 0);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[][] suits = {
                    {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                        new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY},
                    {new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.GOLDEN_CHESTPLATE), ItemStack.EMPTY, new ItemStack(Items.GOLDEN_BOOTS), ItemStack.EMPTY, ItemStack.EMPTY}};
                for (int st = 0; st < suits.length; st++)
                    for (int c = 0; c < 6; c++)
                        if (!suits[st][c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), suits[st][c], false);
                armory.rename(sp, 0, "Diamond Mk.II");
                armory.rename(sp, 1, "Parade Gold");
            }
            ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
            remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), armoryAt));
            if (!ArmorFeatureSlots.write(sp, "curio:charm:0", remote)) sp.getInventory().add(remote);
        });
        server(20, sp -> {
            if (sp.serverLevel().getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                var msg = WingmanService.deploy(sp, armory, 0,
                    WingmanMode.CLOSE);
                Singularity_Iteration.LOGGER.info("capture wingman: {}", msg.getString());
            }
        });
        client(40, () -> { Minecraft.getInstance().options.hideGui = false;
            Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()
                .tab(mio_icif_gui_armor_features.TAB_ARMORY)); });
        shot(50, "wingman/1_console_out");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(40, "wingman/2_escort");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingman();
        }
    }

    /**
     * Scene "wingman_ui" (-Dsi.capture.scene=wingman_ui), 0.1.11.40: the squad HUD (W1 / W3 by suit, an order), the command
     * wheel at GUI scale 3 and 4 (it scales to fit), the same in Chinese, and the holo table with its chips.
     */
    private static void sceneWingmanUi() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-6, -60, 10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, 0.5, 0, 10);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            ItemStack helmet = suitPiece("armor/item_armor_quantum_helmet", "entity_esp");
            SuitModules.install(helmet,
                UnitRef.of(SuitModuleType.HOLOMAP), 2);
            sp.setItemSlot(EquipmentSlot.HEAD, helmet);
            sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_quantum_chestplate", "entanglement_relay"));
            sp.setItemSlot(EquipmentSlot.LEGS, suitPiece("armor/item_armor_quantum_leggings"));
            sp.setItemSlot(EquipmentSlot.FEET, suitPiece("armor/item_armor_quantum_boots"));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.CHEST), new ItemStack(Items.DIAMOND_CHESTPLATE), false);
                inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.MAINHAND), new ItemStack(Items.DIAMOND_SWORD), false);
                inv.insertItem(mio_icif_armory.slotOf(2, ArmoryPiece.CHEST), new ItemStack(Items.IRON_CHESTPLATE), false);
                inv.insertItem(mio_icif_armory.slotOf(2, ArmoryPiece.MAINHAND), new ItemStack(Items.BOW), false);
                WingmanService.deploy(sp, armory, 2,
                    WingmanMode.AUTO);
                WingmanService.deploy(sp, armory, 0,
                    WingmanMode.CLOSE);
            }
            mob(level, EntityType.ZOMBIE, 0.5, -60, 14.5, true, sp);
        });
        server(60, sp -> {
            for (var w : WingmanService.of(sp)) {
                if (w.set() == 2) w.duty.order(WingmanOrder.HOLD, new Vec3(8.5, -60, 18.5), null);
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.guiScale().set(3); mc.resizeDisplay(); });
        shot(60, "wingman_ui/1_hud_en");
        Runnable wheel = () -> {
            Minecraft mc = Minecraft.getInstance();
            var target = new CommandWheelClient.Target(
                new Vec3(0.5, -60, 14.5), false, -1, null, 14);
            mc.setScreen(new CommandWheelScreen(target));
        };
        client(5, wheel);
        shot(20, "wingman_ui/2_wheel_scale3");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.guiScale().set(4); mc.resizeDisplay(); });
        client(5, wheel);
        shot(20, "wingman_ui/3_wheel_scale4");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.guiScale().set(3); mc.resizeDisplay();
            mc.getLanguageManager().setSelected("zh_cn"); mc.options.languageCode = "zh_cn"; mc.reloadResourcePacks(); });
        shot(120, "wingman_ui/4_hud_zh");
        client(5, wheel);
        shot(20, "wingman_ui/5_wheel_zh");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        client(5, HoloTable::open);
        shot(60, "wingman_ui/6_holo_zh");
        client(2, () -> Minecraft.getInstance().setScreen(null));
        client(5, () -> { Minecraft mc = Minecraft.getInstance();
            mc.getLanguageManager().setSelected("en_us"); mc.options.languageCode = "en_us"; mc.reloadResourcePacks(); });
        client(80, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_ui".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanUi();
        }
    }

    /**
     * Scene "wingman_motion" (-Dsi.capture.scene=wingman_motion), Wingman motion audit: a sword Wingman and a bow Wingman
     * fighting still zombies, seen from the side (frames every 2 ticks), then a hover close-up and a landed one.
     */
    private static void sceneWingmanMotion() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);   // peaceful removes the zombies at once
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[][] suits = {
                    {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                        new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY},
                    {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.BOW), ItemStack.EMPTY},
                    // 0.1.11.46 (M2): a crossbow and a trident
                    {new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.GOLDEN_CHESTPLATE), new ItemStack(Items.GOLDEN_LEGGINGS),
                        new ItemStack(Items.GOLDEN_BOOTS), new ItemStack(Items.CROSSBOW), ItemStack.EMPTY},
                    {new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.NETHERITE_LEGGINGS),
                        new ItemStack(Items.NETHERITE_BOOTS), new ItemStack(Items.TRIDENT), ItemStack.EMPTY}};
                for (int st = 0; st < suits.length; st++)
                    for (int c = 0; c < 6; c++)
                        if (!suits[st][c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), suits[st][c], false);
                for (int st = 0; st < suits.length; st++)
                    Singularity_Iteration.LOGGER.info("capture motion deploy {}: {}", st, WingmanService.deploy(sp, armory, st,
                        WingmanMode.AUTO).getString());
            }
            Singularity_Iteration.LOGGER.info("capture motion: player at {} yaw {}", sp.position(), sp.getYRot());
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        client(60, () -> { Minecraft mc = Minecraft.getInstance();
            Singularity_Iteration.LOGGER.info("capture motion client: at {} yaw {} pitch {} camera {} entities {}", mc.player.position(), mc.player.getYRot(),
                mc.player.getXRot(), mc.getCameraEntity(), mc.level.getEntityCount()); });
        shot(1, "wingman_motion/00_hover");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(10, "wingman_motion/01_formation_front");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        server(1, sp -> {
            var level = sp.serverLevel();
            for (double[] at : new double[][]{{-4.5, 8.5}, {5.5, 10.5}}) {
                var z = mob(level, EntityType.ZOMBIE, at[0], -60, at[1], true, sp);
                z.setHealth(z.getMaxHealth());
                z.setInvulnerable(true);
                Singularity_Iteration.LOGGER.info("capture motion zombie at {}", z.position());
            }
        });
        for (int f = 0; f < 50; f++) shot(2, String.format("wingman_motion/fight_%02d", f));
        server(1, sp -> { for (var e : sp.serverLevel().getEntitiesOfClass(Zombie.class, sp.getBoundingBox().inflate(40))) e.discard(); });
        shot(120, "wingman_motion/90_landed");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_motion".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanMotion();
        }
    }

    /**
     * Scene "wingman_keyframes" (-Dsi.capture.scene=wingman_keyframes), 0.1.11.225 (Wingman motion A0): one Wingman (diamond
     * suit, sword) lands beside its still owner; a camera stand takes it from its right side and from the front while it
     * stands, looks round and takes two blows. With -PsiWingmanKeyframe=calibrate it holds the AN1 calibration pose (right arm
     * forward, left leg back, head to its own left, 2 pixels up), which checks the GeckoLib bridge's signs.
     */
    private static void sceneWingmanKeyframes() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[] suit = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                    new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY};
                for (int c = 0; c < 6; c++) if (!suit[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                Singularity_Iteration.LOGGER.info("capture keyframes deploy: {}", WingmanService.deploy(sp, armory, 0,
                    WingmanMode.CLOSE).getString());
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        // the Wingman lands after 40 still ticks of its owner
        server(160, sp -> {
            var w = sp.serverLevel().getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(16)).stream().findFirst().orElse(null);
            if (w == null) { Singularity_Iteration.LOGGER.warn("capture keyframes: no Wingman"); return; }
            Singularity_Iteration.LOGGER.info("capture keyframes: Wingman at {} landed {} yaw {}", w.position(), w.landed(), w.getYRot());
            double yaw = Math.toRadians(w.getYRot());
            double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -fz, rz = fx;   // its forward and its right
            lightTrailCamera(sp, w.getX() + rx * 3.4, w.getY() + 0.4, w.getZ() + rz * 3.4, w.getX(), w.getY() + 1.0, w.getZ());
        });
        client(3, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 6; f++) shot(f == 0 ? 2 : 20, String.format("wingman_keyframes/side_%02d", f));
        server(1, sp -> {
            var w = sp.serverLevel().getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(16)).stream().findFirst().orElse(null);
            if (w == null) return;
            double yaw = Math.toRadians(w.getYRot());
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            lightTrailCamera(sp, w.getX() + fx * 3.6, w.getY() + 0.4, w.getZ() + fz * 3.6, w.getX(), w.getY() + 1.0, w.getZ());
        });
        client(3, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 4; f++) shot(f == 0 ? 2 : 20, String.format("wingman_keyframes/front_%02d", f));
        // two light blows (the hit reactions)
        server(1, sp -> sp.serverLevel().getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(16))
            .forEach(w -> w.hurt(sp.serverLevel().damageSources().generic(), 0.5F)));
        for (int f = 0; f < 6; f++) shot(1, String.format("wingman_keyframes/hit_%02d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_keyframes".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanKeyframes();
        }
    }

    /**
     * Scene "wingman_cave" (-Dsi.capture.scene=wingman_cave), 0.1.11.228 (cave overhaul G6): a 3-high stone tunnel with a glass
     * side wall, the owner at one end, a sword Wingman, and a zombie (hunting the owner) 16 blocks down the tunnel with a
     * 1-block step between them. A camera outside the glass follows the fight (frames every 3 ticks): the Wingman sets down,
     * skates and runs in on foot, steps up and fights on the floor. Last, the command wheel with the control fan open on the
     * new stance entries.
     */
    private static void sceneWingmanCave() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        int x0 = -2, x1 = 26, z = 6;   // the tunnel runs along x at z = 5..7, floor y = -61, air y = -60 .. -58
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            BlockState stone = Blocks.STONE.defaultBlockState(), glass = Blocks.GLASS.defaultBlockState(),
                air = Blocks.AIR.defaultBlockState();
            for (int x = x0 - 1; x <= x1 + 1; x++) for (int y = -61; y <= -57; y++) for (int zz = z - 2; zz <= z + 2; zz++) {
                boolean inside = x >= x0 && x <= x1 && y >= -60 && y <= -58 && zz >= z - 1 && zz <= z + 1;
                level.setBlock(new BlockPos(x, y, zz), inside ? air : zz == z - 2 && y >= -60 && y <= -58 && x >= x0 && x <= x1 ? glass : stone, 3);
            }
            for (int x = 13; x <= x1; x++) for (int zz = z - 1; zz <= z + 1; zz++) level.setBlock(new BlockPos(x, -60, zz), stone, 3);   // the step
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(level, x0 + 1.5, -60, z + 0.5, -90, 5);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[] suit = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                    new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY};
                for (int c = 0; c < 6; c++) if (!suit[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                Singularity_Iteration.LOGGER.info("capture cave deploy: {}", WingmanService.deploy(sp, armory, 0,
                    WingmanMode.AUTO).getString());
            }
            var w = level.getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(40)).stream().findFirst().orElse(null);
            if (w != null) w.teleportTo(x0 + 3.5, -60, z + 0.5);   // into the tunnel at once (the deploy places it by the owner)
            lightTrailCamera(sp, 9.5, -59.2, z - 7.5, 9.5, -59.2, z + 0.5);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        client(3, CaptureDirector::attachCaptureCamera);
        shot(40, "wingman_cave/00_set_down");
        server(1, sp -> {
            var zombie = mob(sp.serverLevel(), EntityType.ZOMBIE, 22.5, -59, z + 0.5, true, sp);
            zombie.setTarget(sp);
            zombie.setHealth(zombie.getMaxHealth());
            zombie.setInvulnerable(true);
        });
        for (int f = 0; f < 50; f++) shot(3, String.format("wingman_cave/fight_%02d", f));
        server(1, sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(Zombie.class, sp.getBoundingBox().inflate(60))) e.discard();
            var w = sp.serverLevel().getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(60)).stream().findFirst().orElse(null);
            if (w != null) Singularity_Iteration.LOGGER.info("capture cave: Wingman at {} ground {} onGround {} hops {}", w.position(), w.ground(), w.onGround(), w.hops());
        });
        for (int f = 0; f < 10; f++) shot(10, String.format("wingman_cave/back_%02d", f));
        // the command wheel
        client(2, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.setCameraEntity(mc.player);
            var target = new CommandWheelClient.Target(mc.player.position(), false, -1, null, 8);
            mc.setScreen(new CommandWheelScreen(target));
        });
        shot(15, "wingman_cave/wheel_stance");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_cave".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanCave();
        }
    }

    /**
     * Scene "wingman_combat" (-Dsi.capture.scene=wingman_combat), 0.1.11.229 (AN1 parts 2 and 3): a sword Wingman fights an
     * invulnerable zombie in the open, seen from the side (frames every 2 ticks: the dive slam, the combo, the finisher); then
     * the owner in a quantum suit plays its suit-up and an order from a camera in front of it (third person).
     */
    private static void sceneWingmanCombat() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[] suit = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                    new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY};
                for (int c = 0; c < 6; c++) if (!suit[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                WingmanService.deploy(sp, armory, 0, WingmanMode.AUTO);
            }
            lightTrailCamera(sp, 0.5, -59.0, 4.5, 8.5, -59.0, 4.5);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        client(3, CaptureDirector::attachCaptureCamera);
        server(30, sp -> {
            var z = mob(sp.serverLevel(), EntityType.ZOMBIE, 8.5, -60, 9.5, true, sp);
            z.setHealth(z.getMaxHealth());
            z.setInvulnerable(true);
            z.setTarget(sp);
            lightTrailCamera(sp, 8.5, -59.0, 2.0, 8.5, -59.0, 9.5);
        });
        client(2, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 70; f++) shot(2, String.format("wingman_combat/fight_%02d", f));
        server(1, sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(Zombie.class, sp.getBoundingBox().inflate(60))) e.discard();
            sp.setItemSlot(EquipmentSlot.HEAD, item("armor/item_armor_quantum_helmet"));
            sp.setItemSlot(EquipmentSlot.CHEST, item("armor/item_armor_quantum_chestplate"));
            sp.setItemSlot(EquipmentSlot.LEGS, item("armor/item_armor_quantum_leggings"));
            sp.setItemSlot(EquipmentSlot.FEET, item("armor/item_armor_quantum_boots"));
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.setCameraEntity(mc.player); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            SuitKeyframes.mark(mc.player, SuitKeyframes.Kind.SUIT_UP); });
        for (int f = 0; f < 10; f++) shot(3, String.format("wingman_combat/suit_up_%02d", f));
        client(2, () -> SuitKeyframes.mark(Minecraft.getInstance().player,
            SuitKeyframes.Kind.POINT));
        for (int f = 0; f < 4; f++) shot(3, String.format("wingman_combat/point_%02d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_combat".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanCombat();
        }
    }

    /**
     * Scene "wingman_impact" (-Dsi.capture.scene=wingman_impact), 0.1.11.302 (Wingman combat batch 1, the feel): a sword
     * Wingman against an invulnerable zombie, a frame every tick (the wind-up, the hit-stop, the slam warning); then three weak
     * zombies to kill with the squad HUD on (the kill flash, the tally); then a bow Wingman (the hit confirm). The owner wears
     * a quantum chestplate with the entanglement relay, so the squad HUD shows.
     */
    /** A mob that takes every hit and does not die in a scene: 2000 health. */
    private static void tough(LivingEntity m) {
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(2000);
        m.setHealth(2000);
    }

    private static void sceneWingmanImpact() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_quantum_chestplate", "entanglement_relay"));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[][] sets = {
                    {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY},
                    {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.BOW), ItemStack.EMPTY}};
                for (int s = 0; s < 2; s++)
                    for (int c = 0; c < 6; c++) if (!sets[s][c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), sets[s][c], false);
                WingmanService.deploy(sp, armory, 0, WingmanMode.AUTO);
            }
            lightTrailCamera(sp, 0.5, -59.0, 4.5, 8.5, -59.0, 4.5);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        client(3, CaptureDirector::attachCaptureCamera);
        server(30, sp -> {
            var z = mob(sp.serverLevel(), EntityType.HUSK, 8.5, -60, 9.5, true, sp);
            tough(z);   // hits land (an invulnerable target refuses them), it does not die
            lightTrailCamera(sp, 3.0, -58.2, 5.0, 8.5, -58.7, 9.5);
        });
        client(2, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 120; f++) shot(1, String.format("wingman_impact/hit_%03d", f));
        server(1, sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60))) e.discard();
            sp.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            for (int i = 0; i < 3; i++) {
                var z = mob(sp.serverLevel(), EntityType.HUSK, 6.5 + i * 2.5, -60, 9.5 + (i & 1), false, sp);
                z.setHealth(3);
                z.setTarget(sp);
            }
            lightTrailCamera(sp, 9.0, -57.5, 1.5, 9.0, -59.4, 9.5);
        });
        client(2, () -> { Minecraft mc = Minecraft.getInstance(); attachCaptureCamera(); mc.options.hideGui = false; });
        for (int f = 0; f < 60; f++) shot(1, String.format("wingman_impact/kill_%03d", f));
        server(1, sp -> {
            for (var e : sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60))) e.discard();
            WingmanService.recall(sp, -1);
            if (sp.serverLevel().getBlockEntity(armoryAt) instanceof mio_icif_armory armory)
                WingmanService.deploy(sp, armory, 1, WingmanMode.AUTO);
        });
        server(60, sp -> {
            var z = mob(sp.serverLevel(), EntityType.HUSK, 8.5, -60, 16.5, true, sp);
            tough(z);   // hits land (an invulnerable target refuses them), it does not die
            lightTrailCamera(sp, 4.0, -58.5, 13.0, 8.5, -59.2, 16.5);
        });
        client(2, () -> { Minecraft mc = Minecraft.getInstance(); attachCaptureCamera(); mc.options.hideGui = true; });
        for (int f = 0; f < 60; f++) shot(1, String.format("wingman_impact/shot_%03d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_impact".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanImpact();
        }
    }

    private static long stagedAt;
    private static boolean stagedHit;

    /** Holds the Wingman before the mob of the scene and lets it do {@code act}, begun at {@link #stagedAt}, the blow on its tick. */
    private static void stageStrike(ServerPlayer sp, WingmanStrikes.Action act, boolean begin) {
        var level = sp.serverLevel();
        var box = sp.getBoundingBox().inflate(80);
        if (begin) { stagedAt = level.getGameTime(); stagedHit = false; }
        long t = level.getGameTime() - stagedAt;
        boolean slam = act == WingmanStrikes.Action.SLAM_IMPACT, land = act != WingmanStrikes.Action.NONE && act != WingmanStrikes.Action.SLAM_RISE && !stagedHit && t >= (slam ? 5 : act.impact);
        for (var w : level.getEntitiesOfClass(WingmanEntity.class, box))
            for (var z : level.getEntitiesOfClass(Husk.class, box)) {
                w.setNoAi(true);
                w.setDeltaMovement(Vec3.ZERO);
                w.moveTo(8.5, -60 + (slam ? Math.max(0, 5 - t) : 0), 8.0, 0, 0);
                w.setYBodyRot(0);
                w.setYHeadRot(0);
                if (begin && act != WingmanStrikes.Action.NONE || land && slam)
                    try {
                        var m = WingmanEntity.class.getDeclaredMethod("act", WingmanStrikes.Action.class);
                        m.setAccessible(true);
                        m.invoke(w, begin && slam ? WingmanStrikes.Action.SLAM_FALL : act);
                    } catch (ReflectiveOperationException e) { Singularity_Iteration.LOGGER.error("stage", e); }
                if (land) {
                    stagedHit = true;
                    z.invulnerableTime = 0;
                    z.hurt(w.damageSources().mobAttack(w), 1);
                    z.setDeltaMovement(Vec3.ZERO);
                    WingmanImpact.send(w, z, WingmanImpact.kindOf(act), WingmanStrikes.hitStop(act, false, false), WingmanImpact.hitPoint(z, w.position()));
                }
            }
    }

    /**
     * Scene "wingman_flight" (-Dsi.capture.scene=wingman_flight), 0.1.11.434: how a Wingman carries itself between its strikes. One
     * Wingman without its mind is moved over a set course (start, cruise, stop, turns, slides, climb, dive, landing, walk, run) and
     * shoots each kind of weapon, with a camera that stays beside it.
     */
    private static void sceneWingmanFlight() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                Item[] set = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.IRON_SWORD};
                for (int c = 0; c < 5; c++) armory.getItemHandler().insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), new ItemStack(set[c]), false);
                WingmanService.deploy(sp, armory, 0, WingmanMode.AUTO);
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        server(40, sp -> {
            var w = WingmanService.of(sp).getFirst();
            w.setNoAi(true);
            Course.wingman = w;
            sp.setGameMode(GameType.SPECTATOR);   // nobody calls it back
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> Course.tick());
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> Course.camera(e.getPartialTick().getGameTimeDeltaPartialTick(true)));
            lightTrailCamera(sp, 0, -40, 0, 1, -40, 0);
        });
        client(10, CaptureDirector::attachCaptureCamera);
        String only = System.getProperty("si.capture.course");
        course(only, "dash", -40, () -> Items.IRON_SWORD, 1.5F, new double[][]{{10, 0, 0, 0, 0}, {12, .9, 0, 0, 0}, {24, 0, 0, 0, 0}});
        course(only, "boost", -40, () -> Items.IRON_SWORD, 1.5F, new double[][]{{6, 0, 0, 0, 0}, {14, 1.6, 0, 0, 0, 1}, {20, 0, 0, 0, 0}});
        course(only, "turn", -40, () -> Items.IRON_SWORD, 1.5F, new double[][]{{8, .7, 0, 0, 0}, {14, .7, 0, 0, 10}, {14, .7, 0, 0, -10}, {6, .7, 0, 0, 0}});
        course(only, "slide", -40, () -> Items.IRON_SWORD, 1.5F, new double[][]{{6, 0, 0, 0, 0, 2}, {12, 0, .7, 0, 0, 2}, {14, 0, -.7, 0, 0, 2}, {12, 0, 0, 0, 0, 2}});
        course(only, "climb", -40, () -> Items.IRON_SWORD, 1.5F, new double[][]{{6, 0, 0, 0, 0}, {12, 0, 0, .8, 0}, {10, 0, 0, 0, 0}, {12, .6, 0, -.8, 0}, {12, 0, 0, 0, 0}});
        course(only, "fast", -40, () -> Items.IRON_SWORD, 1.5F, new double[][]{{40, 3, 0, 0, 0}, {30, 0, 0, 0, 0}});
        course(only, "land", -57.5, () -> Items.IRON_SWORD, 1.5F, new double[][]{{6, 0, 0, 0, 0}, {14, 0, 0, -.35, 0}, {30, 0, 0, 0, 0, 4}, {4, 0, 0, 0, 0, 8}, {14, 0, 0, .32, 0}});
        course(only, "foot", -60, () -> Items.IRON_SWORD, 1.5F, new double[][]{{8, 0, 0, 0, 0, 16}, {24, .12, 0, 0, 0, 16}, {24, .36, 0, 0, 0, 16}, {16, 0, 0, 0, 0, 16}});
        course(only, "gun", -40, () -> item("item_tool_tactical_laser_rifle").getItem(), 1.5F, new double[][]{{6, 0, 0, 0, 0}, {10, 0, 0, 0, 0, 2}, {12, 0, 0, 0, 0, 2 + 32, 3}, {24, 0, 0, 0, 0, 2 + 32, 12},
            {10, .7, 0, 0, 0, 2 + 32, 3}, {12, 0, -.6, 0, 0, 2 + 32, 3}, {12, 0, 0, 0, 0}});
        course(only, "bow", -40, () -> Items.BOW, 1.5F, new double[][]{{6, 0, 0, 0, 0}, {50, 0, 0, 0, 0, 2 + 32, 20}, {12, 0, 0, 0, 0}});
        course(only, "crossbow", -40, () -> Items.CROSSBOW, 1.5F, new double[][]{{6, 0, 0, 0, 0, 2}, {50, 0, 0, 0, 0, 2 + 32, 25}});
        course(only, "spear", -40, () -> Items.TRIDENT, 1.5F, new double[][]{{6, 0, 0, 0, 0, 2}, {50, 0, 0, 0, 0, 2 + 32, 20}});
        course(only, "guard", -60, () -> item("item_tool_tactical_laser_rifle").getItem(), 1.5F, new double[][]{{30, 0, 0, 0, 0, 4}, {12, 0, 0, 0, 9, 16}, {10, 0, 0, 0, 0, 16}, {20, .12, 0, 0, 0, 16}});
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Films one course: {@code legs} of {ticks, speed ahead, to the right, up (blocks per tick), degrees of turn per tick, flags, ticks between shots};
     * flags: 1 a boost, 2 a target, 4 landed, 8 the brace before a lift, 16 on foot, 32 shoots.
     */
    private static void course(String only, String name, double y, Supplier<Item> weapon, float perTick, double[][] legs) {
        if (only != null && !Arrays.asList(only.split(",")).contains(name)) return;
        int ticks = 0;
        for (double[] leg : legs) ticks += (int) leg[0];
        server(1, sp -> {
            Course.wingman.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(weapon.get()));
            Course.at = new Vec3(0.5, y, 0.5);
            Course.v = Vec3.ZERO;
            Course.yaw = -90;
            Course.t = 0;
            Course.legs = new double[][]{{30, 0, 0, 0, 0, legs[0].length > 5 ? (int) legs[0][5] & 22 : 0}};
        });
        server(30, sp -> { Course.t = 0; Course.legs = legs; });
        film("wingman_flight/" + name, Math.round(ticks * perTick), 1 / perTick, sp -> { });
    }

    /** The Wingman on its course, a tick at a time as {@code WingmanHelm} flies: at most 0.14 blocks per tick more or less. */
    private static final class Course {
        static WingmanEntity wingman;
        static double[][] legs;
        static Vec3 at = Vec3.ZERO, v = Vec3.ZERO;
        static float yaw;
        static int t;

        static <T> void show(String field, T value) {
            try {
                var f = WingmanEntity.class.getDeclaredField(field);
                f.setAccessible(true);
                @SuppressWarnings("unchecked") var data = (net.minecraft.network.syncher.EntityDataAccessor<T>) f.get(null);
                wingman.getEntityData().set(data, value);
            } catch (ReflectiveOperationException e) { Singularity_Iteration.LOGGER.error("course", e); }
        }

        static void tick() {
            if (wingman == null || legs == null) return;
            int left = t++;
            double[] leg = legs[legs.length - 1];
            for (double[] l : legs) { if (left < l[0]) { leg = l; break; } left -= (int) l[0]; }
            int flags = leg.length > 5 ? (int) leg[5] : 0;
            yaw += (float) leg[4];
            double r = Math.toRadians(yaw);
            Vec3 ahead = new Vec3(-Math.sin(r), 0, Math.cos(r)), right = new Vec3(-Math.cos(r), 0, -Math.sin(r));
            Vec3 want = ahead.scale(leg[1]).add(right.scale(leg[2])).add(0, leg[3], 0), dv = want.subtract(v);
            boolean foot = (flags & 16) != 0;
            if ((flags & 1) != 0 && left == 0) { v = v.scale(0.3).add(ahead.scale(1.1)); show("DATA_BOOSTS", wingman.boostCount() + 1); }
            else v = v.add(dv.length() > 0.14 && !foot ? dv.normalize().scale(0.14) : foot ? dv.scale(0.35) : dv);
            at = at.add(v);
            if ((flags & 20) != 0 || at.y < -60) { at = new Vec3(at.x, -60, at.z); }
            wingman.setNoAi(true);
            wingman.setDeltaMovement(v);
            wingman.moveTo(at.x, at.y, at.z, yaw, 0);
            wingman.setYBodyRot(yaw);
            wingman.setYHeadRot(yaw);
            wingman.setOnGround((flags & 20) != 0);
            show("DATA_TARGET", (flags & 2) != 0 ? 999_999 : -1);
            show("DATA_LANDED", (flags & 4) != 0);
            show("DATA_BRACE", (flags & 8) != 0);
            show("DATA_GROUND", foot);
            if ((flags & 32) != 0 && left % (int) leg[6] == 0) { show("DATA_FIRE_CD", (int) leg[6]); show("DATA_SHOTS", wingman.shotCount() + 1); }
        }

        static void camera(float partial) {
            Minecraft mc = Minecraft.getInstance();
            if (wingman == null || mc.level == null || !(mc.level.getEntity(wingman.getId()) instanceof WingmanEntity w) || !(mc.getCameraEntity() instanceof ArmorStand cam)) return;
            Vec3 p = w.getPosition(partial);
            // it flies east: seen from its right and a little ahead
            double x = p.x + 1.7, y = p.y - 0.75, z = p.z + 3.2;
            cam.setPos(x, y, z);
            cam.xo = cam.xOld = x;
            cam.yo = cam.yOld = y;
            cam.zo = cam.zOld = z;
            float turn = (float) Math.toDegrees(Math.atan2(1.7, -3.2)), down = 0;
            cam.setYRot(turn);
            cam.setYHeadRot(turn);
            cam.yRotO = cam.yHeadRotO = turn;
            cam.setXRot(down);
            cam.xRotO = down;
        }
    }

    static {
        if (OUT != null && "wingman_flight".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanFlight();
        }
    }

    /**
     * Scene "wingman_strikes" (-Dsi.capture.scene=wingman_strikes), 0.1.11.428: the strikes of WingmanMoves from the side, a frame
     * every tick, by day and by night: a sword in iron, an axe in the quantum suit, a mace, each against a mob that does not die.
     */
    private static void sceneWingmanStrikes() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        ItemStack[] iron = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS)};
        String[] names = {"sword", "axe", "mace"};
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack[] quantum = {item("armor/item_armor_quantum_helmet"), item("armor/item_armor_quantum_chestplate"), item("armor/item_armor_quantum_leggings"),
                    item("armor/item_armor_quantum_boots")};
                Item[] weapons = {Items.IRON_SWORD, Items.IRON_AXE, Items.MACE};
                for (int s = 0; s < 3; s++)
                    for (int c = 0; c < 5; c++)
                        inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), c == 4 ? new ItemStack(weapons[s]) : (s == 1 ? quantum : iron)[c].copy(), false);
            }
            lightTrailCamera(sp, 0.5, -59.0, 4.5, 8.5, -59.0, 4.5);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        client(3, CaptureDirector::attachCaptureCamera);
        for (int s = 0; s < 3; s++) {
            int set = s;
            server(5, sp -> {
                for (var e : sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60))) e.discard();
                WingmanService.recall(sp, -1);
                sp.serverLevel().setDayTime(set == 1 ? 18000 : 6000);
                if (sp.serverLevel().getBlockEntity(armoryAt) instanceof mio_icif_armory armory) WingmanService.deploy(sp, armory, set, WingmanMode.AUTO);
            });
            server(40, sp -> {
                var z = mob(sp.serverLevel(), EntityType.HUSK, 8.5, -60, 9.5, true, sp);
                tough(z);
                lightTrailCamera(sp, 5.0, -59.6, 7.2, 8.5, -59.0, 8.8);
            });
            client(2, CaptureDirector::attachCaptureCamera);
            // each strike by itself, the two standing still
            for (var act : set == 0 ? new WingmanStrikes.Action[]{WingmanStrikes.Action.MELEE_1, WingmanStrikes.Action.MELEE_2, WingmanStrikes.Action.MELEE_3, WingmanStrikes.Action.SLAM_IMPACT}
                : new WingmanStrikes.Action[]{WingmanStrikes.Action.HEAVY, WingmanStrikes.Action.SLAM_RISE, WingmanStrikes.Action.SLAM_IMPACT}) {
                server(1, sp -> stageStrike(sp, WingmanStrikes.Action.NONE, true));
                server(12, sp -> { sp.getServer().tickRateManager().setTickRate(4); stageStrike(sp, act, true); });
                film(String.format("wingman_strikes/%s_%s", names[set], act.name().toLowerCase(Locale.ROOT)), act == WingmanStrikes.Action.SLAM_IMPACT || act == WingmanStrikes.Action.HEAVY ? 220 : 90, sp -> stageStrike(sp, act, false));
                server(0, sp -> sp.getServer().tickRateManager().setTickRate(20));
                server(4, sp -> { });
            }
            server(1, sp -> { for (var w : sp.serverLevel().getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(80))) w.setNoAi(false); });
            for (int f = 0; f < 30; f++) shot(1, String.format("wingman_strikes/%s_free_%03d", names[set], f));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_strikes".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanStrikes();
        }
    }

    /**
     * Scene "wingman_throw" (-Dsi.capture.scene=wingman_throw), 0.1.11.430: bodies thrown by a heavy blow in the open, by a kick
     * into a wall, by a killing cut, and by a slam among several, a frame every tick, from the side.
     */
    private static void sceneWingmanThrow() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                ItemStack[] suit = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD)};
                for (int c = 0; c < 5; c++) armory.getItemHandler().insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                WingmanService.deploy(sp, armory, 0, WingmanMode.AUTO);
            }
            lightTrailCamera(sp, 1.0, -58.4, 11.5, 8.5, -59.2, 11.5);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        client(3, CaptureDirector::attachCaptureCamera);
        WingmanStrikes.Action[] acts = {WingmanStrikes.Action.HEAVY, WingmanStrikes.Action.KICK, WingmanStrikes.Action.MELEE_1, WingmanStrikes.Action.SLAM_IMPACT};
        String[] names = {"open", "wall", "kill", "slam"};
        for (int i = 0; i < 4; i++) {
            int n = i;
            server(12, sp -> {
                var level = sp.serverLevel();
                for (var e : level.getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60))) e.discard();
                for (int x = 6; x <= 11; x++) for (int y = -60; y <= -56; y++) level.setBlockAndUpdate(new BlockPos(x, y, 13), (n == 1 ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState());
                double[][] at = n == 3 ? new double[][]{{8.5, 9.5}, {7.2, 9.8}, {9.8, 9.6}, {8.3, 10.8}} : new double[][]{{8.5, 9.5}};
                for (double[] a : at) {
                    var z = (Husk) mob(level, EntityType.HUSK, a[0], -60, a[1], false, sp);
                    z.setBaby(false);
                    z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
                    z.setHealth(n == 2 ? 1 : z.getMaxHealth());
                }
                stageThrow(sp, acts[n], true);
            });
            film("wingman_throw/" + names[n], 150, sp -> stageThrow(sp, acts[n], false));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** One real strike of the Wingman, by its own melee code, on the mob before it. */
    private static void stageThrow(ServerPlayer sp, WingmanStrikes.Action act, boolean begin) {
        var level = sp.serverLevel();
        if (begin) { stagedAt = level.getGameTime(); stagedHit = false; }
        long t = level.getGameTime() - stagedAt;
        for (var w : level.getEntitiesOfClass(WingmanEntity.class, sp.getBoundingBox().inflate(80))) {
            w.setNoAi(true);
            w.setDeltaMovement(Vec3.ZERO);
            w.moveTo(8.5, -60, 8.0, 0, 0);
            w.setYBodyRot(0);
            w.setYHeadRot(0);
            if (stagedHit || t < 3) continue;
            var near = level.getEntitiesOfClass(Husk.class, w.getBoundingBox().inflate(2.5), Husk::isAlive);
            near.sort(java.util.Comparator.comparingDouble(w::distanceToSqr));
            if (near.isEmpty()) continue;
            try {
                if (t == 3) {
                    var m = WingmanEntity.class.getDeclaredMethod("act", WingmanStrikes.Action.class);
                    m.setAccessible(true);
                    m.invoke(w, act == WingmanStrikes.Action.SLAM_IMPACT ? WingmanStrikes.Action.SLAM_FALL : act);
                }
                if (t < 3 + (act == WingmanStrikes.Action.SLAM_IMPACT ? 3 : act.impact)) continue;
                stagedHit = true;
                if (act == WingmanStrikes.Action.SLAM_IMPACT) {
                    var m = WingmanEntity.class.getDeclaredMethod("act", WingmanStrikes.Action.class);
                    m.setAccessible(true);
                    m.invoke(w, act);
                }
                int stop = WingmanStrikes.hitStop(act, false, false);
                for (var z : act == WingmanStrikes.Action.SLAM_IMPACT ? near : near.subList(0, 1)) {
                    z.hurt(w.damageSources().mobAttack(w), 2);
                    if (z == near.get(0)) WingmanImpact.send(w, z, WingmanImpact.kindOf(act), stop, WingmanImpact.hitPoint(z, w.position()));
                    var m = com.miophas.singularity_iteration.common.armory.WingmanThrow.class.getDeclaredMethod("strike", WingmanEntity.class, net.minecraft.world.entity.LivingEntity.class,
                        WingmanStrikes.Action.class, Vec3.class, int.class);
                    m.setAccessible(true);
                    m.invoke(null, w, z, act, w.position(), stop);
                }
            } catch (ReflectiveOperationException e) { Singularity_Iteration.LOGGER.error("stage", e); }
        }
    }

    static {
        if (OUT != null && "wingman_throw".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanThrow();
        }
    }

    /**
     * Scene "wingman_pass" (-Dsi.capture.scene=wingman_pass), 0.1.11.431: three Wingmen, left to themselves, against one strong
     * mob: the moment before, the launch, the catch and the blow into the ground. Scene "wingman_boss", 0.1.11.432: four against a
     * ravager of 400 health: the turns, the stance and the rush.
     */
    private static void sceneWingmanPass(boolean boss) {
        int squad = boss ? 4 : 3;
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(60, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 8.5, -60, -1.5, 0, 0);
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                ItemStack[] suit = boss ? new ItemStack[]{new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS), new ItemStack(Items.NETHERITE_SWORD)}
                    : new ItemStack[]{new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD)};
                for (int i = 0; i < squad; i++)
                    for (int c = 0; c < 5; c++) armory.getItemHandler().insertItem(mio_icif_armory.slotOf(i, ArmoryPiece.COLUMNS[c]), suit[c].copy(), false);
                for (int i = 0; i < squad; i++) WingmanService.deploy(sp, armory, i, WingmanMode.AUTO);
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        server(2, sp -> {
            Mob z = boss ? mob(sp.serverLevel(), EntityType.RAVAGER, 8.5, -60, 9.5, false, sp) : mob(sp.serverLevel(), EntityType.HUSK, 8.5, -60, 9.5, false, sp);
            z.setBaby(false);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(boss ? 400 : 99);
            z.setHealth(z.getMaxHealth());
            lightTrailCamera(sp, 0.5, -57.4, 9.5, 8.5, -58.6, 9.5);
        });
        client(1, CaptureDirector::attachCaptureCamera);
        film(boss ? "wingman_boss/side" : "wingman_pass/side", boss ? 1500 : 700, sp -> {   // the camera goes along with the ravager
            if (!boss) return;
            for (var z : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Ravager.class, sp.getBoundingBox().inflate(80)))
                for (var cam : sp.serverLevel().getEntitiesOfClass(ArmorStand.class, sp.getBoundingBox().inflate(200), e -> e.getTags().contains("si_capture_camera")))
                    cam.moveTo(z.getX() - 8, cam.getY(), z.getZ(), cam.getYRot(), cam.getXRot());
        });
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        String scene = System.getProperty("si.capture.scene", "");
        if (OUT != null && (scene.equals("wingman_pass") || scene.equals("wingman_boss"))) {
            new File(OUT).mkdirs();
            sceneWingmanPass(scene.equals("wingman_boss"));
        }
    }

    /**
     * Scene "wingman_roles" (-Dsi.capture.scene=wingman_roles), 0.1.11.305 (Wingman combat A2): the squad of the relay scene
     * (two swords, an axe, a bow) with the HUD on, and a skeleton: the squad card shows the roles (the axe stays by the owner as
     * the guard, the first sword leads, the second flanks, the bow suppresses the skeleton first).
     */
    private static void sceneWingmanRoles() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_quantum_chestplate", "entanglement_relay"));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[] weapons = {Items.IRON_SWORD, Items.IRON_SWORD, Items.IRON_AXE, Items.BOW};
                for (int s = 0; s < 4; s++) {
                    ItemStack[] set = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), new ItemStack(weapons[s]), ItemStack.EMPTY};
                    for (int c = 0; c < 6; c++) if (!set[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), set[c], false);
                }
                for (int s = 0; s < 4; s++)
                    WingmanService.deploy(sp, armory, s, WingmanMode.AUTO);
            }
            lightTrailCamera(sp, 8.5, -51.0, -1.5, 8.5, -60.0, 9.0);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; });
        client(3, CaptureDirector::attachCaptureCamera);
        server(30, sp -> {
            double[][] at = {{8.5, 10.5}, {13.5, 8.0}, {4.0, 12.0}};
            for (double[] p : at) {
                var m = mob(sp.serverLevel(), EntityType.HUSK, p[0], -60, p[1], true, sp);
                tough(m);
                m.addTag("si_relay");
            }
            var archer = mob(sp.serverLevel(), EntityType.SKELETON, 15.0, -60, 13.5, true, sp);
            tough(archer);
            archer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));   // no burning
        });
        client(2, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 90; f++) {
            if (f % 5 == 0) server(0, sp -> {
                for (var e : sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60)))
                    if (e.getTags().contains("si_relay") && Math.abs(e.getX() - 8.5) < 0.6 && Math.abs(e.getZ() - 10.5) < 0.6) sp.setLastHurtMob(e);
            });
            shot(2, String.format("wingman_roles/f_%03d", f));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "wingman_relay" (-Dsi.capture.scene=wingman_relay), 0.1.11.303 (Wingman combat batch 2): four Wingmen (two
     * swords, an axe, a bow) and three tough husks; the owner keeps calling the middle one (as if hitting it every 10 ticks):
     * two blades take turns on it, the third takes another husk, the bow aims (its laser) and fires on the called one; the
     * owner's call makes the blows combos (violet), the axe's heavy blows stagger. Seen from above, a frame every 2 ticks.
     */
    private static void sceneWingmanRelay() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_quantum_chestplate", "entanglement_relay"));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[] weapons = {Items.IRON_SWORD, Items.IRON_SWORD, Items.IRON_AXE, Items.BOW};
                for (int s = 0; s < 4; s++) {
                    ItemStack[] set = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), new ItemStack(weapons[s]), ItemStack.EMPTY};
                    for (int c = 0; c < 6; c++) if (!set[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), set[c], false);
                }
                for (int s = 0; s < 4; s++)
                    WingmanService.deploy(sp, armory, s, WingmanMode.AUTO);
            }
            lightTrailCamera(sp, 8.5, -51.0, -1.5, 8.5, -60.0, 9.0);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; });
        client(3, CaptureDirector::attachCaptureCamera);
        server(30, sp -> {
            double[][] at = {{8.5, 10.5}, {13.5, 8.0}, {4.0, 12.0}};
            for (double[] p : at) {
                var m = mob(sp.serverLevel(), EntityType.HUSK, p[0], -60, p[1], true, sp);
                tough(m);
                m.addTag("si_relay");
            }
        });
        client(2, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 110; f++) {
            if (f % 5 == 0) server(0, sp -> {
                for (var e : sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60)))
                    if (e.getTags().contains("si_relay") && Math.abs(e.getX() - 8.5) < 0.6 && Math.abs(e.getZ() - 10.5) < 0.6) sp.setLastHurtMob(e);
            });
            shot(2, String.format("wingman_relay/f_%03d", f));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_roles".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanRoles();
        }
    }

    static {
        if (OUT != null && "wingman_relay".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanRelay();
        }
    }

    /**
     * Scene "wingman_down" (-Dsi.capture.scene=wingman_down), 0.1.11.304 (Wingman combat batch 3): two sword Wingmen and
     * husks; W1 is hit again and again (its squad card flashes red, the lost health drains), under 30% it calls for help (W2
     * turns on its attacker), then a fatal hit shoots it down: it spins and falls smoking and crashes. Then the Armory table:
     * suit 1 breathes green while it is repaired.
     */
    private static void sceneWingmanDown() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, -6.5, 0, 8);
            sp.getAbilities().flying = false;
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_quantum_chestplate", "entanglement_relay"));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                for (int s = 0; s < 2; s++) {
                    // W1 wears a leather helmet only (its health goes down fast and no piece wears out first)
                    ItemStack[] set = s == 0 ? new ItemStack[]{new ItemStack(Items.LEATHER_HELMET), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                        new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY}
                        : new ItemStack[]{new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY};
                    for (int c = 0; c < 6; c++) if (!set[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), set[c], false);
                }
                for (int s = 0; s < 2; s++)
                    WingmanService.deploy(sp, armory, s, WingmanMode.AUTO);
            }
            lightTrailCamera(sp, 6.0, -55.5, -15.0, 2.5, -58.5, 3.0);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; });
        client(3, CaptureDirector::attachCaptureCamera);
        server(30, sp -> {
            double[][] at = {{5.5, 6.5}, {-1.5, 8.0}};
            for (double[] p : at) tough(mob(sp.serverLevel(), EntityType.HUSK, p[0], -60, p[1], true, sp));
        });
        client(2, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 120; f++) {
            final int frame = f;
            if (f % 6 == 0 && f <= 60 || f == 72) server(0, sp -> {
                var squad = WingmanService.of(sp);
                var husks = sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(60));
                if (squad.isEmpty() || husks.isEmpty()) return;
                var w = squad.stream().filter(x -> x.set() == 0).findFirst().orElse(null);
                if (w == null) return;
                w.invulnerableTime = 0;
                w.hurt(sp.serverLevel().damageSources().mobAttack(husks.get(0)), frame == 72 ? 1000 : w.getMaxHealth() * 0.12F);
            });
            shot(2, String.format("wingman_down/f_%03d", f));
        }
        server(1, sp -> lightTrailCamera(sp, -9.5, -58.1, -11.3, -9.5, -59.0, -9.7));
        client(2, () -> { Minecraft mc = Minecraft.getInstance(); attachCaptureCamera(); mc.options.hideGui = true; });
        for (int f = 0; f < 30; f++) shot(3, String.format("wingman_down/table_%03d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_down".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanDown();
        }
    }

    /**
     * Scene "wheel_gear" (-Dsi.capture.scene=wheel_gear), 0.1.11.230 (key consolidation): a player without Wingmen or a relay
     * opens the command wheel (the squad sectors grey), then its gear page and its suit page (0.1.11.313: pages, no fans).
     */
    private static void sceneWheelGear() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> { sp.setGameMode(GameType.SURVIVAL); look(sp, 0.5, -60, 0.5, 0, 10); });
        client(5, () -> {
            Minecraft mc = Minecraft.getInstance();
            var target = new CommandWheelClient.Target(mc.player.position(), false, -1, null, 8);
            mc.setScreen(new CommandWheelScreen(target));
        });
        shot(15, "wheel_gear/0_wheel");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("GEAR", 0); });
        shot(5, "wheel_gear/1_gear");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SUIT", 5); });
        shot(5, "wheel_gear/2_clean_slate");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SUIT", -1); });
        shot(5, "wheel_gear/3_suit");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wheel_gear".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWheelGear();
        }
    }

    /** A named SlashBlade blade of this mod (by reflection; empty without SlashBlade or when the blade is not loaded). */
    private static ItemStack namedBlade(ServerLevel level, String name) {
        try {
            Class<?> def = Class.forName("mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition");
            @SuppressWarnings("unchecked")
            var key = (ResourceKey<Registry<Object>>) def.getField("REGISTRY_KEY").get(null);
            Object d = level.registryAccess().registryOrThrow(key).get(ResourceLocation.fromNamespaceAndPath("mio_icif", name));
            if (d == null) {
                Singularity_Iteration.LOGGER.warn("capture sb1: no named blade mio_icif:{}", name);
                return ItemStack.EMPTY;
            }
            return (ItemStack) def.getMethod("getBlade", HolderLookup.Provider.class).invoke(d, level.registryAccess());
        } catch (ReflectiveOperationException | RuntimeException e) {
            Singularity_Iteration.LOGGER.warn("capture sb1: cannot make mio_icif:{}", name, e);
            return ItemStack.EMPTY;
        }
    }

    /**
     * Scene "sb1_blades" (-Dsi.capture.scene=sb1_blades), 0.1.11.232 (art batch SB1): the three collab blades (SlashBlade:
     * Resharped must be in the capture client's mods folder). For each blade in turn: held at the waist from the front and
     * from behind, then a combo from the side (a frame every 2 ticks); then the hotbar and the inventory, and the three
     * blades in item frames on a wall.
     */
    private static void sceneSb1Blades() {
        String[] blades = {"nano_blade", "quantum_blade", "singularity_blade"};
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true;
            look(sp, 0.5, -60, 0.5, 0, 0);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            for (int i = 0; i < blades.length; i++) {
                ItemStack b = namedBlade(level, blades[i]);
                Singularity_Iteration.LOGGER.info("capture sb1: {} -> {}", blades[i], b);
                sp.getInventory().setItem(i, b);
            }
            // a wall 4 blocks south with the three blades in item frames (seen later from the front)
            for (int x = -2; x <= 2; x++) for (int y = -60; y <= -57; y++)
                level.setBlock(new BlockPos(x, y, 8), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            for (int i = 0; i < blades.length; i++) {
                var frame = new ItemFrame(level, new BlockPos(i - 1, -59, 7), Direction.NORTH);
                frame.setItem(namedBlade(level, blades[i]));
                level.addFreshEntity(frame);
            }
        });
        for (int i = 0; i < blades.length; i++) {
            final int slot = i;
            final String name = blades[i].replace("_blade", "");
            // the blade alone in slot 0: with another slot selected SlashBlade also draws the slot 0 blade at the waist
            server(5, sp -> {
                for (int k = 0; k < blades.length; k++) sp.getInventory().setItem(k, k == 0 ? namedBlade(sp.serverLevel(), blades[slot]) : ItemStack.EMPTY);
                sp.getInventory().selected = 0;
                look(sp, 0.5, -60, 0.5, 0, 0);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
            });
            client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.player.getInventory().selected = 0; mc.options.hideGui = true; });
            client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            shot(30, "sb1_blades/" + name + "_0_front");
            client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            server(1, sp -> look(sp, 0.5, -60, 0.5, -60, 10));
            shot(20, "sb1_blades/" + name + "_1_back");
            // a combo, seen from behind: SlashBlade reads the attack key as held (L_DOWN) and swings on the vanilla click
            server(1, sp -> look(sp, 0.5, -60, 0.5, -30, 5));
            client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            for (int f = 0; f < 36; f++) {
                final int frame = f;
                client(1, () -> {
                    var key = Minecraft.getInstance().options.keyAttack;
                    if (frame % 9 == 0) {
                        key.setDown(true);
                        KeyMapping.click(key.getKey());
                    } else if (frame % 9 == 3) key.setDown(false);
                });
                shot(1, String.format("sb1_blades/%s_2_swing%02d", name, f));
            }
            client(30, () -> Minecraft.getInstance().options.keyAttack.setDown(false));
        }
        // the hotbar and the inventory
        server(1, sp -> {
            for (int k = 0; k < blades.length; k++) sp.getInventory().setItem(k, namedBlade(sp.serverLevel(), blades[k]));
            look(sp, 0.5, -60, 0.5, 0, 0);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; });
        shot(20, "sb1_blades/3_hotbar");
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(new InventoryScreen(mc.player)); });
        shot(15, "sb1_blades/4_inventory");
        client(1, () -> Minecraft.getInstance().setScreen(null));
        // the item frames, close up
        server(1, sp -> { look(sp, 0.5, -59.6, 5.3, 0, 0); sp.getAbilities().flying = true; sp.onUpdateAbilities(); });
        client(5, () -> Minecraft.getInstance().options.hideGui = true);
        shot(30, "sb1_blades/5_frames");
        // 0.1.11.233 (B1): the low-EU card right of the hotbar, for each blade (0.1.11.238: shown below 25%); the Armory's charge path
        server(1, sp -> {
            var c = BladeCore.class;
            Object[][] cores = {
                {new BladeCore("nano_blade", 40_000)},
                {new BladeCore("quantum_blade", 80_000)},
                {new BladeCore("singularity_blade", 400_000)}};
            for (int k = 0; k < blades.length; k++) {
                ItemStack b = sp.getInventory().getItem(k);
                Singularity_Iteration.LOGGER.info("capture sb1: {} is {}, Armory room before {} EU", blades[k],
                    CollabBlade.of(b),
                    ArmoryItemEnergy.room(b));
                CollabBlade.set(b,
                    (BladeCore) cores[k][0]);
                Singularity_Iteration.LOGGER.info("capture sb1: {} charged by the Armory path: {} EU", blades[k],
                    ArmoryItemEnergy.charge(b, 1000, false));
            }
            look(sp, 0.5, -60, 0.5, 0, 10);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        for (int i = 0; i < blades.length; i++) {
            final int slot = i;
            client(5, () -> Minecraft.getInstance().player.getInventory().selected = slot);
            shot(20, "sb1_blades/6_hud_" + blades[i].replace("_blade", ""));
        }
        // 0.1.11.238 (R0): measured in the log: hits on husks in diamond armour with and without EU, the phantom cut, the
        // tide, the art without EU, and the suit's charge
        for (int i = 0; i < blades.length; i++) {
            final String id = blades[i];
            for (long eu : new long[]{0, 100_000}) {
                final List<LivingEntity> husks = new ArrayList<>();
                server(5, sp -> {
                    var level = sp.serverLevel();
                    ItemStack b = namedBlade(level, id);
                    CollabBlade.set(b,
                        new BladeCore(id, eu));
                    sp.getInventory().setItem(0, b);
                    sp.getInventory().selected = 0;
                    level.getServer().setDifficulty(Difficulty.NORMAL, true);
                    for (double x : new double[]{0.5, 3.0}) {
                        var husk = mob(level, EntityType.HUSK, x, -60, -8.5, true, sp);
                        husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                        husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                        husks.add(husk);
                    }
                });
                server(2, sp -> {
                    ((Mob) husks.get(1)).setNoAi(false);   // only the neighbour can be moved
                    husks.get(1).getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                    husks.get(0).hurt(sp.damageSources().playerAttack(sp), 8);
                    Singularity_Iteration.LOGGER.info("capture R0: {} with {} EU, 8 damage: target {} / 20, neighbour {} / 20 moving {}, core {}", id, eu,
                        husks.get(0).getHealth(), husks.get(1).getHealth(), husks.get(1).getDeltaMovement(),
                        CollabBlade.core(sp.getMainHandItem()));
                });
                server(12, sp -> {
                    Singularity_Iteration.LOGGER.info("capture R0: {} with {} EU, 12 ticks later: target {} / 20, neighbour {} / 20 at x {}", id, eu,
                        husks.get(0).getHealth(), husks.get(1).getHealth(), husks.get(1).getX());
                    var combo = SlashBladeCombat.slashArts(sp, null);
                    Singularity_Iteration.LOGGER.info("capture R0: {} with {} EU, slash art -> {}, core {}", id, eu, combo,
                        CollabBlade.core(sp.getMainHandItem()));
                    husks.forEach(Entity::discard);
                });
                server(40, sp -> { });
            }
        }
        // the suit's charge: a full nano chestplate, 45 ticks with an empty blade; then one at its reserve
        for (double share : new double[]{1.0, 0.2}) {
            final long[] before = new long[1];
            server(5, sp -> {
                var api = MioIcifAPI.instance().getItemAPI();
                ItemStack chest = item("armor/item_armor_nano_chestplate");
                long max = api.getElectricArmorMaxEnergy(chest);
                api.dischargeElectricArmor(chest, Long.MAX_VALUE, false);
                for (int n = 0; n < 4000 && api.getElectricArmorStored(chest) < max * share; n++)
                    api.chargeElectricArmor(chest, (long) (max * share) - api.getElectricArmorStored(chest), false);
                sp.setItemSlot(EquipmentSlot.CHEST, chest);
                sp.getInventory().setItem(0, namedBlade(sp.serverLevel(), "nano_blade"));
                before[0] = api.getElectricArmorStored(chest);
            });
            server(45, sp -> {
                var api = MioIcifAPI.instance().getItemAPI();
                ItemStack chest = sp.getItemBySlot(EquipmentSlot.CHEST);
                Singularity_Iteration.LOGGER.info("capture R0: suit charge from {} of {}: suit {} -> {}, blade {}", before[0],
                    api.getElectricArmorMaxEnergy(chest), before[0], api.getElectricArmorStored(chest),
                    CollabBlade.core(sp.getInventory().getItem(0)));
                sp.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            });
        }
        // 0.1.11.234 (B2): each blade's slash art, released on the server at a still husk 5 blocks ahead (a frame a tick);
        // the log shows the art, its combo and the resources before and after
        server(1, sp -> {
            var level = sp.serverLevel();
            look(sp, 0.5, -60, -3.5, 180, 5);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            // 0.1.11.235 (B3): three still husks, so the collapse cut falls on several targets
            for (double[] at : new double[][]{{0.5, -8.5}, {-3.5, -7.5}, {4.5, -9.5}}) {
                var husk = mob(level, EntityType.HUSK, at[0], -60, at[1], true, sp);
                husk.setInvulnerable(true);
                husk.setNoAi(true);
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        for (int i = 0; i < blades.length; i++) {
            final int slot = i;
            final String name = blades[i].replace("_blade", "");
            server(5, sp -> {
                var level = sp.serverLevel();
                ItemStack b = namedBlade(level, blades[slot]);
                CollabBlade.set(b, new BladeCore(
                    blades[slot], 1_000_000));
                sp.getInventory().setItem(0, b);
                sp.getInventory().selected = 0;
            });
            client(3, () -> Minecraft.getInstance().player.getInventory().selected = 0);
            server(10, sp -> {
                ItemStack b = sp.getMainHandItem();
                var before = CollabBlade.core(b);
                Entity target = sp.serverLevel().getEntitiesOfClass(Husk.class,
                    sp.getBoundingBox().inflate(12)).stream().findFirst().orElse(null);
                var combo = SlashBladeCombat.slashArts(sp, target);
                Singularity_Iteration.LOGGER.info("capture sb1 art: {} -> combo {}, {} husks near, core {} -> {}", blades[slot], combo,
                    sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(12)).size(), before,
                    CollabBlade.core(sp.getMainHandItem()));
            });
            for (int f = 0; f < 36; f++) {
                // two ticks in, the camera turns 75 degrees: the standing wave along the first look is seen from the side
                if (f == 2 && slot == 0) client(0, () -> { var p = Minecraft.getInstance().player; p.setYRot(p.getYRot() + 75); p.yRotO = p.getYRot(); });
                client(0, () -> { if (Minecraft.getInstance().screen != null) Minecraft.getInstance().setScreen(null); });
                shot(1, String.format("sb1_blades/7_art_%s_%02d", name, f));
            }
            client(20, () -> { var p = Minecraft.getInstance().player; p.setYRot(180); p.yRotO = 180; });
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * 0.1.11.239 (R1): the nano cut's motion from the front right (a frame a tick), then models split by a cut: groups of
     * four mobs, each cut across its middle and killed, and the last group with a boss and a survivor (both get the seam).
     */
    private static void sceneNanoSplit() {
        final Entity[] eye = new Entity[1];
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true;
            look(sp, 0.5, -60, 0.5, 0, 0);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            ItemStack b = namedBlade(level, "nano_blade");
            CollabBlade.set(b,
                new BladeCore("nano_blade", 100_000));
            sp.getInventory().setItem(0, b);
            sp.getInventory().selected = 0;
            var stand = EntityType.ARMOR_STAND.create(level);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.moveTo(-2.2, -60.2, 4.2, 0, 0);
            stand.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -59.0, 0.8));
            stand.setYHeadRot(stand.getYRot());
            level.addFreshEntity(stand);
            eye[0] = stand;
        });
        client(20, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = true;
            mc.player.getInventory().selected = 0;
            var cam = mc.level.getEntity(eye[0].getId());
            if (cam != null) mc.setCameraEntity(cam);
        });
        shot(20, "nano_split/0_rest");
        server(1, sp -> {
            try {
                var stack = sp.getMainHandItem();
                Object state = ((Optional<?>) Class.forName("mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess")
                    .getMethod("of", ItemStack.class).invoke(null, stack)).orElseThrow();
                Class.forName("mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState")
                    .getMethod("updateComboSeq", LivingEntity.class, ResourceLocation.class)
                    .invoke(state, sp, ResourceLocation.fromNamespaceAndPath("mio_icif", "piezo_cleave"));
                Singularity_Iteration.LOGGER.info("capture R1: the nano cut started");
            } catch (ReflectiveOperationException e) {
                Singularity_Iteration.LOGGER.error("capture R1: cannot start the motion", e);
            }
        });
        for (int f = 0; f < 46; f++) shot(1, String.format("nano_split/1_motion_%02d", f));
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.setCameraEntity(mc.player); });

        var types = List.of(
            List.of(EntityType.ZOMBIE, EntityType.SKELETON,
                EntityType.SPIDER, EntityType.CREEPER),
            List.of(EntityType.ENDERMAN, EntityType.SLIME,
                EntityType.COW, EntityType.BLAZE),
            List.of(EntityType.IRON_GOLEM, EntityType.VILLAGER,
                EntityType.WARDEN, EntityType.GUARDIAN),
            List.of(EntityType.WITHER, EntityType.HUSK));
        for (int g = 0; g < types.size(); g++) {
            final int group = g;
            final List<Mob> mobs = new ArrayList<>();
            server(10, sp -> {
                var level = sp.serverLevel();
                look(sp, 0.5, -60, 0.5, 180, 4);
                sp.getInventory().setItem(0, ItemStack.EMPTY);
                for (int i = 0; i < types.get(group).size(); i++) {
                    @SuppressWarnings("unchecked")
                    var type = (EntityType<? extends Mob>) types.get(group).get(i);
                    var m = mob(level, type, -4.0 + i * 3.0, -60, -6.5, true, sp);
                    if (m instanceof Slime slime) slime.setSize(3, true);
                    if (m instanceof Zombie && group == 0) {
                        m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                        m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                        m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                    }
                    m.setSilent(true);
                    mobs.add(m);
                }
            });
            client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
            shot(25, "nano_split/2_" + g + "_before");
            server(1, sp -> {
                for (int i = 0; i < mobs.size(); i++) {
                    var m = mobs.get(i);
                    boolean survives = group == 3 && i == 1;
                    m.hurt(m.damageSources().genericKill(), survives ? 2 : Float.MAX_VALUE);
                    Vec3 at = m.position().add(0, m.getBbHeight() * 0.55, 0);
                    Vec3 normal = new Vec3(Math.sin(0.36), Math.cos(0.36), 0.12);
                    int[] one = {m.getId()}, none = {};
                    boolean dead = m.isDeadOrDying();
                    PacketDistributor.sendToPlayer(sp,
                        new EntitySplitPacket(at, normal, dead ? one : none, dead ? none : one));
                }
            });
            for (int f = 0; f < 30; f++) {
                if (f == 2) client(0, () -> Singularity_Iteration.LOGGER.info("capture R1: group {}: {}", group,
                    EntitySplits.status()));
                shot(1, String.format("nano_split/2_%d_%02d", g, f));
            }
            server(30, sp -> mobs.forEach(Entity::discard));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * 0.1.11.240 (R2): the nano blade's slash art as it is played, seen from the side (night), from behind (noon; the mouse
     * is clicked while the cut waits) and in first person (noon): mobs with their AI on, one of them too strong to be
     * killed. Then one cut through 24 mobs, and modded mobs (GeckoLib) when their mod is installed. The log has the damage.
     */
    private static void sceneNanoSa() {
        final Entity[] eye = new Entity[1];
        final List<Mob> mobs = new ArrayList<>();
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.enableVsync().set(false); });
        server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true;
            var stand = EntityType.ARMOR_STAND.create(level);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.moveTo(8.6, -59.6, -4.2, 0, 0);
            stand.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -59.2, -5.2));
            stand.setYHeadRot(stand.getYRot());
            level.addFreshEntity(stand);
            eye[0] = stand;
        });
        String[] views = {"side", "third", "first", "crowd", "modded"};
        for (int v = 0; v < views.length; v++) {
            final String view = views[v];
            server(20, sp -> {
                var level = sp.serverLevel();
                level.setDayTime("side".equals(view) ? 18000 : 6000);
                look(sp, 0.5, -60, 0.5, 180, 8);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                ItemStack b = namedBlade(level, "nano_blade");
                CollabBlade.set(b,
                    new BladeCore("nano_blade", 200_000));
                sp.getInventory().setItem(0, b);
                sp.getInventory().selected = 0;
                mobs.forEach(Entity::discard);
                mobs.clear();
                var E = BuiltInRegistries.ENTITY_TYPE;
                List<ResourceLocation> types = new ArrayList<>();
                if ("crowd".equals(view)) {
                    for (int i = 0; i < 24; i++) types.add(ResourceLocation.withDefaultNamespace(new String[]{"husk", "creeper", "spider", "villager"}[i % 4]));
                } else if ("modded".equals(view)) {
                    for (String id : new String[]{"wilden_hunter", "wilden_stalker", "wilden_guardian", "starbuncle", "drygmy", "whirlisprig"})
                        types.add(ResourceLocation.fromNamespaceAndPath("ars_nouveau", id));
                } else {
                    for (String id : new String[]{"husk", "creeper", "spider", "enderman", "husk"}) types.add(ResourceLocation.withDefaultNamespace(id));
                }
                double[][] at = {{0.5, -4}, {-1.0, -6}, {2.0, -7.5}, {-0.6, -10}, {1.4, -12.5}};
                for (int i = 0; i < types.size(); i++) {
                    var type = E.getOptional(types.get(i)).orElse(null);
                    if (type == null) continue;
                    double x = "crowd".equals(view) ? -1.4 + (i % 4) * 1.25 : "modded".equals(view) ? -1.2 + (i % 2) * 2.6 : at[i][0];
                    double z = "crowd".equals(view) ? -4 - (i / 4) * 1.9 : "modded".equals(view) ? -4.5 - (i / 2) * 2.8 : at[i][1];
                    if (!(type.create(level) instanceof Mob m)) continue;
                    m.moveTo(x, -60, z, 0, 0);
                    m.setNoAi(true);
                    m.setPersistenceRequired();
                    m.setSilent(true);
                    level.addFreshEntity(m);
                    if (i == 4 && at.length == types.size()) {   // the one that lives
                        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                        m.setHealth(500);
                    }
                    mobs.add(m);
                }
            });
            client(20, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.hideGui = !"first".equals(view);   // without the HUD the game draws no hand either
                mc.player.getInventory().selected = 0;
                mc.options.setCameraType("third".equals(view) || "crowd".equals(view) || "modded".equals(view) ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                var cam = mc.level.getEntity(eye[0].getId());
                mc.setCameraEntity("side".equals(view) && cam != null ? cam : mc.player);
                EntitySplits.status();
            });
            server(10, sp -> {
                if (!"crowd".equals(view) && !"modded".equals(view)) mobs.forEach(m -> { m.setNoAi(false); m.setTarget(sp); });
                StringBuilder before = new StringBuilder();
                for (var m : mobs) before.append(m.getType().toShortString()).append(' ').append(Math.round(m.getHealth())).append(String.format(" z%.1f; ", m.getZ()));
                var combo = SlashBladeCombat.slashArts(sp, null);
                Singularity_Iteration.LOGGER.info("capture R2 {}: {} -> {}", view, before, combo);
            });
            for (int f = 0; f < 26; f++) {
                shot(1, String.format("nano_sa/%s_%02d", view, f));
                if (f == 5 && "third".equals(view)) server(0, sp -> Singularity_Iteration.LOGGER.info("capture R2 third: the mouse is clicked while the cut waits -> {}",
                    SlashBladeCombat.attack(sp, null)));
                if (f == 7) server(0, sp -> {
                    StringBuilder wait = new StringBuilder();
                    for (var m : mobs) wait.append(Math.round(m.getHealth())).append(String.format(" z%.1f; ", m.getZ()));
                    Singularity_Iteration.LOGGER.info("capture R2 {}: waiting: {}", view, wait);
                });
                if (f == 14 || f == 20) client(0, () -> Singularity_Iteration.LOGGER.info("capture R2 {}: {}", view,
                    EntitySplits.status()));
            }
            if ("third".equals(view)) server(0, sp -> Singularity_Iteration.LOGGER.info("capture R2 third: a click after the sheath -> {}",
                SlashBladeCombat.attack(sp, null)));
            server(10, sp -> {
                StringBuilder after = new StringBuilder();
                for (var m : mobs) after.append(m.getType().toShortString()).append(m.isAlive() ? " " + Math.round(m.getHealth()) : " killed").append("; ");
                Singularity_Iteration.LOGGER.info("capture R2 {}: after: {} blade {}", view, after,
                    CollabBlade.core(sp.getMainHandItem()));
            });
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * 0.1.11.241 (R3): the quantum blade's slash art as it is played: one strong target (from the side, night), three (from
     * behind, noon; the mouse is clicked while it waits), three in first person (noon, on stepped ground), six (from above,
     * night), and nobody. The log has who was chosen, the damage and the slowest frame.
     */
    private static void sceneQuantumSa() {
        final Entity[] eye = new Entity[1];
        final List<Mob> mobs = new ArrayList<>();
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.enableVsync().set(false); });
        server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true;
            var stand = EntityType.ARMOR_STAND.create(level);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            level.addFreshEntity(stand);
            eye[0] = stand;
        });
        String[] views = {"one", "three", "first", "six", "none"};
        for (int v = 0; v < views.length; v++) {
            final String view = views[v];
            server(20, sp -> {
                var level = sp.serverLevel();
                boolean night = "one".equals(view) || "six".equals(view);
                level.setDayTime(night ? 18000 : 6000);
                look(sp, 0.5, -60, 0.5, 180, 8);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                for (int x = -4; x <= 4; x++) level.setBlock(new BlockPos(x, -60, -7), ("first".equals(view)
                    ? Blocks.SMOOTH_STONE_SLAB : Blocks.AIR).defaultBlockState(), 3);
                eye[0].moveTo("six".equals(view) ? 7.5 : 8.0, "six".equals(view) ? -55.5 : -58.6, "six".equals(view) ? -1.0 : -2.0, 0, 0);
                ((LivingEntity) eye[0]).lookAt(EntityAnchorArgument.Anchor.EYES,
                    new Vec3(0.5, -59.2, -4.2));
                eye[0].setYHeadRot(eye[0].getYRot());
                ItemStack b = namedBlade(level, "quantum_blade");
                CollabBlade.set(b,
                    new BladeCore("quantum_blade", 400_000));
                sp.getInventory().setItem(0, b);
                if ("six".equals(view)) suitUp(sp);   // 0.1.11.245: the echoes wear the suit too
                else for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) sp.setItemSlot(slot, ItemStack.EMPTY);
                sp.getInventory().selected = 0;
                mobs.forEach(Entity::discard);
                mobs.clear();
                double[][] at = switch (view) {
                    case "one" -> new double[][]{{0.5, -5}};
                    case "three", "first" -> new double[][]{{-2.2, -4.5}, {0.8, -6.5}, {3.4, -4.0}};
                    case "six" -> new double[][]{{-3, -3}, {0.5, -4}, {4, -3}, {-2.5, -7}, {1.2, -8}, {4.2, -7}};
                    default -> new double[0][];
                };
                var types = List.of(EntityType.HUSK, EntityType.CREEPER,
                    EntityType.SPIDER);
                for (int i = 0; i < at.length; i++) {
                    var m = mob(level, types.get(i % 3), at[i][0], -60, at[i][1], true, sp);
                    m.setSilent(true);
                    if ("one".equals(view)) {
                        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                        m.setHealth(1000);
                    }
                    mobs.add(m);
                }
            });
            client(20, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.hideGui = !"first".equals(view);   // without the HUD the game draws no hand either
                mc.player.getInventory().selected = 0;
                mc.options.setCameraType("three".equals(view) || "none".equals(view) ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                var cam = mc.level.getEntity(eye[0].getId());
                mc.setCameraEntity(("one".equals(view) || "six".equals(view)) && cam != null ? cam : mc.player);
                BladeFxRenderer.slowest();
            });
            server(10, sp -> {
                var combo = SlashBladeCombat.slashArts(sp, null);
                Singularity_Iteration.LOGGER.info("capture R3 {}: {} mobs -> {}", view, mobs.size(), combo);
            });
            for (int f = 0; f < 26; f++) {
                shot(1, String.format("quantum_sa/%s_%02d", view, f));
                if (f == 7 && "three".equals(view)) server(0, sp -> Singularity_Iteration.LOGGER.info("capture R3 three: the mouse is clicked while it waits -> {}",
                    SlashBladeCombat.attack(sp, null)));
                if (f == 8) server(0, sp -> {
                    StringBuilder wait = new StringBuilder();
                    for (var m : mobs) wait.append(Math.round(m.getHealth())).append(String.format(" (%.1f, %.1f); ", m.getX(), m.getZ()));
                    Singularity_Iteration.LOGGER.info("capture R3 {}: waiting: {}", view, wait);
                });
                if (f == 14) client(0, () -> Singularity_Iteration.LOGGER.info("capture R3 {}: {}", view,
                    EntityShatters.status()));
            }
            client(0, () -> Singularity_Iteration.LOGGER.info("capture R3 {}: slowest frame of the effects {} us, {}", view,
                BladeFxRenderer.slowest() / 1000,
                BladeFxRenderer.echoes()));
            server(14, sp -> {
                StringBuilder after = new StringBuilder();
                for (var m : mobs) after.append(m.getType().toShortString()).append(m.isAlive() ? String.format(" %.1f (%.1f, %.1f, %.1f)", m.getHealth(), m.getX(), m.getY(), m.getZ()) : " killed").append("; ");
                Singularity_Iteration.LOGGER.info("capture R3 {}: after: {} blade {}", view, after,
                    CollabBlade.core(sp.getMainHandItem()));
            });
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * 0.1.11.242 (R4): the singularity blade's slash art as it is played: six mobs from the side (night), from behind with the
     * wielder in front of the hole (noon; the mouse is clicked while it waits), in first person (noon), one strong mob and an
     * iron golem (which cannot be moved; not a target) at dusk, and with the blade put away in between (no burst).
     */
    private static void sceneSingularitySa() {
        final Entity[] eye = new Entity[1];
        final List<Mob> mobs = new ArrayList<>();
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.enableVsync().set(false); });
        server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true;
            // something for the light to bend round: pillars and a lit wall behind the hole
            for (int x = -9; x <= 10; x += 3) for (int y = 0; y < 5; y++) {
                level.setBlock(new BlockPos(x, -60 + y, -14), (y == 3 ? Blocks.SEA_LANTERN
                    : Blocks.QUARTZ_PILLAR).defaultBlockState(), 3);
                level.setBlock(new BlockPos(-11, -60 + y, -13 + (x + 9)), (y == 3 ? Blocks.SEA_LANTERN
                    : Blocks.BRICKS).defaultBlockState(), 3);
            }
            var stand = EntityType.ARMOR_STAND.create(level);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.moveTo(9.5, -59.4, -3.0, 0, 0);
            stand.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -58.6, -4.2));
            stand.setYHeadRot(stand.getYRot());
            level.addFreshEntity(stand);
            eye[0] = stand;
        });
        String[] views = {"side", "third", "first", "strong", "away"};
        for (int v = 0; v < views.length; v++) {
            final String view = views[v];
            server(20, sp -> {
                var level = sp.serverLevel();
                level.setDayTime("side".equals(view) ? 18000 : "strong".equals(view) ? 12800 : 6000);
                look(sp, 0.5, -60, 0.5, 180, 8);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                ItemStack b = namedBlade(level, "singularity_blade");
                CollabBlade.set(b,
                    new BladeCore("singularity_blade", 2_000_000));
                sp.getInventory().setItem(0, b);
                sp.getInventory().setItem(1, ItemStack.EMPTY);
                sp.getInventory().selected = 0;
                mobs.forEach(Entity::discard);
                mobs.clear();
                double[][] at = "strong".equals(view) ? new double[][]{{2.5, -8}, {-3.5, -5}}
                    : new double[][]{{-4.5, -4}, {4.5, -5}, {-3, -10}, {3.5, -10.5}, {0.5, -12}, {5.5, -8}};
                for (int i = 0; i < at.length; i++) {
                    EntityType<? extends Mob> type = "strong".equals(view)
                        ? (i == 0 ? EntityType.HUSK : EntityType.IRON_GOLEM)
                        : i % 3 == 0 ? EntityType.HUSK : i % 3 == 1 ? EntityType.CREEPER
                            : EntityType.SPIDER;
                    var m = mob(level, type, at[i][0], -60, at[i][1], false, sp);
                    m.setSilent(true);
                    if ("strong".equals(view) && i == 0) {
                        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                        m.setHealth(1000);
                    }
                    mobs.add(m);
                }
            });
            client(5, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.hideGui = !"first".equals(view);   // without the HUD the game draws no hand either
                mc.player.getInventory().selected = 0;
                mc.options.setCameraType("third".equals(view) || "away".equals(view) ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                var cam = mc.level.getEntity(eye[0].getId());
                mc.setCameraEntity(("side".equals(view) || "strong".equals(view)) && cam != null ? cam : mc.player);
                BladeFxRenderer.slowest();
            });
            server(5, sp -> {
                var combo = SlashBladeCombat.slashArts(sp, null);
                Singularity_Iteration.LOGGER.info("capture R4 {}: {} mobs -> {}", view, mobs.size(), combo);
            });
            for (int f = 0; f < 32; f++) {
                shot(1, String.format("singularity_sa/%s_%02d", view, f));
                if (f == 8 && "third".equals(view)) server(0, sp -> Singularity_Iteration.LOGGER.info("capture R4 third: the mouse is clicked while it waits -> {}",
                    SlashBladeCombat.attack(sp, null)));
                if (f == 8 && "away".equals(view)) client(0, () -> Minecraft.getInstance().player.getInventory().selected = 1);
                if (f == 14) {
                    server(0, sp -> {
                        var hole = new Vec3(0.5, -58.1, -5.5);
                        StringBuilder wait = new StringBuilder();
                        for (var m : mobs) wait.append(m.getType().toShortString()).append(String.format(" %.0f, %.1f from the hole; ", m.getHealth(),
                            m.position().add(0, m.getBbHeight() * 0.5, 0).distanceTo(hole)));
                        Singularity_Iteration.LOGGER.info("capture R4 {}: before the burst: {}", view, wait);
                    });
                    client(0, () -> Singularity_Iteration.LOGGER.info("capture R4 {}: {} stretched", view,
                        EntityTides.count()));
                }
            }
            client(0, () -> Singularity_Iteration.LOGGER.info("capture R4 {}: slowest frame of the effects {} us, {} stretched at the end", view,
                BladeFxRenderer.slowest() / 1000,
                EntityTides.count()));
            server(14, sp -> {
                StringBuilder after = new StringBuilder();
                for (var m : mobs) after.append(m.getType().toShortString()).append(m.isAlive() ? String.format(" %.1f", m.getHealth()) : " killed").append("; ");
                Singularity_Iteration.LOGGER.info("capture R4 {}: after: {} blade {}", view, after,
                    CollabBlade.core(sp.getInventory().getItem(0)));
            });
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "singularity_sa".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSingularitySa();
        }
    }

    static {
        if (OUT != null && "quantum_sa".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneQuantumSa();
        }
    }

    static {
        if (OUT != null && "nano_sa".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneNanoSa();
        }
    }

    static {
        if (OUT != null && "nano_split".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneNanoSplit();
        }
    }

    static {
        if (OUT != null && "sb1_blades".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSb1Blades();
        }
    }

    // ------------------------------------------------------------------ 0.1.11.243 (R5): measurements of the collab blades

    /** The SlashBlade state of a blade (its members by name: SlashBlade is not on the class path of every run). */
    private static Object bladeState(ItemStack stack) throws ReflectiveOperationException {
        Object found = Class.forName("mods.flammpfeil.slashblade.capability.slashblade.BladeStateAccess").getMethod("of", ItemStack.class).invoke(null, stack);
        return ((Optional<?>) found).orElseThrow();
    }

    private static ItemStack swords(ItemStack blade, int colour) {
        try {
            bladeStateType().getMethod("setColorCode", int.class).invoke(bladeState(blade), colour);
        } catch (ReflectiveOperationException e) {
            Singularity_Iteration.LOGGER.error("capture: no colour set", e);
        }
        return blade;
    }

    private static String swords(ItemStack blade) {
        try {
            return Integer.toHexString((Integer) bladeStateType().getMethod("getColorCode").invoke(bladeState(blade)));
        } catch (ReflectiveOperationException e) {
            return e.toString();
        }
    }

    private static Class<?> bladeStateType() throws ReflectiveOperationException {
        return Class.forName("mods.flammpfeil.slashblade.capability.slashblade.ISlashBladeState");
    }

    /** A collab blade as it is when it has just been made (refine 10, 20, 40), with a thousand kills so that it has super arts. */
    private static ItemStack benchBlade(ServerLevel level, int kind, long eu) {
        int[] refine = {10, 20, 40};
        var of = CollabBlade.values()[kind];
        ItemStack b = namedBlade(level, of.id);
        try {
            Object s = bladeState(b);
            bladeStateType().getMethod("setRefine", int.class).invoke(s, refine[kind]);
            bladeStateType().getMethod("setKillCount", int.class).invoke(s, 1200);
            bladeStateType().getMethod("setProudSoulCount", int.class).invoke(s, 10_000);
        } catch (ReflectiveOperationException e) {
            Singularity_Iteration.LOGGER.error("capture R5: the blade cannot be set up", e);
        }
        CollabBlade.set(b,
            new BladeCore(of.id, eu));
        return b;
    }

    /** Fires the held blade's slash art: 0 normal, 1 just, 2 super (by SlashBlade's own way in for each). */
    private static String benchArt(ServerPlayer sp, Entity target, int variant) {
        try {
            Object s = bladeState(sp.getMainHandItem());
            Class<?> type = bladeStateType();
            type.getMethod("setTargetEntityId", Entity.class).invoke(s, target);
            if (variant == 2) {
                Class.forName("mods.flammpfeil.slashblade.ability.SuperSlashArts").getMethod("releaseSSA", ServerPlayer.class).invoke(null, sp);
            } else {
                int full = (int) type.getMethod("getFullChargeTicks", LIVING).invoke(s, sp);
                type.getMethod("doChargeAction", LIVING, int.class).invoke(s, sp, variant == 1 ? full + 1 : full + 20);
            }
            return String.valueOf(type.getMethod("getComboSeq").invoke(s));
        } catch (ReflectiveOperationException e) {
            Singularity_Iteration.LOGGER.error("capture R5: the art cannot be fired", e);
            return "failed";
        }
    }

    private static final Class<?> LIVING = LivingEntity.class;

    private static void benchStart(ServerPlayer sp) {
        var level = sp.serverLevel();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.setDayTime(18000);
        sp.setGameMode(GameType.SURVIVAL);
        sp.getAbilities().invulnerable = true;
    }

    /** Takes the style rank back to nothing: from S on SlashBlade adds to the damage, and the rank outlasts a measurement. */
    private static void benchNoRank(ServerPlayer sp) {
        try {
            var type = (Supplier<?>) Class.forName("mods.flammpfeil.slashblade.capability.concentrationrank.CapabilityConcentrationRank")
                .getField("RANK_POINT").get(null);
            Object rank = sp.getData((AttachmentType<?>) type.get());
            Class<?> of = Class.forName("mods.flammpfeil.slashblade.capability.concentrationrank.IConcentrationRank");
            of.getMethod("setRawRankPoint", long.class).invoke(rank, 0L);
            of.getMethod("setLastUpdte", long.class).invoke(rank, sp.level().getGameTime());
        } catch (ReflectiveOperationException e) {
            Singularity_Iteration.LOGGER.error("capture R5: the rank cannot be reset", e);
        }
    }

    private static void benchStand(ServerPlayer sp, ItemStack blade) {
        benchNoRank(sp);
        look(sp, 0.5, -60, 0.5, 180, 4);
        sp.getAbilities().flying = false;
        sp.onUpdateAbilities();
        sp.setOnGround(true);
        sp.getInventory().setItem(0, blade);
        sp.getInventory().selected = 0;
    }

    /**
     * Scene "sb_balance", 0.1.11.243 (R5): damage of the collab blades' arts in all three variants, with the EU they take,
     * and of SlashBlade's own art (the blade without EU), on still husks with 1000 health: one, six, and one with diamond
     * armour's protection (20, toughness 8). Then five seconds of clicks with and without EU (the passives). Logged only.
     */
    private static void sceneSbBalance() {
        final List<Mob> mobs = new ArrayList<>();
        final float full = 1000;   // the health attribute's cap is 1024
        final float[] dealt = new float[1];
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.enableVsync().set(false); });
        server(40, CaptureDirector::benchStart);
        String[] crowds = {"one", "six", "armoured"}, variants = {"normal", "just", "super"};
        for (int k = 0; k < 3; k++) for (int c = 0; c < 3; c++) for (int run = 0; run < 9; run++) {
            // runs 0-2: the collab art; 3-5: without EU; 6, 7: five seconds of clicks with and without EU; 8: nothing (control)
            if (c == 2 && run > 2 && run != 3 && run != 6 && run != 7 || run == 8) continue;
            final int kind = k, crowd = c, what = run;
            final long eu = what < 3 || what == 6 ? CollabBlade.values()[kind].euMax : 0;
            final long[] left = new long[1];
            server(6, sp -> {
                mobs.forEach(Entity::discard);
                mobs.clear();
                dealt[0] = 0;
                benchStand(sp, benchBlade(sp.serverLevel(), kind, eu));
                double[][] at = crowd != 1 ? new double[][]{{0.5, what >= 6 ? -2 : -4.5}}
                    : what >= 6 ? new double[][]{{0.5, -2}, {-0.6, -2}, {1.6, -2}, {0, -2.8}, {1, -2.8}, {0.5, -3.4}}
                        : new double[][]{{0.5, -3.5}, {-0.7, -4.5}, {1.7, -4.5}, {-0.2, -5.6}, {1.2, -5.6}, {0.5, -6.6}};
                for (double[] p : at) {
                    var m = mob(sp.serverLevel(), EntityType.HUSK, p[0], -60, p[1], true, sp);
                    m.setSilent(true);
                    m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(full);
                    m.getAttribute(Attributes.ARMOR).setBaseValue(crowd == 2 ? 20 : 0);
                    m.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(crowd == 2 ? 8 : 0);
                    m.setHealth(full);
                    mobs.add(m);
                }
            });
            if (what < 6) {
                server(16, sp -> {
                    String combo = benchArt(sp, mobs.get(0), what % 3);
                    left[0] = CollabBlade.core(sp.getMainHandItem()).eu();
                    Singularity_Iteration.LOGGER.info("capture R5 fired {}", combo);
                });
                client(90, () -> { });
            } else {
                for (int i = 0; i < 25; i++) server(i == 0 ? 16 : 3, sp -> SlashBladeCombat.attack(sp, mobs.get(0)));
                client(30, () -> { });
            }
            server(1, sp -> {
                StringBuilder each = new StringBuilder();
                for (var m : mobs) {
                    float d = full - (m.isAlive() ? m.getHealth() : 0);
                    dealt[0] += d;
                    each.append(String.format(" %.1f%s", d, m.isAlive() ? "" : "!"));
                }
                var of = CollabBlade.values()[kind];
                var core = CollabBlade.core(sp.getMainHandItem());
                Singularity_Iteration.LOGGER.info("capture R5 | {} | {} | {} | total {} | each{} | EU {} -> {} | wear {} | attack {}", of.id, crowds[crowd],
                    what < 3 ? "collab " + variants[what] : what < 6 ? "no EU " + variants[what - 3] : what == 6 ? "clicks, EU" : "clicks, no EU",
                    String.format("%.1f", dealt[0]), each, eu, core.eu(), sp.getMainHandItem().getDamageValue(),
                    String.format("%.1f", sp.getAttributeValue(Attributes.ATTACK_DAMAGE)));
            });
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "sb_balance".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSbBalance();
        }
    }

    /** Something behind the art for the screen effects and the light bending: a row of pillars with lamps. */
    private static void benchPillars(ServerLevel level) {
        for (int x = -9; x <= 10; x += 3) for (int y = 0; y < 5; y++)
            level.setBlock(new BlockPos(x, -60 + y, -14), (y == 3 ? Blocks.SEA_LANTERN
                : Blocks.QUARTZ_PILLAR).defaultBlockState(), 3);
    }

    private static String benchMob(Entity e) {
        return e.getType().toShortString() + (e instanceof LivingEntity l && l.isAlive()
            ? String.format(" %.1f (%.1f, %.1f, %.1f)", l.getHealth(), l.getX(), l.getY(), l.getZ()) : " killed") + "; ";
    }

    /**
     * Scene "sb_edge", 0.1.11.243 (R5): the collab arts on bosses (an awake wither, a warden, a ravager, an ender dragon), with
     * the warp screen effect option off, and the nano suit's camouflage (it
     * shares the copy of the picture with the black hole).
     */
    private static void sceneSbEdge() {
        final List<Mob> mobs = new ArrayList<>();
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.enableVsync().set(false); });
        server(40, sp -> { benchStart(sp); benchPillars(sp.serverLevel()); });
        List<EntityType<? extends Mob>> bosses = List.of(
            EntityType.WITHER, EntityType.WARDEN,
            EntityType.RAVAGER, EntityType.ENDER_DRAGON);
        for (int b = 0; b < bosses.size(); b++) for (int k = 0; k < 3; k++) {
            final int boss = b, kind = k;
            server(10, sp -> {
                mobs.forEach(Entity::discard);
                mobs.clear();
                sp.serverLevel().setDayTime(6000);
                benchStand(sp, benchBlade(sp.serverLevel(), kind, CollabBlade.values()[kind].euMax));
                var m = mob(sp.serverLevel(), bosses.get(boss), 0.5, boss == 3 ? -57 : -60, boss == 3 ? -9 : -7, false, sp);
                if (m instanceof WitherBoss wither) wither.setInvulnerableTicks(0);
                // without this a warden digs itself in at once
                if (boss == 1) m.finalizeSpawn(sp.serverLevel(), sp.serverLevel().getCurrentDifficultyAt(m.blockPosition()),
                    MobSpawnType.COMMAND, null);
                m.setSilent(true);
                mobs.add(m);
            });
            client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            server(3, sp -> {
                look(sp, 0.5, -60, 0.5, 180, 4);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                String before = benchMob(mobs.get(0));
                Singularity_Iteration.LOGGER.info("capture R5 edge: {} on {} -> {}", kind, before, benchArt(sp, mobs.get(0), 1));
            });
            for (int f = 0; f < 8; f++) {
                shot(6, String.format("sb_edge/boss%d_%d_%d", boss, kind, f));
                server(0, sp -> Singularity_Iteration.LOGGER.info("capture R5 edge: {} {}", kind, benchMob(mobs.get(0))));
            }
        }
        // the options: the warp screen effect off
        client(1, () -> FcsClientConfig.WARP_POST.set(false));
        for (int k = 0; k < 3; k++) {
            final int kind = k;
            server(10, sp -> {
                mobs.forEach(Entity::discard);
                mobs.clear();
                benchStand(sp, benchBlade(sp.serverLevel(), kind, CollabBlade.values()[kind].euMax));
                for (double[] p : new double[][]{{-1.5, -6}, {0.5, -7}, {2.5, -6}})
                    mobs.add(mob(sp.serverLevel(), EntityType.HUSK, p[0], -60, p[1], false, sp));
            });
            server(10, sp -> benchArt(sp, mobs.get(0), 1));
            for (int f = 0; f < 10; f++) shot(4, String.format("sb_edge/off%d_%d", kind, f));
        }
        client(1, () -> FcsClientConfig.WARP_POST.set(true));
        // the nano suit's camouflage
        server(10, sp -> {
            mobs.forEach(Entity::discard);
            mobs.clear();
            benchStand(sp, ItemStack.EMPTY);
            sp.teleportTo(sp.serverLevel(), 0.5, -60, -10, 180, 4);
            sp.setItemSlot(EquipmentSlot.HEAD, suitPiece("armor/item_armor_nano_helmet"));
            sp.setItemSlot(EquipmentSlot.CHEST, suitPiece("armor/item_armor_nano_chestplate", "optical_camo"));
            sp.setItemSlot(EquipmentSlot.LEGS, suitPiece("armor/item_armor_nano_leggings"));
            sp.setItemSlot(EquipmentSlot.FEET, suitPiece("armor/item_armor_nano_boots"));
        });
        shot(30, "sb_edge/camo_0");
        server(1, sp -> {
            var s = NanoSuit.state(sp);
            s.reserve = 100;
            s.camoTicks = 19;
        });
        for (int f = 1; f < 5; f++) shot(10, "sb_edge/camo_" + f);
        server(1, sp -> {
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) sp.setItemSlot(slot, ItemStack.EMPTY);
        });
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "sb_wingman", 0.1.11.243 (R5): a Wingman with each collab blade against four still husks with 1000 health; its
     * combos, the blade's EU and wear are logged. Since 0.1.11.244 blades with EU do not wear; before, the nano and quantum
     * blades broke in this fight.
     */
    private static void sceneSbWingman() {
        final List<Mob> mobs = new ArrayList<>();
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.hideGui = true; });
        server(40, CaptureDirector::benchStart);
        for (int k = 0; k < 3; k++) {
            final int kind = k;
            final String[] combo = {""};
            BlockPos armoryAt = new BlockPos(-30 - 6 * k, -60, 30);
            server(10, sp -> {
                var level = sp.serverLevel();
                for (var w : WingmanService.of(sp)) w.discard();
                mobs.forEach(Entity::discard);
                mobs.clear();
                look(sp, -29.5, -60, 33.5, 0, 6);
                place(level, armoryAt, "producer/block_armory", Direction.NORTH);
                if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                    armory.getEnergyStorageInternal().setStored(900_000);
                    armory.tryBind(sp);
                    var inv = armory.getItemHandler();
                    ItemStack blade = benchBlade(level, kind, CollabBlade.values()[kind].euMax);
                    ItemStack[] suit = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(Items.IRON_BOOTS), blade, ItemStack.EMPTY};
                    for (int c = 0; c < 6; c++) if (!suit[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                    Singularity_Iteration.LOGGER.info("capture R5 wingman {} deploy: {}", kind, WingmanService.deploy(sp, armory, 0,
                        WingmanMode.AUTO).getString());
                }
            });
            client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
            server(60, sp -> {
                for (int i = 0; i < 4; i++) {
                    var m = mob(sp.serverLevel(), EntityType.HUSK, -31.5 + i * 1.4, -60, 42.5 + (i & 1), true, sp);
                    m.setSilent(true);
                    m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                    m.setHealth(1000);
                    mobs.add(m);
                }
            });
            for (int t = 0; t < 340; t++) {
                final int tick = t;
                server(0, sp -> {
                    for (var w : WingmanService.of(sp)) {
                        try {
                            String now = String.valueOf(bladeStateType().getMethod("getComboSeq").invoke(bladeState(w.getMainHandItem())));
                            if (now.equals(combo[0])) continue;
                            combo[0] = now;
                            float left = 0;
                            for (var m : mobs) left += m.isAlive() ? m.getHealth() : 0;
                            Singularity_Iteration.LOGGER.info("capture R5 wingman {} step {} time {}: {} wear {} EU {} husks {} at {} from the first", kind, tick,
                                sp.level().getGameTime(), now, w.getMainHandItem().getDamageValue() + "/" + w.getMainHandItem().getMaxDamage(), CollabBlade.core(w.getMainHandItem()).eu(),
                                String.format("%.0f", left), String.format("%.1f", w.distanceTo(mobs.get(0))));
                        } catch (ReflectiveOperationException | RuntimeException e) {
                            Singularity_Iteration.LOGGER.error("capture R5 wingman: {}", e.toString());
                        }
                    }
                });
                if (t % 4 == 0) shot(0, String.format("sb_wingman/%d_%03d", kind, t));
            }
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static final List<Long> FRAMES = new ArrayList<>();
    private static long frameBegan;
    private static boolean timing;

    private static void frameLog(String what) {
        timing = false;
        if (FRAMES.isEmpty()) { Singularity_Iteration.LOGGER.warn("capture R5 perf {}: no frames", what); return; }
        long[] t = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
        Singularity_Iteration.LOGGER.info("capture R5 perf | {} | {} frames | mean {} ms | median {} | 99% {} | worst {}", what, t.length,
            String.format("%.2f", Arrays.stream(t).average().orElse(0) / 1e6), String.format("%.2f", t[t.length / 2] / 1e6),
            String.format("%.2f", t[(int) (t.length * 0.99)] / 1e6), String.format("%.2f", t[t.length - 1] / 1e6));
    }

    /**
     * Scene "sb_perf", 0.1.11.243 (R5): time of a whole frame (the CPU and, with a glFinish at its end, the GPU; no frame
     * limit) with six mobs: before and during each art, twice (the first use loads things), and the black hole close to
     * the eye, in front of a wall. Nothing else may run on the machine. No pictures are taken.
     */
    private static void sceneSbPerf() {
        final List<Mob> mobs = new ArrayList<>();
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> {
            if (!timing) { frameBegan = 0; return; }
            org.lwjgl.opengl.GL11.glFinish();
            long now = System.nanoTime();
            if (frameBegan != 0) FRAMES.add(now - frameBegan);
            frameBegan = now;
        });
        client(1, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            mc.options.hideGui = true;
        });
        server(40, sp -> { benchStart(sp); benchPillars(sp.serverLevel()); sp.serverLevel().setDayTime(6000); });
        client(100, () -> Singularity_Iteration.LOGGER.info("capture R5 perf: picture {} x {}, {}", Minecraft.getInstance().getMainRenderTarget().width,
            Minecraft.getInstance().getMainRenderTarget().height, org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER)));
        String[] names = {"nano", "quantum", "singularity", "singularity close"};
        for (int k = 0; k < 4; k++) for (int r = 0; r < 2; r++) {
            final int kind = Math.min(k, 2), round = r;
            final boolean close = k == 3;
            final String name = names[k];
            server(20, sp -> {
                mobs.forEach(Entity::discard);
                mobs.clear();
                benchStand(sp, benchBlade(sp.serverLevel(), kind, CollabBlade.values()[kind].euMax));
                if (close) for (int x = -4; x <= 4; x++) for (int y = 0; y < 4; y++)
                    sp.serverLevel().setBlock(new BlockPos(x, -60 + y, -3), Blocks.BRICKS.defaultBlockState(), 3);
                double[][] at = close ? new double[][]{{-1.5, -1.2}, {2.5, -1.2}, {-2, 1}, {3, 1}}
                    : new double[][]{{-2, -5}, {3, -5}, {0.5, -6}, {-1, -8}, {2, -8}, {0.5, -10}};
                for (double[] p : at) {
                    var m = mob(sp.serverLevel(), EntityType.HUSK, p[0], -60, p[1], false, sp);
                    m.setSilent(true);
                }
                mobs.addAll(sp.serverLevel().getEntitiesOfClass(Husk.class, sp.getBoundingBox().inflate(32)));
            });
            client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
            client(20, () -> { FRAMES.clear(); timing = true; });
            client(20, () -> frameLog(name + " " + (round + 1) + " before"));
            server(1, sp -> Singularity_Iteration.LOGGER.info("capture R5 perf: fired {}", benchArt(sp, mobs.get(0), 1)));
            client(0, () -> { FRAMES.clear(); timing = true; });
            client(60, () -> frameLog(name + " " + (round + 1) + " during the art"));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "sb_edge".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSbEdge();
        }
        if (OUT != null && "sb_wingman".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSbWingman();
        }
        if (OUT != null && "sb_perf".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSbPerf();
        }
    }

    /**
     * Scene "blade_look", 0.1.11.245: a collab blade's look (-Dsi.capture.blade=0..2, the quantum blade by default): sheathed at
     * the waist with and without EU, close up from three sides, at night, drawn in its slash art (full glow) and a combo (idle
     * glow), broken (sheathed), in first person, in the hotbar and inventory, and in item frames (with EU, without, broken).
     */
    private static void sceneBladeLook() {
        final int kind = Integer.getInteger("si.capture.blade", 1);
        final var of = CollabBlade.values()[kind];
        final Entity[] eye = new Entity[1];
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.hideGui = true; mc.options.fov().set(30); });
        server(40, sp -> {
            benchStart(sp);
            var level = sp.serverLevel();
            for (int x = -2; x <= 2; x++) for (int y = -60; y <= -57; y++)
                level.setBlock(new BlockPos(x, y, 12), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            for (int i = 0; i < 3; i++) {
                ItemStack b = benchBlade(level, kind, i == 1 ? 0 : of.euMax);
                if (i == 2) benchBreak(b);
                var frame = new ItemFrame(level, new BlockPos(1 - i, -59, 11), Direction.NORTH);
                frame.setItem(b);
                level.addFreshEntity(frame);
            }
            var stand = EntityType.ARMOR_STAND.create(level);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.moveTo(0.5, -60, 5, 0, 0);
            level.addFreshEntity(stand);
            eye[0] = stand;
        });
        String[] states = {"idle", "empty", "night", "broken"};
        // the camera round the wearer, who looks south: left side, left behind, behind, right, above
        double[][] from = {{4.2, 0.2, 0.4}, {3.2, 0.5, -2.6}, {-3.8, 0.5, -1.6}, {2.2, 2.6, -1.2}};
        for (String state : states) {
            server(10, sp -> {
                sp.serverLevel().setDayTime("night".equals(state) ? 18000 : 6000);
                ItemStack b = benchBlade(sp.serverLevel(), kind, "empty".equals(state) ? 0 : of.euMax);
                if ("broken".equals(state)) benchBreak(b);
                benchStand(sp, b);
                look(sp, 0.5, -60, 0.5, 0, 0);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
            });
            client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
            for (int v = 0; v < from.length; v++) {
                final double[] at = from[v];
                server(1, sp -> {
                    eye[0].moveTo(0.5 + at[0], -60 + at[1] - 0.75, 0.5 + at[2], 0, 0);
                    eye[0].lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -59.2, 0.1));
                    eye[0].setYHeadRot(eye[0].getYRot());
                });
                client(8, () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().level.getEntity(eye[0].getId())));
                shot(6, "blade_look/" + of.folder() + "_" + state + "_" + v);
            }
            client(1, () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player));
        }
        // the art, from the left and from the front; then a combo (idle glow). The art takes all the EU: lit to its end, then dark
        double[][] eyes = {{5.2, 1.6}, {2.0, 5.2}, {2.0, 5.2}};
        for (int c = 0; c < eyes.length; c++) {
            final double[] at = eyes[c];
            final boolean combo = c == 2;
            final String name = combo ? "combo" : "art" + c;
            server(10, sp -> {
                sp.serverLevel().setDayTime(6000);
                ItemStack b = benchBlade(sp.serverLevel(), kind, combo ? of.euMax : of.saEu);
                benchStand(sp, b);
                look(sp, 0.5, -60, 0.5, 0, 0);
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                eye[0].moveTo(0.5 + at[0], -60, 0.5 + at[1], 0, 0);
                eye[0].lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(0.5, -58.8, 0.8));
                eye[0].setYHeadRot(eye[0].getYRot());
            });
            client(10, () -> {
                Minecraft mc = Minecraft.getInstance();
                FcsClientConfig.WARP_POST.set(false);   // the screen effect would hide the colours
                mc.setCameraEntity(mc.level.getEntity(eye[0].getId()));
            });
            server(10, sp -> Singularity_Iteration.LOGGER.info("capture look: {} {}", name, combo
                ? SlashBladeCombat.attack(sp, null) : benchArt(sp, null, 1)));
            for (int f = 0; f < (combo ? 12 : 34); f++) shot(1, String.format("blade_look/%s_%s_%02d", of.folder(), name, f));
        }
        client(1, () -> {
            Minecraft mc = Minecraft.getInstance();
            FcsClientConfig.WARP_POST.set(true);
            mc.setCameraEntity(mc.player);
            mc.options.fov().set(70);
            mc.options.hideGui = false;
        });
        server(1, sp -> {
            for (int i = 0; i < 3; i++) {
                ItemStack b = benchBlade(sp.serverLevel(), kind, i == 1 ? 0 : of.euMax);
                if (i == 2) benchBreak(b);
                sp.getInventory().setItem(i, b);
            }
        });
        shot(20, "blade_look/" + of.folder() + "_first");
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(new InventoryScreen(mc.player)); });
        shot(15, "blade_look/" + of.folder() + "_inventory");
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.options.hideGui = true; });
        server(1, sp -> { look(sp, 0.5, -59.9, 9.2, 0, 0); });
        shot(30, "blade_look/" + of.folder() + "_frames");
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static void benchBreak(ItemStack blade) {
        try {
            blade.setDamageValue(blade.getMaxDamage() - 1);
            bladeStateType().getMethod("setBroken", boolean.class).invoke(bladeState(blade), true);
        } catch (ReflectiveOperationException e) {
            Singularity_Iteration.LOGGER.error("capture look: the blade cannot be broken", e);
        }
    }

    static {
        if (OUT != null && "blade_look".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneBladeLook();
        }
    }

    /**
     * Scene "blade_extra", 0.1.11.247: the rest of a collab blade's look (-PsiCaptureBlade as in blade_look): the sheath while
     * a slash art is charged, the broken blade drawn, what lies on the ground (the blade, the piece a broken one drops), and
     * the blade on a stand.
     */
    private static void sceneBladeExtra() {
        final int kind = Integer.getInteger("si.capture.blade", 1);
        final var of = CollabBlade.values()[kind];
        final Entity[] eye = new Entity[1];
        BiConsumer<double[], double[]> aim = (at, to) -> {
            eye[0].moveTo(at[0], at[1], at[2], 0, 0);
            eye[0].lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(to[0], to[1], to[2]));
            eye[0].setYHeadRot(eye[0].getYRot());
        };
        Runnable watch = () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().level.getEntity(eye[0].getId()));
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.pauseOnLostFocus = false; mc.options.hideGui = true; mc.options.fov().set(40); });
        server(40, sp -> {
            benchStart(sp);
            sp.serverLevel().setDayTime(6000);
            var stand = EntityType.ARMOR_STAND.create(sp.serverLevel());
            stand.setInvisible(true);
            stand.setNoGravity(true);
            sp.serverLevel().addFreshEntity(stand);
            eye[0] = stand;
            benchStand(sp, benchBlade(sp.serverLevel(), kind, of.euMax));
            look(sp, 0.5, -60, 0.5, 0, 0);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            aim.accept(new double[]{4.2, -60.6, -0.6}, new double[]{0.5, -59.1, -0.2});
        });
        if (kind == 2) {        // 0.1.11.248: the summoned swords of a blade made before, and of one whose owner chose a colour
            int[] given = {CollabBlade.OLD_SWORDS, 0x33CC66};
            server(1, sp -> {
                for (int i = 0; i < given.length; i++) sp.getInventory().setItem(7 + i, swords(benchBlade(sp.serverLevel(), kind, of.euMax), given[i]));
            });
            server(60, sp -> {
                for (int i = 0; i < given.length; i++) {
                    Singularity_Iteration.LOGGER.info("capture extra: swords {} -> {}", Integer.toHexString(given[i]), swords(sp.getInventory().getItem(7 + i)));
                    sp.getInventory().setItem(7 + i, ItemStack.EMPTY);
                }
            });
        }
        client(20, watch);
        client(10, () -> {
            var key = Minecraft.getInstance().options.keyUse;
            key.setDown(true);
            KeyMapping.click(key.getKey());
        });
        for (int f = 0; f < 10; f++) shot(4, "blade_extra/" + of.folder() + "_charge_" + f);
        server(0, sp -> Singularity_Iteration.LOGGER.info("capture extra: charging for {} ticks", sp.getTicksUsingItem()));
        client(1, () -> {
            Minecraft.getInstance().options.keyUse.setDown(false);
            Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player);
        });
        // the broken blade, drawn: a click does nothing with it, so its art is set
        server(80, sp -> {
            ItemStack b = benchBlade(sp.serverLevel(), kind, of.euMax);
            benchBreak(b);
            benchStand(sp, b);
            look(sp, 0.5, -60, 0.5, 0, 0);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            aim.accept(new double[]{2.6, -60.2, 4.4}, new double[]{0.5, -58.9, 0.8});
        });
        client(20, watch);
        server(5, sp -> {
            try {
                bladeStateType().getMethod("updateComboSeq", LIVING, ResourceLocation.class).invoke(bladeState(sp.getMainHandItem()), sp,
                    ResourceLocation.fromNamespaceAndPath("mio_icif", new String[]{"piezo_cleave", "collapse_cut", "event_horizon"}[kind]));
            } catch (ReflectiveOperationException e) {
                Singularity_Iteration.LOGGER.error("capture extra: the combo cannot be set", e);
            }
        });
        for (int f = 0; f < 9; f++) shot(1, "blade_extra/" + of.folder() + "_broken_" + f);
        // on the ground: a blade with EU, one without, and one that breaks in the hand; and on a stand
        client(1, () -> Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player));
        server(20, sp -> {
            var level = sp.serverLevel();
            for (int i = 0; i < 2; i++) {
                var item = new ItemEntity(level, 4.5 + i * 2, -59.5, 6.5, benchBlade(level, kind, i == 0 ? of.euMax : 0), 0, 0, 0);
                item.setPickUpDelay(32767);
                level.addFreshEntity(item);
            }
            ItemStack b = benchBlade(level, kind, 0);
            b.setDamageValue(b.getMaxDamage() - 1);
            benchStand(sp, b);
            look(sp, 2.5, -60, 6.5, 0, 0);
            try {       // what SlashBlade does when a blade breaks in its wielder's hand
                @SuppressWarnings("unchecked")
                var broken = (Consumer<LivingEntity>) Class.forName("mods.flammpfeil.slashblade.item.ItemSlashBlade")
                    .getMethod("getOnBroken", ItemStack.class).invoke(null, sp.getMainHandItem());
                broken.accept(sp);
            } catch (ReflectiveOperationException e) {
                Singularity_Iteration.LOGGER.error("capture extra: the blade cannot be broken", e);
            }
            for (var e : level.getEntities(sp, sp.getBoundingBox().inflate(4)))
                if (e.getClass() == ItemEntity.class && !(((ItemEntity) e).getItem().is(sp.getMainHandItem().getItem()))) e.discard();   // the burning souls hide the piece
                else if (e instanceof ItemEntity x) {
                    if (x.getClass() != ItemEntity.class) {
                        x.setPickUpDelay(32767);
                        x.setDeltaMovement(Vec3.ZERO);
                        x.setPos(2.5, -60, 6.5);
                    }
                    Singularity_Iteration.LOGGER.info("capture extra: on the ground {} {} at {}", e.getType(), x.getItem(), e.position());
                }
            sp.getInventory().setItem(0, ItemStack.EMPTY);
            for (int x = 8; x <= 11; x++) for (int y = -60; y <= -58; y++)
                level.setBlock(new BlockPos(x, y, 8), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            try {
                var type = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("slashblade", "bladestand_1"));
                Object s = Class.forName("mods.flammpfeil.slashblade.entity.BladeStandEntity").getMethod("createInstanceFromPos",
                    Level.class, BlockPos.class, Direction.class, Item.class)
                    .invoke(null, level, new BlockPos(9, -60, 6), Direction.UP, type);
                ((ItemFrame) s).setItem(benchBlade(level, kind, of.euMax));
                Singularity_Iteration.LOGGER.info("capture extra: stand {} added {}", type, level.addFreshEntity((Entity) s));
            } catch (ReflectiveOperationException e) {
                Singularity_Iteration.LOGGER.error("capture extra: no stand", e);
            }
            look(sp, 0.5, -60, -6.5, 0, 0);
        });
        double[][][] spots = {{{4.2, -59.8, 2.6}, {4.4, -60, 6.5}}, {{1.6, -60.2, 4.6}, {2.5, -59.6, 6.5}}, {{9.5, -59.8, 2.6}, {9.5, -59.6, 6.5}}};
        String[] names = {"ground", "piece", "stand"};
        for (int i = 0; i < spots.length; i++) {
            final double[][] spot = spots[i];
            server(40, sp -> aim.accept(spot[0], spot[1]));
            client(10, watch);
            shot(10, "blade_extra/" + of.folder() + "_" + names[i]);
            if ("piece".equals(names[i])) for (int t = 1; t < 5; t++) shot(14, "blade_extra/" + of.folder() + "_piece_" + t);   // it turns
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "blade_extra".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneBladeExtra();
        }
    }

    /**
     * Scene "wingman_blade" (-Dsi.capture.scene=wingman_blade), 0.1.11.48 (motion audit M3): a Wingman with a SlashBlade:
     * Resharped blade (the mod must be in the capture client's mods folder) attacking a still zombie from the side;
     * 0.1.11.53 (P1): on its own AI (the combo chains), a frame every 2 ticks. Without SlashBlade the scene shows nothing
     * useful.
     */
    private static void sceneWingmanBlade() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(18000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            level.setDayTime(6000);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, -6.5, -60, 6.5, -90, 6);   // looking east at the fight from the side
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                ItemStack blade = new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("slashblade", "slashblade_white")));
                Singularity_Iteration.LOGGER.info("capture blade: {}, the Armory takes it: {}", blade,
                    inv.isItemValid(mio_icif_armory.slotOf(0, ArmoryPiece.MAINHAND), blade));
                ItemStack[] suit = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                    new ItemStack(Items.IRON_BOOTS), blade, ItemStack.EMPTY};
                for (int c = 0; c < 6; c++) if (!suit[c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), suit[c], false);
                Singularity_Iteration.LOGGER.info("capture blade deploy: {}", WingmanService.deploy(sp, armory, 0,
                    WingmanMode.AUTO).getString());
            }
        });
        // 0.1.11.49 (F0): the Armory takes the blade as it is (no connector kit): the Wingman deployed from it holds the blade
        server(10, sp -> {
            for (var w : WingmanService.of(sp))
                Singularity_Iteration.LOGGER.info("capture blade held by the Wingman: {}", w.getMainHandItem());
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(60, "wingman_blade/00_formation");
        // 0.1.11.53 (P1): the Wingman fights a still zombie on its own (the stare, the cleave from above, ground and aerial
        // chains); every click and the combo it led to is logged ("blade ... click ->"); a frame every 2 ticks
        server(1, sp -> {
            var level = sp.serverLevel();
            var z = mob(level, EntityType.ZOMBIE, 2.5, -60, 6.5, true, sp);
            z.setInvulnerable(true);
            for (var w : WingmanService.of(sp)) {
                w.teleportTo(0.5, -55.5, 6.5);
                w.setDeltaMovement(Vec3.ZERO);
            }
            look(sp, 0.5, -60, 0.0, 0, 8);   // looking south at the fight from the side
        });
        for (int f = 0; f < 200; f++) shot(2, String.format("wingman_blade/f%03d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_blade".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanBlade();
        }
    }

    /**
     * Scene "wingman_escort" (-Dsi.capture.scene=wingman_escort), 0.1.11.51 (escort and open Armory phase F2): four escort
     * Wingmen form up on a hovering owner, who then flies a circle of 64 blocks 20 blocks above the ground, speeding up to
     * 4 blocks per tick (the maneuver flight's top speed) in 60 ticks and flying 600 server ticks (about six laps), at the
     * end looking back over the shoulder (first person); the camera looks back at the
     * owner's face (the V behind). The distances of the Wingmen to the owner are logged every 20 ticks.
     */
    private static void sceneWingmanEscort() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        double cx = 0.5, cz = 0.5, radius = 64, height = -40;
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            look(sp, cx + radius, height, cz, 0, 10);   // at the start of the circle, facing south (+z): the way round
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[][] sets = {
                    {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD},
                    {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.BOW},
                    {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS, Items.CROSSBOW},
                    {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.TRIDENT}};
                for (int st = 0; st < sets.length; st++) {
                    for (int c = 0; c < 5; c++) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), new ItemStack(sets[st][c]), false);
                    Singularity_Iteration.LOGGER.info("capture escort deploy {}: {}", st, WingmanService.deploy(sp, armory, st,
                        WingmanMode.CLOSE).getString());
                }
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        // the squad flies up from the Armory and forms up on the hovering owner
        for (int t = 0; t < 140; t++) server(1, sp -> sp.connection.teleport(cx + radius, height, cz, 0, 10));
        shot(1, "wingman_escort/00_formed");
        // the flight runs on the server tick (a client step can come every other server tick), 600 ticks; at the end the
        // owner looks back over the shoulder while flying on (the formation follows the flight, not the view)
        AtomicBoolean lookBack = new AtomicBoolean();
        server(1, sp -> {
            var uuid = sp.getUUID();
            int[] tick = {0};
            double[] angle = {0};
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                if (tick[0] >= 600) return;
                ServerPlayer p = e.getServer().getPlayerList().getPlayer(uuid);
                if (p == null) return;
                int t = tick[0]++;
                double speed = Math.min(4.0, (t + 1) * 4.0 / 60);
                angle[0] += speed / radius;
                double a = angle[0];
                // counter-clockwise seen from above: the velocity is (-sin a, cos a), the yaw a
                float yaw = (float) Math.toDegrees(a) + (lookBack.get() ? 150 : 0);
                p.connection.teleport(cx + Math.cos(a) * radius, height, cz + Math.sin(a) * radius, yaw, lookBack.get() ? 5 : 10);
                if (t % 20 == 19) {
                    StringBuilder line = new StringBuilder();
                    for (var w : WingmanService.of(p))
                        line.append(String.format(Locale.ROOT, " [%.1f m, %.2f b/t]", w.distanceTo(p), w.getDeltaMovement().length()));
                    Singularity_Iteration.LOGGER.info("capture escort t={} speed {}:{}", t + 1, String.format(Locale.ROOT, "%.2f", speed), line);
                }
            });
        });
        for (int f = 0; f < 30; f++) shot(5, String.format("wingman_escort/f%02d", f));
        client(1, () -> { lookBack.set(true); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        for (int f = 0; f < 10; f++) shot(5, String.format("wingman_escort/back_%02d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_escort".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanEscort();
        }
    }

    /**
     * Scene "wingman_swap" (-Dsi.capture.scene=wingman_swap), 0.1.11.54 (gaze and Iron Man phase P2): the owner in iron
     * armour calls a Wingman in a diamond suit to swap; seen from behind the owner (the Wingman comes to face them), a
     * frame every 2 ticks until the Wingman stands in the iron suit.
     */
    private static void sceneWingmanSwap() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, 0.5, 0, 5);
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            sp.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[] set = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
                    Items.DIAMOND_SWORD};
                for (int c = 0; c < 5; c++) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), new ItemStack(set[c]), false);
                Singularity_Iteration.LOGGER.info("capture swap deploy: {}", WingmanService.deploy(sp, armory, 0,
                    WingmanMode.CLOSE).getString());
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        shot(120, "wingman_swap/00_before");
        server(1, sp -> {
            for (var w : WingmanService.of(sp))
                Singularity_Iteration.LOGGER.info("capture swap start: {}", w.swap.suitUp(sp));
        });
        for (int f = 0; f < 70; f++) shot(2, String.format("wingman_swap/f%02d", f));
        server(1, sp -> {
            for (var w : WingmanService.of(sp))
                Singularity_Iteration.LOGGER.info("capture swap after: owner {} {} / Wingman {} {} phase {}", sp.getItemBySlot(EquipmentSlot.CHEST),
                    sp.getMainHandItem(), w.getItemBySlot(EquipmentSlot.CHEST), w.getMainHandItem(), w.swap.swapPhase());
        });
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(40, "wingman_swap/90_after");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_swap".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanSwap();
        }
    }

    /**
     * Scene "wingman_eject" (-Dsi.capture.scene=wingman_eject), 0.1.11.55 (gaze and Iron Man phase P3): the owner in a
     * golden suit with a paired remote sends the suit on: the pieces come off and a Wingman stands up in them in front of
     * the owner; seen from the front, a frame every 2 ticks.
     */
    private static void sceneWingmanEject() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, 0.5, 0, 5);
            sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
            sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
            sp.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
                remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), armoryAt));
                sp.getInventory().setItem(8, remote);
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(40, "wingman_eject/00_before");
        server(1, sp -> Singularity_Iteration.LOGGER.info("capture eject: {}",
            WingmanService.eject(sp).getString()));
        for (int f = 0; f < 40; f++) shot(2, String.format("wingman_eject/f%02d", f));
        server(1, sp -> {
            for (var w : WingmanService.of(sp))
                Singularity_Iteration.LOGGER.info("capture eject after: owner chest {} / Wingman {} {} mode {}", sp.getItemBySlot(EquipmentSlot.CHEST),
                    w.getItemBySlot(EquipmentSlot.CHEST), w.getMainHandItem(), w.mode());
        });
        shot(20, "wingman_eject/90_after");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_eject".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanEject();
        }
    }

    /**
     * Scene "wingman_rescue" (-Dsi.capture.scene=wingman_rescue), 0.1.11.56 (gaze and Iron Man phase P4): an owner without
     * armour falls from 45 blocks; the escort Wingman (diamond suit) catches them in the air and swaps suits. Seen in third
     * person, a frame every 2 ticks.
     */
    private static void sceneWingmanRescue() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.getAbilities().mayfly = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, 0.5, 0, 5);
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                sp.setItemSlot(slot, ItemStack.EMPTY);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[] set = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
                    Items.DIAMOND_SWORD};
                for (int c = 0; c < 5; c++) inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), new ItemStack(set[c]), false);
                Singularity_Iteration.LOGGER.info("capture rescue deploy: {}", WingmanService.deploy(sp, armory, 0,
                    WingmanMode.CLOSE).getString());
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        shot(100, "wingman_rescue/00_formed");
        server(1, sp -> sp.connection.teleport(0.5, -15, 0.5, 0, 30));   // 45 blocks up: the fall starts
        for (int f = 0; f < 60; f++) {
            int frame = f;
            server(0, sp -> {
                if (frame % 5 == 0) Singularity_Iteration.LOGGER.info("capture rescue f{}: y {} fall {} slow {} chest {}", frame,
                    String.format(Locale.ROOT, "%.1f", sp.getY()), String.format(Locale.ROOT, "%.1f", sp.fallDistance),
                    sp.hasEffect(MobEffects.SLOW_FALLING), sp.getItemBySlot(EquipmentSlot.CHEST));
            });
            shot(2, String.format("wingman_rescue/f%02d", f));
        }
        server(1, sp -> Singularity_Iteration.LOGGER.info("capture rescue after: alive {} health {} chest {} on ground {}", sp.isAlive(),
            sp.getHealth(), sp.getItemBySlot(EquipmentSlot.CHEST), sp.onGround()));
        client(40, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_rescue".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanRescue();
        }
    }

    /**
     * Scene "piece_call" (-Dsi.capture.scene=piece_call), 0.1.11.57 (gaze and Iron Man phase P5): the piece wheel, then a
     * helmet called from the Armory flying onto the owner (seen from the front), a frame every 2 ticks.
     */
    private static void scenePieceCall() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-6, -60, 6);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, 0.5, 0, 5);
            sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            sp.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                armory.getItemHandler().insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.HEAD), new ItemStack(Items.DIAMOND_HELMET), false);
                ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
                remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), armoryAt));
                sp.getInventory().setItem(8, remote);
            }
        });
        client(5, () -> Minecraft.getInstance().setScreen(new PieceCallScreen()));
        shot(20, "piece_call/00_wheel");
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        server(5, sp -> Singularity_Iteration.LOGGER.info("capture piece call: {}", ArmoryPieceCall.call(sp,
            sp.serverLevel().getBlockEntity(armoryAt) instanceof mio_icif_armory a ? a : null, ArmoryPiece.HEAD.ordinal()).getString()));
        for (int f = 0; f < 50; f++) shot(2, String.format("piece_call/f%02d", f));
        server(1, sp -> Singularity_Iteration.LOGGER.info("capture piece call after: head {} chest {}", sp.getItemBySlot(EquipmentSlot.HEAD),
            sp.getItemBySlot(EquipmentSlot.CHEST)));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "piece_call".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scenePieceCall();
        }
    }

    /**
     * Scene "wingman_callouts" (-Dsi.capture.scene=wingman_callouts), 0.1.11.58 (gaze and Iron Man phase P6): a Wingman in
     * a badly damaged suit (sparks, smoke, an unsteady flight) fights two zombies near the owner; the GUI is on, so the
     * callouts (deployed, lock-on, kill, ...) show beside the squad HUD. A frame every 10 ticks.
     */
    private static void sceneWingmanCallouts() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, -6.5, 0, 8);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[] set = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.IRON_SWORD};
                for (int c = 0; c < 5; c++) {
                    ItemStack stack = new ItemStack(set[c]);
                    if (c == 1) stack.setDamageValue(stack.getMaxDamage() - stack.getMaxDamage() / 5);   // 20 %: sparks and smoke
                    inv.insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), stack, false);
                }
                Singularity_Iteration.LOGGER.info("capture callouts deploy: {}", WingmanService.deploy(sp, armory, 0,
                    WingmanMode.AUTO).getString());
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        server(60, sp -> {
            var level = sp.serverLevel();
            mob(level, EntityType.ZOMBIE, -2.5, -60, 6.5, true, sp);
            mob(level, EntityType.ZOMBIE, 3.5, -60, 7.5, true, sp);
        });
        for (int f = 0; f < 24; f++) shot(10, String.format("wingman_callouts/f%02d", f));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_callouts".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanCallouts();
        }
    }

    /**
     * Scene "clean_slate" (-Dsi.capture.scene=clean_slate), 0.1.11.59 (gaze and Iron Man phase P7): three Wingmen (gold,
     * diamond, netherite) form up; the protocol is asked twice; they climb and burst in their colours. Looking up, a frame
     * every 3 ticks.
     */
    private static void sceneCleanSlate() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(14000);   // night: the bursts show
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, 0.5, 0, -10);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[][] sets = {
                    {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS},
                    {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS},
                    {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}};
                for (int st = 0; st < sets.length; st++) {
                    for (int c = 0; c < 4; c++) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), new ItemStack(sets[st][c]), false);
                    WingmanService.deploy(sp, armory, st,
                        WingmanMode.CLOSE);
                }
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(120, "clean_slate/00_formed");
        server(1, sp -> {
            Singularity_Iteration.LOGGER.info("capture clean slate 1: {}", WingmanCleanSlate.request(sp).getString());
            Singularity_Iteration.LOGGER.info("capture clean slate 2: {}", WingmanCleanSlate.request(sp).getString());
        });
        server(5, sp -> look(sp, sp.getX(), sp.getY(), sp.getZ(), 0, -70));
        for (int f = 0; f < 40; f++) shot(3, String.format("clean_slate/f%02d", f));
        server(1, sp -> {
            var level = sp.serverLevel();
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory)
                Singularity_Iteration.LOGGER.info("capture clean slate after: Wingmen {}, Armory chest pieces {} {} {}",
                    WingmanService.of(sp).size(), armory.piece(0, ArmoryPiece.CHEST),
                    armory.piece(1, ArmoryPiece.CHEST), armory.piece(2, ArmoryPiece.CHEST));
        });
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "clean_slate".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneCleanSlate();
        }
    }

    /**
     * Scene "wingman_pilot" (-Dsi.capture.scene=wingman_pilot), 0.1.11.60 (gaze and Iron Man phase P8): the owner (quantum
     * chestplate with the entanglement relay) pilots an iron Wingman: the view from its eyes with the pilot line on top, a
     * flight ahead (the forward key held), a look back at the body that stayed, then the way back into the body.
     */
    private static void sceneWingmanPilot() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            look(sp, 0.5, -60, 0.5, 0, 5);
            ItemStack chest = item("armor/item_armor_quantum_chestplate");
            if (chest.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(chest, armor.getMaxEnergy(chest));
            SuitModules.install(chest, SuitModuleType.ENTANGLEMENT_RELAY);
            sp.setItemSlot(EquipmentSlot.CHEST, chest);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[][] sets = {
                    {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.IRON_SWORD},
                    {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS, Items.BOW}};
                for (int st = 0; st < sets.length; st++) {
                    for (int c = 0; c < 5; c++) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), new ItemStack(sets[st][c]), false);
                    WingmanService.deploy(sp, armory, st,
                        WingmanMode.AUTO);
                }
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        server(100, sp -> {
            var list = WingmanService.of(sp);
            var w = list.stream().filter(x -> x.getMainHandItem().is(Items.IRON_SWORD)).findFirst().orElse(list.get(0));
            Singularity_Iteration.LOGGER.info("capture pilot start: {} (relay {})", WingmanPilot.start(sp, w),
                WingmanCommands.commander(sp));
        });
        shot(20, "wingman_pilot/00_remote_view");
        client(1, () -> KeyMapping.set(Minecraft.getInstance().options.keyUp.getKey(), true));
        for (int f = 0; f < 6; f++) shot(5, String.format("wingman_pilot/f%02d_ahead", f));
        client(1, () -> KeyMapping.set(Minecraft.getInstance().options.keyUp.getKey(), false));
        client(10, () -> { var p = Minecraft.getInstance().player; if (p != null) { p.setYRot(180); p.setXRot(15); } });
        shot(10, "wingman_pilot/10_look_back");
        server(1, sp -> Singularity_Iteration.LOGGER.info("capture pilot during: piloting {}, body at {}",
            WingmanPilot.piloting(sp), sp.position()));
        client(1, () -> SquadClient.send(
            WingmanCommands.A_PILOT_EXIT,
            WingmanCommandPackets.ALL, (byte) 0, null, -1));
        shot(20, "wingman_pilot/20_back_in_body");
        server(1, sp -> Singularity_Iteration.LOGGER.info("capture pilot after: piloting {}",
            WingmanPilot.piloting(sp)));
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wingman_pilot".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWingmanPilot();
        }
    }

    /**
     * Scene "wheel_fans" (-Dsi.capture.scene=wheel_fans), 0.1.11.65 (hit feel and constructivist FX phase Q4): the command
     * wheel with the squad control fan (modes, follow squad, return) and with the new suit fan (swap, send, pilot, Clean
     * Slate). The owner wears the entanglement relay and has two Wingmen.
     */
    private static void sceneWheelFans() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            sp.setGameMode(GameType.SURVIVAL);
            look(sp, 0.5, -60, 0.5, 0, 5);
            ItemStack chest = item("armor/item_armor_quantum_chestplate");
            if (chest.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(chest, armor.getMaxEnergy(chest));
            SuitModules.install(chest, SuitModuleType.ENTANGLEMENT_RELAY);
            sp.setItemSlot(EquipmentSlot.CHEST, chest);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                for (int st = 0; st < 2; st++) {
                    inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.CHEST), new ItemStack(Items.IRON_CHESTPLATE), false);
                    inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.HEAD), new ItemStack(Items.IRON_HELMET), false);
                    WingmanService.deploy(sp, armory, st,
                        WingmanMode.AUTO);
                }
            }
        });
        client(120, () -> {
            Minecraft mc = Minecraft.getInstance();
            var screen = new CommandWheelScreen(
                new CommandWheelClient.Target(mc.player.position(), false, -1, null, 0));
            mc.setScreen(screen);
            screen.previewPage("SQUAD", 0);
        });
        shot(20, "wheel_fans/1_squad");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SUIT", 2); });
        shot(10, "wheel_fans/2_suit");
        // 0.1.11.310 (Wingman audit batch 4): the orders fan and the gear fan, then the same with a paired remote and no relay
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SQUAD", 0); });
        shot(10, "wheel_fans/3_squad");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("GEAR", 3); });
        shot(10, "wheel_fans/4_gear");
        server(1, sp -> {
            ItemStack plain = item("armor/item_armor_quantum_chestplate");
            if (plain.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(plain, armor.getMaxEnergy(plain));
            sp.setItemSlot(EquipmentSlot.CHEST, plain);
            ItemStack remote = item("normal/item_armory_remote");
            remote.set(ArmoryComponents.TARGET.get(),
                GlobalPos.of(sp.level().dimension(), armoryAt));
            sp.getInventory().add(remote);
        });
        client(40, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SUIT", 5); });
        shot(10, "wheel_fans/5_remote_suit");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SQUAD", 1); });
        shot(10, "wheel_fans/6_remote_squad");
        // 0.1.11.311 (Wingman audit batch 5): a full finisher with a target near (the orders fan names its style), then the
        // squad panel with the finisher strip and the boss card of a Wither
        server(1, sp -> {
            var level = sp.serverLevel();
            sp.getData(SuitRegistry.WINGMAN_COMMAND).finisherCharge = 100;
            level.getServer().setDifficulty(Difficulty.NORMAL, true);   // peaceful removes the mobs
            var zombie = EntityType.ZOMBIE.create(level);
            zombie.moveTo(4.5, -60, 6.5);
            zombie.setNoAi(true);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            zombie.setHealth(400);
            level.addFreshEntity(zombie);
            var wither = EntityType.WITHER.create(level);
            wither.moveTo(-6.5, -58, 14.5);
            wither.setNoAi(true);
            wither.setHealth(wither.getMaxHealth() * 0.7F);
            level.addFreshEntity(wither);
        });
        client(40, () -> { if (Minecraft.getInstance().screen instanceof CommandWheelScreen w) w.previewPage("SQUAD", 4); });
        shot(10, "wheel_fans/7_finisher_ready");
        client(1, () -> Minecraft.getInstance().setScreen(null));
        shot(20, "wheel_fans/8_squad_finisher_boss");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "wheel_fans".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWheelFans();
        }
    }

    /**
     * Scene "nozzles" (-Dsi.capture.scene=nozzles), 0.1.11.66 (quantum flight phase R0): the full quantum suit in maneuver
     * flight with each frame core (none, propulsion, graviton): hover from the back and the front, then the cruise from the
     * back; the base suit once more in the classic style.
     */
    private static void sceneNozzles() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
        });
        // 0.1.11.124 (E1): no "base_classic" pass any more (the classic style is archived)
        String[] cores = {null, "PROPULSION", "GRAVITON"};
        String[] names = {"base", "propulsion", "graviton"};
        for (int i = 0; i < cores.length; i++) {
            final String core = cores[i], name = names[i];
            client(1, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(null);   // another scene's timer opened the management screen here
                mc.options.keyUp.setDown(false);
                mc.options.keySprint.setDown(false);
            });
            server(5, sp -> {
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                String[][] suit = {{"HEAD", "armor/item_armor_quantum_helmet"}, {"CHEST", "armor/item_armor_quantum_chestplate"},
                    {"LEGS", "armor/item_armor_quantum_leggings"}, {"FEET", "armor/item_armor_quantum_boots"}};
                for (String[] p : suit) {
                    ItemStack st = item(p[1]);
                    if (st.getItem() instanceof IBatteryItem b) b.setEnergy(st, b.getMaxEnergy(st));
                    if (p[0].equals("CHEST")) {
                        ArmorFeatures.setEnabled(st, "special_maneuver", true);
                        if (core != null) FrameCores.install(st,
                            FrameCore.valueOf(core));
                    }
                    sp.setItemSlot(EquipmentSlot.valueOf(p[0]), st);
                }
                sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                sp.teleportTo(sp.serverLevel(), 0.5, -50, -20.5, 0, 8);
                sp.getAbilities().mayfly = true;
                sp.getAbilities().flying = true;
                sp.onUpdateAbilities();
            });
            client(3, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            client(29, () -> Minecraft.getInstance().setScreen(null));
            shot(1, "nozzles/" + name + "_1_hover_back");
            client(1, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
            client(7, () -> Minecraft.getInstance().setScreen(null));
            shot(1, "nozzles/" + name + "_2_hover_front");
            client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            server(2, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -40, -60.5, 0, -4));
            client(3, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
            client(19, () -> Minecraft.getInstance().setScreen(null));
            shot(1, "nozzles/" + name + "_3_cruise");
            client(1, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
            client(3, () -> Minecraft.getInstance().setScreen(null));
            shot(1, "nozzles/" + name + "_4_cruise_front");
        }
        client(1, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        });
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "nozzles".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneNozzles();
        }
    }

    /** 0.1.11.67: puts on the full charged quantum suit, maneuver armed, with a frame core (null: none), flying at a spot. */
    private static void quantumFlyer(ServerPlayer sp, String core, double x, double y, double z) {
        sp.getAbilities().flying = false;
        sp.onUpdateAbilities();
        String[][] suit = {{"HEAD", "armor/item_armor_quantum_helmet"}, {"CHEST", "armor/item_armor_quantum_chestplate"},
            {"LEGS", "armor/item_armor_quantum_leggings"}, {"FEET", "armor/item_armor_quantum_boots"}};
        for (String[] p : suit) {
            ItemStack st = item(p[1]);
            if (st.getItem() instanceof IBatteryItem b) b.setEnergy(st, b.getMaxEnergy(st));
            if (p[0].equals("CHEST")) {
                ArmorFeatures.setEnabled(st, "special_maneuver", true);
                if (core != null) FrameCores.install(st,
                    FrameCore.valueOf(core));
            }
            sp.setItemSlot(EquipmentSlot.valueOf(p[0]), st);
        }
        sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sp.teleportTo(sp.serverLevel(), x, y, z, 0, 8);
        sp.getAbilities().mayfly = true;
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
    }

    /** 0.1.11.67: releases the movement keys and closes any screen (another scene's timer opens the management screen). */
    private static void releaseKeys() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        for (var k : new KeyMapping[]{mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keySprint})
            k.setDown(false);
    }

    /**
     * Scene "rcs" (-Dsi.capture.scene=rcs), 0.1.11.67 (quantum flight phase R1): the reaction control of the quantum suit.
     * Hover: a turn to the right (the right pod side jets), a strafe to the left (right side jets and forearm), the drift
     * stopped after the forward key is let go (chest jets); cruise: a pull up (crown), the brake after the sprint is let go
     * (crown and retro jets, main thrust cut); the propulsion core turning (booster side jets).
     */
    private static void sceneRcs() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            quantumFlyer(sp, null, 0.5, -50, -20.5);
        });
        client(3, () -> { releaseKeys(); Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
        // hover, turning right
        client(30, CaptureDirector::releaseKeys);
        for (int i = 0; i < 6; i++) client(1, () -> { var pl = Minecraft.getInstance().player; pl.setYRot(pl.getYRot() + 9); });
        shot(1, "rcs/1_hover_yaw_right");
        client(0, () -> { var pl = Minecraft.getInstance().player;   // 0.1.11.127 (E4): which ports fire at the shot
            var nz = NozzleDraw.worn(pl, 0F);
            Singularity_Iteration.LOGGER.info("capture rcs outputs {}", Arrays.toString(
                Flyers.nozzleOutput(pl, nz, 0F))); });
        // hover, strafing left
        client(10, () -> { releaseKeys(); Minecraft.getInstance().options.keyLeft.setDown(true); });
        shot(6, "rcs/2_hover_strafe_left");
        // hover, the forward drift stopped
        client(1, () -> { releaseKeys(); Minecraft.getInstance().options.keyUp.setDown(true); });
        client(14, CaptureDirector::releaseKeys);
        shot(2, "rcs/3_hover_drift_brake");
        // cruise, pulling up, then braking
        server(10, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -40, -60.5, 0, 4));
        client(3, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        client(30, () -> Minecraft.getInstance().setScreen(null));
        for (int i = 0; i < 5; i++) client(1, () -> { var pl = Minecraft.getInstance().player; pl.setXRot(pl.getXRot() - 5); });
        shot(1, "rcs/4_cruise_pull_up");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));   // 0.1.11.71: the light tunnel
        shot(2, "rcs/4b_cruise_first_person");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        client(15, () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.player.setXRot(0); });
        client(1, () -> Minecraft.getInstance().options.keySprint.setDown(false));
        shot(2, "rcs/5_cruise_brake");
        // the propulsion core, hover turning right
        client(1, CaptureDirector::releaseKeys);
        server(20, sp -> quantumFlyer(sp, "PROPULSION", 0.5, -50, -20.5));
        client(30, CaptureDirector::releaseKeys);
        for (int i = 0; i < 6; i++) client(1, () -> { var pl = Minecraft.getInstance().player; pl.setYRot(pl.getYRot() + 9); });
        shot(1, "rcs/6_propulsion_yaw_right");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "rcs".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneRcs();
        }
    }

    /**
     * Scene "impact" (-Dsi.capture.scene=impact), 0.1.11.68 (quantum flight phase R2): the weight of the quantum flight. A
     * dive into the ground (hard landing: cracks and the heavy ring), the take-off burst (staged at the feet), the boost
     * out of the hover (stretched main wedges, wider view), the hard brake (the brake jets together), a cruise into a
     * stone wall (cracks in the wall, the ring out of it). 0.1.11.69: pigs around the touchdown are thrown off by the
     * shockwave.
     */
    private static void sceneImpact() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            var stone = Blocks.STONE.defaultBlockState();
            for (int x = -8; x <= 8; x++) for (int y = -60; y <= -44; y++) level.setBlock(new BlockPos(x, y, 40), stone, 3);
            // 0.1.11.69 (R3): a ring of pigs around the touchdown, for the shockwave
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4, r = i % 2 == 0 ? 2.2 : 3.6;
                var pig = EntityType.PIG.create(level);
                if (pig == null) continue;
                pig.moveTo(0.5 + Math.cos(a) * r, -60, -20.5 + Math.sin(a) * r, (float) Math.toDegrees(a), 0);
                pig.setPersistenceRequired();   // with AI: a mob without AI takes no push at all
                level.addFreshEntity(pig);
            }
            quantumFlyer(sp, null, 0.5, -36, -20.5);
            Singularity_Iteration.LOGGER.warn("[impact] pigs placed: {}", level.getEntitiesOfClass(Pig.class,
                sp.getBoundingBox().inflate(40)).size());
        });
        // the dive: straight down at full throttle
        client(5, () -> { releaseKeys(); Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.player.setXRot(90); });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.player.setXRot(90); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        until(200, () -> FlightImpactClient.trauma() > 0.3F);
        client(1, CaptureDirector::releaseKeys);
        shot(3, "impact/1_hard_landing");
        server(1, sp -> Singularity_Iteration.LOGGER.warn("[impact] pigs after the touchdown at {}: {}", sp.position(), sp.serverLevel().getEntitiesOfClass(
            Pig.class, sp.getBoundingBox().inflate(40)).stream().map(e -> e.position().toString()).toList()));
        client(1, () -> Minecraft.getInstance().player.setXRot(55));
        shot(4, "impact/2_hard_landing_cracks");
        // the take-off burst at the feet (staged: a capture cannot double-tap the jump key)
        server(30, sp -> quantumFlyer(sp, null, 0.5, -59.6, -10.5));
        client(3, () -> { releaseKeys(); var pl = Minecraft.getInstance().player; pl.setXRot(35);
            PhaseBursts.ground(pl.position(), 1F, true);
            FlightImpactClient.takeoff(pl); });
        shot(2, "impact/3_takeoff_burst");
        // the boost out of the hover, then the hard brake
        server(30, sp -> quantumFlyer(sp, null, 0.5, -45, -40.5));
        client(30, () -> { releaseKeys(); Minecraft.getInstance().player.setXRot(4); });
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        shot(2, "impact/4_boost");
        client(18, () -> Minecraft.getInstance().setScreen(null));
        client(1, () -> Minecraft.getInstance().options.keySprint.setDown(false));
        shot(2, "impact/5_hard_brake");
        // into the wall at speed
        server(10, sp -> quantumFlyer(sp, null, 0.5, -52, -50.5));
        client(20, () -> { releaseKeys(); Minecraft.getInstance().player.setXRot(0); });
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
        until(240, () -> FlightImpactClient.trauma() > 0.5F);
        client(1, CaptureDirector::releaseKeys);
        shot(2, "impact/6_wall_hit");
        // stand back from the wall to see its cracks
        server(1, sp -> sp.teleportTo(sp.serverLevel(), -3.5, -52, 34.5, -25, 5));
        shot(3, "impact/7_wall_hit_cracks");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "impact".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneImpact();
        }
    }

    /**
     * Scene "warp" (-Dsi.capture.scene=warp), 0.1.11.72 (phase warp style phase W2): a cruise from the hover through the sound
     * barrier, from behind: the gather, the flash at the crossing, the warp a little later (streams, afterimages, ripples)
     * and the drop; then once more in first person (the gather and the warp round the camera).
     */
    private static void sceneWarp() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            quantumFlyer(sp, null, 0.5, -40, -200.5);
        });
        Supplier<Float> gather = () -> Flyers.warpGather(Minecraft.getInstance().player, 1F);
        Supplier<Float> since = () -> Flyers.warpSince(Minecraft.getInstance().player, 0F);
        for (String view : new String[]{"back", "first"}) {
            client(20, () -> { releaseKeys(); Minecraft mc = Minecraft.getInstance();
                mc.options.setCameraType(view.equals("back") ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON); mc.player.setXRot(-2); });
            client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); });
            // 0.1.11.73: each shot is timed from the gather and the crossing themselves (fixed waits landed long after the warp)
            until(400, () -> gather.get() > 0.5F || since.get() < 3F);
            client(1, () -> Minecraft.getInstance().setScreen(null));
            shot(1, "warp/" + view + "_1_gather");
            until(200, () -> since.get() < 1.2F);
            shot(1, "warp/" + view + "_2_flash");
            until(60, () -> since.get() >= 9F);
            shot(1, "warp/" + view + "_3_warp");
            until(60, () -> since.get() >= 22F);
            client(1, () -> { if (view.equals("back")) Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });   // the afterimages trail behind
            shot(1, "warp/" + view + "_4_afterimages");
            client(1, () -> { if (view.equals("back")) Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
            until(60, () -> since.get() >= 46F);
            shot(1, "warp/" + view + "_5_drop");
            // slow down below the gather again before the next pass
            client(1, CaptureDirector::releaseKeys);
            server(80, sp -> quantumFlyer(sp, null, 0.5, -40, -200.5));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "warp".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWarp();
        }
    }

    /**
     * Scene "lighttrail" (-Dsi.capture.scene=lighttrail), 0.1.11.122: the light trails of the special flight. The quantum
     * flyer speeds up past the barrier on a straight line south, then a fixed camera (an invisible armour stand, as in the
     * Armory scene) beside the line shoots it flying past: from the side, from ahead and to the side, and at night. Then the
     * flyer and two escort Wingmen fly a circle at 4 blocks per tick past a camera outside the circle. A slow pass shows the
     * faint trail below Mach 0.9.
     */
    private static void sceneLightTrail() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
        });
        DoubleSupplier speed = LocalFlight::speed;
        Runnable go = () -> { Minecraft mc = Minecraft.getInstance(); mc.setScreen(null); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(true); };
        // {side offset (x), height offset, ahead (z), name, day time}
        Object[][] passes = {{9.0, 0.5, 34.0, "1_side_day", 6000L}, {6.0, 1.5, 44.0, "2_ahead_day", 6000L}, {9.0, 0.5, 34.0, "3_side_night", 18000L}};
        for (Object[] pass : passes) {
            server(1, sp -> { sp.serverLevel().setDayTime((long) pass[4]); quantumFlyer(sp, null, 0.5, -40, -400.5); });
            client(20, () -> { releaseKeys(); Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true;
                mc.setCameraEntity(mc.player); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); mc.player.setYRot(0); mc.player.setXRot(-2); });
            client(1, go);
            until(400, () -> speed.getAsDouble() > 2.8);
            client(5, go);
            server(1, sp -> lightTrailCamera(sp, sp.getX() + (double) pass[0], sp.getY() + (double) pass[1], sp.getZ() + (double) pass[2], sp.getX(), sp.getY() + 0.8, sp.getZ() + (double) pass[2] - 3));
            client(3, CaptureDirector::attachCaptureCamera);
            until(200, () -> { Minecraft mc = Minecraft.getInstance(); return mc.getCameraEntity() != mc.player && mc.player.getZ() > mc.getCameraEntity().getZ() - 7; });
            for (int f = 0; f < 4; f++) {
                String name = "lighttrail/" + pass[3] + "_" + f;
                shot(f == 0 ? 0 : 2, name);
                client(0, () -> Singularity_Iteration.LOGGER.info("capture lighttrail {}:{}", name, LightTrails.describe()));
            }
            client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setCameraEntity(mc.player); });
            server(1, CaptureDirector::dropCaptureCameras);
        }
        // a slow pass: Mach 0.6, the trail half way up its ramp
        server(1, sp -> { sp.serverLevel().setDayTime(6000L); quantumFlyer(sp, null, 0.5, -40, -400.5); });
        client(20, () -> { releaseKeys(); Minecraft mc = Minecraft.getInstance(); mc.player.setYRot(0); mc.player.setXRot(-2); });
        client(1, go);
        until(400, () -> speed.getAsDouble() > 2.8);
        client(1, CaptureDirector::releaseKeys);
        until(200, () -> speed.getAsDouble() < 1.5);
        server(1, sp -> lightTrailCamera(sp, sp.getX() + 7, sp.getY() + 0.5, sp.getZ() + 8, sp.getX(), sp.getY() + 0.8, sp.getZ() + 6));
        client(2, CaptureDirector::attachCaptureCamera);
        shot(1, "lighttrail/4_slowing");
        client(0, () -> Singularity_Iteration.LOGGER.info("capture lighttrail {}:{}", "slow " + speed.getAsDouble(), LightTrails.describe()));
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setCameraEntity(mc.player); });
        server(1, CaptureDirector::dropCaptureCameras);
        // the Wingmen: an escort pair flies a circle with its owner (as in "wingman_escort"), past a camera outside the circle
        client(1, CaptureDirector::releaseKeys);
        BlockPos armoryAt = new BlockPos(-10, -60, -10);
        double cx = 0.5, cz = 0.5, radius = 64, height = -40;
        server(1, sp -> {
            var level = sp.serverLevel();
            for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) sp.setItemSlot(s, ItemStack.EMPTY);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            look(sp, cx + radius, height, cz, 0, 10);
            place(level, armoryAt, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(armoryAt) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                Item[][] sets = {
                    {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD},
                    {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.BOW}};
                for (int st = 0; st < sets.length; st++) {
                    for (int c = 0; c < 5; c++) inv.insertItem(mio_icif_armory.slotOf(st, ArmoryPiece.COLUMNS[c]), new ItemStack(sets[st][c]), false);
                    WingmanService.deploy(sp, armory, st,
                        WingmanMode.CLOSE);
                }
            }
        });
        for (int t = 0; t < 140; t++) server(1, sp -> sp.connection.teleport(cx + radius, height, cz, 0, 10));
        server(1, sp -> {
            var uuid = sp.getUUID();
            int[] tick = {0};
            double[] angle = {0};
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
                if (tick[0] >= 400) return;
                ServerPlayer p = e.getServer().getPlayerList().getPlayer(uuid);
                if (p == null) return;
                int t = tick[0]++;
                angle[0] += Math.min(4.0, (t + 1) * 4.0 / 60) / radius;
                double a = angle[0];
                p.connection.teleport(cx + Math.cos(a) * radius, height, cz + Math.sin(a) * radius, (float) Math.toDegrees(a), 10);
            });
        });
        // a camera placed ahead of the first Wingman and out to the side of its path, once the circle is at full speed
        server(120, sp -> {
            var squad = WingmanService.of(sp);
            if (squad.isEmpty()) return;
            var w = squad.get(0);
            Vec3 at = w.position(), v = at.subtract(w.xo, w.yo, w.zo), ahead = at.add(v.scale(7));
            Vec3 out = new Vec3(ahead.x - cx, 0, ahead.z - cz).normalize();
            lightTrailCamera(sp, ahead.x + out.x * 8, ahead.y + 1.2, ahead.z + out.z * 8, ahead.x, ahead.y + 0.6, ahead.z);
        });
        client(2, CaptureDirector::attachCaptureCamera);
        for (int f = 0; f < 6; f++) {
            String name = String.format("lighttrail/5_wingmen_%02d", f);
            shot(f == 0 ? 2 : 1, name);
            client(0, () -> Singularity_Iteration.LOGGER.info("capture lighttrail {}:{}", name, LightTrails.describe()));
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "hover" (-Dsi.capture.scene=hover), 0.1.11.126 (armour and flight overhaul E3): the electromagnetic hover. A
     * quantum flyer hovers 2.5 blocks over the ground; a fixed camera (an invisible armour stand) shoots it from the side and
     * from below-front, twice each a quarter of a beat apart (the ripples move), by day and at night, then with a graviton
     * frame (its own field rings at the soles).
     */
    private static void sceneHover() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
        });
        Object[][] passes = {{"1_day", 6000L, null}, {"2_night", 18000L, null}, {"3_graviton", 6000L, "GRAVITON"}};
        for (Object[] pass : passes) {
            server(1, sp -> {
                sp.serverLevel().setDayTime((long) pass[1]);
                quantumFlyer(sp, (String) pass[2], 0.5, -57.5, 0.5);
            });
            client(30, () -> { releaseKeys(); Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.setCameraEntity(mc.player); });
            server(1, sp -> sp.teleportTo(sp.serverLevel(), 0.5, -57.5, 0.5, 0, 8));   // the take-off of the first pass climbs
            server(10, sp -> lightTrailCamera(sp, sp.getX() + 4.2, sp.getY() + 0.4, sp.getZ() + 1.0, sp.getX(), sp.getY() + 0.2, sp.getZ()));
            client(3, CaptureDirector::attachCaptureCamera);
            for (int f = 0; f < 2; f++) shot(f == 0 ? 10 : 8, "hover/" + pass[0] + "_side_" + f);
            client(0, () -> { Minecraft mc = Minecraft.getInstance(); Singularity_Iteration.LOGGER.info("capture hover {}: weight {}, y {}", pass[0],
                QuantumWornMounts.hoverWeight(mc.player, 1F), mc.player.getY()); });
            server(1, sp -> lightTrailCamera(sp, sp.getX() + 1.5, sp.getY() - 1.2, sp.getZ() + 3.2, sp.getX(), sp.getY() - 0.6, sp.getZ()));
            client(3, CaptureDirector::attachCaptureCamera);
            for (int f = 0; f < 2; f++) shot(f == 0 ? 6 : 8, "hover/" + pass[0] + "_low_" + f);
            client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.setCameraEntity(mc.player); });
            server(1, CaptureDirector::dropCaptureCameras);
        }
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "hover".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneHover();
        }
    }

    /** 0.1.11.122: an invisible armour stand at (x, y, z) looking at (tx, ty, tz), for {@link #attachCaptureCamera}. */
    private static void lightTrailCamera(ServerPlayer sp, double x, double y, double z, double tx, double ty, double tz) {
        dropCaptureCameras(sp);
        var level = sp.serverLevel();
        var cam = new ArmorStand(level, x, y, z);
        cam.setInvisible(true);
        cam.setNoGravity(true);
        cam.addTag("si_capture_camera");
        cam.setCustomName(Component.literal("si_capture_camera"));
        cam.setCustomNameVisible(false);
        double dx = tx - x, dz = tz - z, dy = ty - cam.getEyeY();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        cam.moveTo(x, y, z, yaw, pitch);
        cam.setYHeadRot(yaw);
        level.addFreshEntity(cam);
    }

    private static void attachCaptureCamera() {
        Minecraft mc = Minecraft.getInstance();
        for (var e : mc.level.entitiesForRendering())
            if (e.getCustomName() != null && e.getCustomName().getString().equals("si_capture_camera")) mc.setCameraEntity(e);
    }

    private static void dropCaptureCameras(ServerPlayer sp) {
        sp.serverLevel().getEntities((Entity) null, sp.getBoundingBox().inflate(200),
            e -> e.getTags().contains("si_capture_camera")).forEach(Entity::discard);
    }

    static {
        if (OUT != null && "lighttrail".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneLightTrail();
        }
    }

    /**
     * Scene "texture_sweep", 0.1.11.409: draws everything of the mod once so that {@link TextureSweep} can list the missing
     * textures: every block in a grid (block entity renderers), armour stands with each armour piece, the player in each set
     * (third person, so the suit layers draw), one of each entity, every item on a wall, then the screen of every machine.
     */
    private static void sceneTextureSweep() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        final int cols = 32;
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            int i = 0;
            for (var b : BuiltInRegistries.BLOCK) {
                if (!BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("mio_icif")) continue;
                BlockPos at = new BlockPos((i % cols) * 2, -60, 6 + (i / cols) * 2);
                i++;
                try { level.setBlock(at, b.defaultBlockState(), 2); } catch (RuntimeException e) { LOGGER_SWEEP.warn("[texsweep] cannot place {}", b, e); }
            }
            int a = 0;
            for (var item : BuiltInRegistries.ITEM) {
                if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("mio_icif") || !(item instanceof ArmorItem armor)) continue;
                var stand = new ArmorStand(level, (a % cols) * 2 + 0.5, -60, -4.5 - (a / cols) * 2);
                stand.setItemSlot(armor.getEquipmentSlot(), new ItemStack(item));
                level.addFreshEntity(stand);
                a++;
            }
            int e = 0;
            for (var type : BuiltInRegistries.ENTITY_TYPE) {
                if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("mio_icif")) continue;
                try {
                    Entity ent = type.create(level);
                    if (ent == null) continue;
                    ent.moveTo(-40.5 - (e % 4) * 4, -60, 10.5 + (e / 4) * 4, 0, 0);
                    ent.setNoGravity(true);
                    if (ent instanceof Mob mob) mob.setNoAi(true);
                    level.addFreshEntity(ent);
                    e++;
                } catch (RuntimeException ex) {
                    LOGGER_SWEEP.warn("[texsweep] cannot make {}", type, ex);
                }
            }
            LOGGER_SWEEP.info("[texsweep] placed {} blocks, {} armour stands, {} entities", i, a, e);
            sp.getAbilities().mayfly = true;
            sp.onUpdateAbilities();
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        // the block grid from above, in rows (block entity renderers draw within 64 blocks and in view)
        for (int z = 0; z < 70; z += 14)
            for (int x = 8; x < cols * 2; x += 24) {
                final int fx = x, fz = z;
                server(1, sp -> look(sp, fx, -44, fz, 0, 70));
                shot(25, "texture_sweep/blocks_" + fx + "_" + fz);
            }
        server(1, sp -> look(sp, 30, -55, -16, 0, 30));
        shot(30, "texture_sweep/armour_stands");
        server(1, sp -> look(sp, -46, -55, -2, 0, 35));
        shot(30, "texture_sweep/entities");
        // the player in each set: the n-th helmet, chestplate, leggings and boots of the mod together, seen from the front
        server(1, sp -> look(sp, 0.5, -20, -60.5, 0, 0));
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        for (int n = 0; n < 40; n++) {
            final int k = n;
            server(1, sp -> {
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    int seen = 0;
                    ItemStack wear = ItemStack.EMPTY;
                    for (var item : BuiltInRegistries.ITEM)
                        if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("mio_icif") && item instanceof ArmorItem armor
                            && armor.getEquipmentSlot() == slot && seen++ == k) { wear = new ItemStack(item); break; }
                    sp.setItemSlot(slot, wear);
                }
            });
            client(6, () -> { });
        }
        shot(1, "texture_sweep/last_set");
        client(1, () -> { Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); Minecraft.getInstance().options.hideGui = false; });
        client(1, () -> Minecraft.getInstance().setScreen(new TextureSweep.ItemWall()));
        until(200, () -> Minecraft.getInstance().screen instanceof TextureSweep.ItemWall w && w.done());
        shot(2, "texture_sweep/items");
        client(1, () -> Minecraft.getInstance().setScreen(null));
        // then the screen of every machine (the report is written before the game stops); the steps queued after this
        // scene (the default capture, which stops the game) are dropped first
        client(1, () -> {
            STEPS.subList(index, STEPS.size()).clear();
            galleryShots(allMenuBlocks());
        });
    }

    private static final Logger LOGGER_SWEEP = LoggerFactory.getLogger("mio_icif/texture-sweep");

    static {
        if (OUT != null && "texture_sweep".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneTextureSweep();
        }
    }

    static {
        if (OUT != null && "loop_sounds".equals(System.getProperty("si.capture.scene"))) LoopSoundScene.run();
    }

    static {
        if (OUT != null && "fx_lifetime".equals(System.getProperty("si.capture.scene"))) FxScene.run();
    }

    /** Scene "resin" (-Dsi.capture.scene=resin), 0.1.11.26: the resin collector in its four facings, close, and as an item. */
    private static void sceneResin() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            sp.setGameMode(GameType.SURVIVAL);
            Direction[] faces = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
            for (int i = 0; i < 4; i++) place(level, new BlockPos(i * 2 - 3, -60, 4), "producer/block_resin_collector", faces[i]);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.0, -58.4, 1.6, 0, 30);
            sp.getInventory().clearContent();
            sp.getInventory().setItem(0, item("producer/block_resin_collector"));
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(80, "resin/1_facings");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), -2.4, -59.2, 2.7, 0, 25));
        shot(30, "resin/2_close");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), -0.6, -59.0, 6.4, 180, 30));
        shot(30, "resin/3_back");
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        client(10, () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(20, "resin/4_item");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "resin".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneResin();
        }
    }

    /**
     * Scene "suits" (-Dsi.capture.scene=suits), 0.1.11.27: the nano and quantum suits on armour stands: plain, with a
     * palette (crimson, cobalt), and with frame cores (solar arrays, graviton, propulsion); front, back, three-quarter and
     * night; then the player in the quantum suit, third person and first person (the hand).
     */
    private static void sceneSuits() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        // suit, palette (primary, accent; -1 none), head core, chest core
        Object[][] stands = {
            {"nano", -1, -1, null, null}, {"quantum", -1, -1, null, null},
            {"nano", 0xC8323C, 0xFFD24A, null, null}, {"quantum", 0x2F5FD0, 0xE8F4FF, null, null},
            {"nano", -1, -1, "solar_array_2", null}, {"quantum", -1, -1, "solar_array_3", "graviton"},
            {"quantum", 0x3A3F46, 0x37E35A, "solar_array_1", "propulsion"}};
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            for (int i = 0; i < stands.length; i++) {
                Object[] d = stands[i];
                double x = i * 1.6 - 4.8, z = 5.5;
                var stand = new ArmorStand(level, x, -60, z);
                stand.moveTo(x, -60, z, 180, 0);
                stand.setYHeadRot(180); stand.setYBodyRot(180);
                for (int k = 0; k < 4; k++) {
                    ItemStack st = item("armor/item_armor_" + d[0] + "_" + pieces[k]);
                    if ((int) d[1] >= 0) st.set(mio_icif_data_components.SUIT_PALETTE.get(),
                        new SuitPalette((int) d[1], (int) d[2]));
                    if (k == 0 && d[3] != null) st.set(mio_icif_data_components.SUIT_CORE.get(), (String) d[3]);
                    if (k == 1 && d[4] != null) st.set(mio_icif_data_components.SUIT_CORE.get(), (String) d[4]);
                    if (st.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(st, Long.MAX_VALUE / 4);
                    stand.setItemSlot(slots[k], st);
                }
                try { var m = ArmorStand.class.getDeclaredMethod("setShowArms", boolean.class); m.setAccessible(true); m.invoke(stand, true); } catch (ReflectiveOperationException ignored) { }
                level.addFreshEntity(stand);
            }
            look(sp, 0.0, -59.0, 1.0, 0, 8);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        shot(80, "suits/1_front_day");
        server(1, sp -> look(sp, -3.2, -59.2, 3.2, -20, 5));
        shot(30, "suits/2_close_plain");
        server(1, sp -> look(sp, 3.2, -59.2, 3.2, 20, 5));
        shot(30, "suits/3_close_cores");
        server(1, sp -> look(sp, 0.0, -59.0, 10.0, 180, 8));
        shot(30, "suits/4_back_day");
        server(1, sp -> look(sp, -6.5, -58.8, 2.0, -45, 12));
        shot(30, "suits/5_three_quarter");
        server(1, sp -> { sp.serverLevel().setDayTime(18000); look(sp, 0.0, -59.0, 1.0, 0, 8); });
        shot(40, "suits/6_front_night");
        server(1, sp -> {
            sp.serverLevel().setDayTime(6000);
            for (int k = 0; k < 4; k++) {
                ItemStack st = item("armor/item_armor_quantum_" + pieces[k]);
                if (st.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(st, Long.MAX_VALUE / 4);
                sp.setItemSlot(slots[k], st);
            }
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.teleportTo(sp.serverLevel(), 0.5, -60, -3.0, 180, 10);
            sp.setYBodyRot(180); sp.setYHeadRot(180);
        });
        client(5, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shot(40, "suits/7_player_front");
        client(1, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
        shot(30, "suits/8_player_back");
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; });
        shot(30, "suits/9_first_person_hand");
        server(1, sp -> sp.serverLevel().setDayTime(18000));
        client(1, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(40, "suits/10_player_night");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "suits".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSuits();
        }
    }

    /**
     * Scene "guns" (-Dsi.capture.scene=guns), 0.1.11.28: the mining laser and the CF sprayer (OBJ models): first person idle
     * and firing, third person front and side, on the ground, in item frames, and in the inventory.
     */
    private static void sceneGuns() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            ItemStack laser = item("item_tool_laser_miner");
            if (laser.getItem() instanceof IBatteryItem b) b.setEnergy(laser, b.getMaxEnergy(laser));
            sp.getInventory().clearContent();
            sp.setItemInHand(InteractionHand.MAIN_HAND, laser);
            sp.getInventory().setItem(1, item("build/item_cf_sprayer"));
            sp.getAbilities().flying = false;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -60, 0.5, 180, 0);
            // on the ground and in item frames, a few blocks ahead (north)
            for (int i = 0; i < 2; i++) {
                var drop = new ItemEntity(level, -0.5 + i * 2, -60, -3.5, item(i == 0 ? "item_tool_laser_miner" : "build/item_cf_sprayer"));
                drop.setNoPickUpDelay(); drop.setPickUpDelay(32767); drop.setNeverPickUp(); drop.setUnlimitedLifetime();
                drop.setDeltaMovement(0, 0, 0);
                level.addFreshEntity(drop);
                level.setBlock(new BlockPos(-1 + i * 2, -59, -6), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                var frame = new ItemFrame(level, new BlockPos(-1 + i * 2, -59, -5), Direction.SOUTH);
                frame.setItem(item(i == 0 ? "item_tool_laser_miner" : "build/item_cf_sprayer"), false);
                level.addFreshEntity(frame);
            }
        });
        client(5, () -> { Minecraft.getInstance().options.hideGui = false; Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        shot(40, "guns/1_laser_fp_idle");
        server(1, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
        shot(2, "guns/2_laser_fp_fire");
        client(20, () -> { Minecraft.getInstance().options.hideGui = true; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT); });
        shot(40, "guns/3_laser_tp_lowready");
        server(1, sp -> sp.getMainHandItem().use(sp.serverLevel(), sp, InteractionHand.MAIN_HAND));
        shot(3, "guns/4_laser_tp_aim");
        server(30, sp -> { sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 90, 0); sp.setYBodyRot(90); sp.setYHeadRot(90); });
        shot(20, "guns/5_laser_tp_side");
        server(1, sp -> {
            sp.setItemInHand(InteractionHand.MAIN_HAND, item("build/item_cf_sprayer"));
            sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 180, 0); sp.setYBodyRot(180); sp.setYHeadRot(180);
        });
        shot(20, "guns/6_sprayer_tp_front");
        server(1, sp -> { sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 90, 0); sp.setYBodyRot(90); sp.setYHeadRot(90); });
        shot(20, "guns/7_sprayer_tp_side");
        client(1, () -> { Minecraft.getInstance().options.hideGui = false; Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
        server(1, sp -> { sp.teleportTo(sp.serverLevel(), 0.5, -60, 0.5, 180, 0); });
        shot(20, "guns/8_sprayer_fp");
        server(1, sp -> { sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); sp.teleportTo(sp.serverLevel(), 0.0, -59.0, -1.0, 180, 25); });
        client(1, () -> Minecraft.getInstance().options.hideGui = true);
        shot(30, "guns/9_ground_and_frames");
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        client(10, () -> Minecraft.getInstance().setScreen(new InventoryScreen(Minecraft.getInstance().player)));
        shot(20, "guns/10_inventory");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "guns".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneGuns();
        }
    }

    static {
        if (OUT != null && "fusion_coils".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneFusionCoils();
        }
    }

    static {
        if (OUT != null && "fusion_ctm".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneFusionCtm();
        }
    }

    static {
        if (OUT != null && "slot_silhouettes".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSlotSilhouettes();
        }
    }

    static {
        if (OUT != null && "tesu_preview".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneTesuPreview();
        }
    }

    static {
        if (OUT != null && "solar_models".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSolarModels();
        }
    }

    static {
        if (OUT != null && "viewport_ctm".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneViewportCtm();
        }
    }

    static {
        if (OUT != null && "fusion_fx".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneFusionFx();
        }
    }

    static {
        if (OUT != null && "fusion_meltdown".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneFusionMeltdown();
        }
    }

    static {
        if (OUT != null && "fusion".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneFusion();
        }
    }

    static {
        if (OUT != null && "reactor".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneReactor();
        }
    }

    static {
        if (OUT != null && "reactor_card".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneReactorCard();
        }
    }

    /**
     * Scene "rtg" (-Dsi.capture.scene=rtg), 0.1.11.20: the RTG with ice beside it, the RT heat generator, and a complete
     * geomagnetic generator on a stone column above sea level, the clock set some hours into a storm of this world.
     */
    private static void sceneRtg() {
        BlockPos rtg = new BlockPos(2, -60, 4), heat = new BlockPos(-2, -60, 4), geo = new BlockPos(0, 70, 8);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            var pellet = new ItemStack(mio_icif_resources.RTG_PELLET.get());
            level.setBlock(rtg, block("generator/block_rt_generator").defaultBlockState(), 3);
            level.setBlock(rtg.east(), Blocks.ICE.defaultBlockState(), 3);
            if (level.getBlockEntity(rtg) instanceof mio_icif_rt_generator r)
                for (int i = 0; i < 6; i++) r.getItemHandler().insertItem(i, pellet.copy(), false);
            level.setBlock(heat, block("hugenerator/block_rt_heat_generator").defaultBlockState(), 3);
            if (level.getBlockEntity(heat) instanceof mio_icif_rt_heat_generator r)
                for (int i = 0; i < 4; i++) r.getItemHandler().insertItem(i, pellet.copy(), false);
            for (int y = 50; y < 70; y++) level.setBlock(new BlockPos(0, y, 8), Blocks.STONE.defaultBlockState(), 3);
            for (BlockPos p : new BlockPos[]{geo.offset(1, -1, 0), geo.offset(-1, -1, 0), geo.offset(0, -1, 1), geo.offset(0, -1, -1)})
                level.setBlock(p, block("generator/block_geomagnetic_pedestal").defaultBlockState(), 3);
            level.setBlock(geo, block("generator/block_geomagnetic_generator").defaultBlockState(), 3);
            level.setBlock(geo.above(), block("generator/block_geomagnetic_antenna").defaultBlockState(), 3);
            level.setBlock(geo.above(2), block("generator/block_geomagnetic_antenna").defaultBlockState(), 3);
            long seed = level.getSeed();
            long time = 6000;
            for (long d = 3; d < 400; d++) {
                var storm = GeomagPhysics.storm(seed, d);
                if (storm != null) { time = storm.start() + 1500; break; }
            }
            level.setDayTime(time);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -58, 0.5, 0, 30);
        });
        server(80, sp -> {
            for (BlockPos p : new BlockPos[]{rtg, geo})
                if (sp.serverLevel().getBlockEntity(p) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
        });
        server(1, sp -> openAt(sp, rtg));
        server(30, sp -> {});
        shot(1, "rtg/1_rtg_ice");
        server(1, sp -> openAt(sp, heat));
        server(30, sp -> {});
        shot(1, "rtg/2_rt_heat");
        server(1, sp -> sp.teleportTo(sp.serverLevel(), 0.5, 71, 4.5, 0, 20));
        server(10, sp -> openAt(sp, geo));
        server(40, sp -> {});
        shot(1, "rtg/3_magnetogram");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "rtg".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneRtg();
        }
    }

    /**
     * Scene "geo" (-Dsi.capture.scene=geo), 0.1.11.19: the recorder screens. A geothermal generator in a pocket of lava
     * (two lava blocks on faces, two further off, one flowing) with lava in its tank; an incinerator fed coal with now and
     * then a cobblestone (the chart shows the warm-up and the quenches); an experience generator fed orbs.
     */
    private static void sceneGeo() {
        BlockPos geo = new BlockPos(0, -60, 4), inc = new BlockPos(3, -60, 4), xp = new BlockPos(-3, -60, 4);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(geo, block("generator/block_geo_generator").defaultBlockState(), 3);
            for (BlockPos l : new BlockPos[]{geo.below(), geo.south(), geo.offset(1, -1, 1), geo.offset(-1, -1, 1)})
                level.setBlock(l, Blocks.LAVA.defaultBlockState(), 3);
            for (BlockPos stone : new BlockPos[]{geo.offset(0, -2, 0), geo.offset(1, -2, 1), geo.offset(-1, -2, 1), geo.offset(0, -2, 1), geo.offset(0, -1, 2),
                    geo.offset(1, -1, 2), geo.offset(-1, -1, 2), geo.offset(2, -1, 1), geo.offset(-2, -1, 1), geo.offset(0, 0, 2), geo.offset(1, 0, 1), geo.offset(-1, 0, 1)})
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            if (level.getBlockEntity(geo) instanceof mio_icif_geo_generator g)
                g.getLavaHandler().fill(new FluidStack(Fluids.LAVA, 6000),
                    IFluidHandler.FluidAction.EXECUTE);
            level.setBlock(inc, block("generator/block_drop_generator").defaultBlockState(), 3);
            level.setBlock(xp, block("generator/block_experience_generator").defaultBlockState(), 3);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -58, 0.5, 0, 30);
        });
        for (int i = 0; i < 600; i++) {
            final int step = i;
            server(1, sp -> {
                var level = sp.serverLevel();
                if (level.getBlockEntity(inc) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
                if (level.getBlockEntity(xp) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
                if (level.getBlockEntity(geo) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
                if (step % 20 == 0) {
                    var item = step % 100 == 40 || step % 100 == 60 ? Items.COBBLESTONE : Items.COAL;
                    level.addFreshEntity(new ItemEntity(level, inc.getX() + 0.5, inc.getY() + 0.5, inc.getZ() + 0.5,
                        new ItemStack(item)));
                }
                if (step % 40 == 0)
                    level.addFreshEntity(new ExperienceOrb(level, xp.getX() + 0.5, xp.getY() + 0.5, xp.getZ() + 0.5, 7));
            });
        }
        server(1, sp -> openAt(sp, geo));
        server(20, sp -> {});
        shot(1, "geo/1_geothermal");
        server(1, sp -> openAt(sp, inc));
        server(20, sp -> {});
        shot(1, "geo/2_incinerator");
        server(1, sp -> openAt(sp, xp));
        server(20, sp -> {});
        shot(1, "geo/3_experience");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "geo".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneGeo();
        }
    }

    /**
     * Scene "water" (-Dsi.capture.scene=water), 0.1.11.18: the water kinetic generator's rotor cross-section with a
     * waterfall pouring through its disc (three stones in it), and the water generator under a second waterfall.
     */
    private static void sceneWater() {
        BlockPos rotor = new BlockPos(0, -57, 6), gen = new BlockPos(6, -60, 6);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(rotor, facing(block("kugenerator/block_water_kinetic_generator").defaultBlockState(), Direction.NORTH), 3);
            if (level.getBlockEntity(rotor) instanceof mio_icif_Water_Kinetic_Generator w)
                w.setRotorStack(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "rotors/item_iron_rotor"))));
            // a waterfall over the disc (z = 5, x -3..3, y -60..-54): sources above it, stones in three cells
            for (int x = -3; x <= 3; x++) level.setBlock(new BlockPos(x, -53, 5), Blocks.WATER.defaultBlockState(), 3);
            for (int x = -3; x <= 3; x++) level.setBlock(new BlockPos(x, -52, 5), Blocks.STONE.defaultBlockState(), 3);
            for (BlockPos stone : new BlockPos[]{new BlockPos(2, -56, 5), new BlockPos(3, -56, 5), new BlockPos(2, -57, 5)})
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(gen, facing(block("generator/block_water_generator").defaultBlockState(), Direction.NORTH), 3);
            level.setBlock(gen.north().above(3), Blocks.WATER.defaultBlockState(), 3);
            if (level.getBlockEntity(gen) instanceof mio_icif_water_generator g)
                g.getItemHandler().insertItem(0, new ItemStack(Items.WATER_BUCKET), false);
            sp.getAbilities().mayfly = true;
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 2.5, -55, 1.5, 0, 20);   // flying above the spreading water (it pushed the player out of reach)
        });
        server(100, sp -> {});
        server(1, sp -> openAt(sp, rotor));
        server(50, sp -> {});
        shot(1, "water/1_rotor_waterfall");
        server(1, sp -> openAt(sp, gen));
        server(50, sp -> {});
        shot(1, "water/2_water_generator");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "water".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWater();
        }
    }

    /**
     * Scene "stirling" (-Dsi.capture.scene=stirling), 0.1.11.17: the Stirling and shaft mimic screens. A Stirling generator
     * in air, an advanced Stirling generator with water beside it, a Stirling kinetic generator driving a kinetic generator,
     * and a turbo kinetic generator with nothing in front.
     */
    private static void sceneStirling() {
        BlockPos basic = new BlockPos(0, -60, 3), advanced = new BlockPos(2, -60, 3), water = new BlockPos(2, -61, 3);   // a pit under it: no spreading
        BlockPos kinetic = new BlockPos(-3, -60, 3), kgen = new BlockPos(-3, -60, 2), turbo = new BlockPos(-6, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(basic, block("generator/block_stirling_generator").defaultBlockState(), 3);
            level.setBlock(advanced, block("generator/block_advanced_stirling_generator").defaultBlockState(), 3);
            level.setBlock(water, Blocks.WATER.defaultBlockState(), 3);
            level.setBlock(kinetic, facing(block("kugenerator/block_stirling_kinetic_generator").defaultBlockState(), Direction.NORTH), 3);
            level.setBlock(kgen, facing(block("generator/block_kinetic_generator").defaultBlockState(), Direction.SOUTH), 3);
            level.setBlock(turbo, facing(block("generator/block_turbo_kinetic_generator").defaultBlockState(), Direction.NORTH), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
        });
        stirlingRun(basic, advanced, kinetic, kgen, 400);
        server(1, sp -> openAt(sp, basic));
        stirlingRun(basic, advanced, kinetic, kgen, 30);
        shot(1, "stirling/1_stirling_air");
        server(1, sp -> openAt(sp, advanced));
        stirlingRun(basic, advanced, kinetic, kgen, 30);
        shot(1, "stirling/2_advanced_water");
        server(1, sp -> openAt(sp, kinetic));
        stirlingRun(basic, advanced, kinetic, kgen, 30);
        shot(1, "stirling/3_kinetic");
        server(1, sp -> openAt(sp, kgen));
        stirlingRun(basic, advanced, kinetic, kgen, 30);
        shot(1, "stirling/4_kinetic_generator");
        server(1, sp -> openAt(sp, turbo));
        stirlingRun(basic, advanced, kinetic, kgen, 30);
        shot(1, "stirling/5_turbo_no_source");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Heat into the three engines, their storages drained, the kinetic engine's water topped up and hot water taken. */
    private static void stirlingRun(BlockPos basic, BlockPos advanced, BlockPos kinetic, BlockPos kgen, int ticks) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                var level = sp.serverLevel();
                if (level.getBlockEntity(basic) instanceof mio_icif_stirling_generator s) {
                    s.getHeatStorageCapability(null).receiveHeat(200, false);
                    s.getEnergyStorage().setEnergy(0);
                }
                if (level.getBlockEntity(advanced) instanceof mio_icif_advanced_stirling_generator a) {
                    var heat = a.getHeatStorageCapability(Direction.UP);
                    if (heat != null) heat.receiveHeat(150, false);
                    a.getEnergyStorage().setEnergy(0);
                }
                if (level.getBlockEntity(kinetic) instanceof mio_icif_Stirling_Kinetic_Generator k) {
                    var heat = k.getHeatStorageCapability(Direction.SOUTH);
                    if (heat != null) heat.receiveHeat(400, false);
                    k.getWaterTank().fill(new FluidStack(Fluids.WATER, 2000),
                        IFluidHandler.FluidAction.EXECUTE);
                    k.getHotWaterTank().drain(2000, IFluidHandler.FluidAction.EXECUTE);
                }
                if (level.getBlockEntity(kgen) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
            });
        }
    }

    static {
        if (OUT != null && "stirling".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneStirling();
        }
    }

    /**
     * Scene "steam" (-Dsi.capture.scene=steam), 0.1.11.16: the plant mimic screens of the steam chain. A boiler above the
     * critical point feeds a steam turbine with a condenser beside it; a steam kinetic generator with a rotor drives a
     * kinetic generator, its exhaust into a second condenser; a repressurizer with superheated steam in it.
     */
    private static void sceneSteam() {
        BlockPos boiler = new BlockPos(0, -60, 3), turbine = new BlockPos(1, -60, 3), condenser = new BlockPos(2, -60, 3);
        BlockPos kinetic = new BlockPos(-3, -60, 3), kgen = new BlockPos(-3, -60, 2), condenser2 = new BlockPos(-4, -60, 3);
        BlockPos repress = new BlockPos(-6, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(boiler, block("producer/block_steam_generator").defaultBlockState(), 3);
            level.setBlock(turbine, block("generator/block_steam_turbine").defaultBlockState(), 3);
            level.setBlock(condenser, block("producer/block_condenser").defaultBlockState(), 3);
            level.setBlock(kinetic, facing(block("producer/block_steam_kinetic_generator").defaultBlockState(), Direction.NORTH), 3);
            level.setBlock(kgen, facing(block("generator/block_kinetic_generator").defaultBlockState(), Direction.SOUTH), 3);
            level.setBlock(condenser2, block("producer/block_condenser").defaultBlockState(), 3);
            level.setBlock(repress, block("producer/block_steam_repressurizer").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
            var be = level.getBlockEntity(boiler);
            if (be != null) {
                var tag = be.saveWithoutMetadata(level.registryAccess());
                tag.putInt("pressure", 221);
                tag.putInt("inputMB", 1);
                tag.putFloat("systemHeat", 100F + 221F / 220F * 100F * 2.74F);
                be.loadWithComponents(tag, level.registryAccess());
            }
            if (be instanceof mio_icif_steam_generator b)
                b.getWaterTank().fill(new FluidStack(
                    mio_icif_fluids.DISTILLEDWATER.get(), 8000),
                    IFluidHandler.FluidAction.EXECUTE);
            if (level.getBlockEntity(kinetic) instanceof mio_icif_steam_kinetic_generator k)
                k.getItemHandler().setStackInSlot(2, new ItemStack(
                    BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "normal/item_steam_turbin"))));
            if (level.getBlockEntity(condenser2) instanceof mio_icif_condenser c)
                for (int slot = 0; slot < 4; slot++) c.getItemHandler().insertItem(slot, new ItemStack(
                    BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "reactor/item_reactor_vent"))), false);
            if (level.getBlockEntity(repress) instanceof mio_icif_steam_repressurizer r)
                r.getInputTank().fill(new FluidStack(
                    mio_icif_fluids.SUPERHEATEDSTEAM.get(), 6000),
                    IFluidHandler.FluidAction.EXECUTE);
        });
        steamRun(boiler, turbine, kinetic, kgen, condenser2, 80);
        server(1, sp -> openAt(sp, boiler));
        steamRun(boiler, turbine, kinetic, kgen, condenser2, 40);
        shot(1, "steam/1_boiler");
        server(1, sp -> openAt(sp, turbine));
        steamRun(boiler, turbine, kinetic, kgen, condenser2, 30);
        shot(1, "steam/2_turbine_condensing");
        server(1, sp -> openAt(sp, condenser));
        steamRun(boiler, turbine, kinetic, kgen, condenser2, 30);
        shot(1, "steam/3_condenser");
        server(1, sp -> openAt(sp, kinetic));
        steamRun(boiler, turbine, kinetic, kgen, condenser2, 30);
        shot(1, "steam/4_kinetic");
        server(1, sp -> openAt(sp, repress));
        steamRun(boiler, turbine, kinetic, kgen, condenser2, 30);
        shot(1, "steam/5_repressurizer");
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static BlockState facing(BlockState state, Direction d) {
        if (state.hasProperty(BlockStateProperties.FACING))
            return state.setValue(BlockStateProperties.FACING, d);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        return state;
    }

    /** Heat into the boiler, the turbine's and the kinetic generator's storage drained, the kinetic turbine kept in steam. */
    private static void steamRun(BlockPos boiler, BlockPos turbine, BlockPos kinetic, BlockPos kgen, BlockPos condenser2, int ticks) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                var level = sp.serverLevel();
                if (level.getBlockEntity(boiler) instanceof mio_icif_steam_generator b) {
                    var heat = b.getHeatStorageCapability(null);
                    if (heat != null) heat.receiveHeat(b.getSystemHeat() < 376 ? 1200 : 300, false);
                }
                if (level.getBlockEntity(turbine) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
                if (level.getBlockEntity(kgen) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(0);
                if (level.getBlockEntity(condenser2) instanceof AbstractEnergyBlockEntity e) e.getEnergyStorageInternal().setStored(e.getEnergyStorageInternal().getCapacity());
                if (level.getBlockEntity(kinetic) instanceof mio_icif_steam_kinetic_generator k
                        && k.getSteamTank().getFluidAmount() < 8000)
                    k.getSteamTank().fill(new FluidStack(
                        mio_icif_fluids.STEAM.get(), 4000),
                        IFluidHandler.FluidAction.EXECUTE);
            });
        }
    }

    static {
        if (OUT != null && "steam".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSteam();
        }
    }

    /**
     * Scene "engine" (-Dsi.capture.scene=engine), 0.1.11.15: the engine room monitor of a diesel generator. A cold start
     * under a varying load, the engine warm at load, then a storage filled to the top (stopped).
     */
    private static void sceneEngine() {
        BlockPos at = new BlockPos(0, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(at, block("generator/block_diesel_generator").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
            if (level.getBlockEntity(at) instanceof mio_icif_diesel_generator d)
                d.getFuelTank().fill(new FluidStack(
                    mio_icif_fluids.DIESELOIL.get(), 180_000),
                    IFluidHandler.FluidAction.EXECUTE);
        });
        server(5, sp -> openAt(sp, at));
        engineLoad(at, 140);
        shot(1, "engine/1_cold_start");
        engineLoad(at, 900);
        shot(1, "engine/2_warm_running");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_diesel_generator d)
                d.getEnergyStorageInternal().setStored(d.getEnergyStorageInternal().getCapacity());
        });
        server(60, sp -> {});
        shot(1, "engine/3_stopped_full");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** A grid taking a varying load (30..110 EU/t) from the generator for {@code ticks} ticks, the storage held near half. */
    private static void engineLoad(BlockPos at, int ticks) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                if (!(sp.serverLevel().getBlockEntity(at) instanceof mio_icif_diesel_generator d)) return;
                var store = d.getEnergyStorageInternal();
                long t = sp.serverLevel().getGameTime();
                long take = Math.round(70 + 40 * Math.sin(t / 90.0));
                store.setStored(Math.max(0, Math.min(store.getAmount(), 500_000) - take));
            });
        }
    }

    static {
        if (OUT != null && "engine".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneEngine();
        }
    }

    /**
     * Scene "solar" (-Dsi.capture.scene=solar), 0.1.11.14: the solar panel screen. A hybrid panel is driven through the
     * morning against the world clock (a shower around 09:00), then shot at noon, under a roof, and at night on its core.
     */
    private static void sceneSolar() {
        BlockPos at = new BlockPos(0, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
            level.setBlock(at, block("generator/block_hybrid_solar_panel").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
            solarDrive(level, at, 0, 6200);
        });
        server(5, sp -> openAt(sp, at));
        server(30, sp -> {});
        shot(1, "solar/1_noon");
        server(1, sp -> sp.serverLevel().setBlock(at.above(3), Blocks.STONE.defaultBlockState(), 3));
        server(30, sp -> {});
        shot(1, "solar/2_covered");
        server(1, sp -> sp.serverLevel().removeBlock(at.above(3), false));
        server(20, sp -> solarDrive(sp.serverLevel(), at, 6200, 15000));   // after the sky light under the old roof is back
        server(30, sp -> {});
        shot(1, "solar/3_night_core");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /** Runs the panel's tick against the world clock from {@code from} to {@code to} (a shower 2500..3800), leaving the clock at {@code to}. */
    private static void solarDrive(ServerLevel level, BlockPos at, long from, long to) {
        if (!(level.getBlockEntity(at) instanceof SolarPanelBlockEntity panel)) return;
        try {
            var refresh = SolarPanelBlockEntity.class.getDeclaredField("refreshIn");
            refresh.setAccessible(true);
            for (long t = from; t <= to; t += 10) {
                level.setDayTime(t);
                boolean shower = t >= 2500 && t < 3800;
                level.setRainLevel(shower ? 1 : 0);
                level.setThunderLevel(0);
                refresh.setInt(panel, 0);
                SolarPanelBlockEntity.tick(level, at, level.getBlockState(at), panel);
                panel.getEnergyStorageInternal().setStored(Math.max(0, panel.getEnergyStorageInternal().getAmount() - 600));
            }
            level.setRainLevel(0);
            level.setDayTime(to);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static {
        if (OUT != null && "solar".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSolar();
        }
    }

    /**
     * Scene "thermal" (-Dsi.capture.scene=thermal), 0.1.11.10: the generator's chart recorder. Most of a game day of record
     * is written first (the furnace is driven against earlier times with a load that rises and falls, and a refuel gap),
     * then the screen at full output, banked (storage full), and in a cold start.
     */
    private static void sceneThermal() {
        BlockPos at = new BlockPos(0, -60, 3);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.setBlock(at, block("generator/block_thermal_generator").defaultBlockState(), 3);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 20);
            if (!(level.getBlockEntity(at) instanceof mio_icif_Thermal_Generator g)) return;
            var fuel = g.getItemHandler();
            try {
                var tick = g.getClass().getDeclaredMethod("tickFurnace", Level.class, BlockPos.class);
                var record = g.getClass().getDeclaredMethod("record", long.class);
                tick.setAccessible(true);
                record.setAccessible(true);
                long now = level.getGameTime(), span = 20000;
                var store = g.getEnergyStorageInternal();
                for (long k = 0; k < span; k++) {
                    long t = now - span + k;
                    // six lumps, a cold gap until a refuel, then a long run
                    if (k == 0 || k == 6000 || k == 18000)
                        ((IItemHandlerModifiable) fuel).setStackInSlot(0, new ItemStack(Items.COAL, k == 0 ? 6 : k == 6000 ? 30 : 64));
                    tick.invoke(g, level, at);
                    // the grid's draw: a day curve, light in the small hours (the storage fills and the fire is banked)
                    double load = 7 + 5 * Math.sin(k / 3200.0) + 1.5 * Math.sin(k / 410.0);
                    store.setStored(Math.max(0, store.getAmount() - Math.round(Math.max(0, load))));
                    record.invoke(g, t);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            store(g, 1200);
        });
        server(5, sp -> openAt(sp, at));
        thermalDrain(at, 60, 12);
        shot(1, "thermal/1_full_output");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_Thermal_Generator g)
                store(g, g.getEnergyStorageInternal().getCapacity());
        });
        server(160, sp -> {});
        shot(1, "thermal/2_banked");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_Thermal_Generator g) {
                ((IItemHandlerModifiable) g.getItemHandler()).setStackInSlot(0, ItemStack.EMPTY);
                try {
                    for (String f : new String[]{"heat", "burnLeft"}) {
                        var field = g.getClass().getDeclaredField(f);
                        field.setAccessible(true);
                        field.setDouble(g, 0);
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                store(g, 0);
                ((IItemHandlerModifiable) g.getItemHandler()).setStackInSlot(0, new ItemStack(Items.CHARCOAL, 23));
            }
        });
        thermalDrain(at, 70, 12);
        shot(1, "thermal/3_cold_start");
        client(10, () -> Minecraft.getInstance().stop());
    }

    private static void store(mio_icif_Thermal_Generator g, long eu) {
        g.getEnergyStorageInternal().setStored(eu);
    }

    /** A load of {@code perTick} EU taken from the generator each tick for {@code ticks} ticks. */
    private static void thermalDrain(BlockPos at, int ticks, int perTick) {
        for (int i = 0; i < ticks; i++) {
            server(1, sp -> {
                if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_Thermal_Generator g)
                    store(g, Math.max(0, g.getEnergyStorageInternal().getAmount() - perTick));
            });
        }
    }

    static {
        if (OUT != null && "thermal".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneThermal();
        }
    }

    /**
     * Scene "wind" (-Dsi.capture.scene=wind), 0.1.11.9: the two wind machine screens. A carbon-rotor turbine high up with
     * another one upstream (its wake), in a fair wind, then a storm (feathered, then overloaded without storm protection);
     * then the wind generator. The wind field is set directly and the roses get a minute of varied wind.
     */
    private static void sceneWind() {
        BlockPos kin = new BlockPos(0, 140, 12), up = new BlockPos(0, 140, 4), gen = new BlockPos(20, 140, 12);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            var state = block("kugenerator/block_wind_kinetic_generator").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.NORTH);
            level.setBlock(kin, state, 3);
            level.setBlock(up, state, 3);
            level.setBlock(gen, block("generator/block_wind_generator").defaultBlockState(), 3);
            var rotor = new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("mio_icif", "rotors/item_carbon_rotor")));
            for (BlockPos at : new BlockPos[]{kin, up})
                if (level.getBlockEntity(at) instanceof mio_icif_Wind_Kinetic_Generator k)
                    k.setRotorStack(rotor.copy());
            windField(level, 14, 20);
            var rnd = new Random(7);
            for (BlockPos at : new BlockPos[]{kin, gen}) {
                Object rose = fieldOf(level.getBlockEntity(at), "rose");
                for (int i = 0; i < 64; i++) {
                    int b = Math.floorMod((int) (20 + rnd.nextGaussian() * 40), 360);
                    ((WindRoseBuffer) rose).add(b, 30 + rnd.nextInt(60));
                }
            }
            sp.setGameMode(GameType.CREATIVE);                                     // flies: a fall would close the screen
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, 141, 16.5, 180, 10);
        });
        server(5, sp -> openAt(sp, kin));
        server(140, sp -> {});
        shot(1, "wind/1_kinetic_wake");
        server(1, sp -> {
            // a thunderstorm (wind x1.5) and the upstream turbine gone: well above the carbon rotor's cut-out
            sp.serverLevel().setWeatherParameters(0, 6000, true, true);
            sp.serverLevel().removeBlock(up, false);
            windField(sp.serverLevel(), 30, 200);
        });
        server(140, sp -> {});
        shot(1, "wind/2_storm_feathered");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(kin) instanceof mio_icif_Wind_Kinetic_Generator k)
                k.toggleStormProtection();
        });
        server(140, sp -> {});
        shot(1, "wind/3_storm_overload");
        server(1, sp -> {
            sp.closeContainer();
            sp.serverLevel().setWeatherParameters(6000, 0, false, false);
            windField(sp.serverLevel(), 20, 60);
            sp.teleportTo(sp.serverLevel(), 20.5, 141, 16.5, 180, 10);
        });
        server(5, sp -> openAt(sp, gen));
        server(260, sp -> {});
        shot(1, "wind/4_generator");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "quantum" (-Dsi.capture.scene=quantum), 0.1.11.131: the quantum generator screen while it generates (a third
     * full), then with a full storage (core dim, coils dark, the pairs only annihilate).
     */
    private static void sceneQuantum() {
        BlockPos gen = new BlockPos(0, 140, 12);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setBlock(gen, block("generator/block_quantum_generator").defaultBlockState(), 3);
            if (level.getBlockEntity(gen) instanceof mio_icif_QuantumGenerator q)
                q.getEnergyStorageInternal().setStored(33_000_000L);
            sp.setGameMode(GameType.CREATIVE);
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, 141, 16.5, 180, 10);
        });
        server(5, sp -> openAt(sp, gen));
        server(60, sp -> {});
        shot(1, "quantum/1_generating");
        server(1, sp -> {
            if (sp.serverLevel().getBlockEntity(gen) instanceof mio_icif_QuantumGenerator q)
                q.getEnergyStorageInternal().setStored(q.getEnergyStorageInternal().getCapacity());
        });
        server(60, sp -> {});
        shot(1, "quantum/2_full");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "quantum".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneQuantum();
        }
    }

    /** Sets the dimension's wind field (strength 0..30, bearing). */
    private static void windField(ServerLevel level, int strength, int bearing) {
        Object sim = WindSim.get(level);
        setField(sim, "windStrength", strength);
        setField(sim, "windDirection", bearing);
    }

    private static Object fieldOf(Object target, String name) {
        try {
            var f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void setField(Object target, String name, int value) {
        try {
            var f = target.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.setInt(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static {
        if (OUT != null && "wind".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneWind();
        }
    }

    static {
        if (OUT != null && "poly".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scenePoly();
        }
    }

    static {
        if (OUT != null && "pump".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scenePump();
        }
    }

    static {
        if (OUT != null && "mt".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneMt();
        }
    }

    static {
        if (OUT != null && "holo".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneHolo();
        }
    }

    /**
     * Scene "armory_look" (-Dsi.capture.scene=armory_look), 0.1.11.288 review: the Armory as it stands today, by day and by
     * night, from the front, the side and close up, idle with six stored suits, then repairing (worn pieces) and launching.
     */
    private static void sceneArmoryLook() {
        BlockPos at = new BlockPos(8, -60, 12);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            place(level, at, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(at) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                var inv = armory.getItemHandler();
                String[][] suits = {
                    {"minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots", "minecraft:diamond_sword", "minecraft:shield"},
                    {"minecraft:netherite_helmet", "minecraft:netherite_chestplate", "minecraft:netherite_leggings", "minecraft:netherite_boots", "minecraft:netherite_axe", ""},
                    {"mio_icif:armor/item_armor_nano_helmet", "mio_icif:armor/item_armor_nano_chestplate", "mio_icif:armor/item_armor_nano_leggings", "mio_icif:armor/item_armor_nano_boots", "", ""},
                    {"mio_icif:armor/item_armor_quantum_helmet", "mio_icif:armor/item_armor_quantum_chestplate", "mio_icif:armor/item_armor_quantum_leggings", "mio_icif:armor/item_armor_quantum_boots", "", ""},
                    {"minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots", "minecraft:bow", ""},
                    {"minecraft:golden_helmet", "minecraft:golden_chestplate", "", "", "minecraft:trident", ""}};
                for (int s = 0; s < suits.length; s++)
                    for (int c = 0; c < 6; c++) {
                        if (suits[s][c].isEmpty()) continue;
                        ItemStack st = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(suits[s][c])));
                        if (st.isDamageableItem() && s == 4) st.setDamageValue(st.getMaxDamage() / 2);   // worn: the Armory repairs it
                        ArmoryItemEnergy.charge(st, Long.MAX_VALUE / 4, false);   // 0.1.11.290: charged, so only the repair runs
                        inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), st, false);
                    }
            }
            sp.teleportTo(level, at.getX() + 0.5, -60, at.getZ() - 5.5, 0, 10);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        double x = at.getX() + 0.5, z = at.getZ() + 0.5;
        Object[][] views = {
            {"front", x, -59.4, z - 4.5, 0f, 8f},
            {"three_quarter", x - 3.5, -58.8, z - 3.5, -45f, 14f},
            {"side", x - 4.5, -59.4, z, -90f, 8f},
            {"close_top", x - 1.6, -57.2, z - 1.6, -45f, 42f},
            {"far", x - 7, -58, z - 9, -38f, 8f}};
        for (String time : new String[]{"day", "night"}) {
            server(5, sp -> sp.serverLevel().setDayTime("day".equals(time) ? 6000 : 18000));
            for (Object[] v : views) {
                server(2, sp -> sp.connection.teleport((double) v[1], (double) v[2], (double) v[3], (float) v[4], (float) v[5]));
                shot(30, "armory_look/" + time + "_" + v[0]);
            }
        }
        // the GUI
        server(5, sp -> { sp.serverLevel().setDayTime(6000); sp.connection.teleport(x, -60, z - 3, 0, 20); });
        server(2, sp -> {   // 0.1.11.291: two transformers and an overclocker in the upgrade slots
            var inv = ((mio_icif_armory) sp.serverLevel().getBlockEntity(at)).getItemHandler();
            String[] ups = {"transformer_upgrade", "transformer_upgrade", "overclocker_upgrade"};
            for (int i = 0; i < ups.length; i++)
                inv.insertItem(mio_icif_armory.UPGRADE_SLOT + i, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:upgrade/" + ups[i]))), false);
        });
        server(5, sp -> sp.openMenu((mio_icif_armory) sp.serverLevel().getBlockEntity(at), buf -> buf.writeBlockPos(at)));
        client(1, () -> Minecraft.getInstance().options.hideGui = false);
        shot(30, "armory_look/gui");
        // 0.1.11.314: the side panel's Modify and Settings pages
        client(1, () -> { if (Minecraft.getInstance().screen instanceof ArmoryScreen a) { a.select(2); a.showSide(1); } });
        shot(5, "armory_look/gui_mod");
        client(1, () -> { if (Minecraft.getInstance().screen instanceof ArmoryScreen a) a.showSide(2); });
        shot(5, "armory_look/gui_set");
        server(1, ServerPlayer::closeContainer);
        client(1, () -> Minecraft.getInstance().options.hideGui = true);
        // 0.1.11.290: the table arms put a unit into the quantum suit (the hologram switches to it)
        server(5, sp -> {
            sp.connection.teleport(x - 2.2, -59.2, z - 2.2, -45, 22);
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_armory armory) {
                ((IItemHandlerModifiable) armory.getItemHandler()).setStackInSlot(mio_icif_armory.MOD_SLOT,
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:module/item_module_deflector"))));
                armory.installMod(sp, mio_icif_armory.slotOf(3, ArmoryPiece.CHEST));
            }
        });
        shot(12, "armory_look/install_a");
        shot(16, "armory_look/install_b");
        shot(8, "armory_look/install_c");
        shot(40, "armory_look/install_d");
        // a launch: the suit flies out of the hatch
        server(5, sp -> {
            sp.serverLevel().setDayTime(18000);
            sp.connection.teleport(x - 3.5, -59, z - 6.5, -25, 10);
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_armory armory) armory.summon(sp, 0);
        });
        shot(6, "armory_look/launch_a");
        shot(6, "armory_look/launch_b");
        shot(8, "armory_look/launch_c");
        shot(20, "armory_look/launch_d");
        client(20, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "armory_pod" (-Dsi.capture.scene=armory_pod), 0.1.11.292: display pods beside the Armory: the launch pod of the
     * quantum suit, a physical nano pod at half charge, an empty pod and a spinning diamond pod; close views and a launch.
     */
    private static void sceneArmoryPod() {
        BlockPos at = new BlockPos(8, -60, 12);
        BlockPos[] pods = {at.west(3), at.west(5), at.east(3), at.east(5)};
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            place(level, at, "producer/block_armory", Direction.NORTH);
            if (level.getBlockEntity(at) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                String[] q = {"helmet", "chestplate", "leggings", "boots"};
                for (int c = 0; c < 4; c++) {
                    ItemStack st = item("armor/item_armor_quantum_" + q[c]);
                    ArmoryItemEnergy.charge(st, Long.MAX_VALUE / 4, false);
                    armory.getItemHandler().insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), st, false);
                }
                armory.rename(sp, 0, "Quantum");
            }
            for (BlockPos p : pods) place(level, p, "producer/block_armor_showcase", Direction.NORTH);
            level.setBlock(pods[3].south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        });
        server(5, sp -> {
            var level = sp.serverLevel();
            // the launch pod of the quantum suit
            ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
            remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), at));
            BiConsumer<BlockPos, ItemStack> use = (p, stack) -> {
                sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var hit = new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false);
                level.getBlockState(p).useItemOn(sp.getMainHandItem(), level, sp, InteractionHand.MAIN_HAND, hit);
            };
            use.accept(pods[0], remote);
            // nano at half charge, physical
            for (String n : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                ItemStack st = item("armor/item_armor_nano_" + n);
                ArmoryItemEnergy.charge(st, 500_000, false);
                use.accept(pods[1], st);
            }
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockPos n = pods[1];
            var side = new BlockHitResult(new Vec3(n.getX() + 0.5, n.getY() + 0.3, n.getZ()),
                Direction.NORTH, n, false);
            level.getBlockState(n).useWithoutItem(level, sp, side);
            for (String d : new String[]{"diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots", "diamond_sword"})
                use.accept(pods[3], new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:" + d))));
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sp.teleportTo(level, at.getX() + 0.5, -60, at.getZ() - 8, 0, 10);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        double x = at.getX() + 0.5, z = at.getZ() + 0.5;
        Object[][] views = {
            {"lineup", x, -59.0, z - 8.5, 0f, 6f},
            {"lineup_three_quarter", x - 7, -58.6, z - 6.5, -40f, 10f},
            {"quantum_close", x - 3, -59.4, z - 2.6, 0f, 4f},
            {"nano_physical", x - 5, -59.4, z - 3.4, 0f, 4f},
            {"empty_close", x + 3, -59.4, z - 2.6, 0f, 4f},
            {"top", x - 3.8, -56.8, z - 1.2, -35f, 50f}};
        for (String time : new String[]{"day", "night"}) {
            server(5, sp -> sp.serverLevel().setDayTime("day".equals(time) ? 6000 : 18000));
            for (Object[] v : views) {
                server(2, sp -> sp.connection.teleport((double) v[1], (double) v[2], (double) v[3], (float) v[4], (float) v[5]));
                shot(30, "armory_pod/" + time + "_" + v[0]);
            }
        }
        // a launch from the pod: the iris opens and the pieces fly out
        server(5, sp -> {
            sp.connection.teleport(x - 3, -59.2, z - 6, 0, 0);
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_armory armory) armory.summon(sp, 0);
        });
        shot(6, "armory_pod/launch_a");
        shot(6, "armory_pod/launch_b");
        shot(8, "armory_pod/launch_c");
        shot(20, "armory_pod/launch_d");
        client(20, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "armory_hangar" (-Dsi.capture.scene=armory_hangar), 0.1.11.293: the hangar next to the Armory: three suits on the
     * racks (quantum, nano being repaired, diamond), day and night, close, and a launch from a rack.
     */
    private static void sceneArmoryHangar() {
        BlockPos at = new BlockPos(8, -60, 12);
        BlockPos pad = at.east(5);
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            sp.setGameMode(GameType.CREATIVE);
            place(level, at, "producer/block_armory", Direction.NORTH);
            place(level, pad, "producer/block_armory_hangar", Direction.NORTH);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    place(level, pad.offset(dx, 0, dz), "producer/block_armory_hangar_deck", Direction.NORTH);
                    if (dx != 0 && dz != 0) {
                        place(level, pad.offset(dx, 1, dz), "producer/block_armory_hangar_post", Direction.NORTH);
                        place(level, pad.offset(dx, 2, dz), "producer/block_armory_hangar_post", Direction.NORTH);
                    }
                }
            if (level.getBlockEntity(at) instanceof mio_icif_armory armory) {
                armory.getEnergyStorageInternal().setStored(900_000);
                armory.tryBind(sp);
                String[] q = {"helmet", "chestplate", "leggings", "boots"};
                for (int c = 0; c < 4; c++) {
                    ItemStack st = item("armor/item_armor_quantum_" + q[c]);
                    ArmoryItemEnergy.charge(st, Long.MAX_VALUE / 4, false);
                    armory.getItemHandler().insertItem(mio_icif_armory.slotOf(0, ArmoryPiece.COLUMNS[c]), st, false);
                    ItemStack n = item("armor/item_armor_nano_" + q[c]);
                    armory.getItemHandler().insertItem(mio_icif_armory.slotOf(1, ArmoryPiece.COLUMNS[c]), n, false);
                    ItemStack d = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:diamond_" + q[c])));
                    if (c == 1) d.setDamageValue(500);
                    armory.getItemHandler().insertItem(mio_icif_armory.slotOf(2, ArmoryPiece.COLUMNS[c]), d, false);
                }
                armory.rename(sp, 0, "Quantum");
            }
        });
        server(25, sp -> {
            var level = sp.serverLevel();
            if (level.getBlockEntity(pad) instanceof ArmoryHangarBlockEntity hangar) {
                ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
                remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), at));
                sp.setItemInHand(InteractionHand.MAIN_HAND, remote);
                var hit = new BlockHitResult(Vec3.atCenterOf(pad), Direction.UP, pad, false);
                level.getBlockState(pad).useItemOn(remote, level, sp, InteractionHand.MAIN_HAND, hit);
                sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                sp.displayClientMessage(Component.literal("hangar formed=" + hangar.formed() + " racks=" + hangar.rackMask()), false);
                System.out.println("[capture] hangar formed=" + hangar.formed() + " racks=" + hangar.rackMask() + " armory=" + hangar.armoryPos());
            }
            sp.teleportTo(level, pad.getX() + 0.5, -60, pad.getZ() - 7, 0, 10);
            sp.getAbilities().flying = true;   // the views hang in the air
            sp.onUpdateAbilities();
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = true; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        double x = pad.getX() + 0.5, z = pad.getZ() + 0.5;
        // 0.1.11.298 (scene "armory_hangar_lod"): the hangar from 12, 30 and 34 blocks (the suits are drawn up to 32)
        if ("armory_hangar_lod".equals(System.getProperty("si.capture.scene"))) {
            for (int d : new int[]{12, 30, 34}) {
                server(3, sp -> sp.connection.teleport(x, -58.2, z - d, 0f, 4f));
                shot(30, "armory_hangar/lod_" + d);
            }
            client(20, () -> Minecraft.getInstance().stop());
            return;
        }
        Object[][] views = {
            {"front", x, -59.4, z - 6.5, 0f, 8f},
            {"three_quarter", x - 5.5, -58.4, z - 5.0, -45f, 14f},
            {"close", x, -59.6, z - 2.9, 0f, 12f},
            {"with_armory", x - 9, -58.0, z - 7.5, -40f, 10f},
            {"top", x - 3.6, -55.6, z - 3.6, -45f, 42f}};
        for (String time : new String[]{"day", "night"}) {
            server(5, sp -> sp.serverLevel().setDayTime("day".equals(time) ? 6000 : 18000));
            for (Object[] v : views) {
                server(2, sp -> sp.connection.teleport((double) v[1], (double) v[2], (double) v[3], (float) v[4], (float) v[5]));
                shot(30, "armory_hangar/" + time + "_" + v[0]);
            }
        }
        // a launch from the quantum rack
        server(5, sp -> {
            sp.connection.teleport(x - 2, -59.2, z - 6, 0, 0);
            if (sp.serverLevel().getBlockEntity(at) instanceof mio_icif_armory armory) armory.summon(sp, 0);
        });
        shot(6, "armory_hangar/launch_a");
        shot(6, "armory_hangar/launch_b");
        shot(8, "armory_hangar/launch_c");
        shot(20, "armory_hangar/launch_d");
        client(20, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && ("armory_hangar".equals(System.getProperty("si.capture.scene"))
            || "armory_hangar_lod".equals(System.getProperty("si.capture.scene")))) {
            new File(OUT).mkdirs();
            sceneArmoryHangar();
        }
    }

    static {
        if (OUT != null && "armory_pod".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneArmoryPod();
        }
    }

    static {
        if (OUT != null && "armory_look".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneArmoryLook();
        }
    }

    /**
     * Scene "shield" (-Dsi.capture.scene=shield), 0.1.11.288: the deflector shield points in survival, first person: the
     * boot charge, the full row, a hit from the left, a hit from ahead, low, broken, and the refill start.
     */
    private static void sceneShield() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Zombie[] mobs = new Zombie[2];
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);   // peaceful zeroes mob hits
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 0);
            for (int i = 0; i < 2; i++) {
                var z = new Zombie(level);
                z.setNoAi(true);
                z.moveTo(i == 0 ? 4.5 : 0.5, -60, i == 0 ? 0.5 : 5.5, i == 0 ? 90 : 180, 0);
                level.addFreshEntity(z);
                mobs[i] = z;
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        server(20, sp -> {
            for (int k = 0; k < 4; k++) {
                ItemStack st = item("armor/item_armor_quantum_" + pieces[k]);
                if (k == 1) SuitModules.install(st,
                    SuitModuleType.DEFLECTOR);
                if (st.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(st, Long.MAX_VALUE / 4);
                sp.setItemSlot(slots[k], st);
            }
        });
        shot(8, "shield/1_boot_charge");
        shot(40, "shield/2_full");
        Consumer<ServerPlayer> hitLeft = sp -> { sp.invulnerableTime = 0; sp.setHealth(20); sp.hurt(sp.damageSources().mobAttack(mobs[0]), 36); };
        Consumer<ServerPlayer> hitAhead = sp -> { sp.invulnerableTime = 0; sp.setHealth(20); sp.hurt(sp.damageSources().mobAttack(mobs[1]), 36); };
        server(1, hitLeft::accept);
        shot(2, "shield/3_hit_left");
        server(12, hitAhead::accept);
        shot(2, "shield/4_hit_ahead");
        shot(14, "shield/5_low");
        server(1, hitLeft::accept);
        shot(3, "shield/6_break");
        shot(12, "shield/7_down");
        shot(52, "shield/8_recharge_start");
        shot(30, "shield/9_recharging");
        client(10, () -> Minecraft.getInstance().stop());
    }

    /**
     * Scene "shield_grid" (-Dsi.capture.scene=shield_grid), 0.1.11.299 (D3): the hex cells of shield hits at the GUI scale
     * the window picks and at GUI scale 1: one hit from the left, then four quick hits from the left and ahead.
     */
    private static void sceneShieldGrid() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Zombie[] mobs = new Zombie[2];
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 0);
            for (int i = 0; i < 2; i++) {
                var z = new Zombie(level);
                z.setNoAi(true);
                z.moveTo(i == 0 ? 4.5 : 0.5, -60, i == 0 ? 0.5 : 5.5, i == 0 ? 90 : 180, 0);
                level.addFreshEntity(z);
                mobs[i] = z;
            }
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        server(20, sp -> {
            for (int k = 0; k < 4; k++) {
                ItemStack st = item("armor/item_armor_quantum_" + pieces[k]);
                if (k == 1) SuitModules.install(st,
                    SuitModuleType.DEFLECTOR);
                if (st.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(st, Long.MAX_VALUE / 4);
                sp.setItemSlot(slots[k], st);
            }
        });
        IntFunction<Consumer<ServerPlayer>> hit = i -> sp -> {
            sp.invulnerableTime = 0; sp.setHealth(20); sp.hurt(sp.damageSources().mobAttack(mobs[i]), 4);
        };
        for (int scale : new int[]{0, 1}) {
            String tag = scale == 0 ? "auto" : "gui1";
            client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.guiScale().set(scale); mc.resizeDisplay(); });
            server(60, sp -> {});   // the pool full again
            server(1, hit.apply(0));
            shot(2, "shield_grid/" + tag + "_1_one_hit");
            server(30, hit.apply(0));
            server(2, hit.apply(1));
            server(2, hit.apply(0));
            server(2, hit.apply(1));
            shot(1, "shield_grid/" + tag + "_2_four_hits");
        }
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.guiScale().set(0); mc.resizeDisplay(); });
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "shield_grid".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneShieldGrid();
        }
    }

    /**
     * Scene "suitup" (-Dsi.capture.scene=suitup), 0.1.11.289: the first-person suit-up: piece impacts, the helmet lids, the
     * self-check list with the units coming online, the set title; then the short version after a hit.
     */
    private static void sceneSuitUp() {
        client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        String[] pieces = {"boots", "leggings", "chestplate", "helmet"};
        EquipmentSlot[] slots = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        SuitModuleType[][] units = {
            {}, {}, {SuitModuleType.DEFLECTOR, SuitModuleType.THREAT_SENSOR},
            {SuitModuleType.ENTITY_ESP, SuitModuleType.BALLISTIC,
                SuitModuleType.HOLOMAP, SuitModuleType.ORE_SCANNER}};
        server(40, sp -> {
            var level = sp.serverLevel();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(level, 0.5, -60, 0.5, 0, 0);
            for (int i = 0; i < 3; i++) {
                var z = new Zombie(level);
                z.setNoAi(true);
                z.setSilent(true);
                z.moveTo(-3 + i * 3.2, -60, 9 + i, 180, 0);
                level.addFreshEntity(z);
            }
            for (int k = 0; k < 4; k++) sp.setItemSlot(slots[k], ItemStack.EMPTY);
        });
        client(5, () -> { Minecraft mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.options.setCameraType(CameraType.FIRST_PERSON); });
        IntFunction<Consumer<ServerPlayer>> put = k -> sp -> {
            ItemStack st = item("armor/item_armor_quantum_" + pieces[k]);
            for (var u : units[k]) SuitModules.install(st, u);
            if (st.getItem() instanceof AbstractElectricArmor armor) armor.setEnergy(st, armor.getMaxEnergy(st) * 9 / 10);
            sp.setItemSlot(slots[k], st);
        };
        server(20, put.apply(0));
        shot(1, "suitup/01_boots_impact");
        server(7, put.apply(1));
        server(8, put.apply(2));
        shot(1, "suitup/02_chest_impact");
        server(7, put.apply(3));
        shot(2, "suitup/03_lids_closing");
        shot(3, "suitup/04_sealed");
        shot(4, "suitup/05_boot_open");
        shot(8, "suitup/06_list_pieces");
        shot(14, "suitup/07_list_shield");
        shot(20, "suitup/08_units_coming");
        shot(14, "suitup/09_title");
        shot(30, "suitup/10_list_fading");
        shot(40, "suitup/11_settled");
        // the short version: a hit, the helmet off and on again
        server(5, sp -> { sp.invulnerableTime = 0; sp.hurt(sp.damageSources().generic(), 2); sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); });
        server(5, put.apply(3));
        shot(3, "suitup/12_short_boot");
        shot(7, "suitup/13_short_title");
        client(10, () -> Minecraft.getInstance().stop());
    }

    static {
        if (OUT != null && "suitup".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneSuitUp();
        }
    }

    static {
        if (OUT != null && "shield".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            sceneShield();
        }
    }

    static {
        if (OUT != null && "14".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene14();
        }
    }

    static {
        if (OUT != null && "13".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene13();
        } else if (OUT != null && "12".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene12();
        } else if (OUT != null && ("nuclear".equals(System.getProperty("si.capture.scene"))
                || "reactor-nuclear".equals(System.getProperty("si.capture.scene")))) {
            new File(OUT).mkdirs();
            nuclearScene("reactor-nuclear".equals(System.getProperty("si.capture.scene")));
        } else if (OUT != null && "11".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene11();
        } else if (OUT != null && "10".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene10();
        } else if (OUT != null && "9".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene9();
        } else if (OUT != null && "8".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene8();
        } else if (OUT != null && "7".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene7();
        } else if (OUT != null && "6".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene6();
        } else if (OUT != null && "5".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene5();
        } else if (OUT != null && "4".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene4();
        } else if (OUT != null && "3".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene3();
        } else if (OUT != null && "2".equals(System.getProperty("si.capture.scene"))) {
            new File(OUT).mkdirs();
            scene2();
        } else if (OUT != null && System.getProperty("si.capture.scene") != null && STEPS.isEmpty()) {
            // a named scene of its own (registered above, so its steps are queued) does not get the default scene too
            new File(OUT).mkdirs();
            scene();
        } else {
        String jeiList = System.getProperty("si.capture.jei");
        String galleryList = System.getProperty("si.capture.gallery");
        if (OUT != null && jeiList != null) {
            new File(OUT).mkdirs();
            jeiGallery(jeiList);
        } else if (OUT != null && galleryList != null) {
            new File(OUT).mkdirs();
            gallery(galleryList);
        } else if (OUT != null) {
            new File(OUT).mkdirs();
            // ---- world setup
            server(40, sp -> {
                var level = sp.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
                level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
                level.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, level.getServer());
                level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
                sp.setGameMode(GameType.CREATIVE);
                String[] row = {"producer/block_compressor_elc", "producer/block_powder_elc", "producer/block_extractor_elc",
                    "producer/block_furnace_elc", "producer/block_canner_elc", "producer/block_tesla", "producer/block_armory",
                    "wiring/transformer_ev_sc", "producer/block_miner_elc", "producer/block_recycler_elc"};
                for (int i = 0; i < row.length; i++) place(level, new BlockPos(i, -60, 2), row[i], Direction.NORTH);
                String[] row2 = {"generator/block_geo_generator", "generator/block_thermal_generator", "generator/block_nuclear_reactor_generator",
                    "wiring/block_mfsu", "producer/block_teleporter_elc", "producer/block_tesla", "producer/block_pump_elc",
                    "generator/block_solar_generator", "wiring/transformer_iv_luv", "producer/block_electrolyzer_elc"};
                for (int i = 0; i < row2.length; i++) place(level, new BlockPos(i, -60, 3), row2[i], Direction.NORTH);
                place(level, new BlockPos(5, -59, 2), "producer/block_tesla", Direction.NORTH);
                look(sp, 4.5, -58.3, -2.6, -8, 22);
            });
            client(5, () -> { Minecraft.getInstance().options.hideGui = true; Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
            shot(60, "01_machines_row");
            server(1, sp -> look(sp, 5.6, -59.0, 0.2, 20, 18));
            shot(30, "02_tesla_armory_closeup");

            // ---- armory scene
            server(1, sp -> {
                var level = sp.serverLevel();
                place(level, ARMORY, "producer/block_armory", Direction.NORTH);
                place(level, ARMORY.east(), "producer/block_tesla", Direction.NORTH);
                place(level, ARMORY.west(), "wiring/block_mfsu", Direction.EAST);
                if (level.getBlockEntity(ARMORY) instanceof mio_icif_armory armory) {
                    armory.getEnergyStorageInternal().setStored(850_000);
                    armory.tryBind(sp);
                    var inv = armory.getItemHandler();
                    ItemStack[][] suits = {
                        {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                            new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.SHIELD)},
                        {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS),
                            new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY},
                        {new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE), ItemStack.EMPTY,
                            ItemStack.EMPTY, new ItemStack(Items.BOW), ItemStack.EMPTY},
                        {new ItemStack(Items.GOLDEN_HELMET), ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.GOLDEN_BOOTS), ItemStack.EMPTY, ItemStack.EMPTY}};
                    for (int s = 0; s < suits.length; s++)
                        for (int c = 0; c < 6; c++)
                            if (!suits[s][c].isEmpty()) inv.insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), suits[s][c], false);
                    armory.rename(sp, 0, "Diamond Mk.II");
                    armory.rename(sp, 1, "Field Kit");
                    armory.rename(sp, 2, "Netherite Mk.V");
                }
                sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
                sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
                sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
                look(sp, ARMORY.getX() + 0.5, -60, ARMORY.getZ() - 3.5, 0, 25);
            });
            shot(40, "03_armory_block");
            server(1, sp -> {
                // worn-out gear goes back in: maintenance starts
                if (sp.serverLevel().getBlockEntity(ARMORY) instanceof mio_icif_armory armory) {
                    var inv = armory.getItemHandler();
                    ItemStack chest = inv.extractItem(mio_icif_armory.slotOf(1, ArmoryPiece.CHEST), 1, false);
                    chest.setDamageValue(150);
                    inv.insertItem(mio_icif_armory.slotOf(1, ArmoryPiece.CHEST), chest, false);
                    ItemStack helm = inv.extractItem(mio_icif_armory.slotOf(2, ArmoryPiece.HEAD), 1, false);
                    helm.setDamageValue(180);
                    inv.insertItem(mio_icif_armory.slotOf(2, ArmoryPiece.HEAD), helm, false);
                    inv.insertItem(mio_icif_armory.slotOf(3, ArmoryPiece.MAINHAND),
                        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:normal/item_lithium_battery"))), false);
                    armory.cycleAutomation(sp);
                }
                sp.openMenu((mio_icif_armory) sp.serverLevel().getBlockEntity(ARMORY), buf -> buf.writeBlockPos(ARMORY));
            });
            client(1, () -> { Minecraft.getInstance().options.hideGui = false; hoverGui = new int[]{140, 140}; });
            shot(40, "04_armory_gui");
            client(1, () -> hoverGui = new int[]{-4000, 4000});
            server(1, ServerPlayer::closeContainer);

            // ---- summon: cinematic camera (a marker stand), the Armory behind the wearer
            server(10, sp -> {
                sp.getAbilities().flying = false;
                sp.onUpdateAbilities();
                sp.teleportTo(sp.serverLevel(), ARMORY.getX() + 0.5, -60, ARMORY.getZ() + 7.5, 0, 0);
                sp.setYBodyRot(0);
                sp.setYHeadRot(0);
                var level = sp.serverLevel();
                var cam = new ArmorStand(level, ARMORY.getX() + 5.6, -60.6, ARMORY.getZ() + 9.8);
                cam.setInvisible(true);
                cam.setNoGravity(true);
                cam.addTag("si_capture_camera");
                cam.setCustomName(Component.literal("si_capture_camera"));   // tags do not sync
                cam.setCustomNameVisible(false);
                double dx = (ARMORY.getX() + 0.2) - cam.getX(), dz = (ARMORY.getZ() + 6.6) - cam.getZ(), dy = -59.25 - cam.getEyeY();
                float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
                cam.moveTo(cam.getX(), cam.getY(), cam.getZ(), yaw, pitch);
                cam.setYHeadRot(yaw);
                level.addFreshEntity(cam);
            });
            client(10, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.fov().set(60);
                for (var e : mc.level.entitiesForRendering())
                    if (e.getCustomName() != null && e.getCustomName().getString().equals("si_capture_camera")) mc.setCameraEntity(e);
            });
            server(10, sp -> {
                if (sp.serverLevel().getBlockEntity(ARMORY) instanceof mio_icif_armory armory) armory.summon(sp, 0);
            });
            for (int f = 0; f < 120; f++) shot(1, String.format("flight/f%03d", f));
            shot(10, "06_suit_docked");
            client(1, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setCameraEntity(mc.player);
                mc.options.fov().set(70);
            });
            server(1, sp -> sp.serverLevel().getEntities((Entity) null, sp.getBoundingBox().inflate(40),
                e -> e.getTags().contains("si_capture_camera")).forEach(Entity::discard));

            // ---- maintenance finishes: completion toast bottom right
            server(1, sp -> look(sp, ARMORY.getX() + 0.5, -60, ARMORY.getZ() - 4.5, 0, 15));
            client(1, () -> Minecraft.getInstance().options.hideGui = false);
            until(900, ArmoryToastOverlay::showing);
            shot(14, "10_maintenance_toast");

            // ---- remote GUI (after one more summon so the log has two entries)
            server(10, sp -> {
                if (sp.serverLevel().getBlockEntity(ARMORY) instanceof mio_icif_armory armory) armory.summon(sp, 1);
            });
            server(80, sp -> {
                ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
                remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(sp.serverLevel().dimension(), ARMORY));
                sp.setItemInHand(InteractionHand.MAIN_HAND, remote);
                sp.teleportTo(sp.serverLevel(), ARMORY.getX() + 6.5, -60, ARMORY.getZ() - 14.5, 0, 10);
            });
            client(1, () -> { Minecraft.getInstance().options.hideGui = false; hoverGui = new int[]{118, 42};
                Minecraft.getInstance().setScreen(new mio_icif_gui_armor_features()
                    .tab(mio_icif_gui_armor_features.TAB_ARMORY)); });
            shot(40, "05_remote_gui");
            client(1, () -> hoverGui = new int[]{-4000, 4000});
            server(1, ServerPlayer::closeContainer);

            // ---- showcases
            server(5, sp -> {
                var level = sp.serverLevel();
                BlockPos base = new BlockPos(40, -60, 40);
                Block showcase = block("producer/block_armor_showcase");
                for (int i = 0; i < 3; i++) {
                    level.setBlock(base.east(i * 2), showcase.defaultBlockState()
                        .setValue(ArmorShowcaseBlock.FACING, Direction.SOUTH), 3);
                }
                ItemStack[][] outfits = {
                    {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS),
                        new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.SHIELD)},
                    {},
                    {new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.NETHERITE_LEGGINGS),
                        new ItemStack(Items.NETHERITE_BOOTS), new ItemStack(Items.NETHERITE_AXE), ItemStack.EMPTY}};
                for (int i = 0; i < 3; i++) {
                    BlockPos at = base.east(i * 2);
                    var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
                    for (ItemStack stack : outfits[i]) {
                        if (stack.isEmpty()) continue;
                        sp.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
                        level.getBlockState(at).useItemOn(sp.getMainHandItem(), level, sp, InteractionHand.MAIN_HAND, hit);
                    }
                }
                // middle one mirrors the Armory's "Field Kit"
                ItemStack remote = new ItemStack(ArmoryRegistry.REMOTE.get());
                remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(level.dimension(), ARMORY));
                BlockPos mid = base.east(2);
                var hit = new BlockHitResult(Vec3.atCenterOf(mid), Direction.UP, mid, false);
                sp.setItemInHand(InteractionHand.MAIN_HAND, remote);
                level.getBlockState(mid).useItemOn(remote, level, sp, InteractionHand.MAIN_HAND, hit);
                level.getBlockState(mid).useItemOn(remote, level, sp, InteractionHand.MAIN_HAND, hit);
                sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                level.setBlock(base.east(4).east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                look(sp, base.getX() + 2.5, -59.2, base.getZ() + 5.2, 180, 12);
            });
            client(1, () -> Minecraft.getInstance().options.hideGui = true);
            shot(40, "09_showcase");
            server(1, sp -> look(sp, 40.9, -59.0, 44.6, 174, 9));
            shot(20, "09b_showcase_closeup");

            // ---- area preview
            server(5, sp -> {
                var level = sp.serverLevel();
                place(level, new BlockPos(-30, -60, 30), "producer/block_laser_defense_tower", Direction.NORTH);
                place(level, new BlockPos(-14, -60, 30), "generator/block_drop_generator", Direction.NORTH);
                place(level, new BlockPos(-8, -60, 30), "producer/block_harvest_elc", Direction.NORTH);
                place(level, new BlockPos(-20, -60, 22), "generator/block_wind_generator", Direction.NORTH);
                place(level, new BlockPos(-2, -60, 24), "producer/block_tesla", Direction.NORTH);
                if (level.getBlockEntity(new BlockPos(-30, -60, 30)) instanceof mio_icif_laser_tower tower) {
                    tower.getEnergyStorageInternal().setStored(200_000);
                    tower.getItemHandler().insertItem(1, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:upgrade/overclocker_upgrade")), 2), false);
                    tower.getItemHandler().insertItem(2, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:upgrade/transformer_upgrade")), 1), false);
                }
                sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mio_icif:item_tool_area_scanner"))));
                look(sp, -14.5, -44, 0.5, 0, 38);
            });
            server(20, sp -> AreaPreviewService.sendNearby(sp, 48));
            client(1, () -> Minecraft.getInstance().options.hideGui = true);
            shot(40, "07_area_preview");
            server(1, sp -> {
                var pos = new BlockPos(-30, -60, 30);
                sp.teleportTo(sp.serverLevel(), -29.5, -60, 27.5, 0, 20);
                if (sp.serverLevel().getBlockEntity(pos) instanceof mio_icif_laser_tower tower) sp.openMenu(tower, buf -> buf.writeBlockPos(pos));
            });
            client(1, () -> Minecraft.getInstance().options.hideGui = false);
            shot(30, "08_laser_tower_upgrades");
            server(1, ServerPlayer::closeContainer);
            client(20, () -> Minecraft.getInstance().stop());
        }
    }
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (OUT == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!worldRequested && mc.getOverlay() == null && mc.screen != null) {
                Singularity_Iteration.LOGGER.info("Capture: creating world from {}", mc.screen.getClass().getSimpleName());
                worldRequested = true;
                var settings = new LevelSettings("si_capture", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                    new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("si_capture_" + System.currentTimeMillis(), settings,
                    new WorldOptions(1234L, false, false),
                    registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                    mc.screen);
            }
            return;
        }
        if (mc.player == null || index >= STEPS.size()) return;
        mc.getToasts().clear();
        mc.options.chatVisibility().set(showChat ? ChatVisiblity.FULL : ChatVisiblity.HIDDEN);
        if (hoverGui != null) hover(mc, hoverGui[0], hoverGui[1]);
        Step step = STEPS.get(index);
        if (step.until() != null) {
            if (!step.until().getAsBoolean() && wait < step.delayTicks()) { wait++; return; }
        } else if (wait < step.delayTicks()) { wait++; return; }
        wait = 0;
        try {
            Singularity_Iteration.LOGGER.info("Capture step {}/{}", index, STEPS.size());
            STEPS.get(index++).action().run();
        } catch (RuntimeException e) {
            Singularity_Iteration.LOGGER.error("Capture step {} failed", index - 1, e);
        }
    }
}
