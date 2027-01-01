// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.ModuleSignals;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import com.miophas.singularity_iteration.common.client.suit.Sunlight;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.469 (FORGE): what a player has put into a piece of the three suits. The core of its frame stands on it: solar panels that open in the sun, a weight, thrusters
 * ({@code core_<suit>_<core>.arms}). Of its bay one sees how full it is: each place that a running unit takes is a slit of light in a plate that was there before, dim while the
 * unit waits and bright while it works ({@code bays_<suit>.arms}). A piece with nothing in it looks as it was built.
 */
public final class Sockets {
    private Sockets() {}

    /** A unit that runs and has nothing to do. */
    private static final float WAITS = .2F;

    /** What is seen of one wearer: how bright each place is and how far the core of each piece has come out. */
    private static final class Seen {
        static final EntityState<Seen> OF = EntityState.kept();

        final float[][] lit = new float[4][12];
        final float[] out = new float[4], open = new float[4];
        final double[] at = {-1e9, -1e9, -1e9, -1e9};

        /** Ticks since this piece was drawn last; the passes of one picture ask for the same moment. 0: it was not seen for a while, and comes in from the dark. */
        float since(int i, double now) {
            double d = now - at[i];
            if (d < 0 && d > -2) return 0;
            at[i] = now;
            if (d >= 0 && d < 20) return (float) d;
            java.util.Arrays.fill(lit[i], 0);
            out[i] = 0;
            return 0;
        }
    }

    static void draw(Arms.Suit suit, EquipmentSlot slot, Frame body, float[] gear, LivingEntity wearer, ItemStack stack, @Nullable SuitGlowLayer.Lamp lamp, PoseStack.Pose pose,
                     MultiBufferSource buffers, int light, float partial) {
        Seen s = Seen.OF.getOrCreate(wearer, Seen::new);
        int i = slot.getIndex();
        float dt = s.since(i, wearer.tickCount + (double) partial);
        ArmsModel core = core(suit, slot, stack);
        s.out[i] = Mth.clamp(s.out[i] + (core != null ? dt : -dt) / 8, 0, 1);
        if (core != null && s.out[i] > 0) {
            float[] now = gear.clone();
            float fast = Math.max(Math.min(1, 2 * gear[Gear.FLIGHT.ordinal()]), suit == Arms.Suit.ECLIPSE ? gear[Gear.POWER.ordinal()] : 0);      // what is thin is folded in the wind, and out of the way of the ring
            s.open[i] = now[Gear.OPEN.ordinal()] = slot == EquipmentSlot.HEAD && ArmorFeatureState.isEnabled(stack, FrameCore.KEY_SOLAR) ? Sunlight.open(wearer, partial) * (1 - fast) : 0;
            core(suit, slot, core, body, now, s.out[i], stack, lamp, pose, buffers, light);
        }
        if (lamp != null) bay(suit, slot, body, gear, wearer, stack, lamp, s.lit[i], dt, pose, buffers, light, partial);
    }

    /** The core of a piece as it was drawn last, in the older form ({@link Shells#live}): a field and a light that run over the suit run over it too. */
    static Map<String, float[][]> faces(Arms.Suit suit, EquipmentSlot slot, LivingEntity wearer, Stage now) {
        Seen s = Seen.OF.get(wearer);
        ArmsModel m = s == null || s.out[slot.getIndex()] <= 0 ? null : core(suit, slot, wearer.getItemBySlot(slot));
        if (m == null) return Map.of();
        float[] gear = now.gear.clone();
        gear[Gear.OPEN.ordinal()] = s.open[slot.getIndex()];
        return Shells.faces(m, p -> true, hidden(suit, slot).mul(1 - Puppet.soft(s.out[slot.getIndex()])), now.frame, gear, true);
    }

    /** On a piece that nobody wears: shut. */
    public static void loose(Arms.Suit suit, ItemStack stack, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        EquipmentSlot slot = SuitModules.slotOf(stack);
        ArmsModel core = slot == null ? null : core(suit, slot, stack);
        if (core != null) core(suit, slot, core, new Frame(), Shells.still(), 1, stack, null, pose, buffers, light);
    }

    /** What is in the socket of {@code stack}; null: nothing, or its owner does not want to see it. */
    @Nullable
    static FrameCore visible(ItemStack stack) { return FcsClientConfig.coreAttachments() && ArmorFeatureState.isEnabled(stack, FrameCore.KEY_VISUAL) ? FrameCores.core(stack) : null; }

