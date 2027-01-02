// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.sight;

import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.armory.ArmoryMaintenance;
import com.miophas.singularity_iteration.common.armory.ArmorySight;
import com.miophas.singularity_iteration.common.armory.GearCall;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.block.DriveBlockEntity;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.house.Passage;
import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import com.miophas.singularity_iteration.common.bastion.sight.SightPackets.Part;
import com.miophas.singularity_iteration.common.bastion.sight.SightPackets.View;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.energy.sight.GridSight;
import com.miophas.singularity_iteration.common.lattice.LatticeAccess;
import com.miophas.singularity_iteration.common.lattice.LatticeReader;
import com.miophas.singularity_iteration.common.lattice.LatticeReading;
import com.miophas.singularity_iteration.common.tuning.SiTuningValues;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.470 (BASTION): what the lattice view of a player shows, and what a click in it does. The server works it out, and only from what is his: his Armories, his stands, his walls, his
 * gates, his Wingmen. Of anything else it says nothing, not even that it is there. A click is checked again from the start: what the client has on its screen is no proof of anything.
 * 0.1.11.482: the block that he looks at may speak for itself ({@link LatticeReader}), when his eyes reach it; and the grid round him comes in the same answer.
 */
public final class SightService {
    private SightService() { }

    /** Things that one view shows, the nearest first. */
    public static final int MOST = 64;
    /** Ticks between two looks at which blocks there are; and after which somebody who has not asked no longer watches. */
    private static final int SCAN = 40, WATCHES = 40;
    private static final String GATE = "lattice.mio_icif.gate.", GEAR = "lattice.mio_icif.sight.gear.";

    private static final class Watch {
        long asked = Long.MIN_VALUE / 2, scanned = Long.MIN_VALUE / 2;
        @Nullable ServerLevel level;
        BlockPos from = BlockPos.ZERO;
        List<BlockPos> places = List.of();
        List<Mark> told = List.of();
        @Nullable LatticeReading read;
    }

    private static final EntityState<Watch> WATCH = EntityState.perLife();

    private static int reach() { return SiTuningValues.SIGHT_RANGE.get(); }

    static View look(ServerPlayer player, SightPackets.Look asked) {
        Watch w = WATCH.getOrCreate(player, Watch::new);
        List<Mark> marks = asked.quick() ? null : mine(player, asked.fresh());
        if (w.level != player.serverLevel()) w.scanned = Long.MIN_VALUE / 2;      // what was found belongs to another world
        w.level = player.serverLevel();
        w.asked = w.level.getGameTime();
        var be = asked.at() == null || reach() <= 0 ? null : LatticeReader.block(w.level, asked.at());
        LatticeReading read = be == null || !LatticeAccess.mayRead(player, be) ? null : LatticeReader.read(player, asked.at(), asked.deep());
        boolean same = !asked.fresh() && read != null && read.equals(w.read);
        w.read = read;
        boolean cables = asked.grid() && !asked.quick();
        var grid = cables ? GridSight.look(player, asked.fresh()) : null;
        return new View(marks == null ? Part.SAME : Part.NEW, marks, read == null ? Part.NONE : same ? Part.SAME : Part.NEW, same ? null : read,
            !cables ? asked.grid() ? Part.SAME : Part.NONE : grid == null ? Part.SAME : Part.NEW, grid);
    }

    /** fresh: the client knows nothing yet. Null: nothing has changed since the last answer. */
    @Nullable
    private static List<Mark> mine(ServerPlayer player, boolean fresh) {
        Watch w = WATCH.getOrCreate(player, Watch::new);
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        boolean moved = w.level != level || w.from.distSqr(player.blockPosition()) > 64;
        if (fresh || moved || now - w.scanned >= SCAN || now < w.scanned) {
            w.level = level;
            w.from = player.blockPosition();
            w.scanned = now;
            w.places = places(player, level, reach());
        }
        List<Mark> marks = player.isSpectator() || reach() <= 0 ? List.of() : marks(player, level, w.places);
        if (!fresh && marks.equals(w.told)) return null;
        w.told = marks;
        return marks;
    }

