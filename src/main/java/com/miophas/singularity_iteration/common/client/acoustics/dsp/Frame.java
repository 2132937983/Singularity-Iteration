// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.dsp;

/**
 * One complete picture of what should be heard now. The game thread fills a frame and hands it over; the audio thread moves
 * towards it. A frame that is overtaken by a newer one is simply lost: nothing in it is an event.
 */
public final class Frame {
    public static final int VOICES = 80;
    /** Offsets behind the loudspeakers: the power sent into the room of the listener and into the room beyond the opening. */
    public static final int HERE = Speakers.MATRIX, THERE = HERE + Dsp.BANDS, POWERS = THERE + Dsp.BANDS;

    /** What one voice should do. */
    public static final class Slot {
        /** Stays the same while the voice lasts. A single sound plays once per id. */
        public long id;
        public Sample sample;
        /** Colour of this one machine; 0 leaves the recording as it is. */
        public long identity;
        /** Starting place in a loop, 0..1. */
        public double phase;
        public float rate = 1;
        /** Seconds for the way in and out. */
        public float in, out;
        /** Power per loudspeaker and band, then into the two rooms. */
        public final float[] power = new float[POWERS];

        void copy(Slot from) {
            id = from.id; sample = from.sample; identity = from.identity; phase = from.phase; rate = from.rate; in = from.in; out = from.out;
            System.arraycopy(from.power, 0, power, 0, POWERS);
        }
    }

    /** A room as the reverberation needs it. */
    public static final class Room {
        /** Reverberation time per band in seconds. */
        public final float[] decay = {0.6f, 0.6f, 0.5f};
        /** Mean free path in metres. */
        public float size = 5;

        public Room set(Room from) {
            System.arraycopy(from.decay, 0, decay, 0, 3);
            size = from.size;
            return this;
        }
    }

    final Slot[] slots = new Slot[VOICES];
    int count;
    public final Room here = new Room(), there = new Room();
    /** Power per loudspeaker with which the room beyond the opening is heard (its bands are already in the voices). */
    public final float[] door = new float[Speakers.COUNT];
    public float gain = 1;
    /** The picture belongs to another place (teleport, new world): go there at once and do not glide. */
    public boolean cut;

    public Frame() { for (int i = 0; i < VOICES; i++) slots[i] = new Slot(); }

    public Frame clear() {
        count = 0;
        gain = 1;
        cut = false;
        java.util.Arrays.fill(door, 0);
        return this;
    }

    /** The next free voice with empty powers, or null when all are in use. */
    public Slot add(long id, Sample sample) {
        if (count == VOICES) return null;
        Slot slot = slots[count++];
        slot.id = id;
        slot.sample = sample;
        slot.identity = 0;
        slot.phase = 0;
        slot.rate = 1;
        slot.in = 0.04f;
        slot.out = 0.12f;
        java.util.Arrays.fill(slot.power, 0);
        return slot;
    }

    /** Puts something in front of the ears, by power and band: water, for one. */
    public void tint(float low, float mid, float high) {
        for (int i = 0; i < count; i++) {
            float[] power = slots[i].power;
            for (int p = 0; p < POWERS; p += 3) { power[p] *= low; power[p + 1] *= mid; power[p + 2] *= high; }
        }
    }

    public int count() { return count; }
    public Slot slot(int i) { return slots[i]; }
}
