// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.acoustics;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kind;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.machine.processing.GrindingMaterial;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** 0.1.11.448: {@code machines.json} names only what exists, and every recording it names can be heard and read. */
class SoundDataTest {
    private static final Set<String> EVENTS = Set.of("start", "stop", "no_power", "blocked", "warm", "cool");

    private static JsonObject json(String path) throws IOException { return JsonParser.parseString(Files.readString(Studio.ASSETS.resolve(path))).getAsJsonObject(); }
    private static Kinds kinds() throws IOException { return new Kinds().add("mio_icif", json("acoustics/machines.json")); }
    private static Kinds everything() throws IOException { return kinds().add("mio_icif", json("acoustics/crafts.json")).add("mio_icif", json("acoustics/cues.json"))
        .add("mio_icif", json("acoustics/scores.json")).add("mio_icif", json("acoustics/composed.json")); }

    /** 0.1.11.451: nobody forgets to say how a sound belongs to the world: a part of a machine or a craft, a cue, or on purpose left to the game. */
    @Test
    void everySoundHasItsPlace() throws IOException {
        Kinds kinds = everything();
        Set<String> parts = kinds.sounds();
        List<String> lost = new ArrayList<>();
        for (String event : json("sounds.json").keySet()) if (!parts.contains("mio_icif:" + event) && !kinds.decided("mio_icif:" + event)) lost.add(event);
        assertEquals(List.of(), lost);
        JsonObject cues = json("acoustics/cues.json");
        for (String part : new String[] {"cues", "plain"})
            for (var cue : cues.getAsJsonObject(part).entrySet())
                for (var sound : cue.getValue().isJsonArray() ? cue.getValue().getAsJsonArray() : cue.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                    String name = sound.getAsString(), start = name.replace("*", "");
                    assertTrue(json("sounds.json").keySet().stream().anyMatch(e -> name.endsWith("*") ? e.startsWith(start) : e.equals(name)), cue.getKey() + " speaks of " + name);
                }
    }

