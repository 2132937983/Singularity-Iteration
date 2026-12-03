package example.sicore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.314 (Armory block screen rework): the Settings page picks the access mode with one button per mode, so the
 * server sets a mode by its number (the old packet value 0 still steps to the next one); numbers out of range change
 * nothing. Every new text of the screen exists in the four languages. The screen itself is client code, checked in the
 * capture scene {@code armory_look} (gui, gui_mod, gui_set).
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111314GameTests {
    private Round111314GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    @GameTest(template = "empty", batch = "round111314_io", timeoutTicks = 20)
    public static void theAccessModeIsSetByNumber(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        try {
            h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
            BlockEntity armory = h.getBlockEntity(ARMORY);
            // binding takes energy
            ((com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(500_000);
            call(armory, "tryBind", owner);
            h.assertTrue("LOCKED".equals(String.valueOf(call(armory, "automation"))), "a new Armory is not locked");
            call(armory, "setAutomation", owner, 2);
            h.assertTrue("OPEN".equals(String.valueOf(call(armory, "automation"))), "mode 2 is not open: " + call(armory, "automation"));
            call(armory, "setAutomation", owner, 7);
            call(armory, "setAutomation", owner, -1);
            h.assertTrue("OPEN".equals(String.valueOf(call(armory, "automation"))), "an out-of-range mode changed it: " + call(armory, "automation"));
            call(armory, "setAutomation", owner, 1);
            h.assertTrue("DEPOSIT".equals(String.valueOf(call(armory, "automation"))), "mode 1 is not deposit-only");
            call(armory, "cycleAutomation", owner);
            h.assertTrue("OPEN".equals(String.valueOf(call(armory, "automation"))), "the old step no longer works");
        } finally {
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }

    private static final String[] KEYS = {"tab.view", "tab.mod", "tab.set", "pieces", "suit_service", "io", "io.locked", "io.deposit",
        "io.open", "unbind.shift", "mod.empty", "rename"};

    @GameTest(template = "empty", batch = "round111314_lang", timeoutTicks = 20)
    public static void theScreenTextsAreTranslated(GameTestHelper h) {
        for (String lang : new String[]{"zh_cn", "en_us", "ja_jp", "ru_ru"}) {
            try (InputStream in = Round33GameTests.common("suit.nano.NanoSuit").getResourceAsStream("/assets/mio_icif/lang/" + lang + ".json")) {
                h.assertTrue(in != null, "missing " + lang);
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String k : KEYS) {
                    String key = "gui.mio_icif.armory." + k;
                    h.assertTrue(o.has(key) && !o.get(key).getAsString().isBlank(), lang + " lacks " + key);
                }
                h.assertTrue(o.get("gui.mio_icif.armory.pieces").getAsString().contains("%s"), lang + ": the piece count has no number");
            } catch (java.io.IOException e) {
                throw new AssertionError(lang, e);
            }
        }
        h.succeed();
    }
}
