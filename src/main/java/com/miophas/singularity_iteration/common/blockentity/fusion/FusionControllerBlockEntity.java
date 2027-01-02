package com.miophas.singularity_iteration.common.blockentity.fusion;

import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.common.multiblock.StructureCheck;
import java.util.Locale;
import java.util.function.IntUnaryOperator;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.fusion.mio_icif_block_fusion_controller;
import com.miophas.singularity_iteration.common.event.mio_icif_DamageTypes;
import com.miophas.singularity_iteration.common.fusion.FusionBlanket;
import com.miophas.singularity_iteration.common.energy.LoadFollowing;
import com.miophas.singularity_iteration.common.fusion.FusionPlasma;
import com.miophas.singularity_iteration.common.fusion.FusionStructure;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.menu.fusion.FusionControllerMenu;
import com.miophas.singularity_iteration.common.reactor.ReactorInventory;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.util.RadiationProtectionUtil;
import com.miophas.singularity_iteration.common.util.RadiationShielding;
import com.miophas.singularity_iteration.core.api.advancement.MioAchievements;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.blockentity.reactor.NukeRadiationZoneManager;
import com.miophas.singularity_iteration.common.reactor.ReactorBlastEffects;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Blocks;

/**
 * 0.1.11.92: the fusion reactor's controller. It checks the structure ({@link FusionStructure}), runs the plasma
 * ({@link FusionPlasma}) on the EU it receives (LuV, from cables on any face), runs the blanket ({@link FusionBlanket}) every 20
 * ticks, and keeps the output for the power output ports, which take it as the network asks.
 *
 * <ul>
 *   <li>It runs with a redstone signal, like the fission reactor. It needs a cryogenic port (the magnets), a heating port to
 *       reach ignition, an exhaust port (else helium ash builds up and the plasma disrupts) and a power output port.</li>
 *   <li>Fuel: deuterium fuel rods (0.1.11.94: canned from unstable hot water) and tritium fuel rods (bred from lithium cells,
 *       in the blanket or in a fission reactor) in its fuel slots or through a fuel injection port; a fresh rod gives 10,000
 *       units (a used one the share it has left) and its empty fuel rod back. The plasma uses one unit of each per feed step
 *       and tick at full temperature.</li>
 *   <li>0.1.11.97: the fuel injection ports and the disruption mitigation ports have slots of their own
 *       ({@link FusionItemPortBlockEntity}); every tick the controller takes one rod or cell from them into each of its fuel and
 *       mitigation slots that is empty, and hands its empty fuel rods to the fuel ports.</li>
 *   <li>Once the plasma makes power, the controller keeps {@link #SELF_FEED_TICKS} ticks of magnet upkeep in its input store
 *       from its own output.</li>
 *   <li>A disruption throws the plasma's heat onto the first wall: every component in the blanket's first column is
 *       destroyed and the blanket heats by half its maximum, unless the disruption mitigation slot holds a reactor coolant cell
 *       (0.1.11.94, was ice): one is injected (used up), the components stay whole and the blanket takes
 *       {@link #mitigatedHeatShare} of its maximum, the less the more cold the cell has left (10k 30 %, 30k 20 %, 60k 5 %).
 *       The structure is never damaged by a disruption.</li>
 *   <li>0.1.11.94: a blanket at its maximum heat (from its own cycle or a disruption) melts down: the reactor explodes as a
 *       nuclear blast of {@link #explosionPower()} (config fusionExplosionMultiplier x reactorExplosionPowerLimit, by default
 *       50 x 45 = 2,250: 50 times the fission reactor's strongest; the blast's radius is twice that, at most 2,000 blocks),
 *       centred on the torus. With the multiplier at 0 the overheated blanket only disrupts the plasma, as before.</li>
 *   <li>While the plasma burns, living things within {@link #RADIATION_RANGE} blocks of the torus take radiation (0-3 a second,
 *       less through shielding; full hazmat and quantum armour protect).</li>
 * </ul>
 */
public class FusionControllerBlockEntity extends AbstractEnergyBlockEntity implements MenuProvider {
    public static final long INPUT_CAPACITY = 20_000_000L, INPUT_RATE = 64L * 32_768L;
    public static final int SLOT_DEUTERIUM = 54, SLOT_TRITIUM = 55, SLOT_EMPTY_CELL = 56, SLOT_EMPTY_ROD = 57, SLOT_MITIGATION = 58,
        SLOTS = 59;
    public static final long FUEL_PER_CELL = 10_000L, TANK = 50_000L;
    public static final int CHECK_FORMED = 100, CHECK_UNFORMED = 40, CYCLE_TICKS = 20, SELF_FEED_TICKS = 40, RADIATION_RANGE = 16;

    /** Problems shown by the screen (the first that applies). */
    public enum Status { OK, UNFORMED, NO_SIGNAL, NO_CRYO, NO_HEATER, NO_EXHAUST, NO_POWER_PORT, NO_FUEL, BLANKET_INVALID }

    /** A port that serves a controller: it is told when the controller takes it in or lets it go. */
    public interface FusionPart {
        void link(BlockPos controller);
        void unlink(BlockPos controller);
    }

    private static final Map<Level, Set<BlockPos>> LOADED = Collections.synchronizedMap(new WeakHashMap<>());

    private final FusionPlasma plasma = new FusionPlasma();
    private final StoredItems items = new StoredItems(SLOTS) {
        @Override public int getSlotLimit(int slot) { return slot < FusionBlanket.SLOTS ? 1 : 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return valid(slot, stack); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private int feed = FusionPlasma.MIN_FEED;
    /** 0.1.11.475: the feed step that the plasma gets now: {@link #feed}, or less while it follows the load ({@link LoadFollowing}); 0 = not set yet. */
    private int fedNow;
    private boolean following;
    private long spilled;
    private long deuterium, tritium, hull, maxHull = 10_000, output, buffer;
    private double fissionEu, lithiumShare;
    /** 0.1.11.135: the blanket's heat (EU/t), energy multiplication, fissions per neutron, tritium breeding ratio. */
    private long thermal;
    private double multiplication, fissionsPerNeutron, tbr;
    private long cycleFuel;
    private boolean formed, blanketOverheated, blanketInvalid, recheck = true;
    private int checkIn, cycleIn, radiationIn = 20;
    private final List<BlockPos> ports = new ArrayList<>();
    /** 0.1.11.97: the fuel injection and disruption mitigation ports among {@link #ports} (they have slots). */
    private final List<BlockPos> itemPorts = new ArrayList<>();
    private int powerPorts, heaters, cyclotron, fuelPorts, exhausts, cryos, mitigations;
    private @Nullable BlockPos wrongAt;
    private @Nullable FusionStructure.Part expected;
    private long lastFusion, lastHeating, lastUsed;

    public FusionControllerBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, mio_icif_block_entities.FUSION_CONTROLLER_ENTITY_TYPE.get(), INPUT_CAPACITY, INPUT_RATE, 0, CableTier.LuV);
    }

