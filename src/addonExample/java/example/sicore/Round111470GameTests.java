package example.sicore;

import static example.sicore.Round33GameTests.call;
import static example.sicore.Round33GameTests.common;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.470, the base: a module is one thing in the hand, in the world and for the Blueprint Builder; a door works by itself; a gear wall loses nothing. Where modules
 * stand, what one bumps into and the three buildings are unit tests ({@code KitTest}, {@code PlansTest}). Written without a run: see docs/design/bastion2.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111470GameTests {
    private Round111470GameTests() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }
    private static Block module(String name) { return BuiltInRegistries.BLOCK.get(id("bastion/" + name)); }

    private static List<BlockPos> cells(GameTestHelper h, Block block) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(h.absolutePos(new BlockPos(-3, 0, -3)), h.absolutePos(new BlockPos(8, 9, 8))))
            if (h.getLevel().getBlockState(p).is(block)) out.add(p.immutable());
        return out;
    }

    private static int lying(GameTestHelper h, Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(2, 2, 2))).inflate(9), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Somebody puts it on the stone in the middle and looks to the north while doing it. */
    private static ServerPlayer put(GameTestHelper h, String name) {
        h.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        p.moveTo(h.absoluteVec(new Vec3(2.5, 2, 4.5)));
        p.setYRot(180);
        ItemStack stack = new ItemStack(module(name).asItem(), 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos on = h.absolutePos(new BlockPos(2, 1, 2));
        ((BlockItem) stack.getItem()).place(new BlockPlaceContext(h.getLevel(), p, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atCenterOf(on).add(0, .5, 0), Direction.UP, on, false)));
        h.assertTrue(stack.getCount() == 1, "one click takes one " + name + ", left: " + stack.getCount());
        return p;
    }

    private static void clear(GameTestHelper h, Block block) {
        List<BlockPos> left = cells(h, block);
        if (!left.isEmpty()) h.getLevel().removeBlock(left.get(0), false);
    }

    /** Sixteen blocks for one item, and one item for sixteen blocks, whichever of them is broken. */
    @GameTest(template = "empty", batch = "round111470_module", timeoutTicks = 20)
    public static void aModuleIsOneThing(GameTestHelper h) {
        Block wall = module("wall_a");
        ServerPlayer p = put(h, "wall_a");
        List<BlockPos> cells = cells(h, wall);
        h.assertTrue(cells.size() == 16, "a wall has " + cells.size() + " cells");
        h.getLevel().destroyBlock(cells.get(9), true, p);
        h.assertTrue(cells(h, wall).isEmpty(), "left of the wall: " + cells(h, wall).size());
        h.assertTrue(lying(h, wall.asItem()) == 1, "it gave " + lying(h, wall.asItem()) + " walls");
        Round33GameTests.remove(p);
        h.succeed();
    }

    /** With redstone it opens, its way is free of blocks to bump into, and without it shuts again. */
    @GameTest(template = "empty", batch = "round111470_door", timeoutTicks = 400)
    public static void aDoorFollowsItsSignal(GameTestHelper h) {
        Block door = module("door");
        Round33GameTests.remove(put(h, "door"));
        List<BlockPos> cells = cells(h, door);
        h.assertTrue(cells.size() == 16, "a door has " + cells.size() + " cells");
        BlockPos side = cells.get(0).relative(Direction.NORTH);
        h.startSequence()
            .thenIdle(5)
            .thenExecute(() -> h.assertTrue(free(h, cells) < 4, "it stands open by itself: " + free(h, cells)))
            .thenExecute(() -> h.getLevel().setBlock(side, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3))
            .thenWaitUntil(() -> h.assertTrue(free(h, cells) >= 4, "it does not open"))
            .thenExecute(() -> h.getLevel().setBlock(side, Blocks.AIR.defaultBlockState(), 3))
            .thenWaitUntil(() -> h.assertTrue(free(h, cells) < 4, "it does not shut"))
            .thenExecute(() -> clear(h, door))
            .thenSucceed();
    }

    /** Cells one can walk through. */
    private static int free(GameTestHelper h, List<BlockPos> cells) {
        return (int) cells.stream().filter(c -> h.getLevel().getBlockState(c).getCollisionShape(h.getLevel(), c).isEmpty()).count();
    }

    /** In, saved and loaded, and out again: one sword all the time. Broken, the wall gives it back. */
    @GameTest(template = "empty", batch = "round111470_gear", timeoutTicks = 300)
    public static void aGearWallLosesNothing(GameTestHelper h) {
        Block block = module("gear_wall");
        ServerPlayer p = put(h, "gear_wall");
        BlockEntity wall = cells(h, block).stream().map(c -> h.getLevel().getBlockEntity(c)).filter(java.util.Objects::nonNull).findFirst().orElseThrow();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(7);
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        call(wall, "click", p, 1);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(call(wall, "job", 1) == null, "it still puts the sword away"))
            .thenExecute(() -> {
                h.assertTrue(p.getMainHandItem().isEmpty() && ((ItemStack) call(wall, "item", 1)).getDamageValue() == 7, "the sword is not on the wall");
                BlockEntity copy = BlockEntity.loadStatic(wall.getBlockPos(), wall.getBlockState(), wall.saveWithFullMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
                h.assertTrue(copy != null && ItemStack.matches((ItemStack) call(copy, "item", 1), (ItemStack) call(wall, "item", 1)), "a reload changes what hangs there");
                call(wall, "click", p, 1);
            })
            .thenWaitUntil(() -> h.assertTrue(p.getMainHandItem().is(Items.DIAMOND_SWORD), "the sword does not come back"))
            .thenExecute(() -> {
                h.assertTrue(((ItemStack) call(wall, "item", 1)).isEmpty(), "now there are two");
                call(wall, "click", p, 1);
            })
            .thenIdle(60)
            .thenExecute(() -> {
                clear(h, block);
                h.assertTrue(lying(h, Items.DIAMOND_SWORD) == 1, "the broken wall gave " + lying(h, Items.DIAMOND_SWORD) + " swords");
                Round33GameTests.remove(p);
            })
            .thenSucceed();
    }

    /** What the builder takes for the three buildings: each module once, and what it shows of them is all of them. */
    @GameTest(template = "empty", batch = "round111470_plans", timeoutTicks = 20)
    public static void aBuildingCostsItsModules(GameTestHelper h) {
        Map<String, int[]> sizes = Map.of("bastion_room", new int[]{14, 7, 10}, "bastion_hall", new int[]{22, 11, 22}, "bastion_chamber", new int[]{32, 19, 32});
        Map<?, ?> plans = (Map<?, ?>) call(common("bastion.build.Plans"), "all");
        sizes.forEach((name, size) -> {
            Object blueprint = call(common("builder.BuilderStructures"), "blueprint", id(name));
            h.assertTrue(blueprint != null, "no " + name);
            net.minecraft.core.Vec3i is = (net.minecraft.core.Vec3i) call(blueprint, "size");
            h.assertTrue(is.getX() == size[0] && is.getY() == size[1] && is.getZ() == size[2], name + " is " + is);
            List<?> entries = (List<?>) call(blueprint, "entries"), whole = (List<?>) call(common("builder.BuiltModules"), "whole", entries), modules = (List<?>) call(plans.get(name), "stands");
            long blocks = ((List<?>) call(plans.get(name), "cells")).stream().filter(c -> call(c, "of") == null).count();
            h.assertTrue(whole.size() == modules.size() + blocks, name + " costs " + whole.size() + " for " + modules.size() + " modules and " + blocks + " blocks");
            h.assertTrue(((List<?>) call(common("builder.BuiltModules"), "shown", whole)).size() == entries.size(), name + " is not shown as it is");
        });
        h.succeed();
    }

    /** One wall in the interface is enough for a wall, and the builder sets down all of it. */
    @GameTest(template = "empty", batch = "round111470_builder", timeoutTicks = 600)
    public static void theBuilderSetsDownAModule(GameTestHelper h) throws Exception {
        BlockPos at = new BlockPos(1, 2, 1), store = new BlockPos(1, 2, 3);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(id("producer/block_blueprint_builder")));
        h.setBlock(store, BuiltInRegistries.BLOCK.get(id("producer/block_material_interface")));
        Block wall = module("wall_a");
        BlockEntity builder = h.getBlockEntity(at), box = h.getBlockEntity(store);
        h.assertTrue(((ItemStack) call(box, "insert", new ItemStack(wall.asItem()))).isEmpty(), "the interface takes no wall");
        ServerPlayer p = ArmoryServiceGameTests.player(h);
        Class<?> up = common("builder.BlueprintUploads");
        Path dir = (Path) call(up, "folder", p.getUUID());
        try {
            byte[] file = wall(wall);
            h.assertTrue((int) call(up, "begin", p, builder, "wall.nbt", file.length, call(up, "sha256", file)) == 1, "the upload is not accepted");
            h.assertTrue((int) call(up, "chunk", p, 0, file) == 2, "the upload is not done");
            List<?> plan = (List<?>) call(builder, "plan"), shown = (List<?>) call(builder, "shown");
            h.assertTrue(plan != null && plan.size() == 1 && shown.size() == 16, "the plan has " + plan + ", shown " + shown);
            call(builder, "apiSetEnergy", 200_000L);
            call(builder, "action", p, 6, 0);   // A_START
        } finally {
            if (Files.isDirectory(dir)) try (Stream<Path> files = Files.walk(dir)) { files.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete()); }
            p.discard();
        }
        List<BlockPos> places = ((List<?>) call(builder, "shown")).stream().map(e -> (BlockPos) call(e, "pos")).toList();
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue((int) call(builder, "status") == 4, "the builder is not done: status " + call(builder, "status")))
            .thenExecute(() -> {
                for (BlockPos c : places) h.assertTrue(h.getLevel().getBlockState(c).is(wall), "no wall at " + c);
                h.getLevel().removeBlock(places.get(0), false);
                for (BlockPos c : places) h.assertTrue(h.getLevel().getBlockState(c).isAir(), "the wall did not go as one at " + c);
            })
            .thenSucceed();
    }

    /** A structure file with one wall, cell by cell, as a structure block saves it. */
    private static byte[] wall(Block wall) throws Exception {
        CompoundTag root = new CompoundTag();
        root.put("size", ints(4, 4, 1));
        ListTag palette = new ListTag(), blocks = new ListTag();
        for (BlockState s : wall.getStateDefinition().getPossibleStates()) {
            Object layout = call(wall, "layout", s);
            int[][] cells = (int[][]) call(layout, "cells");
            int part = (int) s.getValue(number(wall, "part"));
            if ((int) s.getValue(number(wall, "turn")) != 0 || part >= cells.length) continue;
            CompoundTag state = new CompoundTag(), values = new CompoundTag(), b = new CompoundTag();
            s.getValues().forEach((k, v) -> values.putString(k.getName(), v.toString()));
            state.putString("Name", BuiltInRegistries.BLOCK.getKey(wall).toString());
            state.put("Properties", values);
            b.putInt("state", palette.size());
            b.put("pos", ints(cells[part]));
            palette.add(state);
            blocks.add(b);
        }
        root.put("palette", palette);
        root.put("blocks", blocks);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, out);
        return out.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static Property<Integer> number(Block block, String name) { return (Property<Integer>) block.getStateDefinition().getProperty(name); }

    private static ListTag ints(int... of) {
        ListTag out = new ListTag();
        for (int i : of) out.add(IntTag.valueOf(i));
        return out;
    }
}
