// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.463: no texel of a part is lost or drawn twice, however it is cut or grown. */
class PartMeshTest {
    /** A face in the plane x = 4, 8 deep (z) and 6 tall (y), with one texel a pixel. */
    private static float[] face() {
        return new float[]{4, 0, -4, 0, 0, 4, 0, 4, 8 / 64F, 0, 4, 6, 4, 8 / 64F, 6 / 64F, 4, 6, -4, 0, 6 / 64F, 1, 0, 0};
    }

    private static float area(float[] q) {
        Vector3f a = new Vector3f(q[5] - q[0], q[6] - q[1], q[7] - q[2]), b = new Vector3f(q[15] - q[0], q[16] - q[1], q[17] - q[2]);
        Vector3f c = new Vector3f(q[10] - q[5], q[11] - q[6], q[12] - q[7]), d = new Vector3f(q[10] - q[15], q[11] - q[16], q[12] - q[17]);
        return (a.cross(b).length() + c.cross(d).length()) / 2;
    }

    private static float area(float[][] quads) {
        float sum = 0;
        for (float[] q : quads) sum += area(q);
        return sum;
    }

    @Test
    void aRingIsCutWithoutALoss() {
        for (float z = -5; z <= 5; z += 0.5F) {
            float[][][] half = PartMesh.halves(new float[][]{face()}, z);
            assertEquals(48, area(half[0]) + area(half[1]), 0.01F, "cut at " + z);
            for (float[] q : half[0]) for (int i = 0; i < 4; i++) {
                assertTrue(q[i * 5 + 2] <= z + 0.02F, "the front half reaches behind the cut");
                assertEquals((q[i * 5 + 2] + 4) / 64, q[i * 5 + 3], 1e-5F, "the texture slides");
            }
            for (float[] q : half[1]) for (int i = 0; i < 4; i++) assertTrue(q[i * 5 + 2] >= z - 0.02F, "the back half reaches before the cut");
        }
    }

    @Test
    void growthOnlyEverAdds() {
        float before = 0;
        for (float front = 0; front <= 14; front += 0.25F) {
            PartMesh.Recorder out = new PartMesh.Recorder();
            PartMesh.grown(new PoseStack().last(), out, face(), new Vector3f(4, 0, -4), front, 0, 0, -1, null, null);
            float[][] quads = out.take();
            float now = area(quads);
            assertTrue(now >= before - 0.01F, "it lost " + (before - now) + " at " + front);
            assertTrue(now <= 48.01F, "drawn twice at " + front);
            for (float[] q : quads) for (int i = 0; i < 4; i++) {
                assertEquals((q[i * 5 + 2] + 4) / 64, q[i * 5 + 3], 1e-4F, "u");
                assertEquals(q[i * 5 + 1] / 64, q[i * 5 + 4], 1e-4F, "v");
            }
            before = now;
        }
        assertEquals(48, before, 0.01F, "the last texel is missing");
    }

    @Test
    void theRecorderTakesWhatIsDrawn() {
        PartMesh.Recorder out = new PartMesh.Recorder();
        PoseStack.Pose at = new PoseStack().last();
        PartMesh.face(at, out, face(), 0, 0, -1);
        PartMesh.face(at, out, face(), 0, 0, -1);
        float[][] got = out.take();
        assertEquals(2, got.length);
        for (float[] q : got) for (int i = 0; i < 23; i++) assertEquals(face()[i], q[i], 1e-4F, "number " + i);
        assertEquals(0, out.take().length);
    }
}
