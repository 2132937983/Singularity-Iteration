// SPDX-License-Identifier: Apache-2.0

import com.miophas.singularity_iteration.common.armory.ArmoryLayout;
import com.miophas.singularity_iteration.common.armory.HangarMotion;
import com.miophas.singularity_iteration.common.client.armory.ArmoryAdvice;
import com.miophas.singularity_iteration.common.client.armory.ArmoryPanel;
import com.miophas.singularity_iteration.common.client.armory.ArmoryPanel.Row;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Draws the Armory's window into picture files: the layout, the drawing and the reasons are the classes of the game
 * ({@code ArmoryLayout}, {@code ArmoryPanel}, {@code ArmoryAdvice}); the state is made up here. {@code window.py} prepares the letters
 * of the game's font, the texts and the pictures of the real suits, and runs this. No game.
 *
 * <p>Arguments: the folder with what window.py prepared, the folder for the pictures, the language, the scenes. Prints texts that were cut.
 */
public final class Window {
    private static final int S = 3;
    private record Glyph(float advance, float over, float ascent, int w, int[] rows) {}

    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final Map<String, String> texts = new HashMap<>();
    private final Map<String, BufferedImage> pictures = new HashMap<>();
    private final Path in;
    private final BufferedImage image = new BufferedImage((ArmoryLayout.W + 8) * S, (ArmoryLayout.H + 8) * S, BufferedImage.TYPE_INT_ARGB);
    private final Graphics2D g = image.createGraphics();
    private final ArmoryPanel p = new ArmoryPanel();

    private final ArmoryPanel.Ui ui = new ArmoryPanel.Ui() {
        @Override
        public void fill(int x, int y, int w, int h, int argb) {
            g.setColor(new Color(argb, true));
            g.fillRect(x * S, y * S, w * S, h * S);
        }

        @Override
        public void part(int x, int y, int u, int v, int w, int h, int rgb) {
            BufferedImage from = picture("window"), part = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
                int c = from.getRGB(u + i, v + j), out = c & 0xFF000000;
                for (int s = 0; s < 24; s += 8) out |= (c >> s & 255) * (rgb >> s & 255) / 255 << s;
                part.setRGB(i, j, out);
            }
            g.drawImage(part, x * S, y * S, w * S, h * S, null);
        }

        @Override
        public void panel(int x, int y, int w, int h) {      // VanillaFrame.panel
            fill(x + 2, y, w - 4, h, 0xFF000000);
            fill(x, y + 2, w, h - 4, 0xFF000000);
            fill(x + 1, y + 1, w - 2, h - 2, 0xFF000000);
            fill(x + 1, y + 2, w - 3, h - 4, 0xFFC6C6C6);
            fill(x + 2, y + 1, w - 5, 2, 0xFFFFFFFF);
            fill(x + 1, y + 2, 2, h - 5, 0xFFFFFFFF);
            fill(x + 3, y + h - 3, w - 5, 2, 0xFF555555);
            fill(x + w - 3, y + 3, 2, h - 5, 0xFF555555);
            fill(x + 3, y + 3, w - 6, h - 6, 0xFFC6C6C6);
        }

        @Override
        public void slot(int x, int y) {
            fill(x, y, 17, 17, 0xFF373737);
            fill(x + 1, y + 1, 17, 17, 0xFFFFFFFF);
            fill(x + 1, y + 1, 16, 16, 0xFF8B8B8B);
        }

        @Override
        public void text(String text, float x, float y, float size, int argb) {
            if (text.endsWith("…")) System.out.println("cut: " + text);
            g.setColor(new Color(argb, true));
            float at = x;
            for (int cp : text.codePoints().toArray()) {
                Glyph l = glyph(cp);
                float k = size * S / l.over;
                for (int r = 0; r < l.rows.length; r++) for (int c = 0; c < l.w; c++) if ((l.rows[r] >> l.w - 1 - c & 1) != 0) {
                    int x0 = Math.round(at * S + c * k), y0 = Math.round((y + (7 - l.ascent) * size) * S + r * k);
                    g.fillRect(x0, y0, Math.max(1, Math.round(at * S + (c + 1) * k) - x0), Math.max(1, Math.round((y + (7 - l.ascent) * size) * S + (r + 1) * k) - y0));
                }
                at += l.advance * size;
            }
        }

