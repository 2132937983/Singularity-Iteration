package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.advent.Choreography;
import com.miophas.singularity_iteration.common.advent.Course;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryFlight;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryRegistry;
import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.advent.Fitting;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitBoot;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

/**
 * Sound and particle choreography of the suit-up, run on each client from the piece's
 * own clock so every viewer sees and hears the same beats.
 *
 * <pre>
 * hatch:   sparks, or the lock of a bay                (Armory: alarm + hatch, server side)
 * launch:  ignition, flash and ring
 * cruise:  engine, and the exhaust of what has one (a carrier, a nano frame)
 * brake:   retro-thrust, exhaust thrown forward
 * close:   0.1.11.463: a beat for each part that goes home, by its weight ({@link Choreography}); the visor; the seal
 * return:  unlock -> release -> boost home
 * </pre>
 */
public final class ArmoryClientEffects implements ArmoryPieceEntity.Effects {
    private static final int FLYBY = 2, LATCH = 4, LOCK = 8, HISS = 16, UNLOCK = 32, PURGE = 64,
        LAUNCH = 128, BRAKE = 256, UNFOLD = 8192, POOF = 1 << 19;
    private static final RandomSource RANDOM = RandomSource.create();

    @Override
    public void tick(ArmoryPieceEntity piece) {
        if (piece.item().isEmpty() && !piece.isReturn()) return;
        Fittings.tick(piece);
        if (piece.isStraight()) return;   // 0.1.11.64 (Q3): the pieces of a Clean Slate fly home bare (no sparks, ion trail or gate)
        if (FcsClientConfig.motionFx()) PieceFx.record(piece);   // 0.1.10.31 ion trail
        GateFx.tick(piece);                                         // 0.1.10.32 transfer gates of far summons
        float age = piece.age(0);
        if (piece.isReturn()) {
            if (age >= 0) tickReturn(piece, age);
        } else {
            tickDeliver(piece, age);
        }
    }

    // ------------------------------------------------------------------ delivery
    private void tickDeliver(ArmoryPieceEntity piece, float age) {
        boolean blade = ArmoryPieceRenderer.isDrawnBlade(piece.item());
        Route route = piece.plan().route();
        float calm = route == Route.ECLIPSE ? 0.45F : 1;      // the further the science, the less it needs to shout
        if (age < 0) {
            if (blade || age < -ArmoryFlight.HATCH_TICKS) return;
            if (piece.way() != null) {      // 0.1.11.445: off the suit in its bay: a lock opens, nothing vents
                once(piece, UNLOCK, () -> play(piece, mio_icif_sounds.ARMORY_UNLOCK.get(), 0.7F, 0.95F + RANDOM.nextFloat() * 0.1F));
            } else if (RANDOM.nextInt(3) == 0) {      // pressurising in the hatch
                Vec3 at = piece.flightPosition(0);
                spawn(piece, ParticleTypes.ELECTRIC_SPARK, at.add(jitter(0.2)), jitter(0.08));
            }
            return;
        }
        int flight = piece.duration();
        float fly = Course.fly(flight, piece.plan().settle());
        if (age < fly) {
            double u = age / fly;
            if (blade) {
                once(piece, LAUNCH, () -> {
                    play(piece, mio_icif_sounds.ARMORY_FLYBY.get(), 0.85F, 1.28F);
                    burst(piece, ParticleTypes.ELECTRIC_SPARK, 5, 0.14);
                });
                return;
            }
            once(piece, LAUNCH, () -> {
                play(piece, mio_icif_sounds.ARMORY_LAUNCH.get(), calm, 0.95F + RANDOM.nextFloat() * 0.1F);
                Vec3 at = piece.flightPosition(0);
                for (int i = 0; i < 6; i++) spawn(piece, ArmoryRegistry.CORE.get(), at.add(jitter(0.1)), jitter(0.05));
                SuitUpFx.purgeRing(at, PieceFx.tierOf(piece.item()));
            });
            if (fly - age <= 18) once(piece, FLYBY, () -> play(piece, mio_icif_sounds.ARMORY_FLYBY.get(), 0.8F * calm, 1.0F));
            boolean jet = route == Route.CARRIER || route == Route.NANO;
            if (u >= ArmoryFlight.BRAKE_AT) {
                once(piece, BRAKE, () -> {
                    play(piece, mio_icif_sounds.ARMORY_BRAKE.get(), calm, 1.0F);
                    if (jet) retroBlast(piece, 10);
                });
                if (jet) retroBlast(piece, 2);
            } else if (jet) exhaust(piece, u < 0.12 ? 1.8 : 0.9);
            return;
        }
        if (piece.piece().isArmor()) close(piece, route, calm);
        else if (age >= flight) grip(piece, blade);
    }

