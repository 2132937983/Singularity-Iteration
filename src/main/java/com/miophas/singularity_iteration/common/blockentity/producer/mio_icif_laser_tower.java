package com.miophas.singularity_iteration.common.blockentity.producer;

import com.miophas.singularity_iteration.core.api.energy.grid.LoadPriority;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import com.miophas.singularity_iteration.common.settings.ListSettings;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import java.util.Locale;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.block.producer.mio_icif_block_laser_tower;
import com.miophas.singularity_iteration.common.blockentity.producer.tower.LaserTowerStats;
import com.miophas.singularity_iteration.common.blockentity.producer.tower.TargetFilter;
import com.miophas.singularity_iteration.common.event.mio_icif_DamageTypes;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.common.menu.producer.LaserTowerMenu;
import com.miophas.singularity_iteration.common.network.LaserTowerBeamPacket;
import com.miophas.singularity_iteration.core.api.energy.storage.CableTier;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractProcessingMachineBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.miophas.singularity_iteration.common.area.WorkArea;
import com.miophas.singularity_iteration.common.machine.VolleyPlan;
import com.miophas.singularity_iteration.common.area.WorkAreaProvider;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import com.miophas.singularity_iteration.core.runtime.upgrade.MachineUpgradeStats;
import java.util.Arrays;

/**
 * The turrets: the rail gun ({@code laser_defense_tower}) and the star array ({@code sky_patrol_laser_tower}), paid per target in EU.
 *
 * <p>Combat cycle: when targets appear the tower <i>locks on</i> (it opens, lock-on and
 * charge sounds) and fires {@link #CHARGE_TICKS} later; while targets
 * remain it fires a volley every {@link Spec#volleyInterval()} ticks at up to
 * {@link Spec#maxTargets()} targets in line of sight, nearest first; when none are
 * left it returns to idle. Each hit costs {@link Spec#energyPerTarget()}, committed
 * only if the hit lands; the volley stops when the buffer runs dry.
 *
 * <p>0.1.11.461: the rail gun has one barrel. It fires the shots of a volley one after another within about a quarter of a second, in one
 * sweep ({@link VolleyPlan}); the array has ten crystals and hits all its targets at once, as before. What a volley costs, what it does
 * and how often a target is hit did not change.
 *
 * <p>0.1.11.462: every overclocker counts. A new target is hit at the next volley, the same one every 10 ticks at most, and what the
 * volleys gain beyond that makes the hit heavier ({@link #damagePerHit()}), so one target takes 1/0.7 of the damage per overclocker.
 *
 * <p>Targets come from the {@link TargetFilter} (blacklist: hostiles except listed;
 * whitelist: only listed mobs/players) inside a box of &plusmn;horizontal (X/Z) and
 * &plusmn;vertical (Y) blocks. {@link LaserTowerStats} keeps totals for the GUI.
 *
 * <p>Network cost: one small packet per state change, volley (rail gun: per tick of it with a shot) and aim to players tracking
 * the chunk; what moves and shines is client side. A redstone signal switches
 * the tower off (the redstone-inverter upgrade flips it).
 */
@SuppressWarnings("null")
public class mio_icif_laser_tower extends AbstractProcessingMachineBlockEntity implements WorkAreaProvider {

    /** Tower tuning. Ranges in blocks, energy in EU, intervals in ticks. */
    public record Spec(String id, long capacity, long maxReceive, CableTier tier, int maxTargets,
                       long energyPerTarget, float damage, int volleyInterval,
                       int defaultHorizontal, int defaultVertical, int maxHorizontal, int maxVertical,
                       int beamStyle) { }

    /** The Sky Patrol star array: Tier 3 (HV), 500 000 EU, up to 10 targets, 1 600 EU each. */
    public static final Spec SKY_PATROL = new Spec("sky_patrol_laser_tower", 500_000L, 512L, CableTier.HV,
        10, 1_600L, 20.0F, 15, 32, 32, 64, 64, LaserTowerBeamPacket.STYLE_SKY);
    /** The rail gun: half of the star array. Tier 2 (MV), up to 5 targets, 800 EU each. */
    public static final Spec GROUND = new Spec("laser_defense_tower", 250_000L, 128L, CableTier.MV,
        5, 800L, 10.0F, 15, 16, 16, 32, 32, LaserTowerBeamPacket.STYLE_GROUND);