        @Override
        public float width(String text, float size) {
            float w = 0;
            for (int cp : text.codePoints().toArray()) w += glyph(cp).advance;
            return w * size;
        }

        @Override
        public String say(String key, Object... args) {
            String t = texts.get(key);
            if (t == null) throw new IllegalStateException("no text " + key);
            return args.length == 0 ? t : String.format(t, args);
        }
    };

    private Glyph glyph(int cp) {
        Glyph l = glyphs.get(cp);
        if (l == null) throw new IllegalStateException("no letter " + Integer.toHexString(cp));
        return l;
    }

    private BufferedImage picture(String name) {
        return pictures.computeIfAbsent(name, n -> {
            try {
                return ImageIO.read(in.resolve(n + ".png").toFile());
            } catch (IOException e) {
                throw new IllegalStateException(n, e);
            }
        });
    }

    private Window(Path in, String language) throws IOException {
        this.in = in;
        for (String line : Files.readAllLines(in.resolve("glyphs.txt"))) {
            String[] f = line.split(" ");
            String[] hex = f[5].split(",");
            int[] rows = new int[hex.length];
            for (int i = 0; i < rows.length; i++) rows[i] = Integer.parseInt(hex[i], 16);
            glyphs.put(Integer.parseInt(f[0]), new Glyph(Float.parseFloat(f[1]), Float.parseFloat(f[2]), Float.parseFloat(f[3]), Integer.parseInt(f[4]), rows));
        }
        for (String line : Files.readAllLines(in.resolve(language + ".txt"))) {
            int tab = line.indexOf('\t');
            texts.put(line.substring(0, tab), line.substring(tab + 1));
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.translate(4 * S, 4 * S);
    }

    private String say(String key, Object... args) { return ui.say(key, args); }
    private String gui(String key, Object... args) { return say("gui.mio_icif.armory." + key, args); }

    // ------------------------------------------------------------------ a made-up Armory

    private static final String[] LOOK = {"nano", "quantum", "propulsion", "graviton", "solar", ""};
    private static final String[] PIECE = {"head", "chest", "legs", "feet", "mainhand", "offhand"};

    private void suits(boolean power) {
        for (int i = 0; i < 6; i++) {
            ArmoryPanel.Suit s = p.suits[i];
            s.name = "MARK " + new String[]{"I", "II", "III", "IV", "V", "VI"}[i];
            HangarMotion.Cue c = s.cue;
            c.power = power;
            c.any = i != 5 && i != 3;
            s.there = c.any ? i == 0 ? 0b010111 : 0b001111 : 0;
            c.tech = i == 0 ? HangarMotion.Tech.NANO : i == 1 || i == 4 ? HangarMotion.Tech.QUANTUM : HangarMotion.Tech.APEX;
            c.energy = 1;
            for (int k = 0; k < 6; k++) if ((s.there >> k & 1) != 0) s.charge[k] = k > 3 ? -1 : 1;
        }
        p.suits[0].cue.charging = true;
        p.suits[0].cue.energy = 0.63F;
        for (int k = 0; k < 4; k++) if (p.suits[0].charge[k] > 0) p.suits[0].charge[k] = 0.5F + 0.1F * k;
        p.suits[1].cue.worn = 0b0100;
        p.suits[1].worn = 0b0010;
        p.suits[1].wear[1] = 0.35F;
        p.suits[3].cue.out = true;
        p.suits[2].sorties = 14;
        p.suits[2].kills = 207;
        for (float t = 0; t < 430; t += 0.5F) for (ArmoryPanel.Suit s : p.suits) s.bay.step(s.cue, t);
        p.time = 30;
        String hall = "hud.mio_icif.hangar.";
        for (ArmoryPanel.Suit s : p.suits) {
            s.state = switch (s.bay.work()) {
                case DARK -> say(hall + "dark");
                case EMPTY -> say(hall + "empty");
                case OUT -> gui("state.out", 82);
                case FAULT -> say(hall + "need_power");
                case REPAIR -> say(hall + "repair", 1) + " · " + ArmoryAdvice.clock(1720);
                case CHARGE -> say(hall + "charge", 63) + " · " + ArmoryAdvice.clock(5400);
                default -> say(hall + "ready");
            };
            s.stateColour = ArmoryPanel.colour(s.bay.work());
        }
    }

    private void common(ArmoryAdvice.Facts f) {
        ArmoryPanel.Suit s = p.suit();
        f.name = s.name;
        f.pieces = Integer.bitCount(s.there);
        f.armor = Integer.bitCount(s.there & 15);
        f.out = s.cue.out;
        f.energy = p.energy;
        f.wingmenMax = 6;
        f.cost = 1680;
        f.home = 840;
        ArmoryAdvice.No[] no = {ArmoryAdvice.wear(f), ArmoryAdvice.sortie(f), ArmoryAdvice.takeIn(f), ArmoryAdvice.first(f)};
        String card = "gui.mio_icif.armory_console.card.";
        String[] label = {say(card + "wear"), f.out ? gui("action.recall") : say(card + "deploy"), gui("action.take_in"), gui("action.first")};
        for (int i = 0; i < 4; i++) {
            p.actions[i].label = label[i];
            p.actions[i].can = no[i] == null;
            if (ArmoryLayout.action(i).has(p.mx, p.my)) {
                p.line = no[i] == null ? gui("line.cost", 1680) : say(no[i].key(), no[i].args());
                p.lineColour = no[i] == null ? ArmoryPanel.SOFT : ArmoryPanel.INK_AMBER;
            }
        }
        p.reinforce.label = say(card + "reinforce");
        if (s.cue.out) p.notes.addAll(List.of(gui("unit.state", 82, 64), gui("unit.flight", 41, "6:20"), gui("unit.kills", 3)));
        else if (s.there == 0) p.notes.addAll(ArmoryPanel.wrap(ui, gui("bay.empty"), 92));
        if (p.look >= 0) p.lookName = gui("piece." + PIECE[p.look]);
        for (int k = 0; k < 4; k++) if (s.there != 0 && (s.there >> k & 1) == 0) p.lacks.add(gui("lacks", gui("piece." + PIECE[k])));
    }

    private void scene(String name) {
        ArmoryAdvice.Facts f = new ArmoryAdvice.Facts();
        f.owner = true;
        f.wearing = 4;
        f.wingmen = 1;
        p.energy = 634_512;
        p.capacity = 2_000_000;
        p.chosen = 2;
        p.line = gui("line.work", 7, ArmoryAdvice.clock(5400));
        p.lineColour = ArmoryPanel.SOFT;
        boolean power = !name.equals("empty");
        suits(power);
        switch (name) {
            case "view" -> {
                p.first = 0;
                p.look = 1;
                p.mx = ArmoryLayout.piece(1).x() + 4;
                p.my = ArmoryLayout.piece(1).y() + 4;
            }
            case "charge" -> {
                p.chosen = 0;
                p.actions[3].down = true;
                p.first = 0;
                over(ArmoryLayout.action(0));
            }
            case "out" -> {
                p.chosen = 3;
                p.mana = 210_000;
                p.manaCapacity = 500_000;
                over(ArmoryLayout.action(0));
            }
            case "empty" -> {
                p.chosen = 5;
                p.energy = 0;
                f.owner = false;
                p.line = gui("line.unbound");
                p.lineColour = ArmoryPanel.INK_AMBER;
            }
            case "modify", "compare", "nothing" -> modify(name);
            case "settings" -> settings();
            default -> throw new IllegalArgumentException(name);
        }
        common(f);
        p.back(ui);
        for (int i = 0; i < 6; i++) if (p.suits[i].there != 0) figure(LOOK[i] + "_small", ArmoryPanel.small(i));
        if (p.page == ArmoryLayout.VIEW && p.suit().there != 0) figure(LOOK[p.chosen] + "_large", ArmoryPanel.LARGE);
        String look = LOOK[p.chosen];
        for (int c = 0; c < 6; c++) if ((p.suit().there >> c & 1) != 0) item(look + "_" + PIECE[c], ArmoryLayout.piece(c));
        if (p.page == ArmoryLayout.MODIFY) for (int c = 0; c < 6; c++) if ((p.pieces >> c & 1) != 0) {
            ArmoryLayout.Box b = ArmoryLayout.choice(c);
            item(look + "_" + PIECE[c], new ArmoryLayout.Box(b.x() + 1, b.y(), 18, 18));
        }
        p.front(ui);
        ui.text(say("block.mio_icif.producer.block_armory"), 8, 6, 1, 0xFF404040);
    }

    private void over(ArmoryLayout.Box b) {
        p.mx = b.x() + b.w() / 2.0;
        p.my = b.y() + b.h() / 2.0;
    }

    private void modify(String name) {
        p.page = ArmoryLayout.MODIFY;
        p.install.label = gui("mod.install");
        p.price = "1280 EU";
        p.none = gui("mod.none");
        if (name.equals("nothing")) {
            p.chosen = 5;
            p.install.can = false;
            return;
        }
        p.pieces = 15;
        p.piece = 1;
        p.used = 5;
        p.room = 7;
        p.capacityText = say("gui.mio_icif.station.units", 5, 7);
        p.rows.add(new Row(say("core.mio_icif.propulsion"), 0x4FC3F7, true, true));
        String[] unit = {"deflector", "self_repair", "kinetic_mesh", "phase_jump_drive", "coherence_capacitor", "entanglement_relay"};
        int[] colour = {0x7FD8F5, 0x7CFF9A, 0xFFB347, 0xE0B877, 0xFF8A66, 0xB388FF};
        for (int i = 0; i < unit.length; i++) if (texts.containsKey("module.mio_icif." + unit[i])) p.rows.add(new Row((i == 0 ? "II " : "") + say("module.mio_icif." + unit[i]), colour[i], false, true));
        p.why = say("gui.mio_icif.station.status.already_installed");
        p.install.can = false;
        if (!name.equals("compare")) return;
        p.tableNow = 1;
        p.tableColours = new int[]{0xB388FF, 0x4FC3F7};
        String[][] rows = {{"", gui("core.graviton_short"), gui("core.propulsion_short")}, {gui("core.capacity"), "—", "+90.00M"}, {gui("core.thrust"), "—", "+15%"},
            {gui("core.ceiling"), gui("core.usual"), gui("core.none_short")}, {gui("core.armor"), "+1", "+1"}, {gui("core.knockback"), "100%", "50%"},
            {gui("core.heal"), gui("core.heal_low", 20), gui("core.heal_steady", 2)}, {gui("core.anchor"), "✔", "—"}};
        p.table.addAll(List.of(rows));
        p.why = "";
        p.install.can = true;
    }

    private void settings() {
        p.page = ArmoryLayout.SETTINGS;
        String[] io = {"locked", "deposit", "open"};
        for (int i = 0; i < 3; i++) p.access[i] = gui("io." + io[i]);
        p.accessMode = 1;
        p.accessTip.addAll(ArmoryPanel.wrap(ui, gui("io.deposit.tip"), ArmoryLayout.ACCESS_TIP.w()));
        if (p.accessTip.size() > 2) System.out.println("too long: " + gui("io.deposit.tip"));
        p.upgrades.addAll(List.of(gui("upgrade_input", "2,048"), gui("upgrade_buffer", "3.00M"), gui("line.repair_rate", 40)));
        p.places.add(new Row(gui("place.hangar", gui("place.hall", 6)), 0x2F7FA8, false, false));
        p.places.add(new Row(gui("place.pods", gui("place.none")), 0x8E9498, false, false));
        p.places.add(new Row(gui("place.wingmen", "1/6"), 0x2F7FA8, false, false));
        p.owner = gui("owner", "Miophas_the_long");
        p.unbind.label = gui("unbind");
        p.unbind.can = false;
        p.unbindHint = gui("unbind.shift");
    }

    private void figure(String name, ArmoryPanel.Stand at) {
        g.setComposite(AlphaComposite.SrcOver);
        ArmoryLayout.Box b = at.box();
        g.drawImage(picture(name), b.x() * S, b.y() * S, b.w() * S, b.h() * S, null);
    }

    private void item(String name, ArmoryLayout.Box b) {
        BufferedImage i = picture("item_" + name);
        g.drawImage(i, (b.x() + 1) * S, (b.y() + 1) * S, (b.x() + 17) * S, (b.y() + 17) * S, 0, 0, i.getWidth(), i.getWidth(), null);
    }

    public static void main(String[] args) throws IOException {
        for (int i = 3; i < args.length; i++) {
            Window w = new Window(Path.of(args[0]), args[2]);
            w.scene(args[i]);
            ImageIO.write(w.image, "png", Path.of(args[1]).resolve(args[2] + "_" + args[i] + ".png").toFile());
        }
    }
}
