package sitest.content;

import com.miophas.singularity_iteration.common.block.generator.mio_icif_block_creative_generator;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_creative_generator;
import com.miophas.singularity_iteration.common.machine.GeneratorMachines;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.MachineVitalsTracker;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.core.api.energy.IRemoteSwitchable;
import com.miophas.singularity_iteration.core.api.energy.grid.ILoadPriority;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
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
import net.minecraft.world.level.block.Blocks;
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

    /** 0.1.11.475: the terminal can switch off a Stirling generator as any other one, and it says so. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void stirlingGeneratorsHaveARemoteSwitch(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        for (MachineDefinition<?> d : List.of(GeneratorMachines.STIRLING, GeneratorMachines.ADVANCED_STIRLING)) {
            h.setBlock(at, block(d));
            var be = h.getBlockEntity(at);
            h.assertTrue(be instanceof IRemoteSwitchable, d.id() + " has no remote switch");
            ((IRemoteSwitchable) be).setRemotelyDisabled(true);
            var tag = be.saveWithoutMetadata(h.getLevel().registryAccess());
            h.setBlock(at, Blocks.AIR);
            h.setBlock(at, block(d));
            be = h.getBlockEntity(at);
            be.loadWithComponents(tag, h.getLevel().registryAccess());
            h.assertTrue(((IRemoteSwitchable) be).isRemotelyDisabled(), d.id() + " forgets the switch");
            h.assertTrue(((StatefulBlockEntity) be).problems().stream().anyMatch(p -> p.cause() == MachineProblem.Cause.REMOTE_OFF), d.id() + " does not say why it stands");
            h.setBlock(at, Blocks.AIR);
        }
        h.succeed();
    }

    /** 0.1.11.475: what must not stop is critical until a player chooses; a choice stays, and the way back to the default too. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void importantMachinesStartCritical(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_chunk_loader")));
        var loader = (ILoadPriority) h.getBlockEntity(at);
        h.assertTrue(loader.loadPriority() == LoadPriority.CRITICAL, "a new chunk loader is " + loader.loadPriority());
        loader.setLoadPriority(LoadPriority.DEFERRABLE);
        h.assertTrue(loader.loadPriority() == LoadPriority.DEFERRABLE, "the choice of the player was lost");
        loader.setLoadPriority(LoadPriority.CRITICAL);
        h.assertTrue(loader.loadPriority() == LoadPriority.CRITICAL, "no way back");
        h.succeed();
    }

    /** 0.1.11.458: the window of the creative generator follows the output that is set, and goes black when it is switched off or set to zero. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void theCreativeGeneratorShowsItsOutput(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "generator/block_creative_generator")));
        mio_icif_creative_generator generator = h.getBlockEntity(at);
        long[] outputs = {1, 32, 127, 128, 512, 2048, 8192, 32768, 131072, mio_icif_creative_generator.MAX_RATE};
        int[] lamps = {1, 1, 1, 2, 3, 4, 5, 6, 7, 7};
        for (int i = 0; i < outputs.length; i++) {
            generator.configure(outputs[i], true);
            MachineVitals now = MachineVitalsTracker.read(generator);
            h.assertTrue(now != null && now.status() == MachineStatus.RUNNING && Math.round(now.level() * 7) == lamps[i], outputs[i] + " EU/t shows " + now.level() * 7 + " lamps, not " + lamps[i]);
        }
        generator.configure(0, true);
        black(h, generator, "set to zero");
        generator.configure(8192, false);
        black(h, generator, "switched off");
        h.runAfterDelay(3, () -> {
            h.assertTrue(!h.getBlockState(at).getValue(mio_icif_block_creative_generator.ACTIVE), "switched off, the block still shows its bolt");
            generator.configure(8192, true);
            h.runAfterDelay(3, () -> {
                h.assertTrue(h.getBlockState(at).getValue(mio_icif_block_creative_generator.ACTIVE), "switched on again, the block stays black");
                h.succeed();
            });
        });
    }

    private static void black(GameTestHelper h, mio_icif_creative_generator generator, String how) {
        MachineVitals now = MachineVitalsTracker.read(generator);
        h.assertTrue(now != null && now.status() == MachineStatus.OFF && now.level() < 0, how + " it still shows " + now.status() + " " + now.level());
    }
}
