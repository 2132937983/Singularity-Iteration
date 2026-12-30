// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.quantum;

import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.rule.Figure;
import com.miophas.singularity_iteration.common.suit.rule.LevelRules;
import com.miophas.singularity_iteration.common.suit.rule.Overdraft;
import com.miophas.singularity_iteration.common.suit.rule.Totality;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.nano.NanoBursts;
import com.miophas.singularity_iteration.common.suit.nano.NanoCoreState;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.core.api.suit.SuitActionSpec;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleRegistry;
import com.miophas.singularity_iteration.core.api.suit.SuitQuantumActions;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.advancement.SiAdvancements;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.suit.ManeuverMode;
import com.miophas.singularity_iteration.common.suit.ManeuverRules;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Quantum actions (0.1.10.0): the five built-in actions, addon actions of the public API, and the
 * key request path. The action keys are the nano burst keys (V, B): {@code NanoBursts.request}
 * hands a quantum action unit over to {@link #request}. Each action needs its unit running on a worn quantum piece (the deflector
 * and the behaviour predictor act from level 2) and is paid with coherence. 0.1.11.447: a press that the coherence does not cover
 * warns; the same press again within a second is carried out and the suit decoheres for it ({@link Overdraft}). The eclipse suit
 * goes into its totality instead ({@link Totality}).
 *
 * <table>
 *   <caption>Built-in actions (default numbers, server config section QuantumSuit)</caption>
 *   <tr><th>Action</th><th>Unit</th><th>Coherence</th><th>Cooldown</th></tr>
 *   <tr><td>Quantum Blink</td><td>phase jump drive</td><td>25</td><td>2.5 s per charge (a charge per level)</td></tr>
 *   <tr><td>Phase Shift</td><td>phase modulator</td><td>35</td><td>8 s</td></tr>
 *   <tr><td>Force Field (toggle)</td><td>deflector, level 2</td><td>15 + 10/s</td><td>6 s after it falls</td></tr>
 *   <tr><td>Time Dilation</td><td>behaviour predictor, level 2</td><td>60</td><td>25 s</td></tr>
 *   <tr><td>Entangled Volley</td><td>entanglement relay</td><td>20</td><td>10 s</td></tr>
 * </table>
 */
public final class QuantumActions {
    private QuantumActions() {}

    /** Refusal reasons beyond the nano ones (sent in the nano DENIED effect). */
    public static final int DENY_DECOHERENT = 6, DENY_COHERENCE = 7, DENY_BLOCKED = 8, DENY_NO_TARGET = 9, DENY_NO_WINGMAN = 10;
    /** Ticks between two blinks while a charge is left. */
    static final int BLINK_GAP = 6;

    /** The built-in actions in key priority order. */
    public enum Kind {
        BLINK("blink", SuitModuleType.PHASE_JUMP_DRIVE, 1),
        PHASE("phase_shift", SuitModuleType.PHASE_MODULATOR, 1),
        FIELD("force_field", SuitModuleType.DEFLECTOR, 2),
        DILATION("time_dilation", SuitModuleType.BEHAVIOR_PREDICTOR, 2),
        VOLLEY("volley", SuitModuleType.ENTANGLEMENT_RELAY, 1);

        public final String id;
        public final SuitModuleType unit;
        /** The level at which the unit can act. */
        public final int minLevel;
        public static final Kind[] VALUES = values();

        Kind(String id, SuitModuleType unit, int minLevel) {
            this.id = id;
            this.unit = unit;
            this.minLevel = minLevel;
        }

        public String nameKey() { return "quantum.mio_icif.action." + id; }
    }

    // ------------------------------------------------------------------ queries (both sides)

    @Nullable
    public static Kind kind(@Nullable UnitRef unit) {
        return unit == null ? null : kind(unit.builtin());
    }

    /** The action of a built-in unit (the deflector and the predictor have one only as Mk.II), or null. */
    @Nullable
    public static Kind kind(@Nullable SuitModuleType type) {
        for (Kind k : Kind.VALUES) if (k.unit == type) return k;
        return null;
    }

    /** True for a unit whose key does a quantum action (built-in or addon). */
    public static boolean isAction(@Nullable UnitRef unit) {
        if (unit == null) return false;
        if (kind(unit) != null) return true;
        return unit.addon() != null && SuitQuantumActions.get(unit.key()) != null;
    }

