package sitest.gui;

import com.miophas.singularity_iteration.common.client.rig.Bay;
import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.rig.PowerRigs;
import com.miophas.singularity_iteration.common.client.rig.ProcessRigs;
import com.miophas.singularity_iteration.common.client.rig.Rig;
import com.miophas.singularity_iteration.common.menu.MergedSlots;
import com.miophas.singularity_iteration.common.client.screen.ReadoutPanel;
import com.miophas.singularity_iteration.common.client.screen.RunPanel;
import com.miophas.singularity_iteration.common.client.screen.SiGuiTheme;
import com.miophas.singularity_iteration.common.client.screen.VanillaFrame;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import net.minecraft.network.chat.Component;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** 0.1.11.455: pictures of the mod's windows without the game: {@code ./gradlew guiLab}. */
public final class GuiLab {
    /** The project: the task runs elsewhere, because the game's logger makes a folder where it runs. */
    static final Path ROOT = Path.of(System.getProperty("lab.root", ""));
    static final LabFont FONT = new LabFont();
    private final Path out;

    private GuiLab(Path out) { this.out = out; }

    void save(String name, BufferedImage image) throws Exception { ImageIO.write(image, "png", out.resolve(name + ".png").toFile()); }

    void eras() throws Exception {
        var g = LabGraphics.of(2 * 176 + 12, 4 * 100 + 4, 0xFF20242A);
        int k = 0;
        for (var era : Bay.Era.values()) {
            int x = 4 + k % 2 * 180, y = 4 + k / 2 * 100;
            VanillaFrame.panel(g, x, y, 176, 96);
            Bay.draw(g, era, x + 4, y + 8, 168, 84, k % 2);
            VanillaFrame.slot(g, x + 30, y + 30);
            VanillaFrame.slot(g, x + 120, y + 50);
            k++;
        }
        save("eras", g.image);
    }

    /** One machine picture of a process window: panel, room, machine, slots at (x, y, x, y ...), bolt and arrow. */
    record Shot(String name, Bay.Era era, Motion m, Consumer<Rig> art, int arrowX, int arrowY, int... slots) { }

    void process() throws Exception {
        var run = Motion.steady(3.37, true, 1, 0.62, 0.5, false);
        var half = Motion.steady(2.71, true, 0.45, 0.3, 0.2, false);
        var rest = Motion.steady(1, false, 0, 0, 0, false);
        for (var named : new Object[][] {{"run", run}, {"half", half}, {"rest", rest}}) {
            var m = (Motion) named[1];
            double hot = m == run ? 1080 : m == half ? 700 : 20;
            var shots = new Shot[] {
                new Shot("mill", Bay.Era.ELECTRIC, m, r -> ProcessRigs.mill(r, m, ProcessRigs.ROCK), 120, 67, 73, 19, 148, 66),
                new Shot("cyclone", Bay.Era.AUTOMATION, m, r -> ProcessRigs.cycloneMill(r, m, m.drive, 0xFFC8A078), 106, 40, 71, 19, 133, 70),
                new Shot("press", Bay.Era.ELECTRIC, m, r -> ProcessRigs.press(r, m), 122, 58, 80, 57, 150, 57),
                new Shot("press2", Bay.Era.AUTOMATION, m, r -> ProcessRigs.accumulatorPress(r, m, 0.7, 0.5), 122, 58, 80, 57, 150, 57),
                new Shot("screw", Bay.Era.ELECTRIC, m, r -> ProcessRigs.screw(r, m, 0xFFB98A4E), 119, 50, 58, 19, 148, 49),
                new Shot("oven", Bay.Era.ELECTRIC, m, r -> ProcessRigs.oven(r, m, hot), 122, 51, 75, 50, 150, 50),
                new Shot("induction", Bay.Era.AUTOMATION, m, r -> ProcessRigs.induction(r, m, hot, m.on), 118, 47, 63, 19, 91, 19, 146, 46, 146, 70),
                new Shot("saw", Bay.Era.AUTOMATION, m, r -> ProcessRigs.saw(r, m, m == half ? 8 : 5, 0xFF8FA0AA), 120, 59, 88, 58, 34, 26, 150, 58),
                new Shot("roll", Bay.Era.ELECTRIC, m, r -> ProcessRigs.former(r, m, "ROLLING", false, 0xFFB9C3C9), 121, 54, 36, 52, 150, 52),
                new Shot("cut", Bay.Era.ELECTRIC, m, r -> ProcessRigs.former(r, m, "CUTTING", false, 0xFFB9C3C9), 121, 54, 36, 52, 150, 52),
                new Shot("extrude", Bay.Era.AUTOMATION, m, r -> ProcessRigs.former(r, m, "EXTRUDING", true, 0xFFD08A52), 121, 54, 36, 52, 150, 52),
                new Shot("shredder", Bay.Era.ELECTRIC, m, r -> ProcessRigs.shredder(r, m, 0.5), 118, 75, 74, 19, 148, 74),
                new Shot("washer", Bay.Era.ELECTRIC, m, r -> ProcessRigs.washer(r, m, 0.6, 0xFF9A8C7A), 118, 44, 78, 19, 150, 23, 150, 43, 150, 63, 11, 18, 11, 37),
                new Shot("can", Bay.Era.AUTOMATION, m, r -> ProcessRigs.cannery(r, m, m == half ? 3 : 0, 0xFFC98F52, true, true), 100, 56, 80, 54, 80, 20, 126, 55),
                new Shot("centrifuge", Bay.Era.AUTOMATION, m, r -> ProcessRigs.centrifuge(r, m, m.drive, hot), 118, 44, 72, 19, 150, 23, 150, 43, 150, 63)};
            sheet("process-" + named[0], 3, shots);
        }
    }

