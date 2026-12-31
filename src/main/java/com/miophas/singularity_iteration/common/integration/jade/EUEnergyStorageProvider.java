package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import net.minecraft.server.level.ServerLevel;
import com.miophas.singularity_iteration.common.blockentity.mio_icif_wire;
import com.miophas.singularity_iteration.core.api.energy.EnergyNodeRegistry;
import com.miophas.singularity_iteration.core.api.energy.ICableTier;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.api.machine.IJadeDisplayDelegate;
import com.miophas.singularity_iteration.core.api.machine.IGeneratorBlock;
import com.miophas.singularity_iteration.core.api.machine.IEnergyContainerBlock;
import com.miophas.singularity_iteration.core.api.machine.IProducerBlock;
import com.miophas.singularity_iteration.core.api.energy.storage.EUApi;
import com.miophas.singularity_iteration.core.api.energy.storage.IEUEnergyStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.ui.ProgressStyle;
import com.miophas.singularity_iteration.common.blockentity.producer.mio_icif_chunk_loader;
import java.util.Locale;
import java.util.NoSuchElementException;

/**
 * Jade provider for the EU energy storage display.
 * It shows EU as a progress bar, in the same style as the FE display.
 */
@SuppressWarnings("null")
public enum EUEnergyStorageProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    INSTANCE;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("mio_icif", "eu_energy_storage");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();

        if (data.contains("Energy") && data.contains("MaxEnergy")) {
            long energy = data.getLong("Energy");
            long maxEnergy = data.getLong("MaxEnergy");

            if (maxEnergy > 0) {
                IElementHelper helper = IElementHelper.get();

                float ratio = (float) energy / (float) maxEnergy;

                String currentStr = ChatFormatting.WHITE + formatEnergy(energy) + " EU";
                String maxStr = formatEnergy(maxEnergy) + " EU";

                Component text = Component.translatable("jade.mio_icif.energy", currentStr, maxStr);

                ProgressStyle progressStyle = helper.progressStyle()
                        .color(0xFF1FA2FF, 0xFF11598C);
                tooltip.add(helper.progress(ratio, text, progressStyle, BoxStyle.getNestedBox(), true));
            }
        }

        if (data.contains("Rated")) {
            String rated = Quantity.exact(data.getLong("Rated"));
            if (!data.contains("FlowOut")) tooltip.add(Component.translatable("jade.mio_icif.output_rated", rated));
            else if (data.contains("FlowIn"))
                tooltip.add(Component.translatable("jade.mio_icif.flow", Quantity.exact(data.getDouble("FlowIn"), 1), Quantity.exact(data.getDouble("FlowOut"), 1), rated));
            else tooltip.add(Component.translatable("jade.mio_icif.output_power", Quantity.exact(data.getDouble("FlowOut"), 1), rated));
        }

        if (data.contains("WorkPower")) {
            tooltip.add(Component.translatable("jade.mio_icif.work_power", Quantity.exact(data.getLong("WorkPower"))));
        }

        // 0.1.11.36 (chunk loader audit L-9): chunks held now, selected, the state and the EU it pays per tick
        if (data.contains("ChunkLoaderStatus")) {
            String[] names = mio_icif_chunk_loader.STATUS_NAMES;
            int status = data.getInt("ChunkLoaderStatus");
            String name = status >= 0 && status < names.length ? names[status] : "starting";
            tooltip.add(Component.translatable("jade.mio_icif.chunk_loader", data.getInt("ChunkLoaderHeld"), data.getInt("ChunkLoaderSelected"),
                Component.translatable("gui.mio_icif.chunk_loader.state." + name), Quantity.exact(data.getLong("ChunkLoaderCost"))));
        }

        if (data.contains("CableTier")) {
            // 优先使用"能量等级"编号显示（LV = 能量等级1，MV = 能量等级2 ……），
            // 若服务端未同步等级编号则回退为等级名称。
            // 0.1.11.30 (cable audit D-2): the number with the tier name the HUD and the guide use, and the rating as what it
            // is, the largest packet (it read "32 EU/t"; the unlimited tier printed Long.MAX_VALUE)
            String tierDisplay = tierText(data, "TierLevel", "CableTier", "PowerRating");
            Component tierText = Component.translatable("jade.mio_icif.cable_tier", tierDisplay);
            tooltip.add(tierText);
        }

        if (data.contains("DelegateTier")) {
            // 同样以"能量等级"编号显示，缺失时回退为等级名称。
            String delegateTierDisplay = tierText(data, "DelegateTierLevel", "DelegateTier", "DelegatePowerRating");
            Component delegateTierText = Component.translatable("jade.mio_icif.delegate_tier", delegateTierDisplay);
            tooltip.add(delegateTierText);
        }
    }

    /**
     * 将能量数值格式化为带 K/M/B/G 单位的短字符串，与 EU 电表显示风格保持一致。
     */
    private static String formatEnergy(long energy) {
        return Quantity.compact(energy);   // 0.1.11.367: was G for trillions, B, K
    }

    /**
     * Power hint for the tooltip. 0.1.11.446: a generator and a storage box show what the network measured at {@code port}, the
     * block the player looks at, in the last second, next to the rated output (they showed the rated output as if it were the
     * real one). An ordinary machine shows its use per tick.
     */
    private static void appendPower(CompoundTag data, BlockEntity blockEntity, BlockEntity port) {
        if (blockEntity instanceof mio_icif_chunk_loader loader) {
            data.putInt("ChunkLoaderStatus", loader.status());
            data.putInt("ChunkLoaderHeld", loader.getForcedChunkCount());
            data.putInt("ChunkLoaderSelected", loader.getLoadedChunkCount());
            data.putLong("ChunkLoaderCost", loader.getEnergyPerTickPaid());
            return;
        }
        if (blockEntity instanceof IGeneratorBlock generator) {
            long rated = blockEntity instanceof AbstractGeneratorBlockEntity machine ? machine.ratedOutput() : generator.getPowerOutput();
            var run = blockEntity instanceof AbstractGeneratorBlockEntity machine ? machine.runReport() : null;
            data.putLong("Rated", run == null ? rated : Math.max(rated, Math.round(run.rated())));   // a hot furnace, as its window says
            appendFlow(data, port, false);
        } else if (blockEntity instanceof IProducerBlock producer) {
            data.putLong("WorkPower", producer.getDisplayedEnergyPerTick());
        } else if (blockEntity instanceof IEnergyContainerBlock container) {
            data.putLong("Rated", container.getDischargeRate());
            appendFlow(data, port, true);
        }
    }

    /** Nothing when the block has no place in the network, or when its first second is not over. */
    private static void appendFlow(CompoundTag data, BlockEntity port, boolean both) {
        if (!(port.getLevel() instanceof ServerLevel level)) return;
        var engine = IndependentSiEnergy.current(level.getServer());
        if (engine == null) return;
        var flow = engine.readFlow(level, port.getBlockPos());
        if (flow.ticks() == 0) return;
        if (both) data.putDouble("FlowIn", flow.in());
        data.putDouble("FlowOut", flow.out());
    }

    /**
     * A machine registered with a dynamic tier (IC2 conversion-generator pattern) reports the
     * voltage tier it is producing right now, derived from its live source tier, instead of the
     * static cable tier it was built with. Every other machine shows the tier of the packets it sends or takes.
     */
    private static ICableTier currentTier(BlockEntity blockEntity, ICableTier fallback) {
        if (!EnergyNodeRegistry.dynamicTier(BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock()))
                || !(blockEntity instanceof AbstractEnergyBlockEntity energyBlock)) {
            return fallback;
        }
        int index = energyBlock.getSourceTier() - 1;
        var tiers = CableTier.allTiers();
        return index >= 0 && index < tiers.size() ? tiers.get(index) : fallback;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity blockEntity = accessor.getBlockEntity();
        if (blockEntity == null) {
            return;
        }

        if (blockEntity instanceof IJadeDisplayDelegate delegate) {
            BlockEntity target = delegate.getJadeDisplayTarget();
            if (target != null) {
                IEUEnergyStorage targetStorage = accessor.getLevel().getCapability(
                        EUApi.SIDED, target.getBlockPos(), accessor.getSide());
                if (targetStorage != null) {
                    data.putLong("Energy", targetStorage.getAmount());
                    data.putLong("MaxEnergy", targetStorage.getCapacity());
                }
                if (target instanceof AbstractEnergyBlockEntity energyBlock) {
                    var tier = currentTier(target, energyBlock.packetTier());
                    data.putString("CableTier", tier.getDisplayName());
                    data.putInt("TierLevel", tier.getTier() + 1);
                    data.putLong("PowerRating", tier.getPowerRating());
                }
                if (blockEntity instanceof AbstractEnergyBlockEntity delegateBlock) {
                    var delegateTier = delegateBlock.getEffectiveCableTier();
                    data.putString("DelegateTier", delegateTier.getDisplayName());
                    data.putInt("DelegateTierLevel", delegateTier.getTier() + 1);
                    data.putLong("DelegatePowerRating", delegateTier.getPowerRating());
                }
                appendPower(data, target, blockEntity);
                data.putBoolean("IsDisplayDelegate", true);
                return;
            }
        }

        IEUEnergyStorage energyStorage = accessor.getLevel().getCapability(
                EUApi.SIDED, blockEntity.getBlockPos(), accessor.getSide());

        if (energyStorage != null) {
            long energy = energyStorage.getAmount();
            long maxEnergy = energyStorage.getCapacity();

            data.putLong("Energy", energy);
            data.putLong("MaxEnergy", maxEnergy);
        }

        if (blockEntity instanceof AbstractEnergyBlockEntity energyBlock) {
            var tier = currentTier(blockEntity, energyBlock.packetTier());
            String tierName = tier.getDisplayName();
            data.putString("CableTier", tierName);
            data.putInt("TierLevel", tier.getTier() + 1);
            data.putLong("PowerRating", tier.getPowerRating());
        } else if (blockEntity instanceof mio_icif_wire wire) {
            var tier = wire.getCableTier();
            String tierName = tier.getDisplayName();
            data.putString("CableTier", tierName);
            data.putInt("TierLevel", tier.getTier() + 1);
            data.putLong("PowerRating", tier.getPowerRating());
        } else if (blockEntity instanceof IGeneratorBlock generator) {
            var tier = generator.getCableTier();
            String tierName = tier.getDisplayName();
            data.putString("CableTier", tierName);
            data.putInt("TierLevel", tier.getTier() + 1);
            data.putLong("PowerRating", tier.getPowerRating());
        }

        appendPower(data, blockEntity, blockEntity);
    }

    @Override
    public ResourceLocation getUid() {
        return ID;
    }

    /** "1 · LV (packets up to 32 EU)"; the name alone when the number is missing; "∞" for an unlimited tier. */
    private static String tierText(CompoundTag data, String levelKey, String nameKey, String ratingKey) {
        String name = data.getString(nameKey);
        String shown = name;
        try { shown = CableTier.getTier(name).getDisplayName(); } catch (NoSuchElementException unknown) { /* the stored name */ }
        String text = data.contains(levelKey) ? data.getInt(levelKey) + " · " + shown : shown;
        if (data.contains(ratingKey)) {
            long rating = data.getLong(ratingKey);
            String packet = rating >= Long.MAX_VALUE / 2 ? "∞" : Quantity.exact(rating);
            text += " " + Component.translatable("jade.mio_icif.tier_packet", packet).getString();
        }
        return text;
    }
}
