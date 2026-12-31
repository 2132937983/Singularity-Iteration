// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit;

import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_chestplate_quantum;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumCore;
import com.miophas.singularity_iteration.common.suit.rule.Descent;
import com.miophas.singularity_iteration.common.suit.rule.Reflex;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/**
 * Special Maneuver Mode of the quantum chestplates (server half, 0.1.7.34).
 *
 * <p>One console switch arms the full package: free flight, the throttle flight model, the
 * maneuver body pose, the vapour cone, the wake trails, the shock sounds and the flight HUD.
 *
 * <p><b>Server and client split.</b>
 * <ul>
 *   <li>The client half ({@code LocalFlight}) owns the motion. It calculates the velocity
 *       and sets it on the local player. Vanilla sends the position to the server, as for all
 *       player movement. This class does not check the speed.</li>
 *   <li>This class gives flight permission (creative flight attribute and {@code mayfly}). It
 *       takes the power from the chestplate. It relays the throttle and stick state of each flyer
 *       to the players near the flyer. The other clients need this state for the pose and the
 *       effects.</li>
 *   <li>Server checks on the relayed state: the packet handler drops values that are not finite.
 *       {@link #relayState} sets the throttle to 0 when the chestplate is not armed. It clamps the
 *       throttle to 0..1 and the stick to -1..1. It does not check the energy or the flight state.
 *       The packet handler applies {@code PacketRateLimit.MANEUVER_INPUT} first.</li>
 * </ul>
 *
 * <p><b>Flight model (shared constants).</b> The sprint or boost key opens the throttle by
 * {@link #THROTTLE_UP} per tick. When the key is released, the throttle closes by
 * {@link #THROTTLE_DOWN} per tick (two times as fast). Thus 0 to full takes 59 ticks (2.9 s),
 * and full to 0 takes 30 ticks (1.5 s). The target speed is throttle x {@link #MAX_SPEED}. Each tick
 * the client moves the velocity towards the view axis by the fraction {@link #grip}. The grip falls
 * when the throttle rises. Thus the flyer drifts wide through fast turns. The shock barrier is at
 * throttle {@link #SHOCK_THROTTLE}.
 *
 * <p><b>Power.</b> {@link #BASE_COST} EU/t plus {@link #SPEED_COST} x speed^2. Speed is in blocks
 * per tick. Examples: hover 6 EU/t, the shock barrier (2.4 blocks/t) 179 EU/t, full speed
 * (4 blocks/t) 486 EU/t.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class ManeuverMode {
    private ManeuverMode() {}

    /** Armor feature key of the console switch. */
    public static final String FEATURE = "special_maneuver";
    /** Top cruise speed in blocks per tick (80 m/s, 288 km/h). */
    public static final double MAX_SPEED = 4.0;
    /** Throttle increase per tick while the boost key is down. */
    public static final float THROTTLE_UP = 0.017F;
    /** Throttle decrease per tick while the boost key is up and the throttle is not locked. */
    public static final float THROTTLE_DOWN = 0.034F;
    /**
     * Throttle of the shock barrier, 0..1. When the throttle crosses it upwards, the client starts
     * the shock ring and the boom. The HUD shows Mach 1 at this throttle.
     */
    public static final float SHOCK_THROTTLE = 0.6F;
    /**
     * Velocity grip at throttle 0 and at throttle 1. The grip is the fraction of the difference
     * between target velocity and current velocity that the client removes in one tick. A lower
     * grip gives a longer drift. The velocity error decays by {@code (1 - grip)} per tick. Thus the
     * time constant is about 2.4 ticks at GRIP_SLOW and about 8.6 ticks at GRIP_FAST.
     */
    public static final double GRIP_SLOW = 0.34, GRIP_FAST = 0.11;
    /** Not used in the current code. */
    public static final double CRUISE_SPEED = 1.1;
    /** Not used in the current code. */
    public static final double BOOST_SPEED = MAX_SPEED;
    /** Speed at the shock barrier in blocks per tick (2.4 blocks/t, 48 m/s). The HUD uses it as Mach 1. */
    public static final double BOOM_SPEED = MAX_SPEED * SHOCK_THROTTLE;
    /**
     * 0.1.11.5: Mach number below which a flyer counts as subsonic again after a barrier crossing. The boom, the shock
     * shell and the HUD mode follow the measured speed (Mach = speed / {@link #BOOM_SPEED}), not the throttle: the speed
     * lags the throttle by about M 0.2 while it rises, and a flyer pressed against a wall has throttle but no speed.
     */
    public static final double MACH_REARM = 0.9;

    /** Mach number of a speed in blocks per tick. */
    public static double mach(double speed) {
        return speed / BOOM_SPEED;
    }

    /**
     * 0.1.11.5: supersonic state with hysteresis. It turns on at Mach 1 and off below {@link #MACH_REARM}, so a flyer at
     * the barrier does not boom again and again.
     */
    public static boolean supersonic(boolean was, double mach) {
        return mach >= 1.0 || was && mach >= MACH_REARM;
    }
    /** Base energy cost in EU per tick while the player flies. */
    public static final long BASE_COST = 6;
    /** Speed cost factor in EU per tick per (blocks per tick)^2. */
    public static final double SPEED_COST = 30;
    /** Minimum chestplate energy in EU to use the mode. */
    public static final long MIN_ENERGY = Descent.RESERVE;
    /** Ticks between two energy extractions. The cost accumulates between them. */
    private static final int BILL_INTERVAL = 10;

    static final ResourceLocation MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "special_maneuver");
    /** +1 on the creative flight attribute. It is transient, so it is not saved with the player. */
    private static final AttributeModifier MODIFIER = new AttributeModifier(MODIFIER_ID, 1.0, AttributeModifier.Operation.ADD_VALUE);

    /** Position of each player at the last server tick. The bill uses it to measure the speed. */
    private static final EntityState<Vec3> lastPos = EntityState.perLife();
    /** Energy owed by each flyer since the last extraction, in EU. */
    private static final EntityState<Double> bill = EntityState.perLife();
    /** Since when the reserve holds a wearer; and after how many ticks they are told. */
    private static final EntityState<long[]> descended = EntityState.perLife();
    private static final int DESCENT_SAID = 5;
    /** Validated server-side V2 flight state per player. */
    private static final EntityState<ServerFlight> serverStates = EntityState.perLife();

    private static final class ServerFlight {
        byte flags;
        float clientSpeed;
        float bankRoll;
        double measuredSpeed;
        Vec3 lastDir = new Vec3(0, 0, 1);
        boolean wasBreach;
        boolean slamArmed;
        double slamStartY;
        long slamArmedTick = -1000;
        /** 0.1.11.450: a bill was not paid in full: it does not fly before {@link Descent#AGAIN}. */
        boolean spent;
    }

    static {
        // opt-in: the switch starts off so the jetpack keeps its usual controls
        ArmorFeatureState.registerDefault(FEATURE, false);
    }

    /** Touch the class during mod construction so the default is registered early. */
    public static void bootstrap() { }

    /** True for the quantum chestplate and the advanced quantum chestplate. */
    public static boolean isFlightChest(ItemStack chest) {
        return chest.getItem() instanceof mio_icif_chestplate_quantum;
    }

    /** The chestplate arms the mode (switch on), regardless of power. */
    public static boolean isArmed(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return isFlightChest(chest) && ArmorFeatures.isEnabled(chest, FEATURE);
    }

    /** Switch on, quantum chestplate worn, power left. */
    public static boolean canUse(Player player) {
        // 0.1.8.0: a full set shares its energy pool with the chestplate.
        return isArmed(player) && SuitModules.energy(player, player.getItemBySlot(EquipmentSlot.CHEST)) >= MIN_ENERGY;
    }

    /**
     * Energy cost of one tick: {@code BASE_COST + SPEED_COST * speed^2}. The square makes high speed
     * expensive.
     *
     * @param speed the speed in blocks per tick.
     * @return the cost in EU for one tick.
     */
    public static double costPerTick(double speed) {
        return BASE_COST + SPEED_COST * speed * speed * dragFactor(speed);
    }

    /** Speed in blocks per tick where the aerodynamic deflection field starts and where it is complete. */
    public static final double FIELD_START = 1.0, FIELD_FULL = 1.8;
    /** Drag removed by a complete deflection field (0.1.8.0). */
    public static final double FIELD_DRAG_CUT = 0.30;

    /**
     * Drag multiplier of the speed cost (0.1.8.0). The aerodynamic deflection field forms in cruise
     * between {@link #FIELD_START} and {@link #FIELD_FULL} blocks per tick (smoothstep) and removes
     * up to {@link #FIELD_DRAG_CUT} of the speed cost. Examples: the shock barrier (2.4 blocks/t)
     * costs 127 EU/t instead of 179 EU/t, full speed (4 blocks/t) 342 EU/t instead of 486 EU/t.
     */
    public static double dragFactor(double speed) {
        double x = Math.max(0, Math.min(1, (speed - FIELD_START) / (FIELD_FULL - FIELD_START)));
        return 1 - FIELD_DRAG_CUT * x * x * (3 - 2 * x);
    }

    /**
     * Velocity grip for a throttle setting. It is a linear blend from {@link #GRIP_SLOW} at
     * throttle 0 to {@link #GRIP_FAST} at throttle 1. The method clamps the throttle to 0..1.
     *
     * <p>Why a low grip at high speed gives drift: in a turn, the client removes only the fraction
     * {@code grip} of the old velocity part per tick. At full throttle the old part falls by 11 % per
     * tick. Thus after a 90 degree turn at 4 blocks per tick, the flyer still moves about
     * {@code 4 / 0.11} = 36 blocks in the old direction.
     */
    public static double grip(float throttle) {
        return GRIP_SLOW + (GRIP_FAST - GRIP_SLOW) * Math.max(0, Math.min(1, throttle));
    }

    /**
     * Server tick of each player.
     *
     * <p>Flight permission: when {@link #canUse} is true and the player is not in creative or
     * spectator mode, the method adds the flight modifier and sets {@code mayfly}. Otherwise it
     * removes the modifier. It clears {@code mayfly} and {@code flying} only when no other source
     * gives flight.
     *
     * <p>Bill: the speed is the distance moved since the last tick, in blocks. The method clamps it
     * to 1.5 x {@link #MAX_SPEED}. Thus a teleport costs no more than 6 blocks per tick. The cost
     * accumulates in {@link #bill}. Every {@link #BILL_INTERVAL} ticks of {@code tickCount}, the
     * method takes the owed energy, rounded up, from the chestplate. When the player stops flying,
     * the method removes the owed energy without a charge.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean creative = player.isCreative() || player.isSpectator();
        ServerFlight st = serverStates.get(player);
        if (st != null && st.spent && SuitModules.energy(player, player.getItemBySlot(EquipmentSlot.CHEST)) >= Descent.AGAIN) st.spent = false;
        boolean use = canUse(player) && (st == null || !st.spent);
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        boolean granted = flight != null && flight.hasModifier(MODIFIER_ID);
        if (use && !creative) {
            if (flight != null && !granted) flight.addTransientModifier(MODIFIER);
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            }
        } else if (granted) {
            flight.removeModifier(MODIFIER_ID);
            // keep mayfly when another modifier still gives flight
            if (!creative && flight.getValue() <= 0 && player.getAbilities().mayfly) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
        Vec3 now = player.position();
        Vec3 before = lastPos.put(player, now);
        boolean activeFlight = use && player.getAbilities().flying && !player.isPassenger();
        if (!activeFlight) {
            endServerSlipstream(player, st);
            if (st != null && player.onGround() && player.level().getGameTime() - st.slamArmedTick > 60) {
                st.slamArmed = false;
            }
            if (st != null) {
                st.measuredSpeed = 0;
                st.wasBreach = false;
                st.flags = 0;
                st.bankRoll = 0;
            }
        }
        // 0.1.10.3: no bill while riding (a mount moves the player, not the thrusters)
        if (!activeFlight || before == null) {
            // 0.1.11.450: what the last ticks of the flight cost is paid when it ends, not forgotten
            Double left = bill.get(player);
            if (left != null) {
                if (left > 0 && !creative && !pay(player, left) && st != null) st.spent = true;
                bill.remove(player);
            }
            if (!creative && before != null) descend(player, before.y - now.y);
            return;
        }
        if (st == null) serverStates.put(player, st = new ServerFlight());
        Vec3 delta = now.subtract(before);
        double rawDist = delta.length();
        double speed = Math.min(ManeuverRules.SLIPSTREAM_TOP_SPEED * 1.5, rawDist);
        st.measuredSpeed = speed;
        if (rawDist > 1.0E-3) st.lastDir = delta.scale(1.0 / rawDist);
        if (st.slamArmed) {
            st.slamStartY = Math.max(st.slamStartY, now.y);
            if (player.level().getGameTime() - st.slamArmedTick > 160) st.slamArmed = false;
        }

        boolean graviton = FrameCores.active(
            player, FrameCore.GRAVITON);
        boolean propulsion = FrameCores.active(
            player, FrameCore.PROPULSION);
        boolean breachNow = !graviton && ManeuverRules.breached(st.wasBreach, speed);
        if (breachNow && !st.wasBreach) {
            broadcastTransitCue(player, st.lastDir, ManeuverRules.CUE_PHASE_BREACH);
        }
        st.wasBreach = breachNow;

        var qs = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        if (qs != null && qs.slipstreamOn) {
            if (!propulsion || graviton) {
                endServerSlipstream(player, st);
            } else if (!creative) {
                QuantumCore.drainSlipstream(
                    player, ManeuverRules.SLIPSTREAM_COHERENCE_PER_SEC / 20.0F);
            }
        }

        if (creative) {
            bill.remove(player);
            return;
        }
        double owed = bill.getOrDefault(player, 0.0) + costPerTick(speed);
        if (player.tickCount % BILL_INTERVAL == 0) {
            if (!pay(player, owed)) st.spent = true;
            owed = 0;
        }
        bill.put(player, owed);
    }

    /** 0.1.11.450: the flight never takes the last thousand EU; they are for {@link Descent}. False when that was not enough for the bill. */
    private static boolean pay(ServerPlayer player, double owed) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        long bill = (long) Math.ceil(owed), due = Descent.payable(bill, SuitModules.energy(player, chest));
        if (due > 0) SuitModules.extract(player, chest, due);
        return due >= bill;
    }

    /** The reserve of the chestplate lets {@code player} down, who falls by {@code fall} a tick; the client that owns the motion asks the same. */
    public static boolean descends(Player player, double fall) {
        if (!isArmed(player) || player.getAbilities().flying || player.isFallFlying() || player.isInWater() || player.isPassenger()) return false;
        SuitProfile p = SuitProfile.existing(player);
        return Descent.holds(p != null && p.reflex(Reflex.DESCENT), !player.onGround(), player.getAbilities().mayfly, fall, SuitModules.energy(player, player.getItemBySlot(EquipmentSlot.CHEST)));
    }

    /** The descent is paid for here. A landing is worth the speed that was measured, so a client that falls on is hurt as before. */
    private static void descend(ServerPlayer player, double fall) {
        if (!descends(player, fall)) return;
        SuitModules.extract(player, player.getItemBySlot(EquipmentSlot.CHEST), Descent.COST);
        player.fallDistance = Math.min(player.fallDistance, (float) Descent.worth(fall));
        long now = player.level().getGameTime();
        long[] held = descended.getOrCreate(player, () -> new long[2]);      // the last tick, and how many in a row
        held[1] = now - held[0] > 40 ? 1 : held[1] + 1;
        held[0] = now;
        if (held[1] == DESCENT_SAID) SuitReflex.said(player, Reflex.DESCENT);      // not for a step off a wall
    }

    /** Eliminates the vanilla 5x airborne mining speed penalty while hovering or flying in Special Maneuver Mode. */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        if (player != null && !player.onGround() && player.getAbilities().flying && !player.isPassenger() && canUse(player)) {
            event.setNewSpeed(event.getNewSpeed() * 5.0F);
        }
    }

    /**
     * Validates and relays Special Maneuver V2 control flags (slipstream, air-brake, speed lock, autopilot, graviton slam).
     */
    public static void handleControl(ServerPlayer player, byte rawFlags, float clientSpeed, float bankRoll) {
        ServerFlight st = serverStates.getOrCreate(player, () -> new ServerFlight());
        boolean allowed = canUse(player) && player.getAbilities().flying && !player.isPassenger();
        byte cleanFlags = allowed ? rawFlags : 0;
        boolean graviton = allowed && FrameCores.active(
            player, FrameCore.GRAVITON);
        boolean propulsion = allowed && FrameCores.active(
            player, FrameCore.PROPULSION);

        // 1. Validate Metric Slipstream request against Propulsion core and Quantum Core coherence
        var qs = QuantumCore.state(player);
        boolean wantSlip = (cleanFlags & ManeuverRules.FLAG_SLIPSTREAM) != 0;
        if (wantSlip && propulsion && !graviton && qs.decoherentTicks == 0
                && (qs.slipstreamOn || player.isCreative() || qs.coherence >= ManeuverRules.SLIPSTREAM_MIN_COHERENCE)) {
            if (!qs.slipstreamOn) {
                qs.slipstreamOn = true;
                qs.sentHash = 0;
                broadcastTransitCue(player, st.lastDir, ManeuverRules.CUE_SLIPSTREAM_IGNITE);
            }
        } else {
            cleanFlags &= ~ManeuverRules.FLAG_SLIPSTREAM;
            if (qs.slipstreamOn) {
                qs.slipstreamOn = false;
                qs.sentHash = 0;
            }
        }

        // 2. Track high-speed electromagnetic air-brake for the Kinetic Discharge combo window
        if ((cleanFlags & ManeuverRules.FLAG_AIR_BRAKE) != 0 && (st.flags & ManeuverRules.FLAG_AIR_BRAKE) == 0) {
            float refSpeed = (float) Math.max(st.measuredSpeed, Math.min(ManeuverRules.SLIPSTREAM_TOP_SPEED, Math.max(0F, clientSpeed)));
            if (refSpeed >= 2.0F) {
                qs.lastAirBrakeTick = player.level().getGameTime();
                qs.airBrakeSpeed = refSpeed;
            }
        }

        // 3. Validate Graviton Collapse Slam arming against Graviton core and server clearance
        if ((cleanFlags & ManeuverRules.FLAG_GRAVITON_SLAM) != 0) {
            if (graviton && !player.onGround() && serverClearance(player) >= ManeuverRules.SLAM_MIN_ALTITUDE * 0.75) {
                if (!st.slamArmed) {
                    st.slamStartY = player.getY();
                } else {
                    st.slamStartY = Math.max(st.slamStartY, player.getY());
                }
                st.slamArmed = true;
                st.slamArmedTick = player.level().getGameTime();
            } else {
                cleanFlags &= ~ManeuverRules.FLAG_GRAVITON_SLAM;
            }
        }

        float clampedSpeed = Math.max(0F, Math.min((float) (ManeuverRules.SLIPSTREAM_TOP_SPEED * 1.5), clientSpeed));
        float clampedRoll = Math.max(-75F, Math.min(75F, bankRoll));
        boolean rejected = cleanFlags != rawFlags;
        st.flags = cleanFlags;
        st.clientSpeed = clampedSpeed;
        st.bankRoll = clampedRoll;
        relayV2State(player, st, rejected);
    }

    private static double serverClearance(ServerPlayer player) {
        Vec3 start = player.position().add(0, 0.1, 0);
        Vec3 end = start.add(0, -40.0, 0);
        var hit = player.level().clip(new ClipContext(
            start, end, ClipContext.Block.COLLIDER,
            ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.MISS
            ? 40.0 : Math.max(0.0, player.getY() - hit.getLocation().y);
    }

    private static void endServerSlipstream(ServerPlayer player, @org.jetbrains.annotations.Nullable ServerFlight st) {
        var qs = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        boolean changed = false;
        if (qs != null && qs.slipstreamOn) {
            qs.slipstreamOn = false;
            qs.sentHash = 0;
            changed = true;
        }
        if (st != null && (st.flags & ManeuverRules.FLAG_SLIPSTREAM) != 0) {
            st.flags &= ~ManeuverRules.FLAG_SLIPSTREAM;
            changed = true;
        }
        if (changed && st != null) relayV2State(player, st, true);
    }

    /** Called by {@code QuantumCore.decohere} when Metric Slipstream burns coherence down to zero. */
    public static void onSlipstreamCollapsed(ServerPlayer player) {
        ServerFlight st = serverStates.get(player);
        Vec3 dir = st != null ? st.lastDir : player.getViewVector(1.0F);
        if (st != null) {
            st.flags &= ~ManeuverRules.FLAG_SLIPSTREAM;
            relayV2State(player, st, true);
        } else {
            SuitPackets.send(player, new SuitPackets.ManeuverV2State(player.getId(), (byte) 0, 0F, 0F));
        }
        broadcastTransitCue(player, dir, ManeuverRules.CUE_DECOHERENCE_COLLAPSE);
    }

    private static void relayV2State(ServerPlayer player, ServerFlight st, boolean includeSelf) {
        var packet = new SuitPackets.ManeuverV2State(player.getId(), st.flags, st.clientSpeed, st.bankRoll);
        if (includeSelf) SuitPackets.send(player, packet);
        for (ServerPlayer viewer : ((ServerLevel) player.level()).players()) {
            if (viewer != player && viewer.distanceToSqr(player) <= 192 * 192) SuitPackets.send(viewer, packet);
        }
    }

    /** Broadcasts a high-altitude Phase Transit cue to observers within {@link ManeuverRules#TRANSIT_SYNC_RANGE} (512 blocks). */
    public static void broadcastTransitCue(ServerPlayer flyer, Vec3 dir, byte kind) {
        Vec3 c = flyer.position().add(0, flyer.getBbHeight() * 0.5, 0);
        Vec3 axis = dir != null && dir.lengthSqr() > 1.0E-4 ? dir.normalize() : flyer.getViewVector(1.0F);
        var cue = new SuitPackets.PhaseTransitCue(flyer.getId(),
            (float) c.x, (float) c.y, (float) c.z,
            (float) axis.x, (float) axis.y, (float) axis.z, kind);
        double rangeSq = ManeuverRules.TRANSIT_SYNC_RANGE * ManeuverRules.TRANSIT_SYNC_RANGE;
        for (ServerPlayer viewer : ((ServerLevel) flyer.level()).players()) {
            if (viewer.distanceToSqr(flyer) <= rangeSq) SuitPackets.send(viewer, cue);
        }
    }

    /** True while {@code player} is sustaining Metric Slipstream on the server. */
    public static boolean inSlipstream(ServerPlayer player) {
        var qs = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        return qs != null && qs.slipstreamOn;
    }

    /** True while {@code player} flies fast enough to generate a drag-reducing phase wake for escorting Wingmen. */
    public static boolean inPhaseWake(ServerPlayer player) {
        ServerFlight st = serverStates.get(player);
        if (st == null) return inSlipstream(player);
        return inSlipstream(player) || st.wasBreach || Math.max(st.measuredSpeed, st.clientSpeed) >= ManeuverRules.PHASE_BREACH_REARM;
    }

    /** True while {@code player} is actively firing palm electromagnetic air-brakes. */
    public static boolean airBraking(ServerPlayer player) {
        ServerFlight st = serverStates.get(player);
        return st != null && (st.flags & ManeuverRules.FLAG_AIR_BRAKE) != 0;
    }

    /** Smoothed bank roll angle (degrees) reported by {@code player} in flight, 0 at rest. */
    public static float bankRollOf(ServerPlayer player) {
        ServerFlight st = serverStates.get(player);
        return st == null ? 0F : st.bankRoll;
    }

    /** Last server-measured maneuver speed (blocks/tick) of {@code player}. */
    public static double measuredSpeed(ServerPlayer player) {
        ServerFlight st = serverStates.get(player);
        return st == null ? 0.0 : Math.max(st.measuredSpeed, st.clientSpeed);
    }

    /**
     * Consumes an armed Graviton Collapse Slam touchdown and returns the validated server drop height (blocks),
     * or 0 when no slam was armed or the drop was too shallow.
     */
    public static double consumeGravitonSlamTouchdown(ServerPlayer player) {
        ServerFlight st = serverStates.get(player);
        if (st == null || !st.slamArmed) return 0.0;
        st.slamArmed = false;
        st.flags &= ~ManeuverRules.FLAG_GRAVITON_SLAM;
        if (player.level().getGameTime() - st.slamArmedTick > 160) return 0.0;
        if (!FrameCores.active(
                player, FrameCore.GRAVITON)) return 0.0;
        double drop = st.slamStartY - player.getY();
        return drop >= ManeuverRules.SLAM_MIN_ALTITUDE * 0.8 ? drop : 0.0;
    }

    /**
     * Consumes the Kinetic Discharge combo window (0.8 s after high-speed air-braking) and returns normalized bonus
     * strength (0.35..1.0), or 0 when not within the window.
     */
    public static float consumeKineticDischarge(ServerPlayer player) {
        var qs = player.getExistingDataOrNull(SuitRegistry.QUANTUM_CORE);
        if (qs == null) return 0F;
        long age = player.level().getGameTime() - qs.lastAirBrakeTick;
        if (age < 0 || age > ManeuverRules.KINETIC_DISCHARGE_WINDOW_TICKS || qs.airBrakeSpeed < 2.0F) return 0F;
        float speed = qs.airBrakeSpeed;
        qs.lastAirBrakeTick = -1000;
        qs.airBrakeSpeed = 0F;
        return 0.35F + 0.65F * Math.min(1.0F, (speed - 2.0F) / 5.5F);
    }

    /**
     * Relays the throttle and stick state of a flyer. The packet handler calls it on the server
     * thread when the flyer sends {@code ManeuverInput}. The handler drops values that are not
     * finite.
     *
     * <p>The method sets the throttle to 0 when the chestplate is not armed. It clamps the throttle
     * to 0..1 and the stick values to -1..1. It sends the state to each other player in the same
     * level within 160 blocks. It does not test if the receiver tracks the flyer.
     *
     * @param player   the flyer.
     * @param throttle the throttle, 0..1.
     * @param forward  the forward stick, -1..1.
     * @param sideways the sideways stick, -1..1.
     * @param locked   true when the throttle is locked.
     */
    public static void relayState(ServerPlayer player, float throttle, float forward, float sideways, boolean locked) {
        if (!isArmed(player)) throttle = 0;
        var state = new SuitPackets.ManeuverState(player.getId(), clamp(throttle), clamp(forward, -1), clamp(sideways, -1), locked);
        for (ServerPlayer viewer : ((ServerLevel) player.level()).players()) {
            if (viewer != player && viewer.distanceToSqr(player) <= 160 * 160) SuitPackets.send(viewer, state);
        }
    }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    private static float clamp(float v, float min) { return Math.max(min, Math.min(1, v)); }
}
