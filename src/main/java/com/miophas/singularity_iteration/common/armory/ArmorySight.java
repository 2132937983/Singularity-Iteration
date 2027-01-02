// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.plan.Status;
import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): what the lattice view says of an Armory, its suits and its Wingmen, and what a click on them does. Only to their owner. A suit is called by the same rules as with the
 * remote: whoever has none sees his suits, but they do not come.
 */
public final class ArmorySight {
    private ArmorySight() { }

    private static final String K = "lattice.mio_icif.sight.";
    private static final int BODY = 4;
    /** From here on a suit counts as charged. */
    private static final float FULL = .98F;

    static boolean paired(ServerPlayer player, mio_icif_armory armory) {
        return armory.getLevel() != null && GlobalPos.of(armory.getLevel().dimension(), armory.getBlockPos()).equals(ArmoryRemoteService.target(player));
    }

    /** The Armory, and each of its suits that has a place of its own. drums: the magazines near by. */
    public static void armory(ServerPlayer player, mio_icif_armory armory, List<ArmorShowcaseBlockEntity> drums, Function<mio_icif_armory, GearCall.Survey> walls, List<Mark> out) {
        if (!armory.isOwner(player)) return;
        BlockPos at = armory.getBlockPos();
        long have = armory.storedEnergy(), most = armory.getEnergyStorage().getCapacity();
        int worn = ArmoryRemoteService.wornSet(player, armory), full = 0, away = 0;
        boolean paired = paired(player, armory), dry = have <= 0 || armory.maintenance().state() == ArmoryMaintenance.NEED_POWER;
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            int n = armory.pieceCount(set);
            if (n > 0) full++;
            if (armory.deployed(set)) away++;
            BlockPos place = place(armory, set, drums);
            if (place == null || n == 0 && set != worn && !armory.deployed(set) && armory.carries(set).isEmpty()) continue;
            out.add(suit(player, armory, set, place, worn == set, paired, armory.carries(set).isEmpty() ? List.of() : GearCall.outlook(walls.apply(armory), set)));
        }
        List<Component> rows = new ArrayList<>(List.of(Component.translatable(K + "holds", full, away)));
        ArmoryMaintenance m = armory.maintenance();
        if (m.income() >= 1) rows.add(Component.translatable(K + "income", Quantity.compact(Math.round(m.income()))));
        if (m.state() == ArmoryMaintenance.WORKING) rows.add(Component.translatable(K + "tends", m.pendingPieces(), Quantity.duration(about(m.etaTicks()))));
        else if (m.state() != ArmoryMaintenance.IDLE) rows.add(Component.translatable(K + (m.state() == ArmoryMaintenance.NEED_MANA ? "no_mana" : "waits"), m.pendingPieces()));
        out.add(new Mark(Mark.Kind.ARMORY, at, 0, null, armory.getBlockState().getBlock().getName(), Component.translatable(K + "power", Quantity.compact(have), Quantity.compact(most)), dry,
            rows, most <= 0 ? -1 : (float) have / most, armory.isBusy(), false, Component.empty(), Component.empty()));
    }

    /** Seconds, for somebody who reads them in passing: above a minute to the next five, so that not every second has news. */
    public static int about(int ticks) {
        int s = Math.ceilDiv(Math.max(0, ticks), 20);
        return s > 60 ? Math.ceilDiv(s, 5) * 5 : s;
    }

    /** The Wingman in suit {@code set} while he is on his way back; null: nobody is. */
    @Nullable
    private static WingmanEntity returns(ServerPlayer player, mio_icif_armory armory, int set) {
        for (WingmanEntity w : WingmanService.of(player)) if (w.set() == set && w.state() == WingmanEntity.RETURNING && w.level() == player.level() && w.loadedArmory(player.serverLevel()) == armory) return w;
        return null;
    }

    /** Where suit {@code set} is to be seen; null: only inside the Armory. */
    @Nullable
    private static BlockPos place(mio_icif_armory armory, int set, List<ArmorShowcaseBlockEntity> drums) {
        ArmorShowcaseBlockEntity pod = armory.podFor(set);
        if (pod != null) return pod.getBlockPos();
        if (armory.onRack(set)) return armory.hangarPos();
        for (ArmorShowcaseBlockEntity d : drums) if (d.link() != null && d.link().pos().equals(armory.getBlockPos())) return d.getBlockPos();
        return null;
    }

    private static Mark suit(ServerPlayer player, mio_icif_armory armory, int set, BlockPos place, boolean worn, boolean paired, List<GearCall.Out> kit) {
        int n = armory.pieceCount(set), body = 0;
        float charge = -1, whole = 1;
        List<Component> lacks = new ArrayList<>();
        for (ArmoryPiece p : ArmoryPiece.COLUMNS) {
            ItemStack s = armory.piece(set, p);
            if (!s.isEmpty() && p.isArmor()) body++;
            if (s.isEmpty() && p.isArmor()) lacks.add(Component.translatable("gui.mio_icif.armory.piece." + p.name().toLowerCase(Locale.ROOT)));
            float c = ArmoryItemEnergy.fraction(s);
            if (c >= 0) charge = charge < 0 ? c : Math.min(charge, c);
            if (s.isDamageableItem()) whole = Math.min(whole, 1 - (float) s.getDamageValue() / s.getMaxDamage());
        }
        boolean served = armory.deployed(set), same = player.level() == armory.getLevel();
        long price = mio_icif_armory.cost(n, same ? player.position().distanceTo(armory.getBlockPos().getCenter()) : -1, same);
        boolean works = n > 0 && armory.maintenance().state() != ArmoryMaintenance.IDLE && armory.maintenance().suitEta()[set] >= 0, tools = kit.stream().anyMatch(k -> !k.with() && k.why() == null);
        int mend = Math.ceilDiv(armory.repairLeft(set), 20), tended = works ? about(armory.maintenance().suitEta()[set]) : 0;      // 0.1.11.484: what the service itself reckons with
        if (mend == 0 && whole < 1) mend = tended;
        // what is not here to be called is out: until the houses share their suits nobody else gives it back
        Status.View v = Status.of(new Status.Facts(true, n == 0 ? 0 : Math.max(1, body), BODY, worn, false, false, false, n == 0 && !served && armory.isBusy(), false, false,
            charge < 0 ? 1 : charge, FULL, armory.storedEnergy(), price, mend, tended > 0 ? tended : -1));
        WingmanEntity back = served ? returns(player, armory, set) : null;
        WingmanHomeward.Route route = back == null ? null : back.homeward.route();
        Status status = back != null ? Status.GOING_HOME : served ? Status.SERVING : v.status();
        boolean row = n == 0 && !worn && !served && !kit.isEmpty();      // a set of tools without a suit
        Component why = worn && !tools ? Component.translatable("gui.mio_icif.command.arms.worn") : served ? Component.translatable("gui.mio_icif.command.arms.out")
            : n == 0 && !tools ? Component.translatable("gui.mio_icif.command.arms.empty") : !paired ? Component.translatable("gui.mio_icif.command.arms.no_remote")
            : armory.isBusy() ? Component.translatable("message.mio_icif.armory.busy")
            : armory.storedEnergy() < price ? Component.translatable("message.mio_icif.armory.no_energy", price, armory.storedEnergy()) : null;
        List<Component> rows = new ArrayList<>();
        if (n > 0) rows.add(health(charge, whole));
        if (n > 0 && !lacks.isEmpty()) {
            Object[] names = new Object[lacks.size()];
            for (int i = 0; i < names.length; i++) names[i] = lacks.get(i);
            rows.add(Component.translatable(K + "lacks", Mark.line(names)));
        }
        if (!kit.isEmpty()) {      // 0.1.11.485: what it takes along, and the first thing that keeps one of them away
            rows.add(Component.translatable(K + "along", Mark.line(kit.stream().map(GearCall.Out::name).toArray())));
            kit.stream().filter(k -> k.why() != null).findFirst().ifPresent(k -> rows.add(k.why()));
        }
        if (n > 0 && !works && armory.maintenance().state() != ArmoryMaintenance.IDLE && armory.maintenance().suitEta()[set] < 0) rows.add(Component.translatable(K + "stands_still"));
        if (armory.career(set, WingmanRank.SORTIE) > 0) rows.add(Component.translatable(K + "career", armory.career(set, WingmanRank.SORTIE), armory.career(set, WingmanRank.KILL)));
        return new Mark(Mark.Kind.SUIT, place, set, armory.getBlockPos(), Component.literal(armory.setName(set)),
            row ? Component.translatable(K + "tool_set") : Mark.line(Component.translatable("armory.mio_icif.status." + status.name().toLowerCase(Locale.ROOT)), route != null ? Quantity.duration(about(route.ticks())) : v.seconds() > 0 && !served ? Quantity.duration(v.seconds()) : null),
            status == Status.NO_POWER, rows, charge, works && (mend > 0 || charge >= 0 && charge < FULL), why == null, why == null ? Component.translatable(K + (n == 0 ? "call_tools" : "call")) : why,
            n > 0 || !kit.isEmpty() ? Component.translatable(K + (armory.serviceFirst() == set ? "usual" : "first")) : Component.empty());
    }

    /** "Charge 83% · whole 97%" */
    public static Component health(float charge, float whole) {
        return Mark.line(charge < 0 ? null : Component.translatable("lattice.mio_icif.charge", Math.round(charge * 100)), Component.translatable(K + "whole", Math.round(whole * 100)));
    }

    /** What somebody has on a stand of his own, without an Armory. */
    public static void outfit(ServerPlayer player, ArmorShowcaseBlockEntity stand, List<Mark> out) {
        if (!stand.remoteUsableBy(player) || stand.linked() || !stand.hasOwnOutfit()) return;
        float charge = -1, whole = 1;
        ItemStack first = ItemStack.EMPTY;
        for (ArmoryPiece p : ArmoryPiece.COLUMNS) {
            ItemStack s = stand.item(p);
            if (first.isEmpty() || p == ArmoryPiece.CHEST && !s.isEmpty()) first = s;
            float c = ArmoryItemEnergy.fraction(s);
            if (c >= 0) charge = charge < 0 ? c : Math.min(charge, c);
            if (s.isDamageableItem()) whole = Math.min(whole, 1 - (float) s.getDamageValue() / s.getMaxDamage());
        }
        int far = SiTuningValues.ARMORY_PLAYER_RANGE.get();
        boolean remote = ArmoryRemoteService.target(player) != null, near = stand.getBlockPos().distSqr(player.blockPosition()) <= far * far;
        out.add(new Mark(Mark.Kind.OUTFIT, stand.getBlockPos(), 0, null, stand.label().isEmpty() ? first.getHoverName() : Component.literal(stand.label()),
            stand.getBlockState().getBlock().getName(), false, List.of(health(charge, whole)), charge, false, remote && near,
            Component.translatable(!remote ? "gui.mio_icif.command.arms.no_remote" : near ? K + "call" : K + "far"), Component.empty()));
    }

    public static void wingmen(ServerPlayer player, double reach, List<Mark> out) {
        for (WingmanEntity w : WingmanService.of(player)) {
            if (w.level() != player.level() || w.distanceToSqr(player) > reach * reach) continue;
            mio_icif_armory armory = w.loadedArmory(player.serverLevel());
            boolean here = armory != null && armory.getLevel() == player.level(), back = w.state() != WingmanEntity.ACTIVE;
            WingmanHomeward.Route route = w.homeward.route();
            out.add(new Mark(Mark.Kind.WINGMAN, w.blockPosition(), w.getId(), here ? armory.wingmanStation(w.set()) : null, w.label(), Mark.line(Component.translatable("armory.mio_icif.status."
                + (back ? "going_home" : "serving")), route == null ? null : Quantity.duration(about(route.ticks()))), false, armory == null ? List.of(health(w.upkeep.energyFraction(), w.getHealth() / Math.max(1, w.getMaxHealth())))
                : List.of(health(w.upkeep.energyFraction(), w.getHealth() / Math.max(1, w.getMaxHealth())), Component.translatable(K + "of", armory.setName(w.set()))),
                w.upkeep.energyFraction(), false, !back, back ? Component.empty() : Component.translatable(K + "recall"), Component.empty(), route == null ? List.of() : route.points()));
        }
    }

    // ------------------------------------------------------------------ a click
    /** Suit {@code set} of the Armory at {@code pos}: it comes, or (second) it is served before the others. Nothing of what the client says is believed. */
    public static Component suit(ServerPlayer player, BlockPos pos, int set, boolean second) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof mio_icif_armory armory) || !armory.isOwner(player)) return Component.translatable("message.mio_icif.armory.missing");
        if (set < 0 || set >= mio_icif_armory.SETS) return Component.translatable("message.mio_icif.armory.failed");
        if (second) {
            armory.toggleServiceFirst(player, set);
            return Component.translatable("message.mio_icif.sight." + (armory.serviceFirst() == set ? "first" : "usual"), armory.setName(set));
        }
        return paired(player, armory) ? ArmoryRemoteService.summon(player, armory, set, false) : Component.translatable("gui.mio_icif.command.arms.no_remote");
    }

    public static Component outfit(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof ArmorShowcaseBlockEntity stand)) return Component.translatable("message.mio_icif.armory.failed");
        mio_icif_armory armory = ArmoryRemoteService.armory(player, ArmoryRemoteService.target(player));
        return ArmoryRemoteService.showcases(player, armory).contains(stand) ? ArmoryRemoteService.summonShowcase(player, armory, stand) : Component.translatable("message.mio_icif.armory.failed");
    }

    public static Component recall(ServerPlayer player, int entity) { return WingmanService.recallById(player, entity); }
}