    /** A whole window as the game shows it (without the item pictures): title, room, figures, inventory, upgrade dock. */
    record Window(String title, Bay.Era era, Motion m, Consumer<Rig> art, int arrowX, int arrowY, RunReport run, String head, String side, int sideColour, String[] lines, int... slots) { }

    void window(LabGraphics g, int x, int y, Window w) {
        VanillaFrame.panel(g, x - 24, y + 4, 26, 82);
        for (int k = 0; k < 4; k++) VanillaFrame.slot(g, x - 22, y + 7 + k * 18);
        VanillaFrame.panel(g, x, y, 176, 240);
        g.drawString(FONT, w.title, x + 8, y + 5, 0x404040, false);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        var canvas = Bay.canvas(w.era, 4, 15, 168, 84, w.m.drive);
        w.art.accept(new Rig(canvas));
        canvas.draw(g);
        for (int i = 0; i < w.slots.length; i += 2) VanillaFrame.slot(g, w.slots[i] - 1, w.slots[i + 1] - 1);
        VanillaFrame.slot(g, 10, 73);
        VanillaFrame.bolt(g, 14, 60, 0.7);
        VanillaFrame.arrow(g, w.arrowX, w.arrowY, w.m.work);
        g.pose().pushPose(); g.pose().translate(8, 100, 0); g.pose().scale(2, 2, 1);
        g.drawString(FONT, w.head, 0, 0, SiGuiTheme.INK, false);
        g.pose().popPose();
        g.drawString(FONT, w.side, 168 - FONT.width(w.side), 104, w.sideColour, false);
        RunPanel.meter(g, FONT, 8, 117, 160, w.m.on ? RunPanel.share(w.run) : 0, w.m.warm, w.run);
        int ty = 128;
        for (int k = 0; k <= w.lines.length; k++, ty += 10) {
            var line = k < w.lines.length ? Component.literal(w.lines[k]) : RunPanel.line(w.run, FONT, 160);
            if (line != null) g.drawString(FONT, line, 8, ty, k == 0 ? ReadoutPanel.TEXT : ReadoutPanel.MUTED, false);
        }
        for (int r = 0; r < 4; r++) for (int c = 0; c < 9; c++) VanillaFrame.slot(g, 7 + c * 18, r < 3 ? 157 + r * 18 : 215);
        g.pose().popPose();
    }

