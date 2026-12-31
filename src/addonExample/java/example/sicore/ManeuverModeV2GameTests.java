// SPDX-License-Identifier: Apache-2.0
package example.sicore;

import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTest verification suite for Special Maneuver Mode V2:
 * four-stage electromagnetic / metric-slipstream flight envelope, dual frame-core archetypes,
 * Slipstream coherence drain &amp; automatic Decoherence Collapse, 5x airborne mining penalty compensation,
 * pure-physics zero-damage Graviton Collapse Slam, Wingman 3D banked/pitched formation &amp; 50% phase-wake EU discount,
 * Momentum Tunneling &amp; Kinetic Discharge combos, V2 network codecs, and 4-language parity.
 */
@GameTestHolder(CoreExampleMod.ID)
@PrefixGameTestTemplate(false)
public final class ManeuverModeV2GameTests {
    private ManeuverModeV2GameTests() {}

    private static Class<?> common(String name) { return Round33GameTests.common(name); }
    private static Object call(Object target, String name, Object... args) { return Round33GameTests.call(target, name, args); }
    private static double d(Object o) { return ((Number) o).doubleValue(); }
    private static float f(Object o) { return ((Number) o).floatValue(); }

    private static void installCore(ItemStack piece, String coreId) {
        Class<?> coreCls = common("suit.core.FrameCore");
        Class<?> coresCls = common("suit.core.FrameCores");
        Object core = call(coreCls, "byId", coreId);
        call(coresCls, "install", piece, core);
        // Re-top energy in case Propulsion expanded max capacity to 100M EU
        if (piece.getItem() instanceof com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor armor) {
            armor.setEnergy(piece, armor.getMaxEnergy(piece));
        }
    }

    private static ItemStack armedQuantumChest(String coreId) {
        ItemStack chest = Round33GameTests.charged("armor/item_armor_quantum_chestplate");
        if (coreId != null) installCore(chest, coreId);
        ArmorFeatures.setEnabled(chest, "special_maneuver", true);
        return chest;
    }