    /** Delay between lock-on and the first volley (turret slew + charge-up). */
    public static final int CHARGE_TICKS = 10;
    private static final int MAX_HIT_SOUNDS = 3;
    /** Below this interval (ticks) a tower does not tell anew whom it will take next: the targets of the last volley say it well enough. */
    private static final int SLOW_ENOUGH_TO_AIM = 8;

    /** Battery first so saves from before the upgrade bay keep their battery in slot 0. */
    private static final SlotLayout LAYOUT = SlotLayout.builder().battery().upgrade(4).build();
    public static final int BATTERY_SLOT = 0;
    public static final int UPGRADE_SLOT_START = 1;
    public static final int UPGRADE_SLOT_COUNT = 4;
    /** Overclockers beyond this count are ignored (keeps the EU cost and fire rate bounded). */
    public static final int MAX_EFFECTIVE_OVERCLOCKERS = 4;
    /** Fastest volley interval reachable with overclockers, in ticks. */
    public static final int MIN_VOLLEY_INTERVAL = 4;

    private final Spec spec;
    private final TargetFilter filter = new TargetFilter();
    private final LaserTowerStats stats = new LaserTowerStats();
    private int configVersion;
    private int horizontalRange;
    private int verticalRange;
    private int cooldown;
    private int lastVolley;       // targets hit by the latest volley (GUI read-out)
    private boolean engaged;      // locked on / firing (client turret tracks targets)
    private boolean firing;
    /** 0.1.11.461: the volley that is being fired: its targets in their order, who is next, ticks since the first shot, hits so far. Not
     *  saved: a tower that is loaded anew begins with its next volley, and nobody has paid for the shots that were left. */
    private List<Shot> volley = List.of();
    private int next, volleyAge, volleyHits;
    /** When the volley began (game time), and whether the players were told whom the next one will take. */
    private long began;
    private boolean aimed;
    /** The last hit on each of its targets, by entity id. */
    private final Map<Integer, Hit> struck = new HashMap<>();

    public mio_icif_laser_tower(BlockEntityType<?> type, BlockPos pos, BlockState state, Spec spec) {
        super(pos, state, type, spec.capacity(), spec.maxReceive(), 0L, 100, LAYOUT, spec.energyPerTarget(), spec.tier());
        this.spec = spec;
        this.horizontalRange = spec.defaultHorizontal();
        this.verticalRange = spec.defaultVertical();
    }

    public Spec spec() { return spec; }
    public int lastVolley() { return lastVolley; }
    /** 0 idle, 1 engaged, 2 no power, 3 redstone off. */
    public int state() { return !canWorkRedstone() ? 3 : !canWork() ? 2 : engaged ? 1 : 0; }

