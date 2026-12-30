package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.340 (nano audit, N0 bug fixes): burst cooldowns are saved, only a hit by something ends the camouflage, its
 * countdown counts the reserve, the rebuild recipe carries the shared units on the result itself, and no unit is switched
 * off by the server unless the config says so.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111340GameTests {
    private Round111340GameTests() {}

    private static Class<?> nano() { return Round33GameTests.common("suit.nano.NanoSuit"); }

    /** The part of the heat cap at which a running camouflage stops. */
    private static float coolAt() {
        try {
            return Round33GameTests.common("suit.rule.Reflex").getField("COOL_AT").getFloat(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111340_save", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void cooldownsSurviveARelog(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Object s = Round33GameTests.call(nano(), "state", p);
        try {
            var cd = (java.util.Map<String, Integer>) s.getClass().getField("cooldown").get(s);
            cd.put("emp_emitter", 150);
            var codec = (com.mojang.serialization.Codec<Object>) s.getClass().getField("CODEC").get(null);
            Tag tag = codec.encodeStart(NbtOps.INSTANCE, s).getOrThrow();
            Object back = codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
            int left = (Integer) Round33GameTests.call(back, "cooldown", "emp_emitter");
            h.assertTrue(left == 150, "the EMP cooldown was lost: " + left);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111340_camo", timeoutTicks = 20)
    public static void onlyAHitEndsTheCamouflage(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, 1, 2, 1);
        Class<?> ev = Round33GameTests.common("suit.nano.NanoEvents");
        var sources = h.getLevel().damageSources();
        h.assertTrue(!(Boolean) Round33GameTests.call(ev, "breaksCamo", (DamageSource) sources.fall()), "a fall broke the camouflage");
        h.assertTrue(!(Boolean) Round33GameTests.call(ev, "breaksCamo", (DamageSource) sources.onFire()), "fire broke the camouflage");
        h.assertTrue((Boolean) Round33GameTests.call(ev, "breaksCamo", (DamageSource) sources.mobAttack(z)), "a zombie hit did not");
        z.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111340_camo", timeoutTicks = 20)
    public static void camoCountdownCountsTheHeat(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Object s = Round33GameTests.call(nano(), "state", p);
        Round186GameTests.set(s, "camoTicks", 1);
        // 0.1.11.447: the camouflage heats the suit and ends before the overheat (it used the reserve before)
        float limit = (Float) Round33GameTests.call(nano(), "heatCap", p) * coolAt();
        Round186GameTests.set(s, "heat", limit - 30F);
        int end = (Integer) Round33GameTests.call(Round33GameTests.common("suit.nano.NanoBursts"), "camoEnd", p, s);
        double ticks = 30 / (Round33GameTests.figure("CAMO_HEAT", 1) / 20);
        h.assertTrue(Math.abs(end - (1 + ticks)) <= 1.5, "30 heat left last " + (end - 1) + " ticks, expected " + ticks);
        Round186GameTests.set(s, "heat", limit);
        int none = (Integer) Round33GameTests.call(Round33GameTests.common("suit.nano.NanoBursts"), "camoEnd", p, s);
        h.assertTrue(none <= 2, "a suit at the limit still counts " + none + " ticks");
        Round186GameTests.set(s, "camoTicks", 0);
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111340_rebuild", timeoutTicks = 20)
    public static void rebuildRecipeCarriesSharedUnits(GameTestHelper h) {
        ItemStack nanoChest = Round33GameTests.charged("armor/item_armor_nano_chestplate");
        Round1100GameTests.install(nanoChest, "THREAT_SENSOR", 1);
        Round1100GameTests.install(nanoChest, "EMP_EMITTER", 1);
        ItemStack quantum = Round33GameTests.charged("armor/item_armor_quantum_chestplate");
        Round33GameTests.call(Round33GameTests.common("suit.nano.NanoRebuild"), "carry", nanoChest, quantum);
        Class<?> m = Round33GameTests.common("suit.SuitModules");
        h.assertTrue((int) Round33GameTests.call(m, "tier", quantum, "threat_sensor") == 1, "the result lacks the shared unit");
        // the craft event afterwards hands back only what did not fit, never a second threat sensor
        java.util.List<?> back = (java.util.List<?>) Round33GameTests.call(Round33GameTests.common("suit.nano.NanoRebuild"), "transfer",
            nanoChest, quantum, (java.util.function.Consumer<ItemStack>) st -> { });
        h.assertTrue(back.stream().noneMatch(o -> o instanceof ItemStack st && st.getItem().toString().contains("threat_sensor")),
            "the threat sensor came back as well: " + back);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111340_cfg", timeoutTicks = 20)
    public static void noUnitSwitchedOffByDefault(GameTestHelper h) {
        long mask = (Long) Round33GameTests.call(Round33GameTests.common("suit.nano.NanoConfig"), "disabledMask");
        h.assertTrue(mask == 0, "units switched off by default: " + Long.toBinaryString(mask));
        h.succeed();
    }
}
