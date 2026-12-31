// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.client.acoustics.dsp.Sample;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.client.acoustics.model.Plant;
import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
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
 *
 * <p>0.1.11.452: most loops are no recordings but scores ({@link Kinds#modelled}); {@code sounds.json} names {@link #MODELLED} for
 * them. A pack that brings the recording under its old name, or names another file, is heard instead.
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

    /** The file that stands in {@code sounds.json} for what is worked out: a moment of silence. */
    private static final ResourceLocation MODELLED = ResourceLocation.fromNamespaceAndPath("mio_icif", "sounds/modelled.ogg");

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
            for (Sample sample : event.getValue().samples)   // a score is kept under the name of its event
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
        // A pack that adds its own file wants to hear that one.
        if (wanted.contains(MODELLED)) {
            if (wanted.size() == 1) return modelled(sound);
            files.put(sound, wanted = wanted.stream().filter(file -> !file.equals(MODELLED)).toList());
        }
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

    private Sample[] modelled(String sound) {
        String key = "loop " + sound;
        Sample sample = read.get(key);
        if (sample != null) return new Sample[] {sample};
        if (read.containsKey("broken " + key)) return NONE;
        if (asked.add(key)) {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            Kinds.Modelled what = Acoustics.kinds().modelled(sound);
            reader.execute(() -> {
                try {
                    Sample made = make(resources, sound, what);
                    bytes.addAndGet(made.bytes());
                    read.put(key, made);
                } catch (Exception broken) {
                    read.put("broken " + key, SILENCE);
                    Acoustics.failed("score " + sound, broken);
                }
            });
        }
        return null;
    }

    /** The recording a pack brings, otherwise a piece of the performance. */
    private static Sample make(ResourceManager resources, String sound, Kinds.Modelled what) throws java.io.IOException {
        if (what == null) throw new java.io.FileNotFoundException("nothing says how " + sound + " is worked out");
        ResourceLocation file = what.recording() == null ? null : ResourceLocation.parse(what.recording()).withPath(path -> "sounds/" + path + ".ogg");
        return file != null && resources.getResource(file).isPresent() ? decode(resources, file, sound, true) : Sample.of(sound, what.score());
    }

    /**
     * For the sound engine of the game: a loop that is worked out as a buffer like any other, null when {@code file} is an ordinary
     * one. It lies with the buffers of the game, so it is made once, repeats or ends as the game says and goes when the game reloads.
     */
    static CompletableFuture<SoundBuffer> buffer(Map<ResourceLocation, CompletableFuture<SoundBuffer>> buffers, ResourceLocation sound, ResourceLocation file) {
        Kinds.Modelled what = file.equals(MODELLED) ? Acoustics.kinds().modelled(sound.toString()) : null;
        if (what == null) return null;
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        return buffers.computeIfAbsent(ResourceLocation.fromNamespaceAndPath("mio_icif", "modelled/" + sound.getNamespace() + "/" + sound.getPath()), key -> CompletableFuture.supplyAsync(() -> {
            Sample made = SILENCE;
            try {
                made = make(resources, sound.toString(), what);
            } catch (Exception broken) {   // a channel that never gets its buffer would be lost
                Acoustics.failed("score " + sound, broken);
            }
            var pcm = org.lwjgl.BufferUtils.createByteBuffer(made.length * 2);
            made.copy(pcm.asShortBuffer());
            return new SoundBuffer(pcm, new javax.sound.sampled.AudioFormat(made.rate, 16, 1, true, false));
        }, net.minecraft.Util.backgroundExecutor()));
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
        try {
            Sample sample = decode(resources, file, file.toString(), loop);
            bytes.addAndGet(sample.bytes());
            read.put(key, sample);
        } catch (Exception broken) {
            read.put("broken " + key, SILENCE);
            Acoustics.failed("recording " + file, broken);
        }
    }

    private static Sample decode(ResourceManager resources, ResourceLocation file, String name, boolean loop) throws java.io.IOException {
        try (var in = resources.open(file); var stream = new JOrbisAudioStream(in)) {
            var data = stream.readAll().order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            short[] pcm = new short[data.remaining()];
            data.get(pcm);
            return new Sample(name, Sample.mono(pcm, stream.getFormat().getChannels()), (int) stream.getFormat().getSampleRate(), loop);
        }
    }

    private static final Sample SILENCE = new Sample("silence", new float[4800], 48000, false);

    String describe() { return read.size() + " sounds read, " + bytes.get() / (1 << 20) + " MB"; }
}
