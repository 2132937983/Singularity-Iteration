package sitest.content;

import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.processing.ProcessingMachines;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.371 (architecture audit P3): machines built from a {@link MachineDefinition} keep everything the old block
 * classes had: registry ID, block states, hardness, block entity, server ticker, menu and comparator.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class MachineDefinitionGameTests {
    private MachineDefinitionGameTests() {}

    private static Block block(MachineDefinition<?> d) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", d.id()));
    }

    /** Each pilot ID is a StandardMachineBlock of its own definition, with the old states and hardness. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void definitionsRegisterTheSameBlocks(GameTestHelper h) {
        h.assertTrue(ProcessingMachines.ALL.size() == 6, "six pilot machines, got " + ProcessingMachines.ALL.size());
        List<String> wrong = new ArrayList<>();
        for (MachineDefinition<?> d : ProcessingMachines.ALL) {
            Block b = block(d);
            if (!(b instanceof StandardMachineBlock s) || s.definition() != d) { wrong.add(d.id() + " is " + b); continue; }
            Set<String> states = b.getStateDefinition().getProperties().stream().map(Property::getName).collect(Collectors.toSet());
            if (!states.equals(Set.of("facing", "lit"))) wrong.add(d.id() + " states " + states);
            if (b.defaultBlockState().getValue(StandardMachineBlock.LIT)) wrong.add(d.id() + " starts lit");
            float hard = d == ProcessingMachines.ADVANCED_MACERATOR || d == ProcessingMachines.ADVANCED_COMPRESSOR ? 5 : 3;
            if (b.defaultDestroyTime() != hard) wrong.add(d.id() + " hardness " + b.defaultDestroyTime());
        }
        h.assertTrue(wrong.isEmpty(), "pilot blocks: " + wrong);
        h.succeed();
    }

    /** A placed machine has its block entity, ticks on the server, opens its menu and keeps it valid. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void placedMachinesTickAndOpen(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int x = 0;
        for (MachineDefinition<?> d : ProcessingMachines.ALL) {
            BlockPos at = new BlockPos(x++, 2, 1);
            h.setBlock(at, block(d));
            var be = h.getBlockEntity(at);
            if (be == null || be.getType() != d.type().get()) { wrong.add(d.id() + " entity " + be); continue; }
            var state = h.getBlockState(at);
            if (state.getTicker(h.getLevel(), be.getType()) == null) wrong.add(d.id() + " has no server ticker");
            var menu = ((MenuProvider) be).createMenu(0, player.getInventory(), player);
            if (menu == null) wrong.add(d.id() + " has no menu");
            else {
                player.setPos(h.absoluteVec(at.getCenter()));
                if (!menu.stillValid(player)) wrong.add(d.id() + " menu is not valid next to the machine");
            }
        }
        h.assertTrue(wrong.isEmpty(), "placed pilots: " + wrong);
        h.succeed();
    }

    /** Basic machines report filled slots to a comparator; the advanced ones give no signal, as before. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void comparatorFollowsTheDefinition(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        int x = 0;
        for (MachineDefinition<?> d : ProcessingMachines.ALL) {
            BlockPos at = new BlockPos(x++, 2, 1);
            h.setBlock(at, block(d));
            var state = h.getBlockState(at);
            if (state.hasAnalogOutputSignal() != (d.comparator() != null)) { wrong.add(d.id() + " comparator " + state.hasAnalogOutputSignal()); continue; }
            if (d.comparator() == null) continue;
            var machine = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
            int before = state.getAnalogOutputSignal(h.getLevel(), h.absolutePos(at));
            if (!(machine.getItemHandler() instanceof net.neoforged.neoforge.items.IItemHandlerModifiable items)) { wrong.add(d.id() + " items not settable"); continue; }
            items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
            int after = state.getAnalogOutputSignal(h.getLevel(), h.absolutePos(at));
            int slots = machine.getItemHandler().getSlots();
            if (before != 0 || after != 15 / slots) wrong.add(d.id() + " signal " + before + " -> " + after + " of " + slots + " slots");
        }
        h.assertTrue(wrong.isEmpty(), "comparators: " + wrong);
        h.succeed();
    }
}
