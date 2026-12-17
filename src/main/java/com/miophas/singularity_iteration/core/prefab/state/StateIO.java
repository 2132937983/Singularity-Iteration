package com.miophas.singularity_iteration.core.prefab.state;

import com.miophas.singularity_iteration.core.prefab.inventory.StoredItems;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * <b>EN:</b> One pass over the state of a block entity (0.1.11.389). A block entity names each field once, in
 * {@link com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity#state}; the pass saves it, loads it,
 * sends it to the clients, or takes it off the item of a machine that a wrench picked up:
 * <pre>{@code
 * @Override protected void state(StateIO s) {
 *     super.state(s);
 *     speed = s.io("Speed", speed, SYNC);
 *     cooldown = s.io("Cooldown", cooldown, PLACE);
 *     s.items("Items", inventory);
 *     if (s.loading()) speed = Math.min(speed, MAX);
 * }
 * }</pre>
 * A key that a save does not have leaves the field as it is. {@code opt} is for a value that is saved only when it differs
 * from the normal one: without the key the field gets the normal one.
 *
 * <p><b>ZH:</b> 对方块实体状态的一次遍历。方块实体在 {@code state} 里把每个字段只写一遍，保存、读取、发给客户端、
 * 从扳手拆下的物品上去掉，都由这次遍历完成。存档里没有的键不改变字段；{@code opt} 用于只在不等于常规值时才保存的值，
 * 缺键时字段恢复为常规值。
 *
 * <p><b>JA:</b> ブロックエンティティの状態を一巡する処理。各フィールドを {@code state} に一度だけ書けば、保存、読み込み、
 * クライアントへの送信、レンチで外したアイテムからの除去をすべて行う。セーブにないキーはフィールドを変えない。{@code opt} は
 * 通常値と異なるときだけ保存する値に使い、キーがなければ通常値に戻す。
 */
public final class StateIO {
    /** Also sent to the clients. */
    public static final int SYNC = 1;
    /** Sent to the clients only, never saved. */
    public static final int SYNC_ONLY = 2;
    /** Belongs to the place where the machine stands (positions, timers, links): not on the item of a machine picked up. */
    public static final int PLACE = 4;
    /** A reading or a cursor that the machine makes again by itself: not on an item, also not on one from an older version. */
    public static final int READING = 8;

    @ApiStatus.Internal
    public enum Pass { SAVE, SEND, LOAD, RECEIVE, PICK_UP, CLEAN_ITEM, LIST_ITEMS }

    private final Pass pass;
    private final CompoundTag tag;
    private final HolderLookup.Provider registries;
    private final List<StoredItems> inventories = new ArrayList<>();

    @ApiStatus.Internal
    public StateIO(Pass pass, CompoundTag tag, HolderLookup.Provider registries) {
        this.pass = pass;
        this.tag = tag;
        this.registries = registries;
    }

    /** The fields get values: from a save, or on a client from the server. */
    public boolean loading() { return pass == Pass.LOAD || pass == Pass.RECEIVE; }

    /** On a client, with what the server sent (only the fields with {@link #SYNC} or {@link #SYNC_ONLY}). */
    public boolean receiving() { return pass == Pass.RECEIVE; }

    /** The values go to a save. */
    public boolean saving() { return pass == Pass.SAVE; }

    /** The values go to the clients. */
    public boolean sending() { return pass == Pass.SEND; }

    /** The tag of this pass, for old keys. Keys written here directly are the caller's: no flag applies to them. */
    public CompoundTag tag() { return tag; }

    public HolderLookup.Provider registries() { return registries; }

    /** When {@link #loading}: the tag has this key. */
    public boolean has(String key) { return loading() && tag.contains(key); }

    private static int flags(int[] about) {
        int flags = 0;
        for (int flag : about) flags |= flag;
        return flags;
    }

    private boolean reads(String key, int type) {
        return loading() && tag.contains(key, type);
    }

    /** True when the value goes into the tag now; takes the key off an item. */
    private boolean writes(String key, int flags) {
        switch (pass) {
            case SAVE -> { return (flags & SYNC_ONLY) == 0; }
            case SEND -> { return (flags & (SYNC | SYNC_ONLY)) != 0; }
            case PICK_UP -> { if ((flags & (PLACE | READING)) != 0) tag.remove(key); }
            case CLEAN_ITEM -> { if ((flags & READING) != 0) tag.remove(key); }
            default -> { }
        }
        return false;
    }

    /** The tag could have had the key, and did not. */
    private boolean missing(int flags) {
        return pass == Pass.LOAD || pass == Pass.RECEIVE && (flags & (SYNC | SYNC_ONLY)) != 0;
    }

    // ------------------------------------------------------------------ always saved

    public boolean io(String key, boolean value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getBoolean(key);
        if (writes(key, flags)) tag.putBoolean(key, value);
        return value;
    }

    public byte io(String key, byte value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getByte(key);
        if (writes(key, flags)) tag.putByte(key, value);
        return value;
    }

    public int io(String key, int value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getInt(key);
        if (writes(key, flags)) tag.putInt(key, value);
        return value;
    }

    public long io(String key, long value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getLong(key);
        if (writes(key, flags)) tag.putLong(key, value);
        return value;
    }

    public float io(String key, float value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getFloat(key);
        if (writes(key, flags)) tag.putFloat(key, value);
        return value;
    }

    public double io(String key, double value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getDouble(key);
        if (writes(key, flags)) tag.putDouble(key, value);
        return value;
    }

    public String io(String key, String value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_STRING)) return tag.getString(key);
        if (writes(key, flags)) tag.putString(key, value);
        return value;
    }

    public int[] io(String key, int[] value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_INT_ARRAY)) return tag.getIntArray(key);
        if (writes(key, flags)) tag.putIntArray(key, value);
        return value;
    }

    /** By name; a name that the enum does not have leaves the field as it is. */
    public <E extends Enum<E>> E io(String key, E value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_STRING)) return named(tag.getString(key), value);
        if (writes(key, flags)) tag.putString(key, value.name());
        return value;
    }

    private static <E extends Enum<E>> E named(String name, E otherwise) {
        for (E constant : otherwise.getDeclaringClass().getEnumConstants()) if (constant.name().equals(name)) return constant;
        return otherwise;
    }

    // ------------------------------------------------------------------ saved only when not the normal value

    public boolean opt(String key, boolean value, boolean normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getBoolean(key);
        if (writes(key, flags) && value != normal) tag.putBoolean(key, value);
        return missing(flags) ? normal : value;
    }

    public byte opt(String key, byte value, byte normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getByte(key);
        if (writes(key, flags) && value != normal) tag.putByte(key, value);
        return missing(flags) ? normal : value;
    }

    public int opt(String key, int value, int normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getInt(key);
        if (writes(key, flags) && value != normal) tag.putInt(key, value);
        return missing(flags) ? normal : value;
    }

    public long opt(String key, long value, long normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getLong(key);
        if (writes(key, flags) && value != normal) tag.putLong(key, value);
        return missing(flags) ? normal : value;
    }

    public float opt(String key, float value, float normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getFloat(key);
        if (writes(key, flags) && value != normal) tag.putFloat(key, value);
        return missing(flags) ? normal : value;
    }

    public double opt(String key, double value, double normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_ANY_NUMERIC)) return tag.getDouble(key);
        if (writes(key, flags) && value != normal) tag.putDouble(key, value);
        return missing(flags) ? normal : value;
    }

    public String opt(String key, String value, String normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_STRING)) return tag.getString(key);
        if (writes(key, flags) && !value.equals(normal)) tag.putString(key, value);
        return missing(flags) ? normal : value;
    }

    public <E extends Enum<E>> E opt(String key, E value, E normal, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_STRING)) return named(tag.getString(key), normal);
        if (writes(key, flags) && value != normal) tag.putString(key, value.name());
        return missing(flags) ? normal : value;
    }

    /** A position as three numbers, {@code keys} + X, Y and Z ("core" makes coreX, coreY, coreZ); none is no key. */
    @Nullable
    public BlockPos pos(String key, @Nullable BlockPos value, int... about) {
        int flags = flags(about);
        String x = key + "X", y = key + "Y", z = key + "Z";
        if (reads(x, Tag.TAG_ANY_NUMERIC)) return new BlockPos(tag.getInt(x), tag.getInt(y), tag.getInt(z));
        boolean write = writes(x, flags) | writes(y, flags) | writes(z, flags);
        if (write && value != null) {
            tag.putInt(x, value.getX());
            tag.putInt(y, value.getY());
            tag.putInt(z, value.getZ());
        }
        return value;
    }

    /** An empty stack is no key. */
    public FluidStack opt(String key, FluidStack value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_COMPOUND)) return FluidStack.parse(registries, tag.getCompound(key)).orElse(FluidStack.EMPTY);
        if (writes(key, flags) && !value.isEmpty()) tag.put(key, value.save(registries));
        return missing(flags) ? FluidStack.EMPTY : value;
    }

    /** An empty stack is no key. */
    public ItemStack opt(String key, ItemStack value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_COMPOUND)) return ItemStack.parse(registries, tag.getCompound(key)).orElse(ItemStack.EMPTY);
        if (writes(key, flags) && !value.isEmpty()) tag.put(key, value.save(registries));
        return missing(flags) ? ItemStack.EMPTY : value;
    }

    /** Null is no key. */
    @Nullable
    public UUID opt(String key, @Nullable UUID value, int... about) {
        int flags = flags(about);
        if (loading() && tag.hasUUID(key)) return tag.getUUID(key);
        if (writes(key, flags) && value != null) tag.putUUID(key, value);
        return missing(flags) ? null : value;
    }

    /** Null is no key. */
    @Nullable
    public ResourceLocation opt(String key, @Nullable ResourceLocation value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_STRING)) return ResourceLocation.tryParse(tag.getString(key));
        if (writes(key, flags) && value != null) tag.putString(key, value.toString());
        return missing(flags) ? null : value;
    }

    /** A side by its own name ("north"). */
    public Direction io(String key, Direction value, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_STRING)) return Direction.CODEC.byName(tag.getString(key), value);
        if (writes(key, flags)) tag.putString(key, value.getSerializedName());
        return value;
    }

    /** A position as an array of three numbers; null is no key. */
    @Nullable
    public BlockPos opt(String key, @Nullable BlockPos value, int... about) {
        int flags = flags(about);
        if (loading() && tag.contains(key)) return NbtUtils.readBlockPos(tag, key).orElse(null);
        if (writes(key, flags) && value != null) tag.put(key, NbtUtils.writeBlockPos(value));
        return missing(flags) ? null : value;
    }

    /** Keys that nothing reads here any more, or that a parent saves: taken off an item as the flag says. */
    public void off(int about, String... keys) {
        for (String key : keys) writes(key, about | SYNC_ONLY);
    }

    // ------------------------------------------------------------------ collections that stay the same object

    /** The bytes of an array whose length does not change; another length is not read. */
    public void bytes(String key, byte[] values, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_BYTE_ARRAY)) {
            byte[] saved = tag.getByteArray(key);
            if (saved.length == values.length) System.arraycopy(saved, 0, values, 0, saved.length);
        } else if (writes(key, flags)) tag.putByteArray(key, values.clone());
    }

    /** Sides as the bits of one number. */
    public void sides(String key, Set<Direction> sides, int... about) {
        int flags = flags(about), bits = 0;
        if (missing(flags)) sides.clear();
        if (reads(key, Tag.TAG_INT)) {
            sides.clear();
            bits = tag.getInt(key);
            for (Direction side : Direction.values()) if ((bits & 1 << side.get3DDataValue()) != 0) sides.add(side);
        } else if (writes(key, flags)) {
            for (Direction side : sides) bits |= 1 << side.get3DDataValue();
            tag.putInt(key, bits);
        }
    }

    /** Sides in their order; none is no key. */
    public void order(String key, List<Direction> sides, int... about) {
        int flags = flags(about);
        if (missing(flags)) sides.clear();
        if (reads(key, Tag.TAG_INT_ARRAY)) for (int side : tag.getIntArray(key)) sides.add(Direction.from3DDataValue(side));
        else if (writes(key, flags) && !sides.isEmpty()) tag.putIntArray(key, sides.stream().mapToInt(Direction::get3DDataValue).toArray());
    }

    /** Stacks that keep their place, under "slot0", "slot1" and so on. */
    public void grid(String key, ItemStack[] stacks, int... about) {
        part(key, () -> {
            CompoundTag saved = new CompoundTag();
            for (int i = 0; i < stacks.length; i++) if (!stacks[i].isEmpty()) saved.put("slot" + i, stacks[i].save(registries));
            return saved;
        }, saved -> {
            for (int i = 0; i < stacks.length; i++) stacks[i] = ItemStack.parseOptional(registries, saved.getCompound("slot" + i));
        }, about);
    }

    public void positions(String key, Collection<BlockPos> positions, int... about) {
        int flags = flags(about);
        if (missing(flags)) positions.clear();
        if (reads(key, Tag.TAG_LIST)) {
            for (Tag entry : tag.getList(key, Tag.TAG_INT_ARRAY))
                if (entry instanceof IntArrayTag at && at.size() == 3) positions.add(new BlockPos(at.get(0).getAsInt(), at.get(1).getAsInt(), at.get(2).getAsInt()));
        } else if (writes(key, flags)) {
            ListTag list = new ListTag();
            for (BlockPos position : positions) list.add(NbtUtils.writeBlockPos(position));
            tag.put(key, list);
        }
    }

    /** Stacks without slots; an empty list is no key. */
    public void stacks(String key, Collection<ItemStack> stacks, int... about) {
        int flags = flags(about);
        if (missing(flags)) stacks.clear();
        if (reads(key, Tag.TAG_LIST)) {
            for (Tag entry : tag.getList(key, Tag.TAG_COMPOUND)) ItemStack.parse(registries, entry).filter(stack -> !stack.isEmpty()).ifPresent(stacks::add);
        } else if (writes(key, flags)) {
            ListTag list = new ListTag();
            for (ItemStack stack : stacks) if (!stack.isEmpty()) list.add(stack.save(registries));
            if (!list.isEmpty()) tag.put(key, list);
        }
    }

    // ------------------------------------------------------------------ parts that save themselves

    /** A part that puts its own keys beside the others; {@code load} also runs without them. Nothing is taken off an item. */
    public void beside(Consumer<CompoundTag> save, Consumer<CompoundTag> load, int... about) {
        if (pass == Pass.LOAD || pass == Pass.RECEIVE && (flags(about) & SYNC) != 0) load.accept(tag);
        else if (pass == Pass.SAVE || pass == Pass.SEND && (flags(about) & SYNC) != 0) save.accept(tag);
    }

    /** A part with its own format; {@code load} runs only when the tag has the key. */
    public void part(String key, Supplier<? extends Tag> save, Consumer<CompoundTag> load, int... about) {
        int flags = flags(about);
        if (reads(key, Tag.TAG_COMPOUND)) load.accept(tag.getCompound(key));
        else if (writes(key, flags)) tag.put(key, save.get());
    }

    public void items(String key, @Nullable StoredItems items, int... about) {
        if (items == null) return;
        if (pass == Pass.LIST_ITEMS) inventories.add(items);
        else part(key, () -> items.serializeNBT(registries), saved -> items.deserializeNBT(registries, saved), about);
    }

    /** The inventories named in a {@link Pass#LIST_ITEMS} pass. */
    @ApiStatus.Internal
    public List<StoredItems> inventories() { return inventories; }

    public void tank(String key, FluidTank tank, int... about) {
        part(key, () -> tank.writeToNBT(registries, new CompoundTag()), saved -> tank.readFromNBT(registries, saved), about);
    }
}
