package sitest.lab;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode.DispatchMode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import sitest.lab.LabGrid.Cabinet;
import sitest.lab.LabGrid.Maker;
import sitest.lab.LabGrid.Node;

/** 0.1.11.477: lines that a substation joins, settled by the distributor of the game with the rule of the game ({@link HubRule}). */
class SubstationLabTest {
    private static final long HV = 512, EV = 2048;

    /** Some lines and the stations between them. */
    private static final class Yard {
        final List<LabGrid> lines = new ArrayList<>();
        final List<List<Cabinet>> stations = new ArrayList<>();
        final double loss;
        final DispatchMode mode;
        double used, start;
        long now;
        Yard(DispatchMode mode, double loss) { this.mode = mode; this.loss = loss; }
        LabGrid line() { var g = new LabGrid(mode, 50, loss); lines.add(g); return g; }
        Cabinet cabinet(int station, LabGrid line, long packet) {
            while (stations.size() <= station) stations.add(new ArrayList<>());
            var c = new Cabinet("cabinet " + lines.indexOf(line), line, lines.indexOf(line), station, packet);
            stations.get(station).add(c);
            return c;
        }
        void run(int ticks, Consumer<Yard> work) {
            if (now == 0) start = stored();
            for (int t = 0; t < ticks; t++, now++) {
                for (var line : lines) for (var l : line.loads) { double eu = Math.min(l.stored, l.rate); if (work == null) continue; l.stored -= eu; used += eu; }
                if (work != null) work.accept(this);
                for (var s : stations) HubRule.turn(s, now);
                for (var line : lines) line.settle(now);
            }
        }
        double stored() { double sum = 0; for (var g : lines) sum += g.stored(); return sum; }
        double lost() { double sum = 0; for (var g : lines) sum += g.dissipated; return sum; }
        void books() {
            double made = 0;
            for (var g : lines) made += g.made();
            assertEquals(start + made, stored() + used + lost(), 1e-3 * (1 + made) + 1, "energy made or lost");
        }
    }

    private static Node load(LabGrid g, String name, long eu) { var n = new Node(name, eu * 4, eu, 32); g.loads.add(n); return n; }
    private static Node store(LabGrid g, String name, long capacity, long rate, double part) { var n = new Node(name, capacity, rate, rate); n.stored = capacity * part; g.stores.add(n); return n; }
    private static Maker sun(LabGrid g, long eu) { var m = new Maker("sun", eu * 4, eu * 4, EV, false, t -> eu); g.makers.add(m); return m; }
    private static Maker fuel(LabGrid g, long eu) { var m = new Maker("fuel", eu * 4, eu * 4, EV, true, t -> eu); g.makers.add(m); return m; }
    private static final Consumer<Yard> WORK = y -> { };

    @Test void oneLineFeedsTheLoadsOfAnotherAndThenItsBatteries() {
        for (double loss : new double[] {0, .02}) {
            var y = new Yard(DispatchMode.SMART, loss);
            var hill = y.line(); var town = y.line();
            sun(hill, 6000);
            load(town, "press", 3000);
            var battery = store(town, "battery", 4_000_000, 4 * EV, .2);
            y.cabinet(0, hill, EV); y.cabinet(0, town, HV);
            y.run(200, WORK);
            double had = battery.stored, did = y.used;
            y.run(400, WORK);
            assertEquals(3000 * 400, y.used - did, 1, "the press runs without a break");
            assertTrue(battery.stored - had > 400 * 2500 * (1 - 3 * loss), "the rest charges the battery: " + (battery.stored - had));
            y.books();
        }
    }

