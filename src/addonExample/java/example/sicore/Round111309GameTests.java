package example.sicore;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;

/**
 * 0.1.11.309 (wingman audit batch 3, UI): a shot-down Wingman stays in its owner's squad view as a repair card until the
 * repair ends; an unloaded Wingman is listed on the console with its dimension and last place. The common classes are
 * reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111309GameTests {
    private Round111309GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static int slot(int set) {
        return (Integer) call(Round33GameTests.common("armory.mio_icif_armory"), "slotOf", set, Round1102GameTests.constant("armory.ArmoryPiece", "HEAD"));
    }

    @SuppressWarnings("unchecked")
    private static List<Entity> wingmen(ServerPlayer owner) {
        return (List<Entity>) call(Round33GameTests.common("armory.WingmanService"), "of", owner);
    }

    /** U4: after the crash the owner's squad view has a repair card for the suit, with about 120 seconds left. */
    @GameTest(template = "empty", batch = "round111309_down", timeoutTicks = 140)
    public static void shotDownStaysInTheSquad(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        BlockEntity armory = h.getBlockEntity(ARMORY);
        ((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(500_000);
        call(armory, "tryBind", owner);
        call(call(armory, "getItemHandler"), "setStackInSlot", slot(0), new ItemStack(Items.IRON_HELMET));
        call(Round33GameTests.common("armory.WingmanService"), "deploy", owner, armory, 0, Round1102GameTests.constant("armory.WingmanMode", "ESCORT"));
        h.assertTrue(wingmen(owner).size() == 1, "not deployed");
        Entity w = wingmen(owner).get(0);
        h.runAfterDelay(2, () -> w.hurt(h.getLevel().damageSources().generic(), 1000));
        h.runAfterDelay(95, () -> {
            h.assertTrue(w.isRemoved(), "it has not crashed");
            List<?> down = (List<?>) call(Round33GameTests.common("armory.WingmanCommands"), "down", owner, List.of());
            h.assertTrue(down.size() == 1, "repair cards: " + down.size());
            long left = ((Long) call(down.get(0), "until")) - h.getLevel().getServer().overworld().getGameTime();
            h.assertTrue(left > 2000 && left <= 2400, "repair left " + left);
            Round33GameTests.remove(owner);
            h.setBlock(ARMORY, Blocks.AIR);
            h.succeed();
        });
    }

    /** U5: an unloaded Wingman on the roster is listed for the console, with its dimension and block. */
    @GameTest(template = "empty", batch = "round111309_unloaded", timeoutTicks = 20)
    public static void unloadedWingmanIsListed(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Class<?> rosterClass = Round33GameTests.common("armory.WingmanRoster");
        Object roster = call(rosterClass, "get", h.getLevel().getServer());
        java.util.UUID id = java.util.UUID.randomUUID();
        try {
            Class<?> entry = Round33GameTests.common("armory.WingmanRoster$Entry");
            Object e = entry.getDeclaredConstructors()[0].newInstance(id, owner.getUUID(), Level.OVERWORLD, new Vec3(120.5, 64, -30.5), 2);
            call(roster, "put", e);
            List<?> views = (List<?>) call(Round33GameTests.common("armory.WingmanService"), "views", owner);
            h.assertTrue(views.size() == 1, "views: " + views.size());
            Object v = views.get(0);
            h.assertTrue((Boolean) call(v, "unloaded"), "not unloaded");
            h.assertTrue("minecraft:overworld 120 64 -31".equals(call(v, "where")), "where: " + call(v, "where"));
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("roster entry", ex);
        } finally {
            call(roster, "remove", id);
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
