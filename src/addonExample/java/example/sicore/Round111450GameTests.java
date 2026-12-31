package example.sicore;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTests of 0.1.11.450, the suit: nothing that the wearer can do with a piece, a switch or the connection brings something back
 * sooner than waiting does. The rules themselves are unit tests ({@code SuitRulesTest}); these are about the state of a player.
 * Written without a run: see docs/dev/aegis/verify.md.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111450GameTests {
    private Round111450GameTests() {}

    private static final Class<?> CORE = Round33GameTests.common("suit.quantum.QuantumCore"), NANO = Round33GameTests.common("suit.nano.NanoSuit"),
        SHIELD = Round33GameTests.common("suit.SuitShield"), SCHEMES = Round33GameTests.common("suit.SuitSchemes");

    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }

    private static int number(Object of, String field) { return ((Number) ArmoryServiceGameTests.field(of, field)).intValue(); }

    private static Object profile(ServerPlayer p) { return call(Round33GameTests.common("suit.SuitProfile"), "of", p); }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();
        return p;
    }

    /** Another body with the saved data of {@code p}, as after a relog. */
    private static ServerPlayer relog(GameTestHelper h, ServerPlayer p) {
        CompoundTag saved = p.saveWithoutId(new CompoundTag());
        saved.remove("UUID");
        Round33GameTests.remove(p);
        ServerPlayer back = player(h);
        back.load(saved);
        return back;
    }

    /** Who leaves in the middle of the totality comes back to what it costs. */
    @GameTest(template = "empty", batch = "round111450_leave", timeoutTicks = 20)
    public static void leavingInTheTotalityIsNoWayRoundTheDark(GameTestHelper h) {
        ServerPlayer p = player(h);
        long now = p.level().getGameTime();
        Object state = call(CORE, "state", p), totality = ArmoryServiceGameTests.field(profile(p), "totality");
        h.assertTrue((Boolean) call(totality, "begin", now - 20), "no totality");
        call(CORE, "leave", p, state);
        int dark = number(Round33GameTests.common("suit.rule.Totality"), "DARK");
        h.assertTrue(number(state, "decoherentTicks") == dark && ((Number) ArmoryServiceGameTests.field(state, "coherence")).floatValue() == 0F,
            "left in the totality: dark " + number(state, "decoherentTicks"));
        ServerPlayer back = relog(h, p);
        Object after = call(CORE, "state", back);
        h.assertTrue(number(after, "decoherentTicks") == dark, "the relog ended the dark: " + number(after, "decoherentTicks"));
        h.assertTrue(!(Boolean) call(ArmoryServiceGameTests.field(profile(back), "totality"), "ready", now + 1000), "the next one came forward");
        Round33GameTests.remove(back);
        h.succeed();
    }

    /** The charges of the jump drive, the points of the shield and the pause of the schemes are as they were. */
    @GameTest(template = "empty", batch = "round111450_relog", timeoutTicks = 20)
    public static void aRelogFillsNothingUp(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate", "DEFLECTOR"));
        call(SCHEMES, "worn", p);
        for (int i = 0; i < 16; i++) call(SHIELD, "tick", p);
        float full = (float) call(SHIELD, "points", p);
        h.assertTrue(full >= 20, "the shield did not charge: " + full);
        call(SHIELD, "absorb", p, full - 2);
        Object state = call(CORE, "state", p);
        ArmoryServiceGameTests.set(state, "blinkCharges", 0);
        ArmoryServiceGameTests.set(state, "blinkRecharge", 70);
        long ready = p.level().getGameTime() + 50;
        ArmoryServiceGameTests.set(profile(p), "readyAt", ready);
        ServerPlayer back = relog(h, p);
        for (int i = 0; i < 16; i++) call(SHIELD, "tick", back);
        h.assertTrue((float) call(SHIELD, "points", back) < 3, "the relog filled the shield: " + call(SHIELD, "points", back));
        Object after = call(CORE, "state", back);
        h.assertTrue(number(after, "blinkCharges") == 0 && number(after, "blinkRecharge") == 70, "the relog filled the jump drive");
        h.assertTrue(((Number) ArmoryServiceGameTests.field(profile(back), "readyAt")).longValue() == ready, "the relog ended the pause of the schemes");
        Round33GameTests.remove(back);
        h.succeed();
    }

    /** The self-repair, off and on again: the next step comes when it would have come. */
    @GameTest(template = "empty", batch = "round111450_repair", timeoutTicks = 20)
    public static void aRestartedRepairDoesNotHealAtOnce(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings", "SELF_REPAIR"));
        call(SCHEMES, "worn", p);
        p.setHealth(4);
        Object s = call(NANO, "state", p);
        ArmoryServiceGameTests.set(s, "lastHit", -100_000L);
        long t = 10_000;
        call(NANO, "repairTick", p, s, t);
        float once = p.getHealth();
        h.assertTrue(once > 4, "no first step");
        ArmoryServiceGameTests.set(s, "repairing", false);                     // what a switched off unit leaves
        for (long k = t + 1; k < t + 40; k++) call(NANO, "repairTick", p, s, k);
        h.assertTrue(p.getHealth() == once, "the restart healed at once: " + p.getHealth());
        call(NANO, "repairTick", p, s, t + 40);
        h.assertTrue(p.getHealth() > once, "no step when it was due");
        Round33GameTests.remove(p);
        h.succeed();
    }
}
