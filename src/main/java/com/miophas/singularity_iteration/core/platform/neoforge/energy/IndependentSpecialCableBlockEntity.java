// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.core.platform.neoforge.energy;

import com.miophas.singularity_iteration.core.platform.neoforge.CoreSounds;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.core.runtime.energy.GridAlarms;
import com.miophas.singularity_iteration.core.runtime.energy.engine.ProtectionRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.miophas.singularity_iteration.core.api.energy.ICableBlock;
import com.miophas.singularity_iteration.core.prefab.blockentity.StatefulBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Independent special-wire state, based solely on retained public gameplay observations.
 *
 * <p>0.1.10.22 (G5): a special cable can also be a protective cable (a breaker or a fuse) with a
 * {@link ProtectionRelay}. It conducts while the relay is closed and no redstone signal holds it open. The engine
 * feeds it the energy of each delivery through it ({@link #carry}), opens it at once for an overvoltage
 * ({@link #tripForVoltage}) and evaluates it at the end of each tick ({@link #evaluateProtection}); a change of
 * conduction is published at the next tick start like a splitter cable.
 */
public final class IndependentSpecialCableBlockEntity extends StatefulBlockEntity {
    private final boolean detector;
    private final ProtectionRelay relay;
    private boolean active;
    private long samplingOrigin, lastTransfer = Long.MIN_VALUE, lastSample = Long.MIN_VALUE;
    private int restoredAge;

    public IndependentSpecialCableBlockEntity(BlockEntityType<?> type, BlockPos at, BlockState state, boolean detector) {
        super(type, at, state);
        this.detector = detector;
        this.relay = null;
        active = !detector;
    }

    /** 0.1.10.22 (G5): a protective cable (breaker or fuse). */
    public IndependentSpecialCableBlockEntity(BlockEntityType<?> type, BlockPos at, BlockState state, ProtectionRelay.Kind protection) {
        super(type, at, state);
        this.detector = false;
        this.relay = new ProtectionRelay(protection);
        active = true;
    }

    private ServerLevel serverLevel() {
        if (!(level instanceof ServerLevel world) || !world.getServer().isSameThread())
            throw new IllegalStateException("Special cable requires its server thread");
        return world;
    }

    public boolean detector() { return detector; }
    /** 0.1.10.22: true for a breaker or fuse cable. */
    public boolean protective() { return relay != null; }
    /** 0.1.10.22: the relay of a protective cable, or null. Read-only use outside the server thread. */
    public ProtectionRelay relay() { return relay; }
    public boolean conducts() { return detector || active; }
    public boolean conductsNow() {
        return detector || closedBy(serverLevel());
    }

    /** Splitter and breaker: no redstone signal (and a closed relay); fuse: not blown (it ignores redstone). */
    private boolean closedBy(ServerLevel world) {
        if (relay == null) return !world.hasNeighborSignal(worldPosition);
        if (!relay.conducts()) return false;
        return relay.kind() == ProtectionRelay.Kind.FUSE || !world.hasNeighborSignal(worldPosition);
    }
    public int signal() { return detector && active ? 15 : 0; }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) refreshInput();
    }

    public boolean refreshInput() {
        var world = serverLevel();
        return !detector && setActive(closedBy(world));
    }

    public void delivered() { lastTransfer = serverLevel().getGameTime(); }

    /** 0.1.10.22 (G5): energy of one delivery through this protective cable in this tick. */
    public void carry(double energy, double packet) {
        if (relay != null) relay.carry(serverLevel().getGameTime(), energy, packet);
    }

    /** 0.1.10.22 (G5): true when a packet of {@code packet} EU opens this protective cable at once. */
    public boolean voltageExceeded(double packet) {
        if (relay == null) return false;
        refreshLineVoltage();
        return relay.voltageExceeded(packet);
    }

    private long lineVoltageAt = Long.MIN_VALUE;

    /**
     * 0.1.11.34 (cable audit W5): the largest packet of the line this cable sits in, for an automatic rated voltage: the
     * lowest packet limit of the plain cables next to it (special cables do not count; a superconductor has no limit).
     * 0 when no plain cable touches it. Worked out again at most once a second; either side (the screen shows it).
     */
    public long refreshLineVoltage() {
        if (relay == null || level == null) return 0;
        long now = level.getGameTime();
        if (now - lineVoltageAt < 20 && lineVoltageAt != Long.MIN_VALUE) return relay.lineVoltage();
        lineVoltageAt = now;
        long limit = Long.MAX_VALUE;
        for (var side : Direction.values()) {
            var at = worldPosition.relative(side);
            if (!level.isLoaded(at)) continue;
            if (!(level.getBlockState(at).getBlock() instanceof ICableBlock cable)) continue;
            if (level.getBlockEntity(at) instanceof IndependentSpecialCableBlockEntity) continue;
            limit = Math.min(limit, cable.getCableTier().getPowerRating());
        }
        relay.setLineVoltage(limit == Long.MAX_VALUE || limit >= ProtectionRelay.MAX_VOLTAGE ? 0 : limit);
        return relay.lineVoltage();
    }

    /** 0.1.10.22 (G5): opens the cable for an overvoltage. 0.1.11.34: before the engine commits the delivery. */
    public void tripForVoltage() {
        if (relay == null) return;
        var world = serverLevel();
        report(world, relay.tripNow(world.getGameTime(), ProtectionRelay.Cause.OVERVOLTAGE));
    }

    /** 0.1.10.22 (G5): the end of a tick: overload, reclosing, cooling. */
    public void evaluateProtection() {
        if (relay == null) return;
        var world = serverLevel();
        report(world, relay.evaluate(world.getGameTime()));
    }

    /** 0.1.10.22 (G5): settings from the player (server side, checked by the caller). */
    public void configure(long ratedFlow, long ratedVoltage, int delay, boolean autoReclose) {
        if (relay == null) return;
        long flow = relay.ratedFlow(), voltage = relay.ratedVoltage();
        int wait = relay.delay();
        boolean reclose = relay.autoReclose();
        relay.configure(ratedFlow, ratedVoltage, delay, autoReclose);
        if (relay.ratedFlow() == flow && relay.ratedVoltage() == voltage && relay.delay() == wait && relay.autoReclose() == reclose) return;
        setChanged();
        sync();
    }

    /** A protective cable takes the lowest rating of the cables beside it; the others have none. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.words("spec.mio_icif.voltage_rated", Component.translatable(relay != null ? "spec.mio_icif.voltage_rated.neighbours" : "spec.mio_icif.tier.any"), true);
        if (relay != null && relay.kind() == ProtectionRelay.Kind.BREAKER) out.detail("spec.mio_icif.reclose_time", ProtectionRelay.RECLOSE_TICKS, SpecSheet.Unit.TICKS);
        if (!detector && (relay == null || relay.kind() != ProtectionRelay.Kind.FUSE)) out.redstone("opens");
    }

    /** A breaker or a fuse: what its screen sets. The other special cables have no settings. */
    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        if (relay == null) return;
        ProtectionRelay fresh = new ProtectionRelay(relay.kind());
        out.number("setting.mio_icif.protection_flow", relay.ratedFlow(), fresh.ratedFlow(), ProtectionRelay.MIN_FLOW, ProtectionRelay.MAX_FLOW,
            v -> configure(v, relay.ratedVoltage(), relay.delay(), relay.autoReclose()),
            v -> v <= 0 ? Component.translatable("gui.mio_icif.protection.not_set") : Component.literal(String.format(Locale.ROOT, "%,d EU/t", v)));
        out.number("setting.mio_icif.protection_voltage", relay.ratedVoltage(), fresh.ratedVoltage(), ProtectionRelay.VOLTAGE_OFF, ProtectionRelay.MAX_VOLTAGE,
            v -> configure(relay.ratedFlow(), v, relay.delay(), relay.autoReclose()),
            v -> v == ProtectionRelay.VOLTAGE_AUTO ? Component.translatable("setting.mio_icif.protection_voltage.auto")
                : v < 0 ? Component.translatable("gui.mio_icif.protection.voltage_off") : Component.literal(String.format(Locale.ROOT, "%,d EU/p", v)));
        out.number("setting.mio_icif.protection_delay", relay.delay(), fresh.delay(), ProtectionRelay.MIN_DELAY, ProtectionRelay.MAX_DELAY,
            v -> configure(relay.ratedFlow(), relay.ratedVoltage(), (int) v, relay.autoReclose()),
            v -> Component.literal(String.format(Locale.ROOT, "%.2f s", v / 20.0)));
        if (relay.kind() == ProtectionRelay.Kind.BREAKER)
            out.flag("setting.mio_icif.protection_reclose", relay.autoReclose(), fresh.autoReclose(),
                on -> configure(relay.ratedFlow(), relay.ratedVoltage(), relay.delay(), on));
    }

    /** 0.1.10.22 (G5): a player closes the open breaker or restores the blown fuse. True when it changed. */
    public boolean resetProtection() {
        if (relay == null) return false;
        var world = serverLevel();
        var event = relay.reset(world.getGameTime());
        if (event == ProtectionRelay.Event.NONE) return false;
        report(world, event);
        return true;
    }

    private void report(ServerLevel world, ProtectionRelay.Event event) {
        if (event == ProtectionRelay.Event.NONE) return;
        GridAlarms.Type type = switch (event) {
            case TRIP -> GridAlarms.Type.BREAKER_TRIP;
            case RECLOSE -> GridAlarms.Type.BREAKER_RECLOSE;
            case LOCKOUT -> GridAlarms.Type.BREAKER_LOCKOUT;
            case BLOWN -> GridAlarms.Type.FUSE_BLOWN;
            default -> GridAlarms.Type.BREAKER_RESET;
        };
        double value = event == ProtectionRelay.Event.RESET || event == ProtectionRelay.Event.RECLOSE ? 0
            : relay.lastCause() == ProtectionRelay.Cause.OVERVOLTAGE ? relay.lastVoltage() : relay.lastFlow();
        GridAlarms.record(world, type, worldPosition, relay.lastCause().ordinal(), value);
        boolean opened = event == ProtectionRelay.Event.TRIP || event == ProtectionRelay.Event.LOCKOUT || event == ProtectionRelay.Event.BLOWN;
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.5, z = worldPosition.getZ() + 0.5;
        if (opened) {
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 12, 0.2, 0.2, 0.2, 0.15);
            world.playSound(null, worldPosition, event == ProtectionRelay.Event.BLOWN ? SoundEvents.FIRE_EXTINGUISH
                : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.4F);
        } else if (relay.kind() == ProtectionRelay.Kind.FUSE) {
            CoreSounds.playAt(world, worldPosition, "service.fuse");   // 0.1.11.451: a new fuse, by hand or from the terminal
        } else {
            world.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN,
                SoundSource.BLOCKS, 0.6F, 1.6F);
        }
        setChanged();
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    public void sampleDetector() {
        var world = serverLevel();
        long now = world.getGameTime();
        if (!detector || now == lastSample || now <= samplingOrigin || (now - samplingOrigin) % 32 != 0) return;
        lastSample = now;
        // IC2 polls the latest completed flow tick every 32 ticks; it does not
        // latch any pulse occurring anywhere inside the whole polling interval.
        // A START catch-up may already have delivered during the current tick.
        setActive(lastTransfer != Long.MIN_VALUE && lastTransfer >= now - 1);
    }

    private boolean setActive(boolean value) {
        if (active == value) { syncBlockState(); return false; }
        active = value;
        setChanged();
        if (!syncBlockState()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        if (detector) level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        return true;
    }

    private boolean syncBlockState() {
        var state = getBlockState();
        var property = state.getBlock().getStateDefinition().getProperty("active");
        if (property instanceof BooleanProperty flag && state.getValue(flag) != active)
            return level.setBlock(worldPosition, state.setValue(flag, active), 2);
        return false;
    }

    @Override public void setLevel(Level newLevel) {
        if (level != newLevel) {
            samplingOrigin = newLevel.getGameTime() - restoredAge;
            lastTransfer = Long.MIN_VALUE;
            lastSample = Long.MIN_VALUE;
        }
        super.setLevel(newLevel);
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        CompoundTag tag = s.tag();
        if (s.saving()) {
            tag.putBoolean("active", active);
            tag.putInt("scex_poll_age", level == null ? restoredAge : (int)Math.floorMod(level.getGameTime() - samplingOrigin, 32L));
            // The new adapter owns these ordinary public saved fields. Other old-world migration is separate.
            if (detector) tag.putInt("RedstoneLevel", signal());
            if (relay != null) tag.putLongArray("protection", relay.save());
        }
        if (s.loading()) {
            if (tag.contains("active")) active = tag.getBoolean("active");
            restoredAge = Math.floorMod(tag.getInt("scex_poll_age"), 32);
            if (level != null) samplingOrigin = level.getGameTime() - restoredAge;
            lastTransfer = Long.MIN_VALUE;
            lastSample = Long.MIN_VALUE;
            if (relay != null && tag.contains("protection")) relay.load(tag.getLongArray("protection"));
        }
    }

    /**
     * 0.1.10.17 (E-2): the client gets the switch state only; the poll age and the detector level are server data.
     * 0.1.10.22: a protective cable also sends its settings and state (for its settings screen).
     */
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("active", active);
        if (relay != null) tag.putLongArray("protection", relay.save());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
