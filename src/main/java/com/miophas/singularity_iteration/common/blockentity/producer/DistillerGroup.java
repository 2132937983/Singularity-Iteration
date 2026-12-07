package com.miophas.singularity_iteration.common.blockentity.producer;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * 0.1.11.266: Solar Distillers side by side (north, south, east or west of each other) work as one group, like the solar
 * panels' grid-tie ({@link com.miophas.singularity_iteration.common.blockentity.generator.SolarGrid}):
 * <ul>
 *   <li>their water and distilled water are shared: a pipe, a bucket or an upgrade on any of them fills or drains the whole
 *       group ({@link #water}, {@link #distilled}), and every {@link #LEVEL_TICKS} ticks the water and the distilled water are
 *       levelled out over the group, so each one has water to work with;</li>
 *   <li>each still works by its own sky: the group makes what the working ones make, with no bonus.</li>
 * </ul>
 * Fluid is moved, never made or lost. Each keeps its own tanks, so breaking one takes only its share. Stacked ones do not
 * join (the upper one would shade the lower).
 *
 * <p>A group is found from one by a walk over its neighbours in loaded chunks and kept until one joins (placed or loaded next
 * to it) or leaves (broken or unloaded).
 */
public final class DistillerGroup {
    /** The walk stops at this many. */
    public static final int MAX_MEMBERS = 1024;
    /** Ticks between two levellings. */
    public static final int LEVEL_TICKS = 20;
    static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private final List<mio_icif_solar_distiller> members;
    private boolean valid = true;
    private long tickedAt = Long.MIN_VALUE;
    private int working;
    private final IFluidHandler water, distilled;

    private DistillerGroup(List<mio_icif_solar_distiller> members) {
        this.members = members;
        this.water = new Pool(mio_icif_solar_distiller::getWaterTank);
        this.distilled = new Pool(mio_icif_solar_distiller::getDistilledTank);
    }

    public int size() { return members.size(); }
    public boolean valid() { return valid; }
    public void invalidate() { valid = false; }
    public List<mio_icif_solar_distiller> members() { return members; }
    /** How many of the group worked in the last tick. */
    public int working() { return working; }
    /** The group's water, as one tank: what goes in spreads over the group. */
    public IFluidHandler water() { return water; }
    /** The group's distilled water, as one tank: what is taken comes from the whole group. */
    public IFluidHandler distilled() { return distilled; }

    /** The group of {@code start}: the distillers reached through their sides. Each of them is given the new group. */
    static DistillerGroup build(mio_icif_solar_distiller start) {
        Level level = start.getLevel();
        var found = new LinkedHashMap<BlockPos, mio_icif_solar_distiller>();
        found.put(start.getBlockPos(), start);
        if (level != null) {
            var queue = new ArrayDeque<mio_icif_solar_distiller>();
            queue.add(start);
            walk:
            while (!queue.isEmpty()) {
                var at = queue.poll();
                for (Direction side : SIDES) {
                    BlockPos next = at.getBlockPos().relative(side);
                    if (found.containsKey(next) || !level.isLoaded(next)) continue;
                    if (!(level.getBlockEntity(next) instanceof mio_icif_solar_distiller other) || other.isRemoved()) continue;
                    if (other.group != null && other.group.valid() && other.group.size() > 1) continue;
                    found.put(next, other);
                    queue.add(other);
                    if (found.size() >= MAX_MEMBERS) break walk;
                }
            }
        }
        var group = new DistillerGroup(List.copyOf(found.values()));
        for (var member : group.members) {
            if (member.group != null && member.group != group) member.group.invalidate();
            member.group = group;
        }
        return group;
    }

    /** Once a game tick (the first member to tick does it): counts the working ones, and levels the tanks out now and then. */
    void tick(long gameTime) {
        if (tickedAt == gameTime) return;
        tickedAt = gameTime;
        int n = 0;
        for (var m : members) {
            if (m.isRemoved()) { valid = false; return; }
            if (m.isWorking()) n++;
        }
        working = n;
        if (members.size() > 1 && Math.floorMod(gameTime, LEVEL_TICKS) == 0) {
            level(mio_icif_solar_distiller::getWaterTank);
            level(mio_icif_solar_distiller::getDistilledTank);
        }
    }

    /**
     * Moves up to {@code amount} of the fluid in {@code self}'s tank of this kind from the others into it, so a container
     * there can be filled from the whole group. Returns what {@code self} holds then.
     */
    int gather(mio_icif_solar_distiller self, Function<mio_icif_solar_distiller, FluidTank> tank, int amount) {
        FluidTank own = tank.apply(self);
        for (var m : members) {
            int need = Math.min(amount - own.getFluidAmount(), own.getCapacity() - own.getFluidAmount());
            if (need <= 0) break;
            if (m == self) continue;
            FluidTank other = tank.apply(m);
            if (other.isEmpty() || !own.isEmpty() && !FluidStack.isSameFluidSameComponents(own.getFluid(), other.getFluid())) continue;
            FluidStack moved = other.drain(need, IFluidHandler.FluidAction.EXECUTE);
            if (!moved.isEmpty()) own.fill(moved, IFluidHandler.FluidAction.EXECUTE);
        }
        return own.getFluidAmount();
    }

    /** Moves fluid out of {@code self}'s tank of this kind into the others until it has room for {@code amount}. */
    void makeRoom(mio_icif_solar_distiller self, Function<mio_icif_solar_distiller, FluidTank> tank, int amount) {
        FluidTank own = tank.apply(self);
        for (var m : members) {
            int over = amount - (own.getCapacity() - own.getFluidAmount());
            if (over <= 0 || own.isEmpty()) break;
            if (m == self) continue;
            FluidTank other = tank.apply(m);
            int fits = other.fill(own.getFluid().copyWithAmount(over), IFluidHandler.FluidAction.SIMULATE);
            if (fits <= 0) continue;
            FluidStack moved = own.drain(fits, IFluidHandler.FluidAction.EXECUTE);
            if (!moved.isEmpty()) other.fill(moved, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    /** Spreads the fluid of one tank kind evenly over the group, by capacity; the sum stays the same. */
    private void level(Function<mio_icif_solar_distiller, FluidTank> tank) {
        FluidStack kind = FluidStack.EMPTY;
        long total = 0, room = 0;
        for (var m : members) {
            FluidTank t = tank.apply(m);
            room += t.getCapacity();
            if (t.isEmpty()) continue;
            if (kind.isEmpty()) kind = t.getFluid();
            else if (!FluidStack.isSameFluidSameComponents(kind, t.getFluid())) return;   // never mixes two fluids
            total += t.getFluidAmount();
        }
        if (kind.isEmpty() || room <= 0) return;
        long left = total;
        int i = 0, n = members.size();
        for (var m : members) {
            FluidTank t = tank.apply(m);
            long share = i == n - 1 ? left : Math.min(t.getCapacity(), total * t.getCapacity() / room);
            share = Math.min(share, t.getCapacity());
            left -= share;
            int amount = (int) share;
            if (amount != t.getFluidAmount()) {
                t.setFluid(amount <= 0 ? FluidStack.EMPTY : kind.copyWithAmount(amount));
                com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank.markUnsaved(m);
            }
            i++;
        }
        if (left > 0) {
            // rounding put more on the last than it holds: give the rest to whoever has room
            for (var m : members) {
                if (left <= 0) break;
                FluidTank t = tank.apply(m);
                int put = (int) Math.min(left, t.getCapacity() - t.getFluidAmount());
                if (put <= 0) continue;
                t.setFluid(kind.copyWithAmount(t.getFluidAmount() + put));
                com.miophas.singularity_iteration.core.runtime.energy.ContainerToTank.markUnsaved(m);
                left -= put;
            }
        }
    }

    /** The group's tanks of one kind as one tank. */
    private final class Pool implements IFluidHandler {
        private final Function<mio_icif_solar_distiller, FluidTank> tank;

        Pool(Function<mio_icif_solar_distiller, FluidTank> tank) { this.tank = tank; }

        @Override public int getTanks() { return 1; }

        @Override
        public FluidStack getFluidInTank(int index) {
            if (index != 0) return FluidStack.EMPTY;
            FluidStack kind = FluidStack.EMPTY;
            long total = 0;
            for (var m : members) {
                FluidTank t = tank.apply(m);
                if (t.isEmpty()) continue;
                if (kind.isEmpty()) kind = t.getFluid();
                if (FluidStack.isSameFluidSameComponents(kind, t.getFluid())) total += t.getFluidAmount();
            }
            return kind.isEmpty() ? FluidStack.EMPTY : kind.copyWithAmount((int) Math.min(Integer.MAX_VALUE, total));
        }

        @Override
        public int getTankCapacity(int index) {
            if (index != 0) return 0;
            long room = 0;
            for (var m : members) room += tank.apply(m).getCapacity();
            return (int) Math.min(Integer.MAX_VALUE, room);
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return index == 0 && !members.isEmpty() && tank.apply(members.getFirst()).isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !valid) return 0;
            int left = resource.getAmount();
            for (var m : members) {
                if (left <= 0) break;
                left -= tank.apply(m).fill(resource.copyWithAmount(left), action);
            }
            return resource.getAmount() - left;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !valid) return FluidStack.EMPTY;
            int left = resource.getAmount();
            for (var m : members) {
                if (left <= 0) break;
                left -= tank.apply(m).drain(resource.copyWithAmount(left), action).getAmount();
            }
            int got = resource.getAmount() - left;
            return got <= 0 ? FluidStack.EMPTY : resource.copyWithAmount(got);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            FluidStack kind = getFluidInTank(0);
            return kind.isEmpty() ? FluidStack.EMPTY : drain(kind.copyWithAmount(maxDrain), action);
        }
    }
}
