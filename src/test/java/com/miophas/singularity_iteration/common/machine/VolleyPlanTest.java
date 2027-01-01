// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.common.network.CoilStrikePacket;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** 0.1.11.461: the shots of a rail gun one after another, and what the clients are told of them. */
class VolleyPlanTest {
    @Test
    void aVolleyIsOverBeforeTheNextOne() {
        for (int interval = 1; interval <= 60; interval++) for (int shots = 1; shots <= 10; shots++) {
            int last = 0;
            assertEquals(0, VolleyPlan.tickOf(0, shots, interval), "the first shot goes at once");
            for (int shot = 1; shot < shots; shot++) {
                int tick = VolleyPlan.tickOf(shot, shots, interval);
                assertTrue(tick >= last, "in order");
                assertTrue(tick < interval, "shot " + shot + " of " + shots + " at " + tick + " of " + interval);
                assertTrue(tick <= 5, "a volley takes five ticks at most");
                last = tick;
            }
        }
    }

    @Test
    void atItsOwnPaceTheShotsCanBeToldApart() {
        int last = -1;
        for (int shot = 0; shot < 5; shot++) {
            int tick = VolleyPlan.tickOf(shot, 5, 15);
            assertTrue(tick > last, "shot " + shot);
            last = tick;
        }
        assertEquals(5, last);
    }

    /** The order of the sweep changes as the targets walk about and fall. Each is still hit in the same volleys as when all shots came at once. */
    @Test
    void nobodyIsHitLessOftenThanWithAllShotsAtOnce() {
        var random = new java.util.Random(461);
        for (int interval = 1; interval <= 30; interval++) {
            int n = 5;
            int[] volley = new int[n], offset = new int[n], atOnce = new int[n];
            java.util.Arrays.fill(volley, -1000);
            java.util.Arrays.fill(atOnce, -1000);
            for (int start = 0; start < 60 * interval; start += interval) {
                List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4));
                java.util.Collections.shuffle(order, random);
                int slot = 0;
                for (int who : order) {
                    int due = VolleyPlan.due(VolleyPlan.tickOf(slot++, n, interval), start - volley[who], offset[who], interval);
                    boolean before = start - atOnce[who] >= VolleyPlan.IMMUNE;
                    assertEquals(before, due >= 0, "interval " + interval + " volley at " + start);
                    if (!before) continue;
                    assertTrue(due < interval, "within its volley");
                    assertTrue(start + due - (volley[who] + offset[who]) >= VolleyPlan.IMMUNE, "interval " + interval + ": the shot is lost");
                    volley[who] = atOnce[who] = start;
                    offset[who] = due;
                }
            }
        }
    }

    /** 0.1.11.462: each overclocker makes a turret 1/0.7 times as strong against one target, and cheaper for its damage than it was. */
    @Test
    void everyOverclockerCounts() {
        int[] intervals = {15, 11, 7, 5, 4};
        int[][] hits = {{10, 11, 14, 20, 28}, {20, 21, 28, 39, 56}};
        for (int[] expected : hits) {
            double before = 0;
            for (int n = 0; n < intervals.length; n++) {
                int pace = VolleyPlan.pace(intervals[n]), damage = VolleyPlan.damage(expected[0], 15, intervals[n], Math.pow(0.7, -n));
                assertEquals(Math.max(10, intervals[n]), pace);
                assertEquals(expected[n], damage, n + " overclockers");
                double rate = (double) damage / pace, wanted = expected[0] / 15.0 * Math.pow(0.7, -n);
                assertTrue(rate >= wanted * 0.95 && rate <= wanted * 1.06, n + " overclockers: " + rate + " of " + wanted);
                assertTrue(rate > before * 1.3, n + " overclockers are worth more than " + (n - 1));
                // a hit costs 1.5 times as much for each; the same target used to be hit every 15, 11, 14, 10, 12 ticks with the same damage
                assertTrue(rate >= (double) expected[0] / new int[] {15, 11, 14, 10, 12}[n] && damage >= expected[0], "never less than before");
                before = rate;
            }
        }
    }

    @Test
    void theSweepBeginsAfterTheWidestGap() {
        // four in front, one of them over the seam of the angle, nobody from 1.2 round to -2.9
        List<Double> targets = new ArrayList<>(List.of(-2.9, 1.2, 3.0, 2.0));
        VolleyPlan.sweep(targets, d -> d);
        assertEquals(List.of(1.2, 2.0, 3.0, -2.9), targets);
        List<Double> again = new ArrayList<>(List.of(3.0, -2.9, 2.0, 1.2));
        VolleyPlan.sweep(again, d -> d);
        assertEquals(targets, again, "the same targets in the same places are taken in the same order");
        List<Double> one = new ArrayList<>(List.of(0.5));
        VolleyPlan.sweep(one, d -> d);
        assertEquals(List.of(0.5), one);
    }

    @Test
    void thePacketsArriveAsTheyWereSent() {
        BlockPos at = new BlockPos(-3, 70, 12345);
        for (int kind : new int[] {LaserTowerBeamPacket.KIND_LOCK, LaserTowerBeamPacket.KIND_FIRE, LaserTowerBeamPacket.KIND_AIM, LaserTowerBeamPacket.KIND_IDLE})
            for (int style : new int[] {LaserTowerBeamPacket.STYLE_GROUND, LaserTowerBeamPacket.STYLE_SKY}) {
                boolean fire = kind == LaserTowerBeamPacket.KIND_FIRE;
                var sent = new LaserTowerBeamPacket(at, style, kind, 15, fire ? 3 : 0, fire ? 0b1000000001 : 0, new int[] {7, 300, 70000, 1, 2, 3, 4, 5, 6, 9});
                var buf = new FriendlyByteBuf(Unpooled.buffer());
                LaserTowerBeamPacket.CODEC.encode(buf, sent);
                var got = LaserTowerBeamPacket.CODEC.decode(buf);
                assertEquals(0, buf.readableBytes());
                assertEquals(List.of(sent.pos(), sent.style(), sent.kind(), sent.interval(), sent.shot(), sent.kills()), List.of(got.pos(), got.style(), got.kind(), got.interval(), got.shot(), got.kills()));
                assertArrayEquals(sent.targets(), got.targets());
            }
        for (int[] ids : new int[][] {{}, {5}, {5, 90000, 17}}) {
            var sent = new CoilStrikePacket(at, ids.length == 0 ? 13 : 0, ids.length == 0 ? 0 : 1, ids.length == 0 ? 0 : 1, ids);
            var buf = new FriendlyByteBuf(Unpooled.buffer());
            CoilStrikePacket.CODEC.encode(buf, sent);
            var got = CoilStrikePacket.CODEC.decode(buf);
            assertEquals(0, buf.readableBytes());
            assertEquals(List.of(sent.pos(), sent.timer(), sent.firsts(), sent.kills()), List.of(got.pos(), got.timer(), got.firsts(), got.kills()));
            assertArrayEquals(ids, got.targets());
        }
    }
}
