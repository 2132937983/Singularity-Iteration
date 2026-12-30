// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Speakers;
import java.nio.ShortBuffer;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.lwjgl.system.MemoryUtil;

/**
 * The thread that plays the {@link Mixer} through the sound device of the game: ten OpenAL sources stand around the listener,
 * fixed to the world, and OpenAL turns them with the head. Headphones with the "directional audio" option, stereo and surround
 * loudspeakers all come out of this without a word about them here.
 *
 * <p>The context belongs to the game. {@link #close} ends the thread and waits for it; the mixin at the sound library calls it
 * before the context goes.
 */
final class Output {
    /** Blocks in one buffer and buffers ahead: 5 x 20 ms. A garbage collection fits in. */
    private static final int BLOCKS = 2, AHEAD = 5, FRAMES = BLOCKS * Dsp.BLOCK;
    private static final float DISTANCE = 64;

    private final Mixer mixer;
    private final Supplier<Vec3> listener;
    private final Thread thread;
    private volatile boolean ended, paused;
    volatile int underruns;
    /** Milliseconds of work per second of sound. */
    volatile double work;

    Output(Mixer mixer, Supplier<Vec3> listener) {
        this.mixer = mixer;
        this.listener = listener;
        thread = new Thread(this::run, "SI acoustics output");
        thread.setDaemon(true);
        thread.setPriority(Thread.MAX_PRIORITY - 1);
        thread.start();
    }

    void pause(boolean pause) { paused = pause; }

    void close() {
        ended = true;
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        int[] sources = new int[Speakers.COUNT], buffers = new int[Speakers.COUNT * AHEAD];
        ShortBuffer pcm = MemoryUtil.memAllocShort(FRAMES);
        try {
            AL10.alGetError();
            AL10.alGenSources(sources);
            AL10.alGenBuffers(buffers);
            if (AL10.alGetError() != AL10.AL_NO_ERROR) throw new IllegalStateException("no free sound sources");
            for (int source : sources) {
                AL10.alSourcei(source, AL10.AL_DISTANCE_MODEL, AL10.AL_NONE);
                AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0);
                AL10.alSourcef(source, AL10.AL_GAIN, 1);
                AL10.alSourcei(source, AL10.AL_LOOPING, AL10.AL_FALSE);
            }
            AL10.alGetError();   // The distance model of a source is an extension.
            place(sources);
            play(sources, buffers, pcm);
        } catch (RuntimeException | UnsatisfiedLinkError failed) {
            Acoustics.failed("output", failed);
        } finally {
            AL10.alSourceStopv(sources);
            for (int source : sources) if (source != 0) AL10.alSourcei(source, AL10.AL_BUFFER, 0);
            AL10.alDeleteSources(sources);
            AL10.alDeleteBuffers(buffers);
            AL10.alGetError();
            MemoryUtil.memFree(pcm);
        }
    }

    private void play(int[] sources, int[] buffers, ShortBuffer pcm) {
        float[][][] piece = new float[BLOCKS][Speakers.COUNT][Dsp.BLOCK];
        for (int b = 0; b < AHEAD; b++)
            for (int s = 0; s < sources.length; s++) {
                MemoryUtil.memSet(pcm, 0);
                AL10.alBufferData(buffers[s * AHEAD + b], AL10.AL_FORMAT_MONO16, pcm, Dsp.RATE);
                AL10.alSourceQueueBuffers(sources[s], buffers[s * AHEAD + b]);
            }
        AL10.alSourcePlayv(sources);
        boolean still = false;
        long busy = 0, made = 0;
        while (!ended) {
            if (paused != still) {
                still = paused;
                if (still) AL10.alSourcePausev(sources); else AL10.alSourcePlayv(sources);
            }
            if (still) { sleep(20); continue; }
            place(sources);
            int done = AHEAD;
            for (int source : sources) done = Math.min(done, AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED));
            for (int d = 0; d < done; d++) {
                long from = System.nanoTime();
                for (float[][] block : piece) mixer.render(block);
                busy += System.nanoTime() - from;
                made += FRAMES;
                for (int s = 0; s < sources.length; s++) {
                    pcm.clear();
                    for (float[][] block : piece)
                        for (float v : block[s]) pcm.put((short) Math.clamp(Math.round(v * 32767f), -32768, 32767));
                    pcm.flip();
                    int buffer = AL10.alSourceUnqueueBuffers(sources[s]);
                    AL10.alBufferData(buffer, AL10.AL_FORMAT_MONO16, pcm, Dsp.RATE);
                    AL10.alSourceQueueBuffers(sources[s], buffer);
                }
            }
            if (made > Dsp.RATE) { work = busy / 1e6 * Dsp.RATE / made; busy = made = 0; }
            // A source that ran dry has stopped; all start again together or they would drift apart.
            boolean dry = false;
            for (int source : sources) dry |= AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) == AL10.AL_STOPPED;
            if (dry) {
                underruns++;
                AL10.alSourcePlayv(sources);
            }
            sleep(5);
        }
    }

    private void place(int[] sources) {
        Vec3 at = listener.get();
        for (int s = 0; s < sources.length; s++) {
            float[] to = Speakers.direction(s);
            AL11.alSource3f(sources[s], AL10.AL_POSITION, (float) at.x + to[0] * DISTANCE, (float) at.y + to[1] * DISTANCE, (float) at.z + to[2] * DISTANCE);
        }
    }

    private static void sleep(int millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
