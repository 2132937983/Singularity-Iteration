package com.miophas.singularity_iteration.uipreview;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Options;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiSpriteManager;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.client.resources.FoliageColorReloadListener;
import net.minecraft.client.resources.GrassColorReloadListener;
import net.minecraft.client.resources.IndexedAssetSource;
import net.minecraft.client.resources.MapDecorationTextureManager;
import net.minecraft.client.resources.MobEffectTextureManager;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.tutorial.Tutorial;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.commands.Commands;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.stats.StatsCounter;
import net.minecraft.util.Unit;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;

/**
 * The parts of the client that draw a screen: fonts, textures, shaders, models, languages and an empty level, on a hidden OpenGL
 * context. The game is not started: no window on the display, no tick, no server and no world. The parts are the game's own, so a
 * picture has the real layout, the real text widths and the real shaders; what a machine reports in it comes from a scene.
 */
final class Stage {
    final StandIns.Sent sent = new StandIns.Sent();
    final StandIns.Client client;
    final StandIns.Place level;
    final StandIns.Wire wire;
    final LocalPlayer player;
    final Window window;
    final Font font;
    final RecordingFont recorder;
    private final long context;
    private final FontManager fonts;
    private final LanguageManager languages;
    private final ReloadableResourceManager resources;
    private final ConcurrentLinkedQueue<Runnable> tasks = new ConcurrentLinkedQueue<>();
    private RenderTarget target;
    private RegistryAccess.Frozen registries;

