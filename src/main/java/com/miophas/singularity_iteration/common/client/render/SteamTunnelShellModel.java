package com.miophas.singularity_iteration.common.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part;
import com.miophas.singularity_iteration.common.blockentity.generator.SteamTunnelStructure;
import com.mojang.math.Quadrant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.AbstractUnbakedModel;
import net.neoforged.neoforge.client.model.ExtendedUnbakedGeometry;
import net.neoforged.neoforge.client.model.StandardModelParameters;
import net.neoforged.neoforge.client.model.UnbakedModelLoader;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * 0.1.10.39: the connected-texture model of the Steam Tunnel's shell blocks (casing, fluid port, power port), loader
 * {@code siteration:steam_tunnel_shell}. Baked once: each face takes one of 16 tiles by the block's {@code LINKS} (bit 1 up, 2 down,
 * 4 left, 8 right of the face as drawn; a set bit drops the border on that side), and a casing on the front ring of a formed tunnel
 * shows its piece of the big fan on its front face instead, the animated one while the tunnel runs. Model fields: {@code tiles}
 * (the 16 textures by mask) and, for the casing, {@code fan} (the prefix of {@code <place>} and {@code <place>_spin}).
 * <p>A multipart blockstate did the same before, but vanilla bakes a multipart model once per block state (thousands of copies).
 */
public final class SteamTunnelShellModel {
    private SteamTunnelShellModel() {}

    public static final Identifier LOADER = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "steam_tunnel_shell");

    private static final WorldModelGeometry WORLD_MODELS = new WorldModelGeometry();

    /** Per face (3D data value): the neighbour above, below, left and right of its texture with the default UVs. */
    private static final Direction[][] AROUND = new Direction[6][];

    static {
        AROUND[Direction.DOWN.get3DDataValue()] = new Direction[] {Direction.SOUTH, Direction.NORTH, Direction.WEST, Direction.EAST};
        AROUND[Direction.UP.get3DDataValue()] = new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
        AROUND[Direction.NORTH.get3DDataValue()] = new Direction[] {Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST};
        AROUND[Direction.SOUTH.get3DDataValue()] = new Direction[] {Direction.UP, Direction.DOWN, Direction.WEST, Direction.EAST};
        AROUND[Direction.WEST.get3DDataValue()] = new Direction[] {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH};
        AROUND[Direction.EAST.get3DDataValue()] = new Direction[] {Direction.UP, Direction.DOWN, Direction.SOUTH, Direction.NORTH};
    }

    /** The tile of face {@code side}: which of its four neighbours in the plane are shell blocks. */
    static int mask(BlockState state, Direction side) {
        if (!state.hasProperty(mio_icif_block_steam_tunnel_part.LINKS.get(side))) return 0;
        Direction[] around = AROUND[side.get3DDataValue()];
        int mask = 0;
        for (int i = 0; i < 4; i++) if (state.getValue(mio_icif_block_steam_tunnel_part.LINKS.get(around[i]))) mask |= 1 << i;
        return mask;
    }

    public enum Loader implements UnbakedModelLoader<AbstractUnbakedModel> {
        INSTANCE;

        @Override
        public AbstractUnbakedModel read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
            JsonArray array = GsonHelper.getAsJsonArray(json, "tiles");
            if (array.size() != 16) throw new JsonParseException("steam_tunnel_shell: 16 tiles expected, got " + array.size());
            List<String> tiles = new ArrayList<>();
            array.forEach(element -> tiles.add(element.getAsString()));
            Geometry geometry = new Geometry(tiles, json.has("fan") ? GsonHelper.getAsString(json, "fan") : null);
            return new AbstractUnbakedModel(StandardModelParameters.parse(json, context)) {
                @Override
                public ExtendedUnbakedGeometry geometry() {
                    return geometry;
                }
            };
        }
    }

    private record Geometry(List<String> tiles, @Nullable String fan) implements ExtendedUnbakedGeometry {
        @Override
        public QuadCollection bake(TextureSlots textures, ModelBaker baker, ModelState state, ModelDebugName name, ContextMap properties) {
            BakedQuad[][] faces = new BakedQuad[6][16];
            QuadCollection.Builder base = new QuadCollection.Builder();
            for (Direction side : Direction.values()) {
                for (int mask = 0; mask < 16; mask++) {
                    faces[side.get3DDataValue()][mask] = face(baker, name, tiles.get(mask), side);
                }
                base.addCulledFace(side, faces[side.get3DDataValue()][0]);
            }
            BakedQuad[][] fanFaces = new BakedQuad[SteamTunnelStructure.Fan.values().length][];
            if (fan != null) {
                for (SteamTunnelStructure.Fan piece : SteamTunnelStructure.Fan.values()) {
                    if (piece == SteamTunnelStructure.Fan.NONE) continue;
                    String texture = fan + piece.placeName();
                    fanFaces[piece.ordinal()] = new BakedQuad[] {
                        face(baker, name, texture, piece.front()),
                        face(baker, name, texture + "_spin", piece.front())
                    };
                }
            }
            Baked baked = new Baked(faces, fanFaces, new ConcurrentHashMap<>());
            return WORLD_MODELS.track(base.build(), (level, pos, blockState, fallback) -> baked.part(blockState, fallback));
        }

        private static BakedQuad face(ModelBaker baker, ModelDebugName name, String texture, Direction side) {
            Material.Baked material = baker.materials().get(new Material(Identifier.parse(texture)), name);
            CuboidFace face = new CuboidFace(side, -1, "", new CuboidFace.UVs(0, 0, 16, 16), Quadrant.R0);
            return FaceBakery.bakeQuad(baker, new Vector3f(), new Vector3f(16), face, material, side,
                BlockModelRotation.IDENTITY, null, true, 0);
        }
    }

    private record Baked(BakedQuad[][] faces, BakedQuad[][] fan, Map<BlockState, BlockStateModelPart> parts) {
        BlockStateModelPart part(BlockState state, SimpleModelWrapper base) {
            return parts.computeIfAbsent(state, key -> {
                SteamTunnelStructure.Fan piece = key.getOptionalValue(mio_icif_block_steam_tunnel_part.Casing.FAN)
                    .orElse(SteamTunnelStructure.Fan.NONE);
                BakedQuad[] fanPair = fan[piece.ordinal()];
                QuadCollection.Builder geometry = new QuadCollection.Builder();
                for (Direction side : Direction.values()) {
                    BakedQuad quad = fanPair != null && piece.front() == side
                        ? fanPair[key.getValue(mio_icif_block_steam_tunnel_part.Casing.SPINNING) ? 1 : 0]
                        : faces[side.get3DDataValue()][mask(key, side)];
                    geometry.addCulledFace(side, quad);
                }
                return new SimpleModelWrapper(geometry.build(), base.useAmbientOcclusion(), base.particleMaterial());
            });
        }
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void loaders(ModelEvent.RegisterLoaders event) {
            event.register(LOADER, Loader.INSTANCE);
        }

        @SubscribeEvent
        static void baked(ModelEvent.ModifyBakingResult event) {
            WORLD_MODELS.apply(event, state -> state.getBlock() instanceof mio_icif_block_steam_tunnel_part);
        }
    }
}
