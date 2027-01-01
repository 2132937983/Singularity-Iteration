// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.armory.blade.BladeFxPacket;
import com.miophas.singularity_iteration.common.blockentity.batbox.TesuWirelessBeams;
import com.miophas.singularity_iteration.common.client.LaserBlastFx;
import com.miophas.singularity_iteration.common.client.render.GunImpactClient;
import com.miophas.singularity_iteration.common.client.suit.flight.FlightLight;
import com.miophas.singularity_iteration.common.client.turret.Turrets;
import com.miophas.singularity_iteration.common.client.render.WeaponChargeFxClient;
import com.miophas.singularity_iteration.common.item.tools.GunImpact;
import com.miophas.singularity_iteration.common.item.tools.WeaponChargeFx;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scene "fx_lifetime" (-Dsi.capture.scene=fx_lifetime), 0.1.11.419 (development only): the light effects of the mod in four
 * pictures, then all of them at once, through a portal to the same coordinates of the Nether. Nothing of them may be there:
 * the log has the entries left in the tables ("[fx_lifetime]"). With a shader pack in the game directory it shows whether the
 * effects reach the picture ({@code WorldFxEvent}).
 */
final class FxScene {
    private FxScene() {}

    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/fx-scene");
    private static final int Y = 100;
    private static final Vec3 MIDDLE = new Vec3(0.5, Y + 1, 8.5);

    /** The classes whose static tables hold effects under way. */
    private static final String[] OWNERS = {"LaserBlastFx", "suit.flight.FlightLight", "turret.Turrets", "turret.TurretLights", "turret.CoilFx", "render.WeaponChargeFxClient",
        "render.GunImpactClient", "render.TesuBeamClient", "armory.CommandFx", "armory.NanoBladeFx", "armory.QuantumBladeFx",
        "armory.SingularityBladeFx", "suit.nano.NanoFx", "suit.nano.QuantumActionFx", "suit.ShockGelFx", "split.EntityTides"};

