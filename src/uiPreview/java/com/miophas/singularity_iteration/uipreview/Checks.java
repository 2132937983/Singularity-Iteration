package com.miophas.singularity_iteration.uipreview;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.settings.SettingsRecord;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Fate;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * The rules of settings and explanations, asked of every machine of the mod on its own: each is newly placed in the empty level of
 * the preview, which answers as a server's for this. Nothing ticks and no server runs, so this proves the declarations, not the game.
 */
final class Checks {
    private final Stage stage;
    private final Map<String, JsonObject> words = new TreeMap<>();
    private final List<String> wrong = new ArrayList<>();
    private final List<String> unwritten = new ArrayList<>();
    private final Path guides;
    private int machines, settings, explained;

    Checks(Stage stage, Path root) throws Exception {
        this.stage = stage;
        guides = root.resolve("src/main/resources/assets/mio_icif/guides/mio_icif/manual");
        for (String language : List.of("zh_cn", "en_us", "ja_jp", "ru_ru"))
            words.put(language, JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/mio_icif/lang/" + language + ".json"))).getAsJsonObject());
    }

    /** What is wrong, one line each; {@code table} gets the settings of every machine, {@code data} its technical data. */
    List<String> run(List<String> table, List<String> data) {
        Unsafes.put(stage.level, "isClientSide", false);
        try {
            for (var entry : BuiltInRegistries.BLOCK.entrySet().stream().sorted(java.util.Comparator.comparing(e -> e.getKey().location())).toList()) {
                if (!entry.getKey().location().getNamespace().equals("mio_icif") || !(entry.getValue() instanceof EntityBlock block)) continue;
                String id = entry.getKey().location().getPath();
                if (!(place(block, entry.getValue().defaultBlockState()) instanceof StatefulBlockEntity machine)) continue;
                machines++;
                settings(id, block, entry.getValue().defaultBlockState(), machine, table);
                specs(id, machine, data);
                explanation(id, machine);
            }
        } finally {
            Unsafes.put(stage.level, "isClientSide", true);
            stage.level.clear();
        }
        handbook();
        for (MachineProblem.Cause cause : MachineProblem.Cause.values()) {
            word("cause " + cause, "gui.mio_icif.why." + cause.name().toLowerCase(java.util.Locale.ROOT));
            word("cause " + cause, "gui.mio_icif.why." + cause.name().toLowerCase(java.util.Locale.ROOT) + ".hint");
        }
        System.out.printf("audit: %d machines, %d settings, %d explanations asked, %d wrong; not written to: %s%n", machines, settings, explained, wrong.size(), unwritten);
        return wrong;
    }

    private static final java.util.regex.Pattern
        TAG = java.util.regex.Pattern.compile("<(SiSpecs|ItemLink|BlockImage|ItemImage|RecipeFor|RecipesFor)\\s[^>]*?id=\"([^\"\\[{]+)"),
        LINK = java.util.regex.Pattern.compile("\\]\\(([^)#:]+\\.md)(?:#[^)]*)?\\)");

    /** The pages of the handbook: every item they name exists, every {@code <SiSpecs>} has data, every link has a page, and the languages have the same pages. */
    private void handbook() {
        int pages = 0;
        try (var walk = Files.walk(guides)) {
            for (Path page : walk.filter(p -> p.toString().endsWith(".md")).sorted().toList()) {
                pages++;
                String name = guides.relativize(page).toString().replace('\\', '/');
                String text = Files.readString(page);
                for (var tag = TAG.matcher(text); tag.find(); ) {
                    var id = net.minecraft.resources.ResourceLocation.tryParse(tag.group(2));
                    var item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
                    if (item == null && (id == null || !BuiltInRegistries.BLOCK.containsKey(id))) wrong.add(name + ": no such item: " + tag.group(2));
                    else if (tag.group(1).equals("SiSpecs") && (item == null
                        || com.miophas.singularity_iteration.common.client.tooltip.SpecText.of(item.getDefaultInstance()).isEmpty())) wrong.add(name + ": no technical data: " + tag.group(2));
                }
                for (var link = LINK.matcher(text); link.find(); )
                    if (!Files.exists(page.getParent().resolve(link.group(1)).normalize())) wrong.add(name + ": no such page: " + link.group(1));
                if (!name.startsWith("_"))
                    for (String language : List.of("_zh_cn", "_ja_jp"))
                        if (!Files.exists(guides.resolve(language).resolve(name))) wrong.add(name + ": no page in " + language);
            }
        } catch (java.io.IOException e) {
            wrong.add("handbook: " + e);
        }
        System.out.println("audit: " + pages + " pages of the handbook read");
    }

    /** What the tooltip of every item of the mod says now, one item a line: id, then its lines, with Shift. */
    /** A key without a text, or a place of a text that got no value. */
    private static final java.util.regex.Pattern UNFILLED = java.util.regex.Pattern.compile("\\b[a-z_]+\\.mio_icif\\.[a-z0-9_.]+|%[sd]|%\\d\\$s");

    List<String> tooltips() {
        List<String> out = new ArrayList<>();
        var context = net.minecraft.world.item.Item.TooltipContext.of(stage.level);
        var flag = new net.minecraft.world.item.TooltipFlag() {
            @Override public boolean isAdvanced() { return false; }
            @Override public boolean isCreative() { return false; }
            @Override public boolean hasShiftDown() { return true; }
        };
        for (var entry : BuiltInRegistries.ITEM.entrySet().stream().sorted(java.util.Comparator.comparing(e -> e.getKey().location())).toList()) {
            if (!entry.getKey().location().getNamespace().equals("mio_icif")) continue;
            String id = entry.getKey().location().getPath();
            try {
                List<String> lines = new ArrayList<>();
                for (Component line : entry.getValue().getDefaultInstance().getTooltipLines(context, stage.player, flag)) {
                    lines.add(line.getString());
                    if (UNFILLED.matcher(line.getString()).find()) wrong.add(id + ": tooltip: " + line.getString());
                }
                out.add(id + "\t" + String.join(" / ", lines));
            } catch (RuntimeException | LinkageError e) {
                out.add(id + "\t!! " + e);
                wrong.add(id + ": tooltip: " + e + " at " + e.getStackTrace()[0]);
            }
        }
        return out;
    }

    private BlockEntity place(EntityBlock block, BlockState state) {
        stage.level.clear();
        BlockEntity machine = null;
        try {
            machine = block.newBlockEntity(Scenes.AT, state);
            stage.level.put(Scenes.AT, state, machine);
        } catch (RuntimeException | LinkageError e) {
            wrong.add(state.getBlock() + ": cannot be placed: " + e);
        }
        return machine;
    }

    private void specs(String id, StatefulBlockEntity machine, List<String> data) {
        try {
            for (var row : machine.specSheet().all()) {
                word(id, row.key());
                if (row.figure() && !Double.isFinite(row.value())) wrong.add(id + " " + row.key() + ": " + row.value());
                data.add(id + "\t" + (row.main() ? "main" : "detail") + "\t" + row.key() + "\t" + row.sense() + "\t" + (row.tier() != null ? row.tier().getName() : row.words() != null ? row.words().getString() : java.math.BigDecimal.valueOf(row.value()).stripTrailingZeros().toPlainString()) + "\t" + row.unit());
            }
            if (machine.specSheet().isEmpty()) data.add(id + "\t\t(none)");
        } catch (RuntimeException e) {
            wrong.add(id + ": technical data: " + e + " at " + e.getStackTrace()[0]);
        }
    }

    private void settings(String id, EntityBlock block, BlockState state, StatefulBlockEntity machine, List<String> table) {
        SettingSheet sheet;
        try {
            sheet = machine.settingSheet();
        } catch (RuntimeException e) {
            wrong.add(id + ": settings: " + e + " at " + e.getStackTrace()[0]);
            return;
        }
        if (sheet.isEmpty()) return;
        List<String> names = new ArrayList<>();
        for (SettingSheet.Setting s : sheet.all()) {
            settings++;
            String at = id + " " + s.key();
            names.add(s.key().substring(s.key().lastIndexOf('.') + 1) + " = " + s.shown(s.value()).getString());
            word(at, s.key());
            words(at, s.shown(s.value()));
            if (!same(s.value(), s.initial())) wrong.add(at + ": a new machine has " + s.value() + ", the first setting is " + s.initial());
            if (s.shown(s.value()).getString().equals("?")) wrong.add(at + ": cannot show its own value " + s.value());
        }
        table.add(id + "\t" + String.join("; ", names));
        // a card with these settings must be the same after saving and after the network
        SettingsRecord record = SettingsRecord.of(machine);
        try {
            var ops = RegistryOps.create(NbtOps.INSTANCE, stage.level.registryAccess());
            SettingsRecord saved = SettingsRecord.CODEC.parse(ops, SettingsRecord.CODEC.encodeStart(ops, record).getOrThrow()).getOrThrow();
            if (!saved.lines().equals(record.lines())) wrong.add(id + ": the record changes when it is saved");
            RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), stage.level.registryAccess(), ConnectionType.NEOFORGE);
            SettingsRecord.STREAM_CODEC.encode(wire, record);
            if (!SettingsRecord.STREAM_CODEC.decode(wire).lines().equals(record.lines())) wrong.add(id + ": the record changes on the network");
        } catch (RuntimeException e) {
            wrong.add(id + ": the record cannot be saved or sent: " + e);
        }
        if (machine instanceof com.miophas.singularity_iteration.core.platform.neoforge.energy.IndependentTransformerBlockEntity) {
            unwritten.add(id);   // it asks for the server thread, which this run does not have
            return;
        }
        for (SettingSheet.Setting s : sheet.all()) for (Tag value : others(s)) {
            if (!(place(block, state) instanceof StatefulBlockEntity fresh)) return;
            String at = id + " " + s.key() + " <- " + value;
            try {
                fresh.settingSheet().get(s.key()).write().accept(value);
                Tag now = fresh.settingSheet().get(s.key()).value();
                words(at, s.shown(now));
                if (s.shown(now).getString().equals("?")) wrong.add(at + ": holds " + now + ", which it cannot show");
                // what it holds now must be a value that another machine takes as it is
                if (!(place(block, state) instanceof StatefulBlockEntity other)) return;
                var outcomes = SettingsTransfer.apply(other, new SettingsRecord("", BuiltInRegistries.BLOCK.getKey(state.getBlock()), List.of(new SettingsRecord.Line(s.key(), now, Component.empty(), true))));
                Fate fate = outcomes.getFirst().fate();
                if (fate != Fate.SAME && fate != Fate.CHANGED) wrong.add(at + ": another machine makes " + other.settingSheet().get(s.key()).value() + " of " + now + " (" + fate + ")");
            } catch (RuntimeException e) {
                wrong.add(at + ": " + e + " at " + e.getStackTrace()[0]);
            }
        }
    }

    /** Values that a card from elsewhere could hold: the ends, far outside, and the wrong kind. */
    private static List<Tag> others(SettingSheet.Setting s) {
        if (s.initial() instanceof ByteTag flag) return List.of(ByteTag.valueOf(flag.getAsByte() == 0), StringTag.valueOf("x"));
        if (s.initial() instanceof NumericTag) return List.of(IntTag.valueOf(1), IntTag.valueOf(-5), LongTag.valueOf(Long.MAX_VALUE), LongTag.valueOf(Long.MIN_VALUE), StringTag.valueOf("x"));
        return List.of(StringTag.valueOf("no such thing"), IntTag.valueOf(7));
    }

    private void explanation(String id, StatefulBlockEntity machine) {
        try {
            for (MachineProblem p : machine.problems()) {
                explained++;
                words(id + " " + p.cause(), p.about());
            }
        } catch (RuntimeException e) {
            wrong.add(id + ": explanation: " + e + " at " + e.getStackTrace()[0]);
        }
    }

    private void words(String at, Component text) {
        for (Component part : text.toFlatList()) words(at, part.getContents());
        words(at, text.getContents());
    }

    private void words(String at, net.minecraft.network.chat.ComponentContents contents) {
        if (!(contents instanceof TranslatableContents t)) return;
        if (t.getKey().contains("mio_icif") || t.getKey().startsWith("mode.")) word(at, t.getKey());
        for (Object arg : t.getArgs()) if (arg instanceof Component inner) words(at, inner);
    }

    private final TreeSet<String> missing = new TreeSet<>();

    private void word(String at, String key) {
        for (var language : words.entrySet()) if (!language.getValue().has(key) && missing.add(language.getKey() + key)) wrong.add(at + ": " + language.getKey() + " has no " + key);
    }

    private static boolean same(Tag a, Tag b) {
        return a instanceof NumericTag x && b instanceof NumericTag y ? x.getAsLong() == y.getAsLong() : a.equals(b);
    }
}