    Stage(Path work, Path assets, String assetIndex) throws Exception {
        Files.createDirectories(work);
        mark("stage: mods loaded");
        loadConfigs(work.resolve("config"));
        context = context();
        client = Unsafes.allocate(StandIns.Client.class);
        client.sent = sent;
        Unsafes.putStatic(Minecraft.class, "instance", client);
        File directory = work.toFile();
        set("gameDirectory", directory);
        set("gameThread", Thread.currentThread());
        set("running", true);
        set("profiler", InactiveProfiler.INSTANCE);
        set("timer", new DeltaTracker.Timer(20F, 0L, millis -> millis));
        set("commandHistory", new net.minecraft.client.CommandHistory(work));
        set("lastInputType", net.minecraft.client.InputType.MOUSE);
        set("fixerUpper", net.minecraft.util.datafix.DataFixers.getDataFixer());
        set("user", new net.minecraft.client.User("Preview", StandIns.profile().getId(), "", java.util.Optional.empty(), java.util.Optional.empty(), net.minecraft.client.User.Type.LEGACY));
        window = Unsafes.allocate(Window.class);
        Unsafes.put(window, "window", context);
        set("window", window);
        size(640, 480, 2);
        net.minecraft.network.chat.contents.KeybindResolver.setKeyResolver(KeyMapping::createNameSupplier);
        Options options = new Options(client, directory);
        set("options", options);
        set("mouseHandler", new MouseHandler(client));
        set("keyboardHandler", new KeyboardHandler(client));
        set("narrator", Unsafes.allocate(StandIns.Quiet.class));
        set("toast", new ToastComponent(client));
        set("tutorial", new Tutorial(client, options));

        resources = new ReloadableResourceManager(PackType.CLIENT_RESOURCES);
        set("resourceManager", resources);
        languages = new LanguageManager("en_us", language -> {});
        set("languageManager", languages);
        TextureManager textures = new TextureManager(resources);
        set("textureManager", textures);
        set("soundManager", new SoundManager(options));
        fonts = new FontManager(textures);
        set("fontManager", fonts);
        recorder = new RecordingFont(Unsafes.get(fonts.createFont(), "fonts"));
        font = recorder;
        set("font", font);
        set("fontFilterFishy", font);
        BlockColors blockColors = BlockColors.createDefault();
        ItemColors itemColors = ItemColors.createDefault(blockColors);
        set("blockColors", blockColors);
        set("itemColors", itemColors);
        ModelManager models = new ModelManager(textures, blockColors, 0);
        set("modelManager", models);
        EntityModelSet entityModels = new EntityModelSet();
        set("entityModels", entityModels);
        BlockEntityRenderDispatcher machines = new BlockEntityRenderDispatcher(font, entityModels, client::getBlockRenderer, client::getItemRenderer, client::getEntityRenderDispatcher);
        set("blockEntityRenderDispatcher", machines);
        BlockEntityWithoutLevelRenderer special = new BlockEntityWithoutLevelRenderer(machines, entityModels);
        ItemRenderer items = new ItemRenderer(client, textures, models, itemColors, special);
        set("itemRenderer", items);
        Tesselator.init();
        RenderBuffers buffers = new RenderBuffers(1);
        set("renderBuffers", buffers);
        BlockRenderDispatcher blocks = new BlockRenderDispatcher(models.getBlockModelShaper(), special, blockColors);
        set("blockRenderer", blocks);
        EntityRenderDispatcher entities = new EntityRenderDispatcher(client, textures, items, blocks, font, options, entityModels);
        set("entityRenderDispatcher", entities);
        MobEffectTextureManager effects = new MobEffectTextureManager(textures);
        set("mobEffectTextures", effects);
        MapDecorationTextureManager decorations = new MapDecorationTextureManager(textures);
        set("mapDecorationTextures", decorations);
        GuiSpriteManager sprites = new GuiSpriteManager(textures);
        set("guiSprites", sprites);
        GameRenderer renderer = new GameRenderer(client, entities.getItemInHandRenderer(), resources, buffers);
        set("gameRenderer", renderer);
        LevelRenderer levels = Unsafes.allocate(LevelRenderer.class);
        Unsafes.put(levels, "sectionOcclusionGraph", new SectionOcclusionGraph());   // a change of the size marks it as old
        set("levelRenderer", levels);
        set("gui", new Gui(client));

        resources.registerReloadListener(languages);
        resources.registerReloadListener(textures);
        resources.registerReloadListener(fonts);
        resources.registerReloadListener(new GrassColorReloadListener());
        resources.registerReloadListener(new FoliageColorReloadListener());
        resources.registerReloadListener(models);
        resources.registerReloadListener(entityModels);
        resources.registerReloadListener(machines);
        resources.registerReloadListener(special);
        resources.registerReloadListener(items);
        resources.registerReloadListener(blocks);
        resources.registerReloadListener(entities);
        resources.registerReloadListener(effects);
        resources.registerReloadListener(decorations);
        resources.registerReloadListener(sprites);
        resources.registerReloadListener(renderer.createReloadListener());
        hooks(options);
        NeoForge.EVENT_BUS.start();

        List<PackResources> packs = new ArrayList<>();
        packs.add(ClientPackSource.createVanillaPackSource(IndexedAssetSource.createIndexFs(assets, assetIndex)));
        for (var file : ModList.get().getModFiles()) {
            if (file.getMods().getFirst().getModId().equals("minecraft")) continue;
            packs.add(ResourcePackLoader.createPackForMod(file).openPrimary(new PackLocationInfo("mod/" + file.getMods().getFirst().getModId(), Component.empty(), PackSource.BUILT_IN, java.util.Optional.empty())));
        }
        target();
        mark("stage: parts made");
        ReloadInstance reload = resources.createReload(net.minecraft.Util.backgroundExecutor(), tasks::add, CompletableFuture.completedFuture(Unit.INSTANCE), packs);
        long patience = System.nanoTime() + 60_000_000_000L;
        while (!reload.isDone()) {
            RenderSystem.replayQueue();
            Runnable task = tasks.poll();
            if (task != null) task.run(); else Thread.sleep(1);
            if (System.nanoTime() > patience) throw new IllegalStateException("The resources do not finish loading; still preparing: " + Unsafes.<java.util.Set<?>>get(reload, "preparingListeners"));
        }
        reload.checkExceptions();
        fonts.updateOptions(options);
        mark("stage: resources loaded");

        ReloadableServerResources data = data();
        wire = Unsafes.allocate(StandIns.Wire.class);
        wire.sent = sent;
        wire.profile = StandIns.profile();
        wire.recipes = data.getRecipeManager();
        Unsafes.put(wire, "registryAccess", registries);
        level = new StandIns.Place(wire, Level.OVERWORLD, registries.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(BuiltinDimensionTypes.OVERWORLD), levels);
        client.level = level;
        player = new LocalPlayer(client, level, wire, new StatsCounter(), new ClientRecipeBook(), false, false);
        client.player = player;
        client.cameraEntity = player;
        StandIns.Hands hands = Unsafes.allocate(StandIns.Hands.class);
        hands.sent = sent;
        client.gameMode = hands;
        mark("stage: level made");
    }

    private static void mark(String what) {
        System.out.printf("%s, %.1f s after the start%n", what, (System.currentTimeMillis() - java.lang.management.ManagementFactory.getRuntimeMXBean().getStartTime()) / 1000.0);
    }

    /** {@code ClientHooks.initClientHooks} without what the data generator start has already done (sprite sources, animation types). */
    private void hooks(Options options) throws Exception {
        Unsafes.putStatic(net.neoforged.neoforge.data.loading.DatagenModLoader.class, "runningDataGen", false);   // the client extensions are left out while it is set
        for (String manager : List.of("net.neoforged.neoforge.client.extensions.common.ClientExtensionsManager", "net.minecraft.client.gui.screens.MenuScreens"))
            invoke(manager, "init");
        ModLoader.postEvent(new RegisterClientReloadListenersEvent(resources));
        ModLoader.postEvent(new EntityRenderersEvent.RegisterLayerDefinitions());
        ModLoader.postEvent(new EntityRenderersEvent.RegisterRenderers());
        invoke("net.neoforged.neoforge.client.gui.ClientTooltipComponentManager", "init");
        ClientHooks.onRegisterKeyMappings(options);
        for (String manager : List.of("net.neoforged.neoforge.client.DimensionSpecialEffectsManager", "net.neoforged.neoforge.client.NamedRenderTypeManager",
                "net.neoforged.neoforge.client.ColorResolverManager", "net.neoforged.neoforge.client.ItemDecoratorHandler", "net.neoforged.neoforge.client.gui.map.MapDecorationRendererManager"))
            invoke(manager, "init");
    }

