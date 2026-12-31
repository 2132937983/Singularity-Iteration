package sitest.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/**
 * The vanilla font without the game: the bitmap glyphs of the client jar on the class path, everything else (Chinese, Japanese)
 * from the Unifont of the local asset cache at half size, as the game draws it. Nothing of either is stored in the repository.
 */
public final class LabFont extends Font {
    /** Rows of a glyph in half GUI pixels: {@code bits[row * width + column]}. */
    record Glyph(boolean[] bits, int width, int height, int top, int advance2) { }

    private static final Map<Integer, Glyph> GLYPHS = new HashMap<>();
    static boolean unicode;

    static { load(); }

    public LabFont() { super(null, false); }

    private static void load() {
        try {
            for (String name : new String[] {"include/default"}) {
                JsonObject json;
                try (var in = resource("assets/minecraft/font/" + name + ".json")) { json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(); }
                for (var e : json.getAsJsonArray("providers")) {
                    var p = e.getAsJsonObject();
                    if (!"bitmap".equals(p.get("type").getAsString())) continue;
                    String file = p.get("file").getAsString().replace("minecraft:", "assets/minecraft/textures/");
                    BufferedImage image;
                    try (var in = resource(file)) { image = ImageIO.read(in); }
                    int height = p.has("height") ? p.get("height").getAsInt() : 8, ascent = p.get("ascent").getAsInt();
                    var rows = p.getAsJsonArray("chars");
                    int ch = image.getHeight() / rows.size(), cw = image.getWidth() / rows.get(0).getAsString().codePointCount(0, rows.get(0).getAsString().length());
                    for (int r = 0; r < rows.size(); r++) {
                        int[] points = rows.get(r).getAsString().codePoints().toArray();
                        for (int c = 0; c < points.length; c++) if (points[c] != 0) bitmap(points[c], image, c * cw, r * ch, cw, ch, height, ascent);
                    }
                }
            }
            GLYPHS.put((int) ' ', new Glyph(new boolean[0], 0, 0, 0, 8));
            unifont();
        } catch (Exception e) {
            throw new IllegalStateException("font", e);
        }
    }

    static InputStream resource(String path) {
        var in = LabFont.class.getClassLoader().getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("not on the class path: " + path);
        return in;
    }

