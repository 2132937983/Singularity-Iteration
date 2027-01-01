// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.ConnectedFaces;
import com.miophas.singularity_iteration.common.client.machine.rig.RigBody;
import com.miophas.singularity_iteration.common.client.machine.rig.RigDef;
import com.miophas.singularity_iteration.common.client.machine.rig.RigMesh;
import com.miophas.singularity_iteration.common.client.render.ConnectedModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.456 (PROJECT GENESIS): the model of a machine with a working mechanism ({@code "loader": "mio_icif:machine"}, written by
 * {@code tools/forge}). The file holds the ordinary elements of the body and a {@code "rig"}: the parts that move, each with its own
 * elements, and what moves them.
 *
 * <p>The parts are baked into the chunk mesh too, as they stand at rest. A machine that stands, or that is too far away to see it
 * move, is thus nothing but part of its chunk and costs what any block costs. Only while {@link MachineStage} moves a machine are its
 * parts left out here and drawn by it.
 *
 * <p>Blocks that stand in one bank share one casing: faces with the texture {@code #joint} take the picture without the edges toward the
 * blocks they are linked to (the {@code north} .. {@code down} properties of the state). {@code "joint"} names the two rows of
 * pictures, {@code <name>_side_<edges>} and {@code <name>_top_<edges>}; the edges that are open are 1 top, 2 right, 4 bottom, 8 left.
 *
 * <p>The inside of a recess and the parts are drawn in a layer of their own without smooth lighting: they get the light of the space in
 * front of the machine. (Smooth lighting would ask the blocks beside it, and a machine in a row would be black inside.)
 */
public final class MachineModel {
    private MachineModel() {}

    public static final ResourceLocation LOADER = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "machine");
    /** The texture name that only the model of the running machine has. */
    private static final String RUNNING = "running";
    /** Set while {@link MachineStage} draws the parts. */
    private static final ModelProperty<Boolean> MOVED = new ModelProperty<>();
    private static final ModelData IS_MOVED = ModelData.builder().with(MOVED, true).build();
    private static final RenderType BODY = RenderType.solid(), INSIDE = RenderType.cutout();
    private static final ChunkRenderTypeSet LAYERS = ChunkRenderTypeSet.of(BODY, INSIDE);

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void loaders(ModelEvent.RegisterGeometryLoaders event) { event.register(LOADER, Loader.INSTANCE); }
    }

    public enum Loader implements IGeometryLoader<Geometry> {
        INSTANCE;

        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
            RigDef rig = RigDef.parse(GsonHelper.getAsJsonObject(json, "rig", null));
            List<List<Piece>> parts = new ArrayList<>();
            for (RigDef.Part part : rig.parts()) parts.add(elements(part.elements(), context));
            return new Geometry(elements(GsonHelper.getAsJsonArray(json, "elements"), context), rig, parts, GsonHelper.getAsString(json, "joint", ""));
        }

        private static List<Piece> elements(Iterable<JsonElement> json, JsonDeserializationContext context) {
            List<Piece> out = new ArrayList<>();
            for (JsonElement e : json) out.add(new Piece(context.deserialize(e, BlockElement.class), GsonHelper.getAsFloat(e.getAsJsonObject(), "turn", 0)));
            return out;
        }
    }

    /**
     * An element of the file. 0.1.11.461: {@code "turn"} turns it, on top of its own {@code "rotation"}, by any angle (degrees) about the
     * upright line through the middle of the block: round rings are made of such pieces. Only for blocks that stand upright.
     */
    private record Piece(BlockElement box, float turn) {
        /** The turned face, lit as its own slope is. */
        BakedQuad turned(BakedQuad quad) {
            int[] v = quad.getVertices().clone();
            int size = v.length / 4;
            float c = Mth.cos(turn * Mth.DEG_TO_RAD), s = Mth.sin(turn * Mth.DEG_TO_RAD);
            Vector3f[] at = new Vector3f[4];
            for (int k = 0; k < 4; k++) {
                float x = Float.intBitsToFloat(v[k * size]) - 0.5f, z = Float.intBitsToFloat(v[k * size + 2]) - 0.5f;
                at[k] = new Vector3f(0.5f + c * x + s * z, Float.intBitsToFloat(v[k * size + 1]), 0.5f - s * x + c * z);
            }
            Vector3f n = new Vector3f(at[2]).sub(at[0]).cross(new Vector3f(at[3]).sub(at[1])).normalize();
            int shade = Math.round(RigMesh.shade(n.x, n.y, n.z) * 255);
            for (int k = 0; k < 4; k++) {
                v[k * size] = Float.floatToRawIntBits(at[k].x);
                v[k * size + 2] = Float.floatToRawIntBits(at[k].z);
                v[k * size + 3] = 0xFF000000 | shade << 16 | shade << 8 | shade;
                v[k * size + 7] = (Math.round(n.x * 127) & 255) | (Math.round(n.y * 127) & 255) << 8 | (Math.round(n.z * 127) & 255) << 16;
            }
            return new BakedQuad(v, quad.getTintIndex(), Direction.getNearest(n.x, n.y, n.z), quad.getSprite(), false, quad.hasAmbientOcclusion());
        }
    }

    /** One for all facings, and for the running model too, which is a child of the resting one with other textures. */
    public static final class Geometry implements IUnbakedGeometry<Geometry> {
        private static final FaceBakery BAKERY = new FaceBakery();
        private final List<Piece> body;
        private final RigDef rig;
        private final List<List<Piece>> parts;
        private final String joint;
        private RigMesh[] meshes;

        Geometry(List<Piece> body, RigDef rig, List<List<Piece>> parts, String joint) {
            this.body = body;
            this.rig = rig;
            this.parts = parts;
            this.joint = joint;
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
            Matrix4f turn = state.getRotation().getMatrix();
            List<BakedQuad>[] outside = lists(), inside = lists(), still = lists();
            List<Joint> joints = new ArrayList<>();
            for (Piece piece : body)
                for (var f : piece.box.faces.entrySet()) {
                    BlockElement e = piece.box;
                    BlockElementFace face = f.getValue();
                    Direction cull = face.cullForDirection() == null ? null : Direction.rotate(turn, face.cullForDirection());
                    if (face.texture().equals("#joint")) {
                        joints.add(joint(sprites, e, f.getKey(), face, state, slot(cull)));
                        continue;
                    }
                    (cull != null && atEdge(e, f.getKey()) ? outside : inside)[slot(cull)].add(quad(context, sprites, piece, f.getKey(), face, state));
                }
            synchronized (this) {
                if (meshes == null) meshes = meshes(context, sprites);
            }
            float[] orient = {turn.m00(), turn.m10(), turn.m20(), 0, turn.m01(), turn.m11(), turn.m21(), 0, turn.m02(), turn.m12(), turn.m22(), 0};
            for (int r = 0; r < 3; r++) orient[r * 4 + 3] = 0.5f - 0.5f * (orient[r * 4] + orient[r * 4 + 1] + orient[r * 4 + 2]);
            Direction[] sides = new Direction[meshes.length];
            RigBody pose = RigBody.still(rig, context.hasMaterial(RUNNING));
            for (int i = 0; i < meshes.length; i++) {
                RigDef.Part part = rig.parts().get(i);
                sides[i] = part.side() < 0 ? null : Direction.rotate(turn, Direction.from3DDataValue(part.side()));
                if (part.still() && pose.shows(part, true)) rest(part, meshes[i], pose, orient, sprite(context, sprites, i), still[slot(sides[i])]);
            }
            return new Baked(context, overrides, sprites.apply(context.getMaterial("particle")), rig, meshes, orient, sides, outside, inside, still, joints);
        }

        private Joint joint(Function<Material, TextureAtlasSprite> sprites, BlockElement e, Direction d, BlockElementFace face, ModelState state, int slot) {
            BakedQuad[] quads = new BakedQuad[16];
            String name = joint + (d.getAxis() == Direction.Axis.Y ? "_top_" : "_side_");
            for (int i = 0; i < 16; i++)
                quads[i] = soft(BAKERY.bakeQuad(e.from, e.to, face, sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, ResourceLocation.parse(name + i))), d, state, e.rotation, e.shade));
            Direction[] around = ConnectedModel.AROUND[d.ordinal()];
            Matrix4f turn = state.getRotation().getMatrix();
            return new Joint(slot, new Direction[] {Direction.rotate(turn, around[0]), Direction.rotate(turn, around[3]), Direction.rotate(turn, around[1]), Direction.rotate(turn, around[2])}, quads);
        }

        private static BakedQuad quad(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, Piece piece, Direction d, BlockElementFace face, ModelState state) {
            BlockElement e = piece.box;
            BakedQuad quad = BAKERY.bakeQuad(e.from, e.to, face, sprites.apply(context.getMaterial(face.texture())), d, state, e.rotation, e.shade);
            return piece.turn == 0 ? soft(quad) : piece.turned(quad);
        }

        private static boolean atEdge(BlockElement e, Direction d) {
            float at = switch (d) {
                case DOWN -> e.from.y();
                case UP -> 16 - e.to.y();
                case NORTH -> e.from.z();
                case SOUTH -> 16 - e.to.z();
                case WEST -> e.from.x();
                case EAST -> 16 - e.to.x();
            };
            return at <= 0;
        }

        private TextureAtlasSprite sprite(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, int part) {
            for (Piece e : parts.get(part)) for (var face : e.box.faces.values()) return sprites.apply(context.getMaterial(face.texture()));
            return sprites.apply(context.getMaterial("particle"));
        }

        private RigMesh[] meshes(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites) {
            RigMesh[] out = new RigMesh[parts.size()];
            for (int p = 0; p < out.length; p++) {
                List<BakedQuad> quads = new ArrayList<>();
                for (Piece e : parts.get(p)) for (var f : e.box.faces.entrySet()) quads.add(quad(context, sprites, e, f.getKey(), f.getValue(), BlockModelRotation.X0_Y0));
                float[] place = new float[quads.size() * 12], texture = new float[quads.size() * 8], normal = new float[quads.size() * 3];
                Vector3f a = new Vector3f(), b = new Vector3f();
                for (int q = 0; q < quads.size(); q++) {
                    int[] v = quads.get(q).getVertices();
                    int size = v.length / 4;
                    for (int k = 0; k < 4; k++) {
                        for (int i = 0; i < 3; i++) place[(q * 4 + k) * 3 + i] = Float.intBitsToFloat(v[k * size + i]);
                        for (int i = 0; i < 2; i++) texture[(q * 4 + k) * 2 + i] = Float.intBitsToFloat(v[k * size + 4 + i]);
                    }
                    int o = q * 12;
                    a.set(place[o + 6] - place[o], place[o + 7] - place[o + 1], place[o + 8] - place[o + 2]);
                    b.set(place[o + 9] - place[o + 3], place[o + 10] - place[o + 4], place[o + 11] - place[o + 5]);
                    a.cross(b).normalize();
                    normal[q * 3] = a.x;
                    normal[q * 3 + 1] = a.y;
                    normal[q * 3 + 2] = a.z;
                }
                out[p] = new RigMesh(place, texture, normal);
            }
            return out;
        }

        /** The part as it stands in the chunk mesh, written by the same code that moves it. */
        private static void rest(RigDef.Part part, RigMesh mesh, RigBody pose, float[] orient, TextureAtlasSprite sprite, List<BakedQuad> into) {
            float[] m = new float[12], light = new float[4];
            pose.pose(part, m);
            RigMesh.compose(orient, m);
            pose.light(part, light);
            int[][] vertices = {new int[32]};
            int[] corner = {0};
            var glow = light[3] > 0 ? QuadTransformers.applyingLightmap(Math.round(light[3] * 15), light[3] >= 0.95f ? 15 : 0) : null;
            mesh.write(m, light, (x, y, z, u, v, color, nx, ny, nz) -> {
                int[] to = vertices[0];
                int o = corner[0] * 8;
                to[o] = Float.floatToRawIntBits(x);
                to[o + 1] = Float.floatToRawIntBits(y);
                to[o + 2] = Float.floatToRawIntBits(z);
                to[o + 3] = QuadTransformers.toABGR(color);
                to[o + 4] = Float.floatToRawIntBits(u);
                to[o + 5] = Float.floatToRawIntBits(v);
                to[o + 7] = (Math.round(nx * 127) & 255) | (Math.round(ny * 127) & 255) << 8 | (Math.round(nz * 127) & 255) << 16;
                if (++corner[0] < 4) return;
                BakedQuad quad = new BakedQuad(to, -1, Direction.getNearest(nx, ny, nz), sprite, false, false);
                if (glow != null) glow.processInPlace(quad);
                into.add(quad);
                vertices[0] = new int[32];
                corner[0] = 0;
            });
        }
    }

    /**
     * In the world a face has the shade of {@link RigMesh#shade} in the colour of its corners instead of the one that the game gives to the
     * sides of a block, as the moving parts have.
     */
    private static BakedQuad soft(BakedQuad quad) {
        if (!quad.isShade()) return quad;
        Direction d = quad.getDirection();
        int shade = Math.round(RigMesh.shade(d.getStepX(), d.getStepY(), d.getStepZ()) * 255);
        return colored(quad, 0xFF000000 | shade << 16 | shade << 8 | shade, false);
    }

    /** The same face for a hand or a slot, where the light comes from elsewhere. */
    private static BakedQuad plain(BakedQuad quad) { return colored(quad, -1, true); }

    private static BakedQuad colored(BakedQuad quad, int color, boolean shade) {
        int[] v = quad.getVertices().clone();
        for (int k = 0; k < 4; k++) v[k * (v.length / 4) + 3] = color;
        return new BakedQuad(v, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), shade, quad.hasAmbientOcclusion());
    }

    /** A face of the shared casing: where the blocks at its top, right, bottom and left lie, and its picture for each set of open edges. */
    private record Joint(int slot, Direction[] around, BakedQuad[] quads) {}

    private static int slot(@Nullable Direction side) { return side == null ? 6 : side.ordinal(); }

    @SuppressWarnings("unchecked")
    private static List<BakedQuad>[] lists() {
        List<BakedQuad>[] out = new List[7];
        for (int i = 0; i < 7; i++) out[i] = new ArrayList<>();
        return out;
    }

    /** A machine, turned as it stands. */
    public static final class Baked implements IDynamicBakedModel {
        public final RigDef rig;
        final RigMesh[] meshes;
        /** The turn of the block, 3 x 4 rows, and the side each part looks out of (null: it stands free). */
        final float[] orient;
        final Direction[] sides;
        /** It has parts that show what it holds, or what is wrong, while it stands; or what it works on. */
        final boolean gauge, lamp, goods;
        /** Some part is in the chunk mesh at rest or is seen only at work: the others need no new mesh when it starts. */
        final boolean moving;
        private final List<BakedQuad>[] outside, bare, inside;
        /** The machine in a hand or a slot: made when it is first asked for. */
        private volatile List<BakedQuad>[] item;
        private final ItemTransforms transforms;
        private final ItemOverrides overrides;
        private final TextureAtlasSprite particle;
        private final boolean gui3d, blockLight;
        private final List<Joint> joints;

        /** 0.1.11.461: the part of this name, for a renderer of its own; null when the model (of a resource pack, say) has none. */
        @Nullable
        public RigMesh mesh(String part) {
            for (int i = 0; i < meshes.length; i++) if (rig.parts().get(i).name().equals(part)) return meshes[i];
            return null;
        }

        /** How the block is turned, 3 x 4 rows. */
        public float[] orient() { return orient; }

        Baked(IGeometryBakingContext context, ItemOverrides overrides, TextureAtlasSprite particle, RigDef rig, RigMesh[] meshes, float[] orient, Direction[] sides,
              List<BakedQuad>[] outside, List<BakedQuad>[] inside, List<BakedQuad>[] still, List<Joint> joints) {
            this.rig = rig;
            this.meshes = meshes;
            this.orient = orient;
            this.sides = sides;
            gauge = rig.shows(RigDef.Show.LEVEL);
            lamp = rig.shows(RigDef.Show.FAULT);
            goods = rig.parts().stream().anyMatch(part -> part.goods() != null);
            moving = !rig.air().isEmpty() || rig.parts().stream().anyMatch(part -> part.show() != RigDef.Show.LEVEL && part.show() != RigDef.Show.FAULT);
            this.joints = joints;
            this.outside = lists();
            this.bare = lists();
            this.inside = lists();
            for (int i = 0; i < 7; i++) {
                this.outside[i] = List.copyOf(outside[i]);
                bare[i] = List.copyOf(inside[i]);
                this.inside[i] = join(inside[i], still[i]);
            }
            this.overrides = overrides;
            this.particle = particle;
            transforms = context.getTransforms();
            gui3d = context.isGui3d();
            blockLight = context.useBlockLight();
        }

        private static List<BakedQuad> join(List<BakedQuad> a, List<BakedQuad> b) {
            List<BakedQuad> out = new ArrayList<>(a);
            out.addAll(b);
            return List.copyOf(out);
        }

        /** Asked when a chunk is meshed, on the threads that do it. */
        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            return MachineStage.moves(pos) ? data == ModelData.EMPTY ? IS_MOVED : data.derive().with(MOVED, true).build() : data;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            int i = slot(side);
            if (state == null) return item()[i];
            if (layer == null) return join(join(jointed(i, state), outside[i]), inside[i]);
            if (layer == BODY) return joints.isEmpty() ? outside[i] : join(jointed(i, state), outside[i]);
            return layer != INSIDE ? List.of() : data.has(MOVED) ? bare[i] : inside[i];
        }

        private List<BakedQuad>[] item() {
            List<BakedQuad>[] made = item;
            if (made == null) {
                made = lists();
                for (int i = 0; i < 7; i++) {
                    for (BakedQuad quad : join(join(jointed(i, null), outside[i]), bare[i])) made[i].add(plain(quad));
                    made[i] = join(made[i], inside[i].subList(bare[i].size(), inside[i].size()));
                }
                item = made;
            }
            return made;
        }

        private List<BakedQuad> jointed(int slot, @Nullable BlockState state) {
            List<BakedQuad> out = new ArrayList<>(4);
            for (Joint joint : joints) {
                if (joint.slot != slot) continue;
                int open = 0;
                for (int i = 0; i < 4; i++) {
                    BooleanProperty link = ConnectedFaces.BY_DIRECTION.get(joint.around[i]);
                    if (state == null || !state.hasProperty(link) || !state.getValue(link)) open |= 1 << i;
                }
                out.add(joint.quads[open]);
            }
            return out;
        }

        @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) { return LAYERS; }
        @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) { return List.of(Sheets.cutoutBlockSheet()); }
        /** The same whether it runs or not: the shadows between two machines must not jump when one of them starts to shine. */
        @Override public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) { return layer == BODY ? TriState.TRUE : TriState.FALSE; }
        @Override public boolean useAmbientOcclusion() { return true; }
        @Override public boolean isGui3d() { return gui3d; }
        @Override public boolean usesBlockLight() { return blockLight; }
        @Override public boolean isCustomRenderer() { return false; }
        @Override public TextureAtlasSprite getParticleIcon() { return particle; }
        @Override public ItemTransforms getTransforms() { return transforms; }
        @Override public ItemOverrides getOverrides() { return overrides; }
    }

    /** The light a part is drawn with: that of the place, or its own where that is more. */
    public static int glow(int light, float self) {
        if (self <= 0) return light;
        if (self >= 0.95f) return LightTexture.FULL_BRIGHT;
        return LightTexture.pack(Math.max(LightTexture.block(light), Math.round(self * 15)), LightTexture.sky(light));
    }
}
