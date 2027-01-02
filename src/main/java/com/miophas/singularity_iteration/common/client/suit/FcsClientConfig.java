// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.suit;

import com.miophas.singularity_iteration.common.advent.Director;
import com.miophas.singularity_iteration.common.client.bastion.LatticeView;
import com.miophas.singularity_iteration.common.client.lattice.LatticeDetail;
import com.miophas.singularity_iteration.common.client.machine.MachineStage;
import com.miophas.singularity_iteration.common.client.field.FieldQuality;
import com.miophas.singularity_iteration.common.client.hud.HudFocus;
import com.miophas.singularity_iteration.common.client.hud.HudInk;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client settings of the visor and the suit effects (file {@code mio_icif-client.toml}). Places of panels are a
 * fraction of the screen, so a layout survives a window resize. The HUD layout editor writes them; players do not have
 * to edit numbers.
 */
public final class FcsClientConfig {
    private FcsClientConfig() {}

    /** 0.1.10.38: anchor of the tool HUD panels. */
    public enum ToolHudAnchor { AUTO, BELOW_CROSSHAIR, ABOVE_CROSSHAIR, TOP_LEFT, TOP_RIGHT }

    /** 0.1.11.444: the colour of all that is calm on the visor. Care and danger keep their colours. */
    public enum Tone {
        /** The colours of the field: cold white at rest, blue for what is gathered. */
        FIELD(0),
        /** Green phosphor (thermal sight). */
        GREEN(0x7CFFB2),
        /** Amber (day sight). */
        AMBER(0xFFC24A),
        /** Cyan (digital). */
        CYAN(0x6FE6FF);
        public final int rgb;
        Tone(int rgb) { this.rgb = rgb; }
    }

