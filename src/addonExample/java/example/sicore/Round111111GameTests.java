package example.sicore;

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
 * 0.1.11.111 (processing overhaul M4): every processing machine overclocks exactly: n overclockers make an operation
 * take {@code base × 0.7^n} ticks (it was rounded up per tick in the machines outside the standard base: 2 overclockers
 * gave ×3 instead of ×2.04). Checked on the recycler (30 t), the advanced compressor (50 t) and the block cutter (540 t):
 * the ticks per operation the GUI shows, and the recycler's real running time.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111111GameTests {
    private Round111111GameTests() {}

    private static AbstractProcessingMachineBlockEntity place(GameTestHelper h, BlockPos at, String id) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
        return (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
    }

    private static void overclock(AbstractProcessingMachineBlockEntity m, int n) {
        IItemHandlerModifiable items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(m.getUpgradeSlotStart(), new ItemStack(BuiltInRegistries.ITEM.get(
            ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade")), n));
    }

    /** With 2 overclockers (the lengths of 0.1.11.455): ⌈30 × 0.49⌉ = 15, 50 × 0.49 = 24 (the standard machines round), ⌈540 × 0.49⌉ = 265 ticks per operation. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void exactOverclockTimes(GameTestHelper h) {
        Object[][] machines = {{"producer/block_recycler_elc", 15}, {"producer/block_compressor_advanced_elc", 24}, {"producer/block_block_cutter", 265}};
        AbstractProcessingMachineBlockEntity[] placed = new AbstractProcessingMachineBlockEntity[machines.length];
        for (int i = 0; i < machines.length; i++) {
            placed[i] = place(h, new BlockPos(1 + 2 * i, 2, 1), (String) machines[i][0]);
            overclock(placed[i], 2);
        }
        h.runAfterDelay(3, () -> {
            for (int i = 0; i < machines.length; i++) {
                int ticks = placed[i].getTicksPerOperation();
                h.assertTrue(ticks == (int) machines[i][1], machines[i][0] + " with 2 overclockers: " + ticks + " ticks per operation");
            }
            h.succeed();
        });
    }

    /**
     * The recycler with 2 overclockers: 30 × 0.49 = 14.7 ticks an operation. 0.1.11.455: running on adds up to a quarter, about a
     * seventh of it after these 235 ticks, so 17 operations and not 16 (the old rounding to ×3 would give 24).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void recyclerRunsAtTheExactSpeed(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_recycler_elc");
        overclock(m, 2);
        IItemHandlerModifiable items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
        h.onEachTick(() -> m.getEnergyStorageInternal().setStored(m.getEnergyStorageInternal().getCapacity()));
        int[] start = {-1};
        h.runAfterDelay(5, () -> {
            start[0] = items.getStackInSlot(0).getCount();
            h.runAfterDelay(230, () -> {
                int done = start[0] - items.getStackInSlot(0).getCount();
                h.assertTrue(done >= 16 && done <= 18, "operations in 230 ticks: " + done + " (exact 0.7^2 and running on: 17; old rounding: 24)");
                h.succeed();
            });
        });
    }
}
