// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: what the player looks at: one of his own things, a block that the lattice or the grid knows, or a place on a cable. There is never more than one.
 *
 * @param mark his own thing, or null
 * @param at the block to ask, or null when a mark that is no block is meant
 * @param cable a cable and not a block; {@code line}: the run it belongs to
 */
record SightTarget(@Nullable Mark mark, @Nullable BlockPos at, @Nullable Stroke cable, int line, SightFrame frame) {
    static SightTarget block(BlockPos at) { return new SightTarget(null, at, null, -1, SightFrame.block(at)); }

    /** The same thing as a moment ago. Along a cable the words go with the eye and do not open again at every block. */
    boolean is(@Nullable SightTarget o) {
        if (o == null) return false;
        if (mark != null || o.mark != null) return mark != null && o.mark != null && mark.is(o.mark);
        if (cable != null || o.cable != null) return cable != null && o.cable != null && line == o.line;
        return at != null && at.equals(o.at);
    }

    /** Names the words of it, so that they stay where they are. */
    Object key() { return mark != null ? mark.kind() + " " + mark.at().asLong() + " " + mark.index() : cable != null ? "cable " + line : at; }
}
