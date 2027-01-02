package com.miophas.singularity_iteration.core.api.multiblock.mega;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

/** 0.1.11.473: large buildings zone by zone: damage, repair, unloaded chunks, silent edits, extension. No world and no blocks. */
class ZoneSurveyTest {
    private static final CellRule ANY = state -> true;

    /** A world of cells that are right or wrong, with loaded chunks; reading an unloaded one is an error. */
    private static final class World implements ZoneSurvey.Probe {
        final LongOpenHashSet broken = new LongOpenHashSet(), loaded = new LongOpenHashSet(), gone = new LongOpenHashSet();
        int looks;
        @Override public byte look(int cell, long position) {
            looks++;
            if (gone.contains(ZoneSurvey.chunk(position))) return ZoneSurvey.UNKNOWN;
            assertTrue(loaded.contains(ZoneSurvey.chunk(position)), "read an unloaded chunk");
            return broken.contains(position) ? ZoneSurvey.WRONG : ZoneSurvey.GOOD;
        }
    }

    private static long[][] cells(MegaPlan plan) {
        long[][] out = new long[plan.zones().size()][];
        for (int z = 0; z < out.length; z++) out[z] = plan.zones().get(z).cells.clone();
        for (var zone : out) {
            var boxed = new ArrayList<Long>();
            for (long cell : zone) boxed.add(cell);
            boxed.sort(java.util.Comparator.<Long>comparingLong(ZoneSurvey::chunk).thenComparingLong(c -> c));
            for (int i = 0; i < zone.length; i++) zone[i] = boxed.get(i);
        }
        return out;
    }

    private static MegaPlan ring() {
        var builder = MegaPlan.builder(ResourceLocation.parse("test:ring")).zone("core", z -> z.box(-3, 0, -3, 3, 6, 3, ANY));
        for (int arm = 0; arm < 8; arm++) {
            double angle = arm * Math.PI / 4;
            int cx = (int) Math.round(Math.cos(angle) * 60), cz = (int) Math.round(Math.sin(angle) * 60);
            String name = "arm/" + arm;
            builder.zone(name, z -> z.needs("core").optional().anchor(cx, 3, cz).box(cx - 6, 0, cz - 6, cx + 6, 8, cz + 6, ANY));
        }
        return builder.build();
    }

    private static void finish(ZoneSurvey survey, World world) { for (int i = 0; i < 10_000 && survey.busy(); i++) survey.tick(world, 512, 0); survey.tick(world, 0, 0); }

    @Test
    void aBuildingIsReadOverSeveralTicksAndThenRests() {
        var plan = ring();
        var survey = new ZoneSurvey(cells(plan)); var world = new World();
        for (long chunk : survey.chunks()) { world.loaded.add(chunk); survey.chunkHere(chunk); }
        int ticks = 0;
        while (survey.busy()) { int before = world.looks; survey.tick(world, 512, 0); assertTrue(world.looks - before <= 512); ticks++; }
        assertEquals((survey.cells() + 511) / 512, ticks);
        for (var zone : survey.zones) assertEquals(ZoneState.WHOLE, zone.state());
        int before = world.looks;
        survey.tick(world, 512, 4);
        assertEquals(4, world.looks - before, "a finished building costs the slow round only");
    }

    @Test
    void oneBrokenBlockDamagesOneZoneAndCostsOneLook() {
        var survey = new ZoneSurvey(cells(ring())); var world = new World();
        for (long chunk : survey.chunks()) { world.loaded.add(chunk); survey.chunkHere(chunk); }
        finish(survey, world);
        long hit = survey.position(survey.zones[3].first + 17);
        world.broken.add(hit);
        assertTrue(survey.blockChanged(hit));
        assertFalse(survey.blockChanged(BlockPos.asLong(1000, 0, 0)));
        int before = world.looks;
        var news = survey.tick(world, 512, 0);
        assertEquals(1, world.looks - before);
        assertEquals("{3}", news.toString());
        assertEquals(ZoneState.DAMAGED, survey.zones[3].state());
        assertEquals(hit, survey.wrong(3, 10)[0]);
        world.broken.remove(hit);
        survey.blockChanged(hit);
        survey.tick(world, 512, 0);
        assertEquals(ZoneState.WHOLE, survey.zones[3].state());
    }

