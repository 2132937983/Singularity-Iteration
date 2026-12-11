// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.render.FxLodRules;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.suit.LightTrailRules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Destiny Gundam "Mirage Colloid" / ZOE Jehuty / Sandevistan style True Posed Suit Afterimages.
 *
 * <p>Snapshots the flyer's actual posed 3D humanoid armor limbs, torso bank/pitch, and swept wing silhouette during
 * Phase Breach high-G turns, barrier break bursts, and Stage 4 Metric Slipstream, leaving trailing spectral suit
 * phantoms along the flight arc (never wireframe bounding boxes!).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class AfterimageFx {
    private AfterimageFx() {}

    private static final float GHOST_LIFE_TICKS = 11.0F;
    private static final int MAX_GHOSTS_PER_PLAYER = 7;

    private record LimbPose(float x, float y, float z, float rx, float ry, float rz) {
        static LimbPose of(ModelPart p) {
            return new LimbPose(p.x, p.y, p.z, p.xRot, p.yRot, p.zRot);
        }
    }

    private record PoseGhost(
        Vec3 worldPos, float bbHeight, float bodyYawDeg, float pitchDeg, float rollDeg,
        double birthTick, float wingUnfurl, float slipBlend, int index,
        LimbPose head, LimbPose body, LimbPose rightArm, LimbPose leftArm, LimbPose rightLeg, LimbPose leftLeg
    ) {}

    private static final class TrailHistory {
        final ArrayDeque<PoseGhost> ghosts = new ArrayDeque<>();
        int lastSampleTick = Integer.MIN_VALUE;
        int counter = 0;
    }

    private static final Int2ObjectOpenHashMap<TrailHistory> HISTORIES = new Int2ObjectOpenHashMap<>();
    private static ClientLevel lastLevel;

    public static void clear() {
        HISTORIES.clear();
    }

    /** Called from {@link ManeuverModeClient#applyLimbPose} right after all flight limb angles are computed. */
    public static void captureFromPose(Player player, float bodyPitchDeg, float bodyRollDeg,
                                       float giantWing, float slipBlend, float turnSpeedDegPerSec,
                                       HumanoidModel<?> model) {
        if (!(player.level() instanceof ClientLevel level) || !FcsClientConfig.photonFx()) return;
        if (FxBudget.tier(player) == FxLodRules.FAR) return;

        float sinceBreach = ManeuverModeClient.warpSince(player, 0F);
        boolean cobraBraking = ManeuverModeClient.brakeOf(player) > 0.42F && ManeuverModeClient.machOf(player) > 0.55;
        boolean slamming = ManeuverModeClient.isSlammingOf(player);
        boolean active = (giantWing > 0.30F && (Math.abs(turnSpeedDegPerSec) > 22.0F || (sinceBreach >= 0F && sinceBreach < 24F)))
            || slipBlend > 0.20F || cobraBraking || slamming;
        if (!active) return;

        int interval = slipBlend > 0.35F ? 2 : 3;
        TrailHistory h = HISTORIES.computeIfAbsent(player.getId(), k -> new TrailHistory());
        if (player.tickCount - h.lastSampleTick < interval) return;
        // Skip if too close to previous ghost so phantoms separate cleanly in space
        if (!h.ghosts.isEmpty() && h.ghosts.peekLast().worldPos.distanceToSqr(player.position()) < 1.15 * 1.15) return;

        h.lastSampleTick = player.tickCount;
        h.ghosts.addLast(new PoseGhost(
            player.position(), player.getBbHeight(), player.yBodyRot, bodyPitchDeg, bodyRollDeg,
            level.getGameTime(), giantWing, slipBlend, h.counter++,
            LimbPose.of(model.head), LimbPose.of(model.body),
            LimbPose.of(model.rightArm), LimbPose.of(model.leftArm),
            LimbPose.of(model.rightLeg), LimbPose.of(model.leftLeg)
        ));
        while (h.ghosts.size() > MAX_GHOSTS_PER_PLAYER) {
            h.ghosts.removeFirst();
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (!IrisCompat.isFxStage(event) || FcsClientConfig.classicFlightFx() || !FcsClientConfig.photonFx()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) { HISTORIES.clear(); lastLevel = mc.level; }
        if (mc.level == null || HISTORIES.isEmpty()) return;

        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = mc.level.getGameTime() + partial;
        HISTORIES.values().removeIf(h -> {
            while (!h.ghosts.isEmpty() && now - h.ghosts.peekFirst().birthTick > GHOST_LIFE_TICKS) {
                h.ghosts.removeFirst();
            }
            return h.ghosts.isEmpty();
        });
        if (HISTORIES.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        List<PoseGhost> all = new ArrayList<>();
        for (TrailHistory h : HISTORIES.values()) {
            all.addAll(h.ghosts);
        }
        if (all.isEmpty()) return;

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();

        // Pass 1: Translucent spectral body core (pitch-black singularity shadow in Metric Slipstream, deep cyan/violet in Breach)
        VertexConsumer bodyVc = SiFxBuffers.translucent(buffers);
        for (PoseGhost g : all) {
            renderGhost(pose, bodyVc, g, now, cam, false);
        }
        SiFxBuffers.endTranslucent(buffers);

        // Pass 2: Additive holographic armor shell & ghost Wing-of-Light streaks
        VertexConsumer glowVc = SiFxBuffers.glow(buffers);
        for (PoseGhost g : all) {
            renderGhost(pose, glowVc, g, now, cam, true);
        }
        SiFxBuffers.endGlow(buffers);
    }

    private static void renderGhost(PoseStack pose, VertexConsumer vc, PoseGhost g, double now, Vec3 cam, boolean additive) {
        float age = (float) Mth.clamp((now - g.birthTick) / GHOST_LIFE_TICKS, 0.0, 1.0);
        if (age >= 1.0F) return;
        Vec3 rel = g.worldPos.subtract(cam);
        double dist = rel.length();
        float nearFade = Mth.clamp((float) ((dist - 1.35) / 1.65), 0F, 1F);
        if (nearFade <= 0.01F) return;

        float lifeFade = (float) Math.pow(1.0F - age, 1.45) * nearFade;
        boolean slip = g.slipBlend > 0.35F;
        float[] glowCol = slip
            ? (g.index % 2 == 0 ? LightTrailRules.SLIPSTREAM_LINE : LightTrailRules.VIOLET_LINE)
            : (g.index % 2 == 0 ? LightTrailRules.CYAN_LINE : LightTrailRules.VIOLET_LINE);
        float[] fillCol = slip ? new float[]{0.02F, 0.005F, 0.04F} : new float[]{glowCol[0] * 0.45F, glowCol[1] * 0.45F, glowCol[2] * 0.65F};
        float alpha = lifeFade * (additive ? 0.38F : (slip ? 0.72F : 0.26F));
        if (alpha <= 0.006F) return;
        float[] col = additive ? glowCol : fillCol;

        pose.pushPose();
        pose.translate(rel.x, rel.y, rel.z);

        // Exact body-space maneuver transform matching ManeuverModeClient.onRenderPlayerPre
        float mid = g.bbHeight * 0.55F;
        pose.translate(0, mid, 0);
        float bodyYaw = (float) Math.toRadians(-g.bodyYawDeg);
        pose.mulPose(new Quaternionf()
            .rotateY(bodyYaw)
            .rotateX((float) Math.toRadians(g.pitchDeg))
            .rotateZ((float) Math.toRadians(g.rollDeg))
            .rotateY(-bodyYaw));
        pose.translate(0, -mid, 0);

        // Match LivingEntityRenderer's humanoid model space (16 model units = 0.9375 blocks, Y inverted from 1.501m)
        pose.mulPose(new Quaternionf().rotateY((float) Math.toRadians(180.0F - g.bodyYawDeg)));
        pose.scale(-0.9375F, -0.9375F, 0.9375F);
        pose.translate(0.0F, -1.501F, 0.0F);

        float expand = additive ? 0.55F : 0.15F; // armor plate thickness in 1/16 model pixels
        drawPartBox(pose, vc, g.head, -4F, -8F, -4F, 4F, 0F, 4F, expand, col, alpha);
        drawPartBox(pose, vc, g.body, -4F, 0F, -2F, 4F, 12F, 2F, expand + 0.25F, col, alpha);
        drawPartBox(pose, vc, g.rightArm, -3F, -2F, -2F, 1F, 10F, 2F, expand, col, alpha * 0.92F);
        drawPartBox(pose, vc, g.leftArm, -1F, -2F, -2F, 3F, 10F, 2F, expand, col, alpha * 0.92F);
        drawPartBox(pose, vc, g.rightLeg, -2F, 0F, -2F, 2F, 12F, 2F, expand, col, alpha * 0.88F);
        drawPartBox(pose, vc, g.leftLeg, -2F, 0F, -2F, 2F, 12F, 2F, expand, col, alpha * 0.88F);

        // Mirage Wing-of-Light spectral V-streaks attached to the ghost's dorsal pods!
        if (additive && g.wingUnfurl > 0.2F) {
            drawGhostWingFin(pose, vc, g.body, g.wingUnfurl, glowCol, alpha * 0.78F);
        }

        pose.popPose();
    }

    private static void drawPartBox(PoseStack pose, VertexConsumer vc, LimbPose p,
                                    float x0, float y0, float z0, float x1, float y1, float z1,
                                    float inflate, float[] c, float a) {
        pose.pushPose();
        pose.translate(p.x / 16.0F, p.y / 16.0F, p.z / 16.0F);
        if (p.rx != 0F || p.ry != 0F || p.rz != 0F) {
            pose.mulPose(new Quaternionf().rotateZYX(p.rz, p.ry, p.rx));
        }
        Matrix4f m = pose.last().pose();
        float lx0 = (x0 - inflate) / 16.0F, ly0 = (y0 - inflate) / 16.0F, lz0 = (z0 - inflate) / 16.0F;
        float lx1 = (x1 + inflate) / 16.0F, ly1 = (y1 + inflate) / 16.0F, lz1 = (z1 + inflate) / 16.0F;

        quad(vc, m, lx0, ly0, lz0, lx1, ly0, lz0, lx1, ly1, lz0, lx0, ly1, lz0, c, a);
        quad(vc, m, lx1, ly0, lz1, lx0, ly0, lz1, lx0, ly1, lz1, lx1, ly1, lz1, c, a);
        quad(vc, m, lx0, ly0, lz1, lx0, ly0, lz0, lx0, ly1, lz0, lx0, ly1, lz1, c, a * 0.9F);
        quad(vc, m, lx1, ly0, lz0, lx1, ly0, lz1, lx1, ly1, lz1, lx1, ly1, lz0, c, a * 0.9F);
        quad(vc, m, lx0, ly0, lz1, lx1, ly0, lz1, lx1, ly0, lz0, lx0, ly0, lz0, c, a * 0.85F);
        quad(vc, m, lx0, ly1, lz0, lx1, ly1, lz0, lx1, ly1, lz1, lx0, ly1, lz1, c, a * 0.85F);
        pose.popPose();
    }

    private static void drawGhostWingFin(PoseStack pose, VertexConsumer vc, LimbPose body,
                                         float unfurl, float[] c, float a) {
        pose.pushPose();
        pose.translate(body.x / 16.0F, body.y / 16.0F, body.z / 16.0F);
        if (body.rx != 0F || body.ry != 0F || body.rz != 0F) {
            pose.mulPose(new Quaternionf().rotateZYX(body.rz, body.ry, body.rx));
        }
        Matrix4f m = pose.last().pose();
        float span = 2.6F * unfurl;
        for (int side : new int[]{-1, 1}) {
            float rx = side * 0.22F, tx = side * (0.22F + span);
            vc.addVertex(m, rx, 0.14F, 0.20F).setColor(1F, 1F, 1F, a);
            vc.addVertex(m, tx, 0.95F, 0.75F).setColor(c[0], c[1], c[2], 0F);
            vc.addVertex(m, tx * 0.85F, 1.35F, 0.55F).setColor(c[0], c[1], c[2], 0F);
            vc.addVertex(m, rx, 0.58F, 0.22F).setColor(c[0], c[1], c[2], a * 0.55F);
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer vc, Matrix4f m,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float[] c, float a) {
        vc.addVertex(m, x0, y0, z0).setColor(c[0], c[1], c[2], a);
        vc.addVertex(m, x1, y1, z1).setColor(c[0], c[1], c[2], a);
        vc.addVertex(m, x2, y2, z2).setColor(c[0], c[1], c[2], a);
        vc.addVertex(m, x3, y3, z3).setColor(c[0], c[1], c[2], a);
    }
}
