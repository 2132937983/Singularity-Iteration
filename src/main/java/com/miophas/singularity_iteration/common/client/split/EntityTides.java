// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.split;

import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.blade.HorizonMath;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 0.1.11.242 (SlashBlade collab R4): entities stretched by a black hole's tidal force. While it lasts the entity is recorded
 * every frame, as it moves ({@link EntitySplits#record}), and drawn with each point drawn toward the hole, the nearer the
 * more ({@link HorizonMath#tide}); it is not drawn otherwise. One that cannot be recorded keeps its own look.
 *
 * <p>0.1.11.298: recorded and cut into tiles once a game tick, not every frame; each frame only moves the corners, into
 * arrays kept from the last recording (it made up to ten thousand arrays a frame).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class EntityTides {
    private EntityTides() {}

    private static final int MAX = 24;

    /** How strong a tide is now (0 to 1); below 0 it is over. */
    @FunctionalInterface
    public interface Strength { float at(float partial); }

    private record Tide(Vec3 hole, Set<Entity> entities, Strength strength) {}

    private static final List<Tide> TIDES = ClientState.perLevel(new ArrayList<>());
    /** The entities drawn here this frame. */
    private static final Set<Entity> HIDDEN = ClientState.perLevel(new HashSet<>());

    /** An entity cut into tiles at one tick: the tiles as recorded, and the faces drawn, whose corners each frame moves. */
    private static final class Cut {
        long tick = Long.MIN_VALUE;
        final List<float[]> tiles = new ArrayList<>();
        final List<SplitMesh.Face> faces = new ArrayList<>();
    }

    private static final Map<Entity, Cut> CUTS = ClientState.perLevel(new IdentityHashMap<>());

    public static boolean hides(Entity entity) { return !HIDDEN.isEmpty() && HIDDEN.contains(entity); }

    public static void add(Vec3 hole, List<Entity> entities, Strength strength) {
        Minecraft mc = Minecraft.getInstance();
        Set<Entity> set = new HashSet<>();
        for (Entity e : entities) if (e != mc.player && !e.isInvisible() && !e.isMultipartEntity() && set.size() < MAX) set.add(e);
        if (!set.isEmpty()) TIDES.add(new Tide(hole, set, strength));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        TIDES.removeIf(t -> level == null || t.strength.at(0) < 0);
        for (Tide t : TIDES) t.entities.removeIf(e -> e.isRemoved() || e.level() != level);
        HIDDEN.clear();
        for (Tide t : TIDES) if (t.strength.at(0) > 0.01F) HIDDEN.addAll(t.entities);
        CUTS.keySet().retainAll(HIDDEN);
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (HIDDEN.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || IrisCompat.isShadowPass()) return;
        Minecraft mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        for (Tide t : TIDES) {
            float strength = Math.max(0, t.strength.at(partial));
            for (var it = t.entities.iterator(); it.hasNext(); ) {
                Entity e = it.next();
                if (!HIDDEN.contains(e) || EntitySplits.hides(e) || EntityShatters.hides(e)) continue;
                Cut cut = CUTS.computeIfAbsent(e, k -> new Cut());
                long now = e.level().getGameTime();
                if (cut.tick != now) {
                    SplitMesh mesh = EntitySplits.record(mc, e, partial);
                    if (mesh == null) {   // it keeps its own look from the next frame on
                        it.remove();
                        HIDDEN.remove(e);
                        CUTS.remove(e);
                        continue;
                    }
                    cut(mesh, cut, 0.3F * SplitMotion.scale(e.getBbWidth()));
                    cut.tick = now;
                }
                Vec3 origin = e.getPosition(partial);
                List<SplitMesh.Face> faces = stretch(cut, t.hole.subtract(origin), strength);
                pose.pushPose();
                pose.translate(origin.x - cam.x, origin.y - cam.y, origin.z - cam.z);
                EntitySplits.draw(buffers, pose, faces);
                pose.popPose();
            }
        }
        buffers.endBatch();
    }

    private static void cut(SplitMesh mesh, Cut cut, float size) {
        mesh.faces.sort(Comparator.comparingInt(f -> System.identityHashCode(f.type())));
        boolean fine = mesh.faces.size() < 500;   // a long face can only bend where it has corners
        cut.tiles.clear();
        cut.faces.clear();
        for (SplitMesh.Face f : mesh.faces)
            for (float[] tile : fine ? ShatterTiles.tiles(f.poly(), size) : List.of(f.poly())) {
                cut.tiles.add(tile);
                cut.faces.add(new SplitMesh.Face(f.type(), tile.clone(), f.overlay(), f.light()));
            }
    }

    private static List<SplitMesh.Face> stretch(Cut cut, Vec3 hole, float strength) {
        for (int i = 0; i < cut.tiles.size(); i++) {
            float[] tile = cut.tiles.get(i), drawn = cut.faces.get(i).poly();
            System.arraycopy(tile, 0, drawn, 0, tile.length);   // colour, texture and light as recorded
            for (int o = 0; o < tile.length; o += SplitClip.STRIDE) {
                double x = tile[o] - hole.x, y = tile[o + 1] - hole.y, z = tile[o + 2] - hole.z;
                float k = HorizonMath.tide(Math.sqrt(x * x + y * y + z * z), strength);
                drawn[o] = (float) (hole.x + x * k);
                drawn[o + 1] = (float) (hole.y + y * k);
                drawn[o + 2] = (float) (hole.z + z * k);
            }
        }
        return cut.faces;
    }

    /** For the capture scene: how many entities are stretched. */
    public static int count() { return HIDDEN.size(); }
}
