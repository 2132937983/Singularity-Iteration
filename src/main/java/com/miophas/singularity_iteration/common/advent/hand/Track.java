// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

/** 0.1.11.464: one number of {@link Channel} turns an arm, a wrist or the body round one axis: x (up and down), y (sideways) or z. {@code k}: degrees; {@code with}: another number that weakens it, or null. */
record Track(char axis, Channel by, float k, Ease ease, Channel with) {
    enum Ease {
        LINE, SINE,
        /** Out fast, back slowly. */
        BUMP,
        /** A blow lands at once, since the game counts it at the click, and the way back takes the rest of the time. */
        STRIKE,
        /** The same way and on past it: the weight carries it. */
        THROUGH,
        /** A short way back first, then across: what goes from one side to the other. */
        WHIP
    }

    static final Track[] NONE = {};

    static Track of(char axis, Channel by, float k) { return of(axis, by, k, Ease.LINE); }

    static Track of(char axis, Channel by, float k, Ease ease) { return new Track(axis, by, k, ease, null); }

    /** How far, degrees. */
    float amount(float[] ch) { return (with == null ? k : k * ch[with.ordinal()]) * shape(ch[by.ordinal()], ease); }

    private static float shape(float x, Ease ease) {
        if (ease == Ease.LINE) return x;
        if (ease == Ease.SINE) return (float) Math.sin(x * 2 * Math.PI);
        if (x <= 0 || x >= 1) return 0;
        return switch (ease) {
            case BUMP -> (float) Math.sin(Math.PI * Math.pow(x, 0.55));
            case STRIKE -> x < 0.22F ? (float) Math.sin(x / 0.22F * Math.PI / 2) : 1 - smooth((x - 0.22F) / 0.78F);
            case THROUGH -> x < 0.5F ? (float) Math.sin(x / 0.5F * Math.PI / 2) : 1 - smooth((x - 0.5F) / 0.5F);
            default -> x < 0.1F ? -0.6F * smooth(x / 0.1F) : x < 0.3F ? -0.6F + 1.6F * smooth((x - 0.1F) / 0.2F)
                : x < 0.42F ? 1 + 0.08F * smooth((x - 0.3F) / 0.12F) : 1.08F * (1 - smooth((x - 0.42F) / 0.58F));
        };
    }

    private static float smooth(float x) { return x * x * (3 - 2 * x); }
}