    @GameTest(batch = "maneuver_v2_rules", template = "empty", timeoutTicks = 20)
    public static void fourStageFlightEnvelopeAndControls(GameTestHelper h) {
        Class<?> rules = common("suit.ManeuverRules");

        // 1. Four-stage speed envelope & dual frame-core differentiation
        double gravTop = d(call(rules, "topSpeed", true, false, false));
        double stdTop = d(call(rules, "topSpeed", false, false, false));
        double propTop = d(call(rules, "topSpeed", false, true, false));
        double slipTop = d(call(rules, "topSpeed", false, true, true));
        h.assertTrue(gravTop == 3.2 && stdTop == 4.5 && propTop == 5.5 && slipTop == 8.8,
            "unexpected speed envelope: " + gravTop + ", " + stdTop + ", " + propTop + ", " + slipTop);

        // Phase breach hysteresis (on at 3.2, re-arm below 2.88)
        h.assertTrue(!(boolean) call(rules, "breached", false, 3.19), "3.19 should not breach");
        h.assertTrue((boolean) call(rules, "breached", false, 3.20), "3.20 must breach");
        h.assertTrue((boolean) call(rules, "breached", true, 2.95), "2.95 stays breached");
        h.assertTrue(!(boolean) call(rules, "breached", true, 2.85), "2.85 re-arms sub-breach");

        // Slipstream ignition gates on Propulsion core, speed >= 2.72, coherence >= 12, not decoherent
        h.assertTrue((boolean) call(rules, "canIgniteSlipstream", true, false, 3.4, 40F, false), "Propulsion should ignite slipstream");
        h.assertTrue(!(boolean) call(rules, "canIgniteSlipstream", false, false, 3.4, 40F, false), "Standard core cannot ignite slipstream");
        h.assertTrue(!(boolean) call(rules, "canIgniteSlipstream", true, true, 3.4, 40F, false), "Graviton cannot ignite slipstream");
        h.assertTrue(!(boolean) call(rules, "canIgniteSlipstream", true, false, 1.5, 40F, false), "Too slow to ignite slipstream");
        h.assertTrue(!(boolean) call(rules, "canIgniteSlipstream", true, false, 3.4, 5F, false), "Low coherence cannot ignite");
        h.assertTrue(!(boolean) call(rules, "canIgniteSlipstream", true, false, 3.4, 40F, true), "Decoherent core cannot ignite");

        // 2. Palm Electromagnetic Air-Brake stops 5.5 b/t within ~16 ticks
        Vec3 v = new Vec3(0, 0, 5.5);
        int ticks = 0;
        while (v.lengthSqr() > 0 && ticks < 30) {
            v = (Vec3) call(rules, "applyAirBrake", v);
            ticks++;
        }
        h.assertTrue(v.lengthSqr() == 0 && ticks <= 18, "Air-Brake should halt 5.5 b/t in <=18 ticks, took " + ticks);

        // 3. Unloaded-chunk soft speed buffer & Geodesic Autopilot PD terrain-clearance lift
        h.assertTrue(d(call(rules, "chunkBufferLimit", 8.8, 3)) == 8.8, "3 loaded chunks ahead keeps full speed");
        h.assertTrue(d(call(rules, "chunkBufferLimit", 8.8, 1)) <= 2.2, "1 chunk ahead buffers softly");
        h.assertTrue(d(call(rules, "chunkBufferLimit", 8.8, 0)) <= 0.9, "unloaded chunk ahead caps to safe crawl");
        double climbVy = d(call(rules, "autopilotVertical", 80.0, 80.0, 78.0, 0.0));
        h.assertTrue(climbVy > 0.4, "Autopilot must lift over terrain at Y=78 when flying at Y=80, vy=" + climbVy);

        // 4. True 3D G-load, radar terrain warning, frame-rate-independent expAlpha & 512m speed-of-sound delay
        float levelG = f(call(rules, "gLoad", new Vec3(0, 0, 4.0), new Vec3(0, 0, 4.0)));
        float turnG = f(call(rules, "gLoad", new Vec3(0, 0, 4.5), new Vec3(1.2, 0.4, 4.3)));
        h.assertTrue(Math.abs(levelG - 1.0F) < 0.02F && turnG > 4.0F, "G-load: level=" + levelG + ", turn=" + turnG);
        h.assertTrue((int) call(rules, "terrainWarning", 4.0, 4.0, -0.6) == 2, "fast low dive must trigger PULL UP (2)");
        h.assertTrue((int) call(rules, "terrainWarning", 60.0, 4.0, 0.0) == 0, "high altitude must be clear (0)");

        float a16 = f(call(rules, "expAlpha", 8.0F, 0.016F));
        float a8 = f(call(rules, "expAlpha", 8.0F, 0.008F));
        float twoStep8 = 1.0F - (1.0F - a8) * (1.0F - a8);
        h.assertTrue(Math.abs(a16 - twoStep8) < 1.0E-5F, "expAlpha must be frame-rate independent: " + a16 + " vs " + twoStep8);

        int delay300 = (int) call(rules, "soundDelayTicks", 300.0);
        float vol100 = f(call(rules, "distantThunderVolume", 100.0));
        float vol450 = f(call(rules, "distantThunderVolume", 450.0));
        float pitch450 = f(call(rules, "distantThunderPitch", 450.0));
        h.assertTrue(delay300 >= 15 && delay300 <= 18, "300m acoustic delay ~16 ticks: " + delay300);
        h.assertTrue(vol100 > vol450 && vol450 > 0F && pitch450 < 0.75F, "distant thunder must attenuate and low-pass");
        h.succeed();
    }

