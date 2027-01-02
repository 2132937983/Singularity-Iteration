// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armament.Issue;
import com.miophas.singularity_iteration.common.armory.ArmoryItemEnergy;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.ArmoryRules;
import com.miophas.singularity_iteration.common.armory.GearCall;
import com.miophas.singularity_iteration.common.armory.HomeTag;
import com.miophas.singularity_iteration.common.armory.PieceStore;
import com.miophas.singularity_iteration.common.armory.SuitCall;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.cube.Rack;
import com.miophas.singularity_iteration.common.bastion.house.Gear;
import com.miophas.singularity_iteration.common.bastion.house.House;
import com.miophas.singularity_iteration.common.bastion.house.OwnedPart;
import com.miophas.singularity_iteration.common.bastion.plan.Asset;
import com.miophas.singularity_iteration.common.bastion.plan.Net;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * 0.1.11.470 (BASTION): what hangs in a {@link GearWallBlock}: three things, whose they are, and what is on its way.
 *
 * <p>A thing that somebody asked for stays in its place, for every rule of the game, until the tick in which the hand has it; then it changes hands in one step. What one sees
 * before is a picture. So there is never a moment in which it belongs to nobody, and whatever goes wrong on the way (he dies, he leaves, the world stops), nothing has happened yet.
 *
 * <p>What was taken keeps its place: an empty place knows by its number ({@link HomeTag}) what it waits for, until something else is hung there. The nearest Armory of the same owner
 * charges and mends what hangs here ({@link House}), and sends it after him from there ({@link GearCall}).
 */
public final class GearWallBlockEntity extends StatefulBlockEntity implements PieceStore, OwnedPart {
    /** Blocks that one may be away from the front of the wall and still be handed something. */
    private static final double FAR = 6.5;
    /** Ticks in which one click is one click: a key that is held down is sent again every few ticks. */
    private static final int AGAIN = 6;

    /** One thing on its way: out of the wall or into it. trade: another one goes the other way. who: the number of the entity. */
    public record Job(boolean take, boolean trade, int who, long since, int ticks) {
        long end() { return since + ticks; }
    }

    /** 0.1.11.488: where it is, for who stands before it: the middle of its foot, how high it is, where it looks (degrees), how far its blocks are stretched along a diagonal. */
    public record Front(double mx, double y, double mz, float high, float yaw, float stretch) {
        public double x(double out) { return mx + Math.sin(Math.toRadians(yaw)) * out; }
        public double z(double out) { return mz + Math.cos(Math.toRadians(yaw)) * out; }
        private double away(Player p) { return p.distanceToSqr(mx, y + Math.min(1, high / 2), mz); }
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(GearWall.PLACES, ItemStack.EMPTY);
    private final Job[] jobs = new Job[GearWall.PLACES];
    /** What an empty place waits for: its number, 0: nothing; and its kind. with: a bit for each place whose thing left with a suit, and comes back with it. */
    private final long[] waits = new long[GearWall.PLACES];
    private final String[] kinds = {"", "", ""};
    private int with;
    /** Something leaves or comes from afar: the shutters are up until then. */
    private long stirs;
    /** What the clients last saw of the charge and the wear. */
    private int shown;
    private boolean unloads;
    @Nullable private UUID owner, pressedBy;
    private long pressed = Long.MIN_VALUE / 2;

    public GearWallBlockEntity(BlockPos pos, BlockState state) { super(state.getBlock() instanceof RackBlock ? BastionRegistry.RACK_ENTITY.get() : BastionRegistry.GEAR_WALL_ENTITY.get(), pos, state); }

    /** 0.1.11.488: it is one block of a row ({@link RackBlock}) and holds one thing. */
    public boolean rack() { return getBlockState().getBlock() instanceof RackBlock; }
    public int places() { return rack() ? 1 : GearWall.PLACES; }

    public ItemStack item(int place) { return items.get(place); }
    @Nullable public Job job(int place) { return jobs[place]; }

    /** Where the wall stands; null: its block is gone. */
    @Nullable
    public Stand stand() { return getBlockState().getBlock() instanceof GearWallBlock b ? b.stand(getBlockState(), worldPosition) : null; }

