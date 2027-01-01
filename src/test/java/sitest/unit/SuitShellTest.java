// SPDX-License-Identifier: Apache-2.0
package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.client.suit.SuitFxRules;
import com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer;
import org.junit.jupiter.api.Test;

/** Offline checks. Nothing here constructs a renderer, bootstraps registries or opens a world. */
class SuitShellTest {
    @Test
    void armProjectionFollowsTheFieldAcrossMirrorsAndBevels() {
        for (int sign : new int[]{-1, 1}) {
            assertEquals(0, SuitFxRules.plane(sign, 0.1F, 0.5F));
            assertEquals(1, SuitFxRules.plane(0.5F, sign, 0.2F));
            assertEquals(2, SuitFxRules.plane(0.5F, 0.5F, sign));
            assertEquals(2, SuitFxRules.plane(sign, 0, sign));
        }
        assertEquals(13, SuitFxRules.CELL_UV * 16 * 64 / (8 * Math.sqrt(3)), 1e-5);
        assertEquals(30, SuitFxRules.WAVE_UV * 16 * 30 * 2 * Math.PI, 1e-5);
    }

    private static SuitGlowLayer.Lamp lamp(float visor, float right) { return new SuitGlowLayer.Lamp(0x54C8FF, true, 1, 0, -1, 0, visor, right, 1); }

    /** 0.1.11.469: the visor of the new helmets lights up from its middle, and only the visor. */
    @Test
    void theVisorComesOnFromItsMiddle() {
        var lit = lamp(-1, 1);
        float half = (SuitFxRules.VISOR_HALF - 1) / SuitFxRules.VISOR_SPEED;
        var comes = lamp(half, 1);
        assertEquals(lit.at(0, -4, -5), comes.at(0, -4, -5), 1e-5);
        assertTrue(comes.at(SuitFxRules.VISOR_HALF, -4, -5) < lit.at(SuitFxRules.VISOR_HALF, -4, -5) * .2F, "its end is still dark");
        assertEquals(lit.at(4, -4, 2), comes.at(4, -4, 2), 1e-5, "what is not on the face has nothing to do with it");
        int before = -1;
        for (float x = 0; x <= SuitFxRules.VISOR_HALF; x++) {
            int tick = 0;
            while (lamp(tick / 60F, 1).at(x, -4, -5) < lit.at(x, -4, -5) * .5F) tick++;
            assertTrue(tick > before, "what is further out comes later: " + x);
            before = tick;
        }
        assertEquals(lit.at(2, -4, -5), lamp(1, 1).at(2, -4, -5), 1e-5);
    }

    /** The arm that has fired is brighter, and no other. */
    @Test
    void theArmThatFiredIsBrighter() {
        var fired = lamp(-1, 2);
        assertEquals(2, fired.on("forearm_r"));
        assertEquals(2, fired.on("hand_r"));
        for (String bone : new String[]{"forearm_l", "hand_l", "arm_r", "chest", "head"}) assertEquals(1, fired.on(bone), bone);
        assertEquals(1, lamp(-1, 1).on("hand_r"));
    }
}
