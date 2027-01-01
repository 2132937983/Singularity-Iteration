// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import net.minecraft.world.item.ItemStack;
import java.util.Comparator;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.450: the suits that are on their way, saved with the world ({@code data/mio_icif_wingman_dispatch.dat} of the overworld).
 *
 * <ul>
 *   <li><b>A call</b> from farther than a suit is seen taking off, or from another dimension: it is there after some seconds, by how
 *       far it is, and its owner sees how long. Until then its pieces stand in their row: nothing is out of the Armory that is not in
 *       the world, so nothing can be lost or doubled on the way, whatever happens to the server meanwhile, and no chunk is loaded for
 *       the way.</li>
 *   <li><b>A replacement</b> for one that was shot down ({@link WingmanReinforce}): when no suit can go yet (it is repaired, the Armory
 *       has no energy) it goes as soon as one can. It was tried once.</li>
 * </ul>
 * When its owner leaves, the squad goes home and nobody comes any more. After a crash the squad is still out there: then an order
 * waits for its owner until its time is over.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanDispatch extends SavedData {
    static final String NAME = "mio_icif_wingman_dispatch";
    /** Ticks a suit is on its way at the most; after a loss a replacement is tried for this long; ticks between two tries. */
    static final int LONGEST = 200, KEEPS = 2_400, AGAIN = 40;
    private static final int MOST = 256;

    /** {@code set}: the row that is coming, or -1: any that may take a place. {@code due}: when; {@code until}: not after this. */
    record Order(UUID owner, GlobalPos armory, int set, boolean fill, long due, long until, boolean told) {
        boolean coming() { return set >= 0; }
        Order at(long due, boolean told) { return new Order(owner, armory, set, fill, due, until, told); }
    }

    private final List<Order> orders = new ArrayList<>();

    @Nullable
    static WingmanDispatch get(@Nullable MinecraftServer server) {
        return server == null ? null : server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(WingmanDispatch::new, WingmanDispatch::load, null), NAME);
    }

    private void add(Order o) {
        if (orders.size() >= MOST) return;
        orders.add(o);
        setDirty();
    }

    // ---- who is coming

    /** The suits on their way to {@code player}. */
    static List<Order> to(ServerPlayer player) {
        WingmanDispatch d = get(player.server);
        if (d == null || d.orders.isEmpty()) return List.of();
        List<Order> out = new ArrayList<>();
        for (Order o : d.orders) if (o.coming() && o.owner.equals(player.getUUID())) out.add(o);
        return out;
    }

    static int coming(ServerPlayer player) { return to(player).size(); }

    static boolean coming(mio_icif_armory armory, int set) {
        WingmanDispatch d = armory.getLevel() == null ? null : get(armory.getLevel().getServer());
        if (d == null) return false;
        for (Order o : d.orders) if (o.set == set && o.armory.pos().equals(armory.getBlockPos()) && o.armory.dimension() == armory.getLevel().dimension()) return true;
        return false;
    }

    /** Ticks from {@code armory} to {@code player}. */
    static int travel(ServerPlayer player, mio_icif_armory armory, int set) {
        return player.level() != armory.getLevel() ? LONGEST : (int) Math.min(LONGEST, 40 + player.position().distanceTo(armory.wingmanTopFor(set)) / 8);
    }

    // ---- which of them

    /** Charge under which a suit is not sent on its own account to take the place of another. */
    static final double CHARGED = 0.5;

    /** How charged suit {@code set} is, 0 to 1; 1 for one that needs none. */
    static double charge(mio_icif_armory armory, int set) {
        double sum = 0;
        int cells = 0;
        for (ItemStack s : armory.suit(set)) {
            float f = ArmoryItemEnergy.fraction(s);
            if (f < 0) continue;
            sum += f;
            cells++;
        }
        return cells == 0 ? 1 : sum / cells;
    }

    /** The rows of {@code armory}, the one that is readiest first: charged, whole, healthy. Those that differ little stay in their order. */
    static List<Integer> rows(mio_icif_armory armory) {
        long now = armory.getLevel() == null ? 0 : armory.getLevel().getGameTime();
        int[] ready = new int[mio_icif_armory.SETS];
        List<Integer> out = new ArrayList<>();
        for (int set = 0; set < ready.length; set++) {
            ready[set] = (int) Math.round(5 * charge(armory, set) + 5 * WingmanLog.fitness(armory.piece(set, ArmoryPiece.CHEST), now));
            out.add(set);
        }
        out.sort(Comparator.comparingInt(set -> -ready[set]));
        return out;
    }

    // ---- sending

    /** Suit {@code set} is on its way ({@link WingmanService#refused} said nothing). What the owner is told. */
    static Component call(ServerPlayer player, mio_icif_armory armory, int set) { return call(player, armory, set, false); }

    static Component call(ServerPlayer player, mio_icif_armory armory, int set, boolean fill) {
        WingmanDispatch d = get(player.server);
        if (d == null || armory.getLevel() == null) return Component.translatable("message.mio_icif.wingman.failed");
        boolean same = player.level() == armory.getLevel();
        int pieces = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) if (!armory.piece(set, p).isEmpty()) pieces++;
        long cost = mio_icif_armory.cost(pieces, same ? player.position().distanceTo(armory.wingmanTopFor(set)) : -1, same);
        if (armory.getEnergyStorage().getAmount() < cost) return Component.translatable("message.mio_icif.armory.no_energy", cost, armory.getEnergyStorage().getAmount());
        long now = player.server.overworld().getGameTime();
        int travel = travel(player, armory, set);
        d.add(new Order(player.getUUID(), GlobalPos.of(armory.getLevel().dimension(), armory.getBlockPos()), set, fill, now + travel, now + travel + LONGEST, false));
        return Component.translatable("message.mio_icif.wingman.coming", armory.setName(set), (travel + 19) / 20);
    }

    /**
     * 0.1.11.466: a suit has just left for {@code player}; whatever else can fly comes after it, one by one, as soon as the Armory is free
     * again. How many that are. {@code called}: that suit; what it left behind (bound to another helmet, say) does not fly alone.
     */
    static int follow(ServerPlayer player, mio_icif_armory armory, int called) {
        WingmanDispatch d = get(player.server);
        if (d == null || armory.getLevel() == null) return 0;
        long now = player.server.overworld().getGameTime(), free = now + armory.busyLeft() + 1;
        GlobalPos at = GlobalPos.of(armory.getLevel().dimension(), armory.getBlockPos());
        int room = WingmanConfig.maxPerPlayer() - WingmanService.count(player), sent = 0;
        for (int set : rows(armory)) {
            if (sent >= room) break;
            if (set == called || !WingmanCommands.hasArmor(armory, set) || WingmanService.refused(player, armory, set, true) != null) continue;
            long due = Math.max(free, now + (WingmanService.near(player, armory, set) ? 0 : travel(player, armory, set))) + sent * 12L;
            d.add(new Order(player.getUUID(), at, set, false, due, due + LONGEST, false));
            sent++;
        }
        return sent;
    }

    /** One of {@code owner} is lost: whichever suit may take its place does, in a moment or as soon as it can. */
    static void fill(MinecraftServer server, UUID owner, GlobalPos armory) {
        WingmanDispatch d = get(server);
        long now = server.overworld().getGameTime();
        if (d != null) d.add(new Order(owner, armory, -1, true, now + WingmanReinforce.DELAY, now + KEEPS, false));
    }

    /** The owner is gone: nobody comes. */
    static void cancel(MinecraftServer server, UUID owner) {
        WingmanDispatch d = get(server);
        if (d != null && d.orders.removeIf(o -> o.owner.equals(owner))) d.setDirty();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 5 != 0) return;
        WingmanDispatch d = get(server);
        if (d == null || d.orders.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Order o : List.copyOf(d.orders)) {
            if (o.due > now && o.due - now <= KEEPS) continue;
            d.orders.remove(o);      // first: it takes no place and blocks no row while it is tried
            d.setDirty();
            ServerPlayer owner = server.getPlayerList().getPlayer(o.owner);
            if (owner == null) {      // after a crash: the squad is where it was, its owner is not back yet
                if (now < o.until && o.until - now <= KEEPS + LONGEST) d.orders.add(o.at(now + AGAIN, o.told));
                continue;
            }
            Order again = o.coming() ? arrive(owner, o, now) : replace(owner, o, now);
            if (again != null) d.orders.add(again);
        }
    }

    /** It is there. The order again when it could not get in and may try once more. */
    @Nullable
    private static Order arrive(ServerPlayer owner, Order o, long now) {
        mio_icif_armory armory = ArmoryRemoteService.armory(owner, o.armory);
        Component said = armory == null ? Component.translatable("message.mio_icif.armory.missing") : WingmanService.deploy(owner, armory, o.set, WingmanMode.AUTO);
        WingmanEntity w = armory == null ? null : flying(owner, o);
        if (w == null && now < o.until && !owner.isDeadOrDying()) return o.at(now + AGAIN, true);
        owner.displayClientMessage(said == null ? Component.translatable("message.mio_icif.wingman.failed") : said, true);
        if (w == null) return null;
        owner.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.7F, 1.0F);
        if (o.fill) WingmanCallouts.say(w, WingmanCallouts.Kind.REINFORCE);
        owner.getData(SuitRegistry.WINGMAN_COMMAND).syncTimer = 100;
        return null;
    }

    @Nullable
    private static Order replace(ServerPlayer owner, Order o, long now) {
        return WingmanReinforce.fill(owner, o.armory, !o.told) == WingmanReinforce.Answer.LATER && now < o.until ? o.at(now + AGAIN, true) : null;
    }

    @Nullable
    static WingmanEntity flying(ServerPlayer owner, Order o) {
        for (WingmanEntity w : WingmanService.of(owner)) if (w.set() == o.set && o.armory.equals(w.armory())) return w;
        return null;
    }

    // ---- save

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Order o : orders) {
            CompoundTag t = new CompoundTag();
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, o.armory).result().ifPresent(p -> t.put("Armory", p));
            t.putUUID("Owner", o.owner);
            t.putInt("Set", o.set);
            t.putBoolean("Fill", o.fill);
            t.putLong("Due", o.due);
            t.putLong("Until", o.until);
            t.putBoolean("Told", o.told);
            list.add(t);
        }
        tag.put("Orders", list);
        return tag;
    }

    static WingmanDispatch load(CompoundTag tag, HolderLookup.Provider registries) {
        WingmanDispatch d = new WingmanDispatch();
        for (Tag raw : tag.getList("Orders", Tag.TAG_COMPOUND)) {
            if (!(raw instanceof CompoundTag t) || !t.hasUUID("Owner") || d.orders.size() >= MOST) continue;
            GlobalPos armory = GlobalPos.CODEC.parse(NbtOps.INSTANCE, t.get("Armory")).result().orElse(null);
            int set = t.getInt("Set");
            if (armory != null && set >= -1 && set < mio_icif_armory.SETS)
                d.orders.add(new Order(t.getUUID("Owner"), armory, set, t.getBoolean("Fill"), t.getLong("Due"), t.getLong("Until"), t.getBoolean("Told")));
        }
        return d;
    }
}
