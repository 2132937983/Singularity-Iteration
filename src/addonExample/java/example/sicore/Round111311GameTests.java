package example.sicore;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;

/**
 * 0.1.11.311 (wingman audit batch 5, the big moments): the squad finisher (its styles, the release and the cooldown), the
 * reinforcement switch, the marks of the owner's shockwave and the bosses. The common classes are reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111311GameTests {
    private Round111311GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);
    private static final String FINISHER = "armory.WingmanFinisher";

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object state(ServerPlayer p) {
        try {
            Object type = ((Supplier<?>) Round33GameTests.common("suit.SuitRegistry").getField("WINGMAN_COMMAND").get(null)).get();
            return p.getData((AttachmentType) type);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("state", e);
        }
    }

    private static Object field(Object o, String name) {
        try {
            var f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static void set(Object o, String name, Object value) {
        try {
            var f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            f.set(o, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Enum<?> style(String name) {
        return Enum.valueOf((Class) Round33GameTests.common(FINISHER + "$Style"), name);
    }

    /** P8: the style picked is one that fits and never the last one when another fits; alone, the sync dive. */
    @GameTest(template = "empty", batch = "round111311_pick", timeoutTicks = 20)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void finisherNeverRepeats(GameTestHelper h) {
        Class<?> finisher = Round33GameTests.common(FINISHER);
        EnumSet all = EnumSet.allOf((Class) Round33GameTests.common(FINISHER + "$Style"));
        int sync = style("SYNC").ordinal();
        for (int roll = 0; roll < 64; roll++) {
            Enum<?> s = (Enum<?>) call(finisher, "pick", all, sync, roll);
            h.assertTrue(s.ordinal() != sync, "the same style twice: " + s);
        }
        EnumSet one = EnumSet.noneOf((Class) Round33GameTests.common(FINISHER + "$Style"));
        one.add(style("SYNC"));
        h.assertTrue(call(finisher, "pick", one, sync, 5) == style("SYNC"), "the only style is not taken");
        h.succeed();
    }

    /** P8: a full charge is released by the order: the target is hit, the charge is spent, a second release waits. */
    @GameTest(template = "empty", batch = "round111311_release", timeoutTicks = 60)
    public static void finisherReleases(GameTestHelper h) {
        ServerPlayer owner = Round1102GameTests.commander(h);
        Entity a = Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        Entity b = Round1102GameTests.wingman(h, owner, new Vec3(5.5, 2.5, 3.5));
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(h.absoluteVec(new Vec3(4.5, 2, 6.5)));
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        h.getLevel().addFreshEntity(zombie);
        Object st = state(owner);
        set(st, "finisherCharge", 100F);
        h.runAfterDelay(1, () -> {
            h.assertTrue((Boolean) call(Round33GameTests.common(FINISHER), "ready", owner), "not ready at full charge");
            Round1102GameTests.handle(owner, Round1102GameTests.command(action("A_FINISHER"), new UUID(0, 0), (byte) 0, Vec3.ZERO, -1));
            h.assertTrue((Float) field(st, "finisherCharge") == 0F, "the charge is not spent");
            h.assertTrue((Boolean) call(Round33GameTests.common(FINISHER), "running", owner), "no finisher running");
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(!zombie.isAlive() || zombie.getHealth() < zombie.getMaxHealth(), "the target was not hit");
            set(st, "finisherCharge", 100F);
            h.assertTrue(!(Boolean) call(Round33GameTests.common(FINISHER), "ready", owner), "no cooldown");
            a.discard();
            b.discard();
            zombie.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }

    private static byte action(String name) {
        try {
            return Round33GameTests.common("armory.WingmanCommands").getField(name).getByte(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    /** P5: a suit with its switch on flies in for a shot-down Wingman; the switch is the owner's and is saved. */
    @GameTest(template = "empty", batch = "round111311_reinforce", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void reinforcementFliesIn(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        BlockEntity armory = h.getBlockEntity(ARMORY);
        ((AbstractEnergyBlockEntity) armory).getEnergyStorageInternal().setEnergy(500_000);
        call(armory, "tryBind", owner);
        Class<?> armoryClass = Round33GameTests.common("armory.mio_icif_armory");
        int slot = (Integer) call(armoryClass, "slotOf", 1, Round1102GameTests.constant("armory.ArmoryPiece", "HEAD"));
        call(call(armory, "getItemHandler"), "setStackInSlot", slot, new ItemStack(Items.IRON_HELMET));
        GlobalPos pos = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(ARMORY));
        Class<?> reinforce = Round33GameTests.common("armory.WingmanReinforce");
        h.assertTrue(!(Boolean) call(reinforce, "reinforce", owner, pos), "a suit flew without its switch");
        h.assertTrue((Boolean) call(armory, "toggleReinforce", owner, 1), "the owner cannot set the switch");
        h.assertTrue((Boolean) call(armory, "reinforce", 1), "the switch is off");
        net.minecraft.nbt.CompoundTag tag = armory.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(tag.getInt("ArmoryReinforce") == 2, "the switch is not saved: " + tag.getInt("ArmoryReinforce"));
        h.assertTrue((Boolean) call(reinforce, "reinforce", owner, pos), "no reinforcement");
        List<Entity> flying = (List<Entity>) call(Round33GameTests.common("armory.WingmanService"), "of", owner);
        h.assertTrue(flying.size() == 1 && (Integer) call(flying.get(0), "set") == 1, "the wrong suit flew");
        h.runAfterDelay(2, () -> {
            for (Entity w : flying) w.discard();
            Round33GameTests.remove(owner);
            h.setBlock(ARMORY, Blocks.AIR);
            h.succeed();
        });
    }

    /** P9, P11: a shockwave mark makes the mob the owner's target; the Wither is a boss, the Warden is not. */
    @GameTest(template = "empty", batch = "round111311_marks", timeoutTicks = 20)
    public static void marksAndBosses(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(h.absoluteVec(new Vec3(4.5, 2, 4.5)));
        zombie.setNoAi(true);
        h.getLevel().addFreshEntity(zombie);
        Class<?> linkage = Round33GameTests.common("armory.WingmanLinkage");
        h.assertTrue(!(Boolean) call(linkage, "marked", zombie), "marked before the shockwave");
        call(linkage, "mark", owner, zombie);
        h.assertTrue((Boolean) call(linkage, "marked", zombie), "not marked");
        h.assertTrue(call(linkage, "focus", owner, 28.0) == zombie, "the mark is not the owner's target");
        Class<?> boss = Round33GameTests.common("armory.WingmanBoss");
        LivingEntity wither = EntityType.WITHER.create(h.getLevel());
        Mob warden = EntityType.WARDEN.create(h.getLevel());
        h.assertTrue((Boolean) call(boss, "isBoss", wither), "the Wither is no boss");
        h.assertTrue(!(Boolean) call(boss, "isBoss", warden), "the Warden is a boss");
        h.assertTrue(!(Boolean) call(boss, "isBoss", zombie), "a zombie is a boss");
        zombie.discard();
        Round33GameTests.remove(owner);
        h.succeed();
    }
}
