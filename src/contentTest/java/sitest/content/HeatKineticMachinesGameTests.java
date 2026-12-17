package sitest.content;

import com.miophas.singularity_iteration.common.machine.GeneratorMachines;
import com.miophas.singularity_iteration.common.machine.HeatKineticMachines;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.machine.StandardMachines;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.379 (architecture audit P3 rollout, batch 4): the heat and kinetic generators on {@link StandardMachineBlock}
 * keep what their old block classes had, and every six-way machine still faces the player up, down and sideways.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class HeatKineticMachinesGameTests {
    private HeatKineticMachinesGameTests() {}

    /** The 17 machines whose old block classes faced six directions. */
    private static final Set<MachineDefinition<?>> SIX_WAY = Stream.concat(HeatKineticMachines.ALL.stream(), Stream.of(
        GeneratorMachines.STIRLING, GeneratorMachines.ADVANCED_STIRLING, GeneratorMachines.KINETIC, GeneratorMachines.TURBO_KINETIC,
        GeneratorMachines.TWIN_TURBO_KINETIC, StandardMachines.STEAM_BLAST_FURNACE, StandardMachines.ADVANCED_BLAST_FURNACE,
        StandardMachines.FERMENTER)).collect(Collectors.toSet());

    private static Block block(MachineDefinition<?> d) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", d.id()));
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void heatKineticBlocksKeepTheirStates(GameTestHelper h) {
        h.assertTrue(HeatKineticMachines.ALL.size() == 9, "9 machines, got " + HeatKineticMachines.ALL.size());
        List<String> wrong = new ArrayList<>();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int x = 0;
        for (MachineDefinition<?> d : HeatKineticMachines.ALL) {
            Block b = block(d);
            if (!(b instanceof StandardMachineBlock s) || s.definition() != d) { wrong.add(d.id() + " is " + b); continue; }
            Set<String> states = b.getStateDefinition().getProperties().stream().map(Property::getName).collect(Collectors.toSet());
            if (!states.equals(Set.of("facing", "active"))) wrong.add(d.id() + " states " + states);
            if (b.defaultBlockState().getValue(StandardMachineBlock.ACTIVE)) wrong.add(d.id() + " starts active");
            if (b.defaultDestroyTime() != (d == HeatKineticMachines.STIRLING_KINETIC ? 2.0f : 3.0f)) wrong.add(d.id() + " hardness " + b.defaultDestroyTime());
            BlockPos at = new BlockPos(x % 5, 2, 1 + x / 5 * 2);
            x++;
            h.setBlock(at, b);
            var be = h.getBlockEntity(at);
            if (be == null || be.getType() != d.type().get()) { wrong.add(d.id() + " entity " + be); continue; }
            var state = h.getBlockState(at);
            if (state.getTicker(h.getLevel(), be.getType()) == null) wrong.add(d.id() + " has no server ticker");
            if (state.hasAnalogOutputSignal() != (d == HeatKineticMachines.WIND_KINETIC)) wrong.add(d.id() + " comparator " + state.hasAnalogOutputSignal());
            var menu = d.menuOf(be);
            var open = menu == null ? null : menu.createMenu(0, player.getInventory(), player);
            if (open == null) { wrong.add(d.id() + " has no menu"); continue; }
            player.setPos(h.absoluteVec(at.getCenter()));
            if (!open.stillValid(player)) wrong.add(d.id() + " menu is not valid next to the machine");
        }
        h.assertTrue(wrong.isEmpty(), "machines: " + wrong);
        h.succeed();
    }

    /** Placed by a player looking down, up or north, the front is up, down or south; a horizontal machine stays level. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void sixWayMachinesFaceThePlayer(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        var hit = new BlockHitResult(at.getCenter(), Direction.UP, at, false);
        for (MachineDefinition<?> d : Stream.of(HeatKineticMachines.ALL, GeneratorMachines.ALL, StandardMachines.ALL).flatMap(List::stream).toList()) {
            boolean six = SIX_WAY.contains(d);
            Block b = block(d);
            if (b.defaultBlockState().hasProperty(BlockStateProperties.FACING) != six) { wrong.add(d.id() + " six-way: " + !six); continue; }
            float[] pitch = {90, -90, 0};
            Direction[] front = {Direction.UP, Direction.DOWN, Direction.SOUTH};
            for (int i = 0; i < 3; i++) {
                player.setYRot(180);
                player.setYHeadRot(180);
                player.setXRot(pitch[i]);
                var placed = b.getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(b), hit));
                Direction want = six ? front[i] : Direction.SOUTH;
                if (placed == null || placed.getValue(d.facing()) != want) wrong.add(d.id() + " pitch " + pitch[i] + " gives " + placed);
            }
        }
        h.assertTrue(wrong.isEmpty(), "facing: " + wrong);
        h.succeed();
    }
}
