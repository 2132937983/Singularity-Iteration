package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.bastion.plan.Packing;
import com.miophas.singularity_iteration.common.util.PacketLimits;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Everything the remote controller shows, sent server -> client while the remote is open. */
public record ArmorySnapshot(GlobalPos armory, int status, String owner, long energy, long capacity, boolean busy,
                             List<String> names, List<List<ItemStack>> suits, List<ArmoryLogEntry> log,
                             int mana, int maintenanceState, int etaTicks, int pendingPieces, int deployedMask, int[] repairs,
                             int reinforceMask, int[] career, int worn, List<List<Kit>> kits) {
    public static final int OK = 0, MISSING = 1, NOT_OWNER = 2, UNBOUND = 3;

    /** 0.1.11.485: one thing that a suit takes along from a gear wall. with: its owner has it with him; why: what keeps it away, empty: nothing. */
    public record Kit(ItemStack look, Component name, boolean with, Component why) {
        static Kit of(GearCall.Out o) { return new Kit(o.look().copy(), o.name(), o.with(), o.why() == null ? Component.empty() : o.why()); }

        /** It would come. */
        public boolean ready() { return !with && !missing(); }
        public boolean missing() { return !why.getString().isEmpty(); }
    }

    public static ArmorySnapshot of(GlobalPos pos, int status) {
        return new ArmorySnapshot(pos, status, "", 0, mio_icif_armory.CAPACITY, false, List.of(), List.of(), List.of(), 0, 0, 0, 0, 0, new int[0], 0, new int[0], -1, List.of());
    }

    /** {@code worn}: the suit that its owner wears now, or -1 (0.1.11.466). */
    public static ArmorySnapshot of(GlobalPos pos, mio_icif_armory armory, int status, int worn, GearCall.Survey walls) {
        List<String> names = new ArrayList<>();
        List<List<ItemStack>> suits = new ArrayList<>();
        List<List<Kit>> kits = new ArrayList<>();
        for (int s = 0; s < mio_icif_armory.SETS; s++) {
            names.add(armory.setName(s));
            kits.add(GearCall.outlook(walls, s).stream().map(Kit::of).toList());
            List<ItemStack> row = new ArrayList<>();
            for (ArmoryPiece p : ArmoryPiece.COLUMNS) row.add(armory.piece(s, p).copy());
            suits.add(row);
        }
        return new ArmorySnapshot(pos, status, armory.ownerName(), armory.getEnergyStorage().getAmount(),
            armory.getEnergyStorage().getCapacity(), armory.isBusy(), names, suits, armory.log(), armory.mana(),
            armory.maintenance().state(), armory.maintenance().etaTicks(), armory.maintenance().pendingPieces(), armory.deployedMask(), repairs(armory), armory.reinforceMask(),
            armory.careerArray(), worn, kits);
    }

    private static int[] repairs(mio_icif_armory armory) {
        int[] r = new int[mio_icif_armory.SETS];
        for (int s = 0; s < r.length; s++) r[s] = armory.repairLeft(s);
        return r;
    }

    public void write(RegistryFriendlyByteBuf buf) {
        GlobalPos.STREAM_CODEC.encode(buf, armory);
        buf.writeVarInt(status); buf.writeUtf(owner, 64); buf.writeVarLong(energy); buf.writeVarLong(capacity); buf.writeBoolean(busy);
        buf.writeVarInt(names.size());
        for (int i = 0; i < names.size(); i++) {
            buf.writeUtf(names.get(i), 64);
            for (ItemStack stack : suits.get(i)) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
        }
        buf.writeVarInt(log.size());
        for (ArmoryLogEntry e : log) e.write(buf);
        buf.writeVarInt(mana); buf.writeVarInt(maintenanceState); buf.writeInt(etaTicks); buf.writeVarInt(pendingPieces);
        buf.writeVarInt(deployedMask);   // 0.1.11.39
        buf.writeVarInt(repairs.length);   // 0.1.11.304 (C1): ticks of repair left per suit
        for (int r : repairs) buf.writeVarInt(Math.max(0, r));
        buf.writeVarInt(reinforceMask);   // 0.1.11.311 (audit P5)
        buf.writeVarInt(career.length);   // 0.1.11.312 (audit P12)
        for (int c : career) buf.writeVarInt(Math.max(0, c));
        buf.writeVarInt(worn + 1);   // 0.1.11.466
        buf.writeVarInt(kits.size());   // 0.1.11.485
        for (List<Kit> row : kits) {
            buf.writeVarInt(row.size());
            for (Kit k : row) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, k.look);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, k.name);
                buf.writeBoolean(k.with);
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, k.why);
            }
        }
    }

    public static ArmorySnapshot read(RegistryFriendlyByteBuf buf) {
        GlobalPos pos = GlobalPos.STREAM_CODEC.decode(buf);
        int status = buf.readVarInt(); String owner = buf.readUtf(64);
        long energy = buf.readVarLong(), capacity = buf.readVarLong(); boolean busy = buf.readBoolean();
        int n = Math.min(mio_icif_armory.SETS, buf.readVarInt());
        List<String> names = new ArrayList<>(); List<List<ItemStack>> suits = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            names.add(buf.readUtf(64));
            List<ItemStack> row = new ArrayList<>();
            for (int j = 0; j < mio_icif_armory.PIECES; j++) row.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            suits.add(row);
        }
        int m = Math.min(mio_icif_armory.LOG_SIZE, buf.readVarInt());
        List<ArmoryLogEntry> log = new ArrayList<>();
        for (int i = 0; i < m; i++) log.add(ArmoryLogEntry.read(buf));
        int mana = buf.readVarInt(), state = buf.readVarInt(), eta = buf.readInt(), pending = buf.readVarInt();
        int deployed = buf.readVarInt() & ((1 << mio_icif_armory.SETS) - 1);
        int[] repairs = new int[Math.min(mio_icif_armory.SETS, buf.readVarInt())];
        for (int i = 0; i < repairs.length; i++) repairs[i] = Math.min(mio_icif_armory.MAX_REPAIR_TICKS, buf.readVarInt());
        int reinforce = buf.readVarInt() & ((1 << mio_icif_armory.SETS) - 1);
        int[] career = new int[Math.min(mio_icif_armory.SETS * WingmanRank.COLUMNS, buf.readVarInt())];
        for (int i = 0; i < career.length; i++) career[i] = buf.readVarInt();
        int worn = Math.min(mio_icif_armory.SETS, buf.readVarInt()) - 1;
        List<List<Kit>> kits = new ArrayList<>();
        for (int i = 0, rows = PacketLimits.readCount(buf, mio_icif_armory.SETS, "suit"); i < rows; i++) {
            List<Kit> row = new ArrayList<>();
            for (int j = 0, k = PacketLimits.readCount(buf, Packing.MOST, "kit"); j < k; j++)
                row.add(new Kit(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readBoolean(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));
            kits.add(row);
        }
        return new ArmorySnapshot(pos, status, owner, energy, capacity, busy, names, suits, log, mana, state, eta, pending, deployed, repairs, reinforce, career, worn, kits);
    }

    /** 0.1.11.485: what suit {@code set} takes along. */
    public List<Kit> kit(int set) { return set >= 0 && set < kits.size() ? kits.get(set) : List.of(); }

    /** 0.1.11.39: true while suit {@code set} flies as a Wingman. */
    public boolean deployed(int set) { return set >= 0 && set < 32 && (deployedMask >>> set & 1) != 0; }

    /** 0.1.11.304 (C1): ticks left of the repair of suit {@code set} after being shot down (0: ready). */
    public int repairLeft(int set) { return set >= 0 && set < repairs.length ? repairs[set] : 0; }

    /** 0.1.11.311 (audit P5): true when suit {@code set} takes the place of a shot-down Wingman on its own. */
    public boolean reinforce(int set) { return set >= 0 && set < 32 && (reinforceMask >>> set & 1) != 0; }

    /** 0.1.11.312 (audit P12): the service record of suit {@code set} ({@link WingmanRank#KILL}, SORTIE, DOWN). */
    public int career(int set, int column) {
        int i = set * WingmanRank.COLUMNS + column;
        return set >= 0 && i < career.length ? career[i] : 0;
    }

    public int pieces(int set) {
        if (set < 0 || set >= suits.size()) return 0;
        int n = 0;
        for (ItemStack s : suits.get(set)) if (!s.isEmpty()) n++;
        return n;
    }
}
