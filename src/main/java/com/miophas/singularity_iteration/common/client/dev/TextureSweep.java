// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 0.1.11.409 (development only, not in the JAR): finds the purple-black squares. {@link #models} looks at every baked model of
 * the mod (each block state, each item, each extra model) for the missing sprite; {@link #textures} lists the textures the
 * game tried to load from a file and fell back to the missing texture for (armour, block entity renderers, screens, GeckoLib),
 * after the scene "texture_sweep" or the screen gallery has drawn everything once.
 */
public final class TextureSweep {
    private TextureSweep() {}

    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/texture-sweep");
    private static final String MOD = "mio_icif";
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private static boolean missing(TextureAtlasSprite sprite) {
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    /** What a baked model shows as the missing sprite: "particle" and/or the sides with a missing quad. */
    private static String look(BakedModel model, BlockState state) {
        return look(model, state, true);
    }

    /** As above; the render passes of a composite item have no particle of their own (the item's top model has it). */
    private static String look(BakedModel model, BlockState state, boolean particle) {
        var where = new TreeSet<String>();
        try {
            if (particle && missing(model.getParticleIcon(ModelData.EMPTY))) where.add("particle");
            for (Direction side : SIDES) {
                List<BakedQuad> quads = model.getQuads(state, side, RandomSource.create(42L), ModelData.EMPTY, null);
                for (BakedQuad q : quads)
                    if (missing(q.getSprite())) { where.add(side == null ? "inside" : side.getSerializedName()); break; }
            }
        } catch (RuntimeException e) {
            where.add("throws " + e);
        }
        return String.join(",", where);
    }

    /** Every baked model of the mod that is the missing model or shows the missing sprite. */
    public static List<String> models() {
        Minecraft mc = Minecraft.getInstance();
        ModelManager manager = mc.getModelManager();
        BakedModel missingModel = manager.getMissingModel();
        var out = new TreeSet<String>();
        int states = 0, items = 0, extra = 0;
        for (var block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(MOD)) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                states++;
                BakedModel model = manager.getBlockModelShaper().getBlockModel(state);
                if (model == missingModel) { out.add("block state with no model: " + state); continue; }
                String bad = look(model, state);
                if (!bad.isEmpty()) out.add("block " + state + " -> " + bad);
            }
        }
        for (var item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(MOD)) continue;
            items++;
            ItemStack stack = new ItemStack(item);
            BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
            if (model == missingModel) { out.add("item with no model: " + id); continue; }
            if (missing(model.getParticleIcon(ModelData.EMPTY))) out.add("item " + id + " -> particle");
            for (BakedModel pass : model.getRenderPasses(stack, true)) {
                String bad = look(pass, null, false);
                if (!bad.isEmpty()) out.add("item " + id + " -> " + bad);
            }
        }
        // every baked model of the mod, the extra ones (block entity parts, connected pieces) included
        for (Map.Entry<ModelResourceLocation, BakedModel> e : baked(manager).entrySet()) {
            if (!e.getKey().id().getNamespace().equals(MOD)) continue;
            extra++;
            if (e.getValue() == missingModel) { out.add("model is the missing model: " + e.getKey()); continue; }
            String bad = look(e.getValue(), null);
            if (!bad.isEmpty()) out.add("model " + e.getKey() + " -> " + bad);
        }
        LOG.info("[texsweep] looked at {} block states, {} items, {} baked models", states, items, extra);
        return new ArrayList<>(out);
    }

    @SuppressWarnings("unchecked")
    private static Map<ModelResourceLocation, BakedModel> baked(ModelManager manager) {
        try {
            Field f = ModelManager.class.getDeclaredField("bakedRegistry");
            f.setAccessible(true);
            return (Map<ModelResourceLocation, BakedModel>) f.get(manager);
        } catch (ReflectiveOperationException e) {
            LOG.warn("[texsweep] no baked model registry", e);
            return Map.of();
        }
    }

    /** The texture files of any mod the game asked for and did not find (each is drawn as the missing texture). */
    @SuppressWarnings("unchecked")
    public static List<String> textures() {
        var out = new TreeSet<String>();
        try {
            Field f = TextureManager.class.getDeclaredField("byPath");
            f.setAccessible(true);
            var byPath = (Map<ResourceLocation, AbstractTexture>) f.get(Minecraft.getInstance().getTextureManager());
            AbstractTexture fallback = MissingTextureAtlasSprite.getTexture();
            for (var e : byPath.entrySet())
                if (e.getValue() == fallback && !e.getKey().equals(MissingTextureAtlasSprite.getLocation())) out.add(e.getKey().toString());
        } catch (ReflectiveOperationException e) {
            LOG.warn("[texsweep] no texture table", e);
        }
        return new ArrayList<>(out);
    }

    /** Writes both lists to {@code out}/texture_sweep.txt and the log. */
    public static void report(String out) {
        List<String> models = models(), textures = textures();
        var lines = new ArrayList<String>();
        lines.add("# models showing the missing sprite: " + models.size());
        lines.addAll(models);
        lines.add("# texture files not found: " + textures.size());
        lines.addAll(textures);
        for (String line : lines) LOG.info("[texsweep] {}", line);
        try {
            Files.write(Path.of(out, "texture_sweep.txt"), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("[texsweep] could not write the report", e);
        }
    }

    /** Draws every item of the mod, a page each frame, so that item renderers load their textures. */
    public static final class ItemWall extends Screen {
        private final List<ItemStack> stacks = new ArrayList<>();
        private int page;

        public ItemWall() {
            super(Component.literal("texture sweep"));
            for (var item : BuiltInRegistries.ITEM)
                if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(MOD)) stacks.add(new ItemStack(item));
        }

        public boolean done() { return page * perPage() >= stacks.size(); }

        private int perPage() { return Math.max(1, (width / 18) * (height / 18)); }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int cols = Math.max(1, width / 18), from = page * perPage();
            for (int i = from; i < Math.min(stacks.size(), from + perPage()); i++) {
                int k = i - from, x = (k % cols) * 18 + 1, y = (k / cols) * 18 + 1;
                g.renderItem(stacks.get(i), x, y);
                g.renderItemDecorations(font, stacks.get(i), x, y);
            }
            if (!done()) page++;
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
