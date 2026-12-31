// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.field.Substance;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 0.1.11.448: machines have weight, tell why they stop, become familiar and are never left out of a crowd. */
class PlantTest {
    private static Studio hall() throws IOException { return new Studio(new Building().room(-20, 0, -20, 20, 8, 20, Substance.MASONRY)).stand(0.5, 2.6, 0.5, 0); }

    private static double level(Studio studio, double seconds) {
        List<float[][]> out = new ArrayList<>();
        studio.run(seconds, out);
        double[] got = Studio.measure(out);
        return 10 * Math.log10(Math.pow(10, got[0] / 10) + Math.pow(10, got[1] / 10) + Math.pow(10, got[2] / 10));
    }

    @Test
    void aTurbineNeedsItsTime() throws IOException {
        Studio studio = hall();
        Machine turbine = studio.machine("generator/block_steam_turbine", 4, 1, 0, false);
        turbine.speed = turbine.load = 0;
        studio.run(0.5, null);
        turbine.running = true;
        turbine.speed = -1;
        turbine.load = 1;
        studio.run(1, null);
        assertTrue(turbine.motion() > 0.05 && turbine.motion() < 0.6, "after a second " + turbine.motion());
        studio.run(14, null);
        assertTrue(turbine.motion() > 0.95, "after fifteen " + turbine.motion());
        turbine.running = false;
        turbine.cause = Machine.Cause.NO_POWER;
        studio.run(2, null);
        assertTrue(turbine.motion() > 0.3, "two seconds after the trip " + turbine.motion());
        studio.run(40, null);
        assertEquals(0, turbine.motion(), "it does come to rest");
    }

    @Test
    void aJamIsShorterThanAPowerCut() throws IOException {
        double[] left = new double[2];
        for (int i = 0; i < 2; i++) {
            Studio studio = hall();
            Machine mill = studio.machine("producer/block_powder_elc", 4, 1, 0, true);
            studio.run(2, null);
            mill.running = false;
            mill.cause = i == 0 ? Machine.Cause.BLOCKED : Machine.Cause.NO_POWER;
            studio.run(0.8, null);
            left[i] = mill.motion();
        }
        assertTrue(left[0] < left[1] * 0.6, "jammed " + left[0] + ", without power " + left[1]);
    }

    @Test
    void eachStopHasItsOwnSound() throws IOException {
        List<String> heard = new ArrayList<>();
        Studio studio = hall();
        studio.stage.captions((sound, from) -> heard.add(sound));
        Machine mill = studio.machine("producer/block_powder_elc", 3, 1, 0, true);
        studio.run(1, null);
        mill.running = false;
        mill.cause = Machine.Cause.BLOCKED;
        studio.run(0.5, null);
        assertTrue(heard.contains("mio_icif:machine.stop.jam"), heard.toString());
        mill.running = true;
        mill.cause = Machine.Cause.NONE;
        studio.run(2, null);
        mill.running = false;
        mill.cause = Machine.Cause.NO_POWER;
        studio.run(0.5, null);
        assertTrue(heard.contains("mio_icif:machine.stop.power_large"), heard.toString());
    }

    /** A net without enough power switches a machine on and off for hours. */
    @Test
    void aMachineThatStuttersDoesNotClatter() throws IOException {
        List<String> heard = new ArrayList<>();
        Studio studio = hall();
        studio.stage.captions((sound, from) -> heard.add(sound));
        Machine mill = studio.machine("producer/block_powder_elc", 3, 1, 0, true);
        studio.run(1, null);
        for (int i = 0; i < 60; i++) {
            mill.running = i % 2 != 0;
            mill.cause = mill.running ? Machine.Cause.NONE : Machine.Cause.NO_POWER;
            studio.run(0.5, null);
        }
        long cuts = heard.stream().filter("mio_icif:machine.stop.power_large"::equals).count();
        assertTrue(cuts >= 1 && cuts <= 3, cuts + " power cuts told in half a minute");
        mill.running = false;
        mill.cause = Machine.Cause.NO_POWER;
        heard.clear();
        studio.run(4, null);
        assertEquals(1, heard.stream().filter("mio_icif:machine.stop.power_large"::equals).count(), "when it stays off that is told, once: " + heard);
    }

