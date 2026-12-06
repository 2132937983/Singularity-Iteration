package example.sicore;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class MachineStackingGameTests {
    private static final BlockPos MACHINE = new BlockPos(2, 2, 2);
    private static final String THERMAL = "generator/block_thermal_generator";
    private static final String FURNACE = "producer/block_furnace_elc";
    private static final String GEOMAGNETIC = "generator/block_geomagnetic_generator";
    private static final String PUMP = "producer/block_pump_elc";
    private static final String STEAM = "producer/block_steam_generator";
    private static final String FURNACE_TEMPERATURE = "furnace_temperature";

    private MachineStackingGameTests() {}

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 350)
    public static void aColdThermalGeneratorStacksWithACraftedOne(GameTestHelper h) {
        var level = h.getLevel();
        var registries = level.registryAccess();
        var recipe = (CraftingRecipe) level.getRecipeManager()
            .byKey(ResourceLocation.fromNamespaceAndPath("mio_icif", "shaped_22_thermal_generator_2")).orElseThrow().value();
        var ingredients = CraftingInput.of(1, 3, List.of(Round33GameTests.item("normal/item_bat_lev0"),
            Round33GameTests.item("producer/block_machine_hull_basic"), new ItemStack(Items.FURNACE)));
        h.assertTrue(recipe.matches(ingredients, level), "The real thermal generator recipe did not match");
        ItemStack fresh = recipe.assemble(ingredients, registries);
        h.assertTrue(fresh.is(Round33GameTests.item(THERMAL).getItem()), "The recipe produced a different item");

        ServerPlayer player = player(h);
        place(h, player, fresh.copy());
        h.startSequence().thenIdle(305).thenExecute(() -> {
            var machine = machine(h);
            CompoundTag oldData = machine.saveCustomOnly(registries);
            h.assertTrue(oldData.getLong("ChartIndex") != Long.MIN_VALUE && sampledColdChart(oldData.getByteArray("ChartHeat")),
                "The idle generator did not record a cold chart sample");
            // The 0.1.11.354 wrench stripped these inherited fields and preserved the chart.
            List.of("scex_fe_uncertain_output", "is_power_source", "power_output", "cable_tier", "remote_disabled")
                .forEach(oldData::remove);
            oldData.putLong("energy", machine.getEnergyStorageInternal().getAmount());
            var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(machine.getType());
            oldData.putString("id", type.toString());
            ItemStack legacy = fresh.copy();
            legacy.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(oldData));
            h.assertTrue(!ItemStack.isSameItemSameComponents(fresh, legacy), "The legacy item did not carry machine data");
            ItemStack loaded = reload(h, legacy);

            ItemStack recovered = dismantle(h, player);
            h.assertTrue(ItemStack.isSameItemSameComponents(fresh, recovered), "The cold dismantled generator retained item data");
            h.assertTrue(ItemStack.isSameItemSameComponents(fresh, loaded),
                "The legacy cold generator retained item data after loading: " + loaded.get(DataComponents.BLOCK_ENTITY_DATA));
            var inventory = new ItemStackHandler(1);
            inventory.setStackInSlot(0, fresh);
            h.assertTrue(inventory.insertItem(0, recovered, false).isEmpty()
                && inventory.insertItem(0, loaded, false).isEmpty()
                && inventory.getStackInSlot(0).getCount() == 3, "Fresh, dismantled and loaded generators did not stack in one slot");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 40)
    public static void aWrenchedThermalGeneratorKeepsItsWorkingState(GameTestHelper h) {
        ItemStack fresh = Round33GameTests.item(THERMAL);
        ServerPlayer player = player(h);
        place(h, player, fresh.copy());
        var machine = machine(h);
        machine.getEnergyStorageInternal().setEnergy(1234);
        machine.setLoadPriority(LoadPriority.CRITICAL);
        machine.setItem(0, new ItemStack(Items.COAL, 3));

        h.startSequence().thenIdle(6).thenExecute(() -> {
            var registries = h.getLevel().registryAccess();
            CompoundTag before = machine.saveCustomOnly(registries);
            EnergyAmount energy = machine.getEnergyStorageInternal().scexExactAmount();
            ItemStack fuel = machine.getItem(0).copy();
            h.assertTrue(energy.whole() >= 1234 && energy.fraction() > 0 && fuel.getCount() == 2
                && before.getDouble("Heat") > 0 && before.getDouble("BurnLeft") > 0, "The generator never began firing");

            ItemStack recovered = reload(h, dismantle(h, player));
            h.assertTrue(!ItemStack.isSameItemSameComponents(fresh, recovered), "The working generator stacked with a fresh one");
            h.assertTrue(drops(h).isEmpty(), "The fuel was dropped separately from the generator");
            place(h, player, recovered);

            var restored = machine(h);
            var after = restored.saveCustomOnly(registries);
            h.assertTrue(energy.equals(restored.getEnergyStorageInternal().scexExactAmount()), "Placement lost whole or fractional energy");
            h.assertTrue(ItemStack.matches(restored.getItem(0), fuel), "Placement lost the generator's fuel inventory");
            h.assertTrue(restored.loadPriority() == LoadPriority.CRITICAL, "Placement lost the nondefault priority");
            h.assertTrue(after.getDouble("Heat") == before.getDouble("Heat")
                && after.getDouble("BurnLeft") == before.getDouble("BurnLeft"), "Placement lost the generator's heat or remaining burn time");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 25)
    public static void aColdElectricFurnaceStacksWithAFreshOne(GameTestHelper h) {
        assertIdleMachineStacks(h, FURNACE, "furnace_temperature_time");
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 25)
    public static void anIdleGeomagneticGeneratorStacksWithAFreshOne(GameTestHelper h) {
        assertIdleMachineStacks(h, GEOMAGNETIC, "CurrentTick");
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 70)
    public static void aWrenchedElectricFurnaceKeepsItsResidualHeat(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        ItemStack fresh = Round33GameTests.item(FURNACE);
        ServerPlayer player = player(h);
        place(h, player, fresh.copy());
        var furnace = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(MACHINE);
        furnace.getEnergyStorageInternal().setEnergy(280);
        var items = (IItemHandlerModifiable) furnace.getItemHandler();
        items.setStackInSlot(0, new ItemStack(Items.BEEF));

        h.startSequence().thenIdle(40).thenExecute(() -> {
            double warm = furnace.saveCustomOnly(registries).getDouble(FURNACE_TEMPERATURE);
            h.assertTrue(warm > 250, "The powered furnace did not heat enough to cook: " + warm);
            items.setStackInSlot(0, ItemStack.EMPTY);
            furnace.getEnergyStorageInternal().setEnergy(0);
            h.assertTrue(furnace.getEnergyStorageInternal().scexExactAmount().isZero(), "The test furnace still had charge");

            ItemStack recovered = reload(h, dismantle(h, player));
            h.assertTrue(!ItemStack.isSameItemSameComponents(fresh, recovered), "The uncharged but hot furnace stacked with a fresh furnace");
            place(h, player, recovered);
            double restored = h.getBlockEntity(MACHINE).saveCustomOnly(registries).getDouble(FURNACE_TEMPERATURE);
            h.assertTrue(restored > 250 && Math.abs(restored - warm) < 1.0,
                "Re-placing the furnace changed its useful residual heat from " + warm + " to " + restored);
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 25)
    public static void aWrenchedPumpKeepsFluidAndSettingsAndTakesItsNewOwner(GameTestHelper h) {
        var level = h.getLevel();
        var registries = level.registryAccess();
        ItemStack fresh = Round33GameTests.item(PUMP);
        ServerPlayer owner = player(h);
        place(h, owner, fresh.copy());
        var pump = (AbstractEnergyBlockEntity) h.getBlockEntity(MACHINE);
        var snapshot = pump.saveCustomOnly(registries);
        h.assertTrue(snapshot.getCompound("scex_pump_v1").getCompound("ActionOwner").getUUID("uuid").equals(owner.getUUID()),
            "Placing the pump did not record its owner");
        ItemStack loaded = reload(h, legacyIdleItem(fresh, pump, snapshot));
        ItemStack recovered = dismantle(h, owner);
        h.assertTrue(ItemStack.isSameItemSameComponents(fresh, loaded) && ItemStack.isSameItemSameComponents(fresh, recovered),
            "An empty pump kept its old placer in the item: " + loaded.get(DataComponents.BLOCK_ENTITY_DATA)
                + " / " + recovered.get(DataComponents.BLOCK_ENTITY_DATA));

        place(h, owner, recovered);
        pump = (AbstractEnergyBlockEntity) h.getBlockEntity(MACHINE);
        h.assertTrue((boolean) Round33GameTests.call(pump, "handleButton", 0)
            && (boolean) Round33GameTests.call(pump, "handleButton", 5), "The pump did not accept its discharge and keep-level settings");
        BlockPos position = h.absolutePos(MACHINE);
        var port = level.getCapability(Capabilities.FluidHandler.BLOCK, position, Direction.UP);
        h.assertTrue(port != null && port.fill(new FluidStack(Fluids.WATER, 1234), FluidAction.EXECUTE) == 1234,
            "The pump did not accept water through its fluid capability");
        ItemStack full = reload(h, dismantle(h, owner));
        h.assertTrue(!ItemStack.isSameItemSameComponents(fresh, full), "The configured pump with water stacked with an empty one");

        ServerPlayer nextOwner = player(h);
        place(h, nextOwner, full);
        var restored = h.getBlockEntity(MACHINE);
        var restoredData = restored.saveCustomOnly(registries).getCompound("scex_pump_v1");
        h.assertTrue(restoredData.getCompound("ActionOwner").getUUID("uuid").equals(nextOwner.getUUID()),
            "The re-placed pump did not take its new owner's UUID");
        h.assertTrue((boolean) Round33GameTests.call(restored, "discharging") && restoredData.getInt("Keep") == 10,
            "Restoring the pump lost the discharge mode or keep level");
        var restoredPort = level.getCapability(Capabilities.FluidHandler.BLOCK, position, Direction.UP);
        h.assertTrue(restoredPort != null, "The restored pump had no fluid capability");
        FluidStack fluid = restoredPort.getFluidInTank(0);
        h.assertTrue(fluid.getFluid() == Fluids.WATER && fluid.getAmount() == 1234, "Restoring the pump changed its stored water");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "machine_stacking", timeoutTicks = 30)
    public static void aSteamGeneratorStacksAtAmbientAndKeepsAddedHeat(GameTestHelper h) {
        var level = h.getLevel();
        var registries = level.registryAccess();
        var heat = MioIcifAPI.instance().getHeatAPI();
        BlockPos position = h.absolutePos(MACHINE);
        ItemStack fresh = Round33GameTests.item(STEAM);
        ServerPlayer player = player(h);
        place(h, player, fresh.copy());

        h.runAfterDelay(3, () -> {
            float ambient = h.getBlockEntity(MACHINE).saveCustomOnly(registries).getFloat("systemHeat");
            h.assertTrue(ambient == 25.0F || ambient == 45.0F, "The fixture did not reach an ambient temperature above the item default: " + ambient);
            ItemStack recovered = dismantle(h, player);
            h.assertTrue(ItemStack.isSameItemSameComponents(fresh, recovered),
                "An unheated steam generator kept its biome temperature in the item: " + recovered.get(DataComponents.BLOCK_ENTITY_DATA));

            place(h, player, recovered);
            h.assertTrue(heat.insertHeat(level, position, 1200L, false) == 1200L, "The steam generator did not accept the test heat");
            h.runAfterDelay(3, () -> {
                long buffered = heat.getHeatStorage(level, position).orElseThrow().getHeatStored();
                float warm = h.getBlockEntity(MACHINE).saveCustomOnly(registries).getFloat("systemHeat");
                h.assertTrue(buffered == 0 && warm > ambient + 0.25F,
                    "The heat had not reached the boiler chamber: " + buffered + " HU buffered, temperature " + warm);
                ItemStack heated = reload(h, dismantle(h, player));
                h.assertTrue(!ItemStack.isSameItemSameComponents(fresh, heated), "The heated steam generator stacked with a fresh one");
                place(h, player, heated);
                float restored = h.getBlockEntity(MACHINE).saveCustomOnly(registries).getFloat("systemHeat");
                h.assertTrue(Math.abs(restored - warm) < 0.05F,
                    "Restoring the steam generator changed its temperature from " + warm + " to " + restored);
                h.succeed();
            });
        });
    }

    private static void assertIdleMachineStacks(GameTestHelper h, String path, String clock) {
        ItemStack fresh = Round33GameTests.item(path);
        ServerPlayer player = player(h);
        place(h, player, fresh.copy());
        h.startSequence().thenIdle(5).thenExecute(() -> {
            var machine = (AbstractEnergyBlockEntity) h.getBlockEntity(MACHINE);
            var snapshot = machine.saveCustomOnly(h.getLevel().registryAccess());
            h.assertTrue(snapshot.getLong(clock) > 0 && machine.getEnergyStorageInternal().scexExactAmount().isZero(),
                "The machine did not tick without gaining energy: " + path);

            ItemStack legacy = legacyIdleItem(fresh, machine, snapshot);
            h.assertTrue(!ItemStack.isSameItemSameComponents(fresh, legacy), "The legacy fixture did not carry machine data: " + path);
            ItemStack loaded = reload(h, legacy);
            ItemStack recovered = dismantle(h, player);
            h.assertTrue(ItemStack.isSameItemSameComponents(fresh, recovered),
                "Dismantling an idle " + path + " kept item data: " + recovered.get(DataComponents.BLOCK_ENTITY_DATA));
            h.assertTrue(ItemStack.isSameItemSameComponents(fresh, loaded),
                "Loading the legacy " + path + " kept item data: " + loaded.get(DataComponents.BLOCK_ENTITY_DATA));
        }).thenSucceed();
    }

    private static ItemStack legacyIdleItem(ItemStack fresh, AbstractEnergyBlockEntity machine, CompoundTag snapshot) {
        // The 0.1.11.355 wrench removed inherited runtime bookkeeping but kept these machines' clocks.
        List.of("scex_fe_uncertain_output", "is_power_source", "power_output", "cable_tier", "remote_disabled",
            "progress", "is_working", "scex_work_cycle", "scex_item_output_pending", "scex_item_input_pending",
            "scex_fluid_output_pending", "scex_fluid_input_pending", "scex_machine_action_owner").forEach(snapshot::remove);
        if (machine instanceof AbstractGeneratorBlockEntity) snapshot.remove("BurnDuration");
        snapshot.putLong("energy", machine.getEnergyStorageInternal().getAmount());
        snapshot.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(machine.getType()).toString());
        ItemStack legacy = fresh.copy();
        legacy.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(snapshot));
        return legacy;
    }

    private static boolean sampledColdChart(byte[] chart) {
        for (byte sample : chart) {
            if (sample == 1) return true;
        }
        return false;
    }

    private static ServerPlayer player(GameTestHelper h) {
        h.setBlock(MACHINE.below(), Blocks.STONE);
        var player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 location = Vec3.atBottomCenterOf(h.absolutePos(MACHINE.south(2)));
        player.moveTo(location.x, location.y, location.z);
        return player;
    }

    private static AbstractGeneratorBlockEntity machine(GameTestHelper h) {
        return (AbstractGeneratorBlockEntity) h.getBlockEntity(MACHINE);
    }

    private static void place(GameTestHelper h, ServerPlayer player, ItemStack stack) {
        BlockPos ground = h.absolutePos(MACHINE.below());
        var item = stack.getItem();
        click(h, player, stack, ground, Direction.UP);
        h.assertTrue(h.getBlockState(MACHINE).getBlock().asItem() == item, "The machine could not be placed from " + item);
    }

    private static ItemStack dismantle(GameTestHelper h, ServerPlayer player) {
        var state = h.getBlockState(MACHINE);
        var item = state.getBlock().asItem();
        Direction front = state.getOptionalValue(BlockStateProperties.FACING)
            .orElseGet(() -> state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        click(h, player, Round33GameTests.item("item_tool_wrench"), h.absolutePos(MACHINE), front);
        h.assertTrue(h.getBlockState(MACHINE).isAir(), "Front-clicking with the SI wrench did not dismantle " + item);
        var machines = drops(h).stream().filter(drop -> drop.getItem().is(item)).toList();
        h.assertTrue(machines.size() == 1, "The wrench did not drop a single " + item + ": " + machines);
        ItemEntity drop = machines.getFirst();
        ItemStack recovered = drop.getItem().copy();
        drop.discard();
        return recovered;
    }

    private static void click(GameTestHelper h, ServerPlayer player, ItemStack stack, BlockPos pos, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 hit = Vec3.atCenterOf(pos).relative(face, 0.5);
        player.gameMode.useItemOn(player, h.getLevel(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
    }

    private static List<ItemEntity> drops(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(MACHINE)).inflate(1));
    }

    private static ItemStack reload(GameTestHelper h, ItemStack stack) {
        var registries = h.getLevel().registryAccess();
        return ItemStack.parseOptional(registries, (CompoundTag) stack.save(registries));
    }
}
