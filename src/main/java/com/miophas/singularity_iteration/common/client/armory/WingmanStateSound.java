// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanTow;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * 0.1.11.450: what is heard of a Wingman besides its drive ({@link WingmanEngineSound}), as long as it lasts: the air round a suit that
 * falls with a dead drive, the line that carries another, the charge that goes over. How loud and how high each is follows what happens:
 * how fast it falls, how hard the line is pulled. The recordings are placeholders ({@code docs/design/acoustics_assets.md}, batch F).
 */
final class WingmanStateSound extends AbstractTickableSoundInstance {
    private enum Kind {
        FALL(mio_icif_sounds.WINGMAN_FALL), LINE(mio_icif_sounds.WINGMAN_LINE), CHARGE(mio_icif_sounds.WINGMAN_CHARGE);

        final Supplier<SoundEvent> sound;

        Kind(Supplier<SoundEvent> sound) { this.sound = sound; }

        /** {volume, pitch} for {@code w} now; no volume: it is not so. */
        float[] of(WingmanEntity w) {
            int does = w.tow.does();
            double fast = w.getDeltaMovement().length();
            return switch (this) {
                case FALL -> !w.anim.dead() || does == WingmanTow.HANGS ? NOT : new float[]{Mth.clamp((float) fast * 0.6F, 0, 0.9F), 0.7F + 0.4F * Mth.clamp((float) fast / 1.6F, 0, 1)};
                case LINE -> does != WingmanTow.HOLDS ? NOT : new float[]{0.25F + 0.4F * Mth.clamp((float) fast, 0, 1), 0.85F + 0.3F * Mth.clamp((float) w.getDeltaMovement().y + 0.3F, 0, 1)};
                case CHARGE -> does != WingmanTow.FEEDS ? NOT : new float[]{0.35F, 1};
            };
        }
    }

    private static final float[] NOT = {0, 1};
    /** Blocks within which one is started. */
    private static final double RANGE = 40;
    private static final Long2ObjectOpenHashMap<WingmanStateSound> PLAYING = ClientState.perLevel(new Long2ObjectOpenHashMap<>());

    private final WingmanEntity wingman;
    private final Kind kind;
    private float level;

    private WingmanStateSound(WingmanEntity wingman, Kind kind) {
        super(kind.sound.get(), SoundSource.NEUTRAL, RandomSource.create());
        this.wingman = wingman;
        this.kind = kind;
        looping = true;
        delay = 0;
        volume = 0.01F;
        pitch = kind.of(wingman)[1];
        x = wingman.getX();
        y = wingman.getY() + 1;
        z = wingman.getZ();
    }

    @Override
    public void tick() {
        if (wingman.isRemoved() || !FcsClientConfig.wingmanEngineSound()) { stop(); return; }
        x = wingman.getX();
        y = wingman.getY() + 1;
        z = wingman.getZ();
        float[] want = kind.of(wingman);
        level += (want[0] - level) * 0.3F;
        if (want[0] > 0) pitch += (want[1] - pitch) * 0.2F;
        volume = Math.max(0.001F, level * FcsClientConfig.wingmanEngineVolume());
        if (want[0] == 0 && level < 0.01F) stop();
    }

    /** Client tick. */
    static void tick(Minecraft mc) {
        PLAYING.long2ObjectEntrySet().removeIf(e -> !LoopSounds.playing(e.getValue()) || e.getValue().wingman.isRemoved() || e.getValue().wingman.level() != mc.level);
        if (!FcsClientConfig.wingmanEngineSound()) return;
        for (WingmanEntity w : WingmanFx.near(mc)) {
            if (!w.anim.dead() && w.tow.does() == WingmanTow.NONE || w.distanceToSqr(mc.player) > RANGE * RANGE) continue;
            for (Kind k : Kind.values()) {
                long key = (long) w.getId() << 2 | k.ordinal();
                if (k.of(w)[0] <= 0 || PLAYING.containsKey(key)) continue;
                WingmanStateSound sound = new WingmanStateSound(w, k);
                PLAYING.put(key, sound);
                mc.getSoundManager().play(sound);
            }
        }
    }
}
