package com.miophas.singularity_iteration.common.client.machine;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.BakedBlockPart;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.quad.QuadTransforms;
import java.util.stream.Collectors;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.mojang.math.Transformation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Matrix4f;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Front status lamp of the refined machines (green running, blinking amber no power, red
 * blocked, dark off). The lamp is the slit in the bottom frame band of the front; its four
 * looks are small standalone models ({@code block/status/lamp_*}). At bake time every listed
 * machine variant ({@code si_status_lamps.json}, generated with the models) is wrapped: the
 * wrapper appends the lamp quads, rotated like the variant, for the {@link MachineStatus}
 * of the block entity (read into the model data when the chunk is meshed). Only a status change re-meshes the block; the
 * amber blink is a texture animation, so nothing ticks on the client.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class StatusLampModels {
    private StatusLampModels() {}

    /** Model data key of the lamp state, filled from the block entity when the chunk is meshed. */
    public static final net.neoforged.neoforge.model.data.ModelProperty<MachineStatus> STATUS =
        new net.neoforged.neoforge.model.data.ModelProperty<>();

    private static final String[] LAMPS = {"off", "run", "nopower", "blocked"};   // MachineStatus order

    private static BakedBlockPart lamp(int i) {
        return BakedBlockPart.of(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/status/lamp_" + LAMPS[i]));
    }

    @SubscribeEvent
    static void registerAdditional(ModelEvent.RegisterStandalone event) {
        for (int i = 0; i < LAMPS.length; i++) lamp(i).register(event);
    }

    @SubscribeEvent
    static void modifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<Identifier, Map<String, Integer>> blocks = readList();
        if (blocks.isEmpty()) return;

        BlockStateModelPart[][] lamps = new BlockStateModelPart[LAMPS.length][4];
        for (int i = 0; i < LAMPS.length; i++) {
            BlockStateModelPart model = lamp(i).get(event);
            if (model == null) return;
            List<BakedQuad> base = BakedBlockPart.quads(model);
            for (int rotation = 0; rotation < 4; rotation++) {
                Matrix4f matrix = new Matrix4f().translate(0.5F, 0F, 0.5F)
                    .rotateY((float) Math.toRadians(-90 * rotation)).translate(-0.5F, 0F, -0.5F);
                Transformation transform = new Transformation(matrix);
                QuadCollection.Builder quads = new QuadCollection.Builder();
                for (BakedQuad quad : base) quads.addUnculledFace(QuadTransforms.applyTransformation(quad, transform));
                lamps[i][rotation] = new SimpleModelWrapper(quads.build(), false, model.particleMaterial());
            }
        }

        var models = event.getBakingResult().blockStateModels();
        int wrapped = 0;
        for (var entry : models.entrySet()) {
            BlockState state = entry.getKey();
            Map<String, Integer> variants = blocks.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            if (variants == null || variants.isEmpty()) continue;
            String variant = state.getValues().map(Object::toString).sorted().collect(Collectors.joining(","));
            Integer y = variants.get(variant);
            if (y == null) y = variants.get(stripUnknown(variant, variants));
            if (y == null) continue;
            int rotation = Math.floorMod(y / 90, 4);
            BlockStateModelPart[] byStatus = new BlockStateModelPart[LAMPS.length];
            for (int i = 0; i < LAMPS.length; i++) byStatus[i] = lamps[i][rotation];
            entry.setValue(new Wrapped(entry.getValue(), byStatus));
            wrapped++;
        }
        Singularity_Iteration.LOGGER.info("Status lamps: wrapped {} machine model variants", wrapped);
    }

    /** Variant keys in the list cover the properties the blockstate file names; drop extra ones (e.g. waterlogged). */
    private static String stripUnknown(String variant, Map<String, Integer> variants) {
        String sample = variants.keySet().iterator().next();
        List<String> names = new ArrayList<>();
        for (String kv : sample.split(",")) names.add(kv.split("=")[0]);
        List<String> kept = new ArrayList<>();
        for (String kv : variant.split(",")) if (names.contains(kv.split("=")[0])) kept.add(kv);
        return String.join(",", kept);
    }

    private static Map<Identifier, Map<String, Integer>> readList() {
        Map<Identifier, Map<String, Integer>> out = new HashMap<>();
        var rl = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "si_status_lamps.json");
        var resource = Minecraft.getInstance().getResourceManager().getResource(rl);
        if (resource.isEmpty()) return out;
        try (Reader reader = resource.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (var el : root.getAsJsonArray("blocks")) {
                JsonObject o = el.getAsJsonObject();
                Map<String, Integer> variants = new HashMap<>();
                for (var v : o.getAsJsonObject("variants").entrySet()) variants.put(v.getKey(), v.getValue().getAsInt());
                out.put(Identifier.parse(o.get("block").getAsString()), variants);
            }
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.warn("Status lamp list unreadable", e);
        }
        return out;
    }

    /** A machine model plus the lamp of its current status. */
    static final class Wrapped extends DelegateBlockStateModel {
        private final BlockStateModelPart[] lamps;

        Wrapped(BlockStateModel original, BlockStateModelPart[] lamps) {
            super(original);
            this.lamps = lamps;
        }

        private BlockStateModelPart lamp(BlockAndTintGetter level, BlockPos pos) {
            MachineStatus status = level.getBlockEntity(pos) instanceof AbstractEnergyBlockEntity machine
                ? machine.clientMachineStatus() : null;
            return lamps[status == null ? 0 : status.ordinal()];
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state,
                                 RandomSource random, List<BlockStateModelPart> parts) {
            super.collectParts(level, pos, state, random, parts);
            parts.add(lamp(level, pos));
        }

        @Override
        public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return super.materialFlags(level, pos, state) | lamp(level, pos).materialFlags();
        }
    }
}
