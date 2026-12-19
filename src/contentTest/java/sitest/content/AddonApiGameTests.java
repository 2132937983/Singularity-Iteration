package sitest.content;

import com.miophas.singularity_iteration.core.api.energy.tile.IEnergyConductor;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorQueryAPI;
import com.miophas.singularity_iteration.core.api.registry.IMioIcifRegistries;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import com.miophas.singularity_iteration.core.api.machine.IRedstoneAPI;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractKineticGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.386 (rewrite roadmap R0): parts of the addon API that took a request and did nothing. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class AddonApiGameTests {
    private AddonApiGameTests() {}

    private static Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }

    /** The lists of machines name the machines that stand in the world, and forget them when they are gone. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void machineListsAreFilled(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineAPI();
        var generators = MioIcifAPI.instance().getGeneratorAPI();
        BlockPos macerator = new BlockPos(1, 2, 1), generator = new BlockPos(3, 2, 1), chest = new BlockPos(5, 2, 1);
        h.setBlock(macerator, block("producer/block_powder_elc"));
        h.setBlock(generator, block("generator/block_thermal_generator"));
        h.setBlock(chest, Blocks.CHEST);
        var all = api.getAllMachines(h.getLevel());
        h.assertTrue(all.contains(h.absolutePos(macerator)) && all.contains(h.absolutePos(generator)), "not in the list of " + all.size());
        h.assertFalse(all.contains(h.absolutePos(chest)), "a chest is no machine");
        var type = api.getMachineInfo(h.getLevel(), h.absolutePos(macerator)).orElseThrow().getMachineType();
        var same = api.getMachinesByType(h.getLevel(), type);
        h.assertTrue(same.contains(h.absolutePos(macerator)), "not in the list of its type " + type);
        var burning = generators.getAllGenerators(h.getLevel());
        h.assertTrue(burning.contains(h.absolutePos(generator)) && !burning.contains(h.absolutePos(macerator)), "generators " + burning.size());
        String id = ((IGeneratorBlock) h.getBlockEntity(generator)).getGeneratorTypeId();
        h.assertTrue(generators.getGeneratorsByType(h.getLevel(), id).contains(h.absolutePos(generator)), "not a " + id);
        h.assertTrue(generators.getGeneratorsByType(h.getLevel(), "no such type").isEmpty(), "a type nobody has");
        h.setBlock(macerator, Blocks.AIR);
        h.assertFalse(api.getAllMachines(h.getLevel()).contains(h.absolutePos(macerator)), "still listed when gone");
        h.succeed();
    }

    /** The callbacks of the generator, heat and kinetic builders run. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void builderCallbacksRun(GameTestHelper h) {
        var builders = MioIcifAPI.instance().getMachineBuilderAPI();
        var level = h.getLevel();
        List<String> seen = new ArrayList<>();

        BlockPos at = new BlockPos(1, 2, 1), g = h.absolutePos(at);
        h.setBlock(at, block("generator/block_thermal_generator"));
        var generator = (AbstractGeneratorBlockEntity) h.getBlockEntity(at);
        builders.createGeneratorBuilder().setName("test_generator").setGenerationRate(10).setEnergyCapacity(4000).withEntityType(generator.getType())
            .onGenerationStart((w, p, eu) -> { if (p.equals(g)) seen.add("start"); })
            .onGenerate((w, p, eu) -> { if (p.equals(g)) seen.add("eu " + eu); })
            .onFuelConsume((w, p, fuel, ticks) -> { if (p.equals(g)) seen.add("fuel " + fuel.getItem() + " " + (ticks > 0)); }).build();
        generator.setItem(0, new ItemStack(Items.COAL, 2));
        for (int i = 0; i < 3; i++) AbstractGeneratorBlockEntity.tick(level, g, level.getBlockState(g), generator);
        String eu = "eu " + generator.getEnergyStorage().getAmount() / 3;
        h.assertTrue(seen.equals(List.of("fuel minecraft:coal true", "start", eu, eu, eu)), "generator: " + seen);

        // the two generators below run for themselves: only their state stands in the world
        BlockPos hot = h.absolutePos(new BlockPos(1, 2, 3));
        BlockState heatState = mio_icif_blocks.HEAT_GENERATOR_ELC.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        level.setBlock(hot.east(), Blocks.LODESTONE.defaultBlockState(), 3);
        ForeignBlock.put(hot.east(), IMioIcifCapabilities.HEAT_STORAGE_BLOCK, ForeignBlock.storage(IMioIcifCapabilities.IHeatStorage.class, "receiveHeat", (a, sim) -> a));
        level.setBlock(hot, heatState, 3);
        var heat = new AbstractHeatGeneratorBlockEntity(level.getBlockEntity(hot).getType(), hot, heatState, SlotLayout.builder().extra(1).build(), 60, 100, 500, 1500) {
            @Override public int getFuelBurnTime(ItemStack fuel) { return 100; }
        };
        heat.setLevel(level);
        heat.setItem(0, new ItemStack(Items.COAL));
        seen.clear();
        builders.createHeatMachineBuilder().setName("test_heat").setHeatCapacity(100).withEntityType(heat.getType())
            .onHeatGenerate((w, p, hu) -> { if (p.equals(hot)) seen.add("hu " + hu); })
            .onOverheat((w, p, now, max) -> { if (p.equals(hot)) seen.add("hot " + now + "/" + max); }).build();
        heat.setHeat(50);
        for (int i = 0; i < 4; i++) AbstractHeatGeneratorBlockEntity.tick(level, hot, heatState, heat);
        h.assertTrue(seen.stream().filter(e -> e.startsWith("hu ")).count() == 3 && seen.get(0).equals("hu 60")
            && seen.stream().filter(e -> e.startsWith("hot ")).count() == 1, "heat: " + seen);

        BlockPos turning = h.absolutePos(new BlockPos(1, 2, 5));
        BlockState turnState = mio_icif_blocks.KINETIC_GENERATOR_ELC.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        level.setBlock(turning.east(), Blocks.LODESTONE.defaultBlockState(), 3);
        ForeignBlock.put(turning.east(), IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, ForeignBlock.storage(IMioIcifCapabilities.IKineticStorage.class, "receiveKinetic", (a, sim) -> Math.min(a, 30)));
        level.setBlock(turning, turnState, 3);
        var turnType = level.getBlockEntity(turning).getType();
        final class Turning extends AbstractKineticGeneratorBlockEntity {
            Turning() { super(turnType, turning, turnState, SlotLayout.builder().extra(1).build(), 40); }
            @Override public int getFuelBurnTime(ItemStack fuel) { return 100; }
            void lose() { rotorBroke(new ItemStack(Items.STICK)); }
        }
        var kinetic = new Turning();
        kinetic.setLevel(level);
        seen.clear();
        builders.createKineticMachineBuilder().setName("test_kinetic").setKineticCapacity(100).withEntityType(kinetic.getType())
            .onKineticGenerate((w, p, ku) -> { if (p.equals(turning)) seen.add("ku " + ku); })
            .onRotorBreak((w, p, rotor) -> { if (p.equals(turning)) seen.add("broke " + rotor.getItem()); }).build();
        kinetic.setItem(0, new ItemStack(Items.COAL));
        for (int i = 0; i < 2; i++) AbstractKineticGeneratorBlockEntity.tick(level, turning, turnState, kinetic);
        kinetic.lose();
        h.assertTrue(seen.equals(List.of("ku 30", "broke minecraft:stick")), "kinetic: " + seen);
        h.succeed();
    }

    /** A kinetic storage of an addon that fails says so (the adapter answered 0), and one of the platform type is used as it is. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void kineticAdapterPassesFailuresOn(GameTestHelper h) {
        var api = MioIcifAPI.instance().getCapabilities();
        var type = com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage.class;
        var broken = (com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (p, m, a) -> {
            if (m.getName().equals("getKineticStored")) return 7L;
            throw new IllegalStateException("broken on purpose (test)");
        });
        var adapted = api.adaptKineticStorage(broken);
        h.assertTrue(adapted.getKineticStored() == 7, "stored " + adapted.getKineticStored());
        try {
            adapted.receiveKinetic(5, false);
            h.fail("the failure was hidden");
        } catch (IllegalStateException expected) { /* what an addon author needs to see */ }
        h.assertTrue(api.adaptKineticStorage(adapted) == adapted, "wrapped twice");
        h.assertTrue(api.adaptKineticStorage("no storage") == null, "a text is no storage");
        h.succeed();
    }

    /** A slot that refuses the new stack keeps the old one; one that takes it has it. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aRefusedSlotKeepsItsItem(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineAPI();
        BlockPos at = new BlockPos(1, 2, 1), abs = h.absolutePos(at);
        h.setBlock(at, block("producer/block_powder_elc"));
        var producer = (IProducerBlock) h.getBlockEntity(at);
        var slots = (IItemHandlerModifiable) producer.getItemHandler();
        int in = producer.getSlotLayout().getInputSlots()[0], out = producer.getSlotLayout().getOutputSlots()[0];
        slots.setStackInSlot(out, new ItemStack(Items.DIAMOND, 5));
        h.assertFalse(api.setMachineSlotItem(h.getLevel(), abs, out, new ItemStack(Items.STONE)), "an output slot took a stone");
        h.assertTrue(slots.getStackInSlot(out).is(Items.DIAMOND) && slots.getStackInSlot(out).getCount() == 5, "the output is now " + slots.getStackInSlot(out));
        h.assertTrue(api.setMachineSlotItem(h.getLevel(), abs, out, ItemStack.EMPTY) && slots.getStackInSlot(out).isEmpty(), "the output was not cleared");
        slots.setStackInSlot(in, new ItemStack(Items.IRON_ORE, 7));
        h.assertTrue(api.setMachineSlotItem(h.getLevel(), abs, in, new ItemStack(Items.COBBLESTONE, 3)), "the input refused cobblestone");
        h.assertTrue(slots.getStackInSlot(in).is(Items.COBBLESTONE) && slots.getStackInSlot(in).getCount() == 3, "the input is now " + slots.getStackInSlot(in));
        h.succeed();
    }

    /** A burning generator works; a machine under a redstone signal may not; a setting that does not exist is not "set". */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void workingAndRedstoneAreToldAsTheyAre(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineAPI();
        var redstone = (IRedstoneAPI) api;
        var level = h.getLevel();
        BlockPos gen = new BlockPos(1, 2, 1), machine = new BlockPos(4, 2, 1), g = h.absolutePos(gen), m = h.absolutePos(machine);
        h.setBlock(gen, block("generator/block_thermal_generator"));
        var generator = (AbstractGeneratorBlockEntity) h.getBlockEntity(gen);
        h.assertFalse(api.isWorking(level, g) || api.getMachineInfo(level, g).orElseThrow().isWorking(), "a cold generator works");
        generator.setItem(0, new ItemStack(Items.COAL));
        AbstractGeneratorBlockEntity.tick(level, g, level.getBlockState(g), generator);
        h.assertTrue(api.isWorking(level, g) && api.getMachineInfo(level, g).orElseThrow().isWorking(), "a burning generator does not work");

        h.setBlock(machine, block("producer/block_powder_elc"));
        h.assertTrue(redstone.isRedstoneAllowed(level, m), "stopped without a signal");
        h.setBlock(machine.above(), Blocks.REDSTONE_BLOCK);
        h.assertFalse(redstone.isRedstoneAllowed(level, m), "a signal does not stop it");
        h.assertFalse(redstone.setRedstoneMode(level, m, IMachineAPI.RedstoneMode.REDSTONE_ON.getId()), "a macerator has no redstone mode to set");
        h.succeed();
    }

    /** 0.1.11.423: every item and block is in one category, and the ones that a wrong name rule left out are in theirs. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everythingHasOneCategory(GameTestHelper h) {
        var registries = MioIcifAPI.instance().getRegistries();
        Map<Object, Object> seen = new HashMap<>();
        for (var category : IMioIcifRegistries.ItemCategory.values()) {
            var items = registries.getItemsByCategory(category);
            h.assertFalse(items.isEmpty(), "no item is " + category);
            for (var item : items) h.assertTrue(seen.put(item, category) == null, item + " is twice in the lists");
        }
        h.assertTrue(seen.size() == registries.getAllItems().size(), seen.size() + " of " + registries.getAllItems().size() + " items");
        seen.clear();
        for (var category : IMioIcifRegistries.BlockCategory.values()) {
            var blocks = registries.getBlocksByCategory(category);
            h.assertFalse(blocks.isEmpty(), "no block is " + category);
            for (var block : blocks) h.assertTrue(seen.put(block, category) == null, block + " is twice in the lists");
        }
        h.assertTrue(seen.size() == registries.getAllBlocks().size(), seen.size() + " of " + registries.getAllBlocks().size() + " blocks");
        h.assertTrue(seen.get(block("producer/block_powder_elc")) == IMioIcifRegistries.BlockCategory.MACHINE
            && seen.get(block("wiring/cable/block_tin_cable")) == IMioIcifRegistries.BlockCategory.CABLE
            && seen.get(block("wiring/block_mfsu")) == IMioIcifRegistries.BlockCategory.STORAGE, "in the wrong list");
        h.succeed();
    }

    /** 0.1.11.423: a machine says what it is (all of the mod's were CUSTOM), and a generator what it makes and burns. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void machinesSayWhatTheyAre(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineAPI();
        var level = h.getLevel();
        var types = Map.of("producer/block_powder_elc", IMachineAPI.MachineType.MACERATOR, "producer/block_centrifuge_elc", IMachineAPI.MachineType.THERMAL_CENTRIFUGE,
            "producer/block_oil_refinery_elc", IMachineAPI.MachineType.PROCESSOR, "generator/block_thermal_generator", IMachineAPI.MachineType.GENERATOR,
            "pipe/block_pipe_item", IMachineAPI.MachineType.PIPE, "wiring/block_mfsu", IMachineAPI.MachineType.CUSTOM);
        BlockPos at = new BlockPos(1, 2, 1), abs = h.absolutePos(at);
        types.forEach((id, type) -> {
            h.setBlock(at, block(id));
            var told = api.getMachineInfo(level, abs).orElseThrow().getMachineType();
            h.assertTrue(told == type, id + " is " + told);
            h.setBlock(at, Blocks.AIR);
        });
        h.assertTrue(api.getMachineInfo(level, abs).isEmpty(), "air is a machine");

        h.setBlock(at, block("generator/block_thermal_generator"));
        var generator = (AbstractGeneratorBlockEntity) h.getBlockEntity(at);
        var fuel = (IGeneratorQueryAPI) api;
        h.assertTrue(fuel.setGeneratorFuelSlot(level, abs, new ItemStack(Items.COAL, 40)), "no coal");
        h.assertFalse(fuel.setGeneratorFuelSlot(level, abs, new ItemStack(Items.COAL, 40)), "80 coal in one slot");
        h.assertTrue(generator.getItem(0).getCount() == 40, "a part of the refused stack went in: " + generator.getItem(0));
        h.assertTrue(fuel.setGeneratorFuelSlot(level, abs, new ItemStack(Items.COAL, 24)) && generator.getItem(0).getCount() == 64, "24 more");
        var info = api.getMachineInfo(level, abs).orElseThrow();
        h.assertTrue(info.getEnergyPerTick() == 10 && info.getInputItem().is(Items.COAL), "makes " + info.getEnergyPerTick() + " from " + info.getInputItem());
        h.assertTrue(((IRedstoneAPI) api).getRedstoneMode(level, abs.above()) == -1, "air has a redstone mode");
        h.succeed();
    }

    /** 0.1.11.423: an upgrade goes in whole or stays with the caller. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void upgradesGoInWhole(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineAPI();
        var upgrades = MioIcifAPI.instance().getUpgradeAPI();
        BlockPos at = new BlockPos(1, 2, 1), abs = h.absolutePos(at);
        h.setBlock(at, block("producer/block_powder_elc"));
        var machine = (IProducerBlock) h.getBlockEntity(at);
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade"));
        int slots = machine.getUpgradeSlotCount();
        for (int i = 0; i < slots; i++) h.assertTrue(upgrades.installUpgrade(h.getLevel(), abs, new ItemStack(item)), "upgrade " + i + " of " + slots);
        var installed = api.getInstalledUpgrades(h.getLevel(), abs);
        h.assertTrue(installed.size() == slots && installed.stream().allMatch(s -> s.getCount() == 1), "installed " + installed);
        h.assertFalse(upgrades.canInstallUpgrade(h.getLevel(), abs, new ItemStack(item)) && !upgrades.installUpgrade(h.getLevel(), abs, new ItemStack(item)),
            "promised a place that is not there");
        h.assertFalse(api.installUpgrade(h.getLevel(), abs, new ItemStack(Items.STONE)), "a stone is no upgrade");
        h.succeed();
    }

    /** 0.1.11.423: storages keep to their limits, and a fluid cell keeps the data of its fluid. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void capabilityFactories(GameTestHelper h) {
        var api = MioIcifAPI.instance().getCapabilities();
        var eu = api.createEUStorage(100, 30, 20, IEnergyConductor.LV_TIER, new Direction[] {Direction.UP}, null);
        h.assertTrue(eu.receiveEnergy(50, true) == 30 && eu.getStored() == 0, "simulated");
        for (int i = 0; i < 4; i++) eu.receiveEnergy(50, false);
        h.assertTrue(eu.getStored() == 100 && eu.receiveEnergy(1, false) == 0 && eu.receiveEnergy(-5, false) == 0, "stored " + eu.getStored());
        h.assertTrue(eu.extractEnergy(50, false) == 20 && eu.getStored() == 80, "stored " + eu.getStored());
        h.assertTrue(eu.canReceiveFrom(Direction.UP) && !eu.canReceiveFrom(Direction.DOWN) && eu.canExtractTo(Direction.DOWN), "sides");
        var heat = api.createHeatStorage(1000, 1000);
        heat.receiveHeat(800, false);
        h.assertTrue(heat.getTemperature() == 804 && heat.isOverheated() && heat.getHeatLossPerTick() == 7, heat.getTemperature() + " degrees, loses " + heat.getHeatLossPerTick());
        var turning = api.createKineticStorage(1000, 500);
        turning.receiveKinetic(1000, false);
        h.assertTrue(turning.getKineticStored() == 500 && turning.getRPM() == 5000 && turning.getKineticLossPerTick() == 2, turning.getRPM() + " RPM");

        var cell = api.createFluidCell(1000);
        var named = new FluidStack(Fluids.WATER, 600);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("marked"));
        h.assertTrue(cell.fill(named, false) == 600 && cell.fill(new FluidStack(Fluids.WATER, 100), false) == 0, "mixed two fluids");
        cell.getFluid().setAmount(1);
        h.assertTrue(cell.getFluid().getAmount() == 600, "changed from outside");
        h.assertTrue(cell.fill(named, false) == 400 && cell.drain(250, false).has(DataComponents.CUSTOM_NAME) && cell.getFluid().getAmount() == 750, "lost its data");
        h.succeed();
    }

    /** 0.1.11.423: a tank number that does not exist, or an amount under 1, drains nothing. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void drainingChecksTheTank(GameTestHelper h) {
        var api = MioIcifAPI.instance().getFluidHandlerAPI();
        BlockPos at = new BlockPos(1, 2, 1), abs = h.absolutePos(at);
        h.setBlock(at, block("build/block_bronze_tank"));
        h.assertTrue(api.fillFluid(h.getLevel(), abs, 0, new FluidStack(Fluids.WATER, 3000), false) == 3000, "not filled");
        for (int tank : new int[] {-1, 99}) h.assertTrue(api.drainFluid(h.getLevel(), abs, tank, 1000, false).isEmpty(), "drained tank " + tank);
        h.assertTrue(api.drainFluid(h.getLevel(), abs, 0, -5, false).isEmpty(), "drained -5");
        h.assertTrue(api.drainFluid(h.getLevel(), abs, 0, 1000, false).getAmount() == 1000 && api.getFluidTankInfo(h.getLevel(), abs, 0).getAmount() == 2000, "1000 out of 3000");
        h.succeed();
    }
}
