import com.google.gson.*;
import com.miophas.singularity_iteration.common.advent.hand.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.joml.*;

/** PROJECT FORGE: what the mod has today (0.1.11.468), turned into the same format, so that old and new can stand side by side in one light. It reads; it changes nothing. */
public final class Legacy {
    static final Path A = Path.of("src/main/resources/assets/mio_icif"), OUT = Path.of("build/kinesis/assets");
    record Q(float[] f, int flag) { }

    public static void main(String[] a) throws IOException {
        Files.createDirectories(OUT);
        for (com.miophas.singularity_iteration.common.armament.Issue i : com.miophas.singularity_iteration.common.armament.Issue.all().values()) item(i.file(), i.item());
        for (String[] s : new String[][]{{"nano", "nano"}, {"quantum", "quantum"}, {"eclipse", "quantum_apex"}}) suit(s[0], s[1]);
        flat("suit_bronze", "bronze_1", "bronze_2", "bronze_1", "head body arm boot leg");
        flat("suit_hazmat", "hazmat_1", "hazmat_2", "rubber_1", "head body arm boot leg");
        for (String[] s : new String[][]{{"jet", "jetpack_1"}, {"jet_x", "advanced_jetpack_1"}, {"battery", "batpack_1"}, {"battery_x", "advbatpack_1"}, {"crystal", "energypack_1"}, {"lapotron", "lappack_1"}}) flat("pack_" + s[0], s[1], null, null, "body arm");
        flat("gear_goggles", "nightvision_1", null, null, "head");
        flat("gear_mask", "diving_mask_1", null, null, "head");
        BufferedImage icon = ImageIO.read(A.resolve("textures/item/armor/item_soundproof_earmuffs.png").toFile());      // no armour for the game: it hung the picture of the item behind the head
        write("old_gear_earmuffs", icon, Map.of("head|head", List.of(new Q(new float[]{-5, 31.1F, -4.4F, 0, 1, 5, 31.1F, -4.4F, 1, 1, 5, 41.1F, -4.4F, 1, 0, -5, 41.1F, -4.4F, 0, 0, 0, 0, 1}, 0), new Q(new float[]{5, 31.1F, -4.4F, 1, 1, -5, 31.1F, -4.4F, 0, 1, -5, 41.1F, -4.4F, 0, 0, 5, 41.1F, -4.4F, 1, 0, 0, 0, -1}, 0))));
    }

    /** Armour that is only a picture on the boxes of the game. */
    static void flat(String name, String outer, String inner, String boots, String what) throws IOException {
        BufferedImage im = new BufferedImage(128, 192, BufferedImage.TYPE_INT_ARGB);
        String[] from = {outer, inner, boots};
        for (int i = 0; i < 3; i++) if (from[i] != null) im.createGraphics().drawImage(ImageIO.read(A.resolve("textures/armor/" + from[i] + ".png").toFile()), 0, i * 64, 128, 64, null);
        Map<String, List<Q>> parts = new LinkedHashMap<>();
        for (String w : what.split(" ")) switch (w) {
            case "head" -> { box(parts, "head|head", 0, 0, 0, 0, -4, -8, -4, 8, 8, 8, 1, false); box(parts, "head|hat", 32, 0, 0, 0, -4, -8, -4, 8, 8, 8, 1.5F, false); }
            case "body" -> box(parts, "chest|body", 16, 16, 0, 0, -4, 0, -2, 8, 12, 4, 1, false);
            case "arm" -> { box(parts, "upperarm_r|arm_r", 40, 16, -5, 2, -3, -2, -2, 4, 12, 4, 1, false); box(parts, "upperarm_l|arm_l", 40, 16, -5, 2, -3, -2, -2, 4, 12, 4, 1, true); }
            case "boot" -> { box(parts, "thigh_r|boot_r", 0, 144, -1.9F, 12, -2, 0, -2, 4, 12, 4, 1, false); box(parts, "thigh_l|boot_l", 0, 144, -1.9F, 12, -2, 0, -2, 4, 12, 4, 1, true); }
            default -> { box(parts, "chest|waist", 16, 80, 0, 0, -4, 0, -2, 8, 12, 4, .5F, false); box(parts, "thigh_r|leg_r", 0, 80, -1.9F, 12, -2, 0, -2, 4, 12, 4, .5F, false); box(parts, "thigh_l|leg_l", 0, 80, -1.9F, 12, -2, 0, -2, 4, 12, 4, .5F, true); }
        }
        write("old_" + name, im, parts);
    }

