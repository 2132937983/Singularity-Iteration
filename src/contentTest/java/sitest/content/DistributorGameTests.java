package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.producer.PriorityDistributor;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_fluid_distributor_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_weighted_fluid_distributor_elc;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** 0.1.11.403: the distributors neither lose nor multiply a fluid when they fill containers, and keep their order of sides. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class DistributorGameTests {
    private DistributorGameTests() {}

    private static final BlockPos PLAIN = new BlockPos(1, 2, 1), WEIGHTED = new BlockPos(3, 2, 3);

    private static BlockEntity place(GameTestHelper h, BlockPos at, String id) {
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)));
        return h.getLevel().getBlockEntity(h.absolutePos(at));
    }

    private static int water(ItemStack one) {
        var container = one.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        return container == null ? 0 : container.getFluidInTank(0).getAmount() * one.getCount();
    }

    private static void check(GameTestHelper h, String what, IItemHandlerModifiable slots, FluidTank tank, int containers, int water) {
        ItemStack in = slots.getStackInSlot(0), out = slots.getStackInSlot(1);
        int held = water(in) + water(out) + tank.getFluidAmount(), count = in.getCount() + (out.is(Items.STONE) ? 0 : out.getCount());
        h.assertTrue(held == water && count == containers, what + ": " + held + " mB in " + count + " containers, out " + out);
    }

    @GameTest(template = "empty")
    public static void aDistributorFillsOneContainerAtATime(GameTestHelper h) {
        var plain = (mio_icif_fluid_distributor_elc) place(h, PLAIN, "producer/block_fluid_distributor_elc");
        var weighted = (mio_icif_weighted_fluid_distributor_elc) place(h, WEIGHTED, "producer/block_weighted_fluid_distributor_elc");
        ItemStack cells = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "cell/item_cell_empty")), 4);
        var slots = List.of((IItemHandlerModifiable) plain.getItemHandler(), (IItemHandlerModifiable) weighted.getItemHandler());
        var tanks = List.of(plain.getFluidTank(), weighted.getFluidTank());
        for (int i = 0; i < 2; i++) {
            tanks.get(i).setFluid(new FluidStack(Fluids.WATER, 1000));
            slots.get(i).setStackInSlot(0, new ItemStack(Items.BUCKET));
            slots.get(i).setStackInSlot(1, new ItemStack(Items.STONE));
        }
        h.runAfterDelay(10, () -> {
            for (int i = 0; i < 2; i++) {
                check(h, "no room in the output of " + i, slots.get(i), tanks.get(i), 1, 1000);
                slots.get(i).setStackInSlot(0, cells.copy());
                slots.get(i).setStackInSlot(1, ItemStack.EMPTY);
            }
        });
        h.runAfterDelay(20, () -> {
            for (int i = 0; i < 2; i++) {
                check(h, "four cells in " + i, slots.get(i), tanks.get(i), 4, 1000);
                h.assertTrue(slots.get(i).getStackInSlot(1).getCount() == 1 && tanks.get(i).isEmpty(), i + " filled " + slots.get(i).getStackInSlot(1));
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aPressedKeyMovesASide(GameTestHelper h) {
        var order = PriorityDistributor.pressed(List.of(), 3, Direction.UP);
        h.assertTrue(order.equals(List.of(Direction.UP)), "the first side goes to the first place: " + order);
        order = PriorityDistributor.pressed(order, 1, Direction.DOWN);
        order = PriorityDistributor.pressed(order, 0, Direction.WEST);
        h.assertTrue(order.equals(List.of(Direction.WEST, Direction.UP, Direction.DOWN)), "a side goes in before the others: " + order);
        h.assertTrue(PriorityDistributor.pressed(order, 2, Direction.WEST).equals(List.of(Direction.UP, Direction.DOWN, Direction.WEST)), "a side moves down");
        h.assertTrue(PriorityDistributor.pressed(order, 1, Direction.UP).equals(List.of(Direction.WEST, Direction.DOWN)), "its own key takes it out");
        h.assertTrue(PriorityDistributor.order(PriorityDistributor.code(order)).equals(order), "the order survives its number");
        for (String id : List.of("producer/block_item_distributor_elc", "producer/block_weighted_fluid_distributor_elc")) {
            var machine = (PriorityDistributor) place(h, PLAIN, id);
            Direction front = machine.getFacing(), back = front.getOpposite();
            machine.setPriority(List.of(back, front, Direction.UP, back));
            h.assertTrue(machine.getPriority().equals(List.of(back, Direction.UP)), id + " keeps " + machine.getPriority());
        }
        h.succeed();
    }
}
