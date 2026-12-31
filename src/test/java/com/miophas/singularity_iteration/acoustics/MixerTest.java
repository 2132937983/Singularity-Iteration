// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 0.1.11.448: the mixer never clicks, never clips and stops when nothing is left to hear. */
class MixerTest {
    private static Sample tone(double hz, double gain, boolean loop) {
        float[] wave = new float[96_000];
        for (int i = 0; i < wave.length; i++) wave[i] = (float) (gain * Math.sin(2 * Math.PI * hz * i / 48_000));
        return new Sample("tone" + hz + gain, wave, 48_000, loop);
    }

    private static void voice(Mixer mixer, Sample sample, long id, float power) {
        var frame = mixer.frame();
        if (sample != null) {
            var slot = frame.add(id, sample);
            Speakers.add(slot.power, 1, 0, 0, 0, power, power, power);
        }
        mixer.submit(frame);
    }

    private static List<float[][]> render(Mixer mixer, double seconds) {
        List<float[][]> out = new ArrayList<>();
        for (int i = 0; i < seconds * 100; i++) {
            float[][] block = new float[Speakers.COUNT][Dsp.BLOCK];
            mixer.render(block);
            out.add(block);
        }
        return out;
    }

    /** Largest step between two samples of any loudspeaker. */
    private static double step(List<float[][]> blocks) {
        double most = 0;
        float[] last = new float[Speakers.COUNT];
        for (float[][] block : blocks)
            for (int s = 0; s < Speakers.COUNT; s++)
                for (float v : block[s]) { most = Math.max(most, Math.abs(v - last[s])); last[s] = v; }
        return most;
    }

    @Test
    void aQuietAndALoudRecordingComeOutAlike() {
        double quiet = 0, loud = 0;
        for (int i = 0; i < 2; i++) {
            Mixer mixer = new Mixer();
            voice(mixer, tone(440, i == 0 ? 0.03 : 0.5, true), 1, 0.3f);
            render(mixer, 0.5);
            double got = Studio.measure(render(mixer, 0.5))[1];
            if (i == 0) quiet = got; else loud = got;
        }
        assertEquals(loud, quiet, 1);
    }

    @Test
    void voicesStartAndEndWithoutAClick() {
        Mixer mixer = new Mixer();
        Sample hum = tone(100, 0.3, true);
        voice(mixer, null, 0, 0);
        List<float[][]> all = new ArrayList<>(render(mixer, 0.1));
        voice(mixer, hum, 1, 0.5f);
        all.addAll(render(mixer, 0.6));
        voice(mixer, hum, 1, 0.01f);   // a door closes
        all.addAll(render(mixer, 0.4));
        voice(mixer, null, 0, 0);
        all.addAll(render(mixer, 1));
        double peak = Studio.measure(all)[3];
        // A 100 Hz wave of this height moves by a 76th of its peak from sample to sample; a click would be a jump of the wave itself.
        assertTrue(step(all) < 0.05 * Math.pow(10, peak / 20), "step " + step(all) + " at a peak of " + peak + " dB");
    }

    @Test
    void theEndIsSilence() {
        Mixer mixer = new Mixer();
        voice(mixer, tone(300, 0.3, true), 1, 0.5f);
        render(mixer, 0.5);
        voice(mixer, null, 0, 0);
        render(mixer, 4);
        assertEquals(0, mixer.playing());
        assertTrue(Studio.measure(render(mixer, 0.2))[1] < -90);
    }

    @Test
    void nothingClipsHoweverLoud() {
        Mixer mixer = new Mixer();
        var frame = mixer.frame();
        for (int i = 0; i < 70; i++) {
            var slot = frame.add(i + 1, tone(150 + 37 * i, 0.4, true));
            Speakers.add(slot.power, Math.cos(i), 0, Math.sin(i), 0.2, 4, 4, 4);
            slot.power[com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame.HERE + 1] = 4;
        }
        mixer.submit(frame);
        for (float[][] block : render(mixer, 2))
            for (int i = 0; i < Dsp.BLOCK; i++) {
                float sum = 0;
                for (float[] speaker : block) {
                    assertTrue(Float.isFinite(speaker[i]));
                    sum += speaker[i];
                }
                assertTrue(Math.abs(sum) <= 1, "sum " + sum);
            }
    }

    @Test
    void reverberationDiesInItsTime() {
        for (float seconds : new float[] {0.4f, 2f}) {
            Mixer mixer = new Mixer();
            float[] burst = new float[2400];
            java.util.Random random = new java.util.Random(5);
            for (int i = 0; i < burst.length; i++) burst[i] = (float) random.nextGaussian() * 0.2f;
            var frame = mixer.frame();
            java.util.Arrays.fill(frame.here.decay, seconds);
            frame.here.size = 6;
            frame.cut = true;
            var slot = frame.add(1, new Sample("burst", burst, 48_000, false));
            slot.in = 0.001f;
            for (int b = 0; b < 3; b++) slot.power[com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame.HERE + b] = 1;
            mixer.submit(frame);
            render(mixer, 0.12);
            double early = Studio.measure(render(mixer, 0.1))[1];
            render(mixer, seconds * 0.4 - 0.1);
            double late = Studio.measure(render(mixer, 0.1))[1];
            assertEquals(24, early - late, 6, "a room of " + seconds + " s lost " + (early - late) + " dB in 40 % of it");
        }
    }
}
