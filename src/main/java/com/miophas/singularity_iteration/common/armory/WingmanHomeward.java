// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.armory.mind.Logbook;
import com.miophas.singularity_iteration.common.armory.mind.Tow;
import com.miophas.singularity_iteration.common.util.Quantity;
import net.minecraft.nbt.CompoundTag;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** How a Wingman leaves (0.1.11.422, out of WingmanEntity): the flight home, shot down, a copy turned away. Every piece of its suit goes to the Armory, its owner or the ground, once. */
public final class WingmanHomeward {
    private final WingmanEntity self;

    WingmanHomeward(WingmanEntity self) { this.self = self; }

    boolean secured, protectedReturn;
    /** 0.1.11.450: a squadmate got hold of it before the ground did: what is left of the repair is half. */
    boolean caught;
    /** Somebody was called for its place already: one loss, one replacement. */
    private boolean replaced;
    /** How fast it fell a tick ago: on the ground the game says 0. */
    private double fell;
    /** 0.1.11.445: why it flies home, for its card. */
    WingmanReason why = WingmanReason.NONE;

    // ---- return home
    /** Starts the flight home. A message, if any, goes to the owner. */
    void startReturn(@Nullable Component message) { startReturn(WingmanReason.ORDERED, message); }

    void startReturn(WingmanReason why, @Nullable Component message) {
        if (self.state() == WingmanEntity.RETURNING || self.state() == WingmanEntity.DOWNED || secured) return;
        this.why = why;
        dropCargo();
        self.duty.clearOrder();
        self.special.endRescue();
        self.setState(WingmanEntity.RETURNING);
        // 0.1.11.450: it goes because it must: a suit with Fill on takes over
        if (self.owner != null && (why == WingmanReason.POWER || why == WingmanReason.WORN || why == WingmanReason.BROKEN)) replace();
        if (message != null && self.level() instanceof ServerLevel world && self.owner != null) {
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(self.owner);
            if (player != null) player.displayClientMessage(message, true);
        }
    }

    private void replace() {
        if (replaced || self.owner == null) return;
        replaced = true;
        WingmanReinforce.schedule(self.owner, self.armory);
    }

    void tickReturn(ServerLevel world) {
        Landing to = landing(world);
        if (to != null && to.hall != null) {      // 0.1.11.445: through the ring, or the front, and backwards into its bay
            if (!self.passage.enter(to.hall, self.set)) self.helm.steer(to.at, WingmanHelm.CRUISE, null);
            return;
        }
        if (to != null && to.bay != null) {      // 0.1.11.483: into a bay of a base he backs
            if (!self.passage.enter(to.pod, to.bay)) self.helm.steer(to.at, WingmanHelm.CRUISE, null);
            return;
        }
        if (to != null) {
            Vec3 top = to.at;
            self.helm.steer(top, WingmanHelm.CRUISE, null);
            if (top.distanceToSqr(self.position()) < 2.0 * 2.0 || self.stateTicks > 400) {
                world.playSound(null, top.x, top.y, top.z, mio_icif_sounds.ARMORY_LATCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                secure();
                self.discard();
            }
            return;
        }
        // far away or in a different dimension: climb out, then the Armory recalls the suit
        self.setDeltaMovement(self.getDeltaMovement().scale(0.8).add(0, 0.12, 0));
        if (self.stateTicks > 30) {
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 1, self.getZ(), 24, 0.12, 0.55, 0.12, 0.35);
            self.sound(mio_icif_sounds.ARMORY_LAUNCH.get(), 1.0F, 1.2F);
            secure();
            self.discard();
        }
    }

    /** Where the flight by itself ends: before the hall or the bay of its suit, or on the hatch. */
    private record Landing(Vec3 at, @Nullable ArmoryHangarBlockEntity hall, @Nullable BlockPos pod, @Nullable Bay bay) { }

