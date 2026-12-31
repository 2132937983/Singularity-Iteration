package com.miophas.singularity_iteration.common.client.screen;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.451: the one way a screen makes a sound. A sound belongs to one movement of the finger or to one answer of the
 * server: the same sound does not start twice within {@link #GAP} milliseconds, and the steps of a slider or a wheel tick
 * at most twelve times a second.
 */
@OnlyIn(Dist.CLIENT)
public final class UiSound {
    private UiSound() {}

    /** As loud as a key ({@link #KEY}), and for what happens less often ({@link #EVENT}). */
    public static final float KEY = 0.55F, EVENT = 0.65F;
    private static final long GAP = 40, STEP_GAP = 85;
    private static @Nullable DeferredHolder<SoundEvent, SoundEvent> last;
    private static long lastAt, stepAt;

    /** The sound of a key; null is silent. */
    public static void play(@Nullable DeferredHolder<SoundEvent, SoundEvent> sound) { play(sound, 1.0F, KEY); }

    public static void play(@Nullable DeferredHolder<SoundEvent, SoundEvent> sound, float pitch, float volume) {
        if (sound == null) return;
        long now = Util.getMillis();
        if (sound == last && now - lastAt < GAP) return;
        last = sound;
        lastAt = now;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound.get(), pitch, volume));
    }

    /** A value went one step on (wheel, slider). */
    public static void step() {
        long now = Util.getMillis();
        if (now - stepAt < STEP_GAP) return;
        stepAt = now;
        play(mio_icif_sounds.UI_SLIDER);
    }
}
