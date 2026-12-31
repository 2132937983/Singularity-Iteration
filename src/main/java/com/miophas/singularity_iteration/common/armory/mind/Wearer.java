// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory.mind;

/**
 * 0.1.11.450: what the squad knows of its owner's suit and of what they are at. The squad saw an owner as a place with a health bar;
 * the suit, though, knows minutes ahead of a wound that its wearer will be bare, and says so to those who fly with it. Any suit can be
 * in any of these stages: a nano suit that overheats and a quantum suit that decoheres are dark like an eclipse suit after its totality.
 *
 * @param stage  where the suit stands
 * @param left   ticks until that is over (0: nobody knows)
 * @param power  charge of the suit, 0 to 1 (1 for one that needs none)
 * @param hidden they are out of sight of their enemies and want to stay so
 * @param doing  what they are at
 */
public record Wearer(Stage stage, int left, double power, boolean hidden, Doing doing) {
    public enum Stage {
        /** It does what it should. */
        STEADY,
        /** Hot, or low on coherence: one action more and it is dark. */
        STRAINED,
        /** The totality of the eclipse suit: for a moment its wearer is the strongest thing on the field. */
        SURGE,
        /** The end of it, and everybody knows what comes then. */
        WANES,
        /** It does nothing for its wearer. */
        DARK,
        /** It works again, with little in hand. */
        WAKES
    }

    public enum Doing { REST, WORK, TRAVEL, FIGHT }

    public static final Wearer PLAIN = new Wearer(Stage.STEADY, 0, 1, false, Doing.REST);

    /** Ticks before the dark in which the squad closes up. */
    static final double CLOSING = 60;

    /** How much of its protection its wearer lacks now, or will before the squad could be back: 0 to 1. */
    public double bare() {
        double b = switch (stage) {
            case STEADY, SURGE -> 0;
            case STRAINED -> 0.25;
            case WANES -> 0.4 + 0.5 * (1 - Math.min(1, left / CLOSING));
            case DARK -> 1;
            case WAKES -> 0.35;
        };
        return power < 0.05 ? Math.max(b, 0.5) : b;
    }

    public boolean dark() { return stage == Stage.DARK; }
    /** It is dark or will be before anybody sent out would be back. */
    public boolean closing() { return stage == Stage.DARK || stage == Stage.WANES; }
    public boolean surging() { return stage == Stage.SURGE; }
}
