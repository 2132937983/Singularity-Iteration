package sitest.content;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.381 (architecture audit P4, batch 2): the generated block loot tables. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class BlockLootGameTests {
    private BlockLootGameTests() {}

    private static List<Block> blocks() {
        return BuiltInRegistries.BLOCK.stream().filter(b -> BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("mio_icif")).toList();
    }

    /** Every block with an item has a loot table, unless its properties say it drops nothing. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void everyBlockWithAnItemHasALootTable(GameTestHelper h) {
        var tables = h.getLevel().getServer().reloadableRegistries();
        List<String> none = new ArrayList<>();
        for (Block b : blocks()) {
            if (b.asItem() == Items.AIR || b.getLootTable() == BuiltInLootTables.EMPTY) continue;
            if (tables.getLootTable(b.getLootTable()) == LootTable.EMPTY) none.add(BuiltInRegistries.BLOCK.getKey(b).getPath());
        }
        h.assertTrue(none.isEmpty(), "no loot table: " + none);
        h.succeed();
    }

    /** The helper's mock player always says it is creative, and a door then keeps the drop of its lower half. */
    private static ServerPlayer survivalPlayer(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var profile = new GameProfile(UUID.randomUUID(), "si-loot");
        var player = new ServerPlayer(server, h.getLevel(), profile, ClientInformation.createDefault());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, CommonListenerCookie.createInitial(profile, false));
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** A door broken at either half drops one door (before, the lower half gave two). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aBrokenDoorDropsOneDoor(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        BlockPos lower = new BlockPos(2, 2, 2);
        int doors = 0;
        for (Block b : blocks()) {
            if (!(b instanceof DoorBlock)) continue;
            doors++;
            for (DoubleBlockHalf broken : DoubleBlockHalf.values()) {
                var player = survivalPlayer(h);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
                h.setBlock(lower.below(), Blocks.STONE);
                var state = b.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
                h.getLevel().setBlock(h.absolutePos(lower), state, 2 | 16);
                h.getLevel().setBlock(h.absolutePos(lower.above()), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
                player.setPos(h.absoluteVec(lower.getCenter()));
                player.gameMode.destroyBlock(h.absolutePos(broken == DoubleBlockHalf.LOWER ? lower : lower.above()));
                var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(lower)).inflate(3), e -> e.getItem().is(b.asItem()));
                int count = drops.stream().mapToInt(e -> e.getItem().getCount()).sum();
                if (count != 1) wrong.add(BuiltInRegistries.BLOCK.getKey(b).getPath() + " broken at " + broken + " drops " + count);
                if (!h.getBlockState(lower).isAir() || !h.getBlockState(lower.above()).isAir()) wrong.add(b + " left a half");
                drops.forEach(ItemEntity::discard);
                h.getLevel().getServer().getPlayerList().remove(player);
            }
        }
        h.assertTrue(doors == 2, doors + " doors");
        h.assertTrue(wrong.isEmpty(), "doors: " + wrong);
        h.succeed();
    }
}
