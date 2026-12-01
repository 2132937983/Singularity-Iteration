// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.network;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.menu.producer.ScannerElcMenu;
import com.miophas.singularity_iteration.common.processing.scanner.ScannerDetail;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 0.1.11.260, server to client: the level of a price that the open Scanner shows; only this level, when it changes.
 *
 * @param serial goes up with each level sent; the buttons of the rows name it, so that a late click opens nothing else
 * @param depth  how many levels below the item in the Scanner
 * @param detail empty without an item
 */
public record ScannerDetailPacket(int menu, int serial, int depth, Optional<ScannerDetail> detail) implements CustomPacketPayload {
    public static final Type<ScannerDetailPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "scanner_detail"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ScannerDetailPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ScannerDetailPacket::menu, ByteBufCodecs.VAR_INT, ScannerDetailPacket::serial,
        ByteBufCodecs.VAR_INT, ScannerDetailPacket::depth, ByteBufCodecs.optional(ScannerDetail.CODEC), ScannerDetailPacket::detail,
        ScannerDetailPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ScannerDetailPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof ScannerElcMenu menu && menu.containerId == packet.menu)
                menu.show(packet.serial, packet.depth, packet.detail.orElse(null));
        });
    }
}
