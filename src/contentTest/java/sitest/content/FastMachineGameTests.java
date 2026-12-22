package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_sorter_elc;
import com.miophas.singularity_iteration.common.machine.canner.CannerBlockEntity;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** 0.1.11.437: machines that run many operations in one tick: their buffer, their batches and the items that they move. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class FastMachineGameTests {
    private FastMachineGameTests() {}

    private static Item item(String path) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", path)).orElseThrow(); }
    private static Block block(String path) { return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("mio_icif", path)).orElseThrow(); }
    private static ItemStack overclockers(int n) { return new ItemStack(item("upgrade/overclocker_upgrade"), n); }

    /** Puts overclockers into the first slot that takes them; false for a machine without such a slot. */
    private static boolean overclock(AbstractProcessingMachineBlockEntity machine) {
        IItemHandler slots = machine.getItemHandler();
        for (int i = 0; i < slots.getSlots(); i++)
            if (slots.isItemValid(i, overclockers(1))) return slots.insertItem(i, overclockers(32), false).getCount() < 32;
        return false;
    }

    /** The grid and the wireless induction fill a machine up to the size that its storage has, for every machine there is. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void theBufferHasOneSize(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        List<String> wrong = new ArrayList<>();
        int machines = 0, grown = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("mio_icif") || !(block instanceof EntityBlock made)) continue;
            if (!(made.newBlockEntity(at, block.defaultBlockState()) instanceof AbstractProcessingMachineBlockEntity machine)) continue;
            machine.setLevel(h.getLevel());
            long before = machine.getEnergyStorageInternal().getCapacity();
            if (!overclock(machine)) continue;
            machines++;
            AbstractProcessingMachineBlockEntity.tick(h.getLevel(), at, block.defaultBlockState(), machine);
            long stored = machine.getEnergyStorageInternal().getCapacity(), offered = machine.getEffectiveCapacity();
            if (stored != offered) wrong.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + " " + stored + " / " + offered);
            if (stored > before) grown++;
            machine.setRemoved();
        }
        h.assertTrue(machines > 20 && grown > 10, machines + " machines, " + grown + " with a larger buffer");
        h.assertTrue(wrong.isEmpty(), "storage / grid: " + wrong);
        h.succeed();
    }

    /** What a move leaves in a chest or barrel is what the handler of NeoForge leaves there, for any contents. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aBarrelIsFilledAsByItsHandler(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, Blocks.BARREL);
        Container barrel = (Container) h.getBlockEntity(at);
        IItemHandler handler = new InvWrapper(barrel);
        Item[] kinds = {Items.IRON_INGOT, Items.ENDER_PEARL, Items.IRON_SWORD, Items.GOLD_INGOT};
        Random random = new Random(437);
        for (int round = 0; round < 300; round++) {
            var expected = new ItemStackHandler(barrel.getContainerSize());
            for (int i = 0; i < barrel.getContainerSize(); i++) {
                ItemStack there = ItemStack.EMPTY;
                if (random.nextInt(8) != 0) {
                    there = new ItemStack(kinds[random.nextInt(kinds.length)]);
                    there.setCount(1 + random.nextInt(there.getMaxStackSize()));
                }
                barrel.setItem(i, there.copy());
                expected.setStackInSlot(i, there.copy());
            }
            ItemStack sent = new ItemStack(kinds[random.nextInt(kinds.length)]);
            sent.setCount(1 + random.nextInt(sent.getMaxStackSize()));
            var own = new StoredItems(1);
            own.setStackInSlot(0, sent.copy());
            int moved = ItemMoves.push(null, own, 0, handler, 64);
            ItemStack rest = ItemHandlerHelper.insertItemStacked(expected, sent.copy(), false);
            h.assertTrue(moved == sent.getCount() - rest.getCount() && ItemStack.matches(own.getStackInSlot(0), rest), "round " + round + ": moved " + moved + ", left " + own.getStackInSlot(0));
            for (int i = 0; i < barrel.getContainerSize(); i++)
                h.assertTrue(ItemStack.matches(barrel.getItem(i), expected.getStackInSlot(i)), "round " + round + ", slot " + i + ": " + barrel.getItem(i) + " / " + expected.getStackInSlot(i));
        }
        barrel.clearContent();
        h.succeed();
    }

    /** One pull takes from several slots until it has what it wants, and other items stay where they are. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aPullGoesOnOverSeveralSlots(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, Blocks.BARREL);
        Container barrel = (Container) h.getBlockEntity(at);
        for (int i = 0; i < 27; i++) barrel.setItem(i, new ItemStack(i % 3 == 0 ? Items.DIRT : Items.COBBLESTONE, 10));
        var own = new StoredItems(1);
        own.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 4));
        int came = ItemMoves.pull(null, new InvWrapper(barrel), own, 0, 64);
        h.assertTrue(came == 60 && own.getStackInSlot(0).getCount() == 64, "came " + came);
        h.assertTrue(barrel.countItem(Items.COBBLESTONE) == 120 && barrel.countItem(Items.DIRT) == 90, "the barrel has " + barrel.countItem(Items.COBBLESTONE) + " + " + barrel.countItem(Items.DIRT));
        barrel.clearContent();
        h.succeed();
    }

    /** A comparator at the barrel sees what an ejector put in and what a pull took out, though the barrel tells it only once. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aComparatorSeesTheMoves(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 1), meter = at.east();
        h.setBlock(at.east().below(), Blocks.STONE);
        h.setBlock(at, Blocks.BARREL);
        h.getLevel().setBlock(h.absolutePos(meter), Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST), 3);
        Container barrel = (Container) h.getBlockEntity(at);
        var own = new StoredItems(1);
        int[] seen = new int[2];
        h.startSequence()
            .thenExecute(() -> {
                for (int i = 0; i < 27; i++) {
                    own.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
                    ItemMoves.push(null, own, 0, new InvWrapper(barrel), 64);
                }
            })
            .thenIdle(5)
            .thenExecute(() -> {
                seen[0] = ((ComparatorBlockEntity) h.getBlockEntity(meter)).getOutputSignal();
                for (int i = 0; i < 14; i++) {
                    own.setStackInSlot(0, ItemStack.EMPTY);
                    ItemMoves.pull(null, new InvWrapper(barrel), own, 0, 64);
                }
            })
            .thenIdle(5)
            .thenExecute(() -> {
                seen[1] = ((ComparatorBlockEntity) h.getBlockEntity(meter)).getOutputSignal();
                h.assertTrue(seen[0] == 15 && seen[1] == 7, "signals " + seen[0] + ", " + seen[1]);
                barrel.clearContent();
            })
            .thenSucceed();
    }

    /** Items that were on their way in a save from before 0.1.11.437 come back, in the slot or, when it is taken, with the block. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void itemsOnTheirWayInAnOldSaveComeBack(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, block("producer/block_powder_elc"));
        var machine = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
        var slots = (MachineItemHandler) machine.getItemHandler();
        slots.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 60));
        CompoundTag tag = machine.saveWithoutMetadata(provider), out = new CompoundTag(), in = new CompoundTag();
        out.put("pending", new ItemStack(Items.SAND, 5).save(provider));
        in.put("pending", new ItemStack(Items.COBBLESTONE, 9).save(provider));
        tag.put("scex_item_output_pending", out);
        tag.put("scex_item_input_pending", in);
        machine.loadWithComponents(tag, provider);
        CompoundTag again = machine.saveWithoutMetadata(provider);
        h.assertFalse(again.contains("scex_item_output_pending") || again.contains("scex_item_input_pending"), "the old keys are still written");
        machine.loadWithComponents(again, provider);   // the waiting items are saved too
        AbstractProcessingMachineBlockEntity.tick(h.getLevel(), h.absolutePos(at), machine.getBlockState(), machine);
        int sand = 0;
        for (int i = 0; i < slots.getSlots(); i++) if (slots.getStackInSlot(i).is(Items.SAND)) sand += slots.getStackInSlot(i).getCount();
        h.assertTrue(sand == 5 && slots.getStackInSlot(0).getCount() == 60 && slots.keeps(), sand + " sand, " + slots.getStackInSlot(0) + ", waiting " + slots.keeps());
        slots.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 50));
        AbstractProcessingMachineBlockEntity.tick(h.getLevel(), h.absolutePos(at), machine.getBlockState(), machine);
        h.assertTrue(slots.getStackInSlot(0).getCount() == 59 && !slots.keeps(), "the slot has " + slots.getStackInSlot(0));
        h.succeed();
    }

    /** An overclocked canner fills a whole stack in one tick, pays for every can, and stops at what the tank holds. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aCannerFillsAStackAtOnce(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        var machine = new CannerBlockEntity(at, mio_icif_blocks.CANNER_ELC.get().defaultBlockState());
        machine.setLevel(h.getLevel());
        var slots = (MachineItemHandler) machine.getItemHandler();
        for (int i = 0; i < 2; i++) slots.setStackInSlot(CannerBlockEntity.UPGRADE_SLOT_START + i, overclockers(64));
        slots.setStackInSlot(CannerBlockEntity.INPUT_SLOT, new ItemStack(item("normal/item_tin_empty_can"), 64));
        slots.setStackInSlot(CannerBlockEntity.MATERIAL_SLOT, new ItemStack(Items.MELON_SLICE, 20));
        tick(h, machine);   // the buffer grows to what a tick needs
        long[] paid = new long[2];
        int[] made = new int[2];
        for (int i = 0; i < 2; i++) {
            machine.generateEnergy(Long.MAX_VALUE / 4, false);
            long before = machine.getEnergy();
            tick(h, machine);
            made[i] = 20 - slots.getStackInSlot(CannerBlockEntity.MATERIAL_SLOT).getCount();
            paid[i] = before - machine.getEnergy();
        }
        h.assertTrue(made[0] == 20 && made[1] == 20 && !slots.getStackInSlot(CannerBlockEntity.OUTPUT_SLOT).isEmpty(), "made " + made[0] + ", then " + made[1]);
        h.assertTrue(paid[0] > 0 && paid[0] % 20 == 0 && paid[1] == 0, "paid " + paid[0] + ", then " + paid[1]);
        machine.setRemoved();
        h.succeed();
    }

    private static void tick(GameTestHelper h, AbstractProcessingMachineBlockEntity machine) {
        AbstractProcessingMachineBlockEntity.tick(h.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
    }

    /** The electric sorter asks its neighbours for their size once a tick: a filtered item still goes to the largest one that has its filter. */
    @GameTest(template = "empty", timeoutTicks = 240)
    public static void aSorterStillPrefersTheLargestNeighbour(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2), rest = at.below(), small = at.west(), large = at.east(), iron = at.north();
        h.setBlock(at, block("producer/block_sorter_elc"));
        for (BlockPos box : List.of(rest, large, iron)) h.setBlock(box, Blocks.BARREL);
        h.setBlock(small, Blocks.DISPENSER);
        mio_icif_sorter_elc sorter = h.getBlockEntity(at);
        int perFace = mio_icif_sorter_elc.FILTER_SLOTS_PER_DIRECTION;
        for (int dir = 0; dir < 6; dir++) {
            Direction face = mio_icif_sorter_elc.FILTER_DIRECTIONS[dir];
            if (face == Direction.WEST || face == Direction.EAST) sorter.setFilterStack(dir * perFace, new ItemStack(Items.COBBLESTONE));
            if (face == Direction.NORTH) sorter.setFilterStack(dir * perFace + 3, new ItemStack(Items.IRON_INGOT, 2));
        }
        int slot = mio_icif_sorter_elc.BUFFER_SLOT_START;
        for (ItemStack stack : List.of(new ItemStack(Items.COBBLESTONE, 3), new ItemStack(Items.IRON_INGOT, 5), new ItemStack(Items.DIRT, 3)))
            sorter.getItemHandler().insertItem(slot++, stack, false);
        h.onEachTick(() -> sorter.getEnergyStorageInternal().setStored(10_000));
        h.runAfterDelay(200, () -> {
            h.assertTrue(count(h, large, Items.COBBLESTONE) == 3 && count(h, small, Items.COBBLESTONE) == 0,
                "cobblestone goes to the barrel, not to the smaller dispenser: " + count(h, large, Items.COBBLESTONE) + " and " + count(h, small, Items.COBBLESTONE));
            h.assertTrue(count(h, iron, Items.IRON_INGOT) == 4, "iron goes in pairs: " + count(h, iron, Items.IRON_INGOT));
            h.assertTrue(count(h, rest, Items.DIRT) == 3 && count(h, rest, Items.IRON_INGOT) == 0, "what has no filter goes to the default side");
            h.succeed();
        });
    }

    private static int count(GameTestHelper h, BlockPos at, Item item) {
        return ((Container) h.getBlockEntity(at)).countItem(item);
    }
}
