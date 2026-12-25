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

    /** An argument of the data generator's command line. */
    private static String argument(String name) {
        Matcher found = Pattern.compile(Pattern.quote(name) + " (\\S+)").matcher(System.getProperty("sun.java.command", ""));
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
