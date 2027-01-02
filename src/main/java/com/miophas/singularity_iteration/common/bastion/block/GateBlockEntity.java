// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.build.Way;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.house.OwnedPart;
import com.miophas.singularity_iteration.common.bastion.house.Passage;
import com.miophas.singularity_iteration.common.bastion.plan.Net;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * 0.1.11.470 (BASTION): what a {@link GateBlock} is doing. A way through a wall opens for who comes and shuts behind him; a roof does what it is told, and its strips side by side do
 * it together, from the middle outwards. It lets one through as soon as it is half open, and it is a wall again when it is quite shut and not before; whoever stands in it
 * meanwhile makes it open once more.
 */
public final class GateBlockEntity extends StatefulBlockEntity implements OwnedPart, Passage {
    /** Ticks: between two looks; that a way stays open after the last one went; before it tries again to shut; that one click is one click. */
    private static final int LOOK = 3, STAYS = 14, AGAIN = 20, CLICK = 6, ROOF_STAYS = 40;
    /** How many strips of roof go together, at most, to each side; ticks from one to the next. */
    private static final int STRIPS = 32;
    /** Blocks within which somebody may be about to come. */
    private static final double FAR = 48;

    private boolean opens, held, powered, told, closed, asked = true;
    private float from;
    private long since;
    /** Not kept: when somebody last had need of it; until when it does not try to shut. */
    private long seen = Long.MIN_VALUE / 2, waits = Long.MIN_VALUE / 2, pressed = Long.MIN_VALUE / 2;
    private boolean unloads;
    @Nullable private UUID owner, pressedBy;
    private String ownerName = "";

    public GateBlockEntity(BlockPos pos, BlockState state) {
        super(BastionRegistry.GATE_ENTITY.get(), pos, state);
        opens = state.getValue(GateBlock.OPEN);
        from = opens ? 1 : 0;
    }

    /** Where it stands; null: its block is gone. */
    @Nullable
    public Stand stand() { return getBlockState().getBlock() instanceof GateBlock b ? b.stand(getBlockState(), worldPosition) : null; }

    /** How open it is now: 0 shut, 1 open. */
    public float at(Leaves l, long now, float partial) { return l.at(opens, from, now - since + partial); }

    /** 0.1.11.484: ticks until its leaves stand still; 0: they do. */
    public float left(Leaves l, long now, float partial) { return l.left(opens, from, now - since + partial); }

    /** What is said of it: it is kept open by hand; redstone keeps it open; it opens for its own people only. */
    @Override public boolean held() { return held; }
    @Override public boolean powered() { return powered; }
    @Override public boolean closed() { return closed; }
    @Override public boolean opens() { return opens; }
    /** A roof that is open only because somebody flies through. */
    @Override public boolean flies() { return roof() && opens && !told; }

    // ------------------------------------------------------------------ whose it is
    void claim(Player player) {
        if (!(player instanceof FakePlayer)) builtFor(player.getUUID(), player.getScoreboardName());
    }

    @Override
    public void builtFor(UUID who, String name) {
        if (owner != null) return;
        owner = who;
        ownerName = name;
        setChanged();
        if (roof()) House.here(this, owner, Net.Kind.GATE);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        unloads = false;
        if (roof()) House.here(this, owner, Net.Kind.GATE);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloads = true;
        House.sleeps(this);
    }

    @Override
    public void setRemoved() {
        if (!unloads) House.gone(this);
        super.setRemoved();
    }

    /** True when it is his, and not only open to him. */
    @Override public boolean belongsTo(Player player) { return owner != null && owner.equals(player.getUUID()); }

    private boolean mine(Player player) { return owner == null || owner.equals(player.getUUID()); }

    /** Everybody, until its owner keeps it for himself and his team. */
    private boolean admits(@Nullable Player player) {
        if (!closed) return true;
        if (player == null || mine(player)) return player != null;
        PlayerTeam team = player.level().getScoreboard().getPlayersTeam(ownerName);
        return team != null && team == player.getTeam();
    }

    private boolean admits(WingmanEntity w) { return !closed || w.owner() != null && (w.owner().equals(owner) || level != null && admits(level.getPlayerByUUID(w.owner()))); }

    /** Blocks at which a Wingman that plans its way takes a shut gate for a way: it will open for it. Nearer than that it is a wall until it lets one through. */
    private static final double PLANS = 3;

    /** True when {@code w}, still some way off, need not fly round this gate. */
    boolean lets(WingmanEntity w) {
        Stand s = stand();
        if (s == null || !admits(w)) return false;
        boolean roof = roof();
        double x = w.getX() - s.mx(), z = w.getZ() - s.mz(), y = w.getY() + w.getBbHeight() / 2 - s.y();
        return (roof ? Math.abs(y) : Math.hypot(x, z)) > PLANS + (roof ? 0 : s.kind().w() / 2.);
    }

