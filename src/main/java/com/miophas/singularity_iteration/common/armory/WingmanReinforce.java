// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitRegistry;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.311 (Wingman audit P5): reinforcement. A suit whose "reinforce" switch is on (the console's Armory tab, per suit, off
 * by default) flies in {@link #DELAY} ticks after a Wingman of the same Armory was shot down: the first such suit that is home,
 * not under repair and has armour, at the usual cost and within the cap. It says so ("W5 reinforcing"). 0.1.11.450: when none can go
 * yet, the first that can goes later ({@link WingmanDispatch} keeps the order for two minutes); one also comes for a Wingman that
 * flies home because it is worn, broken or out of power, and the readiest goes, not the first.
 */
public final class WingmanReinforce {
    private WingmanReinforce() {}

    public static final int DELAY = 60;

    enum Answer { SENT, LATER, NO }

    /** A Wingman of {@code owner} from {@code armory} was shot down, or has to go home: a reserve suit may fly in a moment later. */
    static void schedule(UUID owner, @Nullable GlobalPos armory) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (armory != null && server != null) WingmanDispatch.fill(server, owner, armory);
    }

    /**
     * Sends the first suit of {@code armoryPos} with its switch on that can fly; true when one went. 0.1.11.321: when a suit
     * has Fill on and none could fly, the owner is told why (it failed without a word before).
     */
    static boolean reinforce(ServerPlayer owner, GlobalPos armoryPos) { return fill(owner, armoryPos, true) == Answer.SENT; }

    /** As above; {@code tell}: say why not. */
    static Answer fill(ServerPlayer owner, GlobalPos armoryPos, boolean tell) {
        mio_icif_armory armory = ArmoryRemoteService.armory(owner, armoryPos);
        if (armory == null) return Answer.LATER;   // not loaded yet (or not the owner's any more): no Fill switch can be read
        boolean anyOn = false;
        for (int set = 0; set < mio_icif_armory.SETS; set++) anyOn |= armory.reinforce(set);
        if (!anyOn) return Answer.NO;
        // 0.1.11.450: the place of one that is still on its way home is free in a moment
        if (WingmanService.count(owner) >= WingmanConfig.maxPerPlayer() && WingmanService.of(owner).stream().anyMatch(w -> w.state() == WingmanEntity.RETURNING)) return Answer.LATER;
        if (WingmanService.count(owner) >= WingmanConfig.maxPerPlayer()) return tell(owner, tell, "fill_failed", Component.translatable("message.mio_icif.wingman.fill_failed.full"), Answer.NO);
        WingmanCommandState st = owner.getData(SuitRegistry.WINGMAN_COMMAND);
        Component why = null;
        for (int set : WingmanDispatch.rows(armory)) {
            if (!armory.reinforce(set) || armory.deployed(set) || !WingmanCommands.hasArmor(armory, set)) continue;
            if (WingmanDispatch.charge(armory, set) < WingmanDispatch.CHARGED) {
                if (why == null) why = Component.translatable("message.mio_icif.wingman.fill_waits.charge", armory.setName(set));
                continue;
            }
            int before = WingmanService.count(owner);
            boolean near = WingmanService.near(owner, armory, set);
            Component refused = near ? null : WingmanService.refused(owner, armory, set);
            Component said = near ? WingmanService.deploy(owner, armory, set, WingmanMode.AUTO) : refused != null ? refused : WingmanDispatch.call(owner, armory, set, true);
            if (WingmanService.count(owner) <= before) { if (why == null) why = said; continue; }
            for (WingmanEntity w : WingmanService.of(owner))
                if (w.set() == set && armoryPos.equals(w.armory())) { WingmanCallouts.say(w, WingmanCallouts.Kind.REINFORCE); break; }
            owner.displayClientMessage(near ? Component.translatable("message.mio_icif.wingman.reinforced", "W" + (set + 1)) : said, true);
            owner.playNotifySound(mio_icif_sounds.ORDER_ACK.get(), SoundSource.PLAYERS, 0.8F, 1.3F);
            st.syncTimer = 100;
            return Answer.SENT;
        }
        return why != null ? tell(owner, tell, "fill_waits", why, Answer.LATER)
            : tell(owner, tell, "fill_failed", Component.translatable("message.mio_icif.wingman.fill_failed.none"), Answer.NO);
    }

    private static Answer tell(ServerPlayer owner, boolean tell, String key, Component why, Answer answer) {
        if (tell) owner.displayClientMessage(Component.translatable("message.mio_icif.wingman." + key, why), false);
        return answer;
    }
}