    @Test
    void whoComesInHearsMachinesThatRunAndNoStarts() throws IOException {
        List<String> heard = new ArrayList<>();
        Studio studio = hall();
        studio.stage.captions((sound, from) -> heard.add(sound));
        Machine mill = studio.machine("producer/block_powder_elc", 3, 1, 0, true);
        studio.run(1, null);
        assertEquals(1, mill.motion(), 0.01);
        assertFalse(heard.contains("mio_icif:machine.macerator.engage"), heard.toString());
    }

    /** It stood there in silence, thus nobody told the plant of it; its first start still has a beginning. */
    @Test
    void theFirstStartOfAMachineIsHeard() throws IOException {
        List<String> heard = new ArrayList<>();
        Studio studio = hall();
        studio.stage.captions((sound, from) -> heard.add(sound));
        Machine turbine = studio.machine("generator/block_steam_turbine", 4, 1, 0, true), mill = studio.machine("producer/block_powder_elc", 3, 1, 2, true);
        turbine.rested();
        mill.rested();
        studio.run(0.5, null);
        assertTrue(turbine.motion() < 0.5, "it needs its time, yet it is at " + turbine.motion());
        assertTrue(heard.contains("mio_icif:machine.macerator.engage"), heard.toString());
    }

    /** The first use of a recording has to wait for the disk; what it belongs to must not be lost. */
    @Test
    void aCueWaitsForItsRecording() throws IOException {
        List<String> heard = new ArrayList<>();
        Studio studio = hall();
        studio.stage.captions((sound, from) -> heard.add(sound));
        Machine mill = studio.machine("producer/block_powder_elc", 3, 1, 0, true);
        studio.run(1, null);
        studio.reading = 0.3;
        mill.running = false;
        mill.cause = Machine.Cause.BLOCKED;
        studio.run(0.2, null);
        assertFalse(heard.contains("mio_icif:machine.stop.jam"), "too early");
        studio.run(0.3, null);
        assertEquals(1, heard.stream().filter("mio_icif:machine.stop.jam"::equals).count(), heard.toString());
    }

    /** Whoever turns the volume up again does not hear what happened before. */
    @Test
    void theHushForgetsWhatIsOver() throws IOException {
        Studio studio = hall();
        assertTrue(studio.play("machine.complete", 2, 1, 0, false));
        studio.stage.hush();
        studio.run(0.5, null);
        assertEquals(0, studio.mixer.playing());
    }

    @Test
    void theFamiliarStepsBackAndNewsReturns() throws IOException {
        Studio studio = hall();
        studio.yaw = Math.PI;   // looks away
        Machine mill = studio.machine("producer/block_powder_elc", 6, 1, 0, true);
        mill.load = 1;
        studio.run(3, null);
        double fresh = level(studio, 2);
        studio.run(120, null);
        double familiar = level(studio, 2);
        assertTrue(fresh - familiar > 1 && fresh - familiar < 7, "fresh " + fresh + ", familiar " + familiar);
        double before = mill.steady();
        mill.load = 2;
        studio.run(0.2, null);
        assertTrue(mill.steady() < before / 2);
    }

    @Test
    void aBigFactoryIsFullerNotLouder() throws IOException {
        double[] levels = new double[2];
        for (int i = 0; i < 2; i++) {
            Studio studio = hall();
            int machines = 0, wanted = i == 0 ? 12 : 240;
            for (int x = -18; x <= 18 && machines < wanted; x += 2)
                for (int z = -18; z <= 18 && machines < wanted; z += 2)
                    if (Math.abs(x) + Math.abs(z) > 4) {
                        String[] blocks = {"producer/block_powder_elc", "producer/block_compressor_elc", "producer/block_furnace_elc", "producer/block_extractor_elc"};
                        studio.machine(blocks[machines++ % 4], x, 1, z, true);
                    }
            assertEquals(wanted, machines);
            studio.run(1, null);
            levels[i] = level(studio, 1);
            assertTrue(studio.plant.machines().stream().allMatch(m -> m.weight() > 0), "every one of " + wanted + " counts");
            assertTrue(studio.mixer.playing() <= Frame.VOICES);
        }
        assertTrue(levels[1] - levels[0] < 9, "12 machines " + levels[0] + " dB, 240 machines " + levels[1] + " dB");
    }

    @Test
    void aMachineThatIsGoneFallsSilent() throws IOException {
        Studio studio = hall();
        Machine mill = studio.machine("producer/block_powder_elc", 3, 1, 0, true);
        studio.run(1, null);
        studio.plant.remove(mill.key);
        studio.run(5, null);
        assertEquals(0, studio.mixer.playing());
    }
}