    static void run() {
        CaptureDirector.client(1, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        CaptureDirector.server(40, sp -> stage(sp, sp.serverLevel()));
        CaptureDirector.client(5, () -> {
            var options = Minecraft.getInstance().options;
            options.hideGui = true;
            options.setCameraType(CameraType.FIRST_PERSON);
        });
        picture(60, "1_guns", FxScene::guns);
        picture(60, "2_suit", FxScene::suit);
        picture(60, "3_blades", FxScene::blades);
        picture(80, "4_blast", FxScene::blast);
        CaptureDirector.client(80, () -> { guns(); suit(); blades(); blast(); });
        CaptureDirector.client(3, () -> report("before the portal"));
        CaptureDirector.server(1, sp -> stage(sp, sp.server.getLevel(Level.NETHER)));
        CaptureDirector.until(200, () -> Minecraft.getInstance().level != null && Minecraft.getInstance().level.dimension() == Level.NETHER);
        CaptureDirector.client(1, () -> report("in the Nether"));
        CaptureDirector.client(8, () -> Minecraft.getInstance().setScreen(null));
        CaptureDirector.shot(2, "fx_lifetime/5_nether");
        // a server that stops while chunks are being generated can wait for them for ever (a race of Minecraft 1.21.1:
        // ChunkMap.scheduleUnload puts itself back in the queue that the server thread is emptying)
        CaptureDirector.until(Integer.getInteger("si.capture.exitWait", 2400), () -> {
            var mc = Minecraft.getInstance();
            return mc.level.getGameTime() % 20 == 0 && ExitWatch.generating(mc.getSingleplayerServer()) == 0;
        });
        CaptureDirector.client(40, () -> Minecraft.getInstance().stop());
    }

    private static void picture(int wait, String name, Runnable effects) {
        CaptureDirector.client(wait, effects);
        CaptureDirector.shot(4, "fx_lifetime/" + name);
    }

    /** A dark room with a floor and three armour stands, the same in both worlds. */
    private static void stage(ServerPlayer sp, ServerLevel level) {
        level.setDayTime(18000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        sp.setGameMode(GameType.CREATIVE);
        for (BlockPos at : BlockPos.betweenClosed(-14, Y - 1, -4, 14, Y + 12, 20)) {
            boolean wall = at.getY() == Y - 1 || at.getZ() == 20 || at.getX() == -14 || at.getX() == 14;
            level.setBlock(at, (wall ? Blocks.GRAY_CONCRETE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int i = -1; i <= 1; i++) level.addFreshEntity(new ArmorStand(level, 0.5 + i * 3, Y, 10.5));
        sp.getAbilities().flying = true;
        sp.onUpdateAbilities();
        sp.teleportTo(level, 0.5, Y + 0.5, 0.5, 0, 5);
    }

    private static int[] stands() {
        var ids = new ArrayList<Integer>();
        for (Entity e : Minecraft.getInstance().level.entitiesForRendering()) if (e instanceof ArmorStand) ids.add(e.getId());
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void guns() {
        int[] ids = stands();
        Turrets.accept(new LaserTowerBeamPacket(new BlockPos(-8, Y + 3, 9), LaserTowerBeamPacket.STYLE_GROUND, LaserTowerBeamPacket.KIND_FIRE, 15, 0, 0, ids));
        for (int id : ids) WeaponChargeFxClient.play(new WeaponChargeFx.Shot(id, true, 1F, 0x40C8FF));
        var back = new org.joml.Vector3f(0, 0, 1);
        for (int i = -1; i <= 1; i++)
            GunImpactClient.play(new GunImpact.Hit(new Vec3(4 + i * 2.5, Y + 3, 19.9), back, i + 1, 0xFF8A30, -1, false, 2,
                Block.getId(Blocks.GRAY_CONCRETE.defaultBlockState()), -1));
        if (TesuWirelessBeams.CLIENT_HOOK != null)
            TesuWirelessBeams.CLIENT_HOOK.accept(new TesuWirelessBeams.Packet(new BlockPos(-6, Y + 5, 10), false, new long[]{new BlockPos(6, Y + 5, 10).asLong()}));
    }

    private static void suit() {
        FlightLight.landing(MIDDLE.add(-5, -0.95, 0), 1.4F);
        FlightLight.leap(MIDDLE.add(5, -0.95, 0), 1F);
        int me = Minecraft.getInstance().player.getId();
        fx(me, NanoPackets.FX_EMP, MIDDLE, 6, 1, 60, stands());
        fx(me, QuantumPackets.FX_ORDER, MIDDLE.add(2, -0.9, 0), 0, 0, -1, new int[0]);
        fx(me, QuantumPackets.FX_RECALL, MIDDLE.add(-2.5, -0.9, 1), 0, 0, 0, new int[0]);
        fx(me, NanoPackets.FX_GEL_LAND, MIDDLE.add(0, -0.95, -2), 2, 10, 0, new int[0]);
        fx(me, QuantumPackets.FX_BLINK, MIDDLE.add(-6, 0, 3), 6, Y + 1, 12, new int[]{2});
    }

    private static void blades() {
        int me = Minecraft.getInstance().player.getId();
        int[] all = stands();
        int[] ids = new int[all.length + 1];
        ids[0] = me;
        System.arraycopy(all, 0, ids, 1, all.length);
        blade(BladeFxPacket.NANO_CUT, MIDDLE.add(-5, 0, 0), 5, 1.2F, ids);
        blade(BladeFxPacket.QUANTUM_ECHO, MIDDLE, 0, 0, ids);
        blade(BladeFxPacket.SINGULARITY_TIDAL, MIDDLE.add(5, 0, 0), 0, 0, ids);
        blade(BladeFxPacket.SINGULARITY_BURST, MIDDLE.add(5, 1, 3), 3, 0, ids);
    }

    private static void blast() {
        LaserBlastFx.start(0.5, Y + 2, 16, 4);
    }

    private static void fx(int id, byte kind, Vec3 at, float a, float b, float c, int[] targets) {
        if (NanoPackets.FX_HOOK != null)
            NanoPackets.FX_HOOK.accept(new NanoPackets.Fx(id, kind, (float) at.x, (float) at.y, (float) at.z, a, b, c, targets, new float[0]));
    }

    private static void blade(byte kind, Vec3 at, float p1, float p2, int[] ids) {
        if (BladeFxPacket.HOOK != null)
            BladeFxPacket.HOOK.accept(new BladeFxPacket(kind, at.x, at.y, at.z, 0.8F, 0.3F, 0.5F, p1, p2, 0, ids));
    }

    private static void report(String when) {
        var left = new TreeMap<String, Integer>();
        for (String owner : OWNERS) {
            try {
                for (var field : Class.forName("com.miophas.singularity_iteration.common.client." + owner).getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())) continue;
                    field.setAccessible(true);
                    Object value = field.get(null);
                    int size = value instanceof Map<?, ?> m ? m.size() : value instanceof Collection<?> c && !(value instanceof java.util.Set<?>) ? c.size() : 0;
                    // constants (colours, shapes) are the immutable ones
                    if (size > 0 && !value.getClass().getName().contains("Immutable")) left.put(owner + "." + field.getName(), size);
                }
            } catch (ReflectiveOperationException e) {
                LOG.error("[fx_lifetime]", e);
            }
        }
        LOG.info("[fx_lifetime] {}: {} tables with entries {}", when, left.size(), left);
    }
}
