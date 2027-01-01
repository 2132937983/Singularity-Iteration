// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket.Goods;
import com.miophas.singularity_iteration.common.machine.MachineVitalsPacket;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.456: what the server said last about each machine near the player. Picture, smoke and sound all read it here, so none of them
 * can say something else than the others. The server says a thing once; it stays until the world goes.
 */
public final class ClientVitals {
    private ClientVitals() {}

    private static final Long2IntOpenHashMap TABLE = ClientState.perLevel(new Long2IntOpenHashMap());
    private static final Long2ObjectOpenHashMap<Goods> GOODS = ClientState.perLevel(new Long2ObjectOpenHashMap<>());
    private static final MachineVitals NOW = new MachineVitals();

    /** Called when the client starts: from then on the packets arrive here. */
    public static void listen() {
        MachineVitalsPacket.receiver = ClientVitals::receive;
        MachineGoodsPacket.receiver = ClientVitals::receiveGoods;
    }

    private static void receiveGoods(MachineGoodsPacket packet) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) for (Goods g : packet.goods()) GOODS.put(g.place(), new Goods(g.place(), g.piece(), g.product(), g.fluid(), g.ticks(), g.done(), g.last(), level.getGameTime()));
    }

    /** What lies in the window of the machine at this place; null when the server said nothing about it. */
    @Nullable
    static Goods goods(long at) { return GOODS.get(at); }

    private static void receive(MachineVitalsPacket packet) {
        for (int i = 0; i < packet.positions().length; i++) {
            TABLE.put(packet.positions()[i], packet.vitals()[i]);
            if (NOW.unpack(packet.vitals()[i]).status() != MachineStatus.RUNNING) GOODS.remove(packet.positions()[i]);   // the next one here may be another machine
            Acoustics.vitals(packet.positions()[i], packet.vitals()[i]);
        }
    }

    /** False when the server said nothing about this place. */
    public static boolean read(long at, MachineVitals into) {
        if (!TABLE.containsKey(at)) return false;
        into.unpack(TABLE.get(at));
        return true;
    }

    /** The same, and for what the server does not speak of (it is too far away, or the server is older) what the client sees itself. */
    public static MachineVitals read(BlockEntity machine, MachineVitals into) {
        boolean known = read(machine.getBlockPos().asLong(), into);
        if (!known || into.status() == MachineStatus.OFF && Acoustics.runs(machine)) {
            float level = known ? into.level() : -1;
            into.clear().running(Acoustics.runs(machine)).level(level < 0 ? Double.NaN : level);
        }
        return into;
    }
}
