package com.miophas.singularity_iteration.common.blockentity.generator;

import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_tunnel_part;
import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_steam_turbine_rotor;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.reactor.SteamReactorCycle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.SteamPhysics;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;

/**
 * 0.1.10.39: the controller of the Steam Tunnel, a large multiblock steam turbine like IC2 Classic's. With its
 * structure formed ({@link SteamTunnelStructure}) it turns steam into EU in steps of 1,024 mB into 640 EU (512 before 0.1.11.455), up to 4 steps a tick
 * (4,096 mB/t into 2,560 EU/t, the 1.6 mB per EU of the small turbine). As in IC2 Classic it runs while its 10,000 EU buffer has room
 * for one step and then makes all the steps the steam allows, so the buffer may go over by up to 3 steps ({@link #MAX_ENERGY}).
 * The power ports of the shell take the EU and send it as HV packets. The steam comes back as the water it was boiled from: IC2
 * Classic boils 1 mB of water into 160 mB of steam and returns 6.4 mB per 1,024 mB, SI boils at 1:100
 * ({@link SteamReactorCycle#STEAM_PER_WATER}) and returns 1 mB per 100 mB, so a reactor loop loses no water either way. Water that
 * does not fit its 2,000 mB tank is lost, and the fluid ports push it into pipes. Steam enters through the controller or a fluid
 * port. No menu: Jade and a right-click show the state. Formed, its front shows one big fan: the controller is the hub, the 8
 * casings around it the blades ({@link #showFan}); it spins and blows steam while the tunnel runs.
 * <p>0.1.10.41: up to three Steam Turbine Rotors in the hollow inside each add their tier's EU to every step (+40 bronze to +200
 * netherite, {@link mio_icif_block_steam_turbine_rotor.Tier}); the steam and water per step stay the same. Without rotors a step
 * makes 640 EU, with three netherite rotors 1,240 EU (4,960 EU/t).
 */
public class SteamTunnelBlockEntity extends StatefulBlockEntity implements IFluidHandler {
    public static final int STEAM_CAPACITY = 16_000, WATER_CAPACITY = 2_000;
    public static final int STEAM_PER_STEP = 1_024, MAX_STEPS = 4, CHECK_TICKS = 20;
    /** EU of a step without rotors; {@link #MAX_STEP_EU} with three netherite rotors. */
    public static final long EU_PER_STEP = mio_icif_block_steam_turbine_rotor.BASE_STEP_EU, ENERGY_CAPACITY = 12_500L;
    public static final int MAX_ROTORS = 3;
    public static final long MAX_STEP_EU = EU_PER_STEP + MAX_ROTORS * (long) mio_icif_block_steam_turbine_rotor.Tier.NETHERITE.bonusEu();
    /** The most the buffer can hold: room for one step lets all 4 run (IC2 Classic), with the largest step there is. */
    public static final long MAX_ENERGY = ENERGY_CAPACITY + (MAX_STEPS - 1) * MAX_STEP_EU;
    /** Running (fan spinning, steam blowing) until this long after the last step: steam that comes in bursts keeps it running. */
    public static final int RUN_HOLD_TICKS = 40;
    /** Why it made nothing in some ticks of the last second ({@link #waitReason}). */
    public static final int WAIT_NONE = 0, WAIT_STEAM = 1, WAIT_BUFFER = 2;
    /** Steam particles a tick out of the front of a running tunnel (client). */
    public static final int PARTICLES_PER_TICK = 3;

    // 0.1.11.12: superheated steam too (twice the EU a step: it costs twice the heat to raise)
    private final FluidTank steam = new FluidTank(STEAM_CAPACITY, stack -> mio_icif_steam_turbine.steam(stack.getFluid()) || mio_icif_steam_turbine.superheated(stack.getFluid())) {
        @Override protected void onContentsChanged() { TickMarks.saved(SteamTunnelBlockEntity.this); }
    };
    private final FluidTank water = new FluidTank(WATER_CAPACITY, stack -> stack.getFluid().isSame(Fluids.WATER)) {
        @Override protected void onContentsChanged() { TickMarks.saved(SteamTunnelBlockEntity.this); }
    };
    private long energy;
    /** Steam already turned into EU whose water (less than 1 mB) is still owed. */
    private int condensate;
    private boolean formed;
    private final List<BlockPos> ports = new ArrayList<>();
    private int checkIn, runHold;
    /** EU made this second so far, and in the last whole second (for the output per tick). */
    private long madeThisSecond, madeLastSecond;
    /** 0.1.10.41: steam used, and the ticks it could not run for lack of steam or room in the buffer, this and last second. */
    private long steamThisSecond, steamLastSecond;
    private int steamWaitThisSecond, steamWaitLastSecond, bufferWaitThisSecond, bufferWaitLastSecond;
    /** The rotors inside (front to back) and the EU of a step with them, as of the last structure check. */
    private List<mio_icif_block_steam_turbine_rotor.Tier> rotors = List.of();
    private long stepEu = EU_PER_STEP;
    /** Why the structure is not formed (a lang key and a position), or null. */
    private @Nullable String problem;
    private @Nullable BlockPos problemAt;

