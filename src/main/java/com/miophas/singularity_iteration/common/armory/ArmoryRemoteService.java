package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import com.miophas.singularity_iteration.common.item.armor.ArmorFeatureSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import java.util.Comparator;
import net.minecraft.server.level.TicketType;

/**
 * Server side of the Armory section of the Equipment Console.
 *
 * <p>The Armory Remote is an accessory: worn in a Curios charm / belt slot (or simply carried),
 * it links the player to their Armory. The console then lists the Armory's suits <i>and</i> every
 * Armor Showcase of the network - showcases with their own outfit near the player or near the
 * Armory - and summons any of them: the pieces fly in, and the suit the player was wearing
 * bursts off and flies to where the new one came from (an Armory suit slot, or the showcase
 * mannequin - a two-way exchange). A "return" action sends the worn suit home.
 */
public final class ArmoryRemoteService {
    private ArmoryRemoteService() {}

    public static final int REQUEST = 0, SUMMON = 1, SHOWCASE = 2, RETURN = 3;
    /**
     * Wingman actions (0.1.8.0). {@code WINGMAN_DEPLOY}: index = set.
     * 5 was the squad mode until 0.1.11.426. {@code WINGMAN_RECALL}: index = row of
     * the Wingman list, or {@link #ALL} for all.
     */
    public static final int WINGMAN_DEPLOY = 4, WINGMAN_RECALL = 6, ALL = 255;
    /** Remote equip onto a companion (0.1.8.0, {@link CompanionEquip}). index = set. */
    public static final int COMPANION_EQUIP = 7;
    /** 0.1.11.39: recall one Wingman; index = its entity id ({@link WingmanService.View#entityId()}). */
    public static final int WINGMAN_RECALL_ID = 8;
    /** 0.1.11.57 (P5): call one piece ({@code index}: the {@link ArmoryPiece} ordinal), see {@link ArmoryPieceCall}. */
    public static final int PIECE_CALL = 9;
    /** 0.1.11.311 (audit P5): the reinforcement switch of suit {@code index}. */
    public static final int REINFORCE = 10;
    /** 0.1.11.466: added to the index of {@link #SUMMON}: the suits that can fly follow it as Wingmen. */
    public static final int SQUAD = 0x100;
    /**
     * Default ranges: showcases this close to the player, or to the paired Armory, belong to the
     * network. The live values come from {@code SiTuningValues.ARMORY_*_RANGE}
     * (datapack file {@code si_tuning/armory.json}).
     */
    public static final int PLAYER_RANGE = 24, ARMORY_RANGE = 16;

    /** A showcase entry of the console list. */
    public record ShowcaseView(BlockPos pos, String label, List<ItemStack> items) { }