    /** It pays for each target of a volley. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        out.without("spec.mio_icif.use", "spec.mio_icif.time", "spec.mio_icif.per_operation");
        out.main("spec.mio_icif.per_target", spec.energyPerTarget(), SpecSheet.Unit.EU);
        out.main("spec.mio_icif.damage", spec.damage(), SpecSheet.Unit.COUNT);
        out.main("spec.mio_icif.targets", spec.maxTargets(), SpecSheet.Unit.COUNT, SpecSheet.Sense.UP_TO);
        out.words("spec.mio_icif.range", Component.translatable("spec.mio_icif.range.adjustable", spec.maxHorizontal(), spec.maxVertical()), true);
        out.detail("spec.mio_icif.interval", spec.volleyInterval(), SpecSheet.Unit.TICKS);
    }

    @Override
    protected void settings(SettingSheet out) {
        super.settings(out);
        out.number("setting.mio_icif.tower_range", horizontalRange, spec.defaultHorizontal(), 1, spec.maxHorizontal(),
            v -> setRange((int) v, verticalRange), v -> Component.literal("±" + v));
        out.number("setting.mio_icif.tower_range_vertical", verticalRange, spec.defaultVertical(), 1, spec.maxVertical(),
            v -> setRange(horizontalRange, (int) v), v -> Component.literal("±" + v));
        out.choice("setting.mio_icif.tower_filter_mode", filter.mode().ordinal(), TargetFilter.Mode.BLACKLIST.ordinal(), TargetFilter.Mode.values().length,
            i -> setFilterMode(TargetFilter.Mode.values()[i]),
            i -> Component.translatable("gui.mio_icif.laser_tower.mode." + TargetFilter.Mode.values()[i].name().toLowerCase(Locale.ROOT)));
        ListTag targets = new ListTag();
        for (String entry : filter.entries()) targets.add(StringTag.valueOf(entry));
        out.data("setting.mio_icif.tower_targets", targets, new ListTag(), saved -> {
            if (saved instanceof ListTag list) setTargetEntries(list.stream().limit(TargetFilter.MAX_ENTRIES).map(Tag::getAsString).toList());
        }, saved -> ListSettings.list(((ListTag) saved).stream().map(entry -> TargetFilter.name(entry.getAsString())).toList()));
    }

    /** The same conditions as {@link #state()}. */
    @Override
    protected void explain(List<MachineProblem> out) {
        super.explain(out);
        out.removeIf(p -> p.cause() == MachineProblem.Cause.NO_POWER);
        if (!canWork()) out.add(MachineProblem.of(MachineProblem.Cause.NO_POWER)
            .amount(getEnergyStorage().getAmount(), energyPerTarget(), MachineProblem.Unit.EU));
        if (state() != 0) return;
        if (filter.mode() == TargetFilter.Mode.WHITELIST && filter.entries().isEmpty())
            out.add(MachineProblem.of(MachineProblem.Cause.SETTING).about(Explain.about("target_list")));
        else out.add(MachineProblem.of(MachineProblem.Cause.NO_TARGET));
    }

    public int horizontalRange() { return horizontalRange; }
    public int verticalRange() { return verticalRange; }
    public TargetFilter filter() { return filter; }
    public LaserTowerStats stats() { return stats; }
    /** Changes whenever stats or the target list change; lets menus resend lazily. */
    public long syncVersion() { return ((long) configVersion << 32) | (stats.version() & 0xFFFFFFFFL); }

    /** Clamped range change, used by the menu buttons. */
    public void adjustRange(int horizontalDelta, int verticalDelta) { setRange(horizontalRange + horizontalDelta, verticalRange + verticalDelta); }

    /** A range beyond what this tower reaches becomes the nearest one that it does. */
    public void setRange(int horizontal, int vertical) {
        int across = Math.clamp(horizontal, 1, spec.maxHorizontal()), up = Math.clamp(vertical, 1, spec.maxVertical());
        if (across == horizontalRange && up == verticalRange) return;
        horizontalRange = across;
        verticalRange = up;
        setChanged();
    }

    public boolean addTargetEntry(String entry) {
        boolean ok = filter.add(entry);
        if (ok) configChanged();
        return ok;
    }

    public boolean removeTargetEntry(int index) {
        boolean ok = filter.remove(index);
        if (ok) configChanged();
        return ok;
    }

    /** Makes {@code entries} the whole target list. */
    public void setTargetEntries(List<String> entries) {
        if (filter.setEntries(entries)) configChanged();
    }

    public void toggleFilterMode() { setFilterMode(filter.mode() == TargetFilter.Mode.BLACKLIST ? TargetFilter.Mode.WHITELIST : TargetFilter.Mode.BLACKLIST); }

    public void setFilterMode(TargetFilter.Mode mode) {
        if (filter.mode() == mode) return;
        filter.setMode(mode);
        configChanged();
    }

    public void resetStats() {
        stats.reset();
        setChanged();
    }

