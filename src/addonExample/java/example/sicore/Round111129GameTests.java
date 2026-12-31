package example.sicore;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.129 (armour and flight overhaul E6): the quantum chestplate's jetpack sound is the electromagnetic drive's field
 * hum (a new thruster profile, placeholder sound on the vanilla beacon hum) with its subtitle in every language; the manuals
 * describe the electromagnetic flight and the Wingmen's. (Items and sounds through the registries.) 0.1.11.444: the arc net and
 * its Mach numbers are gone; the page gives the stages of the flight by speed and what each looks like.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111129GameTests {
    private Round111129GameTests() {}

    @GameTest(template = "empty", timeoutTicks = 5)
    public static void quantumDriveHumsElectromagnetically(GameTestHelper h) {
        var chest = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armor/item_armor_quantum_chestplate"));
        h.assertTrue(chest instanceof com.miophas.singularity_iteration.core.api.item.IJetpackItem j
            && "electromagnetic".equals(j.getThrusterSound()), "the quantum chestplate's thruster sound");
        h.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(ResourceLocation.fromNamespaceAndPath("mio_icif", "suit.em_hum")), "the hum is not registered");
        String sounds = Round33GameTests.resource("/assets/mio_icif/sounds.json");
        h.assertTrue(sounds != null && sounds.contains("\"suit.em_hum\"") && !sounds.contains("minecraft:block/beacon/ambient"), "sounds.json has no hum");
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            String json = Round33GameTests.resource("/assets/mio_icif/lang/" + lang + ".json");
            h.assertTrue(json != null && json.contains("\"mio_icif.subtitle.suit.em_hum\""), lang + " has no subtitle for the hum");
        }
        for (String[] look : new String[][]{{"", "## What the flight looks like"}, {"_zh_cn/", "## 飞行的样子"}, {"_ja_jp/", "## 飛行の見え方"}}) {
            String page = look[0];
            String md = Round33GameTests.resource("/assets/mio_icif/guides/mio_icif/manual/" + page + "suit/maneuver_mode.md");
            h.assertTrue(md != null && md.contains("230 ~ 324 km/h") && md.contains("634 km/h") && md.contains(look[1]), page + " maneuver page lacks the electromagnetic flight");
            String armory = Round33GameTests.resource("/assets/mio_icif/guides/mio_icif/manual/" + page + "machines/producer_block_armory.md");
            h.assertTrue(armory != null && armory.contains("wingman_fx"), page + " armory page lacks the Wingmen's flight");   // 0.1.11.321: the page has no version tags now
        }
        h.succeed();
    }
}
