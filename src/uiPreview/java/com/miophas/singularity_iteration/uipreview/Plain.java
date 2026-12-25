package com.miophas.singularity_iteration.uipreview;

import com.miophas.singularity_iteration.common.client.armory.HoloTableScreen;
import com.miophas.singularity_iteration.common.client.armory.PieceCallScreen;
import com.miophas.singularity_iteration.common.client.screen.IdCardScreen;
import com.miophas.singularity_iteration.common.client.screen.ProtectionSettingsScreen;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features;
import com.miophas.singularity_iteration.common.client.settings.SettingsCardScreen;
import com.miophas.singularity_iteration.common.client.settings.SettingsHud;
import com.miophas.singularity_iteration.common.client.suit.EntanglementScreen;
import com.miophas.singularity_iteration.common.client.suit.HudLayoutScreen;
import com.miophas.singularity_iteration.common.client.suit.TacticalMapScreen;
import com.miophas.singularity_iteration.common.item.normal.mio_icif_normal;
import com.miophas.singularity_iteration.common.settings.SettingsCard;
import com.miophas.singularity_iteration.common.settings.SettingsCardItem;
import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.common.settings.SettingsRecord;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Fate;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Outcome;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The screens without a container, and the panels beside the crosshair, each with what it needs in the hand or in the world. */
final class Plain {
    private final Stage stage;
    /** "screen.state" to its maker. */
    final Map<String, Supplier<Screen>> screens = new LinkedHashMap<>();

    Plain(Stage stage) {
        this.stage = stage;
        screens.put("settings_card.blank", () -> card(SettingsCard.BLANK));
        screens.put("settings_card.records", () -> card(records(0, 0)));
        screens.put("settings_card.full", () -> card(records(1, 3)));
        screens.put("settings_card.factory", () -> card(records(SettingsCard.FACTORY, 0)));
        screens.put("settings_hud.changes", () -> hud(records(0, 2), 5));
        screens.put("settings_hud.same", () -> hud(records(0, 0), 0));
        screens.put("settings_hud.blank", () -> hud(SettingsCard.BLANK, 0));
        screens.put("protection.breaker", () -> protection("wiring/block_eu_breaker_cable"));
        screens.put("protection.fuse", () -> protection("wiring/block_eu_fuse_cable"));
        screens.put("id_card.empty", IdCardScreen::new);
        screens.put("armor_features.bare", mio_icif_gui_armor_features::new);
        screens.put("hud_layout.first", () -> new HudLayoutScreen(null));
        screens.put("entanglement.bare", () -> new EntanglementScreen(null));
        screens.put("tactical_map.empty", TacticalMapScreen::new);
        screens.put("holo_table.empty", HoloTableScreen::new);
        screens.put("piece_call.empty", PieceCallScreen::new);
    }

    private Block block(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", id)); }

    private void place(Block block) {
        stage.level.clear();
        stage.level.put(Scenes.AT, block.defaultBlockState(), block instanceof EntityBlock entity ? entity.newBlockEntity(Scenes.AT, block.defaultBlockState()) : null);
        stage.player.setPos(Vec3.atCenterOf(Scenes.AT.south(2)));
    }

    private Screen protection(String cable) {
        place(block(cable));
        ProtectionSettingsScreen.open(Scenes.AT);
        return stage.client.screen;
    }

    private static SettingsRecord.Line line(String key, int value, Component shown, boolean used) { return new SettingsRecord.Line("setting.mio_icif." + key, IntTag.valueOf(value), shown, used); }

    /** Two machines: one with a name, one with more lines than the list shows. */
    private static SettingsCard records(int chosen, int reach) {
        List<SettingsRecord.Line> few = List.of(line("priority", 0, Component.translatable("gui.mio_icif.grid_panel.priority.0"), true),
            line("overclock", 60, Component.literal("60%"), true), line("redstone_mode", 6, Component.translatable("mode.redstone.conditional"), false));
        List<SettingsRecord.Line> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) many.add(few.get(i % 3));
        return new SettingsCard(List.of(new SettingsRecord("", ResourceLocation.parse("mio_icif:wiring/block_mfe"), few),
            new SettingsRecord(Component.translatable("gui.mio_icif.settings.factory").getString() + " 2", ResourceLocation.parse("mio_icif:wiring/block_mfe"), many)), chosen, reach);
    }

    private void hold(SettingsCard card) {
        ItemStack stack = new ItemStack(mio_icif_normal.SETTINGS_CARD.get());
        SettingsCardItem.write(stack, card);
        stage.player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private Screen card(SettingsCard card) {
        hold(card);
        return new SettingsCardScreen(InteractionHand.MAIN_HAND);
    }

    private Screen hud(SettingsCard card, int differing) {
        hold(card);
        place(block("wiring/block_mfe"));
        SettingsRecord record = card.current();
        if (record != null) {
            List<Outcome> outcomes = new ArrayList<>();
            for (SettingsRecord.Line line : record.lines()) outcomes.add(new Outcome(line.title(), Component.translatable("gui.mio_icif.grid_panel.priority.1"), line.shown(), differing > 0 && line.used() ? Fate.CHANGED : Fate.SAME));
            Unsafes.putStatic(SettingsPackets.class, "lastSeen", new SettingsPackets.Seen(Scenes.AT, record.title(), outcomes, 9, differing));
            Unsafes.putStatic(SettingsPackets.class, "seenAt", System.currentTimeMillis());
        }
        return new Panel(() -> stage.client.hitResult = new BlockHitResult(Vec3.atCenterOf(Scenes.AT), Direction.NORTH, Scenes.AT, false), SettingsHud::render);
    }

    /** A panel of the game view as a screen of its own: while it draws, no screen is open. */
    private static final class Panel extends Screen {
        private final Runnable before;
        private final net.minecraft.client.gui.LayeredDraw.Layer layer;

        Panel(Runnable before, net.minecraft.client.gui.LayeredDraw.Layer layer) {
            super(Component.empty());
            this.before = before;
            this.layer = layer;
        }

        @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}
        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            before.run();
            Screen now = minecraft.screen;
            minecraft.screen = null;
            try { layer.render(g, DeltaTracker.ZERO); } finally { minecraft.screen = now; }
        }
    }
}
