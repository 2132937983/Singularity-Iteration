package com.miophas.singularity_iteration.common.network;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.ArmoryActionPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsolePacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsoleSyncPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryToastPacket;
import com.miophas.singularity_iteration.common.armory.WingmanDeployFxPacket;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuWirelessBeams;
import com.miophas.singularity_iteration.common.builder.BuilderActionPacket;
import com.miophas.singularity_iteration.common.builder.BuilderAdjustPacket;
import com.miophas.singularity_iteration.common.builder.BuilderPlanPackets;
import com.miophas.singularity_iteration.common.builder.BuilderStructurePacket;
import com.miophas.singularity_iteration.common.builder.BuilderUploadPackets;
import com.miophas.singularity_iteration.common.builder.RtsDroneAssist;
import com.miophas.singularity_iteration.common.energy.GridRulesPacket;
import com.miophas.singularity_iteration.common.exchange.CardPackets;
import com.miophas.singularity_iteration.common.exchange.ExchangePackets;
import com.miophas.singularity_iteration.common.exchange.TerminalPackets;
import com.miophas.singularity_iteration.common.exchange.TradeBoxPackets;
import com.miophas.singularity_iteration.common.flight.JetpackThrustPacket;
import com.miophas.singularity_iteration.common.future.FutureCommoditySync;
import com.miophas.singularity_iteration.common.item.tools.GunHits;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import com.miophas.singularity_iteration.common.item.tools.NanoArrowMark;
import com.miophas.singularity_iteration.common.item.tools.NanoBowPackets;
import com.miophas.singularity_iteration.common.item.tools.WeaponChargeFx;
import com.miophas.singularity_iteration.common.machine.MachineStatusPacket;
import com.miophas.singularity_iteration.common.machine.MinerFxPacket;
import com.miophas.singularity_iteration.common.menu.tool.CropScannerPacket;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.menu.tool.MeterNetworkPacket;
import com.miophas.singularity_iteration.common.menu.tool.PowerReasonPacket;
import com.miophas.singularity_iteration.common.processing.SiMaterials;
import com.miophas.singularity_iteration.common.split.EntityShatterPacket;
import com.miophas.singularity_iteration.common.split.EntitySplitPacket;
import com.miophas.singularity_iteration.common.suit.ResonancePulse;
import com.miophas.singularity_iteration.common.suit.SuitPackets;
import net.neoforged.fml.ModList;

