package sitest.content;

import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace_advanced;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket;
import com.miophas.singularity_iteration.common.machine.MachineGoodsPacket.Goods;
import com.miophas.singularity_iteration.common.machine.MachineVitalsTracker;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractHeatBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
            new Shop("hugenerator/block_solid_heat_generator", Items.COAL, false));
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

    /** What is written is what is read, with items, a fluid and with nothing. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void thePacketArrivesAsItWasSent(GameTestHelper h) {
        var sent = List.of(new Goods(new BlockPos(-30, 70, 12).asLong(), Items.RAW_IRON, Items.IRON_INGOT, null, 130.5f, 1, true, 0), new Goods(5, null, null, Fluids.LAVA, 0, 0, false, 0),
            new Goods(-1, Items.COAL, null, null, 1 << 24, 0, false, 0));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        MachineGoodsPacket.CODEC.encode(buf, new MachineGoodsPacket(sent));
        var read = MachineGoodsPacket.CODEC.decode(buf).goods();
        h.assertTrue(read.equals(sent), "sent " + sent + ", read " + read);
        h.assertTrue(!buf.isReadable(), buf.readableBytes() + " bytes are left");
        h.succeed();
    }
}