    /** A box of the game's model (y down, -z ahead) with its picture at u, v of a sheet 64 wide; the sheets lie 32 apart. mirror: the left one is the right one in a mirror. */
    static void box(Map<String, List<Q>> to, String part, int u, int v, float px, float py, float x, float y, float z, int w, int h, int d, float more, boolean mirror) {
        int sheet = part.contains("boot") ? 64 : part.contains("leg") || part.contains("waist") ? 32 : 0;
        v = v % 32 + sheet;
        float x0 = px + x - more, x1 = px + x + w + more, y0 = 24 - py - y + more, y1 = 24 - py - y - h - more, z0 = -z + more, z1 = -z - d - more;
        float[][] c = {{x1, y0, z1}, {x0, y0, z1}, {x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}};
        int[][] f = {{0, 1, 2, 3, u + d, v, u + d + w, v + d}, {4, 5, 6, 7, u + d + w, v + d, u + d + w + w, v}, {2, 1, 6, 5, u, v + d, u + d, v + d + h}, {3, 2, 5, 4, u + d, v + d, u + d + w, v + d + h}, {0, 3, 4, 7, u + d + w, v + d, u + d + w + d, v + d + h}, {1, 0, 7, 6, u + d + w + d, v + d, u + d + w + d + w, v + d + h}};
        List<Q> out = to.computeIfAbsent(part, k -> new ArrayList<>());
        for (int[] q : f) {
            float[] a = new float[23];
            float[] uv = {q[6], q[5], q[4], q[5], q[4], q[7], q[6], q[7]};
            for (int i = 0; i < 4; i++) { float[] p = c[q[i]]; a[i * 5] = mirror ? -p[0] : p[0]; a[i * 5 + 1] = p[1]; a[i * 5 + 2] = p[2]; a[i * 5 + 3] = uv[i * 2] / 64; a[i * 5 + 4] = uv[i * 2 + 1] / 96; }
            if (!mirror) for (int i = 0; i < 2; i++) for (int k = 0; k < 5; k++) { float t = a[i * 5 + k]; a[i * 5 + k] = a[(3 - i) * 5 + k]; a[(3 - i) * 5 + k] = t; }
            out.add(new Q(a, 0));
        }
    }

    static void item(String name, String id) throws IOException {
        Rig rig = new Rig(id, JsonParser.parseString(Files.readString(A.resolve("handheld/" + id + ".json"))).getAsJsonObject());
        BufferedImage in = ImageIO.read(A.resolve("textures/item/handheld/" + id + ".png").toFile());
        int w = in.getWidth(), h = in.getHeight(), W = w + 8;
        BufferedImage im = new BufferedImage(W, h, BufferedImage.TYPE_INT_ARGB);
        im.createGraphics().drawImage(in, 0, 0, null);
        float[] ch = Motion.rest();
        ch[Channel.ENERGY.ordinal()] = 1;
        Matrix4f[] at = rig.pose(ch, null);
        List<Q> all = new ArrayList<>();
        int lamps = 0;
        for (int i = 0; i < rig.groups.length; i++) {
            Rig.Group g = rig.groups[i];
            if (!g.shown(ch)) continue;
            for (int k = 0; k < (g.belt == null ? 1 : g.belt.count); k++) {
                Matrix4f m = g.belt == null ? at[i] : rig.link(at[i], g, ch, k, new Matrix4f());
                for (float[] q : g.quads) all.add(new Q(turn(q, m, w / (float) W, 1), 0));
                for (Rig.Lamp l : g.lamps) {
                    int y = lamps++ % (h / 2) * 2, c = l.color(l.level(ch));
                    for (int dx = 0; dx < 4; dx++) for (int dy = 0; dy < 2; dy++) im.setRGB(w + 2 + dx, y + dy, c);
                    for (float[] q : l.quads) { float[] f = turn(q, m, 1, 1); for (int v = 0; v < 4; v++) { f[v * 5 + 3] = (w + 4F) / W; f[v * 5 + 4] = (y + 1F) / h; } all.add(new Q(f, 1)); }
                }
            }
        }
        write("old_" + name, im, Map.of("root|old", all));
    }

    /** Ahead is -z in the old things and +z in the new ones. */
    static float[] turn(float[] q, Matrix4f m, float su, float sv) {
        float[] f = q.clone();
        for (int v = 0; v < 20; v += 5) { Vector3f p = m.transformPosition(new Vector3f(q[v], q[v + 1], q[v + 2])); f[v] = -p.x; f[v + 1] = p.y; f[v + 2] = -p.z; f[v + 3] *= su; f[v + 4] *= sv; }
        return f;
    }