    @Test void aBatteryFeedsLoadsElsewhereButNoOtherBattery() {
        for (var mode : DispatchMode.values()) {
            var y = new Yard(mode, .02);
            var west = y.line(); var east = y.line();
            var full = store(west, "full", 8_000_000, EV, 1);
            var empty = store(east, "empty", 8_000_000, EV, 0);
            var press = load(east, "press", 1000);
            y.cabinet(0, west, EV); y.cabinet(0, east, EV);
            y.run(1500, WORK);
            double did = y.used, was = empty.stored;
            y.run(500, WORK);
            assertEquals(1000 * 500, y.used - did, 1, mode + ": the press");
            assertEquals(was, empty.stored, 1, mode + ": a battery was emptied into another");
            assertTrue(full.stored < 8_000_000);
            // nothing to do: nothing moves
            y.run(200, null);
            double rest = y.lost(), held = full.stored;
            y.run(1000, null);
            assertEquals(rest, y.lost(), 1e-6, mode + ": energy goes around at rest");
            assertEquals(held, full.stored, 1e-6);
            y.books();
        }
    }

    @Test void nothingGoesAroundOnALineThatHelpsItself() {
        var y = new Yard(DispatchMode.SMART, .02);
        var a = y.line(); var b = y.line();
        sun(a, 4000);
        load(a, "here", 1500);
        load(b, "there", 1500);
        var own = y.cabinet(0, a, EV); y.cabinet(0, b, EV);
        y.run(200, WORK);
        double back = own.out;      // the machines filled themselves for the first time
        y.run(2800, WORK);
        assertEquals(back, own.out, 1e-6, "the line got its own energy back");
        assertTrue(y.used > 2900 * 3000);
        // a full bus gives the surplus no room, and keeps still
        assertEquals(100, own.memory.state().level(), 3);
        y.books();
    }

    @Test void twoStationsPassEnergyAlongATrunk() {
        for (var mode : new DispatchMode[] {DispatchMode.MERIT, DispatchMode.SMART}) for (boolean battery : new boolean[] {false, true}) {
            var y = new Yard(mode, .01);
            var plant = y.line(); var trunk = y.line(); var town = y.line();
            if (battery) store(plant, "battery", 40_000_000, 4 * EV, 1); else sun(plant, 5000);
            load(town, "town", 3000);
            var store = store(town, "store", 20_000_000, EV, .1);
            y.cabinet(0, plant, EV); y.cabinet(0, trunk, 8192);
            y.cabinet(1, trunk, 8192); y.cabinet(1, town, EV);
            y.run(1500, WORK);
            double did = y.used, was = store.stored;
            y.run(500, WORK);
            String what = mode + (battery ? " from a battery" : " from the sun");
            assertEquals(3000 * 500, y.used - did, 1, what);
            if (battery) assertEquals(was, store.stored, 1, what + ": into the other battery");
            else assertTrue(store.stored - was > 500 * 1500, what + ": the rest charges the far battery: " + (store.stored - was));
            y.run(300, null);
            double rest = y.lost();
            y.run(1000, null);
            if (battery) assertEquals(rest, y.lost(), 1e-6, what + ": the stations pass energy to and fro");
            y.books();
        }
    }

    @Test void theTrunkTurnsAroundByItself() {
        var y = new Yard(DispatchMode.MERIT, .01);
        var west = y.line(); var trunk = y.line(); var east = y.line();
        // the sun of the west by day, the wind of the east by night
        west.makers.add(new Maker("sun", 20_000, 20_000, EV, false, t -> t % 2400 < 1200 ? 6000 : 0));
        east.makers.add(new Maker("wind", 20_000, 20_000, EV, false, t -> t % 2400 < 1200 ? 0 : 6000));
        load(west, "west", 2000); load(east, "east", 2000);
        var a = y.cabinet(0, west, EV); var at = y.cabinet(0, trunk, EV); var bt = y.cabinet(1, trunk, EV); var b = y.cabinet(1, east, EV);
        y.run(2400, WORK);
        double did = y.used, toEast = at.out, toWest = bt.out;
        y.run(4800, WORK);
        assertTrue(y.used - did > 4000 * 4800 * .995, "a break at the change: " + (y.used - did) / (4000 * 4800));
        assertTrue(at.out - toEast > 2 * 1200 * 1900 && bt.out - toWest > 2 * 1200 * 1900);
        assertTrue(a.out > 0 && b.out > 0);
        y.books();
    }