    @Test
    void anUnloadedZoneIsFrozenAndLookedAtAgain() {
        var survey = new ZoneSurvey(cells(ring())); var world = new World();
        for (long chunk : survey.chunks()) { world.loaded.add(chunk); survey.chunkHere(chunk); }
        finish(survey, world);
        long cell = survey.position(survey.zones[2].first), chunk = ZoneSurvey.chunk(cell);
        world.loaded.remove(chunk); survey.chunkAway(chunk);
        survey.tick(world, 512, 64);
        assertEquals(ZoneState.AWAY, survey.zones[2].state());
        assertEquals(ZoneState.WHOLE, survey.zones[0].state());
        world.broken.add(cell);   // edited while nobody looked
        world.loaded.add(chunk); survey.chunkHere(chunk);
        assertEquals(ZoneState.CHECKING, survey.zones[2].state());
        finish(survey, world);
        assertEquals(ZoneState.DAMAGED, survey.zones[2].state());
    }

    /** The chunk left the level, and the event that says so is still to come. */
    @Test
    void aChunkThatCannotBeReadIsAwayAndNotDamaged() {
        var survey = new ZoneSurvey(cells(ring())); var world = new World();
        for (long chunk : survey.chunks()) { world.loaded.add(chunk); survey.chunkHere(chunk); }
        finish(survey, world);
        long cell = survey.position(survey.zones[4].first), chunk = ZoneSurvey.chunk(cell);
        world.gone.add(chunk);
        survey.blockChanged(cell);
        survey.tick(world, 512, 0);
        assertEquals(ZoneState.AWAY, survey.zones[4].state());
        world.gone.remove(chunk);
        survey.chunkHere(chunk);
        finish(survey, world);
        assertEquals(ZoneState.WHOLE, survey.zones[4].state());
    }

    @Test
    void theSlowRoundFindsASilentEdit() {
        var survey = new ZoneSurvey(cells(ring())); var world = new World();
        for (long chunk : survey.chunks()) { world.loaded.add(chunk); survey.chunkHere(chunk); }
        finish(survey, world);
        world.broken.add(survey.position(survey.cells() - 1));
        int round = Math.min(64, survey.cells() / 1_200 + 1), ticks = 0;
        while (survey.zones[8].state() == ZoneState.WHOLE && ticks++ < 1_300) survey.tick(world, 512, round);
        assertEquals(ZoneState.DAMAGED, survey.zones[8].state());
    }

    /** Anything may happen in any order; when it is quiet the survey knows what a full scan would say. */
    @Test
    void itAgreesWithAFullScanWhateverHappens() {
        var plan = ring();
        for (int seed = 0; seed < 60; seed++) {
            var random = new Random(seed);
            var survey = new ZoneSurvey(cells(plan)); var world = new World();
            long[] chunks = survey.chunks().toLongArray();
            for (int step = 0; step < 300; step++) {
                switch (random.nextInt(4)) {
                    case 0 -> { long c = chunks[random.nextInt(chunks.length)]; if (world.loaded.add(c)) survey.chunkHere(c); }
                    case 1 -> { long c = chunks[random.nextInt(chunks.length)]; if (world.loaded.remove(c)) survey.chunkAway(c); }
                    default -> {
                        long at = survey.position(random.nextInt(survey.cells()));
                        if (world.loaded.contains(ZoneSurvey.chunk(at))) { if (!world.broken.remove(at)) world.broken.add(at); survey.blockChanged(at); }
                    }
                }
                survey.tick(world, random.nextInt(200), random.nextInt(3));
            }
            for (long c : chunks) if (random.nextBoolean() && world.loaded.add(c)) survey.chunkHere(c);
            finish(survey, world);
            for (int z = 0; z < survey.zones.length; z++) {
                var zone = survey.zones[z];
                int bad = 0; boolean away = false;
                for (int cell = zone.first; cell < zone.end; cell++) {
                    if (!world.loaded.contains(ZoneSurvey.chunk(survey.position(cell)))) away = true;
                    else if (world.broken.contains(survey.position(cell))) bad++;
                }
                if (away) assertEquals(ZoneState.AWAY, zone.state());
                else { assertEquals(bad, zone.wrong, "seed " + seed); assertEquals(zone.size() - bad, zone.good); assertEquals(bad == 0, zone.state() == ZoneState.WHOLE); }
            }
        }
    }

