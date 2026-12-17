package sitest.unit;

import com.miophas.singularity_iteration.common.client.screen.DspUi;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The state and text colours of the machine screens are named once, in {@code SiGuiTheme} and {@code DspUi}. */
class GuiThemeTest {
    private static final Path SCREENS = Path.of("src/main/java/com/miophas/singularity_iteration/common/client/screen");
    /** The theme's own values and the near ones that stood for the same meanings before 0.1.11.397. */
    private static final Pattern STATE = Pattern.compile("0x(?:FF)?(?:C0392B|C8423C|A32D2D|B0352F|A02418|FF5555|A0602A|8A5A00|744A00|BA7517"
        + "|2F6E4F|3C9A52|2E7D3E|1F5A3D|2A5D8A|3A6EA5|1C2524|2A2E33|5B6867|80868D|50575D)\\b", Pattern.CASE_INSENSITIVE);
    /** The theme itself, and pictures of machines, whose colours are paint. */
    private static final Set<String> PAINT = Set.of("SiGuiTheme", "MachineArt", "PlantMimic", "PumpCrossSection", "PieChart");

    @Test
    void stateColoursComeFromTheTheme() throws IOException {
        List<String> found = new ArrayList<>();
        int files = 0;
        try (var paths = Files.walk(SCREENS)) {
            for (Path p : (Iterable<Path>) paths.filter(f -> f.toString().endsWith(".java"))::iterator) {
                files++;
                String name = p.getFileName().toString().replace(".java", "");
                if (PAINT.contains(name)) continue;
                int n = 0;
                for (String line : Files.readAllLines(p)) {
                    n++;
                    String code = line.strip();
                    if (code.startsWith("*") || code.startsWith("/") || code.startsWith("int[] colors")) continue;
                    if (STATE.matcher(code).find()) found.add(name + ":" + n + " " + code);
                }
            }
        }
        assertTrue(files > 100, "the screens are where this test looks: " + files);
        assertEquals(List.of(), found, "use SiGuiTheme.GOOD / WARN / BAD / ACCENT / INK / DIM");
    }

    /** 0.1.11.398: on a light shell every text colour of the dark screens has its own ink, so nothing is bright on grey. */
    @Test
    void shellInks() {
        int[] screen = {DspUi.TEXT, DspUi.TEXT_DIM, DspUi.CYAN, DspUi.ORANGE, DspUi.GREEN, DspUi.RED};
        int[] shell = {SiGuiTheme.INK, SiGuiTheme.DIM, SiGuiTheme.ACCENT, SiGuiTheme.WARN, SiGuiTheme.GOOD, SiGuiTheme.BAD};
        for (int i = 0; i < screen.length; i++) assertEquals(shell[i], SiGuiTheme.ink(screen[i]), "colour " + i);
    }
}
