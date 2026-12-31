// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 0.1.11.451: what flies, what sounds once and what runs share one world: who is heard, from where, when, and who steps back. */
class StageTest {
    private static Studio field() throws IOException { return new Studio(new Building().box(-60, -2, -60, 60, 0, 60, Substance.EARTH)).stand(0.5, 2.6, 0.5, 0); }

    private static double level(List<float[][]> out) {
        double[] got = Studio.measure(out);
        return 10 * Math.log10(Math.pow(10, got[0] / 10) + Math.pow(10, got[1] / 10) + Math.pow(10, got[2] / 10));
    }

    private static Craft fly(Studio studio, String kind, double x, double y, double z, float thrust) {
        Craft craft = studio.craft(7, kind, x, y, z);
        craft.thrust = thrust;
        return craft;
    }

    @Test
    void theOwnDriveIsInTheHelmetAndAnotherOneIsOutThere() throws IOException {
        for (boolean own : new boolean[] {true, false}) {
            Studio studio = field();
            List<float[][]> out = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                fly(studio, "jetpack_advanced", own ? 0.5 : 6, 2, 0.5, 1).own = own;
                studio.step(i < 20 ? null : out);
            }
            double head = 0, world = 0;
            for (float[][] block : out)
                for (int s = 0; s < Speakers.COUNT; s++)
                    for (float v : block[s]) if (s == Speakers.HEAD) head += v * v; else world += v * v;
            if (own) assertTrue(head > 2 * world, "own: head " + head + ", world " + world);
            else assertTrue(world > 100 * head, "other: head " + head + ", world " + world);
        }
    }

    /** One recording at one speed: what the pitch does is the flight. */
    @Test
    void whatComesIsHigherAndWhatGoesIsLower() throws IOException {
        Studio studio = field();
        double[] rate = new double[2];
        for (int i = 0; i < 100; i++) {
            fly(studio, "jetpack_electric", -50 + i, 3, 4, 1);
            studio.step(null);
            for (Frame.Slot slot : studio.last()) if (slot.sample.name.contains("electric")) { if (i == 30) rate[0] = slot.rate; if (i == 70) rate[1] = slot.rate; }
        }
        assertEquals(Math.pow(363 / 323., 1), rate[0] / rate[1], 0.03, "20 m/s to and fro: " + rate[0] + " / " + rate[1]);
    }

    @Test
    void aTeleportDoesNotBendThePitch() throws IOException {
        Studio studio = field();
        double least = 9, most = 0;
        for (int i = 0; i < 60; i++) {
            fly(studio, "jetpack_electric", i < 30 ? 10 : -34, 3, 4, 1);
            studio.step(null);
            if (i > 20) for (Frame.Slot slot : studio.last()) if (slot.sample.name.contains("electric")) { least = Math.min(least, slot.rate); most = Math.max(most, slot.rate); }
        }
        assertTrue(most / least < 1.02, least + " to " + most);
    }

    /** The squad that hangs in the air beside its owner for minutes is no news; one that comes by after minutes of flight is. */
    @Test
    void whatHoversFades() throws IOException {
        double[][] levels = new double[2][2];
        for (int kind = 0; kind < 2; kind++) {
            Studio studio = field();
            for (int t = 0; t < 1200; t++) {
                boolean start = t >= 60 && t < 100, end = t >= 1160;
                // it stands beside the ear, or circles it at 12 m/s
                double angle = kind * t * 0.6 / 6;
                List<float[][]> out = start || end ? new ArrayList<>() : null;
                fly(studio, "wingman", 0.5 + 6 * Math.cos(angle), 3, 0.5 + 6 * Math.sin(angle), 0.4f);
                studio.step(out);
                if (out != null) levels[kind][end ? 1 : 0] += level(out) / 40;
            }
        }
        assertTrue(levels[0][0] - levels[0][1] > 2 && levels[0][0] - levels[0][1] < 6, "hovering: " + levels[0][0] + " to " + levels[0][1]);
        assertTrue(Math.abs(levels[1][0] - levels[1][1]) < 1.5, "flying: " + levels[1][0] + " to " + levels[1][1]);
    }

    @Test
    void theNozzleSideIsLouder() throws IOException {
        double[] levels = new double[2];
        for (int i = 0; i < 2; i++) {
            Studio studio = field();
            List<float[][]> out = new ArrayList<>();
            for (int t = 0; t < 40; t++) {
                Craft craft = fly(studio, "wingman", 12, 3, 0.5, 1);
                craft.hx = i == 0 ? 1 : -1;
                studio.step(t < 20 ? null : out);
            }
            levels[i] = level(out);
        }
        assertTrue(levels[0] - levels[1] > 4, "away " + levels[0] + ", towards " + levels[1]);
    }

    @Test
    void farThingsAreHeardLater() throws IOException {
        for (double far : new double[] {5, 120}) {
            Studio studio = new Studio(new Building().box(-20, -2, -20, 140, 0, 20, Substance.EARTH)).stand(0.5, 2.6, 0.5, 0);
            List<String> heard = new ArrayList<>();
            studio.stage.captions((sound, from) -> heard.add(sound));
            studio.run(0.2, null);
            assertTrue(studio.play("maneuver.boom", far, 3, 0.5, false));
            double time = 0;
            while (heard.isEmpty() && time < 2) { studio.step(null); time += Studio.STEP; }
            double wanted = Math.max(0, far - 14) / 343;
            assertEquals(wanted, time, 0.12, far + " m");
        }
    }

    /** The first tick of an own sound comes with the finger, not with the next search of the building. */
    @Test
    void theOwnTriggerIsHeardAtOnce() throws IOException {
        Studio studio = field();
        List<Frame.Slot> now = new ArrayList<>();
        studio.stage.shots.now = now::add;
        assertTrue(studio.play("weapon.rifle.shot", 0.5, 2, 0.5, true));
        assertEquals(1, now.size());
        assertTrue(now.get(0).dry[1] > 0.3 && now.get(0).head);
    }

    /** A gun that fires on, and a warning that gets faster: every one of them is played, and they do not get quieter and quieter. */
    @Test
    void whatIsRepeatedKeepsItsBeat() throws IOException {
        for (var each : java.util.Map.of("weapon.rifle.shot", 4, "weapon.plasma.shot", 3, "fcs.blast_beep", 2).entrySet()) {
            Studio studio = field();
            List<Frame.Slot> now = new ArrayList<>();
            studio.stage.shots.now = now::add;
            double[] power = new double[24];
            for (int i = 0; i < 24; i++) {
                assertTrue(studio.play(each.getKey(), 0.5, 2, 0.5, true));
                for (int t = 0; t < each.getValue(); t++) studio.step(null);
                for (Frame.Slot slot : studio.last()) power[i] = Math.max(power[i], slot.power[Speakers.HEAD * 3 + 1]);
            }
            long played = studio.stage.heard().stream().filter(com.miophas.singularity_iteration.common.client.acoustics.model.Stage.Heard::played).count();
            assertEquals(16, played, each.getKey() + ": some of the last 16 were left out");
            assertTrue(Dsp.powerDb(power[23] / power[0]) > -4, each.getKey() + " fades by " + Dsp.powerDb(power[23] / power[0]));
        }
    }

    /** The slider of the drive is also that of its ignition. */
    @Test
    void theSliderIsForTheIgnitionToo() throws IOException {
        double[] levels = new double[2];
        for (int i = 0; i < 2; i++) {
            Studio studio = field();
            List<Frame.Slot> now = new ArrayList<>();
            studio.stage.shots.now = now::add;
            // it has rested for a while: a hop does not count as a start
            for (int t = 0; t < 40; t++) {
                Craft craft = fly(studio, "jetpack_advanced", 0.5, 2, 0.5, 1);
                craft.own = true;
                craft.running = t >= 30;
                craft.volume = i == 0 ? 1 : 0.1f;
                studio.step(null);
            }
            assertEquals(1, now.size());
            levels[i] = Dsp.powerDb(now.get(0).dry[1]);
        }
        assertEquals(20, levels[0] - levels[1], 0.5);
    }

    @Test
    void thePlantStepsBackForWhatMattersAndComesBack() throws IOException {
        Studio studio = new Studio(new Building().room(-20, 0, -20, 20, 8, 20, Substance.MASONRY)).stand(0.5, 2.6, 0.5, 0);
        for (int i = 0; i < 8; i++) studio.machine("producer/block_powder_elc", -8 + 2 * i, 1, 5, true);
        studio.run(3, null);
        float before = studio.gain(Mixer.PLANT);
        assertTrue(studio.play("suit.totality_on", 0.5, 2, 0.5, true));
        studio.run(0.5, null);
        double under = 20 * Math.log10(studio.gain(Mixer.PLANT) / before);
        assertTrue(under < -6 && under > -11, "steps back by " + under);
        studio.run(9, null);
        assertEquals(before, studio.gain(Mixer.PLANT), 0.02);
    }

    @Test
    void mutedMachinesLeaveTheRestAlone() throws IOException {
        Studio studio = new Studio(new Building().room(-20, 0, -20, 20, 8, 20, Substance.MASONRY)).stand(0.5, 2.6, 0.5, 0);
        for (int i = 0; i < 8; i++) studio.machine("producer/block_powder_elc", -8 + 2 * i, 1, 5, true);
        studio.run(6, null);
        float loud = studio.mixer.around();
        studio.machines = 0;
        studio.run(6, null);
        assertEquals(0, studio.mixer.playing(), "voices nobody hears");
        studio.run(24, null);
        List<float[][]> back = new ArrayList<>();
        studio.machines = 1;
        for (int i = 0; i < 8; i++) studio.machine("producer/block_powder_elc", -8 + 2 * i, 1, 5, true);
        studio.run(0.05, back);
        assertTrue(level(back) < loud, "no old echo comes out: " + level(back));
        studio.machines = 0;
        studio.run(30, null);
        assertTrue(studio.mixer.around() < loud - 20, "around " + loud + ", muted " + studio.mixer.around());
        List<float[][]> out = new ArrayList<>();
        studio.run(0.5, out);
        assertTrue(level(out) < -80, "muted " + level(out));
        out.clear();
        studio.play("weapon.rifle.shot", 3, 2, 0.5, false);
        studio.run(0.5, out);
        assertTrue(level(out) > -45, "a shot " + level(out));
    }

    /** A battle: forty flyers, a hundred shots a second, a fall in the middle of it. */
    @Test
    void aBattleStaysInItsVoicesAndTheRescueIsNotLost() throws IOException {
        Studio studio = field();
        List<String> heard = new ArrayList<>();
        studio.stage.captions((sound, from) -> heard.add(sound));
        java.util.Random random = new java.util.Random(3);
        String[] sounds = {"weapon.rifle.shot", "weapon.plasma.shot", "weapon.energy.hit", "weapon.tachyon.shot", "weapon.rocket.launch", "suit.field_catch"};
        List<float[][]> out = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            for (int c = 0; c < 40; c++) {
                double a = c * 0.4 + i * 0.03, r = 8 + c;
                studio.craft(100 + c, c % 3 == 0 ? "wingman_quantum" : "wingman", Math.cos(a) * r, 5 + c % 7, Math.sin(a) * r).thrust = 0.7f;
            }
            for (int s = 0; s < 5; s++) studio.play(sounds[random.nextInt(sounds.length)], random.nextGaussian() * 20, 3, random.nextGaussian() * 20, false);
            if (i == 60) assertTrue(studio.play("wingman.catch", 20, 8, 0, false));
            studio.step(out);
            assertTrue(studio.last().size() <= Frame.VOICES, "voices " + studio.last().size());
            assertTrue(studio.stage.shots.size() <= 28);
        }
        assertTrue(heard.contains("mio_icif:wingman.catch"), "the catch was lost");
        assertTrue(Studio.measure(out)[3] <= 0.01, "peak " + Studio.measure(out)[3]);
        assertTrue(studio.stage.crafts().stream().allMatch(c -> c.arrived() > 0), "every one of them counts");
    }

    @Test
    void aFlyerThatIsGoneRunsDownAndIsForgotten() throws IOException {
        Studio studio = field();
        for (int i = 0; i < 40; i++) { fly(studio, "wingman", 6, 3, 0.5, 1); studio.step(null); }
        studio.run(1, null);
        assertTrue(studio.stage.crafts().iterator().next().motion() < 0.7);
        studio.run(8, null);
        assertTrue(studio.stage.crafts().isEmpty());
        studio.run(6, null);
        assertEquals(0, studio.mixer.playing());
    }

    private static List<String> captions(Studio studio) {
        List<String> heard = new ArrayList<>();
        studio.stage.captions((sound, from) -> heard.add(sound.substring(9)));
        return heard;
    }

    /** 0.1.11.453: a pack that is lit here says so and runs up; one that comes in from far away, or was there before the listener, has long been running. */
    @Test
    void whatBeginsHereIsHeardToBegin() throws IOException {
        Studio studio = field();
        List<String> heard = captions(studio);
        fly(studio, "wingman", 10, 3, 0.5, 1);
        studio.step(null);
        studio.run(1.5, null);
        assertFalse(heard.contains("power.spin"), "it was there before");
        for (int i = 0; i < 20; i++) { studio.craft(20, "wingman_nano", 55 - i * 0.5, 4, 0.5).thrust = 1; studio.step(null); }
        assertFalse(heard.contains("power.spin"), "it came from far away");
        studio.stand(200, 3, 200, 0);
        for (int i = 0; i < 40; i++) { studio.craft(21, "wingman", 206, 4, 200).thrust = 1; studio.step(null); }
        assertFalse(heard.contains("power.spin"), "the listener came to it");
        studio.stand(0.5, 3, 0.5, 0).step(null);
        double first = 0;
        for (int i = 0; i < 20; i++) {
            Craft own = studio.craft(30, "jetpack_advanced", 0.5, 2, 0.5);
            own.own = true;
            own.thrust = 1;
            studio.step(null);
            if (i == 0) first = own.motion();
        }
        assertEquals(1, heard.stream().filter("jetpack.ignite"::equals).count(), heard.toString());
        assertTrue(first < 0.6, "at full power at once: " + first);
    }

    /** 0.1.11.453: who shoots into the water is heard at the surface, once each way; who wades, or bobs in the waves, is not. */
    @Test
    void theWaterIsHitOnceAndOnlyHard() throws IOException {
        Building lake = new Building().box(-40, -12, -40, 40, 0, 40, Substance.WATER).box(-8, -12, -8, 8, 1, 8, Substance.EARTH);
        for (double speed : new double[] {30, 2}) {
            Studio studio = new Studio(lake).stand(0.5, 3.6, 0.5, 0);
            List<String> heard = captions(studio);
            double y = 1 + speed * 0.8;
            for (int i = 0; i < 64; i++) {
                y += (i < 32 ? -1 : 1) * speed * Studio.STEP;
                Craft craft = fly(studio, "wingman_quantum", 14, y, 0.5, 1);
                craft.wet = y < 1;
                studio.step(null);
            }
            studio.run(0.5, null);
            List<String> water = heard.stream().filter(s -> s.startsWith("flight.water.")).toList();
            assertEquals(speed > 7 ? List.of("flight.water.enter", "flight.water.leave") : List.of(), water, speed + " m/s");
        }
        Studio studio = new Studio(lake).stand(0.5, 3.6, 0.5, 0);
        List<String> heard = captions(studio);
        for (int i = 0; i < 30; i++) {   // skims the surface at 30 m/s, in and out with every tick
            Craft craft = fly(studio, "wingman_quantum", -20 + i * 1.5, 1 + (i % 2 == 0 ? 0.1 : -0.1), 14, 1);
            craft.wet = i % 2 != 0;
            studio.step(null);
        }
        assertTrue(heard.stream().filter(s -> s.startsWith("flight.water.")).count() <= 2, heard.toString());
    }

    /** 0.1.11.453: the thrusters churn only water, and only when they push; no wind blows down there. */
    @Test
    void theThrustersChurnTheWater() throws IOException {
        for (boolean wet : new boolean[] {false, true})
            for (float push : new float[] {0, 1}) {
                Studio studio = field();
                for (int i = 0; i < 40; i++) {
                    Craft craft = fly(studio, "quantum_flight", 0.5, 2, 0.5, push);
                    craft.own = true;
                    craft.wet = wet;
                    craft.speed = 60;
                    studio.step(null);
                }
                List<String> parts = studio.last().stream().map(slot -> slot.sample.name).toList();
                assertEquals(wet && push > 0, parts.contains("mio_icif:flight.water.cavitation"), "wet " + wet + ", push " + push + ": " + parts);
                assertEquals(!wet, parts.contains("mio_icif:maneuver.wind"), "wet " + wet + ": " + parts);
            }
    }

    /** 0.1.11.453: the wearer hears the pressure go, the coolant run and the valve close, in this order. */
    @Test
    void theSuitCoolsInItsOrder() throws IOException {
        Studio studio = field();
        List<String> heard = captions(studio);
        studio.run(2, null);
        for (int i = 0; i < 80; i++) {
            Craft craft = studio.craft(9, "suit_cooling", 0.5, 2.2, 0.5);
            craft.own = true;
            craft.thrust = 1 - i / 80f;
            studio.step(null);
            if (i == 60) assertTrue(studio.last().stream().anyMatch(slot -> slot.sample.name.equals("mio_icif:suit.own.circulation")), "the coolant stands still");
        }
        assertEquals(List.of("suit.own.cooling"), heard);
        studio.run(4, null);
        assertEquals(List.of("suit.own.cooling", "suit.own.valve"), heard);
        assertTrue(studio.stage.crafts().isEmpty());
    }

    /** 0.1.11.454: a worn thruster, a worn core and loose plates are three sounds; a sound Wingman has none of them. */
    @Test
    void whatIsWornIsHeard() throws IOException {
        String[] loops = {"mio_icif:wingman.wear.bearing", "mio_icif:wingman.wear.core", "mio_icif:wingman.wear.rattle"};
        for (int worn = -1; worn < 3; worn++) {
            Studio studio = field();
            for (int i = 0; i < 80; i++) {
                Craft craft = fly(studio, "wingman_nano", 3, 3, 0.5, 0.7f);
                if (worn == 0) craft.bearing = 1;
                if (worn == 1) craft.core = 1;
                if (worn == 2) craft.shell = 1;
                studio.step(null);
            }
            for (int loop = 0; loop < 3; loop++) {
                String name = loops[loop];
                assertEquals(loop == worn, studio.last().stream().anyMatch(slot -> slot.sample.name.equals(name) || slot.sample.name.contains(name.substring(9).replace('.', '/'))), name + " with part " + worn + " worn");
            }
        }
    }

    /** 0.1.11.454: whoever is cut off on the radio is gone at once, the rest of the battle is not. */
    @Test
    void aVoiceCanBeCutOff() throws IOException {
        Studio studio = field();
        assertTrue(studio.play("tac.en.sentinel.break_off", 2, 2, 2, true));
        assertTrue(studio.play("weapon.rocket.launch", 6, 2, 2, false));
        for (int i = 0; i < 4; i++) studio.step(null);
        assertEquals(2, studio.stage.shots.size());
        studio.stage.shots.stop("mio_icif:tac.en.sentinel.break_off");
        assertEquals(1, studio.stage.shots.size());
    }

    /** Hours of flight: the same drive settles down, and a push brings it back. */
    @Test
    void longFlightBecomesACarpet() throws IOException {
        Studio studio = field();
        double[] levels = new double[3];
        for (int part = 0; part < 3; part++) {
            List<float[][]> out = new ArrayList<>();
            for (int i = 0; i < (part == 1 ? 1200 : 60); i++) {
                fly(studio, "quantum_flight", 0.5, 2, 0.5, part == 2 ? 1 : 0.4f).own = true;
                studio.step(i % 1200 >= (part == 1 ? 1160 : 20) ? out : null);
            }
            levels[part] = level(out);
        }
        assertTrue(levels[0] - levels[1] > 2.5, "new " + levels[0] + ", after a minute " + levels[1]);
        assertTrue(levels[2] - levels[1] > 3, "a push " + levels[2]);
    }

    /** 0.1.11.451: under water the world above is far away, what is in the water with one is dull, and the own suit is as near as ever. */
    @Test
    void waterClosesOverTheHead() throws IOException {
        double[] dry = new double[3], wet = new double[3], bright = new double[2];
        for (int i = 0; i < 3; i++) {
            for (boolean sea : new boolean[] {false, true}) {
                Building building = new Building().box(-30, -2, -30, 30, 0, 30, Substance.EARTH);
                if (sea) building.box(-30, 1, -30, 30, 6, 30, Substance.WATER);
                Studio studio = new Studio(building).stand(0.5, 3.6, 0.5, 0);
                List<float[][]> out = new ArrayList<>();
                for (int k = 0; k < 40; k++) {
                    fly(studio, "jetpack_advanced", i == 2 ? 0.5 : 6, i == 0 ? 10 : 3, 0.5, 1).own = i == 2;
                    studio.step(k < 20 ? null : out);
                }
                (sea ? wet : dry)[i] = level(out);
                if (i == 1) for (Frame.Slot slot : studio.last()) if (slot.sample.name.contains("advanced")) bright[sea ? 1 : 0] = Dsp.powerDb(slot.power[2] / slot.power[0]);
            }
        }
        assertTrue(wet[0] < dry[0] - 8, "over the water " + dry[0] + " -> " + wet[0]);
        assertTrue(wet[1] < dry[1] + 3 && wet[1] > wet[0] + 6, "in the water it carries: " + dry[1] + " -> " + wet[1]);
        assertTrue(bright[1] < bright[0] - 8, "but it is dull: " + bright[0] + " -> " + bright[1]);
        assertEquals(dry[2], wet[2], 3, "the own suit");
    }

    /** A word on the radio stands out of a working hall, and does not make anybody jump in a quiet room. */
    @Test
    void theRadioFindsItsLevel() throws IOException {
        double[] word = new double[2], around = new double[2];
        for (int i = 0; i < 2; i++) {
            Studio studio = new Studio(new Building().room(0, 0, 0, 24, 7, 14, Substance.MASONRY)).stand(12.5, 2.6, 7.5, 0);
            for (int k = 0; k < 16; k++) studio.machine("producer/block_compressor_elc", 2 + k % 8 * 3, 1, k < 8 ? 3 : 11, i == 1);
            studio.run(12, null);
            around[i] = studio.mixer.around();
            assertTrue(studio.play("tac.relief", 12, 2, 7, true));
            for (int k = 0; k < 4; k++) studio.step(null);
            for (Frame.Slot slot : studio.last()) if (slot.sample.name.contains("relief")) word[i] = Dsp.powerDb(slot.power[Speakers.HEAD * 3 + 1]);
        }
        assertTrue(around[1] > around[0] + 20, "hall " + around[1] + ", empty " + around[0]);
        assertTrue(word[1] - word[0] > 6 && word[1] - word[0] < 14, "hall " + word[1] + ", empty " + word[0]);
    }
}
