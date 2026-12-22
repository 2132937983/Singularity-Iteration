package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.batbox.StorageCoreBlockEntity;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_replicator_elc;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.api.item.IElectricArmorItem;
import com.miophas.singularity_iteration.core.runtime.energy.DirectItemCharging;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.440: every block of the mod that is a {@link Container} behaves as a vanilla chest does for the code of other mods:
 * a slot that does not exist is empty and takes nothing, nothing is lost or made, every change is saved, a stack is cut to
 * what its item allows, and the reach of the player decides who may use it. The methods were written out in 18 classes with
 * small differences.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ContainerContractGameTests {
    private ContainerContractGameTests() {}

    private interface Check { void run(Container c, Consumer<String> wrong); }

    /** Runs {@code check} on each container block of the mod, one after the other at the same place. */
    private static void each(GameTestHelper h, int atLeast, Check check) {
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        List<String> wrong = new ArrayList<>();
        int seen = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("mio_icif") || !(block instanceof EntityBlock)) continue;
            h.getLevel().setBlock(at, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (h.getLevel().getBlockEntity(at) instanceof Container c && c.getContainerSize() > 0) {
                seen++;
                try {
                    check.run(c, text -> wrong.add(id.getPath() + ": " + text));
                } catch (RuntimeException e) {
                    wrong.add(id.getPath() + " threw " + e);
                }
                c.clearContent();
            }
            h.getLevel().setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        h.assertTrue(seen >= atLeast, "only " + seen + " containers");
        h.assertTrue(wrong.isEmpty(), wrong.size() + " of " + seen + ": " + wrong);
        h.succeed();
    }

    private static boolean saved(Container c, Runnable change) {
        var be = (BlockEntity) c;
        var chunk = be.getLevel().getChunkAt(be.getBlockPos());
        chunk.setUnsaved(false);
        change.run();
        return chunk.isUnsaved();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aSlotThatDoesNotExistIsEmpty(GameTestHelper h) {
        each(h, 60, (c, wrong) -> {
            for (int slot : new int[] {-1, c.getContainerSize(), 9999}) {
                try {
                    c.setItem(slot, new ItemStack(Items.STONE, 5));
                    if (!c.getItem(slot).isEmpty() || !c.removeItem(slot, 1).isEmpty() || !c.removeItemNoUpdate(slot).isEmpty()) wrong.accept("slot " + slot + " gives an item");
                } catch (RuntimeException e) {
                    wrong.accept("slot " + slot + " threw " + e.getClass().getSimpleName());
                }
            }
            if (!c.isEmpty()) wrong.accept("an item went somewhere");
        });
    }

    /** In and out of every slot: the counts add up and each change is saved. A slot under a lock refuses all of it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void whatGoesInComesOutAndIsSaved(GameTestHelper h) {
        each(h, 60, (c, wrong) -> {
            for (int i = 0; i < c.getContainerSize(); i++) {
                int slot = i;
                boolean put = saved(c, () -> c.setItem(slot, new ItemStack(Items.STONE, 5)));
                if (c.getItem(slot).isEmpty()) {
                    if (!c.removeItem(slot, 5).isEmpty() || !c.removeItemNoUpdate(slot).isEmpty()) wrong.accept("slot " + slot + " made an item");
                    continue;
                }
                int held = c.getItem(slot).getCount(), some = held > 1 ? 2 : 1;   // a reactor takes one item in a slot
                if (held != Math.min(5, c.getMaxStackSize())) wrong.accept("slot " + slot + " took " + held);
                ItemStack[] out = new ItemStack[4];
                boolean part = saved(c, () -> out[0] = c.removeItem(slot, some));
                int left = c.getItem(slot).getCount();
                out[1] = c.removeItem(slot, 0);
                boolean rest = saved(c, () -> out[2] = c.removeItem(slot, 64)) || left == 0;
                c.setItem(slot, new ItemStack(Items.STONE, 7));
                int again = c.getItem(slot).getCount();
                boolean all = saved(c, () -> out[3] = c.removeItemNoUpdate(slot));
                if (out[0].getCount() != some || left != held - some || !out[1].isEmpty() || out[2].getCount() != left || out[3].getCount() != again || !c.getItem(slot).isEmpty())
                    wrong.accept("slot " + slot + " counts " + out[0] + ", " + left + ", " + out[1] + ", " + out[2] + ", " + out[3]);
                if (!put || !part || !rest || !all) wrong.accept("slot " + slot + " not saved: put " + put + ", part " + part + ", rest " + rest + ", all " + all);
            }
            c.setItem(0, new ItemStack(Items.STONE, 5));
            if (!c.getItem(0).isEmpty() && (!saved(c, c::clearContent) || !c.isEmpty())) wrong.accept("not cleared");
        });
    }

    /** As in a chest: 16 ender pearls, 64 stones. Too many could not be saved (a stack holds at most 99). */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aStackIsCutToWhatItsItemAllows(GameTestHelper h) {
        each(h, 60, (c, wrong) -> {
            for (int i = 0; i < c.getContainerSize(); i++) for (var item : List.of(Items.ENDER_PEARL, Items.STONE)) {
                c.setItem(i, new ItemStack(item, 120));
                int count = c.getItem(i).getCount();
                if (count > 0 && count != c.getMaxStackSize(new ItemStack(item))) { wrong.accept("slot " + i + " holds " + count + " " + item); break; }
                c.setItem(i, ItemStack.EMPTY);
            }
        });
    }

    /** The reach of the player decides, as for a chest: a longer arm (another mod) opens the machine from farther away. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void theReachOfThePlayerCounts(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        each(h, 60, (c, wrong) -> {
            var at = ((BlockEntity) c).getBlockPos().getCenter();
            var reach = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
            reach.setBaseValue(4.5);
            player.setPos(at.add(3, 0, 0));
            boolean near = c.stillValid(player);
            player.setPos(at.add(14, 0, 0));
            boolean far = c.stillValid(player);
            reach.setBaseValue(12);
            boolean longArm = c.stillValid(player);
            if (!near || far || !longArm) wrong.accept("near " + near + ", far " + far + ", long arm " + longArm);
        });
    }

    /** A coin stack goes past the 99 of the item: a storage box gives all of it at once. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aLargeCoinStackLeavesTheBoxWhole(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, mio_icif_blocks.STORAGE_BOX_IRON.get());
        Container box = (Container) h.getBlockEntity(at);
        box.setItem(0, new ItemStack(mio_icif_normal.COIN.get(), 5000));
        ItemStack part = box.removeItem(0, 1200);
        ItemStack rest = box.removeItemNoUpdate(0);
        h.assertTrue(part.getCount() == 1200 && rest.getCount() == 3800 && box.isEmpty(), "took " + part + " and " + rest);
        h.succeed();
    }

    /** A Replicator that holds a paid copy gives nothing out and takes nothing in, whatever way another mod tries. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aLockedReplicatorStaysAsItIs(GameTestHelper h) throws ReflectiveOperationException {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_replicator_elc")));
        var replicator = (mio_icif_replicator_elc) h.getBlockEntity(at);
        int slot = mio_icif_replicator_elc.UPGRADE_SLOT_START;
        var upgrade = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && replicator.containerItems().isItemValid(slot, new ItemStack(item, 10))).findFirst().orElseThrow();
        replicator.setItem(slot, new ItemStack(upgrade, 10));
        h.assertTrue(replicator.getItem(slot).getCount() == 10, "the upgrade slot took " + replicator.getItem(slot));
        var held = mio_icif_replicator_elc.class.getDeclaredField("held");
        held.setAccessible(true);
        held.set(replicator, new CompoundTag());
        ItemStack out = replicator.removeItem(slot, 3), all = replicator.removeItemNoUpdate(slot);
        replicator.setItem(slot, ItemStack.EMPTY);
        replicator.clearContent();
        h.assertTrue(out.isEmpty() && all.isEmpty() && replicator.getItem(slot).getCount() == 10,
            "locked, but gave " + out + " and " + all + ", left " + replicator.getItem(slot));
        held.set(replicator, null);
        h.assertTrue(replicator.removeItem(slot, 3).getCount() == 3 && replicator.getItem(slot).getCount() == 7, "free again, left " + replicator.getItem(slot));
        replicator.clearContent();
        h.succeed();
    }

    /** The cores of the GESU and the TESU charge one item and empty the other, and what one gains the other loses. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void bothStorageCoresChargeAndEmptyItems(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        for (String id : List.of("wiring/block_gesu_core", "wiring/block_tesu_controller")) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id));
            h.setBlock(at, block);
            var core = (StorageCoreBlockEntity) h.getBlockEntity(at);
            var storage = core.getEnergyStorageInternal();
            storage.setEnergy(1_000_000);
            core.setItem(StorageCoreBlockEntity.DISCHARGE_SLOT, new ItemStack(Items.REDSTONE, 2));
            core.tickItems();
            long gained = storage.getAmount() - 1_000_000;
            h.assertTrue(gained > 0 && core.getItem(StorageCoreBlockEntity.DISCHARGE_SLOT).getCount() == 1, id + " gained " + gained);
            core.clearContent();
            ItemStack battery = new ItemStack(BuiltInRegistries.ITEM.stream().filter(item -> item instanceof IBatteryItem b && !(item instanceof IElectricArmorItem)
                && b.getEnergy(new ItemStack(item)) == 0 && DirectItemCharging.canCharge(new ItemStack(item))).findFirst().orElseThrow());
            core.setItem(StorageCoreBlockEntity.CHARGE_SLOT, battery);
            long before = storage.getAmount();
            core.tickItems();
            ItemStack charged = core.getItem(StorageCoreBlockEntity.CHARGE_SLOT);
            long stored = ((IBatteryItem) charged.getItem()).getEnergy(charged);
            h.assertTrue(stored > 0 && stored == before - storage.getAmount(), id + " gave " + (before - storage.getAmount()) + ", the battery has " + stored);
            core.clearContent();
            h.setBlock(at, Blocks.AIR);
        }
        h.succeed();
    }
}
