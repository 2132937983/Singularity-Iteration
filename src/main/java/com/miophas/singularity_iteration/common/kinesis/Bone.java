// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.kinesis;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/**
 * 0.1.12 prototype (KINESIS): the bones of a player. Pixels, y up, z ahead, x to the left of the wearer; feet at 0, top of the head at 32.
 * The body keeps the proportions of the game: eight bones more than the game has, so that it can bend at waist, elbow, knee and ankle.
 */
public enum Bone {
    PELVIS(null, 0, 12, 0), CHEST(PELVIS, 0, 13, 0), HEAD(CHEST, 0, 24, 0),
    SHOULDER_L(CHEST, 2, 22, 0), SHOULDER_R(CHEST, -2, 22, 0), UPPERARM_L(SHOULDER_L, 5, 22, 0), UPPERARM_R(SHOULDER_R, -5, 22, 0),
    FOREARM_L(UPPERARM_L, 6, 18, 0), FOREARM_R(UPPERARM_R, -6, 18, 0), HAND_L(FOREARM_L, 6, 12.75F, 0), HAND_R(FOREARM_R, -6, 12.75F, 0),
    HIP_L(PELVIS, 2, 12, 0), HIP_R(PELVIS, -2, 12, 0), THIGH_L(PELVIS, 2, 12, 0), THIGH_R(PELVIS, -2, 12, 0),
    SHIN_L(THIGH_L, 2, 6, 0), SHIN_R(THIGH_R, -2, 6, 0), FOOT_L(SHIN_L, 2, 1.5F, 0), FOOT_R(SHIN_R, -2, 1.5F, 0);

    public static final Bone[] ALL = values();
    private static final Map<String, Bone> NAMES = new HashMap<>();

    static { for (Bone b : ALL) NAMES.put(b.name().toLowerCase(Locale.ROOT), b); }

    public final Bone parent;
    public final Vector3f pivot;

    Bone(Bone parent, float x, float y, float z) {
        this.parent = parent;
        this.pivot = new Vector3f(x, y, z);
    }

    public static Bone of(String name) { return NAMES.get(name); }

    /** left: +1, right: -1. */
    public static Bone side(Bone left, int side) { return side > 0 ? left : ALL[left.ordinal() + 1]; }
}
