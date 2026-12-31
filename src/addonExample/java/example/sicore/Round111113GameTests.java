package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * 0.1.11.113 (processing overhaul M6): the furnaces have a temperature. The electric furnace heats its lining 10 °C a
 * tick and cools by Newton's law (time constant 1,200 ticks); the induction
 * furnace heats its melt with up to 96 EU/t towards 1,600 °C, holds it by replacing the loss (6 EU/t at full heat),
 * smelts at full speed at 1,600 °C, and stops for a remote switch. 0.1.11.455: both smelt from the first tick on; the
 * electric furnace waited for 1,000 °C (food 250 °C) and the induction furnace for 600 °C before. (The mod's common classes by reflection:
 * addon examples do not compile against them.)
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111113GameTests {
    private Round111113GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }
    private static double temp(Object be) { return (double) call(be, "temperature"); }

    private static AbstractProcessingMachineBlockEntity place(GameTestHelper h, BlockPos at, String id) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
        return (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
    }

    private static void keepCharged(GameTestHelper h, AbstractProcessingMachineBlockEntity m) {
        h.onEachTick(() -> m.getEnergyStorageInternal().setStored(m.getEnergyStorageInternal().getCapacity()));
    }

    /**
     * 0.1.11.455: a cold furnace smelts from the first tick on, raw iron as well as raw beef, 70 ticks at 3 EU/t; the heat of its lining
     * adds up to 35 %, so the ingots come at about 64, 118 and 170 ticks (a cold one gave its first after 200 before).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void electricFurnaceHeatsUp(GameTestHelper h) {
        var iron = place(h, new BlockPos(1, 2, 1), "producer/block_furnace_elc");
        var beef = place(h, new BlockPos(3, 2, 1), "producer/block_furnace_elc");
        ((IItemHandlerModifiable) iron.getItemHandler()).setStackInSlot(0, new ItemStack(Items.RAW_IRON, 4));
        ((IItemHandlerModifiable) beef.getItemHandler()).setStackInSlot(0, new ItemStack(Items.BEEF, 4));
        keepCharged(h, iron);
        keepCharged(h, beef);
        h.runAfterDelay(50, () -> {
            h.assertTrue(iron.getProgress() >= 49 && iron.getProgress() <= 57 && (int) call(iron, "processStatus") == 0, "raw iron at " + temp(iron)
                + " °C: progress " + iron.getProgress() + ", status " + call(iron, "processStatus"));
            h.assertTrue(temp(iron) > 400 && temp(iron) < 600, "50 ticks of heating: " + temp(iron) + " °C");
            h.assertTrue(beef.getProgress() == iron.getProgress(), "food and ore run the same: " + beef.getProgress() + " and " + iron.getProgress());
            h.runAfterDelay(160, () -> {
                int ingots = ((IItemHandlerModifiable) iron.getItemHandler()).getStackInSlot(2).getCount();
                h.assertTrue(ingots == 3, ingots + " ingots after 210 ticks from cold (3 expected; 1 before 0.1.11.455)");
                h.succeed();
            });
        });
    }

    /** A lining at 1,000 °C left alone is at about 614 °C after 600 ticks (Newton's law, time constant 1,200 ticks since 0.1.11.455). */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void electricFurnaceCools(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_furnace_elc");
        CompoundTag tag = new CompoundTag();
        tag.putDouble("furnace_temperature", 1000);
        tag.putLong("furnace_temperature_time", h.getLevel().getGameTime());
        m.loadAdditional(tag, h.getLevel().registryAccess());
        h.runAfterDelay(600, () -> {
            double t = temp(m);
            h.assertTrue(Math.abs(t - 614.4) < 12, "after 600 ticks: " + t + " °C");
            h.succeed();
        });
    }

    /** Heat hold from cold: about 410 °C in 100 ticks at 96 EU/t; at full heat holding costs about 6 EU/t (0.1.11.455); a remote stop stops it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void inductionHeatsHoldsAndStops(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_induction_elc");
        call(m, "toggleHeatHold");
        keepCharged(h, m);
        h.runAfterDelay(100, () -> {
            double t = temp(m);
            h.assertTrue(t > 380 && t < 440, "100 ticks of heating from 20 °C: " + t + " °C");
            CompoundTag tag = new CompoundTag();
            tag.putDouble("induction_temperature", 1600);
            tag.putBoolean("heat_hold", true);
            m.loadAdditional(tag, h.getLevel().registryAccess());
            h.runAfterDelay(5, () -> {
                long draw = (long) call(m, "heaterDraw");
                h.assertTrue(draw >= 5 && draw <= 7 && temp(m) > 1595, "holding 1,600 °C: " + draw + " EU/t at " + temp(m) + " °C");
                m.setRemotelyDisabled(true);
                h.runAfterDelay(20, () -> {
                    h.assertTrue((long) call(m, "heaterDraw") == 0 && temp(m) < 1600, "remote stop: heater " + call(m, "heaterDraw") + ", " + temp(m) + " °C");
                    h.succeed();
                });
            });
        });
    }

    /** At 1,600 °C each lane smelts an item every 10 ticks (0.1.11.455; 12 before). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void inductionSmeltsAtFullSpeed(GameTestHelper h) {
        var m = place(h, new BlockPos(1, 2, 1), "producer/block_induction_elc");
        CompoundTag tag = new CompoundTag();
        tag.putDouble("induction_temperature", 1600);
        m.loadAdditional(tag, h.getLevel().registryAccess());
        IItemHandlerModifiable items = (IItemHandlerModifiable) m.getItemHandler();
        items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 16));
        items.setStackInSlot(1, new ItemStack(Items.RAW_COPPER, 16));
        keepCharged(h, m);
        h.runAfterDelay(62, () -> {
            int a = items.getStackInSlot(3).getCount(), b = items.getStackInSlot(4).getCount();
            h.assertTrue(a >= 5 && a <= 7 && a == b, "60 ticks at 1,600 °C: " + a + " iron and " + b + " copper ingots (6 each expected)");
            h.succeed();
        });
    }
}
