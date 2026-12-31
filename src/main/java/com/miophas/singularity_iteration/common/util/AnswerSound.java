package com.miophas.singularity_iteration.common.util;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * 0.1.11.451: the server's answer to a key of a screen, for the player who pressed it: a sale, a save or a refusal is heard when
 * it is known, not on the click. As loud as the screen's own keys.
 */
public final class AnswerSound {
    private AnswerSound() {}

    public static void play(Player player, DeferredHolder<SoundEvent, SoundEvent> sound) {
        if (player instanceof ServerPlayer server && server.connection != null) server.playNotifySound(sound.get(), SoundSource.MASTER, 0.6F, 1.0F);
    }
}
