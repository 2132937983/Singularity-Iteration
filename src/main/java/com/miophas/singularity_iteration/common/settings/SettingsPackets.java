package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Outcome;
import com.miophas.singularity_iteration.common.util.AnswerSound;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** 0.1.11.446: the messages of the settings card and of the settings keys in a machine window. */
public final class SettingsPackets {
    private SettingsPackets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Look.TYPE, Look.CODEC, SettingsPackets::look);
        registrar.playToClient(Seen.TYPE, Seen.CODEC, SettingsPackets::seen);
        registrar.playToServer(Press.TYPE, Press.CODEC, SettingsPackets::press);
        registrar.playToClient(Note.TYPE, Note.CODEC, SettingsPackets::note);
        registrar.playToServer(Edit.TYPE, Edit.CODEC, SettingsPackets::edit);
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, name));
    }

    /** C2S: what would the card in the hand do to the machine at {@code pos}? */
    public record Look(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Look> TYPE = SettingsPackets.type("settings_look");
        public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Look::pos, Look::new);
        @Override public Type<Look> type() { return TYPE; }
    }

    /** S2C: the answer. {@code differing} of {@code machines} would change; {@code from} is the name of the record. */
    public record Seen(BlockPos pos, Component from, List<Outcome> lines, int machines, int differing) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = SettingsPackets.type("settings_seen");
        public static final StreamCodec<RegistryFriendlyByteBuf, Seen> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Seen::pos,
            ComponentSerialization.TRUSTED_STREAM_CODEC, Seen::from, Outcome.CODEC.apply(ByteBufCodecs.list(SettingsRecord.MAX_LINES)), Seen::lines,
            ByteBufCodecs.VAR_INT, Seen::machines, ByteBufCodecs.VAR_INT, Seen::differing, Seen::new);
        @Override public Type<Seen> type() { return TYPE; }
    }

    /** C2S: a key ({@link SettingsService.Key}) in the open machine window. */
    public record Press(int key) implements CustomPacketPayload {
        public static final Type<Press> TYPE = SettingsPackets.type("settings_press");
        public static final StreamCodec<RegistryFriendlyByteBuf, Press> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Press::key, Press::new);
        @Override public Type<Press> type() { return TYPE; }
    }

    /** S2C: what became of a key, for the open window or card. */
    public record Note(Component text, boolean good) implements CustomPacketPayload {
        public static final Type<Note> TYPE = SettingsPackets.type("settings_note");
        public static final StreamCodec<RegistryFriendlyByteBuf, Note> CODEC =
            StreamCodec.composite(ComponentSerialization.TRUSTED_STREAM_CODEC, Note::text, ByteBufCodecs.BOOL, Note::good, Note::new);
        @Override public Type<Note> type() { return TYPE; }
    }

    /** What the card screen changes. */
    public enum Change { CHOOSE, NAME, REMOVE, LINE, REACH, UNDO }

    /** C2S: a change of the card in {@code offhand} or the main hand. {@code index} is a record (or a reach), {@code line} a line of it. */
    public record Edit(boolean offhand, int change, int index, int line, String text) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = SettingsPackets.type("settings_edit");
        public static final StreamCodec<RegistryFriendlyByteBuf, Edit> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Edit::offhand,
            ByteBufCodecs.VAR_INT, Edit::change, ByteBufCodecs.VAR_INT, Edit::index, ByteBufCodecs.VAR_INT, Edit::line,
            ByteBufCodecs.stringUtf8(SettingsRecord.MAX_NAME), Edit::text, Edit::new);
        @Override public Type<Edit> type() { return TYPE; }
    }

    private static void look(Look packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !PacketRateLimit.allow(player, PacketRateLimit.SETTINGS_LOOK)) return;
        ItemStack card = player.getMainHandItem().getItem() instanceof SettingsCardItem ? player.getMainHandItem() : player.getOffhandItem();
        if (!(card.getItem() instanceof SettingsCardItem) || !player.canInteractWithBlock(packet.pos, 1)) return;
        StatefulBlockEntity machine = SettingsService.machine(player.level(), packet.pos);
        SettingsService.Glance glance = machine == null ? null : SettingsService.glance(player, machine, card);
        if (glance != null) PacketDistributor.sendToPlayer(player, new Seen(packet.pos, glance.from(), glance.lines(), glance.machines(), glance.differing()));
    }

    private static void press(Press packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !PacketRateLimit.allow(player, PacketRateLimit.SETTINGS)) return;
        SettingsService.Key[] keys = SettingsService.Key.values();
        if (packet.key < 0 || packet.key >= keys.length) return;
        SettingsService.Said said = SettingsService.key(player, keys[packet.key]);
        if (said != null) answer(player, said, keys[packet.key] == SettingsService.Key.UNDO);
    }

    /** 0.1.11.451: the settings were copied, pasted or put back, or not all of them were: said and heard. */
    private static void answer(ServerPlayer player, SettingsService.Said said, boolean undo) {
        PacketDistributor.sendToPlayer(player, new Note(said.text(), said.good()));
        AnswerSound.play(player, !said.good() ? mio_icif_sounds.DATA_FAILED : undo ? mio_icif_sounds.UI_RESET : mio_icif_sounds.DATA_COMPLETE);
    }

    private static void edit(Edit packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !PacketRateLimit.allow(player, PacketRateLimit.SETTINGS)) return;
        Change[] changes = Change.values();
        ItemStack stack = player.getItemInHand(packet.offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (packet.change < 0 || packet.change >= changes.length || !(stack.getItem() instanceof SettingsCardItem) || player.isSpectator()) return;
        if (changes[packet.change] == Change.UNDO) {
            answer(player, SettingsService.undo(player, null), true);
            return;
        }
        SettingsCardItem.write(stack, changed(SettingsCardItem.read(stack), changes[packet.change], packet.index, packet.line, packet.text));
    }

    /** The card after a change; the screen shows this at once, the server does it again. */
    public static SettingsCard changed(SettingsCard card, Change change, int index, int line, String text) {
        boolean known = index >= 0 && index < card.records().size();
        return switch (change) {
            case CHOOSE -> known || index == SettingsCard.FACTORY ? card.choosing(index) : card;
            case NAME -> known ? card.replaced(index, card.records().get(index).named(StringUtil.filterText(text))) : card;
            case REMOVE -> card.removed(index);
            case LINE -> known ? card.replaced(index, card.records().get(index).toggled(line)) : card;
            case REACH -> card.reaching(index);
            case UNDO -> card;
        };
    }

    // ---- client: the newest answers, read by the HUD and the windows ----

    private static Seen lastSeen;
    private static Note lastNote;
    private static long seenAt, noteAt;

    private static void seen(Seen packet, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        lastSeen = packet;
        seenAt = System.currentTimeMillis();
    }

    private static void note(Note packet, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        lastNote = packet;
        noteAt = System.currentTimeMillis();
    }

    /** Client: the answer for {@code pos}, not older than {@code ms}. */
    public static Seen seen(BlockPos pos, long ms) { return lastSeen != null && lastSeen.pos.equals(pos) && System.currentTimeMillis() - seenAt <= ms ? lastSeen : null; }

    /** Client: what became of the last key, not older than {@code ms}. */
    public static Note note(long ms) { return lastNote != null && System.currentTimeMillis() - noteAt <= ms ? lastNote : null; }

    /** Client: the world is gone, or the window is another one. */
    public static void forget() { lastSeen = null; lastNote = null; }
}
