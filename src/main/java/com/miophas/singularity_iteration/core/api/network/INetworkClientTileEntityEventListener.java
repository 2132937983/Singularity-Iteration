package com.miophas.singularity_iteration.core.api.network;

import net.minecraft.world.entity.player.Player;

/**
 * Listener interface for block entity network events (client side).
 * <p>
 * Equivalent to {@code INetworkClientTileEntityEventListener} in IC2 1.12.2.
 * A block entity that implements this interface receives network events on the client.
 *
 * <p><b>EN:</b> Deprecated in 0.1.11.369. SI never sends the packets that call this interface, and the API has no sender, so an implementation is never called.
 * <p><b>ZH:</b> 0.1.11.369 起废弃。奇点迭代从不发送会调用本接口的数据包，API 也没有发送入口，所以实现了也不会被调用。
 * <p><b>JA:</b> 0.1.11.369 で非推奨。SI はこのインターフェースを呼ぶパケットを送らず、API にも送信手段がないため、実装しても呼ばれません。
 *
 * @deprecated Never called. For block entity data use the menu's data slots or your own {@code CustomPacketPayload}; for renderer state use {@code getUpdateTag}. It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.369", forRemoval = true)
public interface INetworkClientTileEntityEventListener {

    /**
     * Called when the client receives a network event for this block entity.
     *
     * @param player the player that caused the event (can be null)
     * @param eventId the event ID
     */
    void onNetworkEvent(Player player, int eventId);
}
