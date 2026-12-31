package com.miophas.singularity_iteration.common.client.suit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.455: what a drawing asks of the running client: the font, the GUI scale and the clock. A picture made without the game brings its own. */
@OnlyIn(Dist.CLIENT)
public final class Desk {
    private Desk() { }

    private static @Nullable Font stand;
    private static double standScale = 2;
    private static long standTicks;

    /** For the GUI lab only: the values of a picture that no client draws. */
    public static void stage(Font font, double scale, long ticks) {
        stand = font;
        standScale = scale;
        standTicks = ticks;
    }

    public static Font font() { return stand != null ? stand : Minecraft.getInstance().font; }

    public static double scale() { return stand != null ? standScale : Minecraft.getInstance().getWindow().getGuiScale(); }

    /** The game time of the client's world in ticks, 0 without a world. */
    public static long ticks() {
        if (stand != null) return standTicks;
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : level.getGameTime();
    }
}