    private static List<BlockPos> places(ServerPlayer player, ServerLevel level, int reach) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos at = player.blockPosition();
        for (int cx = at.getX() - reach >> 4; cx <= at.getX() + reach >> 4; cx++) for (int cz = at.getZ() - reach >> 4; cz <= at.getZ() + reach >> 4; cz++) {
            if (!level.hasChunk(cx, cz)) continue;
            for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values())
                if (his(player, be) && be.getBlockPos().distSqr(at) <= (double) reach * reach) out.add(be.getBlockPos());
        }
        return out;
    }

    private static boolean his(ServerPlayer player, BlockEntity be) {
        return be instanceof mio_icif_armory a ? a.isOwner(player) : be instanceof ArmorShowcaseBlockEntity s ? s.remoteUsableBy(player)
            : be instanceof GearWallBlockEntity w ? w.belongsTo(player) : be instanceof Passage g && g.belongsTo(player);
    }

    private static List<Mark> marks(ServerPlayer player, ServerLevel level, List<BlockPos> places) {
        List<Mark> out = new ArrayList<>();
        List<BlockEntity> things = new ArrayList<>();
        List<ArmorShowcaseBlockEntity> drums = new ArrayList<>();
        for (BlockPos p : places) {
            BlockEntity be = level.isLoaded(p) ? level.getBlockEntity(p) : null;
            if (be == null || !his(player, be)) continue;
            things.add(be);
            if (be instanceof ArmorShowcaseBlockEntity s && s.isDrum()) drums.add(s);
        }
        Map<mio_icif_armory, GearCall.Survey> seen = new IdentityHashMap<>();      // 0.1.11.485: what hangs in all the walls of an Armory, looked at once
        Function<mio_icif_armory, GearCall.Survey> walls = a -> seen.computeIfAbsent(a, x -> GearCall.survey(player, x));
        for (BlockEntity be : things) {
            if (be instanceof mio_icif_armory a) ArmorySight.armory(player, a, drums, walls, out);
            else if (be instanceof ArmorShowcaseBlockEntity s) ArmorySight.outfit(player, s, out);
            else if (be instanceof GearWallBlockEntity w) wall(player, w, walls, out);
            else if (be instanceof Passage g && !(be instanceof DriveBlockEntity d && !d.leads())) gate(be, g, out);
        }
        ArmorySight.wingmen(player, reach(), out);
        BlockPos at = player.blockPosition();
        out.sort(Comparator.comparingDouble(m -> m.at().distSqr(at)));
        return out.size() > MOST ? List.copyOf(out.subList(0, MOST)) : out;
    }

    private static void wall(ServerPlayer player, GearWallBlockEntity wall, Function<mio_icif_armory, GearCall.Survey> walls, List<Mark> out) {
        mio_icif_armory armory = House.armory(wall);
        BlockPos home = armory == null ? null : armory.getBlockPos();
        Component bars = GearCall.bars(player, wall), name = wall.getBlockState().getBlock().getName();
        int mine = armory == null || !armory.isOwner(player) ? -1 : GearCall.suit(player, armory);
        GearCall.Survey survey = mine < 0 ? null : walls.apply(armory);
        for (int i = 0; i < wall.places(); i++) {
            ItemStack s = wall.item(i);
            Asset a = wall.asset(i);
            if (s.isEmpty() && a == null) continue;
            List<Component> rows = new ArrayList<>();
            List<Object> suits = new ArrayList<>(), stands = new ArrayList<>();
            Loadout.Want meant = null;
            if (armory != null && a != null) for (int set = 0; set < mio_icif_armory.SETS; set++) for (Loadout.Want w : armory.carries(set)) {
                if (w.piece() == a.id()) { suits.add(armory.setName(set)); if (set == mine) meant = w; }
                else if (w.spares().contains(a.id())) stands.add(armory.setName(set));
            }
            Component second = survey == null ? Component.empty() : GearCall.offer(survey, wall, i, mine);
            List<Component> plans = new ArrayList<>();
            if (!suits.isEmpty()) plans.add(Component.translatable(GEAR + "suits", Mark.line(suits.toArray())));
            if (!stands.isEmpty()) plans.add(Component.translatable(GEAR + "stands", Mark.line(stands.toArray())));
            if (meant != null) plans.add(Component.translatable(GEAR + "swap." + meant.swap().name().toLowerCase(Locale.ROOT)));
            float charge = -1;
            if (s.isEmpty()) {      // it is out, and its place is kept
                boolean with = GearCall.pocket(player, a.id()) >= 0;
                rows.add(Component.translatable(GEAR + (with ? "with_you" : "away")));
                rows.addAll(plans);
                out.add(new Mark(Mark.Kind.GEAR, wall.getBlockPos(), i, home, wall.ghost(i).getHoverName(), Component.translatable(GEAR + "kept"), false, rows, charge, false, with && bars == null,
                    !with ? Component.empty() : bars == null ? Component.translatable(GEAR + "home") : bars, second));
                continue;
            }
            float whole = s.isDamageableItem() ? 1 - (float) s.getDamageValue() / s.getMaxDamage() : 1;
            charge = ArmoryItemEnergy.fraction(s);
            int left = armory == null ? 0 : armory.maintenance().left(s);
            rows.add(Mark.line(ArmorySight.health(charge, whole), left > 0 ? Component.translatable(GEAR + "ready_in", Quantity.duration(ArmorySight.about(left))) : left < 0 && armory.maintenance().state() != ArmoryMaintenance.IDLE ? Component.translatable(GEAR + "no_power") : null));
            rows.addAll(plans);
            if (a != null && a.treasured()) rows.add(Component.translatable(GEAR + "safe"));      // it is somebody's own: it says so before anybody fears for it
            boolean moves = wall.job(i) != null, tended = left > 0;
            out.add(new Mark(Mark.Kind.GEAR, wall.getBlockPos(), i, home, s.getHoverName(), armory == null ? Component.translatable(GEAR + "alone") : name, false, rows, charge, tended, !moves && bars == null,
                moves ? Component.empty() : bars == null ? Component.translatable(GEAR + "bring") : bars, second));
        }
    }

    private static void gate(BlockEntity be, Passage gate, List<Mark> out) {
        boolean roof = gate.roof();
        out.add(new Mark(Mark.Kind.GATE, be.getBlockPos(), 0, null, be.getBlockState().getBlock().getName(),
            Component.translatable(GATE + (gate.powered() ? "powered" : gate.held() ? "held" : !roof ? "self" : gate.flies() ? "flies" : gate.opens() ? "powered" : "shut")), false, gate.closed() ? List.of(Component.translatable(GATE + "closed")) : List.of(), -1, false, true,
            Component.translatable(GATE + (roof ? gate.held() ? "close" : "open" : gate.held() ? "let" : "hold")), Component.translatable("lattice.mio_icif.sight.who")));
    }

    // ------------------------------------------------------------------ a click
    /** second: with the sneak key. Only a player who watches, and only what is his and near enough to be shown. */
    static void act(ServerPlayer player, Mark.Kind kind, BlockPos at, int index, boolean second) {
        if (!watches(player) || !player.isAlive() || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        Component said = Component.empty();
        switch (kind) {
            case SUIT -> said = ArmorySight.suit(player, at, index, second);
            case OUTFIT -> said = ArmorySight.outfit(player, at);
            case WINGMAN -> said = ArmorySight.recall(player, index);
            case GATE -> {
                double far = reach() + 8;
                if (at.distSqr(player.blockPosition()) <= far * far && level.isLoaded(at) && level.getBlockEntity(at) instanceof Passage g && g.belongsTo(player)) g.use(player);
            }
            case GEAR -> {
                double far = reach() + 8;
                if (index < 0 || index >= GearWall.PLACES || at.distSqr(player.blockPosition()) > far * far || !level.isLoaded(at) || !(level.getBlockEntity(at) instanceof GearWallBlockEntity g) || !g.belongsTo(player)) return;
                said = second ? GearCall.carry(player, g, index) : g.item(index).isEmpty() ? GearCall.home(player, g, index) : GearCall.bring(player, g, index);
            }
            case ARMORY -> { }
        }
        if (!said.getString().isEmpty()) player.displayClientMessage(said, true);
        Watch w = WATCH.get(player);
        if (w != null) w.scanned = Long.MIN_VALUE / 2;
    }

    /** 0.1.11.482: what a block offered him. */
    static void run(ServerPlayer player, BlockPos at, String what) {
        if (!watches(player)) return;
        Component said = LatticeReader.act(player, at, what);
        if (!said.getString().isEmpty()) player.displayClientMessage(said, true);
    }

    private static boolean watches(ServerPlayer player) {
        Watch w = WATCH.get(player);
        long now = player.serverLevel().getGameTime();
        return w != null && reach() > 0 && w.level == player.serverLevel() && now >= w.asked && now - w.asked <= WATCHES;
    }

    /** True when a watcher has the block at {@code pos} before his eyes: then he may be told what is wrong with it. A machine has no owner; what is behind a wall stays there. */
    public static boolean sees(ServerPlayer player, BlockPos pos) { return watches(player) && !player.isSpectator() && LatticeAccess.sees(player, pos, LatticeAccess.READ); }
}
