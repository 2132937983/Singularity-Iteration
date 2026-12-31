// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.util.PacketLimits;
import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Payloads of the quantum command (0.1.10.2).
 *
 * <table>
 *   <caption>Command payloads</caption>
 *   <tr><th>Payload</th><th>Direction</th><th>Purpose</th></tr>
 *   <tr><td>{@link Command}</td><td>client to server</td><td>one order of the command wheel or the holo table (rate limited, every field checked)</td></tr>
 *   <tr><td>{@link Squad}</td><td>server to client</td><td>the owner's Wingmen, their orders and the command settings (the owner only, every 10 ticks while the command link works)</td></tr>
 * </table>
 */
public final class WingmanCommandPackets {
    private WingmanCommandPackets() {}

    /** The place of "all Wingmen" among the chips of a screen; an order to all of them names none ({@link Command}). */
    public static final UUID ALL = new UUID(0L, 0L);

    /** Client hook (set by the client set-up; null on a dedicated server). */
    public static volatile Consumer<Squad> SQUAD_HOOK;

    /** Command rate: a wheel or table click, about 5 per second at most. */
    public static final PacketRateLimit.Bucket BUCKET = new PacketRateLimit.Bucket("wingman_command", 8, 4);

    /**
     * Client to server. {@code action}: one of the {@code WingmanCommands.A_*} codes; {@code units}: the Wingmen it is for
     * (0.1.11.445: any number of them), none for all; {@code arg}: a WingmanMode ordinal (MODE), on/off (DATALINK), 1 = "where each
     * Wingman is" (HOLD); {@code x, y, z}: the order point; {@code target}: the entity id of the enemy or the friend.
     * Client values, not trusted: the server checks the owner, the dimension, the world bounds and the target.
     */
    public record Command(byte action, List<UUID> units, byte arg, double x, double y, double z, int target) implements CustomPacketPayload {
        public static final Type<Command> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_command"));
        public static final StreamCodec<FriendlyByteBuf, Command> CODEC = StreamCodec.of((b, p) -> {
            b.writeByte(p.action);
            int n = PacketLimits.writeCount(b, p.units.size(), Squad.MAX_UNITS);
            for (int i = 0; i < n; i++) b.writeUUID(p.units.get(i));
            b.writeByte(p.arg);
            b.writeDouble(p.x); b.writeDouble(p.y); b.writeDouble(p.z); b.writeVarInt(p.target + 1);
        }, b -> {
            byte action = b.readByte();
            int n = PacketLimits.readCount(b, Squad.MAX_UNITS, "command unit");
            List<UUID> units = new ArrayList<>(n);
            for (int i = 0; i < n; i++) units.add(b.readUUID());
            return new Command(action, units, b.readByte(), b.readDouble(), b.readDouble(), b.readDouble(), b.readVarInt() - 1);
        });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * One Wingman in the squad view. {@code entityId}: -1 when it is not in the owner's dimension or
     * not loaded; {@code where}: 0 with the owner, 1 in another dimension, 2 in an unloaded chunk
     * (roster); {@code order}: a {@link WingmanOrder} ordinal; {@code ox, oy, oz}: the order point;
     * {@code focus}: the entity id of the focus or of the friend it protects, or -1; {@code health}, {@code energy}: 0..1 (energy -1
     * without electric pieces); {@code x, y, z}: the position (the last known one when unloaded); {@code endurance} (0.1.11.41): seconds of upkeep the suit and
     * the reserve pay for, -1 for free upkeep, -2 while the Armory pays, -3 unknown (unloaded); {@code kills} (0.1.11.302): kills on this sortie.
     */
    /** 0.1.11.309: where a Wingman of the squad view is: with the owner, another dimension, unloaded here (audit U5), shot down under repair (U4). */
    public static final byte WHERE_HERE = 0, WHERE_OTHER_DIM = 1, WHERE_UNLOADED = 2, WHERE_REPAIR = 3;
    /** 0.1.11.450: on its way from its Armory ({@link WingmanDispatch}); its endurance field carries the seconds until it is there. */
    public static final byte WHERE_COMING = 4;

