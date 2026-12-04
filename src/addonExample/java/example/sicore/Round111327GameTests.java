package example.sicore;

import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.327 (gun audit, batch B): the impact tiers of every gun (light rifle bolts, medium plasma gun and tactical rifle,
 * heavy tachyon disruptor, plasma launcher and rocket launcher), the hit-stop lengths, and the impact packet surviving the
 * wire with its bad values clamped. The burst, the stagger, the shake and the scorch are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111327GameTests {
    private Round111327GameTests() {}

    private static final String TOOLS = "com.miophas.singularity_iteration." + "common.item.tools.";

    private static Class<?> type(String name) {
        try {
            return Class.forName(TOOLS + name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static int tierOf(long eu) {
        float power = (Float) ArmoryServiceGameTests.call(type("WeaponChargeFx"), "power", eu);
        return (Integer) ArmoryServiceGameTests.call(type("GunImpact"), "tier", power);
    }

    @GameTest(template = "empty", batch = "round111327_pure", timeoutTicks = 20)
    public static void eachGunHitsInItsTier(GameTestHelper h) {
        // rifle bolt 20 EU, advanced bolt 1,200, plasma gun 3,000, tactical 12,000, tachyon 50,000, rocket 50,000, plasma launcher 80,000
        long[] eu = {20, 1_200, 3_000, 12_000, 50_000, 50_000, 80_000};
        int[] want = {0, 0, 1, 1, 2, 2, 2};
        StringBuilder bad = new StringBuilder();
        for (int i = 0; i < eu.length; i++) if (tierOf(eu[i]) != want[i]) bad.append(eu[i]).append(" EU → ").append(tierOf(eu[i])).append("; ");
        h.assertTrue(bad.isEmpty(), "tiers: " + bad);
        Class<?> impact = type("GunImpact");
        int light = (Integer) ArmoryServiceGameTests.call(impact, "hold", 0, false), heavy = (Integer) ArmoryServiceGameTests.call(impact, "hold", 2, false),
            heavyKill = (Integer) ArmoryServiceGameTests.call(impact, "hold", 2, true);
        h.assertTrue(light == 2 && heavy == 4 && heavyKill == 6, "hit-stops " + light + " / " + heavy + " / " + heavyKill);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111327_pure", timeoutTicks = 20)
    public static void theImpactSurvivesTheWire(GameTestHelper h) {
        Class<?> hit = type("GunImpact$Hit");
        try {
            var make = hit.getConstructors()[0];
            Object sent = make.newInstance(new Vec3(1.5, 64.25, -3.75), new org.joml.Vector3f(0, 0, 2), 2, 0xC77DFF, 42, true, 3, 77, 7);
            Object codec = hit.getField("CODEC").get(null);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            @SuppressWarnings("unchecked") var c = (net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Object>) codec;
            c.encode(buf, sent);
            Object back = c.decode(buf);
            h.assertTrue(back.toString().equals(make.newInstance(new Vec3(1.5, 64.25, -3.75), new org.joml.Vector3f(0, 0, 1), 2, 0xC77DFF, 42, true, 3, 77, 7).toString()),
                "round trip " + back);
            // a block impact with no shooter, an unknown tier and a bad face come back as heavy, a mob impact, no face
            FriendlyByteBuf odd = new FriendlyByteBuf(Unpooled.buffer());
            c.encode(odd, make.newInstance(Vec3.ZERO, new org.joml.Vector3f(Float.NaN, 0, 0), 9, 0, -1, false, 9, 0, -1));
            Object clamped = c.decode(odd);
            h.assertTrue((Integer) ArmoryServiceGameTests.call(clamped, "tier") == 2 && (Integer) ArmoryServiceGameTests.call(clamped, "face") == -1
                && (Integer) ArmoryServiceGameTests.call(clamped, "victim") == -1 && (Integer) ArmoryServiceGameTests.call(clamped, "shooter") == -1
                && ((org.joml.Vector3f) ArmoryServiceGameTests.call(clamped, "dir")).isFinite(), "clamped " + clamped);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.succeed();
    }
}
