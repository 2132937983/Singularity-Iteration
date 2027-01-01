// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.armament.ArmsModel;
import com.miophas.singularity_iteration.common.kinesis.Body;
import com.miophas.singularity_iteration.common.kinesis.Bone;
import com.miophas.singularity_iteration.common.kinesis.Frame;
import com.miophas.singularity_iteration.common.kinesis.Intent;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 0.1.11.469 (FORGE): the three suits as the rest of the client sees them: four pieces, faces on the six parts of the game, in the place where they are drawn. */
class ShellsTest {
    private static final String[] JOINTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};

    /** In the game they come from the resource packs. */
    @BeforeAll
    @SuppressWarnings("unchecked")
    static void read() throws Exception {
        Field f = Arms.class.getDeclaredField("MODELS");
        f.setAccessible(true);
        for (Arms.Suit s : Arms.Suit.values()) try (InputStream in = ShellsTest.class.getResourceAsStream("/assets/mio_icif/armament/" + s.file + ".arms")) {
            ((Map<String, Optional<ArmsModel>>) f.get(null)).put(s.file, Optional.of(ArmsModel.read(in)));
        }
    }

    private static Frame runs() {
        Body b = new Body();
        Intent in = new Intent();
        in.ahead = 110;
        in.left = 20;
        for (int i = 0; i < 70; i++) b.update(.02F, in);
        return new Frame().set(b.bones, 0);
    }

    @Test
    void everyComponentComesWithOnePieceOfFour() {
        for (Arms.Suit s : Arms.Suit.values()) {
            ArmsModel m = Arms.model(s.file);
            int all = m.parts.stream().mapToInt(p -> p.faces.length).sum(), sum = 0, lamps = 0, lit = 0;
            for (ArmsModel.Part p : m.parts) for (byte f : p.flags) if ((f & ArmsModel.GLOW) != 0) lit++;
            for (EquipmentSlot slot : Worn.SLOTS) {
                int n = Shells.rest(s, slot).values().stream().mapToInt(f -> f.length).sum();
                assertTrue(n > 20, s + " " + slot + " has only " + n + " faces");
                sum += n;
                lamps += Shells.lamps(s, slot).values().stream().mapToInt(f -> f.length).sum();
            }
            assertEquals(all, sum, s.file);
            assertEquals(lit, lamps, s.file);
            assertTrue(lit > 0);
        }
    }

    @Test
    void aPieceStaysOnItsOwnLimbs() {
        for (Arms.Suit s : Arms.Suit.values()) {
            assertEquals(java.util.Set.of("head"), Shells.rest(s, EquipmentSlot.HEAD).keySet());
            assertEquals(java.util.Set.of("body", "right_arm", "left_arm"), Shells.rest(s, EquipmentSlot.CHEST).keySet());
            assertEquals(java.util.Set.of("right_leg", "left_leg"), Shells.rest(s, EquipmentSlot.FEET).keySet());
            assertTrue(Shells.rest(s, EquipmentSlot.LEGS).keySet().containsAll(java.util.Set.of("right_leg", "left_leg")));
        }
    }

    /** What the field, the repair light and the older effects lie on is the surface that is drawn. */
    @Test
    void theOlderFormStandsWhereTheSuitIsDrawn() {
        for (boolean moves : new boolean[]{false, true}) {
            Frame body = moves ? runs() : new Frame();
            float[] gear = Shells.still();
            for (Arms.Suit s : Arms.Suit.values()) {
                ArmsModel m = Arms.model(s.file);
                Matrix4f[] local = new Matrix4f[m.parts.size()];
                m.pose(gear, local);
                for (EquipmentSlot slot : Worn.SLOTS) {
                    Map<String, float[][]> faces = Shells.faces(s.file, slot, body, gear, moves);
                    int[] next = new int[6];
                    for (ArmsModel.Part p : m.parts) {
                        if (Arms.slot(p) != slot) continue;
                        Bone b = Bone.of(p.bone);
                        int j = Frame.joint(b).ordinal();
                        Matrix4f drawn = new Matrix4f(Frame.TO_GAME).mul(body.matrix(b, new Matrix4f())).mul(local[p.index]);
                        Matrix4f part = body.part(Frame.Joint.ALL[j], new Matrix4f()).scale(1 / 16F);
                        for (float[] f : p.faces) {
                            float[] q = faces.get(JOINTS[j])[next[j]++];
                            assertEquals(moves ? 24 : 23, q.length);
                            for (int i = 0; i < 20; i += 5) {
                                Vector3f want = drawn.transformPosition(new Vector3f(f[i], f[i + 1], f[i + 2])), is = part.transformPosition(new Vector3f(q[i], q[i + 1], q[i + 2]));
                                assertEquals(0, want.distance(is), 2e-4F, s + " " + p.name);
                                assertEquals(f[i + 3], q[i + 3]);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void theArmBeforeTheEyeIsThatOfTheSuit() {
        for (Arms.Suit s : Arms.Suit.values()) for (boolean right : new boolean[]{true, false}) {
            float[][] arm = Shells.arm(s, right);
            assertTrue(arm.length > 12);
            for (float[] q : arm) for (int i = 0; i < 20; i += 5) assertTrue(Math.abs(q[i]) < 9 && q[i + 1] > -7 && q[i + 1] < 14 && Math.abs(q[i + 2]) < 9, s + " reaches out to " + q[i] + " " + q[i + 1] + " " + q[i + 2]);
        }
        assertFalse(Shells.onArm(Arms.model("suit_nano").parts.stream().filter(p -> p.bone.equals("chest")).findFirst().orElseThrow(), true));
    }
}
