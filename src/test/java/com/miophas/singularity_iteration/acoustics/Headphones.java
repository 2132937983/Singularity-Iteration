// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.SOFTHRTF;
import org.lwjgl.openal.SOFTLoopback;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * What a player with headphones hears: the same OpenAL library as in the game renders the loudspeakers into memory, with
 * its model of the human head ("directional audio" in the options of the game) and without any sound device.
 */
final class Headphones implements AutoCloseable {
    private static final int BUFFERS = 8;
    private final long device, context;
    private final int[] sources = new int[Speakers.COUNT];
    private final ShortBuffer pcm = MemoryUtil.memAllocShort(Dsp.BLOCK), stereo = MemoryUtil.memAllocShort(Dsp.BLOCK * 2);
    private short[] out = new short[1 << 20];
    private int length;

    Headphones(boolean head) {
        device = SOFTLoopback.alcLoopbackOpenDeviceSOFT((ByteBuffer) null);
        if (device == 0) throw new IllegalStateException("no loopback device");
        var alc = ALC.createCapabilities(device);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer wanted = stack.ints(SOFTLoopback.ALC_FORMAT_CHANNELS_SOFT, SOFTLoopback.ALC_STEREO_SOFT, SOFTLoopback.ALC_FORMAT_TYPE_SOFT, SOFTLoopback.ALC_SHORT_SOFT,
                ALC10.ALC_FREQUENCY, Dsp.RATE, SOFTHRTF.ALC_HRTF_SOFT, head ? ALC10.ALC_TRUE : ALC10.ALC_FALSE, 0);
            context = ALC10.alcCreateContext(device, wanted);
        }
        ALC10.alcMakeContextCurrent(context);
        AL.createCapabilities(alc);
        AL10.alGenSources(sources);
        for (int s = 0; s < sources.length; s++) {
            float[] to = Speakers.direction(s);
            AL10.alSource3f(sources[s], AL10.AL_POSITION, to[0] * 64, to[1] * 64, to[2] * 64);
            if (s == Speakers.HEAD) AL10.alSourcei(sources[s], AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSourcef(sources[s], AL10.AL_ROLLOFF_FACTOR, 0);
            for (int b = 0; b < BUFFERS; b++) queue(sources[s], AL10.alGenBuffers(), null);
        }
        AL10.alSourcePlayv(sources);
    }

    private void queue(int source, int buffer, float[] wave) {
        pcm.clear();
        for (int i = 0; i < Dsp.BLOCK; i++) pcm.put((short) (wave == null ? 0 : Math.clamp(Math.round(wave[i] * 32767f), -32768, 32767)));
        AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, pcm.flip(), Dsp.RATE);
        AL10.alSourceQueueBuffers(source, buffer);
    }

    /** One block of every loudspeaker while the listener looks in the direction {@code yaw} (0 is east, a quarter turn is south). */
    void hear(float[][] block, double yaw) {
        AL10.alListenerfv(AL10.AL_ORIENTATION, new float[] {(float) Math.cos(yaw), 0, (float) Math.sin(yaw), 0, 1, 0});
        for (int s = 0; s < sources.length; s++)
            for (int done = AL10.alGetSourcei(sources[s], AL11.AL_BUFFERS_PROCESSED); done > 0; done--) {
                int buffer = AL10.alSourceUnqueueBuffers(sources[s]);
                queue(sources[s], buffer, block[s]);
            }
        SOFTLoopback.alcRenderSamplesSOFT(device, stereo, Dsp.BLOCK);
        if (length + Dsp.BLOCK * 2 > out.length) out = java.util.Arrays.copyOf(out, out.length * 2);
        stereo.get(0, out, length, Dsp.BLOCK * 2);
        length += Dsp.BLOCK * 2;
    }

    /** What was heard since the last call: left, right, left, right. */
    short[] take() {
        short[] taken = java.util.Arrays.copyOf(out, length);
        length = 0;
        return taken;
    }

    void hear(List<float[][]> blocks, double yaw) { for (float[][] block : blocks) hear(block, yaw); }

    /** Writes what was heard, made {@code gain} times as loud. */
    void save(Path wav, double gain) throws IOException {
        ByteBuffer file = ByteBuffer.allocate(44 + length * 2).order(ByteOrder.LITTLE_ENDIAN);
        file.put("RIFF".getBytes()).putInt(36 + length * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 2)
            .putInt(Dsp.RATE).putInt(Dsp.RATE * 4).putShort((short) 4).putShort((short) 16).put("data".getBytes()).putInt(length * 2);
        for (int i = 0; i < length; i++) file.putShort((short) Math.clamp(Math.round(out[i] * gain), -32768, 32767));
        Files.createDirectories(wav.toAbsolutePath().getParent());
        Files.write(wav, file.array());
    }

    /** Loudness (dB of the middle band power) of each second. */
    double[] seconds() {
        double[] levels = new double[length / (2 * Dsp.RATE)];
        for (int t = 0; t < levels.length; t++) {
            double sum = 0;
            for (int i = 0; i < 2 * Dsp.RATE; i++) { double v = out[t * 2 * Dsp.RATE + i] / 32768.; sum += v * v; }
            levels[t] = Dsp.powerDb(sum / (2 * Dsp.RATE));
        }
        return levels;
    }

    @Override
    public void close() {
        ALC10.alcMakeContextCurrent(0);
        ALC10.alcDestroyContext(context);
        ALC10.alcCloseDevice(device);
        MemoryUtil.memFree(pcm);
        MemoryUtil.memFree(stereo);
    }
}