    public record Unit(UUID id, int entityId, byte set, byte mode, byte stance, byte order, float ox, float oy, float oz, int focus,
                       float health, float energy, byte state, byte where, float x, float y, float z, int endurance, int kills, byte shield, byte role,
                       byte flags, byte intent, int targetId, byte reason) {
        /** 0.1.11.310 (audit P3, P4): {@code flags} bits: cease fire, retreating, role set by the owner. */
        public static final int F_HOLD_FIRE = 1, F_RETREAT = 2, F_ROLE_LOCK = 4;

        public boolean holdFire() { return (flags & F_HOLD_FIRE) != 0; }

        public boolean retreating() { return (flags & F_RETREAT) != 0; }

        public boolean roleLocked() { return (flags & F_ROLE_LOCK) != 0; }
        /** 0.1.11.312 (P12): the veteran rank (0 recruit .. 4 legend). */
        public int rank() { return flags >> 3 & 7; }
        /** 0.1.11.312 (P13): it finishes its fight, then flies home. */
        public boolean departing() { return (flags & 64) != 0; }
        /** 0.1.11.445: so badly hurt that it calls for help (by the server's setting). */
        public boolean needsHelp() { return (flags & 128) != 0; }

        void write(FriendlyByteBuf b) {
            b.writeUUID(id); b.writeVarInt(entityId + 1); b.writeByte(set); b.writeByte(mode); b.writeByte(stance); b.writeByte(order);
            b.writeFloat(ox); b.writeFloat(oy); b.writeFloat(oz); b.writeVarInt(focus + 1);
            b.writeFloat(health); b.writeFloat(energy); b.writeByte(state); b.writeByte(where);
            b.writeFloat(x); b.writeFloat(y); b.writeFloat(z);
            b.writeVarInt(endurance + 3);   // 0.1.11.41: seconds, or -1 free, -2 the Armory pays, -3 unknown
            b.writeVarInt(Math.max(0, kills));   // 0.1.11.302: kills this sortie
            b.writeByte(shield);   // 0.1.11.304 (C4): intercept charges, maximum << 4 | left
            b.writeByte(role);     // 0.1.11.305 (A2): WingmanRole ordinal, -1 none
            b.writeByte(flags);    // 0.1.11.310
            b.writeByte(intent);   // 0.1.11.427: WingmanIntent ordinal, and the mob it is about (-1 none)
            b.writeVarInt(targetId + 1);
            b.writeByte(reason);   // 0.1.11.445: WingmanReason ordinal
        }

        /** 0.1.11.304 (C4): intercept charges left and the maximum. */
        public int shieldLeft() { return shield & 0xF; }

        public int shieldMax() { return shield >> 4 & 0xF; }

        static Unit read(FriendlyByteBuf b) {
            return new Unit(b.readUUID(), b.readVarInt() - 1, b.readByte(), b.readByte(), b.readByte(), b.readByte(),
                b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt() - 1,
                b.readFloat(), b.readFloat(), b.readByte(), b.readByte(), b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt() - 3, b.readVarInt(), b.readByte(), b.readByte(), b.readByte(),
                b.readByte(), b.readVarInt() - 1, b.readByte());
        }
    }

