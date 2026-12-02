package example.sicore;

import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.291: the Armory numbers: three upgrade slots (transformer: input HV 512 EU/t four times more per tier, energy
 * storage: 1,000,000 EU more buffer, overclocker: repair doubled), a maintenance budget of four times the input, and each
 * piece charging at its own rate (quantum 12,000 EU/t a piece).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111291GameTests {
    private Round111291GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);
    private static final int UPGRADE_SLOT = 38, CHEST_0 = 2;

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static ItemStack si(String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
    }

    private static AbstractProcessingMachineBlockEntity armory(GameTestHelper h, long energy) {
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        var armory = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(ARMORY);
        ((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(energy);
        return armory;
    }

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void armoryUpgradeNumbers(GameTestHelper h) {
        Class<?> r = Round33GameTests.common("armory.ArmoryRules");
        long[] input = {512, 2_048, 8_192, 32_768};
        for (int t = 0; t < 4; t++) h.assertTrue((long) call(r, "inputRating", t) == input[t], "input with " + t + " transformers");
        h.assertTrue((long) call(r, "capacity", 2) == 3_000_000L, "buffer with 2 storage upgrades");
        h.assertTrue((long) call(r, "budget", 512L) == 2_048L && (long) call(r, "budget", 32_768L) == 131_072L, "budget 4x input");
        h.assertTrue((int) call(r, "repairPerTick", 0) == 1 && (int) call(r, "repairPerTick", 3) == 8, "repair 1, 2, 4, 8");
        h.succeed();
    }

    @GameTest(template = "reactor_loop", batch = "armory", timeoutTicks = 40)
    public static void armoryUpgradesAndPieceRate(GameTestHelper h) {
        var armory = armory(h, 1_000_000);
        var inv = armory.getItemHandler();
        h.assertTrue(inv.getSlots() == 41, "41 slots");
        for (int i = 0; i < 3; i++) {
            ItemStack up = si("upgrade/transformer_upgrade");
            h.assertTrue(inv.insertItem(UPGRADE_SLOT + i, up, false).isEmpty(), "transformer fits slot " + i);
        }
        h.assertTrue(!inv.insertItem(UPGRADE_SLOT, si("upgrade/ejector_upgrade"), true).isEmpty()
            || inv.getStackInSlot(UPGRADE_SLOT).getCount() > 0, "other upgrades do not fit");
        h.runAfterDelay(1, () -> {
            h.assertTrue((long) call(armory, "inputRating") == 32_768L, "three transformers: LuV, " + call(armory, "inputRating"));
            h.assertTrue((long) call(armory, "maintenanceBudget") == 131_072L, "budget " + call(armory, "maintenanceBudget"));
            ItemStack chest = si("armor/item_armor_quantum_chestplate");
            inv.insertItem(CHEST_0, chest, false);
            h.runAfterDelay(25, () -> {
                ItemStack in = inv.getStackInSlot(CHEST_0);
                long e = ((IBatteryItem) in.getItem()).getEnergy(in);
                // 0.1.11.296: the service runs every 10 ticks with 10 ticks of work (120,000 EU a service)
                h.assertTrue(e % 120_000L == 0 && e >= 240_000L && e <= 360_000L, "quantum piece charges at its own 12,000 EU/t: " + e);
                // overclockers double the repair
                for (int i = 0; i < 3; i++) inv.extractItem(UPGRADE_SLOT + i, 64, false);
                inv.insertItem(UPGRADE_SLOT, si("upgrade/overclocker_upgrade"), false);
                inv.insertItem(UPGRADE_SLOT + 1, si("upgrade/overclocker_upgrade"), false);
                inv.insertItem(UPGRADE_SLOT + 2, si("upgrade/energy_storage_upgrade"), false);
                h.runAfterDelay(1, () -> {
                    h.assertTrue((int) call(armory, "repairPerTick") == 4, "two overclockers: 4 points " + call(armory, "repairPerTick"));
                    h.assertTrue((long) call(armory, "inputRating") == 512L, "no transformer: HV");
                    h.assertTrue(((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().getCapacity() == 2_000_000L,
                        "one storage upgrade: 2,000,000 EU");
                    h.succeed();
                });
            });
        });
    }
}
