package sitest.content;

import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.menu.generator.GeomagneticGeneratorMenu;
import com.miophas.singularity_iteration.common.menu.generator.MimicGeneratorMenu;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * 0.1.11.391 (rewrite roadmap R2): what a menu gives its screen and its player stays the same while the menus are rewritten.
 * {@code golden/menus.snbt} has, for every block with a screen, the slots ({@code slots}: place, machine slot or player
 * slot, what a slot takes of {@link #PROBES}), where a shift-click puts an item ({@code moves}), what the client's menu tells its screen after the sync ({@code values}: every
 * getter; the machine holds the changed save of {@code golden/saves.snbt}), and what each button changes in the save
 * ({@code buttons}). How the numbers travel is not in it: a rewrite may change that. Write it again as
 * {@link SaveFormatGameTests} tells.
 */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class ScreenFormatGameTests {
    private ScreenFormatGameTests() {}

    private static final String FILE = "golden/menus.snbt";
    private static final BlockPos AT = new BlockPos(2, 2, 2);
    private static final int BUTTONS = 24;

    private static final List<String> PROBES = List.of("dirt", "coal", "charcoal", "redstone", "lava_bucket", "water_bucket", "bucket", "iron_ingot",
        "raw_iron", "iron_ore", "cobblestone", "glass_bottle", "oak_log", "wheat_seeds", "diamond_pickaxe", "paper", "blaze_rod", "experience_bottle",
        "potato", "gold_block", "lapis_block", "redstone_block", "ice", "snow_block", "glowstone_dust", "ender_pearl");

    private static List<ItemStack> probes() {
        List<ItemStack> stacks = new ArrayList<>();
        for (String id : PROBES) stacks.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))));
        return stacks;
    }

    private static MenuProvider provider(Block block, BlockEntity be) {
        return block instanceof StandardMachineBlock s ? s.definition().menuOf(be) : be instanceof MenuProvider p ? p : null;
    }

    private static BlockEntity place(GameTestHelper h, Block block, CompoundTag save) {
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, block);
        BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(AT));
        if (be != null && save != null) be.loadCustomOnly(save.copy(), h.getLevel().registryAccess());
        return be;
    }

    private static AbstractContainerMenu client(MenuType<?> type, ServerPlayer player, BlockPos at) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        buf.writeBlockPos(at);
        return type.create(1, player.getInventory(), buf);
    }

    /** Sends the numbers of {@code server} to {@code client} as vanilla does: 16 bits each. */
    private static void sync(AbstractContainerMenu server, AbstractContainerMenu client) {
        server.setSynchronizer(new ContainerSynchronizer() {
            @Override public void sendInitialData(AbstractContainerMenu menu, NonNullList<ItemStack> items, ItemStack carried, int[] data) {
                for (int i = 0; i < data.length; i++) client.setData(i, (short) data[i]);
            }
            @Override public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) {}
            @Override public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) {}
            @Override public void sendDataChange(AbstractContainerMenu menu, int id, int value) { client.setData(id, (short) value); }
        });
        try {
            server.broadcastChanges();
        } catch (UnsupportedOperationException e) {
            // a menu with a packet of its own (the energy terminal): the test player's connection takes none
        }
    }

    private static ListTag slots(AbstractContainerMenu menu, List<ItemStack> probes) {
        ListTag out = new ListTag();
        for (Slot slot : menu.slots) {
            boolean own = slot.container instanceof Inventory;
            String line = slot.x + "," + slot.y + (own ? " player " : " machine ") + (slot instanceof SlotItemHandler s ? s.getSlotIndex() : slot.getContainerSlot());
            if (!own && probes != null) {
                List<String> takes = new ArrayList<>();
                for (ItemStack probe : probes) if (slot.mayPlace(probe))
                    takes.add(BuiltInRegistries.ITEM.getKey(probe.getItem()).getPath() + (slot.getMaxStackSize(probe) == probe.getMaxStackSize() ? "" : "*" + slot.getMaxStackSize(probe)));
                int others = 0;
                for (var item : OWN) if (slot.mayPlace(new ItemStack(item))) others++;
                line += takes.isEmpty() && others == 0 ? " takes nothing" : takes.size() == probes.size() && others == OWN.size() ? " takes all"
                    : " takes " + String.join(" ", takes) + " +" + others;
            }
            if (own && slot.getContainerSlot() % 9 != 0 && slot.getContainerSlot() < 36 && slot.index > 0 && menu.slots.get(slot.index - 1).x == slot.x - 18) continue;   // a row
            out.add(StringTag.valueOf(line));
        }
        return out;
    }

    /** Where a shift-click puts the probes, and how many of the mod's items go to each slot. */
    private static CompoundTag moves(AbstractContainerMenu menu, ServerPlayer player, List<ItemStack> probes) {
        CompoundTag out = new CompoundTag();
        Slot from = menu.slots.stream().filter(s -> s.container instanceof Inventory && s.getContainerSlot() == 9).findFirst().orElse(null);
        if (from == null) return out;
        Map<String, Integer> count = new TreeMap<>();
        for (ItemStack probe : probes) {
            String to = moved(menu, player, from, probe);
            if (to != null) out.putString(BuiltInRegistries.ITEM.getKey(probe.getItem()).getPath(), to);
        }
        for (var item : OWN) {
            String to = moved(menu, player, from, new ItemStack(item));
            if (to != null) count.merge(to, 1, Integer::sum);
        }
        if (!count.isEmpty()) out.putString("own", count.toString());
        return out;
    }

    private static String moved(AbstractContainerMenu menu, ServerPlayer player, Slot from, ItemStack stack) {
        from.set(stack.copy());
        menu.quickMoveStack(player, from.index);
        StringBuilder to = new StringBuilder();
        for (Slot s : menu.slots) if (s.hasItem()) {
            if (!(s.container instanceof Inventory)) to.append(to.isEmpty() ? "" : ",").append(s.index);
            s.set(ItemStack.EMPTY);
        }
        return to.isEmpty() ? null : to.toString();
    }

    /** The items of the mod; a slot says only how many of them it takes. */
    private static final List<net.minecraft.world.item.Item> OWN = BuiltInRegistries.ITEM.stream()
        .filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("mio_icif")).toList();

    private static String name(String getter) { return Character.toLowerCase(getter.charAt(0)) + getter.substring(1); }

    /** Prices of the exchange: another number in every world. */
    private static final java.util.Set<String> RANDOM = java.util.Set.of("buyCost", "sellPayout");

    /** What every getter of the menu says ({@code getStatus} and a value named {@code status} are the same thing). */
    private static CompoundTag values(AbstractContainerMenu menu) {
        Map<String, String> found = new TreeMap<>();
        for (var f : menu.getClass().getFields()) try {
            switch (f.get(menu)) {
                case MachineMenu.Value value -> found.put(f.getName(), "" + value.get());
                case MachineMenu.Wide wide -> found.put(f.getName(), "" + wide.get());
                case MachineMenu.Values row -> found.put(f.getName(), java.util.stream.IntStream.range(0, row.count()).mapToObj(i -> "" + row.get(i)).toList().toString());
                case MachineMenu.Tank tank -> {
                    found.put(f.getName() + "Amount", "" + tank.amount());
                    found.put(f.getName() + "Capacity", "" + tank.capacity());
                    found.put(f.getName(), "" + tank.fluid());
                }
                case null, default -> { }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        for (Class<?> type = menu.getClass(); type != AbstractContainerMenu.class; type = type.getSuperclass()) for (Method m : type.getDeclaredMethods()) {
            Class<?> r = m.getReturnType();
            String name = m.getName().matches("(get|is)[A-Z].*") ? name(m.getName().substring(m.getName().startsWith("is") ? 2 : 3)) : m.getName();
            if (RANDOM.contains(name)) continue;
            if (!Modifier.isPublic(m.getModifiers()) || Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 0 || m.isSynthetic()
                || !(r.isPrimitive() && r != void.class || r == String.class || r.isEnum() || r.isRecord() || r == int[].class)) continue;
            try {
                m.setAccessible(true);
                Object v = m.invoke(menu);
                found.putIfAbsent(name, v instanceof int[] a ? java.util.Arrays.toString(a) : v instanceof Boolean b ? b ? "1" : "0" : String.valueOf(v));
            } catch (ReflectiveOperationException e) {
                found.putIfAbsent(name, "throws " + (e.getCause() == null ? e : e.getCause()).getClass().getSimpleName());
            }
        }
        if (menu instanceof MimicGeneratorMenu mimic) for (int i = 0; i < mimic.getData().getCount(); i++) found.put("value" + i, "" + mimic.value(i));
        CompoundTag out = new CompoundTag();
        found.forEach(out::putString);
        return out;
    }

    private static CompoundTag entry(GameTestHelper h, ServerPlayer player, Block block, CompoundTag save) {
        var registries = h.getLevel().registryAccess();
        BlockPos at = h.absolutePos(AT);
        MenuProvider fresh = provider(block, place(h, block, null));
        AbstractContainerMenu server = fresh == null ? null : fresh.createMenu(1, player.getInventory(), player);
        if (server == null) return null;
        CompoundTag entry = new CompoundTag();
        entry.putString("type", BuiltInRegistries.MENU.getKey(server.getType()).toString());
        ListTag places = slots(server, probes());
        entry.put("slots", places);
        ListTag there = slots(client(server.getType(), player, at), null), here = slots(server, null);
        if (!there.equals(here)) entry.put("client_slots", there);
        CompoundTag moves = moves(server, player, probes());
        if (!moves.isEmpty()) entry.put("moves", moves);
        player.getInventory().clearContent();

        AbstractContainerMenu full = provider(block, place(h, block, save)).createMenu(1, player.getInventory(), player);
        if (full != null) {
            AbstractContainerMenu screen = client(full.getType(), player, at);
            sync(full, screen);
            if (!(full instanceof GeomagneticGeneratorMenu)) entry.put("values", values(screen));   // it shows the field at its place in the world
        }
        CompoundTag buttons = new CompoundTag();
        for (int id = 0; id < BUTTONS; id++) {
            BlockEntity be = place(h, block, save);
            AbstractContainerMenu menu = provider(block, be).createMenu(1, player.getInventory(), player);
            if (menu == null) break;
            player.containerMenu = menu;
            CompoundTag before = be.saveCustomOnly(registries);
            boolean taken = menu.clickMenuButton(player, id);
            CompoundTag changed = difference(before, be.saveCustomOnly(registries));
            player.containerMenu = player.inventoryMenu;
            if (taken || !changed.isEmpty()) buttons.putString("b" + id, taken + " " + changed);
        }
        if (!buttons.isEmpty()) entry.put("buttons", buttons);
        return entry;
    }

    private static CompoundTag difference(CompoundTag a, CompoundTag b) {
        CompoundTag out = new CompoundTag();
        for (String key : new TreeSet<>(b.getAllKeys())) if (!key.endsWith("_time") && !b.get(key).equals(a.get(key))) out.put(key, b.get(key).copy());
        for (String key : a.getAllKeys()) if (!b.contains(key)) out.putString(key, "-");
        return out;
    }

    private static CompoundTag read(String file) throws Exception {
        try (var in = ScreenFormatGameTests.class.getClassLoader().getResourceAsStream(file)) {
            return in == null ? new CompoundTag() : TagParser.parseTag(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static void compare(String path, Tag want, Tag got, List<String> wrong) {
        if (want instanceof CompoundTag a && got instanceof CompoundTag b) {
            for (String key : a.getAllKeys()) compare(path + "." + key, a.get(key), b.get(key), wrong);
            for (String key : b.getAllKeys()) if (!a.contains(key)) wrong.add(path + "." + key + " is new: " + b.get(key));
        } else if (want instanceof ListTag a && got instanceof ListTag b && a.size() == b.size()) {
            for (int i = 0; i < a.size(); i++) compare(path + "[" + i + "]", a.get(i), b.get(i), wrong);
        } else if (!java.util.Objects.equals(want, got)) {
            wrong.add(path + " was " + want + ", is " + got);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyScreenGetsTheSame(GameTestHelper h) throws Exception {
        ServerPlayer player = BlockLootGameTests.survivalPlayer(h);
        player.setPos(h.absoluteVec(AT.getCenter().add(1, 0, 0)));
        CompoundTag saves = read("golden/saves.snbt"), all = new CompoundTag();
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("mio_icif") || !saves.contains(id.getPath())) continue;
            CompoundTag entry = entry(h, player, block, saves.getCompound(id.getPath()).getCompound("in"));
            if (entry != null) all.put(id.getPath(), entry);
        }
        h.setBlock(AT, Blocks.AIR);
        h.getLevel().getServer().getPlayerList().remove(player);
        h.killAllEntities();
        if ("write".equals(System.getenv("SI_GOLDEN"))) {
            Path file = Path.of(System.getProperty("user.dir"));
            while (!Files.exists(file.resolve("build.gradle"))) file = file.getParent();
            file = file.resolve("src/contentTest/resources").resolve(FILE);
            Files.writeString(file, new SnbtPrinterTagVisitor("  ", 0, new ArrayList<>()).visit(all) + "\n");
            h.fail("wrote " + file + " with " + all.size() + " screens; run the tests again without SI_GOLDEN");
        }
        List<String> wrong = new ArrayList<>();
        compare("", read(FILE), all, wrong);
        wrong.forEach(line -> System.out.println("[golden] " + line));
        h.assertTrue(wrong.isEmpty(), wrong.size() + " differences: " + wrong.subList(0, Math.min(8, wrong.size())));
        h.assertTrue(all.size() > 120, "only " + all.size() + " screens");
        h.succeed();
    }
}
