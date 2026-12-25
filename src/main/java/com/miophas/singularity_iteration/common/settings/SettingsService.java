package com.miophas.singularity_iteration.common.settings;

import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.menu.base.MachineMenu;
import com.miophas.singularity_iteration.common.network.AreaPreviewPacket;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Fate;
import com.miophas.singularity_iteration.common.settings.SettingsTransfer.Outcome;
import com.miophas.singularity_iteration.common.util.BlockEditPermission;
import com.miophas.singularity_iteration.common.util.Quantity;
import com.miophas.singularity_iteration.core.api.machine.IJadeDisplayDelegate;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import com.miophas.singularity_iteration.core.runtime.processing.MachineMenuAccess;
import com.miophas.singularity_iteration.core.runtime.state.EntityState;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.446: what a player does with the settings of machines: copy, paste to one or to all of the same kind in a box, back to the
 * first settings, undo. The settings card and the keys in a machine window both end here. Each machine that is read or written is
 * asked for the player's right first; a batch asks for a second click after it showed its box. Server thread only.
 */
public final class SettingsService {
    private SettingsService() {}

    private static final String K = "message.mio_icif.settings.";
    /** The most machines of one batch. */
    public static final int MAX_MACHINES = 256;
    private static final int MAX_UNDO = 8, CONFIRM_TICKS = 200;
    /** Undo reaches machines that the player can walk to, not those at the other end of the world. */
    private static final double UNDO_REACH = 128;

    /** Text for the player, and whether it went as asked. */
    public record Said(Component text, boolean good) {}

    private record Before(ResourceKey<Level> level, BlockPos pos, SettingsRecord settings) {
        boolean at(Level where, BlockPos place) { return level == where.dimension() && pos.equals(place); }
    }
    private record Asked(BlockPos pos, SettingsCard card, long until) {}

    private static final EntityState<Deque<List<Before>>> UNDO = EntityState.kept();
    private static final EntityState<SettingsRecord> CLIPBOARD = EntityState.kept();
    private static final EntityState<Asked> ASKED = EntityState.perLife();

    private static Said copied(StatefulBlockEntity machine, SettingsRecord record) {
        MutableComponent text = Component.translatable(K + "copied", record.machineName(), record.lines().size());
        int large = machine.settingSheet().all().size() - record.lines().size();
        return large == 0 ? new Said(text, true) : new Said(text.append(more("large", large)).withStyle(ChatFormatting.GOLD), false);
    }

    // ---- the machine ----

    /** The machine at {@code pos}: for a part of a big machine without settings of its own, the core. Null when there is none that could have settings. */
    public static @Nullable StatefulBlockEntity machine(Level level, BlockPos pos) {
        BlockEntity found = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        if (found instanceof StatefulBlockEntity own && !own.settingSheet().isEmpty()) return own;
        if (found instanceof IJadeDisplayDelegate part && part.getJadeDisplayTarget() instanceof StatefulBlockEntity core) return core;
        return found instanceof StatefulBlockEntity machine ? machine : null;
    }

    private static boolean may(ServerPlayer player, StatefulBlockEntity machine, ItemStack tool) {
        return BlockEditPermission.canEdit(player, player.level(), machine.getBlockPos(), null, tool) && machine.maySet(player);
    }

    private static Said refusal(ServerPlayer player, StatefulBlockEntity machine, ItemStack tool) {
        if (!may(player, machine, tool)) return new Said(Component.translatable("message.mio_icif.not_yours").withStyle(ChatFormatting.RED), false);
        if (machine.settingSheet().isEmpty()) return new Said(Component.translatable(K + "none", name(machine)).withStyle(ChatFormatting.GRAY), false);
        return null;
    }

    private static Component name(StatefulBlockEntity machine) { return machine.getBlockState().getBlock().getName(); }

