package example.sicore;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.NonNullList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.369 (architecture audit P1): machine readouts go out in the tick they are written, the three packets that
 * were never sent are gone, and the network listener interfaces that nothing calls are deprecated.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111369GameTests {
    private Round111369GameTests() {}

    private static final String SI = "com.miophas.singularity_iteration.";

    /** Records the data slot values that a menu sends to its player. */
    private static final class Recorder implements ContainerSynchronizer {
        final List<Integer> values = new ArrayList<>();
        @Override public void sendInitialData(AbstractContainerMenu menu, NonNullList<ItemStack> items, ItemStack carried, int[] data) { for (int v : data) values.add(v); }   // 0.1.11.391: the opening packet has them too
        @Override public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) {}
        @Override public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) {}
        @Override public void sendDataChange(AbstractContainerMenu menu, int slot, int value) { values.add(value); }
    }

    /** The opening packet or the first broadcast already carries the machine's readouts (its energy capacity is never zero). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theFirstBroadcastCarriesTheReadouts(GameTestHelper h) {
        String[] machines = {"producer/block_powder_elc", "producer/block_induction_elc", "producer/block_compressor_elc"};
        List<String> late = new ArrayList<>();
        int x = 1;
        for (String id : machines) {
            BlockPos at = new BlockPos(x, 2, 1);
            x += 2;
            h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
            var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            AbstractContainerMenu menu = ((MenuProvider) h.getBlockEntity(at)).createMenu(0, player.getInventory(), player);
            h.assertTrue(menu != null, id + " has no menu");
            Recorder recorder = new Recorder();
            menu.setSynchronizer(recorder);
            menu.broadcastChanges();
            if (recorder.values.stream().noneMatch(v -> v != 0)) late.add(id);
        }
        h.assertTrue(late.isEmpty(), "these menus sent nothing in their first broadcast: " + late);
        h.succeed();
    }

    /** The never-sent string-keyed packets are gone; the listener interfaces are deprecated for removal. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void deadNetworkPartsAreGoneOrDeprecated(GameTestHelper h) {
        for (String gone : new String[] {"TileEntityEventPacket", "ItemEventPacket", "TileEntityFieldUpdatePacket"}) {
            boolean present;
            try { Class.forName(SI + "common." + "network." + gone); present = true; } catch (ClassNotFoundException e) { present = false; }
            h.assertTrue(!present, gone + " still exists");
        }
        for (String api : new String[] {"INetworkClientTileEntityEventListener", "INetworkDataProvider", "INetworkItemEventListener",
                "INetworkTileEntityEventListener", "INetworkUpdateListener"}) {
            Class<?> type;
            try { type = Class.forName(SI + "core.api.network." + api); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
            Deprecated d = type.getAnnotation(Deprecated.class);
            h.assertTrue(d != null && d.forRemoval() && "0.1.11.369".equals(d.since()), api + " is not deprecated for removal since 0.1.11.369");
        }
        h.succeed();
    }
}