    @Test
    void aZoneWorksOnlyWithWhatItNeeds() {
        var site = new MegaSite(ring(), new BlockPos(100, 64, -40), Rotation.CLOCKWISE_90);
        assertFalse(site.isActive("arm/1"));
        assertEquals(ZoneState.AWAY, site.zone("core").state());
        assertEquals(List.of("core"), site.plan().zone("arm/1").needs());
        assertFalse(site.isWorking());
    }

    @Test
    void everyTurnOfAPlanGoesThereAndBack() {
        for (var turn : Rotation.values()) {
            var site = new MegaSite(ring(), new BlockPos(7, 70, -9), turn);
            for (var cell : List.of(new BlockPos(12, 3, -5), BlockPos.ZERO, new BlockPos(-60, 0, 2))) {
                var world = site.toWorld(cell);
                assertEquals(cell, site.toPlan(world));
            }
            assertTrue(site.contains(site.toWorld(new BlockPos(3, 6, -3))));
            assertTrue(site.chunks().contains(new ChunkPos(site.toWorld(new BlockPos(60, 0, 0)))));
        }
        // a block to the right of a controller that faces north stands behind one that faces west
        assertEquals(new BlockPos(0, 0, 5), new MegaSite(ring(), BlockPos.ZERO, Rotation.CLOCKWISE_90).toWorld(new BlockPos(5, 0, 0)));
    }

    @Test
    void anExtensionKeepsWhatIsFinished() {
        var small = MegaPlan.builder(ResourceLocation.parse("test:a")).zone("core", z -> z.box(0, 0, 0, 2, 2, 2, ANY)).build();
        var large = MegaPlan.builder(ResourceLocation.parse("test:b")).zone("core", z -> z.box(0, 0, 0, 2, 2, 2, ANY)).zone("wing", z -> z.needs("core").optional().box(5, 0, 0, 7, 2, 2, ANY)).build();
        var site = new MegaSite(small, BlockPos.ZERO, Rotation.NONE);
        var saved = new net.minecraft.nbt.CompoundTag(); var list = new net.minecraft.nbt.ListTag();
        list.add(net.minecraft.nbt.StringTag.valueOf("core")); saved.put("finished", list);
        site.load(saved);
        site.setPlan(large);
        assertEquals(saved, site.save());
        assertEquals(2, site.zones().size());
    }

    @Test
    void aPlanWithASharedCellOrAnUnknownNeedIsRefused() {
        var id = ResourceLocation.parse("test:bad");
        assertThrows(IllegalArgumentException.class, () -> MegaPlan.builder(id).zone("a", z -> z.cell(0, 0, 0, ANY)).zone("b", z -> z.cell(0, 0, 0, ANY)));
        assertThrows(IllegalArgumentException.class, () -> MegaPlan.builder(id).zone("a", z -> z.needs("b").cell(0, 0, 0, ANY)));
        assertThrows(IllegalArgumentException.class, () -> MegaPlan.builder(id).build());
    }

    @Test
    void twoHundredThousandBlocksCostLittle() {
        var builder = MegaPlan.builder(ResourceLocation.parse("test:huge"));
        for (int part = 0; part < 20; part++) { int x = part * 20; builder.zone("part/" + part, z -> z.box(x, 0, 0, x + 19, 24, 19, ANY)); }
        long start = System.nanoTime();
        var survey = new ZoneSurvey(cells(builder.build())); var world = new World();
        for (long chunk : survey.chunks()) { world.loaded.add(chunk); survey.chunkHere(chunk); }
        long made = System.nanoTime();
        finish(survey, world);
        long read = System.nanoTime();
        for (int tick = 0; tick < 10_000; tick++) survey.tick(world, 512, 64);
        System.out.printf("%d cells: made in %.0f ms, %.3f ms a tick while reading, %.1f us a tick when finished%n", survey.cells(), (made - start) / 1e6,
            (read - made) / 1e6 / (survey.cells() / 512.0), (System.nanoTime() - read) / 1e3 / 10_000);
    }
}
