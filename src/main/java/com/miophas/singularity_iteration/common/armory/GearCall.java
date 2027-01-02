// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.advent.Tempo;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.house.Gear;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): what hangs in a gear wall and its owner: it flies to his hand, it flies home, and it goes along with a suit. The way, the price and the rules are those of a
 * single piece of a suit ({@link ArmoryDispatch}); the Armory that the wall belongs to pays. Near the wall the units hand it over, and that costs nothing.
 */
public final class GearCall {
    private GearCall() { }

    private static final String M = "message.mio_icif.gear_wall.";

    private static Component say(String what, Object... with) { return Component.translatable(M + what, with); }

    /** Why nothing can be sent from or to {@code wall}; null: it can. */
    @Nullable
    private static Component bars(ServerPlayer player, GearWallBlockEntity wall, @Nullable mio_icif_armory armory) {
        if (!wall.belongsTo(player)) return say("not_owner");
        if (armory == null) return say("alone");
        if (!armory.isOwner(player)) return Component.translatable("message.mio_icif.armory.not_owner");
        if (!ArmorySight.paired(player, armory)) return Component.translatable("gui.mio_icif.command.arms.no_remote");
        if (armory.isBusy()) return Component.translatable("message.mio_icif.armory.busy");
        return player.isAlive() && !player.isSpectator() ? null : Component.translatable("message.mio_icif.armory.failed");
    }

    /** What keeps a place from being used from where {@code player} stands; null: nothing. For what is said before a click. */
    @Nullable
    public static Component bars(ServerPlayer player, GearWallBlockEntity wall) { return wall.reaches(player) && wall.belongsTo(player) ? null : bars(player, wall, House.armory(wall)); }

    private static double far(ServerPlayer player, GearWallBlockEntity wall, int place) { return player.level() == wall.getLevel() ? player.position().distanceTo(wall.mouth(place)) : -1; }

    private static GlobalPos at(GearWallBlockEntity wall) { return GlobalPos.of(wall.getLevel().dimension(), wall.getBlockPos()); }

    // ------------------------------------------------------------------ to the hand
    /** What hangs at {@code place} comes to the hand. Empty: nothing has to be said. */
    public static Component bring(ServerPlayer player, GearWallBlockEntity wall, int place) {
        if (place < 0 || place >= GearWall.PLACES || wall.item(place).isEmpty()) return say("empty");
        if (wall.reaches(player)) {
            wall.click(player, place);
            return Component.empty();
        }
        mio_icif_armory armory = House.armory(wall);
        Component why = bars(player, wall, armory);
        if (why != null) return why;
        if (armory.cancelled(player, player, -1, List.of(ArmoryPiece.MAINHAND))) return Component.translatable("message.mio_icif.armory.cancelled");
        Component name = wall.item(place).getHoverName();
        long price = mio_icif_armory.cost(1, far(player, wall, place), player.level() == wall.getLevel());
        ArmoryDispatch.Sent sent = send(player, armory, wall, place, price, false, 0);
        if (sent == null) return Component.translatable("message.mio_icif.armory.no_energy", price, armory.storedEnergy());
        if (sent.pieces() == 0) return Component.translatable("message.mio_icif.armory.failed");
        armory.noteShowcase(player, name.getString(), price, far(player, wall, place), sent);
        return say("comes", name, price);
    }

    /** Null: the Armory has not enough for it. */
    @Nullable
    private static ArmoryDispatch.Sent send(ServerPlayer player, mio_icif_armory armory, GearWallBlockEntity wall, int place, long price, boolean suit, long by) {
        var payment = armory.reserveEnergy(price);
        if (payment == null) return null;
        var from = new ArmoryDispatch.Origin(p -> wall.fetch(place, suit), wall::storePiece, at(wall), 0, wall.mouth(place), null, null);
        ArmoryDispatch.Sent sent = ArmoryDispatch.send(player, player, List.of(ArmoryPiece.MAINHAND), from, SuitCall.pressed(player) ? 0 : ArmoryFlight.HATCH_TICKS, by);
        if (sent.pieces() == 0) payment.cancel();
        else payment.commit();
        return sent;
    }

    // ------------------------------------------------------------------ home
    /** Where {@code player} has what carries {@code number}, or -1. */
    public static int pocket(ServerPlayer player, long number) {
        var inv = player.getInventory();
        if (number != 0) for (int i = 0; i < inv.getContainerSize(); i++) if (HomeTag.of(inv.getItem(i)) == number) return i;
        return -1;
    }

