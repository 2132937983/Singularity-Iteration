package example.sicore;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.320 (Wingman review 4, batch 2: robustness): a Wingman keeps this sortie's kills, a retreat and a Clean Slate climb
 * across a save (they were lost on an unload or a restart), and the squad view's shot-down cards come back from the
 * Armory's repairs once, not twice. The weak boss map, the cleared sound queue, the wheel's recall of unloaded Wingmen, the
 * cheaper scans and the squad view sent on change are checked by the whole suite running clean.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111320GameTests {
    private Round111320GameTests() {}

    private static int number(Object w, String name) { return (Integer) ArmoryServiceGameTests.field(w, name); }

    @GameTest(template = "empty", batch = "round111320_save", timeoutTicks = 20)
    public static void sortieStateSurvivesASave(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        Entity a = Round1102GameTests.wingman(h, owner, new Vec3(2.5, 2, 2.5));
        Entity b = Round1102GameTests.wingman(h, owner, new Vec3(1.5, 2, 1.5));
        try {
            ArmoryServiceGameTests.set(a, "kills", 3);
            ArmoryServiceGameTests.set(a, "fallBackTicks", 40);
            ArmoryServiceGameTests.set(a, "cleanSlate", 25);
            CompoundTag tag = new CompoundTag();
            a.saveWithoutId(tag);
            b.load(tag);
            h.assertTrue(number(b, "kills") == 3, "the sortie's kills were lost");
            h.assertTrue(number(b, "fallBackTicks") == 40, "the retreat was lost");
            h.assertTrue(number(b, "cleanSlate") == 25, "the Clean Slate climb was lost");
        } finally {
            a.discard();
            b.discard();
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111320_down", timeoutTicks = 20)
    public static void downCardsComeBackOnce(GameTestHelper h) {
        ServerPlayer owner = Round33GameTests.survivalPlayer(h);
        try {
            Class<?> commands = Round33GameTests.common("armory.WingmanCommands");
            GlobalPos armory = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(0, 1, 0)));
            long until = h.getLevel().getGameTime() + 1200;
            UUID id = owner.getUUID();
            Round33GameTests.call(commands, "restoreDown", id, 2, armory, until);
            Round33GameTests.call(commands, "restoreDown", id, 2, armory, until);
            Round33GameTests.call(commands, "restoreDown", id, 3, armory, until);
            List<?> down = (List<?>) Round33GameTests.call(commands, "down", owner, List.of());
            h.assertTrue(down.size() == 2, "the restored cards: " + down.size());
        } finally {
            Round33GameTests.remove(owner);
        }
        h.succeed();
    }
}
