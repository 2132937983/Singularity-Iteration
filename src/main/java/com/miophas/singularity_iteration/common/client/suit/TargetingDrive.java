// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import org.jetbrains.annotations.Nullable;

/** One actuator per fitted rangefinder or guidance module. Other modules use their own travel unchanged. */
final class TargetingDrive {
    private int tick = -1;
    private float fraction, position;

    static @Nullable TargetingDrive forModule(String id) {
        return switch (id) {
            case "ballistic", "smart_guidance" -> new TargetingDrive();
            default -> null;
        };
    }

    /** The lead computer covers 96 blocks. Drop is positive below the launch point. */
    static float elevation(double range, double drop) {
        return unit((float) ((range - .6 * drop) / 96));
    }

    static float guidance(int tick, float partial, float acquisition) {
        if (acquisition > 0) return .42F + .58F * unit(acquisition);
        return .26F + .16F * (float) Math.sin((tick % 40 + unit(partial)) * Math.PI / 20);
    }

    float advance(int now, float partial, float target) {
        target = unit(target);
        partial = unit(partial);
        // Zero means absent input, no power, or animations off. Always park immediately.
        if (target == 0) {
            tick = -1;
            return position = 0;
        }
        if (tick < 0 || now < tick || now - tick > 20) {
            position = target;
        } else {
            double elapsed = (now - tick) + (double) partial - fraction;
            if (elapsed <= 0) return position;
            float delta = target - position;
            position = Math.abs(delta) < .001F ? target : position + delta * (float) -Math.expm1(-.65 * elapsed);
        }
        tick = now;
        fraction = partial;
        return position;
    }

    private static float unit(float value) {
        return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0;
    }
}
