// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.CradleBlock;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.bastion.block.BastionModuleBlock;
import com.miophas.singularity_iteration.common.bastion.build.Kit;
import com.miophas.singularity_iteration.common.bastion.plan.Berthing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.483: bays and docks belong to the Armory near them, and a Wingman steps out of his. NOT RUN YET: the work it belongs to may not start the game. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class BayGameTests {
    private BayGameTests() {}

    /** As the Blueprint Builder sets one down: cell by cell, and then it says for whom. */
    private static ArmorShowcaseBlockEntity bay(GameTestHelper h, String name, BlockPos corner, ServerPlayer owner) {
        BastionModuleBlock block = (BastionModuleBlock) BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "bastion/" + name));
        int[][] cells = Kit.layout(Kit.of(name), 0).cells();
        for (int p = 0; p < cells.length; p++) h.setBlock(corner.offset(cells[p][0], cells[p][1], cells[p][2]), block.state(0, p));
        ArmorShowcaseBlockEntity store = null;
        for (int[] c : cells) if (store == null) store = CradleBlock.store(h.getLevel(), h.absolutePos(corner.offset(c[0], c[1], c[2])));
        h.assertTrue(store != null, name + " has nowhere to keep a suit");
        store.builtFor(owner.getUUID(), owner.getScoreboardName());
        return store;
    }

    private static mio_icif_armory armory(GameTestHelper h, ServerPlayer owner, int... sets) {
        BlockPos at = new BlockPos(3, 2, 3);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        mio_icif_armory armory = h.getBlockEntity(at);
        armory.getEnergyStorageInternal().setStored(900_000);
        h.assertTrue(armory.tryBind(owner) == null || armory.isOwner(owner), "the Armory has no owner");
        for (int set : sets) for (ArmoryPiece p : new ArmoryPiece[]{ArmoryPiece.HEAD, ArmoryPiece.CHEST, ArmoryPiece.LEGS, ArmoryPiece.FEET}) {
            var item = switch (p) { case HEAD -> Items.DIAMOND_HELMET; case CHEST -> Items.DIAMOND_CHESTPLATE; case LEGS -> Items.DIAMOND_LEGGINGS; default -> Items.DIAMOND_BOOTS; };
            h.assertTrue(armory.getItemHandler().insertItem(mio_icif_armory.slotOf(set, p), new ItemStack(item), false).isEmpty(), item + " does not go in");
        }
        return armory;
    }

    /** Nobody links anything: the bay takes the first suit, the dock the last, a third one stays empty. What a hand put into a bay stays what it is for. */
    @GameTest(template = "arena", batch = "bay_joins", timeoutTicks = 140)
    public static void builtIsConnected(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = armory(h, p, 1, 4);
        ArmorShowcaseBlockEntity own = bay(h, "cradle", new BlockPos(16, 2, 3), p);
        h.assertTrue(own.storePiece(ArmoryPiece.HEAD, new ItemStack(Items.GOLDEN_HELMET)).isEmpty(), "the bay takes no helmet");
        ArmorShowcaseBlockEntity first = bay(h, "cradle", new BlockPos(8, 2, 3), p), dock = bay(h, "dock", new BlockPos(8, 5, 12), p);
        h.startSequence().thenIdle(90).thenExecute(() -> {
            h.assertTrue(first.linked() && first.linkedSuit() == 1, "the bay shows suit " + first.linkedSuit() + ", linked: " + first.linked());
            h.assertTrue(dock.linked() && dock.linkedSuit() == 4, "the dock shows suit " + dock.linkedSuit() + ", linked: " + dock.linked());
            h.assertTrue(!own.linked(), "a bay with a helmet of its own was linked");
            h.assertTrue(armory.podFor(4) == dock && armory.podFor(1) == first, "the Armory does not know them");
            h.assertTrue(dock.task() == Berthing.Task.READY || dock.task() == Berthing.Task.TENDS, "the dock says " + dock.task());
            ArmoryHallGameTests.leave(h, p);
        }).thenSucceed();
    }

    /** He stands in his dock, steps out of it, and is home in it again with all he took along. */
    @GameTest(template = "arena", batch = "bay_wingman", timeoutTicks = 700)
    public static void aWingmanComesOutAndBacksIn(GameTestHelper h) {
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        mio_icif_armory armory = armory(h, p, 2);
        ArmorShowcaseBlockEntity dock = bay(h, "dock", new BlockPos(10, 3, 10), p);
        WingmanEntity[] w = {null};
        h.startSequence().thenIdle(90).thenExecute(() -> {
            WingmanService.deploy(p, armory, 2, WingmanMode.AUTO);
            h.assertTrue(WingmanService.of(p).size() == 1, "he did not leave");
            w[0] = WingmanService.of(p).getFirst();
            h.assertTrue(w[0].position().distanceTo(dock.bay().feet()) < .1, "he does not stand in his dock but at " + w[0].position());
        }).thenIdle(8).thenExecute(() -> h.assertTrue(dock.task() == Berthing.Task.AWAY, "the dock says " + dock.task())).thenIdle(40).thenExecute(() -> {
            h.assertTrue(w[0].position().distanceTo(dock.bay().feet()) > 1.2, "he is still in it");
            WingmanService.recall(p, 0);
        }).thenWaitUntil(() -> h.assertTrue(w[0].isRemoved(), "he is not home")).thenIdle(8).thenExecute(() -> {
            h.assertTrue(armory.pieceCount(2) == 4, "only " + armory.pieceCount(2) + " pieces came home");
            h.assertTrue(dock.task() != Berthing.Task.AWAY && dock.task() != Berthing.Task.NONE, "the dock says " + dock.task());
            ArmoryHallGameTests.leave(h, p);
        }).thenSucceed();
    }
}
