// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.render;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.block.environment.fluid.mio_icif_fluids;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.fluids.FluidStack;

@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class ClientFluidModels {
    private ClientFluidModels() {}

    public static FluidModel get(Fluid fluid) {
        return Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.defaultFluidState());
    }

    public static int tint(FluidModel model, FluidStack stack) {
        var tint = model.fluidTintSource();
        return tint == null ? -1 : tint.colorAsStack(stack);
    }

    @SubscribeEvent
    static void register(RegisterFluidModelsEvent event) {
        Identifier weed = Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "block/fluids/weed_ex_still");
        register(event, weed, weed, mio_icif_fluids.WEED_EX, mio_icif_fluids.WEED_EX_FLOWING);
        register(event, mio_icif_fluids.BIOGAS_STILL_TEXTURE, mio_icif_fluids.BIOGAS_FLOWING_TEXTURE, mio_icif_fluids.BIOGAS, mio_icif_fluids.BIOGAS_FLOWING);
        register(event, mio_icif_fluids.HOTWATER_STILL_TEXTURE, mio_icif_fluids.HOTWATER_FLOWING_TEXTURE, mio_icif_fluids.HOTWATER, mio_icif_fluids.HOTWATER_FLOWING);
        register(event, mio_icif_fluids.UNSTABLE_HOTWATER_STILL_TEXTURE, mio_icif_fluids.UNSTABLE_HOTWATER_FLOWING_TEXTURE,
            mio_icif_fluids.UNSTABLE_HOTWATER, mio_icif_fluids.UNSTABLE_HOTWATER_FLOWING);
        register(event, mio_icif_fluids.BIOMASS_STILL_TEXTURE, mio_icif_fluids.BIOMASS_FLOWING_TEXTURE, mio_icif_fluids.BIOMASS, mio_icif_fluids.BIOMASS_FLOWING);
        register(event, mio_icif_fluids.CONSTRUCTIONFOAM_STILL_TEXTURE, mio_icif_fluids.CONSTRUCTIONFOAM_FLOWING_TEXTURE,
            mio_icif_fluids.CONSTRUCTIONFOAM, mio_icif_fluids.CONSTRUCTIONFOAM_FLOWING);
        register(event, mio_icif_fluids.COOLANT_STILL_TEXTURE, mio_icif_fluids.COOLANT_FLOWING_TEXTURE, mio_icif_fluids.COOLANT, mio_icif_fluids.COOLANT_FLOWING);
        register(event, mio_icif_fluids.DISTILLEDWATER_STILL_TEXTURE, mio_icif_fluids.DISTILLEDWATER_FLOWING_TEXTURE,
            mio_icif_fluids.DISTILLEDWATER, mio_icif_fluids.DISTILLEDWATER_FLOWING);
        register(event, mio_icif_fluids.HOTCOOLANT_STILL_TEXTURE, mio_icif_fluids.HOTCOOLANT_FLOWING_TEXTURE,
            mio_icif_fluids.HOTCOOLANT, mio_icif_fluids.HOTCOOLANT_FLOWING);
        register(event, mio_icif_fluids.PAHOEHOELAVA_STILL_TEXTURE, mio_icif_fluids.PAHOEHOELAVA_STILL_TEXTURE,
            mio_icif_fluids.PAHOEHOELAVA, mio_icif_fluids.PAHOEHOELAVA_FLOWING);
        register(event, mio_icif_fluids.STEAM_STILL_TEXTURE, mio_icif_fluids.STEAM_STILL_TEXTURE, mio_icif_fluids.STEAM, mio_icif_fluids.STEAM_FLOWING);
        register(event, mio_icif_fluids.SUPERHEATEDSTEAM_STILL_TEXTURE, mio_icif_fluids.SUPERHEATEDSTEAM_STILL_TEXTURE,
            mio_icif_fluids.SUPERHEATEDSTEAM, mio_icif_fluids.SUPERHEATEDSTEAM_FLOWING);
        register(event, mio_icif_fluids.UUMATTER_STILL_TEXTURE, mio_icif_fluids.UUMATTER_FLOWING_TEXTURE, mio_icif_fluids.UUMATTER, mio_icif_fluids.UUMATTER_FLOWING);
        register(event, mio_icif_fluids.AIR_STILL_TEXTURE, mio_icif_fluids.AIR_FLOWING_TEXTURE, mio_icif_fluids.AIR, mio_icif_fluids.AIR_FLOWING);
        register(event, mio_icif_fluids.CRUDEOIL_STILL_TEXTURE, mio_icif_fluids.CRUDEOIL_FLOWING_TEXTURE, mio_icif_fluids.CRUDEOIL, mio_icif_fluids.CRUDEOIL_FLOWING);
        register(event, mio_icif_fluids.DIESELOIL_STILL_TEXTURE, mio_icif_fluids.DIESELOIL_FLOWING_TEXTURE, mio_icif_fluids.DIESELOIL, mio_icif_fluids.DIESELOIL_FLOWING);
    }

    private static void register(RegisterFluidModelsEvent event, Identifier still, Identifier flowing,
                                 Supplier<? extends Fluid> source, Supplier<? extends Fluid> flow) {
        var model = new FluidModel.Unbaked(new Material(still, true), new Material(flowing, true), null, null, null);
        event.register(model, source, flow);
    }
}
