// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.FxDraw;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.effect.mio_icif_effects;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import com.miophas.singularity_iteration.common.client.render.MeshHumanoidLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix4f;

/**
 * 0.1.11.331 (quantum module look, the five passives, all as recommended in the demo): each module shows itself only in the
 * moment it does something.
 *
 * <ul>
 *   <li><b>Toxin filter</b> (server {@code FX_FILTER}): a pale green puff from each side of the helmet and a flash at the
 *   visor; for the wearer a short note right of the hotbar ("Filtered: Poison") and, in first person, a faint green edge.
 *   A hiss.</li>
 *   <li><b>Compute core</b>: a few cyan points run up the spine, faster with the bandwidth load (own HUD load; others
 *   middling). Stops when it is off or out of power.</li>
 *   <li><b>Hydrophobic coat</b>: in water a trail of silver air-film glints behind the body; out of the water the drops fly
 *   off at once with a shake (and in front of the eyes in first person).</li>
 *   <li><b>Coherence capacitor</b> (own suit; the coherence of other players is not sent): three coils on the legs light up
 *   one by one with the coherence above 100; full, a ring at the knees and a hum; spending it, arcs leave the coils.</li>
 *   <li><b>Kinetic generator</b>: a small yellow spark at each footfall, brighter when sprinting, with a flickering
 *   charge strip down the side of the legs.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class PassiveModuleFx {
    private PassiveModuleFx() {}

    static final int TOXIN = SuitModuleType.TOXIN_FILTER.color(), VAPOUR = 0xC8E6B0, COMPUTE = SuitModuleType.COMPUTE_CORE.color(),
        FILM = 0xDDF4FF, COHERENCE = SuitModuleType.COHERENCE_CAPACITOR.color(), KINETIC = SuitModuleType.KINETIC_GENERATOR.color();
    /** Effects are drawn for players this close (blocks). */
    static final double RANGE = 48;

    /** Something with a world position and a birth time (game ticks). */
    private record Mark(int kind, int entity, Vec3 at, Vec3 dir, long born, long seed, float power) { }

    static final int PUFF = 0, GLINT = 1, SPARK = 2;
    private static final List<Mark> MARKS = new ArrayList<>();

    /** Per player: ticks in water, distance since the last step, the side of the next step, sprinting. */
    private static final class Track {
        int inWater;
        double walked, lastX = Double.NaN, lastZ;
        boolean left;
    }

    private static final Int2ObjectOpenHashMap<Track> TRACKS = new Int2ObjectOpenHashMap<>();
    private static ClientLevel of;
    private static final RandomSource RANDOM = RandomSource.create();

    // own capacitor state: the coherence of the last tick, when it filled up, when it was spent
    private static float lastCoherence = -1;
    private static long fullAt = Long.MIN_VALUE, spentAt = Long.MIN_VALUE;
    // own toxin note
    private static Component note;
    private static long noteAt = Long.MIN_VALUE;

    private static void level(ClientLevel level) {
        if (level == of) return;
        MARKS.clear(); TRACKS.clear(); of = level; lastCoherence = -1; note = null;
    }

    /** The unit is installed, switched on and (when it needs it) has power. */
    static boolean on(Player p, SuitModuleType type) {
        ItemStack piece = SuitModules.wornPieceWith(p, type);
        return !piece.isEmpty() && ArmorFeatureState.isEnabled(piece, type.featureKey()) && (!type.needsPower() || SuitModules.energy(piece) > 0);
    }

    static float strength() {
        return FcsClientConfig.quantumFx();
    }

    private static boolean firstPersonSelf(Player p) {
        Minecraft mc = Minecraft.getInstance();
        return p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    // ---- toxin filter

    /** {@code FX_FILTER} of {@code fx.entityId()}; {@code self}: this client's player. */
    public static void filtered(NanoPackets.Fx fx, boolean self) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !(level.getEntity(fx.entityId()) instanceof Player p)) return;
        level(level);
        long now = level.getGameTime();
        if (strength() > 0) MARKS.add(new Mark(PUFF, p.getId(), p.getEyePosition(), Vec3.ZERO, now, RANDOM.nextLong(), 1));
        level.playLocalSound(p.getX(), p.getEyeY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.15F, 1.8F, false);
        if (self) {
            int code = (int) fx.a();
            Component what = switch (code) {
                case NanoPackets.FILTER_WITHER -> MobEffects.WITHER.value().getDisplayName();
                case NanoPackets.FILTER_HUNGER -> MobEffects.HUNGER.value().getDisplayName();
                case NanoPackets.FILTER_NAUSEA -> MobEffects.NAUSEA.value().getDisplayName();
                case NanoPackets.FILTER_RADIATION -> mio_icif_effects.RADIATION.get().getDisplayName();
                default -> MobEffects.POISON.value().getDisplayName();
            };
            note = Component.translatable("hud.siteration.toxin_filtered", what);
            noteAt = now;
        }
    }

    // ---- 0.1.11.344 thermoregulating membrane: steam off the chest, frost shell breaking

    private static final org.joml.Vector3f STEAM_ORANGE = new org.joml.Vector3f(1.0F, 0.55F, 0.2F);
    private static final org.joml.Vector3f STEAM_WARM = new org.joml.Vector3f(1.0F, 0.85F, 0.7F);
    private static final org.joml.Vector3f FROST_BLUE = new org.joml.Vector3f(0.62F, 0.85F, 1.0F);

    /** A chest point of the player: up = bbHeight x 0.68, side = +-1 to the right / left of the body yaw. */
    private static Vec3 chest(Player p, double side, double fwd) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);               // right of the body
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);                // forward
        return new Vec3(p.getX() + rx * side + fx * fwd, p.getY() + p.getBbHeight() * 0.68, p.getZ() + rz * side + fz * fwd);
    }

    public static void thermo(NanoPackets.Fx fx, boolean self) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !(level.getEntity(fx.entityId()) instanceof Player p)) return;
        int what = (int) fx.a();
        boolean mk2 = fx.b() >= 2;
        boolean show = strength() > 0 && !(firstPersonSelf(p) && what != NanoPackets.THERMO_FROST);
        if (what == NanoPackets.THERMO_FROST) {
            level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.25F, 1.8F, false);
            if (!show) return;
            var ice = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.ICE.defaultBlockState());
            for (int i = 0; i < (mk2 ? 18 : 12); i++) {              // the shell cracks off the body
                double a = RANDOM.nextDouble() * Math.PI * 2, y = 0.3 + RANDOM.nextDouble() * (p.getBbHeight() - 0.4);
                level.addParticle(ice, p.getX() + Math.cos(a) * 0.35, p.getY() + y, p.getZ() + Math.sin(a) * 0.35,
                    Math.cos(a) * 0.08, 0.05, Math.sin(a) * 0.08);
            }
            for (int i = 0; i < (mk2 ? 10 : 6); i++) {               // and snowflake shards drift down
                double a = RANDOM.nextDouble() * Math.PI * 2;
                level.addParticle(ParticleTypes.SNOWFLAKE, p.getX() + Math.cos(a) * 0.4, p.getY() + 0.6 + RANDOM.nextDouble() * 1.0,
                    p.getZ() + Math.sin(a) * 0.4, Math.cos(a) * 0.03, -0.04, Math.sin(a) * 0.03);
            }
            if (firstPersonSelf(p)) {                                // a few in front of the eyes
                Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
                for (int i = 0; i < 6; i++) {
                    Vec3 at = eye.add(look.scale(0.6)).add((RANDOM.nextDouble() - 0.5) * 0.8, -0.2 - RANDOM.nextDouble() * 0.3, (RANDOM.nextDouble() - 0.5) * 0.8);
                    level.addParticle(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 0, -0.05, 0);
                }
            }
            return;
        }
        // fire / lava cut: steam from both chest sides with a soft hiss
        level.playLocalSound(p.getX(), p.getY() + 1.2, p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25F, 1.6F, false);
        if (strength() <= 0) return;
        boolean fp = firstPersonSelf(p);
        int puffs = (mk2 ? 7 : 4) + (what == NanoPackets.THERMO_LAVA ? 2 : 0);
        var orange = new net.minecraft.core.particles.DustParticleOptions(com.miophas.singularity_iteration.common.client.render.FxDraw.packedColor(mk2 ? STEAM_WARM : STEAM_ORANGE), 0.8F);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 at = chest(p, side * 0.32, fp ? 0.35 : 0.05);
            double rx = (at.x - p.getX()) * 0.25, rz = (at.z - p.getZ()) * 0.25;   // out to the side, then up
            for (int i = 0; i < puffs; i++) {
                double j = 0.03;
                level.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z,
                    rx + (RANDOM.nextDouble() - 0.5) * j, 0.04 + RANDOM.nextDouble() * 0.05, rz + (RANDOM.nextDouble() - 0.5) * j);
                if (i % 2 == 0) level.addParticle(orange, at.x, at.y + 0.05, at.z, rx, 0.05, rz);
            }
            if (mk2) level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, rx * 0.5, 0.03, rz * 0.5);
        }
        if (mk2 && !fp) {                                            // Mk.II: a pale blue cold ring opens at the chest
            var blue = new net.minecraft.core.particles.DustParticleOptions(com.miophas.singularity_iteration.common.client.render.FxDraw.packedColor(FROST_BLUE), 0.7F);
            Vec3 c = chest(p, 0, 0);
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16;
                level.addParticle(blue, c.x + Math.cos(a) * 0.3, c.y, c.z + Math.sin(a) * 0.3, Math.cos(a) * 0.18, 0, Math.sin(a) * 0.18);
            }
        }
    }

    /** 0.1.11.344: own heat is shed with the membrane on; a faint haze over the chest (third person only, own heat known). */
    private static void heatHaze(ClientLevel level, Player self) {
        if (strength() <= 0 || firstPersonSelf(self) || self.tickCount % 6 != 0) return;
        var sync = com.miophas.singularity_iteration.common.client.suit.nano.NanoClient.sync();
        if (sync == null || sync.heat() <= 0.5F) return;
        if (com.miophas.singularity_iteration.common.suit.nano.NanoSuit.level(self, SuitModuleType.THERMOREGULATOR) <= 0) return;
        float frac = Mth.clamp(sync.heat() / Math.max(1F, sync.heatCap()), 0F, 1F);
        if (RANDOM.nextFloat() > 0.35F + frac) return;
        Vec3 at = chest(self, (RANDOM.nextDouble() - 0.5) * 0.4, 0.05);
        level.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y + 0.2, at.z, 0, 0.02 + 0.03 * frac, 0);
    }

    // ---- per tick: water, steps, own coherence

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        level(level);
        long now = level.getGameTime();
        MARKS.removeIf(m -> now - m.born > 16);
        if (MARKS.size() > 400) MARKS.subList(0, MARKS.size() - 400).clear();
        TRACKS.int2ObjectEntrySet().removeIf(e -> level.getEntity(e.getIntKey()) == null);
        boolean fx = strength() > 0;
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) continue;
            Track tr = TRACKS.computeIfAbsent(p.getId(), k -> new Track());
            // hydrophobic coat
            if (on(p, SuitModuleType.HYDROPHOBIC)) {
                if (p.isInWater()) {
                    tr.inWater++;
                    Vec3 v = p.getDeltaMovement();
                    if (fx && v.lengthSqr() > 0.003 && p.tickCount % 2 == 0) {
                        Vec3 at = p.position().add((RANDOM.nextDouble() - 0.5) * 0.6, p.getBbHeight() * RANDOM.nextDouble(), (RANDOM.nextDouble() - 0.5) * 0.6);
                        MARKS.add(new Mark(GLINT, p.getId(), at, v.scale(-0.3), now, 0, 1));
                    }
                } else {
                    if (tr.inWater >= 10) shake(level, p);
                    tr.inWater = 0;
                }
            } else tr.inWater = 0;
            // kinetic generator: a spark at each footfall
            if (on(p, SuitModuleType.KINETIC_GENERATOR) && p.onGround() && !p.isPassenger()) {
                if (!Double.isNaN(tr.lastX)) {
                    double d = Math.hypot(p.getX() - tr.lastX, p.getZ() - tr.lastZ);
                    if (d < 1.5) tr.walked += d;
                }
                double stride = p.isSprinting() ? 1.15 : 0.85;
                if (tr.walked >= stride) {
                    tr.walked = 0;
                    tr.left = !tr.left;
                    Vec3 v = p.getDeltaMovement();
                    Vec3 side = new Vec3(-v.z, 0, v.x);
                    side = side.lengthSqr() < 1.0E-6 ? Vec3.ZERO : side.normalize().scale(tr.left ? 0.13 : -0.13);
                    if (fx) MARKS.add(new Mark(SPARK, p.getId(), p.position().add(side), Vec3.ZERO, now, RANDOM.nextLong(), p.isSprinting() ? 1F : 0.6F));
                }
            } else tr.walked = 0;
            tr.lastX = p.getX();
            tr.lastZ = p.getZ();
        }
        // own coherence capacitor
        Player self = mc.player;
        if (self != null) heatHaze(level, self);                     // 0.1.11.344
        var sync = QuantumClient.sync();
        if (self != null && sync != null && on(self, SuitModuleType.COHERENCE_CAPACITOR) && sync.max() > 100.5F) {
            float c = sync.coherence();
            if (lastCoherence >= 0) {
                if (lastCoherence < sync.max() - 0.5F && c >= sync.max() - 0.5F) {
                    fullAt = now;
                    level.playLocalSound(self.getX(), self.getY() + 0.6, self.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.2F, 1.8F, false);
                }
                if (lastCoherence - c >= 5 && lastCoherence > 100) spentAt = now;
            }
            lastCoherence = c;
        } else lastCoherence = -1;
    }

    /** Out of the water: the drops fly off at once. */
    private static void shake(ClientLevel level, Player p) {
        level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvents.WOLF_SHAKE, SoundSource.PLAYERS, 0.45F, 1.4F, false);
        if (strength() <= 0) return;
        for (int i = 0; i < 24; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, v = 0.12 + RANDOM.nextDouble() * 0.12;
            level.addParticle(ParticleTypes.SPLASH, p.getX() + Math.cos(a) * 0.3, p.getY() + 0.2 + RANDOM.nextDouble() * 1.5,
                p.getZ() + Math.sin(a) * 0.3, Math.cos(a) * v, 0.15 + RANDOM.nextDouble() * 0.1, Math.sin(a) * v);
        }
        if (firstPersonSelf(p)) {                                       // and off the arms, in front of the eyes
            Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
            for (int i = 0; i < 10; i++) {
                Vec3 at = eye.add(look.scale(0.7)).add((RANDOM.nextDouble() - 0.5) * 0.8, -0.35 - RANDOM.nextDouble() * 0.3, (RANDOM.nextDouble() - 0.5) * 0.8);
                level.addParticle(ParticleTypes.SPLASH, at.x, at.y, at.z, (RANDOM.nextDouble() - 0.5) * 0.2, 0.12, (RANDOM.nextDouble() - 0.5) * 0.2);
            }
        }
    }

    // ---- the world pass: puffs, glints, sparks, the spine

    @SubscribeEvent
    static void onRenderLevelAfterTranslucentParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        onRenderLevel(event);
    }

    static void onRenderLevel(RenderLevelStageEvent event) {
        if (!(event instanceof RenderLevelStageEvent.AfterTranslucentParticles)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || level != of || strength() <= 0) return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f m = event.getPoseStack().last().pose();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = SiFxBuffers.glow(buffers);
        float k = strength(), flash = FcsClientConfig.flashScale();
        boolean any = false;
        for (Mark mk : MARKS) {
            float age = (float) (time - mk.born);
            if (age < 0) continue;
            switch (mk.kind) {
                case PUFF -> any |= puff(vc, m, level, mk, age, cam, partial, k * flash);
                case GLINT -> {
                    if (age > 12) continue;
                    Vec3 at = mk.at.add(mk.dir.scale(age)).subtract(cam);
                    float a = (1 - age / 12) * 0.5F * k;
                    float[] c = FxDraw.rgb(FILM);
                    FxDraw.disc(vc, m, at, at.scale(-1), 0.06F, c[0], c[1], c[2], a, 8);
                    any = true;
                }
                case SPARK -> {
                    if (age > 7) continue;
                    float a = (1 - age / 7) * k * mk.power;
                    float[] c = FxDraw.rgb(KINETIC);
                    RandomSource r = RandomSource.create(mk.seed);
                    double x = mk.at.x - cam.x, y = mk.at.y - cam.y + 0.02, z = mk.at.z - cam.z;
                    for (int j = 0; j < 4; j++) {
                        double nx = x + (r.nextDouble() - 0.5) * 0.12, ny = y + 0.06 + r.nextDouble() * 0.06, nz = z + (r.nextDouble() - 0.5) * 0.12;
                        FxDraw.line(vc, m, x, y, z, nx, ny, nz, Vec3.ZERO, 0.02F * (0.6F + mk.power), c[0], c[1], c[2], a);
                        x = nx; y = ny; z = nz;
                    }
                    FxDraw.disc(vc, m, mk.at.subtract(cam).add(0, 0.03, 0), new Vec3(0, 1, 0), 0.18F * mk.power, c[0], c[1], c[2], 0.35F * a, 12);
                    any = true;
                }
                default -> { }
            }
        }
        // the compute core's data on the spine
        float[] cc = FxDraw.rgb(COMPUTE);
        for (Player p : level.players()) {
            if (p.isInvisible() || firstPersonSelf(p) || p.distanceToSqr(cam) > 24 * 24 || !on(p, SuitModuleType.COMPUTE_CORE)) continue;
            float load = 0.5F;
            if (p == mc.player) load = Mth.clamp(QuantumClient.bandwidthLoad() / (float) Math.max(1, QuantumClient.bandwidthBudget()), 0, 1);
            float rate = 0.04F + 0.12F * load;                          // cycles per tick
            float yaw = (float) Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
            Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)).scale(0.17);
            Vec3 feet = p.getPosition(partial).subtract(cam);
            double h = p.getBbHeight();
            for (int i = 0; i < 3; i++) {
                float ph = (float) ((time * rate + i / 3.0) % 1.0);
                Vec3 at = feet.add(back).add(0, h * (0.42 + 0.36 * ph), 0);
                float a = Mth.sin(ph * Mth.PI) * k;
                FxDraw.disc(vc, m, at, at.scale(-1), 0.035F, 0.9F, 0.97F, 1F, a, 8);
                FxDraw.disc(vc, m, at, at.scale(-1), 0.09F, cc[0], cc[1], cc[2], 0.5F * a, 10);
            }
            any = true;
        }
        if (any) SiFxBuffers.endGlow(buffers);
    }

    /** The toxin filter's puff: two jets from the sides of the helmet, a flash at the visor. */
    private static boolean puff(VertexConsumer vc, Matrix4f m, ClientLevel level, Mark mk, float age, Vec3 cam, float partial, float k) {
        if (age > 14 || !(level.getEntity(mk.entity) instanceof Player p)) return false;
        boolean fp = firstPersonSelf(p);
        float yaw = (float) Math.toRadians(Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot));
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 head = p.getEyePosition(partial).subtract(cam);
        float u = age / 14;
        float[] v = FxDraw.rgb(VAPOUR), t = FxDraw.rgb(TOXIN);
        if (!fp) {
            for (int side = -1; side <= 1; side += 2) {
                for (int j = 0; j < 3; j++) {
                    float d = u * (0.35F + 0.15F * j);
                    Vec3 at = head.add(right.scale(side * (0.28 + d))).add(fwd.scale(-0.1 - d * 0.6)).add(0, d * 0.4 - 0.05, 0);
                    FxDraw.disc(vc, m, at, at.scale(-1), 0.06F + 0.18F * u, v[0], v[1], v[2], 0.45F * (1 - u) * k, 10);
                }
            }
            if (age < 6) FxDraw.disc(vc, m, head.add(fwd.scale(0.3)), head.add(fwd.scale(0.3)).scale(-1), 0.22F, t[0], t[1], t[2], 0.7F * (1 - age / 6) * k, 12);
        }
        return !fp;
    }

    // ---- the leg layer: the capacitor coils (own suit) and the kinetic charge strip

    public static final class Layer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends MeshHumanoidLayer<LivingEntity, S, M> {
        public Layer(RenderLayerParent<S, M> parent) {
            super(parent, LivingEntity.class);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            if (!(entity instanceof Player p) || strength() <= 0 || entity.level() != of || p.isInvisible()) return;
            float k = strength();
            boolean coils = p == Minecraft.getInstance().player && lastCoherence >= 0;
            boolean strip = p.isSprinting() && on(p, SuitModuleType.KINETIC_GENERATOR);
            if (!coils && !strip) return;
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            double time = entity.level().getGameTime() + partial;
            var sync = QuantumClient.sync();
            float bonus = coils && sync != null ? Mth.clamp((sync.coherence() - 100) / Math.max(1, sync.max() - 100), 0, 1) : 0;
            for (ModelPart leg : new ModelPart[]{getParentModel().rightLeg, getParentModel().leftLeg}) {
                if (!leg.visible) continue;
                pose.pushPose();
                leg.translateAndRotate(pose);
                Matrix4f m = pose.last().pose();
                if (coils) coils(vc, m, bonus, (float) (time - fullAt), (float) (time - spentAt), k);
                if (strip) {
                    float[] c = FxDraw.rgb(KINETIC);
                    float a = (0.5F + 0.5F * Mth.sin((float) time * 2.6F + (leg == getParentModel().leftLeg ? 1.7F : 0))) * 0.8F * k;
                    double x = leg == getParentModel().leftLeg ? 0.135 : -0.135;
                    FxDraw.line(vc, m, x, 0.12, 0, x, 0.66, 0, new Vec3(x * 20, 0.4, 0), 0.025F, c[0], c[1], c[2], a);
                }
                pose.popPose();
            }
        }

        /** Three rings round the leg (y down from the hip), lit one by one with {@code bonus}; the full ring; the arcs. */
        private static void coils(VertexConsumer vc, Matrix4f m, float bonus, float sinceFull, float sinceSpent, float k) {
            float[] c = FxDraw.rgb(COHERENCE);
            Vec3 up = new Vec3(0, 1, 0);
            for (int i = 0; i < 3; i++) {
                float lit = Mth.clamp(bonus * 3 - i, 0, 1);
                if (lit <= 0.02F) continue;
                FxDraw.ring(vc, m, new Vec3(0, 0.22 + i * 0.13, 0), up, 0.15F, 0.035F, c[0], c[1], c[2], 0.75F * lit * k, 16);
            }
            if (sinceFull >= 0 && sinceFull < 10) {
                float u = sinceFull / 10;
                FxDraw.ring(vc, m, new Vec3(0, 0.38, 0), up, 0.16F + 0.4F * u, 0.06F, c[0], c[1], c[2], 0.9F * (1 - u) * k, 24);
            }
            if (sinceSpent >= 0 && sinceSpent < 7) {
                float a = (1 - sinceSpent / 7) * k;
                RandomSource r = RandomSource.create((long) (sinceSpent < 3.5F ? 1 : 2));
                for (int j = 0; j < 4; j++) {
                    double an = r.nextDouble() * Math.PI * 2, x = Math.cos(an) * 0.15, z = Math.sin(an) * 0.15, y = 0.22 + r.nextDouble() * 0.26;
                    double nx = x * 2.2 + (r.nextDouble() - 0.5) * 0.1, ny = y - 0.12 - r.nextDouble() * 0.1, nz = z * 2.2;
                    FxDraw.line(vc, m, x, y, z, nx, ny, nz, new Vec3(x * 20, y, z * 20), 0.02F, 0.9F, 1F, 1F, a);
                }
            }
        }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) renderer.addLayer(new Layer<>(renderer));
        }
    }

    // ---- own HUD: the filter note and, in first person, the green edge

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "toxin_filter"),
            PassiveModuleFx::hud);
    }

    static final int NOTE_TICKS = 24, EDGE_TICKS = 10;

    private static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (note == null || mc.level == null || mc.level != of || mc.options.hideGui) return;
        float age = mc.level.getGameTime() - noteAt + delta.getGameTimeDeltaPartialTick(false);
        if (age < 0 || age > NOTE_TICKS) return;
        float a = age < 3 ? age / 3 : age > NOTE_TICKS - 8 ? (NOTE_TICKS - age) / 8 : 1;
        int alpha = Mth.clamp(Math.round(255 * a), 4, 255);
        int w = mc.font.width(note) + 10, x = g.guiWidth() / 2 + 98, y = g.guiHeight() - 20;
        if (x + w > g.guiWidth() - 2) x = g.guiWidth() - 2 - w;
        g.fill(x, y, x + w, y + 14, (Math.round(0xD0 * a) << 24) | 0x0A141A);
        g.outline(x, y, w, 14, (alpha << 24) | TOXIN);
        g.text(mc.font, note, x + 5, y + 3, (alpha << 24) | TOXIN, false);
        if (age < EDGE_TICKS && mc.options.getCameraType().isFirstPerson() && strength() > 0) {
            float e = (1 - age / EDGE_TICKS) * 0.28F * FcsClientConfig.flashScale();
            int W = g.guiWidth(), H = g.guiHeight();
            for (int i = 0; i < 12; i++) {
                int col = (Math.round(255 * e * (1 - i / 12F)) << 24) | TOXIN;
                g.fill(i * 2, 0, i * 2 + 2, H, col);
                g.fill(W - i * 2 - 2, 0, W - i * 2, H, col);
                g.fill(0, i * 2, W, i * 2 + 2, col);
                g.fill(0, H - i * 2 - 2, W, H - i * 2, col);
            }
        }
    }
}
