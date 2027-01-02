// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.armory;

import com.miophas.singularity_iteration.common.armory.ArmoryConsolePacket;
import com.miophas.singularity_iteration.common.armory.ArmoryConsoleSyncPacket;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.ArmorySnapshot;
import com.miophas.singularity_iteration.common.armory.Mission;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.util.Quantity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.466: the six suits of the paired Armory in the wheel, each always at the same place: one move of the hand, and the whole suit
 * with its tools comes. An empty place stays empty and does not shift the others. What the Armory holds is asked for as the page opens;
 * until the answer is here the last known picture stands, and the Armory decides.
 */
public final class ArmsWheel {
    private ArmsWheel() {}

    private static long askedAt;
    static { ClientState.onSessionEnd(() -> askedAt = 0); }

    /** The player has a remote that is paired with an Armory. */
    public static boolean linked() {
        Player p = Minecraft.getInstance().player;
        return p != null && !ArmoryRemoteService.findRemote(p).isEmpty();
    }

    /** Asks the Armory what it holds now. */
    static void ask() {
        if (!linked()) return;
        askedAt = System.currentTimeMillis();
        PacketDistributor.sendToServer(new ArmoryConsolePacket(ArmoryRemoteService.REQUEST, 0));
    }

    /** What the Armory held when it answered last, or null. */
    @Nullable
    static ArmorySnapshot last() {
        ArmoryConsoleSyncPacket p = ArmoryConsoleSyncPacket.latest();
        return p == null ? null : p.snapshot();
    }

    /** It answered since this page was opened. */
    private static boolean answered() { return ArmoryConsoleSyncPacket.receivedAt() >= askedAt && last() != null; }

    public static List<WheelSlot> slots() {
        ask();
        List<WheelSlot> out = new ArrayList<>(mio_icif_armory.SETS + 1);
        for (int i = 0; i < mio_icif_armory.SETS; i++) out.add(new Suit(i));
        out.add(new Home());
        return out;
    }

    /** Blocks to the Armory, or -1 when it is in another dimension. */
    private static double way(ArmorySnapshot s) {
        Player p = Minecraft.getInstance().player;
        return p == null || p.level().dimension() != s.armory().dimension() ? -1 : p.position().distanceTo(Vec3.atCenterOf(s.armory().pos()));
    }

    static long cost(ArmorySnapshot s, int pieces) {
        double way = way(s);
        return mio_icif_armory.cost(pieces, way, way >= 0);
    }

    /** Why the Armory answers nobody, or null. */
    @Nullable
    static Component shut(ArmorySnapshot s) {
        return switch (s.status()) {
            case ArmorySnapshot.OK -> s.busy() ? Component.translatable("message.mio_icif.armory.busy") : null;
            case ArmorySnapshot.NOT_OWNER -> Component.translatable("message.mio_icif.armory.not_owner");
            default -> Component.translatable("message.mio_icif.armory.missing");
        };
    }

    private record Suit(int set) implements WheelSlot {
        private List<ItemStack> row(@Nullable ArmorySnapshot s) { return s == null || set >= s.suits().size() ? List.of() : s.suits().get(set); }
        private static boolean worn(ArmorySnapshot s, int set) { return s != null && s.worn() == set; }

        /** What lies there and, while the player wears it, what he wears. */
        private List<ItemStack> whole(@Nullable ArmorySnapshot s) {
            Player p = Minecraft.getInstance().player;
            if (p == null || !worn(s, set)) return row(s);
            List<ItemStack> out = new ArrayList<>(ArmoryPiece.COLUMNS.length);
            for (ArmoryPiece piece : ArmoryPiece.COLUMNS) out.add(p.getItemBySlot(piece.slot));
            return out;
        }

        @Override public String sign() { return WheelAction.PIECE_CALL.icon; }

        /** 0.1.11.485: what it takes along from the gear walls. */
        private List<ArmorySnapshot.Kit> kit() { return last() == null ? List.of() : last().kit(set); }

        /** What it is for, by what comes: the first thing that it takes along is in the hand when the suit brings none. */
        private Mission mission(ArmorySnapshot s) {
            List<ItemStack> row = new ArrayList<>(whole(s));
            for (int i = 0; i < row.size(); i++) if (ArmoryPiece.COLUMNS[i] == ArmoryPiece.MAINHAND && row.get(i).isEmpty() && !kit().isEmpty()) row.set(i, kit().getFirst().look());
            return Mission.of(row);
        }

        /** The tool tells the suits apart better than the chestplate: most of them look the same. */
        @Override public ItemStack item() {
            List<ItemStack> row = whole(last());
            for (ArmoryPiece p : new ArmoryPiece[] {ArmoryPiece.MAINHAND, ArmoryPiece.OFFHAND, ArmoryPiece.CHEST, ArmoryPiece.HEAD, ArmoryPiece.LEGS, ArmoryPiece.FEET})
                for (int i = 0; i < row.size(); i++) if (ArmoryPiece.COLUMNS[i] == p && !row.get(i).isEmpty()) return !p.isArmor() || kit().isEmpty() ? row.get(i) : kit().getFirst().look();
            return kit().isEmpty() ? ItemStack.EMPTY : kit().getFirst().look();
        }

