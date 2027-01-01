// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.1.11.461: the turrets unfold, aim, fire and fold up again. */
class TurretMotionTest {
    private static final Path MODELS = Path.of("src/main/resources/assets/mio_icif/models/block/producer");
    private static final float[] STILL = TurretMath.place();

    /** What a turret shows now: the place of each part. */
    private static Map<String, float[]> shown(java.util.function.Consumer<TurretMath.Parts> show) {
        Map<String, float[]> out = new HashMap<>();
        show.accept((name, place, fixed, floor, r, g, b, self) -> {
            for (float v : place) assertTrue(Float.isFinite(v), name);
            for (double c : new double[] {r, g, b, self}) assertTrue(c >= 0 && c <= 1.0001, name + " colour " + c);
            out.merge(name, place.clone(), (x, y) -> x);
        });
        return out;
    }

    /** The parts the model has, and those of them that are in the chunk mesh while it is closed. */
    private static Set<String> parts(String id, boolean resting) throws Exception {
        Set<String> out = new HashSet<>();
        for (var e : JsonParser.parseString(Files.readString(MODELS.resolve("block_" + id + ".json"))).getAsJsonObject().getAsJsonObject("rig").getAsJsonArray("parts")) {
            var part = e.getAsJsonObject();
            if (!resting || !part.has("still") || part.get("still").getAsBoolean()) out.add(part.get("name").getAsString());
        }
        return out;
    }

    private static Vec3 muzzle(GunMotion gun) { return TurretMath.at(gun.top, 8, 12.5, 0.5); }

    @Test
    void theRailGunIsReadyWhenTheServerFires() {
        for (Vec3 target : new Vec3[] {new Vec3(9, 1, 3), new Vec3(-4, 7, -12), new Vec3(0.5, 9, 0.6), new Vec3(-20, -6, 2)}) {
            GunMotion gun = new GunMotion();
            gun.lock(target.subtract(gun.eye()));
            for (int i = 0; i < 40; i++) gun.step(0.25, target.subtract(gun.eye()));
            assertEquals(GunMotion.OPENING, gun.open, 1.0E-6);
            assertEquals(15, gun.beat(), 0.01, "the clock stands at the end of the charge");
            Vec3 want = target.subtract(gun.eye()).normalize(), is = muzzle(gun).subtract(gun.eye()).normalize();
            if (Math.hypot(want.x, want.z) > 0.1) assertTrue(want.dot(is) > 0.95, "it looks at " + target + ", not " + is);
            gun.fire(0, target.subtract(gun.eye()));
            assertEquals(0, gun.beat(), 1.0E-6);
            // thrown back, the barrel lifts a little
            assertTrue(target.subtract(gun.eye()).normalize().dot(muzzle(gun).subtract(gun.eye()).normalize()) > 0.99);
        }
    }

    @Test
    void theRailGunFoldsUpCoolAndStraight() throws Exception {
        GunMotion gun = new GunMotion();
        Set<String> has = parts("laser_defense_tower", false), used = new HashSet<>();
        assertEquals(parts("laser_defense_tower", true), shown(p -> gun.show(p, true)).keySet(), "closed, it shows what the chunk shows");
        Vec3 target = new Vec3(7, 1.5, 4);
        gun.lock(target.subtract(gun.eye()));
        for (int t = 0; t < 200; t++) {
            if (t >= 10 && t < 55 && (t - 10) % 15 < 5) {
                gun.fire((t - 10) % 15, target.subtract(gun.eye()));
                used.addAll(shown(p -> gun.show(p, true)).keySet());
            }
            if (t == 56) gun.idle();
            for (int i = 0; i < 4; i++) {
                gun.step(0.25, t < 56 ? target.subtract(gun.eye()) : null);
                used.addAll(shown(p -> gun.show(p, true)).keySet());
                assertTrue(gun.heat <= 1 && gun.recoil <= 1.25);
                if (gun.open < 5) assertTrue(gun.heat < 0.12, "it closes only when its rails have cooled");
            }
        }
        assertEquals(0, gun.open);
        for (float[] place : shown(p -> gun.show(p, true)).values()) assertArrayEquals(STILL, place, 1.0E-5F);
        assertEquals(Math.rint(gun.yaw / (Math.PI / 2)), gun.yaw / (Math.PI / 2), 0.03, "it goes down square to its hull");
        assertTrue(has.containsAll(used), "the model lacks " + used.stream().filter(n -> !has.contains(n)).toList());
        assertTrue(used.contains("hot_top_8") && used.contains("live_top"), "it glowed from the shots and from the charge");
    }

    /** What is drawn while it closes has the colours of the chunk mesh that takes over. */
    @Test
    void closedTheyHaveTheColoursOfTheirModels() throws Exception {
        for (boolean powered : new boolean[] {false, true}) {
            colours("laser_defense_tower", powered, new GunMotion()::show);
            colours("sky_patrol_laser_tower", powered, new StarMotion(0)::show);
        }
    }

