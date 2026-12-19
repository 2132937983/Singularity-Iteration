package sitest.content;

import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.IMachineAPI;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.IMachineDefinition;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.ISlotLayout;
import com.miophas.singularity_iteration.core.api.machine.builder.IMachineBuilderAPI.ISlotLayout.SlotType;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import com.miophas.singularity_iteration.core.runtime.machine.builder.MachineBuilderAPIImpl;
import java.util.Arrays;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.423 (architecture audit 2, S6): what the machine builders of the add-on API make. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class AddonBuilderGameTests {
    private AddonBuilderGameTests() {}

    private static final ICableTier LV = CableTier.LV, HV = CableTier.HV;

    private static void same(GameTestHelper h, Object expected, Object actual, String what) {
        h.assertTrue(expected.equals(actual), what + ": " + actual + ", not " + expected);
    }

    private static void refuses(GameTestHelper h, String what, Runnable act) {
        try {
            act.run();
        } catch (IllegalArgumentException | IllegalStateException expected) {
            return;
        }
        h.fail("accepted " + what);
    }

    /** Values without a setting, values that follow the tier, and values set by hand that the tier leaves alone. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void builderValues(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineBuilderAPI();
        var plain = api.createElectricMachineBuilder().getConfiguration();
        same(h, "unnamed_machine 10000 32 32 10 200 1 1 false 0", plain.name() + " " + plain.energyCapacity() + " " + plain.maxReceive() + " "
            + plain.maxExtract() + " " + plain.energyPerTick() + " " + plain.processTime() + " " + plain.inputSlots() + " " + plain.outputSlots()
            + " " + plain.hasBatterySlot() + " " + plain.upgradeSlots(), "an untouched machine");
        var tiered = api.createElectricMachineBuilder().setMaxReceive(7).setCableTier(HV).getConfiguration();
        same(h, HV.getPowerRating() * 100 + " 7 " + HV.getPowerRating(), tiered.energyCapacity() + " " + tiered.maxReceive() + " " + tiered.maxExtract(), "values of the tier");

        var defaults = api.getDefaultsForTier(HV);
        var whole = api.createElectricMachineBuilder().useDefaultsForTier(HV).getConfiguration();
        same(h, "200000 200 200 6 true", whole.energyCapacity() + " " + whole.energyPerTick() + " " + whole.processTime() + " " + whole.upgradeSlots()
            + " " + whole.supportsUpgrades(), "the defaults of HV");
        same(h, defaults.getDefaultUpgradeSlots(), whole.upgradeSlots(), "upgrade slots");

        var generator = api.createGeneratorBuilder().setCableTier(HV).addFluidTank(4000).addFluidTank(9000).getConfiguration();
        same(h, "0 " + HV.getPowerRating() + " 2 9000 false", generator.maxReceive() + " " + generator.maxExtract() + " " + generator.fluidTanks() + " "
            + generator.tankCapacity() + " " + generator.supportsFluids(), "a generator");
        h.assertTrue(api.createHeatMachineBuilder().getConfiguration().cableTier() == null, "a heat machine has no cable tier");

        refuses(h, "a capacity of 0", () -> api.createElectricMachineBuilder().setEnergyCapacity(0));
        refuses(h, "no slots", () -> api.createElectricMachineBuilder().useStandardLayout(0, 0, false, 0).build());
        refuses(h, "a melting point under the working heat", () -> api.createHeatMachineBuilder().setMaxTemperature(50).build());
        refuses(h, "an empty name", () -> api.createKineticMachineBuilder().setName(""));
        refuses(h, "-1 slots", () -> api.createStandardLayout(-1, 1, false, 0));

        var box = api.createEnergyContainerBuilder().setName("box").setCableTier(HV).setChargepad(true).build();
        same(h, "box 40000 " + HV.getPowerRating() + " true 512", box.getName() + " " + box.getEnergyCapacity() + " " + box.getMaxReceive() + " "
            + box.isChargepad() + " " + box.getMaxTransferPerItem(), "an energy container");
        h.succeed();
    }

    /** The capacity and the EU per tick of each tier, as they were written out one by one before. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void tierDefaults(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineBuilderAPI();
        long[] capacity = {10000, 50000, 200000, 1000000, 5000000, 20000000, 80000000, 320000000, 1280000000, 5120000000L, 20480000000L,
            81920000000L, 327680000000L, 1310720000000L};
        long perTick = 50;
        for (ICableTier tier : CableTier.allTiers()) {
            var defaults = api.getDefaultsForTier(tier);
            int level = tier.getTier();
            if (level < 0 || level >= capacity.length) continue;
            same(h, capacity[level], defaults.getDefaultCapacity(), "capacity of " + tier.getName());
            long expected = level == 0 ? 10 : perTick << 2 * (level - 1);
            same(h, expected, defaults.getDefaultEnergyPerTick(), "EU/t of " + tier.getName());
        }
        h.succeed();
    }

    /** Every slot has the type that its lists say, special ones too; and a layout understands the slot types of the query API. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void layoutsNameTheirSlots(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineBuilderAPI();
        ISlotLayout layout = api.createLayoutWithSpecialSlots(2, 1, true, 3, new SlotType[] {SlotType.FUEL, SlotType.INPUT});
        same(h, 9, layout.getTotalSlots(), "slots");
        same(h, "[0, 1, 8]", Arrays.toString(layout.getSlotsOfBuilderType(SlotType.INPUT)), "inputs");   // was [0, 1, 2], an output
        same(h, "3 4 7", layout.getBatterySlotIndex() + " " + layout.getUpgradeSlotStart() + " " + layout.getStart(SlotType.FUEL), "places");
        for (SlotType type : SlotType.values()) {
            int[] slots = layout.getSlotsOfBuilderType(type);
            same(h, slots.length, layout.getCountByBuilderType(type), "count of " + type);
            for (int slot : slots) h.assertTrue(layout.getSlotType(slot) == type && layout.isType(slot, type), slot + " is no " + type);
        }
        h.assertTrue(layout.getSlotType(9) == null && layout.getSlotType(-1) == null, "a slot that is not there has a type");
        same(h, -1, api.createStandardLayout(1, 1, false, 0).getBatterySlotIndex(), "no battery");

        same(h, 3, layout.getCount(IMachineAPI.SlotType.UPGRADE), "upgrades by the type of the query API");
        same(h, "[0, 1, 8]", Arrays.toString(layout.getSlotsOfType(IMachineAPI.SlotType.INPUT)), "inputs by the type of the query API");
        var own = SlotLayout.builder().input(2).output(1).build();
        same(h, 2, own.getCount(IMachineAPI.SlotType.INPUT), "inputs of a layout of the mod");
        h.succeed();
    }

    /** A definition without a type can be built; its callbacks go to the type that it is registered with. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void definitionsTakeTheirTypeLater(GameTestHelper h) {
        var api = MioIcifAPI.instance().getMachineBuilderAPI();
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace("beacon"));   // nothing of ours ticks it
        IMachineDefinition definition = api.createElectricMachineBuilder().setName("late").setCableTier(LV).onTick((level, pos, progress, max) -> {}).build();
        h.assertTrue(definition.getBlockEntityType() == null && "generic".equals(definition.getModId()), "a type out of nowhere");
        h.assertTrue(MachineBuilderAPIImpl.getCallbacks(type) == null, "callbacks before the registration");
        h.assertTrue(api.registerMachine("si_content_test", definition, type) == type, "not the type that was given");
        IMachineDefinition registered = api.getMachineDefinition("si_content_test", "late");
        h.assertTrue(registered.getBlockEntityType() == type && "si_content_test".equals(registered.getModId()), "registered as " + registered);
        h.assertTrue(MachineBuilderAPIImpl.getCallbacks(type).onTick != null, "the callbacks are lost");
        same(h, 2, registered.getProperties().getSlotLayout().getTotalSlots(), "slots");
        h.assertFalse(api.isMachineRegistered("si_content_test", "never"), "a machine that nobody made");
        h.succeed();
    }
}
