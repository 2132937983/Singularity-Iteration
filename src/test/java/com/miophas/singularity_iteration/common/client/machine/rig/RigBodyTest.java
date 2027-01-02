// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine.rig;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 0.1.11.456: the motion of the machines, for every mechanism that ships. */
class RigBodyTest {
    private static final double FRAME = 1 / 60.0;
    /** How often a part looks the same within one turn (the drawing tool uses it to find where the machine may stop). */
    private static final Map<RigDef.Part, Integer> SAME = new java.util.IdentityHashMap<>();
    private static final Map<String, RigDef> RIGS = rigs();

    private static Map<String, RigDef> rigs() {
        Map<String, RigDef> out = new LinkedHashMap<>();
        Path root = Path.of("src/main/resources/assets/mio_icif/models/block");
        try (var files = Files.walk(root)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String text = Files.readString(f);
                if (!text.contains("\"rig\"")) continue;
                JsonObject rig = JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("rig");
                RigDef def = RigDef.parse(rig);
                out.put(root.relativize(f).toString(), def);
                for (int i = 0; i < def.parts().size(); i++) {
                    JsonObject part = rig.getAsJsonArray("parts").get(i).getAsJsonObject();
                    int same = 1;
                    if (part.has("moves")) for (var m : part.getAsJsonArray("moves"))
                        if (m.getAsJsonObject().has("same")) same = m.getAsJsonObject().get("same").getAsInt();
                        else if (m.getAsJsonObject().get("do").getAsString().equals("spin") && m.getAsJsonObject().has("amount"))
                            same = (int) Math.round(1 / m.getAsJsonObject().get("amount").getAsDouble());      // a carousel: one place on at each beat
                    SAME.put(def.parts().get(i), same);
                }
            }
        } catch (IOException e) { throw new AssertionError(e); }
        return out;
    }

    private static void run(RigBody body, double from, double seconds) {
        for (double t = from; t < from + seconds; t += FRAME) body.advance(t);
    }

    /** 0.1.11.476: a flywheel turns with what is in it, not with what passes through it; every other machine slows down without work. */
    @Test void aFlywheelTurnsWithItsChargeAlone() {
        RigDef wheel = RIGS.get("wiring/block_flywheel.json");
        assertTrue(wheel != null && wheel.free());
        assertEquals(List.of("wiring/block_flywheel.json"), RIGS.entrySet().stream().filter(e -> e.getValue().free()).map(Map.Entry::getKey).toList());
        double[] turned = new double[3];
        double[][] says = {{0, 1}, {1, 1}, {0, .5}};     // load, speed
        for (int i = 0; i < says.length; i++) {
            var body = new RigBody(wheel, 7);
            body.tell(true, RigBody.Fault.NONE, says[i][0], says[i][1], -1, -1, says[i][1] * says[i][1]);
            double from = body.clock();      // a machine that ran before the player came starts anywhere
            run(body, 0, 60);
            turned[i] = body.clock() - from;
        }
        assertEquals(turned[1], turned[0], 1e-6, "the load changes its pace");
        assertEquals(.5, turned[2] / turned[0], .02, "a quarter of the charge is half the speed");
    }

    private static List<float[]> places(RigBody body) {
        List<float[]> out = new ArrayList<>();
        for (RigDef.Part part : body.rig().parts()) {
            float[] m = new float[12];
            body.pose(part, m);
            for (float v : m) assertTrue(Float.isFinite(v), part.name());
            out.add(m);
        }
        return out;
    }

    /** The farthest that a corner of the block moves between two poses of a part. */
    private static double apart(float[] a, float[] b) {
        double most = 0;
        for (int corner = 0; corner < 8; corner++) {
            double sum = 0;
            for (int r = 0; r < 3; r++) {
                double d = a[r * 4 + 3] - b[r * 4 + 3];
                for (int c = 0; c < 3; c++) d += (a[r * 4 + c] - b[r * 4 + c]) * (corner >> c & 1);
                sum += d * d;
            }
            most = Math.max(most, Math.sqrt(sum));
        }
        return most;
    }

    /** The same for a part that looks alike after a share of a turn: the nearest of the places that look the same. */
    private static double apart(float[] a, float[] b, RigDef.Part part) {
        double least = apart(a, b);
        for (int k = 1, n = SAME.get(part); k < n; k++) {
            RigDef.Move spin = part.moves()[0];
            RigDef.Move turned = new RigDef.Move(RigDef.Do.TILT, spin.axis(), spin.curve(), 0, 0, 360.0 * k / n, 0, 0, spin.by(), spin.at());
            float[] m = new float[12];
            RigBody.still(new RigDef(1, 1, 1, 1, 0, List.of(), List.of()), false)
                .pose(new RigDef.Part("", 0, part.px(), part.py(), part.pz(), new RigDef.Move[] {turned}, null, RigDef.Show.ALWAYS, false, true, null, null), m);
            least = Math.min(least, apart(a, m));
        }
        return least;
    }

    @Test
    void theMechanismsAreThere() { assertTrue(RIGS.size() >= 80, "only " + RIGS.size()); }

    /** A machine that stops comes to stand exactly as the chunk mesh shows it: no jump when the parts go back into it. */
    @Test
    void aStoppedMachineStandsAsInTheChunk() {
        RIGS.forEach((name, rig) -> {
            RigBody body = new RigBody(rig, name.hashCode());
            body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
            body.advance(0);
            body.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            run(body, 0, 7.3);
            assertTrue(body.running() && body.speed() > 0.2, name + ": does not start");
            body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
            run(body, 7.3, 60 + 4 * rig.cool());
            assertTrue(body.rests(), name + ": does not come to rest");
            List<float[]> now = places(body), chunk = places(RigBody.still(rig, false));
            for (int i = 0; i < now.size(); i++)
                if (rig.parts().get(i).still() && rig.parts().get(i).show() != RigDef.Show.RUN)
                    assertEquals(0, apart(now.get(i), chunk.get(i), rig.parts().get(i)), 0.006, name + ": " + rig.parts().get(i).name() + " stands elsewhere");
        });
    }

    /** Whoever switches a machine off does not wait long for it to stand, also one that had hardly begun. */
    @Test
    void aMachineComesToRestSoon() {
        RIGS.forEach((name, rig) -> {
            for (double ran : new double[] {0.1, 0.3, 1, 5, 7.7, 20.3}) {
                RigBody body = new RigBody(rig, name.hashCode());
                body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
                body.advance(0);
                body.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
                run(body, 0, ran);
                body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
                double t = ran;
                while (body.speed() > 0 && t < ran + 60) body.advance(t += FRAME);
                assertTrue(t - ran < rig.down() + 2.5 * rig.period() + 0.1 && t - ran < 15.1, name + ": ran " + ran + " s, runs down for " + (t - ran));
            }
        });
    }

    /** One that the player saw standing gathers speed; one that he finds at work is at work. */
    @Test
    void aStartIsSeen() {
        RIGS.forEach((name, rig) -> {
            RigBody started = new RigBody(rig, 9), found = new RigBody(rig, 9);
            started.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
            started.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            found.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            assertEquals(0, started.speed(), name);
            assertEquals(0, started.clock(), name);
            assertTrue(started.heat() < 0.01 && found.speed() == 1 && found.heat() == 1, name);
            run(started, 0, 3 * rig.up());
            assertTrue(started.speed() > 0.9, name);
        });
    }

    /** After a day of work it still stops where the chunk shows it. */
    @Test
    void aDayOfWorkDoesNotMoveTheMarks() {
        RIGS.forEach((name, rig) -> {
            RigBody body = new RigBody(rig, 21);
            body.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            body.advance(0);
            body.advance(86_400);
            body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
            run(body, 86_400, 60 + 4 * rig.cool());
            List<float[]> now = places(body), chunk = places(RigBody.still(rig, false));
            for (int i = 0; i < now.size(); i++)
                if (rig.parts().get(i).still() && rig.parts().get(i).show() != RigDef.Show.RUN)
                    assertEquals(0, apart(now.get(i), chunk.get(i), rig.parts().get(i)), 0.01, name + ": " + rig.parts().get(i).name());
        });
    }

    /** Power that comes and goes changes the speed, never the place: no part jumps while it can be seen moving slowly. */
    @Test
    void aChangeOfLoadDoesNotJump() {
        RIGS.forEach((name, rig) -> {
            RigBody steady = new RigBody(rig, 5), body = new RigBody(rig, 5);
            for (RigBody b : List.of(steady, body)) {
                b.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
                b.advance(0);
                b.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            }
            run(steady, 0, 10);
            run(body, 0, 10);
            double clock = body.clock();
            body.tell(true, RigBody.Fault.NONE, 0.2, 0.3, 0.2, 0.2, -1);
            body.advance(10 + FRAME);
            steady.advance(10 + FRAME);
            assertTrue(body.clock() >= clock && body.clock() - clock <= steady.clock() - clock + 1e-9, name + ": the clock jumps");
            run(body, 10 + FRAME, 8);
            assertTrue(body.speed() < 0.4, name + ": does not slow down");
        });
    }

    /** Without power nothing moves, whatever the last packet said about load. */
    @Test
    void whatDoesNotRunDoesNotMove() {
        RIGS.forEach((name, rig) -> {
            RigBody body = new RigBody(rig, 11);
            body.tell(false, RigBody.Fault.NO_POWER, 1, 1, 0, 0, -1);
            run(body, 0, 2);
            assertEquals(0, body.clock(), name);
            assertEquals(0, body.speed(), name);
        });
    }

    /** A machine that was out of sight for an hour goes on, and one that stopped meanwhile stands. */
    @Test
    void aLongAbsenceIsOneStep() {
        RIGS.forEach((name, rig) -> {
            RigBody body = new RigBody(rig, 3);
            body.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            body.advance(0);
            body.advance(3600);
            places(body);
            assertTrue(body.speed() > 0, name);
            body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
            body.advance(7200);
            assertTrue(body.rests(), name);
        });
    }

    /** The clock is set back when the player changes the world: the machine waits, it does not run backwards. */
    @Test
    void theClockMayBeSetBack() {
        RigBody body = new RigBody(RIGS.values().iterator().next(), 1);
        body.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
        run(body, 500, 1);
        double clock = body.clock();
        body.advance(2);
        assertEquals(clock, body.clock());
        body.advance(2.1);
        assertTrue(body.clock() > clock);
    }

    @Test
    void overclockingIsShownWithMeasure() {
        double last = 0;
        for (double load = 0; load <= 3; load += 0.1) {
            assertTrue(RigBody.pace(load) > last);
            last = RigBody.pace(load);
        }
        assertEquals(1, RigBody.pace(1), 1e-9);
        assertTrue(RigBody.pace(3) < 1.9);
    }

    @Test
    void partsAreWrittenWhereTheyStand() {
        RigMesh mesh = new RigMesh(new float[] {0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1, 0}, new float[8], new float[] {0, 0, -1});
        float[] quarter = {0, 0, -1, 1, 0, 1, 0, 0, 1, 0, 0, 0};       // a quarter turn about y, as a block that looks east
        float[] m = {1, 0, 0, 0.25f, 0, 1, 0, 0, 0, 0, 1, 0};
        RigMesh.compose(quarter, m);
        List<float[]> out = new ArrayList<>();
        mesh.write(m, new float[] {1, 1, 1, 0}, (x, y, z, u, v, c, nx, ny, nz) -> out.add(new float[] {x, y, z, nx, ny, nz}));
        assertEquals(4, out.size());
        assertArrayEquals(new float[] {1, 0, 0.25f, 1, 0, 0}, out.get(0), 1e-6f);
        assertArrayEquals(new float[] {1, 0, 1.25f, 1, 0, 0}, out.get(1), 1e-6f);
    }

    /** How many of the parts called {@code name_0, name_1, ..} are lit; the others must be dark, and no lit one may stand above a dark one. */
    private static int lit(RigBody body, String name, double dark) {
        int count = 0;
        boolean gap = false;
        float[] light = new float[4];
        for (RigDef.Part part : body.rig().parts()) {
            if (!part.name().startsWith(name + "_") || !body.shows(part, false)) continue;
            body.light(part, light);
            if (light[0] > 0.99) {
                assertFalse(gap, part.name() + " is lit above a dark one");
                count++;
            } else {
                assertTrue(light[0] <= dark, part.name() + " is half lit: " + light[0]);
                gap = true;
            }
        }
        return count;
    }

    private static RigBody holding(String rig, boolean runs, double level) {
        RigBody body = new RigBody(RIGS.get(rig), 7);
        body.tell(runs, RigBody.Fault.NONE, 1, 1, 0, 0, level);
        body.advance(0);
        return body;
    }

    /** 0.1.11.458: a box lights one sixth of its cells for each sixth of its charge, from below, and none when it is empty. */
    @Test
    void aBoxLightsItsCellsFromBelow() {
        for (String box : List.of("bat_box", "batbox_charger", "cesu", "cesu_charger", "mfe", "mfe_charger", "mfsu", "mfsu_charger", "lesu", "lesu_charger", "eesu", "eesu_charger"))
            for (int sixths = 0; sixths <= 6; sixths++)
                assertEquals(sixths, lit(holding("wiring/block_" + box + ".json", false, sixths / 6.0), "level", 0.35), box + " holds " + sixths + "/6");
    }

    /** 0.1.11.458: what is drawn in the chunk, as an item and far away is an empty box: every cell clearly darker than a charged one. */
    @Test
    void aBoxWithoutChargeLooksEmpty() throws IOException {
        for (String box : List.of("bat_box", "cesu", "mfe", "mfsu", "lesu", "eesu")) {
            var art = javax.imageio.ImageIO.read(Path.of("src/main/resources/assets/mio_icif/textures/gui/storage/" + box + ".png").toFile());
            int cells = 0;
            for (int x = 0; x < 32; x++) for (int y = 0; y < 32; y++) {
                int empty = art.getRGB(x, y), full = art.getRGB(x + 32, y);
                if (empty == full) continue;
                cells++;
                int a = (empty >> 16 & 255) + (empty >> 8 & 255) + (empty & 255), b = (full >> 16 & 255) + (full >> 8 & 255) + (full & 255);
                assertTrue(a <= 0.4 * b, box + " at " + x + "," + y + ": " + a + " against " + b);
            }
            assertTrue(cells >= 200, box + ": only " + cells + " points show the charge");
        }
    }

    /** 0.1.11.458: the creative generator has a lamp for each voltage its output reaches, also after the rounding on the way to the client; switched off it is black. */
    @Test
    void theCreativeGeneratorCountsItsVoltages() {
        String name = "generator/block_creative_generator.json";
        for (int volts = 1; volts <= 7; volts++) {
            double told = new com.miophas.singularity_iteration.core.api.machine.MachineVitals().level(volts / 7.0).level();
            assertEquals(volts, lit(holding(name, true, told), "volts", 0.2), volts + " of 7");
        }
        RigBody off = holding(name, false, -1);
        for (RigDef.Part part : off.rig().parts()) assertFalse(off.shows(part, true), part.name() + " is seen although it is off");
    }

    private static List<String> names(String rig) { return RIGS.get(rig).parts().stream().map(RigDef.Part::name).toList(); }

    /** 0.1.11.459: both metal formers show the tool of each mode, at rest and at work, and no mode has the tool of another. */
    @Test
    void aMetalFormerShowsTheToolOfItsMode() throws IOException {
        for (String former : List.of("block_metal_former", "block_metal_former_advanced")) {
            var tools = Map.of("rolling", former.endsWith("advanced") ? "fine_a" : "roll_0", "cutting", "blade", "extruding", "ram");
            var variants = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/mio_icif/blockstates/producer/" + former + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(4 * 2 * 3, variants.size(), former);
            for (var v : variants.entrySet()) {
                String mode = v.getKey().substring(v.getKey().indexOf("mode=") + 5), model = v.getValue().getAsJsonObject().get("model").getAsString();
                var parts = names(model.substring("mio_icif:block/".length()).replaceAll("_on$", "") + ".json");
                tools.forEach((m, tool) -> assertEquals(m.equals(mode), parts.contains(tool), v.getKey() + ": " + tool));
            }
        }
    }

    /** 0.1.11.459: a machine whose tool is changed at work goes on at its speed and heat; one that stands has its new tool at rest. */
    @Test
    void aNewToolDoesNotStopTheMachine() {
        RigDef rolls = RIGS.get("producer/block_metal_former.json"), blade = RIGS.get("producer/block_metal_former_cutting.json");
        RigBody body = new RigBody(rolls, 5);
        body.tell(false, RigBody.Fault.NONE, 1, -1, -1, -1, -1);
        body.advance(0);
        body.tell(true, RigBody.Fault.NONE, 1, -1, -1, -1, -1);
        run(body, 0, 4);
        double speed = body.speed(), heat = body.heat(), clock = body.clock();
        assertTrue(speed > 0.9);
        body.refit(blade);
        assertSame(blade, body.rig());
        assertEquals(speed, body.speed());
        assertEquals(heat, body.heat());
        assertEquals(clock, body.clock());
        places(body);
        body.tell(false, RigBody.Fault.NONE, 1, -1, -1, -1, -1);
        run(body, 4, 0.1);          // running down when it is changed back
        body.refit(rolls);
        assertEquals(0, body.speed());
        var still = places(RigBody.still(rolls, false));
        var now = places(body);
        for (int i = 0; i < now.size(); i++) assertEquals(0, apart(still.get(i), now.get(i)), 1e-4, rolls.parts().get(i).name());
    }

    /** 0.1.11.459: no fire without something that burns: the burners of fuel and of loose things, and the two furnaces that are blown with air. */
    @Test
    void onlyWhatBurnsShowsFire() {
        var burning = new java.util.TreeSet<String>();
        RIGS.forEach((file, rig) -> { if (rig.parts().stream().anyMatch(part -> part.name().contains("fire"))) burning.add(file.substring(file.indexOf("block_") + 6, file.length() - 5).replaceAll("_on$", "")); });
        assertEquals(new java.util.TreeSet<>(List.of("thermal_generator", "solid_heat_generator", "drop_generator", "advanced_drop_generator", "blast_furnace", "blast_furnace_advanced")), burning);
    }

    /** 0.1.11.460: an engine has as many pistons as its screen has cylinders, half of them behind each window; what is not in step fires by turns. */
    @Test
    void anEngineHasThePistonsOfItsScreen() {
        var cylinders = java.util.Map.of("semifluid_generator", 4, "advanced_semifluid_generator", 6, "diesel_generator", 6);
        int seen = 0;
        for (var e : RIGS.entrySet()) {
            String name = e.getKey().substring(e.getKey().indexOf("block_") + 6, e.getKey().length() - 5).replaceAll("_on$", "");
            if (!cylinders.containsKey(name)) continue;
            seen++;
            var pistons = e.getValue().parts().stream().filter(part -> part.name().startsWith("piston")).toList();
            assertEquals(cylinders.get(name), pistons.size(), name);
            assertEquals(cylinders.get(name) / 2, pistons.stream().filter(part -> part.name().endsWith("_rear")).count(), name + " behind");
            var phases = new java.util.TreeSet<Long>();
            RigBody body = new RigBody(e.getValue(), 1);
            body.tell(false, RigBody.Fault.NONE, 0, 0, 0, 0, -1);
            body.advance(0);
            body.tell(true, RigBody.Fault.NONE, 1, 1, 1, 1, -1);
            run(body, 0, 9.37);
            for (var part : pistons) { float[] m = new float[12]; body.pose(part, m); phases.add(Math.round(m[7] * 1e4)); }
            assertTrue(phases.size() >= pistons.size() / 2, name + ": the pistons move as one " + phases);
        }
        assertTrue(seen >= 3, "engines: " + seen);
    }
}
