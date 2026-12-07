package example.sicore;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.353 (machine sound redo): every machine family has its own loop. Each registered loop has a sounds.json entry,
 * an OGG file and a subtitle in all four languages; the shared loops it replaced are gone.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111353GameTests {
    private Round111353GameTests() {}

    private static JsonObject json(ClassLoader cl, String path) throws Exception {
        try (InputStream in = cl.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing resource " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @GameTest(template = "empty", batch = "round111353_sounds", timeoutTicks = 20)
    public static void everyMachineLoopHasFileAndSubtitles(GameTestHelper h) throws Exception {
        ClassLoader cl = Round33GameTests.common("registry.mio_icif_sounds").getClassLoader();
        JsonObject sounds = json(cl, "assets/siteration/sounds.json");
        List<JsonObject> langs = List.of(json(cl, "assets/siteration/lang/en_us.json"), json(cl, "assets/siteration/lang/zh_cn.json"),
            json(cl, "assets/siteration/lang/ja_jp.json"), json(cl, "assets/siteration/lang/ru_ru.json"));
        int loops = 0;
        for (var id : BuiltInRegistries.SOUND_EVENT.keySet()) {
            if (!id.getNamespace().equals("siteration") || !id.getPath().startsWith("machine.loop.")) continue;
            loops++;
            h.assertTrue(sounds.has(id.getPath()), "no sounds.json entry for " + id);
            JsonObject entry = sounds.getAsJsonObject(id.getPath());
            String subtitle = entry.get("subtitle").getAsString();
            for (JsonObject lang : langs) h.assertTrue(lang.has(subtitle), "subtitle missing in a language: " + subtitle);
            String file = entry.getAsJsonArray("sounds").get(0).getAsJsonObject().get("name").getAsString().substring("siteration:".length());
            try (InputStream in = cl.getResourceAsStream("assets/siteration/sounds/" + file + ".ogg")) {
                h.assertTrue(in != null, "no OGG file for " + id);
            }
        }
        h.assertTrue(loops >= 59, "expected at least 59 machine loops, found " + loops);
        for (String gone : List.of("electric", "motor", "press", "crusher", "furnace", "generator", "turbine", "discharge", "bubbler")) {
            h.assertFalse(sounds.has("machine.loop." + gone), "old shared loop still in sounds.json: " + gone);
        }
        h.succeed();
    }
}
