// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_entity;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 0.1.11.451: the rush of what flies past the ear. The recording swells before it bursts, thus it starts that much ahead of the
 * moment in which the body will be nearest; what will miss by far, comes slowly or stops short makes none.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class PassBy {
    private PassBy() {}

    /** Ticks from the start of the recording to its loudest moment. */
    private static final double WINGMAN_SWELL = 9.6, ROCKET_SWELL = 6;
    /** Blocks by which it may miss, the least speed towards the ear in blocks per tick, and ticks until the same body may do it again. */
    private static final double MISS = 7, SLOWEST = 0.75;
    private static final int AGAIN = 60;

    private static final Int2IntOpenHashMap LAST = ClientState.perLevel(new Int2IntOpenHashMap());

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (mc.player.tickCount % 200 == 0) LAST.keySet().removeIf((int id) -> mc.level.getEntity(id) == null);
        AABB near = mc.player.getBoundingBox().inflate(48);
        for (mio_icif_rocket_entity rocket : mc.level.getEntitiesOfClass(mio_icif_rocket_entity.class, near)) pass(mc, rocket, mio_icif_sounds.WEAPON_ROCKET_PASS.get(), ROCKET_SWELL, SoundSource.PLAYERS, 1);
        if (!FcsClientConfig.wingmanEngineSound()) return;
        float option = FcsClientConfig.wingmanEngineVolume();
        for (WingmanEntity w : mc.level.getEntitiesOfClass(WingmanEntity.class, near))
            if (!w.landed() && !w.onFoot() && !w.anim.dead()) pass(mc, w, mio_icif_sounds.WINGMAN_PASS.get(), WINGMAN_SWELL, SoundSource.NEUTRAL, option);
        for (Player p : mc.level.players())
            if (p != mc.player && Flyers.inManeuver(p)) pass(mc, p, mio_icif_sounds.WINGMAN_PASS.get(), WINGMAN_SWELL, SoundSource.PLAYERS, 1);
    }

    private static void pass(Minecraft mc, Entity body, SoundEvent sound, double swell, SoundSource source, float volume) {
        int now = mc.player.tickCount;
        if (now - LAST.getOrDefault(body.getId(), -AGAIN) < AGAIN && now >= LAST.get(body.getId())) return;
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition(), to = body.getBoundingBox().getCenter().subtract(ear);
        Vec3 v = new Vec3(body.getX() - body.xo, body.getY() - body.yo, body.getZ() - body.zo)
            .subtract(mc.player.getX() - mc.player.xo, mc.player.getY() - mc.player.yo, mc.player.getZ() - mc.player.zo);
        double nearest = nearest(to, v), speed = v.length();
        if (speed < SLOWEST || speed > 12 || nearest > swell || nearest < swell * 0.35) return;
        Vec3 at = to.add(v.scale(nearest));
        if (at.lengthSqr() > MISS * MISS) return;
        LAST.put(body.getId(), now);
        at = at.add(ear);
        mc.level.playLocalSound(at.x, at.y, at.z, sound, source, volume * Mth.clamp((float) speed / 1.6F, 0.45F, 1), 0.96F + mc.level.random.nextFloat() * 0.08F, false);
    }

    /** Ticks until what is at {@code to} and moves at {@code v} is nearest; negative when it goes away. */
    static double nearest(Vec3 to, Vec3 v) { return v.lengthSqr() < 1.0E-6 ? -1 : -to.dot(v) / v.lengthSqr(); }
}
