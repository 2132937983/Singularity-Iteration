// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.runtime.energy;

import com.miophas.singularity_iteration.core.runtime.energy.engine.DispatchRule;
import com.miophas.singularity_iteration.core.api.energy.grid.GridReading;
import com.miophas.singularity_iteration.core.platform.neoforge.CoreSounds;
import static com.miophas.singularity_iteration.core.runtime.energy.Settlement.CUT_WINDOW;

import static com.miophas.singularity_iteration.core.runtime.energy.FairInputs.spent;
import static com.miophas.singularity_iteration.core.runtime.energy.ForeignExchange.hasRoute;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.conductorLoss;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.emissionPositions;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.faceMask;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.loaded;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.ownedStorage;
import static com.miophas.singularity_iteration.core.runtime.energy.PortFacts.point;
import static com.miophas.singularity_iteration.core.runtime.energy.SupplyProbes.DROPPED_KEPT;

import com.miophas.singularity_iteration.core.runtime.energy.ForeignExchange.ForeignContact;
import com.miophas.singularity_iteration.core.runtime.energy.PortFacts.LocatedNode;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RouteEndpoint;
import com.miophas.singularity_iteration.core.runtime.energy.Routing.RoutingCaches;
import com.miophas.singularity_iteration.core.runtime.energy.WorldGrid.Element;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyStorageBlockEntity;
import com.miophas.singularity_iteration.core.prefab.component.EnergyComponentHost;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.api.energy.grid.IEnergyTile;
import com.miophas.singularity_iteration.core.runtime.energy.grid.EnergyNetGlobal;
import com.miophas.singularity_iteration.core.runtime.energy.grid.FECompatTile;
import com.miophas.singularity_iteration.core.api.energy.grid.NodeStats;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ConductorRegistry;
import com.miophas.singularity_iteration.core.runtime.energy.engine.PacketAllowance;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import com.miophas.singularity_iteration.core.runtime.energy.engine.HubRule;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.PlatformTopology;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentSpecialCableBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.NetworkCell;
import com.miophas.singularity_iteration.core.runtime.energy.engine.IndependentEnergyMode;
import com.miophas.singularity_iteration.core.api.energy.tile.IOverloadHandler;
import com.miophas.singularity_iteration.core.api.energy.tile.IExplosionPowerOverride;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import com.miophas.singularity_iteration.core.api.energy.IEnergyEmissionSource;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyTimings;
import com.mojang.logging.LogUtils;
import java.util.Collections;
import java.util.EnumSet;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The default SI energy engine. It moves EU from sources to sinks through
 * conductors, once per server tick, for each loaded dimension.
 *
 * <p>The engine owns no energy itself. Each machine owns its balance in a
 * {@link CustomEUEnergyStorage} (or a {@link NetworkCell} for a transformer).
 * The engine reads quotes of these balances, computes a transfer, and writes
 * the new balances back in one atomic commit. Compatibility entry points such
 * as {@link EnergyNetGlobal} delegate to this engine.
 *
 * <h2>Where the parts are</h2>
 * <p>0.1.11.400: this class decides when the grids settle, and answers questions about them. The work is in classes of this
 * package:
 * <ul>
 *   <li>{@link WorldGrid}: all state of one dimension.</li>
 *   <li>{@link Settlement}: one tick of one grid. {@link SettlementWindow}: one transfer, from the fair round to the commit.
 *       {@link WindowEffects} and {@link OverloadEffects}: what it does to cables, entities and machines.</li>
 *   <li>{@link PortReader}, {@link PortFacts}, {@link PortTable}, {@link Port}: what the blocks offer and take.
 *       {@link FairInputs}: the same as input of the fair round.</li>
 *   <li>{@link Routing}, {@link NativeRoutePlan}, {@link PathProfiles}: the ways through the cables.</li>
 *   <li>{@link ForeignExchange}: blocks of other mods. {@link GridSamples}, {@link SupplyProbes}: the readouts.</li>
 * </ul>
 *
 * <h2>Terms</h2>
 * <ul>
 *   <li><b>Engine:</b> one instance of this class. There is one engine per
 *       {@link MinecraftServer}. {@link #attach(MinecraftServer)} creates it.</li>
 *   <li><b>Grid:</b> one {@code WorldGrid}. It holds all energy state of one
 *       {@link ServerLevel} (dimension). A grid is not one electrical circuit.
 *       One grid can contain many separate circuits.</li>
 *   <li><b>Conductor:</b> a cable block. The {@link ConductorRegistry} stores
 *       each conductor with its loss (in milli-EU per block, 1/1000 EU) and its
 *       face mask. Connected conductors form a <b>component</b>.</li>
 *   <li><b>Endpoint:</b> a block entity with an owned energy storage, or a
 *       transformer. The grid stores endpoints in {@code WorldGrid.machines}.</li>
 *   <li><b>Port:</b> a {@code Port} record. It is a read-only snapshot of one
 *       endpoint for one settlement: balance quote, capacity, face masks and
 *       packet policy.</li>
 *   <li><b>Source:</b> a port with output faces and a packet policy with a
 *       packet size above 0 and a packet count above 0.</li>
 *   <li><b>Sink:</b> a port with input faces. The code also calls a sink a
 *       "receiver". One port can be a source and a sink (for example, a
 *       storage block).</li>
 *   <li><b>Face mask:</b> a 6-bit {@code int}. Bit {@code i} is set when the
 *       face with {@code Direction.ordinal() == i} is open (down, up, north,
 *       south, west, east). The value 63 means all six faces.</li>
 *   <li><b>Frame:</b> a publication frame number. Topology edits observed
 *       during tick {@code ticks} are published in frame {@code ticks + 1}.</li>
 *   <li><b>Foreign endpoint:</b> a block entity of another mod that exposes
 *       Forge Energy (FE). {@link FECompatTile} adapts it. 4 FE equal 1 EU
 *       ({@link FeLedger}).</li>
 * </ul>
 *
 * <h2>How the grid finds sources, sinks, storage and conductors</h2>
 * <p>The engine does not scan the world. {@link PlatformTopology} watches
 * chunk loads, block changes and chunk unloads, and calls the
 * {@link PlatformTopology.Observer} methods of this class:
 * <ol>
 *   <li>{@link #blockChanged} creates the grid of a level on its first controlled block.</li>
 *   <li>{@link #position} reads the block entity at a position in a FULL chunk.
 *       It builds an {@code Element} (block type, conductor loss, tile, routing
 *       signature, face mask). It does not apply the element. It queues the
 *       element in {@code WorldGrid.entries} for the next frame.</li>
 *   <li>{@link #afterLevel} publishes queued elements with
 *       {@code WorldGrid.apply}. An element with {@code conductorLoss >= 0} is a
 *       conductor. An element with {@code conductorLoss == -1} is an endpoint.
 *       A special cable that does not conduct now has {@code conductorLoss == -2}.</li>
 *   <li>{@link #chunkRemoved} forgets every entry of the unloaded chunk.</li>
 * </ol>
 * <p>The engine classifies an endpoint at each settlement in {@code ports}:
 * <ul>
 *   <li>A generator ({@code isPowerSource()} or {@link DemandEnergySource})
 *       has outputs on all faces and no inputs.</li>
 *   <li>A storage block ({@link AbstractEnergyStorageBlockEntity}) uses its own
 *       per-face input and output rules.</li>
 *   <li>An {@link EnergyComponentHost} uses its component port policy.</li>
 *   <li>Every other endpoint is a sink on all faces.</li>
 *   <li>A transformer accepts on one side and emits on the other five sides, or
 *       the reverse. Its mode (step-up or step-down) selects the direction.</li>
 * </ul>
 * <p>The conductor face mask always limits the endpoint face mask.
 *
 * <h2>Per-tick order of work</h2>
 * <ol>
 *   <li>{@code LevelTickEvent.Pre} ({@link #beforeLevel}): refresh special
 *       cable inputs and transformer modes. Then run the START catch-up
 *       settlement, but only for endpoints that the previous END paused.</li>
 *   <li>The level ticks its block entities. Machines fill or drain their own
 *       storage.</li>
 *   <li>{@code LevelTickEvent.Post} ({@link #afterLevel}, low priority):
 *       publish the topology edits of the frame. If no edit exists, settle the
 *       full grid. If edits exist, pause the endpoints near the edits for this
 *       END, settle all other endpoints, and queue the paused endpoints for the
 *       next START catch-up.</li>
 *   <li>{@code ServerTickEvent.Post} ({@link #tick}): increment {@code ticks}.</li>
 * </ol>
 * <p>One settlement ({@link Settlement#settle(ServerLevel, WorldGrid)}) runs in this
 * order (0.1.11.1):
 * <ol>
 *   <li>Foreign discovery, and the foreign ports of the frame
 *       ({@code syncForeign}).</li>
 *   <li>The native pass: SI endpoints and foreign blocks in one fair round.
 *       Until 0.1.11.0 an FE export pass and an FE import pass followed it.</li>
 * </ol>
 * <p>Shock damage that the settlement collected is applied at its end.
 *
 * <h2>Route plans</h2>
 * <p>A dense grid can have thousands of sources and sinks. A full
 * source-by-sink route table does not fit in one tick. The native pass
 * therefore works on <b>windows</b>. A window is a contiguous slice of at most
 * {@value #MAX_PLAN_SOURCES} sources and at most {@value #MAX_PLAN_RECEIVERS}
 * sinks that the sources can reach.
 * <p>A {@code NativeRoutePlan} computes the cheapest route from each origin
 * (a conductor next to a source output face) to each sink of its window. It
 * does this work in small steps. {@code NativeRoutePlan.advance} returns
 * {@code false} when a tick budget is empty. The grid then keeps the plan in
 * {@code WorldGrid.nativePlan}, and the next tick resumes the plan at
 * {@code originIndex}. This is why a plan survives across ticks: a large grid
 * can finish a plan over several ticks and still transfer energy.
 * <p>The engine keeps a plan only while all of these stay the same:
 * <ul>
 *   <li>The island at each origin of the plan (0.1.11.0, {@code IslandStamp}).
 *       Until 0.1.10.44 the conductor snapshot identity: one edit anywhere in
 *       the dimension dropped every plan. A finished plan whose islands no edit
 *       touched is bound to the new snapshot ({@code NativeRoutePlan.rebase}).</li>
 *   <li>The routing generation ({@code WorldGrid.portsGeneration}). The engine
 *       increments it when the routing identity of any source or sink changes
 *       (see {@code RouteEndpoint.matches}).</li>
 * </ul>
 * <p>0.1.11.0: a scoped settlement (the END that pauses the endpoints near an
 * edit, and the START catch-up of those endpoints) runs on its own routing
 * caches ({@code RoutingCaches}); the caches of the full settlement stay as
 * they were.
 * <p>A plan never stores a balance. Balances are quoted again before each
 * commit.
 * <p><b>Cursors.</b> {@code WorldGrid.nativeCursor} selects the first source of
 * the next window. {@code WorldGrid.receiverCursors} selects the first sink of
 * the next window, per first source. The cursors rotate so that each source
 * and each sink gets a turn. The code normalizes each cursor with
 * {@link Math#floorMod} before use.
 * <p><b>Budgets.</b> Each tick has fixed limits: search vertices
 * ({@code nativeSearch}), route
 * records and array cells ({@code RouteBuildBudget}), and path visits for world
 * effects. A pass that cannot afford the next step returns and resumes on the
 * next tick. It never runs past a budget.
 *
 * <h2>Packets, tiers and overvoltage</h2>
 * <ul>
 *   <li>Each source has an {@link EnergyPacketPolicy}: packet size (EU per
 *       packet), packet count (packets per tick) and a flag that allows a
 *       partial last packet. The packet size times the packet count limits the
 *       source output in EU/t.</li>
 *   <li>The engine freezes the offer of each source once per settlement in a
 *       {@link PacketAllowance}. Later windows debit the same allowance. No
 *       window can renew it in the same settlement. The
 *       allowance returns 0 when the packet policy of the source changes during
 *       the settlement.</li>
 *   <li>A tier maps to a packet size with
 *       {@link EnergyNetGlobal#getPowerFromTier}: 8 &times; 4<sup>tier</sup> EU.
 *       Tier 1 is 32 EU, tier 2 is 128 EU, tier 3 is 512 EU.</li>
 *   <li>The <b>delivery voltage</b> of one delivery is the EU that the source
 *       sent for it, before conductor loss. The tier of the source does not set
 *       the voltage. A partial packet has a lower voltage.</li>
 *   <li>Overvoltage effects run only after a successful commit, and only when
 *       {@link IndependentEnergyMode} enables them:
 *     <ul>
 *       <li>Voltage above the conductor breakdown limit: the conductor melts
 *           (the block is removed).</li>
 *       <li>Voltage above the insulation breakdown energy: the insulation is
 *           removed.</li>
 *       <li>Voltage above the insulation absorption: living entities within
 *           1.5 blocks of the conductor get shock damage.</li>
 *       <li>Voltage above the sink input limit, on a path that did not exceed a
 *           conductor limit: the sink explodes. An {@link IOverloadHandler} or an
 *           {@link IExplosionPowerOverride} can stop or change the explosion.</li>
 *     </ul>
 *   </li>
 * </ul>
 *
 * <h2>Foreign energy (FE) blocks</h2>
 * <ul>
 *   <li>{@code discoverForeignBatch} checks up to 128 anchors (conductors and
 *       endpoints) per tick. It adds each valid FE neighbour to
 *       {@code WorldGrid.foreign} (at most 4096 contacts). It runs before the
 *       native pass.</li>
 *   <li>0.1.11.1: each foreign block with a contact is one port of the native
 *       pass ({@link ForeignEndpoint}): the same windows, routes and fair round
 *       as an SI endpoint. Its balance is a staging cell of the engine. A
 *       credit is handed to the block after the commit; a debit is taken from
 *       the block only for a planned, routable delivery (like the fuel of a
 *       {@link DemandEnergySource}). Less than one FE stays in the cell.</li>
 *   <li>A foreign block that only receives is a load (0.1.11.276; it was in the
 *       storage class, after every SI load). A block that only extracts is a
 *       generator. A block that receives and extracts is a battery: one direction
 *       per tick, charging while there is surplus and supplying while loads are
 *       short (0.1.11.276; it had a 90 % / 10 % state-of-charge band), and as a
 *       source it supplies loads only, so two batteries cannot pass energy back
 *       and forth.</li>
 *   <li>FE has no packets. A delivery from a foreign block has a voltage of 0
 *       (no cable effect). A foreign receiver never explodes.</li>
 *   <li>Until 0.1.11.0 two passes after the native pass moved FE pair by pair
 *       (export, then import) with what the native pass left, and SI cables
 *       took FE that other blocks pushed into them (an inbox per contact). Both
 *       are gone: a block that only pushes FE connects through an SI machine
 *       or the grid-tie interface ({@link GridExchangePort}).</li>
 * </ul>
 *
 * <h2>Failure isolation</h2>
 * <ul>
 *   <li>One endpoint throws while the engine reads it ({@code ports},
 *       {@code refreshQuotes}, {@code valid}): the engine calls
 *       {@code topology.isolateChunk} for the chunk of that endpoint. All other
 *       chunks continue.</li>
 *   <li>A settlement throws in {@link #beforeLevel} or {@link #afterLevel}:
 *       {@code fail(ServerLevel, WorldGrid, RuntimeException)} logs the error
 *       and rebuilds the topology of that dimension only.</li>
 *   <li>A foreign FE callback throws during a transfer: it counts as a
 *       transfer of 0 FE, and the contact is blocked for the rest of the tick
 *       ({@code foreignQuery}).</li>
 *   <li>A foreign query throws: {@code foreignQuery} returns {@code false} and
 *       blocks that contact for the rest of the tick.</li>
 *   <li>The endpoint limit ({@value #ENDPOINT_LIMIT} per dimension) is
 *       reached: the extra endpoints stay disconnected. The engine logs a
 *       warning and does not fail.</li>
 * </ul>
 *
 * <h2>Threading</h2>
 * <p>All instance state is confined to the server thread. Public entry points
 * check {@code server.isSameThread()} or {@code ownerThread} and return or
 * throw on another thread. The static {@code SERVERS} map is guarded by the
 * class monitor. Do not call any method of this class from a worker thread.
 *
 * <h2>Invariants</h2>
 * <ul>
 *   <li>A transfer never creates or destroys energy. For each commit, the sum
 *       of debits equals the sum of credits plus the conductor loss. The
 *       delivery trace check in {@link SettlementWindow} throws when this is false,
 *       and {@link NetworkCell#commit} rejects an unbalanced write set.</li>
 *   <li>A commit is all or nothing. It runs only when {@code valid} confirms
 *       that every involved port still matches the world.</li>
 *   <li>Each cursor stays in {@code [0, size)} of its list when it is used.</li>
 *   <li>A source cannot send more in one settlement than its frozen allowance.</li>
 *   <li>A plan is used only with the routing generation that built it, and with
 *       the snapshot that built it or a later one in which the island at each of
 *       its origins is the same (0.1.11.0).</li>
 *   <li>The work of one tick is bounded by the budget constants of this
 *       class.</li>
 * </ul>
 */
public final class IndependentSiEnergy implements PlatformTopology.Observer {
    static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(IndependentSiEnergy.class);
    /**
     * Endpoint cap per level. Exceeding it keeps extra endpoints disconnected and
     * warns, instead of throwing into fail() which would disable energy transfer
     * for every level until restart (large-storage worlds hit the old 4096 cap).
     * The same cap applies to registrations through {@link #registerTile}.
     */
    static final int ENDPOINT_LIMIT = 65_536;
    /** 0.1.11.32 (cable audit E-1): conductor cap per level; over it a new cable stays disconnected and the engine warns. */
    static final int CONDUCTOR_LIMIT = 100_000;
    /** 0.1.11.32 (cable audit E-3): ticks a cut conductor chunk must stay available before its routes are used again. */
    private static final int REACTIVATE_TICKS = 40;
    /** One engine per running server. Guarded by the class monitor. */
    private static final Map<MinecraftServer, IndependentSiEnergy> SERVERS = new IdentityHashMap<>();
    /** True after {@link #install()} registered its listener. Guarded by the class monitor. */
    private static boolean installed;

    /**
     * Tells whether this engine controls a block state.
     *
     * @param state the block state to test
     * @return {@code true} when the independent energy mode is on and the
     *         {@link EnergyNodeRegistry} admits the block
     */
    public static boolean controls(BlockState state) {
        return EnergyNodeRegistry.admits(state);
    }

    /**
     * Registers a listener that attaches an engine to each server that starts.
     * The listener attaches only when the independent energy mode is on.
     * A second call has no effect. Call this method once, during mod setup.
     */
    public static synchronized void install() {
        if (installed) return; installed = true;
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) -> {
            attach(event.getServer());
        });
    }

    /**
     * Returns the engine of a server and creates it on the first call.
     * The first call also freezes the {@link EnergyNodeRegistry}. Register all
     * node types before the first server starts.
     *
     * @param server the server, on its own thread
     * @return the engine of {@code server}, never {@code null}
     * @throws IllegalStateException when the caller is not on the server thread
     */
    public static synchronized IndependentSiEnergy attach(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Attach on server thread");
        EnergyNodeRegistry.freeze();
        return SERVERS.computeIfAbsent(server, IndependentSiEnergy::new);
    }

    /**
     * Returns the engine of a server.
     *
     * @return the engine, or {@code null} when no engine is attached or the
     *         server stopped
     */
    public static synchronized IndependentSiEnergy current(MinecraftServer server) { return SERVERS.get(server); }

    /** Same as {@link #changed(BlockEntity)}. */
    public static void changed(AbstractEnergyBlockEntity tile) {
        changed((BlockEntity) tile);
    }

    /**
     * Tells the topology that a block entity changed its electrical shape.
     * The topology then observes the position again, and the change is
     * published in the next frame. Call this method when the faces, the role
     * (source or sink) or the identity of an endpoint change. A balance change
     * does not need this call. The method does nothing on a client level or
     * when no engine is attached.
     */
    public static void changed(BlockEntity tile) {
        if (tile.getLevel() instanceof ServerLevel level) {
            var engine = current(level.getServer()); if (engine != null) engine.topology.changed(level, tile.getBlockPos());
        }
    }

    /** 0.1.11.473: the fill level of an account with several ports changed: a network at rest looks again. */
    public static void stir(ServerLevel level) {
        var engine = current(level.getServer());
        var grid = engine == null ? null : engine.worlds.get(level);
        if (grid != null) grid.portTable.settled = null;
    }

    /**
     * Applies a face edit of a conductor at once, without a wait for the next
     * frame. Stale routes through the closed faces stop in the same tick.
     * The method does not load or create a chunk.
     *
     * <p>It always bumps the {@link TopologyClock}. Then it returns early unless
     * all of these are true: the call is on the server thread, the tile is live
     * and network-controlled, the engine runs, and the tile is the entity at its
     * position in a loaded chunk. After these checks, it updates the conductor
     * index only when the grid already registered this tile as the conductor at
     * that position. It then always queues a normal topology observation.
     */
    public static void conductorPortsChanged(BlockEntity tile) {
        TopologyClock.bump(tile.getLevel());
        if (!(tile.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || tile.isRemoved() || ownedStorage(tile) == null || !ownedStorage(tile).scexNetworkControlled()) return;
        var engine = current(level.getServer());
        if (engine == null || engine.closed) return;
        var at = tile.getBlockPos();
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK) != tile) return;
        var grid = engine.worlds.get(level);
        Long loss = conductorLoss(tile);
        if (grid != null && loss != null && grid.conductorOwners.get(at) == tile
                && grid.conductors.containsRegistered(point(at))) {
            int faces = faceMask(tile);
            grid.conductors.put(point(at), loss, faces);
        }
        engine.topology.changed(level, at);
    }

    /**
     * Applies a color edit of a conductor. A color change affects both ends of
     * each adjacent connection, so the method also calls
     * {@link #conductorPortsChanged} for each loaded neighbour block entity.
     */
    public static void conductorColorChanged(BlockEntity tile) {
        conductorPortsChanged(tile);
        if (!(tile.getLevel() instanceof ServerLevel level)) return;
        for (Direction side : Direction.values()) {
            var at = tile.getBlockPos().relative(side);
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk != null) {
                var other = chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK);
                if (other != null) conductorPortsChanged(other);
            }
        }
    }

    /** {@inheritDoc} Topology callback. Returns the face mask of the block entity at {@code at}. */
    @Override public int conductorFaces(ServerLevel level, LevelChunk chunk, BlockPos at) {
        // The FULL chunk is supplied by the topology. Materializing its own saved
        // block entity does not request or keep another chunk loaded.
        return faceMask(chunk.getBlockEntity(at, LevelChunk.EntityCreationType.IMMEDIATE));
    }

    /**
     * Cycles the mode of a transformer when a player sneaks and right-clicks it
     * with an empty main hand. The server decides the mode.
     * Modes: 0 = fixed step-up, 1 = fixed step-down, 2 = redstone-controlled.
     * The method cancels the event only when it changed the mode. A normal
     * right-click passes through, so the block can open its menu.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getServer() != server
                || event.getHand() != InteractionHand.MAIN_HAND
                || !event.getItemStack().isEmpty()
                || event.getEntity().isSpectator() || !event.getEntity().mayBuild()
                || !level.mayInteract(event.getEntity(), event.getPos())) return;
        var at = event.getPos();
        var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        if (chunk == null || !(chunk.getBlockEntity(at, LevelChunk.EntityCreationType.CHECK)
                instanceof IndependentTransformerBlockEntity transformer)) return;
        // Sneak + empty-hand right-click cycles the mode (server-authoritative).
        // A normal right-click is not intercepted. The block's useWithoutItem then
        // opens the menu, and the menu buttons change the mode through the menu channel.
        if (!event.getEntity().isShiftKeyDown()) return;
        // floorMod keeps the mode in [0, 3) even when a saved mode is out of range.
        int next = Math.floorMod(transformer.savedMode() + 1, 3);
        transformer.setSavedMode(next);
        topology.changed(level, at);
        CoreSounds.playAt(level, at, "service.calibrate");   // 0.1.11.451
        // 0.1.7.36: translatable text (before: a hard-coded Chinese literal). The fallback text
        // shows when a resource pack has no key, for example on a core-only install.
        String key = next == 0 ? "step_up" : next == 1 ? "step_down" : "redstone_control";
        String fallback = next == 0 ? "Step-Up Mode" : next == 1 ? "Step-Down Mode" : "Redstone Control";
        var label = Component.translatableWithFallback("gui.mio_icif.transformer.mode." + key, fallback);
        event.getEntity().displayClientMessage(Component.translatableWithFallback(
            "message.mio_icif.transformer.mode_switched", "Transformer: %s. Sneak + empty-hand right click to switch.", label), true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    /** The server of this engine. It is {@code null} after {@link #stopped}. */
    MinecraftServer server;
    final Settlement settlement = new Settlement(this);
    final GridClearing clearing = new GridClearing(this);
    final PortReader portReader = new PortReader(this);
    final PathProfiles profiles = new PathProfiles(this);
    final ForeignExchange foreignSide = new ForeignExchange(this);
    final OverloadEffects effects = new OverloadEffects(this);
    /** The id of the thread that created the engine (the server thread). */
    private final long ownerThread = Thread.currentThread().threadId();
    /** Watches chunks and blocks, and calls the observer methods of this engine. */
    final PlatformTopology topology;
    /** One grid per dimension. A grid is created on the first controlled block it sees. */
    final Map<ServerLevel, WorldGrid> worlds = new HashMap<>();
    // Record the independent seed in probe metrics so this selection stream can
    // be replayed. It is not a seed or algorithm taken from the reference mod.
    private final long selectionSeed = Long.getLong("scex.independent.selectionSeed", ThreadLocalRandom.current().nextLong());
    // A separate independent stream keeps visible block effects from changing
    // receiver selection. This is not the reference game's PRNG or seed.
    final SplittableRandom blockDropRandom = new SplittableRandom(selectionSeed ^ 0x5343455844524f50L);
    /** Server ticks since the engine started. */
    long ticks;
    /** True after the server stopped. A closed engine does no work. */
    private boolean closed;
    /**
     * Returns read-only diagnostics of one dimension for startup investigations.
     * The call does not change engine state.
     *
     * @throws IllegalArgumentException when the level belongs to another server
     *         or the caller is not on the server thread
     */
    public Map<String, Object> startupDiagnostics(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalArgumentException("Wrong server context");
        var grid = worlds.get(level);
        return Map.of("topology", topology.metrics(), "ready", topology.ready(level),
            "world_grid", grid != null, "catch_up", grid != null && grid.catchUp,
            "entries", grid == null ? 0 : grid.machines.size(),
            "foreign_query_failures", foreignSide.foreignQueryFailures, "last_foreign_query_failure", foreignSide.lastForeignQueryFailure);
    }
    /**
     * A snapshot of the engine counters. All energy values are EU.
     * {@code debited}, {@code credited} and {@code dissipated} are whole EU.
     * The three {@code ...Fraction} values are the fraction parts in
     * {@link EnergyAmount} units. {@code endpoints} counts endpoints in all
     * dimensions.
     */
    public record Metrics(long ticks, long commits, long rejected, long debited, long credited, long dissipated,
                          int dimensions, int endpoints, boolean closed, String failure, long selectionSeed,
                          long deliveryCount, long deliveryWireVisits, long fusedWires, long destroyedReceivers, long blastBlocks,
                          long debitedFraction, long creditedFraction, long dissipatedFraction) { }
    /**
     * Routing work counters of one dimension. They are separate from balances,
     * so a diagnostics read cannot renew a quote.
     * {@code topologyGenerations}: value of {@code portsGeneration}.
     * {@code plansBuilt}: native plans created. {@code plansResumed}: native
     * plans resumed with origins left. {@code budgetYields}: times a native plan
     * stopped because a search budget was empty.
     */
    public record RoutingMetrics(long topologyGenerations, long plansBuilt, long plansResumed, long budgetYields) { }
    /**
     * 0.1.11.280: the settlement counters of one dimension since the server started, for benchmarks and diagnostics:
     * passes stopped by the time cap, passes that ran all 128 windows, windows run, plans built, plans that ran out of
     * route budget, and the routing view generation (it rises when the port lists change identity). 0.1.11.282: path
     * profiles built and window shrinks. 0.1.11.283: deliveries over a quiet island (no profile). Zeros without a grid.
     */
    public record SettleCounters(long timeCapped, long batchLimited, long batchesRun, long plansBuilt, long budgetYields,
                                 long portsGeneration, long profilesBuilt, long windowShrinks, long quietIslandDeliveries) { }

    /**
     * 0.1.11.284: how often the settlement of a dimension stopped early: by the time cap, the 128-window stop and the route
     * budget since the server started, and the ticks in the last minute ({@link Settlement#CUT_WINDOW} ticks) that stopped early for any
     * of them. Zeros without a grid.
     */
    public record CapMetrics(long timeCapped, long batchLimited, long budgetYields, long cutTicks, int cutLastMinute) { }

    /**
     * 0.1.11.472: large cable networks settled as a whole since the server started, and how often one went to the windows
     * instead: a cable not read yet, a packet above a limit, a protective cable, a block that changed or a refused commit.
     */
    public record ClearingMetrics(long settled, long unread, long loud, long guarded, long changed) { }

    public ClearingMetrics clearingMetrics() {
        long[] held = clearing.held;
        return new ClearingMetrics(clearing.settled, held[GridClearing.Hold.UNREAD.ordinal()], held[GridClearing.Hold.LOUD.ordinal()],
            held[GridClearing.Hold.GUARDED.ordinal()], held[GridClearing.Hold.CHANGED.ordinal()] + held[GridClearing.Hold.REFUSED.ordinal()]);
    }

    public CapMetrics capMetrics(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong settle diagnostics thread");
        var grid = worlds.get(level);
        if (grid == null) return new CapMetrics(0, 0, 0, 0, 0);
        long now = server.getTickCount();
        int recent = 0;
        for (long at : grid.cutRing) if (at != Long.MIN_VALUE && now - at < CUT_WINDOW && at <= now) recent++;
        return new CapMetrics(grid.timeCapped, grid.batchLimited, grid.budgetYields, grid.cutTicks, recent);
    }

    public SettleCounters settleCounters(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong settle diagnostics thread");
        var grid = worlds.get(level);
        return grid == null ? new SettleCounters(0, 0, 0, 0, 0, 0, 0, 0, 0)
            : new SettleCounters(grid.timeCapped, grid.batchLimited, grid.batchesRun, grid.plansBuilt, grid.budgetYields, grid.portsGeneration,
                grid.profilesBuilt, grid.windowShrinks, grid.quietIslandDeliveries);
    }

    /**
     * Returns the routing counters of one dimension, or zeros when it has no grid.
     *
     * @throws IllegalStateException when the level belongs to another server or
     *         the caller is not on the server thread
     */
    public RoutingMetrics routingMetrics(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong routing diagnostics thread");
        var grid = worlds.get(level);
        return grid == null ? new RoutingMetrics(0, 0, 0, 0)
            : new RoutingMetrics(grid.portsGeneration, grid.plansBuilt, grid.plansResumed, grid.budgetYields);
    }
    /**
     * Returns the settlement timings of one dimension (nanoseconds per tick),
     * or an empty snapshot when it has no grid.
     *
     * @throws IllegalStateException when the level belongs to another server or
     *         the caller is not on the server thread
     */
    public EnergyTimings.Snapshot performanceMetrics(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong diagnostics context");
        var grid = worlds.get(level);
        return grid == null ? new EnergyTimings.Snapshot(0,0,0,0,0) : grid.timings.snapshot();
    }
    /**
     * Creates the engine of a server and registers it on the event bus.
     * Only {@link #attach} calls this constructor, on the server thread.
     * Topology limits: 100,000 conductor nodes per level, 32 cached route
     * sources per snapshot, 65,536 queued changes, 4096 work units per tick.
     */
    private IndependentSiEnergy(MinecraftServer server) {
        this.server = server;
        topology = new PlatformTopology(server, EnergyNodeRegistry.conductors(), 100_000, 32, 65_536, 4096, this);
        NeoForge.EVENT_BUS.register(this);
    }
    /**
     * Returns a snapshot of the engine counters.
     *
     * @throws IllegalStateException when the caller is not the thread that
     *         created the engine
     */
    public Metrics metrics() {
        if (Thread.currentThread().threadId() != ownerThread) throw new IllegalStateException("Read engine metrics on server thread");
        return new Metrics(ticks, settlement.commits, settlement.rejected, settlement.debited, settlement.credited, settlement.dissipated,
            worlds.size(), worlds.values().stream().mapToInt(grid -> grid.machines.size()).sum(), closed, topology.failure(), selectionSeed,
            settlement.deliveryCount, settlement.deliveryWireVisits, settlement.fusedWires, settlement.destroyedReceivers, settlement.blastBlocks,
            settlement.totalDebit.toAmountCapped().fraction(), settlement.totalCredit.toAmountCapped().fraction(), settlement.totalLoss.toAmountCapped().fraction());
    }
    /**
     * Topology callback for a block state change. The method creates the grid of the level on the first controlled block.
     * It does not publish anything. {@link #position} observes the entry later.
     */
    @Override
    public void blockChanged(ServerLevel level, BlockPos at, BlockState before, BlockState after) {
        boolean recognized = controls(after);
        var grid = worlds.get(level);
        if (recognized) {
            if (grid == null) { grid = new WorldGrid(); worlds.put(level, grid); }
        } else if (grid != null) {
            grid.foreignCandidate(at);   // 0.1.10.44 (P-5): a block next to the grid changed: probe it for an FE contact
        }
    }
    /**
     * Topology callback: observes one position in a FULL chunk.
     *
     * <p>The method builds an {@code Element} for the block entity at
     * {@code at}, and queues it for the next publication frame. It queues
     * {@code null} when the block is no longer an SI node. It never publishes
     * the element itself. {@link #afterLevel} publishes it.
     *
     * <p>The frame is {@code max(ticks + 1, advancedFrame + 1)}. A late
     * observation after the END decision of this tick therefore goes to the
     * next frame, never to a frame that was already published.
     *
     * <p>Special cables go to the special queue ({@code observeSpecial}), all
     * other entries to {@code entries}.
     *
     * @throws IllegalStateException when a controlled block has no SI block
     *         entity of the required kind. The topology then isolates the chunk.
     */
    @Override
    public void position(ServerLevel level, LevelChunk chunk, BlockPos at) {
        var state = chunk.getBlockState(at); var type = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        var loss = controls(state) ? EnergyNodeRegistry.conductorLoss(type) : null; Element element = null;
        var grid = worlds.get(level);
        // The chunk is already FULL. This can materialize its saved block entity,
        // without loading another chunk or renewing a world lookup ticket.
        if (loss != null || controls(state)) {
            var tile = chunk.getBlockEntity(at, LevelChunk.EntityCreationType.IMMEDIATE);
            // SI also has non-electrical block entities. Ownership, not a registry-name
            // whitelist, determines which ones participate in this network.
            if (tile == null || !(tile instanceof IndependentTransformerBlockEntity)
                    && !(tile instanceof IndependentSpecialCableBlockEntity) && ownedStorage(tile) == null) {
                if (grid != null) {
                    long frame = Math.max(ticks + 1, grid.entries.metrics().advancedFrame() + 1);
                    if (grid.specialObserved.containsKey(at)) grid.observeSpecial(frame, at.immutable(), null);
                    grid.entries.observe(frame, at.immutable(), null);
                }
                return;
            }
            loss = conductorLoss(tile);
            if (EnergyNodeRegistry.specialCable(type) && !(tile instanceof IndependentSpecialCableBlockEntity))
                throw new IllegalStateException("Special conductor lacks independent entity at " + at);
            if (loss == null && !(tile instanceof IndependentTransformerBlockEntity)
                    && (ownedStorage(tile) == null || !ownedStorage(tile).scexNetworkControlled()))
                throw new IllegalStateException("Controlled endpoint lacks the new storage boundary at " + at);
            int routing = 0;
            if (tile instanceof IndependentTransformerBlockEntity transformer) {
                routing = transformer.routingSignature();
            }
            if (tile instanceof IndependentSpecialCableBlockEntity cable) {
                // Sampling a topology entry is read-only. Visible state updates
                // occur at onLoad or the server world tick boundary.
                if (!cable.conductsNow()) loss = -2L;
            }
            element = new Element(type, loss == null ? -1 : loss, tile, routing, faceMask(tile));
            if (grid == null) { grid = new WorldGrid(); worlds.put(level, grid); }
        }
        // A late server-post observation belongs to the next publication frame
        // if the world's END decision has already been made.
        if (grid != null) {
            long frame = Math.max(ticks + 1, grid.entries.metrics().advancedFrame() + 1);
            if (element != null && element.tile() instanceof IndependentSpecialCableBlockEntity || grid.specialObserved.containsKey(at)) {
                grid.markChunk(at);
                grid.observeSpecial(frame, at.immutable(), element != null && element.tile() instanceof IndependentSpecialCableBlockEntity ? element : null);
                if (element == null || element.tile() instanceof IndependentSpecialCableBlockEntity) return;
            }
            // 0.1.10.44 (P-5): a block entity next to the grid (also one of a chunk that loaded): probe it for an FE contact
            if (element == null) grid.foreignCandidate(at);
            grid.markChunk(at);
            grid.entries.observe(frame, at.immutable(), element);
        }
    }
    /**
     * Topology callback for a chunk unload. It removes all routing state,
     * registrations, foreign contacts, placement slots and catch-up entries of
     * the chunk at once. It also invalidates the accessibility cache.
     * The {@code >> 4} shifts convert block coordinates to chunk coordinates.
     */
    @Override
    public void chunkRemoved(ServerLevel level, int chunkX, int chunkZ) {
        var grid = worlds.get(level);
        if (grid != null) {
            long chunkKey = ChunkPos.asLong(chunkX, chunkZ);
            if (!grid.knownChunks.remove(chunkKey)) return;
            grid.apply(grid.forget(at -> (at.getX() >> 4) == chunkX && (at.getZ() >> 4) == chunkZ));
            grid.registered.keySet().removeIf(at -> (at.getX() >> 4) == chunkX && (at.getZ() >> 4) == chunkZ);
            grid.foreign.removeIf(contact -> (contact.at().getX() >> 4) == chunkX && (contact.at().getZ() >> 4) == chunkZ);
            // 0.1.11.1: the foreign ports of the chunk; what their cells held is dropped (counted)
            grid.foreignPorts.values().removeIf(endpoint -> {
                if ((endpoint.at.getX() >> 4) != chunkX || (endpoint.at.getZ() >> 4) != chunkZ) return false;
                foreignSide.retireForeign(endpoint); return true;
            });
            grid.catchUpEndpoints.removeIf(at -> (at.getX() >> 4) == chunkX && (at.getZ() >> 4) == chunkZ);
            grid.catchUp = !grid.catchUpEndpoints.isEmpty();
            grid.accessibilityTick = Long.MIN_VALUE;
        }
    }
    /**
     * 0.1.11.23: a neighbour event concerns the grid when the block is one the engine handles, or a conductor, endpoint,
     * foreign port or special cable of the grid is in the 3 x 3 chunks around it. Without a grid (not built yet, or
     * failed) every event does.
     */
    @Override public boolean interested(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        if (grid == null || closed) return true;
        if (controls(level.getBlockState(at))) return true;
        var endpoints = grid.endpointChunks(server.getTickCount());
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            long chunk = ChunkPos.asLong(cx + dx, cz + dz);
            if (grid.conductorChunks.containsKey(chunk) || endpoints.contains(chunk)) return true;
        }
        return false;
    }
    /** 0.1.11.0 (P-8): the conductor index is {@code WorldGrid.conductors}; the topology keeps no second registry. */
    @Override public boolean keepsConductorIndex() { return true; }
    /** 0.1.11.0 (P-8): the conductor index of the level's grid, or {@code null} before the grid exists. */
    @Override public ConductorRegistry conductorIndex(ServerLevel level) { var grid = worlds.get(level); return grid == null ? null : grid.conductors; }
    /** Topology callback for a level unload. It closes and removes the grid of the level. */
    @Override public void levelRemoved(ServerLevel level) { var grid = worlds.remove(level); if (grid != null) grid.close(); }
    /** Topology callback for a full reset. It closes and removes all grids. */
    @Override public void cleared() { worlds.values().forEach(WorldGrid::close); worlds.clear(); }
    /**
     * START of a level tick. It runs before the block entities of the level tick.
     *
     * <ol>
     *   <li>Refreshes the input of each special cable in a ticking chunk. A
     *       change queues a topology observation.</li>
     *   <li>Refreshes the mode of each transformer in a ticking chunk. A change
     *       of mode or routing signature queues a topology observation.</li>
     *   <li>When {@code catchUp} is set, settles only {@code catchUpEndpoints}.
     *       These are the endpoints that the previous END paused. The catch-up
     *       gives them the transfer that they missed.</li>
     * </ol>
     * <p>The method clears {@code catchUp} before the settlement. A failed
     * catch-up is therefore not repeated. A {@link RuntimeException} rebuilds
     * the topology of this level only.
     */
    @SubscribeEvent
    public void beforeLevel(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getServer() != server || closed) return;
        var grid = worlds.get(level);
        if (grid == null) return;
        for (var item : grid.specialCables.entrySet()) {
            var at = item.getKey(); var cable = item.getValue();
            if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null || cable.isRemoved()
                    || !level.shouldTickBlocksAt(ChunkPos.asLong(at))) continue;
            if (cable.refreshInput()) topology.changed(level, at);
        }
        for (var item : grid.transformers.entrySet()) {
            var transformer = item.getValue();
            var at = item.getKey();
            var chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk == null || transformer.isRemoved() || !level.shouldTickBlocksAt(ChunkPos.asLong(at))) continue;
            boolean changed = transformer.refreshMode();
            if (changed || !Integer.valueOf(transformer.routingSignature()).equals(grid.transformerRouting.get(at))) topology.changed(level, at);
        }
        if (!grid.catchUp) return;
        grid.catchUp = false;
        try {
            // 0.1.11.0 (C-1): the catch-up gives the paused endpoints the tick that they missed: it settles in the frame of the
            // END that paused them (their per-tick budgets of that tick). Until 0.1.10.44 it used the budgets of this tick,
            // which the END of this tick then lacked, so each pause lost one tick of transfer.
            long now = server.getTickCount();
            long frame = grid.catchUpFrame == now - 1 && grid.sampleTick <= grid.catchUpFrame ? grid.catchUpFrame : now;
            settleScoped(level, grid, Set.copyOf(grid.catchUpEndpoints), null, frame);
            grid.catchUpEndpoints.clear();
        } catch (RuntimeException error) { fail(level, grid, error); }
    }
    /**
     * End of a server tick, after all levels ticked. It increments
     * {@code ticks}, which advances the publication frame.
     */
    @SubscribeEvent
    public void tick(ServerTickEvent.Post event) {
        if (event.getServer() != server || closed) return;
        ticks++;
    }
    /**
     * END of a level tick. It runs after the block entities of the level ticked.
     * Low priority lets other END listeners run first.
     *
     * <ol>
     *   <li>Samples each detector cable in a ticking chunk.</li>
     *   <li>Takes the changes of frame {@code ticks + 1} from {@code entries}
     *       and from the special cable queue.</li>
     *   <li>No change and no effect pause: settles the full grid.</li>
     *   <li>Otherwise: computes the endpoints near the changes before and after
     *       {@code apply}, and takes the union. These endpoints pause for this
     *       END. The method adds them to {@code catchUpEndpoints}, so the next
     *       START settles them. Then it settles all other endpoints. Separate
     *       circuits are therefore not paused, and they do not get a second
     *       START transfer.</li>
     * </ol>
     * <p>A {@link RuntimeException} rebuilds the topology of this level only.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void afterLevel(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getServer() != server || closed) return;
        var grid = worlds.get(level);
        if (grid == null || !topology.operational(level)) return;
        try {
            for (var cable : grid.specialCables.values()) {
                var at = cable.getBlockPos();
                if (!cable.isRemoved() && level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null
                        && level.shouldTickBlocksAt(ChunkPos.asLong(at))) cable.sampleDetector();
            }
            var changes = new ArrayList<>(grid.entries.advance(ticks + 1));
            long entryDrops = grid.entries.metrics().dropped();
            if (entryDrops > grid.entryDropsWarned && (grid.entryDropsWarned == 0 || entryDrops / 1000 > grid.entryDropsWarned / 1000)) {
                LOG.warn("Energy grid entry limit reached in {}; extra blocks stay disconnected (drops={})", level.dimension().location(), entryDrops);
                grid.entryDropsWarned = entryDrops;
            }
            changes.addAll(grid.advanceSpecial(ticks + 1));
            // A world effect (fuse, blast) set this frame as its pause frame. Consume it once.
            boolean effectPause = grid.effectPauseFrame == ticks + 1;
            if (effectPause) grid.effectPauseFrame = -1;
            if (changes.isEmpty() && !effectPause) settlement.settle(level, grid);
            else {
                var changedPositions = new HashSet<BlockPos>();
                for (var change : changes) changedPositions.add(change.key());
                // Endpoints near the old topology: they lose a connection.
                var affected = affectedEndpoints(grid, changedPositions);
                if (effectPause) { affected.addAll(grid.effectEndpoints); grid.effectEndpoints.clear(); }
                grid.apply(changes);
                // Endpoints near the new topology: they gain a connection.
                affected.addAll(affectedEndpoints(grid, changedPositions));
                // Preserve pause/catch-up for the edited electrical neighbourhood.
                // Independent circuits neither pause nor get duplicate START output.
                grid.catchUpEndpoints.addAll(affected);
                for (var ep : affected) grid.markChunk(ep);
                grid.catchUp = !grid.catchUpEndpoints.isEmpty();
                grid.catchUpFrame = server.getTickCount();
                settleScoped(level, grid, null, affected, server.getTickCount());
            }
            // 0.1.10.22 (G5): protective cables after this tick's settlement: overload, reclosing, cooling. A change of
            // conduction reaches the topology at the next tick start (refreshInput), like a splitter cable.
            for (var cable : grid.specialCables.values()) {
                if (!cable.protective() || cable.isRemoved()) continue;
                var at = cable.getBlockPos();
                if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null
                        && level.shouldTickBlocksAt(ChunkPos.asLong(at))) cable.evaluateProtection();
            }
        } catch (RuntimeException error) { fail(level, grid, error); }
    }
    /**
     * Returns the endpoints that a set of changed positions can affect:
     * <ul>
     *   <li>each changed position and its six neighbours</li>
     *   <li>each endpoint with an emitter face that touches a conductor
     *       component that contains a changed position or a neighbour of one</li>
     * </ul>
     * The result uses the current published conductor snapshot. Call it before
     * and after {@code apply} to cover the old and the new topology. Cost:
     * O(changes + endpoints &times; emitters &times; 6) until 0.1.10.44.
     * 0.1.11.0 (P-9): O(changes + min(conductors of the affected islands,
     * endpoints &times; emitters) &times; 6): a small island (an edit far from a
     * large grid) looks at the neighbours of its own conductors only.
     *
     * @return a new mutable set. The caller can add to it.
     */
    static HashSet<BlockPos> affectedEndpoints(WorldGrid grid, Set<BlockPos> changes) {
        var result = new HashSet<BlockPos>(changes);
        var graph = grid.conductors.snapshot();
        var islands = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        var firsts = new ArrayList<BlockPos>();
        for (var at : changes) {
            var island = graph.island(point(at));
            if (island != null && islands.add(island)) firsts.add(at);
            for (var side : Direction.values()) {
                var next = at.relative(side); result.add(next);
                island = graph.island(point(next));
                if (island != null && islands.add(island)) firsts.add(next);
            }
        }
        if (islands.isEmpty()) return result;
        // 0.1.11.1: a foreign port that touches an affected island pauses with it
        for (var endpoint : grid.foreignPorts.values())
            if (touches(graph, islands, endpoint.emitters)) result.add(endpoint.at);
        long conductors = 0;
        for (var at : firsts) conductors += graph.componentSize(point(at));
        if (conductors < grid.machines.size()) {
            // the endpoints next to a conductor of the islands: an endpoint whose tile sits at its own position by position,
            // the others (multiblock emitters, a position that carries another block's tile) as before
            var near = new BlockPos.MutableBlockPos();
            for (var at : firsts) for (var conductor : graph.islandPositions(point(at))) for (var side : Direction.values()) {
                near.set(conductor.x() + side.getStepX(), conductor.y() + side.getStepY(), conductor.z() + side.getStepZ());
                var tile = grid.machines.get(near);
                if (tile != null && !irregular(near, tile)) result.add(near.immutable());
            }
            for (var entry : grid.machines.entrySet())
                if (irregular(entry.getKey(), entry.getValue()) && touches(graph, islands, emissionPositions(entry.getValue())))
                    result.add(entry.getKey());
            return result;
        }
        for (var entry : grid.machines.entrySet())
            if (touches(graph, islands, emissionPositions(entry.getValue()))) result.add(entry.getKey());
        return result;
    }
    /** 0.1.11.0 (P-9): an endpoint whose emitters are not just its own position (see {@link PortFacts#emissionPositions}). */
    private static boolean irregular(BlockPos at, BlockEntity tile) {
        return tile instanceof IEnergyEmissionSource || !at.equals(tile.getBlockPos());
    }
    /** 0.1.11.0 (P-9): true when a face of one of {@code emitters} touches a conductor of {@code islands}. */
    private static boolean touches(ConductorRegistry.Snapshot graph, Set<Object> islands, List<BlockPos> emitters) {
        for (var emitter : emitters) for (var side : Direction.values()) {
            var island = graph.island(point(emitter.relative(side)));
            if (island != null && islands.contains(island)) return true;
        }
        return false;
    }
    /**
     * Runs one settlement on a subset of the endpoints.
     *
     * @param included only these endpoints take part, or {@code null} for all
     * @param excluded these endpoints do not take part, or {@code null} for none
     */
    private void settleScoped(ServerLevel level, WorldGrid grid, Set<BlockPos> included, Set<BlockPos> excluded, long frame) {
        grid.includedEndpoints = included; grid.excludedEndpoints = excluded;
        // 0.1.11.0 (P-3): the subset of endpoints has other port lists. Until 0.1.10.44 it replaced the routing view, so the
        // pause, the catch-up and the next full settlement each started a new generation and every plan was built again.
        var full = RoutingCaches.setAside(grid);
        try { settlement.settle(level, grid, frame); }
        // Always reset the scope, so a failed settlement cannot leak it to the next one.
        finally { grid.includedEndpoints = null; grid.excludedEndpoints = null; full.restore(grid); }
    }
    /** Tells whether the endpoint at {@code at} is inside the current settlement scope. */
    static boolean participates(WorldGrid grid, BlockPos at) {
        return (grid.includedEndpoints == null || grid.includedEndpoints.contains(at))
            && (grid.excludedEndpoints == null || !grid.excludedEndpoints.contains(at));
    }
    /** Returns the recovery counters of the topology. */
    public PlatformTopology.RecoveryMetrics topologyRecoveryMetrics() { return topology.recoveryMetrics(); }

    /**
     * 0.1.11.30 (cable audit T-3): the state of one dimension's grid for {@code /mio_icif grid}: conductors, endpoints,
     * foreign FE ports, chunks with conductors and how many of them do not tick now (a line is cut there), settlement
     * passes stopped by the time cap, the EU dropped at FE ports on chunk unload, neighbour events the topology left
     * out (no grid near them) and (0.1.11.32) the blocks left out at the bounds of the grid.
     */
    public record GridHealth(long conductors, int endpoints, int foreignPorts, int conductorChunks, int idleChunks,
                             long timeCapped, double foreignDroppedEu, long filteredSignals, long overLimit) { }

    public GridHealth gridHealth(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong grid diagnostics thread");
        var grid = worlds.get(level);
        if (grid == null) return new GridHealth(0, 0, 0, 0, 0, 0, 0, topology.filteredSignals(), 0);
        long conductors = 0;
        int idle = 0;
        for (var entry : grid.conductorChunks.long2IntEntrySet()) {
            conductors += entry.getIntValue();
            if (!level.shouldTickBlocksAt(entry.getLongKey())) idle++;
        }
        return new GridHealth(conductors, grid.machines.size(), grid.foreignPorts.size(), grid.conductorChunks.size(), idle,
            grid.timeCapped, foreignSide.foreignDropped.toDouble(), topology.filteredSignals(),
            // 0.1.11.32: blocks left out at a bound (cables, machines, registrations, the entry queue)
            grid.conductorLimitDrops + grid.endpointLimitDrops + grid.registrationLimitDrops + grid.entries.metrics().dropped());
    }
    public long protectionHolds() { return settlement.protectionHolds; }
    /** 0.1.11.32 (cable audit E-2): world callbacks after a commit that threw (an addon's block, for example). */
    long callbackFailures;
    /** Runs one world callback after a commit; an exception isolates the chunk of {@code owner} (a block entity or a position). */
    void afterCommit(ServerLevel level, Object owner, Runnable callback) {
        try { callback.run(); }
        catch (RuntimeException error) {
            BlockPos at = owner instanceof BlockEntity be ? be.getBlockPos() : owner instanceof BlockPos pos ? pos : null;
            callbackFailed(level, at, error);
        }
    }
    void callbackFailed(ServerLevel level, BlockPos at, RuntimeException error) {
        callbackFailures++;
        if (at != null) topology.isolateChunk(level, at, error);
        else if (callbackFailures == 1 || callbackFailures % 1000 == 0) LOG.warn("SI energy callback failed (failures={})", callbackFailures, error);
    }
    /**
     * Isolates a failure to one dimension. It logs the error, drops the pending
     * catch-up and asks the topology to rebuild the level. Other dimensions
     * continue. The rebuild observes all positions again, so the grid recovers
     * without a restart.
     */
    private void fail(ServerLevel level, WorldGrid grid, RuntimeException error) {
        LogUtils.getLogger().error("SI energy rebuilding {} after an isolated failure", level.dimension().location(), error);
        grid.catchUp = false;
        topology.rebuild(level, error.toString());
    }
    /**
     * Tells whether {@code grid} is still the live grid of a live level of this
     * engine. A {@code false} result means that a callback unloaded the level
     * or closed the engine. The caller must then stop at once.
     */
    boolean currentWorld(ServerLevel level, WorldGrid grid) {
        return !closed && server != null
            && worlds.get(level) == grid && server.getLevel(level.dimension()) == level;
    }
    /**
     * Tells whether the grid can transfer energy now, and updates the active
     * flag of each conductor chunk.
     *
     * <p>A conductor chunk is active when it is loaded, ticks blocks and is ready
     * in the topology. Routes through an inactive chunk are not used, but the
     * published conductors stay. An inactive chunk does not stop the full
     * dimension.
     *
     * <p>The result is cached for one server tick and one topology readiness
     * revision. Code that adds or removes a conductor sets
     * {@code accessibilityTick} to {@code Long.MIN_VALUE} to force a new check.
     *
     * @return {@code false} when {@link #currentWorld} is false or the topology
     *         of the level is not operational, else {@code true}
     */
    boolean accessible(ServerLevel level, WorldGrid grid) {
        if (!currentWorld(level, grid) || !topology.operational(level)) return false;
        long tick = server.getTickCount();
        long readiness = topology.readinessRevision();
        if (grid.accessibilityTick == tick && grid.accessibilityRevision == readiness) return grid.accessibilityResult;
        // Chunk accessibility revokes routes without deleting the published wire history.
        // An unrelated inactive component must not pause this entire dimension.
        // No branch sets this value to false. Per-chunk state goes to setChunkActive.
        boolean result = true;
        for (var chunks = grid.conductorChunks.keySet().iterator(); chunks.hasNext(); ) {
            long chunk = chunks.nextLong();
            boolean ticking = level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)) != null
                && level.shouldTickBlocksAt(chunk);
            boolean available = ticking && topology.chunkReady(level, chunk);
            // 0.1.11.32 (cable audit E-3): a chunk that stops ticking goes inactive at once, but active again only after
            // it ticked for REACTIVATE_TICKS in a row; a chunk at the edge of a player's ticking range that flips back and
            // forth rebuilt the island and dropped the route plans at every flip. A chunk never cut is active at once.
            // 0.1.11.34: only ticking counts here: a chunk that is not ready in the topology for a moment (a cable placed
            // or broken there) comes back at once, as before 0.1.11.32 (it waited 40 ticks, a 2 s outage after each edit)
            boolean active = available;
            if (!ticking) grid.cutChunks.put(chunk, Long.MAX_VALUE);
            else if (grid.cutChunks.containsKey(chunk)) {
                long since = grid.cutChunks.get(chunk);
                if (since == Long.MAX_VALUE) { grid.cutChunks.put(chunk, tick); since = tick; }
                if (tick - since < REACTIVATE_TICKS) active = false; else grid.cutChunks.remove(chunk);
            }
            grid.conductors.setChunkActive(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), active);
        }
        if (!grid.cutChunks.isEmpty()) grid.cutChunks.keySet().removeIf(chunk -> !grid.conductorChunks.containsKey(chunk));
        grid.accessibilityResult = result;
        grid.accessibilityTick = tick;
        grid.accessibilityRevision = readiness;
        return result;
    }

    /**
     * 0.1.11.277: what the sink at {@code at} wanted and got in its last second, for the "why no power" readout. The first
     * read starts a probe (and returns {@link SupplyProbe.Reading#NONE}); a probe nobody reads for
     * {@link SupplyProbe#EXPIRY} ticks is dropped. Server thread only.
     */
    public SupplyProbe.Reading readSupply(ServerLevel level, BlockPos at) {
        var probe = probe(level, at);
        return probe == null ? SupplyProbe.Reading.NONE : probe.reading();
    }

    /** 0.1.11.446: what the endpoint at {@code at} took and gave in its last second. It uses the probe of {@link #readSupply}. */
    public SupplyProbe.Flow readFlow(ServerLevel level, BlockPos at) {
        var probe = probe(level, at);
        return probe == null ? SupplyProbe.Flow.NONE : probe.flow();
    }

    /** The probe of {@code at}, kept because it is read now; null when there can be none. */
    private SupplyProbe probe(ServerLevel level, BlockPos at) {
        if (closed || level.getServer() != server || !server.isSameThread()) return null;
        var grid = worlds.get(level);
        if (grid == null) return null;
        var probe = grid.probes.get(at.asLong());
        if (probe == null) {
            if (grid.probes.size() >= 4096) return null;
            grid.probes.put(at.asLong(), probe = new SupplyProbe(server.getTickCount()));
        }
        probe.readAt = server.getTickCount();
        return probe;
    }

    /** 0.1.11.277: whether the endpoint at {@code at} was left out because the level reached {@link #ENDPOINT_LIMIT}. */
    public boolean leftOut(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        return grid != null && grid.droppedEndpoints.contains(at.asLong());
    }

    /**
     * Registration is a notification. Only loaded, owned entities enter the native transaction.
     *
     * <p>The method stores the tile in {@code registered} for {@link #tileAt}
     * and queues a topology observation of {@code at}. It does nothing when the
     * engine is closed, the level belongs to another server, or the caller is not
     * on the server thread. At {@link #ENDPOINT_LIMIT} registrations, a new
     * position is ignored with a throttled warning.
     */
    public void registerTile(ServerLevel level, BlockPos at, IEnergyTile tile) {
        if (closed || level.getServer() != server || !server.isSameThread()) return;
        var grid = worlds.computeIfAbsent(level, ignored -> new WorldGrid());
        if (grid.registered.size() >= ENDPOINT_LIMIT && !grid.registered.containsKey(at)) {
            grid.registrationLimitDrops++;
            if (grid.droppedEndpoints.size() < DROPPED_KEPT) grid.droppedEndpoints.add(at.asLong());
            if (grid.registrationLimitDrops == 1 || grid.registrationLimitDrops % 1000 == 0)
                LOG.warn("Registered endpoint limit {} reached on one level; extra registrations ignored (drops={})",
                    ENDPOINT_LIMIT, grid.registrationLimitDrops);
            return;
        }
        grid.markChunk(at);
        grid.registered.put(at.immutable(), tile);
        topology.changed(level, at);
    }
    /**
     * Removes every registration of {@code tile} (by identity) in all
     * dimensions. When the tile is a block entity, the method also queues a
     * topology observation of its position. Cost: O(registrations).
     */
    public void unregisterTile(IEnergyTile tile) {
        for (var grid : worlds.values()) grid.registered.values().removeIf(value -> value == tile);
        if (tile instanceof BlockEntity block) changed(block);
    }
    /**
     * Returns the energy tile at a loaded position.
     * Search order: published endpoint, published conductor, registered tile.
     * A published node that is not an {@link IEnergyTile} returns a
     * {@code LocatedNode}.
     *
     * @return the tile, or {@code null} when the position is not loaded, holds
     *         no node, or holds a removed or invalid tile
     */
    public IEnergyTile tileAt(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        if (grid == null || !loaded(level, at)) return null;
        var entity = grid.machines.get(at);
        if (entity == null) entity = grid.conductorOwners.get(at);
        if (entity != null && !entity.isRemoved())
            return entity instanceof IEnergyTile tile ? tile : new LocatedNode(level, at.immutable());
        var registered = grid.registered.get(at);
        if (registered instanceof FECompatTile foreign && !foreign.isValid()) return null;
        if (registered instanceof BlockEntity block && block.isRemoved()) return null;
        return registered;
    }
    /**
     * Returns the meter sample of a position from the current or the previous
     * server tick. Values: EU in, EU out, highest voltage (EU per packet).
     *
     * @return the sample, or {@code null} when no grid exists, the position is
     *         not loaded, the samples are older than one tick, or the position
     *         moved no energy
     */
    public NodeStats nodeStats(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        // sampleTick starts at Long.MIN_VALUE: test the sentinel before subtracting (overflow)
        return grid == null || !loaded(level, at) || grid.sampleTick == Long.MIN_VALUE
            || server.getTickCount() - grid.sampleTick > 1 ? null : GridSamples.read(grid, at);
    }

    /** The grid of {@code level} when it may be asked now, else null. */
    private WorldGrid asked(ServerLevel level) { return closed || level.getServer() != server || !server.isSameThread() ? null : worlds.get(level); }

    /** 0.1.11.474: what the endpoint at {@code at} took, gave and lost since it joined ({@link PortTotals#NONE} for none). */
    public PortTotals totals(ServerLevel level, BlockPos at) {
        var grid = asked(level);
        var tally = grid == null ? null : grid.tallies.get(at.asLong());
        return tally == null ? PortTotals.NONE : tally.totals(grid);
    }

    /** 0.1.11.474: the run of cables at {@code at}, or null without a working conductor there: what passes it and who is on it. */
    public GridReading readLine(ServerLevel level, BlockPos at) {
        var grid = asked(level);
        return grid == null ? null : GridSurvey.read(this, level, grid, at);
    }

    /** 0.1.11.474: the identity of the run of cables at {@code at} (compare with ==), or null. It changes with every edit of the run. */
    public Object lineAt(ServerLevel level, BlockPos at) {
        var grid = asked(level);
        return grid == null ? null : grid.conductors.islandAt(PortFacts.point(at));
    }

    /** 0.1.11.474: the packet on the run at {@code at} that would burn something, or null. */
    public GridSurvey.Hazard hazard(ServerLevel level, BlockPos at) {
        var grid = asked(level);
        return grid == null ? null : GridSurvey.hazard(this, level, grid, at);
    }

    /** 0.1.11.474: what the endpoint at {@code at} can send and its faces, or null for no endpoint. */
    public GridSurvey.Limits limits(ServerLevel level, BlockPos at) {
        var grid = asked(level);
        return grid == null ? null : GridSurvey.limits(grid, at);
    }

    /** 0.1.11.477: the line of a substation cabinet, see {@link GridSurvey#hubLine}. */
    public HubRule.Line hubLine(ServerLevel level, BlockPos at, Direction side, int station, long most) {
        var grid = asked(level);
        return grid == null ? HubRule.Line.NONE : GridSurvey.hubLine(this, level, grid, at, side, station, most);
    }

    /** 0.1.11.474: a number that changes when a cable or an endpoint of the level comes, goes or changes, and 0 without a grid. */
    public long layoutStamp(ServerLevel level) {
        var grid = asked(level);
        return grid == null ? 0 : (grid.conductors.revision() * 31 + grid.endpointEdits) * 31 + grid.machinesRevision + 1;
    }

    /** 0.1.11.474: the dispatch rule that counts for the source at {@code at}: its network's, else the server's. */
    public DispatchRule dispatchRule(ServerLevel level, BlockPos at) {
        var server = IndependentEnergyMode.dispatchRule();
        var grid = asked(level);
        var port = grid == null ? null : grid.portTable.at(at);
        return port == null ? server : grid.dispatchRules.of(grid, port, server);
    }

    /** 0.1.11.475: whether the blocks at {@code outlets} feed cables, and all of these are in the smart order. */
    public boolean followsLoad(ServerLevel level, Iterable<BlockPos> outlets) {
        var grid = asked(level);
        if (grid == null) return false;
        var server = IndependentEnergyMode.dispatchRule();
        int found = 0;
        for (var at : outlets) {
            var port = grid.portTable.at(at);
            if (port != null) found |= grid.dispatchRules.orders(grid, port, server);
        }
        return found == 1;
    }

    /** 0.1.11.455: the terminal at {@code owner} sets the dispatch order of the networks of {@code conductors}; the newest {@code stamp} counts. */
    public void setDispatch(ServerLevel level, BlockPos owner, List<BlockPos> conductors, DispatchRules.Order order) {
        var grid = worlds.get(level);
        if (grid != null) grid.dispatchRules.set(owner, conductors, order);
    }

    /** 0.1.11.455: the terminal at {@code owner} is gone. */
    public void clearDispatch(ServerLevel level, BlockPos owner) {
        var grid = worlds.get(level);
        if (grid != null) grid.dispatchRules.remove(owner);
    }

    /** 0.1.11.455: the order that counts on the network of the conductor {@code at}, or {@code null} when no terminal set one. */
    public DispatchRules.Order dispatchOrder(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        return grid == null ? null : grid.dispatchRules.at(grid.conductors.snapshot(), at);
    }

    /**
     * 0.1.10.22 (G7): the nanoseconds that the engine spent on the windows that start at the source {@code at}, summed
     * since the grid started (0 for none). The monitoring panel reads the change per second.
     */
    public long settleNanos(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        return grid == null ? 0 : grid.settleNanos.get(at.asLong());
    }

    /** Query after level settlement. An idle registered node contributes a zero tick,
     * never the previous tick's packet. The existing sparse query remains unchanged. */
    public NodeStats currentTickNodeStats(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        if (closed || grid == null || tileAt(level, at) == null) return null;
        NodeStats measured = grid.sampleTick == server.getTickCount() ? GridSamples.read(grid, at) : null;
        return measured == null ? new NodeStats(0, 0, 0) : measured;
    }

    /**
     * Returns the faces of {@code at} that have an electrical connection now.
     * A face connects when both sides have the face open and the neighbour is a
     * published conductor, an SI endpoint, or a valid foreign FE block.
     * This query builds a full port list. Do not call it every tick for many
     * positions.
     *
     * @return an immutable set, empty when the grid is not accessible
     */
    public Set<Direction> connections(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        if (grid == null || !loaded(level, at) || !accessible(level, grid)) return Set.of();
        var result = EnumSet.noneOf(Direction.class);
        var graph = grid.conductors.snapshot();
        int own = graph.contains(point(at)) ? faceMask(grid.conductorOwners.get(at)) : 0;
        // Build the port view once. This API is queried by the compatibility
        // layer for each face. Scanning all machines again inside the neighbour
        // loop made one connection query O(6 * machineCount) and allocated a
        // fresh Port list for every checked machine.
        var portsByPosition = new HashMap<BlockPos, Port>();
        for (var port : portReader.ports(level, grid, false)) portsByPosition.put(port.position(), port);
        var ownPort = portsByPosition.get(at);
        if (ownPort != null) own = ownPort.inputs() | ownPort.outputs();
        for (Direction side : Direction.values()) {
            if ((own & (1 << side.ordinal())) == 0) continue;
            var neighbour = at.relative(side);
            if (graph.contains(point(neighbour)) && graph.permits(point(neighbour), side.getOpposite().ordinal())) result.add(side);
            else {
                var neighbourPort = portsByPosition.get(neighbour);
                if (neighbourPort != null
                        && ((neighbourPort.inputs() | neighbourPort.outputs()) & (1 << side.getOpposite().ordinal())) != 0) {
                    result.add(side);
                    continue;
                }
                if (grid.machines.containsKey(neighbour)) continue;
                if (loaded(level, neighbour) && foreignSide.foreignQuery(grid, new ForeignContact(neighbour, side.getOpposite()),
                    () -> new FECompatTile(level, neighbour, side).isValid())) result.add(side);
            }
        }
        return Set.copyOf(result);
    }
    /**
     * Tells whether the source at {@code at} can reach a sink now. A sink
     * counts when it is not full, or when it is a foreign FE block that can
     * receive. Reachability only tests connected components. It does not test
     * loss or packet size. This query can run a foreign discovery batch.
     */
    public boolean hasReachableSink(ServerLevel level, BlockPos at) {
        var grid = worlds.get(level);
        if (grid == null || !accessible(level, grid)) return false;
        var ports = portReader.ports(level, grid, false);
        var graph = grid.conductors.snapshot();
        for (var source : ports) if (source.position().equals(at) && source.outputs() != 0) {
            for (var sink : ports) if (sink.tile() != source.tile() && sink.inputs() != 0
                    && sink.quote().exactAmount().compareTo(EnergyAmount.of(sink.capacity())) < 0)
                for (var side : Direction.values()) if ((sink.inputs() & (1 << side.ordinal())) != 0
                    && hasRoute(source, sink.position(), side, graph)) return true;
            foreignSide.discoverForeign(level, grid);
            // Reuse membership only. Capability callbacks may mutate the world,
            // so never retain a live map iterator across an external query.
            for (var target : grid.foreign.snapshot()) {
                if (!foreignSide.foreignQuery(grid, target.getKey(), target.getValue()::canReceive) || !accessible(level, grid)) continue;
                graph = grid.conductors.snapshot();
                if (hasRoute(source, target.getKey().at(), target.getKey().input(), graph)) return true;
            }
        }
        return false;
    }

    /**
     * 0.1.11.1: foreign FE totals since the engine started, and the foreign ports of one level.
     *
     * @param handedFe FE handed to foreign blocks
     * @param takenFe FE taken from foreign blocks
     * @param dropped EU that staging cells held when their block went (a chunk unload, a new block entity)
     * @param ports foreign ports of the level
     */
    public record ForeignTotals(long handedFe, long takenFe, EnergyAmount dropped, int ports) { }

    /** 0.1.11.1: see {@link ForeignTotals}. Server thread only. */
    public ForeignTotals foreignTotals(ServerLevel level) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong diagnostics context");
        var grid = worlds.get(level);
        return new ForeignTotals(foreignSide.foreignHandedFe, foreignSide.foreignTakenFe, foreignSide.foreignDropped, grid == null ? 0 : grid.foreignPorts.size());
    }

    /**
     * 0.1.11.1: the port of the foreign block at {@code at}: its role ({@code CHARGE}, {@code DISCHARGE}, or
     * {@code RECEIVER} / {@code SOURCE} / {@code NONE} for a block that is not a battery) and its staged EU, or
     * {@code null} when the block is no foreign port. For tests and diagnostics; server thread only.
     */
    public Map.Entry<String, EnergyAmount> foreignPortState(ServerLevel level, BlockPos at) {
        if (level.getServer() != server || !server.isSameThread()) throw new IllegalStateException("Wrong diagnostics context");
        var grid = worlds.get(level);
        var endpoint = grid == null ? null : grid.foreignPorts.get(at);
        if (endpoint == null || endpoint.retired) return null;
        String role = endpoint.role != null ? endpoint.role.name()
            : endpoint.inputs != 0 ? "RECEIVER" : endpoint.outputs != 0 ? "SOURCE" : "NONE";
        return Map.entry(role, endpoint.held());
    }

    /**
     * 0.1.11.32 (cable audit E-4): a chunk unloads: each foreign port in it hands what its cell holds to its block while
     * the block is still there (the cell was dropped when the queued removal ran, and counted as lost).
     */
    @Override
    public void chunkUnloading(ServerLevel level, LevelChunk chunk) {
        var grid = worlds.get(level);
        if (closed || grid == null || grid.foreignPorts.isEmpty()) return;
        int chunkX = chunk.getPos().x, chunkZ = chunk.getPos().z;
        for (var endpoint : List.copyOf(grid.foreignPorts.values())) {
            if ((endpoint.at.getX() >> 4) != chunkX || (endpoint.at.getZ() >> 4) != chunkZ) continue;
            if (endpoint.retired || endpoint.receiveFaces == 0 || FeLedger.fe(endpoint.held()) == 0) continue;
            if (chunk.getBlockEntity(endpoint.at, LevelChunk.EntityCreationType.CHECK) != endpoint.tile) continue;
            foreignSide.handForeign(level, grid, endpoint);
        }
    }

    /**
     * 0.1.10.7: the performance counters (since the server started): deliveries settled from a path
     * profile, deliveries that visited their path, idle passes answered from the memo, commit
     * validations reused, (0.1.10.8) native windows taken from the plan cache, and (0.1.10.10)
     * windows that ended early because no sink had room. Read on the server thread.
     */
    public long[] optimizationCounters() {
        if (Thread.currentThread().threadId() != ownerThread) throw new IllegalStateException("Read engine metrics on server thread");
        return new long[]{settlement.pathProfileHits, settlement.pathSlowVisits, settlement.idleMemoHits, settlement.reusedValidations, settlement.planCacheHits, settlement.saturatedWindows};
    }

    /**
     * 0.1.10.20: the grid zone counters (since the server started): conductor components built again after
     * edits (G1), components kept by the last rebuilds (summed over the dimensions), fair windows replayed
     * from an earlier tick with equal inputs (G2), and (0.1.11.399) settlements skipped because the network was at rest. Read on the server thread.
     */
    public long[] gridReuseCounters() {
        if (Thread.currentThread().threadId() != ownerThread) throw new IllegalStateException("Read engine metrics on server thread");
        long rebuilt = 0, kept = 0;
        for (var grid : worlds.values()) {
            rebuilt += grid.conductors.rebuiltComponentsTotal();
            kept += grid.conductors.lastKeptComponents();
        }
        return new long[]{rebuilt, kept, settlement.steadyReplays, settlement.restingPasses};
    }

    /**
     * Shuts the engine down when its server stops. It closes the topology and
     * all grids, marks the engine closed, removes it from {@code SERVERS}, drops
     * the server reference and unregisters from the event bus. The engine is
     * not usable after this call. The next server start creates a new engine.
     */
    @SubscribeEvent
    public void stopped(ServerStoppedEvent event) {
        if (event.getServer() != server) return;
        topology.close(); cleared(); closed = true;
        OverloadBlastLog.clear();
        synchronized (IndependentSiEnergy.class) { SERVERS.remove(server); }
        server = null;
        NeoForge.EVENT_BUS.unregister(this);
    }
}
