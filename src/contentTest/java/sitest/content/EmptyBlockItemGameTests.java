package sitest.content;

import com.miophas.singularity_iteration.common.item.tools.mio_icif_wrench;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_items_tools;
import com.miophas.singularity_iteration.common.block.build.mio_icif_storage_box;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractTankBlockEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.410: a block that was placed and taken down again without being used is the item it was: it stacks with a new one.
 * Storage boxes and tanks wrote their whole empty inventory on the item for years.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class EmptyBlockItemGameTests {
    private EmptyBlockItemGameTests() {}

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    /** The drops of one block that a player placed, left alone for {@code ticks}, and took down. */
    static List<ItemStack> placeAndTakeDown(GameTestHelper h, ServerPlayer player, ItemStack placed, boolean wrench, int ticks) {
        return placeUseAndTakeDown(h, player, placed, wrench, ticks, be -> {});
    }

    /** As {@link #placeAndTakeDown}, with {@code use} between the two. */
    static List<ItemStack> placeUseAndTakeDown(GameTestHelper h, ServerPlayer player, ItemStack placed, boolean wrench, int ticks, Consumer<BlockEntity> use) {
        var level = h.getLevel();
        BlockPos at = h.absolutePos(AT);
        AABB area = new AABB(at).inflate(3);
        Block block = Block.byItem(placed.getItem());
        level.setBlock(at, block.defaultBlockState(), Block.UPDATE_ALL);
        BlockItem.updateCustomBlockEntityTag(level, player, at, placed);
        block.setPlacedBy(level, at, level.getBlockState(at), player, placed);
        if (level.getBlockEntity(at) != null) use.accept(level.getBlockEntity(at));
        for (int i = 0; i < ticks; i++) tick(level, at);
        ItemStack tool = new ItemStack(wrench ? mio_icif_items_tools.WRENCH.get() : Items.NETHERITE_PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var state = level.getBlockState(at);
        if (wrench) mio_icif_wrench.dismantle(level, at, state, player, tool, true);
        else player.gameMode.destroyBlock(at);
        var entities = level.getEntitiesOfClass(ItemEntity.class, area);
        var drops = entities.stream().map(e -> e.getItem().copy()).toList();
        entities.forEach(ItemEntity::discard);
        BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16));
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
        return drops;
    }

    @SuppressWarnings("unchecked")
    private static void tick(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) return;
        var ticker = (BlockEntityTicker<BlockEntity>) be.getBlockState().getTicker(level, be.getType());
        if (ticker != null) ticker.tick(level, at, be.getBlockState(), be);
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
    }

    private static final String[] BOXES = {"wood", "bronze", "iron", "adviron", "iridium", "titanium"}, TANKS = {"bronze", "iron", "titanium", "adviron", "iridium"};

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "build/block_" + path));
    }

    /** The item of {@code block} as versions before 0.1.11.410 dropped it: with the whole save, also when empty. */
    private static ItemStack oldItem(GameTestHelper h, Block block, Consumer<BlockEntity> fill) {
        BlockEntity be = ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
        fill.accept(be);
        CompoundTag tag = be.saveWithId(h.getLevel().registryAccess());
        ItemStack stack = new ItemStack(block);
        stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
        return stack;
    }

    private static void fill(BlockEntity be) {
        if (be instanceof Container box) {
            box.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
            box.setItem(box.getContainerSize() - 1, new ItemStack(Items.DIAMOND, 3));
        } else ((AbstractTankBlockEntity<?>) be).getFluidTank().fill(new FluidStack(Fluids.WATER, 1234), IFluidHandler.FluidAction.EXECUTE);
    }

    private static List<Block> boxesAndTanks() {
        return Stream.concat(Arrays.stream(BOXES).map(m -> block(m + "_storage")), Arrays.stream(TANKS).map(m -> block(m + "_tank"))).toList();
    }

    /** Filled boxes and tanks keep everything, again and again, with either tool; their tooltip says what is in them. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFilledBoxOrTankKeepsItsContents(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.setPos(h.absoluteVec(AT.getCenter()));
        List<String> wrong = new ArrayList<>();
        for (Block block : boxesAndTanks()) for (boolean wrench : new boolean[] {false, true}) {
            ItemStack item = oldItem(h, block, EmptyBlockItemGameTests::fill).copy();
            CompoundTag before = data(item);
            for (int round = 0; round < 2; round++) {
                var drops = placeAndTakeDown(h, player, item, wrench, 0);
                if (drops.size() != 1) { wrong.add(block + " drops " + drops); break; }
                item = drops.getFirst();
            }
            if (!data(item).equals(before)) wrong.add(block + " had " + before + " and has " + data(item));
            var lines = item.getTooltipLines(Item.TooltipContext.of(h.getLevel()), null, TooltipFlag.NORMAL).stream().map(Component::getContents)
                .filter(TranslatableContents.class::isInstance).map(c -> ((TranslatableContents) c).getKey()).toList();
            if (!lines.contains(block instanceof mio_icif_storage_box ? "tooltip.mio_icif.storage_box.items" : "tooltip.mio_icif.tank.fluid")) wrong.add(block + " says " + lines);
        }
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(wrong.isEmpty(), String.join("\n", wrong));
        h.succeed();
    }

    /** Empty boxes and tanks in old saves become plain items when they are read; a filled one stays, and is cleaned only once. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void oldEmptyItemsBecomePlainAgain(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        var box = new mio_icif_storage_box_entity(BlockPos.ZERO, block("iron_storage").defaultBlockState());
        for (Block block : boxesAndTanks()) {
            ItemStack empty = oldItem(h, block, be -> {});
            h.assertTrue(empty.has(DataComponents.BLOCK_ENTITY_DATA), "the old item had data");
            ItemStack loaded = ItemStack.parse(registries, empty.save(registries)).orElseThrow();
            h.assertTrue(ItemStack.isSameItemSameComponents(loaded, new ItemStack(block)), block + " loads as " + loaded.getComponentsPatch());
            h.assertTrue(box.getItemHandler().isItemValid(0, loaded), block + " empty does not go into a box");
            ItemStack filled = ItemStack.parse(registries, oldItem(h, block, EmptyBlockItemGameTests::fill).save(registries)).orElseThrow();
            h.assertTrue(data(filled).size() > 1, block + " lost its contents");
            h.assertTrue(box.getItemHandler().isItemValid(0, filled) == !(block instanceof mio_icif_storage_box), block + " filled, into a box");
            h.assertTrue(filled.copy().get(DataComponents.BLOCK_ENTITY_DATA) == filled.get(DataComponents.BLOCK_ENTITY_DATA), block + ": a copy has its own data");
        }
        h.succeed();
    }

    /** A hand does not get an iron box, but what was in it falls out; so does what is too much for one item. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aBoxThatCannotCarryItsContentsSpillsThem(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.setPos(h.absoluteVec(AT.getCenter()));
        BlockPos at = h.absolutePos(AT);
        h.setBlock(AT, block("iron_storage"));
        fill(h.getBlockEntity(AT));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.gameMode.destroyBlock(at);
        h.assertItemEntityCountIs(Items.COBBLESTONE, AT, 3, 64);
        h.assertItemEntityCountIs(Items.DIAMOND, AT, 3, 3);
        h.assertItemEntityCountIs(block("iron_storage").asItem(), AT, 3, 0);
        h.killAllEntitiesOfClass(ItemEntity.class);

        h.setBlock(AT, block("iridium_storage"));
        Container box = (Container) h.getBlockEntity(AT);
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack book = new ItemStack(Items.PAPER);
            CompoundTag big = new CompoundTag();
            big.putByteArray("big" + i, new byte[10_000]);
            book.set(DataComponents.CUSTOM_DATA, CustomData.of(big));
            box.setItem(i, book);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
        player.gameMode.destroyBlock(at);
        h.assertItemEntityCountIs(Items.PAPER, AT, 3, 126);
        h.assertItemEntityCountIs(block("iridium_storage").asItem(), AT, 3, 1);
        var dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3), e -> e.getItem().is(block("iridium_storage").asItem()));
        h.assertTrue(!dropped.getFirst().getItem().has(DataComponents.BLOCK_ENTITY_DATA), "the box still has data");
        h.killAllEntitiesOfClass(ItemEntity.class);
        h.getLevel().getServer().getPlayerList().remove(player);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anUnusedBlockStacksWithANewOne(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.setPos(h.absoluteVec(AT.getCenter()));
        Set<String> wrong = new TreeSet<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("mio_icif") || !(block instanceof EntityBlock) || block.asItem() == Items.AIR) continue;
            for (boolean wrench : new boolean[] {false, true}) for (int ticks : new int[] {0, 40}) {
                String how = id.getPath() + (wrench ? " by wrench" : " by pickaxe") + " after " + ticks + " ticks";
                try {
                    var drops = placeAndTakeDown(h, player, new ItemStack(block), wrench, ticks);
                    for (ItemStack drop : drops)
                        // a solar panel that stood for two seconds has some charge (in weak light less than 1 EU), and that is worth keeping
                        if (drop.is(block.asItem()) && !ItemStack.isSameItemSameComponents(drop, new ItemStack(block)) && (ticks == 0 || data(drop).getLong("energy") == 0 && data(drop).getLong("scex_energy_fraction") == 0))
                            wrong.add(how + ": " + drop.getComponentsPatch());
                } catch (RuntimeException e) {
                    wrong.add(how + ": " + e);
                }
            }
        }
        h.getLevel().getServer().getPlayerList().remove(player);
        h.assertTrue(wrong.isEmpty(), wrong.size() + ":\n" + String.join("\n", wrong));
        h.succeed();
    }
}
