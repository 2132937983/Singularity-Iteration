package example.sicore;

import com.miophas.singularity_iteration.core.prefab.blockentity.LitLamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * 0.1.11.362 (structure review, group 3, batch 3): one removal hook for the machine blocks, one output slot class, one
 * lamp. Four blocks lost their items when broken; the heat machines' lamps flickered with their work.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111362GameTests {
    private Round111362GameTests() {}

    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private static BlockEntity place(GameTestHelper h, String path) {
        h.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", path)));
        return h.getBlockEntity(AT);
    }

    /** Puts a diamond in slot 0 of the block's inventory, breaks the block, and counts the diamonds that fell out. */
    private static int diamondsAfterBreaking(GameTestHelper h, String path) {
        BlockEntity be = place(h, path);
        var handler = (IItemHandlerModifiable) Round33GameTests.call(be, "getItemHandler");
        handler.setStackInSlot(0, new ItemStack(Items.DIAMOND));
        h.getLevel().destroyBlock(h.absolutePos(AT), false);
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(AT)).inflate(3)))
            if (e.getItem().is(Items.DIAMOND)) n += e.getItem().getCount();
        return n;
    }

    private static void spillsOnce(GameTestHelper h, String path) {
        int n = diamondsAfterBreaking(h, path);
        if (n != 1) h.fail(path + " dropped " + n + " diamonds, not 1");
        else h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aBrokenStirlingKineticGeneratorSpillsItsSlots(GameTestHelper h) {
        spillsOnce(h, "kugenerator/block_stirling_kinetic_generator");
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aBrokenSolarDistillerSpillsItsSlots(GameTestHelper h) {
        spillsOnce(h, "producer/block_solar_distiller");
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aBrokenDropGeneratorSpillsItsAsh(GameTestHelper h) {
        spillsOnce(h, "generator/block_drop_generator");
    }

    /** A machine whose own removal hook was dropped for the shared one: still one copy. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aBrokenMaceratorStillSpillsOnce(GameTestHelper h) {
        spillsOnce(h, "producer/block_powder_elc");
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theLampStaysOnThroughAShortPause(GameTestHelper h) {
        place(h, "producer/block_fermenter_elc");
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(AT);
        BooleanProperty lit = LitLamp.litProperty(level.getBlockState(pos));
        if (lit == null) { h.fail("the fermenter has no lit property"); return; }
        LitLamp lamp = new LitLamp();
        lamp.sync(level, pos, level.getBlockState(pos), lit, true);
        if (!level.getBlockState(pos).getValue(lit)) { h.fail("not lit at once"); return; }
        for (int i = 1; i < LitLamp.OFF_DELAY; i++) {
            lamp.sync(level, pos, level.getBlockState(pos), lit, false);
            if (!level.getBlockState(pos).getValue(lit)) { h.fail("off after " + i + " idle ticks"); return; }
        }
        lamp.sync(level, pos, level.getBlockState(pos), lit, true);   // work again: the pause starts over
        for (int i = 1; i < LitLamp.OFF_DELAY; i++) lamp.sync(level, pos, level.getBlockState(pos), lit, false);
        if (!level.getBlockState(pos).getValue(lit)) { h.fail("the pause did not start over"); return; }
        lamp.sync(level, pos, level.getBlockState(pos), lit, false);
        if (level.getBlockState(pos).getValue(lit)) { h.fail("still lit after " + LitLamp.OFF_DELAY + " idle ticks"); return; }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void anOutputSlotTakesNothing(GameTestHelper h) throws ReflectiveOperationException {
        var handler = new ItemStackHandler(1);
        Class<?> k = Class.forName("com.miophas.singularity_iteration." + "common.menu.slot.OutputSlot");
        var slot = (net.minecraft.world.inventory.Slot) k.getConstructor(net.neoforged.neoforge.items.IItemHandler.class, int.class, int.class, int.class)
            .newInstance(handler, 0, 0, 0);
        if (slot.mayPlace(new ItemStack(Items.IRON_INGOT))) { h.fail("an output slot took an item"); return; }
        handler.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 3));
        if (slot.getItem().getCount() != 3) { h.fail("an output slot does not show its item"); return; }
        h.succeed();
    }
}