    /** Something of its owner goes out or comes in along this line in a moment. */
    @Override public void expects(Vec3 from, Vec3 to, int ticks) {
        Stand s = stand();
        Way w = s == null ? null : Way.of(s);
        if (level != null && w != null && roof() && w.crosses(from.x, from.y, from.z, to.x, to.y, to.z)) seen = Math.max(seen, level.getGameTime() + Math.max(0, ticks - ROOF_STAYS));
    }

    private static void say(Player player, String what) { player.displayClientMessage(Component.translatable("message.mio_icif.gate." + what), true); }

    /** A click: a way through a wall stays open, or works by itself again; a roof opens or shuts. Its owner, sneaking: who may pass. */
    @Override public void use(ServerPlayer player) {
        if (level == null || player.isSpectator()) return;
        long now = level.getGameTime();
        boolean again = player.getUUID().equals(pressedBy) && now - pressed >= 0 && now - pressed < CLICK;
        pressedBy = player.getUUID();
        pressed = now;
        if (again) return;
        if (!admits(player) && !player.hasPermissions(2)) { say(player, "not_owner"); return; }
        if (player.isSecondaryUseActive()) {
            if (!mine(player) && !player.hasPermissions(2)) { say(player, "not_owner"); return; }
            claim(player);
            boolean to = !closed;
            for (GateBlockEntity g : together()) { g.closed = to; g.sync(); }
            say(player, to ? "closed" : "all");
            return;
        }
        boolean to = roof() ? !told : !held;
        for (GateBlockEntity g : together()) { g.held = to; g.sync(); }
        if (roof()) {
            command();
            if (told && !to) say(player, "signal");
        } else say(player, to ? "held" : powered ? "powered" : "self");
    }

    /** Something changed beside it: it will look for a signal. */
    void ask() { asked = true; }

    // ------------------------------------------------------------------ the strips of a roof
    @Override public boolean roof() { return getBlockState().getBlock() instanceof GateBlock b && b.kind().family() == Kit.Family.ROOF; }

    /** Those that go with it, from one end to the other. */
    private List<GateBlockEntity> together() {
        Stand s = stand();
        if (s == null || level == null || !roof()) return List.of(this);
        List<GateBlockEntity> out = new ArrayList<>();
        for (int side = -1; side < 2; side += 2) {
            if (side > 0) out.add(this);
            for (int i = 1; i <= STRIPS; i++) {
                double a = Math.toRadians(s.kind().yaw(s.turn())), far = side * i * s.kind().w(), x = s.mx() + Math.cos(a) * far, z = s.mz() - Math.sin(a) * far;
                GateBlockEntity g = GateBlock.gate(level, BlockPos.containing(x, s.y(), z));      // it may be turned the other way round: that is the same
                Stand t = g == null || !g.roof() ? null : g.stand();
                if (t == null || t.y() != s.y() || Math.abs(t.mx() - x) > .1 || Math.abs(t.mz() - z) > .1) break;
                if (side < 0) out.addFirst(g); else out.add(g);
            }
        }
        return out;
    }

    /** One word for all of them: open when a hand or a signal wants one of them open. */
    private void command() {
        List<GateBlockEntity> all = together();
        boolean to = false;
        for (GateBlockEntity g : all) to |= g.held || g.powered;
        double middle = (all.size() - 1) / 2.;
        for (int i = 0; i < all.size(); i++) {
            GateBlockEntity g = all.get(i);
            if (g.told == to) continue;
            g.told = to;
            g.waits = Long.MIN_VALUE / 2;
            if (g.opens != to) g.go(to, (int) Math.round(Math.abs(i - middle) * Leaves.AFTER));
        }
    }

    // ------------------------------------------------------------------ what it does
    void tick(long now) {
        Stand s = stand();
        Leaves l = s == null ? null : Leaves.of(s.kind().name());
        if (l == null || level == null) return;
        if (asked) {
            asked = false;
            boolean p = signal(s);
            if (p != powered) {
                powered = p;
                sync();
                if (roof()) command();
            }
        }
        boolean roof = roof(), open = getBlockState().getValue(GateBlock.OPEN) || passable(s);
        if (seen > now + 1200) seen = now;      // the clock of the world was set back
        if ((now + worldPosition.asLong()) % LOOK == 0 && someone(s, l, roof)) seen = Math.max(seen, now);
        boolean want = (roof ? told : held || powered) || now - seen < (roof ? ROOF_STAYS : STAYS);
        if (now < since - 200) { since = now; setChanged(); }      // the clock of the world was set back
        float at = at(l, now, 0);
        if (want != opens && (want || now >= waits)) {
            if (!want && open && blocked(s)) waits = now + AGAIN;
            else go(want, 0);
        } else if (!opens && open && blocked(s)) {      // somebody is in between
            waits = now + AGAIN;
            go(true, 0);
        }
        if (opens && !open && at >= Leaves.PASS) let(s, true);
        else if (!opens && open && at <= 0) let(s, false);
    }

