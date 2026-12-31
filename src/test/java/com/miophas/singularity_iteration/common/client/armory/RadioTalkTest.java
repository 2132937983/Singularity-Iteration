package com.miophas.singularity_iteration.common.client.armory;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Kind;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Tone;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.sounds.JOrbisAudioStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 0.1.11.454: which recording a line of the radio has, and that one speaks at a time. */
class RadioTalkTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/mio_icif");

    /** Every line that any of them can say. */
    private static Set<RadioTalk.Saying> spoken() {
        Set<RadioTalk.Saying> all = new java.util.LinkedHashSet<>();
        for (Kind kind : Kind.values()) for (int who = 0; who <= 6; who++) for (int other = 0; other <= 6; other++) {
            RadioTalk.Saying said = RadioTalk.voice(kind, who, other);
            if (said != null) all.add(said);
        }
        return all;
    }

    /** Ticks a recording lasts. */
    private static double ticks(String event) throws IOException {
        var sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject().getAsJsonObject(event);
        assertNotNull(sounds, event);
        double most = 0;
        for (var file : sounds.getAsJsonArray("sounds")) {
            String name = (file.isJsonObject() ? file.getAsJsonObject().get("name") : file).getAsString().substring(9);
            int[] samples = {0};
            try (var in = Files.newInputStream(ASSETS.resolve("sounds/" + name + ".ogg")); var stream = new JOrbisAudioStream(in)) {
                while (stream.readChunk(sample -> samples[0]++));
                most = Math.max(most, 20.0 * samples[0] / stream.getFormat().getSampleRate());
            }
        }
        return most;
    }

    @Test void everyVoiceIsUsedAndNoneIsMissing() throws IOException {
        Set<String> said = new TreeSet<>(), there = new TreeSet<>();
        for (RadioTalk.Saying s : spoken()) {
            said.add(s.first());
            if (s.then() != null) said.add(s.then());
        }
        for (String event : JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject().keySet()) if (event.startsWith("tac.en.")) there.add(event);
        assertEquals(there, said);
        assertEquals(47, there.size());
    }

    /** The number is out before the words begin, soon after it; and the channel is held until all is said, and hardly longer. */
    @Test void theTimesFitTheRecordings() throws IOException {
        for (RadioTalk.Saying s : spoken()) {
            assertTrue(s.spoken(), s.toString());
            double words = ticks(s.then() == null ? s.first() : s.then()), number = s.then() == null ? 0 : ticks(s.first());
            if (s.then() != null) assertTrue(s.later() > number && s.later() < number + 2.5, s + " after a number of " + number);
            double end = s.later() + words;
            assertTrue(s.ticks() >= end - 0.01 && s.ticks() < end + 9, s + " ends at " + end);
        }
        for (Tone tone : Tone.values()) {
            RadioTalk.Saying s = RadioTalk.tone(tone);
            if (tone == Tone.NONE) assertNull(s);
            else assertTrue(!s.spoken() && s.then() == null && ticks(s.first()) > 0, s.toString());
        }
    }

    @Test void nobodyIsGivenAVoiceOrANumberThatIsNotTheirs() {
        for (Kind kind : Kind.values()) for (int who : new int[] {0, 5, 6}) {
            RadioTalk.Saying said = RadioTalk.voice(kind, who, 1);
            assertTrue(said == null || said.first().startsWith("tac.en.suit."), kind + " by " + who + ": " + said);
        }
        assertEquals("tac.en.recon.relief_1", RadioTalk.voice(Kind.RELIEF, 2, 1).then());
        assertEquals("tac.en.recon.relief", RadioTalk.voice(Kind.RELIEF, 2, 0).then());
        assertEquals("tac.en.recon.relief", RadioTalk.voice(Kind.RELIEF, 2, 2).then(), "nobody takes over from itself");
        assertEquals("tac.en.bastion.four", RadioTalk.voice(Kind.DOWN, 4, 0).first());
        assertNull(RadioTalk.voice(Kind.KILL, 1, 0));
    }

    // ---- one at a time

    private static List<String> talk(Object[][] lines, int end) {
        RadioTalk<String> talk = new RadioTalk<>();
        List<String> heard = new ArrayList<>();
        for (int now = 0; now < end; now++) {
            for (Object[] line : lines) if ((int) line[0] == now && talk.offer((String) line[1], (int) line[2], (int) line[3], now)) heard.add(now + " cut");
            String begins = talk.next(now);
            if (begins != null) heard.add(now + " " + begins);
        }
        return heard;
    }

    @Test void oneWaitsForTheOther() {
        assertEquals(List.of("0 a", "40 b"), talk(new Object[][] {{0, "a", 2, 40}, {34, "b", 2, 40}}, 200));
    }

    @Test void aRescueCutsIn() {
        assertEquals(List.of("0 a", "12 cut", "12 b"), talk(new Object[][] {{0, "a", 1, 40}, {12, "b", 4, 40}}, 200));
        assertEquals(List.of("0 a", "40 b"), talk(new Object[][] {{0, "a", 4, 40}, {12, "b", 4, 40}}, 200), "one rescue does not talk over the other");
    }

    @Test void whatWaitsTooLongIsNotSaid() {
        assertEquals(List.of("0 a", "60 c"), talk(new Object[][] {{0, "a", 3, 50}, {5, "b", 2, 20}, {60, "c", 1, 20}}, 200));
    }

    @Test void onlyOneWaitsAndItIsTheHeavierOrTheNewer() {
        assertEquals(List.of("0 a", "50 c"), talk(new Object[][] {{0, "a", 4, 50}, {25, "b", 2, 20}, {30, "c", 3, 20}, {35, "d", 1, 20}}, 200));
        assertEquals(List.of("0 a", "50 c"), talk(new Object[][] {{0, "a", 4, 50}, {25, "b", 2, 20}, {30, "c", 2, 20}}, 200));
    }

    @Test void afterTheWorldIsGoneNothingIsLeft() {
        RadioTalk<String> talk = new RadioTalk<>();
        talk.offer("a", 1, 50, 1000);
        talk.next(1000);
        talk.offer("b", 1, 50, 1001);
        talk.clear();
        assertNull(talk.next(2000));
        talk.offer("c", 0, 10, 3);
        assertEquals("c", talk.next(3));
    }
}
