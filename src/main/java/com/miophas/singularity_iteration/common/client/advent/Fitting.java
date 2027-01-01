// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import com.miophas.singularity_iteration.common.advent.Assembly;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.advent.Choreography;
import com.miophas.singularity_iteration.common.advent.Plan;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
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
    /** Null: armour without parts of its own; then {@link #shell} has its faces. */
    @Nullable BakedArmorModel baked;
    Map<String, float[][]> shell = Map.of();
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

    Fitting(ArmoryPieceEntity piece) { this.piece = piece; }

    int detail() { return detail; }

    /** When its parts do what; null when it has none. */
    @Nullable
    public Choreography way() { return way; }

    /** Builds what is needed once, and again when the item or the detail changes. False: there is nothing to draw in parts. */
    boolean ready(LivingEntity wearer, int wanted) {
        ItemStack stack = piece.item();
        Plan plan = piece.plan();
        if (way != null && made == plan.pack() && of.getItem() == stack.getItem() && wanted == detail) return true;
        made = plan.pack();
        of = stack;
        detail = wanted;
        way = null;
        Assembly a = null;
        baked = null;
        HumanoidModel<LivingEntity> base = Fittings.base(piece.piece().slot);
        if (ClientHooks.getArmorModel(wearer, stack, piece.piece().slot, base) instanceof HumanoidModel<?> m) {
            if (m instanceof BakedArmorModel b) {
                a = b.assembly(eclipse());
                baked = b;
                if (a == null) shell = b.stowedGeometry(stack, wearer);
            } else shell = record(m);
            if (a == null) {
                baked = null;
                shell = joints(shell);
                a = Assembly.plain(shell);
            }
        }
        if (a == null || a.parts.isEmpty()) return false;
        way = new Choreography(a, plan, wanted);
        places = new Choreography.Place[a.parts.size()];
        for (int i = 0; i < places.length; i++) places[i] = new Choreography.Place();
        return true;
    }

    private boolean eclipse() { return piece.plan().route() == Route.ECLIPSE; }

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

    /** Takes down the armour of any other mod, joint by joint and at rest. */
    private static Map<String, float[][]> record(HumanoidModel<?> m) {
        Map<String, float[][]> out = new HashMap<>();
        ModelPart[] joints = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        boolean[] seen = new boolean[7];
        for (int i = 0; i < 6; i++) seen[i] = joints[i].visible;
        seen[6] = m.hat.visible;
        var recorder = new PartMesh.Recorder();
        boolean young = m.young;
        m.young = false;
        try {
            for (int i = 0; i < 6; i++) {
                if (!seen[i]) continue;
                m.setAllVisible(false);
                joints[i].visible = true;
                if (i == 0) m.hat.visible = true;
                var was = joints[i].storePose();
                var hat = m.hat.storePose();
                joints[i].setPos(0, 0, 0);
                joints[i].setRotation(0, 0, 0);
                m.hat.setPos(0, 0, 0);
                m.hat.setRotation(0, 0, 0);
                m.renderToBuffer(new PoseStack(), recorder, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
                joints[i].loadPose(was);
                m.hat.loadPose(hat);
                out.put(Assembly.JOINTS.get(i), recorder.take());
            }
        } finally {
            m.young = young;
            for (int i = 0; i < 6; i++) joints[i].visible = seen[i];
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
