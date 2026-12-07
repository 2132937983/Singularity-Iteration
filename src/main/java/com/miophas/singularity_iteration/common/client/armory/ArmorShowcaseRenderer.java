package com.miophas.singularity_iteration.common.client.armory;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlock;
import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ShowcasePodRules;
import com.miophas.singularity_iteration.common.client.render.RenderTypeTextures;
import com.miophas.singularity_iteration.common.client.suit.nano.NanoRender;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.miophas.singularity_iteration.common.client.render.MeshBlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Rotations;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Holo display projector (0.1.8.0, was the Armor Showcase pedestal).
 *
 * <p>The outfit is a hologram: the mannequin body is not drawn. 0.1.10.30 (A-2): the gear is drawn twice through buffer
 * wrappers ({@link HoloSource}): a translucent, full-bright cyan body with the gear's own texture
 * ({@link RenderTypeTextures}; up to 0.1.10.29 an opaque tinted copy) and an additive hologram grid. A scan band rises
 * through the figure, horizontal slices jump aside now and then, and when the projected outfit changes the figure is
 * built up from the feet along a bright scan line. Over it, the projector adds additive effects: a light fan from the
 * emitter, scan rings that rise through the figure, a flicker, and a soft ground glow. Every armour, dyed layer, custom
 * armour model from other mods, trim and held item still renders through the vanilla armour stand renderer.
 *
 * <p>0.1.10.31 (A-3): a projector can show the outfit physically instead: the real gear (world light) on the visible graphite
 * mannequin, held by a mechanical cradle ({@link ShowcaseCradle}) that unfolds when the mode is switched; the suit glow of a
 * nano or quantum suit breathes on it. Only the emitter ring of the projector effects stays.
 *
 * <p>0.1.11.292: the projector is a two-block glass display pod. The figure stands at 0.64 size on its turntable; edge strips, the
 * turntable ring and a faint inner glow take the colour of the suit (quantum ice blue, nano green, else cyan); ten lights on the
 * front show the average charge of the shown pieces; an empty pod shows a faint flickering outline of the mannequin; the iris in
 * the top cap opens for pieces that launch from the pod.
 *
 * <p>Facing follows the block and the 45 degree turntable steps, and the mannequin turns to a player within three blocks; while
 * powered by redstone the turntable spins (one turn in 8 s). The label (name tag, linked suit name or "EXT-n" of a docked
 * projector) floats above the pod.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.miophas.singularity_iteration.common.Singularity_Iteration.MOD_ID,
    value = net.neoforged.api.distmarker.Dist.CLIENT)
public class ArmorShowcaseRenderer implements MeshBlockEntityRenderer<ArmorShowcaseBlockEntity> {
    static final Identifier MANNEQUIN = Identifier.fromNamespaceAndPath("siteration", "textures/entity/armory_mannequin.png");

    private final BlockEntityRendererProvider.Context context;
    private final Map<ArmorShowcaseBlockEntity, ArmorStand> stands = new WeakHashMap<>();
    /** 0.1.10.30: per projector {outfit hash, game time when it changed} (the build-up). */
    private final Map<ArmorShowcaseBlockEntity, long[]> builds = new WeakHashMap<>();
    /** 0.1.10.31: per projector {shown mode (1 physical), game time of the switch} (the cradle unfolds). */
    private final Map<ArmorShowcaseBlockEntity, long[]> modes = new WeakHashMap<>();
    /** 0.1.11.292: per pod {yaw of the turntable, time of the last frame}. */
    private final Map<ArmorShowcaseBlockEntity, float[]> turns = new WeakHashMap<>();
    /** Build-up time, ticks. */
    static final float BUILD_TICKS = 24F;
    private static MannequinRenderer renderer;

