// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.block;

import com.miophas.singularity_iteration.common.armament.Issue;
import com.miophas.singularity_iteration.common.armory.ArmoryRules;
import com.miophas.singularity_iteration.common.armory.SuitCall;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.bastion.build.Stand;
import com.miophas.singularity_iteration.common.bastion.view.GearWall;
import com.miophas.singularity_iteration.common.bastion.view.Handover;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import java.util.Arrays;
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
 */
public final class GearWallBlockEntity extends StatefulBlockEntity {
    /** Blocks that one may be away from the front of the wall and still be handed something. */
    private static final double FAR = 6.5;
    /** Ticks in which one click is one click: a key that is held down is sent again every few ticks. */
    private static final int AGAIN = 6;

    /** One thing on its way: out of the wall or into it. trade: another one goes the other way. who: the number of the entity. */
    public record Job(boolean take, boolean trade, int who, long since, int ticks) {
        long end() { return since + ticks; }
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(GearWall.PLACES, ItemStack.EMPTY);
    private final Job[] jobs = new Job[GearWall.PLACES];
    @Nullable private UUID owner, pressedBy;
    private long pressed = Long.MIN_VALUE / 2;

    public GearWallBlockEntity(BlockPos pos, BlockState state) { super(BastionRegistry.GEAR_WALL_ENTITY.get(), pos, state); }

    public ItemStack item(int place) { return items.get(place); }
    @Nullable public Job job(int place) { return jobs[place]; }

    /** Where the wall stands; null: its block is gone. */
    @Nullable
    public Stand stand() { return getBlockState().getBlock() instanceof GearWallBlock b ? b.stand(getBlockState(), worldPosition) : null; }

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
        if (owner != null || player instanceof FakePlayer) return;
        owner = player.getUUID();
        setChanged();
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
            sound(place, mio_icif_sounds.ARMORY_LATCH.get(), .5F, 1.15F);
            sync();
        } else if (held.isEmpty()) say(player, "empty");
        else put(player, place, held, false);
    }

    private void put(ServerPlayer player, int place, ItemStack held, boolean trade) {
        items.set(place, held.copyWithCount(1));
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
        Stand s = stand();
        return s != null && level != null && level.getEntity(j.who) instanceof ServerPlayer p && p.isAlive() && !p.isSpectator() && level.getGameTime() >= j.since
            && p.distanceToSqr(s.mx(), s.y() + 1, s.mz()) < FAR * FAR ? p : null;
    }

    /** The one step in which it changes hands. */
    private void give(ServerPlayer who, int place, Job j) {
        ItemStack thing = items.get(place), held = who.getMainHandItem();
        jobs[place] = null;
        if (held.isEmpty()) {
            items.set(place, ItemStack.EMPTY);
            who.setItemInHand(InteractionHand.MAIN_HAND, thing);
        } else if (j.trade && takes(held)) {
            ItemStack back = held.copy();
            items.set(place, back);
            who.setItemInHand(InteractionHand.MAIN_HAND, thing);
            jobs[place] = new Job(false, true, who.getId(), level.getGameTime(), Handover.PUT);
        } else if (who.getInventory().getFreeSlot() >= 0) {      // he has taken up something else meanwhile
            items.set(place, ItemStack.EMPTY);
            who.getInventory().add(thing);
        } else say(who, "full");
        sound(place, mio_icif_sounds.SHOWCASE_TAKE.get(), .6F, 1);
        sync();
    }

    private void sound(int place, SoundEvent what, float loud, float pitch) {
        Stand s = stand();
        if (s != null && level != null) level.playSound(null, s.mx(), s.y() + GearWall.middle(place), s.mz(), what, SoundSource.BLOCKS, loud, pitch);
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** The wall is taken down: what hangs in it falls out at its front. */
    void drop() {
        if (level == null) return;
        Stand s = stand();
        double a = s == null ? 0 : Math.toRadians(s.kind().yaw(s.turn()));
        Vec3 at = s == null ? Vec3.atCenterOf(worldPosition) : new Vec3(s.mx() + Math.sin(a), s.y() + .6, s.mz() + Math.cos(a));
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
    }
}
