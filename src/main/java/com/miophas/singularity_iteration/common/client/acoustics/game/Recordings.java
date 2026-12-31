// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.model.Plant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;

/**
 * The recordings behind the sound events, decoded and measured the first time a machine needs them, on a thread of their own.
 * They come through {@code sounds.json}, so a resource pack replaces them as always.
 */
final class Recordings implements Plant.Library {
    private static final Sample[] NONE = {};
    /** Bytes from which on recordings nobody has asked for in the last minute are dropped. A second of sound is 96 KB. */
    private static final long ENOUGH = 48L << 20;

    /** The files of one event, ready to play. */
    private static final class Ready {
        Sample[] samples;
        long used;
    }

    private final Set<String> loops;
    private final Map<String, Ready> events = new HashMap<>();
    private final Map<String, List<ResourceLocation>> files = new HashMap<>();
    /** By event and file: an event of a loop and one of a single sound may share a file. */
    private final Map<String, Sample> read = new ConcurrentHashMap<>();
    private final Set<String> asked = ConcurrentHashMap.newKeySet();
    private final ExecutorService reader = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "SI acoustics reader");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 2);
        return thread;
    });
    private final AtomicLong bytes = new AtomicLong();

    Recordings(Set<String> loops) { this.loops = loops; }

    void end() { reader.shutdownNow(); }

    @Override
    public Sample sample(String sound, long pick) {
        Ready ready = events.get(sound);
        if (ready == null) {
            Sample[] samples = gather(sound);
            if (samples == null) return null;
            events.put(sound, ready = new Ready());
            ready.samples = samples;
        }
        ready.used = System.nanoTime();
        return ready.samples.length == 0 ? null : ready.samples[(int) Math.floorMod(pick, (long) ready.samples.length)];
    }

    /** Lets go of what has not been heard for a while, when there is much of it. A voice that still fades keeps its own. */
    void trim() {
        if (bytes.get() < ENOUGH) return;
        long now = System.nanoTime();
        events.entrySet().removeIf(event -> {
            if (now - event.getValue().used < 60_000_000_000L) return false;
            for (Sample sample : event.getValue().samples)
                for (String kind : new String[] {"loop ", "once "})
                    if (read.remove(kind + sample.name, sample)) {
                        asked.remove(kind + sample.name);
                        bytes.addAndGet(-sample.bytes());
                    }
            return true;
        });
    }

    /** Null while a file is still being read. */
    private Sample[] gather(String sound) {
        List<ResourceLocation> wanted = files.computeIfAbsent(sound, Recordings::files);
        boolean loop = loops.contains(sound);
        List<Sample> out = new ArrayList<>();
        boolean waits = false;
        for (ResourceLocation file : wanted) {
            String key = (loop ? "loop " : "once ") + file;
            Sample sample = read.get(key);
            if (sample != null) out.add(sample);
            else if (asked.add(key)) {
                ResourceManager resources = Minecraft.getInstance().getResourceManager();
                reader.execute(() -> read(resources, file, key, loop));
                waits = true;
            } else if (!read.containsKey("broken " + key)) waits = true;
        }
        return waits ? null : out.toArray(NONE);
    }

    private static List<ResourceLocation> files(String sound) {
        SoundManager manager = Minecraft.getInstance().getSoundManager();
        ResourceLocation id = ResourceLocation.tryParse(sound);
        WeighedSoundEvents event = id == null ? null : manager.getSoundEvent(id);
        if (event == null) return List.of();
        // The list inside is private and may point to other events: asking often enough finds every file.
        Set<ResourceLocation> found = new LinkedHashSet<>();
        for (int i = 0; i < 64; i++) {
            Sound one = event.getSound(RandomSource.create(i * 7919L));
            if (one != SoundManager.EMPTY_SOUND && one != SoundManager.INTENTIONALLY_EMPTY_SOUND) found.add(one.getPath());
        }
        return List.copyOf(found);
    }

    private void read(ResourceManager resources, ResourceLocation file, String key, boolean loop) {
        try (var in = resources.open(file); var stream = new JOrbisAudioStream(in)) {
            var data = stream.readAll().order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            short[] pcm = new short[data.remaining()];
            data.get(pcm);
            Sample sample = new Sample(file.toString(), Sample.mono(pcm, stream.getFormat().getChannels()), (int) stream.getFormat().getSampleRate(), loop);
            bytes.addAndGet(sample.bytes());
            read.put(key, sample);
        } catch (Exception broken) {
            read.put("broken " + key, SILENCE);
            Acoustics.failed("recording " + file, broken);
        }
    }
    private static final Sample SILENCE = new Sample("silence", new float[4800], 48000, false);

    String describe() { return read.size() + " recordings, " + bytes.get() / (1 << 20) + " MB"; }
}
