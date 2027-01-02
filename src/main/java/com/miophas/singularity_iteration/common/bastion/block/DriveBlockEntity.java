// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.cube.Cell;
import com.miophas.singularity_iteration.common.bastion.cube.Finder;
import com.miophas.singularity_iteration.common.bastion.cube.Opening;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.house.OwnedPart;
import com.miophas.singularity_iteration.common.bastion.house.Passage;
import com.miophas.singularity_iteration.common.bastion.plan.Net;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.ILatticeSubject;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * 0.1.11.488 (BASTION IV): a drive and what it opens. It reads from the blocks around it which opening is meant ({@link Finder}) and looks again only when one of them changed. A way
 * through a wall opens for who comes and shuts behind him; a hatch does what it is told, and opens by itself for who flies; two hatches one above the other are a lift ({@link DriveLift}).
 *
 * <p>While the plates move the blocks are still a wall; from half way on they let one through; and they are a wall again when the plates are quite shut, not before. Whoever stands in
 * between makes them open once more. Nothing of it can be lost: taken apart in the middle of a movement, every block is where it was.
 *
 * <p>Several drives at one opening are one: the one with the lowest place works it, and the others say to it what is said to them.
 */
public final class DriveBlockEntity extends StatefulBlockEntity implements OwnedPart, Passage, LiftStop, ILatticeSubject {
    /** Ticks: between two looks; that a way stays open after the last one went; before it tries again to shut; that one click is one click; until it looks again at what was not loaded. */
    private static final int LOOK = 3, STAYS = 14, AGAIN = 20, CLICK = 6, HATCH_STAYS = 40, LATER = 40;
    /** Blocks within which somebody may be about to come; at which a Wingman that plans its way takes what is shut for a way. */
    private static final double FAR = 48, PLANS = 3;

    @Nullable private Opening opening;
    private Finder.Why why = Finder.Why.NOTHING;
    private boolean leads, opens, held, powered, closed;
    private float from;
    private long since;
    /** Not kept: that it looks again at the blocks, and when at the earliest; that it looks for a signal; when somebody last had need of it; until when it does not try to shut. */
    private boolean asked = true, signal = true, unloads;
    private long not = Long.MIN_VALUE / 2, seen = Long.MIN_VALUE / 2, waits = Long.MIN_VALUE / 2, pressed = Long.MIN_VALUE / 2;
    /** Not kept: its owner gave an order: it is open from then until then ({@link House#rouse}). */
    private long ready = Long.MAX_VALUE, until = Long.MIN_VALUE;
    @Nullable private UUID owner, pressedBy;
    private String ownerName = "";
    final DriveLift lift = new DriveLift(this);

    public DriveBlockEntity(BlockPos pos, BlockState state) { super(BastionRegistry.DRIVE_ENTITY.get(), pos, state); }

    /** What it opens; null: nothing. */
    @Nullable public Opening opening() { return opening; }
    public Finder.Why why() { return why; }
    /** It is the one of the drives at this opening that works it. */
    public boolean leads() { return leads && opening != null; }

    /** How open it is now: 0 shut, 1 open. In time: how that looks says {@link Opening}. */
    public float at(long now, float partial) { return opening == null ? 0 : Mth.clamp(from + (opens ? 1 : -1) * Math.max(0, now - since + partial) / opening.ticks(), 0, 1); }

    /** Ticks until the plates stand still; 0: they do. */
    public float left(long now, float partial) { return opening == null ? 0 : (opens ? 1 - at(now, partial) : at(now, partial)) * opening.ticks(); }

    /** Ticks since it was last told to open or to shut. */
    public long age(long now) { return now - since; }
    public long since() { return since; }
    public float from() { return from; }

    @Override public boolean held() { return held; }
    @Override public boolean powered() { return powered; }
    @Override public boolean closed() { return closed; }
    @Override public boolean opens() { return opens; }
    @Override public boolean roof() { return opening != null && opening.normal() == 1; }
    @Override public boolean flies() { return roof() && opens && !held && !powered && !lift.more(); }

    // ------------------------------------------------------------------ whose it is
    void claim(Player player) { if (!(player instanceof FakePlayer)) builtFor(player.getUUID(), player.getScoreboardName()); }

    @Override
    public void builtFor(UUID who, String name) {
        if (owner != null) return;
        owner = who;
        ownerName = name;
        setChanged();
        House.here(this, owner, Net.Kind.GATE);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        unloads = false;
        Drives.here(this);
        if (level != null && !level.isClientSide && opening != null) {
            for (DriveBlockEntity d : mates()) if (d != this && d.leads && leads) (d.worldPosition.compareTo(worldPosition) < 0 ? this : d).yields();      // another one stood in for this while it was not here
            lift.ask();
        }
        House.here(this, owner, Net.Kind.GATE);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloads = true;
        Drives.gone(this);
        House.sleeps(this);
    }

