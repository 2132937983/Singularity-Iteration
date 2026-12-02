package example.sicore;

import static example.sicore.Round33GameTests.call;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.267: the solar panel screen shows its grid from above. The menu carries a map of the grid (north up, this panel in
 * it), how the panel ties and what the grid makes together.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111267GameTests {
    private Round111267GameTests() {}

    private static BlockEntity place(GameTestHelper h, BlockPos at, String path) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "generator/" + path)));
        return h.getBlockEntity(at);
    }

    @GameTest(template = "empty", batch = "round111267", timeoutTicks = 80)
    public static void theMenuCarriesTheGridMap(GameTestHelper h) {
        BlockEntity a = place(h, new BlockPos(1, 1, 1), "block_solar_generator");
        place(h, new BlockPos(2, 1, 1), "block_solar_generator");
        place(h, new BlockPos(2, 1, 2), "block_solar_generator");
        BlockEntity alone = place(h, new BlockPos(4, 1, 4), "block_solar_generator");
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.runAfterDelay(30, () -> {
            AbstractContainerMenu menu = ((MenuProvider) a).createMenu(1, player.getInventory(), player);
            StringBuilder map = new StringBuilder();
            for (int z = 0; z < 2; z++) for (int x = 0; x < 3; x++) map.append((Integer) call(menu, "cell", x, z) == 0 ? '.' : '#');
            h.assertTrue(map.toString().equals("##..#."), "map " + map);
            h.assertTrue((Integer) call(menu, "selfCell") == 0 && (Integer) call(menu, "cell", 0, 2) == 0 && (Integer) call(menu, "cell", -1, 0) == 0,
                "self " + call(menu, "selfCell"));
            Class<?> be = a.getClass();
            int tie, out, gridOutTotal;
            try {
                tie = be.getField("DATA_TIE").getInt(null);
                out = be.getField("DATA_GRID_OUT").getInt(null);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            h.assertTrue((Integer) call(menu, "value", tie) == 3, "a basic panel ties on all sides: " + call(menu, "value", tie));
            gridOutTotal = (Integer) call(menu, "value", out);
            double sum = 0;
            for (BlockPos p : new BlockPos[]{new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(2, 1, 2)})
                sum += (Double) call(h.getBlockEntity(p), "getOutput");
            h.assertTrue(Math.abs(gridOutTotal - Math.round(sum * 100)) <= 1, "grid output " + gridOutTotal + " vs " + sum);
            AbstractContainerMenu lone = ((MenuProvider) alone).createMenu(2, player.getInventory(), player);
            int cells = 0;
            for (int z = 0; z < 5; z++) for (int x = 0; x < 16; x++) if ((Integer) call(lone, "cell", x, z) != 0) cells++;
            h.assertTrue(cells == 1, "the one alone shows " + cells + " cells");
            player.discard();
            h.succeed();
        });
    }
}