    public static boolean isActionKey(String key) {
        return key != null && !key.isEmpty() && !"-".equals(key) && isAction(UnitRef.byKey(key));
    }

    /** The level a unit has where it runs on a worn quantum piece, with energy or without; 0 when it does not run there. */
    public static int potential(Player player, SuitModuleType type) {
        ItemStack piece = SuitModules.wornPieceWith(player, type);
        if (piece.isEmpty() || !SuitModules.isQuantumPiece(piece) || !SuitModules.runs(piece, type.id())) return 0;
        SuitProfile p = SuitProfile.existing(player);
        return LevelRules.level(SuitModules.tier(piece, type.id()), p != null && p.resonates(player, type.discipline()));
    }

    /** Action units that run on worn quantum pieces and can act: the built-in ones, then the addon ones in registration order. */
    public static List<UnitRef> available(Player player) {
        List<UnitRef> out = new ArrayList<>(5);
        for (Kind k : Kind.VALUES) if (QuantumConfig.enabled(k.id) && potential(player, k.unit) >= k.minLevel) out.add(UnitRef.of(k.unit));
        if (!SuitQuantumActions.isEmpty()) {
            for (var action : SuitQuantumActions.all()) {
                var entry = SuitModuleRegistry.get(action.unit());
                if (entry == null || !entry.traits().allows(SuitClass.QUANTUM)) continue;
                UnitRef unit = UnitRef.of(entry.spec());
                ItemStack piece = SuitModules.wornPieceWith(player, unit);
                if (!piece.isEmpty() && SuitModules.isQuantumPiece(piece) && SuitModules.runs(piece, unit.key())) out.add(unit);
            }
        }
        return out;
    }

    /** Costs of an action unit after the config, or null. */
    @Nullable
    public static SuitActionSpec spec(@Nullable UnitRef unit) {
        Kind k = kind(unit);
        if (k != null) {
            return switch (k) {
                case BLINK -> SuitActionSpec.single(QuantumConfig.blinkCost(), QuantumConfig.blinkCooldown());
                case PHASE -> SuitActionSpec.single(QuantumConfig.phaseCost(), QuantumConfig.phaseCooldown());
                case FIELD -> SuitActionSpec.sustained(QuantumConfig.fieldStartCost(), QuantumConfig.fieldPerSecond(), QuantumConfig.fieldCooldown());
                case DILATION -> SuitActionSpec.single(QuantumConfig.dilationCost(), QuantumConfig.dilationCooldown());
                case VOLLEY -> SuitActionSpec.single(QuantumConfig.volleyCost(), QuantumConfig.volleyCooldown());
            };
        }
        var entry = unit == null ? null : SuitQuantumActions.get(unit.key());
        return entry == null ? null : entry.spec();
    }

    /** Translation key of the action name (the unit name for an addon action). */
    public static String nameKey(UnitRef unit) {
        Kind k = kind(unit);
        return k != null ? k.nameKey() : unit.nameKey();
    }

    /** Blink charges of the phase jump drive that runs: one for each level. */
    public static int blinkMaxCharges(Player player) { return Figure.BLINK_CHARGES.i(potential(player, SuitModuleType.PHASE_JUMP_DRIVE)); }

    // ------------------------------------------------------------------ request (server)

    /** Server: action key pressed for {@code unit} (a quantum action unit). */
    public static void request(ServerPlayer player, NanoCoreState keys, UnitRef unit, Vec3 input) { fire(player, keys, unit, input, false); }

    /** 0.1.11.447: the suit acts by itself, at the usual price and cooldown and never on credit; true when it did. */
    public static boolean fireByReflex(ServerPlayer player, SuitModuleType type) {
        QuantumCoreState s = QuantumCore.state(player);
        if (type == SuitModuleType.DEFLECTOR && s.fieldOn || type == SuitModuleType.PHASE_MODULATOR && s.phased()) return false;
        return fire(player, NanoSuit.state(player), type.ref(), Vec3.ZERO, true);
    }

