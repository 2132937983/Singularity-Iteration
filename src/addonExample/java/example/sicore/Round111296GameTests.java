package example.sicore;

import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.296 (performance audit 2, Q2): fewer item packets. The shield refill pays once a second (and when full), not every
 * tick; a display pod resends its suit only when more than the charge changed.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111296GameTests {
    private Round111296GameTests() {}

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    /** 40 ticks of refill (8 points) change the armour at most three times, and the points still come every tick. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void shieldRefillPaysOnceASecond(GameTestHelper h) {
        ServerPlayer player = Round33GameTests.survivalPlayer(h);
        ItemStack chest = Round33GameTests.charged("armor/item_armor_quantum_chestplate");
        Round33GameTests.install(chest, "deflector");
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        Class<?> shield = Round33GameTests.common("suit.SuitShield");
        int[] tick = {0};
        long[] last = {-1};
        int[] changes = {0};
        float[] start = {0};
        h.onEachTick(() -> {
            int now = ++tick[0];
            call(shield, "tick", player);
            ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
            long energy = ((AbstractElectricArmor) worn.getItem()).getEnergy(worn);
            if (now == 20) {   // booted: empty the pool, the refill starts at once (no hit)
                call(shield, "set", player, 0F);
                start[0] = (float) call(shield, "points", player);
                last[0] = energy;
            } else if (now > 20 && now <= 60) {
                if (energy != last[0]) changes[0]++;
                last[0] = energy;
            } else if (now == 61) {
                float points = (float) call(shield, "points", player) - start[0];
                Round33GameTests.remove(player);
                h.assertTrue(points > 7.5F && points < 8.5F, "refilled " + points + " points in 40 ticks (4 a second)");
                h.assertTrue(changes[0] >= 1 && changes[0] <= 3, "the armour changed " + changes[0] + " times in 40 ticks");
                h.succeed();
            }
        });
    }

    /** Two pieces that differ only in their charge are the same to a display pod; another difference is not. */
    @GameTest(template = "empty", timeoutTicks = 5)
    public static void podIgnoresChargeOnly(GameTestHelper h) {
        Class<?> energy = Round33GameTests.common("armory.ArmoryItemEnergy");
        ItemStack a = Round33GameTests.charged("armor/item_armor_quantum_chestplate");
        ItemStack b = a.copy();
        ((AbstractElectricArmor) b.getItem()).setEnergy(b, ((AbstractElectricArmor) a.getItem()).getEnergy(a) / 3);
        h.assertTrue(!ItemStack.matches(a, b), "the charge differs");
        h.assertTrue((boolean) call(energy, "sameButCharge", a, b), "only the charge differs");
        ItemStack c = b.copy();
        Round33GameTests.install(c, "deflector");
        h.assertTrue(!(boolean) call(energy, "sameButCharge", a, c), "a unit installed is more than the charge");
        h.succeed();
    }
}
