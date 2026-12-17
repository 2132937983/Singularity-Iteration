package sitest.content;

import com.miophas.singularity_iteration.common.blockentity.oilrig.OilRigDrilling;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_dimension_oil_rig_core_entity;
import com.miophas.singularity_iteration.common.blockentity.oilrig.mio_icif_oil_rig_core_entity;
import com.miophas.singularity_iteration.common.builder.BlueprintBuilderBlockEntity;
import com.miophas.singularity_iteration.common.builder.BlueprintUploads;
import com.miophas.singularity_iteration.common.builder.BuilderActionPacket;
import com.miophas.singularity_iteration.common.builder.BuilderStructurePacket;
import com.miophas.singularity_iteration.common.builder.BuilderUploadPackets;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.api.multiblock.StructureBlueprintRegistry;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 0.1.11.383 (rewrite roadmap R0): a Blueprint Builder gives nothing away and obeys only its owner; the oil rigs ask before
 * they take a block.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ProtectionGameTests {
    private ProtectionGameTests() {}

    /** Every half the builder places for nothing also drops nothing (bed heads were free, and each dropped a bed). */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFreeHalfDropsNothing(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        List<String> wrong = new ArrayList<>();
        int free = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (BlueprintBuilderBlockEntity.material(state) != Items.AIR) continue;
                free++;
                for (int i = 0; i < 4; i++)
                    if (!Block.getDrops(state, h.getLevel(), at, null).isEmpty()) { wrong.add(state.toString()); break; }
            }
        }
        h.assertTrue(free > 100, "only " + free + " free halves");
        h.assertTrue(wrong.isEmpty(), wrong.size() + " free halves drop something: " + wrong.subList(0, Math.min(5, wrong.size())));
        h.assertTrue(BlueprintBuilderBlockEntity.material(Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.PART,
            net.minecraft.world.level.block.state.properties.BedPart.HEAD)) == Items.RED_BED, "a bed costs no bed");
        h.succeed();
    }

    private static IPayloadContext context(ServerPlayer player) {
        return (IPayloadContext) Proxy.newProxyInstance(ProtectionGameTests.class.getClassLoader(), new Class<?>[] {IPayloadContext.class}, (p, m, a) -> {
            if (m.getName().equals("player")) return player;
            if (m.getName().equals("enqueueWork") && a[0] instanceof Runnable work) { work.run(); return null; }
            throw new UnsupportedOperationException(m.toString());
        });
    }

    private static Object invoke(Class<?> type, Object target, String name, Class<?>[] types, Object... args) {
        try {
            Method m = type.getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e.getCause() != null ? e.getCause() : e);
        }
    }

    /** The screen's buttons, the structure list and an upload work for the owner and not for a stranger who opened it. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aStrangerCannotRunABuilder(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_blueprint_builder")));
        var builder = (BlueprintBuilderBlockEntity) h.getBlockEntity(at);
        ServerPlayer owner = BlockLootGameTests.survivalPlayer(h), stranger = BlockLootGameTests.survivalPlayer(h);
        try {
            builder.setOwner(owner);
            ResourceLocation structure = StructureBlueprintRegistry.all().iterator().next().id();
            for (ServerPlayer p : List.of(stranger, owner)) {
                boolean mine = p == owner;
                p.setPos(h.absoluteVec(at.getCenter().add(1, 0, 0)));
                p.containerMenu = builder.createMenu(7, p.getInventory(), p);   // the mock connection takes no mod payload
                int id = p.containerMenu.containerId, turned = builder.rotationSteps();
                BuilderActionPacket.handle(new BuilderActionPacket(id, BlueprintBuilderBlockEntity.A_ROTATE, 0), context(p));
                h.assertTrue((builder.rotationSteps() != turned) == mine, (mine ? "the owner could not turn" : "a stranger turned") + " the plan");
                int code = BlueprintUploads.begin(p, builder, "a.nbt", 100, new byte[32]);
                h.assertTrue(code == (mine ? BlueprintUploads.ACCEPT : BlueprintUploads.ERR_OWNER), "upload by " + (mine ? "owner" : "stranger") + ": " + code);
                BuilderStructurePacket.handle(new BuilderStructurePacket(id, structure), context(p));
                h.assertTrue(builder.structure().equals(mine ? structure.toString() : ""), "structure " + builder.structure());
                BuilderActionPacket.handle(new BuilderActionPacket(id, BlueprintBuilderBlockEntity.A_START, 0), context(p));
                h.assertTrue(builder.running() == mine, (mine ? "the owner could not start" : "a stranger started") + " the builder");
            }
        } finally {
            h.getLevel().getServer().getPlayerList().remove(owner);
            h.getLevel().getServer().getPlayerList().remove(stranger);
        }
        h.succeed();
    }

    /** Both rigs leave a block whose break is refused, or that nobody can break, and drill on; their placer is asked, also after a reload. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void anOilRigRespectsClaims(GameTestHelper h) {
        var level = h.getLevel();
        ServerPlayer owner = BlockLootGameTests.survivalPlayer(h);
        BlockPos core = new BlockPos(2, 6, 2);
        List<String> asked = new ArrayList<>();
        boolean[] refuse = {true};
        Consumer<BlockEvent.BreakEvent> claim = e -> {
            if (!e.getPos().equals(h.absolutePos(core.below(2)))) return;
            asked.add(e.getPlayer().getGameProfile().getId().toString());
            e.setCanceled(refuse[0]);
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, claim);
        try {
            for (Block rig : List.of(mio_icif_blocks.OIL_RIG_CORE.get(), mio_icif_blocks.DIMENSION_OIL_RIG_CORE.get())) {
                h.setBlock(core, rig);
                rig.setPlacedBy(level, h.absolutePos(core), h.getBlockState(core), owner, new ItemStack(rig));
                BlockEntity placed = h.getBlockEntity(core);
                var saved = placed.saveWithFullMetadata(level.registryAccess());
                h.assertTrue(saved.contains(OilRigDrilling.OWNER_KEY), "the save has no owner");
                var item = com.miophas.singularity_iteration.common.block.MachineItemData.capture(placed, level.registryAccess(), true);
                h.assertTrue(item == null || !item.contains(OilRigDrilling.OWNER_KEY), "a picked up rig keeps its placer");
                h.setBlock(core.below(2), Blocks.STONE);
                h.setBlock(core.below(3), Blocks.END_PORTAL_FRAME);
                h.setBlock(core.below(4), Blocks.STONE);
                refuse[0] = true;
                asked.clear();
                for (int i = 0; i < 3; i++) drill(placed, level, h.absolutePos(core));
                h.assertBlockPresent(Blocks.STONE, core.below(2));
                h.assertBlockPresent(Blocks.END_PORTAL_FRAME, core.below(3));
                h.assertBlockPresent(Blocks.AIR, core.below(4));
                // the same rig from its save, where the break is allowed
                var again = BlockEntity.loadStatic(h.absolutePos(core), h.getBlockState(core), saved, level.registryAccess());
                again.setLevel(level);
                refuse[0] = false;
                drill(again, level, h.absolutePos(core));
                h.assertBlockPresent(Blocks.AIR, core.below(2));
                String id = owner.getUUID().toString();
                h.assertTrue(asked.equals(List.of(id, id)), "asked as " + asked + ", placed by " + id);
                h.setBlock(core, Blocks.AIR);
            }
            h.assertFalse(OilRigDrilling.drill(level, h.absolutePos(core.below(3)), Blocks.BARRIER.defaultBlockState(),
                com.miophas.singularity_iteration.core.runtime.processing.MachineActionOwner.invalid()), "a rig without an owner drilled");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
            level.getServer().getPlayerList().remove(owner);
        }
        h.succeed();
    }

    private static void drill(BlockEntity rig, Level level, BlockPos at) {
        invoke(rig instanceof mio_icif_oil_rig_core_entity ? mio_icif_oil_rig_core_entity.class : mio_icif_dimension_oil_rig_core_entity.class,
            rig, "tryDrill", new Class<?>[] {Level.class, BlockPos.class}, level, at);
    }
}