    private static void colours(String id, boolean powered, java.util.function.BiConsumer<TurretMath.Parts, Boolean> show) throws Exception {
        Map<String, com.google.gson.JsonArray> ramps = new HashMap<>();
        for (var e : JsonParser.parseString(Files.readString(MODELS.resolve("block_" + id + ".json"))).getAsJsonObject().getAsJsonObject("rig").getAsJsonArray("parts"))
            if (e.getAsJsonObject().has("light")) ramps.put(e.getAsJsonObject().get("name").getAsString(), e.getAsJsonObject().getAsJsonObject("light").getAsJsonArray("ramp"));
        int[] seen = {0};
        show.accept((name, place, fixed, floor, r, g, b, self) -> {
            var ramp = ramps.get(name);
            if (ramp == null) return;
            seen[0]++;
            int c = Integer.parseInt(ramp.get(powered ? ramp.size() - 1 : 0).getAsString(), 16);
            assertEquals((c >> 16 & 255) / 255.0, r, 0.02, name + " red");
            assertEquals((c >> 8 & 255) / 255.0, g, 0.02, name + " green");
            assertEquals((c & 255) / 255.0, b, 0.02, name + " blue");
            assertEquals(powered ? 1 : 0, self, 1.0E-6, name + " shines");
        }, powered);
        assertTrue(seen[0] >= 2, id);
    }

    @Test
    void eachShotEmptiesACell() {
        GunMotion gun = new GunMotion();
        Vec3 way = new Vec3(0, -1, -8);
        gun.lock(way);
        for (int i = 0; i < 40; i++) gun.step(0.25, way);
        for (int shot = 0; shot < 5; shot++) {
            gun.fire(shot, way);
            int[] dark = {0};
            gun.show((name, place, fixed, floor, r, g, b, self) -> { if (name.startsWith("cell") && self < 0.01) dark[0]++; }, true);
            assertEquals(shot + 1, dark[0]);
        }
    }

    @Test
    void theCrystalsComeBackToTheirSlots() throws Exception {
        for (double turned : new double[] {0, Math.PI / 2, Math.PI}) {
            StarMotion star = new StarMotion(turned);
            Set<String> has = parts("sky_patrol_laser_tower", false), used = new HashSet<>();
            assertEquals(parts("sky_patrol_laser_tower", true), shown(p -> star.show(p, true)).keySet());
            // a slot of the block that is turned with it
            Vec3 north = new Vec3(0, 0, -5.75 / 16);
            assertEquals(0, star.crystals[0].slot.subtract(0.5, star.crystals[0].slot.y, 0.5).distanceTo(new Vec3(-north.z * Math.sin(turned), 0, north.z * Math.cos(turned))), 1.0E-6);
            Vec3[] aims = {new Vec3(8, 1, 2), new Vec3(-5, 4, 6), new Vec3(2, 0, -9)};
            star.lock();
            for (int t = 0; t < 170; t++) {
                if (t == 10 || t == 25) star.fire(aims);
                if (t == 26) star.idle();
                for (int i = 0; i < 4; i++) {
                    star.step(0.25, t < 26 ? aims : new Vec3[0]);
                    used.addAll(shown(p -> star.show(p, true)).keySet());
                }
                if (t == 24) for (StarMotion.Crystal c : star.crystals) {
                    assertEquals(1, c.lock, 1.0E-6);
                    Vec3 want = aims[c.i % 3].subtract(c.at).normalize(), is = c.tip().subtract(c.tail()).normalize();
                    assertTrue(want.dot(is) > 0.98, "crystal " + c.i + " holds its target");
                    assertTrue(c.at.distanceTo(new Vec3(0.5, star.height, 0.5)) > 1, "in the ring");
                }
            }
            assertTrue(star.closed());
            assertTrue(has.containsAll(used));
        }
    }

    @Test
    void theRingKeepsToTheRoomItHas() {
        StarMotion star = new StarMotion(0);
        Vec3[] aims = {new Vec3(6, 1, 0)};
        star.room(2, 0.9);
        star.lock();
        for (int t = 0; t < 45; t++) {
            if (t % 15 == 10) star.fire(aims);
            for (int i = 0; i < 4; i++) star.step(0.25, aims);
            for (StarMotion.Crystal c : star.crystals) assertTrue(c.at.y < 2, "below the ceiling");
        }
        StarMotion low = new StarMotion(0);
        low.room(1, 2);
        low.lock();
        for (int t = 0; t < 45; t++) {
            if (t % 15 == 10) low.fire(aims);
            for (int i = 0; i < 4; i++) low.step(0.25, aims);
            for (StarMotion.Crystal c : low.crystals) assertEquals(0, c.at.distanceTo(c.slot), 1.0E-9, "under a block they stay in their slots");
            if (t == 39) assertEquals(1, low.crystals[3].lock, 1.0E-6, "and aim from there");
        }
    }

    @Test
    void aBoltEndsWhereItShould() {
        Vec3 a = new Vec3(1, 2, 3), b = new Vec3(9, 1, -4);
        Vec3[] p = TurretMath.bolt(a, b, 77, 0.11, 6);
        assertEquals(65, p.length);
        assertEquals(a, p[0]);
        assertEquals(b, p[64]);
        for (Vec3 at : p) assertTrue(at.distanceTo(a) + at.distanceTo(b) < a.distanceTo(b) * 1.5);
        assertArrayEquals(p, TurretMath.bolt(a, b, 77, 0.11, 6), "the same seed gives the same channel");
    }
}
