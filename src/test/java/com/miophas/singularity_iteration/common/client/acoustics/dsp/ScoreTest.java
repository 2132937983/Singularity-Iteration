// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** 0.1.11.452: what is worked out instead of recorded is as clean, as loud and as steady as a recording, and costs no memory. */
class ScoreTest {
    private static final Path DATA = Path.of("src/main/resources/assets/mio_icif/acoustics");

    private static Map<String, Score> scores() throws IOException {
        Map<String, Score> out = new TreeMap<>();
        for (String file : new String[] {"scores", "composed"})
            for (var e : JsonParser.parseString(Files.readString(DATA.resolve(file + ".json"))).getAsJsonObject().getAsJsonObject("scores").entrySet())
                if (e.getValue() instanceof JsonObject o) out.put(e.getKey(), Score.of(o));
        return out;
    }

    private static Score of(String json) { return Score.of(JsonParser.parseString(json).getAsJsonObject()); }
    private static double power(float[] x) { double sum = 0; for (float v : x) sum += v * v; return sum / x.length; }

    /** Power near a frequency, by the shape of a window two hertz wide. */
    private static double at(float[] x, double hz) {
        double re = 0, im = 0;
        int n = Math.min(x.length, Dsp.RATE);
        for (int i = 0; i < n; i++) {
            double w = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / n), a = 2 * Math.PI * hz * i / Dsp.RATE;
            re += x[i] * w * Math.cos(a);
            im += x[i] * w * Math.sin(a);
        }
        return (re * re + im * im) / ((double) n * n) * 8;
    }

    @Test
    void nothingEverBreaks() throws IOException {
        List<String> wrong = new ArrayList<>();
        scores().entrySet().parallelStream().forEach(e -> {
            Synth synth = new Synth();
            float[] x = new float[Dsp.BLOCK];
            synth.start(e.getValue(), 0.3, 77);
            double usual = 0, most = 0, mean = 0;
            for (int i = 0; i < 300; i++) { synth.read(x, 1, 1, 1); usual = Math.max(usual, power(x)); }
            // Wilder than any machine: from standstill to overspeed, from idle to twice the load, past the ear and back.
            for (int i = 0; i < 900; i++) {
                synth.read(x, 0.8 + 0.8 * Math.sin(i * 0.031), 1.2 + 1.3 * Math.sin(i * 0.017), 1.4 + Math.sin(i * 0.07));
                for (float v : x) { most = Math.max(most, Math.abs(v)); mean += v; }
            }
            mean /= 900. * Dsp.BLOCK;
            synchronized (wrong) {
                if (!(most < 14 * Math.sqrt(usual))) wrong.add(e.getKey() + " peaks at " + most + " of " + Math.sqrt(usual));
                if (!(Math.abs(mean) < 0.02 * Math.sqrt(usual))) wrong.add(e.getKey() + " has a mean of " + mean);
            }
        });
        assertEquals(List.of(), wrong);
    }

    /** Whoever comes nearer hears the loop turn into the performance: both have to be equally loud, and the loop has to close. */
    @Test
    void theLoopIsAPieceOfThePerformance() throws IOException {
        List<String> wrong = new ArrayList<>();
        scores().entrySet().parallelStream().forEach(e -> {
            Sample sample = Sample.of(e.getKey(), e.getValue());
            Playhead head = new Playhead();
            head.start(sample, 0.1, 5);
            float[] loop = new float[Dsp.RATE * 8], block = new float[Dsp.BLOCK], live = Performer.perform(e.getValue(), 8, 1, 1, 9);
            double most = 0;
            for (int i = 0; i < loop.length; i += Dsp.BLOCK) { head.read(block, Dsp.BLOCK, 1, 1); System.arraycopy(block, 0, loop, i, Dsp.BLOCK); }
            for (int i = 0; i < live.length; i++) live[i] *= sample.model;
            double off = Dsp.powerDb(power(live)) - Dsp.powerDb(power(loop)), step = 0, usual = 0;
            for (int i = 1; i < loop.length; i++) { step = Math.max(step, Math.abs(loop[i] - loop[i - 1])); usual = Math.max(usual, Math.abs(live[i] - live[i - 1])); }
            for (short v : sample.data) most = Math.max(most, Math.abs(v / 32768.));
            synchronized (wrong) {
                // A tone of one machine is up to 1.5 dB off that of its twin, and of what strikes now and then eight seconds are not many blows.
                if (Math.abs(off) > (e.getValue().grains().length > 0 ? 3 : 2)) wrong.add(e.getKey() + " changes by " + off + " dB");
                if (step > 1.6 * usual) wrong.add(e.getKey() + " clicks: " + step + " against " + usual);
                if (most > 0.999 || sample.info.jumps().length < 8) wrong.add(e.getKey() + " peak " + most + ", " + sample.info.jumps().length + " places to go on");
            }
        });
        assertEquals(List.of(), wrong);
    }

    @Test
    void twoMachinesOfOneKindAreNotOneMachineTwice() throws IOException {
        for (String name : new String[] {"machine.steam.rotor", "wingman.drive", "machine.pump.motor", "suit.arc"}) {
            Score score = scores().get(name);
            float[] a = Performer.perform(score, 4, 1, 1, 1), again = Performer.perform(score, 4, 1, 1, 1), b = Performer.perform(score, 4, 1, 1, 2);
            assertArrayEquals(a, again, name + ": one machine is always the same");
            double ab = 0;
            for (int i = 0; i < a.length; i++) ab += a[i] * b[i];
            assertTrue(Math.abs(ab / a.length) < 0.9 * Math.sqrt(power(a) * power(b)), name + " plays in step with its twin");
        }
    }

    @Test
    void theShaftTurnsAndTheGridHums() {
        Score score = of("{\"tones\":[[200,0,1],[100,0,0]]}");
        float[] half = Performer.perform(score, 1, 0.5, 1, 3);
        assertTrue(at(half, 100) > 1e-2 && at(half, 200) < 1e-4 * at(half, 100), "at half the speed its tone lies on that of the grid");
        float[] slow = Performer.perform(score, 1, 0.75, 1, 3);
        assertTrue(at(slow, 150) > 1e-2 && at(slow, 100) > 1e-2 && at(slow, 200) < 1e-4, "150 " + at(slow, 150) + ", 100 " + at(slow, 100));
    }

    @Test
    void workIsHeard() {
        Score tone = of("{\"tones\":[[100,0,1,0,0],[300,-6,1,0,8]]}");
        double idle = at(Performer.perform(tone, 1, 1, 0, 3), 300), full = at(Performer.perform(tone, 1, 1, 1, 3), 300);
        assertEquals(8, Dsp.powerDb(full) - Dsp.powerDb(idle), 0.3);
        // Drops one can count fall out of a pipe that hardly flows; with much water nobody hears one of them.
        Score drops = of("{\"bands\":[[300,2,0,0,0,10]],\"grains\":[{\"rate\":6,\"level\":-6,\"click\":0.8,\"load\":-10,\"modes\":[[900,30,0]]}]}");
        double few = peaked(Performer.perform(drops, 10, 1, 0.25, 3)), many = peaked(Performer.perform(drops, 10, 1, 1.2, 3));
        assertTrue(few > 1.5 * many, few + " against " + many);
    }

    /** Fourth moment over the square of the second: 3 for noise, more for blows. */
    private static double peaked(float[] x) {
        double two = 0, four = 0;
        for (float v : x) { two += v * v; four += v * v * v * v; }
        return four * x.length / (two * two);
    }

    @Test
    void aStrokeStaysAStrokeAtAnySpeed() {
        Score press = of("{\"bands\":[[400,2,0,0,0,0,0]],\"cycle\":{\"hz\":2,\"even\":1,\"curves\":[[1,0.05,0.05,0.05,0.05,0.05,0.05,0.05]]}}");
        for (double turn : new double[] {0.5, 1}) {
            float[] x = Performer.perform(press, 8, turn, 1, 3);
            int strokes = 0;
            double before = 0, level = power(x);
            for (int i = 0; i + 2400 <= x.length; i += 2400) {
                double now = power(java.util.Arrays.copyOfRange(x, i, i + 2400));
                if (now > 2 * level && before <= 2 * level) strokes++;
                before = now;
            }
            assertEquals(16 * turn, strokes, 1);
        }
    }

    /** The thread that mixes may not wait for the collector: performing takes nothing from the heap. */
    @Test
    void itAllocatesNothing() throws IOException {
        var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        float[] x = new float[Dsp.BLOCK];
        for (var e : scores().entrySet()) {
            Synth synth = new Synth();
            synth.start(e.getValue(), 0, 4);
            for (int i = 0; i < 50; i++) synth.read(x, 1, 1, 1);
            long before = threads.getThreadAllocatedBytes(Thread.currentThread().threadId());
            for (int i = 0; i < 200; i++) synth.read(x, 0.9, 1.1, 1.02);
            long used = threads.getThreadAllocatedBytes(Thread.currentThread().threadId()) - before;
            assertTrue(used < 4096, e.getKey() + " took " + used + " bytes for 200 blocks");
        }
    }

    /** On a slow computer the performances become loops, one after the other, and come back when there is time again. */
    @Test
    void aSlowComputerHearsLoops() {
        // Only noise: the hums of twenty machines meet by chance, now louder, now softer.
        Score score = of("{\"bands\":[[300,1,0],[700,2,-3]]}");
        Sample sample = Sample.of("plain", score);
        Mixer mixer = new Mixer();
        mixer.adaptive = false;
        float[][] out = new float[Speakers.COUNT][Dsp.BLOCK];
        double[] level = new double[3];
        int[] live = new int[3];
        for (int i = 0; i < 9000; i++) {
            if (i % 5 == 0) {
                Frame frame = mixer.frame();
                for (int v = 0; v < 20; v++) {
                    Frame.Slot slot = frame.add(v + 1, sample);
                    slot.live = true;
                    slot.phase = v * 0.6180339887;
                    Speakers.add(slot.power, 1, 0, 0, 0, 0.002f, 0.002f, 0.002f);
                }
                mixer.submit(frame);
            }
            mixer.render(out);
            // Told, not measured: the test must not depend on the machine it runs on.
            mixer.measure(i < 1000 ? 0.05 : i < 5000 ? 0.9 : 0.02);
            int part = i < 1000 ? 0 : i < 5000 ? 1 : 2;
            if (i % 1000 > 500) { level[part] += power(out[Speakers.COUNT - 1]) + power(out[0]) + power(out[1]) + power(out[2]); live[part] = mixer.performing(); }
        }
        assertEquals(20, live[0]);
        assertEquals(0, live[1]);
        assertEquals(20, live[2]);
        level[1] /= 4;
        level[2] /= 4;
        assertEquals(0, Dsp.powerDb(level[1] / level[0]), 1.5);
        assertEquals(0, Dsp.powerDb(level[2] / level[0]), 1.5);
    }

    /** Without the dynamic acoustics the game plays the loop as it is: as loud as the recordings of the mod are. */
    @Test
    void theGameGetsTheLevelOfARecording() {
        for (String json : new String[] {"{\"tones\":[[100,0,1],[200,-6,1]],\"bands\":[[700,1,-9]]}", "{\"bands\":[[400,1,0],[2500,1,-8]],\"cycle\":{\"hz\":2,\"even\":1,\"curves\":[[1,0.2,0.1,0.1,0.1,0.1,0.1,0.2]]}}"}) {
            Sample sample = Sample.of("test", of(json));
            var pcm = java.nio.ShortBuffer.allocate(sample.length);
            sample.copy(pcm);
            assertEquals(0, pcm.remaining());
            float[] signal = new float[sample.length];
            for (int i = 0; i < signal.length; i++) signal[i] = pcm.get(i) / 32767f;
            assertEquals(-26, SampleAnalysis.of(signal, sample.rate, true).loudness(), 0.3);
        }
    }

    /** A moment of trouble, a chunk that loads for example, leaves nothing behind, though the mixer is never idle. */
    @Test
    void performancesComeBack() {
        Mixer mixer = new Mixer();
        int most = mixer.allowed(), fewest = most;
        for (int i = 0; i < 12000; i++) {
            mixer.measure(i > 2000 && i < 2400 ? 1.5 : 0.10 + 0.003 * mixer.allowed());
            if (i > 2000) fewest = Math.min(fewest, mixer.allowed());
        }
        assertTrue(fewest < most, "nothing happened");
        assertEquals(most, mixer.allowed());
        // On a slow processor it finds its place and stays there.
        int changes = 0, before = -1;
        for (int i = 0; i < 20000; i++) {
            mixer.measure(0.08 + 0.012 * mixer.allowed());
            if (i > 10000 && before >= 0 && mixer.allowed() != before) changes++;
            before = mixer.allowed();
        }
        assertEquals(0, changes);
        assertTrue(before > 4 && before < most, before + " performances");
    }

    @Test
    void aMistakeInTheDataIsFound() {
        assertThrows(RuntimeException.class, () -> of("{\"tones\":[[\"loud\"]]}"));
        assertThrows(RuntimeException.class, () -> of("{\"cycle\":{\"hz\":1,\"curves\":[[]]}}"));
        // What is only too much is brought back to what can be played.
        Score wild = of("{\"tones\":[[1e9,0,1]],\"bands\":[[0.001,1e9,0]],\"top\":[1,99],\"grains\":[{\"rate\":1e9,\"modes\":[[1e9,1e9,0]]}]}");
        float[] x = Performer.perform(wild, 2, 1, 1, 1);
        for (float v : x) assertTrue(Math.abs(v) < 1000);
        float[] nothing = Performer.perform(of("{}"), 0.1, 1, 1, 1);
        assertEquals(0, power(nothing));
    }
}
