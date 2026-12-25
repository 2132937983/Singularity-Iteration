package com.miophas.singularity_iteration.common.client.settings;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.ToolHudPlacement;
import com.miophas.singularity_iteration.common.client.screen.DspUi;
import com.miophas.singularity_iteration.common.settings.SettingsCard;
import com.miophas.singularity_iteration.common.settings.SettingsCardItem;
import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Fate;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Outcome;
import com.miophas.singularity_iteration.core.api.machine.IJadeDisplayDelegate;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.1.11.446: with a settings card in the hand, a panel beside the crosshair says before the click what the card would change on the
 * machine there: each setting with its value now and the new one. The server compares; the panel only draws. Use in the air opens
 * the card.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class SettingsHud {
    private SettingsHud() {}

    private static final String K = "hud.mio_icif.settings.";
    private static final int ASK_TICKS = 10, MOST = 8;
    private static int timer;
    private static long asked = Long.MIN_VALUE;

    private static ItemStack card(Minecraft mc) {
        for (InteractionHand hand : InteractionHand.values()) if (mc.player.getItemInHand(hand).getItem() instanceof SettingsCardItem) return mc.player.getItemInHand(hand);
        return ItemStack.EMPTY;
    }

    /** The machine in the crosshair, or null. */
    private static BlockPos target(Minecraft mc) {
        if (mc.level == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != BlockHitResult.Type.BLOCK) return null;
        BlockEntity be = mc.level.getBlockEntity(hit.getBlockPos());
        return be instanceof StatefulBlockEntity || be instanceof IJadeDisplayDelegate ? hit.getBlockPos() : null;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        SettingsCard card = card(mc) instanceof ItemStack held && !held.isEmpty() ? SettingsCardItem.read(held) : null;
        BlockPos pos = card == null || !card.factory() && card.current() == null ? null : target(mc);
        timer--;
        if (pos == null) return;
        if (timer > 0 && asked == pos.asLong()) return;
        timer = ASK_TICKS;
        asked = pos.asLong();
        PacketDistributor.sendToServer(new SettingsPackets.Look(pos));
    }

    @SubscribeEvent
    static void open(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide && event.getItemStack().getItem() instanceof SettingsCardItem && event.getEntity() == Minecraft.getInstance().player)
            Minecraft.getInstance().setScreen(new SettingsCardScreen(event.getHand()));
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CHAT, ResourceLocation.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "settings_hud"), SettingsHud::render);
    }

    private record Line(Component text, int color) {}

    /** The layer. */
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.player == null) return;
        ItemStack held = card(mc);
        BlockPos pos = held.isEmpty() ? null : target(mc);
        if (pos == null) return;
        List<Line> lines = new ArrayList<>();
        Component machine = mc.level.getBlockState(pos).getBlock().getName();
        SettingsCard card = SettingsCardItem.read(held);
        if (mc.player.isSecondaryUseActive() || !card.factory() && card.current() == null) {
            lines.add(new Line(machine, DspUi.TEXT));
            lines.add(new Line(Component.translatable(K + (mc.player.isSecondaryUseActive() ? "will_copy" : "copy_first")), DspUi.CYAN));
        } else {
            SettingsPackets.Seen seen = SettingsPackets.seen(pos, 2000);
            if (seen == null) return;
            lines.add(new Line(Component.translatable(K + "title", seen.from(), machine), DspUi.TEXT));
            lines(seen, card, lines);
        }
        draw(g, mc, lines);
    }

    /** The settings that change first, then the others in short. */
    private static void lines(SettingsPackets.Seen seen, SettingsCard card, List<Line> out) {
        if (seen.lines().isEmpty()) out.add(new Line(Component.translatable(K + "none"), DspUi.TEXT_DIM));
        List<Outcome> changes = seen.lines().stream().filter(o -> o.fate() == Fate.CHANGED).toList();
        for (Outcome o : changes.subList(0, Math.min(MOST, changes.size())))
            out.add(new Line(Component.translatable(K + "change", o.name(), o.before(), o.after()), DspUi.ORANGE));
        if (changes.size() > MOST) out.add(new Line(Component.translatable(K + "more", changes.size() - MOST), DspUi.ORANGE));
        long same = seen.lines().stream().filter(o -> o.fate() == Fate.SAME).count(), absent = seen.lines().stream().filter(o -> o.fate() == Fate.ABSENT).count();
        if (same > 0) out.add(new Line(changes.isEmpty() && absent == 0 ? Component.translatable(K + "all_same") : Component.translatable(K + "same", same), DspUi.TEXT_DIM));
        if (absent > 0) out.add(new Line(Component.translatable(K + "absent", absent), DspUi.TEXT_DIM));
        if (card.blocks() > 0) out.add(new Line(Component.translatable(K + "area", card.blocks(), seen.machines(), seen.differing()), seen.differing() > 0 ? DspUi.ORANGE : DspUi.CYAN));
    }

    private static void draw(GuiGraphics g, Minecraft mc, List<Line> lines) {
        int w = 0;
        for (Line l : lines) w = Math.max(w, mc.font.width(l.text));
        w = Math.min(w, mc.getWindow().getGuiScaledWidth() - 24);
        int h = lines.size() * 10 + 4;
        int[] at = ToolHudPlacement.place(mc, w + 7, h + 2);
        int x = at[0] + 3, y = at[1] + 3;
        g.fill(x - 3, y - 3, x + w + 4, y + h - 1, 0xC00C1622);
        g.fill(x - 3, y - 3, x - 2, y + h - 1, DspUi.CYAN);
        g.fill(x - 3, y - 3, x + 8, y - 2, DspUi.CYAN);
        for (int i = 0; i < lines.size(); i++)
            g.drawString(mc.font, mc.font.split(lines.get(i).text, w).getFirst(), x, y + i * 10, lines.get(i).color, true);
    }
}
