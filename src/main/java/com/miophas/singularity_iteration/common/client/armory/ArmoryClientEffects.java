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
import com.miophas.singularity_iteration.common.bastion.house.Gear;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.util.HashMap;
import java.util.Map;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import com.miophas.singularity_iteration.common.client.suit.ArrivalHud;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.SuitBoot;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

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
        ArrivalHud.see(piece);
        if (piece.isStraight()) return;   // 0.1.11.64 (Q3): the pieces of a Clean Slate fly home bare (no sparks, ion trail or gate)
        if (piece.bay() != null) {
            docked(piece);
            return;
        }
        if (FcsClientConfig.motionFx()) PieceFx.record(piece);   // 0.1.10.31 ion trail
        GateFx.tick(piece);                                         // 0.1.10.32 transfer gates of far summons
        float age = piece.age(0);
        if (piece.isReturn()) {
            if (age >= 0) tickReturn(piece, age);
        } else {
            tickDeliver(piece, age);
        }
    }

    // ------------------------------------------------------------------ 0.1.11.470 (BASTION): out of a bay, and back into it
    /** Nothing flies and nothing burns. One hears the bay let go, what holds the parts, each part that closes; on the way back every piece that comes off, and the bay that takes the suit. */
    private void docked(ArmoryPieceEntity piece) {
        float age = piece.age(0);
        if (age < 0) return;
        Route route = piece.plan().route();
        PieceVoice voice = PieceVoice.of(route);
        boolean blade = ArmoryPieceRenderer.isDrawnBlade(piece.item());
        if (!piece.isReturn()) {
            once(piece, UNLOCK, () -> { if (leads(piece)) play(piece, mio_icif_sounds.ARMORY_UNLOCK.get(), 0.6F, 0.95F); });
            if (age >= 4) once(piece, LAUNCH, () -> { if (leads(piece)) play(piece, route == Route.QUANTUM ? voice.launch : voice.part); });
            piece.fxFlags |= UNFOLD;      // said already, once for the suit
            if (piece.piece().isArmor()) close(piece, route, voice);
            else if (age >= piece.duration()) grip(piece, blade);
            return;
        }
        once(piece, UNLOCK, () -> play(piece, (piece.piece() == ArmoryPiece.HEAD ? mio_icif_sounds.ARMOR_VISOR_OPEN : mio_icif_sounds.ARMORY_UNLOCK).get(), 0.5F, 0.97F + RANDOM.nextFloat() * 0.06F));
        if (piece.duration() - age < 1.5F) once(piece, LATCH, () -> { if (leads(piece)) play(piece, mio_icif_sounds.ARMORY_LATCH.get(), 0.7F, 0.9F); });
    }

    /** One piece speaks for all that go the same way with the same wearer. */
    private static boolean leads(ArmoryPieceEntity piece) {
        for (ArmoryPieceEntity o : ArmoryRenderer.pieces(piece.level()))
            if (o != piece && o.bay() != null && !o.isRemoved() && o.isReturn() == piece.isReturn() && o.target() == piece.target() && o.piece().ordinal() < piece.piece().ordinal()) return false;
        return true;
    }

    // ------------------------------------------------------------------ delivery
    private void tickDeliver(ArmoryPieceEntity piece, float age) {
        boolean blade = ArmoryPieceRenderer.isDrawnBlade(piece.item());
        Route route = piece.plan().route();
        PieceVoice voice = PieceVoice.of(route);      // the further the science, the less it needs to shout
        if (age < 0) {
            if (blade || age < -ArmoryFlight.HATCH_TICKS) return;
            if (piece.way() != null) {      // 0.1.11.445: off the suit in its bay: a lock opens, nothing vents
                once(piece, UNLOCK, () -> play(piece, mio_icif_sounds.ARMORY_UNLOCK.get(), 0.7F, 0.95F + RANDOM.nextFloat() * 0.1F));
            } else if (piece.piece() == ArmoryPiece.CHEST) {      // 0.1.11.467: the arms of the Armory let go: one sound for the suit
                once(piece, UNLOCK, () -> play(piece, mio_icif_sounds.ARMORY_ARM_RELEASE.get(), 0.7F, 1));
            } else if (route == Route.CARRIER && RANDOM.nextInt(3) == 0) {      // pressurising in the hatch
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
                if (!route.jet) {      // nothing is lit that does not burn
                    play(piece, voice.launch);
                    return;
                }
                play(piece, PieceVoice.lift(piece.piece()).get(), voice.launch.volume(), voice.launch.pitch() * (0.97F + RANDOM.nextFloat() * 0.06F));
                Vec3 at = piece.flightPosition(0);
                for (int i = 0; i < 6; i++) spawn(piece, ArmoryRegistry.CORE.get(), at.add(jitter(0.1)), jitter(0.05));
            });
            if (fly - age <= 18) once(piece, FLYBY, () -> play(piece, voice.pass));
            boolean jet = route.jet;
            if (u >= ArmoryFlight.BRAKE_AT) {
                once(piece, BRAKE, () -> {
                    play(piece, voice.brake);
                    if (jet) retroBlast(piece, 10);
                });
                if (jet) retroBlast(piece, 2);
            } else if (jet) exhaust(piece, u < 0.12 ? 1.8 : 0.9);
            return;
        }
        if (piece.piece().isArmor()) close(piece, route, voice);
        else if (age >= flight) grip(piece, blade);
    }

    /** The parts go home: one beat for each that matters, never two at once. */
    private void close(ArmoryPieceEntity piece, Route route, PieceVoice voice) {
        Fitting f = Fittings.of(piece);
        Choreography way = f.way();
        float since = piece.since(0), done = way == null ? piece.plan().settle() : way.schedule.last;
        if (since >= (way == null ? -4 : way.schedule.first)) once(piece, UNFOLD, () -> play(piece, voice.part));
        if (way != null && since > f.heard) {
            int most = -1;
            for (var p : way.assembly.parts) {
                float at = way.schedule.lock[p.index];
                if (at > f.heard && at <= since && !way.grows(p) && p.weight > (most < 0 ? 0 : way.assembly.parts.get(most).weight)) most = p.index;
            }
            f.heard = since;
            if (most >= 0) beat(piece, way.assembly.parts.get(most).weight, route, voice);
        }
        if (since < done) return;
        once(piece, LOCK, () -> {
            if (piece.piece() == ArmoryPiece.HEAD) play(piece, mio_icif_sounds.ARMOR_VISOR_CLOSE.get(), 0.9F, 1.0F);
        });
        if (since >= done + 2) once(piece, HISS, () -> {
            play(piece, voice.whole);
            finished(piece);
        });
    }

    /** The last beat each wearer heard, in ticks of the level: two pieces that close at once share it. */
    private static final Int2LongOpenHashMap BEATS = ClientState.perLevel(new Int2LongOpenHashMap());

    private static void beat(ArmoryPieceEntity piece, int weight, Route route, PieceVoice voice) {
        PieceVoice.Note note = voice.beat(weight);
        if (note == null) return;
        int who = piece.target() == null ? piece.getId() : piece.target().getId();
        long now = piece.level().getGameTime(), last = BEATS.getOrDefault(who, -100L);
        if (now - last < (weight >= 3 ? Math.min(2, voice.gap) : voice.gap)) return;
        BEATS.put(who, now);
        play(piece, note.sound().get(), note.volume(), note.pitch() * (0.97F + RANDOM.nextFloat() * 0.06F));
        if (weight >= 3 && route == Route.CARRIER) burst(piece, ParticleTypes.ELECTRIC_SPARK, 5, 0.16);
    }

    /** What belongs into a hand is in it. */
    private void grip(ArmoryPieceEntity piece, boolean blade) {
        once(piece, LATCH, () -> {
            if (blade) {
                play(piece, SoundEvents.PLAYER_ATTACK_SWEEP, 0.65F, 1.45F);
                play(piece, SoundEvents.AMETHYST_CLUSTER_HIT, 0.75F, 1.65F);
            } else {
                play(piece, Gear.ready(piece.item()), 0.9F, 1);
            }
            if (blade || piece.plan().route() == Route.CARRIER) burst(piece, ParticleTypes.ELECTRIC_SPARK, 4, 0.14);
        });
    }

    private static void finished(ArmoryPieceEntity piece) {
        // 0.1.10.32 (A-5): the last piece of the suit-up is home: the suit boots (0.1.11.467: once, and not for what comes into a hand)
        if (piece.target() instanceof LivingEntity wearer && lastToLock(piece)) {
            SuitBoot.start(wearer);
        }
    }

    /** 0.1.10.32: true when every other piece of armour for the same wearer has been here before. */
    static boolean lastToLock(ArmoryPieceEntity piece) {
        var target = piece.target();
        if (target == null) return false;
        for (ArmoryPieceEntity other : piece.level().getEntitiesOfClass(ArmoryPieceEntity.class, target.getBoundingBox().inflate(96))) {
            if (other == piece || other.isReturn() || other.isRemoved() || other.item().isEmpty() || other.target() != target || !other.piece().isArmor()) continue;
            if ((other.fxFlags & HISS) == 0) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ return
    private void tickReturn(ArmoryPieceEntity piece, float age) {
        boolean blade = ArmoryPieceRenderer.isDrawnBlade(piece.item());
        once(piece, UNLOCK, () -> {
            play(piece, blade ? SoundEvents.PLAYER_ATTACK_SWEEP : (piece.piece() == ArmoryPiece.HEAD ? mio_icif_sounds.ARMOR_VISOR_OPEN : mio_icif_sounds.ARMORY_UNLOCK).get(),
                blade ? 0.65F : 0.9F, blade ? 1.35F : 1.0F);
            if (piece.plan().route() == Route.CARRIER) burst(piece, ParticleTypes.ELECTRIC_SPARK, 6, 0.2);
        });
        // every lock lets go at once
        once(piece, POOF, () -> {
            if (!blade) play(piece, mio_icif_sounds.ARMORY_PULSE.get(), piece.plan().route() == Route.ECLIPSE ? 0.5F : 1.0F, 0.55F);
        });
        if (age < ArmoryFlight.PURGE_TICKS) return;
        once(piece, PURGE, () -> {
            if (blade) {
                play(piece, mio_icif_sounds.ARMORY_FLYBY.get(), 0.75F, 1.35F);
            } else {
                if (!piece.plan().route().jet) {
                    play(piece, PieceVoice.of(piece.plan().route()).launch);
                    return;
                }
                play(piece, mio_icif_sounds.ARMORY_PURGE.get(), 0.6F, 1.05F * PieceVoice.weight(piece.piece()));
                play(piece, mio_icif_sounds.ARMORY_HOME.get(), 0.9F, PieceVoice.weight(piece.piece()));
                burst(piece, ArmoryRegistry.CORE.get(), 5, 0.08);
                burst(piece, ArmoryRegistry.THRUST.get(), 8, 0.12);
            }
        });
        float left = piece.duration() - age;
        if (piece.way() != null && left < ArmoryFlight.SEAT_TICKS + 3) {      // 0.1.11.445: the bay draws it in, then the lock shuts
            if (left < 1.5F) once(piece, LATCH, () -> play(piece, mio_icif_sounds.ARMORY_LATCH.get(), 0.7F, 1.05F));
            return;
        }
        if (!blade && piece.plan().route().jet) exhaust(piece, 1.4);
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

    private static void play(ArmoryPieceEntity piece, @Nullable PieceVoice.Note note) {
        if (note != null) play(piece, note.sound().get(), note.volume(), note.pitch() * PieceVoice.weight(piece.piece()) * (0.97F + RANDOM.nextFloat() * 0.06F));
    }

    private static Vec3 jitter(double scale) {
        return new Vec3(RANDOM.nextGaussian() * scale, RANDOM.nextGaussian() * scale, RANDOM.nextGaussian() * scale);
    }

    /**
     * 0.1.11.451: the engine of each piece on its way, for the ear: loud on the launch, swelling in the air brake, low in the hover.
     * 0.1.11.467: a piece without an engine has the voice of the field that carries it; and while a suit closes round its wearer its own
     * voice comes up with the share of it that is home.
     */
    public static void report(Minecraft mc, Fleet.Roll roll) {
        Map<LivingEntity, float[]> closing = null;
        for (ArmoryPieceEntity piece : mc.level.getEntitiesOfClass(ArmoryPieceEntity.class, Fleet.listener(mc).getBoundingBox().inflate(Fleet.RANGE))) {
            if (piece.isRemoved() || ArmoryPieceRenderer.isDrawnBlade(piece.item())) continue;
            float age = piece.age(0), flight = piece.duration();
            boolean back = piece.isReturn();
            if (!back && piece.piece().isArmor()) closing = closing(piece, closing);
            if (piece.bay() != null || age < 0 || age >= (back ? flight : Course.fly(piece.duration(), piece.plan().settle()))) continue;
            float t = back ? (age - ArmoryFlight.PURGE_TICKS) / Math.max(1, flight - ArmoryFlight.PURGE_TICKS) : age / flight;
            if (t < 0 || back && t > 0.95F) continue;
            Route route = piece.plan().route();
            Craft craft = roll.craft(piece, 0, route.jet ? "armory_piece" : "armory_field", 0, SoundSource.PLAYERS, 1);
            if (craft == null) continue;
            craft.variant = route.ordinal();
            Vec3 at = piece.flightPosition(0);
            craft.x = at.x;
            craft.y = at.y;
            craft.z = at.z;
            craft.boost = !back && age < 3 ? 1 : 0;
            craft.thrust = back ? 0.75F : t < ArmoryFlight.BRAKE_AT ? 0.7F : t < 1 ? 1 : 0.2F;
        }
        if (closing != null) closing.forEach((wearer, at) -> {
            Craft craft = roll.craft(wearer, CLOSING_PART, "suit_closing", 1, SoundSource.PLAYERS, 1);
            if (craft == null) return;
            craft.thrust = at[0];
            craft.variant = (int) at[1];
        });
    }

    /** Among the sounds of one body ({@link Fleet.Roll#craft}). */
    private static final int CLOSING_PART = 6;

    /** Several pieces close at once, and there is one voice: it follows the one that is furthest. */
    @Nullable
    private static Map<LivingEntity, float[]> closing(ArmoryPieceEntity piece, @Nullable Map<LivingEntity, float[]> to) {
        if (piece.plan().route() == Route.CARRIER || !(piece.target() instanceof LivingEntity wearer)) return to;
        Fitting f = Fittings.of(piece);
        float since = piece.since(0);
        if (f.way() == null || since < 0 || since > f.way().schedule.last) return to;
        if (to == null) to = new HashMap<>(4);
        float[] at = to.computeIfAbsent(wearer, w -> new float[2]);
        at[0] = Math.max(at[0], f.share(0));
        at[1] = piece.plan().route().ordinal();
        return to;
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
