package com.miophas.singularity_iteration.common.machine.solar;

import com.miophas.singularity_iteration.common.menu.generator.SolarPanelMenu;
import com.miophas.singularity_iteration.core.prefab.state.StateIO;
import com.miophas.singularity_iteration.common.energy.SolarPhysics;
import com.miophas.singularity_iteration.common.energy.SolarProfile;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractGeneratorBlockEntity;
import com.miophas.singularity_iteration.core.prefab.inventory.SlotLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.common.energy.Recorder;
import com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy;
import com.miophas.singularity_iteration.core.runtime.TickMarks;
import com.miophas.singularity_iteration.core.runtime.energy.CustomEUEnergyStorage;
import com.miophas.singularity_iteration.core.runtime.energy.IndependentSiEnergy;
import com.miophas.singularity_iteration.core.runtime.energy.SolarItemCharging;
import com.miophas.singularity_iteration.core.runtime.energy.engine.EnergyAmount;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.miophas.singularity_iteration.common.machine.Explain;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem;
import com.miophas.singularity_iteration.core.api.machine.SpecSheet;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Cause;
import com.miophas.singularity_iteration.core.api.machine.MachineProblem.Unit;

/**
 * Every solar panel. 0.1.11.14: one implementation for the basic solar generator, the four advanced solar panels and the
 * three METS generators (they were three code paths, each with an old-grid and an independent-network branch, and they
 * disagreed on night, rain and shade). Their numbers are the {@link SolarPanel} table (0.1.11.414).
 *
 * <p>The output follows {@link SolarPhysics}: the sun's elevation and the air mass, cloud cover from the weather, shade
 * (straight up open: everything; under cover with sky light around: the diffuse part), the cell temperature from the
 * biome, and inverter clipping at 700 W/m². A panel with a night core (the hybrid panels; the METS generators' night
 * share) gives its core output at night while it sees the sky. It is written through the framework's sink, so both energy
 * modes behave alike.
 *
 * <p>For the screen (a pyranometer record) it keeps today's irradiance and output in 96 points (every 250 ticks).
 */
@SuppressWarnings("null")
public class SolarPanelBlockEntity extends AbstractGeneratorBlockEntity {

    /** The environment is read every second; the record keeps a point every 250 ticks (96 a day). */
    public static final int REFRESH = 20, SAMPLE = 250, SAMPLES = 24000 / SAMPLE;
    /** Shade states for the screen. */
    public static final int OPEN = 0, DIFFUSE = 1, DARK = 2, NO_SKY = 3;
    /** 0.1.11.267: the array map, north up: {@link #MAP_INTS} ints of cells, four bits each, {@link #CELL_DARK} to {@link #CELL_FULL}, 0 none. */
    public static final int MAP_W = 16, MAP_H = 5, MAP_INTS = MAP_W * MAP_H / 8;
    /** Map cells: making nothing, under half its rating, under full, and full. */
    public static final int CELL_DARK = 1, CELL_LOW = 2, CELL_HIGH = 3, CELL_FULL = 4;

    private final SolarPanel panel;

    // the environment (server)
    private int refreshIn;
    private double irradiance, clearSky, cloud = 1, cellTemp = 25, derate = 1, elevation;
    private int exposure = DARK;
    private boolean coreActive;
    /** 0.1.11.102: the night output factor of the weather (1 clear). */
    private double nightSky = 1;
    private double output;
    private boolean isGenerating;
    // today's record
    private long recordDay = Long.MIN_VALUE;
    private final byte[] recordG = new byte[SAMPLES], recordOut = new byte[SAMPLES];
    private int recordIndex = -1;
    private double sumG, sumOut;
    private int sumCount;
    private double today;
    /** 0.1.11.154: the grid this panel is in (server; rebuilt when it is invalid). */
    SolarGrid grid;
    /** 0.1.11.155: the panel's own capacity; in a grid its storage takes the grid's (the sum of its panels'). */
    private final long baseCapacity;
    /** 0.1.11.155: for the grid: what the panel held after the last balance and what it made since (EU). */
    double gridAfter, gridMade;

