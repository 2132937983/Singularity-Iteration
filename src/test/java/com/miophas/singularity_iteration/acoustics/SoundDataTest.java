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
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 0.1.11.448: {@code machines.json} names only what exists, and every recording it names can be heard and read. */
class SoundDataTest {
    private static final Set<String> EVENTS = Set.of("start", "stop", "no_power", "blocked", "warm", "cool");

    private static JsonObject json(String path) throws IOException { return JsonParser.parseString(Files.readString(Studio.ASSETS.resolve(path))).getAsJsonObject(); }
    private static Kinds kinds() throws IOException { return new Kinds().add("mio_icif", json("acoustics/machines.json")); }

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
