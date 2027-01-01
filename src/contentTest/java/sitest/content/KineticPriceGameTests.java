package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.kuentity.mio_icif_lathe;
import com.miophas.singularity_iteration.common.machine.GeneratorMachines;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.recipe.generic.PolymerizerProcess;
import com.miophas.singularity_iteration.common.recipe.ItemRecipes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.460: one price for a KU. A world saved before still loads: a generator forgets the percentage it used to keep, a lathe
 * with the old, larger buffer is full and no more. And a recipe of the Particle Aggregator is what its label says.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class KineticPriceGameTests {
    private KineticPriceGameTests() {}

    private static BlockEntity fresh(String id) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id));
        return ((EntityBlock) block).newBlockEntity(BlockPos.ZERO, block.defaultBlockState());
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aGeneratorOfAnOlderWorldLoads(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        for (MachineDefinition<?> d : List.of(GeneratorMachines.KINETIC, GeneratorMachines.TURBO_KINETIC, GeneratorMachines.TWIN_TURBO_KINETIC)) {
            CompoundTag now = fresh(d.id()).saveCustomOnly(provider), old = now.copy();
            h.assertTrue(!now.contains("EffectivePercent"), d.id() + " still saves a percentage");
            old.putDouble("EffectivePercent", 0.24);
            BlockEntity be = fresh(d.id());
            be.loadCustomOnly(old, provider);
            h.assertTrue(now.equals(be.saveCustomOnly(provider)), d.id() + " saves " + be.saveCustomOnly(provider) + " after " + old);
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aLatheOfAnOlderWorldIsFull(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        for (int[] c : new int[][] {{10_000, 5_000}, {5_000, 5_000}, {1_234, 1_234}, {-5, 0}}) {
            mio_icif_lathe lathe = (mio_icif_lathe) fresh("producer/block_lathe");
            CompoundTag tag = lathe.saveCustomOnly(provider);
            tag.putInt("kUBuffer", c[0]);
            lathe.loadCustomOnly(tag, provider);
            h.assertTrue(lathe.getKUBuffer() == c[1], c[0] + " KU loads as " + lathe.getKUBuffer());
        }
        h.succeed();
    }

    /** Densification makes denser; a new element is a transmutation (iron to niobium-titanium, titanium to iridium). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theLabelsOfTheAggregatorAreTrue(GameTestHelper h) {
        List<String> wrong = new ArrayList<>(), transmuted = new ArrayList<>();
        for (var holder : h.getLevel().getRecipeManager().getAllRecipesFor(ItemRecipes.NEUTRON_POLYMERIZER.type())) {
            PolymerizerProcess p = holder.value().getProcess();
            if (!holder.id().getNamespace().equals("mio_icif")) continue;
            if (p.kind().equals("densify") && !(p.densityTo() > p.densityFrom())) wrong.add(holder.id() + " from " + p.densityFrom() + " to " + p.densityTo());
            if (p.kind().equals("transmute")) transmuted.add(holder.id().getPath().substring(holder.id().getPath().lastIndexOf('/') + 1));
        }
        h.assertTrue(wrong.isEmpty(), "said to get denser: " + wrong);
        h.assertTrue(transmuted.containsAll(List.of("iron_to_niobium_titanium", "titanium_to_iridium")), "transmutations: " + transmuted);
        h.succeed();
    }
}