    @Test void fuelDoesNotFillFarBatteriesBeyondTheReserve() {
        var y = new Yard(DispatchMode.SMART, 0);
        var plant = y.line(); var town = y.line();
        var motor = fuel(plant, 4000);
        var battery = store(town, "battery", 2_000_000, 4 * EV, .2);
        y.cabinet(0, plant, EV); y.cabinet(0, town, EV);
        y.run(3000, WORK);
        assertEquals(50, LabGrid.fill(battery), 6, "the reserve");
        double burnt = motor.burnt;
        y.run(1000, WORK);
        assertTrue(motor.burnt - burnt <= 20_000, "fuel burns for nothing: " + (motor.burnt - burnt));
        y.books();
    }

    @Test void theImportantLineIsTheLastToStop() {
        var y = new Yard(DispatchMode.SMART, 0);
        var plant = y.line(); var guard = y.line(); var shops = y.line(); var lamps = y.line();
        sun(plant, 3000);
        var turret = load(guard, "turret", 1000); var shop = load(shops, "shop", 1500); var lamp = load(lamps, "lamp", 4000);
        y.cabinet(0, plant, EV);
        y.cabinet(0, guard, HV).priority = 0;
        y.cabinet(0, shops, HV);
        y.cabinet(0, lamps, HV).priority = 2;
        y.run(2000, WORK);
        double t = turret.in, s = shop.in, l = lamp.in;
        y.run(1000, WORK);
        assertEquals(1000 * 1000, turret.in - t, 1000);
        assertEquals(1500 * 1000, shop.in - s, 3000);
        assertEquals(500 * 1000, lamp.in - l, 30_000, "what is left");
        y.books();
    }

    @Test void aCabinetThatIsSwitchedOffLeavesTheRestAlone() {
        var y = new Yard(DispatchMode.MERIT, 0);
        var a = y.line(); var b = y.line(); var c = y.line();
        sun(a, 6000);
        load(b, "b", 1000); load(c, "c", 1000);
        y.cabinet(0, a, EV); y.cabinet(0, b, EV);
        var third = y.cabinet(0, c, 32768);
        y.run(1000, WORK);
        third.open = false;
        y.run(1, WORK);
        assertEquals(0, third.stored, 1e-9, "its energy moved to the others");
        double did = y.used;
        y.run(500, WORK);
        assertEquals(1000 * 500, y.used - did, 4001);
        y.books();
    }

    /** Two cabinets on one line, or one cabinet alone: nothing to join, so nothing is taken, and what is left on the bus goes back. */
    @Test void aStationWithOneLineTakesNothingAndGivesBackWhatItHolds() {
        var y = new Yard(DispatchMode.SMART, .02);
        var a = y.line(); var b = y.line();
        sun(a, 500);
        load(a, "a", 1000); load(b, "b", 400);
        var battery = store(a, "battery", 8_000_000, EV, .5);
        var first = y.cabinet(0, a, EV); var second = y.cabinet(0, a, EV); var far = y.cabinet(0, b, EV);
        y.run(600, WORK);
        assertTrue(first.stored + second.stored + far.stored > 1000, "the bus is charged");
        far.open = false;
        y.run(600, WORK);
        assertEquals(0, first.stored + second.stored + far.stored, 1, "what it held went back to the line");
        double lost = y.lost(), held = battery.stored;
        y.run(200, null);
        assertTrue(first.stored + second.stored < 1 && y.lost() - lost <= 500 * 200 * .02 + 1, "more is lost than what the sun sends to the battery: " + (y.lost() - lost));
        assertTrue(battery.stored >= held, "the battery feeds nobody");
        y.books();
    }

    @Test void theLargestStandardPacketThatALineBears() {
        assertEquals(32, HubRule.packet(5, 32768));
        assertEquals(32, HubRule.packet(127, 32768));
        assertEquals(128, HubRule.packet(128, 32768));
        assertEquals(2048, HubRule.packet(8191.9, 32768));
        assertEquals(32768, HubRule.packet(Double.POSITIVE_INFINITY, 32768));
    }
}
