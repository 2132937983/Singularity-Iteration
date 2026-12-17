package sitest.content;

import com.miophas.singularity_iteration.common.future.FutureMarketData;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A damaged futures market save keeps its readable parts (0.1.11.367). Moved from the reflective Round111367GameTests
 * in 0.1.11.370; the EU text part is now the JUnit EuTextTest.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class MarketAndConfigGameTests {
    private MarketAndConfigGameTests() {}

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
        FutureMarketData data = FutureMarketData.load(tag, h.getLevel().registryAccess());
        h.assertTrue(data.getCurrentDay() == 7, "the day was lost");
        h.assertTrue(data.getPlayerVolume(player) == 12, "the good player entry was lost");
        h.assertTrue(data.getPrice("minecraft:coal", 0) == 40, "the price was lost");
        h.assertTrue(data.getEvents("minecraft:coal").isEmpty(), "the junk event was kept");
        h.succeed();
    }
}