    private static void bitmap(int code, BufferedImage image, int x, int y, int w, int h, int height, int ascent) {
        int right = -1;
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) if ((image.getRGB(x + i, y + j) >>> 24) > 0) right = Math.max(right, i);
        double scale = (double) height / h;
        int width = right + 1, k = (int) Math.round(2 * scale);
        var bits = new boolean[width * k * h * k];
        for (int j = 0; j < h * k; j++) for (int i = 0; i < width * k; i++) bits[j * width * k + i] = (image.getRGB(x + i / k, y + j / k) >>> 24) > 0;
        GLYPHS.putIfAbsent(code, new Glyph(bits, width * k, h * k, 2 * (7 - ascent), 2 * ((int) (0.5 + width * scale) + 1)));
    }

    /** The Unifont of the asset cache that the Gradle plugin keeps, or nothing. */
    private static void unifont() throws Exception {
        Path assets = Path.of(System.getProperty("user.home"), ".gradle/caches/neoformruntime/assets");
        var index = assets.resolve("indexes/17.json");
        if (!Files.exists(index)) return;
        var objects = JsonParser.parseString(Files.readString(index)).getAsJsonObject().getAsJsonObject("objects");
        for (String name : new String[] {"minecraft/font/unifont.zip", "minecraft/font/unifont_jp.zip"}) {
            if (!objects.has(name)) continue;
            String hash = objects.getAsJsonObject(name).get("hash").getAsString();
            var file = assets.resolve("objects/" + hash.substring(0, 2) + "/" + hash);
            if (!Files.exists(file)) continue;
            try (var zip = new ZipInputStream(Files.newInputStream(file))) {
                for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    if (!entry.getName().endsWith(".hex")) continue;
                    var reader = new BufferedReader(new InputStreamReader(zip, StandardCharsets.US_ASCII));
                    for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                        int colon = line.indexOf(':');
                        int code = Integer.parseInt(line, 0, colon, 16);
                        if (!GLYPHS.containsKey(code) && line.length() - colon - 1 <= 64) hex(code, line.substring(colon + 1));
                    }
                }
            }
        }
        unicode = true;
    }

    private static void hex(int code, String hex) {
        int w = hex.length() / 4, left = w, right = -1;
        var all = new boolean[16 * w];
        for (int j = 0; j < 16; j++) {
            int row = Integer.parseInt(hex, j * w / 4, (j + 1) * w / 4, 16);
            for (int i = 0; i < w; i++) if ((row >> w - 1 - i & 1) != 0) { all[j * w + i] = true; left = Math.min(left, i); right = Math.max(right, i); }
        }
        // the game gives the CJK blocks their full cell
        if (code >= 0x3001 && code <= 0x9FFF || code >= 0xFF01 && code <= 0xFFEF) { left = 0; right = w - 1; }
        if (right < left) { GLYPHS.put(code, new Glyph(new boolean[0], 0, 0, 0, w + 2)); return; }
        int width = right - left + 1;
        var bits = new boolean[16 * width];
        for (int j = 0; j < 16; j++) System.arraycopy(all, j * w + left, bits, j * width, width);
        GLYPHS.put(code, new Glyph(bits, width, 16, 0, width + 2));
    }

    static Glyph glyph(int code) { return GLYPHS.getOrDefault(code, GLYPHS.get((int) '?')); }

    static int width2(String s) {
        int sum = 0;
        for (int c : s.codePoints().toArray()) sum += glyph(c).advance2;
        return sum;
    }

    static String plain(FormattedCharSequence s) {
        var out = new StringBuilder();
        s.accept((i, style, code) -> { out.appendCodePoint(code); return true; });
        return out.toString();
    }

    @Override public int width(String s) { return s == null ? 0 : (width2(s.replaceAll("§.", "")) + 1) / 2; }
    @Override public int width(FormattedText s) { return width(s.getString()); }
    @Override public int width(FormattedCharSequence s) { return width(plain(s)); }

    // text that the mod writes past the graphics object goes to the picture being made
    @Override public int drawInBatch(String s, float x, float y, int rgb, boolean shadow, Matrix4f m, MultiBufferSource to, DisplayMode mode, int back, int light) {
        return LabGraphics.now.write(s, x, y, rgb, shadow, m);
    }
    @Override public int drawInBatch(String s, float x, float y, int rgb, boolean shadow, Matrix4f m, MultiBufferSource to, DisplayMode mode, int back, int light, boolean bidirectional) {
        return LabGraphics.now.write(s, x, y, rgb, shadow, m);
    }
    @Override public int drawInBatch(Component s, float x, float y, int rgb, boolean shadow, Matrix4f m, MultiBufferSource to, DisplayMode mode, int back, int light) {
        return LabGraphics.now.write(s.getString(), x, y, rgb, shadow, m);
    }
    @Override public int drawInBatch(FormattedCharSequence s, float x, float y, int rgb, boolean shadow, Matrix4f m, MultiBufferSource to, DisplayMode mode, int back, int light) {
        return LabGraphics.now.write(plain(s), x, y, rgb, shadow, m);
    }

    // the cut texts
    @Override public String plainSubstrByWidth(String s, int w) {
        int[] cp = s.codePoints().toArray();
        int n = 0;
        while (n < cp.length && width(new String(cp, 0, n + 1)) <= w) n++;
        return new String(cp, 0, n);
    }
    @Override public String plainSubstrByWidth(String s, int w, boolean tail) {
        if (!tail) return plainSubstrByWidth(s, w);
        int[] cp = s.codePoints().toArray();
        int n = cp.length;
        while (n > 0 && width(new String(cp, n - 1, cp.length - n + 1)) <= w) n--;
        return new String(cp, n, cp.length - n);
    }
    @Override public FormattedText substrByWidth(FormattedText s, int w) { return FormattedText.of(plainSubstrByWidth(s.getString(), w)); }
    /** Rows of whole words; a word that is wider than the row (Chinese, Japanese) breaks anywhere. */
    @Override public java.util.List<FormattedCharSequence> split(FormattedText s, int w) {
        var rows = new java.util.ArrayList<FormattedCharSequence>();
        for (String line : s.getString().split("\n")) {
            String rest = line;
            do {
                String head = plainSubstrByWidth(rest, w);
                if (head.isEmpty() && !rest.isEmpty()) head = rest.substring(0, 1);
                if (head.length() < rest.length()) {
                    int space = head.lastIndexOf(' ');
                    if (space > 0) head = head.substring(0, space);
                }
                rows.add(FormattedCharSequence.forward(head, net.minecraft.network.chat.Style.EMPTY));
                rest = rest.substring(head.length()).stripLeading();
            } while (!rest.isEmpty());
        }
        return rows;
    }
}
