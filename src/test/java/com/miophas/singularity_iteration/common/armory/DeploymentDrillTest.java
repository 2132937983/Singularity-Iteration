// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.advent.Custody;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * 0.1.11.468: many calls, many interruptions, and every item is counted after each tick. The rules are those of the mod ({@link Custody},
 * {@link HomeLedger}); the world round them is a model of what {@code ArmoryPieceEntity} and {@code ArmoryRemoteService} do with them. It
 * shows that the order of events cannot lose or double an item as long as they keep to the rules; that they do is for the GameTests to show.
 */
final class DeploymentDrillTest {
    private static final int SETS = 6, PIECES = 6, HAND = 5, PACK = 12;

    private static final class Flight {
        final Custody custody = new Custody();
        final int piece, set;
        final long contact;
        final int hand;
        final String held;
        String item;
        Flight(int piece, int set, String item, long contact, int hand, String held) { this.piece = piece; this.set = set; this.item = item; this.contact = contact; this.hand = hand; this.held = held; }
    }

    /** One player with an Armory. */
    private static final class Camp {
        final String name;
        final String[][] rack = new String[SETS][PIECES];
        final String[] worn = new String[HAND], pack = new String[PACK];
        final List<String> ground = new ArrayList<>();
        final List<Flight> flights = new ArrayList<>();
        HomeLedger ledger = HomeLedger.EMPTY;
        /** 0.1.11.469 (KINESIS): all six suits are of the same model; the numbers that the things carry ({@link HomeTag}) tell them apart. */
        final boolean alike;
        final Map<String, Long> numbers = new HashMap<>();
        long drawn;
        int selected;
        long busy;
        int calls, refused;

        Camp(String name) { this(name, false); }

        Camp(String name, boolean alike) {
            this.name = name;
            this.alike = alike;
            for (int s = 0; s < SETS; s++) for (int p = 0; p < PIECES; p++) rack[s][p] = name + ":" + s + "/" + p;
            pack[0] = name + ":stone";
        }

        /** What the game calls it. */
        private String kind(String item) { return alike && item.indexOf('/') > 0 ? name + ":" + item.substring(item.indexOf('/')) : item; }

        private long number(String item) { return numbers.getOrDefault(item, 0L); }

        private HomeLedger.Home home(int piece, String item) { return ledger.find(piece, kind(item), number(item)); }

        private void gone(int piece, String item) { ledger = ledger.gone(piece, kind(item), number(item)); }

        private void came(int piece, int set, String item) {
            numbers.put(item, ++drawn);
            ledger = ledger.came(piece, set, kind(item), drawn);
        }

        List<String> all() {
            List<String> out = new ArrayList<>(ground);
            for (String[] row : rack) out.addAll(Arrays.asList(row));
            out.addAll(Arrays.asList(worn));
            out.addAll(Arrays.asList(pack));
            for (Flight f : flights) if (f.custody.carries()) out.add(f.item);
            out.removeIf(i -> i == null);
            out.sort(null);
            return out;
        }

        void call(int set, long now, Random r) {
            if (now < busy) { refused++; return; }
            calls++;
            long last = now;
            for (int p = 0; p < PIECES; p++) {
                if (rack[set][p] == null) continue;
                long contact = now + 8 + p * 2L + r.nextInt(20);
                flights.add(new Flight(p, set, rack[set][p], contact, selected, pack[selected]));
                rack[set][p] = null;
                last = Math.max(last, contact);
            }
            busy = last + 20;
        }

        void sendHome(long now) {
            if (now < busy) { refused++; return; }
            for (int p = 0; p < HAND; p++) if (worn[p] != null) { String i = worn[p]; worn[p] = null; leave(p, i); }
            if (pack[selected] != null && home(HAND, pack[selected]) != null) { String i = pack[selected]; pack[selected] = null; leave(HAND, i); }
        }

        private void leave(int piece, String item) {
            HomeLedger.Home home = home(piece, item);
            gone(piece, item);
            store(piece, item, home == null ? -1 : home.set(), -1);
        }

        /** Its own place, else the place left for it, else any; at the worst the ground. */
        void store(int piece, String item, int home, int exchange) {
            for (int s : new int[]{home, exchange, 0, 1, 2, 3, 4, 5}) if (s >= 0 && rack[s][piece] == null) { rack[s][piece] = item; numbers.remove(item); return; }
            ground.add(item);
        }

        void seat(Flight f) {
            if (!f.custody.carries()) return;
            int place = -1;
            if (f.piece == HAND) {
                int free = -1;
                for (int i = PACK - 1; i >= 0; i--) if (pack[i] == null) free = i;
                place = Custody.grasp(f.hand, f.held == null ? pack[f.hand] == null : f.held.equals(pack[f.hand]), selected, pack[selected] == null, free);
                if (place < 0) { home(f); return; }
            }
            if (!f.custody.pass(Custody.Holder.WEARER)) return;
            String old = place >= 0 ? pack[place] : worn[f.piece];
            if (place >= 0) pack[place] = f.item; else worn[f.piece] = f.item;
            HomeLedger.Home known = old == null ? null : home(f.piece, old);
            int from = known == null ? -1 : known.set();
            if (old != null) gone(f.piece, old);
            came(f.piece, f.set, f.item);      // as ArmoryPieceEntity.noted: first where the old one belongs, then the new one
            if (old == null) return;
            if (from < 0 && f.piece == HAND) for (int i = 0; i < PACK; i++) if (i != selected && pack[i] == null) { pack[i] = old; return; }
            store(f.piece, old, from, f.set);
        }

