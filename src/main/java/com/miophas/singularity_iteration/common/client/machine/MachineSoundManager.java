package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kind;
import com.miophas.singularity_iteration.common.client.acoustics.model.Kinds;
import com.miophas.singularity_iteration.common.client.state.ClientState;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_soundproof_earmuffs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/**
 * <p><b>EN:</b> Which sounds count as machine noise, and the simple loops that stand in for the machine acoustics.
 * <ul>
 *   <li>Since 0.1.11.448 {@link Acoustics} plays the machines. When it is switched off, or cannot use the sound device, every
 *       {@link #SCAN_INTERVAL} ticks the nearest {@link #MAX_LOOPS} running machines within {@link #RADIUS} blocks get one looping,
 *       fading sound each; at most {@link #MAX_PER_SOUND} use the same loop.</li>
 *   <li>Which machine has which sound is written in {@code assets/mio_icif/acoustics/machines.json} for both, and which machine is
 *       silent on purpose. {@code AcousticsGameTests} fails for a machine that is not in it.</li>
 *   <li>The Soundproof Earmuffs and the client config mute both.</li>
 * </ul>
 * <p><b>ZH:</b> 哪些声音算机器噪声，以及代替机器声学系统的简单循环音。
 * <ul>
 *   <li>从 0.1.11.448 起由 {@link Acoustics} 播放机器声音。它被关闭或无法使用声音设备时，每 {@link #SCAN_INTERVAL} tick 给
 *       {@link #RADIUS} 格内最近的 {@link #MAX_LOOPS} 台运行中机器各播放一个带淡入淡出的循环音；同一循环音最多 {@link #MAX_PER_SOUND} 台。</li>
 *   <li>哪台机器用哪个声音、哪台机器有意静音，两者都写在 {@code assets/mio_icif/acoustics/machines.json}。
 *       没有列出的机器会让 {@code AcousticsGameTests} 失败。</li>
 *   <li>隔音耳罩和客户端配置对两者都有效。</li>
 * </ul>
 * <p><b>JA:</b> どの音が機械の騒音か、および機械音響の代わりに鳴る単純なループ音。
 * <ul>
 *   <li>0.1.11.448 から機械の音は {@link Acoustics} が鳴らす。それが切られているか、音声デバイスを使えないときは、{@link #SCAN_INTERVAL} tick
 *       ごとに {@link #RADIUS} ブロック以内で最も近い稼働中の {@link #MAX_LOOPS} 台がフェード付きループ音を一つずつ鳴らす。同じループ音は最大
 *       {@link #MAX_PER_SOUND} 台。</li>
 *   <li>どの機械がどの音を持つか、どの機械が意図的に無音かは、両方とも {@code assets/mio_icif/acoustics/machines.json} に書く。
 *       載っていない機械があると {@code AcousticsGameTests} が失敗する。</li>
 *   <li>防音イヤーマフとクライアント設定は両方を消音する。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class MachineSoundManager {
    public static final int SCAN_INTERVAL = 10;
    public static final int MAX_LOOPS = 6;
    public static final double RADIUS = 16.0;
    public static final int MAX_PER_SOUND = 2;
    /** The loops of 0.1.11.353 are leveled for this volume. */
    private static final float VOLUME = 0.6F;

    private static final Map<BlockPos, MachineLoopSound> PLAYING = ClientState.perLevel(new HashMap<>(), MachineLoopSound::fadeOut);
    private static int tick;

    private MachineSoundManager() {}

    /** Diagnostics: what plays the machines now, and what it plays. */
    public static String describe() {
        if (Acoustics.wanted()) return String.join("; ", Acoustics.describe(6));
        StringBuilder b = new StringBuilder().append(PLAYING.size()).append(" simple loops");
        PLAYING.forEach((pos, s) -> b.append(String.format(Locale.ROOT, " | %s %s", pos.toShortString(), s.getLocation().getPath())));
        return b.toString();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) return;
        if (Acoustics.wanted() || muted()) {
            PLAYING.values().forEach(MachineLoopSound::fadeOut);
            PLAYING.clear();
            return;
        }
        if (++tick % SCAN_INTERVAL == 0) scan(mc, level);
    }

    /**
     * 0.1.10.14: machine noise is off: the client config ({@code machine_sounds}) or the local player wears
     * the Soundproof Earmuffs. The loops fade out and the machine sounds the server sends are dropped.
     */
    public static boolean muted() {
        Minecraft mc = Minecraft.getInstance();
        return !FcsClientConfig.machineSounds()
            || mc.player != null && mio_icif_soundproof_earmuffs.isWorn(mc.player);
    }

    /** Machine working sounds of this mod: the loops, the job-finished chime, the work and switch cues, the terminal hum. */
    static boolean isMachineNoise(ResourceLocation id) {
        if (!id.getNamespace().equals(Singularity_Iteration.MOD_ID)) return false;
        String path = id.getPath();
        return path.startsWith("machine.") && !path.equals("machine.demolish") || path.equals("terminal.ambient");
    }

    /** Drops the machine sounds the server broadcasts (the job-finished chime above all) while muted; else the building shapes them. */
    @SubscribeEvent
    static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound != null && isMachineNoise(sound.getLocation()) && (muted() || Acoustics.play(sound))) event.setSound(null);
    }

    private static void scan(Minecraft mc, ClientLevel level) {
        record Found(BlockPos pos, Kind kind, double distance) {}
        var player = mc.player.position();
        int pcx = mc.player.chunkPosition().x, pcz = mc.player.chunkPosition().z;
        List<Found> found = new ArrayList<>();
        for (int cx = pcx - 1; cx <= pcx + 1; cx++)
            for (int cz = pcz - 1; cz <= pcz + 1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    double distance = be.getBlockPos().getCenter().distanceToSqr(player);
                    if (distance > RADIUS * RADIUS || !Acoustics.runs(be)) continue;
                    Kind kind = Acoustics.kinds().of(BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString());
                    if (kind != null && kind != Kinds.SILENT) found.add(new Found(be.getBlockPos(), kind, distance));
                }
            }
        found.sort((a, b) -> Double.compare(a.distance, b.distance));
        // nearest machines first, at most MAX_PER_SOUND loops of one kind (a varied, uncluttered mix)
        Map<BlockPos, Kind> wanted = new HashMap<>();
        Map<String, Integer> alike = new HashMap<>();
        for (Found one : found)
            if (wanted.size() < MAX_LOOPS && alike.merge(one.kind.simple(), 1, Integer::sum) <= MAX_PER_SOUND) wanted.put(one.pos, one.kind);

        PLAYING.entrySet().removeIf(e -> {
            if (wanted.containsKey(e.getKey()) && LoopSounds.playing(e.getValue())) return false;
            e.getValue().fadeOut();
            return true;
        });
        wanted.forEach((pos, kind) -> {
            if (PLAYING.containsKey(pos)) return;
            var loop = new MachineLoopSound(SoundEvent.createVariableRangeEvent(ResourceLocation.parse(kind.simple())), pos,
                VOLUME * (float) Math.pow(10, Math.min(0, kind.level()) / 40) * FcsClientConfig.machineVolume(), kind.layers().get(0).pitch());
            PLAYING.put(pos, loop);
            mc.getSoundManager().play(loop);
        });
    }

    /** Looping positional sound with fade in/out; stops itself when the machine stops or goes away. */
    static final class MachineLoopSound extends AbstractTickableSoundInstance {
        private final BlockPos pos;
        private final float target;
        private boolean fading;

        MachineLoopSound(SoundEvent sound, BlockPos pos, float volume, float pitch) {
            super(sound, SoundSource.BLOCKS, RandomSource.create(pos.asLong()));
            this.pos = pos;
            this.target = volume;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.01F;
            this.pitch = pitch * (0.97F + (MachineRunState.phaseOffset(pos) % 7) * 0.01F);   // slight per-machine detune
            this.x = pos.getX() + 0.5;
            this.y = pos.getY() + 0.5;
            this.z = pos.getZ() + 0.5;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        void fadeOut() { fading = true; }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            ClientLevel level = Minecraft.getInstance().level;
            if (level == null) { stop(); return; }
            if (!fading) {
                BlockEntity be = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
                if (be == null || !Acoustics.runs(be)) fading = true;
            }
            if (fading) {
                volume -= target / 8F;
                if (volume <= 0.01F) stop();
            } else if (volume < target) {
                volume = Math.min(target, volume + target / 6F);
            }
        }
    }
}
