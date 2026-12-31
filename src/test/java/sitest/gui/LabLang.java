package sitest.gui;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** The mod's texts in a language, over the English of the game's jar. */
final class LabLang extends Language {
    private final Map<String, String> texts = new HashMap<>();

    static void use(String code) throws Exception {
        var lang = new LabLang();
        try (var in = LabFont.resource("assets/minecraft/lang/en_us.json")) { lang.read(new String(in.readAllBytes(), StandardCharsets.UTF_8)); }
        for (String c : new String[] {"en_us", code}) lang.read(Files.readString(GuiLab.ROOT.resolve("src/main/resources/assets/mio_icif/lang/" + c + ".json")).replace("\uFEFF", ""));
        Language.inject(lang);
    }

    private void read(String json) { for (var e : JsonParser.parseString(json).getAsJsonObject().entrySet()) texts.put(e.getKey(), e.getValue().getAsString()); }

    @Override public String getOrDefault(String key, String fallback) { return texts.getOrDefault(key, fallback); }
    @Override public boolean has(String key) { return texts.containsKey(key); }
    @Override public boolean isDefaultRightToLeft() { return false; }
    @Override public Map<String, String> getLanguageData() { return texts; }
    @Override public FormattedCharSequence getVisualOrder(FormattedText text) {
        return sink -> text.visit((style, s) -> net.minecraft.util.StringDecomposer.iterateFormatted(s, style, sink) ? Optional.empty() : FormattedText.STOP_ITERATION, Style.EMPTY).isEmpty();
    }
}