    /** The parts go home: one beat for each that matters, never two at once. */
    private void close(ArmoryPieceEntity piece, Route route, float calm) {
        Fitting f = Fittings.of(piece);
        Choreography way = f.way();
        float since = piece.since(0), done = way == null ? piece.plan().settle() : way.schedule.last;
        if (since >= (way == null ? -4 : way.schedule.first)) once(piece, UNFOLD, () -> play(piece, mio_icif_sounds.POWER_FOLD.get(), 0.7F * calm, route == Route.NANO ? 0.8F : 1.05F));
        if (way != null && since > f.heard) {
            int most = -1;
            for (var p : way.assembly.parts) {
                float at = way.schedule.lock[p.index];
                if (at > f.heard && at <= since && !way.grows(p) && p.weight > (most < 0 ? 0 : way.assembly.parts.get(most).weight)) most = p.index;
            }
            f.heard = since;
            if (most >= 0) beat(piece, way.assembly.parts.get(most).weight, route, calm);
        }
        if (since < done) return;
        once(piece, LOCK, () -> {
            if (piece.piece() == ArmoryPiece.HEAD) play(piece, mio_icif_sounds.ARMOR_VISOR_CLOSE.get(), 0.9F, 1.0F);
            else if (route == Route.ECLIPSE) play(piece, mio_icif_sounds.ARMORY_LATCH.get(), 0.5F, 0.8F);
            SuitUpFx.lockRing(piece.flightPosition(0), PieceFx.tierOf(piece.item()));
        });
        if (since >= done + 2) once(piece, HISS, () -> {
            play(piece, mio_icif_sounds.ARMORY_HISS.get(), 0.6F * calm, 1.0F);
            finished(piece);
        });
    }

    /** The last beat each wearer heard, in ticks of the level: two pieces that close at once share it. */
    private static final Int2LongOpenHashMap BEATS = ClientState.perLevel(new Int2LongOpenHashMap());

    private static void beat(ArmoryPieceEntity piece, int weight, Route route, float calm) {
        int who = piece.target() == null ? piece.getId() : piece.target().getId();
        long now = piece.level().getGameTime(), last = BEATS.getOrDefault(who, -100L);
        if (now - last < (weight >= 3 ? 2 : 3) || route == Route.ECLIPSE && now - last < 8) return;
        BEATS.put(who, now);
        float pitch = 1.22F - 0.14F * weight + (RANDOM.nextFloat() - 0.5F) * 0.06F;
        if (weight >= 3) {
            play(piece, mio_icif_sounds.ARMORY_LATCH.get(), 0.95F * calm, pitch);
            if (route == Route.CARRIER) burst(piece, ParticleTypes.ELECTRIC_SPARK, 5, 0.16);
        } else play(piece, mio_icif_sounds.ARMORY_LOCK.get(), (weight == 2 ? 0.7F : 0.42F) * calm, route == Route.QUANTUM ? pitch + 0.12F : pitch);
    }

    /** What belongs into a hand is in it. */
    private void grip(ArmoryPieceEntity piece, boolean blade) {
        once(piece, LATCH, () -> {
            if (blade) {
                play(piece, SoundEvents.PLAYER_ATTACK_SWEEP, 0.65F, 1.45F);
                play(piece, SoundEvents.AMETHYST_CLUSTER_HIT, 0.75F, 1.65F);
                SuitUpFx.bladeCatch(piece.target(), piece.flightPosition(0), SlashBladeResharpedBridge.bladeColor(piece.item()));
            } else {
                play(piece, mio_icif_sounds.ARMORY_LATCH.get(), 0.9F, 1.05F);
                SuitUpFx.lockRing(piece.flightPosition(0), PieceFx.tierOf(piece.item()));
            }
            burst(piece, ParticleTypes.ELECTRIC_SPARK, 6, 0.2);
            Fittings.caught(piece);
        });
        if (piece.since(0) >= 4) once(piece, HISS, () -> finished(piece));
    }

