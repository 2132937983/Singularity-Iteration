package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.util.List;
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import com.miophas.singularity_iteration.common.Singularity_Iteration_Config;
import com.miophas.singularity_iteration.common.exchange.ExchangeEvents;
import com.miophas.singularity_iteration.common.exchange.ExchangeHost;
import com.miophas.singularity_iteration.common.exchange.ExchangeService;
import com.miophas.singularity_iteration.common.future.FutureMarketData;
import com.miophas.singularity_iteration.common.future.MarketDayDriver;
import com.miophas.singularity_iteration.common.menu.producer.FutureElcMenu;
import com.miophas.singularity_iteration.common.registry.mio_icif_block_entities;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The futures machine. The market is the server's ({@link FutureMarketData}, {@code ExchangeService}): the machine moves the
 * market's day on, lets the player who has its panel open trade, and takes the energy of each trade.
 */
public class mio_icif_future_elc extends AbstractEnergyBlockEntity implements ExchangeHost {

    public mio_icif_future_elc(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(pos, state, type, Singularity_Iteration_Config.FUTURE_ENERGY_CAPACITY.get(), Singularity_Iteration_Config.FUTURE_MAX_RECEIVE.get(), 100, CableTier.LV);
    }

    public mio_icif_future_elc(BlockPos pos, BlockState state) { this(mio_icif_block_entities.FUTURE_ELC_ENTITY_TYPE.get(), pos, state); }

    /** This consumer without an inventory uses the same guarded FE input ledger as processing machines. */
    @Override public IEnergyStorage scexFeCapability(@Nullable Direction side) { return scexFeBridge().port(side); }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_future_elc machine) {
        if (!(level instanceof ServerLevel server)) return;
        // Reloaded settings apply at once; a smaller capacity keeps the EU that are stored.
        long capacity = Singularity_Iteration_Config.FUTURE_ENERGY_CAPACITY.get(), receive = Singularity_Iteration_Config.FUTURE_MAX_RECEIVE.get();
        if (machine.energyStorage.getCapacity() != capacity || machine.energyStorage.getMaxReceive() != receive) {
            machine.energyStorage.setCapacity(capacity);
            machine.energyStorage.setMaxReceive(receive);
            machine.refreshRegistration();
            machine.setChanged();
        }
        AbstractEnergyBlockEntity.tick(level, pos, state, machine);
        MarketDayDriver.check(server);
    }

    /** 0.1.10.21: the player uses this machine now (open menu, in reach, live machine): it may act on the exchange. */
    @Override
    public boolean serves(ServerPlayer player) {
        return player.containerMenu instanceof FutureElcMenu menu && menu.blockEntity == this && MachineMenuAccess.action(player, menu, this);
    }

    /** The server configuration sets the price of a trade. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.main("spec.mio_icif.per_trade", Singularity_Iteration_Config.FUTURE_ENERGY_PER_TRADE.get(), SpecSheet.Unit.EU);
    }

    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        if (!hasEnoughEnergy()) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER)
            .amount(energyStorage.getAmount(), Singularity_Iteration_Config.FUTURE_ENERGY_PER_TRADE.get(), MachineProblem.Unit.EU));
    }

    @Override public boolean hasEnoughEnergy() { return energyStorage.getAmount() >= Singularity_Iteration_Config.FUTURE_ENERGY_PER_TRADE.get(); }

    /**
     * 0.1.10.21: runs one exchange action for the energy fee of a trade: the fee is reserved first and kept only when
     * the action succeeds. The result message goes to the action bar.
     */
    @Override
    public boolean exchangeAction(ServerPlayer player, Supplier<ExchangeService.Result> action) {
        int fee = Singularity_Iteration_Config.FUTURE_ENERGY_PER_TRADE.get();
        CustomEUEnergyStorage.InternalPayment payment = null;
        if (fee > 0) {
            payment = energyStorage.scexReserveInternal(fee);
            if (payment == null) {
                player.displayClientMessage(Component.translatable("message.mio_icif.future.no_energy"), true);
                return false;
            }
        }
        try {
            var result = action.get();
            player.displayClientMessage(Component.translatable(result.key(), result.args()), true);
            if (!result.ok()) return false;
            if (payment != null && !payment.commit()) throw new IllegalStateException("Future payment settled twice");
            setChanged();
            player.inventoryMenu.broadcastChanges();
            return true;
        } finally {
            if (payment != null && payment.isPending()) payment.cancel();
            ExchangeEvents.flush(player.server);   // 0.1.10.26 (X3): the trade and bounty events of the action, after it is complete
        }
    }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new FutureElcMenu(id, inventory, this); }

    @Override public Component getDisplayName() { return Component.translatable("container.mio_icif.future_elc"); }
}