    private void configChanged() {
        configVersion++;
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.mio_icif." + spec.id());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new LaserTowerMenu(containerId, playerInventory, this);
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (slot == BATTERY_SLOT) return isBattery(stack);
        if (slot >= UPGRADE_SLOT_START && slot < UPGRADE_SLOT_START + UPGRADE_SLOT_COUNT) return isTowerUpgrade(stack);
        return false;
    }

    @Override
    public boolean acceptsUpgrade(int slot, ItemStack stack) {
        return isTowerUpgrade(stack);
    }

    /** Upgrades that mean something to a tower: overclocker, transformer (HV), energy storage, redstone inverter. */
    public static boolean isTowerUpgrade(ItemStack stack) {
        String type = MioIcifAPI.instance().getItemAPI().getUpgradeType(stack);
        return type != null && switch (type) {
            case "overclocker", "transformer", "energy_storage", "redstone_inverter" -> true;
            default -> false;
        };
    }

    /** Overclockers in the bay, capped at {@link #MAX_EFFECTIVE_OVERCLOCKERS}. */
    public int effectiveOverclockers() {
        recalculateUpgradeStats();
        return Math.min(MAX_EFFECTIVE_OVERCLOCKERS, getUpgradeStats().getOverclockerCount());
    }

    /** EU per target: x1.5 per overclocker, as in the machines. */
    public long energyPerTarget() {
        double factor = Math.pow(MachineUpgradeStats.OVERCLOCKER_ENERGY_MULTIPLIER,
            effectiveOverclockers());
        return Math.max(1L, (long) Math.ceil(spec.energyPerTarget() * factor - 1e-6));
    }

    /** Ticks between volleys: IC2 overclocker rule, x0.7 per overclocker. */
    public int volleyInterval() {
        double factor = Math.pow(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER,
            effectiveOverclockers());
        return Math.max(MIN_VOLLEY_INTERVAL, (int) Math.round(spec.volleyInterval() * factor));
    }

    /**
     * 0.1.11.462: damage of one hit. A body takes the same damage only every 10 ticks, so beyond that an overclocker that only made the
     * volleys faster did nothing against the same target; now what is left over goes into the hit.
     */
    public int damagePerHit() {
        return VolleyPlan.damage(spec.damage(), spec.volleyInterval(), volleyInterval(), Math.pow(MachineUpgradeStats.OVERCLOCKER_SPEED_MULTIPLIER, -effectiveOverclockers()));
    }

    @Override
    protected int[] getSlotsForDirection(Direction side) {
        return new int[]{BATTERY_SLOT};
    }

    @Override
    protected boolean canWork() {
        return getEnergyStorage().getAmount() >= energyPerTarget();
    }

    @Override
    protected void doWork() {
        // Volleys are driven by tick(); the processing-progress system is unused.
    }

    @Override
    protected void tickProduction() {
        // No recipe progress: keep the base class from toggling work state.
    }

    public static void tick(Level level, BlockPos pos, BlockState state, mio_icif_laser_tower tower) {
        if (!(level instanceof ServerLevel server)) return;
        AbstractProcessingMachineBlockEntity.tick(level, pos, state, tower);

        boolean armed = tower.canWorkRedstone() && tower.canWork();
        if (state.getValue(mio_icif_block_laser_tower.ACTIVE) != armed) {
            level.setBlock(pos, state.setValue(mio_icif_block_laser_tower.ACTIVE, armed), 3);
        }
        if (!armed) {
            if (!tower.volley.isEmpty()) tower.lastVolley = tower.volleyHits;
            tower.volley = List.of();
            tower.disengage(server, pos);
            return;
        }
        if (!tower.volley.isEmpty()) {
            tower.volleyAge++;
            tower.shoot(server, pos);
        }
        if (tower.cooldown > 0 && --tower.cooldown > 0) {
            tower.aim(server, pos);
            return;
        }
        tower.engage(server, pos);
    }

