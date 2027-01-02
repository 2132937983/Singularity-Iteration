package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.facility.EnergyFacility;
import com.miophas.singularity_iteration.core.api.energy.facility.FacilitySpec;
import com.miophas.singularity_iteration.core.api.energy.facility.LoadFollower;
import com.miophas.singularity_iteration.core.api.multiblock.mega.CellRule;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaPlan;
import com.miophas.singularity_iteration.core.api.multiblock.mega.MegaSite;
import com.miophas.singularity_iteration.core.prefab.facility.FacilityControllerBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A station that grows. The core is enough to run; each hall adds a generator of 2,000,000 EU/t with two outputs, each vault adds
 * a trillion EU of storage with a battery port. All ports share one account, whatever networks they serve.
 *
 * <p>What the base classes do here: the plan is checked zone by zone, a broken block stops one zone, a repaired one starts it
 * again; a hall in an unloaded chunk makes nothing; the account outlives a broken controller and a restart.
 */
public final class StationController extends FacilityControllerBlockEntity {
    static final int HALLS = 4, VAULTS = 4;
    static final long HALL_POWER = 2_000_000, VAULT = 1_000_000_000_000L, CORE = 20_000_000;
    /** EU a tick that the station needs for itself, and what it keeps back to start again after a blackout. */
    static final long UPKEEP = 200, START_RESERVE = 100_000;

    private static MegaPlan plan;
    private final LoadFollower governor = new LoadFollower(0.5, 100);
    private double output, wantedOutside;

    public StationController(BlockPos pos, BlockState state) { super(StationExample.CONTROLLER_ENTITY.get(), pos, state); }

    @Override protected FacilitySpec facilitySpec() { return FacilitySpec.of(StationExample.id("station"), CORE); }

    @Override protected MegaPlan plan() { return drawing(); }

    static synchronized MegaPlan drawing() {
        if (plan != null) return plan;
        var casing = CellRule.block(Blocks.IRON_BLOCK);
        var rotor = CellRule.block(Blocks.COPPER_BLOCK);
        var cell = CellRule.block(Blocks.LAPIS_BLOCK);
        var builder = MegaPlan.builder(StationExample.id("station"))
            .zone("core", z -> z.shell(-1, -1, 1, 1, 1, 3, casing).cell(0, 0, 2, CellRule.block(Blocks.REDSTONE_BLOCK)));
        // halls stand to the right, one behind the other, as far as the player wants to go
        for (int i = 0; i < HALLS; i++) {
            int x = 4 + i * 40;
            builder.zone("hall/" + i, z -> z.needs("core").optional().anchor(x + 2, 0, 2)
                .shell(x, -1, 0, x + 4, 1, 4, casing).cell(x + 2, 0, 2, rotor)
                .port(x + 2, 1, 2, CellRule.block(StationExample.OUTPUT.get())).port(x + 4, 0, 2, CellRule.block(StationExample.OUTPUT.get())));
        }
        for (int i = 0; i < VAULTS; i++) {
            int x = -8 - i * 40;
            builder.zone("vault/" + i, z -> z.needs("core").optional()
                .shell(x, -1, 0, x + 4, 1, 4, casing).box(x + 1, 0, 1, x + 3, 0, 3, cell)
                .port(x + 2, 1, 2, CellRule.block(StationExample.STORAGE_PORT.get())));
        }
        return plan = builder.build();
    }

    @Override protected void work(ServerLevel level, EnergyFacility facility, MegaSite site) {
        // storage that is only out of sight still counts: an unloaded vault is not a broken one
        long capacity = CORE;
        for (int i = 0; i < VAULTS; i++) if (site.zone("vault/" + i).stands()) capacity += VAULT;
        facility.setCapacity(capacity);
        facility.setReserve(START_RESERVE);
        lookOutside(level, facility);
        if (!site.isWorking()) { output = 0; governor.setOutput(0); return; }

        // the station needs a little energy itself, to start as well: without it the halls stand still
        if (facility.consume(getBlockPos(), UPKEEP, false) < UPKEEP) {
            facility.generate(getBlockPos(), UPKEEP * 2, false);   // the emergency set of this example
            return;
        }
        int running = 0;
        for (int i = 0; i < HALLS; i++) if (site.isActive("hall/" + i)) running++;
        long wanted = governor.next(facility, 0, running * HALL_POWER, HALL_POWER / 100);
        output = 0;
        for (int i = 0; i < HALLS; i++) {
            if (!site.isActive("hall/" + i)) continue;
            // the rotor does the work: where its chunk does not tick, generate() refuses
            BlockPos rotor = site.toWorld(site.plan().zone("hall/" + i).anchor());
            output += facility.generate(rotor, wanted / running, false);
        }
    }

    /**
     * 0.1.11.474: the largest shortage of a network at one of the outputs, in EU a tick, measured by the grid. A station with a
     * screen shows it beside its own power: "add a hall" is good advice only when something outside is short. Not a sum, as two
     * outputs may stand on the same cables. Read once a second.
     */
    public double wantedOutside() { return wantedOutside; }

    private void lookOutside(ServerLevel level, EnergyFacility facility) {
        if (level.getGameTime() % 20 != 0) return;
        var grid = MioIcifAPI.instance().getEnergyNetAPI();
        wantedOutside = 0;
        for (var port : facility.readPorts()) {
            if (!port.loaded() || !port.mode().gives()) continue;
            for (Direction side : Direction.values()) {
                var run = grid.readGrid(level, port.position().relative(side));
                if (run.isPresent()) wantedOutside = Math.max(wantedOutside, run.get().unmet());
            }
        }
    }

    /** EU a tick that the halls make now. */
    public double output() { return output; }

    @Override protected void state(StateIO s) {
        super.state(s);
        double power = s.io("output", governor.output());
        if (s.loading()) governor.setOutput(power);
    }
}
