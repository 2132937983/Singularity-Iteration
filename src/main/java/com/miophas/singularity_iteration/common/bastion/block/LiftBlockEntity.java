// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.Leaves;
import com.miophas.singularity_iteration.common.bastion.view.Lift;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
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
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * 0.1.11.470 (BASTION): one landing of a lift. Landings that stand one above the other are one lift, and it has one deck; which of them it is at is all that is kept. Who stands on
 * the deck jumps to go up and sneaks to go down, the way such things are worked in other mods; a click on a landing calls it.
 */
public final class LiftBlockEntity extends StatefulBlockEntity implements ILatticeSubject {
    private static final int CLICK = 6, SNEAK = 4, LOOK = 40;
    private static final Leaves COVER = Leaves.of("landing");

    /** The deck is here; it is on its way here. */
    private boolean here, coming, powered, opens;
    private float from;
    private long since;
    /** Not kept: what is to be looked at; that no landing is below it, so that its cover never has to open; until when the cover stays open and the lift is under way; what was asked for meanwhile. */
    private boolean asked = true, called, lowest;
    private long needed = Long.MIN_VALUE / 2, busy = Long.MIN_VALUE / 2, pressed = Long.MIN_VALUE / 2;
    private int sneaks;

    public LiftBlockEntity(BlockPos pos, BlockState state) { super(BastionRegistry.LANDING_ENTITY.get(), pos, state); }

    @Nullable
    public Stand stand() { return getBlockState().getBlock() instanceof LiftBlock b ? b.stand(getBlockState(), worldPosition) : null; }

    public boolean here() { return here; }

    /** How open its cover is now. */
    public float at(long now, float partial) { return COVER.at(opens, from, now - since + partial); }

    void ask() { asked = true; }

    // ------------------------------------------------------------------ the shaft
    /** The height of its floor. */
    int floor() { return worldPosition.getY() + 1; }

    /** All landings of this lift from the lowest to the highest; null: some of them are not loaded, so nobody knows. */
    @Nullable
    private List<LiftBlockEntity> shaft() {
        Stand s = stand();
        if (s == null || level == null) return null;
        List<LiftBlockEntity> out = new ArrayList<>(List.of(this));
        for (int way = -1; way < 2; way += 2) {
            int last = s.y();
            for (int y = s.y() + way; Math.abs(y - last) <= Lift.MOST && !level.isOutsideBuildHeight(y); y += way) {
                BlockPos at = BlockPos.containing(s.mx(), y, s.mz());
                if (!level.isLoaded(at)) return null;
                if (!(level.getBlockState(at).getBlock() instanceof LiftBlock b)) continue;
                Stand t = b.stand(level.getBlockState(at), at);
                if (Math.abs(t.mx() - s.mx()) > .1 || Math.abs(t.mz() - s.mz()) > .1 || (t.turn() - s.turn()) % 2 != 0 || Math.abs(y - last) < Lift.LEAST) break;      // something else
                LiftBlockEntity e = LiftBlock.landing(level, at);
                if (e == null) return null;
                if (way < 0) out.addFirst(e); else out.add(e);
                last = y;
            }
        }
        return out;
    }

    /** For the client: how many blocks of rail there are up to the next landing. */
    public int rails() {
        Stand s = stand();
        if (s == null || level == null) return 0;
        for (int i = 1; i <= Lift.MOST; i++) {
            BlockPos at = BlockPos.containing(s.mx(), s.y() + i, s.mz());
            if (!level.isLoaded(at)) return 0;
            if (level.getBlockState(at).getBlock() instanceof LiftBlock b) {
                Stand t = b.stand(level.getBlockState(at), at);
                return i >= Lift.LEAST && Math.abs(t.mx() - s.mx()) < .1 && Math.abs(t.mz() - s.mz()) < .1 && (t.turn() - s.turn()) % 2 == 0 ? i - 1 : 0;
            }
        }
        return 0;
    }

    /** The way through the floors, from y0 to y1. */
    private AABB way(Stand s, double y0, double y1, double less) {
        double x = (s.turn() % 2 == 0 ? 2.25 : 2) - less, z = (s.turn() % 2 == 0 ? 2 : 2.25) - less;
        return new AABB(s.mx() - x, y0, s.mz() - z, s.mx() + x, y1, s.mz() + z);
    }

