// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.armament.Hull;
import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (FORGE): the three suits on a body. {@link #draw} puts one piece of a suit on the bones of a {@link Frame}. What else has to know the surface of worn armour
 * (the field, the repair light, the pieces that fly in, an item that lies on the ground) asks for it in the older form, as faces on the six parts of the game's model:
 * {@link #rest} as it was built, {@link #live} as it is on the body in this picture.
 */
public final class Shells {
    private Shells() {}

    static final int FACE = Hull.FACE;

    static float[] still() { return Hull.still(); }

    /** One piece of a suit, from the space of the game's model on. {@code stack}: whose colours, whose glint; {@code lamp}: null when it is out. */
    static void draw(Arms.Suit suit, Predicate<ArmsModel.Part> what, Frame body, float[] gear, ItemStack stack, @Nullable SuitGlowLayer.Lamp lamp, PoseStack.Pose pose, Matrix4f into,
                     MultiBufferSource buffers, int light) {
        SuitPalette dye = SuitPalette.of(stack);
        draw(suit, what, body, gear, dye == null ? -1 : 0xFF000000 | dye.primary(), stack.hasFoil(), lamp, pose, into, buffers, light);
    }

    static void draw(Arms.Suit suit, Predicate<ArmsModel.Part> what, Frame body, float[] gear, int dye, boolean foil, @Nullable SuitGlowLayer.Lamp lamp, PoseStack.Pose pose, Matrix4f into,
                     MultiBufferSource buffers, int light) {
        ArmsModel m = Arms.model(suit.file);
        if (m == null) return;
        Brush to = new Brush(pose, into, buffers, light, OverlayTexture.NO_OVERLAY, suit.file, true, foil);
        to.dye = dye;
        if (lamp != null) {
            if (!lamp.own()) to.lampColour = 0xFF000000 | lamp.colour();
            to.lamp = (x, y, z) -> lamp.at(x, 24 - y, -z);
        }
        Matrix4f[] local = new Matrix4f[m.parts.size()];
        m.pose(gear, local);
        Matrix4f bone = new Matrix4f();
        for (ArmsModel.Part p : m.parts) if (what.test(p)) to.part(m, p, body.matrix(Bone.of(p.bone), bone).mul(local[p.index]), lamp == null ? 0 : lamp.on(p.bone), 1, 0);
        to.end();
    }

    /** One piece of what is worn without a suit. {@code charge}: what its battery holds, 0..1; its lamps live on that. */
    static void draw(Wear wear, Predicate<ArmsModel.Part> what, Frame body, float[] gear, float charge, boolean foil, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        ArmsModel m = Arms.model(wear.file);
        if (m == null) return;
        float[] now = gear.clone();
        now[Gear.ENERGY.ordinal()] = charge;
        Brush to = new Brush(pose, Frame.TO_GAME, buffers, light, OverlayTexture.NO_OVERLAY, wear.file, true, foil);
        Matrix4f[] local = new Matrix4f[m.parts.size()];
        m.pose(now, local);
        Matrix4f bone = new Matrix4f();
        for (ArmsModel.Part p : m.parts) if (what.test(p)) to.part(m, p, body.matrix(Bone.of(p.bone), bone).mul(local[p.index]), charge <= 0 ? 0 : .35F + .65F * charge, 1, 0);
        to.end();
    }

    // ---------------------------------------------------------------- the older form: faces on the six parts of the game's model, pixels from the pivot of each
    private record Key(String file, EquipmentSlot slot) { }

    private static final Map<Key, Map<String, float[][]>> REST = ClientState.perReload(new HashMap<>());
    private static final Map<Key, Assembly> BUILT = ClientState.perReload(new HashMap<>());

    /** As it was built; always the same map. */
    public static Map<String, float[][]> rest(Arms.Suit suit, EquipmentSlot slot) { return rest(suit.file, slot); }

    /** The same by the name of a file, for what is no suit. */
    public static Map<String, float[][]> rest(String file, EquipmentSlot slot) { return REST.computeIfAbsent(new Key(file, slot), k -> faces(file, slot, new Frame(), still(), false)); }

    /** What a piece comes in, when it flies to its wearer. */
    public static Assembly assembly(String file, EquipmentSlot slot) {
        return BUILT.computeIfAbsent(new Key(file, slot), k -> {
            var faces = rest(file, slot);
            ArmsModel m = Arms.model(file);
            Assembly a = m == null ? Assembly.plain(faces, Map.of()) : Assembly.of(m, p -> Arms.slot(p) == slot, faces);
            BakedArmorModel.own(a, faces);
            return a;
        });
    }

    /** As it is on {@code wearer} in this picture; null: as it was built. */
    @Nullable
    public static Map<String, float[][]> live(Arms.Suit suit, EquipmentSlot slot, LivingEntity wearer) {
        Stage now = Stage.of(wearer);
        if (now == null || !now.bent) return null;
        Map<String, float[][]> out = faces(suit.file, slot, now.frame, now.gear, true);
        Sockets.faces(suit, slot, wearer, now).forEach((joint, more) -> out.merge(joint, more, (a, b) -> {
            float[][] both = Arrays.copyOf(a, a.length + b.length);
            System.arraycopy(b, 0, both, a.length, b.length);
            return both;
        }));
        return out;
    }

    static Map<String, float[][]> faces(String file, EquipmentSlot slot, Frame body, float[] gear, boolean moved) {
        ArmsModel m = Arms.model(file);
        return m == null ? Map.of() : faces(m, p -> Arms.slot(p) == slot, new Vector3f(), body, gear, moved);
    }

    /** in: how far it is moved within the space of its bone. */
    static Map<String, float[][]> faces(ArmsModel m, Predicate<ArmsModel.Part> what, Vector3f in, Frame body, float[] gear, boolean moved) {
        return Hull.faces(m, what, in, body, gear, moved, q -> { if (!moved) LAMPS.add(q); });
    }

    // ---------------------------------------------------------------- what is not whole yet
    /** The faces of {@link #rest} that give light. */
    private static final Set<float[]> LAMPS = ClientState.perReload(Collections.newSetFromMap(new IdentityHashMap<>()));

    public static boolean lamp(float[] face) { return LAMPS.contains(face); }

    private static final Map<Key, Map<String, float[][]>> LIT = ClientState.perReload(new HashMap<>());

    /** Only the lamps of {@link #rest}. */
    public static Map<String, float[][]> lamps(Arms.Suit suit, EquipmentSlot slot) {
        return LIT.computeIfAbsent(new Key(suit.file, slot), k -> {
            Map<String, float[][]> out = new HashMap<>();
            rest(suit, slot).forEach((joint, faces) -> {
                float[][] lit = Arrays.stream(faces).filter(LAMPS::contains).toArray(float[][]::new);
                if (lit.length > 0) out.put(joint, lit);
            });
            return out;
        });
    }

    public static ResourceLocation skin(Arms.Suit suit) { return Arms.skin(suit.file); }

    public static ResourceLocation skin(String file) { return Arms.skin(file); }

    public static RenderType light(Arms.Suit suit) { return SiRenderTypes.WORN_LIGHT.apply(Arms.grey(suit.file)); }

    /** What of a suit is on the arm that its wearer sees: the plates of the shoulder are not in the picture. */
    static boolean onArm(ArmsModel.Part p, boolean right) { return p.bone.equals(right ? "upperarm_r" : "upperarm_l") || p.bone.equals(right ? "forearm_r" : "forearm_l") || p.bone.equals(right ? "hand_r" : "hand_l"); }

    private static final Map<Arms.Suit, float[][][]> ARMS = ClientState.perReload(new EnumMap<>(Arms.Suit.class));

    /** The faces of one arm as its wearer sees it, in the older form. */
    public static float[][] arm(Arms.Suit suit, boolean right) {
        return ARMS.computeIfAbsent(suit, s -> {
            float[][][] both = new float[2][][];
            ArmsModel m = Arms.model(s.file);
            for (int i = 0; i < 2; i++) {
                List<float[]> out = new ArrayList<>();
                Vector3f rest = (i == 0 ? Frame.Joint.RIGHT_ARM : Frame.Joint.LEFT_ARM).rest;
                if (m != null) for (ArmsModel.Part p : m.parts) if (onArm(p, i == 0)) for (float[] f : p.faces) {
                    float[] q = f.clone();
                    for (int c = 0; c < 20; c += 5) {
                        q[c] = f[c] - rest.x;
                        q[c + 1] = rest.y - f[c + 1];
                        q[c + 2] = -f[c + 2];
                    }
                    q[21] = -f[21];
                    q[22] = -f[22];
                    out.add(q);
                }
                both[i] = out.toArray(new float[0][]);
            }
            return both;
        })[right ? 0 : 1];
    }

    /** The sleeve of what is worn without a suit, before the eye of its wearer. */
    public static void drawArm(Wear wear, ModelPart arm, boolean right, ItemStack chest, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        Frame f = new Frame();
        f.read(right ? Frame.Joint.RIGHT_ARM : Frame.Joint.LEFT_ARM, arm.x, arm.y, arm.z, arm.xRot, arm.yRot, arm.zRot);
        draw(wear, p -> onArm(p, right), f, still(), 1, chest.hasFoil(), pose, buffers, light);
    }

    /** One arm of the chestplate before the eye of its wearer, on the {@code arm} of the game's model as it is posed. {@code hand}: with the cover of the hand. */
    public static void drawArm(Arms.Suit suit, ModelPart arm, boolean right, boolean hand, LivingEntity wearer, ItemStack chest, float partial, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        Frame f = new Frame();
        f.read(right ? Frame.Joint.RIGHT_ARM : Frame.Joint.LEFT_ARM, arm.x, arm.y, arm.z, arm.xRot, arm.yRot, arm.zRot);
        draw(suit, p -> onArm(p, right) && (hand || !p.bone.startsWith("hand")), f, still(), chest, SuitGlowLayer.lamp(wearer, EquipmentSlot.CHEST, partial), pose, Frame.TO_GAME, buffers, light);
    }
}
