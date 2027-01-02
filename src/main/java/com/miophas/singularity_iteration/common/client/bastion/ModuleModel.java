// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.bastion;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.build.Gleam;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Slices;
import com.miophas.singularity_iteration.common.bastion.view.Lamps;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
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
 * 0.1.11.470 (BASTION): the model of what a base is built of ({@code "loader": "mio_icif:bastion"}). {@code "module"}: the name of a {@link Kit.Kind}, whose form lies in
 * {@code bastion/<name>.arms}. {@code "layer"}: solid, cutout or glass.
 *
 * <p>Everything lies in the mesh of its section. While that is built, {@link SectionLight} says what the lamps around do to each corner, and the answer goes into the quads as a
 * level of light and a colour: no shader, no second pass, nothing to compute while one plays.
 */
public final class ModuleModel {
    private ModuleModel() { }

    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "bastion");
    private static final ModelProperty<Quads> LIT = new ModelProperty<>();
    private static final Map<String, Optional<Form>> FORMS = ClientState.perReload(new ConcurrentHashMap<>());
    private static final Map<Kit.Layout, Slices> SLICES = ClientState.perReload(new ConcurrentHashMap<>());
    private static final int STRIDE = 8;

    private record Form(ArmsModel model, byte[] open) { }

    /** For each side of the block (6: none) what is drawn there, and the same for glass. Modules leave out what is hidden themselves and name no side: the game would compare plates. */
    private record Quads(List<BakedQuad>[] body, List<BakedQuad>[] glass) {
        @SuppressWarnings("unchecked")
        Quads() {
            this(new List[7], new List[7]);
            for (int i = 0; i < 7; i++) { body[i] = new ArrayList<>(); glass[i] = new ArrayList<>(); }
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() { }

        @SubscribeEvent
        static void loaders(ModelEvent.RegisterGeometryLoaders event) {
            event.register(LOADER, Loader.INSTANCE);
        }
    }

    enum Loader implements IGeometryLoader<Geometry> {
        INSTANCE;

        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) {
            return new Geometry(Kit.of(GsonHelper.getAsString(json, "module")), GsonHelper.getAsString(json, "layer", "solid"));
        }
    }

    record Geometry(Kit.Kind kind, String layer) implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            return new Baked(kind, layer, sprites.apply(context.getMaterial("particle")), context.getTransforms(), overrides);
        }
    }

    private static Optional<Form> form(Kit.Kind kind) {
        return FORMS.computeIfAbsent(kind.name(), n -> {
            String at = "bastion/" + n;
            try (InputStream m = Minecraft.getInstance().getResourceManager().open(id(at + ".arms")); InputStream o = Minecraft.getInstance().getResourceManager().open(id(at + ".open"))) {
                return Optional.of(new Form(ArmsModel.read(new BufferedInputStream(m)), o.readAllBytes()));
            } catch (Exception e) {
                Singularity_Iteration.LOGGER.error("The module {} cannot be read; its place stays empty", n, e);
                return Optional.empty();
            }
        });
    }

    /** The model of a module, for what moves in it ({@link LiveModule}); null: its file cannot be read. */
    @Nullable
    static ArmsModel model(Kit.Kind kind) { return form(kind).map(Form::model).orElse(null); }

    /** How open each corner lies: four bytes for each face in the order of the file. */
    static byte[] open(Kit.Kind kind) { return form(kind).map(Form::open).orElse(new byte[0]); }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }

    /** A module in one turn, cut along its cells; null: its file cannot be read. */
    @Nullable
    static Slices slices(Kit.Kind kind, Kit.Layout layout) {
        Slices s = SLICES.get(layout);
        if (s != null) return s;
        Form f = form(kind).orElse(null);
        return f == null ? null : SLICES.computeIfAbsent(layout, l -> Slices.of(f.model, f.open, l));
    }

    // ------------------------------------------------------------------------------------------- quads
    private static void corner(int[] to, int k, float x, float y, float z, TextureAtlasSprite sprite, float u, float v, int color, int light, float nx, float ny, float nz) {
        int o = k * STRIDE;
        to[o] = Float.floatToRawIntBits(x);
        to[o + 1] = Float.floatToRawIntBits(y);
        to[o + 2] = Float.floatToRawIntBits(z);
        to[o + 3] = color;
        to[o + 4] = Float.floatToRawIntBits(sprite.getU(u));
        to[o + 5] = Float.floatToRawIntBits(sprite.getV(v));
        to[o + 6] = light;
        to[o + 7] = (Math.round(nx * 127) & 255) | (Math.round(ny * 127) & 255) << 8 | (Math.round(nz * 127) & 255) << 16;
    }

    /** What {@link Gleam} says, as a colour (the lowest byte is red) and as a place on the light map, which takes sixteenths of a level. */
    private static int color(float[] l, int alpha) { return alpha << 24 | Math.round(l[2] * 255) << 16 | Math.round(l[1] * 255) << 8 | Math.round(l[0] * 255); }
    private static int light(float[] l) { return Math.round(l[3] * 16) | Math.round(l[4] * 16) << 16; }
    private static final int GLASS = 0x6B;

    private static final class Baked implements IDynamicBakedModel {
        private final Kit.Kind kind;
        private final ChunkRenderTypeSet layers;
        private final RenderType body;
        private final TextureAtlasSprite sprite;
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;
        private final Map<Integer, Quads> plain = new ConcurrentHashMap<>();
        private volatile List<BakedQuad> item;

        Baked(Kit.Kind kind, String layer, TextureAtlasSprite sprite, ItemTransforms transforms, ItemOverrides overrides) {
            this.kind = kind;
            this.sprite = sprite;
            this.transforms = transforms;
            this.overrides = overrides;
            body = layer.equals("cutout") ? RenderType.cutoutMipped() : RenderType.solid();
            layers = layer.equals("glass") ? ChunkRenderTypeSet.of(body, RenderType.translucent()) : ChunkRenderTypeSet.of(body);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            SectionLight here = SectionLight.of(level, pos, state);
            float[] l = new float[5];
            int x = here.x(pos), y = here.y(pos), z = here.z(pos);
            int block = level.getBrightness(LightLayer.BLOCK, pos), sky = level.getBrightness(LightLayer.SKY, pos);
            int[] sideBlock = new int[6], sideSky = new int[6];
            boolean[] hidden = new boolean[6];
            for (Direction d : Direction.values()) {
                BlockPos n = pos.relative(d);
                int i = d.get3DDataValue();
                sideBlock[i] = Math.max(block, level.getBrightness(LightLayer.BLOCK, n));
                sideSky[i] = Math.max(sky, level.getBrightness(LightLayer.SKY, n));
                hidden[i] = level.getBlockState(n).isSolidRender(level, n);
            }
            Shade shade = (px, py, pz, nx, ny, nz, open, out) -> {
                int i = Direction.getNearest(nx, ny, nz).get3DDataValue();
                here.gleam().at(x + px, y + py, z + pz, nx, ny, nz, open, sideBlock[i], sideSky[i], out);
            };
            Quads q = module(state, hidden, shade, Lamps.face(here.burns(pos)), l);
            return q == null ? data : data.derive().with(LIT, q).build();
        }

        private interface Shade { void at(float x, float y, float z, float nx, float ny, float nz, float open, float[] out); }

        private static final Shade DAYLIGHT = (x, y, z, nx, ny, nz, open, out) -> {      // nobody asked for a place: the sides of a block as the game shades them
            out[0] = out[1] = out[2] = (nx * nx * .6F + nz * nz * .8F + (ny > 0 ? ny * ny : ny * ny * .5F)) * (.5F + .5F * open);
            out[3] = out[4] = 0;
        };

        @Nullable
        private Quads module(BlockState state, boolean[] hidden, Shade shade, float burns, float[] l) {
            if (!(state.getBlock() instanceof BastionModuleBlock b)) return null;
            Slices slices = slices(kind, b.layout(state));
            if (slices == null) return null;
            Quads out = new Quads();
            for (Slices.Face f : slices.parts[b.part(state)]) {
                if (f.side() >= 0 && hidden[f.side()]) continue;
                int[] to = new int[4 * STRIDE];
                for (int k = 0; k < 4; k++) {
                    int o = k * Slices.CORNER;
                    float[] v = f.v();
                    if (f.glow()) { Gleam.lamp(kind.colour(), l); for (int c = 0; c < 3; c++) l[c] *= burns; } else shade.at(v[o], v[o + 1], v[o + 2], f.nx(), f.ny(), f.nz(), v[o + 5], l);
                    corner(to, k, v[o], v[o + 1], v[o + 2], sprite, v[o + 3], v[o + 4], color(l, f.glass() ? GLASS : 255), light(l), f.nx(), f.ny(), f.nz());
                }
                (f.glass() ? out.glass : out.body)[6].add(new BakedQuad(to, -1, Direction.getNearest(f.nx(), f.ny(), f.nz()), sprite, false, false));
            }
            return out;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            if (state == null) return side == null ? item() : List.of();
            Quads q = data.get(LIT);
            if (q == null) q = plain.computeIfAbsent(((BastionModuleBlock) state.getBlock()).layout(state).turn() << 8 | ((BastionModuleBlock) state.getBlock()).part(state), k -> still(state));
            int s = side == null ? 6 : side.get3DDataValue();
            if (layer == null) { List<BakedQuad> all = new ArrayList<>(q.body[s]); all.addAll(q.glass[s]); return all; }
            return layer == RenderType.translucent() ? q.glass[s] : layer == body ? q.body[s] : List.of();
        }

        private Quads still(BlockState state) {
            Quads q = module(state, new boolean[6], DAYLIGHT, 1, new float[5]);
            return q == null ? new Quads() : q;
        }

        /** The whole module, small enough for a slot, its front where a block has it. */
        private List<BakedQuad> item() {
            List<BakedQuad> q = item;
            if (q != null) return q;
            q = new ArrayList<>();
            Kit.Layout l = Kit.layout(kind, kind.turns() / 2);
            Form form = form(kind).orElse(null);
            Slices slices = form == null ? null : Slices.of(form.model, form.open, l, true);
            float size = kind.slot();
            if (slices != null) for (int p = 0; p < slices.parts.length; p++) for (Slices.Face f : slices.parts[p]) {
                int[] to = new int[4 * STRIDE], c = l.cells()[p];
                for (int k = 0; k < 4; k++) {
                    int o = k * Slices.CORNER;
                    float[] v = f.v();
                    corner(to, k, .5F + (v[o] + c[0] - l.cx()) * size, .5F + (v[o + 1] + c[1] - kind.h() / 2F) * size, .5F + (v[o + 2] + c[2] - l.cz()) * size, sprite, v[o + 3], v[o + 4], -1,
                        f.glow() ? LightTexture.FULL_BRIGHT : 0, f.nx(), f.ny(), f.nz());
                }
                q.add(new BakedQuad(to, -1, Direction.getNearest(f.nx(), f.ny(), f.nz()), sprite, true));
            }
            return item = q;
        }

        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) { return layers; }
        @Override public boolean useAmbientOcclusion() { return false; }
        @Override public boolean isGui3d() { return true; }
        @Override public boolean usesBlockLight() { return true; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return sprite; }
        @Override public ItemTransforms getTransforms() { return transforms; }
        @Override public ItemOverrides getOverrides() { return overrides; }
    }
}
