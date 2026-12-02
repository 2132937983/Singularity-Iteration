package example.sicore;

import static example.sicore.Round33GameTests.call;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.265: the Matter Generator and the Large Fabricator get the machine chamber. Their screens get every number whole
 * (menu data travels as shorts), and the Large Fabricator's screen shows what is on each face of the core.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111265GameTests {
    private Round111265GameTests() {}

    private static ResourceLocation si(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(si(path)); }

    /** What ClientboundContainerSetDataPacket does: every data slot of the menu travels as a short. */
    private static void sync(AbstractContainerMenu server, AbstractContainerMenu client) {
        server.broadcastChanges();
        try {
            var field = AbstractContainerMenu.class.getDeclaredField("dataSlots");
            field.setAccessible(true);
            var slots = (List<?>) field.get(server);
            for (int i = 0; i < slots.size(); i++) client.setData(i, (short) ((DataSlot) slots.get(i)).get());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void set(Object target, String name, long value) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, field.getType().getMethod("of", long.class).invoke(null, value));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static AbstractContainerMenu client(String type, ServerPlayer player) {
        try {
            return (AbstractContainerMenu) Round33GameTests.common("menu.producer." + type)
                .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(1, player.getInventory());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** The work toward a millibucket, the amplifier left and the tank reach the screen whole; thorium scrap goes to the amplifier slot. */
    @GameTest(template = "empty", batch = "round111265", timeoutTicks = 40)
    public static void theMatterGeneratorShowsWholeNumbers(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, block("producer/block_matter_elc"));
        BlockEntity matter = h.getBlockEntity(at);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        AbstractContainerMenu server = ((MenuProvider) matter).createMenu(1, player.getInventory(), player), client = client("MatterElcMenu", player);
        h.runAfterDelay(2, () -> {
            set(matter, "work", 623_456L);
            set(matter, "amplifier", 360_000L);
            ((FluidTank) call(matter, "getUuMatterTank")).fill(new FluidStack(BuiltInRegistries.FLUID.get(si("uumatter")), 7_999), IFluidHandler.FluidAction.EXECUTE);
            sync(server, client);
            h.assertTrue((Long) call(client, "getWork") == 623_456L && (Long) call(client, "getCredit") == 360_000L, "work " + call(client, "getWork") + ", credit " + call(client, "getCredit"));
            h.assertTrue((Integer) call(client, "getFluidAmount") == 7_999 && (Integer) call(client, "getFluidCapacity") == 8_000, "tank " + call(client, "getFluidAmount"));
            h.assertTrue(!(Boolean) call(client, "is", 4) && !(Boolean) call(client, "is", 8), "state " + call(client, "getState"));
            ((FluidTank) call(matter, "getUuMatterTank")).fill(new FluidStack(BuiltInRegistries.FLUID.get(si("uumatter")), 1), IFluidHandler.FluidAction.EXECUTE);
            sync(server, client);
            h.assertTrue((Boolean) call(client, "is", 8), "a full tank is not shown");
            // shift-click: thorium scrap goes into the amplifier slot
            int first = server.slots.size() - 36;
            server.getSlot(first).set(new ItemStack(BuiltInRegistries.ITEM.get(si("normal/item_thorium_scrapbox")), 3));
            server.quickMoveStack(player, first);
            h.assertTrue(server.getSlot(0).getItem().getCount() == 3, "thorium scrap went to " + server.getSlot(0).getItem());
            player.discard();
            h.succeed();
        });
    }

    /** A complete structure: each face's module and how full it is; a missing face is shown as none and the core as not formed. */
    @GameTest(template = "empty", batch = "round111265", timeoutTicks = 100)
    public static void theLargeFabricatorShowsItsFaces(GameTestHelper h) {
        BlockPos core = new BlockPos(2, 2, 2);
        h.setBlock(core, block("producer/block_large_fabricator_core"));
        h.setBlock(core.west(), block("producer/block_large_fabricator_input_iv"));
        h.setBlock(core.south(), block("producer/block_large_fabricator_input_iv"));
        h.setBlock(core.east(), block("producer/block_large_fabricator_tank"));
        h.setBlock(core.above(), block("producer/block_large_fabricator_tank"));
        h.setBlock(core.below(), block("producer/block_large_fabricator_tank"));
        h.setBlock(core.north(), block("producer/block_large_fabricator_scrap"));
        BlockEntity coreBe = h.getBlockEntity(core);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        AbstractContainerMenu server = ((MenuProvider) coreBe).createMenu(1, player.getInventory(), player), client = client("LargeFabricatorCoreMenu", player);
        h.runAfterDelay(20, () -> {
            ((FluidTank) call(h.getBlockEntity(core.east()), "getUuMatterTank")).fill(new FluidStack(BuiltInRegistries.FLUID.get(si("uumatter")), 32_000), IFluidHandler.FluidAction.EXECUTE);
            call(call(h.getBlockEntity(core.west()), "getEnergyStorageInternal"), "setStored", 400_000L);
            sync(server, client);
            h.assertTrue((Boolean) call(client, "isFormed"), "not formed");
            int[][] want = {{Direction.WEST.ordinal(), 1}, {Direction.SOUTH.ordinal(), 1}, {Direction.EAST.ordinal(), 2}, {Direction.UP.ordinal(), 2},
                {Direction.DOWN.ordinal(), 2}, {Direction.NORTH.ordinal(), 3}};
            for (int[] w : want) {
                Direction face = Direction.values()[w[0]];
                h.assertTrue((Integer) call(client, "getFaceKind", face) == w[1], face + " shows " + call(client, "getFaceKind", face));
            }
            h.assertTrue((Integer) call(client, "getFaceFill", Direction.EAST) == 250 && (Integer) call(client, "getFaceFill", Direction.UP) == 0
                && (Integer) call(client, "getFaceFill", Direction.WEST) == 500, "fills: east " + call(client, "getFaceFill", Direction.EAST) + ", west " + call(client, "getFaceFill", Direction.WEST));
            h.assertTrue((Long) call(client, "getInputEnergy") == 400_000L && (Long) call(client, "getInputCapacity") == 1_600_000L,
                "input " + call(client, "getInputEnergy") + " / " + call(client, "getInputCapacity"));
        });
        h.runAfterDelay(25, () -> h.setBlock(core.south(), net.minecraft.world.level.block.Blocks.AIR));
        h.runAfterDelay(50, () -> {
            sync(server, client);
            h.assertTrue(!(Boolean) call(client, "isFormed") && (Integer) call(client, "getFaceKind", Direction.SOUTH) == 0, "a missing face");
            player.discard();
            h.succeed();
        });
    }
}
