// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.armament.Worn;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.client.suit.flight.ThrustLight;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.suit.FlightVisual;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import com.miophas.singularity_iteration.common.suit.SuitAnimation;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Worn quantum equipment. Item renders and idle pieces use the ordinary stowed bake.
 *
 * <p>0.1.11.125 (armour and flight overhaul E2): the moving parts follow the suit's own animation clips
 * ({@code animations/quantum_armor.animation.json}) through a {@link FlightVisual} state machine per flyer (stowed, hover,
 * maneuver, high speed): the head ring is bone {@code armorHead_float}, the back wing {@code armorBody_float}, the pods and
 * their rails {@code module_mach_pod_left/right}, the pod glows {@code module_mach_pod_*_glow}, the boot strips
 * {@code module_flight_boots_*_glow}; the pivots come from {@code geo/quantum_armor.geo.json}. A clip's position is in
 * pixels with +y up (drawn with y down), its x rotation in degrees about the bone's pivot. The pods now swing out at the
 * sound barrier (they used to follow the full-burn throttle).
 */
public final class QuantumWornMounts {
    private QuantumWornMounts() {}
    private static final ResourceLocation MODEL = id("armor_models/quantum_mounts.json");
    // All four pieces share the same approved atlas; existing per-piece palette layers still apply.
    private static final ResourceLocation GLOW = id("textures/models/armor/quantum_mounts_glow.png");
    private record Textures(ResourceLocation base, ResourceLocation plates, ResourceLocation accent) {
        Textures(String piece) {
            this(tex(piece, ""), tex(piece, "_plating"), tex(piece, "_accent"));
        }
    }
    private static final Map<EquipmentSlot, Textures> SHELL = Map.of(
        EquipmentSlot.HEAD, new Textures("helmet"), EquipmentSlot.CHEST, new Textures("chestplate"),
        EquipmentSlot.LEGS, new Textures("leggings"), EquipmentSlot.FEET, new Textures("boots"));
    private record Mount(String kind, String id, EquipmentSlot slot, String part, float[][] faces, boolean moving) {}
    private record Geometry(List<Mount> mounts, QuantumRig rig) {}
    private record Overlay(PoseStack.Pose transform, Mount mount, int accent, int emission) {}
    private static Geometry data;
    private static final Map<Map<String,float[][]>, Map<String,float[][]>> STATIONARY = ClientState.perReload(new IdentityHashMap<>());
    private static final Map<Map<String,float[][]>, Map<FrameCore, Map<String,float[][]>>> DISPLAY =
        ClientState.perReload(new IdentityHashMap<>());

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, path); }
    private static ResourceLocation tex(String piece, String suffix) { return id("textures/models/armor/quantum_" + piece + suffix + ".png"); }
    static {
        ClientState.onReload(() -> { data = null; clips = null; pivots = null; });
    }

    // ---- 0.1.11.125 (E2): the animation clips, the bone pivots and one flight state per flyer
    private static final ResourceLocation ANIMATIONS = id("animations/quantum_armor.animation.json");
    private static final ResourceLocation GEO = id("geo/quantum_armor.geo.json");
    private static Map<String, SuitAnimation.Clip> clips;
    private static Map<String, float[]> pivots;
    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<FlightVisual> STATES = ClientState.perLevel(new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>());

    static Map<String, SuitAnimation.Clip> clips() {
        if (clips != null) return clips;
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(ANIMATIONS)) {
            clips = SuitAnimation.parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.warn("Cannot load quantum armor animations {}", ANIMATIONS, e);
            clips = Map.of();
        }
        return clips;
    }

    /** The pivot of a bone of the geometry, in model pixels (y down from the body pivot at 24). */
    private static float[] pivot(String bone, float[] fallback) {
        if (pivots == null) {
            var out = new HashMap<String, float[]>();
            try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(GEO)) {
                var geo = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
                for (var b : geo.getAsJsonArray("bones")) {
                    var o = b.getAsJsonObject();
                    if (!o.has("pivot")) continue;
                    var pv = o.getAsJsonArray("pivot");
                    out.put(o.get("name").getAsString(), new float[]{pv.get(0).getAsFloat(), 24F - pv.get(1).getAsFloat(), pv.get(2).getAsFloat()});
                }
            } catch (Exception e) {
                Singularity_Iteration.LOGGER.warn("Cannot load quantum armor geometry {}", GEO, e);
            }
            pivots = out;
        }
        return pivots.getOrDefault(bone, fallback);
    }

    /** The flyer's state, brought up to now; null for anything but a player in a quantum chestplate. */
    @Nullable
    static FlightVisual state(@Nullable LivingEntity e, float partial) {
        if (!(e instanceof Player p) || !SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST))) return null;
        FlightVisual s = STATES.computeIfAbsent(p.getId(), k -> new FlightVisual());
        boolean flying = flying(e) && FcsClientConfig.suitGimmicks();
        float throttle = flying ? Flyers.throttleOf(p, partial) : 0;
        boolean pods = NozzleDraw.variant(e) != QuantumNozzles.Variant.GRAVITON;
        s.update(FlightVisual.mode(flying, throttle, flying && Flyers.supersonic(p), pods), now(e, partial));
        if (STATES.size() > 256) STATES.clear();
        return s;
    }

    private static double now(LivingEntity e, float partial) { return (e.tickCount + partial) / 20.0; }

    /** A channel of a bone now, or the rest value with no state. */
    private static float[] bone(@Nullable FlightVisual s, LivingEntity e, float partial, String bone, String channel) {
        if (s == null) return channel.equals("scale") ? new float[]{1, 1, 1} : new float[]{0, 0, 0};
        return s.sample(clips(), bone, channel, now(e, partial));
    }

    private static Geometry geometry() {
        if (data != null) return data;
        var mounts = new ArrayList<Mount>();
        var rig = new QuantumRig();
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(MODEL)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            var parts = BakedArmorModel.parse(root);
            for (var entry : root.getAsJsonArray("segments")) {
                var s = entry.getAsJsonObject();
                float[][] faces = parts.get(s.get("name").getAsString());
                if (faces == null || faces.length == 0) throw new IllegalArgumentException("Empty mount " + s);
                var mount = new Mount(s.get("kind").getAsString(), s.get("id").getAsString(),
                    EquipmentSlot.byName(s.get("slot").getAsString()), s.get("part").getAsString(), faces,
                    s.get("moving").getAsBoolean());
                mounts.add(mount);
                if (mount.moving) rig.bind(mount.part, mount.faces);
            }
        } catch (Exception e) {
            Singularity_Iteration.LOGGER.warn("Cannot load quantum armor mounts {}", MODEL, e);
            return data = new Geometry(List.of(), new QuantumRig());
        }
        mounts.sort(Comparator.comparing(Mount::slot));
        return data = new Geometry(List.copyOf(mounts), rig);
    }

    @Nullable
    private static FrameCore visibleCore(ItemStack stack) {
        if (!FcsClientConfig.coreAttachments() || !ArmorFeatureState.isEnabled(stack, FrameCore.KEY_VISUAL)) return null;
        return FrameCores.core(stack);
    }

    /** Item and armory displays do not run the worn layer. Include the selected core exactly once. */
    public static Map<String, float[][]> stowedCore(ItemStack stack, Map<String, float[][]> shell) {
        if (shell.isEmpty() || !SuitModules.isQuantumPiece(stack)) return shell;
        FrameCore core = visibleCore(stack);
        if (core == null || core.slot() != SuitModules.slotOf(stack)) return shell;
        return DISPLAY.computeIfAbsent(shell, k -> new EnumMap<>(FrameCore.class)).computeIfAbsent(core, key -> {
            var result = new HashMap<>(shell);
            for (Mount m : geometry().mounts) {
                if (m.slot == key.slot() && m.kind.equals("frame_core") && m.id.equals(key.id()))
                    result.merge(m.part, m.faces, QuantumRig::join);
            }
            return result.equals(shell) ? shell : result;
        });
    }

    private static boolean flying(@Nullable LivingEntity e) {
        return e instanceof Player p && Flyers.inManeuver(p)
            && SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST));
    }

    /**
     * How far the pods are out, 0..1: their x rotation in the clips over {@link QuantumNozzles#POD_ANGLE} (0.1.11.125, E2:
     * from the animation; it was the full-burn throttle). The main nozzles ({@link QuantumNozzles#chest}) follow it.
     */
    public static float podOpening(LivingEntity e, float partial) {
        FlightVisual s = state(e, partial);
        if (s == null || !FcsClientConfig.suitGimmicks() || NozzleDraw.variant(e) == QuantumNozzles.Variant.GRAVITON) return 0;
        return Mth.clamp(bone(s, e, partial, "module_mach_pod_left", "rotation")[0] / QuantumNozzles.POD_ANGLE, 0, 1);
    }

    /** A flying wearer redraws the halo, wings and two pods in their animated positions. */
    public static Map<String,float[][]> stationaryGeometry(ResourceLocation source, Map<String,float[][]> all,
                                                           @Nullable LivingEntity entity, float partial) {
        if (!source.getNamespace().equals(Singularity_Iteration.MOD_ID)) return all;
        return switch (source.getPath()) {
            case "armor_models/quantum_helmet.json", "armor_models/quantum_chestplate.json",
                 "armor_models/quantum_apex_helmet.json", "armor_models/quantum_apex_chestplate.json" ->
                posed(entity, partial) ? STATIONARY.computeIfAbsent(all, geometry().rig::stationary) : all;
            default -> all;
        };
    }

    /** The glow of the head ring and the wing rises and falls with the 3.2 s float of the hover. @param weight 1 in a full hover */
    private static float breath(double t, float weight) {
        return 1 - Mth.clamp(weight, 0, 1) * 0.3F * (0.5F - 0.5F * (float) Math.cos(2 * Math.PI * t / 3.2));
    }

    /**
     * 0.1.11.126 (E3): how much the flyer hovers, 0..1: the hover clip's boot-strip glow, which the flight state machine
     * crossfades in and out.
     */
    public static float hoverWeight(LivingEntity e, float partial) {
        FlightVisual s = state(e, partial);
        if (s == null || s.mode() != FlightVisual.Mode.HOVER && !s.posed(now(e, partial), clips())) return 0F;
        return Mth.clamp(bone(s, e, partial, "module_flight_boots_left_glow", "scale")[1], 0, 1);
    }

    /** True while the moving parts are drawn by this class (in flight, or folding back after it). */
    private static boolean posed(@Nullable LivingEntity e, float partial) {
        FlightVisual s = state(e, partial);
        return s != null && FcsClientConfig.suitGimmicks() && s.posed(now(e, partial), clips());
    }

    public static void draw(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers, int light,
                            LivingEntity entity, float partial) {
        draw(model, pose, buffers, light, entity, partial, null);
    }
    public static void drawArm(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers, int light,
                               LivingEntity entity, float partial, boolean right) {
        draw(model, pose, buffers, light, entity, partial, right ? "right" : "left");
    }

    /** Apply the same transform to the visible plate, emission and the field that runs across it. */
    private static void animate(PoseStack pose, Mount m, @Nullable FlightVisual visual, LivingEntity entity, float partial) {
        String animated = switch (m.kind) {
            case "wing" -> "armorBody_float";
            case "halo" -> "armorHead_float";
            case "mach_pod", "mach_rail" -> "module_mach_pod_" + m.id;
            default -> null;
        };
        if (animated == null) return;
        float[] at = bone(visual, entity, partial, animated, "position");
        pose.translate(at[0] / 16F, -at[1] / 16F, at[2] / 16F);
        float rotation = bone(visual, entity, partial, animated, "rotation")[0];
        if (rotation == 0) return;
        float[] pv = pivot(animated, new float[]{0, QuantumNozzles.POD_HINGE_Y, QuantumNozzles.POD_HINGE_Z});
        pivotX(pose, pv[1], pv[2], rotation);
    }

    /** The stowed shell already contributes its fixed faces. Only the detached hardware and socketed core remain. */
    static void skin(FieldFrame frame, FieldFrame.Skin skin, HumanoidModel<?> model, PoseStack pose,
                     LivingEntity entity, EquipmentSlot slot, float partial) {
        if (slot != EquipmentSlot.CHEST && slot != EquipmentSlot.HEAD) return;
        ItemStack stack = entity.getItemBySlot(slot);
        if (!SuitModules.isQuantumPiece(stack) || Worn.suit(entity, slot) != null || Fittings.closing(entity, slot, partial)) return;
        FrameCore core = visibleCore(stack);
        boolean moving = posed(entity, partial);
        if (!moving && core == null) return;
        FlightVisual visual = moving ? state(entity, partial) : null;
        for (Mount m : geometry().mounts) {
            if (m.slot != slot || !(m.moving ? moving : core != null && m.kind.equals("frame_core") && core.id().equals(m.id))) continue;
            ModelPart part = m.part.equals("head") ? model.head : model.body;
            if (!part.visible || part.skipDraw) continue;
            pose.pushPose();
            part.translateAndRotate(pose);
            if (m.moving) animate(pose, m, visual, entity, partial);
            SuitFieldLayer.surface(frame, skin, pose, m.faces, 0, 0, 0);
            pose.popPose();
        }
    }

    private static void draw(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers, int light,
                             LivingEntity entity, float partial, @Nullable String arm) {
        if (!SuitModules.isQuantumPiece(entity.getItemBySlot(EquipmentSlot.CHEST))
            && (arm != null || (!SuitModules.isQuantumPiece(entity.getItemBySlot(EquipmentSlot.HEAD))
            && !SuitModules.isQuantumPiece(entity.getItemBySlot(EquipmentSlot.LEGS))
            && !SuitModules.isQuantumPiece(entity.getItemBySlot(EquipmentSlot.FEET))))) return;
        boolean flying = flying(entity);
        FlightVisual visual = state(entity, partial);
        boolean moving = posed(entity, partial);
        boolean glow = FcsClientConfig.suitGlow();
        boolean hands = arm == null ? FcsClientConfig.handArmorThirdPerson() : FcsClientConfig.handArmorFirstPerson();
        String prefix = arm == null ? null : arm + "_";
        Map<String, Float> jets = Map.of();
        if (entity instanceof Player p && SuitModules.isQuantumPiece(p.getItemBySlot(EquipmentSlot.CHEST))) {
            if (flying && (glow || arm == null && FcsClientConfig.motionFx())) {
                var nozzles = NozzleDraw.worn(p, partial);
                float[] powers = Flyers.nozzleOutput(p, nozzles, partial);
                if (powers != null) {
                    if (arm == null) ThrustLight.maneuver(p, model, pose, nozzles, powers);
                    if (glow) {
                        jets = new HashMap<>();
                        for (int i = 0; i < powers.length; i++) if (powers[i] > .02F) jets.put(nozzles.get(i).name(), powers[i]);
                    }
                }
            } else if (!flying && arm == null) {
                ThrustLight.quantum(p, model, pose, partial);
            }
        }
        // Sorted by slot: the basic plates of a piece form one batch. Draw palette accents and
        // emission afterwards so an immediate buffer never has to alternate materials per mount.
        List<Overlay> overlays = null;
        EquipmentSlot last = null;
        ItemStack stack = ItemStack.EMPTY;
        SuitPalette palette = null;
        boolean quantum = false;
        float charged = 0;
        float strength = glow ? FcsClientConfig.suitGlowStrength() : 0;
        for (Mount m : geometry().mounts()) {
            if (prefix != null && (m.slot != EquipmentSlot.CHEST || !m.part.startsWith(prefix))) continue;
            if (!hands && m.part.endsWith("_hand")) continue;
            if (m.moving && !moving) continue;
            if (last != m.slot) {
                last = m.slot;
                stack = entity.getItemBySlot(m.slot);
                quantum = SuitModules.isQuantumPiece(stack) && Worn.suit(entity, m.slot) == null && !Fittings.closing(entity, m.slot, partial);      // 0.1.11.463: they unfold from the whole suit
                if (quantum) {
                    palette = SuitPalette.of(stack);
                    charged = SuitModules.energy(stack) > 0 ? 1F : 0;
                }
            }
            if (!quantum) continue;
            ModelPart part = switch (m.part) {
                case "head" -> model.head; case "body" -> model.body;
                case "left_arm","left_hand" -> model.leftArm; case "right_arm","right_hand" -> model.rightArm;
                case "left_leg" -> model.leftLeg; case "right_leg" -> model.rightLeg;
                default -> null;
            };
            if (part == null || !part.visible || part.skipDraw) continue;
            float intensity = charged;
            boolean surface = true;
            switch (m.kind) {
                // Fallback for other resource packs with separate external hardware.
                case "unit", "unit_mk2" -> {
                    if (SuitModules.tier(stack, m.id) < (m.kind.equals("unit_mk2") ? 2 : 1)) continue;
                    intensity = ModuleSignals.level(entity, stack, m.id, partial);
                }
                case "bay" -> { if (SuitModules.bayLevel(stack) == 0) continue; }
                case "frame_core" -> {
                    var core = visibleCore(stack);
                    if (core == null || !core.id().equals(m.id)) continue;
                    if (core.isSolar()) intensity = ArmorFeatureState.isEnabled(stack, FrameCore.KEY_SOLAR)
                        && entity.level().isDay() && entity.level().canSeeSky(entity.blockPosition().above()) ? 1F : 0F;
                }
                case "halo", "wing" -> {
                    if (!moving) continue;
                    // 0.1.11.126 (E3): their glow breathes with the float while hovering
                    intensity *= breath(now(entity, partial), hoverWeight(entity, partial));
                }
                case "mach_pod", "mach_rail" -> {
                    if (!moving) continue;
                    intensity *= bone(visual, entity, partial, "module_mach_pod_" + m.id + "_glow", "scale")[1];   // lit when deployed
                }
                case "hover_strip" -> {
                    if (!moving || !glow) continue;
                    // The physical aperture is always in the boot. Crossfade only its light.
                    surface = false;
                    intensity *= bone(visual, entity, partial, "module_flight_boots_" + m.id + "_glow", "scale")[1];
                    if (intensity <= .01F) continue;
                }
                case "rcs" -> { intensity = jets.getOrDefault(m.id, 0F); if (intensity == 0) continue; surface = false; }
                default -> { continue; }
            }
            pose.pushPose();
            part.translateAndRotate(pose);
            if (m.moving) animate(pose, m, visual, entity, partial);
            if (surface) {
                var tex = SHELL.get(m.slot);
                render(pose.last(), buffers.getBuffer(RenderType.armorCutoutNoCull(palette == null ? tex.base : tex.plates)),
                    m.faces, light, palette == null ? -1 : 0xFF000000 | palette.primary());
            }
            int accent = surface && palette != null ? 0xFF000000 | palette.accent() : 0;
            float level = Math.min(1F, intensity * strength);
            if (accent != 0 || level > .001F) {
                if (overlays == null) overlays = new ArrayList<>();
                int tint = palette == null ? 0xFFFFFF : palette.accent();
                int emission = level > .001F ? 0xFF000000 | SuitGlowRules.scale(tint, level) : 0;
                overlays.add(new Overlay(pose.last().copy(), m, accent, emission));
            }
            pose.popPose();
        }
        if (overlays == null) return;
        for (Overlay o : overlays) if (o.accent != 0) {
            var buf = buffers.getBuffer(RenderType.armorCutoutNoCull(SHELL.get(o.mount.slot).accent));
            render(o.transform, buf, o.mount.faces, light, o.accent);
        }
        VertexConsumer eyes = null;
        for (Overlay o : overlays) if (o.emission != 0) {
            if (eyes == null) eyes = buffers.getBuffer(RenderType.eyes(GLOW));
            render(o.transform, eyes, o.mount.faces, LightTexture.FULL_BRIGHT, o.emission);
        }
    }

    private static void pivotX(PoseStack pose, float y, float z, float degrees) {
        pose.translate(0,y / 16F,z / 16F);
        pose.mulPose(Axis.XP.rotationDegrees(degrees));
        pose.translate(0,-y / 16F,-z / 16F);
    }
    private static void render(PoseStack.Pose last, VertexConsumer out, float[][] faces, int light, int color) {
        for (var q : faces) for (int i = 0; i < 20; i += 5)
            out.addVertex(last,q[i] / 16F,q[i+1] / 16F,q[i+2] / 16F).setColor(color)
                .setUv(q[i+3],q[i+4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(last,q[20],q[21],q[22]);
    }
}