    /** A block that stands in the way; null: there is none. */
    @Nullable
    private BlockPos inTheWay(Stand s, int y0, int y1) {
        AABB way = way(s, y0, y1, .1);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(way.minX, way.minY, way.minZ), BlockPos.containing(way.maxX, way.maxY - .01, way.maxZ))) {
            BlockState b = level.getBlockState(p);
            if (b.isAir() || b.getBlock() instanceof LiftBlock) continue;
            for (AABB box : b.getCollisionShape(level, p).toAabbs()) if (box.move(p).intersects(way)) return p.immutable();
        }
        return null;
    }

    // ------------------------------------------------------------------ to call it, and to go with it
    private static void say(@Nullable Player player, String what, Object... with) { if (player != null) player.displayClientMessage(Component.translatable("message.mio_icif.landing." + what, with), true); }

    /** A click: the deck comes here; when it is here it goes on to the next landing, and from the highest to the lowest. */
    void use(ServerPlayer player) {
        if (level == null || player.isSpectator()) return;
        long now = level.getGameTime(), last = pressed;
        pressed = now;
        if (now - last >= 0 && now - last < CLICK) return;
        List<LiftBlockEntity> all = shaft();
        if (all == null) return;
        if (all.size() < 2) { say(player, "alone"); return; }
        if (!here) { call(player); return; }
        int i = all.indexOf(this);
        all.get(i + 1 < all.size() ? i + 1 : 0).call(player);
    }

    /** From the deck, one landing up or down. */
    void go(@Nullable Player player, int way) {
        List<LiftBlockEntity> all = here ? shaft() : null;
        int to = all == null ? -1 : all.indexOf(this) + way;
        if (to >= 0 && to < all.size()) all.get(to).call(player);
    }

    private void call(@Nullable Player player) {
        List<LiftBlockEntity> all = shaft();
        Stand s = stand();
        if (all == null || s == null || here || level == null) return;
        long now = level.getGameTime();
        for (LiftBlockEntity e : all) if (now < e.busy) { called = true; return; }      // it is under way: after that
        called = false;
        LiftBlockEntity at = null;
        for (LiftBlockEntity e : all) if (e.here) at = e;
        if (at == null) return;
        int a = at.floor(), b = floor();
        for (LiftBlockEntity e : all) e.lowest = e == all.getFirst();
        BlockPos wall = inTheWay(s, Math.min(a, b), Math.max(a, b) + 2);
        if (wall != null) { say(player, "blocked", wall.getX(), wall.getY(), wall.getZ()); return; }
        if (b < a && !level.getEntitiesOfClass(LivingEntity.class, way(s, b - 1, a - .6, 0), e -> !e.isSpectator() && e.getY() < a - .6).isEmpty()) { say(player, "somebody"); return; }
        Lift lift = Lift.of(a, b);
        List<BlockPos> stops = new ArrayList<>();
        for (LiftBlockEntity e : all) {
            stops.add(e.worldPosition);
            e.busy = now + lift.arrives() + Lift.STAYS + 2;
        }
        coming = true;
        sync();
        level.addFreshEntity(new LiftEntity(level, new Vec3(s.mx(), a, s.mz()), s.turn() % 2 != 0, lift, at.worldPosition, worldPosition, stops));
        sound(at, mio_icif_sounds.ARMORY_LATCH.get(), .8F, .7F);
    }

    // ------------------------------------------------------------------ what the lattice reads of it (0.1.11.484)
    private static Component says(String what, Object... with) { return Component.translatable("lattice.mio_icif.landing." + what, with); }

    @Override public LatticeCategory latticeCategory() { return LatticeCategory.LOGISTICS; }

    @Override
    public void readLattice(LatticeReport report, ServerPlayer viewer) {
        List<LiftBlockEntity> all = shaft();
        Stand s = stand();
        if (all == null || s == null || level == null) { report.status(MachineStatus.OFF, says("unknown")); return; }
        boolean goes = false;
        int deck = -1;
        for (int i = 0; i < all.size(); i++) {
            goes |= level.getGameTime() < all.get(i).busy;
            if (all.get(i).here) deck = i;
        }
        report.status(goes ? MachineStatus.RUNNING : MachineStatus.OFF, goes || deck < 0 ? says("goes") : here ? says("here") : says("at", deck + 1));
        report.row(says("floor"), Component.literal(all.indexOf(this) + 1 + " / " + all.size()));
        if (!report.inDepth()) return;
        if (all.size() < 2) { report.finding(Certainty.CONFIRMED, Severity.WAIT, says("alone"), says("alone.do"), null); return; }
        for (int i = 1; i < all.size(); i++) {
            BlockPos wall = inTheWay(s, all.get(i - 1).floor(), all.get(i).floor() + 2);
            if (wall != null) report.finding(Certainty.CONFIRMED, Severity.FAULT, says("wall"), says("wall.do"), wall);
        }
        AABB way = way(s, all.getFirst().floor(), all.getLast().floor() + 3, 0);
        report.zone(new LatticeZone("shaft", says("shaft"), new BoundingBox((int) Math.floor(way.minX), (int) way.minY, (int) Math.floor(way.minZ), (int) Math.ceil(way.maxX) - 1, (int) way.maxY - 1, (int) Math.ceil(way.maxZ) - 1), ZoneState.WHOLE, 1, goes));
        if (goes) return;
        if (here) report.action("next", says("next"), false, () -> { use(viewer); return Component.empty(); });
        else report.action("call", says("call"), false, () -> { call(viewer); return Component.empty(); });
    }

    // ------------------------------------------------------------------ what the deck says while it goes
    /** It goes through here now, or soon. */
    void passes(long now) { needed = now; }

    /** It is a thing that moves from now on. */
    void leaves() {
        if (!here) return;
        here = false;
        fill(lowest ? LiftBlock.Fill.COVER : LiftBlock.Fill.FREE);
        sync();
    }

    void arrives() {
        here = true;
        coming = false;
        fill(LiftBlock.Fill.DECK);
        sync();
        up();
        sound(this, mio_icif_sounds.ARMORY_LATCH.get(), .9F, .85F);
    }

    /** Whoever got under the deck in spite of everything stands on it now. */
    void up() {
        Stand s = stand();
        if (s == null || level == null) return;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, way(s, s.y() - 1, floor() - .05, 0), e -> !e.isSpectator() && !e.isPassenger()))
            if (!(e instanceof Player) ? e.getY() < floor() - .05 : e.getY() < floor() - 1.4) e.teleportTo(e.getX(), floor() + .01, e.getZ());      // what is known of a player is a moment old
    }

    private static void sound(LiftBlockEntity at, SoundEvent what, float loud, float pitch) {
        Stand s = at.stand();
        if (s != null && at.level != null) at.level.playSound(null, s.mx(), at.floor(), s.mz(), what, SoundSource.BLOCKS, loud, pitch);
    }

    // ------------------------------------------------------------------ what it does
    void tick(long now) {
        Stand s = stand();
        if (s == null || level == null) return;
        if (now < since - 200) since = now;      // the clock of the world was set back
        if (asked) {
            asked = false;
            boolean p = signal(s);
            if (p && !powered) called = true;
            if (p != powered) { powered = p; setChanged(); }
            settle(now);
        } else if ((now + worldPosition.asLong()) % LOOK == 0) settle(now);
        if (called && !here && now >= busy) call(null);
        if (here) steps(s);
        boolean want = !lowest && (here || coming || now - needed >= 0 && now - needed <= 2);
        LiftBlock.Fill fill = filled(s);
        if (want != opens && (want || fill != LiftBlock.Fill.FREE || clear(s))) {
            from = at(now, 0);
            opens = want;
            since = now;
            sync();
        }
        if (here) { if (fill != LiftBlock.Fill.DECK) fill(LiftBlock.Fill.DECK); return; }
        float at = at(now, 0);
        if (opens && fill != LiftBlock.Fill.FREE && at >= .4F) fill(LiftBlock.Fill.FREE);
        else if (!opens && fill != LiftBlock.Fill.COVER && at <= 0) {
            if (clear(s)) fill(LiftBlock.Fill.COVER);
            else needed = now;
        }
        if (fill == LiftBlock.Fill.FREE) soft(way(s, s.y() - Lift.LEAST, s.y() + 3, 0));
    }

    /** Nobody is where the cover goes, nor just above or below: what the server knows of a player is a moment old. */
    private boolean clear(Stand s) { return level.getEntitiesOfClass(LivingEntity.class, way(s, s.y() - .6, s.y() + 3.4, 0), e -> !e.isSpectator()).isEmpty(); }

    /** In a shaft nobody falls hard: the rails hold what moves in front of them. */
    void soft(AABB in) { for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, in)) e.resetFallDistance(); }

    /** One deck to a lift: a new one has it at its first landing; two that became one lose the upper one; one that was under way when the world stopped has come. */
    private void settle(long now) {
        List<LiftBlockEntity> all = shaft();
        if (all == null) return;
        for (LiftBlockEntity e : all) if (now < e.busy) return;
        for (LiftBlockEntity e : all) e.lowest = e == all.getFirst();
        LiftBlockEntity at = null, to = null;
        for (LiftBlockEntity e : all) {
            if (e.coming) to = e;
            if (e.here) { if (at == null) at = e; else { e.here = false; e.fill(LiftBlock.Fill.COVER); e.sync(); } }
        }
        if (at == null) at = to != null ? to : all.getFirst();
        for (LiftBlockEntity e : all) if (e.coming) { e.coming = false; e.sync(); }
        if (!at.here) { at.here = true; at.fill(LiftBlock.Fill.DECK); at.sync(); }
    }

    /** Somebody on the deck sneaks, and means it. */
    private void steps(Stand s) {
        ServerPlayer who = null;
        for (Player p : level.players())
            if (p instanceof ServerPlayer q && q.isShiftKeyDown() && !q.isSpectator() && !q.getAbilities().flying && q.onGround() && on(s, q.position())) who = q;
        sneaks = who == null ? 0 : sneaks + 1;
        if (sneaks == SNEAK && level.getGameTime() >= busy) go(who, -1);
    }

    private boolean on(Stand s, Vec3 feet) { return way(s, floor() - .1, floor() + .6, 0).contains(feet); }

    private LiftBlock.Fill filled(Stand s) {
        LiftBlock b = (LiftBlock) getBlockState().getBlock();
        for (int p = 0; p < s.layout().cells().length; p++) if (b.through(s.turn(), p)) {
            BlockPos at = BastionModuleBlock.cell(s, p);
            return level.isLoaded(at) && level.getBlockState(at).is(b) ? level.getBlockState(at).getValue(LiftBlock.FILL) : LiftBlock.Fill.COVER;
        }
        return LiftBlock.Fill.COVER;
    }

    private void fill(LiftBlock.Fill with) {
        Stand s = stand();
        if (s == null || level == null) return;
        LiftBlock b = (LiftBlock) getBlockState().getBlock();
        for (int p = 0; p < s.layout().cells().length; p++) {
            BlockPos at = BastionModuleBlock.cell(s, p);
            if (!b.through(s.turn(), p) || !level.isLoaded(at)) continue;
            BlockState to = b.state(s.turn(), p).setValue(LiftBlock.FILL, with), is = level.getBlockState(at);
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

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        here = s.opt("Here", here, false, StateIO.SYNC);
        coming = s.opt("Coming", coming, false);
        powered = s.opt("Powered", powered, false);
        opens = s.opt("Opens", opens, false, StateIO.SYNC);
        from = s.opt("From", from, 0F, StateIO.SYNC);
        since = s.opt("Since", since, 0L, StateIO.SYNC);
    }

    /** A jump on the deck, on the spot: whoever runs across it just jumps. */
    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
    static final class Jumps {
        private Jumps() { }

        private static final double STANDS = .09;

        @SubscribeEvent
        static void up(LivingEvent.LivingJumpEvent event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || p.isPassenger() || p.isShiftKeyDown()) return;
            LiftBlockEntity at = LiftBlock.landing(p.level(), BlockPos.containing(p.getX(), p.getY() - .2, p.getZ()));
            Stand s = at == null || !at.here ? null : at.stand();
            if (s == null || p.getKnownMovement().horizontalDistance() > STANDS || !at.on(s, p.position()) || p.level().getGameTime() < at.busy) return;
            at.go(p, 1);
        }
    }
}