    /** Null: its Armory is too far away, in another dimension or not loaded. 0.1.11.293: the pod or the hangar pad of this suit, else the Armory. */
    @Nullable
    private Landing landing(ServerLevel world) {
        mio_icif_armory home = self.loadedArmory(world);
        if (home == null || home.getLevel() != world) return null;
        Vec3 dock = home.wingmanTopFor(self.set);
        if (dock.distanceToSqr(self.position()) >= 160 * 160) return null;
        if (self.stateTicks <= 400) {
            ArmoryHangarBlockEntity hall = home.hallFor(self.set);
            HangarPassage.Exit way = hall == null ? null : hall.exit();
            if (way != null) return new Landing(hall.gate(way), hall, null, null);
            ArmorShowcaseBlockEntity pod = home.podFor(self.set);
            Bay bay = pod == null ? null : pod.berth();
            if (bay != null) return new Landing(bay.mouth(), null, pod.getBlockPos(), bay);
        }
        return new Landing(dock, null, null, null);
    }

    /**
     * 0.1.11.484: the way home that it has before it, for the lattice view: the corners of the way it flies now, and the place where it will stand.
     * @param ticks at the speed it goes home with
     */
    public record Route(List<Vec3> points, int ticks) { }

    /** Null: it is not on its way home, or nobody can say where it goes (it climbs out and is recalled). */
    @Nullable
    public Route route() {
        if (self.state() != WingmanEntity.RETURNING || !(self.level() instanceof ServerLevel world)) return null;
        Landing to = landing(world);
        if (to == null) return null;
        Vec3 stands = to.hall != null ? to.hall.standPoint(self.set) : to.bay != null ? to.bay.feet() : to.at;
        double in = self.passage.homeLeft();
        if (in >= 0) return new Route(List.of(stands), (int) Math.ceil(in));
        List<Vec3> points = new ArrayList<>(self.nav.ahead());
        points.add(to.at);
        double far = 0;
        Vec3 p = self.position();
        for (Vec3 q : points) { far += q.distanceTo(p); p = q; }
        if (!stands.equals(to.at)) points.add(stands);
        double inside = to.hall != null ? HangarPassage.homeTicks() : to.bay != null ? BerthWay.homeTicks() : 0;
        return new Route(points, (int) Math.ceil(far / (WingmanHelm.CRUISE * Math.max(.1, self.frame.parts().top())) + inside));
    }