    private static boolean fire(ServerPlayer player, NanoCoreState keys, UnitRef unit, Vec3 input, boolean reflex) {
        QuantumCoreState s = QuantumCore.state(player);
        SuitProfile profile = SuitProfile.of(player);
        Kind kind = kind(unit);
        // a second press ends a running toggle action
        if (kind == Kind.FIELD && s.fieldOn) { QuantumField.stop(player, s, 0); return true; }
        if (kind == null && unit.key().equals(s.addonKey)) { endAddon(player, s, true); return true; }
        ItemStack piece = SuitModules.wornPieceWith(player, unit);
        int level = piece.isEmpty() || !SuitModules.isQuantumPiece(piece) || !SuitModules.isActive(player, unit) ? 0
            : kind == null ? Math.max(1, SuitModules.tier(piece, unit.key())) : SuitModules.level(player, kind.unit);
        SuitActionSpec spec = spec(unit);
        int refused = level <= 0 || kind != null && (!QuantumConfig.enabled(kind.id) || level < kind.minLevel) ? NanoBursts.DENY_OFF
            : s.decoherentTicks > 0 ? DENY_DECOHERENT
            : keys.cooldown(unit.key()) > 0 ? NanoBursts.DENY_COOLDOWN
            : spec == null ? NanoBursts.DENY_NONE : -1;
        if (refused >= 0) return no(player, refused, reflex);
        long now = player.level().getGameTime();
        boolean totality = profile.totality.running(now);
        // 0.1.10.1 Quantum Tunnel combo: a phase shift right after a blink costs half
        boolean tunnel = kind == Kind.PHASE && QuantumSynergies.tunnel(player, s);
        float cost = totality ? 0 : tunnel ? spec.coherenceCost() / 2F : spec.coherenceCost();
        boolean overdraw = false;
        if (spec.sustained()) {
            // a toggle action needs more than its start cost, or it would fall at once
            if (!Overdraft.covers(s.coherence, cost)) return no(player, DENY_COHERENCE, reflex);
        } else if (reflex) {
            if (!Overdraft.covers(s.coherence, cost)) return false;
        } else {
            var verdict = profile.overdraft.press(unit.key(), Overdraft.covers(s.coherence, cost), true, now);
            if (verdict == Overdraft.Verdict.WARN) return no(player, NanoBursts.DENY_OVERDRAFT, false);
            overdraw = verdict == Overdraft.Verdict.OVERDRAW;
        }
        boolean fired;
        if (kind == null) {
            fired = fireAddon(player, s, unit, piece, input, spec);
        } else {
            fired = switch (kind) {
                case BLINK -> blink(player, s, level);
                case PHASE -> phase(player, s, level);
                case FIELD -> QuantumField.start(player, s, level);
                case DILATION -> QuantumDilation.start(player, s, level);
                case VOLLEY -> QuantumVolley.order(player, level);
            };
        }
        if (!fired) return false;
        // 0.1.11.79: "Kamui!" and "Domain Expansion!" (the jump with a decoy is granted where the decoy is placed)
        if (kind == Kind.PHASE) SiAdvancements.grant(player, "phase_shift", "phase");
        else if (kind == Kind.DILATION) SiAdvancements.grant(player, "time_warp", "warp");
        if (tunnel) {
            QuantumSynergies.combo(player, QuantumSynergies.COMBO_TUNNEL);
            s.lastBlink = -1000;                                  // one discount per blink
        }
        if (overdraw) QuantumCore.overdraw(player, s, profile, cost - s.coherence, now);
        else QuantumCore.spend(player, s, cost);
        int cooldown = profile.totality.running(now) ? Totality.cooldown(spec.cooldownTicks()) : spec.cooldownTicks();
        if (kind == Kind.BLINK) {
            int max = Math.max(1, blinkMaxCharges(player));
            if (s.blinkCharges < 0 || s.blinkCharges > max) s.blinkCharges = max;
            s.blinkCharges = Math.max(0, s.blinkCharges - 1);
            if (s.blinkRecharge <= 0) s.blinkRecharge = Math.max(1, cooldown);
            keys.cooldown.put(unit.key(), s.blinkCharges > 0 ? BLINK_GAP : s.blinkRecharge);
        } else if (!spec.sustained() && cooldown > 0) {
            keys.cooldown.put(unit.key(), cooldown);
        }
        keys.dirty();
        return true;
    }

    private static boolean no(ServerPlayer player, int reason, boolean quiet) {
        if (!quiet) deny(player, reason);
        return false;
    }

