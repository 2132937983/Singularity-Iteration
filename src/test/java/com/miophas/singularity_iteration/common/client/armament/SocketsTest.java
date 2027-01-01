// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.armament.Gear;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules.Bay;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules.Place;
import com.miophas.singularity_iteration.common.suit.rule.LoadRules.Unit;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.469: what a player puts into a suit shows on it, and the lights that were made for the older suits find their place on the new ones. */
class SocketsTest {
    private static ArmsModel read(String name) throws IOException {
        try (InputStream in = SocketsTest.class.getResourceAsStream("/assets/mio_icif/armament/" + name + ".arms")) {
            assertNotNull(in, name + " is not there");
            return ArmsModel.read(in);
        }
    }

    /** The suits that can show a core: one that goes into a chestplate makes an eclipse of the quantum suit. */
    private static boolean shows(Arms.Suit s, FrameCore c) {
        return !(s == Arms.Suit.NANO && c == FrameCore.SOLAR_ARRAY_3) && (c.slot() == EquipmentSlot.HEAD || s == Arms.Suit.ECLIPSE);
    }

    @Test
    void everyCoreIsThereForEverySuitThatTakesIt() throws IOException {
        for (Arms.Suit s : Arms.Suit.values()) for (FrameCore c : FrameCore.values()) {
            if (!shows(s, c)) continue;
            ArmsModel m = read(Sockets.file(s, c.id()));
            boolean opens = false;
            for (ArmsModel.Part p : m.parts) {
                assertEquals(c.slot() == EquipmentSlot.HEAD ? "head" : "chest", p.bone, m.name + " " + p.name);
                for (ArmsModel.Drive d : p.drives) opens |= d.channel() == Gear.OPEN.ordinal();
            }
            assertEquals(c.isSolar(), opens, m.name + ": panels open in the sun, nothing else does");
        }
    }

    /** As many slits as a piece has places at most, and each of them on a plate of that piece. */
    @Test
    void everyPlaceOfABayHasItsSlit() throws IOException {
        int[] most = {SuitModules.capacity(EquipmentSlot.HEAD), SuitModules.capacity(EquipmentSlot.CHEST), SuitModules.capacity(EquipmentSlot.LEGS), SuitModules.capacity(EquipmentSlot.FEET)};
        int[] lattice = {4, 6, 4, 4};
        for (Arms.Suit s : Arms.Suit.values()) {
            ArmsModel m = read("bays_" + s.file.substring(5)), suit = read(s.file);
            Matrix4f[] at = new Matrix4f[m.parts.size()], on = new Matrix4f[suit.parts.size()];
            m.pose(Shells.still(), at);
            suit.pose(Shells.still(), on);
            int all = 0;
            for (int i = 0; i < 4; i++) {
                EquipmentSlot slot = Worn.SLOTS[i];
                List<ArmsModel.Part> slits = Sockets.slits(m, slot);
                all += slits.size();
                int base = s == Arms.Suit.NANO ? lattice[i] : most[i], full = base + (s == Arms.Suit.NANO ? SuitModules.LATTICE_STEP * SuitModules.LATTICE_MAX_LEVEL : SuitModules.BAY_STEP * SuitModules.BAY_MAX_LEVEL);
                for (int places = base; places <= full; places++) assertTrue(Sockets.grid(slits.size(), places) * places <= slits.size(), s + " " + slot + ": " + places + " places, " + slits.size() + " slits");
                for (ArmsModel.Part p : slits) {
                    Vector3f mid = at[p.index].transformPosition(new Vector3f(p.middle)), n = new Vector3f(p.faces[0][20], p.faces[0][21], p.faces[0][22]);
                    float best = 9;
                    for (ArmsModel.Part q : suit.parts) for (float[] f : q.faces) {
                        float[] g = f.clone();
                        for (int c = 0; c < 20; c += 5) { Vector3f v = on[q.index].transformPosition(new Vector3f(f[c], f[c + 1], f[c + 2])); g[c] = v.x; g[c + 1] = v.y; g[c + 2] = v.z; }
                        Vector3f w = on[q.index].transformDirection(new Vector3f(f[20], f[21], f[22]));
                        g[20] = w.x; g[21] = w.y; g[22] = w.z;
                        int axis = Math.abs(n.x) > .5F ? 0 : Math.abs(n.y) > .5F ? 1 : 2, way = n.get(axis) > 0 ? 1 : -1;
                        float d = Mounts.reach(new float[][]{g}, axis, way, mid.get((axis + 1) % 3), mid.get((axis + 2) % 3), mid.get(axis));
                        if (!Float.isNaN(d)) best = Math.min(best, (mid.get(axis) - d) * way);
                    }
                    assertTrue(best > .02F && best < .75F, s + " " + p.name + " is " + best + " px off its plate");
                }
            }
            assertEquals(m.parts.size(), all, "a slit that no piece lights");
        }
    }

