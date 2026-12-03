package example.sicore;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;

/**
 * 0.1.11.310 (wingman audit batch 4, command): a paired Armory remote gives the basic orders and not the relay's; retreat,
 * cease fire and the role the owner sets; deploying from the remote's Armory. The common classes are reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111310GameTests {
    private Round111310GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);
    private static final String COMMANDS = "armory.WingmanCommands";

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static byte action(String name) {
        try {
            return Round33GameTests.common(COMMANDS).getField(name).getByte(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static void order(ServerPlayer p, String action, int arg) {
        Round1102GameTests.handle(p, Round1102GameTests.command(action(action), all(), (byte) arg, Vec3.ZERO, -1));
    }

    private static UUID all() { return new UUID(0L, 0L); }

    private static ItemStack remote(GameTestHelper h) {
        ItemStack remote = ArmoryServiceGameTests.si("normal/item_armory_remote");
        @SuppressWarnings("unchecked")
        var type = (net.minecraft.core.component.DataComponentType<GlobalPos>)
            BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armory_target"));
        remote.set(type, GlobalPos.of(h.getLevel().dimension(), h.absolutePos(ARMORY)));
        return remote;
    }

    @SuppressWarnings("unchecked")
    private static List<Entity> wingmen(ServerPlayer owner) {
        return (List<Entity>) call(Round33GameTests.common("armory.WingmanService"), "of", owner);
    }

    /** P1 (D4): with a paired remote only, retreat and cease fire are taken; area suppression needs the relay. */
    @GameTest(template = "empty", batch = "round111310_remote", timeoutTicks = 20)
    public static void remoteGivesBasicOrders(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Class<?> commands = Round33GameTests.common(COMMANDS);
        h.assertTrue((Integer) call(commands, "link", owner) == 0, "a link without a remote");
        owner.getInventory().add(remote(h));
        h.assertTrue((Integer) call(commands, "link", owner) == 1, "the remote is no basic link");
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        h.runAfterDelay(1, () -> {
            order(owner, "A_SUPPRESS", 0);
            h.assertTrue("NONE".equals(Round1102GameTests.order(w)), "suppression without the relay: " + Round1102GameTests.order(w));
            order(owner, "A_HOLD", 1);
            h.assertTrue("HOLD".equals(Round1102GameTests.order(w)), "hold in place: " + Round1102GameTests.order(w));
            order(owner, "A_RETREAT", 0);
            h.assertTrue((Boolean) call(w, "retreating"), "no retreat");
            h.assertTrue("NONE".equals(Round1102GameTests.order(w)), "the retreat kept the order");
            order(owner, "A_CEASE", 1);
            h.assertTrue((Boolean) call(w, "holdFire"), "no cease fire");
            CompoundTag tag = new CompoundTag();
            w.addAdditionalSaveData(tag);
            h.assertTrue(tag.getBoolean("HoldFire"), "cease fire is not saved");
            order(owner, "A_CEASE", 0);
            h.assertTrue(!(Boolean) call(w, "holdFire"), "still holding fire");
            order(owner, "A_FORM_UP", 0);
            h.assertTrue(!(Boolean) call(w, "retreating"), "forming up kept the retreat");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** P3 (D5): the role steps through the roles of the weapon; a role that does not fit the weapon is not kept. */
    @GameTest(template = "empty", batch = "round111310_role", timeoutTicks = 20)
    public static void roleLockFollowsTheWeapon(GameTestHelper h) {
        ServerPlayer owner = Round1102GameTests.commander(h);
        Mob w = (Mob) Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        h.runAfterDelay(1, () -> {
            Object first = call(w, "cycleRoleLock");
            h.assertTrue(first != null && "VANGUARD".equals(((Enum<?>) first).name()), "melee first role: " + first);
            h.assertTrue("VANGUARD".equals(((Enum<?>) call(w, "role")).name()), "the set role is not used: " + call(w, "role"));
            Object second = call(w, "cycleRoleLock");
            h.assertTrue("FLANKER".equals(((Enum<?>) second).name()), "melee second role: " + second);
            call(w, "setRoleLock", Round1102GameTests.constant("armory.WingmanRole", "SUPPRESSOR"));
            h.assertTrue(call(w, "lockedRole") == null, "a melee suppressor");
            w.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            h.assertTrue(call(w, "lockedRole") != null, "a bow is no suppressor");
            order(owner, "A_ROLE", -1);
            h.assertTrue(call(w, "roleLock") == null, "all automatic kept the role");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    /** P2: "deploy all" from the remote sends every suit of the paired Armory that can fly; a second call finds none. */
    @GameTest(template = "empty", batch = "round111310_deploy", timeoutTicks = 30)
    public static void deployFromTheRemote(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        BlockEntity armory = h.getBlockEntity(ARMORY);
        ((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(500_000);
        call(armory, "tryBind", owner);
        Class<?> armoryClass = Round33GameTests.common("armory.mio_icif_armory");
        Object head = Round1102GameTests.constant("armory.ArmoryPiece", "HEAD");
        for (int set = 0; set < 2; set++) {
            int slot = (Integer) call(armoryClass, "slotOf", set, head);
            call(call(armory, "getItemHandler"), "setStackInSlot", slot, new ItemStack(Items.IRON_HELMET));
        }
        owner.getInventory().add(remote(h));
        order(owner, "A_DEPLOY", 0);
        h.assertTrue(wingmen(owner).size() == 1, "send one: " + wingmen(owner).size());
        order(owner, "A_DEPLOY", 1);
        h.assertTrue(wingmen(owner).size() == 2, "deploy all: " + wingmen(owner).size());
        order(owner, "A_DEPLOY", 1);
        h.assertTrue(wingmen(owner).size() == 2, "a suit flew twice");
        h.runAfterDelay(2, () -> {
            for (Entity w : wingmen(owner)) w.discard();
            Round33GameTests.remove(owner);
            h.setBlock(ARMORY, Blocks.AIR);
            h.succeed();
        });
    }
}
