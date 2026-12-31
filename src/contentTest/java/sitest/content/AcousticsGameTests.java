package sitest.content;

import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.machine.MachineVitalsTracker;
import com.miophas.singularity_iteration.common.machine.RunProperty;
import com.miophas.singularity_iteration.common.machine.processing.GrindingMaterial;
import com.miophas.singularity_iteration.common.machine.processing.MaceratorBlockEntity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractKineticBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.448: what the server tells about the machines for their sound is true, and no machine was forgotten. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class AcousticsGameTests {
    private AcousticsGameTests() {}

    private static Kinds kinds() {
        try (var in = new InputStreamReader(Kinds.class.getResourceAsStream("/assets/mio_icif/acoustics/machines.json"), StandardCharsets.UTF_8)) {
            return new Kinds().add("mio_icif", JsonParser.parseReader(in).getAsJsonObject());
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)); }

    private static StatefulBlockEntity place(GameTestHelper h, BlockPos at, String path) {
        h.setBlock(at, block(path));
        return (StatefulBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
    }

    /** With its light on or off; a block that names no default state has it on. */
    private static BlockState switched(BlockState state, boolean on) {
        for (String name : new String[] {"active", "lit", "working", "running"})
            if (state.getBlock().getStateDefinition().getProperty(name) instanceof BooleanProperty light) state = state.setValue(light, on);
        return state;
    }

    /** Every block that works has a sound, or a reason to have none, in {@code machines.json}. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyMachineHasASoundOrAReason(GameTestHelper h) {
        Kinds kinds = kinds();
        List<String> forgotten = new ArrayList<>(), gone = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("mio_icif") || id.getPath().startsWith("wiring/cable/") || !(block instanceof EntityBlock host)) continue;
            var be = host.newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
            boolean works = be instanceof AbstractEnergyBlockEntity || be instanceof AbstractHeatBlockEntity || be instanceof AbstractKineticBlockEntity
                || be instanceof StatefulBlockEntity && RunProperty.exists(block.defaultBlockState());
            if (works && kinds.of(id.toString()) == null) forgotten.add(id.getPath());
        }
        for (String id : kinds.blocks().keySet()) if (!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(id))) gone.add(id);
        h.assertTrue(forgotten.isEmpty(), "no sound and no reason: " + forgotten);
        h.assertTrue(gone.isEmpty(), "no such block: " + gone);
        h.succeed();
    }

    /** Reading never fails and changes nothing, whatever the machine. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void lookingAtAMachineChangesNothing(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        var provider = h.getLevel().registryAccess();
        List<String> running = new ArrayList<>();
        Kinds kinds = kinds();
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("mio_icif") || !(block instanceof EntityBlock host)) continue;
            if (!(host.newBlockEntity(h.absolutePos(at), switched(block.defaultBlockState(), false)) instanceof StatefulBlockEntity machine)) continue;
            machine.setLevel(h.getLevel());
            machine.saveWithoutMetadata(provider);   // a furnace notes the time when it is saved
            var before = machine.saveWithoutMetadata(provider);
            MachineVitals vitals = MachineVitalsTracker.read(machine);
            h.assertTrue(vitals != null, id + " fails when it is asked");
            if (vitals.status() == MachineStatus.RUNNING && kinds.of(id.toString()) != Kinds.SILENT) running.add(id.getPath());
            var after = machine.saveWithoutMetadata(provider);
            h.assertTrue(before.equals(after), id + " changed: " + after.getAllKeys().stream().filter(key -> !after.get(key).equals(before.get(key))).toList());
            machine.setRemoved();
        }
        // It is day and there is nothing above: only what lives on light may work without anything put in.
        running.removeIf(id -> id.contains("solar") || id.contains("creative") || id.contains("unlimit"));
        h.assertTrue(running.isEmpty(), "these run in a test tube: " + running);
        h.succeed();
    }

    /** A macerator tells its load and what it grinds, then why it stops. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMaceratorTellsWhatItDoes(GameTestHelper h) {
        var mill = (MaceratorBlockEntity) place(h, new BlockPos(1, 2, 1), "producer/block_powder_elc");
        var slots = (MachineItemHandler) mill.getItemHandler();
        slots.setStackInSlot(MaceratorBlockEntity.INPUT_SLOT, new ItemStack(Items.IRON_ORE, 8));
        mill.generateEnergy(600, false);
        h.startSequence()
            .thenIdle(30)
            .thenExecute(() -> {
                MachineVitals now = MachineVitalsTracker.read(mill);
                h.assertTrue(now.status() == MachineStatus.RUNNING, "it is " + now.status());
                h.assertTrue(Math.abs(now.load() - 1) < 0.06, "load " + now.load());
                h.assertTrue(now.variant() == GrindingMaterial.IRON.ordinal(), "it grinds " + now.variant());
                h.assertTrue(now.speed() < 0, "nobody measures its speed, yet it says " + now.speed());
                slots.setStackInSlot(MaceratorBlockEntity.OUTPUT_SLOT, new ItemStack(Items.STICK, 64));
            })
            .thenIdle(50)
            .thenExecute(() -> {
                MachineVitals now = MachineVitalsTracker.read(mill);
                h.assertTrue(now.status() == MachineStatus.BLOCKED, "with a full output it is " + now.status());
                slots.setStackInSlot(MaceratorBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
                mill.useEnergy(mill.getEnergy());
            })
            .thenIdle(50)
            .thenExecute(() -> {
                MachineVitals now = MachineVitalsTracker.read(mill);
                h.assertTrue(now.status() == MachineStatus.NO_POWER, "without power it is " + now.status());
            })
            .thenSucceed();
    }

    /** The lit front of a distributor shows its mode: only fluid that moves is work. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aModeIsNoWork(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        var distributor = (mio_icif_fluid_distributor_elc) place(h, at, "producer/block_fluid_distributor_elc");
        h.setBlock(at, switched(distributor.getBlockState(), true));
        h.assertTrue(MachineVitalsTracker.read(distributor).status() != MachineStatus.RUNNING, "it does nothing, yet it runs");
        var transformer = place(h, new BlockPos(3, 2, 3), "wiring/transformer_lv_mv");
        h.setBlock(new BlockPos(3, 2, 3), switched(transformer.getBlockState(), true));
        h.assertTrue(MachineVitalsTracker.read(transformer).status() == MachineStatus.OFF, "no current, no hum");
        h.succeed();
    }

    /** 0.1.11.452: with the tags of the game: each material has a name, and each name has a sound in the layer that grinds. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void everyMaterialIsHeard(GameTestHelper h) {
        var expected = java.util.Map.of(Items.COBBLESTONE, GrindingMaterial.STONE, Items.COAL_ORE, GrindingMaterial.COAL, Items.RAW_IRON, GrindingMaterial.IRON, Items.COPPER_ORE, GrindingMaterial.COPPER,
            Items.QUARTZ, GrindingMaterial.CRYSTAL, Items.OBSIDIAN, GrindingMaterial.DENSE, Items.IRON_INGOT, GrindingMaterial.METAL, Items.GOLD_NUGGET, GrindingMaterial.METAL,
            Items.BONE, GrindingMaterial.SOFT, Items.WHEAT, GrindingMaterial.SOFT);
        List<String> wrong = new ArrayList<>();
        expected.forEach((item, material) -> {
            var is = GrindingMaterial.of(new ItemStack(item));
            if (is != material) wrong.add(item + " sounds like " + is);
        });
        h.assertTrue(wrong.isEmpty(), String.join(", ", wrong));
        var grinds = kinds().of("mio_icif:producer/block_powder_elc").layers().stream().filter(l -> l.sounds().size() > 1).findFirst().orElseThrow();
        h.assertTrue(grinds.sounds().size() == GrindingMaterial.values().length, grinds.sounds().size() + " sounds for " + GrindingMaterial.values().length + " materials");
        h.succeed();
    }

    /** As much goes in as out: nothing stays in the box, yet it works. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBoxThatPassesEnergyOnWorks(GameTestHelper h) {
        var box = block("wiring/block_bat_box").defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.EAST);
        for (int x = 0; x < 5; x++) h.setBlock(new BlockPos(x, 2, 1), x % 2 == 0 ? box : block("wiring/cable/block_tin_cable").defaultBlockState());
        var middle = (AbstractEnergyBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 2, 1)));
        ((AbstractEnergyBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(0, 2, 1)))).generateEnergy(39_000, false);
        middle.generateEnergy(20_000, false);
        h.startSequence()
            .thenIdle(40)
            .thenExecute(() -> {
                MachineVitals now = MachineVitalsTracker.read(middle);
                h.assertTrue(now.status() == MachineStatus.RUNNING && now.load() > 0.9, now.status() + ", load " + now.load() + ", holds " + middle.getEnergy());
            })
            .thenSucceed();
    }

    /** A tank tells in from out, and rests when nothing moves. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aTankTellsFillingFromDraining(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        var tank = place(h, at, "build/block_iron_tank");
        var fluid = h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK, h.absolutePos(at), null);
        fluid.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
        h.startSequence()
            .thenIdle(2)
            .thenExecute(() -> fluid.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE))
            .thenExecute(() -> {
                MachineVitals now = MachineVitalsTracker.read(tank);
                h.assertTrue(now.status() == MachineStatus.RUNNING && now.variant() == 0 && now.flow() > 0.9, now.status() + " " + now.variant() + " " + now.flow());
            })
            .thenIdle(45)
            .thenExecute(() -> h.assertTrue(MachineVitalsTracker.read(tank).status() == MachineStatus.OFF, "it still flows"))
            .thenExecute(() -> fluid.drain(1000, IFluidHandler.FluidAction.EXECUTE))
            .thenExecute(() -> {
                MachineVitals now = MachineVitalsTracker.read(tank);
                h.assertTrue(now.status() == MachineStatus.RUNNING && now.variant() == 1, now.status() + " " + now.variant());
            })
            .thenSucceed();
    }
}