    /** What the player can move. A place is the middle of the panel; of the messages its top middle, of the squad its top left. */
    public enum Panel {
        HOLOMAP("holomap", 0.87, 0.20),
        BALLISTIC("ballistic", 0.62, 0.72),
        MESSAGES("messages", 0.5, 0.045),
        SQUAD("squad", 0.012, 0.17);
        public final String id;
        public final double defaultX, defaultY;
        ModConfigSpec.DoubleValue x, y;
        Panel(String id, double x, double y) { this.id = id; this.defaultX = x; this.defaultY = y; }
        public double x() { return x == null ? defaultX : x.get(); }
        public double y() { return y == null ? defaultY : y.get(); }
        public void set(double nx, double ny) {
            if (x == null) return;
            x.set(Math.max(0, Math.min(1, nx)));
            y.set(Math.max(0, Math.min(1, ny)));
        }
        public void reset() { set(defaultX, defaultY); }
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue HUD_ENABLED;
    /** 0.1.11.444: the look of the visor. */
    public static final ModConfigSpec.EnumValue<Tone> HUD_TONE;
    public static final ModConfigSpec.EnumValue<HudFocus.Density> HUD_DENSITY;
    public static final ModConfigSpec.DoubleValue HUD_SCALE, HUD_OPACITY, HUD_MOTION;
    public static final ModConfigSpec.BooleanValue ESP_OUTLINES;
    public static final ModConfigSpec.DoubleValue HOLOMAP_SCALE;
    public static final ModConfigSpec.BooleanValue SHOW_COMPASS;
    public static final ModConfigSpec.BooleanValue FLIGHT_CAMERA_ROLL;
    public static final ModConfigSpec.BooleanValue FLIGHT_FOV;
    public static final ModConfigSpec.DoubleValue DYNAMIC_CHASE_CAM;
    /** 0.1.8.0: the gauntlet covers the hand in first person (the arm you see) and in third person. */
    public static final ModConfigSpec.BooleanValue HAND_ARMOR_FIRST_PERSON;
    public static final ModConfigSpec.BooleanValue HAND_ARMOR_THIRD_PERSON;
    /** 0.1.9.0: frame core attachments (solar wings, graviton ring, boosters) on worn pieces. */
    public static final ModConfigSpec.BooleanValue CORE_ATTACHMENTS;
    /** 0.1.9.1: quantum suit photon effects, sensor active scan, Wingman effects. */
    public static final ModConfigSpec.BooleanValue PHOTON_FX;
    public static final ModConfigSpec.BooleanValue SCAN_FX;
    public static final ModConfigSpec.BooleanValue WINGMAN_FX;
    /** 0.1.11.58: the Wingman callouts as subtitles (else in the action bar), and their chirp. */
    public static final ModConfigSpec.BooleanValue WINGMAN_CALLOUTS, WINGMAN_CALLOUT_SOUND, WINGMAN_RADIO_VOICES, WINGMAN_VOICE;
    /** 0.1.11.62: the flight effects in the classic style (glow, particles) instead of the constructivist one. */
    /** 0.1.11.65: the engine sound of flying Wingmen. */
    public static final ModConfigSpec.BooleanValue WINGMAN_ENGINE_SOUND;
    /** 0.1.11.450: how loud the drives of the Wingmen and the chirp of their callouts are. */
    public static final ModConfigSpec.DoubleValue WINGMAN_ENGINE_VOLUME, WINGMAN_CALLOUT_VOLUME;
    /** 0.1.11.68 (quantum flight phase R2): the camera shake of hard landings and wall hits, and the FOV kick of boost and brake. */
    public static final ModConfigSpec.DoubleValue IMPACT_SHAKE, IMPACT_FOV;
    /** 0.1.11.73 (phase warp W3): the screen effect of the own warp. */
    public static final ModConfigSpec.BooleanValue WARP_POST;
    /** 0.1.11.444: how much the coherent field may cost, and the blur of motion in flight. */
    public static final ModConfigSpec.EnumValue<FieldQuality.Level> FIELD_QUALITY;
    /** 0.1.11.470: how much of the lattice of a base is shown. */
    public static final ModConfigSpec.EnumValue<LatticeView> LATTICE_VIEW;
    public static final ModConfigSpec.BooleanValue BASTION_LAMPS;
    /** 0.1.11.482: how much the lattice draws. */
    public static final ModConfigSpec.EnumValue<LatticeDetail> LATTICE_DETAIL;
    public static final ModConfigSpec.DoubleValue MOTION_BLUR;
    /** 0.1.8.3: flight visual effects (vapour cone, wake trails, boom rings) and their strength. */
    public static final ModConfigSpec.BooleanValue VAPOR_EFFECTS;
    public static final ModConfigSpec.DoubleValue VAPOR_INTENSITY;
    /** 0.1.8.3: weapon feedback. */
    public static final ModConfigSpec.BooleanValue MUZZLE_FLASH;
    /** 0.1.11.464: tools and weapons in the hand as built models with moving parts, held by both hands. */
    public static final ModConfigSpec.BooleanValue HANDHELD_MODELS;
    /** 0.1.11.469: the body of a player who wears or holds things of this mod moves with their weight; off: as the game moves it. The models stay. */
    public static final ModConfigSpec.BooleanValue BODY_MOTION;
    /** 0.1.11.464: a line round all the blocks that the next blow of an area tool takes. */
    public static final ModConfigSpec.BooleanValue TOOL_REACH;
    public static final ModConfigSpec.BooleanValue REDUCED_FLASHES;
    public static final ModConfigSpec.DoubleValue RECOIL_CAMERA;
    public static final ModConfigSpec.BooleanValue BEAM_TRACERS;
    /** 0.1.8.3: jetpack sound. */
    public static final ModConfigSpec.DoubleValue JETPACK_VOLUME;
    public static final ModConfigSpec.BooleanValue JETPACK_CUES;
    /** 0.1.10.14: machine working sounds (the loops and the job-finished chime). */
    public static final ModConfigSpec.BooleanValue MACHINE_SOUNDS;
    /** 0.1.11.448: loudness of the machines, and whether walls, doors and rooms shape their sound. */
    public static final ModConfigSpec.DoubleValue MACHINE_VOLUME;
    public static final ModConfigSpec.BooleanValue MACHINE_ACOUSTICS;
    /** 0.1.11.456: how far away the mechanisms of the machines move. */
    public static final ModConfigSpec.EnumValue<MachineStage.Quality> MACHINE_MOTION;
    /** 0.1.8.5: nano suit HUD and effects. */
    public static final ModConfigSpec.BooleanValue NANO_HUD;
    public static final ModConfigSpec.BooleanValue NANO_REFRACTION;
    public static final ModConfigSpec.DoubleValue NANO_FX_INTENSITY;
    public static final ModConfigSpec.BooleanValue NANO_HF_JITTER;
    /** 0.1.10.0: quantum core HUD, visor boot sequence, action effect strength, decoherence glitch. */
    public static final ModConfigSpec.BooleanValue QUANTUM_HUD;
    public static final ModConfigSpec.BooleanValue VISOR_BOOT;
    /** 0.1.11.463 */
    public static final ModConfigSpec.EnumValue<Director.Wish> SUIT_UP_STYLE;
    public static final ModConfigSpec.DoubleValue QUANTUM_FX_INTENSITY;
    /** 0.1.10.38: where the Crop Analyzer and EU meter panels go (ToolHudPlacement). */
    public static final ModConfigSpec.EnumValue<ToolHudAnchor> TOOL_HUD_ANCHOR;
    public static final ModConfigSpec.BooleanValue DECOHERENCE_GLITCH;
    /** 0.1.10.2: squad panel, order markers, holo table cells, propulsion effects. */
    public static final ModConfigSpec.BooleanValue SQUAD_HUD;
    public static final ModConfigSpec.BooleanValue ORDER_MARKERS;
    /** 0.1.11.230 (key consolidation): the command wheel's favourites (item ids), and the key layout the bindings were moved to. */
    public static final ModConfigSpec.IntValue KEY_LAYOUT;
    public static final ModConfigSpec.IntValue HOLO_TABLE_CELLS;
    /** 0.1.10.30: the light of the worn nano and quantum suits (glow layer) and its strength. */
    public static final ModConfigSpec.BooleanValue SUIT_GLOW;
    public static final ModConfigSpec.DoubleValue SUIT_GLOW_STRENGTH;
    /** 0.1.10.31: thruster and motion effects of the suits in normal mode; the visor glass (off by default). */
    public static final ModConfigSpec.BooleanValue MOTION_FX;
    public static final ModConfigSpec.BooleanValue VISOR_GLASS;
    /** 0.1.10.32: armour hit ripple and suit boot, moving parts of the suits, Armory gantry and transfer gates, level of detail and its budget. */
    public static final ModConfigSpec.BooleanValue HIT_RIPPLE;
    public static final ModConfigSpec.BooleanValue SUIT_GIMMICKS;
    public static final ModConfigSpec.BooleanValue ARMORY_FX;
    public static final ModConfigSpec.BooleanValue FX_LOD;
    public static final ModConfigSpec.IntValue FX_BUDGET;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("fcs_hud");
        HUD_ENABLED = b.comment("Master switch of the FCS HUD (the HUD key toggles it).").define("hud_enabled", true);
        HUD_TONE = b.comment("Colour of the calm half of the visor: FIELD (cold white and blue), GREEN, AMBER or CYAN. Warnings stay amber and red.")
            .defineEnum("hud_tone", Tone.FIELD);
        HUD_DENSITY = b.comment("How much the visor shows by itself. QUIET: danger and what just changed. ADAPTIVE: what matters now. FULL: everything, always.")
            .defineEnum("hud_density", HudFocus.Density.ADAPTIVE);
        HUD_SCALE = b.comment("Size of the visor. It does not follow the GUI scale.").defineInRange("hud_scale", 1.0, 0.7, 1.5);
        HUD_OPACITY = b.comment("How strong the visor is drawn.").defineInRange("hud_opacity", 1.0, 0.4, 1.0);
        HUD_MOTION = b.comment("How much the visor swings behind your turns (0 = it stands still).").defineInRange("hud_motion", 1.0, 0.0, 1.0);
        ESP_OUTLINES = b.comment("Entity ESP draws a see-through outline around each tagged creature.").define("esp_outlines", true);
        HOLOMAP_SCALE = b.comment("Size of the tactical holomap.").defineInRange("holomap_scale", 1.0, 0.6, 1.8);
        SHOW_COMPASS = b.comment("Show the heading tape (compass) in the detail view.").define("show_compass", true);
        b.pop();
        b.push("flight");
        FLIGHT_CAMERA_ROLL = b.comment("The camera banks in turns in Special Maneuver Mode.").define("camera_roll", true);
        FLIGHT_FOV = b.comment("The field of view widens with speed in Special Maneuver Mode.").define("speed_fov", true);
        DYNAMIC_CHASE_CAM = b.comment("Dynamic third-person chase camera in Special Maneuver Mode: elastic boost/breach distance lag,",
                "it stands off the middle in turns, runs up when you brake, and trembles before the barrier and near the ground (0 = off, 1 = default, 2 = strong).")
            .defineInRange("dynamic_chase_cam", 1.0, 0.0, 2.0);
        VAPOR_EFFECTS = b.comment("Spray and dust that rise where low flight in Special Maneuver Mode passes over water and ground.")
            .define("vapor_effects", true);
        VAPOR_INTENSITY = b.comment("How much spray and dust low flight raises (1.0 = default).").defineInRange("vapor_intensity", 1.0, 0.25, 1.5);
        MOTION_FX = b.comment("Suit motion in normal mode, also seen on other players: the standing waves under the thrusters of a jetpack, the wave of a",
                "boost jump and of a hard landing, the threads of light of the sprint. In first person the streaks at the rim in fast flight.")
            .define("motion_fx", true);
        b.pop();
        b.push("weapons");
        HANDHELD_MODELS = b.comment("Tools and weapons in the hand are built models with moving parts, held by your own hands; off: the flat pictures, held as before.")
            .define("handheld_models", true);
        BODY_MOTION = b.comment("The bodies of players who wear or hold things of this mod move with their weight; off: as the game moves them (for another mod that moves players). The models stay the same.")
            .define("body_motion", true);
        TOOL_REACH = b.comment("An area drill, a felling chainsaw and the electric hoe show a thin line round all that the next blow takes.")
            .define("tool_reach", true);
        MUZZLE_FLASH = b.comment("A short glow at the muzzle when an energy weapon fires.").define("muzzle_flash", true);
        REDUCED_FLASHES = b.comment("Photosensitivity: dims every weapon flash and beam flare to about a third.").define("reduced_flashes", false);
        RECOIL_CAMERA = b.comment("Camera kick when you fire a gun (0 = off, 1 = default, 2 = strong). Visual only, the aim does not move.")
            .defineInRange("recoil_camera", 1.0, 0.0, 2.0);
        BEAM_TRACERS = b.comment("Energy bolts are drawn from the muzzle of the gun, so your own shots are visible in first person.")
            .define("beam_tracers", true);
        b.pop();
        b.push("sound");
        JETPACK_VOLUME = b.comment("Volume of the jetpack and flight-suit thrusters (1.0 = default).").defineInRange("jetpack_volume", 1.0, 0.0, 1.5);
        JETPACK_CUES = b.comment("Ignition and shutdown sounds of the thrusters.").define("jetpack_cues", true);
        MACHINE_SOUNDS = b.comment("Working sounds of machines: their loops, starts, stops and the job-finished chime. Alarms, tools, flight and weapons",
                "still play. Soundproof Earmuffs mute the same sounds while worn.").define("machine_sounds", true);
        MACHINE_VOLUME = b.comment("Volume of the working sounds of machines (1.0 = default).").defineInRange("machine_volume", 1.0, 0.0, 1.5);
        MACHINE_ACOUSTICS = b.comment("Dynamic acoustics for all sounds of the mod: walls, doors, rooms and water change what is heard, what flies past",
                "bends its pitch, load and faults of machines can be heard. Off: the game plays them, with a few simple loops.").define("machine_acoustics", true);
        MACHINE_MOTION = b.comment("Moving parts, glow and smoke of working machines. FULL: within 48 blocks. NEAR: within 20 blocks, fewer machines at",
                "once. OFF: a working machine glows, but nothing on it moves.")
            .defineEnum("machine_motion", MachineStage.Quality.FULL);
        b.pop();
        b.push("suit_visuals");
        HAND_ARMOR_FIRST_PERSON = b.comment("Nano and quantum chestplates show their arm armor and hand cover on your first-person arm.")
            .define("first_person_hand_armor", true);
        HAND_ARMOR_THIRD_PERSON = b.comment("Nano and quantum chestplates cover the hands of the worn model (third person, other players).")
            .define("third_person_hand_armor", true);
        CORE_ATTACHMENTS = b.comment("Frame cores show their exterior (solar wings, graviton ring, propulsion boosters) on worn helmets and",
                "chestplates: players, Wingmen, armour stands and holo displays. Each piece also has its own switch.")
            .define("core_attachments", true);
        PHOTON_FX = b.comment("The shield of the suit on the body: the front of light where the deflector throws a shot back, the shield points that",
                "break and that come back.")
            .define("photon_fx", true);
        SCAN_FX = b.comment("Active scan: a radar ring sweeps out from your feet when an entity sensor unit comes on, when a new hostile comes into range, and when you hold the detail key.").define("scan_fx", true);
        WINGMAN_FX = b.comment("Wingman effects: lock-on scan laser and hologram marker, muzzle flashes, thruster boosts, attitude jets, slash arcs.")
            .define("wingman_fx", true);
        WINGMAN_CALLOUTS = b.comment("Wingman callouts (lock-on, kills, damage, power, rescues...) as a subtitle line beside the squad HUD;",
                "off: in the action bar.").define("wingman_callouts", true);
        WINGMAN_CALLOUT_SOUND = b.comment("Squad radio: short mechanical words with the callouts that matter (trouble, rescue, relief, all back).").define("wingman_callout_sound", true);
        WINGMAN_RADIO_VOICES = b.comment("Recorded English voices say the most important callouts in place of the mechanical words; each of the Wingmen 1 to 4 has",
                "a voice of its own. The subtitle stays in your language. Uses wingman_callout_volume.").define("wingman_radio_voices", false);
        WINGMAN_VOICE = b.comment("The voice of the operating system reads these callouts. It has no volume of its own here.").define("wingman_voice", false);
        WINGMAN_ENGINE_SOUND = b.comment("The drive of a flying Wingman: an electromagnetic hum that rises with its speed.")
            .define("wingman_engine_sound", true);
        WINGMAN_ENGINE_VOLUME = b.comment("Volume of the drives of the Wingmen (1.0 = default).").defineInRange("wingman_engine_volume", 1.0, 0.0, 1.5);
        WINGMAN_CALLOUT_VOLUME = b.comment("Volume of the squad radio (1.0 = default).").defineInRange("wingman_callout_volume", 1.0, 0.0, 1.5);
        IMPACT_SHAKE = b.comment("Camera shake of a hard landing, a wall hit and a take-off in quantum flight (0 = off, 1 = default, 2 = strong).")
            .defineInRange("impact_shake", 1.0, 0.0, 2.0);
        IMPACT_FOV = b.comment("FOV kick of a boost (wider) and a hard brake (narrower) in quantum flight (0 = off, 1 = default, 2 = strong).")
            .defineInRange("impact_fov", 1.0, 0.0, 2.0);
        WARP_POST = b.comment("Maneuver flight changes the picture: the world draws together and turns blue ahead, and a crossing of the",
                "barrier pulses. Works with shader packs. Also the slash arts of the collab blades.").define("warp_post", true);
        FIELD_QUALITY = b.comment("Quality of the field effects of the suits (waves, lenses, wakes). AUTO goes by the time the graphics card needs.",
                "LOW draws at half resolution without glow, bent light and motion blur; every effect can still be seen.")
            .defineEnum("field_quality", FieldQuality.Level.AUTO);
        LATTICE_VIEW = b.comment("The marks, lines and words that the lattice of a base shows. ALL: also what things say of themselves when you come near. TASKS: only what belongs to a task.",
                "OFF: none; everything can still be read in the windows.")
            .defineEnum("lattice_view", LatticeView.ALL);
        BASTION_LAMPS = b.comment("The lamps of a base rest where nobody is, wake where somebody comes, and burn brightest where something is being done. Off: they are always on.",
                "Only what you see changes: the light level of the blocks stays the same.").define("bastion_lamps", true);
        LATTICE_DETAIL = b.comment("How much the lattice draws when you open it. AUTO starts with NORMAL and goes one step down when the pictures come too slowly. FULL: more words, nodes farther away.",
                "LEAN: the dark drawing without numbers and nodes. PLAIN: the picture stays as it is, with marks and words only.")
            .defineEnum("lattice_detail", LatticeDetail.AUTO);
        MOTION_BLUR = b.comment("Motion blur in maneuver flight (0 = off, 1 = default). Your own suit stays sharp.")
            .defineInRange("motion_blur", 1.0, 0.0, 1.5);
        SUIT_GLOW = b.comment("Nano and quantum suits glow: their lights and circuit lines shine in the light colour (palette accent),",
                "amber and red as the charge falls, with breathing, an energy band and a power-on sweep. Players, Wingmen, armour stands.")
            .define("suit_glow", true);
        SUIT_GLOW_STRENGTH = b.comment("Strength of the suit glow. 1.0 = default.")
            .defineInRange("suit_glow_strength", 1.0, 0.25, 1.5);
        HIT_RIPPLE = b.comment("A blow shows on powered armour: a wave runs over it from where it was hit (squares on basic electric armour, cells on",
                "nano suits, interference on quantum suits). Also the full boot when the Armory locks the last piece.")
            .define("hit_ripple", true);
        SUIT_GIMMICKS = b.comment("Moving parts of the nano and quantum suits: what they carry on the back and its fins swing out in flight and open further at full",
                "power, the visor lights from its centre when it comes on.")
            .define("suit_gimmicks", true);
        ARMORY_FX = b.comment("Armory gantry (iris hatch, suit icons above it, maintenance rings) and the transfer gates of far summons.")
            .define("armory_fx", true);
        FX_LOD = b.comment("Simpler effects far away: fewer segments and no afterimages beyond 24 blocks, only the light beyond 64.")
            .define("fx_lod", true);
        FX_BUDGET = b.comment("Most whole-body effect passes a frame (the field on the suits, the nano mesh); the nearest are drawn.")
            .defineInRange("fx_budget", 4, 1, 16);
        b.pop();
        b.push("nano_suit");
        NANO_HUD = b.comment("Nano core on the visor (reserve, heat, burst keys).").define("nano_hud", true);
        NANO_REFRACTION = b.comment("The cells of the optical camouflage bend what is behind the body. Off: only the light of the cells shows.")
            .define("nano_refraction", true);
        NANO_FX_INTENSITY = b.comment("Strength of the nano burst effects (afterimages, EMP rings, discharge arcs). 1.0 = default.")
            .defineInRange("nano_fx_intensity", 1.0, 0.25, 1.5);
        NANO_HF_JITTER = b.comment("The nanosaber blade trembles in first person while HF sync runs.").define("nano_hf_jitter", true);
        b.pop();
        b.push("quantum_suit");
        QUANTUM_HUD = b.comment("Quantum core on the visor (coherence, load, action keys, action clocks).").define("quantum_hud", true);
        VISOR_BOOT = b.comment("The visor comes on with a front of light that runs out from the middle; it also runs the first-person suit-up.")
            .define("visor_boot", true);
        SUIT_UP_STYLE = b.comment("How a called suit closes round you. ADAPTIVE: as the moment allows, long in peace, short in a fight, at once in danger.",
                "COMPLETE, STANDARD, QUICK: always so. MINIMAL: each piece comes as one. Your armour protects you the same with each of them.")
            .defineEnum("suit_up_style", Director.Wish.ADAPTIVE);
        VISOR_GLASS = b.comment("Visor glass in first person while a nano or quantum helmet is worn: a faint rim, colour fringes, a reflection",
                "that slides as you turn, raindrops in the rain and cracks when the helmet is almost empty.")
            .define("visor_glass", false);
        QUANTUM_FX_INTENSITY = b.comment("Strength of the light of the suits: quantum actions, maneuver flight and its wake, the pattern on the armour, thrusters.",
                "1.0 = default, 0 = none of it.")
            .defineInRange("quantum_fx_intensity", 1.0, 0.0, 1.5);
        DECOHERENCE_GLITCH = b.comment("The visor loses its phase (two shifted copies, grain) while the quantum core decoheres. Off: only the warning.")
            .define("decoherence_glitch", true);
        SQUAD_HUD = b.comment("Squad panel and the edge markers of off-screen Wingmen while the quantum command link works.").define("squad_hud", true);
        ORDER_MARKERS = b.comment("World markers of your Wingmen's orders: hold points, suppression rings, focus brackets.").define("order_markers", true);
        KEY_LAYOUT = b.comment("Internal: the key layout this client's bindings were moved to (1 = the consolidated keys of 0.1.11.230).")
            .defineInRange("key_layout", 0, 0, 100);
        HOLO_TABLE_CELLS = b.comment("Terrain cells per side of the 3D holo table (more = finer, slower).")
            .defineInRange("holo_table_cells", 49, 25, 65);
        b.pop();
        b.push("tool_hud");
        TOOL_HUD_ANCHOR = b.comment("Where the Crop Analyzer and EU meter panels go. AUTO: beside the crosshair, moved clear of the chat.",
                "BELOW_CROSSHAIR is the old place (the chat can cover it).").defineEnum("anchor", ToolHudAnchor.AUTO);
        b.pop();
        b.push("layout");
        for (Panel panel : Panel.values()) {
            panel.x = b.defineInRange(panel.id + "_x", panel.defaultX, 0.0, 1.0);
            panel.y = b.defineInRange(panel.id + "_y", panel.defaultY, 0.0, 1.0);
        }
        b.pop();
        SPEC = b.build();
    }

