package com.miophas.singularity_iteration.core.api.network;

import com.miophas.singularity_iteration.core.api.network.INetworkDataProvider;

import java.util.List;

/**
 * Network data provider interface.
 * <p>
 * Equivalent to {@code INetworkDataProvider} in IC2 1.12.2.
 * A block entity that implements this interface declares which fields need network sync.
 *
 * <p><b>EN:</b> Deprecated in 0.1.11.369. SI never sends the packets that call this interface, and the API has no sender, so an implementation is never called.
 * <p><b>ZH:</b> 0.1.11.369 起废弃。奇点迭代从不发送会调用本接口的数据包，API 也没有发送入口，所以实现了也不会被调用。
 * <p><b>JA:</b> 0.1.11.369 で非推奨。SI はこのインターフェースを呼ぶパケットを送らず、API にも送信手段がないため、実装しても呼ばれません。
 *
 * @deprecated Never called. For block entity data use the menu's data slots or your own {@code CustomPacketPayload}; for renderer state use {@code getUpdateTag}. It stays until the next API major version.
 */
@Deprecated(since = "0.1.11.369", forRemoval = true)
public interface INetworkDataProvider {

    /**
     * Gets the names of the fields to sync.
     * <p>
     * The mod sends these fields to the client automatically when the block entity loads.
     * When the server changes a field, {@code TileEntityFieldUpdatePacket} sends the update.
     *
     * @return the names of the fields to sync
     */
    List<String> getNetworkedFields();
}
