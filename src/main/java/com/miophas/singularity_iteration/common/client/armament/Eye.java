// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armament;

import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.mojang.blaze3d.systems.RenderSystem;
import javax.annotation.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * 0.1.11.469 (FORGE): where the one is who looks at what is painted. All of it is made of closed blocks, and of those about half of the faces look away: they need not be painted,
 * near or far. That saves more than a second, coarser model for the distance did (5 to 34 %), and nothing changes its shape on the way.
 */
final class Eye {
    private final float x, y, z;

    private Eye(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** For what is painted now; null: a flat picture (a screen) or a shadow, where everything is painted. */
    @Nullable
    static Eye now() {
        if (IrisCompat.isShadowPass()) return null;
        return of(RenderSystem.getProjectionMatrix().mul(RenderSystem.getModelViewMatrix(), new Matrix4f()));
    }

    /** to: from where the vertices are to the screen, with the sway of a walk in it; the eye is the one place that is nowhere on the screen. */
    @Nullable
    static Eye of(Matrix4f to) {
        Vector4f e = to.invert(new Matrix4f()).transform(new Vector4f(0, 0, 1, 0));
        if (!(Math.abs(e.w) > 1e-3F) || !e.isFinite()) return null;
        return new Eye(e.x / e.w, e.y / e.w, e.z / e.w);
    }

    /** Does a face through a point, with its normal, look at us? */
    boolean sees(float px, float py, float pz, float nx, float ny, float nz) { return (x - px) * nx + (y - py) * ny + (z - pz) * nz > 0; }
}
