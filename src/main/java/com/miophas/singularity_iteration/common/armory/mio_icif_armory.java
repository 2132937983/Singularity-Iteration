package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.house.Gear;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import com.miophas.singularity_iteration.common.bastion.plan.Net;
import com.miophas.singularity_iteration.common.bastion.plan.Packing;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.armory.mind.Logbook;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.advancement.SiAdvancements;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.QuantumModStationBlockEntity;
import com.miophas.singularity_iteration.common.suit.SuitModuleItem;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.FrameCoreItem;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.api.armory.ArmoryEvent;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.Connection;
import net.minecraft.world.level.ChunkPos;
import com.miophas.singularity_iteration.common.registry.mio_icif_data_components;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Armory: powered suit storage that flies its suits to its owner.
 *
 * <p>Six suits of six pieces (helmet, chestplate, leggings, boots, main hand, off hand).
 * The first player to open a <b>powered</b> Armory becomes its owner; afterwards only the
 * owner can open it or summon from it (operators can always open it).
 *
 * <p>A summon pays its EU up front, then launches one {@link ArmoryPieceEntity} per stored
 * piece. Each piece owns its item while in flight; on docking it is equipped and the piece
 * the player was wearing goes back into the same suit position (it flies home as a visual
 * echo). Nothing is ever destroyed: if anything goes wrong the item lands back in the
 * Armory, in the player's inventory or on the ground, in that order.
 */
@SuppressWarnings("null")
public class mio_icif_armory extends AbstractProcessingMachineBlockEntity {

    public static final int SETS = 6;
    public static final int PIECES = 6;
    public static final int BATTERY_SLOT = 0;
    public static final int FIRST_SUIT_SLOT = 1;
    public static final int SUIT_SLOT_END = FIRST_SUIT_SLOT + SETS * PIECES;
    /** Integrated modification bay slot: accepts modules, frame cores, densifiers and bay expanders. */
    public static final int MOD_SLOT = SUIT_SLOT_END;
    /** 0.1.11.291: three upgrade slots (transformer, energy storage, overclocker) after the modification slot. */
    public static final int UPGRADE_SLOT = MOD_SLOT + 1, UPGRADES = 3;
    public static final int SLOT_COUNT = UPGRADE_SLOT + UPGRADES;
    /** 0.1.11.291: buffer added by each energy storage upgrade (the machine-wide 10,000 would not matter here). */
    public static final long STORAGE_UPGRADE_EU = ArmoryRules.STORAGE_EU;
    /** EU cost of one integrated modification operation inside the Armory. */
    public static final long MOD_INSTALL_EU = 1_280L;

    public static final long CAPACITY = 1_000_000L;
    public static final long MAX_RECEIVE = 512L;
    /** Stored EU needed before an Armory accepts an owner (it must be powered). */
    public static final long BIND_ENERGY = 1_000L;
    public static final long COST_PER_PIECE = 400L;
    public static final long COST_PER_PIECE_PER_BLOCK = 8L;
    public static final long COST_PER_PIECE_CROSS_DIMENSION = 6_000L;
    public static final int LOG_SIZE = 16;
    public static final int NAME_LENGTH = 16;

    /** Botania mana tank (a Mana Pool holds 1,000,000). */
    public static final int MANA_CAPACITY = 500_000;

    /**
     * What pipes, hoppers and AE2 storage/import/export buses may do with the stored suits.
     * The battery slot is always reachable.
     */
    public enum Automation {
        /** Suits are sealed: nothing goes in or out. */
        LOCKED,
        /** Gear may be deposited into free, matching suit slots; nothing is taken out. */
        DEPOSIT,
        /** Full access: storage buses see and can take stored gear. */
        OPEN;
        public Automation next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private static final SlotLayout LAYOUT = SlotLayout.builder().battery().extra(SETS * PIECES + 1).upgrade(UPGRADES).build();

    @Nullable private UUID owner;
    private String ownerName = "";
    private final String[] setNames = new String[SETS];
    private final Deque<ArmoryLogEntry> log = new ArrayDeque<>();
    private long busyUntil;
    private Automation automation = Automation.LOCKED;
    private int mana;
    private final ArmoryMaintenance maintenance = new ArmoryMaintenance(this);
    /**
     * 0.1.11.39 (Wingman audit W0, G-1): the sortie token of each suit that flies as a Wingman, null for a suit at home.
     * A suit out on a sortie keeps its positions: "send home", the free-position fallback of {@link #store} and automation
     * leave them alone, so the Wingman finds its places free when it comes back. A token whose sortie has closed (or that the
     * ledger never saw) no longer reserves anything, so a lost Wingman cannot block a suit forever.
     */
    private final UUID[] sorties = new UUID[SETS];
    /** 0.1.11.304 (Wingman combat C1): game time each suit's repair after being shot down ends (0: none). */
    private final long[] repairUntil = new long[SETS];
    /** 0.1.11.304 (C1): ticks a suit shot down as a Wingman is repaired before it can fly again (2 minutes). */
    public static final int REPAIR_TICKS = 2400;
    /** 0.1.11.308 (audit C20): the longest repair the config allows (synced counts are clamped to it). */
    public static final int MAX_REPAIR_TICKS = 600 * 20;

    public mio_icif_armory(BlockPos pos, BlockState state) {
        this(ArmoryRegistry.ARMORY_ENTITY.get(), pos, state);
    }

    public mio_icif_armory(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(pos, state, type, CAPACITY, MAX_RECEIVE, 0L, 100, LAYOUT, 0L, CableTier.HV);
        for (int i = 0; i < SETS; i++) setNames[i] = defaultName(i);
    }

    public static String defaultName(int set) {
        return "Mark " + "I II III IV V VI".split(" ")[set];
    }

    public static int slotOf(int set, ArmoryPiece piece) {
        return FIRST_SUIT_SLOT + set * PIECES + piece.column();
    }

    // ------------------------------------------------------------------ 0.1.11.470 (BASTION): what is round it
    private boolean unloads;
    /** What each suit takes along from the gear walls: wishes, never the things (0.1.11.485: several). The first one is for the hand. */
    private final List<List<Loadout.Want>> carries = new ArrayList<>(Collections.nCopies(SETS, List.of()));

    /** Not kept: what leaves a wall in a moment to go with a suit that is under way, and what goes home when that suit is shut. */
    private final List<GearCall.Later> later = new ArrayList<>();

    void later(GearCall.Later l) { later.add(l); }

    /** 0.1.11.485: nothing more comes to {@code who} from the last call: there is another one, or the suit goes home. */
    void expectsNothing(UUID who) { later.removeIf(l -> l.who().equals(who)); }

    private void due(long now) {
        if (later.isEmpty()) return;
        for (GearCall.Later l : List.copyOf(later)) if (now >= l.at() || l.at() - now >= 1200) {
            if (later.remove(l)) GearCall.due(this, l, List.copyOf(later));
        }
    }

    public List<Loadout.Want> carries(int set) { return set < 0 || set >= SETS ? List.of() : carries.get(set); }

    void carry(int set, List<Loadout.Want> what) {
        carries.set(set, List.copyOf(what));
        maintenance.markDirty();
        setChanged();
    }

    /** 0.1.11.485: the thing {@code number} went home with suit {@code set} from place {@code slot} of the pack: that is where it comes to the next time, when nothing lies there. */
    void lay(int set, long number, int slot) {
        if (set < 0 || set >= SETS || carries.get(set).stream().noneMatch(w -> w.piece() == number)) return;
        carries.set(set, carries.get(set).stream().map(w -> w.piece() == number ? w.slot(slot) : w).toList());
        setChanged();
    }

    /** 0.1.11.485: {@code number} is what suit {@code set} takes along (-1: what any of them does). */
    boolean means(int set, long number) {
        for (int i = 0; i < SETS; i++) if (set < 0 || set == i) for (Loadout.Want w : carries.get(i)) if (w.piece() == number) return true;
        return false;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        unloads = false;
        House.here(this, owner, Net.Kind.STORE);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloads = true;
        House.sleeps(this);
    }

    @Override
    public void setRemoved() {
        if (!unloads) House.gone(this);
        super.setRemoved();
    }

    // ------------------------------------------------------------------ ownership
    @Nullable public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public boolean isOwner(Player player) { return owner != null && owner.equals(player.getUUID()); }

    public boolean mayAccess(Player player) {
        return owner == null || isOwner(player) || player.hasPermissions(2);
    }

    /** Binds an unowned, powered Armory to the player. Returns the message to show, or null on silent success. */
    @Nullable
    public Component tryBind(Player player) {
        if (owner != null) return isOwner(player) ? null : Component.translatable("message.mio_icif.armory.owned", ownerName);
        if (getEnergyStorage().getAmount() < BIND_ENERGY) return Component.translatable("message.mio_icif.armory.unpowered", Quantity.exact(BIND_ENERGY));
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        House.here(this, owner, Net.Kind.STORE);
        setChanged();
        sync();
        return Component.translatable("message.mio_icif.armory.bound", ownerName);
    }

    /**
     * Removes the owner. Only the owner or an operator (permission level 2) can do this.
     *
     * @return true when the owner was removed; false when the player may not unbind
     */
    public boolean unbind(Player player) {
        if (!isOwner(player) && !player.hasPermissions(2)) return false;
        owner = null;
        ownerName = "";
        House.gone(this);
        setChanged();
        sync();
        return true;
    }

    // ------------------------------------------------------------------ suits
    public String setName(int set) { return setNames[Math.floorMod(set, SETS)]; }

    public void rename(Player player, int set, String name) {
        if (!isOwner(player) && !player.hasPermissions(2) || set < 0 || set >= SETS) return;      // 0.1.11.445: an operator can open the screen: the name went back without a word
        String clean = name == null ? "" : name.strip();
        if (clean.length() > NAME_LENGTH) clean = clean.substring(0, NAME_LENGTH);
        setNames[set] = clean.isEmpty() ? defaultName(set) : clean;
        setChanged();
        sync();
    }