    void windows() throws Exception {
        LabLang.use("zh_cn");
        var g = LabGraphics.of(3 * 206 + 10, 250, 0xFF20242A);
        var run = Motion.steady(3.37, true, 1, 0.62, 0.6, false);
        var low = Motion.steady(2.71, true, 0.45, 0.3, 0.2, false);
        window(g, 28, 5, new Window("打粉机", Bay.Era.ELECTRIC, run, r -> ProcessRigs.mill(r, run, 0xFFB08A74), 120, 67,
            new RunReport(RunReport.Kind.USES, 16, 16, 1, 0.62, 2.4, 300, 57.6, 0.6, 0.15, 812, 243_600, 0, new byte[0]), "运转中", "62%", SiGuiTheme.INK, new String[] {"铁矿石 · 功指数 12.7"}, 73, 19, 148, 66));
        window(g, 234, 5, new Window("热能离心机", Bay.Era.AUTOMATION, low, r -> ProcessRigs.centrifuge(r, low, 0.45, 900), 118, 44,
            new RunReport(RunReport.Kind.USES, 96, 43.2, 0.45, 0.3, 21.5, 4_800, 5.4, 0.2, 0.05, 40, 192_000, 0, true, new byte[0]), "转速 6750 rpm", "30%", SiGuiTheme.INK, new String[] {"热量 2,400 / 需要 1,500 HU", "离心力约 7,600 g"}, 72, 19, 150, 23, 150, 43, 150, 63));
        window(g, 440, 5, new Window("电炉", Bay.Era.ELECTRIC, run, r -> ProcessRigs.oven(r, run, 1080), 122, 51,
            new RunReport(RunReport.Kind.USES, 9.6, 9.6, 1, 0.62, 1.1, 280, 23, 1, 0.25, 64, 17_900, 0, new byte[0]), "炉衬 1080 °C", "62%", SiGuiTheme.INK, new String[] {"炉衬加成 +20%"}, 75, 50, 150, 50));
        save("windows", g.image);
    }

    void sheet(String name, int columns, Shot... shots) throws Exception {
        int rows = (shots.length + columns - 1) / columns;
        var g = LabGraphics.of(4 + columns * 180, 4 + rows * 104, 0xFF20242A);
        for (int k = 0; k < shots.length; k++) {
            var s = shots[k];
            int x = 4 + k % columns * 180, y = 4 + k / columns * 104;
            VanillaFrame.panel(g, x, y, 176, 102);
            g.pose().pushPose();
            g.pose().translate(x, y - 1, 0);
            var canvas = Bay.canvas(s.era, 4, 15, 168, 84, s.m.drive);
            s.art.accept(new Rig(canvas));
            canvas.draw(g);
            for (int i = 0; i < s.slots.length; i += 2) VanillaFrame.slot(g, s.slots[i] - 1, s.slots[i + 1] - 1);
            VanillaFrame.slot(g, 10, 73);
            VanillaFrame.bolt(g, 14, 60, 0.7);
            VanillaFrame.arrow(g, s.arrowX, s.arrowY, s.m.work);
            g.drawString(FONT, s.name, 8, 6, 0x404040, false);
            g.pose().popPose();
        }
        save(name, g.image);
    }

    /** The machines that make power: the lower room of their windows. */
    record Plant(String name, Bay.Era era, int height, Motion m, Consumer<Rig> art, int... slots) { }