/**
 * Registers all custom payloads of the mod in one place ({@link #register}).
 *
 * <h2>Rules for all payloads</h2>
 * <ul>
 *   <li>Channel version: the mod version ({@link #protocolVersion()}). NeoForge refuses a
 *       client and a server with different versions at login.</li>
 *   <li>No payload is optional. NeoForge refuses a vanilla client at login. A fake player or a
 *       test player can still exist without the channel. A server-to-client sender must check
 *       {@code connection.hasChannel(type)} or catch the send error.</li>
 *   <li>Handler thread: the registrar uses the NeoForge default, the main thread (the server
 *       thread, or the client main thread). On the main thread,
 *       {@code IPayloadContext.enqueueWork} runs its task at once.</li>
 *   <li>Trust boundary: a client-to-server handler must treat each field as hostile. It must
 *       check ranges, ownership, distance and the open menu on the server.</li>
 * </ul>
 *
 * <h2>Payloads</h2>
 * C2S = client to server. S2C = server to client.
 * <table>
 *   <caption>Registered payloads</caption>
 *   <tr><th>Payload</th><th>Direction</th><th>Purpose</th></tr>
 *   <tr><td>{@code SuitPackets.ManeuverInput}</td><td>C2S</td><td>throttle and stick of the local Special Maneuver Mode flyer</td></tr>
 *   <tr><td>{@code SuitPackets.ManeuverState}</td><td>S2C</td><td>throttle and stick of a different flyer, for visuals</td></tr>
 *   <tr><td>{@code SuitPackets.Threats}</td><td>S2C</td><td>threat sensor list: entities that watch or target the wearer</td></tr>
 *   <tr><td>{@code SuitPackets.ShieldHit}</td><td>S2C</td><td>one hit that the suit deflector stopped</td></tr>
 *   <tr><td>{@code SuitPackets.ShieldState}</td><td>S2C</td><td>0.1.11.288: the wearer's shield points</td></tr>
 *   <tr><td>{@code SuitPackets.ChunkGrid}</td><td>S2C</td><td>EU grid summary of the player's chunk</td></tr>
 *   <tr><td>{@code SuitPackets.ChunkGridRequest}</td><td>C2S</td><td>asks for {@code ChunkGrid}</td></tr>
 *   <tr><td>{@code SiMaterials.Sync}</td><td>S2C</td><td>the material table (work indices) for JEI and the machine screens (0.1.11.108)</td></tr>
 *   <tr><td>{@code FutureCommoditySync}</td><td>S2C</td><td>datapack futures commodity list and the commodities that the player has not unlocked</td></tr>
 *   <tr><td>{@code NuclearExplosionAnimationPacket}</td><td>S2C</td><td>starts the mushroom cloud animation of a nuclear explosion</td></tr>
 *   <tr><td>{@code LaserBlastFxPacket}</td><td>S2C</td><td>plasma blast effect of the mining laser's Ultra-High Energy Blast (0.1.10.11)</td></tr>
 *   <tr><td>{@code ReactorAuditPacket}</td><td>S2C</td><td>one reactor incident for the accident audit report (0.1.10.12)</td></tr>
 *   <tr><td>{@code ODScannerResultPacket}</td><td>S2C</td><td>result of an ore dictionary (OD) scan</td></tr>
 *   <tr><td>{@code ScannerButtonPacket}</td><td>C2S</td><td>delete or save button of the Scanner</td></tr>
 *   <tr><td>{@code JetpackModeSwitchPacket}</td><td>C2S</td><td>toggles the hover mode of the worn jetpack</td></tr>
 *   <tr><td>{@code ToolTogglePacket}</td><td>C2S</td><td>toggles the tool in the main hand (G key)</td></tr>
 *   <tr><td>{@code QuantumJumpPacket}</td><td>C2S</td><td>legacy quantum boots jump. Kept for compatibility. It has no effect.</td></tr>
 *   <tr><td>{@code KeyboardStatePacket}</td><td>C2S</td><td>key state of the player, sent on change (IC2 key update)</td></tr>
 *   <tr><td>{@code QuantumBoostPacket}</td><td>S2C</td><td>dash velocity of the quantum boots</td></tr>
 *   <tr><td>{@code FluidRegulatorFlowRatePacket}</td><td>C2S</td><td>sets the flow rate of a Fluid Regulator</td></tr>
 *   <tr><td>{@code FluidDistributorModePacket}</td><td>C2S</td><td>changes the mode of a Fluid Distributor</td></tr>
 *   <tr><td>{@code FluidRegulatorModePacket}</td><td>C2S</td><td>changes the mode of a Fluid Regulator</td></tr>
 *   <tr><td>{@code WeightedDistributorPriorityPacket}</td><td>C2S</td><td>sets the priority order of a Weighted Distributor</td></tr>
 *   <tr><td>{@code WorkbenchClearPacket}</td><td>C2S</td><td>clear button of the Industrial Workbench</td></tr>
 *   <tr><td>{@code SorterDefaultDirPacket}</td><td>C2S</td><td>sets the default output side of the Electric Sorter</td></tr>
 *   <tr><td>{@code ChunkLoaderTogglePacket}</td><td>C2S</td><td>toggles one chunk of a Chunk Loader</td></tr>
 *   <tr><td>{@code ChunkLoaderAreaPacket}</td><td>C2S</td><td>selects or clears a rectangle of a Chunk Loader (0.1.11.38)</td></tr>
 *   <tr><td>{@code ArmorFeatureTogglePacket}</td><td>C2S</td><td>switches an on/off feature of a worn item on or off</td></tr>
 *   <tr><td>{@code ArmorFeatureCyclePacket}</td><td>C2S</td><td>selects the next mode of a mode feature of a worn item</td></tr>
 *   <tr><td>{@code ArmoryActionPacket}</td><td>C2S</td><td>action in the open Armory menu (summon, rename, unbind, automation)</td></tr>
 *   <tr><td>{@code ArmoryToastPacket}</td><td>S2C</td><td>toast for the owner: the Armory repaired and charged the stored suits</td></tr>
 *   <tr><td>{@code ArmoryConsoleSyncPacket}</td><td>S2C</td><td>contents of the Armory section of the Equipment Console</td></tr>
 *   <tr><td>{@code ArmoryConsolePacket}</td><td>C2S</td><td>action in the Armory section of the Equipment Console (refresh, summon, showcase, return)</td></tr>
 *   <tr><td>{@code MeterHudPacket.Request}</td><td>C2S</td><td>voltage detector HUD: asks what is on the network at a position</td></tr>
 *   <tr><td>{@code MeterHudPacket.Reply}</td><td>S2C</td><td>answer to {@code MeterHudPacket.Request}</td></tr>
 *   <tr><td>{@code GridRulesPacket}</td><td>S2C</td><td>the server's line loss model, for the cable tooltip (0.1.11.279)</td></tr>
 *   <tr><td>{@code PowerReasonPacket.Request}</td><td>C2S</td><td>why the machine at a position has the power it has (0.1.11.277)</td></tr>
 *   <tr><td>{@code PowerReasonPacket.Reply}</td><td>S2C</td><td>answer to {@code PowerReasonPacket.Request}</td></tr>
 *   <tr><td>{@code MeterNetworkPacket}</td><td>S2C</td><td>network data and samples for the open EU meter menu</td></tr>
 *   <tr><td>{@code MachineStatusPacket}</td><td>S2C</td><td>status lamp states of machines in one chunk</td></tr>
 *   <tr><td>{@code ScannerDetailPacket}</td><td>S2C</td><td>one level of what a UU price is made of, for the open Scanner</td></tr>
 *   <tr><td>{@code ReplicatorPackets.Queue}</td><td>S2C</td><td>the queue of the open Replicator</td></tr>
 *   <tr><td>{@code ReplicatorPackets.Patterns}</td><td>S2C</td><td>the patterns the open Replicator can copy, with their prices</td></tr>
 *   <tr><td>{@code ReplicatorPackets.Network}</td><td>S2C</td><td>the AE2 settings of the open Replicator (0.1.11.263)</td></tr>
 *   <tr><td>{@code ReplicatorPackets.Action}</td><td>C2S</td><td>pauses the open Replicator, changes its queue or its AE2 settings</td></tr>
 *   <tr><td>{@code MinerFxPacket}</td><td>S2C</td><td>blocks an advanced miner found and mined, for its effects</td></tr>
 *   <tr><td>{@code AreaPreviewPacket}</td><td>S2C</td><td>work areas of machines for the Area Preview</td></tr>
 *   <tr><td>{@code AreaPreviewRequestPacket}</td><td>C2S</td><td>asks for the work area of the machine of the open menu</td></tr>
 *   <tr><td>{@code LaserTowerBeamPacket}</td><td>S2C</td><td>laser tower state change or volley, for visuals</td></tr>
 *   <tr><td>{@code EquipmentConsolePacket}</td><td>C2S</td><td>Equipment Console edit of one item (priority, mode, tuning)</td></tr>
 *   <tr><td>{@code EnergyTerminalSyncPacket}</td><td>S2C</td><td>one second of telemetry for the open Energy Terminal menu</td></tr>
 *   <tr><td>{@code EnergyTerminalTogglePacket}</td><td>C2S</td><td>switches one device of the terminal network on or off</td></tr>
 *   <tr><td>{@code LaserTowerSyncPacket}</td><td>S2C</td><td>statistics and target list for the open laser tower menu</td></tr>
 *   <tr><td>{@code LaserTowerConfigPacket}</td><td>C2S</td><td>edits the target list of the open laser tower menu</td></tr>
 *   <tr><td>{@code CreativeGeneratorPacket}</td><td>C2S</td><td>output typed into the open Creative Generator screen (0.1.10.11)</td></tr>
 *   <tr><td>{@code MarksPacket}</td><td>C2S</td><td>sets filter or pattern marks of the open menu (JEI / EMI)</td></tr>
 *   <tr><td>{@code CropScannerPacket.SetGene}</td><td>C2S</td><td>gene-editing slider of the open Advanced Crop Scanner menu (0.1.8.2)</td></tr>
 *   <tr><td>{@code CropScannerPacket.HudRequest}</td><td>C2S</td><td>crop HUD: asks for the reading of a crop stick (0.1.8.2)</td></tr>
 *   <tr><td>{@code CropScannerPacket.HudReply}</td><td>S2C</td><td>answer to {@code CropScannerPacket.HudRequest} (0.1.8.2)</td></tr>
 * </table>
 */
