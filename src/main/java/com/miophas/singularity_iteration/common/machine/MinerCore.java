// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.machine;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.core.BlockPos;
import java.util.ArrayList;

/**
 * 0.1.11.256 (miner overhaul K5): how the effects of an advanced miner move. The server sends what it is doing and, with
 * {@link MinerFxPacket}, some of the blocks it found and mined; the client keeps them here. Nothing of it is saved and
 * nothing changes the mining. Places are in blocks from the machine. No client classes: the rules are tested on the server.
 *
 * <p>A mined block is gone at once on the server. The client shows it for {@link #LOCK} seconds more while a frame closes
 * round it; then it breaks up into shards that go up round the machine into the core.
 */
public final class MinerCore {
    /** What the machine does, by number: nothing left to do, something is in its way, looks through the ground, mines. */
    public static final int REST = 0, STOPPED = 1, SCANNING = 2, MINING = 3;
    /** The middle of the core above the bottom of the machine with two free blocks above it, and with one. */
    public static final float HEIGHT = 1.85F, LOW_HEIGHT = 1.5F;
    /** The size of the core and its rings with one free block. */
    public static final float LOW_SIZE = 0.75F;
    /** Seconds the cradle takes to come up, or to fold. */
    public static final float CRADLE_SECONDS = 0.9F;
    /** Seconds the frame takes to close, its light to fade, and the last shard to be in the core. */
    public static final float LOCK = 0.42F, FADE = 0.35F, SHARD_DELAY = 0.025F, SHARD_SHORT = 0.75F, SHARD_MORE = 0.35F;
    public static final int MAX_LOCKS = 256, MAX_MARKS = 6000, ORE_SHARDS = 8, OTHER_SHARDS = 3, MAX_SHARDS = 480;
    /** Seconds after the last layer of a scan the sheet stays. */
    private static final float SCAN_OVER = 0.6F;
    private static final float LIFE = LOCK + SHARD_SHORT + SHARD_MORE + SHARD_DELAY * ORE_SHARDS;

    /** A block that was mined: its state by number, when the frame begins to close, and how many shards it gives. */
    public record Lock(int x, int y, int z, int state, boolean ore, double start, int shards, int id) {}

    /** An ore that was found: {@code flags} of {@link MinerFxPacket}. */
    public record Mark(int x, int y, int z, int state, int flags) {
        public boolean left() { return (flags & MinerFxPacket.LEFT) != 0; }
        public boolean blocked() { return (flags & MinerFxPacket.BLOCKED) != 0; }
    }

    private final ArrayDeque<Lock> locks = new ArrayDeque<>();
    private final Long2ObjectLinkedOpenHashMap<Mark> marks = new Long2ObjectLinkedOpenHashMap<>();
    private int mode = REST, ids = 1, brokenId, shardsDue;
    private double at = Double.NaN, scanned = -100;
    /** Layers below the machine, 1 for the one right below it. */
    private float depth = 1, depthWanted = 1;
    private float power, spin, sheet, size = -1, alarm, outlines, cradle;

    public int mode() { return mode; }

    /** {@code depth}: the layer it is at, for a client that has not seen any effects yet. */
    public void mode(int next, int depth) {
        mode = next >= REST && next <= MINING ? next : REST;
        if (Double.isNaN(at)) this.depth = depthWanted = Math.max(1, depth);
        else if (mode != SCANNING && locks.isEmpty()) depthWanted = Math.max(1, depth);
    }

    /** What a packet tells; {@code fresh}: the first layer of a new scan. */
    public void see(double now, int layer, boolean scanning, boolean fresh, List<MinerFxPacket.Entry> entries) {
        forget(now);
        if (fresh) { marks.clear(); depth = 1; }
        depthWanted = Math.max(1, layer);
        if (scanning) scanned = now; else scanned = Math.min(scanned, now - SCAN_OVER);
        int mined = 0, count = 0;
        for (var e : entries) if ((e.flags() & MinerFxPacket.MINED) != 0) count++;
        for (var e : entries) {
            long key = BlockPos.asLong(e.x(), e.y(), e.z());
            if ((e.flags() & MinerFxPacket.MINED) == 0) {
                marks.remove(key);
                while (marks.size() >= MAX_MARKS) marks.removeFirst();
                marks.put(key, new Mark(e.x(), e.y(), e.z(), e.state(), e.flags()));
                continue;
            }
            marks.remove(key);
            if (locks.size() >= MAX_LOCKS) shardsDue -= locks.removeFirst().shards;
            boolean ore = (e.flags() & MinerFxPacket.ORE) != 0;
            int shards = Math.clamp(MAX_SHARDS - shardsDue, 0, ore ? ORE_SHARDS : OTHER_SHARDS);
            shardsDue += shards;
            // the blocks of a tick one after the other
            locks.add(new Lock(e.x(), e.y(), e.z(), e.state(), ore, now + 0.05 * mined++ / count, shards, ids++));
        }
    }

    private void forget(double now) {
        // also when the time went back
        while (!locks.isEmpty() && (now - locks.getFirst().start > LIFE || now < locks.getFirst().start - 5)) shardsDue -= locks.removeFirst().shards;
        if (now < scanned) scanned = now - 100;
    }