    public SteamTunnelBlockEntity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.STEAM_TUNNEL_ENTITY_TYPE.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SteamTunnelBlockEntity tunnel) {
        if (level.isClientSide) return;
        if (--tunnel.checkIn <= 0) {
            tunnel.checkIn = CHECK_TICKS;
            tunnel.validate();
        }
        // 0.1.11.16: the step EU (steam into the air) times the enthalpy drop of the steam held over that of steam
        long stepEu = Math.round(tunnel.stepEu * tunnel.stateFactor());
        if (tunnel.formed && tunnel.energy + stepEu <= ENERGY_CAPACITY && tunnel.steam.getFluidAmount() >= STEAM_PER_STEP) {
            int steps = Math.min(MAX_STEPS, tunnel.steam.getFluidAmount() / STEAM_PER_STEP);   // IC2 Classic: not capped by the room left
            tunnel.energy += stepEu * steps;
            tunnel.steam.drain(STEAM_PER_STEP * steps, FluidAction.EXECUTE);
            tunnel.condensate += STEAM_PER_STEP * steps;
            int made = tunnel.condensate / SteamReactorCycle.STEAM_PER_WATER;
            tunnel.condensate %= SteamReactorCycle.STEAM_PER_WATER;
            tunnel.water.fill(new FluidStack(Fluids.WATER, made), FluidAction.EXECUTE);   // what does not fit is lost
            tunnel.madeThisSecond += stepEu * steps;
            tunnel.steamThisSecond += (long) STEAM_PER_STEP * steps;
            tunnel.runHold = RUN_HOLD_TICKS;
        } else {
            if (tunnel.formed && tunnel.energy + stepEu > ENERGY_CAPACITY) tunnel.bufferWaitThisSecond++;
            else if (tunnel.formed) tunnel.steamWaitThisSecond++;
            if (tunnel.runHold > 0) tunnel.runHold--;
        }
        if (level.getGameTime() % 20 == 0) {
            tunnel.madeLastSecond = tunnel.madeThisSecond;
            tunnel.madeThisSecond = 0;
            tunnel.steamLastSecond = tunnel.steamThisSecond;
            tunnel.steamThisSecond = 0;
            tunnel.steamWaitLastSecond = tunnel.steamWaitThisSecond;
            tunnel.steamWaitThisSecond = 0;
            tunnel.bufferWaitLastSecond = tunnel.bufferWaitThisSecond;
            tunnel.bufferWaitThisSecond = 0;
        }
        tunnel.setActive(tunnel.formed && tunnel.runHold > 0);
    }

    /** Running or not: the controller's state, and the fan pieces spin with it. */
    private void setActive(boolean active) {
        BlockState state = getBlockState();
        if (!state.hasProperty(mio_icif_block_steam_tunnel.ACTIVE) || state.getValue(mio_icif_block_steam_tunnel.ACTIVE) == active) return;
        level.setBlock(worldPosition, state.setValue(mio_icif_block_steam_tunnel.ACTIVE, active), 3);
        showFan(level, worldPosition, state.getValue(mio_icif_block_steam_tunnel.FACING), formed, active);
    }

    /** Client: a running tunnel blows steam out of its fan, a disc 2.5 blocks across in front of the controller. */
    public static void clientTick(Level level, BlockPos pos, BlockState state) {
        if (!state.getValue(mio_icif_block_steam_tunnel.ACTIVE) || !state.getValue(mio_icif_block_steam_tunnel.FORMED)) return;
        Direction front = state.getValue(mio_icif_block_steam_tunnel.FACING), side = front.getClockWise();
        RandomSource random = level.random;
        for (int i = 0; i < PARTICLES_PER_TICK; i++) {
            double angle = random.nextDouble() * Mth.TWO_PI, radius = Math.sqrt(random.nextDouble()) * 1.25;
            double across = Math.cos(angle) * radius, up = Math.sin(angle) * radius, out = 0.55 + random.nextDouble() * 0.2;
            double speed = 0.18 + random.nextDouble() * 0.12;
            level.addParticle(ParticleTypes.CLOUD,
                pos.getX() + 0.5 + front.getStepX() * out + side.getStepX() * across, pos.getY() + 0.5 + up,
                pos.getZ() + 0.5 + front.getStepZ() * out + side.getStepZ() * across,
                front.getStepX() * speed, 0.02, front.getStepZ() * speed);
        }
    }

    /** Checks the structure and links its ports (every second, at once after a part was removed). */
    public void validate() {
        if (level == null) return;
        Direction facing = getBlockState().getValue(mio_icif_block_steam_tunnel.FACING);
        List<BlockPos> found = new ArrayList<>();
        List<mio_icif_block_steam_turbine_rotor.Tier> inside = new ArrayList<>();
        String why = null;
        BlockPos where = null;
        for (Map.Entry<BlockPos, SteamTunnelStructure.Role> entry : SteamTunnelStructure.layout(worldPosition, facing).entrySet()) {
            BlockPos at = entry.getKey();
            if (entry.getValue() == SteamTunnelStructure.Role.CONTROLLER) continue;
            if (!level.isLoaded(at)) { why = "unloaded"; where = at; break; }
            BlockState state = level.getBlockState(at);
            boolean casing = state.is(mio_icif_blocks.STEAM_TUNNEL_CASING.get());
            boolean port = state.is(mio_icif_blocks.STEAM_TUNNEL_FLUID_PORT.get()) || state.is(mio_icif_blocks.STEAM_TUNNEL_POWER_PORT.get());
            switch (entry.getValue()) {
                case INTERIOR -> {   // 0.1.10.41: air or a Steam Turbine Rotor
                    if (state.getBlock() instanceof mio_icif_block_steam_turbine_rotor rotor) inside.add(rotor.tier());
                    else if (!state.isAir()) why = "air";
                }
                case EDGE -> { if (!casing) why = port ? "port_on_edge" : "casing"; }
                default -> {
                    if (port) found.add(at.immutable());
                    else if (!casing) why = "casing_or_port";
                }
            }
            if (why != null) { where = at; break; }
        }
        boolean ok = why == null;
        problem = why;
        problemAt = where;
        rotors = ok ? List.copyOf(inside) : List.of();
        stepEu = EU_PER_STEP + rotors.stream().mapToLong(mio_icif_block_steam_turbine_rotor.Tier::bonusEu).sum();
        List<BlockPos> linked = ok ? found : List.of();
        if (ok != formed || !linked.equals(ports)) {
            for (BlockPos old : ports)
                if (!linked.contains(old) && level.isLoaded(old) && level.getBlockEntity(old) instanceof SteamTunnelPart part) part.unlink(worldPosition);
            for (BlockPos now : linked) if (level.getBlockEntity(now) instanceof SteamTunnelPart part) part.link(worldPosition);
            ports.clear();
            ports.addAll(linked);
            formed = ok;
            setChanged();
        }
        BlockState own = getBlockState();
        if (own.getValue(mio_icif_block_steam_tunnel.FORMED) != ok)
            level.setBlock(worldPosition, own.setValue(mio_icif_block_steam_tunnel.FORMED, ok), Block.UPDATE_CLIENTS);
        showFan(level, worldPosition, facing, ok, ok && own.getValue(mio_icif_block_steam_tunnel.ACTIVE));
    }

    /**
     * Puts the 8 blade pieces of the big fan on the casings around the controller at {@code controller} ({@code spinning} while the
     * tunnel runs), or takes them off. A casing that already shows a piece of another tunnel keeps it; hiding takes off only this
     * tunnel's pieces.
     */
    public static void showFan(Level level, BlockPos controller, Direction front, boolean show, boolean spinning) {
        if (level.isClientSide) return;
        for (SteamTunnelStructure.Fan piece : SteamTunnelStructure.Fan.of(front)) {
            BlockPos at = piece.casing(controller);
            if (!level.isLoaded(at)) continue;
            BlockState state = level.getBlockState(at);
            if (!state.hasProperty(mio_icif_block_steam_tunnel_part.Casing.FAN)) continue;
            SteamTunnelStructure.Fan now = state.getValue(mio_icif_block_steam_tunnel_part.Casing.FAN);
            BlockState want = state;
            if (show && (now == SteamTunnelStructure.Fan.NONE || now == piece))
                want = state.setValue(mio_icif_block_steam_tunnel_part.Casing.FAN, piece).setValue(mio_icif_block_steam_tunnel_part.Casing.SPINNING, spinning);
            else if (!show && now == piece)
                want = state.setValue(mio_icif_block_steam_tunnel_part.Casing.FAN, SteamTunnelStructure.Fan.NONE).setValue(mio_icif_block_steam_tunnel_part.Casing.SPINNING, false);
            if (want != state) level.setBlock(at, want, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /**
     * A casing, port or rotor was removed (or a rotor placed): every controller in reach checks its structure now (it broke at once
     * in IC2 Classic; a rotor's bonus changes at once).
     */
    public static void partRemoved(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 1, 4)))
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof SteamTunnelBlockEntity tunnel
                    && SteamTunnelStructure.inReach(at, pos)) tunnel.validate();
    }

    // ------------------------------------------------------------------ state for ports, Jade and the right-click

    public boolean isFormed() { return formed; }

    public boolean serves(BlockPos port) { return formed && ports.contains(port); }

    public long energy() { return energy; }

    /** 0.1.10.41: the rotors inside, front to back (empty without rotors or while the structure is not formed). */
    public List<mio_icif_block_steam_turbine_rotor.Tier> rotors() { return rotors; }

    /** 0.1.10.41: EU of one step (1,024 mB of steam): 512 plus the rotors' bonus. */
    public long stepEu() { return stepEu; }

    /**
     * 0.1.10.41: the most EU it can make in a tick (4 steps), which its power ports must be able to send. 0.1.11.446: of the steam it holds:
     * superheated steam makes about twice as much, and one port let only half of that through.
     */
    public long maxEuPerTick() { return MAX_STEPS * Math.round(stepEu * stateFactor()); }

    /** 0.1.10.41: steam used per tick over the last second (4,096 mB at full output). */
    public long steamUsePerTick() { return steamLastSecond / 20; }

    /**
     * 0.1.10.41: why it made nothing in some ticks of the last second: {@link #WAIT_BUFFER} when its buffer had no room for a step
     * (the power ports are not drained), else {@link #WAIT_STEAM} when it had less than 1,024 mB, else {@link #WAIT_NONE}. Counted
     * per tick, not read from the tank: at full feed the tank is empty between ticks.
     */
    public int waitReason() {
        if (!formed) return WAIT_NONE;
        if (bufferWaitLastSecond > 0) return WAIT_BUFFER;
        return steamWaitLastSecond > 0 ? WAIT_STEAM : WAIT_NONE;
    }

    /** EU made per tick, over the last second (2,048 at full steam). */
    public long euPerTick() { return madeLastSecond / 20; }

    /** It converted steam in the last {@link #RUN_HOLD_TICKS} ticks. */
    public boolean running() { return formed && runHold > 0; }

    public FluidStack steam() { return steam.getFluid(); }

    public FluidStack water() { return water.getFluid(); }

    /** A power port takes up to {@code amount} EU from the buffer. */
    public long takeEnergy(long amount) {
        long taken = Math.max(0, Math.min(amount, energy));
        if (taken > 0) { energy -= taken; TickMarks.saved(this); }
        return taken;
    }

    /** EU a power port could not store comes back (never lost). */
    public void returnEnergy(long amount) {
        if (amount > 0) { energy = Math.min(MAX_ENERGY, energy + amount); TickMarks.saved(this); }
    }

    /** The first wrong block of a tunnel that is not formed, or null. */
    public @Nullable BlockPos wrongAt() { return formed ? null : problemAt; }

    /** The state line: running, idle, or why the structure is not formed. */
    public Component status() {
        if (formed) return Component.translatable(running() ? "message.mio_icif.steam_tunnel.running"   // 0.1.10.41: what it waits for
                : waitReason() == WAIT_BUFFER ? "message.mio_icif.steam_tunnel.buffer_full" : "message.mio_icif.steam_tunnel.waiting_steam",
            euPerTick(), ports.size(), stepEu);
        if (problem == null) return Component.translatable("message.mio_icif.steam_tunnel.checking");
        return Component.translatable("message.mio_icif.steam_tunnel.problem." + problem,
            problemAt == null ? "" : problemAt.getX() + ", " + problemAt.getY() + ", " + problemAt.getZ());
    }

    // ------------------------------------------------------------------ fluids: steam in, water out

    @Override public int getTanks() { return 2; }

    @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? steam.getFluid() : water.getFluid(); }

    @Override public int getTankCapacity(int tank) { return tank == 0 ? STEAM_CAPACITY : WATER_CAPACITY; }

    @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank == 0 && steam.isFluidValid(stack); }

    @Override public int fill(FluidStack resource, FluidAction action) { return steam.fill(resource, action); }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) { return water.drain(resource, action); }

    @Override public FluidStack drain(int maxDrain, FluidAction action) { return water.drain(maxDrain, action); }

    // ------------------------------------------------------------------ save

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.tank("Steam", steam);
        s.tank("Water", water);
        energy = Math.clamp(s.io("Energy", energy), 0, MAX_ENERGY);
        condensate = Math.max(0, s.io("Condensate", condensate));
        formed = s.io("Formed", formed);
        s.positions("Ports", ports);
    }

    /** A block entity of the shell that serves a controller (fluid port, power port). */
    public interface SteamTunnelPart {
        void link(BlockPos controller);

        void unlink(BlockPos controller);
    }

    /** The {@link #stateFactor} of superheated steam. */
    public static final double SUPERHEATED = SteamPhysics.work(SteamPhysics.SUPERHEATED, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY)
        / SteamPhysics.work(SteamPhysics.STEAM, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY);

    /** 0.1.11.16: the work of the steam held over that of ordinary steam (1 for steam, about 2 for superheated steam). */
    public double stateFactor() {
        var state = mio_icif_steam_turbine.stateOf(steam.getFluid().getFluid());
        if (state == null) return 1;
        return SteamPhysics.work(state, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY)
            / SteamPhysics.work(SteamPhysics.STEAM, SteamPhysics.ATMOSPHERE, SteamPhysics.TURBINE_EFFICIENCY);
    }

    /** The limit is that of superheated steam and three of the best rotors. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.output", MAX_STEPS * Math.round(MAX_STEP_EU * SUPERHEATED), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.main("spec.mio_icif.output_plain", MAX_STEPS * EU_PER_STEP, SpecSheet.Unit.EU_PER_TICK);
        out.main("spec.mio_icif.steam_use", MAX_STEPS * STEAM_PER_STEP, SpecSheet.Unit.MILLIBUCKETS_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.steam_tank", STEAM_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
        out.detail("spec.mio_icif.water_tank", WATER_CAPACITY, SpecSheet.Unit.MILLIBUCKETS);
    }

    /** 0.1.11.446: the structure, room in the buffer, steam; running, less steam than its 4 steps a tick take. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!formed) {
            out.add(MachineProblem.of(Cause.STRUCTURE).about(status()));
        } else if (running()) {
            long used = steamUsePerTick(), full = (long) STEAM_PER_STEP * MAX_STEPS;
            if (used > 0 && used < full * 0.95 && waitReason() != WAIT_BUFFER)
                out.add(MachineProblem.of(Cause.DERATED).about(Explain.about("steam_supply")).amount(used, full, Unit.MILLIBUCKETS_PER_TICK));
        } else if (energy + Math.round(stepEu * stateFactor()) > ENERGY_CAPACITY) {
            out.add(MachineProblem.of(Cause.STORE_FULL).amount(energy, ENERGY_CAPACITY, Unit.EU));
        } else if (steam.getFluidAmount() < STEAM_PER_STEP) {
            out.add(Explain.noFluid(Explain.name(mio_icif_fluids.STEAM.get()), steam.getFluidAmount(), STEAM_PER_STEP));
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(running());
        if (maxEuPerTick() > 0) out.load((double) euPerTick() / maxEuPerTick()).flow((double) euPerTick() / maxEuPerTick());
    }

    /** 0.1.11.455: the tunnel's own second-long counters. */
    @Override public RunReport runReport() {
        return formed ? new RunReport(RunReport.Kind.MAKES, maxEuPerTick(), euPerTick(), maxEuPerTick() > 0 ? (double) euPerTick() / maxEuPerTick() : 0,
            -1, -1, 0, 0, -1, 0, 0, 0, euPerTick(), new byte[0]) : null;
    }
}
