// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 0.1.11.452: the synthesizer of the game for the acoustic lab. Each line of the input is {@code score.json out.f32 seconds turn load
 * seed}; it answers {@code ok}. No game is started.
 */
public final class Performer {
    public static void main(String[] args) throws IOException {
        var in = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = in.readLine()) != null; ) {
            String[] part = line.split(" ");
            Score score = Score.of(JsonParser.parseString(Files.readString(Path.of(part[0]))).getAsJsonObject());
            float[] out = perform(score, Double.parseDouble(part[2]), Double.parseDouble(part[3]), Double.parseDouble(part[4]), Long.parseLong(part[5]));
            ByteBuffer bytes = ByteBuffer.allocate(out.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            for (float v : out) bytes.putFloat(v);
            Files.write(Path.of(part[1]), bytes.array());
            System.out.println("ok");
        }
    }

    /** {@code seconds} of a score at one speed and one load, after it has found its way in. */
    public static float[] perform(Score score, double seconds, double turn, double work, long seed) {
        Synth synth = new Synth();
        synth.start(score, 0, seed);
        float[] block = new float[Dsp.BLOCK], out = new float[(int) (seconds * Dsp.RATE / Dsp.BLOCK) * Dsp.BLOCK];
        for (int i = 0; i < 60; i++) synth.read(block, turn, work, 1);
        for (int at = 0; at < out.length; at += Dsp.BLOCK) {
            synth.read(block, turn, work, 1);
            System.arraycopy(block, 0, out, at, Dsp.BLOCK);
        }
        return out;
    }
}
