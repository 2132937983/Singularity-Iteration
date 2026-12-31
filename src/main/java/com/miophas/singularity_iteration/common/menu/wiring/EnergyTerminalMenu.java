package com.miophas.singularity_iteration.common.menu.wiring;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.miophas.singularity_iteration.common.util.AnswerSound;
import com.miophas.singularity_iteration.common.util.BlockEditPermission;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyNetworkSnapshot;
import com.miophas.singularity_iteration.common.blockentity.wiring.terminal.EnergyTerminalBlockEntity;
import com.miophas.singularity_iteration.common.network.EnergyTerminalSyncPacket;
import com.miophas.singularity_iteration.common.registry.mio_icif_menus;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Terminal menu (no slots). The server pushes a full {@link EnergyNetworkSnapshot}
 * whenever the terminal publishes a new one (once per second) while the menu is open.
 */
@SuppressWarnings("null")
public class EnergyTerminalMenu extends MachineMenu<EnergyTerminalBlockEntity> {
    private final Player player;
    private int sentVersion = -1;
    private EnergyNetworkSnapshot clientSnapshot = new EnergyNetworkSnapshot();
    private int clientSyncs;

    public EnergyTerminalMenu(int containerId, Inventory inventory, @Nullable RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, (EnergyTerminalBlockEntity) null);
        if (buf != null) blockPos = buf.readBlockPos();
    }

    public EnergyTerminalMenu(int containerId, Inventory inventory, @Nullable EnergyTerminalBlockEntity terminal) {
        super(mio_icif_menus.ENERGY_TERMINAL_MENU_TYPE.get(), containerId, inventory, terminal);
        this.player = inventory.player;
    }

    public EnergyNetworkSnapshot snapshot() { return blockEntity != null ? blockEntity.snapshot() : clientSnapshot; }
    public int syncCount() { return clientSyncs; }

    public void acceptSync(EnergyNetworkSnapshot snapshot) {
        clientSnapshot = snapshot;
        clientSyncs++;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (blockEntity == null || !(player instanceof ServerPlayer serverPlayer) || blockEntity.version() == sentVersion) return;
        sentVersion = blockEntity.version();
        PacketDistributor.sendToPlayer(serverPlayer, new EnergyTerminalSyncPacket(containerId, blockEntity.snapshot()));
    }

    /** Button 1: global mode on, 0: this sub-network only. */
    @Override
    protected boolean pressed(EnergyTerminalBlockEntity terminal, Player player, int button) {
        if (button != 0 && button != 1) return false;
        terminal.setGlobalMode(button == 1);
        return true;
    }

    /** 0.1.10.22 (G4): server side: the load priority of a device on this network. */
    public void setPriority(BlockPos device, int priority) {
        if (mayChange(device)) answer(blockEntity.setPriority(device, priority));
    }

    /** 0.1.11.455: server side: the dispatch order of this terminal's networks (-1: the server's) and the storage reserve in percent. */
    public void setDispatch(int mode, int reserve) {
        if (blockEntity != null && mayChange(blockEntity.getBlockPos())) answer(blockEntity.setDispatch(mode, reserve));
    }

    /** 0.1.10.22 (G5): server side: closes an open breaker of this network. */
    public void resetProtection(BlockPos device) {
        if (mayChange(device)) answer(blockEntity.resetProtection(device));
    }

    /** Server side: validated toggle request from the GUI. */
    public void toggle(BlockPos device) {
        if (mayChange(device)) answer(blockEntity.toggle(device));
    }

    /** 0.1.11.451: a change is heard at the terminal; one that did not happen is refused. */
    private void answer(boolean changed) { if (!changed) AnswerSound.play(player, mio_icif_sounds.UI_REJECT); }

    /** 0.1.11.446: the terminal reaches far, a claim still holds: only who may change the device there may change it from here. */
    private boolean mayChange(BlockPos device) {
        if (blockEntity == null || !(player instanceof ServerPlayer server)) return false;
        if (BlockEditPermission.canEdit(server, server.serverLevel(), device, null, ItemStack.EMPTY)) return true;
        server.displayClientMessage(Component.translatable("message.mio_icif.not_yours"), true);
        answer(false);
        return false;
    }
}
