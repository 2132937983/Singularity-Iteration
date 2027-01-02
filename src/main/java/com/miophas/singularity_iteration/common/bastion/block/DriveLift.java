// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.view.Lift;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * 0.1.11.488 (BASTION IV): what a hatch does when there is another one of the same size right above or below it: they are a lift, and it has one deck. The floor that is cut out of the
 * lower one is the deck: it leaves, the plates shut under it, and where it comes it is the floor. Which landing it is at is all that is kept. Jump to go up, sneak to go down; a click
 * calls it. The rules are those of {@link LiftBlockEntity}.
 */
final class DriveLift {
    private static final int SNEAK = 4, LOOK = 40;

    private final DriveBlockEntity e;
    private boolean here, coming;
    /** Not kept: that it looks at its shaft; how many stops that has; until when it is wanted open and the lift is under way; what was asked for meanwhile. */
    private boolean asked = true, called;
    private int stops = 1, sneaks;
    /** Not kept: since when it finds fewer stops than it had. */
    private long fewer = -1;
    private long needed = Long.MIN_VALUE / 2, busy = Long.MIN_VALUE / 2;

    DriveLift(DriveBlockEntity e) { this.e = e; }

    /** It is a stop of a lift. */
    boolean more() { return stops > 1; }
    boolean here() { return here; }
    void ask() { asked = true; }
    void passes(long now) { needed = now; }
    boolean needs(long now) { return coming || now - needed >= 0 && now - needed <= 2; }
    void signal(boolean on) { if (on && more()) called = true; }

    void takes(DriveLift d) {
        here = d.here; coming = d.coming; called = d.called; busy = d.busy; needed = d.needed; stops = d.stops;
        d.here = d.coming = d.called = false;
        asked = true;
    }

    void waits(long until, boolean comes) {
        busy = until;
        if (comes == coming) return;
        coming = comes;
        e.sync();
    }

    // ------------------------------------------------------------------ the shaft
    /** All stops of this lift from the lowest to the highest. */
    private List<DriveBlockEntity> shaft() {
        Opening o = e.opening();
        List<DriveBlockEntity> all = new ArrayList<>(), out = new ArrayList<>();
        if (o == null || o.normal() != 1) return List.of(e);
        for (DriveBlockEntity d : Drives.near(e.getLevel(), e.getBlockPos(), Drives.REACH * 2, e.getLevel().getHeight())) {
            Opening q = d.opening();
            if (d.leads() && q.normal() == 1 && q.x() == o.x() && q.z() == o.z() && x(q) == x(o) && z(q) == z(o)) all.add(d);
        }
        all.sort(Comparator.comparingInt(d -> d.opening().y()));
        int i = all.indexOf(e);
        if (i < 0) return List.of(e);
        out.add(e);
        for (int k = i - 1; k >= 0 && near(all.get(k), out.getFirst()); k--) out.addFirst(all.get(k));
        for (int k = i + 1; k < all.size() && near(out.getLast(), all.get(k)); k++) out.add(all.get(k));
        return out;
    }

    private static boolean near(DriveBlockEntity low, DriveBlockEntity high) { int d = high.opening().y() - low.opening().y(); return d >= Lift.LEAST && d <= Lift.MOST; }
    private static int x(Opening o) { return o.axis() == 0 ? o.wide() : o.high(); }
    private static int z(Opening o) { return o.axis() == 0 ? o.high() : o.wide(); }

    private static AABB way(Opening o, double y0, double y1, double less) { return new AABB(o.x() + less, y0, o.z() + less, o.x() + x(o) - less, y1, o.z() + z(o) - less); }

