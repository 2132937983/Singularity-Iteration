// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.mojang.logging.LogUtils;
import com.mojang.text2speech.Narrator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.451: the squad radio for the ear: a short mechanical word, and if the player wants it the line read by the voice of the
 * operating system. The server says one thing at a time and only what is true ({@code SquadRadio}); here it only gets a sound.
 *
 * <p>0.1.11.454: or a recorded voice in place of the mechanical word, for the lines that have one ({@link RadioTalk}). What is spoken
 * so is not read as well.
 */
final class RadioVoice {
    private RadioVoice() {}

    /** Each unit has its own set: the same word, a little higher or lower. The suit itself speaks at the recorded pitch, and so does every voice. */
    private static final float[] UNIT = {1, 1.04F, 0.93F, 1.12F, 0.86F};

    /** A line with its sound: {@code body} is the entity that says it, or -1; {@code aloud}: what the operating system reads with it, or null. */
    private record Word(RadioTalk.Saying saying, int body, float pitch, @Nullable String aloud) {}
    private static final RadioTalk<Word> TALK = new RadioTalk<>();
    /** What was begun last, and the tick in which its second half comes (0: there is none). */
    @Nullable private static Word now;
    private static int then;
    /** What the sound engine of the game plays of it. */
    private static final List<SoundInstance> PLAIN = ClientState.perLevel(new ArrayList<>());
    static { ClientState.onLevelEnd(RadioVoice::clear); }

    @Nullable private static Narrator voice;
    private static boolean mute;

    static void say(Minecraft mc, WingmanCallouts.Line line) {
        WingmanCallouts.Kind kind = line.what();
        if (kind.tone == WingmanCallouts.Tone.NONE || !FcsClientConfig.wingmanCalloutSound() || mc.level == null || mc.player == null) return;
        RadioTalk.Saying spoken = FcsClientConfig.wingmanRadioVoices() ? RadioTalk.voice(kind, line.who(), line.other()) : null, saying = spoken == null ? RadioTalk.tone(kind.tone) : spoken;
        float pitch = spoken != null ? 1 : UNIT[line.who() < UNIT.length ? Math.max(0, line.who()) : 0];
        String aloud = spoken == null && FcsClientConfig.wingmanVoice() ? line.text().getString() : null;
        if (saying != null && TALK.offer(new Word(saying, line.body(), pitch, aloud), kind.weight.ordinal(), saying.ticks(), SquadClient.ticks)) hush(mc);
        tick(mc);
    }

    /** Once a tick, and as soon as a line comes. */
    static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) return;
        Word next = TALK.next(SquadClient.ticks);
        if (next != null) {
            now = next;
            PLAIN.clear();
            then = next.saying.then() == null ? 0 : SquadClient.ticks + next.saying.later();
            play(mc, next.saying.first());
            if (next.aloud != null) read(next.aloud);
        } else if (then != 0 && SquadClient.ticks >= then) {
            then = 0;
            if (now != null) play(mc, now.saying.then());
        }
    }

    private static void play(Minecraft mc, String sound) {
        float volume = FcsClientConfig.wingmanCalloutVolume();
        if (volume <= 0 || now == null) return;
        Entity body = now.body < 0 ? null : mc.level.getEntity(now.body);
        Vec3 from = body == null ? mc.gameRenderer.getMainCamera().getPosition() : body.position();
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("mio_icif", sound);
        if (Acoustics.radio(id.toString(), volume, now.pitch, from)) return;
        SoundInstance plain = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id), now.pitch, 0.5F * volume);
        PLAIN.add(plain);
        mc.getSoundManager().play(plain);
    }

    /** Whoever speaks breaks off. */
    private static void hush(Minecraft mc) {
        if (now != null) {
            Acoustics.hush("mio_icif:" + now.saying.first());
            if (now.saying.then() != null) Acoustics.hush("mio_icif:" + now.saying.then());
        }
        PLAIN.forEach(mc.getSoundManager()::stop);
        PLAIN.clear();
        now = null;
        then = 0;
    }

    private static void clear() {
        TALK.clear();
        now = null;
        then = 0;
    }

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
