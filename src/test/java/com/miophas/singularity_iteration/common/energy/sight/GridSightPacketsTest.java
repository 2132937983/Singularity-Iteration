// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.energy.sight;

import static org.junit.jupiter.api.Assertions.*;

import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.runtime.energy.GridSurvey;
import com.miophas.singularity_iteration.core.runtime.energy.GridView;
import com.miophas.singularity_iteration.core.runtime.energy.engine.Strokes.Stroke;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** 0.1.11.478: the grid view comes to the client as it left the server. */
class GridSightPacketsTest {
    private static GridView.Frame frame(Random r, int strokes, int blocks) {
        BlockPos eye = new BlockPos(r.nextInt(60_000_000) - 30_000_000, r.nextInt(384) - 64, r.nextInt(60_000_000) - 30_000_000);
        var s = new ArrayList<Stroke>();
        for (int i = 0; i < strokes; i++) s.add(new Stroke(eye.getX() + near(r), eye.getY() + near(r), eye.getZ() + near(r), r.nextInt(3), 1 + r.nextInt(31), r.nextInt(5), r.nextInt(3) == 0 ? 0 : (float) (r.nextGaussian() * 1e6)));
        var j = new ArrayList<GridView.Joint>();
        for (int i = 0; i < strokes / 2; i++) j.add(new GridView.Joint(eye.offset(near(r), near(r), near(r)), Direction.values()[r.nextInt(6)], r.nextInt(5), (float) r.nextGaussian()));
        var l = new ArrayList<GridView.Line>();
        for (int i = 0; i < 5; i++) l.add(new GridView.Line(new GridReading(r.nextFloat() * 1e9F, r.nextFloat(), 1L << r.nextInt(40), i == 0 ? Double.POSITIVE_INFINITY : 2048, r.nextInt(99999), r.nextInt(99), r.nextInt(99), r.nextInt(9), r.nextFloat() * 1e12F, 1e13, r.nextFloat()),
            i % 2 == 0 ? null : new GridSurvey.Hazard(eye.above(i), 512, 128, i == 1 ? null : eye.below(i))));
        var b = new ArrayList<GridView.Block>();
        for (int i = 0; i < blocks; i++) b.add(new GridView.Block(eye.offset(near(r), near(r), near(r)), GridView.Kind.values()[r.nextInt(5)], r.nextFloat(), r.nextFloat() * 1e6F, 1L << r.nextInt(62), r.nextInt(102) - 1, r.nextInt(64), r.nextInt(64), r.nextBoolean()));
        return new GridView.Frame(s, j, l, b, r.nextBoolean());
    }

    private static int near(Random r) { return r.nextInt(97) - 48; }

    @Test
    void whatTheServerSaysIsWhatTheClientReads() {
        for (int seed = 0; seed < 200; seed++) {
            var random = new Random(seed);
            var sent = frame(random, random.nextInt(60), random.nextInt(20));
            var b = new FriendlyByteBuf(Unpooled.buffer());
            GridSightPackets.write(b, sent);
            assertEquals(sent, GridSightPackets.read(b), "seed " + seed);
            assertEquals(0, b.readableBytes());
        }
        var same = new FriendlyByteBuf(Unpooled.buffer());
        GridSightPackets.write(same, null);
        assertNull(GridSightPackets.read(same));
        GridSightPackets.write(same.clear(), GridView.Frame.EMPTY);
        assertEquals(GridView.Frame.EMPTY, GridSightPackets.read(same));
    }

    /** A full view is small enough to be sent twice a second. */
    @Test
    void aFullViewIsSmall() {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        GridSightPackets.write(b, frame(new Random(1), GridView.CABLES, GridView.BLOCKS));
        System.out.println("the largest usual grid view: " + b.readableBytes() + " bytes");
        assertTrue(b.readableBytes() < 48_000, b.readableBytes() + " bytes");
    }

    @Test
    void aWrongLengthIsRefused() {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        b.writeBoolean(true).writeBlockPos(BlockPos.ZERO).writeBoolean(false).writeVarInt(Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> GridSightPackets.read(b));
    }
}
