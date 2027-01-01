// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.advent;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.advent.Route;
import com.miophas.singularity_iteration.common.advent.Welcome;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryPieceEntity;
import com.miophas.singularity_iteration.common.client.render.FxBudget;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.network.SuitWishPacket;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Map;
import java.util.function.IntPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.463: who is being dressed, and with what. Everything that draws worn armour asks here what of it is there already. */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Fittings {
    private Fittings() {}

    private static final Int2ObjectOpenHashMap<Fitting[]> OPEN = ClientState.perLevel(new Int2ObjectOpenHashMap<>());
    private static final EntityState<Fitting> OF = EntityState.perLife();
    private static long frame;
    private static boolean level;

    @SubscribeEvent
    static void stage(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            frame++;
            level = true;
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) level = false;
    }

    private static int told = -1;
    static { ClientState.onSessionEnd(() -> told = -1); }

    /** Tells the server how this player wants his suit to come, once, and again when he changes it. */
    @SubscribeEvent
    static void tell(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        int wish = FcsClientConfig.suitUpStyle().ordinal();
        if (wish == told || mc.player == null || mc.getConnection() == null || !mc.getConnection().hasChannel(SuitWishPacket.TYPE)) return;
        told = wish;
        PacketDistributor.sendToServer(new SuitWishPacket(wish));
    }

    static long frame() { return frame; }

    /** The level is being drawn, not an inventory. */
    public static boolean inLevel() { return level; }

    /** The fitting of a piece of armour. */
    public static Fitting of(ArmoryPieceEntity piece) { return OF.getOrCreate(piece, () -> new Fitting(piece)); }

    private static HumanoidModel<LivingEntity> inner, outer;
    static { ClientState.onReload(() -> inner = outer = null); }

    /** The plain armour model for a slot, with only what belongs to the slot in sight. */
    static HumanoidModel<LivingEntity> base(EquipmentSlot slot) {
        if (outer == null) {
            var models = Minecraft.getInstance().getEntityModels();
            inner = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
            outer = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
        }
        HumanoidModel<LivingEntity> m = slot == EquipmentSlot.LEGS ? inner : outer;
        m.setAllVisible(false);
        m.head.visible = m.hat.visible = slot == EquipmentSlot.HEAD;
        m.body.visible = slot == EquipmentSlot.CHEST || slot == EquipmentSlot.LEGS;
        m.rightArm.visible = m.leftArm.visible = slot == EquipmentSlot.CHEST;
        m.rightLeg.visible = m.leftLeg.visible = slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
        m.crouching = m.young = false;
        return m;
    }

    /** Once a tick from each piece under way. */
    public static void tick(ArmoryPieceEntity piece) {
        Entity target = piece.target();
        if (target == null) return;
        Bodies.tick(target);
        if (piece.piece().isArmor() && target instanceof LivingEntity wearer) {
            Fitting f = of(piece);
            if (f.way == null) f.ready(wearer, 2 - FxBudget.tier(target.position()));      // who is not seen is heard
        }
        if (piece.isReturn() || !piece.piece().isArmor()) return;
        Fitting[] row = OPEN.computeIfAbsent(target.getId(), k -> new Fitting[ArmoryPiece.VALUES.length]);
        row[piece.piece().ordinal()] = of(piece);
    }

    public static boolean dressing(Entity e) { return !OPEN.isEmpty() && OPEN.containsKey(e.getId()); }

    /** The piece that comes, or closes, in {@code slot} of {@code e}. */
    @Nullable
    public static Fitting at(LivingEntity e, EquipmentSlot slot) {
        if (OPEN.isEmpty()) return null;
        Fitting[] row = OPEN.get(e.getId());
        if (row == null) return null;
        int i = ArmoryPiece.of(slot).ordinal();
        Fitting f = row[i];
        if (f == null || !f.piece.isRemoved()) return f;
        row[i] = null;
        for (Fitting other : row) if (other != null) return null;
        OPEN.remove(e.getId());
        return null;
    }

    /** The piece in {@code slot} is worn and closes: it is not whole yet. */
    public static boolean closing(LivingEntity e, EquipmentSlot slot, float partial) {
        Fitting f = at(e, slot);
        return f != null && f.closing(e) && f.left(partial) > 0;
    }

    /** Ticks until the piece in {@code slot} is closed; 0 when it is. */
    public static float left(LivingEntity e, EquipmentSlot slot) {
        Fitting f = at(e, slot);
        return f == null || !f.closing(e) ? 0 : Math.max(0, f.left(0));
    }

    /** {@code all} without what is still on its way. */
    public static Map<String, float[][]> worn(LivingEntity e, EquipmentSlot slot, Map<String, float[][]> all, float partial) {
        Fitting f = at(e, slot);
        return f == null || f.baked == null && f.worn == null || !f.closing(e) ? all : f.home(all, f.piece.since(partial));
    }

    /** 0.1.12: which components of the model in {@code slot} are home; null: all of them. */
    @Nullable
    public static IntPredicate whole(LivingEntity e, EquipmentSlot slot, float partial) {
        Fitting f = at(e, slot);
        if (f == null || !f.closing(e) || f.left(partial) <= 0) return null;
        float t = f.piece.since(partial);
        return source -> f.home(source, t);
    }

    /**
     * 0.1.12: how much {@code e} goes to meet what comes ({@link Welcome#ask}), and the blows that it has felt since the last time. False: nothing of ours is on its way to it.
     */
    public static boolean welcome(LivingEntity e, float partial, float[] meet, @Nullable Welcome.Blow blow) {
        Fitting[] row = OPEN.isEmpty() ? null : OPEN.get(e.getId());
        if (row == null) return false;
        boolean ours = false;
        for (Fitting f : row) {
            if (f == null || f.piece.isRemoved() || f.welcome == null || !f.forged()) continue;
            ours = true;
            float t = f.piece.since(partial);
            f.welcome.ask(t, meet);
            if (blow != null) f.land(t, blow);
        }
        return ours;
    }

    /** Whether the quantum piece in {@code slot} shows the second shell. {@code chest}: what the worn chestplate says; a piece that still closes keeps the one it came in. */
    public static boolean eclipse(LivingEntity e, EquipmentSlot slot, boolean chest) {
        Fitting f = at(e, slot);
        return f != null && f.closing(e) ? f.piece.plan().route() == Route.ECLIPSE : chest;
    }

    /** Armour without parts of its own is drawn by its fitting until it is whole. */
    public static boolean hides(LivingEntity e, EquipmentSlot slot, float partial) {
        Fitting f = at(e, slot);
        return f != null && f.way != null && f.baked == null && f.worn == null && f.closing(e) && f.left(partial) > 0;
    }

    private static final EntityState<Long> CAUGHT = EntityState.perLife();

    /** A tool or a weapon came into the hand of its wearer now. */
    public static void caught(ArmoryPieceEntity piece) {
        if (piece.target() != null) CAUGHT.put(piece.target(), piece.target().level().getGameTime());
    }

    /** Ticks since something flew into a hand of {@code e}; endless when it was long ago. */
    public static float sinceCaught(Entity e, float partial) {
        Long at = CAUGHT.get(e);
        return at == null ? Float.POSITIVE_INFINITY : e.level().getGameTime() - at + partial;
    }
}
