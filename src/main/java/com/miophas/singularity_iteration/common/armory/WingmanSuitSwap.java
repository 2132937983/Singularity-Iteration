// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import java.util.Arrays;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** The suit swap (0.1.11.422, out of WingmanEntity): the Wingman's pieces fly onto its owner, the owner's old ones back onto it. The pieces in flight are saved with the Wingman. */
public final class WingmanSuitSwap {
    private final WingmanEntity self;

    WingmanSuitSwap(WingmanEntity self) { this.self = self; }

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
    byte swapPhase = SWAP_NONE;
    private int swapWait;
    final ItemStack[] swapOut = emptyPieces(), swapIn = emptyPieces();
    private final boolean[] swapTake = new boolean[ArmoryPiece.VALUES.length];

    private static ItemStack[] emptyPieces() {
        ItemStack[] a = new ItemStack[ArmoryPiece.VALUES.length];
        Arrays.fill(a, ItemStack.EMPTY);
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
        if (self.state() != WingmanEntity.ACTIVE || self.homeward.secured) return "message.mio_icif.wingman.swap.busy";
        if (swapPhase != SWAP_NONE) return "message.mio_icif.wingman.swap.busy";
        if (player.level() != self.level()) return "message.mio_icif.wingman.swap.far";
        self.duty.clearOrder();
        self.duty.deathGuard = false;
        self.target = null;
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
            && EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** Where the Wingman stands for the swap: in front of the owner, at the owner's height, facing them. */
    private static Vec3 swapPlace(ServerPlayer player) {
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        return player.position().add(look.scale(1.8)).add(0, 0.05, 0);
    }

    void tickSwap(@Nullable ServerPlayer player, boolean ownerHere) {
        if (swapPhase == SWAP_RESUME) { flushSwap(); return; }
        if (player != null) self.gaze.face(player.getEyePosition());
        switch (swapPhase) {
            case SWAP_APPROACH -> {
                if (!ownerHere || ++swapWait > SWAP_APPROACH_TICKS) { cancelSwap(player); return; }
                Vec3 place = swapPlace(player);
                double d = self.position().distanceTo(place);
                if (d > 0.7) {
                    self.helm.steer(place, Math.max(WingmanHelm.COMBAT, self.formation.ownerVelocity.length() + 0.6), player);
                    self.gaze.face(player.getEyePosition());
                    return;
                }
                self.setDeltaMovement(Vec3.ZERO);
                beginSwap(player);
            }
            case SWAP_TO_OWNER -> {
                self.setDeltaMovement(self.getDeltaMovement().scale(0.5));
                if (--swapWait > 0) return;
                if (!ownerHere || player.distanceTo(self) > SWAP_REACH) { cancelSwap(player); return; }
                suitOwner(player);
            }
            case SWAP_TO_WINGMAN -> {
                self.setDeltaMovement(self.getDeltaMovement().scale(0.5));
                if (--swapWait > 0) return;
                standUp(player);
            }
            default -> swapPhase = SWAP_NONE;
        }
    }

    /** The Wingman's pieces come off and fly to the owner. */
    private void beginSwap(ServerPlayer player) {
        ServerLevel level = (ServerLevel) self.level();
        int longest = 1;
        boolean any = false;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            ItemStack mine = self.getItemBySlot(p.slot), theirs = player.getItemBySlot(p.slot);
            swapTake[i] = (swapOnly == null || p == swapOnly) && !bound(theirs, player) && (!mine.isEmpty() || givesToWingman(theirs, p));
            if (!swapTake[i]) continue;
            any = true;
            self.setItemSlot(p.slot, ItemStack.EMPTY);      // 0.1.11.450: first: its service is written on the piece as it comes off
            swapOut[i] = mine.copy();
            if (swapOut[i].isEmpty()) continue;
            Vec3 from = ArmoryFlight.dockPoint(self, 1.0F, p), to = ArmoryFlight.dockPoint(player, 1.0F, p);
            ArmoryPieceEntity echo = ArmoryPieceEntity.echo(level, self, swapOut[i].copy(), p, from, to);
            level.addFreshEntity(echo);
            longest = Math.max(longest, ArmoryFlight.PURGE_TICKS + ArmoryFlight.returnTicksFor(ArmoryFlight.length(from, to)));
        }
        if (!any) { cancelSwap(player); return; }
        self.sound(mio_icif_sounds.ARMORY_UNLOCK.get(), 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, self.getX(), self.getY() + 1.0, self.getZ(), 14, 0.3, 0.5, 0.3, 0.08);
        swapPhase = SWAP_TO_OWNER;
        swapWait = longest;
    }

