package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.crop.IPlanter;
import com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.455 (PROJECT DYNAMO): the work follows the energy that is paid. A short supply slows a machine down and costs no more,
 * a power cut keeps the progress, the generator gives its rated output at once, and no way from EU through heat or motion back
 * to EU gives more than went in. A dry boiler holds its temperature, a wind rotor that nobody uses does not wear, and the
 * Crop Harvester pays what it owes. The machines are reached by reflection where core has no type for them.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111455GameTests {
    private Round111455GameTests() {}

    private static final int INPUT = 0, OUTPUT = 2, UPGRADE = 3;

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static ItemStack item(String path) { return Round33GameTests.item(path); }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
    }

    private static BlockEntity place(GameTestHelper h, BlockPos at, String path) {
        h.setBlock(at, block(path));
        return h.getBlockEntity(at);
    }

    private static BlockEntity place(GameTestHelper h, BlockPos at, String path, Direction facing) {
        h.setBlock(at, block(path).defaultBlockState().setValue(BlockStateProperties.FACING, facing));
        return h.getBlockEntity(at);
    }

    /** Runs the static tick of the machine's own class {@code n} times. */
    private static void tick(GameTestHelper h, BlockEntity be, int n) {
        for (int i = 0; i < n; i++)
            call(be.getClass(), "tick", h.getLevel(), be.getBlockPos(), h.getLevel().getBlockState(be.getBlockPos()), be);
    }

    private static long energy(BlockEntity be) { return ((AbstractEnergyBlockEntity) be).getEnergyStorageInternal().getAmount(); }

    private static void setEnergy(BlockEntity be, long eu) { ((AbstractEnergyBlockEntity) be).getEnergyStorageInternal().setEnergy(eu); }

    /** A macerator with 64 stone and {@code overclockers}. */
    private static AbstractProcessingMachineBlockEntity macerator(GameTestHelper h, BlockPos at, int overclockers) {
        var m = (AbstractProcessingMachineBlockEntity) place(h, at, "producer/block_powder_elc");
        h.assertTrue(m.getItemHandler().insertItem(INPUT, new ItemStack(Items.STONE, 64), false).isEmpty(), "stone was refused");
        if (overclockers > 0) h.assertTrue(m.getItemHandler().insertItem(UPGRADE,
            item("upgrade/overclocker_upgrade").copyWithCount(overclockers), false).isEmpty(), "the overclockers were refused");
        return m;
    }

    private static boolean made(AbstractProcessingMachineBlockEntity m) { return !m.getItemHandler().getStackInSlot(OUTPUT).isEmpty(); }

    /**
     * 40 % of the rated power: the machine works in every tick, takes more than twice as long, and the operation costs what it costs
     * at full power (before, it stood still and waited for a full tick). Four overclockers, about 10 EU/t: a machine pays whole EU,
     * so the share of a 2 EU/t machine cannot be this fine.
     */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 400)
    public static void aShortSupplySlowsTheWorkAtTheSameEnergy(GameTestHelper h) {
        var full = macerator(h, new BlockPos(1, 2, 1), 4);
        var thin = macerator(h, new BlockPos(3, 2, 3), 4);
        double[] carry = {0}, total = {-1, -1};
        long[] begun = {-1, -1}, ended = {-1, -1};
        h.onEachTick(() -> {
            long now = h.getTick();
            var both = new AbstractProcessingMachineBlockEntity[] {full, thin};
            for (int i = 0; i < 2; i++) {
                if (begun[i] < 0 && both[i].isWorking()) begun[i] = now;
                if (ended[i] < 0 && made(both[i])) {
                    ended[i] = now;
                    total[i] = both[i].runMeter().total();
                }
            }
            if (begun[1] >= 0 && ended[1] < 0) {
                h.assertTrue(thin.isWorking(), "the machine stood still at 40 % of its power, tick " + now);
                h.assertTrue(thin.isSupplyLimited(), "a machine at 40 % does not say that its supply is short, tick " + now);
            }
            if (ended[0] >= 0 && ended[1] >= 0) {
                long need = full.getEffectiveEnergyPerTick(), fast = ended[0] - begun[0], slow = ended[1] - begun[1];
                h.assertTrue(slow > 2 * fast, "40 % of the power took " + slow + " ticks, full power " + fast);
                // a payment is one tick of energy at most, and both machines end inside a tick
                h.assertTrue(total[0] > 0 && Math.abs(total[0] - total[1]) <= 2 * need,
                    "one operation cost " + total[1] + " EU at 40 % and " + total[0] + " EU at full power");
                h.succeed();
                return;
            }
            setEnergy(full, full.getEnergyStorageInternal().getCapacity());
            carry[0] += thin.getEffectiveEnergyPerTick() * 0.4;
            long whole = (long) carry[0];
            carry[0] -= whole;
            setEnergy(thin, energy(thin) + whole);
        });
    }

    /** No power for 40 ticks: the machine stops, keeps its progress, and ends the same operation for the same energy. */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 320)
    public static void aPowerCutKeepsTheProgress(GameTestHelper h) {
        var m = macerator(h, new BlockPos(2, 2, 2), 0);
        int[] kept = {-1};
        h.onEachTick(() -> {
            long now = h.getTick();
            boolean cut = now >= 60 && now < 100;
            if (now == 65) {
                kept[0] = m.getProgress();
                h.assertTrue(kept[0] >= 50, "only " + kept[0] + " of " + m.getMaxProgress() + " after 60 ticks");
            }
            if (now >= 65 && now < 100) {
                h.assertTrue(!m.isWorking(), "the machine works without energy, tick " + now);
                h.assertTrue(m.getProgress() == kept[0], "the progress went from " + kept[0] + " to " + m.getProgress() + " without energy");
            }
            if (made(m)) {
                // 200 ticks of work: about 188 with the bonus of running on, and the 40 without energy; from the start again it is 288
                h.assertTrue(now > 200 && now < 260, "the operation ended at tick " + now);
                double eu = m.runMeter().total();
                h.assertTrue(eu > 360 && eu < 390, "the operation with a power cut cost " + eu + " EU, about 376 without one");
                h.succeed();
                return;
            }
            setEnergy(m, cut ? 0 : m.getEnergyStorageInternal().getCapacity());
        });
    }

    /** The generator gives its rated 16 EU/t in the first tick of the fire; before it warmed up from nothing. */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 20)
    public static void theGeneratorGivesItsRatedOutputAtOnce(GameTestHelper h) {
        BlockEntity be = place(h, new BlockPos(1, 2, 1), "generator/block_thermal_generator");
        call(call(be, "getItemHandler"), "setStackInSlot", 0, new ItemStack(Items.COAL, 2));
        Class<?> type = Round33GameTests.common("blockentity.mio_icif_Thermal_Generator");
        var state = h.getLevel().getBlockState(be.getBlockPos());
        call(type, "tickThermal", h.getLevel(), be.getBlockPos(), state, be);
        long first = energy(be);
        h.assertTrue(first == 16, "the first tick gave " + first + " EU");
        for (int i = 0; i < 9; i++) call(type, "tickThermal", h.getLevel(), be.getBlockPos(), h.getLevel().getBlockState(be.getBlockPos()), be);
        long ten = energy(be);
        h.assertTrue(ten >= 160 && ten <= 200, "ten ticks gave " + ten + " EU");
        h.succeed();
    }

    /**
     * EU to motion and back: the best kinetic generator behind an electric one gives 0.9 of the EU back (0.1.11.460; 0.96 in
     * 0.1.11.455, 1.8 times before). The
     * two stand side by side, so what the generator makes goes back into the motor: a closed loop, which must run down.
     */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 100)
    public static void aMotorAndAGeneratorLoseEnergy(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 2);
        BlockEntity generator = place(h, at, "generator/block_twin_turbo_kinetic_generator", Direction.EAST);
        BlockEntity motor = place(h, at.east(), "kugenerator/block_kinetic_generator_elc", Direction.WEST);
        var slots = ((AbstractProcessingMachineBlockEntity) motor).getItemHandler();
        for (int slot = 1; slot <= 10; slot++)
            h.assertTrue(slots.insertItem(slot, item("resource/item_motor"), false).isEmpty(), "motor " + slot + " was refused");
        setEnergy(motor, 40_000);
        h.runAfterDelay(60, () -> {
            double ku = (long) call(motor, "scexStoredKinetic") + ((IKineticStorage) call(generator, "getKineticStorage")).getKineticStored();
            double made = ((AbstractEnergyBlockEntity) generator).runReport().total();
            // the motor paid what it had and what came back to it; 2 KU of an EU are still on the way
            double paid = 40_000 - energy(motor) + made - energy(generator) - ku / 2;
            double left = energy(motor) + energy(generator) + ku / 2;
            h.assertTrue(paid > 5_000, "the motor used " + paid + " EU in 60 ticks");
            h.assertTrue(left < 40_000, "EU from nothing: 40000 EU became " + left);
            h.assertTrue(Math.abs(made / paid - 0.9) < 0.005, "the way back gave " + made + " EU of " + paid);
            h.succeed();
        });
    }

    /** What one tick of an electric heater with ten coils pays and makes with {@code consumer} in front: {EU, HU}. */
    private static double[] heaterTick(GameTestHelper h, BlockPos at, String consumer, ItemStack input) {
        // a boiler takes heat on every side but its front
        BlockEntity user = place(h, at, consumer, consumer.endsWith("steam_generator") ? Direction.NORTH : Direction.SOUTH);
        if (!input.isEmpty()) call(call(user, "getItemHandler"), "setStackInSlot", 0, input);
        BlockEntity heater = place(h, at.south(), "hugenerator/block_heat_generator_elc", Direction.NORTH);
        var coils = ((AbstractProcessingMachineBlockEntity) heater).getItemHandler();
        for (int slot = 1; slot <= 10; slot++)
            h.assertTrue(coils.insertItem(slot, item("resource/item_coil"), false).isEmpty(), "coil " + slot + " was refused");
        setEnergy(heater, 2_000);
        tick(h, heater, 1);
        long given = ((IMioIcifCapabilities.IHeatStorage) user).getHeatStored();
        h.assertTrue(given > 0, consumer + " took no heat");
        return new double[] {2_000 - energy(heater), given + ((IMioIcifCapabilities.IHeatStorage) heater).getHeatStored()};
    }

    /** Electric heat: 1 HU of an EU for a furnace and a basic Stirling, 0.6 for an advanced one, 0.5 for a boiler. */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 20)
    public static void electricHeatIsDearerForAnEngine(GameTestHelper h) {
        String[] users = {"generator/block_stirling_generator", "producer/block_blast_furnace", "generator/block_advanced_stirling_generator", "producer/block_steam_generator"};
        double[] price = {1, 1, 0.6, 0.5};
        for (int i = 0; i < users.length; i++) {
            double[] paid = heaterTick(h, new BlockPos(1 + 2 * (i % 2), 2, 1 + 2 * (i / 2)), users[i], i == 1 ? new ItemStack(Items.DEEPSLATE_IRON_ORE, 8) : ItemStack.EMPTY);
            h.assertTrue(paid[1] == 160, "ten coils made " + paid[1] + " HU for " + users[i]);
            h.assertTrue(Math.abs(paid[1] / paid[0] - price[i]) < 0.005, users[i] + " got " + paid[1] + " HU of " + paid[0] + " EU");
        }
        double back = (double) ArmoryServiceGameTests.field(Round33GameTests.common("blockentity.generator.mio_icif_stirling_generator"), "EU_PER_HU");
        h.assertTrue(back < 1, "EU from nothing in a basic Stirling Generator: " + back);
        h.succeed();
    }

    /** A supply of 1 EU/t makes heat for a boiler at half a HU a tick: what is too little for a HU waits, it is not lost. */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 60)
    public static void aTrickleOfPowerStillHeats(GameTestHelper h) {
        BlockEntity boiler = dryBoiler(h, new BlockPos(1, 2, 1), 50);
        BlockEntity heater = h.getBlockEntity(new BlockPos(1, 2, 2));
        setEnergy(heater, 0);
        for (int i = 0; i < 40; i++) {
            setEnergy(heater, 1);
            tick(h, heater, 1);
            h.assertTrue(energy(heater) == 0, "the heater left its EU in tick " + i);
        }
        long given = ((IMioIcifCapabilities.IHeatStorage) boiler).getHeatStored() + ((IMioIcifCapabilities.IHeatStorage) heater).getHeatStored();
        h.assertTrue(given == 20, "40 EU gave " + given + " HU");
        h.succeed();
    }

    /** The work of a pump in a save of before 0.1.11.455 goes on where it was, against the new length. */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 20)
    public static void anOldPumpGoesOn(GameTestHelper h) {
        BlockEntity pump = place(h, new BlockPos(1, 2, 1), "producer/block_pump_elc");
        var registries = h.getLevel().registryAccess();
        String key = (String) ArmoryServiceGameTests.field(pump.getClass(), "SAVE_KEY");
        CompoundTag tag = pump.saveWithoutMetadata(registries), own = tag.getCompound(key);
        own.remove("WorkTime");
        own.putInt("PaidWork", 15);   // of 20
        tag.put(key, own);
        pump.loadWithComponents(tag, registries);
        h.assertTrue((int) call(pump, "getPaidWork") == 9, "15 of 20 ticks became " + call(pump, "getPaidWork") + " of 12");
        own = pump.saveWithoutMetadata(registries).getCompound(key);
        h.assertTrue(own.getInt("PaidWork") == 9 && own.getInt("WorkTime") == 12, "saved as " + own);
        h.succeed();
    }

    /** A boiler without water at {@code heat} °C and 0 bar, and an electric heater that pushes 160 HU/t (0.32 °C) into its back. */
    private static BlockEntity dryBoiler(GameTestHelper h, BlockPos at, float heat) {
        BlockEntity boiler = place(h, at, "producer/block_steam_generator", Direction.NORTH);
        CompoundTag tag = boiler.saveWithoutMetadata(h.getLevel().registryAccess());
        tag.putInt("pressure", 0);
        tag.putInt("inputMB", 0);
        tag.putFloat("systemHeat", heat);
        boiler.loadWithComponents(tag, h.getLevel().registryAccess());
        BlockEntity heater = place(h, at.south(), "hugenerator/block_heat_generator_elc", Direction.NORTH);
        var coils = ((AbstractProcessingMachineBlockEntity) heater).getItemHandler();
        for (int slot = 1; slot <= 10; slot++) coils.insertItem(slot, item("resource/item_coil"), false);
        h.onEachTick(() -> setEnergy(heater, 10_000));
        return boiler;
    }

    private static float boilerHeat(GameTestHelper h, BlockEntity boiler) {
        return boiler.saveWithoutMetadata(h.getLevel().registryAccess()).getFloat("systemHeat");
    }

    /**
     * The thermostat: 20 °C above the boiling point (100 °C at 0 bar) a boiler takes no more heat, thus one without water stays
     * there and does not blow up at 500 °C. A hotter one, whose pressure was turned down, cools. The heat comes from an electric
     * heater, which pushes it: the line has to hold for heat that is given as well as for heat that the boiler asks for.
     */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 260)
    public static void aDryBoilerHoldsItsTemperature(GameTestHelper h) {
        BlockPos dry = new BlockPos(1, 2, 1), hot = new BlockPos(3, 2, 1);
        BlockEntity first = dryBoiler(h, dry, 118), second = dryBoiler(h, hot, 400);
        h.runAfterDelay(200, () -> {
            h.assertTrue(h.getBlockEntity(dry) == first && h.getBlockEntity(hot) == second, "a boiler without water blew up");
            float at = boilerHeat(h, first), cooled = boilerHeat(h, second);
            h.assertTrue(at > 119.5F && at < 121, "the boiler without water is at " + at + " °C, the thermostat at 120 °C");
            h.assertTrue(cooled < 400, "a boiler far above its thermostat still takes heat: " + cooled + " °C");
            h.succeed();
        });
    }

    /** A rotor that turns for nobody does not wear; with a taker it loses a point every 32 ticks, as before. */
    @GameTest(template = "empty", batch = "round111455", timeoutTicks = 20)
    public static void anUnusedWindRotorDoesNotWear(GameTestHelper h) {
        BlockEntity wind = place(h, new BlockPos(2, 2, 2), "kugenerator/block_wind_kinetic_generator");
        call(wind, "setRotorStack", item("rotors/item_carbon_rotor"));
        // a steady 100 KU/t: the wind of the test world is not asked in these ticks
        ArmoryServiceGameTests.set(wind, "phased", true);
        ArmoryServiceGameTests.set(wind, "ticksUntilUpdate", 100_000);
        ArmoryServiceGameTests.set(wind, "currentKineticOutput", 100);
        tick(h, wind, 128);
        int idle = ((ItemStack) call(wind, "getRotorStack")).getDamageValue();
        h.assertTrue((boolean) call(wind, "canExtractKinetic"), "the rotor does not turn");
        h.assertTrue(idle == 0, "nobody took a KU and the rotor lost " + idle + " points");
        for (int i = 0; i < 128; i++) {
            long taken = ((IMioIcifCapabilities.IKineticStorage) wind).extractKinetic(100, false);
            h.assertTrue(taken == 100, "the generator gave " + taken + " KU");
            tick(h, wind, 1);
        }
        int used = ((ItemStack) call(wind, "getRotorStack")).getDamageValue();
        h.assertTrue(used == 4, "128 ticks of use cost the rotor " + used + " points");
        h.succeed();
    }

    private static long owed(GameTestHelper h, BlockEntity harvester) {
        return harvester.saveWithoutMetadata(h.getLevel().registryAccess()).getLong("HarvestOwed");
    }

    /** The items in the machine: the harvest above comes as stacks of one item. */
    private static int items(BlockEntity harvester) {
        var slots = ((AbstractProcessingMachineBlockEntity) harvester).getItemHandler();
        int count = 0;
        for (int slot = 0; slot < slots.getSlots(); slot++) count += slots.getStackInSlot(slot).getCount();
        return count;
    }

    /**
     * A harvest dearer than the energy in store leaves a debt (it was given away before). The debt is saved, and it is paid
     * before the next harvest: with less than the debt and 12 EU nothing is reaped.
     */
    @GameTest(template = "reactor_loop", batch = "round111455", timeoutTicks = 20)
    public static void theHarvesterPaysWhatItOwes(GameTestHelper h) {
        BlockPos cropPos = new BlockPos(3, 2, 2);
        BlockEntity harvester = place(h, new BlockPos(6, 3, 6), "producer/block_harvest_elc");
        h.setBlock(cropPos.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
        h.setBlock(cropPos, block("crop/stick"));
        IPlanter crop = (IPlanter) h.getBlockEntity(cropPos);
        crop.setPlant(MioIcifAPI.instance().getCropAPI().getPlant("mio_icif", "stickreed"));
        crop.setGrowthStage(4);
        crop.setYield(31);
        // a seed that gives two stacks or more, as in CropAlignmentGameTests
        double chance = Math.pow(0.95, 4) * Math.pow(1.03, 31);
        long seed = 0;
        int expected;
        do {
            seed++;
            expected = Math.max(0, (int) Math.round(RandomSource.create(seed).nextGaussian() * chance * 0.6827 + chance));
        } while (expected < 2);

        setEnergy(harvester, 13);
        h.getLevel().random.setSeed(seed);
        BlockPos target = h.absolutePos(cropPos);
        h.assertTrue((boolean) call(harvester, "tryHarvestCropStick", h.getLevel(), target), "13 EU did not start a harvest");
        long debt = 12L * expected - 13;
        h.assertTrue(energy(harvester) == 0 && owed(h, harvester) == debt,
            expected + " stacks for 13 EU: " + energy(harvester) + " EU left, " + owed(h, harvester) + " EU owed, expected " + debt);

        // the debt is in the save
        CompoundTag saved = harvester.saveWithoutMetadata(h.getLevel().registryAccess());
        harvester.loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(owed(h, harvester) == debt, "the debt was lost in the save: " + owed(h, harvester));

        int before = items(harvester);
        crop.setGrowthStage(4);
        setEnergy(harvester, debt + 11);
        h.assertTrue(!(boolean) call(harvester, "tryHarvestCropStick", h.getLevel(), target), "it reaped before it had paid");
        h.assertTrue(owed(h, harvester) == 0 && energy(harvester) == 11,
            "the debt of " + debt + " EU: " + owed(h, harvester) + " EU still owed, " + energy(harvester) + " EU left of " + (debt + 11));
        h.assertTrue(crop.getGrowthStage() == 4 && items(harvester) == before, "a harvest that was not paid changed the crop");

        setEnergy(harvester, 1_000);
        h.getLevel().random.setSeed(seed);
        h.assertTrue((boolean) call(harvester, "tryHarvestCropStick", h.getLevel(), target), "no harvest with 1,000 EU and no debt");
        h.assertTrue(energy(harvester) == 1_000 - 12L * expected, "the next harvest cost " + (1_000 - energy(harvester)) + " EU");
        h.assertTrue(items(harvester) == before + expected, "the harvester lost or doubled a product");
        h.succeed();
    }
}
