package sitest.content;

import com.miophas.singularity_iteration.common.machine.GeneratorMachines;
import com.miophas.singularity_iteration.common.machine.HeatKineticMachines;
import com.miophas.singularity_iteration.common.machine.MachineDefinition;
import com.miophas.singularity_iteration.common.machine.StandardMachines;
import com.miophas.singularity_iteration.common.machine.processing.ProcessingMachines;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.415: the machines' titles and menus come from the machine tables, and their slot rules from the slot layout. What a
 * hopper, a pipe or another mod sees of a machine is written down here, so that a change of a shared rule shows.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class MachineTableGameTests {
    private MachineTableGameTests() {}

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private static BlockEntity place(GameTestHelper h, MachineDefinition<?> d) {
        h.setBlock(AT, d.block());
        return h.getLevel().getBlockEntity(h.absolutePos(AT));
    }

    private static ItemStack upgrade() {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "upgrade/overclocker_upgrade"));
        return new ItemStack(item);
    }

    /** The block entity itself answers with the title and the menu (a spectator and other mods ask it, not the block). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void everyMachineNamesItselfAndOpensItsMenu(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        List<String> wrong = new ArrayList<>();
        for (MachineDefinition<?> d : Stream.of(StandardMachines.ALL, ProcessingMachines.ALL, GeneratorMachines.ALL, HeatKineticMachines.ALL).flatMap(List::stream).toList()) {
            BlockEntity be = place(h, d);
            if (!(d.menuOf(be) instanceof MenuProvider provider)) {
                if (d.opens()) wrong.add(d.id() + " opens nothing");
                continue;
            }
            if (provider != be) wrong.add(d.id() + " is not its own menu provider");
            String key = provider.getDisplayName().getContents() instanceof TranslatableContents c ? c.getKey() : "";
            if (key.isEmpty() || key.matches("container\\.mio_icif\\.(energy|heat|kinetic)_block") || provider.getDisplayName().getString().equals(key))
                wrong.add(d.id() + " title " + key);
            var menu = provider.createMenu(1, player.getInventory(), player);
            if ((menu == null) != (d == StandardMachines.TESLA_COIL)) wrong.add(d.id() + " menu " + menu);
        }
        player.discard();
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    /** The slots each side offers, in the order hoppers try them. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void sidesOfferTheSlotsInTheSameOrder(GameTestHelper h) {
        Map<MachineDefinition<?>, int[]> expected = new LinkedHashMap<>();
        for (MachineDefinition<?> d : List.of(ProcessingMachines.MACERATOR, ProcessingMachines.COMPRESSOR, ProcessingMachines.ELECTRIC_FURNACE,
            ProcessingMachines.EXTRACTOR, StandardMachines.RECYCLER)) expected.put(d, new int[]{0, 1, 2});
        for (MachineDefinition<?> d : List.of(ProcessingMachines.ADVANCED_MACERATOR, ProcessingMachines.ADVANCED_COMPRESSOR)) expected.put(d, new int[]{0, 2, 1});
        expected.put(StandardMachines.CENTRIFUGE, new int[]{0, 4, 1, 2, 3});
        expected.put(StandardMachines.ORE_WASHER, new int[]{0, 4, 1, 2, 3, 5, 6});
        expected.put(StandardMachines.BLOCK_CUTTER, new int[]{0, 1, 2, 3});
        expected.put(StandardMachines.INDUCTION_FURNACE, new int[]{0, 1, 2, 3, 4});
        expected.put(StandardMachines.ELECTROLYZER, new int[]{0, 1});
        List<String> wrong = new ArrayList<>();
        expected.forEach((d, slots) -> {
            var machine = (AbstractProcessingMachineBlockEntity) place(h, d);
            for (Direction side : Direction.values())
                if (!Arrays.equals(machine.getSlotsForFace(side), slots)) wrong.add(d.id() + " " + side + " " + Arrays.toString(machine.getSlotsForFace(side)));
        });
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    /**
     * Upgrades go into the upgrade slots only, and nothing goes into an output. The compressor's unused slot 3 took upgrades
     * from pipes that name no side; they did nothing there and the screen does not show the slot.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void upgradesFitOnlyUpgradeSlots(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        for (MachineDefinition<?> d : Stream.concat(ProcessingMachines.ALL.stream(), Stream.of(StandardMachines.CENTRIFUGE, StandardMachines.ORE_WASHER,
            StandardMachines.BLOCK_CUTTER, StandardMachines.INDUCTION_FURNACE)).toList()) {
            var machine = (AbstractProcessingMachineBlockEntity) place(h, d);
            var items = machine.getItemHandler();
            var layout = (SlotLayout) machine.getSlotLayout();
            for (int slot = 0; slot < items.getSlots(); slot++) {
                SlotType type = layout.getInternalSlotType(slot);
                if (items.isItemValid(slot, upgrade()) != (type == SlotType.UPGRADE)) wrong.add(d.id() + " slot " + slot + " " + type + " and an upgrade");
                if (type == SlotType.OUTPUT && items.isItemValid(slot, new ItemStack(Items.IRON_INGOT))) wrong.add(d.id() + " output " + slot + " takes items");
                if (type == SlotType.UPGRADE && items.isItemValid(slot, new ItemStack(Items.IRON_INGOT))) wrong.add(d.id() + " upgrade slot " + slot + " takes iron");
            }
        }
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }
}
