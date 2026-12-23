// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldPipeline;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoFx;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The field on the surface of an electric suit (0.1.11.444; before: the hexagon ripple of every suit alike and the lattice shells of
 * the deflector). Each technology has its own order, which can be told without a colour: electric armour switches in squares, a
 * nano suit hands a hit on from cell to cell, over a quantum suit waves run and meet. Near to the eye the surface is never quite
 * still; hits, the start of the suit and the loss of coherence show at any distance the budget allows.
 *
 * <p>The faces go to {@link FieldFrame#skin} with their place on the standing body, so the pattern stays on the armour when the
 * wearer moves. A piece that is put on, or gets its first energy, comes up from the core; one that runs empty goes out back to it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SuitFieldLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Up to here the resting pattern can be made out, and beyond this nothing. */
    private static final float NEAR = 16, FAR = 72;
    private static final float HIT_SECONDS = 1.1F, BOOT_SECONDS = 1.25F, END_SECONDS = 0.8F;
    /** As many as body.fsh adds up. */
    private static final int HITS = 6;

    /** A hit at a place on the standing body. */
    private record Hit(float x, float y, float z, float strength, float shift, double born) {}

    private static final class State {
        final List<Hit> hits = new ArrayList<>();
        double boot = -99, lostUntil = -99;
    }

    private static final Map<Integer, State> STATES = ClientState.perLevel(new HashMap<>());

    public SuitFieldLayer(RenderLayerParent<T, M> parent) { super(parent); }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins())
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new SuitFieldLayer<>(renderer));
        if (event.getRenderer(EntityType.ARMOR_STAND) instanceof LivingEntityRenderer renderer && renderer.getModel() instanceof HumanoidModel)
            renderer.addLayer(new SuitFieldLayer(renderer));
    }

    // ------------------------------------------------------------------ what happens to a suit

    private static State state(int entity) { return STATES.computeIfAbsent(entity, k -> new State()); }

    /** The suit took a blow. @param from unit vector in the world, to where it came from; @param shift +1 it was thrown back, -1 it was swallowed */
    public static void hit(int entity, Vec3 from, float strength, float shift) {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(entity);
        if (!(e instanceof LivingEntity body) || !FcsClientConfig.hitRipple()) return;
        double yaw = Math.toRadians(body.yBodyRot);
        float[] at = new float[3];
        FieldFrame.onBody((float) from.x, (float) from.y, (float) from.z, (float) Math.cos(yaw), (float) Math.sin(yaw), at, 0);
        float up = 1.12F + at[1] * 0.75F;   // a fall comes from below, to the soles
        List<Hit> hits = state(entity).hits;
        if (hits.size() >= HITS) hits.remove(0);
        hits.add(new Hit(at[0] * 0.30F, Math.max(0.05F, Math.min(1.85F, up)), at[2] * 0.24F, strength, shift, FieldPipeline.now()));
    }

    /** The suit starts: the field comes up from the core. */
    public static void boot(LivingEntity e) { state(e.getId()).boot = FieldPipeline.now(); }

    /** The core of the suit is out of step for so long. */
    public static void lost(int entity, float seconds) { state(entity).lostUntil = FieldPipeline.now() + seconds; }

    public static void found(int entity) {
        State s = STATES.get(entity);
        if (s != null) s.lostUntil = -99;
    }

    /** 0..1 as the others can know it: the own core tells more than that. */
    public static float coherence(Entity e, double now) {
        if (e == Minecraft.getInstance().player) return QuantumClient.sharpness();
        State s = STATES.get(e.getId());
        return s != null && now < s.lostUntil ? 0.12F : 1;
    }

    /** Gives the hits on a suit to the frame, for a skin that follows. Returns how many. */
    public static int sources(FieldFrame f, int entity, double now) {
        State s = STATES.get(entity);
        int hits = 0;
        if (s != null) for (Hit h : s.hits) {
            float age = (float) (now - h.born);
            if (age < 0 || f.impacts() >= FieldFrame.IMPACTS) continue;
            f.hit(h.x, h.y, h.z, age, h.strength, h.shift);
            hits++;
        }
        return hits;
    }

    /** The light of the field on the own arm in first person (ARGB, additive), 0 when it rests. */
    public static int armLight(LivingEntity wearer, float partial) {
        State s = STATES.get(wearer.getId());
        ItemStack chest = wearer.getItemBySlot(EquipmentSlot.CHEST);
        if (s == null || !(chest.getItem() instanceof AbstractElectricArmor)) return 0;
        double now = FieldPipeline.now(partial);
        float light = 0, boot = (float) (now - s.boot) / BOOT_SECONDS;
        for (Hit h : s.hits) light = Math.max(light, h.strength * FieldFrame.smooth(0, 0.06F, (float) (now - h.born)) * (float) Math.exp(-(now - h.born) * 5));
        if (boot > 0.2F && boot < 1) light = Math.max(light, (float) Math.sin(Math.PI * (boot - 0.2F) / 0.8F));
        if (now < s.lostUntil) light = Math.max(light, 0.12F + 0.25F * (Math.floorMod((int) (now * 17) * 7919, 5) == 0 ? 1 : 0));   // out of step: it stutters
        light = Math.min(1, light * FcsClientConfig.quantumFx());
        if (light < 0.02F) return 0;
        SuitPalette palette = SuitPalette.of(chest);
        String name = SuitGlowLayer.modelOf(chest);
        return 0xFF000000 | SuitGlowRules.scale(palette != null ? palette.accent() : name != null && name.startsWith("nano") ? SuitGlowRules.NANO : SuitGlowRules.QUANTUM, light) & 0xFFFFFF;
    }

    /** Once a tick: what is over goes. */
    static void prune() {
        double now = FieldPipeline.now();
        STATES.values().removeIf(s -> {
            s.hits.removeIf(h -> now - h.born > HIT_SECONDS);
            return s.hits.isEmpty() && now - s.boot > BOOT_SECONDS && now > s.lostUntil;
        });
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        FieldFrame frame = FieldPipeline.open();
        if (frame != null && !entity.isInvisible() && !NanoFx.redrawing()) draw(frame, getParentModel(), pose, entity, partial);
    }

    private static void draw(FieldFrame f, HumanoidModel<?> parent, PoseStack pose, LivingEntity e, float partial) {
        double far = f.distanceTo(e.getX(), e.getY() + 1, e.getZ()), now = FieldPipeline.now(partial);
        if (far > FAR) return;
        State s = STATES.get(e.getId());
        float boot = s == null ? 1 : FieldFrame.sat((float) (now - s.boot) / BOOT_SECONDS), coherence = coherence(e, now);
        float rest = f.detail == 0 || !FcsClientConfig.suitGlow() ? 0 : 0.6F * (1 - FieldFrame.smooth(NEAR * 0.6F, NEAR, (float) far));
        boolean event = boot < 1 || coherence < 0.5F;
        if (event) rest = 1;
        if (s != null && !s.hits.isEmpty()) {
            rest = Math.max(rest, 0.95F);
            event = true;
        }
        for (int i = 0; i < 4; i++) {
            float on = SuitGlowLayer.since(e, SLOTS[i]), off = SuitGlowLayer.sinceOff(e, SLOTS[i]);
            BOOTS[i] = on < 0 ? boot : Math.min(boot, on / BOOT_SECONDS);
            ENDS[i] = off < 0 ? 1 : Math.min(1, off / END_SECONDS);
            event |= BOOTS[i] < 1 || ENDS[i] < 1;
        }
        // at rest it has a budget of its own; the first frame of an event may still run on that
        boolean calm = rest > 0.01F && FxBudget.allowResting(e);
        if (!(event && FxBudget.allow(e)) && !calm) return;
        int first = f.impacts(), hits = sources(f, e.getId(), now);
        for (int i = 0; i < 4; i++) piece(f, parent, pose, e, SLOTS[i], partial, BOOTS[i] < 1 ? 1 : rest, BOOTS[i], ENDS[i], coherence, first, hits);
        f.light(1);
    }

    /** By slot, of the body that is drawn now: how far the field has come up; how far it has gone out. */
    private static final float[] BOOTS = new float[4], ENDS = new float[4];

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void piece(FieldFrame f, HumanoidModel<?> parent, PoseStack pose, LivingEntity e, EquipmentSlot slot, float partial, float light, float boot,
                              float end, float coherence, int first, int hits) {
        ItemStack stack = e.getItemBySlot(slot);
        if (!(stack.getItem() instanceof AbstractElectricArmor)) return;
        float charge = SuitGlowLayer.charge(stack);
        if (charge <= 0) {   // no energy, no field; it goes out as it came, back to the core
            if (end >= 1) return;
            light = 1.2F;
            boot = 1 - end;
            coherence = 0.35F * (1 - end);
            charge = 0.05F;
        }
        if (light <= 0.01F) return;
        String name = SuitGlowLayer.modelOf(stack);
        int order = name == null ? 0 : name.startsWith("nano") ? 1 : 2;
        SuitPalette palette = SuitPalette.of(stack);
        int rgb = SuitGlowRules.colour(palette != null ? palette.accent() : order == 0 ? SuitGlowRules.AMBER : order == 1 ? SuitGlowRules.NANO : SuitGlowRules.QUANTUM, charge);
        f.tint((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, light);
        var skin = new FieldFrame.Skin(order, order == 2 ? coherence : 1, boot, f.time, first, hits, false);
        if (name == null) {
            plain(f, skin, parent, pose, slot);
            return;
        }
        BakedArmorModel model = SuitGlowLayer.model(name);
        Map<String, float[][]> parts = model.wornGeometry(e, partial);
        ((HumanoidModel) parent).copyPropertiesTo(model);
        if (order == 2) QuantumWornMounts.skin(f, skin, model, pose, e, slot, partial);
        boolean hands = FcsClientConfig.handArmorThirdPerson();
        switch (slot) {
            case HEAD -> part(f, skin, pose, model.head, parts.get("head"), 0, 0, 0);
            case CHEST -> {
                part(f, skin, pose, model.body, parts.get("body"), 0, 0, 0);
                part(f, skin, pose, model.rightArm, parts.get("right_arm"), -5, 2, 0);
                part(f, skin, pose, model.leftArm, parts.get("left_arm"), 5, 2, 0);
                if (hands) {
                    part(f, skin, pose, model.rightArm, parts.get("right_hand"), -5, 2, 0);
                    part(f, skin, pose, model.leftArm, parts.get("left_hand"), 5, 2, 0);
                }
            }
            default -> {
                if (slot == EquipmentSlot.LEGS) part(f, skin, pose, model.body, parts.get("body"), 0, 0, 0);
                part(f, skin, pose, model.rightLeg, parts.get("right_leg"), -1.9F, 12, 0);
                part(f, skin, pose, model.leftLeg, parts.get("left_leg"), 1.9F, 12, 0);
            }
        }
    }

    /** Packs, goggles and jetpacks have the shape of vanilla armour: its boxes. */
    private static void plain(FieldFrame f, FieldFrame.Skin skin, HumanoidModel<?> parent, PoseStack pose, EquipmentSlot slot) {
        if (slot == EquipmentSlot.HEAD) part(f, skin, pose, parent.head, HEAD_BOX, 0, 0, 0);
        else if (slot == EquipmentSlot.CHEST) part(f, skin, pose, parent.body, BODY_BOX, 0, 0, 0);
    }

    private static final float[][] HEAD_BOX = box(-5, -9, -5, 5, 1, 5), BODY_BOX = box(-5, -1, -3, 5, 13, 3);

    /** Faces as those of {@link BakedArmorModel}: four corners of x y z u v, and the normal. */
    private static float[][] box(float x0, float y0, float z0, float x1, float y1, float z1) {
        float[][] faces = new float[6][];
        float[] lo = {x0, y0, z0}, hi = {x1, y1, z1};
        for (int i = 0; i < 6; i++) {
            int axis = i / 2, u = (axis + 1) % 3, v = (axis + 2) % 3;
            float[] q = faces[i] = new float[23];
            for (int c = 0; c < 4; c++) {
                q[c * 5 + axis] = i % 2 == 0 ? lo[axis] : hi[axis];
                q[c * 5 + u] = c == 1 || c == 2 ? hi[u] : lo[u];
                q[c * 5 + v] = c > 1 ? hi[v] : lo[v];
            }
            q[20 + axis] = i % 2 == 0 ? -1 : 1;
        }
        return faces;
    }

    private static final float[] QUAD = new float[36];
    private static final Vector3f POINT = new Vector3f();

    /** @param px where the part hangs on the standing body, in pixels */
    private static void part(FieldFrame f, FieldFrame.Skin skin, PoseStack pose, ModelPart part, float @Nullable [][] quads, float px, float py, float pz) {
        if (quads == null || !part.visible || part.skipDraw) return;
        pose.pushPose();
        part.translateAndRotate(pose);
        surface(f, skin, pose, quads, px, py, pz);
        pose.popPose();
    }

    static void surface(FieldFrame f, FieldFrame.Skin skin, PoseStack pose, float[][] quads, float px, float py, float pz) {
        var last = pose.last();
        for (float[] q : quads) {
            last.normal().transform(q[20], q[21], q[22], POINT).normalize();
            float nx = POINT.x, ny = POINT.y, nz = POINT.z;
            for (int i = 0; i < 4; i++) {
                int from = i * 5, to = i * 9;
                last.pose().transformPosition(q[from] / 16F, q[from + 1] / 16F, q[from + 2] / 16F, POINT);
                QUAD[to] = POINT.x;
                QUAD[to + 1] = POINT.y;
                QUAD[to + 2] = POINT.z;
                QUAD[to + 3] = (q[from] + px) / 16F;
                QUAD[to + 4] = (24 - q[from + 1] - py) / 16F;
                QUAD[to + 5] = (q[from + 2] + pz) / 16F;
                QUAD[to + 6] = nx;
                QUAD[to + 7] = ny;
                QUAD[to + 8] = nz;
            }
            f.skin(skin, QUAD);
        }
    }
}
