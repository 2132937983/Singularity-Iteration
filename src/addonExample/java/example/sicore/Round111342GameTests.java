package example.sicore;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.342 (nano audit, N2 recipes and numbers): no Mk.I nano unit needs nano superfluid metal, the cheap Mk.II units need
 * no living circuit, and the two generator units make a useful amount.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111342GameTests {
    private Round111342GameTests() {}

    private static boolean uses(GameTestHelper h, String recipe, String item) {
        var holder = h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("mio_icif", recipe))
            .orElseThrow(() -> new AssertionError("no recipe " + recipe));
        ItemStack probe = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", item)));
        for (Ingredient in : holder.value().getIngredients()) if (in.test(probe)) return true;
        return false;
    }

    @GameTest(template = "empty", batch = "round111342_recipes", timeoutTicks = 20)
    public static void mk1UnitsNeedNoSuperfluidMetal(GameTestHelper h) {
        for (String u : new String[]{"myofiber", "emp_emitter", "optical_camo", "recon_cloud", "kinetic_mesh", "thermoregulator",
                "micro_capacitor", "shock_gel", "toxin_filter"}) {
            h.assertTrue(!uses(h, "suit/item_module_" + u, "resource/item_nano_living_metal"), u + " still needs superfluid metal");
        }
        h.assertTrue(uses(h, "suit/item_nano_lattice_densifier", "resource/item_nano_living_metal"), "the densifier lost its superfluid metal");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111342_recipes", timeoutTicks = 20)
    public static void cheapMk2NeedsNoLivingCircuit(GameTestHelper h) {
        // 0.1.11.447: the solar skin is part of the micro-energy lattice, its Mk.II recipe too
        h.assertTrue(!uses(h, "suit/item_module_micro_capacitor_mk2", "normal/item_living_circuit"), "the lattice Mk.II costs a living circuit");
        h.assertTrue(uses(h, "suit/item_module_myofiber_mk2", "normal/item_living_circuit"), "myofiber Mk.II lost its living circuit");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111342_gen", timeoutTicks = 20)
    public static void generatorsMakeAUsefulAmount(GameTestHelper h) {
        // 0.1.11.447: both are figures of the micro-energy lattice
        double perBlock = Round33GameTests.figure("WALK_EU", 1), solar = Round33GameTests.figure("SUN_EU", 1);
        h.assertTrue(perBlock >= 8 && solar >= 6, "generators: " + perBlock + " EU/block, " + solar + " EU/t");
        h.succeed();
    }
}
