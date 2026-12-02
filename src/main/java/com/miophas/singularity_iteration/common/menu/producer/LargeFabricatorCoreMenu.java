package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.menu.base.mio_icif_base_menu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_large_fabricator_core_entity;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("null")
public class LargeFabricatorCoreMenu extends mio_icif_base_menu {

    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final Container container;
    private final mio_icif_large_fabricator_core_entity blockEntity;

    public static final int ENERGY_BAR_WIDTH = 100;
    public static final int ENERGY_BAR_HEIGHT = 8;
    /** 0.1.11.265: the values the screen gets: 0-9 as before, then the faces, flags, the input modules' EU and room, and each face's fill. */
    public static final int FACES = 10, FLAGS = 11, INPUT_ENERGY = 12, INPUT_CAPACITY = 14, FILL = 16, VALUES = 22;
    public static final int FORMED = 1, RUNNING = 2;
    public static final int GUI_WIDTH = 176, GUI_HEIGHT = 240;

    public LargeFabricatorCoreMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    public LargeFabricatorCoreMenu(int containerId, Inventory playerInventory, @Nullable mio_icif_large_fabricator_core_entity blockEntity) {
        super(mio_icif_menus.LARGE_FABRICATOR_CORE_MENU_TYPE.get(), containerId);
        this.access = ContainerLevelAccess.create(playerInventory.player.level(),
            blockEntity != null ? blockEntity.getBlockPos() : playerInventory.player.blockPosition());
        this.blockEntity = blockEntity;
        this.container = new SimpleContainer(0);
        this.data = new ContainerData() {
            private final int[] data = new int[2 * VALUES];   // two 16-bit slots per value

            @Override
            public int get(int index) {
                return data[index];
            }

            @Override
            public void set(int index, int value) {
                data[index] = value;
            }

            @Override
            public int getCount() {
                return data.length;
            }
        };

        this.addDataSlots(data);

        addPlayerInventory(playerInventory, 160, 218);
        markPlayerSlots(36);
    }

    /**
     * 0.1.10.15: logical value {@code index}, kept in two data slots of 16 bits. Vanilla syncs container
     * data as shorts, so the scrap value (50,000 per scrap) and UU-matter above 32,767 mB showed wrong.
     */
    private int value(int index) {
        return (this.data.get(2 * index + 1) << 16) | (this.data.get(2 * index) & 0xFFFF);
    }

    private void put(int index, int value) {
        this.data.set(2 * index, value & 0xFFFF);
        this.data.set(2 * index + 1, value >>> 16);
    }

    public long getEnergy() {
        return ((long) value(0) << 32) | (value(1) & 0xFFFFFFFFL);
    }

    public long getMaxEnergy() {
        return ((long) value(2) << 32) | (value(3) & 0xFFFFFFFFL);
    }

    public int getFluidAmount() {
        return value(4);
    }

    public int getFluidCapacity() {
        return value(5);
    }

    public int getScrapValue() {
        return value(6);
    }

    public int getInputModuleCount() {
        return value(7);
    }

    public int getTankModuleCount() {
        return value(8);
    }

    public int getScrapModuleCount() {
        return value(9);
    }

    /** 0.1.11.265: what is on that face (see the core's FACE_ values). */
    public int getFaceKind(net.minecraft.core.Direction face) { return value(FACES) >>> (2 * face.get3DDataValue()) & 3; }
    /** 0.1.11.265: how full the module on that face is, 0 to 1000. */
    public int getFaceFill(net.minecraft.core.Direction face) { return value(FILL + face.get3DDataValue()); }
    public boolean isFormed() { return (value(FLAGS) & FORMED) != 0; }
    public boolean isRunning() { return (value(FLAGS) & RUNNING) != 0; }
    public long getInputEnergy() { return ((long) value(INPUT_ENERGY) << 32) | (value(INPUT_ENERGY + 1) & 0xFFFFFFFFL); }
    public long getInputCapacity() { return ((long) value(INPUT_CAPACITY) << 32) | (value(INPUT_CAPACITY + 1) & 0xFFFFFFFFL); }

    public int getEnergyProgressPixels() {
        long energy = getEnergy();
        long maxEnergy = getMaxEnergy();
        if (maxEnergy <= 0) {
            return 0;
        }
        return (int) ((energy * ENERGY_BAR_WIDTH) / maxEnergy);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    protected boolean isBattery(ItemStack stack) {
        return false;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (blockEntity != null) {
            long energy = blockEntity.getStoredEnergy();
            long maxEnergy = blockEntity.getEnergyCapacity();
            put(0, (int) (energy >> 32));
            put(1, (int) energy);
            put(2, (int) (maxEnergy >> 32));
            put(3, (int) maxEnergy);
            put(4, blockEntity.getTotalUuMatterAmount());
            put(5, blockEntity.getTotalUuMatterCapacity());
            put(6, (int) blockEntity.getScrapValue());
            put(7, blockEntity.getInputModuleCount());
            put(8, blockEntity.getTankModuleCount());
            put(9, blockEntity.getScrapModuleCount());
            int faces = 0;
            for (var face : net.minecraft.core.Direction.values()) {
                faces |= blockEntity.faceKind(face) << (2 * face.get3DDataValue());
                put(FILL + face.get3DDataValue(), blockEntity.faceFill(face));
            }
            put(FACES, faces);
            put(FLAGS, (blockEntity.isStructureComplete() ? FORMED : 0) | (blockEntity.isRunning() ? RUNNING : 0));
            long input = blockEntity.getInputEnergy(), room = blockEntity.getInputCapacity();
            put(INPUT_ENERGY, (int) (input >> 32));
            put(INPUT_ENERGY + 1, (int) input);
            put(INPUT_CAPACITY, (int) (room >> 32));
            put(INPUT_CAPACITY + 1, (int) room);
        }
    }
}