    void power() throws Exception {
        var full = Motion.steady(3.37, true, 1, 0, 0.6, false);
        var half = Motion.steady(2.71, true, 0.5, 0, 0.2, false);
        var rest = Motion.steady(4, false, 0, 0, 0, false);
        String[] names = {"run", "half", "rest"};
        int at = 0;
        for (var m : new Motion[] {full, half, rest}) {
            boolean on = m.on, all = m == full;
            double hot = all ? 1 : on ? 0.55 : 0;
            plants("power-" + names[at++], 4,
                new Plant("turbine", Bay.Era.PLANT, 64, m, r -> PowerRigs.turbine(r, m, 160 + 280 * hot, 0.7, on, all, on && !all), 10, 17, 10, 47, 150, 58),
                new Plant("boiler", Bay.Era.PLANT, 64, m, r -> PowerRigs.boiler(r, m, 0.7, 20 + 400 * hot, on, on, on, all ? 2 : 1, 0.3)),
                new Plant("condenser", Bay.Era.PLANT, 64, m, r -> PowerRigs.condenser(r, m, 0.6, 0.5, all ? 4 : 2, 0.6), 35, 18, 55, 18, 75, 18, 95, 18, 138, 18, 138, 44, 10, 58),
                new Plant("repress", Bay.Era.PLANT, 64, m, r -> PowerRigs.repressurizer(r, m, 0.7, 0.4, 120 + 300 * hot, on, true)),
                new Plant("steamwheel", Bay.Era.PLANT, 64, m, r -> PowerRigs.steamWheel(r, m, 0.7, PowerRigs.vapour(160 + 200 * hot), true, all, 0.5, on && !all), 57, 29),
                new Plant("stirling", Bay.Era.PLANT, 64, m, r -> PowerRigs.stirling(r, m, 20 + 630 * hot, 60, all, on)),
                new Plant("stirling-ku", Bay.Era.PLANT, 64, m, r -> PowerRigs.stirlingKinetic(r, m, 20 + 630 * hot, 60, 0.7, 0.3, on), 10, 17, 30, 17, 10, 57, 30, 57),
                new Plant("shaft", Bay.Era.PLANT, 64, m, r -> PowerRigs.shaftSet(r, m, on, false)),
                new Plant("turbo", Bay.Era.PLANT, 64, m, r -> PowerRigs.shaftSet(r, m, on, true)),
                new Plant("hydro", Bay.Era.FIELD, 64, m, r -> PowerRigs.hydro(r, m, 0.6, all, on, hot), 10, 17, 146, 58),
                new Plant("wheel", Bay.Era.FIELD, 64, m, r -> PowerRigs.waterwheel(r, m, 37, 45), 29, 37),
                new Plant("windmill", Bay.Era.FIELD, 64, m, r -> { PowerRigs.windmill(r, m, 20, 28, 12, 57, true, false); PowerRigs.windmill(r, m, 60, 36, 18, 74, true, true); }, 12, 58, 52, 28),
                new Plant("geo", Bay.Era.FORGE, 64, m, r -> PowerRigs.geothermal(r, m, 0.7, all, on), 10, 17, 10, 47, 150, 57),
                new Plant("incinerator", Bay.Era.FORGE, 64, m, r -> PowerRigs.incinerator(r, m, 1000 * hot, on, 0.5), 26, 56),
                new Plant("experience", Bay.Era.AUTOMATION, 64, m, r -> PowerRigs.orbs(r, m, all ? 1 : 0.3)),
                new Plant("rtg", Bay.Era.PLANT, 64, m, r -> PowerRigs.isotope(r, m, on ? all ? 6 : 3 : 0, 20 + 500 * hot, true), 14, 22, 33, 22, 52, 22, 14, 42, 33, 42, 52, 42),
                new Plant("geomag", Bay.Era.AUTOMATION, 64, m, r -> PowerRigs.magnetograph(r, m, hot), 145, 58),
                new Plant("engine", Bay.Era.PLANT, 64, m, r -> PowerRigs.engine(r, m, all ? 6 : 4, 0.6, 0xFFC9A227, on, 520 * hot, 85 * hot, 1500 * hot), 10, 17, 10, 47, 150, 58),
                new Plant("coal", Bay.Era.FORGE, 94, m, r -> PowerRigs.coal(r, m, hot, 900 * hot, on, false), 15, 33, 15, 88));
        }
    }

    void plants(String name, int columns, Plant... shots) throws Exception {
        int rows = (shots.length + columns - 1) / columns;
        var g = LabGraphics.of(4 + columns * 180, 4 + rows * 84 + 32, 0xFF20242A);
        for (int k = 0; k < shots.length; k++) {
            var s = shots[k];
            int x = 4 + k % columns * 180, y = 4 + k / columns * 84;
            VanillaFrame.panel(g, x, y, 176, s.height + 18);
            g.pose().pushPose();
            g.pose().translate(x, y - 1, 0);
            var canvas = Bay.canvas(s.era, 4, 15, 168, s.height, s.m.drive);
            s.art.accept(new Rig(canvas));
            canvas.draw(g);
            for (int i = 0; i < s.slots.length; i += 2) VanillaFrame.slot(g, s.slots[i] - 1, s.slots[i + 1] - 1);
            g.drawString(FONT, s.name, 8, 6, 0x404040, false);
            g.pose().popPose();
        }
        save(name, g.image);
    }

