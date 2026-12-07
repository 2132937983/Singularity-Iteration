package com.miophas.singularity_iteration.common.client.render;

import com.google.common.reflect.TypeToken;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SuitRenderState {
    private static final ContextKey<LivingEntity> WEARER =
        new ContextKey<>(Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "suit_wearer"));

    private SuitRenderState() {}

    public static @Nullable LivingEntity wearer(EntityRenderState state) {
        return state.getRenderData(WEARER);
    }

    @SubscribeEvent
    private static void register(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {}, (Entity entity, EntityRenderState state) -> {
            if (entity instanceof LivingEntity wearer) {
                state.setRenderData(WEARER, wearer);
            }
        });
    }
}
