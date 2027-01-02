// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 0.1.11.483: lamps that burn less bright, or brighter. */
class GleamTest {
    private static final Gleam.Place OPEN = new Gleam.Place() {
        @Override public int shut(int x, int y, int z) { return 0; }
        @Override public int block(int x, int y, int z) { return 9; }
        @Override public int sky(int x, int y, int z) { return 0; }
    };
    private static final Gleam.Source LAMP = new Gleam.Source(.5F, 4, .5F, 0, -1, 0, 6, 1, 1, 1);

    private static float floor(Gleam.Source... lamps) {
        float[] o = new float[5];
        new Gleam(OPEN, List.of(lamps)).at(.5F, 0, .5F, 0, 1, 0, 1, 15, 0, o);
        return o[1];
    }

    @Test
    void aRoomIsAsBrightAsItsLamps() {
        assertSame(LAMP, LAMP.at(1));
        assertEquals(LAMP.reach(), LAMP.at(.3F).reach(), "what it reaches stays, or a wall would be left as it was");
        float rest = floor(LAMP.at(.3F)), on = floor(LAMP), work = floor(LAMP.at(1.45F)), none = floor();
        assertTrue(rest < .75F * on && on < work, rest + " " + on + " " + work);
        assertTrue(none > 0, "the light of a torch does not hang on lamps");
        assertTrue(floor(LAMP.at(0)) < none && floor(LAMP.at(0)) > .05F, "lamps that are out leave it dim, not black");
    }

    /** One lamp that rests beside one that works: the wall between them lies between. */
    @Test
    void halfOfThemIsHalfWay() {
        Gleam.Source other = new Gleam.Source(1.5F, 4, .5F, 0, -1, 0, 6, 1, 1, 1);
        float both = floor(LAMP, other), one = floor(LAMP, other.at(.3F)), none = floor(LAMP.at(.3F), other.at(.3F));
        assertTrue(none < one && one < both);
    }
}
