// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.model.Emitter;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kind;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import com.miophas.singularity_iteration.common.client.acoustics.model.Plant;
import com.miophas.singularity_iteration.common.client.machine.MachineRunState;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_soundproof_earmuffs;
import com.miophas.singularity_iteration.common.machine.ClientRunState;
import com.miophas.singularity_iteration.common.machine.MachineVitalsPacket;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.api.machine.MachineVitals;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.slf4j.Logger;

/**
 * 0.1.11.448: the machine acoustics in the game. It looks at the machines around the player, hands what the server says about
 * them to the {@link Plant}, has the building searched ({@link Listening}) and plays the result ({@link Output}).
 *
 * <p>Off, muted or without a sound device nothing of it runs; {@code MachineSoundManager} plays the simple loops instead when
 * only this system is switched off or cannot work here.
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class Acoustics {
    private Acoustics() {}

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SCAN = 10, CHUNKS = 3, RESTED = 30;
    /** Seconds between two searches of the building while the player walks or builds. */
    private static final double SEARCH = 0.12;

    private static Kinds kinds = new Kinds();
    /** Everything that lives as long as a level is played with this system on. */
    private static Session session;
    /** Whether the sound library of the game has a context; written by its thread too. */
    private static volatile boolean engine;
    private static volatile Output output;
    private static volatile int failures;
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();
    static { ClientState.onReload(REPORTED::clear); }

    private static final class Session {
        final ClientLevel level;
        final Surroundings world = new Surroundings();
        final Listening listening = new Listening(world.materials.palette);
        final Recordings recordings = new Recordings(kinds.loops());
        final Plant plant = new Plant(recordings);
        final Mixer mixer = new Mixer();
        final Reference2ObjectOpenHashMap<Block, Kind> byBlock = new Reference2ObjectOpenHashMap<>();
        /** Machines within reach that stand still, and since which tick. */
        Long2IntOpenHashMap still = new Long2IntOpenHashMap();
        /** The server tells what machines do. False with an older server: then the lamps and block states have to do. */
        final boolean told;
        int ticks, version = -1;
        long cell = Long.MIN_VALUE, used, last = System.nanoTime(), searched;
        boolean screen, first = true;
        double quiet, tickMillis;

        Session(ClientLevel level) {
            this.level = level;
            var connection = Minecraft.getInstance().getConnection();
            told = connection != null && connection.hasChannel(MachineVitalsPacket.TYPE);
            plant.captions = Acoustics::caption;
        }

        void end() {
            listening.end();
            recordings.end();
        }
    }

    /** What the server said last about each machine. It says a thing once, thus this stays when the system is switched off. */
    private static final Long2IntOpenHashMap VITALS = ClientState.perLevel(new Long2IntOpenHashMap());
    private static final MachineVitals SCRATCH = new MachineVitals();

    static {
        MachineVitalsPacket.receiver = Acoustics::vitals;
        ClientState.onLevelEnd(Acoustics::stop);
    }

    // ------------------------------------------------------------------ on and off

    private static boolean active() { return session != null && output != null; }

    /** True when this system plays the machines; the simple loops then keep still. */
    public static boolean wanted() {
        return engine && failures < 3 && FcsClientConfig.machineSounds() && FcsClientConfig.machineAcoustics();
    }

    /** The sound library of the game has started or is about to end (mixin). On the way out it waits for the thread. */
    public static void engine(boolean runs) {
        engine = runs;
        if (!runs) closeOutput();
        failures = 0;
        REPORTED.remove("output");
    }

    private static synchronized void closeOutput() {
        Output old = output;
        output = null;
        if (old != null) old.close();
    }

    private static void stop() {
        closeOutput();
        if (session != null) session.end();
        session = null;
    }

    static void failed(String what, Throwable why) {
        if (!REPORTED.add(what)) return;
        if (what.equals("output")) failures = 3;
        LOGGER.warn("Machine acoustics: {} failed", what, why);
    }

    /** Resource reload: the kinds of machines and the recordings are read again. */
    public static void reload(ResourceManager resources) {
        Kinds read = new Kinds();
        for (var file : new TreeMap<>(resources.listResourceStacks("acoustics", path -> path.getPath().endsWith(".json"))).entrySet())
            for (Resource resource : file.getValue())
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    read.add(file.getKey().getNamespace(), json);
                } catch (Exception wrong) {
                    LOGGER.error("Machine acoustics: {} of {} is not usable", file.getKey(), resource.sourcePackId(), wrong);
                }
        kinds = read;
        failures = 0;
        stop();
    }

    public static Kinds kinds() { return kinds; }

    // ------------------------------------------------------------------ what the world says

    private static void vitals(MachineVitalsPacket packet) {
        Session s = session;
        for (int i = 0; i < packet.positions().length; i++) {
            VITALS.put(packet.positions()[i], packet.vitals()[i]);
            Machine machine = s == null ? null : s.plant.machine(packet.positions()[i]);
            if (machine != null) apply(machine, SCRATCH.unpack(packet.vitals()[i]));
        }
    }

    private static void apply(Machine machine, MachineVitals now) {
        machine.running = now.status() == MachineStatus.RUNNING;
        machine.cause = now.status() == MachineStatus.NO_POWER ? Machine.Cause.NO_POWER : now.status() == MachineStatus.BLOCKED ? Machine.Cause.BLOCKED : Machine.Cause.NONE;
        machine.load = now.load();
        machine.speed = now.speed();
        machine.heat = now.heat();
        machine.flow = now.flow();
        machine.variant = now.variant();
    }

    /** One block is another one now (mixin). */
    public static void changed(BlockPos pos, BlockState before, BlockState now) {
        Session s = session;
        if (s == null || before == now) return;
        s.world.changed(pos, now);
        // A machine that is taken away does not run down first.
        if (before.getBlock() != now.getBlock()) s.plant.remove(pos.asLong());
    }

    @SubscribeEvent
    static void loaded(ChunkEvent.Load event) { forget(event); }
    @SubscribeEvent
    static void unloaded(ChunkEvent.Unload event) { forget(event); }
    private static void forget(ChunkEvent event) {
        Session s = session;
        if (s != null && event.getLevel() == s.level) s.world.forget(event.getChunk().getPos().x, event.getChunk().getPos().z);
    }

    /** The materials come from tags. */
    @SubscribeEvent
    static void tags(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) Minecraft.getInstance().execute(Acoustics::stop);
    }

    // ------------------------------------------------------------------ twenty times a second

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !wanted()) {
            if (session != null) stop();
            return;
        }
        if (session != null && session.level != mc.level) stop();
        if (session == null) session = new Session(mc.level);
        try {
            step(mc, session);
        } catch (RuntimeException broken) {
            // Sound is never worth a crash. After three failures the simple loops take over until the next reload.
            failures++;
            REPORTED.remove("tick");
            failed("tick", broken);
            stop();
        }
    }

    private static void step(Minecraft mc, Session s) {
        long now = System.nanoTime();
        double dt = Math.clamp((now - s.last) / 1e9, 0.001, 0.25);
        s.last = now;
        Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
        if (ear.distanceToSqr(mc.player.position()) > 900) ear = mc.player.getEyePosition();   // no picture has been drawn yet
        float volume = mc.options.getSoundSourceVolume(SoundSource.BLOCKS) * FcsClientConfig.machineVolume();
        boolean still = mc.isPaused(), silent = still || volume <= 0 || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0 || mio_icif_soundproof_earmuffs.isWorn(mc.player);
        s.quiet = silent ? s.quiet + dt : 0;
        if (silent) s.plant.hush();
        if (s.quiet > 1) {   // faded out: nothing is worked out until somebody listens again
            if (output != null) output.pause(true);
            s.first = true;
            return;
        }
        if (output != null) output.pause(false);

        if (s.ticks++ % SCAN == 0 && !still) scan(mc, s, ear);
        search(s, ear, now);

        boolean screen = mc.screen instanceof AbstractContainerScreen;
        if (screen && !s.screen) s.used = mc.hitResult instanceof BlockHitResult hit ? hit.getBlockPos().asLong() : 0;
        if (!screen) s.used = 0;
        s.screen = screen;

        if (!still) {
            Vec3 look = new Vec3(mc.gameRenderer.getMainCamera().getLookVector());
            Frame frame = s.mixer.frame();
            s.plant.tick(dt, ear.x, ear.y, ear.z, look.x, look.y, look.z, s.used, frame);
            if (mc.player.isUnderWater()) frame.tint(0.5f, 0.06f, 0.004f);
            frame.gain = silent ? 0 : volume;
            frame.cut = s.first;
            s.first = false;
            s.mixer.submit(frame);
        } else {
            Frame frame = s.mixer.frame();
            frame.gain = 0;
            s.mixer.submit(frame);
        }
        if (output == null && engine && s.plant.machines().stream().anyMatch(m -> m.running)) open(mc, s);
        s.tickMillis += ((System.nanoTime() - now) / 1e6 - s.tickMillis) * 0.05;
    }

    /** The device is touched when the first machine runs, not before. */
    private static synchronized void open(Minecraft mc, Session s) {
        var sounds = mc.getSoundManager().soundEngine;
        output = new Output(s.mixer, () -> sounds.getListenerTransform().position());
    }

    private static void scan(Minecraft mc, Session s, Vec3 ear) {
        int cx = net.minecraft.core.SectionPos.blockToSectionCoord(ear.x), cz = net.minecraft.core.SectionPos.blockToSectionCoord(ear.z);
        Long2IntOpenHashMap still = new Long2IntOpenHashMap(s.still.size());
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++)
            for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
                LevelChunk chunk = s.level.getChunkSource().getChunk(x, z, false);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    Kind kind = kind(s, be.getBlockState().getBlock());
                    if (kind == Kinds.SILENT) continue;
                    BlockPos pos = be.getBlockPos();
                    double dx = pos.getX() + 0.5 - ear.x, dy = pos.getY() + 0.5 - ear.y, dz = pos.getZ() + 0.5 - ear.z;
                    if (dx * dx + dy * dy + dz * dz > kind.reach() * kind.reach()) continue;
                    long key = pos.asLong();
                    MachineVitals now = SCRATCH.clear();
                    if (s.told) {
                        if (VITALS.containsKey(key)) now.unpack(VITALS.get(key));
                        else now.running(false);
                    } else now.running(runs(be));
                    // What stands still and was never heard is no business of the plant.
                    if (s.plant.machine(key) == null) {
                        if (now.status() != MachineStatus.RUNNING) {
                            still.put(key, s.still.getOrDefault(key, s.ticks));
                            continue;
                        }
                        // The first news of the server takes a moment; what still rests after it was really at rest.
                        if (s.ticks - s.still.getOrDefault(key, s.ticks) >= RESTED) s.plant.report(key, kind, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).rested();
                    }
                    apply(s.plant.report(key, kind, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), now);
                }
            }
        s.still = still;
        s.world.trim((int) ear.x, (int) ear.z);
        s.recordings.trim();
    }

    private static Kind kind(Session s, Block block) {
        Kind kind = s.byBlock.get(block);
        if (kind == null) {
            kind = kinds.of(BuiltInRegistries.BLOCK.getKey(block).toString());
            s.byBlock.put(block, kind = kind == null ? Kinds.SILENT : kind);
        }
        return kind;
    }

    /** Whether a machine runs as far as the client can see it without being told. */
    public static boolean runs(BlockEntity be) {
        if (MachineRunState.isRunning(be.getBlockState())) return true;
        if (be instanceof AbstractEnergyBlockEntity energy && energy.clientMachineStatus() == MachineStatus.RUNNING) return true;
        return be instanceof ClientRunState flag && flag.clientRunning();
    }

    /** Asks for the ways through the building when the ear, a wall or a machine has moved. */
    private static void search(Session s, Vec3 ear, long now) {
        s.listening.take(s.plant);
        if (s.listening.busy()) return;
        long cell = BlockPos.asLong((int) Math.floor(ear.x), (int) Math.floor(ear.y), (int) Math.floor(ear.z));
        List<Emitter> emitters = s.plant.emitters();
        if (emitters.isEmpty()) return;
        boolean fresh = false;
        for (Emitter emitter : emitters) fresh |= !emitter.routed;
        double since = (now - s.searched) / 1e9;
        if (!fresh && (cell == s.cell && s.version == s.world.version && !s.world.unread || since < SEARCH) && since < 3) return;
        var view = s.world.look(s.level, (int) Math.floor(ear.x), (int) Math.floor(ear.y), (int) Math.floor(ear.z));
        s.cell = cell;
        s.version = s.world.version;
        s.searched = now;
        s.listening.ask(view, ear.x, ear.y, ear.z, emitters);
    }

    // ------------------------------------------------------------------ sounds of the game

    /** Takes a sound the game wants to play at a machine into this acoustics. False: the game plays it. */
    public static boolean play(SoundInstance sound) {
        Session s = session;
        if (!active() || sound.isLooping() || sound.isRelative()) return false;
        if (s.quiet > 0) return true;   // nobody would hear it now, and later it is no news
        if (sound.resolve(Minecraft.getInstance().getSoundManager()) == null) return false;
        // The recordings are evened out here; the chime of a finished job was made for a volume of 0.35.
        return s.plant.play(sound.getLocation().toString(), sound.getX(), sound.getY(), sound.getZ(), sound.getVolume() * 1.4, sound.getPitch());
    }

    /** The subtitles learn of a sound the engine of the game never sees. */
    private static void caption(String sound, Emitter from) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation id = ResourceLocation.tryParse(sound);
        WeighedSoundEvents event = id == null || !mc.options.showSubtitles().get() ? null : mc.getSoundManager().getSoundEvent(id);
        if (event == null || event.getSubtitle() == null) return;
        var instance = new SimpleSoundInstance(id, SoundSource.BLOCKS, 1, 1, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR, from.x, from.y, from.z, false);
        for (SoundEventListener listener : List.copyOf(mc.getSoundManager().soundEngine.listeners)) listener.onPlaySound(instance, event, 24);
    }

    // ------------------------------------------------------------------ for the curious

    /** What it does now, line by line. */
    public static List<String> describe(int machines) {
        List<String> out = new ArrayList<>();
        Session s = session;
        if (s == null) {
            out.add("off (engine " + engine + ", failures " + failures + ")");
            return out;
        }
        Output o = output;
        out.add(s.plant.describe() + ", " + s.mixer.playing() + " voices, " + s.recordings.describe());
        out.add(String.format(Locale.ROOT, "loudness %.1f LUFS, comfort -%.1f dB, tick %.2f ms, search %.1f ms, mixing %.1f ms/s, %d underruns, server %s",
            s.mixer.loudness(), s.mixer.reduction(), s.tickMillis, s.listening.millis, o == null ? 0 : o.work, o == null ? 0 : o.underruns, s.told ? "tells" : "silent") + (o == null ? ", no output" : s.quiet > 1 ? ", at rest" : ""));
        var room = s.plant.rooms().here();
        out.add(String.format(Locale.ROOT, "room: decay %.2f %.2f %.2f s, path %.1f m, %.0f%% open, %d sections", room.decay[0], room.decay[1], room.decay[2], room.path, room.open * 100, s.world.size()));
        s.plant.machines().stream().sorted((a, b) -> Double.compare(b.weight(), a.weight())).limit(machines).forEach(m -> out.add(String.format(Locale.ROOT,
            "%s %s  %.0f dB  run %.2f load %.2f  sight %.2f way %.0f/%.0f/%.0f dB bends %d%s", BlockPos.of(m.key).toShortString(), m.kind.name(), db(m.weight()), m.motion(), m.load,
            m.route.sight(), db(m.route.around(0)), db(m.route.around(1)), db(m.route.around(2)), m.route.opening().bends, m.solo() ? "" : " (crowd)")));
        return out;
    }

    private static double db(double power) { return 10 * Math.log10(power + 1e-12); }

    /** The number of the material at a place, in words. */
    static String material(BlockState state) { return session == null ? "off" : session.world.materials.palette.describe(session.world.materials.of(state)); }
}
