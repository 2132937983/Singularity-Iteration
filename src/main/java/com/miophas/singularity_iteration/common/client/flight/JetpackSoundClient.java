// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.flight;

import com.miophas.singularity_iteration.common.client.acoustics.game.Fleet;
import com.miophas.singularity_iteration.common.client.acoustics.model.Craft;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.common.flight.JetpackThrustSync;
import com.miophas.singularity_iteration.core.api.item.IJetpackItem;
import com.miophas.singularity_iteration.core.prefab.flight.JetpackFlightController;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * <p><b>EN:</b> What the thruster packs of the players do, for the ear and for the effects. The own pack is read from the flight
 * controller without network delay ({@link JetpackFlightController#lastThrust}), the packs of others from
 * {@link com.miophas.singularity_iteration.common.flight.JetpackThrustPacket}. A gap in the thrust shorter than {@link #HOLD_TICKS} only
 * idles the pack. 0.1.11.451: the sound itself is made by {@link Fleet} from this report.
 * <p><b>ZH:</b> 玩家推进器正在做什么，供声音与特效使用。自己的推进器直接读飞行控制器，没有网络延迟；他人的来自 JetpackThrustPacket。
 * 推力空档短于 HOLD_TICKS 时只降到怠速。0.1.11.451：声音由 {@link Fleet} 按这份报告生成。
 * <p><b>JA:</b> プレイヤーのスラスターの状態（音と効果のため）。自分のものは飛行制御から通信遅延なしに読み、他人のものは JetpackThrustPacket による。
 * HOLD_TICKS より短い推力の切れ目ではアイドルに下がるだけ。0.1.11.451：音はこの報告から {@link Fleet} が作る。
 */
@OnlyIn(Dist.CLIENT)
public final class JetpackSoundClient {
    /** EN: Thrust gap that keeps the pack running. ZH: 保持推进器运行的推力空档。JA: 作動を保つ推力の切れ目。 */
    public static final int HOLD_TICKS = 8;

    /** EN: Remote thrust states by entity id (packed, see JetpackThrustSync#pack). ZH: 按实体 ID 的远程推力状态。JA: エンティティ ID ごとのリモート推力状態。 */
    private static final Map<Integer, Integer> REMOTE = ClientState.perLevel(new HashMap<>());
    /** EN: The last thrust of each flier. ZH: 每位飞行者最近一次推力。JA: 飛行者ごとの最後の推力。 */
    private static final Map<Integer, Last> LAST = ClientState.perLevel(new HashMap<>());
    private record Last(long tick, String profile) {}
    private static final Set<String> KNOWN = Set.of(IJetpackItem.THRUSTER_ELECTRIC, IJetpackItem.THRUSTER_ADVANCED, IJetpackItem.THRUSTER_IONIC, IJetpackItem.THRUSTER_ELECTROMAGNETIC);

    private JetpackSoundClient() {}

    /**
     * 0.1.10.31: jetpack thrust of a player now, 0..1 (0 when it does not fly on a jetpack), for the thruster effects: the own
     * player from its local thrust (continuous), another player from the relayed state (three levels, as the sound uses them).
     */
    public static float throttle(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || player == null) return 0F;
        if (player == mc.player) {
            var thrust = JetpackFlightController.lastThrust(player);
            return thrust == null || mc.level.getGameTime() - thrust.tick() > JetpackThrustSync.GRACE_TICKS ? 0F : thrust.throttle();
        }
        Integer state = REMOTE.get(player.getId());
        if (state == null) return 0F;
        return switch (state & 15) { case 1 -> 0.35F; case 2 -> 0.6F; default -> 1.0F; };
    }

    /** EN: Packet handler entry (client main thread). ZH: 数据包处理入口（客户端主线程）。JA: パケット処理の入口（クライアントのメインスレッド）。 */
    public static void remoteState(int entityId, int state) {
        if (state == 0) REMOTE.remove(entityId);
        else REMOTE.put(entityId, state);
    }

    /** EN: One report per tick. ZH: 每 tick 报告一次。JA: 毎 tick 1 回の報告。 */
    public static void report(Minecraft mc, Fleet.Roll roll) {
        long now = mc.level.getGameTime();
        for (Player p : mc.level.players()) {
            int state = p == mc.player ? JetpackThrustSync.pack(JetpackFlightController.lastThrust(p), now) : REMOTE.getOrDefault(p.getId(), 0);
            if (state != 0) LAST.put(p.getId(), new Last(now, JetpackThrustSync.profile(state >> 4)));
            Last last = LAST.get(p.getId());
            if (last == null) continue;
            if (now - last.tick > HOLD_TICKS || !p.isAlive() || Flyers.inManeuver(p)) { LAST.remove(p.getId()); continue; }
            if (p.distanceToSqr(Fleet.listener(mc)) > Fleet.RANGE * Fleet.RANGE) continue;
            Craft craft = roll.craft(p, 0, "jetpack_" + (KNOWN.contains(last.profile) ? last.profile : IJetpackItem.THRUSTER_ELECTRIC), 0.8, SoundSource.PLAYERS, FcsClientConfig.jetpackVolume());
            if (craft == null) continue;
            craft.cues = FcsClientConfig.jetpackCues();
            craft.thrust = state == 0 ? 0 : throttle(p);
        }
    }
}