    /** 0.1.11.94: the reactor coolant cells (10k, 30k, 60k) the disruption mitigation takes (it took ice before). */
    public static final List<String> COOLANT_CELLS = List.of("reactor/item_reactor_collant_simple", "reactor/item_reactor_collant_triple",
        "reactor/item_reactor_coolant_six");
    /** The cold of a fresh 60k coolant cell: the best mitigation. */
    public static final long BEST_COLD = 60_000L;
    public static final double UNMITIGATED_HEAT_SHARE = 0.5;

    /**
     * What the disruption mitigation takes: 0.1.11.137, frozen neon pellets (shattered pellet injection), and for this version
     * still the coolant cells (to be dropped in a later version).
     */
    public static boolean isCoolant(ItemStack stack) {
        return isNeonPellet(stack) || isCoolantCell(stack);
    }

    /** 0.1.11.137: a frozen neon pellet. */
    public static boolean isNeonPellet(ItemStack stack) {
        return !stack.isEmpty() && stack.is(mio_icif_normal.FROZEN_NEON_PELLET.get());
    }

    /** A reactor coolant cell (10k, 30k, 60k): the mitigation until 0.1.11.136, kept for one version. */
    public static boolean isCoolantCell(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("mio_icif") && COOLANT_CELLS.contains(id.getPath());
    }

    /** 0.1.11.137: the share of the blanket's maximum heat a disruption gives with a neon pellet, at the reference plasma. */
    public static final double NEON_HEAT_SHARE = 0.05;
    /** 0.1.11.137: an unmitigated disruption destroys the first column only from this share of the reference plasma's energy. */
    public static final double DESTROY_FROM = 0.25;
    /** 0.1.11.137: the magnet blast and the contamination of a meltdown (when it is not the old nuclear one). */
    public static final float MAGNET_BLAST_POWER = 16.0F;
    /** 0.1.11.137: the eight blasts round the plasma ring (one by each toroidal field coil). */
    public static final float COIL_BLAST_POWER = 8.0F;
    public static final int COIL_BLASTS = 8;

    /** 0.1.11.137: {@link #COIL_BLASTS} plasma cells evenly spread by angle round the torus's centre, at the ring's mid-plane. */
    public static List<BlockPos> coilBlastPoints(List<BlockPos> plasma, BlockPos centre) {
        List<BlockPos> out = new ArrayList<>();
        if (plasma.isEmpty()) return out;
        double midY = plasma.stream().mapToInt(BlockPos::getY).average().orElse(centre.getY());
        for (int k = 0; k < COIL_BLASTS; k++) {
            double angle = 2 * Math.PI * k / COIL_BLASTS;
            BlockPos best = null;
            double bestScore = Double.MAX_VALUE;
            for (BlockPos p : plasma) {
                double a = Math.atan2(p.getZ() - centre.getZ(), p.getX() - centre.getX());
                double d = Math.abs(Math.atan2(Math.sin(a - angle), Math.cos(a - angle))) * 10 + Math.abs(p.getY() - midY);
                if (d < bestScore) { bestScore = d; best = p; }
            }
            if (best != null && !out.contains(best)) out.add(best);
        }
        return out;
    }
    public static final int CONTAMINATION_RADIUS = 48;
    public static final float CONTAMINATION_POWER = 400.0F;

    /** 0.1.11.137: a plasma's thermal energy over the reference burn's: what a disruption throws onto the wall scales with it. */
    public static double energyShare(double joules) {
        return Math.max(0, joules / FusionPlasma.thermalJoules(FusionPlasma.REFERENCE_DENSITY, FusionPlasma.REFERENCE_KEV));
    }

    /** The cold a coolant cell has left: its capacity less the heat it holds (0 for anything else). */
    public static long coldOf(ItemStack stack) {
        if (!isCoolantCell(stack)) return 0;
        try {
            var part = ReactorInventory.read(stack.copyWithCount(1));
            return part == null ? 0 : Math.max(0, part.profile().capacity() - part.stored());
        } catch (IllegalArgumentException | IllegalStateException e) {
            return 0;
        }
    }

    /** The share of the blanket's maximum heat a disruption mitigated by a cell with {@code cold} left gives: 30 % to 5 %. */
    public static double mitigatedHeatShare(long cold) {
        double s = Math.max(0, Math.min(1, cold / (double) BEST_COLD));
        return 0.30 - 0.25 * s;
    }

    /** 0.1.11.94: the meltdown's blast power: the multiplier times the fission reactor's power limit (0: no blast). */
    public static float explosionPower(double multiplier, int fissionLimit) {
        if (!(multiplier > 0) || fissionLimit <= 0) return 0;
        return (float) (multiplier * fissionLimit);
    }

    public static float explosionPower() {
        return explosionPower(Singularity_Iteration_Config.FUSION_EXPLOSION_MULTIPLIER.get(),
            Singularity_Iteration_Config.REACTOR_EXPLOSION_POWER_LIMIT.get());
    }

    static boolean valid(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (slot < FusionBlanket.SLOTS) return ReactorInventory.supported(stack);
        return switch (slot) {
            case SLOT_DEUTERIUM -> stack.is(mio_icif_normal.DEUTERIUM_CELL.get());
            case SLOT_TRITIUM -> stack.is(mio_icif_normal.TRITIUM_CELL.get());
            case SLOT_MITIGATION -> isCoolant(stack);
            default -> false;   // the empty cells only come out
        };
    }

    // ------------------------------------------------------------------ structure

    /** A fusion part next to {@code pos} was broken or replaced: the controllers in reach check their structure on their next tick. */
    public static void partRemoved(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        Set<BlockPos> at = LOADED.get(level);
        if (at == null) return;
        List<BlockPos> copy;
        synchronized (LOADED) { copy = new ArrayList<>(at); }
        for (BlockPos c : copy)
            if (c.distSqr(pos) <= 30 * 30 && level.isLoaded(c) && level.getBlockEntity(c) instanceof FusionControllerBlockEntity controller) controller.recheck = true;
    }