    @Test
    void theUnitsStandInTheirPlaces() {
        List<Unit> units = List.of(new Unit("a", 2, Place.OUTER, false), new Unit("b", 1, Place.EITHER, false), new Unit("c", 1, Place.INNER, false), new Unit("d", 1, Place.OUTER, false), new Unit("off", 1, Place.OUTER, false));
        java.util.function.Predicate<String> on = k -> !k.equals("off");
        assertEquals(java.util.Arrays.asList("a", "a", "b", "d", null), java.util.Arrays.asList(LoadRules.places(units, on, new Bay(5, 4))));
        assertEquals(java.util.Arrays.asList("a", "a", "d"), java.util.Arrays.asList(LoadRules.places(units, on, new Bay(3, 4))), "what fits into either bay makes room for what does not");
        for (int outer = 0; outer < 6; outer++) for (int inner = 0; inner < 4; inner++) {
            Bay bay = new Bay(outer, inner);
            if (!LoadRules.fits(units, on, bay)) continue;
            long taken = java.util.Arrays.stream(LoadRules.places(units, on, bay)).filter(java.util.Objects::nonNull).count();
            assertEquals(LoadRules.load(units, on).outerShown(bay), taken, "as many places as the screen says");
        }
    }

    /** A flame needs an engine to come out of. */
    @Test
    void everyFlameHasItsMouth() throws IOException {
        for (String[] f : new String[][]{{"suit_quantum", "jet_l"}, {"suit_quantum", "jet_r"}, {"suit_quantum", "sole_l"}, {"suit_quantum", "sole_r"}, {"suit_eclipse", "sole_l"}, {"suit_eclipse", "sole_r"},
            {"core_eclipse_propulsion", "jet_l"}, {"core_eclipse_propulsion", "jet_r"}, {"core_eclipse_graviton", "gyro"}}) assertNotNull(read(f[0]).sockets.get(f[1]), f[0] + " " + f[1]);
        assertNull(read("suit_eclipse").sockets.get("jet_l"), "its engines are a core");
        ArmsModel m = read("suit_quantum");
        Vector3f l = m.sockets.get("jet_l").at(), r = m.sockets.get("jet_r").at();
        assertEquals(0, l.distance(-r.x, r.y, r.z), 1e-4F);
    }

    /** A light lies on the outermost plate that is near, not on a wing behind it. */
    @Test
    void aLightFindsThePlateUnderIt() {
        float[][] faces = {box(3), box(2), box(9)};
        assertEquals(3, Mounts.reach(faces, 2, 1, 0, 0, 5), 1e-5F);
        assertEquals(9, Mounts.reach(faces, 2, 1, 0, 0, 12), 1e-5F);
        assertTrue(Float.isNaN(Mounts.reach(faces, 2, 1, 2.5F, 0, 5)), "beside the plates there is none");
        assertTrue(Float.isNaN(Mounts.reach(null, 2, 1, 0, 0, 5)));
    }

    /** Two pixels square, looks along z. */
    private static float[] box(float z) {
        float[] q = new float[23];
        float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) { q[i * 5] = c[i][0]; q[i * 5 + 1] = c[i][1]; q[i * 5 + 2] = z; }
        q[22] = 1;
        return q;
    }

    @Test
    void aPlaceOnALimbIsOnTheBoneThatCarriesIt() {
        assertEquals(Bone.THIGH_L, Mounts.bone(Frame.Joint.LEFT_LEG, 2));
        assertEquals(Bone.SHIN_L, Mounts.bone(Frame.Joint.LEFT_LEG, 8));
        assertEquals(Bone.FOOT_L, Mounts.bone(Frame.Joint.LEFT_LEG, 12));
        assertEquals(Bone.UPPERARM_R, Mounts.bone(Frame.Joint.RIGHT_ARM, 0));
        assertEquals(Bone.FOREARM_R, Mounts.bone(Frame.Joint.RIGHT_ARM, 7));
        assertEquals(Bone.HEAD, Mounts.bone(Frame.Joint.HEAD, -4));
        assertEquals(Bone.CHEST, Mounts.bone(Frame.Joint.BODY, 3));
    }

    /** The eye is found through whatever the game does to the picture: it turns, it sways with a walk, the distance is seen or not. */
    @Test
    void onlyWhatLooksAwayIsLeftOut() {
        for (float end : new float[]{64, 4096}) for (int n = 0; n < 40; n++) {
            Vector3f sway = new Vector3f((float) Math.sin(n) * .09F, (float) -Math.abs(Math.cos(n)) * .1F, 0);
            Matrix4f to = new Matrix4f().perspective(1.2F, 16 / 9F, .05F, end).translate(sway).rotateZ(.02F).rotateX(n * .1F).rotateY(n);
            Vector3f eye = new Matrix4f().translate(sway).rotateZ(.02F).rotateX(n * .1F).rotateY(n).invert().transformPosition(new Vector3f());
            Eye e = Eye.of(to);
            assertNotNull(e);
            Vector3f at = new Vector3f(5, 1, -3).mul(1 + n), look = new Vector3f(eye).sub(at).normalize(), side = new Vector3f(look).cross(0, 1, 0).normalize();
            for (float k : new float[]{-1, -.02F, .02F, 1}) {                     // a face that is turned a little to us or a little away
                Vector3f f = new Vector3f(side).fma(k, look).normalize();
                assertEquals(k > 0, e.sees(at.x, at.y, at.z, f.x, f.y, f.z), "turned by " + k + " at " + at.length() + " blocks");
            }
        }
        assertNull(Eye.of(new Matrix4f().ortho(0, 400, 300, 0, 1000, 21000)), "a screen is flat");
    }
}
