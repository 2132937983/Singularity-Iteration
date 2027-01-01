// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.advent.Choreography;
import com.miophas.singularity_iteration.common.advent.Plan;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.advent.Welcome;
import com.miophas.singularity_iteration.common.armament.Wear;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.client.armament.Arms;
import com.miophas.singularity_iteration.common.client.armament.Bend;
import com.miophas.singularity_iteration.common.client.armament.Shells;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.463: one piece of armour that comes or goes, taken apart: its parts, their plan, and which of them are home. */
public final class Fitting {
    final ArmoryPieceEntity piece;
    /** Null: a model that cannot be taken apart. */
    @Nullable Choreography way;
    /** What its wearer does about it. */
    @Nullable Welcome welcome;
    /** Up to when its blows have been felt, in ticks from the contact. */
    private float felt = Float.NaN;
    /** Null: armour without parts of its own; then {@link #shell} has its faces. */
    @Nullable BakedArmorModel baked;
    Map<String, float[][]> shell = Map.of();
    /** 0.1.12: what it is, when it is ours and not of the three suits. */
    @Nullable Wear worn;
    /** For a piece that nobody is there to wear. */
    final Body alone = new Body();
    Choreography.Place[] places = {};
    /** Its wearer looks out of it: what is home is not drawn. */
    boolean hidden;
    /** What was heard last of it, in ticks from the contact. */
    public float heard = Float.NEGATIVE_INFINITY;
    private long made;
    private ItemStack of = ItemStack.EMPTY;
    private int detail = -1;
    /** This item has nothing to draw in parts: it is not asked again. */
    private boolean failed;

    Fitting(ArmoryPieceEntity piece) { this.piece = piece; }

    int detail() { return detail; }

    /** When its parts do what; null when it has none. */
    @Nullable
    public Choreography way() { return way; }

    /** Builds what is needed once, and again when the item or the detail changes. False: there is nothing to draw in parts. */
    boolean ready(LivingEntity wearer, int wanted) {
        ItemStack stack = piece.item();
        Plan plan = piece.plan();
        if (made == plan.pack() && of.getItem() == stack.getItem() && (failed || way != null && wanted == detail)) return !failed;
        made = plan.pack();
        of = stack;
        detail = wanted;
        way = null;
        failed = true;
        Assembly a = null;
        baked = null;
        HumanoidModel<LivingEntity> base = Fittings.base(piece.piece().slot);
        worn = Arms.wear(stack);
        if (worn != null) {                                                       // 0.1.12: it has parts after all
            shell = Shells.rest(worn.file, piece.piece().slot);
            a = Shells.assembly(worn.file, piece.piece().slot);
        } else if (ClientHooks.getArmorModel(wearer, stack, piece.piece().slot, base) instanceof HumanoidModel<?> m) {
            if (m instanceof BakedArmorModel b) {
                a = b.assembly(eclipse());
                baked = b;
                if (a == null) shell = b.stowedGeometry(stack, wearer);
            } else shell = record(m, stack);
            if (a == null) {
                baked = null;
                shell = joints(shell);
                Map<String, Integer> upper = new HashMap<>();
                if (Arms.wanted()) shell.replaceAll((joint, faces) -> {                // 0.1.12: it has elbows and knees like the body under it
                    if (!joint.endsWith("_arm") && !joint.endsWith("_leg")) return faces;
                    float[][][] half = Bend.halves(faces, joint.endsWith("_arm"));
                    upper.put(joint, half[0].length);
                    float[][] both = java.util.Arrays.copyOf(half[0], half[0].length + half[1].length);
                    System.arraycopy(half[1], 0, both, half[0].length, half[1].length);
                    return both;
                });
                a = Assembly.plain(shell, upper);
                BakedArmorModel.own(a, shell);
            }
        }
        if (a == null || a.parts.isEmpty()) return false;
        failed = false;
        way = new Choreography(a, plan, wanted);
        welcome = new Welcome(way);
        places = new Choreography.Place[a.parts.size()];
        for (int i = 0; i < places.length; i++) places[i] = new Choreography.Place();
        return true;
    }

    boolean eclipse() { return piece.plan().route() == Route.ECLIPSE; }

    /** The faces of this frame, by mesh. */
    Map<String, float[][]> faces(LivingEntity wearer) { return baked != null ? baked.stowedGeometry(piece.item(), wearer, eclipse()) : shell; }

