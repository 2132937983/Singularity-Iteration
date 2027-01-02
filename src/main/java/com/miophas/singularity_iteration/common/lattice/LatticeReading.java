// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.lattice;

import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeMotion;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.482: what one block said to one player, ready to be drawn. The server makes it ({@link LatticeReader}); the client only shows it. Two readings that are equal look the same, thus
 * the second is not sent.
 *
 * @param status null: nobody knows
 * @param words how it is, in a word or two; may be empty
 * @param progress 0..1, or -1 without a task
 * @param left seconds until it is done, or -1
 * @param deep he kept looking: the lists are complete
 */
public record LatticeReading(BlockPos at, Component name, LatticeCategory category, @Nullable MachineStatus status, Component words, float progress, float left, List<Row> rows,
                             List<Finding> findings, List<LatticeRelation> relations, List<LatticeZone> zones, List<LatticeMotion> motions, List<Sign> signs, List<Forecast> forecasts,
                             List<Act> acts, boolean deep) {
    public static final int ROWS = 10, FINDINGS = 8, RELATIONS = 24, ZONES = 64, MOTIONS = 16, SIGNS = 16, FORECASTS = 4, ACTS = 4;

    /** share: 0..1 for a bar, or -1. */
    public record Row(Component label, Component value, float share) { }
    /** advice may be empty; where: the block that it is about, or null. */
    public record Finding(Certainty certainty, Severity severity, Component what, Component advice, @Nullable BlockPos where) { }
    /** A box in the world; severity null: white. */
    public record Sign(AABB box, Component label, @Nullable Severity severity) { }
    public record Forecast(Component what, float seconds) { }
    /** confirm: it takes a second click. */
    public record Act(String id, Component label, boolean confirm) { }

    /** The first reason that keeps it from working, or null. */
    public @Nullable Finding fault() {
        for (Finding f : findings) if (f.severity == Severity.FAULT) return f;
        return null;
    }

    public boolean stands() { return status == MachineStatus.BLOCKED || status == MachineStatus.NO_POWER || fault() != null; }

    // ------------------------------------------------------------------ on the way to the client
    private static final StreamCodec<RegistryFriendlyByteBuf, Component> TEXT = ComponentSerialization.TRUSTED_STREAM_CODEC;

    public static final StreamCodec<RegistryFriendlyByteBuf, LatticeReading> CODEC = StreamCodec.of(LatticeReading::write, LatticeReading::read);

    private static void write(RegistryFriendlyByteBuf b, LatticeReading r) {
        b.writeBlockPos(r.at);
        TEXT.encode(b, r.name);
        b.writeByte(r.category.ordinal());
        b.writeByte(r.status == null ? 0 : r.status.ordinal() + 1);
        TEXT.encode(b, r.words);
        b.writeFloat(r.progress);
        b.writeFloat(r.left);
        list(b, r.rows, (o, x) -> { TEXT.encode(o, x.label); TEXT.encode(o, x.value); o.writeFloat(x.share); });
        list(b, r.findings, (o, x) -> {
            o.writeByte(x.certainty.ordinal() | x.severity.ordinal() << 3 | (x.where == null ? 0 : 64));
            TEXT.encode(o, x.what);
            TEXT.encode(o, x.advice);
            if (x.where != null) o.writeBlockPos(x.where);
        });
        list(b, r.relations, (o, x) -> {
            o.writeByte(x.kind().ordinal() | x.medium().ordinal() << 3 | (x.blocked() ? 64 : 0));
            o.writeBlockPos(x.to());
            TEXT.encode(o, x.name());
            o.writeFloat((float) x.load());
            o.writeVarInt(x.route().size());
            BlockPos last = r.at;
            for (BlockPos p : x.route()) { near(o, last, p); last = p; }
        });
        list(b, r.zones, (o, x) -> {
            o.writeUtf(x.id());
            TEXT.encode(o, x.name());
            BlockPos lo = new BlockPos(x.box().minX(), x.box().minY(), x.box().minZ());
            near(o, r.at, lo);
            near(o, lo, new BlockPos(x.box().maxX(), x.box().maxY(), x.box().maxZ()));
            o.writeByte(x.state().ordinal() | (x.active() ? 16 : 0));
            o.writeFloat((float) x.progress());
        });
        list(b, r.motions, (o, x) -> { TEXT.encode(o, x.name()); box(o, r.at, x.now()); box(o, r.at, x.end()); o.writeFloat((float) x.secondsLeft()); });
        list(b, r.signs, (o, x) -> { box(o, r.at, x.box); TEXT.encode(o, x.label); o.writeByte(x.severity == null ? 0 : x.severity.ordinal() + 1); });
        list(b, r.forecasts, (o, x) -> { TEXT.encode(o, x.what); o.writeFloat(x.seconds); });
        list(b, r.acts, (o, x) -> { o.writeUtf(x.id, 64); TEXT.encode(o, x.label); o.writeBoolean(x.confirm); });
        b.writeBoolean(r.deep);
    }

    private static LatticeReading read(RegistryFriendlyByteBuf b) {
        BlockPos at = b.readBlockPos();
        Component name = TEXT.decode(b);
        LatticeCategory category = of(LatticeCategory.values(), b.readUnsignedByte());
        int status = b.readUnsignedByte();
        Component words = TEXT.decode(b);
        float progress = b.readFloat(), left = b.readFloat();
        List<Row> rows = list(b, ROWS, o -> new Row(TEXT.decode(o), TEXT.decode(o), o.readFloat()));
        List<Finding> findings = list(b, FINDINGS, o -> {
            int f = o.readUnsignedByte();
            return new Finding(of(Certainty.values(), f & 7), of(Severity.values(), f >> 3 & 7), TEXT.decode(o), TEXT.decode(o), (f & 64) == 0 ? null : o.readBlockPos());
        });
        List<LatticeRelation> relations = list(b, RELATIONS, o -> {
            int f = o.readUnsignedByte();
            BlockPos to = o.readBlockPos();
            Component who = TEXT.decode(o);
            float load = o.readFloat();
            int n = count(o, LatticeRelation.ROUTE);
            List<BlockPos> route = new ArrayList<>(n);
            BlockPos last = at;
            for (int i = 0; i < n; i++) route.add(last = near(o, last));
            return new LatticeRelation(of(LatticeRelation.Kind.values(), f & 7), of(LatticeRelation.Medium.values(), f >> 3 & 7), to, who, load, (f & 64) != 0, route);
        });
        List<LatticeZone> zones = list(b, ZONES, o -> {
            String id = o.readUtf();
            Component what = TEXT.decode(o);
            BlockPos lo = near(o, at), hi = near(o, lo);
            int f = o.readUnsignedByte();
            return new LatticeZone(id, what, new BoundingBox(lo.getX(), lo.getY(), lo.getZ(), Math.max(lo.getX(), hi.getX()), Math.max(lo.getY(), hi.getY()), Math.max(lo.getZ(), hi.getZ())),
                of(ZoneState.values(), f & 15), o.readFloat(), (f & 16) != 0);
        });
        List<LatticeMotion> motions = list(b, MOTIONS, o -> new LatticeMotion(TEXT.decode(o), box(o, at), box(o, at), o.readFloat()));
        List<Sign> signs = list(b, SIGNS, o -> {
            AABB box = box(o, at);
            Component label = TEXT.decode(o);
            int s = o.readUnsignedByte();
            return new Sign(box, label, s == 0 ? null : of(Severity.values(), s - 1));
        });
        List<Forecast> forecasts = list(b, FORECASTS, o -> new Forecast(TEXT.decode(o), o.readFloat()));
        List<Act> acts = list(b, ACTS, o -> new Act(o.readUtf(64), TEXT.decode(o), o.readBoolean()));
        return new LatticeReading(at, name, category, status == 0 ? null : of(MachineStatus.values(), status - 1), words, progress, left, rows, findings, relations, zones, motions, signs,
            forecasts, acts, b.readBoolean());
    }

    private static <T> T of(T[] all, int i) { return all[Math.min(all.length - 1, Math.max(0, i))]; }

    private static <T> void list(RegistryFriendlyByteBuf b, List<T> all, BiConsumer<RegistryFriendlyByteBuf, T> each) {
        b.writeVarInt(all.size());
        for (T t : all) each.accept(b, t);
    }

    private static <T> List<T> list(RegistryFriendlyByteBuf b, int most, Function<RegistryFriendlyByteBuf, T> each) {
        int n = count(b, most);
        List<T> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(each.apply(b));
        return List.copyOf(out);
    }

    private static int count(RegistryFriendlyByteBuf b, int most) {
        int n = b.readVarInt();
        if (n < 0 || n > most) throw new DecoderException("lattice reading: " + n + " entries, at most " + most);
        return n;
    }

    /** Places close to another one are small numbers. */
    private static void near(RegistryFriendlyByteBuf b, BlockPos from, BlockPos to) {
        b.writeVarInt(zig(to.getX() - from.getX())).writeVarInt(zig(to.getY() - from.getY())).writeVarInt(zig(to.getZ() - from.getZ()));
    }
    private static BlockPos near(RegistryFriendlyByteBuf b, BlockPos from) { return from.offset(zag(b.readVarInt()), zag(b.readVarInt()), zag(b.readVarInt())); }
    private static int zig(int v) { return v << 1 ^ v >> 31; }
    private static int zag(int v) { return v >>> 1 ^ -(v & 1); }

    private static void box(RegistryFriendlyByteBuf b, BlockPos from, AABB box) {
        for (double v : new double[] {box.minX - from.getX(), box.minY - from.getY(), box.minZ - from.getZ(), box.maxX - from.getX(), box.maxY - from.getY(), box.maxZ - from.getZ()}) b.writeFloat((float) v);
    }
    private static AABB box(RegistryFriendlyByteBuf b, BlockPos from) {
        return new AABB(b.readFloat() + (double) from.getX(), b.readFloat() + (double) from.getY(), b.readFloat() + (double) from.getZ(),
            b.readFloat() + (double) from.getX(), b.readFloat() + (double) from.getY(), b.readFloat() + (double) from.getZ());
    }
}