    private static void finished(ArmoryPieceEntity piece) {
        // 0.1.10.32 (A-5): the last piece of the suit-up is home: the suit boots
        if (piece.target() instanceof LivingEntity wearer && lastToLock(piece)) {
            SuitBoot.start(wearer);
            SuitUpFx.fullBoot(wearer);
        }
    }

    /** 0.1.10.32: true when no other piece for the same wearer is still on its way or closing. */
    static boolean lastToLock(ArmoryPieceEntity piece) {
        var target = piece.target();
        if (target == null) return false;
        for (ArmoryPieceEntity other : piece.level().getEntitiesOfClass(ArmoryPieceEntity.class, target.getBoundingBox().inflate(96))) {
            if (other == piece || other.isReturn() || other.isRemoved() || other.item().isEmpty() || other.target() != target) continue;
            if (other.since(0) < (other.piece().isArmor() ? other.plan().settle() : 0)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ return
    private void tickReturn(ArmoryPieceEntity piece, float age) {
        boolean blade = ArmoryPieceRenderer.isDrawnBlade(piece.item());
        once(piece, UNLOCK, () -> {
            play(piece, blade ? SoundEvents.PLAYER_ATTACK_SWEEP : (piece.piece() == ArmoryPiece.HEAD ? mio_icif_sounds.ARMOR_VISOR_OPEN : mio_icif_sounds.ARMORY_UNLOCK).get(),
                blade ? 0.65F : 0.9F, blade ? 1.35F : 1.0F);
            burst(piece, ParticleTypes.ELECTRIC_SPARK, 6, 0.2);
        });
        // every lock blows at once: crisp electromagnetic decoupling ring instead of cloudy white smoke
        once(piece, POOF, () -> {
            if (!blade) play(piece, mio_icif_sounds.ARMORY_PULSE.get(), 1.0F, 0.55F);
            Vec3 at = piece.flightPosition(0);
            SuitUpFx.purgeRing(at, PieceFx.tierOf(piece.item()));
            burst(piece, ArmoryRegistry.CORE.get(), 3, 0.08);
        });
        if (age < ArmoryFlight.PURGE_TICKS) return;
        once(piece, PURGE, () -> {
            if (blade) {
                play(piece, mio_icif_sounds.ARMORY_FLYBY.get(), 0.75F, 1.35F);
            } else {
                play(piece, mio_icif_sounds.ARMORY_PURGE.get(), 1.0F, 1.05F);
                burst(piece, ArmoryRegistry.CORE.get(), 5, 0.08);
                burst(piece, ArmoryRegistry.THRUST.get(), 8, 0.12);
            }
        });
        float left = piece.duration() - age;
        if (piece.way() != null && left < ArmoryFlight.SEAT_TICKS + 3) {      // 0.1.11.445: the bay draws it in, then the lock shuts
            if (left < 1.5F) once(piece, LATCH, () -> play(piece, mio_icif_sounds.ARMORY_LATCH.get(), 0.7F, 1.05F));
            return;
        }
        if (!blade) exhaust(piece, 1.4);
    }

    // ------------------------------------------------------------------ emitters
    private static Vec3 velocity(ArmoryPieceEntity piece) {
        return piece.flightPosition(1).subtract(piece.flightPosition(0));
    }

    /**
     * Main engine plume opposite to the direction of travel, in three layers:
     * shock-diamond core at the nozzle, blue-white ion jet, thin vapour trail.
     */
    private static void exhaust(ArmoryPieceEntity piece, double power) {
        Vec3 now = piece.flightPosition(0);
        Vec3 velocity = velocity(piece);
        double speed = velocity.length();
        if (speed < 1.0E-3) return;
        Vec3 back = velocity.scale(-1 / speed);
        Vec3 nozzle = now.add(back.scale(0.28));
        // 1) shock diamonds: three bright knots spaced down the plume
        for (int i = 0; i < 3; i++) {
            Vec3 at = nozzle.add(back.scale(0.12 * i)).add(velocity.scale(RANDOM.nextDouble()));
            spawn(piece, ArmoryRegistry.CORE.get(), at, back.scale(0.02 + speed * 0.1));
        }
        // 2) ion jet: fast, spreading blue-white flame
        int jet = (int) Math.round(4 * power);
        for (int i = 0; i < jet; i++) {
            Vec3 at = nozzle.add(velocity.scale(RANDOM.nextDouble())).add(jitter(0.03));
            Vec3 v = back.scale(0.18 + RANDOM.nextDouble() * 0.12 + speed * 0.15).add(jitter(0.025));
            spawn(piece, ArmoryRegistry.THRUST.get(), at, v);
        }
        // 3) compressed-air vapour trail, lingering behind
        spawn(piece, ArmoryRegistry.TRAIL.get(), now.add(back.scale(0.5)), back.scale(0.01).add(0, 0.004, 0));
        if (RANDOM.nextInt(3) == 0) spawn(piece, ParticleTypes.ELECTRIC_SPARK, nozzle, back.scale(0.25).add(jitter(0.05)));
    }

    /** Retro-thrust: the plume is thrown forward, ahead of the piece, as it brakes. */
    private static void retroBlast(ArmoryPieceEntity piece, int count) {
        Vec3 now = piece.flightPosition(0);
        Vec3 velocity = velocity(piece);
        Vec3 fwd = velocity.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 0) : velocity.normalize();
        for (int i = 0; i < count; i++) {
            double side = RANDOM.nextBoolean() ? 1 : -1;
            Vec3 lateral = new Vec3(-fwd.z, 0, fwd.x).scale(0.18 * side);
            Vec3 at = now.add(lateral).add(fwd.scale(0.2));
            Vec3 v = fwd.scale(0.28 + RANDOM.nextDouble() * 0.15).add(lateral.scale(0.4)).add(jitter(0.03));
            spawn(piece, i % 3 == 0 ? ArmoryRegistry.CORE.get() : ArmoryRegistry.THRUST.get(), at, v);
        }
        if (RANDOM.nextInt(2) == 0) spawn(piece, ArmoryRegistry.TRAIL.get(), now.add(fwd.scale(0.6)), fwd.scale(0.05));
    }

    private static void burst(ArmoryPieceEntity piece, ParticleOptions type, int count, double speed) {
        Vec3 at = piece.flightPosition(0);
        for (int i = 0; i < count; i++) {
            Vec3 v = jitter(speed);
            spawn(piece, type, at.add(v), v);
        }
    }

    private static void spawn(ArmoryPieceEntity piece, ParticleOptions type, Vec3 at, Vec3 v) {
        ((ClientLevel) piece.level()).addParticle(type, at.x, at.y, at.z, v.x, v.y, v.z);
    }

    private static void once(ArmoryPieceEntity piece, int flag, Runnable action) {
        if ((piece.fxFlags & flag) != 0) return;
        piece.fxFlags |= flag;
        action.run();
    }

    private static void play(ArmoryPieceEntity piece, SoundEvent sound, float volume, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new EntityBoundSoundInstance(sound, SoundSource.PLAYERS, volume, pitch, piece, RANDOM.nextLong()));
    }

    private static Vec3 jitter(double scale) {
        return new Vec3(RANDOM.nextGaussian() * scale, RANDOM.nextGaussian() * scale, RANDOM.nextGaussian() * scale);
    }

    /**
     * 0.1.11.451: the engine of each piece on its way, for the ear: loud on the launch, swelling in the air brake, low in the hover.
     */
    public static void report(Minecraft mc, Fleet.Roll roll) {
        for (ArmoryPieceEntity piece : mc.level.getEntitiesOfClass(ArmoryPieceEntity.class, Fleet.listener(mc).getBoundingBox().inflate(Fleet.RANGE))) {
            if (piece.isRemoved() || ArmoryPieceRenderer.isDrawnBlade(piece.item())) continue;
            float age = piece.age(0), flight = piece.duration();
            boolean back = piece.isReturn();
            if (age < 0 || age >= (back ? flight : Course.fly(piece.duration(), piece.plan().settle()))) continue;
            float t = back ? (age - ArmoryFlight.PURGE_TICKS) / Math.max(1, flight - ArmoryFlight.PURGE_TICKS) : age / flight;
            if (t < 0 || back && t > 0.95F) continue;
            Craft craft = roll.craft(piece, 0, "armory_piece", 0, SoundSource.PLAYERS, 1);
            if (craft == null) continue;
            Vec3 at = piece.flightPosition(0);
            craft.x = at.x;
            craft.y = at.y;
            craft.z = at.z;
            craft.boost = !back && age < 3 ? 1 : 0;
            craft.thrust = back ? 0.75F : t < ArmoryFlight.BRAKE_AT ? 0.7F : t < 1 ? 1 : 0.2F;
        }
    }

    /** Ion-jet puff: white-hot core cooling to blue, shrinking and fading. */
    public static final class ThrustParticle extends TextureSheetParticle {
        private final SpriteSet sprites;

        ThrustParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz);
            this.sprites = sprites;
            this.xd = vx; this.yd = vy; this.zd = vz;
            this.friction = 0.84F;
            this.gravity = 0;
            this.lifetime = 7 + random.nextInt(5);
            this.quadSize = 0.12F + random.nextFloat() * 0.07F;
            this.hasPhysics = false;
            setSpriteFromAge(sprites);
            setColor(1, 1, 1);
        }

