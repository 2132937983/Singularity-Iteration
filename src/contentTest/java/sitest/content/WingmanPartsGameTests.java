package sitest.content;

import net.minecraft.world.entity.EquipmentSlot;
import com.miophas.singularity_iteration.common.armory.mind.Logbook;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.WingmanSorties;
import com.miophas.singularity_iteration.common.armory.WingmanRank;
import com.miophas.singularity_iteration.common.armory.WingmanLog;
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
        t.putBoolean("Close", true);
        t.putByte("State", WingmanEntity.RETURNING);
        t.putBoolean("Protected", true);
        t.putBoolean("ShotDown", true);
        t.putBoolean("DeathGuard", true);
        t.putLong("GuardUntil", 777L);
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
        h.assertTrue(w.duty.order() == WingmanOrder.NONE, "it has an order");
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
        h.assertTrue(parts == 19, parts + " parts");   // 0.1.11.425: + the attack slots; 0.1.11.450: + its worn parts, its line, its service
        h.succeed();
    }

    /** 0.1.11.450: the service of a suit is on its chest piece: whoever flies in that suit next has it, and nobody else. */
    @GameTest(template = "empty")
    public static void theServiceGoesWithTheSuit(GameTestHelper h) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE), other = new ItemStack(Items.IRON_CHESTPLATE);
        WingmanEntity a = flying(h), b = wingman(h), c = wingman(h);
        a.setItemSlot(EquipmentSlot.CHEST, chest);
        int number = a.log.number();
        h.assertTrue(number > 0, "a suit that flies has no number");
        a.frame.parts().worn(Frame.Part.LEFT, 0.8);
        a.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        Logbook kept = WingmanLog.read(chest);
        h.assertTrue(kept != null && kept.number() == number, "the chest piece does not have it");
        h.assertTrue(kept.rest() != null && Frame.of(kept.rest().wear()).failed(Frame.Part.LEFT), "it forgot that a part is broken");
        c.setItemSlot(EquipmentSlot.CHEST, other);
        b.setItemSlot(EquipmentSlot.CHEST, chest);
        h.assertTrue(b.log.number() == number && c.log.number() != number, "the wrong suit has it: " + b.log.number() + ", " + c.log.number());
        a.discard();
        h.succeed();
    }

    private static WingmanEntity flying(GameTestHelper h) {
        WingmanEntity w = wingman(h);
        w.setPos(h.absoluteVec(new Vec3(1.5, 3, 1.5)));
        h.assertTrue(h.getLevel().addFreshEntity(w), "it did not get into the world");
        return w;
    }

    /** A change of suits in the air: the new one has its own wear, or none when it never flew, and the old one keeps what it has. */
    @GameTest(template = "empty")
    public static void eachSuitHasItsOwnWear(GameTestHelper h) {
        ItemStack worn = new ItemStack(Items.IRON_CHESTPLATE), fresh = new ItemStack(Items.IRON_CHESTPLATE);
        WingmanEntity w = flying(h);
        w.setItemSlot(EquipmentSlot.CHEST, worn);
        w.frame.parts().worn(Frame.Part.LEFT, 0.8);
        w.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        w.setItemSlot(EquipmentSlot.CHEST, fresh);
        h.assertTrue(w.frame.parts().whole(), "a suit that never flew came with the wear of the one before it");
        w.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        h.assertTrue(Frame.of(WingmanLog.read(worn).rest().wear()).failed(Frame.Part.LEFT) && Frame.of(WingmanLog.read(fresh).rest().wear()).whole(), "the two were mixed up");
        w.discard();
        h.succeed();
    }

    /** One that never got into the world leaves its suit as it was. */
    @GameTest(template = "empty")
    public static void aSuitThatDidNotLeaveIsAsItWas(GameTestHelper h) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        WingmanEntity w = flying(h), never = wingman(h);
        w.setItemSlot(EquipmentSlot.CHEST, chest);
        w.frame.parts().worn(Frame.Part.CORE, 0.6);
        w.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        int before = WingmanLog.read(chest).rest().wear();
        never.setItemSlot(EquipmentSlot.CHEST, chest);
        never.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        h.assertTrue(WingmanLog.read(chest).rest().wear() == before, "it was mended on the way to nowhere");
        w.discard();
        h.succeed();
    }

    /** What a flight did is saved with the Wingman, and one that was out before there were numbers gets one with its kills. */
    @GameTest(template = "empty")
    public static void theServiceIsSavedInFlight(GameTestHelper h) {
        WingmanEntity w = wingman(h);
        w.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        CompoundTag tag = new CompoundTag();
        w.addAdditionalSaveData(tag);
        h.assertTrue(tag.contains("Service"), "not saved");
        WingmanEntity again = wingman(h);
        again.readAdditionalSaveData(tag);
        h.assertTrue(again.log.number() == w.log.number(), "another number after a load");
        tag.remove("Service");
        tag.putInt("CareerKills", 60);
        WingmanEntity old = wingman(h);
        old.readAdditionalSaveData(tag);
        h.assertTrue(old.log.number() > 0 && old.rank() == WingmanRank.of(60), "an older Wingman lost its rank: " + old.rank());
        h.succeed();
    }

    /** An open sortie whose Wingman was looked for in vain frees its row; the Wingman is still no copy when it turns up. */
    @GameTest(template = "empty")
    public static void aLostSortieIsStillItsOwn(GameTestHelper h) {
        WingmanSorties ledger = WingmanSorties.get(h.getLevel().getServer());
        UUID wingman = UUID.randomUUID(), token = ledger.open(wingman);
        ledger.lose(wingman);
        h.assertTrue(ledger.status(token) == WingmanSorties.Status.LOST, "it is " + ledger.status(token));
        WingmanSorties loaded = WingmanSorties.load(ledger.save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(loaded.status(token) == WingmanSorties.Status.LOST, "forgotten over a restart");
        ledger.rebind(token, wingman);
        h.assertTrue(ledger.status(token) == WingmanSorties.Status.OPEN, "found again, it is " + ledger.status(token));
        ledger.close(token);
        h.assertTrue(ledger.status(token) == WingmanSorties.Status.CLOSED, "closed, it is " + ledger.status(token));
        h.succeed();
    }
}
