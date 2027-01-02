// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.ArmorySight;
import com.miophas.singularity_iteration.common.armory.GearCall;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.block.GearWallBlockEntity;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.plan.Loadout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.485: what a suit takes along from the gear walls. NOT RUN YET: the work it belongs to may not start the game. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class GearGameTests {
    private GearGameTests() {}

    private static final int SET = 2;

    private static GearWallBlockEntity wall(GameTestHelper h, BlockPos corner, ServerPlayer owner) {
        BastionModuleBlock block = (BastionModuleBlock) BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "bastion/gear_wall"));
        int[][] cells = Kit.layout(Kit.of("gear_wall"), 0).cells();
        for (int p = 0; p < cells.length; p++) h.setBlock(corner.offset(cells[p][0], cells[p][1], cells[p][2]), block.state(0, p));
        GearWallBlockEntity wall = null;
        for (int[] c : cells) if (wall == null && h.getLevel().getBlockEntity(h.absolutePos(corner.offset(c[0], c[1], c[2]))) instanceof GearWallBlockEntity w) wall = w;
        h.assertTrue(wall != null, "the wall has nowhere to keep a thing");
        wall.builtFor(owner.getUUID(), owner.getScoreboardName());
        return wall;
    }

    private static mio_icif_armory armory(GameTestHelper h, ServerPlayer owner) {
        BlockPos at = new BlockPos(3, 2, 3);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        mio_icif_armory armory = h.getBlockEntity(at);
        armory.getEnergyStorageInternal().setStored(900_000);
        h.assertTrue(armory.tryBind(owner) == null || armory.isOwner(owner), "the Armory has no owner");
        h.assertTrue(armory.getItemHandler().insertItem(mio_icif_armory.slotOf(SET, ArmoryPiece.HEAD), new ItemStack(Items.DIAMOND_HELMET), false).isEmpty(), "the helmet does not go in");
        return armory;
    }

    private static void hang(GameTestHelper h, GearWallBlockEntity wall, ItemStack thing) { h.assertTrue(wall.storePiece(ArmoryPiece.MAINHAND, thing).isEmpty(), thing + " does not hang"); }

    private static int all(ServerPlayer p, GearWallBlockEntity wall, Item item) {
        int n = p.getInventory().countItem(item);
        for (int i = 0; i < 3; i++) if (wall.item(i).is(item)) n++;
        return n;
    }

    /** The first one comes into the hand, the second one into a free place; the bread is not moved. Home again, and the second time it comes to where it was. */
    @GameTest(template = "arena", batch = "gear_along", timeoutTicks = 1200)
    public static void twoThingsGoAlong(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = armory(h, p);
        GearWallBlockEntity wall = wall(h, new BlockPos(14, 2, 14), p);
        hang(h, wall, new ItemStack(Items.IRON_PICKAXE));
        hang(h, wall, new ItemStack(Items.IRON_AXE));
        p.getInventory().items.set(1, new ItemStack(Items.BREAD, 3));
        ArmorySight.suit(p, armory.getBlockPos(), SET, true);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            GearCall.carry(p, wall, 0);
            GearCall.carry(p, wall, 1);
            h.assertTrue(armory.carries(SET).size() == 2, "the suit takes " + armory.carries(SET).size() + " along");
            h.assertTrue(armory.summon(p, SET).ok(), "the suit was not sent");
        }).thenWaitUntil(() -> {
            h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && p.getInventory().countItem(Items.IRON_PICKAXE) == 1 && p.getInventory().countItem(Items.IRON_AXE) == 1 && !armory.isBusy(), "not all of it is there");
        }).thenExecute(() -> {
            h.assertTrue(p.getMainHandItem().is(Items.IRON_PICKAXE), "in the hand is " + p.getMainHandItem());
            h.assertTrue(p.getInventory().items.get(1).is(Items.BREAD), "the bread was moved");
            int at = p.getInventory().findSlotMatchingItem(p.getInventory().items.stream().filter(s -> s.is(Items.IRON_AXE)).findFirst().orElseThrow());
            p.getInventory().items.set(6, p.getInventory().items.get(at));      // he puts it where he likes it
            if (at != 6) p.getInventory().items.set(at, ItemStack.EMPTY);
            ArmoryRemoteService.returnSuit(p, armory);
            h.assertTrue(all(p, wall, Items.IRON_PICKAXE) == 1 && wall.item(0).is(Items.IRON_PICKAXE) && wall.item(1).is(Items.IRON_AXE), "they are not in their places");
            h.assertTrue(armory.carries(SET).get(1).slot() == 6, "nobody knows where it was");
        }).thenWaitUntil(() -> h.assertTrue(!armory.isBusy() && armory.pieceCount(SET) == 1, "the suit is not home"))
            .thenExecute(() -> h.assertTrue(armory.summon(p, SET).ok(), "the suit was not sent again"))
            .thenWaitUntil(() -> h.assertTrue(p.getInventory().items.get(6).is(Items.IRON_AXE) && !armory.isBusy(), "it is not where it was"))
            .thenExecute(() -> {
                h.assertTrue(all(p, wall, Items.IRON_PICKAXE) == 1 && all(p, wall, Items.IRON_AXE) == 1, "there are two of one");
                ArmoryHallGameTests.leave(h, p);
            }).thenSucceed();
    }

    /** What has a name is offered and does not come; said yes to once, it comes. */
    @GameTest(template = "arena", batch = "gear_spare", timeoutTicks = 900)
    public static void aTreasureComesOnlyWhenItIsNamed(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = armory(h, p);
        GearWallBlockEntity wall = wall(h, new BlockPos(14, 2, 14), p);
        ItemStack mine = new ItemStack(Items.DIAMOND_PICKAXE);
        mine.set(DataComponents.CUSTOM_NAME, Component.literal("Grandfather's"));
        hang(h, wall, new ItemStack(Items.DIAMOND_PICKAXE));
        hang(h, wall, mine);
        ArmorySight.suit(p, armory.getBlockPos(), SET, true);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            GearCall.carry(p, wall, 0);
            ItemStack out = wall.fetch(0, false);      // it lies in a chest somewhere
            h.assertTrue(!out.isEmpty() && armory.summon(p, SET).ok(), "the suit was not sent");
        }).thenWaitUntil(() -> h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && !armory.isBusy(), "the suit is not on")).thenIdle(40).thenExecute(() -> {
            h.assertTrue(wall.item(1).is(Items.DIAMOND_PICKAXE) && p.getInventory().countItem(Items.DIAMOND_PICKAXE) == 0, "it was taken without a word");
            GearCall.carry(p, wall, 1);
            Loadout.Want w = armory.carries(SET).getFirst();
            h.assertTrue(armory.carries(SET).size() == 1 && w.spares().size() == 1, "it is no spare: " + w);
            h.assertTrue(armory.summon(p, SET).ok(), "what the worn suit lacks was not sent");
        }).thenWaitUntil(() -> h.assertTrue(p.getInventory().countItem(Items.DIAMOND_PICKAXE) == 1 && wall.item(1).isEmpty(), "it does not come")).thenExecute(() -> ArmoryHallGameTests.leave(h, p)).thenSucceed();
    }

    /** A row without a suit is a set of tools. Nobody is undressed for it, and it goes home by itself. */
    @GameTest(template = "arena", batch = "gear_tools", timeoutTicks = 900)
    public static void aRowWithoutASuit(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = armory(h, p);
        GearWallBlockEntity wall = wall(h, new BlockPos(14, 2, 14), p);
        hang(h, wall, new ItemStack(Items.IRON_SHOVEL));
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        ArmorySight.suit(p, armory.getBlockPos(), 5, true);
        h.startSequence().thenIdle(10).thenExecute(() -> {
            GearCall.carry(p, wall, 0);
            h.assertTrue(armory.summon(p, 5).ok(), "the shovel was not sent");
        }).thenWaitUntil(() -> h.assertTrue(p.getMainHandItem().is(Items.IRON_SHOVEL) && !armory.isBusy(), "the shovel is not in the hand")).thenExecute(() -> {
            h.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "the helmet came off");
            p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            ArmoryRemoteService.returnSuit(p, armory);
            h.assertTrue(wall.item(0).is(Items.IRON_SHOVEL) && p.getInventory().countItem(Items.IRON_SHOVEL) == 0, "it did not go home");
            ArmoryHallGameTests.leave(h, p);
        }).thenSucceed();
    }
}