        @Override public Component text(@Nullable CommandWheelClient.Target at) {
            ArmorySnapshot s = last();
            return Component.literal(s != null && set < s.names().size() ? s.names().get(set) : mio_icif_armory.defaultName(set));
        }

        @Override public Component describe() {
            ArmorySnapshot s = last();
            if (s == null || s.status() != ArmorySnapshot.OK) return Component.translatable("gui.mio_icif.command.arms.asking");
            int n = s.pieces(set), others = 0;
            for (int i = 0; i < mio_icif_armory.SETS; i++) if (i != set && body(s, i) && !s.deployed(i) && s.repairLeft(i) == 0) others++;
            int along = (int) kit().stream().filter(ArmorySnapshot.Kit::ready).count();
            Component line = Component.translatable("gui.mio_icif.command.arms.suit", Component.translatable(mission(s).key()), n + along, Quantity.compact(cost(s, n + along)));
            for (ArmorySnapshot.Kit k : kit()) if (k.missing()) return Component.empty().append(line).append(" · ").append(k.why());      // what does not come is said before he goes
            return others == 0 ? line : Component.translatable("gui.mio_icif.command.arms.with_squad", line);
        }

        private static boolean body(ArmorySnapshot s, int set) {
            List<ItemStack> row = set < s.suits().size() ? s.suits().get(set) : List.of();
            for (int i = 0; i < row.size(); i++) if (ArmoryPiece.COLUMNS[i].isArmor() && !row.get(i).isEmpty()) return true;
            return false;
        }

        @Override public boolean current() { return worn(last(), set); }

        @Override public boolean enabled(boolean orderable, boolean aimed) { return linked() && (!answered() || why() == null); }

        @Nullable private Component why() {
            ArmorySnapshot s = last();
            if (!linked()) return Component.translatable("gui.mio_icif.command.arms.no_remote");
            if (s == null) return null;
            Component shut = shut(s);
            if (shut != null) return shut;
            if (s.deployed(set)) return Component.translatable("gui.mio_icif.command.arms.out");
            int n = s.pieces(set);
            if (n == 0 && kit().stream().anyMatch(ArmorySnapshot.Kit::ready)) return null;      // 0.1.11.485: a set of tools, or what a worn suit has left behind
            if (n == 0) return Component.translatable(worn(s, set) ? "gui.mio_icif.command.arms.worn" : "gui.mio_icif.command.arms.empty");
            long cost = cost(s, n);
            return s.energy() < cost ? Component.translatable("message.mio_icif.armory.no_energy", cost, s.energy()) : null;
        }

        @Override public Component refusal() {
            Component why = why();
            return why == null ? Component.empty() : why;
        }

        @Override public void run(CommandWheelClient.Target target, boolean shift) {
            PacketDistributor.sendToServer(new ArmoryConsolePacket(ArmoryRemoteService.SUMMON, set | (shift ? ArmoryRemoteService.SQUAD : 0)));
        }
    }

    private record Home() implements WheelSlot {
        @Override public String sign() { return WheelAction.RETURN.icon; }
        @Override public Component text(@Nullable CommandWheelClient.Target at) { return Component.translatable("gui.mio_icif.command.arms.home"); }
        @Override public Component describe() {
            ArmorySnapshot s = last();
            return s != null && s.worn() >= 0 && s.worn() < s.names().size() ? Component.translatable("gui.mio_icif.command.arms.home_to", s.names().get(s.worn()))
                : Component.translatable("gui.mio_icif.command.arms.home_desc");
        }
        private static boolean dressed() {
            Player p = Minecraft.getInstance().player;
            if (p == null) return false;
            if (!ArmoryRemoteService.returnable(p).isEmpty()) return true;
            for (int set = 0; last() != null && set < mio_icif_armory.SETS; set++) if (last().kit(set).stream().anyMatch(ArmorySnapshot.Kit::with)) return true;
            return false;
        }
        @Override public boolean enabled(boolean orderable, boolean aimed) {
            ArmorySnapshot s = last();
            return linked() && dressed() && (!answered() || s.status() == ArmorySnapshot.OK);
        }
        @Override public Component refusal() {
            ArmorySnapshot s = last();
            if (!linked()) return Component.translatable("gui.mio_icif.command.arms.no_remote");
            Component shut = s == null || s.status() == ArmorySnapshot.OK ? null : shut(s);
            return shut != null ? shut : Component.translatable("message.mio_icif.armory.nothing_worn");
        }
        @Override public void run(CommandWheelClient.Target target, boolean shift) { PacketDistributor.sendToServer(new ArmoryConsolePacket(ArmoryRemoteService.RETURN, 0)); }
    }
}
