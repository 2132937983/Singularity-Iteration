package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.TradeTerminalBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_industrial_workbench;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyTerminalBlockEntity;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.producer.IndustrialWorkbenchMenu;
import com.miophas.singularity_iteration.common.menu.producer.TradeTerminalMenu;
import com.miophas.singularity_iteration.common.menu.storage.TransformerMenu;
import com.miophas.singularity_iteration.common.menu.wiring.EnergyTerminalMenu;
import com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity;
import java.util.Arrays;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.395 (rewrite roadmap R2, batch 5): the storage, workbench and box screens. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class SharedMenuGameTests {
    private SharedMenuGameTests() {}

    private static final BlockPos AT = new BlockPos(2, 2, 2);

    private static BlockEntity place(GameTestHelper h, String id) {
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
        return h.getBlockEntity(AT);
    }

    /** Two players at one industrial workbench: what one of them pays for, the other one cannot take again. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void twoPlayersAtOneWorkbench(GameTestHelper h) {
        var bench = (mio_icif_industrial_workbench) place(h, "producer/block_industrial_workbench");
        ServerPlayer one = BlockLootGameTests.survivalPlayer(h), two = BlockLootGameTests.survivalPlayer(h);
        var first = new IndustrialWorkbenchMenu(1, one.getInventory(), bench);
        var second = new IndustrialWorkbenchMenu(1, two.getInventory(), bench);
        first.slots.get(IndustrialWorkbenchMenu.MENU_SLOT_GRID_START).set(new ItemStack(Items.OAK_LOG));
        h.assertTrue(second.slots.get(0).getItem().is(Items.OAK_PLANKS), "the second player does not see the result");
        first.clicked(0, 0, ClickType.QUICK_MOVE, one);
        second.clicked(0, 0, ClickType.QUICK_MOVE, two);
        second.clicked(0, 0, ClickType.PICKUP, two);
        int made = one.getInventory().countItem(Items.OAK_PLANKS) + two.getInventory().countItem(Items.OAK_PLANKS) + second.getCarried().getCount();
        second.setCarried(ItemStack.EMPTY);

        // a shift-click makes as many as the grid and the 18 slots pay for
        first.slots.get(IndustrialWorkbenchMenu.MENU_SLOT_GRID_START).set(new ItemStack(Items.BIRCH_LOG, 2));
        first.slots.get(IndustrialWorkbenchMenu.MENU_SLOT_BUFFER_START).set(new ItemStack(Items.BIRCH_LOG, 3));
        first.clicked(0, 0, ClickType.QUICK_MOVE, one);
        int birch = one.getInventory().countItem(Items.BIRCH_PLANKS);
        var players = h.getLevel().getServer().getPlayerList();
        players.remove(one);
        players.remove(two);
        h.assertTrue(made == 4, "one log made " + made + " planks");
        h.assertTrue(birch == 20, "five logs made " + birch + " planks");
        h.succeed();
    }

    /** A transformer opens by a right click, and its three buttons set the mode that the screen shows. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aTransformerTakesItsThreeModes(GameTestHelper h) {
        var transformer = (IndependentTransformerBlockEntity) place(h, "wiring/transformer_lv_mv");
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.moveTo(h.absolutePos(AT).above().getCenter());
        h.useBlock(AT, player);
        AbstractContainerMenu open = player.containerMenu;
        StringBuilder seen = new StringBuilder();
        if (open instanceof TransformerMenu menu) for (int button = 0; button < 3; button++) {
            menu.clickMenuButton(player, button);
            menu.broadcastChanges();
            seen.append(transformer.savedMode()).append(menu.stepsUp() ? " up, " : " down, ");
            h.assertTrue(menu.lowSideLimit.get() > 0 && menu.highSideLimit.get() > menu.lowSideLimit.get(), "packets " + menu.lowSideLimit.get() + ", " + menu.highSideLimit.get());
        }
        player.closeContainer();
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(seen.toString().equals("2 down, 1 down, 0 up, "), "modes after buttons 0, 1, 2: " + seen + " in " + open);
        h.succeed();
    }

    /** Only a block that takes EU from the grid itself says why it has none: the core of a multiblock gets it through its modules. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void coresDoNotAskTheGrid(GameTestHelper h) {
        for (String id : new String[] {"producer/block_large_fabricator_core", "oilrig/block_oil_rig_core", "oilrig/block_dimension_oil_rig_core"})
            h.assertTrue(!PowerDiagnosis.applies(place(h, id)), id + " asks the grid");
        for (String id : new String[] {"fusion/block_fusion_controller", "producer/block_magnetizer"})
            h.assertTrue(PowerDiagnosis.applies(place(h, id)), id + " does not ask the grid");
        h.succeed();
    }

    /** The armour places of the battery boxes and the magnetizer follow the player's inventory screen. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void armourPlacesKeepWhatIsBound(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        var binding = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE);
        StringBuilder wrong = new StringBuilder();
        for (String id : new String[] {"wiring/block_bat_box", "producer/block_magnetizer"}) {
            AbstractContainerMenu menu = ((MenuProvider) place(h, id)).createMenu(1, player.getInventory(), player);
            Slot boots = menu.slots.stream().filter(s -> s.container == player.getInventory() && s.getContainerSlot() == EquipmentSlot.FEET.getIndex(36)).findFirst().orElseThrow();
            ItemStack bound = new ItemStack(Items.IRON_BOOTS);
            bound.enchant(binding, 1);
            if (!boots.mayPlace(bound) || boots.mayPlace(new ItemStack(Items.IRON_HELMET)) || boots.getMaxStackSize() != 1) wrong.append(id).append(" takes the wrong armour; ");
            player.setItemSlot(EquipmentSlot.FEET, bound);
            if (boots.mayPickup(player)) wrong.append(id).append(" gives back bound boots; ");
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            if (!boots.mayPickup(player)) wrong.append(id).append(" keeps boots; ");
            player.getInventory().clearContent();
        }
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(wrong.isEmpty(), wrong.toString());
        h.succeed();
    }

    /** A box whose save has another number of slots still refuses a filled box, as every other box does. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aResizedBoxRefusesFilledBoxes(GameTestHelper h) {
        var box = (mio_icif_storage_box_entity) place(h, "build/block_wood_storage");
        var registries = h.getLevel().registryAccess();
        CompoundTag save = box.saveWithFullMetadata(registries);
        int size = box.getItemHandler().getSlots();
        save.putInt("SlotCount", size + 9);
        box.loadWithComponents(save, registries);
        ItemStack filled = new ItemStack(h.getBlockState(AT).getBlock());
        CompoundTag inside = new CompoundTag();
        inside.putString("id", "mio_icif:storage_box");
        filled.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(inside));
        h.assertTrue(box.getItemHandler().getSlots() == size + 9, "the box has " + box.getItemHandler().getSlots() + " slots");
        h.assertTrue(!box.getItemHandler().isItemValid(0, filled), "a filled box goes into the box");
        h.assertTrue(box.getItemHandler().isItemValid(0, new ItemStack(Items.DIRT)), "the box refuses dirt");
        h.succeed();
    }

    /** Menu numbers travel as 16 bits each: an int, a long and a fraction arrive whole. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void numbersKeepAllTheirBits(GameTestHelper h) {
        int[] ints = {0, 1, 32767, 32768, 65535, 65536, -1, -32768, -32769, 30_000_000, -30_000_000, Integer.MAX_VALUE, Integer.MIN_VALUE};
        long[] longs = {0, -1, 1L << 32, Integer.MAX_VALUE + 1L, Long.MAX_VALUE, Long.MIN_VALUE};
        class Numbers extends MachineMenu<BlockEntity> {
            final Values row = values(ints.length, m -> ints);
            final List<Wide> wides = Arrays.stream(longs).mapToObj(number -> wide(m -> number)).toList();
            final Wide fraction = real(m -> Math.PI);
            final Value tooBig = value(m -> Long.MAX_VALUE);
            final SimpleContainerData data = new SimpleContainerData(ints.length);

            Numbers(Inventory inventory, BlockEntity machine) {
                super(null, 1, inventory, machine);
                if (machine != null) for (int i = 0; i < ints.length; i++) data.set(i, ints[i]);
                addDataSlots(data);
            }
        }
        Inventory inventory = h.makeMockPlayer(GameType.SURVIVAL).getInventory();
        var server = new Numbers(inventory, place(h, "wiring/block_bat_box"));
        var client = new Numbers(inventory, null);
        ScreenFormatGameTests.sync(server, client);
        for (int i = 0; i < ints.length; i++)
            h.assertTrue(client.row.get(i) == ints[i] && client.data.get(i) == ints[i], ints[i] + " arrives as " + client.row.get(i) + " and " + client.data.get(i));
        for (int i = 0; i < longs.length; i++) h.assertTrue(client.wides.get(i).get() == longs[i], longs[i] + " arrives as " + client.wides.get(i).get());
        h.assertTrue(client.fraction.real() == Math.PI && client.tooBig.get() == Integer.MAX_VALUE, "the fraction or the number beyond an int");
        h.succeed();
    }

    /** The button of the energy terminal works for a player at the terminal only. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aFarPlayerDoesNotSwitchTheTerminal(GameTestHelper h) {
        var terminal = (EnergyTerminalBlockEntity) place(h, "wiring/block_energy_terminal");
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        var menu = new EnergyTerminalMenu(1, player.getInventory(), terminal);
        boolean before = terminal.globalMode();
        player.moveTo(h.absolutePos(AT).above(20).getCenter());
        boolean far = menu.clickMenuButton(player, before ? 0 : 1) || terminal.globalMode() != before;
        player.moveTo(h.absolutePos(AT).above().getCenter());
        boolean near = menu.clickMenuButton(player, before ? 0 : 1) && terminal.globalMode() != before;
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(!far, "a player 20 blocks away switched the mode");
        h.assertTrue(near, "the player at the terminal did not switch the mode");
        h.succeed();
    }

    /** A player who loses the connection is saved before the menu closes: what is in the settlement slot falls to the ground. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aLostConnectionKeepsTheSettlementItem(GameTestHelper h) {
        var terminal = (TradeTerminalBlockEntity) place(h, "producer/block_trade_terminal");
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.moveTo(h.absolutePos(AT).above().getCenter());
        var menu = new TradeTerminalMenu(1, player.getInventory(), terminal);
        player.containerMenu = menu;
        menu.slots.get(TradeTerminalMenu.SETTLE).set(new ItemStack(Items.DIAMOND));
        player.disconnect();
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertItemEntityPresent(Items.DIAMOND, AT, 4);
        h.killAllEntities();
        h.succeed();
    }

    /** A screen draws a battery into the empty battery slot: the menu knows which one it is. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void enginesShowTheirBatterySlot(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        StringBuilder wrong = new StringBuilder();
        for (String id : new String[] {"diesel_generator", "semifluid_generator", "steam_turbine", "geo_generator"}) {
            var menu = (MachineMenu<?>) ((MenuProvider) place(h, "generator/block_" + id)).createMenu(1, player.getInventory(), player);
            if (menu.slots.stream().noneMatch(slot -> menu.machineSlotType(slot) == SlotType.BATTERY)) wrong.append(id).append(' ');
        }
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(wrong.isEmpty(), "no battery slot in " + wrong);
        h.succeed();
    }
}
