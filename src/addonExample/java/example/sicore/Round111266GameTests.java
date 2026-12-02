package example.sicore;

import static example.sicore.Round33GameTests.call;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 0.1.11.266: Solar Distillers side by side work as one group: they share their water and distilled water, through pipes,
 * containers and upgrades on any of them, and level it out every second. Stacked ones do not join.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111266GameTests {
    private Round111266GameTests() {}

    private static ResourceLocation si(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }

    private static Fluid distilled() { return BuiltInRegistries.FLUID.get(si("distilledwater")); }

    private static List<BlockEntity> place(GameTestHelper h, BlockPos... at) {
        List<BlockEntity> all = new ArrayList<>();
        for (BlockPos p : at) {
            h.setBlock(p, BuiltInRegistries.BLOCK.get(si("producer/block_solar_distiller")));
            all.add(h.getBlockEntity(p));
        }
        return all;
    }

    private static FluidTank water(BlockEntity d) { return (FluidTank) call(d, "getWaterTank"); }

    private static FluidTank dw(BlockEntity d) { return (FluidTank) call(d, "getDistilledTank"); }

    private static IFluidHandler pipe(BlockEntity d) { return (IFluidHandler) call(d, "getFluidHandlerCapability", (Object) null); }

    private static int size(BlockEntity d) { return (Integer) call(d, "getGroupSize"); }

    private static int sum(List<BlockEntity> all, boolean water) {
        int s = 0;
        for (BlockEntity d : all) s += (water ? water(d) : dw(d)).getFluidAmount();
        return s;
    }

    /** A row joins, one on top does not; a pipe fills and drains the whole row, and the water is levelled out every second. */
    @GameTest(template = "empty", batch = "round111266", timeoutTicks = 100)
    public static void aRowSharesItsTanks(GameTestHelper h) {
        List<BlockEntity> row = place(h, new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(3, 1, 1));
        List<BlockEntity> top = place(h, new BlockPos(2, 2, 1));
        h.runAfterDelay(3, () -> {
            for (BlockEntity d : row) h.assertTrue(size(d) == 3, "a row member is in a group of " + size(d));
            h.assertTrue(size(top.get(0)) == 1, "the one on top joined: " + size(top.get(0)));
            int in = pipe(row.get(0)).fill(new FluidStack(Fluids.WATER, 25_000), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(in == 25_000 && sum(row, true) == 25_000 && pipe(row.get(2)).getFluidInTank(0).getAmount() == 25_000
                && pipe(row.get(2)).getTankCapacity(0) == 30_000, "filled " + in + ", the row holds " + sum(row, true));
            h.assertTrue(pipe(row.get(1)).fill(new FluidStack(distilled(), 100), IFluidHandler.FluidAction.EXECUTE) == 0, "distilled water went in");
            for (BlockEntity d : row) dw(d).setFluid(new FluidStack(distilled(), 600));
            FluidStack out = pipe(row.get(2)).drain(1_500, IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(out.getAmount() == 1_500 && out.getFluid() == distilled() && sum(row, false) == 300, "drained " + out.getAmount() + ", left " + sum(row, false));
            h.assertTrue(pipe(row.get(0)).drain(new FluidStack(Fluids.WATER, 10), IFluidHandler.FluidAction.EXECUTE).isEmpty(), "water came out");
        });
        h.runAfterDelay(30, () -> {
            for (BlockEntity d : row) {
                int a = water(d).getFluidAmount();
                h.assertTrue(a >= 8_330 && a <= 8_340, "not levelled: " + a);
            }
            h.assertTrue(sum(row, true) + sumUsed(row) >= 25_000 - 3 && sum(row, true) <= 25_000, "water was made or lost: " + sum(row, true));
            h.succeed();
        });
    }

    /** Distillers here may work in the test (open sky by day): what they used is no more than 1 mB each so far. */
    private static int sumUsed(List<BlockEntity> row) { return row.size(); }

    /** A bucket on one fills from the whole group; a bucket of water goes in when the group has room; breaking one splits the row. */
    @GameTest(template = "empty", batch = "round111266", timeoutTicks = 100)
    public static void containersUseTheGroupAndBreakingSplitsIt(GameTestHelper h) {
        List<BlockEntity> row = place(h, new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(3, 1, 1));
        h.runAfterDelay(3, () -> {
            for (BlockEntity d : row) {
                dw(d).setFluid(new FluidStack(distilled(), 400));
                water(d).setFluid(new FluidStack(Fluids.WATER, d == row.get(0) ? 10_000 : 0));
            }
            var slots = (IItemHandler) call(row.get(0), "getItemHandler");
            ((net.neoforged.neoforge.items.IItemHandlerModifiable) slots).setStackInSlot(1, new ItemStack(Items.BUCKET));
            ((net.neoforged.neoforge.items.IItemHandlerModifiable) slots).setStackInSlot(0, new ItemStack(Items.WATER_BUCKET));
        });
        h.runAfterDelay(6, () -> {
            var slots = (IItemHandler) call(row.get(0), "getItemHandler");
            h.assertTrue(slots.getStackInSlot(3).getCount() == 1 && !slots.getStackInSlot(3).is(Items.BUCKET), "no filled bucket: " + slots.getStackInSlot(3));
            h.assertTrue(sum(row, false) <= 200 && sum(row, false) >= 200 - 3, "distilled left " + sum(row, false));
            h.assertTrue(slots.getStackInSlot(2).is(Items.BUCKET) && sum(row, true) >= 11_000 - 6 && sum(row, true) <= 11_000,
                "a full one took no water: " + slots.getStackInSlot(2) + ", water " + sum(row, true));
            h.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(size(row.get(0)) == 1 && size(row.get(2)) == 1, "still joined: " + size(row.get(0)) + ", " + size(row.get(2)));
            h.assertTrue(pipe(row.get(0)).getTankCapacity(0) == 10_000, "the pipe still sees " + pipe(row.get(0)).getTankCapacity(0));
            h.succeed();
        });
    }

    /** The screen gets the group's numbers whole: seven of them hold 70,000 mB, more than a short. */
    @GameTest(template = "empty", batch = "round111266", timeoutTicks = 60)
    public static void theScreenGetsTheGroup(GameTestHelper h) {
        List<BlockEntity> all = place(h, new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(3, 1, 1), new BlockPos(4, 1, 1),
            new BlockPos(1, 1, 2), new BlockPos(2, 1, 2), new BlockPos(3, 1, 2));
        List<BlockEntity> dry = place(h, new BlockPos(4, 2, 1));
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.runAfterDelay(3, () -> {
            h.assertTrue((Integer) call(dry.get(0), "getReason") == 1 && size(dry.get(0)) == 1, "the dry one on top: reason "
                + call(dry.get(0), "getReason") + ", group " + size(dry.get(0)));
            pipe(all.get(6)).fill(new FluidStack(Fluids.WATER, 70_000), IFluidHandler.FluidAction.EXECUTE);
            AbstractContainerMenu server = ((MenuProvider) all.get(0)).createMenu(1, player.getInventory(), player);
            AbstractContainerMenu client;
            try {
                client = (AbstractContainerMenu) Round33GameTests.common("menu.producer.SolarDistillerMenu")
                    .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(1, player.getInventory());
                server.broadcastChanges();
                var field = AbstractContainerMenu.class.getDeclaredField("dataSlots");
                field.setAccessible(true);
                var slots = (List<?>) field.get(server);
                for (int i = 0; i < slots.size(); i++) client.setData(i, (short) ((DataSlot) slots.get(i)).get());
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            h.assertTrue((Integer) call(client, "getGroupSize") == 7, "size " + call(client, "getGroupSize"));
            // the map: the whole group fits, north up, this one in the corner
            StringBuilder map = new StringBuilder();
            for (int y = 0; y < 2; y++) for (int x = 0; x < 5; x++) map.append((Integer) call(client, "getCell", x, y) == 0 ? '.' : '#');
            h.assertTrue(map.toString().equals("####.###..") && (Integer) call(client, "getSelfCell") == 0
                && (Integer) call(client, "getCell", 0, 2) == 0, "map " + map + ", self " + call(client, "getSelfCell"));
            h.assertTrue((Integer) call(client, "getGroupWater") == 70_000 && (Integer) call(client, "getGroupWaterRoom") == 70_000
                && (Integer) call(client, "getGroupDistilledRoom") == 70_000, "water " + call(client, "getGroupWater") + " / " + call(client, "getGroupWaterRoom"));
            player.discard();
            h.succeed();
        });
    }
}
