package com.miophas.singularity_iteration.common.armory.mind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** What the squad knows, whether it dares, and who does what. */
class SquadTest {
    private static Contact.Sight zombie(V3 at, int prey, int marks) { return new Contact.Sight(at, V3.ZERO, 20, 20, 0.6, 1.95, 3, prey, marks); }

    private static SquadMind squad(int n, Kit... kits) {
        SquadMind m = new SquadMind();
        List<Ally> here = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Ally a = m.ally(100 + i);
            a.place = i;
            a.pos = new V3(-1.5 + i, 1, -2);
            if (kits.length > 0) a.kit = kits[i % kits.length];
            here.add(a);
        }
        m.muster(here);
        return m;
    }

    private static List<Ally> list(SquadMind m) { return new ArrayList<>(m.squad()); }

    // ---- knowledge

    @Test void whatNobodySeesFades() {
        Picture p = new Picture();
        Contact c = p.see(1, new Contact.Sight(V3.ZERO, new V3(0.3, 0, 0), 20, 20, 0.6, 2, 3, -1, 0), 0, 0);
        assertEquals(Contact.Known.SEEN, c.known(3));
        assertEquals(1, c.sure(3));
        double last = 2;
        for (int t = 6; t < 400; t++) { assertTrue(c.sure(t) <= last); last = c.sure(t); }
        assertEquals(Contact.Known.GUESSED, c.known(30));
        // the guess runs on for a moment and then stands: nobody knows where it went
        assertTrue(c.where(100).x() < 3.01 && c.where(400).x() < 3.01);
        assertTrue(c.blur(60) > c.blur(20));
        p.tick(1000);
        assertNull(p.get(1));
    }

    @Test void aBlowOutOfTheDarkIsAPlaceNotAnEnemy() {
        Picture p = new Picture();
        p.feltFrom(V3.ZERO, new V3(1, 0, 0), 10);
        assertEquals(0, p.size());
        assertEquals(10, p.hunch(20).at().x(), 1.0E-9);
        p.see(5, zombie(new V3(11, 0, 1), -1, 0), 0, 25);
        assertNull(p.hunch(26), "it has a face now");
        p.feltFrom(V3.ZERO, new V3(-1, 0, 0), 30);
        assertNull(p.hunch(30 + Picture.HUNCH + 1));
    }

    @Test void keepsABoundOnWhatItKnows() {
        Picture p = new Picture();
        for (int i = 0; i < 300; i++) p.see(i, zombie(new V3(i, 0, 0), -1, 0), 0, i / 10);
        p.tick(30);
        assertEquals(Picture.MOST, p.size());
        assertNotNull(p.get(299));
    }

    @Test void learnsWhatDoesNotWork() {
        Contact c = new Contact(1, zombie(V3.ZERO, -1, 0), 0);
        for (int i = 0; i < 3; i++) c.felt(Kit.Arm.SHOT, 0, 8, i);
        assertTrue(c.works(Kit.Arm.SHOT, 5) < 0.1, "three shots for nothing");
        assertEquals(1, c.works(Kit.Arm.BLADE, 5));
        assertTrue(c.works(Kit.Arm.SHOT, 5 + Contact.TRY_AGAIN) > 0.9, "it tries again later");
    }

    @Test void failuresAreForgottenByAndBy() {
        Setbacks s = new Setbacks();
        assertEquals(1, s.trust(Job.Kind.STRIKE, 7, 0));
        s.add(Job.Kind.STRIKE, 7, 1, 0);
        double one = s.trust(Job.Kind.STRIKE, 7, 1);
        s.add(Job.Kind.STRIKE, 7, 1, 2);
        assertTrue(s.trust(Job.Kind.STRIKE, 7, 3) < one);
        assertEquals(1, s.trust(Job.Kind.STRIKE, 8, 3));
        assertEquals(1, s.trust(Job.Kind.STRIKE, 7, 3000));
        for (int i = 0; i < 500; i++) s.add(Job.Kind.STRIKE, i, 1, 3000 + i);
        assertTrue(s.size() <= 33);
    }

    // ---- odds

    @Test void coversWhenHardPressedAndDoesNotWaver() {
        SquadMind m = squad(2);
        for (int t = 0; t < 80; t++) m.tick(Owner.at(V3.ZERO), 24, t);
        assertEquals(Nerve.Posture.PRESS, m.nerve.posture());
        int turns = 0;
        Nerve.Posture last = m.nerve.posture();
        for (int t = 80; t < 440; t++) {
            for (int i = 0; i < 10; i++) m.picture.see(i, new Contact.Sight(new V3(8, 0, i - 5), V3.ZERO, 100, 100, 0.8, 2, 12, Owner.ID, Contact.Sight.HEAVY), 0, t);
            m.tick(Owner.at(V3.ZERO), 24, t);
            if (m.nerve.posture() != last) { turns++; last = m.nerve.posture(); }
        }
        assertTrue(m.nerve.posture().ordinal() >= Nerve.Posture.COVER.ordinal(), "" + m.nerve.posture() + " " + m.nerve.share());
        assertTrue(turns <= 3, "changed its mind " + turns + " times");
    }

    @Test void coversAHurtOwnerWhateverTheOdds() {
        SquadMind m = squad(3);
        for (int t = 0; t < 60; t++) {
            m.picture.see(1, zombie(new V3(6, 0, 0), Owner.ID, 0), 0, t);
            m.tick(new Owner(V3.ZERO, V3.ZERO, V3.ZERO, new V3(1, 0, 0), 0.25, false, false), 24, t);
        }
        assertEquals(Nerve.Posture.COVER, m.nerve.posture());
        assertTrue(list(m).stream().anyMatch(a -> a.job().kind() == Job.Kind.GUARD));
    }

    /** The same fight, by the temper its owner chose: how long it presses, how far it goes, who stays behind. */
    @Test void temperMovesTheEdgesAndNothingElse() {
        int[] pressing = new int[3];
        for (int temper = -1; temper <= 1; temper++) {
            SquadMind m = squad(3);
            m.nerve.temper(temper);
            Map<Nerve.Posture, Integer> spent = new HashMap<>();
            for (int t = 0; t < 900; t++) {
                for (int i = 0; i < t / 90; i++)
                    m.picture.see(i, new Contact.Sight(new V3(8, 0, i - 5), V3.ZERO, 40, 40, 0.8, 2, 7, Owner.ID, 0), 0, t);
                m.tick(Owner.at(V3.ZERO), 24, t);
                spent.merge(m.nerve.posture(), 1, Integer::sum);
            }
            pressing[temper + 1] = spent.getOrDefault(Nerve.Posture.PRESS, 0);
        }
        assertTrue(pressing[0] < pressing[1] && pressing[1] < pressing[2], java.util.Arrays.toString(pressing));
        Nerve careful = new Nerve(), bold = new Nerve();
        careful.temper(-9);
        bold.temper(9);
        assertTrue(careful.reach(24) < new Nerve().reach(24) && bold.reach(24) == 24);
        assertEquals(1, careful.guards(2));
        assertEquals(0, bold.guards(3));    // an even fight: from four up even a bold squad leaves one
        assertEquals(1, bold.guards(4));
    }

    @Test void aBoldSquadStillCoversAHurtOwner() {
        SquadMind m = squad(3);
        m.nerve.temper(1);
        for (int t = 0; t < 60; t++) {
            m.picture.see(1, zombie(new V3(6, 0, 0), Owner.ID, 0), 0, t);
            m.tick(new Owner(V3.ZERO, V3.ZERO, V3.ZERO, new V3(1, 0, 0), 0.25, false, false), 24, t);
        }
        assertEquals(Nerve.Posture.COVER, m.nerve.posture());
    }

    // ---- work

    @Test void spreadsOverSeveralEnemies() {
        SquadMind m = squad(4);
        for (int i = 0; i < 4; i++) m.picture.see(i, zombie(new V3(7, 0, i * 4 - 6), Owner.ID, 0), 0, 0);
        m.tick(Owner.at(V3.ZERO), 24, 0);
        Map<Integer, Integer> on = new HashMap<>();
        for (Ally a : m.squad()) if (a.job().kind().fights()) on.merge(a.job().on(), 1, Integer::sum);
        assertTrue(on.size() >= 3, "" + on);
        assertTrue(on.values().stream().allMatch(n -> n == 1), "" + on);
    }

    @Test void joinsOnWhatIsStrongButNeverMoreBladesThanHaveRoom() {
        SquadMind m = squad(6);
        Contact.Sight big = new Contact.Sight(new V3(8, 0, 0), V3.ZERO, 300, 300, 1.4, 2.7, 15, Owner.ID, Contact.Sight.HEAVY);
        Contact.Sight small = new Contact.Sight(new V3(8, 0, 0), V3.ZERO, 300, 300, 0.6, 2, 15, Owner.ID, 0);
        m.picture.see(1, big, 0, 0);
        m.tick(Owner.at(V3.ZERO), 24, 0);
        assertEquals(3, fighting(m, 1, 3));
        assertTrue(m.squad().stream().allMatch(a -> a.job().on() == 1 || a.job().kind() == Job.Kind.GUARD), "nothing else to do: the rest stands by there");
        SquadMind k = squad(6);
        k.picture.see(1, small, 0, 0);
        k.tick(Owner.at(V3.ZERO), 24, 0);
        assertEquals(2, fighting(k, 1, 2));
    }

    /** Those on {@code id} whose turn it is, when {@code room} have room. */
    private static long fighting(SquadMind m, int id, int room) { return m.squad().stream().filter(a -> a.job().on() == id && a.job().seat() < room).count(); }

    private static void run(SquadMind m, int from, int to, Contact.Sight... s) {
        for (int t = from; t < to; t++) { for (int i = 0; i < s.length; i++) if (s[i] != null) m.picture.see(i, s[i], 0, t); m.tick(Owner.at(V3.ZERO), 28, t); }
    }

    @Test void sharesOutTwoAndTwoAndJoinsOnTheLast() {
        SquadMind m = squad(4);
        run(m, 0, 60, zombie(new V3(9, 0, -4), 100, 0), zombie(new V3(9, 0, 4), 101, Contact.Sight.CALLED));
        assertEquals(2, m.squad().stream().filter(a -> a.job().on() == 0).count(), "though the other one is called");
        assertEquals(2, m.squad().stream().filter(a -> a.job().on() == 1).count());
        m.down(1);
        run(m, 60, 80, zombie(new V3(9, 0, -4), 100, 0));
        assertEquals(4, m.squad().stream().filter(a -> a.job().on() == 0).count());
    }

    /** One that stands by has nothing to keep it from what attacks it. */
    @Test void whoWaitsAnswersItsAttacker() {
        SquadMind m = squad(4);
        Contact.Sight one = zombie(new V3(7, 0, 0), 100, 0);
        run(m, 0, 60, one);
        Ally waits = m.squad().stream().filter(a -> a.job().seat() >= 2).findFirst().orElseThrow();
        run(m, 60, 80, one, zombie(new V3(-9, 0, 6), waits.id, 0));
        assertTrue(waits.job().on() == 1 || m.squad().stream().filter(a -> a.job().on() == 1 && a.job().seat() < 2).count() >= 2, "" + waits.job());
    }

    @Test void guardsOnlyAnOwnerInDanger() {
        SquadMind m = squad(4);
        for (Ally a : m.squad()) if (a.place == 2) a.lean = Ally.Lean.GUARD;
        Contact.Sight far = zombie(new V3(15, 0, 0), Contact.NOBODY, 0);
        run(m, 0, 70, far);
        assertTrue(m.squad().stream().allMatch(a -> a.job().on() == 0), "nothing threatens: all fight");
        run(m, 70, 90, far, zombie(new V3(0, 0, 2), Owner.ID, 0));
        Ally g = m.ally(102);
        assertTrue(g.job().on() == 1 || g.job().kind() == Job.Kind.GUARD, "" + g.job());
        assertTrue(m.squad().stream().filter(a -> a.job().on() == 1 || a.job().kind() == Job.Kind.GUARD).count() >= 2);
    }

    @Test void huntsWhileItHoldsTheFieldButNotFromAnOwnerOnTheWay() {
        SquadMind m = squad(2);
        run(m, 0, 60, zombie(new V3(20, 0, 0), Contact.NOBODY, 0));
        assertTrue(m.squad().stream().allMatch(a -> a.job().on() == 0));
        SquadMind k = squad(2);
        for (int t = 0; t < 40; t++) {
            k.picture.see(0, zombie(new V3(20, 0, 0), Contact.NOBODY, 0), 0, t);
            k.tick(new Owner(V3.ZERO, new V3(0, 0, 1.2), V3.ZERO, new V3(0, 0, 1), 1, false, false), 28, t);
        }
        assertTrue(k.squad().stream().allMatch(a -> a.job().kind() == Job.Kind.ESCORT));
    }

    @Test void aSuppressorTakesTheArcher() {
        Ally a = new Ally(1), b = new Ally(2);
        a.lean = Ally.Lean.SUPPRESS;
        assertTrue(a.lean.to(zombie(V3.ZERO, Owner.ID, Contact.Sight.RANGED)) > b.lean.to(zombie(V3.ZERO, Owner.ID, Contact.Sight.RANGED)));
        assertEquals(0, a.lean.to(zombie(V3.ZERO, Owner.ID, 0)));
    }

    /** 0.1.11.450: of two alike it takes the one that stands in a pack; a gun that holds nobody down does not care. */
    @Test void aSuppressorTakesThePack() {
        for (boolean suppresses : new boolean[]{true, false}) {
            SquadMind m = squad(1);
            Ally a = list(m).get(0);
            a.kit = a.kit.armed(Kit.Arm.SHOT, 6, 24, 3, 5, 10, 0);
            a.lean = suppresses ? Ally.Lean.SUPPRESS : Ally.Lean.NONE;
            for (int t = 0; t < 30; t++) {
                m.picture.see(1, zombie(new V3(9, 0, 0), Contact.NOBODY, 0), 0, t);                 // alone, and a little nearer
                for (int i = 0; i < 4; i++) m.picture.see(2 + i, zombie(new V3(-10, 0, i), Contact.NOBODY, 0), 0, t);
                m.tick(Owner.at(V3.ZERO), 24, t);
            }
            assertEquals(suppresses, a.job().on() != 1, "it went for " + a.job());
        }
    }

    /** 0.1.11.450: who asks why gets what else there was, the best first, each enemy once. */
    @Test void theOptionsSayWhatElseThereWas() {
        SquadMind m = squad(2);
        for (int t = 0; t < 30; t++) {
            m.picture.see(1, zombie(new V3(6, 0, 0), Owner.ID, 0), 0, t);
            m.picture.see(2, zombie(new V3(-9, 0, 0), Contact.NOBODY, 0), 0, t);
            m.tick(Owner.at(V3.ZERO), 24, t);
        }
        for (Ally a : list(m)) {
            var all = m.tactics.options(a, 9);
            assertTrue(all.size() >= 2, "" + all);
            for (int i = 1; i < all.size(); i++) assertTrue(all.get(i - 1).gain() >= all.get(i).gain(), "" + all);
            assertEquals(all.size(), all.stream().map(o -> o.kind() + " " + o.on()).distinct().count());
            assertTrue(all.stream().anyMatch(o -> o.on() == a.job().on()), a.job() + " is not among " + all);
        }
        assertEquals(1, m.tactics.options(list(m).get(0), 1).size());
        assertTrue(m.tactics.options(new Ally(99), 4).isEmpty());
    }

    @Test void aFuseByTheOwnerComesFirst() {
        SquadMind m = squad(1);
        for (int t = 0; t < 30; t++) { m.picture.see(1, zombie(new V3(4, 0, 0), Owner.ID, 0), 0, t); m.tick(Owner.at(V3.ZERO), 24, t); }
        assertEquals(1, list(m).get(0).job().on());
        m.picture.see(2, zombie(new V3(-3, 0, 0), Owner.ID, Contact.Sight.BLAST | Contact.Sight.FUSED), 0, 30);
        m.tactics.stir();
        for (int t = 30; t < 34; t++) m.tick(Owner.at(V3.ZERO), 24, t);
        assertEquals(2, list(m).get(0).job().on(), "the pledge does not hold against a lit fuse");
        assertEquals(Job.Why.FUSE, list(m).get(0).job().why());
    }

    /** Two enemies as good as equal, their worth swinging with every tick: the work must not swing with it. */
    @Test void doesNotFlipFlop() {
        Random r = new Random(5);
        SquadMind m = squad(2);
        for (int t = 0; t < 600; t++) {
            for (int i = 0; i < 3; i++)
                m.picture.see(i, zombie(new V3(8 + r.nextGaussian(), 0, i * 3 - 3 + r.nextGaussian()), Owner.ID, 0), 0, t);
            m.tick(Owner.at(V3.ZERO), 24, t);
        }
        assertTrue(m.tactics.changes() <= 12, "changed hands " + m.tactics.changes() + " times in 30 seconds");
    }

    @Test void givesUpWhatItCannotReach() {
        SquadMind m = squad(1);
        Ally a = list(m).get(0);
        for (int t = 0; t < 20; t++) { see2(m, t); m.tick(Owner.at(V3.ZERO), 24, t); }
        int first = a.job().on();
        for (int i = 0; i < 3; i++) a.setbacks().add(Job.Kind.STRIKE, first, 1, 20);
        for (int t = 20; t < 80; t++) { see2(m, t); m.tick(Owner.at(V3.ZERO), 24, t); }
        assertNotEquals(first, a.job().on());
    }

    private static void see2(SquadMind m, long t) {
        m.picture.see(1, zombie(new V3(6, 0, 1), Owner.ID, 0), 0, t);
        m.picture.see(2, zombie(new V3(7, 0, -2), Owner.ID, 0), 0, t);
    }

    @Test void startsNothingUnderCeaseFire() {
        SquadMind m = squad(3);
        for (int t = 0; t < 40; t++) {
            m.picture.see(1, zombie(new V3(4, 0, 0), Owner.ID, 0), 0, t);
            m.tick(new Owner(V3.ZERO, V3.ZERO, V3.ZERO, new V3(1, 0, 0), 1, true, false), 24, t);
        }
        assertTrue(m.squad().stream().noneMatch(a -> a.job().kind().fights()));
    }

    @Test void leavesCalmMobsAlone() {
        SquadMind m = squad(3);
        m.picture.see(1, zombie(new V3(3, 0, 0), Contact.NOBODY, Contact.Sight.CALM), 0, 0);
        m.tick(Owner.at(V3.ZERO), 24, 0);
        assertTrue(m.squad().stream().allMatch(a -> a.job() == Job.ESCORT));
        m.picture.see(1, zombie(new V3(3, 0, 0), Contact.NOBODY, Contact.Sight.CALM | Contact.Sight.CALLED), 0, 12);
        m.tick(Owner.at(V3.ZERO), 24, 12);
        assertTrue(m.squad().stream().anyMatch(a -> a.job().on() == 1), "called is called");
    }

    @Test void noBlastByTheOwner() {
        Kit rocket = Kit.PLAIN.armed(Kit.Arm.BLAST, 8, 22, 1.5, 20, 60, 4);
        SquadMind m = squad(2, rocket);
        m.picture.see(1, zombie(new V3(3, 0, 0), Owner.ID, 0), 0, 0);
        m.tick(Owner.at(V3.ZERO), 24, 0);
        assertTrue(m.squad().stream().noneMatch(a -> a.job().kind().fights()));
        m.picture.see(1, zombie(new V3(14, 0, 0), Owner.ID, 0), 0, 10);
        m.tick(Owner.at(V3.ZERO), 24, 10);
        assertTrue(m.squad().stream().anyMatch(a -> a.job().kind().fights()));
    }

    @Test void searchesWhereItWasLastSeenAndGivesUp() {
        SquadMind m = squad(1);
        m.picture.see(1, zombie(new V3(8, 0, 0), Owner.ID, 0), 0, 0);
        boolean searched = false;
        for (int t = 0; t < 700; t++) { m.tick(Owner.at(V3.ZERO), 24, t); searched |= list(m).get(0).job().kind() == Job.Kind.SEARCH; }
        assertTrue(searched);
        assertEquals(Job.Kind.ESCORT, list(m).get(0).job().kind());
        assertEquals(0, m.picture.size());
    }

    @Test void aLockedPartIsKept() {
        SquadMind m = squad(3);
        list(m).get(1).only = Job.Kind.GUARD;
        for (int t = 0; t < 30; t++) { for (int i = 0; i < 3; i++) m.picture.see(i, zombie(new V3(9, 0, i * 3), Owner.ID, 0), 0, t); m.tick(Owner.at(V3.ZERO), 24, t); }
        assertTrue(list(m).stream().filter(a -> a.only == Job.Kind.GUARD).allMatch(a -> a.job().kind() == Job.Kind.GUARD || a.job().kind() == Job.Kind.ESCORT));
        assertTrue(list(m).stream().anyMatch(a -> a.only == null && a.job().kind().fights()));
    }

    // ---- what the game asks of it

    /** Three swords, two zombies, the owner strikes one: at once two are on it, and the one farthest off takes the other. */
    @Test void aCallIsAnsweredInTheSameTick() {
        SquadMind m = squad(3, Kit.PLAIN.armed(Kit.Arm.BLADE, 0, 2.5, 0, 6, 12.5, 0));
        double[] x = {5.5, 4.5, 8.5};
        for (int i = 0; i < 3; i++) list(m).get(i).pos = new V3(x[i], 0.5, 6.5);
        Owner o = Owner.at(new V3(1.5, 0, 1.5));
        V3 called = new V3(4.5, 0, 4.5), other = new V3(1.5, 0, 4.5);
        for (int t = 1; t <= 2; t++) {
            m.picture.see(1, zombie(called, -1, 0), 0, t);
            m.picture.see(2, zombie(other, -1, 0), 0, t);
            m.tick(o, 24, t);
        }
        m.picture.see(1, zombie(called, -1, Contact.Sight.CALLED), -1, 2);
        m.tactics.urge();
        assertTrue(m.tick(o, 24, 2));
        assertEquals(2, list(m).stream().filter(a -> a.job().on() == 1).count(), "on the called one");
        Ally far = list(m).get(2);
        assertEquals(2, far.job().kind() == Job.Kind.GUARD ? m.ward(far).id : far.job().on(), "the farthest takes the other");
    }

    /** One alone goes where its owner points, whatever else there is; two see to both. */
    @Test void theCallComesFirstForOneAlone() {
        for (int n = 1; n <= 2; n++) {
            SquadMind m = squad(n);
            m.picture.see(1, zombie(new V3(7, 0, 7), -1, Contact.Sight.CALLED), 0, 0);
            m.picture.see(2, new Contact.Sight(new V3(1.5, 0, 0), V3.ZERO, 20, 20, 0.6, 1.7, 20, Owner.ID, Contact.Sight.BLAST | Contact.Sight.FUSED), 0, 0);
            m.tick(Owner.at(V3.ZERO), 24, 0);
            assertTrue(list(m).stream().anyMatch(a -> a.job().on() == 1), "nobody answers the call, squad of " + n);
            assertEquals(n == 2, list(m).stream().anyMatch(a -> a.job().on() == 2));
        }
    }

    /** What is only heard is known, but only as a guess; what no body gets to is left alone. */
    @Test void whatIsHeardIsAGuess() {
        SquadMind m = squad(1);
        Contact.Sight s = zombie(new V3(6, 0, 0), Owner.ID, 0);
        Contact c = m.picture.hear(4, s, 100);
        assertEquals(Contact.Known.GUESSED, c.known(100));
        assertEquals(6, c.where(100).x(), 1.0E-9);
        m.tick(Owner.at(V3.ZERO), 24, 100);
        assertEquals(4, list(m).get(0).job().on());
        m.picture.see(4, s, 0, 101);
        assertEquals(Contact.Known.SEEN, c.known(101));
        assertFalse(c.sight().is(Contact.Sight.HEARD));
        m.picture.hear(4, s, 103);
        assertEquals(Contact.Known.SEEN, c.known(103), "a sound does not make it less certain");
        m.picture.hear(4, s.with(Contact.Sight.APART), 110);
        m.tactics.urge();
        m.tick(Owner.at(V3.ZERO), 24, 110);
        assertEquals(Job.Kind.ESCORT, list(m).get(0).job().kind());
    }

    @Test void theWatchHearsAndPassesOver() {
        Picture p = new Picture();
        class Mob implements Watch.Subject {
            final int id; final Contact.Sight s; final boolean heard;
            Mob(int id, Contact.Sight s, boolean heard) { this.id = id; this.s = s; this.heard = heard; }
            @Override public int id() { return id; }
            @Override public V3 middle() { return new V3(5, 1, id); }
            @Override public Contact.Sight sight() { return s; }
            @Override public boolean heard() { return heard; }
        }
        Watch w = new Watch();
        Contact.Sight s = zombie(new V3(5, 0, 0), Owner.ID, 0);
        List<Watch.Eye> eyes = List.of(new Watch.Eye(-1, V3.ZERO, 30));
        w.round(p, eyes, List.of(new Mob(1, s, false), new Mob(2, s, true), new Mob(3, null, true)), (a, b) -> false, new Budget(100), 50);
        assertNull(p.get(1), "neither seen nor heard");
        assertTrue(p.get(2).sight().is(Contact.Sight.HEARD));
        assertNull(p.get(3), "none of the squad's business");
        w.round(p, eyes, List.of(new Mob(1, s, false), new Mob(3, null, false)), (a, b) -> true, new Budget(100), 55);
        assertEquals(55, p.get(1).seenAt());
        assertNull(p.get(3));
    }

    @Test void leavesAloneWhatIsNothingForIt() {
        SquadMind m = squad(2);
        list(m).get(0).kit = Kit.PLAIN.armed(Kit.Arm.SHOT, 8, 16, 2.4, 6, 20, 0);
        list(m).get(0).never = java.util.Set.of(1);
        for (int t = 0; t < 60; t++) { m.picture.see(1, zombie(new V3(8, 0, 0), Owner.ID, 0), 0, t); m.tick(Owner.at(V3.ZERO), 24, t); }
        assertNotEquals(1, list(m).get(0).job().on());
        assertEquals(1, list(m).get(1).job().on());
        list(m).get(0).only = Job.Kind.GUARD;
        assertNull(m.ward(list(m).get(0)));
    }

    /** What the GameTests ask of {@code WingmanSquad.worth}: the call before a fuse before the rest, the archer for who suppresses. */
    @Test void theCallBeforeTheFuseBeforeTheRest() {
        Tactics t = new Tactics();
        Ally a = new Ally(100);
        a.pos = new V3(-3, 2, -3);
        Contact.Sight far = zombie(new V3(4, 0, 4), -1, 0), called = zombie(new V3(4, 0, 4), -1, Contact.Sight.CALLED);
        Contact.Sight fuse = new Contact.Sight(new V3(-2, 0, -3), V3.ZERO, 20, 20, 0.6, 1.7, 24, -1, Contact.Sight.BLAST | Contact.Sight.FUSED);
        double z = t.worth(far, a, List.of(a), Owner.at(V3.ZERO), 28), c = t.worth(called, a, List.of(a), Owner.at(V3.ZERO), 28), f = t.worth(fuse, a, List.of(a), Owner.at(V3.ZERO), 28);
        assertTrue(c > f && f > z && c > 100, "called " + c + ", fuse " + f + ", far " + z);
        // two blocks off, an archer beside a zombie
        a.pos = new V3(0, 0, -2);
        Contact.Sight blade = zombie(new V3(-1, 0, 0), -1, 0), bow = new Contact.Sight(new V3(1, 0, 0), V3.ZERO, 20, 20, 0.6, 1.95, 4, -1, Contact.Sight.RANGED);
        double[] more = new double[2];
        for (int i = 0; i < 2; i++) {
            a.lean = i == 0 ? Ally.Lean.SUPPRESS : Ally.Lean.FLANK;
            more[i] = t.worth(bow, a, List.of(a), Owner.at(V3.ZERO), 28) - t.worth(blade, a, List.of(a), Owner.at(V3.ZERO), 28);
        }
        assertTrue(more[0] > more[1] + 10, "suppressor " + more[0] + ", flanker " + more[1]);
        // rockets are for what is well away from the owner
        a.kit = Kit.PLAIN.armed(Kit.Arm.BLAST, 8, 16, 1.5, 10, 30, 3);
        assertEquals(Double.NEGATIVE_INFINITY, t.worth(zombie(new V3(1, 0, 0), Owner.ID, Contact.Sight.CALLED), a, List.of(a), Owner.at(V3.ZERO), 28));
    }

    /** Called back, a Wingman starts nothing: it only answers what goes for the owner or for itself. */
    @Test void calledBackItOnlyDefends() {
        SquadMind m = squad(1);
        Ally a = list(m).get(0);
        a.only = Job.Kind.GUARD;
        m.picture.see(1, zombie(new V3(3, 0, 0), -1, 0), 0, 0);
        m.tick(Owner.at(V3.ZERO), 24, 0);
        assertNull(m.ward(a), "it bothers nobody");
        m.picture.see(2, zombie(new V3(4, 0, 0), a.id, 0), 0, 1);
        m.tick(Owner.at(V3.ZERO), 24, 1);
        assertEquals(2, m.ward(a).id, "it goes for the Wingman");
        m.picture.see(3, zombie(new V3(4, 0, 0), Owner.ID, 0), 0, 2);
        m.tick(Owner.at(V3.ZERO), 24, 2);
        a.ward = Contact.NOBODY;
        assertEquals(3, m.ward(a).id, "it goes for the owner");
    }

    /** Over a low wall the head shows: one line of sight more, and only when the first one is blocked. */
    @Test void theHeadOverTheWallIsSeen() {
        Picture p = new Picture();
        Contact.Sight s = zombie(new V3(5, 0, 0), Owner.ID, 0);
        class Mob implements Watch.Subject {
            @Override public int id() { return 1; }
            @Override public V3 middle() { return new V3(5, 1, 0); }
            @Override public V3 head() { return new V3(5, 1.7, 0); }
            @Override public Contact.Sight sight() { return s; }
        }
        new Watch().round(p, List.of(new Watch.Eye(-1, V3.ZERO, 30)), List.of(new Mob()), (a, b) -> b.y() > 1.5, new Budget(10), 5);
        assertEquals(5, p.get(1).seenAt());
    }

    /** Sent to hold a place, they fight what comes near it, not what is near the owner, and spread over what there is. */
    @Test void aPostIsHeldAgainstWhatComesNearIt() {
        SquadMind m = squad(3);
        V3 post = new V3(40, 0, 0);
        for (Ally a : list(m)) { a.free = false; a.pos = post.add(a.place, 2, 0); }
        m.picture.see(1, zombie(new V3(2, 0, 0), Owner.ID, 0), 0, 0);
        m.picture.see(2, zombie(post.add(5, 0, 0), -1, 0), 0, 0);
        m.picture.see(3, zombie(post.add(-4, 0, 3), -1, 0), 0, 0);
        Owner o = Owner.at(V3.ZERO);
        m.tick(o, 24, 0);
        Owner at = new Owner(o.pos(), o.vel(), post, o.look(), 1, false, false);
        Map<Integer, Integer> on = new HashMap<>();
        for (Ally a : list(m)) on.merge(m.post(a, at, 12).id, 1, Integer::sum);
        assertEquals(java.util.Set.of(2, 3), on.keySet());
        assertNull(m.post(list(m).get(0), new Owner(o.pos(), o.vel(), post, o.look(), 1, true, false), 12), "cease fire");
    }

    /** At its post it does not try what it has just failed at, neither as a guard; after a while, or when it is called, it does again. */
    @Test void whatCannotBeGotAtIsLeftAloneForAWhile() {
        SquadMind m = squad(1);
        Ally a = list(m).get(0);
        a.free = false;
        a.pos = new V3(1, 0, 0);
        Owner o = Owner.at(V3.ZERO);
        m.picture.see(1, zombie(new V3(4, 0, 0), Owner.ID, 0), 0, 0);
        m.tick(o, 24, 0);
        assertEquals(1, m.post(a, o, 12).id);
        assertEquals(1, m.ward(a).id);
        m.failed(a, Job.Kind.STRIKE, 1, 1.2, 0);
        assertNull(m.post(a, o, 12), "it has just failed at it");
        assertNull(m.ward(a));
        m.picture.see(1, zombie(new V3(4, 0, 0), Owner.ID, Contact.Sight.CALLED), 0, 0);
        assertEquals(1, m.post(a, o, 12).id, "its owner calls it");
        m.picture.see(1, zombie(new V3(4, 0, 0), Owner.ID, 0), 0, 200);
        m.tick(o, 24, 200);
        assertEquals(1, m.post(a, o, 12).id, "it tries again");
    }

    /** A creature of another mod whose health is no number: the squad weighs what it can and goes on. */
    @Test void aCreatureWithoutNumbersSpoilsNothing() {
        SquadMind m = squad(2);
        m.picture.see(1, new Contact.Sight(new V3(4, 0, 0), new V3(Double.NaN, 0, 0), Double.NaN, Double.NaN, Double.NaN, -1, Double.POSITIVE_INFINITY, Owner.ID, 0), 0, 0);
        Contact.Sight s = m.picture.get(1).sight();
        assertTrue(s.vel().finite() && s.health() > 0 && s.width() > 0 && s.height() > 0 && s.hurt() < 1.0E7, "" + s);
        for (int t = 0; t < 60; t++) m.tick(Owner.at(V3.ZERO), 24, t);
        m.picture.drop(1);
        for (int t = 60; t < 200; t++) m.tick(new Owner(V3.ZERO, V3.ZERO, V3.ZERO, new V3(1, 0, 0), Double.NaN, false, false), 24, t);
        assertTrue(m.nerve.share() > 0 && m.nerve.share() <= 1, "" + m.nerve.share());
        for (int t = 200; t < 400; t++) m.tick(Owner.at(V3.ZERO), 24, t);
        assertEquals(Nerve.Posture.PRESS, m.nerve.posture());
    }

    /** With a line of sight a tick for all of them, a round takes many ticks: it goes on where it stopped, and nobody is lost meanwhile. */
    @Test void aRoundCutShortGoesOn() {
        Picture p = new Picture();
        class Mob implements Watch.Subject {
            final int id;
            Mob(int id) { this.id = id; }
            @Override public int id() { return id; }
            @Override public V3 middle() { return new V3(5, 1, id); }
            @Override public Contact.Sight sight() { return zombie(new V3(5, 0, id), Owner.ID, 0); }
        }
        List<Watch.Eye> eyes = List.of(new Watch.Eye(-1, V3.ZERO, 30));
        List<Mob> mobs = List.of(new Mob(1), new Mob(2), new Mob(3), new Mob(4));
        Watch w = new Watch();
        Budget all = new Budget(10), one = new Budget(1);
        w.round(p, eyes, mobs, (a, b) -> true, all, 0);
        assertEquals(0, w.at());
        for (int t = 5; t < 9; t++) {
            assertTrue(w.due(t));
            assertEquals(0, w.at(), "not whole yet");
            for (Mob m : mobs) assertTrue(p.get(m.id).seenAt() >= w.at(), "lost without a look: " + m.id);
            w.round(p, eyes, mobs, (a, b) -> true, one, t);
        }
        assertEquals(5, w.at());
        for (Mob m : mobs) assertEquals(4 + m.id, p.get(m.id).seenAt());
        Budget none = new Budget(0);
        for (int t = 10; t <= 10 + Watch.LONGEST; t++) w.round(p, eyes, mobs, (a, b) -> true, none, t);
        assertEquals(10, w.at(), "it does not wait for ever");
    }

    @Test void theSameSuitHasTheSameTemper() {
        assertEquals(Trait.of(Kit.Suit.NANO, Kit.Core.SOLAR, 42), Trait.of(Kit.Suit.NANO, Kit.Core.SOLAR, 42));
        assertNotEquals(Trait.of(Kit.Suit.NANO, Kit.Core.SOLAR, 42), Trait.of(Kit.Suit.NANO, Kit.Core.SOLAR, 43));
    }

    @Test void turnsGoRound() {
        Turns t = new Turns();
        assertTrue(t.take("well", 1, V3.ZERO, 8, 40, 0));
        assertFalse(t.take("well", 2, new V3(3, 0, 0), 8, 40, 10));
        assertTrue(t.take("arc", 2, new V3(3, 0, 0), 8, 40, 10));
        assertTrue(t.take("well", 2, new V3(3, 0, 0), 8, 40, 41));
    }

    @Test void theBudgetHolds() {
        Budget b = new Budget(10);
        assertTrue(b.take(1, 7));
        assertFalse(b.take(1, 4));
        assertTrue(b.take(1, 3));
        assertTrue(b.take(2, 10));
        assertEquals(1, b.refused());
    }
}
