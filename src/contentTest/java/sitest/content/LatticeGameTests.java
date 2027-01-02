// SPDX-License-Identifier: Apache-2.0
package sitest.content;

import com.miophas.singularity_iteration.common.bastion.sight.Mark;
import com.miophas.singularity_iteration.common.lattice.LatticeAccess;
import com.miophas.singularity_iteration.common.lattice.LatticeReader;
import com.miophas.singularity_iteration.common.lattice.LatticeReading;
import com.miophas.singularity_iteration.common.machine.storage.StorageBoxBlockEntity;
import com.miophas.singularity_iteration.common.machine.storage.StorageTier;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.lattice.Certainty;
import com.miophas.singularity_iteration.core.api.lattice.LatticeCategory;
import com.miophas.singularity_iteration.core.api.lattice.LatticeMotion;
import com.miophas.singularity_iteration.core.api.lattice.LatticeRelation;
import com.miophas.singularity_iteration.core.api.lattice.LatticeZone;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Severity;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.multiblock.mega.ZoneState;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.482: the lattice with real blocks and a real player. What can be said without the game is tested in LatticeReportTest, SupplyRouteTest and LatticeViewTest. */
@GameTestHolder("mio_icif")
@PrefixGameTestTemplate(false)
public final class LatticeGameTests {
    private static final BlockPos MACHINE = new BlockPos(1, 1, 5), STORE = new BlockPos(1, 1, 1);

    private LatticeGameTests() {}

    private static ServerPlayer before(GameTestHelper h, BlockPos at) {
        var player = h.makeMockServerPlayerInLevel();
        var p = h.absoluteVec(new Vec3(at.getX() + .5, at.getY(), at.getZ() + .5));
        player.moveTo(p.x, p.y, p.z);
        return player;
    }

    /** What goes over the wire comes back as it was, with negative places and every list filled. */
    @GameTest(template = "empty", batch = "lattice")
    public static void aReadingSurvivesTheWire(GameTestHelper h) {
        var at = new BlockPos(-1_200_345, -60, 2_000_001);
        var r = new LatticeReading(at, Component.literal("name"), LatticeCategory.STRUCTURE, MachineStatus.BLOCKED, Component.literal("words"), .25F, 90,
            List.of(new LatticeReading.Row(Component.literal("a"), Component.literal("b"), .5F), new LatticeReading.Row(Component.literal("c"), Component.empty(), -1)),
            List.of(new LatticeReading.Finding(Certainty.INFERRED, Severity.FAULT, Component.literal("what"), Component.literal("advice"), at.offset(-300, 4, 9)), new LatticeReading.Finding(Certainty.UNKNOWN, Severity.NOTE, Component.literal("x"), Component.empty(), null)),
            List.of(new LatticeRelation(LatticeRelation.Kind.FED_BY, LatticeRelation.Medium.ENERGY, at.west(40), Component.literal("from"), .75, true, List.of(at.west(), at.west(20), at.west(20).above(3)))),
            List.of(new LatticeZone("hall/0", Component.literal("Hall"), new BoundingBox(at.getX(), at.getY(), at.getZ(), at.getX() + 30, at.getY() + 9, at.getZ() + 70), ZoneState.BUILDING, .5, false)),
            List.of(new LatticeMotion(Component.literal("door"), new AABB(at), new AABB(at.above(3)), 2)),
            List.of(new LatticeReading.Sign(new AABB(at), Component.literal("sign"), Severity.WAIT)), List.of(new LatticeReading.Forecast(Component.literal("full"), 12)),
            List.of(new LatticeReading.Act("x", Component.literal("do"), true)), true);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        LatticeReading.CODEC.encode(buf, r);
        var back = LatticeReading.CODEC.decode(buf);
        h.assertTrue(buf.readableBytes() == 0, buf.readableBytes() + " bytes are left");
        h.assertTrue(r.equals(back), r + "\n" + back);
        h.succeed();
    }

