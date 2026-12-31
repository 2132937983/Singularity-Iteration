package com.miophas.singularity_iteration.common.blockentity.oilrig;

import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.List;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.common.menu.oilrig.OilRigPanelMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;

@SuppressWarnings("null")
public class mio_icif_oil_rig_panel_entity extends StatefulBlockEntity implements OilRigPanelMenu.Rig, MenuProvider {

    private BlockPos drillCoord = BlockPos.ZERO;
    private int coreState = 1;

    public mio_icif_oil_rig_panel_entity(BlockPos pos, BlockState state) {
        super(mio_icif_block_entities.OIL_RIG_PANEL.get(), pos, state);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        OilRigCoreBlockEntity.explainModule(this, out);
    }

    public void updateInfo(BlockPos drillCoord, int coreState) {
        this.drillCoord = drillCoord;
        this.coreState = coreState;
        setChanged();
    }

    @Override
    public BlockPos getDrillCoordinate() {
        return drillCoord;
    }

    @Override
    public int getCoreState() {
        return coreState;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif.oil_rig_panel");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new OilRigPanelMenu(containerId, playerInventory, this);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        coreState = s.io("coreState", coreState);
        if (s.loading()) {
            CompoundTag tag = s.tag();
            if (tag.contains("drillX")) {
                drillCoord = new BlockPos(
                    tag.getInt("drillX"),
                    tag.getInt("drillY"),
                    tag.getInt("drillZ")
                );
            }
        }
        if (s.saving()) {
            CompoundTag tag = s.tag();
            tag.putLong("drillX", drillCoord.getX());
            tag.putLong("drillY", drillCoord.getY());
            tag.putLong("drillZ", drillCoord.getZ());
        }
    }

    /** 0.1.11.448: what the machine does now, for its sound. */
    @Override
    protected void vitals(MachineVitals out) {
        super.vitals(out);
        out.running(getCoreState() == 3);
        if (getCoreState() == -1) out.status(MachineStatus.NO_POWER);
        if (getCoreState() == 4) out.status(MachineStatus.BLOCKED);
    }
}