    private void engage(ServerLevel level, BlockPos pos) {
        if (firing || isRemoved() || level.getBlockEntity(pos) != this) return;
        List<LivingEntity> targets = selectTargets(level);
        if (targets.isEmpty()) {
            disengage(level, pos);
            cooldown = Math.max(1, volleyInterval() / 2);   // idle rescan
            return;
        }
        if (!engaged) {
            // Lock-on: turret slews and charges, the first volley follows CHARGE_TICKS later.
            engaged = aimed = true;
            cooldown = CHARGE_TICKS;
            inOrder(targets);
            broadcast(level, pos, LaserTowerBeamPacket.KIND_LOCK, 0, 0, ids(targets));
            Vec3 m = muzzle();
            level.playSound(null, m.x, m.y, m.z, mio_icif_sounds.TOWER_LOCK.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            level.playSound(null, m.x, m.y, m.z, mio_icif_sounds.TOWER_CHARGE.get(), SoundSource.BLOCKS, 0.7F,
                spec.beamStyle() == LaserTowerBeamPacket.STYLE_SKY ? 0.9F : 1.15F);
            return;
        }
        cooldown = volleyInterval();
        long now = level.getGameTime();
        struck.values().removeIf(hit -> now - hit.volley > 4L * VolleyPlan.IMMUNE);
        List<Shot> shots = plan(targets, now);
        if (shots.isEmpty()) {      // all of them were hit a moment ago and cannot be hit yet: it aims at them, and fires as soon as the first can be
            tellAim(level, pos, targets);
            cooldown = (int) Math.max(1, targets.stream().mapToLong(e -> struck.get(e.getId()).volley).min().orElse(now) + VolleyPlan.IMMUNE - now);
            return;
        }
        volley = shots;
        began = now;
        aimed = false;
        next = volleyAge = volleyHits = 0;
        shoot(level, pos);
    }

    /** One barrel sweeps over the targets; ten crystals take them as they come. */
    private void inOrder(List<LivingEntity> targets) {
        Vec3 m = muzzle();
        if (oneBarrel()) VolleyPlan.sweep(targets, e -> Math.atan2(e.getX() - m.x, e.getZ() - m.z));
    }

    /** One shot of a volley: at whom, and how many ticks after the volley began. */
    private record Shot(LivingEntity target, int due) { }

    /** A hit: when its volley began, and how many ticks later it was. */
    private record Hit(long volley, int offset) { }

    /** The shots of the volley that begins at {@code start}. The array fires them all at once. */
    private List<Shot> plan(List<LivingEntity> targets, long start) {
        inOrder(targets);
        int interval = volleyInterval();
        List<LivingEntity> open = targets.stream().filter(e -> !struck.containsKey(e.getId()) || start - struck.get(e.getId()).volley >= VolleyPlan.IMMUNE).toList();
        if (!oneBarrel()) return open.stream().map(e -> new Shot(e, 0)).toList();
        List<Shot> shots = new ArrayList<>(open.size());
        for (LivingEntity e : open) {
            int tick = VolleyPlan.tickOf(shots.size(), open.size(), interval);
            Hit hit = struck.get(e.getId());
            shots.add(new Shot(e, hit == null ? tick : VolleyPlan.due(tick, start - hit.volley, hit.offset, interval)));
        }
        shots.sort(Comparator.comparingInt(Shot::due));
        return shots;
    }

    /** True for the rail gun: its shots come one after another. */
    public boolean oneBarrel() { return spec.beamStyle() == LaserTowerBeamPacket.STYLE_GROUND; }

    /** Half way to the next volley the players near it are told whom it will take, so that one sees it aim. Nobody near: nobody looks. */
    private void aim(ServerLevel level, BlockPos pos) {
        int interval = volleyInterval();
        if (!engaged || aimed || !volley.isEmpty() || interval < SLOW_ENOUGH_TO_AIM || cooldown > Math.round(interval * 0.6F)) return;
        aimed = true;
        if (level.getChunkSource().chunkMap.getPlayers(new ChunkPos(pos), false).isEmpty()) return;
        List<LivingEntity> targets = selectTargets(level);
        if (!targets.isEmpty()) broadcast(level, pos, LaserTowerBeamPacket.KIND_AIM, 0, 0, plan(targets, level.getGameTime() + cooldown).stream().mapToInt(s -> s.target.getId()).toArray());
    }

    /** The same between two volleys that come so fast that the targets sit one of them out. */
    private void tellAim(ServerLevel level, BlockPos pos, List<LivingEntity> targets) {
        if (aimed) return;
        aimed = true;
        broadcast(level, pos, LaserTowerBeamPacket.KIND_AIM, 0, 0, ids(targets));
    }

    private void disengage(ServerLevel level, BlockPos pos) {
        if (!engaged) return;
        engaged = false;
        broadcast(level, pos, LaserTowerBeamPacket.KIND_IDLE, 0, 0, new int[0]);
    }

    /** Fires the shots of the volley that are due: all of them for the array, one or two for the rail gun. */
    private void shoot(ServerLevel level, BlockPos pos) {
        DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
            .getHolderOrThrow(mio_icif_DamageTypes.LASER_TOWER), muzzle());
        List<Shot> targets = volley;
        int interval = volleyInterval(), hits = 0, kills = 0;
        int[] hitIds = new int[targets.size() - next];
        long cost = energyPerTarget();
        int damage = damagePerHit();
        long now = level.getGameTime();
        firing = true;
        try {
            while (next < targets.size() && targets.get(next).due <= volleyAge) {
                LivingEntity target = targets.get(next).target;
                if (next > 0 && oneBarrel() && !(target.isAlive() && target.level() == level && hasLineOfSight(level, muzzle(), aimPoint(target)))) {
                    next++;      // gone since the volley began: that shot is not fired and costs nothing
                    continue;
                }
                var payment = reserveEnergy(cost);
                if (payment == null) {   // buffer exhausted: end the volley
                    next = targets.size();
                    break;
                }
                next++;
                try {
                    float before = target.getHealth() + target.getAbsorptionAmount();
                    boolean accepted;
                    try {
                        accepted = target.hurt(source, damage);
                    } catch (RuntimeException | Error failure) {
                        payment.commit();    // the effect may have partly applied; never refund it
                        throw failure;
                    }
                    if (accepted) {
                        payment.commit();
                        struck.put(target.getId(), new Hit(began, volleyAge));
                        boolean dead = target.isDeadOrDying() || !target.isAlive();
                        if (dead) kills |= 1 << hits;
                        hitIds[hits++] = target.getId();
                        float dealt = Math.max(0.0F, before - Math.max(0.0F, target.getHealth() + target.getAbsorptionAmount()));
                        stats.recordHit(target, dealt, dead, cost, now);
                    }
                } finally {
                    if (payment.isPending()) payment.cancel();
                }
            }
        } finally {
            firing = false;
            if (next >= targets.size()) volley = List.of();
        }
        boolean opened = volleyHits == 0 && hits > 0;
        volleyHits += hits;
        if (volley.isEmpty()) lastVolley = volleyHits;
        if (hits == 0) return;
        if (opened) stats.recordVolley();
        setChanged();
        int[] fired = Arrays.copyOf(hitIds, hits);
        broadcast(level, pos, LaserTowerBeamPacket.KIND_FIRE, volleyHits - hits, kills, fired);
        sound(level, interval, volleyHits - hits, fired);
    }

