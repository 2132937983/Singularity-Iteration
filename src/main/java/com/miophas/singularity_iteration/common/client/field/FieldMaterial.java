// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.field;

/**
 * The materials of the coherent field (0.1.11.444), in the order they are drawn. Each is one pair of files in
 * {@code assets/mio_icif/shaders/field} and one draw call a frame. No Minecraft class here: {@code tools/field_preview} runs it.
 */
public enum FieldMaterial {
    /** Waves on the world itself, worked out from the depth. */
    GROUND("volume", "ground", Target.LIGHT, true),
    /** A sphere: the force field, slowed time, a wave front. */
    SHELL("volume", "shell", Target.LIGHT, true),
    /** The Cherenkov cone, and at 90 degrees a disc. */
    CONE("volume", "cone", Target.LIGHT, true),
    /** The standing wave under a hovering flyer. */
    COLUMN("volume", "column", Target.LIGHT, true),
    /** The skin of a suit. */
    BODY("body", "body", Target.LIGHT, false),
    /** Threads of light. */
    LINE("line", "line", Target.LIGHT, false),
    /** Plain faces of light in the colour they are given; see {@link FieldGlow}. */
    GLOW("glow", "glow", Target.LIGHT, false),
    /** Bent light in a sphere: a lens, a bubble, a front. */
    WARP("volume", "warp", Target.WARP, true),
    /** Bent light through a body out of phase. */
    WARP_BODY("body", "warp_body", Target.WARP, false),
    /** Bent light along a line. */
    WARP_LINE("line", "warp_line", Target.WARP, false);

    public enum Target { LIGHT, WARP }

    public final String vertex, fragment;
    public final Target target;
    /** A box turned inside out: its near faces are left out. */
    public final boolean volume;

    FieldMaterial(String vertex, String fragment, Target target, boolean volume) {
        this.vertex = vertex;
        this.fragment = fragment;
        this.target = target;
        this.volume = volume;
    }
}