    /** To the time of this frame, in seconds; {@code free}: free blocks above the machine, 0 to 2. */
    public void step(double now, int free) {
        boolean first = Double.isNaN(at) || now < at || now - at > 1;
        float dt = first ? 0 : (float) (now - at);
        at = now;
        forget(now);
        float ease = first ? 1 : 1 - (float) Math.exp(-dt * 7);
        power += (powerFor(now) - power) * ease;
        depth += (depthWanted - depth) * ease;
        float wanted = Math.clamp(free, 0, 2) / 2F;
        if (size < 0 || first) {
            size = wanted;
            cradle = free >= 2 ? 1 : 0;
        } else {
            // the arms first, then the core between them; back the other way round, so that they never touch
            cradle = approach(cradle, free >= 2 || size > 0.5F ? 1 : 0, dt / CRADLE_SECONDS);
            size = approach(size, cradle < 1 ? Math.min(wanted, 0.5F) : wanted, dt * 1.5F);
        }
        sheet = approach(sheet, scanning(now) ? 1 : 0, first ? 1 : dt * 3);
        alarm = approach(alarm, mode == STOPPED ? 1 : 0, first ? 1 : dt * 3);
        outlines = approach(outlines, mode == REST && !scanning(now) ? 0 : 1, first ? 1 : dt);
        spin = (spin + dt * (0.25F + 2.2F * power)) % 3600;
    }

    private float powerFor(double now) {
        if (scanning(now)) return 0.5F;
        return mode == MINING || !locks.isEmpty() && mode != STOPPED ? 0.95F : 0;
    }

    private static float approach(float from, float to, float by) { return from < to ? Math.min(to, from + by) : Math.max(to, from - by); }
    public static float ease(float t) { float x = Math.clamp(t, 0F, 1F); return x * x * (3 - 2 * x); }

    public boolean scanning(double now) { return now - scanned < SCAN_OVER && mode != STOPPED; }
    public float power() { return power; }
    public float spin() { return spin; }
    /** 1 red, with something in its way. */
    public float alarm() { return alarm; }
    /** How much the sheet of the scan and the outlines of the ores show. */
    public float sheet() { return sheet; }
    public float outlines() { return outlines; }
    /** How far the cradle is up: 0 folded to 1. */
    public float cradle() { return ease(cradle); }
    /** How far below the bottom of the machine the light goes. */
    public float depth() { return depth; }

    /** 0 without room for the core (it is gone), {@link #LOW_SIZE} with one block, 1 with two. */
    public float size() { return size <= 0 ? 0 : size < 0.5F ? LOW_SIZE * ease(size * 2) : LOW_SIZE + (1 - LOW_SIZE) * ease(size * 2 - 1); }
    /** The middle of the core; inside the machine without room. */
    public float height() { return size <= 0 ? 0.5F : size < 0.5F ? 0.5F + (LOW_HEIGHT - 0.5F) * ease(size * 2) : LOW_HEIGHT + (HEIGHT - LOW_HEIGHT) * ease(size * 2 - 1); }

    public Iterable<Lock> locks() { return locks; }
    public int lockCount() { return locks.size(); }
    public it.unimi.dsi.fastutil.objects.ObjectCollection<Mark> marks() { return marks.values(); }

    /** The blocks that broke up since the last call, not those of long ago (nobody looked). */
    public List<Lock> broken(double now) {
        List<Lock> out = new ArrayList<>();
        for (Lock lock : locks) {
            double since = now - lock.start - LOCK;
            if (since < 0 || lock.id <= brokenId) continue;
            brokenId = lock.id;
            if (since < 0.3) out.add(lock);
        }
        return out;
    }

    /** 1 as a block breaks up, 0 a quarter of a second later. */
    public float flash(double now) {
        float flash = 0;
        for (Lock lock : locks) {
            float since = (float) (now - lock.start) - LOCK;
            if (since >= 0 && since < 0.25F) flash = Math.max(flash, 1 - since * 4);
        }
        return flash;
    }

    /** The frame round a block, t 0 to 1 while it closes. */
    public static float frame(float t) { return 1.9F - 0.88F * ease(t); }

    /** 0 to 1 on the way of a shard, or NaN when it is not there (yet). */
    public static float shard(Lock lock, int i, double now) {
        float age = (float) (now - lock.start) - LOCK - SHARD_DELAY * i, life = SHARD_SHORT + SHARD_MORE * hash(lock.id, i);
        return age < 0 || age >= life ? Float.NaN : age / life;
    }

    /**
     * Where a shard is: first to the light below the machine, then up with it, round the machine, into the core at
     * {@code height}. From the middle of the bottom of the machine into {@code out}.
     */
    public static void path(Lock lock, int i, float t, float height, float[] out) {
        float turn = 6.2832F * hash(lock.id, i + 100), middle = lock.y + 0.5F;
        float a = ease(t / 0.5F), b = ease((t - 0.42F) / 0.58F), w = 0.22F * (1 - b);
        float fromX = lock.x + 0.8F * (hash(lock.id, i + 200) - 0.5F), fromZ = lock.z + 0.8F * (hash(lock.id, i + 300) - 0.5F);
        float x = fromX * (1 - a) + (float) Math.cos(turn + t * 9) * w * a, z = fromZ * (1 - a) + (float) Math.sin(turn + t * 9) * w * a;
        float y = middle + 0.8F * (hash(lock.id, i + 400) - 0.5F) * (1 - a);
        y += (height - y) * b;
        // wide enough to clear the corners of the machine, closing in at the core
        float round = 0.85F * ease(y + 1.2F) * ease((height - 0.05F - y) / 0.8F) * ease(t * 4);
        out[0] = x + (float) Math.cos(turn + t * 13) * round;
        out[1] = y;
        out[2] = z + (float) Math.sin(turn + t * 13) * round;
    }

    /** 0 to 1, the same for the same numbers. */
    public static float hash(long a, long b) {
        long h = (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
        return ((h ^ (h >>> 32)) >>> 40) * 0x1.0p-24F;
    }
}