    public ItemStack piece(int set, ArmoryPiece piece) {
        return getItemHandler().getStackInSlot(slotOf(set, piece));
    }

    public int pieceCount(int set) {
        int n = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) if (!piece(set, p).isEmpty()) n++;
        return n;
    }

    /** 0.1.11.470: a suit that was on its way out of its bay stays there after all: the next call need not wait for it. */
    void halted() {
        later.clear();
        busyUntil = level == null ? 0 : Math.min(busyUntil, level.getGameTime() + 5);
    }

    public boolean isBusy() {
        return level != null && level.getGameTime() < busyUntil;
    }

    /** 0.1.11.445: ticks until the suit under way is worn and the next one can be called. */
    public int busyLeft() { return level == null ? 0 : (int) Math.max(0, Math.min(1200, busyUntil - level.getGameTime())); }

    /** 0.1.11.445: the suit that is repaired and charged before the others, or -1. */
    private int serviceFirst = -1;

    public int serviceFirst() { return serviceFirst; }

    /** The owner wants suit {@code set} ready first; the same suit again: the usual order. */
    void toggleServiceFirst(Player player, int set) {
        if (!isOwner(player) || set < 0 || set >= SETS) return;
        serviceFirst = serviceFirst == set ? -1 : set;
        setChanged();
    }

    /** The sortie suit {@code set} is out on, or null. */
    @Nullable UUID sortieOf(int set) { return deployed(set) ? sorties[set] : null; }

    /** Row {@code set} is kept free for the suit of {@code sortie}, also when that sortie closes right now. */
    boolean awaits(int set, @Nullable UUID sortie) { return set >= 0 && set < SETS && sortie != null && sortie.equals(sorties[set]); }

    /** 0.1.11.39: true while suit {@code set} flies as a Wingman (an open sortie, see {@link #sorties}). */
    public boolean deployed(int set) {
        if (set < 0 || set >= SETS || sorties[set] == null) return false;
        if (level == null || level.isClientSide || level.getServer() == null) return true;
        WingmanSorties ledger = WingmanSorties.get(level.getServer());
        if (ledger == null || ledger.status(sorties[set]) == WingmanSorties.Status.OPEN) return true;
        sorties[set] = null;   // the sortie closed elsewhere (or was lost): the suit positions are free again
        setChanged();
        return false;
    }

    /** 0.1.11.39: bit {@code set} is on while that suit flies as a Wingman. */
    public int deployedMask() {
        int mask = 0;
        for (int set = 0; set < SETS; set++) if (deployed(set)) mask |= 1 << set;
        return mask;
    }

    /** 0.1.11.39: suit {@code set} leaves as the Wingman of sortie {@code token}. */
    void markDeployed(int set, @Nullable UUID token) {
        if (set < 0 || set >= SETS || token == null) return;
        sorties[set] = token;
        setChanged();
        sync();      // 0.1.11.445: at once: the suit was still on its rack for up to a second while it flew
    }

    /** 0.1.11.39: the Wingman of sortie {@code token} is home (or its items went elsewhere): suit {@code set} is free again. */
    void releaseDeployed(int set, @Nullable UUID token) {
        if (set < 0 || set >= SETS || token == null || !token.equals(sorties[set])) return;
        sorties[set] = null;
        setChanged();
        sync();
    }

    /**
     * 0.1.11.304 (C1): suit {@code set} came home shot down; it cannot fly as a Wingman for {@link #REPAIR_TICKS}.
     * 0.1.11.307 (audit S5): the pieces carry the repair ({@link WingmanRepair}); this stamps the pieces now in the suit.
     */
    public void startRepair(int set) { startRepair(set, WingmanConfig.repairTicks()); }

    /** 0.1.11.450: for {@code ticks}: less for one that a squadmate caught before it hit the ground. */
    void startRepair(int set, int ticks) {
        if (set < 0 || set >= SETS || level == null) return;
        long until = level.getGameTime() + ticks;
        if (until <= level.getGameTime()) return;
        for (ArmoryPiece p : ArmoryPiece.VALUES) WingmanRepair.stamp(piece(set, p), until);
        repairUntil[set] = Math.max(repairUntil[set], until);
        setChanged();
        sync();
    }

    /**
     * 0.1.11.304 (C1): ticks left of the repair of suit {@code set} after being shot down (0: ready). 0.1.11.307 (audit
     * S5): the server reads the pieces' stamps, so a piece moved to another row takes its repair along; the client reads
     * the synced copy.
     */
    public int repairLeft(int set) {
        if (set < 0 || set >= SETS || level == null) return 0;
        if (!level.isClientSide) return Math.min(MAX_REPAIR_TICKS, WingmanRepair.left(suit(set), level.getGameTime()));
        long left = repairUntil[set] - level.getGameTime();
        return left > 0 ? (int) Math.min(MAX_REPAIR_TICKS, left) : 0;
    }

    /** The pieces of suit {@code set} (empty stacks included). */
    List<ItemStack> suit(int set) {
        List<ItemStack> out = new ArrayList<>(ArmoryPiece.VALUES.length);
        for (ArmoryPiece p : ArmoryPiece.VALUES) out.add(piece(set, p));
        return out;
    }

    /**
     * 0.1.11.307 (audit S5): the synced repair times follow the pieces' stamps; expired stamps are removed. A repair saved
     * by 0.1.11.304–306 (rows only) is stamped on that row's pieces once.
     */
    private boolean refreshRepairs(long now) {
        boolean changed = false;
        for (int set = 0; set < SETS; set++) {
            long most = 0;
            for (ArmoryPiece p : ArmoryPiece.VALUES) {
                ItemStack stack = piece(set, p);
                if (legacyRepair && repairUntil[set] > now) WingmanRepair.stamp(stack, repairUntil[set]);   // a 0.1.11.304–306 save
                if (WingmanRepair.clearExpired(stack, now)) changed = true;
                if (HomeTag.clear(stack)) changed = true;      // 0.1.11.469 (KINESIS): it is at home, also when somebody put it here by hand
                most = Math.max(most, WingmanRepair.until(stack));
            }
            if (most != repairUntil[set]) {
                repairUntil[set] = most;
                changed = true;
            }
        }
        legacyRepair = false;
        changed |= refreshCareer();
        // 0.1.11.320 (review 4): the squad view's shot-down cards were kept in memory only; after a restart they come back
        // from the suits under repair here
        if (owner != null && level != null)
            for (int set = 0; set < SETS; set++)
                if (repairUntil[set] > now) WingmanCommands.restoreDown(owner, set, GlobalPos.of(level.dimension(), worldPosition), repairUntil[set]);
        return changed;
    }

    /** 0.1.11.307: the repair times were read from a save that kept them per row only. */
    private boolean legacyRepair;

    /** 0.1.11.304 (C1): bit {@code set} on while that suit is repaired after being shot down. */
    public int repairMask() {
        int mask = 0;
        for (int set = 0; set < SETS; set++) if (repairLeft(set) > 0) mask |= 1 << set;
        return mask;
    }

    /** 0.1.11.39: the first suit with no piece that is not out on a sortie, or -1. */
    public int firstFreeSet() { return freeSet(-1); }

    private boolean free(int set) { return pieceCount(set) == 0 && !deployed(set); }

    /** 0.1.11.466: suit {@code own} when nothing lies there and no Wingman flies from it, else the first such suit, or -1. */
    int freeSet(int own) {
        if (own >= 0 && own < SETS && free(own)) return own;
        for (int s = 0; s < SETS; s++) if (free(s) && carries(s).isEmpty()) return s;      // 0.1.11.485: a row that is a set of tools is the last choice
        for (int s = 0; s < SETS; s++) if (free(s)) return s;
        return -1;
    }

    public List<ArmoryLogEntry> log() { return List.copyOf(log); }

    // ------------------------------------------------------------------ automation access
    public Automation automation() { return automation; }

    /** 0.1.11.314: sets the access mode by its number (ignored when out of range or not the owner's). */
    public void setAutomation(Player player, int mode) {
        if (!isOwner(player) && !player.hasPermissions(2)) return;
        if (mode < 0 || mode >= Automation.values().length || automation == Automation.values()[mode]) return;
        automation = Automation.values()[mode];
        setChanged();
        invalidateCapabilities();
    }

    public void cycleAutomation(Player player) {
        if (!isOwner(player) && !player.hasPermissions(2)) return;
        automation = automation.next();
        setChanged();
        invalidateCapabilities();
    }

    // ------------------------------------------------------------------ energy, mana, maintenance
    public long storedEnergy() { return getEnergyStorage().getAmount(); }

    void spendEnergy(long eu) {
        if (eu > 0) getEnergyStorage().useEnergy(eu, false);
    }

    public int mana() { return mana; }

    /** Botania ManaReceiver entry point (bursts add, a negative value takes mana away). */
    public void receiveMana(int amount) {
        int next = (int) Math.max(0, Math.min(MANA_CAPACITY, (long) mana + amount));
        if (next != mana) {
            mana = next;
            maintenance.markDirty();
            setChanged();
        }
    }

    void spendMana(int amount) {
        mana = Math.max(0, mana - Math.max(0, amount));
    }

    void markStorageChanged() {
        setChanged();
    }

    @Override
    public void setChanged() {
        if (maintenance != null) maintenance.markDirty();
        super.setChanged();
    }

    public ArmoryMaintenance maintenance() { return maintenance; }

    /** EU a summon of {@code pieces} pieces costs over the given straight distance. */
    public static long cost(int pieces, double straightDistance, boolean sameDimension) {
        if (pieces <= 0) return 0;
        if (!sameDimension) return pieces * COST_PER_PIECE_CROSS_DIMENSION;
        return pieces * (COST_PER_PIECE + Math.round(COST_PER_PIECE_PER_BLOCK * Math.max(0, straightDistance)));
    }