    public SolarPanelBlockEntity(SolarPanel panel, BlockPos pos, BlockState state) {
        // the basic panel keeps the independent network's 2 EU buffer (its fractional output is taken every tick)
        this(panel, panel == SolarPanel.BASIC && IndependentSiEnergy.controls(state) ? 2L : panel.capacity, pos, state);
    }

    private SolarPanelBlockEntity(SolarPanel panel, long capacity, BlockPos pos, BlockState state) {
        super(pos, state, panel.type.get(),
              panel.slots == 1 ? SlotLayout.builder().battery().build() : SlotLayout.builder().extra(panel.slots).build(),
              panel.dayPower, capacity, 0, panel.maxExtract(), panel.voltage);
        this.panel = panel;
        this.baseCapacity = capacity;
        setAsPowerSource(panel.maxExtract());
    }

    // Cached biome properties (refreshed periodically instead of every 20 ticks via 3D Voronoi lookup).
    private boolean biomeCached;
    private boolean cachedPrecipitation;
    private float cachedBiomeTemp;
    private int biomeRefreshIn;

    // ---- the environment ---------------------------------------------------------------------------------------------

    /** Reads the sun, the weather, the shade and the temperature, and sets the output for the next second. */
    protected void sense(Level level) {
        long dayTime = level.getDayTime();
        BlockPos up = worldPosition.above();
        int skyLight = 0;
        if (!level.dimensionType().hasSkyLight()) exposure = NO_SKY;
        else if (level.canSeeSky(up)) exposure = OPEN;
        else exposure = (skyLight = level.getBrightness(LightLayer.SKY, up)) > 0 ? DIFFUSE : DARK;
        if (!biomeCached || biomeRefreshIn-- <= 0) {
            var biome = level.getBiome(worldPosition).value();
            cachedPrecipitation = biome.hasPrecipitation();
            cachedBiomeTemp = biome.getBaseTemperature();
            biomeCached = true;
            biomeRefreshIn = 30; // 30 * REFRESH (20t) = 600 ticks
        }
        boolean precipitation = cachedPrecipitation;
        float rain = precipitation ? level.getRainLevel(1) : 0, thunder = precipitation ? level.getThunderLevel(1) : 0;
        Reading r = evaluate(panel.profile, panel.dayPower, panel.corePower, dayTime, exposure, skyLight, precipitation, precipitation && level.isRaining(),
            rain, thunder, cachedBiomeTemp);
        elevation = r.elevation();
        clearSky = r.clearSky();
        cloud = r.cloud();
        irradiance = r.irradiance();
        cellTemp = r.cellTemperature();
        derate = r.derate();
        nightSky = r.nightSky();
        coreActive = r.coreActive();
        output = r.output() * outputScale();
    }

    /** 0.1.11.105: one reading of the sky (the output before the configured multiplier). */
    public record Reading(double elevation, double clearSky, double cloud, double irradiance, double cellTemperature, double derate,
                          double nightSky, boolean coreActive, double output) {}

    /**
     * 0.1.11.105: the panel's output for a time and a sky, without a world (the panels and the balance tests use it).
     *
     * @param exposure       {@link #OPEN}, {@link #DIFFUSE}, {@link #DARK} or {@link #NO_SKY}
     * @param skyLight       sky light above a covered panel (0..15)
     * @param precipitation  the biome has rain (deserts have none)
     * @param raining        it rains there now (the air is 4 K cooler)
     * @param rain           rain level (0..1), 0 without precipitation
     * @param thunder        thunder level (0..1), 0 without precipitation
     */
    public static Reading evaluate(SolarProfile profile, int dayPower, int corePower, long dayTime, int exposure, int skyLight,
                                   boolean precipitation, boolean raining, float rain, float thunder, float biomeTemperature) {
        double elevation = SolarPhysics.elevation(dayTime);
        double clearSky = SolarPhysics.clearSky(elevation);
        double cloud = precipitation ? profile.weather(SolarPhysics.cloudIndex(rain, thunder)) : 1;
        double shade = switch (exposure) {
            case OPEN -> profile.shade(true, 15);
            case DIFFUSE -> profile.shade(false, skyLight);
            default -> 0;
        };
        double irradiance = clearSky * cloud * shade;
        double cellTemp = profile.cellTemperature(SolarPhysics.ambient(biomeTemperature, raining), irradiance);
        double derate = profile.derate(cellTemp);
        boolean coreActive = corePower > 0 && elevation <= 0 && exposure == OPEN;
        double pv = dayPower * profile.output(irradiance, derate);
        double nightSky = profile.night(rain, thunder);
        double core = coreActive ? corePower * nightSky : 0;
        return new Reading(elevation, clearSky, cloud, irradiance, cellTemp, derate, nightSky, coreActive, Math.max(pv, core));
    }