    @GameTest(batch = "maneuver_v2_server", template = "empty", timeoutTicks = 40)
    public static void slipstreamCoherenceDrainAndDecoherenceCollapse(GameTestHelper h) throws Exception {
        Class<?> mm = common("suit.ManeuverMode");
        Class<?> rules = common("suit.ManeuverRules");
        Class<?> qCore = common("suit.quantum.QuantumCore");
        byte flagSlip = (byte) rules.getField("FLAG_SLIPSTREAM").get(null);

        ServerPlayer player = Round33GameTests.survivalPlayer(h);
        Vec3 start = h.absoluteVec(new Vec3(4.5, 6.0, 4.5));
        player.teleportTo(start.x, start.y, start.z);
        player.setOnGround(false);

        // 1. Graviton chestplate cannot engage Metric Slipstream on the server
        player.setItemSlot(EquipmentSlot.CHEST, armedQuantumChest("graviton"));
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        call(mm, "handleControl", player, flagSlip, 3.0F, 0F);
        h.assertTrue(!(boolean) call(mm, "inSlipstream", player), "Graviton core must reject slipstream");

        // 2. Propulsion chestplate engages Metric Slipstream, drains Coherence, and collapses into Decoherence at 0
        player.setItemSlot(EquipmentSlot.CHEST, armedQuantumChest("propulsion"));
        Object qs = call(qCore, "state", player);
        qs.getClass().getField("coherence").setFloat(qs, 20.0F);
        qs.getClass().getField("decoherentTicks").setInt(qs, 0);

        call(mm, "handleControl", player, flagSlip, 5.2F, 12.0F);
        h.assertTrue((boolean) call(mm, "inSlipstream", player), "Propulsion core with 20 coherence must ignite slipstream");

        // Prime lastPos then simulate 45 ticks of high-speed slipstream flight (0.5 coherence/tick -> 20 coherence spent in 40 ticks)
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        for (int t = 0; t < 45; t++) {
            player.tickCount++;
            player.setPos(player.getX(), player.getY(), player.getZ() + 0.1);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
            if (!(boolean) call(mm, "inSlipstream", player)) break;
        }
        int decTicks = qs.getClass().getField("decoherentTicks").getInt(qs);
        h.assertTrue(!(boolean) call(mm, "inSlipstream", player) && decTicks > 0,
            "Exhausting coherence must collapse slipstream and trigger decoherence lock, decTicks=" + decTicks);

        Round33GameTests.remove(player);
        h.succeed();
    }

    @GameTest(batch = "maneuver_v2_server", template = "empty", timeoutTicks = 20)
    public static void hoverAirborneBreakSpeedCompensation(GameTestHelper h) {
        ServerPlayer player = Round33GameTests.survivalPlayer(h);
        BlockPos stonePos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());

        player.setItemSlot(EquipmentSlot.CHEST, armedQuantumChest(null));
        player.setOnGround(false);
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;

        PlayerEvent.BreakSpeed airborneEvt = new PlayerEvent.BreakSpeed(player, Blocks.STONE.defaultBlockState(), 2.0F, stonePos);
        NeoForge.EVENT_BUS.post(airborneEvt);
        h.assertTrue(Math.abs(airborneEvt.getNewSpeed() - 10.0F) < 0.01F,
            "Airborne maneuver hover must compensate 5x break speed: got " + airborneEvt.getNewSpeed());

        player.setOnGround(true);
        PlayerEvent.BreakSpeed groundedEvt = new PlayerEvent.BreakSpeed(player, Blocks.STONE.defaultBlockState(), 2.0F, stonePos);
        NeoForge.EVENT_BUS.post(groundedEvt);
        h.assertTrue(Math.abs(groundedEvt.getNewSpeed() - 2.0F) < 0.01F,
            "Grounded player break speed must not be multiplied: got " + groundedEvt.getNewSpeed());

