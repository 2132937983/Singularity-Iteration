// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.item.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

/** The message about a shot: every kind arrives as it was sent, and what nobody knows is a plain shot. */
class WeaponChargeFxTest {
    private static WeaponChargeFx.Shot over(WeaponChargeFx.Shot shot) {
        var buffer = Unpooled.buffer();
        WeaponChargeFx.Shot.CODEC.encode(buffer, shot);
        WeaponChargeFx.Shot out = WeaponChargeFx.Shot.CODEC.decode(buffer);
        assertEquals(0, buffer.readableBytes());
        return out;
    }

    @Test
    void everyKindArrives() {
        for (int kind : new int[]{WeaponChargeFx.SHOT, WeaponChargeFx.SPOOL, WeaponChargeFx.SPOOLED, WeaponChargeFx.BLAST}) {
            WeaponChargeFx.Shot shot = new WeaponChargeFx.Shot(812, kind != WeaponChargeFx.SPOOL, 0.625F, 0x40C8FF, kind);
            assertEquals(shot, over(shot));
        }
        assertEquals(WeaponChargeFx.SHOT, over(new WeaponChargeFx.Shot(1, true, 0.5F, 0, 9)).kind());
    }

    @Test
    void aBrokenPowerIsHarmless() {
        assertEquals(0.5F, over(new WeaponChargeFx.Shot(1, true, Float.NaN, 0, 0)).power());
        assertEquals(1, over(new WeaponChargeFx.Shot(1, true, 40, 0, 3)).power());
    }
}