    // ------------------------------------------------------------------ 0.1.11.291: upgrades
    /** Transformer, energy storage and overclocker upgrades fit the Armory. */
    public static boolean isArmoryUpgrade(ItemStack stack) {
        if (!(stack.getItem() instanceof mio_icif_upgrade up)) return false;
        var type = up.getLocalUpgradeType();
        return type == mio_icif_upgrade.UpgradeType.TRANSFORMER
            || type == mio_icif_upgrade.UpgradeType.ENERGY_STORAGE
            || type == mio_icif_upgrade.UpgradeType.OVERCLOCKER;
    }

    /** Buffer: 1,000,000 EU and 1,000,000 more for each energy storage upgrade. */
    @Override
    protected long getProcessingCapacity() {
        // called from recalculateUpgradeStats: the stats are fresh here
        return ArmoryRules.capacity(upgradeStats.getEnergyStorageCount());
    }

    /** EU/t the Armory takes in: HV, one tier up for each transformer upgrade. */
    public long inputRating() {
        return getEffectiveMaxReceive();
    }

    /** EU the maintenance may spend in one tick (from the buffer): four times the input. */
    public long maintenanceBudget() {
        return ArmoryRules.budget(inputRating());
    }

    /** Durability points repaired per piece per tick: 1, doubled by each overclocker upgrade. */
    public int repairPerTick() {
        recalculateUpgradeStats();
        return ArmoryRules.repairPerTick(upgradeStats.getOverclockerCount());
    }

    public Vec3 launchTop() {
        return Vec3.atCenterOf(worldPosition).add(0, 0.7, 0);
    }

    /** Outcome of a summon request. */
    public record SummonResult(boolean ok, Component message, long cost) {
        static SummonResult fail(String key, Object... args) { return new SummonResult(false, Component.translatable(key, args), 0); }
    }

    /** Fly suit {@code set} to the player. Server side only. */
    public SummonResult summon(ServerPlayer player, int set) { return summon(player, set, null); }