    public static boolean loaded() { return SPEC.isLoaded(); }
    public static ToolHudAnchor toolHudAnchor() { return loaded() ? TOOL_HUD_ANCHOR.get() : ToolHudAnchor.AUTO; }
    public static boolean hudEnabled() { return !loaded() || HUD_ENABLED.get(); }
    /** For {@link HudInk#tone}: 0 for the colours of the field. */
    public static int tone() { return loaded() ? HUD_TONE.get().rgb : 0; }
    /** The colour of the calm half as it is seen. */
    public static int primary() { return tone() == 0 ? HudInk.REST : tone(); }
    public static HudFocus.Density hudDensity() { return loaded() ? HUD_DENSITY.get() : HudFocus.Density.ADAPTIVE; }
    public static float hudScale() { return loaded() ? HUD_SCALE.get().floatValue() : 1; }
    public static float hudOpacity() { return loaded() ? HUD_OPACITY.get().floatValue() : 1; }
    public static float hudMotion() { return loaded() ? HUD_MOTION.get().floatValue() : 1; }
    public static boolean outlines() { return !loaded() || ESP_OUTLINES.get(); }
    public static float holomapScale() { return loaded() ? HOLOMAP_SCALE.get().floatValue() : 1.0F; }
    public static boolean showCompass() { return !loaded() || SHOW_COMPASS.get(); }
    public static void setShowCompass(boolean on) { if (loaded()) { SHOW_COMPASS.set(on); SPEC.save(); } }
    public static boolean cameraRoll() { return !loaded() || FLIGHT_CAMERA_ROLL.get(); }
    public static boolean speedFov() { return !loaded() || FLIGHT_FOV.get(); }
    public static float dynamicChaseCam() { return loaded() ? DYNAMIC_CHASE_CAM.get().floatValue() : 1.0F; }
    public static boolean handArmorFirstPerson() { return !loaded() || HAND_ARMOR_FIRST_PERSON.get(); }
    public static boolean handArmorThirdPerson() { return !loaded() || HAND_ARMOR_THIRD_PERSON.get(); }
    public static void setHandArmor(boolean firstPerson, boolean thirdPerson) {
        if (!loaded()) return;
        HAND_ARMOR_FIRST_PERSON.set(firstPerson);
        HAND_ARMOR_THIRD_PERSON.set(thirdPerson);
        SPEC.save();
    }

