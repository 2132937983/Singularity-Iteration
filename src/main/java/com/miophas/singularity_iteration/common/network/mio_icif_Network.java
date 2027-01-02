package com.miophas.singularity_iteration.common.network;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.ArmoryActionPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsolePacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsoleSyncPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryToastPacket;
import com.miophas.singularity_iteration.common.armory.WingmanDeployFxPacket;
import com.miophas.singularity_iteration.common.armory.WingmanImpact;
import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.bastion.house.Rouse;
import com.miophas.singularity_iteration.common.bastion.sight.SightPackets;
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
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket;
import com.miophas.singularity_iteration.common.machine.MachineVitalsPacket;
import com.miophas.singularity_iteration.common.machine.MinerFxPacket;
import com.miophas.singularity_iteration.common.menu.tool.CropScannerPacket;
import com.miophas.singularity_iteration.common.menu.tool.MeterHudPacket;
import com.miophas.singularity_iteration.common.menu.tool.MeterNetworkPacket;
import com.miophas.singularity_iteration.common.menu.tool.DiagnosisPacket;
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
     * a listener on the mod event bus. The comment behind a payload gives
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
        // 0.1.11.446: the machine settings card and the settings keys of a machine window
        SettingsPackets.register(registrar);

        // C2S (0.1.10.6): overclock slider of a machine GUI.
        registrar.playToServer(MachineOverclockPacket.TYPE, MachineOverclockPacket.CODEC, MachineOverclockPacket::handle);
        registrar.playToClient(SiMaterials.Sync.TYPE, SiMaterials.Sync.CODEC, SiMaterials.Sync::handle);   // the material table (work indices) for JEI and the machine screens (0.1.11.108)
        registrar.playToClient(FutureCommoditySync.TYPE, FutureCommoditySync.CODEC, FutureCommoditySync::handle);   // datapack futures commodity list and the commodities that the player has not unlocked

        // S2C (0.1.8.1): jetpack thrust state of a tracked player, for the thruster sound.
        registrar.playToClient(JetpackThrustPacket.TYPE, JetpackThrustPacket.CODEC, JetpackThrustPacket::handle);
        registrar.playToClient(NuclearExplosionAnimationPacket.TYPE, NuclearExplosionAnimationPacket.CODEC, NuclearExplosionAnimationPacket::handle);   // starts the mushroom cloud animation of a nuclear explosion
        registrar.playToClient(LaserBlastFxPacket.TYPE, LaserBlastFxPacket.CODEC, LaserBlastFxPacket::handle);   // plasma blast effect of the mining laser's Ultra-High Energy Blast (0.1.10.11)
        registrar.playToClient(ReactorAuditPacket.TYPE, ReactorAuditPacket.CODEC, ReactorAuditPacket::handle);   // one reactor incident for the accident audit report (0.1.10.12)
        registrar.playToClient(ODScannerResultPacket.TYPE, ODScannerResultPacket.CODEC, ODScannerResultPacket::handle);   // result of an ore dictionary (OD) scan
        registrar.playToServer(JetpackModeSwitchPacket.TYPE, JetpackModeSwitchPacket.CODEC, JetpackModeSwitchPacket::handle);   // toggles the hover mode of the worn jetpack
        registrar.playToServer(ToolTogglePacket.TYPE, ToolTogglePacket.CODEC, ToolTogglePacket::handle);   // toggles the tool in the main hand (G key)
        registrar.playToServer(QuantumJumpPacket.TYPE, QuantumJumpPacket.CODEC, QuantumJumpPacket::handle);   // legacy quantum boots jump. Kept for compatibility. It has no effect.
        registrar.playToServer(KeyboardStatePacket.TYPE, KeyboardStatePacket.CODEC, KeyboardStatePacket::handle);   // key state of the player, sent on change (IC2 key update)
        registrar.playToClient(QuantumBoostPacket.TYPE, QuantumBoostPacket.CODEC, QuantumBoostPacket::handle);   // dash velocity of the quantum boots
        registrar.playToServer(WeightedDistributorPriorityPacket.TYPE, WeightedDistributorPriorityPacket.CODEC, WeightedDistributorPriorityPacket::handle);   // sets the priority order of a Weighted Distributor
        registrar.playToServer(ChunkLoaderTogglePacket.TYPE, ChunkLoaderTogglePacket.CODEC, ChunkLoaderTogglePacket::handle);   // toggles one chunk of a Chunk Loader
        registrar.playToServer(ChunkLoaderAreaPacket.TYPE, ChunkLoaderAreaPacket.CODEC, ChunkLoaderAreaPacket::handle);   // selects or clears a rectangle of a Chunk Loader (0.1.11.38)
        registrar.playToServer(ArmorFeatureTogglePacket.TYPE, ArmorFeatureTogglePacket.CODEC, ArmorFeatureTogglePacket::handle);   // switches an on/off feature of a worn item on or off
        registrar.playToServer(ArmorFeatureCyclePacket.TYPE, ArmorFeatureCyclePacket.CODEC, ArmorFeatureCyclePacket::handle);   // selects the next mode of a mode feature of a worn item
        registrar.playToServer(ArmoryActionPacket.TYPE, ArmoryActionPacket.CODEC, ArmoryActionPacket::handle);   // action in the open Armory menu (summon, rename, unbind, automation)
        registrar.playToClient(ArmoryToastPacket.TYPE, ArmoryToastPacket.CODEC, ArmoryToastPacket::handle);   // toast for the owner: the Armory repaired and charged the stored suits
        registrar.playToClient(ArmoryConsoleSyncPacket.TYPE, ArmoryConsoleSyncPacket.CODEC, ArmoryConsoleSyncPacket::handle);   // contents of the Armory section of the Equipment Console
        registrar.playToServer(ArmoryConsolePacket.TYPE, ArmoryConsolePacket.CODEC, ArmoryConsolePacket::handle);   // action in the Armory section of the Equipment Console (refresh, summon, showcase, return)
        registrar.playToClient(Rouse.TYPE, Rouse.CODEC, Rouse::take);   // 0.1.11.489: a base gets ready
        SightPackets.register(registrar);   // 0.1.11.470: the lattice view: what is his near a player, the block he looks at, the grid (0.1.11.482), and the clicks on it
        // 0.1.8.0 Blueprint Builder: C2S button of the open builder menu; S2C RTS Building drone assist.
        registrar.playToServer(BuilderActionPacket.TYPE, BuilderActionPacket.CODEC, BuilderActionPacket::handle);
        // 0.1.11.182: blueprint uploads from the player's computer (begin, pieces; the status back)
        BuilderUploadPackets.register(registrar);
        // 0.1.11.184: the builder's plan for the clients' block hologram (asked for, sent in parts)
        BuilderPlanPackets.register(registrar);
        // 0.1.11.185: placing the builder's blueprint in the world (move, turn, mirror, show the area)
        registrar.playToClient(TesuWirelessBeams.Packet.TYPE, TesuWirelessBeams.Packet.CODEC, TesuWirelessBeams.Packet::handle);   // 0.1.11.188
        registrar.playToServer(BuilderStructurePacket.TYPE, BuilderStructurePacket.CODEC, BuilderStructurePacket::handle);   // 0.1.11.188
        registrar.playToServer(BuilderAdjustPacket.TYPE, BuilderAdjustPacket.CODEC, BuilderAdjustPacket::handle);
        // 0.1.8.0 energy weapon charge / compression effect (one packet per shot, to the shooter and its trackers)
        registrar.playToClient(WeaponChargeFx.Shot.TYPE, WeaponChargeFx.Shot.CODEC, WeaponChargeFx.Shot::handle);
        registrar.playToClient(GunHits.Marker.TYPE, GunHits.Marker.CODEC, GunHits.Marker::handle);   // 0.1.11.326 hit marker
        registrar.playToServer(NanoBowPackets.Pick.TYPE, NanoBowPackets.Pick.CODEC, NanoBowPackets.Pick::handle);   // 0.1.11.354 bow mode pick
        registrar.playToClient(NanoBowPackets.Fx.TYPE, NanoBowPackets.Fx.CODEC, NanoBowPackets.Fx::handle);   // 0.1.11.354 chain marks
        registrar.playToClient(NanoArrowMark.TYPE, NanoArrowMark.CODEC, NanoArrowMark::handle);   // 0.1.11.328 nano arrow flags
        registrar.playToClient(ResonancePulse.TYPE, ResonancePulse.CODEC, ResonancePulse::handle);   // 0.1.11.329 resonance field look
        registrar.playToClient(GunImpact.Hit.TYPE, GunImpact.Hit.CODEC, GunImpact.Hit::handle);   // 0.1.11.327 impacts
        registrar.playToClient(RtsDroneAssist.Sites.TYPE, RtsDroneAssist.Sites.CODEC, RtsDroneAssist.Sites::handle);
        registrar.playToServer(MeterHudPacket.Request.TYPE, MeterHudPacket.Request.CODEC, MeterHudPacket::handleRequest);   // voltage detector HUD: asks what is on the network at a position
        registrar.playToClient(MeterHudPacket.Reply.TYPE, MeterHudPacket.Reply.CODEC, MeterHudPacket::handleReply);   // answer to MeterHudPacket.Request
        registrar.playToClient(GridRulesPacket.TYPE, GridRulesPacket.CODEC, GridRulesPacket::handle);   // the server's line loss model, for the cable tooltip (0.1.11.279)
        registrar.playToServer(DiagnosisPacket.Request.TYPE, DiagnosisPacket.Request.CODEC, DiagnosisPacket::handleRequest);   // why the machine at a position does what it does (0.1.11.446)
        registrar.playToClient(DiagnosisPacket.Reply.TYPE, DiagnosisPacket.Reply.CODEC, DiagnosisPacket::handleReply);   // answer to DiagnosisPacket.Request
        registrar.playToClient(MeterNetworkPacket.TYPE, MeterNetworkPacket.CODEC, MeterNetworkPacket::handle);   // network data and samples for the open EU meter menu
        registrar.playToClient(MachineStatusPacket.TYPE, MachineStatusPacket.CODEC, MachineStatusPacket::handle);   // status lamp states of machines in one chunk
        registrar.playToClient(MachineVitalsPacket.TYPE, MachineVitalsPacket.CODEC, MachineVitalsPacket::handle);   // load, speed, heat and flow of machines near the player (0.1.11.448)
        registrar.playToClient(MachineGoodsPacket.TYPE, MachineGoodsPacket.CODEC, MachineGoodsPacket::handle);   // what lies in their windows (0.1.11.456)
        registrar.playToClient(MinerFxPacket.TYPE, MinerFxPacket.CODEC, MinerFxPacket::handle);   // blocks an advanced miner found and mined, for its effects
        registrar.playToClient(ScannerDetailPacket.TYPE, ScannerDetailPacket.CODEC, ScannerDetailPacket::handle);   // one level of what a UU price is made of, for the open Scanner
        registrar.playToClient(ReplicatorPackets.Queue.TYPE, ReplicatorPackets.Queue.CODEC, ReplicatorPackets.Queue::handle);   // the queue of the open Replicator
        registrar.playToClient(ReplicatorPackets.Patterns.TYPE, ReplicatorPackets.Patterns.CODEC, ReplicatorPackets.Patterns::handle);   // the patterns the open Replicator can copy, with their prices
        registrar.playToClient(ReplicatorPackets.Network.TYPE, ReplicatorPackets.Network.CODEC, ReplicatorPackets.Network::handle);   // the AE2 settings of the open Replicator (0.1.11.263)
        registrar.playToServer(ReplicatorPackets.Action.TYPE, ReplicatorPackets.Action.CODEC, ReplicatorPackets.Action::handle);   // pauses the open Replicator, changes its queue or its AE2 settings
        registrar.playToClient(AreaPreviewPacket.TYPE, AreaPreviewPacket.CODEC, AreaPreviewPacket::handle);   // work areas of machines for the Area Preview
        registrar.playToServer(AreaPreviewRequestPacket.TYPE, AreaPreviewRequestPacket.CODEC, AreaPreviewRequestPacket::handle);   // asks for the work area of the machine of the open menu
        registrar.playToClient(LaserTowerBeamPacket.TYPE, LaserTowerBeamPacket.CODEC, LaserTowerBeamPacket::handle);   // laser tower state change or volley, for visuals
        registrar.playToClient(CoilStrikePacket.TYPE, CoilStrikePacket.CODEC, CoilStrikePacket::handle);   // a Tesla coil started or struck, for visuals
        registrar.playToServer(EquipmentConsolePacket.TYPE, EquipmentConsolePacket.CODEC, EquipmentConsolePacket::handle);   // Equipment Console edit of one item (priority, mode, tuning)
        // C2S (0.1.8.0): suit palette of one worn piece.
        registrar.playToServer(SuitPalettePacket.TYPE, SuitPalettePacket.CODEC, SuitPalettePacket::handle);
        registrar.playToClient(EnergyTerminalSyncPacket.TYPE, EnergyTerminalSyncPacket.CODEC, EnergyTerminalSyncPacket::handle);   // one second of telemetry for the open Energy Terminal menu
        registrar.playToServer(EnergyTerminalTogglePacket.TYPE, EnergyTerminalTogglePacket.CODEC, EnergyTerminalTogglePacket::handle);   // switches one device of the terminal network on or off
        registrar.playToClient(LaserTowerSyncPacket.TYPE, LaserTowerSyncPacket.CODEC, LaserTowerSyncPacket::handle);   // statistics and target list for the open laser tower menu
        registrar.playToServer(LaserTowerConfigPacket.TYPE, LaserTowerConfigPacket.CODEC, LaserTowerConfigPacket::handle);   // edits the target list of the open laser tower menu
        registrar.playToServer(CreativeGeneratorPacket.TYPE, CreativeGeneratorPacket.CODEC, CreativeGeneratorPacket::handle);   // output typed into the open Creative Generator screen (0.1.10.11)
        // 0.1.11.191, C2S: output typed into the TESU output port screen.
        registrar.playToServer(TesuOutputPacket.TYPE, TesuOutputPacket.CODEC, TesuOutputPacket::handle);
        registrar.playToServer(SuitWishPacket.TYPE, SuitWishPacket.CODEC, SuitWishPacket::handle);   // how a suit comes (0.1.11.463)
        registrar.playToServer(MarksPacket.TYPE, MarksPacket.CODEC, MarksPacket::handle);   // sets filter or pattern marks of the open menu (JEI / EMI)
        registrar.playToServer(CropScannerPacket.SetGene.TYPE, CropScannerPacket.SetGene.CODEC, CropScannerPacket::handleSetGene);   // gene-editing slider of the open Advanced Crop Scanner menu (0.1.8.2)
        registrar.playToServer(CropScannerPacket.HudRequest.TYPE, CropScannerPacket.HudRequest.CODEC, CropScannerPacket::handleHudRequest);   // crop HUD: asks for the reading of a crop stick (0.1.8.2)
        registrar.playToClient(CropScannerPacket.HudReply.TYPE, CropScannerPacket.HudReply.CODEC, CropScannerPacket::handleHudReply);   // answer to CropScannerPacket.HudRequest (0.1.8.2)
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