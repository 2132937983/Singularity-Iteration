// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.467: how a piece sounds on its way and while it closes, by what holds it together. What has an engine is heard from afar and
 * hits home; fine material closes in many small quick steps; what a field carries gives one clean beat for each part that matters;
 * what comes as one point makes one dull sound and is silent otherwise. The steady voice under it is that of the suit itself
 * ({@link ArmoryClientEffects#report}).
 */
enum PieceVoice {
    CARRIER(3, note(mio_icif_sounds.ARMORY_LAUNCH, 1, 1), note(mio_icif_sounds.ARMORY_FLYBY, 0.8F, 1), note(mio_icif_sounds.ARMORY_BRAKE, 1, 1),
        note(mio_icif_sounds.POWER_FOLD, 0.7F, 1.05F), note(mio_icif_sounds.ARMORY_LOCK, 0.42F, 1.12F), note(mio_icif_sounds.ARMORY_LOCK, 0.7F, 0.96F),
        note(mio_icif_sounds.ARMORY_LATCH, 0.95F, 0.82F), note(mio_icif_sounds.ARMORY_HISS, 0.6F, 1)),
    NANO(1, note(mio_icif_sounds.ARMORY_LAUNCH, 0.7F, 1.16F), note(mio_icif_sounds.ARMORY_FLYBY, 0.6F, 1.14F), note(mio_icif_sounds.ARMORY_BRAKE, 0.65F, 1.15F),
        note(mio_icif_sounds.NANO_MESH_ON, 0.4F, 1.1F), note(mio_icif_sounds.ARMORY_LOCK, 0.22F, 1.62F), note(mio_icif_sounds.ARMORY_LOCK, 0.32F, 1.4F),
        note(mio_icif_sounds.ARMORY_LATCH, 0.5F, 1.25F), note(mio_icif_sounds.ARMORY_SEAL, 0.4F, 1.2F)),
    QUANTUM(4, note(mio_icif_sounds.ARMORY_PULSE, 0.55F, 1.3F), note(mio_icif_sounds.ARMORY_FLYBY, 0.4F, 1.35F), null,
        note(mio_icif_sounds.ARMORY_PULSE, 0.3F, 1.7F), null, note(mio_icif_sounds.ARMORY_LOCK, 0.34F, 1.3F),
        note(mio_icif_sounds.ARMORY_PULSE, 0.55F, 1.05F), note(mio_icif_sounds.ARMORY_SEAL, 0.4F, 1.35F)),
    ECLIPSE(8, null, note(mio_icif_sounds.ARMORY_FLYBY, 0.22F, 0.7F), null, note(mio_icif_sounds.ARMORY_PULSE, 0.35F, 0.6F),
        null, note(mio_icif_sounds.ARMORY_LATCH, 0.4F, 0.72F), note(mio_icif_sounds.ARMORY_LATCH, 0.5F, 0.64F), null);

    /** A recording, how loud and how high. */
    record Note(Supplier<SoundEvent> sound, float volume, float pitch) { }

    /** Ticks between two beats of one wearer: parts that go home closer together share one. */
    final int gap;
    /** It sets out; it goes past the ear; it brakes; its parts let go of each other; a light, a middle, a heavy part is home; the piece is whole. */
    @Nullable final Note launch, pass, brake, part, light, middle, heavy, whole;

    PieceVoice(int gap, @Nullable Note launch, @Nullable Note pass, @Nullable Note brake, @Nullable Note part, @Nullable Note light, @Nullable Note middle,
               @Nullable Note heavy, @Nullable Note whole) {
        this.gap = gap;
        this.launch = launch;
        this.pass = pass;
        this.brake = brake;
        this.part = part;
        this.light = light;
        this.middle = middle;
        this.heavy = heavy;
        this.whole = whole;
    }

    private static Note note(Supplier<SoundEvent> sound, float volume, float pitch) { return new Note(sound, volume, pitch); }

    private static final PieceVoice[] VALUES = values();

    static PieceVoice of(Route route) { return VALUES[route.ordinal()]; }

    /** What a part of this weight says when it is home. */
    @Nullable
    Note beat(int weight) { return weight >= 3 ? heavy : weight == 2 ? middle : light; }

    /** 0.1.11.486: what lifts off on an engine of its own: a helmet and what is for the hand lightly, the chest and the legs with their weight. */
    static Supplier<SoundEvent> lift(ArmoryPiece piece) { return piece == ArmoryPiece.CHEST || piece == ArmoryPiece.LEGS ? mio_icif_sounds.ARMORY_LIFT_HEAVY : mio_icif_sounds.ARMORY_LIFT_LIGHT; }

    /** The heavier the piece, the lower it sounds on its way. */
    static float weight(ArmoryPiece piece) {
        return switch (piece) {
            case CHEST -> 0.88F;
            case LEGS -> 0.97F;
            case FEET -> 1.06F;
            case HEAD -> 1.12F;
            default -> 1.05F;
        };
    }
}