    /** Where it is; null: its block is gone. */
    @Nullable
    public Front front() {
        if (rack()) return new Front(worldPosition.getX() + .5, worldPosition.getY(), worldPosition.getZ() + .5, 1, -getBlockState().getValue(RackBlock.FACING).toYRot(), 1);
        Stand s = stand();
        return s == null ? null : new Front(s.mx(), s.y(), s.mz(), 4, s.kind().yaw(s.turn()), s.layout().stretch());
    }

    /** The height of a place over its foot; how far before its middle a thing ends that comes out. */
    public float middle(int place) { return rack() ? .5F : GearWall.middle(place); }
    private double out() { return rack() ? .5 + Rack.OUT : GearWall.OUT; }

    /** 0.1.11.488: blocks of a row that a thing takes. */
    public static int takesUp(ItemStack thing) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(thing.getItem());
        Issue i = Singularity_Iteration.MOD_ID.equals(id.getNamespace()) ? Issue.of(id.getPath()) : null;
        return i != null && LONG.contains(i.hold()) ? 2 : 1;
    }

    private static final Set<String> LONG = Set.of("drill", "saw", "saber", "rifle", "cannon", "shoulder", "bow", "shield", "rod", "axe", "shovel");

    /** There is room for it in the row, beside what the others hold or wait for. */
    private boolean room(ItemStack thing) {
        if (!rack() || level == null) return true;
        List<GearWallBlockEntity> row = RackBlock.row(level, worldPosition);
        int n = takesUp(thing);
        for (GearWallBlockEntity w : row) if (w != this) { ItemStack s = w.items.get(0).isEmpty() ? w.ghost(0) : w.items.get(0); if (!s.isEmpty()) n += takesUp(s); }
        return n <= Math.max(2, row.size());
    }

    /** What one works or fights with. Armour hangs in a bay, and a block is to be built. */
    public static boolean takes(ItemStack held) {
        if (!ArmoryRules.isSummonable(held) || held.getMaxStackSize() != 1 || held.getItem() instanceof BlockItem) return false;
        EquipmentSlot slot = ArmoryRules.naturalSlot(held);
        if (slot != null && slot.getType() != EquipmentSlot.Type.HAND) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(held.getItem());
        if (held.isDamageableItem() || held.has(DataComponents.TOOL) || Singularity_Iteration.MOD_ID.equals(id.getNamespace()) && Issue.of(id.getPath()) != null) return true;
        boolean[] strikes = {false};      // a weapon of another mod that runs on energy and never wears
        held.forEachModifier(EquipmentSlot.MAINHAND, (what, how) -> strikes[0] = true);
        return strikes[0];
    }

    // ------------------------------------------------------------------ whose it is
    void claim(Player player) {
        if (!(player instanceof FakePlayer)) builtFor(player.getUUID(), player.getScoreboardName());
    }

    @Override
    public void builtFor(UUID who, String name) {
        if (owner != null) return;
        owner = who;
        setChanged();
        House.here(this, owner, Net.Kind.RACK);
    }

    @Nullable @Override public UUID owner() { return owner; }

    @Override
    public void onLoad() {
        super.onLoad();
        unloads = false;
        House.here(this, owner, Net.Kind.RACK);
        tell();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        unloads = true;
        House.sleeps(this);
    }

    @Override
    public void setRemoved() {
        if (!unloads) House.gone(this);
        super.setRemoved();
    }

    /** Its Armory looks again at what there is to do. */
    private void tell() {
        var armory = House.armory(this);
        if (armory != null) armory.maintenance().markDirty();
    }

    /** True when it is his. */
    public boolean belongsTo(Player player) { return owner != null && owner.equals(player.getUUID()); }

