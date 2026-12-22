package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanBursts;
import com.miophas.singularity_iteration.common.armory.WingmanHold;
import com.miophas.singularity_iteration.common.item.tools.WeaponChargeFx;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.436: the rules of the light at the muzzle of a Wingman ({@link WingmanBursts}). */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanBurstsGameTests {
    private WingmanBurstsGameTests() {}

    private static ItemStack tool(GameTestHelper h, String name) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "item_tool_" + name));
        h.assertTrue(item != Items.AIR, "no item " + name);
        return new ItemStack(item);
    }

    /** Guns flash; what looses an arrow or is thrown burns nothing. The Nano Bow is a bow, though it is fired as a gun is. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bursts")
    public static void onlyGunsFlash(GameTestHelper h) {
        for (String gun : new String[]{"electric_rifle", "tactical_laser_rifle", "tachyon_disruptor", "electric_plasma_gun", "plasma_launcher"}) {
            h.assertTrue(WingmanBursts.flashes(WingmanHold.of(tool(h, gun))), gun + " has no flash");
        }
        for (ItemStack quiet : new ItemStack[]{tool(h, "nano_bow"), new ItemStack(Items.BOW), new ItemStack(Items.CROSSBOW), new ItemStack(Items.TRIDENT)}) {
            WingmanHold hold = WingmanHold.of(quiet);
            h.assertTrue(hold.ranged() && !WingmanBursts.flashes(hold), quiet + " burns at the muzzle, or is no ranged weapon: " + hold);
        }
        h.assertTrue(WingmanHold.of(tool(h, "nano_bow")) == WingmanHold.BOW, "the Nano Bow is not held as a bow");
        h.assertTrue(!WingmanBursts.flashes(WingmanHold.of(new ItemStack(Items.IRON_SWORD))), "a sword flashes");
        h.succeed();
    }

    /** The server tells of a shot by a message and by a counter: together they are one flash; the counter alone is one too. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bursts")
    public static void aShotIsOneFlash(GameTestHelper h) {
        var b = new WingmanBursts.Barrel();
        for (int t = 100; t < 140; t += 3) {   // rapid fire: the message, a tick later the counter
            b.told(t);
            int more = b.untold(t + 1, 1);
            h.assertTrue(more == 0, "the shot at " + t + " flashes twice");
        }
        h.assertTrue(b.untold(150, 1) == 1, "a shot without a message has no flash");
        b.told(200);
        b.told(201);
        h.assertTrue(b.untold(202, 3) == 1, "of three shots with two messages one is left");
        b.told(300);
        h.assertTrue(b.untold(320, 1) == 1, "a message without a counter swallows a much later shot");
        h.succeed();
    }

    /** A barrel glows under sustained fire, never over the top, and is cold a few seconds later; a heavy shot heats more and stays longer. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bursts")
    public static void aBarrelHeatsAndCools(GameTestHelper h) {
        var b = new WingmanBursts.Barrel();
        h.assertTrue(b.heat(0) == 0, "a gun that never fired is hot");
        b.fired(0, 0.4F);
        float one = b.heat(0), last = one;
        for (int t = 3; t <= 120; t += 3) {
            b.fired(t, 0.4F);
            h.assertTrue(b.heat(t) >= last - 1.0E-3F && b.heat(t) <= 1, "heat " + last + " to " + b.heat(t) + " at " + t);
            last = b.heat(t);
        }
        h.assertTrue(one < 0.25F && last > 0.6F, "one shot " + one + ", sustained fire " + last);
        h.assertTrue(b.heat(130) < last && b.heat(130) > 0.2F, "it cools at once or not at all: " + b.heat(130));
        h.assertTrue(b.heat(220) < 0.02F, "still hot five seconds later: " + b.heat(220));
        var heavy = new WingmanBursts.Barrel();
        heavy.fired(0, 1);
        h.assertTrue(heavy.heat(0) > one * 1.5F && heavy.heat(20) / heavy.heat(0) > 0.3F, "a heavy shot " + heavy.heat(0) + " then " + heavy.heat(20));
        h.succeed();
    }

    /** The flame grows with the power of the shot and is gone within three ticks; only the heavy guns vent at the sides. */
    @GameTest(template = "arena", timeoutTicks = 5, batch = "wingman_bursts")
    public static void theFlameFitsTheGun(GameTestHelper h) {
        for (float p = 0; p < 1; p += 0.1F) {
            h.assertTrue(WingmanBursts.flame(p) < WingmanBursts.flame(p + 0.1F) && WingmanBursts.tongues(p) <= WingmanBursts.tongues(p + 0.1F), "no growth at " + p);
        }
        for (float p : new float[]{-1, 0, 0.5F, 1, 9}) {
            h.assertTrue(WingmanBursts.flame(p) >= 1.5F && WingmanBursts.flame(p) <= 3.01F, "the flame stands " + WingmanBursts.flame(p));
            h.assertTrue(WingmanBursts.tongues(p) >= 5 && WingmanBursts.tongues(p) <= 9, "tongues " + WingmanBursts.tongues(p));
        }
        h.assertTrue(!WingmanBursts.vents(WeaponChargeFx.power(500)) && WingmanBursts.vents(WeaponChargeFx.power(100_000)), "the wrong guns vent");
        h.succeed();
    }
}