    public static boolean coreAttachments() { return !loaded() || CORE_ATTACHMENTS.get(); }
    public static boolean photonFx() { return !loaded() || PHOTON_FX.get(); }
    public static boolean scanFx() { return !loaded() || SCAN_FX.get(); }
    public static boolean wingmanFx() { return !loaded() || WINGMAN_FX.get(); }
    public static boolean wingmanCallouts() { return !loaded() || WINGMAN_CALLOUTS.get(); }
    public static float wingmanEngineVolume() { return loaded() ? WINGMAN_ENGINE_VOLUME.get().floatValue() : 1; }
    public static float wingmanCalloutVolume() { return loaded() ? WINGMAN_CALLOUT_VOLUME.get().floatValue() : 1; }
    public static boolean wingmanEngineSound() { return !loaded() || WINGMAN_ENGINE_SOUND.get(); }
    /** 0.1.11.444: how much of the coherent field is drawn. */
    /** 0.1.11.470. */
    public static boolean bastionLamps() { return !loaded() || BASTION_LAMPS.get(); }
    public static LatticeView latticeView() { return loaded() ? LATTICE_VIEW.get() : LatticeView.ALL; }
    public static LatticeDetail latticeDetail() { return loaded() ? LATTICE_DETAIL.get() : LatticeDetail.AUTO; }
    public static FieldQuality.Level fieldQuality() { return loaded() ? FIELD_QUALITY.get() : FieldQuality.Level.AUTO; }
    public static float motionBlur() { return loaded() ? MOTION_BLUR.get().floatValue() : 1.0F; }
    /** Space bends the picture behind it. */
    public static boolean warpPost() { return !loaded() || WARP_POST.get(); }
    /** 0.1.11.68: the scale of the impact camera shake, 0..2. */
    public static float impactShake() { return loaded() ? IMPACT_SHAKE.get().floatValue() : 1.0F; }
    /** 0.1.11.68: the scale of the boost and brake FOV kick, 0..2. */
    public static float impactFov() { return loaded() ? IMPACT_FOV.get().floatValue() : 1.0F; }
    /** 0.1.11.454: recorded voices on the squad radio. */
    public static boolean wingmanRadioVoices() { return loaded() && WINGMAN_RADIO_VOICES.get(); }
    public static boolean wingmanVoice() { return loaded() && WINGMAN_VOICE.get(); }
    public static boolean wingmanCalloutSound() { return !loaded() || WINGMAN_CALLOUT_SOUND.get(); }
    public static void setCoreAttachments(boolean on) {
        if (!loaded()) return;
        CORE_ATTACHMENTS.set(on);
        SPEC.save();
    }

