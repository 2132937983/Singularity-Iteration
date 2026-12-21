package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryRegistry;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.422: the Wingman is an entity and its parts; what each part saves keeps the names of the single class before. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanPartsGameTests {
    private WingmanPartsGameTests() {}

    private static WingmanEntity wingman(GameTestHelper h) { return new WingmanEntity(ArmoryRegistry.WINGMAN.get(), h.getLevel()); }

    /** Every key a Wingman of 0.1.11.421 could write. */
    private static CompoundTag saved(GameTestHelper h) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Owner", new UUID(1, 2));
        t.put("Armory", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, GlobalPos.of(h.getLevel().dimension(), new BlockPos(3, 4, 5))).getOrThrow());
        t.putInt("Set", 2);
        t.putByte("Stance", (byte) 1);
        t.putUUID("Sortie", new UUID(3, 4));
        t.putLong("Reserve", 12_345L);
        t.putByte("Mode", (byte) 1);
        t.putByte("State", WingmanEntity.RETURNING);
        t.putBoolean("Protected", true);
        t.putBoolean("ShotDown", true);
        t.putBoolean("DeathGuard", true);
        t.putLong("GuardUntil", 777L);
        t.putBoolean("Individual", true);
        t.putBoolean("HoldFire", true);
        t.putInt("CareerKills", 41);
        t.putInt("Kills", 3);
        t.putInt("FallBack", 40);
        t.putInt("CleanSlate", 25);
        t.putByte("RoleLock", (byte) 1);
        ListTag out = new ListTag(), in = new ListTag();
        for (int i = 0; i < ArmoryPiece.VALUES.length; i++) {
            out.add(i == 0 ? new ItemStack(Items.IRON_HELMET).save(h.getLevel().registryAccess()) : new CompoundTag());
            in.add(i == 1 ? new ItemStack(Items.DIAMOND_CHESTPLATE).save(h.getLevel().registryAccess()) : new CompoundTag());
        }
        t.put("SwapOut", out);
        t.put("SwapIn", in);
        t.putByte("Order", (byte) WingmanOrder.HOLD.ordinal());
        t.putDouble("OrderX", 1.5);
        t.putDouble("OrderY", 2.5);
        t.putDouble("OrderZ", 3.5);
        return t;
    }

    @GameTest(template = "empty")
    public static void everySavedKeySurvives(GameTestHelper h) {
        CompoundTag before = saved(h), after = new CompoundTag();
        WingmanEntity w = wingman(h);
        w.readAdditionalSaveData(before.copy());
        w.addAdditionalSaveData(after);
        for (String key : before.getAllKeys())
            h.assertTrue(before.get(key).equals(after.get(key)), key + ": " + before.get(key) + " became " + after.get(key));
        h.assertTrue(w.duty.order() == WingmanOrder.HOLD && new Vec3(1.5, 2.5, 3.5).equals(w.duty.orderPos()), "the order is " + w.duty.order());
        h.succeed();
    }

    /** A save without the optional keys gives a plain Wingman, and a plain one writes none of them. */
    @GameTest(template = "empty")
    public static void aPlainWingmanWritesNoOptionalKeys(GameTestHelper h) {
        CompoundTag tag = new CompoundTag();
        WingmanEntity w = wingman(h);
        w.readAdditionalSaveData(tag);
        w.addAdditionalSaveData(tag);
        for (String key : new String[]{"Owner", "Armory", "Sortie", "Stance", "HoldFire", "CareerKills", "Kills", "FallBack", "CleanSlate", "RoleLock",
                "SwapOut", "SwapIn", "Order", "OrderX"}) h.assertFalse(tag.contains(key), "it writes " + key);
        h.assertTrue(w.duty.order() == WingmanOrder.NONE && !w.duty.individual(), "it has an order");
        h.succeed();
    }

    /** Each Wingman has its own parts, and no part keeps state for all of them (a client hook aside). */
    @GameTest(template = "empty")
    public static void partsBelongToOneWingman(GameTestHelper h) throws IllegalAccessException {
        WingmanEntity a = wingman(h), b = wingman(h);
        int parts = 0;
        for (Field f : WingmanEntity.class.getFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !f.getType().getPackageName().equals(WingmanEntity.class.getPackageName())) continue;
            parts++;
            h.assertTrue(f.get(a) != null && f.get(a) != f.get(b), f.getName() + " is shared");
            for (Field s : f.getType().getDeclaredFields())
                h.assertTrue(!Modifier.isStatic(s.getModifiers()) || Modifier.isFinal(s.getModifiers())
                    || s.getType() == BooleanSupplier.class, s + " is one for all Wingmen");
        }
        h.assertTrue(parts == 16, parts + " parts");   // 0.1.11.425: + the attack slots
        h.succeed();
    }
}