    /** 41 MB of sound: each file is heard somewhere, each event is played by somebody. */
    @Test
    void nothingIsCarriedAlongForNobody() throws IOException {
        JsonObject events = json("sounds.json");
        Set<String> files = new HashSet<>();
        for (var event : events.entrySet())
            for (var file : event.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                String name = file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
                if (name.startsWith("mio_icif:")) files.add(name.substring(9) + ".ogg");
            }
        Path root = Studio.ASSETS.resolve("sounds");
        try (var all = Files.walk(root)) {
            assertEquals(List.of(), all.filter(Files::isRegularFile).map(f -> root.relativize(f).toString().replace('\\', '/')).filter(f -> !files.contains(f)).sorted().toList());
        }
        for (String file : files) assertTrue(Files.exists(root.resolve(file)), file);

        Path java = Path.of("src/main/java"), registry = java.resolve("com/miophas/singularity_iteration/common/registry/mio_icif_sounds.java");
        Pattern declaration = Pattern.compile("\\w+ = sound\\(\"[^\"]+\"\\)");
        Set<String> words = new HashSet<>();
        try (var all = Files.walk(java)) {
            for (Path file : (Iterable<Path>) all.filter(f -> f.toString().endsWith(".java"))::iterator)
                Pattern.compile("mio_icif_sounds\\.(\\w+)|\\b([A-Z][A-Z0-9]+(?:_[A-Z0-9]+)+)\\b|\"([a-z0-9_.]+)\"").matcher(declaration.matcher(Files.readString(file)).replaceAll("")).results().forEach(m -> words.add(m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3)));
        }
        Set<String> parts = everything().sounds(), registered = new HashSet<>();
        List<String> unused = new ArrayList<>();
        var constants = Pattern.compile("(\\w+) = sound\\(\"([^\"]+)\"\\)").matcher(Files.readString(registry));
        while (constants.find()) {
            String event = constants.group(2);
            registered.add(event);
            assertTrue(events.has(event), "sounds.json has no " + event);
            if (!words.contains(constants.group(1)) && !words.contains(event) && !parts.contains("mio_icif:" + event) && !event.startsWith("tac.")) unused.add(event);
        }
        assertEquals(List.of(), unused);
        for (String event : events.keySet()) assertTrue(event.startsWith("tac.en.") || registered.contains(event) || parts.contains("mio_icif:" + event) || words.contains(event), event + " is played by nobody");      // the voices: RadioTalkTest
        for (var tone : com.miophas.singularity_iteration.common.armory.WingmanCallouts.Tone.values())
            assertTrue(tone.name().equals("NONE") || registered.contains("tac." + tone.name().toLowerCase(Locale.ROOT)), "no word for " + tone);
    }

    @Test
    void craftsAndCuesMakeSense() throws IOException {
        Kinds kinds = everything();
        assertFalse(kinds.crafts().isEmpty());
        for (var craft : kinds.crafts()) {
            String name = craft.name();
            assertTrue(craft.level() >= -6 && craft.level() <= 8 && craft.carry() > 0 && craft.reach() >= 32 && craft.reach() <= 256 && craft.up() > 0 && craft.down() > 0, name);
            assertTrue(Set.of("start", "stop", "cut", "boost", "load", "enter", "leave").containsAll(craft.events().keySet()), name + " " + craft.events().keySet());
            for (var layer : craft.layers()) assertTrue(layer.slow() > 0.6 && layer.quick() < 1.5 && layer.gain() <= 3 && layer.idle() <= 0, name + " " + layer.sounds());
        }
        for (String event : json("sounds.json").keySet()) {
            var cue = kinds.cue("mio_icif:" + event);
            if (cue != null) assertTrue(cue.level() >= -8 && cue.level() <= 16 && cue.duck() <= 14, event);
        }
    }

    @Test
    void everySoundHasFilesAndSubtitles() throws IOException {
        JsonObject events = json("sounds.json");
        for (String sound : kinds().sounds()) {
            assertTrue(sound.startsWith("mio_icif:"), sound);
            JsonObject event = events.getAsJsonObject(sound.substring(9));
            assertNotNull(event, "sounds.json has no " + sound);
            for (var file : event.getAsJsonArray("sounds")) {
                String name = file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
                assertTrue(Files.exists(Studio.ASSETS.resolve("sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg")), name);
            }
            assertTrue(event.has("subtitle"), sound + " has no subtitle");
            for (String language : new String[] {"en_us", "zh_cn", "ja_jp", "ru_ru"})
                assertTrue(json("lang/" + language + ".json").has(event.get("subtitle").getAsString()), sound + " in " + language);
        }
    }

    /** 0.1.11.452: the decoder of the game reads every file of the JAR, and a single sound is, sample for sample, its recording. */
    @Test
    void singleSoundsLostNothing() throws IOException {
        Set<String> loops = everything().loops(), singles = new java.util.TreeSet<>(), textures = new HashSet<>(Set.of("modelled"));
        for (var event : json("sounds.json").entrySet())
            for (var file : event.getValue().getAsJsonObject().getAsJsonArray("sounds"))
                (loops.contains("mio_icif:" + event.getKey()) ? textures : singles).add((file.isJsonObject() ? file.getAsJsonObject().get("name") : file).getAsString().substring(9));
        singles.removeAll(textures);
        singles.removeIf(name -> name.startsWith("tac/en/"));      // 0.1.11.454: a voice on the radio is read at 24 kHz
        List<String> wrong = new ArrayList<>();
        for (String name : textures) if (decoded(Studio.ASSETS.resolve("sounds/" + name + ".ogg")).length == 0) wrong.add(name + " is empty");
        for (String name : singles)
            if (!java.util.Arrays.equals(decoded(Studio.ASSETS.resolve("sounds/" + name + ".ogg")), decoded(Path.of("src/studio/resources/assets/mio_icif/sounds/" + name + ".ogg")))) wrong.add(name);
        assertEquals(List.of(), wrong);
        assertTrue(singles.size() > 390, singles.size() + " single sounds");
    }

    private static float[] decoded(Path file) throws IOException {
        var out = new it.unimi.dsi.fastutil.floats.FloatArrayList();
        try (var in = Files.newInputStream(file); var stream = new net.minecraft.client.sounds.JOrbisAudioStream(in)) { while (stream.readChunk(out::add)); }
        return out.toFloatArray();
    }

    @Test
    void everyBlockExists() throws IOException {
        for (String block : kinds().blocks().keySet())
            assertTrue(Files.exists(Studio.ASSETS.resolve("blockstates/" + block.substring(9) + ".json"))
                || Files.exists(Path.of("src/generated/resources/assets/mio_icif/blockstates/" + block.substring(9) + ".json")), block);
    }

    @Test
    void theNumbersMakeSense() throws IOException {
        for (Kind kind : kinds().all()) {
            assertFalse(kind.layers().isEmpty(), kind.name());
            assertTrue(EVENTS.containsAll(kind.events().keySet()), kind.name() + " " + kind.events().keySet());
            assertTrue(kind.level() >= -20 && kind.level() <= 8 && kind.radius() > 0 && kind.reach() >= 8 && kind.reach() <= 64, kind.name());
            for (Kind.Layer layer : kind.layers()) assertTrue(layer.gain() <= 0 && layer.gain() > -20 && layer.pitch() > 0.7 && layer.pitch() < 1.4, kind.name());
        }
    }

    /** A variant is a number on its way from the server: both ends must count alike. */
    @Test
    void variantsAreInTheOrderOfTheServer() throws IOException {
        var grind = kinds().named("mio_icif:macerator").layers().get(1).sounds();
        assertEquals(GrindingMaterial.values().length, grind.size());
        for (GrindingMaterial material : GrindingMaterial.values())
            assertEquals("mio_icif:machine.macerator.grind" + (material == GrindingMaterial.STONE ? "" : "_" + material.name().toLowerCase()), grind.get(material.ordinal()));
        assertEquals(java.util.List.of("mio_icif:machine.workshop.roll", "mio_icif:machine.workshop.cut", "mio_icif:machine.workshop.extrude"),
            kinds().named("mio_icif:metal_former").layers().get(1).sounds());
    }

    @Test
    void aFileOfAnotherPackWinsAndAMistakeSaysWhere() throws IOException {
        Kinds kinds = kinds();
        kinds.add("addon", JsonParser.parseString("{\"kinds\":{\"loom\":{\"body\":\"press\",\"layers\":[{\"sound\":\"mio_icif:machine.loop.servo\"}]}},"
            + "\"blocks\":{\"loom\":[\"loom\",\"mio_icif:producer/block_recycler_elc\"]}}").getAsJsonObject());
        assertEquals("addon:loom", kinds.of("addon:loom").name());
        assertEquals("addon:loom", kinds.of("mio_icif:producer/block_recycler_elc").name());
        assertEquals("mio_icif:machine.loop.servo", kinds.of("addon:loom").simple());
        var wrong = assertThrows(IllegalArgumentException.class, () -> kinds.add("addon",
            JsonParser.parseString("{\"kinds\":{\"saw\":{\"body\":\"banana\",\"layers\":[{\"sound\":\"x\"}]}}}").getAsJsonObject()));
        assertTrue(wrong.getMessage().contains("addon:saw"), wrong.getMessage());
    }
}