    public ArmorShowcaseRenderer(BlockEntityRendererProvider.Context context) {
        this.context = context;
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void createMannequin(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) {
        renderer = new MannequinRenderer(event.getContext());
    }

    static MannequinRenderer renderer() {
        return renderer;
    }

    @Override
    public void render(ArmorShowcaseBlockEntity showcase, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (showcase.getLevel() == null) return;
        ArmorStand stand = stands.computeIfAbsent(showcase, s -> mannequin(s));
        boolean any = false;
        long hash = 1;
        float charge = 0;
        int charged = 0;
        String accentPath = "";
        for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
            ItemStack want = showcase.display().get(piece.column());
            any |= !want.isEmpty();
            hash = hash * 31 + (want.isEmpty() ? 0 : net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(want.getItem()) + 1);
            if (!ItemStack.matches(want, stand.getItemBySlot(piece.slot))) stand.setItemSlot(piece.slot, want.copy());
            if (want.isEmpty() || piece.slot.getType() != net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            if (accentPath.isEmpty() || piece == ArmoryPiece.CHEST)
                accentPath = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(want.getItem()).getPath();
            float f = ArmoryItemEnergy.fraction(want);
            if (f >= 0) { charge += f; charged++; }
        }
        int accent = ShowcasePodRules.accent(accentPath);
        int leds = ShowcasePodRules.leds(charged == 0 ? -1F : charge / charged);
        var state = showcase.getBlockState();
        float time = showcase.getLevel().getGameTime() + partialTick;
        float facing = state.hasProperty(ArmorShowcaseBlock.FACING) ? state.getValue(ArmorShowcaseBlock.FACING).toYRot() : 0;
        boolean powered = state.hasProperty(ArmorShowcaseBlock.POWERED) && state.getValue(ArmorShowcaseBlock.POWERED);
        float yaw = turntable(showcase, facing + showcase.rotation(), powered, time);
        stand.setYRot(yaw); stand.yRotO = yaw;
        stand.yBodyRot = yaw; stand.yBodyRotO = yaw;
        stand.yHeadRot = yaw; stand.yHeadRotO = yaw;

        // flicker: brief dips, different per projector
        long seed = showcase.getBlockPos().asLong();
        float flicker = 0.88F + 0.12F * (float) Math.sin(time * 0.37 + seed);
        if (((long) (time / 3) * 2654435761L + seed) % 97 == 0) flicker *= 0.55F;
        // 0.1.10.30: a new outfit builds up from the feet (not when the projector first comes into view)
        long[] build = builds.computeIfAbsent(showcase, s -> new long[]{Long.MIN_VALUE, Long.MIN_VALUE});
        if (build[0] != hash) {
            build[1] = build[0] == Long.MIN_VALUE ? Long.MIN_VALUE : showcase.getLevel().getGameTime();
            build[0] = hash;
        }
        float buildAge = build[1] == Long.MIN_VALUE ? BUILD_TICKS : showcase.getLevel().getGameTime() - build[1] + partialTick;
        float buildY = buildAge < BUILD_TICKS ? -0.05F + 2.15F * (buildAge / BUILD_TICKS) : -1F;
        // 0.1.10.31: the fake stand ticks with the world (the suit glow breathes, its band runs)
        stand.tickCount = (int) (showcase.getLevel().getGameTime() & 0x3FFFFFFF);
        boolean physical = showcase.physical();
        long[] mode = modes.computeIfAbsent(showcase, s -> new long[]{physical ? 1 : 0, Long.MIN_VALUE});
        if (mode[0] != (physical ? 1 : 0)) {
            mode[0] = physical ? 1 : 0;
            mode[1] = showcase.getLevel().getGameTime();
        }
        // 0.1.11.292: the figure stands on the turntable of the pod, at 0.64 size
        float scale = ShowcasePodRules.FIGURE_SCALE, figureY = ShowcasePodRules.FIGURE_Y;
        if (!ArmoryRenderer.suitsShown(showcase.getBlockPos())) {
            // 0.1.11.298: far off (or the shadow pass): the pod without its figure
        } else if (physical) {
            // 0.1.10.31 (A-3): the real gear on the visible mannequin and its cradle, in the light of the world
            int lit = LevelRenderer.getLightCoords(showcase.getLevel(), showcase.getBlockPos().above());
            float unfold = mode[1] == Long.MIN_VALUE ? ShowcaseCradle.UNFOLD_TICKS : showcase.getLevel().getGameTime() - mode[1] + partialTick;
            stand.setInvisible(false);
            pose.pushPose();
            pose.translate(0.5, figureY, 0.5);
            pose.scale(scale, scale, scale);
            renderer().render(stand, yaw, partialTick, pose, buffers, lit);
            ShowcaseCradle.draw(pose, buffers, yaw, lit, unfold, time);
            pose.popPose();
        } else {
            // empty: a faint, flickering outline of the mannequin waits in the pod
            stand.setInvisible(any);
            pose.pushPose();
            pose.translate(0.5, figureY, 0.5);
            pose.scale(scale, scale, scale);
            float f = any ? flicker : flicker * (0.32F + 0.1F * (float) Math.sin(time * 0.21 + seed));
            Holo holo = new Holo(new org.joml.Matrix4f(pose.last().pose()).invert(), f, time, any ? buildY : -1F, slices(seed, time));
            renderer().render(stand, yaw, partialTick, pose, new HoloSource(buffers, holo, false), LightCoordsUtil.FULL_BRIGHT);
            // 0.1.10.32 (P-3): the grid is a whole-body pass within the frame budget (the body always draws)
            if (com.miophas.singularity_iteration.common.client.render.FxBudget.allow(-1 - (int) (showcase.getBlockPos().asLong() & 0x3FFFFFFF),
                    net.minecraft.world.phys.Vec3.atCenterOf(showcase.getBlockPos())))
                renderer().render(stand, yaw, partialTick, pose, new HoloSource(buffers, holo, true), LightCoordsUtil.FULL_BRIGHT);
            pose.popPose();
        }
        int tier = com.miophas.singularity_iteration.common.client.render.FxBudget.tier(net.minecraft.world.phys.Vec3.atCenterOf(showcase.getBlockPos()));
        int above = LevelRenderer.getLightCoords(showcase.getLevel(), showcase.getBlockPos().above(2));
        float open = ArmoryRenderer.hatchAt(showcase.getLevel(), showcase.launchTop(), partialTick);
        ArmoryRenderer.irisAt(pose, buffers, POD_TOP + 0.002F, open, above, tier);
        glass(pose, buffers, state, LevelRenderer.getLightCoords(showcase.getLevel(), showcase.getBlockPos().above()));
        strips(pose, buffers, state, any, accent, leds);
        pod(pose, buffers, state, time, flicker, any, physical, showcase.docked(), accent, leds);
        if (any && !physical && buildY >= 0 && !com.miophas.singularity_iteration.common.client.render.IrisCompat.isShadowPass()) {
            // the build-up scan line
            VertexConsumer vc = com.miophas.singularity_iteration.common.client.render.SiFxBuffers.glow(buffers);
            ring(vc, pose.last().pose(), 0.5F, figureY + buildY * scale, 0.5F, 0.0F, 0.32F, 0.6F, 0.95F, 1F, 0.9F * flicker);
        }

        int labelLight = LevelRenderer.getLightCoords(showcase.getLevel(), showcase.getBlockPos().above(2));
        String label = showcase.label();
        if (!label.isEmpty()) renderLabel(label, pose, buffers, labelLight);
    }

    static final Identifier GLASS = Identifier.fromNamespaceAndPath("siteration", "textures/block/armory/armory_pod_glass.png");

    /**
     * 0.1.11.292: the four glass panes between the posts (drawn here, not in the block model: a translucent block layer would
     * paint the pod over its light strips).
     */
    private static void glass(PoseStack pose, MultiBufferSource buffers, net.minecraft.world.level.block.state.BlockState state, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityTranslucent(GLASS));
        PoseStack.Pose p = pose.last();
        float y0 = 9F / 16F, y1 = POD_TOP - 1.6F / 16F, a = 0.1F, b = 0.9F, in = 0.8F / 16F, out = 1F - in;
        pane(vc, p, a, in, b, in, y0, y1, 0, 0, -1, light);
        pane(vc, p, b, out, a, out, y0, y1, 0, 0, 1, light);
        pane(vc, p, in, b, in, a, y0, y1, -1, 0, 0, light);
        pane(vc, p, out, a, out, b, y0, y1, 1, 0, 0, light);
    }

