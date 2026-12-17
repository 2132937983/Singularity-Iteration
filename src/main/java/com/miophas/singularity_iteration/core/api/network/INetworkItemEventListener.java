package com.miophas.singularity_iteration.core.api.network;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;

/**
 * Interface to listen for item network events.
 * <p>
 * This is the equivalent of {@code INetworkItemEventListener} in IC2 for 1.12.2.
 * An item that implements this interface can run client logic when a network event arrives.
 *
 * <p><b>EN:</b> Deprecated in 0.1.11.369. SI never sends the packets that call this interface, and the API has no sender, so an implementation is never called.
 * <p><b>ZH:</b> 0.1.11.369 起废弃。奇点迭代从不发送会调用本接口的数据包，API 也没有发送入口，所以实现了也不会被调用。
 * <p><b>JA:</b> 0.1.11.369 で非推奨。SI はこのインターフェースを呼ぶパケットを送らず、API にも送信手段がないため、実装しても呼ばれません。
 *
 * @deprecated Never called. For block entity data use the menu's data slots or your own {@code CustomPacketPayload}; for renderer state use {@code getUpdateTag}. It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.369", forRemoval = true)
public interface INetworkItemEventListener {

    /**
     * Called when the item receives a network event.
     * <p>
     * This method runs on the client side. It handles item events that the server sends.
     *
     * @param stack the item stack
     * @param player the player that receives the event
     * @param eventId the event ID
     */
    void onNetworkEvent(ItemStack stack, Player player, int eventId);
}