    private void go(boolean to, int later) {
        Stand s = stand();
        Leaves l = s == null ? null : Leaves.of(s.kind().name());
        if (l == null || level == null) return;
        long now = level.getGameTime();
        from = at(l, now, 0);
        opens = to;
        since = now + later;
        sync();      // one hears it where one sees it: client.bastion.BaseSound
    }

    // ------------------------------------------------------------------ 0.1.11.486: what a client hears of it
    public long since() { return since; }
    public float from() { return from; }

    /** One strip of a roof speaks for all of them: how many they are; 0: another one does. */
    public int speaks() {
        List<GateBlockEntity> all = together();
        return all.indexOf(this) == all.size() / 2 ? all.size() : 0;
    }


    /** True when the cells of the way are free. The first part need not be one of them. */
    private boolean passable(Stand s) {
        GateBlock b = (GateBlock) getBlockState().getBlock();
        for (int p = 0; p < s.layout().cells().length; p++) if (b.through(s.turn(), p)) {
            BlockPos at = BastionModuleBlock.cell(s, p);
            return level.isLoaded(at) && level.getBlockState(at).is(b) && level.getBlockState(at).getValue(GateBlock.OPEN);
        }
        return false;
    }

    private void let(Stand s, boolean through) {
        GateBlock b = (GateBlock) getBlockState().getBlock();
        int n = s.layout().cells().length;
        for (int p = 0; p < n; p++) if (!level.isLoaded(BastionModuleBlock.cell(s, p))) return;      // a part of it is not there now: later
        for (int p = 0; p < n; p++) {
            if (!b.through(s.turn(), p)) continue;
            BlockPos at = BastionModuleBlock.cell(s, p);
            BlockState to = b.state(s.turn(), p).setValue(GateBlock.OPEN, through), is = level.getBlockState(at);
            if (is.is(b) && is != to) level.setBlock(at, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private boolean signal(Stand s) {
        for (int p = 0; p < s.layout().cells().length; p++) {
            BlockPos at = BastionModuleBlock.cell(s, p);
            if (level.isLoaded(at) && level.hasNeighborSignal(at)) return true;
        }
        return false;
    }

    private AABB around(Stand s, double more) {
        double half = (s.kind().family() == Kit.Family.ROOF ? 6 : s.kind().w() / 2. * s.layout().stretch()) + more;
        return new AABB(s.mx() - half, s.y() - more, s.mz() - half, s.mx() + half, s.y() + s.kind().h() + more, s.mz() + half);
    }

    private boolean blocked(Stand s) {
        Way w = Way.of(s);
        return w != null && !level.getEntities((Entity) null, around(s, .5), e -> !e.isSpectator() && (e instanceof LivingEntity || e.isVehicle())
            && w.blocked(e.getX(), e.getY(), e.getZ(), e.getBbWidth() / 2, e.getBbHeight())).isEmpty();
    }

    /** Somebody who may pass is about to. */
    private boolean someone(Stand s, Leaves l, boolean roof) {
        Way w = Way.of(s);
        boolean near = false;
        for (Player p : level.players()) {
            if (p.isSpectator() || p.distanceToSqr(s.mx(), s.y(), s.mz()) > FAR * FAR) continue;
            near = true;
            if (!admits(p)) continue;
            if (roof ? (p.getAbilities().flying || p.isFallFlying()) && falls(w, p, p.getKnownMovement(), l) : comes(w, p.getRootVehicle(), p.getKnownMovement(), l)) return true;      // who jumps under a roof does not want to go through it
        }
        if (!near) return false;
        for (WingmanEntity e : level.getEntitiesOfClass(WingmanEntity.class, around(s, 24)))
            if (admits(e) && (roof ? !e.onGround() && falls(w, e, e.getDeltaMovement(), l) : comes(w, e, e.getDeltaMovement(), l))) return true;
        return false;
    }

    private static boolean falls(Way w, Entity e, Vec3 v, Leaves l) { return w != null && w.falls(e.getX(), e.getY(), e.getZ(), v.x, v.y, v.z, e.getBbHeight(), l.ticks() + 6); }

    private static boolean comes(Way w, Entity e, Vec3 v, Leaves l) { return w != null && w.comes(e.getX(), e.getY(), e.getZ(), v.x, v.y, v.z, e.getBbHeight(), l.ticks() + 6); }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ------------------------------------------------------------------ on disk and on the way to the client
    @Override
    protected void state(StateIO s) {
        super.state(s);
        held = s.opt("Held", held, false, StateIO.SYNC);
        closed = s.opt("Closed", closed, false, StateIO.SYNC);
        powered = s.opt("Powered", powered, false, StateIO.SYNC);
        told = s.opt("Told", told, false);
        owner = s.opt("Owner", owner);
        ownerName = s.opt("OwnerName", ownerName, "");
        opens = s.opt("Opens", opens, false, StateIO.SYNC);
        from = s.opt("From", from, 0F, StateIO.SYNC);
        since = s.opt("Since", since, 0L, StateIO.SYNC);
        if (s.loading()) Ear.news(this);
    }
}