    // ------------------------------------------------------------------ the remote accessory
    /** The paired remote the player wears (Curios first) or carries; empty when none. */
    public static ItemStack findRemote(Player player) {
        for (ItemStack stack : ArmorFeatureSlots.accessoryStacks(player)) if (paired(stack)) return stack;
        for (ItemStack stack : player.getInventory().items) if (paired(stack)) return stack;
        if (paired(player.getOffhandItem())) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    /** Any remote, paired or not (for the console's hints). */
    public static boolean hasRemote(Player player) {
        for (ItemStack stack : ArmorFeatureSlots.accessoryStacks(player)) if (stack.getItem() instanceof ArmoryRemoteItem) return true;
        for (ItemStack stack : player.getInventory().items) if (stack.getItem() instanceof ArmoryRemoteItem) return true;
        return player.getOffhandItem().getItem() instanceof ArmoryRemoteItem;
    }

    private static boolean paired(ItemStack stack) {
        return stack.getItem() instanceof ArmoryRemoteItem && stack.get(ArmoryComponents.TARGET.get()) != null;
    }

    @Nullable
    public static GlobalPos target(Player player) {
        ItemStack remote = findRemote(player);
        return remote.isEmpty() ? null : remote.get(ArmoryComponents.TARGET.get());
    }

    @Nullable
    static mio_icif_armory armory(ServerPlayer player, @Nullable GlobalPos target) {
        if (target == null) return null;
        ServerLevel level = player.server.getLevel(target.dimension());
        if (level == null || !level.isInWorldBounds(target.pos())) return null;
        // A remote Armory may sit in an unloaded chunk: reading it loads the chunk synchronously.
        // Every console packet reaches this lookup, so a client could spam blocking chunk loads.
        // Allow one forced load per player per LOAD_COOLDOWN ticks; loaded chunks are always free.
        if (!level.hasChunk(target.pos().getX() >> 4, target.pos().getZ() >> 4)) {
            long now = player.server.getTickCount();
            if (!FORCED_LOAD.take(player, now)) return null;
        }
        mio_icif_armory found = level.getBlockEntity(target.pos()) instanceof mio_icif_armory a ? a : null;
        // 0.1.10.19: keep the chunk loaded while the console uses it. A synchronous load only gets the
        // one-tick vanilla ticket, so the chunk unloaded again at once; the console refreshes every 20
        // ticks, so every click came inside the forced-load cooldown and found no Armory ("missing").
        // That broke every Armory in another dimension (a Galacticraft space station, for example) or in
        // an unloaded chunk. Each lookup renews the ticket; it expires REMOTE_TICKET_TICKS after the last.
        // 0.1.11.445: one step more, so that the chunk ticks: an Armory pays for a call only while it does. Without that, every call
        // from beyond the simulation distance ended with "not enough energy". The new ticket counts at once, not from the next tick.
        if (found != null) {
            var chunk = new ChunkPos(target.pos());
            level.getChunkSource().addRegionTicket(REMOTE_TICKET, chunk, 1, chunk);
            if (!level.shouldTickBlocksAt(chunk.toLong())) level.getChunkSource().pollTask();
        }
        return found;
    }

    /** Ticks between two forced chunk loads for one player's remote Armory lookups. */
    static final int LOAD_COOLDOWN = 20;
    /** 0.1.10.19: ticks a remote Armory's chunk stays loaded after the last console lookup (30 s). */
    static final int REMOTE_TICKET_TICKS = 600;
    /** 0.1.10.19: the chunk ticket of a remote Armory (0.1.11.445: its blocks tick; renewed by every lookup). */
    static final TicketType<ChunkPos> REMOTE_TICKET =
        TicketType.create("mio_icif_armory_remote",
            Comparator.comparingLong(ChunkPos::toLong), REMOTE_TICKET_TICKS);
    /** Server thread only (packet handlers run on the main thread). Pruned on logout. */
    private static final Cooldown FORCED_LOAD = new Cooldown(LOAD_COOLDOWN);

    // ------------------------------------------------------------------ showcases of the network
    /** Own-outfit showcases near the player (same dimension) and near the paired Armory. */
    public static List<ArmorShowcaseBlockEntity> showcases(ServerPlayer player, @Nullable mio_icif_armory armory) {
        List<ArmorShowcaseBlockEntity> out = new ArrayList<>();
        collect(player.serverLevel(), player.blockPosition(), SiTuningValues.ARMORY_PLAYER_RANGE.get(), out);
        if (armory != null && armory.getLevel() instanceof ServerLevel home) collect(home, armory.getBlockPos(), SiTuningValues.ARMORY_ARMORY_RANGE.get(), out);
        out.removeIf(showcase -> !showcase.remoteUsableBy(player));   // 0.1.11.3: only the player's own showcases
        out.sort(Comparator.comparingDouble(s -> s.getLevel() == player.level()
            ? s.getBlockPos().distSqr(player.blockPosition()) : Double.MAX_VALUE));
        return out;
    }

    private static void collect(ServerLevel level, BlockPos center, int range, List<ArmorShowcaseBlockEntity> out) {
        int c0x = (center.getX() - range) >> 4, c1x = (center.getX() + range) >> 4;
        int c0z = (center.getZ() - range) >> 4, c1z = (center.getZ() + range) >> 4;
        for (int cx = c0x; cx <= c1x; cx++) {
            for (int cz = c0z; cz <= c1z; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof ArmorShowcaseBlockEntity showcase && showcase.hasOwnOutfit()
                            && be.getBlockPos().distSqr(center) <= (double) range * range && !out.contains(showcase)) {
                        out.add(showcase);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ console actions
    public static void handle(ServerPlayer player, int action, int index) {
        GlobalPos target = target(player);
        mio_icif_armory armory = armory(player, target);
        Component message = Component.empty();
        switch (action) {
            case SUMMON -> message = armory == null ? Component.translatable("message.mio_icif.armory.missing")
                : summon(player, armory, index & 0xFF, (index & SQUAD) != 0);
            case SHOWCASE -> {
                List<ArmorShowcaseBlockEntity> list = showcases(player, armory);
                message = index >= 0 && index < list.size() ? summonShowcase(player, armory, list.get(index))
                    : Component.translatable("message.mio_icif.armory.failed");
            }
            case RETURN -> message = armory == null ? Component.translatable("message.mio_icif.armory.missing")
                : returnSuit(player, armory);
            case WINGMAN_DEPLOY -> message = armory == null ? Component.translatable("message.mio_icif.armory.missing")
                : WingmanService.call(player, armory, index & 0xFF);
            case WINGMAN_RECALL -> message = WingmanService.recall(player, index == ALL ? -1 : index);
            case COMPANION_EQUIP -> message = CompanionEquip.equip(player, armory, index);
            case WINGMAN_RECALL_ID -> message = WingmanService.recallById(player, index);
            case PIECE_CALL -> message = ArmoryPieceCall.call(player, armory, index);
            case REINFORCE -> {
                if (armory == null) message = Component.translatable("message.mio_icif.armory.missing");
                else if (armory.toggleReinforce(player, index)) message = Component.translatable(armory.reinforce(index)
                    ? "message.mio_icif.wingman.reinforce_on" : "message.mio_icif.wingman.reinforce_off", armory.setName(index));
            }
            default -> { }
        }
        if (!message.getString().isEmpty()) player.displayClientMessage(message, true);
        push(player, target, armory, message);
    }

    /** Calls suit {@code set}; with {@code squad} the rest of the Armory that can fly takes off after it. */
    static Component summon(ServerPlayer player, mio_icif_armory armory, int set, boolean squad) {
        var result = armory.summon(player, set);
        int more = result.ok() && squad ? WingmanDispatch.follow(player, armory, set) : 0;
        return more == 0 ? result.message() : Component.translatable("message.mio_icif.armory.summoned_squad", armory.setName(set), result.cost(), more);
    }

    static void push(ServerPlayer player, @Nullable GlobalPos target, @Nullable mio_icif_armory armory, Component message) {
        ArmorySnapshot snapshot;
        if (target == null) snapshot = null;
        else if (armory == null) snapshot = ArmorySnapshot.of(target, ArmorySnapshot.MISSING);
        else if (armory.owner() == null) snapshot = ArmorySnapshot.of(target, ArmorySnapshot.UNBOUND);
        else if (!armory.isOwner(player)) snapshot = ArmorySnapshot.of(target, ArmorySnapshot.NOT_OWNER);
        else snapshot = ArmorySnapshot.of(target, armory, ArmorySnapshot.OK, wornSet(player, armory), GearCall.survey(player, armory));
        List<ShowcaseView> views = new ArrayList<>();
        if (target != null) {
            for (ArmorShowcaseBlockEntity showcase : showcases(player, armory)) {
                List<ItemStack> items = new ArrayList<>();
                for (ArmoryPiece p : ArmoryPiece.COLUMNS) items.add(showcase.item(p).copy());
                views.add(new ShowcaseView(showcase.getBlockPos(), showcase.label(), items));
            }
        }
        try {
            if (player.connection != null && player.connection.hasChannel(ArmoryConsoleSyncPacket.TYPE)) {
                PacketDistributor.sendToPlayer(player, new ArmoryConsoleSyncPacket(hasRemote(player), snapshot, views,
                    WingmanService.views(player), WingmanService.count(player), WingmanConfig.maxPerPlayer(), message));
            }
        } catch (RuntimeException ignored) {
            // detached / fake connections (automation, tests) have no client to update
        }
    }

    /**
     * Summons the outfit on a showcase: it flies to the player, and the player's old pieces burst
     * off and fly onto the mannequin in exchange. Paid from the paired Armory's energy.
     */
    public static Component summonShowcase(ServerPlayer player, @Nullable mio_icif_armory armory, ArmorShowcaseBlockEntity showcase) {
        if (armory == null) return Component.translatable("message.mio_icif.armory.missing");
        if (!armory.isOwner(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        if (armory.isBusy()) return Component.translatable("message.mio_icif.armory.busy");
        if (!showcase.remoteUsableBy(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        if (!(showcase.getLevel() instanceof ServerLevel world) || !showcase.hasOwnOutfit())
            return Component.translatable("message.mio_icif.armory.failed");
        if (!player.isAlive() || player.isSpectator()) return Component.translatable("message.mio_icif.armory.failed");
        List<ArmoryPiece> flying = new ArrayList<>();
        for (ArmoryPiece p : ArmoryFlight.SEQUENCE) {
            if (showcase.item(p).isEmpty() || !ArmoryRules.isSummonable(showcase.item(p))) continue;
            ItemStack worn = player.getItemBySlot(p.slot);
            if (!worn.isEmpty() && !player.isCreative() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            flying.add(p);
        }
        if (flying.isEmpty()) return Component.translatable("message.mio_icif.showcase.empty");
        if (armory.cancelled(player, player, -1, flying)) return Component.translatable("message.mio_icif.armory.cancelled");      // 0.1.11.445
        boolean sameDimension = player.level() == world;
        double straight = sameDimension ? player.position().distanceTo(showcase.launchTop()) : -1;
        long cost = mio_icif_armory.cost(flying.size(), straight, sameDimension);
        var payment = armory.reserveEnergy(cost);
        if (payment == null) return Component.translatable("message.mio_icif.armory.no_energy", cost, armory.getEnergyStorage().getAmount());

        GlobalPos home = GlobalPos.of(world.dimension(), showcase.getBlockPos());
        ArmoryDispatch.Sent sent = ArmoryDispatch.send(player, player, flying,
            new ArmoryDispatch.Origin(showcase::takePiece, showcase::storePiece, home, 0, showcase.launchTop(), null, showcase));
        if (sent.pieces() == 0) {
            payment.cancel();
            return Component.translatable("message.mio_icif.armory.failed");
        }
        if (sent.pieces() < flying.size()) cost = mio_icif_armory.cost(sent.pieces(), straight, sameDimension);
        ArmoryDispatch.settle(payment, armory, cost);
        String label = showcase.label().isEmpty() ? showcase.getBlockPos().toShortString() : showcase.label();
        armory.noteShowcase(player, label, cost, sameDimension ? straight : -1, sent);      // 0.1.11.445: it was in no log, and a second call could run into it
        // 0.1.8.0 auto return: the "return" action sends this suit back to this projector
        player.setData(ArmoryRegistry.ORIGIN, ArmoryOrigin.of(home));
        world.playSound(null, showcase.getBlockPos(), mio_icif_sounds.ARMORY_ALARM.get(),
            SoundSource.BLOCKS, 0.8F, 1.15F);
        return Component.translatable("message.mio_icif.showcase.summoned", label, cost);
    }

    /** Sends the worn suit home to the Armory (first empty suit), with the burst purge. */
    public static Component returnSuit(ServerPlayer player, mio_icif_armory armory) { return returnSuit(player, armory, -1); }

    /** 0.1.11.445: as {@link #returnSuit(ServerPlayer, mio_icif_armory)}, into suit {@code bay} when the player chose it at its bay (-1: any). */
    static Component returnSuit(ServerPlayer player, mio_icif_armory armory, int bay) {
        if (!armory.isOwner(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        // what is on its way takes the place of what is worn: sent home now, it would leave nobody protected until the other is there
        if (armory.isBusy()) return Component.translatable("message.mio_icif.armory.busy");
        if (!(armory.getLevel() instanceof ServerLevel world)) return Component.translatable("message.mio_icif.armory.failed");
        List<ArmoryPiece> worn = returnable(player);
        worn.removeIf(p -> !p.isArmor() && GearCall.hangs(armory, player.getItemBySlot(p.slot)));      // 0.1.11.470: it has its place in a gear wall: what came with the suit goes there with it, anything else stays
        if (worn.isEmpty()) {
            Component tools = bay >= 0 ? null : GearCall.homeAlone(player, armory);      // 0.1.11.485: a set of tools without a suit
            return tools != null ? tools : Component.translatable("message.mio_icif.armory.nothing_worn");
        }
        // 0.1.8.0 auto return: a suit summoned from a holo projector goes back to that projector;
        // when every Armory suit position is in use, an empty docked projector takes it.
        ArmorShowcaseBlockEntity projector = bay >= 0 ? null : originProjector(player);
        int set = bay >= 0 ? bay : armory.firstFreeSet();   // 0.1.11.39 (G-1): never a suit that flies as a Wingman
        if (projector == null && set < 0) projector = freeDockedProjector(player, armory);
        ArmoryOrigin origin = player.getData(ArmoryRegistry.ORIGIN);
        GlobalPos place = GlobalPos.of(world.dimension(), armory.getBlockPos());
        int own = bay >= 0 ? -1 : ownPlace(origin, place, player, worn);
        if (own >= 0) {      // 0.1.11.466: the suit goes back to where it was called from; what is in the hand and not from there stays
            set = own;
            worn.removeIf(p -> !p.isArmor() && origin.home(place, p, player.getItemBySlot(p.slot)) == null);
        }
        else if (projector != null) return returnToProjector(player, armory, projector, worn);
        if (set < 0) set = 0;
        boolean sameDimension = player.level() == world;
        double straight = sameDimension ? player.position().distanceTo(armory.launchTop()) : -1;
        long cost = mio_icif_armory.cost(worn.size(), straight, sameDimension) / 2;
        var payment = armory.reserveEnergy(cost);
        if (payment == null) return Component.translatable("message.mio_icif.armory.no_energy", cost, armory.getEnergyStorage().getAmount());
        payment.commit();
        int target = set;
        int n = ArmoryPieceEntity.burstPurge(player, worn, place, (p, stack) -> {
            ArmoryOrigin now = player.getData(ArmoryRegistry.ORIGIN), after = now.gone(p, stack);
            var kept = armory.keep(bay >= 0 ? null : now.home(place, p, stack), target, p, stack);
            if (kept.rest().isEmpty()) player.setData(ArmoryRegistry.ORIGIN, after);      // 0.1.11.469 (KINESIS): with no room for it there it stays with the player, and is still from there
            return kept;
        });
        GearCall.follow(player, armory, set);
        return Component.translatable("message.mio_icif.armory.returned", n, armory.setName(set));
    }

    /** 0.1.11.466: the suit of the Armory at {@code place} from which most of what is worn came, or -1. */
    static int ownPlace(ArmoryOrigin origin, GlobalPos place, Player player, List<ArmoryPiece> worn) {
        int[] n = new int[mio_icif_armory.SETS];
        int best = -1;
        for (ArmoryPiece p : worn) {
            HomeLedger.Home home = origin.home(place, p, player.getItemBySlot(p.slot));
            int set = home == null ? -1 : home.set();
            if (set < 0 || set >= n.length) continue;
            n[set] += p.isArmor() ? 2 : 1;
            if (best < 0 || n[set] > n[best]) best = set;
        }
        return best;
    }

    /** 0.1.11.466: the suit of {@code armory} that {@code player} wears, or -1 (also when only its tool is in the hand). */
    static int wornSet(ServerPlayer player, mio_icif_armory armory) {
        if (armory.getLevel() == null) return -1;
        return ownPlace(player.getData(ArmoryRegistry.ORIGIN), GlobalPos.of(armory.getLevel().dimension(), armory.getBlockPos()), player, returnable(player));
    }

    /** The pieces on {@code player} that {@link #returnSuit} takes (both sides: the window says beforehand what it would cost). */
    public static List<ArmoryPiece> returnable(Player player) {
        List<ArmoryPiece> worn = new ArrayList<>();
        for (ArmoryPiece p : ArmoryFlight.SEQUENCE) {
            ItemStack stack = player.getItemBySlot(p.slot);
            // hands too (0.1.7.35): weapons and tools of the suit go home with it; the remote itself stays
            // 0.1.11.445: what is bound to the body stays there and is not paid for
            if (!stack.isEmpty() && !(stack.getItem() instanceof ArmoryRemoteItem) && !ArmoryPieceEntity.bound(player, stack)
                    && ArmoryRules.isSummonable(stack) && ArmoryRules.fits(stack, p)) worn.add(p);
        }
        return worn;
    }

    /** The loaded projector of the player's origin attachment that can take a suit, else null (and the origin is cleared). 0.1.11.445: the player's own only. */
    @Nullable
    static ArmorShowcaseBlockEntity originProjector(ServerPlayer player) {
        ArmoryOrigin origin = player.getData(ArmoryRegistry.ORIGIN);
        if (origin.projector().isEmpty()) return null;
        GlobalPos at = origin.projector().get();
        ServerLevel level = player.server.getLevel(at.dimension());
        if (level != null && level.isLoaded(at.pos()) && level.getBlockEntity(at.pos()) instanceof ArmorShowcaseBlockEntity projector
                && !projector.linked() && projector.remoteUsableBy(player)) return projector;
        player.setData(ArmoryRegistry.ORIGIN, ArmoryOrigin.NONE);
        return null;
    }

    /** An empty projector of {@code player} docked to {@code armory}, else null (0.1.11.445: another player's one took the suit too). */
    @Nullable
    static ArmorShowcaseBlockEntity freeDockedProjector(ServerPlayer player, mio_icif_armory armory) {
        if (!(armory.getLevel() instanceof ServerLevel level)) return null;
        BlockPos home = armory.getBlockPos();
        int r = ArmorShowcaseBlockEntity.MAX_CHAIN;
        ArmorShowcaseBlockEntity best = null;
        for (int cx = (home.getX() - r) >> 4; cx <= (home.getX() + r) >> 4; cx++) {
            for (int cz = (home.getZ() - r) >> 4; cz <= (home.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (be instanceof ArmorShowcaseBlockEntity projector && home.equals(projector.dockedArmory())
                            && !projector.linked() && !projector.isDrum() && !projector.hasOwnOutfit() && projector.remoteUsableBy(player)
                            && (best == null || projector.dockIndex() < best.dockIndex())) best = projector;
                }
            }
        }
        return best;
    }

    /** Sends the worn suit to a holo projector (paid by the Armory, half the summon cost). */
    static Component returnToProjector(ServerPlayer player, mio_icif_armory armory, ArmorShowcaseBlockEntity projector, List<ArmoryPiece> worn) {
        if (!(projector.getLevel() instanceof ServerLevel world)) return Component.translatable("message.mio_icif.armory.failed");
        boolean sameDimension = player.level() == world;
        double straight = sameDimension ? player.position().distanceTo(projector.launchTop()) : -1;
        long cost = mio_icif_armory.cost(worn.size(), straight, sameDimension) / 2;
        var payment = armory.reserveEnergy(cost);
        if (payment == null) return Component.translatable("message.mio_icif.armory.no_energy", cost, armory.getEnergyStorage().getAmount());
        payment.commit();
        int n = ArmoryPieceEntity.burstPurge(player, worn, GlobalPos.of(world.dimension(), projector.getBlockPos()), -1, projector::storePiece);
        GearCall.follow(player, armory, -1);
        player.setData(ArmoryRegistry.ORIGIN, ArmoryOrigin.NONE);
        String label = projector.label().isEmpty() ? projector.getBlockPos().toShortString() : projector.label();
        return Component.translatable("message.mio_icif.projector.returned", n, label);
    }
}
