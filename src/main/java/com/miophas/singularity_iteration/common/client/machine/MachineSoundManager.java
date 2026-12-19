package com.miophas.singularity_iteration.common.client.machine;

import com.miophas.singularity_iteration.common.machine.StandardMachineBlock;
import com.miophas.singularity_iteration.common.client.terminal.EnergyTerminalClient;
import com.miophas.singularity_iteration.common.client.LoopSounds;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.common.machine.ClientRunState;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import com.miophas.singularity_iteration.core.api.machine.MachineStatus;
import com.miophas.singularity_iteration.core.prefab.blockentity.AbstractEnergyBlockEntity;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import com.miophas.singularity_iteration.common.client.suit.FcsClientConfig;
import com.miophas.singularity_iteration.common.item.armor.mio_icif_soundproof_earmuffs;

/**
 * <p><b>EN:</b> Running-machine sound loops, entirely client side.
 * <ul>
 *   <li>Run state: the block-state property (active / lit / working / running), the synced status
 *       lamp ({@link AbstractEnergyBlockEntity#clientMachineStatus()} = RUNNING), or a synced flag
 *       ({@link ClientRunState}). No new network traffic and no server tick cost.</li>
 *   <li>Every {@link #SCAN_INTERVAL} ticks the block entities of the 3 x 3 chunks around the
 *       player are scanned. The nearest {@link #MAX_LOOPS} running machines within
 *       {@link #RADIUS} blocks get a looping, fading sound; at most {@link #MAX_PER_SOUND} use the
 *       same loop. Big factories thus cost one short scan every half second and a few channels.</li>
 *   <li>Each machine family has its own loop (0.1.11.353). A profile can still be "phased": its loop
 *       then starts on the machine's animation cycle. No profile uses this since the new loops.</li>
 *   <li>Each mod machine is either mapped to a loop ({@code map}) or marked silent with a reason
 *       ({@code silent}). {@code tools/sound_audit_181.py} reads both lists and reports every
 *       machine that has neither.</li>
 * </ul>
 * <p><b>ZH:</b> 运行中机器的循环音效，完全在客户端处理。
 * <ul>
 *   <li>运行状态：方块状态属性（active / lit / working / running）、已同步的状态灯（RUNNING）或已同步的标志
 *       （{@link ClientRunState}）。不增加网络流量，也不占用服务器 tick。</li>
 *   <li>每 {@link #SCAN_INTERVAL} tick 扫描玩家周围 3 × 3 区块的方块实体。{@link #RADIUS} 格内最近的
 *       {@link #MAX_LOOPS} 台运行中机器播放带淡入淡出的循环音；同一循环音最多 {@link #MAX_PER_SOUND} 台。
 *       大型工厂每半秒只需一次短扫描和少量声道。</li>
 *   <li>每类机器有自己的循环音（0.1.11.353）。配置仍可设为“按动画相位”，循环音就从动画周期起点开始；换成新循环音后没有配置使用它。</li>
 *   <li>每台本模组机器要么映射到循环音（{@code map}），要么带理由标记为静音（{@code silent}）。
 *       {@code tools/sound_audit_181.py} 读取这两个列表，并报告两者都没有的机器。</li>
 * </ul>
 * <p><b>JA:</b> 稼働中の機械のループ音。すべてクライアント側で処理する。
 * <ul>
 *   <li>稼働状態：ブロックステートのプロパティ（active / lit / working / running）、同期済みのステータスランプ（RUNNING）、
 *       または同期済みフラグ（{@link ClientRunState}）。通信量もサーバーの tick コストも増えない。</li>
 *   <li>{@link #SCAN_INTERVAL} tick ごとにプレイヤー周囲 3 × 3 チャンクのブロックエンティティを走査する。
 *       {@link #RADIUS} ブロック以内で最も近い {@link #MAX_LOOPS} 台がフェード付きループ音を鳴らす。同じループ音は最大
 *       {@link #MAX_PER_SOUND} 台。大工場でも 0.5 秒ごとの短い走査と少数のチャンネルで済む。</li>
 *   <li>機械の種類ごとに専用のループ音がある（0.1.11.353）。設定を「位相合わせ」にするとアニメーション周期の始点でループが始まるが、新しいループ音では使っていない。</li>
 *   <li>本 MOD の各機械は、ループ音への割り当て（{@code map}）か、理由付きの無音指定（{@code silent}）のどちらかを持つ。
 *       {@code tools/sound_audit_181.py} が両方の一覧を読み、どちらもない機械を報告する。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
public final class MachineSoundManager {
    public static final int SCAN_INTERVAL = 10;
    public static final int MAX_LOOPS = 6;
    public static final double RADIUS = 16.0;
    public static final int MAX_PER_SOUND = 2;

    /** Loop sound, volume and pitch per machine (registry path). Machines not listed are silent. */
    record Profile(Supplier<SoundEvent> sound, float volume, float pitch, boolean phased) {}
    private static final Map<String, Profile> BY_PATH = new HashMap<>();
    private static final Map<Block, Profile> CACHE = new IdentityHashMap<>();
    private static final Profile SILENT = new Profile(() -> null, 0, 1, false);

    static {
        // 0.1.11.353: one loop per machine family, picked by the player from ElevenLabs takes in the old IC2 style.
        // Every file is leveled so that volume 0.6 gives the target loudness (IC2 counterpart + 2 dB(A)).
        // Industrial machines: a low motor drone under a regular mechanism cycle; high-tech machines: warm synthetic pulses.
        map(p(mio_icif_sounds.LOOP_RECYCLER), "producer/block_recycler_elc");
        map(p(mio_icif_sounds.LOOP_EXTRUDER), "producer/block_extruding_machine");
        map(p(mio_icif_sounds.LOOP_METAL_FORMER), "producer/block_metal_former", "producer/block_metal_former_advanced");
        map(p(mio_icif_sounds.LOOP_LATHE), "producer/block_lathe");
        map(p(mio_icif_sounds.LOOP_CENTRIFUGE), "producer/block_centrifuge_elc");
        map(p(mio_icif_sounds.LOOP_WASHER), "producer/block_washer_elc");
        map(p(mio_icif_sounds.LOOP_BATCH_CRAFTER), "producer/block_batch_crafter");
        map(p(mio_icif_sounds.LOOP_SERVO), "producer/block_harvest_elc", "producer/block_sorter_elc");
        map(p(mio_icif_sounds.LOOP_MAGNETIZER), "producer/block_magnetizer");
        map(p(mio_icif_sounds.LOOP_CROP_MATRON), "producer/block_matron_elc");
        map(p(mio_icif_sounds.LOOP_INDUCTION_FURNACE), "producer/block_induction_elc");
        map(p(mio_icif_sounds.LOOP_BLAST_FURNACE), "producer/block_blast_furnace", "producer/block_blast_furnace_advanced",
            "producer/block_blast_furnace_elc");
        map(p(mio_icif_sounds.LOOP_COMBUSTION_HEAT), "generator/block_thermal_generator", "hugenerator/block_solid_heat_generator");
        map(p(mio_icif_sounds.LOOP_ELECTRIC_HEATER), "hugenerator/block_heat_generator_elc");
        map(p(mio_icif_sounds.LOOP_PUMP), "producer/block_pump_elc");
        map(p(mio_icif_sounds.LOOP_CANNER), "producer/block_canner_elc");
        map(p(mio_icif_sounds.LOOP_FERMENTER), "producer/block_fermenter_elc");
        map(p(mio_icif_sounds.LOOP_FLUID_VALVE), "producer/block_fluid_distributor_elc", "producer/block_weighted_fluid_distributor_elc",
            "producer/block_fluid_regulator_elc");
        map(p(mio_icif_sounds.LOOP_DISTILLER), "producer/block_solar_distiller");
        map(p(mio_icif_sounds.LOOP_REFINERY), "producer/block_oil_refinery_elc");
        map(p(mio_icif_sounds.LOOP_COOLANT_INJECTOR), "producer/block_lapis_reactor_coolant_injector",
            "producer/block_redstone_reactor_coolant_injector");
        map(p(mio_icif_sounds.LOOP_STEAM_BOILER), "producer/block_steam_repressurizer", "producer/block_steam_generator");
        map(p(mio_icif_sounds.LOOP_HEAT_EXCHANGER), "hugenerator/block_fluid_heat_generator", "hugenerator/block_heat_source_fluid");
        map(p(mio_icif_sounds.LOOP_ELECTROLYZER), "producer/block_electrolyzer_elc");
        map(p(mio_icif_sounds.LOOP_DIESEL), "generator/block_semifluid_generator", "generator/block_advanced_semifluid_generator",
            "generator/block_diesel_generator");
        map(p(mio_icif_sounds.LOOP_GEOTHERMAL), "generator/block_geo_generator");
        map(p(mio_icif_sounds.LOOP_ITEM_BURNER), "generator/block_drop_generator", "generator/block_advanced_drop_generator",
            "generator/block_experience_generator", "generator/block_advanced_experience_generator");
        map(p(mio_icif_sounds.LOOP_KINETIC_GEN), "generator/block_kinetic_generator", "generator/block_turbo_kinetic_generator",
            "generator/block_twin_turbo_kinetic_generator");
        map(p(mio_icif_sounds.LOOP_ELECTRIC_MOTOR), "kugenerator/block_kinetic_generator_elc");
        map(p(mio_icif_sounds.LOOP_STIRLING), "generator/block_stirling_generator", "generator/block_advanced_stirling_generator",
            "kugenerator/block_stirling_kinetic_generator", "producer/block_steam_kinetic_generator");
        map(p(mio_icif_sounds.LOOP_STEAM_TURBINE), "generator/block_steam_tunnel");
        map(p(mio_icif_sounds.LOOP_WIND), "generator/block_wind_generator", "kugenerator/block_wind_kinetic_generator");
        map(p(mio_icif_sounds.LOOP_WATER_WHEEL), "generator/block_water_generator", "kugenerator/block_water_kinetic_generator");
        map(p(mio_icif_sounds.LOOP_REACTOR), "generator/block_nuclear_reactor_generator");
        map(p(mio_icif_sounds.LOOP_RTG), "generator/block_rt_generator", "hugenerator/block_rt_heat_generator");
        map(p(mio_icif_sounds.LOOP_QUANTUM_GEN), "generator/block_quantum_generator");
        map(p(mio_icif_sounds.LOOP_GEOMAGNETIC), "generator/block_geomagnetic_generator");
        map(p(mio_icif_sounds.LOOP_PHOTON_SOLAR), "generator/block_photon_resonance_solar_generator",
            "generator/block_ultimate_photon_resonance_solar_generator", "generator/block_quantum_solar_panel");
        map(p(mio_icif_sounds.LOOP_MATTER_FAB), "producer/block_matter_elc");
        map(p(mio_icif_sounds.LOOP_REPLICATOR), "producer/block_replicator_elc");
        map(p(mio_icif_sounds.LOOP_TELEPORTER), "producer/block_teleporter_elc");
        map(p(mio_icif_sounds.LOOP_MOLECULAR), "producer/block_molecular_transformer");
        map(p(mio_icif_sounds.LOOP_NEUTRON), "producer/block_neutron_polymerizer");
        map(p(mio_icif_sounds.LOOP_CHUNK_LOADER), "producer/block_chunk_loader");
        map(p(mio_icif_sounds.LOOP_TERRAFORMER), "producer/block_terra_elc");
        map(p(mio_icif_sounds.LOOP_SCANNER), "producer/block_scanner_elc");
        map(p(mio_icif_sounds.LOOP_QUANTUM_STATION), "producer/block_quantum_modification_station");
        map(p(mio_icif_sounds.LOOP_PATTERN_STORAGE), "producer/block_pattern_storage");
        map(p(mio_icif_sounds.LOOP_TESLA), "producer/block_tesla");
        map(p(mio_icif_sounds.LOOP_DRILL), "producer/block_miner_elc", "producer/block_advanced_miner_elc", "oilrig/block_oil_rig_panel");
        map(p(mio_icif_sounds.LOOP_TRANSFORMER), "wiring/transformer_lv_mv", "wiring/transformer_mv_hv", "wiring/transformer_hv_ev",
            "wiring/transformer_ev_sc", "wiring/transformer_iv_luv", "wiring/transformer_luv_zpmv");
        map(p(mio_icif_sounds.LOOP_CHARGER), "wiring/block_batbox_charger", "wiring/block_cesu_charger", "wiring/block_mfe_charger",
            "wiring/block_mfsu_charger", "wiring/block_lesu_charger", "wiring/block_eesu_charger");
        map(p(mio_icif_sounds.LOOP_WIRELESS_NODE), "wiring/block_wireless_power_transmission_node");
        // block cutter: saw take A, leveled for 0.45
        map(new Profile(mio_icif_sounds.LOOP_SAW::get, 0.45F, 1F, false), "producer/block_block_cutter");
        // condenser keeps the old fluid loop (player pick)
        map(new Profile(mio_icif_sounds.LOOP_FLUID::get, 0.5F, 1F, false), "producer/block_condenser");
        // barrel: quieter, lower fermenter
        map(new Profile(mio_icif_sounds.LOOP_FERMENTER::get, 0.3F, 0.85F, false), "producer/block_barrel");
        // large fabricator: deeper, louder
        map(new Profile(mio_icif_sounds.LOOP_MATTER_FAB::get, 0.72F, 0.85F, false), "producer/block_large_fabricator_core");
        map(new Profile(mio_icif_sounds.LOOP_SERVO::get, 0.47F, 1.1F, false), "producer/block_blueprint_builder");
        map(new Profile(mio_icif_sounds.LOOP_SERVO::get, 0.33F, 1.2F, false), "producer/block_item_buffer_elc");

        silent("solar panel without moving parts", "generator/block_solar_generator", "generator/block_advanced_solar_panel",
            "generator/block_hybrid_solar_panel", "generator/block_ultimate_hybrid_solar_panel", "generator/block_mets_advanced_solar_generator");
        silent("creative test generator", "generator/block_unlimit_generator", "generator/block_creative_generator");
        silent("plays its own suit-up sequence", "producer/block_armory");
        silent("plays its own lock / charge / fire / hit cues", "producer/block_laser_defense_tower", "producer/block_sky_patrol_laser_tower");
        silent("plays its own ambient cue (EnergyTerminalClient)", "wiring/block_energy_terminal");
        silent("cable; the state is a redstone signal", "wiring/block_eu_detector_cable", "wiring/block_eu_splitter_cable");
    }

    /** Standard loop: the 0.1.11.353 files are leveled for volume 0.6. */
    private static Profile p(Supplier<SoundEvent> s) { return new Profile(s, 0.6F, 1F, false); }
    private static void map(Profile p, String... paths) { for (String s : paths) BY_PATH.put(s, p); }
    /** EN: Silent on purpose; the reason goes into the sound audit. ZH: 有意静音，理由写入音效审计。JA: 意図的に無音。理由は音の監査に載る。 */
    private static void silent(String reason, String... paths) { for (String s : paths) BY_PATH.put(s, SILENT); }

    static Profile profile(Block block) {
        return CACHE.computeIfAbsent(block, b -> {
            var key = BuiltInRegistries.BLOCK.getKey(b);
            if (!key.getNamespace().equals(Singularity_Iteration.MOD_ID)) return SILENT;
            // 0.1.11.371: a machine whose definition names a loop brings its own
            if (b instanceof StandardMachineBlock machine && machine.definition().loopSound() != null) return p(machine.definition().loopSound());
            return BY_PATH.getOrDefault(key.getPath(), SILENT);
        });
    }

    /**
     * <p><b>EN:</b> True when the client can see that the machine runs (property, lamp or flag).
     * <p><b>ZH:</b> 客户端能看出机器在运行时为真（属性、状态灯或标志）。
     * <p><b>JA:</b> クライアントから機械の稼働が分かるとき真（プロパティ、ランプ、フラグ）。
     */
    static boolean isRunning(BlockEntity be) {
        if (MachineRunState.isRunning(be.getBlockState())) return true;
        if (be instanceof AbstractEnergyBlockEntity energy && energy.clientMachineStatus() == MachineStatus.RUNNING) return true;
        return be instanceof ClientRunState flag && flag.clientRunning();
    }

    private static final Map<BlockPos, MachineLoopSound> PLAYING = new HashMap<>();
    private static final Map<BlockPos, Profile> PENDING = new HashMap<>();
    private static int tick;
    private static long lastScanNanos;

    private MachineSoundManager() {}

    /** Diagnostics: positions and sound ids of the loops currently playing. */
    public static String describe() {
        StringBuilder b = new StringBuilder().append(String.format("scan %.3f ms; ", lastScanNanos / 1e6)).append(PLAYING.size()).append(" loops, ").append(PENDING.size()).append(" pending");
        PLAYING.forEach((pos, s) -> b.append(" | ").append(pos.toShortString()).append(' ').append(s.getLocation().getPath()));
        return b.toString();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            if (level == null) stopAll();
            return;
        }
        if (muted()) {
            if (!PLAYING.isEmpty() || !PENDING.isEmpty()) stopAll();
            return;
        }
        if (!PENDING.isEmpty()) startPhased(mc, level);
        if (++tick % SCAN_INTERVAL != 0) return;
        long t0 = System.nanoTime();
        scan(mc, level);
        lastScanNanos = System.nanoTime() - t0;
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

    /** Drops the machine sounds the server broadcasts (the job-finished chime above all) while muted. */
    @SubscribeEvent
    static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound != null && isMachineNoise(sound.getLocation()) && muted()) event.setSound(null);
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) stopAll();
    }

    private static void scan(Minecraft mc, ClientLevel level) {
        var player = mc.player.position();
        int pcx = mc.player.chunkPosition().x, pcz = mc.player.chunkPosition().z;
        List<BlockPos> candidates = new ArrayList<>();
        Map<BlockPos, Profile> profiles = new HashMap<>();
        double r2 = RADIUS * RADIUS;
        for (int cx = pcx - 1; cx <= pcx + 1; cx++) {
            for (int cz = pcz - 1; cz <= pcz + 1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunk(cx, cz, false);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    Profile prof = profile(be.getBlockState().getBlock());
                    if (prof == SILENT || !isRunning(be)) continue;
                    BlockPos pos = be.getBlockPos();
                    if (pos.getCenter().distanceToSqr(player) > r2) continue;
                    candidates.add(pos);
                    profiles.put(pos, prof);
                }
            }
        }
        candidates.sort((a, b) -> Double.compare(a.getCenter().distanceToSqr(player), b.getCenter().distanceToSqr(player)));
        // nearest machines first, at most MAX_PER_SOUND loops of one kind (a varied, uncluttered mix)
        List<BlockPos> wanted = new ArrayList<>(MAX_LOOPS);
        Map<Profile, Integer> perKind = new IdentityHashMap<>();
        for (BlockPos pos : candidates) {
            if (wanted.size() >= MAX_LOOPS) break;
            Profile prof = profiles.get(pos);
            int n = perKind.getOrDefault(prof, 0);
            if (n >= MAX_PER_SOUND) continue;
            perKind.put(prof, n + 1);
            wanted.add(pos);
        }

        for (Iterator<Map.Entry<BlockPos, MachineLoopSound>> it = PLAYING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (!wanted.contains(e.getKey()) || !LoopSounds.playing(e.getValue())) {
                e.getValue().fadeOut();
                it.remove();
            }
        }
        PENDING.keySet().removeIf(p -> !wanted.contains(p));
        for (BlockPos pos : wanted) {
            if (PLAYING.containsKey(pos) || PENDING.containsKey(pos)) continue;
            Profile prof = profiles.get(pos);
            if (prof.phased) PENDING.put(pos, prof); else start(mc, pos, prof);
        }
    }

    /** Phased loops start exactly on the machine's animation cycle boundary (unused since 0.1.11.353). */
    private static void startPhased(Minecraft mc, ClientLevel level) {
        long time = level.getGameTime();
        for (Iterator<Map.Entry<BlockPos, Profile>> it = PENDING.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if ((time + MachineRunState.phaseOffset(e.getKey())) % MachineRunState.CYCLE_TICKS == 0) {
                start(mc, e.getKey(), e.getValue());
                it.remove();
            }
        }
    }

    private static void start(Minecraft mc, BlockPos pos, Profile prof) {
        SoundEvent sound = prof.sound.get();
        if (sound == null) return;
        MachineLoopSound s = new MachineLoopSound(sound, pos, prof.volume, prof.pitch);
        PLAYING.put(pos, s);
        mc.getSoundManager().play(s);
    }

    private static void stopAll() {
        PLAYING.values().forEach(MachineLoopSound::fadeOut);
        PLAYING.clear();
        PENDING.clear();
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
                if (be == null || !isRunning(be)) fading = true;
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
