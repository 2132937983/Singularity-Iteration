package example.sicore;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.312 (wingman audit batch 6, progression): the suit sets health and shield, the ranks, the service record kept by
 * the Armory, the stats card, and a Wingman that finishes its fight before going home. Reached by reflection.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111312GameTests {
    private Round111312GameTests() {}

    private static final BlockPos ARMORY = new BlockPos(2, 2, 2);

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static float num(Object record, String name) { return ((Number) call(record, name)).floatValue(); }

    private static List<ItemStack> quantumRow() {
        List<ItemStack> row = new ArrayList<>(List.of(
            Round33GameTests.charged("armor/item_armor_quantum_helmet"), Round33GameTests.charged("armor/item_armor_quantum_chestplate"),
            Round33GameTests.charged("armor/item_armor_quantum_leggings"), Round33GameTests.charged("armor/item_armor_quantum_boots"),
            ItemStack.EMPTY, ItemStack.EMPTY));
        return row;
    }

    /** P6: four quantum pieces give +20 health and at least +10 shield; a nano helmet +3 health and no shield. */
    @GameTest(template = "empty", batch = "round111312_profile", timeoutTicks = 20)
    public static void suitSetsHealthAndShield(GameTestHelper h) {
        Class<?> modules = Round33GameTests.common("armory.WingmanModules");
        List<ItemStack> row = quantumRow();
        Object q = call(modules, "of", (Iterable<ItemStack>) row.subList(0, 4));
        h.assertTrue(num(q, "health") >= 20, "quantum health " + num(q, "health"));
        h.assertTrue(num(q, "shield") >= 10, "quantum shield " + num(q, "shield"));
        Object n = call(modules, "of", (Iterable<ItemStack>) List.of(Round33GameTests.charged("armor/item_armor_nano_helmet")));
        h.assertTrue(num(n, "health") >= 3 && num(n, "shield") == 0, "nano helmet " + num(n, "health") + "/" + num(n, "shield"));
        Object none = call(modules, "of", (Iterable<ItemStack>) List.<ItemStack>of());
        h.assertTrue(num(none, "health") == 0 && num(none, "all") == 1, "an empty suit gives something");
        Object stats = call(Round33GameTests.common("armory.WingmanStatCard"), "stats", row);
        h.assertTrue(num(stats, "health") >= 40 && num(stats, "armor") > 0, "card " + num(stats, "health") + "/" + num(stats, "armor"));
        h.succeed();
    }

    /** P12: the rank thresholds 10, 50, 150, 400 and the kills to the next one. */
    @GameTest(template = "empty", batch = "round111312_rank", timeoutTicks = 20)
    public static void rankThresholds(GameTestHelper h) {
        Class<?> rank = Round33GameTests.common("armory.WingmanRank");
        int[][] cases = {{0, 0}, {9, 0}, {10, 1}, {49, 1}, {50, 2}, {150, 3}, {399, 3}, {400, 4}, {9000, 4}};
        for (int[] c : cases) h.assertTrue((Integer) call(rank, "of", c[0]) == c[1], c[0] + " kills is not rank " + c[1]);
        h.assertTrue((Integer) call(rank, "toNext", 4) == 6, "kills to the next rank");
        h.assertTrue((Integer) call(rank, "toNext", 400) == -1, "a rank past the top");
        h.succeed();
    }

    /** P12: the Armory keeps sorties, kills and times shot down per suit, and saves them. */
    @GameTest(template = "empty", batch = "round111312_career", timeoutTicks = 20)
    public static void careerIsKept(GameTestHelper h) {
        h.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armory")));
        BlockEntity armory = h.getBlockEntity(ARMORY);
        call(armory, "recordSortie", 1);
        call(armory, "recordSortie", 1);
        call(armory, "recordReturn", 1, 7, false);
        call(armory, "recordReturn", 1, 4, true);
        h.assertTrue((Integer) call(armory, "career", 1, 0) == 11, "kills");
        h.assertTrue((Integer) call(armory, "career", 1, 1) == 2, "sorties");
        h.assertTrue((Integer) call(armory, "career", 1, 2) == 1, "times shot down");
        h.assertTrue((Integer) call(armory, "career", 0, 0) == 0, "another suit got the kills");
        net.minecraft.nbt.CompoundTag tag = armory.saveWithoutMetadata(h.getLevel().registryAccess());
        int[] saved = tag.getIntArray("ArmoryCareer");
        h.assertTrue(saved.length > 5 && saved[3] == 11 && saved[4] == 2 && saved[5] == 1, "the record is not saved");
        h.setBlock(ARMORY, Blocks.AIR);
        h.succeed();
    }

    /** P7, P12: the card names the suit, its rank and its record. */
    @GameTest(template = "empty", batch = "round111312_card", timeoutTicks = 20)
    @SuppressWarnings("unchecked")
    public static void statCardLines(GameTestHelper h) {
        List<Component> lines = (List<Component>) call(Round33GameTests.common("armory.WingmanStatCard"), "lines", "Alpha", quantumRow(), 12, 3, 1);
        h.assertTrue(lines.size() >= 5, "too few lines: " + lines.size());
        h.assertTrue(lines.get(0).getString().contains("Alpha"), "no name: " + lines.get(0).getString());
        boolean record = false;
        for (Component c : lines)
            if (c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("gui.mio_icif.wingman.card.record"))
                record = true;
        h.assertTrue(record, "no record line");
        h.succeed();
    }

    /** P13: sent home while healthy in a fight, it finishes the target first; when the target is gone it goes. */
    @GameTest(template = "empty", batch = "round111312_finish", timeoutTicks = 40)
    public static void finishesTheFight(GameTestHelper h) {
        ServerPlayer owner = Round1102GameTests.commander(h);
        Entity w = Round1102GameTests.wingman(h, owner, new Vec3(3.5, 2.5, 3.5));
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(h.absoluteVec(new Vec3(5.5, 2, 5.5)));
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        h.getLevel().addFreshEntity(zombie);
        h.runAfterDelay(1, () -> {
            try {
                var f = Round33GameTests.common("armory.WingmanEntity").getDeclaredField("target");
                f.setAccessible(true);
                f.set(w, zombie);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("target", e);
            }
            call(w, "leaveAfterFight", Component.literal("home"));
            h.assertTrue((Boolean) call(w, "departing"), "it left at once");
            h.assertTrue((Byte) call(w, "state") == 0, "it is not active while it finishes");
            zombie.discard();
            call(w, "tickDeparture");
            h.assertTrue(!(Boolean) call(w, "departing"), "it stays after the target is gone");
            h.assertTrue((Byte) call(w, "state") == 1, "it does not go home");
            w.discard();
            Round33GameTests.remove(owner);
            h.succeed();
        });
    }
}