@SuppressWarnings("null")
public class mio_icif_Network {

    /**
     * Returns the channel version for all payloads of the mod. The value is the mod version from
     * the mod metadata, or "1" when the mod container is not available.
     */
    public static String protocolVersion() {
        return ModList.get().getModContainerById(Singularity_Iteration.MOD_ID)
            .map(c -> c.getModInfo().getVersion().toString()).orElse("1");
    }

    /**
     * Registers each payload with its codec and its handler. {@link #init} adds this method as
     * a listener on the mod event bus. The class Javadoc lists each payload, its direction and
     * its purpose.
     *
     * <p>{@code playToServer} registers a client-to-server payload. {@code playToClient}
     * registers a server-to-client payload. All payloads use the play protocol. The registrar
     * does not call {@code optional()} or {@code executesOn(...)}. Thus each payload is
     * required, and each handler runs on the main thread.
     *
     * @param event the NeoForge payload registration event
     */
    public static void register(final RegisterPayloadHandlersEvent event) {
        // The channel version is the mod version: a client and a server on different SI builds
        // are refused at login with NeoForge's channel-mismatch screen. With the fixed "1" they
        // connected and then crashed on the first menu whose slot layout had changed (the GESU
        // module / core menu gained its charge and armor slots in 0.1.7.29: an older client
        // built 36 slots, the newer server synced 42 -> IndexOutOfBoundsException at slot 36).
        final PayloadRegistrar registrar = event.registrar(protocolVersion());
        // Suit sensors and Special Maneuver Mode: six payloads, see SuitPackets.
        SuitPackets.register(registrar);
        WingmanDeployFxPacket.register(registrar);
        WingmanImpact.register(registrar);   // 0.1.11.302
        // 0.1.11.236: the singularity blade's event horizon (SlashBlade collab B4)
        BladeFxPacket.register(registrar);
        EntitySplitPacket.register(registrar);
        EntityShatterPacket.register(registrar);

        // 0.1.10.21: the exchange panel of the futures machine (request / action C2S, view S2C).
        ExchangePackets.register(registrar);
        // 0.1.10.27 (X2): the Trade Terminal panel
        TerminalPackets.register(registrar);
        // 0.1.10.42: the Trade Box panel
        TradeBoxPackets.register(registrar);
        // 0.1.10.28 (X4): the account screen of a personal ID card
        CardPackets.register(registrar);
        GridPackets.register(registrar);   // 0.1.10.22

        // C2S (0.1.10.6): overclock slider of a machine GUI.
        registrar.playToServer(
            MachineOverclockPacket.TYPE,
            MachineOverclockPacket.CODEC,
            MachineOverclockPacket::handle
        );

        // S2C: datapack futures commodities, and the commodities that the player has not unlocked.
        registrar.playToClient(   // 0.1.11.108: the material table (work indices) for JEI and the machine screens
            SiMaterials.Sync.TYPE,
            SiMaterials.Sync.CODEC,
            SiMaterials.Sync::handle
        );
        registrar.playToClient(
            FutureCommoditySync.TYPE,
            FutureCommoditySync.CODEC,
            FutureCommoditySync::handle
        );

        // S2C (0.1.8.1): jetpack thrust state of a tracked player, for the thruster sound.
        registrar.playToClient(
            JetpackThrustPacket.TYPE,
            JetpackThrustPacket.CODEC,
            JetpackThrustPacket::handle
        );

        // S2C: nuclear explosion mushroom cloud animation.
        registrar.playToClient(
            NuclearExplosionAnimationPacket.TYPE,
            NuclearExplosionAnimationPacket.CODEC,
            NuclearExplosionAnimationPacket::handle
        );
        // 0.1.10.11, S2C: plasma blast effect of the mining laser's Ultra-High Energy Blast.
        registrar.playToClient(
            LaserBlastFxPacket.TYPE,
            LaserBlastFxPacket.CODEC,
            LaserBlastFxPacket::handle
        );
        // 0.1.10.12, S2C: one reactor incident for the accident audit report.
        registrar.playToClient(
            ReactorAuditPacket.TYPE,
            ReactorAuditPacket.CODEC,
            ReactorAuditPacket::handle
        );

        // S2C: OD scanner result.
        registrar.playToClient(
            ODScannerResultPacket.TYPE,
            ODScannerResultPacket.CODEC,
            ODScannerResultPacket::handle
        );

        // C2S: Scanner button click (delete or save).
        registrar.playToServer(
            ScannerButtonPacket.TYPE,
            ScannerButtonPacket.STREAM_CODEC,
            ScannerButtonPacket::handleOnServer
        );

        // C2S: jetpack hover mode toggle.
    registrar.playToServer(
            JetpackModeSwitchPacket.TYPE,
            JetpackModeSwitchPacket.CODEC,
            JetpackModeSwitchPacket::handle
        );

        // 0.1.11.359: the separate jetpack key packet is gone (no client sent it since KeyboardStatePacket carries the keys)

        // C2S: tool on/off toggle.
        registrar.playToServer(
            ToolTogglePacket.TYPE,
            ToolTogglePacket.CODEC,
            ToolTogglePacket::handle
        );

        // C2S: quantum boots jump. Kept for compatibility only.
        registrar.playToServer(
            QuantumJumpPacket.TYPE,
            QuantumJumpPacket.CODEC,
            QuantumJumpPacket::handle
        );

        // C2S: key state sync (from IC2RIn120: KeyboardClient.sendKeyUpdate).
    registrar.playToServer(
            KeyboardStatePacket.TYPE,
            KeyboardStatePacket.CODEC,
            KeyboardStatePacket::handle
        );

        // S2C: quantum boots dash velocity.
        registrar.playToClient(
            QuantumBoostPacket.TYPE,
            QuantumBoostPacket.CODEC,
            QuantumBoostPacket::handle
        );

        // C2S: Fluid Regulator flow rate.
        registrar.playToServer(
            FluidRegulatorFlowRatePacket.TYPE,
            FluidRegulatorFlowRatePacket.CODEC,
            FluidRegulatorFlowRatePacket::handle
        );

        // C2S: Fluid Distributor mode change.
        registrar.playToServer(
            FluidDistributorModePacket.TYPE,
            FluidDistributorModePacket.CODEC,
            FluidDistributorModePacket::handle
        );

        // C2S: Fluid Regulator mode change.
        registrar.playToServer(
            FluidRegulatorModePacket.TYPE,
            FluidRegulatorModePacket.CODEC,
            FluidRegulatorModePacket::handle
        );

        // C2S: Weighted Distributor priority order.
    registrar.playToServer(
            WeightedDistributorPriorityPacket.TYPE,
            WeightedDistributorPriorityPacket.CODEC,
            WeightedDistributorPriorityPacket::handle
        );

        // C2S: Industrial Workbench clear button.
        registrar.playToServer(
            WorkbenchClearPacket.TYPE,
            WorkbenchClearPacket.CODEC,
            WorkbenchClearPacket::handle
        );

        // C2S: Electric Sorter default output side.
        registrar.playToServer(
            SorterDefaultDirPacket.TYPE,
            SorterDefaultDirPacket.CODEC,
            SorterDefaultDirPacket::handle
        );

        // C2S: Chunk Loader chunk toggle.
        registrar.playToServer(
            ChunkLoaderTogglePacket.TYPE,
            ChunkLoaderTogglePacket.CODEC,
            ChunkLoaderTogglePacket::handle
        );
        registrar.playToServer(
            ChunkLoaderAreaPacket.TYPE,
            ChunkLoaderAreaPacket.CODEC,
            ChunkLoaderAreaPacket::handle
        );

        // C2S: armor feature on/off toggle.
        registrar.playToServer(
            ArmorFeatureTogglePacket.TYPE,
            ArmorFeatureTogglePacket.CODEC,
            ArmorFeatureTogglePacket::handle
        );

        // C2S: armor feature mode cycle.
        registrar.playToServer(
            ArmorFeatureCyclePacket.TYPE,
            ArmorFeatureCyclePacket.CODEC,
            ArmorFeatureCyclePacket::handle
        );




        // Armory: C2S menu action, S2C maintenance toast, S2C console contents, C2S console action.
        registrar.playToServer(
            ArmoryActionPacket.TYPE,
            ArmoryActionPacket.CODEC,
            ArmoryActionPacket::handle
        );
        registrar.playToClient(
            ArmoryToastPacket.TYPE,
            ArmoryToastPacket.CODEC,
            ArmoryToastPacket::handle
        );
        registrar.playToClient(
            ArmoryConsoleSyncPacket.TYPE,
            ArmoryConsoleSyncPacket.CODEC,
            ArmoryConsoleSyncPacket::handle
        );
        registrar.playToServer(
            ArmoryConsolePacket.TYPE,
            ArmoryConsolePacket.CODEC,
            ArmoryConsolePacket::handle
        );
        // 0.1.8.0 Blueprint Builder: C2S button of the open builder menu; S2C RTS Building drone assist.
        registrar.playToServer(
            BuilderActionPacket.TYPE,
            BuilderActionPacket.CODEC,
            BuilderActionPacket::handle
        );
        // 0.1.11.182: blueprint uploads from the player's computer (begin, pieces; the status back)
        BuilderUploadPackets.register(registrar);
        // 0.1.11.184: the builder's plan for the clients' block hologram (asked for, sent in parts)
        BuilderPlanPackets.register(registrar);
        // 0.1.11.185: placing the builder's blueprint in the world (move, turn, mirror, show the area)
        registrar.playToClient(TesuWirelessBeams.Packet.TYPE,   // 0.1.11.188
            TesuWirelessBeams.Packet.CODEC,
            TesuWirelessBeams.Packet::handle);
        registrar.playToServer(BuilderStructurePacket.TYPE,   // 0.1.11.188
            BuilderStructurePacket.CODEC, BuilderStructurePacket::handle);
        registrar.playToServer(BuilderAdjustPacket.TYPE,
            BuilderAdjustPacket.CODEC, BuilderAdjustPacket::handle);
        // 0.1.8.0 energy weapon charge / compression effect (one packet per shot, to the shooter and its trackers)
        registrar.playToClient(
            WeaponChargeFx.Shot.TYPE,
            WeaponChargeFx.Shot.CODEC,
            WeaponChargeFx.Shot::handle
        );
        registrar.playToClient(GunHits.Marker.TYPE,   // 0.1.11.326 hit marker
            GunHits.Marker.CODEC, GunHits.Marker::handle);
        registrar.playToServer(NanoBowPackets.Pick.TYPE,   // 0.1.11.354 bow mode pick
            NanoBowPackets.Pick.CODEC, NanoBowPackets.Pick::handle);
        registrar.playToClient(NanoBowPackets.Fx.TYPE,   // 0.1.11.354 chain marks
            NanoBowPackets.Fx.CODEC, NanoBowPackets.Fx::handle);
        registrar.playToClient(NanoArrowMark.TYPE,   // 0.1.11.328 nano arrow flags
            NanoArrowMark.CODEC, NanoArrowMark::handle);
        registrar.playToClient(ResonancePulse.TYPE,   // 0.1.11.329 resonance field look
            ResonancePulse.CODEC, ResonancePulse::handle);
        registrar.playToClient(GunImpact.Hit.TYPE,   // 0.1.11.327 impacts
            GunImpact.Hit.CODEC, GunImpact.Hit::handle);
        registrar.playToClient(
            RtsDroneAssist.Sites.TYPE,
            RtsDroneAssist.Sites.CODEC,
            RtsDroneAssist.Sites::handle
        );
        // EU meter and voltage detector: C2S HUD request, S2C HUD reply, S2C open-menu data.
        registrar.playToServer(
            MeterHudPacket.Request.TYPE,
            MeterHudPacket.Request.CODEC,
            MeterHudPacket::handleRequest
        );
        registrar.playToClient(
            MeterHudPacket.Reply.TYPE,
            MeterHudPacket.Reply.CODEC,
            MeterHudPacket::handleReply
        );
        // 0.1.11.279: the server's grid rules (line loss model) for the cable tooltip
        registrar.playToClient(
            GridRulesPacket.TYPE,
            GridRulesPacket.CODEC,
            GridRulesPacket::handle
        );
        // 0.1.11.277: why a machine has no power
        registrar.playToServer(
            PowerReasonPacket.Request.TYPE,
            PowerReasonPacket.Request.CODEC,
            PowerReasonPacket::handleRequest
        );
        registrar.playToClient(
            PowerReasonPacket.Reply.TYPE,
            PowerReasonPacket.Reply.CODEC,
            PowerReasonPacket::handleReply
        );
        registrar.playToClient(
            MeterNetworkPacket.TYPE,
            MeterNetworkPacket.CODEC,
            MeterNetworkPacket::handle
        );
        // S2C: status lamp changes of one chunk (MachineStatusTracker).
        registrar.playToClient(
            MachineStatusPacket.TYPE,
            MachineStatusPacket.CODEC,
            MachineStatusPacket::handle
        );
        // S2C: what an advanced miner found and mined, for its effects only (0.1.11.256).
        registrar.playToClient(
            MinerFxPacket.TYPE,
            MinerFxPacket.CODEC,
            MinerFxPacket::handle
        );
        // S2C: the level of a price that the open Scanner shows (0.1.11.260).
        registrar.playToClient(ScannerDetailPacket.TYPE, ScannerDetailPacket.CODEC, ScannerDetailPacket::handle);
        // The open Replicator (0.1.11.262): S2C queue and patterns, C2S what the player does with them.
        registrar.playToClient(ReplicatorPackets.Queue.TYPE, ReplicatorPackets.Queue.CODEC, ReplicatorPackets.Queue::handle);
        registrar.playToClient(ReplicatorPackets.Patterns.TYPE, ReplicatorPackets.Patterns.CODEC, ReplicatorPackets.Patterns::handle);
        registrar.playToClient(ReplicatorPackets.Network.TYPE, ReplicatorPackets.Network.CODEC, ReplicatorPackets.Network::handle);
        registrar.playToServer(ReplicatorPackets.Action.TYPE, ReplicatorPackets.Action.CODEC, ReplicatorPackets.Action::handle);
        // Area Preview: S2C work areas, C2S request for the machine of the open menu.
        registrar.playToClient(
            AreaPreviewPacket.TYPE,
            AreaPreviewPacket.CODEC,
            AreaPreviewPacket::handle
        );
        registrar.playToServer(
            AreaPreviewRequestPacket.TYPE,
            AreaPreviewRequestPacket.CODEC,
            AreaPreviewRequestPacket::handle
        );
        // S2C: laser tower state change or volley, for visuals. One packet per change, never per tick.
        registrar.playToClient(
            LaserTowerBeamPacket.TYPE,
            LaserTowerBeamPacket.CODEC,
            LaserTowerBeamPacket::handle
        );
        // C2S: Equipment Console edit of one item.
        registrar.playToServer(
            EquipmentConsolePacket.TYPE,
            EquipmentConsolePacket.CODEC,
            EquipmentConsolePacket::handle
        );
        // C2S (0.1.8.0): suit palette of one worn piece.
        registrar.playToServer(
            SuitPalettePacket.TYPE,
            SuitPalettePacket.CODEC,
            SuitPalettePacket::handle
        );
        // Energy Terminal: S2C telemetry, C2S device toggle.
        registrar.playToClient(
            EnergyTerminalSyncPacket.TYPE,
            EnergyTerminalSyncPacket.CODEC,
            EnergyTerminalSyncPacket::handle
        );
        registrar.playToServer(
            EnergyTerminalTogglePacket.TYPE,
            EnergyTerminalTogglePacket.CODEC,
            EnergyTerminalTogglePacket::handle
        );
        // Laser tower menu: S2C statistics and target list, C2S target list edit.
        registrar.playToClient(
            LaserTowerSyncPacket.TYPE,
            LaserTowerSyncPacket.CODEC,
            LaserTowerSyncPacket::handle
        );
        registrar.playToServer(
            LaserTowerConfigPacket.TYPE,
            LaserTowerConfigPacket.CODEC,
            LaserTowerConfigPacket::handle
        );
        // 0.1.10.11, C2S: output typed into the Creative Generator screen.
        registrar.playToServer(
            CreativeGeneratorPacket.TYPE,
            CreativeGeneratorPacket.CODEC,
            CreativeGeneratorPacket::handle
        );
        // 0.1.11.191, C2S: output typed into the TESU output port screen.
        registrar.playToServer(TesuOutputPacket.TYPE, TesuOutputPacket.CODEC, TesuOutputPacket::handle);

        registrar.playToServer(MarksPacket.TYPE, MarksPacket.CODEC, MarksPacket::handle);

        // EN: 0.1.8.2 Advanced Crop Scanner: C2S gene slider, C2S HUD request, S2C HUD reply.
        // ZH: 0.1.8.2 次世代作物扫描仪：C2S 基因滑块、C2S HUD 请求、S2C HUD 回复。
        // JA: 0.1.8.2 次世代型作物スキャナー：C2S 遺伝子スライダー、C2S HUD 要求、S2C HUD 返信。
        registrar.playToServer(
            CropScannerPacket.SetGene.TYPE,
            CropScannerPacket.SetGene.CODEC,
            CropScannerPacket::handleSetGene
        );
        registrar.playToServer(
            CropScannerPacket.HudRequest.TYPE,
            CropScannerPacket.HudRequest.CODEC,
            CropScannerPacket::handleHudRequest
        );
        registrar.playToClient(
            CropScannerPacket.HudReply.TYPE,
            CropScannerPacket.HudReply.CODEC,
            CropScannerPacket::handleHudReply
        );
    }

