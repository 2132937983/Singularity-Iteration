// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.view;

import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.bastion.plan.Berthing.Task;

/**
 * 0.1.11.483 (BASTION III): what holds a Wingman in his dock: a yoke that comes out of the spine to his back, and two jaws that close on his boots. Nothing of it swings. It is open
 * before he arrives and shut when he is home, so one reads from across the hall who is expected, who is here and who is out.
 *
 * @param yoke 0: in the spine, 1: at his back
 * @param jaws 0: together, 1: apart
 */
public record Dock(float yoke, float jaws) {
    /** How far they go, blocks. */
    public static final float REACHES = 4.5F / 16, PARTS = 4F / 16;
    /** Ticks: one of them takes; after who left, until it is put away. */
    private static final float TAKES = 9, STOWS = 60;
    public static final Dock REST = new Dock(0, 0);

    /** {@code age} ticks after the dock was given this task, when it stood like {@code from} then. */
    public static Dock at(Dock from, Task task, float age) {
        return switch (task) {
            case READY, TENDS -> new Dock(to(from.yoke, 1, age - TAKES * .6F), to(from.jaws, 0, age));      // the boots first, then the back
            case COMES -> new Dock(to(from.yoke, 0, age), to(from.jaws, 1, age));
            case AWAY -> new Dock(to(from.yoke, 0, age), age < STOWS ? to(from.jaws, 1, age) : to(1, 0, age - STOWS));
            case NONE -> new Dock(to(from.yoke, 0, age), to(from.jaws, 0, age));
        };
    }

    private static float to(float from, float to, float age) { return from + (to - from) * Curve.glide(Curve.clamp(age / TAKES)); }

    public static boolean moves(Dock from, Task task, float age) { return !at(from, task, age).equals(at(from, task, age + .25F)); }
}