    /** Machines of the same kind round {@code clicked}, itself included, the nearest first; at most {@link #MAX_MACHINES}. */
    static List<StatefulBlockEntity> sameKind(ServerLevel level, StatefulBlockEntity clicked, int blocks) {
        if (blocks == 0) return List.of(clicked);
        BlockPos at = clicked.getBlockPos();
        Block kind = clicked.getBlockState().getBlock();
        List<StatefulBlockEntity> found = new ArrayList<>();
        for (int cx = at.getX() - blocks >> 4; cx <= at.getX() + blocks >> 4; cx++)
            for (int cz = at.getZ() - blocks >> 4; cz <= at.getZ() + blocks >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos p = be.getBlockPos();
                    if (be instanceof StatefulBlockEntity machine && !be.isRemoved() && machine.getBlockState().is(kind) && Math.abs(p.getX() - at.getX()) <= blocks
                        && Math.abs(p.getY() - at.getY()) <= blocks && Math.abs(p.getZ() - at.getZ()) <= blocks) found.add(machine);
                }
            }
        found.sort(Comparator.comparingDouble(m -> m.getBlockPos().distSqr(at)));
        return found.size() > MAX_MACHINES ? found.subList(0, MAX_MACHINES) : found;
    }

    // ---- the card ----

    /** Sneaking use of a card on {@code machine}: {@code take} gets the card with its settings. */
    public static Said copyTo(ServerPlayer player, StatefulBlockEntity machine, ItemStack card, Consumer<SettingsCard> take) {
        Said no = refusal(player, machine, card);
        if (no != null) return no;
        SettingsRecord record = SettingsRecord.of(machine);
        SettingsCard next = SettingsCardItem.read(card).with(record);
        if (next == null) return new Said(Component.translatable(K + "card_full", SettingsCard.MAX_RECORDS).withStyle(ChatFormatting.RED), false);
        take.accept(next);
        return copied(machine, record);
    }

    /** Use of a card on {@code machine}: writes the chosen record; with a reach it first shows the box, the second click writes. */
    public static Said pasteFrom(ServerPlayer player, StatefulBlockEntity machine, ItemStack stack) {
        SettingsCard card = SettingsCardItem.read(stack);
        if (!card.factory() && card.current() == null) return new Said(Component.translatable(K + "card_blank").withStyle(ChatFormatting.GRAY), false);
        Said no = refusal(player, machine, stack);
        if (no != null) return no;
        List<StatefulBlockEntity> targets = sameKind((ServerLevel) player.level(), machine, card.blocks());
        if (card.blocks() > 0) {
            Asked asked = ASKED.get(player);
            long now = player.level().getGameTime();
            if (asked == null || asked.until < now || !asked.pos.equals(machine.getBlockPos()) || !asked.card.equals(card)) {
                ASKED.put(player, new Asked(machine.getBlockPos(), card, now + CONFIRM_TICKS));
                show(player, machine, targets, card.blocks());
                int differ = differing(player, targets, card, stack);
                return differ == 0 ? new Said(Component.translatable(K + "area_same", targets.size(), name(machine)), true)
                    : new Said(Component.translatable(K + "area_ask", differ, targets.size(), name(machine)).withStyle(ChatFormatting.GOLD), true);
            }
            ASKED.remove(player);
        }
        return write(player, targets, card.current(), stack);
    }

    /** How many of {@code targets} the card would change. */
    private static int differing(ServerPlayer player, List<StatefulBlockEntity> targets, SettingsCard card, ItemStack tool) {
        int n = 0;
        for (StatefulBlockEntity target : targets)
            if (may(player, target, tool) && SettingsTransfer.changes(SettingsTransfer.compare(target, wanted(card.current(), target)))) n++;
        return n;
    }

    /** {@code record}, or for null the first settings of {@code target}. */
    private static SettingsRecord wanted(@Nullable SettingsRecord record, StatefulBlockEntity target) {
        return record != null ? record : SettingsRecord.initial(target);
    }

    /** The box and the machines in it, for ten seconds. */
    private static void show(ServerPlayer player, StatefulBlockEntity machine, List<StatefulBlockEntity> targets, int blocks) {
        List<WorkArea> areas = new ArrayList<>();
        areas.add(WorkArea.cube(machine.getBlockPos(), blocks, WorkArea.FIELD).asEnvelope());
        for (StatefulBlockEntity target : targets) if (areas.size() < AreaPreviewPacket.MAX_AREAS) areas.add(WorkArea.cell(target.getBlockPos(), WorkArea.COLLECT));
        if (player.connection != null && player.connection.hasChannel(AreaPreviewPacket.TYPE))
            PacketDistributor.sendToPlayer(player, new AreaPreviewPacket(List.of(new AreaPreviewPacket.Entry(machine.getBlockPos(), areas)), false, CONFIRM_TICKS));
    }

    /** What a card would do to the machine that the player looks at. */
    public record Glance(Component from, List<Outcome> lines, int machines, int differing) {}

    /** Null when the player may not set the machine, or the card holds nothing. */
    public static @Nullable Glance glance(ServerPlayer player, StatefulBlockEntity machine, ItemStack stack) {
        SettingsCard card = SettingsCardItem.read(stack);
        if (!card.factory() && card.current() == null || !may(player, machine, stack)) return null;
        List<StatefulBlockEntity> targets = sameKind((ServerLevel) player.level(), machine, card.blocks());
        return new Glance(card.factory() ? Component.translatable("gui.mio_icif.settings.factory") : card.current().title(),
            SettingsTransfer.compare(machine, wanted(card.current(), machine)), targets.size(), differing(player, targets, card, stack));
    }

    // ---- the keys in a machine window ----

    /** What the keys of a window ask for. */
    public enum Key { COPY, PASTE, UNDO }

    /** Null when the player has no window of a machine open. */
    public static @Nullable Said key(ServerPlayer player, Key key) {
        if (!(player.containerMenu instanceof MachineMenu<?> menu) || !(menu.blockEntity instanceof StatefulBlockEntity machine)
            || !MachineMenuAccess.action(player, menu, machine)) return null;
        if (key == Key.UNDO) return undo(player, machine.getBlockPos());
        Said no = refusal(player, machine, ItemStack.EMPTY);
        if (no != null) return no;
        if (key == Key.COPY) {
            SettingsRecord record = SettingsRecord.of(machine);
            CLIPBOARD.put(player, record);
            return copied(machine, record);
        }
        SettingsRecord record = CLIPBOARD.get(player);
        return record == null ? new Said(Component.translatable(K + "clipboard_empty"), false) : write(player, List.of(machine), record, ItemStack.EMPTY);
    }

    // ---- writing and undo ----

    /** Writes {@code record} (null: the first settings of each machine) and remembers what was there. */
    private static Said write(ServerPlayer player, List<StatefulBlockEntity> targets, @Nullable SettingsRecord record, ItemStack tool) {
        List<Before> before = new ArrayList<>();
        int denied = 0, same = 0, changed = 0, corrected = 0, refused = 0, absent = 0, fits = 0;
        for (StatefulBlockEntity target : targets) {
            if (!may(player, target, tool)) { denied++; continue; }
            SettingsRecord was = SettingsRecord.of(target);
            List<Outcome> outcomes = SettingsTransfer.apply(target, wanted(record, target));
            for (Outcome o : outcomes) switch (o.fate()) {
                case CHANGED -> changed++;
                case CORRECTED -> { changed++; corrected++; }
                case REFUSED -> refused++;
                case ABSENT -> absent++;
                case SAME -> { }
            }
            if (outcomes.stream().anyMatch(o -> o.fate() != Fate.ABSENT)) fits++;
            if (!SettingsTransfer.changes(outcomes)) { same++; continue; }
            before.add(new Before(target.getLevel().dimension(), target.getBlockPos(), differences(was, SettingsRecord.of(target))));
            synced(target);
        }
        if (!before.isEmpty()) remember(player, before);
        Component name = name(targets.getFirst());
        if (fits == 0 && denied == 0) return new Said(Component.translatable(K + "none_fit", name).withStyle(ChatFormatting.GRAY), false);
        MutableComponent text = targets.size() == 1
            ? changed == 0 && refused == 0 && denied == 0 ? Component.translatable(K + "same", name) : Component.translatable(K + "pasted", name, changed)
            : Component.translatable(K + "area_pasted", name, before.size(), same);
        if (corrected > 0) text.append(more("corrected", corrected));
        if (refused > 0) text.append(more("refused", refused));
        if (absent > 0 && targets.size() == 1) text.append(more("absent", absent));
        if (denied > 0) text.append(more("denied", denied));
        boolean clean = corrected + refused + denied == 0;
        return new Said(clean ? text : text.withStyle(ChatFormatting.GOLD), clean);
    }

    private static Component more(String what, int count) { return Component.literal(" · ").append(Component.translatable(K + "more." + what, Quantity.exact(count))); }

    /** The lines of {@code was} that {@code now} no longer has: only these are undone, not what the player set since. */
    private static SettingsRecord differences(SettingsRecord was, SettingsRecord now) {
        List<SettingsRecord.Line> lines = new ArrayList<>();
        for (SettingsRecord.Line line : was.lines())
            if (now.lines().stream().noneMatch(n -> n.key().equals(line.key()) && SettingsTransfer.same(n.value(), line.value()))) lines.add(line);
        return new SettingsRecord("", was.machine(), lines);
    }

    /** The clients near a machine see its new settings too. */
    private static void synced(StatefulBlockEntity machine) {
        machine.setChanged();
        machine.getLevel().sendBlockUpdated(machine.getBlockPos(), machine.getBlockState(), machine.getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void remember(ServerPlayer player, List<Before> step) {
        Deque<List<Before>> steps = UNDO.getOrCreate(player, ArrayDeque::new);
        steps.push(step);
        while (steps.size() > MAX_UNDO) steps.removeLast();
    }

    /** Takes back the last paste. {@code only}: the last one that changed this machine, and only there (the window's key). */
    public static Said undo(ServerPlayer player, @Nullable BlockPos only) {
        Deque<List<Before>> steps = UNDO.get(player);
        List<Before> step = steps == null ? null : steps.stream().filter(s -> only == null || s.stream().anyMatch(b -> b.at(player.level(), only))).findFirst().orElse(null);
        if (step == null) return new Said(Component.translatable(K + "undo_none").withStyle(ChatFormatting.GRAY), false);
        int back = 0, lost = 0;
        List<Before> left = new ArrayList<>();
        Set<ResourceLocation> kinds = new HashSet<>();
        for (Before b : step) {
            if (only != null && !b.at(player.level(), only)) { left.add(b); continue; }
            boolean near = b.level == player.level().dimension() && player.level().isLoaded(b.pos) && player.distanceToSqr(b.pos.getCenter()) <= UNDO_REACH * UNDO_REACH;
            if (!near) { left.add(b); continue; }
            if (player.level().getBlockEntity(b.pos) instanceof StatefulBlockEntity machine
                && BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()).equals(b.settings.machine()) && may(player, machine, ItemStack.EMPTY)) {
                SettingsTransfer.apply(machine, b.settings);
                synced(machine);
                kinds.add(b.settings.machine());
                back++;
            } else lost++;
        }
        if (back == 0 && lost == 0) return new Said(Component.translatable(K + "undo_far", left.size()).withStyle(ChatFormatting.GOLD), false);
        replace(steps, step, left);
        MutableComponent text = kinds.size() == 1 && back == 1 ? Component.translatable(K + "undone", step.stream().filter(b -> kinds.contains(b.settings.machine())).findFirst().orElseThrow().settings.machineName())
            : Component.translatable(K + "undone_many", back);
        if (lost > 0) text.append(more("lost", lost));
        if (!left.isEmpty() && only == null) text.append(more("far", left.size()));
        return new Said(lost > 0 ? text.withStyle(ChatFormatting.GOLD) : text, lost == 0);
    }

    /** {@code left} takes the place of {@code step}; an empty rest goes. */
    private static void replace(Deque<List<Before>> steps, List<Before> step, List<Before> left) {
        List<List<Before>> all = new ArrayList<>(steps);
        steps.clear();
        for (List<Before> s : all) {
            List<Before> now = s == step ? left : s;
            if (!now.isEmpty()) steps.addLast(now);
        }
    }
}
