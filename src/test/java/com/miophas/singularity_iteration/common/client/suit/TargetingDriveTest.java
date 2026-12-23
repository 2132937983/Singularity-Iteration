// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TargetingDriveTest {
    private static final float EPS = 1e-6F;

    @Test
    void onlyTheTwoTargetingModulesHaveAnActuator() {
        assertNull(TargetingDrive.forModule("entity_esp"));
        assertNull(TargetingDrive.forModule("heat_sink_fins"));
        var aim = TargetingDrive.forModule("ballistic");
        var guide = TargetingDrive.forModule("smart_guidance");
        assertEquals(.25F, aim.advance(10, 0, .25F));
        assertEquals(1, guide.advance(10, 0, 1));
        assertEquals(0, guide.advance(10, 0, 0));
        assertEquals(.25F, aim.advance(10, 0, .25F));
    }

    @Test
    void elevationUsesRangeAndSignedLaunchMinusImpactHeight() {
        assertEquals(.5F, TargetingDrive.elevation(48, 0), EPS);
        assertTrue(TargetingDrive.elevation(48, 8) < TargetingDrive.elevation(48, -8));
        assertTrue(TargetingDrive.elevation(72, 0) > TargetingDrive.elevation(48, 0));
        assertEquals(0, TargetingDrive.elevation(0, 0));
        assertEquals(1, TargetingDrive.elevation(256, -64));
    }

    @Test
    void searchAndLockUseDistinctTravel() {
        assertEquals(.42F, TargetingDrive.guidance(10, 0, 0), EPS);
        assertEquals(.1F, TargetingDrive.guidance(30, 0, 0), EPS);
        assertEquals(.71F, TargetingDrive.guidance(30, 0, .5F), EPS);
        assertEquals(1, TargetingDrive.guidance(30, 0, 1), EPS);
    }

    @Test
    void zeroInputParksImmediatelyEvenOnTheSameFrame() {
        var drive = TargetingDrive.forModule("ballistic");
        assertEquals(.75F, drive.advance(42, .5F, .75F));
        assertEquals(0, drive.advance(42, .5F, 0));
        assertEquals(.15F, drive.advance(43, 0, .15F));
        assertEquals(0, drive.advance(44, 0, Float.NaN));
    }

    @Test
    void repeatedPassesDoNotAdvanceAndLongOrRewoundClocksReset() {
        var once = TargetingDrive.forModule("smart_guidance");
        var twice = TargetingDrive.forModule("smart_guidance");
        int tick = 30_000_000;
        once.advance(tick, 0, .2F);
        twice.advance(tick, 0, .2F);
        float mid = twice.advance(tick, .5F, 1);
        assertTrue(mid > .2F && mid < 1);
        assertEquals(mid, twice.advance(tick, .5F, 1));
        assertEquals(mid, twice.advance(tick, .1F, 1));
        assertEquals(once.advance(tick + 1, 0, 1), twice.advance(tick + 1, 0, 1), EPS);
        assertEquals(.6F, twice.advance(0, 0, .6F));
        assertEquals(1, twice.advance(21, 0, 1));
    }
}
