package com.miophas.singularity_iteration.common.client.settings;

import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.settings.SettingsService;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** 0.1.11.446: copy, paste and undo of a machine's settings with the usual keys, in every machine window; no item is needed. */
public final class SettingsKeys {
    private SettingsKeys() {}

    /** What the key asks for, or null. */
    static @Nullable SettingsService.Key of(int key) {
        if (Screen.isCopy(key)) return SettingsService.Key.COPY;
        if (Screen.isPaste(key)) return SettingsService.Key.PASTE;
        return key == GLFW.GLFW_KEY_Z && Screen.hasControlDown() && !Screen.hasShiftDown() && !Screen.hasAltDown() ? SettingsService.Key.UNDO : null;
    }

    /** True when the key was one of the three; the server answers with a note. */
    public static boolean pressed(int key) {
        SettingsService.Key asked = of(key);
        if (asked == null) return false;
        PacketDistributor.sendToServer(new SettingsPackets.Press(asked.ordinal()));
        return true;
    }

    /** Under the title of a window whose machine has {@code count} settings. */
    public static List<Component> tooltip(Component title, int count) {
        return List.of(title, Component.translatable("gui.mio_icif.settings.window", count).withStyle(ChatFormatting.GRAY),
            Component.translatable("gui.mio_icif.settings.keys").withStyle(ChatFormatting.DARK_GRAY));
    }
}