    /** What {@code place} waits for goes back there from the hand or the pack. */
    public static Component home(ServerPlayer player, GearWallBlockEntity wall, int place) {
        int slot = place < 0 || place >= GearWall.PLACES ? -1 : pocket(player, wall.waits(place));
        if (slot < 0) return say("elsewhere");
        ItemStack thing = player.getInventory().getItem(slot);
        if (wall.reaches(player)) {
            if (slot == player.getInventory().selected && wall.belongsTo(player)) { wall.click(player, place); return Component.empty(); }
            return wall.belongsTo(player) && back(player, wall, slot) ? say("home", thing.getHoverName()) : say("not_owner");
        }
        mio_icif_armory armory = House.armory(wall);
        Component why = bars(player, wall, armory);
        if (why != null) return why;
        long price = mio_icif_armory.cost(1, far(player, wall, place), player.level() == wall.getLevel()) / 2;
        var payment = armory.reserveEnergy(price);
        if (payment == null) return Component.translatable("message.mio_icif.armory.no_energy", price, armory.storedEnergy());
        Component name = thing.getHoverName();
        if (!back(player, wall, slot)) {
            payment.cancel();
            return Component.translatable("message.mio_icif.armory.failed");
        }
        payment.commit();
        return say("home", name);
    }

    private static boolean back(ServerPlayer player, GearWallBlockEntity wall, int slot) {
        var inv = player.getInventory();
        ItemStack old = inv.getItem(slot);
        if (old.getCount() != 1) return false;
        inv.setItem(slot, ItemStack.EMPTY);
        ArmoryPieceEntity.shut(player);
        ItemStack copy = old.copy();
        if (!wall.storePiece(ArmoryPiece.MAINHAND, old).isEmpty()) {
            inv.setItem(slot, old);
            return false;
        }
        ArmoryPieceEntity.leaves(player, copy, at(wall));
        return true;
    }

    /** True when {@code stack} has its place in a wall of {@code armory}: it goes there and not into a suit. */
    static boolean hangs(mio_icif_armory armory, ItemStack stack) {
        for (GearWallBlockEntity w : House.walls(armory)) if (w.awaits(stack)) return true;
        return false;
    }

