package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.generator.mio_icif_drop_generator;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_source_fluid;
import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_advanced;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_block_cutter;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fermenter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_regulator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_laser_tower;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_matter_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_metal_former_advanced;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_oil_refinery_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pump_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_scanner_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket.Goods;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket;
import com.miophas.singularity_iteration.common.machine.MachineVitalsTracker;
import com.miophas.singularity_iteration.common.machine.canner.CannerBlockEntity;
import com.miophas.singularity_iteration.common.machine.canner.CannerMode;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** 0.1.11.456: what a machine says about the goods in its window is what it really works on, and it does not say it over and over. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class MachineGoodsGameTests {
    private MachineGoodsGameTests() {}

    /** One machine at work; {@code makes}: it has a product that comes out for certain. */
    private static final class Shop {
        final String block;
        final Item piece;
        final boolean makes;
        StatefulBlockEntity machine;
        Item product;
        Goods told;
        boolean seen, made;
        int messages, looks, slot;

        Shop(String block, Item piece, boolean makes) { this.block = block; this.piece = piece; this.makes = makes; }

        /** Null when everything was right so far. */
        String missing() {
            return !seen ? block + " never showed its " + piece : makes && product == null ? block + " names no product" : makes && !made ? block + " never made the " + product + " it shows" : looks < 20 ? block + " worked too short" : null;
        }
    }

    private static List<Shop> shops() {
        return List.of(new Shop("producer/block_powder_elc", Items.IRON_ORE, true), new Shop("producer/block_powder_advanced_elc", Items.RAW_IRON, true),
            new Shop("producer/block_furnace_elc", Items.RAW_IRON, true), new Shop("producer/block_compressor_elc", Items.CLAY_BALL, true),
            new Shop("producer/block_compressor_advanced_elc", Items.CLAY_BALL, true), new Shop("producer/block_extractor_elc", Items.GRAVEL, true),
            new Shop("producer/block_recycler_elc", Items.COBBLESTONE, false), new Shop("producer/block_metal_former", Items.IRON_INGOT, true),
            new Shop("producer/block_metal_former_advanced", Items.COPPER_INGOT, true), new Shop("producer/block_centrifuge_elc", Items.COBBLESTONE, true),
            new Shop("producer/block_washer_elc", Items.GRAVEL, true), new Shop("producer/block_induction_elc", Items.RAW_IRON, true),
            new Shop("producer/block_blast_furnace_elc", Items.IRON_INGOT, true), new Shop("producer/block_blast_furnace", Items.IRON_INGOT, true),
            new Shop("producer/block_blast_furnace_advanced", Items.IRON_INGOT, true), new Shop("generator/block_thermal_generator", Items.COAL, false),
            new Shop("hugenerator/block_solid_heat_generator", Items.COAL, false), new Shop("producer/block_block_cutter", Items.IRON_BLOCK, true));
    }

    private static IItemHandler slots(Shop shop) {
        return switch (shop.machine) {
            case AbstractProcessingMachineBlockEntity m -> m.getItemHandler();
            case AbstractGeneratorBlockEntity m -> m.getItemHandler();
            case AbstractHeatBlockEntity m -> m.getItemHandler();
            default -> throw new IllegalArgumentException(shop.block);
        };
    }

    private static void feed(Shop shop, IFluidHandler tank) {
        // not a generator: with a full store it banks its fire
        if (shop.machine instanceof AbstractEnergyBlockEntity electric && !(shop.machine instanceof AbstractGeneratorBlockEntity)) electric.getEnergyStorageInternal().generateEnergyInternal(electric.getEnergyStorageInternal().getCapacity(), false);
        if (shop.machine instanceof mio_icif_blast_furnace f) { f.receiveHeat(1000, false); f.getAirTank().fill(new FluidStack(mio_icif_fluids.AIR.get(), 10_000), IFluidHandler.FluidAction.EXECUTE); }
        if (shop.machine instanceof mio_icif_blast_furnace_advanced f) {
            f.getHeatStorageCapability(null).setHeat(mio_icif_blast_furnace_advanced.HEAT_STORAGE_CAPACITY);
            f.getAirTank().fill(new FluidStack(mio_icif_fluids.AIR.get(), 100_000), IFluidHandler.FluidAction.EXECUTE);
        }
        if (tank != null) tank.fill(new FluidStack(Fluids.WATER, 10_000), IFluidHandler.FluidAction.EXECUTE);
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    public static void theWindowShowsWhatTheMachineWorksOn(GameTestHelper h) {
        List<Shop> shops = shops();
        for (int i = 0; i < shops.size(); i++) {
            Shop shop = shops.get(i);
            BlockPos at = new BlockPos(i % 3 * 2, 1 + i / 9 * 2, i / 3 % 3 * 2);
            h.setBlock(at, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", shop.block)).orElseThrow());
            shop.machine = (StatefulBlockEntity) h.getBlockEntity(at);
            IItemHandler slots = slots(shop);
            while (shop.slot < slots.getSlots() && !slots.isItemValid(shop.slot, new ItemStack(shop.piece))) shop.slot++;
            h.assertTrue(shop.slot < slots.getSlots(), shop.block + " does not take " + shop.piece);
            if (shop.machine instanceof mio_icif_block_cutter) ((IItemHandlerModifiable) slots).setStackInSlot(mio_icif_block_cutter.BLADE_SLOT, new ItemStack(si("resource/item_diamond_cut_blade")));
        }
        h.onEachTick(() -> {
            for (Shop shop : shops) {
                feed(shop, shop.block.contains("washer") ? h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, shop.machine.getBlockPos(), null) : null);
                var slots = (IItemHandlerModifiable) slots(shop);
                for (int s = 0; s < slots.getSlots() && shop.product != null; s++)
                    if (slots.getStackInSlot(s).is(shop.product)) { shop.made = true; slots.setStackInSlot(s, ItemStack.EMPTY); }
                if (slots.getStackInSlot(shop.slot).getCount() < 32) slots.setStackInSlot(shop.slot, new ItemStack(shop.piece, 64));
                long now = h.getLevel().getGameTime();
                if (now % MachineVitalsTracker.INTERVAL != 0 || shop.looks >= 40) continue;
                MachineVitals vitals = MachineVitalsTracker.read(shop.machine);
                h.assertTrue(vitals != null, shop.block + " fails when it is asked");
                Goods goods = vitals.status() == MachineStatus.RUNNING ? Goods.of(shop.machine.getBlockPos(), vitals, now) : null;
                if (goods == null || goods.piece() == null) continue;
                h.assertTrue(goods.piece() == shop.piece, shop.block + " works on " + shop.piece + " and shows " + goods.piece());
                shop.seen = true;
                shop.looks++;
                if (goods.product() != null) shop.product = goods.product();
                if (goods.follows(shop.told)) continue;
                shop.told = goods.measured(shop.told);
                shop.messages++;
            }
        });
        h.succeedWhen(() -> {
            List<String> missing = new ArrayList<>();
            for (Shop shop : shops) if (shop.missing() != null) missing.add(shop.missing());
            h.assertTrue(missing.isEmpty(), String.join("; ", missing));
            for (Shop shop : shops) h.assertTrue(shop.messages * 3 <= shop.looks, shop.block + " was told " + shop.messages + " times in " + shop.looks + " looks");
        });
    }

    // ------------------------------------------------------------------ machines that want more than one thing in a slot, each in a test of its own

    private static final BlockPos AT = new BlockPos(2, 1, 2);
    /** So often it must have said the right thing, and nothing else in between. */
    private static final int LOOKS = 8;

    private static Item si(String path) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", path)).orElseThrow(() -> new AssertionError("no item " + path)); }

    @SuppressWarnings("unchecked")
    private static <T extends StatefulBlockEntity> T place(GameTestHelper h, BlockPos at, String block) {
        h.setBlock(at, BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", block)).orElseThrow());
        return (T) h.getBlockEntity(at);
    }

    private static Direction facing(StatefulBlockEntity machine) {
        var state = machine.getBlockState();
        return state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING) : state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    /** Pours it in where the block takes it. */
    private static void pour(GameTestHelper h, StatefulBlockEntity machine, Fluid fluid, int mb) {
        for (int side = -1; side < 6; side++) {
            var tank = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, machine.getBlockPos(), side < 0 ? null : Direction.from3DDataValue(side));
            if (tank != null && tank.fill(new FluidStack(fluid, mb), IFluidHandler.FluidAction.EXECUTE) > 0) return;
        }
    }

    private static void drain(GameTestHelper h, StatefulBlockEntity tank) {
        h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, tank.getBlockPos(), Direction.UP).drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
    }

    private static void energy(AbstractEnergyBlockEntity machine, long eu) { machine.getEnergyStorageInternal().setStored(eu); }

    /** The machine is fed each tick and says of its window this and nothing else; {@code rests}: although it does not work. */
    private static void shows(GameTestHelper h, StatefulBlockEntity machine, boolean rests, Item piece, Fluid fluid, List<Item> cells, Runnable feed) {
        String name = BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()).getPath();
        int[] right = {0};
        String[] last = {"nothing"};
        h.onEachTick(() -> {
            feed.run();
            long now = h.getLevel().getGameTime();
            if (now % MachineVitalsTracker.INTERVAL != 0) return;
            MachineVitals vitals = MachineVitalsTracker.read(machine);
            h.assertTrue(vitals != null, name + " fails when it is asked");
            Goods goods = Goods.shown(vitals) ? Goods.of(machine.getBlockPos(), vitals, now) : null;
            last[0] = vitals.status() + " " + goods;
            if (goods == null || vitals.status() == MachineStatus.RUNNING == rests) return;
            h.assertTrue(goods.piece() == piece && goods.fluid() == fluid && goods.cells().equals(cells), name + " shows " + goods);
            right[0]++;
        });
        h.succeedWhen(() -> h.assertTrue(right[0] >= LOOKS, name + " was right " + right[0] + " times, last " + last[0]));
    }

    private static void works(GameTestHelper h, StatefulBlockEntity machine, Item piece, Fluid fluid, Runnable feed) { shows(h, machine, false, piece, fluid, List.of(), feed); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theCannerShowsWhatItMixes(GameTestHelper h) {
        CannerBlockEntity m = place(h, AT, "producer/block_canner_elc");
        m.setMode(CannerMode.MIX.getId());
        Item lapis = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:dusts/lapis"))).orElseThrow().get(0).value();
        var slots = (IItemHandlerModifiable) m.getItemHandler();
        works(h, m, lapis, mio_icif_fluids.DISTILLEDWATER.get(), () -> {
            energy(m, m.getEnergyStorageInternal().getCapacity());
            m.getInputFluidTank().fill(new FluidStack(mio_icif_fluids.DISTILLEDWATER.get(), 8000), IFluidHandler.FluidAction.EXECUTE);
            m.getOutputFluidTank().drain(8000, IFluidHandler.FluidAction.EXECUTE);
            slots.setStackInSlot(CannerBlockEntity.MATERIAL_SLOT, new ItemStack(lapis, 64));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theFermenterShowsItsMash(GameTestHelper h) {
        mio_icif_fermenter_elc m = place(h, AT, "producer/block_fermenter_elc");
        works(h, m, null, mio_icif_fluids.BIOMASS.get(), () -> {
            m.getHeatStorageCapability(null).setHeat(3000);
            m.getBiomassTank().fill(new FluidStack(mio_icif_fluids.BIOMASS.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
            m.getBiogasTank().drain(10_000, IFluidHandler.FluidAction.EXECUTE);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theRefineryShowsItsOil(GameTestHelper h) {
        mio_icif_oil_refinery_elc m = place(h, AT, "producer/block_oil_refinery_elc");
        works(h, m, null, mio_icif_fluids.CRUDEOIL.get(), () -> {
            energy(m, m.getEnergyStorageInternal().getCapacity());
            m.getInputTank().fill(new FluidStack(mio_icif_fluids.CRUDEOIL.get(), 1000), IFluidHandler.FluidAction.EXECUTE);
            m.getOutputTank().drain(10_000, IFluidHandler.FluidAction.EXECUTE);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theLatheShowsItsBlank(GameTestHelper h) {
        mio_icif_lathe m = place(h, AT, "producer/block_lathe");
        Item blank = si("normal/item_iron_turning_blanks");
        m.getItemHandler().setStackInSlot(mio_icif_lathe.TOOL_SLOT, new ItemStack(si("item_diamond_lathing_tool")));
        m.getItemHandler().setStackInSlot(mio_icif_lathe.LATHE_SLOT, new ItemStack(blank));
        works(h, m, blank, null, () -> h.getLevel().getCapability(IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, m.getBlockPos(), Direction.UP).receiveKinetic(2000, false));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void thePumpShowsWhatItDraws(GameTestHelper h) {
        mio_icif_pump_elc m = place(h, AT, "producer/block_pump_elc");
        StatefulBlockEntity source = place(h, AT.relative(facing(m)), "build/block_iron_tank");
        works(h, m, null, Fluids.LAVA, () -> {
            energy(m, m.getEnergyStorageInternal().getCapacity());
            pour(h, source, Fluids.LAVA, 4000);
        });
    }

    /** They pass all of it on in the same tick: the tank is empty whenever one looks. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theFluidDistributorShowsWhatRunsThrough(GameTestHelper h) {
        mio_icif_fluid_distributor_elc m = place(h, AT, "producer/block_fluid_distributor_elc");
        List<StatefulBlockEntity> takers = new ArrayList<>();
        for (Direction side : Direction.values()) takers.add(place(h, AT.relative(side), "build/block_iron_tank"));
        works(h, m, null, Fluids.WATER, () -> {
            takers.forEach(t -> drain(h, t));
            m.getFluidTank().fill(new FluidStack(Fluids.WATER, 60), IFluidHandler.FluidAction.EXECUTE);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theWeightedFluidDistributorShowsWhatRunsThrough(GameTestHelper h) {
        mio_icif_weighted_fluid_distributor_elc m = place(h, AT, "producer/block_weighted_fluid_distributor_elc");
        m.setPriority(List.of(Direction.EAST, Direction.WEST));
        StatefulBlockEntity taker = place(h, AT.east(), "build/block_iron_tank"), other = place(h, AT.west(), "build/block_iron_tank");
        works(h, m, null, Fluids.WATER, () -> {
            drain(h, taker);
            drain(h, other);
            m.getFluidTank().fill(new FluidStack(Fluids.WATER, 60), IFluidHandler.FluidAction.EXECUTE);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theFluidRegulatorShowsWhatRunsThrough(GameTestHelper h) {
        mio_icif_fluid_regulator_elc m = place(h, AT, "producer/block_fluid_regulator_elc");
        StatefulBlockEntity taker = place(h, AT.relative(facing(m)), "build/block_iron_tank");
        m.setOutputmb(10);
        m.setMode(1);
        works(h, m, null, Fluids.WATER, () -> {
            energy(m, m.getEnergyStorageInternal().getCapacity());
            drain(h, taker);
            m.getFluidTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theHeatExchangerShowsItsLava(GameTestHelper h) {
        mio_icif_heat_source_fluid m = place(h, AT, "hugenerator/block_heat_source_fluid");
        for (int i = 0; i < 10; i++) ((IItemHandlerModifiable) m.getItemHandler()).setStackInSlot(4 + i, new ItemStack(si("resource/item_heatconductor")));
        works(h, m, null, Fluids.LAVA, () -> {
            m.getInputTank().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
            m.getOutputTank().drain(10_000, IFluidHandler.FluidAction.EXECUTE);
        });
    }

    private static void burns(GameTestHelper h, String block, Fluid fuel) {
        StatefulBlockEntity m = place(h, AT, block);
        works(h, m, null, fuel, () -> {
            if (m instanceof AbstractEnergyBlockEntity engine) energy(engine, 0);
            pour(h, m, fuel, 1000);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theFluidHeatGeneratorShowsItsFuel(GameTestHelper h) { burns(h, "hugenerator/block_fluid_heat_generator", mio_icif_fluids.BIOGAS.get()); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theDieselGeneratorShowsItsFuel(GameTestHelper h) { burns(h, "generator/block_diesel_generator", mio_icif_fluids.DIESELOIL.get()); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theSemifluidGeneratorShowsItsFuel(GameTestHelper h) { burns(h, "generator/block_semifluid_generator", mio_icif_fluids.BIOGAS.get()); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theAdvancedSemifluidGeneratorShowsItsFuel(GameTestHelper h) { burns(h, "generator/block_advanced_semifluid_generator", mio_icif_fluids.BIOGAS.get()); }

    private static void eats(GameTestHelper h, String block) {
        mio_icif_drop_generator m = place(h, AT, block);
        works(h, m, Items.COAL, null, () -> {
            energy(m, 0);
            if (h.getTick() % 20 == 0) h.spawnItem(Items.COAL, 2.5f, 2.2f, 2.5f);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theDropGeneratorShowsWhatItBurns(GameTestHelper h) { eats(h, "generator/block_drop_generator"); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theAdvancedDropGeneratorShowsWhatItBurns(GameTestHelper h) { eats(h, "generator/block_advanced_drop_generator"); }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theMatterGeneratorShowsTheScrapBetweenItsBeams(GameTestHelper h) {
        mio_icif_matter_elc m = place(h, AT, "producer/block_matter_elc");
        Item scrap = si("normal/item_scrap");
        works(h, m, scrap, mio_icif_fluids.UUMATTER.get(), () -> {
            energy(m, 512);
            ((IItemHandlerModifiable) m.getItemHandler()).setStackInSlot(mio_icif_matter_elc.AMPLIFIER_SLOT, new ItemStack(scrap, 64));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theReplicatorShowsWhatItBuilds(GameTestHelper h) {
        mio_icif_replicator_elc m = place(h, AT, "producer/block_replicator_elc");
        mio_icif_pattern_storage patterns = place(h, AT.east(), "producer/block_pattern_storage");
        m.getUuMatterTank().fill(new FluidStack(mio_icif_fluids.UUMATTER.get(), 8000), IFluidHandler.FluidAction.EXECUTE);
        h.runAfterDelay(2, () -> h.assertTrue(patterns.storePattern(new UuScanResult(new ItemStack(Items.GOLD_INGOT), 0.1, 844_800L)), "the pattern was not stored"));
        h.runAfterDelay(4, () -> h.assertTrue(m.addToQueue(new ItemStack(Items.GOLD_INGOT), 64), "the order was not taken"));
        works(h, m, Items.GOLD_INGOT, null, () -> energy(m, m.getEnergyStorageInternal().getCapacity()));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theScannerShowsItsSample(GameTestHelper h) {
        mio_icif_scanner_elc m = place(h, AT, "producer/block_scanner_elc");
        m.containerItems().setStackInSlot(mio_icif_scanner_elc.MEMORY_SLOT, new ItemStack(si("resource/item_crystal_memory")));
        m.containerItems().setStackInSlot(mio_icif_scanner_elc.SCANNER_SLOT, new ItemStack(Items.DIAMOND));
        works(h, m, Items.DIAMOND, null, () -> energy(m, 400_000));
    }

    /**
     * With power and nothing to do a machine is neither seen nor heard to work: the scanner said that it ran whenever it had power.
     * A laser tower that has power stands guard, which is its work.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMachineWithPowerAndNothingToDoStands(GameTestHelper h) {
        List<Block> all = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK)
            if (BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("mio_icif") && block instanceof EntityBlock host
                && host.newBlockEntity(BlockPos.ZERO, block.defaultBlockState()) instanceof AbstractProcessingMachineBlockEntity m && !(m instanceof mio_icif_laser_tower)) all.add(block);
        h.assertTrue(all.size() > 30, all.size() + " machines");
        List<String> busy = new ArrayList<>();
        idle(h, all, 0, busy);
    }

    /** Eighteen at a time, with air between them. */
    private static void idle(GameTestHelper h, List<Block> all, int from, List<String> busy) {
        List<BlockPos> places = new ArrayList<>();
        for (int i = 0; i < 18; i++) places.add(new BlockPos(i % 3 * 2, 1 + i / 9 * 2, i / 3 % 3 * 2));
        if (from >= all.size()) {
            h.assertTrue(busy.isEmpty(), "these run with nothing in them: " + busy);
            h.succeed();
            return;
        }
        for (int i = 0; i < 18; i++) {
            h.setBlock(places.get(i), from + i < all.size() ? all.get(from + i).defaultBlockState() : Blocks.AIR.defaultBlockState());
            if (from + i < all.size() && h.getBlockEntity(places.get(i)) instanceof AbstractEnergyBlockEntity m) energy(m, m.getEnergyStorageInternal().getCapacity());
        }
        h.runAfterDelay(40, () -> {
            for (int i = 0; i < 18 && from + i < all.size(); i++) {
                MachineVitals vitals = MachineVitalsTracker.read(h.getBlockEntity(places.get(i)));
                if (vitals == null || vitals.status() == MachineStatus.RUNNING) busy.add(BuiltInRegistries.BLOCK.getKey(all.get(from + i)).getPath());
            }
            places.forEach(at -> h.setBlock(at, Blocks.AIR));
            idle(h, all, from + 18, busy);
        });
    }

    // ------------------------------------------------------------------ cells and shelves

    /** A piston: what lies in each cell is what lies in the grid, in the same place. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theBatchCrafterShowsItsNineCells(GameTestHelper h) {
        mio_icif_batch_crafter m = place(h, AT, "producer/block_batch_crafter");
        List<Item> grid = List.of(Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.COBBLESTONE, Items.IRON_INGOT, Items.COBBLESTONE, Items.COBBLESTONE, Items.REDSTONE, Items.COBBLESTONE);
        for (int i = 0; i < 9; i++) m.setCraftingGridStack(i, new ItemStack(grid.get(i)));
        var slots = (IItemHandlerModifiable) m.getItemHandler();
        shows(h, m, false, null, null, grid, () -> {
            energy(m, m.getEnergyStorageInternal().getCapacity());
            for (int i = 0; i < 9; i++) slots.setStackInSlot(mio_icif_batch_crafter.INGREDIENT_SLOT_START + i, new ItemStack(grid.get(i), 32));
            slots.setStackInSlot(mio_icif_batch_crafter.CRAFTING_OUTPUT_SLOT, ItemStack.EMPTY);
        });
    }

    /** A cell of the recipe that is empty stays empty: a chest has none in the middle. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void anEmptyCellOfTheBatchCrafterStaysEmpty(GameTestHelper h) {
        mio_icif_batch_crafter m = place(h, AT, "producer/block_batch_crafter");
        List<Item> grid = new ArrayList<>(Collections.nCopies(9, Items.OAK_PLANKS));
        grid.set(4, Items.AIR);
        for (int i = 0; i < 9; i++) m.setCraftingGridStack(i, new ItemStack(grid.get(i)));
        var slots = (IItemHandlerModifiable) m.getItemHandler();
        shows(h, m, false, null, null, grid, () -> {
            energy(m, m.getEnergyStorageInternal().getCapacity());
            for (int i = 0; i < 9; i++) slots.setStackInSlot(mio_icif_batch_crafter.INGREDIENT_SLOT_START + i, new ItemStack(grid.get(i), 32));
            slots.setStackInSlot(mio_icif_batch_crafter.CRAFTING_OUTPUT_SLOT, ItemStack.EMPTY);
        });
    }

    /** It is a store: one sees the first four kinds in it while nothing moves. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theItemBufferShowsWhatItHoldsAtRest(GameTestHelper h) {
        mio_icif_item_buffer_elc m = place(h, AT, "producer/block_item_buffer_elc");
        List<Item> held = List.of(Items.RAW_IRON, Items.RAW_IRON, Items.OAK_LOG, Items.GOLD_INGOT, Items.REDSTONE, Items.DIAMOND);
        for (int i = 0; i < held.size(); i++) m.getItemHandler().setStackInSlot(i * 7, new ItemStack(held.get(i), 5));
        shows(h, m, true, null, null, List.of(Items.RAW_IRON, Items.OAK_LOG, Items.GOLD_INGOT, Items.REDSTONE), () -> {});
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theItemBufferShowsWhatItPassesOn(GameTestHelper h) {
        mio_icif_item_buffer_elc m = place(h, AT, "producer/block_item_buffer_elc");
        h.setBlock(AT.above(), Blocks.CHEST);
        m.getItemHandler().setStackInSlot(mio_icif_item_buffer_elc.UPGRADE_SLOT_1, new ItemStack(si("upgrade/ejector_upgrade")));
        shows(h, m, false, null, null, List.of(Items.COAL), () -> m.getItemHandler().setStackInSlot(0, new ItemStack(Items.COAL, 64)));
    }

    /** An empty one shows nothing, and a client that was told of goods before forgets them. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anEmptyBufferShowsNothing(GameTestHelper h) {
        mio_icif_item_buffer_elc m = place(h, AT, "producer/block_item_buffer_elc");
        StatefulBlockEntity belt = place(h, AT.above(), "producer/block_item_distributor_elc");
        h.runAfterDelay(30, () -> {
            for (StatefulBlockEntity machine : List.of(m, belt)) {
                MachineVitals vitals = MachineVitalsTracker.read(machine);
                h.assertTrue(vitals != null && !Goods.shown(vitals) && vitals.cells().isEmpty() && vitals.piece() == null, machine + " shows something");
            }
            h.succeed();
        });
    }

    /** It hands everything on in the same tick; the last thing stays on the belt for the eye. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theItemDistributorShowsWhatItPassesOn(GameTestHelper h) {
        mio_icif_item_distributor_elc m = place(h, AT, "producer/block_item_distributor_elc");
        m.setPriority(List.of(Direction.EAST));
        h.setBlock(AT.east(), Blocks.CHEST);
        works(h, m, Items.COAL, null, () -> ((IItemHandlerModifiable) m.getItemHandler()).setStackInSlot(0, new ItemStack(Items.COAL)));
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theItemDistributorShowsWhatWaitsInIt(GameTestHelper h) {
        mio_icif_item_distributor_elc m = place(h, AT, "producer/block_item_distributor_elc");
        ((IItemHandlerModifiable) m.getItemHandler()).setStackInSlot(3, new ItemStack(Items.IRON_INGOT, 7));
        shows(h, m, true, Items.IRON_INGOT, null, List.of(), () -> {});
    }

    /** What is written is what is read, with items, a fluid and with nothing. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void thePacketArrivesAsItWasSent(GameTestHelper h) {
        var sent = List.of(new Goods(new BlockPos(-30, 70, 12).asLong(), Items.RAW_IRON, Items.IRON_INGOT, null, 130.5f, 1, true, List.of(), 0), new Goods(5, null, null, Fluids.LAVA, 0, 0, false, List.of(), 0),
            new Goods(-1, Items.COAL, null, null, 1 << 24, 0, false, List.of(Items.STICK, Items.AIR, Items.COAL), 0));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        MachineGoodsPacket.CODEC.encode(buf, new MachineGoodsPacket(sent));
        var read = MachineGoodsPacket.CODEC.decode(buf).goods();
        h.assertTrue(read.equals(sent), "sent " + sent + ", read " + read);
        h.assertTrue(!buf.isReadable(), buf.readableBytes() + " bytes are left");
        h.succeed();
    }

    /** 0.1.11.459: the block shows the tool of its mode, so the mode must stand in the block state, and stay there when the machine starts and stops. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aFormersModeStandsInItsBlockState(GameTestHelper h) {
        var at = new BlockPos(1, 2, 1);
        for (String id : new String[] {"producer/block_metal_former", "producer/block_metal_former_advanced"}) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id));
            h.setBlock(at, block);
            var mode = block.getStateDefinition().getProperty("mode");
            var lights = (BooleanProperty) block.getStateDefinition().getProperty("lit");       // the formers have one of their own
            h.assertTrue(mode != null && mode.getPossibleValues().size() == 3, id + " has no mode in its state");
            for (int turn = 0; turn < 3; turn++) {
                String want;
                if (h.getBlockEntity(at) instanceof mio_icif_metal_former basic) {
                    var next = mio_icif_metal_former.MetalFormerMode.values()[(turn + 1) % 3];
                    basic.setMode(next);
                    want = next.name();
                } else {
                    var next = IMachineAPI.MetalFormerMode.values()[(turn + 1) % 3];
                    ((mio_icif_metal_former_advanced) h.getBlockEntity(at)).setMode(next);
                    want = next.name();
                }
                for (boolean lit : new boolean[] {true, false}) {
                    h.getLevel().setBlockAndUpdate(h.absolutePos(at), h.getBlockState(at).setValue(lights, lit));
                    h.assertTrue(h.getBlockState(at).getValue(mode).toString().equalsIgnoreCase(want), id + " in " + want + " shows " + h.getBlockState(at));
                }
            }
        }
        h.succeed();
    }
}
