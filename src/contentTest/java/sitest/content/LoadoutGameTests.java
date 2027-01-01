// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceCall;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.Mission;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.item.tools.CropAnalyzerItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.466: the six suits of the Armory keep their places. NOT RUN YET: the work it belongs to may not start the game. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class LoadoutGameTests {
    private LoadoutGameTests() {}

    private static void put(GameTestHelper h, mio_icif_armory armory, int set, ArmoryPiece piece, Item item) {
        h.assertTrue(armory.getItemHandler().insertItem(mio_icif_armory.slotOf(set, piece), new ItemStack(item), false).isEmpty(), item + " does not go in");
    }

    private static void lies(GameTestHelper h, mio_icif_armory armory, int set, ArmoryPiece piece, Item item) {
        h.assertTrue(armory.piece(set, piece).is(item), "suit " + set + " has " + armory.piece(set, piece) + " at " + piece + ", not " + item);
    }

    /** One suit after the other is called: each lies in its own place again, and a third call finds the first one as it was. */
    @GameTest(template = "reactor_loop", batch = "armory_loadout", timeoutTicks = 900)
    public static void eachSuitGoesBackToItsPlace(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = ArmoryHallGameTests.armory(h, p);
        put(h, armory, 0, ArmoryPiece.HEAD, Items.GOLDEN_HELMET);
        put(h, armory, 0, ArmoryPiece.MAINHAND, Items.IRON_PICKAXE);
        put(h, armory, 4, ArmoryPiece.HEAD, Items.DIAMOND_HELMET);
        put(h, armory, 4, ArmoryPiece.MAINHAND, Items.DIAMOND_SWORD);
        p.getInventory().add(new ItemStack(Items.BREAD, 3));
        h.assertTrue(armory.summon(p, 0).ok(), "suit 0 was not sent");
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET) && p.getMainHandItem().is(Items.IRON_PICKAXE), "suit 0 is not on");
            h.assertTrue(p.getInventory().countItem(Items.BREAD) == 3, "the bread in the hand was sent away");
            h.assertTrue(!armory.isBusy(), "still under way");
        }).thenExecute(() -> h.assertTrue(armory.summon(p, 4).ok(), "suit 4 was not sent")).thenWaitUntil(() -> {
            h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && p.getMainHandItem().is(Items.DIAMOND_SWORD), "suit 4 is not on");
            lies(h, armory, 0, ArmoryPiece.HEAD, Items.GOLDEN_HELMET);
            lies(h, armory, 0, ArmoryPiece.MAINHAND, Items.IRON_PICKAXE);
            h.assertTrue(armory.piece(4, ArmoryPiece.HEAD).isEmpty() && !armory.isBusy(), "the place of suit 4 was taken");
        }).thenExecute(() -> {
            ArmoryRemoteService.returnSuit(p, armory);
            lies(h, armory, 4, ArmoryPiece.HEAD, Items.DIAMOND_HELMET);
            lies(h, armory, 4, ArmoryPiece.MAINHAND, Items.DIAMOND_SWORD);
            h.assertTrue(p.getInventory().countItem(Items.BREAD) == 3, "the bread went along");
            ArmoryHallGameTests.leave(h, p);
        }).thenSucceed();
    }

    /** A second click while the suit is on its way changes nothing: what is worn stays on until the new piece is there. */
    @GameTest(template = "reactor_loop", batch = "armory_loadout_again", timeoutTicks = 900)
    public static void aSecondCallLeavesTheWornSuitOn(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = ArmoryHallGameTests.armory(h, p);
        put(h, armory, 1, ArmoryPiece.HEAD, Items.DIAMOND_HELMET);
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        h.assertTrue(armory.summon(p, 1).ok(), "suit 1 was not sent");
        h.assertTrue(!armory.summon(p, 1).ok(), "a second call was taken");
        ArmoryRemoteService.returnSuit(p, armory);
        h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "the worn helmet came off");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && !armory.isBusy(), "suit 1 is not on"))
            .thenExecute(() -> ArmoryHallGameTests.leave(h, p)).thenSucceed();
    }

    /** The window of a scanner shuts when the scanner leaves the hand, so that it is stored with what lies in it. */
    @GameTest(template = "reactor_loop", batch = "armory_loadout_window", timeoutTicks = 900)
    public static void theWindowOfAnItemShutsBeforeItGoes(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = ArmoryHallGameTests.armory(h, p);
        put(h, armory, 2, ArmoryPiece.MAINHAND, Items.IRON_PICKAXE);
        ItemStack scanner = new ItemStack(BuiltInRegistries.ITEM.stream().filter(i -> i instanceof CropAnalyzerItem).findFirst().orElseThrow());
        p.setItemSlot(EquipmentSlot.MAINHAND, scanner);
        scanner.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(p.containerMenu != p.inventoryMenu, "the scanner did not open");
        h.assertTrue(armory.summon(p, 2).ok(), "the tool was not sent");
        h.startSequence().thenWaitUntil(() -> h.assertTrue(p.getMainHandItem().is(Items.IRON_PICKAXE), "the tool is not in the hand")).thenExecute(() -> {
            h.assertTrue(p.containerMenu == p.inventoryMenu, "its window is still open");
            h.assertTrue(p.getInventory().countItem(scanner.getItem()) == 1, "the scanner is not in the pack once");
            ArmoryHallGameTests.leave(h, p);
        }).thenSucceed();
    }

    /** A single tool comes from the suit that was named, and the one it replaces goes back to its own. */
    @GameTest(template = "reactor_loop", batch = "armory_loadout_tool", timeoutTicks = 900)
    public static void aToolComesFromTheSuitThatWasNamed(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = ArmoryHallGameTests.armory(h, p);
        put(h, armory, 1, ArmoryPiece.MAINHAND, Items.IRON_PICKAXE);
        put(h, armory, 3, ArmoryPiece.MAINHAND, Items.IRON_AXE);
        ArmoryPieceCall.call(p, armory, ArmoryPieceCall.index(ArmoryPiece.MAINHAND, 3));
        h.startSequence().thenWaitUntil(() -> h.assertTrue(p.getMainHandItem().is(Items.IRON_AXE) && !armory.isBusy(), "the axe did not come"))
            .thenExecute(() -> ArmoryPieceCall.call(p, armory, ArmoryPieceCall.index(ArmoryPiece.MAINHAND, -1)))
            .thenWaitUntil(() -> {
                h.assertTrue(p.getMainHandItem().is(Items.IRON_PICKAXE), "the first one that lies there did not come");
                lies(h, armory, 3, ArmoryPiece.MAINHAND, Items.IRON_AXE);
            }).thenExecute(() -> ArmoryHallGameTests.leave(h, p)).thenSucceed();
    }

    /** What the game's items say about a suit. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theItemsSayWhatASuitIsFor(GameTestHelper h) {
        h.assertTrue(Mission.of(row(Items.IRON_PICKAXE, Items.AIR)) == Mission.MINING, "a pickaxe: " + Mission.of(row(Items.IRON_PICKAXE, Items.AIR)));
        h.assertTrue(Mission.of(row(Items.IRON_SHOVEL, Items.AIR)) == Mission.BUILDING, "a shovel");
        h.assertTrue(Mission.of(row(Items.SPYGLASS, Items.AIR)) == Mission.EXPLORING, "a spyglass");
        h.assertTrue(Mission.of(row(Items.BOW, Items.AIR)) == Mission.COMBAT, "a bow");
        h.assertTrue(Mission.of(row(Items.IRON_SWORD, Items.SHIELD)) == Mission.GUARD, "a sword and a shield");
        h.assertTrue(Mission.of(row(Items.AIR, Items.AIR)) == Mission.GUARD, "a diamond suit");
        h.succeed();
    }

    private static List<ItemStack> row(Item main, Item off) {
        List<ItemStack> out = new ArrayList<>();
        for (ArmoryPiece p : ArmoryPiece.COLUMNS) out.add(new ItemStack(switch (p) {
            case HEAD -> Items.DIAMOND_HELMET;
            case CHEST -> Items.DIAMOND_CHESTPLATE;
            case LEGS -> Items.DIAMOND_LEGGINGS;
            case FEET -> Items.DIAMOND_BOOTS;
            case MAINHAND -> main;
            case OFFHAND -> off;
        }));
        return out;
    }
}
