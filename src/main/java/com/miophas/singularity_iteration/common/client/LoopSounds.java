package com.miophas.singularity_iteration.common.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.412: the one question to ask before a looping sound is left to itself. */
public final class LoopSounds {
    private LoopSounds() {}

    /**
     * False when {@code loop} has ended or the sound engine has dropped it, so that a new one has to be started. The engine
     * drops its sounds without stopping them when the volume of their category goes to 0, when it reloads and when the world
     * changes: {@code isStopped()} stays false, and after a volume of 0 {@code SoundManager.isActive} stays true for good.
     * While the volume is 0 the answer is true: nothing can be heard, and a new sound would be dropped again at once.
     */
    public static boolean playing(@Nullable TickableSoundInstance loop) {
        if (loop == null || loop.isStopped()) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0 || mc.options.getSoundSourceVolume(loop.getSource()) <= 0
            || mc.getSoundManager().soundEngine.instanceToChannel.containsKey(loop);
    }
}
