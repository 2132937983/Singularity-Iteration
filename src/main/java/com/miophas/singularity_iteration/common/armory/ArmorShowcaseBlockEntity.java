package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.house.OwnedPart;
import com.miophas.singularity_iteration.common.bastion.plan.Berthing;
import com.miophas.singularity_iteration.common.bastion.plan.Net;
import com.miophas.singularity_iteration.common.bastion.view.Dock;
import com.miophas.singularity_iteration.common.bastion.view.Drum;
import com.miophas.singularity_iteration.common.bastion.block.Ear;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.item.IItemAPI;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ListTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Holds the showcase's own outfit, or mirrors a suit stored in a linked Armory.
 * Items are kept in {@link ArmoryPiece#COLUMNS} order (helmet ... off hand).
 */
@SuppressWarnings("null")
public class ArmorShowcaseBlockEntity extends StatefulBlockEntity implements PieceStore, OwnedPart {
    public static final int SLOTS = ArmoryPiece.COLUMNS.length;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    /** What the client draws: the own outfit, or a copy of the linked suit. */
    private final NonNullList<ItemStack> display = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    @Nullable private GlobalPos link;
    private int linkedSuit;
    private String label = "";
    private int rotation;
    /**
     * 0.1.11.3: the player who placed the showcase, or the first player to use it by hand (showcases from before
     * 0.1.11.3 have none until then). Only the owner can summon its outfit with the Armory remote: the remote reached
     * any showcase near the player or the Armory, through walls and around claim protection.
     */
    @Nullable private UUID owner;

    public ArmorShowcaseBlockEntity(BlockPos pos, BlockState state) {
        super(ArmoryRegistry.SHOWCASE_ENTITY.get(), pos, state);
    }

    // ------------------------------------------------------------------ 0.1.8.0: holo projector
    /** Ticks between two dock scans. */
    public static final int DOCK_SCAN = 40;
    /** Largest projector chain that docks to one Armory. */
    public static final int MAX_CHAIN = 16;
    /** EU per second that the contactless charger gives each displayed piece. */
    public static final long CHARGE_PER_PIECE = 2048;
    /** Longest custom name. */
    public static final int NAME_LENGTH = 16;

    /** Name from a name tag (own outfit). Shown above the hologram. */
    private String customName = "";
    /** Server: the Armory this projector is docked to (adjacent, or through adjacent projectors). */
    @Nullable private BlockPos dockedArmory;
    /** Position in the dock chain: 1 = next to the Armory, 0 = not docked. Synced. */
    private int dockIndex;

    /** 0.1.10.31 (A-3): the physical display (the real gear on the mannequin and its cradle) instead of the hologram. Synced. */
    private boolean physical;

    public boolean physical() { return physical; }

    /** 0.1.11.470 (BASTION): where the suit hangs, when this is a bay of a base ({@link CradleBlock}) and not a pod; null: a pod. */
    @Nullable
    public Bay bay() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof CradleBlock c ? c.bay(state, worldPosition) : state.getBlock() instanceof BayBlock ? BayBlock.bay(state, worldPosition) : null;
    }

    /** 0.1.11.292: this pod is the launch point of the linked Armory suit (registered with the Armory). */
    private boolean launchPod;
    /** 0.1.11.292: the upper half was checked after loading (an older showcase grows it). */
    private boolean grown;

    public boolean launchPod() { return launchPod; }

    /** True when this pod is the registered launch pod of suit {@code set} of the Armory at {@code armory}. */
    public boolean isLaunchPodOf(BlockPos armory, int set) {
        return launchPod && link != null && link.pos().equals(armory) && level != null
            && link.dimension().equals(level.dimension()) && linkedSuit == set;
    }

    @Nullable
    private mio_icif_armory linkedArmory() {
        if (link == null || level == null || !link.dimension().equals(level.dimension()) || !level.isLoaded(link.pos())) return null;
        return level.getBlockEntity(link.pos()) instanceof mio_icif_armory armory ? armory : null;
    }

    /** Server: gives up the launch pod registration (unlinked, another suit picked, or broken). */
    void releasePod() {
        if (!launchPod || level == null || level.isClientSide) return;
        mio_icif_armory armory = linkedArmory();
        if (armory != null) armory.releasePod(worldPosition);
        launchPod = false;
        setChanged();
    }

    /** 0.1.10.31 (A-3): switches between the hologram and the physical display. */
    void toggleDisplay(Player player) {
        physical = !physical;
        player.displayClientMessage(Component.translatable(physical ? "message.mio_icif.projector.mode_physical"
            : "message.mio_icif.projector.mode_hologram"), true);
        changed((physical ? mio_icif_sounds.ARMOR_SERVO : mio_icif_sounds.POWER_FOLD).get());
    }

    /** True when the projector is docked to an Armory as an extension slot. */
    public boolean docked() { return dockIndex > 0; }
    public int dockIndex() { return dockIndex; }
    @Nullable public BlockPos dockedArmory() { return dockedArmory; }

    /**
     * Finds the Armory of the dock chain: a breadth-first walk over adjacent projectors (six
     * faces), at most {@link #MAX_CHAIN} projectors, loaded positions only. The chain distance
     * becomes the extension number ("EXT-1" next to the Armory).
     */
    void scanDock() {
        if (!(level instanceof ServerLevel world)) return;
        BlockPos found = null;
        int depth = 0;
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Map<BlockPos, Integer> seen = new HashMap<>();
        queue.add(worldPosition);
        seen.put(worldPosition, 1);
        search:
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            int d = seen.get(at);
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.containsKey(next) || !world.isLoaded(next)) continue;
                BlockEntity be = world.getBlockEntity(next);
                if (be instanceof mio_icif_armory) { found = next; depth = d; break search; }
                if (be instanceof ArmorShowcaseBlockEntity && seen.size() < MAX_CHAIN) {
                    seen.put(next, d + 1);
                    queue.add(next);
                }
            }
        }
        int index = found == null ? 0 : depth;
        boolean changedState = !Objects.equals(found, dockedArmory) || index != dockIndex;
        dockedArmory = found;
        dockIndex = index;
        if (changedState) changed(null);
    }

    /**
     * Contactless charger: once a second, the displayed electric pieces take EU from the
     * storage block directly below (BatBox, MFE, MFSU...) or, without one, from the docked
     * Armory. Each piece takes at most {@link #CHARGE_PER_PIECE} EU per second. The payment
     * is exact: the charger pays only the EU that the piece accepted.
     */
    void chargeOutfit(ServerLevel world) {
        if (link != null) return;
        AbstractEnergyBlockEntity source = null;
        BlockEntity below = world.getBlockEntity(worldPosition.below());
        if (below instanceof AbstractEnergyStorageBlockEntity storage
                && storage.getEnergyStorage().getAmount() > 0) source = storage;
        else if (dockedArmory != null && world.getBlockEntity(dockedArmory) instanceof mio_icif_armory armory && armory.storedEnergy() > 0)
            source = armory;
        if (source == null) return;
        var api = MioIcifAPI.instance().getItemAPI();
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            long can = charge(api, stack, CHARGE_PER_PIECE, true);
            if (can <= 0) continue;
            var payment = source.reserveEnergy(can);
            if (payment == null) break;
            long got = charge(api, stack, can, false);
            if (got == can) payment.commit();
            else {
                payment.cancel();
                if (got > 0) {
                    var exact = source.reserveEnergy(got);
                    if (exact != null) exact.commit();
                }
            }
            any |= got > 0;
        }
        if (any) changed(null);
    }

    private static long charge(IItemAPI api, ItemStack stack, long amount, boolean simulate) {
        if (api.isElectricArmor(stack)) return api.chargeElectricArmor(stack, amount, simulate);
        if (api.isElectricTool(stack)) return api.chargeElectricTool(stack, amount, simulate);
        if (api.isBattery(stack)) return api.chargeBattery(stack, amount, simulate);
        return 0;
    }

    // ------------------------------------------------------------------ client view
    public List<ItemStack> display() { return display; }
    /** Linked suit name, else the custom name, else "EXT-n" for a docked projector. */
    public String label() {
        if (link != null) return label;
        if (!customName.isEmpty()) return customName;
        return dockIndex > 0 ? "EXT-" + dockIndex : "";
    }
    public boolean linked() { return link != null; }
    /** Turntable angle in degrees (45 degree steps). */
    public int rotation() { return rotation * 45; }
    public ItemStack item(ArmoryPiece piece) { return items.get(piece.column()); }

    // ------------------------------------------------------------------ Armory network
    /** A showcase with its own outfit (not mirroring an Armory suit) is part of the owner's armour network. */
    public boolean hasOwnOutfit() {
        if (link != null) return false;
        for (ItemStack stack : items) if (!stack.isEmpty()) return true;
        return false;
    }

    /** Top of the mannequin, where summoned pieces launch from and purged pieces land. */
    public Vec3 launchTop() {
        Bay bay = bay();
        if (bay != null) return bay.mouth();
        // 0.1.11.292: the iris in the top cap of the pod
        return Vec3.atCenterOf(worldPosition).add(0, 1.55, 0);
    }

    /** 0.1.11.483: the bay of one suit, out of which a Wingman steps and into which he backs; null: he starts and lands in the air before it. */
    @Nullable Bay berth() { return isDrum() ? null : bay(); }

    private long tookAt = -1;

    /** Server: takes the piece off the mannequin (to fly it to a player). */
    public ItemStack takePiece(ArmoryPiece piece) {
        if (link != null) return ItemStack.EMPTY;
        ItemStack stack = items.get(piece.column());
        if (stack.isEmpty()) return ItemStack.EMPTY;
        items.set(piece.column(), ItemStack.EMPTY);
        // the pieces of a set let go in one tick: one sound for all
        changed(bay() == null && level != null && level.getGameTime() != tookAt ? mio_icif_sounds.SHOWCASE_TAKE.get() : null);
        if (level != null) tookAt = level.getGameTime();
        return stack;
    }

    /** Server: puts a piece onto the mannequin (a suit flown in exchange). Returns what did not fit. */
    @Override
    public ItemStack storePiece(ArmoryPiece preferred, ItemStack stack) {
        if (stack.isEmpty() || link != null || isDrum()) return stack;
        ArmoryPiece piece = items.get(preferred.column()).isEmpty() ? preferred : pieceFor(stack);
        if (!items.get(piece.column()).isEmpty()) return stack;
        items.set(piece.column(), stack.copyWithCount(1));
        ItemStack rest = stack.copy();
        own = true;
        rest.shrink(1);
        changed(bay() == null ? mio_icif_sounds.SHOWCASE_PLACE.get() : null);      // in a bay one hears it arrive, and that is later
        return rest;
    }

    // ------------------------------------------------------------------ interaction
    boolean useItem(Player player, InteractionHand hand, ItemStack held) {
        if (held.getItem() instanceof ArmoryRemoteItem) {
            useRemote(player, held);
            return true;
        }
        // 0.1.8.0: a named name tag names the projector (individual naming)
        if (held.is(Items.NAME_TAG) && held.has(DataComponents.CUSTOM_NAME)) {
            String name = held.getHoverName().getString().strip();
            if (name.length() > NAME_LENGTH) name = name.substring(0, NAME_LENGTH);
            customName = name;
            if (!player.getAbilities().instabuild) held.shrink(1);
            player.displayClientMessage(Component.translatable("message.mio_icif.projector.named", name), true);
            changed(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
            return true;
        }
        if (link != null) {
            player.displayClientMessage(Component.translatable("message.mio_icif.showcase.linked_busy"), true);
            return true;
        }
        ArmoryPiece piece = pieceFor(held);
        ItemStack previous = items.get(piece.column());
        own = true;
        items.set(piece.column(), held.copyWithCount(1));
        held.shrink(1);
        ArmoryDispatch.hand(previous, player, player);
        changed(mio_icif_sounds.SHOWCASE_PLACE.get());
        return true;
    }

    /** Takes the first player who places or uses the showcase by hand as its owner (those uses pass claim protection). */
    void claim(Player player) {
        if (!(player instanceof FakePlayer)) builtFor(player.getUUID(), player.getScoreboardName());
    }

    @Override
    public void builtFor(UUID who, String name) {
        if (owner != null) return;
        owner = who;
        setChanged();
        if (bay() != null) House.here(this, owner, Net.Kind.BAY);
    }

    // ------------------------------------------------------------------ 0.1.11.483 (BASTION III): a bay belongs to an Armory, and says what it is doing
    private boolean unloads;
    /** Its owner has given it a use of its own, or has unlinked it: it takes no suit by itself. */
    private boolean own;
    private Berthing.Task task = Berthing.Task.NONE;
    /** Client: the game time since which it does that; how its dock stood then. */
    private long taskSince = Long.MIN_VALUE / 2;
    private Dock dockFrom = Dock.REST;

    public Berthing.Task task() { return task; }

    /** Client: how the dock stands. */
    public Dock dock(long now, float partial) { return Dock.at(dockFrom, task, now - taskSince + partial); }

    /** True for a dock: it hangs on a wall, and a Wingman rests in it. */
    public boolean isDock() { return getBlockState().getBlock() instanceof CradleBlock c && c.dock() || BayBlock.wall(getBlockState()); }

    @Override
    public void onLoad() {
        super.onLoad();
        unloads = false;
        if (bay() != null) House.here(this, owner, Net.Kind.BAY);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloads = true;
        if (bay() != null) House.sleeps(this);
    }

    @Override
    public void setRemoved() {
        if (!unloads && bay() != null) House.gone(this);
        super.setRemoved();
    }

    /** Put down is connected: a bay that stands empty shows a suit of the Armory it belongs to, which no other bay has. It does nothing once somebody has said what it is for. */
    private void joins() {
        if (link != null || own || hasOwnOutfit()) return;
        mio_icif_armory armory = House.armory(this);
        if (armory == null) return;
        int set = Berthing.pick(mio_icif_armory.SETS, isDock(), s -> armory.pieceCount(s) > 0 || armory.deployed(s), s -> armory.podOf(s) == null && !armory.onRack(s));
        if (set < 0 && isDrum()) set = linkedSuit;      // it shows all six: an Armory without a suit will have one
        if (set >= 0 && (!isDrum() || armory.podOf(set) == null)) connect(armory, set);
    }

    private void connect(mio_icif_armory armory, int set) {
        link = GlobalPos.of(level.dimension(), armory.getBlockPos());
        linkedSuit = set;
        drumFrom = set;
        own = false;
        armory.registerPod(set, worldPosition);
        launchPod = true;
        refreshLink();
        changed(null);
    }

    /** What it is doing, from what the Armory and the sky over it say. */
    private void looks(ServerLevel world) {
        mio_icif_armory armory = linkedArmory();
        Berthing.Task is;
        if (armory == null) is = link != null ? task : hasOwnOutfit() ? Berthing.Task.READY : Berthing.Task.NONE;      // its Armory sleeps: it stays as it was seen last
        else {
            int set = linkedSuit;
            ServerPlayer player = owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
            boolean comes = false;
            if (player != null && armory.deployed(set)) for (WingmanEntity w : WingmanService.of(player))
                comes |= w.set() == set && w.state() == WingmanEntity.RETURNING && w.level() == world && w.position().distanceToSqr(launchTop()) < LANDS * LANDS && w.loadedArmory(world) == armory;
            boolean away = armory.deployed(set) || player != null && ArmoryRemoteService.ownPlace(player.getData(ArmoryRegistry.ORIGIN), link, player, ArmoryRemoteService.returnable(player)) == set;
            is = Berthing.task(armory.pieceCount(set) > 0, armory.maintenance().state() == ArmoryMaintenance.WORKING && armory.maintenance().suitEta()[set] != 0, away, comes);
        }
        if (is == task) return;
        task = is;
        changed(null);
    }

    @Nullable @Override public UUID owner() { return owner; }
    @Override public Vec3 mouth(ItemStack stack) { return launchTop(); }

    /** True when this player may summon the outfit from afar (0.1.11.3: the owner only). */
    public boolean remoteUsableBy(Player player) {
        return owner != null && owner.equals(player.getUUID());
    }

    void useEmptyHand(Player player) {
        if (player.isShiftKeyDown() && link == null) {
            // swap the whole outfit with the player's
            for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
                ItemStack worn = player.getItemBySlot(piece.slot);
                if (!worn.isEmpty() && !player.isCreative()
                        && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
                ItemStack shown = items.get(piece.column());
                player.setItemSlot(piece.slot, shown.copy());
                items.set(piece.column(), worn.copy());
            }
            changed(mio_icif_sounds.SHOWCASE_PLACE.get());
            return;
        }
        rotation = (rotation + 1) & 7;
        changed(SoundEvents.ITEM_FRAME_ROTATE_ITEM);
    }

    // ------------------------------------------------------------------ 0.1.11.470 (BASTION): a bay
    @Nullable private UUID pressedBy;
    private long pressed;

    /** Only its owner puts anything into a bay or takes it out. A key that is kept down counts once: the game sends it again every few ticks, and the second would stop what the first began. */
    boolean admits(Player player) {
        long now = level == null ? 0 : level.getGameTime();
        boolean again = player.getUUID().equals(pressedBy) && now - pressed >= 0 && now - pressed < 6;
        pressedBy = player.getUUID();
        pressed = now;
        if (again) return false;
        claim(player);
        if (owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2)) return true;
        player.displayClientMessage(Component.translatable("message.mio_icif.showcase.not_owner"), true);
        return false;
    }

    /** What a click with {@code held} puts into a bay: what one wears or works and fights with, and what is meant for the bay itself. Anything else is no business of it. */
    public boolean takes(ItemStack held) {
        if (held.getItem() instanceof ArmoryRemoteItem || held.is(Items.NAME_TAG) && held.has(DataComponents.CUSTOM_NAME)) return true;
        return ArmoryRules.isSummonable(held) && !(held.getItem() instanceof BlockItem) && (ArmoryRules.naturalSlot(held) != null || held.getMaxStackSize() == 1);
    }

    /** An empty hand at a bay: on with the suit, or back with it; and when it is on its way: stop. */
    void dress(ServerPlayer player) {
        Bay bay = bay();
        if (bay == null || !player.isAlive() || player.isSpectator()) return;
        mio_icif_armory armory = linkedArmory();
        Component said;
        if (ArmoryPieceEntity.halt(player, bay)) {
            if (armory != null) armory.halted();
            said = Component.translatable("message.mio_icif.cradle.halted");
        } else if (link == null) said = hasOwnOutfit() ? don(player, bay) : doff(player);
        else if (armory == null) said = Component.translatable("message.mio_icif.armory.missing");
        else if (!armory.isOwner(player)) said = Component.translatable("message.mio_icif.armory.not_owner");
        else if (armory.deployed(linkedSuit)) said = Component.translatable("message.mio_icif.hangar.out", armory.setName(linkedSuit));
        else said = armory.pieceCount(linkedSuit) > 0 ? armory.summon(player, linkedSuit).message() : ArmoryRemoteService.returnSuit(player, armory, linkedSuit);
        player.displayClientMessage(said, true);
    }

    // ------------------------------------------------------------------ 0.1.11.470 (BASTION): a magazine: a drum with the six suits of the Armory
    /** Ticks it leaves alone what a hand chose; blocks within which its owner is coming to it. */
    private static final int CHOSEN = 200;
    private static final double COMES = 5;
    /** Where the drum was (places) when it was told to turn, and when that was. */
    private float drumFrom;
    private long drumSince;
    private long chosen = Long.MIN_VALUE / 2;

    /** True for a magazine: it shows what an Armory has, and holds nothing itself. */
    public boolean isDrum() { return getBlockState().getBlock() instanceof CradleBlock c && c.drum(); }

    public int linkedSuit() { return linkedSuit; }
    @Nullable public GlobalPos link() { return link; }

    /** The place that is at the front, or between two ({@link Drum}). */
    public float drumAt(long now, float partial) { return Drum.at(drumFrom, linkedSuit, now - drumSince + partial); }
    /** 0.1.11.484: ticks until {@link #linkedSuit} is at the front. */
    public float drumLeft(long now, float partial) { return Drum.left(drumFrom, linkedSuit, now - drumSince + partial); }
    /** 0.1.11.486: when it was told to turn, from where, and to which place. */
    public long drumSince() { return drumSince; }
    public float drumFrom() { return drumFrom; }

    public boolean drumTurns(long now) { return Drum.turns(drumFrom, linkedSuit, now - drumSince); }

    /** The suit that somebody with his eye at {@code eye} means who points at {@code hit}. */
    public int drumPick(Vec3 eye, Vec3 hit) {
        Bay bay = bay();
        if (bay == null || level == null) return linkedSuit;
        double x = bay.feet().x - bay.x() * Kit.DRUM, z = bay.feet().z - bay.z() * Kit.DRUM;
        return Drum.pick(eye.x - x, eye.z - z, hit.x - eye.x, hit.z - eye.z, -bay.yaw(), drumAt(level.getGameTime(), 0));
    }

    /** A click on a magazine: the suit at the front goes on, or what one wears goes back to its place; any other suit turns to the front. */
    void drum(ServerPlayer player, Vec3 hit) {
        if (link == null && !find(player) || level == null || drumTurns(level.getGameTime())) return;
        int set = drumPick(player.getEyePosition(), hit);
        mio_icif_armory armory = linkedArmory();
        if (set == linkedSuit || armory == null) { dress(player); return; }
        Component why = armory.isBusy() ? Component.translatable("message.mio_icif.armory.busy")      // the suit of the place in front is on its way to or from it
            : armory.deployed(set) ? Component.translatable("message.mio_icif.hangar.out", armory.setName(set))
            : !free(armory, set) ? Component.translatable("message.mio_icif.magazine.elsewhere", armory.setName(set)) : null;
        if (why != null) { player.displayClientMessage(why, true); return; }
        chosen = level.getGameTime();
        turnTo(armory, set);
    }

    /** No other bay shows that suit. */
    private boolean free(mio_icif_armory armory, int set) { return armory.podFor(set) == null || armory.podFor(set) == this; }

    private void turnTo(mio_icif_armory armory, int set) {
        if (level == null || set == linkedSuit) return;
        long now = level.getGameTime();
        drumFrom = Mth.positiveModulo(drumAt(now, 0), (float) mio_icif_armory.SETS);
        drumSince = now;
        releasePod();
        linkedSuit = set;
        armory.registerPod(set, worldPosition);
        launchPod = true;
        refreshLink();
        changed(null);      // one hears it turn: client.bastion.BaseSound
    }

    /** The nearest Armory of {@code player} that it can reach. False: there is none. */
    boolean find(ServerPlayer player) {
        if (link != null || !(level instanceof ServerLevel world)) return link != null;
        mio_icif_armory best = House.armory(this);      // 0.1.11.483: the one it belongs to, as its gear walls and roofs do
        if (best == null || !best.isOwner(player)) {
            player.displayClientMessage(Component.translatable("message.mio_icif.magazine.none"), true);
            return false;
        }
        int set = 0;
        while (set < mio_icif_armory.SETS - 1 && (best.pieceCount(set) == 0 || !free(best, set))) set++;
        if (!free(best, set)) set = 0;
        connect(best, set);
        player.displayClientMessage(Component.translatable("message.mio_icif.magazine.linked"), true);
        changed(SoundEvents.ITEM_FRAME_ADD_ITEM);
        return true;
    }

    /** Its owner comes in a suit that hangs here: its place turns to the front, so that it only has to be taken off. */
    private void expects(ServerLevel world) {
        mio_icif_armory armory = linkedArmory();
        long now = world.getGameTime();
        Bay bay = bay();
        if (armory == null || bay == null || owner == null || now >= chosen && now - chosen < CHOSEN || drumTurns(now) || armory.isBusy()) return;
        ServerPlayer p = world.getServer().getPlayerList().getPlayer(owner);
        int lands = p == null ? -1 : lands(p, armory, bay);
        if (lands >= 0) {
            if (lands != linkedSuit) turnTo(armory, lands);
            return;
        }
        if (p == null || p.level() != world || p.distanceToSqr(bay.feet()) > COMES * COMES) {
            if (now % TENDS < 5) tends(armory);
            return;
        }
        int set = ArmoryRemoteService.ownPlace(p.getData(ArmoryRegistry.ORIGIN), link, p, ArmoryRemoteService.returnable(p));
        if (set >= 0 && set != linkedSuit && armory.pieceCount(set) == 0 && !armory.deployed(set) && free(armory, set)) turnTo(armory, set);
    }

    /** Ticks between two looks at who needs the front most; blocks at which a Wingman on its way home counts. */
    private static final int TENDS = 100;
    private static final double LANDS = 48;

    /** The place of a Wingman of this magazine that comes home, the nearest one; -1: none comes. */
    private int lands(ServerPlayer player, mio_icif_armory armory, Bay bay) {
        int set = -1;
        double near = LANDS * LANDS;
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w.state() != WingmanEntity.RETURNING || w.level() != level || w.loadedArmory((ServerLevel) level) != armory || !free(armory, w.set())) continue;
            double d = w.position().distanceToSqr(bay.feet());
            if (d < near) { near = d; set = w.set(); }
        }
        return set;
    }

    /** Nobody is here: the suit that gains most by it turns to the front, where it is charged and mended faster. In ticks of the service as it is without a bay. */
    private void tends(mio_icif_armory armory) {
        if (armory.maintenance().state() != ArmoryMaintenance.WORKING) return;
        int[] eta = armory.maintenance().suitEta();
        double[] work = new double[eta.length];
        for (int set = 0; set < eta.length; set++) {
            int boost = armory.serviceBoost(set);
            work[set] = !free(armory, set) || armory.pieceCount(set) == 0 || set != linkedSuit && boost > 1 ? -1 : Math.max(0, eta[set]) * (double) boost;
        }
        turnTo(armory, Drum.next(linkedSuit, armory.serviceFirst(), work, HangarRules.BOOST));
    }

    /** One takes it from the bay with one's own hands: it costs nothing, and no Armory has to know. */
    private Component don(ServerPlayer player, Bay bay) {
        if (!(level instanceof ServerLevel world)) return Component.translatable("message.mio_icif.armory.failed");
        List<ArmoryPiece> pieces = new ArrayList<>();
        for (ArmoryPiece p : ArmoryFlight.SEQUENCE) if (ArmoryRules.isSummonable(item(p)) && !ArmoryPieceEntity.bound(player, player.getItemBySlot(p.slot))) pieces.add(p);
        if (pieces.isEmpty()) return Component.translatable("message.mio_icif.showcase.empty");
        GlobalPos home = GlobalPos.of(world.dimension(), worldPosition);
        var sent = ArmoryDispatch.send(player, player, pieces, new ArmoryDispatch.Origin(this::takePiece, this::storePiece, home, 0, launchTop(), null, this));
        if (sent.pieces() == 0) return Component.translatable("message.mio_icif.armory.failed");
        player.setData(ArmoryRegistry.ORIGIN, ArmoryOrigin.of(home));      // the remote sends it back to here
        return Component.translatable("message.mio_icif.cradle.on", sent.pieces());
    }

    private Component doff(ServerPlayer player) {
        List<ArmoryPiece> worn = ArmoryRemoteService.returnable(player);
        if (worn.isEmpty() || level == null) return Component.translatable("message.mio_icif.cradle.empty");
        int n = ArmoryPieceEntity.burstPurge(player, worn, GlobalPos.of(level.dimension(), worldPosition), -1, this::storePiece);
        player.setData(ArmoryRegistry.ORIGIN, ArmoryOrigin.NONE);
        return Component.translatable("message.mio_icif.cradle.off", n);
    }

    private void useRemote(Player player, ItemStack remote) {
        GlobalPos target = remote.get(ArmoryComponents.TARGET.get());
        // 0.1.11.445: a stranger could link another player's pod, or put a pod of their own into the way of another player's suit
        if (owner != null && !owner.equals(player.getUUID()) && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.translatable("message.mio_icif.showcase.not_owner"), true);
            return;
        }
        if (player.isShiftKeyDown() || target == null) {
            if (link != null) {
                releasePod();
                link = null;
                own = true;
                player.displayClientMessage(Component.translatable("message.mio_icif.showcase.unlinked"), true);
                changed(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            }
            return;
        }
        // 0.1.11.292: only an Armory nearby (same dimension, 16 blocks) may link; the pod becomes the launch point of that suit
        boolean same = level != null && target.dimension().equals(level.dimension());
        int range = bay() != null ? Net.REACH : ShowcasePodRules.POD_RANGE;      // 0.1.11.483: a bay is a part of a base, and a base is larger than a room
        if (!same || target.pos().distSqr(worldPosition) > (double) range * range) {
            player.displayClientMessage(Component.translatable("message.mio_icif.showcase.too_far", range), true);
            return;
        }
        if (level.getBlockEntity(target.pos()) instanceof mio_icif_armory other && !other.isOwner(player)) {
            player.displayClientMessage(Component.translatable("message.mio_icif.armory.owned", other.ownerName()), true);
            return;
        }
        releasePod();
        if (target.equals(link)) linkedSuit = isDrum() ? linkedSuit : (linkedSuit + 1) % mio_icif_armory.SETS;
        else { link = target; linkedSuit = 0; }
        own = false;
        drumFrom = linkedSuit;
        mio_icif_armory armory = linkedArmory();
        if (armory != null) {
            armory.registerPod(linkedSuit, worldPosition);
            launchPod = true;
        }
        refreshLink();
        player.displayClientMessage(Component.translatable("message.mio_icif.showcase.linked", label), true);
        changed(SoundEvents.ITEM_FRAME_ADD_ITEM);
    }

    /** Body position an item goes to on the mannequin. */
    static ArmoryPiece pieceFor(ItemStack stack) {
        Equipable equipable = Equipable.get(stack);
        EquipmentSlot slot = ArmoryRules.naturalSlot(stack);
        if (equipable != null) slot = equipable.getEquipmentSlot();
        if (slot != null && slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) return ArmoryPiece.of(slot);
        return slot == EquipmentSlot.OFFHAND ? ArmoryPiece.OFFHAND : ArmoryPiece.MAINHAND;
    }

    private void changed(@Nullable SoundEvent sound) {
        if (level != null && sound != null) level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.8F, 1.0F);
        if (link == null) for (int i = 0; i < SLOTS; i++) display.set(i, items.get(i).copy());
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ------------------------------------------------------------------ linked mirror
    public static void serverTick(Level level, BlockPos pos, BlockState state, ArmorShowcaseBlockEntity showcase) {
        if (!showcase.grown) {
            showcase.grown = true;
            ArmorShowcaseBlock.growUpper(level, pos, state);
        }
        long phase = Math.floorMod(pos.asLong(), 20);
        // 0.1.11.470: a bay is looked at while its suit goes on, so it must not show what has left a moment ago
        int every = state.getBlock() instanceof CradleBlock || state.getBlock() instanceof BayBlock ? 5 : 20;
        if (showcase.link != null && level.getGameTime() % every == phase % every) {
            showcase.refreshLink();
            if (every == 5 && level instanceof ServerLevel world && showcase.isDrum()) showcase.expects(world);
        }
        if (every == 5 && level instanceof ServerLevel world) {
            if (level.getGameTime() % 40 == phase) showcase.joins();
            if (level.getGameTime() % 5 == phase % 5) showcase.looks(world);
        }
        // 0.1.8.0: dock chain scan (every 2 s) and the contactless charger (every 1 s), spread over ticks
        if (level.getGameTime() % DOCK_SCAN == Math.floorMod(pos.asLong(), DOCK_SCAN)) showcase.scanDock();
        if (level.getGameTime() % 20 == (phase + 10) % 20 && level instanceof ServerLevel world) showcase.chargeOutfit(world);
    }

    /** Copies the linked suit (if its Armory is loaded) and syncs when it changed. */
    void refreshLink() {
        if (link == null || !(level instanceof ServerLevel here)) return;
        ServerLevel home = here.getServer().getLevel(link.dimension());
        boolean changed = false;
        if (home != null && home.isLoaded(link.pos()) && home.getBlockEntity(link.pos()) instanceof mio_icif_armory armory) {
            // 0.1.11.445: worlds from before did not save this link on the side of the Armory: what both had agreed on holds
            if (launchPod && link.dimension().equals(here.dimension()) && armory.podOf(linkedSuit) == null && (owner == null || owner.equals(armory.owner())))
                armory.registerPod(linkedSuit, worldPosition);
            // 0.1.11.292: another pod took this suit: this one unlinks
            if (launchPod && !worldPosition.equals(armory.podOf(linkedSuit))) {
                launchPod = false;
                link = null;
                label = "";
                changed(null);
                return;
            }
            // 0.1.11.296: a suit that only charged is kept quietly; it is sent when its charge lights change (the Armory
            // charges all six pieces, and the pod sent all six whole stacks to every player near it each second)
            int ledsBefore = chargeLeds();
            boolean charged = false;
            for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
                ItemStack now = armory.piece(linkedSuit, piece);
                ItemStack shown = display.get(piece.column());
                if (!ItemStack.matches(now, shown)) {
                    if (ArmoryItemEnergy.sameButCharge(now, shown)) charged = true;
                    else changed = true;
                    display.set(piece.column(), now.copy());
                }
            }
            if (charged && !changed) {
                if (chargeLeds() != ledsBefore) changed = true;
                else setChanged();
            }
            String name = armory.setName(linkedSuit);
            if (!name.equals(label)) { label = name; changed = true; }
        }
        if (changed) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** 0.1.11.296: the charge lights of the base (as the renderer draws them: the average of the armour pieces). */
    private int chargeLeds() {
        float charge = 0;
        int charged = 0;
        for (ArmoryPiece piece : ArmoryPiece.COLUMNS) {
            ItemStack stack = display.get(piece.column());
            if (stack.isEmpty() || piece.slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            float f = ArmoryItemEnergy.fraction(stack);
            if (f >= 0) { charge += f; charged++; }
        }
        return ShowcasePodRules.leds(charged == 0 ? -1F : charge / charged);
    }

    void dropContents() {
        if (level == null) return;
        for (ItemStack stack : items) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack.copy());
        items.replaceAll(s -> ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ persistence & sync
    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.beside(tag -> tag.put("Items", writeList(items, s.registries())),
            tag -> { if (tag.contains("Items")) readList(tag.getList("Items", 10), items, s.registries()); });
        owner = s.opt("Owner", owner);
        launchPod = s.io("LaunchPod", launchPod);
        own = s.opt("Own", own, false);
        s.beside(tag -> {
            tag.put("Display", writeList(link == null ? items : display, s.registries()));
            if (link != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, link).result().ifPresent(t -> tag.put("Link", t));
        }, tag -> {
            readList(tag.getList("Display", 10), display, s.registries());
            link = tag.contains("Link") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Link")).result().orElse(null) : null;
        }, StateIO.SYNC);
        rotation = s.io("Rotation", rotation, StateIO.SYNC) & 7;
        linkedSuit = Math.floorMod(s.io("Suit", linkedSuit, StateIO.SYNC), mio_icif_armory.SETS);
        drumFrom = s.opt("DrumFrom", drumFrom, 0F, StateIO.SYNC);
        drumSince = s.opt("DrumSince", drumSince, 0L, StateIO.SYNC);
        if (s.loading() && isDrum()) Ear.news(this);
        label = s.io("Label", label, StateIO.SYNC);
        customName = s.io("ProjectorName", customName, StateIO.SYNC);
        dockIndex = Math.clamp(s.io("DockIndex", dockIndex, StateIO.SYNC), 0, MAX_CHAIN);
        physical = s.io("Physical", physical, StateIO.SYNC);
        if (s.loading() && link == null) label = "";
        Berthing.Task was = task;
        task = s.opt("Task", task, Berthing.Task.NONE, StateIO.SYNC);
        if (s.loading() && level != null && level.isClientSide && was != task) {
            long now = level.getGameTime();
            dockFrom = Dock.at(dockFrom, was, now - taskSince);
            taskSince = now;
        }
    }

    private static ListTag writeList(List<ItemStack> list, HolderLookup.Provider registries) {
        ListTag out = new ListTag();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = new CompoundTag();
            entry.putByte("Slot", (byte) i);
            if (!list.get(i).isEmpty()) entry.put("Item", list.get(i).save(registries));
            out.add(entry);
        }
        return out;
    }

    private static void readList(ListTag in, NonNullList<ItemStack> list, HolderLookup.Provider registries) {
        list.replaceAll(s -> ItemStack.EMPTY);
        for (int i = 0; i < in.size(); i++) {
            CompoundTag entry = in.getCompound(i);
            int slot = entry.getByte("Slot");
            if (slot >= 0 && slot < list.size() && entry.contains("Item"))
                list.set(slot, ItemStack.parse(registries, entry.getCompound("Item")).orElse(ItemStack.EMPTY));
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
