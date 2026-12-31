// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.world.damagesource.DamageTypes;
import com.miophas.singularity_iteration.common.armory.mind.Logbook;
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
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_tool_elc;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.core.LegacyArmor;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidType;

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
    /** Follow-range attribute (the live target ranges are {@link WingmanConfig#scanRange()} and {@link WingmanConfig#leash()}). */
    private static final double SCAN_RANGE = 24;

    private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    /** 0.1.9.1 client effects: locked target (entity id, -1 none), shot counter, thruster boost counter. */
    static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> DATA_SHOTS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> DATA_BOOSTS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.10.11: standing on the ground while idle (no thrusters, standing pose). */
    static final EntityDataAccessor<Boolean> DATA_LANDED = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BOOLEAN);
    /** 0.1.11.323 (escort B4): landed and bracing to lift off (the client crouches, the engine spools). */
    static final EntityDataAccessor<Boolean> DATA_BRACE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BOOLEAN);
    /** 0.1.10.11: blade slash counter (high bits) and kind (low 2 bits: {@link #SLASH_COMBO}, {@link #SLASH_DASH}, {@link #SLASH_ARTS}). */
    static final EntityDataAccessor<Integer> DATA_SLASH = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.46 (motion audit M2): ticks until the held ranged weapon fires again, set at each shot (the draw, the reload). */
    static final EntityDataAccessor<Integer> DATA_FIRE_CD = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.226 (G3): on foot (the ground form), and the hop counter (bit 0: the last hop was a thrust hop). */
    static final EntityDataAccessor<Boolean> DATA_GROUND = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<Integer> DATA_HOPS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.229 (AN1 part 2): the combat action counter (low bits: {@link WingmanStrikes.Action}), and the cover side (0 none, 1 left, 2 right). */
    static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Byte> DATA_COVER = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    /** 0.1.11.303 (A4): ticks to the next shot while a ranged Wingman holds its aim on the target (0: not aiming). */
    static final EntityDataAccessor<Byte> DATA_AIM = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.BYTE);
    /** 0.1.11.318 (T3): the shield in percent (bits 0 to 7) and the low-power flag (bit 8), for the clients. */
    private static final EntityDataAccessor<Integer> DATA_VITALS = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.309 (audit U7): the owner, for the clients (only its owner sees the lasting lock marker). */
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    /** 0.1.11.445: on its way between its bay in the full-size hall and the sky: bay + 1, and 8 on the way home (0: not on it). */
    static final EntityDataAccessor<Integer> DATA_PASSAGE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.450: how worn the parts of its suit are ({@link WingmanFrame}), and the line between it and another ({@link WingmanTow}). */
    static final EntityDataAccessor<Integer> DATA_FRAME = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> DATA_LINE = SynchedEntityData.defineId(WingmanEntity.class, EntityDataSerializers.INT);
    public static final int SLASH_COMBO = 0, SLASH_DASH = 1, SLASH_ARTS = 2;

    // server state (saved)
    @Nullable UUID owner;
    @Nullable GlobalPos armory;
    int set;
    /** 0.1.10.5: the token of this sortie ({@link WingmanSorties}); null in a save of an older version. */
    @Nullable UUID sortie;
    // server state (not saved)
    @Nullable LivingEntity target;
    int stateTicks, slot, slotCount = 1;

    // the parts of a Wingman: each holds its own state, this entity what is synced, saved or shared
    public final WingmanAnimation anim = new WingmanAnimation(this);
    public final WingmanUpkeep upkeep = new WingmanUpkeep(this);
    public final WingmanGaze gaze = new WingmanGaze(this);
    public final WingmanFormation formation = new WingmanFormation(this);
    public final WingmanHelm helm = new WingmanHelm(this);
    public final WingmanFooting footing = new WingmanFooting(this);
    public final WingmanSuitSwap swap = new WingmanSuitSwap(this);
    public final WingmanSpecialFlights special = new WingmanSpecialFlights(this);
    public final WingmanDuty duty = new WingmanDuty(this);
    public final WingmanTargeting targeting = new WingmanTargeting(this);
    public final WingmanCombat combat = new WingmanCombat(this);
    public final WingmanMelee melee = new WingmanMelee(this);
    public final WingmanBladework blade = new WingmanBladework(this);
    public final WingmanGunnery guns = new WingmanGunnery(this);
    public final WingmanHomeward homeward = new WingmanHomeward(this);
    /** 0.1.11.425: its place in the attack ring of its target (melee). */
    public final WingmanAttackSlots slots = new WingmanAttackSlots(this);
    /** 0.1.11.450: the parts of its suit; the line on which it flies another out, or hangs itself. */
    public final WingmanFrame frame = new WingmanFrame(this);
    public final WingmanTow tow = new WingmanTow(this);
    /** 0.1.11.450: the service of the suit it flies in. */
    public final WingmanLog log = new WingmanLog(this);

    public WingmanEntity(EntityType<? extends WingmanEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0);   // items leave only through secure()
        // 0.1.11.52 (gaze and Iron Man phase P0, decision one A): the Wingman turns its head itself. The vanilla look control
        // ran after its AI every tick, pulled the head 10 degrees back to the body and set the pitch to 0: in a fight the
        // head swung between the enemy and the body (a "look around") and never looked up or down at it.
        this.lookControl = new LookControl(this) {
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
     * 0.1.11.52 (P0): the body is turned by the Wingman ({@link WingmanGaze#setYaw}: it follows the head by at most {@link WingmanGaze#BODY_TURN}
     * degrees per tick, the neck at most {@link WingmanGaze#NECK} degrees); the vanilla body control (which turned the body to the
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
        builder.define(DATA_OWNER, Optional.empty());
        builder.define(DATA_PASSAGE, 0);
        builder.define(DATA_FRAME, 0);
        builder.define(DATA_LINE, 0);
    }

    // ------------------------------------------------------------------ accessors
    public WingmanMode mode() { return WingmanMode.byId(entityData.get(DATA_MODE)); }
    public void setMode(WingmanMode mode) { entityData.set(DATA_MODE, (byte) mode.ordinal()); target = null; }
    public byte state() { return entityData.get(DATA_STATE); }
    void setState(byte state) { entityData.set(DATA_STATE, state); stateTicks = 0; }
    @Nullable public UUID owner() { return owner; }

    /** 0.1.11.309 (audit U7): the owner as the clients know it (synced). */
    @Nullable public UUID syncedOwner() { return entityData.get(DATA_OWNER).orElse(null); }
    /** Server: the current target. */
    @Nullable LivingEntity currentTarget() { return target; }

    /** 0.1.11.220 (cave overhaul G0): what the obstacle avoidance did last ({@link WingmanNavDebug}). Not saved. */
    WingmanNavDebug.Probe navProbe = WingmanNavDebug.Probe.CLEAR;
    /** 0.1.11.424: what this Wingman does (server), chosen each tick. */
    final WingmanActivity.Agenda agenda = new WingmanActivity.Agenda();

    /** 0.1.11.424: the activity of the last server tick ({@link WingmanActivity#NONE} on the client). */
    public WingmanActivity activity() { return agenda.current(); }

    /** 0.1.11.424: the activity's record: since when, and the one before (server). */
    public WingmanActivity.Agenda agenda() { return agenda; }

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

    /** 0.1.11.445: its share of the squad's work ({@link WingmanSquad}). Not saved. */
    final WingmanWork work = new WingmanWork(this);
    /** 0.1.11.445: its way out of its bay and back into it. Not saved. */
    final WingmanPassage passage = new WingmanPassage(this);
    /** 0.1.11.445: what it does when its thinking fails. */
    private final WingmanFault fault = new WingmanFault();

    /** 0.1.11.224 (G5): the stall monitor of every steer. Not saved. */
    final WingmanStuck stuck = new WingmanStuck();

    /** 0.1.11.224: the stall monitor, for the cave GameTests. */
    public WingmanStuck stuck() { return stuck; }
    /** Client: the locked target id (-1 none), the shot and boost counters (effects start when they change). */
    public int lockedTargetId() { return entityData.get(DATA_TARGET); }
    public int shotCount() { return entityData.get(DATA_SHOTS); }
    public int boostCount() { return entityData.get(DATA_BOOSTS); }
    /** 0.1.10.11: true while the Wingman stands on the ground (idle landing). */
    public boolean landed() { return entityData.get(DATA_LANDED); }
    /** 0.1.11.445: the bay (0..5) of the full-size hall it comes out of or goes into, or -1 (client and server). */
    public int passageBay() { return (entityData.get(DATA_PASSAGE) & 7) - 1; }
    public boolean passageHome() { return (entityData.get(DATA_PASSAGE) & 8) != 0; }
    /** It goes through the ring, not through the open front. */
    public boolean passageUp() { return (entityData.get(DATA_PASSAGE) & 16) == 0; }
    /** 0.1.11.450: the line between it and another, packed ({@link WingmanTow#what}, {@link WingmanTow#who}), 0 without one. */
    public int line() { return entityData.get(DATA_LINE); }
    public int set() { return set; }

    /** 0.1.11.58: the tick of this Wingman's last callout ({@link WingmanCallouts}). */
    long lastCallout = Long.MIN_VALUE / 2;
    /** 0.1.11.302: the tick of its last kill line. */
    long lastKillLine = Long.MIN_VALUE / 2;
    /** 0.1.11.302: kills on this sortie (server; the squad HUD shows them). */
    int kills;

    /** 0.1.11.302: the kills of this sortie. */
    public int kills() { return kills; }

    /** 0.1.11.302 ({@link WingmanImpact}): a kill by this Wingman, counted and called. */
    void countKill(LivingEntity victim) {
        int before = rank();
        kills++;
        WingmanCallouts.sayKill(this, victim.getName());
        log.killed(victim);
        if (rank() > before) {   // 0.1.11.312 (P12): promoted
            log.ranked(rank());
            WingmanCallouts.say(this, WingmanCallouts.Kind.RANK_UP, Component.translatable(WingmanRank.key(rank())));
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1, getZ(), 30, 0.4, 0.6, 0.4, 0.3);
        }
    }

    /** 0.1.11.58: the owner when online (server). */
    @Nullable
    ServerPlayer ownerPlayer() {
        return owner == null || !(level() instanceof ServerLevel world) ? null : world.getServer().getPlayerList().getPlayer(owner);
    }
    @Nullable GlobalPos armory() { return armory; }
    /** 0.1.10.5: the sortie token (server), see {@link WingmanSorties}. */
    @Nullable UUID sortie() { return sortie; }
    void setSlot(int slot, int count) { this.slot = slot; this.slotCount = Math.max(1, count); }
    /** 0.1.10.2: index of this Wingman in the owner's squad (0-based), as the formation uses it. */
    public int squadSlot() { return slot; }

    /**
     * 0.1.10.0: one shot of an entangled volley of the owner's quantum suit: the Wingman turns to
     * {@code at} and its muzzle flashes (the bolts themselves are resolved by the suit).
     */
    public void entangledShot(Vec3 at) {
        gaze.face(at);
        // 0.1.10.13: no arm swing per shot (it restarted every few ticks: the jittering arm); the shot
        // counter drives the muzzle flash and the recoil of the arms on the clients
        count(DATA_SHOTS);
    }

    /** Publishes a value to the clients. */
    <T> void show(EntityDataAccessor<T> data, T value) { entityData.set(data, value); }

    /** One more: the clients start an effect when a counter changes. */
    void count(EntityDataAccessor<Integer> counter) { entityData.set(counter, entityData.get(counter) + 1); }

    /** A sound at the Wingman, or at {@code at}, for everybody near. */
    void sound(SoundEvent sound, float volume, float pitch) { sound(position(), sound, volume, pitch); }

    void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch);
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

    @Override
    protected void hurtArmor(DamageSource source, float damage) {
        upkeep.wearArmor(source, damage, EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);
    }

    @Override
    protected void hurtHelmet(DamageSource source, float damage) {
        upkeep.wearArmor(source, damage, EquipmentSlot.HEAD);
    }

    /** 0.1.11.321: "W2", as the squad HUD and the callouts label this Wingman. */
    public Component label() { return Component.literal(callsign(callsign())); }

    /**
     * 0.1.11.450: its number in the squad, and from the second of that number on (two Armories) 32 more each: as the squad HUD tells them
     * apart ({@code SquadClient#label}); the callouts called both of them W1.
     */
    int callsign() {
        int number = Math.floorMod(set, 32) + 1;
        ServerPlayer player = level().isClientSide ? null : ownerPlayer();
        if (player != null) for (WingmanEntity w : WingmanService.of(player)) {
            if (w == this) break;
            if (Math.floorMod(w.set, 32) == Math.floorMod(set, 32)) number += 32;
        }
        return number;
    }

    /** "W1", and "W1b" for the second of that number. */
    public static String callsign(int number) {
        int n = Math.max(0, number - 1), same = n / 32;
        return "W" + (n % 32 + 1) + (same == 0 ? "" : String.valueOf((char) ('a' + Math.min(same, 25))));
    }

    // ------------------------------------------------------------------ server logic
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel world) || homeward.secured) return;
        // 0.1.11.451: the game says when a chunk with an entity goes to sleep, not when it wakes up again (a Wingman that jumped after its
        // owner into a place that was not ready yet belonged to no squad from then on)
        if (!isAddedToLevel()) onAddedToLevel();
        stateTicks++;
        helm.lastTickedAt = world.getGameTime();   // 0.1.11.319 (R1): the owner's side sees a Wingman that stopped ticking
        if (state() == DOWNED) { agenda.note(this, WingmanActivity.DOWNED); homeward.tickDowned(world); return; }   // 0.1.11.304 (C1): it falls, nothing else
        // 0.1.9.0: a retired suit piece (legacy shell) turns into its suit piece with the frame core
        if (stateTicks % 20 == 1) {
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST}) {
                ItemStack worn = getItemBySlot(slot);
                if (!LegacyArmor.isLegacy(worn)) continue;
                var result = LegacyArmor.convert(worn);
                if (result == null) continue;
                setItemSlot(slot, result.stack().getItem() instanceof ArmorItem ? result.stack() : ItemStack.EMPTY);
                if (!(result.stack().getItem() instanceof ArmorItem)) spawnAtLocation(result.stack());
                for (ItemStack extra : result.extras()) spawnAtLocation(extra);
            }
        }
        if (stateTicks % 20 == 1) entityData.set(DATA_OWNER, Optional.ofNullable(owner));   // 0.1.11.309 (audit U7)
        if (!getPassengers().isEmpty()) homeward.dropCargo();   // 0.1.11.43: a Fulton cargo of an older save is let go (slow falling)
        duty.tickInterceptCharge();   // 0.1.11.304 (C4)
        helm.boostCooldown = Math.max(0, helm.boostCooldown - 1);
        combat.coolDown();
        combat.syncTarget(world);
        WingmanNavDebug.tick(this, world);   // 0.1.11.220: the cave debug view (-Dsi.wingman.navDebug=true)
        if (state() == ACTIVE) SlashBladeCombat.tick(this);   // a blade's combo actions run on the wielder's tick
        melee.disarmIdle();                                          // 0.1.10.4: the nanosaber goes off after a fight
        ServerPlayer player = ownerPlayer();
        boolean ownerHere = player != null && player.isAlive() && player.level() == world && !player.isSpectator();
        // 0.1.11.43 (W4, decision 3 B): the owner died here: the squad guards the place instead of flying home
        boolean ownerDead = player != null && !player.isAlive() && player.level() == world && !player.isSpectator();
        if (ownerDead && state() == ACTIVE && !duty.deathGuard) duty.startDeathGuard(world, player);
        // 0.1.11.319 (R6, decision three): an owner in spectator mode is waited for SPECTATOR_GRACE ticks where it is
        boolean spectating = player != null && player.isAlive() && player.level() == world && player.isSpectator();
        spectatorTicks = spectating && state() == ACTIVE ? spectatorTicks + 1 : 0;
        boolean waiting = spectating && spectatorTicks <= SPECTATOR_GRACE;
        if (state() != RETURNING && !ownerHere && !waiting && !(duty.deathGuard && player != null && player.level() == world)) {
            homeward.startReturn(WingmanReason.OWNER_GONE, null);
        }
        if (target != null) outOfCombatTicks = 0;
        else if (outOfCombatTicks < WingmanSuitSynergy.SELF_REPAIR_DELAY_TICKS + 40) outOfCombatTicks++;
        if (tickCount % 20 == 0 && state() != RETURNING) {
            if (player != null) duty.updateRole(player);   // 0.1.11.305 (A2)
            targeting.drawAggro();   // 0.1.11.304 (C2)
            upkeep.upkeep(world, player);
            WingmanSuitSynergy.tickSecond(this, world, outOfCombatTicks);
            upkeep.checkBroken();   // 0.1.11.450
        }
        if (tickCount % 100 == 0) WingmanService.seen(this);
        if (tickCount % 20 == 0) log.count(Logbook.Count.FLOWN, 1);
        com.miophas.singularity_iteration.common.suit.core.GravityWell.tick(this);   // 0.1.11.447: the well it opened
        if (tickCount % 10 == 5 && state() == ACTIVE && ownerHere && special.pilot == null) WingmanSkills.tick(this, target);   // 0.1.11.311 (P10)
        if (tickCount % 5 == 2) syncVitals(tickCount % 20 == 2);   // 0.1.11.318 (T3)
        if (ownerHere) formation.trackOwner(player);
        upkeep.tickDeparture();   // 0.1.11.312 (P13)
        footing.idleThisTick = false;
        try {
            if (!fault.resting(this)) agenda.choose(this, new WingmanActivity.Tick(world, player, ownerHere, waiting));   // 0.1.11.424: one choice per tick
        } catch (RuntimeException e) {
            fault.caught(this, e);   // 0.1.11.445
        } finally {
            // 0.1.10.11: anything but idling (a target, an order on the move, the way home) takes off
            if (!footing.idleThisTick) {
                footing.quietTicks = 0;
                if (landed()) footing.takeOff();
            }
            if (ground() && !landed()) footing.groundPhysics();   // 0.1.11.226 (G3): on foot, gravity
            if (footing.hopCooldown > 0) footing.hopCooldown--;
        }
    }

    /** The Armory of this Wingman when its chunk is loaded (no chunk load), else null. */
    @Nullable
    mio_icif_armory loadedArmory(ServerLevel world) {
        if (armory == null) return null;
        ServerLevel level = world.getServer().getLevel(armory.dimension());
        if (level == null || !level.isLoaded(armory.pos())) return null;
        // 0.1.11.307 (audit S4): only its owner's Armory
        return level.getBlockEntity(armory.pos()) instanceof mio_icif_armory a && owner != null && owner.equals(a.owner()) ? a : null;
    }

    /** 0.1.11.226 (G3): true while the Wingman goes on foot. */
    public boolean ground() { return entityData.get(DATA_GROUND); }
    /** 0.1.11.322 (C10): in the ground form and on the floor (no hover rings, hum or flight tilt). */
    public boolean onFoot() { return ground() && onGround(); }

    /** 0.1.11.226: the hop counter (bit 0: the last hop used the thrusters), for the animations. */
    public int hops() { return entityData.get(DATA_HOPS); }

    /** Publishes a combat action: every client starts its animation (0.1.11.229). */
    void act(WingmanStrikes.Action action) { entityData.set(DATA_ACTION, WingmanStrikes.next(entityData.get(DATA_ACTION), action)); }

    /** 0.1.11.229: the last combat action (client and server). */
    public WingmanStrikes.Action action() { return WingmanStrikes.kindOf(entityData.get(DATA_ACTION)); }

    /** 0.1.11.229 (decision seven A): the side a ranged Wingman on foot leans out of its cover (0 none, 1 left, 2 right). */
    public byte coverSide() { return entityData.get(DATA_COVER); }
    private int outOfCombatTicks;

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
        if (!(weapon.getItem() instanceof mio_icif_tool_elc tool)) {
            boolean hit = super.doHurtTarget(target);
            if (hit && !SlashBladeCombat.isBlade(weapon)) upkeep.wear(weapon, EquipmentSlot.MAINHAND, 1);   // 0.1.11.42: as a player's hit
            return hit;
        }
        // the equipment check applies a changed weapon's modifiers only at the next tick: apply them now
        // (same ids as the held item's, so they replace what is there)
        weapon.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            var instance = getAttribute(attribute);
            if (instance != null) instance.addOrUpdateTransientModifier(modifier);
        });
        float base = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource source = damageSources().mobAttack(this);
        float damage = base + tool.getAttackDamageBonus(target, base, source);
        if (level() instanceof ServerLevel world) damage = EnchantmentHelper.modifyDamage(world, weapon, target, source, damage);
        boolean hit = target.hurt(source, damage);
        if (hit) {
            float knock = getKnockback(target, source);
            if (knock > 0.0F && target instanceof LivingEntity living) {
                living.knockback(knock * 0.5F, Mth.sin(gaze.facing() * Mth.DEG_TO_RAD), -Mth.cos(gaze.facing() * Mth.DEG_TO_RAD));
                setDeltaMovement(getDeltaMovement().multiply(0.6, 1.0, 0.6));
            }
            if (level() instanceof ServerLevel world) EnchantmentHelper.doPostAttackEffects(world, target, source);
            if (target instanceof LivingEntity living) tool.hurtEnemy(weapon, living, this);
            upkeep.wear(weapon, EquipmentSlot.MAINHAND, 1);                  // 0.1.11.42 (most SI electric tools have no durability)
            setLastHurtMob(target);
        }
        return hit;
    }

    /**
     * 0.1.10.11: a slash for the clients: the arm plays the cut ({@code WingmanRenderer}). The blade
     * combos no longer call {@code swing}: the vanilla arm swing restarted every few ticks and
     * fought the blade's own motion (the twitching hand).
     */
    void slash(int kind) {
        entityData.set(DATA_SLASH, (((entityData.get(DATA_SLASH) >>> 2) + 1) << 2) | (kind & 3));
    }

    /** Client: the slash counter and kind ({@link #slash}). */
    public int slashData() { return entityData.get(DATA_SLASH); }

    /** Client: ticks to the next shot while the Wingman holds its aim (0: not aiming). */
    public int aimLeft() { return entityData.get(DATA_AIM); }

    // ---- 0.1.11.319 (Wingman review 4, batch 1: travel)

    /** Ticks a spectating owner is waited for (30 s), and the game tick of the Wingman's last server tick. */
    static final int SPECTATOR_GRACE = 600;
    private int spectatorTicks;

    /**
     * 0.1.11.319 (R4, decision two): the owner's clicks pass through their own Wingmen (set by the client: the local player owns
     * it and is not sneaking), so it never eats a block placement, a dig or a door; sneaking picks it as before.
     */
    public static Predicate<WingmanEntity> PASS_THROUGH = w -> false;

    @Override
    public boolean isPickable() {
        return super.isPickable() && !(level().isClientSide && PASS_THROUGH.test(this));
    }

    // ------------------------------------------------------------------ damage, death, removal
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (homeward.protectedReturn && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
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
        float shieldBefore = getAbsorptionAmount(), healthBefore = getHealth();
        boolean hit = super.hurt(source, scaled);
        if (healthBefore > getHealth()) {
            lastBlow = healthBefore - getHealth();
            if (!level().isClientSide) frame.hit(source, lastBlow / Math.max(1, getMaxHealth()));      // 0.1.11.450
        }
        if (hit && !level().isClientSide && isAlive() && state() != DOWNED) {
            targeting.afterHit(attacker, scaled);   // 0.1.11.304 (C3, C5)
            // 0.1.11.318 (T3): the shield breaking shows and sounds; a heavy blow staggers it
            if (shieldBefore > 0 && getAbsorptionAmount() <= 0) shieldBroke();
            if (WingmanTension.heavy(scaled, getMaxHealth()) && tickCount - reeledAt >= WingmanTension.STAGGER_GAP && special.finisherTicks <= 0
                    && action() != WingmanStrikes.Action.SLAM_RISE && action() != WingmanStrikes.Action.SLAM_FALL) {
                reeledAt = tickCount;
                act(WingmanStrikes.Action.REELED);
            }
            syncVitals(false);
        }
        // Reactive ground thruster side-dodge for SlashBlade Wingmen when taking a solid melee blow
        if (hit && !level().isClientSide && combat.weaponKind() == WingmanCombat.WeaponKind.BLADE && onGround()
                && helm.skateTicks == 0 && helm.boostCooldown == 0 && scaled >= 2.0F && attacker instanceof LivingEntity threat) {
            Vec3 away = position().subtract(threat.position());
            Vec3 side = new Vec3(-away.z * helm.strafeSign, 0, away.x * helm.strafeSign);
            helm.strafeSign = -helm.strafeSign;
            helm.groundSkate(side.add(away.scale(0.35)), 0.85, 5);
        }
        return hit;
    }

    /** 0.1.11.454: armour is struck here, and nobody cries out. */
    @Override @Nullable protected SoundEvent getHurtSound(DamageSource source) { return WingmanFrame.struck(source); }
    /** One that is shot down has its own bang ({@link WingmanHomeward#shootDown}). */
    @Override @Nullable protected SoundEvent getDeathSound() { return null; }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !homeward.secured) {
            // 0.1.11.304 (C1): a fatal hit shoots it down: it falls smoking, its gear goes home and is repaired for 2 minutes
            // (it used to break off at 1 health and limp home)
            homeward.shootDown(source);
            return;
        }
        // 0.1.11.450: lost in the void it was lost like any other; an administrator's /kill is not a loss
        if (!level().isClientSide && !homeward.secured && source.is(DamageTypes.FELL_OUT_OF_WORLD)) homeward.lost();
        homeward.secure();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        try {
            if (!level().isClientSide && reason.shouldDestroy()) homeward.secure();
        } catch (RuntimeException e) {
            // 0.1.10.5: the removal itself must go through, or the error comes back every tick
            Singularity_Iteration.LOGGER.error("Wingman {}: sending the suit home failed", getUUID(), e);
        } finally {
            super.remove(reason);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { }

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
            if (!level().isClientSide) homeward.startReturn(Component.translatable("message.mio_icif.wingman.recalled", 1));
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.CONSUME;
        return InteractionResult.PASS;
    }

    /** 0.1.11.428: the landing of a slam is drawn on the ground at once, with its blow. */
    @Override
    public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACTION.equals(key) && level().isClientSide && tickCount > 0 && action() == WingmanStrikes.Action.SLAM_IMPACT)
            moveTo(lerpTargetX(), lerpTargetY(), lerpTargetZ(), getYRot(), getXRot());
    }

    /** 0.1.11.450: every client hears of a hit with its source, before the body reels from it. */
    @Override
    public void handleDamageEvent(DamageSource source) {
        anim.struck(frame.from(source));
        super.handleDamageEvent(source);
    }

    /** Blocks between two places from which on it was not flown (187 m/s are 9 a tick). */
    private static final double JUMP = 24;

    /** 0.1.11.428: a slam is drawn where it is: three ticks behind, its blow landed while it still hung in the air. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        // 0.1.11.451: a jump is no flight. On the way there it came through chunks this client had put away, where nothing moves: it hung
        // there for ever, and its owner saw and heard no Wingman any more.
        if (distanceToSqr(x, y, z) > JUMP * JUMP) { moveTo(x, y, z, yRot, xRot); setOldPosAndRot(); }
        if (level().isClientSide) anim.heard(x, y, z);
        super.lerpTo(x, y, z, yRot, xRot, action() == WingmanStrikes.Action.SLAM_FALL || action() == WingmanStrikes.Action.SLAM_IMPACT ? 1 : steps);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && isAlive()) anim.tickClient();
    }

    // ------------------------------------------------------------------ save / load
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        if (armory != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, armory).result().ifPresent(t -> tag.put("Armory", t));
        tag.putInt("Set", set);
        footing.save(tag);
        if (sortie != null) tag.putUUID("Sortie", sortie);   // 0.1.10.5
        tag.putLong("Reserve", upkeep.reserve);                       // 0.1.11.41
        tag.putBoolean("Close", mode() == WingmanMode.CLOSE);
        tag.putByte("State", state());
        homeward.save(tag);
        frame.save(tag);
        duty.save(tag);
        swap.save(tag);
        if (careerKills > 0) tag.putInt("CareerKills", careerKills);   // 0.1.11.312 (P12)
        // 0.1.11.320 (review 4): this sortie's kills, a retreat and a Clean Slate climb survive an unload or a restart
        if (kills > 0) tag.putInt("Kills", kills);
        if (special.cleanSlate >= 0) tag.putInt("CleanSlate", special.cleanSlate);
        log.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        armory = tag.contains("Armory") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Armory")).result().orElse(null) : null;
        set = tag.getInt("Set");
        footing.load(tag);
        homeward.load(tag);
        frame.load(tag);
        duty.load(tag);
        swap.load(tag);
        sortie = tag.hasUUID("Sortie") ? tag.getUUID("Sortie") : null;
        upkeep.reserve = Math.max(0, tag.getLong("Reserve"));   // 0.1.11.41 (absent in older saves: no reserve)
        entityData.set(DATA_MODE, (byte) (tag.getBoolean("Close") ? WingmanMode.CLOSE : WingmanMode.AUTO).ordinal());   // 0.1.11.427: the old "Mode" is not read
        byte state = tag.getByte("State");
        entityData.set(DATA_STATE, state == RETURNING ? RETURNING : state == DOWNED ? DOWNED : ACTIVE);   // 0.1.11.43: a Fulton lift (2) is over
        careerKills = Math.max(0, tag.getInt("CareerKills"));
        kills = Math.max(0, tag.getInt("Kills"));   // 0.1.11.320
        if (tag.contains("CleanSlate")) special.cleanSlate = Math.max(1, tag.getInt("CleanSlate"));   // it climbs straight up and bursts
        log.load(tag, getItemBySlot(EquipmentSlot.CHEST), careerKills);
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
        List<ItemStack> out = new ArrayList<>();
        for (ArmoryPiece p : ArmoryPiece.COLUMNS) out.add(getItemBySlot(p.slot));
        return out;
    }

    // ---- 0.1.11.312 (Wingman audit P6): what the suit's modules give (made once a second, WingmanSuitSynergy)

    WingmanModules.Profile modules = WingmanModules.Profile.NONE;
    int lastHurtTick = -1000;
    /** 0.1.11.454: the last time it was patched up out here. */
    int patchedTick = -1000;
    /** 0.1.11.433: the health the last hit cost it. */
    float lastBlow;

    public WingmanModules.Profile modules() { return modules; }

    void setModules(WingmanModules.Profile p) { modules = p; }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (modules.toxinProof() && (effect.getEffect() == MobEffects.POISON
            || effect.getEffect() == MobEffects.WITHER)) return false;   // toxin filter
        return super.canBeAffected(effect);
    }

    @Override
    public boolean canDrownInFluidType(FluidType type) {
        // 0.1.11.319 (R2, decision one A): it does not drown while it only follows (the owner dives, the squad comes along);
        // in a fight it does, unless it wears the hydrophobic coat
        return !modules.waterproof() && (target != null || targeting.assist != null) && super.canDrownInFluidType(type);
    }

    // ---- 0.1.11.318 (T3): the shield and the power, for the clients

    boolean lowPower;
    private int reeledAt = -1000;

    /** Publishes the shield and (each second, {@code power}) the low-power state; low power starts the sag once. */
    private void syncVitals(boolean power) {
        int shield = WingmanTension.shieldPercent(getAbsorptionAmount(), modules.shield());
        if (power) {
            boolean low = state() == ACTIVE && WingmanTension.lowPower(lowPower, upkeep.enduranceSeconds());
            if (low && !lowPower) act(WingmanStrikes.Action.LOW_POWER);
            lowPower = low;
        }
        int v = shield | (lowPower ? 1 << 8 : 0);
        if (entityData.get(DATA_VITALS) != v) entityData.set(DATA_VITALS, v);
    }

    private void shieldBroke() {
        Vec3 at = position().add(0, getBbHeight() * 0.6, 0);
        WingmanImpact.send(this, this, WingmanImpact.SHIELD_BREAK, 0, at);
        sound(at, mio_icif_sounds.COMBAT_SHIELD_BREAK.get(), 1.5F, 1.0F);
    }

    /** Client: the shield left, 0 to 1 (0 without one). */
    public float shieldFraction() { return (entityData.get(DATA_VITALS) & 0xFF) / 100F; }

    /** Client: low on flight time (the thrusters flicker). */
    public boolean lowPower() { return (entityData.get(DATA_VITALS) & 1 << 8) != 0; }

    /** 0.1.11.312 (P12): the kills of the suit's earlier flights (from its Armory at the deployment). */
    private int careerKills;

    void setCareerKills(int k) { careerKills = Math.max(0, k); }

    /** The veteran rank of the suit: its kills in all, this flight's too. */
    public int rank() { return WingmanRank.of(log.kills(careerKills)); }

    /** 0.1.11.450: the service of a suit is on its chest piece: read when it is put on, written when it comes off ({@link WingmanLog}). */
    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        boolean chest = slot == EquipmentSlot.CHEST && log != null && !level().isClientSide;
        if (chest) log.off(getItemBySlot(slot));
        super.setItemSlot(slot, stack);
        if (chest) log.on(stack);
    }
}
