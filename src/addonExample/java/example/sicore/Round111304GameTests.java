package example.sicore;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;

/**
 * 0.1.11.304 (Wingman combat batch 3, the tension): a fatal hit shoots a Wingman down (it falls, its gear goes home, the suit
 * is repaired for 2 minutes and cannot fly before); a Wingman low on health calls the squad onto its attacker; the escort's
 * intercepts spend charges that come back; idle mobs near a Wingman turn on it, at most three. The common classes are
 * reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111304GameTests {
    private Round111304GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);
    private static final String SERVICE = "armory.WingmanService";

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static String key(Object message) {
        return ((Component) message).getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(message);
    }

    private static Object piece(String name) { return Round1102GameTests.constant("armory.ArmoryPiece", name); }

    /** A powered Armory bound to {@code owner} with an iron helmet in suit 0. */
    private static BlockEntity armory(GameTestHelper h, ServerPlayer owner) {
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        BlockEntity armory = h.getBlockEntity(ARMORY);
        ((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(500_000);
        call(armory, "tryBind", owner);
        int slot = (Integer) call(Round33GameTests.common("armory.mio_icif_armory"), "slotOf", 0, piece("HEAD"));
        call(call(armory, "getItemHandler"), "setStackInSlot", slot, new ItemStack(Items.IRON_HELMET));
        return armory;
    }

    private static Object deploy(ServerPlayer owner, BlockEntity armory) {
        return call(Round33GameTests.common(SERVICE), "deploy", owner, armory, 0, Round1102GameTests.constant("armory.WingmanMode", "ESCORT"));
    }

    @SuppressWarnings("unchecked")
    private static List<Entity> wingmen(ServerPlayer owner) {
        return (List<Entity>) call(Round33GameTests.common(SERVICE), "of", owner);
    }

    private static byte state(Entity w) { return (Byte) call(w, "state"); }

    /** Shot down: it falls (protected), crashes, its helmet is back in suit 0, which is repaired for 2 minutes and cannot be deployed. */
    @GameTest(template = "empty", batch = "round111304_down", timeoutTicks = 140)
    public static void fatalHitShootsDownAndRepairs(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        BlockEntity armory = armory(h, owner);
        Object result = deploy(owner, armory);
        h.assertTrue(wingmen(owner).size() == 1, "deploy: " + key(result));
        Entity w = wingmen(owner).get(0);
        h.runAfterDelay(2, () -> {
            w.hurt(h.getLevel().damageSources().generic(), 1000);
            h.assertTrue(state(w) == 3 && ((LivingEntity) w).getHealth() == 1F && !w.isRemoved(), "state " + state(w));
            w.invulnerableTime = 0;
            h.assertTrue(!w.hurt(h.getLevel().damageSources().generic(), 5), "hurt while it falls");
        });
        h.runAfterDelay(95, () -> {
            h.assertTrue(w.isRemoved(), "it has not crashed after 93 ticks");
            ItemStack back = (ItemStack) call(armory, "piece", 0, piece("HEAD"));
            int left = (Integer) call(armory, "repairLeft", 0);
            h.assertTrue(back.is(Items.IRON_HELMET), "the helmet is not home: " + back);
            h.assertTrue(left > 2200 && left <= 2400, "repair left " + left);
            h.assertTrue(((Integer) call(armory, "repairMask") & 1) == 1, "repair mask");
            Object again = deploy(owner, armory);
            h.assertTrue("message.mio_icif.wingman.repairing".equals(key(again)) && wingmen(owner).isEmpty(), "deployed under repair: " + key(again));
            Round33GameTests.remove(owner);
            h.setBlock(ARMORY, Blocks.AIR);
            h.succeed();
        });
    }

    /** Under 30% health a Wingman calls: its squadmate goes for the attacker. */
    @GameTest(template = "empty", batch = "round111304_help", timeoutTicks = 20)
    public static void lowHealthCallsTheSquad(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob hurt = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 2.5));
        Mob mate = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(6.5, 2.5, 2.5));
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        z.moveTo(h.absoluteVec(new Vec3(3.5, 2, 5.5)));
        z.setNoAi(true);
        h.getLevel().addFreshEntity(z);
        h.runAfterDelay(2, () -> {
            hurt.setHealth(hurt.getMaxHealth() * 0.7F);
            hurt.hurt(h.getLevel().damageSources().mobAttack(z), 1);
            h.assertTrue(call(mate, "assist") == null, "a call above 30%");
            hurt.invulnerableTime = 0;
            hurt.setHealth(hurt.getMaxHealth() * 0.32F);
            hurt.hurt(h.getLevel().damageSources().mobAttack(z), 2);
            h.assertTrue(call(mate, "assist") == z, "the mate goes for " + call(mate, "assist"));
            for (Entity e : List.of(hurt, mate, z)) e.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** 4 intercepts without a Deflector; spent, they come back one per 30 ticks after 20 ticks of rest. */
    @GameTest(template = "empty", batch = "round111304_numbers", timeoutTicks = 20)
    public static void interceptChargesComeBack(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 2.5));
        h.runAfterDelay(1, () -> {
            h.assertTrue((Integer) call(w, "interceptMax") == 4 && (Integer) call(w, "interceptCharges") == 4, "4 charges");
            try {
                var f = w.getClass().getDeclaredField("interceptCharge");
                f.setAccessible(true);
                f.setFloat(w, 0F);
                var r = w.getClass().getDeclaredField("interceptRest");
                r.setAccessible(true);
                r.setInt(w, 0);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            for (int i = 0; i < 20 + 29; i++) call(w, "tickInterceptCharge");
            h.assertTrue((Integer) call(w, "interceptCharges") == 0, "back too soon");
            for (int i = 0; i < 2; i++) call(w, "tickInterceptCharge");
            h.assertTrue((Integer) call(w, "interceptCharges") == 1, "one back after 50 ticks: " + call(w, "interceptCharges"));
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** Five idle zombies round a Wingman: three turn on it. A repairing suit shows the repair light; the snapshot carries the time. */
    @GameTest(template = "empty", batch = "round111304_aggro", timeoutTicks = 20)
    public static void idleMobsTurnOnAWingman(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        owner.moveTo(h.absoluteVec(new Vec3(0.5, 2, 0.5)));
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.0, 1.5));   // inside the 5 x 4 x 5 arena (barrier walls)
        h.runAfterDelay(1, () -> {
            Zombie[] zs = new Zombie[5];
            for (int i = 0; i < zs.length; i++) {
                zs[i] = EntityType.ZOMBIE.create(h.getLevel());
                zs[i].moveTo(h.absoluteVec(new Vec3(0.5 + i, 2, 3.5)));
                h.getLevel().addFreshEntity(zs[i]);
            }
            call(w, "drawAggro");
            int on = 0;
            for (Zombie z : zs) if (z.getTarget() == w) on++;
            h.assertTrue(on == 3, "zombies on the Wingman: " + on + " (state " + state(w) + ", sight " + zs[0].hasLineOfSight(w) + ")");
            Class<?> rules = Round33GameTests.common("client.armory.ArmoryTableRules");
            h.assertTrue((Integer) call(rules, "status", true, false, false, true) == 4
                && (Integer) call(rules, "status", true, true, false, true) == 2, "the repair light");
            for (Zombie z : zs) z.discard();
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }
}
