package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import net.minecraft.core.Direction;

/**
 * 0.1.11.293: the hangar pad. Checks its structure once a second, keeps the link to its Armory (same dimension, within
 * {@link HangarRules#RANGE} blocks) and tells the clients which racks carry a suit. The suits stay in the Armory; the hangar
 * only shows them, services them faster and launches them.
 *
 * <p>0.1.11.445: the pad knows two structures: the 3 x 3 x 3 one ({@link HangarRules}) and the full-size hall
 * ({@link HangarHall}). In a hall it numbers the parts, so that each shows its piece of the whole, and takes the numbers away
 * again when the hall breaks. A part that is not loaded is never asked for: the last known form stays.
 */
@SuppressWarnings("null")
public class ArmoryHangarBlockEntity extends StatefulBlockEntity {
    @Nullable private BlockPos armory;
    private boolean formed;
    /** Bit {@code i}: rack {@code i} carries suit {@code i} (server: recomputed every second; synced). */
    private int rackMask;
    /** The way the hall opens in quarter turns ({@link HangarRules#turn}), or -1: no hall (the small hangar or nothing). */
    private int hallTurn = -1;
    /** Bit {@code i}: bay {@code i} stands in the wall of the hall. */
    private int bays;
    /** For {@link #status}: what the nearer of the two plans still lacks, and where to go on. */
    private int missing, missingPosts, blocked;
    private boolean planHall;
    @Nullable private BlockPos next;
    /** Look again in the next tick: something in the Armory changed. Not saved, as are the next two. */
    private boolean soon;
    /** How many lamps of the bays burn; they come on one after the other when the hall gets energy (-1: not looked at yet). */
    private int lamps = -1;
    /** The game time from which the ring is free for the next Wingman that leaves, and from which nobody is in it at all. */
    private long ringNext, ringClear;

    public ArmoryHangarBlockEntity(BlockPos pos, BlockState state) {
        super(ArmoryRegistry.HANGAR_ENTITY.get(), pos, state);
    }

    /** Built and in work, in either form. */
    public boolean formed() { return formed; }
    /** Built as the full-size hall. */
    public boolean hall() { return formed && hallTurn >= 0; }
    public int bays() { return bays; }
    @Nullable public BlockPos armoryPos() { return armory; }
    public int rackMask() { return rackMask; }
    public boolean linkedTo(BlockPos pos) { return armory != null && armory.equals(pos); }

