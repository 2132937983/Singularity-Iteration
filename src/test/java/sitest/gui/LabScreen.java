package sitest.gui;

import com.miophas.singularity_iteration.common.client.rig.Motion;
import com.miophas.singularity_iteration.common.client.suit.Desk;
import com.miophas.singularity_iteration.common.energy.MachineDiagnosis;
import com.miophas.singularity_iteration.common.menu.base.LabValues;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.runtime.machine.RunReport;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import sun.misc.Unsafe;

/**
 * A window of the mod as it is: its own class draws, on a {@link LabGraphics}. The menu is one from the recorded layouts
 * ({@code golden/menus.snbt}: the places of the slots and the numbers), with the numbers of the wanted state put over them. Neither object
 * goes through its constructor, which would load the item registry; so a window that asks a real item stack cannot be shown this way.
 */
final class LabScreen {
    private static final Unsafe UNSAFE;
    private static final CompoundTag MENUS;
    static {
        try {
            var field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            UNSAFE = (Unsafe) field.get(null);
            MENUS = TagParser.parseTag(Files.readString(GuiLab.ROOT.resolve("src/contentTest/resources/golden/menus.snbt")));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** A slot without a container; it never holds anything. */
    private static final class Place extends Slot {
        final boolean own;
        Place(int index, int x, int y, boolean own) { super(null, index, x, y); this.own = own; }
        @Override public boolean hasItem() { return false; }
        @Override public ItemStack getItem() { throw new UnsupportedOperationException("no item stacks in the GUI lab"); }
        @Override public boolean isActive() { return true; }
    }

    final AbstractContainerScreen<?> screen;
    final AbstractContainerMenu menu;
    final int w, h;

    /**
     * @param type  the screen's class name in {@code common.client.screen}
     * @param menu  the menu's class name in {@code common.menu}
     * @param block the recorded menu ("generator/block_geo_generator")
     * @param state numbers over the recorded ones: a number, an IntUnaryOperator for a row, a String "path amount capacity" for a tank;
     *              a name with a dot in front sets a field of the screen
     */
    LabScreen(String type, String menu, String block, int w, int h, RunReport run, List<MachineProblem> problems, Map<String, Object> state) throws Exception {
        this.w = w;
        this.h = h;
        var shot = MENUS.getCompound(block);
        // a menu that is newer than the record shows what the scene says; it has no slots here
        if (shot.isEmpty() && state.isEmpty()) throw new IllegalArgumentException("no recorded menu " + block);
        this.menu = (AbstractContainerMenu) UNSAFE.allocateInstance(Class.forName("com.miophas.singularity_iteration.common.menu." + menu));
        var numbers = shot.getCompound("values");
        for (Field field : fields(this.menu.getClass())) {
            Object value = null;
            String name = field.getName(), text = numbers.getString(name);
            Object wanted = state.get(name);
            Class<?> kind = field.getType();
            if (kind == MachineMenu.Value.class) value = LabValues.value(wanted instanceof Number n ? n.longValue() : wanted instanceof Boolean b ? b ? 1 : 0 : number(text));
            else if (kind == MachineMenu.Wide.class) value = wanted instanceof Double d ? LabValues.wide(Double.doubleToLongBits(d)) : LabValues.wide(wanted instanceof Number n ? n.longValue() : number(text));
            else if (kind == MachineMenu.Values.class) {
                String[] row = text.startsWith("[") ? text.substring(1, text.length() - 1).split(", ") : new String[256];
                value = LabValues.values(row.length, wanted instanceof IntUnaryOperator at ? at : i -> row[i] == null ? 0 : (int) number(row[i]));
            } else if (kind == MachineMenu.Tank.class) {
                String[] t = (wanted instanceof String s ? s : "water 0 10000").split(" ");
                value = LabValues.tank(t[0], Integer.parseInt(t[1]), Integer.parseInt(t[2]));
            }
            if (value != null) field.set(this.menu, value);
        }
        NonNullList<Slot> slots = NonNullList.create();
        var places = (ListTag) shot.get("slots");
        for (int i = 0; places != null && i < places.size(); i++) {
            String[] p = places.getString(i).split("[ ,]");
            int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]);
            boolean player = p[2].equals("player"), row = player && Integer.parseInt(p[3]) < 36;
            for (int k = 0; k < (row ? 9 : 1); k++) slots.add(new Place(i, x + k * 18, y, !player));
        }
        set(this.menu, "slots", slots);

        this.screen = (AbstractContainerScreen<?>) UNSAFE.allocateInstance(Class.forName("com.miophas.singularity_iteration.common.client.screen." + type));
        for (Field field : fields(this.screen.getClass())) {
            if (field.getType().isPrimitive() || field.get(this.screen) != null) continue;
            Class<?> kind = field.getType();
            Object value = List.class.isAssignableFrom(kind) || kind == Iterable.class ? new ArrayList<>() : kind == Map.class ? new HashMap<>()
                : kind == Motion.class ? new Motion() : kind == int[].class ? new int[8] : kind == String.class ? "" : null;
            if (value == null && kind.getName().startsWith("com.miophas")) {
                try {
                    var make = kind.getDeclaredConstructor();
                    make.setAccessible(true);
                    value = make.newInstance();
                } catch (ReflectiveOperationException | LinkageError ignored) { }
            }
            if (value != null) field.set(this.screen, value);
        }
        set(this.screen, "menu", this.menu);
        String id = block.substring(block.indexOf('/') + 1), key = "block.mio_icif." + block.replace('/', '.');
        set(this.screen, "title", Component.translatable(net.minecraft.locale.Language.getInstance().has(key) ? key : "block.mio_icif." + id));
        set(this.screen, "font", GuiLab.FONT);
        set(this.screen, "imageWidth", w);
        set(this.screen, "imageHeight", h);
        set(this.screen, "titleLabelX", 8);
        set(this.screen, "titleLabelY", 6);
        set(this.screen, "staged", new MachineDiagnosis.Answer(null, problems, 0, run));
        for (var e : state.entrySet()) if (e.getKey().startsWith(".")) set(this.screen, e.getKey().substring(1), e.getValue() instanceof String t && t.startsWith("=") ? field(this.menu.getClass(), t.substring(1)).get(this.menu) : e.getValue());
    }

