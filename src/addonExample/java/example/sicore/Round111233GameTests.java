package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.233 (SlashBlade collab B1): a collab blade takes FE (4 FE per EU) up to its capacity. SlashBlade is not in the
 * GameTests; the common classes are reached by reflection. The rules of the EU are in {@link Round111238GameTests}.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111233GameTests {
    private Round111233GameTests() {}

    private static Object fresh(String kind) {
        return Round33GameTests.call(Round33GameTests.common("armory.blade.BladeCore"), "fresh", Round1102GameTests.constant("armory.blade.CollabBlade", kind));
    }

    private static long eu(Object core) { return (Long) Round33GameTests.call(core, "eu"); }

    @GameTest(template = "empty", batch = "round111233_energy", timeoutTicks = 20)
    public static void aBladeTakesFeUpToItsCapacity(GameTestHelper h) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        Round33GameTests.call(Round33GameTests.common("armory.blade.CollabBlade"), "set", stack, fresh("NANO"));
        Object fe = Round33GameTests.call(Round33GameTests.common("armory.blade.BladeEnergyStorage"), "of", stack);
        h.assertTrue(fe != null, "a stack with a nano blade core has no energy storage");
        int took = (Integer) Round33GameTests.call(fe, "receiveEnergy", 4002, false);
        h.assertTrue(took == 4000, "4002 FE moved " + took + " FE (whole EU only)");
        Object core = Round33GameTests.call(Round33GameTests.common("armory.blade.CollabBlade"), "core", stack);
        h.assertTrue(eu(core) == 1000, "4000 FE gave " + eu(core) + " EU instead of 1000");
        int max = (Integer) Round33GameTests.call(fe, "getMaxEnergyStored");
        h.assertTrue(max == 800_000, "the nano blade holds " + max + " FE instead of 800000");
        Round33GameTests.call(fe, "receiveEnergy", Integer.MAX_VALUE, false);
        h.assertTrue(eu(Round33GameTests.call(Round33GameTests.common("armory.blade.CollabBlade"), "core", stack)) == 200_000, "the blade took more than its capacity");
        h.assertTrue(Round33GameTests.call(Round33GameTests.common("armory.blade.BladeEnergyStorage"), "of", new ItemStack(Items.IRON_SWORD)) == null,
            "a plain sword has a blade energy storage");
        h.succeed();
    }
}