    public static boolean vaporEffects() { return !loaded() || VAPOR_EFFECTS.get(); }
    public static float vaporIntensity() { return loaded() ? VAPOR_INTENSITY.get().floatValue() : 1.0F; }
    public static boolean toolReach() { return !loaded() || TOOL_REACH.get(); }
    public static boolean bodyMotion() { return !loaded() || BODY_MOTION.get(); }
    public static boolean handheldModels() { return !loaded() || HANDHELD_MODELS.get(); }
    public static boolean muzzleFlash() { return !loaded() || MUZZLE_FLASH.get(); }
    /** Scale of weapon flashes and flares: 1, or 0.35 with reduced flashes. */
    public static float flashScale() { return loaded() && REDUCED_FLASHES.get() ? 0.35F : 1.0F; }
    public static float recoilCamera() { return loaded() ? RECOIL_CAMERA.get().floatValue() : 1.0F; }
    public static boolean beamTracers() { return !loaded() || BEAM_TRACERS.get(); }
    public static float jetpackVolume() { return loaded() ? JETPACK_VOLUME.get().floatValue() : 1.0F; }
    public static boolean jetpackCues() { return !loaded() || JETPACK_CUES.get(); }
    public static float machineVolume() { return loaded() ? MACHINE_VOLUME.get().floatValue() : 1.0F; }
    public static boolean machineAcoustics() { return !loaded() || MACHINE_ACOUSTICS.get(); }
    public static MachineStage.Quality machineMotion() { return loaded() ? MACHINE_MOTION.get() : MachineStage.Quality.FULL; }
    public static boolean machineSounds() { return !loaded() || MACHINE_SOUNDS.get(); }