    private static long number(String text) {
        try {
            return text.isEmpty() ? 0 : text.equals("true") ? 1 : text.equals("false") ? 0 : (long) Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Lets it run for {@code seconds}, so the wheels have their speed, then draws it at (x, y) with the mouse at (mx, my) in the window. */
    void draw(LabGraphics g, int x, int y, double seconds, int mx, int my) throws Exception {
        Desk.stage(GuiLab.FONT, LabGraphics.S, 4000);
        set(screen, "leftPos", x);
        set(screen, "topPos", y);
        Method draw = method("renderBg", GuiGraphics.class, float.class, int.class, int.class), labels = method("renderLabels", GuiGraphics.class, int.class, int.class),
            dock = method("renderDock", GuiGraphics.class, int.class, int.class);
        var blind = LabGraphics.of(1, 1, 0);
        boolean moves = field(screen.getClass(), "lastNanos") != null;
        for (int k = 0; moves && k < seconds * 10; k++) {
            set(screen, "lastNanos", System.nanoTime() - 100_000_000L);
            LabGraphics.now = blind;
            draw.invoke(screen, blind, 0F, x + mx, y + my);
        }
        if (moves) set(screen, "lastNanos", System.nanoTime() - 16_000_000L);
        LabGraphics.now = g;
        draw.invoke(screen, g, 0F, x + mx, y + my);
        dock.invoke(screen, g, x + mx, y + my);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        labels.invoke(screen, g, mx, my);
        g.pose().popPose();
    }

    private Method method(String name, Class<?>... of) throws NoSuchMethodException {
        for (Class<?> c = screen.getClass(); c != Screen.class; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, of);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) { }
        }
        throw new NoSuchMethodException(name);
    }

    private static List<Field> fields(Class<?> of) {
        var all = new ArrayList<Field>();
        for (Class<?> c = of; c != null && c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); all.add(f); }
        return all;
    }

    private static Field field(Class<?> of, String name) {
        for (Field f : fields(of)) if (f.getName().equals(name)) return f;
        return null;
    }

    /** An object that never went through its constructor. */
    static <T> T make(Class<T> of) throws InstantiationException { return of.cast(UNSAFE.allocateInstance(of)); }

    static Object create(String type) throws ReflectiveOperationException {
        var make = Class.forName(type).getDeclaredConstructor();
        make.setAccessible(true);
        return make.newInstance();
    }

    static void call(Object on, String name, Class<?>[] of, Object... with) throws ReflectiveOperationException {
        Method m = on.getClass().getDeclaredMethod(name, of);
        m.setAccessible(true);
        m.invoke(on, with);
    }

    static void set(Object on, String name, Object value) throws IllegalAccessException {
        Field f = field(on.getClass(), name);
        if (f == null) throw new IllegalArgumentException(on.getClass().getSimpleName() + " has no " + name);
        f.set(on, value);
    }
}