    /**
     * Sends the nuclear explosion animation packet to clients.
     * @param level the server level
     * @param centerX the explosion center X
     * @param centerY the explosion center Y
     * @param centerZ the explosion center Z
     * @param explosionRadius the explosion radius
     */
    public static void sendNuclearExplosionAnimation(ServerLevel level, double centerX, double centerY, double centerZ, int explosionRadius) {
        double distance = Math.max(512, Math.min(4096, explosionRadius * 3));
        var packet = new NuclearExplosionAnimationPacket(centerX, centerY, centerZ, explosionRadius);
        for (var player : level.players()) {
            if (player.connection != null && player.connection.hasChannel(NuclearExplosionAnimationPacket.TYPE)
                    && player.distanceToSqr(centerX, centerY, centerZ) <= distance * distance)
                PacketDistributor.sendToPlayer(player, packet);
        }
    }

    /** 0.1.10.11: the plasma blast effect to the players within {@link LaserBlastFxPacket#RANGE} blocks. */
    public static void sendLaserBlast(ServerLevel level, double x, double y, double z, float strength) {
        var packet = new LaserBlastFxPacket(x, y, z, strength);
        double range = LaserBlastFxPacket.RANGE;
        for (var player : level.players()) {
            if (player.connection != null && player.connection.hasChannel(LaserBlastFxPacket.TYPE)
                    && player.distanceToSqr(x, y, z) <= range * range)
                PacketDistributor.sendToPlayer(player, packet);
        }
    }

    /**
     * 发送喷气背包模式切换包到服务端
     */
    public static void sendJetpackModeSwitch() {
        PacketDistributor.sendToServer(new JetpackModeSwitchPacket());
    }

    /**
     * 发送装备特性切换包到服务端
     * @param slotId 槽位标识（head/chest/legs/feet/back）
     * @param featureKey 特性键
     * @param enabled 是否启用
     */
    public static void sendArmorFeatureToggle(String slotId, String featureKey, boolean enabled) {
        PacketDistributor.sendToServer(new ArmorFeatureTogglePacket(slotId, featureKey, enabled));
    }

    /**
     * 发送装备特性模式循环包到服务端
     * @param slotId 槽位标识（head/chest/legs/feet/back）
     * @param featureKey 特性键
     */
    public static void sendArmorFeatureCycle(String slotId, String featureKey) {
        PacketDistributor.sendToServer(new ArmorFeatureCyclePacket(slotId, featureKey));
    }

    /**
     * 将网络包注册器注册到事件总线
     * @param eventBus 事件总线
     */
    public static void init(IEventBus eventBus) {
        eventBus.addListener(mio_icif_Network::register);
    }
}