        @Override
        public void tick() {
            super.tick();
            setSpriteFromAge(sprites);
            float k = age / (float) lifetime;
            setColor(1 - 0.6F * k, 1 - 0.3F * k, 1);
            alpha = 1 - k * k;
            quadSize *= 1.02F - 0.08F * k;
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

        public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new ThrustParticle(level, x, y, z, vx, vy, vz, sprites);
            }
        }
    }

    /** Shock-diamond knot: tiny, white-hot, flickering, gone in a few ticks. */
    public static final class CoreParticle extends TextureSheetParticle {
        private final SpriteSet sprites;

        CoreParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz);
            this.sprites = sprites;
            this.xd = vx; this.yd = vy; this.zd = vz;
            this.friction = 0.6F;
            this.gravity = 0;
            this.lifetime = 3 + random.nextInt(2);
            this.quadSize = 0.10F + random.nextFloat() * 0.05F;
            this.hasPhysics = false;
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            setSpriteFromAge(sprites);
            quadSize *= 0.82F + random.nextFloat() * 0.2F;   // flicker
            setColor(1, 1, 0.92F + random.nextFloat() * 0.08F);
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
        @Override protected int getLightColor(float partialTick) { return 0xF000F0; }

        public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new CoreParticle(level, x, y, z, vx, vy, vz, sprites);
            }
        }
    }

    /** Thin vapour trail: pale, translucent, slowly expanding and fading. */
    public static final class TrailParticle extends TextureSheetParticle {
        private final SpriteSet sprites;

        TrailParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz);
            this.sprites = sprites;
            this.xd = vx; this.yd = vy; this.zd = vz;
            this.friction = 0.92F;
            this.gravity = -0.002F;
            this.lifetime = 22 + random.nextInt(12);
            this.quadSize = 0.14F + random.nextFloat() * 0.06F;
            this.hasPhysics = false;
            this.alpha = 0.45F;
            setSpriteFromAge(sprites);
            float g = 0.88F + random.nextFloat() * 0.08F;
            setColor(g, g, Math.min(1, g + 0.04F));
        }

        @Override
        public void tick() {
            super.tick();
            setSpriteFromAge(sprites);
            float k = age / (float) lifetime;
            alpha = 0.45F * (1 - k);
            quadSize *= 1.035F;
        }

        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

        public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
            @Override
            public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
                return new TrailParticle(level, x, y, z, vx, vy, vz, sprites);
            }
        }
    }
}
