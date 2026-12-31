package lab;

import com.miophas.singularity_iteration.common.armory.mind.*;
import java.util.ArrayList;
import java.util.List;

/** The body of one Wingman, the same under both policies: it moves, bumps, strikes, shoots and mends by the same rules. */
final class Drone {
    static final int REST = Contact.NOBODY;
    final int id, place;
    Kit kit;
    final Trait trait;
    final Nav nav;
    V3 pos, vel = V3.ZERO, goal, look = new V3(0, 0, 1);
    double hp, energy = 96000, charges = 4;
    int cool, boost, combo, retreat, chargeRest, blockedShots;
    /** It stands by round an enemy until another peels off. */
    boolean waits;
    boolean withdrawn, down, dry;
    // 0.1.11.450: shot down it falls, somebody may get hold of it, and it flies home by itself after that
    final Kit whole;
    final Frame frame = new Frame();
    boolean falls, hangs, home, crashed, caught;
    int by = Contact.NOBODY, tows = Contact.NOBODY, held, fellFor;
    double line, given;
    long fellAt = -1;
    /** What it does now, for the picture: the enemy it is on, and words. */
    int on = REST;
    String act = "", why = "", way = "";

    // what a policy keeps of its own between ticks
    Object own;

    // measured
    int switches, flips, bumps, stuck, still, strikes, hits, shots, shotHits, friendly, dodges, stopped, taken;
    double way0, chaseIdle, formSum, formMax, spent, flown;
    int formN;
    final List<Integer> lastOn = new ArrayList<>();
    final List<Long> lastOnAt = new ArrayList<>();
    double chased;
    boolean hitIt;

    Drone(int id, int place, Kit kit, Trait trait, V3 pos, World w) { this.id = id; this.place = place; this.kit = whole = kit; this.trait = trait; this.pos = pos; hp = kit.body(); nav = new Nav(w); }

    V3 middle() { return pos.add(0, 0.9, 0); }
    V3 eyes() { return pos.add(0, 1.62, 0); }

    /** The enemy it is on from this tick: counts the changes and the ways flown for nothing. */
    void on(int e, long now) {
        if (e == on) return;
        if (on != REST && !hitIt) chaseIdle += chased;
        chased = 0;
        hitIt = false;
        if (e != REST) {
            if (on != REST) switches++;
            for (int i = lastOn.size() - 2; i >= Math.max(0, lastOn.size() - 3); i--) if (lastOn.get(i) == e && now - lastOnAt.get(i) < 60) { flips++; break; }
            lastOn.add(e);
            lastOnAt.add(now);
        }
        on = e;
    }
}