    /** One report for a volley of the array; one for each shot of the rail gun, every other one when it hardly stops firing. */
    private void sound(ServerLevel level, int interval, int shot, int[] fired) {
        Vec3 m = muzzle();
        if (!oneBarrel() || interval >= SLOW_ENOUGH_TO_AIM || shot % 2 == 0)
            level.playSound(null, m.x, m.y, m.z, mio_icif_sounds.TOWER_FIRE.get(), SoundSource.BLOCKS, oneBarrel() && shot > 0 ? 0.65F : 1.0F,
                (oneBarrel() ? 1.1F + 0.03F * shot : 0.85F) + level.random.nextFloat() * 0.1F);
        for (int i = 0; i < fired.length && shot + i < MAX_HIT_SOUNDS; i++) {
            var t = level.getEntity(fired[i]);
            if (t != null) level.playSound(null, t.getX(), t.getY(0.5), t.getZ(), mio_icif_sounds.TOWER_HIT.get(),
                SoundSource.BLOCKS, 0.6F, 0.9F + level.random.nextFloat() * 0.3F);
        }
    }

    private void broadcast(ServerLevel level, BlockPos pos, int kind, int shot, int kills, int[] targetIds) {
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos),
            new LaserTowerBeamPacket(pos, spec.beamStyle(), kind, VolleyPlan.pace(volleyInterval()), shot, kills, targetIds));
    }

    private static int[] ids(List<LivingEntity> list) { return list.stream().mapToInt(LivingEntity::getId).toArray(); }

    /** Turret pivot in world space (the beam origin used for line-of-sight checks). */
    public Vec3 muzzle() {
        BlockPos pos = getBlockPos();
        double pivotY = spec.beamStyle() == LaserTowerBeamPacket.STYLE_SKY ? 13.5 / 16.0 : 12.25 / 16.0;
        return new Vec3(pos.getX() + 0.5, pos.getY() + pivotY, pos.getZ() + 0.5);
    }

    /** The scanned box: &plusmn;horizontal on X/Z and &plusmn;vertical on Y around the tower. */
    public AABB scanBox() {
        Vec3 c = Vec3.atCenterOf(getBlockPos());
        return new AABB(c.x - horizontalRange, c.y - verticalRange, c.z - horizontalRange,
            c.x + horizontalRange, c.y + verticalRange, c.z + horizontalRange);
    }

    /** Nearest-first permitted targets in the box with line of sight, at most maxTargets. */
    private List<LivingEntity> selectTargets(ServerLevel level) {
        Vec3 origin = muzzle();
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, scanBox(),
            e -> e.isAlive() && !e.isInvulnerable() && !e.isSpectator() && filter.allows(e));
        if (candidates.isEmpty()) return candidates;
        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
        List<LivingEntity> chosen = new ArrayList<>(Math.min(candidates.size(), spec.maxTargets()));
        for (LivingEntity e : candidates) {
            if (chosen.size() >= spec.maxTargets()) break;
            if (hasLineOfSight(level, origin, aimPoint(e))) chosen.add(e);
        }
        return chosen;
    }

    public static Vec3 aimPoint(LivingEntity entity) {
        return entity.position().add(0, entity.getBbHeight() * 0.6, 0);
    }

    private static boolean hasLineOfSight(ServerLevel level, Vec3 origin, Vec3 aim) {
        Vec3 direction = aim.subtract(origin);
        double length = direction.length();
        if (length < 1.0E-3) return true;
        // Start just outside the tower's own head so it never blocks itself.
        Vec3 start = origin.add(direction.scale(0.8 / length));
        HitResult hit = level.clip(new ClipContext(start, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
            CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS;
    }

    @Override
    protected void state(StateIO s) {
        super.state(s);
        cooldown = Math.max(0, s.io("TowerCooldown", cooldown, StateIO.PLACE));
        horizontalRange = Math.clamp(s.io("TowerRangeH", horizontalRange), 1, spec.maxHorizontal());
        verticalRange = Math.clamp(s.io("TowerRangeV", verticalRange), 1, spec.maxVertical());
        s.part("TowerFilter", filter::save, saved -> { filter.load(saved); configVersion++; });
        s.part("TowerStats", stats::save, stats::load);
    }

    @Override
    public List<WorkArea> workAreas() {
        AABB box = scanBox();
        return List.of(new WorkArea(new AABB(Math.floor(box.minX), Math.floor(box.minY), Math.floor(box.minZ),
            Math.ceil(box.maxX), Math.ceil(box.maxY), Math.ceil(box.maxZ)), WorkArea.DEFENCE, WorkArea.PRIMARY));
    }

    /** 0.1.11.475: A tower without power defends nothing. */
    @Override protected LoadPriority naturalPriority() { return LoadPriority.CRITICAL; }
}