    @Override
    public void setRemoved() {
        Drives.gone(this);
        if (!unloads) House.gone(this);
        super.setRemoved();
    }

    @Override public boolean belongsTo(Player player) { return owner != null && owner.equals(player.getUUID()); }

    private boolean mine(Player player) { return owner == null || owner.equals(player.getUUID()); }

    /** Everybody, until its owner keeps it for himself and his team. */
    boolean admits(@Nullable Player player) {
        if (!closed) return true;
        if (player == null || mine(player)) return player != null;
        PlayerTeam team = player.level().getScoreboard().getPlayersTeam(ownerName);
        return team != null && team == player.getTeam();
    }

    private boolean admits(WingmanEntity w) { return !closed || w.owner() != null && (w.owner().equals(owner) || level != null && admits(level.getPlayerByUUID(w.owner()))); }

    /** True when {@code w}, still some way off, need not fly round this: it will open for it. Nearer than that it is a wall until it lets one through. */
    boolean lets(WingmanEntity w) {
        if (opening == null || !admits(w)) return false;
        Way way = Way.of(opening);
        double y = w.getY() + w.getBbHeight() / 2 - way.y0();
        return (roof() ? Math.abs(y) : Math.hypot(w.getX() - way.mx(), w.getZ() - way.mz())) > PLANS + (roof() ? 0 : way.hi()[0]);
    }

    @Override
    public void expects(Vec3 from, Vec3 to, int ticks) {
        if (level != null && leads() && roof() && Way.of(opening).crosses(from.x, from.y, from.z, to.x, to.y, to.z)) seen = Math.max(seen, level.getGameTime() + Math.max(0, ticks - HATCH_STAYS));
    }

    @Override
    public void readies(long from, long until) {
        if (!leads() || roof() || closed) return;      // what he keeps for himself does not open for others because he called for something
        if (level != null && this.until <= level.getGameTime()) ready = Long.MAX_VALUE;
        ready = Math.min(ready, from);
        this.until = Math.max(this.until, until);
    }

