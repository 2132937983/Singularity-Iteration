package sitest.content;

import com.miophas.singularity_iteration.common.block.MachineItemData;
import com.miophas.singularity_iteration.common.blockentity.huentity.hugenerator.mio_icif_heat_generator_elc;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Kinetic_Generator_elc;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_blast_furnace;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_item_buffer_elc;
import com.miophas.singularity_iteration.common.energy.KineticReceiver;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.common.item.resource.mio_icif_resources;
import com.miophas.singularity_iteration.core.api.capability.IMioIcifCapabilities;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.MachineItemHandler;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.runtime.processing.FluidTransferBuffer;
import com.miophas.singularity_iteration.core.runtime.processing.ItemTransferBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * 0.1.11.384 (rewrite roadmap R0): a block of another mod that throws once, or answers with an impossible amount, costs the
 * amount of that one call and a pause, not the machine; a saved item never disappears because its slot is gone.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class BrokenNeighbourGameTests {
    private BrokenNeighbourGameTests() {}

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }

    private static BlockEntity facingLodestone(GameTestHelper h, BlockPos at, Block block) {
        h.getLevel().setBlock(h.absolutePos(at), block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), 3);
        h.setBlock(at.east(), Blocks.LODESTONE);
        return h.getBlockEntity(at);
    }

    /** Neighbours that throw (z = 1) or lie (z = 3) on the first real transfer, then work. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMachineGoesOnAfterABrokenNeighbour(GameTestHelper h) {
        long[] heat = new long[2], kinetic = new long[2];
        int[] calls = new int[4];
        List<mio_icif_heat_generator_elc> heaters = new ArrayList<>();
        List<mio_icif_Kinetic_Generator_elc> motors = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            int n = i;
            BlockPos a = new BlockPos(1, 2, 1 + 2 * i), b = new BlockPos(4, 2, 1 + 2 * i);
            ForeignBlock.put(h.absolutePos(a.east()), IMioIcifCapabilities.HEAT_STORAGE_BLOCK, ForeignBlock.storage(IMioIcifCapabilities.IHeatStorage.class, "receiveHeat", (amount, sim) -> {
                if (sim) return amount;
                if (calls[n]++ == 0) { if (n == 0) throw new IllegalStateException("broken on purpose (test)"); return -7; }
                heat[n] += amount;
                return amount;
            }));
            ForeignBlock.put(h.absolutePos(b.east()), IMioIcifCapabilities.KINETIC_STORAGE_BLOCK, ForeignBlock.storage(IMioIcifCapabilities.IKineticStorage.class, "receiveKinetic", (amount, sim) -> {
                if (sim) return amount;
                if (calls[2 + n]++ == 0) { if (n == 0) throw new IllegalStateException("broken on purpose (test)"); return amount + 1; }
                kinetic[n] += amount;
                return amount;
            }));
            var heater = (mio_icif_heat_generator_elc) facingLodestone(h, a, mio_icif_blocks.HEAT_GENERATOR_ELC.get());
            ((ItemStackHandler) heater.getItemHandler()).setStackInSlot(1, new ItemStack(mio_icif_resources.COIL.get()));
            heater.getEnergyStorageInternal().setStored(10_000);
            heaters.add(heater);
            var motor = (mio_icif_Kinetic_Generator_elc) facingLodestone(h, b, mio_icif_blocks.KINETIC_GENERATOR_ELC.get());
            var slots = (ItemStackHandler) motor.getItemHandler();
            for (int s = 0; s < slots.getSlots(); s++) if (slots.isItemValid(s, new ItemStack(mio_icif_resources.MOTOR.get()))) { slots.setStackInSlot(s, new ItemStack(mio_icif_resources.MOTOR.get())); break; }
            h.assertTrue(motor.getMotorCount() == 1, "no motor");
            motor.getEnergyStorageInternal().setStored(10_000);
            motors.add(motor);
        }
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(calls[0] == 1 && calls[1] == 1 && calls[2] == 1 && calls[3] == 1, "first calls " + java.util.Arrays.toString(calls)))
            .thenIdle(20)
            .thenExecute(() -> h.assertTrue(calls[0] == 1 && calls[1] == 1 && calls[2] == 1 && calls[3] == 1, "no pause: " + java.util.Arrays.toString(calls)))
            .thenWaitUntil(() -> {
                h.assertTrue(heat[0] > 50 && heat[1] > 50, "heat " + java.util.Arrays.toString(heat));
                h.assertTrue(kinetic[0] > 500 && kinetic[1] > 500, "kinetic " + java.util.Arrays.toString(kinetic));
            })
            .thenExecute(() -> {
                for (var m : heaters) h.assertTrue(m.getUncertainHeat() == 0, "heat left open");
                for (var m : motors) h.assertTrue(m.scexUncertainKinetic() == 0, "kinetic energy left open");
            })
            .thenSucceed();
    }

    /** A machine saved while stuck (before 0.1.11.384) works after the load; an unknown save version does not stop the load. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aStuckSaveLoadsFree(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        var heater = (mio_icif_heat_generator_elc) facingLodestone(h, new BlockPos(1, 2, 1), mio_icif_blocks.HEAT_GENERATOR_ELC.get());
        var tag = heater.saveWithoutMetadata(provider);
        tag.getCompound("scex_electric_heater").putLong("uncertain", 40);
        tag.getCompound("scex_electric_heater").putLong("heat", 5);
        heater.loadWithComponents(tag, provider);
        h.assertTrue(heater.getUncertainHeat() == 0 && heater.getHeatStored() == 5, "heater " + heater.getUncertainHeat() + " / " + heater.getHeatStored());
        tag.getCompound("scex_electric_heater").putInt("version", 9);
        heater.loadWithComponents(tag, provider);
        h.setBlock(new BlockPos(4, 2, 1), mio_icif_blocks.BLAST_FURNACE.get());
        var furnace = (mio_icif_blast_furnace) h.getBlockEntity(new BlockPos(4, 2, 1));
        tag = furnace.saveWithoutMetadata(provider);
        tag.getCompound("scex_blast").putLong("uncertain", 40);
        var held = new CompoundTag();
        held.putString("reason", "Saved progress exceeds current recipe");
        tag.getCompound("scex_blast").put("hold", held);
        furnace.loadWithComponents(tag, provider);
        h.assertFalse(furnace.hasUnmappedState(), "the blast furnace stays stopped");
        h.succeed();
    }

    /** An item or fluid transfer that threw is closed: the next one works, and nothing is sent twice. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aTransferGoesOnAfterAnException(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        boolean[] broken = {true};
        var from = new ItemStackHandler(1);
        from.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 64));
        var to = new ItemStackHandler(1) {
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (!simulate && broken[0]) throw new IllegalStateException("broken on purpose (test)");
                return super.insertItem(slot, stack, simulate);
            }
        };
        var items = new ItemTransferBuffer(() -> { });
        expectFailure(h, () -> items.move(from, 0, to, 0, 16));
        h.assertFalse(items.blocked(), "the item transfer stays blocked");
        broken[0] = false;
        h.assertTrue(items.move(from, 0, to, 0, 16) == 16, "nothing moved after the failure");
        h.assertTrue(from.getStackInSlot(0).getCount() == 32 && to.getStackInSlot(0).getCount() == 16, "counts " + from.getStackInSlot(0) + " / " + to.getStackInSlot(0));
        var stuck = items.save(provider);
        stuck.putString("phase", "insert");
        stuck.put("uncertain", new ItemStack(Items.IRON_INGOT, 3).save(provider));
        items.load(provider, stuck);
        h.assertFalse(items.blocked(), "an item transfer saved open stays blocked");

        broken[0] = true;
        var source = new FluidTank(4000);
        source.setFluid(new FluidStack(Fluids.WATER, 4000));
        var target = new FluidTank(4000) {
            @Override public int fill(FluidStack resource, FluidAction action) {
                if (action.execute() && broken[0]) throw new IllegalStateException("broken on purpose (test)");
                return super.fill(resource, action);
            }
        };
        var fluids = new FluidTransferBuffer(() -> { });
        expectFailure(h, () -> fluids.move(source, target, 500));
        h.assertFalse(fluids.isBlocked(), "the fluid transfer stays blocked");
        broken[0] = false;
        h.assertTrue(fluids.move(source, target, 500) == 500, "no fluid moved after the failure");
        h.assertTrue(source.getFluidAmount() == 3000 && target.getFluidAmount() == 500, "fluid " + source.getFluidAmount() + " / " + target.getFluidAmount());
        var open = (CompoundTag) fluids.save(provider);
        open.putString("Phase", "fill");
        open.put("Uncertain", new FluidStack(Fluids.WATER, 10).save(provider));
        fluids.load(provider, open);
        h.assertFalse(fluids.isBlocked(), "a fluid transfer saved open stays blocked");
        h.succeed();
    }

    private static void expectFailure(GameTestHelper h, Runnable run) {
        try {
            run.run();
        } catch (IllegalStateException expected) {
            return;
        }
        h.fail("the failure of the neighbour was hidden");
    }

    /** Items saved in slots the inventory no longer has stay in the save, come back with the slots, and fall out once. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void itemsWithoutASlotAreKept(GameTestHelper h) {
        var provider = h.getLevel().registryAccess();
        var big = new MachineItemHandler(SlotLayout.builder().extra(4).build());
        for (int i = 0; i < 4; i++) big.setStackInSlot(i, new ItemStack(Items.DIAMOND, i + 1));
        var small = new MachineItemHandler(SlotLayout.builder().extra(2).build());
        small.deserializeNBT(provider, big.serializeNBT(provider));
        var again = new MachineItemHandler(SlotLayout.builder().extra(4).build());
        again.deserializeNBT(provider, small.serializeNBT(provider));
        for (int i = 0; i < 4; i++) h.assertTrue(again.getStackInSlot(i).getCount() == i + 1, "slot " + i + ": " + again.getStackInSlot(i));
        int[] lost = small.takeOverflow(provider).stream().mapToInt(ItemStack::getCount).toArray();
        h.assertTrue(java.util.Arrays.equals(lost, new int[] {3, 4}), "taken out " + java.util.Arrays.toString(lost));
        h.assertTrue(small.takeOverflow(provider).isEmpty(), "taken out twice");

        for (boolean wrench : new boolean[] {false, true}) {
            BlockPos at = new BlockPos(wrench ? 5 : 1, 2, 2);
            h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_powder_elc")));
            var machine = (AbstractProcessingMachineBlockEntity) h.getBlockEntity(at);
            var tag = machine.saveWithoutMetadata(provider);
            String key = tag.getAllKeys().stream().filter(k -> tag.get(k) instanceof CompoundTag c && c.contains("Size") && c.contains("Items")).findFirst().orElseThrow();
            var entry = new CompoundTag();
            entry.putInt("Slot", 99);
            entry.put("Item", new ItemStack(Items.EMERALD, 5).save(provider));
            tag.getCompound(key).getList("Items", 10).add(entry);
            machine.loadWithComponents(tag, provider);
            if (wrench) {
                h.assertTrue(MachineItemData.carryContents(machine, provider), "the machine does not carry its contents");
                var data = MachineItemData.takeCarried(machine.getBlockPos());
                h.assertTrue(data != null && data.toString().contains("minecraft:emerald"), "the picked up machine lost them: " + data);
            }
            h.setBlock(at, Blocks.AIR);
            int dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(1.5), e -> e.getItem().is(Items.EMERALD))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(dropped == (wrench ? 0 : 5), (wrench ? "carried" : "broken") + ": dropped " + dropped);
        }
        h.succeed();
    }

    /** A kinetic buffer saved above its capacity, or below zero, never answers with a negative amount. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aKineticBufferStaysInRange(GameTestHelper h) {
        int[] marks = {0};
        var buffer = new KineticReceiver(1000, 100, () -> marks[0]++);
        for (long saved : new long[] {5000, -5000}) {
            var tag = new CompoundTag();
            tag.putLong("KineticStored", saved);
            buffer.loadFromNBT(tag);
            long took = buffer.receiveKinetic(50, false);
            h.assertTrue(took == (saved > 0 ? 0 : 50), "saved " + saved + ": took " + took);
            h.assertTrue(buffer.receiveKinetic(-5, false) == 0 && buffer.extractKinetic(-5, false) == 0, "a negative amount moved");
        }
        h.assertTrue(marks[0] == 1 && buffer.getKineticStored() == 50, "marks " + marks[0] + ", stored " + buffer.getKineticStored());
        h.succeed();
    }

    /** An Item Buffer asks each neighbour once a tick for each upgrade (it asked for each of its 48 slots). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void anItemBufferAsksItsNeighbourOnce(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_item_buffer_elc")));
        h.setBlock(at.east(), Blocks.LODESTONE);
        var source = new ItemStackHandler(3);
        source.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 10));
        source.setStackInSlot(2, new ItemStack(Items.GOLD_INGOT, 1));
        var lookups = ForeignBlock.put(h.absolutePos(at.east()), Capabilities.ItemHandler.BLOCK, source);
        var buffer = (mio_icif_item_buffer_elc) h.getBlockEntity(at);
        buffer.getItemHandler().setStackInSlot(mio_icif_item_buffer_elc.UPGRADE_SLOT_1, new ItemStack(item("upgrade/pulling_upgrade")));
        int before = lookups.get();
        mio_icif_item_buffer_elc.tick(h.getLevel(), h.absolutePos(at), h.getBlockState(at), buffer);
        h.assertTrue(lookups.get() - before == 1, "lookups in one tick: " + (lookups.get() - before));
        int iron = 0, gold = 0;
        for (int i = 0; i < 48; i++) {
            var stack = buffer.getItemHandler().getStackInSlot(i);
            if (stack.is(Items.IRON_INGOT)) iron += stack.getCount();
            if (stack.is(Items.GOLD_INGOT)) gold += stack.getCount();
        }
        h.assertTrue(iron == 10 && gold == 1, "pulled in one tick: " + iron + " iron, " + gold + " gold");
        h.succeed();
    }
}
