// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Wingman (0.1.8.0): a stored Armory suit that flies as an empty-suit drone next to its owner.
 *
 * <h2>Specification</h2>
 * <ul>
 *   <li>The Wingman wears the real items of one Armory suit (four armor pieces, main hand, off
 *       hand). The items are moved, not copied. Thus the Wingman has the armor value, the
 *       weapon damage, the enchantments and the electric armor protection of the suit, as for a
 *       player who wears it. Most suit modules work only for players; the lining, the Resonance Field, the Deflector and the
 *       solar parts work for a Wingman too ({@link WingmanSuitSynergy}, 0.1.11.309 audit M3). The base values are the player base values (20 health, attack
 *       damage 1, attack speed 4).</li>
 *   <li>The items never disappear. Recall, owner logout, low power and a removal (for example {@code /kill}) put the
 *       items back into the Armory (an owner who changes dimension takes the following Wingmen along, {@code
 *       WingmanService.onDimensionChange}). If
 *       the Armory has no free position, the items go to the owner inventory, else they drop
 *       at the Wingman.</li>
 *   <li>A hit that would kill the Wingman sets it to 1 health. It then returns to the Armory
 *       and is invulnerable on the way. Only void damage and {@code /kill} remove it at once.</li>
 *   <li>The owner and the other Wingmen of the owner cannot hurt it.</li>
 *   <li>Upkeep: {@link WingmanConfig#upkeepEuPerSecond()} EU per second (default 160). The electric pieces of the suit pay
 *       first (the full-set pool applies), then (0.1.11.41) the reserve the Armory charged at deployment, then the Armory
 *       when it is loaded; the unused reserve goes back to the Armory. After
 *       {@link WingmanConfig#lowPowerSeconds()} seconds without power (default 5), the Wingman returns.</li>
 * </ul>
 */
@SuppressWarnings("null")
public class WingmanEntity extends Mob {

    /** States; 2 was LIFTING (the Fulton lift, removed in 0.1.11.43): a saved one loads as ACTIVE. */
    public static final byte ACTIVE = 0, RETURNING = 1;
    /** 0.1.11.304 (Wingman combat C1): shot down, falling (2 was the Fulton lift of older saves). */
    public static final byte DOWNED = 3;

    private static final double CRUISE = 0.9, COMBAT = 1.15, ACCEL = 0.14;
    /** Follow-range attribute (the live target ranges are {@link WingmanConfig#scanRange()} and {@link WingmanConfig#leash()}). */
    private static final double SCAN_RANGE = 24;
    /**
     * Distance to the owner beyond which the Wingman jumps to its place (0.1.11.50, decision four A: 96, was 64; at high
     * speed it flies the owner's velocity and stays close, the jump is the last resort, and it lands with that velocity).
     */
    static final double CATCH_UP = 96;
    /** 0.1.11.50: farther than this from its place and not closing in for STUCK_TICKS: stuck behind terrain, it jumps. */
    static final double STUCK_DISTANCE = 16;
    static final int STUCK_TICKS = 60;

    private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    /** 0.1.9.1 client effects: locked target (entity id, -1 none), shot counter, thruster boost counter. */
    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SHOTS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BOOSTS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.10.11: standing on the ground while idle (no thrusters, standing pose). */
    private static final EntityDataAccessor<Boolean> DATA_LANDED = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BOOLEAN);
    /** 0.1.11.323 (escort B4): landed and bracing to lift off (the client crouches, the engine spools). */
    private static final EntityDataAccessor<Boolean> DATA_BRACE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BOOLEAN);
    /** 0.1.10.11: blade slash counter (high bits) and kind (low 2 bits: {@link #SLASH_COMBO}, {@link #SLASH_DASH}, {@link #SLASH_ARTS}). */
    private static final EntityDataAccessor<Integer> DATA_SLASH = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.46 (motion audit M2): ticks until the held ranged weapon fires again, set at each shot (the draw, the reload). */
    private static final EntityDataAccessor<Integer> DATA_FIRE_CD = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.226 (G3): on foot (the ground form), and the hop counter (bit 0: the last hop was a thrust hop). */
    private static final EntityDataAccessor<Boolean> DATA_GROUND = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_HOPS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.229 (AN1 part 2): the combat action counter (low bits: {@link WingmanStrikes.Action}), and the cover side (0 none, 1 left, 2 right). */
    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_COVER = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    /** 0.1.11.303 (A4): ticks to the next shot while a ranged Wingman holds its aim on the target (0: not aiming). */
    private static final EntityDataAccessor<Byte> DATA_AIM = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    /** 0.1.11.318 (T3): the shield in percent (bits 0 to 7) and the low-power flag (bit 8), for the clients. */
    private static final EntityDataAccessor<Integer> DATA_VITALS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.309 (audit U7): the owner, for the clients (only its owner sees the lasting lock marker). */
    private static final EntityDataAccessor<java.util.Optional<UUID>> DATA_OWNER = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    public static final int SLASH_COMBO = 0, SLASH_DASH = 1, SLASH_ARTS = 2;

    // server state (saved)
    @Nullable private UUID owner;
    @Nullable private GlobalPos armory;
    private int set;
    /** 0.1.10.5: the token of this sortie ({@link WingmanSorties}); null in a save of an older version. */
    @Nullable private UUID sortie;
    /** 0.1.11.41 (Wingman audit W2, decision 1 C): EU of upkeep charged by the Armory at deployment (saved); see {@link #upkeep}. */
    private long reserve;
    /** 0.1.11.41: the Armory paid (part of) the last upkeep (not saved). */
    private boolean armoryPaid;
    // server state (not saved)
    @Nullable private LivingEntity target;
    private int attackCooldown, deflectCooldown, lowPowerSeconds, stateTicks, slot, slotCount = 1;
    // 0.1.8.4 combat state: circling direction (+1/-1), melee peel-off, blade dash, Slash Art timer, blocked line
    // 0.1.11.316 (N4): half the squad circles one way, half the other (all began on the same side and came in stacked)
    private int strafeSign = (getId() & 1) == 0 ? 1 : -1;
    private int retreatTicks, artsCooldown, blockedTicks, blockedReplans;
    /** Ticks between two Slash Arts of a blade-wielding Wingman. */
    private static final int ARTS_INTERVAL = 200;
    /** 0.1.11.243: ticks a Wingman waits for the last motion to run out when its art is refused, and then before it tries again. */
    private static final int ARTS_WAIT = 30, ARTS_RETRY = 40;
    private int artsWait;
    private boolean secured, protectedReturn;
    // 0.1.9.1 tactics: firing station (re-planned every STATION_TICKS), evasion cooldown
    @Nullable private Vec3 station;
    private int stationTicks, boostCooldown;
    private static final int STATION_TICKS = 8, BOOST_COOLDOWN = 26;
    // 0.1.10.2 quantum command (saved): an individual mode survives a squad mode change; an order
    // anchors the Wingman at a point instead of the owner (see WingmanOrder)
    private boolean individual;
    private WingmanOrder order = WingmanOrder.NONE;
    @Nullable private Vec3 orderPos;
    // not saved: the focus target and the age of the order
    private int orderTarget = -1, orderAge;

    public WingmanEntity(EntityType<? extends WingmanEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0);   // items leave only through secure()
        // 0.1.11.52 (gaze and Iron Man phase P0, decision one A): the Wingman turns its head itself. The vanilla look control
        // ran after its AI every tick, pulled the head 10 degrees back to the body and set the pitch to 0: in a fight the
        // head swung between the enemy and the body (a "look around") and never looked up or down at it.
        this.lookControl = new net.minecraft.world.entity.ai.control.LookControl(this) {
            @Override
            public void tick() { }
        };
    }

    /**
     * 0.1.11.61 (hit feel and constructivist FX phase Q0, decision one A): vanilla advances the swing only in
     * {@code Monster.aiStep} and {@code Player.aiStep}; a Wingman is a {@code Mob}, so its first swing never ended: the
     * arm stood still (the cut key frames and the slash arc read the swing) and every later swing was dropped (no animate
     * packet either). Both sides advance it here.
     */
    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    /**
     * 0.1.11.52 (P0): the body is turned by the Wingman ({@link #setYaw}: it follows the head by at most {@link #BODY_TURN}
     * degrees per tick, the neck at most {@link #NECK} degrees); the vanilla body control (which turned the body to the
     * head after 10 still ticks and to the motion when moving) is not used. On the client the body keeps the synced yaw.
     */
    @Override
    protected float tickHeadTurn(float yRot, float animStep) {
        yBodyRot = getYRot();
        return animStep;
    }

    /**
     * Mob attributes plus every attribute a player has (0.1.10.5). Weapon mods read player
     * attributes from any wielder: SlashBlade: Resharped reads {@code SWEEPING_DAMAGE_RATIO} and
     * {@code ENTITY_INTERACTION_RANGE}, and a missing attribute throws in
     * {@code getAttributeValue}, which crashed the server in every tick of a slash effect. The map
     * is built from this supplier at construction, so saved Wingmen get the new attributes too.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.ATTACK_DAMAGE, 1.0)
            .add(Attributes.ATTACK_SPEED, 4.0)
            .add(Attributes.FLYING_SPEED, 0.6)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.FOLLOW_RANGE, SCAN_RANGE)
            .add(Attributes.LUCK)
            .add(Attributes.BLOCK_INTERACTION_RANGE, 4.5)
            .add(Attributes.ENTITY_INTERACTION_RANGE, 3.0)
            .add(Attributes.BLOCK_BREAK_SPEED)
            .add(Attributes.SUBMERGED_MINING_SPEED)
            .add(Attributes.SNEAKING_SPEED)
            .add(Attributes.MINING_EFFICIENCY)
            .add(Attributes.SWEEPING_DAMAGE_RATIO);
    }

    /** A new Wingman that wears {@code items} (indexed by {@link ArmoryPiece#ordinal()}). */
    static WingmanEntity create(ServerLevel level, ServerPlayer owner, GlobalPos armory, int set, WingmanMode mode, ItemStack[] items, Vec3 at) {
        WingmanEntity w = new WingmanEntity(ArmoryRegistry.WINGMAN.get(), level);
        w.owner = owner.getUUID();
        w.armory = armory;
        w.set = set;
        w.setMode(mode);
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack stack = items[p.ordinal()];
            if (stack != null && !stack.isEmpty()) w.setItemSlot(p.slot, stack);   // first tick: no equip sound
        }
        w.moveTo(at.x, at.y, at.z, owner.getYRot(), 0);
        WingmanSuitSynergy.syncSuitAttributes(w);
        WingmanSorties ledger = WingmanSorties.get(level.getServer());
        if (ledger != null) w.sortie = ledger.open(w.getUUID());
        return w;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, (byte) 0);
        builder.define(DATA_STATE, ACTIVE);
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_SHOTS, 0);
        builder.define(DATA_BOOSTS, 0);
        builder.define(DATA_LANDED, false);
        builder.define(DATA_BRACE, false);
        builder.define(DATA_SLASH, 0);
        builder.define(DATA_FIRE_CD, 20);
        builder.define(DATA_GROUND, false);
        builder.define(DATA_HOPS, 0);
        builder.define(DATA_ACTION, 0);
        builder.define(DATA_COVER, (byte) 0);
        builder.define(DATA_AIM, (byte) 0);
        builder.define(DATA_VITALS, 0);
        builder.define(DATA_OWNER, java.util.Optional.empty());
    }

    // ------------------------------------------------------------------ accessors
    public WingmanMode mode() { return WingmanMode.byId(entityData.get(DATA_MODE)); }
    public void setMode(WingmanMode mode) { entityData.set(DATA_MODE, (byte) mode.ordinal()); target = null; }
    public byte state() { return entityData.get(DATA_STATE); }
    private void setState(byte state) { entityData.set(DATA_STATE, state); stateTicks = 0; }
    @Nullable public UUID owner() { return owner; }

    /** 0.1.11.309 (audit U7): the owner as the clients know it (synced). */
    @Nullable public UUID syncedOwner() { return entityData.get(DATA_OWNER).orElse(null); }
    /** Server: the current target. */
    @Nullable LivingEntity currentTarget() { return target; }

    /** 0.1.11.220 (cave overhaul G0): what the obstacle avoidance did last ({@link WingmanNavDebug}). Not saved. */
    WingmanNavDebug.Probe navProbe = WingmanNavDebug.Probe.CLEAR;

    /** 0.1.11.220: the last outcome of the obstacle avoidance, for the cave GameTests. */
    public WingmanNavDebug.Probe navProbe() { return navProbe; }

    /** 0.1.11.221 (G1): the measures of the Wingman's place and the tick they were taken ({@link WingmanSpace#of}). Not saved. */
    @Nullable WingmanSpace.Room room;
    int roomAt;

    /** 0.1.11.222 (G2): the navigator (straight flight or a grid path to a goal). Not saved. */
    final WingmanNav nav = new WingmanNav(this);

    /** 0.1.11.222: the navigator, for the cave GameTests. */
    public WingmanNav nav() { return nav; }

    /** 0.1.11.223 (G4): what the Wingman knows of the creatures round its owner. Not saved. */
    final WingmanPerception perception = new WingmanPerception(this);

    /** 0.1.11.223: the perception, for the cave GameTests. */
    public WingmanPerception perception() { return perception; }

    /** 0.1.11.224 (G5): the stall monitor of every steer. Not saved. */
    final WingmanStuck stuck = new WingmanStuck();

    /** 0.1.11.224: the stall monitor, for the cave GameTests. */
    public WingmanStuck stuck() { return stuck; }

    /**
     * 0.1.11.221 (G1): the velocity after a tick into a wall or a ceiling. Before, any wall hit added 0.3 upwards, and nothing
     * stopped the climb at the ceiling, so in a cave the Wingman pressed against the roof. Now it climbs a wall only when that
     * helps: under the open sky with room above, or under a ceiling where a ledge of at most 1.1 blocks can be stepped onto.
     * The upward speed never takes the head into the ceiling.
     */
    private Vec3 wallAndCeiling(Vec3 v) {
        if (horizontalCollision) {
            WingmanSpace.Room here = WingmanSpace.of(this);
            boolean climb;
            if (!here.kind().confined()) climb = here.headroom() > 1.0;
            else {
                Vec3 flat = new Vec3(v.x, 0, v.z);
                climb = flat.lengthSqr() > 1.0E-4 && level().noCollision(this, getBoundingBox().move(0, 1.1, 0))
                    && level().noCollision(this, getBoundingBox().move(flat.normalize().scale(0.6)).move(0, 1.1, 0));
            }
            if (climb) { v = v.add(0, 0.3, 0); WingmanNavDebug.record(this, WingmanNavDebug.Probe.WALL_CLIMB); }
        }
        if (v.y > 0) {
            double limit = WingmanSpace.upLimit(WingmanSpace.headroom(level(), this));
            if (v.y > limit) v = new Vec3(v.x, limit, v.z);
        }
        return v;
    }

    /** 0.1.11.221 (G1): {@code up} blocks above {@code at} for the Wingman's feet, cut so that its head stays 0.3 under the ceiling there. */
    private double riseAt(Vec3 at, double up) {
        double ceiling = WingmanSpace.ceilingAbove(level(), at, at.y);
        if (ceiling < 0) return up;
        return Math.max(0, Math.min(up, ceiling - getBbHeight() - 0.3));
    }
    /** Client: the locked target id (-1 none), the shot and boost counters (effects start when they change). */
    public int lockedTargetId() { return entityData.get(DATA_TARGET); }
    public int shotCount() { return entityData.get(DATA_SHOTS); }
    public int boostCount() { return entityData.get(DATA_BOOSTS); }
    /** 0.1.10.11: true while the Wingman stands on the ground (idle landing). */
    public boolean landed() { return entityData.get(DATA_LANDED); }
    public int set() { return set; }

    /** 0.1.11.58: the tick of this Wingman's last callout ({@link WingmanCallouts}). */
    long lastCallout = Long.MIN_VALUE / 2;
    /** 0.1.11.302: the tick of its last kill line. */
    long lastKillLine = Long.MIN_VALUE / 2;
    /** 0.1.11.302: kills on this sortie (server; the squad HUD shows them). */
    private int kills;

    /** 0.1.11.302: the kills of this sortie. */
    public int kills() { return kills; }

    /** 0.1.11.302 ({@link WingmanImpact}): a kill by this Wingman, counted and called. */
    void countKill(LivingEntity victim) {
        int before = rank();
        kills++;
        WingmanCallouts.sayKill(this, victim.getName());
        if (rank() > before) {   // 0.1.11.312 (P12): promoted
            WingmanCallouts.say(this, WingmanCallouts.Kind.RANK_UP, net.minecraft.network.chat.Component.translatable(WingmanRank.key(rank())));
            if (level() instanceof ServerLevel sl) sl.sendParticles(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1, getZ(), 30, 0.4, 0.6, 0.4, 0.3);
        }
    }
    private boolean toldReserveLow;

    /** 0.1.11.58: the owner when online (server). */
    @Nullable
    ServerPlayer ownerPlayer() {
        return owner == null || !(level() instanceof ServerLevel world) ? null : world.getServer().getPlayerList().getPlayer(owner);
    }
    @Nullable GlobalPos armory() { return armory; }
    /** 0.1.10.5: the sortie token (server), see {@link WingmanSorties}. */
    @Nullable UUID sortie() { return sortie; }
    void setSlot(int slot, int count) { this.slot = slot; this.slotCount = Math.max(1, count); }

    /** 0.1.10.2: true when the Wingman keeps its own mode when the squad mode changes. */
    public boolean individual() { return individual; }
    /** 0.1.10.2: the current order ({@link WingmanOrder#NONE} without one). */
    public WingmanOrder order() { return order; }
    /** 0.1.10.2: the point of an anchored order, else null. */
    @Nullable public Vec3 orderPos() { return orderPos; }
    /** 0.1.10.2: entity id of the focus target (-1 none). */
    public int orderTargetId() { return orderTarget; }
    /** 0.1.10.2: index of this Wingman in the owner's squad (0-based), as the formation uses it. */
    public int squadSlot() { return slot; }

    /** 0.1.10.2: the mode of this Wingman alone ({@code individual}) or as part of the squad. */
    public void setMode(WingmanMode mode, boolean individual) {
        setMode(mode);
        this.individual = individual;
    }

    /**
     * 0.1.10.2: gives an order. {@code pos}: the point of an anchored order (null: where the Wingman
     * is now); {@code focus}: the target of a focus order (a focus order without a target is no order).
     */
    public void order(WingmanOrder order, @Nullable Vec3 pos, @Nullable LivingEntity focus) {
        if (order == WingmanOrder.FOCUS && focus == null) order = WingmanOrder.NONE;
        deathGuard = false;   // 0.1.11.43: an order of the owner ends the guard of the place of death
        this.order = order;
        this.orderPos = order.anchored() ? (pos != null ? pos : position()) : null;
        this.orderTarget = order == WingmanOrder.FOCUS ? focus.getId() : -1;
        orderAge = 0;
        target = order == WingmanOrder.FOCUS ? focus : null;
        station = null;
        fallBackTicks = 0;   // 0.1.11.310 (audit P4): a new order ends a retreat
    }

    /** 0.1.10.2 "form up": the order ends and the tactical mode applies again. */
    public void clearOrder() {
        deathGuard = false;
        fallBackTicks = 0;   // 0.1.11.310: forming up ends a retreat
        order = WingmanOrder.NONE;
        orderPos = null;
        orderTarget = -1;
        target = null;
        station = null;
    }

    /**
     * 0.1.10.0: one shot of an entangled volley of the owner's quantum suit: the Wingman turns to
     * {@code at} and its muzzle flashes (the bolts themselves are resolved by the suit).
     */
    public void entangledShot(Vec3 at) {
        face(at);
        // 0.1.10.13: no arm swing per shot (it restarted every few ticks: the jittering arm); the shot
        // counter drives the muzzle flash and the recoil of the arms on the clients
        entityData.set(DATA_SHOTS, entityData.get(DATA_SHOTS) + 1);
    }

    /**
     * 0.1.10.13: a swing that is still running is not restarted. Vanilla restarts a swing after half
     * of it, and the arm snapped back mid-cut; the next swing now waits for the end of the current one.
     * Runs on both sides (the client gets the swing as an animation packet).
     */
    @Override
    public void swing(InteractionHand hand, boolean updateSelf) {
        if (swinging) return;
        super.swing(hand, updateSelf);
    }

    /** Fraction of the stored energy of the electric pieces, or -1 without electric pieces. */
    public float energyFraction() {
        var api = MioIcifAPI.instance().getItemAPI();
        long stored = 0, capacity = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack s = getItemBySlot(p.slot);
            if (s.isEmpty() || !api.isElectricArmor(s)) continue;
            stored += Math.max(0, api.getElectricArmorStored(s));
            capacity += Math.max(0, api.getElectricArmorMaxEnergy(s));
        }
        return capacity <= 0 ? -1 : (float) stored / capacity;
    }

    // ------------------------------------------------------------------ wear (0.1.11.42, Wingman audit W3, decision 2 C)
    //
    // A Wingman wears its gear as a player does: a hit on it wears the armor (a quarter of the damage, at least 1, as for a
    // player), a melee hit or a shot wears the weapon by 1. A piece is never worn out: the last point of durability is kept,
    // and when any piece is below WORN_FRACTION the Wingman flies home, where the Armory repairs it. Arrows stay free.
    // Before, a Wingman (a Mob) wore nothing: NeoForge wears the armor of players only.

    /** A piece below this fraction of its durability sends the Wingman home. */
    public static final float WORN_FRACTION = 0.10F;
    /** 0.1.11.312 (P13): a piece below this fraction is called (it will go home soon). */
    public static final float WORN_SOON_FRACTION = 0.20F;

    /**
     * True for a piece that wears: damageable, and not an electric item (an electric item spends charge instead, and
     * some show their charge as durability: an empty one would count as worn).
     */
    static boolean wears(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) return false;
        var item = stack.getItem();
        return !(item instanceof com.miophas.singularity_iteration.core.api.item.IBatteryItem
            || item instanceof com.miophas.singularity_iteration.core.api.item.IElectricArmorItem
            || item instanceof com.miophas.singularity_iteration.core.api.item.IElectricToolItem);
    }

    /** Wears {@code stack} (in {@code slot}) by {@code amount}, keeping its last point of durability. */
    void wear(ItemStack stack, EquipmentSlot slot, int amount) {
        if (amount <= 0 || !wears(stack) || level().isClientSide) return;
        int left = stack.getMaxDamage() - stack.getDamageValue();
        int dmg = Math.min(amount, left - 1);
        if (dmg > 0) stack.hurtAndBreak(dmg, this, slot);
        // 0.1.11.58 (P6): a piece that falls below DAMAGED_FRACTION is called
        float max = stack.getMaxDamage();
        // 0.1.11.244: by what it really lost (Unbreaking, or a collab blade with EU)
        int now = stack.isEmpty() ? 0 : stack.getMaxDamage() - stack.getDamageValue();
        // 0.1.11.312 (P13): at a fifth it says it will go home soon (at WORN_FRACTION)
        if (left >= max * WORN_SOON_FRACTION && now < max * WORN_SOON_FRACTION)
            WingmanCallouts.say(this, WingmanCallouts.Kind.WORN_SOON, stack.getHoverName());
        checkWorn();
    }

    /** The first worn piece (below {@link #WORN_FRACTION}), or empty. */
    static ItemStack wornPiece(Iterable<ItemStack> pieces) {
        for (ItemStack s : pieces) {
            if (!wears(s)) continue;
            if ((s.getMaxDamage() - s.getDamageValue()) < s.getMaxDamage() * WORN_FRACTION) return s;
        }
        return ItemStack.EMPTY;
    }

    /** A worn piece sends the Wingman home for repairs (once). */
    private void checkWorn() {
        if (state() == RETURNING) return;
        ItemStack worn = wornPiece(items());
        if (!worn.isEmpty() && !departingSet) {
            WingmanCallouts.say(this, WingmanCallouts.Kind.REPAIR, worn.getHoverName());
            leaveAfterFight(Component.translatable("message.mio_icif.wingman.worn", worn.getHoverName()));
        }
    }

    @Override
    protected void hurtArmor(DamageSource source, float damage) {
        wearArmor(source, damage, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);
    }

    @Override
    protected void hurtHelmet(DamageSource source, float damage) {
        wearArmor(source, damage, EquipmentSlot.HEAD);
    }

    private void wearArmor(DamageSource source, float damage, EquipmentSlot... slots) {
        if (damage <= 0) return;
        int amount = (int) Math.max(1.0F, damage / 4.0F);
        for (EquipmentSlot slot : slots) {
            ItemStack piece = getItemBySlot(slot);
            if (piece.getItem() instanceof net.minecraft.world.item.ArmorItem && piece.canBeHurtBy(source)) wear(piece, slot, amount);
        }
    }

    // ---- an energy weapon out of charge (0.1.11.42, decision 2 C)
    /** Tick until which a ranged Wingman whose energy weapon could not fire fights in melee. */
    private int dryUntil = -1;
    /** The owner was told about the empty weapon (once per empty spell). */
    private boolean toldEmpty;

    /** Tells the owner once that the weapon of this Wingman is out of charge. */
    private void tellEmpty(ItemStack weapon) {
        if (toldEmpty || !(level() instanceof ServerLevel) || owner == null) return;
        // 0.1.11.321: a callout with the Wingman's label, so the owner knows which one (tried again while the line is held back)
        toldEmpty = WingmanCallouts.say(this, WingmanCallouts.Kind.NO_CHARGE, weapon.getHoverName());
    }

    /** 0.1.11.321: "W2", as the squad HUD and the callouts label this Wingman. */
    public Component label() { return Component.literal("W" + (Math.floorMod(set, 32) + 1)); }

    // ------------------------------------------------------------------ server logic
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel world) || secured) return;
        stateTicks++;
        lastTickedAt = world.getGameTime();   // 0.1.11.319 (R1): the owner's side sees a Wingman that stopped ticking
        if (state() == DOWNED) { tickDowned(world); return; }   // 0.1.11.304 (C1): it falls, nothing else
        // 0.1.9.0: a retired suit piece (legacy shell) turns into its suit piece with the frame core
        if (stateTicks % 20 == 1) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST}) {
                ItemStack worn = getItemBySlot(slot);
                if (!com.miophas.singularity_iteration.common.suit.core.LegacyArmor.isLegacy(worn)) continue;
                var result = com.miophas.singularity_iteration.common.suit.core.LegacyArmor.convert(worn);
                if (result == null) continue;
                setItemSlot(slot, result.stack().getItem() instanceof net.minecraft.world.item.ArmorItem ? result.stack() : ItemStack.EMPTY);
                if (!(result.stack().getItem() instanceof net.minecraft.world.item.ArmorItem)) spawnAtLocation(result.stack());
                for (ItemStack extra : result.extras()) spawnAtLocation(extra);
            }
        }
        if (stateTicks % 20 == 1) entityData.set(DATA_OWNER, java.util.Optional.ofNullable(owner));   // 0.1.11.309 (audit U7)
        if (!getPassengers().isEmpty()) dropCargo();   // 0.1.11.43: a Fulton cargo of an older save is let go (slow falling)
        if (attackCooldown > 0) attackCooldown--;
        if (deflectCooldown > 0) deflectCooldown--;
        tickInterceptCharge();   // 0.1.11.304 (C4)
        if (boostCooldown > 0) boostCooldown--;
        if (dashCooldown > 0) dashCooldown--;    // 0.1.11.229
        if (kickCooldown > 0) kickCooldown--;
        if (slamCooldown > 0) slamCooldown--;
        syncTarget(world);
        WingmanNavDebug.tick(this, world);   // 0.1.11.220: the cave debug view (-Dsi.wingman.navDebug=true)
        if (artsCooldown > 0) artsCooldown--;
        if (rapidSlashCooldown > 0) rapidSlashCooldown--;
        if (state() == ACTIVE) SlashBladeCombat.tick(this);   // a blade's combo actions run on the wielder's tick
        disarmIdle();                                          // 0.1.10.4: the nanosaber goes off after a fight
        ServerPlayer player = owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
        boolean ownerHere = player != null && player.isAlive() && player.level() == world && !player.isSpectator();
        // 0.1.11.43 (W4, decision 3 B): the owner died here: the squad guards the place instead of flying home
        boolean ownerDead = player != null && !player.isAlive() && player.level() == world && !player.isSpectator();
        if (ownerDead && state() == ACTIVE && !deathGuard) startDeathGuard(world, player);
        // 0.1.11.319 (R6, decision three): an owner in spectator mode is waited for SPECTATOR_GRACE ticks where it is
        boolean spectating = player != null && player.isAlive() && player.level() == world && player.isSpectator();
        spectatorTicks = spectating && state() == ACTIVE ? spectatorTicks + 1 : 0;
        boolean waiting = spectating && spectatorTicks <= SPECTATOR_GRACE;
        if (state() != RETURNING && !ownerHere && !waiting && !(deathGuard && player != null && player.level() == world)) {
            startReturn(null);
        }
        if (target != null) outOfCombatTicks = 0;
        else if (outOfCombatTicks < WingmanSuitSynergy.SELF_REPAIR_DELAY_TICKS + 40) outOfCombatTicks++;
        if (tickCount % 20 == 0 && state() != RETURNING) {
            if (player != null) updateRole(player);   // 0.1.11.305 (A2)
            drawAggro();   // 0.1.11.304 (C2)
            upkeep(world, player);
            WingmanSuitSynergy.tickSecond(this, world, outOfCombatTicks);
        }
        if (tickCount % 10 == 5 && state() == ACTIVE && ownerHere && pilot == null) WingmanSkills.tick(this, target);   // 0.1.11.311 (P10)
        if (tickCount % 5 == 2) syncVitals(tickCount % 20 == 2);   // 0.1.11.318 (T3)
        if (ownerHere) trackOwner(player);
        if (!world.isClientSide) tickDeparture();   // 0.1.11.312 (P13)
        idleThisTick = false;
        try {
            switch (state()) {
                case RETURNING -> { setGround(false); tickReturn(world); }
                default -> {
                    if (deathGuard && tickDeathGuard(world, player, ownerHere)) return;
                    if (waiting) { setDeltaMovement(getDeltaMovement().scale(0.6)); target = null; return; }   // 0.1.11.319 (R6): it holds still
                    if (!ownerHere && swapPhase == SWAP_NONE && !rescuing() && cleanSlate < 0) return;
                    // 0.1.11.226 (G3): the special flights are flown, never walked
                    if (pilot != null || cleanSlate >= 0 || rescuing() || swapPhase != SWAP_NONE) setGround(false);
                    if (pilot != null) { tickPiloted(); return; }                            // 0.1.11.60: flown by its owner
                    if (cleanSlate >= 0) { tickCleanSlate(); return; }                     // 0.1.11.59: the Clean Slate protocol
                    if (rescuing()) { tickRescue(player, ownerHere); return; }             // 0.1.11.56: an emergency rescue
                    if (swapPhase != SWAP_NONE) { tickSwap(player, ownerHere); return; }   // 0.1.11.54: a suit swap
                    updateGround(player);   // 0.1.11.226 (G3, decision three A): on foot in a low place
                    if (finisherTicks > 0) { tickFinisher(); return; }   // 0.1.11.311 (P8): a squad finisher
                    if (fallBackTicks > 0) { tickRetreat(player); return; }   // 0.1.11.310 (audit P4)
                    // 0.1.10.2 quantum command: an order replaces the mode and the owner leash
                    if (order != WingmanOrder.NONE) { tickOrder(world, player); return; }
                    if (distanceToSqr(player) > CATCH_UP * CATCH_UP) catchUp(player);
                    if (tickAssist(player)) return;   // 0.1.11.304 (C3): a squadmate called for help
                    switch (mode()) {
                        case OFFENSIVE -> tickOffensive(player);
                        case DISPERSAL -> tickDispersal(player);
                        case ESCORT -> tickEscort(world, player);
                    }
                }
            }
        } finally {
            // 0.1.10.11: anything but idling (a target, an order on the move, the way home) takes off
            if (!idleThisTick) {
                quietTicks = 0;
                if (landed()) takeOff();
            }
            if (ground() && !landed()) groundPhysics();   // 0.1.11.226 (G3): on foot, gravity
            if (hopCooldown > 0) hopCooldown--;
        }
    }

    // ---- the owner's death (0.1.11.43, Wingman audit W4, decision 3 B)
    //
    // When the owner dies in the dimension of the squad, each Wingman holds the place of death (a HOLD order there: it
    // engages what comes near, the dropped items included) instead of flying home. The guard ends when the owner, alive
    // again, comes within DEATH_GUARD_END blocks (the Wingman forms up), when the owner gives an order, or after
    // DEATH_GUARD_TICKS (the Wingman flies home). A respawn in another dimension or a logout sends it home as before.

    /** Ticks a Wingman guards the place of its owner's death (2 minutes). */
    static final int DEATH_GUARD_TICKS = 2400;
    /** Blocks from the place of death within which the returning owner ends the guard. */
    static final double DEATH_GUARD_END = 24;
    private boolean deathGuard;
    private long guardUntil;

    /** 0.1.11.43: true while this Wingman guards the place of its owner's death. */
    public boolean deathGuard() { return deathGuard; }

    private void startDeathGuard(ServerLevel world, ServerPlayer player) {
        flushSwap();   // 0.1.11.307 (audit S12): a swap in flight finishes first (else it guards with empty hands)
        order(WingmanOrder.HOLD, player.position(), null);
        deathGuard = true;
        guardUntil = world.getGameTime() + DEATH_GUARD_TICKS;
        if (slot == 0) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.death_guard", DEATH_GUARD_TICKS / 1200), false);
    }

    /** One tick of the guard; true when it took the tick (the guard goes on or ended with the flight home). */
    private boolean tickDeathGuard(ServerLevel world, @Nullable ServerPlayer player, boolean ownerHere) {
        if (world.getGameTime() > guardUntil) {
            deathGuard = false;
            startReturn(Component.translatable("message.mio_icif.wingman.death_guard_over"));
            return true;
        }
        if (ownerHere && orderPos != null && player.position().distanceToSqr(orderPos) < DEATH_GUARD_END * DEATH_GUARD_END) {
            clearOrder();   // the owner is back: form up
            return false;
        }
        if (player == null || order == WingmanOrder.NONE) return !ownerHere;
        tickOrder(world, player);
        return true;
    }

    // ---- idle landing (0.1.10.11)
    //
    // With nothing to do for LAND_DELAY ticks (no target, no cargo) while the owner stands on the
    // ground (or at the post of a HOLD / arrived MOVE order), the Wingman sets down on the ground
    // below its post: thrusters off, standing pose, no upkeep change. It stays while the owner
    // stays within LAND_STAY blocks of where they stood; a target, an order, the owner walking off,
    // jumping into flight or gliding make it take off at once.

    private static final int LAND_DELAY = 40;
    /**
     * 0.1.11.324 (escort C5, the choice "land after 5 s, staggered"): out of a formation (it follows its owner, no post) the
     * squad hovers on guard for {@link #LAND_GUARD} ticks, then the front pair sets down and the outer pair
     * {@link #LAND_OUTER_LATER} ticks later. At a post it lands after {@link #LAND_DELAY} as before.
     */
    static final int LAND_GUARD = 100, LAND_OUTER_LATER = 30;

    /** 0.1.11.324 (C5): the quiet ticks before {@code slot} lands beside its owner. */
    static int landDelay(int slot) { return LAND_GUARD + (Math.floorMod(slot, 4) >= 2 ? LAND_OUTER_LATER : 0); }
    /** Distance to the landing spot at which the Wingman stands on it (0.1.11.44: 4 cm, was 25 cm). */
    static final double TOUCHDOWN = 0.04;
    private static final double LAND_STAY = 3.5;
    private boolean idleThisTick;
    private int quietTicks, ownerStill, ownerWalking;
    /** 0.1.11.323 (B4): the tick a bracing Wingman lifts off (-1: none). */
    private int liftAt = -1;
    @Nullable private Vec3 ownerLast, landSpot, landPost, landOwner;
    /** 0.1.11.50: the owner's smoothed velocity (blocks per tick), measured from its positions. */
    private Vec3 ownerVelocity = Vec3.ZERO;
    /** 0.1.11.50: EU of escort speed flown since the last upkeep; true while it could not be paid (cruise speed only). */
    private double speedDue;
    private boolean speedStarved;
    private int stuckTicks;
    private double stuckBest = Double.MAX_VALUE;

    /** 0.1.11.50: the owner's velocity as this Wingman measures it. */
    Vec3 ownerVelocity() { return ownerVelocity; }

    /** 0.1.11.50: true while the escort speed above cruise could not be paid. */
    public boolean speedStarved() { return speedStarved; }

    private void trackOwner(ServerPlayer player) {
        Vec3 p = player.position();
        // 0.1.11.50 (F1): the owner's velocity from its positions (the server's velocity of a player is not kept up to date
        // for elytra or maneuver flight)
        ownerVelocity = ownerLast == null ? Vec3.ZERO : WingmanFlight.ownerVelocity(ownerVelocity, p.subtract(ownerLast));
        boolean still = ownerLast != null && player.onGround() && !player.isFallFlying() && !player.getAbilities().flying
            && p.subtract(ownerLast).horizontalDistanceSqr() < 0.06 * 0.06 && Math.abs(p.y - ownerLast.y) < 0.1;
        ownerStill = still ? ownerStill + 1 : 0;
        // 0.1.11.323 (B4): ticks the owner has walked on (a jump in place does not count)
        ownerWalking = ownerLast != null && p.subtract(ownerLast).horizontalDistanceSqr() >= 0.06 * 0.06 ? ownerWalking + 1 : 0;
        ownerLast = p;
        // 0.1.11.322 (S5): the formation's height follows the owner's floor, not each jump or step: a jump (off the ground, not
        // flying, gliding or falling) keeps the height, a step is eased in; a flight, a glide or a fall is followed at once
        ownerAirborne = player.isFallFlying() || player.getAbilities().flying || ownerVelocity.y < -0.5 || player.isInWater();
        boolean jumping = !ownerAirborne && !player.onGround() && !Double.isNaN(ownerFloor) && p.y - ownerFloor < 1.6;
        if (Double.isNaN(ownerFloor) || ownerAirborne || Math.abs(p.y - ownerFloor) > 2.5) ownerFloor = p.y;
        else if (!jumping) ownerFloor += (p.y - ownerFloor) * OWNER_FLOOR_EASE;
    }

    /** 0.1.11.322 (S5): share of a step up or down the formation's height takes per tick. */
    static final double OWNER_FLOOR_EASE = 0.15;
    /** 0.1.11.322 (S5): the owner's floor height as the formation follows it, and whether the owner flies, glides or falls. */
    private double ownerFloor = Double.NaN;
    private boolean ownerAirborne;

    /** Idle at {@code post}: hover there, or land below it (see above). {@code anchored}: a post of an order. */
    private void idle(Vec3 post, ServerPlayer player, boolean anchored) {
        idleThisTick = true;
        quietTicks++;
        if (ground() && !landed()) {
            // 0.1.11.226 (G3): on foot it walks to its place on the floor and stands there (no landing flight)
            Vec3 spot = groundPost(post, player);
            Vec3 to = spot.subtract(position());
            if (onGround() && to.horizontalDistanceSqr() < 1.0) {
                setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));
                if (quietTicks >= GROUND_SETTLE) { landSpot = null; touchDownOnFoot(player, post, anchored); }
                return;
            }
            quietTicks = Math.min(quietTicks, 1);
            if (anchored) steer(spot, CRUISE, player);
            else follow(post, player);
            return;
        }
        if (landed()) {
            boolean stay = anchored ? landPost != null && post.distanceToSqr(landPost) < 2.0 * 2.0
                : landOwner != null && player.position().distanceToSqr(landOwner) < LAND_STAY * LAND_STAY
                    && !player.isFallFlying() && !player.getAbilities().flying;
            // 0.1.11.323 (B4): it lifts once the owner has walked on for a moment (it waited until the owner was 3.5 blocks off),
            // after a brace, the slots one after another
            if (stay && ownerWalking >= WingmanPoise.LIFT_AFTER && !anchored && !ground()) stay = false;
            if (stay && liftAt < 0) { holdLanded(player); return; }
            if (!ground() && liftAt < 0) {
                liftAt = tickCount + WingmanPoise.liftDelay(slot);
                entityData.set(DATA_BRACE, true);
            }
            if (liftAt >= 0 && tickCount < liftAt) { holdLanded(player); return; }
            takeOff();
        }
        int delay = anchored ? LAND_DELAY : landDelay(slot);
        boolean wantLand = quietTicks >= delay && getPassengers().isEmpty() && (anchored || ownerStill >= delay);
        if (wantLand) {
            if (landSpot == null || landPost == null || landPost.distanceToSqr(post) > 1.0) {
                landSpot = findIdleLanding(post);
                landPost = post;
                landOwner = player.position();
            }
            if (landSpot != null) {
                Vec3 to = landSpot.subtract(position());
                // 0.1.11.44 (motion audit M0): touch down within 4 cm (the sink below gets it there); it was 25 cm, a visible jump
                if (to.lengthSqr() < TOUCHDOWN * TOUCHDOWN) { touchDown(); holdLanded(player); return; }
                if (to.horizontalDistanceSqr() > 0.4 * 0.4) {
                    // line up above the spot first (with the usual obstacle avoidance) ...
                    steer(new Vec3(landSpot.x, Math.max(getY(), landSpot.y + 1.2), landSpot.z), CRUISE * 0.7, player);
                } else {
                    // ... then sink straight down: the column above the spot was checked free
                    double down = Math.min(0.14, Math.max(Math.min(0.03, -to.y), -to.y * 0.35));
                    setDeltaMovement(to.x * 0.4, to.y < 0 ? -down : Math.min(0.1, to.y), to.z * 0.4);
                }
                return;
            }
        }
        if (anchored) steer(post, CRUISE, player);
        else follow(post, player);
    }

    /**
     * 0.1.11.50 (escort and open Armory phase F1, decision three B): flies to a place that moves with the owner. The
     * Wingman flies the owner's velocity plus the correction to the place, with a speed limit and an
     * acceleration that grow with the owner's speed ({@link WingmanFlight}); the speed above cruise is charged with the next
     * upkeep. When it could not be paid, or the owner stands, this is the old flight to the place at cruise speed.
     */
    private void follow(Vec3 post, ServerPlayer player) {
        if (ground()) {   // 0.1.11.226 (G3): on foot to the place on the floor under the formation place; runs when far
            Vec3 spot = groundPost(post, player);
            // 0.1.11.322 (S2): it walks the owner's pace plus the way to its place, runs with hysteresis (it fell behind a
            // sprinting owner to 6 blocks, ran, walked, and fell behind again)
            double gap = spot.subtract(position()).horizontalDistance(), pace = ownerVelocity.horizontalDistance();
            if (footRunning ? gap < FOOT_WALK_AT && pace < GROUND_WALK * 0.9 : gap > FOOT_RUN_AT || pace > GROUND_WALK) footRunning = !footRunning;
            footCarry = speedStarved ? Vec3.ZERO : new Vec3(ownerVelocity.x, 0, ownerVelocity.z);
            steer(spot, footRunning ? COMBAT : CRUISE, player);
            footCarry = Vec3.ZERO;
            trackStuck(spot.distanceTo(position()), player);
            return;
        }
        Vec3 carry = speedStarved ? Vec3.ZERO : ownerAirborne ? ownerVelocity : new Vec3(ownerVelocity.x, 0, ownerVelocity.z);   // 0.1.11.322 (S5)
        double ownerSpeed = carry.length();
        boolean specialAir = ownerAirborne && com.miophas.singularity_iteration.common.suit.ManeuverMode.isArmed(player);
        boolean inWake = specialAir && com.miophas.singularity_iteration.common.suit.ManeuverMode.inPhaseWake(player);
        double cap = specialAir ? WingmanFlight.slipstreamCap(ownerSpeed, CRUISE, inWake) : WingmanFlight.cap(ownerSpeed, CRUISE);
        // 0.1.11.322 (S3): it brakes as hard as it flies (an owner stopping from speed left it 30 blocks past)
        double baseAccel = specialAir ? WingmanFlight.slipstreamAccel(ownerSpeed, ACCEL, inWake) : WingmanFlight.accel(ownerSpeed, ACCEL);
        double accel = specialAir ? WingmanFlight.slipstreamBrake(getDeltaMovement().length(), baseAccel, inWake)
                                  : WingmanFlight.brake(getDeltaMovement().length(), baseAccel);
        Vec3 to = post.subtract(position());   // with the owner's velocity flown this tick, it is at the next place
        // 0.1.11.222 (G2): a place behind a wall or round a corner is flown to along a path (at the escort speed limit)
        Vec3 aim = nav.aim(post);
        if (aim != post) {
            steerTo(aim, cap, player, nav.remaining(post));
            trackStuck(to.length(), player);
            return;
        }
        Vec3 want = WingmanTactics.avoid(this, WingmanFlight.want(to, carry, cap).add(separation()));
        Vec3 v = WingmanFlight.accelerate(getDeltaMovement(), want, accel);
        v = wallAndCeiling(v);   // 0.1.11.221: climb only where it helps, never into the ceiling
        setDeltaMovement(v);
        if (WingmanConfig.upkeepEuPerSecond() > 0) speedDue += WingmanFlight.wakeSpeedCost(v.length(), CRUISE, inWake) * WingmanConfig.speedCostFactor();
        faceFlight(v, player);
        trackStuck(to.length(), player);
    }

    /** Stuck behind terrain: far from the place and not closing in for STUCK_TICKS: the catch-up jump. */
    private void trackStuck(double dist, ServerPlayer player) {
        if (dist <= STUCK_DISTANCE || speedStarved) { stuckTicks = 0; stuckBest = Double.MAX_VALUE; return; }
        if (dist < stuckBest - 0.5) { stuckBest = dist; stuckTicks = 0; }
        else if (++stuckTicks >= STUCK_TICKS) {
            // 0.1.11.224 (decision six A): the jump only out of the owner's sight; in sight it searches its way again
            if (!player.hasLineOfSight(this)) catchUp(player);
            else { stuckTicks = 0; stuckBest = dist; nav.penalize(blockPosition()); }
        }
    }

    /** Ground below {@code post} within 8 blocks with room for the suit, or null (water, lava, blocked, too deep). */
    @Nullable
    private Vec3 findLanding(Vec3 post) {
        return findLandingColumn(post);
    }

    /** Idle landing search: tries {@code post} first, then 4 nearby horizontal offsets if the direct column was blocked (not over fluid). */
    @Nullable
    private Vec3 findIdleLanding(Vec3 post) {
        Vec3 direct = findLandingColumn(post);
        if (direct != null) return direct;
        // Do not step off if directly above water/lava
        Level level = level();
        BlockPos start = BlockPos.containing(post);
        for (int dy = 0; dy <= 8; dy++) {
            BlockPos below = start.below(dy + 1);
            if (!level.isLoaded(below)) break;
            if (!level.getFluidState(below).isEmpty()) return null;
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) break;
        }
        for (double[] off : new double[][]{{1.2, 0}, {-1.2, 0}, {0, 1.2}, {0, -1.2}}) {
            Vec3 alt = findLandingColumn(post.add(off[0], 0, off[1]));
            if (alt != null) return alt;
        }
        return null;
    }

    @Nullable
    private Vec3 findLandingColumn(Vec3 post) {
        Level level = level();
        BlockPos start = BlockPos.containing(post);
        for (int dy = 0; dy <= 8; dy++) {
            BlockPos feet = start.below(dy), below = feet.below();
            if (!level.isLoaded(below) || !free(level, feet) || !free(level, feet.above())) return null;
            var floor = level.getBlockState(below).getCollisionShape(level, below);
            if (!floor.isEmpty()) {
                double top = below.getY() + floor.max(net.minecraft.core.Direction.Axis.Y);
                return top > feet.getY() + 0.01 ? null : new Vec3(post.x, top, post.z);
            }
            if (!level.getFluidState(below).isEmpty()) return null;
        }
        return null;
    }

    private static boolean free(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }

    private void touchDown() {
        if (landSpot != null) setPos(landSpot.x, landSpot.y, landSpot.z);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_LANDED, true);
        if (level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.05, getZ(), 6, 0.25, 0.02, 0.25, 0.02);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 0.5F, 0.8F);
        }
    }

    private void holdLanded(ServerPlayer player) {
        setDeltaMovement(Vec3.ZERO);
        // 0.1.11.323 (B3): it watches its sector (it faced the way the owner looks); head level unless it watches a threat
        watch(player, WingmanPoise.TURN_LANDED);
    }

    private void takeOff() {
        liftAt = -1;
        entityData.set(DATA_BRACE, false);
        entityData.set(DATA_LANDED, false);
        landSpot = null;
        landPost = null;
        quietTicks = 0;
        if (!ground()) setDeltaMovement(getDeltaMovement().add(0, WingmanPoise.LIFT_SPEED, 0));   // 0.1.11.226: on foot it just walks on; 0.1.11.323: a firmer lift
    }

    private void upkeep(ServerLevel world, @Nullable ServerPlayer player) {
        // 0.1.10.5: count the nominal EU that is covered. Energy Saving makes a piece pay less EU
        // for the same share; before, the saved EU counted as unpaid (the Armory paid it again, or
        // the Wingman flew home for low power).
        long base = Math.round(WingmanConfig.upkeepEuPerSecond() * modules.upkeep());   // 0.1.11.312 (P6)
        // Landed standby mode: thrusters off, only 25% base upkeep and zero speed cost
        if (landed() && base > 0) base = Math.max(1, base / 4);
        // 0.1.11.50 (decision three B): the escort speed above cruise flown since the last upkeep is paid with it
        long speed = landed() ? 0 : (long) Math.ceil(speedDue);
        speedDue = 0;
        if (base <= 0) { lowPowerSeconds = 0; speedStarved = false; return; }
        long due = base + speed;
        var api = MioIcifAPI.instance().getItemAPI();
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = getItemBySlot(s);
            if (piece.isEmpty() || !api.isElectricArmor(piece) || SuitEnergyPool.available(this, piece) <= 0) continue;
            due -= SuitEnergyPool.payPart(this, piece, due);
            if (due <= 0) break;
        }
        // 0.1.11.41 (decision 1 C): the reserve charged at deployment pays next, so a Wingman flies on away from a loaded Armory
        if (due > 0 && reserve > 0) {
            long take = Math.min(reserve, due);
            reserve -= take;
            due -= take;
        }
        armoryPaid = false;
        if (due > 0) {
            mio_icif_armory home = loadedArmory(world);
            var payment = home == null ? null : home.getEnergyStorageInternal().scexReserveInternal(due);
            if (payment != null) { payment.commit(); due = 0; armoryPaid = true; }
            else if (home != null && due > speed) {
                // 0.1.11.50: the Armory cannot pay the escort speed too: it pays the upkeep alone (the Wingman slows to cruise)
                var upkeepOnly = home.getEnergyStorageInternal().scexReserveInternal(due - speed);
                if (upkeepOnly != null) { upkeepOnly.commit(); due = speed; armoryPaid = true; }
            }
        }
        boolean starvedBefore = speedStarved;
        speedStarved = due > 0;   // what is left unpaid: no escort speed above cruise until a full payment
        if (speedStarved && !starvedBefore && speed > 0) WingmanCallouts.say(this, WingmanCallouts.Kind.SPEED_STARVED);
        // 0.1.11.58 (P6): the reserve is down to its last minute (once until it is refilled)
        if (reserve > 0 && reserve < base * 60) {
            if (!toldReserveLow) toldReserveLow = WingmanCallouts.say(this, WingmanCallouts.Kind.RESERVE_LOW);
        } else if (reserve >= base * 60) toldReserveLow = false;
        warnEndurance();   // 0.1.11.312 (P13)
        if (due <= speed) { lowPowerSeconds = 0; return; }   // only the speed went unpaid: the upkeep itself is covered
        if (++lowPowerSeconds >= WingmanConfig.lowPowerSeconds() && !departingSet) {
            WingmanCallouts.say(this, WingmanCallouts.Kind.LOW_POWER);
            leaveAfterFight(player == null ? null : Component.translatable("message.mio_icif.wingman.low_power", label()));
        }
    }

    // ---- 0.1.11.312 (Wingman audit P13): warned before it goes, and it finishes its fight first

    /** Seconds of flight left at which it says so (once each until it has more again). */
    public static final int POWER_WARN = 60, POWER_LAST = 15, POWER_RESET = 90;
    /** Health it needs to finish its fight before it goes home, and the longest it stays for it (ticks). */
    public static final float FINISH_HEALTH = 0.5F;
    public static final int FINISH_TICKS = 300;

    private boolean toldPower60, toldPower15;
    /** The message of a return put off until the fight is over, or null; the tick it goes anyway. */
    @Nullable private Component departing;
    private boolean departingSet;
    private int departBy;

    /** Once a second (upkeep): the flight time left is called at a minute and at 15 seconds. */
    private void warnEndurance() {
        int e = enduranceSeconds();
        if (e < 0) return;
        if (e > POWER_RESET) { toldPower60 = false; toldPower15 = false; return; }
        if (e <= POWER_LAST && !toldPower15) {
            toldPower15 = toldPower60 = WingmanCallouts.say(this, WingmanCallouts.Kind.POWER_15, e);
        } else if (e <= POWER_WARN && !toldPower60) {
            toldPower60 = WingmanCallouts.say(this, WingmanCallouts.Kind.POWER_60, e);
        }
    }

    /** Goes home now, or (healthy, in a fight) after this fight: at most {@link #FINISH_TICKS} ticks later. */
    private void leaveAfterFight(@Nullable Component message) {
        if (state() != ACTIVE) return;
        if (target != null && target.isAlive() && getHealth() >= getMaxHealth() * FINISH_HEALTH && order == WingmanOrder.NONE) {
            departing = message;
            departingSet = true;
            departBy = tickCount + FINISH_TICKS;
            WingmanCallouts.say(this, WingmanCallouts.Kind.FINISHING, target.getName());
            return;
        }
        startReturn(message);
    }

    /** Every tick while a return is put off: it goes when the fight is over, it is hurt, or the time is up. */
    private void tickDeparture() {
        if (!departingSet) return;
        if (state() != ACTIVE) { departingSet = false; departing = null; return; }
        if (target == null || !target.isAlive() || getHealth() < getMaxHealth() * FINISH_HEALTH || tickCount >= departBy) {
            Component m = departing;
            departingSet = false;
            departing = null;
            startReturn(m);
        }
    }

    /** True while it finishes a fight before going home. */
    public boolean departing() { return departingSet; }

    /** 0.1.11.41: EU of the upkeep reserve left. */
    public long reserve() { return reserve; }

    /** 0.1.11.41: sets the upkeep reserve (deployment, tests). */
    void setReserve(long eu) { reserve = Math.max(0, eu); }

    /** EU stored in the electric pieces of the suit (0 without). */
    long suitStored() {
        var api = MioIcifAPI.instance().getItemAPI();
        long stored = 0;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = getItemBySlot(s);
            if (!piece.isEmpty() && api.isElectricArmor(piece)) stored += Math.max(0, api.getElectricArmorStored(piece));
        }
        return stored;
    }

    /** {@link #enduranceSeconds()}: no upkeep (free flight). */
    public static final int ENDURANCE_FREE = -1;
    /** {@link #enduranceSeconds()}: suit and reserve are empty and the Armory pays (it flies as long as the Armory has energy). */
    public static final int ENDURANCE_ARMORY = -2;

    /**
     * 0.1.11.41: seconds of flight the suit charge and the reserve pay for (Energy Saving makes it a little longer), or
     * {@link #ENDURANCE_FREE} / {@link #ENDURANCE_ARMORY}.
     */
    public int enduranceSeconds() {
        if (WingmanConfig.upkeepEuPerSecond() <= 0) return ENDURANCE_FREE;
        long upkeep = Math.max(1, Math.round(WingmanConfig.upkeepEuPerSecond() * modules.upkeep()));
        long own = suitStored() + reserve;
        if (own < upkeep && armoryPaid) return ENDURANCE_ARMORY;
        return (int) Math.min(Integer.MAX_VALUE, own / upkeep);
    }

    /** The Armory of this Wingman when its chunk is loaded (no chunk load), else null. */
    @Nullable
    private mio_icif_armory loadedArmory(ServerLevel world) {
        if (armory == null) return null;
        ServerLevel level = world.getServer().getLevel(armory.dimension());
        if (level == null || !level.isLoaded(armory.pos())) return null;
        // 0.1.11.307 (audit S4): only its owner's Armory
        return level.getBlockEntity(armory.pos()) instanceof mio_icif_armory a && owner != null && owner.equals(a.owner()) ? a : null;
    }

    // ---- the ground form (0.1.11.226, cave overhaul G3, decisions two B and three A)
    //
    // In a low place (floor to ceiling at most GROUND_SPAN_IN blocks), or in a room with the target standing on the floor,
    // the Wingman sets down and goes on foot: gravity, a walk or a run (a step of one block is climbed by the step height),
    // a jump or a thruster hop up to a higher waypoint, a thruster skate instead of the boost, retreats along the floor and
    // firing stations on the floor. It flies again when the place opens up (above GROUND_SPAN_OUT), when the owner flies fast,
    // or when its target is in the air; the switch waits GROUND_VOTE ticks either way so it does not flicker.

    /** Floor-to-ceiling heights (blocks) under which the Wingman goes on foot, and above which it flies again. */
    static final double GROUND_SPAN_IN = 6.0, GROUND_SPAN_OUT = 8.5;
    /** Ticks a reason to switch must last. */
    static final int GROUND_VOTE = 8;
    /** Walk and run speeds (blocks per tick; 4.4 and 7 m/s) and the acceleration on foot. */
    static final double GROUND_WALK = 0.22, GROUND_RUN = 0.35, GROUND_ACCEL = 0.12, GRAVITY = 0.08;
    /** 0.1.11.324 (C2): the change of speed per tick on foot out of a fight (a walk is reached in about 4 ticks). */
    static final double GROUND_ACCEL_ESCORT = 0.06;
    /** The thruster skate (12 m/s) that closes in on a target farther than {@link #SKATE_FROM} blocks, on foot. */
    static final double GROUND_SKATE = 0.6, SKATE_FROM = 8;
    /** Owner speed (blocks per tick) at which the Wingman takes to the air to keep up. */
    static final double GROUND_OWNER_FAST = 0.33;   // 0.1.11.319 (R5): was 0.6, above its running speed (0.35): it fell behind
    /**
     * 0.1.11.322 (S10): the switch counts the owner's horizontal speed (a sprint-jump's rise counted before) with a margin:
     * on foot it takes off above {@link #GROUND_OWNER_FAST} + 0.03, in the air it sets down only below 0.26.
     */
    static final double GROUND_OWNER_SLOW = 0.26;
    /** 0.1.11.322 (S2): gap to its place (blocks) above which it runs, and under which it walks again. */
    static final double FOOT_RUN_AT = 3.5, FOOT_WALK_AT = 2.0;
    /** 0.1.11.322 (S12): the last bit of the way on foot it covers at this pace, then stands (it crept with sliding feet). */
    static final double FOOT_ARRIVE = 0.1, FOOT_STAND = 0.2;
    private boolean footRunning;
    /** 0.1.11.322 (S2): the owner's horizontal velocity carried by this tick's steer on foot (zero outside the follow). */
    private Vec3 footCarry = Vec3.ZERO;
    /** Ticks standing still at its place before it settles (landed: the low-power standby). */
    static final int GROUND_SETTLE = 10;
    /** Step height on foot (one block and a little). */
    static final double GROUND_STEP = 1.05;
    private static final net.minecraft.resources.ResourceLocation GROUND_STEP_ID = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.miophas.singularity_iteration.common.Singularity_Iteration.MOD_ID, "wingman_ground_step");
    private int groundVote, hopCooldown;

    /** 0.1.11.227 (G3b, decision three A): the stance of the command wheel: automatic, always in the air, or on foot. Saved. */
    public static final byte STANCE_AUTO = 0, STANCE_AIR = 1, STANCE_GROUND = 2;
    private byte stance = STANCE_AUTO;

    public byte stance() { return stance; }

    public void setStance(byte s) { stance = s < STANCE_AUTO || s > STANCE_GROUND ? STANCE_AUTO : s; groundVote = 0; }

    /** 0.1.11.226 (G3): true while the Wingman goes on foot. */
    public boolean ground() { return entityData.get(DATA_GROUND); }
    /** 0.1.11.322 (C10): in the ground form and on the floor (no hover rings, hum or flight tilt). */
    public boolean onFoot() { return ground() && onGround(); }

    /** 0.1.11.226: the hop counter (bit 0: the last hop used the thrusters), for the animations. */
    public int hops() { return entityData.get(DATA_HOPS); }

    void setGround(boolean on) {
        if (on == ground()) return;
        entityData.set(DATA_GROUND, on);
        groundVote = 0;
        nav.reset();
        stuck.reset();
        var step = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
        if (step != null) {
            step.removeModifier(GROUND_STEP_ID);
            if (on) step.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(GROUND_STEP_ID,
                GROUND_STEP - step.getBaseValue(), net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
        if (!on && !landed()) setDeltaMovement(getDeltaMovement().add(0, 0.22, 0));   // back into the air
    }

    /** Decides each tick between flight and the ground form (decision three A: automatic). */
    private void updateGround(ServerPlayer player) {
        WingmanSpace.Room room = WingmanSpace.of(this);
        // 0.1.11.319 (R2, R5): in water it swims up into flight (on foot it sank and walked the bottom)
        double pace = ownerVelocity.horizontalDistance();
        boolean ownerFast = player.isFallFlying() || isInWater() || ownerVelocity.y < -0.5
            || pace > (ground() ? GROUND_OWNER_FAST + 0.03 : GROUND_OWNER_SLOW);
        boolean targetUp = target != null && target.isAlive() && !standsOnFloor(target);
        boolean low = room.kind().confined() && room.span() <= GROUND_SPAN_IN;
        boolean roomFight = room.kind().confined() && target != null && target.isAlive() && standsOnFloor(target);
        boolean open = !room.kind().confined() || room.span() > GROUND_SPAN_OUT && !roomFight;
        boolean want = ground() ? !(open || ownerFast || targetUp) : (low || roomFight) && !ownerFast && !targetUp;
        if (stance == STANCE_AUTO && !WingmanConfig.groundForm()) want = false;   // 0.1.11.228: the config turns the automatic ground form off
        // 0.1.11.227 (G3b): the wheel's stance: always in the air, or on foot (unless the owner flies off fast)
        if (stance == STANCE_AIR) want = false;
        else if (stance == STANCE_GROUND) want = !ownerFast;
        if (want == ground()) { groundVote = 0; return; }
        if (++groundVote >= GROUND_VOTE) setGround(want);
    }

    /** One tick of gravity on foot (the Wingman has no vanilla gravity: its travel only moves it by its velocity). */
    private void groundPhysics() {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x, Math.max(-2.0, (v.y - GRAVITY) * 0.98), v.z);
    }

    /** The place on the floor under {@code post} (the formation place is at shoulder height), or at the owner's feet level. */
    private Vec3 groundPost(Vec3 post, @Nullable ServerPlayer player) {
        // a post inside a block (an order point under a low ceiling): down to the first place with room for the body
        BlockPos at = BlockPos.containing(post.x, post.y + 0.5, post.z);
        for (int i = 0; i < 8 && !(free(level(), at) && free(level(), at.above())); i++) at = at.below();
        Vec3 floor = findLandingColumn(new Vec3(post.x, Math.min(post.y + 0.5, at.getY() + 0.5), post.z));
        if (floor != null) return floor;
        return new Vec3(post.x, player != null ? Math.min(post.y, player.getY()) : post.y, post.z);
    }

    private void touchDownOnFoot(ServerPlayer player, Vec3 post, boolean anchored) {
        // 0.1.11.322 (escort audit S1): where it settled and where the owner stood, as a landing from the air keeps them; without
        // them the next tick's stay check failed and it took off again (a land and take-off flicker every 11 ticks)
        landPost = post;
        landOwner = player.position();
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_LANDED, true);
        holdLanded(player);
    }

    /**
     * The steer on foot: the horizontal velocity to {@code goal} at a walk (a run in a fight or when far), the vertical one
     * left to gravity; a waypoint above the feet, near, is reached with a jump (up to 1.3 blocks) or a thruster hop (higher),
     * and in a shaft the thrusters lift the Wingman on while the way goes up. A target farther than {@link #SKATE_FROM} blocks
     * is closed in on with the thruster skate ({@link #GROUND_SKATE}), then it runs.
     */
    private void steerOnFoot(Vec3 goal, double speed, @Nullable ServerPlayer player, double left) {
        speed *= modules.footSpeed();   // 0.1.11.312 (P6): gecko setae
        Vec3 to = goal.subtract(position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        double dist = flat.length();
        double far = Math.max(left, dist);
        double top = target != null && speed >= COMBAT - 1.0E-3 && far > SKATE_FROM ? GROUND_SKATE
            : speed >= COMBAT - 1.0E-3 || far > 6 ? GROUND_RUN : GROUND_WALK;
        double brake = Math.max(left, dist);
        double pace = left >= 0 ? 0 : footCarry.length();   // along a path it follows the path, not the owner's pace
        if (left >= 0) footCarry = Vec3.ZERO;
        // 0.1.11.322 (S12): the last bit at a walking pace, then it stands (no creep below the walk on sliding feet)
        double fix = brake < FOOT_STAND && pace < 0.05 ? 0 : Math.min(brake, Math.max(FOOT_ARRIVE, Math.min(top, brake * 0.3)));
        Vec3 want = dist < 1.0E-3 ? footCarry : footCarry.add(flat.scale(fix / dist));
        // 0.1.11.322 (S2): with the owner's pace it may go as fast as that pace and a little more, up to the run
        double limit = Math.max(top, Math.min(GROUND_RUN * modules.footSpeed(), pace * 1.2 + 0.08));
        if (want.length() > limit) want = want.scale(limit / want.length());
        Vec3 push = separation();
        want = want.add(push.x, 0, push.z);
        // 0.1.11.316 (N1): no step into lava or fire, nor off a drop the goal is not down at (the stall then finds a path)
        if (onGround() && edgeAhead(want, to.y)) want = Vec3.ZERO;
        Vec3 v = getDeltaMovement();
        double ax = want.x - v.x, az = want.z - v.z, a = Math.sqrt(ax * ax + az * az);
        // 0.1.11.324 (escort C2): a calm escort (no target for 2 s) pushes off and plants over a few steps; a fight, and the
        // moments between two targets, keep the quick feet
        double grip = getTarget() == null && quietTicks > 40 ? GROUND_ACCEL_ESCORT : GROUND_ACCEL;
        if (a > grip) { ax *= grip / a; az *= grip / a; }
        double vy = v.y;
        // a waypoint's height is where the way goes; a plain goal (a target, a post) counts by the floor under it
        double rise = left >= 0 ? to.y : groundPost(goal, null).y - getY();
        if (onGround() && hopCooldown == 0 && (rise > 1.2 && dist < 2.5 || horizontalCollision && rise > 0.6)) vy = hop(rise);
        else if (!onGround() && rise > 0.4 && dist < 2.5 && vy < 0.2) {
            // a shaft or a ledge out of a jump's reach: the thrusters carry it on up
            vy = Math.max(vy, 0.42);
            if (hopCooldown == 0) hopped(true);
        }
        Vec3 nv = new Vec3(v.x + ax, vy, v.z + az);
        setDeltaMovement(nv);
        faceFlight(new Vec3(nv.x, 0, nv.z), player);
    }

    /** 0.1.11.316 (N1): blocks of drop ahead a Wingman on foot does not walk off unless its goal is that far down. */
    static final double EDGE_DROP = 3.0;

    /**
     * 0.1.11.316 (N1): true when the step ahead along {@code want} leads into lava, fire or another hazard, or off an edge of
     * more than {@link #EDGE_DROP} blocks while the goal is not as far down ({@code rise}: the goal's height above the feet).
     */
    private boolean edgeAhead(Vec3 want, double rise) {
        double flat = Math.sqrt(want.x * want.x + want.z * want.z);
        if (flat < 1.0E-3) return false;
        Vec3 ahead = position().add(want.x / flat * 0.7, 0, want.z / flat * 0.7);
        BlockPos at = BlockPos.containing(ahead.x, ahead.y + 1.0E-3, ahead.z);
        for (int dy = -1; dy <= 1; dy++) if (WingmanPathing.dangerous(level().getBlockState(at.above(dy)))) return true;
        double drop = WingmanSpace.floorGap(level(), ahead);
        if (drop > EDGE_DROP && rise > -drop + 1.0) return true;
        // what it would land on
        if (drop > 0.5) {
            BlockPos below = BlockPos.containing(ahead.x, ahead.y - drop - 0.5, ahead.z);
            if (WingmanPathing.dangerous(level().getBlockState(below)) || WingmanPathing.dangerous(level().getBlockState(below.above()))) return true;
        }
        return false;
    }

    /** The upward speed of a jump or a thruster hop to {@code rise} blocks above the feet (and the sound, the counter). */
    private double hop(double rise) {
        double h = Mth.clamp(rise + 0.5, 1.0, 7.5);
        boolean thrust = rise > 1.3;
        hopped(thrust);
        return Math.sqrt(2 * GRAVITY * h) * 1.08;
    }

    private void hopped(boolean thrust) {
        hopCooldown = 10;
        entityData.set(DATA_HOPS, ((entityData.get(DATA_HOPS) >> 1) + 1 << 1) | (thrust ? 1 : 0));
        if (thrust) {
            level().playSound(null, getX(), getY(), getZ(), mio_icif_sounds.WINGMAN_BOOST.get(), SoundSource.NEUTRAL, 0.6F, 1.15F);
            if (level() instanceof ServerLevel world) world.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.05, getZ(), 6, 0.2, 0.02, 0.2, 0.03);
        }
    }

    // ---- modes
    private void tickOffensive(ServerPlayer player) {
        // 0.1.11.305 (A2): the guard of the squad stays by the owner as an escort does
        if (role == WingmanRole.GUARD && level() instanceof ServerLevel world) { tickEscort(world, player); return; }
        double leash = WingmanBoss.leash(player);   // 0.1.11.311 (P9): longer in a boss fight
        if (holdFire) { target = null; idle(formation(player), player, false); return; }   // 0.1.11.310 (audit P4): cease fire
        LivingEntity focus = ownerFocus(player);
        if (focus != null) {                                           // the owner's new target first, at once
            LivingEntity mine = relayTarget(focus, player, leash);     // 0.1.11.303 (A1): at most two blades on it
            if (mine != target) target = mine;
        } else if (due(5) || lost(target, player, leash)) {
            // 0.1.9.1: threat scoring (owner's call, fusing creepers, attackers, hunters, focus fire)
            target = WingmanTactics.select(this, player, player.position(), WingmanConfig.scanRange() * scanFactor(), valid(target, player, leash) ? target : null,
                e -> valid(e, player, leash));
        }
        if (target != null) engage(target, player);
        else idle(formation(player), player, false);
    }

    private void tickDispersal(ServerPlayer player) {
        double angle = Math.toRadians(player.getYRot()) + slot * (Math.PI * 2 / slotCount);
        Vec3 station = player.position().add(-Math.sin(angle) * 10, 3.5, Math.cos(angle) * 10);
        double leash = WingmanBoss.leash(player);   // 0.1.11.311 (P9): longer in a boss fight
        if (holdFire) { target = null; idle(station, player, false); return; }   // 0.1.11.310: cease fire
        if (due(10) || lost(target, player, leash)) {
            target = WingmanTactics.select(this, player, station, 14, valid(target, player, leash) ? target : null, e -> valid(e, player, leash));
            // decoy: the mobs near the station that hunt the owner turn to this Wingman
            for (Mob mob : level().getEntitiesOfClass(Mob.class, new AABB(station, station).inflate(12),
                    m -> m instanceof Enemy && m.getTarget() == player)) mob.setTarget(this);
        }
        if (target != null) engage(target, player);
        else idle(station, player, false);
    }

    private void tickEscort(ServerLevel world, ServerPlayer player) {
        // Point-defense laser intercept: shoots down projectiles flying at the owner within intercept radius
        Projectile threat = deflectCooldown > 0 || interceptCharge < 1 ? null : nearestThreat(player);   // 0.1.11.304 (C4): the charge
        if (threat != null) {
            double radius = WingmanSuitSynergy.interceptRadius(this);
            faceSmooth(threat.position(), 60);
            if (distanceToSqr(threat) <= radius * radius) {
                Vec3 from = getEyePosition();
                Vec3 to = threat.position();
                for (int i = 1; i <= 5; i++) {
                    Vec3 p = from.lerp(to, i / 5.0);
                    world.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.04, 0.04, 0.04, 0.02);
                }
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 10, 0.15, 0.15, 0.15, 0.2);
                world.playSound(null, to.x, to.y, to.z, SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.8F, 1.3F);
                threat.discard();
                interceptCharge -= 1;   // 0.1.11.304 (C4)
                interceptRest = 0;
                act(WingmanStrikes.Action.INTERCEPT);   // 0.1.11.229: the arm snaps up at it
                WingmanCallouts.say(this, WingmanCallouts.Kind.INTERCEPT);
                deflectCooldown = WingmanSuitSynergy.interceptCooldown(this);
            } else {
                steer(threat.position(), COMBAT * 1.3, player);
            }
            return;
        }
        if (holdFire) target = null;   // 0.1.11.310: cease fire (projectiles at the owner are still shot down)
        else if (due(5) || lost(target, player, 10)) {
            // 0.1.9.1: escort scores only the threats at the owner (attackers, hunters, creepers within 10 blocks)
            target = WingmanTactics.select(this, player, player.position(), 10, valid(target, player, 10) ? target : null,
                e -> valid(e, player, 10) && (e instanceof Mob m && (m.getTarget() == player || m.getTarget() == this)   // 0.1.11.307 (C2)
                    || e == player.getLastHurtByMob()
                    || e instanceof net.minecraft.world.entity.monster.Creeper && e.distanceTo(player) < 7));
            // 0.1.8.4: body-block a hostile that closes in on the owner, even before it strikes
            if (target == null) target = hunterOf(player, 6 * modules.hunt());   // 0.1.11.312 (P6): threat sensor
        }
        if (target != null) engage(target, player);
        else idle(formation(player), player, false);
    }

    // ---- remote piloting (0.1.11.60, gaze and Iron Man phase P8; WingmanPilot keeps the link)

    /** Pilot speeds (blocks per tick) and acceleration; ticks between two cuts of a blade or a melee weapon at the least. */
    static final double PILOT_SPEED = 0.8, PILOT_SPRINT = 1.6, PILOT_ACCEL = 0.22;
    @Nullable private UUID pilot;
    private WingmanPilot.Input pilotInput = new WingmanPilot.Input(0, 0, 0, false, 0, 0, false, false);
    private boolean pilotAttackHeld;

    /** 0.1.11.60: the owner flying this Wingman (null: its own AI). */
    @Nullable public UUID pilot() { return pilot; }

    void setPilot(@Nullable UUID who) {
        pilot = who;
        target = null;
        clearOrder();
        pilotInput = new WingmanPilot.Input(0, 0, 0, false, facing(), getXRot(), false, false);
    }

    void pilotInput(WingmanPilot.Input input) { pilotInput = input; }

    /** One tick flown by the owner: look, move along the look, attack, boost. */
    private void tickPiloted() {
        WingmanPilot.Input in = pilotInput;
        setYaw(in.yaw());
        setXRot(in.pitch());
        Vec3 look = Vec3.directionFromRotation(in.pitch(), in.yaw());
        double yaw = Math.toRadians(in.yaw());
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 want = look.scale(in.forward()).add(right.scale(in.strafe())).add(0, in.vertical(), 0);
        if (want.lengthSqr() > 1.0E-4) want = want.normalize().scale(in.sprint() ? PILOT_SPRINT : PILOT_SPEED);
        setDeltaMovement(WingmanFlight.accelerate(getDeltaMovement(), want, PILOT_ACCEL));
        if (horizontalCollision) setDeltaMovement(getDeltaMovement().add(0, 0.2, 0));
        if (in.use() && boostCooldown == 0) boost(look);
        boolean pressed = in.attack() && !pilotAttackHeld;
        pilotAttackHeld = in.attack();
        if (in.attack()) pilotAttack(look, pressed);
    }

    /** The creature in the crosshair within {@code range}, or null. */
    @Nullable
    private LivingEntity aimed(Vec3 look, double range) {
        Vec3 eye = getEyePosition(), end = eye.add(look.scale(range));
        var hit = ProjectileUtil.getEntityHitResult(level(), this, eye, end, getBoundingBox().expandTowards(look.scale(range)).inflate(1),
            e -> e instanceof LivingEntity l && l.isAlive() && !(e instanceof WingmanEntity) && !WingmanFriendly.spares(owner, l));   // 0.1.11.307 (S8)
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    /** Attack along the look: a shot, a blade input (on each press) or a melee strike. */
    private void pilotAttack(Vec3 look, boolean pressed) {
        if (attackCooldown > 0) return;
        ItemStack weapon = getMainHandItem();
        switch (weaponKind()) {
            case RANGED -> {
                Vec3 muzzle = getEyePosition().add(look.scale(0.6));
                int cooldown = fire(weapon, look.scale(20), null);
                if (cooldown >= 0) {
                    entityData.set(DATA_SHOTS, entityData.get(DATA_SHOTS) + 1);
                    attackCooldown = Math.max(2, cooldown);
                    entityData.set(DATA_FIRE_CD, attackCooldown);
                    wear(weapon, EquipmentSlot.MAINHAND, 1);
                } else {
                    attackCooldown = 10;
                    tellEmpty(weapon);
                }
            }
            case BLADE -> {
                if (!pressed) return;   // each click is one input, as for a player (the combo windows decide)
                if (SlashBladeCombat.attack(this, aimed(look, 4.5)) != null) slash(SLASH_COMBO);
                attackCooldown = 2;
            }
            default -> {
                LivingEntity hit = aimed(look, 3.5);
                swing(InteractionHand.MAIN_HAND);
                if (hit != null) meleeImpact(hit, doHurtTarget(hit));
                else meleeImpact(null, false);
                attackCooldown = Mth.ceil(20.0 / Math.max(0.5, getAttributeValue(Attributes.ATTACK_SPEED)));
            }
        }
    }

    // ---- the Clean Slate protocol (0.1.11.59, gaze and Iron Man phase P7; WingmanCleanSlate)

    /** Ticks left until this Wingman bursts (-1: none). */
    private int cleanSlate = -1;

    @Nullable private Vec3 slateSlot, slateCentre;

    /** 0.1.11.59: climb for {@code ticks}, then burst into a firework; the suit goes home. */
    void cleanSlate(int ticks) { cleanSlate(ticks, null, null); }

    /** 0.1.11.64: climb to {@code slot} in the ring about {@code centre}, burst after {@code ticks}; the suit goes home. */
    void cleanSlate(int ticks, @Nullable Vec3 slot, @Nullable Vec3 centre) {
        if (swapPhase != SWAP_NONE) flushSwap();
        rescue = WingmanRescue.Danger.NONE;
        clearOrder();
        target = null;
        slateSlot = slot;
        slateCentre = centre;
        cleanSlate = Math.max(1, ticks);
    }

    /** 0.1.11.59: true while this Wingman climbs for the Clean Slate protocol. */
    public boolean cleaningSlate() { return cleanSlate >= 0; }

    private void tickCleanSlate() {
        Vec3 v = getDeltaMovement();
        if (slateSlot != null) {
            // 0.1.11.64: into the ring, then hold there facing its centre
            Vec3 to = slateSlot.subtract(position());
            Vec3 want = to.scale(0.25);
            if (want.length() > 1.6) want = want.normalize().scale(1.6);
            setDeltaMovement(WingmanFlight.accelerate(v, want, 0.4));
            if (slateCentre != null && to.lengthSqr() < 4) face(slateCentre);
        } else {
            // straight up, faster and faster, the boot thrusters roaring
            setDeltaMovement(v.x * 0.8, Math.min(1.4, Math.max(0.2, v.y) + 0.08), v.z * 0.8);
            setXRot(-60);
        }
        if (--cleanSlate > 0) return;
        if (level() instanceof ServerLevel world) {
            Vec3 at = position().add(0, 1.0, 0);
            var burst = new WingmanCleanSlate.Burst(at, WingmanCleanSlate.burst(WingmanCleanSlate.colours(
                List.of(getItemBySlot(EquipmentSlot.CHEST), getItemBySlot(EquipmentSlot.HEAD), getItemBySlot(EquipmentSlot.LEGS), getItemBySlot(EquipmentSlot.FEET)))));
            for (ServerPlayer p : world.players())   // only clients with the channel (a vanilla client or a test player has none)
                if (p.distanceToSqr(at) < 256 * 256 && p.connection != null && p.connection.hasChannel(WingmanCleanSlate.Burst.TYPE))
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, burst);
            // 0.1.11.64: a deep blast under the crack; the pieces fly home in straight lines (copies: the items go by secure())
            world.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 6.0F, 0.5F);
            world.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, SoundSource.NEUTRAL, 6.0F, 0.8F);
            Vec3 home = ArmoryPieceEntity.homeTarget(world, armory, at);
            for (ArmoryPiece p : ArmoryPiece.VALUES) {
                ItemStack stack = getItemBySlot(p.slot);
                if (stack.isEmpty()) continue;
                Vec3 from = ArmoryFlight.dockPoint(this, 1.0F, p);
                int ticks = Math.max(14, Math.min(60, (int) (from.distanceTo(home) / 1.6)));
                world.addFreshEntity(ArmoryPieceEntity.straight(world, this, stack.copy(), p, from, home, ticks));
            }
        }
        cleanSlate = -1;
        secure();     // the suit goes home (the Armory, else the owner's inventory)
        discard();
    }

    // ---- emergency rescue (0.1.11.56, gaze and Iron Man phase P4; WingmanRescue picks the Wingman)

    /** Ticks a falling owner is held after the catch, and the most ticks a rescue flight lasts. */
    static final int CATCH_HOLD = 10, RESCUE_TICKS = 100;
    /** Distance at which the owner is caught. */
    static final double CATCH_REACH = 1.8;
    private WingmanRescue.Danger rescue = WingmanRescue.Danger.NONE;
    private int rescueTicks, holdTicks;
    private long lastRescue = Long.MIN_VALUE / 2;

    /** 0.1.11.56: true while this Wingman flies a rescue. */
    public boolean rescuing() { return rescue != WingmanRescue.Danger.NONE; }

    /** 0.1.11.56: true when this Wingman can be sent on a rescue for {@code danger} now. */
    boolean canRescue(long now, WingmanRescue.Danger danger) {
        if (state() != ACTIVE || secured || rescuing() || swapPhase != SWAP_NONE || now - lastRescue < WingmanRescue.COOLDOWN) return false;
        return danger != WingmanRescue.Danger.LOW_HEALTH || armourPieces() >= 2;   // near death it brings a suit
    }

    private int armourPieces() {
        int n = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) if (p.isArmor() && !getItemBySlot(p.slot).isEmpty()) n++;
        return n;
    }

    /** 0.1.11.56: starts a rescue of the owner. */
    void startRescue(WingmanRescue.Danger danger, ServerPlayer player) {
        lastRescue = level().getGameTime();
        clearOrder();
        deathGuard = false;
        target = null;
        if (danger == WingmanRescue.Danger.LOW_HEALTH) {
            // near death: the suit comes to the owner at once
            if (suitUp(player) == null) WingmanCallouts.say(this, WingmanCallouts.Kind.RESCUE_SUIT);
            return;
        }
        rescue = danger;
        rescueTicks = 0;
        holdTicks = 0;
        level().playSound(null, getX(), getY(), getZ(), mio_icif_sounds.WINGMAN_BOOST.get(), SoundSource.NEUTRAL, 1.0F, 0.8F);
    }

    /** One tick of a fall rescue: race to the owner, catch them, hold them, then swap suits when they wear less armour. */
    private void tickRescue(@Nullable ServerPlayer player, boolean ownerHere) {
        if (!ownerHere || ++rescueTicks > RESCUE_TICKS || holdTicks == 0 && player.onGround()) { rescue = WingmanRescue.Danger.NONE; return; }
        face(player.getEyePosition());
        Vec3 pv = player.getDeltaMovement();
        if (holdTicks == 0) {
            Vec3 to = player.position().add(pv).add(0, -0.4, 0).subtract(position());
            double cap = Math.max(3.0, pv.length() + 1.5);
            Vec3 want = pv.add(to.scale(0.6));
            if (want.length() > cap) want = want.normalize().scale(cap);
            setDeltaMovement(WingmanFlight.accelerate(getDeltaMovement(), want, 0.9));
            if (distanceTo(player) <= CATCH_REACH) {
                holdTicks = CATCH_HOLD;
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 100, 0, false, false, true));
                WingmanCallouts.say(this, WingmanCallouts.Kind.CAUGHT);
                level().playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.ARMORY_SEAL.get(), SoundSource.PLAYERS, 1.0F, 0.8F);
                holdOwner(player);
            }
            return;
        }
        holdOwner(player);
        if (--holdTicks > 0) return;
        rescue = WingmanRescue.Danger.NONE;
        // caught: the owner gets the suit when they wear less armour than the Wingman
        if (WingmanRescue.armourPieces(player) < armourPieces() && armourPieces() >= 2 && suitUp(player) == null)
            WingmanCallouts.say(this, WingmanCallouts.Kind.RESCUE_SUIT);
    }

    /** Holds the caught owner: no fall, no fall distance; the Wingman under them. */
    private void holdOwner(ServerPlayer player) {
        player.setDeltaMovement(player.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, 0.02, 0));
        player.hurtMarked = true;
        player.resetFallDistance();
        Vec3 under = player.position().add(0, -1.2, 0).subtract(position());
        setDeltaMovement(under.scale(0.5));
    }

    // ---- suit swap (0.1.11.54, gaze and Iron Man phase P2, decision four A)
    //
    // The owner calls a Wingman to swap suits (the command wheel, squad control). It flies to a place in front of the
    // owner and faces them; its pieces come off (the suit frame has no body: it is gone) and fly onto the owner, who is
    // suited up when they arrive (the seal of the Armory); then the owner's old pieces fly the other way and the Wingman
    // stands up in them, in its old place of the squad (same sortie, same Armory set). While pieces fly they are held by
    // the Wingman (saved with it): a cancel (the owner gone, dead, far, or the Wingman removed) puts them back.
    //
    // A slot is swapped when the Wingman has a piece there or the owner has gear there (hands: an unstackable item);
    // a slot with Curse of Binding is left alone; the owner's hand items that are not gear, the Armory remote and items
    // the Armory does not take go into the owner's inventory instead. With fewer than two armour pieces after the swap
    // the Wingman flies home (none at all: it is dismissed and its sortie closes).

    static final byte SWAP_NONE = 0, SWAP_APPROACH = 1, SWAP_TO_OWNER = 2, SWAP_TO_WINGMAN = 3, SWAP_RESUME = 4;
    /** Ticks the Wingman tries to reach the owner, and the farthest the owner may be when the pieces arrive. */
    static final int SWAP_APPROACH_TICKS = 200;
    static final double SWAP_REACH = 12;
    private byte swapPhase = SWAP_NONE;
    private int swapWait;
    private final ItemStack[] swapOut = emptyPieces(), swapIn = emptyPieces();
    private final boolean[] swapTake = new boolean[ArmoryPiece.VALUES.length];

    private static ItemStack[] emptyPieces() {
        ItemStack[] a = new ItemStack[ArmoryPiece.VALUES.length];
        java.util.Arrays.fill(a, ItemStack.EMPTY);
        return a;
    }

    /** 0.1.11.54: the swap phase (0 none). */
    public byte swapPhase() { return swapPhase; }

    /** 0.1.11.54: starts a suit swap with the owner; null when it starts, else the reason (a message key). */
    @Nullable
    public String suitUp(ServerPlayer player) { return suitUp(player, null); }

    /** 0.1.11.57 (P5): a swap of one piece ({@code only}; null: the whole suit). */
    @Nullable
    public String suitUp(ServerPlayer player, @Nullable ArmoryPiece only) {
        if (state() != ACTIVE || secured) return "message.mio_icif.wingman.swap.busy";
        if (swapPhase != SWAP_NONE) return "message.mio_icif.wingman.swap.busy";
        if (player.level() != level()) return "message.mio_icif.wingman.swap.far";
        clearOrder();
        deathGuard = false;
        target = null;
        swapPhase = SWAP_APPROACH;
        swapWait = 0;
        swapOnly = only;
        return null;
    }

    /** 0.1.11.57: the one piece a swap hands over (null: the whole suit). */
    @Nullable private ArmoryPiece swapOnly;

    /** An item the owner holds that counts as gear (it goes to the Wingman): a tool, weapon, shield or totem (unstackable). */
    static boolean handGear(ItemStack stack) {
        return !stack.isEmpty() && stack.getMaxStackSize() == 1;
    }

    /** True when the owner's {@code stack} in {@code piece} goes to the Wingman. */
    public static boolean givesToWingman(ItemStack stack, ArmoryPiece piece) {
        if (stack.isEmpty() || stack.getItem() instanceof ArmoryRemoteItem || !ArmoryRules.isSummonable(stack)) return false;
        if (!piece.isArmor() && !handGear(stack)) return false;
        return ArmoryRules.fits(stack, piece);
    }

    private static boolean bound(ItemStack stack, ServerPlayer player) {
        return !stack.isEmpty() && !player.isCreative()
            && net.minecraft.world.item.enchantment.EnchantmentHelper.has(stack, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** Where the Wingman stands for the swap: in front of the owner, at the owner's height, facing them. */
    private static Vec3 swapPlace(ServerPlayer player) {
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        return player.position().add(look.scale(1.8)).add(0, 0.05, 0);
    }

    private void tickSwap(@Nullable ServerPlayer player, boolean ownerHere) {
        if (swapPhase == SWAP_RESUME) { flushSwap(); return; }
        if (player != null) face(player.getEyePosition());
        switch (swapPhase) {
            case SWAP_APPROACH -> {
                if (!ownerHere || ++swapWait > SWAP_APPROACH_TICKS) { cancelSwap(player); return; }
                Vec3 place = swapPlace(player);
                double d = position().distanceTo(place);
                if (d > 0.7) {
                    steer(place, Math.max(COMBAT, ownerVelocity.length() + 0.6), player);
                    face(player.getEyePosition());
                    return;
                }
                setDeltaMovement(Vec3.ZERO);
                beginSwap(player);
            }
            case SWAP_TO_OWNER -> {
                setDeltaMovement(getDeltaMovement().scale(0.5));
                if (--swapWait > 0) return;
                if (!ownerHere || player.distanceTo(this) > SWAP_REACH) { cancelSwap(player); return; }
                suitOwner(player);
            }
            case SWAP_TO_WINGMAN -> {
                setDeltaMovement(getDeltaMovement().scale(0.5));
                if (--swapWait > 0) return;
                standUp(player);
            }
            default -> swapPhase = SWAP_NONE;
        }
    }

    /** The Wingman's pieces come off and fly to the owner. */
    private void beginSwap(ServerPlayer player) {
        ServerLevel level = (ServerLevel) level();
        int longest = 1;
        boolean any = false;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            ItemStack mine = getItemBySlot(p.slot), theirs = player.getItemBySlot(p.slot);
            swapTake[i] = (swapOnly == null || p == swapOnly) && !bound(theirs, player) && (!mine.isEmpty() || givesToWingman(theirs, p));
            if (!swapTake[i]) continue;
            any = true;
            swapOut[i] = mine.copy();
            setItemSlot(p.slot, ItemStack.EMPTY);
            if (swapOut[i].isEmpty()) continue;
            Vec3 from = ArmoryFlight.dockPoint(this, 1.0F, p), to = ArmoryFlight.dockPoint(player, 1.0F, p);
            ArmoryPieceEntity echo = ArmoryPieceEntity.echo(level, this, swapOut[i].copy(), p, from, to);
            level.addFreshEntity(echo);
            longest = Math.max(longest, ArmoryFlight.PURGE_TICKS + ArmoryFlight.returnTicksFor(ArmoryFlight.length(from, to)));
        }
        if (!any) { cancelSwap(player); return; }
        level.playSound(null, getX(), getY(), getZ(), mio_icif_sounds.ARMORY_UNLOCK.get(), SoundSource.NEUTRAL, 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 14, 0.3, 0.5, 0.3, 0.08);
        swapPhase = SWAP_TO_OWNER;
        swapWait = longest;
    }

    /**
     * 0.1.11.55 (P3): a new Wingman takes the owner's ejected pieces: they fly from the owner's body to it, and it stands
     * up in them when they arrive ({@link #standUp}); it holds them meanwhile (saved with it).
     */
    void receiveSuit(ServerPlayer player, ItemStack[] items) {
        ServerLevel level = (ServerLevel) level();
        int longest = 1;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            if (items[i].isEmpty()) continue;
            swapIn[i] = items[i];
            swapTake[i] = true;
            Vec3 from = ArmoryFlight.dockPoint(player, 1.0F, p), to = ArmoryFlight.dockPoint(this, 1.0F, p);
            level.addFreshEntity(ArmoryPieceEntity.echo(level, player, items[i].copy(), p, from, to));
            longest = Math.max(longest, ArmoryFlight.PURGE_TICKS + ArmoryFlight.returnTicksFor(ArmoryFlight.length(from, to)));
        }
        swapPhase = SWAP_TO_WINGMAN;
        swapWait = longest;
        ejected = true;
    }

    /** 0.1.11.55: true while the pieces of an eject fly to this new Wingman (no "back in formation" message). */
    private boolean ejected;

    /** The pieces arrive: the owner is suited up, their old pieces fly to the Wingman. */
    private void suitOwner(ServerPlayer player) {
        ServerLevel level = (ServerLevel) level();
        int longest = 1;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            if (!swapTake[i]) continue;
            ItemStack theirs = player.getItemBySlot(p.slot).copy();
            if (bound(theirs, player)) {   // bound since the start: this slot stays as it is, the piece goes back to the suit
                swapIn[i] = swapOut[i];
                swapOut[i] = ItemStack.EMPTY;
                continue;
            }
            ArmoryPieceEntity.equipSilently(player, p.slot, swapOut[i]);
            swapOut[i] = ItemStack.EMPTY;
            if (theirs.isEmpty()) continue;
            if (givesToWingman(theirs, p)) {
                swapIn[i] = theirs;
                Vec3 from = ArmoryFlight.dockPoint(player, 1.0F, p), to = ArmoryFlight.dockPoint(this, 1.0F, p);
                level.addFreshEntity(ArmoryPieceEntity.echo(level, player, theirs.copy(), p, from, to));
                longest = Math.max(longest, ArmoryFlight.PURGE_TICKS + ArmoryFlight.returnTicksFor(ArmoryFlight.length(from, to)));
            } else {
                ArmoryPieceEntity.stash(player, theirs);
            }
        }
        player.inventoryMenu.broadcastChanges();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.ARMORY_SEAL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.ARMORY_COMPLETE.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(), 16, 0.3, 0.6, 0.3, 0.06);
        WingmanCallouts.say(this, WingmanCallouts.Kind.SUITED);
        swapPhase = SWAP_TO_WINGMAN;
        swapWait = longest;
    }

    /** The owner's old pieces arrive: the Wingman stands up in them (or flies home / is dismissed with too few). */
    private void standUp(@Nullable ServerPlayer player) {
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            if (swapIn[i].isEmpty()) continue;
            if (getItemBySlot(p.slot).isEmpty()) setItemSlot(p.slot, swapIn[i]);
            else spawnAtLocation(swapIn[i]);
            swapIn[i] = ItemStack.EMPTY;
        }
        swapPhase = SWAP_NONE;
        swapOnly = null;
        java.util.Arrays.fill(swapTake, false);
        level().playSound(null, getX(), getY(), getZ(), mio_icif_sounds.ARMORY_SEAL.get(), SoundSource.NEUTRAL, 0.9F, 1.1F);
        int armour = 0;
        boolean anything = false;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            if (getItemBySlot(p.slot).isEmpty()) continue;
            anything = true;
            if (p.isArmor()) armour++;
        }
        if (!anything) {
            // nothing to fly in: dismissed, its sortie closes (the suit is on the owner)
            if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.swap.dismissed", getName()), false);
            secure();
            discard();
            return;
        }
        if (armour < 2) {
            startReturn(Component.translatable("message.mio_icif.wingman.swap.home", getName()));
            return;
        }
        WingmanCallouts.say(this, ejected ? WingmanCallouts.Kind.EJECTED : WingmanCallouts.Kind.REJOINED);
        ejected = false;
    }

    /** Ends a swap before the owner was suited up: the pieces go back on the Wingman. */
    private void cancelSwap(@Nullable ServerPlayer player) {
        flushSwap();
        if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.swap.far", getName()), true);
    }

    /** Puts every held swap piece back on the Wingman (into an empty slot), else home or on the ground. */
    private void flushSwap() {
        mio_icif_armory home = level() instanceof ServerLevel world ? loadedArmory(world) : null;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            for (ItemStack[] held : new ItemStack[][]{swapOut, swapIn}) {
                ItemStack stack = held[i];
                if (stack.isEmpty()) continue;
                held[i] = ItemStack.EMPTY;
                if (getItemBySlot(p.slot).isEmpty()) { setItemSlot(p.slot, stack); continue; }
                ItemStack rest = home != null ? home.store(set, p, stack) : stack;
                if (!rest.isEmpty()) spawnAtLocation(rest);
            }
        }
        java.util.Arrays.fill(swapTake, false);
        swapPhase = SWAP_NONE;
        swapWait = 0;
        swapOnly = null;
    }

    // ---- orders (0.1.10.2)

    /** Height of the hold point above the order point, and the spread of the squad around it. */
    private static final double ORDER_HEIGHT = 2.6, ORDER_SPREAD = 2.4;

    /**
     * An order: FOCUS chases its target anywhere in the dimension (within the focus range) and
     * ends when the target is down. MOVE flies to the point (no fighting on the way), then guards it
     * like HOLD: the squad spreads on a small ring above the point and engages the hostile creatures
     * within the hold radius. SUPPRESS patrols a ring above the area and engages everything in the
     * suppression radius. The owner leash and the catch-up jump do not apply.
     */
    private void tickOrder(ServerLevel world, ServerPlayer player) {
        orderAge++;
        if (order == WingmanOrder.FOCUS) {
            Entity e = world.getEntity(orderTarget);
            if (!(e instanceof LivingEntity focus) || !focusValid(focus, player)) {
                clearOrder();
                return;
            }
            target = focus;
            engage(focus, player);
            return;
        }
        Vec3 anchor = orderPos != null ? orderPos : position();
        boolean suppress = order == WingmanOrder.SUPPRESS;
        double radius = suppress ? com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig.suppressRadius()
            : com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig.holdRadius();
        Vec3 post;
        if (suppress) {
            double a = orderAge * 0.025 + slot * Math.PI * 2 / slotCount;
            post = anchor.add(Math.cos(a) * radius * 0.65, 5.0, Math.sin(a) * radius * 0.65);
        } else {
            double a = slot * Math.PI * 2 / slotCount;
            double spread = slotCount > 1 ? ORDER_SPREAD : 0;
            post = anchor.add(Math.cos(a) * spread, ORDER_HEIGHT, Math.sin(a) * spread);
        }
        if (ground()) post = groundPost(post, player);   // 0.1.11.226 (G3): on foot the post is on the floor
        boolean travelling = order == WingmanOrder.MOVE && target == null && position().distanceToSqr(post) > 6 * 6;
        if (holdFire) target = null;   // 0.1.11.310: cease fire holds the place without shooting (a focus order still fights)
        else if (!travelling && (tickCount % 5 == 0 || !guards(target, player, anchor, radius + 6))) {
            target = WingmanTactics.select(this, player, anchor, radius, guards(target, player, anchor, radius + 6) ? target : null,
                e -> guards(e, player, anchor, radius + 6), anchor);
        }
        if (target != null && !travelling) engage(target, player);
        else if (travelling || suppress) steer(post, travelling ? COMBAT : CRUISE, player);
        else idle(post, player, true);   // 0.1.10.11: a quiet HOLD / arrived MOVE post sets down
    }

    /** A valid target near the order point (the owner leash does not apply). */
    private boolean guards(@Nullable LivingEntity e, ServerPlayer player, Vec3 anchor, double radius) {
        return e != null && e.isAlive() && e.level() == level() && !e.isRemoved() && e != player
            && !(e instanceof Player) && !(e instanceof WingmanEntity) && e.distanceToSqr(anchor) < radius * radius
            && !player.isAlliedTo(e) && !WingmanFriendly.spares(owner, e);   // 0.1.11.307 (S8)
    }

    /** A focus target: alive, in this dimension, within the focus range of this Wingman; never a player, a Wingman or an ally. */
    boolean focusValid(LivingEntity e, ServerPlayer player) {
        double range = com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig.focusRange();
        return e.isAlive() && !e.isRemoved() && e.level() == level() && !(e instanceof Player) && !(e instanceof WingmanEntity)
            && e.distanceToSqr(this) < range * range && !player.isAlliedTo(e)
            && !WingmanFriendly.spares(owner, e);   // 0.1.11.307 (audit S8): not another player's pet or horse, nor a villager
    }

    // ---- targets
    /**
     * 0.1.11.297: true every {@code n} ticks, at a different tick for each Wingman (the squad does not search at once).
     */
    private boolean due(int n) {
        return Math.floorMod(tickCount + getId(), n) == 0;
    }

    /**
     * 0.1.11.297: a target this Wingman had and may no longer chase: look again at once. Without one it looks every tick
     * for {@link #HUNT_TICKS} ticks after its last target, then waits for its next search ({@link #due}): {@code !valid(null)}
     * was true, so a Wingman with nothing to fight searched a 48-block box and scored every mob in it every tick.
     */
    private boolean lost(@Nullable LivingEntity e, ServerPlayer player, double leash) {
        if (e != null) {
            if (valid(e, player, leash)) { hadTargetAt = tickCount; return false; }
            return true;
        }
        // in a fight (a target within the last HUNT_TICKS ticks) it still looks every tick; 0.1.11.298: so too in its first
        // HUNT_TICKS ticks out (just deployed or loaded)
        return tickCount < HUNT_TICKS || tickCount - hadTargetAt < HUNT_TICKS && tickCount >= hadTargetAt;
    }

    /** 0.1.11.297: ticks after its last target that a Wingman keeps looking every tick. */
    static final int HUNT_TICKS = 20;
    private int hadTargetAt = Integer.MIN_VALUE / 2;

    private boolean valid(@Nullable LivingEntity e, ServerPlayer player, double leash) {
        return e != null && e.isAlive() && e.level() == level() && !e.isRemoved() && e != player
            && !(e instanceof Player) && !(e instanceof WingmanEntity) && e.distanceToSqr(player) < leash * leash
            && !player.isAlliedTo(e) && !WingmanFriendly.spares(owner, e);   // 0.1.11.307 (S8): others' pets, villagers too
    }

    /** 0.1.10.8: the projectile scan runs every 2nd tick; in between the last threat is kept while it still flies at the owner. */
    @Nullable private Projectile lastThreat;
    private int threatScanAt = -10;

    @Nullable
    private Projectile nearestThreat(ServerPlayer player) {
        if (tickCount >= threatScanAt && tickCount - threatScanAt < 2) {
            Projectile kept = lastThreat;
            return kept != null && !kept.isRemoved() && kept.level() == level() && incoming(kept, player) ? kept : null;
        }
        threatScanAt = tickCount;
        Projectile best = null;
        double bestD = Double.MAX_VALUE;
        for (Projectile p : level().getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(8))) {
            if (!incoming(p, player)) continue;
            double d = p.distanceToSqr(this);
            if (d < bestD) { bestD = d; best = p; }
        }
        lastThreat = best;
        return best;
    }

    /**
     * A hostile projectile that passes within 2.2 blocks of the owner in the next 20 ticks. 0.1.11.43 (G-8): hostile means
     * from a hostile creature, a creature that hunts the owner, a player of another team (or none), or nobody (a
     * dispenser). Potions and ender pearls are never stopped (a healing potion thrown to the owner, a teammate's pearl);
     * before, every projectile of somebody else was destroyed.
     */
    static boolean incoming(Projectile p, ServerPlayer player) {
        if (p instanceof net.minecraft.world.entity.projectile.ThrownPotion || p instanceof net.minecraft.world.entity.projectile.ThrownEnderpearl) return false;
        Entity shooter = p.getOwner();
        if (shooter == player || shooter instanceof WingmanEntity) return false;
        if (shooter instanceof Player other && player.isAlliedTo(other)) return false;
        if (shooter instanceof Mob mob && !(mob instanceof Enemy) && mob.getTarget() != player) return false;
        if (shooter != null && !(shooter instanceof Player) && !(shooter instanceof Mob)) return false;
        Vec3 c = player.getBoundingBox().getCenter();
        Vec3 v = p.getDeltaMovement();
        double v2 = v.lengthSqr();
        if (v2 < 0.01) return false;                                   // lying still (an arrow in the ground)
        Vec3 rel = c.subtract(p.position());
        double t = rel.dot(v) / v2;                                    // ticks to the closest approach
        if (t <= 0 || t > 20) return false;
        return p.position().add(v.scale(t)).distanceToSqr(c) <= 2.2 * 2.2;
    }

    // ---- combat (0.1.8.4 rework)
    //
    // Weapon kinds: a SlashBlade: Resharped blade runs its real combos and Slash Arts
    // (SlashBladeCombat); a ranged weapon (bow, crossbow, trident, any projectile weapon, and the
    // energy guns through IWeaponItem#fireFrom) keeps a stand-off band around the target, circles
    // it and fires with a lead on the target's motion; anything else is a melee weapon used with
    // hit-and-run passes. All kinds turn smoothly, keep apart from the other Wingmen, and never
    // shoot through the owner.

    enum WeaponKind { MELEE, BLADE, RANGED }

    /** Weapon kind of the main hand. */
    WeaponKind weaponKind() {
        return kindOf(getMainHandItem());
    }

    /** Weapon kind of {@code w} (0.1.10.13: the ranged test is shared with the arm pose, {@link WingmanPose#ranged}). */
    static WeaponKind kindOf(ItemStack w) {
        if (SlashBladeCombat.isBlade(w)) return WeaponKind.BLADE;
        return WingmanPose.ranged(w) ? WeaponKind.RANGED : WeaponKind.MELEE;
    }

    /** 0.1.11.52 (P0): ticks of the stare at a newly locked enemy, the rest between two stares, the head turn in a fight. */
    static final int GLARE = 6, GLARE_REST = 40;
    /** 0.1.11.223 (G4): blocks from the last known place of a lost target at which the Wingman gives up looking. */
    static final double LOST_REACH = 2.0;
    static final float GAZE_TURN = 45.0F;
    private int glareTicks, lastGlare = -GLARE_REST;

    /** 0.1.11.52: ticks of the stare left (0 when none). */
    int glareTicks() { return glareTicks; }

    private void engage(LivingEntity enemy, ServerPlayer player) {
        if (weaponKind() != WeaponKind.RANGED && entityData.get(DATA_COVER) != 0) entityData.set(DATA_COVER, (byte) 0);   // 0.1.11.229
        // 0.1.11.223 (G4, decision four A): a target nobody sees now is hunted at its last known place; found there or not, it
        // is forgotten when the Wingman gets there without seeing it (a focus order chases its target wherever it is)
        if (order != WingmanOrder.FOCUS) {
            perception.refresh();
            WingmanPerception.Contact c = perception.contact(enemy);
            if (c != null && perception.lost(enemy)) {
                glareTicks = 0;
                if (c.pos().distanceToSqr(position()) < LOST_REACH * LOST_REACH) {
                    perception.forget(enemy);
                    target = null;
                    return;
                }
                steer(c.pos(), COMBAT, player);
                faceSmooth(c.pos().add(0, enemy.getBbHeight() * 0.8, 0), 20);
                return;
            }
        }
        if (glareTicks > 0) {
            // the stare: brake to a hover, the head (and the body after it) on the enemy's eyes
            glareTicks--;
            faceSmooth(enemy.getEyePosition(), GAZE_TURN);
            setDeltaMovement(getDeltaMovement().scale(0.6));
            return;
        }
        // 0.1.11.311 (P9): in a boss fight the ranged Wingmen take the End crystals first, and melee goes in only while it is open
        LivingEntity boss = WingmanBoss.near(player);
        if (boss != null) {
            if (weaponKind() == WeaponKind.RANGED && tickCount >= dryUntil) {
                net.minecraft.world.entity.boss.enderdragon.EndCrystal crystal = WingmanBoss.crystal(this, boss);
                if (crystal != null) { tickCrystal(crystal, player); return; }
            } else if (enemy == boss && !WingmanBoss.open(boss)) {
                idle(formation(player), player, false);
                return;
            }
        }
        switch (weaponKind()) {
            case RANGED -> {
                if (tickCount < dryUntil) engageMelee(enemy, player);   // 0.1.11.42: an empty energy weapon: melee until it may fire again
                else engageRanged(enemy, player);
            }
            case BLADE -> engageBlade(enemy, player);
            default -> engageMelee(enemy, player);
        }
    }

    /** Melee: close in on the predicted position, strike, then peel off sideways and come back. */
    private void engageMelee(LivingEntity enemy, ServerPlayer player) {
        entityData.set(DATA_AIM, (byte) 0);   // 0.1.11.303: no aim laser in melee (a ranged Wingman out of charge)
        // Emergency evade: thruster-boost clear of a fusing Creeper within 4.5 blocks
        var fusing = boostCooldown == 0 ? WingmanTactics.fusingCreeper(this, 4.5) : null;   // 0.1.11.320: no scan while the boost cools
        if (fusing != null && !throwsOff(fusing, enemy, player)) {
            boost(position().subtract(fusing.position()));
            retreatTicks = 12;
            hitPause = 0;
            return;
        }
        // 0.1.11.302: the hit-stop of the last blow: the Wingman holds still in the air (its clients freeze its pose)
        if (freeze > 0) {
            freeze--;
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 aim = enemy.position().add(0, enemy.getBbHeight() * 0.5, 0);
        faceSmooth(enemy.getEyePosition(), 35);
        // 0.1.11.229 (AN1 part 2): a strike winds up, then lands on its impact tick; a dive slam falls on the target
        // 0.1.11.308 (audit C17): a wind-up begun on another target (the target changed later in a tick) is dropped
        if (strike != WingmanStrikes.Action.NONE && strikeOn != enemy) strike = WingmanStrikes.Action.NONE;
        if (strike != WingmanStrikes.Action.NONE) { tickStrike(enemy, player); return; }
        if (slamPhase > 0) { tickSlam(enemy, player); return; }
        // 0.1.11.46 (M2): after a hit the Wingman stays a moment (the follow-through of the cut), then boosts away
        if (hitPause > 0) {
            setDeltaMovement(getDeltaMovement().scale(0.45));
            if (--hitPause == 0) boost(position().subtract(enemy.position()).add(sideOf(enemy).scale(0.8)));
            return;
        }
        if (retreatTicks > 0) {                                   // peel off: sideways and up, then return
            retreatTicks--;
            Vec3 side = sideOf(enemy).scale(3.2).add(0, ground() ? 0 : riseAt(aim, 1.6), 0);   // 0.1.11.221: not into the ceiling; 0.1.11.226: along the floor on foot
            // 0.1.11.317 (T7): not always the same way off: now and then straight back and high, or aside and low under it
            if (!ground() && retreatStyle == RETREAT_BACK) {
                Vec3 away = position().subtract(enemy.position()).multiply(1, 0, 1);
                if (away.lengthSqr() > 1.0E-4) side = away.normalize().scale(3.0).add(0, riseAt(aim, 2.4), 0);
            } else if (!ground() && retreatStyle == RETREAT_UNDER && WingmanSpace.floorGap(level(), position()) > 1.6) {
                side = sideOf(enemy).scale(2.6).add(0, -0.8, 0);
            }
            steer(aim.add(side), COMBAT, player);
            return;
        }
        // 0.1.9.1: come in from the flank / behind the target's back while far, straight in the last blocks
        Vec3 approach = aim.add(enemy.getDeltaMovement().scale(4));
        double far = Math.sqrt(distanceToSqr(enemy));
        // 0.1.11.316 (N2): the flank offset fades out between FLANK_FAR and FLANK_NEAR blocks (it was dropped at once at 4.5,
        // a kink in the course, and a target at that distance made the goal jump every tick)
        double flank = Mth.clamp((far - FLANK_NEAR) / (FLANK_FAR - FLANK_NEAR), 0, 1);
        if (flank > 0) {
            Vec3 look = enemy.getViewVector(1.0F);
            if (role == WingmanRole.VANGUARD) {
                // 0.1.11.305 (A2): the vanguard goes at it head on, from the owner's side
                Vec3 front = player.position().subtract(enemy.position()).multiply(1, 0, 1);
                if (front.lengthSqr() > 1.0E-4) approach = approach.add(front.normalize().scale(1.5 * flank));
            } else {
                // a flanker swings wide round to the back
                double back = role == WingmanRole.FLANKER ? 3.0 : 1.5;
                approach = approach.add(new Vec3(-look.x, 0, -look.z).scale(back * flank)).add(sideOf(enemy).scale(1.5 * flank));
            }
        }
        // 0.1.11.316 (N2): not the target's middle but a stand-off point in reach on this side of it: the Wingman stopped
        // short of nothing and flew through the mob's body before it turned back
        approach = standOff(approach, enemy);
        armElectric();                                          // 0.1.10.4: switch the nanosaber on
        double d = distanceTo(enemy);
        // 0.1.11.229: a dive slam from above in open air, a dash stab from a few blocks off
        if (!ground() && slamCooldown == 0 && attackCooldown == 0 && d < SLAM_FROM && standsOnFloor(enemy) && !WingmanSpace.of(this).kind().confined()
            && squadSlamReady(player)) {
            slamPhase = 1;
            slamTicks = 0;
            act(WingmanStrikes.Action.SLAM_RISE);   // 0.1.11.302: the clients ring the target
            // 0.1.11.317 (T4): a bell for the warning (it was the lock chirp, pitched up: a danger cue sounded like a routine lock)
            level().playSound(null, enemy.getX(), enemy.getY(), enemy.getZ(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.45F, 1.7F);
            tickSlam(enemy, player);
            return;
        }
        if (dashCooldown == 0 && attackCooldown == 0 && d > DASH_MIN && d < DASH_MAX && hasLineOfSight(enemy)) {
            boostCooldown = 0;
            boost(enemy.position().subtract(position()));
            dashCooldown = DASH_COOLDOWN;
            strikeOn = enemy;
            startStrike(WingmanStrikes.Action.DASH);
            return;
        }
        steer(approach, COMBAT, player);
        if (attackCooldown == 0 && isWithinMeleeAttackRange(enemy) && !wasted(enemy, WingmanStrikes.Action.MELEE_1.impact)) {
            strikeOn = enemy;
            startStrike(pickStrike(enemy, player));
        }
    }

    /** 0.1.11.316 (N2): blocks from the target where the flank offset is whole, and where it is gone. */
    static final double FLANK_FAR = 6.0, FLANK_NEAR = 2.5;

    /**
     * 0.1.11.316 (N2): the place in melee reach of {@code enemy} on the line from this Wingman to {@code point} (the target's
     * aim point with its lead and the flank offset): the two bodies' half widths and half a block apart, horizontally.
     */
    private Vec3 standOff(Vec3 point, LivingEntity enemy) {
        Vec3 from = position().subtract(point);
        Vec3 flat = new Vec3(from.x, 0, from.z);
        double gap = (enemy.getBbWidth() + getBbWidth()) / 2 + 0.5;
        if (flat.lengthSqr() < 1.0E-4) return point;
        double d = flat.length();
        if (d <= gap) return new Vec3(getX(), point.y, getZ());   // in reach already: hold there
        return point.add(flat.scale(gap / d));
    }

    // ---- 0.1.11.317 (Wingman review 3, batch 2: noise and rhythm)

    /** Ticks between two dive slams of one squad (with four Wingmen one came every second or so and the warning meant nothing). */
    static final int SQUAD_SLAM_GAP = 60;
    /** Ticks in which a second Wingman of the squad drops the body layer of its hit sound. */
    static final int SQUAD_THUD_GAP = 2;
    private static final it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<UUID> SQUAD_SLAM = new it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<>();
    private static final it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<UUID> SQUAD_THUD = new it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<>();

    /** True when the squad of {@code player} may start a dive slam now; takes the turn. */
    private boolean squadSlamReady(ServerPlayer player) {
        long now = level().getGameTime(), last = SQUAD_SLAM.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2);
        if (now - last < SQUAD_SLAM_GAP && now >= last) return false;
        SQUAD_SLAM.put(player.getUUID(), now);
        return true;
    }

    /** True when this Wingman's hit may sound its body layer (no squadmate's in the last {@link #SQUAD_THUD_GAP} ticks). */
    private boolean squadThud() {
        if (owner == null) return true;
        long now = level().getGameTime(), last = SQUAD_THUD.getOrDefault(owner, Long.MIN_VALUE / 2);
        if (now - last < SQUAD_THUD_GAP && now >= last) return false;
        SQUAD_THUD.put(owner, now);
        return true;
    }

    /** The voice of this Wingman: a fixed pitch factor by its place in the squad, so four Wingmen do not sound as one. */
    float voice() { return 0.94F + Math.floorMod(slot, 4) * 0.04F; }

    /** Drops the squad timings of a player who left. */
    static void forgetSquad(UUID player) {
        SQUAD_SLAM.removeLong(player);
        SQUAD_THUD.removeLong(player);
    }

    /** Ways to peel off after a finisher: aside and up, back and high (a flip), aside and low (under). */
    static final int RETREAT_ASIDE = 0, RETREAT_BACK = 1, RETREAT_UNDER = 2;
    private int retreatStyle;

    // ---- strikes with a wind-up (0.1.11.229, Wingman motion, AN1 part 2)

    /** Chance of a flourish after a kill with no next target; blocks of a dash stab; blocks for a slam; cooldowns. */
    static final float FLOURISH_CHANCE = 0.35F, KICK_CHANCE = 0.25F;
    /** 0.1.11.317 (T7): chance the first or second cut on a reeling mob is the cleave instead; ticks a cut of the combo may wait more. */
    static final float CLEAVE_CHANCE = 0.4F;
    static final int COMBO_JITTER = 4;
    static final double DASH_MIN = 3.2, DASH_MAX = 6.5, SLAM_FROM = 6.0, SLAM_HEIGHT = 4.0, SLAM_RADIUS = 3.0;
    static final int DASH_COOLDOWN = 60, KICK_COOLDOWN = 60, SLAM_COOLDOWN = 100, SLAM_SETUP_TICKS = 30;
    private WingmanStrikes.Action strike = WingmanStrikes.Action.NONE;
    private int strikeTicks, comboStep, lastStrikeAt = -1000, dashCooldown, kickCooldown, slamCooldown, slamPhase, slamTicks;
    @Nullable private Vec3 shoveFrom;
    /** 0.1.11.308 (audit C17): the mob the strike in progress was begun on. */
    @Nullable private LivingEntity strikeOn;
    /** 0.1.11.307 (audit C9): ticks between two shoves of the vanguard. */
    static final int SHOVE_GAP = 40;
    private int lastShoveAt = -SHOVE_GAP;

    /**
     * 0.1.11.307 (audit C8): this Wingman goes in to throw the fusing creeper off its owner instead of fleeing it (it fled, and
     * came back after the blast): when the creeper is its target and within 4 blocks of the owner.
     */
    private static boolean throwsOff(net.minecraft.world.entity.monster.Creeper fusing, LivingEntity enemy, ServerPlayer player) {
        return fusing == enemy && fusing.distanceTo(player) < 4;
    }

    /** Publishes a combat action: every client starts its animation (0.1.11.229). */
    private void act(WingmanStrikes.Action action) { entityData.set(DATA_ACTION, WingmanStrikes.next(entityData.get(DATA_ACTION), action)); }

    /** 0.1.11.229: the last combat action (client and server). */
    public WingmanStrikes.Action action() { return WingmanStrikes.kindOf(entityData.get(DATA_ACTION)); }

    /** 0.1.11.229 (decision seven A): the side a ranged Wingman on foot leans out of its cover (0 none, 1 left, 2 right). */
    public byte coverSide() { return entityData.get(DATA_COVER); }

    /**
     * The next strike: a heavy weapon swings its overhead blow; an escort shoves a mob off its owner; on foot now and then a
     * kick (never a creeper); otherwise the three-hit combo, started over after a pause of {@link WingmanStrikes#COMBO_GAP}.
     */
    private WingmanStrikes.Action pickStrike(LivingEntity enemy, ServerPlayer player) {
        // 0.1.11.307 (audit C8): the fusing creeper by the owner is shoved off the owner, whatever the weapon
        if (enemy instanceof net.minecraft.world.entity.monster.Creeper c && throwsOff(c, enemy, player)) {
            shoveFrom = player.position();
            return WingmanStrikes.Action.SHOVE;
        }
        if (heftOf(getMainHandItem()) == Heft.HEAVY) return WingmanStrikes.Action.HEAVY;
        boolean near = enemy.distanceTo(player) < 3.5;
        // 0.1.11.307 (audit C9): the vanguard shoves only a mob that goes for the owner, and at most every SHOVE_GAP ticks
        // (it shoved nearly every mob it was meant to cut down, so it never chained a combo)
        boolean vanguard = role == WingmanRole.VANGUARD && enemy instanceof Mob m && m.getTarget() == player
            && tickCount - lastShoveAt >= SHOVE_GAP;
        if (near && (mode() == WingmanMode.ESCORT || role == WingmanRole.GUARD || vanguard)) {
            shoveFrom = player.position();
            lastShoveAt = tickCount;
            return WingmanStrikes.Action.SHOVE;
        }
        if (ground() && onGround() && enemy.onGround() && kickCooldown == 0 && !(enemy instanceof net.minecraft.world.entity.monster.Creeper)
            && getRandom().nextFloat() < KICK_CHANCE) {
            kickCooldown = KICK_COOLDOWN;
            return WingmanStrikes.Action.KICK;
        }
        if (tickCount - lastStrikeAt > WingmanStrikes.COMBO_GAP) comboStep = 0;
        // 0.1.11.317 (T7): a reeling mob is now and then cleft at once (the combo always ran cut, cut, cleave)
        if (Math.floorMod(comboStep, 3) != 2 && WingmanImpact.staggered(enemy) && getRandom().nextFloat() < CLEAVE_CHANCE) {
            comboStep = 3;
            return WingmanStrikes.Action.MELEE_3;
        }
        return WingmanStrikes.combo(comboStep++);
    }

    private void startStrike(WingmanStrikes.Action a) {
        strike = a;
        strikeTicks = 0;
        lastStrikeAt = tickCount;
        act(a);
        windUpSound(a);
        double speed = Math.max(0.5, getAttributeValue(Attributes.ATTACK_SPEED));
        attackCooldown = Math.max(a.impact + 2, Mth.ceil(20.0 / speed));   // the hits per second of the weapon stay
        // 0.1.11.317 (T7): the first two cuts of the combo do not keep a metronome beat
        if (a == WingmanStrikes.Action.MELEE_1 || a == WingmanStrikes.Action.MELEE_2) attackCooldown += getRandom().nextInt(COMBO_JITTER);
    }

    /**
     * 0.1.11.302 (Wingman combat batch 1): the wind-up is heard: a quick swish before a cut, kick or shove, a low rising
     * draw before a heavy blow (11 ticks of silence before). A dash has its boost.
     */
    private void windUpSound(WingmanStrikes.Action a) {
        switch (a) {
            case MELEE_1, MELEE_2, MELEE_3 -> level().playSound(null, getX(), getY() + 1.2, getZ(), SoundEvents.TRIDENT_THROW.value(),
                SoundSource.NEUTRAL, 0.3F, (1.55F + getRandom().nextFloat() * 0.2F) * voice());
            case KICK, SHOVE -> level().playSound(null, getX(), getY() + 0.8, getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.NEUTRAL,
                0.3F, 1.2F);
            case HEAVY -> level().playSound(null, getX(), getY() + 1.4, getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.NEUTRAL,
                0.55F, 0.75F);
            default -> { }
        }
    }

    /** One tick of a strike: the wind-up holds the Wingman on the enemy (a dash keeps its speed); the blow lands on its impact tick. */
    private void tickStrike(LivingEntity enemy, ServerPlayer player) {
        WingmanStrikes.Action a = strike;
        if (a != WingmanStrikes.Action.DASH) setDeltaMovement(getDeltaMovement().scale(0.6));
        if (++strikeTicks < a.impact) return;
        strike = WingmanStrikes.Action.NONE;
        boolean reach = isWithinMeleeAttackRange(enemy) || distanceTo(enemy) < (a == WingmanStrikes.Action.DASH ? 3.6 : 3.0);
        swing(InteractionHand.MAIN_HAND);
        boolean crit = getDeltaMovement().y < -CRIT_DIVE;
        boolean hit = reach && land(enemy, a.damage);
        meleeImpact(enemy, hit);
        if (hit) impact(enemy, a, crit);
        if (hit && a.knockback > 0) {
            Vec3 from = a == WingmanStrikes.Action.SHOVE && shoveFrom != null ? shoveFrom : position();
            Vec3 away = enemy.position().subtract(from);
            enemy.knockback(a.knockback, -away.x, -away.z);
        }
        // a creeper is thrown away from the owner
        if (hit && enemy instanceof net.minecraft.world.entity.monster.Creeper) {
            Vec3 away = enemy.position().subtract(player.position());
            enemy.knockback(1.6, -away.x, -away.z);
        }
        // 0.1.9.1 hit and away, 0.1.11.229: after the combo's finisher (the first two cuts chain on); none when the target is down
        if (!enemy.isAlive() || !a.finisher) {
            hitPause = 0;
            retreatTicks = 0;
        } else {
            hitPause = HIT_PAUSE;
            retreatTicks = 8;
            strafeSign = -strafeSign;
            float r = getRandom().nextFloat();   // 0.1.11.317 (T7)
            retreatStyle = r < 0.55F ? RETREAT_ASIDE : r < 0.8F ? RETREAT_BACK : RETREAT_UNDER;
        }
    }

    /** The blow of a strike with a damage factor (the finisher hits harder, a kick or a shove softer). */
    private boolean land(LivingEntity enemy, double factor) {
        if (factor == 1.0) return doHurtTarget(enemy);
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            com.miophas.singularity_iteration.common.Singularity_Iteration.MOD_ID, "wingman_strike");
        if (damage != null) damage.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, factor - 1,
            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        try {
            return doHurtTarget(enemy);
        } finally {
            if (damage != null) damage.removeModifier(id);
        }
    }

    /**
     * The dive slam (in open air only): up to {@link #SLAM_HEIGHT} blocks above the target, then a straight fall onto it; at the
     * bottom the blow (x1.5) and a ring of knockback on the hostiles within {@link #SLAM_RADIUS}. A setup that takes longer than
     * {@link #SLAM_SETUP_TICKS} is given up.
     */
    private void tickSlam(LivingEntity enemy, ServerPlayer player) {
        slamTicks++;
        if (slamPhase == 1) {
            Vec3 top = enemy.position().add(0, SLAM_HEIGHT, 0);
            if (slamTicks > SLAM_SETUP_TICKS || WingmanSpace.headroom(level(), this) < 1.0) { slamPhase = 0; slamCooldown = SLAM_COOLDOWN / 2; return; }
            if (top.distanceToSqr(position()) < 1.2 * 1.2 || getY() > enemy.getY() + SLAM_HEIGHT - 0.5 && horizontalDistanceTo(enemy) < 1.2) {
                slamPhase = 2;
                slamTicks = 0;
                act(WingmanStrikes.Action.SLAM_FALL);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.NEUTRAL, 0.8F, 0.65F);   // 0.1.11.302
            } else steerTo(top, COMBAT * 1.2, player);
            return;
        }
        Vec3 to = enemy.position().subtract(position());
        setDeltaMovement(to.x * 0.3, -1.1, to.z * 0.3);
        faceSmooth(enemy.getEyePosition(), 45);
        if (!(onGround() || verticalCollision || getY() - enemy.getY() < 1.0 || slamTicks > 25)) return;
        slamPhase = 0;
        slamCooldown = SLAM_COOLDOWN;
        act(WingmanStrikes.Action.SLAM_IMPACT);
        swing(InteractionHand.MAIN_HAND);
        boolean crit = getDeltaMovement().y < -CRIT_DIVE;
        boolean hit = distanceTo(enemy) < 2.8 && land(enemy, WingmanStrikes.Action.SLAM_IMPACT.damage);
        meleeImpact(enemy, hit);
        if (hit) impact(enemy, WingmanStrikes.Action.SLAM_IMPACT, crit);
        if (level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 1, 0, 0, 0, 0);
            world.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 14, 1.0, 0.05, 1.0, 0.05);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.NEUTRAL, 1.0F, 0.9F);
            for (Mob m : world.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(SLAM_RADIUS),
                    m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive() && !isAlliedTo(m))) {
                Vec3 away = m.position().subtract(position());
                m.knockback(WingmanStrikes.Action.SLAM_IMPACT.knockback, -away.x, -away.z);
                if (m != enemy) WingmanImpact.stagger(this, m, WingmanStrikes.SLAM_RING_STAGGER);   // 0.1.11.303 (A3)
            }
        }
        setDeltaMovement(Vec3.ZERO);
        hitPause = enemy.isAlive() ? HIT_PAUSE + 3 : 0;
        retreatTicks = enemy.isAlive() ? 8 : 0;
    }

    private double horizontalDistanceTo(Entity e) {
        double dx = e.getX() - getX(), dz = e.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** 0.1.11.61 (Q0): the weight class of a melee weapon, for its sounds. */
    enum Heft { LIGHT, BLADE, HEAVY }

    static Heft heftOf(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof net.minecraft.world.item.AxeItem || item instanceof net.minecraft.world.item.MaceItem) return Heft.HEAVY;
        if (item instanceof net.minecraft.world.item.SwordItem || item instanceof net.minecraft.world.item.TridentItem) return Heft.BLADE;
        return Heft.LIGHT;
    }

    /** 0.1.11.61 (Q0): a dive into the target (sinking faster than this, blocks per tick) is a critical hit. */
    static final double CRIT_DIVE = 0.25;

    /**
     * 0.1.11.61 (Q0, decision one A): the sound and the sparks of a melee strike. A hit: the strike (a sweep for a blade, a
     * low heavy blow for an axe or mace, a knock for the rest) under a deep thud, crit sparks and the crit sound in a dive,
     * the sweep mark for a blade; a miss: the whiff. Before, a Wingman struck in silence.
     */
    private void meleeImpact(@Nullable LivingEntity enemy, boolean hit) {
        if (!(level() instanceof ServerLevel world)) return;
        Heft heft = heftOf(getMainHandItem());
        Vec3 at = enemy != null ? enemy.position().add(0, enemy.getBbHeight() * 0.6, 0) : getEyePosition().add(getLookAngle().scale(2));
        float pitch = (0.92F + getRandom().nextFloat() * 0.16F) * voice();   // 0.1.11.317 (T4): each Wingman its own pitch
        if (!hit) {
            world.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.NEUTRAL, 0.8F, pitch);
            return;
        }
        boolean crit = getDeltaMovement().y < -CRIT_DIVE;
        switch (heft) {
            case HEAVY -> world.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 1.1F, 0.62F);
            case BLADE -> world.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.NEUTRAL, 0.9F, pitch);
            default -> world.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.NEUTRAL, 0.9F, pitch);
        }
        // 0.1.11.317 (T4): the body layer is the drone's own metal knock (the player's attack sound made its hits sound like the
        // player's), and only one Wingman of the squad sounds it every SQUAD_THUD_GAP ticks (four blades piled up 12-16 sounds a second)
        if (squadThud()) world.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_GOLEM_ATTACK, SoundSource.NEUTRAL, 0.45F, 1.25F * voice());
        if (heft == Heft.BLADE) world.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        if (crit) {
            world.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.NEUTRAL, 1.0F, 1.0F);
            world.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.4, 0.3, 0.4);
        } else {
            world.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 4, 0.2, 0.3, 0.2, 0.2);
        }
    }

    /** 0.1.11.302: ticks of hit-stop left (server: the Wingman holds still). */
    private int freeze;

    /** 0.1.11.302 (Wingman combat batch 1): a blow that landed: the hit-stop here and on the clients, the flash where it hit. */
    private void impact(LivingEntity enemy, WingmanStrikes.Action a, boolean crit) {
        int stop = WingmanStrikes.hitStop(a, crit, !enemy.isAlive());
        freeze = stop;
        // 0.1.11.317 (T9): the target holds still for the hit-stop too (it walked on while the Wingman froze); not a boss, not a player
        if (stop > 0 && enemy.isAlive() && !(enemy instanceof Player) && !WingmanImpact.unshaken(enemy))
            enemy.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, stop, 9, false, false, false));
        WingmanImpact.send(this, enemy, WingmanImpact.kindOf(a), stop, WingmanImpact.hitPoint(enemy, position()));
        int stagger = WingmanStrikes.stagger(a);                       // 0.1.11.303 (A3)
        if (stagger > 0 && enemy.isAlive()) WingmanImpact.stagger(this, enemy, stagger);
    }

    /** Ticks a melee Wingman stays at its target after a hit before it boosts away (0.1.11.46). */
    static final int HIT_PAUSE = 3;
    private int hitPause;

    // ---- electric weapons (0.1.10.4)

    /** Ticks without a target; the nanosaber switches off after {@link #DISARM_TICKS}. */
    private int idleTicks, outOfCombatTicks;
    private static final int DISARM_TICKS = 60;

    /**
     * Melee hit with the held weapon. Mob#doHurtTarget only reads the attack damage attribute and
     * never calls the item. The electric melee weapons pay their charge in {@code Item#hurtEnemy}, and
     * some add damage in {@code Item#getAttackDamageBonus} (quantum sword +12.5 in hyper mode; the
     * nanosaber, chainsaw and drills give theirs as an attack damage attribute since 0.1.10.14). For an
     * SI electric tool the hit works as for a player: the weapon's attribute counts as the weapon is
     * now (a nanosaber switched on in this tick is on), the bonus is added (enchantments still apply),
     * and after a hit the weapon's hurtEnemy runs (it pays the charge and switches off when empty).
     * Other weapons keep the vanilla mob attack.
     */
    @Override
    public boolean doHurtTarget(Entity target) {
        ItemStack weapon = getMainHandItem();
        if (!(weapon.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_tool_elc tool)) {
            boolean hit = super.doHurtTarget(target);
            if (hit && !SlashBladeCombat.isBlade(weapon)) wear(weapon, EquipmentSlot.MAINHAND, 1);   // 0.1.11.42: as a player's hit
            return hit;
        }
        // the equipment check applies a changed weapon's modifiers only at the next tick: apply them now
        // (same ids as the held item's, so they replace what is there)
        weapon.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            var instance = getAttribute(attribute);
            if (instance != null) instance.addOrUpdateTransientModifier(modifier);
        });
        float base = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource source = damageSources().mobAttack(this);
        float damage = base + tool.getAttackDamageBonus(target, base, source);
        if (level() instanceof ServerLevel world) damage = net.minecraft.world.item.enchantment.EnchantmentHelper.modifyDamage(world, weapon, target, source, damage);
        boolean hit = target.hurt(source, damage);
        if (hit) {
            float knock = getKnockback(target, source);
            if (knock > 0.0F && target instanceof LivingEntity living) {
                living.knockback(knock * 0.5F, Mth.sin(facing() * Mth.DEG_TO_RAD), -Mth.cos(facing() * Mth.DEG_TO_RAD));
                setDeltaMovement(getDeltaMovement().multiply(0.6, 1.0, 0.6));
            }
            if (level() instanceof ServerLevel world) net.minecraft.world.item.enchantment.EnchantmentHelper.doPostAttackEffects(world, target, source);
            if (target instanceof LivingEntity living) tool.hurtEnemy(weapon, living, this);
            wear(weapon, EquipmentSlot.MAINHAND, 1);                  // 0.1.11.42 (most SI electric tools have no durability)
            setLastHurtMob(target);
        }
        return hit;
    }

    /** Switches a held nanosaber on for a fight (it needs its activation charge, as for a player). */
    private void armElectric() {
        idleTicks = 0;
        ItemStack weapon = getMainHandItem();
        if (weapon.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber saber
                && !com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.isActive(weapon)
                && saber.hasEnoughEnergy(weapon, com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.ACTIVATE_COST)) {
            com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.setActive(weapon, true);
            playSound(mio_icif_sounds.NANO_HF_SYNC.get(), 0.6F, 1.3F);
            toldEmpty = false;
        } else if (weapon.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber
                && !com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.isActive(weapon)) {
            tellEmpty(weapon);   // 0.1.11.42: a nanosaber without its activation charge fights switched off
        }
    }

    /** Server tick: a nanosaber goes off again {@link #DISARM_TICKS} ticks after the last fight. */
    private void disarmIdle() {
        if (target != null) { idleTicks = 0; return; }
        if (++idleTicks != DISARM_TICKS) return;
        ItemStack weapon = getMainHandItem();
        if (weapon.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber
                && com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.isActive(weapon)) {
            com.miophas.singularity_iteration.common.item.tools.mio_icif_nanosaber.setActive(weapon, false);
        }
    }

    /** 0.1.10.11: ticks of the arm cut of one combo input (the client key frames; 0.1.11.53: the chains time the inputs). */
    static final int BLADE_COMBO_TICKS = 8;

    /**
     * 0.1.10.11: a slash for the clients: the arm plays the cut ({@code WingmanRenderer}). The blade
     * combos no longer call {@code swing}: the vanilla arm swing restarted every few ticks and
     * fought the blade's own motion (the twitching hand).
     */
    private void slash(int kind) {
        entityData.set(DATA_SLASH, (((entityData.get(DATA_SLASH) >>> 2) + 1) << 2) | (kind & 3));
    }

    /** Client: the slash counter and kind ({@link #slash}). */
    public int slashData() { return entityData.get(DATA_SLASH); }

    /**
     * SlashBlade: dash in with the rapid slash from 3.5 to 9 blocks, chain the combo in reach
     * (0.1.10.11: one input every {@link #BLADE_COMBO_TICKS} ticks, so every cut is seen; before,
     * every 5 ticks cut each motion short), release a Slash Art every {@link #ARTS_INTERVAL} ticks
     * of contact. The blade's own tick actions do the cutting.
     */
    // ---- SlashBlade combos (0.1.11.53, gaze and Iron Man phase P1, decision two A)
    //
    // The Wingman plays whole chains ({@link BladeChain}): in the air the aerial chains A and B by turns, opening a fight
    // from above with the aerial cleave (a dive onto the target, the landing slash); against a target on the ground with
    // room beside it, it lands there (onGround picks the ground chains) for the chains A (a4, or a4_ex and a5ex when
    // powered), C and the B flurry, stays down until the finisher has played and takes off. During a chain it stays at
    // the target (no circling, which took it out of reach and broke the chain), and a Slash Art comes only between chains.

    /** Most blocks to the target at which a chain starts or goes on (SlashBlade's reach). */
    static final double BLADE_REACH = 3.5;
    /** Chance that a chain against a target on the ground is played on the ground. */
    static final float GROUND_CHANCE = 0.6F;
    /** Ticks a Wingman tries to reach its ground spot or the cleave perch before it plays an aerial chain instead. */
    static final int SETUP_TICKS = 20;
    /** Ticks after the kick of aerial_rave_b3 in which the Wingman does not steer (the blade lifts it). */
    static final int KICK_TICKS = 6;
    /** Cooldown between Rapid Slash gap-closers (ticks). */
    static final int RAPID_SLASH_COOLDOWN = 40;

    private final BladeChain chain = new BladeChain();
    private final WingmanBladeStyle bladeStyle = new WingmanBladeStyle();
    /** The chain chosen next and where it is set up (the ground spot or the cleave perch), and since when. */
    @Nullable private BladeChain.Kind planned;
    @Nullable private Vec3 setupAt;
    private int setupTicks, kickTicks, rapidSlashCooldown, bladeChainStep, skateTicks, restElapsed;
    private Vec3 skateVel = Vec3.ZERO;
    private boolean aerialB, firstChain = true, driftedThisChain;
    @Nullable private LivingEntity chainTarget;

    /** 0.1.11.53: the chain scheduler (tests). */
    BladeChain bladeChain() { return chain; }
    WingmanBladeStyle bladeStyle() { return bladeStyle; }

    /** Ground-hugging thruster skate (micro-dash across the ground with sparks and dust). */
    private void groundSkate(Vec3 dir, double speed, int ticks) {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(strafeSign, 0, 0);
        flat = flat.normalize();
        skateVel = new Vec3(flat.x * speed, -0.12, flat.z * speed);
        skateTicks = ticks;
        boostCooldown = Math.max(boostCooldown, 18);
        entityData.set(DATA_BOOSTS, entityData.get(DATA_BOOSTS) + 1);
        level().playSound(null, getX(), getY(), getZ(), mio_icif_sounds.WINGMAN_BOOST.get(), SoundSource.NEUTRAL, 0.55F,
            1.1F + getRandom().nextFloat() * 0.15F);
    }

    private void tickGroundSkate(ServerLevel world) {
        skateTicks--;
        Vec3 safe = WingmanTactics.avoid(this, new Vec3(skateVel.x, 0, skateVel.z));
        setDeltaMovement(safe.x, -0.12, safe.z);
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.1, getZ(), 3, 0.18, 0.05, 0.18, 0.06);
        world.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.05, getZ(), 2, 0.15, 0.02, 0.15, 0.02);
    }

    /** Picks a different nearby hostile to weave toward in Swarm Dragon style, or null. */
    @Nullable
    private LivingEntity pickNextDragonTarget(LivingEntity current, ServerPlayer player) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8.5),
                m -> m != current && m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive() && hasLineOfSight(m))) {
            double d = e.distanceTo(this);
            // Prefer edge targets 3..7.5 blocks away so the Wingman weaves cleanly across the crowd
            double score = Math.abs(d - 4.8) + e.distanceTo(player) * 0.15;
            if (score < bestScore) { bestScore = score; best = e; }
        }
        return best;
    }

    /** 0.1.11.297: the fusing creeper near and the enemies round this Wingman, as last looked for (blade combat). */
    @Nullable private net.minecraft.world.entity.monster.Creeper bladeFusing;
    private int bladeNearby, bladeLooked = -1;

    private void engageBlade(LivingEntity enemy, ServerPlayer player) {
        // Evade fusing Creepers before committing to a grounded or close-range chain
        // 0.1.11.297: the creeper and the crowd are looked for every 4 ticks (two entity searches each tick before)
        if (due(4) || bladeLooked < 0) {
            bladeLooked = tickCount;
            bladeFusing = WingmanTactics.fusingCreeper(this, 4.5);
            bladeNearby = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WingmanBladeStyle.SWARM_RADIUS),
                e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive()).size();
        }
        var fusing = bladeFusing != null && bladeFusing.isAlive() && !throwsOff(bladeFusing, enemy, player) ? bladeFusing : null;
        if (fusing != null && boostCooldown == 0) {
            chain.end(level().getGameTime(), 0);
            skateTicks = 0;
            boost(position().subtract(fusing.position()));
            return;
        }
        faceSmooth(enemy.getEyePosition(), GAZE_TURN);
        if (skateTicks > 0 && level() instanceof ServerLevel world) {
            tickGroundSkate(world);
            return;
        }
        long now = level().getGameTime();
        // Update adaptive blade style (Swarm Dragon vs Duelist) with hysteresis
        int nearby = bladeNearby;
        WingmanBladeStyle.Style style = bladeStyle.update(now, nearby, enemy.getMaxHealth(), order == WingmanOrder.FOCUS);
        if (enemy != chainTarget) { chainTarget = enemy; firstChain = true; planned = null; driftedThisChain = false; restElapsed = 0; chain.end(now, 0); }
        double d = distanceTo(enemy);
        BladeChain.Kind running = chain.running(now);
        if (running != null) {
            playChain(enemy, player, running, style, now, d);
            return;
        }
        if (!chain.free(now)) { holdAtBlade(enemy, player, false); return; }
        // Ground Skate + Rapid Slash gap-closer: dash straight into reach from 3.8..9.5 blocks with clear LOS
        if (rapidSlashCooldown == 0 && d >= 3.8 && d <= 9.5 && hasLineOfSight(enemy)) {
            if (SlashBladeCombat.attack(this, enemy, SlashBladeCombat.Command.FORWARD, SlashBladeCombat.Command.SPRINT) != null) {
                slash(SLASH_DASH);
                rapidSlashCooldown = RAPID_SLASH_COOLDOWN;
                if (onGround() && standsOnFloor(enemy)) groundSkate(enemy.position().subtract(position()), 0.95, 6);
                else boost(enemy.position().subtract(position()));
                return;
            }
        }
        // between chains: a Slash Art when it is ready (Dragon prefers 2+ hostiles ahead; Duelist fires on cooldown)
        boolean saGood = style == WingmanBladeStyle.Style.DUELIST || nearby >= 2 || d < 5.0;
        if (artsCooldown == 0 && saGood && d < 7 && hasLineOfSight(enemy) && artAffordable()) {
            if (SlashBladeCombat.slashArts(this, enemy) != null) {
                slash(SLASH_ARTS);
                artsCooldown = ARTS_INTERVAL;
                artsWait = 0;
                // 0.1.11.243: a collab blade's art takes no clicks until it is over: stand and see it through
                var collab = com.miophas.singularity_iteration.common.armory.blade.CollabBlade.of(getMainHandItem());
                chain.end(now, collab == null ? 16 : collab.artTicks());
                if (collab != null) return;
                if (onGround()) groundSkate(WingmanBladeStyle.finisherDriftDir(style, position(), enemy.position(), null,
                    player.position(), mode() == WingmanMode.ESCORT, strafeSign), 0.78, 6);
                else boost(position().subtract(enemy.position()));
                strafeSign = -strafeSign;
                return;
            }
            if (++artsWait < ARTS_WAIT) { holdAtBlade(enemy, player, false); return; }
            artsWait = 0;
            artsCooldown = ARTS_RETRY;
        }
        if (planned == null) plan(enemy, style, now);
        if (planned == null) { engageMelee(enemy, player); return; }   // the bridge went off: a plain sword
        switch (planned) {
            case CLEAVE -> {
                // above the target, a little to the side; then the dive
                if (setupAt == null || position().distanceTo(setupAt) > 1.2) {
                    if (setupAt == null || ++setupTicks > SETUP_TICKS) { planned = BladeChain.Kind.AERIAL_A; setupAt = null; return; }
                    steer(setupAt, COMBAT, player);
                    return;
                }
                startChain(BladeChain.Kind.CLEAVE, now);
                playChain(enemy, player, BladeChain.Kind.CLEAVE, style, now, d);
            }
            case GROUND_A, GROUND_B, GROUND_C -> {
                if (setupAt == null || ++setupTicks > SETUP_TICKS || setupAt.distanceTo(enemy.position()) > BLADE_REACH + 1.5) {
                    planned = aerialB ? BladeChain.Kind.AERIAL_B : BladeChain.Kind.AERIAL_A;
                    setupAt = null;
                    return;
                }
                if (!descendTo(setupAt, player)) return;
                BladeChain.Kind k = planned;
                startChain(k, now);
                playChain(enemy, player, k, style, now, d);
            }
            default -> {
                if (d > BLADE_REACH) { steer(enemy.position().add(0, enemy.getBbHeight() * 0.5, 0).add(enemy.getDeltaMovement().scale(3)), COMBAT, player); return; }
                BladeChain.Kind k = planned;
                startChain(k, now);
                playChain(enemy, player, k, style, now, d);
            }
        }
    }

    /** Chooses the next chain (ground-first against grounded targets, style-matched) and where to set it up. */
    private void plan(LivingEntity enemy, WingmanBladeStyle.Style style, long now) {
        if (!SlashBladeCombat.isBlade(getMainHandItem())) return;
        setupTicks = 0;
        setupAt = null;
        Vec3 side = position().subtract(enemy.position()).multiply(1, 0, 1);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 spot = standsOnFloor(enemy) ? findLanding(enemy.position().add(side.scale(1.8)).add(0, 1.0, 0)) : null;
        if (spot != null && Math.abs(spot.y - enemy.getY()) > 1.1) spot = null;
        Vec3 perch = enemy.position().add(side.scale(1.2)).add(0, 4.0, 0);
        // Only open with Aerial Cleave when already elevated above the target (avoids wasting 2s climbing from ground level)
        if (firstChain && spot != null && getY() > enemy.getY() + 1.8
                && level().noCollision(this, getBoundingBox().move(perch.subtract(position())).expandTowards(0, -3.0, 0))) {
            planned = BladeChain.Kind.CLEAVE;
            setupAt = perch;
        } else if (spot != null) {
            // Ground-first swordsman: always fight on the ground when a clean floor spot exists
            planned = WingmanBladeStyle.pickGroundChain(style, bladeChainStep++);
            setupAt = spot;
        } else {
            planned = aerialB ? BladeChain.Kind.AERIAL_B : BladeChain.Kind.AERIAL_A;
        }
        firstChain = false;
    }

    /** True when {@code e} stands on a floor (its onGround, or a solid block right under its feet: a still mob never updates onGround). */
    private boolean standsOnFloor(LivingEntity e) {
        if (e.onGround()) return true;
        BlockPos under = BlockPos.containing(e.getX(), e.getY() - 0.05, e.getZ());
        var shape = level().getBlockState(under).getCollisionShape(level(), under);
        return !shape.isEmpty() && under.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) >= e.getY() - 0.06;
    }

    private void startChain(BladeChain.Kind kind, long now) {
        chain.start(kind, now);
        planned = null;
        setupAt = null;
        driftedThisChain = false;
        restElapsed = 0;
        if (kind == BladeChain.Kind.AERIAL_A || kind == BladeChain.Kind.AERIAL_B) aerialB = !aerialB;
    }

    /** Flies down onto {@code spot} (a floor point); true when the Wingman stands on it. */
    private boolean descendTo(Vec3 spot, ServerPlayer player) {
        Vec3 to = spot.subtract(position());
        if (onGround() && to.horizontalDistanceSqr() < 0.6 * 0.6) return true;
        if (to.horizontalDistanceSqr() > 0.5 * 0.5) steer(new Vec3(spot.x, Math.max(spot.y + 0.6, Math.min(getY(), spot.y + 2.5)), spot.z), COMBAT, player);
        else setDeltaMovement(to.x * 0.4, Math.max(-0.4, Math.min(-0.08, to.y * 0.5)), to.z * 0.4);
        return false;
    }

    /** One tick of a running chain: ground footwork or aerial hover, click when due, and thruster finisher drift. */
    private void playChain(LivingEntity enemy, ServerPlayer player, BladeChain.Kind kind, WingmanBladeStyle.Style style, long now, double d) {
        // Smart finisher cancel: if the target died or fled out of reach during finisher rest, cut recovery short and pursue
        if (chain.resting(now)) {
            if (!enemy.isAlive() || d > BLADE_REACH + 2.0) {
                chain.end(now, 0);
                return;
            }
            // Seamless CLEAVE touchdown: shorten landing recovery straight into ground swordplay
            if (kind == BladeChain.Kind.CLEAVE && onGround() && restElapsed >= 6) {
                chain.end(now, 0);
                return;
            }
            // Finisher Thruster Drift: after the final cut lands (5 ticks), skate into a back-orbit (Duelist) or weave to next mob (Dragon)
            if (++restElapsed >= 5 && !driftedThisChain && kind.grounded && onGround() && boostCooldown == 0) {
                driftedThisChain = true;
                LivingEntity next = style == WingmanBladeStyle.Style.DRAGON ? pickNextDragonTarget(enemy, player) : null;
                Vec3 dir = WingmanBladeStyle.finisherDriftDir(style, position(), enemy.position(),
                    next == null ? null : next.position(), player.position(), mode() == WingmanMode.ESCORT, strafeSign);
                strafeSign = -strafeSign;
                groundSkate(dir, style == WingmanBladeStyle.Style.DRAGON ? 0.90 : 0.72, style == WingmanBladeStyle.Style.DRAGON ? 7 : 5);
                if (next != null) target = next;
                chain.end(now, 4);
                return;
            }
        }
        if (kind.grounded) {
            if (!onGround() && chain.clicks() > 0 && !chain.resting(now)) { chain.end(now, BladeChain.MISS_REST); return; }   // knocked off the ground: the chain is lost
            // Ground-hugging footwork: track knocked-back enemies smoothly while keeping onGround() true
            setDeltaMovement(WingmanBladeStyle.groundFootwork(position(), enemy.position(), 2.2));
            if (!chain.resting(now) && d > BLADE_REACH + 1.0) { chain.end(now, BladeChain.MISS_REST); return; }   // the target left
        } else if (kind == BladeChain.Kind.CLEAVE) {
            // the dive: the blade drives the Wingman down (3 blocks per tick) until it lands; no steering against it
            if (chain.resting(now) && onGround()) setDeltaMovement(0, -0.1, 0);
        } else if (kickTicks > 0) {
            kickTicks--;
        } else {
            holdAtBlade(enemy, player, true);
            if (onGround() && chain.clicks() == 0) return;   // an aerial chain starts in the air (onGround picks the chain)
        }
        if (!chain.due(now)) return;
        if (kind != BladeChain.Kind.CLEAVE && d > BLADE_REACH + 0.5) return;   // wait for reach (the window may still hold)
        net.minecraft.resources.ResourceLocation combo = kind == BladeChain.Kind.CLEAVE
            ? SlashBladeCombat.input(this, enemy, SlashBladeCombat.Command.SNEAK, SlashBladeCombat.Command.BACK, SlashBladeCombat.Command.R_CLICK)
            : SlashBladeCombat.attack(this, enemy);
        String path = combo == null ? null : combo.getPath();
        if (chain.clicked(now, path)) {
            slash(SLASH_COMBO);
            if ("aerial_rave_b3".equals(path)) kickTicks = KICK_TICKS;
        }
        if (BLADE_LOG) com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.info("Wingman {} blade {} click -> {} (chain {}, clicks {})", getId(), kind, path,
            chain.running(now), chain.clicks());
    }

    /** Debug log of the blade clicks (-Dsi.wingman.bladeLog=true; the capture scene and the tests read it). */
    static final boolean BLADE_LOG = Boolean.getBoolean("si.wingman.bladeLog") || "wingman_blade".equals(System.getProperty("si.capture.scene"));

    /** Hover at the target within reach, on the side the Wingman is on (no circling). */
    private void holdAtBlade(LivingEntity enemy, ServerPlayer player, boolean close) {
        if (onGround() && chain.resting(level().getGameTime())) { setDeltaMovement(0, -0.1, 0); return; }
        Vec3 side = position().subtract(enemy.position()).multiply(1, 0, 1);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 at = enemy.position().add(side.scale(close ? 2.0 : 2.6)).add(0, enemy.getBbHeight() * 0.35, 0);
        steer(at, COMBAT, player);
    }

    /**
     * Ranged: hold the stand-off band (from the weapon, 8 to 16 blocks for a bow), 3 to 5 blocks
     * above the target, circling it; fire with a lead when the line is clear and the owner is not
     * in it. A blocked line makes the Wingman climb and swap the circling direction.
     */
    private void engageRanged(LivingEntity enemy, ServerPlayer player) {
        ItemStack weapon = getMainHandItem();
        double[] band = rangeBand(weapon);
        // 0.1.9.1: kiting - a hostile inside the danger radius triggers a boost away
        Mob danger = boostCooldown == 0 ? WingmanTactics.danger(this, Math.max(3.5, band[0] * 0.55)) : null;   // 0.1.11.320
        if (danger != null) {
            boost(position().subtract(danger.position()));
            station = null;
        }
        // 0.1.9.1: tactical firing station (line of fire, flank, height, owner clear), re-planned every 8 ticks
        if (station == null || --stationTicks <= 0 || blockedTicks > 10) {
            boolean replan = blockedTicks > 10;
            station = WingmanTactics.station(this, enemy, player, band, replan ? null : station,
                ground() ? WingmanTactics.HEIGHTS_FOOT : WingmanTactics.HEIGHTS_AIR);
            if (ground()) station = groundPost(station, player);   // 0.1.11.226 (G3, decision seven A): stand on the floor
            stationTicks = STATION_TICKS;
            if (replan) {
                blockedTicks = 0;
                // 0.1.11.307 (audit C16): the second blocked re-plan in a row circles the other way (the flip below never
                // fired: this reset came first)
                if (++blockedReplans >= 2) { strafeSign = -strafeSign; blockedReplans = 0; }
            }
        }
        // 0.1.11.229 (decision seven A): on foot at its station, behind cover, it crouches and leans out to shoot (the clients' pose)
        byte side = ground() && onGround() && station.distanceToSqr(position()) < 1.5 * 1.5
            ? WingmanTactics.coverSide(level(), position(), enemy.position().add(0, enemy.getBbHeight() * 0.6, 0)) : 0;
        if (side != entityData.get(DATA_COVER)) entityData.set(DATA_COVER, side);
        // drift around the station so the drone never hangs still (0.1.11.229: not when it holds a cover)
        Vec3 stand = side != 0 ? station : station.add(sideOf(enemy).scale(0.9 * Mth.sin(tickCount * 0.09F)));
        if (side == 0 && !ground() && WingmanBoss.isBoss(enemy)) stand = WingmanBoss.orbit(this, enemy, slot, slotCount);   // 0.1.11.311 (P9)
        steer(stand, CRUISE * 1.15, player);
        Vec3 muzzle = getEyePosition();
        Vec3 aim = lead(enemy, muzzle, projectileSpeed(weapon));
        // 0.1.11.316 (N8): the shot line itself must be clear (the check was eye to eye while the shot went at the body: over a
        // half wall the shots hit the wall); when only the head shows, the aim goes up to it; and no squadmate in the line
        boolean seen = hasLineOfSight(enemy);
        if (seen && !lineClear(muzzle, aim)) {
            Vec3 head = aim.add(0, enemy.getEyeY() - (enemy.getY() + enemy.getBbHeight() * 0.5), 0);
            if (lineClear(muzzle, head)) aim = head;
        }
        faceSmooth(aim, 40);
        boolean clear = seen && lineClear(muzzle, aim) && !ownerInLine(player, muzzle, aim) && !squadInLine(player, muzzle, aim);
        if (!clear) {
            aimTicks = 0;
            entityData.set(DATA_AIM, (byte) 0);
            ++blockedTicks;
            return;
        }
        blockedTicks = 0;
        // 0.1.11.303 (A4): a shot is aimed: the sight holds on the target for aimTicks(weapon) (on the clients, a laser from the
        // muzzle that brightens), alongside the weapon's cooldown, so only the first shot of a fight comes later
        boolean onTarget = facingError(aim) <= 12;
        aimTicks = onTarget ? aimTicks + 1 : Math.max(0, aimTicks - 2);
        int need = Math.round(aimTicks(weapon) * modules.aim()), toShot = Math.max(attackCooldown, need - aimTicks);
        entityData.set(DATA_AIM, (byte) (onTarget ? Mth.clamp(toShot, 1, 100) : 0));
        if (attackCooldown > 0 || !onTarget || aimTicks < need) return;
        if (splash(weapon) && enemy.distanceToSqr(player) < SPLASH_CLEAR * SPLASH_CLEAR) {
            // no blast next to the owner; 0.1.11.308 (audit C10): and not aiming at it forever, another target is picked
            aimTicks = 0;
            target = null;
            return;
        }
        aimTicks = 0;
        int cooldown = fire(weapon, aim.subtract(muzzle), enemy);
        if (cooldown >= 0) entityData.set(DATA_SHOTS, entityData.get(DATA_SHOTS) + 1);   // muzzle flash on the clients
        if (cooldown >= 0) {
            attackCooldown = Math.max(2, Math.round(cooldown * modules.fireRate()));   // 0.1.11.312 (P6): heat sink fins
            entityData.set(DATA_FIRE_CD, attackCooldown);           // 0.1.11.46: the clients time the draw and the reload by it
            toldEmpty = false;
            wear(weapon, EquipmentSlot.MAINHAND, 1);                // 0.1.11.42: a shot wears the weapon (arrows stay free)
        } else {
            // Try feeding EU directly from the Wingman's suit battery / sortie reserve before falling back to melee
            if (WingmanSuitSynergy.rechargeWeapon(this, 10_000L)) {
                attackCooldown = 2;
                return;
            }
            // 0.1.11.42 (decision 2 C): could not fire (no charge): melee for 10 s, then try again; the owner is told once.
            attackCooldown = 10;
            dryUntil = tickCount + 200;
            tellEmpty(weapon);
        }
    }

    /** Fires the held ranged weapon along {@code dir}. Returns the cooldown, or -1. */
    private int fire(ItemStack weapon, Vec3 dir, LivingEntity enemy) {
        var item = weapon.getItem();
        float spread = spread(distanceTo(enemy));                       // 0.1.11.303 (A4): wider the farther
        if (item instanceof com.miophas.singularity_iteration.core.api.item.IWeaponItem gun) {
            // 0.1.10.13: no arm swing per shot (see entangledShot); the clients show the recoil
            return gun.fireFrom(weapon, this, scatter(dir, spread), true);
        }
        if (item instanceof net.minecraft.world.item.TridentItem) {
            var trident = new net.minecraft.world.entity.projectile.ThrownTrident(level(), this, weapon.copyWithCount(1));
            trident.shoot(dir.x, dir.y, dir.z, 2.5F, spread);
            trident.pickup = AbstractArrow.Pickup.DISALLOWED;
            level().addFreshEntity(trident);
            playSound(SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.0F);
            return 30;
        }
        // bows, crossbows and other projectile weapons: an arrow from the weapon, gravity-compensated
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), 1.0F, weapon);
        double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float speed = item instanceof CrossbowItem ? 3.15F : 2.4F;
        arrow.shoot(dir.x, dir.y + flat * (item instanceof CrossbowItem ? 0.05 : 0.11), dir.z, speed, spread);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        level().addFreshEntity(arrow);
        playSound(item instanceof CrossbowItem ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, 1.0F,
            1.0F / (getRandom().nextFloat() * 0.4F + 0.8F));
        return item instanceof CrossbowItem ? 22 : 16;
    }

    private static double[] rangeBand(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof com.miophas.singularity_iteration.core.api.item.IWeaponItem gun) return gun.engagementRange();
        if (item instanceof CrossbowItem) return new double[]{9, 16};
        if (item instanceof net.minecraft.world.item.TridentItem) return new double[]{6, 12};
        return new double[]{8, 16};
    }

    private static double projectileSpeed(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof com.miophas.singularity_iteration.core.api.item.IWeaponItem gun) return gun.projectileSpeed();
        if (item instanceof CrossbowItem) return 3.15;
        if (item instanceof net.minecraft.world.item.TridentItem) return 2.5;
        return 2.4;
    }

    // ---- 0.1.11.303 (A5): the volley by the weapon

    /** The weapon damage the volley is set for (an iron sword in a Wingman's hand, or a bow's arrow). */
    public static final double VOLLEY_BASE = 6;
    /** 0.1.11.308 (audit C11): the rocket launcher's nominal damage for the volley (about a third of its blast at the centre). */
    public static final double ROCKET_POWER = 14;
    /** Blocks from the owner inside which a splash weapon does not fire. */
    public static final double SPLASH_CLEAR = 5.5;

    /**
     * The damage of the weapon in hand for the entangled volley: a melee weapon its attack damage (as it strikes), a gun its
     * shot, a bow 6, a crossbow 7, a trident 8.
     */
    public double weaponPower() {
        ItemStack weapon = getMainHandItem();
        var item = weapon.getItem();
        if (weaponKind() == WeaponKind.RANGED) {
            // 0.1.11.308 (audit C11): the rocket launcher reports 0 (its blast does the harm); its volley counts as a heavy weapon
            if (item instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_launcher) return ROCKET_POWER;
            if (item instanceof com.miophas.singularity_iteration.core.api.item.IWeaponItem gun) return gun.getDamage();
            if (item instanceof CrossbowItem) return 7;
            if (item instanceof net.minecraft.world.item.TridentItem) return 8;
            return 6;
        }
        return getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** 0.1.11.303 (A5): the volley's damage factor for this Wingman's weapon, {@link #weaponPower} over {@link #VOLLEY_BASE}, 0.5 to 2.5. */
    public double volleyFactor() { return Mth.clamp(weaponPower() / VOLLEY_BASE, 0.5, 2.5); }

    // ---- 0.1.11.303 (A4): aimed shots

    private int aimTicks;

    /** Ticks a ranged Wingman holds its sight on the target before a shot: a crossbow 6, a bow 8, a trident 10, a gun 6, a heavy gun 12. */
    public static int aimTicks(ItemStack weapon) {
        var item = weapon.getItem();
        if (item instanceof com.miophas.singularity_iteration.core.api.item.IWeaponItem) return heavyGun(weapon) ? 12 : 6;
        if (item instanceof CrossbowItem) return 6;
        if (item instanceof net.minecraft.world.item.TridentItem) return 10;
        return 8;
    }

    /** Client: ticks to the next shot while the Wingman holds its aim (0: not aiming). */
    public int aimLeft() { return entityData.get(DATA_AIM); }

    /**
     * The spread of a shot {@code distance} blocks off (the vanilla inaccuracy, 1 = a skeleton's at normal difficulty, about
     * 0.0075 x 1 rad per side): 0.6 point blank, 2.2 at 16 blocks. Before, every shot had 1, so far shots hit as often as near.
     */
    public static float spread(double distance) { return (float) (0.6 + Math.max(0, distance) * 0.1); }

    /** {@code dir} turned by a random spread as a vanilla projectile's (for guns, which take a direction). */
    private Vec3 scatter(Vec3 dir, float spread) {
        Vec3 d = dir.normalize();
        double k = 0.0172275 * spread;
        return d.add(getRandom().triangle(0, k), getRandom().triangle(0, k), getRandom().triangle(0, k)).scale(dir.length());
    }

    /** True for a weapon whose shot explodes (rockets, the plasma gun). */
    /** 0.1.11.229: a gun with a splash (its recoil animation is the heavy one). */
    public static boolean heavyGun(ItemStack weapon) { return splash(weapon); }

    private static boolean splash(ItemStack weapon) {
        return weapon.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_launcher
            || weapon.getItem() instanceof com.miophas.singularity_iteration.common.item.tools.mio_icif_electric_plasma_gun;
    }

    /** Aim point with a lead on the target's motion (speed 0: the current position). */
    private static Vec3 lead(LivingEntity enemy, Vec3 from, double speed) {
        Vec3 at = enemy.position().add(0, enemy.getBbHeight() * 0.55, 0);
        if (speed <= 0) return at;
        Vec3 v = enemy.getDeltaMovement();
        double t = 0;
        for (int i = 0; i < 3; i++) t = at.add(v.scale(t)).distanceTo(from) / speed;   // fixed-point on the flight time
        return at.add(v.x * t, Math.max(-0.5, v.y) * t, v.z * t);
    }

    /** 0.1.11.316 (N8): no block with a collision shape between {@code from} and {@code to}. */
    private boolean lineClear(Vec3 from, Vec3 to) {
        return level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
            net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** 0.1.11.316 (N8): true if another Wingman of the owner is near the shot line (the shot thudded into a squadmate). */
    private boolean squadInLine(ServerPlayer owner, Vec3 from, Vec3 to) {
        Vec3 seg = to.subtract(from);
        double len2 = seg.lengthSqr();
        if (len2 < 1.0E-4) return false;
        for (WingmanEntity w : WingmanService.of(owner)) {
            if (w == this || w.level() != level()) continue;
            Vec3 c = w.getBoundingBox().getCenter();
            double t = c.subtract(from).dot(seg) / len2;
            if (t <= 0 || t >= 1) continue;
            if (from.add(seg.scale(t)).distanceToSqr(c) < 0.8 * 0.8) return true;
        }
        return false;
    }

    /** True if the owner stands near the shot line from {@code from} to {@code to}. */
    private static boolean ownerInLine(ServerPlayer owner, Vec3 from, Vec3 to) {
        Vec3 seg = to.subtract(from);
        double len2 = seg.lengthSqr();
        if (len2 < 1.0E-4) return false;
        Vec3 c = owner.getBoundingBox().getCenter();
        double t = Mth.clamp(c.subtract(from).dot(seg) / len2, 0, 1);
        return from.add(seg.scale(t)).distanceToSqr(c) < 1.3 * 1.3;
    }

    /** Horizontal unit vector to the side of the target the Wingman circles on. */
    private Vec3 sideOf(LivingEntity enemy) {
        Vec3 to = enemy.position().subtract(position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        if (flat.lengthSqr() < 1.0E-4) return new Vec3(strafeSign, 0, 0);
        flat = flat.normalize();
        return new Vec3(-flat.z * strafeSign, 0, flat.x * strafeSign);
    }

    /** Degrees between the current look and the direction to {@code at}. */
    private double facingError(Vec3 at) {
        Vec3 d = at.subtract(getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        return Math.abs(Mth.wrapDegrees(yaw - facing())) + Math.abs(pitch - getXRot());
    }

    /** Turns toward {@code at} by at most {@code maxStep} degrees per tick (no snapping). */
    private void faceSmooth(Vec3 at, float maxStep) {
        Vec3 d = at.subtract(getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        float dy = Mth.clamp(Mth.wrapDegrees(yaw - facing()), -maxStep, maxStep);
        setYaw(facing() + dy);
        setXRot(getXRot() + Mth.clamp(pitch - getXRot(), -maxStep, maxStep));
    }

    /** The mob the owner hit in the last 2 s, if it is a valid target (0.1.8.4: owner focus). */
    @Nullable
    /** 0.1.11.303 (A1): melee Wingmen on the owner's called target at once; the others take the threats round it. */
    static final int RELAY_BLADES = 2;
    /** 0.1.11.307 (audit C5): blocks a blade on the call counts as nearer than it is (it keeps the call). */
    static final double RELAY_MARGIN = 2;
    private int relayIdleUntil;

    /**
     * 0.1.11.303 (A1, relay focus): the owner's call no longer turns the whole squad on one mob. Ranged Wingmen all fire on it;
     * of the melee Wingmen, the {@link #RELAY_BLADES} nearest to it take it (their blows wait for its hurt time, see {@link
     * #wasted}), the rest take the next threat round the owner, and only go on the called target when there is none.
     */
    private LivingEntity relayTarget(LivingEntity focus, ServerPlayer player, double leash) {
        if (weaponKind() == WeaponKind.RANGED) return focus;
        // 0.1.11.307 (audit C5): a blade already on the call keeps it unless two others are nearer by more than RELAY_MARGIN
        // (it peels off after a blow, and the two used to swap places, restarting their wind-ups each time); Wingmen on an
        // order or busy are not counted
        double mine = Math.sqrt(distanceToSqr(focus)) - (target == focus ? RELAY_MARGIN : 0);
        int closer = 0;
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w == this || w.level() != level() || !w.attacking() || w.weaponKind() == WeaponKind.RANGED
                || w.role == WingmanRole.GUARD) continue;   // 0.1.11.305: the guard stays by the owner
            double d = Math.sqrt(w.distanceToSqr(focus)) - (w.target == focus ? RELAY_MARGIN : 0);
            if (d < mine || d == mine && w.getId() < getId()) closer++;
        }
        if (closer < RELAY_BLADES) return focus;
        if (target != null && target != focus && !due(5) && valid(target, player, leash)) return target;
        if (target == focus && tickCount < relayIdleUntil) return focus;   // nothing else near: look again in 5 ticks, not every tick
        LivingEntity other = WingmanTactics.select(this, player, player.position(), WingmanConfig.scanRange() * scanFactor(),
            target != focus ? target : null, e -> e != focus && valid(e, player, leash));
        if (other == null) relayIdleUntil = tickCount + 5;
        return other != null ? other : focus;
    }

    /**
     * 0.1.11.303 (A1): a blow started now would land while {@code enemy} still shakes off the last one (its hurt time) and be
     * lost; the Wingman waits for it instead (two blades on one mob take turns, and a cut right after the owner's waits).
     */
    static boolean wasted(LivingEntity enemy, int impact) {
        return enemy.invulnerableTime - impact > enemy.invulnerableDuration / 2;
    }

    private LivingEntity ownerFocus(ServerPlayer player) {
        LivingEntity marked = player.getLastHurtMob();
        double leash = WingmanBoss.leash(player);   // 0.1.11.311 (P9): longer in a boss fight
        // 0.1.11.43 (G-7): the owner's hit calls the squad only on a hostile creature (a stray hit on a villager, a golem or a
        // friend's horse no longer turns every Wingman on it); a neutral one is a target when it fights the owner
        if (marked != null && marked instanceof Enemy && player.tickCount - player.getLastHurtMobTimestamp() < 40 && valid(marked, player, leash)) return marked;
        // 0.1.11.311 (P11): a mob the owner's landing shockwave or EMP marked
        LivingEntity shocked = WingmanLinkage.focus(player, leash);
        if (shocked != null && valid(shocked, player, leash)) return shocked;
        // 0.1.10.1 Fleet Datalink synergy: the creature in the owner's sights
        LivingEntity sighted = com.miophas.singularity_iteration.common.suit.quantum.QuantumSynergies.mark(player);
        return sighted instanceof Enemy && valid(sighted, player, leash * 2) ? sighted : null;
    }

    /** Nearest hostile mob within {@code range} of the owner that hunts the owner. */
    @Nullable
    private LivingEntity hunterOf(ServerPlayer player, double range) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (Mob mob : level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range), m -> m instanceof Enemy && m.getTarget() == player)) {
            if (!valid(mob, player, range + 2)) continue;
            double d = mob.distanceToSqr(player);
            if (d < bestD) { bestD = d; best = mob; }
        }
        return best;
    }

    /** 0.1.10.8: the separation push, measured every 2nd tick and reused in between. */
    private Vec3 separationPush = Vec3.ZERO;
    private int separationAt = -10;

    /** Push away from the other Wingmen closer than 2.2 blocks, so the squad does not stack up. */
    private Vec3 separation() {
        if (tickCount >= separationAt && tickCount - separationAt < 2) return separationPush;
        separationAt = tickCount;
        separationPush = measureSeparation();
        return separationPush;
    }

    private Vec3 measureSeparation() {
        Vec3 push = Vec3.ZERO;
        // 0.1.11.316 (N4): twice as firm near a target, where two blades on one mob met at the same place
        double gain = target != null && distanceToSqr(target) < 5 * 5 ? 0.16 : 0.08;
        for (WingmanEntity other : level().getEntitiesOfClass(WingmanEntity.class, getBoundingBox().inflate(2.2), w -> w != this)) {
            Vec3 away = position().subtract(other.position());
            double d = away.length();
            if (d < 1.0E-3) away = new Vec3(getId() % 2 == 0 ? 1 : -1, 0, 0);
            push = push.add(away.normalize().scale((2.2 - Math.min(2.2, d)) * gain));
        }
        // 0.1.11.316 (N3): in a fight, clear of the owner's body and head (it flew through the player's camera on its way in);
        // 0.1.11.319 (R3): out of a fight too, closer in (the tight guard places are 1.4 blocks out)
        ServerPlayer owner = ownerPlayer();
        double clear = target != null ? OWNER_CLEAR : OWNER_CLEAR_CALM;
        if (owner != null && owner.level() == level()) {
            Vec3 me = getBoundingBox().getCenter();
            Vec3 near = new Vec3(owner.getX(), Mth.clamp(me.y, owner.getY(), owner.getEyeY() + 0.3), owner.getZ());
            Vec3 away = me.subtract(near);
            double d = away.length();
            if (d < clear) {
                if (d < 1.0E-3) away = new Vec3(0, 1, 0);
                push = push.add(away.normalize().scale((clear - d) * 0.22));
            }
        }
        return push;
    }

    /** 0.1.11.316 (N3): blocks a fighting Wingman keeps from its owner's body. */
    static final double OWNER_CLEAR = 1.8;
    /** 0.1.11.319 (R3): out of a fight. */
    static final double OWNER_CLEAR_CALM = 1.2;
    /** 0.1.11.319 (R3): degrees per tick the slow formation turns after the owner's view (a look back swung every place
     * through the owner's head; now the places go round). */
    static final float FORMATION_TURN = 8;
    private float formationYaw = Float.NaN;
    private int formationYawAt = -1;
    private float brakeScatter;

    /**
     * Escort place of this Wingman: behind and to the side of the owner, at shoulder height; 0.1.11.51 (F2): with speed it
     * follows the flight direction and opens into a V ({@link WingmanFlight#place}); in airborne Special Maneuver V2 flight
     * it tilts in 3D pitch &amp; bank roll and scatters onto combat flanking arcs on Palm Air-Brake ({@link WingmanFlight#place3D}).
     */
    private Vec3 formation(ServerPlayer player) {
        // 0.1.8.4: tighter guard when the owner is below 40 % health
        double k = player.getHealth() < player.getMaxHealth() * 0.4F ? 0.6 : 1.0;
        boolean fresh = formationYawAt != tickCount;
        boolean specialAir = ownerAirborne && !ground() && com.miophas.singularity_iteration.common.suit.ManeuverMode.isArmed(player);
        if (fresh) {   // 0.1.11.319 (R3)
            formationYawAt = tickCount;
            float view = player.getYRot();
            // 0.1.11.322 (S4): an owner standing and looking round keeps the formation where it is; it turns after the view has
            // been far off for a second, or when the owner moves (it circled the owner with every look before)
            boolean moving = ownerStill < FORMATION_HOLD_STILL;
            float off = Float.isNaN(formationYaw) ? 0 : Math.abs(Mth.wrapDegrees(view - formationYaw));
            viewOffTicks = off > FORMATION_REANCHOR ? viewOffTicks + 1 : 0;
            if (Float.isNaN(formationYaw)) formationYaw = view;
            else if (moving || viewOffTicks >= FORMATION_REANCHOR_TICKS || formationTurning) {
                formationTurning = !moving && off > 2;   // a re-anchor turns all the way round once it has started
                formationYaw = Mth.approachDegrees(formationYaw, view, FORMATION_TURN);
            }
            float wantScatter = specialAir && com.miophas.singularity_iteration.common.suit.ManeuverMode.airBraking(player) ? 1.0F : 0.0F;
            brakeScatter += (wantScatter - brakeScatter) * (wantScatter > brakeScatter ? 0.35F : 0.12F);
            if (brakeScatter < 0.005F) brakeScatter = 0F;
        }
        Vec3 at = Double.isNaN(ownerFloor) ? player.position() : new Vec3(player.getX(), ownerFloor, player.getZ());
        Vec3 post = specialAir
            ? WingmanFlight.place3D(player.position(), formationYaw, speedStarved ? Vec3.ZERO : ownerVelocity,
                com.miophas.singularity_iteration.common.suit.ManeuverMode.bankRollOf(player), slot, k, brakeScatter)
            : WingmanFlight.place(at, formationYaw, speedStarved ? Vec3.ZERO : ownerVelocity, slot, k);
        // Low-ceiling / doorway crouch: if the shoulder-height post hits a roof, drop to the owner's level. 0.1.11.322 (S11): the
        // change waits a few ticks and eases over half a second (the squad bobbed under every tree and door frame)
        Vec3 low = new Vec3(post.x, at.y + 0.25, post.z);
        if (fresh) {
            boolean want = !WingmanTactics.free(level(), post) && WingmanTactics.free(level(), low);
            crouchVote = want == crouchWant ? 0 : crouchVote + 1;
            if (crouchVote >= CROUCH_VOTE || want && !WingmanTactics.free(level(), post.lerp(low, crouchMix))) { crouchWant = want; crouchVote = 0; }
            crouchMix = (float) Mth.clamp(crouchMix + (crouchWant ? CROUCH_EASE : -CROUCH_EASE), 0, 1);
        }
        return crouchMix <= 0 ? post : post.lerp(low, crouchMix);
    }

    /** 0.1.11.322 (S4): ticks the owner stands before the formation holds its heading; view offset and time that re-anchor it. */
    static final int FORMATION_HOLD_STILL = 10, FORMATION_REANCHOR_TICKS = 20;
    static final float FORMATION_REANCHOR = 75;
    private int viewOffTicks;
    private boolean formationTurning;
    /** 0.1.11.322 (S11): ticks a ceiling change must last, and the share of the crouch eased in per tick. */
    static final int CROUCH_VOTE = 4;
    static final float CROUCH_EASE = 0.1F;
    private boolean crouchWant;
    private int crouchVote;
    private float crouchMix;

    /**
     * Steers the velocity to {@code goal} with a limited acceleration; climbs over obstacles. 0.1.11.222 (G2): by way of the
     * navigator: straight when the body fits along the line, else along a grid path ({@link WingmanNav}).
     */
    private void steer(Vec3 goal, double speed, @Nullable ServerPlayer player) {
        Vec3 aim = nav.aim(goal);
        double left = aim == goal ? -1 : nav.remaining(goal);
        // 0.1.11.224 (G5): the stall monitor of every steer (before, only the formation flight had one)
        // 0.1.11.316 (N7): a goal of a target keeps the steps while it moves with the target
        unstick(stuck.track(position(), goal, left < 0 ? position().distanceTo(goal) : left, target != null ? target.getId() : WingmanStuck.NO_KEY), player);
        Vec3 back = stuck.backOff();
        if (back != null) { steerTo(back, speed, player); return; }
        steerTo(aim, speed, player, left);
    }

    /**
     * 0.1.11.224 (G5): the steps of a stall ({@link WingmanStuck}): search again round the place, back off, give up the
     * target (no target for 10 s) or an order whose point cannot be reached, and last (decision six A) the jump back to the
     * owner when the owner does not see this Wingman.
     */
    private void unstick(WingmanStuck.Action action, @Nullable ServerPlayer player) {
        switch (action) {
            case REPLAN -> nav.penalize(blockPosition());
            case GIVE_UP -> {
                if (target != null) { perception.ban(target); target = null; }
                else if (order == WingmanOrder.MOVE || order == WingmanOrder.HOLD || order == WingmanOrder.SUPPRESS) clearOrder();
            }
            case RECALL -> {
                if (player != null && player.level() == level() && !player.hasLineOfSight(this)) catchUp(player);
            }
            default -> { }
        }
    }

    private void steerTo(Vec3 goal, double speed, @Nullable ServerPlayer player) { steerTo(goal, speed, player, -1); }

    /**
     * The steer to a point the body reaches (a goal or a waypoint the navigator gave). {@code left}: the distance left along
     * the path when {@code goal} is a waypoint (the Wingman brakes for the end of the path, not for each waypoint), or -1.
     */
    private void steerTo(Vec3 goal, double speed, @Nullable ServerPlayer player, double left) {
        if (ground()) { steerOnFoot(goal, speed, player, left); return; }   // 0.1.11.226 (G3)
        Vec3 to = goal.subtract(position());
        double dist = to.length();
        double brake = left > dist ? left : dist;
        double top = Math.min(speed, brake * 0.3);
        // 0.1.11.316 (N2): in a fight, no faster than it can stop in the distance left (at combat speed it overshot a target by
        // a block or two and flew through it)
        if (target != null) top = Math.min(top, Math.sqrt(2 * ACCEL * 0.8 * brake));
        Vec3 want = dist < 1.0E-3 ? Vec3.ZERO : to.scale(top / dist);
        want = WingmanTactics.avoid(this, want.add(separation()));   // 0.1.9.1: look ahead, climb or slide past walls
        Vec3 v = getDeltaMovement();
        Vec3 dv = want.subtract(v);
        if (dv.lengthSqr() > ACCEL * ACCEL) dv = dv.normalize().scale(ACCEL);
        v = v.add(dv);
        v = wallAndCeiling(v);   // 0.1.11.221: climb only where it helps, never into the ceiling
        setDeltaMovement(v);
        faceFlight(v, player);
    }

    /** Without a target the Wingman looks where it flies, or slowly the way its owner looks when it hovers. */
    private void faceFlight(Vec3 v, @Nullable ServerPlayer player) {
        if (target != null) return;
        if (v.horizontalDistanceSqr() > 0.02) faceSmooth(getEyePosition().add(v.x, 0, v.z), 20);
        else if (player != null) watch(player, WingmanPoise.TURN_WATCH);   // 0.1.11.323 (B3): it turned with the owner's view
    }

    // ---- the watch (0.1.11.323, escort audit B3, decision "outward sectors")
    //
    // A Wingman that hovers or stands at its place looks out along its own sector, outward from the formation (front pair 30
    // degrees off the heading, outer pair 75), and sweeps its head 25 degrees to each side with pauses; an untargeted hostile
    // within 16 blocks turns its head at once; every 8 to 15 seconds it looks back at its owner for half a second.

    private int watchThreatId = -1, watchScanAt, ownerLookUntil = -1, ownerLookAt = -1;

    private void watch(ServerPlayer player, float rate) {
        if (tickCount >= watchScanAt) {
            watchScanAt = tickCount + WingmanPoise.THREAT_SCAN;
            LivingEntity near = null;
            double best = WingmanPoise.THREAT_RANGE * WingmanPoise.THREAT_RANGE;
            for (net.minecraft.world.entity.Mob m : level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    getBoundingBox().inflate(WingmanPoise.THREAT_RANGE), e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive())) {
                double d = m.distanceToSqr(this);
                if (d < best && hasLineOfSight(m)) { best = d; near = m; }
            }
            watchThreatId = near == null ? -1 : near.getId();
        }
        if (ownerLookAt < 0) ownerLookAt = tickCount + WingmanPoise.OWNER_LOOK_MIN + getRandom().nextInt(WingmanPoise.OWNER_LOOK_MAX - WingmanPoise.OWNER_LOOK_MIN);
        if (tickCount >= ownerLookAt) {
            ownerLookUntil = tickCount + WingmanPoise.OWNER_LOOK_TICKS;
            ownerLookAt = tickCount + WingmanPoise.OWNER_LOOK_MIN + getRandom().nextInt(WingmanPoise.OWNER_LOOK_MAX - WingmanPoise.OWNER_LOOK_MIN);
        }
        net.minecraft.world.entity.Entity threat = watchThreatId < 0 ? null : level().getEntity(watchThreatId);
        float want, pitch = getXRot() * 0.8F;
        if (threat != null && threat.isAlive()) {
            Vec3 d = threat.getEyePosition().subtract(getEyePosition());
            want = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            rate = WingmanPoise.TURN_THREAT;
        } else if (tickCount < ownerLookUntil) {
            Vec3 d = player.getEyePosition().subtract(getEyePosition());
            want = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        } else {
            float heading = Float.isNaN(formationYaw) ? player.getYRot() : formationYaw;
            want = WingmanPoise.watchYaw(heading, slot, level().getGameTime());
        }
        setYaw(facing() + Mth.clamp(Mth.wrapDegrees(want - facing()), -rate, rate));
        setXRot(Mth.clamp(pitch, -60, 60));
    }

    private void face(Vec3 at) {
        Vec3 d = at.subtract(getEyePosition());
        setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
    }

    /**
     * The way the Wingman looks and aims (its head). 0.1.11.47 (motion audit M4): the head turns first, the body follows at
     * {@link #BODY_TURN} degrees per tick (before, both snapped together, up to 45 degrees in a tick of combat).
     */
    float facing() { return yHeadRot; }

    /** Most degrees per tick the body turns after the head. */
    static final float BODY_TURN = 18.0F;

    /** 0.1.11.52 (P0): most degrees between the head and the body (the body is pulled along beyond it). */
    static final float NECK = 75.0F;

    private void setYaw(float yaw) {
        yHeadRot = yaw;
        float body = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -BODY_TURN, BODY_TURN);
        float neck = Mth.wrapDegrees(yaw - body);
        if (Math.abs(neck) > NECK) body = yaw - Math.copySign(NECK, neck);
        setYRot(body);
        yBodyRot = body;
    }

    /**
     * 0.1.9.1 thruster boost: an impulse along {@code dir} (flattened, a little upwards), with a
     * flare on the clients and a short burst sound. Has a cooldown.
     */
    private void boost(Vec3 dir) {
        if (boostCooldown > 0) return;
        if (ground() && onGround()) { groundSkate(dir, 0.9, 6); return; }   // 0.1.11.226 (G3): on foot a thruster skate
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        if (flat.lengthSqr() < 1.0E-4) flat = new Vec3(strafeSign, 0, 0);
        // 0.1.11.221 (G1): the upward kick only as far as the room above allows (it hit the ceiling in a cave)
        WingmanSpace.Room here = WingmanSpace.of(this);
        double up = here.kind().confined() ? Math.min(0.38, Math.max(0, here.headroom() - 0.5) * 0.3) : 0.38;
        Vec3 impulse = WingmanTactics.avoid(this, flat.normalize().scale(1.1).add(0, up, 0));
        setDeltaMovement(getDeltaMovement().scale(0.3).add(impulse));
        boostCooldown = Math.round(BOOST_COOLDOWN * modules.boost());   // 0.1.11.312 (P6): phase jump drive
        entityData.set(DATA_BOOSTS, entityData.get(DATA_BOOSTS) + 1);
        level().playSound(null, getX(), getY(), getZ(), mio_icif_sounds.WINGMAN_BOOST.get(), SoundSource.NEUTRAL, 0.7F,
            0.95F + getRandom().nextFloat() * 0.1F);
    }

    /** Publishes the target for the lock-on effect; a new lock beeps once. */
    private void syncTarget(ServerLevel world) {
        int id = target != null && target.isAlive() && state() == ACTIVE ? target.getId() : -1;
        if (id == entityData.get(DATA_TARGET)) return;
        boolean fresh = id >= 0 && tickCount - lastGlare >= GLARE_REST;
        // 0.1.11.58 (P6): the kill of the last target and a new lock are called
        int before = entityData.get(DATA_TARGET);
        if (before >= 0 && world.getEntity(before) instanceof LivingEntity old && old.isDeadOrDying()) {
            // 0.1.11.302: the kill line is said when it dies (WingmanImpact), here only the flourish
            // 0.1.11.229: now and then a flourish; 0.1.11.317 (T7): also on the last kill of a group (the next target is far off)
            boolean lastOfGroup = id < 0 || target == null || target.distanceToSqr(old) > 8 * 8;
            if (lastOfGroup && getRandom().nextFloat() < FLOURISH_CHANCE) act(WingmanStrikes.Action.FLOURISH);
        }
        if (id >= 0 && target != null) WingmanCallouts.say(this, WingmanCallouts.Kind.LOCK, target.getName());
        entityData.set(DATA_TARGET, id);
        // 0.1.11.52 (P0, decision one A): a new lock starts with a stare: the Wingman stops, turns its head on the enemy and
        // holds it there for GLARE ticks before the first attack (at most once per GLARE_REST ticks, so a fight that
        // switches targets does not stall)
        // Skip the 6-tick stare for urgent threats (fusing Creeper or mob actively hurting the owner)
        boolean urgent = target instanceof net.minecraft.world.entity.monster.Creeper c && (c.isIgnited() || c.getSwellDir() > 0);
        if (!urgent && target != null && owner != null) {
            ServerPlayer op = world.getServer().getPlayerList().getPlayer(owner);
            if (op != null && op.getLastHurtByMob() == target && op.tickCount - op.getLastHurtByMobTimestamp() < 40) urgent = true;
        }
        if (fresh && !urgent) { glareTicks = GLARE; lastGlare = tickCount; }
        if (id < 0 || urgent) glareTicks = 0;
        station = null;
        hitPause = 0;   // 0.1.11.46: a new target starts without the pause of the last hit
        freeze = 0;     // 0.1.11.302: nor its hit-stop
        aimTicks = 0;   // 0.1.11.303: nor its aim
        entityData.set(DATA_AIM, (byte) 0);
        strike = WingmanStrikes.Action.NONE;   // 0.1.11.229: a wind-up does not carry over to the next target
        if (id < 0) entityData.set(DATA_COVER, (byte) 0);
        slamPhase = 0;
        if (id >= 0) world.playSound(null, getX(), getY(), getZ(), mio_icif_sounds.WINGMAN_LOCK.get(), SoundSource.NEUTRAL, 0.5F, 1.0F);
    }

    /** 0.1.11.316 (N5): blocks behind the owner where a catch-up jump comes out. */
    static final double CATCH_UP_BACK = 3.0;

    private void catchUpFlash(Vec3 at) {
        if (!(level() instanceof ServerLevel world)) return;
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + getBbHeight() * 0.5, at.z, 14, 0.3, 0.4, 0.3, 0.15);
        world.sendParticles(ParticleTypes.FLASH, at.x, at.y + getBbHeight() * 0.5, at.z, 1, 0, 0, 0, 0);
        world.playSound(null, at.x, at.y, at.z, mio_icif_sounds.WINGMAN_BOOST.get(), SoundSource.NEUTRAL, 0.5F, 1.3F);
    }

    // ---- 0.1.11.319 (Wingman review 4, batch 1: travel)

    /** Ticks a spectating owner is waited for (30 s), and the game tick of the Wingman's last server tick. */
    static final int SPECTATOR_GRACE = 600;
    private int spectatorTicks;
    private long lastTickedAt = Long.MIN_VALUE;
    /** A Wingman that has not ticked for this many ticks while its owner is away is left behind in an unloaded place. */
    static final int LEFT_BEHIND_TICKS = 40;

    /**
     * 0.1.11.319 (R1): from the owner's side (WingmanService, every second): a following Wingman that has stopped ticking (its
     * chunk fell out of the simulation distance after a teleport, or the owner outran it) or is beyond {@link #CATCH_UP}
     * jumps back to the owner. A Wingman on an order, piloted, guarding, rescuing or in a special flight stays. True when it
     * jumped.
     */
    boolean pullUp(ServerPlayer player) {
        if (state() != ACTIVE || level() != player.level() || !player.isAlive() || player.isSpectator()) return false;
        if (order != WingmanOrder.NONE || pilot != null || deathGuard || rescuing() || cleanSlate >= 0 || swapPhase != SWAP_NONE
            || finisherTicks > 0 || fallBackTicks > 0) return false;
        long now = level().getGameTime();
        boolean frozen = lastTickedAt != Long.MIN_VALUE && now - lastTickedAt > LEFT_BEHIND_TICKS;
        if (!frozen && distanceToSqr(player) <= CATCH_UP * CATCH_UP) return false;
        catchUp(player);
        lastTickedAt = now;
        return true;
    }

    /**
     * 0.1.11.319 (R4, decision two): the owner's clicks pass through their own Wingmen (set by the client: the local player owns
     * it and is not sneaking), so it never eats a block placement, a dig or a door; sneaking picks it as before.
     */
    public static java.util.function.Predicate<WingmanEntity> PASS_THROUGH = w -> false;

    @Override
    public boolean isPickable() {
        return super.isPickable() && !(level().isClientSide && PASS_THROUGH.test(this));
    }

    private void catchUp(ServerPlayer player) {
        // 0.1.11.316 (N5): it comes in from behind the owner's back, out of sight, and flies on into its place, with a flash
        // and the thruster sound where it left and where it comes out (it popped up beside the owner without a sound)
        Vec3 back = Vec3.directionFromRotation(0, player.getYRot()).scale(-CATCH_UP_BACK);
        Vec3 at = player.position().add(back).add(0, 1.5, 0);
        boolean open = level().clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), at, net.minecraft.world.level.ClipContext.Block.COLLIDER,
            net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
        if (!open || !level().noCollision(getType().getDimensions().makeBoundingBox(at)) || !WingmanSpace.hazardFree(level(), player, at)) at = formation(player).add(0, 1.5, 0);
        if (!level().noCollision(getType().getDimensions().makeBoundingBox(at))) {
            Vec3 safe = WingmanService.dropInPoint(player);
            if (safe == null) return;
            at = safe;
        }
        catchUpFlash(position());
        teleportTo(at.x, at.y, at.z);
        catchUpFlash(at);
        nav.reset();   // 0.1.11.222: the old path starts somewhere else
        stuck.reset();
        setDeltaMovement(ownerVelocity);   // 0.1.11.50: it arrives at the owner's speed (it stopped dead before and fell behind again)
        stuckTicks = 0;
        stuckBest = Double.MAX_VALUE;
    }

    // ---- return home
    /** Starts the flight home. A message, if any, goes to the owner. */
    void startReturn(@Nullable Component message) {
        if (state() == RETURNING || state() == DOWNED || secured) return;
        dropCargo();
        clearOrder();
        setState(RETURNING);
        if (message != null && level() instanceof ServerLevel world && owner != null) {
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(owner);
            if (player != null) player.displayClientMessage(message, true);
        }
    }

    private void tickReturn(ServerLevel world) {
        mio_icif_armory home = loadedArmory(world);
        // 0.1.11.293: back to the pod or the hangar pad of this suit, else the Armory
        Vec3 dock = home == null ? null : home.wingmanTopFor(set);
        boolean near = home != null && home.getLevel() == world && dock.distanceToSqr(position()) < 160 * 160;
        if (near) {
            Vec3 top = dock;
            steer(top, CRUISE, null);
            if (top.distanceToSqr(position()) < 2.0 * 2.0 || stateTicks > 400) {
                world.playSound(null, top.x, top.y, top.z, mio_icif_sounds.ARMORY_LATCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                secure();
                discard();
            }
            return;
        }
        // far away or in a different dimension: climb out, then the Armory recalls the suit
        setDeltaMovement(getDeltaMovement().scale(0.8).add(0, 0.12, 0));
        if (stateTicks > 30) {
            world.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
            world.playSound(null, getX(), getY(), getZ(), mio_icif_sounds.ARMORY_LAUNCH.get(), SoundSource.NEUTRAL, 1.0F, 1.2F);
            secure();
            discard();
        }
    }

    /** Lets go of a Fulton cargo in the air; the cargo gets 10 s of Slow Falling. */
    private void dropCargo() {
        for (Entity cargo : getPassengers()) {
            if (cargo instanceof LivingEntity living) {
                living.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 200));
            }
        }
        ejectPassengers();
    }

    /**
     * Puts every item back: the Armory first (suit {@link #set}), then the owner inventory, then
     * the ground at this Wingman. Runs at most once. The Armory chunk can load for it.
     * 0.1.10.5: closes the sortie, so a saved copy of this Wingman cannot bring the items back.
     */
    void secure() {
        if (secured || !(level() instanceof ServerLevel world)) return;
        flushSwap();   // 0.1.11.54: pieces of a swap in flight go back to the suit (or home) with the rest
        secured = true;
        WingmanSorties ledger = WingmanSorties.get(world.getServer());
        if (ledger != null) ledger.close(sortie);
        try {
            dropCargo();
        } catch (RuntimeException e) {
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.error("Wingman {}: dropping the cargo failed", getUUID(), e);
        }
        mio_icif_armory home = null;
        try {
            if (armory != null) {
                ServerLevel level = world.getServer().getLevel(armory.dimension());
                if (level != null && level.isInWorldBounds(armory.pos()) && level.getBlockEntity(armory.pos()) instanceof mio_icif_armory a
                    && owner != null && owner.equals(a.owner())) home = a;   // 0.1.11.307 (audit S4): only its owner's Armory
            }
        } catch (RuntimeException e) {
            // the items go to the owner or the ground instead
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.error("Wingman {}: the Armory at {} cannot be reached", getUUID(), armory, e);
        }
        ServerPlayer player = owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
        // 0.1.11.307 (audit S3): never into the inventory of a dead owner (it is dropped on respawn without keepInventory)
        if (player != null && (!player.isAlive() || player.isRemoved())) player = null;
        long repairUntil = shotDown ? world.getGameTime() + WingmanConfig.repairTicks() : 0;
        // 0.1.11.309 (audit U4): the owner's squad view keeps a card of the shot-down Wingman with its repair time
        if (shotDown && owner != null && repairUntil > world.getGameTime()) WingmanCommands.noteDown(owner, getUUID(), set, armory, repairUntil);
        // 0.1.11.311 (P5) Fill; 0.1.11.321: also with the repair turned off in the config (it was scheduled with the card)
        if (shotDown && owner != null) WingmanReinforce.schedule(owner, armory);
        int toArmory = 0, toPlayer = 0, toGround = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack stack = getItemBySlot(p.slot);
            if (stack.isEmpty()) continue;
            setItemSlot(p.slot, ItemStack.EMPTY);
            if (repairUntil > 0) WingmanRepair.stamp(stack, repairUntil);   // 0.1.11.307 (audit S5): the repair goes with the gear
            ItemStack rest = home != null ? home.store(set, p, stack) : stack;
            if (rest.isEmpty()) { toArmory++; continue; }
            if (player != null && player.getInventory().add(rest) && rest.isEmpty()) { toPlayer++; continue; }
            if (!rest.isEmpty()) {
                spawnAtLocation(rest);
                toGround++;
            }
        }
        if (shotDown) tellShotDown(world, home, toPlayer, toGround);
        if (home != null && reserve > 0) {
            // 0.1.11.41: the reserve that was not flown goes back (as far as the Armory has room; without the Armory it is lost)
            home.getEnergyStorageInternal().generateEnergyInternal(reserve, false);
        }
        reserve = 0;
        if (home != null) home.recordReturn(set, kills, shotDown);   // 0.1.11.312 (P12)
        if (home != null && shotDown) home.startRepair(set);   // 0.1.11.304 (C1): the row shows it at once (the pieces carry it)
        if (home != null) {
            home.releaseDeployed(set, sortie);   // 0.1.11.39 (G-1)
            home.markStorageChanged();
        }
    }

    /**
     * 0.1.10.5: the sortie check when this Wingman enters a level (server; see
     * {@link WingmanSorties}). False for a copy: a captured Wingman released after its suit went
     * home, or a second Wingman of a sortie that is in flight. A copy loses its items without a
     * drop and must not enter. A Wingman saved before 0.1.10.5 gets a token now.
     */
    boolean admit() {
        if (secured || !(level() instanceof ServerLevel world)) return !secured;
        WingmanSorties ledger = WingmanSorties.get(world.getServer());
        if (ledger == null) return true;
        if (sortie == null) {
            sortie = UUID.randomUUID();
            ledger.adopt(sortie, getUUID());
            return true;
        }
        WingmanSorties.Status status = ledger.status(sortie);
        boolean twin = WingmanService.flying(owner, sortie, this);
        if (status == WingmanSorties.Status.CLOSED || twin) {
            voidCopy(world, twin ? "a Wingman of this sortie is in flight" : "the suit of this sortie went home");
            return false;
        }
        if (status == WingmanSorties.Status.UNKNOWN) ledger.adopt(sortie, getUUID());
        else ledger.rebind(sortie, getUUID());
        return true;
    }

    /** Empties a copy without a drop: its items exist elsewhere (the Armory, the first Wingman). */
    private void voidCopy(ServerLevel world, String reason) {
        secured = true;                 // remove() and die() must not send these items home
        reserve = 0;                    // 0.1.11.41: nor its reserve (the real Wingman has it)
        setSilent(true);
        for (EquipmentSlot s : EquipmentSlot.values()) setItemSlot(s, ItemStack.EMPTY);
        com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.warn(
            "Wingman {} (owner {}, sortie {}) is a copy and was turned away without its items: {}", getUUID(), owner, sortie, reason);
        ServerPlayer player = owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
        if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.copy_removed"), false);
    }

    /**
     * 0.1.10.5: a tick of this Wingman threw ({@link WingmanTickGuard}). On the server the suit
     * goes home and the Wingman leaves, instead of a crash that the world would hit again at
     * every load. On a client nothing happens (the server decides).
     */
    void fault(Throwable error) {
        if (level().isClientSide || isRemoved()) return;
        if (level() instanceof ServerLevel world && owner != null) {
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(owner);
            if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.fault"), false);
        }
        discard();   // remove() sends the suit home
    }

    // ------------------------------------------------------------------ damage, death, removal
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (protectedReturn && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Entity attacker = source.getEntity();
        if (attacker != null && owner != null && (owner.equals(attacker.getUUID())
                || attacker instanceof WingmanEntity w && owner.equals(w.owner))) return false;
        if (!WingmanFriendly.mayHurt(attacker, this)) return false;   // 0.1.11.307 (audit S8): pvp off, or the same team
        // merged: #51's out-of-combat timer and suit-synergy damage scaling, then #53's reactive side-dodge on a solid blow
        outOfCombatTicks = 0;
        float scaled = amount * WingmanSuitSynergy.damageMultiplier(this);
        // 0.1.11.312 (P6): the modules of the suit against kinds of damage, and the thermal camouflage's misses
        if (!level().isClientSide) {
            if (source.is(DamageTypeTags.IS_PROJECTILE)) scaled *= modules.projectileTaken();
            if (source.is(DamageTypeTags.IS_EXPLOSION)) scaled *= modules.blastTaken();
            if (source.is(DamageTypeTags.IS_FIRE)) scaled *= modules.fireTaken();
            if (modules.dodge() > 0 && attacker != null && getRandom().nextFloat() < modules.dodge()) return false;
            lastHurtTick = tickCount;
        }
        float shieldBefore = getAbsorptionAmount();
        boolean hit = super.hurt(source, scaled);
        if (hit && !level().isClientSide && isAlive() && state() != DOWNED) {
            afterHit(attacker, scaled);   // 0.1.11.304 (C3, C5)
            // 0.1.11.318 (T3): the shield breaking shows and sounds; a heavy blow staggers it
            if (shieldBefore > 0 && getAbsorptionAmount() <= 0) shieldBroke();
            if (WingmanTension.heavy(scaled, getMaxHealth()) && tickCount - reeledAt >= WingmanTension.STAGGER_GAP && finisherTicks <= 0
                    && action() != WingmanStrikes.Action.SLAM_RISE && action() != WingmanStrikes.Action.SLAM_FALL) {
                reeledAt = tickCount;
                act(WingmanStrikes.Action.REELED);
            }
            syncVitals(false);
        }
        // Reactive ground thruster side-dodge for SlashBlade Wingmen when taking a solid melee blow
        if (hit && !level().isClientSide && weaponKind() == WeaponKind.BLADE && onGround()
                && skateTicks == 0 && boostCooldown == 0 && scaled >= 2.0F && attacker instanceof LivingEntity threat) {
            Vec3 away = position().subtract(threat.position());
            Vec3 side = new Vec3(-away.z * strafeSign, 0, away.x * strafeSign);
            strafeSign = -strafeSign;
            groundSkate(side.add(away.scale(0.35)), 0.85, 5);
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !secured) {
            // 0.1.11.304 (C1): a fatal hit shoots it down: it falls smoking, its gear goes home and is repaired for 2 minutes
            // (it used to break off at 1 health and limp home)
            shootDown(source);
            return;
        }
        secure();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        try {
            if (!level().isClientSide && reason.shouldDestroy()) secure();
        } catch (RuntimeException e) {
            // 0.1.10.5: the removal itself must go through, or the error comes back every tick
            com.miophas.singularity_iteration.common.Singularity_Iteration.LOGGER.error("Wingman {}: sending the suit home failed", getUUID(), e);
        } finally {
            super.remove(reason);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) { }

    // ------------------------------------------------------------------ movement
    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) move(MoverType.SELF, getDeltaMovement());
    }

    @Override
    public boolean isPushable() { return false; }

    /** No portals: the owner registry and the item return work in one dimension. */
    @Override
    public boolean canUsePortal(boolean allowPassengers) { return false; }

    @Override
    public boolean canBeLeashed() { return false; }

    @Override
    public boolean canTakeItem(ItemStack stack) { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() { return null; }

    @Override
    protected boolean canAddPassenger(Entity passenger) { return false; }   // 0.1.11.43: no Fulton cargo any more

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0, -passenger.getBbHeight() - 0.15, 0);   // the cargo hangs below
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        if (owner != null && (owner.equals(other.getUUID()) || other instanceof WingmanEntity w && owner.equals(w.owner))) return true;
        return super.isAlliedTo(other);
    }

    /**
     * The owner crouches and uses an empty hand on the Wingman: it returns home. 0.1.10.5: an item
     * used on a Wingman does nothing and goes no further (no {@code interactLivingEntity}), so mob
     * capture tools cannot take it (see also {@link WingmanService#onInteract}).
     */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (owner != null && owner.equals(player.getUUID()) && player.isSecondaryUseActive() && player.getItemInHand(hand).isEmpty()) {
            if (!level().isClientSide) startReturn(Component.translatable("message.mio_icif.wingman.recalled", 1));
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.CONSUME;
        return InteractionResult.PASS;
    }

    // ------------------------------------------------------------------ client effects

    // 0.1.10.11 client animation state: the flight factor and the landing blend are filtered per
    // tick and read with the partial tick (before, the lean and the arms jumped at every tick with
    // the raw speed of the last tick); the slash counter starts the arm cut.
    private float flight, flightO, land, landO;
    private int seenSlash = Integer.MIN_VALUE, slashStart = -100, slashKind;
    // 0.1.10.13: combat (a target is locked: the weapon guard, the aim) and the recoil of firing, both
    // filtered per tick like the flight factor; the recoil holds while shots keep coming, so a fast gun
    // gives a steady braced pose instead of a kick every 2 ticks
    private float combat, combatO, recoil, recoilO;
    // 0.1.11.44 (motion audit M0, M-4): the smoothed horizontal velocity in the body frame (forward, right), for the lean
    private float moveF, moveFO, moveR, moveRO;
    // 0.1.11.45 (M1): the smoothed climb, turn rate and braking, and the tick of the last thruster boost (the leg tuck)
    private float moveU, moveUO, turn, turnO, brake, brakeO;
    private int seenBoosts = Integer.MIN_VALUE, boostAt = -100;
    /** 0.1.11.51 (F2): the smoothed weight of the high-speed pose, and its smoothing per tick. */
    private float prone, proneO;
    static final float PRONE_SMOOTH = 0.12F;
    // 0.1.11.47 (M4): the ticks of the last touchdown and take-off (the cushion, the push-off)
    private boolean wasDown;
    private int landedAt = -100, tookOffAt = -100;
    /** Smoothing per tick of the turn rate and the braking (the attitude test checks them as the entity uses them). */
    public static final float TURN_SMOOTH = 0.20F, BRAKE_SMOOTH = 0.15F;   // 0.1.11.323 (B5): the turn rate was smoothed by 0.10
    // 0.1.11.323 (escort B1, B2): the forward acceleration, the pitch spring and its last value, the ready-hover weight, the
    // station-keeping corrections (start, side, count, next), the brace
    private float accelF, lastRawF, pitchSO, ready, readyO, brace, braceO;
    private final float[] pitchSpring = new float[2];
    private int joltAt = -1000, joltSide = 1, nextJolt = -1;
    private long joltN;
    private int seenShots = Integer.MIN_VALUE, lastShot = -100, shotCooldown = 20;
    /** The recoil holds this many ticks after a shot (a gun firing faster keeps a steady braced pose). */
    private static final int RECOIL_HOLD = 8;

    // 0.1.11.52 (P0, decision three A): the idle glances of this Wingman (client), spaced from the other Wingmen's
    private final WingmanGlance glance = new WingmanGlance();
    private static final WingmanGlance.Shared GLANCES = new WingmanGlance.Shared();

    /** Client: the idle glance as a head offset {yaw, pitch}, radians (0.1.11.52). */
    public float[] glance(float partialTick) { return glance.offset(partialTick); }

    /** Client: what an idle glance looks at: a creature just hurt, else the nearest one (not a Wingman), or null. */
    @Nullable
    private float[] glancePick() {
        if (getRandom().nextFloat() < 0.3F) return null;   // now and then just a look round
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12),
                e -> e != this && e.isAlive() && !(e instanceof WingmanEntity))) {
            double score = distanceToSqr(e) - (e.hurtTime > 0 ? 1000 : 0);
            if (score < bestScore) { bestScore = score; best = e; }
        }
        if (best == null) return null;
        Vec3 d = best.getEyePosition().subtract(getEyePosition());
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - yBodyRot);
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        return new float[]{yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD};
    }

    // 0.1.11.58 (P6): battle damage on the client: sparks below half durability, smoke and an unsteady flight below a quarter
    private int damageLevel;

    /** Client: the damage level of the worst worn armour piece ({@link WingmanPose#damageLevel}). */
    public int damageLevel() { return damageLevel; }

    /** Client: the unsteady flight of a badly damaged suit, {pitch, roll} degrees. */
    public float[] damageShake(float partialTick) {
        return WingmanPose.damageShake(tickCount + partialTick, damageLevel, 1 - landBlend(partialTick));
    }

    /** 0.1.11.62: true when the client draws the classic flight effects (set by the client setup; the client option). */
    public static java.util.function.BooleanSupplier CLASSIC_FX = () -> true;

    private void tickDamageFx() {
        if (tickCount % 10 == 0) {
            float worst = 1;
            for (ArmoryPiece p : ArmoryPiece.VALUES) {
                ItemStack s = getItemBySlot(p.slot);
                if (!p.isArmor() || !wears(s)) continue;
                worst = Math.min(worst, (s.getMaxDamage() - s.getDamageValue()) / (float) s.getMaxDamage());
            }
            // 0.1.11.318 (T3): the health left counts too (a suit in good repair that has lost most of its health smokes)
            damageLevel = WingmanPose.damageLevel(WingmanTension.worst(getHealth() / Math.max(1, getMaxHealth()), worst));
        }
        var r = getRandom();
        // 0.1.11.318 (T3): low on flight time, the thrusters cough smoke when they cut out
        if (lowPower() && !landed() && WingmanTension.flickerOff(tickCount, getId()) && r.nextBoolean())
            level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 0, -0.04, 0);
        if (damageLevel == 0) return;
        if (r.nextFloat() < (damageLevel == 2 ? 0.2F : 0.08F)) {
            double x = getX() + (r.nextDouble() - 0.5) * 0.6, y = getY() + 0.6 + r.nextDouble(), z = getZ() + (r.nextDouble() - 0.5) * 0.6;
            for (int i = 0; i < 3; i++)
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, (r.nextDouble() - 0.5) * 0.3, r.nextDouble() * 0.2, (r.nextDouble() - 0.5) * 0.3);
        }
        if (damageLevel < 2) return;
        Vec3 v = getDeltaMovement();
        if (r.nextBoolean())
            level().addParticle(ParticleTypes.SMOKE, getX() - v.x * 0.5, getY() + 1.1, getZ() - v.z * 0.5, -v.x * 0.1, 0.03, -v.z * 0.1);
        if (r.nextFloat() < 0.03F) level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.1, getZ(), 0, -0.05, 0);   // a sputtering thruster
    }

    private void tickAnimation() {
        flightO = flight;
        landO = land;
        moveFO = moveF;
        proneO = prone;
        moveRO = moveR;
        moveUO = moveU;
        turnO = turn;
        brakeO = brake;
        combatO = combat;
        recoilO = recoil;
        boolean down = landed();
        if (down != wasDown) {
            if (down) landedAt = tickCount;
            else tookOffAt = tickCount;
            wasDown = down;
        }
        double dx = getX() - xo, dz = getZ() - zo;
        float want = down ? 0 : (float) Mth.clamp(Math.sqrt(dx * dx + dz * dz) * 1.6, 0, 1);
        flight += (want - flight) * 0.2F;
        float[] frame = WingmanPose.bodyFrame(down ? 0 : dx, down ? 0 : dz, yBodyRot);
        moveF += (frame[0] - moveF) * 0.2F;
        // 0.1.11.323 (B1): the acceleration the pitch reads (a dip into a start, a flare on a stop), then the pitch spring
        accelF += ((down ? 0 : frame[0] - lastRawF) - accelF) * WingmanPoise.ACCEL_SMOOTH;
        lastRawF = down ? 0 : frame[0];
        moveR += (frame[1] - moveR) * 0.2F;
        moveU += ((down ? 0 : (float) (getY() - yo)) - moveU) * 0.2F;
        // 0.1.11.51 (F2): the high-speed pose comes and goes over about a second
        prone += (WingmanPose.proneTarget(moveF, down ? 0 : 1) - prone) * PRONE_SMOOTH;
        turn += (Mth.wrapDegrees(yBodyRot - yBodyRotO) - turn) * TURN_SMOOTH;   // slow: a snap turn in combat must not snap the bank
        // lost forward speed per tick (moveF is smoothed by 0.2), at most a full brake: a reversal must not snap the flare
        brake += (Math.min(WingmanPose.FULL_BRAKE, Math.max(0, moveFO - moveF) * 5) - brake) * BRAKE_SMOOTH;
        int boosts = entityData.get(DATA_BOOSTS);
        if (boosts != seenBoosts) {
            if (seenBoosts != Integer.MIN_VALUE) boostAt = tickCount;
            seenBoosts = boosts;
        }
        land += ((down ? 1 : 0) - land) * 0.2F;
        combat += ((lockedTargetId() >= 0 ? 1 : 0) - combat) * 0.25F;
        int shots = entityData.get(DATA_SHOTS);
        if (shots != seenShots) {
            if (seenShots != Integer.MIN_VALUE) lastShot = tickCount;
            seenShots = shots;
            shotCooldown = Math.max(2, entityData.get(DATA_FIRE_CD));
        }
        recoil += ((tickCount - lastShot <= RECOIL_HOLD ? 1 : 0) - recoil) * 0.35F;
        glance.tick(level().getGameTime(), (1 - combat) * (1 - flight) * (1 - prone), getRandom(), GLANCES, this::glancePick);
        tickPoise();
        int s = entityData.get(DATA_SLASH);
        if (s != seenSlash) {
            if (seenSlash != Integer.MIN_VALUE) { slashStart = tickCount; slashKind = s & 3; }
            seenSlash = s;
        }
        // 0.1.11.226 (G3): on foot: the hops, the touch-downs (and how hard), the speed on the floor
        int hopsNow = entityData.get(DATA_HOPS);
        if (hopsNow != seenHops) {
            if (seenHops != Integer.MIN_VALUE) { hopAt = tickCount; hopThrust = (hopsNow & 1) != 0; }
            seenHops = hopsNow;
        }
        boolean onFloor = onGround();
        double vy = getY() - yo;
        if (!onFloor) fallSpeed = Math.max(fallSpeed, -vy);
        if (onFloor && !wasOnFloor) { touchAt = tickCount; heavyTouch = fallSpeed > HEAVY_TOUCH; fallSpeed = 0; }
        // 0.1.11.324 (escort C2): the feet climbed a step (a step is a lift of up to 0.6 blocks in one tick, floor to floor)
        if (onFloor && wasOnFloor && vy > STEP_RISE && vy < 0.65 && sinceHop(0) > WingmanKeyframeChoice.JUMP_TICKS) stepAt = tickCount;
        if (onFloor) fallSpeed = 0;
        wasOnFloor = onFloor;
        float foot = (float) Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
        // 0.1.11.324 (C2): the change of the foot speed, for the lean into a start and back out of a stop
        footAccel += ((foot - footSpeed) - footAccel) * 0.4F;
        footSpeed += (foot - footSpeed) * 0.5F;
        // 0.1.11.324 (C5): a hostile near a guard keeps its eyes up (a scan every half second)
        if ((tickCount + getId()) % 10 == 0) alert = !level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
            getBoundingBox().inflate(WingmanKeyframeChoice.ALERT_RANGE), m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive()).isEmpty();
        // 0.1.11.229 (AN1 part 2): the combat actions and the stare at a new lock, for the animations
        int act = entityData.get(DATA_ACTION);
        if (act != seenAction) {
            if (seenAction != Integer.MIN_VALUE) { actionAt = tickCount; frozenAtAction = frozen(0); }
            seenAction = act;
        }
        int lock = lockedTargetId();
        if (lock != seenLock) {
            if (lock >= 0 && seenLock != Integer.MIN_VALUE) glareAt = tickCount;
            seenLock = lock;
        }
    }

    private int seenAction = Integer.MIN_VALUE, seenLock = Integer.MIN_VALUE, actionAt = -1000, glareAt = -1000;

    /**
     * Ticks since the last combat action started (client), and the tick it started (the animation restarts on a new one).
     * 0.1.11.302: on the animation clock, so a hit-stop holds it.
     */
    public float sinceAction(float partialTick) { return tickCount - actionAt + partialTick - (frozen(partialTick) - frozenAtAction); }

    // ---- 0.1.11.302 (Wingman combat batch 1): the hit-stop on the clients

    private int stopAt = -1000, stopLen;
    private float stopBank, frozenAtAction;

    /** Client: a blow landed, hold the pose for {@code ticks} (a new stop ends the last one where it is). */
    public void hitStop(int ticks) {
        stopBank += Mth.clamp(tickCount - stopAt, 0, stopLen);
        stopAt = tickCount;
        stopLen = Math.max(0, ticks);
    }

    /** Client: ticks the pose has stood still so far (all hit-stops). */
    public float frozen(float partialTick) { return stopBank + Mth.clamp(tickCount + partialTick - stopAt, 0, stopLen); }

    /** Client: the animation clock, the ticks lived less the hit-stops. */
    public float animTime(float partialTick) { return tickCount + partialTick - frozen(partialTick); }

    /** Client: true during a hit-stop. */
    public boolean stopped(float partialTick) { return tickCount + partialTick - stopAt < stopLen; }

    public int actionAt() { return actionAt; }

    /** Ticks since the last new lock (client), and its tick. */
    public float sinceGlare(float partialTick) { return tickCount - glareAt + partialTick; }

    public int glareAt() { return glareAt; }

    // 0.1.11.226 (G3): the client's view of the ground form, for the animations
    private int seenHops = Integer.MIN_VALUE, hopAt = -1000, touchAt = -1000;
    private boolean hopThrust, wasOnFloor = true, heavyTouch;
    private double fallSpeed;
    private float footSpeed, footAccel;
    /** 0.1.11.324 (C2, C5): the tick the feet last climbed a step; a hostile within the alert range. */
    private int stepAt = -1000;
    private boolean alert;
    /** A rise in one tick on the floor (blocks) that counts as a step up. */
    static final double STEP_RISE = 0.3;
    /** Falling faster than this (blocks per tick) makes a touch-down a heavy one. */
    static final double HEAVY_TOUCH = 0.6;

    /** Ticks since the last hop (client). */
    public float sinceHop(float partialTick) { return tickCount - hopAt + partialTick; }

    /** True when the last hop used the thrusters (client). */
    public boolean hopThrust() { return hopThrust; }

    /** Ticks since it last touched the floor (client), and whether that touch-down was heavy. */
    public float sinceTouch(float partialTick) { return tickCount - touchAt + partialTick; }

    public boolean heavyTouch() { return heavyTouch; }

    /** Horizontal speed on foot, smoothed (client; blocks per tick). */
    public float footSpeed() { return footSpeed; }

    /** Client (0.1.11.324, C2): the change of the foot speed per tick, smoothed (negative: slowing). */
    public float footAccel() { return footAccel; }

    /** Client (0.1.11.324, C2): ticks since the feet last climbed a step. */
    public float sinceStep(float partialTick) { return tickCount - stepAt + partialTick; }

    /** Client (0.1.11.324, C2): the body's turn, degrees per tick (positive to the right), smoothed and interpolated. */
    public float bodyTurn(float partialTick) { return Mth.lerp(partialTick, turnO, turn); }

    /** Client (0.1.11.324, C5): a hostile within {@link WingmanKeyframeChoice#ALERT_RANGE} blocks. */
    public boolean alert() { return alert; }

    /** Client: ticks since the last shot, with the partial tick (0.1.11.46: the draw, the reload, the throw). */
    public float shotAge(float partialTick) { return tickCount - lastShot + partialTick; }
    /** Client: the weapon's cooldown at the last shot, ticks. */
    public int shotCooldown() { return shotCooldown; }

    /** Client: the distance to the locked target, or a large value without one (0.1.11.46: the melee wind-up). */
    public float targetDistance() {
        int id = lockedTargetId();
        Entity e = id < 0 ? null : level().getEntity(id);
        return e == null ? 99 : distanceTo(e);
    }

    /** Client: 0 (no target) .. 1 (target locked), smoothed (0.1.10.13). */
    public float combat(float partialTick) { return Mth.lerp(partialTick, combatO, combat); }
    /** Client: 0 .. 1 while firing, smoothed (0.1.10.13). */
    public float recoil(float partialTick) { return Mth.lerp(partialTick, recoilO, recoil); }

    /** Client: the tilt {pitch, roll} in degrees from the smoothed flight direction (0.1.11.44, {@link WingmanPose#lean}). */
    public float[] lean(float partialTick) {
        // 0.1.11.322 (escort audit C10): standing or walking on foot there is no flight attitude (it tilted the effects' anchor
        // and the aim of the arms though the body was drawn upright)
        if (onFoot()) return new float[]{0, 0};
        // 0.1.11.45 (M1): with the bank of a turn, the climb or dive and the flare of a brake; 0.1.11.51 (F2): lying into
        // the flight at high speed. 0.1.11.323 (B1, B2, B5): the pitch from the spring (speed and acceleration), the bank at
        // escort speeds and the tilt of a hover correction
        float[] att = attitude(partialTick);
        float air = 1 - landBlend(partialTick);
        att[0] = Mth.lerp(partialTick, pitchSO, pitchSpring[0]);
        float f = Mth.lerp(partialTick, moveFO, moveF) / WingmanPose.FULL_SPEED, r = Mth.lerp(partialTick, moveRO, moveR) / WingmanPose.FULL_SPEED;
        att[1] += WingmanPoise.bank(Mth.lerp(partialTick, turnO, turn), Math.min(1, Mth.sqrt(f * f + r * r)), air) + jolt(partialTick)[0];
        att[1] = Mth.clamp(att[1], -WingmanPose.MAX_ROLL, WingmanPose.MAX_ROLL);
        return WingmanPose.prone(att, proneBlend(partialTick));
    }

    /** 0.1.11.323 (B1, B2, B4): the client's poise per tick: the pitch spring, the ready hover, its corrections, the brace. */
    private void tickPoise() {
        pitchSO = pitchSpring[0];
        float base = WingmanPose.attitude(moveF, moveR, moveU, turn, brake, 1 - land)[0];
        WingmanPoise.spring(pitchSpring, WingmanPoise.pitch(base, moveF, accelF, 1 - land));
        readyO = ready;
        ready += ((1 - flight) * (1 - combat) * (1 - land) * (1 - prone) - ready) * 0.15F;
        if (ready > 0.5F) {
            if (nextJolt < 0) nextJolt = tickCount + WingmanPoise.gap(getId(), joltN) / 2;
            if (tickCount >= nextJolt) {
                joltAt = tickCount;
                joltSide = WingmanPoise.joltSide(getId(), joltN);
                nextJolt = tickCount + WingmanPoise.gap(getId(), ++joltN);
            }
        } else nextJolt = -1;
        braceO = brace;
        brace += ((entityData.get(DATA_BRACE) ? 1 : 0) - brace) * 0.5F;
        if (brace > 0.05F && braceO <= 0.05F && level().isClientSide)   // the engine spools before the lift
            level().playLocalSound(getX(), getY(), getZ(), com.miophas.singularity_iteration.common.registry.mio_icif_sounds.ARMORY_LAUNCH.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, 0.3F, 1.45F + WingmanPose.phase(getId()) * 0.004F, false);
    }

    /** Client (0.1.11.323, B2): 0..1, how much it hovers ready (no speed, no fight, not landed), interpolated. */
    public float ready(float partialTick) { return Mth.lerp(partialTick, readyO, ready); }

    /** Client (0.1.11.323, B4): 0..1, the brace before a lift, interpolated. */
    public float brace(float partialTick) { return Mth.lerp(partialTick, braceO, brace); }

    /**
     * Client (0.1.11.323, B2): the station-keeping correction now: {roll degrees, slide blocks to the right, jet pulse 0..1,
     * side}; zero outside the ready hover.
     */
    public float[] jolt(float partialTick) {
        float[] j = WingmanPoise.jolt(tickCount - joltAt + partialTick);
        float k = ready(partialTick);
        return new float[]{j[0] * WingmanPoise.JOLT_TILT * joltSide * k, j[1] * WingmanPoise.JOLT_SLIDE * joltSide * k, j[2] * k, joltSide};
    }

    /** Client (0.1.11.323, B1): the forward acceleration the pitch reads, blocks per tick per tick (negative: braking). */
    public float accelF() { return accelF; }

    /** Client: weight 0..1 of the high-speed pose (0.1.11.51), interpolated. */
    public float proneBlend(float partialTick) { return Mth.lerp(partialTick, proneO, prone) * (1 - landBlend(partialTick)); }

    private float[] attitude(float partialTick) {
        return WingmanPose.attitude(Mth.lerp(partialTick, moveFO, moveF), Mth.lerp(partialTick, moveRO, moveR),
            Mth.lerp(partialTick, moveUO, moveU), Mth.lerp(partialTick, turnO, turn), Mth.lerp(partialTick, brakeO, brake),
            1 - landBlend(partialTick));
    }

    /** Client: ticks since the last touchdown, with the partial tick (0.1.11.47: the cushion). */
    public float sinceLanding(float partialTick) { return tickCount - landedAt + partialTick; }
    /** Client: ticks since the last take-off, with the partial tick (0.1.11.47: the push-off). */
    public float sinceTakeoff(float partialTick) { return tickCount - tookOffAt + partialTick; }

    /** Client: ticks since the last thruster boost (with the partial tick), for the leg tuck (0.1.11.45). */
    public float boostAge(float partialTick) {
        return tickCount - boostAt + partialTick;
    }

    /** Client: 0 (hover) .. 1 (full speed), smoothed. */
    public float flight(float partialTick) { return Mth.lerp(partialTick, flightO, flight); }
    /** Client: 0 (flying) .. 1 (standing on the ground), smoothed. */
    public float landBlend(float partialTick) { return Mth.lerp(partialTick, landO, land); }
    /** Client: progress 0..1 of the current blade slash, or -1 without one. */
    public float slashProgress(float partialTick) {
        int ticks = slashKind == SLASH_ARTS ? 14 : slashKind == SLASH_DASH ? 7 : BLADE_COMBO_TICKS;
        float t = (tickCount - slashStart + partialTick) / ticks;
        return t < 0 || t > 1 ? -1 : t;
    }
    /** Client: kind of the current slash ({@link #SLASH_COMBO}, {@link #SLASH_DASH}, {@link #SLASH_ARTS}). */
    public int slashKind() { return slashKind; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && isAlive()) {
            tickAnimation();
            tickDamageFx();
            if (landed()) return;   // 0.1.10.11: thrusters off on the ground
            // boot thrusters: two jets, stronger when the drone climbs or moves fast
            Vec3 v = getDeltaMovement();
            double yaw = Math.toRadians(yBodyRot);
            double rx = -Math.cos(yaw) * 0.13, rz = -Math.sin(yaw) * 0.13;
            if (!CLASSIC_FX.getAsBoolean()) return;   // 0.1.11.62: the constructivist wedges and bars are drawn by WingmanFx
            for (int side = -1; side <= 1; side += 2) {
                level().addParticle(ArmoryRegistry.THRUST.get(), getX() + rx * side, getY() + 0.05, getZ() + rz * side,
                    -v.x * 0.3, -0.22 - Math.max(0, v.y) * 0.4, -v.z * 0.3);
            }
            if (tickCount % 3 == 0 && v.lengthSqr() > 0.3) level().addParticle(ArmoryRegistry.TRAIL.get(), getX(), getY() + 0.9, getZ(), 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ save / load
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        if (armory != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, armory).result().ifPresent(t -> tag.put("Armory", t));
        tag.putInt("Set", set);
        if (stance != STANCE_AUTO) tag.putByte("Stance", stance);   // 0.1.11.227
        if (sortie != null) tag.putUUID("Sortie", sortie);   // 0.1.10.5
        tag.putLong("Reserve", reserve);                       // 0.1.11.41
        tag.putByte("Mode", entityData.get(DATA_MODE));
        tag.putByte("State", state());
        tag.putBoolean("Protected", protectedReturn);
        tag.putBoolean("ShotDown", shotDown);   // 0.1.11.304 (C1)
        tag.putBoolean("DeathGuard", deathGuard);   // 0.1.11.307 (audit S12): the guard and its end survive an unload
        tag.putLong("GuardUntil", guardUntil);
        // 0.1.10.2 (absent in older saves: squad mode, no order); a focus order is not saved
        tag.putBoolean("Individual", individual);
        if (holdFire) tag.putBoolean("HoldFire", true);   // 0.1.11.310
        if (careerKills > 0) tag.putInt("CareerKills", careerKills);   // 0.1.11.312 (P12)
        // 0.1.11.320 (review 4): this sortie's kills, a retreat and a Clean Slate climb survive an unload or a restart
        if (kills > 0) tag.putInt("Kills", kills);
        if (fallBackTicks > 0) tag.putInt("FallBack", fallBackTicks);
        if (cleanSlate >= 0) tag.putInt("CleanSlate", cleanSlate);
        if (roleLock != null) tag.putByte("RoleLock", (byte) roleLock.ordinal());
        // 0.1.11.54: the pieces of a swap in flight (they go back to the suit when the Wingman loads)
        if (swapPhase != SWAP_NONE) {
            var provider = registryAccess();
            net.minecraft.nbt.ListTag out = new net.minecraft.nbt.ListTag(), in = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < ArmoryPiece.VALUES.length; i++) {
                out.add(swapOut[i].isEmpty() ? new CompoundTag() : swapOut[i].save(provider));
                in.add(swapIn[i].isEmpty() ? new CompoundTag() : swapIn[i].save(provider));
            }
            tag.put("SwapOut", out);
            tag.put("SwapIn", in);
        }
        if (order.anchored() && orderPos != null) {
            tag.putByte("Order", (byte) order.ordinal());
            tag.putDouble("OrderX", orderPos.x);
            tag.putDouble("OrderY", orderPos.y);
            tag.putDouble("OrderZ", orderPos.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        armory = tag.contains("Armory") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Armory")).result().orElse(null) : null;
        set = tag.getInt("Set");
        setStance(tag.getByte("Stance"));   // 0.1.11.227 (absent: automatic)
        sortie = tag.hasUUID("Sortie") ? tag.getUUID("Sortie") : null;
        reserve = Math.max(0, tag.getLong("Reserve"));   // 0.1.11.41 (absent in older saves: no reserve)
        entityData.set(DATA_MODE, (byte) WingmanMode.byId(tag.getByte("Mode")).ordinal());   // 0.1.11.43: Fulton (3) loads as Escort
        byte state = tag.getByte("State");
        entityData.set(DATA_STATE, state == RETURNING ? RETURNING : state == DOWNED ? DOWNED : ACTIVE);   // 0.1.11.43: a Fulton lift (2) is over
        shotDown = tag.getBoolean("ShotDown");
        deathGuard = tag.getBoolean("DeathGuard");
        guardUntil = tag.getLong("GuardUntil");
        protectedReturn = tag.getBoolean("Protected");
        individual = tag.getBoolean("Individual");
        holdFire = tag.getBoolean("HoldFire");   // 0.1.11.310
        careerKills = Math.max(0, tag.getInt("CareerKills"));
        kills = Math.max(0, tag.getInt("Kills"));   // 0.1.11.320
        fallBackTicks = Math.max(0, tag.getInt("FallBack"));
        if (tag.contains("CleanSlate")) cleanSlate = Math.max(1, tag.getInt("CleanSlate"));   // it climbs straight up and bursts
        roleLock = tag.contains("RoleLock") ? WingmanRole.byId(tag.getByte("RoleLock")) : null;
        WingmanOrder saved = tag.contains("Order") ? WingmanOrder.byId(tag.getByte("Order")) : WingmanOrder.NONE;
        if (saved.anchored() && tag.contains("OrderX")) {
            order = saved;
            orderPos = new Vec3(tag.getDouble("OrderX"), tag.getDouble("OrderY"), tag.getDouble("OrderZ"));
        } else {
            order = WingmanOrder.NONE;
            orderPos = null;
        }
        if (tag.contains("SwapOut")) {
            var provider = registryAccess();
            net.minecraft.nbt.ListTag out = tag.getList("SwapOut", net.minecraft.nbt.Tag.TAG_COMPOUND), in = tag.getList("SwapIn", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < ArmoryPiece.VALUES.length; i++) {
                swapOut[i] = i < out.size() ? ItemStack.parseOptional(provider, out.getCompound(i)) : ItemStack.EMPTY;
                swapIn[i] = i < in.size() ? ItemStack.parseOptional(provider, in.getCompound(i)) : ItemStack.EMPTY;
            }
            swapPhase = SWAP_RESUME;   // flushed on the first tick
        }
        setNoGravity(true);
    }

    // ------------------------------------------------------------------ owner registry
    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!level().isClientSide) WingmanService.track(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!level().isClientSide) WingmanService.untrack(this);
    }

    /** Live list of the pieces this Wingman wears, in Armory column order (for the console). */
    List<ItemStack> items() {
        List<ItemStack> out = new java.util.ArrayList<>();
        for (ArmoryPiece p : ArmoryPiece.COLUMNS) out.add(getItemBySlot(p.slot));
        return out;
    }

    /**
     * 0.1.11.237 (SlashBlade collab B5): a collab blade's slash art is fired only when the blade has the EU for it.
     * Any other blade: true.
     */
    private boolean artAffordable() {
        ItemStack blade = getMainHandItem();
        var kind = com.miophas.singularity_iteration.common.armory.blade.CollabBlade.of(blade);
        return kind == null || com.miophas.singularity_iteration.common.armory.blade.BladeResources.affordable(
            com.miophas.singularity_iteration.common.armory.blade.CollabBlade.core(blade), kind);
    }

    // ------------------------------------------------------------------ 0.1.11.304 (Wingman combat batch 3, the tension)

    /** C1: ticks a Wingman shot down falls at most before it hits (it crashes on the ground, in water or on a wall first). */
    public static final int DOWN_MAX_TICKS = 80;
    /** C1: this Wingman was shot down (its suit is repaired at the Armory when it goes home). */
    private boolean shotDown;

    /** C1: true once this Wingman was shot down. */
    public boolean shotDown() { return shotDown; }

    /** C1: a fatal hit. The Wingman spins away from the blow and falls smoking; the owner is told at once. */
    private void shootDown(DamageSource source) {
        setHealth(1.0F);
        protectedReturn = true;
        shotDown = true;
        dropCargo();
        clearOrder();
        target = null;
        assist = null;
        deathGuard = false;
        setGround(false);
        setState(DOWNED);
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        Vec3 away = attacker == null ? Vec3.ZERO : position().subtract(attacker.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(0.45);
        setDeltaMovement(getDeltaMovement().scale(0.4).add(away).add(0, 0.35, 0));
        if (level() instanceof ServerLevel world) {
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_BREAK, SoundSource.NEUTRAL, 1.2F, 0.6F);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.45F, 1.7F);
            world.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 8, 0.3, 0.4, 0.3, 0.03);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 16, 0.3, 0.4, 0.3, 0.25);
        }
        String time = WingmanService.formatSeconds(WingmanConfig.repairTicks() / 20);
        WingmanCallouts.say(this, WingmanCallouts.Kind.DOWN, Component.literal(time));
        WingmanImpact.send(this, this, WingmanImpact.DOWN, 0, position().add(0, getBbHeight() * 0.6, 0));
    }

    /**
     * 0.1.11.307 (audit U11): after the crash, the owner is told where the gear really went (the Armory, the inventory, or the
     * ground with its place), by the suit's name. Before, the message came at the fatal hit and always said the Armory.
     */
    private void tellShotDown(ServerLevel world, @Nullable mio_icif_armory home, int toPlayer, int toGround) {
        ServerPlayer player = owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return;
        Component name = Component.literal(home != null ? home.setName(set) : "W" + (Math.floorMod(set, 32) + 1));
        String time = WingmanService.formatSeconds(WingmanConfig.repairTicks() / 20);
        Component msg = toGround > 0
            ? Component.translatable("message.mio_icif.wingman.shot_down.ground", name, time, getBlockX(), getBlockY(), getBlockZ())
            : toPlayer > 0 ? Component.translatable("message.mio_icif.wingman.shot_down.inventory", name, time)
            : Component.translatable("message.mio_icif.wingman.shot_down", name, time);
        player.displayClientMessage(msg, false);
    }

    /** C1: one tick of the fall: it spins and smokes; on the ground, in water, against a wall or after {@link #DOWN_MAX_TICKS} it crashes and its gear goes home. */
    private void tickDowned(ServerLevel world) {
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x * 0.92, Math.max(-1.6, v.y - 0.07), v.z * 0.92);
        float yaw = getYRot() + 26;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        world.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.1, getZ(), 2, 0.15, 0.2, 0.15, 0.01);
        if (stateTicks % 3 == 0) world.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.2, getZ(), 4, 0.25, 0.3, 0.25, 0.15);
        if (stateTicks % 5 == 0) world.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1, getZ(), 1, 0.1, 0.1, 0.1, 0);
        boolean crash = stateTicks > 3 && (onGround() || horizontalCollision || isInWater() || isInLava()) || stateTicks >= DOWN_MAX_TICKS;
        if (!crash) return;
        world.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 14, 0.5, 0.3, 0.5, 0.04);
        world.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        world.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.7F, 1.35F);
        world.playSound(null, getX(), getY(), getZ(), mio_icif_sounds.ARMORY_LAUNCH.get(), SoundSource.NEUTRAL, 0.8F, 1.4F);
        secure();   // the gear to the Armory (the owner, the ground), the repair starts
        discard();
    }

    /** C3: health fraction under which a Wingman calls for help, and over which it may call again. */
    public static final float HELP_AT = 0.3F, HELP_RESET = 0.6F;
    /** C3: ticks the squadmates go for the one that hurt the caller. */
    public static final int ASSIST_TICKS = 100;
    /** C3: squadmates farther than this from the caller do not come. */
    public static final double ASSIST_RANGE = 32;
    private boolean calledHelp;
    @Nullable private LivingEntity assist;
    private int assistUntil;

    /** C3 and C5: after a hit: the owner's squad card flashes; under {@link #HELP_AT} health the Wingman calls for help once. */
    private void afterHit(@Nullable Entity attacker, float amount) {
        float frac = getHealth() / Math.max(1, getMaxHealth());
        ServerPlayer player = ownerPlayer();
        if (player != null && amount > 0) WingmanImpact.sendOwner(this, player, WingmanImpact.HURT, Math.round(frac * 100));
        if (frac > HELP_RESET) calledHelp = false;
        if (calledHelp || frac >= WingmanConfig.helpAt() || player == null) return;   // 0.1.11.308 (audit C20): configurable
        calledHelp = true;
        LivingEntity threat = attacker instanceof LivingEntity l && l != this && !isAlliedTo(l) ? l : null;
        // 0.1.11.307 (audit C3): the squad hunts only an enemy or a creature that goes for the owner or the squad (not an iron
        // golem, a bee or a dog some stray shot made angry), and an escort or the guard stays at the owner
        boolean hostile = threat instanceof Enemy && !WingmanTactics.calm(threat, player)
            || threat instanceof Mob m && WingmanTactics.hunts(m, player);
        if (threat != null) WingmanCallouts.say(this, WingmanCallouts.Kind.HELP, threat.getName());
        else WingmanCallouts.say(this, WingmanCallouts.Kind.HELP, Component.literal("?"));
        WingmanImpact.sendOwner(this, player, WingmanImpact.HELP, Math.round(frac * 100));
        if (threat == null || !hostile || WingmanFriendly.spares(owner, threat)) return;
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w == this || w.level() != level() || w.state() != ACTIVE || w.distanceToSqr(this) > ASSIST_RANGE * ASSIST_RANGE) continue;
            if (w.mode() == WingmanMode.ESCORT || w.role == WingmanRole.GUARD) continue;
            w.assist = threat;
            w.assistUntil = w.tickCount + ASSIST_TICKS;
        }
    }

    /** C3: goes for the mob that hurt a squadmate who called; true while it does. */
    private boolean tickAssist(ServerPlayer player) {
        if (assist == null) return false;
        if (holdFire || tickCount > assistUntil || !assist.isAlive() || order != WingmanOrder.NONE || !valid(assist, player, WingmanBoss.leash(player))) {
            assist = null;
            return false;
        }
        target = assist;
        engage(assist, player);
        return true;
    }

    /** C3: the mob this Wingman goes for at a squadmate's call, or null. */
    @Nullable
    public LivingEntity assist() { return assist; }

    /** C4: intercept charges and the rest (ticks without an intercept) before they come back. */
    public static final int INTERCEPT_BASE = 4, INTERCEPT_PER_TIER = 2, INTERCEPT_RECHARGE = 30, INTERCEPT_REST = 20;
    private float interceptCharge = INTERCEPT_BASE;
    private int interceptRest;

    /** C4: the intercept charges of this Wingman's suit: 4, 6 with a Deflector, 8 with a Deflector Mk II. */
    public int interceptMax() {
        return INTERCEPT_BASE + INTERCEPT_PER_TIER * Math.min(2, WingmanSuitSynergy.deflectorTier(this));
    }

    /** C4: whole intercept charges left. */
    public int interceptCharges() { return (int) Math.floor(interceptCharge); }

    /**
     * C4: an intercept spends a charge; after {@link #INTERCEPT_REST} ticks without one they come back, one per {@link
     * #INTERCEPT_RECHARGE} ticks. Out of charges the escort cannot shoot projectiles down.
     */
    private void tickInterceptCharge() {
        int max = interceptMax();
        if (interceptCharge > max) interceptCharge = max;
        if (interceptRest < INTERCEPT_REST) { interceptRest++; return; }
        if (interceptCharge < max) interceptCharge = Math.min(max, interceptCharge + 1F / INTERCEPT_RECHARGE);
    }

    /** C2: at most this many mobs turn on one Wingman on their own (the ones it hits always may). */
    public static final int AGGRO_CAP = 3;
    /** C2: idle hostile mobs this close that see a Wingman turn on it. */
    public static final double AGGRO_RANGE = 8;

    /** C2 (once a second): idle hostile mobs near this Wingman that see it turn on it, as long as fewer than {@link #AGGRO_CAP} do. */
    void drawAggro() {
        if (modules.stealth()) return;   // 0.1.11.312 (P6): optical camouflage
        // 0.1.11.307 (audit C2): not an escort or the guard (they stay at the owner and would bring the mobs there), nor a
        // Wingman busy with an order, a swap, a rescue or the Clean Slate
        if (state() != ACTIVE || pilot != null || mode() == WingmanMode.ESCORT || role == WingmanRole.GUARD || busy() || holdFire || !WingmanConfig.drawAggro()) return;
        ServerPlayer player = ownerPlayer();
        // 0.1.11.307 (audit C1): calm neutral creatures are not provoked
        java.util.List<Mob> near = level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(AGGRO_RANGE),
            m -> m instanceof Enemy && m.isAlive() && !m.isNoAi() && (player == null || !WingmanTactics.calm(m, player)));
        int on = 0;
        for (Mob m : near) if (m.getTarget() == this) on++;
        for (Mob m : near) {
            if (on >= WingmanConfig.aggroCap() + (role == WingmanRole.VANGUARD ? WingmanRole.VANGUARD_AGGRO - AGGRO_CAP : 0)) return;
            if (m.getTarget() != null || !m.hasLineOfSight(this) || !m.canAttack(this)) continue;
            m.setTarget(this);
            on++;
        }
    }

    // ---- 0.1.11.305 (Wingman combat A2): roles

    /** The role in the owner's attacking squad (server), or null when this Wingman does not attack (another mode, home-bound). */
    @Nullable private WingmanRole role;

    @Nullable
    public WingmanRole role() { return role; }

    /** The weight of a weapon for the vanguard choice: heavy 2, a blade 1, else 0. */
    static int heftRank(ItemStack weapon) {
        return switch (heftOf(weapon)) { case HEAVY -> 2; case BLADE -> 1; default -> 0; };
    }

    /** True for a Wingman that attacks as one of the squad (and so gets a role). */
    boolean attacking() { return state() == ACTIVE && mode() == WingmanMode.OFFENSIVE && pilot == null && !busy(); }

    /**
     * 0.1.11.307 (audit C4): on an order, guarding the place of death, in a suit swap, a rescue or the Clean Slate: such a
     * Wingman is not one of the attackers (it got the guard or the vanguard role without being in the fight).
     */
    boolean busy() {
        return order != WingmanOrder.NONE || deathGuard || swapPhase != SWAP_NONE || rescuing() || cleanSlate >= 0;
    }

    // ---- the owner's standing orders (0.1.11.310, Wingman audit batch 4: P3, P4)

    /** Ticks a retreat lasts: no new targets, in formation by the owner. */
    static final int RETREAT_TICKS = 100;
    /** Cease fire: no target of its own (a focus order still fights, an escort still shoots down projectiles). */
    private boolean holdFire;
    private int fallBackTicks;
    /** The role the owner set (null: automatic). */
    @Nullable private WingmanRole roleLock;

    public boolean holdFire() { return holdFire; }

    void setHoldFire(boolean on) {
        holdFire = on;
        if (on && order != WingmanOrder.FOCUS) target = null;
        if (on) assist = null;
    }

    public boolean retreating() { return fallBackTicks > 0; }

    // ---- 0.1.11.312 (Wingman audit P6): what the suit's modules give (made once a second, WingmanSuitSynergy)

    private WingmanModules.Profile modules = WingmanModules.Profile.NONE;
    int lastHurtTick = -1000;

    public WingmanModules.Profile modules() { return modules; }

    void setModules(WingmanModules.Profile p) { modules = p; }

    /** The search range factor: the scanners, and the ore scanner where no sky is seen. */
    double scanFactor() {
        return modules.scan() * (modules.caveScan() != 1 && !level().canSeeSky(blockPosition()) ? modules.caveScan() : 1);
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        if (modules.toxinProof() && (effect.getEffect() == net.minecraft.world.effect.MobEffects.POISON
            || effect.getEffect() == net.minecraft.world.effect.MobEffects.WITHER)) return false;   // toxin filter
        return super.canBeAffected(effect);
    }

    @Override
    public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
        // 0.1.11.319 (R2, decision one A): it does not drown while it only follows (the owner dives, the squad comes along);
        // in a fight it does, unless it wears the hydrophobic coat
        return !modules.waterproof() && (target != null || assist != null) && super.canDrownInFluidType(type);
    }

    // ---- 0.1.11.311 (P8): the squad finisher moves the Wingman

    private Vec3 finisherPost = Vec3.ZERO;
    @Nullable private LivingEntity finisherFace;
    private int finisherTicks;

    /** For {@code ticks}, the Wingman dives to {@code post} (fast, flying) and faces {@code face}; the finisher calls it each step. */
    void finisherMove(Vec3 post, @Nullable LivingEntity face, int ticks) {
        finisherPost = post;
        finisherFace = face;
        finisherTicks = Math.max(finisherTicks, ticks);
    }

    /**
     * 0.1.11.318 (T1): this Wingman's own strike in a squad finisher, for the clients: the vanguard slams, the flanker stabs,
     * the others cut; a gun fires; a blade slashes.
     */
    void finisherStrike(LivingEntity on) {
        getLookControl().setLookAt(on, 90, 90);
        switch (weaponKind()) {
            case RANGED -> entityData.set(DATA_SHOTS, entityData.get(DATA_SHOTS) + 1);
            case BLADE -> slash(2);
            default -> act(role == WingmanRole.VANGUARD ? WingmanStrikes.Action.SLAM_IMPACT
                : role == WingmanRole.FLANKER ? WingmanStrikes.Action.DASH : WingmanStrikes.Action.MELEE_3);
        }
    }

    // ---- 0.1.11.318 (T3): the shield and the power, for the clients

    private boolean lowPower;
    private int reeledAt = -1000;

    /** Publishes the shield and (each second, {@code power}) the low-power state; low power starts the sag once. */
    private void syncVitals(boolean power) {
        int shield = WingmanTension.shieldPercent(getAbsorptionAmount(), modules.shield());
        if (power) {
            boolean low = state() == ACTIVE && WingmanTension.lowPower(lowPower, enduranceSeconds());
            if (low && !lowPower) act(WingmanStrikes.Action.LOW_POWER);
            lowPower = low;
        }
        int v = shield | (lowPower ? 1 << 8 : 0);
        if (entityData.get(DATA_VITALS) != v) entityData.set(DATA_VITALS, v);
    }

    private void shieldBroke() {
        Vec3 at = position().add(0, getBbHeight() * 0.6, 0);
        WingmanImpact.send(this, this, WingmanImpact.SHIELD_BREAK, 0, at);
        level().playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 0.8F, 1.6F);
        level().playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.NEUTRAL, 0.7F, 1.8F);
    }

    /** Client: the shield left, 0 to 1 (0 without one). */
    public float shieldFraction() { return (entityData.get(DATA_VITALS) & 0xFF) / 100F; }

    /** Client: low on flight time (the thrusters flicker). */
    public boolean lowPower() { return (entityData.get(DATA_VITALS) & 1 << 8) != 0; }

    private void tickFinisher() {
        finisherTicks--;
        setGround(false);
        Vec3 to = finisherPost.subtract(position());
        double d = to.length();
        setDeltaMovement(d < 0.05 ? Vec3.ZERO : to.scale(Math.min(1.6, d * 0.45) / d));
        hurtMarked = true;
        if (finisherFace != null && finisherFace.isAlive()) {
            getLookControl().setLookAt(finisherFace, 60, 60);
            target = finisherFace;
        }
    }

    private int crystalShotAt = -100;

    /** 0.1.11.311 (P9): flies within shot of its End crystal and shoots it every {@link WingmanBoss#CRYSTAL_GAP} ticks. */
    private void tickCrystal(net.minecraft.world.entity.boss.enderdragon.EndCrystal c, ServerPlayer player) {
        Vec3 at = c.position().add(0, 1, 0);
        Vec3 away = position().subtract(at).multiply(1, 0, 1);
        Vec3 post = at.add(away.lengthSqr() < 1.0E-4 ? new Vec3(10, 3, 0) : away.normalize().scale(10).add(0, 3, 0));
        steer(post, COMBAT, player);
        faceSmooth(at, 40);
        if (tickCount - crystalShotAt >= WingmanBoss.CRYSTAL_GAP && position().distanceToSqr(at) < 24 * 24 && hasLineOfSight(c)) {
            crystalShotAt = tickCount;
            entityData.set(DATA_SHOTS, entityData.get(DATA_SHOTS) + 1);
            WingmanBoss.shootCrystal(this, c);
        }
    }


    /** The weight of one blow for the finisher: the melee attack damage, or {@link #RANGED_STRIKE} with a ranged weapon. */
    public float strikePower() {
        return weaponKind() == WeaponKind.RANGED ? RANGED_STRIKE : (float) Math.max(2, getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    public static final float RANGED_STRIKE = 6;

    /** Breaks off: the order ends, no target for {@link #RETREAT_TICKS}, back in formation by the owner. */
    void retreat() {
        clearOrder();
        assist = null;
        fallBackTicks = RETREAT_TICKS;
    }

    private void tickRetreat(ServerPlayer player) {
        fallBackTicks--;
        target = null;
        Vec3 post = formation(player);
        if (position().distanceToSqr(post) > 3 * 3) steer(post, COMBAT, player);
        else idle(post, player, false);
    }

    @Nullable public WingmanRole roleLock() { return roleLock; }

    /** The role the owner set when it fits the weapon in hand, else null. */
    @Nullable
    WingmanRole lockedRole() { return roleLock != null && fits(roleLock, weaponKind() == WeaponKind.RANGED) ? roleLock : null; }

    /** True when a Wingman with (or without) a ranged weapon can take {@code r}: melee vanguard or flanker, ranged suppressor, any the guard. */
    public static boolean fits(WingmanRole r, boolean ranged) {
        return r == WingmanRole.GUARD || (ranged ? r == WingmanRole.SUPPRESSOR : r == WingmanRole.VANGUARD || r == WingmanRole.FLANKER);
    }

    void setRoleLock(@Nullable WingmanRole r) {
        roleLock = r;
        if (level() instanceof ServerLevel && ownerPlayer() != null) updateRole(ownerPlayer());
    }

    /** Steps the set role: automatic, then each role that fits the weapon, then automatic again. Returns the new lock. */
    @Nullable
    WingmanRole cycleRoleLock() {
        boolean ranged = weaponKind() == WeaponKind.RANGED;
        java.util.List<WingmanRole> options = new java.util.ArrayList<>();
        options.add(null);
        for (WingmanRole r : WingmanRole.VALUES) if (fits(r, ranged)) options.add(r);
        int i = options.indexOf(lockedRole());
        setRoleLock(options.get((i + 1) % options.size()));
        return roleLock;
    }

    /** 0.1.11.312 (P12): the kills of the suit's earlier flights (from its Armory at the deployment). */
    private int careerKills;

    void setCareerKills(int k) { careerKills = Math.max(0, k); }

    /** The veteran rank of the suit: its kills in all, this flight's too. */
    public int rank() { return WingmanRank.of(careerKills + kills); }

    /** The standing orders for the squad view: 1 cease fire, 2 retreating, 4 role set by the owner; bits 3-5 the rank. */
    byte commandFlags() {
        return (byte) ((holdFire ? 1 : 0) | (fallBackTicks > 0 ? 2 : 0) | (lockedRole() != null ? 4 : 0) | rank() << 3 | (departingSet ? 64 : 0));
    }

    /** Once a second: the roles of the attackers of {@code player}, given out again (they follow the weapons and the squad). */
    void updateRole(ServerPlayer player) {
        if (!attacking()) { role = null; return; }
        // 0.1.11.310 (audit P3, D5): a role the owner set wins while it fits the weapon; the others share out the rest
        if (lockedRole() != null) { role = lockedRole(); return; }
        java.util.List<WingmanEntity> squad = new java.util.ArrayList<>();
        for (WingmanEntity w : WingmanService.of(player)) if (w.level() == level() && w.attacking() && w.lockedRole() == null) squad.add(w);
        java.util.List<WingmanRole.Fighter> fighters = new java.util.ArrayList<>();
        for (WingmanEntity w : squad) fighters.add(new WingmanRole.Fighter(w.weaponKind() == WeaponKind.RANGED, heftRank(w.getMainHandItem())));
        java.util.List<WingmanRole> roles = WingmanRole.assign(fighters);
        int me = squad.indexOf(this);
        role = me >= 0 ? roles.get(me) : null;
    }
}
