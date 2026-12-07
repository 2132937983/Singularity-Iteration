// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.Direction;
import java.util.Set;
import org.joml.Vector3f;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

/**
 * Humanoid armor model whose geometry comes from a baked Blockbench export
 * ({@code assets/siteration/armor_models/*.json}, made by {@code tools/gen_nano_armor.py}).
 *
 * <p>The model keeps the usual humanoid parts, so the armor layer can pose it and switch parts on
 * and off as for vanilla armor; each part then draws its baked quads instead of cubes. The JSON
 * is read on first use and again after a resource reload.
 */
public class BakedArmorModel extends HumanoidModel<HumanoidRenderState> {
    private static final Map<Identifier, Map<String, float[][]>> CACHE = new HashMap<>();
    private static int generation;

    private final Identifier source;
    private Map<String, float[][]> geometry;
    private int loadedGeneration = -1;

    private final NativeParts nativeParts;
    private final HumanoidModel<HumanoidRenderState> poseModel;
    private Map<String, float[][]> boundGeometry;
    private boolean boundMoving;

    public BakedArmorModel(Identifier source) {
        this(source, null, new NativeParts());
    }

    public BakedArmorModel(Identifier source, HumanoidModel<?> poseModel) {
        this(source, poseModel, new NativeParts());
    }

    @SuppressWarnings("unchecked")
    private BakedArmorModel(Identifier source, HumanoidModel<?> poseModel, NativeParts parts) {
        super(parts.root);
        this.source = source;
        this.nativeParts = parts;
        this.poseModel = (HumanoidModel<HumanoidRenderState>) poseModel;
    }

    @Override
    public void setupAnim(HumanoidRenderState state) {
        super.setupAnim(state);
        if (poseModel != null) {
            poseModel.setupAnim(state);
            net.neoforged.neoforge.client.ClientHooks.copyModelProperties(poseModel, this);
        }
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        LivingEntity entity = SuitRenderState.wearer(state);
        Map<String, float[][]> geo = wornGeometry(entity, partial);
        boolean moving = entity != null && supportsChestGimmicks()
            && com.miophas.singularity_iteration.common.client.suit.FcsClientConfig.suitGimmicks();
        if (geo != boundGeometry || moving != boundMoving) {
            nativeParts.bind(geo, moving);
            boundGeometry = geo;
            boundMoving = moving;
        }
        float vent = moving ? com.miophas.singularity_iteration.common.client.suit.SuitGimmicks.vent(entity, partial) : 0;
        float shoulder = moving ? com.miophas.singularity_iteration.common.client.suit.SuitGimmicks.shoulder(entity, partial) : 0;
        nativeParts.pose(vent, shoulder, com.miophas.singularity_iteration.common.client.suit.FcsClientConfig.handArmorThirdPerson());
    }

    /** Called by the client reload listener: the next frame reads the JSON again. */
    public static synchronized void invalidate() {
        CACHE.clear();
        generation++;
    }

    public Identifier source() { return source; }

    /** 0.1.10.32: the back fins (vents) of the quantum chestplate, right and left of the spine (body pixels, quad centres). */
    static final java.util.function.Predicate<float[]> FINS_POS = c -> c[0] >= 1.1F && c[0] <= 2.3F && c[2] >= 3.8F && c[2] <= 7.3F
        && c[1] >= -1.5F && c[1] <= 8.2F;
    static final java.util.function.Predicate<float[]> FINS_NEG = c -> c[0] <= -1.1F && c[0] >= -2.3F && c[2] >= 3.8F && c[2] <= 7.3F
        && c[1] >= -1.5F && c[1] <= 8.2F;
    static final java.util.function.Predicate<float[]> BODY_REST = c -> !FINS_POS.test(c) && !FINS_NEG.test(c);
    /** 0.1.10.32: the upper shoulder plates of the quantum chestplate arms (arm pixels, quad centres above the shoulder line). */
    static final java.util.function.Predicate<float[]> PAULDRON = c -> c[1] < -1.0F;
    static final java.util.function.Predicate<float[]> ARM_REST = c -> c[1] >= -1.0F;

    /**
     * 0.1.11.27: models whose file says {@code "gimmicks": false} (the GeckoLib suits of 0.1.11.27: their vents and shoulder
     * plates are not separate parts, and the quad filters below would tear them).
     */
    private static final java.util.Set<Identifier> STILL = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public boolean supportsChestGimmicks() {
        if (!source.getPath().endsWith("/quantum_chestplate.json")) return false;
        geometry();   // loads the file, and with it the gimmicks flag
        return !STILL.contains(source);
    }

    /** Item views use the complete stowed mesh; worn flight hardware is posed by the attachment layer. */
    public Map<String, float[][]> wornGeometry(@org.jetbrains.annotations.Nullable LivingEntity entity, float partial) {
        var complete = geometry();
        return entity == null ? complete
            : com.miophas.singularity_iteration.common.client.suit.QuantumWornMounts.stationaryGeometry(source, complete, entity, partial);
    }