    /** The suit goes home, and with it what came with it. Returns how many things. */
    static int follow(ServerPlayer player, mio_icif_armory armory) {
        int n = 0;
        for (GearWallBlockEntity w : House.walls(armory)) for (int i = 0; i < GearWall.PLACES; i++) {
            int slot = w.withSuit(i) && w.belongsTo(player) ? pocket(player, w.waits(i)) : -1;
            if (slot >= 0 && back(player, w, slot)) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ along with a suit
    /** The suit that a click with the sneak key is about: the one he wears, else the one that is served first; -1: neither. */
    public static int suit(ServerPlayer player, mio_icif_armory armory) {
        int worn = ArmoryRemoteService.wornSet(player, armory);
        return worn >= 0 ? worn : armory.serviceFirst();
    }

    /** His suit takes what hangs at {@code place} along from now on, or no more. One thing may be meant for several suits. */
    public static Component carry(ServerPlayer player, GearWallBlockEntity wall, int place) {
        if (!wall.belongsTo(player)) return say("not_owner");
        mio_icif_armory armory = House.armory(wall);
        Asset a = place < 0 || place >= GearWall.PLACES ? null : wall.asset(place);
        if (armory == null || !armory.isOwner(player)) return say("alone");
        if (a == null) return say("empty");
        int set = suit(player, armory);
        if (set < 0) return say("no_suit");
        Loadout.Want now = armory.carries(set);
        boolean off = now != null && now.piece() == a.id();
        if (!off && wall.item(place).isEmpty()) return say("elsewhere");
        Component name = (off && wall.item(place).isEmpty() ? wall.ghost(place) : wall.item(place)).getHoverName();
        armory.carry(set, off ? null : Gear.want(a));
        return say(off ? "alone_again" : "along", armory.setName(set), name);
    }

    /** What came of it: ticks until it is there, and what has to be said, or null. news: it is not what was said before. */
    record Along(long latest, @Nullable Component said, boolean news) {
        Along(long latest, @Nullable Component said) { this(latest, said, latest == 0); }
    }

    /** One thing in a wall, and where. */
    private record Spot(Asset asset, GearWallBlockEntity wall, int place, Loadout.Use use) { }

    /** All that hangs in the walls of {@code armory} or has its place there, and whether it can be had now. */
    private static List<Spot> spots(ServerPlayer player, mio_icif_armory armory) {
        List<Spot> out = new ArrayList<>();
        for (GearWallBlockEntity w : House.walls(armory)) for (int i = 0; i < GearWall.PLACES; i++) {
            Asset a = w.belongsTo(player) ? w.asset(i) : null;
            if (a != null) out.add(new Spot(a, w, i, w.item(i).isEmpty() ? Loadout.Use.WORN : w.job(i) != null ? Loadout.Use.MOVING : Loadout.Use.FREE));
        }
        return out;
    }

    private static Spot at(List<Spot> spots, Asset a) {
        for (Spot s : spots) if (s.asset == a) return s;
        throw new IllegalArgumentException("not one of them");
    }

    /** What keeps what it takes along away; and when another one would do that only he can allow, which one. */
    private static Component gap(Loadout.Pick pick, List<Spot> spots) {
        Component why = say("gap." + pick.gap().name().toLowerCase(Locale.ROOT));
        if (pick.ask() == null) return why;
        Spot s = at(spots, pick.ask());
        Component name = s.wall.item(s.place).getHoverName();
        return pick.gap() == Loadout.Gap.ASK_FIRST ? say("gap.ask_first", name) : Component.empty().append(why).append(" · ").append(say("gap.ask_too", name));
    }

    /** Something that leaves its wall at {@code at}, to be there at {@code by} (game time of the Armory). Until then it hangs where it is. */
    record Later(UUID who, int set, long at, long by) { }

    /** Ticks before the suit is shut at which the thing leaves its wall: as long as its way takes. */
    private static int ahead(ServerPlayer player, GearWallBlockEntity wall, int place) {
        double far = far(player, wall, place);
        return ArmoryFlight.HATCH_TICKS + Tempo.STANDARD.flight(far < 0 ? Double.MAX_VALUE : far * 1.15);
    }

    /** The time has come. It is looked for anew: somebody may have taken it. */
    static void due(mio_icif_armory armory, Later l) {
        ServerPlayer p = armory.getLevel() == null || armory.getLevel().getServer() == null ? null : armory.getLevel().getServer().getPlayerList().getPlayer(l.who);
        if (p == null || !p.isAlive() || p.isSpectator() || !armory.isOwner(p)) return;
        Along a = along(p, armory, l.set, Math.max(1, l.by - armory.getLevel().getGameTime()), true);
        if (a.news && a.said != null) p.displayClientMessage(a.said, true);
    }

    /** Suit {@code set} is on its way to {@code player}: what it takes along comes with it, and is there when the suit is shut ({@code by}); in a fight as soon as it can. */
    static Along along(ServerPlayer player, mio_icif_armory armory, int set, long by) { return along(player, armory, set, by, SuitCall.pressed(player)); }

    private static Along along(ServerPlayer player, mio_icif_armory armory, int set, long by, boolean now) {
        Loadout.Want want = armory.carries(set);
        if (want == null || pocket(player, want.piece()) >= 0) return new Along(0, null);      // he has it
        List<Spot> spots = spots(player, armory);
        Loadout.Pick pick = new Loadout(armory.setName(set), List.of(want)).fit(spots.stream().map(Spot::asset).toList(), a -> at(spots, a).use).picks().getFirst();
        if (pick.asset() == null) return new Along(0, gap(pick, spots));
        Spot spot = at(spots, pick.asset());
        GearWallBlockEntity wall = spot.wall;
        int place = spot.place;
        Component name = wall.item(place).getHoverName();
        Component with = say(pick.standIn() ? "stand_in" : "with", name);
        int ahead = ahead(player, wall, place);
        if (!now && by > ahead) {
            long time = armory.getLevel().getGameTime();
            armory.later(new Later(player.getUUID(), set, time + by - ahead, time + by));
            wall.readies(by - ahead);
            return new Along(by, with);
        }
        long price = mio_icif_armory.cost(1, far(player, wall, place), player.level() == wall.getLevel());
        ArmoryDispatch.Sent sent = send(player, armory, wall, place, price, true, SuitCall.pressed(player) ? 0 : by);
        if (sent == null) return new Along(0, say("gap.power"));
        return new Along(sent.latest(), sent.pieces() == 0 ? null : with, pick.standIn());      // it may have been the thing itself when he called
    }
}
