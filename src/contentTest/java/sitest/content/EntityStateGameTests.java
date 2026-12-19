package sitest.content;

import com.miophas.singularity_iteration.common.util.PacketRateLimit;
import com.miophas.singularity_iteration.core.prefab.flight.JetpackKeyHandler;
import com.miophas.singularity_iteration.core.runtime.state.Cooldown;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.core.runtime.state.ServerState;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.417: what the mod remembers about an entity ends with it. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public class EntityStateGameTests {
    private static final EntityState<String> BODY = EntityState.perLife(), PLAYER = EntityState.kept();
    private static final Map<UUID, String> TABLE = ServerState.byPlayer();

    /** Death: the new body starts afresh, what belongs to the player moves over; a login starts with nothing. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aNewBodyKeepsOnlyWhatIsThePlayers(GameTestHelper h) {
        ServerPlayer old = h.makeMockServerPlayerInLevel(), next = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        BODY.put(old, "fall");
        PLAYER.put(old, "sent");
        JetpackKeyHandler.processKeyboardUpdate(old, 1);
        while (PacketRateLimit.allow(old, PacketRateLimit.BUILDER_UPLOAD)) { }
        next.restoreFrom(old, false);
        h.assertTrue(!BODY.has(next) && "sent".equals(PLAYER.get(next)), "kept: " + BODY.get(next) + ", " + PLAYER.get(next));
        h.assertTrue(JetpackKeyHandler.isJumpKeyDown(next), "the held key is forgotten: the client sends a key only when it changes");
        h.assertFalse(PacketRateLimit.allow(next, PacketRateLimit.BUILDER_UPLOAD), "dying lifts the limit on packets");
        h.assertTrue(!PLAYER.has(other) && PacketRateLimit.allow(other, PacketRateLimit.BUILDER_UPLOAD), "another player has it too");
        h.succeed();
    }

    /** Two entities of one id are two entities: the client's and the server's player in single player, or those of two worlds. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theSameIdIsNotTheSameEntity(GameTestHelper h) {
        Entity a = EntityType.PIG.create(h.getLevel()), b = EntityType.PIG.create(h.getLevel());
        b.setId(a.getId());
        BODY.put(a, "a");
        h.assertTrue(a.equals(b) && !BODY.has(b), "the state of one shows on the other");
        h.assertTrue("a".equals(BODY.put(a, "c")) && "c".equals(BODY.remove(a)) && !BODY.has(a), "put and remove");
        PLAYER.put(a, "x");
        CompoundTag saved = a.saveWithoutId(new CompoundTag());
        h.assertFalse(saved.toString().contains("entity_state"), "written to the save: " + saved);
        h.succeed();
    }

    /** A table by player loses the entry at logout; a wait does not hold in a world with an earlier clock. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void logoutAndYoungerWorlds(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UUID stays = UUID.randomUUID();
        TABLE.put(player.getUUID(), "gone");
        TABLE.put(stays, "here");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
        h.assertTrue(TABLE.remove(stays) != null && TABLE.isEmpty(), "left after the logout: " + TABLE);
        Cooldown wait = new Cooldown(8);
        h.assertTrue(wait.take(player, 720_000) && !wait.take(player, 720_007) && wait.take(player, 720_008), "the interval");
        h.assertTrue(wait.take(player, 40), "refused until the new world is as old as the last one");
        h.succeed();
    }
}
