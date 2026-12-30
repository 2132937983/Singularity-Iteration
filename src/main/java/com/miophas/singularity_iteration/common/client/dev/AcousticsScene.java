package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.machine.MachineVitalsTracker;
import com.miophas.singularity_iteration.common.registry.mio_icif_blocks;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scene "acoustics", 0.1.11.448 (development only, not in the JAR): burning generators in a stone hall, heard in the hall, from
 * the office next door with the door open and shut, with two hundred of them, with earmuffs, without volume, after a reload of
 * the resources and with the simple loops. Needs a computer with a sound device; it plays at a five hundredth of the volume. The
 * result are the "[acoustics]" lines of the log.
 */
final class AcousticsScene {
    private AcousticsScene() {}

    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/acoustics");
    /** The corner of the hall; its floor is the ground of the flat world. */
    private static final BlockPos AT = new BlockPos(0, -61, 0), LATE = AT.offset(6, 1, 9);

    static void run() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.002);
        });
        volume(1, 1);
        CaptureDirector.server(40, sp -> {
            ServerLevel level = sp.serverLevel();
            room(level, 0, 0, 14, 6, 12);
            room(level, 14, 0, 22, 5, 12);
            door(level, false);
            for (int i = 0; i < 4; i++) generator(level, AT.offset(3 + i * 2, 1, 3));
            level.setBlock(LATE, mio_icif_blocks.THERMAL_GENERATOR.get().defaultBlockState(), 3);   // nothing to burn yet
            sp.getAbilities().mayfly = true;
            sp.teleportTo(level, AT.getX() + 6.5, AT.getY() + 1, AT.getZ() + 7.5, 180, 0);
        });
        report(120, "in the hall");
        // It stood still so far: its start has a beginning, and it must not be at full speed at once.
        CaptureDirector.server(1, sp -> ((Container) sp.serverLevel().getBlockEntity(LATE)).setItem(0, new ItemStack(Items.COAL_BLOCK, 64)));
        report(16, "the fifth one starts");
        report(60, "the fifth one runs");
        CaptureDirector.server(1, sp -> sp.teleportTo(sp.serverLevel(), AT.getX() + 18.5, AT.getY() + 1, AT.getZ() + 8.5, 90, 0));
        report(240, "in the office, door open");
        CaptureDirector.server(1, sp -> door(sp.serverLevel(), true));
        report(240, "in the office, door shut");
        CaptureDirector.client(1, () -> Minecraft.getInstance().reloadResourcePacks());
        report(260, "after a reload of the resources");
        CaptureDirector.server(1, sp -> sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armor/item_soundproof_earmuffs")))));
        report(60, "with earmuffs");
        CaptureDirector.server(1, sp -> sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
        volume(1, 0);
        report(60, "volume 0");
        volume(1, 1);
        report(60, "volume back");
        CaptureDirector.client(1, () -> FcsClientConfig.MACHINE_ACOUSTICS.set(false));
        CaptureDirector.server(1, sp -> sp.teleportTo(sp.serverLevel(), AT.getX() + 6.5, AT.getY() + 1, AT.getZ() + 7.5, 180, 0));
        report(60, "simple loops");
        CaptureDirector.client(1, () -> FcsClientConfig.MACHINE_ACOUSTICS.set(true));
        CaptureDirector.server(1, sp -> {
            for (int x = 0; x < 20; x++) for (int z = 0; z < 10; z++) generator(sp.serverLevel(), AT.offset(-24 + x * 2, 1, 16 + z * 2));
            sp.teleportTo(sp.serverLevel(), AT.getX() - 4.5, AT.getY() + 1, AT.getZ() + 25.5, 0, 0);
        });
        report(200, "among two hundred");
        CaptureDirector.server(1, sp -> {
            var level = sp.serverLevel();
            int looks = 0;
            long from = System.nanoTime();
            for (int round = 0; round < 50; round++)
                for (int x = 0; x < 20; x++) for (int z = 0; z < 10; z++)
                    if (level.getBlockEntity(AT.offset(-24 + x * 2, 1, 16 + z * 2)) instanceof StatefulBlockEntity machine && MachineVitalsTracker.read(machine) != null) looks++;
            LOG.info("[acoustics] the server asks a machine in {} ns ({} looks)", looks == 0 ? -1 : (System.nanoTime() - from) / looks, looks);
        });
        CaptureDirector.server(1, sp -> {
            for (int x = 0; x < 20; x++) for (int z = 0; z < 10; z++) sp.serverLevel().removeBlock(AT.offset(-24 + x * 2, 1, 16 + z * 2), false);
        });
        report(30, "the two hundred are gone");
        CaptureDirector.client(5, () -> Minecraft.getInstance().stop());
    }

    private static void room(ServerLevel level, int x0, int z0, int x1, int high, int z1) {
        for (BlockPos p : BlockPos.betweenClosed(AT.offset(x0, 0, z0), AT.offset(x1, high, z1))) {
            BlockPos r = p.subtract(AT);
            boolean wall = r.getX() == x0 || r.getX() == x1 || r.getZ() == z0 || r.getZ() == z1 || r.getY() == 0 || r.getY() == high;
            level.setBlock(p, (wall ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState(), 3);
        }
    }

    private static void door(ServerLevel level, boolean shut) {
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.EAST).setValue(BlockStateProperties.OPEN, !shut);
        level.setBlock(AT.offset(14, 1, 6), door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 18);
        level.setBlock(AT.offset(14, 2, 6), door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 18);
    }

    private static void generator(ServerLevel level, BlockPos at) {
        level.setBlock(at, mio_icif_blocks.THERMAL_GENERATOR.get().defaultBlockState(), 3);
        ((Container) level.getBlockEntity(at)).setItem(0, new ItemStack(Items.COAL_BLOCK, 64));
    }

    private static void volume(int wait, double value) {
        CaptureDirector.client(wait, () -> Minecraft.getInstance().options.getSoundSourceOptionInstance(SoundSource.BLOCKS).set(value));
    }

    private static void report(int wait, String when) {
        CaptureDirector.client(wait, () -> {
            LOG.info("[acoustics] {}", when);
            if (Acoustics.wanted()) for (String line : Acoustics.describe(5)) LOG.info("[acoustics]    {}", line);
            else LOG.info("[acoustics]    {}", MachineSoundManager.describe());
        });
    }
}
