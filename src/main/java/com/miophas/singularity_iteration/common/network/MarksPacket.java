package com.miophas.singularity_iteration.common.network;

import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S: sets marks (slots that keep a picture of an item: a filter, a pattern) of the open menu, from its slot {@code first} on.
 * A click on a mark goes the way of every click; this is for the recipe viewers, where an item is dragged from the list or a
 * whole recipe is sent.
 */
public record MarksPacket(int menu, int first, List<ItemStack> stacks) implements CustomPacketPayload {

    private static final int MOST = 64;

    public static final Type<MarksPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("mio_icif", "marks"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarksPacket> CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, MarksPacket::menu, ByteBufCodecs.VAR_INT, MarksPacket::first,
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), MarksPacket::stacks, MarksPacket::new);

    @Override public Type<MarksPacket> type() { return TYPE; }

    /** Client: sets them here at once and tells the server. */
    public static void send(AbstractContainerMenu menu, int first, List<ItemStack> stacks) {
        set(menu, first, stacks);
        PacketDistributor.sendToServer(new MarksPacket(menu.containerId, first, stacks));
    }

    public static void handle(MarksPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) packet.apply(player);
        });
    }

    /** Server: as a click, only in the menu that the player has open and may use. */
    public void apply(ServerPlayer player) {
        AbstractContainerMenu open = player.containerMenu;
        if (open.containerId == menu && !player.isSpectator() && open.stillValid(player)) set(open, first, stacks);
    }

    private static void set(AbstractContainerMenu menu, int first, List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++)
            if (first >= 0 && first + i < menu.slots.size() && menu.getSlot(first + i) instanceof PhantomSlot mark) mark.set(stacks.get(i).copyWithCount(1));
    }
}
