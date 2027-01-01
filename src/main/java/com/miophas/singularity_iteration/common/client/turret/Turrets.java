// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.turret;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx;
import com.miophas.singularity_iteration.common.client.armory.WingmanStrikeFx.Pen;
import com.miophas.singularity_iteration.common.client.render.IrisCompat;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.client.render.SiRenderTypes;
import com.miophas.singularity_iteration.common.client.render.WorldFxEvent;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.network.CoilStrikePacket;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.461: the turrets and the coil on the client. The server says when a turret finds targets, whom it takes next and when it fires
 * ({@link LaserTowerBeamPacket}, {@link CoilStrikePacket}); everything that is seen of it is made here. A closed turret is part of its
 * chunk and is not looked at. Each volley runs through the same four beats: the charge gathers, everything falls silent, the shots, and
 * what they leave behind.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Turrets {
    private Turrets() {}

    /** So far away (blocks) an open turret is still drawn; its shots are seen farther. */
    static final double REACH = 96;

    private static final Long2ObjectOpenHashMap<Turret> TURRETS = ClientState.perLevel(new Long2ObjectOpenHashMap<>());
    private static int ticks;

    static int ticks() { return ticks; }

    static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    /** The clock of the turrets, in whole ticks; a frame adds {@link #partial}. */
    static double now() { return ticks; }

    public static void accept(LaserTowerBeamPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        BlockPos at = packet.pos().immutable();
        Turret turret = TURRETS.get(at.asLong());
        boolean gun = packet.style() == LaserTowerBeamPacket.STYLE_GROUND;
        if (turret == null || turret instanceof RailGun != gun) {
            if (packet.kind() == LaserTowerBeamPacket.KIND_IDLE) return;
            TURRETS.put(at.asLong(), turret = gun ? new RailGun(level, at) : new StarArray(level, at));
        }
        turret.hear(packet);
    }

    @Nullable
    static Turret at(BlockPos at) { return TURRETS.get(at.asLong()); }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        ticks++;
        TurretLights.tick();
        CoilFx.tick(mc.level, ticks);
        if (TURRETS.isEmpty()) return;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        TURRETS.values().removeIf(turret -> !turret.tick(ticks, turret.corner.distanceTo(eye)));
    }

    @SubscribeEvent
    static void draw(WorldFxEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = ticks + partial;
        Vec3 cam = event.getCamera().getPosition();
        boolean plain = WingmanStrikeFx.lightShader() == null || IrisCompat.shaderPackInUse();
        var buffers = mc.renderBuffers().bufferSource();
        var type = plain ? SiFxBuffers.glowType() : SiRenderTypes.STRIKE_LIGHT;
        Pen pen = new Pen(plain ? SiFxBuffers.glow(buffers) : buffers.getBuffer(type), plain, FcsClientConfig.flashScale());
        for (Turret turret : TURRETS.values()) {
            turret.advance(now);
            turret.draw(pen, cam, now);
        }
        CoilFx.draw(pen, cam, now, partial);
        TurretLights.draw(pen, cam, now);
        buffers.endBatch(type);
    }

    @EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            CoilStrikePacket.receiver = CoilFx::hear;
            event.registerBlockEntityRenderer(mio_icif_block_entities.LASER_DEFENSE_TOWER_ENTITY_TYPE.get(), context -> new TurretRenderer());
            event.registerBlockEntityRenderer(mio_icif_block_entities.SKY_PATROL_LASER_TOWER_ENTITY_TYPE.get(), context -> new TurretRenderer());
            event.registerBlockEntityRenderer(mio_icif_block_entities.TESLA_ENTITY_TYPE.get(), context -> (coil, partial, pose, buffers, light, overlay) -> CoilFx.see(coil));
        }
    }
}