    /** The windows themselves, drawn by their own classes ({@link LabScreen}); returns how many could not be shown. */
    int real(String name, String language, int columns, java.util.List<Scenes.Scene> scenes) throws Exception {
        LabLang.use(language);
        int failed = 0, cw = 0, ch = 0;
        for (var s : scenes) { cw = Math.max(cw, s.w() + 32); ch = Math.max(ch, s.h() + 8); }
        int rows = (scenes.size() + columns - 1) / columns;
        var g = LabGraphics.of(columns * cw + 6, rows * ch + 4, 0xFF20242A);
        for (int k = 0; k < scenes.size(); k++) {
            var s = scenes.get(k);
            int x = 30 + k % columns * cw, y = 5 + k / columns * ch;
            try {
                s.open().draw(g, x, y, 9, -50, -50);
            } catch (Throwable e) {
                Throwable cause = e;
                while (cause.getCause() != null) cause = cause.getCause();
                failed++;
                System.out.println("[lab] not shown: " + s.name() + ": " + cause);
                for (int i = 0; i < Math.min(7, cause.getStackTrace().length); i++) System.out.println("[lab]     " + cause.getStackTrace()[i]);
                g.drawString(FONT, s.name() + ": " + cause.getClass().getSimpleName(), x + 4, y + 110, 0xFFE0A0A0, false);
            }
        }
        save(name + "-" + language, g.image);
        Files.writeString(out.resolve(name + "-" + language + ".json"), "[" + cw * LabGraphics.S + ", " + ch * LabGraphics.S + "]");
        return failed;
    }

    /** The grid control centre ({@link GridLab}). */
    void grid(String language) throws Exception {
        LabLang.use(language);
        var shots = GridLab.shots();
        var g = LabGraphics.of(2 * 488 + 8, (shots.size() + 1) / 2 * 278 + 8, 0xFF20242A);
        LabGraphics.now = g;
        for (int k = 0; k < shots.size(); k++) GridLab.draw(g, 8 + k % 2 * 488, 8 + k / 2 * 278, shots.get(k));
        save("grid-" + language, g.image);
        Files.writeString(out.resolve("grid-" + language + ".json"), "[" + 488 * LabGraphics.S + ", " + 278 * LabGraphics.S + "]");
    }

    /**
     * How long a whole window takes to draw, everything worked out but no pixel stored (a canvas of one pixel): the CPU time of a
     * frame without what the graphics card does. Prints the mean of 300 frames after 300 to warm up.
     */
    void bench() throws Exception {
        LabLang.use("zh_cn");
        var all = new java.util.ArrayList<>(Scenes.power());
        all.addAll(Scenes.others());
        double sum = 0, most = 0;
        String slowest = "";
        int n = 0;
        for (var s : all) {
            try {
                var screen = s.open();
                screen.draw(LabGraphics.of(1, 1, 0), 0, 0, 30, -50, -50);
                long started = System.nanoTime();
                for (int i = 0; i < 300; i++) screen.draw(LabGraphics.of(1, 1, 0), 0, 0, 0, -50, -50);
                double micros = (System.nanoTime() - started) / 300 / 1000.0;
                sum += micros;
                n++;
                if (micros > most) { most = micros; slowest = s.name(); }
            } catch (Exception | LinkageError ignored) { }   // a window that needs item stacks
        }
        System.out.printf(java.util.Locale.ROOT, "[lab] bench: %d windows, %.0f us a frame on average, %.0f us the slowest (%s)%n", n, sum / n, most, slowest);
    }

    public static void main(String[] args) throws Exception {
        var out = Path.of(args[0]);
        Files.createDirectories(out);
        var lab = new GuiLab(out);
        String only = args.length > 1 ? args[1] : "";
        if (only.equals("bench")) { lab.bench(); return; }
        if (only.startsWith("=")) {     // =name: that one window, in every language asked for
            var all = new java.util.ArrayList<>(Scenes.power());
            all.addAll(Scenes.others());
            all.removeIf(s -> !s.name().equals(only.substring(1)));
            for (String language : args.length > 2 && !args[2].isEmpty() ? args[2].split(",") : new String[] {"zh_cn"}) lab.real(only.substring(1), language, 1, all);
            return;
        }
        if ("eras".contains(only)) lab.eras();
        if ("process".contains(only)) lab.process();
        if ("windows".contains(only)) lab.windows();
        if ("power".contains(only)) lab.power();
        for (String language : args.length > 2 && !args[2].isEmpty() ? args[2].split(",") : new String[] {"zh_cn"}) {
            if ("real-power".contains(only)) lab.real("real-power", language, 6, Scenes.power());
            if ("grid".contains(only)) lab.grid(language);
            if ("real-others".contains(only)) lab.real("real-others", language, 7, Scenes.others());
        }
        System.out.println(out.toAbsolutePath());
    }
}
