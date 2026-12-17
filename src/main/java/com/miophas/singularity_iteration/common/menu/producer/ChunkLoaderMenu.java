package com.miophas.singularity_iteration.common.menu.producer;

import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

/** The chunk loader: which of the 9 x 9 chunks around it are chosen, and which it holds now. */
public class ChunkLoaderMenu extends MachineMenu<mio_icif_chunk_loader> {

    public static final int GUI_HEIGHT = 250;

    public final Value energy = value(m -> m.getEnergyStorage().getAmount()), maxEnergy = value(m -> m.getEnergyStorage().getCapacity());
    /** 0.1.10.11: {@code mio_icif_chunk_loader.STATUS_*}; 0.1.11.37: the seconds of the no-energy grace left (0 outside it). */
    public final Value status = value(mio_icif_chunk_loader::status), graceSecondsLeft = value(mio_icif_chunk_loader::graceSecondsLeft);
    public final Value loadedChunkCount = value(mio_icif_chunk_loader::getLoadedChunkCount), maxChunks = value(m -> mio_icif_chunk_loader.maxChunks()),
        forcedChunkCount = value(mio_icif_chunk_loader::getForcedChunkCount), energyPerTick = value(mio_icif_chunk_loader::getEnergyPerTickPaid);
    private final Values chosen = values(3, mio_icif_chunk_loader::chosenBits), held = values(3, mio_icif_chunk_loader::heldBits);

    public ChunkLoaderMenu(int id, Inventory inventory, FriendlyByteBuf opened) {
        this(id, inventory, (mio_icif_chunk_loader) null);
        blockPos = opened.readBlockPos();
    }

    public ChunkLoaderMenu(int id, Inventory inventory, @Nullable mio_icif_chunk_loader machine) {
        super(mio_icif_menus.CHUNK_LOADER_MENU_TYPE.get(), id, inventory, machine, machine == null ? null : machine.getItemHandler(), 5);
        battery(0, 8, 143);
        upgrades(1, 4);
        player(inventory, 168, 226);
    }

    private static int cell(int dx, int dz) { return Math.abs(dx) > 4 || Math.abs(dz) > 4 ? -1 : (dx + 4) * 9 + dz + 4; }
    public boolean isChunkLoaded(int dx, int dz) { return chosen.bit(cell(dx, dz)); }
    /** 0.1.11.38: the chunk at that offset holds a ticket of the loader now. */
    public boolean isChunkHeld(int dx, int dz) { return held.bit(cell(dx, dz)); }

    public ChunkPos getSelfChunkPos() { return new ChunkPos(blockPos); }
}
