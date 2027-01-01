// SPDX-License-Identifier: Apache-2.0
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.client.armory.EdgeTrail;
import com.miophas.singularity_iteration.common.client.armory.GunFlash;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.handheld.HandLight;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * 0.1.11.465: the light of the weapons for the lab, drawn by the code of the mod itself: {@link Pen}, {@link EdgeTrail}, {@link HandLight} and the
 * shot of {@link GunFlash} write their corners here instead of into the buffers of the game. Nothing of the game is started; only its
 * classes for a vector and for chance are read. Called by Lab through reflection, when the mod has been compiled.
 */
public final class FxLab {
    private FxLab() {}

    /** Takes the corners: place, uv, colour, kind, along. */
    private static final class Corners implements VertexConsumer {
        final List<Float> out = new ArrayList<>();
        private void put(float... v) { for (float f : v) out.add(Math.round(f * 1e5F) / 1e5F); }
        @Override public VertexConsumer addVertex(float x, float y, float z) { put(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { put(r / 255F, g / 255F, b / 255F, a / 255F); return this; }
        @Override public VertexConsumer setUv(float u, float v) { put(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { put(u, v / 1000F); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    private static Vec3 vec(JsonArray a) { return new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()); }

    /** {@code text}: {eye, draw: [{kind, ...}]}. */
    public static String draw(String text) {
        JsonObject q = JsonParser.parseString(text).getAsJsonObject();
        Vec3 eye = vec(q.getAsJsonArray("eye"));
        Corners corners = new Corners();
        Pen pen = new Pen(corners, false, 1);
        for (var e : q.getAsJsonArray("draw")) {
            JsonObject o = e.getAsJsonObject();
            float age = o.has("age") ? o.get("age").getAsFloat() : 0, z = o.has("size") ? o.get("size").getAsFloat() : 1, power = o.has("power") ? o.get("power").getAsFloat() : 0.7F;
            float[] rgb = o.has("rgb") ? GunFlash.flame(Integer.parseInt(o.get("rgb").getAsString(), 16)) : null;
            int seed = o.has("seed") ? o.get("seed").getAsInt() : 5;
            Vec3 at = o.has("at") ? vec(o.getAsJsonArray("at")).subtract(eye) : null, way = o.has("way") ? vec(o.getAsJsonArray("way")).normalize() : null;
            switch (o.get("kind").getAsString()) {
                case "blade" -> {
                    EdgeTrail trail = new EdgeTrail();
                    for (var f : o.getAsJsonArray("path")) {
                        JsonArray a = f.getAsJsonArray();
                        float dt = a.get(0).getAsFloat();
                        trail.age(dt);
                        if (a.size() < 7) trail.rests();
                        else trail.sweep(new Vec3(a.get(1).getAsDouble(), a.get(2).getAsDouble(), a.get(3).getAsDouble()), new Vec3(a.get(4).getAsDouble(), a.get(5).getAsDouble(), a.get(6).getAsDouble()), rgb);
                    }
                    trail.draw(pen, eye.scale(-1), o.get("strength").getAsFloat(), z);
                }
                case "shot" -> GunFlash.shot(pen, seed, power, rgb, age, at, way, z, true);
                case "spool" -> pen.gather(seed, age, at, rgb, z);
                case "exhaust" -> HandLight.exhaust(pen, seed, rgb, age, at, way);
                case "tail" -> HandLight.burning(pen, at, way, seed, age);
                case "blast" -> HandLight.blast(pen, at, way, o.get("reach").getAsFloat(), seed, age);
                case "grind" -> HandLight.grind(pen, at, way, 0, 1000, seed, age + 20, z);
                default -> throw new IllegalArgumentException(o.toString());
            }
        }
        return new Gson().toJson(corners.out);
    }
}
