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
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;

/**
 * 0.1.11.307 (wingman audit batch 1, safety and gear): a Wingman's arrow or blast spares its owner and villagers but not a
 * zombie; with pvp off another player cannot hurt a Wingman; the repair after a shoot-down goes with the gear to another
 * row; a suit already out cannot be deployed again. The common classes are reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111307GameTests {
    private Round111307GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);
    private static final String SERVICE = "armory.WingmanService";

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static String key(Object message) {
        return ((Component) message).getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(message);
    }

    private static Object piece(String name) { return Round1102GameTests.constant("armory.ArmoryPiece", name); }

    private static int slot(int set) { return (Integer) call(Round33GameTests.common("armory.mio_icif_armory"), "slotOf", set, piece("HEAD")); }

    private static BlockEntity armory(GameTestHelper h, ServerPlayer owner) {
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        BlockEntity armory = h.getBlockEntity(ARMORY);
        ((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(500_000);
        call(armory, "tryBind", owner);
        call(call(armory, "getItemHandler"), "setStackInSlot", slot(0), new ItemStack(Items.IRON_HELMET));
        return armory;
    }

    private static Object deploy(ServerPlayer owner, BlockEntity armory, int set) {
        return call(Round33GameTests.common(SERVICE), "deploy", owner, armory, set, Round1102GameTests.constant("armory.WingmanMode", "ESCORT"));
    }

    @SuppressWarnings("unchecked")
    private static List<Entity> wingmen(ServerPlayer owner) {
        return (List<Entity>) call(Round33GameTests.common(SERVICE), "of", owner);
    }

    /** S1, S2: a Wingman's arrow and its blast do nothing to its owner or a villager; the same arrow hurts a zombie. */
    @GameTest(template = "empty", batch = "round111307_friendly", timeoutTicks = 20)
    public static void wingmanShotsSpareTheOwner(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        owner.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        Villager villager = h.spawn(EntityType.VILLAGER, new Vec3(1.5, 2, 3.5));
        Zombie zombie = h.spawn(EntityType.ZOMBIE, new Vec3(3.5, 2, 1.5));
        zombie.setNoAi(true);
        villager.setNoAi(true);
        h.runAfterDelay(2, () -> {
            Arrow arrow = EntityType.ARROW.create(h.getLevel());
            var shot = h.getLevel().damageSources().mobProjectile(arrow, w);
            var blast = h.getLevel().damageSources().explosion(w, w);
            float o = owner.getHealth(), v = villager.getHealth(), z = zombie.getHealth();
            owner.hurt(shot, 6);
            owner.invulnerableTime = 0;
            owner.hurt(blast, 6);
            villager.hurt(shot, 6);
            zombie.hurt(shot, 6);
            h.assertTrue(owner.getHealth() == o, "the owner took " + (o - owner.getHealth()));
            h.assertTrue(villager.getHealth() == v, "the villager took " + (v - villager.getHealth()));
            h.assertTrue(zombie.getHealth() < z, "the zombie took nothing");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** S8 (decision one): with pvp off another player's blow does nothing to a Wingman; with pvp on it does. */
    @GameTest(template = "empty", batch = "round111307_pvp", timeoutTicks = 20)
    public static void pvpOffProtectsWingmen(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        ServerPlayer other = Round33GameTests.survivalPlayer(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2.5, 2.5));
        var server = h.getLevel().getServer();
        boolean was = server.isPvpAllowed();
        h.runAfterDelay(2, () -> {
            try {
                server.setPvpAllowed(false);
                float before = w.getHealth();
                w.hurt(h.getLevel().damageSources().playerAttack(other), 4);
                h.assertTrue(w.getHealth() == before, "pvp off: took " + (before - w.getHealth()));
                server.setPvpAllowed(true);
                w.invulnerableTime = 0;
                w.hurt(h.getLevel().damageSources().playerAttack(other), 4);
                h.assertTrue(w.getHealth() < before, "pvp on: took nothing");
            } finally {
                server.setPvpAllowed(was);
            }
            w.discard();
            Round33GameTests.remove(owner);
            Round33GameTests.remove(other);
            h.succeed();
        });
    }

    /** S5 (decision three): after a shoot-down the helmet carries its repair; moved to suit 1 it still cannot fly. */
    @GameTest(template = "empty", batch = "round111307_repair", timeoutTicks = 140)
    public static void repairGoesWithTheGear(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        BlockEntity armory = armory(h, owner);
        Object result = deploy(owner, armory, 0);
        h.assertTrue(wingmen(owner).size() == 1, "deploy: " + key(result));
        Entity w = wingmen(owner).get(0);
        h.runAfterDelay(2, () -> w.hurt(h.getLevel().damageSources().generic(), 1000));
        h.runAfterDelay(95, () -> {
            h.assertTrue(w.isRemoved(), "it has not crashed");
            Object handler = call(armory, "getItemHandler");
            ItemStack helmet = (ItemStack) call(handler, "extractItem", slot(0), 1, false);
            long now = h.getLevel().getGameTime();
            int left = (Integer) call(Round33GameTests.common("armory.WingmanRepair"), "left", helmet, now);
            h.assertTrue(helmet.is(Items.IRON_HELMET) && left > 2200, "the helmet carries " + left + " ticks: " + helmet);
            call(handler, "setStackInSlot", slot(1), helmet);
            Object again = deploy(owner, armory, 1);
            h.assertTrue("message.mio_icif.wingman.repairing".equals(key(again)) && wingmen(owner).isEmpty(), "moved suit deployed: " + key(again));
            Round33GameTests.remove(owner);
            h.setBlock(ARMORY, Blocks.AIR);
            h.succeed();
        });
    }

    /** S6, U12: a suit that flies already is refused with its own message (it was "no armour"). */
    @GameTest(template = "empty", batch = "round111307_twice", timeoutTicks = 20)
    public static void suitOutCannotLeaveTwice(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        BlockEntity armory = armory(h, owner);
        Object first = deploy(owner, armory, 0);
        h.assertTrue(wingmen(owner).size() == 1, "deploy: " + key(first));
        call(call(armory, "getItemHandler"), "setStackInSlot", slot(0), new ItemStack(Items.IRON_HELMET));
        Object again = deploy(owner, armory, 0);
        h.assertTrue("message.mio_icif.wingman.already_out".equals(key(again)) && wingmen(owner).size() == 1, "second deploy: " + key(again));
        for (Entity e : wingmen(owner)) e.discard();
        Round33GameTests.remove(owner);
        h.setBlock(ARMORY, Blocks.AIR);
        h.succeed();
    }
}
