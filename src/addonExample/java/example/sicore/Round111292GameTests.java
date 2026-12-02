package example.sicore;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.292: the display pod (the Armor Showcase as a two-block glass pod): its rules, the two halves (an older one-block
 * showcase grows its glass, the glass forwards uses and breaking), and the launch pod of an Armory suit.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111292GameTests {
    private Round111292GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2), POD = new BlockPos(4, 2, 4), POD2 = new BlockPos(6, 2, 4);

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static void setPod(GameTestHelper h, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armor_showcase")));
    }

    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel, ItemStack held) {
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockPos at = h.absolutePos(rel);
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        h.getLevel().getBlockState(at).useItemOn(held, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void podRules(GameTestHelper h) {
        Class<?> r = Round33GameTests.common("armory.ShowcasePodRules");
        h.assertTrue((boolean) call(r, "inRange", true, 256.0) && !(boolean) call(r, "inRange", true, 257.0)
            && !(boolean) call(r, "inRange", false, 1.0), "range: 16 blocks, same dimension");
        h.assertTrue((int) call(r, "accent", "armor/item_armor_quantum_chestplate") == 0x9FDCFF
            && (int) call(r, "accent", "armor/item_armor_nano_chestplate") == 0x7CFFB2
            && (int) call(r, "accent", "diamond_chestplate") == 0x55D8FF, "accent colours");
        h.assertTrue((int) call(r, "leds", -1F) == 0 && (int) call(r, "leds", 0.01F) == 1 && (int) call(r, "leds", 0.5F) == 5
            && (int) call(r, "leds", 1F) == 10, "charge lights");
        h.assertTrue((float) call(r, "turnTowards", 350F, 10F, 1F) == 359F && (float) call(r, "turnTowards", 0F, 5F, 1F) == 5F,
            "turns the short way, 9 degrees a tick");
        h.succeed();
    }

    @GameTest(template = "reactor_loop", batch = "armory_showcase", timeoutTicks = 40)
    public static void podGrowsForwardsAndBreaksWhole(GameTestHelper h) {
        setPod(h, POD);   // like a showcase of an older save: only the lower half
        BlockPos up = POD.above();
        h.runAfterDelay(2, () -> {
            var upper = h.getBlockState(up);
            h.assertTrue(upper.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER, "the glass grew on the first tick");
            h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(up)) == null, "the glass holds no block entity");
            ServerPlayer p = ArmoryServiceGameTests.player(h);
            use(h, p, up, new ItemStack(Items.DIAMOND_CHESTPLATE));
            BlockEntity pod = h.getBlockEntity(POD);
            @SuppressWarnings("unchecked")
            List<ItemStack> shown = (List<ItemStack>) call(pod, "display");
            h.assertTrue(shown.get(1).is(Items.DIAMOND_CHESTPLATE), "a use on the glass reaches the pod");
            Vec3 top = (Vec3) call(pod, "launchTop");
            h.assertTrue(Math.abs(top.y - (h.absolutePos(POD).getY() + 2.05)) < 1e-6, "launch point in the top cap: " + top);
            var level = h.getLevel();
            h.assertTrue(net.minecraft.world.level.block.Block.getDrops(level.getBlockState(h.absolutePos(up)), level, h.absolutePos(up), null).isEmpty()
                && !net.minecraft.world.level.block.Block.getDrops(level.getBlockState(h.absolutePos(POD)), level, h.absolutePos(POD), pod).isEmpty(),
                "only the lower half drops the pod");
            p.gameMode.destroyBlock(h.absolutePos(up));
            h.assertTrue(h.getBlockState(POD).isAir() && h.getBlockState(up).isAir(), "breaking the glass breaks the pod");
            List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POD)).inflate(2));
            long chests = drops.stream().filter(e -> e.getItem().is(Items.DIAMOND_CHESTPLATE)).count();
            h.assertTrue(chests == 1, "the outfit drops once, got " + chests + " chestplates");
            p.discard();
            h.succeed();
        });
    }

    @GameTest(template = "reactor_loop", batch = "armory_showcase", timeoutTicks = 120)
    public static void podIsTheLaunchPointOfItsSuit(GameTestHelper h) {
        var armory = ArmoryServiceGameTests.armory(h, 900_000);
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        call(armory, "tryBind", p);
        armory.getItemHandler().insertItem(1, new ItemStack(Items.IRON_HELMET), false);   // suit 0 helmet
        setPod(h, POD);
        setPod(h, POD2);
        ItemStack remote = ArmoryServiceGameTests.si("normal/item_armory_remote");
        @SuppressWarnings("unchecked")
        var type = (net.minecraft.core.component.DataComponentType<GlobalPos>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("mio_icif", "armory_target"));
        remote.set(type, GlobalPos.of(h.getLevel().dimension(), h.absolutePos(ARMORY)));
        BlockEntity pod = h.getBlockEntity(POD), pod2 = h.getBlockEntity(POD2);
        use(h, p, POD, remote);                                       // suit 0
        h.assertTrue((boolean) call(pod, "launchPod"), "a nearby Armory makes the pod a launch pod");
        h.assertTrue(h.absolutePos(POD).equals(call(armory, "podOf", 0)), "the Armory knows the pod of suit 0");
        Vec3 top = (Vec3) call(pod, "launchTop");
        h.assertTrue(top.equals(call(armory, "launchTopFor", 0)), "suit 0 launches from the pod");
        h.assertTrue(call(armory, "launchTopFor", 1).equals(call(armory, "launchTop")), "suit 1 launches from the Armory");
        // summon: the helmet starts at the iris of the pod
        Object result = call(armory, "summon", p, 0);
        h.assertTrue((boolean) call(result, "ok"), "summon ok: " + call(result, "message"));
        h.runAfterDelay(1, () -> {
            Class<?> pieceClass = Round33GameTests.common("armory.ArmoryPieceEntity");
            List<Entity> flying = h.getLevel().getEntities((Entity) null, new AABB(h.absolutePos(POD)).inflate(48), pieceClass::isInstance);
            h.assertTrue(!flying.isEmpty(), "a piece flies");
            Vec3 start = (Vec3) call(flying.get(0), "start");
            h.assertTrue(Math.abs(start.y - top.y) < 0.05 && start.subtract(top).horizontalDistance() < 0.8,
                "it starts at the pod: " + start + " vs " + top);
            // a second pod takes suit 0: the first unlinks itself within a second
            use(h, p, POD2, remote);
            h.assertTrue(h.absolutePos(POD2).equals(call(armory, "podOf", 0)), "the second pod took suit 0");
            h.runAfterDelay(25, () -> {
                h.assertTrue(!(boolean) call(pod, "linked") && !(boolean) call(pod, "launchPod"), "the first pod unlinked");
                use(h, p, POD2, remote);                              // next suit: 1
                h.assertTrue(call(armory, "podOf", 0) == null && h.absolutePos(POD2).equals(call(armory, "podOf", 1)), "picking suit 1 moves the pod");
                h.setBlock(POD2, net.minecraft.world.level.block.Blocks.AIR);
                h.assertTrue(call(armory, "podOf", 1) == null, "a broken pod gives its suit back to the Armory");
                p.discard();
                h.succeed();
            });
        });
    }
}
