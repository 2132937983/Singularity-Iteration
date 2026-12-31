package com.miophas.singularity_iteration.common.client;

import com.miophas.singularity_iteration.common.menu.tool.mio_icif_od_scanner_menu;
import com.miophas.singularity_iteration.common.network.ODScannerResultPacket;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.client.render.LaserBeamRenderer;
import com.miophas.singularity_iteration.common.client.screen.ReactorAuditScreen;
import com.miophas.singularity_iteration.common.client.terminal.TerminalSounds;
import com.miophas.singularity_iteration.common.menu.producer.LaserTowerMenu;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.common.network.EnergyTerminalSyncPacket;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import com.miophas.singularity_iteration.common.network.LaserTowerSyncPacket;
import net.minecraft.nbt.CompoundTag;

public class ClientPacketHandlers {

    public static void handleNuclearExplosionAnimation(double centerX, double centerY, double centerZ, int explosionRadius) {
        NuclearExplosionAnimationHandler.startAnimation(centerX, centerY, centerZ, explosionRadius);
    }

    /** 0.1.10.12: opens the reactor accident audit report. */
    public static void handleReactorAudit(CompoundTag incident) {
        Minecraft.getInstance().setScreen(new ReactorAuditScreen(incident));
    }

    /** 0.1.10.11: the mining laser's Ultra-High Energy Blast. */
    public static void handleLaserBlast(double x, double y, double z, float strength) {
        LaserBlastFx.start(x, y, z, strength);
    }

    public static void handleODScannerResult(ODScannerResultPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof mio_icif_od_scanner_menu menu) {
            menu.updateScanResults(packet.scanResults());
        }
    }




    public static void handleLaserTowerBeams(LaserTowerBeamPacket packet) {
        LaserBeamRenderer.accept(packet);
    }

    public static void handleLaserTowerSync(LaserTowerSyncPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu.containerId == packet.containerId()
                && mc.player.containerMenu instanceof LaserTowerMenu menu) {
            menu.acceptSync(packet.stats(), packet.filter());
        }
    }

    public static void handleEnergyTerminalSync(EnergyTerminalSyncPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu.containerId == packet.containerId()
                && mc.player.containerMenu instanceof EnergyTerminalMenu menu) {
            TerminalSounds.sample(menu, packet.snapshot());
            menu.acceptSync(packet.snapshot());
        }
    }
}
