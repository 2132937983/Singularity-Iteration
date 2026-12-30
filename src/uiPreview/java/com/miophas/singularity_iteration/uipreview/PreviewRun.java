package com.miophas.singularity_iteration.uipreview;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.Screen;

/**
 * Draws the scenes that were asked for into {@code build/ui-preview/<out>/<language>/<size>/<menu>.<state>.png} and writes what
 * {@link Audit} finds to {@code report.json}. Arguments, separated by blanks:
 * {@code only=<regular expression over menu.state> lang=zh_cn,en_us|all size=854x480@2,... out=<folder> pictures=no hover=<x>,<y>
 * check=only|yes} ({@link Checks} before the pictures, or alone) {@code problem=<cause>} (what every machine is told)
 */
final class PreviewRun {
    private PreviewRun() {}

    record Size(int width, int height, int scale) {
        static Size of(String text) {
            String[] part = text.split("[x@]");
            return new Size(Integer.parseInt(part[0]), Integer.parseInt(part[1]), Integer.parseInt(part[2]));
        }
        @Override public String toString() { return width + "x" + height + "@" + scale; }
    }

    static void run(Path assets, String index) throws Exception {
        Map<String, String> wanted = new HashMap<>(Map.of("only", ".*", "lang", "zh_cn", "size", "854x480@2", "out", "now", "pictures", "yes", "hover", "-1000,-1000"));
        for (String part : System.getProperty("si.preview.args", "").trim().split("\\s+")) if (part.contains("=")) wanted.put(part.substring(0, part.indexOf('=')), part.substring(part.indexOf('=') + 1));
        Path project = Path.of(System.getProperty("si.preview.root", ".")), out = project.resolve("build/ui-preview").resolve(wanted.get("out"));
        Stage stage = new Stage(project.resolve("build/ui-preview/work"), assets, index);
        Scenes scenes = new Scenes(project.resolve("tools/nexus/scenes.json"), stage);
        scenes.find(stage);
        if (wanted.get("problem") != null) Scenes.everywhere = com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause.valueOf(wanted.get("problem"));
        if (!scenes.homeless().isEmpty()) System.out.println("stage: no block opens " + scenes.homeless());
        if (wanted.get("check") != null) {
            java.util.List<String> table = new java.util.ArrayList<>(), data = new java.util.ArrayList<>(), wrong;
            Checks checks = new Checks(stage, project);
            wrong = checks.run(table, data);
            Files.createDirectories(out);
            Files.write(out.resolve("tooltips.tsv"), checks.tooltips());
            Files.createDirectories(out);
            Files.write(out.resolve("settings.tsv"), table);
            Files.write(out.resolve("specs.tsv"), data);
            Files.write(out.resolve("wrong.txt"), wrong);
            for (String line : wrong.subList(0, Math.min(60, wrong.size()))) System.out.println("audit " + line);
            if (wanted.get("check").equals("only")) { stage.close(); return; }
        }
        Pattern only = Pattern.compile(wanted.get("only"));
        List<Scenes.Scene> chosen = scenes.all().stream().filter(s -> only.matcher(s.menu() + "." + s.state()).find()).toList();
        String[] mouse = wanted.get("hover").split(",");
        JsonArray report = new JsonArray();
        int drawn = 0, failed = 0;
        long start = System.nanoTime();
        for (String language : wanted.get("lang").equals("all") ? new String[] {"zh_cn", "en_us", "ja_jp", "ru_ru"} : wanted.get("lang").split(",")) {
            stage.language(language);
            for (String text : wanted.get("size").split(",")) {
                Size size = Size.of(text);
                stage.size(size.width, size.height, size.scale);
                for (Scenes.Scene scene : chosen) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("scene", scene.menu() + "." + scene.state());
                    entry.addProperty("language", language);
                    entry.addProperty("size", size.toString());
                    try {
                        Screen screen = scenes.open(stage, scene);
                        entry.addProperty("screen", screen.getClass().getSimpleName());
                        entry.addProperty("controls", Audit.controls(screen));
                        List<RecordingFont.Line> lines = Shot.draw(stage, screen, Integer.parseInt(mouse[0]), Integer.parseInt(mouse[1]));
                        try (NativeImage picture = Shot.picture(stage)) {
                            JsonArray found = new JsonArray();
                            for (Audit.Finding finding : Audit.of(screen, lines, picture, stage.window.getGuiScale())) {
                                JsonObject one = new JsonObject();
                                one.addProperty("kind", finding.kind());
                                one.addProperty("text", finding.text());
                                one.addProperty("detail", finding.detail());
                                found.add(one);
                            }
                            entry.add("findings", found);
                            if (!wanted.get("pictures").equals("no")) {
                                Path file = out.resolve(language).resolve(size.toString()).resolve(scene.menu() + "." + scene.state() + ".png");
                                Files.createDirectories(file.getParent());
                                picture.writeToFile(file);
                            }
                        }
                        drawn++;
                    } catch (Throwable e) {
                        failed++;
                        StackTraceElement where = e.getStackTrace().length > 0 ? e.getStackTrace()[0] : null;
                        entry.addProperty("failure", e + " at " + where);
                        System.out.println("shot " + scene.menu() + "." + scene.state() + " " + language + " failed: " + e);
                        Throwable root = e;
                        while (root.getCause() != null) root = root.getCause();
                        if (root != e) System.out.println("shot      because of " + root);
                        for (int i = 0; i < Math.min(8, root.getStackTrace().length); i++) System.out.println("shot      " + root.getStackTrace()[i]);
                    }
                    report.add(entry);
                }
            }
        }
        Files.createDirectories(out);
        Files.writeString(out.resolve("report.json"), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(report));
        System.out.printf("done: %d drawn, %d failed in %.1f s, %s%n", drawn, failed, (System.nanoTime() - start) / 1e9, out);
        stage.close();
    }
}
