package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.util.StackNbt;

import com.miophas.singularity_iteration.core.prefab.blockentity.PersistentBlockEntity;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Holds the showcase's own outfit, or mirrors a suit stored in a linked Armory.
 * Items are kept in {@link ArmoryPiece#COLUMNS} order (helmet ... off hand).
 */
@SuppressWarnings("null")
public class ArmorShowcaseBlockEntity extends PersistentBlockEntity {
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
    @Nullable private java.util.UUID owner;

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
        if (!launchPod || level == null || level.isClientSide()) return;
        mio_icif_armory armory = linkedArmory();
        if (armory != null) armory.releasePod(worldPosition);
        launchPod = false;
        setChanged();
    }

    /** 0.1.10.31 (A-3): switches between the hologram and the physical display. */
    void toggleDisplay(Player player) {
        physical = !physical;
        player.sendOverlayMessage(Component.translatable(physical ? "message.siteration.projector.mode_physical"
            : "message.siteration.projector.mode_hologram"));
        changed(physical ? SoundEvents.PISTON_EXTEND : SoundEvents.BEACON_ACTIVATE);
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
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Map<BlockPos, Integer> seen = new java.util.HashMap<>();
        queue.add(worldPosition);
        seen.put(worldPosition, 1);
        search:
        while (!queue.isEmpty()) {
            BlockPos at = queue.poll();
            int d = seen.get(at);
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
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
        boolean changedState = !java.util.Objects.equals(found, dockedArmory) || index != dockIndex;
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
        com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage source = null;
        BlockEntity below = world.getBlockEntity(worldPosition.below());
        if (below instanceof com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity storage
                && storage.getEnergyStorage().getAmount() > 0) source = storage.getEnergyStorageInternal();
        else if (dockedArmory != null && world.getBlockEntity(dockedArmory) instanceof mio_icif_armory armory && armory.storedEnergy() > 0)
            source = armory.getEnergyStorageInternal();
        if (source == null) return;
        var api = com.miophas.singularity_iteration.core.api.MioIcifAPI.instance().getItemAPI();
        boolean any = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) continue;
            long can = charge(api, stack, CHARGE_PER_PIECE, true);
            if (can <= 0) continue;
            var payment = source.scexReserveInternal(can);
            if (payment == null) break;
            long got = charge(api, stack, can, false);
            if (got == can) payment.commit();
            else {
                payment.cancel();
                if (got > 0) {
                    var exact = source.scexReserveInternal(got);
                    if (exact != null) exact.commit();
                }
            }
            any |= got > 0;
        }
        if (any) changed(null);
    }

    private static long charge(com.miophas.singularity_iteration.core.api.item.IItemAPI api, ItemStack stack, long amount, boolean simulate) {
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
    public net.minecraft.world.phys.Vec3 launchTop() {
        // 0.1.11.292: the iris in the top cap of the pod
        return net.minecraft.world.phys.Vec3.atCenterOf(worldPosition).add(0, 1.55, 0);
    }

    /** Server: takes the piece off the mannequin (to fly it to a player). */
    public ItemStack takePiece(ArmoryPiece piece) {
        if (link != null) return ItemStack.EMPTY;
        ItemStack stack = items.get(piece.column());
        if (stack.isEmpty()) return ItemStack.EMPTY;
        items.set(piece.column(), ItemStack.EMPTY);
        changed(null);
        return stack;
    }

    /** Server: puts a piece onto the mannequin (a suit flown in exchange). Returns what did not fit. */
    public ItemStack storePiece(ArmoryPiece preferred, ItemStack stack) {
        if (stack.isEmpty() || link != null) return stack;
        ArmoryPiece piece = items.get(preferred.column()).isEmpty() ? preferred : pieceFor(stack);
        if (!items.get(piece.column()).isEmpty()) return stack;
        items.set(piece.column(), stack.copyWithCount(1));
        ItemStack rest = stack.copy();
        rest.shrink(1);
        changed(SoundEvents.ARMOR_EQUIP_NETHERITE.value());
        return rest;
    }

    // ------------------------------------------------------------------ interaction
    boolean useItem(Player player, InteractionHand hand, ItemStack held) {
        if (held.getItem() instanceof ArmoryRemoteItem) {
            useRemote(player, held);
            return true;
        }
        // 0.1.8.0: a named name tag names the projector (individual naming)
        if (held.is(net.minecraft.world.item.Items.NAME_TAG) && held.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
            String name = held.getHoverName().getString().strip();
            if (name.length() > NAME_LENGTH) name = name.substring(0, NAME_LENGTH);
            customName = name;
            if (!player.getAbilities().instabuild) held.shrink(1);
            player.sendOverlayMessage(Component.translatable("message.siteration.projector.named", name));
            changed(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
            return true;
        }
        if (link != null) {
            player.sendOverlayMessage(Component.translatable("message.siteration.showcase.linked_busy"));
            return true;
        }
        ArmoryPiece piece = pieceFor(held);
        ItemStack previous = items.get(piece.column());
        items.set(piece.column(), held.copyWithCount(1));
        held.shrink(1);
        if (!previous.isEmpty() && !player.getInventory().add(previous)) player.drop(previous, false);
        changed(SoundEvents.ARMOR_EQUIP_IRON.value());
        return true;
    }

    /** Takes the first player who places or uses the showcase by hand as its owner (those uses pass claim protection). */
    void claim(Player player) {
        if (owner != null || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        owner = player.getUUID();
        setChanged();
    }

    @Nullable public java.util.UUID owner() { return owner; }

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
            changed(SoundEvents.ARMOR_EQUIP_NETHERITE.value());
            return;
        }
        rotation = (rotation + 1) & 7;
        changed(SoundEvents.ITEM_FRAME_ROTATE_ITEM);
    }

    private void useRemote(Player player, ItemStack remote) {
        GlobalPos target = remote.get(ArmoryComponents.TARGET.get());
        if (player.isShiftKeyDown() || target == null) {
            if (link != null) {
                releasePod();
                link = null;
                player.sendOverlayMessage(Component.translatable("message.siteration.showcase.unlinked"));
                changed(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
            }
            return;
        }
        // 0.1.11.292: only an Armory nearby (same dimension, 16 blocks) may link; the pod becomes the launch point of that suit
        boolean same = level != null && target.dimension().equals(level.dimension());
        if (!ShowcasePodRules.inRange(same, same ? target.pos().distSqr(worldPosition) : Double.MAX_VALUE)) {
            player.sendOverlayMessage(Component.translatable("message.siteration.showcase.too_far", ShowcasePodRules.POD_RANGE));
            return;
        }
        releasePod();
        if (target.equals(link)) linkedSuit = (linkedSuit + 1) % mio_icif_armory.SETS;
        else { link = target; linkedSuit = 0; }
        mio_icif_armory armory = linkedArmory();
        if (armory != null) {
            armory.registerPod(linkedSuit, worldPosition);
            launchPod = true;
        }
        refreshLink();
        player.sendOverlayMessage(Component.translatable("message.siteration.showcase.linked", label));
        changed(SoundEvents.ITEM_FRAME_ADD_ITEM);
    }

    /** Body position an item goes to on the mannequin. */
    static ArmoryPiece pieceFor(ItemStack stack) {
        Equippable equipable = stack.get(DataComponents.EQUIPPABLE);
        EquipmentSlot slot = ArmoryRules.naturalSlot(stack);
        if (equipable != null) slot = equipable.slot();
        if (slot != null && slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) return ArmoryPiece.of(slot);
        return slot == EquipmentSlot.OFFHAND ? ArmoryPiece.OFFHAND : ArmoryPiece.MAINHAND;
    }

    private void changed(@Nullable net.minecraft.sounds.SoundEvent sound) {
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
        if (showcase.link != null && level.getGameTime() % 20 == phase) showcase.refreshLink();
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
            if (stack.isEmpty() || piece.slot.getType() != net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR) continue;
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
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Items", writeList(items, registries));
        if (owner != null) tag.store("Owner", net.minecraft.core.UUIDUtil.CODEC, owner);
        tag.putBoolean("LaunchPod", launchPod);
        writeShared(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Items")) readList(tag.getListOrEmpty("Items"), items, registries);
        owner = tag.read("Owner", net.minecraft.core.UUIDUtil.CODEC).isPresent() ? tag.read("Owner", net.minecraft.core.UUIDUtil.CODEC).orElseThrow() : null;
        launchPod = tag.getBooleanOr("LaunchPod", false);
        readShared(tag, registries);
    }

    private void writeShared(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Display", writeList(link == null ? items : display, registries));
        tag.putInt("Rotation", rotation);
        tag.putInt("Suit", linkedSuit);
        tag.putString("Label", label);
        tag.putString("ProjectorName", customName);
        tag.putInt("DockIndex", dockIndex);
        tag.putBoolean("Physical", physical);
        if (link != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, link).result().ifPresent(t -> tag.put("Link", t));
    }

    private void readShared(CompoundTag tag, HolderLookup.Provider registries) {
        readList(tag.getListOrEmpty("Display"), display, registries);
        rotation = tag.getIntOr("Rotation", 0) & 7;
        linkedSuit = Math.floorMod(tag.getIntOr("Suit", 0), mio_icif_armory.SETS);
        label = tag.getStringOr("Label", "");
        customName = tag.getStringOr("ProjectorName", "");
        dockIndex = Math.max(0, Math.min(MAX_CHAIN, tag.getIntOr("DockIndex", 0)));
        physical = tag.getBooleanOr("Physical", false);
        link = tag.contains("Link") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Link")).result().orElse(null) : null;
        if (link == null) label = "";
    }

    private static net.minecraft.nbt.ListTag writeList(List<ItemStack> list, HolderLookup.Provider registries) {
        net.minecraft.nbt.ListTag out = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = new CompoundTag();
            entry.putByte("Slot", (byte) i);
            if (!list.get(i).isEmpty()) entry.put("Item", StackNbt.save(list.get(i), registries));
            out.add(entry);
        }
        return out;
    }

    private static void readList(net.minecraft.nbt.ListTag in, NonNullList<ItemStack> list, HolderLookup.Provider registries) {
        list.replaceAll(s -> ItemStack.EMPTY);
        for (int i = 0; i < in.size(); i++) {
            CompoundTag entry = in.getCompoundOrEmpty(i);
            int slot = entry.getByteOr("Slot", (byte) 0);
            if (slot >= 0 && slot < list.size() && entry.contains("Item"))
                list.set(slot, StackNbt.parse(registries, entry.getCompoundOrEmpty("Item")).orElse(ItemStack.EMPTY));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        writeShared(tag, registries);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readShared(tag, registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.world.level.storage.ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        releasePod();
        dropContents();
        super.preRemoveSideEffects(pos, state);
    }

}
