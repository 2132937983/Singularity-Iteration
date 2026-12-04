package example.sicore;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.332 (quantum module look, smart guidance): a guided shot's mark carries the tier, the shooter and the target; a
 * hit of a guided shot is a hit confirm for its shooter, a hit of a plain arrow is not. The trail, the puffs and the
 * diamond are seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111332GameTests {
    private Round111332GameTests() {}

    private static Class<?> guidance() {
        return Round33GameTests.common("suit.SmartGuidance");
    }

    private static Object field(Object record, String name) {
        try {
            return record.getClass().getMethod(name).invoke(record);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @GameTest(template = "empty", batch = "round111332_mark", timeoutTicks = 20)
    public static void theMarkCarriesTierShooterAndTarget(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        Arrow arrow = new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
        Object fx = Round33GameTests.call(guidance(), "mark", arrow, p, z, true);
        h.assertTrue((Byte) field(fx, "kind") == 18 && (Integer) field(fx, "entityId") == arrow.getId(), "kind / projectile");
        h.assertTrue((Float) field(fx, "a") == 2F && (Float) field(fx, "b") == p.getId() && (Float) field(fx, "c") == z.getId(), "tier / shooter / target");
        h.assertTrue((Float) field(Round33GameTests.call(guidance(), "mark", arrow, p, z, false), "a") == 1F, "Mk.I tier");
        z.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111332_hit", timeoutTicks = 20)
    public static void onlyAGuidedShotConfirmsAHit(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet", "SMART_GUIDANCE"));
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings"));
        p.setItemSlot(EquipmentSlot.FEET, Round1101GameTests.piece("boots"));
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 0.5)));
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 4));
        z.setNoAi(true);
        Arrow plain = new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
        h.assertTrue(!(Boolean) Round33GameTests.call(guidance(), "hit", plain, z), "a plain arrow confirmed a hit");
        Round33GameTests.call(guidance(), "setLocks", p, new int[] {z.getId()});
        Arrow guided = new Arrow(h.getLevel(), p, new ItemStack(Items.ARROW), null);
        guided.setDeltaMovement(0, 0, 2);
        h.getLevel().addFreshEntity(guided);
        h.assertTrue((Boolean) Round33GameTests.call(guidance(), "hit", guided, z), "the guided arrow did not confirm its hit");
        Round33GameTests.call(guidance(), "setLocks", p, new int[0]);
        guided.discard();
        z.discard();
        Round33GameTests.remove(p);
        h.succeed();
    }
}