    static void suit(String name, String id) throws IOException {
        BufferedImage im = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
        Map<String, List<Q>> parts = new LinkedHashMap<>();
        String[] pieces = {"leggings", "boots", "chestplate", "helmet"};
        for (int k = 0; k < 4; k++) {
            JsonObject o = JsonParser.parseString(Files.readString(A.resolve("armor_models/" + id + "_" + pieces[k] + ".json"))).getAsJsonObject();
            Path png = A.resolve("textures/models/armor/" + id + "_" + pieces[k] + ".png");
            if (!Files.exists(png)) png = A.resolve("textures/models/armor/" + id.replace("_apex", "") + "_" + pieces[k] + ".png");
            BufferedImage t = ImageIO.read(png.toFile());
            int ox = k % 2 * 128, oy = k / 2 * 128;
            im.createGraphics().drawImage(t, ox, oy, 128, 128, null);
            for (var e : o.getAsJsonObject("parts").entrySet()) {
                String n = e.getKey();
                float side = n.startsWith("left") ? 1 : n.startsWith("right") ? -1 : 0, px = n.contains("arm") || n.contains("hand") ? 5 * side : n.contains("leg") ? 1.9F * side : 0, py = n.contains("arm") || n.contains("hand") ? 2 : n.contains("leg") ? 12 : 0;
                String s = side > 0 ? "_l" : "_r", bone = n.contains("arm") || n.contains("hand") ? "upperarm" + s : n.contains("leg") ? "thigh" + s : n.equals("head") ? "head" : "chest";
                List<Q> to = parts.computeIfAbsent(bone + "|" + pieces[k] + "_" + n, x -> new ArrayList<>());
                for (JsonElement q : e.getValue().getAsJsonArray()) {
                    JsonArray v = q.getAsJsonObject().getAsJsonArray("v");
                    float[] f = new float[23];
                    for (int c = 0; c < 20; c += 5) { f[c] = v.get(c).getAsFloat() + px; f[c + 1] = 24 - v.get(c + 1).getAsFloat() - py; f[c + 2] = -v.get(c + 2).getAsFloat(); f[c + 3] = (v.get(c + 3).getAsFloat() * 128 + ox) / 256; f[c + 4] = (v.get(c + 4).getAsFloat() * 128 + oy) / 256; }
                    to.add(new Q(f, 0));
                }
            }
        }
        write("old_suit_" + name, im, parts);
    }

    static void write(String name, BufferedImage im, Map<String, List<Q>> parts) throws IOException {
        ImageIO.write(im, "png", OUT.resolve(name + ".png").toFile());
        int n = 0;
        try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(OUT.resolve(name + ".arms"))))) {
            o.writeInt(0x53494B32); o.writeUTF(name); o.writeShort(im.getWidth()); o.writeShort(im.getHeight()); o.writeShort(parts.size());
            for (var e : parts.entrySet()) {
                String[] k = e.getKey().split("\\|");
                o.writeUTF(k[1]); o.writeUTF(k[0]); o.writeUTF("old"); o.writeShort(-1); o.writeByte(1);
                for (int i = 0; i < 3; i++) o.writeFloat(0);
                o.writeByte(0); o.writeShort(e.getValue().size());
                n += e.getValue().size();
                int b = 0;
                for (Q q : e.getValue()) {
                    float[] f = q.f;
                    Vector3f a = new Vector3f(f[10] - f[0], f[11] - f[1], f[12] - f[2]).cross(f[15] - f[5], f[16] - f[6], f[17] - f[7]).normalize();
                    o.writeByte(q.flag); o.writeByte(java.lang.Math.min(255, b++ / 6));
                    for (int i = 0; i < 3; i++) o.writeByte(java.lang.Math.round(a.get(i) * 127));
                    for (int c = 0; c < 20; c += 5) { for (int i = 0; i < 3; i++) o.writeShort(java.lang.Math.round(f[c + i] * 256)); o.writeShort(java.lang.Math.round(f[c + 3] * im.getWidth() * 16)); o.writeShort(java.lang.Math.round(f[c + 4] * im.getHeight() * 16)); }
                }
            }
            o.writeShort(0); o.writeShort(0);
        }
        System.out.println(name + ": " + n + " faces, " + im.getWidth() + "x" + im.getHeight());
    }
}
