package com.miophas.singularity_iteration.uipreview;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * The offline preview of the mod's screens. It runs as a data generator ({@code gradlew runUiPreview}): the registries and the mod are
 * loaded, the game is not started. See {@code tools/nexus/README.md}. Never shipped.
 */
@Mod("si_ui_preview")
public final class UiPreviewMod {
    public UiPreviewMod(IEventBus bus) { bus.addListener(UiPreviewMod::gather); }

    /** An argument of the data generator's command line; the Gradle plugin may hand the arguments over in a file ({@code @file}). */
    private static String argument(String name) throws java.io.IOException {
        String line = System.getProperty("sun.java.command", "");
        Matcher files = Pattern.compile("(?:^|\\s)@(\\S+)").matcher(line);
        StringBuilder all = new StringBuilder(line);
        while (files.find()) if (java.nio.file.Files.isRegularFile(Path.of(files.group(1)))) all.append(' ').append(java.nio.file.Files.readString(Path.of(files.group(1))));
        Matcher found = Pattern.compile(Pattern.quote(name) + "\\s+(\\S+)").matcher(all);
        if (!found.find()) throw new IllegalStateException(name + " is not on the command line");
        return found.group(1);
    }

    private static void gather(GatherDataEvent event) {
        int code = 1;
        try {
            PreviewRun.run(Path.of(argument("--assetsDir")), argument("--assetIndex"));
            code = 0;
        } catch (Throwable e) {
            e.printStackTrace();
        }
        System.out.flush();
        System.err.flush();
        Runtime.getRuntime().halt(code);   // nothing to generate; the data generators of the mod must not run
    }
}
