package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.WingmanActivity;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanOrder;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.424 (Wingman decision layer): each tick a Wingman does one named activity, chosen in a fixed order. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanActivityGameTests {
    private WingmanActivityGameTests() {}

    /** {@code WingmanEntity.create} is package-private: the Armory deploys Wingmen. */
    private static WingmanEntity deploy(GameTestHelper h, ServerPlayer owner, Vec3 at) {
        try {
            Method create = WingmanEntity.class.getDeclaredMethod("create", ServerLevel.class, ServerPlayer.class, GlobalPos.class, int.class,
                WingmanMode.class, ItemStack[].class, Vec3.class);
            create.setAccessible(true);
            ItemStack[] items = new ItemStack[ArmoryPiece.VALUES.length];
            Arrays.fill(items, ItemStack.EMPTY);
            GlobalPos armory = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(0, 1, 0)));
            WingmanEntity w = (WingmanEntity) create.invoke(null, h.getLevel(), owner, armory, 0, WingmanMode.AUTO, items, h.absoluteVec(at));
            h.getLevel().addFreshEntity(w);
            return w;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("deploy", e);
        }
    }

    private static ServerPlayer owner(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return p;
    }

    private static void is(GameTestHelper h, WingmanEntity w, WingmanActivity expected) {
        h.assertTrue(w.activity() == expected, "doing " + w.activity() + " (after " + w.agenda().previous() + "), not " + expected);
    }

    /** The order of the activities is their priority, as the chain of checks had it in 0.1.11.423; 0.1.11.445: and the passage of a sortie after the fall; 0.1.11.450: and a squadmate on its line before a finisher. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void prioritiesKeepTheirOrder(GameTestHelper h) {
        List<String> order = Arrays.stream(WingmanActivity.values()).map(Enum::name).toList();
        h.assertTrue(order.equals(List.of("DOWNED", "PASSAGE", "HOMEWARD", "DEATH_GUARD", "SPECTATOR_WAIT", "OWNER_AWAY", "PILOTED", "CLEAN_SLATE", "RESCUE",
            "SUIT_SWAP", "TOW", "FINISHER", "RETREAT", "WITHDRAW", "ORDER", "ASSIST", "AUTO", "CLOSE", "NONE")), "order " + order);
        h.succeed();
    }

    /** The mode, then an order over it, then the mode again; the change is noted with the activity before it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void modesAndOrdersAreActivities(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        WingmanEntity w = deploy(h, owner, new Vec3(2.5, 3, 2.5));
        h.startSequence()
            .thenExecuteAfter(3, () -> {
                is(h, w, WingmanActivity.AUTO);
                w.setMode(WingmanMode.CLOSE);
            })
            .thenExecuteAfter(2, () -> {
                is(h, w, WingmanActivity.CLOSE);
                h.assertTrue(w.agenda().previous() == WingmanActivity.AUTO, "before: " + w.agenda().previous());
                w.duty.order(WingmanOrder.HOLD, owner.position(), null);
            })
            .thenExecuteAfter(2, () -> {
                is(h, w, WingmanActivity.ORDER);
                h.assertTrue(w.tickCount - w.agenda().since() <= 2, "since " + w.agenda().since() + " at " + w.tickCount);
                w.duty.clearOrder();
            })
            .thenExecuteAfter(2, () -> is(h, w, WingmanActivity.CLOSE))
            .thenSucceed();
    }

    /** An owner who dies has the Wingman guard the place; one who logs out has it taken in at once. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void theOwnersFateDecides(GameTestHelper h) {
        ServerPlayer dead = owner(h), gone = owner(h);
        WingmanEntity guard = deploy(h, dead, new Vec3(2.5, 3, 2.5)), home = deploy(h, gone, new Vec3(6.5, 3, 2.5));
        h.startSequence()
            .thenExecuteAfter(3, () -> {
                is(h, guard, WingmanActivity.AUTO);
                dead.setHealth(0);
                h.getLevel().getServer().getPlayerList().remove(gone);   // logs out
            })
            .thenExecuteAfter(3, () -> {
                is(h, guard, WingmanActivity.DEATH_GUARD);
                h.assertTrue(home.isRemoved(), "a Wingman of an owner who logged out is still out: " + home.activity());   // taken in at the logout
            })
            .thenSucceed();
    }
}
