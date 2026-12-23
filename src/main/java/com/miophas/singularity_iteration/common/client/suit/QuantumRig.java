// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Index of the stowed quads also exported as moving hardware. The two resources are loaded
 * independently. Material tiles repeat across the suit, so a UV chart alone cannot identify a
 * face. Compare all four vertices, their UVs and the normal, within one limb. The baked rows
 * are immutable for the lifetime of a resource pack.
 */
final class QuantumRig {
    private record Face(float[] row) {
        @Override public int hashCode() { return Arrays.hashCode(row); }
        @Override public boolean equals(Object that) {
            return this == that || that instanceof Face f && Arrays.equals(row, f.row);
        }
    }

    private final Map<String, Set<Face>> moving = new HashMap<>();

    void bind(String part, float[][] faces) {
        Set<Face> rows = moving.computeIfAbsent(part, key -> new HashSet<>());
        for (float[] face : faces) rows.add(new Face(face));
    }

    /** Once per shell on first deployment. Unaffected limbs reuse the original arrays. */
    Map<String, float[][]> stationary(Map<String, float[][]> shell) {
        var fixed = new HashMap<>(shell);
        moving.forEach((part, rows) -> fixed.computeIfPresent(part, (key, quads) ->
            Arrays.stream(quads).filter(q -> !rows.contains(new Face(q))).toArray(float[][]::new)));
        return fixed;
    }

    /** Concatenate just the row references, never copy or mutate vertex data. */
    static float[][] join(float[][] a, float[][] b) {
        float[][] both = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, both, a.length, b.length);
        return both;
    }
}
