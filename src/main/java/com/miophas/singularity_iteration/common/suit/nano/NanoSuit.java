// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.suit.nano;

import net.minecraft.util.Mth;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.core.api.suit.SuitBurstSpec;
import com.miophas.singularity_iteration.core.api.suit.SuitClass;
import com.miophas.singularity_iteration.core.api.suit.SuitModuleRegistry;
import com.miophas.singularity_iteration.core.api.suit.SuitNanoCore;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatureState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Nano core rules (0.1.8.5, phase 2 in 0.1.8.6): the reserve and heat of each wearer, the passive
 * nano units, the burst keys and the state sync to the wearer.
 *
 * <p>Reserve: 0..100, regained at {@link NanoConfig#reserveRegen()} points per second while a
 * nano piece with units is worn, each point paid with {@link NanoConfig#euPerReserve()} EU from
 * the suit energy pool. Heat: each burst adds heat; the suit sheds {@link NanoConfig#heatDissipation()}
 * per second (more with the thermoregulating membrane and Mk.II fins). At the cap (100, more with
 * heat-sink fins) it overheats: bursts lock, and without fins the wearer slows down, until the heat
 * falls below the resume level.
 *
 * <p>Tiers (0.1.8.6): {@link #level} is 0 for an inactive unit, 1 for Mk.I and 2 for Mk.II. Each
 * Mk.II value is documented next to its Mk.I value.
 */
public final class NanoSuit {
    private NanoSuit() {}

    public static final float HEAT_CAP = 100;
    /** Order in which unassigned burst keys pick the worn burst units. */
    private static final SuitModuleType[] BURST_PRIORITY = {SuitModuleType.MYOFIBER, SuitModuleType.OPTICAL_CAMO, SuitModuleType.KINETIC_MESH,
        SuitModuleType.EMP_EMITTER, SuitModuleType.RECON_CLOUD};
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    static final ResourceLocation SPRINT_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_myofiber_sprint");
    static final ResourceLocation STEP_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_myofiber_step");
    static final ResourceLocation HF_SPEED_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_hf_sync");
    static final ResourceLocation WATER_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_hydrophobic_water");
    static final ResourceLocation SWIM_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_hydrophobic_swim");
    static final ResourceLocation GRIP_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_gecko_grip");
    static final ResourceLocation OVERHEAT_ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "nano_overheat_slow");

    private static final DustParticleOptions SETAE_DUST = new DustParticleOptions(new Vector3f(0.6F, 0.88F, 0.36F), 0.5F);

    private static boolean bootstrapped;
    /** Client side of the public view: the last synced state of the local player (set by the client set-up). */
    public static volatile java.util.function.Function<Player, NanoCoreState> CLIENT_VIEW;

    public static synchronized void bootstrap() {
        if (bootstrapped) return;
        bootstrapped = true;
        SuitNanoCore.setView(new SuitNanoCore.View() {
            @Override public float reserve(Player player) { NanoCoreState s = existing(player); return s == null ? 0 : s.reserve; }
            @Override public float heat(Player player) { NanoCoreState s = existing(player); return s == null ? 0 : s.heat; }
            @Override public float heatCap(Player player) { return NanoSuit.heatCap(player); }
            @Override public boolean overheated(Player player) { NanoCoreState s = existing(player); return s != null && s.overheated; }
            @Override public boolean trySpendReserve(ServerPlayer player, float amount) {
                if (!Float.isFinite(amount) || amount < 0 || !wearsNano(player)) return false;
                NanoCoreState s = state(player);
                if (s.reserve < amount) return false;
                if (amount > 0) s.reserve = Math.max(0, s.reserve - amount);
                return true;
            }
            @Override public void addHeat(ServerPlayer player, float amount) {
                if (!Float.isFinite(amount) || amount <= 0 || !wearsNano(player)) return;
                NanoSuit.addHeat(player, state(player), amount);
            }
            @Nullable
            private NanoCoreState existing(Player player) {
                if (player.level().isClientSide) return CLIENT_VIEW == null ? null : CLIENT_VIEW.apply(player);
                return player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
            }
        });
    }

    // ------------------------------------------------------------------ queries

    /** The nano core of a player (created on first use; server side). */
    public static NanoCoreState state(Player player) {
        return player.getData(SuitRegistry.NANO_CORE);
    }

    /** True when the nano core is online: a worn nano piece carries at least one unit. */
    public static boolean wearsNano(Player player) {
        return nanoPiece(player) != null;
    }

    /**
     * The worn nano piece that hosts the nano core (the chest first), or null. Only a piece with
     * installed units counts: a plain nano suit has no lattice in use, no core and no HUD.
     */
    @Nullable
    public static ItemStack nanoPiece(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (hostsCore(chest)) return chest;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = player.getItemBySlot(slot);
            if (hostsCore(s)) return s;
        }
        return null;
    }

    private static boolean hostsCore(ItemStack stack) {
        return SuitModules.isNanoPiece(stack) && !SuitModules.installed(stack).ids().isEmpty();
    }

    /** True when a worn suit piece of either class carries a unit (the shared passives run then). */
    private static boolean wearsUnits(Player player) {
        for (EquipmentSlot slot : ARMOR) {
            ItemStack s = player.getItemBySlot(slot);
            if (SuitModules.isSuitPiece(s) && !SuitModules.installed(s).ids().isEmpty()) return true;
        }
        return false;
    }

    /** A built-in nano unit works: switched on in the config, installed in a worn piece, switched on and powered. */
    public static boolean active(Player player, SuitModuleType type) {
        return NanoConfig.enabled(type) && SuitModules.isActive(player, type);
    }

    /** 0.1.8.6: 0 when the unit does not work, else its tier (1 = Mk.I, 2 = Mk.II). */
    public static int level(Player player, SuitModuleType type) {
        // 0.1.11.340: the server reads each unit once a tick (the checks walk the worn set and the energy pool)
        if (!player.level().isClientSide) {
            NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
            if (s != null) {
                long now = player.level().getGameTime();
                if (s.levelsTick != now) { java.util.Arrays.fill(s.levels, -1); s.levelsTick = now; }
                int v = s.levels[type.ordinal()];
                if (v < 0) s.levels[type.ordinal()] = v = readLevel(player, type);
                return v;
            }
        }
        return readLevel(player, type);
    }

    private static int readLevel(Player player, SuitModuleType type) {
        return active(player, type) ? Math.max(1, SuitModules.tier(player, type)) : 0;
    }

    /** 0.1.11.340: the next {@link #level} reads afresh (a unit was switched or a piece changed this tick). */
    public static void forgetLevels(Player player) {
        NanoCoreState s = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        if (s != null) s.levelsTick = Long.MIN_VALUE;
    }

    /** 0.1.11.331: the filter event code of a blocked effect (poison when unknown). */
    public static int filterCode(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        var e = effect.value();
        return e == MobEffects.WITHER.value() ? NanoPackets.FILTER_WITHER : e == MobEffects.HUNGER.value() ? NanoPackets.FILTER_HUNGER
            : e == MobEffects.CONFUSION.value() ? NanoPackets.FILTER_NAUSEA : NanoPackets.FILTER_POISON;
    }

    /** 0.1.11.331: ticks between two filter events of one wearer (radiation ticks come every second at most). */
    public static int filterGap(int code) { return code == NanoPackets.FILTER_RADIATION ? 20 : 10; }

    /**
     * 0.1.11.331 (module look): the toxin filter stopped {@code code}: the vent puff, the visor flash and the HUD note at the
     * players near, at most once per {@link #filterGap} ticks.
     */
    public static void filtered(ServerPlayer player, int code) {
        NanoCoreState s = state(player);
        long now = player.level().getGameTime();
        if (now - s.filterFxAt < filterGap(code)) return;
        s.filterFxAt = now;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_FILTER, code, 0, 0), 48);
    }

    /** 0.1.11.344: ticks between two thermoregulator events of one kind (heat: fire or lava; frost). */
    public static int thermoGap(int what) { return what == NanoPackets.THERMO_FROST ? 30 : 20; }

    /** 0.1.11.344: the thermoregulator cut fire / lava damage or cleared frost; a steam or frost-shell event, throttled. */
    public static void thermo(ServerPlayer player, int what, int tier) {
        NanoCoreState s = state(player);
        long now = player.level().getGameTime();
        boolean frost = what == NanoPackets.THERMO_FROST;
        if (now - (frost ? s.frostFxAt : s.thermoFxAt) < thermoGap(what)) return;
        if (frost) s.frostFxAt = now; else s.thermoFxAt = now;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_THERMO, what, tier, 0), 48);
    }

    /** 0.1.11.347: ticks between two spotted cues of one wearer. */
    public static final int SPOTTED_GAP = 20;

    /** 0.1.11.347: a hostile creature just noticed the thermal-camouflaged wearer; the wearer's own cue, throttled. */
    public static void spotted(ServerPlayer player, net.minecraft.world.entity.Entity by) {
        NanoCoreState s = state(player);
        long now = player.level().getGameTime();
        if (now - s.spottedAt < SPOTTED_GAP) return;
        s.spottedAt = now;
        SuitPackets.send(player, NanoPackets.Fx.simple(by, NanoPackets.FX_THERMAL_SPOTTED, 0, 0, 0));
    }

    /**
     * 0.1.11.347: true for a hostile creature that would notice the wearer at its normal range but not with the thermal
     * camouflage (distance between the camouflaged and the normal range) and has not picked the wearer.
     */
    public static boolean unaware(net.minecraft.world.entity.Mob mob, Player player, double visibility) {
        double follow = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        double d = mob.distanceTo(player);
        return mob.getTarget() != player && d <= follow && d > follow * visibility;
    }

    /** 0.1.11.347: every 10 ticks, the hostiles near a thermal-camouflaged wearer (see {@link NanoPackets#FX_THERMAL_SCAN}). */
    private static void thermalScan(ServerPlayer player, NanoCoreState s, int tier) {
        if (tier <= 0) {
            if (s.thermalNear) { s.thermalNear = false; SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_THERMAL_SCAN, 0, 0, 0)); }
            return;
        }
        if (player.tickCount % 10 != 0) return;
        double vis = NanoEvents.thermalVisibility(tier, player.isShiftKeyDown());
        float longest = 0;
        it.unimi.dsi.fastutil.ints.IntArrayList ids = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (net.minecraft.world.entity.Mob mob : player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                player.getBoundingBox().inflate(48), m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive())) {
            double follow = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
            if (mob.distanceTo(player) > follow + 8) continue;
            longest = Math.max(longest, (float) follow);
            if (ids.size() < 16 && unaware(mob, player, vis)) ids.add(mob.getId());
        }
        boolean near = longest > 0;
        if (!near && !s.thermalNear) return;
        s.thermalNear = near;
        SuitPackets.send(player, new NanoPackets.Fx(player.getId(), NanoPackets.FX_THERMAL_SCAN, 0, 0, 0, longest, tier, 0,
            ids.toIntArray(), new float[0]));
    }

    /** 0.1.11.330: quiet ticks before the self-repair starts, ticks between its steps, health per step, by tier. */
    public static int repairQuiet(int tier) { return tier >= 2 ? 80 : 100; }
    public static int repairPeriod(int tier) { return 40; }                       // 0.1.11.341 (Q8): Mk.I every 2 s too (was 3 s)
    public static float repairAmount(int tier) { return tier >= 2 ? 1.0F : 0.5F; }

    /** The self-repair coat, once a tick (see {@link NanoPackets#FX_REPAIR}). */
    static void repairTick(ServerPlayer player, NanoCoreState s, long now) {
        int repair = level(player, SuitModuleType.SELF_REPAIR);
        ItemStack piece = repair > 0 ? SuitModules.wornPieceWith(player, SuitModuleType.SELF_REPAIR) : ItemStack.EMPTY;
        long cost = NanoConfig.repairEu();
        boolean wants = repair > 0 && player.isAlive() && player.getHealth() < player.getMaxHealth() && now - s.lastHit >= repairQuiet(repair)
            && (cost == 0 || SuitModules.canPay(player, piece, cost));
        if (!wants) {
            if (s.repairing) {
                s.repairing = false;
                repairFx(player, NanoPackets.REPAIR_STOP, repair);
            }
            return;
        }
        boolean start = !s.repairing;
        if (start) {
            s.repairing = true;
            s.repairSince = now;
        }
        if ((now - s.repairSince) % repairPeriod(repair) != 0) return;
        if (cost > 0) SuitModules.extract(player, piece, cost);
        player.heal(repairAmount(repair));
        boolean full = player.getHealth() >= player.getMaxHealth();
        if (full) s.repairing = false;
        repairFx(player, full ? NanoPackets.REPAIR_FULL : start ? NanoPackets.REPAIR_START : NanoPackets.REPAIR_STEP, repair);
    }

    private static void repairFx(ServerPlayer player, int phase, int tier) {
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_REPAIR, phase, tier, player.getHealth()), 48);
    }

    /** Heat cap: 100, +50 per heat-sink fin unit (Mk.II +75); chest and legs fins add up. */
    public static float heatCap(Player player) {
        float cap = HEAT_CAP;
        if (!NanoConfig.enabled(SuitModuleType.HEAT_SINK_FINS)) return cap;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS}) cap += finCap(finTier(player.getItemBySlot(slot)));
        return cap;
    }

    /** 0.1.11.345: the heat cap one piece of fins adds at a tier. */
    public static float finCap(int tier) { return tier >= 2 ? 75 : tier == 1 ? 50 : 0; }

    /** 0.1.11.345: the heat-sink fin tier of one worn piece (0 none or off), for the cap, the fin model and the HUD segments. */
    /** 0.1.11.349: blocks the gecko setae visibly grip on (slippery ice, soul sand, honey). */
    public static boolean geckoGrips(net.minecraft.world.level.block.state.BlockState s, float friction) {
        return friction > 0.7F || s.is(net.minecraft.world.level.block.Blocks.SOUL_SAND) || s.is(net.minecraft.world.level.block.Blocks.HONEY_BLOCK);
    }

    public static int finTier(ItemStack piece) {
        if (!NanoConfig.enabled(SuitModuleType.HEAT_SINK_FINS) || !SuitModules.isSuitPiece(piece)) return 0;
        int tier = SuitModules.tier(piece, SuitModuleType.HEAT_SINK_FINS.id());
        return tier > 0 && ArmorFeatureState.isEnabled(piece, SuitModuleType.HEAT_SINK_FINS.featureKey()) ? tier : 0;
    }

    /** 0.1.11.345: the fin state others see: heat in tenths of the cap (0..10), 11 = overheated. */
    public static int finStep(float heat, float cap, boolean overheated) {
        return overheated ? 11 : Mth.clamp(Math.round(heat / Math.max(1F, cap) * 10F), 0, 10);
    }

    /** 0.1.11.345: tell the players near a fin wearer how hot the fins are, when the step changes (at most every 5 ticks, overheat at once). */
    private static void finState(ServerPlayer player, NanoCoreState s, float cap) {
        boolean fins = active(player, SuitModuleType.HEAT_SINK_FINS);
        int step = fins ? finStep(s.heat, cap, s.overheated) : -1;
        if (step == s.finStep) return;
        long now = player.level().getGameTime();
        boolean urgent = step == 11 || s.finStep == 11 || step < 0 || s.finStep < 0;
        if (!urgent && now - s.finAt < 5) return;
        s.finStep = step;
        s.finAt = now;
        NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_FINS, step, SuitModules.tier(player, SuitModuleType.HEAT_SINK_FINS), 0), 64);
    }

    /** Bursts unlock again below this heat after an overheat (the config share of the cap). */
    public static float resumeHeat(Player player) {
        return heatCap(player) * NanoConfig.overheatResume() / 100F;
    }

    /**
     * HF sync level 0..3 (0.1.8.6): an active nanosaber in the main hand plus the sync sources —
     * nano myofiber (Mk.I 1, Mk.II 2) and the kinetic armor mesh weave (Mk.I 1, Mk.II 2), capped at 3.
     */
    public static int hfLevel(Player player) {
        ItemStack hand = player.getMainHandItem();
        if (!(hand.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber)
                || !com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.isActive(hand)) return 0;
        return Math.min(3, level(player, SuitModuleType.MYOFIBER) + level(player, SuitModuleType.KINETIC_MESH));
    }

    /** HF sync: level 1 or more. */
    public static boolean hfSync(Player player) {
        return hfLevel(player) > 0;
    }

    /** Attack speed bonus of an HF level: L1 the config value (12 %), L2 x1.25, L3 x1.5. */
    public static double hfAttackSpeed(int level) {
        return level <= 0 ? 0 : NanoConfig.hfAttackSpeed() * (level == 1 ? 1.0 : level == 2 ? 1.25 : 1.5);
    }

    /** Armour penetration of an HF level: L1 the config value (15 %), L2 x1.5, L3 x2 (at most 90 %). */
    public static double hfArmorPen(int level) {
        return level <= 0 ? 0 : Math.min(0.9, NanoConfig.hfArmorPen() * (level == 1 ? 1.0 : level == 2 ? 1.5 : 2.0));
    }

    public static boolean lockJammed(Player player) {
        return player.getExistingData(SuitRegistry.NANO_CORE).map(s -> s.lockJamUntil > player.level().getGameTime()).orElse(false);
    }

    /** 0.1.8.6: the jammer of {@code target} keeps guided weapons of {@code shooter} from locking it. */
    public static boolean jammerBlocksLock(Player target) {
        return level(target, SuitModuleType.JAMMER) > 0 && NanoConfig.jammerVsPlayers();
    }

    /** Jammer range: hostile creatures beyond it lose track (Mk.II: two thirds). */
    public static double jammerRange(int tier) {
        return tier >= 2 ? NanoConfig.jammerRange() * 2.0 / 3.0 : NanoConfig.jammerRange();
    }

    /** 0.1.11.341 (nano audit Q5): ticks after a hit by the wearer in which a creature may still turn on it through the jammer. */
    public static final int JAM_REVENGE_TICKS = 100;

    /** 0.1.11.341 (Q5): the jammer does not hide the wearer from a boss, nor from a creature the wearer hit in the last 5 s. */
    public static boolean jammerIgnores(net.minecraft.world.entity.LivingEntity mob, Player player) {
        if (mob.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return true;
        return mob.getLastHurtByMob() == player && mob.tickCount - mob.getLastHurtByMobTimestamp() < JAM_REVENGE_TICKS;
    }

    public static boolean guidanceJammed(Player player) {
        return player.getExistingData(SuitRegistry.NANO_CORE).map(s -> s.guidanceJamUntil > player.level().getGameTime()).orElse(false);
    }

    public static boolean camoActive(Player player) {
        return player.getExistingData(SuitRegistry.NANO_CORE).map(NanoCoreState::camoActive).orElse(false);
    }

    public static boolean meshActive(Player player) {
        return player.getExistingData(SuitRegistry.NANO_CORE).map(s -> s.meshTicks > 0).orElse(false);
    }

    /** Longest camouflage run of this wearer in ticks (Mk.II x1.5). */
    public static int camoMaxTicks(Player player) {
        int base = NanoConfig.camoMaxTicks();
        return SuitModules.tier(player, SuitModuleType.OPTICAL_CAMO) >= 2 ? base * 3 / 2 : base;
    }

    /** 0.1.11.350: tells the wearer how much fall protection the shock gel saved (the HUD shows the saved part of the cost). */
    public static void gelSaved(net.minecraft.world.entity.LivingEntity entity, long full, long paid) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer player && paid < full) {
            SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_GEL_SAVED, paid, full, 0));
        }
    }

    /** Fall protection cost factor of the nano boots: shock gel Mk.I 0.3, Mk.II 0.15, else 1. */
    public static float fallCostFactor(net.minecraft.world.entity.LivingEntity entity) {
        if (!(entity instanceof Player player)) return 1F;
        int gel = level(player, SuitModuleType.SHOCK_GEL);
        return gel == 0 ? 1F : gel >= 2 ? 0.15F : 0.3F;
    }

    // ------------------------------------------------------------------ burst keys

    /** True when the two units may not share the burst keys (kinetic armor mesh and optical camouflage). */
    public static boolean conflicts(UnitRef a, UnitRef b) {
        if (a == null || b == null || a.builtin() == null || b.builtin() == null) return false;
        SuitModuleType x = a.builtin(), y = b.builtin();
        return x == SuitModuleType.KINETIC_MESH && y == SuitModuleType.OPTICAL_CAMO || x == SuitModuleType.OPTICAL_CAMO && y == SuitModuleType.KINETIC_MESH;
    }

    /**
     * Units the burst keys can fire: burst units on worn nano pieces, in key priority order
     * (built-in dash, camouflage, mesh, EMP, recon, then addon units), and since 0.1.10.0 the
     * quantum action units on worn quantum pieces (one key system for both suit classes).
     */
    public static List<UnitRef> availableBursts(Player player) {
        List<UnitRef> out = nanoBursts(player);
        out.addAll(com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.available(player));
        return out;
    }

    /** Burst units on worn nano pieces or Living-Nano-lined quantum pieces. */
    private static List<UnitRef> nanoBursts(Player player) {
        List<UnitRef> out = new ArrayList<>(6);
        for (SuitModuleType type : BURST_PRIORITY) {
            ItemStack piece = SuitModules.wornPieceWith(player, type);
            if (!piece.isEmpty() && (SuitModules.isNanoPiece(piece) || SuitModules.hasLivingLining(piece))) out.add(UnitRef.of(type));
        }
        if (!SuitModuleRegistry.isEmpty()) {
            for (var entry : SuitModuleRegistry.all()) {
                if (entry.burst() == null || !entry.traits().allows(SuitClass.NANO)) continue;
                UnitRef unit = UnitRef.of(entry.spec());
                ItemStack piece = SuitModules.wornPieceWith(player, unit);
                if (!piece.isEmpty() && (SuitModules.isNanoPiece(piece) || SuitModules.hasLivingLining(piece))) out.add(unit);
            }
        }
        return out;
    }

    /** The unit that burst key {@code slot} fires now, or null. The secondary never takes a unit that conflicts with the primary. */
    @Nullable
    public static UnitRef effectiveBurst(Player player, String primaryChoice, String secondaryChoice, int slot) {
        List<UnitRef> list = availableBursts(player);
        UnitRef primary = resolve(list, primaryChoice, null);
        if (slot == 0) return primary;
        return resolve(list, secondaryChoice, primary);
    }

    /**
     * 0.1.11.230 (key consolidation, decision two A): the choice of a burst key that fires the frame core's arc discharge
     * (it had the R key of its own). The client sends the core burst for it; on the server the key holds no unit.
     */
    public static final String CORE_BURST = "core_burst";
    /** 0.1.11.311 (P8): the choice of a burst key that releases the squad finisher (no unit on the server either). */
    public static final String SQUAD_FINISHER = "squad_finisher";

    @Nullable
    private static UnitRef resolve(List<UnitRef> list, String choice, @Nullable UnitRef taken) {
        if ("-".equals(choice) || CORE_BURST.equals(choice) || SQUAD_FINISHER.equals(choice)) return null;
        if (choice != null && !choice.isEmpty()) {
            for (UnitRef u : list) if (u.key().equals(choice) && free(u, taken)) return u;
        }
        for (UnitRef u : list) if (free(u, taken)) return u;
        return null;
    }

    private static boolean free(UnitRef u, @Nullable UnitRef taken) {
        return taken == null || !taken.key().equals(u.key()) && !conflicts(u, taken);
    }

    /** Server: panel assignment of a burst key. A unit on the other key moves over; a conflicting unit there is cleared. */
    static void assign(ServerPlayer player, int slot, String key) {
        if (key.length() > 128) return;
        NanoCoreState s = state(player);
        UnitRef unit = UnitRef.byKey(key);
        if (slot == 0) {
            s.primary = key;
            if (!key.isEmpty() && (key.equals(s.secondary) || conflicts(unit, UnitRef.byKey(s.secondary)))) s.secondary = "";
        } else {
            s.secondary = key;
            if (!key.isEmpty() && (key.equals(s.primary) || conflicts(unit, UnitRef.byKey(s.primary)))) s.primary = "";
        }
        s.sentHash = 0;
    }

    /** Effective burst costs of a unit. */
    @Nullable
    public static SuitBurstSpec burstSpec(UnitRef unit) {
        return unit.builtin() != null ? NanoConfig.burst(unit.builtin()) : unit.burst();
    }

    /** 0.1.10.0: full cooldown of the key unit (a nano burst or a quantum action), for the HUD sweep. */
    private static int cooldownMax(@Nullable UnitRef unit) {
        if (unit == null) return 0;
        if (com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.isAction(unit)) {
            var spec = com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.spec(unit);
            return spec == null ? 0 : Math.max(1, spec.cooldownTicks());
        }
        SuitBurstSpec spec = burstSpec(unit);
        return spec == null ? 0 : Math.max(1, spec.cooldownTicks());
    }

    // ------------------------------------------------------------------ server tick

    /** Called from {@code SuitServer.onPlayerTick} for every server player. */
    public static void tick(ServerPlayer player) {
        ItemStack core = nanoPiece(player);
        NanoCoreState existing = player.getExistingDataOrNull(SuitRegistry.NANO_CORE);
        boolean units = core != null || wearsUnits(player);
        if (!units && existing == null) return;
        NanoCoreState s = existing != null ? existing : state(player);
        // nothing left to do without units once the core is cold, idle and the client knows it is offline
        if (!units && !s.modifiersOn && !s.camoActive() && s.meshTicks <= 0 && s.heat <= 0 && s.cooldown.isEmpty()
            && s.dashTicks <= 0 && s.sentOffline) return;
        // cooldowns and timers
        if (!s.cooldown.isEmpty()) {
            s.cooldown.replaceAll((k, v) -> v - 1);
            s.cooldown.values().removeIf(v -> v <= 0);
        }
        if (s.dashTicks > 0) {
            // 0.1.11.341 (N-16): the dash keeps the fall it adds from counting, but a fall from before the dash still counts
            if (--s.dashTicks == 0) { player.fallDistance += s.dashFall; s.dashFall = 0; }
            else player.fallDistance = 0;
        }
        if (s.reconTicks > 0) s.reconTicks--;
        if (s.meshTicks > 0 && --s.meshTicks == 0) NanoBursts.endMesh(player, s);
        // 0.1.11.340: the mesh ends with its unit (piece off, unit switched off)
        if (s.meshTicks > 0 && !active(player, SuitModuleType.KINETIC_MESH)) NanoBursts.endMesh(player, s);
        // 0.1.11.340: heat above a lower cap (fins taken off) drops to the cap
        float cap = heatCap(player);
        if (s.heat > cap) s.heat = cap;
        // heat: thermoregulator x2 (Mk.II x2.5), Mk.II fins +25 %
        int thermo = level(player, SuitModuleType.THERMOREGULATOR);
        float shed = (float) (NanoConfig.heatDissipation() / 20.0) * (thermo >= 2 ? 2.5F : thermo == 1 ? 2F : 1F);
        if (SuitModules.tier(player, SuitModuleType.HEAT_SINK_FINS) >= 2 && active(player, SuitModuleType.HEAT_SINK_FINS)) shed *= 1.25F;
        if (s.heat > 0) s.heat = Math.max(0, s.heat - shed);
        if (s.overheated && s.heat <= resumeHeat(player)) s.overheated = false;
        finState(player, s, cap);                                   // 0.1.11.345
        thermalScan(player, s, level(player, SuitModuleType.THERMAL_CAMO));   // 0.1.11.347
        // reserve: every 10 ticks, paid from the suit energy pool
        if (core != null && s.reserve < 100 && player.tickCount % 10 == 0) {
            // 0.1.11.342 (nano audit Q4): a solar skin in daylight refills the reserve 25 % faster
            double regen = NanoConfig.reserveRegen() / 2.0 * (s.inSun ? SOLAR_RESERVE_BONUS : 1.0);
            float points = (float) Math.min(100 - s.reserve, regen);
            long cost = (long) Math.ceil(points * NanoConfig.euPerReserve());
            if (points > 0 && (cost == 0 || SuitModules.canPay(player, core, cost))) {
                if (cost > 0) SuitModules.extract(player, core, cost);
                s.reserve = Math.min(100, s.reserve + points);
            }
        }
        if (s.camoActive()) NanoBursts.tickCamo(player, s);
        passives(player, s, thermo, units);
        generators(player, s);
        if (player.tickCount % 20 == 0) {
            s.generatedLastSecond = s.generatedThisSecond;
            s.generatedThisSecond = 0;
        }
        sync(player, s, core != null);
    }

    private static void passives(ServerPlayer player, NanoCoreState s, int thermo, boolean units) {
        int myofiber = level(player, SuitModuleType.MYOFIBER);
        int hf = hfLevel(player);
        int hydro = level(player, SuitModuleType.HYDROPHOBIC);
        int gecko = level(player, SuitModuleType.GECKO_SETAE);
        boolean fins = active(player, SuitModuleType.HEAT_SINK_FINS);
        // 0.1.11.3: the HF sync counts too; a suit whose only passive was an HF blade never got the attack speed bonus
        // 0.1.11.340: the overheat slow needs the suit on (it stayed after the suit came off)
        boolean slow = s.overheated && !fins && units;
        boolean anyMod = myofiber > 0 || hydro > 0 || gecko > 0 || slow || hf > 0;
        if (anyMod || s.modifiersOn) {
            modifier(player.getAttribute(Attributes.MOVEMENT_SPEED), SPRINT_ID,
                myofiber > 0 && player.isSprinting() ? NanoConfig.sprintBonus() * (myofiber >= 2 ? 22.0 / 15.0 : 1.0) : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            modifier(player.getAttribute(Attributes.STEP_HEIGHT), STEP_ID,
                myofiber > 0 && !player.isShiftKeyDown() ? 0.4 : 0, AttributeModifier.Operation.ADD_VALUE);
            modifier(player.getAttribute(Attributes.ATTACK_SPEED), HF_SPEED_ID, hfAttackSpeed(hf), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            modifier(player.getAttribute(Attributes.WATER_MOVEMENT_EFFICIENCY), WATER_ID, hydro > 0 ? 1.0 : 0, AttributeModifier.Operation.ADD_VALUE);
            modifier(player.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED), SWIM_ID,
                hydro > 0 ? NanoConfig.swimBonus() + (hydro >= 2 ? 0.2 : 0) : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            modifier(player.getAttribute(Attributes.MOVEMENT_EFFICIENCY), GRIP_ID, gecko > 0 ? 1.0 : 0, AttributeModifier.Operation.ADD_VALUE);
            modifier(player.getAttribute(Attributes.MOVEMENT_SPEED), OVERHEAT_ID, slow ? -0.2 : 0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            s.modifiersOn = anyMod || hf > 0;
        }
        if (hf > s.hfLevel) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_HF_SYNC.get(), SoundSource.PLAYERS,
                0.5F, 0.9F + 0.1F * hf);
        }
        s.hfLevel = hf;
        if (thermo > 0 && player.getTicksFrozen() > 0) {
            // 0.1.11.344: only frost that had built up a little shows (powder snow ticks it up by 1 each tick)
            if (player.getTicksFrozen() >= 2 || player.isInPowderSnow) thermo(player, NanoPackets.THERMO_FROST, thermo);
            player.setTicksFrozen(0);
        }
        int toxin = level(player, SuitModuleType.TOXIN_FILTER);
        if (toxin > 0) {
            // 0.1.11.331: each removal is a filter event too (FX_FILTER)
            if (player.hasEffect(MobEffects.POISON)) { player.removeEffect(MobEffects.POISON); filtered(player, NanoPackets.FILTER_POISON); }
            if (player.hasEffect(MobEffects.WITHER)) { player.removeEffect(MobEffects.WITHER); filtered(player, NanoPackets.FILTER_WITHER); }
            if (toxin >= 2) {                                   // Mk.II also filters hunger and nausea
                if (player.hasEffect(MobEffects.HUNGER)) { player.removeEffect(MobEffects.HUNGER); filtered(player, NanoPackets.FILTER_HUNGER); }
                if (player.hasEffect(MobEffects.CONFUSION)) { player.removeEffect(MobEffects.CONFUSION); filtered(player, NanoPackets.FILTER_NAUSEA); }
            }
        }
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        // gecko setae: a wall climb (the client drives the motion) never ends in a fall
        if (gecko > 0 && player.isShiftKeyDown() && (player.horizontalCollision
                || !level.noCollision(player, player.getBoundingBox().inflate(0.08, -0.1, 0.08)))) {
            player.fallDistance = 0;
            // 0.1.11.340: the dust only while climbing or clinging, not when crouching on the ground by a wall
            // 0.1.11.349: thinner, the wall prints (client) show the climb now
            if (!player.onGround() && player.tickCount % 8 == 0) {
                level.sendParticles(SETAE_DUST, player.getX(), player.getY() + 0.3, player.getZ(), 1, 0.25, 0.2, 0.25, 0.0);
            }
        }
        // self-repair coat: after 5 s without damage (Mk.II 4 s), 0.5 health every 3 s (Mk.II 1.0 every 2 s).
        // 0.1.11.330 (module look): the steps count from the moment the repair starts (the first heals at once), and the
        // start, each step, the full health and a stop go to the players near (FX_REPAIR) instead of a dust puff and a sound
        // every other step
        repairTick(player, s, now);
        // jammer: every 10 ticks hostile creatures beyond the range lose track of the wearer
        int jammer = level(player, SuitModuleType.JAMMER);
        if (jammer > 0 && player.tickCount % 10 == 0) {
            double range = jammerRange(jammer);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48),
                    m -> m.getTarget() == player && m instanceof Enemy && m.distanceToSqr(player) > range * range && !jammerIgnores(m, player))) {
                mob.setTarget(null);
                // 0.1.11.348: the lost track shows to everyone near (static over the creature, the broken line to the wearer)
                NanoPackets.broadcast(mob, NanoPackets.Fx.simple(mob, NanoPackets.FX_JAM_LOST, jammer, player.getId(), 0), 48);
            }
        }
        // 0.1.11.348: the wearer's client draws the jam ring at the server's range (the config is not synced)
        int range = jammer > 0 ? (int) Math.round(jammerRange(jammer) * 10) : 0;
        if (range != s.jamRangeSent || jammer > 0 && player.tickCount % 200 == 0) {
            s.jamRangeSent = range;
            SuitPackets.send(player, NanoPackets.Fx.simple(player, NanoPackets.FX_JAM_RANGE, range / 10F, jammer, 0));
        }
    }

    /** Kinetic generator and solar skin: they charge their own piece, then the other worn electric armour. */
    private static void generators(ServerPlayer player, NanoCoreState s) {
        int kinetic = level(player, SuitModuleType.KINETIC_GENERATOR);
        if (kinetic > 0) {
            double x = player.getX(), z = player.getZ();
            if (!Double.isNaN(s.lastX) && player.onGround() && !player.isPassenger() && !player.isSpectator()) {
                double d = Math.hypot(x - s.lastX, z - s.lastZ);
                if (d < 1.5) s.walked += d * KINETIC_EU_PER_BLOCK * (player.isSprinting() ? 2 : 1) * (kinetic >= 2 ? 2 : 1);
            }
            s.lastX = x;
            s.lastZ = z;
            if (s.walked >= 1) {
                long eu = (long) Math.floor(s.walked);
                s.walked -= eu;
                s.generatedThisSecond += (int) charge(player, SuitModules.wornPieceWith(player, SuitModuleType.KINETIC_GENERATOR), eu);
            }
        } else {
            s.lastX = Double.NaN;
        }
        int solar = level(player, SuitModuleType.SOLAR_SKIN);
        if (solar <= 0) s.inSun = false;
        if (solar > 0 && player.tickCount % 20 == 0) {
            ServerLevel level = player.serverLevel();
            s.inSun = inSun(level, player);
            if (s.inSun) {
                long eu = (long) NanoConfig.solarEuPerTick() * 20L * (solar >= 2 ? 2 : 1);
                s.generatedThisSecond += (int) charge(player, SuitModules.wornPieceWith(player, SuitModuleType.SOLAR_SKIN), eu);
            }
        }
    }

    /** 0.1.11.342 (Q4): EU a kinetic generator makes per block walked (sprinting twice, Mk.II twice again; was 1). */
    public static final int KINETIC_EU_PER_BLOCK = 8;
    /** 0.1.11.342 (Q4): reserve refill factor of a solar skin in daylight. */
    public static final double SOLAR_RESERVE_BONUS = 1.25;

    /** 0.1.11.342: open daylight at the eyes (the solar skin works). */
    public static boolean inSun(ServerLevel level, Player player) {
        var pos = net.minecraft.core.BlockPos.containing(player.getEyePosition());
        return level.isDay() && !level.isRainingAt(pos) && level.canSeeSky(pos);
    }

    private static long charge(Player player, ItemStack first, long eu) {
        long left = eu;
        if (first.getItem() instanceof AbstractElectricArmor armor) left -= armor.addEnergy(first, left);
        for (EquipmentSlot slot : ARMOR) {
            if (left <= 0) break;
            ItemStack piece = player.getItemBySlot(slot);
            if (piece != first && piece.getItem() instanceof AbstractElectricArmor armor) left -= armor.addEnergy(piece, left);
        }
        return eu - left;
    }

    private static void modifier(@Nullable AttributeInstance attribute, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        if (attribute == null) return;
        if (amount == 0) {
            if (attribute.hasModifier(id)) attribute.removeModifier(id);
            return;
        }
        AttributeModifier current = attribute.getModifier(id);
        if (current == null || current.amount() != amount) attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
    }

    /** Adds heat; at the cap the suit overheats (bursts lock, the camouflage drops). */
    static void addHeat(ServerPlayer player, NanoCoreState s, float heat) {
        float cap = heatCap(player);
        s.heat = Math.min(cap, s.heat + heat);
        if (!s.overheated && s.heat >= cap - 0.01F) {
            s.overheated = true;
            if (s.camoActive()) NanoBursts.endCamo(player, s, 1);
            NanoPackets.broadcast(player, NanoPackets.Fx.simple(player, NanoPackets.FX_OVERHEAT, 0, 0, 0), 48);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.NANO_OVERHEAT.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ sync

    static void sync(ServerPlayer player, NanoCoreState s, boolean online) {
        if (++s.syncTimer < 2) return;
        UnitRef p = effectiveBurst(player, s.primary, s.secondary, 0);
        UnitRef q = effectiveBurst(player, s.primary, s.secondary, 1);
        String pk = p == null ? "" : p.key(), qk = q == null ? "" : q.key();
        int pc = p == null ? 0 : s.cooldown(pk), qc = q == null ? 0 : s.cooldown(qk);
        // 0.1.10.0: the keys also serve the quantum actions; "quantum" tells the client that a quantum action is on offer
        boolean quantum = com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.isAction(p)
            || com.miophas.singularity_iteration.common.suit.quantum.QuantumActions.isAction(q);
        // 0.1.10.8: the values of Objects.hash(...) without the array and the boxing
        int hash = com.miophas.singularity_iteration.common.suit.SyncHash.START;
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.overheated);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.camoTicks > 0);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.meshTicks > 0);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.reconTicks > 0);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.primary);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.secondary);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, pk);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, qk);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, pc);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, qc);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, online);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.hfLevel);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, s.generatedLastSecond);
        hash = com.miophas.singularity_iteration.common.suit.SyncHash.add(hash, quantum);
        boolean changed = hash != s.sentHash || Math.abs(s.reserve - s.sentReserve) >= 0.5F || Math.abs(s.heat - s.sentHeat) >= 0.5F
            || (s.camoActive() || s.meshTicks > 0) && s.syncTimer >= 10;
        if (!changed && s.syncTimer < 20) return;
        s.syncTimer = 0;
        s.sentHash = hash;
        s.sentOffline = !online && !quantum;
        s.sentReserve = s.reserve;
        s.sentHeat = s.heat;
        SuitPackets.send(player, new NanoPackets.CoreSync(s.reserve, s.heat, heatCap(player), s.overheated, s.camoTicks, NanoBursts.camoEnd(player, s),
            s.primary, s.secondary, pk, qk, pc, cooldownMax(p), qc, cooldownMax(q),
            online, s.meshTicks, s.meshMax, s.reconTicks, s.reconMax, s.hfLevel, s.generatedLastSecond, resumeHeat(player), quantum,
            NanoConfig.disabledMask()));
    }
}