    // ------------------------------------------------------------------ a click
    static void say(@Nullable Player player, String what, Object... with) { if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif." + what, with), true); }

    /** A way through a wall stays open, or works by itself again; a hatch opens or shuts; a lift comes. Its owner, sneaking: who may pass. */
    @Override
    public void use(ServerPlayer player) {
        if (level == null || player.isSpectator()) return;
        if (opening == null) { say(player, "drive." + why.name().toLowerCase(Locale.ROOT)); return; }
        DriveBlockEntity first = first();
        if (first == null) return;
        if (first != this) { first.use(player); return; }
        long now = level.getGameTime();
        boolean again = player.getUUID().equals(pressedBy) && now - pressed >= 0 && now - pressed < CLICK;
        pressedBy = player.getUUID();
        pressed = now;
        if (again) return;
        if (!admits(player) && !player.hasPermissions(2)) { say(player, "gate.not_owner"); return; }
        if (player.isSecondaryUseActive()) {
            if (!mine(player) && !player.hasPermissions(2)) { say(player, "gate.not_owner"); return; }
            claim(player);
            closed = !closed;
            sync();
            say(player, closed ? "gate.closed" : "gate.all");
            return;
        }
        if (lift.more()) { lift.use(player); return; }
        held = !held;
        sync();
        if (roof()) { if (!held && powered) say(player, "gate.signal"); }
        else say(player, held ? "gate.held" : powered ? "gate.powered" : "gate.self");
    }

    /** Blocks near it changed: it looks again at what it opens. */
    void ask() { asked = true; }

    /** Something changed beside it: it looks for a signal, and says so to who works the opening. */
    void signals() {
        signal = true;
        DriveBlockEntity first = first();
        if (first != null) first.signal = true;
    }

    /** All the drives at its opening. */
    private List<DriveBlockEntity> mates() {
        if (opening == null || level == null) return List.of(this);
        List<DriveBlockEntity> out = new ArrayList<>();
        for (DriveBlockEntity d : Drives.near(level, worldPosition, Drives.REACH, Drives.REACH)) if (same(d.opening, opening)) out.add(d);
        return out;
    }

    private static boolean same(@Nullable Opening a, Opening b) { return a != null && a.normal() == b.normal() && a.x() == b.x() && a.y() == b.y() && a.z() == b.z(); }

    @Nullable
    private DriveBlockEntity first() {
        if (leads) return this;
        for (DriveBlockEntity d : mates()) if (d.leads) return d;
        return null;
    }

    private void yields() {
        leads = false;
        sync();
    }

    /** 0.1.11.491: this one works the opening from now on: whose it is, who may pass and what was said to it stay as they are. */
    private void takes(DriveBlockEntity d) {
        if (d.owner != null) { owner = d.owner; ownerName = d.ownerName; }
        held = d.held;
        closed = d.closed;
        powered = d.powered;
        opens = d.opens;
        from = d.from;
        since = d.since;
        lift.takes(d.lift);
        d.leads = false;
        d.setChanged();
    }

    // ------------------------------------------------------------------ what it opens
    private BlockPos cell(Opening o, int i, int j) { return new BlockPos(o.cell(i, j, 0), o.cell(i, j, 1), o.cell(i, j, 2)); }

    private boolean loaded(Opening o) { return level.hasChunksAt(cell(o, 0, 0), cell(o, o.wide() - 1, o.high() - 1)); }

    /** What is meant now, from the blocks. */
    private void seek(long now) {
        int r = Drives.REACH;
        if (!Drives.loaded(level, worldPosition.getX() - r, worldPosition.getZ() - r, worldPosition.getX() + r, worldPosition.getZ() + r)) { not = now + LATER; return; }
        asked = false;
        Finder f = Finder.of(Cubes.field(level), worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        Opening had = opening, is = f.opening();
        why = f.why();
        if (is != null) for (DriveBlockEntity d : Drives.near(level, worldPosition, r, r)) if (d != this && d.leads() && !same(d.opening, is) && d.opening.meets(is)) {      // a block is part of one door only: of the one that was there
            is = null;
            why = Finder.Why.ROOM;
            break;
        }
        opening = is;
        boolean first = is != null, was = leads;
        if (is != null) for (DriveBlockEntity d : mates()) if (d != this && !d.isRemoved() && d.worldPosition.compareTo(worldPosition) < 0) first = false;
        if (first && !was) for (DriveBlockEntity d : mates()) if (d != this && d.leads) { takes(d); d.sync(); }
        leads = first;
        if (had != null && (is == null || !is.equals(had))) release(had);
        if (leads && (!was || !is.equals(had))) {
            int how = how();
            opens = how == Cell.OPEN;
            from = opens ? 1 : 0;
            since = now;
            set(opens ? Cell.OPEN : Cell.SHUT);
        }
        if (leads != was || !java.util.Objects.equals(had, is)) {
            signal = true;
            lift.ask();
            sync();
            for (DriveBlockEntity d : Drives.near(level, worldPosition, Drives.REACH, Drives.REACH)) if (d != this) d.ask();      // what opens beside another one shares the room between them
        }
    }

    /** It is taken away. */
    void lets() {
        Opening had = opening;
        DriveBlockEntity next = null;
        if (leads()) for (DriveBlockEntity d : mates()) if (d != this && !d.isRemoved() && (next == null || d.worldPosition.compareTo(next.worldPosition) < 0)) next = d;
        if (next != null) {
            next.takes(this);
            next.leads = true;
            next.sync();
        }
        opening = null;
        leads = false;
        Drives.gone(this);
        if (had != null && level != null) release(had);
    }

    /** The blocks are what they were. Where somebody may stand in them that takes a moment. */
    private void release(Opening o) {
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) {
            BlockPos at = cell(o, i, j);
            if (!level.isLoaded(at)) continue;
            BlockState s = level.getBlockState(at);
            if (!(s.getBlock() instanceof LeafBlock b) || s.getValue(LeafBlock.GAP) == 0 || opening != null && leads && opening.holds(at.getX(), at.getY(), at.getZ())) continue;
            if (LeafBlock.how(s) == Cell.OPEN) level.scheduleTick(at, b, 2);
            else if (Drives.of(level, at) == null) level.setBlock(at, b.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** What its blocks are now: {@link Cell#SHUT}, {@link Cell#MOVES} or {@link Cell#OPEN}. */
    int how() {
        BlockState s = level.getBlockState(cell(opening, 0, 0));
        return s.getBlock() instanceof LeafBlock ? LeafBlock.how(s) : Cell.PLAIN;
    }

    void set(int how) {
        Opening o = opening;
        if (o == null || !loaded(o)) return;
        int gap = LeafBlock.gap(o.normal(), o.axis(), how);
        for (int i = 0; i < o.wide(); i++) for (int j = 0; j < o.high(); j++) {
            BlockPos at = cell(o, i, j);
            BlockState s = level.getBlockState(at);
            if (s.getBlock() instanceof LeafBlock && s.getValue(LeafBlock.GAP) != gap) level.setBlock(at, s.setValue(LeafBlock.GAP, gap), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    // ------------------------------------------------------------------ what it does
    void tick(long now) {
        if (level == null) return;
        if (now < since - 200) { since = now; not = now; setChanged(); }      // the clock of the world was set back
        if (asked && now >= not && left(now, 0) <= 0) seek(now);
        if (!leads()) return;
        if (signal) {
            signal = false;
            boolean p = false;
            for (DriveBlockEntity d : mates()) p |= level.hasNeighborSignal(d.worldPosition);
            if (p != powered) { powered = p; lift.signal(p); sync(); }
        }
        boolean hatch = roof(), shaft = hatch && lift.tick(now);
        int how = how();
        if (seen > now + 1200) seen = now;
        if (!(shaft && lift.here()) && (now + worldPosition.asLong()) % LOOK == 0 && someone(hatch, shaft)) seen = Math.max(seen, now);
        boolean want = shaft ? !lift.here() && (lift.needs(now) || now - seen < HATCH_STAYS && now >= seen - AGAIN) : held || powered || now >= ready && now < until || now - seen < (hatch ? HATCH_STAYS : STAYS);
        float at = at(now, 0);
        if (want != opens && (want || now >= waits)) {
            if (!want && how == Cell.OPEN && blocked()) waits = now + AGAIN;
            else go(want);
        } else if (!opens && how == Cell.OPEN && blocked()) {      // somebody is in between
            waits = now + AGAIN;
            go(true);
        }
        how = how();
        if (opens && how != Cell.OPEN) set(at >= Opening.PASS ? Cell.OPEN : Cell.MOVES);
        else if (!opens && how != Cell.SHUT && at(now, 0) <= 0) set(Cell.SHUT);
    }

    private void go(boolean to) {
        long now = level.getGameTime();
        from = at(now, 0);
        opens = to;
        since = now;
        sync();
    }

    /** Client: it is a stop of a lift; the deck is here. */
    public boolean landing() { return lift.more(); }

    /** At once: the deck that was the floor here has become a thing that moves, or is the floor now. */
    void jump(boolean to) {
        opens = to;
        from = to ? 1 : 0;
        since = level.getGameTime();
        set(to ? Cell.OPEN : Cell.SHUT);
        sync();
    }

    private AABB around(double more) {
        Way w = Way.of(opening);
        double x = opening.normal() == 0 ? .5 : w.hi()[0], z = opening.normal() == 0 ? w.hi()[0] : w.hi()[2];
        return new AABB(w.mx() - x - more, w.y0() - more, w.mz() - z - more, w.mx() + x + more, w.y0() + w.hi()[1] + more, w.mz() + z + more);
    }

    private boolean blocked() {
        Way w = Way.of(opening);
        return !level.getEntities((Entity) null, around(.5), e -> !e.isSpectator() && (e instanceof LivingEntity || e.isVehicle()) && w.blocked(e.getX(), e.getY(), e.getZ(), e.getBbWidth() / 2, e.getBbHeight())).isEmpty();
    }

    /** Somebody who may pass is about to. */
    private boolean someone(boolean hatch, boolean shaft) {
        Way w = Way.of(opening);
        int soon = Math.round(opening.ticks()) + 6;
        boolean near = false;
        for (Player p : level.players()) {
            if (p.isSpectator() || p.distanceToSqr(w.mx(), w.y0(), w.mz()) > FAR * FAR) continue;
            near = true;
            if (!admits(p)) continue;
            Entity e = hatch ? p : p.getRootVehicle();
            Vec3 v = p.getKnownMovement();
            if (hatch ? (p.getAbilities().flying || p.isFallFlying()) && falls(w, e, v, soon) : w.comes(e.getX(), e.getY(), e.getZ(), v.x, v.y, v.z, e.getBbHeight(), soon)) return true;      // who jumps under a roof does not want to go through it
        }
        if (!near) return false;
        for (WingmanEntity e : level.getEntitiesOfClass(WingmanEntity.class, around(24))) {
            Vec3 v = e.getDeltaMovement();
            if (admits(e) && (hatch ? !e.onGround() && falls(w, e, v, soon) : w.comes(e.getX(), e.getY(), e.getZ(), v.x, v.y, v.z, e.getBbHeight(), soon))) return true;
        }
        return false;
    }

    private static boolean falls(Way w, Entity e, Vec3 v, int soon) { return w.falls(e.getX(), e.getY(), e.getZ(), v.x, v.y, v.z, e.getBbHeight(), soon); }

    void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ------------------------------------------------------------------ a stop of a lift
    @Override public int floor() { return opening == null ? worldPosition.getY() + 1 : opening.y() + 1; }
    @Override public boolean here() { return lift.here(); }
    @Override public void passes(long now) { lift.passes(now); }
    @Override public int ahead() { return opening == null ? 14 : Math.round(opening.ticks()); }
    @Override public void leaves() { lift.leaves(); }
    @Override public void arrives() { lift.arrives(); }
    @Override public void up() { lift.up(); }
    @Override public void waits(long until, boolean comes) { lift.waits(until, comes); }
    @Nullable @Override public LiftStop works() { return opening == null ? null : first(); }

    // ------------------------------------------------------------------ what the lattice reads of it
    private static Component says(String what, Object... with) { return Component.translatable("lattice.mio_icif.drive." + what, with); }

    @Override public LatticeCategory latticeCategory() { return LatticeCategory.LOGISTICS; }

    @Override
    public void readLattice(LatticeReport report, ServerPlayer viewer) {
        if (level == null) return;
        if (opening == null) {
            String w = why.name().toLowerCase(Locale.ROOT);
            report.status(MachineStatus.OFF, says("none"));
            report.finding(Certainty.CONFIRMED, Severity.WAIT, says(w), says(w + ".do"), null);
            return;
        }
        DriveBlockEntity first = first();
        if (first != null && first != this) { first.readLattice(report, viewer); return; }
        boolean moves = left(level.getGameTime(), 0) > 0;
        Opening o = opening;
        if (lift.more()) lift.read(report, viewer);
        else report.status(moves ? MachineStatus.RUNNING : MachineStatus.OFF, says(moves ? opens ? "opens" : "shuts" : opens ? "open" : "shut"));
        int w = o.axis() == 1 ? o.high() : o.wide(), h = o.axis() == 1 ? o.wide() : o.high();
        report.row(says(roof() ? "hatch" : "door"), Component.literal(w + " × " + h));
        if (!report.inDepth()) return;
        report.zone(new LatticeZone("opening", says(roof() ? "hatch" : "door"), BoundingBox.fromCorners(cell(o, 0, 0), cell(o, o.wide() - 1, o.high() - 1)), ZoneState.WHOLE, 1, moves));
        if (!lift.more()) report.action("use", says(held ? roof() ? "close" : "self" : roof() ? "open.do" : "hold"), false, () -> { use(viewer); return Component.empty(); });
    }

    // ------------------------------------------------------------------ on disk and on the way to the client
    @Override
    protected void state(StateIO s) {
        super.state(s);
        held = s.opt("Held", held, false, StateIO.SYNC);
        closed = s.opt("Closed", closed, false, StateIO.SYNC);
        powered = s.opt("Powered", powered, false, StateIO.SYNC);
        owner = s.opt("Owner", owner, StateIO.SYNC);
        ownerName = s.opt("OwnerName", ownerName, "");
        leads = s.opt("Leads", leads, false, StateIO.SYNC);
        opens = s.opt("Opens", opens, false, StateIO.SYNC);
        from = s.opt("From", from, 0F, StateIO.SYNC);
        since = s.opt("Since", since, 0L, StateIO.SYNC);
        s.beside(tag -> {
            Opening o = opening;
            tag.putIntArray("Opening", o == null ? new int[0] : new int[]{o.x() - worldPosition.getX(), o.y() - worldPosition.getY(), o.z() - worldPosition.getZ(), o.normal(), o.axis(), o.wide(), o.high(), o.plates(), o.ends()});
            tag.putByte("Why", (byte) why.ordinal());
        }, tag -> {
            int[] v = tag.getIntArray("Opening");
            opening = v.length < 9 ? null : new Opening(v[0] + worldPosition.getX(), v[1] + worldPosition.getY(), v[2] + worldPosition.getZ(), Mth.clamp(v[3], 0, 2), Mth.clamp(v[4], 0, 2), Mth.clamp(v[5], 1, Opening.WIDEST), Mth.clamp(v[6], 1, Opening.WIDEST), Mth.clamp(v[7], 1, Opening.MOST), Mth.clamp(v[8], 1, 3));
            why = Finder.Why.values()[Mth.clamp(tag.getByte("Why"), 0, Finder.Why.values().length - 1)];
        }, StateIO.SYNC);
        lift.state(s);
        if (s.loading()) Ear.news(this);
    }
}