    public static boolean nanoHud() { return !loaded() || NANO_HUD.get(); }
    public static boolean nanoRefraction() { return !loaded() || NANO_REFRACTION.get(); }
    public static float nanoFx() { return loaded() ? NANO_FX_INTENSITY.get().floatValue() : 1.0F; }
    public static boolean nanoHfJitter() { return !loaded() || NANO_HF_JITTER.get(); }
    public static boolean quantumHud() { return !loaded() || QUANTUM_HUD.get(); }
    public static Director.Wish suitUpStyle() { return loaded() ? SUIT_UP_STYLE.get() : Director.Wish.ADAPTIVE; }
    public static boolean visorBoot() { return !loaded() || VISOR_BOOT.get(); }
    public static float quantumFx() { return loaded() ? QUANTUM_FX_INTENSITY.get().floatValue() : 1.0F; }
    public static boolean decoherenceGlitch() { return !loaded() || DECOHERENCE_GLITCH.get(); }
    public static boolean squadHud() { return !loaded() || SQUAD_HUD.get(); }
    public static boolean orderMarkers() { return !loaded() || ORDER_MARKERS.get(); }
    /** Odd number of holo table cells per side (25..65). */
    public static int holoTableCells() { return loaded() ? HOLO_TABLE_CELLS.get() | 1 : 49; }
    public static boolean suitGlow() { return !loaded() || SUIT_GLOW.get(); }
    public static float suitGlowStrength() { return loaded() ? SUIT_GLOW_STRENGTH.get().floatValue() : 1.0F; }
    public static void setSuitGlow(boolean on) {
        if (!loaded()) return;
        SUIT_GLOW.set(on);
        SPEC.save();
    }
    public static boolean motionFx() { return !loaded() || MOTION_FX.get(); }
    public static boolean hitRipple() { return !loaded() || HIT_RIPPLE.get(); }
    public static boolean suitGimmicks() { return !loaded() || SUIT_GIMMICKS.get(); }
    public static boolean armoryFx() { return !loaded() || ARMORY_FX.get(); }
    public static boolean fxLod() { return !loaded() || FX_LOD.get(); }
    public static int fxBudget() { return loaded() ? FX_BUDGET.get() : 4; }
    public static boolean visorGlass() { return loaded() && VISOR_GLASS.get(); }
    public static void setVisorGlass(boolean on) {
        if (!loaded()) return;
        VISOR_GLASS.set(on);
        SPEC.save();
    }

    public static void save() {
        if (loaded()) SPEC.save();
    }
}
