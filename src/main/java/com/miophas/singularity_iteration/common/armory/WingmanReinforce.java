// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.311 (Wingman audit P5): reinforcement. A suit whose "reinforce" switch is on (the console's Armory tab, per suit, off
 * by default) flies in {@link #DELAY} ticks after a Wingman of the same Armory was shot down: the first such suit that is home,
 * not under repair and has armour, at the usual cost and within the cap. It says so ("W5 reinforcing").
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID)
public final class WingmanReinforce {
    private WingmanReinforce() {}

    public static final int DELAY = 60;

    private record Pending(UUID owner, GlobalPos armory, long at) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static MinecraftServer server;

    /** A Wingman of {@code owner} from {@code armory} was shot down: a reserve suit may fly in a moment later. */
    static void schedule(UUID owner, @Nullable GlobalPos armory) {
        if (armory == null || server == null) return;
        PENDING.add(new Pending(owner, armory, server.overworld().getGameTime() + DELAY));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        server = event.getServer();
        if (PENDING.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (p.at > now) continue;
            it.remove();
            ServerPlayer owner = server.getPlayerList().getPlayer(p.owner);
            if (owner != null) reinforce(owner, p.armory);
        }
    }

    /** Sends the first suit of {@code armoryPos} with its switch on that can fly; true when one went. */
    static boolean reinforce(ServerPlayer owner, GlobalPos armoryPos) {
        mio_icif_armory armory = ArmoryRemoteService.armory(owner, armoryPos);
        if (armory == null || WingmanService.count(owner) >= WingmanConfig.maxPerPlayer()) return false;
        WingmanCommandState st = owner.getData(SuitRegistry.WINGMAN_COMMAND);
        WingmanMode mode = st.squadMode >= 0 ? WingmanMode.byId(st.squadMode) : WingmanMode.OFFENSIVE;
        for (int set = 0; set < mio_icif_armory.SETS; set++) {
            if (!armory.reinforce(set) || armory.deployed(set) || !WingmanCommands.hasArmor(armory, set)) continue;
            int before = WingmanService.count(owner);
            WingmanService.deploy(owner, armory, set, mode);
            if (WingmanService.count(owner) <= before) continue;
            for (WingmanEntity w : WingmanService.of(owner))
                if (w.set() == set && armoryPos.equals(w.armory())) { WingmanCallouts.say(w, WingmanCallouts.Kind.REINFORCE); break; }
            owner.displayClientMessage(Component.translatable("message.mio_icif.wingman.reinforced", "W" + (set + 1)), true);
            owner.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
            st.syncTimer = 100;
            return true;
        }
        return false;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
        server = null;
    }
}