    /**
     * 0.1.11.55 (P3): a new Wingman takes the owner's ejected pieces: they fly from the owner's body to it, and it stands
     * up in them when they arrive ({@link #standUp}); it holds them meanwhile (saved with it).
     */
    void receiveSuit(ServerPlayer player, ItemStack[] items) {
        ServerLevel level = (ServerLevel) self.level();
        int longest = 1;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            if (items[i].isEmpty()) continue;
            swapIn[i] = items[i];
            swapTake[i] = true;
            Vec3 from = ArmoryFlight.dockPoint(player, 1.0F, p), to = ArmoryFlight.dockPoint(self, 1.0F, p);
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
        ServerLevel level = (ServerLevel) self.level();
        int longest = 1;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            if (!swapTake[i]) continue;
            ItemStack theirs = player.getItemBySlot(p.slot);
            if (bound(theirs, player)) {   // bound since the start: this slot stays as it is, the piece goes back to the suit
                swapIn[i] = swapOut[i];
                swapOut[i] = ItemStack.EMPTY;
                continue;
            }
            ArmoryPieceEntity.equipSilently(player, p.slot, swapOut[i]);
            ArmoryPieceEntity.shut(player);
            // 0.1.11.466: the two suits change their places too: the Wingman brings this one home to where it set out from
            ArmoryOrigin origin = player.getData(ArmoryRegistry.ORIGIN);
            HomeLedger.Home place = origin.home(origin.armory().orElse(null), p, theirs);
            if (place != null) {
                origin = origin.gone(p, theirs);
                if (!swapOut[i].isEmpty()) origin = origin.came(place.at(), place.set(), swapOut[i]);      // 0.1.11.469 (KINESIS): nothing has no place
                player.setData(ArmoryRegistry.ORIGIN, origin);
            }
            swapOut[i] = ItemStack.EMPTY;
            if (theirs.isEmpty()) continue;
            if (givesToWingman(theirs, p)) {
                swapIn[i] = theirs;
                Vec3 from = ArmoryFlight.dockPoint(player, 1.0F, p), to = ArmoryFlight.dockPoint(self, 1.0F, p);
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
        WingmanCallouts.say(self, WingmanCallouts.Kind.SUITED);
        swapPhase = SWAP_TO_WINGMAN;
        swapWait = longest;
    }

    /** The owner's old pieces arrive: the Wingman stands up in them (or flies home / is dismissed with too few). */
    private void standUp(@Nullable ServerPlayer player) {
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            if (swapIn[i].isEmpty()) continue;
            if (self.getItemBySlot(p.slot).isEmpty()) self.setItemSlot(p.slot, swapIn[i]);
            else self.spawnAtLocation(swapIn[i]);
            swapIn[i] = ItemStack.EMPTY;
        }
        swapPhase = SWAP_NONE;
        swapOnly = null;
        Arrays.fill(swapTake, false);
        self.sound(mio_icif_sounds.ARMORY_SEAL.get(), 0.9F, 1.1F);
        int armour = 0;
        boolean anything = false;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            if (self.getItemBySlot(p.slot).isEmpty()) continue;
            anything = true;
            if (p.isArmor()) armour++;
        }
        if (!anything) {
            // nothing to fly in: dismissed, its sortie closes (the suit is on the owner)
            if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.swap.dismissed", self.getName()), false);
            self.homeward.secure();
            self.discard();
            return;
        }
        if (armour < 2) {
            self.homeward.startReturn(WingmanReason.ORDERED, Component.translatable("message.mio_icif.wingman.swap.home", self.getName()));
            return;
        }
        WingmanCallouts.say(self, ejected ? WingmanCallouts.Kind.EJECTED : WingmanCallouts.Kind.REJOINED);
        ejected = false;
    }

    /** Ends a swap before the owner was suited up: the pieces go back on the Wingman. */
    private void cancelSwap(@Nullable ServerPlayer player) {
        flushSwap();
        if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.wingman.swap.far", self.getName()), true);
    }

    /** Puts every held swap piece back on the Wingman (into an empty slot), else home or on the ground. */
    void flushSwap() {
        mio_icif_armory home = self.level() instanceof ServerLevel world ? self.loadedArmory(world) : null;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            int i = p.ordinal();
            for (ItemStack[] held : new ItemStack[][]{swapOut, swapIn}) {
                ItemStack stack = held[i];
                if (stack.isEmpty()) continue;
                held[i] = ItemStack.EMPTY;
                if (self.getItemBySlot(p.slot).isEmpty()) { self.setItemSlot(p.slot, stack); continue; }
                ItemStack rest = home != null ? home.store(self.set, p, stack) : stack;
                if (!rest.isEmpty()) self.spawnAtLocation(rest);
            }
        }
        Arrays.fill(swapTake, false);
        swapPhase = SWAP_NONE;
        swapWait = 0;
        swapOnly = null;
    }

    /** True from the call to the end of a swap. */
    boolean running() { return swapPhase != SWAP_NONE; }

    /** 0.1.11.54: the pieces in flight; they go back to the suit on the first tick after a load. */
    void save(CompoundTag tag) {
        if (!running()) return;
        tag.put("SwapOut", pieces(swapOut));
        tag.put("SwapIn", pieces(swapIn));
    }

    private ListTag pieces(ItemStack[] held) {
        ListTag list = new ListTag();
        for (ItemStack s : held) list.add(s.isEmpty() ? new CompoundTag() : s.save(self.registryAccess()));
        return list;
    }

    void load(CompoundTag tag) {
        if (!tag.contains("SwapOut")) return;
        load(tag.getList("SwapOut", Tag.TAG_COMPOUND), swapOut);
        load(tag.getList("SwapIn", Tag.TAG_COMPOUND), swapIn);
        swapPhase = SWAP_RESUME;
    }

    private void load(ListTag list, ItemStack[] held) {
        for (int i = 0; i < held.length; i++) held[i] = i < list.size() ? ItemStack.parseOptional(self.registryAccess(), list.getCompound(i)) : ItemStack.EMPTY;
    }
}
