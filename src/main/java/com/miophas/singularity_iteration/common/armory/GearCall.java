// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.advent.Tempo;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import com.miophas.singularity_iteration.common.bastion.plan.Packing;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
        ArmoryDispatch.Sent sent = send(player, armory, wall, place, price, false, 0, ArmoryDispatch.HAND);
        if (sent == null) return Component.translatable("message.mio_icif.armory.no_energy", price, armory.storedEnergy());
        if (sent.pieces() == 0) return Component.translatable("message.mio_icif.armory.failed");
        armory.noteShowcase(player, name.getString(), price, far(player, wall, place), sent);
        return say("comes", name, price);
    }

    /** Null: the Armory has not enough for it. */
    @Nullable
    private static ArmoryDispatch.Sent send(ServerPlayer player, mio_icif_armory armory, GearWallBlockEntity wall, int place, long price, boolean suit, long by, int to) {
        var payment = armory.reserveEnergy(price);
        if (payment == null) return null;
        var from = new ArmoryDispatch.Origin(p -> wall.fetch(place, suit), wall::storePiece, at(wall), 0, wall.mouth(place), null, null);
        ArmoryDispatch.Sent sent = ArmoryDispatch.send(player, player, List.of(ArmoryPiece.MAINHAND), from, SuitCall.pressed(player) ? 0 : ArmoryFlight.HATCH_TICKS, by, to);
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

    /** What came with a suit and is with {@code player} now. */
    private record Came(GearWallBlockEntity wall, int slot, long number) { }

    private static List<Came> came(ServerPlayer player, mio_icif_armory armory) {
        List<Came> out = new ArrayList<>();
        for (GearWallBlockEntity w : House.walls(armory)) for (int i = 0; i < GearWall.PLACES; i++) {
            int slot = w.withSuit(i) && w.belongsTo(player) ? pocket(player, w.waits(i)) : -1;
            if (slot >= 0) out.add(new Came(w, slot, w.waits(i)));
        }
        return out;
    }

    /** Something came with a suit, or a row without a suit, and is still with him. */
    static boolean anyCame(ServerPlayer player, mio_icif_armory armory) { return !came(player, armory).isEmpty(); }

    /** Suit {@code set} (-1: none) goes home, and with it what came with it. Returns how many things. Where each was in the quick bar is kept for the next time. */
    static int follow(ServerPlayer player, mio_icif_armory armory, int set) {
        armory.expectsNothing(player.getUUID());
        int n = 0;
        for (Came c : came(player, armory)) if (back(player, c.wall, c.slot)) {
            armory.lay(set, c.number, c.slot);
            n++;
        }
        return n;
    }

    /** What came without a suit goes home by itself; the Armory pays as for anything else that does. Null: there is nothing. */
    @Nullable
    static Component homeAlone(ServerPlayer player, mio_icif_armory armory) {
        List<Came> all = came(player, armory);
        if (all.isEmpty()) return null;
        boolean same = player.level() == armory.getLevel();
        long price = mio_icif_armory.cost(all.size(), same ? player.position().distanceTo(armory.launchTop()) : -1, same) / 2;
        var payment = armory.reserveEnergy(price);
        if (payment == null) return Component.translatable("message.mio_icif.armory.no_energy", price, armory.storedEnergy());
        int n = follow(player, armory, -1);
        if (n == 0) payment.cancel(); else payment.commit();
        return n == 0 ? Component.translatable("message.mio_icif.armory.failed") : say("home_all", n);
    }

    // ------------------------------------------------------------------ along with a suit
    /** The suit that a click with the sneak key is about: the one he wears, else the one that is served first; -1: neither. */
    public static int suit(ServerPlayer player, mio_icif_armory armory) {
        int worn = ArmoryRemoteService.wornSet(player, armory);
        return worn >= 0 ? worn : armory.serviceFirst();
    }

    /** One thing in a wall, and where. */
    private record Spot(Asset asset, GearWallBlockEntity wall, int place, Loadout.Use use) { }

    /** 0.1.11.485: all that hangs in the walls of an Armory or has its place there, seen once for all that is asked about it in the same moment. */
    public static final class Survey {
        private final ServerPlayer player;
        private final mio_icif_armory armory;
        private final List<Spot> spots = new ArrayList<>();
        /** One of the walls is not loaded: what is not found may hang there. */
        private final boolean asleep;

        private Survey(ServerPlayer player, mio_icif_armory armory) {
            this.player = player;
            this.armory = armory;
            asleep = House.sleeping(armory);
            for (GearWallBlockEntity w : House.walls(armory)) for (int i = 0; i < GearWall.PLACES; i++) {
                Asset a = w.belongsTo(player) ? w.asset(i) : null;
                if (a != null) spots.add(new Spot(a, w, i, w.item(i).isEmpty() ? Loadout.Use.WORN : w.job(i) != null ? Loadout.Use.MOVING : Loadout.Use.FREE));
            }
        }

        private Spot at(Asset a) {
            for (Spot s : spots) if (s.asset == a) return s;
            throw new IllegalArgumentException("not one of them");
        }

        /** He has it, or one that may stand in for it. */
        private boolean has(Loadout.Want w) {
            if (pocket(player, w.piece()) >= 0) return true;
            for (long n : w.spares()) if (pocket(player, n) >= 0) return true;
            return false;
        }

        /** How those of {@code wants} stand that he has not with him. What is not found while a wall sleeps, or lies somewhere else of his, is not lost. */
        private List<Loadout.Pick> picks(List<Loadout.Want> wants) {
            List<Loadout.Want> open = wants.stream().filter(w -> !has(w)).toList();
            if (open.isEmpty()) return List.of();
            List<Loadout.Pick> out = new ArrayList<>();
            for (Loadout.Pick p : new Loadout("", open).fit(spots.stream().map(Spot::asset).toList(), a -> at(a).use).picks()) {
                boolean lost = p.asset() == null && (p.gap() == Loadout.Gap.NOT_OWNED || p.gap() == Loadout.Gap.ASK_FIRST);
                Loadout.Gap gap = lost && elsewhere(p.want().piece()) != null ? Loadout.Gap.IN_USE : lost && asleep ? Loadout.Gap.OUT_OF_REACH : p.gap();
                out.add(gap == p.gap() ? p : new Loadout.Pick(p.want(), null, gap, p.ask(), false));
            }
            return out;
        }

        /** Where else of his {@code number} lies; null: nobody knows. */
        @Nullable
        private Component elsewhere(long number) {
            if (number == 0) return null;
            for (int set = 0; set < mio_icif_armory.SETS; set++) for (ArmoryPiece p : ArmoryPiece.COLUMNS) if (HomeTag.of(armory.piece(set, p)) == number) return say("gap.in_suit", armory.setName(set));
            var chest = player.getEnderChestInventory();
            for (int i = 0; i < chest.getContainerSize(); i++) if (HomeTag.of(chest.getItem(i)) == number) return say("gap.in_ender");
            return null;
        }

        private Component name(Loadout.Want w) {
            for (Spot s : spots) if (s.asset.id() == w.piece() && !s.wall.item(s.place).isEmpty()) return s.wall.item(s.place).getHoverName();
            ResourceLocation id = ResourceLocation.tryParse(w.type());
            return id == null ? Component.literal(w.type()) : new ItemStack(BuiltInRegistries.ITEM.get(id)).getHoverName();
        }

        private ItemStack look(Loadout.Want w, @Nullable Asset a) {
            if (a != null) { Spot s = at(a); return s.wall.item(s.place); }
            int slot = pocket(player, w.piece());
            if (slot >= 0) return player.getInventory().getItem(slot);
            ResourceLocation id = ResourceLocation.tryParse(w.type());
            return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
        }

        /** What keeps it away; and when another one would do that only he can allow, which one. */
        private Component why(Loadout.Pick p) {
            Component where = elsewhere(p.want().piece()), why = where != null ? where : say("gap." + p.gap().name().toLowerCase(Locale.ROOT));
            Component line = say("gap", name(p.want()), why);
            if (p.ask() == null) return line;
            Spot s = at(p.ask());
            return Mark.line(line, say("gap.ask", s.wall.item(s.place).getHoverName()));
        }
    }

    public static Survey survey(ServerPlayer player, mio_icif_armory armory) { return new Survey(player, armory); }

    /** One thing that a suit takes along, as it stands now. look: how it looks; why: what keeps it away, null: nothing. */
    public record Out(ItemStack look, Component name, boolean with, boolean standIn, @Nullable Component why) { }

    /** What suit {@code set} takes along, in its order. */
    public static List<Out> outlook(Survey s, int set) {
        List<Loadout.Want> kit = s.armory.carries(set);
        if (kit.isEmpty()) return List.of();
        List<Loadout.Pick> picks = s.picks(kit);
        List<Out> out = new ArrayList<>();
        for (Loadout.Want w : kit) {
            Loadout.Pick p = picks.stream().filter(x -> x.want().equals(w)).findFirst().orElse(null);
            ItemStack look = s.look(w, p == null ? null : p.asset());
            out.add(new Out(look, look.isEmpty() ? s.name(w) : look.getHoverName(), p == null, p != null && p.standIn(), p != null && p.asset() == null ? s.why(p) : null));
        }
        return out;
    }

    /** What the next click with the sneak key does to the thing at {@code place}, for suit {@code set}; empty: nothing. */
    public static Component offer(Survey s, GearWallBlockEntity wall, int place, int set) {
        Asset a = set < 0 ? null : wall.asset(place);
        if (a == null) return Component.empty();
        List<Loadout.Want> kit = s.armory.carries(set);
        Packing.Next n = Packing.next(kit, a, s.picks(kit));
        if (wall.item(place).isEmpty() && !stays(n.step())) return Component.empty();
        return Component.translatable("lattice.mio_icif.sight.gear.step." + n.step().name().toLowerCase(Locale.ROOT), s.armory.setName(set), n.about() == null ? Component.empty() : s.name(n.about()));
    }

    /** It is about something that the suit takes along already: that can be said of it while it is out, too. */
    private static boolean stays(Packing.Step step) {
        return switch (step) { case LIKE, ABLE, ONLY, LEAVE, UNSPARE -> true; default -> false; };
    }

    /** One click with the sneak key: what his suit takes along changes by one step ({@link Packing}). One thing may be meant for several suits. */
    public static Component carry(ServerPlayer player, GearWallBlockEntity wall, int place) {
        if (!wall.belongsTo(player)) return say("not_owner");
        mio_icif_armory armory = House.armory(wall);
        Asset a = place < 0 || place >= GearWall.PLACES ? null : wall.asset(place);
        if (armory == null || !armory.isOwner(player)) return say("alone");
        if (a == null) return say("empty");
        int set = suit(player, armory);
        if (set < 0) return say("no_suit");
        List<Loadout.Want> kit = armory.carries(set);
        Survey s = survey(player, armory);
        Packing.Next n = Packing.next(kit, a, s.picks(kit));
        boolean out = wall.item(place).isEmpty();
        if (out && !stays(n.step())) return say("elsewhere");
        Component name = (out ? wall.ghost(place) : wall.item(place)).getHoverName(), about = n.about() == null ? Component.empty() : s.name(n.about());
        armory.carry(set, Packing.done(kit, a, n));
        return say("step." + n.step().name().toLowerCase(Locale.ROOT), armory.setName(set), name, about);
    }

    /** What came of it. latest: ticks until the last one is there; cost: what was paid for at once; with: what comes; gaps: what does not, and why. */
    record Along(long latest, long cost, List<Component> with, List<Component> gaps) {
        @Nullable
        Component said() {
            if (with.isEmpty() && gaps.isEmpty()) return null;
            List<Object> parts = new ArrayList<>();
            if (!with.isEmpty()) parts.add(say("with", Mark.line(with.toArray())));
            parts.addAll(gaps);
            return Mark.line(parts.toArray());
        }
    }

    /**
     * Something that leaves its wall at {@code at}, to be there at {@code by}, or that is tried again until {@code until} (all in game time of the Armory). Until then it hangs where it is.
     * number: the thing that is meant; said: the one that was announced; to: where in the pack; home: it goes the other way.
     */
    record Later(UUID who, int set, long number, long said, int to, long at, long by, long until, boolean home) {
        Later again(long now) { return new Later(who, set, number, said, to, now + AGAIN, Math.max(by, now + AGAIN), until, home); }
    }

    /** Ticks between two tries; and how long something that will be there in a moment is waited for. */
    private static final int AGAIN = 20, WAITS = 600;

    /** Ticks before the suit is shut at which the thing leaves its wall: as long as its way takes. */
    private static int ahead(ServerPlayer player, GearWallBlockEntity wall, int place) {
        double far = far(player, wall, place);
        return ArmoryFlight.HATCH_TICKS + Tempo.STANDARD.flight(far < 0 ? Double.MAX_VALUE : far * 1.15);
    }

    /** The time of {@code l} has come. It is looked for anew: somebody may have taken it. open: what else of the same call is still to come, which has its own claims. */
    static void due(mio_icif_armory armory, Later l, List<Later> open) {
        ServerPlayer p = armory.getLevel() == null || armory.getLevel().getServer() == null ? null : armory.getLevel().getServer().getPlayerList().getPlayer(l.who);
        if (p == null || !p.isAlive() || p.isSpectator() || !armory.isOwner(p)) return;
        long now = armory.getLevel().getGameTime();
        if (l.home) {
            for (Came c : came(p, armory)) if (c.number == l.number) back(p, c.wall, c.slot);
            return;
        }
        List<Loadout.Want> wants = armory.carries(l.set).stream().filter(w -> w.piece() == l.number || open.stream().anyMatch(o -> !o.home && o.set == l.set && o.who.equals(l.who) && o.number == w.piece())).toList();
        Survey s = survey(p, armory);
        Loadout.Pick pick = s.picks(wants).stream().filter(x -> x.want().piece() == l.number).findFirst().orElse(null);
        if (pick == null) return;      // he has it, or it is not wanted any more
        if (pick.asset() == null) {
            if (pick.gap() == Loadout.Gap.ON_ITS_WAY && now < l.until) armory.later(l.again(now));
            else p.displayClientMessage(s.why(pick), true);
            return;
        }
        Spot spot = s.at(pick.asset());
        Component name = spot.wall.item(spot.place).getHoverName();
        long price = mio_icif_armory.cost(1, far(p, spot.wall, spot.place), p.level() == spot.wall.getLevel());
        ArmoryDispatch.Sent sent = send(p, armory, spot.wall, spot.place, price, true, SuitCall.pressed(p) ? 0 : Math.max(1, l.by - now), l.to);
        if (sent == null) {
            if (now < l.until) armory.later(l.again(now));
            else p.displayClientMessage(say("gap", name, say("gap.power")), true);
        } else if (sent.pieces() > 0 && pick.asset().id() != l.said) p.displayClientMessage(pick.standIn() ? say("stand_in", s.name(pick.want()), name) : say("with", name), true);
    }

    /**
     * Suit {@code set} is on its way to {@code player}: what it takes along comes with it, and is there when the suit is shut ({@code by}); in a fight as soon as it can. None of it ever
     * holds up the suit. bare: the suit brings nothing for the hand, so the first thing comes into it; the others come to free places of the pack and push nothing away.
     * swaps: it takes the place of another suit: what came with that one goes home when this one is shut.
     */
    static Along along(ServerPlayer player, mio_icif_armory armory, int set, long by, boolean bare, boolean swaps) {
        armory.expectsNothing(player.getUUID());
        List<Loadout.Want> kit = armory.carries(set);
        long time = armory.getLevel().getGameTime(), latest = 0, cost = 0;
        if (swaps) for (Came c : came(player, armory)) if (kit.stream().noneMatch(w -> w.piece() == c.number || w.spares().contains(c.number)))
            armory.later(new Later(player.getUUID(), set, c.number, 0, 0, time + by + AGAIN, 0, 0, true));
        List<Component> with = new ArrayList<>(), gaps = new ArrayList<>();
        if (kit.isEmpty()) return new Along(0, 0, with, gaps);
        Survey s = survey(player, armory);
        boolean now = SuitCall.pressed(player), hand = bare && kit.stream().noneMatch(s::has);      // one of them may be in his hand already, and that one stays there
        for (Loadout.Pick pick : s.picks(kit)) {
            Loadout.Want want = pick.want();
            int to = hand ? ArmoryDispatch.HAND : want.slot() >= 0 ? want.slot() : ArmoryDispatch.PACK;
            if (pick.asset() == null) {
                gaps.add(s.why(pick));
                if (pick.gap() == Loadout.Gap.ON_ITS_WAY) armory.later(new Later(player.getUUID(), set, want.piece(), 0, to, time + AGAIN, time + by, time + WAITS, false));
                continue;
            }
            hand = false;
            Spot spot = s.at(pick.asset());
            Component name = spot.wall.item(spot.place).getHoverName(), come = pick.standIn() ? say("stands", name, s.name(want)) : name;
            int ahead = ahead(player, spot.wall, spot.place);
            if (!now && by > ahead) {
                armory.later(new Later(player.getUUID(), set, want.piece(), pick.asset().id(), to, time + by - ahead, time + by, time + by + WAITS, false));
                spot.wall.readies(by - ahead);
                with.add(come);
                latest = Math.max(latest, by);
                continue;
            }
            long price = mio_icif_armory.cost(1, far(player, spot.wall, spot.place), player.level() == spot.wall.getLevel());
            ArmoryDispatch.Sent sent = send(player, armory, spot.wall, spot.place, price, true, now ? 0 : by, to);
            if (sent == null) {
                gaps.add(say("gap", name, say("gap.power")));
                armory.later(new Later(player.getUUID(), set, want.piece(), pick.asset().id(), to, time + AGAIN, time + by, time + WAITS, false));
            } else if (sent.pieces() > 0) {
                with.add(come);
                cost += price;
                latest = Math.max(latest, sent.latest());
            }
        }
        return new Along(latest, cost, with, gaps);
    }
}