        Round33GameTests.remove(player);
        h.succeed();
    }

    @GameTest(batch = "maneuver_v2_slam", template = "empty", timeoutTicks = 40)
    public static void gravitonCollapseSlamPurePhysicsZeroDamage(GameTestHelper h) {
        Class<?> wave = common("suit.LandingShockwave");
        Class<?> linkage = common("armory.WingmanLinkage");

        ServerPlayer lander = Round33GameTests.survivalPlayer(h);
        lander.setItemSlot(EquipmentSlot.CHEST, armedQuantumChest("graviton"));
        Vec3 at = h.absoluteVec(new Vec3(8.5, 2.0, 8.5));
        lander.teleportTo(at.x, at.y, at.z);

        Zombie nearZombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(11.0, 2.0, 8.5));
        // 7.2 blocks away: outside normal 5.5-block landing shockwave, inside 8.5+ block Graviton Slam!
        Mob outerPig = h.spawnWithNoFreeWill(EntityType.PIG, new Vec3(8.5, 2.0, 15.7));
        Mob farSheep = h.spawnWithNoFreeWill(EntityType.SHEEP, new Vec3(8.5, 2.0, 20.5));
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new Vec3(7.5, 2.0, 8.5));
        ServerPlayer otherPlayer = Round33GameTests.survivalPlayer(h);
        otherPlayer.teleportTo(at.x - 1.5, at.y, at.z);
        LivingEntity ownWingman = (LivingEntity) Round1102GameTests.wingman(h, lander, new Vec3(8.5, 2.0, 10.5));
        ownWingman.teleportTo(at.x, at.y, at.z + 2.0);

        for (LivingEntity e : new LivingEntity[]{nearZombie, outerPig, farSheep, stand, ownWingman}) e.setDeltaMovement(Vec3.ZERO);
        otherPlayer.setDeltaMovement(Vec3.ZERO);
        float zHp = nearZombie.getHealth(), pHp = outerPig.getHealth();

        int launched = (Integer) call(wave, "gravitonSlam", lander, 22.0);
        h.assertTrue(launched == 2, "Graviton Slam should launch both nearZombie and outerPig (7.2m), got " + launched);
        h.assertTrue(nearZombie.getDeltaMovement().x > 0.4 && nearZombie.getDeltaMovement().y > 0.2,
            "nearZombie must launch east & up: " + nearZombie.getDeltaMovement());
        h.assertTrue(outerPig.getDeltaMovement().z > 0.12 && outerPig.getDeltaMovement().y > 0.15,
            "outerPig at 7.2m must launch south & up: " + outerPig.getDeltaMovement());
        h.assertTrue(nearZombie.getHealth() == zHp && outerPig.getHealth() == pHp && nearZombie.hurtTime == 0 && outerPig.hurtTime == 0,
            "Graviton Slam must be 100% pure physics with ZERO damage");
        h.assertTrue(farSheep.getDeltaMovement().lengthSqr() == 0 && stand.getDeltaMovement().lengthSqr() == 0
            && otherPlayer.getDeltaMovement().lengthSqr() == 0 && ownWingman.getDeltaMovement().lengthSqr() == 0,
            "Spared or out-of-range entities must not move");
        h.assertTrue(call(linkage, "focus", lander, 32.0) == nearZombie,
            "Graviton Slam must mark launched hostile creature for escorting Wingmen");

        ownWingman.discard();
        Round33GameTests.remove(otherPlayer);
        Round33GameTests.remove(lander);
        h.succeed();
    }

    @GameTest(batch = "maneuver_v2_wingman", template = "empty", timeoutTicks = 20)
    public static void wingman3DSlipstreamEscortAndWakeDiscount(GameTestHelper h) {
        Class<?> wf = common("armory.WingmanFlight");

        // 1. Escort speed ceiling scales past 8.8 b/t in phase wake & EU speed cost gets 50% wake discount
        double capSlip = d(call(wf, "slipstreamCap", 8.8, 0.9, true));
        h.assertTrue(capSlip >= 11.0 && capSlip <= 11.5, "Wingman slipstream cap must exceed 8.8 b/t owner speed: " + capSlip);
        double normalCost = d(call(wf, "speedCost", 7.0, 0.9));
        double wakeCost = d(call(wf, "wakeSpeedCost", 7.0, 0.9, true));
        h.assertTrue(normalCost > 0 && Math.abs(wakeCost - normalCost * 0.5) < 1.0E-4,
            "Phase wake must grant exact 50% EU speed-cost discount: " + wakeCost + " vs " + normalCost);

        // 2. 3D bank roll tilts left/right slots asymmetrically in Y; Air-Brake scatter fans outward & forward
        Vec3 owner = new Vec3(0, 100, 0);
        Vec3 fastFwd = new Vec3(0, 0, 5.0);
        Vec3 leftFlat = (Vec3) call(wf, "place3D", owner, 0F, fastFwd, 0F, 0, 1.0, 0F);
        Vec3 rightFlat = (Vec3) call(wf, "place3D", owner, 0F, fastFwd, 0F, 1, 1.0, 0F);
        Vec3 leftBanked = (Vec3) call(wf, "place3D", owner, 0F, fastFwd, 35F, 0, 1.0, 0F);
        Vec3 rightBanked = (Vec3) call(wf, "place3D", owner, 0F, fastFwd, 35F, 1, 1.0, 0F);
        h.assertTrue(Math.abs(leftFlat.y - rightFlat.y) < 1.0E-4 && Math.abs(leftBanked.y - rightBanked.y) > 1.2,
            "35-deg bank roll must tilt V-formation wings in 3D Y: " + leftBanked.y + " vs " + rightBanked.y);

        Vec3 leftScattered = (Vec3) call(wf, "place3D", owner, 0F, fastFwd, 0F, 0, 1.0, 1.0F);
        h.assertTrue(Math.abs(leftScattered.x) > Math.abs(leftFlat.x) + 1.0 && leftScattered.z > leftFlat.z + 3.0,
            "Air-Brake scatter must fan Wingmen wider and forward: " + leftFlat + " -> " + leftScattered);
        h.succeed();
    }

    /**
     * The jump and the target behind it take 36 blocks, up to three chunks past the one of the test. 0.1.11.450: the test waits until they
     * tick. It asked for one of them only, and found the target when the batch before it had left the others loaded.
     */
    @GameTest(batch = "maneuver_v2_combos", template = "empty", timeoutTicks = 200)
    public static void momentumTunnelingAndKineticDischargeCombos(GameTestHelper h) {
        BlockPos from = BlockPos.containing(h.absoluteVec(new Vec3(4.5, 6.0, 2.5)));
        for (int i = 1; i <= 3; i++) h.getLevel().setChunkForced(from.getX() >> 4, (from.getZ() >> 4) + i, true);
        h.startSequence()
            .thenWaitUntil(() -> { for (int i = 1; i <= 3; i++) h.assertTrue(h.getLevel().isPositionEntityTicking(from.offset(0, 0, 16 * i)), "chunk " + i + " does not tick yet"); })
            .thenExecute(() -> {
                try { tunnelThenDischarge(h); }
                catch (RuntimeException e) { throw e; }
                catch (Exception e) { throw new IllegalStateException(e); }
                finally { for (int i = 1; i <= 3; i++) h.getLevel().setChunkForced(from.getX() >> 4, (from.getZ() >> 4) + i, false); }
            })
            .thenSucceed();
    }

    private static void tunnelThenDischarge(GameTestHelper h) throws Exception {
        Class<?> mm = common("suit.ManeuverMode");
        Class<?> rules = common("suit.ManeuverRules");
        Class<?> qCore = common("suit.quantum.QuantumCore");
        Class<?> qActions = common("suit.quantum.QuantumActions");
        Class<?> coreEvents = common("suit.core.CoreEvents");
        byte flagSlip = (byte) rules.getField("FLAG_SLIPSTREAM").get(null);
        byte flagBrake = (byte) rules.getField("FLAG_AIR_BRAKE").get(null);

        ServerPlayer player = Round33GameTests.survivalPlayer(h);
        ItemStack chest = armedQuantumChest("propulsion");
        ItemStack boots = Round33GameTests.charged("armor/item_armor_quantum_boots");
        h.assertTrue(Round33GameTests.install(boots, "phase_jump_drive"), "phase_jump_drive must install on quantum boots");
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;

        Vec3 origin = h.absoluteVec(new Vec3(4.5, 6.0, 2.5));
        player.teleportTo(origin.x, origin.y, origin.z);
        player.setYRot(0F);
        player.setXRot(0F);
        player.setOnGround(false);

        Object qs = call(qCore, "state", player);
        qs.getClass().getField("coherence").setFloat(qs, 100.0F);
        call(mm, "handleControl", player, flagSlip, 6.0F, 0F);
        h.assertTrue((boolean) call(qActions, "momentumTunnelingReady", player), "Momentum Tunneling should be ready in slipstream");

        // Trigger Quantum Blink via request() and verify +Z teleport + preserved high-speed momentum
        Object nanoKeys = call(common("suit.nano.NanoSuit"), "state", player);
        Object blinkUnit = call(common("suit.UnitRef"), "byKey", "phase_jump_drive");
        call(qActions, "request", player, nanoKeys, blinkUnit, Vec3.ZERO);
        h.assertTrue(player.getZ() > origin.z + 6.0, "Momentum Tunneling blink must jump forward along +Z");
        h.assertTrue(player.getDeltaMovement().z >= 3.2,
            "Momentum Tunneling must preserve high-speed forward velocity across blink: " + player.getDeltaMovement());

        // Arm high-speed Air-Brake -> Kinetic Discharge window -> CoreEvents.discharge forward shockcone
        call(mm, "handleControl", player, flagBrake, 5.8F, 0F);
        // Place hostile zombie 9.2 blocks ahead along +Z (outside default 6.5m radial discharge, inside ~11.5m forward shockcone!)
        Zombie coneTarget = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 6.0, (player.getZ() - h.absoluteVec(Vec3.ZERO).z) + 9.2));
        coneTarget.teleportTo(player.getX(), player.getY(), player.getZ() + 9.2);
        coneTarget.setDeltaMovement(Vec3.ZERO);
        float hpBefore = coneTarget.getHealth();
        boolean known = h.getLevel().getEntity(coneTarget.getId()) == coneTarget;   // a chunk that is only just loaded does not show its entities yet

        call(coreEvents, "discharge", player);
        h.assertTrue(coneTarget.getHealth() < hpBefore || coneTarget.getDeltaMovement().z > 0.3,
            "Kinetic Discharge forward shockcone must strike target at 9.2m ahead; the world knows the target: " + known + ", jumped " + (player.getZ() - origin.z));
        h.assertTrue(f(call(mm, "consumeKineticDischarge", player)) == 0F,
            "Kinetic Discharge window must be consumed once");

        coneTarget.discard();
        Round33GameTests.remove(player);
    }

    @SuppressWarnings("unchecked")
    @GameTest(batch = "maneuver_v2_data", template = "empty", timeoutTicks = 20)
    public static void v2PacketsAndFourLanguageParity(GameTestHelper h) throws Exception {
        // 1. Round-trip V2 packet codecs
        for (Object[] spec : new Object[][]{
            {"suit.SuitPackets$ManeuverControl", new Object[]{(byte) 0x15, 6.4F, -24.5F}},
            {"suit.SuitPackets$ManeuverV2State", new Object[]{77, (byte) 0x09, 7.8F, 18.0F}},
            {"suit.SuitPackets$PhaseTransitCue", new Object[]{77, 100.5F, 180.0F, -42.25F, 0.0F, 0.2F, 0.98F, (byte) 1}}
        }) {
            Class<?> cls = common((String) spec[0]);
            Object msg = cls.getConstructors()[0].newInstance((Object[]) spec[1]);
            StreamCodec<ByteBuf, Object> codec = (StreamCodec<ByteBuf, Object>) cls.getField("CODEC").get(null);
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            codec.encode(buf, msg);
            Object decoded = codec.decode(buf);
            h.assertTrue(msg.equals(decoded), cls.getSimpleName() + " codec mismatch: " + msg + " -> " + decoded);
        }

        // 2. Verify all 10 new HUD & combo localization keys across all 4 languages + 3 GuideME manuals
        String[] keys = {
            "hud.mio_icif.flight.mode.breach",
            "hud.mio_icif.flight.mode.slipstream",
            "hud.mio_icif.flight.mode.graviton",
            "hud.mio_icif.flight.slock",
            "hud.mio_icif.flight.autopilot",
            "hud.mio_icif.flight.buffer",
            "hud.mio_icif.flight.terrain",
            "hud.mio_icif.flight.pull_up",
            "hud.mio_icif.quantum.combo.momentum",
            "hud.mio_icif.quantum.combo.kinetic"
        };
        List<String> missing = new ArrayList<>();
        for (String lang : new String[]{"en_us", "zh_cn", "ja_jp", "ru_ru"}) {
            String json = Round33GameTests.resource("/assets/mio_icif/lang/" + lang + ".json");
            if (json == null) { missing.add(lang + ".json"); continue; }
            for (String k : keys) {
                if (!json.contains("\"" + k + "\"")) missing.add(lang + ":" + k);
            }
        }
        for (String[] manual : new String[][]{
            {"suit/maneuver_mode.md", "Metric Slipstream"},
            {"_zh_cn/suit/maneuver_mode.md", "曲率滑流"},
            {"_ja_jp/suit/maneuver_mode.md", "曲率スリップストリーム"}
        }) {
            String md = Round33GameTests.resource("/assets/mio_icif/guides/mio_icif/manual/" + manual[0]);
            if (md == null || !md.contains(manual[1])) missing.add("manual:" + manual[0]);
        }
        h.assertTrue(missing.isEmpty(), "Missing V2 lang/manual entries: " + missing);
        h.succeed();
    }
}
