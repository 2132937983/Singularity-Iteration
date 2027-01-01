// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.client.suit.flight.Flyers;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.advent.Bodies;
import com.miophas.singularity_iteration.common.client.advent.Fittings;
import com.miophas.singularity_iteration.common.client.render.BakedArmorModel;
import com.miophas.singularity_iteration.common.suit.SuitPalette;
import com.miophas.singularity_iteration.core.prefab.flight.JetpackFlightController;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.HumanoidArm;

/**
 * 0.1.10.30: the light of the worn nano and quantum suits (S-1 of the visuals proposal): what gives light on a suit is its energy.
 *
 * <p>Colour and strength follow {@link SuitGlowRules}: the palette accent or the suit's own light colour, amber and red as the charge falls, dark when empty, breathing, a heartbeat
 * at low charge, a flicker when hit, brighter with thrust, an energy band down the body, and a power-on sweep from the chest core when a charged piece comes on (put on, suit-up of
 * the Armory, charged from empty). 0.1.11.469: the lamps are faces of the suit itself; {@link #lamp} tells whoever draws it how bright each of them is.
 *
 * <p>The layer is added to players, armour stands, Wingmen and the holo display mannequin: it is where a body that is drawn says where it stands, for what is on its way to it
 * ({@link Bodies}) and for the light of its nozzles ({@link QuantumFlight}). Client options {@code suit_visuals.suit_glow} and {@code suit_glow_strength}.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SuitGlowLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    /** Glowing pieces: item id path -> baked model name. */
    private static final Map<String, String> PIECES = Map.of(
        "armor/item_armor_nano_helmet", "nano_helmet", "armor/item_armor_nano_chestplate", "nano_chestplate",
        "armor/item_armor_nano_leggings", "nano_leggings", "armor/item_armor_nano_boots", "nano_boots",
        "armor/item_armor_quantum_helmet", "quantum_helmet", "armor/item_armor_quantum_chestplate", "quantum_chestplate",
        "armor/item_armor_quantum_leggings", "quantum_leggings", "armor/item_armor_quantum_boots", "quantum_boots");
    private static final Map<String, BakedArmorModel> MODELS = ClientState.perReload(new HashMap<>());
    private static final EntityState<Power> POWER = EntityState.kept();
    /** 0.1.10.31 (S-9): the last energy weapon shot per entity id: {right hand 1/0, power x 1000, nano time}. */
    private static final Map<Integer, long[]> SHOTS = ClientState.perLevel(new HashMap<>());
    /** The chest core (model pixels): the power-on sweep starts here. */
    private static final float CORE_X = 0F, CORE_Y = 4F, CORE_Z = -2.5F;
    /** What lies before this on a helmet is its visor. */
    private static final float VISOR = -3.5F;

    public SuitGlowLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new SuitGlowLayer<>(renderer));
        }
        if (event.getRenderer(EntityType.ARMOR_STAND) instanceof LivingEntityRenderer renderer && renderer.getModel() instanceof HumanoidModel) {
            renderer.addLayer(new SuitGlowLayer(renderer));
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partial, float age, float headYaw, float headPitch) {
        Bodies.note(getParentModel(), pose, entity, partial);      // 0.1.11.463: where its parts go, while it is being dressed
        QuantumFlight.flames(getParentModel(), pose, entity, partial);
    }

    /**
     * The light of one worn piece in this picture. {@code own}: in the colour it was built with; then {@code colour} has nothing to say. {@code visor}: seconds since the visor began
     * to light up from its middle (0.1.10.32, S-8), below 0: it does not. {@code right}, {@code left}: how much brighter the arm is that has just fired an energy weapon (0.1.10.31, S-9).
     */
    public record Lamp(int colour, boolean own, float strength, float seconds, float since, int way, float visor, float right, float left) {
        /** What a lamp gives at a place of the standing model (pixels, y down from the neck), 1: what it is built for. */
        public float at(float x, float y, float z) {
            float dx = x - CORE_X, dy = y - CORE_Y, dz = z - CORE_Z;
            float sweep = visor < 0 || y > 0 || z > VISOR ? 1 : SuitFxRules.visor(Math.abs(x), visor);
            return strength * sweep * (1 + SuitGlowRules.band(y, seconds)) * SuitGlowRules.wake(way, (float) Math.sqrt(dx * dx + dy * dy + dz * dz), since, 0);
        }

        /** How much brighter the lamps on a bone are than those of the rest. */
        public float on(String bone) { return bone.equals("forearm_r") || bone.equals("hand_r") ? right : bone.equals("forearm_l") || bone.equals("hand_l") ? left : 1; }
    }

    /** Baked model name of a glowing piece, else null. */
    @Nullable
    public static String modelOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return Singularity_Iteration.MOD_ID.equals(id.getNamespace()) ? PIECES.get(id.getPath()) : null;
    }

    /** 0.1.11.463: the colour of the light of a glowing piece, -1 for any other. */
    public static int accent(ItemStack stack) {
        String model = modelOf(stack);
        if (model == null) return -1;
        SuitPalette palette = SuitPalette.of(stack);
        return (palette != null ? palette.accent() : model.startsWith("nano") ? SuitGlowRules.NANO : SuitGlowRules.QUANTUM) & 0xFFFFFF;
    }

    /** Charge 0..1 of an electric piece (1 for a piece without a battery). */
    public static float charge(ItemStack stack) {
        if (!(stack.getItem() instanceof AbstractElectricArmor armor)) return 1F;
        long max = armor.getMaxEnergy(stack);
        return max <= 0 ? 0F : (float) Math.min(1.0, armor.getEnergy(stack) / (double) max);
    }

    /** The light of the piece in {@code slot} of {@code entity}; null: its lamps are out. */
    @Nullable
    public static Lamp lamp(LivingEntity entity, EquipmentSlot slot, float partial) {
        ItemStack stack = entity.getItemBySlot(slot);
        String model = modelOf(stack);
        if (model == null || !FcsClientConfig.suitGlow()) return null;
        float charge = charge(stack), since = since(entity, slot), seconds = (entity.tickCount + partial) / 20F;
        float strength = SuitGlowRules.strength(charge, seconds, entity.hurtTime, boost(entity, partial), entity.getId() & 255)
            * FcsClientConfig.suitGlowStrength() * (entity instanceof WingmanEntity w ? w.anim.light(partial) : 1F);   // 0.1.11.450: a dead core lights nothing
        if (strength <= 0.01F) return null;
        SuitPalette palette = SuitPalette.of(stack);
        int built = model.startsWith("nano") ? SuitGlowRules.NANO : SuitGlowRules.QUANTUM;
        float visor = -1F;
        if (slot == EquipmentSlot.HEAD && FcsClientConfig.suitGimmicks()) {
            visor = SuitBoot.visorSince(entity);
            if (visor < 0 && since >= 0 && since < (SuitFxRules.VISOR_HALF + 2F) / SuitFxRules.VISOR_SPEED) visor = since;
        }
        // 0.1.11.347: thermal camouflage cools the seams toward violet (and dims them sneaking); a spotted flash is red
        int colour = ThermalCamoFx.tint(entity, SuitGlowRules.colour(palette != null ? palette.accent() : built, charge));
        return new Lamp(colour, colour == built, 1.08F * strength * ThermalCamoFx.dim(entity), seconds, since, way(entity, slot, model, since), visor,
            slot == EquipmentSlot.CHEST ? fist(entity, true) : 1, slot == EquipmentSlot.CHEST ? fist(entity, false) : 1);
    }

    /** 0.1.11.467: how the light of a piece comes on ({@link SuitGlowRules#wake}); only asked while it does. */
    private static int way(LivingEntity entity, EquipmentSlot slot, String model, float since) {
        if (since < 0 || since > SuitGlowRules.WAKE_SECONDS) return SuitGlowRules.FRONT;
        if (model.startsWith("nano")) return SuitGlowRules.CELLS;
        return Fittings.eclipse(entity, slot, SuitShell.apex(entity)) ? SuitGlowRules.TOTALITY : SuitGlowRules.WAVE;
    }

    /** Thrust 0..1 of the wearer (Special Maneuver throttle, jetpack flight). */
    private static float boost(LivingEntity entity, float partial) {
        if (entity instanceof WingmanEntity w) return w.anim.thrust(partial) * Math.min(1F, (float) w.getDeltaMovement().length());
        if (!(entity instanceof Player player)) return 0F;
        if (Flyers.inManeuver(player)) return Flyers.throttleOf(player, partial);
        return JetpackFlightController.isFlying(player) ? 0.5F : 0F;
    }

    /** Seconds since the electric piece in {@code slot} came on, -1 when that was long ago (see {@link #power}). */
    static float since(LivingEntity entity, EquipmentSlot slot) {
        ItemStack stack = entity.getItemBySlot(slot);
        return power(entity, slot, stack.getItem() instanceof AbstractElectricArmor && charge(stack) > 0 ? stack.getItem() : null);
    }

    /** Seconds since the piece in {@code slot} went out (it ran empty or was taken off), -1 when it did not. Ask {@link #since} first. */
    static float sinceOff(LivingEntity entity, EquipmentSlot slot) {
        Power p = POWER.get(entity);
        long at = p == null ? 0 : p.offAt[slot.getIndex()];
        return at == 0L ? -1F : (System.currentTimeMillis() - at) / 1000F;
    }

    /**
     * Seconds since the piece in {@code slot} came on (-1 when it came on before this entity was first seen, or no sweep):
     * a charged glowing piece that was not there (or was empty) the frame before starts the power-on sweep.
     */
    private static float power(LivingEntity entity, EquipmentSlot slot, @Nullable Item on) {
        Power p = POWER.getOrCreate(entity, () -> new Power());
        int i = slot.getIndex();
        long now = System.currentTimeMillis();
        if (p.item[i] != on) {
            p.onAt[i] = on != null && p.seen[i] ? now : 0L;
            p.offAt[i] = on == null && p.seen[i] ? now : 0L;
            p.item[i] = on;
        }
        p.seen[i] = true;
        return p.onAt[i] == 0L ? -1F : (now - p.onAt[i]) / 1000F;
    }

    private static final class Power {
        final Item[] item = new Item[4];
        final long[] onAt = new long[4], offAt = new long[4];
        final boolean[] seen = new boolean[4];
    }

    /** 0.1.10.32 (A-5): the suit boot runs the power-on sweep of every worn piece again. */
    static void restartPower(LivingEntity entity) {
        Power p = POWER.get(entity);
        if (p == null) return;
        long now = System.currentTimeMillis();
        for (int i = 0; i < 4; i++) if (p.item[i] != null) p.onAt[i] = now;
    }

    /** The model of a piece by its name ({@link #modelOf}). */
    public static BakedArmorModel model(String name) { return MODELS.computeIfAbsent(name, BakedArmorModel::new); }

    /** 0.1.10.31 (S-9): an energy weapon shot of {@code shooter} (from the shot effect, every client). */
    public static void fired(LivingEntity shooter, boolean mainHand, float power) {
        boolean right = mainHand == (shooter.getMainArm() == HumanoidArm.RIGHT);
        long now = System.nanoTime();
        if (SHOTS.size() > 32) SHOTS.values().removeIf(s -> now - s[2] > 1_000_000_000L);
        SHOTS.put(shooter.getId(), new long[]{right ? 1 : 0, Math.round(power * 1000), now});
    }

    /** How much brighter a hand is after its shot ({@link SuitGlowRules#fist}), 1: as the rest. */
    private static float fist(LivingEntity entity, boolean right) {
        long[] shot = SHOTS.get(entity.getId());
        return shot == null || shot[0] != (right ? 1 : 0) ? 1 : 1 + 1.6F * SuitGlowRules.fist((System.nanoTime() - shot[2]) / 1.0E9F, shot[1] / 1000F);
    }
}
