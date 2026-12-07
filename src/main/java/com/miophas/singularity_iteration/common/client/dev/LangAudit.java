package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Development-only translation audit (excluded from the release jar). Enabled with {@code -Dsi.langAudit=<file>}: once
 * the player is in a world, every SI registry entry's display text (item names and tooltip lines, blocks, entities,
 * fluid types, effects, attributes, creative tabs, sound subtitles, key mappings, enchantments, damage messages) is
 * walked and each translation key the loaded language does not have is written to the file.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class LangAudit {
    private static final String OUT = System.getProperty("si.langAudit");
    private static final String NS = Singularity_Iteration.MOD_ID;
    private static boolean done;
    private static int waitTicks = 40;

    private LangAudit() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (OUT == null || done) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || --waitTicks > 0) return;
        done = true;
        TreeSet<String> missing = new TreeSet<>();
        List<String> errors = new ArrayList<>();
        int[] checked = {0};
        Language lang = Language.getInstance();

        for (var e : BuiltInRegistries.ITEM.entrySet()) {
            if (!e.getKey().identifier().getNamespace().equals(NS)) continue;
            String id = e.getKey().identifier().getPath();
            Item item = e.getValue();
            try {
                ItemStack stack = new ItemStack(item);
                walk(lang, "item", id, stack.getHoverName(), missing, checked);
                for (Component line : stack.getTooltipLines(Item.TooltipContext.of(mc.level, mc.player), mc.player, TooltipFlag.ADVANCED))
                    walk(lang, "tooltip", id, line, missing, checked);
            } catch (RuntimeException ex) {
                errors.add("item " + id + ": " + ex);
            }
        }
        for (var e : BuiltInRegistries.BLOCK.entrySet())
            if (e.getKey().identifier().getNamespace().equals(NS)) walk(lang, "block", e.getKey().identifier().getPath(), e.getValue().getName(), missing, checked);
        for (var e : BuiltInRegistries.ENTITY_TYPE.entrySet())
            if (e.getKey().identifier().getNamespace().equals(NS)) walk(lang, "entity", e.getKey().identifier().getPath(), e.getValue().getDescription(), missing, checked);
        for (var e : NeoForgeRegistries.FLUID_TYPES.entrySet())
            if (e.getKey().identifier().getNamespace().equals(NS)) walk(lang, "fluid_type", e.getKey().identifier().getPath(), e.getValue().getDescription(), missing, checked);
        for (var e : BuiltInRegistries.MOB_EFFECT.entrySet())
            if (e.getKey().identifier().getNamespace().equals(NS)) walk(lang, "effect", e.getKey().identifier().getPath(), e.getValue().getDisplayName(), missing, checked);
        for (var e : BuiltInRegistries.ATTRIBUTE.entrySet())
            if (e.getKey().identifier().getNamespace().equals(NS)) key(lang, "attribute", e.getKey().identifier().getPath(), e.getValue().getDescriptionId(), missing, checked);
        for (var e : BuiltInRegistries.CREATIVE_MODE_TAB.entrySet())
            if (e.getKey().identifier().getNamespace().equals(NS)) walk(lang, "creative_tab", e.getKey().identifier().getPath(), e.getValue().getDisplayName(), missing, checked);
        for (var e : BuiltInRegistries.SOUND_EVENT.entrySet()) {
            if (!e.getKey().identifier().getNamespace().equals(NS)) continue;
            var sound = mc.getSoundManager().getSoundEvent(e.getKey().identifier());
            if (sound != null && sound.getSubtitle() != null) walk(lang, "subtitle", e.getKey().identifier().getPath(), sound.getSubtitle(), missing, checked);
        }
        for (KeyMapping km : mc.options.keyMappings) {
            if (km.getName().contains(NS) || km.getCategory().id().getNamespace().equals(NS)) {
                key(lang, "key", km.getName(), km.getName(), missing, checked);
                walk(lang, "key_category", km.getCategory().id().toString(), km.getCategory().label(), missing, checked);
            }
        }
        var access = mc.level.registryAccess();
        access.lookupOrThrow(Registries.ENCHANTMENT).listElements().forEach(h -> {
            if (h.key().identifier().getNamespace().equals(NS)) walk(lang, "enchantment", h.key().identifier().getPath(), h.value().description(), missing, checked);
        });
        access.lookupOrThrow(Registries.DAMAGE_TYPE).listElements().forEach(h -> {
            if (!h.key().identifier().getNamespace().equals(NS)) return;
            key(lang, "damage", h.key().identifier().getPath(), "death.attack." + h.value().msgId(), missing, checked);
            key(lang, "damage", h.key().identifier().getPath(), "death.attack." + h.value().msgId() + ".player", missing, checked);
        });

        List<String> out = new ArrayList<>();
        out.add("# language " + mc.getLanguageManager().getSelected() + ", " + checked[0] + " keys checked, " + missing.size() + " missing, "
            + errors.size() + " errors");
        out.addAll(missing);
        if (!errors.isEmpty()) {
            out.add("# errors");
            out.addAll(errors);
        }
        try {
            Path path = Path.of(OUT);
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            Files.write(path, out);
        } catch (IOException ex) {
            Singularity_Iteration.LOGGER.error("[LangAudit] could not write {}", OUT, ex);
        }
        Singularity_Iteration.LOGGER.info("[LangAudit] {} keys checked, {} missing, {} errors -> {}", checked[0], missing.size(), errors.size(), OUT);
    }

    private static void key(Language lang, String kind, String id, String key, TreeSet<String> missing, int[] checked) {
        checked[0]++;
        if (!lang.has(key)) missing.add(kind + " | " + id + " | " + key);
    }

    /** Every translatable part of {@code c}, its arguments included. */
    private static void walk(Language lang, String kind, String id, Component c, TreeSet<String> missing, int[] checked) {
        if (c.getContents() instanceof TranslatableContents tc) {
            checked[0]++;
            if (!lang.has(tc.getKey()) && tc.getFallback() == null) missing.add(kind + " | " + id + " | " + tc.getKey());
            for (Object arg : tc.getArgs()) if (arg instanceof Component a) walk(lang, kind, id, a, missing, checked);
        }
        for (Component sibling : c.getSiblings()) walk(lang, kind, id, sibling, missing, checked);
    }
}