    /** A block that stands in the way between two floors; null: there is none. */
    @Nullable
    private BlockPos inTheWay(List<DriveBlockEntity> all, int y0, int y1) {
        AABB way = way(e.opening(), y0, y1, .1);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(way.minX, way.minY, way.minZ), BlockPos.containing(way.maxX, way.maxY - .01, way.maxZ))) {
            BlockState b = e.getLevel().getBlockState(p);
            if (b.isAir()) continue;
            boolean own = false;
            for (DriveBlockEntity d : all) own |= d.opening().holds(p.getX(), p.getY(), p.getZ());
            if (!own) for (AABB box : b.getCollisionShape(e.getLevel(), p).toAabbs()) if (box.move(p).intersects(way)) return p.immutable();
        }
        return null;
    }

    // ------------------------------------------------------------------ to call it, and to go with it
    private static void say(@Nullable Player player, String what, Object... with) { DriveBlockEntity.say(player, "landing." + what, with); }

    /** A click: the deck comes here; when it is here it goes on to the next stop, and from the highest to the lowest. */
    void use(ServerPlayer player) {
        if (!here) { call(player); return; }
        List<DriveBlockEntity> all = shaft();
        int i = all.indexOf(e);
        all.get(i + 1 < all.size() ? i + 1 : 0).lift.call(player);
    }

    /** From the deck, one stop up or down. */
    private void go(@Nullable Player player, int way) {
        List<DriveBlockEntity> all = shaft();
        int to = all.indexOf(e) + way;
        if (here && to >= 0 && to < all.size()) all.get(to).lift.call(player);
    }

    private void call(@Nullable Player player) {
        List<DriveBlockEntity> all = shaft();
        if (here || all.size() < 2) return;
        if (player != null && !e.admits(player) && !player.hasPermissions(2)) { DriveBlockEntity.say(player, "gate.not_owner"); return; }      // by whatever way he asks for it
        long now = e.getLevel().getGameTime();
        for (DriveBlockEntity d : all) if (now < d.lift.busy) { called = true; return; }      // it is under way: after that
        called = false;
        DriveBlockEntity at = null;
        for (DriveBlockEntity d : all) if (d.lift.here) at = d;
        if (at == null) return;
        int a = at.floor(), b = e.floor();
        BlockPos wall = inTheWay(all, Math.min(a, b), Math.max(a, b) + 2);
        if (wall != null) { say(player, "blocked", wall.getX(), wall.getY(), wall.getZ()); return; }
        if (b < a && !e.getLevel().getEntitiesOfClass(LivingEntity.class, way(e.opening(), b - 1, a - .6, 0), q -> !q.isSpectator() && q.getY() < a - .6).isEmpty()) { say(player, "somebody"); return; }
        Lift lift = Lift.of(a, b);
        List<BlockPos> places = new ArrayList<>();
        int wait = 0;
        for (DriveBlockEntity d : all) if (d != at && d.floor() >= Math.min(a, b) && d.floor() <= Math.max(a, b)) wait = Math.max(wait, lift.waits(d.floor(), d.ahead(), Opening.PASS, d == e));
        for (DriveBlockEntity d : all) {
            places.add(d.getBlockPos());
            d.lift.busy = now + wait + lift.arrives() + Lift.STAYS + 2;
        }
        coming = true;
        e.sync();
        Way w = Way.of(e.opening());
        e.getLevel().addFreshEntity(new LiftEntity(e.getLevel(), new Vec3(w.mx(), a, w.mz()), x(e.opening()), z(e.opening()), lift, wait, at.getBlockPos(), e.getBlockPos(), places));
    }

    // ------------------------------------------------------------------ what the deck says while it goes
    void leaves() {
        if (!here) return;
        here = false;
        e.jump(true);
    }

    void arrives() {
        here = true;
        coming = false;
        if (e.opening() != null) { e.jump(false); up(); }
    }

    void up() {
        if (e.opening() == null || e.getLevel() == null) return;
        for (LivingEntity q : e.getLevel().getEntitiesOfClass(LivingEntity.class, way(e.opening(), e.floor() - 2, e.floor() - .05, 0), q -> !q.isSpectator() && !q.isPassenger()))
            if (!(q instanceof Player) ? q.getY() < e.floor() - .05 : q.getY() < e.floor() - 1.4) q.teleportTo(q.getX(), e.floor() + .01, q.getZ());      // what is known of a player is a moment old
    }

    // ------------------------------------------------------------------ what it does
    /** True when this is a stop of a lift. */
    boolean tick(long now) {
        if (asked || (now + e.getBlockPos().asLong()) % LOOK == 0) { asked = false; settle(now); }
        if (!more()) return false;
        if (called && !here && now >= busy) call(null);
        if (here) steps();
        else if (e.how() == Cell.OPEN) LiftStop.soft(e.getLevel(), way(e.opening(), e.floor() - 1 - Lift.LEAST, e.floor() + 2, 0));
        return true;
    }

    /** One deck to a lift: a new one has it at its lowest stop; two that became one lose the upper one; one that was under way when the world stopped has come. */
    private void settle(long now) {
        Opening o = e.opening();
        if (o == null || !Drives.loaded(e.getLevel(), o.x() - 1, o.z() - 1, o.x() + x(o), o.z() + z(o))) return;
        List<DriveBlockEntity> all = shaft();
        for (DriveBlockEntity d : all) if (now < d.lift.busy) return;
        if (all.size() >= stops) fewer = -1;
        else if (fewer < 0 || now < fewer) { fewer = now; return; }
        else if (now - fewer < LOOK) return;      // one of them may only not be awake yet, and the deck is where it is
        for (DriveBlockEntity d : all) if (d.lift.stops != all.size()) { d.lift.stops = all.size(); d.sync(); }
        if (all.size() < 2) { if (here || coming) { here = coming = false; e.sync(); } return; }
        DriveBlockEntity at = null, to = null;
        for (DriveBlockEntity d : all) {
            if (d.lift.coming) to = d;
            if (d.lift.here) { if (at == null) at = d; else { d.lift.here = false; d.sync(); } }
        }
        if (at == null) at = to != null ? to : all.getFirst();
        for (DriveBlockEntity d : all) if (d.lift.coming) { d.lift.coming = false; d.sync(); }
        if (!at.lift.here) at.lift.arrives();
        else if (at.how() != Cell.SHUT) at.jump(false);
    }

    /** Somebody on the deck sneaks, and means it. */
    private void steps() {
        ServerPlayer who = null;
        for (Player p : e.getLevel().players())
            if (p instanceof ServerPlayer q && q.isShiftKeyDown() && !q.isSpectator() && !q.getAbilities().flying && q.onGround() && on(q.position())) who = q;
        sneaks = who == null ? 0 : sneaks + 1;
        if (sneaks == SNEAK && e.getLevel().getGameTime() >= busy) go(who, -1);
    }

    private boolean on(Vec3 feet) { return way(e.opening(), e.floor() - .1, e.floor() + .6, 0).contains(feet); }

    // ------------------------------------------------------------------ what the lattice reads of it
    private static Component says(String what, Object... with) { return Component.translatable("lattice.mio_icif.landing." + what, with); }

    void read(LatticeReport report, ServerPlayer viewer) {
        List<DriveBlockEntity> all = shaft();
        boolean goes = false;
        int deck = -1;
        for (int i = 0; i < all.size(); i++) {
            goes |= e.getLevel().getGameTime() < all.get(i).lift.busy;
            if (all.get(i).lift.here) deck = i;
        }
        report.status(goes ? MachineStatus.RUNNING : MachineStatus.OFF, goes || deck < 0 ? says("goes") : here ? says("here") : says("at", deck + 1));
        report.row(says("floor"), Component.literal(all.indexOf(e) + 1 + " / " + all.size()));
        if (!report.inDepth()) return;
        for (int i = 1; i < all.size(); i++) {
            BlockPos wall = inTheWay(all, all.get(i - 1).floor(), all.get(i).floor() + 2);
            if (wall != null) report.finding(Certainty.CONFIRMED, Severity.FAULT, says("wall"), says("wall.do"), wall);
        }
        AABB way = way(e.opening(), all.getFirst().floor(), all.getLast().floor() + 3, 0);
        report.zone(new LatticeZone("shaft", says("shaft"), new BoundingBox((int) way.minX, (int) way.minY, (int) way.minZ, (int) way.maxX - 1, (int) way.maxY - 1, (int) way.maxZ - 1), ZoneState.WHOLE, 1, goes));
        if (goes) return;
        if (here) report.action("next", says("next"), false, () -> { e.use(viewer); return Component.empty(); });
        else report.action("call", says("call"), false, () -> { call(viewer); return Component.empty(); });
    }

    void state(StateIO s) {
        here = s.opt("Here", here, false, StateIO.SYNC);
        coming = s.opt("Coming", coming, false);
        stops = s.opt("Stops", stops, 1, StateIO.SYNC);
    }

    /** A jump on the deck, on the spot: whoever runs across it just jumps. */
    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
    static final class Jumps {
        private Jumps() { }

        private static final double STANDS = .09;

        @SubscribeEvent
        static void up(LivingEvent.LivingJumpEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || p.isPassenger() || p.isShiftKeyDown() || p.getKnownMovement().horizontalDistance() > STANDS) return;
            BlockPos at = BlockPos.containing(p.getX(), p.getY() - .2, p.getZ());
            if (!(p.level().getBlockState(at).getBlock() instanceof LeafBlock)) return;
            DriveBlockEntity d = Drives.of(p.level(), at);
            if (d != null && d.lift.more() && d.lift.here && d.lift.on(p.position()) && p.level().getGameTime() >= d.lift.busy) d.lift.go(p, 1);
        }
    }
}
