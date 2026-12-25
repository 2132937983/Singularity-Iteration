package com.miophas.singularity_iteration.common.armory.mind;

/**
 * The world as the mind asks about it. Every call costs something, so each caller counts its calls against a {@link Budget}.
 * The game answers from its blocks ({@code WingmanGround}), the lab from its own.
 */
public interface Terrain {
    /** Blocks the body at {@code feet} gets along {@code dir} (unit) before it meets a block or a hazard, at most {@code far}. */
    double sweep(V3 feet, V3 dir, double far);

    /** No block between the two points. */
    boolean sees(V3 a, V3 b);

    /** Room for the body at {@code feet}. */
    boolean fits(V3 feet);

    /** Room above the head and below the feet at {@code feet}, blocks, each at most {@code far}. */
    double above(V3 feet, double far);
    double below(V3 feet, double far);

    /** Open air without a block: for the lab's quick checks and tests. */
    Terrain OPEN = new Terrain() {
        @Override public double sweep(V3 feet, V3 dir, double far) { return far; }
        @Override public boolean sees(V3 a, V3 b) { return true; }
        @Override public boolean fits(V3 feet) { return true; }
        @Override public double above(V3 feet, double far) { return far; }
        @Override public double below(V3 feet, double far) { return far; }
    };
}