    // ---- tick --------------------------------------------------------------------------------------------------------

    public static void tick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity be) {
        if (level.isClientSide()) return;
        // 0.1.11.154: grid-tie, the group's storage spread over its panels once a tick
        if (be.grid == null || !be.grid.valid()) SolarGrid.build(be);
        be.grid.balance(level.getGameTime());
        // the output allowance a tick follows the packets: the packet size times the grid's packets
        long extract = be.panel.voltage.powerRating * be.getPacketCount();
        if (be.energyStorage.getMaxExtract() != extract) be.energyStorage.setMaxExtract(extract);
        boolean wasGenerating = be.isGenerating;
        be.chargeItems();
        be.ejectHiddenSlots();
        if (be.refreshIn-- <= 0) {
            boolean first = !be.biomeCached;
            be.sense(level);
            be.refreshIn = first ? Math.floorMod(pos.hashCode(), REFRESH) : REFRESH - 1;
        }
        boolean pooled = be.grid.size() > 1;
        // the basic panel's 2 EU buffer; in a grid it holds the grid's pool (0.1.11.155)
        if (be.panel == SolarPanel.BASIC && !pooled && be.output > 0
                && be.energyStorage.scexExactAmount().compareTo(EnergyAmount.of(2)) > 0)
            be.energyStorage.setEnergy(2);
        // 0.1.11.155: a panel in a grid stops when the grid is full
        boolean full = pooled ? be.grid.full() : be.energyStorage.getAmount() >= be.energyStorage.getCapacity();
        double made = be.output > 0 && !full ? be.produce(be.output) : 0;
        if (made > 0) {
            be.gridMade += made;
            if (pooled) be.grid.produced(made);
        }
        be.isGenerating = made > 0;
        be.record(level.getDayTime(), made);
        // 0.1.11.299: on at once, off after LIT_OFF_DELAY ticks without making power. A grid that was full by a hair (a
        // steady load below its output) switched the panel at its edge every tick or two, each a block update.
        boolean dimNow = false;
        if (be.isGenerating) be.darkTicks = 0;
        else if (be.darkTicks < LIT_OFF_DELAY) dimNow = ++be.darkTicks == LIT_OFF_DELAY;
        boolean lit = be.isGenerating || be.darkTicks < LIT_OFF_DELAY;
        if (wasGenerating != be.isGenerating || dimNow) {
            BlockState now = level.getBlockState(pos);
            if (now.hasProperty(be.panel.lamp) && now.getValue(be.panel.lamp) != lit) level.setBlock(pos, now.setValue(be.panel.lamp, lit), 3);
        }
        TickMarks.saved(be);
    }

    /** 0.1.11.299: ticks a panel stays lit after it stopped making power. */
    static final int LIT_OFF_DELAY = 20;
    private int darkTicks = LIT_OFF_DELAY;

    /** One point of today's record every 250 ticks (the mean irradiance and output); a new day starts a clean sheet. */
    private void record(long dayTime, double made) {
        long day = Math.floorDiv(dayTime, 24000L);
        if (day != recordDay) {
            Arrays.fill(recordG, (byte) 0);
            Arrays.fill(recordOut, (byte) 0);
            recordDay = day;
            recordIndex = -1;
            sumG = sumOut = 0;
            sumCount = 0;
            today = 0;
        }
        today += made;
        sumG += irradiance;
        sumOut += panel.dayPower > 0 ? made / (panel.dayPower * Math.max(1e-9, outputScale())) : 0;
        sumCount++;
        int index = (int) (Math.floorMod(dayTime, 24000L) / SAMPLE);
        if (index != recordIndex) {
            if (recordIndex >= 0 && sumCount > 0) {
                recordG[recordIndex] = ink(sumG / sumCount / 1016.0);
                recordOut[recordIndex] = ink(sumOut / sumCount);
            }
            recordIndex = index;
            sumG = sumOut = 0;
            sumCount = 0;
        }
    }

    /** 0 is no record; 1..255 is 0..1. */
    private static byte ink(double v) {
        return (byte) (1 + (int) Math.round(Math.max(0, Math.min(1, v)) * 254));
    }

    // ---- items ---------------------------------------------------------------------------------------------------------

    @Override
    protected void chargeItems() {
        if (SolarItemCharging.charge(itemHandler, panel.chargeSlots, energyStorage, getItemAPI())) setChanged();
    }

    /** Items left in hidden slots (the METS generators' old discharge slot) are dropped so nothing is lost. */
    private void ejectHiddenSlots() {
        if (level == null) return;
        for (int i = panel.chargeSlots; i < itemHandler.getSlots(); i++) {
            ItemStack stack = itemHandler.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            itemHandler.setStackInSlot(i, ItemStack.EMPTY);
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, stack);
            setChanged();
        }
    }

    @Override
    public int getFuelBurnTime(ItemStack fuel) { return 0; }

    @Override
    public int[] getSlotsForFace(Direction side) {
        int[] slots = new int[panel.chargeSlots];
        for (int i = 0; i < panel.chargeSlots; i++) slots[i] = i;
        return slots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot >= 0 && slot < panel.chargeSlots && isBattery(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= 0 && slot < panel.chargeSlots;
    }

    // ---- state -------------------------------------------------------------------------------------------------------

    @Override
    public boolean isBurning() { return isGenerating; }

    @Override
    public boolean isGenerating() { return isGenerating; }

    /** EU/t now (the configured multiplier included). */
    @Override
    public long getPowerOutput() { return Math.round(output); }

    public SolarPanel panel() { return panel; }
    public int getDayPower() { return panel.dayPower; }
    public SolarProfile getProfile() { return panel.profile; }
    /** The number of its voltage: 1 LV to 5 IV. */
    public int getTier() { return panel.voltage.getTier() + 1; }

    /**
     * 0.1.11.100: a profile may send several packets of its tier a tick (the network reads this). 0.1.11.154: a panel in a
     * grid sends the packets of the whole grid (at most {@link com.miophas.singularity_iteration.core.api.energy.EnergyPacketPolicy#MAX_PACKETS_PER_ROUND}).
     */
    @Override
    public int getPacketCount() {
        SolarGrid g = grid;
        return g == null ? panel.profile.packets() : g.packets(panel.profile.packets(), EnergyPacketPolicy.MAX_PACKETS_PER_ROUND);
    }

    /** 0.1.11.154: the storage the grid spreads energy over. */
    CustomEUEnergyStorage gridStorage() { return energyStorage; }

    /** 0.1.11.155: the panel's own capacity (alone). */
    long baseCapacity() { return baseCapacity; }

    /** 0.1.11.155: joins a grid: the storage takes {@code capacity} (the grid's, or its own alone); nothing drawn yet. */
    void joinGrid(long capacity) {
        if (energyStorage.getCapacity() != capacity) energyStorage.setCapacity(capacity);
        gridAfter = energyStorage.scexExactAmount().toDouble();
        gridMade = 0;
    }

    /** 0.1.11.154: the panels of this panel's grid (1 alone). */
    public int getGridSize() { SolarGrid g = grid; return g != null && g.valid() ? g.size() : 1; }
    public @Nullable SolarGrid getGrid() { return grid; }

    // ---- grid-tie lifecycle (0.1.11.154) -----------------------------------------------------------------------------

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) regrid(getBlockState());
    }

    @Override
    public void setRemoved() {
        if (grid != null) grid.invalidate();
        super.setRemoved();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        if (level == null || level.isClientSide || old.getBlock() == state.getBlock() && facing(old) == facing(state)) return;
        regrid(old);
        regrid(state);
    }

    private static Direction facing(BlockState state) {
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
            ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
    }

    /** This panel's grid and those of the neighbours it ties to in {@code state} are looked for again on their next tick. */
    private void regrid(BlockState state) {
        if (grid != null) grid.invalidate();
        grid = null;
        for (Direction side : SolarFootprint.gridSides(state)) {
            BlockPos next = worldPosition.relative(side);
            if (level.isLoaded(next) && level.getBlockEntity(next) instanceof SolarPanelBlockEntity other && other.grid != null) other.grid.invalidate();
        }
    }
    public int getCorePower() { return panel.corePower; }
    public int getChargeSlots() { return panel.chargeSlots; }
    public double getIrradiance() { return irradiance; }
    public double getOutput() { return output; }
    public int getExposure() { return exposure; }
    public double getClearSky() { return clearSky; }
    public double getCloud() { return cloud; }
    public double getCellTemperature() { return cellTemp; }
    public double getDerate() { return derate; }
    public double getElevation() { return elevation; }
    public double getNightSky() { return nightSky; }
    /** EU made today. */
    public double getToday() { return today; }
    /** The night core works. */
    public boolean isCoreActive() { return coreActive; }
    /** Light and output through the day, see {@link com.miophas.singularity_iteration.common.energy.Recorder#pack}. */
    public int[] dayRecord() { return Recorder.pack(recordG, recordOut); }

    /** 0.1.11.267: what this panel makes now and its rating, EU/t. */
    public double ratedNow() { return panel.dayPower * outputScale(); }

    /** 0.1.11.267: what the panels of its grid make now together (its own alone), EU/t. */
    public double gridOutput() {
        SolarGrid g = grid;
        if (g == null || !g.valid() || g.size() < 2) return output;
        double sum = 0;
        for (var p : g.panels()) sum += p.output;
        return sum;
    }

    /** What the panels of its grid store and can store together. */
    public long gridStored() { SolarGrid g = grid; return g != null && g.valid() && g.size() > 1 ? g.stored() : energyStorage.getAmount(); }
    public long gridCapacity() { SolarGrid g = grid; return g != null && g.valid() && g.size() > 1 ? g.capacity() : energyStorage.getCapacity(); }

    private long mapAt = Long.MIN_VALUE;
    private final int[] mapInts = new int[1 + MAP_INTS];

    /** This panel's cell (x + MAP_W z) and the array map, worked out at most once a tick: the whole grid when it fits, else the cells round this panel. */
    public int[] map() {
        long now = level == null ? 0 : level.getGameTime();
        if (now == mapAt) return mapInts;
        mapAt = now;
        Arrays.fill(mapInts, 0);
        SolarGrid g = grid;
        List<SolarPanelBlockEntity> all = g != null && g.valid() ? g.panels() : List.of(this);
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (var p : all) {
            minX = Math.min(minX, p.worldPosition.getX()); maxX = Math.max(maxX, p.worldPosition.getX());
            minZ = Math.min(minZ, p.worldPosition.getZ()); maxZ = Math.max(maxZ, p.worldPosition.getZ());
        }
        int ox = maxX - minX < MAP_W ? minX : worldPosition.getX() - MAP_W / 2 + 1;
        int oz = maxZ - minZ < MAP_H ? minZ : worldPosition.getZ() - MAP_H / 2;
        mapInts[0] = (worldPosition.getX() - ox) + MAP_W * (worldPosition.getZ() - oz);
        for (var p : all) {
            int cx = p.worldPosition.getX() - ox, cz = p.worldPosition.getZ() - oz;
            if (cx < 0 || cz < 0 || cx >= MAP_W || cz >= MAP_H) continue;
            double rated = p.ratedNow(), share = rated > 0 ? p.output / rated : 0;
            int cell = p.output <= 0 ? CELL_DARK : share < 0.5 ? CELL_LOW : share < 0.95 ? CELL_HIGH : CELL_FULL;
            int idx = cx + MAP_W * cz;
            mapInts[1 + idx / 8] |= cell << (4 * (idx % 8));
        }
        return mapInts;
    }

    // ---- save ----------------------------------------------------------------------------------------------------------

    @Override
    protected void state(StateIO s) {
        super.state(s);
        isGenerating = s.io("IsGenerating", isGenerating, StateIO.SYNC, StateIO.READING);
        recordDay = s.io("SolarDay", recordDay, StateIO.READING);
        today = s.io("SolarToday", today, StateIO.READING);
        s.bytes("SolarRecordG", recordG, StateIO.READING);
        s.bytes("SolarRecordOut", recordOut, StateIO.READING);
        if (s.loading()) {
            biomeCached = false;
            refreshIn = 0;   // read the world on the first tick, never a saved value
        }
    }

    @Override
    public Component getDisplayName() {
        // 0.1.11.14: the block's own name (the advanced panels showed "Solar Generator")
        return getBlockState().getBlock().getName();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SolarPanelMenu(panel.menu.get(), containerId, playerInventory, this, panel.chargeSlots);
    }

    // ---- 0.1.11.446: why it makes nothing, or less than the open sky gives -------------------------------------------

    /** The rated output needs this much light on the panel. */
    @Override
    protected void specs(SpecSheet out) {
        super.specs(out);
        if (panel.corePower > 0) out.main("spec.mio_icif.output_night", Math.round(panel.corePower * outputScale()), SpecSheet.Unit.EU_PER_TICK, SpecSheet.Sense.UP_TO);
        out.detail("spec.mio_icif.full_sun", panel.profile.clip(), SpecSheet.Unit.WATTS_PER_SQUARE_METRE, SpecSheet.Sense.FROM);
    }

    @Override
    protected void explainSource(List<MachineProblem> out) {
        if (!biomeCached || outputScale() == 0) return;   // no reading yet; off by the output multiplier
        // a panel in a grid stops when the grid is full; its own storage may still have room then
        SolarGrid g = grid;
        if (g != null && g.valid() && g.size() > 1 && g.full() && out.stream().noneMatch(p -> p.cause() == Cause.STORE_FULL))
            out.add(MachineProblem.of(Cause.STORE_FULL).amount(gridStored(), gridCapacity(), Unit.EU));
        if (output <= 0) out.add(noLight());
        else if (exposure == DIFFUSE && isGenerating && clearSky * cloud > 0)
            out.add(MachineProblem.of(Cause.DERATED).about(Component.translatable("gui.mio_icif.solar.shade.diffuse")).amount(irradiance / (clearSky * cloud), 1, Unit.PERCENT));
    }

    /** Why the last reading of the sky gave no output. */
    private MachineProblem noLight() {
        MachineProblem place = MachineProblem.of(Cause.PLACE), sky = MachineProblem.of(Cause.WEATHER);
        if (exposure == NO_SKY) return place.about(Component.translatable("gui.mio_icif.solar.shade.no_sky"));
        if (exposure == DARK) return place.about(Component.translatable("gui.mio_icif.solar.shade.dark"));
        if (elevation <= 0) {
            // the night core works only under the open sky
            return panel.corePower > 0 && exposure != OPEN ? place.about(Component.translatable("gui.mio_icif.solar_distiller.status.covered"))
                : sky.about(Component.translatable("gui.mio_icif.solar.state.night"));
        }
        if (exposure == DIFFUSE && panel.profile.shade(false, 15) <= 0) return place.about(Component.translatable("gui.mio_icif.solar.shade.diffuse_none"));
        boolean clouds = cloud < 1 && panel.profile.output(clearSky * panel.profile.shade(exposure == OPEN, 15), derate) > 0;
        return sky.about(Explain.about(clouds ? "clouds" : "low_sun"));
    }
}