    /** Baked quads per part ("head", "body", "right_arm", ...), each float[23]: 4 x (x y z u v) + normal. */
    public Map<String, float[][]> geometry() {
        synchronized (BakedArmorModel.class) {
            if (geometry == null || loadedGeneration != generation) {
                geometry = CACHE.computeIfAbsent(source, BakedArmorModel::load);
                loadedGeneration = generation;
            }
            return geometry;
        }
    }

    static Map<String, float[][]> load(Identifier id) {
        Map<String, float[][]> parts = new HashMap<>();
        var resource = Minecraft.getInstance().getResourceManager().getResource(id);
        if (resource.isEmpty()) {
            Singularity_Iteration.LOGGER.warn("Baked armor model {} is missing", id);
            return parts;
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            parts.putAll(parse(root));
            if (root.has("gimmicks") && !root.get("gimmicks").getAsBoolean()) STILL.add(id); else STILL.remove(id);
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.error("Cannot read baked armor model {}", id, e);
        }
        return parts;
    }

    /** JSON -> quads. Public for the GameTests (they check the shipped files). */
    public static Map<String, float[][]> parse(JsonObject root) {
        Map<String, float[][]> parts = new HashMap<>();
        JsonObject partsJson = root.getAsJsonObject("parts");
        for (Map.Entry<String, JsonElement> entry : partsJson.entrySet()) {
            List<float[]> quads = new ArrayList<>();
            for (JsonElement q : entry.getValue().getAsJsonArray()) {
                JsonObject o = q.getAsJsonObject();
                JsonArray v = o.getAsJsonArray("v"), n = o.getAsJsonArray("n");
                if (v.size() != 20 || n.size() != 3) continue;
                float[] quad = new float[23];
                for (int i = 0; i < 20; i++) quad[i] = v.get(i).getAsFloat();
                for (int i = 0; i < 3; i++) quad[20 + i] = n.get(i).getAsFloat();
                quads.add(quad);
            }
            parts.put(entry.getKey(), quads.toArray(new float[0][]));
        }
        return parts;
    }

    /**
     * Draws the quads of one part whose centre passes {@code filter}, with the transform of
     * {@code part} (0.1.8.0: segmented suit-up of the Armory, for example the back unit and
     * the front plate of a chestplate). The filter receives the quad centre in part space
     * (pixels): {x, y, z}.
     */
    public static void drawFiltered(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads,
                                    java.util.function.Predicate<float[]> filter, int light, int overlay, int color) {
        if (quads == null || quads.length == 0) return;
        float[][] kept = filtered(quads, filter);
        boolean visible = part.visible;
        part.visible = true;
        draw(pose, vc, part, kept, light, overlay, color);
        part.visible = visible;
    }

    /** 0.1.10.31: the kept quads of {@code filter} (as {@link #drawFiltered} draws them), for the seam light of the Armory. */
    public static float[][] segment(float[][] quads, java.util.function.Predicate<float[]> filter) {
        return quads == null ? null : filtered(quads, filter);
    }

    /** 0.1.10.30: the quads of {@code filter} per geometry array (a weak key: a reload drops them with the old geometry). */
    private static final java.util.Map<float[][], java.util.Map<java.util.function.Predicate<float[]>, float[][]>> FILTERED = new java.util.WeakHashMap<>();

    static synchronized float[][] filtered(float[][] quads, java.util.function.Predicate<float[]> filter) {
        return FILTERED.computeIfAbsent(quads, q -> new java.util.IdentityHashMap<>()).computeIfAbsent(filter, f -> {
            java.util.List<float[]> kept = new java.util.ArrayList<>(quads.length);
            float[] centre = new float[3];
            for (float[] q : quads) {
                centre[0] = (q[0] + q[5] + q[10] + q[15]) / 4F;
                centre[1] = (q[1] + q[6] + q[11] + q[16]) / 4F;
                centre[2] = (q[2] + q[7] + q[12] + q[17]) / 4F;
                if (f.test(centre)) kept.add(q);
            }
            return kept.toArray(new float[0][]);
        });
    }

    /** 0.1.10.32: {@link #draw} with an extra offset (pixels) after the part transform (the moving parts). */
    static void drawOffset(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads, float dx, float dy, float dz,
                           int light, int overlay, int color) {
        if (quads == null || quads.length == 0 || !part.visible || part.skipDraw) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        pose.translate(dx / 16F, dy / 16F, dz / 16F);
        PoseStack.Pose last = pose.last();
        for (float[] q : quads) {
            for (int i = 0; i < 4; i++) {
                int k = i * 5;
                vc.addVertex(last, q[k] / 16F, q[k + 1] / 16F, q[k + 2] / 16F)
                    .setColor(color)
                    .setUv(q[k + 3], q[k + 4])
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(last, q[20], q[21], q[22]);
            }
        }
        pose.popPose();
    }

