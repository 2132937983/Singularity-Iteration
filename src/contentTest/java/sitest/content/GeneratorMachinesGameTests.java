package sitest.content;

import com.miophas.singularity_iteration.common.machine.GeneratorMachines;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.378 (architecture audit P3 rollout, batch 3): the 13 generators moved onto {@link StandardMachineBlock} keep
 * their registry ID, facing and {@code active} states, hardness, block entity, server ticker and menu, and their block
 * entities still drive {@code active}. 0.1.11.379: five more (Stirling and kinetic) that face six directions.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class GeneratorMachinesGameTests {
    private GeneratorMachinesGameTests() {}

    private static Block block(MachineDefinition<?> d) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", d.id()));
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void generatorBlocksKeepTheirStates(GameTestHelper h) {
        h.assertTrue(GeneratorMachines.ALL.size() == 18, "18 generators, got " + GeneratorMachines.ALL.size());
        List<String> wrong = new ArrayList<>();
        for (MachineDefinition<?> d : GeneratorMachines.ALL) {
            Block b = block(d);
            if (!(b instanceof StandardMachineBlock s) || s.definition() != d) { wrong.add(d.id() + " is " + b); continue; }
            Set<String> states = b.getStateDefinition().getProperties().stream().map(Property::getName).collect(Collectors.toSet());
            if (!states.equals(Set.of("facing", "active"))) wrong.add(d.id() + " states " + states);
            if (b.defaultBlockState().getValue(StandardMachineBlock.ACTIVE)) wrong.add(d.id() + " starts active");
            if (b.defaultDestroyTime() != 3.0f) wrong.add(d.id() + " hardness " + b.defaultDestroyTime());
            if (!d.states().equals(List.of(StandardMachineBlock.ACTIVE))) wrong.add(d.id() + " definition states " + d.states());
        }
        h.assertTrue(wrong.isEmpty(), "generators: " + wrong);
        h.succeed();
    }

    /** Placed: its block entity, a server ticker, a menu that stays valid next to it, and the facing set at placement. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void placedGeneratorsTickAndOpen(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int x = 0;
        for (MachineDefinition<?> d : GeneratorMachines.ALL) {
            BlockPos at = new BlockPos(x % 7, 2, 1 + x / 7 * 2);
            x++;
            h.setBlock(at, block(d).defaultBlockState().setValue(d.facing(), Direction.EAST));
            var be = h.getBlockEntity(at);
            if (be == null || be.getType() != d.type().get()) { wrong.add(d.id() + " entity " + be); continue; }
            var state = h.getBlockState(at);
            if (state.getValue(d.facing()) != Direction.EAST) wrong.add(d.id() + " facing " + state);
            if (state.getTicker(h.getLevel(), be.getType()) == null) wrong.add(d.id() + " has no server ticker");
            var menu = d.menuOf(be);
            var open = menu == null ? null : menu.createMenu(0, player.getInventory(), player);
            if (open == null) { wrong.add(d.id() + " has no menu"); continue; }
            player.setPos(h.absoluteVec(at.getCenter()));
            if (!open.stillValid(player)) wrong.add(d.id() + " menu is not valid next to the machine");
        }
        h.assertTrue(wrong.isEmpty(), "placed: " + wrong);
        h.succeed();
    }

    /** The block entity still sets {@code active}: a radioisotope generator with no pellets clears a stale one. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void generatorTickDrivesActive(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, block(GeneratorMachines.RTG).defaultBlockState().setValue(StandardMachineBlock.ACTIVE, true));
        h.succeedWhen(() -> h.assertTrue(!h.getBlockState(at).getValue(StandardMachineBlock.ACTIVE),
            "an empty radioisotope generator still shows active"));
    }
}