    /** Lets go of a Fulton cargo in the air; the cargo gets 10 s of Slow Falling. */
    void dropCargo() {
        for (Entity cargo : self.getPassengers()) {
            if (cargo instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200));
            }
        }
        self.ejectPassengers();
    }

    /**
     * Puts every item back: the Armory first (suit {@link WingmanEntity#set}), then the owner inventory, then
     * the ground at this Wingman. Runs at most once. The Armory chunk can load for it.
     * 0.1.10.5: closes the sortie, so a saved copy of this Wingman cannot bring the items back.
     */
    void secure() {
        if (secured || !(self.level() instanceof ServerLevel world)) return;
        self.swap.flushSwap();   // 0.1.11.54: pieces of a swap in flight go back to the suit (or home) with the rest
        secured = true;
        WingmanSorties ledger = WingmanSorties.get(world.getServer());
        if (ledger != null) ledger.close(self.sortie);
        try {
            dropCargo();
        } catch (RuntimeException e) {
            Singularity_Iteration.LOGGER.error("Wingman {}: dropping the cargo failed", self.getUUID(), e);
        }
        mio_icif_armory home = null;
        try {
            if (self.armory != null) {
                ServerLevel level = world.getServer().getLevel(self.armory.dimension());
                if (level != null && level.isInWorldBounds(self.armory.pos()) && level.getBlockEntity(self.armory.pos()) instanceof mio_icif_armory a
                    && self.owner != null && self.owner.equals(a.owner())) home = a;   // 0.1.11.307 (audit S4): only its owner's Armory
            }
        } catch (RuntimeException e) {
            // the items go to the owner or the ground instead
            Singularity_Iteration.LOGGER.error("Wingman {}: the Armory at {} cannot be reached", self.getUUID(), self.armory, e);
        }
        // 0.1.11.450: one that was given up may find another suit in its row: that one keeps its own record and is not in repair
        boolean mine = home != null && home.awaits(self.set, self.sortie);
        ServerPlayer player = self.owner == null ? null : world.getServer().getPlayerList().getPlayer(self.owner);
        // 0.1.11.450: one that comes home with a part that has failed is repaired too, until that part is fit to fly
        int wait = shotDown ? repairTicks() : self.log.untilFit();
        long repairUntil = wait > 0 ? world.getGameTime() + wait : 0;
        Logbook service = self.log.close(home, shotDown);
        // 0.1.11.309 (audit U4): the owner's squad view keeps a card of the shot-down Wingman with its repair time
        if (self.owner != null && repairUntil > 0) WingmanCommands.noteDown(self.owner, self.getUUID(), self.set, self.armory, repairUntil);
        // 0.1.11.311 (P5) Fill; 0.1.11.321: also with the repair turned off in the config (it was scheduled with the card)
        if (shotDown) replace();
        int toArmory = 0, toPlayer = 0, toGround = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack stack = self.getItemBySlot(p.slot);
            if (stack.isEmpty()) continue;
            self.setItemSlot(p.slot, ItemStack.EMPTY);
            if (repairUntil > 0) WingmanRepair.stamp(stack, repairUntil);   // 0.1.11.307 (audit S5): the repair goes with the gear
            ItemStack rest = home != null ? home.store(self.set, p, stack) : stack;
            if (rest.isEmpty()) { toArmory++; continue; }
            if (ArmoryDispatch.pack(rest, player)) { toPlayer++; continue; }
            self.spawnAtLocation(rest);
            toGround++;
        }
        if (shotDown) tellShotDown(world, home, toPlayer, toGround);
        if (home != null && self.upkeep.reserve > 0) {
            // 0.1.11.41: the reserve that was not flown goes back (as far as the Armory has room; without the Armory it is lost)
            home.getEnergyStorage().generateEnergy(self.upkeep.reserve, false);
        }
        self.upkeep.reserve = 0;
        if (mine && service != null) home.careerFrom(self.set, service);      // 0.1.11.450: its suit has it; the row shows it
        else if (mine) home.recordReturn(self.set, self.kills, shotDown);   // 0.1.11.312 (P12)
        if (mine && wait > 0) home.startRepair(self.set, wait);   // 0.1.11.304 (C1): the row shows it at once (the pieces carry it)
        if (home != null) {
            home.releaseDeployed(self.set, self.sortie);   // 0.1.11.39 (G-1)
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
        if (secured || !(self.level() instanceof ServerLevel world)) return !secured;
        WingmanSorties ledger = WingmanSorties.get(world.getServer());
        if (ledger == null) return true;
        if (self.sortie == null) {
            self.sortie = UUID.randomUUID();
            ledger.adopt(self.sortie, self.getUUID());
            return true;
        }
        WingmanSorties.Status status = ledger.status(self.sortie);
        boolean twin = WingmanService.flying(self.owner, self.sortie, self);
        if (status == WingmanSorties.Status.CLOSED || twin) {
            voidCopy(world, twin ? "a Wingman of this sortie is in flight" : "the suit of this sortie went home");
            return false;
        }
        if (status == WingmanSorties.Status.UNKNOWN) ledger.adopt(self.sortie, self.getUUID());
        else ledger.rebind(self.sortie, self.getUUID());
        // 0.1.11.450: it was given up and its row is free: it brings its gear home and is of no squad any more
        if (status == WingmanSorties.Status.LOST && self.state() != WingmanEntity.DOWNED) startReturn(WingmanReason.ORDERED, null);
        return true;
    }

    /** Empties a copy without a drop: its items exist elsewhere (the Armory, the first Wingman). */
    private void voidCopy(ServerLevel world, String reason) {
        secured = true;                 // remove() and die() must not send these items home
        self.upkeep.reserve = 0;                    // 0.1.11.41: nor its reserve (the real Wingman has it)
        self.setSilent(true);
        for (EquipmentSlot s : EquipmentSlot.values()) self.setItemSlot(s, ItemStack.EMPTY);
        Singularity_Iteration.LOGGER.warn(
            "Wingman {} (owner {}, sortie {}) is a copy and was turned away without its items: {}", self.getUUID(), self.owner, self.sortie, reason);
        ServerPlayer player = self.owner == null ? null : world.getServer().getPlayerList().getPlayer(self.owner);
        if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.copy_removed"), false);
    }

    /**
     * 0.1.10.5: a tick of this Wingman threw ({@link WingmanTickGuard}). On the server the suit
     * goes home and the Wingman leaves, instead of a crash that the world would hit again at
     * every load. On a client nothing happens (the server decides).
     */
    void fault(Throwable error) {
        if (self.level().isClientSide || self.isRemoved()) return;
        if (self.level() instanceof ServerLevel world && self.owner != null) {
            ServerPlayer player = world.getServer().getPlayerList().getPlayer(self.owner);
            if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.fault"), false);
        }
        self.discard();   // remove() sends the suit home
    }

    // ------------------------------------------------------------------ 0.1.11.304 (Wingman combat batch 3, the tension)

    /** C1: ticks a Wingman shot down falls at most before it hits (it crashes on the ground, in water or on a wall first). */
    public static final int DOWN_MAX_TICKS = 80;
    /** C1: this Wingman was shot down (its suit is repaired at the Armory when it goes home). */
    boolean shotDown;

    /** C1: true once this Wingman was shot down. */
    public boolean shotDown() { return shotDown; }

    /** 0.1.11.450: it fell out of the world: a loss as any other, with its repair and whoever takes its place. */
    void lost() {
        shotDown = true;
        self.frame.broke();
        self.log.downed();
    }

    /** C1: a fatal hit. The Wingman spins away from the blow and falls smoking; the owner is told at once. */
    void shootDown(DamageSource source) {
        self.setHealth(1.0F);
        protectedReturn = true;
        shotDown = true;
        if (self.passage.running()) self.passage.end();
        dropCargo();
        self.duty.clearOrder();
        self.special.endRescue();
        self.target = null;
        self.targeting.assist = null;
        self.duty.deathGuard = false;
        self.footing.setGround(false);
        self.setState(WingmanEntity.DOWNED);
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        Vec3 away = attacker == null ? Vec3.ZERO : self.position().subtract(attacker.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(0.45);
        self.setDeltaMovement(self.getDeltaMovement().scale(0.4).add(away).add(0, 0.35, 0));
        if (self.level() instanceof ServerLevel world) {
            self.sound(mio_icif_sounds.WINGMAN_FAULT_CORE.get(), 1.0F, 0.85F);
            self.sound(mio_icif_sounds.COMBAT_BLAST_SMALL.get(), 3.0F, 0.96F + self.getRandom().nextFloat() * 0.08F);
            world.sendParticles(ParticleTypes.LARGE_SMOKE, self.getX(), self.getY() + 1, self.getZ(), 8, 0.3, 0.4, 0.3, 0.03);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 1, self.getZ(), 16, 0.3, 0.4, 0.3, 0.25);
        }
        self.frame.broke();
        self.log.downed();
        self.tow.letGo();
        String time = Quantity.duration(WingmanConfig.repairTicks() / 20);
        WingmanCallouts.say(self, WingmanCallouts.Kind.DOWN, () -> true, Component.literal(time));   // true for ever, also when the wreck is gone
        WingmanImpact.send(self, self, WingmanImpact.DOWN, 0, self.position().add(0, self.getBbHeight() * 0.6, 0));
    }

    /**
     * 0.1.11.307 (audit U11): after the crash, the owner is told where the gear really went (the Armory, the inventory, or the
     * ground with its place), by the suit's name. Before, the message came at the fatal hit and always said the Armory.
     */
    private void tellShotDown(ServerLevel world, @Nullable mio_icif_armory home, int toPlayer, int toGround) {
        ServerPlayer player = self.owner == null ? null : world.getServer().getPlayerList().getPlayer(self.owner);
        if (player == null) return;
        Component name = Component.literal(home != null ? home.setName(self.set) : "W" + (Math.floorMod(self.set, 32) + 1));
        String time = Quantity.duration(repairTicks() / 20);
        Component msg = toGround > 0
            ? Component.translatable("message.mio_icif.wingman.shot_down.ground", name, time, self.getBlockX(), self.getBlockY(), self.getBlockZ())
            : toPlayer > 0 ? Component.translatable("message.mio_icif.wingman.shot_down.inventory", name, time)
            : Component.translatable("message.mio_icif.wingman.shot_down", name, time);
        player.displayClientMessage(msg, false);
    }

    /** 0.1.11.450: ticks of repair it needs at home: half when it did not hit the ground. */
    private int repairTicks() { return (int) Math.round(WingmanConfig.repairTicks() * (caught ? Tow.REPAIR : 1)); }

    /** 0.1.11.450: its core runs again, on the line of a squadmate or set down on the ground: it flies home by itself. */
    void wake() {
        self.setHealth(Math.max(1, self.getMaxHealth() * (float) Tow.WAKES));
        why = WingmanReason.BROKEN;
        self.setState(WingmanEntity.RETURNING);
        self.nav.reset();
        self.stuck.reset();
        self.sound(mio_icif_sounds.WINGMAN_RESTART.get(), 1.0F, 1.0F);
        WingmanCallouts.say(self, WingmanCallouts.Kind.AWAKE);
    }

    /** C1: one tick of the fall: it spins and smokes; on the ground, in water, against a wall or after {@link #DOWN_MAX_TICKS} it crashes and its gear goes home. */
    void tickDowned(ServerLevel world) {
        if (self.tow.hang(world)) { hung = self.stateTicks; fell = self.getDeltaMovement().y; return; }      // 0.1.11.450: a squadmate has hold of it
        // off the line again and on the ground, at a speed that breaks nothing: it sits there until its core runs, and gets up by itself
        if (sits()) { hung = self.stateTicks; fell = 0; self.tow.sit(world); return; }
        Vec3 v = self.getDeltaMovement();
        fell = Math.max(-1.6, v.y - 0.07);
        self.setDeltaMovement(v.x * 0.92, fell, v.z * 0.92);
        float yaw = self.getYRot() + 26;
        self.setYRot(yaw);
        self.yBodyRot = yaw;
        self.yHeadRot = yaw;
        world.sendParticles(ParticleTypes.LARGE_SMOKE, self.getX(), self.getY() + 1.1, self.getZ(), 2, 0.15, 0.2, 0.15, 0.01);
        if (self.stateTicks % 3 == 0) world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 1.2, self.getZ(), 4, 0.25, 0.3, 0.25, 0.15);
        if (self.stateTicks % 5 == 0) world.sendParticles(ParticleTypes.LAVA, self.getX(), self.getY() + 1, self.getZ(), 1, 0.1, 0.1, 0.1, 0);
        boolean crash = self.stateTicks > 3 && self.stateTicks > hung + 1 && (self.onGround() || self.horizontalCollision && !caught || self.isInWater() || self.isInLava()) || self.stateTicks >= hung + DOWN_MAX_TICKS;
        if (!crash) return;
        world.sendParticles(ParticleTypes.EXPLOSION, self.getX(), self.getY() + 0.5, self.getZ(), 1, 0, 0, 0, 0);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, self.getX(), self.getY() + 0.5, self.getZ(), 14, 0.5, 0.3, 0.5, 0.04);
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 0.6, self.getZ(), 24, 0.3, 0.3, 0.3, 0.5);
        self.sound(mio_icif_sounds.COMBAT_BLAST_LARGE.get(), 4.0F, 0.96F + self.getRandom().nextFloat() * 0.08F);
        self.sound(mio_icif_sounds.ARMORY_LAUNCH.get(), 0.8F, 1.4F);
        secure();   // the gear to the Armory (the owner, the ground), the repair starts
        self.discard();
    }

    /** A squadmate brought it down gently: nobody needs to catch it again. */
    boolean sits() { return caught && self.state() == WingmanEntity.DOWNED && self.onGround() && fell > -Tow.SOFT; }

    /** The tick of its fall up to which it hung on a line. */
    private int hung;

    void save(CompoundTag tag) {
        if (caught) tag.putBoolean("Caught", true);
        if (replaced) tag.putBoolean("Replaced", true);
        tag.putBoolean("Protected", protectedReturn);
        tag.putBoolean("ShotDown", shotDown);   // 0.1.11.304 (C1)
    }

    void load(CompoundTag tag) {
        protectedReturn = tag.getBoolean("Protected");
        shotDown = tag.getBoolean("ShotDown");
        caught = tag.getBoolean("Caught");
        replaced = tag.getBoolean("Replaced");
    }
}