    /**
     * Draws the baked quads of one part with the transform of {@code part}. Public for the
     * first-person hand renderer, which uses the posed arm of the player model.
     */
    public static void draw(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads, int light, int overlay, int color) {
        if (quads == null || quads.length == 0 || !part.visible || part.skipDraw) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        PoseStack.Pose last = pose.last();
        for (float[] q : quads) {
            for (int i = 0; i < 4; i++) {
                int k = i * 5;
                vc.addVertex(last, q[k] / 16F, q[k + 1] / 16F, q[k + 2] / 16F)
                    .setColor(color)
                    .setUv(q[k + 3], q[k + 4])
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(last, q[20], q[21], q[22]);
            }
        }
        pose.popPose();
    }
    private static final class NativeParts {
        private static final String[] MAIN = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
        private static final Map<float[][], List<ModelPart.Cube>> CUBES = new java.util.WeakHashMap<>();

        final ModelPart root;
        private final Map<String, ModelPart> parts = new HashMap<>();
        private final Map<String, List<ModelPart.Cube>> cubes = new HashMap<>();

        NativeParts() {
            ModelPart template = LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0F), 64, 32).bakeRoot();
            Map<String, ModelPart> children = new HashMap<>();
            children.put("head", part("head", template.getChild("head"),
                Map.of("hat", part("hat", template.getChild("head").getChild("hat"), Map.of()))));
            children.put("body", part("body", template.getChild("body"),
                Map.of("vent_left", part("vent_left", null, Map.of()), "vent_right", part("vent_right", null, Map.of()))));
            for (String side : List.of("left", "right")) {
                String arm = side + "_arm";
                String leg = side + "_leg";
                children.put(arm, part(arm, template.getChild(arm),
                    Map.of("shoulder", part(side + "_shoulder", null, Map.of()), "hand", part(side + "_hand", null, Map.of()))));
                children.put(leg, part(leg, template.getChild(leg), Map.of()));
            }
            root = new ModelPart(List.of(), children);
        }

        private ModelPart part(String name, ModelPart template, Map<String, ModelPart> children) {
            List<ModelPart.Cube> geometry = new ArrayList<>();
            cubes.put(name, geometry);
            ModelPart part = new ModelPart(geometry, children);
            if (template != null) {
                part.setInitialPose(template.getInitialPose());
                part.resetPose();
            }
            parts.put(name, part);
            return part;
        }

        void bind(Map<String, float[][]> geometry, boolean moving) {
            for (String name : MAIN) put(name, geometry.get(name));
            for (String side : List.of("left", "right")) {
                put(side + "_hand", geometry.get(side + "_hand"));
                put(side + "_shoulder", null);
            }
            put("vent_left", null);
            put("vent_right", null);
            float[][] body = geometry.get("body");
            if (moving && body != null) {
                put("body", filtered(body, BODY_REST));
                put("vent_left", filtered(body, FINS_POS));
                put("vent_right", filtered(body, FINS_NEG));
            }
            if (moving && geometry.containsKey("left_arm") && geometry.containsKey("right_arm")) {
                for (String side : List.of("left", "right")) {
                    float[][] arm = geometry.get(side + "_arm");
                    put(side + "_arm", filtered(arm, ARM_REST));
                    put(side + "_shoulder", filtered(arm, PAULDRON));
                }
            }
        }

        void pose(float vent, float shoulder, boolean drawHands) {
            float slide = com.miophas.singularity_iteration.common.client.suit.SuitFxRules.VENT_SLIDE * vent;
            ModelPart left = parts.get("vent_left");
            left.x = slide;
            left.z = slide * 0.2F;
            ModelPart right = parts.get("vent_right");
            right.x = -slide;
            right.z = slide * 0.2F;
            float up = -com.miophas.singularity_iteration.common.client.suit.SuitFxRules.SHOULDER_UP * shoulder;
            float back = com.miophas.singularity_iteration.common.client.suit.SuitFxRules.SHOULDER_BACK * shoulder;
            for (String side : List.of("left", "right")) {
                ModelPart shoulderPart = parts.get(side + "_shoulder");
                shoulderPart.y = up;
                shoulderPart.z = back;
                parts.get(side + "_hand").visible = drawHands;
            }
        }

        private void put(String name, float[][] quads) {
            List<ModelPart.Cube> geometry = cubes.get(name);
            geometry.clear();
            if (quads != null) geometry.addAll(cubes(quads));
        }

        private static synchronized List<ModelPart.Cube> cubes(float[][] quads) {
            return CUBES.computeIfAbsent(quads, input -> java.util.Arrays.stream(input).map(NativeParts::cube).toList());
        }

        private static ModelPart.Cube cube(float[] quad) {
            ModelPart.Vertex[] vertices = new ModelPart.Vertex[4];
            for (int i = 0; i < vertices.length; i++) {
                int k = i * 5;
                vertices[i] = new ModelPart.Vertex(quad[k], quad[k + 1], quad[k + 2], quad[k + 3], quad[k + 4]);
            }
            ModelPart.Cube cube = new ModelPart.Cube(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 1, 1, Set.of(Direction.NORTH));
            cube.polygons[0] = new ModelPart.Polygon(vertices, new Vector3f(quad[20], quad[21], quad[22]));
            return cube;
        }
    }

}
