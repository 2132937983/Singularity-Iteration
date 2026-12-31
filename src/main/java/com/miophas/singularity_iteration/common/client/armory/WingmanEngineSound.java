// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.WingmanTow;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import com.miophas.singularity_iteration.common.armory.WingmanPoise;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.65 (hit feel and constructivist FX phase Q4): the engine of a flying Wingman, a looping turbine drone at the suit
 * that rises with its speed (louder and higher; a boost kicks it up), fades out on the ground and stops when the Wingman is
 * gone. One loop per Wingman within {@link #RANGE} blocks; client option {@code wingman_engine_sound}. Before, a Wingman
 * flew in silence between its boost and lock-on chirps. 0.1.11.129 (armour and flight overhaul E6): the field hum of an
 * electromagnetic drive ({@code suit.em_hum}) instead of the turbine.
 */
public final class WingmanEngineSound extends AbstractTickableSoundInstance {
    /** Blocks within which a Wingman's engine plays. */
    static final double RANGE = 48;
    private static final Int2ObjectOpenHashMap<WingmanEngineSound> PLAYING = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    private final WingmanEntity wingman;
    private float level;
    private int boosts = Integer.MIN_VALUE, boostAge = 100;

    private WingmanEngineSound(WingmanEntity wingman) {
        super(mio_icif_sounds.WINGMAN_DRIVE.get(), SoundSource.NEUTRAL, RandomSource.create());
        this.wingman = wingman;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01F;
        this.pitch = 0.8F;
        this.x = wingman.getX();
        this.y = wingman.getY() + 0.5;
        this.z = wingman.getZ();
    }

    private Vec3 lastVelocity;
    /** The pitch before the Doppler shift. */
    private float tone = 0.8F;
    private int thumpAt = -100;

    @Override
    public void tick() {
        if (wingman.isRemoved() || !wingman.isAlive() || !FcsClientConfig.wingmanEngineSound()) {
            stop();
            return;
        }
        x = wingman.getX();
        y = wingman.getY() + 0.5;
        z = wingman.getZ();
        if (boosts != Integer.MIN_VALUE && wingman.boostCount() != boosts) boostAge = 0;
        boosts = wingman.boostCount();
        boostAge++;
        boolean dead = wingman.anim.dead();      // 0.1.11.450: shot down, it runs down; it was heard at full power all the way to the ground
        float[] want = WingmanPoise.engineMix((float) wingman.getDeltaMovement().length(), boostAge, dead || wingman.landed() || wingman.onFoot());   // 0.1.11.322 (C10): no hum on foot
        // 0.1.11.323 (escort B6): the engine works harder while it speeds up or turns, and a hard brake thumps
        Vec3 v = wingman.getDeltaMovement();
        float acc = lastVelocity == null ? 0 : (float) v.subtract(lastVelocity).length();
        if (lastVelocity != null && !dead && !wingman.landed() && lastVelocity.length() - v.length() > WingmanPoise.BRAKE_THUMP
            && wingman.tickCount - thumpAt > 10) {
            thumpAt = wingman.tickCount;
            wingman.level().playLocalSound(x, y, z, mio_icif_sounds.THRUSTER_LAND.get(),
                SoundSource.NEUTRAL, 0.35F * FcsClientConfig.wingmanEngineVolume(), 1.3F, false);
        }
        lastVelocity = v;
        float[] gain = want[0] == 0 ? new float[]{0, 0} : WingmanPoise.engineAccel(acc);
        want = new float[]{Math.min(1F, want[0] + gain[0]), want[1] + gain[1]};
        want = WingmanPoise.engineWorn(want, wingman.anim.thrust(1), (float) wingman.frame.parts().wear(Frame.Part.CORE), wingman.tow.does() == WingmanTow.HOLDS || wingman.tow.does() == WingmanTow.ARMS ? 1 : 0, wingman.tickCount);
        level += (want[0] - level) * (dead ? 0.07F : 0.25F);
        volume = Math.max(0.001F, level * FcsClientConfig.wingmanEngineVolume());
        tone += ((dead ? 0.42F : want[1]) - tone) * (dead ? 0.06F : 0.3F);
        pitch = tone * heard(v);
        if (want[0] == 0 && level < 0.01F) stop();   // on the ground: silent until it takes off again
    }

    /** Higher while it comes nearer, lower when it has passed. */
    private float heard(Vec3 v) {
        var ear = Minecraft.getInstance().getCameraEntity();
        if (ear == null) return 1;
        Vec3 way = ear.getEyePosition().subtract(x, y, z);
        double far = way.length();
        return far < 1.5 ? 1 : WingmanPoise.doppler(v.subtract(ear.getDeltaMovement()).dot(way) / far * Math.min(1, (far - 1.5) / 4));
    }

    /** Client tick: starts the engine of each flying Wingman near the player that has none. */
    public static void tick(Minecraft mc) {
        if (mc.level != null && mc.player != null) WingmanStateSound.tick(mc);
        // 0.1.11.307 (audit S13): a sound the engine dropped (logout, world change) never stops itself: let it go too,
        // else it keeps the old world and mutes a new Wingman with the same entity id
        PLAYING.int2ObjectEntrySet().removeIf(e -> !LoopSounds.playing(e.getValue()) || e.getValue().wingman.isRemoved()
            || e.getValue().wingman.level() != mc.level);
        if (mc.level == null || mc.player == null || !FcsClientConfig.wingmanEngineSound()) return;
        for (WingmanEntity w : mc.level.getEntitiesOfClass(WingmanEntity.class, mc.player.getBoundingBox().inflate(RANGE))) {
            if (w.landed() || w.onFoot() || w.anim.dead() || PLAYING.containsKey(w.getId())) continue;   // 0.1.11.322 (C10)
            WingmanEngineSound sound = new WingmanEngineSound(w);
            PLAYING.put(w.getId(), sound);
            mc.getSoundManager().play(sound);
        }
    }
}