    static void deny(ServerPlayer player, int reason) {
        SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_DENIED, reason, 0, 0));
    }

    /** True when an action of {@code player} acts on {@code e}: hostile creatures and creatures that hunt the wearer; players only with PvP. */
    public static boolean affects(LivingEntity e, ServerPlayer player, boolean pvpSwitch) {
        if (e == player || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand) return false;
        if (e instanceof Player other) return pvpSwitch && player.server.isPvpAllowed() && !other.isCreative() && !player.isAlliedTo(other);
        if (player.isAlliedTo(e)) return false;
        if (e instanceof OwnableEntity own && player.getUUID().equals(own.getOwnerUUID())) return false;
        if (e instanceof WingmanEntity w && player.getUUID().equals(w.owner())) return false;
        return e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == player;
    }

    /** True when a projectile is the wearer's own or an ally's (the field and the dilation leave it alone). */
    public static boolean friendly(Projectile projectile, ServerPlayer player, boolean pvpSwitch) {
        Entity owner = projectile.getOwner();
        if (owner == null) return false;
        if (owner == player) return true;
        if (owner instanceof Player other) return !(pvpSwitch && player.server.isPvpAllowed()) || player.isAlliedTo(other);
        if (owner instanceof WingmanEntity w && player.getUUID().equals(w.owner())) return true;
        if (owner instanceof OwnableEntity own && player.getUUID().equals(own.getOwnerUUID())) return true;
        return player.isAlliedTo(owner);
    }

    // ------------------------------------------------------------------ quantum blink

    /**
     * Jumps to the point in view, at most {@code range} blocks away. Never through a wall: the eye
     * line, a line at the feet and one at the waist from the start to the landing must be clear; the
     * body must fit at the landing (a step up of up to 1.8 blocks is tried); no lava or fire there;
     * the chunk must be loaded and inside the world border. A failed search sends DENY_BLOCKED.
     */
    /** True when {@code player} is flying in Phase Breach or Metric Slipstream, arming the Momentum Tunneling blink combo. */
    public static boolean momentumTunnelingReady(ServerPlayer player) {
        return player.getAbilities().flying && !player.isPassenger()
            && ManeuverMode.canUse(player)
            && ManeuverMode.inPhaseWake(player);
    }

    static boolean blink(ServerPlayer player, QuantumCoreState s, int tier) {
        if (player.isPassenger() || player.isSleeping() || player.isFallFlying()) { deny(player, DENY_BLOCKED); return false; }
        boolean momentum = momentumTunnelingReady(player);
        double range = Figure.BLINK_RANGE.at(tier) * (momentum ? 1.35 : 1.0);
        Vec3 spot = blinkSpot(player.serverLevel(), player, range);
        if (spot == null) {
            deny(player, DENY_BLOCKED);
            return false;
        }
        teleport(player, s, player.position(), spot, tier, momentum);
        return true;
    }

    /**
     * Where a blink of {@code range} blocks along the view of {@code player} lands, or null. 0.1.11.334: shared with the
     * client, which draws the landing point with the same rules ({@code QuantumActionFx} landing preview).
     */
    @org.jetbrains.annotations.Nullable
    public static Vec3 blinkSpot(Level level, Player player, double range) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1.0F);
        var hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean onTop = hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP;
        double reach = hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(eye) - 0.35;
        Vec3 start = player.position();
        double eyeHeight = player.getEyeHeight();
        double[] lifts = {0, 0.6, 1.2, 1.8, -0.6, -1.2};
        for (double d = reach; d >= 1.0; d -= 0.5) {
            Vec3 feet;
            if (onTop && d == reach) feet = hit.getLocation().add(0, 0.01, 0);
            else {
                Vec3 at = eye.add(look.scale(d));
                feet = new Vec3(at.x, at.y - eyeHeight, at.z);
            }
            for (double lift : lifts) {
                Vec3 spot = feet.add(0, lift, 0);
                if (spot.distanceTo(start) < 1.0) continue;
                if (fits(level, player, spot) && clearPath(level, player, start, spot)) return spot;
            }
        }
        return null;
    }

    private static boolean fits(Level level, Player player, Vec3 spot) {
        if (!level.getWorldBorder().isWithinBounds(spot.x, spot.z) || spot.y < level.getMinBuildHeight() + 1 || spot.y > level.getMaxBuildHeight()) return false;
        if (!level.hasChunkAt(BlockPos.containing(spot))) return false;
        AABB box = player.getBoundingBox().move(spot.subtract(player.position()));
        if (!level.noCollision(player, box)) return false;
        // no landing in lava or fire
        return level.getBlockStates(box.inflate(0.05)).noneMatch(st -> st.getFluidState().is(FluidTags.LAVA) || st.is(BlockTags.FIRE));
    }

    /** The feet, the waist and the eyes travel from the start to the spot without a block in the way. */
    private static boolean clearPath(Level level, Player player, Vec3 from, Vec3 to) {
        double[] heights = {0.2, player.getBbHeight() * 0.5, player.getEyeHeight()};
        for (double h : heights) {
            Vec3 a = from.add(0, h, 0), b = to.add(0, h, 0);
            if (level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) return false;
        }
        return true;
    }

    private static void teleport(ServerPlayer player, QuantumCoreState s, Vec3 from, Vec3 to, int tier, boolean momentum) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getViewVector(1.0F);
        double tunnelSpeed = momentum
            ? Math.max(ManeuverMode.measuredSpeed(player),
                       ManeuverRules.PHASE_BREACH_SPEED)
            : 0.0;
        Vec3 tunnelVel = momentum ? look.scale(tunnelSpeed) : Vec3.ZERO;
        player.teleportTo(level, to.x, to.y, to.z, player.getYRot(), player.getXRot());
        player.resetFallDistance();
        float[] pts;
        if (momentum) {
            player.setDeltaMovement(tunnelVel);
            player.hurtMarked = true;
            pts = new float[]{(float) tunnelVel.x, (float) tunnelVel.y, (float) tunnelVel.z};
            Vec3 originCentre = from.add(0, player.getBbHeight() * 0.5, 0);
            var cue = new SuitPackets.PhaseTransitCue(player.getId(),
                (float) originCentre.x, (float) originCentre.y, (float) originCentre.z,
                (float) look.x, (float) look.y, (float) look.z,
                ManeuverRules.CUE_PHASE_BREACH);
            double rangeSq = ManeuverRules.TRANSIT_SYNC_RANGE
                           * ManeuverRules.TRANSIT_SYNC_RANGE;
            for (ServerPlayer viewer : level.players()) {
                if (viewer.distanceToSqr(originCentre) <= rangeSq) SuitPackets.send(viewer, cue);
            }
            QuantumSynergies.combo(player, QuantumSynergies.COMBO_MOMENTUM_TUNNEL);
        } else {
            pts = new float[0];
        }
        s.blinkSafeTicks = 10;
        s.lastBlink = level.getGameTime();                      // 0.1.10.1 Quantum Tunnel combo window
        QuantumSynergies.decoy(player, s, from);                // 0.1.10.1 Afterimage Decoy synergy
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), QuantumPackets.FX_BLINK, (float) from.x, (float) from.y, (float) from.z,
            (float) to.x, (float) to.y, (float) to.z, new int[]{tier}, pts), 128);
        level.playSound(null, from.x, from.y, from.z, mio_icif_sounds.QUANTUM_BLINK.get(), SoundSource.PLAYERS, 0.9F, 1.15F);
        level.playSound(null, to.x, to.y, to.z, mio_icif_sounds.QUANTUM_BLINK.get(), SoundSource.PLAYERS, 1.0F, 0.95F);
    }

    // ------------------------------------------------------------------ phase shift

    /** Out of phase: creature and projectile damage passes through, no attacks and no mining (QuantumEvents). */
    static boolean phase(ServerPlayer player, QuantumCoreState s, int tier) {
        s.phaseTier = tier;
        s.phaseTicks = s.phaseMax = Figure.PHASE_TIME.ticks(tier);
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, QuantumPackets.FX_PHASE_ON, s.phaseMax, tier, 0), 128);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.PHASE_ON.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
        return true;
    }

    /**
     * The phase shift ends; Mk.II releases a shock wave (damage and push) on the creatures around.
     * 0.1.10.1 Phase Counter synergy: the damage that passed through adds to the wave (a Mk.I
     * modulator then gets a wave too).
     */
    static void endPhase(ServerPlayer player, QuantumCoreState s) {
        int tier = s.phaseTier;
        s.phaseTicks = 0;
        float counter = s.phaseAbsorbed;
        s.phaseAbsorbed = 0;
        IntArrayList hit = new IntArrayList();
        float radius = 0;
        if (tier >= 2 || counter > 0) {
            radius = QuantumConfig.phaseShockRadius();
            Vec3 c = player.position().add(0, player.getBbHeight() * 0.5, 0);
            float damage = (tier >= 2 ? (float) QuantumConfig.phaseShockDamage() : 0) + counter;
            boolean players = counter > 0 ? QuantumConfig.synergyVsPlayers() && QuantumConfig.phaseShockVsPlayers() : QuantumConfig.phaseShockVsPlayers();
            double r2 = (double) radius * radius;
            for (LivingEntity e : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                    e -> e.distanceToSqr(c) <= r2)) {
                if (!affects(e, player, players)) continue;
                if (damage > 0) e.hurt(player.damageSources().playerAttack(player), damage);
                Vec3 away = e.position().subtract(player.position());
                e.knockback(1.1, -away.x, -away.z);
                e.hurtMarked = true;
                if (hit.size() < NanoPackets.Fx.MAX_TARGETS) hit.add(e.getId());
            }
        }
        // c = the stored counter damage (the client draws a heavier wave for it)
        NanoPackets.broadcast(player, new NanoPackets.Fx(player.getId(), QuantumPackets.FX_PHASE_OFF, (float) player.getX(), (float) player.getY(),
            (float) player.getZ(), tier, radius, counter, hit.toIntArray(), new float[0]), 128);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.PHASE_OFF.get(), SoundSource.PLAYERS,
            radius > 0 ? 1.1F : 0.8F, radius > 0 ? 0.85F : 1.0F);
        if (counter > 0) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.RESONANCE_BURST.get(),
            SoundSource.PLAYERS, 0.8F, 1.25F);
    }

    // ------------------------------------------------------------------ addon actions

    private static boolean fireAddon(ServerPlayer player, QuantumCoreState s, UnitRef unit, ItemStack piece, Vec3 input, SuitActionSpec spec) {
        var entry = SuitQuantumActions.get(unit.key());
        if (entry == null) return false;
        boolean fired;
        try {
            fired = entry.behavior().fire(player, piece, input);
        } catch (RuntimeException e) {
            Singularity_Iteration.LOGGER.error("Addon quantum action {} failed", unit.key(), e);
            return false;
        }
        if (fired && spec.sustained()) s.addonKey = unit.key();
        return fired;
    }

    /** Server, each tick of a running toggle addon action: drain, the unit check, the behaviour. */
    static void tickAddon(ServerPlayer player, QuantumCoreState s) {
        var entry = SuitQuantumActions.get(s.addonKey);
        UnitRef unit = UnitRef.byKey(s.addonKey);
        if (entry == null || unit == null || !SuitModules.isActive(player, unit)) { endAddon(player, s, false); return; }
        ItemStack piece = SuitModules.wornPieceWith(player, unit);
        if (piece.isEmpty() || !SuitModules.isQuantumPiece(piece)) { endAddon(player, s, false); return; }
        if (!QuantumCore.drain(player, s, entry.spec().sustainPerSecond() / 20F)) return;     // decoherence ended it
        boolean keep;
        try {
            keep = entry.behavior().sustain(player, piece);
        } catch (RuntimeException e) {
            Singularity_Iteration.LOGGER.error("Addon quantum action {} failed; it stops", s.addonKey, e);
            keep = false;
        }
        if (!keep) endAddon(player, s, false);
    }

    /** Ends the running toggle addon action and starts its cooldown. */
    static void endAddon(ServerPlayer player, QuantumCoreState s, boolean byKey) {
        String key = s.addonKey;
        if (key.isEmpty()) return;
        s.addonKey = "";
        var entry = SuitQuantumActions.get(key);
        UnitRef unit = UnitRef.byKey(key);
        if (entry != null) {
            try {
                entry.behavior().end(player, unit == null ? ItemStack.EMPTY : SuitModules.wornPieceWith(player, unit));
            } catch (RuntimeException e) {
                Singularity_Iteration.LOGGER.error("Addon quantum action {} failed to end", key, e);
            }
            if (entry.spec().cooldownTicks() > 0) {
                NanoCoreState keys = NanoSuit.state(player);
                keys.cooldown.put(key, SuitProfile.of(player).cooldown(entry.spec().cooldownTicks(), player.level().getGameTime()));
                keys.dirty();
            }
        }
    }
}