    /** The core that shows on a piece; null: none, or its owner does not want to see it. */
    @Nullable
    static ArmsModel core(Arms.Suit suit, EquipmentSlot slot, ItemStack stack) {
        FrameCore core = visible(stack);
        return core == null || core.slot() != slot ? null : Arms.model(file(suit, core.id()));
    }

    static String file(Arms.Suit suit, String core) { return "core_" + suit.file.substring(5) + "_" + core.replace("solar_array", "solar"); }

    private static void core(Arms.Suit suit, EquipmentSlot slot, ArmsModel m, Frame body, float[] gear, float out, ItemStack stack, @Nullable SuitGlowLayer.Lamp lamp, PoseStack.Pose pose,
                             MultiBufferSource buffers, int light) {
        Brush to = brush(m, stack, lamp, pose, buffers, light);
        Matrix4f[] local = new Matrix4f[m.parts.size()];
        m.pose(gear, local);
        Matrix4f bone = new Matrix4f();
        Vector3f in = hidden(suit, slot).mul(1 - Puppet.soft(out));
        for (ArmsModel.Part p : m.parts) to.part(m, p, body.matrix(Bone.of(p.bone), bone).translate(in).mul(local[p.index]), lamp == null ? 0 : 1, 1, 0);
        to.end();
    }

    /** From its place on the plate into the plate, pixels. */
    private static Vector3f hidden(Arms.Suit suit, EquipmentSlot slot) { return slot == EquipmentSlot.CHEST ? new Vector3f(0, 0, 6) : suit == Arms.Suit.ECLIPSE ? new Vector3f(0, -3.5F, 0) : new Vector3f(0, 0, 3.5F); }

    private static Brush brush(ArmsModel m, ItemStack stack, @Nullable SuitGlowLayer.Lamp lamp, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        Brush to = new Brush(pose, Frame.TO_GAME, buffers, light, OverlayTexture.NO_OVERLAY, m.name, true, false);
        SuitPalette dye = SuitPalette.of(stack);
        to.dye = dye == null ? -1 : 0xFF000000 | dye.primary();
        if (lamp != null) {
            if (!lamp.own()) to.lampColour = 0xFF000000 | lamp.colour();
            to.lamp = (x, y, z) -> lamp.at(x, 24 - y, -z);
        }
        return to;
    }

    // ---------------------------------------------------------------- the bay
    private static final Map<String, Map<EquipmentSlot, List<ArmsModel.Part>>> SLITS = ClientState.perReload(new HashMap<>());

    /** The slits of one piece in the order in which they fill. */
    static List<ArmsModel.Part> slits(ArmsModel m, EquipmentSlot slot) {
        return SLITS.computeIfAbsent(m.name, n -> new HashMap<>()).computeIfAbsent(slot, k -> {
            List<ArmsModel.Part> out = new ArrayList<>();
            for (ArmsModel.Part p : m.parts) if (p.name.startsWith(k.getName())) out.add(p);
            return out;
        });
    }

    /** How many slits are one place: two halves, until a denser lattice has the finer grid. */
    static int grid(int slits, int places) { return places <= 0 ? 1 : Math.max(1, slits / places); }

    private static void bay(Arms.Suit suit, EquipmentSlot slot, Frame body, float[] gear, LivingEntity wearer, ItemStack stack, SuitGlowLayer.Lamp lamp, float[] lit, float dt,
                            PoseStack.Pose pose, MultiBufferSource buffers, int light, float partial) {
        String[] units = SuitModules.places(stack);
        ArmsModel m = Arms.model("bays_" + suit.file.substring(5));
        if (m == null) return;
        List<ArmsModel.Part> slits = slits(m, slot);
        int each = grid(slits.size(), units.length);
        Brush to = null;
        Matrix4f local = new Matrix4f(), bone = new Matrix4f();
        String last = null;
        float level = 0;
        for (int i = 0; i < slits.size() && i < lit.length; i++) {
            String unit = i / each < units.length ? units[i / each] : null;
            if (unit == null) level = 0; else if (!unit.equals(last)) level = WAITS + (1 - WAITS) * ModuleSignals.level(wearer, stack, unit, partial);
            last = unit;
            lit[i] += (level - lit[i]) * (1 - (float) Math.exp(-dt * .3F));
            if (lit[i] < .02F) continue;
            if (to == null) to = brush(m, stack, lamp, pose, buffers, light);
            ArmsModel.Part p = slits.get(i);
            to.part(m, p, body.matrix(Bone.of(p.bone), bone).mul(ArmsModel.local(p, gear, local)), lit[i], 1, 0);
        }
        if (to != null) to.end();
    }
}
