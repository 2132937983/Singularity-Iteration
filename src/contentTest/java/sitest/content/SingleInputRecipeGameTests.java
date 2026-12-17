package sitest.content;

import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.processing.ProcessingMachines;
import com.miophas.singularity_iteration.common.machine.processing.SingleInputMachineBlockEntity;
import com.miophas.singularity_iteration.common.machine.processing.SingleInputRecipe;
import com.miophas.singularity_iteration.common.processing.ProcessStatus;
import com.miophas.singularity_iteration.common.recipe.mio_icif_ModRecipes;
import com.miophas.singularity_iteration.common.recipe.mio_icif_PowderRecipe;
import com.miophas.singularity_iteration.common.recipe.mio_icif_SingleItemRecipeInput;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.runtime.processing.RecipeLookupCache;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.372 (architecture audit P3): the six pilot machines share one recipe step, {@link SingleInputRecipe}.
 * "Can work", the screen status and the settlement must agree on whether the result fits the output slot.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class SingleInputRecipeGameTests {
    private SingleInputRecipeGameTests() {}

    /** A pilot machine set up for one check. */
    private record Rig(MachineDefinition<?> definition, SingleInputMachineBlockEntity<?> machine, ItemStack input, ItemStack output) {
        MachineItemHandler items() {
            return (MachineItemHandler) machine.getItemHandler();
        }
    }

    private static SingleInputMachineBlockEntity<?> place(GameTestHelper h, MachineDefinition<?> d, BlockPos at) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", d.id())));
        return (SingleInputMachineBlockEntity<?>) h.getBlockEntity(at);
    }

    /** Leaves a full stack of the first item with a recipe whose result stacks in the input slot; empty if none. */
    private static ItemStack someInput(SingleInputMachineBlockEntity<?> machine) {
        var items = (MachineItemHandler) machine.getItemHandler();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack input = new ItemStack(item, item.getDefaultMaxStackSize());
            if (input.isEmpty()) continue;
            items.setStackInSlot(machine.inputSlot(), input);
            ItemStack result = machine.getResultItem();
            if (!result.isEmpty() && result.getMaxStackSize() >= 2 * result.getCount()) return input.copy();
        }
        items.setStackInSlot(machine.inputSlot(), ItemStack.EMPTY);
        return ItemStack.EMPTY;
    }

    /**
     * The same item with other components in the output slot blocks every pilot machine: the status says the output is
     * full, and the machine neither starts nor takes the input. Before 0.1.11.372 the macerator and the electric furnace
     * compared the item only, so they started an operation their screens called blocked.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void outputWithOtherComponentsBlocksEveryPilot(GameTestHelper h) {
        List<Rig> rigs = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        int x = 0;
        for (MachineDefinition<?> d : ProcessingMachines.ALL) {
            var machine = place(h, d, new BlockPos(x++, 2, 1));
            ItemStack input = someInput(machine);
            if (input.isEmpty()) { wrong.add(d.id() + " has no recipe with a stackable result"); continue; }
            ItemStack named = machine.getResultItem();
            named.set(DataComponents.CUSTOM_NAME, Component.literal("other components"));
            var rig = new Rig(d, machine, input, named.copy());
            rig.items().setStackInSlot(machine.outputSlot(), named);
            machine.getEnergyStorageInternal().setEnergy(Long.MAX_VALUE / 4);
            int status = machine.processStatus();
            if (status != ProcessStatus.OUTPUT_FULL) wrong.add(d.id() + " status " + status + " with a renamed output");
            rigs.add(rig);
        }
        h.assertTrue(wrong.isEmpty(), "setup: " + wrong);
        h.runAfterDelay(10, () -> {
            for (Rig rig : rigs) {
                var machine = rig.machine();
                String id = rig.definition().id();
                if (machine.isWorking() || machine.getProgress() > 0) wrong.add(id + " started");
                if (!ItemStack.matches(machine.getInputItem(), rig.input())) wrong.add(id + " took input " + machine.getInputItem());
                if (!ItemStack.matches(machine.getOutputItem(), rig.output())) wrong.add(id + " changed output " + machine.getOutputItem());
            }
            h.assertTrue(wrong.isEmpty(), "renamed output: " + wrong);
            h.succeed();
        });
    }

    /** Every pilot reports no input, no recipe, a full output and a ready machine through the same codes. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void statusCodesAreSharedByEveryPilot(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        Set<Integer> ready = Set.of(ProcessStatus.RUNNING, ProcessStatus.NO_POWER, ProcessStatus.HEATING, ProcessStatus.CHARGING);
        int x = 0;
        for (MachineDefinition<?> d : ProcessingMachines.ALL) {
            var machine = place(h, d, new BlockPos(x++, 2, 1));
            var items = (MachineItemHandler) machine.getItemHandler();
            if (machine.processStatus() != ProcessStatus.NO_INPUT) wrong.add(d.id() + " empty: " + machine.processStatus());
            items.setStackInSlot(machine.inputSlot(), new ItemStack(Items.BARRIER));
            if (machine.processStatus() != ProcessStatus.NO_RECIPE) wrong.add(d.id() + " barrier: " + machine.processStatus());
            ItemStack input = someInput(machine);
            if (input.isEmpty()) { wrong.add(d.id() + " has no recipe"); continue; }
            if (!ready.contains(machine.processStatus())) wrong.add(d.id() + " ready: " + machine.processStatus());
            ItemStack result = machine.getResultItem();
            items.setStackInSlot(machine.outputSlot(), result.copyWithCount(result.getMaxStackSize()));
            if (machine.processStatus() != ProcessStatus.OUTPUT_FULL) wrong.add(d.id() + " full output: " + machine.processStatus());
            items.setStackInSlot(machine.outputSlot(), result.copyWithCount(result.getMaxStackSize() - result.getCount()));
            if (!ready.contains(machine.processStatus())) wrong.add(d.id() + " room for one: " + machine.processStatus());
        }
        h.assertTrue(wrong.isEmpty(), "status codes: " + wrong);
        h.succeed();
    }

    /**
     * One operation takes the input and puts the result in a single commit; when the result does not fit (other
     * components, or too few input items) nothing changes.
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void finishOneSettlesAllOrNothing(GameTestHelper h) {
        var machine = place(h, ProcessingMachines.MACERATOR, new BlockPos(1, 2, 1));
        var items = (MachineItemHandler) machine.getItemHandler();
        var cache = new RecipeLookupCache<mio_icif_SingleItemRecipeInput, mio_icif_PowderRecipe>(mio_icif_ModRecipes.POWDER_TYPE);
        var logic = new SingleInputRecipe<mio_icif_PowderRecipe>(machine.inputSlot(), machine.outputSlot(),
            (level, input) -> cache.find(level, new mio_icif_SingleItemRecipeInput(input)),
            mio_icif_PowderRecipe::getIngredientCount, (recipe, registries) -> recipe.getResultItem(registries));
        var level = h.getLevel();

        ItemStack input = someInput(machine);
        h.assertTrue(!input.isEmpty(), "no macerator recipe");
        var operation = logic.operation(level, items).orElseThrow();
        int consumed = operation.consumed();

        var done = logic.finishOne(level, items);
        h.assertTrue(done.isPresent(), "the first operation did not run");
        h.assertTrue(machine.getInputItem().getCount() == input.getCount() - consumed,
            "input " + machine.getInputItem().getCount() + ", expected " + (input.getCount() - consumed));
        h.assertTrue(ItemStack.matches(machine.getOutputItem(), operation.result()), "output " + machine.getOutputItem());

        ItemStack named = operation.result().copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("other components"));
        items.setStackInSlot(machine.outputSlot(), named.copy());
        ItemStack inputBefore = machine.getInputItem().copy();
        h.assertTrue(logic.blocker(level, items) == ProcessStatus.OUTPUT_FULL, "renamed output is not a blocker");
        h.assertTrue(logic.finishOne(level, items).isEmpty(), "ran onto a renamed output");
        h.assertTrue(ItemStack.matches(machine.getInputItem(), inputBefore), "input changed on a failed operation");
        h.assertTrue(ItemStack.matches(machine.getOutputItem(), named), "output changed on a failed operation");

        if (consumed > 1) {
            items.setStackInSlot(machine.outputSlot(), ItemStack.EMPTY);
            items.setStackInSlot(machine.inputSlot(), input.copyWithCount(consumed - 1));
            h.assertTrue(logic.finishOne(level, items).isEmpty(), "ran with too few input items");
            h.assertTrue(machine.getInputItem().getCount() == consumed - 1 && machine.getOutputItem().isEmpty(),
                "a short input changed the slots");
        }
        h.succeed();
    }
}
