// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.advent.hand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** 0.1.11.464: the things in the hand, all of them, without the game. */
class HandheldTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/mio_icif");
    private static final Path LIST = Path.of("src/main/java/com/miophas/singularity_iteration/common/client/handheld/Handhelds.java");

    private static TreeMap<String, Rig> rigs() throws IOException {
        TreeMap<String, Rig> all = new TreeMap<>();
        try (var files = Files.list(ASSETS.resolve("handheld"))) {
            for (Path p : files.toList()) {
                String name = p.getFileName().toString().replace(".json", "");
                all.put(name, new Rig(name, JsonParser.parseString(Files.readString(p)).getAsJsonObject()));
            }
        }
        return all;
    }

    private static Motion run(Rig rig, Motion.Input in, float seconds, int rate) {
        Motion m = new Motion();
        for (int i = 0; i < Math.round(seconds * rate); i++) m.step(1F / rate, rig.motor, in);
        return m;
    }

    private static Motion.Input idle() {
        Motion.Input in = new Motion.Input();
        in.energy = 1;
        return in;
    }

    @Test
    void everyListedThingHasItsModelAndItsPicture() throws IOException {
        Set<String> listed = new TreeSet<>();
        String source = Files.readString(LIST);
        Matcher m = Pattern.compile("\"(item_[a-z_]+)\"").matcher(source.substring(source.indexOf("NAMES = Set.of("), source.indexOf("private static final Map<String, Optional<Rig>> RIGS")));
        while (m.find()) listed.add(m.group(1));
        assertEquals(listed, rigs().keySet());
        for (String name : listed) assertTrue(Files.exists(ASSETS.resolve("textures/item/handheld/" + name + ".png")), name);
    }

    @Test
    void theModelsAreSound() throws IOException {
        for (Rig rig : rigs().values()) {
            BufferedImage skin = ImageIO.read(ASSETS.resolve("textures/item/handheld/" + rig.name + ".png").toFile());
            int faces = 0;
            for (Rig.Group g : rig.groups) {
                List<float[]> all = new ArrayList<>(List.of(g.quads));
                for (Rig.Lamp l : g.lamps) all.addAll(List.of(l.quads));
                faces += all.size() * (g.belt == null ? 1 : g.belt.count);
                for (float[] q : all) {
                    assertEquals(23, q.length, rig.name);
                    assertEquals(1, Math.sqrt(q[20] * q[20] + q[21] * q[21] + q[22] * q[22]), 0.01, rig.name + " " + g.name);
                    for (int i = 0; i < 20; i += 5) {
                        for (int k = 0; k < 5; k++) assertTrue(Float.isFinite(q[i + k]), rig.name);
                        assertTrue(q[i + 3] >= -1e-4 && q[i + 3] <= 1.0001 && q[i + 4] >= -1e-4 && q[i + 4] <= 1.0001, rig.name + " " + g.name);
                    }
                    // the middle of a face has a picture there
                    float u = (q[3] + q[8] + q[13] + q[18]) / 4, v = (q[4] + q[9] + q[14] + q[19]) / 4;
                    int x = Math.min(skin.getWidth() - 1, (int) (u * skin.getWidth())), y = Math.min(skin.getHeight() - 1, (int) (v * skin.getHeight()));
                    assertTrue(skin.getRGB(x, y) >>> 24 > 25, rig.name + " " + g.name + " " + x + "," + y);
                }
            }
            assertTrue(faces > 10 && faces < 900, rig.name + ": " + faces + " faces");
            if (rig.hold.hands > 1) assertNotNull(rig.sockets.get("fore"), rig.name);
        }
    }

    @Test
    void theMotionIsTheSameAtEveryFrameRate() throws IOException {
        for (Rig rig : rigs().values()) for (int scene = 0; scene < 3; scene++) {
            Motion.Input in = idle();
            in.works = in.bites = scene == 1;
            in.uses = scene == 2;
            in.aims = scene == 2;
            in.draw = scene == 2 ? 1 : 0;
            in.strokes = scene;
            Motion slow = run(rig, in, 1.5F, 20), fast = run(rig, in, 1.5F, 240);
            for (Channel c : Channel.values()) {
                if (c == Channel.SPIN || c == Channel.TIME) continue;        // an angle: only its speed counts
                assertEquals(fast.ch[c.ordinal()], slow.ch[c.ordinal()], 0.12F, rig.name + " " + c + " scene " + scene);
            }
        }
    }

    @Test
    void aBladeComesBackWithEverySecondBlow() throws IOException {
        Rig rig = rigs().get("item_tool_nanosaber");
        Motion m = new Motion();
        Motion.Input in = idle();
        in.crosses = true;
        m.step(0.05F, rig.motor, in);                   // the first look only learns how things stand
        StringBuilder seen = new StringBuilder();
        for (int blow = 0; blow < 4; blow++) {
            in.strokes++;
            m.step(0.01F, rig.motor, in);
            m.step(0.02F, rig.motor, in);
            float fore = m.ch[Channel.SWING.ordinal()], cross = m.ch[Channel.CROSS.ordinal()];
            seen.append(fore > 0 && (cross == 0 || fore < cross) ? 'F' : 'C');
            for (int i = 0; i < 9; i++) m.step(0.05F, rig.motor, in);
        }
        assertEquals("FCFC", seen.toString());
        for (int i = 0; i < 60; i++) m.step(0.05F, rig.motor, in);
        in.strokes++;
        m.step(0.03F, rig.motor, in);
        assertTrue(m.ch[Channel.SWING.ordinal()] > 0 && m.ch[Channel.CROSS.ordinal()] == 0, "after a pause it starts from its own side");
        for (int i = 0; i < 40; i++) m.step(0.05F, rig.motor, in);
        assertEquals(0, m.ch[Channel.SWING.ordinal()] + m.ch[Channel.CROSS.ordinal()], "and it comes to rest");
    }

    private static float[] shoulders(Rig rig, float[] ch, int side) {
        float yaw = rig.hold.body(ch, side, true), c = 5 * (float) Math.cos(yaw), z = side * 5 * (float) Math.sin(yaw);
        return new float[]{-side * c, 2, z, side * c, 2, -z};
    }

    private static Matrix4f hand(Rig rig, float[] ch, float[] t, float[] shoulders, int side) {
        return new Matrix4f().translate(shoulders[0], shoulders[1], shoulders[2]).rotateZYX(t[2], t[1], t[0]).scale(16)
            .rotateX((float) -Math.PI / 2).rotateY((float) Math.PI).translate(side / 16F, 0.125F, -0.625F).mul(rig.hold.third(ch, side));
    }

    /** An arm of the game has no elbow and is as long as it is: the other hand is on the line from the grip to its place, as far out as it can be. */
    @Test
    void theOtherHandIsOnTheThing() throws IOException {
        StringBuilder bad = new StringBuilder();
        for (Rig rig : rigs().values()) {
            if (rig.hold.hands < 2) continue;
            for (int scene = 0; scene < 3; scene++) for (int side = -1; side <= 1; side += 2) {
                Motion.Input in = idle();
                in.works = scene == 1;
                in.aims = scene == 2 || scene == 1 && rig.sockets.containsKey("muzzle");
                in.uses = scene == 2;
                in.draw = scene == 2 ? 1 : 0;
                float[] ch = run(rig, in, 1, 60).ch;
                if (rig.hold.grips(ch) < 1) continue;
                Matrix4f[] at = rig.pose(ch, null);
                float[] shoulders = shoulders(rig, ch, side), t = rig.hold.arms(rig, ch, at, 0, 0, side > 0, shoulders, new float[6]);
                Matrix4f hand = hand(rig, ch, t, shoulders, side);
                Vector3f fore = hand.transformPosition(rig.hold.fore(rig, at, side)), grip = hand.transformPosition(rig.hold.palm(side));
                Vector3f palm = new Matrix4f().translate(shoulders[3], shoulders[4], shoulders[5]).rotateZYX(t[5], t[4], t[3]).transformPosition(new Vector3f(side, Hold.PALM_Y, 0));
                Vector3f way = new Vector3f(fore).sub(grip);
                float k = Math.max(0, Math.min(1, new Vector3f(palm).sub(grip).dot(way) / way.lengthSquared()));
                float off = palm.distance(new Vector3f(grip).fma(k, way)), apart = palm.distance(grip);
                if (off > 3.5F || apart < 3) bad.append(String.format("%s scene %d side %d: %.1f px beside it, hands %.1f apart, at %.2f of %.1f%n", rig.name, scene, side, off, apart, k, way.length()));
            }
        }
        assertEquals("", bad.toString());
    }

    /** What is aimed points where the eyes look, for those who look on too. */
    @Test
    void whatIsAimedPointsWhereTheEyesLook() throws IOException {
        StringBuilder bad = new StringBuilder();
        for (Rig rig : rigs().values()) {
            if (rig.sockets.get("muzzle") == null || rig.hold.hands < 2 || rig.name.contains("scanner")) continue;      // a scanner is read, not aimed
            for (int side = -1; side <= 1; side += 2) for (float look = -0.9F; look <= 0.9F; look += 0.9F) {
                Motion.Input in = idle();
                in.aims = in.uses = true;
                in.draw = 1;
                float[] ch = run(rig, in, 1, 60).ch, shoulders = shoulders(rig, ch, side);
                float[] t = rig.hold.arms(rig, ch, rig.pose(ch, null), look, 0, side > 0, shoulders, new float[6]);
                Vector3f way = hand(rig, ch, t, shoulders, side).transformDirection(new Vector3f(0, 0, -1)).normalize();
                float off = (float) Math.toDegrees(way.angle(new Vector3f(0, (float) Math.sin(look), -(float) Math.cos(look))));
                if (off > 8) bad.append(String.format("%s side %d look %.1f: %.1f degrees off %s%n", rig.name, side, look, off, way));
            }
        }
        assertEquals("", bad.toString());
    }

    /** What is only carried leaves the cross in the middle of the screen free (the hand is drawn with 70 degrees). */
    @Test
    void theMiddleOfTheViewIsFree() throws IOException {
        Matrix4f lens = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9F, 0.05F, 100);
        StringBuilder bad = new StringBuilder();
        for (Rig rig : rigs().values()) for (int side = -1; side <= 1; side += 2) {
            Motion m = run(rig, idle(), 1.5F, 60);
            Matrix4f[] at = rig.pose(m.ch, null);
            Matrix4f eye = new Matrix4f(lens).mul(rig.hold.first(m, 0, side));
            int in = 0;
            for (int i = 0; i < rig.groups.length; i++) {
                if (!rig.groups[i].shown(m.ch) || rig.groups[i].belt != null) continue;
                Matrix4f full = new Matrix4f(eye).mul(at[i]);
                for (float[] q : rig.groups[i].quads) {
                    Vector3f c = full.transformProject(new Vector3f((q[0] + q[10]) / 2, (q[1] + q[11]) / 2, (q[2] + q[12]) / 2));
                    if (Math.abs(c.x) < 0.06F && Math.abs(c.y) < 0.1F) in++;
                }
            }
            if (in > 0) bad.append(rig.name).append(" side ").append(side).append(": ").append(in).append(" faces\n");
        }
        assertEquals("", bad.toString());
    }

    @Test
    void anotherBodyPointsWhatItAimsAlongItsArm() throws IOException {
        for (Rig rig : rigs().values()) {
            if (!rig.hold.steady || rig.sockets.get("muzzle") == null) continue;
            Vector3f way = rig.hold.plain(1).transformDirection(new Vector3f(0, 0, -1)).normalize();
            assertEquals(-1, way.z, 1e-3, rig.name);
        }
        assertFalse(rigs().get("item_tool_nanosaber").hold.steady);
    }

    /** 0.1.11.465: what a blade hits holds it up for a moment, as long at every rate of pictures; the next blow is free of it. */
    @Test
    void aHitHoldsTheBladeUp() throws Exception {
        Rig.Motor m = rigs().get("item_tool_nanosaber").motor;
        float[] ends = new float[3];
        int[] rates = {30, 144, 1000};
        for (int k = 0; k < rates.length; k++) {
            Motion free = new Motion(), held = new Motion();
            Motion.Input in = new Motion.Input();
            in.crosses = true;
            free.step(0, m, in);
            held.step(0, m, in);
            in.strokes = 1;
            free.step(0, m, in);
            held.step(0, m, in);
            assertTrue(held.struck(m, false) > 0.05F, "the edge is not there yet");
            float dt = 1F / rates[k], t = 0;
            for (; t < 0.2F; t += dt) { free.step(Math.min(dt, 0.2F - t), m, in); held.step(Math.min(dt, 0.2F - t), m, in); }
            float a = free.ch[Channel.SWING.ordinal()], b = held.ch[Channel.SWING.ordinal()];
            assertTrue(a - b > 0.08F && a - b < 0.14F, "held up by " + (a - b) * m.blow());
            ends[k] = b;
        }
        assertEquals(ends[0], ends[2], 0.004F);
        assertEquals(ends[1], ends[2], 0.004F);
    }

    /** The word of a hit by someone else may come before the word of the blow: then it counts for the blow that begins. */
    @Test
    void aHitThatIsToldFirstCountsForTheNextBlow() throws Exception {
        Rig.Motor m = rigs().get("item_tool_nanosaber").motor;
        Motion told = new Motion();
        Motion.Input in = new Motion.Input();
        in.crosses = true;
        told.step(0, m, in);
        assertEquals(0, told.struck(m, false), 1.0E-6F);
        assertTrue(told.struck(m, true) > 0.05F);
        in.strokes = 1;
        told.step(0, m, in);
        told.step(0.2F, m, in);
        assertTrue(told.ch[Channel.SWING.ordinal()] < 0.2F / m.blow() - 0.08F);
        assertTrue(told.blows() == 1 && !told.backhand());
    }
}
