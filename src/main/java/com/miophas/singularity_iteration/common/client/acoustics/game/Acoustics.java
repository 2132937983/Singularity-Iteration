// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.acoustics.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Frame;
import com.miophas.singularity_iteration.common.client.acoustics.dsp.Mixer;
import com.miophas.singularity_iteration.common.client.acoustics.model.Cue;
import com.miophas.singularity_iteration.common.client.acoustics.model.Emitter;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kind;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.client.acoustics.model.Machine;
import com.miophas.singularity_iteration.common.client.acoustics.model.Stage;
import com.miophas.singularity_iteration.common.client.machine.MachineRunState;
import com.miophas.singularity_iteration.common.client.machine.MachineSoundManager;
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
import java.util.function.BiConsumer;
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
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.slf4j.Logger;

/**
 * 0.1.11.448: the acoustics in the game. It looks at the machines around the player, hands what the server says about them and
 * everything that flies or sounds once to the {@link Stage}, has the building searched ({@link Listening}) and plays the result
 * ({@link Output}). 0.1.11.451: all sounds of the mod in the world go through it, not only the machines.
 *
 * <p>Off or without a sound device nothing of it runs; the game plays the sounds as they are, and {@code MachineSoundManager}
 * and {@link Fleet} give it simple loops.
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
        final Stage stage = new Stage(recordings);
        final Mixer mixer = new Mixer();
        final Reference2ObjectOpenHashMap<Block, Kind> byBlock = new Reference2ObjectOpenHashMap<>();
        /** Machines within reach that stand still, and since which tick. */
        Long2IntOpenHashMap still = new Long2IntOpenHashMap();
        /** The server tells what machines do. False with an older server: then the lamps and block states have to do. */
        final boolean told;
        int ticks, version = -1;
        long cell = Long.MIN_VALUE, used, last = System.nanoTime(), searched;
        boolean screen, first = true, called;
        double quiet, tickMillis;

        Session(ClientLevel level) {
            this.level = level;
            var connection = Minecraft.getInstance().getConnection();
            told = connection != null && connection.hasChannel(MachineVitalsPacket.TYPE);
            stage.captions(Acoustics::caption);
            stage.shots.now = slot -> { Output o = output; if (o != null) o.now(slot); };
        }

        void end() {
            listening.end();
            recordings.end();
        }
    }

    /** What the server said last about each machine. It says a thing once, thus this stays when the system is switched off. */
    private static final Long2IntOpenHashMap VITALS = ClientState.perLevel(new Long2IntOpenHashMap());
    private static final MachineVitals SCRATCH = new MachineVitals();

    /** 0.1.11.455: the machines that the server says are running, for what they show in the world ({@code MachineExhaust}). */
    public static void eachRunning(BiConsumer<BlockPos, MachineVitals> each) {
        var vitals = new MachineVitals();
        var at = new BlockPos.MutableBlockPos();
        for (var e : VITALS.long2IntEntrySet())
            if (vitals.unpack(e.getIntValue()).status() == MachineStatus.RUNNING) each.accept(at.set(e.getLongKey()), vitals);
    }

    static {
        MachineVitalsPacket.receiver = Acoustics::vitals;
        ClientState.onLevelEnd(Acoustics::stop);
    }

    // ------------------------------------------------------------------ on and off

    /** True when this system plays the sounds of the mod; the simple loops then keep still. */
    public static boolean wanted() {
        return engine && failures < 3 && FcsClientConfig.machineAcoustics();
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

    /** 0.1.11.452: a loop that is worked out, for the sound engine of the game; null for a recording. */
    public static java.util.concurrent.CompletableFuture<com.mojang.blaze3d.audio.SoundBuffer> buffer(
        java.util.Map<net.minecraft.resources.ResourceLocation, java.util.concurrent.CompletableFuture<com.mojang.blaze3d.audio.SoundBuffer>> buffers,
        net.minecraft.resources.ResourceLocation sound, net.minecraft.resources.ResourceLocation file) {
        return Recordings.buffer(buffers, sound, file);
    }

    static void failed(String what, Throwable why) {
        if (!REPORTED.add(what)) return;
        if (what.equals("output")) failures = 3;
        LOGGER.warn("Acoustics: {} failed", what, why);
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
                    LOGGER.error("Acoustics: {} of {} is not usable", file.getKey(), resource.sourcePackId(), wrong);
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
            Machine machine = s == null ? null : s.stage.plant.machine(packet.positions()[i]);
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
        if (before.getBlock() != now.getBlock()) s.stage.plant.remove(pos.asLong());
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
        var body = mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity();
        if (ear.distanceToSqr(body.position()) > 900) ear = body.getEyePosition();   // no picture has been drawn yet
        float volume = mc.options.getSoundSourceVolume(SoundSource.BLOCKS) * FcsClientConfig.machineVolume();
        boolean still = mc.isPaused(), silent = still || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0;
        boolean mute = volume <= 0 || !FcsClientConfig.machineSounds() || mio_icif_soundproof_earmuffs.isWorn(mc.player);
        s.quiet = silent ? s.quiet + dt : 0;
        if (silent) s.stage.hush();
        else if (mute) s.stage.hushPlant();
        if (s.quiet > 1) {   // faded out: nothing is worked out until somebody listens again
            if (output != null) output.pause(true);
            s.first = true;
            return;
        }
        if (output != null) output.pause(false);

        if (s.ticks++ % SCAN == 0 && !still) scan(mc, s, ear);
        if (!still) Fleet.report(mc, s.stage);
        search(s, ear, now);

        boolean screen = mc.screen instanceof AbstractContainerScreen;
        if (screen && !s.screen) s.used = mc.hitResult instanceof BlockHitResult hit ? hit.getBlockPos().asLong() : 0;
        if (!screen) s.used = 0;
        s.screen = screen;

        if (!still) {
            Vec3 look = new Vec3(mc.gameRenderer.getMainCamera().getLookVector());
            Frame frame = s.mixer.frame();
            frame.gain[Mixer.PLANT] = silent || mute ? 0 : volume;
            frame.gain[Mixer.LIVE] = silent ? 0 : 1;
            s.stage.shots.around = s.mixer.around();
            s.stage.tick(dt, ear.x, ear.y, ear.z, look.x, look.y, look.z, s.used, inside(mc), frame);
            frame.cut = s.first;
            s.first = false;
            s.mixer.submit(frame);
        } else {
            Frame frame = s.mixer.frame();
            java.util.Arrays.fill(frame.gain, 0);
            s.mixer.submit(frame);
        }
        if (output == null && engine && (s.called || !s.stage.crafts().isEmpty() || s.stage.plant.machines().stream().anyMatch(m -> m.running))) open(mc, s);
        s.tickMillis += ((System.nanoTime() - now) / 1e6 - s.tickMillis) * 0.05;
    }

    /** The ear is in the head of the player. */
    private static boolean inside(Minecraft mc) { return mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == mc.player; }

    /** The device is touched when there is something to play, not before. */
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
                    if (s.stage.plant.machine(key) == null) {
                        if (now.status() != MachineStatus.RUNNING) {
                            still.put(key, s.still.getOrDefault(key, s.ticks));
                            continue;
                        }
                        // The first news of the server takes a moment; what still rests after it was really at rest.
                        if (s.ticks - s.still.getOrDefault(key, s.ticks) >= RESTED) s.stage.plant.report(key, kind, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).rested();
                    }
                    apply(s.stage.plant.report(key, kind, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), now);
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

    /** Asks for the ways through the building when the ear, a wall or a source has moved. */
    private static void search(Session s, Vec3 ear, long now) {
        s.listening.take(s.stage);
        if (s.listening.busy()) return;
        long cell = BlockPos.asLong((int) Math.floor(ear.x), (int) Math.floor(ear.y), (int) Math.floor(ear.z));
        double since = (now - s.searched) / 1e9;
        // A new place needs its way at once; who only walks on can wait a moment. Every three seconds all is looked over again.
        boolean moved = cell != s.cell || s.version != s.world.version || s.world.unread;
        if (moved && since >= SEARCH || since >= 3 || s.version < 0) {
            List<Emitter> emitters = s.stage.emitters(false);
            // The own suit wants to know the room as well.
            if (emitters.isEmpty() && s.stage.crafts().isEmpty() && s.stage.shots.size() == 0) return;
            var view = s.world.look(s.level, (int) Math.floor(ear.x), (int) Math.floor(ear.y), (int) Math.floor(ear.z));
            s.cell = cell;
            s.version = s.world.version;
            s.searched = now;
            s.listening.ask(view, ear.x, ear.y, ear.z, emitters);
        } else {
            List<Emitter> emitters = s.stage.emitters(true);
            if (!emitters.isEmpty()) s.listening.ask(null, ear.x, ear.y, ear.z, emitters);
        }
    }

    // ------------------------------------------------------------------ sounds of the game

    /** Every sound of the mod that the game wants to play comes by here. Afterwards there is none when this system plays it. */
    @SubscribeEvent
    static void play(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || sound.isLooping()) return;
        Cue cue = kinds.cue(sound.getLocation().toString());
        if (cue == null) return;
        if (cue.group() == Cue.Group.MACHINE && MachineSoundManager.muted() || wanted() && play(sound, cue)) event.setSound(null);
    }

    /** False: the game plays it. */
    private static boolean play(SoundInstance sound, Cue cue) {
        Session s = session;
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.player == null) return false;
        // Nobody would hear it now, and later it is no news. The game shows the subtitle to somebody who has turned the sound off.
        if (s.quiet > 0) return mc.isPaused();
        s.called = true;                // the first one opens the output and is still played by the game
        if (output == null || sound.resolve(mc.getSoundManager()) == null) return false;
        float own = sound.getSound().getVolume().sample(mc.level.random), volume = own <= 0 ? 0 : sound.getVolume() / own;
        // the master volume is on all that leaves the output
        if (cue.group() != Cue.Group.MACHINE && sound.getSource() != SoundSource.MASTER) volume *= mc.options.getSoundSourceVolume(sound.getSource());
        if (volume <= 0) return true;
        // A sound of the display has no place in the world: it is at the ear, whatever the camera shows.
        if (sound.isRelative()) {
            Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
            return cue.inside() && s.stage.play(sound.getLocation().toString(), cue, ear.x, ear.y, ear.z, volume, sound.getPitch(), true);
        }
        return s.stage.play(sound.getLocation().toString(), cue, sound.getX(), sound.getY(), sound.getZ(), volume, sound.getPitch(), inside(mc) && atBody(mc.player, sound));
    }

    /** Ticks the server may be behind with where the player is. */
    private static final int BEHIND = 5;

    /** What sounds at the body of the player is his own; it stays with him however fast he flies. */
    private static boolean atBody(net.minecraft.world.entity.player.Player me, SoundInstance sound) {
        double dx = sound.getX() - me.getX(), dy = sound.getY() - me.getY(), dz = sound.getZ() - me.getZ();
        // In fast flight the server has him where he was a few ticks ago.
        double vx = me.getX() - me.xo, vy = me.getY() - me.yo, vz = me.getZ() - me.zo, fast = vx * vx + vy * vy + vz * vz;
        if (sound.getSource() == SoundSource.PLAYERS && fast > 0.04 && fast < 400) {
            double back = Math.clamp(-(dx * vx + dy * vy + dz * vz) / fast, 0, BEHIND);
            dx += back * vx;
            dy += back * vy;
            dz += back * vz;
        }
        return Math.abs(dx) < 1.2 && Math.abs(dz) < 1.2 && dy > -1.5 && dy < 3;
    }

    /** A sound of the radio: in the helmet, with a hint of where it comes {@code from}. False when this system does not run; the caller then asks the game. */
    public static boolean radio(String sound, float volume, float pitch, Vec3 from) {
        Session s = session;
        Cue cue = kinds.cue(sound);
        if (s == null || output == null || cue == null || !wanted()) return false;
        return s.quiet > 0 || s.stage.play(sound, cue, from.x, from.y, from.z, volume, pitch, true);
    }

    /** 0.1.11.454: whoever speaks on the radio breaks off. */
    public static void hush(String sound) { if (session != null) session.stage.shots.stop(sound); }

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
        out.add(s.stage.describe() + ", " + s.mixer.playing() + " voices, " + s.recordings.describe());
        out.add(String.format(Locale.ROOT, "plant %.1f LUFS, comfort -%.1f dB, rest %.1f LUFS, tick %.2f ms, search %.1f ms, mixing %.1f ms/s, %d ms ahead, %d underruns, server %s",
            s.mixer.loudness(Mixer.PLANT), s.mixer.reduction(Mixer.PLANT), s.mixer.loudness(Mixer.LIVE), s.tickMillis, s.listening.millis, o == null ? 0 : o.work, o == null ? 0 : o.ahead * 10, o == null ? 0 : o.underruns, s.told ? "tells" : "silent") + (o == null ? ", no output" : s.quiet > 1 ? ", at rest" : ""));
        out.add(String.format(Locale.ROOT, "%d of %d scores performed, mixer %.1f%% of a processor", s.mixer.performing(), s.mixer.allowed(), s.mixer.cost() * 100));
        var room = s.stage.rooms().here();
        out.add(String.format(Locale.ROOT, "room: decay %.2f %.2f %.2f s, path %.1f m, %.0f%% open, %d sections", room.decay[0], room.decay[1], room.decay[2], room.path, room.open * 100, s.world.size()));
        s.stage.plant.machines().stream().sorted((a, b) -> Double.compare(b.weight(), a.weight())).limit(machines).forEach(m -> out.add(String.format(Locale.ROOT,
            "%s %s  %.0f dB  run %.2f load %.2f  sight %.2f way %.0f/%.0f/%.0f dB bends %d%s", BlockPos.of(m.key).toShortString(), m.kind.name(), db(m.weight()), m.motion(), m.load,
            m.route.sight(), db(m.route.around(0)), db(m.route.around(1)), db(m.route.around(2)), m.route.opening().bends, m.solo() ? "" : " (crowd)")));
        s.stage.crafts().stream().sorted((a, b) -> Double.compare(b.arrived(), a.arrived())).limit(machines).forEach(c -> out.add(String.format(Locale.ROOT,
            "%s%s  %.0f dB  run %.2f thrust %.2f boost %.2f  %.0f m/s  sight %.2f", c.kind.name(), c.own ? " (own)" : "", db(c.arrived()), c.motion(), c.thrust, c.boost, c.velocity(), c.route.sight())));
        StringBuilder last = new StringBuilder("last:");
        for (Stage.Heard h : s.stage.heard()) last.append(String.format(Locale.ROOT, " %s%s %.1f s%s,", h.sound().substring(h.sound().indexOf(':') + 1), h.own() ? " (own)" : "", s.stage.now() - h.at(), h.played() ? "" : " (dropped)"));
        out.add(last.toString());
        return out;
    }

    private static double db(double power) { return 10 * Math.log10(power + 1e-12); }

    /** The number of the material at a place, in words. */
    static String material(BlockState state) { return session == null ? "off" : session.world.materials.palette.describe(session.world.materials.of(state)); }
}
