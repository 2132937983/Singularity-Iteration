package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.miophas.singularity_iteration.common.advent.Berth;
import com.miophas.singularity_iteration.common.advent.Body;
import com.miophas.singularity_iteration.common.advent.Course;
import com.miophas.singularity_iteration.common.advent.Curve;
import com.miophas.singularity_iteration.common.advent.Custody;
import com.miophas.singularity_iteration.common.advent.Plan;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.advent.Schedule;
import com.miophas.singularity_iteration.common.advent.Tempo;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import net.minecraft.server.TickTask;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.armory.ArmoryEvent;
import java.util.List;
import java.util.function.BiFunction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Explosion;
import net.neoforged.neoforge.common.NeoForge;

/**
 * One flying suit piece.
 *
 * <p><b>Deliver</b> pieces carry the real item: they hold position at the launch point
 * until their launch time, fly along {@link ArmoryFlight} onto the owner's body and are
 * equipped on arrival, swapping whatever was worn back into the Armory. They are saved
 * with the chunk, and every failure path (owner offline / dead / in another dimension,
 * timeout, entity killed, chunk asleep) gives the item back to the Armory or drops it - never deletes it.
 *
 * <p><b>Return</b> pieces are purely visual echoes of the gear that went home; the swap
 * already happened, so they carry a copy, are never saved and simply vanish.
 *
 * <p>Clients compute the path themselves from the synced launch data and the target's
 * interpolated position, so the flight is smooth regardless of the network update rate.
 *
 * <p>0.1.11.463: at the contact ({@link #duration} ticks after the start) the worn piece and the new one change places in one step
 * ({@link #seat}); who has the item is {@link Custody}'s. Everything after that is a picture: the entity stays as {@link #MODE_SEATED}
 * for as long as the clients close its parts ({@link Plan}), and it may vanish at any moment without changing anything.
 */
@SuppressWarnings("null")
public class ArmoryPieceEntity extends Entity {
    public static final byte MODE_DELIVER = 0, MODE_RETURN = 1, MODE_STRAIGHT = 2;
    /** 0.1.11.463: the item is worn; this is only what the clients need to close the piece on the body. */
    public static final byte MODE_SEATED = 3;
    private static final int OWNER_GRACE_TICKS = 60;
    private static final int MAX_EXTRA_LIFETIME = 400;