    public Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(ArmoryHangarBlock.FACING) ? state.getValue(ArmoryHangarBlock.FACING) : Direction.NORTH;
    }

    /** Where Wingmen take off and land: just above the pad. */
    public Vec3 padTop() {
        return Vec3.atCenterOf(worldPosition).add(0, 0.55, 0);
    }

    /**
     * Where the pieces of suit {@code set} launch from: the chest of the suit on its rack; in the hall the mouth of its bay, so
     * that nothing climbs through the crown.
     */
    public Vec3 rackPoint(int set) {
        if (hall()) return hallPoint(HangarHall.before(set, HangarHall.MOUTH, 1 + HangarHall.SUIT_UP + 1.3));
        double[] m = HangarRules.rackOffset(set);
        double[] w = HangarRules.toWorld(m[0], m[1], facing());
        return new Vec3(worldPosition.getX() + 0.5 + w[0], worldPosition.getY() + HangarRules.FLOOR + 1.3 * HangarRules.SUIT_SCALE,
            worldPosition.getZ() + 0.5 + w[1]);
    }

    /** Where the feet of suit {@code set} are in the hall. */
    public Vec3 standPoint(int set) { return hallPoint(HangarHall.stand(set)); }

    /** The way suit {@code set} looks in the hall, in degrees as {@link Direction#toYRot}. */
    public float standYaw(int set) { return hallTurn * 90F + HangarHall.bay(set).degrees() + 180F; }

    /** 0.1.11.445: where piece {@code p} is on suit {@code set} in its bay. */
    public Vec3 seat(int set, ArmoryPiece p) { return ArmoryFlight.dockPoint(standPoint(set), 1.8F, standYaw(set), p); }

    /**
     * 0.1.11.445: the way of piece {@code p} of suit {@code set} between its bay and {@code outside}: straight there when that is in
     * the hall, through the open front when it is before the hall and not high up, else through the ring.
     */
    ArmoryFlight.Way way(int set, ArmoryPiece p, Vec3 outside) {
        Vec3 seat = seat(set, p), mouth = seat.add(ArmoryFlight.forward(standYaw(set)).scale(HangarHall.MOUTH - HangarHall.SUIT_FORWARD));
        double[] at = HangarRules.toLocal(outside.x - worldPosition.getX() - 0.5, outside.z - worldPosition.getZ() - 0.5, facing());
        double up = outside.y - worldPosition.getY();
        if (Math.abs(at[0]) < 3.2 && at[1] > -2.5 && at[1] < 2.6 && up < 5 && up > 0) return new ArmoryFlight.Way(seat, mouth, null, Vec3.ZERO);
        if (at[1] < -1 && Math.abs(at[0]) < -2 * at[1] + 1 && up < 4 - at[1] * 0.5) {
            Direction out = facing();
            return new ArmoryFlight.Way(seat, mouth, hallPoint(new double[]{0, Math.max(2, Math.min(3, mouth.y - worldPosition.getY() + 0.3)), -2.4}),
                Vec3.atLowerCornerOf(out.getNormal()));
        }
        return new ArmoryFlight.Way(seat, mouth, hallPoint(new double[]{0, HangarHall.HEIGHT + 0.6, 0}), new Vec3(0, 1, 0));
    }

    /** A point of the hall: x, y, z from the middle of the underside of the pad, before the hall is turned. */
    Vec3 hallPoint(double[] m) {
        double[] w = HangarRules.toWorld(m[0], m[2], facing());
        return new Vec3(worldPosition.getX() + 0.5 + w[0], worldPosition.getY() + m[1], worldPosition.getZ() + 0.5 + w[1]);
    }

    /** Whether suit {@code set} has its place here (a hall may have fewer than six bays). */
    public boolean holds(int set) { return formed && (hallTurn < 0 || (bays >> set & 1) != 0); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArmoryHangarBlockEntity hangar) {
        if (hangar.lamps >= 0 && hangar.lamps < HangarHall.BAYS && hangar.hall() && level.getGameTime() % LAMP_TICKS == 0 && state.getValue(ArmoryHangarBlock.LIT)) hangar.lamp();
        if (!hangar.soon && level.getGameTime() % 20 != Math.floorMod(pos.asLong(), 20)) return;
        hangar.soon = false;
        hangar.checkStructure();
        hangar.refresh();
    }

    /** 0.1.11.445: the Armory changed: the hall follows in the next tick instead of the next second. */
    void soon() { soon = true; }

    private static final int LAMP_TICKS = 7;

    /** The next bay gets its lamp. The heads of a bay rise when it burns, so the first start of a hall runs round it once. */
    private void lamp() {
        int i = lamps++;
        if ((bays >> i & 1) == 0) return;
        Vec3 at = hallPoint(HangarHall.before(i, 0, 3.8));
        level.playSound(null, at.x, at.y, at.z, mio_icif_sounds.ARMORY_LATCH.get(), SoundSource.BLOCKS, 0.35F, 0.8F + 0.09F * i);
        soon = true;
    }

    /** Where a Wingman begins and ends its own flying. */
    Vec3 gate(HangarPassage.Exit exit) { return hallPoint(HangarPassage.gate(exit)); }

    /** Server: the way a Wingman can take now: up through the ring, through the open front when there is a roof over it, or none. */
    @Nullable
    HangarPassage.Exit exit() {
        boolean up = true, ahead = true;
        for (int y = HangarHall.HEIGHT; y <= HangarHall.HEIGHT + 3; y++) up &= !solid(worldPosition.above(y));
        if (up) return HangarPassage.Exit.RING;
        BlockPos front = worldPosition;
        for (int i = 1; i <= 4; i++) {
            front = front.relative(facing());
            for (int y = 1; y <= 3; y++) ahead &= !solid(front.above(y));
        }
        return ahead ? HangarPassage.Exit.FRONT : null;
    }

    /** Server: a Wingman wants to leave through the ring; the ticks it waits in its bay. */
    int ringForLaunch(long now, boolean quick) {
        int wait = (int) Math.max(0, Math.min(200, ringNext - now));
        ringNext = now + wait + (quick ? HangarPassage.QUICK_GAP : HangarPassage.GAP);
        ringClear = Math.max(ringClear, now + wait + (long) HangarPassage.ticks(quick) + 2);
        return wait;
    }

    /** Server: whether a Wingman over the ring may come down now; if so the ring is its own until it is out of the shaft. */
    boolean ringForHome(long now) {
        if (now < Math.max(ringNext, ringClear) && ringClear - now < 400) return false;
        ringNext = ringClear = now + HangarPassage.HOME_GAP;
        return true;
    }

    /** Server: checks the structure; syncs when it formed or broke. */
    void checkStructure() {
        if (level == null || level.isClientSide || !loaded(hallTurn >= 0 ? 4 : 1)) return;
        int turn = HangarRules.turn(facing());
        if (hallTurn >= 0 && hallTurn != turn) dismantle();      // the pad was turned: the old hall is none any more
        boolean wasFormed = formed;
        int wasTurn = hallTurn, wasBays = bays;
        if (hallTurn >= 0 ? hallWhole() || smallWhole() : smallWhole() || loaded(4) && hallWhole()) {
            formed = true;
            if (planHall) {
                if (lamps < 0) lamps = hallTurn >= 0 && getBlockState().getValue(ArmoryHangarBlock.LIT) ? HangarHall.BAYS : 0;      // after loading as it was, else from the first
                if (!getBlockState().getValue(ArmoryHangarBlock.LIT)) lamps = 0;
                hallTurn = turn;
                number();
            } else dismantle();
        } else {
            dismantle();
            formed = false;
        }
        if (formed != wasFormed || hallTurn != wasTurn || bays != wasBays) changed();
    }

    /** Whether every block up to {@code reach} blocks from the pad is loaded. */
    private boolean loaded(int reach) {
        for (int i = 0; i < 4; i++) if (!level.isLoaded(worldPosition.offset((i & 1) == 0 ? -reach : reach, 0, (i & 2) == 0 ? -reach : reach))) return false;
        return true;
    }

    private boolean smallWhole() {
        int miss = 0, post = 0, block = 0;
        BlockPos first = null;
        for (BlockPos p : HangarRules.decks(worldPosition)) if (!level.getBlockState(p).is(ArmoryRegistry.HANGAR_DECK.get())) {
            miss++;
            if (first == null) first = p;
        }
        for (BlockPos p : HangarRules.posts(worldPosition)) {
            BlockState state = level.getBlockState(p);
            if (!(state.getBlock() instanceof ArmoryHangarPostBlock b)) {
                post++;
                if (first == null) first = p;
            } else if (b.shaped(state, level, p) != state) level.setBlock(p, b.shaped(state, level, p), Block.UPDATE_CLIENTS);   // 0.1.11.306: posts of older worlds
        }
        for (BlockPos p : HangarRules.inside(worldPosition)) if (solid(p)) block++;
        planHall = false;
        missing = miss + post;
        missingPosts = post;
        blocked = block;
        next = first;
        return missing == 0 && block == 0;
    }

    /** Checks the plan of the hall. While neither form is whole, the plan with more of its own blocks in place gives the status. */
    private boolean hallWhole() {
        Direction facing = facing();
        int miss = 0, post = 0, block = 0, there = 0;
        BlockPos first = null;
        for (HangarHall.Cell c : HangarHall.DECK) {
            BlockPos p = HangarRules.cellPos(worldPosition, c, facing);
            if (level.getBlockState(p).is(ArmoryRegistry.HANGAR_DECK.get())) {
                if (Math.abs(c.x()) > 1 || c.z() > 1) there++;
            } else {
                miss++;
                if (first == null) first = p;
            }
        }
        for (HangarHall.Cell c : HangarHall.FRAME) {
            BlockPos p = HangarRules.cellPos(worldPosition, c, facing);
            if (level.getBlockState(p).is(ArmoryRegistry.HANGAR_POST.get())) there++;
            else {
                post++;
                if (first == null || c.y() < first.getY() - worldPosition.getY()) first = p;      // from the floor up
            }
        }
        for (int y = 1; y <= HangarRules.SHAFT; y++)
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (solid(worldPosition.offset(x, y, z))) block++;
        boolean whole = miss == 0 && post == 0 && block == 0;
        if (whole || there > 8 - missingPosts || hallTurn >= 0) {
            planHall = true;
            missing = miss + post;
            missingPosts = post;
            blocked = block;
            next = first;
        }
        return whole;
    }

    private boolean solid(BlockPos p) {
        BlockState state = level.getBlockState(p);
        return !state.isAir() && !state.getCollisionShape(level, p).isEmpty();
    }

    /** Server: tells every part of the hall what it is, and counts the bays. */
    private void number() {
        Direction facing = facing();
        for (List<HangarHall.Cell> list : List.of(HangarHall.DECK, HangarHall.FRAME)) for (HangarHall.Cell c : list) {
            BlockPos p = HangarRules.cellPos(worldPosition, c, facing);
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof ArmoryHangarPartBlock b) put(p, state, b.placed(state, c, facing));
        }
        int found = 0;
        boolean lit = getBlockState().getValue(ArmoryHangarBlock.LIT);
        for (int i = 0; i < HangarHall.BAYS; i++) {
            Direction looks = HangarRules.facing(hallTurn + HangarHall.bay(i).turn());
            BlockPos[] at = new BlockPos[3];
            BlockState[] state = new BlockState[3];
            boolean whole = true;
            for (int k = 0; k < 3; k++) {
                at[k] = HangarRules.cellPos(worldPosition, HangarHall.BAY_CELLS.get(i * 3 + k), facing);
                state[k] = level.getBlockState(at[k]);
                whole &= ArmoryHangarBayBlock.is(state[k], k);
            }
            if (!whole) continue;
            found |= 1 << i;
            boolean held = (rackMask >> i & 1) != 0 && linkedArmory() instanceof mio_icif_armory a && a.pieceCount(i) > 0;
            for (int k = 0; k < 3; k++) put(at[k], state[k], state[k].setValue(ArmoryHangarBayBlock.NUMBER, i + 1).setValue(ArmoryHangarBayBlock.FACING, looks)
                .setValue(ArmoryHangarBayBlock.LIT, lit && i < lamps && k == 2).setValue(ArmoryHangarBayBlock.HELD, held));
        }
        bays = found;
    }

    /** The parts of a hall fit together by their numbers, not by their neighbours: no shape updates. */
    private void put(BlockPos p, BlockState now, BlockState wanted) {
        if (now != wanted) level.setBlock(p, wanted, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Server: the hall is none any more: every part of it that is loaded shows its plain form again. */
    void dismantle() {
        if (hallTurn < 0 || level == null || level.isClientSide) return;
        Direction facing = HangarRules.facing(hallTurn);
        for (HangarHall.Cell c : HangarHall.cells()) {
            if (c.kind() == HangarHall.Kind.PAD) continue;
            BlockPos p = HangarRules.cellPos(worldPosition, c, facing);
            if (!level.isLoaded(p)) continue;      // it notices by itself later (randomTick)
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof ArmoryHangarPartBlock b && worldPosition.equals(b.padOf(state, p))) {
                BlockState loose = b.loose(state);
                put(p, state, b instanceof ArmoryHangarPostBlock post ? post.shaped(loose, level, p) : loose);
            } else if (state.getBlock() instanceof ArmoryHangarBayBlock && worldPosition.equals(ArmoryHangarBayBlock.padOf(state, p)))
                put(p, state, ArmoryHangarBayBlock.loose(state));
        }
        hallTurn = -1;
        bays = 0;
        lamps = 0;
    }

    @Nullable
    private mio_icif_armory linkedArmory() {
        if (armory == null || level == null || !level.isLoaded(armory)) return null;
        return level.getBlockEntity(armory) instanceof mio_icif_armory a ? a : null;
    }

    /** Server: drops a link that the Armory gave to another hangar; recomputes the racks. */
    void refresh() {
        if (level == null || armory == null) {
            setRacks(0);
            light(false);
            return;
        }
        if (!level.isLoaded(armory)) return;
        mio_icif_armory a = linkedArmory();
        // 0.1.11.445: worlds from before did not save this link on the side of the Armory: what both had agreed on holds
        if (a != null && a.owner() != null && a.hangarPos() == null) a.registerHangar(worldPosition);
        if (a == null || !worldPosition.equals(a.hangarPos())) {
            armory = null;
            setRacks(0);
            light(false);
            changed();
            return;
        }
        int mask = 0;
        for (int set = 0; set < HangarRules.RACKS; set++) if (holds(set) && a.podFor(set) == null) mask |= 1 << set;
        setRacks(mask);
        light(formed && a.storedEnergy() >= (getBlockState().getValue(ArmoryHangarBlock.LIT) ? 1 : mio_icif_armory.BIND_ENERGY));
    }

    /** The lamps of the hangar burn while its Armory has energy. The lamps of the bays follow with the next check. */
    private void light(boolean on) {
        BlockState state = getBlockState();
        if (level != null && !level.isClientSide && state.getValue(ArmoryHangarBlock.LIT) != on)
            level.setBlock(worldPosition, state.setValue(ArmoryHangarBlock.LIT, on), Block.UPDATE_CLIENTS);
    }

    /**
     * Use of a bay of the hall with an empty hand: the suit in it flies to the player; an empty bay takes the suit the player
     * wears; sneaking opens the Armory at this suit.
     */
    void useBay(Player player, int set) {
        mio_icif_armory a = linkedArmory();
        if (!(player instanceof ServerPlayer sp)) return;
        Component message;
        if (a == null || !hall()) message = status();
        else if (!a.mayAccess(player)) message = Component.translatable("message.mio_icif.armory.owned", a.ownerName());
        else if (player.isShiftKeyDown()) {
            BlockPos at = a.getBlockPos();
            sp.openMenu(a, buf -> buf.writeBlockPos(at).writeByte(set + 1));
            return;
        } else if (a.podFor(set) != null) message = Component.translatable("message.mio_icif.hangar.in_pod", a.setName(set));
        else if (a.deployed(set)) message = Component.translatable("message.mio_icif.hangar.out", a.setName(set));
        else message = a.pieceCount(set) > 0 ? a.summon(sp, set).message() : ArmoryRemoteService.returnSuit(sp, a, set);
        player.displayClientMessage(message, true);
    }

    private void setRacks(int mask) {
        if (mask == rackMask) return;
        rackMask = mask;
        changed();
    }

    void useRemote(Player player, ItemStack remote) {
        GlobalPos target = remote.get(ArmoryComponents.TARGET.get());
        // 0.1.11.307 (audit S7): only the owner of the linked Armory (or an operator) may unlink or relink this hangar
        mio_icif_armory linked = linkedArmory();
        if (linked != null && !linked.isOwner(player) && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.translatable("message.mio_icif.hangar.not_owner"), true);
            return;
        }
        if (player.isShiftKeyDown() || target == null) {
            if (armory != null) {
                release();
                armory = null;
                rackMask = 0;
                player.displayClientMessage(Component.translatable("message.mio_icif.hangar.unlinked"), true);
                changed();
            }
            return;
        }
        boolean same = level != null && target.dimension().equals(level.dimension());
        if (!same || target.pos().distSqr(worldPosition) > (double) HangarRules.RANGE * HangarRules.RANGE) {
            player.displayClientMessage(Component.translatable("message.mio_icif.hangar.too_far", HangarRules.RANGE), true);
            return;
        }
        if (!(level.getBlockEntity(target.pos()) instanceof mio_icif_armory a)) return;
        if (!a.isOwner(player)) {
            player.displayClientMessage(Component.translatable("message.mio_icif.armory.owned", a.ownerName()), true);
            return;
        }
        armory = target.pos().immutable();
        a.registerHangar(worldPosition);
        refresh();
        player.displayClientMessage(Component.translatable("message.mio_icif.hangar.linked"), true);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.4F);
        changed();
    }

    /** Server: gives up the Armory's hangar link (unlinked or broken). */
    void release() {
        mio_icif_armory a = linkedArmory();
        if (a != null) a.releaseHangar(worldPosition);
    }

    /** The state for an empty-hand use. */
    Component status() {
        if (!formed && blocked > 0 && missing == 0) return Component.translatable("message.mio_icif.hangar.blocked", blocked);
        if (!formed && planHall) return Component.translatable("message.mio_icif.hangar.unformed_hall", missing - missingPosts, missingPosts, blocked,
            next == null ? "" : next.toShortString());
        if (!formed) return Component.translatable("message.mio_icif.hangar.unformed", missing, blocked);
        if (armory == null) return Component.translatable("message.mio_icif.hangar.no_link");
        return Component.translatable(hall() ? "message.mio_icif.hangar.ok_hall" : "message.mio_icif.hangar.ok", Integer.bitCount(rackMask), Integer.bitCount(bays));
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (level == null) return;
        if (!formed) {
            // the deck lies at the height of the pad, the posts stand on it
            if (next != null) out.add(StructureCheck.wrongAt(next, Explain.name(next.getY() == worldPosition.getY() ? ArmoryRegistry.HANGAR_DECK.get() : ArmoryRegistry.HANGAR_POST.get())));
            else if (blocked > 0) out.add(MachineProblem.of(MachineProblem.Cause.STRUCTURE).about(Component.translatable("message.mio_icif.hangar.blocked", blocked)));
            else out.add(MachineProblem.of(MachineProblem.Cause.STRUCTURE));
        } else if (armory == null) out.add(MachineProblem.of(MachineProblem.Cause.SETTING).about(Component.translatable("hud.mio_icif.hangar.no_link")));
        else if (linkedArmory() instanceof mio_icif_armory a && !getBlockState().getValue(ArmoryHangarBlock.LIT) && a.storedEnergy() < mio_icif_armory.BIND_ENERGY)
            out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER).about(a.getDisplayName()).amount(a.storedEnergy(), mio_icif_armory.BIND_ENERGY, MachineProblem.Unit.EU));
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ------------------------------------------------------------------ persistence & sync
    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.beside(tag -> { if (armory != null) tag.putLong("Armory", armory.asLong()); },
            tag -> armory = tag.contains("Armory") ? BlockPos.of(tag.getLong("Armory")) : null, StateIO.SYNC);
        formed = s.io("Formed", formed, StateIO.SYNC);
        rackMask = s.io("Racks", rackMask, StateIO.SYNC);
        // 0.1.11.445: only a hall writes these, so an older save reads as the small hangar
        s.beside(tag -> {
            if (hallTurn < 0) return;
            tag.putInt("Hall", hallTurn);
            tag.putInt("Bays", bays);
        }, tag -> {
            hallTurn = tag.contains("Hall") ? tag.getInt("Hall") & 3 : -1;
            bays = tag.getInt("Bays");
        }, StateIO.SYNC);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
