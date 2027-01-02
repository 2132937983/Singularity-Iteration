package example.sicore;

import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeProbe;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRegistry;
import com.miophas.singularity_iteration.core.api.lattice.LatticeReport;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;

/**
 * 0.1.11.482: a block that is not ours learns to speak in the lattice. One line registers the probe; after that the hive keeps its colours in the view, answers when somebody looks at it, and
 * says what is missing. Nothing has to be changed in the block. A block of your own implements {@code ILatticeSubject} instead, see {@link StationController}.
 */
public final class LatticeExample implements LatticeProbe<BeehiveBlockEntity> {
    /** On both sides, once: the client needs to know whom to colour. */
    public static void register() { LatticeRegistry.register(BeehiveBlockEntity.class, LatticeCategory.PRODUCTION, new LatticeExample()); }

    @Override public void read(BeehiveBlockEntity hive, LatticeReport report, ServerPlayer viewer) {
        int honey = hive.getBlockState().getValue(BeehiveBlock.HONEY_LEVEL), bees = hive.getOccupantCount();
        boolean full = honey >= BeehiveBlock.MAX_HONEY_LEVELS;
        // how it is, in a word, and the numbers that the block really has
        report.status(full ? MachineStatus.BLOCKED : bees > 0 ? MachineStatus.RUNNING : MachineStatus.OFF, Component.literal(full ? "Full" : bees > 0 ? "At work" : "Quiet"));
        report.progress((double) honey / BeehiveBlock.MAX_HONEY_LEVELS, -1);      // nobody knows when the next bee comes home, so no time is given
        report.row(Component.literal("Bees at home"), Component.literal(Integer.toString(bees)));
        if (!full) return;
        // what is wrong is certain; that the smoke is missing is worth a word only when it was looked for
        boolean smoke = CampfireBlock.isSmokeyPos(viewer.serverLevel(), hive.getBlockPos());
        report.finding(Certainty.CONFIRMED, Severity.FAULT, Component.literal("No room for more honey"), Component.literal(smoke ? "Take it with shears or bottles." : "Put a campfire under it before you take the honey."), null);
    }

    /** The lamp is asked on the client, often, for every hive near by: only what the client knows anyway. */
    @Override public MachineStatus lamp(BeehiveBlockEntity hive) {
        return hive.getBlockState().getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS ? MachineStatus.BLOCKED : MachineStatus.RUNNING;
    }
}
