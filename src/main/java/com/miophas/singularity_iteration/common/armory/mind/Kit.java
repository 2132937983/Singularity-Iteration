package com.miophas.singularity_iteration.common.armory.mind;

/**
 * What the things a Wingman wears and holds let it do. It is read from the equipment once a second, so a new suit, core, module or
 * weapon changes what the Wingman is good at without any rule that names it.
 *
 * @param arm       how the weapon fights
 * @param near      the distances the weapon likes (blocks to the target's middle): not nearer
 * @param far       and not farther
 * @param shotSpeed blocks a tick of its shot (0: at once)
 * @param hurt      damage of a blow or a shot
 * @param pace      ticks between two
 * @param splash    blast radius of its shot, 0 without one
 * @param suit      which make of suit
 * @param core      which core the chest holds
 * @param armour    share of a hit that gets through (1 without armour)
 * @param body      health and shield at full
 * @param top       fastest flight in a fight, blocks a tick
 * @param thrust    gain of speed a tick; {@code brake} loss of it; {@code side} how hard it turns
 * @param crowd     it can hurt or hold a crowd by itself (arc, well)
 * @param field     it can raise a force field; {@code stealth} idle mobs do not notice it; {@code eyes} it sees farther
 */
public record Kit(Arm arm, double near, double far, double shotSpeed, double hurt, double pace, double splash, Suit suit, Core core,
                  double armour, double body, double top, double thrust, double brake, double side, boolean crowd, boolean field,
                  boolean stealth, boolean eyes) {
    public enum Arm {
        BLADE, HEAVY, SHOT, BLAST;
        /** It has to go to its target. */
        public boolean close() { return this == BLADE || this == HEAVY; }
    }

    /** NANO is the ink suit (墨脉), QUANTUM the white arc (白弧), APEX the eclipse (日蚀), PLAIN any other armour. */
    public enum Suit { PLAIN, NANO, QUANTUM, APEX }

    public enum Core { NONE, SOLAR, PROPULSION, GRAVITY }

    /** A bare drone with a sword: what tests and unknown equipment start from. */
    public static final Kit PLAIN = new Kit(Arm.BLADE, 0, 2.5, 0, 6, 12, 0, Suit.PLAIN, Core.NONE, 0.5, 20, 1.15, 0.14, 0.2, 0.16, false, false, false, false);

    /** Damage a second. */
    public double dps() { return hurt * 20 / Math.max(1, pace); }

    /** Its shot at {@code enemy} does not reach back to itself. */
    boolean splashSafe(V3 enemy, V3 self) { return splash <= 0 || enemy.dist2(self) > splash * splash; }

    /** How much it is worth in a fight: what it deals, by what it stands. */
    public double strength() { return Math.sqrt(Math.max(0.1, dps()) * Math.max(1, body) / Math.max(0.1, armour)); }

    public Kit armed(Arm a, double near, double far, double shotSpeed, double hurt, double pace, double splash) {
        return new Kit(a, near, far, shotSpeed, hurt, pace, splash, suit, core, armour, body, top, thrust, brake, side, crowd, field, stealth, eyes);
    }

    public Kit suited(Suit s, Core c) {
        return new Kit(arm, near, far, shotSpeed, hurt, pace, splash, s, c, armour, body, top, thrust, brake, side, crowd || c == Core.PROPULSION || c == Core.GRAVITY,
            field, stealth, eyes);
    }

    public Kit flying(double top, double thrust, double brake, double side) {
        return new Kit(arm, near, far, shotSpeed, hurt, pace, splash, suit, core, armour, body, top, thrust, brake, side, crowd, field, stealth, eyes);
    }

    /** 0.1.11.450: the same with another time between two blows. */
    public Kit paced(double pace) {
        return new Kit(arm, near, far, shotSpeed, hurt, pace, splash, suit, core, armour, body, top, thrust, brake, side, crowd, field, stealth, eyes);
    }

    public Kit with(boolean field, boolean stealth, boolean eyes) {
        return new Kit(arm, near, far, shotSpeed, hurt, pace, splash, suit, core, armour, body, top, thrust, brake, side, crowd, field, stealth, eyes);
    }

    public Kit standing(double body, double armour) {
        return new Kit(arm, near, far, shotSpeed, hurt, pace, splash, suit, core, armour, body, top, thrust, brake, side, crowd, field, stealth, eyes);
    }
}
