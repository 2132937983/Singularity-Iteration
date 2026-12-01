// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.compat.slashblade;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 0.1.11.239 (SlashBlade collab R1): the player's body in the collab blades' slash arts. With Player Animator installed
 * SlashBlade looks the body's motion up by the combo's id, in a map that has SlashBlade's own combos only, so in the collab
 * arts only the blade moved. This adds ours: the nano cut's own motion, and for the arts on a motion of SlashBlade the body
 * motion of the same frames. By reflection: SlashBlade's animation classes extend Player Animator's, which is not on the
 * compile path. Without Player Animator, or when a member is missing, the body stands as before.
 */
final class SiSlashBladeBody {
    private SiSlashBladeBody() {}

    private static final String PACKAGE = "mods.flammpfeil.slashblade.compat.playerAnim.";

    static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("playeranimator")) event.enqueueWork(SiSlashBladeBody::register);
    }

    @SuppressWarnings("unchecked")
    private static void register() {
        try {
            Class<?> overrider = Class.forName(PACKAGE + "PlayerAnimationOverrider");
            Class<?> motion = Class.forName(PACKAGE + "VmdAnimation");
            Constructor<?> create = motion.getConstructor(ResourceLocation.class, double.class, double.class, boolean.class);
            Method blendLegs = motion.getMethod("setBlendLegs", boolean.class);
            Map<ResourceLocation, Supplier<?>> map = (Map<ResourceLocation, Supplier<?>>) overrider.getMethod("getAnimation")
                .invoke(overrider.getMethod("getInstance").invoke(null));
            ResourceLocation slashBlade = SiSlashBladeContent.sb("model/pa/player_motion.vmd");
            put(map, create, blendLegs, "nano_cut", SiNanoBlade.BODY_MOTION, 0, SiNanoBlade.MOTION_FRAMES);
            for (var v : SiSlashBladeContent.Variant.values()) {
                put(map, create, blendLegs, "piezo_cleave" + v.suffix, slashBlade, 1600, 1693);
                put(map, create, blendLegs, "collapse_cut" + v.suffix, slashBlade, 1900, 1963);
                put(map, create, blendLegs, "event_horizon" + v.suffix, slashBlade, 2200, 2299);
            }
            Singularity_Iteration.LOGGER.info("SlashBlade collab blades: body motions on");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Singularity_Iteration.LOGGER.warn("SlashBlade collab blades: body motions off ({})", e.toString());
        }
    }

    private static void put(Map<ResourceLocation, Supplier<?>> map, Constructor<?> create, Method blendLegs, String combo,
                            ResourceLocation file, double start, double end) {
        map.put(SiSlashBladeContent.id(combo), () -> {
            try {
                return blendLegs.invoke(create.newInstance(file, start, end, false), false);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
