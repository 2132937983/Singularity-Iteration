package sitest.content;

import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.StandardMachines;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.376 (architecture audit P3 rollout, batch 1): the 16 machines moved onto {@link StandardMachineBlock} keep
 * what their old block classes had: registry ID, states, hardness, block entity, server-only ticker, menu (or none)
 * and each machine's own comparator formula. 0.1.11.377: five more with their own on/off states (or none).
 * 0.1.11.379: the two heat blast furnaces, the fermenter and the oil refinery.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class StandardMachinesGameTests {
    private StandardMachinesGameTests() {}

    /** The block states each machine had; all others had facing and lit. */
    private static final Map<MachineDefinition<?>, Set<String>> STATES = Map.of(
        StandardMachines.MAGNETIZER, Set.of("facing", "active"), StandardMachines.TESLA_COIL, Set.of("facing", "active"),
        StandardMachines.CROP_MATRON, Set.of("facing", "working"),
        StandardMachines.ELECTROLYZER, Set.of("facing", "charging", "discharging"), StandardMachines.CHECKER, Set.of("facing"),
        StandardMachines.CANNER, Set.of("facing", "lit", "has_fluid"));
    private static final Set<MachineDefinition<?>> NO_MENU = Set.of(StandardMachines.WIRELESS_NODE, StandardMachines.CHECKER);

    private static Block block(MachineDefinition<?> d) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", d.id()));
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rolledOutBlocksKeepTheirStates(GameTestHelper h) {
        h.assertTrue(StandardMachines.ALL.size() == 26, "26 machines, got " + StandardMachines.ALL.size());
        List<String> wrong = new ArrayList<>();
        for (MachineDefinition<?> d : StandardMachines.ALL) {
            Block b = block(d);
            if (!(b instanceof StandardMachineBlock s) || s.definition() != d) { wrong.add(d.id() + " is " + b); continue; }
            Set<String> states = b.getStateDefinition().getProperties().stream().map(Property::getName).collect(Collectors.toSet());
            if (!states.equals(STATES.getOrDefault(d, Set.of("facing", "lit")))) wrong.add(d.id() + " states " + states);
            for (var on : d.states()) if (b.defaultBlockState().getValue(on)) wrong.add(d.id() + " starts " + on.getName());
            float hard = d == StandardMachines.CHECKER ? 0.5f : d == StandardMachines.BATCH_CRAFTER ? 2 : d == StandardMachines.ADVANCED_BLAST_FURNACE ? 5 : 3;
            if (b.defaultDestroyTime() != hard) wrong.add(d.id() + " hardness " + b.defaultDestroyTime());
        }
        h.assertTrue(wrong.isEmpty(), "blocks: " + wrong);
        h.succeed();
    }

    /** Placed: the right block entity, a server ticker and none on the client, a menu that stays valid next to it. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rolledOutMachinesTickAndOpen(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int x = 0;
        for (MachineDefinition<?> d : StandardMachines.ALL) {
            BlockPos at = new BlockPos(x % 8, 2, 1 + x / 8 * 2);
            x++;
            h.setBlock(at, block(d));
            var be = h.getBlockEntity(at);
            if (be == null || be.getType() != d.type().get()) { wrong.add(d.id() + " entity " + be); continue; }
            var state = h.getBlockState(at);
            if (state.getTicker(h.getLevel(), be.getType()) == null) wrong.add(d.id() + " has no server ticker");
            var menu = d.menuOf(be);
            if (NO_MENU.contains(d)) {
                if (menu != null) wrong.add(d.id() + " has a menu");
                var hit = new BlockHitResult(h.absoluteVec(at.getCenter()), Direction.UP, h.absolutePos(at), false);
                if (state.useWithoutItem(h.getLevel(), player, hit).consumesAction()) wrong.add(d.id() + " consumes a click");
                continue;
            }
            if (menu == null) { wrong.add(d.id() + " has no menu"); continue; }
            var open = menu.createMenu(0, player.getInventory(), player);
            if (d == StandardMachines.TESLA_COIL) {   // its block entity has no screen, as before: a click opens nothing
                if (open != null) wrong.add(d.id() + " opens a screen");
                continue;
            }
            if (open == null) { wrong.add(d.id() + " menu is null"); continue; }
            player.setPos(h.absoluteVec(at.getCenter()));
            if (!open.stillValid(player)) wrong.add(d.id() + " menu is not valid next to the machine");
        }
        h.assertTrue(wrong.isEmpty(), "placed: " + wrong);
        h.succeed();
    }

    /** Each machine keeps its comparator: none, the old formulas when empty, and the slot share once filled. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void rolledOutComparatorsKeepTheirFormulas(GameTestHelper h) {
        // Signal of a freshly placed machine; absent = no comparator output.
        Map<MachineDefinition<?>, Integer> empty = Map.of(StandardMachines.RECYCLER, 1, StandardMachines.INDUCTION_FURNACE, 0,
            StandardMachines.CENTRIFUGE, 0, StandardMachines.ORE_WASHER, 0, StandardMachines.MATTER_GENERATOR, 0,
            StandardMachines.BATCH_CRAFTER, 0, StandardMachines.ITEM_BUFFER, 0, StandardMachines.ELECTROLYZER, 0,
            StandardMachines.FERMENTER, 0, StandardMachines.OIL_REFINERY, 0);
        empty = new java.util.HashMap<>(empty);
        empty.put(StandardMachines.CANNER, 0);   // Map.of ends at ten
        List<String> wrong = new ArrayList<>();
        int x = 0;
        for (MachineDefinition<?> d : StandardMachines.ALL) {
            BlockPos at = new BlockPos(x % 8, 2, 1 + x / 8 * 2);
            x++;
            h.setBlock(at, block(d));
            var state = h.getBlockState(at);
            Integer expected = empty.get(d);
            if (state.hasAnalogOutputSignal() != (expected != null)) { wrong.add(d.id() + " comparator " + state.hasAnalogOutputSignal()); continue; }
            if (expected == null) continue;
            int signal = state.getAnalogOutputSignal(h.getLevel(), h.absolutePos(at));
            if (signal != expected) wrong.add(d.id() + " empty signal " + signal + ", expected " + expected);
        }
        // The induction furnace: one filled slot gives 15 * 1 / slots, as its old block.
        BlockPos at = new BlockPos(0, 2, 7);
        h.setBlock(at, block(StandardMachines.INDUCTION_FURNACE));
        var induction = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
        ((IItemHandlerModifiable) induction.getItemHandler()).setStackInSlot(0, new ItemStack(Items.IRON_ORE));
        int slots = induction.getItemHandler().getSlots();
        int signal = h.getBlockState(at).getAnalogOutputSignal(h.getLevel(), h.absolutePos(at));
        if (signal != 15 / slots) wrong.add("induction one slot " + signal + ", expected " + 15 / slots);
        // The oil refinery: a full input tank gives 4, both tanks full 8, as its old block.
        at = new BlockPos(2, 2, 7);
        h.setBlock(at, block(StandardMachines.OIL_REFINERY));
        var refinery = (com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_oil_refinery_elc) h.getBlockEntity(at);
        for (var tank : List.of(refinery.getInputTank(), refinery.getOutputTank())) {
            tank.setFluid(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, tank.getCapacity()));
            int expected = tank == refinery.getInputTank() ? 4 : 8;
            signal = h.getBlockState(at).getAnalogOutputSignal(h.getLevel(), h.absolutePos(at));
            if (signal != expected) wrong.add("refinery tanks " + signal + ", expected " + expected);
        }
        h.assertTrue(wrong.isEmpty(), "comparators: " + wrong);
        h.succeed();
    }

    /** The electrolyzer's ticker still sets its two states from the machine: an idle one clears a stale "charging". */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void electrolyzerTickerDrivesItsStates(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, block(StandardMachines.ELECTROLYZER).defaultBlockState().setValue(StandardMachineBlock.CHARGING, true));
        h.succeedWhen(() -> {
            var state = h.getBlockState(at);
            h.assertTrue(!state.getValue(StandardMachineBlock.CHARGING) && !state.getValue(StandardMachineBlock.DISCHARGING),
                "an idle electrolyzer still shows " + state);
        });
    }
}
