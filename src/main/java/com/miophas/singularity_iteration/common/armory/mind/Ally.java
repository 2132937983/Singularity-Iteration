package com.miophas.singularity_iteration.common.armory.mind;

import java.util.Set;

/** One Wingman of the squad as the others and the tactics see it. The game fills it in each tick. */
public final class Ally {
    public final int id;
    /** Its place in the squad, 0 first. */
    public int place;
    public Kit kit = Kit.PLAIN;
    public Trait trait = Trait.EVEN;
    public V3 pos = V3.ZERO, vel = V3.ZERO;
    /** Health and shield, 0 to 1 of full; seconds it can stay out. */
    public double health = 1, endurance = 600;
    /** It takes jobs (not piloted, on an order of its own, on its way home or in a special flight). */
    public boolean free = true;
    /** Its owner holds it to one part of the work, or null; {@code lean} is only what it does best. */
    public Job.Kind only;
    public Lean lean = Lean.NONE;
    /** Enemies that are nothing for it (a gun does nothing to one that steps out of the way of every shot). */
    public Set<Integer> never = Set.of();
    /** 0.1.11.450: its parts ({@link Frame}); the kit it is given has them in it already. */
    public Frame.Stage stage = Frame.Stage.SOUND;
    /** It hears the squad: one that does not looks after itself and its owner, and what it sees nobody else knows. */
    public boolean linked = true;
    /** The squadmate it has hold of, or {@link Contact#NOBODY}. */
    public int tows = Contact.NOBODY;
    /** It has charge that it can do without. */
    public boolean gives = true;
    /** Its weapon is empty and it fights at arm's length for now. */
    public boolean dry;

    // ---- what the tactics gave it
    Job job = Job.ESCORT;
    long since;
    /** While {@code now} is before it, the job is not taken away for a slightly better one. */
    long pledged;
    final Setbacks setbacks = new Setbacks();
    /** When it last came back from a watch, and since when it is on one. */
    long watched = Long.MIN_VALUE / 2;
    /** The enemy it fights from its post as a guard. */
    int ward = Contact.NOBODY;

    /** The part it has in the squad: it tips the scale between two jobs of about the same worth. */
    public enum Lean {
        NONE, VAN, FLANK, GUARD, SUPPRESS;

        /** What it adds to {@code e}. */
        public double to(Contact.Sight e) {
            return switch (this) {
                case VAN -> (e.is(Contact.Sight.HEAVY) ? 6 : 0) + (e.prey() >= 0 ? 6 : 0);
                case FLANK -> e.prey() != Owner.ID && e.prey() != Contact.NOBODY ? 4 : 0;
                case GUARD -> e.prey() == Owner.ID ? 9 : 0;
                case SUPPRESS -> e.is(Contact.Sight.RANGED) ? 26 : 0;
                default -> 0;
            };
        }
    }

    public Ally(int id) { this.id = id; }

    public Job job() { return job; }
    public long since() { return since; }
    public Setbacks setbacks() { return setbacks; }

    /** How it fights now. */
    public Kit.Arm arm() { return dry ? Kit.Arm.BLADE : kit.arm(); }

    public double strength() { return kit.strength() * Math.sqrt(Math.max(0, health)); }
}
