package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.293: the Armory hangar (a 3 x 3 x 3 multiblock with six racks round a launch pad): its rules, the structure check,
 * the remote link with its range, the rack as launch point (a display pod wins), the 8 x service on a rack, the Wingman pad
 * and the link given back when the pad breaks.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111293GameTests {
    private Round111293GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2), PAD = new BlockPos(8, 2, 8), POD = new BlockPos(2, 2, 6);
    private static final int CHEST_0 = 2, HEAD_1 = 7;

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
    }

    /** Builds the hangar round {@code pad} (relative) with its controller facing north. */
    private static void build(GameTestHelper h, BlockPos pad) {
        h.setBlock(pad, block("producer/block_armory_hangar"));
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 || dz == 0) {
                    h.setBlock(pad.offset(dx, 1, dz), Blocks.AIR);
                    h.setBlock(pad.offset(dx, 2, dz), Blocks.AIR);
                }
                if (dx == 0 && dz == 0) continue;
                h.setBlock(pad.offset(dx, 0, dz), block("producer/block_armory_hangar_deck"));
                if (dx != 0 && dz != 0) {
                    h.setBlock(pad.offset(dx, 1, dz), block("producer/block_armory_hangar_post"));
                    h.setBlock(pad.offset(dx, 2, dz), block("producer/block_armory_hangar_post"));
                }
            }
    }

    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack held) {
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockPos at = h.absolutePos(rel);
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        h.getLevel().getBlockState(at).useItemOn(held, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack remote(GameTestHelper h, BlockPos armoryRel) {
        ItemStack remote = ArmoryServiceGameTests.si("normal/item_armory_remote");
        @SuppressWarnings("unchecked")
        var type = (net.minecraft.core.component.DataComponentType<GlobalPos>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("mio_icif", "armory_target"));
        remote.set(type, GlobalPos.of(h.getLevel().dimension(), h.absolutePos(armoryRel)));
        return remote;
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void hangarRules(GameTestHelper h) {
        Class<?> r = Round33GameTests.common("armory.HangarRules");
        BlockPos pad = new BlockPos(10, 64, 10);
        h.assertTrue(((java.util.List<?>) call(r, "decks", pad)).size() == 8 && ((java.util.List<?>) call(r, "posts", pad)).size() == 8
            && ((java.util.List<?>) call(r, "inside", pad)).size() == 10, "8 decks, 8 posts, 10 clear spots");
        double[] mid = (double[]) call(r, "rackOffset", 0);
        double[] last = (double[]) call(r, "rackOffset", 5);
        h.assertTrue(Math.abs(mid[0] + last[0]) < 1e-9 && Math.abs(mid[1] - last[1]) < 1e-9, "racks are symmetric round the back");
        for (int i = 0; i < 6; i++) {
            double[] o = (double[]) call(r, "rackOffset", i);
            h.assertTrue(Math.abs(Math.hypot(o[0], o[1]) - 17.0 / 16.0) < 1e-9, "rack " + i + " on the ring");
        }
        double[] south = (double[]) call(r, "toWorld", 0.0, 1.0, Direction.SOUTH);
        double[] north = (double[]) call(r, "toWorld", 0.0, 1.0, Direction.NORTH);
        h.assertTrue(Math.abs(north[1] - 1) < 1e-9 && Math.abs(south[1] + 1) < 1e-9, "turns with the pad");
        h.succeed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hangar", timeoutTicks = 20)
    public static void hangarFormsAndBreaks(GameTestHelper h) {
        build(h, PAD);
        BlockEntity hangar = h.getBlockEntity(PAD);
        call(hangar, "checkStructure");
        h.assertTrue((boolean) call(hangar, "formed"), "the full hangar forms");
        h.setBlock(PAD.offset(0, 1, 1), Blocks.STONE);
        call(hangar, "checkStructure");
        h.assertTrue(!(boolean) call(hangar, "formed"), "a block on the cross breaks it");
        h.setBlock(PAD.offset(0, 1, 1), Blocks.AIR);
        h.setBlock(PAD.offset(1, 2, 1), Blocks.AIR);
        call(hangar, "checkStructure");
        h.assertTrue(!(boolean) call(hangar, "formed"), "a missing post breaks it");
        h.setBlock(PAD.offset(1, 2, 1), block("producer/block_armory_hangar_post"));
        h.setBlock(PAD.offset(1, 1, 0), Blocks.TORCH);   // no collision: still clear
        call(hangar, "checkStructure");
        h.assertTrue((boolean) call(hangar, "formed"), "a torch does not block");
        var level = h.getLevel();
        for (BlockPos rel : new BlockPos[]{PAD, PAD.offset(1, 0, 0), PAD.offset(1, 1, 1)}) {
            BlockPos at = h.absolutePos(rel);
            h.assertTrue(!Block.getDrops(level.getBlockState(at), level, at, level.getBlockEntity(at)).isEmpty(), "drops itself: " + rel);
        }
        h.succeed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hangar", timeoutTicks = 60)
    public static void hangarLinksAndLaunchesFromTheRacks(GameTestHelper h) {
        var armory = ArmoryServiceGameTests.armory(h, 900_000);
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        call(armory, "tryBind", p);
        armory.getItemHandler().insertItem(HEAD_1, new ItemStack(Items.IRON_HELMET), false);
        build(h, PAD);
        BlockEntity hangar = h.getBlockEntity(PAD);
        call(hangar, "checkStructure");
        use(h, p, PAD, remote(h, ARMORY));
        h.assertTrue(h.absolutePos(ARMORY).equals(call(hangar, "armoryPos")), "the remote links the pad");
        h.assertTrue(h.absolutePos(PAD).equals(call(armory, "hangarPos")), "the Armory knows its hangar");
        h.assertTrue((int) call(hangar, "rackMask") == 0b111111, "all six suits hang on the racks, got " + call(hangar, "rackMask"));
        Vec3 rack1 = (Vec3) call(hangar, "rackPoint", 1);
        h.assertTrue(rack1.equals(call(armory, "launchTopFor", 1)), "suit 1 launches from its rack");
        h.assertTrue((int) call(armory, "serviceBoost", 1) == 8, "8 x service on a rack");
        Vec3 pad = (Vec3) call(hangar, "padTop");
        h.assertTrue(pad.equals(call(armory, "wingmanTopFor", 1)), "Wingmen use the pad");
        h.assertTrue(h.absolutePos(PAD).equals(call(armory, "wingmanStation", 1)), "the pad's iris opens for a Wingman");
        Vec3 centre = Vec3.atBottomCenterOf(h.absolutePos(PAD));
        h.assertTrue(rack1.y > centre.y + 1 && rack1.subtract(centre).horizontalDistance() > 1.0
            && rack1.subtract(centre).horizontalDistance() < 1.2, "rack point above the deck round the pad: " + rack1);
        // a display pod takes suit 0 off its rack
        h.setBlock(POD, block("producer/block_armor_showcase"));
        use(h, p, POD, remote(h, ARMORY));
        call(hangar, "refresh");
        h.assertTrue(((int) call(hangar, "rackMask") & 1) == 0, "suit 0 left its rack for the pod");
        h.assertTrue((int) call(armory, "serviceBoost", 0) == 1, "no boost in a pod");
        Vec3 podTop = (Vec3) call(h.getBlockEntity(POD), "launchTop");
        h.assertTrue(podTop.equals(call(armory, "launchTopFor", 0)), "the pod wins for suit 0");
        // a far hangar does not link
        BlockPos far = new BlockPos(12, 12, 12);
        h.setBlock(far, block("producer/block_armory_hangar"));
        use(h, p, far, remote(h, ARMORY));
        h.assertTrue(call(h.getBlockEntity(far), "armoryPos") == null, "17 blocks is too far");
        // breaking the pad gives the link back
        h.setBlock(PAD, Blocks.AIR);
        h.assertTrue(call(armory, "hangarPos") == null, "a broken pad unlinks");
        h.assertTrue((int) call(armory, "serviceBoost", 1) == 1 && call(armory, "launchTopFor", 1).equals(call(armory, "launchTop")),
            "the Armory is the launch point again");
        p.discard();
        h.succeed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_hangar", timeoutTicks = 80)
    public static void rackRepairsEightTimesFaster(GameTestHelper h) {
        var armory = ArmoryServiceGameTests.armory(h, 900_000);
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        call(armory, "tryBind", p);
        ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chest.setDamageValue(400);
        armory.getItemHandler().insertItem(CHEST_0, chest, false);
        build(h, PAD);
        call(h.getBlockEntity(PAD), "checkStructure");
        use(h, p, PAD, remote(h, ARMORY));
        int[] at = {-1};
        int[] tick = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            int damage = armory.getItemHandler().getStackInSlot(CHEST_0).getDamageValue();
            if (now == 20) at[0] = damage;
            if (now == 30) {
                int repaired = at[0] - damage;
                h.assertTrue(repaired == 80, "10 ticks on a rack repair 80 points, got " + repaired + " (" + at[0] + " -> " + damage + ")");
                p.discard();
                h.succeed();
            }
        });
    }
}