        void home(Flight f) { if (f.custody.pass(Custody.Holder.HOME)) store(f.piece, f.item, f.set, f.set); }

        void step(long now, Random r) {
            int what = r.nextInt(100);
            if (what < 8) for (int i = r.nextInt(3); i >= 0; i--) call(r.nextInt(SETS), now, r);        // the key is hit again and again
            else if (what < 12) sendHome(now);
            else if (what < 14) for (Flight f : flights) home(f);                                           // logged out, or the Armory is broken
            else if (what < 15) {                                                                            // dead: what is worn falls, what flies goes home
                for (int i = 0; i < HAND; i++) if (worn[i] != null) { ground.add(worn[i]); gone(i, worn[i]); worn[i] = null; }
                for (Flight f : flights) home(f);
            } else if (what < 25) selected = r.nextInt(9);
            else if (what < 30) { int a = r.nextInt(PACK), b = r.nextInt(PACK); String t = pack[a]; pack[a] = pack[b]; pack[b] = t; }
            else if (what < 34 && !ground.isEmpty()) for (int i = 0; i < PACK; i++) if (pack[i] == null) { pack[i] = ground.removeLast(); break; }
            for (Flight f : new ArrayList<>(flights)) {
                boolean killed = r.nextInt(400) == 0, both = now >= f.contact && r.nextInt(6) == 0;
                // the contact and a removal in one tick, in either order, and the contact told twice
                if (killed || both && r.nextBoolean()) home(f);
                if (now >= f.contact) { seat(f); seat(f); }
                if (both) home(f);
            }
            flights.removeIf(f -> !f.custody.carries());
        }
    }

    @Test
    void nothingIsLostOrDoubledHoweverItIsInterrupted() {
        int calls = 0, refused = 0;
        for (int seed = 0; seed < 300; seed++) {
            Random r = new Random(seed);
            Camp camp = new Camp("a", seed % 2 == 1);
            List<String> before = camp.all();
            for (long now = 0; now < 2000; now++) {
                camp.step(now, r);
                assertEquals(before, camp.all(), "seed " + seed + " tick " + now);
            }
            calls += camp.calls;
            refused += camp.refused;
        }
        assertTrue(calls > 5000 && refused > 5000, calls + " calls, " + refused + " refused");
    }

    /** Twenty players at the same time: what belongs to one is never with another. */
    @Test
    void manyPlayersDoNotMixTheirThings() {
        Random r = new Random(7);
        List<Camp> camps = new ArrayList<>();
        for (int i = 0; i < 20; i++) camps.add(new Camp("p" + i));
        List<List<String>> before = camps.stream().map(Camp::all).toList();
        for (long now = 0; now < 4000; now++) for (Camp c : camps) c.step(now, r);
        for (int i = 0; i < camps.size(); i++) assertEquals(before.get(i), camps.get(i).all());
    }

    /** With nobody in between, a hundred changes leave every suit whole in its own row. */
    @Test
    void aHundredChangesLeaveEverySuitInItsRow() { hundredChanges(false); }

    /** 0.1.11.469 (KINESIS): six suits of one model, each with its own enchantments, modules and charge. */
    @Test
    void sixSuitsOfOneModelStayApart() { hundredChanges(true); }

    /** 0.1.11.469 (KINESIS): six tools of one model lie in the pack together, and are sent home in any order: each one goes to its own suit. */
    @Test
    void sixToolsOfOneModelFindHome() {
        for (int seed = 0; seed < 200; seed++) {
            Random r = new Random(seed);
            Camp camp = new Camp("a", true);
            long now = 0;
            List<Integer> places = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
            for (boolean out : new boolean[] {true, false}) {
                Collections.shuffle(places, r);
                for (int i = 0; i < SETS; i++) {
                    camp.selected = places.get(i);      // each tool comes into a place of its own, so none is put away
                    if (out) camp.call(i, now, r); else camp.sendHome(now);
                    for (long end = now + 80; now < end; now++) for (Flight f : new ArrayList<>(camp.flights)) if (now >= f.contact) camp.seat(f);
                    camp.flights.removeIf(f -> !f.custody.carries());
                }
            }
            for (int s = 0; s < SETS; s++) for (int p = 0; p < PIECES; p++) assertEquals("a:" + s + "/" + p, camp.rack[s][p], "seed " + seed);
        }
    }

    private static void hundredChanges(boolean alike) {
        Random r = new Random(3);
        Camp camp = new Camp("a", alike);
        camp.selected = 8;
        long now = 0;
        for (int i = 0; i < 100; i++) {
            camp.call(r.nextInt(SETS), now, r);
            for (long end = now + 80; now < end; now++) for (Flight f : new ArrayList<>(camp.flights)) if (now >= f.contact) camp.seat(f);
            camp.flights.removeIf(f -> !f.custody.carries());
        }
        camp.sendHome(now);
        for (int s = 0; s < SETS; s++) for (int p = 0; p < PIECES; p++) assertEquals("a:" + s + "/" + p, camp.rack[s][p]);
        assertEquals(100, camp.calls);
    }
}
