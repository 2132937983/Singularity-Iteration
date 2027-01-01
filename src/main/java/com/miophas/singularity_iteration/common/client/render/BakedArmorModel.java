// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.client.state.ClientState;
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
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Bend;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.QuantumWornMounts;
import com.miophas.singularity_iteration.common.client.suit.SuitFxRules;
import com.miophas.singularity_iteration.common.client.suit.SuitShell;
import com.miophas.singularity_iteration.common.client.suit.ModulePanels;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.client.suit.SuitGimmicks;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Humanoid armor model for the baked meshes in {@code assets/mio_icif/armor_models/*.json}.
 * The shell is chosen for each draw, independently of the stack's palette and the wearer's pose.
 *
 * <p>The model keeps the usual humanoid parts, so the armor layer can pose it and switch parts on
 * and off as for vanilla armor; each part then draws its baked quads instead of cubes. The JSON
 * is read on first use and again after a resource reload.
 */
public class BakedArmorModel extends HumanoidModel<LivingEntity> {
    private static final Map<ResourceLocation, Map<String, float[][]>> CACHE = new HashMap<>();
    // Metadata lives outside the public 23-float format. The Armory cuts at assembly joints only.
    private static final Map<float[], Integer> LOCKS = ClientState.perReload(new WeakHashMap<>());
    private static final Map<BakedArmorModel, LivingEntity> WEARERS = ClientState.perLevel(new IdentityHashMap<>());

    /** 0.1.11.463: the part of the assembly a face belongs to, and the assembly of each mesh that has one. */
    private static final Map<float[], Integer> PARTS = ClientState.perReload(new WeakHashMap<>());
    private static final Map<ResourceLocation, Assembly> ASSEMBLIES = ClientState.perReload(new HashMap<>());

    static {
        ClientState.onReload(BakedArmorModel::invalidate);
    }

    private final ResourceLocation source;
    @Nullable private final SuitShell.Piece piece;
    @Nullable private final ResourceLocation apexSource;
    /** Where the piece is worn. */
    @Nullable private final EquipmentSlot slot;

    public BakedArmorModel(ResourceLocation source) {
        super(LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0F), 64, 32).bakeRoot());
        this.source = source;
        this.piece = source.getNamespace().equals(Singularity_Iteration.MOD_ID) ? SuitShell.Piece.forPath(source.getPath()) : null;
        this.apexSource = piece == null ? null : source.withPath(piece.apex);
        String path = source.getPath();
        slot = path.endsWith("_helmet.json") ? EquipmentSlot.HEAD : path.endsWith("_chestplate.json") ? EquipmentSlot.CHEST
            : path.endsWith("_leggings.json") ? EquipmentSlot.LEGS : path.endsWith("_boots.json") ? EquipmentSlot.FEET : null;
    }

    /** Called by the client reload listener: the next frame reads the JSON again. */
    private static synchronized void invalidate() {
        CACHE.clear();
        STILL.clear();
        FILTERED.clear();
    }

    public ResourceLocation source() { return source; }

    /**
     * 0.1.10.32 (S-8): the entity the next {@link #renderToBuffer} draws for (set by the armour layer hook before each piece;
     * null for item icons and other renders): a worn quantum chestplate moves its vents and shoulder plates by
     * {@code SuitGimmicks}.
     */
    public BakedArmorModel wearer(@Nullable LivingEntity entity) {
        if (entity == null) WEARERS.remove(this);
        else WEARERS.put(this, entity);
        return this;
    }

    /** 0.1.10.32: the back fins (vents) of the quantum chestplate, right and left of the spine (body pixels, quad centres). */
    static final Predicate<float[]> FINS_POS = c -> c[0] >= 1.1F && c[0] <= 2.3F && c[2] >= 3.8F && c[2] <= 7.3F
        && c[1] >= -1.5F && c[1] <= 8.2F;
    static final Predicate<float[]> FINS_NEG = c -> c[0] <= -1.1F && c[0] >= -2.3F && c[2] >= 3.8F && c[2] <= 7.3F
        && c[1] >= -1.5F && c[1] <= 8.2F;
    static final Predicate<float[]> BODY_REST = c -> !FINS_POS.test(c) && !FINS_NEG.test(c);
    /** 0.1.10.32: the upper shoulder plates of the quantum chestplate arms (arm pixels, quad centres above the shoulder line). */
    static final Predicate<float[]> PAULDRON = c -> c[1] < -1.0F;
    static final Predicate<float[]> ARM_REST = c -> c[1] >= -1.0F;

    /**
     * 0.1.11.27: models whose file says {@code "gimmicks": false} (the GeckoLib suits of 0.1.11.27: their vents and shoulder
     * plates are not separate parts, and the quad filters below would tear them).
     */
    private static final Set<ResourceLocation> STILL = ConcurrentHashMap.newKeySet();

    public boolean supportsChestGimmicks() {
        return supportsChestGimmicks(null);
    }

    public boolean supportsChestGimmicks(@Nullable LivingEntity entity) {
        if (!source.getPath().endsWith("/quantum_chestplate.json")) return false;
        if (apexSource != null && shell(entity) || forged(false) != null) return false;
        geometry();   // loads the file, and with it the gimmicks flag
        return !STILL.contains(source);
    }

    /** All worn passes, including hands, emissive masks, repair and the field, see exactly the same surface. */
    public Map<String, float[][]> wornGeometry(@Nullable LivingEntity entity, float partial) {
        if (entity == null) return geometry();
        Arms.Suit forged = forged(shell(entity));                                    // 0.1.12
        if (forged != null) {
            var now = Fittings.closing(entity, slot, partial) ? null : Shells.live(forged, slot, entity);
            return now != null ? now : Fittings.worn(entity, slot, Shells.rest(forged, slot), partial);
        }
        ResourceLocation id = apexSource != null && shell(entity) ? apexSource : source;
        var complete = geometry(id);
        if (id != source && complete.isEmpty()) {
            id = source;
            complete = geometry();
        }
        var fixed = QuantumWornMounts.stationaryGeometry(id, complete, entity, partial);
        var all = ModulePanels.resolve(complete, fixed, entity, null, partial);
        return slot == null ? all : Fittings.worn(entity, slot, all, partial);      // 0.1.11.463: what is still on its way is not worn yet
    }

    /** 0.1.12: the new suit that this piece belongs to, in the one shell or the other; null: it is none of the three, or they are switched off. */
    @Nullable
    public Arms.Suit forged(boolean eclipse) {
        if (slot == null || !source.getNamespace().equals(Singularity_Iteration.MOD_ID)) return null;
        String path = source.getPath();
        return Arms.suit(path.substring(path.lastIndexOf('/') + 1, path.length() - 5), eclipse);
    }

    /** The same for a loose piece. */
    @Nullable
    public Arms.Suit forged(ItemStack stack) { return forged(piece != null && piece.useApex(SuitShell.apexChest(stack), false)); }

    /** Which shell of the quantum suit this piece shows on its wearer: the one it came in while it closes, then that of the chest. */
    private boolean shell(@Nullable LivingEntity wearer) {
        return wearer != null && slot != null && Fittings.eclipse(wearer, slot, SuitShell.apex(wearer));
    }

    /** 0.1.11.463: what this piece is built from, in the one shell or the other; null when nobody took it apart. */
    @Nullable
    public Assembly assembly(boolean eclipse) {
        Arms.Suit forged = forged(eclipse);
        if (forged != null) return Shells.assembly(forged.file, slot);
        ResourceLocation id = eclipse && apexSource != null && !geometry(apexSource).isEmpty() ? apexSource : source;
        geometry(id);
        return ASSEMBLIES.get(id);
    }

    /** The number of the part a face belongs to, -1: none. */
    public static int part(float[] face) { return PARTS.getOrDefault(face, -1); }

    /** Gives {@code face} to the part that {@code of} belongs to. */
    public static void join(float[] face, float[] of) {
        Integer part = PARTS.get(of);
        if (part != null) PARTS.put(face, part);
    }

    /** Every face of {@code meshes} is told which part of {@code a} it belongs to. */
    public static void own(Assembly a, Map<String, float[][]> meshes) {
        for (Assembly.Part p : a.parts) {
            float[][] quads = meshes.get(p.mesh);
            for (int i = 0; quads != null && i < quads.length; i++) if (p.has(i)) PARTS.put(quads[i], p.index);
        }
    }

    private static void takeApart(ResourceLocation id, Map<String, float[][]> parts) {
        String path = id.getPath();
        int cut = path.lastIndexOf('/');
        var resource = Minecraft.getInstance().getResourceManager().getResource(id.withPath(path.substring(0, cut + 1) + "assembly" + path.substring(cut)));
        if (resource.isEmpty()) return;
        try (Reader reader = resource.get().openAsReader()) {
            Assembly a = Assembly.read(reader, parts);
            own(a, parts);
            ASSEMBLIES.put(id, a);
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.error("Cannot read what {} is built from", id, e);
        }
    }

    /** A loose item has no wearer. A piece flying to its wearer still carries its own stowed equipment. */
    public Map<String, float[][]> stowedGeometry(ItemStack stack, @Nullable LivingEntity target) {
        if (piece == null && forged(false) != null) return Shells.rest(forged(false), slot);
        if (piece == null || apexSource == null) {
            var base = geometry();
            return ModulePanels.resolve(base, base, target, stack, 0);
        }
        return stowedGeometry(stack, target, piece.useApex(SuitShell.apexChest(stack), SuitShell.apex(target)));
    }

    /** 0.1.11.463: the same in a shell that the caller knows. */
    public Map<String, float[][]> stowedGeometry(ItemStack stack, @Nullable LivingEntity target, boolean apex) {
        Arms.Suit forged = forged(apex);
        if (forged != null) return Shells.rest(forged, slot);
        if (piece == null || apexSource == null) {
            var base = geometry();
            return ModulePanels.resolve(base, base, target, stack, 0);
        }
        var shell = apex ? geometry(apexSource) : geometry();
        if (shell.isEmpty()) shell = geometry();
        var fixed = piece == SuitShell.Piece.CHEST || piece == SuitShell.Piece.HELMET
            ? QuantumWornMounts.stowedCore(stack, shell) : shell;
        return ModulePanels.resolve(shell, fixed, target, stack, 0);
    }

    /** Baked quads per part ("head", "body", "right_arm", ...), each float[23]: 4 x (x y z u v) + normal. */
    public Map<String, float[][]> geometry() {
        return geometry(source);
    }

    private static synchronized Map<String, float[][]> geometry(ResourceLocation source) {
        return CACHE.computeIfAbsent(source, BakedArmorModel::load);
    }

    static Map<String, float[][]> load(ResourceLocation id) {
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
            takeApart(id, parts);
            ModulePanels.register(id, parts, root);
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
            parts.put(entry.getKey(), parseFaces(entry.getValue().getAsJsonArray()));
        }
        return parts;
    }

    public static float[][] parseFaces(JsonArray data) {
        List<float[]> quads = new ArrayList<>();
        for (JsonElement q : data) {
            JsonObject o = q.getAsJsonObject();
            JsonArray v = o.getAsJsonArray("v"), n = o.getAsJsonArray("n");
            if (v.size() != 20 || n.size() != 3) continue;
            float[] quad = new float[23];
            for (int i = 0; i < 20; i++) quad[i] = v.get(i).getAsFloat();
            for (int i = 0; i < 3; i++) quad[20 + i] = n.get(i).getAsFloat();
            if (o.has("seg")) {
                int segment = o.get("seg").getAsInt();
                if (segment == 1 || segment == 2) LOCKS.put(quad, segment);
            }
            quads.add(quad);
        }
        return quads.toArray(float[][]::new);
    }

    public static float[] copyFace(float[] q) {
        var result = q.clone();
        var lock = LOCKS.get(q);
        if (lock != null) LOCKS.put(result, lock);
        join(result, q);
        return result;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, int color) {
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        LivingEntity wearer = WEARERS.get(this);
        Map<String, float[][]> geo = wornGeometry(wearer, partial);
        if (geo.isEmpty()) return;
        draw(pose, vc, head, geo.get("head"), light, overlay, color);
        // 0.1.10.32 (S-8): the vents slide out in flight, the shoulder plates slide back while sprinting
        boolean moving = wearer != null && supportsChestGimmicks(wearer) && FcsClientConfig.suitGimmicks();
        float vent = moving ? SuitGimmicks.vent(wearer, partial) : 0F;
        float shoulder = moving ? SuitGimmicks.shoulder(wearer, partial) : 0F;
        if (vent > 0.001F && geo.get("body") != null) {
            float slide = SuitFxRules.VENT_SLIDE * vent;
            drawOffset(pose, vc, body, filtered(geo.get("body"), BODY_REST), 0, 0, 0, light, overlay, color);
            drawOffset(pose, vc, body, filtered(geo.get("body"), FINS_POS), slide, 0, 0.2F * slide, light, overlay, color);
            drawOffset(pose, vc, body, filtered(geo.get("body"), FINS_NEG), -slide, 0, 0.2F * slide, light, overlay, color);
        } else {
            draw(pose, vc, body, geo.get("body"), light, overlay, color);
        }
        if (shoulder > 0.001F && geo.get("right_arm") != null && geo.get("left_arm") != null) {
            float up = -SuitFxRules.SHOULDER_UP * shoulder;
            float back = SuitFxRules.SHOULDER_BACK * shoulder;
            for (ModelPart arm : new ModelPart[]{rightArm, leftArm}) {
                float[][] quads = geo.get(arm == rightArm ? "right_arm" : "left_arm");
                drawOffset(pose, vc, arm, filtered(quads, ARM_REST), 0, 0, 0, light, overlay, color);
                drawOffset(pose, vc, arm, filtered(quads, PAULDRON), 0, up, back, light, overlay, color);
            }
        } else {
            draw(pose, vc, rightArm, geo.get("right_arm"), light, overlay, color);
            draw(pose, vc, leftArm, geo.get("left_arm"), light, overlay, color);
        }
        // 0.1.8.0: hand cover (gauntlet below the wrist), drawn with the arm transform. Optional.
        if (FcsClientConfig.handArmorThirdPerson()) {
            draw(pose, vc, rightArm, geo.get("right_hand"), light, overlay, color);
            draw(pose, vc, leftArm, geo.get("left_hand"), light, overlay, color);
        }
        draw(pose, vc, rightLeg, geo.get("right_leg"), light, overlay, color);
        draw(pose, vc, leftLeg, geo.get("left_leg"), light, overlay, color);
    }

    /**
     * Draws the quads of one part whose centre passes {@code filter}, with the transform of
     * {@code part} (0.1.8.0: segmented suit-up of the Armory, for example the back unit and
     * the front plate of a chestplate). The filter receives the quad centre in part space
     * (pixels): {x, y, z, assembly group}. Group 0 is untagged, 1 face/front and 2 shell/back.
     */
    public static void drawFiltered(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads,
                                    Predicate<float[]> filter, int light, int overlay, int color) {
        if (quads == null || quads.length == 0) return;
        float[][] kept = filtered(quads, filter);
        boolean visible = part.visible;
        part.visible = true;
        try {
            draw(pose, vc, part, kept, light, overlay, color);
        } finally {
            part.visible = visible;
        }
    }

    /** 0.1.10.31: the kept quads of {@code filter} (as {@link #drawFiltered} draws them), for the seam light of the Armory. */
    public static float[][] segment(float[][] quads, Predicate<float[]> filter) {
        return quads == null ? null : filtered(quads, filter);
    }

    /** The visor sweep and the Armory faceplate lock share a seam. */
    public static boolean visor(float[] q) {
        return SuitFxRules.front(LOCKS.getOrDefault(q, 0), (q[2] + q[7] + q[12] + q[17]) * 0.25F, true);
    }

    /** 0.1.10.30: the quads of {@code filter} per geometry array (a weak key: a reload drops them with the old geometry). */
    private static final Map<float[][], Map<Predicate<float[]>, float[][]>> FILTERED = new WeakHashMap<>();

    static synchronized float[][] filtered(float[][] quads, Predicate<float[]> filter) {
        return FILTERED.computeIfAbsent(quads, q -> new IdentityHashMap<>()).computeIfAbsent(filter, f -> {
            List<float[]> kept = new ArrayList<>(quads.length);
            float[] centre = new float[4];
            for (float[] q : quads) {
                centre[0] = (q[0] + q[5] + q[10] + q[15]) / 4F;
                centre[1] = (q[1] + q[6] + q[11] + q[16]) / 4F;
                centre[2] = (q[2] + q[7] + q[12] + q[17]) / 4F;
                centre[3] = LOCKS.getOrDefault(q, 0);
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
        draw(pose, vc, part, quads, light, overlay, color, 0);
    }

    /** Project the field in standing-model space so that the hand and arm keep one scale across UV islands. */
    public static void drawPattern(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads, int color, boolean nano) {
        draw(pose, vc, part, quads, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, color, nano ? SuitFxRules.CELL_UV : SuitFxRules.WAVE_UV);
    }

    private static void draw(PoseStack pose, VertexConsumer vc, ModelPart part, float[][] quads,
                             int light, int overlay, int color, float pattern) {
        if (quads == null || quads.length == 0 || !part.visible || part.skipDraw) return;
        if (pattern == 0 && Bend.faces(pose, vc, part, quads, light, overlay, color)) return;      // 0.1.12: an older suit on a body with elbows
        pose.pushPose();
        part.translateAndRotate(pose);
        PoseStack.Pose last = pose.last();
        var pivot = part.getInitialPose();
        // PlayerModel declares slim shoulders at y=2.5. HumanoidModel.setupAnim and the field use y=2 on both skins.
        float standingY = Math.abs(pivot.x) == 5 && pivot.y == 2.5F ? 2 : pivot.y;
        for (float[] q : quads) {
            int tint = pattern == 0 ? ModulePanels.tint(q, color) : color;
            int plane = pattern == 0 ? -1 : SuitFxRules.plane(q[20], q[21], q[22]);
            for (int i = 0; i < 4; i++) {
                int k = i * 5;
                float u = q[k + 3], v = q[k + 4];
                if (plane != -1) {
                    u = (plane == 0 ? q[k + 2] + pivot.z : q[k] + pivot.x) * pattern;
                    v = (plane == 1 ? q[k + 2] + pivot.z : 24 - q[k + 1] - standingY) * pattern;
                }
                vc.addVertex(last, q[k] / 16F, q[k + 1] / 16F, q[k + 2] / 16F)
                    .setColor(tint)
                    .setUv(u, v)
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(last, q[20], q[21], q[22]);
            }
        }
        pose.popPose();
    }
}
