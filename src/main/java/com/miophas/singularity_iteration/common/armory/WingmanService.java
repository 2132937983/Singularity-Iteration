// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.miophas.singularity_iteration.common.advancement.SiAdvancements;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumConfig;
import com.miophas.singularity_iteration.core.api.armory.ArmoryEvent;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server side of the Wingman system (0.1.8.0): deploy, mode change, recall, and the console
 * view. The Armory section of the Singularity Management Panel sends the actions through
 * {@link ArmoryConsolePacket} ({@link ArmoryRemoteService#WINGMAN_DEPLOY},
 * {@link ArmoryRemoteService#WINGMAN_MODE}, {@link ArmoryRemoteService#WINGMAN_RECALL}).
 *
 * <p>Owner registry: a map from owner to the loaded Wingmen of the owner. An entry is added when
 * the entity enters a level and removed when it leaves (unload, removal). Thus a lookup costs no
 * entity scan, and the map holds no unloaded entity. The map is cleared when the server stops.
 * 0.1.10.2: a Wingman that leaves with its chunk goes to the saved {@link WingmanRoster} instead,
 * and comes off it when it loads again ({@link WingmanCommands} reads both).
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanService {
    private WingmanService() {}

    /** Default maximum number of Wingmen per player (the live value is {@link WingmanConfig#maxPerPlayer()}, 0.1.11.39). */
    public static final int MAX_PER_PLAYER = 4;
    /** Same dimension and nearer than this: the Wingman takes off from the Armory, else it drops in above the owner. */
    static final double LAUNCH_RANGE = 128;

    /** Server thread only. */
    private static final Map<UUID, List<WingmanEntity>> BY_OWNER = ServerState.map();
    /** Tracks rapid consecutive deployments per owner: {lastGameTime, salvoCount}. */
    private static final EntityState<long[]> DEPLOY_SALVO = EntityState.kept();

    /**
     * One Wingman row of the console. {@code energy} is -1 without electric pieces. 0.1.11.39: {@code entityId} names the
     * Wingman for a recall (a row number could point at another Wingman after a change of the list).
     */
    /**
     * A Wingman of the owner for the console. 0.1.11.309 (audit U5): {@code where} is empty for a loaded one; an unloaded one
     * (entity id -1) carries its dimension id and last block, "namespace:path x y z".
     */
    public record View(int entityId, int set, int mode, int state, float health, float energy, int endurance, List<ItemStack> items, String where) {
        public View(int entityId, int set, int mode, int state, float health, float energy, int endurance, List<ItemStack> items) {
            this(entityId, set, mode, state, health, energy, endurance, items, "");
        }

        /** True for a Wingman in an unloaded chunk (it cannot be recalled one by one from here). */
        public boolean unloaded() { return !where.isEmpty(); }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId + 1); buf.writeVarInt(set); buf.writeByte(mode); buf.writeByte(state); buf.writeFloat(health); buf.writeFloat(energy);
            buf.writeVarInt(endurance + 3);   // 0.1.11.41: seconds, or ENDURANCE_FREE (-1) / ENDURANCE_ARMORY (-2); -3 unknown
            for (int i = 0; i < ArmoryPiece.COLUMNS.length; i++) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, i < items.size() ? items.get(i) : ItemStack.EMPTY);
            buf.writeUtf(where, 128);
        }

        static View read(RegistryFriendlyByteBuf buf) {
            int entityId = buf.readVarInt() - 1, set = buf.readVarInt(), mode = buf.readUnsignedByte(), state = buf.readUnsignedByte();
            float health = buf.readFloat(), energy = buf.readFloat();
            int endurance = buf.readVarInt() - 3;
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < ArmoryPiece.COLUMNS.length; i++) items.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            return new View(entityId, set, mode, state, health, energy, endurance, items, buf.readUtf(128));
        }
    }

    // ------------------------------------------------------------------ registry
    static void track(WingmanEntity w) {
        if (w.owner() == null) return;
        List<WingmanEntity> list = BY_OWNER.computeIfAbsent(w.owner(), k -> new ArrayList<>());
        if (!list.contains(w)) list.add(w);
        renumber(list);
        seen(w);
    }

    /** 0.1.11.450: every few seconds: where it is, for the case that nobody gets to say so when it is gone ({@link WingmanRoster}). */
    static void seen(WingmanEntity w) {
        WingmanRoster roster = w.owner() == null ? null : WingmanRoster.get(w.level().getServer());
        if (roster != null) roster.seen(w);
    }

    /** True while {@code wingman} of {@code owner} is loaded. */
    static boolean loaded(UUID owner, UUID wingman) {
        List<WingmanEntity> list = BY_OWNER.get(owner);
        if (list != null) for (WingmanEntity w : list) if (w.getUUID().equals(wingman)) return true;
        return false;
    }

    static void untrack(WingmanEntity w) {
        if (w.owner() == null) return;
        // 0.1.10.2: a Wingman that leaves with its chunk stays on the roster (the quantum recall can reach it)
        WingmanRoster roster = WingmanRoster.get(w.level().getServer());
        if (roster != null) {
            // 0.1.11.451: a chunk that goes to sleep gives no reason at all; it was struck off the roster, and no recall found it again
            if (w.getRemovalReason() == null || w.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                roster.put(new WingmanRoster.Entry(w.getUUID(), w.owner(), w.level().dimension(), w.position(), w.set()));
            } else {
                roster.remove(w.getUUID());
            }
        }
        List<WingmanEntity> list = BY_OWNER.get(w.owner());
        if (list == null) return;
        list.remove(w);
        if (list.isEmpty()) BY_OWNER.remove(w.owner());
        else renumber(list);
    }

    /** 0.1.10.5: true while a Wingman is loaded anywhere on the server. */
    static boolean anyTracked() {
        return !BY_OWNER.isEmpty();
    }

    /** 0.1.10.5: true when a loaded Wingman other than {@code self} flies sortie {@code token}. */
    static boolean flying(@org.jetbrains.annotations.Nullable UUID owner, UUID token, WingmanEntity self) {
        List<WingmanEntity> list = owner == null ? null : BY_OWNER.get(owner);
        if (list == null) return false;
        for (WingmanEntity w : list) if (w != self && !w.isRemoved() && token.equals(w.sortie())) return true;
        return false;
    }

    /**
     * 0.1.11.39 (G-13): the squad order follows the suit sets (then the entity id), so a Wingman that loads or unloads no
     * longer shuffles the places of the others (before: the entity id, which a new deployment always puts last).
     */
    private static void renumber(List<WingmanEntity> list) {
        list.sort(Comparator.comparingInt(WingmanEntity::set).thenComparingInt(WingmanEntity::getId));
        for (int i = 0; i < list.size(); i++) list.get(i).setSlot(i, list.size());
    }

    /** Zero-allocation check whether {@code player} has any loaded live Wingman. */
    public static boolean hasAny(ServerPlayer player) {
        List<WingmanEntity> list = BY_OWNER.get(player.getUUID());
        if (list == null || list.isEmpty()) return false;
        for (WingmanEntity w : list) if (w.isAlive() && !w.isRemoved()) return true;
        return false;
    }

    /** The loaded Wingmen of {@code player}, in a stable order (a copy). */
    public static List<WingmanEntity> of(ServerPlayer player) {
        List<WingmanEntity> list = BY_OWNER.get(player.getUUID());
        if (list == null) return List.of();
        List<WingmanEntity> out = new ArrayList<>();
        for (WingmanEntity w : list) if (w.isAlive() && !w.isRemoved()) out.add(w);
        return out;
    }

    public static List<View> views(ServerPlayer player) {
        List<View> out = new ArrayList<>();
        for (WingmanEntity w : of(player)) {
            List<ItemStack> items = new ArrayList<>();
            for (ItemStack s : w.items()) items.add(s.copy());
            w.log.show(items.get(ArmoryPiece.CHEST.column()));      // 0.1.11.450: its service with what it did on this flight
            out.add(new View(w.getId(), w.set(), w.mode().ordinal(), w.state(), w.getHealth() / Math.max(1, w.getMaxHealth()), w.upkeep.energyFraction(),
                w.upkeep.enduranceSeconds(), items));
        }
        // 0.1.11.309 (audit U5): the Wingmen in unloaded chunks too, with their dimension and last place
        WingmanRoster roster = WingmanRoster.get(player.server);
        if (roster != null) {
            for (WingmanRoster.Entry e : roster.of(player.getUUID())) {
                String where = e.dimension().location() + " " + Mth.floor(e.pos().x) + " " + Mth.floor(e.pos().y)
                    + " " + Mth.floor(e.pos().z);
                out.add(new View(-1, e.set(), 0, WingmanEntity.ACTIVE, 1, -1, -3, List.of(), where));
            }
        }
        return out;
    }

    /**
     * 0.1.11.39 (G-2): every Wingman of {@code player}: the loaded ones and the ones in unloaded chunks (roster). The limit
     * counts them all; before, a Wingman sent far away and unloaded freed its place, so the limit did not hold.
     */
    public static int count(ServerPlayer player) {
        WingmanRoster roster = WingmanRoster.get(player.server);
        int n = of(player).size() + WingmanDispatch.coming(player);
        // 0.1.11.450: one in a dimension that is gone (its mod was taken out) holds no place
        if (roster != null) for (WingmanRoster.Entry e : roster.of(player.getUUID())) if (player.server.getLevel(e.dimension()) != null) n++;
        return n;
    }

    /**
     * 0.1.11.39 (G-4): where a Wingman that cannot take off from its Armory drops in: the highest place up to 18 blocks
     * above the owner with room for its body and an open column down to the owner, else beside the owner; null when even
     * that place is blocked. Before, it always appeared 18 blocks up, inside the rock of a cave or the Nether, suffocated
     * and flew home at once.
     */
    @org.jetbrains.annotations.Nullable
    static Vec3 dropInPoint(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var size = ArmoryRegistry.WINGMAN.get().getDimensions();
        Vec3 feet = player.position();
        int top = 0;
        for (int dy = 1; dy <= 18; dy++) {   // the open column above the owner
            if (!level.noCollision(size.makeBoundingBox(feet.add(0, dy, 0)))) break;
            top = dy;
        }
        if (top >= 2) return feet.add(0, top, 0);
        for (double[] o : new double[][]{{1.2, 0}, {-1.2, 0}, {0, 1.2}, {0, -1.2}, {0, 0}}) {
            Vec3 at = feet.add(o[0], 0, o[1]);
            if (level.noCollision(size.makeBoundingBox(at))) return at;
        }
        return null;
    }

    /**
     * V-wedge staggered aerial drop point for squad {@code slot} (0..3). Tries wide V-formation first, then tight
     * indoor wedge, then falls back to {@link #dropInPoint(ServerPlayer)} so cramped spaces always stay safe.
     */
    @org.jetbrains.annotations.Nullable
    static Vec3 dropInPoint(ServerPlayer player, int slot) {
        Vec3 base = dropInPoint(player);
        if (base == null) return null;
        ServerLevel level = player.serverLevel();
        var size = ArmoryRegistry.WINGMAN.get().getDimensions();
        float yawRad = (float) Math.toRadians(player.getYRot());
        double baseHeight = base.y - player.getY();
        boolean outdoor = baseHeight >= 6.0;
        for (boolean tight : outdoor ? new boolean[]{false, true} : new boolean[]{true}) {
            double[] off = WingmanDeployRules.vFormationOffset(slot, yawRad, tight);
            Vec3 candidate = base.add(off[0], outdoor ? off[1] : 0.0, off[2]);
            if (level.noCollision(size.makeBoundingBox(candidate))) return candidate;
        }
        return base;
    }

    private static int nextSalvoIndex(ServerPlayer owner, long gameTime) {
        long[] state = DEPLOY_SALVO.getOrCreate(owner, () -> new long[]{Long.MIN_VALUE / 2, 0});
        if (gameTime - state[0] <= WingmanDeployRules.STAGGER_WINDOW_TICKS) {
            state[1] = Math.min(3, state[1] + 1);
        } else {
            state[1] = 0;
        }
        state[0] = gameTime;
        return (int) state[1];
    }

    // ------------------------------------------------------------------ actions
    /**
     * 0.1.11.450: the owner sends for suit {@code set}: near its Armory it takes off now, from farther away or another dimension it is
     * on its way for some seconds ({@link WingmanDispatch}).
     */
    public static Component call(ServerPlayer player, mio_icif_armory armory, int set) {
        if (near(player, armory, set)) return deploy(player, armory, set, WingmanMode.AUTO);
        Component refused = refused(player, armory, set);
        return refused != null ? refused : WingmanDispatch.call(player, armory, set);
    }

    /** Near enough to suit {@code set} that it is seen taking off. */
    static boolean near(ServerPlayer player, mio_icif_armory armory, int set) {
        return set < 0 || set >= mio_icif_armory.SETS || player.level() == armory.getLevel() && player.position().distanceTo(armory.wingmanTopFor(set)) < LAUNCH_RANGE;
    }

    /** Why suit {@code set} cannot fly for {@code player} now, or null when it can. */
    @org.jetbrains.annotations.Nullable
    static Component refused(ServerPlayer player, mio_icif_armory armory, int set) { return refused(player, armory, set, false); }

    /** {@code later}: it is to fly when the Armory is free again. */
    @org.jetbrains.annotations.Nullable
    static Component refused(ServerPlayer player, mio_icif_armory armory, int set, boolean later) {
        if (!armory.isOwner(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        if (!later && armory.isBusy()) return Component.translatable("message.mio_icif.armory.busy");
        // 0.1.11.307 (audit U12): each refusal says what is wrong ("Summon failed" said nothing)
        if (set < 0 || set >= mio_icif_armory.SETS) return Component.translatable("message.mio_icif.wingman.failed");
        if (!player.isAlive() || player.isSpectator()) return Component.translatable("message.mio_icif.wingman.not_alive");
        if (!(armory.getLevel() instanceof ServerLevel)) return Component.translatable("message.mio_icif.wingman.failed");
        // 0.1.11.307 (audit S6): a suit that flies already cannot leave twice
        if (armory.deployed(set) || WingmanDispatch.coming(armory, set)) return Component.translatable("message.mio_icif.wingman.already_out", armory.setName(set));
        int limit = WingmanConfig.maxPerPlayer();
        if (count(player) >= limit) return Component.translatable("message.mio_icif.wingman.limit", limit);
        if (!WingmanCommands.hasArmor(armory, set)) return Component.translatable("message.mio_icif.wingman.no_armor", armory.setName(set));
        // 0.1.11.304 (C1): a suit shot down is repaired for 2 minutes before it flies again (it can still be worn)
        int repair = armory.repairLeft(set);
        if (repair > 0) return Component.translatable("message.mio_icif.wingman.repairing", armory.setName(set), Quantity.duration((repair + 19) / 20));
        // 0.1.11.42 (decision 2 C): a piece below the return threshold would send the Wingman home at its first wear
        List<ItemStack> suit = new ArrayList<>();
        for (ArmoryPiece p : ArmoryPiece.VALUES) suit.add(armory.piece(set, p));
        ItemStack worn = WingmanUpkeep.wornPiece(suit);
        return worn.isEmpty() ? null : Component.translatable("message.mio_icif.wingman.needs_repair", worn.getHoverName());
    }

    /** 0.1.11.470: blocks over the place it leaves from in which a roof may be in its way; ticks such a roof is asked to be open. */
    static final int SKY = 40, SKY_TICKS = 120;

    /** Deploys suit {@code set} of {@code armory} as a Wingman in {@code mode}. */
    public static Component deploy(ServerPlayer player, mio_icif_armory armory, int set, WingmanMode mode) {
        Component refused = refused(player, armory, set);
        if (refused != null || !(armory.getLevel() instanceof ServerLevel home)) return refused;
        int pieces = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) if (!armory.piece(set, p).isEmpty()) pieces++;
        if (NeoForge.EVENT_BUS.post(new ArmoryEvent.WingmanDeploy(
                player, armory.getBlockPos(), set, mode.apiName)).isCanceled()) return Component.translatable("message.mio_icif.armory.cancelled");

        boolean sameDimension = player.level() == home;
        // 0.1.11.293: a suit with a pod or on a hangar rack takes off from there
        Vec3 station = armory.wingmanTopFor(set);
        BlockPos stationPos = armory.wingmanStation(set);
        double straight = sameDimension ? player.position().distanceTo(station) : -1;
        boolean launch = sameDimension && straight >= 0 && straight < LAUNCH_RANGE;
        int deploySlot = of(player).size();
        ArmoryHangarBlockEntity hall = launch ? armory.hallFor(set) : null;      // 0.1.11.445: from its bay in the full-size hall
        HangarPassage.Exit way = hall == null ? null : hall.exit();
        if (way == null) hall = null;      // walled in on every side: from the hatch of the pad, as before
        ArmorShowcaseBlockEntity pod = launch && hall == null ? armory.podFor(set) : null;
        Bay bay = pod == null ? null : pod.berth();      // 0.1.11.483: he stands in it and steps out
        Vec3 at = hall != null ? hall.standPoint(set) : bay != null ? bay.feet() : launch ? station.add(0, 0.5, 0) : dropInPoint(player, deploySlot);
        if (at == null) return Component.translatable("message.mio_icif.wingman.no_room");   // 0.1.11.39 (G-4): before the payment
        long cost = mio_icif_armory.cost(pieces, straight, sameDimension);
        var payment = armory.reserveEnergy(cost);
        if (payment == null) return Component.translatable("message.mio_icif.armory.no_energy", cost, armory.getEnergyStorage().getAmount());

        armory.enlist(set);      // 0.1.11.450: it has its number before it leaves
        WingmanEntity w = null;
        ItemStack[] items = new ItemStack[ArmoryPiece.VALUES.length];
        try {
            var handler = armory.getItemHandler();
            for (ArmoryPiece p : ArmoryPiece.VALUES) items[p.ordinal()] = handler.extractItem(mio_icif_armory.slotOf(set, p), 64, false);
            armory.markStorageChanged();
            ServerLevel level = player.serverLevel();
            w = WingmanEntity.create(level, player, GlobalPos.of(home.dimension(), armory.getBlockPos()), set, mode, items, at);
            if (!level.addFreshEntity(w)) {
                // a different mod cancelled the spawn: the items go back and (0.1.11.39) the energy too
                w.homeward.secure();
                payment.cancel();
                return Component.translatable("message.mio_icif.wingman.spawn_blocked");
            }
        } catch (RuntimeException e) {
            // 0.1.11.450: something threw between the rack and the world: the suit was gone with it
            Singularity_Iteration.LOGGER.error("Deploying suit {} of the Armory at {} failed; its pieces go back", set, armory.getBlockPos(), e);
            if (w == null) putBack(player, armory, set, items);
            else {
                w.homeward.secure();
                w.discard();
            }
            payment.cancel();
            return Component.translatable("message.mio_icif.wingman.failed");
        } finally {
            if (payment.isPending()) payment.commit();   // settled on every path (a throw keeps the old behaviour: spent)
        }
        armory.markDeployed(set, w.sortie());
        float fit = w.log.out(armory);      // 0.1.11.450: a sortie; and it is no better off than when it came home, but for the time since
        SiAdvancements.grant(player, "wingman", "summoned");   // 0.1.11.79
        // 0.1.11.41 (decision 1 C): the upkeep reserve, as much of it as the Armory has after the deployment
        WingmanSuitSynergy.syncSuitAttributes(w);   // 0.1.11.312 (P6): the suit's health and modules from the start
        w.setHealth(w.getMaxHealth() * fit);
        w.setAbsorptionAmount(w.modules().shield() * fit);
        long reserve = armory.getEnergyStorage().useEnergy(Math.round(WingmanConfig.reserveEu() * w.modules().reserve()), false);
        w.upkeep.setReserve(reserve);
        armory.markStorageChanged();
        WingmanCallouts.say(w, WingmanCallouts.Kind.DEPLOYED);   // 0.1.11.58 (P6)

        // Salvo stagger, catapult/orbital-drop impulse, harmonic audio pitch & S2C deploy FX spectacle
        int salvoIdx = nextSalvoIndex(player, player.serverLevel().getGameTime());
        float pitch = WingmanDeployRules.staggerPitch(salvoIdx);
        float dropHeight = launch ? 0F : (float) Math.max(0.0, at.y - player.getY());
        // 0.1.11.317 (T11): each launch sounds on its salvo delay, as the clients show it (a salvo rang as one chord)
        int soundDelay = WingmanDeployRules.staggerDelayTicks(salvoIdx);
        if (launch) House.opens(armory, at, new Vec3(at.x, at.y + SKY, at.z), SKY_TICKS + soundDelay);      // 0.1.11.470: the roof over it opens first
        if (launch) House.rouse(armory, player, at, SKY_TICKS + soundDelay, fights(player));      // 0.1.11.489
        if (launch) w.helm.inbound();      // 0.1.11.450: from as far as it can take off it also gets there: it was pulled to its owner on the way
        if (hall != null) w.passage.leave(hall, set, fights(player), way);
        else if (bay != null) {
            w.passage.leave(stationPos, bay, fights(player), soundDelay);
            WingmanSoundQueue.play(home, at.add(0, 1, 0), mio_icif_sounds.ARMORY_ARM_RELEASE.get(), SoundSource.BLOCKS, 1, .92F, soundDelay);
            WingmanSoundQueue.play(home, at.add(0, 1, 0), mio_icif_sounds.ARMORY_LAUNCH.get(), SoundSource.BLOCKS, 1, pitch, soundDelay + (int) BerthWay.unlock(fights(player)));
        }
        else if (launch) {
            double fanAngle = (salvoIdx - 1.5) * 0.45;
            w.setDeltaMovement(Math.sin(fanAngle) * 0.28, 1.30, Math.cos(fanAngle) * 0.28);
            Vec3 hatch = Vec3.atCenterOf(stationPos);
            if (soundDelay == 0) WingmanSoundQueue.play(home, hatch, mio_icif_sounds.ARMORY_HATCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F, 0);
            WingmanSoundQueue.play(home, hatch, mio_icif_sounds.ARMORY_LAUNCH.get(), SoundSource.BLOCKS, 1.0F, pitch, soundDelay);
        } else {
            if (dropHeight >= 5.0F) w.setDeltaMovement(0, -1.05, 0);
            WingmanSoundQueue.play(player.serverLevel(), at, mio_icif_sounds.ARMORY_FLYBY.get(), SoundSource.NEUTRAL, 1.4F, pitch, soundDelay);
            WingmanSoundQueue.play(player.serverLevel(), at, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.NEUTRAL, 1.1F, pitch * 0.85F, soundDelay);
        }
        boolean livingLining = SuitModules.hasLivingLining(w.getItemBySlot(EquipmentSlot.CHEST));
        WingmanDeployFxPacket fxPacket = new WingmanDeployFxPacket(
            w.getId(), at.x, at.y + 0.9, at.z, stationPos, launch, (byte) mode.ordinal(),
            livingLining, WingmanDeployRules.staggerDelayTicks(salvoIdx), dropHeight);
        if (hall == null) for (ServerPlayer viewer : player.serverLevel().players()) {      // a hall shows it itself
            if (viewer.connection != null && viewer.connection.hasChannel(WingmanDeployFxPacket.TYPE)
                && viewer.distanceToSqr(at) <= 96.0 * 96.0) {
                PacketDistributor.sendToPlayer(viewer, fxPacket);
            }
        }
        long upkeep = WingmanConfig.upkeepEuPerSecond();
        MutableComponent msg = Component.translatable("message.mio_icif.wingman.deployed_reserve", armory.setName(set), Component.translatable(mode.key()), cost,
            reserve, upkeep <= 0 ? "-" : Quantity.duration(reserve / upkeep));
        return wheelHint(player, msg);
    }

    /** The pieces a deployment took and could not use: to their row, else to the owner. */
    private static void putBack(ServerPlayer player, mio_icif_armory armory, int set, ItemStack[] items) {
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack stack = items[p.ordinal()];
            if (stack == null || stack.isEmpty()) continue;
            ItemStack rest = armory.store(set, p, stack);
            if (!rest.isEmpty() && !ArmoryDispatch.pack(rest, player)) player.drop(rest, false);
        }
    }

    /** 0.1.11.445: in a fight a few seconds ago, so its Wingmen are wanted now. */
    static boolean fights(ServerPlayer player) {
        return player.tickCount - player.getLastHurtByMobTimestamp() < 160 && player.getLastHurtByMob() != null
            || player.tickCount - player.getLastHurtMobTimestamp() < 160 && player.getLastHurtMob() != null;
    }

    /** 0.1.11.321: the first {@value #WHEEL_HINTS} deployments of a player add where the orders are. */
    static final int WHEEL_HINTS = 3;
    private static final String WHEEL_HINT_TAG = "mio_icif.wheel_hints";

    static MutableComponent wheelHint(ServerPlayer player, MutableComponent msg) {
        CompoundTag data = player.getPersistentData();
        int shown = data.getInt(WHEEL_HINT_TAG);
        if (shown >= WHEEL_HINTS) return msg;
        data.putInt(WHEEL_HINT_TAG, shown + 1);
        return msg.append(Component.literal(" ")).append(Component.translatable("message.mio_icif.wingman.wheel_hint",
            Component.keybind("key.mio_icif.command_wheel")).withStyle(ChatFormatting.GRAY));
    }

    /**
     * 0.1.11.55 (gaze and Iron Man phase P3, decisions A / B / A): the owner's worn suit leaves the body and flies on as a
     * Wingman (the reverse of the suit swap). The four armour pieces and the gear in the hands (unstackable items) come off,
     * except a piece with Curse of Binding, and assemble into a Wingman in front of the owner. It belongs to the Armory of the owner's paired remote and takes that Armory's first free suit
     * position: there it goes when it comes home. At least two armour pieces are needed and none may need repair; no
     * launch cost (nothing flies from the Armory), the upkeep reserve is charged as at a deployment.
     */
    public static Component eject(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return Component.translatable("message.mio_icif.wingman.not_alive");
        mio_icif_armory armory = ArmoryRemoteService.armory(player, ArmoryRemoteService.target(player));
        if (armory == null) return Component.translatable("message.mio_icif.wingman.eject.no_armory");
        if (!armory.isOwner(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        if (armory.isBusy()) return Component.translatable("message.mio_icif.armory.busy");   // 0.1.11.445: as for a deployment
        if (!(armory.getLevel() instanceof ServerLevel home)) return Component.translatable("message.mio_icif.wingman.failed");
        int limit = WingmanConfig.maxPerPlayer();
        if (count(player) >= limit) return Component.translatable("message.mio_icif.wingman.limit", limit);
        int set = armory.freeSet(ArmoryRemoteService.wornSet(player, armory));      // 0.1.11.466: back to where it was called from
        if (set < 0) return Component.translatable("message.mio_icif.wingman.eject.no_set");
        ItemStack[] items = new ItemStack[ArmoryPiece.VALUES.length];
        Arrays.fill(items, ItemStack.EMPTY);
        int armour = 0;
        List<ItemStack> suit = new ArrayList<>();
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack worn = player.getItemBySlot(p.slot);
            boolean bound = !player.isCreative() && EnchantmentHelper.has(worn,
                EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
            if (bound || !WingmanSuitSwap.givesToWingman(worn, p)) continue;
            items[p.ordinal()] = worn;
            suit.add(worn);
            if (p.isArmor()) armour++;
        }
        if (armour < 2) return Component.translatable("message.mio_icif.wingman.eject.too_few");
        ItemStack needsRepair = WingmanUpkeep.wornPiece(suit);
        if (!needsRepair.isEmpty()) return Component.translatable("message.mio_icif.wingman.needs_repair", needsRepair.getHoverName());
        // 0.1.11.307 (audit S5): the repair after a shoot-down goes with the gear, worn or not
        int repair = Math.min(mio_icif_armory.MAX_REPAIR_TICKS, WingmanRepair.left(suit, level0(player)));
        if (repair > 0) return Component.translatable("message.mio_icif.wingman.repairing.worn", Quantity.duration((repair + 19) / 20));
        if (NeoForge.EVENT_BUS.post(new ArmoryEvent.WingmanDeploy(
                player, armory.getBlockPos(), set, WingmanMode.AUTO.apiName)).isCanceled()) return Component.translatable("message.mio_icif.armory.cancelled");
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 at = player.position().add(look.scale(1.8)).add(0, 0.05, 0);
        ItemStack[] none = new ItemStack[ArmoryPiece.VALUES.length];
        Arrays.fill(none, ItemStack.EMPTY);
        WingmanEntity w = WingmanEntity.create(level, player, GlobalPos.of(home.dimension(), armory.getBlockPos()), set, WingmanMode.AUTO, none, at);
        if (!level.addFreshEntity(w)) {
            w.homeward.secure();
            return Component.translatable("message.mio_icif.wingman.spawn_blocked");
        }
        // the pieces come off now and fly to the new Wingman, which holds them until they arrive (see the suit swap)
        ArmoryOrigin origin = player.getData(ArmoryRegistry.ORIGIN);
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            if (items[p.ordinal()].isEmpty()) continue;
            ArmoryPieceEntity.equipSilently(player, p.slot, ItemStack.EMPTY);
            origin = origin.gone(p, items[p.ordinal()]);
        }
        player.setData(ArmoryRegistry.ORIGIN, origin);
        ArmoryPieceEntity.shut(player);
        player.inventoryMenu.broadcastChanges();
        w.swap.receiveSuit(player, items);
        armory.markDeployed(set, w.sortie());
        // 0.1.11.445: it counts as a sortie of its position, and the reserve is the one this suit takes (as at a deployment)
        if (items[ArmoryPiece.CHEST.ordinal()].isEmpty()) w.log.out(armory);      // 0.1.11.450: else it counts when the chest piece arrives
        SiAdvancements.grant(player, "wingman", "summoned");   // 0.1.11.79
        long reserve = armory.getEnergyStorage().useEnergy(Math.round(WingmanConfig.reserveEu() * WingmanModules.of(suit).reserve()), false);
        w.upkeep.setReserve(reserve);
        armory.markStorageChanged();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), mio_icif_sounds.ARMORY_UNLOCK.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return Component.translatable("message.mio_icif.wingman.eject.done", armory.setName(set));
    }

    /**
     * Recalls Wingman {@code index} of the console list, or all for a negative or too large index. 0.1.11.39 (G-2, G-10):
     * "all" also reaches the Wingmen in unloaded chunks (their chunk loads for a moment and the suit goes home), so a
     * player without the quantum recall can get them back too.
     */
    public static Component recall(ServerPlayer player, int index) {
        List<WingmanEntity> list = of(player);
        if (index >= 0 && index < list.size()) {
            list.get(index).homeward.startReturn(null);
            return Component.translatable("message.mio_icif.wingman.recalled", 1);
        }
        WingmanRoster roster = WingmanRoster.get(player.server);
        // 0.1.11.307 (audit S10): the server's choice not to load chunks for a recall holds here too
        int far = roster == null || !QuantumConfig.unloadedRecall() ? 0
            : WingmanCommands.recallUnloaded(player.server, player.getUUID(), roster.of(player.getUUID()));
        if (list.isEmpty() && far == 0) return Component.translatable("message.mio_icif.wingman.none");
        for (WingmanEntity w : list) w.homeward.startReturn(null);
        return Component.translatable("message.mio_icif.wingman.recalled", list.size() + far);
    }

    /** 0.1.11.445: recalls the Wingman that flies suit {@code set} of {@code armory}, also from an unloaded chunk. */
    static Component recallSuit(ServerPlayer player, mio_icif_armory armory, int set) {
        UUID sortie = armory.sortieOf(set);
        if (sortie == null) return Component.translatable("message.mio_icif.wingman.none");
        for (WingmanEntity w : of(player)) {
            if (!sortie.equals(w.sortie())) continue;
            w.homeward.startReturn(null);
            return Component.translatable("message.mio_icif.wingman.recalled", 1);
        }
        WingmanRoster roster = WingmanRoster.get(player.server);
        WingmanSorties ledger = WingmanSorties.get(player.server);
        UUID flier = ledger == null ? null : ledger.wingman(sortie);      // not by the number of the suit: a second Armory has the same numbers
        int far = roster == null || flier == null || !QuantumConfig.unloadedRecall() ? 0 : WingmanCommands.recallUnloaded(player.server, player.getUUID(),
            roster.of(player.getUUID()).stream().filter(e -> flier.equals(e.wingman())).toList());
        return far == 0 ? Component.translatable("message.mio_icif.wingman.none") : Component.translatable("message.mio_icif.wingman.recalled", far);
    }

    private static long level0(ServerPlayer player) { return player.serverLevel().getGameTime(); }

    /** 0.1.11.39 (G-12): recalls the Wingman with entity id {@code entityId} (a console row). */
    public static Component recallById(ServerPlayer player, int entityId) {
        for (WingmanEntity w : of(player)) {
            if (w.getId() != entityId) continue;
            w.homeward.startReturn(null);
            return Component.translatable("message.mio_icif.wingman.recalled", 1);
        }
        return Component.translatable("message.mio_icif.wingman.none");
    }

    // ------------------------------------------------------------------ lifecycle
    /**
     * The owner leaves: every loaded Wingman puts its suit back at once (no flight). 0.1.11.39 (G-10): the Wingmen in
     * unloaded chunks too (their chunk loads for a moment); before, their suits waited there until somebody came by.
     */
    @SubscribeEvent
    static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel dest = player.serverLevel();
        // 0.1.11.321: the ones that stay behind are named (they went home without a word before)
        MutableComponent stayed = null, noRoom = null;
        for (WingmanEntity w : of(player)) {
            if (w.level() == dest) continue;
            if (w.state() != WingmanEntity.ACTIVE || w.duty.order().anchored() || w.special.pilot() != null) { stayed = join(stayed, w.label()); continue; }
            Vec3 at = dropInPoint(player);
            if (at == null) { noRoom = join(noRoom, w.label()); continue; }
            untrack(w);
            var moved = w.changeDimension(new DimensionTransition(
                dest, at, Vec3.ZERO, player.getYRot(), 0F, DimensionTransition.DO_NOTHING));
            if (moved == null && !w.isRemoved()) track(w);
            else if (moved instanceof WingmanEntity there && !there.isAddedToLevel()) there.homeward.secure();      // 0.1.11.445: that world refused it, and its suit was gone with it
        }
        if (stayed != null) player.sendSystemMessage(Component.translatable("message.mio_icif.wingman.stayed_behind", stayed));
        if (noRoom != null) player.sendSystemMessage(Component.translatable("message.mio_icif.wingman.stayed_no_room", noRoom));
    }

    private static MutableComponent join(@org.jetbrains.annotations.Nullable MutableComponent list, Component label) {
        return list == null ? label.copy() : list.append(", ").append(label);
    }

    /** 0.1.11.319 (R1): every second, the owner's Wingmen left behind (not ticking, or too far) jump back to the owner. */
    @SubscribeEvent
    static void onOwnerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 7) return;
        ArmoryPieceEntity.fetchLeftBehind(player);
        pullUp(player);
    }

    /** 0.1.11.451: also in the tick in which the owner is moved far off: within the second their chunk was gone, and the squad with it. */
    static void pullUp(ServerPlayer player) {
        List<WingmanEntity> squad = BY_OWNER.get(player.getUUID());
        if (squad == null || squad.isEmpty()) return;
        for (WingmanEntity w : List.copyOf(squad)) if (!w.isRemoved()) w.helm.pullUp(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (WingmanEntity w : of(player)) {
            w.homeward.secure();
            w.discard();
        }
        WingmanRoster roster = WingmanRoster.get(player.server);
        if (roster != null && player.server.isRunning() && QuantumConfig.unloadedRecall())
            WingmanCommands.recallUnloaded(player.server, player.getUUID(), roster.of(player.getUUID()));
        WingmanDispatch.cancel(player.server, player.getUUID());      // last: what fell just now called for somebody in its place
    }

    /** 0.1.10.5: a copy of a Wingman does not enter a level (see {@link WingmanSorties}). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof WingmanEntity w)) return;
        if (!w.homeward.admit()) event.setCanceled(true);
    }

    /**
     * 0.1.10.5: no item works on a Wingman. Mob capture tools (soul vials, the mob imprisonment
     * tool, containment jars, capture balls used by hand) take a mob through this interaction; a
     * captured Wingman kept its suit in the item while the Armory got the suit back. The owner's
     * empty-hand recall ({@link WingmanEntity#mobInteract}) is not affected. Tools that skip these
     * events are stopped by the entity type tags ({@code c:capturing_not_supported} and others)
     * and, in the end, by the sortie check.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof WingmanEntity && !event.getItemStack().isEmpty()) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getTarget() instanceof WingmanEntity && !event.getItemStack().isEmpty()) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }
}
