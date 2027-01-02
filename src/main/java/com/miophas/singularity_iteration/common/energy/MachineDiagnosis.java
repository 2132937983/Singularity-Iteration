package com.miophas.singularity_iteration.common.energy;

import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.NetworkWalker;
import com.miophas.singularity_iteration.core.runtime.machine.RunMeter;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.energy.IEnergyEmissionSource;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: why a machine does what it does. It joins what the block entity says about itself
 * ({@link StatefulBlockEntity#problems}) with what the grid says about its supply ({@link PowerDiagnosis}). The machine windows,
 * Jade and the energy terminal ask here, thus they cannot contradict each other. Server thread only, and only when a player looks.
 */
public final class MachineDiagnosis {
    private MachineDiagnosis() {}

    /** More problems than this say nothing new. */
    private static final int MOST = 6;
    private static final Set<Class<?>> FAILED = new HashSet<>();

    /**
     * The answer: the problems, the most urgent first, the supply (null for a block that takes no EU from a grid), and how many
     * settings of the machine a player may copy. 0.1.11.455: with what the machine does in numbers ({@link RunReport}, null for a block that has none).
     */
    public record Answer(@Nullable PowerDiagnosis.Result power, List<MachineProblem> problems, int settings, @Nullable RunReport run, @Nullable Basis basis) {
        public Answer(@Nullable PowerDiagnosis.Result power, List<MachineProblem> problems, int settings, @Nullable RunReport run) { this(power, problems, settings, run, null); }

        public static final Answer NOTHING = new Answer(null, List.of(), 0, null);

        private static final StreamCodec<ByteBuf, Cause> CAUSE = ByteBufCodecs.VAR_INT.map(i -> Cause.values()[Math.floorMod(i, Cause.values().length)], Cause::ordinal);
        private static final StreamCodec<ByteBuf, MachineProblem.Unit> UNIT =
            ByteBufCodecs.VAR_INT.map(i -> MachineProblem.Unit.values()[Math.floorMod(i, MachineProblem.Unit.values().length)], MachineProblem.Unit::ordinal);
        private static final StreamCodec<RegistryFriendlyByteBuf, MachineProblem> PLAIN = StreamCodec.composite(
            CAUSE, MachineProblem::cause, ComponentSerialization.TRUSTED_STREAM_CODEC, MachineProblem::about, ByteBufCodecs.DOUBLE, MachineProblem::have,
            ByteBufCodecs.DOUBLE, MachineProblem::need, UNIT, MachineProblem::unit, ByteBufCodecs.VAR_INT, MachineProblem::slot, MachineProblem::new);
        private static final StreamCodec<RegistryFriendlyByteBuf, MachineProblem> PROBLEM = StreamCodec.composite(
            PLAIN, p -> p, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), p -> Optional.ofNullable(p.place()), (p, at) -> at.map(p::where).orElse(p));
        private static final StreamCodec<ByteBuf, RunReport> RUN = StreamCodec.of((buf, r) -> {
            buf.writeByte(r.kind().ordinal());
            buf.writeBoolean(r.limited());
            for (double v : new double[] {r.rated(), r.power(), r.load(), r.progress(), r.secondsLeft(), r.perOperation(), r.perMinute(), r.momentum(),
                    r.bonus(), r.total(), r.delivered()}) buf.writeFloat((float) v);
            ByteBufCodecs.VAR_LONG.encode(buf, r.operations());
            ByteBufCodecs.byteArray(RunMeter.HISTORY).encode(buf, r.history());
        }, buf -> {
            var kind = RunReport.Kind.values()[Math.floorMod(buf.readByte(), RunReport.Kind.values().length)];
            boolean limited = buf.readBoolean();
            float[] v = new float[11];
            for (int i = 0; i < v.length; i++) v[i] = buf.readFloat();
            long operations = ByteBufCodecs.VAR_LONG.decode(buf);
            return new RunReport(kind, v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], operations, v[9], v[10], limited,
                ByteBufCodecs.byteArray(RunMeter.HISTORY).decode(buf));
        });
        public static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(PowerDiagnosis.Result.CODEC), a -> Optional.ofNullable(a.power),
            PROBLEM.apply(ByteBufCodecs.list(MOST)), Answer::problems, ByteBufCodecs.VAR_INT, Answer::settings,
            ByteBufCodecs.optional(RUN), a -> Optional.ofNullable(a.run), ByteBufCodecs.optional(Basis.CODEC), a -> Optional.ofNullable(a.basis),
            (power, problems, settings, run, basis) -> new Answer(power.orElse(null), problems, settings, run.orElse(null), basis.orElse(null)));

        public boolean has(Cause cause) { return problems.stream().anyMatch(p -> p.cause() == cause); }
    }

    /**
     * 0.1.11.455: the machine without overclockers and what is in its upgrade slots: with {@link OverclockPlan} the window says
     * what an upgrade in the player's hand would change, before it is in.
     */
    public record Basis(float ticks, float power, int tier, int transformers, int installed, int throttle) {
        static final StreamCodec<ByteBuf, Basis> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Basis::ticks, ByteBufCodecs.FLOAT, Basis::power,
            ByteBufCodecs.VAR_INT, Basis::tier, ByteBufCodecs.VAR_INT, Basis::transformers, ByteBufCodecs.VAR_INT, Basis::installed, ByteBufCodecs.VAR_INT, Basis::throttle, Basis::new);

        static @Nullable Basis of(BlockEntity be) {
            if (!(be instanceof AbstractProcessingMachineBlockEntity m)) return null;
            double ticks = m.baseOperationTicks(), power = m.baseEnergyPerTick();
            return !(ticks > 0) || !(power > 0) ? null
                : new Basis((float) ticks, (float) power, m.baseCableTierIndex(), m.getTransformerUpgrades(), m.getInstalledOverclockers(), m.getOverclockThrottle());
        }

        /** What it does with {@code more} overclockers added. */
        public OverclockPlan plan(int more) { return OverclockPlan.of(ticks, power, AbstractProcessingMachineBlockEntity.activeOverclockers(installed + more, throttle)); }
    }

    /** Whether a cable or a machine touches the block or a place where it gives energy out; true for a block that gives none by itself. */
    private static boolean connected(ServerLevel level, BlockEntity be) {
        if (!(be instanceof AbstractEnergyBlockEntity)) return true;
        if (!(be instanceof IEnergyEmissionSource source)) return PowerDiagnosis.touches(level, be.getBlockPos());
        return source.electricalContactPositions().stream().anyMatch(at -> PowerDiagnosis.touches(level, at));
    }

    /** Null when the block at {@code pos} is none that can explain itself. */
    public static @Nullable Answer of(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        PowerDiagnosis.Result power = be == null ? null : PowerDiagnosis.diagnose(level, pos);
        List<MachineProblem> problems = new ArrayList<>();
        int settings = 0;
        RunReport run = null;
        Basis basis = null;
        if (be instanceof StatefulBlockEntity machine) {
            try {
                problems.addAll(machine.problems());
                settings = machine.settingSheet().all().size();
                run = machine.runReport();
                basis = Basis.of(be);
            } catch (RuntimeException e) {   // an explanation must never cost the machine or the connection
                if (FAILED.add(be.getClass())) Singularity_Iteration.LOGGER.error("{} at {} cannot say why it stands", be.getClass().getSimpleName(), pos, e);
            }
        } else if (power == null) return null;
        // a full generator that touches nothing: the missing cable is the reason
        for (int i = 0; i < problems.size(); i++) {
            MachineProblem p = problems.get(i);
            if ((p.cause() == Cause.STORE_FULL || p.cause() == Cause.SURPLUS) && power == null && !connected(level, be))
                problems.set(i, new MachineProblem(Cause.NOT_CONNECTED, p.about(), p.have(), p.need(), p.unit(), p.slot()));
            // 0.1.11.474: a full generator whose turn has not come: no fault, and no missing machine
            else if (p.cause() == Cause.STORE_FULL && StorageDiagnosis.standsBy(level, be)) problems.set(i, MachineProblem.of(Cause.STANDBY));
        }
        // 0.1.11.474: a storage block with room that does not charge
        if (problems.isEmpty() && NetworkWalker.categorize(be) == EnergyNetworkSnapshot.Category.STORAGE) {
            var charging = StorageDiagnosis.charging(level, be);
            if (charging != null) problems.add(charging);
        }
        return new Answer(power, List.copyOf(problems.size() > MOST ? problems.subList(0, MOST) : problems), settings, run, basis);
    }
}
