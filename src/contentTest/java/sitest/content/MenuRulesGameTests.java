package sitest.content;

import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrade;
import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_batch_crafter;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerBlockEntity;
import com.miophas.singularity_iteration.common.machine.mining.AdvancedMinerMenu;
import com.miophas.singularity_iteration.common.menu.producer.BatchCrafterMenu;
import com.miophas.singularity_iteration.common.menu.slot.PhantomSlot;
import com.miophas.singularity_iteration.common.network.MarksPacket;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.385 (rewrite roadmap R0): rules that the screen of every block of the mod follows. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class MenuRulesGameTests {
    private MenuRulesGameTests() {}

    private static final BlockPos AT = new BlockPos(2, 2, 2);

    /** Opens the screen of every block that has one; the player stands next to the block. Returns the number of screens. */
    private static int everyMenu(GameTestHelper h, ServerPlayer player, BiConsumer<String, AbstractContainerMenu> check) {
        int count = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("mio_icif")) continue;
            h.setBlock(AT, Blocks.AIR);
            h.setBlock(AT, block);
            BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(AT));
            if (be == null) continue;
            MenuProvider provider = block instanceof StandardMachineBlock s ? s.definition().menuOf(be) : be instanceof MenuProvider p ? p : null;
            if (provider == null) continue;
            player.getInventory().clearContent();
            player.setPos(h.absoluteVec(AT.getCenter().add(1, 0, 0)));
            AbstractContainerMenu menu = provider.createMenu(1, player.getInventory(), player);
            if (menu == null) continue;
            count++;
            check.accept(id.getPath(), menu);
        }
        h.setBlock(AT, Blocks.AIR);
        return count;
    }

    private static final List<Item> UPGRADES = BuiltInRegistries.ITEM.stream().filter(mio_icif_upgrade.class::isInstance).toList();

    private static boolean ofPlayer(Slot slot) { return slot.container instanceof Inventory && slot.getContainerSlot() < 36; }

    /** Screens that close for a player without the right to use the block (creative mode, owner). */
    private static final Set<String> PRIVATE = Set.of("generator/block_creative_generator", "producer/block_trade_box",
        "producer/block_trade_box_advanced", "producer/block_trade_terminal");
    /** The Exchange Terminal takes the settlement slot only while its settlement page is open. */
    private static final Set<String> BY_PAGE = Set.of("producer/block_future_elc");

    /**
     * Shift-click of any item of the game, in every screen: an item that a machine slot takes goes to the machine, and to the
     * same slot from every place of the player inventory. Upgrade slots are known as such, so they show their hint.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void shiftClickFindsTheMachineSlot(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        List<String> wrong = new ArrayList<>();
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> i != Items.AIR).toList();
        int count = everyMenu(h, player, (id, menu) -> {
            List<Slot> own = menu.slots.stream().filter(MenuRulesGameTests::ofPlayer).toList();
            List<Slot> machine = menu.slots.stream().filter(s -> !(s.container instanceof Inventory)).toList();
            if (menu instanceof MachineMenu<?> base && base.hasUpgradeHint()) for (Slot s : machine) {
                boolean upgrades = !s.mayPlace(new ItemStack(Items.DIRT)) && UPGRADES.stream().anyMatch(i -> s.mayPlace(new ItemStack(i)));
                if (base.isUpgradeSlot(s.index) != upgrades) wrong.add(id + ": slot " + s.index + " takes upgrades: " + upgrades);
            }
            if (own.isEmpty() || machine.isEmpty() || BY_PAGE.contains(id)) return;
            for (Item item : items) {
                ItemStack one = new ItemStack(item);
                if (machine.stream().noneMatch(s -> !s.hasItem() && s.isActive() && s.mayPlace(one) && s.getMaxStackSize(one) > 0)) continue;
                Set<String> went = new LinkedHashSet<>();
                for (int from : new int[] {0, 1, 2, 5, 26, 27, 35}) {
                    own.get(from).set(one.copy());
                    menu.quickMoveStack(player, own.get(from).index);
                    Slot to = menu.slots.stream().filter(Slot::hasItem).findFirst().orElse(null);
                    went.add(to == null ? "nowhere" : machine.contains(to) ? "slot " + to.index : "player");
                    for (Slot s : menu.slots) if (s.hasItem()) s.set(ItemStack.EMPTY);
                }
                if (went.size() != 1 || !went.iterator().next().startsWith("slot")) { wrong.add(id + ": " + item + " goes to " + went); break; }
            }
        });
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(count > 120, "only " + count + " screens");
        h.assertTrue(wrong.isEmpty(), "screens: " + wrong);
        h.succeed();
    }

    /** A screen stays open next to its block, and closes when the player is far away or the block is gone. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aScreenBelongsToItsBlock(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        List<String> wrong = new ArrayList<>();
        everyMenu(h, player, (id, menu) -> {
            if (menu.stillValid(player) == PRIVATE.contains(id)) wrong.add(id + " next to it: " + menu.stillValid(player));
            player.setPos(h.absoluteVec(AT.getCenter().add(20, 0, 0)));
            if (menu.stillValid(player)) wrong.add(id + " open from 20 blocks away");
            player.setPos(h.absoluteVec(AT.getCenter().add(1, 0, 0)));
            h.setBlock(AT, Blocks.AIR);
            if (menu.stillValid(player)) wrong.add(id + " open without its block");
        });
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(wrong.isEmpty(), "screens: " + wrong);
        h.succeed();
    }

    /**
     * 0.1.11.393: what JEI and EMI send. The pattern of a whole recipe goes into the Batch Crafter (its button in JEI did
     * nothing) and a filter into the Advanced Miner; only marks are set, only in the open menu, only next to the block.
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void recipeViewersSetMarks(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_batch_crafter"));
        h.setBlock(AT, block);
        var crafter = (mio_icif_batch_crafter) h.getLevel().getBlockEntity(h.absolutePos(AT));
        player.setPos(h.absoluteVec(AT.getCenter().add(1, 0, 0)));
        BatchCrafterMenu menu = new BatchCrafterMenu(7, player.getInventory(), crafter);
        player.containerMenu = menu;
        List<ItemStack> torches = new ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
        torches.set(1, new ItemStack(Items.COAL, 5));
        torches.set(4, new ItemStack(Items.STICK));
        new MarksPacket(6, BatchCrafterMenu.FIRST_MARK, torches).apply(player);
        h.assertTrue(crafter.getCraftingGridStack(1).isEmpty(), "a packet for another menu sets the pattern");
        player.setPos(h.absoluteVec(AT.getCenter().add(20, 0, 0)));
        new MarksPacket(7, BatchCrafterMenu.FIRST_MARK, torches).apply(player);
        h.assertTrue(crafter.getCraftingGridStack(1).isEmpty(), "a packet from far away sets the pattern");
        player.setPos(h.absoluteVec(AT.getCenter().add(1, 0, 0)));
        new MarksPacket(7, menu.slots.size() - 2, torches).apply(player);
        new MarksPacket(7, -1, torches).apply(player);
        new MarksPacket(7, 0, torches).apply(player);
        h.assertTrue(menu.slots.stream().noneMatch(Slot::hasItem), "a packet puts items into slots that are no marks");
        var bytes = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        MarksPacket.CODEC.encode(bytes, new MarksPacket(7, BatchCrafterMenu.FIRST_MARK, torches));
        MarksPacket.CODEC.decode(bytes).apply(player);
        menu.broadcastChanges();
        h.assertTrue(crafter.getCraftingGridStack(1).is(Items.COAL) && crafter.getCraftingGridStack(1).getCount() == 1
            && crafter.getCraftingGridStack(4).is(Items.STICK) && menu.patternResult().is(Items.TORCH), "the pattern makes " + menu.patternResult());
        menu.setCarried(new ItemStack(Items.STONE, 3));
        menu.clicked(BatchCrafterMenu.FIRST_MARK, 0, ClickType.PICKUP, player);
        h.assertTrue(crafter.getCraftingGridStack(0).is(Items.STONE) && menu.getCarried().getCount() == 3, "a click with an item does not set the mark");

        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_advanced_miner_elc")));
        var miner = (AdvancedMinerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(AT));
        AdvancedMinerMenu filters = new AdvancedMinerMenu(8, player.getInventory(), miner);
        player.containerMenu = filters;
        int third = filters.slots.stream().filter(PhantomSlot.class::isInstance).skip(2).findFirst().orElseThrow().index;
        new MarksPacket(8, third, List.of(new ItemStack(Items.IRON_ORE, 4))).apply(player);
        h.assertTrue(miner.getFilterStack(2).is(Items.IRON_ORE) && miner.getFilterStack(2).getCount() == 1, "the filter is " + miner.getFilterStack(2));
        player.containerMenu = player.inventoryMenu;
        h.getLevel().getServer().getPlayerList().remove(player);
        h.succeed();
    }

    /** 0.1.11.401: the barrel's menu says what brews and how far it is. */
    @GameTest(template = "empty")
    public static void theBarrelSaysWhatBrews(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_barrel")));
        var barrel = (com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_barrel_entity) h.getLevel().getBlockEntity(h.absolutePos(AT));
        var menu = new com.miophas.singularity_iteration.common.menu.producer.BarrelMenu(9, player.getInventory(), barrel);
        menu.broadcastChanges();
        h.assertTrue(menu.kind.get() == 0, "an empty barrel brews " + menu.kind.get());
        barrel.type = 1;
        barrel.boozeAmount = 1;
        barrel.timeRatio = 1;
        barrel.age = 36000;   // the second stage takes 72,000
        menu.broadcastChanges();
        h.assertTrue(menu.kind.get() == 1 && menu.stage.get() == 1 && menu.percent.get() == 50,
            "beer: " + menu.kind.get() + " " + menu.stage.get() + " " + menu.percent.get());
        for (int kind = 0; kind <= 2; kind++) for (int stage = 0; stage <= 5; stage++)
            h.assertTrue(!menu.describe(kind, stage, 50).getString().contains("gui.mio_icif"), "no text for brew " + kind + ", stage " + stage);
        h.succeed();
    }
}
