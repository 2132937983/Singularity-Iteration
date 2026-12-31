// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit.flight;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.client.mio_icif_ClientEvents;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.FlightImpactClient;
import com.miophas.singularity_iteration.common.client.suit.HudMessages;
import com.miophas.singularity_iteration.common.client.suit.ManeuverChaseCam;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.FlightController;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.SuitSensorData;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.rule.Descent;
import com.miophas.singularity_iteration.common.suit.rule.FlightGuard;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The flight of the local player (0.1.7.34; split in 0.1.11.421). This client owns its motion: {@link FlightController} works it
 * out, this class gives it the keys and the world, moves the player, tells the server ({@link #send}) and gives the own sounds,
 * FOV and camera roll. The server relays the state to the other clients, where {@link Flyers} shows it.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("null")
public final class LocalFlight {
    private LocalFlight() {}

    static final FlightController FLIGHT = new FlightController();
    /** Blocks to the ground, at most 128; measured once a tick in flight. */
    private static double altitude = FlightPaths.RADAR_RANGE;

    static {
        ClientState.onSessionEnd(LocalFlight::end);
        SuitSensorData.MANEUVER_V2_HOOK = LocalFlight::onServerState;
        SuitSensorData.TRANSIT_HOOK = cue -> BreachFx.onCue(cue);
    }

    public static boolean isFlying() { return FLIGHT.flying(); }
    public static boolean isSlipstream() { return FLIGHT.slipstream(); }
    /** Plunging to the ground in a graviton slam. */
    public static boolean isGravitonSlamming() { return FLIGHT.slamming(); }
    /** The distance of the last tick. */
    public static double speed() { return FLIGHT.speed(); }
    public static float throttle() { return FLIGHT.throttle(); }
    /** A blink keeps the momentum. */
    public static void preserveMomentum(Vec3 next) { FLIGHT.carry(next); }
    /** Turn rate of the view in degrees per second, smoothed. */
    public static float camYawRate() { return camYawRate; }
    static double altitude() { return altitude; }
    static float roll() { return roll; }

    /** 0.1.11.412: no world, no flight. */
    private static void end() {
        FLIGHT.reset();
        ManeuverChaseCam.reset();
        roll = fovBlend = 0;
        lastYaw = Float.NaN;
        STICK.last = null;
        MODES.last = null;
        stopSounds();
    }

    // ------------------------------------------------------------------ movement

    /** Vanilla flight is on, the chestplate is armed and has power (not asked in creative mode). */
    private static boolean able(LocalPlayer player) {
        return player.getAbilities().flying && !player.isSpectator() && !player.isPassenger() && ManeuverMode.isArmed(player)
            && (player.isCreative() || SuitModules.energy(player, player.getItemBySlot(EquipmentSlot.CHEST)) >= ManeuverMode.MIN_ENERGY);
    }

    /**
     * Once a tick, in {@code LocalPlayer.aiStep} between the keys and {@code travel}: the velocity set here is the move of this
     * tick. LOW: other handlers change the input first.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        if (!FLIGHT.ready(able(player), player.onGround(), player.getDeltaMovement(), cue -> show(player, cue))) {
            Vec3 falls = player.getDeltaMovement();
            // 0.1.11.450: a flight that ran out of power is let down on the reserve; the server pays for it and counts the landing
            if (ManeuverMode.descends(player, -falls.y)) player.setDeltaMovement(falls.x, Descent.velocity(falls.y), falls.z);
            return;
        }
        Input input = event.getInput();
        boolean up = input.jumping, down = input.shiftKeyDown;
        boolean boost = mio_icif_ClientEvents.BOOST_KEY != null && mio_icif_ClientEvents.BOOST_KEY.isDown() || Minecraft.getInstance().options.keySprint.isDown();
        var controls = new FlightController.Controls(input.forwardImpulse, input.leftImpulse, up, down, boost);
        Vec3 v = FLIGHT.steer(flyer(player), controls, new FlightPaths(player), cue -> show(player, cue));
        // the motion goes to vanilla as it is: no walking, and without the step that aiStep adds for jump and sneak in flight
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = false;
        double step = player.getAbilities().getFlyingSpeed() * 3.0;
        player.setDeltaMovement(v.x, v.y - (up ? step : 0) + (down ? step : 0), v.z);
        player.hasImpulse = true;
        send(false);
    }

    private static FlightController.Flyer flyer(LocalPlayer player) {
        FrameCore core = FrameCores.core(player.getItemBySlot(EquipmentSlot.CHEST));
        boolean propulsion = core == FrameCore.PROPULSION;
        var phase = player.isCreative() ? null : QuantumClient.sync();
        return new FlightController.Flyer(player.position(), player.getYRot(), player.getViewVector(1.0F), player.onGround(), player.isInWater(),
            player.horizontalCollision, core == FrameCore.GRAVITON, propulsion, propulsion ? FrameCores.PROPULSION_VECTORING : 1.0,
            phase == null ? 100F : phase.coherence(), phase != null && phase.decoherent() > 0);
    }

    /** What the flight asks about the world. */
    private record FlightPaths(LocalPlayer player) implements FlightController.Surroundings {
        static final double RADAR_RANGE = 128.0;
        private static final double[] PROBES = {12, 24, 38};

        @Override
        public double altitude() {
            Vec3 start = player.position().add(0, 0.1, 0);
            double ground = surface(start, start.add(0, -RADAR_RANGE, 0));
            return Double.isNaN(ground) ? RADAR_RANGE : Math.max(0.0, player.getY() - ground);
        }

        @Override
        public int clearChunks(Vec3 direction) {
            Vec3 flat = new Vec3(direction.x, 0, direction.z);
            if (flat.lengthSqr() < 1.0E-4) return 3;
            flat = flat.normalize().scale(16);
            for (int step = 1; step <= 3; step++) if (!loaded(player.getX() + flat.x * step, player.getZ() + flat.z * step)) return step - 1;
            return 3;
        }

        @Override
        public double groundAhead(Vec3 direction, double cruise) {
            double highest = Double.NaN, top = Math.max(player.getY(), cruise) + 18.0, bottom = Math.min(player.getY(), cruise) - 24.0;
            for (double distance : PROBES) {
                double x = player.getX() + direction.x * distance, z = player.getZ() + direction.z * distance;
                double ground = loaded(x, z) ? surface(new Vec3(x, top, z), new Vec3(x, bottom, z)) : Double.NaN;
                if (Double.isNaN(highest) || ground > highest) highest = ground;
            }
            return highest;
        }

        @Override
        public FlightGuard.Way guarded() {
            SuitProfile p = SuitProfile.existing(player);
            return p != null && p.reflex(Reflex.BRAKE) ? this::free : null;
        }

        /** Five lines through the body: its middle, head and feet, and the two shoulders. */
        private double free(double x, double y, double z, double dx, double dy, double dz) {
            double flat = Math.sqrt(dx * dx + dz * dz), half = player.getBbWidth() * 0.5, sx = flat < 1.0E-6 ? half : -dz / flat * half, sz = flat < 1.0E-6 ? 0 : dx / flat * half;
            double tall = player.getBbHeight(), best = 1;
            boolean side = true;
            for (int i = 0; i < 5; i++) {
                double out = i == 3 ? 1 : i == 4 ? -1 : 0;
                Vec3 from = new Vec3(x + sx * out, y + (i == 1 ? 0.15 : i == 2 ? tall - 0.1 : tall * 0.5), z + sz * out);
                var hit = player.level().clip(new ClipContext(from, from.add(dx, dy, dz), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (hit.getType() == HitResult.Type.MISS) continue;
                double part = Math.sqrt(hit.getLocation().distanceToSqr(from) / Math.max(1.0E-9, dx * dx + dy * dy + dz * dz));
                if (part >= best) continue;
                best = part;
                side = hit.getDirection().getAxis().isHorizontal();
            }
            return best >= 1 ? 1 : side ? best : -Math.max(1.0E-6, best);
        }

        private boolean loaded(double x, double z) {
            return player.level().getChunkSource().getChunkNow(Mth.floor(x) >> 4, Mth.floor(z) >> 4) != null;
        }

        private double surface(Vec3 from, Vec3 to) {
            var hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            return hit.getType() == HitResult.Type.MISS ? Double.NaN : hit.getLocation().y;
        }
    }

    /** After the move of each tick. */
    static void afterMove(LocalPlayer player) {
        if (!FLIGHT.flying()) {
            FLIGHT.rest();
            stopSounds();
            return;
        }
        FLIGHT.moved(player.position().subtract(player.xo, player.yo, player.zo), player.onGround(), player.verticalCollision);
        altitude = new FlightPaths(player).altitude();
        if (!LoopSounds.playing(wind)) wind = FlightLoop.start(new WindSound(player));
        if (!LoopSounds.playing(hum)) hum = FlightLoop.start(new HumSound(player));
    }

    // ------------------------------------------------------------------ what the flyer sees and hears of it

    private static void show(LocalPlayer player, FlightController.Cue cue) {
        switch (cue) {
            case START -> {
                MODES.last = null;
                ManeuverChaseCam.reset();
            }
            case STOP -> {
                MODES.last = null;
                ManeuverChaseCam.reset();
                send(true);
            }
            case TAKEOFF -> takeoff(player);
            case SLIPSTREAM -> {
                FlightHud.flashSlipstream();
                FlightImpactClient.jump(player);
                ManeuverChaseCam.kickDistance(3.2F);
                play(player, mio_icif_sounds.PHASE_ON, 0.85F, 1.25F);
                play(player, mio_icif_sounds.WINGMAN_BOOST, 0.90F, 0.80F);
            }
            case SLAM -> {
                FlightImpactClient.boost(player);
                play(player, mio_icif_sounds.AIR_CANNON_CHARGE, 0.85F, 0.75F);
            }
            case AIR_BRAKE -> {
                FlightImpactClient.brake(player, Mth.clamp((float) (FLIGHT.velocity().length() / 4.5), 0.35F, 1.0F));
                play(player, mio_icif_sounds.ARMORY_BRAKE, 0.85F, 1.15F);
            }
            case GUARD -> {
                FlightImpactClient.brake(player, Mth.clamp((float) (FLIGHT.velocity().length() / 6), 0.2F, 0.7F));
                play(player, mio_icif_sounds.ARMORY_BRAKE, 0.6F, 1.0F);
                HudMessages.post("reflex_" + Reflex.BRAKE.id, HudMessages.P_REFLEX, HudMessages.NOTE, Component.translatable(Reflex.BRAKE.nameKey()), Component.translatable(Reflex.BRAKE.saidKey()));
            }
            case AUTOPILOT_ON -> play(player, mio_icif_sounds.FCS_LOCK, 0.75F, 1.25F);
            case AUTOPILOT_OFF -> play(player, mio_icif_sounds.UI_TOGGLE, 0.6F, 0.85F);
            case LOCK_ON -> play(player, mio_icif_sounds.UI_TOGGLE, 0.6F, 1.3F);
            case LOCK_OFF -> play(player, mio_icif_sounds.UI_TOGGLE, 0.6F, 0.9F);
        }
    }

    static void play(LocalPlayer player, Supplier<SoundEvent> sound, float volume, float pitch) {
        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), sound.get(), SoundSource.PLAYERS, volume, pitch, false);
    }

    static boolean firstPerson() { return Minecraft.getInstance().options.getCameraType().isFirstPerson(); }

    private static void takeoff(LocalPlayer player) {
        FlightImpactClient.takeoff(player);   // 0.1.11.68 (R2): the take-off burst and a light shake
        play(player, mio_icif_sounds.MANEUVER_TAKEOFF, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ the server

    /**
     * One kind of state packet: at a change, but not before {@code rest} ticks, and every second, so the other clients keep the
     * state (they drop it after 3 s). Nothing goes to a server without the channel.
     */
    private static final class Report<P extends CustomPacketPayload> {
        private final CustomPacketPayload.Type<P> type;
        private final int rest;
        private int since;
        private @Nullable P last;

        Report(CustomPacketPayload.Type<P> type, int rest) {
            this.type = type;
            this.rest = rest;
        }

        void offer(P now, boolean atOnce, boolean changed) {
            var connection = Minecraft.getInstance().getConnection();
            if (connection == null || !connection.hasChannel(type)) return;
            if (++since < 20 && !atOnce && !(changed && since >= rest)) return;
            since = 0;
            last = now;
            PacketDistributor.sendToServer(now);
        }
    }

    private static final Report<SuitPackets.ManeuverInput> STICK = new Report<>(SuitPackets.ManeuverInput.TYPE, 2);
    private static final Report<SuitPackets.ManeuverControl> MODES = new Report<>(SuitPackets.ManeuverControl.TYPE, 3);

    /** Throttle and stick, and the modes with speed and bank. @param atOnce at the end of the flight */
    private static void send(boolean atOnce) {
        var stick = new SuitPackets.ManeuverInput(FLIGHT.throttle(), FLIGHT.stickForward(), FLIGHT.stickSideways(), FLIGHT.locked());
        var was = STICK.last;
        STICK.offer(stick, atOnce, was == null || Math.abs(was.throttle() - stick.throttle()) > 0.04F
            || was.forward() != stick.forward() || was.sideways() != stick.sideways() || was.locked() != stick.locked());
        var modes = new SuitPackets.ManeuverControl(FLIGHT.flags(), (float) FLIGHT.pace(), roll);
        var had = MODES.last;
        MODES.offer(modes, atOnce || had == null || had.flags() != modes.flags(),
            had != null && (Math.abs(had.speed() - modes.speed()) > 0.20F || Math.abs(had.bankRoll() - modes.bankRoll()) > 4.0F));
    }

    /** The server ends a slipstream or a slam that it does not allow. */
    private static void onServerState(SuitPackets.ManeuverV2State state) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null && state.entityId() == me.getId() && FLIGHT.allow(state.flags())) FlightImpactClient.brake(me, 0.7F);
    }

    // ------------------------------------------------------------------ sound

    private static @Nullable FlightLoop wind, hum;

    private static void stopSounds() {
        if (wind != null) wind.end();
        if (hum != null) hum.end();
        wind = hum = null;
    }

    /** A loop at the listener that ends with the flight. */
    private abstract static class FlightLoop extends AbstractTickableSoundInstance {
        private final LocalPlayer player;

        FlightLoop(LocalPlayer player, SoundEvent sound) {
            super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.player = player;
            looping = true;
            delay = 0;
            volume = 0.01F;
            relative = true;
        }

        static FlightLoop start(FlightLoop loop) {
            Minecraft.getInstance().getSoundManager().play(loop);
            return loop;
        }

        void end() { stop(); }

        @Override
        public void tick() {
            if (player.isRemoved() || !FLIGHT.flying()) stop();
            else mix((float) FLIGHT.speed(), Flyers.warpGather(player, 1.0F));
        }

        /** Sets volume and pitch. @param gather the hush before the barrier, 0..1 */
        abstract void mix(float speed, float gather);
    }

    /** The wind; nearly silent just before the barrier. */
    private static final class WindSound extends FlightLoop {
        WindSound(LocalPlayer player) { super(player, mio_icif_sounds.MANEUVER_WIND.get()); }

        @Override
        void mix(float speed, float gather) {
            float s = Math.min(1.35F, speed / (float) ManeuverRules.STANDARD_TOP_SPEED);
            volume = (0.08F + Math.min(1.0F, s) * 0.88F) * (1.0F - 0.80F * gather);
            pitch = (0.68F + s * 0.60F) * (1.0F - 0.25F * gather) * (FLIGHT.slipstream() ? 1.15F : 1.0F);
        }
    }

    /** The hum of the drive; it rises while the wind falls. */
    private static final class HumSound extends FlightLoop {
        HumSound(LocalPlayer player) { super(player, mio_icif_sounds.SUIT_EM_HUM.get()); }

        @Override
        void mix(float speed, float gather) {
            float s = Math.min(1.5F, speed / (float) ManeuverRules.PHASE_BREACH_SPEED), slip = FLIGHT.slipBlend();
            volume = Math.min(0.65F, 0.05F + 0.16F * s + 0.26F * gather + 0.22F * slip);
            pitch = 0.80F + 0.30F * s + 0.35F * gather + 0.30F * slip;
        }
    }

    // ------------------------------------------------------------------ camera

    /** Camera roll in degrees and the added FOV (a fraction), both smoothed. */
    private static float roll, fovBlend, camYawRate, lastYaw = Float.NaN;
    private static long lastFrame;

    /** Wider with the speed: up to 30 %, 38 % in the slipstream; a little narrower just before the barrier. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        float target = 0F;
        LocalPlayer player = Minecraft.getInstance().player;
        if (FLIGHT.flying() && FcsClientConfig.speedFov()) {
            float pull = player == null ? 0F : 0.045F * Flyers.warpGather(player, 1.0F);
            target = Math.max(-0.03F, (float) Math.min(0.30F + 0.08F * FLIGHT.slipBlend(), FLIGHT.speed() * 0.068) - pull);
        }
        fovBlend += (target - fovBlend) * 0.14F;
        if (Math.abs(fovBlend) > 0.001F) event.setNewFovModifier(event.getNewFovModifier() * (1 + fovBlend));
    }

    /** The camera banks into a turn, the same at every frame rate. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.016F : Math.min(0.1F, Math.max(1.0E-4F, (now - lastFrame) * 1.0E-9F));
        lastFrame = now;
        float yaw = player.getViewYRot((float) event.getPartialTick());
        float rate = Float.isNaN(lastYaw) ? 0F : Mth.wrapDegrees(yaw - lastYaw) / dt;
        lastYaw = yaw;
        camYawRate += (rate - camYawRate) * ManeuverRules.expAlpha(14.0F, dt);

        float target = 0F;
        if (FLIGHT.flying() && FcsClientConfig.cameraRoll()) {
            float cruise = Math.min(1F, Math.max(FLIGHT.throttle(), FLIGHT.slipBlend()) / 0.35F), bank = FLIGHT.slipstream() ? 28F : 22F;
            target = Mth.clamp(camYawRate * 0.024F, -bank, bank) * cruise - FLIGHT.stickSideways() * 2.5F * (1F - cruise);
        }
        roll += (target - roll) * ManeuverRules.expAlpha(7.5F, dt);
        if (Math.abs(roll) > 0.03F) event.setRoll(event.getRoll() + roll);
    }
}
