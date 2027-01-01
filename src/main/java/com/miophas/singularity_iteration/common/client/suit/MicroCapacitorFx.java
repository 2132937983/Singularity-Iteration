package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.client.armament.Mounts;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.render.SiFxBuffers;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 0.1.11.346 (nano audit N4): the micro-capacitor lattice can be seen.
 * <ul>
 *   <li>A fine gold hexagon lattice on the piece that holds it, as bright as the piece is charged; full, it breathes slowly;
 *   empty, it is dark.</li>
 *   <li>Charging (the piece's energy rising), the gold fills the lattice from the bottom up with small currents running along
 *   the line; the moment it is full the lattice flashes, a gold ring opens round the piece and an amethyst chime sounds.</li>
 *   <li>A big drop at once (2 % of the piece or more in a tick): a few gold arcs run off the lattice to the core (or the
 *   middle of the piece) with a soft crackle.</li>
 *   <li>The tooltip of the piece shows its energy as a bar with the capacitor share in gold, and the line "of which
 *   micro-capacitor +N EU"; the visor energy row of the detail view marks the same share in gold.</li>
 *   <li>Mk.II: a lattice twice as dense, white gold, and a higher chime.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class MicroCapacitorFx {
    private MicroCapacitorFx() {}

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final double RANGE = 48;
    private static final float[] GOLD = {1F, 0.83F, 0.35F}, WHITE_GOLD = {1F, 0.95F, 0.77F};
    private static final int GOLD_RGB = 0xFFD45A;

    /** A drop of at least this share of the piece's capacity in one tick counts as a discharge. */
    public static final float DRAIN_SHARE = 0.02F;

    /** One capacitor piece of one player: last energy, its charge share, when it was last charging, full or drained. */
    private static final class Cell {
        long last = -1;
        float ratio;
        int tier;
        long chargingUntil = Long.MIN_VALUE, fullAt = Long.MIN_VALUE, drainAt = Long.MIN_VALUE;
    }

    private static final Int2ObjectOpenHashMap<Cell[]> CELLS = ClientState.perLevel(new Int2ObjectOpenHashMap<>());

    /** The capacitor share of a piece's capacity (0 without one). */
    public static float share(ItemStack piece) {
        long bonus = SuitModules.capacityBonus(piece);
        if (bonus <= 0 || !(piece.getItem() instanceof AbstractElectricArmor a)) return 0F;
        return Mth.clamp(bonus / (float) Math.max(1, a.getMaxEnergy(piece)), 0F, 1F);
    }

    /** True for a tick-to-tick energy drop big enough to show as a discharge. */
    public static boolean discharge(long before, long after, long max) {
        return before >= 0 && before - after >= Math.max(1L, (long) (max * DRAIN_SHARE));
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;
        long now = level.getGameTime();
        CELLS.int2ObjectEntrySet().removeIf(e -> !(level.getEntity(e.getIntKey()) instanceof Player));
        for (Player p : level.players()) {
            if (mc.player != null && p.distanceToSqr(mc.player) > RANGE * RANGE || p.isSpectator()) { CELLS.remove(p.getId()); continue; }
            Cell[] cells = null;
            for (int i = 0; i < SLOTS.length; i++) {
                ItemStack piece = p.getItemBySlot(SLOTS[i]);
                if (SuitModules.capacityBonus(piece) <= 0 || !(piece.getItem() instanceof AbstractElectricArmor a)) {
                    Cell[] old = CELLS.get(p.getId());
                    if (old != null) old[i] = null;
                    continue;
                }
                if (cells == null) cells = CELLS.computeIfAbsent(p.getId(), k -> new Cell[SLOTS.length]);
                Cell c = cells[i] == null ? (cells[i] = new Cell()) : cells[i];
                long max = Math.max(1, a.getMaxEnergy(piece)), e = SuitModules.energy(piece);
                c.tier = SuitModules.tier(piece, SuitModuleType.MICRO_CAPACITOR.id());
                c.ratio = Mth.clamp(e / (float) max, 0F, 1F);
                if (c.last >= 0 && e > c.last) c.chargingUntil = now + 20;
                if (c.last >= 0 && e >= max && c.last < max && now < c.chargingUntil) full(level, p, SLOTS[i], c, now);
                if (discharge(c.last, e, max) && now - c.drainAt > 10) {
                    c.drainAt = now;
                    level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), mio_icif_sounds.CORE_DISCHARGE.get(), SoundSource.PLAYERS, 0.12F, 1.8F, false);
                }
                c.last = e;
            }
            if (cells == null) CELLS.remove(p.getId());
        }
    }

    private static void full(ClientLevel level, Player p, EquipmentSlot slot, Cell c, long now) {
        c.fullAt = now;
        level.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4F, c.tier >= 2 ? 1.7F : 1.2F, false);
        if (PassiveModuleFx.strength() <= 0) return;
        double y = p.getY() + switch (slot) { case HEAD -> 1.65; case CHEST -> 1.15; case LEGS -> 0.65; default -> 0.15; };
        var dust = new DustParticleOptions(new Vector3f(c.tier >= 2 ? WHITE_GOLD : GOLD), 0.6F);
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI * 2 / 18;
            level.addParticle(dust, p.getX() + Math.cos(a) * 0.35, y, p.getZ() + Math.sin(a) * 0.35, Math.cos(a) * 0.15, 0, Math.sin(a) * 0.15);
        }
    }

    // ---- the lattice on the model

    /** A face rectangle of a part (model space, y down, front = -z): x0..x1, y0..y1, the front and back depth. */
    private record Face(float x0, float x1, float y0, float y1, float front, float back) { }

    private static final Face HEAD = new Face(-0.3125F, 0.3125F, -0.5625F, 0.0625F, -0.317F, 0.317F);
    private static final Face BODY = new Face(-0.3125F, 0.3125F, -0.0625F, 0.8125F, -0.192F, 0.192F);
    private static final Face LEG = new Face(-0.156F, 0.156F, -0.03F, 0.6F, -0.161F, 0.161F);
    private static final Face BOOT = new Face(-0.1875F, 0.1875F, 0.5F, 0.8125F, -0.192F, 0.192F);

    /** Hexagon edges (x0, y0, x1, y1, centre height share from the bottom) inside a face, cached per face and cell size. */
    private static final Map<String, float[][]> GRIDS = ClientState.perReload(new HashMap<>());

    private static float[][] grid(Face f, float r) {
        return GRIDS.computeIfAbsent(f.hashCode() + ":" + r, k -> {
            List<float[]> out = new ArrayList<>();
            float dx = r * (float) Math.sqrt(3), dy = r * 1.5F, h = f.y1() - f.y0();
            int row = 0;
            for (float cy = f.y0(); cy < f.y1() + r; cy += dy, row++) {
                for (float cx = f.x0() - (row % 2 == 1 ? dx / 2 : 0); cx < f.x1() + dx; cx += dx) {
                    for (int j = 0; j < 6; j++) {
                        double a0 = Math.PI / 3 * j + Math.PI / 6, a1 = a0 + Math.PI / 3;
                        float x0 = cx + r * 0.92F * (float) Math.cos(a0), y0 = cy + r * 0.92F * (float) Math.sin(a0);
                        float x1 = cx + r * 0.92F * (float) Math.cos(a1), y1 = cy + r * 0.92F * (float) Math.sin(a1);
                        if (Math.min(x0, x1) < f.x0() || Math.max(x0, x1) > f.x1() || Math.min(y0, y1) < f.y0() || Math.max(y0, y1) > f.y1()) continue;
                        out.add(new float[]{x0, y0, x1, y1, Mth.clamp((f.y1() - cy) / h, 0F, 1F)});
                    }
                }
            }
            return out.toArray(new float[0][]);
        });
    }

    public static final class Layer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
        public Layer(RenderLayerParent<T, M> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                           float partial, float ageInTicks, float headYaw, float headPitch) {
            Cell[] cells = CELLS.get(entity.getId());
            float k = PassiveModuleFx.strength();
            if (cells == null || k <= 0 || entity.isInvisible()) return;
            double time = entity.level().getGameTime() + partial;
            VertexConsumer vc = SiFxBuffers.glow(buffers);
            M model = getParentModel();
            for (int i = 0; i < SLOTS.length; i++) {
                Cell c = cells[i];
                if (c == null) continue;
                switch (SLOTS[i]) {
                    case HEAD -> part(entity, model, pose, vc, model.head, HEAD, c, time, k, true);
                    case CHEST -> part(entity, model, pose, vc, model.body, BODY, c, time, k, true);
                    case LEGS -> { part(entity, model, pose, vc, model.rightLeg, LEG, c, time, k, false); part(entity, model, pose, vc, model.leftLeg, LEG, c, time, k, false); }
                    default -> { part(entity, model, pose, vc, model.rightLeg, BOOT, c, time, k, false); part(entity, model, pose, vc, model.leftLeg, BOOT, c, time, k, false); }
                }
            }
        }

        private static void part(LivingEntity who, HumanoidModel<?> model, PoseStack pose, VertexConsumer vc, ModelPart part, Face f, Cell c, double time, float k, boolean core) {
            if (!part.visible) return;
            Mounts.Plates on = Mounts.plates(who, model, part);
            boolean mk2 = c.tier >= 2;
            float[] col = mk2 ? WHITE_GOLD : GOLD;
            float r = mk2 ? 0.047F : 0.0875F, w = mk2 ? 0.0045F : 0.006F;
            boolean charging = time < c.chargingUntil && c.ratio < 1F;
            float sinceFull = (float) (time - c.fullAt), sinceDrain = (float) (time - c.drainAt);
            float flash = sinceFull >= 0 && sinceFull < 6 ? 1F - sinceFull / 6F : 0F;
            float breathe = c.ratio >= 0.999F ? 0.75F + 0.25F * Mth.sin((float) time * 0.11F) : 1F;
            float base = 0.55F * c.ratio * breathe;
            for (int side = -1; side <= 1; side += 2) {
                float face = side < 0 ? f.front() : f.back();
                for (float[] e : grid(f, r)) {
                    float a = charging ? (e[4] <= c.ratio ? 0.6F : 0.08F) : base;
                    a = Math.max(a, flash) * k;
                    float z = a < 0.02F ? Float.NaN : on.on(2, side, (e[0] + e[2]) / 2, (e[1] + e[3]) / 2, face);
                    if (Float.isNaN(z)) continue;
                    float[] cc = flash > 0.3F ? WHITE_GOLD : col;
                    seg(vc, on.at(pose, (e[1] + e[3]) / 2), e[0], e[1], e[2], e[3], z, w, cc, a);
                }
                // charging: small currents running along the fill line
                if (charging) {
                    float y = f.y1() - (f.y1() - f.y0()) * c.ratio;
                    for (int j = 0; j < 3; j++) {
                        float u = (float) ((time * 0.06 + j * 0.37) % 1.0);
                        float x = Mth.lerp(u, f.x0(), f.x1());
                        seg(vc, on.at(pose, y), x - 0.02F, y, x + 0.02F, y, on.out(2, side, x, y, face) + side * 0.002F, 0.012F, WHITE_GOLD, 0.9F * k);
                    }
                }
            }
            // a discharge: jagged arcs from the lattice to the core (chest) or the middle of the piece
            if (sinceDrain >= 0 && sinceDrain < 7) {
                float a = (1 - sinceDrain / 7F) * k;
                RandomSource rs = RandomSource.create(c.drainAt * 31 + (long) (sinceDrain / 2));
                float tx = 0, ty = core && f == BODY ? 0.3F : (f.y0() + f.y1()) / 2;
                for (int j = 0; j < 5; j++) {
                    float px = Mth.lerp(rs.nextFloat(), f.x0(), f.x1()), py = Mth.lerp(rs.nextFloat(), f.y0(), f.y1());
                    float reach = Math.min(1F, sinceDrain / 3F + 0.35F);
                    float lx = px, ly = py;
                    for (int s = 1; s <= 5; s++) {
                        float u = s / 5F * reach;
                        float nx = Mth.lerp(u, px, tx) + (s < 5 ? (rs.nextFloat() - 0.5F) * 0.05F : 0);
                        float ny = Mth.lerp(u, py, ty) + (s < 5 ? (rs.nextFloat() - 0.5F) * 0.05F : 0);
                        seg(vc, on.at(pose, (ly + ny) / 2), lx, ly, nx, ny, on.out(2, -1, (lx + nx) / 2, (ly + ny) / 2, f.front()) - 0.004F, 0.01F, GOLD, a);
                        lx = nx;
                        ly = ny;
                    }
                }
            }
        }

        /** A thin quad from (x0, y0) to (x1, y1) lying in the face plane at depth z. */
        private static void seg(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, float w, float[] c, float a) {
            float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
            if (len < 1.0E-5F) return;
            float nx = -dy / len * w / 2, ny = dx / len * w / 2;
            float al = Mth.clamp(a, 0F, 1F);
            vc.addVertex(m, x0 + nx, y0 + ny, z).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, x1 + nx, y1 + ny, z).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, x1 - nx, y1 - ny, z).setColor(c[0], c[1], c[2], al);
            vc.addVertex(m, x0 - nx, y0 - ny, z).setColor(c[0], c[1], c[2], al);
        }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new Layer<>(renderer));
        }
    }

    // ---- the tooltip: the energy bar with the capacitor share in gold

    /** Cells of the tooltip bar. */
    public static final int BAR = 20;

    /** The bar cell from which the capacitor share starts (the last {@code round(share * BAR)} cells, at least one). */
    public static int goldFrom(float share, int cells) {
        if (share <= 0) return cells;
        return Mth.clamp(cells - Math.max(1, Math.round(share * cells)), 0, cells - 1);
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        float share = share(stack);
        if (share <= 0 || !(stack.getItem() instanceof AbstractElectricArmor a)) return;
        List<Component> lines = event.getToolTip();
        int at = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).getContents() instanceof TranslatableContents t && "tooltip.mio_icif.armor.energy".equals(t.getKey())) { at = i; break; }
        }
        if (at < 0) return;
        long max = Math.max(1, a.getMaxEnergy(stack)), e = SuitModules.energy(stack);
        int filled = Math.round(Mth.clamp(e / (float) max, 0F, 1F) * BAR), gold = goldFrom(share, BAR);
        MutableComponent bar = Component.literal("");
        for (int i = 0; i < BAR; i++) {
            boolean on = i < filled;
            int rgb = i >= gold ? (on ? GOLD_RGB : 0x6B5A28) : (on ? 0x39E6FF : 0x3A414C);
            bar.append(Component.literal("▌").withStyle(s -> s.withColor(TextColor.fromRgb(rgb))));
        }
        lines.add(at + 1, bar);
        lines.add(at + 2, Component.translatable("tooltip.mio_icif.capacitor_share", SuitModules.capacityBonus(stack))
            .withStyle(s -> s.withColor(TextColor.fromRgb(GOLD_RGB))));
    }
}
