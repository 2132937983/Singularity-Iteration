package sitest.content;

import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import com.miophas.singularity_iteration.core.runtime.processing.ItemMoves;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** 0.1.11.405: a move between a machine and a neighbour keeps the number of items, whatever the neighbour answers. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ItemMovesGameTests {
    private ItemMovesGameTests() {}

    private static StoredItems slots(int size, ItemStack... stacks) {
        StoredItems slots = new StoredItems(size);
        for (int i = 0; i < stacks.length; i++) slots.setStackInSlot(i, stacks[i]);
        return slots;
    }

    private static int count(ItemStackHandler... all) {
        int n = 0;
        for (ItemStackHandler slots : all) for (int i = 0; i < slots.getSlots(); i++) n += slots.getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = "empty")
    public static void movesKeepTheCount(GameTestHelper h) {
        StoredItems own = slots(1, new ItemStack(Items.IRON_INGOT, 40)), chest = slots(2, new ItemStack(Items.IRON_INGOT, 50), new ItemStack(Items.DIRT, 64));
        h.assertTrue(ItemMoves.push(null, own, 0, chest, 64) == 14 && own.getStackInSlot(0).getCount() == 26, "a push into 14 free places");
        h.assertTrue(ItemMoves.push(null, own, 0, chest, 64) == 0 && count(own, chest) == 154, "a push into a full chest");
        h.assertTrue(ItemMoves.pull(null, chest, own, 0, 8) == 8 && own.getStackInSlot(0).getCount() == 34, "a pull of 8");
        h.assertTrue(ItemMoves.pull(null, chest, own, 0, 64) == 30 && own.getStackInSlot(0).getCount() == 64, "a pull up to a full stack");
        h.assertTrue(ItemMoves.pull(null, chest, own, 0, 64) == 0 && count(own, chest) == 154, "a pull into a full slot");
        h.succeed();
    }

    /** A neighbour that says one thing in a simulation and does another, or answers nonsense, never multiplies items. */
    @GameTest(template = "empty")
    public static void aLyingNeighbourGetsNothingTwice(GameTestHelper h) {
        ItemStackHandler half = new ItemStackHandler(1) {
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (simulate) return ItemStack.EMPTY;
                int take = stack.getCount() / 2;
                super.insertItem(slot, stack.copyWithCount(take), false);
                return stack.copyWithCount(stack.getCount() - take);
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return super.extractItem(slot, simulate ? amount : amount / 2, simulate);
            }
        };
        StoredItems own = slots(1, new ItemStack(Items.IRON_INGOT, 32));
        h.assertTrue(ItemMoves.push(null, own, 0, half, 64) == 16 && count(own, half) == 32, "push: " + count(own, half));
        h.assertTrue(ItemMoves.pull(null, half, own, 0, 64) == 8 && count(own, half) == 32, "pull: " + count(own, half));
        ItemStackHandler more = new ItemStackHandler(1) {
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack.copyWithCount(stack.getCount() + 5); }
        };
        h.assertTrue(ItemMoves.push(null, own, 0, more, 4) == 4 && own.getStackInSlot(0).getCount() == 20, "a remainder above the offer");
        h.succeed();
    }
}