    /** 0.1.11.484: a Wingman on his way home: his way comes over the wire to an eighth of a block, and what is sent is what is compared. A way with very many corners keeps its end. */
    @GameTest(template = "empty", batch = "lattice")
    public static void aWayHomeSurvivesTheWire(GameTestHelper h) {
        var at = new BlockPos(-1_200_345, -60, 2_000_001);
        var way = new java.util.ArrayList<Vec3>();
        for (int i = 0; i < 40; i++) way.add(new Vec3(at.getX() + i * 1.37, at.getY() + i * .21, at.getZ() - i * .77));
        var m = new Mark(Mark.Kind.WINGMAN, at, 7, at.above(5), Component.literal("name"), Component.literal("returning"), false, List.of(Component.literal("row")), .41F, false, true, Component.literal("do"), Component.empty(), way);
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
        Mark.CODEC.encode(buf, m);
        int bytes = buf.readableBytes();
        var back = Mark.CODEC.decode(buf);
        h.assertTrue(buf.readableBytes() == 0, buf.readableBytes() + " of " + bytes + " bytes are left");
        h.assertTrue(m.equals(back), m + "\n" + back);
        h.assertTrue(back.way().size() == 24 && back.way().getLast().distanceTo(way.getLast()) < .11, "the end of the way: " + back.way().getLast());
        h.succeed();
    }

    /** Near and in sight: read. Behind a wall: not, whoever asks. */
    @GameTest(template = "empty", batch = "lattice", timeoutTicks = 60)
    public static void aWallHidesAMachine(GameTestHelper h) {
        h.setBlock(MACHINE, mio_icif_blocks.POWDER_ELC.get());
        var player = before(h, new BlockPos(1, 1, 2));
        h.runAfterDelay(3, () -> {
            var be = h.getLevel().getBlockEntity(h.absolutePos(MACHINE));
            h.assertTrue(LatticeAccess.mayRead(player, be), "it stands before him");
            for (int x = 0; x < 3; x++) for (int y = 1; y < 4; y++) h.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
            h.assertFalse(LatticeAccess.mayRead(player, be), "a wall is between");
            h.assertTrue(LatticeReader.act(player, h.absolutePos(MACHINE), "priority").getString().equals(Component.translatable("lattice.mio_icif.act.cannot").getString()), "and he cannot act on it");
            h.succeed();
        });
    }

    /** A machine without power says so, and that is the first thing it says. An empty battery box at the other end of the cable is found as its source. */
    @GameTest(template = "empty", batch = "lattice", timeoutTicks = 200)
    public static void aMachineWithoutPowerTellsWhereItShouldComeFrom(GameTestHelper h) {
        h.setBlock(STORE, mio_icif_blocks.BAT_BOX.get().defaultBlockState().setValue(DirectionalBlock.FACING, Direction.SOUTH));
        StorageBoxBlockEntity box = h.getBlockEntity(STORE);
        box.getEnergyStorageInternal().setStored(StorageTier.BATBOX.capacity);
        for (int z = 2; z < 5; z++) h.setBlock(new BlockPos(1, 1, z), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mio_icif", "wiring/cable/block_glass_cable")));
        h.setBlock(MACHINE, mio_icif_blocks.POWDER_ELC.get());
        var player = before(h, new BlockPos(2, 1, 4));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(com.miophas.singularity_iteration.common.item.armor.mio_icif_items_armors.ARMOR_QUANTUM_HELMET.get()));
        h.runAfterDelay(60, () -> {
            var r = LatticeReader.read(player, h.absolutePos(MACHINE), true);
            h.assertTrue(r != null && r.category() == LatticeCategory.PRODUCTION, "a machine: " + r);
            var source = r.relations().stream().filter(t -> t.kind() == LatticeRelation.Kind.FED_BY).findFirst().orElse(null);
            h.assertTrue(source != null && source.to().equals(h.absolutePos(STORE)), "its source: " + r.relations());
            h.assertTrue(r.acts().stream().anyMatch(a -> a.id().equals("priority")), "what he can do: " + r.acts());
            h.succeed();
        });
    }
}
