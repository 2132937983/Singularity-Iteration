// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * 0.1.11.317 (Wingman review 3, T11): sounds played a few ticks later. The Wingmen of a salvo are launched in one tick and
 * their launch sounds rang as one chord while the clients show them leaving one after another; each now sounds on its own
 * salvo delay.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanSoundQueue {
    private WingmanSoundQueue() {}

    private record Pending(ServerLevel level, Vec3 at, SoundEvent sound, SoundSource source, float volume, float pitch, long due) { }

    private static final List<Pending> PENDING = new ArrayList<>();

    /** Plays {@code sound} at {@code at} after {@code delay} ticks (at once when the delay is 0). */
    public static void play(ServerLevel level, Vec3 at, SoundEvent sound, SoundSource source, float volume, float pitch, int delay) {
        if (delay <= 0) { level.playSound(null, at.x, at.y, at.z, sound, source, volume, pitch); return; }
        if (PENDING.size() < 256) PENDING.add(new Pending(level, at, sound, source, volume, pitch, level.getGameTime() + delay));
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        PENDING.removeIf(p -> {
            long now = p.level().getGameTime();
            if (now < p.due() && p.due() - now <= 100) return false;
            p.level().playSound(null, p.at().x, p.at().y, p.at().z, p.sound(), p.source(), p.volume(), p.pitch());
            return true;
        });
    }

    /** 0.1.11.320 (review 4): the queue held levels of a stopped server into the next one. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) { PENDING.clear(); }
}
