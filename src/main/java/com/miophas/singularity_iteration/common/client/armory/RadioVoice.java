// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.logging.LogUtils;
import com.mojang.text2speech.Narrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.451: the squad radio for the ear: a short mechanical word, and if the player wants it the line read by the voice of the
 * operating system. The server says one thing at a time and only what is true ({@code SquadRadio}); here it only gets a sound.
 */
final class RadioVoice {
    private RadioVoice() {}

    /** Each unit has its own set: the same word, a little higher or lower. The suit itself speaks at the recorded pitch. */
    private static final float[] UNIT = {1, 1.04F, 0.93F, 1.12F, 0.86F};

    @Nullable private static Narrator voice;
    private static boolean mute;

    static void say(Minecraft mc, WingmanCallouts.Line line) {
        WingmanCallouts.Tone tone = line.tone();
        if (tone == WingmanCallouts.Tone.NONE || !FcsClientConfig.wingmanCalloutSound() || mc.level == null || mc.player == null) return;
        float volume = FcsClientConfig.wingmanCalloutVolume(), pitch = UNIT[line.who() < UNIT.length ? Math.max(0, line.who()) : 0];
        if (volume > 0) {
            Entity body = line.body() < 0 ? null : mc.level.getEntity(line.body());
            Vec3 from = body == null ? mc.gameRenderer.getMainCamera().getPosition() : body.position();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mio_icif", "tac." + tone.name().toLowerCase(java.util.Locale.ROOT));
            if (!Acoustics.radio(id.toString(), volume, pitch, from))
                BuiltInRegistries.SOUND_EVENT.getHolder(id).ifPresent(sound -> mc.getSoundManager().play(plain(sound, pitch, volume)));
        }
        if (FcsClientConfig.wingmanVoice()) read(line.text().getString());
    }

    private static SimpleSoundInstance plain(Holder<SoundEvent> sound, float pitch, float volume) { return SimpleSoundInstance.forUI(sound.value(), pitch, 0.5F * volume); }

    /** The voice of the operating system. It has its own volume; without one nothing is read. */
    private static void read(String text) {
        if (mute) return;
        try {
            if (voice == null) voice = Narrator.getNarrator();
            if (voice.active()) voice.say(text, false);
        } catch (Throwable broken) {     // it is native code of another vendor
            mute = true;
            LogUtils.getLogger().warn("The voice of the operating system cannot read the squad radio", broken);
        }
    }
}
