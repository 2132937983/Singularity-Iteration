// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.block.Cubes;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Face;
import com.miophas.singularity_iteration.common.bastion.cube.Skin;
import com.miophas.singularity_iteration.common.bastion.view.Lamps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.488 (BASTION IV): the model of every block of a base ({@code "loader": "mio_icif:cube"}, {@code "cube"}: what it is). There is no form in any file: {@link Skin} makes it for the
 * place where the block stands, while its section is meshed, and {@link Gleam} writes the light of the lamps into it. One picture for all of them.
 */
public final class CubeModel {
    private CubeModel() { }

    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "cube");
    private static final ModelProperty<Quads> HERE = new ModelProperty<>();
    private static final int STRIDE = 8, GLASS = 0x48;

    private record Quads(List<BakedQuad> body, List<BakedQuad> glass) { }

    /** What it is as an item: its front where the slot shows it. */
    private static int cell(String name) {
        return switch (name) {
            case "frame" -> Cell.FRAME;
            case "deck" -> Cell.DECK;
            case "pane" -> Cell.GLASS;
            case "light" -> Cell.of(Cell.LAMP, Cell.NORTH);
            case "drive" -> Cell.of(Cell.DRIVE, Cell.NORTH);
            case "bay" -> Cell.of(Cell.BAY, Cell.UP);
            case "rack" -> Cell.of(Cell.RACK, Cell.NORTH);
            case "units" -> Cell.UNIT;
            case "core" -> Cell.of(Cell.CORE, Cell.NORTH);
            default -> Cell.SHELL;
        };
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() { }

        @SubscribeEvent
        static void loaders(ModelEvent.RegisterGeometryLoaders event) { event.register(LOADER, Loader.INSTANCE); }
    }

    enum Loader implements IGeometryLoader<Geometry> {
        INSTANCE;

        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) { return new Geometry(cell(GsonHelper.getAsString(json, "cube"))); }
    }

    record Geometry(int cell) implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            return new Baked(cell, sprites.apply(context.getMaterial("all")), sprites.apply(context.getMaterial("particle")), context.getTransforms(), overrides);
        }
    }

    /** What light a corner has: {@code out} as {@link Gleam} leaves it. */
    private interface Shade { void at(float x, float y, float z, int side, float open, float[] out); }

    private static final Shade DAYLIGHT = (x, y, z, side, open, out) -> {
        out[0] = out[1] = out[2] = (side < 2 ? side == 1 ? 1 : .5F : side < 4 ? .8F : .6F) * (.5F + .5F * open);
        out[3] = out[4] = 0;
    }, WHITE = (x, y, z, side, open, out) -> { out[0] = out[1] = out[2] = .55F + .45F * open; out[3] = out[4] = 0; };      // a slot shades it itself

    /** What {@link Gleam} says of a corner, as a mesh wants it. */
    static int colour(float[] l, int alpha) { return alpha << 24 | Math.round(l[2] * 255) << 16 | Math.round(l[1] * 255) << 8 | Math.round(l[0] * 255); }
    static int light(float[] l) { return Math.round(l[3] * 16) | Math.round(l[4] * 16) << 16; }

    /** It goes from the place of {@code pos} to its own corner. bx: where the corner of the block is in the faces. */
    private static BakedQuad quad(Face f, float bx, float by, float bz, TextureAtlasSprite sprite, Shade shade, float burns, float[] l) {
        int[] to = new int[4 * STRIDE];
        Direction d = Direction.from3DDataValue(f.side());
        int normal = (d.getStepX() * 127 & 255) | (d.getStepY() * 127 & 255) << 8 | (d.getStepZ() * 127 & 255) << 16;
        boolean lit = f.what() == Face.LIT, clear = f.what() == Face.CLEAR;
        for (int k = 0; k < 4; k++) {
            float x = f.p()[k * 3] - bx, y = f.p()[k * 3 + 1] - by, z = f.p()[k * 3 + 2] - bz, open = f.open()[k];
            if (lit) { l[0] = l[1] = l[2] = burns; l[3] = l[4] = 15; }
            else {
                shade.at(x, y, z, f.side(), Math.min(1, open), l);
                if (open > 1) Gleam.own((open - 1) * burns, l);
            }
            int o = k * STRIDE;
            to[o] = Float.floatToRawIntBits(x);
            to[o + 1] = Float.floatToRawIntBits(y);
            to[o + 2] = Float.floatToRawIntBits(z);
            to[o + 3] = colour(l, clear ? GLASS : 255);
            to[o + 4] = Float.floatToRawIntBits(sprite.getU(f.uv()[k * 2]));
            to[o + 5] = Float.floatToRawIntBits(sprite.getV(f.uv()[k * 2 + 1]));
            to[o + 6] = light(l);
            to[o + 7] = normal;
        }
        return new BakedQuad(to, -1, d, sprite, false, false);
    }

    private static Quads quads(List<Face> faces, float bx, float by, float bz, TextureAtlasSprite sprite, Shade shade, float burns) {
        List<BakedQuad> body = new ArrayList<>(faces.size()), glass = new ArrayList<>(0);
        float[] l = new float[5];
        for (Face f : faces) (f.what() == Face.CLEAR ? glass : body).add(quad(f, bx, by, bz, sprite, shade, burns, l));
        return new Quads(body, glass);
    }

    /** One block with nothing round it. */
    private static List<Face> alone(int cell) {
        List<Face> out = new ArrayList<>();
        new Skin((x, y, z) -> x == 0 && y == 0 && z == 0 ? cell : Cell.AIR, out::add).draw(0, 0, 0);
        return out;
    }

    private static final class Baked implements IDynamicBakedModel {
        private final int cell;
        private final ChunkRenderTypeSet layers;
        private final TextureAtlasSprite sprite, particle;
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;
        private final Map<Integer, Quads> plain = new ConcurrentHashMap<>();
        private volatile List<BakedQuad> item;

        Baked(int cell, TextureAtlasSprite sprite, TextureAtlasSprite particle, ItemTransforms transforms, ItemOverrides overrides) {
            this.cell = cell;
            this.sprite = sprite;
            this.particle = particle;
            this.transforms = transforms;
            this.overrides = overrides;
            layers = Cell.what(cell) == Cell.GLASS ? ChunkRenderTypeSet.of(RenderType.solid(), RenderType.translucent()) : ChunkRenderTypeSet.of(RenderType.solid());
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            SectionLight here = SectionLight.of(level, pos, state);
            List<Face> faces = here.faces(pos);
            int x = here.x(pos), y = here.y(pos), z = here.z(pos), block = level.getBrightness(LightLayer.BLOCK, pos), sky = level.getBrightness(LightLayer.SKY, pos);
            int[] sideBlock = new int[6], sideSky = new int[6];
            for (Direction d : Direction.values()) {
                BlockPos n = pos.relative(d);
                sideBlock[d.get3DDataValue()] = Math.max(block, level.getBrightness(LightLayer.BLOCK, n));
                sideSky[d.get3DDataValue()] = Math.max(sky, level.getBrightness(LightLayer.SKY, n));
            }
            Shade shade = (px, py, pz, side, open, out) ->
                here.gleam().at(x + px, y + py, z + pz, Cell.step(side, 0), Cell.step(side, 1), Cell.step(side, 2), open, sideBlock[side], sideSky[side], out);
            return data.derive().with(HERE, quads(faces, here.skinX(pos), here.skinY(pos), here.skinZ(pos), sprite, shade, Lamps.face(here.burns(pos)))).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            if (side != null) return List.of();      // what is hidden is left out already
            if (state == null) return item();
            Quads q = data.get(HERE);
            if (q == null) q = plain.computeIfAbsent(Cubes.cell(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state), c -> quads(alone(c), 0, 0, 0, sprite, DAYLIGHT, 1));
            if (layer == null) { List<BakedQuad> all = new ArrayList<>(q.body); all.addAll(q.glass); return all; }
            return layer == RenderType.translucent() ? q.glass : layer == RenderType.solid() ? q.body : List.of();
        }

        private List<BakedQuad> item() {
            List<BakedQuad> q = item;
            if (q != null) return q;
            q = new ArrayList<>();
            Quads all = quads(alone(cell), 0, 0, 0, sprite, WHITE, 1);
            for (BakedQuad b : all.body) { glows(b); q.add(new BakedQuad(b.getVertices(), -1, b.getDirection(), sprite, true)); }
            q.addAll(all.glass);
            return item = q;
        }

        private static void glows(BakedQuad b) { int[] v = b.getVertices(); for (int k = 0; k < 4; k++) v[k * STRIDE + 6] = v[k * STRIDE + 6] >= 240 << 16 ? LightTexture.FULL_BRIGHT : 0; }

        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) { return layers; }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean isGui3d() { return true; }
        @Override public boolean usesBlockLight() { return true; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return particle; }
        @Override public ItemTransforms getTransforms() { return transforms; }
        @Override public ItemOverrides getOverrides() { return overrides; }
    }
}