    private boolean admits(ServerPlayer player, long now) {
        boolean again = player.getUUID().equals(pressedBy) && now - pressed >= 0 && now - pressed < AGAIN;
        pressedBy = player.getUUID();
        pressed = now;
        if (again) return false;
        claim(player);
        if (owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2)) return true;
        say(player, "not_owner");
        return false;
    }

    private static void say(Player player, String what, Object... with) { player.displayClientMessage(Component.translatable("message.mio_icif.gear_wall." + what, with), true); }

    // ------------------------------------------------------------------ a click
    /** With a thing: it goes into the place, and what was there comes to the hand. With an empty hand: what is there comes. */
    void use(ServerPlayer player, int place, ItemStack held) {
        if (level == null || !player.isAlive() || player.isSpectator() || !admits(player, level.getGameTime()) || jobs[place] != null) return;
        boolean full = !items.get(place).isEmpty();
        if (full) {
            jobs[place] = new Job(true, !held.isEmpty(), player.getId(), level.getGameTime(), SuitCall.pressed(player) ? Handover.HASTE : Handover.TAKE);
            sync();
        } else if (!held.isEmpty()) { if (room(held)) put(player, place, held, false); else say(player, "narrow"); }
        else if (waits[place] == 0) say(player, "empty");
        else player.displayClientMessage(GearCall.home(player, this, place), true);
    }

    /** The same from the lattice view: with what is in the hand, when the wall takes such a thing. */
    public void click(ServerPlayer player, int place) {
        ItemStack held = player.getMainHandItem();
        use(player, place, takes(held) ? held : ItemStack.EMPTY);
    }

    private void put(ServerPlayer player, int place, ItemStack held, boolean trade) {
        hang(place, held.copyWithCount(1));
        held.shrink(1);
        jobs[place] = new Job(false, trade, player.getId(), level.getGameTime(), Handover.PUT);
        sync();
    }

    static void tick(GearWallBlockEntity wall, long now) {
        for (int p = 0; p < wall.jobs.length; p++) {
            Job j = wall.jobs[p];
            if (j == null) continue;
            if (j.take) {
                ServerPlayer who = wall.receiver(j);
                if (who == null || wall.items.get(p).isEmpty()) { wall.jobs[p] = null; wall.sync(); }      // it is where it was
                else if (now >= j.end()) wall.give(who, p, j);
            } else {
                if (now == j.since + Handover.seated(j.ticks)) wall.sound(p, mio_icif_sounds.SHOWCASE_PLACE.get(), .7F, 1);
                if (now >= j.end() || now < j.since) { wall.jobs[p] = null; wall.setChanged(); }      // everybody knows when it ends
            }
        }
    }

    /** Who is to have it, when he is still there to take it. */
    @Nullable
    private ServerPlayer receiver(Job j) {
        Front s = front();
        return s != null && level != null && level.getEntity(j.who) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && level.getGameTime() >= j.since && s.away(p) < FAR * FAR ? p : null;
    }

    /** The one step in which it changes hands. */
    private void give(ServerPlayer who, int place, Job j) {
        ItemStack thing = items.get(place), held = who.getMainHandItem();
        boolean gone = true;
        jobs[place] = null;
        if (held.isEmpty()) {
            leave(place, false);
            who.setItemInHand(InteractionHand.MAIN_HAND, thing);
        } else if (j.trade && takes(held)) {
            ItemStack back = held.copy();
            leave(place, false);
            hang(place, back);
            who.setItemInHand(InteractionHand.MAIN_HAND, thing);
            jobs[place] = new Job(false, true, who.getId(), level.getGameTime(), Handover.PUT);
        } else if (who.getInventory().getFreeSlot() >= 0) {      // he has taken up something else meanwhile
            leave(place, false);
            who.getInventory().add(thing);
        } else {
            say(who, "full");
            gone = false;
        }
        if (gone && level != null) level.playSound(null, who.getX(), who.getY() + 1.1, who.getZ(), Gear.ready(thing), SoundSource.PLAYERS, .8F, 1);
        sync();
    }

    // ------------------------------------------------------------------ its own place
    private void hang(int place, ItemStack thing) {
        List<GearWallBlockEntity> beside = House.beside(this);
        long n = HomeTag.keep(thing);
        boolean twin = holds(n, thing);
        for (GearWallBlockEntity w : beside) twin |= w.holds(n, thing);
        if (twin) n = HomeTag.renew(thing);      // a copy of one that hangs here: it is another thing, and no suit means it
        for (GearWallBlockEntity w : beside) w.forget(n);
        forget(n);
        items.set(place, thing);
        waits[place] = 0;
        kinds[place] = "";
        with &= ~(1 << place);
    }

    private boolean holds(long number, ItemStack but) {
        for (ItemStack s : items) if (s != but && number != 0 && HomeTag.of(s) == number) return true;
        return false;
    }

    private ItemStack leave(int place, boolean suit) {
        ItemStack thing = items.get(place);
        waits[place] = HomeTag.keep(thing);
        kinds[place] = Gear.type(thing);
        with = suit ? with | 1 << place : with & ~(1 << place);
        items.set(place, ItemStack.EMPTY);
        return thing;
    }

    /** It hangs somewhere else now: nobody waits for it any more. */
    private void forget(long number) {
        for (int i = 0; i < waits.length; i++) if (number != 0 && waits[i] == number) {
            waits[i] = 0;
            kinds[i] = "";
            with &= ~(1 << i);
            sync();
        }
    }

    /** What an empty place waits for; 0: nothing. */
    public long waits(int place) { return items.get(place).isEmpty() ? waits[place] : 0; }

    /** The kind of it, for a name. */
    public ItemStack ghost(int place) {
        ResourceLocation id = waits(place) == 0 ? null : ResourceLocation.tryParse(kinds[place]);
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    /** It left with a suit, and comes back with it. */
    public boolean withSuit(int place) { return (with & 1 << place) != 0; }

    /** {@code stack} has its place here. */
    public boolean awaits(ItemStack stack) { return home(HomeTag.of(stack)) >= 0; }

    private int home(long number) {
        for (int i = 0; i < waits.length; i++) if (number != 0 && waits(i) == number) return i;
        return -1;
    }

    /** What hangs in a place, or what it waits for, as the plans see it; null: neither. Of what is out only its number and its kind are known, so it counts as somebody's own. */
    @Nullable
    public Asset asset(int place) {
        ItemStack s = items.get(place);
        if (s.isEmpty()) return waits[place] == 0 ? null : new Asset(waits[place], kinds[place], "", Set.of(), 1, 1, true, worldPosition.asLong());
        if (HomeTag.of(s) == 0 && HomeTag.keep(s) != 0) setChanged();      // it came here in a way that gave it none
        return HomeTag.of(s) == 0 ? null : Gear.asset(s, HomeTag.of(s), worldPosition.asLong());
    }

    // ------------------------------------------------------------------ from afar
    /** It leaves to fly to somebody. suit: it goes with a suit, and comes back with it. */
    public ItemStack fetch(int place, boolean suit) {
        if (items.get(place).isEmpty() || jobs[place] != null) return ItemStack.EMPTY;
        ItemStack thing = leave(place, suit);
        stir(place, mio_icif_sounds.SHOWCASE_TAKE.get());
        return thing;
    }

    /** To its own place; what has none here, to one that waits for nothing. */
    @Override
    public ItemStack storePiece(ArmoryPiece piece, ItemStack stack) {
        if (!takes(stack)) return stack;
        int to = home(HomeTag.of(stack));
        for (int i = 0; i < places() && to < 0 && (room(stack) || home(HomeTag.of(stack)) >= 0); i++) if (items.get(i).isEmpty() && waits[i] == 0 && jobs[i] == null) to = i;
        if (to < 0) return stack;
        hang(to, stack.copyWithCount(1));
        stir(to, mio_icif_sounds.SHOWCASE_PLACE.get());
        return stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    public Vec3 mouth(ItemStack stack) {
        long n = HomeTag.of(stack);
        for (int i = 0; i < waits.length; i++) if (n != 0 && (waits(i) == n || HomeTag.of(items.get(i)) == n)) return mouth(i);
        return mouth(rack() ? 0 : 1);
    }

    /** Before a place, where its carrier ends. */
    public Vec3 mouth(int place) {
        Front s = front();
        return s == null ? Vec3.atCenterOf(worldPosition) : new Vec3(s.x(out()), s.y() + middle(place), s.z(out()));
    }

    /** Ticks that the shutters stay up for what leaves or comes by itself; and that they may be told to be up before. */
    private static final int STIRS = 50, AHEAD = 400;

    private void stir(int place, SoundEvent what) {
        if (level != null) stirs = level.getGameTime() + STIRS;
        sound(place, what, .6F, 1);
        sync();
    }

    public boolean stirs(long now) { return now < stirs && stirs - now <= STIRS + AHEAD; }

    /** Something leaves in so many ticks: the shutters go up now. */
    public void readies(long ticks) {
        if (level != null) stirs = level.getGameTime() + Math.min(AHEAD, ticks) + STIRS;
        sync();
    }

    /** Near enough that the units hand it over. */
    public boolean reaches(Player p) {
        Front s = front();
        return s != null && p.level() == level && s.away(p) < FAR * FAR;
    }

    /** The Armory has charged and mended what hangs here. The clients hear of it when one could see it. */
    public void tended() {
        int sum = 0;
        for (ItemStack s : items) {
            float charge = ArmoryItemEnergy.fraction(s);
            sum = sum * 97 + (charge < 0 ? 0 : 1 + Math.round(charge * 8)) + (s.isDamaged() ? 10 + 8 * s.getDamageValue() / Math.max(1, s.getMaxDamage()) : 0);
        }
        super.setChanged();
        if (sum != shown) {
            shown = sum;
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void sound(int place, SoundEvent what, float loud, float pitch) {
        Front s = front();
        if (s != null && level != null) level.playSound(null, s.mx(), s.y() + middle(place), s.mz(), what, SoundSource.BLOCKS, loud, pitch);
    }

    private void sync() {
        setChanged();
        tell();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** The wall is taken down: what hangs in it falls out at its front. */
    void drop() {
        if (level == null) return;
        Front s = front();
        Vec3 at = s == null ? Vec3.atCenterOf(worldPosition) : new Vec3(s.x(1), s.y() + .6, s.z(1));
        for (ItemStack stack : items) Containers.dropItemStack(level, at.x, at.y, at.z, stack.copy());
        items.replaceAll(i -> ItemStack.EMPTY);
        Arrays.fill(jobs, null);
    }

    // ------------------------------------------------------------------ on disk and on the way to the client
    private static final int NUMBERS = 4;

    @Override
    protected void state(StateIO s) {
        super.state(s);
        for (int i = 0; i < items.size(); i++) items.set(i, s.opt("Item" + i, items.get(i), StateIO.SYNC));
        owner = s.opt("Owner", owner);
        for (int i = 0; i < waits.length; i++) {
            waits[i] = s.opt("Waits" + i, waits[i], 0L, StateIO.SYNC);
            kinds[i] = s.opt("Kind" + i, kinds[i], "", StateIO.SYNC);
        }
        with = s.opt("With", with, 0);
        stirs = s.opt("Stirs", stirs, 0L, StateIO.SYNC_ONLY);
        s.beside(tag -> {
            long[] v = new long[jobs.length * NUMBERS];
            for (int i = 0; i < jobs.length; i++) {
                Job j = jobs[i];
                if (j == null) continue;
                v[i * NUMBERS] = j.take ? j.trade ? 3 : 1 : j.trade ? 4 : 2;
                v[i * NUMBERS + 1] = j.who;
                v[i * NUMBERS + 2] = j.since;
                v[i * NUMBERS + 3] = j.ticks;
            }
            tag.putLongArray("Jobs", v);
        }, tag -> {
            long[] v = tag.getLongArray("Jobs");
            for (int i = 0; i < jobs.length; i++) {
                int how = v.length < jobs.length * NUMBERS ? 0 : (int) v[i * NUMBERS];
                jobs[i] = how == 0 ? null : new Job((how & 1) != 0, how >= 3, (int) v[i * NUMBERS + 1], v[i * NUMBERS + 2], Math.max(1, (int) v[i * NUMBERS + 3]));
            }
        }, StateIO.SYNC_ONLY);
        if (s.loading()) Ear.news(this);
    }
}
