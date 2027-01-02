package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.488 and 489, the blocks a base is made of: a frame with a drive is a door and works by itself, a door that is taken apart leaves whole blocks, a rack loses nothing and
 * doubles nothing. What opens, where its plates go and whether the ten buildings can be walked through are unit tests. Written without a run: see docs/design/bastion4.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111489GameTests {
    private Round111489GameTests() {}

    private static Block block(String name) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "bastion/" + name)); }

    /** A wall of shell, 7 by 5, with a frame round three by three of it. The drive sits in the frame, to the left of the door. */
    private static BlockPos door(GameTestHelper h) {
        for (int x = -1; x <= 5; x++) for (int y = 1; y <= 5; y++) {
            boolean in = x >= 1 && x <= 3 && y >= 2 && y <= 4, edge = x >= 0 && x <= 4 && y >= 1 && y <= 5 && !in;
            h.setBlock(new BlockPos(x, y, 2), block(edge ? "hull_dark" : "hull_light"));
        }
        BlockPos at = new BlockPos(0, 3, 2);
        h.setBlock(at, block("drive").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
        return at;
    }

    private static int free(GameTestHelper h) {
        int n = 0;
        for (int x = 1; x <= 3; x++) for (int y = 2; y <= 4; y++) { BlockPos p = h.absolutePos(new BlockPos(x, y, 2)); if (h.getLevel().getBlockState(p).getCollisionShape(h.getLevel(), p).isEmpty()) n++; }
        return n;
    }

    private static int lying(GameTestHelper h, Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(2, 2, 2))).inflate(9), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** With redstone the nine blocks give way, and without it they are a wall again. */
    @GameTest(template = "empty", batch = "round111489_door", timeoutTicks = 400)
    public static void aFrameWithADriveIsADoor(GameTestHelper h) {
        BlockPos drive = door(h), power = drive.north();
        h.startSequence()
            .thenIdle(5)
            .thenExecute(() -> h.assertTrue(free(h) == 0, "it stands open by itself: " + free(h)))
            .thenExecute(() -> h.setBlock(power, Blocks.REDSTONE_BLOCK))
            .thenWaitUntil(() -> h.assertTrue(free(h) == 9, "open: " + free(h)))
            .thenExecute(() -> h.setBlock(power, Blocks.AIR))
            .thenWaitUntil(() -> h.assertTrue(free(h) == 0, "shut: " + (9 - free(h))))
            .thenSucceed();
    }

    /** The drive is taken away while the door is open: nothing stays a hole, and no block was lost. */
    @GameTest(template = "empty", batch = "round111489_apart", timeoutTicks = 400)
    public static void aDoorTakenApartIsAWall(GameTestHelper h) {
        BlockPos drive = door(h);
        h.setBlock(drive.north(), Blocks.REDSTONE_BLOCK);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(free(h) == 9, "open: " + free(h)))
            .thenExecute(() -> h.setBlock(drive, Blocks.AIR))
            .thenWaitUntil(() -> h.assertTrue(free(h) == 0, "holes: " + free(h)))
            .thenExecute(() -> {
                for (int x = 1; x <= 3; x++) for (int y = 2; y <= 4; y++) {
                    BlockState s = h.getBlockState(new BlockPos(x, y, 2));
                    h.assertTrue(s == block("hull_light").defaultBlockState(), "at " + x + " " + y + " is " + s);
                }
            })
            .thenSucceed();
    }

    /** In, and broken while it is still on its way out: one sword, with all that it was. */
    @GameTest(template = "empty", batch = "round111489_rack", timeoutTicks = 300)
    public static void aRackLosesNothing(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, block("rack").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        p.moveTo(h.absoluteVec(new Vec3(2.5, 2, 4.5)));
        p.setYRot(180);
        BlockEntity rack = h.getLevel().getBlockEntity(h.absolutePos(at));
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(7);
        sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Mine"));
        ItemStack was = sword.copy();
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        call(rack, "click", p, 0);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(call(rack, "job", 0) == null, "it still puts the sword away"))
            .thenExecute(() -> {
                h.assertTrue(p.getMainHandItem().isEmpty() && is(was, (ItemStack) call(rack, "item", 0)), "the sword is not in the rack as it was");
                call(rack, "click", p, 0);
            })
            .thenIdle(2)
            .thenExecute(() -> {
                h.setBlock(at, Blocks.AIR);
                int held = p.getMainHandItem().is(Items.DIAMOND_SWORD) ? 1 : 0;
                h.assertTrue(lying(h, Items.DIAMOND_SWORD) + held == 1, "swords: " + lying(h, Items.DIAMOND_SWORD) + " on the floor, " + held + " in the hand");
            })
            .thenIdle(40)
            .thenExecute(() -> {
                int held = p.getMainHandItem().is(Items.DIAMOND_SWORD) ? 1 : 0;
                h.assertTrue(lying(h, Items.DIAMOND_SWORD) + held == 1, "and later: " + lying(h, Items.DIAMOND_SWORD) + " on the floor, " + held + " in the hand");
                Round33GameTests.remove(p);
            })
            .thenSucceed();
    }

    /** Its number of origin is added when it is put away: all else has to be what it was. */
    private static boolean is(ItemStack was, ItemStack now) {
        return now.is(was.getItem()) && now.getDamageValue() == was.getDamageValue() && now.getHoverName().equals(was.getHoverName()) && now.getEnchantments().equals(was.getEnchantments());
    }

    /** The ten buildings are offered, the four of before are not, and a job that was begun with one of them still finds it. */
    @GameTest(template = "empty", batch = "round111489_plans", timeoutTicks = 20)
    public static void theTenBuildingsAreOffered(GameTestHelper h) {
        List<?> all = (List<?>) call(common("builder.BuilderStructures"), "all");
        List<String> ids = all.stream().map(b -> String.valueOf(call(b, "id"))).toList();
        for (String n : List.of("room", "hall", "breech", "base", "cell", "well", "stack", "hangar", "command", "line")) h.assertTrue(ids.contains("mio_icif:arsenal_" + n), "no arsenal_" + n + " in " + ids);
        for (String n : List.of("bastion_room", "bastion_hall", "bastion_chamber")) {
            h.assertTrue(!ids.contains("mio_icif:" + n), n + " is still offered");
            h.assertTrue(call(common("builder.BuilderStructures"), "blueprint", ResourceLocation.fromNamespaceAndPath("mio_icif", n)) != null, n + " is gone for who has begun it");
        }
        h.succeed();
    }

    /** An order makes the doors near its owner ready, and they shut again by themselves. */
    @GameTest(template = "empty", batch = "round111489_rouse", timeoutTicks = 400)
    public static void aDoorThatIsReadyShutsAgain(GameTestHelper h) {
        BlockPos at = door(h);
        BlockEntity drive = h.getLevel().getBlockEntity(h.absolutePos(at));
        call(drive, "builtFor", UUID.randomUUID(), "nobody");
        h.startSequence()
            .thenIdle(5)
            .thenExecute(() -> { long now = h.getLevel().getGameTime(); call(drive, "readies", now + 5, now + 60); })
            .thenIdle(3)
            .thenExecute(() -> h.assertTrue(free(h) == 0, "before its time"))
            .thenWaitUntil(() -> h.assertTrue(free(h) == 9, "open: " + free(h)))
            .thenWaitUntil(() -> h.assertTrue(free(h) == 0, "it stays open"))
            .thenSucceed();
    }
}
