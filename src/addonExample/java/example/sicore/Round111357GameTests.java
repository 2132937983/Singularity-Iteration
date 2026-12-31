package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.357: the induction furnace overclocked past one smelting a tick smelts the tick's batch in one step (one recipe
 * lookup per lane, take N, put N), as the electric furnace does; it ran a full check and smelting once per operation, up
 * to 64 times a tick. Each lane goes on alone when the other runs out or its output is full; the banked XP counts every
 * smelting. Unoverclocked it still smelts both lanes together.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111357GameTests {
    private Round111357GameTests() {}

    private static AbstractProcessingMachineBlockEntity furnace(GameTestHelper h, BlockPos at, int overclockers) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_induction_elc")));
        var m = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        var oc = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade"));
        for (int i = 0, left = overclockers; i < m.getUpgradeSlotCount() && left > 0; i++) {
            int n = Math.min(64, left);
            items.setStackInSlot(m.getUpgradeSlotStart() + i, new ItemStack(oc, n));
            left -= n;
        }
        hot(m);
        return m;
    }

    /** At full temperature, as a furnace that just ran. */
    private static void hot(Object m) {
        try {
            var f = m.getClass().getDeclaredField("temperature");
            f.setAccessible(true);
            f.setDouble(m, 1600.0D);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @SuppressWarnings("deprecation")
    private static void fill(AbstractProcessingMachineBlockEntity m) {
        var storage = ((AbstractEnergyBlockEntity) m).getEnergyStorageInternal();
        storage.setStored(storage.getCapacity());
    }

    private static IItemHandlerModifiable items(AbstractProcessingMachineBlockEntity m) {
        return (IItemHandlerModifiable) m.getItemHandler();
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }

    /** 32 overclockers: 64 raw iron and 10 sand go in one tick; the iron lane goes on alone after the sand runs out. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void theBatchSmeltsBothLanesAndThenOne(GameTestHelper h) {
        var m = furnace(h, new BlockPos(1, 2, 1), 32);
        items(m).setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64));
        items(m).setStackInSlot(1, new ItemStack(Items.SAND, 10));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(6, () -> {
            var it = items(m);
            check(h, it.getStackInSlot(0).isEmpty() && it.getStackInSlot(1).isEmpty(), "inputs left: " + it.getStackInSlot(0) + " " + it.getStackInSlot(1));
            check(h, it.getStackInSlot(3).is(Items.IRON_INGOT) && it.getStackInSlot(3).getCount() == 64, "iron lane: " + it.getStackInSlot(3));
            check(h, it.getStackInSlot(4).is(Items.GLASS) && it.getStackInSlot(4).getCount() == 10, "sand lane: " + it.getStackInSlot(4));
            float xp = ((Number) Round33GameTests.call(m, "getStoredExperience")).floatValue();
            check(h, Math.abs(xp - (64 * 0.7F + 10 * 0.1F)) < 0.01F, "banked XP " + xp);
            h.succeed();
        });
    }

    /** The sand lane's output is full: the iron lane still smelts, the sand stays. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFullLaneDoesNotStopTheOther(GameTestHelper h) {
        var m = furnace(h, new BlockPos(1, 2, 1), 32);
        items(m).setStackInSlot(0, new ItemStack(Items.RAW_IRON, 20));
        items(m).setStackInSlot(1, new ItemStack(Items.SAND, 5));
        items(m).setStackInSlot(4, new ItemStack(Items.GLASS, 64));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(6, () -> {
            var it = items(m);
            check(h, it.getStackInSlot(0).isEmpty() && it.getStackInSlot(3).getCount() == 20, "iron lane: " + it.getStackInSlot(0) + " -> " + it.getStackInSlot(3));
            check(h, it.getStackInSlot(1).getCount() == 5 && it.getStackInSlot(4).getCount() == 64, "sand lane: " + it.getStackInSlot(1) + " -> " + it.getStackInSlot(4));
            h.succeed();
        });
    }

    /** Unoverclocked and hot: both lanes finish together, one smelting each in 10 ticks (0.1.11.455; 12 before). */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void unoverclockedBothLanesFinishTogether(GameTestHelper h) {
        var m = furnace(h, new BlockPos(1, 2, 1), 0);
        items(m).setStackInSlot(0, new ItemStack(Items.RAW_IRON, 8));
        items(m).setStackInSlot(1, new ItemStack(Items.SAND, 8));
        h.onEachTick(() -> fill(m));
        h.runAfterDelay(30, () -> {
            var it = items(m);
            int iron = it.getStackInSlot(3).getCount(), glass = it.getStackInSlot(4).getCount();
            check(h, iron == glass && iron >= 2 && iron <= 3, "after 30 ticks iron " + iron + " glass " + glass + " (10 ticks each)");
            h.succeed();
        });
    }
}
