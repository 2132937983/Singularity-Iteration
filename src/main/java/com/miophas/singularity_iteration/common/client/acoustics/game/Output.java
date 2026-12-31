// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Dsp;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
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
 * fixed to the world, an eleventh in his helmet, and OpenAL turns them with the head. Headphones with the "directional audio"
 * option, stereo and surround loudspeakers all come out of this without a word about them here.
 *
 * <p>0.1.11.451: the dry part of a single sound does not wait in these buffers. It gets a source of its own ({@link Singles}), at once
 * and in its exact direction. The buffers start short and grow when the machine cannot keep up.
 *
 * <p>The context belongs to the game. {@link #close} ends the thread and waits for it; the mixin at the sound library calls it
 * before the context goes.
 */
final class Output {
    /** Blocks of 10 ms ahead: at the start, and after pauses that were longer than that. A garbage collection has to fit in. */
    private static final int SHORT = 5, LONG = 14;
    private static final float DISTANCE = 64;

    private final Mixer mixer;
    private final Supplier<Vec3> listener;
    private final Thread thread;
    private final Singles singles = new Singles();
    private volatile boolean ended, paused;
    volatile int underruns, ahead = SHORT;
    /** Milliseconds of work per second of sound. */
    volatile double work;

    Output(Mixer mixer, Supplier<Vec3> listener) {
        this.mixer = mixer;
        this.listener = listener;
        mixer.direct = singles;
        thread = new Thread(this::run, "SI acoustics output");
        thread.setDaemon(true);
        thread.setPriority(Thread.MAX_PRIORITY - 1);
        thread.start();
    }

    void pause(boolean pause) { paused = pause; }
    /** Plays the dry part of a sound without waiting for the next frame. */
    void now(Frame.Slot slot) { singles.soon.add(slot); }

    void close() {
        ended = true;
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        int[] sources = new int[Speakers.COUNT], buffers = new int[Speakers.COUNT * LONG];
        ShortBuffer pcm = MemoryUtil.memAllocShort(Dsp.BLOCK);
        try {
            AL10.alGetError();
            AL10.alGenSources(sources);
            AL10.alGenBuffers(buffers);
            if (AL10.alGetError() != AL10.AL_NO_ERROR) throw new IllegalStateException("no free sound sources");
            for (int source : sources) plain(source);
            AL10.alSourcei(sources[Speakers.HEAD], AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(sources[Speakers.HEAD], AL10.AL_POSITION, 0, 0, 0);
            singles.open();
            AL10.alGetError();   // The distance model of a source is an extension.
            place(sources);
            play(sources, buffers, pcm);
        } catch (RuntimeException | UnsatisfiedLinkError failed) {
            Acoustics.failed("output", failed);
        } finally {
            mixer.direct = null;
            singles.close();
            AL10.alSourceStopv(sources);
            for (int source : sources) if (source != 0) AL10.alSourcei(source, AL10.AL_BUFFER, 0);
            AL10.alDeleteSources(sources);
            AL10.alDeleteBuffers(buffers);
            AL10.alGetError();
            MemoryUtil.memFree(pcm);
        }
    }

    private static void plain(int source) {
        AL10.alSourcei(source, AL10.AL_DISTANCE_MODEL, AL10.AL_NONE);
        AL10.alSourcef(source, AL10.AL_ROLLOFF_FACTOR, 0);
        AL10.alSourcef(source, AL10.AL_GAIN, 1);
        AL10.alSourcei(source, AL10.AL_LOOPING, AL10.AL_FALSE);
    }

    private void play(int[] sources, int[] buffers, ShortBuffer pcm) {
        float[][] block = new float[Speakers.COUNT][Dsp.BLOCK];
        // Free buffers, one row for each source; all rows move together.
        java.util.ArrayDeque<Integer> free = new java.util.ArrayDeque<>();
        for (int b = 0; b < LONG; b++) free.add(b);
        int[] queued = new int[LONG];
        int first = 0, waiting = 0;
        boolean still = false;
        long busy = 0, made = 0;
        while (!ended) {
            if (paused != still) {
                still = paused;
                if (still) AL10.alSourcePausev(sources); else if (waiting > 0) AL10.alSourcePlayv(sources);
                singles.pause(still);
            }
            if (still) { sleep(20); continue; }
            place(sources);
            singles.soon();
            int done = waiting;
            for (int source : sources) done = Math.min(done, AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED));
            boolean dry = made > 0 && done == waiting;
            for (int d = 0; d < done; d++) {
                for (int source : sources) AL10.alSourceUnqueueBuffers(source);
                free.add(queued[first]);
                first = (first + 1) % LONG;
                waiting--;
            }
            while (waiting < ahead) {
                long from = System.nanoTime();
                mixer.render(block);
                busy += System.nanoTime() - from;
                made += Dsp.BLOCK;
                int row = free.poll();
                for (int s = 0; s < sources.length; s++) {
                    pcm.clear();
                    for (float v : block[s]) pcm.put((short) Math.clamp(Math.round(v * 32767f), -32768, 32767));
                    pcm.flip();
                    AL10.alBufferData(buffers[s * LONG + row], AL10.AL_FORMAT_MONO16, pcm, Dsp.RATE);
                    AL10.alSourceQueueBuffers(sources[s], buffers[s * LONG + row]);
                }
                queued[(first + waiting++) % LONG] = row;
            }
            if (made > Dsp.RATE) { work = busy / 1e6 * Dsp.RATE / made; busy = 0; made = 1; }
            // A source that ran dry has stopped; all start again together or they would drift apart.
            for (int source : sources) dry |= AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING;
            if (dry) {
                if (made > 1 || work > 0) { underruns++; ahead = Math.min(LONG, ahead + 2); }
                AL10.alSourcePlayv(sources);
            }
            sleep(4);
        }
    }

    private void place(int[] sources) {
        Vec3 at = listener.get();
        for (int s = 0; s < Speakers.WORLD; s++) {
            float[] to = Speakers.direction(s);
            AL11.alSource3f(sources[s], AL10.AL_POSITION, (float) at.x + to[0] * DISTANCE, (float) at.y + to[1] * DISTANCE, (float) at.z + to[2] * DISTANCE);
        }
        singles.place(at);
    }

    /** Sources for the dry part of single sounds. All of it belongs to the output thread, only {@link #soon} does not. */
    private static final class Singles implements Mixer.Direct {
        private static final int POOL = 24;
        /** Milliseconds a sound may be here before the first frame that knows it. */
        private static final long GRACE = 400;

        private static final class One {
            int source, buffer;
            long id, since;
            boolean used, seen, known, head, leaves;
            /** Source gain and dry power with which the recording was coloured. */
            float gain, power;
            float dx, dy, dz;
        }

        private final java.util.concurrent.ConcurrentLinkedQueue<Frame.Slot> soon = new java.util.concurrent.ConcurrentLinkedQueue<>();
        private final java.util.List<One> pool = new java.util.ArrayList<>();
        private ShortBuffer pcm = MemoryUtil.memAllocShort(Dsp.RATE);

        void open() {
            for (int i = 0; i < POOL; i++) {
                One one = new One();
                one.source = AL10.alGenSources();
                if (AL10.alGetError() != AL10.AL_NO_ERROR) return;   // Fewer will do: the mixer plays the rest itself.
                one.buffer = AL10.alGenBuffers();
                plain(one.source);
                pool.add(one);
            }
        }

        void close() {
            for (One one : pool) {
                AL10.alSourceStop(one.source);
                AL10.alSourcei(one.source, AL10.AL_BUFFER, 0);
                AL10.alDeleteSources(one.source);
                AL10.alDeleteBuffers(one.buffer);
            }
            pool.clear();
            MemoryUtil.memFree(pcm);
        }

        void pause(boolean pause) {
            for (One one : pool)
                if (one.used) {
                    if (pause) AL10.alSourcePause(one.source);
                    else if (AL10.alGetSourcei(one.source, AL10.AL_SOURCE_STATE) == AL10.AL_PAUSED) AL10.alSourcePlay(one.source);
                }
        }

        void soon() {
            for (Frame.Slot slot; (slot = soon.poll()) != null; ) take(slot, false);
            // One that has to make room fades in a few hundredths of a second: a cut would click.
            for (One one : pool)
                if (one.used && one.leaves) {
                    float gain = AL10.alGetSourcef(one.source, AL10.AL_GAIN) * 0.6f;
                    AL10.alSourcef(one.source, AL10.AL_GAIN, gain);
                    if (gain < 0.01f || AL10.alGetSourcei(one.source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                        AL10.alSourceStop(one.source);
                        one.used = false;
                    }
                }
        }

        void place(Vec3 at) {
            for (One one : pool)
                if (one.used && !one.head) AL10.alSource3f(one.source, AL10.AL_POSITION, (float) at.x + one.dx * DISTANCE, (float) at.y + one.dy * DISTANCE, (float) at.z + one.dz * DISTANCE);
        }

        @Override
        public boolean plays(Frame.Slot slot) { return take(slot, true); }

        private boolean take(Frame.Slot slot, boolean frame) {
            One free = null;
            for (One one : pool) {
                if (one.used && !one.leaves && one.id == slot.id) {
                    one.seen = one.known |= frame;
                    aim(one, slot);
                    return true;
                }
                if (!one.used && free == null) free = one;
            }
            if (free == null) return false;
            start(free, slot);
            free.seen = free.known = frame;
            return true;
        }

        private void start(One one, Frame.Slot slot) {
            int n = slot.sample.length;
            if (pcm.capacity() < n) { MemoryUtil.memFree(pcm); pcm = MemoryUtil.memAllocShort(n * 5 / 4); }
            pcm.clear();
            float low = slot.dry[0], mid = slot.dry[1], high = slot.dry[2];
            one.power = Math.max(1e-12f, low + mid + high);
            one.gain = slot.sample.bake(pcm, (float) Math.sqrt(low), (float) Math.sqrt(mid), (float) Math.sqrt(high));
            pcm.flip();
            one.id = slot.id;
            one.since = System.currentTimeMillis();
            one.used = true;
            one.leaves = false;
            one.head = slot.head;
            AL10.alSourceStop(one.source);
            AL10.alSourcei(one.source, AL10.AL_BUFFER, 0);
            AL10.alBufferData(one.buffer, AL10.AL_FORMAT_MONO16, pcm, slot.sample.rate);
            AL10.alSourcei(one.source, AL10.AL_BUFFER, one.buffer);
            AL10.alSourcei(one.source, AL10.AL_SOURCE_RELATIVE, one.head ? AL10.AL_TRUE : AL10.AL_FALSE);
            if (one.head) AL10.alSource3f(one.source, AL10.AL_POSITION, 0, 0, 0);
            aim(one, slot);
            AL10.alSourcePlay(one.source);
        }

        private void aim(One one, Frame.Slot slot) {
            one.dx = slot.dx; one.dy = slot.dy; one.dz = slot.dz;
            float power = slot.dry[0] + slot.dry[1] + slot.dry[2];
            AL10.alSourcef(one.source, AL10.AL_GAIN, Math.clamp(one.gain * (float) Math.sqrt(power / one.power), 0, 1));
            AL10.alSourcef(one.source, AL10.AL_PITCH, Math.clamp(slot.rate, 0.25f, 4));
        }

        @Override
        public void done() {
            long now = System.currentTimeMillis();
            for (One one : pool) {
                if (!one.used) continue;
                if (!one.seen && (one.known || now - one.since > GRACE)) one.leaves = true;
                one.seen = false;
            }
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
