package sitest.content;

import com.miophas.singularity_iteration.common.block.MachineItemData;
import com.miophas.singularity_iteration.common.blockentity.build.mio_icif_storage_box_entity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_pattern_storage;
import com.miophas.singularity_iteration.common.item.cell.mio_icif_cells;
import com.miophas.singularity_iteration.common.item.upgrade.mio_icif_upgrades;
import com.miophas.singularity_iteration.core.runtime.uu.UuScanResult;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.411: items that are the same for a player have the same data, whichever way they were made, so they stack. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class SameItemGameTests {
    private SameItemGameTests() {}

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private static void same(GameTestHelper h, ItemStack got, ItemStack want, String what) {
        h.assertTrue(ItemStack.isSameItemSameComponents(got, want), what + ": " + got + " " + got.getComponentsPatch() + ", not " + want + " " + want.getComponentsPatch());
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
    }

    private static ItemStack reloaded(GameTestHelper h, ItemStack stack) {
        var registries = h.getLevel().registryAccess();
        return ItemStack.parse(registries, stack.save(registries)).orElseThrow();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void anUpgradeWithoutASideStacksWithANewOne(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        for (Item item : List.of(mio_icif_upgrades.EJECTOR_UPGRADE.get(), mio_icif_upgrades.PULLING_UPGRADE.get(), mio_icif_upgrades.FLUID_EJECTOR_UPGRADE.get(), mio_icif_upgrades.FLUID_PULLING_UPGRADE.get())) {
            ItemStack stack = new ItemStack(item);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var click = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(h.absoluteVec(AT.getCenter()), Direction.WEST, h.absolutePos(AT), false));
            stack.useOn(click);
            h.assertTrue(stack.has(DataComponents.CUSTOM_DATA), item + " took no side");
            same(h, reloaded(h, stack), stack, "a saved upgrade with a side");
            stack.useOn(click);
            same(h, stack, new ItemStack(item), "the side taken back");

            CompoundTag old = new CompoundTag();
            old.putByte("dir", (byte) 0);
            ItemStack before = new ItemStack(item);
            before.set(DataComponents.CUSTOM_DATA, CustomData.of(old));
            same(h, reloaded(h, before), new ItemStack(item), "one from an older version");
        }
        h.getLevel().getServer().getPlayerList().remove(player);
        h.succeed();
    }

    /** The creative tab writes only the energy, a wrench the whole machine; other settings travel with the charge. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void equallyChargedMachinesStack(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.setPos(h.absoluteVec(AT.getCenter()));
        for (String path : new String[] {"wiring/block_bat_box", "wiring/block_cesu", "wiring/block_mfe", "wiring/block_mfsu", "producer/block_furnace_elc"}) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path));
            h.setBlock(AT, block);
            var be = (AbstractEnergyBlockEntity) h.getBlockEntity(AT);
            be.getEnergyStorageInternal().setStored(400);
            ItemStack small = new ItemStack(block), old = new ItemStack(block);
            CompoundTag tag = new CompoundTag();
            tag.putLong("energy", 400);
            tag.putString("id", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()).toString());
            small.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(tag));
            CompoundTag whole = be.saveWithId(h.getLevel().registryAccess());
            whole.putLong("energy", 400);
            old.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(whole));
            var drops = EmptyBlockItemGameTests.placeAndTakeDown(h, player, small, true, 0);
            h.assertTrue(drops.size() == 1 && data(drops.getFirst()).getLong("energy") == 400, path + " drops " + drops);
            same(h, drops.getFirst(), small, path + " by wrench");
            same(h, reloaded(h, old), small, path + " of an older version");
        }
        // a setting that is not the default stays beside the charge
        h.setBlock(AT, mio_icif_blocks.BAT_BOX.get());
        var box = (AbstractEnergyBlockEntity) h.getBlockEntity(AT);
        var registries = h.getLevel().registryAccess();
        CompoundTag plain = box.saveCustomOnly(registries), changed = plain.copy();
        String setting = plain.getAllKeys().stream().filter(k -> k.toLowerCase(java.util.Locale.ROOT).contains("redstone")).findFirst().orElseThrow();
        changed.putInt(setting, 1);
        box.loadWithComponents(changed, registries);
        box.getEnergyStorageInternal().setStored(400);
        ItemStack item = MachineItemData.apply(new ItemStack(mio_icif_blocks.BAT_BOX.get()), MachineItemData.capture(box, registries, true));
        h.assertTrue(data(item).getInt(setting) == 1 && data(item).getLong("energy") == 400, "the setting and the charge: " + data(item));
        var again = EmptyBlockItemGameTests.placeAndTakeDown(h, player, item, true, 0);
        same(h, again.getFirst(), item, "a battery box with a setting");
        h.getLevel().getServer().getPlayerList().remove(player);
        h.succeed();
    }

    /** Patterns stay in the item with a wrench and with a pickaxe. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void thePatternStorageKeepsItsPatterns(GameTestHelper h) {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.setPos(h.absoluteVec(AT.getCenter()));
        ItemStack empty = new ItemStack(mio_icif_blocks.PATTERN_STORAGE.get());
        for (boolean wrench : new boolean[] {false, true}) {
            var drops = EmptyBlockItemGameTests.placeUseAndTakeDown(h, player, empty, wrench, 0, be -> {
                var storage = (mio_icif_pattern_storage) be;
                storage.getEnergyStorageInternal().setStored(10_000);
                h.assertTrue(storage.storePattern(new UuScanResult(new ItemStack(Items.GOLD_INGOT), 0.5, 844_800L)), "gold was not stored");
            });
            for (int round = 0; round < 2; round++) {
                h.assertTrue(drops.size() == 1 && drops.getFirst().is(empty.getItem()), (wrench ? "wrench" : "pickaxe") + " drops " + drops);
                int[] count = {0};
                drops = EmptyBlockItemGameTests.placeUseAndTakeDown(h, player, drops.getFirst(), wrench, 0, be -> count[0] = ((mio_icif_pattern_storage) be).getStoredCount());
                h.assertTrue(count[0] == 1, (wrench ? "wrench" : "pickaxe") + " left " + count[0] + " patterns");
            }
        }
        h.getLevel().getServer().getPlayerList().remove(player);
        h.succeed();
    }

    /** A filled box goes into no box, also not by way of a shulker box, however deep. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aShulkerBoxHidesNoFilledBox(GameTestHelper h) {
        var box = new mio_icif_storage_box_entity(BlockPos.ZERO, mio_icif_blocks.STORAGE_BOX_IRON.get().defaultBlockState());
        ItemStack empty = new ItemStack(mio_icif_blocks.STORAGE_BOX_IRON.get()), filled = empty.copy();
        box.setItem(0, new ItemStack(Items.DIAMOND));
        MachineItemData.apply(filled, MachineItemData.capture(box, h.getLevel().registryAccess(), true));
        h.assertTrue(filled.has(DataComponents.BLOCK_ENTITY_DATA), "the box is not filled");
        var slots = box.getItemHandler();
        h.assertTrue(slots.isItemValid(1, new ItemStack(Items.SHULKER_BOX)) && slots.isItemValid(1, shulker(empty)) && slots.isItemValid(1, shulker(new ItemStack(Items.STONE))), "a harmless shulker box is refused");
        h.assertTrue(!slots.isItemValid(1, shulker(filled)) && !slots.isItemValid(1, shulker(shulker(filled))), "a shulker box with a filled box goes in");
        h.succeed();
    }

    private static ItemStack shulker(ItemStack inside) {
        ItemStack stack = new ItemStack(Items.SHULKER_BOX);
        stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(NonNullList.of(ItemStack.EMPTY, inside)));
        return stack;
    }

    private static ItemStack filled(GameTestHelper h, ItemStack cell, Fluid fluid, int amount) {
        var handler = cell.getCapability(Capabilities.FluidHandler.ITEM);
        h.assertTrue(handler.fill(new FluidStack(fluid, amount), FluidAction.EXECUTE) == amount, cell + " took not all of " + amount);
        return handler.getContainer();
    }

    private static ItemStack drained(ItemStack cell, int amount) {
        var handler = cell.getCapability(Capabilities.FluidHandler.ITEM);
        handler.drain(amount, FluidAction.EXECUTE);
        return handler.getContainer();
    }

    private static ItemStack universal(Fluid fluid, int amount) { return mio_icif_cells.createDynamicFilledCell(fluid, amount); }

    /** A cell of a fluid is one item, whether a bucket, a machine, a pipe or a creative tab filled it, in one step or in two. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aCellOfAFluidIsOneItem(GameTestHelper h) {
        ItemStack empty = new ItemStack(mio_icif_cells.CELL_EMPTY.get());
        for (var definition : mio_icif_cells.staticCellDefinitions()) {
            Fluid fluid = definition.fluid();
            ItemStack own = new ItemStack(definition.item().get());
            same(h, filled(h, empty, fluid, 1000), own, "filled at once");
            ItemStack half = filled(h, empty, fluid, 400);
            same(h, filled(h, half, fluid, 600), own, "filled in two steps");
            same(h, drained(own, 600), half, "partly drained");
            same(h, drained(drained(own, 600), 400), empty, "drained");
            same(h, mio_icif_cells.canonical(universal(fluid, 1000)), own, "a universal cell of an older version");
            h.assertTrue(mio_icif_cells.isCellContainingFluid(own, fluid), own + " is not a full cell");
        }
        ItemStack milk = universal(Fluids.FLOWING_WATER, 1000), named = universal(Fluids.WATER, 1000);
        h.assertTrue(mio_icif_cells.canonical(milk) == milk, "a fluid without its own cell stays in the universal one");
        named.set(DataComponents.CUSTOM_NAME, Component.literal("mine"));
        named.setCount(5);
        ItemStack tidied = mio_icif_cells.canonical(named);
        h.assertTrue(tidied.is(mio_icif_cells.CELL_WATER.get()) && tidied.getCount() == 5 && tidied.getHoverName().getString().equals("mine"), "the name or the count is lost: " + tidied);

        // what players carry from older versions changes by itself
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.getInventory().setItem(3, universal(Fluids.WATER, 1000).copyWithCount(7));
        player.getInventory().setItem(4, universal(Fluids.WATER, 250));
        h.runAfterDelay(1, () -> h.succeedWhen(() -> {
            player.getInventory().tick();
            same(h, player.getInventory().getItem(3), new ItemStack(mio_icif_cells.CELL_WATER.get()), "a carried cell");
            h.assertTrue(player.getInventory().getItem(3).getCount() == 7, "some are gone");
            same(h, player.getInventory().getItem(4), universal(Fluids.WATER, 250), "a partly filled one");
        }));
    }
}
