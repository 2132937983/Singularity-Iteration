package com.miophas.singularity_iteration.uipreview;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.menu.base.FluidIds;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.tool.DiagnosisPacket;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.settings.SettingsPackets;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * What the screens show in the preview. A menu is the real client menu; its numbers are the readings of a real machine of the mod
 * that was just placed (nothing ticks), then the values that {@code tools/nexus/scenes.json} names. A menu without an entry there gets
 * the state {@code auto}, see {@link #guess}: made-up values that only show the layout.
 */
final class Scenes {
    /** One screen in one state. */
    record Scene(String menu, String state, JsonObject values) {}

    static final BlockPos AT = new BlockPos(8, 70, 8);
    private final Map<String, JsonObject> written = new TreeMap<>();
    private final Map<String, Block> blocks = new TreeMap<>();

    private final Plain plain;

    Scenes(Path file, Stage stage) throws Exception {
        plain = new Plain(stage);
        if (!Files.exists(file)) return;
        for (var entry : JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet()) if (entry.getValue().isJsonObject()) written.put(entry.getKey(), entry.getValue().getAsJsonObject());
    }

    /** Every menu of the mod that has a screen, with its states. */
    List<Scene> all() {
        List<Scene> all = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.MENU.keySet().stream().sorted().toList()) {
            if (!id.getNamespace().equals("mio_icif") || MenuScreens.getScreenFactory(BuiltInRegistries.MENU.get(id)).isEmpty()) continue;
            JsonObject own = written.get(id.getPath());
            all.add(new Scene(id.getPath(), "auto", new JsonObject()));
            if (own != null && own.has("states")) for (var state : own.getAsJsonObject("states").entrySet()) all.add(new Scene(id.getPath(), state.getKey(), state.getValue().getAsJsonObject()));
        }
        for (String name : plain.screens.keySet()) all.add(new Scene(name.substring(0, name.indexOf('.')), name.substring(name.indexOf('.') + 1), null));
        return all;
    }

    /** Menus without a block: the tools, or a gap in {@code scenes.json}. */
    List<String> homeless() { return all().stream().filter(scene -> scene.values != null).map(Scene::menu).distinct().filter(menu -> !blocks.containsKey(menu)).toList(); }

    /** The block that opens each menu, asked of the blocks themselves; {@code scenes.json} may name another. */
    void find(Stage stage) {
        for (var entry : BuiltInRegistries.BLOCK.entrySet().stream().sorted(java.util.Comparator.comparing(e -> e.getKey().location())).toList()) {
            if (!entry.getKey().location().getNamespace().equals("mio_icif") || !(entry.getValue() instanceof EntityBlock entity)) continue;
            BlockState state = entry.getValue().defaultBlockState();
            stage.level.clear();
            try {
                BlockEntity machine = entity.newBlockEntity(AT, state);
                stage.level.put(AT, state, machine);
                MenuProvider opener = machine instanceof MenuProvider own ? own : state.getMenuProvider(stage.level, AT);
                AbstractContainerMenu menu = opener == null ? null : opener.createMenu(1, stage.player.getInventory(), stage.player);
                if (menu != null) blocks.putIfAbsent(BuiltInRegistries.MENU.getKey(menu.getType()).getPath(), entry.getValue());
            } catch (RuntimeException | LinkageError e) { /* a block that only opens on a server */ }
        }
        for (var entry : written.entrySet()) if (entry.getValue().has("block"))
            blocks.put(entry.getKey(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", entry.getValue().get("block").getAsString())));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    Screen open(Stage stage, Scene scene) throws Exception {
        stage.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        DiagnosisPacket.forget();
        SettingsPackets.forget();
        if (scene.values == null) {
            stage.level.clear();
            stage.player.containerMenu = stage.player.inventoryMenu;
            Screen screen = plain.screens.get(scene.menu + "." + scene.state).get();
            stage.client.screen = screen;
            screen.init(stage.client, stage.window.getGuiScaledWidth(), stage.window.getGuiScaledHeight());
            return screen;
        }
        MenuType<?> type = BuiltInRegistries.MENU.get(ResourceLocation.fromNamespaceAndPath("mio_icif", scene.menu));
        stage.level.clear();
        Block block = blocks.get(scene.menu);
        BlockEntity machine = null;
        if (block != null) {
            BlockState state = block.defaultBlockState();
            machine = block instanceof EntityBlock entity ? entity.newBlockEntity(AT, state) : null;
            stage.level.put(AT, state, machine);
        }
        RegistryFriendlyByteBuf opened = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), stage.level.registryAccess(), ConnectionType.NEOFORGE);
        opened.writeBlockPos(AT);
        opened.writeZero(512);
        AbstractContainerMenu menu = type.create(1, stage.player.getInventory(), opened);
        if (menu instanceof MachineMenu<?> own && machine != null) {
            for (Consumer source : Unsafes.<List<Consumer>>get(own, MachineMenu.class, "sources")) {
                try { source.accept(machine); } catch (RuntimeException e) { /* a reading that needs a running level */ }
            }
            if (own.blockPos == null) own.blockPos = AT;
        }
        if (scene.state.equals("auto")) guess(menu);
        for (var entry : scene.values.entrySet()) {
            if (entry.getKey().equals("slots")) for (var slot : entry.getValue().getAsJsonObject().entrySet()) menu.slots.get(Integer.parseInt(slot.getKey())).set(stack(slot.getValue().getAsString()));
            else if (!entry.getKey().startsWith("_")) write(menu, entry.getKey(), entry.getValue());
        }
        told(scene.values);
        Component title = block != null ? block.getName() : Component.literal(scene.menu);
        MenuScreens.ScreenConstructor constructor = (MenuScreens.ScreenConstructor) MenuScreens.getScreenFactory(type).orElseThrow();
        Screen screen = constructor.create(menu, stage.player.getInventory(), title);
        stage.player.containerMenu = menu;
        stage.client.screen = screen;
        screen.init(stage.client, stage.window.getGuiScaledWidth(), stage.window.getGuiScaledHeight());
        if (scene.values.has("_page") && screen instanceof com.miophas.singularity_iteration.common.client.armory.ArmoryScreen armory)
            armory.showSide(com.miophas.singularity_iteration.common.armory.ArmoryLayout.MODIFY);
        return screen;
    }

    /**
     * What the server would say about the machine: {@code _problems} (cause, about, have, need, unit, slot, place), {@code _settings} (how many
     * can be copied) and {@code _note} (what became of a settings key).
     */
    /** {@code problem=<cause>}: every machine is told this one, to look at all screens of stopped machines at once. */
    static MachineProblem.Cause everywhere;

    private static void told(JsonObject values) {
        if (values.has("_note")) {
            Unsafes.putStatic(SettingsPackets.class, "lastNote", new SettingsPackets.Note(Component.translatable(values.get("_note").getAsString(), "?", 3), true));
            Unsafes.putStatic(SettingsPackets.class, "noteAt", System.currentTimeMillis());
        }
        if (!values.has("_problems") && !values.has("_settings") && everywhere == null) return;
        List<MachineProblem> problems = new ArrayList<>();
        if (everywhere != null) problems.add(MachineProblem.of(everywhere));
        if (values.has("_problems")) for (JsonElement one : values.getAsJsonArray("_problems")) {
            JsonObject p = one.getAsJsonObject();
            problems.add(new MachineProblem(MachineProblem.Cause.valueOf(p.get("cause").getAsString()), p.has("about") ? Component.translatable(p.get("about").getAsString()) : Component.empty(),
                p.has("have") ? p.get("have").getAsDouble() : 0, p.has("need") ? p.get("need").getAsDouble() : 0,
                p.has("unit") ? MachineProblem.Unit.valueOf(p.get("unit").getAsString()) : MachineProblem.Unit.NONE, p.has("slot") ? p.get("slot").getAsInt() : -1,
                p.has("place") ? AT.offset(2, 1, 0) : null));
        }
        DiagnosisPacket.remember(AT, new MachineDiagnosis.Answer(null, problems, values.has("_settings") ? values.get("_settings").getAsInt() : 0, null));
    }

    /** "id", "id*count", or for a suit piece "id+tier": with every unit that fits it. */
    static ItemStack stack(String text) {
        if (text.contains("+")) return Suits.fit(stack(text.substring(0, text.indexOf('+'))), Integer.parseInt(text.substring(text.indexOf('+') + 1)));
        String[] parts = text.split("\\*");
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(parts[0])), parts.length > 1 ? Integer.parseInt(parts[1]) : 1);
    }

    private static List<Field> fields(Object menu) {
        List<Field> all = new ArrayList<>();
        for (Class<?> at = menu.getClass(); at != null && at != AbstractContainerMenu.class; at = at.getSuperclass())
            for (Field field : at.getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) all.add(field);
        return all;
    }

    /** Sets a number of the menu by the name of its field. */
    private static void write(AbstractContainerMenu menu, String name, JsonElement value) throws Exception {
        Object target = Unsafes.get(menu, name);
        switch (target) {
            case MachineMenu.Value one -> one.show(value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() ? 1 : 0 : value.getAsInt());
            case MachineMenu.Wide wide -> {
                long bits = value.getAsString().contains(".") ? Double.doubleToRawLongBits(value.getAsDouble()) : value.getAsLong();
                Unsafes.<MachineMenu.Value>get(wide, "low").show((int) bits);
                Unsafes.<MachineMenu.Value>get(wide, "high").show((int) (bits >> 32));
            }
            case MachineMenu.Values row -> {
                int[] now = Unsafes.get(row, "now");
                for (int i = 0; i < Math.min(now.length, value.getAsJsonArray().size()); i++) now[i] = value.getAsJsonArray().get(i).getAsInt();
            }
            case MachineMenu.Tank tank -> {
                JsonObject wanted = value.getAsJsonObject();
                FluidStack fluid = new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(wanted.get("fluid").getAsString())), wanted.get("amount").getAsInt());
                Unsafes.<MachineMenu.Value>get(tank, "id").show(FluidIds.idOf(fluid));
                Unsafes.<MachineMenu.Value>get(tank, "amount").show(fluid.getAmount());
                if (wanted.has("capacity")) Unsafes.<MachineMenu.Value>get(tank, "capacity").show(wanted.get("capacity").getAsInt());
            }
            case Integer number -> Unsafes.put(menu, name, value.getAsInt());
            case Long number -> Unsafes.put(menu, name, value.getAsLong());
            case Boolean flag -> Unsafes.put(menu, name, value.getAsBoolean());
            default -> throw new IllegalArgumentException(menu.getClass().getSimpleName() + "." + name + " is not a number of the menu");
        }
    }

    /** Values that fill the layout: buffers and tanks a bit over half full, work under way. They say nothing about the machine. */
    private static void guess(AbstractContainerMenu menu) throws Exception {
        Map<String, MachineMenu.Value> values = new LinkedHashMap<>();
        for (Field field : fields(menu)) {
            field.setAccessible(true);
            Object held = field.get(menu);
            if (held instanceof MachineMenu.Value value && value.get() == 0) values.put(field.getName(), value);
            else if (held instanceof MachineMenu.Tank tank) {
                int capacity = Math.max(tank.capacity(), 8000);
                Unsafes.<MachineMenu.Value>get(tank, "id").show(FluidIds.idOf(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1)));
                Unsafes.<MachineMenu.Value>get(tank, "amount").show(capacity * 5 / 8);
                Unsafes.<MachineMenu.Value>get(tank, "capacity").show(capacity);
            }
        }
        for (var entry : values.entrySet()) {
            String name = entry.getKey(), lower = name.toLowerCase(java.util.Locale.ROOT);
            if (lower.equals("kind") || lower.contains("status") || lower.contains("state") || lower.contains("mode")) continue;
            if (lower.startsWith("max") || lower.contains("capacity")) { entry.getValue().show(lower.contains("progress") ? 200 : 10000); continue; }
            Object whole = null;
            for (Field field : fields(menu)) if (field.getName().equalsIgnoreCase("max" + name)) whole = Unsafes.get(menu, field.getName());
            int most = whole instanceof MachineMenu.Value max ? Math.max(max.get(), lower.contains("progress") ? 200 : 100) : 0;
            entry.getValue().show(most > 0 ? most * 5 / 8 : 1);
        }
        int filled = 0;
        for (Slot slot : menu.slots) if (slot.container instanceof net.minecraft.world.entity.player.Inventory && filled++ % 7 == 3) slot.set(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 17));
    }
}
