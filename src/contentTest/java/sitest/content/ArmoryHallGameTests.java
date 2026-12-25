// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmoryComponents;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBayBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryHangarPartBlock;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryRemoteService;
import com.miophas.singularity_iteration.common.armory.HangarHall;
import com.miophas.singularity_iteration.common.armory.HangarRules;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.445: the full-size hangar in the world: it forms by its plan and falls back to plain parts, and a suit on its way is in one
 * place at every tick, whatever becomes of its Armory, its owner or itself. NOT RUN YET: the work it belongs to may not start the game.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ArmoryHallGameTests {
    private ArmoryHallGameTests() {}

    private static final BlockPos PAD = new BlockPos(6, 2, 4), ARMORY = new BlockPos(1, 2, 10);
    private static final int SET = 2;
    private static final Item[] SUIT = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
    private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static Block block(String path) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/" + path)); }

    private static void build(GameTestHelper h, Direction facing) {
        for (HangarHall.Cell c : HangarHall.cells()) {
            BlockState state = switch (c.kind()) {
                case PAD -> block("block_armory_hangar").defaultBlockState().setValue(ArmoryHangarBlock.FACING, facing);
                case DECK -> block("block_armory_hangar_deck").defaultBlockState();
                case FRAME -> block("block_armory_hangar_post").defaultBlockState();
                case BAY -> block("block_armory_hangar_bay").defaultBlockState().setValue(ArmoryHangarBayBlock.PART, ArmoryHangarBayBlock.Part.values()[c.y() - 1]);
            };
            h.setBlock(HangarRules.cellPos(PAD, c, facing), state);
        }
    }

    private static ArmoryHangarBlockEntity hangar(GameTestHelper h) { return h.getBlockEntity(PAD); }

    /** An Armory with power and an iron suit in place {@link #SET}, linked to the hall; the pieces carry a name to find them by. */
    private static mio_icif_armory armory(GameTestHelper h, ServerPlayer owner) {
        h.setBlock(ARMORY, block("block_armory"));
        mio_icif_armory armory = h.getBlockEntity(ARMORY);
        armory.getEnergyStorageInternal().setStored(900_000);
        h.assertTrue(armory.tryBind(owner) == null || armory.isOwner(owner), "the Armory has no owner");
        for (int i = 0; i < SUIT.length; i++) h.assertTrue(armory.getItemHandler().insertItem(mio_icif_armory.slotOf(SET, ArmoryPiece.COLUMNS[i]), marked(SUIT[i]), false).isEmpty(), SUIT[i] + " does not go in");
        ItemStack remote = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "normal/item_armory_remote")));
        remote.set(ArmoryComponents.TARGET.get(), GlobalPos.of(h.getLevel().dimension(), h.absolutePos(ARMORY)));
        BlockPos pad = h.absolutePos(PAD);
        owner.setItemInHand(InteractionHand.MAIN_HAND, remote);
        h.getLevel().getBlockState(pad).useItemOn(remote, h.getLevel(), owner, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pad), Direction.UP, pad, false));
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return armory;
    }

    private static ItemStack marked(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("hall test"));
        return stack;
    }

    private static int count(ItemStack stack, Item item) {
        return stack.is(item) && stack.has(DataComponents.CUSTOM_NAME) && stack.getHoverName().getString().equals("hall test") ? stack.getCount() : 0;
    }

    /** Fails unless every piece is in exactly one place: the Armory, the player, a piece on its way out, a Wingman, or the ground. */
    private static void once(GameTestHelper h, mio_icif_armory armory, ServerPlayer owner) {
        List<Entity> near = h.getLevel().getEntitiesOfClass(Entity.class, h.getBounds().inflate(64));
        for (Item item : SUIT) {
            int there = 0;
            if (!armory.isRemoved()) for (int i = 0; i < mio_icif_armory.SLOT_COUNT; i++) there += count(armory.getItemHandler().getStackInSlot(i), item);
            for (int i = 0; i < owner.getInventory().getContainerSize(); i++) there += count(owner.getInventory().getItem(i), item);
            for (Entity e : near) {
                if (e instanceof ArmoryPieceEntity p && !p.isReturn()) there += count(p.item(), item);      // a piece on its way home is a picture: the real one is stored
                else if (e instanceof WingmanEntity w && !w.isRemoved()) for (EquipmentSlot slot : EquipmentSlot.values()) there += count(w.getItemBySlot(slot), item);
                else if (e instanceof ItemEntity i) there += count(i.getItem(), item);
            }
            h.assertTrue(there == 1, item + " is there " + there + " times at tick " + h.getTick());
        }
    }

    private static ServerPlayer owner(GameTestHelper h) {
        ServerPlayer p = BlockLootGameTests.survivalPlayer(h);
        Vec3 at = h.absoluteVec(new Vec3(6.5, 3, 4.5));
        p.moveTo(at.x, at.y, at.z, 0, 0);
        return p;
    }

    private static void leave(GameTestHelper h, ServerPlayer p) { h.getLevel().getServer().getPlayerList().remove(p); }

    private static void hall(GameTestHelper h, Direction facing) {
        build(h, facing);
        h.startSequence().thenIdle(25).thenExecute(() -> {
            h.assertTrue(hangar(h).hall() && hangar(h).bays() == 0b111111, facing + ": no hall, bays " + Integer.toBinaryString(hangar(h).bays()));
            for (HangarHall.Cell c : HangarHall.DECK) h.assertTrue(h.getBlockState(HangarRules.cellPos(PAD, c, facing)).getValue(ArmoryHangarPartBlock.TILE) == c.number(), "tile " + c);
            for (HangarHall.Cell c : HangarHall.BAY_CELLS) h.assertTrue(h.getBlockState(HangarRules.cellPos(PAD, c, facing)).getValue(ArmoryHangarBayBlock.NUMBER) == c.number(), "bay " + c);
            h.setBlock(HangarRules.cellPos(PAD, HangarHall.FRAME.get(HangarHall.FRAMES - 1), facing), Blocks.AIR);
        }).thenIdle(25).thenExecute(() -> {
            h.assertTrue(!hangar(h).formed(), facing + ": still a hall without a post");
            for (HangarHall.Cell c : HangarHall.DECK) h.assertTrue(h.getBlockState(HangarRules.cellPos(PAD, c, facing)).getValue(ArmoryHangarPartBlock.TILE) == 0, "tile still in a hall: " + c);
        }).thenSucceed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hall", timeoutTicks = 100)
    public static void theHallFormsAndFallsApart(GameTestHelper h) { hall(h, Direction.NORTH); }

    @GameTest(template = "reactor_loop", batch = "armory_hall_turned", timeoutTicks = 100)
    public static void theHallFormsTurned(GameTestHelper h) { hall(h, Direction.EAST); }

    @GameTest(template = "reactor_loop", batch = "armory_hall_call", timeoutTicks = 300)
    public static void aCalledSuitIsInOnePlace(GameTestHelper h) {
        build(h, Direction.NORTH);
        ServerPlayer p = owner(h);
        h.startSequence().thenIdle(25).thenExecute(() -> {
            mio_icif_armory armory = armory(h, p);
            h.assertTrue(armory.hallFor(SET) != null, "the hall does not hold suit " + SET);
            long before = armory.storedEnergy();
            var first = armory.summon(p, SET);
            h.assertTrue(first.ok() && armory.storedEnergy() <= before - first.cost(), "not sent, or not paid: " + first.message().getString());
            long paid = armory.storedEnergy();
            h.assertTrue(!armory.summon(p, SET).ok() && armory.storedEnergy() == paid, "a second call was taken");
            ArmoryRemoteService.returnSuit(p, armory);
            once(h, armory, p);
        }).thenExecuteFor(160, () -> once(h, h.getBlockEntity(ARMORY), p)).thenExecute(() -> {
            for (int i = 0; i < SUIT.length; i++) h.assertTrue(count(p.getItemBySlot(WORN[i]), SUIT[i]) == 1, SUIT[i] + " is not worn");
            leave(h, p);
        }).thenSucceed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hall_broken", timeoutTicks = 300)
    public static void aSuitOnItsWayOutlivesTheArmoryAndTheHall(GameTestHelper h) {
        build(h, Direction.NORTH);
        ServerPlayer p = owner(h);
        mio_icif_armory[] armory = {null};
        h.startSequence().thenIdle(25).thenExecute(() -> {
            armory[0] = armory(h, p);
            h.assertTrue(armory[0].summon(p, SET).ok(), "not sent");
        }).thenIdle(6).thenExecute(() -> {
            h.setBlock(ARMORY, Blocks.AIR);
            h.setBlock(PAD, Blocks.AIR);
        }).thenExecuteFor(160, () -> once(h, armory[0], p)).thenExecute(() -> leave(h, p)).thenSucceed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hall_wingman", timeoutTicks = 900)
    public static void aWingmanGoesOutAndComesHomeThroughItsBay(GameTestHelper h) {
        build(h, Direction.NORTH);
        ServerPlayer p = owner(h);
        h.startSequence().thenIdle(25).thenExecute(() -> {
            mio_icif_armory armory = armory(h, p);
            WingmanService.deploy(p, armory, SET, WingmanMode.CLOSE);
            h.assertTrue(armory.deployed(SET) && armory.pieceCount(SET) == 0, "the suit is not out");
        }).thenExecuteFor(120, () -> once(h, h.getBlockEntity(ARMORY), p)).thenExecute(() -> {
            List<WingmanEntity> out = WingmanService.of(p);
            h.assertTrue(out.size() == 1 && out.get(0).passageBay() < 0, "it is still in the hall");
            WingmanService.recallById(p, out.get(0).getId());
        }).thenWaitUntil(() -> {
            mio_icif_armory armory = h.getBlockEntity(ARMORY);
            once(h, armory, p);
            h.assertTrue(!armory.deployed(SET) && armory.pieceCount(SET) == 4, "not home yet");
        }).thenExecute(() -> leave(h, p)).thenSucceed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hall_saved", timeoutTicks = 100)
    public static void theLinkOutlivesARestart(GameTestHelper h) {
        build(h, Direction.NORTH);
        ServerPlayer p = owner(h);
        h.startSequence().thenIdle(25).thenExecute(() -> {
            mio_icif_armory armory = armory(h, p);
            var saved = armory.saveCustomOnly(h.getLevel().registryAccess());
            armory.releaseHangar(h.absolutePos(PAD));
            h.assertTrue(armory.hangarPos() == null, "the link was not given up");
            armory.loadCustomOnly(saved, h.getLevel().registryAccess());
            h.assertTrue(h.absolutePos(PAD).equals(armory.hangarPos()), "the Armory forgot its hall");
        }).thenIdle(45).thenExecute(() -> {
            h.assertTrue(hangar(h).linkedTo(h.absolutePos(ARMORY)), "the hall gave up its link");
            leave(h, p);
        }).thenSucceed();
    }

    // ---- a suit that cannot go where it should (none of these needs the hall)

    /** Another mod keeps the pieces out of the world; with {@code discards} it clears them away itself before that. */
    public record Refusal(ServerPlayer from, boolean discards) {
        @SubscribeEvent
        public void onJoin(EntityJoinLevelEvent event) {
            if (!(event.getEntity() instanceof ArmoryPieceEntity piece) || piece.target() != from) return;
            if (discards) piece.discard();
            event.setCanceled(true);
        }
    }

    private static void refused(GameTestHelper h, boolean discards) {
        ServerPlayer p = owner(h);
        mio_icif_armory armory = armory(h, p);
        Refusal refusal = new Refusal(p, discards);
        long before = armory.storedEnergy();
        NeoForge.EVENT_BUS.register(refusal);
        try {
            h.assertTrue(!armory.summon(p, SET).ok(), "a call that sent nothing says that it did");
        } finally {
            NeoForge.EVENT_BUS.unregister(refusal);
        }
        h.assertTrue(armory.storedEnergy() == before, "it was paid for");
        h.assertTrue(armory.pieceCount(SET) == 4, "only " + armory.pieceCount(SET) + " pieces are back in their places");
        once(h, armory, p);
        leave(h, p);
        h.succeed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_refused", timeoutTicks = 20)
    public static void aRefusedSuitStaysInItsPlace(GameTestHelper h) { refused(h, false); }

    @GameTest(template = "reactor_loop", batch = "armory_discarded", timeoutTicks = 20)
    public static void aDiscardedSuitIsThereOnce(GameTestHelper h) { refused(h, true); }

    /** Its owner dies while it is under way, and its Armory is gone: it lies on the ground, not in a pack that is thrown away at the respawn. */
    @GameTest(template = "reactor_loop", batch = "armory_owner_dead", timeoutTicks = 200)
    public static void aSuitOutlivesItsOwner(GameTestHelper h) {
        ServerPlayer p = owner(h);
        mio_icif_armory armory = armory(h, p);
        h.assertTrue(armory.summon(p, SET).ok(), "not sent");
        h.startSequence().thenIdle(6).thenExecute(() -> {
            h.setBlock(ARMORY, Blocks.AIR);
            p.setHealth(0);
        }).thenExecuteFor(120, () -> once(h, armory, p)).thenExecute(() -> {
            for (Item item : SUIT) for (int i = 0; i < p.getInventory().getContainerSize(); i++) h.assertTrue(count(p.getInventory().getItem(i), item) == 0, item + " went to the dead");
            leave(h, p);
        }).thenSucceed();
    }

    /** Only its owner breaks a bound Armory, in creative mode too. */
    @GameTest(template = "reactor_loop", batch = "armory_guard", timeoutTicks = 20)
    public static void aStrangerCannotBreakIt(GameTestHelper h) {
        ServerPlayer p = owner(h), stranger = BlockLootGameTests.survivalPlayer(h);
        armory(h, p);
        BlockPos at = h.absolutePos(ARMORY);
        stranger.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        stranger.setGameMode(GameType.CREATIVE);
        h.assertTrue(!stranger.gameMode.destroyBlock(at) && h.getBlockState(ARMORY).is(block("block_armory")), "a stranger broke it");
        p.moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
        h.assertTrue(p.gameMode.destroyBlock(at) && !h.getBlockState(ARMORY).is(block("block_armory")), "its owner cannot");
        leave(h, stranger);
        leave(h, p);
        h.succeed();
    }
}
