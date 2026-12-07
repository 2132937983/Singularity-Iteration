package com.miophas.singularity_iteration.common.integration.jade;

import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Kinetic_Generator_elc;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Stirling_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Water_Kinetic_Generator;
import com.miophas.singularity_iteration.common.blockentity.kuentity.kugenerator.mio_icif_Wind_Kinetic_Generator;
import com.miophas.singularity_iteration.core.api.kinetic.IKineticStorage;
import com.miophas.singularity_iteration.core.api.kinetic.KUCapabilities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade provider that shows KU kinetic storage.
 * It follows the EUEnergyStorageProvider implementation.
 * It shows KU information for storage blocks and generator blocks.
 */
@SuppressWarnings("null")
public enum KUKineticStorageProvider implements IServerDataProvider<BlockAccessor> {

    INSTANCE;

    public static final Identifier ID = Identifier.fromNamespaceAndPath("siteration", "ku_kinetic_storage");

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity blockEntity = accessor.getBlockEntity();
        if (blockEntity == null) {
            return;
        }

        // Check for a wind kinetic generator.
    if (blockEntity instanceof mio_icif_Wind_Kinetic_Generator windGen) {
            data.putBoolean("IsGenerator", true);
            data.putInt("CurrentOutput", windGen.getCurrentKineticOutput());
            return;
        }
        
        // Check for a water kinetic generator.
    if (blockEntity instanceof mio_icif_Water_Kinetic_Generator waterGen) {
            data.putBoolean("IsGenerator", true);
            data.putInt("CurrentOutput", waterGen.getCurrentKineticOutput());
            return;
        }
        
        // 检查是否是电力动能量
    if (blockEntity instanceof mio_icif_Kinetic_Generator_elc elcGen) {
            data.putBoolean("IsGenerator", true);
            data.putInt("CurrentOutput", elcGen.getKineticGeneration());
            return;
        }
        
        // 检查是否是斯特林动能发生机
        if (blockEntity instanceof mio_icif_Stirling_Kinetic_Generator stirlingGen) {
            data.putBoolean("IsGenerator", true);
            // 斯特林动能发生机每次操作产生固定12 KU，如果正在工作就显示12
            int output = stirlingGen.isWorking() ? mio_icif_Stirling_Kinetic_Generator.KU_PER_OPERATION : 0;
            data.putInt("CurrentOutput", output);
            return;
        }

        // 普通动能存储方法
    IKineticStorage kineticStorage = accessor.getLevel().getCapability(KUCapabilities.KineticStorage.BLOCK, blockEntity.getBlockPos(), accessor.getSide());

        if (kineticStorage != null) {
            long kinetic = kineticStorage.getKineticStored();
            long maxKinetic = kineticStorage.getMaxKineticStored();

            data.putLong("Kinetic", kinetic);
            data.putLong("MaxKinetic", maxKinetic);
        }
    }

    @Override
    public Identifier getUid() {
        return ID;
    }

    /** What Jade shows. Since 26.1 a data provider may not also be a component provider; both use {@link #ID}. */
    public enum Client implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
        
            // Check for the generator type (shows the output rate).
        if (data.contains("IsGenerator") && data.getBooleanOr("IsGenerator", false)) {
                int output = data.getIntOr("CurrentOutput", 0);
                tooltip.add(Component.translatable("jade.siteration.kinetic.generating", output));
                return;
            }
        
            // Show the normal storage type.
        if (data.contains("Kinetic") && data.contains("MaxKinetic")) {
                int kinetic = data.getIntOr("Kinetic", 0);
                int maxKinetic = data.getIntOr("MaxKinetic", 0);

                if (maxKinetic > 0) {
                    tooltip.add(Component.translatable("jade.siteration.kinetic", kinetic, maxKinetic));
                }
            }
        }

        @Override
        public Identifier getUid() {
            return ID;
        }
    }
}
