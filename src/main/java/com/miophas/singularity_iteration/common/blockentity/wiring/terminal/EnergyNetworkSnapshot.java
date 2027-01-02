package com.miophas.singularity_iteration.common.blockentity.wiring.terminal;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import com.miophas.singularity_iteration.common.energy.PowerDiagnosis;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * One second of energy-network telemetry as shown by the terminal: totals, rolling
 * history and the device table. Plain data with a compact wire format (rates in
 * EU/t as doubles, history as fixed-length float arrays).
 *
 * <p>0.1.11.474: on the server it holds every device of the network; {@link #write} sends the {@link #MAX_DEVICES} that say
 * most. What needs all of them (the groups, the verdict, the notes) is worked out before.
 */
public final class EnergyNetworkSnapshot {
    public static final int HISTORY = 112;
    /** The devices that a client gets. */
    public static final int MAX_DEVICES = 256;
    /** 0.1.11.474: the devices that a terminal counts. */
    public static final int MAX_COUNTED = 4096;
    public static final int MAX_GROUPS = 24, MAX_NOTES = 12;

    /** 0.1.10.22: PROTECTION = a breaker or fuse cable. */
    public enum Category { GENERATOR, CONSUMER, STORAGE, TRANSFORMER, PROTECTION }

    /** 0.1.11.277: why each consumer has the power it has, by position ({@link BlockPos#asLong()}). */
    public final Map<Long, PowerDiagnosis.Result> power = new HashMap<>();

    /** One endpoint on the network. Rates are EU/t averaged over the last second. */
    /** {@code rated}: theoretical EU/t of the device (generator nameplate / consumer draw while working). */
    /** {@code subnet}: index into {@link #subnets} (-1 unknown); {@code voltage}: largest EU packet seen in the window. */
    /** 0.1.10.22: {@code priority}: load priority 0 critical, 1 normal, 2 deferrable (-1: none); {@code dispatch}: 0 must-run, 1 dispatchable (-1: none). */
    public record Device(BlockPos pos, String blockId, Category category, double input, double output,
                         long stored, long capacity, boolean switchable, boolean disabled, double rated, int subnet, double voltage,
                         int priority, int dispatch) {
        public Device(BlockPos pos, String blockId, Category category, double input, double output,
                      long stored, long capacity, boolean switchable, boolean disabled, double rated, int subnet, double voltage) {
            this(pos, blockId, category, input, output, stored, capacity, switchable, disabled, rated, subnet, voltage, -1, -1);
        }
        public Device(BlockPos pos, String blockId, Category category, double input, double output,
                      long stored, long capacity, boolean switchable, boolean disabled, double rated) {
            this(pos, blockId, category, input, output, stored, capacity, switchable, disabled, rated, -1, 0);
        }
        public Device(BlockPos pos, String blockId, Category category, double input, double output,
                      long stored, long capacity, boolean switchable, boolean disabled) {
            this(pos, blockId, category, input, output, stored, capacity, switchable, disabled, 0);
        }
        /** What passes it, in the direction that its kind is measured by. */
        public double flow() { return category == Category.GENERATOR ? output : category == Category.CONSUMER ? input : Math.max(input, output); }
    }

    /**
     * 0.1.11.474: all blocks of one kind: how many there are and work, what they give (generators), take (consumers) or send
     * (storage), and what they could.
     */
    public record Group(Category category, String blockId, int count, int working, double flow, double rated) {
        /** What one that works gives or takes now. */
        public double each() { return working <= 0 ? 0 : flow / working; }
    }

    /** One sub-network (cables between transformers) in global mode. Rates in EU/t. */
    public static final class Subnet {
        public int conductors, devices;
        public double generation, generationCapacity, consumption, demand, storageIn, storageOut;
        /** 0.1.11.474: what its cables took, and the highest packet that all of them bear (0: no limit). */
        public double lost, packetLimit;
        /** Cable rating (EU/packet) and the largest packet measured. */
        public long ratedPacket;
        public double measuredPacket;
    }

    /** 0.1.10.22 (G7): a link of the single-line diagram: device {@code device} (a buffer or an open breaker) also touches {@code subnet}. */
    public record Link(int device, int subnet) { }
    /** 0.1.10.22 (G5 / G7): one breaker or fuse: kind (0 breaker, 1 fuse), state, last cause, flow in the last tick, settings, counters. */
    public record Breaker(BlockPos pos, int kind, int state, int cause, double flow, long ratedFlow, long ratedVoltage, int delay,
                          boolean reclose, int recloseIn, int trips, float heat) { }
    /** 0.1.10.22 (G7): one alarm of this network (see {@code GridAlarms}). */
    public record Alarm(long time, int type, BlockPos pos, int detail, double value) { }

    public static final int MAX_LINKS = 512, MAX_BREAKERS = 64, MAX_ALARMS = 40;
    public final List<Link> links = new ArrayList<>();
    public final List<Breaker> breakers = new ArrayList<>();
    public final List<Alarm> alarms = new ArrayList<>();
    /** 0.1.10.22: generation by dispatch class and storage discharge (EU/t), unmet demand of critical loads. */
    public double generationMustRun, generationFuel, criticalDemand, criticalShortfall;
    /** 0.1.10.22: engine time of the windows of this network's sources (microseconds per tick), and its history. */
    public float costMicros;
    public final float[] costHistory = new float[HISTORY];
    /** 0.1.10.22: game time of the snapshot (alarm ages) and the dispatch mode (0 merit, 1 economic, 2 rotation, 3 smart). */
    public long gameTime;
    public int dispatchMode;
    /** 0.1.11.455: false when the mode is the server's; the storage reserve of the smart order in percent. */
    public boolean dispatchChosen;
    public int reserve;
    /** 0.1.11.455: what the generators could send now (EU/t): installed output less what has no sun, wind, fuel or is switched off. */
    public double available;
    /** 0.1.11.455: cable faces that look into chunks which are not loaded, and conductors in chunks that stand still. */
    public int edges, idleConductors;

    /** Global mode: the walk crossed transformers and {@link #subnets} breaks the system down. */
    public boolean global;
    public final List<Subnet> subnets = new ArrayList<>();

    public double generation, consumption, storageIn, storageOut;
    /** Theoretical maximum generation and consumption (sum of nameplates) for the satisfaction meters. */
    public double generationCapacity, demand;
    /** 0.1.11.474: what the cables took of what was sent, and what the machines still wanted (EU/t). */
    public double lost, missing;
    /** 0.1.11.474: every device of the network, also those that were not sent, and those that the diagnosis left out. */
    public int deviceCount, unchecked;
    /** 0.1.11.474: the blocks by kind, the largest flow first. */
    public final List<Group> groups = new ArrayList<>();
    /** 0.1.11.474: limits, risks and advice, the most urgent first. */
    public final List<GridNote> notes = new ArrayList<>();
    /** 0.1.11.474: the last two hours. */
    public final GridHistory hours = new GridHistory();
    /** 0.1.11.474: worked out from all devices before the snapshot is cut; null: {@link GridVerdict#of} works it out. */
    @Nullable GridVerdict verdict;
    public long stored, capacity;
    public int conductors;
    public boolean truncated;
    public final float[] genHistory = new float[HISTORY], useHistory = new float[HISTORY], chargeHistory = new float[HISTORY];
    public final List<Device> devices = new ArrayList<>();

    /** Share of the generators' nameplate actually produced (DSP "generation utilisation"). */
    public float generationRatio() { return generationCapacity <= 0 ? 0 : (float) Math.min(1, generation / generationCapacity); }

    /** Share of the full consumer demand that is being met. */
    public float demandRatio() { return demand <= 0 ? 1F : (float) Math.min(1, consumption / demand); }

    public float chargeFraction() {
        return capacity <= 0 ? 0 : (float) Math.min(1.0, stored / (double) capacity);
    }

    /** 0.1.11.474: the share of what was sent that the cables took. */
    public double lossShare() { return lost <= 0 ? 0 : lost / Math.max(lost, generation + storageOut); }

    /**
     * 0.1.11.474: what the generators could send now beyond what the machines want and the cables take. Below zero: that much
     * comes from the storage, or is missing.
     */
    public double margin() { return Math.max(available, generation) - consumption - missing - lost; }

    /** Adds stores without an overflow. */
    static long sum(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    /** The places in {@link #devices} of the ones to send: everything that a link, a breaker or a reason is about, then the largest flows. */
    private int[] picks() {
        int n = devices.size();
        int[] all = new int[n];
        for (int i = 0; i < n; i++) all[i] = i;
        if (n <= MAX_DEVICES) return all;
        boolean[] linked = new boolean[n];
        for (var link : links) if (link.device() >= 0 && link.device() < n) linked[link.device()] = true;
        double[] weight = new double[n];
        for (int i = 0; i < n; i++) {
            Device d = devices.get(i);
            var reason = power.get(d.pos().asLong());
            weight[i] = d.category() == Category.PROTECTION || linked[i] ? 3 : reason != null && reason.missing() ? 2 : d.disabled() ? 1 : 0;
        }
        var order = new ArrayList<Integer>(n);
        for (int i : all) order.add(i);
        order.sort((a, b) -> weight[a] != weight[b] ? Double.compare(weight[b], weight[a]) : Double.compare(devices.get(b).flow(), devices.get(a).flow()));
        return order.subList(0, MAX_DEVICES).stream().mapToInt(Integer::intValue).sorted().toArray();
    }

    public void write(FriendlyByteBuf buf) {
        int[] picks = picks();
        if (picks.length < this.devices.size()) { part(picks).write(buf); return; }
        buf.writeDouble(generation); buf.writeDouble(consumption); buf.writeDouble(storageIn); buf.writeDouble(storageOut);
        buf.writeVarLong(stored); buf.writeVarLong(capacity);
        buf.writeVarInt(conductors); buf.writeBoolean(truncated);
        buf.writeDouble(generationCapacity); buf.writeDouble(demand);
        for (int i = 0; i < HISTORY; i++) { buf.writeFloat(genHistory[i]); buf.writeFloat(useHistory[i]); buf.writeFloat(chargeHistory[i]); }
        int n = Math.min(devices.size(), MAX_DEVICES);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            Device d = devices.get(i);
            buf.writeBlockPos(d.pos());
            buf.writeUtf(d.blockId(), 160);
            buf.writeByte(d.category().ordinal() | (d.switchable() ? 0x10 : 0) | (d.disabled() ? 0x20 : 0));
            buf.writeDouble(d.input()); buf.writeDouble(d.output());
            buf.writeVarLong(Math.max(0, d.stored())); buf.writeVarLong(Math.max(0, d.capacity()));
            buf.writeDouble(d.rated());
            buf.writeVarInt(d.subnet() + 1);
            buf.writeDouble(d.voltage());
        }
        buf.writeBoolean(global);
        int m = Math.min(subnets.size(), 64);
        buf.writeVarInt(m);
        for (int i = 0; i < m; i++) {
            Subnet sn = subnets.get(i);
            buf.writeVarInt(sn.conductors); buf.writeVarInt(sn.devices);
            buf.writeDouble(sn.generation); buf.writeDouble(sn.generationCapacity); buf.writeDouble(sn.consumption); buf.writeDouble(sn.demand);
            buf.writeDouble(sn.storageIn); buf.writeDouble(sn.storageOut); buf.writeDouble(sn.lost); buf.writeDouble(sn.packetLimit);
            buf.writeVarLong(Math.max(0, sn.ratedPacket)); buf.writeDouble(sn.measuredPacket);
        }
        // 0.1.10.22
        for (int i = 0; i < n; i++) { Device d = devices.get(i); buf.writeByte(d.priority() + 1); buf.writeByte(d.dispatch() + 1); }
        int links = Math.min(this.links.size(), MAX_LINKS);
        buf.writeVarInt(links);
        for (int i = 0; i < links; i++) { buf.writeVarInt(this.links.get(i).device()); buf.writeVarInt(this.links.get(i).subnet()); }
        int breakers = Math.min(this.breakers.size(), MAX_BREAKERS);
        buf.writeVarInt(breakers);
        for (int i = 0; i < breakers; i++) {
            Breaker b = this.breakers.get(i);
            buf.writeBlockPos(b.pos()); buf.writeByte(b.kind()); buf.writeByte(b.state()); buf.writeByte(b.cause()); buf.writeDouble(b.flow());
            buf.writeVarLong(b.ratedFlow()); buf.writeVarLong(b.ratedVoltage()); buf.writeVarInt(b.delay()); buf.writeBoolean(b.reclose());
            buf.writeVarInt(b.recloseIn()); buf.writeVarInt(b.trips()); buf.writeFloat(b.heat());
        }
        int alarms = Math.min(this.alarms.size(), MAX_ALARMS);
        buf.writeVarInt(alarms);
        for (int i = 0; i < alarms; i++) {
            Alarm a = this.alarms.get(i);
            buf.writeVarLong(a.time()); buf.writeByte(a.type()); buf.writeBlockPos(a.pos()); buf.writeVarInt(a.detail()); buf.writeDouble(a.value());
        }
        buf.writeDouble(generationMustRun); buf.writeDouble(generationFuel); buf.writeDouble(criticalDemand); buf.writeDouble(criticalShortfall);
        buf.writeFloat(costMicros);
        for (int i = 0; i < HISTORY; i++) buf.writeFloat(costHistory[i]);
        buf.writeVarLong(gameTime); buf.writeByte(dispatchMode); buf.writeBoolean(dispatchChosen); buf.writeByte(reserve); buf.writeDouble(available);
        buf.writeVarInt(edges); buf.writeVarInt(idleConductors);
        int reasons = Math.min(power.size(), MAX_DEVICES);
        buf.writeVarInt(reasons);
        int written = 0;
        for (var e : power.entrySet()) {
            if (written++ >= reasons) break;
            buf.writeLong(e.getKey());
            PowerDiagnosis.Result.CODEC.encode(buf, e.getValue());
        }
        // 0.1.11.474
        buf.writeDouble(lost); buf.writeDouble(missing); buf.writeVarInt(deviceCount); buf.writeVarInt(unchecked);
        int groups = Math.min(this.groups.size(), MAX_GROUPS);
        buf.writeVarInt(groups);
        for (int i = 0; i < groups; i++) {
            Group group = this.groups.get(i);
            buf.writeByte(group.category().ordinal()); buf.writeUtf(group.blockId(), 160); buf.writeVarInt(group.count()); buf.writeVarInt(group.working());
            buf.writeDouble(group.flow()); buf.writeDouble(group.rated());
        }
        int notes = Math.min(this.notes.size(), MAX_NOTES);
        buf.writeVarInt(notes);
        for (int i = 0; i < notes; i++) this.notes.get(i).write(buf);
        buf.writeVarInt(hours.count);
        for (int i = GridHistory.POINTS - hours.count; i < GridHistory.POINTS; i++) {
            buf.writeFloat(hours.generation[i]); buf.writeFloat(hours.consumption[i]); buf.writeFloat(hours.charge[i]);
        }
        GridVerdict.of(this).write(buf);
    }

    /** The same snapshot with the devices at {@code picks} alone. */
    private EnergyNetworkSnapshot part(int[] picks) {
        var s = new EnergyNetworkSnapshot();
        s.generation = generation; s.consumption = consumption; s.storageIn = storageIn; s.storageOut = storageOut;
        s.stored = stored; s.capacity = capacity; s.conductors = conductors; s.truncated = truncated;
        s.generationCapacity = generationCapacity; s.demand = demand; s.global = global;
        s.generationMustRun = generationMustRun; s.generationFuel = generationFuel; s.criticalDemand = criticalDemand; s.criticalShortfall = criticalShortfall;
        s.costMicros = costMicros; s.gameTime = gameTime; s.dispatchMode = dispatchMode; s.dispatchChosen = dispatchChosen; s.reserve = reserve;
        s.available = available; s.edges = edges; s.idleConductors = idleConductors;
        s.lost = lost; s.missing = missing; s.deviceCount = deviceCount; s.unchecked = unchecked;
        System.arraycopy(genHistory, 0, s.genHistory, 0, HISTORY); System.arraycopy(useHistory, 0, s.useHistory, 0, HISTORY);
        System.arraycopy(chargeHistory, 0, s.chargeHistory, 0, HISTORY); System.arraycopy(costHistory, 0, s.costHistory, 0, HISTORY);
        hours.copyTo(s.hours);
        s.subnets.addAll(subnets); s.breakers.addAll(breakers); s.alarms.addAll(alarms); s.groups.addAll(groups); s.notes.addAll(notes);
        s.verdict = GridVerdict.of(this);
        var moved = new HashMap<Integer, Integer>();
        for (int i : picks) {
            moved.put(i, s.devices.size());
            Device d = devices.get(i);
            s.devices.add(d);
            var reason = power.get(d.pos().asLong());
            if (reason != null) s.power.put(d.pos().asLong(), reason);
        }
        for (var link : links) if (moved.containsKey(link.device())) s.links.add(new Link(moved.get(link.device()), link.subnet()));
        return s;
    }

    public static EnergyNetworkSnapshot read(FriendlyByteBuf buf) {
        EnergyNetworkSnapshot s = new EnergyNetworkSnapshot();
        s.generation = buf.readDouble(); s.consumption = buf.readDouble(); s.storageIn = buf.readDouble(); s.storageOut = buf.readDouble();
        s.stored = buf.readVarLong(); s.capacity = buf.readVarLong();
        s.conductors = buf.readVarInt(); s.truncated = buf.readBoolean();
        s.generationCapacity = buf.readDouble(); s.demand = buf.readDouble();
        for (int i = 0; i < HISTORY; i++) { s.genHistory[i] = buf.readFloat(); s.useHistory[i] = buf.readFloat(); s.chargeHistory[i] = buf.readFloat(); }
        int n = buf.readVarInt();
        if (n < 0 || n > MAX_DEVICES) throw new IllegalArgumentException("Bad device count " + n);
        Category[] cats = Category.values();
        for (int i = 0; i < n; i++) {
            BlockPos pos = buf.readBlockPos();
            String id = buf.readUtf(160);
            int flags = buf.readUnsignedByte();
            double in = buf.readDouble(), out = buf.readDouble();
            long stored = buf.readVarLong(), cap = buf.readVarLong();
            double rated = buf.readDouble();
            int subnet = buf.readVarInt() - 1;
            double voltage = buf.readDouble();
            s.devices.add(new Device(pos, id, cats[Math.min(flags & 0x0F, cats.length - 1)], in, out, stored, cap,
                (flags & 0x10) != 0, (flags & 0x20) != 0, rated, subnet, voltage));
        }
        s.global = buf.readBoolean();
        int m = buf.readVarInt();
        if (m < 0 || m > 64) throw new IllegalArgumentException("Bad subnet count " + m);
        for (int i = 0; i < m; i++) {
            Subnet sn = new Subnet();
            sn.conductors = buf.readVarInt(); sn.devices = buf.readVarInt();
            sn.generation = buf.readDouble(); sn.generationCapacity = buf.readDouble(); sn.consumption = buf.readDouble(); sn.demand = buf.readDouble();
            sn.storageIn = buf.readDouble(); sn.storageOut = buf.readDouble(); sn.lost = buf.readDouble(); sn.packetLimit = buf.readDouble();
            sn.ratedPacket = buf.readVarLong(); sn.measuredPacket = buf.readDouble();
            s.subnets.add(sn);
        }
        // 0.1.10.22
        for (int i = 0; i < n; i++) {
            int priority = buf.readUnsignedByte() - 1, dispatch = buf.readUnsignedByte() - 1;
            Device d = s.devices.get(i);
            s.devices.set(i, new Device(d.pos(), d.blockId(), d.category(), d.input(), d.output(), d.stored(), d.capacity(), d.switchable(),
                d.disabled(), d.rated(), d.subnet(), d.voltage(), Math.max(-1, Math.min(2, priority)), Math.max(-1, Math.min(1, dispatch))));
        }
        int links = buf.readVarInt();
        if (links < 0 || links > MAX_LINKS) throw new IllegalArgumentException("Bad link count " + links);
        for (int i = 0; i < links; i++) s.links.add(new Link(buf.readVarInt(), buf.readVarInt()));
        int breakers = buf.readVarInt();
        if (breakers < 0 || breakers > MAX_BREAKERS) throw new IllegalArgumentException("Bad breaker count " + breakers);
        for (int i = 0; i < breakers; i++) {
            BlockPos pos = buf.readBlockPos();
            int kind = buf.readUnsignedByte(), state = buf.readUnsignedByte(), cause = buf.readUnsignedByte();
            double flow = buf.readDouble();
            long ratedFlow = buf.readVarLong(), ratedVoltage = buf.readVarLong();
            int delay = buf.readVarInt();
            boolean reclose = buf.readBoolean();
            int recloseIn = buf.readVarInt(), trips = buf.readVarInt();
            float heat = buf.readFloat();
            s.breakers.add(new Breaker(pos, kind, state, cause, flow, ratedFlow, ratedVoltage, delay, reclose, recloseIn, trips, heat));
        }
        int alarms = buf.readVarInt();
        if (alarms < 0 || alarms > MAX_ALARMS) throw new IllegalArgumentException("Bad alarm count " + alarms);
        for (int i = 0; i < alarms; i++) s.alarms.add(new Alarm(buf.readVarLong(), buf.readUnsignedByte(), buf.readBlockPos(), buf.readVarInt(), buf.readDouble()));
        s.generationMustRun = buf.readDouble(); s.generationFuel = buf.readDouble(); s.criticalDemand = buf.readDouble(); s.criticalShortfall = buf.readDouble();
        s.costMicros = buf.readFloat();
        for (int i = 0; i < HISTORY; i++) s.costHistory[i] = buf.readFloat();
        s.gameTime = buf.readVarLong(); s.dispatchMode = buf.readUnsignedByte();
        s.dispatchChosen = buf.readBoolean(); s.reserve = buf.readUnsignedByte(); s.available = buf.readDouble();
        s.edges = buf.readVarInt(); s.idleConductors = buf.readVarInt();
        int reasons = buf.readVarInt();
        if (reasons < 0 || reasons > MAX_DEVICES) throw new IllegalArgumentException("Bad reason count " + reasons);
        for (int i = 0; i < reasons; i++) {
            long at = buf.readLong();
            s.power.put(at, PowerDiagnosis.Result.CODEC.decode(buf));
        }
        // 0.1.11.474
        s.lost = buf.readDouble(); s.missing = buf.readDouble(); s.deviceCount = buf.readVarInt(); s.unchecked = buf.readVarInt();
        int groups = buf.readVarInt();
        if (groups < 0 || groups > MAX_GROUPS) throw new IllegalArgumentException("Bad group count " + groups);
        for (int i = 0; i < groups; i++)
            s.groups.add(new Group(cats[Math.min(buf.readUnsignedByte(), cats.length - 1)], buf.readUtf(160), buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble()));
        int notes = buf.readVarInt();
        if (notes < 0 || notes > MAX_NOTES) throw new IllegalArgumentException("Bad note count " + notes);
        for (int i = 0; i < notes; i++) s.notes.add(GridNote.read(buf));
        int hours = buf.readVarInt();
        if (hours < 0 || hours > GridHistory.POINTS) throw new IllegalArgumentException("Bad history length " + hours);
        s.hours.count = hours;
        for (int i = GridHistory.POINTS - hours; i < GridHistory.POINTS; i++) {
            s.hours.generation[i] = buf.readFloat(); s.hours.consumption[i] = buf.readFloat(); s.hours.charge[i] = buf.readFloat();
        }
        s.verdict = GridVerdict.read(buf);
        return s;
    }
}