    /** One pane from (x0, z0) to (x1, z1), both faces. */
    private static void pane(VertexConsumer vc, PoseStack.Pose p, float x0, float z0, float x1, float z1, float y0, float y1,
                             float nx, float ny, float nz, int light) {
        float[][] c = {{x0, y0, z0, 0, 1}, {x1, y0, z1, 1, 1}, {x1, y1, z1, 1, 0}, {x0, y1, z0, 0, 0}};
        for (int side = 0; side < 2; side++) {
            for (int k = 0; k < 4; k++) {
                float[] v = c[side == 0 ? k : 3 - k];
                float s = side == 0 ? 1 : -1;
                vc.addVertex(p, v[0], v[1], v[2]).setColor(0xFFFFFFFF).setUv(v[3], v[4])
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx * s, ny * s, nz * s);
            }
        }
    }

    /** Top of the pod (blocks above its base), where the iris sits. */
    static final float POD_TOP = 2.0F;

    /**
     * 0.1.11.292: yaw of the mannequin: the turntable spins while powered (one turn in 8 s); otherwise it turns to a player
     * within {@link ShowcasePodRules#FACE_RANGE} blocks and back to its set rotation.
     */
    private float turntable(ArmorShowcaseBlockEntity showcase, float rest, boolean powered, float time) {
        if (powered) return rest + time * 360F / ShowcasePodRules.SPIN_TICKS;
        float target = rest;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        var center = net.minecraft.world.phys.Vec3.atBottomCenterOf(showcase.getBlockPos());
        double dx = camera.x - center.x, dz = camera.z - center.z;
        if (dx * dx + dz * dz <= ShowcasePodRules.FACE_RANGE * ShowcasePodRules.FACE_RANGE && dx * dx + dz * dz > 0.01)
            target = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
        float[] t = turns.computeIfAbsent(showcase, s -> new float[]{rest, time});
        t[0] = ShowcasePodRules.turnTowards(t[0], target, Math.min(4F, time - t[1]));
        t[1] = time;
        return t[0];
    }

    /**
     * 0.1.11.292: the light of the pod in the suit colour (additive): edge strips on the four posts, the base and the top cap,
     * the turntable ring, a faint glow inside the glass, rising scan rings and the charge lights on the front.
     */
    private static void pod(PoseStack pose, MultiBufferSource buffers, net.minecraft.world.level.block.state.BlockState state, float time,
                            float flicker, boolean any, boolean physical, boolean docked, int accent, int leds) {
        if (com.miophas.singularity_iteration.common.client.render.IrisCompat.isShadowPass()) return;
        VertexConsumer vc = com.miophas.singularity_iteration.common.client.render.SiFxBuffers.glow(buffers);
        float r = ((accent >> 16) & 255) / 255F, g = ((accent >> 8) & 255) / 255F, b = (accent & 255) / 255F;
        float strength = any ? 1F : 0.55F;
        float fy = ShowcasePodRules.FIGURE_Y;
        Matrix4f m = pose.last().pose();
        ring(vc, m, 0.5F, fy + 0.004F, 0.5F, 0.30F, 0.34F, r, g, b, 0.75F * strength);
        if (docked) ring(vc, m, 0.5F, fy + 0.005F, 0.5F, 0.20F, 0.23F, 0.3F, 1F, 0.6F, 0.45F);
        // a faint glow column inside the glass
        int seg = 16;
        for (int s = 0; s < seg; s++) {
            double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
            float x0 = 0.5F + (float) Math.cos(a0) * 0.34F, z0 = 0.5F + (float) Math.sin(a0) * 0.34F;
            float x1 = 0.5F + (float) Math.cos(a1) * 0.34F, z1 = 0.5F + (float) Math.sin(a1) * 0.34F;
            put(vc, m, x0, fy, z0, r, g, b, 0.10F * strength);
            put(vc, m, x1, fy, z1, r, g, b, 0.10F * strength);
            put(vc, m, x1, fy + 1.0F, z1, r, g, b, 0F);
            put(vc, m, x0, fy + 1.0F, z0, r, g, b, 0F);
            put(vc, m, x0, fy + 1.0F, z0, r, g, b, 0F);
            put(vc, m, x1, fy + 1.0F, z1, r, g, b, 0F);
            put(vc, m, x1, fy, z1, r, g, b, 0.10F * strength);
            put(vc, m, x0, fy, z0, r, g, b, 0.10F * strength);
        }
        if (any && !physical) {
            for (int k = 0; k < 2; k++) {
                float u = (time * 0.012F + k / 2F) % 1F;
                float y = fy + 0.03F + u * 1.22F;
                ring(vc, m, 0.5F, y, 0.5F, 0.30F, 0.34F, r, g, b, 0.4F * (float) Math.sin(Math.PI * u) * flicker);
            }
        }
    }

    static final Identifier STRIP = Identifier.fromNamespaceAndPath("siteration", "textures/block/armory/armory_pod_strip.png");

    /** 0.1.11.292: the light strips and the charge lights, solid and full bright in the suit colour (model space, front north). */
    private static void strips(PoseStack pose, MultiBufferSource buffers, net.minecraft.world.level.block.state.BlockState state,
                               boolean any, int accent, int leds) {
        float r = ((accent >> 16) & 255) / 255F, g = ((accent >> 8) & 255) / 255F, b = (accent & 255) / 255F;
        if (!any) { r *= 0.6F; g *= 0.6F; b *= 0.6F; }
        // model space (front = north) for the strips and the charge lights
        var facing = state.hasProperty(ArmorShowcaseBlock.FACING) ? state.getValue(ArmorShowcaseBlock.FACING) : net.minecraft.core.Direction.NORTH;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-(facing.toYRot() + 180F)));
        pose.translate(-0.5, 0, -0.5);
        Matrix4f m = pose.last().pose();
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(STRIP));
        float a = 1F;
        float e = -0.003F, f = 1.003F, w = 0.0125F;
        // vertical strips: the middle of both outer faces of each post
        for (float px : new float[]{0.05F, 0.95F}) {
            for (float pz : new float[]{0.05F, 0.95F}) {
                float fz = pz < 0.5F ? e : f, fx = px < 0.5F ? e : f;
                quadZ(vc, m, px - w, px + w, 0.68F, 1.80F, fz, r, g, b, a);
                quadX(vc, m, fx, pz - w, pz + w, 0.68F, 1.80F, r, g, b, a);
            }
        }
        // the base line and the line under the top cap, all round
        for (float[] band : new float[][]{{0.43F, 0.455F}, {1.895F, 1.915F}}) {
            quadZ(vc, m, 0F, 1F, band[0], band[1], e, r, g, b, a);
            quadZ(vc, m, 0F, 1F, band[0], band[1], f, r, g, b, a);
            quadX(vc, m, e, 0F, 1F, band[0], band[1], r, g, b, a);
            quadX(vc, m, f, 0F, 1F, band[0], band[1], r, g, b, a);
        }
        // charge lights, left to right
        for (int i = 0; i < ShowcasePodRules.LEDS; i++) {
            float x = 0.14F + i * 0.08F - 0.025F;
            boolean on = i < leds;
            quadZ(vc, m, x, x + 0.05F, 0.06F, 0.09F, -0.004F, on ? r : 0.16F, on ? g : 0.18F, on ? b : 0.21F, 1F);
        }
        pose.popPose();
    }

    /** A flat quad in the plane z (front or back), both sides. */
    private static void quadZ(VertexConsumer vc, Matrix4f m, float x0, float x1, float y0, float y1, float z, float r, float g, float b, float a) {
        solid(vc, m, x0, y0, z, r, g, b);
        solid(vc, m, x1, y0, z, r, g, b);
        solid(vc, m, x1, y1, z, r, g, b);
        solid(vc, m, x0, y1, z, r, g, b);        solid(vc, m, x0, y1, z, r, g, b);
        solid(vc, m, x1, y1, z, r, g, b);
        solid(vc, m, x1, y0, z, r, g, b);
        solid(vc, m, x0, y0, z, r, g, b);
    }

    /** A flat quad in the plane x (a side), both sides. */
    private static void quadX(VertexConsumer vc, Matrix4f m, float x, float z0, float z1, float y0, float y1, float r, float g, float b, float a) {
        solid(vc, m, x, y0, z0, r, g, b);
        solid(vc, m, x, y0, z1, r, g, b);
        solid(vc, m, x, y1, z1, r, g, b);
        solid(vc, m, x, y1, z0, r, g, b);        solid(vc, m, x, y1, z0, r, g, b);
        solid(vc, m, x, y1, z1, r, g, b);
        solid(vc, m, x, y0, z1, r, g, b);
        solid(vc, m, x, y0, z0, r, g, b);
    }

    private static void ring(VertexConsumer vc, Matrix4f m, float cx, float y, float cz, float r0, float r1,
                             float r, float g, float b, float a) {
        int seg = 24;
        for (int s = 0; s < seg; s++) {
            double a0 = s * Math.PI * 2 / seg, a1 = (s + 1) * Math.PI * 2 / seg;
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            put(vc, m, cx + x0 * r0, y, cz + z0 * r0, r, g, b, a);
            put(vc, m, cx + x1 * r0, y, cz + z1 * r0, r, g, b, a);
            put(vc, m, cx + x1 * r1, y, cz + z1 * r1, r, g, b, 0);
            put(vc, m, cx + x0 * r1, y, cz + z0 * r1, r, g, b, 0);
        }
    }

    private static void put(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, Math.max(0, Math.min(1, a)));
    }

    private static void solid(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, 1F).setUv(0.5F, 0.5F)
            .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static ArmorStand mannequin(ArmorShowcaseBlockEntity showcase) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, showcase.getLevel());
        stand.setNoBasePlate(true);
        stand.setShowArms(true);
        stand.setInvisible(true);      // hologram: only the projected gear is visible
        stand.setLeftArmPose(new Rotations(-8, 0, -6));
        stand.setRightArmPose(new Rotations(-12, 0, 8));
        stand.setPos(showcase.getBlockPos().getX() + 0.5, showcase.getBlockPos().getY() + ShowcasePodRules.FIGURE_Y, showcase.getBlockPos().getZ() + 0.5);
        return stand;
    }

    /** Suit name floating above the hologram. */
    private void renderLabel(String text, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        pose.pushPose();
        pose.translate(0.5, 2.25, 0.5);
        pose.mulPose(mc.gameRenderer.getMainCamera().rotation());
        pose.scale(0.022F, -0.022F, 0.022F);
        Matrix4f matrix = pose.last().pose();
        float x = -font.width(text) / 2.0F;
        int background = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        font.drawInBatch(text, x, 0, 0x20FFFFFF, false, matrix, buffers, Font.DisplayMode.SEE_THROUGH, background, light);
        font.drawInBatch(text, x, 0, 0xFF8FEFFF, false, matrix, buffers, Font.DisplayMode.NORMAL, 0, LightCoordsUtil.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ArmorShowcaseBlockEntity showcase) {
        var p = showcase.getBlockPos();
        return new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 1.5, p.getY() + 4.2, p.getZ() + 1.5);
    }

    @Override
    public int getViewDistance() { return 48; }

    /**
     * 0.1.10.30: two or three short horizontal slices that jump aside for three ticks, now and then (per projector):
     * {lower y, upper y, shift} triples in blocks above the figure's feet; empty most of the time.
     */
    static float[] slices(long seed, float time) {
        long bucket = (long) Math.floor(time / 60F);
        long h = (bucket * 0x9E3779B97F4A7C15L) ^ (seed * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 29;
        float start = bucket * 60F + Math.floorMod(h, 57);                // one moment in each 3 s window
        if (time < start || time > start + 3F || Math.floorMod(h >>> 8, 3) == 0) return new float[0];
        int n = 2 + (int) Math.floorMod(h >>> 16, 2);
        float[] out = new float[n * 3];
        for (int i = 0; i < n; i++) {
            long k = h >>> (20 + i * 9);
            float y = 0.1F + Math.floorMod(k, 190) / 100F;
            float height = 0.05F + Math.floorMod(k >>> 3, 12) / 100F;
            out[i * 3] = y;
            out[i * 3 + 1] = y + height;
            out[i * 3 + 2] = (Math.floorMod(k >>> 5, 2) == 0 ? -1 : 1) * (0.025F + Math.floorMod(k >>> 7, 4) / 100F);
        }
        return out;
    }

    /**
     * The state of one hologram frame: {@code inverse} maps the camera space back to the figure (blocks, y up from its feet);
     * {@code buildY} is the height of the build-up scan line (-1 when built).
     */
    record Holo(org.joml.Matrix4f inverse, float flicker, float time, float buildY, float[] slices) {
        /** 0 above the build line, 1 below it. */
        float visible(float y) {
            if (buildY < 0) return 1F;
            float d = buildY - y;
            return d <= 0 ? 0F : Math.min(1F, d / 0.06F);
        }

        /** The bright front of the build line. */
        float front(float y) {
            if (buildY < 0) return 0F;
            float d = (y - buildY) / 0.05F;
            return (float) Math.exp(-d * d);
        }

        /** The scan band that rises through the figure (every 3.3 s). */
        float band(float y) {
            float c = (time * 0.015F % 1F) * 2.3F;
            float d = (y - c) / 0.12F;
            return (float) Math.exp(-d * d);
        }

        /** Sideways shift (camera space x) of a slice at {@code y}. */
        float shift(float y) {
            for (int i = 0; i + 2 < slices.length; i += 3) if (y >= slices[i] && y <= slices[i + 1]) return slices[i + 2];
            return 0F;
        }
    }

    /**
     * Buffer source of one hologram pass: every render type of the gear is drawn again with its texture in a translucent
     * full-bright type (body) or in the additive hologram grid (grid). Types without a texture and the enchantment glint
     * draw nothing.
     */
    static final class HoloSource implements MultiBufferSource {
        private final MultiBufferSource delegate;
        private final Holo holo;
        private final boolean grid;

        HoloSource(MultiBufferSource delegate, Holo holo, boolean grid) {
            this.delegate = delegate;
            this.holo = holo;
            this.grid = grid;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            var texture = RenderTypeTextures.of(type);
            if (texture.isEmpty() || RenderTypeTextures.isGlint(texture.get())) return NOTHING;
            RenderType target = grid ? NanoRender.HOLOGRID_FINE : RenderTypes.entityTranslucentEmissive(texture.get());
            return new HoloVertex(delegate.getBuffer(target), holo, grid);
        }
    }

    /** A consumer that drops every vertex. */
    static final VertexConsumer NOTHING = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
        @Override public VertexConsumer setColor(int argb) {
            return setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        }
    };

    /**
     * Hologram vertex: the height above the figure's feet (through the inverse pose) sets the build-up, the scan band and the
     * slice shift of the vertex. Body: the gear colour tinted cyan, translucent. Grid: cyan light (additive).
     */
    static final class HoloVertex implements VertexConsumer {
        private final VertexConsumer delegate;
        private final Holo holo;
        private final boolean grid;
        private final org.joml.Vector3f local = new org.joml.Vector3f();
        private float y;

        HoloVertex(VertexConsumer delegate, Holo holo, boolean grid) {
            this.delegate = delegate;
            this.holo = holo;
            this.grid = grid;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            holo.inverse().transformPosition(x, y, z, local);
            this.y = local.y;
            delegate.addVertex(x + holo.shift(local.y), y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            float vis = holo.visible(y), front = holo.front(y), band = holo.band(y), f = holo.flicker();
            if (grid) {
                float k = Math.min(1F, (0.5F * vis + 0.55F * band * vis + 1.4F * front) * f);
                delegate.setColor((int) (90 * k), (int) (215 * k), (int) (255 * k), 255);
            } else {
                float k = (0.85F + 0.4F * band) * f;
                int a = (int) (255 * Math.min(1F, 0.36F * vis * f + 0.3F * front));
                delegate.setColor(Math.min(255, (int) (red * 0.5F * k + 40 * front)), Math.min(255, (int) (green * 0.92F * k + 60 * front)),
                    Math.min(255, (int) (blue * k + 60 * front)), a);
            }
            return this;
        }

        @Override public VertexConsumer setUv(float u, float v) { delegate.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { delegate.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { delegate.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { delegate.setNormal(x, y, z); return this; }
        @Override public VertexConsumer setLineWidth(float width) { delegate.setLineWidth(width); return this; }
        @Override public VertexConsumer setColor(int argb) {
            return setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        }
    }

    /**
     * Blades of SlashBlade: Resharped in the hands of the hologram (0.1.10.6). Resharped draws a
     * held blade only through its own player layer: for every hand display context its item
     * renderer draws nothing, so on the projector (an armour stand) the blade was invisible. This
     * layer draws the blade part of the blade model at the hand, held like a vanilla sword: the
     * grip in the fist, the tip along the item's up axis (as the handheld display transform puts
     * a sword), with the same size as the Armory flight ({@link SlashBladeResharpedBridge#MODEL_SCALE}).
     */
    static final class BladeHandLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<net.minecraft.client.renderer.entity.state.ArmorStandRenderState, net.minecraft.client.model.object.armorstand.ArmorStandArmorModel> {
        BladeHandLayer(net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.ArmorStandRenderState, net.minecraft.client.model.object.armorstand.ArmorStandArmorModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector collector, int light,
                net.minecraft.client.renderer.entity.state.ArmorStandRenderState state, float yaw, float pitch) {
            var geometry = new com.miophas.singularity_iteration.common.client.render.RenderGeometry();
            PoseStack modelPose = new PoseStack();
            renderHand(modelPose, geometry, light, state.rightHandItemStack, net.minecraft.world.entity.HumanoidArm.RIGHT, state);
            renderHand(modelPose, geometry, light, state.leftHandItemStack, net.minecraft.world.entity.HumanoidArm.LEFT, state);
            geometry.submit(pose, collector);
        }

        private void renderHand(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack,
                net.minecraft.world.entity.HumanoidArm arm, net.minecraft.client.renderer.entity.state.ArmorStandRenderState state) {
            if (!SlashBladeResharpedBridge.isBlade(stack)) return;
            pose.pushPose();
            // the frame of a held item, as vanilla ItemInHandLayer sets it up
            getParentModel().translateToHand(state, arm, pose);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90.0F));
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
            pose.translate((arm == net.minecraft.world.entity.HumanoidArm.LEFT ? -1 : 1) / 16.0F, 0.125F, -0.625F);
            // where the handheld display transform puts the grip of a sword, then the blade:
            // tip (-x of blade.obj) onto +y, leaning 10 degrees like a held sword
            pose.translate(0.0F, -0.19F, 0.11F);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-10.0F));
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90.0F));
            float s = SlashBladeResharpedBridge.MODEL_SCALE;
            pose.scale(s, s, s);
            pose.translate(-SlashBladeResharpedBridge.GRIP_X, 0, 0);
            SlashBladeResharpedBridge.renderBlade(stack, pose, buffers, light);
            pose.popPose();
        }
    }

    /** Armour stand renderer with the graphite mannequin texture (the body is invisible in hologram mode). */
    static final class MannequinRenderer extends ArmorStandRenderer {
        MannequinRenderer(EntityRendererProvider.Context context) {
            super(context);
            // 0.1.9.0: frame core attachments are part of the projected outfit
            addLayer(new com.miophas.singularity_iteration.common.client.suit.CoreAttachmentLayer<>(this));
            // 0.1.10.30: the light of a displayed nano or quantum suit
            addLayer(new com.miophas.singularity_iteration.common.client.suit.SuitGlowLayer<>(this));
            // 0.1.10.6: SlashBlade blades (their hand render contexts draw nothing on a non-player)
            addLayer(new BladeHandLayer(this));
        }

        public void render(ArmorStand stand, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            var state = createRenderState(stand, partialTick);
            state.bodyRot = yaw;
            state.yRot = yaw;
            state.lightCoords = light;
            state.outlineColor = 0;
            var camera = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
            com.miophas.singularity_iteration.common.client.render.NativeModelDraw.draw(pose, buffers,
                (transform, collector) -> submit(state, transform, collector, camera));
        }

        @Override
        public Identifier getTextureLocation(net.minecraft.client.renderer.entity.state.ArmorStandRenderState state) {
            return MANNEQUIN;
        }

        @Override
        protected boolean shouldShowName(ArmorStand stand, double distanceToCameraSq) {
            return false;
        }
    }
}