    /**
     * Server to client (the owner). {@code commander}: the command link works (0.1.11.310: an active entanglement relay on a
     * worn quantum piece, or a paired Armory remote); {@code full}: the full command of the relay; {@code datalink}: the data link setting;
     * {@code recallCooldown}: ticks until the next
     * quantum recall; {@code recallCooldownMax} (0.1.11.40): the configured cooldown; {@code holdRadius},
     * {@code suppressRadius}: the server's order radii (for the markers); {@code units}: at most {@link #MAX_UNITS}; {@code posture}
     * (0.1.11.445): how the squad carries itself ({@code Nerve.Posture}, {@link #QUIET} with no enemy about, -1 with nobody out);
     * {@code temper}: how its owner wants it to, -1 careful to 1 bold.
     */
    public record Squad(boolean commander, boolean full, boolean datalink, int recallCooldown, int recallCooldownMax, int holdRadius,
                        int suppressRadius, List<Unit> units, Finisher finisher, byte posture, byte temper) implements CustomPacketPayload {
        public static final int MAX_UNITS = 12;
        public static final byte QUIET = 4;
        public static final Type<Squad> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "wingman_squad"));
        public static final StreamCodec<FriendlyByteBuf, Squad> CODEC = StreamCodec.of((b, p) -> {
            b.writeBoolean(p.commander); b.writeBoolean(p.full); b.writeBoolean(p.datalink); b.writeVarInt(Math.max(0, p.recallCooldown));
            b.writeVarInt(Math.max(0, p.recallCooldownMax));
            b.writeVarInt(Math.max(0, p.holdRadius)); b.writeVarInt(Math.max(0, p.suppressRadius));
            int n = PacketLimits.writeCount(b, p.units.size(), MAX_UNITS);
            for (int i = 0; i < n; i++) p.units.get(i).write(b);
            p.finisher.write(b);
            b.writeByte(p.posture);
            b.writeByte(p.temper);
        }, b -> {
            boolean commander = b.readBoolean(), full = b.readBoolean(), datalink = b.readBoolean();
            int cooldown = b.readVarInt(), cooldownMax = b.readVarInt();
            int hold = Math.min(64, b.readVarInt()), suppress = Math.min(64, b.readVarInt());
            int n = PacketLimits.readCount(b, MAX_UNITS, "squad unit");
            List<Unit> units = new ArrayList<>(n);
            for (int i = 0; i < n; i++) units.add(Unit.read(b));
            return new Squad(commander, full, datalink, cooldown, cooldownMax, hold, suppress, units, Finisher.read(b), b.readByte(), b.readByte());
        });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /**
     * 0.1.11.311 (P8, P9): the squad finisher (its charge 0..100, the style it takes next or -1, the seconds of its cooldown,
     * whether it goes by itself) and the boss of the fight (its entity id, -1 without one).
     */
    public record Finisher(byte charge, byte next, int cooldown, boolean auto, int bossId) {
        public static final Finisher NONE = new Finisher((byte) 0, (byte) -1, 0, false, -1);
        void write(FriendlyByteBuf b) {
            b.writeByte(charge); b.writeByte(next); b.writeVarInt(Math.max(0, cooldown)); b.writeBoolean(auto); b.writeVarInt(bossId + 1);
        }
        static Finisher read(FriendlyByteBuf b) {
            byte charge = (byte) Math.max(0, Math.min(100, b.readByte()));
            byte next = b.readByte();
            return new Finisher(charge, next < -1 || next > 2 ? -1 : next, Math.min(3600, b.readVarInt()), b.readBoolean(), b.readVarInt() - 1);
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Command.TYPE, Command.CODEC, (p, c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player && PacketRateLimit.allow(player, BUCKET)) WingmanCommands.handle(player, p);
        }));
        registrar.playToClient(Squad.TYPE, Squad.CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> { Consumer<Squad> hook = SQUAD_HOOK; if (hook != null) hook.accept(p); });
        });
        // 0.1.11.60 (P8): remote piloting (the controls every tick, the piloted Wingman)
        registrar.playToServer(WingmanPilot.Input.TYPE, WingmanPilot.Input.CODEC, (p, c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player) WingmanPilot.input(player, p);
        }));
        registrar.playToClient(WingmanPilot.State.TYPE, WingmanPilot.State.CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> { Consumer<WingmanPilot.State> hook = WingmanPilot.HOOK; if (hook != null) hook.accept(p); });
        });
        // 0.1.11.59 (P7): the Clean Slate firework bursts
        registrar.playToClient(WingmanCleanSlate.Burst.TYPE, WingmanCleanSlate.Burst.CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> { Consumer<WingmanCleanSlate.Burst> hook = WingmanCleanSlate.HOOK; if (hook != null) hook.accept(p); });
        });
        // 0.1.11.58 (P6): the Wingman callouts
        registrar.playToClient(WingmanCallouts.Line.TYPE, WingmanCallouts.Line.CODEC, (p, c) -> {
            if (FMLEnvironment.dist != Dist.CLIENT) return;
            c.enqueueWork(() -> { Consumer<WingmanCallouts.Line> hook = WingmanCallouts.HOOK; if (hook != null) hook.accept(p); });
        });
    }
}
