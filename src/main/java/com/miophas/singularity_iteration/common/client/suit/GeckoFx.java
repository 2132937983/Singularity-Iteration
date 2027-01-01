package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.armament.Mounts;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.field.FieldGlow;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPart;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.349 (nano audit N4): the gecko setae can be seen.
 * <ul>
 *   <li>Climbing (sneaking up a wall): each step leaves a faint green hexagon print on the wall where a hand or boot pressed,
 *   fading in 2 s, with a soft sticky step (Mk.II prints brighter).</li>
 *   <li>Clinging: a thin green line lights round the soles; a Mk.I sliding down scrapes a faint vertical mark with a soft
 *   brushing sound; a Mk.II catching the wall opens a small green ring on it with a crisp click (it locks).</li>
 *   <li>On ice, soul sand or honey: each step flashes the sole and throws a few green specks; a sharp stop opens a small
 *   green ring at the feet with a light click.</li>
 *   <li>On powder snow: each step presses a shallow print that fades in 3 s and kicks up a few snow grains.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class GeckoFx {
    private GeckoFx() {}

    static final float[] GREEN = {0.61F, 0.88F, 0.36F}, BRIGHT = {0.84F, 1F, 0.69F};
    private static final double RANGE = 48;
    private static final RandomSource RANDOM = RandomSource.create();
    /** Ticks between two climbing steps, a print lasts, a ring lasts, a snow print lasts. */
    static final int STEP = 6, PRINT = 40, RING = 12, SNOW = 60;

    /** A mark in the world: a wall print, a scrape, a lock ring (on a wall face), a stop ring or a snow print (on the ground). */
    private record Mark(int kind, Vec3 at, Direction face, long born, float size, boolean bright) { }

    static final int PRINT_HEX = 0, SCRAPE = 1, LOCK = 2, STOP = 3, SNOW_PRINT = 4;
    private static final List<Mark> MARKS = ClientState.perLevel(new ArrayList<>());

    /** Per player: the last position, the step clock, the cling state, the walk since the last step. */
    private static final class Track {
        double lastY = Double.NaN, lastX, lastZ, walked, lastSpeed;
        int climbTicks, stepCount;
        boolean clinging;
        long clingSince = Long.MIN_VALUE, lastScrapeSound;
    }

    private static final Int2ObjectOpenHashMap<Track> TRACKS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    /** Reuse the tick's wall probe for both render passes. */
    static boolean gripping(Player p) {
        Track track = TRACKS.get(p.getId());
        return track != null && (track.clinging || track.climbTicks > 0) && p.isShiftKeyDown() && !p.onGround();
    }

    /** The wall the player leans on: the side whose neighbour blocks collide (null when none). */
    static Direction wallSide(Player p) {
        AABB box = p.getBoundingBox();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            AABB probe = box.move(d.getStepX() * 0.1, 0, d.getStepZ() * 0.1).deflate(0, 0.1, 0);
            if (!p.level().noCollision(p, probe)) return d;
        }
        return null;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        MARKS.removeIf(m -> now - m.born() > (m.kind() == SNOW_PRINT ? SNOW : m.kind() == PRINT_HEX || m.kind() == SCRAPE ? PRINT : RING));
        if (MARKS.size() > 300) MARKS.subList(0, MARKS.size() - 300).clear();
        TRACKS.int2ObjectEntrySet().removeIf(e -> !(level.getEntity(e.getIntKey()) instanceof Player));
        boolean fx = PassiveModuleFx.strength() > 0;
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) continue;
            int tier = NanoSuit.level(p, NanoPart.GECKO_SETAE);
            if (tier <= 0) { TRACKS.remove(p.getId()); continue; }
            Track tr = TRACKS.computeIfAbsent(p.getId(), k -> new Track());
            boolean mk2 = SuitModules.tier(p, SuitModuleType.SHOCK_GEL) >= 2;
            double dy = Double.isNaN(tr.lastY) ? 0 : p.getY() - tr.lastY;
            Direction wall = p.isShiftKeyDown() && !p.onGround() && !p.isPassenger() ? wallSide(p) : null;
            if (wall != null) {
                boolean climbing = dy > 0.02;
                if (climbing) {
                    tr.clinging = false;
                    if (++tr.climbTicks % STEP == 1) step(level, p, wall, tr, mk2, now, fx);
                } else {
                    if (!tr.clinging) {
                        tr.clinging = true;
                        tr.clingSince = now;
                        // Mk.II catches the wall: a small ring and a click
                        if (mk2) {
                            if (fx) MARKS.add(new Mark(LOCK, face(p, wall, p.getY() + 0.2), wall, now, 0.5F, true));
                            level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, 0.3F, 1.6F, false);
                        }
                    }
                    // Mk.I slides: a scrape on the wall and a soft brushing sound
                    if (dy < -0.01) {
                        if (fx) MARKS.add(new Mark(SCRAPE, face(p, wall, p.getY() + 0.1), wall, now, (float) -dy, false));
                        if (now - tr.lastScrapeSound >= 8) {
                            tr.lastScrapeSound = now;
                            level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.12F, 1.3F, false);
                        }
                    }
                }
            } else {
                tr.clinging = false;
                tr.climbTicks = 0;
            }
            // on the ground: grip blocks and powder snow
            double moved = Double.isNaN(tr.lastY) ? 0 : Math.hypot(p.getX() - tr.lastX, p.getZ() - tr.lastZ);
            if (p.onGround() && !p.isPassenger()) {
                BlockPos below = p.getBlockPosBelowThatAffectsMyMovement();
                BlockState under = level.getBlockState(below), at = level.getBlockState(p.blockPosition());
                boolean snow = under.is(Blocks.POWDER_SNOW) || at.is(Blocks.POWDER_SNOW);
                float friction = under.getFriction(level, below, p);
                boolean grip = NanoSuit.geckoGrips(under, friction);
                if (moved < 1.5) tr.walked += moved;
                if ((grip || snow) && tr.walked >= (p.isSprinting() ? 1.1 : 0.8)) {
                    tr.walked = 0;
                    if (fx && grip) gripStep(level, p, mk2);
                    if (fx && snow) snowStep(level, p, now);
                }
                // a sharp stop on a grip block
                if (grip && tr.lastSpeed > 0.15 && moved < 0.03) {
                    if (fx) MARKS.add(new Mark(STOP, p.position().add(0, 0.02, 0), Direction.UP, now, 0.6F, mk2));
                    level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.PLAYERS, 0.2F, 1.9F, false);
                }
            } else tr.walked = 0;
            tr.lastSpeed = moved;
            tr.lastX = p.getX();
            tr.lastY = p.getY();
            tr.lastZ = p.getZ();
        }
    }

    /** A point on the wall face the player leans on, at height {@code y}. */
    private static Vec3 face(Player p, Direction wall, double y) {
        AABB box = p.getBoundingBox();
        double x = wall == Direction.EAST ? box.maxX + 0.01 : wall == Direction.WEST ? box.minX - 0.01 : p.getX();
        double z = wall == Direction.SOUTH ? box.maxZ + 0.01 : wall == Direction.NORTH ? box.minZ - 0.01 : p.getZ();
        return new Vec3(x, y, z);
    }

    private static void step(ClientLevel level, Player p, Direction wall, Track tr, boolean mk2, long now, boolean fx) {
        boolean hand = (tr.stepCount++ & 1) == 0;
        if (fx) {
            // across the wall: hands a little to either side, the boots below
            Vec3 along = new Vec3(-wall.getStepZ(), 0, wall.getStepX()).scale((tr.stepCount & 2) == 0 ? 0.18 : -0.18);
            MARKS.add(new Mark(PRINT_HEX, face(p, wall, p.getY() + (hand ? 1.5 : 0.25)).add(along), wall, now, mk2 ? 0.1F : 0.085F, mk2));
        }
        level.playLocalSound(p.getX(), p.getY() + 0.5, p.getZ(), SoundEvents.HONEY_BLOCK_STEP, SoundSource.PLAYERS, 0.15F, 1.4F, false);
    }

    private static void gripStep(ClientLevel level, Player p, boolean mk2) {
        var dust = new DustParticleOptions(new Vector3f(mk2 ? BRIGHT : GREEN), 0.4F);
        for (int i = 0; i < 4; i++) {
            level.addParticle(dust, p.getX() + (RANDOM.nextDouble() - 0.5) * 0.4, p.getY() + 0.05, p.getZ() + (RANDOM.nextDouble() - 0.5) * 0.4,
                0, 0.03, 0);
        }
        MARKS.add(new Mark(STOP, p.position().add(0, 0.02, 0), Direction.UP, level.getGameTime(), 0.18F, mk2));
    }

    private static void snowStep(ClientLevel level, Player p, long now) {
        MARKS.add(new Mark(SNOW_PRINT, p.position().add(0, 0.015, 0), Direction.UP, now, p.getYRot(), false));
        for (int i = 0; i < 3; i++) {
            level.addParticle(ParticleTypes.SNOWFLAKE, p.getX() + (RANDOM.nextDouble() - 0.5) * 0.3, p.getY() + 0.05,
                p.getZ() + (RANDOM.nextDouble() - 0.5) * 0.3, (RANDOM.nextDouble() - 0.5) * 0.04, 0.04, (RANDOM.nextDouble() - 0.5) * 0.04);
        }
    }

    // ---- the world pass

    @SubscribeEvent
    static void onRenderLevel(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float k = PassiveModuleFx.strength();
        if (level == null || k <= 0 || MARKS.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getCamera().getPosition();
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer glow = FieldGlow.of(buffers);
        for (Mark mk : MARKS) {
            float age = (float) (time - mk.born());
            if (age < 0 || mk.kind() == SNOW_PRINT) continue;
            Vec3 at = mk.at().subtract(cam);
            float[] col = mk.bright() ? BRIGHT : GREEN;
            switch (mk.kind()) {
                case PRINT_HEX -> {
                    float a = (1 - age / PRINT) * (mk.bright() ? 0.8F : 0.5F) * k;
                    Vec3 n = new Vec3(mk.face().getStepX(), 0, mk.face().getStepZ()).scale(-1);
                    hex(glow, m, at, n, mk.size(), 0.012F, col, a);
                }
                case SCRAPE -> {
                    float a = (1 - age / PRINT) * 0.35F * k;
                    Vec3 n = new Vec3(mk.face().getStepX(), 0, mk.face().getStepZ()).scale(-1);
                    Vec3 side = new Vec3(-n.z, 0, n.x).scale(0.06);
                    for (int s = -1; s <= 1; s += 2) {
                        Vec3 c = at.add(side.scale(s));
                        FxDraw.line(glow, m, c, c.add(0, mk.size() + 0.02, 0), c.add(n), 0.01F, col[0], col[1], col[2], a);
                    }
                }
                case LOCK -> {
                    float u = age / RING, a = (1 - u) * 0.8F * k;
                    if (u > 1) continue;
                    Vec3 n = new Vec3(mk.face().getStepX(), 0, mk.face().getStepZ()).scale(-1);
                    FxDraw.ring(glow, m, at, n, 0.08F + 0.45F * u, 0.04F, col[0], col[1], col[2], a, 20);
                }
                case STOP -> {
                    float u = age / RING, a = (1 - u) * (mk.size() > 0.3F ? 0.7F : 0.5F) * k;
                    if (u > 1) continue;
                    FxDraw.ring(glow, m, at, new Vec3(0, 1, 0), mk.size() * (0.4F + 0.8F * u), 0.04F, col[0], col[1], col[2], a, 20);
                }
            }
        }
        FieldGlow.end(buffers);

        // Snow prints use the shared translucent builder after the glow pass is complete.
        VertexConsumer tint = null;
        for (Mark mk : MARKS) {
            float age = (float) (time - mk.born());
            if (age < 0 || mk.kind() != SNOW_PRINT) continue;
            if (tint == null) tint = SiFxBuffers.translucent(buffers);
            float a = (1 - age / SNOW) * 0.35F;
            double yaw = Math.toRadians(mk.size());
            Vec3 at = mk.at().subtract(cam);
            Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)).scale(0.13);
            Vec3 right = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).scale(0.07);
            FxDraw.vertex(tint, m, at.subtract(fwd).subtract(right), 0.55F, 0.62F, 0.72F, a);
            FxDraw.vertex(tint, m, at.add(fwd).subtract(right), 0.55F, 0.62F, 0.72F, a);
            FxDraw.vertex(tint, m, at.add(fwd).add(right), 0.55F, 0.62F, 0.72F, a);
            FxDraw.vertex(tint, m, at.subtract(fwd).add(right), 0.55F, 0.62F, 0.72F, a);
        }
        if (tint != null) SiFxBuffers.endTranslucent(buffers);
    }

    /** A hexagon outline of radius {@code r} in the plane facing {@code n}. */
    private static void hex(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float r, float w, float[] col, float a) {
        Vec3 u = new Vec3(-n.z, 0, n.x).normalize(), v = new Vec3(0, 1, 0);
        for (int i = 0; i < 6; i++) {
            double a0 = Math.PI / 3 * i + Math.PI / 6, a1 = a0 + Math.PI / 3;
            Vec3 p0 = c.add(u.scale(Math.cos(a0) * r)).add(v.scale(Math.sin(a0) * r));
            Vec3 p1 = c.add(u.scale(Math.cos(a1) * r)).add(v.scale(Math.sin(a1) * r));
            FxDraw.line(vc, m, p0, p1, c.add(n), w, col[0], col[1], col[2], a);
        }
    }

    // ---- the soles while clinging

    public static final class Layer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        public Layer(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            Track tr = TRACKS.get(entity.getId());
            float k = PassiveModuleFx.strength();
            if (tr == null || !tr.clinging || k <= 0 || entity.isInvisible()) return;
            boolean mk2 = SuitModules.tier((Player) entity, SuitModuleType.SHOCK_GEL) >= 2;
            float[] col = mk2 ? BRIGHT : GREEN;
            float a = (0.55F + 0.2F * Mth.sin((entity.tickCount + partial) * 0.3F)) * k;
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            for (ModelPart leg : new ModelPart[]{getParentModel().rightLeg, getParentModel().leftLeg}) {
                if (!leg.visible) continue;
                pose.pushPose();
                Mounts.into(pose, getParentModel(), leg, 0.76F);
                Matrix4f m = pose.last().pose();
                // a thin line round the sole edge (the boot bottom, 12 px down the leg, armour inflated by 1 px)
                float y = 0.745F, h = 0.0625F + 0.125F + 0.004F, t = 0.012F;
                Mounts.Plates on = Mounts.plates(entity, getParentModel(), leg);
                float x0 = on.out(0, -1, -h, 0.72F, 0), x1 = on.out(0, 1, h, 0.72F, 0);
                float z0 = on.out(2, -1, 0, 0.72F, -h), z1 = on.out(2, 1, 0, 0.72F, h);
                float[][] c = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
                for (int i = 0; i < 4; i++) {
                    float[] p0 = c[i], p1 = c[(i + 1) % 4];
                    vc.addVertex(m, p0[0], y - t, p0[1]).setColor(col[0], col[1], col[2], a);
                    vc.addVertex(m, p1[0], y - t, p1[1]).setColor(col[0], col[1], col[2], a);
                    vc.addVertex(m, p1[0], y + t, p1[1]).setColor(col[0], col[1], col[2], a);
                    vc.addVertex(m, p0[0], y + t, p0[1]).setColor(col[0], col[1], col[2], a);
                }
                pose.popPose();
            }
        }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new Layer<>(renderer));
        }
    }
}
