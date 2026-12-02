package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.294: the energy buffer of an overclocked machine stops growing past one operation a tick (it grew 1.6 or 1.12
 * times per overclocker, so a heavily overclocked machine soaked up a whole grid); a buffer that shrank keeps the energy
 * it holds and takes no more until it is below the new size.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111294GameTests {
    private Round111294GameTests() {}

    private static final String[] MACHINES = {"block_extractor_elc", "block_powder_elc", "block_powder_advanced_elc",
        "block_compressor_elc", "block_compressor_advanced_elc", "block_furnace_elc", "block_metal_former", "block_induction_elc", "block_washer_elc", "block_centrifuge_elc",
        "block_canner_elc", "block_recycler_elc", "block_block_cutter"};

    private static AbstractProcessingMachineBlockEntity machine(GameTestHelper h, String id, BlockPos at, int overclockers) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/" + id)));
        var m = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
        var items = (IItemHandlerModifiable) m.getItemHandler();
        var oc = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade"));
        int left = overclockers;
        for (int i = 0; i < m.getUpgradeSlotCount() && left > 0; i++) {
            int n = Math.min(64, left);
            items.setStackInSlot(m.getUpgradeSlotStart() + i, new ItemStack(oc, n));
            left -= n;
        }
        return m;
    }

    private static long capacity(Object m) {
        return ((AbstractEnergyBlockEntity) m).getEnergyStorageInternal().getCapacity();
    }

    /** 64 and 192 overclockers (both 64 operations a tick): the same buffer but the old 1,000 EU each, and a small one. */
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void bufferStopsGrowingPastOneTick(GameTestHelper h) {
        var at64 = new AbstractProcessingMachineBlockEntity[MACHINES.length];
        var at192 = new AbstractProcessingMachineBlockEntity[MACHINES.length];
        for (int i = 0; i < MACHINES.length; i++) {
            at64[i] = machine(h, MACHINES[i], new BlockPos(1 + i, 2, 1), 64);
            at192[i] = machine(h, MACHINES[i], new BlockPos(1 + i, 2, 3), 192);
        }
        h.runAfterDelay(3, () -> {
            for (int i = 0; i < MACHINES.length; i++) {
                long a = capacity(at64[i]), b = capacity(at192[i]);
                // the old 1,000 EU per overclocker stays (linear, at most 256,000)
                h.assertTrue(b >= a && b - a <= 128 * 1000, MACHINES[i] + ": 64 and 192 overclockers give " + a + " / " + b + " EU; past " + Round33GameTests.call(at192[i], "pastOneTick")
                    + " op " + Round33GameTests.call(at192[i], "parallelEnergyPerOperation") + " extra " + Round33GameTests.call(at192[i], "parallelBufferExtra")
                    + " eff " + at192[i].getEffectiveEnergyPerTick() + " unclocked " + Round33GameTests.call(at192[i], "unclockedEnergyPerTick")
                    + " ops " + Round33GameTests.call(at192[i], "overclockOperationsPerTick"));
                long ea = (long) Round33GameTests.call(at64[i], "parallelEnergyPerOperation"),
                    eb = (long) Round33GameTests.call(at192[i], "parallelEnergyPerOperation");
                h.assertTrue(a <= 64 * ea + 2_000_000L, MACHINES[i] + ": buffer " + a + " EU, one operation " + ea + " EU");
                h.assertTrue(Math.abs(ea - eb) <= Math.max(1, ea / 1000), MACHINES[i] + ": one operation " + ea + " / " + eb
                    + " EU (192 overclockers must not make it cheaper)");
            }
            h.succeed();
        });
    }

    /** A save from before (energy above the new buffer): the energy stays, and the machine takes no more. */
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void shrunkBufferKeepsItsEnergy(GameTestHelper h) {
        var m = machine(h, "block_extractor_elc", new BlockPos(2, 2, 2), 64);
        h.runAfterDelay(2, () -> {
            long cap = capacity(m);
            var registries = h.getLevel().registryAccess();
            CompoundTag tag = m.saveWithoutMetadata(registries);
            long saved = cap * 1000 + 7;
            tag.putLong("energy", saved);
            m.loadWithComponents(tag, registries);
            var storage = ((AbstractEnergyBlockEntity) m).getEnergyStorageInternal();
            h.assertTrue(storage.getAmount() == saved, "kept " + storage.getAmount() + " of " + saved + " (buffer " + cap + ")");
            h.assertTrue(capacity(m) == cap, "the buffer is the new size: " + capacity(m));
            h.assertTrue(storage.receive(1_000_000L, true) == 0, "takes no more while above its buffer");
            h.succeed();
        });
    }
}