    private Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(mio_icif_block_fusion_controller.FACING) ? s.getValue(mio_icif_block_fusion_controller.FACING) : Direction.EAST;
    }

    public void validate() {
        if (level == null || level.isClientSide) return;
        FusionStructure.Check check = FusionStructure.tokamak().check(level, worldPosition, facing());
        List<BlockPos> found = check.formed() ? check.ports() : List.of();
        boolean changed = check.formed() != formed || !found.equals(ports);
        wrongAt = check.wrongAt();
        expected = check.expected();
        if (changed) {
            for (BlockPos old : ports) {
                if (!found.contains(old) && level.isLoaded(old)) {
                    if (level.getBlockEntity(old) instanceof FusionPart part) part.unlink(worldPosition);
                    FusionPortRegistry.unlink(level, old);
                }
            }
            for (BlockPos now : found) {
                if (level.getBlockEntity(now) instanceof FusionPart part) part.link(worldPosition);
                FusionPortRegistry.link(level, now, worldPosition);
            }
            boolean wasFormed = formed;
            ports.clear();
            ports.addAll(found);
            formed = check.formed();
            if (formed && !wasFormed) MioAchievements.at(level, worldPosition, "fusion_formed", "formed");
            setChanged();
        }
        countPorts();
        BlockState own = getBlockState();
        if (own.hasProperty(mio_icif_block_fusion_controller.FORMED) && own.getValue(mio_icif_block_fusion_controller.FORMED) != formed)
            level.setBlock(worldPosition, own.setValue(mio_icif_block_fusion_controller.FORMED, formed), Block.UPDATE_CLIENTS);
    }

    private void countPorts() {
        powerPorts = heaters = cyclotron = fuelPorts = exhausts = cryos = mitigations = 0;
        itemPorts.clear();
        if (level == null || !formed) return;
        for (BlockPos p : ports) {
            BlockState s = level.getBlockState(p);
            if (s.is(mio_icif_blocks.FUSION_POWER_PORT.get())) powerPorts++;
            else if (s.is(mio_icif_blocks.FUSION_NBI_PORT.get())) heaters++;
            else if (s.is(mio_icif_blocks.FUSION_ECRH_PORT.get())) { heaters++; cyclotron++; }
            else if (s.is(mio_icif_blocks.FUSION_FUEL_PORT.get())) { fuelPorts++; itemPorts.add(p); }
            else if (s.is(mio_icif_blocks.FUSION_EXHAUST_PORT.get())) exhausts++;
            else if (s.is(mio_icif_blocks.FUSION_CRYO_PORT.get())) cryos++;
            else if (s.is(mio_icif_blocks.FUSION_MITIGATION_PORT.get())) { mitigations++; itemPorts.add(p); }
        }
    }

    /** 0.1.11.97: rods and cells from the fuel and mitigation ports into the empty slots; the empty fuel rods out to them. */
    private void servePorts() {
        if (level == null || !formed) return;
        for (BlockPos p : itemPorts)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof FusionItemPortBlockEntity port) port.serve(items);
    }

    public boolean serves(BlockPos port) { return formed && ports.contains(port); }

    // ------------------------------------------------------------------ tick

    public static void tick(Level level, BlockPos pos, BlockState state, FusionControllerBlockEntity c) {
        if (level.isClientSide) return;
        if (c.recheck || --c.checkIn <= 0) {
            c.recheck = false;
            c.checkIn = c.formed ? CHECK_FORMED : CHECK_UNFORMED;
            c.validate();
        }
        c.servePorts();
        c.takeFuel();
        boolean signal = !c.isRemotelyDisabled() && level.hasNeighborSignal(pos);
        boolean run = signal && c.cryos > 0 && !c.blanketInvalid;
        boolean hadPlasma = c.plasma.hasPlasma();
        double kevBefore = c.plasma.kev(), energyBefore = c.plasma.thermalEnergy();
        c.follow(level);
        FusionPlasma.Result r = c.plasma.tick(new FusionPlasma.Inputs(c.formed, run, c.fedNow, c.heaters, c.cyclotron, c.apiGetStoredEnergy(),
            c.deuterium, c.tritium, c.exhausts > 0, c.blanketOverheated));
        if (r.energyUsed() > 0) c.apiUseEnergy(r.energyUsed(), false);
        c.deuterium -= r.fuelUsed();
        c.cycleFuel += r.fuelUsed();
        c.tritium -= r.fuelUsed();
        c.lastFusion = r.fusionPower();
        c.lastHeating = r.heating();
        c.lastUsed = r.energyUsed();
        switch (r.event()) {
            case IGNITION -> MioAchievements.at(level, pos, "fusion_ignition", "ignited");
            case DISRUPTION -> c.disrupt(hadPlasma, energyBefore);
            default -> { }
        }
        if (!c.plasma.hasPlasma()) c.output = 0;
        if (c.output <= 0) c.spilled = 0;

        if (--c.cycleIn <= 0) {
            c.cycleIn = CYCLE_TICKS;
            c.blanketCycle(r.neutronPower());
            c.cycleFuel = 0;
        }
        // 0.1.11.94: a blanket at its maximum heat melts down (with the blast off, the plasma only disrupts, as before)
        if (c.hull >= c.maxHull && c.formed && c.meltdown((ServerLevel) level)) return;
        // the output of this tick, and the magnets' upkeep kept from it
        if (c.output > 0) {
            long full = c.buffer + c.output;
            c.buffer = Math.min(c.bufferLimit(), full);
            c.spilled = full - c.buffer;
            long want = FusionPlasma.MAGNET_UPKEEP * SELF_FEED_TICKS - c.apiGetStoredEnergy();
            long feed = Math.min(c.buffer, Math.max(0, Math.min(want, c.apiGetMaxEnergy() - c.apiGetStoredEnergy())));
            if (feed > 0) {
                long added = c.apiGenerateEnergy(feed, false);
                c.buffer -= added;
            }
            if (c.output >= FusionPlasma.FULL_POWER && level.getGameTime() % 20 == 0) MioAchievements.at(level, pos, "fusion_full_power", "full");
        }
        if (c.plasma.state() == FusionPlasma.State.BURNING && --c.radiationIn <= 0) {
            c.radiationIn = 20;
            c.radiate((ServerLevel) level);
        }
        boolean active = c.plasma.hasPlasma();
        if (state.hasProperty(mio_icif_block_fusion_controller.ACTIVE) && state.getValue(mio_icif_block_fusion_controller.ACTIVE) != active)
            level.setBlock(pos, state.setValue(mio_icif_block_fusion_controller.ACTIVE, active), Block.UPDATE_CLIENTS);
        c.syncFx(level, pos, state);
        TickMarks.saved(c);
    }

    /** 0.1.11.475: once a second, the feed step for the load. Only a plasma that burns by itself is throttled: lighting one needs the feed of the player. */
    private void follow(Level level) {
        if (plasma.state() != FusionPlasma.State.BURNING) { fedNow = feed; following = false; return; }
        if (fedNow == 0) fedNow = feed;
        if (level.getGameTime() % 20 != 0) { fedNow = Math.min(fedNow, feed); return; }
        var outlets = new ArrayList<BlockPos>();
        double stored = buffer, capacity = bufferLimit();
        for (BlockPos p : ports) if (level.isLoaded(p) && level.getBlockEntity(p) instanceof FusionPowerPortBlockEntity port) {
            outlets.add(p);
            stored += port.stored();
            capacity += FusionPowerPortBlockEntity.CAPACITY;
        }
        following = LoadFollowing.asked(level, outlets);
        fedNow = following ? LoadFollowing.feed(fedNow, feed, stored / capacity) : feed;
    }

    private void blanketCycle(long neutronPower) {
        ItemStack[] grid = new ItemStack[FusionBlanket.SLOTS];
        for (int i = 0; i < FusionBlanket.SLOTS; i++) grid[i] = items.getStackInSlot(i);
        FusionBlanket.Cycle cycle = FusionBlanket.cycle(grid, hull, plasma.hasPlasma() ? neutronPower : 0);
        blanketInvalid = cycle.invalid();
        if (cycle.invalid()) {
            output = 0;
            thermal = 0;
            return;
        }
        for (int i = 0; i < FusionBlanket.SLOTS; i++)
            if (!ItemStack.isSameItemSameComponents(grid[i], cycle.stacks()[i]) || grid[i].getCount() != cycle.stacks()[i].getCount())
                items.setStackInSlot(i, cycle.stacks()[i]);
        hull = cycle.hull();
        maxHull = cycle.maxHull();
        blanketOverheated = cycle.overheated();
        fissionEu = cycle.fissionEu();
        lithiumShare = cycle.lithiumShare();
        output = plasma.hasPlasma() ? cycle.output() : 0;
        // 0.1.11.135: the plant's readouts
        long neutrons = plasma.hasPlasma() ? neutronPower : 0;
        thermal = plasma.hasPlasma() ? cycle.thermal() : 0;
        multiplication = FusionBlanket.multiplication(neutrons, lithiumShare, fissionEu);
        fissionsPerNeutron = FusionBlanket.fissionsPerNeutron(neutrons, fissionEu);
        tbr = cycleFuel > 0 ? (double) cycle.bred() / cycleFuel : 0;
    }

    /** What a disruption does to the blanket (the structure is never damaged). */
    private void disrupt(boolean hadPlasma, double joules) {
        output = 0;
        if (!hadPlasma || level == null) return;
        // 0.1.11.137: the heat thrown onto the wall scales with the plasma's thermal energy (the reference burn's = 1)
        double share = energyShare(joules);
        ItemStack coolant = items.getStackInSlot(SLOT_MITIGATION);
        boolean neon = isNeonPellet(coolant);
        long cold = coldOf(coolant);
        boolean mitigated = neon || cold > 0;
        Component coolantName = coolant.getHoverName();
        long heat;
        if (mitigated) {
            items.extractItem(SLOT_MITIGATION, 1, false);
            heat = Math.round(maxHull * share * (neon ? NEON_HEAT_SHARE : mitigatedHeatShare(cold)));
        } else {
            if (share >= DESTROY_FROM)
                for (int row = 0; row < FusionBlanket.ROWS; row++) items.setStackInSlot(row * FusionBlanket.COLUMNS, ItemStack.EMPTY);
            heat = Math.round(maxHull * share * UNMITIGATED_HEAT_SHARE);
        }
        // 0.1.11.94: the heat may take the blanket to its maximum: a meltdown on the next tick (with the blast off, it stops
        // just below, as before)
        hull = explosionPower() > 0 ? Math.min(maxHull, hull + heat) : Math.min(maxHull - 1, hull + heat);
        blanketOverheated = false;
        BlockPos centre = FusionStructure.tokamak().centre(worldPosition, facing());
        level.playSound(null, centre, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, mitigated ? 1.4F : 0.7F);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(centre).inflate(24)))
            p.displayClientMessage(mitigated ? Component.translatable("message.mio_icif.fusion.disruption_mitigated", coolantName)
                : Component.translatable("message.mio_icif.fusion.disruption"), true);
        setChanged();
    }

    /**
     * 0.1.11.94: the blanket reached its maximum heat. With the blast on (config), the controller and its contents go (the fuel
     * is not scattered) and a nuclear blast of {@link #explosionPower()} goes off at the torus's centre; with the nuclear
     * terrain damage off (enableNuclearExplosion), a local explosion that breaks nothing around. Returns false when the blast is
     * off (the plasma disrupts instead); true when it went off or the explosion queue is full (the next tick tries again).
     */
    private boolean meltdown(ServerLevel server) {
        float power = explosionPower();
        if (power <= 0) return false;
        BlockPos centre = FusionStructure.tokamak().centre(worldPosition, facing());
        boolean terrain = Singularity_Iteration_Config.ENABLE_NUCLEAR_EXPLOSION.get();
        // 0.1.11.137: by default no nuclear blast (a tokamak holds a few grams of fuel): the superconducting magnets' stored
        // energy goes off as an ordinary blast at the torus's centre, and the melted hybrid blanket leaves a contaminated zone
        if (!Singularity_Iteration_Config.FUSION_NUCLEAR_MELTDOWN.get()) {
            for (Player p : server.getEntitiesOfClass(Player.class, new AABB(centre).inflate(64)))
                p.displayClientMessage(Component.translatable("message.mio_icif.fusion.meltdown_magnet"), false);
            for (int i = 0; i < SLOTS; i++) items.setStackInSlot(i, ItemStack.EMPTY);
            deuterium = tritium = 0;
            BlockPos at = worldPosition;
            server.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            server.explode(null, centre.getX() + 0.5, centre.getY() + 0.5, centre.getZ() + 0.5, MAGNET_BLAST_POWER,
                terrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
            // the toroidal field coils hold most of the stored energy: it goes where the coils meet the plasma, all round the ring
            for (BlockPos p : coilBlastPoints(FusionStructure.tokamak().positions(at, facing(), FusionStructure.Part.PLASMA), centre))
                server.explode(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, COIL_BLAST_POWER,
                    terrain ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
            NukeRadiationZoneManager.createRadiationZone(server, centre,
                CONTAMINATION_RADIUS, CONTAMINATION_POWER);
            MioAchievements.at(server, at, "meltdown", "reactor_meltdown");
            return true;
        }
        boolean nuclear = terrain;
        ReactorBlastEffects.Prepared blast = null;
        if (nuclear) {
            try {
                blast = ReactorBlastEffects.tryPrepare(server, centre, power);
            } catch (RuntimeException e) {
                Singularity_Iteration.LOGGER.error("Fusion blast admission failed at {}", worldPosition, e);
                return false;
            }
            if (blast == null) return true;   // the queue is full: the next tick tries again
        }
        for (Player p : server.getEntitiesOfClass(Player.class, new AABB(centre).inflate(64)))
            p.displayClientMessage(Component.translatable("message.mio_icif.fusion.meltdown"), false);
        for (int i = 0; i < SLOTS; i++) items.setStackInSlot(i, ItemStack.EMPTY);
        deuterium = tritium = 0;
        BlockPos at = worldPosition;
        server.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (blast != null) blast.present();
        else server.explode(null, centre.getX() + 0.5, centre.getY() + 0.5, centre.getZ() + 0.5, 4.0F, Level.ExplosionInteraction.NONE);
        MioAchievements.at(server, at, "meltdown", "reactor_meltdown");
        return true;
    }

    private void radiate(ServerLevel server) {
        BlockPos centre = FusionStructure.tokamak().centre(worldPosition, facing());
        var source = RadiationShielding.centre(centre);
        for (LivingEntity entity : server.getEntitiesOfClass(LivingEntity.class, new AABB(centre).inflate(RADIATION_RANGE))) {
            int dose = server.random.nextInt(4);
            if (dose <= 0 || RadiationProtectionUtil.isRadiationProtected(entity)) continue;
            double through = RadiationShielding.transmission(server, source, entity, centre);
            float damage = (float) (dose * through);
            if (damage < 0.25F) continue;
            entity.hurt(new DamageSource(server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(mio_icif_DamageTypes.RADIATION)), damage);
        }
    }

    /**
     * Moves fuel rods from the fuel slots into the tanks while there is room, and puts the empty fuel rods out (0.1.11.94: the
     * deuterium rod too; both output slots take empty rods, each fuel's own first).
     */
    private void takeFuel() {
        ItemStack d = items.getStackInSlot(SLOT_DEUTERIUM);
        if (!d.isEmpty()) {
            long units = fuelUnits(d);
            if (deuterium + units <= TANK && putOutRod(SLOT_EMPTY_CELL, SLOT_EMPTY_ROD)) {
                items.extractItem(SLOT_DEUTERIUM, 1, false);
                deuterium += units;
            }
        }
        ItemStack t = items.getStackInSlot(SLOT_TRITIUM);
        if (!t.isEmpty()) {
            long units = fuelUnits(t);
            if (tritium + units <= TANK && putOutRod(SLOT_EMPTY_ROD, SLOT_EMPTY_CELL)) {
                items.extractItem(SLOT_TRITIUM, 1, false);
                tritium += units;
            }
        }
    }

    /** The fuel units of a deuterium or tritium rod: 10,000 when fresh, the share it has left when used in a fission reactor. */
    public static long fuelUnits(ItemStack stack) {
        try {
            var part = ReactorInventory.read(stack.copyWithCount(1));
            if (part == null || part.profile().capacity() <= 0) return 0;
            long left = Math.max(0, part.profile().capacity() - part.stored());
            return FUEL_PER_CELL * left / part.profile().capacity();
        } catch (IllegalArgumentException | IllegalStateException e) {
            return FUEL_PER_CELL;
        }
    }

    private boolean putOutRod(int first, int second) {
        ItemStack rod = new ItemStack(mio_icif_normal.FUEL_ROD.get());
        return putOut(first, rod) || putOut(second, rod.copy());
    }

    private boolean putOut(int slot, ItemStack empty) {
        ItemStack there = items.getStackInSlot(slot);
        if (there.isEmpty()) {
            items.setStackInSlot(slot, empty);
            return true;
        }
        if (ItemStack.isSameItemSameComponents(there, empty) && there.getCount() < there.getMaxStackSize()) {
            items.setStackInSlot(slot, there.copyWithCount(there.getCount() + 1));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ for the ports and the screen

    /**
     * The most the output store keeps: one tick of the output, at least {@link FusionPlasma#FULL_POWER} (0.1.11.98: it was the
     * cap).
     */
    private long bufferLimit() {
        return Math.max(FusionPlasma.FULL_POWER, Math.min(FusionPlasma.OUTPUT_LIMIT, output));
    }

    /** EU a power output port may take this tick: its share of the output (or of what is buffered). */
    public long portShare() {
        long per = Math.max(output, Math.min(buffer, bufferLimit()));
        return powerPorts <= 0 ? 0 : Math.max(1, per / powerPorts);
    }

    /** 0.1.11.475: what a port could give at the player's feed: more than {@link #portShare} while the plasma follows the load (the power goes with the square of the density). */
    public long ableShare() {
        double more = following && fedNow > 0 && fedNow < feed ? (double) feed * feed / (fedNow * fedNow) : 1;
        return Math.round(portShare() * more);
    }

    public long takeEnergy(long amount) {
        long taken = Math.max(0, Math.min(amount, buffer));
        buffer -= taken;
        return taken;
    }

    public void returnEnergy(long amount) {
        if (amount > 0) buffer = Math.min(bufferLimit(), buffer + amount);
    }

    public Status status() {
        if (!formed) return Status.UNFORMED;
        if (blanketInvalid) return Status.BLANKET_INVALID;
        if (cryos <= 0) return Status.NO_CRYO;
        if (level != null && !level.hasNeighborSignal(worldPosition)) return Status.NO_SIGNAL;
        if (heaters <= 0) return Status.NO_HEATER;
        if (exhausts <= 0) return Status.NO_EXHAUST;
        if (powerPorts <= 0) return Status.NO_POWER_PORT;
        if (deuterium <= 0 || tritium <= 0) return Status.NO_FUEL;
        return Status.OK;
    }

    /** The blanket sets the EU output, thus the fusion power stands here. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.redstone("starts");
        out.words("spec.mio_icif.fusion_power", Component.translatable("spec.mio_icif.fusion_power.value", Quantity.exact(FusionPlasma.FULL_FUSION), FusionPlasma.REFERENCE_FEED), true);
        out.main("spec.mio_icif.magnet_use", FusionPlasma.MAGNET_UPKEEP, SpecSheet.Unit.EU_PER_TICK);
        out.main("spec.mio_icif.startup", FusionPlasma.STARTUP_ENERGY, SpecSheet.Unit.EU);
        out.detail("spec.mio_icif.heating", FusionPlasma.HEATING_PER_PORT, SpecSheet.Unit.EU_PER_TICK);
        out.detail("spec.mio_icif.radiation_radius", RADIATION_RANGE, SpecSheet.Unit.BLOCKS);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (level == null) return;
        if (!formed) {
            out.add(structureProblem());
            return;
        }
        // the ports that the reactor cannot do without
        if (cryos <= 0) out.add(missing(Explain.name(mio_icif_blocks.FUSION_CRYO_PORT.get())));
        if (heaters <= 0) out.add(missing(Component.empty().append(Explain.name(mio_icif_blocks.FUSION_NBI_PORT.get())).append(" / ")
            .append(Explain.name(mio_icif_blocks.FUSION_ECRH_PORT.get()))));
        if (exhausts <= 0) out.add(missing(Explain.name(mio_icif_blocks.FUSION_EXHAUST_PORT.get())));
        if (powerPorts <= 0) out.add(missing(Explain.name(mio_icif_blocks.FUSION_POWER_PORT.get())));
        if (!level.hasNeighborSignal(worldPosition)) out.add(MachineProblem.of(MachineProblem.Cause.REDSTONE_WAIT));
        if (blanketInvalid) out.add(foreignPart());
        if (blanketOverheated) out.add(MachineProblem.of(MachineProblem.Cause.OVERHEATED).amount(hull, maxHull, MachineProblem.Unit.HU));
        explainFuel(out);
        explainPlasma(out);
        // 0.1.11.475: the plasma burns whether somebody takes the power or not: say what happens to the rest
        if (output > 0 && spilled > output / 50) out.add(MachineProblem.of(MachineProblem.Cause.SURPLUS)
            .amount(output - spilled, output, MachineProblem.Unit.EU_PER_TICK));
        else if (output > 0 && portsFull() && !following) out.add(MachineProblem.of(MachineProblem.Cause.STORE_FULL));
        if (fedNow < feed && plasma.hasPlasma()) out.add(MachineProblem.of(MachineProblem.Cause.FOLLOWING)
            .about(Component.translatable("gui.mio_icif.fusion.feed", fedNow, feed)));
    }

    private static MachineProblem missing(Component port) { return MachineProblem.of(MachineProblem.Cause.STRUCTURE).about(port); }

    /** The first wrong block of the last structure check. */
    MachineProblem structureProblem() {
        if (wrongAt == null || expected == null) return MachineProblem.of(MachineProblem.Cause.STRUCTURE);
        return StructureCheck.wrongAt(wrongAt, !level.isLoaded(wrongAt) ? null
            : Component.translatable("gui.mio_icif.fusion.part." + expected.name().toLowerCase(Locale.ROOT)));
    }

    /** The item in the blanket that is no reactor component: the whole blanket stops for it. */
    private MachineProblem foreignPart() {
        MachineProblem stop = MachineProblem.of(MachineProblem.Cause.TRIPPED).about(Component.translatable("gui.mio_icif.fusion.status.blanket_invalid"));
        for (int slot = 0; slot < FusionBlanket.SLOTS; slot++)
            if (!ReactorInventory.supported(items.getStackInSlot(slot))) return stop.at(slot);
        return stop;
    }

    private void explainFuel(List<MachineProblem> out) {
        if (deuterium <= 0) out.add(MachineProblem.of(MachineProblem.Cause.NO_FUEL).about(Explain.name(mio_icif_normal.DEUTERIUM_CELL.get())).at(SLOT_DEUTERIUM));
        if (tritium <= 0) out.add(MachineProblem.of(MachineProblem.Cause.NO_FUEL).about(Explain.name(mio_icif_normal.TRITIUM_CELL.get())).at(SLOT_TRITIUM));
        // a rod stays in its slot while its empty rod has no place to go
        if ((rodWaits(SLOT_DEUTERIUM, deuterium) || rodWaits(SLOT_TRITIUM, tritium)) && !takesRod(SLOT_EMPTY_CELL) && !takesRod(SLOT_EMPTY_ROD))
            out.add(Explain.item(MachineProblem.Cause.OUTPUT_FULL, items, SLOT_EMPTY_CELL));
    }

    /** A rod whose fuel has room in the tank. */
    private boolean rodWaits(int slot, long tank) {
        ItemStack rod = items.getStackInSlot(slot);
        return !rod.isEmpty() && tank + fuelUnits(rod) <= TANK;
    }

    private boolean takesRod(int slot) {
        ItemStack there = items.getStackInSlot(slot);
        return there.isEmpty() || there.is(mio_icif_normal.FUEL_ROD.get()) && there.getCount() < there.getMaxStackSize();
    }

    /** What the plasma waits for between "off" and "burning". */
    private void explainPlasma(List<MachineProblem> out) {
        FusionPlasma.State state = plasma.state();
        Component now = Component.translatable("gui.mio_icif.fusion.state." + state.name().toLowerCase(Locale.ROOT));
        long stored = apiGetStoredEnergy();
        switch (state) {
            case DISRUPTED, QUENCHED -> {
                Component why = plasma.cause() == FusionPlasma.Cause.NONE ? now : now.copy()
                    .append(Component.translatable("gui.mio_icif.fusion.cause." + plasma.cause().name().toLowerCase(Locale.ROOT)));
                out.add(MachineProblem.of(MachineProblem.Cause.TRIPPED).about(why).amount(0, plasma.timer() / 20.0, MachineProblem.Unit.SECONDS));
                // the magnets quenched because their upkeep was not paid
                if (state == FusionPlasma.State.QUENCHED && stored < FusionPlasma.MAGNET_UPKEEP) out.add(noPower(stored, FusionPlasma.MAGNET_UPKEEP));
            }
            case COOLING -> {
                if (lastUsed <= 0 && stored < FusionPlasma.MAGNET_UPKEEP) out.add(noPower(stored, FusionPlasma.MAGNET_UPKEEP));
                else out.add(MachineProblem.of(MachineProblem.Cause.CHARGING).about(now)
                    .amount(plasma.cooled() / 20.0, FusionPlasma.COOLDOWN_TICKS / 20.0, MachineProblem.Unit.SECONDS));
            }
            case CHARGING -> {
                if (plasma.charged() >= FusionPlasma.STARTUP_ENERGY) return;   // it waits for fuel only
                out.add(MachineProblem.of(MachineProblem.Cause.CHARGING).about(now)
                    .amount(plasma.charged(), FusionPlasma.STARTUP_ENERGY, MachineProblem.Unit.EU));
            }
            case HEATING -> {
                long full = heaters * FusionPlasma.HEATING_PER_PORT;
                if (lastHeating < full && stored < FusionPlasma.MAGNET_UPKEEP + full) out.add(noPower(stored, FusionPlasma.MAGNET_UPKEEP + full));
                if (plasma.kev() < FusionPlasma.IGNITION_MIN_KEV) out.add(MachineProblem.of(MachineProblem.Cause.WARMING).about(now)
                    .amount(plasma.kev(), FusionPlasma.IGNITION_MIN_KEV, MachineProblem.Unit.PERCENT));
            }
            case OFF, BURNING -> { }
        }
    }

    private static MachineProblem noPower(long stored, long need) {
        return MachineProblem.of(MachineProblem.Cause.NO_POWER).amount(stored, need, MachineProblem.Unit.EU);
    }

    /** Every power output port is full: the plasma burns and nobody takes the power. */
    private boolean portsFull() {
        for (BlockPos p : ports)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof FusionPowerPortBlockEntity port && !port.full()) return false;
        return powerPorts > 0;
    }

    /**
     * What a port says: the problems of the controller it serves ({@code slotOf}: the slot of the port for a slot of the
     * controller), or for a loose port the structure problem of the nearest controller.
     */
    static void explainPort(Level level, BlockPos port, @Nullable FusionControllerBlockEntity served, IntUnaryOperator slotOf, List<MachineProblem> out) {
        if (served != null) {
            for (MachineProblem problem : served.problems()) out.add(problem.at(slotOf.applyAsInt(problem.slot())));
            return;
        }
        FusionControllerBlockEntity nearest = near(level, port);
        out.add(nearest == null ? StructureCheck.of("no_controller") : nearest.structureProblem());
    }

    /** The nearest loaded controller without a structure, as far away as a port of its structure can be. */
    private static @Nullable FusionControllerBlockEntity near(Level level, BlockPos pos) {
        Set<BlockPos> at = LOADED.get(level);
        if (at == null) return null;
        List<BlockPos> copy;
        synchronized (LOADED) { copy = new ArrayList<>(at); }
        FusionControllerBlockEntity best = null;
        for (BlockPos c : copy) {
            if (c.distSqr(pos) > 30 * 30 || best != null && c.distSqr(pos) >= best.getBlockPos().distSqr(pos) || !level.isLoaded(c)) continue;
            if (level.getBlockEntity(c) instanceof FusionControllerBlockEntity controller && !controller.formed) best = controller;
        }
        return best;
    }

    public int getFeed() { return feed; }

    public void setFeed(int value) {
        int v = FusionPlasma.clampFeed(value);
        if (v != feed) {
            feed = v;
            setChanged();
        }
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.number("setting.mio_icif.fusion_feed", feed, FusionPlasma.MIN_FEED, FusionPlasma.MIN_FEED, FusionPlasma.MAX_FEED, v -> setFeed((int) v),
            v -> Component.literal(v + " / " + FusionPlasma.MAX_FEED));
    }

    /** Everything in it, for the block that is removed. */
    public List<ItemStack> takeContents() { return items.takeAll(level.registryAccess()); }

    public IItemHandler getItems() { return items; }
    public FusionPlasma plasma() { return plasma; }

    // ------------------------------------------------------------------ 0.1.11.139: what the client draws (FusionPlasmaRenderer)

    /** The plasma as the client sees it: state ordinal, temperature (keV), H-mode, ELMs so far, the last disruption's cause. */
    public record Fx(int state, float kev, boolean hMode, int elms, int cause) {
        public static final Fx NONE = new Fx(0, 0, false, 0, 0);
        public boolean plasma() { return state == FusionPlasma.State.HEATING.ordinal() || state == FusionPlasma.State.BURNING.ordinal(); }
    }

    private Fx fx = Fx.NONE;
    private long fxSentAt;

    /** The client's view of the plasma (on the server: what was last sent). */
    public Fx fx() { return fx; }

    private Fx currentFx() {
        return new Fx(plasma.state().ordinal(), (float) (Math.round(plasma.kev() * 4) / 4.0), plasma.hMode(), plasma.elms(), plasma.cause().ordinal());
    }

    /** Sends the plasma's state when it changes (the temperature at most twice a second). */
    private void syncFx(Level level, BlockPos pos, BlockState state) {
        Fx now = currentFx();
        if (now.equals(fx)) return;
        boolean event = now.state() != fx.state() || now.elms() != fx.elms() || now.hMode() != fx.hMode();
        if (!event && level.getGameTime() - fxSentAt < 10) return;
        fx = now;
        fxSentAt = level.getGameTime();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    private static CompoundTag fxTag(Fx f) {
        CompoundTag t = new CompoundTag();
        t.putInt("State", f.state());
        t.putFloat("Kev", f.kev());
        t.putBoolean("H", f.hMode());
        t.putInt("Elms", f.elms());
        t.putInt("Cause", f.cause());
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);   // only what the update tag carries (not a full load)
    }
    public boolean isFormed() { return formed; }
    public long output() { return output; }
    public long hull() { return hull; }
    /** 0.1.11.137: the capture tool's meltdown scene: the blanket at its maximum heat (a meltdown on the next tick). */
    public void devOverheat() {
        hull = maxHull;
        cycleIn = CYCLE_TICKS;   // no blanket cycle (whose vents would cool it) before the meltdown check
    }
    public long maxHull() { return maxHull; }
    public long deuterium() { return deuterium; }
    public long tritium() { return tritium; }
    public long buffer() { return buffer; }
    public int powerPorts() { return powerPorts; }
    public int heaters() { return heaters; }
    public List<BlockPos> ports() { return List.copyOf(ports); }

    /** The values the screen shows (sent as longs). */
    public long[] screenValues() {
        double q = plasma.q();
        return new long[]{
            plasma.state().ordinal(), Math.round(plasma.kev() * 100), feed, lastFusion, output, apiGetStoredEnergy(), apiGetMaxEnergy(),
            buffer, deuterium, tritium, hull, maxHull, plasma.cooled(), plasma.charged(), plasma.burnTicks(), plasma.ash(),
            Double.isInfinite(q) ? -1 : Math.round(q * 100), formed ? 1 : 0, powerPorts, heaters, cyclotron, fuelPorts, exhausts, cryos,
            mitigations, status().ordinal(), wrongAt == null ? 0 : wrongAt.getX(), wrongAt == null ? 0 : wrongAt.getY(),
            wrongAt == null ? 0 : wrongAt.getZ(), expected == null ? -1 : expected.ordinal(), plasma.timer(), Math.round(fissionEu),
            Math.round(lithiumShare * 1000), lastHeating, lastUsed,
            // 0.1.11.133: the plasma's power balance: density (10^17 m^-3), confinement time (ms), triple product (10^18 keV s/m^3),
            // alpha heating and losses (EU/t)
            Math.round(plasma.density() / 1.0e17), Math.round(plasma.tauE() * 1000), Math.round(plasma.tripleProduct() / 1.0e18),
            plasma.lastAlpha(), plasma.lastLoss(),
            // 0.1.11.134: the operating limits: Greenwald and beta fractions (per mille), H-mode, the last disruption's cause, ELMs
            Math.round(plasma.greenwaldFraction() * 1000), Math.round(plasma.betaFraction() * 1000), plasma.hMode() ? 1 : 0,
            plasma.cause().ordinal(), plasma.elms(),
            // 0.1.11.135: the plant: heat (EU/t), energy multiplication, fissions per neutron, tritium breeding ratio, engineering Q
            // (all x100)
            thermal, Math.round(multiplication * 100), Math.round(fissionsPerNeutron * 100), Math.round(tbr * 100),
            lastUsed > 0 ? Math.round(output * 100.0 / lastUsed) : 0,
            // 0.1.11.136: the fuel cycle: units of each injected and used a tick (x100)
            Math.round(plasma.injected() * 100), Math.round(plasma.injected() * (exhausts > 0 ? FusionPlasma.BURN_FRACTION : 1) * 100)};
    }

    /**
     * The controller's own faces, for pipes and hoppers: deuterium and tritium fuel rods in, the empty fuel rods out; nothing
     * reaches the blanket or the mitigation slot (0.1.11.97: the fuel injection and disruption mitigation ports have slots of
     * their own, {@link FusionItemPortBlockEntity}).
     */
    public IItemHandler fuelHandler() {
        return new SlotView(new int[]{SLOT_DEUTERIUM, SLOT_TRITIUM, SLOT_EMPTY_CELL, SLOT_EMPTY_ROD});
    }

    /** Some of the controller's slots, for pipes and hoppers. */
    private final class SlotView implements IItemHandler {
        private final int[] slots;
        SlotView(int[] slots) { this.slots = slots; }
        @Override public int getSlots() { return slots.length; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slots[slot]); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return items.insertItem(slots[slot], stack, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int s = slots[slot];
            return s == SLOT_EMPTY_CELL || s == SLOT_EMPTY_ROD ? items.extractItem(s, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slots[slot]); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return valid(slots[slot], stack); }
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.mio_icif.fusion.block_fusion_controller");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FusionControllerMenu(id, inventory, this);
    }

    // ------------------------------------------------------------------ lifecycle and saves

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            synchronized (LOADED) { LOADED.computeIfAbsent(level, l -> new HashSet<>()).add(worldPosition.immutable()); }
            recheck = true;
            for (BlockPos p : ports) FusionPortRegistry.link(level, p, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) {
            synchronized (LOADED) {
                Set<BlockPos> at = LOADED.get(level);
                if (at != null) at.remove(worldPosition);
            }
            for (BlockPos p : ports) {
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof FusionPart part) part.unlink(worldPosition);
                FusionPortRegistry.unlink(level, p);
            }
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide) {
            synchronized (LOADED) {
                Set<BlockPos> at = LOADED.get(level);
                if (at != null) at.remove(worldPosition);
            }
        }
        super.onChunkUnloaded();
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        s.items("Items", items);
        s.part("Plasma", plasma::save, plasma::load);
        feed = FusionPlasma.clampFeed(s.io("Feed", feed));
        deuterium = Math.clamp(s.io("Deuterium", deuterium), 0, TANK);
        tritium = Math.clamp(s.io("Tritium", tritium), 0, TANK);
        hull = Math.max(0, s.io("Hull", hull));
        maxHull = Math.max(1, s.io("MaxHull", maxHull));
        output = Math.clamp(s.io("Output", output), 0, FusionPlasma.OUTPUT_LIMIT);
        buffer = Math.clamp(s.io("Buffer", buffer), 0, FusionPlasma.OUTPUT_LIMIT);
        formed = s.io("Formed", formed);
        s.positions("Ports", ports);
        s.part("Fx", () -> fxTag(level != null && !level.isClientSide ? currentFx() : fx),
            t -> fx = new Fx(t.getInt("State"), t.getFloat("Kev"), t.getBoolean("H"), t.getInt("Elms"), t.getInt("Cause")), StateIO.SYNC_ONLY);
    }

    // ---- legacy grid API: it only takes EU

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        boolean hot = plasma.state() == FusionPlasma.State.HEATING || plasma.state() == FusionPlasma.State.BURNING;
        out.running(hot).load((double) plasma.lastFusion() / FusionPlasma.FULL_FUSION).heat(plasma.kev() / FusionPlasma.REFERENCE_KEV);
    }
}
