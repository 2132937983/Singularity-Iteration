package example.sicore;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 0.1.11.329 (quantum module look, the resonance shell): where the shell lights the rock and where the Mk.II gold dashes
 * sit, the pulse surviving the wire (and a pulse with too many blocks refused), and the field still breaking blocks into the
 * inventory now that its look goes to the clients near the wearer. The shell, the afterimages, the shards and the hum are
 * seen in game.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class Round111329GameTests {
    private Round111329GameTests() {}

    private static Class<?> pulse() {
        return Round33GameTests.common("suit.ResonancePulse");
    }

    @GameTest(template = "empty", batch = "round111329_pure", timeoutTicks = 20)
    public static void theShellBandAndTheGoldDashes(GameTestHelper h) {
        Class<?> p = pulse();
        float on = (Float) Round33GameTests.call(p, "shell", 2.5, 2.5), inside = (Float) Round33GameTests.call(p, "shell", 2.0, 2.5),
            outside = (Float) Round33GameTests.call(p, "shell", 3.1, 2.5), farIn = (Float) Round33GameTests.call(p, "shell", 1.5, 2.5),
            farOut = (Float) Round33GameTests.call(p, "shell", 3.8, 2.5);
        h.assertTrue(on == 1F && inside > 0 && inside < 1 && outside > 0 && outside < 1 && farIn == 0 && farOut == 0,
            "shell " + on + " / " + inside + " / " + outside + " / " + farIn + " / " + farOut);
        int dashes = 0;
        for (int i = 0; i < 64; i++) if ((Boolean) Round33GameTests.call(p, "goldDash", 3.75 + 0.9, 3.75, i * Math.PI * 2 / 64 - Math.PI + 0.01)) dashes++;
        h.assertTrue(dashes == 32, "half of the gold band is dashes: " + dashes);
        h.assertTrue(!(Boolean) Round33GameTests.call(p, "goldDash", 3.75, 3.75, 0.01) && !(Boolean) Round33GameTests.call(p, "goldDash", 5.3, 3.75, 0.01),
            "gold on the shell or far outside it");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111329_pure", timeoutTicks = 20)
    public static void thePulseSurvivesTheWire(GameTestHelper h) {
        Class<?> p = pulse();
        try {
            var make = p.getConstructors()[0];
            long[] blocks = {new BlockPos(3, 64, -7).asLong(), new BlockPos(-1, 70, 2).asLong()};
            Object sent = make.newInstance(42, true, blocks, new int[]{1, 99});
            @SuppressWarnings("unchecked") var c = (net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Object>) p.getField("CODEC").get(null);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            c.encode(buf, sent);
            Object back = c.decode(buf);
            h.assertTrue((Integer) Round33GameTests.call(back, "wearer") == 42 && (Boolean) Round33GameTests.call(back, "mk2")
                && java.util.Arrays.equals((long[]) Round33GameTests.call(back, "blocks"), blocks)
                && java.util.Arrays.equals((int[]) Round33GameTests.call(back, "states"), new int[]{1, 99}), "round trip " + back);
            FriendlyByteBuf bad = new FriendlyByteBuf(Unpooled.buffer());
            bad.writeVarInt(1); bad.writeBoolean(false); bad.writeVarInt(1_000);
            boolean refused = false;
            try { c.decode(bad); } catch (IllegalArgumentException e) { refused = true; }
            h.assertTrue(refused, "a pulse of 1,000 blocks was read");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "round111329_field", timeoutTicks = 20)
    public static void theFieldStillBreaksIntoTheInventory(GameTestHelper h) {
        ServerPlayer p = Round33GameTests.survivalPlayer(h);
        p.getInventory().clearContent();                                        // (armour too: before the suit goes on)
        p.setItemSlot(EquipmentSlot.HEAD, Round1101GameTests.piece("helmet"));
        p.setItemSlot(EquipmentSlot.CHEST, Round1101GameTests.piece("chestplate"));
        p.setItemSlot(EquipmentSlot.LEGS, Round1101GameTests.piece("leggings", "RESONANCE_FIELD"));
        p.setItemSlot(EquipmentSlot.FEET, Round1101GameTests.piece("boots"));
        BlockPos stone = new BlockPos(2, 3, 1);
        h.setBlock(stone, Blocks.STONE);
        Class<?> field = Round33GameTests.common("suit.ResonanceField");
        Round33GameTests.call(field, "onTick", new PlayerTickEvent.Post(p));      // the first tick only remembers the position
        Vec3 at = p.position();
        p.moveTo(at.x + 0.2, at.y, at.z);
        Round33GameTests.call(field, "onTick", new PlayerTickEvent.Post(p));      // walking: breaks, and the pulse goes to nobody
        h.assertTrue(h.getBlockState(stone).isAir(), "the stone is still there: active " + Round33GameTests.active(p, "resonance_field")
            + ", energy " + Round33GameTests.call(Round33GameTests.common("suit.SuitModules"), "energy", p.getItemBySlot(EquipmentSlot.LEGS))
            + ", installed " + Round33GameTests.installed(p.getItemBySlot(EquipmentSlot.LEGS))
            + ", may build " + p.mayBuild() + ", may interact " + h.getLevel().mayInteract(p, h.absolutePos(stone)) + ", feet " + p.blockPosition().subtract(h.absolutePos(BlockPos.ZERO))
            + ", shift " + p.isShiftKeyDown() + ", spectator " + p.isSpectator());
        h.assertTrue(p.getInventory().countItem(Items.COBBLESTONE) == 1, "no cobblestone in the inventory: " + p.getInventory().countItem(Items.COBBLESTONE));
        Round33GameTests.remove(p);
        h.succeed();
    }
}
