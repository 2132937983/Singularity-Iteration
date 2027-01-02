package com.miophas.singularity_iteration.common.blockentity.wiring.terminal;

import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.wiring.mio_icif_block_energy_terminal;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.DispatchRules;
import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import com.miophas.singularity_iteration.core.runtime.energy.PortTotals;
import com.miophas.singularity_iteration.core.runtime.energy.TopologyClock;
import com.miophas.singularity_iteration.common.blockentity.fusion.FusionPowerPortBlockEntity;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.core.api.energy.grid.DispatchClass;
import com.miophas.singularity_iteration.core.api.energy.grid.IGridDispatch;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.GridAlarms;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay;
import java.util.Arrays;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Energy Management Terminal: monitors the cable network it is attached to.
 *
 * <p>A bounded breadth-first walk over the attached conductors (respecting blocked faces and cable colours) collects the
 * endpoints on the network. It runs again after an edit of the grid, at most every {@link #RESCAN_WINDOWS} seconds, and each
 * minute without one. Once per second the change of the engine's totals of those endpoints becomes EU/t averages, network
 * totals (generation, consumption, storage flow, line loss and charge) and a rolling history. 0.1.11.474: why each machine has
 * the power it has, the limits of the network and the advice are only worked out while a player looks at the terminal.
 * The terminal is passive: it draws no power and adds no load to the grid.
 *
 * <p>Endpoints implementing {@link IRemoteSwitchable} can be switched off from the
 * GUI, which cuts them from the grid (no input, no output, machines stop).
 */
@SuppressWarnings("null")
public class EnergyTerminalBlockEntity extends StatefulBlockEntity implements MenuProvider {
    public static final int WINDOW = 20;            // ticks per sample
    public static final int RESCAN_WINDOWS = 5;     // topology walk every 5 s
    public static final int MAX_CONDUCTORS = 32_768;
    /** 0.1.11.474: the consumers that a terminal diagnoses in one second; the snapshot says how many it left out. */
    public static final int MAX_DIAGNOSED = 1024;
    private static final int RESCAN_TICKS = 1200, UNSEEN_RESCAN_WINDOWS = 30, MAX_SURVEYED = 64;

    private final List<BlockPos> devicePos = new ArrayList<>();
    private final List<EnergyNetworkSnapshot.Category> deviceCat = new ArrayList<>();
    private final List<Integer> deviceSubnet = new ArrayList<>();
    private List<NetworkWalker.Subnet> subnets = new ArrayList<>();
    /** 0.1.11.474: the totals of each device at the last sample, and when that was. */
    private Long2ObjectOpenHashMap<PortTotals> before = new Long2ObjectOpenHashMap<>();
    private long sampledAt = Long.MIN_VALUE;
    /** The state of the level that the last walk saw, and when it ran. */
    private long walkStamp, walkedAt;
    private final GridHistory hours = new GridHistory();
    private static final int[] NO_HOURS = new int[0];
    /** Global mode: the walk crosses transformers and reports the whole multi-voltage system. */
    private boolean globalMode = true;
    private int conductors;
    /** 0.1.11.455: the dispatch order this terminal chose for its networks (null: the server's) and when. */
    @Nullable private DispatchRule chosen;
    private boolean critical;
    private long chosenAt;
    private boolean unloading;
    private boolean truncated;
    private int windowTick, windowCount;
    private boolean needsRescan = true;
    private final float[] genHistory = new float[EnergyNetworkSnapshot.HISTORY];
    private final float[] useHistory = new float[EnergyNetworkSnapshot.HISTORY];
    private final float[] chargeHistory = new float[EnergyNetworkSnapshot.HISTORY];
    /** 0.1.10.22 (G7): engine cost history, the walk's links and bounding box, the cost counters of the last window. */
    private final float[] costHistory = new float[EnergyNetworkSnapshot.HISTORY];
    private List<int[]> links = new ArrayList<>();
    @Nullable private NetworkWalker.Result lastWalk;
    private long[] lastNanos = new long[0];
    private EnergyNetworkSnapshot latest = new EnergyNetworkSnapshot();
    private int version;

    public EnergyTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.ENERGY_TERMINAL.get(), pos, state);
    }

    public EnergyNetworkSnapshot snapshot() { return latest; }
    public int version() { return version; }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.energy_terminal");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        windowTick = WINDOW - 1;   // the first picture comes on the next tick, with everything that is only worked out for a viewer
        return new EnergyTerminalMenu(containerId, inventory, this);
    }

    // ------------------------------------------------------------------ server tick
    public static void serverTick(Level level, BlockPos pos, BlockState state, EnergyTerminalBlockEntity terminal) {
        if (!(level instanceof ServerLevel server)) return;
        terminal.tickServer(server, state);
    }

    private void tickServer(ServerLevel level, BlockState state) {
        if (++windowTick < WINDOW) return;
        windowTick = 0;
        windowCount++;
        if (needsRescan || due(level)) {
            rescan(level);
            needsRescan = false;
            windowCount = 0;
        }
        publish(level);
        boolean active = !devicePos.isEmpty();
        if (state.hasProperty(mio_icif_block_energy_terminal.ACTIVE) && state.getValue(mio_icif_block_energy_terminal.ACTIVE) != active) {
            level.setBlock(worldPosition, state.setValue(mio_icif_block_energy_terminal.ACTIVE, active), 3);
            // 0.1.11.451: the terminal comes on with its net and goes off with it; it fails when someone is at it
            sound(level, active ? mio_icif_sounds.TERMINAL_BOOT : viewed(level) ? mio_icif_sounds.TERMINAL_OFFLINE : mio_icif_sounds.TERMINAL_SHUTDOWN);
        }
    }

    /** Whether the cables must be walked again: something changed, or the last walk is a minute old. */
    private boolean due(ServerLevel level) {
        long now = level.getGameTime();
        if (now - walkedAt >= RESCAN_TICKS || now < walkedAt) return true;
        return windowCount >= (viewed(level) ? RESCAN_WINDOWS : UNSEEN_RESCAN_WINDOWS) && stamp(level) != walkStamp;
    }

    private static long stamp(ServerLevel level) {
        var engine = IndependentSiEnergy.current(level.getServer());
        return TopologyClock.stamp(level) * 31 + (engine == null ? 0 : engine.layoutStamp(level));
    }

    private void sound(ServerLevel level, DeferredHolder<SoundEvent, SoundEvent> sound) {
        level.playSound(null, worldPosition, sound.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** Walks the attached conductors (and, in global mode, across transformers) and records every endpoint reached. */
    private void rescan(ServerLevel level) {
        walkStamp = stamp(level);
        walkedAt = level.getGameTime();
        NetworkWalker.Result r = NetworkWalker.walk(level, worldPosition,
            globalMode ? NetworkWalker.Scope.SYSTEM : NetworkWalker.Scope.SEGMENT, MAX_CONDUCTORS, EnergyNetworkSnapshot.MAX_COUNTED);
        devicePos.clear();
        deviceCat.clear();
        deviceSubnet.clear();
        devicePos.addAll(r.devices);
        deviceCat.addAll(r.categories);
        deviceSubnet.addAll(r.deviceSubnet);
        subnets = r.subnets;
        conductors = r.conductors;
        truncated = r.truncated;
        links = r.links;
        lastWalk = r;
        sendDispatch(level);
        lastNanos = new long[devicePos.size()];
        IndependentSiEnergy engine = IndependentSiEnergy.current(level.getServer());
        if (engine != null) for (int i = 0; i < devicePos.size(); i++) lastNanos[i] = engine.settleNanos(level, devicePos.get(i));
    }

    public boolean globalMode() { return globalMode; }

    /** GUI request: the dispatch order of the networks this terminal watches; mode -1 is the server's. */
    public boolean setDispatch(int mode, int reserve) {
        if (!(level instanceof ServerLevel server) || mode < -1 || mode >= IndependentEnergyMode.DispatchMode.values().length) return false;
        chosen = mode < 0 ? null : new DispatchRule(IndependentEnergyMode.DispatchMode.values()[mode], reserve);
        chosenAt = Math.max(server.getGameTime(), chosenAt + 1);
        sendDispatch(server);
        windowTick = WINDOW - 1;
        setChanged();
        sound(server, mio_icif_sounds.TERMINAL_PRIORITY);
        return true;
    }

    private void sendDispatch(ServerLevel level) {
        var engine = IndependentSiEnergy.current(level.getServer());
        if (engine == null || lastWalk == null) return;
        var at = conductorsOf(lastWalk);
        // a newer order of another terminal on this network counts, and this one takes it over
        for (var place : at) {
            var other = engine.dispatchOrder(level, place);
            if (other != null && other.stamp() > chosenAt) { chosen = other.rule(); chosenAt = other.stamp(); setChanged(); }
        }
        if (chosen != null) chosen = chosen.guard(critical);
        if (chosenAt > 0) engine.setDispatch(level, worldPosition, at, new DispatchRules.Order(chosen, chosenAt));
    }

    /** 0.1.11.475: whether the network has a critical load: then the smart order keeps the last of the storage for it. */
    private void guard(ServerLevel level, boolean critical) {
        if (this.critical == critical) return;
        this.critical = critical;
        if (chosen != null) sendDispatch(level);
    }

    private static List<BlockPos> conductorsOf(NetworkWalker.Result walk) {
        var out = new ArrayList<BlockPos>();
        for (var net : walk.subnets) if (net.conductor != null) out.add(net.conductor);
        return out;
    }

    /** The chunk goes: the order stays in force until the server stops. */
    @Override
    public void onChunkUnloaded() { unloading = true; super.onChunkUnloaded(); }

    @Override
    public void setRemoved() {
        if (!unloading && level instanceof ServerLevel server) {
            var engine = IndependentSiEnergy.current(server.getServer());
            if (engine != null) engine.clearDispatch(server, worldPosition);
        }
        super.setRemoved();
    }

    /** GUI request: switch between this sub-network and the whole system across transformers. */
    public void setGlobalMode(boolean global) {
        if (globalMode == global) return;
        globalMode = global;
        needsRescan = true;
        windowTick = WINDOW - 1;          // publish on the next tick
        setChanged();
    }

    /** 0.1.11.281: true while a player has this terminal's screen (or its monitoring panel) open. */
    private boolean viewed(ServerLevel level) {
        for (var player : level.players())
            if (player.containerMenu instanceof EnergyTerminalMenu menu && menu.blockEntity == this)
                return true;
        return false;
    }

    /** Turns what passed since the last sample into averages, totals and history. */
    private void publish(ServerLevel level) {
        boolean viewed = viewed(level);
        long now = level.getGameTime(), ticks = Math.max(1, now - sampledAt);
        boolean first = sampledAt == Long.MIN_VALUE || now < sampledAt;
        sampledAt = now;
        int[] place = new int[devicePos.size()];   // the row of each device, -1 for one that is gone
        Arrays.fill(place, -1);
        var engine = IndependentSiEnergy.current(level.getServer());
        var last = before;
        before = new Long2ObjectOpenHashMap<>(devicePos.size());
        EnergyNetworkSnapshot s = new EnergyNetworkSnapshot();
        s.global = globalMode;
        s.deviceCount = devicePos.size();
        for (NetworkWalker.Subnet n : subnets) {
            EnergyNetworkSnapshot.Subnet out = new EnergyNetworkSnapshot.Subnet();
            out.conductors = n.conductors;
            out.ratedPacket = n.ratedPacket;
            s.subnets.add(out);
        }
        long storageStored = 0, storageCap = 0, bufferStored = 0, bufferCap = 0;
        boolean hasStorage = false, guarded = false;
        Set<Object> counted = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < devicePos.size(); i++) {
            BlockPos at = devicePos.get(i);
            BlockEntity be = level.isLoaded(at) ? level.getBlockEntity(at) : null;
            if (be == null || be.isRemoved()) continue;
            EnergyNetworkSnapshot.Category cat = deviceCat.get(i);
            var totals = engine == null ? PortTotals.NONE : engine.totals(level, at);
            before.put(at.asLong(), totals);
            var old = first ? null : last.get(at.asLong());
            var mean = old == null ? PortTotals.NONE : totals.since(old).per(ticks);
            // what left the block: what arrived elsewhere and what the cables took of it
            double in = mean.in(), out = mean.spent();
            s.lost += mean.lost();
            // storage ports report the store of their structure or account, counted once
            var store = NetworkWalker.store(be);
            long stored = store == null ? 0 : store.stored(), cap = store == null ? 0 : store.capacity();
            boolean firstOfOwner = store == null || counted.add(store.owner());
            boolean switchable = be instanceof IRemoteSwitchable;
            boolean disabled = switchable && ((IRemoteSwitchable) be).isRemotelyDisabled();
            double rated = rated(be, cat, in, out, disabled);
            if (cat == EnergyNetworkSnapshot.Category.STORAGE || cat == EnergyNetworkSnapshot.Category.TRANSFORMER) {
                var limits = engine == null ? null : engine.limits(level, at);
                rated = limits == null ? 0 : limits.send();
            }
            int subnetIndex = i < deviceSubnet.size() ? deviceSubnet.get(i) : -1;
            EnergyNetworkSnapshot.Subnet sub = subnetIndex >= 0 && subnetIndex < s.subnets.size() ? s.subnets.get(subnetIndex) : null;
            double voltage = totals.packet();
            // 0.1.10.22 (G3 / G4): dispatch class of generators, priority of loads and storage
            int dispatch = -1, priority = -1;
            if (cat == EnergyNetworkSnapshot.Category.GENERATOR) {
                boolean fuel = be instanceof IGridDispatch g
                    && g.dispatchClass() == DispatchClass.DISPATCHABLE;
                dispatch = fuel ? 1 : 0;
                if (fuel) s.generationFuel += out; else s.generationMustRun += out;
                if (!disabled) s.available += Math.max(out, available(be, rated));
            }
            if ((cat == EnergyNetworkSnapshot.Category.CONSUMER || cat == EnergyNetworkSnapshot.Category.STORAGE)
                    && be instanceof ILoadPriority p) {
                priority = p.loadPriority().ordinal();
                if (priority == 0 && cat == EnergyNetworkSnapshot.Category.CONSUMER && !disabled) { s.criticalDemand += rated; guarded = true; }
            }
            // 0.1.11.277: why each consumer has the power it has; a critical load short of it raises the alarm (with the
            // reason as its detail), instead of the rated draw against the input of the window
            // 0.1.11.281: every consumer only while a player has this terminal open (a diagnosis keeps the machine's supply
            // probe on, a cost in every settlement window); the critical ones always, for the alarm
            if (cat == EnergyNetworkSnapshot.Category.CONSUMER && (viewed || priority == 0)) {
                boolean asked = priority == 0 || s.power.size() < MAX_DIAGNOSED;
                var power = asked ? PowerDiagnosis.diagnose(level, at) : null;
                if (power != null) {
                    s.power.put(at.asLong(), power);
                    if (priority == 0 && !disabled && power.missing()) {
                        double missing = Math.max(0, power.wanted() - power.got());
                        s.criticalShortfall += missing;
                        GridAlarms.shortfall(level, at, power.reason().ordinal(), missing);
                    }
                } else if (!asked) s.unchecked++;
            }
            if (cat == EnergyNetworkSnapshot.Category.PROTECTION && be instanceof IndependentSpecialCableBlockEntity cable
                    && cable.protective() && s.breakers.size() < EnergyNetworkSnapshot.MAX_BREAKERS) {
                var relay = cable.relay();
                cable.refreshLineVoltage();
                // 0.1.11.34: the voltage it opens above (the line's when automatic; 0 = none) and the flow (0 = not set)
                s.breakers.add(new EnergyNetworkSnapshot.Breaker(at, relay.kind().ordinal(), relay.state().ordinal(), relay.lastCause().ordinal(),
                    relay.lastFlow(), relay.ratedFlow(), relay.effectiveVoltage(), relay.delay(), relay.autoReclose(), relay.recloseIn(),
                    relay.recentTrips(), (float) relay.heat()));
            }
            switch (cat) {
                case GENERATOR -> { s.generation += out; s.generationCapacity += rated;
                    if (sub != null) { sub.generation += out; sub.generationCapacity += rated; } }
                case CONSUMER -> { s.consumption += in; s.demand += rated;
                    if (sub != null) { sub.consumption += in; sub.demand += rated; } }
                case STORAGE -> { s.storageIn += in; s.storageOut += out;
                    if (firstOfOwner) { storageStored = EnergyNetworkSnapshot.sum(storageStored, stored); storageCap = EnergyNetworkSnapshot.sum(storageCap, cap); }
                    hasStorage = true;
                    if (sub != null) { sub.storageIn += in; sub.storageOut += out; } }
                default -> { }
            }
            if (sub != null) { sub.devices++; sub.measuredPacket = Math.max(sub.measuredPacket, voltage); }
            if (firstOfOwner) { bufferStored = EnergyNetworkSnapshot.sum(bufferStored, stored); bufferCap = EnergyNetworkSnapshot.sum(bufferCap, cap); }
            place[i] = s.devices.size();
            s.devices.add(new EnergyNetworkSnapshot.Device(at, BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString(),
                cat, in, out, stored, cap, switchable, disabled, rated, subnetIndex, voltage, priority, dispatch));
        }
        // 0.1.10.22 (G7): links of the diagram, alarms near this network, engine cost of its windows
        for (int[] link : links) if (link[0] < place.length && place[link[0]] >= 0) s.links.add(new EnergyNetworkSnapshot.Link(place[link[0]], link[1]));
        var walk = lastWalk;
        if (walk != null) {
            var all = GridAlarms.recent(level);
            for (int i = all.size() - 1; i >= 0 && s.alarms.size() < EnergyNetworkSnapshot.MAX_ALARMS; i--) {
                var alarm = all.get(i);
                BlockPos at = BlockPos.of(alarm.pos());
                if (!walk.near(at, 2)) continue;
                s.alarms.add(new EnergyNetworkSnapshot.Alarm(alarm.time(), alarm.type().ordinal(), at, alarm.detail(), alarm.value()));
            }
        }
        long nanos = 0;
        if (engine != null && lastNanos.length == devicePos.size()) {
            for (int i = 0; i < devicePos.size(); i++) {
                long spent = engine.settleNanos(level, devicePos.get(i));
                if (spent >= lastNanos[i]) nanos += spent - lastNanos[i];
                lastNanos[i] = spent;
            }
        }
        s.costMicros = nanos / 1000F / ticks;
        s.gameTime = now;
        sendDispatch(level);
        var rule = chosen != null ? chosen : IndependentEnergyMode.dispatchRule();
        s.dispatchMode = rule.mode().ordinal();
        s.dispatchChosen = chosen != null;
        s.reserve = rule.reserve();
        s.stored = hasStorage ? storageStored : bufferStored;
        s.capacity = hasStorage ? storageCap : bufferCap;
        s.conductors = conductors;
        s.truncated = truncated;
        if (walk != null) { s.edges = walk.edges; s.idleConductors = walk.idleConductors; }
        // a sample that came early (a button, a player who opened the window) is shown, but is no second of the history
        if (!first && ticks >= WINDOW) {
            shift(costHistory, s.costMicros);
            shift(genHistory, (float) s.generation);
            shift(useHistory, (float) s.consumption);
            shift(chargeHistory, s.chargeFraction());
            if (hours.add(s.generation, s.consumption, s.chargeFraction())) setChanged();
        }
        System.arraycopy(costHistory, 0, s.costHistory, 0, costHistory.length);
        System.arraycopy(genHistory, 0, s.genHistory, 0, genHistory.length);
        System.arraycopy(useHistory, 0, s.useHistory, 0, useHistory.length);
        System.arraycopy(chargeHistory, 0, s.chargeHistory, 0, chargeHistory.length);
        hours.copyTo(s.hours);
        guard(level, guarded);
        if (viewed) GridAnalysis.complete(s, engine == null ? List.of() : survey(level, engine, s));
        latest = s;
        version++;
    }

    /** 0.1.11.474: what only the engine knows about each run of cables: its loss, what it bears, and a packet that would burn something. */
    private List<GridNote> survey(ServerLevel level, IndependentSiEnergy engine, EnergyNetworkSnapshot s) {
        var risks = new ArrayList<GridNote>();
        for (int i = 0; i < subnets.size() && i < MAX_SURVEYED; i++) {
            BlockPos cable = subnets.get(i).conductor;
            var line = cable == null ? null : engine.readLine(level, cable);
            if (line == null) continue;
            var sub = s.subnets.get(i);
            sub.lost = line.lost();
            sub.packetLimit = Double.isInfinite(line.packetLimit()) ? 0 : line.packetLimit();
            var hazard = engine.hazard(level, cable);
            if (hazard == null || risks.size() >= 3) continue;
            var victim = hazard.victim();
            BlockPos at = victim == null ? hazard.source() : victim;
            risks.add(new GridNote(victim == null ? GridNote.Kind.LOUD_CABLE : GridNote.Kind.LOUD_MACHINE, at,
                BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString(), 1, hazard.packet(), hazard.limit()));
        }
        return risks;
    }

    /**
     * Theoretical EU/t of a device: a generator's nameplate output, a processing machine's
     * draw while working (upgrades included). Never below what was actually measured.
     */
    private static double rated(BlockEntity be, EnergyNetworkSnapshot.Category cat, double in, double out, boolean disabled) {
        if (disabled) return 0;
        try {
            if (cat == EnergyNetworkSnapshot.Category.GENERATOR) {
                // 0.1.11.13: the generator's own rated output; 0.1.11.99: a fusion power output port's share of the reactor's
                // output (it is no generator block entity, and its theoretical generation read 0 whenever the grid took nothing)
                float nameplate = be instanceof AbstractGeneratorBlockEntity gen
                    ? full(gen)
                    : be instanceof FusionPowerPortBlockEntity port ? port.ratedOutput() : 0F;
                return Math.max(nameplate, out);
            }
            if (cat == EnergyNetworkSnapshot.Category.CONSUMER) {
                // a machine requests power while it works, or while its buffer is starved (it would work if fed);
                // an idle machine with a full buffer requests nothing, so idle machines never read as "unmet demand"
                if (be instanceof AbstractProcessingMachineBlockEntity machine) {
                    float draw = machine.getEffectiveEnergyPerTick();
                    long stored = machine.getEnergyStorage().getAmount();
                    boolean requesting = machine.isWorking() || stored < Math.max(1F, draw) * 4;
                    return requesting ? Math.max(draw, in) : in;
                }
                return in;
            }
        } catch (RuntimeException ignored) {
            // telemetry must never break the terminal
        }
        return Math.max(in, out);
    }

    /** 0.1.11.455: the full output its own window shows (a hot furnace, not a cold one). */
    private static float full(AbstractGeneratorBlockEntity gen) {
        var run = gen.runReport();
        return run == null ? gen.ratedOutput() : (float) Math.max(run.rated(), gen.ratedOutput());
    }

    /** 0.1.11.455: what a generator could send now; one that does not say is taken at its rated output. */
    private static double available(BlockEntity be, double rated) {
        try {
            return be instanceof AbstractGeneratorBlockEntity gen ? gen.availableOutput() : rated;
        } catch (RuntimeException ignored) {
            return rated;
        }
    }

    private static void shift(float[] history, float value) {
        System.arraycopy(history, 1, history, 0, history.length - 1);
        history[history.length - 1] = value;
    }

    /** Whether a device at {@code target} is on this network. */
    public boolean has(BlockPos target) { return devicePos.contains(target); }

    /** GUI request: flip the remote switch of a device that is on this network. */
    public boolean toggle(BlockPos target) {
        if (!(level instanceof ServerLevel server) || !devicePos.contains(target) || !server.isLoaded(target)) return false;
        if (!(server.getBlockEntity(target) instanceof IRemoteSwitchable switchable)) return false;
        switchable.setRemotelyDisabled(!switchable.isRemotelyDisabled());
        sound(server, switchable.isRemotelyDisabled() ? mio_icif_sounds.TERMINAL_ISOLATE : mio_icif_sounds.TERMINAL_RESTORE);
        // reflect the new state right away instead of waiting for the next window
        List<EnergyNetworkSnapshot.Device> rows = latest.devices;
        for (int i = 0; i < rows.size(); i++) {
            var d = rows.get(i);
            if (d.pos().equals(target)) {
                rows.set(i, new EnergyNetworkSnapshot.Device(d.pos(), d.blockId(), d.category(), d.input(), d.output(),
                    d.stored(), d.capacity(), true, switchable.isRemotelyDisabled(), d.rated(), d.subnet(), d.voltage(), d.priority(), d.dispatch()));
            }
        }
        version++;
        return true;
    }

    /** 0.1.10.22 (G4): GUI request: the load priority of a consumer or storage block on this network. */
    public boolean setPriority(BlockPos target, int priority) {
        if (!(level instanceof ServerLevel server) || !devicePos.contains(target) || !server.isLoaded(target)) return false;
        if (priority < 0 || priority >= LoadPriority.values().length) return false;
        if (!(server.getBlockEntity(target) instanceof ILoadPriority prioritized)) return false;
        var value = LoadPriority.values()[priority];
        prioritized.setLoadPriority(value);
        sound(server, mio_icif_sounds.TERMINAL_PRIORITY);
        List<EnergyNetworkSnapshot.Device> rows = latest.devices;
        for (int i = 0; i < rows.size(); i++) {
            var d = rows.get(i);
            if (d.pos().equals(target)) rows.set(i, new EnergyNetworkSnapshot.Device(d.pos(), d.blockId(), d.category(), d.input(), d.output(),
                d.stored(), d.capacity(), d.switchable(), d.disabled(), d.rated(), d.subnet(), d.voltage(), priority, d.dispatch()));
        }
        version++;
        return true;
    }

    /** 0.1.10.22 (G5): GUI request: close an open breaker of this network (a fuse needs a new fuse item). */
    public boolean resetProtection(BlockPos target) {
        if (!(level instanceof ServerLevel server) || !devicePos.contains(target) || !server.isLoaded(target)) return false;
        if (!(server.getBlockEntity(target) instanceof IndependentSpecialCableBlockEntity cable) || !cable.protective()
                || cable.relay().kind() != ProtectionRelay.Kind.BREAKER) return false;
        boolean changed = cable.resetProtection();
        if (changed) {
            windowTick = WINDOW - 1;
            version++;
            sound(server, mio_icif_sounds.TERMINAL_RESTORE);
        }
        return changed;
    }

    /** Neighbour or cable change near the terminal: walk the network again soon. */
    public void invalidateTopology() {
        needsRescan = true;
    }

    // ------------------------------------------------------------------ client tick (ambient hum)
    /** Client-side state for the ambient hum, driven by {@code EnergyTerminalClient}. */
    public int clientAmbientTimer;

    @Override
    protected void state(StateIO s) {
        super.state(s);
        globalMode = s.io("Global", globalMode);
        int mode = s.opt("Dispatch", chosen == null ? -1 : chosen.mode().ordinal(), -1);
        int reserve = s.opt("Reserve", chosen == null ? DispatchRule.DEFAULT_RESERVE : chosen.reserve(), DispatchRule.DEFAULT_RESERVE);
        chosenAt = s.opt("DispatchAt", chosenAt, 0L);
        int[] saved = s.io("Hours", s.loading() ? NO_HOURS : hours.save());
        if (s.loading()) hours.load(saved);
        if (s.loading()) chosen = mode < 0 || mode >= IndependentEnergyMode.DispatchMode.values().length ? null
            : new DispatchRule(IndependentEnergyMode.DispatchMode.values()[mode], reserve);
        if (s.loading()) needsRescan = true;
    }

}
