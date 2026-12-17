package example.sicore;

import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.367 (structure review, group 5): one short EU form, readable parts of a damaged market save survive, and the
 * dead [Scanner] config section is gone.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111367GameTests {
    private Round111367GameTests() {}

    private static final String COMMON = "com.miophas.singularity_iteration." + "common.";

    private static Class<?> common(String name) {
        try { return Class.forName(COMMON + name); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }

    private static String eu(long v) { return (String) ArmoryServiceGameTests.call(common("util.EuText"), "compact", v); }

    private static String eu(long v, long grouped) {
        return (String) ArmoryServiceGameTests.call(common("util.EuText"), "compact", v, grouped);
    }

    /** SI prefixes (no B, no upper-case K), a decimal point, at most three significant digits, trailing zeros gone. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theShortEuFormUsesSiPrefixes(GameTestHelper h) {
        String[][] cases = {
            {"0", eu(0)}, {"9,999", eu(9_999)}, {"12.3k", eu(12_345)}, {"999k", eu(999_400)}, {"1M", eu(999_999)},
            {"1.5M", eu(1_500_000)}, {"2G", eu(2_000_000_000L)}, {"1.5T", eu(1_500_000_000_000L)},
            {"-15k", eu(-15_000)}, {"9.22E", eu(Long.MAX_VALUE)}, {"9,999,999", eu(9_999_999, 10_000_000)},
            {"10M", eu(10_000_000, 10_000_000)}};
        for (String[] c : cases) h.assertTrue(c[0].equals(c[1]), "expected " + c[0] + ", got " + c[1]);
        h.succeed();
    }

    /** A bad player key and an unreadable price event are skipped (and logged); the rest of the save loads. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDamagedMarketSaveKeepsItsReadableParts(GameTestHelper h) {
        UUID player = UUID.randomUUID();
        CompoundTag tag = new CompoundTag();
        tag.putLong("CurrentDay", 7);
        tag.putLong("CountersDay", 7);
        CompoundTag volume = new CompoundTag();
        volume.putInt("not-a-uuid", 5);
        volume.putInt(player.toString(), 12);
        tag.put("PlayerVolume", volume);
        CompoundTag prices = new CompoundTag();
        prices.putInt("minecraft:coal", 40);
        tag.put("CurrentPrices", prices);
        CompoundTag events = new CompoundTag();
        ListTag list = new ListTag();
        CompoundTag junk = new CompoundTag();
        junk.putString("Type", "no_such_event");
        list.add(junk);
        events.put("minecraft:coal", list);
        tag.put("ActiveEvents", events);
        Object data = ArmoryServiceGameTests.call(common("future.FutureMarketData"), "load", tag, h.getLevel().registryAccess());
        h.assertTrue((long) ArmoryServiceGameTests.call(data, "getCurrentDay") == 7, "the day was lost");
        h.assertTrue((int) ArmoryServiceGameTests.call(data, "getPlayerVolume", player) == 12, "the good player entry was lost");
        h.assertTrue((int) ArmoryServiceGameTests.call(data, "getPrice", "minecraft:coal", 0) == 40, "the price was lost");
        h.assertTrue(((List<?>) ArmoryServiceGameTests.call(data, "getEvents", "minecraft:coal")).isEmpty(), "the junk event was kept");
        h.succeed();
    }

    /** The common config has no [Scanner] section any more. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theDeadScannerSectionIsGone(GameTestHelper h) throws ReflectiveOperationException {
        var field = common("Singularity_Iteration_Config").getDeclaredField("SPEC");
        field.setAccessible(true);
        ModConfigSpec spec = (ModConfigSpec) field.get(null);
        h.assertTrue(!spec.getSpec().contains("Scanner"), "the [Scanner] section is still in the spec");
        h.assertTrue(spec.getSpec().contains("ScannerPricing"), "the live [ScannerPricing] section is missing");
        h.succeed();
    }
}
