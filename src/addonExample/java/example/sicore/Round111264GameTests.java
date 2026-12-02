package example.sicore;

import static example.sicore.Round33GameTests.call;

import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.264: the machine chamber. The pattern storage screen shows its whole library, which travels in hidden menu slots with
 * one bit per pattern for whether it can be copied now; a click on a place picks that pattern.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111264GameTests {
    private Round111264GameTests() {}

    private static final int PICK = 10, LIBRARY = 64;

    private static ItemStack rotor() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "generator/block_steam_turbine_rotor_netherite")).getDefaultInstance();
    }

    private static BlockEntity storage(GameTestHelper h, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_pattern_storage")));
        return h.getBlockEntity(at);
    }

    /** The library reaches the menu in order, with what can be copied marked; the hidden slots take and give nothing. */
    @GameTest(template = "empty", batch = "round111264", timeoutTicks = 100)
    public static void theLibraryTravelsWithTheMenu(GameTestHelper h) {
        BlockEntity storage = storage(h, new BlockPos(1, 1, 1));
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        AbstractContainerMenu menu = ((MenuProvider) storage).createMenu(7, player.getInventory(), player);
        h.runAfterDelay(2, () -> {
            call(call(storage, "getEnergyStorageInternal"), "setStored", 10_000L);
            h.assertTrue((Boolean) call(storage, "storePattern", new UuScanResult(new ItemStack(Items.GOLD_INGOT), 0.5, 844_800L)), "gold was not stored");
            h.assertTrue((Boolean) call(storage, "storePattern", new UuScanResult(rotor(), 0.1, 844_800L)), "the rotor was not stored");
            menu.broadcastChanges();
            h.assertTrue(((ItemStack) call(menu, "getLibraryItem", 0)).is(Items.GOLD_INGOT) && ItemStack.isSameItem((ItemStack) call(menu, "getLibraryItem", 1), rotor())
                && ((ItemStack) call(menu, "getLibraryItem", 2)).isEmpty() && ((ItemStack) call(menu, "getLibraryItem", LIBRARY)).isEmpty(), "the library");
            h.assertTrue((Boolean) call(menu, "isPriced", 0) && !(Boolean) call(menu, "isPriced", 1) && !(Boolean) call(menu, "isPriced", 2)
                && !(Boolean) call(menu, "isPriced", -1) && !(Boolean) call(menu, "isPriced", LIBRARY), "the priced marks");
            h.assertTrue(menu.slots.size() == 2 + LIBRARY + 36, "slots: " + menu.slots.size());
            for (int i = 1; i < 2 + LIBRARY; i++) {
                var slot = menu.getSlot(i);
                h.assertTrue(slot.x < 0 && !slot.mayPickup(player) && !slot.mayPlace(new ItemStack(Items.DIRT)) && menu.quickMoveStack(player, i).isEmpty(), "hidden slot " + i);
            }
            // a pattern taken out leaves its place
            h.assertTrue((Boolean) call(storage, "removePattern", 1), "the rotor was not removed");
            menu.broadcastChanges();
            h.assertTrue(((ItemStack) call(menu, "getLibraryItem", 1)).isEmpty() && !(Boolean) call(menu, "isPriced", 1), "the rotor stayed");
            h.succeed();
        });
    }

    /** A click picks a stored pattern; places past the end, other ids and players away from the machine do nothing. */
    @GameTest(template = "empty", batch = "round111264", timeoutTicks = 100)
    public static void aClickPicksAPattern(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        BlockEntity storage = storage(h, at);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.moveTo(h.absolutePos(at).getCenter().add(0, 1, 0));
        AbstractContainerMenu menu = ((MenuProvider) storage).createMenu(7, player.getInventory(), player);
        player.containerMenu = menu;
        h.runAfterDelay(2, () -> {
            call(call(storage, "getEnergyStorageInternal"), "setStored", 10_000L);
            ItemStack[] items = {new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.IRON_INGOT), new ItemStack(Items.DIAMOND)};
            for (ItemStack item : items) h.assertTrue((Boolean) call(storage, "storePattern", new UuScanResult(item, 0.1, 1000L)), "not stored: " + item);
            h.assertTrue(menu.clickMenuButton(player, PICK + 2) && (int) call(storage, "getCurrentIndex") == 2, "the third place");
            h.assertTrue(menu.clickMenuButton(player, PICK) && (int) call(storage, "getCurrentIndex") == 0, "the first place");
            for (int bad : new int[]{PICK + 3, PICK + LIBRARY - 1, PICK + LIBRARY, 4, 9, -1})
                h.assertTrue(!menu.clickMenuButton(player, bad) && (int) call(storage, "getCurrentIndex") == 0, "button " + bad);
            BlockPos far = h.absolutePos(at).offset(20, 0, 0);
            player.teleportTo(far.getX(), far.getY(), far.getZ());
            h.assertTrue(!menu.clickMenuButton(player, PICK + 1) && (int) call(storage, "getCurrentIndex") == 0, "a player away from it picked");
            h.succeed();
        });
    }
}
