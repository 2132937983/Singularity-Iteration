// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMaterial;
import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import com.miophas.singularity_iteration.common.client.field.ThrustField;
import com.miophas.singularity_iteration.common.suit.QuantumNozzles;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuantumRigTest {
    @Test
    void sharedMaterialAndCoincidentOtherLimbSurviveDeployment() {
        float[] moving = new float[23], fixed = new float[23];
        moving[0] = 3;    // The same tile, elsewhere on the same part.
        fixed[0] = 5;
        var index = new QuantumRig();
        index.bind("body", new float[][]{moving.clone()});
        var complete = Map.of("body", new float[][]{fixed, moving}, "head", new float[][]{moving.clone()});
        var stationary = index.stationary(complete);
        assertEquals(1, stationary.get("body").length);
        assertSame(fixed, stationary.get("body")[0]);
        assertSame(complete.get("head"), stationary.get("head"));
        assertEquals(2, complete.get("body").length);
        var extended = QuantumRig.join(stationary.get("body"), new float[][]{moving});
        assertSame(fixed, extended[0]);
        assertSame(moving, extended[1]);
        assertEquals(1, stationary.get("body").length);
    }

    @Test
    void closedAndOpeningPodPortsAndTheirLightTravelTogether() {
        for (int step = 0; step <= 20; step++) {
            float opening = step / 20F;
            double angle = Math.toRadians(opening * 38);
            for (var n : QuantumNozzles.chest(QuantumNozzles.Variant.PROPULSION, opening)) {
                if (n.kind() != QuantumNozzles.Kind.MAIN) continue;
                assertEquals(2.83, Math.abs(n.x()), 1e-5);
                assertEquals(5.35 + .55 * opening + 6.08 * Math.cos(angle), n.y(), 1e-5);
                assertEquals(7.29 + .42 * opening + 6.08 * Math.sin(angle), n.z(), 1e-5);
                var frame = new FieldFrame();
                frame.begin(23_000_000, 64, -29_000_000, 0, 0, 1, 0);
                double x = frame.eyeX + n.x() / 16, y = frame.eyeY + n.y() / 16, z = frame.eyeZ + n.z() / 16;
                ThrustField.fringe(frame, x, y, z, n.dx(), n.dy(), n.dz(), n.size(), 0, 1);
                assertTrue(frame.isEmpty());
                ThrustField.fringe(frame, x, y, z, n.dx(), n.dy(), n.dz(), n.size(), 1, 1);
                var mesh = frame.mesh(FieldMaterial.LINE);
                assertEquals(18, mesh.vertices());
                float[] vertices = mesh.data();
                assertEquals(n.x() / 16, vertices[0], 1e-6);
                assertEquals(n.y() / 16, vertices[1], 1e-6);
                assertEquals(n.z() / 16, vertices[2], 1e-6);
                for (int i = 0; i < mesh.vertices(); i++) {
                    int k = i * FieldMesh.STRIDE;
                    assertEquals(Math.cos(angle), vertices[k + 8], 1e-5);
                    assertEquals(Math.sin(angle), vertices[k + 9], 1e-5);
                    assertEquals(0, (vertices[k + 1] - vertices[1]) * n.dz() - (vertices[k + 2] - vertices[2]) * n.dy(), 1e-6);
                }
            }
        }
    }
}
