package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: an action in the open Armory block menu ({@code ArmoryScreen}).
 *
 * <p>When: the Armory screen sends one packet per button click or per rename.
 *
 * <p>Fields (client values, not trusted):
 * <ul>
 *   <li>{@code containerId}: id of the menu that the client has open.</li>
 *   <li>{@code action}: one of the action ids below. The codec sends one unsigned byte, 0..255. The handler ignores
 *       other values.</li>
 *   <li>{@code index}: suit set index for the actions on a suit, the slot (and unit) for the module actions, the mode for
 *       {@link #AUTOMATION}. {@code UNBIND} ignores it.</li>
 *   <li>{@code text}: new set name for {@code RENAME}, at most 64 characters on the wire. Other
 *       actions ignore it.</li>
 * </ul>
 *
 * <p>Trust boundary: the handler acts only when the sender's open menu has the same
 * {@code containerId}, is an {@code ArmoryMenu}, and {@code stillValid} accepts the sender.
 * {@code stillValid} checks that the Armory block entity is still in place, that the player is
 * alive and within 8 blocks of it or of its hangar, and that the player has access (owner, unowned Armory, or
 * operator). {@code PacketRateLimit.ARMORY_MENU} bounds how many are taken. The Armory methods then check
 * the owner and the ranges:
 * <ul>
 *   <li>{@code summon}, {@code SORTIE}, {@code RECALL}, {@code TAKE_IN}, {@code FIRST}, {@code REINFORCE}: owner only, set index in range;
 *       the first two only when the Armory is not busy.</li>
 *   <li>{@code rename}: owner or operator, set index in range. It strips the name and cuts it to
 *       {@code NAME_LENGTH} (16) characters.</li>
 *   <li>{@code unbind} and {@code cycleAutomation}: owner or operator (permission level 2).</li>
 * </ul>
 *
 * <p>Threading: the handler runs on the server thread (default handler thread).
 * {@code enqueueWork} runs the task at once on that thread.
 *
 * <p>Missing channel: the client screen is part of this mod, so the server has the channel.
 */
public record ArmoryActionPacket(int containerId, int action, int index, String text) implements CustomPacketPayload {
    /** Action ids. Each id fits in one unsigned byte. */
    public static final int SUMMON = 0, RENAME = 1, UNBIND = 2, AUTOMATION = 3,
        MOD_INSTALL = 4, MOD_REMOVE_UNIT = 5, MOD_REMOVE_CORE = 6;
    /** 0.1.11.445: suit {@code index} flies as a Wingman, comes back from its sortie, takes the suit the player wears, is serviced first, takes the place of a lost one. */
    public static final int SORTIE = 7, RECALL = 8, TAKE_IN = 9, FIRST = 10, REINFORCE = 11;

    public static final Type<ArmoryActionPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "armory_action"));

    public static final StreamCodec<FriendlyByteBuf, ArmoryActionPacket> CODEC = StreamCodec.of(
        (buf, p) -> { buf.writeVarInt(p.containerId); buf.writeByte(p.action); buf.writeVarInt(p.index); buf.writeUtf(p.text, 64); },
        buf -> new ArmoryActionPacket(buf.readVarInt(), buf.readUnsignedByte(), buf.readVarInt(), buf.readUtf(64)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Server handler. See the class Javadoc for the checks. */
    public static void handle(ArmoryActionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            // The menu must be the one that the client names, and it must still be valid for the sender.
            var open = player.containerMenu;
            if (open == null || open.containerId != packet.containerId || !open.stillValid(player)) return;
            if (open instanceof ArmoryMenu menu && menu.blockEntity instanceof mio_icif_armory armory) {
                if (!PacketRateLimit.allow(player, PacketRateLimit.ARMORY_MENU)) return;      // 0.1.11.445
                switch (packet.action) {
                    case SUMMON -> player.displayClientMessage(armory.summon(player, packet.index).message(), true);
                    case RENAME -> armory.rename(player, packet.index, packet.text);
                    case UNBIND -> {
                        // Show the message and close the menu only when the unbind took place
                        // (0.1.7.36: before, a player without the right also saw "unbound").
                        // 0.1.11.307 (audit S4): not while suits fly as Wingmen (their gear comes home to this owner)
                        if (armory.deployedMask() != 0) {
                            player.displayClientMessage(Component.translatable("message.mio_icif.armory.unbind_out"), true);
                        } else if (armory.isBusy()) {      // 0.1.11.445: nor while pieces are in the air
                            player.displayClientMessage(Component.translatable("message.mio_icif.armory.busy"), true);
                        } else if (armory.unbind(player)) {
                            player.displayClientMessage(Component.translatable("message.mio_icif.armory.unbound"), true);
                            player.closeContainer();
                        }
                    }
                    case AUTOMATION -> {
                        // 0.1.11.314: index 1..3 picks a mode (the screen's three buttons); 0 steps to the next as before
                        if (packet.index > 0) armory.setAutomation(player, packet.index - 1);
                        else armory.cycleAutomation(player);
                    }
                    case MOD_INSTALL -> {
                        Component msg = armory.installMod(player, packet.index);
                        if (msg != null) player.displayClientMessage(msg, true);
                    }
                    case MOD_REMOVE_UNIT -> armory.removeModUnit(player, packet.index >>> 8, packet.index & 0xFF);
                    case MOD_REMOVE_CORE -> armory.removeModCore(player, packet.index);
                    case SORTIE -> player.displayClientMessage(WingmanService.deploy(player, armory, packet.index, WingmanMode.AUTO), true);
                    case RECALL -> player.displayClientMessage(armory.isOwner(player) ? WingmanService.recallSuit(player, armory, packet.index)
                        : Component.translatable("message.mio_icif.armory.not_owner"), true);
                    case TAKE_IN -> {
                        int set = packet.index;
                        player.displayClientMessage(set < 0 || set >= mio_icif_armory.SETS ? Component.translatable("message.mio_icif.armory.failed")
                            : armory.deployed(set) ? Component.translatable("message.mio_icif.hangar.out", armory.setName(set))
                            : ArmoryRemoteService.returnSuit(player, armory, set), true);
                    }
                    case FIRST -> armory.toggleServiceFirst(player, packet.index);
                    case REINFORCE -> armory.toggleReinforce(player, packet.index);
                    default -> { }
                }
            }
        });
    }
}