    /** 0.1.11.57 (P5): {@link #summon} of one piece of suit {@code set} ({@code only}; null: the whole suit). */
    public SummonResult summon(ServerPlayer player, int set, @Nullable ArmoryPiece only) {
        if (!(level instanceof ServerLevel world)) return SummonResult.fail("message.mio_icif.armory.failed");
        if (set < 0 || set >= SETS) return SummonResult.fail("message.mio_icif.armory.failed");
        if (!isOwner(player)) return SummonResult.fail("message.mio_icif.armory.not_owner");
        if (isBusy()) return SummonResult.fail("message.mio_icif.armory.busy");
        if (!player.isAlive() || player.isSpectator()) return SummonResult.fail("message.mio_icif.armory.failed");

        List<ArmoryPiece> flying = new ArrayList<>();
        for (ArmoryPiece p : ArmoryFlight.SEQUENCE) {
            if (only != null && p != only) continue;
            ItemStack stored = piece(set, p);
            if (stored.isEmpty()) continue;
            ItemStack worn = player.getItemBySlot(p.slot);
            if (!worn.isEmpty() && !player.isCreative()
                    && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            flying.add(p);
        }
        if (flying.isEmpty()) return only == null && !carries(set).isEmpty() ? tools(player, set) : SummonResult.fail("message.mio_icif.armory.empty", setName(set));
        if (cancelled(player, player, set, flying)) return SummonResult.fail("message.mio_icif.armory.cancelled");

        boolean sameDimension = player.level() == world;
        double straight = sameDimension ? player.position().distanceTo(Vec3.atCenterOf(worldPosition)) : -1;
        long cost = cost(flying.size(), straight, sameDimension);
        var payment = reserveEnergy(cost);
        if (payment == null) return SummonResult.fail("message.mio_icif.armory.no_energy", cost, getEnergyStorage().getAmount());

        ServerLevel playerLevel = (ServerLevel) player.level();
        ArmoryDispatch.Sent sent = ArmoryDispatch.send(player, player, flying, origin(set));
        if (sent.pieces() == 0) {      // 0.1.11.445: the world took none of them: they are back in their slots, nothing is paid and nothing leaves the body
            payment.cancel();
            return SummonResult.fail("message.mio_icif.armory.failed");
        }
        if (sent.pieces() < flying.size()) cost = cost(sent.pieces(), straight, sameDimension);
        ArmoryDispatch.settle(payment, this, cost);
        busyUntil = world.getGameTime() + sent.latest() + 20;
        if (!sent.near()) {
            opens(world);
            Vec3 top = launchTopFor(set);
            House.opens(this, top, sameDimension ? player.getEyePosition() : top.add(0, WingmanService.SKY, 0), (int) sent.latest() + 20);      // 0.1.11.470
        }
        House.rouse(this, player, launchTopFor(set), (int) sent.latest(), WingmanService.fights(player));      // 0.1.11.489
        playerLevel.playSound(null, player.blockPosition(), mio_icif_sounds.POWER_WARM.get(), SoundSource.PLAYERS, 0.7F, 1.1F);

        // 0.1.8.0: this suit came from the Armory, so "return" sends it here (not to a projector); 0.1.11.466: each piece notes its place as it is put on
        player.setData(ArmoryRegistry.ORIGIN, player.getData(ArmoryRegistry.ORIGIN).called(GlobalPos.of(world.dimension(), worldPosition)));
        log.addFirst(new ArmoryLogEntry(System.currentTimeMillis(), world.getGameTime(), ownerOrName(player),
            setName(set), cost, sameDimension ? straight : -1, sent.flight(), sent.pieces(),
            player.level().dimension().location().toString()));
        while (log.size() > LOG_SIZE) log.removeLast();
        setChanged();
        sync();
        Component said = Component.translatable("message.mio_icif.armory.summoned", setName(set), cost);
        if (only == null) {      // 0.1.11.470: what hangs in a wall for this suit comes with it
            GearCall.Along with = GearCall.along(player, this, set, sent.latest(), !flying.contains(ArmoryPiece.MAINHAND), flying.stream().anyMatch(ArmoryPiece::isArmor));
            busyUntil = Math.max(busyUntil, world.getGameTime() + with.latest() + 20);
            if (with.said() != null) said = Mark.line(said, with.said());
        }
        return new SummonResult(true, said, cost);
    }

    /** 0.1.11.485: a row without a suit is a set of tools; and of a suit that is worn already, what it takes along and is not there comes after it. */
    private SummonResult tools(ServerPlayer player, int set) {
        if (cancelled(player, player, set, List.of(ArmoryPiece.MAINHAND))) return SummonResult.fail("message.mio_icif.armory.cancelled");
        GearCall.Along with = GearCall.along(player, this, set, 0, true, false);
        Component said = with.said();
        if (said == null) return SummonResult.fail("message.mio_icif.gear_wall.all_here", setName(set));
        if (with.with().isEmpty()) return new SummonResult(false, said, 0);
        busyUntil = level.getGameTime() + with.latest() + 20;
        note(new ArmoryLogEntry(System.currentTimeMillis(), level.getGameTime(), ownerOrName(player), setName(set), with.cost(),
            player.level() == level ? player.position().distanceTo(Vec3.atCenterOf(worldPosition)) : -1, 0, with.with().size(), player.level().dimension().location().toString()));
        setChanged();
        sync();
        return new SummonResult(true, Mark.line(Component.literal(setName(set)), said), with.cost());
    }

    /**
     * Fly suit {@code set} to a companion of the player (0.1.8.0, remote equip, for example a
     * Touhou Little Maid maid). Same cost and sequence as {@link #summon}; the old pieces of the
     * companion fly home to this Armory as each new piece arrives. Server side only.
     */
    public SummonResult summonTo(ServerPlayer player, LivingEntity wearer, int set) {
        if (!(level instanceof ServerLevel world)) return SummonResult.fail("message.mio_icif.armory.failed");
        if (set < 0 || set >= SETS) return SummonResult.fail("message.mio_icif.armory.failed");
        if (!isOwner(player)) return SummonResult.fail("message.mio_icif.armory.not_owner");
        if (isBusy()) return SummonResult.fail("message.mio_icif.armory.busy");
        if (!wearer.isAlive() || !(wearer.level() instanceof ServerLevel wearerLevel)) return SummonResult.fail("message.mio_icif.armory.failed");

        List<ArmoryPiece> flying = new ArrayList<>();
        for (ArmoryPiece p : ArmoryFlight.SEQUENCE) {
            if (piece(set, p).isEmpty()) continue;
            if (EnchantmentHelper.has(wearer.getItemBySlot(p.slot), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            flying.add(p);
        }
        if (flying.isEmpty()) return SummonResult.fail("message.mio_icif.armory.empty", setName(set));
        if (cancelled(player, wearer, set, flying)) return SummonResult.fail("message.mio_icif.armory.cancelled");

        boolean sameDimension = wearerLevel == world;
        double straight = sameDimension ? wearer.position().distanceTo(Vec3.atCenterOf(worldPosition)) : -1;
        long cost = cost(flying.size(), straight, sameDimension);
        var payment = reserveEnergy(cost);
        if (payment == null) return SummonResult.fail("message.mio_icif.armory.no_energy", cost, getEnergyStorage().getAmount());

        ArmoryDispatch.Sent sent = ArmoryDispatch.send(player, wearer, flying, origin(set));
        if (sent.pieces() == 0) {
            payment.cancel();
            return SummonResult.fail("message.mio_icif.armory.failed");
        }
        if (sent.pieces() < flying.size()) cost = cost(sent.pieces(), straight, sameDimension);
        ArmoryDispatch.settle(payment, this, cost);
        busyUntil = world.getGameTime() + sent.latest() + 20;
        if (!sent.near()) opens(world);
        log.addFirst(new ArmoryLogEntry(System.currentTimeMillis(), world.getGameTime(), ownerOrName(player),
            setName(set), cost, sameDimension ? straight : -1, sent.flight(), sent.pieces(),
            wearer.level().dimension().location().toString()));
        while (log.size() > LOG_SIZE) log.removeLast();
        setChanged();
        sync();
        return new SummonResult(true, Component.translatable("message.mio_icif.companion.summoned", setName(set),
            wearer.getDisplayName(), cost), cost);
    }

    /** The warning buzzer and the launch hatch (each launch roars on its own). */
    private void opens(ServerLevel world) {
        world.playSound(null, worldPosition, mio_icif_sounds.ARMORY_ALARM.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        world.playSound(null, worldPosition, mio_icif_sounds.ARMORY_HATCH.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private ArmoryDispatch.Origin origin(int set) {
        return new ArmoryDispatch.Origin(p -> getItemHandler().extractItem(slotOf(set, p), 64, false), (p, stack) -> store(set, p, stack),
            GlobalPos.of(level.dimension(), worldPosition), set, launchTopFor(set), hallFor(set), podFor(set));
    }

    /** 0.1.11.445: a suit from a display pod is on its way, paid by this Armory: until it is worn no other call runs into it, and the log has it. */
    void noteShowcase(ServerPlayer player, String label, long cost, double distance, ArmoryDispatch.Sent sent) {
        if (level == null) return;
        busyUntil = level.getGameTime() + sent.latest() + 20;
        note(new ArmoryLogEntry(System.currentTimeMillis(), level.getGameTime(), ownerOrName(player), label, cost, distance, sent.flight(), sent.pieces(),
            player.level().dimension().location().toString()));
        setChanged();
        sync();
    }

    private void note(ArmoryLogEntry entry) {
        log.addFirst(entry);
        while (log.size() > LOG_SIZE) log.removeLast();
    }

    /** 0.1.8.0 public API: posts {@code ArmoryEvent.Summon}; true when an addon cancelled it. {@code set}: -1 for a display pod. */
    boolean cancelled(Player player, LivingEntity wearer, int set, List<ArmoryPiece> pieces) {
        List<EquipmentSlot> slots = new ArrayList<>();
        for (ArmoryPiece p : pieces) slots.add(p.slot);
        return NeoForge.EVENT_BUS.post(new ArmoryEvent.Summon(
            player, wearer, worldPosition, set, slots)).isCanceled();
    }

    private static String ownerOrName(Player player) {
        return player.getGameProfile().getName();
    }

    /**
     * Returns an item to suit {@code set}: preferred position first, then any free
     * position of that suit, then any free suit slot. Returns what did not fit.
     */
    public ItemStack store(int set, ArmoryPiece preferred, ItemStack stack) {
        if (stack.isEmpty() || !ArmoryRules.isSummonable(stack)) return stack;
        var handler = getItemHandler();
        int slot = slotOf(set, preferred);
        if (!deployed(set) && handler.getStackInSlot(slot).isEmpty() && ArmoryRules.fits(stack, preferred)) {
            ItemStack rest = handler.insertItem(slot, stack, false);
            if (rest.isEmpty()) { setChanged(); return ItemStack.EMPTY; }
            stack = rest;
        }
        // 0.1.11.39 (G-1): the positions of a suit that flies as a Wingman come last (its Wingman needs them back)
        for (int pass = 0; pass < 2; pass++) {
            for (int s = 0; s < SETS; s++) {
                if (deployed(s) != (pass == 1)) continue;
                for (ArmoryPiece p : ArmoryPiece.VALUES) {
                    int i = slotOf(s, p);
                    if (handler.getStackInSlot(i).isEmpty() && ArmoryRules.fits(stack, p)) {
                        stack = handler.insertItem(i, stack, false);
                        if (stack.isEmpty()) { setChanged(); return ItemStack.EMPTY; }
                    }
                }
            }
        }
        return stack;
    }

    /** 0.1.11.466: where a stack went ({@code set}: the suit, or -1 when it did not fit anywhere) and what is left of it. */
    record Kept(int set, ItemStack rest) { }

    /**
     * 0.1.11.466: puts {@code stack} back into its own place {@code home} (null: it has none here); when something else lies there, or it
     * has none, into the place of suit {@code exchange} that was left for it, else where there is room ({@link #store}).
     * 0.1.11.469 (KINESIS): its place is where it came from, not where it was worn: a tool changes hands on the way.
     */
    Kept keep(@Nullable HomeLedger.Home home, int exchange, ArmoryPiece piece, ItemStack stack) {
        if (home != null && home.set() >= 0 && home.set() < SETS && !deployed(home.set())) {
            ArmoryPiece own = home.at();
            int slot = slotOf(home.set(), own);
            if (getItemHandler().getStackInSlot(slot).isEmpty() && ArmoryRules.fits(stack, own)) {
                ItemStack rest = getItemHandler().insertItem(slot, stack, false);
                if (rest.isEmpty()) {
                    setChanged();
                    return new Kept(home.set(), rest);
                }
                stack = rest;
            }
        }
        ItemStack rest = store(exchange, piece, stack);
        return new Kept(rest.isEmpty() ? exchange : -1, rest);
    }

    private void sync() {
        if (level == null || level.isClientSide) return;
        iconSignature = signature();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        ArmoryHangarBlockEntity h = activeHangar();
        if (h != null) h.soon();
    }

    // ------------------------------------------------------------------ 0.1.10.32 (A-1): what the gantry shows
    /** Client: the icon piece of each suit (synced) and the maintenance state. */
    private final NonNullList<ItemStack> icons = NonNullList.withSize(SETS, ItemStack.EMPTY);
    private int shownMaintenance;
    /** Server: the last synced signature of the icons and the maintenance state. */
    private long iconSignature = Long.MIN_VALUE;
    /** Server: 0.1.11.290 removes the upper half of a two-block Armory from before (first tick after loading). */
    private boolean checkedUpper;
    /** 0.1.11.290 (synced): the whole outfit of every suit (the table hologram), the suits out as Wingmen, the last unit install. */
    private final ItemStack[][] outfits = new ItemStack[SETS][ArmoryPiece.COLUMNS.length];
    private int shownDeployed;
    private int installSet = -1;
    /** 0.1.11.292: the display pod each suit launches from (same dimension; null: the Armory itself). */
    private final BlockPos[] pods = new BlockPos[SETS];

    @Nullable
    public BlockPos podOf(int set) { return set >= 0 && set < SETS ? pods[set] : null; }

    /** 0.1.11.292: {@code pod} becomes the launch pod of suit {@code set} (it stops being one of any other suit). */
    public void registerPod(int set, BlockPos pod) {
        releasePod(pod);
        pods[set] = pod.immutable();
        setChanged();
    }

    /** 0.1.11.292: {@code pod} is no longer a launch pod. */
    public void releasePod(BlockPos pod) {
        for (int i = 0; i < SETS; i++) if (pod.equals(pods[i])) { pods[i] = null; setChanged(); }
    }

    /** 0.1.11.292: the launch pod of suit {@code set} when it is loaded and still linked (a stale entry is dropped). */
    @Nullable
    public ArmorShowcaseBlockEntity podFor(int set) {
        BlockPos pod = podOf(set);
        if (pod == null || level == null || !level.isLoaded(pod)) return null;
        if (level.getBlockEntity(pod) instanceof ArmorShowcaseBlockEntity showcase && showcase.isLaunchPodOf(worldPosition, set)) return showcase;
        if (!level.isClientSide) {
            pods[set] = null;      // gone or linked elsewhere
            setChanged();
        }
        return null;
    }

    /**
     * Where the pieces of suit {@code set} launch from: the iris of its pod (0.1.11.292), else its rack in the hangar
     * (0.1.11.293), else the Armory.
     */
    public Vec3 launchTopFor(int set) {
        ArmorShowcaseBlockEntity pod = podFor(set);
        if (pod != null) return pod.launchTop();
        ArmoryHangarBlockEntity hangar = activeHangar();
        if (hangar != null && hangar.holds(set)) return hangar.rackPoint(set);
        return launchTop();
    }

    // ------------------------------------------------------------------ 0.1.11.293: hangar
    /** The hangar pad this Armory is linked to (same dimension; null: none). */
    @Nullable private BlockPos hangar;

    @Nullable public BlockPos hangarPos() { return hangar; }

    /** {@code pad} becomes the hangar of this Armory (an earlier hangar unlinks itself). */
    public void registerHangar(BlockPos pad) {
        hangar = pad.immutable();
        setChanged();
    }

    /** {@code pad} is no longer the hangar. */
    public void releaseHangar(BlockPos pad) {
        if (pad.equals(hangar)) {
            hangar = null;
            setChanged();
        }
    }

    /** The hangar when it is loaded, built and linked to this Armory. */
    @Nullable
    public ArmoryHangarBlockEntity activeHangar() {
        if (hangar == null || level == null || !level.isLoaded(hangar)) return null;
        return level.getBlockEntity(hangar) instanceof ArmoryHangarBlockEntity h && h.formed() && h.linkedTo(worldPosition) ? h : null;
    }

    /** 0.1.11.445: the full-size hall in which suit {@code set} has its bay, or null (none, its bay is not built, or a pod has the suit). */
    @Nullable
    public ArmoryHangarBlockEntity hallFor(int set) {
        ArmoryHangarBlockEntity h = set < 0 || set >= SETS ? null : activeHangar();
        return h != null && h.hall() && h.holds(set) && podFor(set) == null ? h : null;
    }

    /** True when suit {@code set} hangs on its rack in the hangar (no display pod has it). */
    public boolean onRack(int set) {
        ArmoryHangarBlockEntity h = activeHangar();
        return h != null && h.holds(set) && podFor(set) == null;
    }

    /** Repair and charge speed factor of suit {@code set}: {@link HangarRules#BOOST} on a rack, else 1. */
    public int serviceBoost(int set) {
        ArmorShowcaseBlockEntity pod = onRack(set) ? null : podFor(set);
        return pod == null && onRack(set) || pod != null && pod.bay() != null ? HangarRules.BOOST : 1;      // 0.1.11.470: a bay of a base serves it as a rack does
    }

    /** Where a Wingman of suit {@code set} takes off and lands: its pod, else the hangar pad, else the Armory. */
    public Vec3 wingmanTopFor(int set) {
        ArmorShowcaseBlockEntity pod = podFor(set);
        if (pod != null) return pod.launchTop();
        ArmoryHangarBlockEntity h = activeHangar();
        return h != null ? h.padTop() : launchTop();
    }

    /** The block whose hatch opens for a Wingman of suit {@code set}. */
    public BlockPos wingmanStation(int set) {
        ArmorShowcaseBlockEntity pod = podFor(set);
        if (pod != null) return pod.getBlockPos();
        ArmoryHangarBlockEntity h = activeHangar();
        return h != null ? h.getBlockPos() : worldPosition;
    }
    private long installTime = Long.MIN_VALUE;

    /** Client: piece {@code column} ({@link ArmoryPiece#COLUMNS}) of suit {@code set} as the table shows it. */
    public ItemStack shownPiece(int set, int column) {
        ItemStack s = outfits[set][column];
        return s == null ? ItemStack.EMPTY : s;
    }

    /** Client: bit {@code set} on while that suit is out as a Wingman. */
    public int shownDeployed() { return shownDeployed; }

    /** Client: the suit that got the last unit, or -1. */
    public int installSet() { return installSet; }

    /** Client: game time of the last unit install. */
    public long installTime() { return installTime; }

    /** Icon piece of suit {@code set}: the chestplate, else the helmet, else the first stored piece. */
    ItemStack iconOf(int set) {
        ItemStack chest = piece(set, ArmoryPiece.CHEST);
        if (!chest.isEmpty()) return chest;
        ItemStack head = piece(set, ArmoryPiece.HEAD);
        if (!head.isEmpty()) return head;
        for (ArmoryPiece p : ArmoryPiece.COLUMNS) if (!piece(set, p).isEmpty()) return piece(set, p);
        return ItemStack.EMPTY;
    }

    /** Client side: the icons of the stored suits (empty stacks for empty suits). */
    public List<ItemStack> icons() { return icons; }

    /** Client side: the maintenance state ({@link ArmoryMaintenance#IDLE}, WORKING, NEED_POWER, NEED_MANA). */
    public int shownMaintenance() { return shownMaintenance; }

    /** 0.1.11.445 (synced): the condition of every piece ({@link HangarMotion#condition}), suit by suit in the order of the columns. */
    private byte[] condition = unknown();

    /** Whole, and nothing to charge: what a client shows until it knows better. */
    private static byte[] unknown() {
        byte[] b = new byte[SETS * ArmoryPiece.COLUMNS.length];
        Arrays.fill(b, (byte) 15);
        return b;
    }

    /** Client: the condition of piece {@code column} of suit {@code set}. */
    public byte shownCondition(int set, int column) { return condition[set * ArmoryPiece.COLUMNS.length + column]; }

    private byte[] measure() {
        byte[] now = new byte[condition.length];
        int i = 0;
        for (int set = 0; set < SETS; set++) for (ArmoryPiece p : ArmoryPiece.COLUMNS) {
            ItemStack s = piece(set, p);
            now[i++] = s.isEmpty() ? 15 : HangarMotion.condition(s.isDamageableItem() ? (float) s.getDamageValue() / s.getMaxDamage() : 0F,
                ArmoryItemEnergy.fraction(s), ArmoryItemEnergy.room(s) <= 0);
        }
        return now;
    }

    /** Server: tells the clients the condition alone: 36 bytes instead of 36 item stacks. */
    private void sendCondition(ServerLevel server) {
        var packet = ClientboundBlockEntityDataPacket.create(this, (be, registries) -> {
            CompoundTag tag = new CompoundTag();
            tag.putByteArray("ArmoryCondition", condition);
            return tag;
        });
        for (ServerPlayer p : server.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false)) p.connection.send(packet);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        if (tag.size() == 1 && tag.contains("ArmoryCondition")) readCondition(tag);
        else super.onDataPacket(net, packet, registries);
    }

    private void readCondition(CompoundTag tag) {
        byte[] read = tag.getByteArray("ArmoryCondition");
        condition = read.length == condition.length ? read : unknown();
    }

    /**
     * What of a piece can be seen, without what its service changes all the time: every component of our own gear, the vanilla
     * ones (trim, dye, enchantments) of any other, but neither damage nor charge.
     */
    private static int look(ItemStack s) {
        if (s.isEmpty()) return 0;
        boolean own = "mio_icif".equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace());
        int h = BuiltInRegistries.ITEM.getId(s.getItem()) + 1;
        for (var e : s.getComponentsPatch().entrySet()) {
            if (e.getKey() == DataComponents.DAMAGE || e.getKey() == mio_icif_data_components.BATTERY_ENERGY.get()) continue;
            var key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(e.getKey());
            if (own || key != null && "minecraft".equals(key.getNamespace()) && e.getKey() != DataComponents.CUSTOM_DATA) h += e.getKey().hashCode() * 31 ^ e.getValue().hashCode();
        }
        return h;
    }

    private long signature() {
        long h = ((maintenance.state() * 131L + deployedMask()) * 67L + repairMask()) * 71L + reinforceMask;   // 0.1.11.304: a repair ends: sync
        for (int set = 0; set < SETS; set++) {
            for (ArmoryPiece p : ArmoryPiece.COLUMNS) h = h * 31 + look(piece(set, p));
        }
        return h * 31 + Arrays.deepHashCode(career);
    }

    private void writeIcons(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int set = 0; set < SETS; set++) {
            ItemStack icon = iconOf(set);
            CompoundTag entry = new CompoundTag();
            if (!icon.isEmpty()) entry.put("Item", icon.copyWithCount(1).save(registries));
            list.add(entry);
        }
        tag.put("ArmoryIcons", list);
        tag.putInt("ArmoryMaint", maintenance.state());
        ListTag outfit = new ListTag();
        for (int set = 0; set < SETS; set++) {
            for (ArmoryPiece p : ArmoryPiece.COLUMNS) {
                ItemStack s = piece(set, p);
                CompoundTag entry = new CompoundTag();
                if (!s.isEmpty()) entry.put("Item", s.copyWithCount(1).save(registries));
                outfit.add(entry);
            }
        }
        tag.put("ArmoryOutfit", outfit);
        tag.putInt("ArmoryOut", deployedMask());
        tag.putInt("ArmoryInstallSet", installSet);
        condition = measure();
        tag.putByteArray("ArmoryCondition", condition);
        writeLinks(tag);
        tag.putLong("ArmoryInstallTime", installTime);
        tag.putLongArray("ArmoryRepair", repairUntil.clone());   // 0.1.11.304 (C1)
        tag.putBoolean("ArmoryRepairOnItems", true);   // 0.1.11.307 (audit S5)
        tag.putInt("ArmoryReinforce", reinforceMask);   // 0.1.11.311 (audit P5)
        tag.putIntArray("ArmoryCareer", careerArray());   // 0.1.11.312 (audit P12)
    }

    private void readIcons(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = tag.getList("ArmoryIcons", Tag.TAG_COMPOUND);
        for (int set = 0; set < SETS; set++) {
            CompoundTag entry = set < list.size() ? list.getCompound(set) : new CompoundTag();
            icons.set(set, entry.contains("Item") ? ItemStack.parse(registries, entry.getCompound("Item")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY);
        }
        shownMaintenance = tag.getInt("ArmoryMaint");
        ListTag outfit = tag.getList("ArmoryOutfit", Tag.TAG_COMPOUND);
        int cols = ArmoryPiece.COLUMNS.length;
        for (int set = 0; set < SETS; set++) {
            for (int c = 0; c < cols; c++) {
                int i = set * cols + c;
                CompoundTag entry = i < outfit.size() ? outfit.getCompound(i) : new CompoundTag();
                outfits[set][c] = entry.contains("Item") ? ItemStack.parse(registries, entry.getCompound("Item")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
            }
        }
        shownDeployed = tag.getInt("ArmoryOut");
        readCondition(tag);
        installSet = tag.contains("ArmoryInstallSet") ? tag.getInt("ArmoryInstallSet") : -1;
        readLinks(tag);
        installTime = tag.contains("ArmoryInstallTime") ? tag.getLong("ArmoryInstallTime") : Long.MIN_VALUE;
        readRepair(tag);
    }

    /**
     * The launch pods and the hangar. 0.1.11.445: saved too. They were sent to the clients only, so after every restart the Armory
     * knew neither, and each pod and each hangar took that for "linked to another one" and gave up its link.
     */
    private void writeLinks(CompoundTag tag) {
        if (hangar != null) tag.putLong("ArmoryHangar", hangar.asLong());
        if (Arrays.stream(pods).allMatch(Objects::isNull)) return;
        long[] at = new long[SETS];
        for (int i = 0; i < SETS; i++) at[i] = pods[i] == null ? Long.MAX_VALUE : pods[i].asLong();
        tag.putLongArray("ArmoryPods", at);
    }

    private void readLinks(CompoundTag tag) {
        long[] at = tag.getLongArray("ArmoryPods");
        for (int i = 0; i < SETS; i++) pods[i] = i < at.length && at[i] != Long.MAX_VALUE ? BlockPos.of(at[i]) : null;
        hangar = tag.contains("ArmoryHangar") ? BlockPos.of(tag.getLong("ArmoryHangar")) : null;
    }

    private void readRepair(CompoundTag tag) {
        long[] repair = tag.getLongArray("ArmoryRepair");
        legacyRepair = !tag.getBoolean("ArmoryRepairOnItems");
        for (int i = 0; i < SETS; i++) repairUntil[i] = i < repair.length ? repair[i] : 0;
        reinforceMask = tag.getInt("ArmoryReinforce") & ((1 << SETS) - 1);
        int[] c = tag.getIntArray("ArmoryCareer");
        for (int i = 0; i < SETS * WingmanRank.COLUMNS; i++) career[i / WingmanRank.COLUMNS][i % WingmanRank.COLUMNS] = i < c.length ? Math.max(0, c[i]) : 0;
        careerRows = tag.contains("ArmoryCareerRows") ? tag.getInt("ArmoryCareerRows") : (1 << SETS) - 1;
    }

    // ---- 0.1.11.312 (Wingman audit P12): the service record of each suit (kills, sorties, times shot down)
    /**
     * 0.1.11.450: the numbers of the suit that stands (or belongs) in each row. The suit has them itself ({@link WingmanLog}); this is
     * what the screens read, and what a suit without a chest piece has instead.
     */
    private final int[][] career = new int[SETS][WingmanRank.COLUMNS];
    /** Bit {@code set}: nobody but the row has its numbers: a suit without a chest piece, or one an older version counted for. */
    private int careerRows;

    /** The suit in row {@code set} has a number and its service from here on; what the row counted for it goes with it. */
    void enlist(int set) {
        ItemStack chest = piece(set, ArmoryPiece.CHEST);
        if (chest.isEmpty() || !(level instanceof ServerLevel server)) return;
        Logbook book = WingmanLog.read(chest);
        if (book == null) {
            boolean flew = (careerRows >>> set & 1) != 0 && career[set][WingmanRank.SORTIE] > 0;
            book = WingmanLog.commission(server, flew ? WingmanLog.rowTemper(set, owner) : server.getRandom().nextLong());
            if (flew) {
                book.add(Logbook.Count.KILLS, career[set][WingmanRank.KILL]);
                book.add(Logbook.Count.SORTIES, career[set][WingmanRank.SORTIE]);
                book.add(Logbook.Count.DOWNS, career[set][WingmanRank.DOWN]);
            }
            WingmanLog.write(chest, book);
            setChanged();
        }
        careerFrom(set, book);
    }

    /** What the screens show for row {@code set}: the numbers of {@code book}. */
    void careerFrom(int set, Logbook book) {
        if (set < 0 || set >= SETS) return;
        int[] row = career[set], was = row.clone();
        row[WingmanRank.KILL] = book.get(Logbook.Count.KILLS);
        row[WingmanRank.SORTIE] = book.get(Logbook.Count.SORTIES);
        row[WingmanRank.DOWN] = book.get(Logbook.Count.DOWNS);
        if (!Arrays.equals(was, row)) setChanged();      // it is looked at every second: an Armory at rest is not saved for that
        careerTaken(set);
    }

    /** The numbers of row {@code set} are with the suit now. */
    void careerTaken(int set) {
        if ((careerRows >>> set & 1) == 0) return;
        careerRows &= ~(1 << set);
        setChanged();
    }

    /** The rows follow the suits in them: one that was moved shows its service in its new row, an empty row shows none. */
    private boolean refreshCareer() {
        boolean changed = false;
        for (int set = 0; set < SETS; set++) {
            if (deployed(set)) continue;
            ItemStack chest = piece(set, ArmoryPiece.CHEST);
            int[] before = career[set].clone();
            if (!chest.isEmpty() && (careerRows >>> set & 1) != 0 && career[set][WingmanRank.SORTIE] > 0) enlist(set);
            Logbook book = WingmanLog.read(chest);
            if (book != null) careerFrom(set, book);
            else if ((careerRows >>> set & 1) == 0) Arrays.fill(career[set], 0);
            changed |= !Arrays.equals(before, career[set]);
        }
        return changed;
    }

    public int career(int set, int column) { return set >= 0 && set < SETS ? career[set][column] : 0; }

    int[] careerArray() {
        int[] out = new int[SETS * WingmanRank.COLUMNS];
        for (int i = 0; i < out.length; i++) out[i] = career[i / WingmanRank.COLUMNS][i % WingmanRank.COLUMNS];
        return out;
    }

    /** Suit {@code set}, which has no chest piece to keep its service, flies out. */
    void recordSortie(int set) {
        if (set < 0 || set >= SETS) return;
        careerRows |= 1 << set;
        career[set][WingmanRank.SORTIE]++;
        setChanged();
    }

    /** Suit {@code set} (as above) came home with {@code kills} kills, shot down or not. */
    void recordReturn(int set, int kills, boolean down) {
        if (set < 0 || set >= SETS) return;
        careerRows |= 1 << set;
        career[set][WingmanRank.KILL] += Math.max(0, kills);
        if (down) career[set][WingmanRank.DOWN]++;
        setChanged();
    }

    // ---- 0.1.11.311 (Wingman audit P5, decision 7): reinforcements
    /** Bit {@code set}: that suit flies on its own to take the place of a shot-down Wingman (off by default). */
    private int reinforceMask;

    public boolean reinforce(int set) { return set >= 0 && set < SETS && (reinforceMask >>> set & 1) != 0; }

    public int reinforceMask() { return reinforceMask; }

    /** The owner turns the reinforcement of suit {@code set} on or off; false when refused. */
    public boolean toggleReinforce(Player player, int set) {
        if (!isOwner(player) || set < 0 || set >= SETS) return false;
        reinforceMask ^= 1 << set;
        setChanged();
        sync();
        return true;
    }

    // ------------------------------------------------------------------ integrated suit modification bay
    /** True when {@code stack} is a valid item for the Armory's integrated modification bay slot. */
    public static boolean isModItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return UnitRef.ofItem(stack) != null
            || QuantumModStationBlockEntity.isDensifier(stack)
            || QuantumModStationBlockEntity.isCore(stack)
            || QuantumModStationBlockEntity.isBayExpander(stack)
            || QuantumModStationBlockEntity.isLivingLining(stack);
    }

    /** Installs the item in {@link #MOD_SLOT} directly into the stored suit piece at {@code suitSlot}. */
    public Component installMod(Player player, int suitSlot) {
        long before = storedEnergy();
        Component result = installModInner(player, suitSlot);
        if (storedEnergy() < before && level != null) {
            // 0.1.11.290: the table arms put the unit into the hologram of that suit
            installSet = (suitSlot - FIRST_SUIT_SLOT) / PIECES;
            installTime = level.getGameTime();
            sync();
        }
        return result;
    }

    /**
     * 0.1.11.445: why {@code mod} cannot go into {@code suit} with {@code energy} EU in the Armory, or null: it can. Both sides ask this:
     * the window before the player presses, the server before it does it.
     */
    @Nullable
    public static Component modRefusal(ItemStack suit, ItemStack mod, long energy) {
        String key = null;
        if (suit.isEmpty() || !SuitModules.isSuitPiece(suit)) key = "not_a_suit_piece";
        else if (mod.isEmpty() || !isModItem(mod)) key = "idle";
        else if (energy < MOD_INSTALL_EU) key = "no_power";
        else if (QuantumModStationBlockEntity.isCore(mod)) {
            var check = FrameCores.check(suit, ((FrameCoreItem) mod.getItem()).core());
            if (check == FrameCores.Check.SWAP) key = mod.getCount() > 1 ? "upgrade_one_at_a_time" : null;
            else if (check != FrameCores.Check.OK) key = check.name().toLowerCase(Locale.ROOT);
        } else if (QuantumModStationBlockEntity.isDensifier(mod)) key = !SuitModules.isNanoPiece(suit) ? "wrong_class" : SuitModules.canDensify(suit) ? null : "lattice_max";
        else if (QuantumModStationBlockEntity.isBayExpander(mod)) key = !SuitModules.isQuantumPiece(suit) ? "wrong_class" : SuitModules.canExpand(suit) ? null : "bay_max";
        else if (QuantumModStationBlockEntity.isLivingLining(mod)) key = !SuitModules.isQuantumPiece(suit) ? "wrong_class" : SuitModules.canInstallLivingLining(suit) ? null : "lining_max";
        else {
            var unit = UnitRef.ofItem(mod);
            int tier = SuitModuleItem.tierOf(mod);
            var check = SuitModules.check(suit, unit, tier);
            if (check != SuitModules.InstallCheck.OK) key = check.name().toLowerCase(Locale.ROOT);
            else if (mod.getCount() > 1 && SuitModules.isUpgrade(suit, unit, tier)) key = "upgrade_one_at_a_time";
        }
        return key == null ? null : Component.translatable("gui.mio_icif.station.status." + key);
    }

    private Component installModInner(Player player, int suitSlot) {
        if (!mayAccess(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        if (suitSlot < FIRST_SUIT_SLOT || suitSlot >= SUIT_SLOT_END) return Component.translatable("gui.mio_icif.armory.mod.select_piece");
        var handler = (IItemHandlerModifiable) getItemHandler();
        ItemStack suit = handler.getStackInSlot(suitSlot).copy();
        ItemStack mod = handler.getStackInSlot(MOD_SLOT).copy();
        Component refusal = modRefusal(suit, mod, storedEnergy());
        if (refusal != null) return refusal;

        // 1. Frame Core
        if (QuantumModStationBlockEntity.isCore(mod)) {
            var core = ((FrameCoreItem) mod.getItem()).core();
            var chk = FrameCores.check(suit, core);
            if (chk != FrameCores.Check.OK
                    && chk != FrameCores.Check.SWAP) {
                return Component.translatable("gui.mio_icif.station.status." + chk.name().toLowerCase(Locale.ROOT));
            }
            if (chk == FrameCores.Check.SWAP && mod.getCount() > 1) {
                return Component.translatable("gui.mio_icif.station.status.upgrade_one_at_a_time");
            }
            var old = FrameCores.install(suit, core);
            spendEnergy(MOD_INSTALL_EU);
            mod.shrink(1);
            handler.setStackInSlot(suitSlot, suit);
            handler.setStackInSlot(MOD_SLOT, old != null
                ? new ItemStack(SuitRegistry.coreItem(old)) : mod);
            setChanged();
            sync();
            if (level != null) level.playSound(null, worldPosition,
                mio_icif_sounds.CORE_INSTALL.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            return Component.translatable("gui.mio_icif.armory.mod.installed");
        }

        // 2. Lattice Densifier
        if (QuantumModStationBlockEntity.isDensifier(mod)) {
            if (!SuitModules.isNanoPiece(suit)) {
                return Component.translatable("gui.mio_icif.station.status.wrong_class");
            }
            if (!SuitModules.densify(suit)) {
                return Component.translatable("gui.mio_icif.station.status.lattice_max");
            }
            spendEnergy(MOD_INSTALL_EU);
            mod.shrink(1);
            handler.setStackInSlot(suitSlot, suit);
            handler.setStackInSlot(MOD_SLOT, mod);
            setChanged();
            sync();
            if (level != null) level.playSound(null, worldPosition, mio_icif_sounds.SERVICE_MODULE_IN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return Component.translatable("gui.mio_icif.armory.mod.installed");
        }

        // 3. Quantum Bay Expander
        if (QuantumModStationBlockEntity.isBayExpander(mod)) {
            if (!SuitModules.isQuantumPiece(suit)) {
                return Component.translatable("gui.mio_icif.station.status.wrong_class");
            }
            if (!SuitModules.expand(suit)) {
                return Component.translatable("gui.mio_icif.station.status.bay_max");
            }
            spendEnergy(MOD_INSTALL_EU);
            mod.shrink(1);
            handler.setStackInSlot(suitSlot, suit);
            handler.setStackInSlot(MOD_SLOT, mod);
            setChanged();
            sync();
            if (level != null) level.playSound(null, worldPosition, mio_icif_sounds.SERVICE_MODULE_IN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return Component.translatable("gui.mio_icif.armory.mod.installed");
        }

        // 3b. Living Nano Lining (awakens internal 4 LP nano undersuit layer on Quantum pieces)
        if (QuantumModStationBlockEntity.isLivingLining(mod)) {
            if (!SuitModules.isQuantumPiece(suit)) {
                return Component.translatable("gui.mio_icif.station.status.wrong_class");
            }
            if (!SuitModules.installLivingLining(suit)) {
                return Component.translatable("gui.mio_icif.station.status.lining_max");
            }
            spendEnergy(MOD_INSTALL_EU);
            mod.shrink(1);
            handler.setStackInSlot(suitSlot, suit);
            handler.setStackInSlot(MOD_SLOT, mod);
            setChanged();
            sync();
            if (level != null) level.playSound(null, worldPosition, mio_icif_sounds.SERVICE_MODULE_IN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return Component.translatable("gui.mio_icif.armory.mod.installed");
        }

        // 4. Suit Upgrade Module (Mk.I or Mk.II in-place upgrade)
        var unit = UnitRef.ofItem(mod);
        if (unit == null) return Component.translatable("gui.mio_icif.station.status.idle");
        int tier = SuitModuleItem.tierOf(mod);
        var check = SuitModules.check(suit, unit, tier);
        if (check != SuitModules.InstallCheck.OK) {
            return Component.translatable("gui.mio_icif.station.status." + check.name().toLowerCase(Locale.ROOT));
        }
        boolean upgrade = SuitModules.isUpgrade(suit, unit, tier);
        if (upgrade && mod.getCount() > 1) {
            return Component.translatable("gui.mio_icif.station.status.upgrade_one_at_a_time");
        }
        List<ItemStack> back = SuitModules.migrate(suit);
        if (!SuitModules.install(suit, unit, tier)) {
            return Component.translatable("gui.mio_icif.station.status.idle");
        }
        spendEnergy(MOD_INSTALL_EU);
        mod.shrink(1);
        handler.setStackInSlot(suitSlot, suit);
        hand(player, back);
        SiAdvancements.grant(player, "modification_station", "station");
        handler.setStackInSlot(MOD_SLOT, upgrade ? unit.unitStack(1) : mod);
        setChanged();
        sync();
        if (level != null) level.playSound(null, worldPosition, mio_icif_sounds.SERVICE_MODULE_IN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return Component.translatable("gui.mio_icif.armory.mod.installed");
    }

    /** Ejects the {@code unitIndex}-th installed module from {@code suitSlot} into {@link #MOD_SLOT} or player inventory. */
    public boolean removeModUnit(Player player, int suitSlot, int unitIndex) {
        if (!mayAccess(player) || suitSlot < FIRST_SUIT_SLOT || suitSlot >= SUIT_SLOT_END) return false;
        var handler = (IItemHandlerModifiable) getItemHandler();
        ItemStack suit = handler.getStackInSlot(suitSlot).copy();
        var units = SuitModules.installed(suit).units();
        if (unitIndex < 0 || unitIndex >= units.size()) return false;
        var unit = units.get(unitIndex);
        List<ItemStack> back = SuitModules.migrate(suit);
        int tier = Math.max(1, SuitModules.tier(suit, unit.key()));
        if (!SuitModules.remove(suit, unit)) return false;
        handler.setStackInSlot(suitSlot, suit);
        hand(player, back);
        giveOrModSlot(player, unit.unitStack(tier));
        setChanged();
        sync();
        if (level != null) level.playSound(null, worldPosition, mio_icif_sounds.SERVICE_MODULE_OUT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    /** Ejects the installed Frame Core from {@code suitSlot} into {@link #MOD_SLOT} or player inventory. */
    public boolean removeModCore(Player player, int suitSlot) {
        if (!mayAccess(player) || suitSlot < FIRST_SUIT_SLOT || suitSlot >= SUIT_SLOT_END) return false;
        var handler = (IItemHandlerModifiable) getItemHandler();
        ItemStack suit = handler.getStackInSlot(suitSlot).copy();
        var removed = FrameCores.remove(suit);
        if (removed == null) return false;
        handler.setStackInSlot(suitSlot, suit);
        giveOrModSlot(player, new ItemStack(SuitRegistry.coreItem(removed)));
        setChanged();
        sync();
        if (level != null) level.playSound(null, worldPosition, mio_icif_sounds.SERVICE_MODULE_OUT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    /** 0.1.11.447: what lost its place when a piece from before the units were merged was written anew. Only after the piece is back in its slot. */
    private static void hand(Player player, List<ItemStack> back) {
        for (ItemStack unit : back) ArmoryDispatch.hand(unit, player, player);
    }

    private void giveOrModSlot(Player player, ItemStack out) {
        var handler = (IItemHandlerModifiable) getItemHandler();
        ItemStack inMod = handler.getStackInSlot(MOD_SLOT);
        if (inMod.isEmpty()) {
            handler.setStackInSlot(MOD_SLOT, out);
        } else if (ItemStack.isSameItemSameComponents(inMod, out) && inMod.getCount() + out.getCount() <= inMod.getMaxStackSize()) {
            ItemStack merged = inMod.copy();
            merged.grow(out.getCount());
            handler.setStackInSlot(MOD_SLOT, merged);
        } else {
            ArmoryDispatch.hand(out, player, player);
        }
    }

    // ------------------------------------------------------------------ machine plumbing
    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == BATTERY_SLOT) return isBattery(stack);
        if (slot == MOD_SLOT) return isModItem(stack);
        if (slot >= UPGRADE_SLOT && slot < UPGRADE_SLOT + UPGRADES) return isArmoryUpgrade(stack);
        if (slot < FIRST_SUIT_SLOT || slot >= SUIT_SLOT_END) return false;
        ArmoryPiece piece = ArmoryPiece.COLUMNS[(slot - FIRST_SUIT_SLOT) % PIECES];
        return ArmoryRules.fits(stack, piece);
    }

    private static final int[] BATTERY_ONLY = {BATTERY_SLOT};
    private static final int[] ALL_SLOTS = IntStream.range(0, SUIT_SLOT_END).toArray();

    /** The battery is always reachable; the suits only as far as {@link Automation} allows. */
    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return automation == Automation.LOCKED ? BATTERY_ONLY : ALL_SLOTS;
    }

    @Override
    protected boolean canInsertItem(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot == BATTERY_SLOT) return super.canInsertItem(slot, stack, side);
        if (automation == Automation.LOCKED || slot < FIRST_SUIT_SLOT || slot >= SUIT_SLOT_END) return false;
        if (deployed((slot - FIRST_SUIT_SLOT) / PIECES)) return false;   // 0.1.11.39 (G-1): kept for its Wingman
        return getItemHandler().getStackInSlot(slot).isEmpty() && isItemValidForSlot(slot, stack);
    }

    @Override
    protected boolean canExtractItem(int slot, @Nullable Direction side) {
        return automation == Automation.OPEN && slot >= FIRST_SUIT_SLOT && slot < SUIT_SLOT_END;
    }

    @Override
    protected boolean canWork() {
        return false;
    }

    @Override
    protected void doWork() { }

    /** 0.1.11.454: what one hears of the repair of each suit in the hangar ({@link BayWork}). */
    private final BayWork[] bayWork = Stream.generate(BayWork::new).limit(SETS).toArray(BayWork[]::new);

    private void hearWork(ServerLevel server) {
        ArmoryHangarBlockEntity hall = activeHangar();
        if (hall == null) return;
        boolean works = hall.getBlockState().getValue(ArmoryHangarBlock.LIT) && maintenance.state() < ArmoryMaintenance.NEED_POWER;
        for (int set = 0; set < SETS; set++) {
            boolean here = false, damage = false;
            if (onRack(set)) for (ArmoryPiece p : ArmoryPiece.COLUMNS) {
                ItemStack stack = piece(set, p);
                here |= !stack.isEmpty();
                damage |= !stack.isEmpty() && ArmoryMaintenance.needsRepair(stack);
            }
            boolean broken = here && repairLeft(set) > 0;
            BayWork.Step step = bayWork[set].tick(server.getGameTime(), here, damage || broken, broken, works, 100 + server.random.nextInt(120));
            if (step == null) continue;
            Vec3 at = hall.hall() ? hall.standPoint(set).add(0, 1.2, 0) : hall.rackPoint(set);
            server.playSound(null, at.x, at.y, at.z, (switch (step) {
                case CLAMP -> mio_icif_sounds.BAY_CLAMP;
                case PANEL -> mio_icif_sounds.BAY_PANEL;
                case EXTRACT -> mio_icif_sounds.BAY_EXTRACT;
                case WELD -> mio_icif_sounds.BAY_WELD;
                case FIT -> mio_icif_sounds.BAY_FIT;
                case TEST -> mio_icif_sounds.BAY_TEST;
                case CLEAR -> mio_icif_sounds.BAY_CLEAR;
            }).get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        }
    }

    @Override
    protected void tickProduction() {
        if (level instanceof ServerLevel server) {
            ArmoryMaintenance.Report done = maintenance.tick(server.getGameTime());
            if (done != null) notifyOwner(server, done);
            due(server.getGameTime());
            if (server.getGameTime() % 10 == 0) hearWork(server);
            // 0.1.10.32 (A-1): the gantry icons and the maintenance rings follow the stored suits
            if (server.getGameTime() % 20 == (worldPosition.asLong() & 15)) {
                if (refreshRepairs(server.getGameTime())) setChanged();   // 0.1.11.307 (audit S5)
                long sig = signature();
                if (sig != iconSignature) sync();
                else {
                    byte[] now = measure();
                    if (!Arrays.equals(now, condition)) {
                        condition = now;
                        sendCondition(server);
                    }
                }
            }
        }
        boolean lit = owner != null && getEnergyStorage().getAmount() >= BIND_ENERGY;
        BlockState state = getBlockState();
        if (level != null && state.hasProperty(ArmoryBlock.LIT)) {
            if (state.getValue(ArmoryBlock.LIT) != lit) {
                state = state.setValue(ArmoryBlock.LIT, lit);
                level.setBlock(worldPosition, state, 3);
            }
            if (!level.isClientSide && state.getBlock() instanceof ArmoryBlock) {
                BlockPos above = worldPosition.above();
                if (above.getY() < level.getMaxBuildHeight()) {
                    BlockState up = level.getBlockState(above);
                    if (!checkedUpper) {
                        checkedUpper = true;
                        // 0.1.11.290: the Armory is one block tall (the table); the old gantry half goes
                        if (up.is(state.getBlock()) && up.getValue(ArmoryBlock.HALF) == DoubleBlockHalf.UPPER) {
                            level.setBlock(above, Blocks.AIR.defaultBlockState(), 3 | Block.UPDATE_SUPPRESS_DROPS);
                        }
                    }
                }
            }
        }
    }

    /** What it holds and what a summon, the maintenance and a unit cost. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.sets", SETS, SpecSheet.Unit.COUNT);
        out.words("spec.mio_icif.summon", Component.translatable("spec.mio_icif.summon.value",
            Quantity.exact(COST_PER_PIECE), Quantity.exact(COST_PER_PIECE_PER_BLOCK), Quantity.exact(COST_PER_PIECE_CROSS_DIMENSION)), true);
        out.detail("spec.mio_icif.maintenance", maintenanceBudget(), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.install", MOD_INSTALL_EU, SpecSheet.Unit.EU);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        long stored = storedEnergy();
        long need = maintenance.state() == ArmoryMaintenance.NEED_POWER ? ArmoryMaintenance.SUMMON_RESERVE + maintenance.euNeeded() : BIND_ENERGY;
        if (stored < need) {
            out.removeIf(p -> p.cause() == MachineProblem.Cause.NO_POWER);
            out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, need, MachineProblem.Unit.EU));
        } else if (owner == null) out.add(MachineProblem.of(MachineProblem.Cause.SETTING).about(Explain.about("armory_owner")));
        if (maintenance.state() == ArmoryMaintenance.NEED_MANA)
            out.add(MachineProblem.of(MachineProblem.Cause.NO_INPUT).about(Explain.about("mana")).amount(mana, maintenance.manaNeeded(), MachineProblem.Unit.NONE));
    }

    /** Pushes the "suits repaired and charged" notice to the owner, wherever they are. */
    private void notifyOwner(ServerLevel server, ArmoryMaintenance.Report report) {
        if (owner == null) return;
        ServerPlayer player = server.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return;
        PacketDistributor.sendToPlayer(player, new ArmoryToastPacket(
            GlobalPos.of(server.dimension(), worldPosition), report.repairedPoints(), report.chargedEu(), report.manaUsed()));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mio_icif.producer.block_armory");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ArmoryMenu(containerId, playerInventory, this);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_armory armory) {
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, armory);
    }

    // ------------------------------------------------------------------ persistence
    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.off(StateIO.PLACE, "ArmoryBusyUntil", "ArmoryPods", "ArmoryHangar");
        CompoundTag tag = s.tag();
        if (s.saving()) {
            writeShared(tag);
            writeLinks(tag);
            ListTag entries = new ListTag();
            for (ArmoryLogEntry e : log) entries.add(e.save());
            tag.put("ArmoryLog", entries);
            tag.putLong("ArmoryBusyUntil", busyUntil);
            tag.putString("ArmoryAutomation", automation.name());
            tag.putInt("ArmoryMana", mana);
            if (serviceFirst >= 0) tag.putInt("ArmoryFirst", serviceFirst);
            ListTag out = new ListTag();   // 0.1.11.39
            for (int set = 0; set < SETS; set++) {
                if (sorties[set] == null) continue;
                CompoundTag t = new CompoundTag();
                t.putInt("Set", set);
                t.putUUID("Sortie", sorties[set]);
                out.add(t);
            }
            if (!out.isEmpty()) tag.put("ArmorySorties", out);
            tag.putLongArray("ArmoryRepair", repairUntil.clone());   // 0.1.11.304 (C1)
            tag.putBoolean("ArmoryRepairOnItems", true);   // 0.1.11.307 (audit S5)
            tag.putInt("ArmoryReinforce", reinforceMask);   // 0.1.11.311 (audit P5)
            tag.putIntArray("ArmoryCareer", careerArray());   // 0.1.11.312 (audit P12)
            tag.putInt("ArmoryCareerRows", careerRows);   // 0.1.11.450
            ListTag along = new ListTag();   // 0.1.11.470
            for (int set = 0; set < SETS; set++) for (Loadout.Want w : carries.get(set)) {      // 0.1.11.485: several with the same number, in their order
                CompoundTag t = Gear.write(w);
                t.putInt("Set", set);
                along.add(t);
            }
            if (!along.isEmpty()) tag.put("ArmoryCarries", along);
        }
        if (s.loading()) {
            readShared(tag);
            log.clear();
            ListTag entries = tag.getList("ArmoryLog", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size() && i < LOG_SIZE; i++) log.addLast(ArmoryLogEntry.load(entries.getCompound(i)));
            busyUntil = tag.getLong("ArmoryBusyUntil");
            try {
                automation = tag.contains("ArmoryAutomation") ? Automation.valueOf(tag.getString("ArmoryAutomation")) : Automation.LOCKED;
            } catch (IllegalArgumentException unknown) {
                automation = Automation.LOCKED;
            }
            mana = Math.max(0, Math.min(MANA_CAPACITY, tag.getInt("ArmoryMana")));
            serviceFirst = tag.contains("ArmoryFirst") ? Math.floorMod(tag.getInt("ArmoryFirst"), SETS) : -1;
            Arrays.fill(sorties, null);   // 0.1.11.39 (absent in older saves: no suit out)
            for (Tag raw : tag.getList("ArmorySorties", Tag.TAG_COMPOUND)) {
                if (raw instanceof CompoundTag t && t.hasUUID("Sortie") && t.getInt("Set") >= 0 && t.getInt("Set") < SETS) sorties[t.getInt("Set")] = t.getUUID("Sortie");
            }
            Collections.fill(carries, List.of());   // 0.1.11.470 (absent in older saves: none takes anything along)
            for (Tag raw : tag.getList("ArmoryCarries", Tag.TAG_COMPOUND)) {
                int set = raw instanceof CompoundTag t ? t.getInt("Set") : -1;
                Loadout.Want w = set < 0 || set >= SETS || carries.get(set).size() >= Packing.MOST ? null : Gear.read((CompoundTag) raw);
                if (w != null) carries.set(set, Stream.concat(carries.get(set).stream(), Stream.of(w)).toList());
            }
            readLinks(tag);
            if (tag.contains("ArmoryIcons")) readIcons(tag, s.registries());
            readRepair(tag);
        }
    }

    private void writeShared(CompoundTag tag) {
        if (owner != null) tag.putUUID("ArmoryOwner", owner);
        tag.putString("ArmoryOwnerName", ownerName);
        ListTag names = new ListTag();
        for (String n : setNames) names.add(StringTag.valueOf(n));
        tag.put("ArmorySetNames", names);
    }

    private void readShared(CompoundTag tag) {
        owner = tag.hasUUID("ArmoryOwner") ? tag.getUUID("ArmoryOwner") : null;
        ownerName = tag.getString("ArmoryOwnerName");
        ListTag names = tag.getList("ArmorySetNames", Tag.TAG_STRING);
        for (int i = 0; i < SETS; i++) {
            String n = i < names.size() ? names.getString(i) : "";
            setNames[i] = n.isEmpty() ? defaultName(i) : n;
        }
    }

    /** Owner and suit names go to clients (GUI title / renderer); inventories do not. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        writeShared(tag);
        writeIcons(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
