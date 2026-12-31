package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** 0.1.11.446: the four languages have the same keys and take the same values, and the code names no key that is missing. */
class LanguageTest {
    private static final Path LANG = Path.of("src/main/resources/assets/mio_icif/lang"), CODE = Path.of("src/main/java");
    private static final Pattern VALUE = Pattern.compile("%(?:(\\d+)\\$)?([sd%])");
    /** A whole key in the code; one that goes on after the quote ends in a dot or an underline. */
    private static final Pattern KEY = Pattern.compile("translatable(?:WithFallback)?\\(\\s*\"((?:gui|hud|message|tooltip|setting|jade|mode|key|item|block)\\.[a-z0-9_./]*[a-z0-9])\"\\s*[,)]");

    private static Map<String, JsonObject> languages() throws Exception {
        Map<String, JsonObject> all = new LinkedHashMap<>();
        for (String name : List.of("zh_cn", "en_us", "ja_jp", "ru_ru")) all.put(name, JsonParser.parseString(Files.readString(LANG.resolve(name + ".json"))).getAsJsonObject());
        return all;
    }

    @Test
    void theSameKeys() throws Exception {
        var all = languages();
        var first = all.get("zh_cn").keySet();
        for (var language : all.entrySet()) {
            TreeSet<String> missing = new TreeSet<>(first), more = new TreeSet<>(language.getValue().keySet());
            missing.removeAll(language.getValue().keySet());
            more.removeAll(first);
            assertEquals("[] []", missing + " " + more, language.getKey());
        }
    }

    /** The values that a text uses: "%s %s" and "%2$s %1$s" both use 1 and 2. */
    private static TreeSet<Integer> used(String text) {
        TreeSet<Integer> used = new TreeSet<>();
        int next = 1;
        for (Matcher m = VALUE.matcher(text); m.find(); ) if (!m.group(2).equals("%")) used.add(m.group(1) != null ? Integer.parseInt(m.group(1)) : next++);
        return used;
    }

    /** A translation that uses a value the others do not have shows as raw text in the game. */
    @Test
    void theSameValues() throws Exception {
        var all = languages();
        List<String> wrong = new ArrayList<>();
        for (String key : all.get("zh_cn").keySet()) {
            var most = all.values().stream().map(l -> used(l.get(key).getAsString())).max(java.util.Comparator.comparingInt(TreeSet::size)).orElseThrow();
            for (var language : all.entrySet()) if (!used(language.getValue().get(key).getAsString()).equals(most)) wrong.add(language.getKey() + " " + key + ": " + language.getValue().get(key).getAsString());
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyKeyOfTheCode() throws Exception {
        JsonObject words = languages().get("en_us");
        TreeSet<String> missing = new TreeSet<>();
        try (var files = Files.walk(CODE)) {
            for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator)
                for (Matcher m = KEY.matcher(Files.readString(file)); m.find(); )
                    if ((m.group(1).contains("mio_icif") || m.group(1).startsWith("mode.")) && !words.has(m.group(1))) missing.add(file.getFileName() + " " + m.group(1));
        }
        assertEquals(new TreeSet<>(), missing);
    }

    /** A card names whom a Wingman is busy with, and has other words for when the client does not know that one (0.1.11.450). */
    @Test
    void everyIntentHasItsWords() throws Exception {
        JsonObject words = languages().get("en_us");
        String code = Files.readString(CODE.resolve("com/miophas/singularity_iteration/common/armory/WingmanIntent.java")), k = "gui.mio_icif.wingman.intent.";
        String named = code.substring(code.indexOf("boolean named()"), code.indexOf("boolean mates()")), mates = code.substring(code.indexOf("boolean mates()"), code.indexOf("boolean fights()"));
        int seen = 0;
        for (Matcher m = Pattern.compile("this == ([A-Z_]+)").matcher(named + mates); m.find(); seen++) {
            String key = k + m.group(1).toLowerCase(java.util.Locale.ROOT);
            assertEquals(1, used(words.get(key).getAsString()).size(), key);
            assertEquals(true, words.has(key + ".plain"), key + ".plain");
        }
        assertEquals(10, seen);
    }

    /** Numbers in text come from {@code Quantity} or name their locale: the default one writes 1,5 on some computers. */
    @Test
    void numbersNameTheirLocale() throws Exception {
        List<String> found = new ArrayList<>();
        Pattern format = Pattern.compile("String\\.format\\(\\s*\"[^\"]*%[^\"]*[df]|\"[^\"]*%[^\"]*\\.\\d+f[^\"]*\"\\.formatted\\(");
        try (var files = Files.walk(CODE)) {
            for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java") && !f.toString().contains("dev"))::iterator) {
                String[] lines = Files.readString(file).split("\n");
                for (int i = 0; i < lines.length; i++) if (format.matcher(lines[i]).find() && !Arrays.stream(new String[] {"LOGGER", "Exception", "//"}).anyMatch(lines[i]::contains))
                    found.add(file.getFileName() + ":" + (i + 1) + " " + lines[i].strip());
            }
        }
        assertEquals(List.of(), found);
    }
}