    /** A mesh of hands belongs to its arm. */
    private static Map<String, float[][]> joints(Map<String, float[][]> in) {
        Map<String, float[][]> out = new HashMap<>();
        for (String j : Assembly.JOINTS) {
            float[][] a = in.get(j), b = in.get(j.replace("_arm", "_hand"));
            if (a == null) continue;
            if (b == null || b == a) {
                out.put(j, a);
                continue;
            }
            float[][] both = java.util.Arrays.copyOf(a, a.length + b.length);
            System.arraycopy(b, 0, both, a.length, b.length);
            out.put(j, both);
        }
        return out;
    }

    /** Takes down the armour of any other mod, joint by joint and at rest. Empty: its model does not let itself be drawn like this; it flies whole. */
    private static Map<String, float[][]> record(HumanoidModel<?> m, ItemStack stack) {
        Map<String, float[][]> out = new HashMap<>();
        ModelPart[] joints = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        boolean[] seen = new boolean[7];
        for (int i = 0; i < 6; i++) seen[i] = joints[i].visible;
        seen[6] = m.hat.visible;
        PartPose[] was = new PartPose[7];
        for (int i = 0; i < 7; i++) was[i] = (i < 6 ? joints[i] : m.hat).storePose();
        var recorder = new PartMesh.Recorder();
        boolean young = m.young;
        m.young = false;
        try {
            for (int i = 0; i < 6; i++) {
                if (!seen[i]) continue;
                m.setAllVisible(false);
                joints[i].visible = true;
                if (i == 0) m.hat.visible = true;
                joints[i].setPos(0, 0, 0);
                joints[i].setRotation(0, 0, 0);
                m.hat.setPos(0, 0, 0);
                m.hat.setRotation(0, 0, 0);
                m.renderToBuffer(new PoseStack(), recorder, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
                joints[i].loadPose(was[i]);
                m.hat.loadPose(was[6]);
                out.put(Assembly.JOINTS.get(i), recorder.take());
            }
        } catch (RuntimeException x) {
            Singularity_Iteration.LOGGER.warn("The model of {} cannot be taken down joint by joint; it flies in one piece", stack.getItem(), x);
            return Map.of();
        } finally {
            m.young = young;
            for (int i = 0; i < 6; i++) {
                joints[i].visible = seen[i];
                joints[i].loadPose(was[i]);
            }
            m.hat.loadPose(was[6]);
            m.hat.visible = seen[6];
        }
        return out;
    }

    // ------------------------------------------------------------------ what the wearer has on already

    /** The piece is worn and still closing: the armour layer draws only what is home. */
    boolean closing(LivingEntity wearer) {
        return piece.isSeated() && !piece.isRemoved() && wearer.getItemBySlot(piece.piece().slot).getItem() == piece.item().getItem();
    }

    /** Ticks from now until the last part is home. */
    public float left(float partial) { return (way == null ? 0 : way.schedule.last) - piece.since(partial); }

    /** Share of its parts that are home, 0..1. */
    public float share(float partial) {
        if (way == null) return piece.isSeated() ? 1 : 0;
        float t = piece.since(partial);
        int n = way.assembly.parts.size(), in = 0;
        for (int i = 0; i < n; i++) if (way.home(i, t)) in++;
        return in / (float) Math.max(1, n);
    }

    /** 0.1.12: one of the three suits, or something else that is drawn on the bones of its wearer. */
    boolean forged() { return worn != null || baked != null && baked.forged(eclipse()) != null; }

    /** Whether the component {@code source} of its model is home. */
    boolean home(int source, float t) {
        if (way == null) return true;
        int i = way.assembly.taken(source);
        return i < 0 || way.home(i, t);
    }

    /** What went home since this was asked last. Nothing of what was over when it was asked first. */
    void land(float t, Welcome.Blow blow) {
        if (welcome != null && felt == felt) welcome.land(felt, t, blow);
        felt = t;
    }

    private Map<String, float[][]> from, kept;
    private int home = -1;

    /** The faces of {@code all} whose part is home. The same map as long as nothing closes: others keep what they work out from it. */
    Map<String, float[][]> home(Map<String, float[][]> all, float t) {
        if (way == null) return Map.of();
        var parts = way.assembly.parts;
        int n = 0;
        boolean[] in = new boolean[parts.size()];
        for (int i = 0; i < in.length; i++) if (in[i] = way.home(i, t)) n++;
        if (n == in.length) return all;
        if (from == all && home == n) return kept;
        from = all;
        home = n;
        Map<String, float[][]> out = new HashMap<>();
        for (var e : all.entrySet()) {
            float[][] q = e.getValue();
            int k = 0;
            float[][] some = new float[q.length][];
            for (float[] face : q) {
                int owner = BakedArmorModel.part(face);
                if (owner >= 0 && owner < in.length && in[owner]) some[k++] = face;
            }
            out.put(e.getKey(), java.util.Arrays.copyOf(some, k));
        }
        return kept = out;
    }
}