    private static void invoke(String type, String method) throws Exception {
        var found = Class.forName(type).getDeclaredMethod(method);
        found.setAccessible(true);
        found.invoke(null);
    }

    private void set(String field, Object value) { Unsafes.put(client, field, value); }

    private static void loadConfigs(Path directory) throws Exception {
        Files.createDirectories(directory);
        ConfigTracker.INSTANCE.loadConfigs(ModConfig.Type.CLIENT, directory);
        ConfigTracker.INSTANCE.loadConfigs(ModConfig.Type.COMMON, directory);
        ConfigTracker.INSTANCE.loadConfigs(ModConfig.Type.SERVER, directory);
    }

    /** An OpenGL context of its own, on a window that is never shown. */
    private static long context() {
        if (!GLFW.glfwInit()) throw new IllegalStateException("No OpenGL on this computer");
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        long window = GLFW.glfwCreateWindow(16, 16, "SI offline screen preview", 0L, 0L);
        if (window == 0L) throw new IllegalStateException("No OpenGL 3.2 context");
        GLFW.glfwMakeContextCurrent(window);
        RenderSystem.initRenderThread();
        GL.createCapabilities();
        RenderSystem.setupDefaultState(0, 0, 16, 16);
        return window;
    }

    /** The data packs of the game and the mods: registries (enchantments, biomes, ...), tags and recipes; no server is made. */
    private ReloadableServerResources data() throws Exception {
        List<PackResources> packs = new ArrayList<>();
        packs.add(ServerPacksSource.createVanillaPackSource());
        for (var file : ModList.get().getModFiles()) {
            if (file.getMods().getFirst().getModId().equals("minecraft")) continue;
            packs.add(ResourcePackLoader.createPackForMod(file).openPrimary(new PackLocationInfo("mod/" + file.getMods().getFirst().getModId(), Component.empty(), PackSource.BUILT_IN, java.util.Optional.empty())));
        }
        try (CloseableResourceManager data = new MultiPackResourceManager(PackType.SERVER_DATA, packs)) {
            LayeredRegistryAccess<RegistryLayer> layers = RegistryLayer.createRegistryAccess();
            RegistryAccess.Frozen world = RegistryDataLoader.load(data, layers.getAccessForLoading(RegistryLayer.WORLDGEN),
                net.neoforged.neoforge.registries.DataPackRegistriesHooks.getDataPackRegistries());
            LayeredRegistryAccess<RegistryLayer> all = layers.replaceFrom(RegistryLayer.WORLDGEN, world);
            registries = all.compositeAccess();
            var loading = ReloadableServerResources.loadResources(data, all, FeatureFlags.DEFAULT_FLAGS, Commands.CommandSelection.INTEGRATED, 2, net.minecraft.Util.backgroundExecutor(), tasks::add);
            while (!loading.isDone()) {
                Runnable task = tasks.poll();
                if (task != null) task.run(); else Thread.sleep(1);
            }
            ReloadableServerResources loaded = loading.get();
            loaded.updateRegistryTags();
            return loaded;
        }
    }

    /** The size of the picture in pixels and the scale of the interface. */
    void size(int width, int height, int scale) {
        Unsafes.put(window, "width", width);
        Unsafes.put(window, "height", height);
        Unsafes.put(window, "framebufferWidth", width);
        Unsafes.put(window, "framebufferHeight", height);
        window.setGuiScale(scale);
        if (client.gameRenderer != null) client.gameRenderer.resize(width, height);   // the blur behind a window keeps targets of its own, and the last one sets the viewport
        // the same object, as in the game: the blur of the background draws into the target that it was made with
        if (target != null && (target.width != width || target.height != height)) target.resize(width, height, false);
    }

    RenderTarget target() {
        if (target == null) {
            target = new TextureTarget(window.getWidth(), window.getHeight(), true, false);
            set("mainRenderTarget", target);
        }
        return target;
    }

    void language(String code) {
        languages.setSelected(code);
        languages.onResourceManagerReload(resources);
        ClientState.reloaded();   // the game reloads everything with the language; measured words go
    }

    void close() {
        if (target != null) target.destroyBuffers();
        GLFW.glfwDestroyWindow(context);
        GLFW.glfwTerminate();
    }
}
