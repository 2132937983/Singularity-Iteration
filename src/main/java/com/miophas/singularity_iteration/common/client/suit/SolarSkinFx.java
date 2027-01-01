package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.armament.Mounts;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPart;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.352 (nano audit N4): the solar skin can be seen.
 * <ul>
 *   <li>In open daylight a fine gold photovoltaic grid lies over the pieces that carry the skin (the helmet top and
 *   brow, the chestplate shoulders and upper chest); every few seconds a glint sweeps across it from the sun's side.</li>
 *   <li>Stepping into the sun the grid wakes from the top down with a quiet rising chime (own suit); stepping out of it
 *   the grid fades without a sound.</li>
 *   <li>The light follows the sun: brightest and white-gold at noon, dimmer and orange at dawn and dusk. The power made
 *   does not change.</li>
 *   <li>The HUD: a gold sun before "+N EU/s" and a gold flow at the rising end of the reserve arc while the skin works.</li>
 *   <li>Mk.II: twice as many cells with deep blue cell faces, brighter and more frequent glints, a higher chime.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SolarSkinFx {
    private SolarSkinFx() {}

    public static final int GOLD_RGB = 0xFFD740;
    private static final float[] NOON = {1F, 0.95F, 0.75F}, GOLD = {1F, 0.84F, 0.25F}, DUSK = {1F, 0.6F, 0.24F};
    private static final double RANGE = 48;
    /** Seconds of the wake, the fade; seconds out of the sun before the chime plays again. */
    static final float WAKE = 0.6F, FADE = 0.8F;
    static final int CHIME_GAP = 60;

    private static final class Track {
        boolean sun;
        long since = Long.MIN_VALUE, shadeSince = Long.MIN_VALUE;
    }

    private static final Int2ObjectOpenHashMap<Track> TRACKS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    /** The server's rule: day, no rain at the eyes, open sky. */
    public static boolean inSun(Level level, Player p) {
        BlockPos pos = BlockPos.containing(p.getEyePosition());
        return level.isDay() && !level.isRainingAt(pos) && level.canSeeSky(pos);
    }

    /** True while the local player's skin works (the HUD). */
    public static boolean working() {
        Player p = Minecraft.getInstance().player;
        if (p == null) return false;
        Track tr = TRACKS.get(p.getId());
        return tr != null && tr.sun;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        TRACKS.int2ObjectEntrySet().removeIf(e -> !(level.getEntity(e.getIntKey()) instanceof Player));
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) continue;
            int tier = NanoSuit.level(p, NanoPart.SOLAR_SKIN);
            if (tier <= 0) { TRACKS.remove(p.getId()); continue; }
            Track tr = TRACKS.computeIfAbsent(p.getId(), k -> new Track());
            boolean sun = inSun(level, p);
            if (sun == tr.sun) continue;
            tr.sun = sun;
            if (sun) {
                if (p == mc.player && now - tr.shadeSince >= CHIME_GAP) {
                    boolean mk2 = SuitModules.tier(p, SuitModuleType.MICRO_CAPACITOR) >= 2;
                    level.playLocalSound(p.getX(), p.getEyeY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.15F,
                        mk2 ? 2.0F : 1.8F, false);
                }
                tr.since = now;
            } else {
                tr.since = now;
                tr.shadeSince = now;
            }
        }
    }

    /** Sun height factor 0 (horizon) .. 1 (noon). */
    static float height(Level level, float partial) {
        return Mth.clamp(Mth.cos(level.getSunAngle(partial)), 0F, 1F);
    }

    /** Grid colour for a sun height. */
    static float[] colour(float h) {
        return h > 0.6F ? mix(GOLD, NOON, (h - 0.6F) / 0.4F) : mix(DUSK, GOLD, h / 0.6F);
    }

    private static float[] mix(float[] a, float[] b, float k) {
        return new float[]{Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])};
    }

    /** Light of a grid row at {@code row} (0 top .. 1 bottom): waking from the top, fading as a whole. */
    static float lit(Track tr, double time, float row) {
        float s = (float) (time - tr.since) / 20F;
        if (tr.sun) return Mth.clamp((s / WAKE) * 1.6F - row * 0.6F, 0F, 1F);
        return Mth.clamp(1 - s / FADE, 0F, 1F);
    }

    public static final class Layer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        public Layer(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            float k = PassiveModuleFx.strength();
            if (k <= 0 || entity.isInvisible() || !(entity instanceof Player p)) return;
            Track tr = TRACKS.get(p.getId());
            ClientLevel level = Minecraft.getInstance().level;
            if (tr == null || level == null) return;
            double time = level.getGameTime() + partial;
            if (!tr.sun && (time - tr.since) / 20F > FADE) return;
            float h = height(level, partial);
            float[] col = colour(h);
            float bright = (0.45F + 0.55F * h) * k;
            // the glint: a diagonal sweep from the side the sun is on (the sun moves over the x axis)
            float yaw = p.getViewYRot(partial) * Mth.DEG_TO_RAD;
            float sunX = -Mth.sin(level.getSunAngle(partial));
            float rightX = -Mth.cos(yaw);
            boolean fromRight = sunX * rightX < 0;
            int tierHead = SuitModules.tier(p.getItemBySlot(EquipmentSlot.HEAD), SuitModuleType.MICRO_CAPACITOR.id());
            int tierChest = SuitModules.tier(p.getItemBySlot(EquipmentSlot.CHEST), SuitModuleType.MICRO_CAPACITOR.id());
            if (tierHead == 0 && tierChest == 0) return;
            // Draw the tinted cells before requesting the glow buffer. Both types can share one builder.
            if (tierHead >= 2 || tierChest >= 2) {
                new Grid(p, SiFxBuffers.translucent(buffers), tr, time, col, bright, fromRight, true)
                    .draw(pose, getParentModel(), tierHead, tierChest);
            }
            new Grid(p, SiFxBuffers.glow(buffers), tr, time, col, bright, fromRight, false)
                .draw(pose, getParentModel(), tierHead, tierChest);
        }
    }

    /** One render pass over the solar cells. */
    private record Grid(LivingEntity who, VertexConsumer vertices, Track tr, double time, float[] col, float bright, boolean fromRight, boolean fill) {
        void draw(PoseStack pose, HumanoidModel<?> model, int tierHead, int tierChest) {
            int minTier = fill ? 2 : 1;
            if (tierHead >= minTier && model.head.visible) {
                pose.pushPose();
                Mounts.into(pose, model, model.head, 0);
                Matrix4f m = pose.last().pose();
                float e = 0.3175F, top = -0.5F - 0.0625F - 0.006F;
                // the top: rows run front to back
                face(model, model.head, m, new Vector3f(-e, top, -e), new Vector3f(2 * e, 0, 0), new Vector3f(0, 0, 2 * e), 4, 4, 0F, 0.5F, tierHead >= 2);
                // the brow band on the front, below the top
                face(model, model.head, m, new Vector3f(-e, top, -e - 0.001F), new Vector3f(2 * e, 0, 0), new Vector3f(0, 0.19F, 0), 4, 1, 0.5F, 1F, tierHead >= 2);
                pose.popPose();
            }
            if (tierChest >= minTier) {
                if (model.body.visible) {
                    pose.pushPose();
                    Mounts.into(pose, model, model.body, 0);
                    Matrix4f m = pose.last().pose();
                    face(model, model.body, m, new Vector3f(-0.3175F, -0.0625F, -0.195F), new Vector3f(0.635F, 0, 0), new Vector3f(0, 0.19F, 0), 4, 1, 0.4F, 1F, tierChest >= 2);
                    pose.popPose();
                }
                ModelPart[] arms = {model.rightArm, model.leftArm};
                float[][] xs = {{-0.255F, 0.13F}, {-0.13F, 0.255F}};
                for (int i = 0; i < 2; i++) {
                    if (!arms[i].visible) continue;
                    pose.pushPose();
                    Mounts.into(pose, model, arms[i], 0);
                    Matrix4f m = pose.last().pose();
                    float x0 = xs[i][0], x1 = xs[i][1], top = -0.125F - 0.0625F - 0.006F;
                    face(model, arms[i], m, new Vector3f(x0, top, -0.195F), new Vector3f(x1 - x0, 0, 0), new Vector3f(0, 0, 0.39F), 2, 2, 0F, 0.4F, tierChest >= 2);
                    pose.popPose();
                }
            }
        }

        /**
         * A grid over the face {@code o + u*U + v*V} (u, v in 0..1) of {@code cu x cv} cells (twice for Mk.II); its rows span
         * {@code row0..row1} of the piece's wake (0 top .. 1 bottom).
         */
        void face(HumanoidModel<?> model, ModelPart part, Matrix4f m, Vector3f base, Vector3f U, Vector3f V, int cu, int cv, float row0, float row1, boolean mk2) {
            if (mk2) { cu *= 2; cv *= 2; }
            float period = mk2 ? 44F : 64F;
            float sweep = (float) ((time % period) / period) * 1.6F - 0.3F;
            if (fromRight) sweep = 1 - sweep;
            Mounts.Plates on = Mounts.plates(who, model, part);
            int axis = U.y == 0 && V.y == 0 ? 1 : 2;                             // 0.1.11.469: each cell lies on the plate under it
            for (int r = 0; r < cv; r++) {
                float row = Mth.lerp((r + 0.5F) / cv, row0, row1);
                float a = SolarSkinFx.lit(tr, time, row) * bright;
                if (a <= 0.01F) continue;
                for (int c = 0; c < cu; c++) {
                    float u0 = c / (float) cu, u1 = (c + 1F) / cu, v0 = r / (float) cv, v1 = (r + 1F) / cv;
                    Vector3f o = new Vector3f(base), mid = new Vector3f(base).fma((u0 + u1) / 2, U).fma((v0 + v1) / 2, V);
                    float at = on.on(axis, -1, mid.x, mid.y, mid.z);
                    if (Float.isNaN(at)) continue;
                    o.setComponent(axis, at);
                    if (fill) {
                        cell(vertices, m, o, U, V, u0, u1, v0, v1, 0.08F, 0.19F, 0.42F, 0.45F * a / bright);
                        continue;
                    }
                    float g = Math.max(0, 1 - Math.abs((u0 + u1 + v0 + v1) / 4 - sweep) * 7) * (mk2 ? 0.8F : 0.55F);
                    if (g > 0.01F) cell(vertices, m, o, U, V, u0, u1, v0, v1, 1F, 1F, 1F, g * a);
                    // the cell outline: its top and left edges (the last row and column close the grid)
                    float w = mk2 ? 0.05F : 0.07F;
                    cell(vertices, m, o, U, V, u0, u1, v0, v0 + w / cv, col[0], col[1], col[2], 0.75F * a);
                    cell(vertices, m, o, U, V, u0, u0 + w / cu, v0, v1, col[0], col[1], col[2], 0.75F * a);
                    if (r == cv - 1) cell(vertices, m, o, U, V, u0, u1, 1 - w / cv, 1, col[0], col[1], col[2], 0.75F * a);
                    if (c == cu - 1) cell(vertices, m, o, U, V, 1 - w / cu, 1, v0, v1, col[0], col[1], col[2], 0.75F * a);
                }
            }
        }

        private static void cell(VertexConsumer vc, Matrix4f m, Vector3f o, Vector3f U, Vector3f V, float u0, float u1, float v0, float v1,
                                 float r, float g, float b, float a) {
            put(vc, m, o, U, V, u0, v0, r, g, b, a);
            put(vc, m, o, U, V, u1, v0, r, g, b, a);
            put(vc, m, o, U, V, u1, v1, r, g, b, a);
            put(vc, m, o, U, V, u0, v1, r, g, b, a);
        }

        private static void put(VertexConsumer vc, Matrix4f m, Vector3f o, Vector3f U, Vector3f V, float u, float v, float r, float g, float b, float a) {
            vc.addVertex(m, o.x + U.x * u + V.x * v, o.y + U.y * u + V.y * v, o.z + U.z * u + V.z * v).setColor(r, g, b, a);
        }
    }

    @SubscribeEvent
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new Layer<>(renderer));
        }
    }
}