    private static final EntityDataAccessor<ItemStack> DATA_ITEM = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> DATA_PIECE = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_TARGET = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> DATA_START = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> DATA_END = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Long> DATA_LAUNCH = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.LONG);
    /** 0.1.11.463: how the parts come and go ({@link Plan#pack}). */
    private static final EntityDataAccessor<Long> DATA_PLAN = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_DURATION = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.INT);
    /** 0.1.11.445: the way through a full-size hall ({@link ArmoryFlight.Way}): its seat (x is NaN: none), the mouth, the gate and its direction (down: no gate). Not saved. */
    private static final EntityDataAccessor<Vector3f> DATA_SEAT = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> DATA_MOUTH = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> DATA_GATE = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Direction> DATA_THROUGH = SynchedEntityData.defineId(ArmoryPieceEntity.class, EntityDataSerializers.DIRECTION);

    // server-only state
    @Nullable private UUID owner;
    @Nullable private GlobalPos armory;
    /** 0.1.8.0: the wearer when it is not the owner (a companion, for example a Touhou Little Maid maid). */
    @Nullable private UUID companion;
    private int suit;
    private int missingOwnerTicks;
    private final Custody custody = new Custody();
    /** 0.1.11.463: a piece for the main hand: the place of the pack it was called into, and what lay there then. */
    private int hand = -1;
    /** 0.1.11.485: it is for the pack: {@link #hand} is the place it had there last, and nothing makes room for it. */
    private boolean packs;

    void packed(int slot) {
        packs = true;
        hand = slot;
    }
    private Item held = Items.AIR;
    /** 0.1.11.469 (KINESIS): the stack itself that lay there, and how it was then. Null after a restart: only {@link #held} is saved. */
    @Nullable private ItemStack lay, was;
    /** 0.1.11.466: it came with a whole suit: the chestplate brings the scheme with it in which the suit was worn last. */
    private boolean whole;
    /** Where the wearer stood in the last tick (a teleport takes the piece along). */
    @Nullable private Vec3 stood;
    /** 0.1.11.445: its chunk went to sleep with it; it is on its way home in the next tick. */
    private boolean stranded;
    /** The server tick in which it last moved. */
    private int lastTick;

    /** Client-side audiovisual hook (sounds, particles), installed by the client setup. */
    public interface Effects { void tick(ArmoryPieceEntity piece); }
    @Nullable public static volatile Effects CLIENT_EFFECTS;

    /** Client side: the body of a wearer as it is drawn. */
    public interface Bodies { Body of(Entity wearer, float partialTick); }
    @Nullable public static volatile Bodies CLIENT_BODIES;
    /** Client-side memory of what has already been played for this piece. */
    public int fxFlags;
    /** Where a purged piece left the body (frozen when its thrusters fire). */
    @Nullable private Vec3 purgeEnd;

    public ArmoryPieceEntity(EntityType<? extends ArmoryPieceEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    public static ArmoryPieceEntity deliver(ServerLevel level, ServerPlayer owner, ItemStack item, ArmoryPiece piece, Vec3 start,
                                            GlobalPos armory, int suit, int delayTicks, int durationTicks) {
        ArmoryPieceEntity e = new ArmoryPieceEntity(ArmoryRegistry.PIECE_ENTITY.get(), level);
        e.owner = owner.getUUID();
        e.armory = armory;
        e.suit = suit;
        e.setup(item, piece, MODE_DELIVER, owner.getId(), start, start, level.getGameTime() + delayTicks, durationTicks);
        if (piece == ArmoryPiece.MAINHAND) {
            e.hand = owner.getInventory().selected;
            e.lay = owner.getInventory().getSelected();
            e.was = e.lay.copy();
            e.held = e.lay.getItem();
        }
        return e;
    }

    /**
     * A deliver piece for a companion of {@code owner} (0.1.8.0, remote equip). The piece flies to
     * {@code wearer} and is equipped there; the old piece of that slot flies home to the Armory.
     */
    public static ArmoryPieceEntity deliverTo(ServerLevel level, ServerPlayer owner, LivingEntity wearer, ItemStack item,
                                              ArmoryPiece piece, Vec3 start, GlobalPos armory, int suit, int delayTicks, int durationTicks) {
        ArmoryPieceEntity e = deliver(level, owner, item, piece, start, armory, suit, delayTicks, durationTicks);
        e.companion = wearer.getUUID();
        e.hand = -1;
        e.lay = e.was = null;
        e.entityData.set(DATA_TARGET, wearer.getId());
        return e;
    }

    /**
     * 0.1.11.64 (hit feel and constructivist FX phase Q3): a visual echo flying in a straight line from {@code start} to
     * {@code end} in {@code duration} ticks (the Clean Slate pieces going home).
     */
    public static ArmoryPieceEntity straight(ServerLevel level, Entity from, ItemStack copy, ArmoryPiece piece, Vec3 start, Vec3 end, int duration) {
        ArmoryPieceEntity e = new ArmoryPieceEntity(ArmoryRegistry.PIECE_ENTITY.get(), level);
        e.setup(copy, piece, MODE_STRAIGHT, from.getId(), start, end, level.getGameTime(), duration);
        return e;
    }

    public static ArmoryPieceEntity echo(ServerLevel level, Entity from, ItemStack copy, ArmoryPiece piece, Vec3 start, Vec3 end) {
        ArmoryPieceEntity e = new ArmoryPieceEntity(ArmoryRegistry.PIECE_ENTITY.get(), level);
        int duration = ArmoryFlight.PURGE_TICKS + ArmoryFlight.returnTicksFor(ArmoryFlight.length(start, end));
        e.setup(copy, piece, MODE_RETURN, from.getId(), start, end, level.getGameTime(), duration);
        if (from instanceof LivingEntity body) e.as(SuitCall.leave(body, SuitCall.route(copy, SuitCall.eclipse(piece == ArmoryPiece.CHEST ? copy : body.getItemBySlot(EquipmentSlot.CHEST)))));
        return e;
    }

    private void setup(ItemStack item, ArmoryPiece piece, byte mode, int target, Vec3 start, Vec3 end, long launch, int duration) {
        entityData.set(DATA_ITEM, item);
        entityData.set(DATA_PIECE, piece.ordinal());
        entityData.set(DATA_MODE, mode);
        entityData.set(DATA_TARGET, target);
        entityData.set(DATA_START, start.toVector3f());
        entityData.set(DATA_END, end.toVector3f());
        entityData.set(DATA_LAUNCH, launch);
        entityData.set(DATA_DURATION, Math.max(1, duration));
        setPos(start);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ITEM, ItemStack.EMPTY);
        builder.define(DATA_PIECE, 0);
        builder.define(DATA_MODE, MODE_DELIVER);
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_START, new Vector3f());
        builder.define(DATA_END, new Vector3f());
        builder.define(DATA_LAUNCH, 0L);
        builder.define(DATA_DURATION, 20);
        builder.define(DATA_PLAN, Plan.PLAIN.pack());
        builder.define(DATA_SEAT, new Vector3f(Float.NaN, 0, 0));
        builder.define(DATA_MOUTH, new Vector3f());
        builder.define(DATA_GATE, new Vector3f());
        builder.define(DATA_THROUGH, Direction.DOWN);
    }

    /** 0.1.11.445: this piece leaves or enters a bay of the full-size hall. */
    ArmoryPieceEntity by(@Nullable ArmoryFlight.Way way) {
        if (way == null) return this;
        entityData.set(DATA_SEAT, way.seat().toVector3f());
        entityData.set(DATA_MOUTH, way.mouth().toVector3f());
        if (way.gate() != null) entityData.set(DATA_GATE, way.gate().toVector3f());
        entityData.set(DATA_THROUGH, way.gate() == null ? Direction.DOWN : Direction.getNearest(way.through()));
        return this;
    }

    /** 0.1.11.463: this piece comes or goes by {@code plan}. */
    ArmoryPieceEntity as(Plan plan) {
        entityData.set(DATA_PLAN, plan.pack());
        return this;
    }

    private Plan plan = Plan.PLAIN;

    /** 0.1.11.463: how its parts come and go. */
    public Plan plan() { return plan; }

    @Nullable private Bay bay;

    /** 0.1.11.470 (BASTION): the bay it comes from or goes to, hand in hand with its wearer; null: it flies. */
    @Nullable
    public Bay bay() { return bay; }

    /** An echo goes by {@code p}; one that only has to get into its bay keeps to the way of the bay. */
    private ArmoryPieceEntity goes(Plan p) { return bay == null ? as(p) : into(bay, p.route()); }

    /** An echo goes back into {@code bay}: all pieces end together, so the one that was put on last is the first to move. */
    private ArmoryPieceEntity into(Bay bay, Route route) {
        Plan p = Plan.docked(route, Tempo.STANDARD, bay.turn(), piece().ordinal());
        int back = Berth.back(p.formation(), p.tempo(), piece().ordinal());
        entityData.set(DATA_DURATION, back);
        entityData.set(DATA_LAUNCH, level().getGameTime() + Math.max(0, Berth.whole(p.formation(), p.tempo()) - back));
        return as(p);
    }

    /** Somebody else stood at the bay, or this is the second thought of the same player: what is not worn yet goes back. False: nothing was on its way. */
    static boolean halt(ServerPlayer player, Bay at) {
        boolean any = false;
        for (ArmoryPieceEntity e : List.copyOf(UNDER_WAY.getOrDefault(player.getUUID(), List.of()))) {
            if (e.bay == null || e.age(0) >= e.duration() || e.bay.feet().distanceToSqr(at.feet()) > 0.01) continue;
            e.giveBack(player);
            any = true;
        }
        return any;
    }

    @Nullable private ArmoryFlight.Way way;

    /** 0.1.11.445: the way through a full-size hall, or null: this piece has nothing to do with one. */
    @Nullable
    public ArmoryFlight.Way way() { return way; }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == DATA_PLAN) plan = Plan.unpack(entityData.get(DATA_PLAN));
        if (key == DATA_PLAN || key == DATA_START || key == DATA_END || key == DATA_MODE) bay = Bay.of(plan, isReturn() ? new Vec3(entityData.get(DATA_END)) : start());
        if (key != DATA_SEAT && key != DATA_MOUTH && key != DATA_GATE && key != DATA_THROUGH) return;
        Vector3f seat = entityData.get(DATA_SEAT);
        Direction through = entityData.get(DATA_THROUGH);
        way = Float.isNaN(seat.x) ? null : new ArmoryFlight.Way(new Vec3(seat), new Vec3(entityData.get(DATA_MOUTH)),
            through == Direction.DOWN ? null : new Vec3(entityData.get(DATA_GATE)), Vec3.atLowerCornerOf(through.getNormal()));
    }

    // ------------------------------------------------------------------ accessors (renderer)
    public ItemStack item() { return entityData.get(DATA_ITEM); }
    public ArmoryPiece piece() { return ArmoryPiece.VALUES[Math.floorMod(entityData.get(DATA_PIECE), ArmoryPiece.VALUES.length)]; }
    /** It goes: a picture of a piece that is stored already. */
    public boolean isReturn() { return entityData.get(DATA_MODE) == MODE_RETURN || isStraight(); }

    /** 0.1.11.463: its item is worn; the parts are still closing. */
    public boolean isSeated() { return entityData.get(DATA_MODE) == MODE_SEATED; }

    /** 0.1.11.463: whether the item it shows is the real one. */
    public boolean carries() { return entityData.get(DATA_MODE) == MODE_DELIVER && custody.carries(); }

    /** 0.1.11.64: a visual echo that flies straight from its start to its end, faster and faster (no pop-off). */
    public boolean isStraight() { return entityData.get(DATA_MODE) == MODE_STRAIGHT; }
    public Vec3 start() { return new Vec3(entityData.get(DATA_START)); }
    public long launchTime() { return entityData.get(DATA_LAUNCH); }
    public int duration() { return entityData.get(DATA_DURATION); }
    @Nullable public Entity target() { return level().getEntity(entityData.get(DATA_TARGET)); }

    /**
     * Client clock of the flight: ticks since launch at the last client tick. The level time on a
     * client jumps when the server corrects it (once a second) and stalls when a tick is late, so
     * frames read this smooth counter instead and it only drifts gently back to the level time.
     */
    private double clientClock = Double.NaN;

    /** Raw flight progress 0..1 (negative before launch). */
    public double progress(float partialTick) {
        return age(partialTick) / duration();
    }

    /** Ticks since launch (negative before), smooth between ticks on the client. */
    public float age(float partialTick) {
        if (!Double.isNaN(clientClock)) return (float) (clientClock + partialTick);
        return (float) (level().getGameTime() + partialTick - launchTime());
    }

    private void advanceClientClock() {
        double level = level().getGameTime() - launchTime();
        if (Double.isNaN(clientClock) || Math.abs(level - clientClock) > 4) {
            clientClock = level;
        } else {
            clientClock += 1;
            clientClock += (level - clientClock) * 0.1;
        }
    }

    /** 0.1.11.463: ticks since the contact (negative before): the moment from which the piece counts as worn and its parts go home. */
    public float since(float partialTick) { return age(partialTick) - duration(); }

    /** Where the wearer is, and how: as it is drawn on a client, upright on the server. */
    public Body body(Entity target, float partialTick) {
        Bodies bodies = level().isClientSide ? CLIENT_BODIES : null;
        if (bodies != null) return bodies.of(target, partialTick);
        return upright.standing((float) Math.toRadians(bodyYaw(target, partialTick)));
    }

    private final Body upright = new Body();

    /** Where the piece is heading this frame. */
    public Vec3 destination(float partialTick) {
        if (isReturn()) return new Vec3(entityData.get(DATA_END));
        Entity target = target();
        return target != null ? ArmoryFlight.dockPoint(target, partialTick, piece()) : start();
    }

    public static float bodyYaw(Entity target, float partialTick) {
        return target instanceof LivingEntity living
            ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) : target.getYRot();
    }

    /** The middle of the piece (before its parts go their own ways, and after they are home). */
    public Vec3 flightPosition(float partialTick) { return flightPosition(partialTick, 0); }

    /** 0.1.11.484: where it will be {@code later} ticks from now, if its wearer stays as he is: the rest of its way, for the lattice view. */
    public Vec3 flightPosition(float partialTick, float later) {
        if (bay != null) {      // between its place in the bay and the one on the body
            Entity wearer = target();
            Vec3 hang = bay.hang(piece());
            float k = (age(partialTick) + later) / duration();
            return wearer == null ? hang : hang.lerp(ArmoryFlight.dockPoint(wearer, partialTick, piece()), Curve.glide(isReturn() ? 1 - k : k));
        }
        if (isReturn()) return returnPosition(partialTick, later);
        float a = age(partialTick) + later;
        if (a <= 0) return hatchPosition(a);
        Entity target = target();
        if (target == null) return start();
        int flight = duration();
        if (a >= flight) return ArmoryFlight.dockPoint(target, partialTick, piece());
        Vec3 feet = target.getPosition(partialTick);
        Body body = body(target, partialTick);
        Vector3f from = start().subtract(feet).toVector3f(), at = new Vector3f();
        float u = a / Course.fly(flight, plan.settle());
        if (way != null) {      // out of the hall first; from the gate on it knows its wearer
            Vector3f meet = Course.meeting(plan, piece().ordinal(), body, from, at);
            at = ArmoryFlight.leave(way, feet.add(meet.x, meet.y, meet.z), ArmoryFlight.forward(bodyYaw(target, partialTick)), piece(), Course.gone(u)).subtract(feet).toVector3f();
        } else Course.at(plan, piece().ordinal(), body, from, Math.min(1, u), at);
        if (!piece().isArmor()) {      // a tool has no parts: it comes into the hand
            Vec3 dock = ArmoryFlight.dockPoint(target, partialTick, piece()).subtract(feet);
            at.lerp(dock.toVector3f(), Curve.glide(a, flight - 12 * Schedule.scale(plan.settle()) - 2, flight));
        }
        return feet.add(at.x, at.y, at.z);
    }

    /** Pressurise in the hatch: rises out of the Armory top, shaking, before launch. */
    private Vec3 hatchPosition(float a) {
        double k = Mth.clamp(1 + a / ArmoryFlight.HATCH_TICKS, 0, 1);
        if (way != null) return way.seat().lerp(way.mouth(), k * k);      // 0.1.11.445: off the suit in its bay and straight out
        double rise = -0.55 * Math.pow(1 - k, 2);
        double shake = k > 0.5 ? Math.sin(a * 13.0) * 0.015 * k : 0;
        return start().add(shake, rise, Math.cos(a * 11.0) * shake);
    }

    /** Burst direction of this piece: its own outward direction, scattered a little per entity. */
    private Vec3 burstOffset(float yaw, double k) {
        float scatter = ((getId() * 37) % 61 - 30);          // stable +-30 degrees per piece
        return ArmoryFlight.purgeOffset(piece(), yaw + scatter, ArmoryFlight.BURST_DISTANCE * k);
    }

    /** Purge (pop off the body), then a hard boost towards home. */
    private Vec3 returnPosition(float partialTick, float later) {
        float age = age(partialTick) + later;
        if (isStraight()) {
            double u = Mth.clamp(age / Math.max(1.0, duration()), 0, 1);
            return start().add(destination(partialTick).subtract(start()).scale(u * u));   // straight, faster and faster
        }
        Entity target = target();
        if (age < ArmoryFlight.PURGE_TICKS) {
            if (target == null) return start();
            float yaw = target instanceof LivingEntity living
                ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) : target.getYRot();
            return ArmoryFlight.dockPoint(target, partialTick, piece()).add(burstOffset(yaw, piece().isArmor() ? Curve.glide(age, 0, ArmoryFlight.PURGE_TICKS) : ArmoryFlight.burstCurve(Math.max(0, age))));
        }
        Vec3 purgeEnd = this.purgeEnd;
        if (purgeEnd == null) {
            if (target != null) {
                float yaw = target instanceof LivingEntity living ? living.yBodyRot : target.getYRot();
                purgeEnd = ArmoryFlight.dockPoint(target, 1.0F, piece()).add(burstOffset(yaw, ArmoryFlight.burstCurve(ArmoryFlight.PURGE_TICKS)));
            } else {
                purgeEnd = start();
            }
            if (later <= 0) this.purgeEnd = purgeEnd;      // what is only foreseen is not settled
        }
        if (way != null) {      // 0.1.11.445: to the mouth of its bay, a stop, and onto the suit
            double fly = Math.max(1.0, duration() - ArmoryFlight.PURGE_TICKS - ArmoryFlight.SEAT_TICKS), left = duration() - age;
            if (left > ArmoryFlight.SEAT_TICKS) return ArmoryFlight.comeHome(way, purgeEnd, ArmoryFlight.ease((age - ArmoryFlight.PURGE_TICKS) / fly));
            return way.mouth().lerp(way.seat(), ArmoryFlight.ease(1 - left / ArmoryFlight.SEAT_TICKS));
        }
        double u = (age - ArmoryFlight.PURGE_TICKS) / Math.max(1.0, duration() - ArmoryFlight.PURGE_TICKS);
        return ArmoryFlight.bezier(purgeEnd, destination(partialTick), ArmoryFlight.boost(u));
    }

    // ------------------------------------------------------------------ simulation
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) advanceClientClock();
        setPos(flightPosition(0));
        if (level().isClientSide) {
            Effects fx = CLIENT_EFFECTS;
            if (fx != null) fx.tick(this);
            return;
        }
        if (isRemoved()) return;      // it fell out of the world with its owner: see onBelowWorld
        ServerLevel level = (ServerLevel) level();
        lastTick = level.getServer().getTickCount();
        if (isReturn()) {
            if (age(0) >= duration() + 2 || tickCount > duration() + 60) discard();
            return;
        }
        if (item().isEmpty()) {      // 0.1.11.445: read from a save without its item: it hung there for ever
            discard();
            return;
        }
        if (isSeated()) {
            if (since(0) > plan.settle() + AFTERGLOW || tickCount > duration() + 700 || !(target() instanceof LivingEntity body) || !body.isAlive()
                || piece().isArmor() && body.getItemBySlot(piece().slot).getItem() != item().getItem()) discard();      // taken off again: nothing is left to close
            return;
        }
        ServerPlayer player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        LivingEntity wearer = companion == null ? player
            : level.getEntity(companion) instanceof LivingEntity l ? l : null;
        boolean present = wearer != null && wearer.isAlive() && wearer.level() == level;
        if (present && entityData.get(DATA_TARGET) != wearer.getId()) entityData.set(DATA_TARGET, wearer.getId());
        if (!present) {
            stood = null;
            if (++missingOwnerTicks > OWNER_GRACE_TICKS) giveBack(player);
            return;
        }
        missingOwnerTicks = 0;
        if (bay != null && age(0) < duration() && bay.left(wearer)) {      // who walks away leaves the rest of it where it hangs
            giveBack(player);
            return;
        }
        Vec3 now = wearer.position();
        if (bay == null && stood != null && age(0) > 0) {
            Vec3 went = now.subtract(stood);
            if (went.lengthSqr() > 144 && went.subtract(wearer.getKnownMovement()).lengthSqr() > 100) entityData.set(DATA_START, start().add(went).toVector3f());      // a teleport: it was round the wearer, and it stays there
        }
        stood = now;
        if (age(0) >= duration()) seat(wearer, player);
        else if (tickCount > duration() + MAX_EXTRA_LIFETIME + 200) giveBack(player);
    }

    /** Ticks a seated piece stays for what the clients still draw. */
    private static final int AFTERGLOW = 12;

    /** Whether {@code worn} cannot be taken off {@code wearer} (curse of binding). */
    static boolean bound(LivingEntity wearer, ItemStack worn) {
        return !worn.isEmpty() && !(wearer instanceof Player p && p.isCreative()) && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** The place of the pack a piece for the main hand goes to: where it was called into as long as nobody put something else there, else a free one; -1: none. */
    private int place(ServerPlayer player) {
        var inv = player.getInventory();
        if (packs) return Custody.stow(hand, hand >= 0 && hand < 9 && inv.items.get(hand).isEmpty(), spare(player), inv.getFreeSlot());
        return Custody.grasp(hand, hand >= 0 && hand < 9 && untouched(inv), inv.selected, inv.getSelected().isEmpty(), inv.getFreeSlot());
    }

    /** What lay at {@link #hand} when this piece was called lies there still. 0.1.11.469 (KINESIS): another tool of the same kind is another tool. */
    private boolean untouched(Inventory inv) {
        ItemStack lies = inv.items.get(hand);
        if (lay == null || was == null) return lies.getItem() == held;
        if (lies.isEmpty() || was.isEmpty()) return lies.isEmpty() && was.isEmpty();
        boolean elsewhere = false;
        for (int i = 0; i < inv.getContainerSize() && !elsewhere; i++) elsewhere = i != hand && !lay.isEmpty() && inv.getItem(i) == lay;
        return Custody.same(lies == lay, ItemStack.isSameItemSameComponents(lies, was), elsewhere);
    }

    /**
     * 0.1.11.466: notes that {@code incoming} is worn and where it belongs, and says where {@code old} came from: its place in the Armory,
     * or null when it is from elsewhere. Without the ledger of this Armory {@code old} goes to the place that is free now.
     */
    @Nullable
    private HomeLedger.Home noted(ServerPlayer player, ArmoryPiece piece, ItemStack old, ItemStack incoming) {
        ArmoryOrigin origin = player.getData(ArmoryRegistry.ORIGIN);
        HomeLedger.Home back = origin.home(armory, piece, old);
        player.setData(ArmoryRegistry.ORIGIN, origin.gone(piece, old).came(piece, suit, incoming));
        return back;
    }

    /** The ledger of {@code player} is that of the Armory this piece came from. */
    private boolean ledger(ServerPlayer player) {
        return box() != null && player.getData(ArmoryRegistry.ORIGIN).armory().filter(at -> at.equals(armory)).isPresent();
    }

    /**
     * 0.1.11.463: the contact. In one step the worn piece comes off and the new one is worn: nobody stands there without protection
     * because of a picture, and no item is in two places. What is drawn after this changes nothing any more.
     */
    private void seat(LivingEntity wearer, @Nullable ServerPlayer player) {
        if (!custody.carries()) return;
        ArmoryPiece piece = piece();
        int place = -1;
        if (piece == ArmoryPiece.MAINHAND && wearer instanceof ServerPlayer sp && (place = place(sp)) < 0) {      // no room for it
            giveBack(player);
            return;
        }
        ItemStack old = place >= 0 ? ((ServerPlayer) wearer).getInventory().items.get(place) : wearer.getItemBySlot(piece.slot);
        if (bound(wearer, old)) {      // 0.1.11.445: put on during the flight, and it does not come off: the piece turns back
            giveBack(player);
            return;
        }
        custody.pass(Custody.Holder.WEARER);
        ItemStack incoming = item().copy();
        // 0.1.8.0: no vanilla armor equip sound on a player; the locks are heard instead
        if (place >= 0) ((ServerPlayer) wearer).getInventory().items.set(place, incoming);
        else if (wearer instanceof ServerPlayer sp) equipSilently(sp, piece.slot, incoming);
        else wearer.setItemSlot(piece.slot, incoming);
        entityData.set(DATA_ITEM, incoming.copy());      // a picture from now on
        entityData.set(DATA_MODE, MODE_SEATED);
        if (wearer instanceof ServerPlayer sp) shut(sp);
        putAway(wearer, player, piece, old, incoming);
        // last, when every item is where it belongs: these call the code of others
        if (whole && player != null && wearer == player && piece == ArmoryPiece.CHEST) SuitSchemes.arrived(player, incoming);      // it goes on in the scheme in which it was worn last
        if (player != null) NeoForge.EVENT_BUS.post(new ArmoryEvent.PieceDocked(player, wearer, piece.slot, incoming));      // 0.1.8.0 public API
    }

    /**
     * A window that belongs to an item in the hand (a scanner, a backpack of another mod) writes into that item when it shuts. It shuts
     * now, before the item goes anywhere: later it would write into a stack that nobody has any more.
     */
    static void shut(ServerPlayer player) {
        if (player.containerMenu != player.inventoryMenu && !player.containerMenu.stillValid(player)) player.closeContainer();
    }

    /** What was worn goes: into the pack, home into the Armory, or at the worst to the feet of the wearer. */
    private void putAway(LivingEntity wearer, @Nullable ServerPlayer player, ArmoryPiece piece, ItemStack old, ItemStack incoming) {
        boolean mine = player != null && wearer == player && ledger(player);
        HomeLedger.Home back = mine ? noted(player, piece, old, incoming) : null;
        // the remote stays with its owner: it moves to a free inventory slot instead of flying home
        if (old.getItem() instanceof ArmoryRemoteItem && wearer instanceof ServerPlayer sp) {
            stash(sp, old);
            return;
        }
        if (old.isEmpty()) return;
        if (mine && back == null && !piece.isArmor() && spare(player) >= 0) {      // it was in the hand and is not from the Armory: there is room for it in the pack
            stash(player, old);
            return;
        }
        // 0.1.11.470: a gear wall takes back what is its own; anything else that was in the hand goes into the pack, as long as there is room
        if (wall() != null && !wall().awaits(old) && player != null && wearer == player && spare(player) >= 0) {
            stash(player, old);
            return;
        }
        int set = suit;
        ItemStack rest = old;
        mio_icif_armory box = box();
        if (ArmoryRules.isSummonable(old)) {
            if (box == null) rest = storeHome(old.copy(), piece);
            else {
                var kept = box.keep(back, suit, piece, old.copy());
                set = kept.set();
                rest = kept.rest();
            }
        }
        if (!rest.isEmpty()) {
            if (back != null) player.setData(ArmoryRegistry.ORIGIN, player.getData(ArmoryRegistry.ORIGIN).kept(back));      // no room for it at home: it stays with the player, and is still from there
            ArmoryDispatch.hand(rest, player, wearer);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        ArmoryPieceEntity away = echoHome(level, wearer, old, piece, ArmoryFlight.dockPoint(wearer, 1.0F, piece), armory, set);
        // 0.1.11.470: into a bay it goes at once, without waiting for the others
        if (away.bay != null) away.entityData.set(DATA_LAUNCH, level.getGameTime());
        level.addFreshEntity(away.bay != null ? away : away.as(new Plan(away.plan().route(), away.plan().formation(), plan.tempo(), away.plan().seed(), plan.tempo().settle)));
    }

    /**
     * Equips a stack without the vanilla equip sound (0.1.8.0). It writes the player inventory
     * directly. Vanilla detects the equipment change in the next living tick: it updates the
     * attributes, fires {@code LivingEquipmentChangeEvent} and sends the equipment to the clients.
     * Only {@code setItemSlot} plays the armor equip sound.
     */
    static void equipSilently(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
        var inv = player.getInventory();
        switch (slot) {
            case HEAD, CHEST, LEGS, FEET -> inv.armor.set(slot.getIndex(), stack);
            case MAINHAND -> inv.items.set(inv.selected, stack);
            case OFFHAND -> inv.offhand.set(0, stack);
            default -> player.setItemSlot(slot, stack);
        }
    }

    /** Puts a stack into a free main-inventory slot other than the selected one, else drops it. */
    static void stash(ServerPlayer player, ItemStack stack) {
        int to = spare(player);
        if (to >= 0) player.getInventory().items.set(to, stack);
        else player.drop(stack, false);
    }

    /** A free slot of the pack other than the one in the hand, or -1. */
    private static int spare(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) if (i != inv.selected && inv.items.get(i).isEmpty()) return i;
        return -1;
    }

    /**
     * 0.1.11.445: an echo that flies home to where suit {@code set} has its place: into its bay, to its rack, to the hatch of its
     * pod, else to the top of its home block (before, everything flew to the middle of the Armory or of the projector).
     */
    static ArmoryPieceEntity echoHome(ServerLevel level, Entity from, ItemStack copy, ArmoryPiece piece, Vec3 at, @Nullable GlobalPos home, int set) {
        if (home != null && home.dimension() == level.dimension() && level.isLoaded(home.pos())) {
            Vec3 top = null;
            ArmoryPieceEntity in = into(level, from, copy, piece, at, home, set);
            if (in != null) return in;
            if (level.getBlockEntity(home.pos()) instanceof mio_icif_armory box) {
                ArmoryHangarBlockEntity hall = box.hallFor(set);
                if (hall != null && hall.seat(set, piece).distanceTo(at) <= ArmoryFlight.LOCAL_LAUNCH_RANGE) {
                    ArmoryFlight.Way way = hall.way(set, piece, at);
                    ArmoryPieceEntity e = echo(level, from, copy, piece, at, way.seat()).by(way);
                    e.entityData.set(DATA_DURATION, ArmoryFlight.PURGE_TICKS + ArmoryFlight.homeTicks(way, at));
                    return e;
                }
                if (set >= 0) top = box.launchTopFor(set);
            } else if (level.getBlockEntity(home.pos()) instanceof PieceStore store) top = store.mouth(copy);
            if (top != null && top.distanceTo(at) <= ArmoryFlight.LOCAL_LAUNCH_RANGE) return echo(level, from, copy, piece, at, top);
        }
        return echo(level, from, copy, piece, at, homeTarget(level, home, at));
    }

    /** 0.1.11.470 (BASTION): the suit has a bay and its wearer stands before it: the pieces go off and into it, the one that was put on last first. Null: it is not so. */
    @Nullable
    private static ArmoryPieceEntity into(ServerLevel level, Entity from, ItemStack copy, ArmoryPiece piece, Vec3 at, GlobalPos home, int set) {
        var block = level.getBlockEntity(home.pos());
        ArmorShowcaseBlockEntity pod = block instanceof mio_icif_armory box ? set < 0 ? null : box.podFor(set) : block instanceof ArmorShowcaseBlockEntity s ? s : null;
        Bay bay = pod == null ? null : pod.bay();
        if (bay == null || !(from instanceof LivingEntity body) || !bay.reaches(body)) return null;
        pod.refreshLink();      // it is in there already, and its picture comes after it
        ArmoryPieceEntity e = echo(level, from, copy, piece, at, bay.feet());
        return e.into(bay, e.plan().route());
    }

    /** Fly-home target: the home block's top when close, else a point high up towards it. */
    public static Vec3 homeTarget(Level here, @Nullable GlobalPos armory, Vec3 from) {
        if (armory != null && armory.dimension() == here.dimension()) {
            Vec3 top = Vec3.atCenterOf(armory.pos()).add(0, here.getBlockEntity(armory.pos()) instanceof ArmorShowcaseBlockEntity ? 0.6 : 0.7, 0);
            if (top.distanceTo(from) <= ArmoryFlight.LOCAL_LAUNCH_RANGE) return top;
            Vec3 dir = top.subtract(from);
            return from.add(new Vec3(dir.x, 0, dir.z).normalize().scale(30)).add(0, 18, 0);
        }
        return from.add(0, 24, 0);
    }

    /**
     * Unlocks every listed worn piece at the same instant: the locks release, the pieces blow
     * off the body in all directions (one "whump") and then thrust home to {@code home}
     * (an Armory or an Armor Showcase), where {@code store} puts them away. Pieces that do not
     * fit go to the inventory instead. Returns the number of pieces purged. {@code set}: the suit of the Armory they go to, or -1.
     */
    public static int burstPurge(ServerPlayer player, List<ArmoryPiece> pieces, GlobalPos home, int set,
                                 BiFunction<ArmoryPiece, ItemStack, ItemStack> store) {
        return burstPurge(player, pieces, home, (piece, stack) -> new mio_icif_armory.Kept(set, store.apply(piece, stack)));
    }

    /** Puts a piece away and says into which suit it went. */
    interface Store { mio_icif_armory.Kept put(ArmoryPiece piece, ItemStack stack); }

    /** 0.1.11.466: the same, when each piece has a place of its own. */
    static int burstPurge(ServerPlayer player, List<ArmoryPiece> pieces, GlobalPos home, Store store) {
        ServerLevel level = (ServerLevel) player.level();
        int purged = 0;
        boolean loud = false;
        boolean eclipse = SuitCall.eclipse(player.getItemBySlot(EquipmentSlot.CHEST));
        for (ArmoryPiece piece : pieces) {
            ItemStack old = player.getItemBySlot(piece.slot);
            if (old.isEmpty() || !ArmoryRules.isSummonable(old)) continue;
            if (old.getItem() instanceof ArmoryRemoteItem) continue;      // the remote never flies away from its owner
            if (bound(player, old)) continue;
            player.setItemSlot(piece.slot, ItemStack.EMPTY);
            shut(player);
            ItemStack copy = old.copy();
            var kept = store.put(piece, copy.copy());
            ItemStack rest = kept.rest();
            if (!rest.isEmpty()) {
                ArmoryDispatch.hand(rest, player, player);
                continue;
            }
            Vec3 at = ArmoryFlight.dockPoint(player, 1.0F, piece);
            ArmoryPieceEntity echo = echoHome(level, player, copy, piece, at, home, kept.set());
            echo.armory = home;
            level.addFreshEntity(echo.goes(SuitCall.leave(player, SuitCall.route(copy, eclipse))));
            loud |= echo.bay == null;      // into a bay it is put back, and not thrown off
            purged++;
        }
        if (loud) {
            Vec3 c = player.position().add(0, player.getBbHeight() * 0.55, 0);
            level.playSound(null, c.x, c.y, c.z, mio_icif_sounds.ARMORY_PURGE.get(),
                SoundSource.PLAYERS, 1.0F, 0.85F);
            level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 18, 0.35, 0.5, 0.35, 0.12);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.5, 0.3, 0.25);
        }
        return purged;
    }

    /** 0.1.11.470: what one sees of {@code copy} on its way from {@code player} to the wall at {@code home}, where it hangs already. */
    static void leaves(ServerPlayer player, ItemStack copy, GlobalPos home) {
        ServerLevel level = player.serverLevel();
        ArmoryPieceEntity echo = echoHome(level, player, copy, ArmoryPiece.MAINHAND, ArmoryFlight.dockPoint(player, 1, ArmoryPiece.MAINHAND), home, -1);
        echo.armory = home;
        level.addFreshEntity(echo.goes(SuitCall.leave(player, SuitCall.route(copy, false))));
    }

    /** 0.1.11.466: a piece of a suit that was called as a whole. */
    ArmoryPieceEntity whole(boolean whole) {
        this.whole = whole;
        return this;
    }

    /** The Armory it came from, as long as it is its owner's. */
    @Nullable
    private mio_icif_armory box() {
        if (armory == null || owner == null || !(level() instanceof ServerLevel here)) return null;
        ServerLevel home = here.getServer().getLevel(armory.dimension());
        return home != null && home.getBlockEntity(armory.pos()) instanceof mio_icif_armory box && owner.equals(box.owner()) ? box : null;
    }

    /** 0.1.11.470: the gear wall it came from; null: it came from elsewhere. */
    @Nullable
    private GearWallBlockEntity wall() {
        ServerLevel home = armory == null || !(level() instanceof ServerLevel here) ? null : here.getServer().getLevel(armory.dimension());
        return home != null && home.isLoaded(armory.pos()) && home.getBlockEntity(armory.pos()) instanceof GearWallBlockEntity w ? w : null;
    }

    /** Puts an item into the Armory this piece came from; returns what did not fit. 0.1.11.445: not into one that another player owns by now. */
    private ItemStack storeHome(ItemStack stack, ArmoryPiece piece) {
        if (armory == null || !(level() instanceof ServerLevel here)) return stack;
        ServerLevel home = here.getServer().getLevel(armory.dimension());
        if (home == null || owner == null) return stack;
        var block = home.getBlockEntity(armory.pos());
        if (block instanceof mio_icif_armory box && owner.equals(box.owner())) return box.store(suit, piece, stack);
        if (block instanceof PieceStore store && owner.equals(store.owner())) return store.storePiece(piece, stack);
        return stack;
    }

    /** 0.1.11.470: half on and not wanted any more: what is stored already goes back into its bay from where it is now. Null: it has no bay, or there is nobody to see it. */
    @Nullable
    private ArmoryPieceEntity turned(ItemStack copy) {
        Entity wearer = target();
        if (bay == null || stranded || wearer == null || copy.isEmpty() || !(level() instanceof ServerLevel level)) return null;
        ArmoryPieceEntity e = echo(level, wearer, copy, piece(), position(), bay.feet());
        e.as(Plan.docked(plan.route(), plan.formation(), Tempo.STANDARD, bay.turn(), piece().ordinal()));
        e.entityData.set(DATA_DURATION, Berth.back(plan.formation(), Tempo.STANDARD, piece().ordinal()));
        e.entityData.set(DATA_LAUNCH, level.getGameTime() - Berth.behind(plan.formation(), plan.tempo(), Tempo.STANDARD, piece().ordinal(), age(0)));
        return e;
    }

    /** Failure path: item back to the Armory, else to the player, else onto the ground. */
    private void giveBack(@Nullable ServerPlayer player) {
        if (!custody.pass(Custody.Holder.HOME)) return;
        ItemStack stack = item().copy();
        ArmoryPieceEntity back = turned(stack.copy());
        entityData.set(DATA_ITEM, ItemStack.EMPTY);
        ItemStack rest = storeHome(stack, piece());
        if (back != null && rest.isEmpty()) level().addFreshEntity(back);
        ArmoryDispatch.hand(rest, player, stranded && player != null && player.isAlive() ? player : this);
        discard();
    }

    /** 0.1.11.445: the world did not take this piece: the item it still carries (nothing when it has gone home by itself, see {@link #remove}). */
    ItemStack takeBack() {
        if (!custody.pass(Custody.Holder.HOME)) return ItemStack.EMPTY;
        ItemStack stack = item().copy();
        entityData.set(DATA_ITEM, ItemStack.EMPTY);
        return stack;
    }

    // ------------------------------------------------------------------ 0.1.11.445: never left behind
    /** The pieces under way that carry an item, by owner. */
    private static final Map<UUID, List<ArmoryPieceEntity>> UNDER_WAY = ServerState.map();

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!(level() instanceof ServerLevel level) || owner == null || !custody.carries() || isReturn()) return;
        lastTick = level.getServer().getTickCount();
        UNDER_WAY.computeIfAbsent(owner, k -> new ArrayList<>()).add(this);
    }

    /**
     * Its chunk goes to sleep with it, because its owner is far away or in another world: the item would lie there until somebody
     * comes by. It goes home in the next tick (not now: the game is at work on its chunks). When the server stops, it is saved
     * where it is and flies on afterwards.
     */
    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!(level() instanceof ServerLevel level) || owner == null) return;
        List<ArmoryPieceEntity> mine = UNDER_WAY.get(owner);
        if (mine != null && mine.remove(this) && mine.isEmpty()) UNDER_WAY.remove(owner);
        var server = level.getServer();
        if (isRemoved() || !custody.carries() || isReturn() || !server.isRunning()) return;
        stranded = true;
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (!isRemoved() && server.isRunning()) giveBack(server.getPlayerList().getPlayer(owner));
        }));
    }

    /** Once a second, for each player: a piece whose chunk is loaded but does not tick goes home too. */
    static void fetchLeftBehind(ServerPlayer player) {
        List<ArmoryPieceEntity> mine = UNDER_WAY.get(player.getUUID());
        if (mine == null) return;
        for (ArmoryPieceEntity e : List.copyOf(mine)) {
            if (player.server.getTickCount() - e.lastTick <= OWNER_GRACE_TICKS || e.level().tickRateManager().isEntityFrozen(e)) continue;
            e.stranded = true;
            e.giveBack(player);
        }
    }

    /** 0.1.11.445: its owner falls into the void, and it follows: vanilla discards what is below the world, with the item. */
    @Override
    protected void onBelowWorld() {
        if (level().isClientSide || isReturn() || owner == null || !(level() instanceof ServerLevel level)) super.onBelowWorld();
        else giveBack(level.getServer().getPlayerList().getPlayer(owner));
    }

    /** It never goes through a portal: it finds its wearer in this world, or it goes home. */
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }

    /** Whoever removes it (a command, a mod that clears entities), the item goes home. {@link #seat} and {@link #giveBack} have finished before. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && !isReturn() && reason.shouldDestroy()) {
            ItemStack stack = item();
            if (!stack.isEmpty() && custody.pass(Custody.Holder.HOME)) {
                ItemStack rest = storeHome(stack.copy(), piece());
                if (!rest.isEmpty()) spawnAtLocation(rest);
                entityData.set(DATA_ITEM, ItemStack.EMPTY);
            }
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldBeSaved() {
        // a stranded one goes home in a moment: it must not be written down with its chunk as well, unless the server stops before that
        return !isReturn() && custody.carries() && !(stranded && level() instanceof ServerLevel level && level.getServer().isRunning()) && super.shouldBeSaved();
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean ignoreExplosion(Explosion explosion) { return true; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 256 * 256; }

    // ------------------------------------------------------------------ persistence
    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (!item().isEmpty() && carries()) tag.put("Item", item().save(registryAccess()));      // never the picture of one that is worn
        tag.putInt("Piece", entityData.get(DATA_PIECE));
        Vector3f s = entityData.get(DATA_START);
        tag.putFloat("SX", s.x); tag.putFloat("SY", s.y); tag.putFloat("SZ", s.z);
        tag.putLong("Launch", launchTime());
        tag.putInt("Duration", duration());
        tag.putInt("Suit", suit);
        tag.putLong("Plan", plan.pack());
        if (whole) tag.putBoolean("Whole", true);
        if (packs) {
            tag.putBoolean("Packs", true);
            tag.putInt("Hand", hand);
        } else if (hand >= 0) {
            tag.putInt("Hand", hand);
            tag.putString("Held", BuiltInRegistries.ITEM.getKey(held).toString());
        }
        if (owner != null) tag.putUUID("Owner", owner);
        if (armory != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, armory).result().ifPresent(t -> tag.put("Armory", t));
        if (companion != null) tag.putUUID("Companion", companion);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        ItemStack stack = tag.contains("Item") ? ItemStack.parse(registryAccess(), tag.getCompound("Item")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        entityData.set(DATA_ITEM, stack);
        entityData.set(DATA_PIECE, tag.getInt("Piece"));
        entityData.set(DATA_MODE, MODE_DELIVER);
        entityData.set(DATA_START, new Vector3f(tag.getFloat("SX"), tag.getFloat("SY"), tag.getFloat("SZ")));
        entityData.set(DATA_LAUNCH, tag.getLong("Launch"));
        entityData.set(DATA_DURATION, Math.max(1, tag.getInt("Duration")));
        suit = tag.getInt("Suit");
        whole = tag.getBoolean("Whole");
        if (tag.contains("Plan")) entityData.set(DATA_PLAN, tag.getLong("Plan"));      // not there in a save from before 0.1.11.463: the plain way
        packs = tag.getBoolean("Packs");
        hand = tag.contains("Hand") ? tag.getInt("Hand") : -1;
        ResourceLocation was = ResourceLocation.tryParse(tag.getString("Held"));
        held = was == null ? Items.AIR : BuiltInRegistries.ITEM.get(was);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        armory = tag.contains("Armory") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Armory")).result().orElse(null) : null;
        companion = tag.hasUUID("Companion") ? tag.getUUID("Companion") : null;
        if (stack.isEmpty()) custody.pass(Custody.Holder.HOME);
    }
}
