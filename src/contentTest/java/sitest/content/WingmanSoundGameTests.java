package sitest.content;

import com.miophas.singularity_iteration.common.armory.WingmanCallouts;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Kind;
import com.miophas.singularity_iteration.common.armory.WingmanCallouts.Line;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanSuitSynergy;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import sitest.content.CombatSoundGameTests.Ear;

/** 0.1.11.454: what happens to the body of a Wingman is heard as what it is: a blow, a part that fails, the end of a rescue, a repair. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanSoundGameTests {
    private WingmanSoundGameTests() {}

    private static Object call(Object on, String name, Class<?>[] types, Object... with) {
        try {
            Method method = (on instanceof Class<?> c ? c : on.getClass()).getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(on instanceof Class<?> ? null : on, with);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    private static String id(Supplier<SoundEvent> sound) { return sound.get().getLocation().toString(); }

    /** A cut rings, a fist is dull, fire hisses; frost and hunger are no blows; and nobody cries out. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "wingman_sound_1")
    public static void everyBlowIsHeardAsWhatItIs(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        w.setNoAi(true);
        Zombie fist = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 8.5), 20, true), sword = WingmanMeleeGameTests.husk(h, new Vec3(14.5, 2, 8.5), 20, true);
        sword.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        var from = h.getLevel().damageSources();
        Map<DamageSource, Supplier<SoundEvent>> cases = new LinkedHashMap<>();
        cases.put(from.mobAttack(sword), mio_icif_sounds.WINGMAN_HIT_BLADE);
        cases.put(from.cactus(), mio_icif_sounds.WINGMAN_HIT_BLADE);
        cases.put(from.mobAttack(fist), mio_icif_sounds.WINGMAN_HIT_SHOT);
        cases.put(from.fall(), mio_icif_sounds.WINGMAN_HIT_SHOT);
        cases.put(from.mobProjectile(fist, sword), mio_icif_sounds.WINGMAN_HIT_SHOT);
        cases.put(from.explosion(null, null), mio_icif_sounds.WINGMAN_HIT_BLAST);
        cases.put(from.lava(), mio_icif_sounds.WINGMAN_HIT_HEAT);
        cases.put(from.lightningBolt(), mio_icif_sounds.WINGMAN_HIT_SHOCK);
        cases.put(from.sonicBoom(fist), mio_icif_sounds.WINGMAN_HIT_SHOCK);
        cases.put(from.freeze(), null);
        cases.put(from.wither(), null);
        cases.put(from.inWall(), null);
        try (Ear ear = new Ear(h)) {
            cases.forEach((source, sound) -> {
                SoundEvent heard = (SoundEvent) call(w, "getHurtSound", new Class<?>[] {DamageSource.class}, source);
                h.assertTrue(heard == (sound == null ? null : sound.get()), source.getMsgId() + " sounds like " + (heard == null ? null : heard.getLocation()));
            });
            // and in the world: one blow, one sound
            w.setHealth(w.getMaxHealth());
            h.assertTrue(w.hurt(from.mobAttack(sword), 0.5F), "the blow does not land");
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_HIT_BLADE) == 1 && ear.count(SoundEvents.GENERIC_HURT) == 0 && ear.count(SoundEvents.PLAYER_HURT) == 0, "heard: " + ear.heard);
            ear.heard.clear();
            w.invulnerableTime = 0;
            w.hurt(from.explosion(null, null), 10_000);
            h.assertTrue(ear.count(SoundEvents.GENERIC_DEATH) == 0 && ear.count(mio_icif_sounds.WINGMAN_FAULT_CORE) >= 1, "shot down: " + ear.heard);
        } finally {
            WingmanMeleeGameTests.end(h, owner, List.of(fist, sword), w);
        }
        h.succeed();
    }

    /** Every part has its own end, and has it once, however long the beating goes on. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "wingman_sound_2")
    public static void aPartFailsOnceWithItsOwnSound(GameTestHelper h) throws ReflectiveOperationException {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        w.setNoAi(true);
        var field = w.frame.getClass().getDeclaredField("frame");
        field.setAccessible(true);
        Frame frame = (Frame) field.get(w.frame);
        var from = h.getLevel().damageSources();
        try (Ear ear = new Ear(h)) {
            var sounds = Map.of(Frame.Part.LEFT, mio_icif_sounds.WINGMAN_FAULT_THRUST, Frame.Part.RIGHT, mio_icif_sounds.WINGMAN_FAULT_THRUST, Frame.Part.CORE, mio_icif_sounds.WINGMAN_FAULT_CORE,
                Frame.Part.EYES, mio_icif_sounds.WINGMAN_FAULT_EYES, Frame.Part.ARMS, mio_icif_sounds.WINGMAN_FAULT_ARMS, Frame.Part.LINK, mio_icif_sounds.WINGMAN_FAULT_LINK);
            Runnable blow = () -> call(w.frame, "hit", new Class<?>[] {DamageSource.class, float.class}, from.explosion(null, null), 0.2F);
            for (Frame.Part part : Frame.Part.values()) {
                // whether the blow lands on it or only shakes it: the last bit goes, and the others hold
                for (Frame.Part p : Frame.Part.values()) frame.worn(p, p == part ? Frame.FAILS - 0.001 : 0);
                ear.heard.clear();
                blow.run();
                h.assertTrue(frame.failed(part) && ear.heard.equals(List.of(id(sounds.get(part)))), part + " fails with " + ear.heard);
                for (Frame.Part p : Frame.Part.values()) if (p != part) frame.worn(p, 0);
                ear.heard.clear();
                blow.run();
                h.assertTrue(ear.heard.isEmpty(), part + " fails again: " + ear.heard);
            }
            for (Frame.Part p : Frame.Part.values()) frame.worn(p, Frame.FAILS - 0.001);
            blow.run();
            h.assertTrue(ear.heard.size() == 5 && Set.copyOf(ear.heard).size() == 5, "everything at once: " + ear.heard);
        } finally {
            WingmanMeleeGameTests.end(h, owner, List.of(), w);
        }
        h.succeed();
    }

    /** The hook opens when the work is done, not when the line tears; one that sits on the ground was set down once. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "wingman_sound_3")
    public static void theEndOfARescueIsHeard(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity a = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 6, 6.5)), b = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 6.5));
        a.setNoAi(true);
        b.setNoAi(true);
        call(b, "setState", new Class<?>[] {byte.class}, WingmanEntity.DOWNED);
        Class<?>[] none = {}, one = {WingmanEntity.class}, world = {ServerLevel.class};
        try (Ear ear = new Ear(h)) {
            call(a.tow, "grab", one, b);
            h.assertTrue(ear.heard.equals(List.of(id(mio_icif_sounds.WINGMAN_CATCH))), "caught: " + ear.heard);
            call(a.tow, "release", none);
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_RELEASE) == 1 && ear.heard.size() == 2, "let go: " + ear.heard);
            call(a.tow, "release", none);      // nobody is on it any more
            for (int i = 0; i < 5; i++) call(b.tow, "sit", world, h.getLevel());
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_GROUND) == 1 && ear.heard.size() == 3, "set down: " + ear.heard);
            ear.heard.clear();
            call(a.tow, "grab", one, b);
            call(a.tow, "letGo", none);
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_RELEASE) == 0, "a torn line: " + ear.heard);
            call(b.tow, "sit", world, h.getLevel());
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_GROUND) == 1, "the second time: " + ear.heard);
        } finally {
            WingmanMeleeGameTests.end(h, owner, List.of(), a, b);
        }
        h.succeed();
    }

    /** A repair in the field takes many seconds; one hears it begin. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "wingman_sound_4")
    public static void aPatchIsHeardWhenItBegins(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        w.setNoAi(true);
        w.setItemSlot(EquipmentSlot.CHEST, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armor/item_armor_quantum_chestplate"))));
        Runnable mend = () -> call(WingmanSuitSynergy.class, "tickSelfRepair", new Class<?>[] {WingmanEntity.class, ServerLevel.class}, w, h.getLevel());
        try (Ear ear = new Ear(h)) {
            mend.run();
            h.assertTrue(ear.heard.isEmpty(), "a whole one is patched: " + ear.heard);
            for (int i = 0; i < 6; i++, w.tickCount += 20) { w.setHealth(2); mend.run(); }
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_PATCH) == 1, "one repair: " + ear.heard);
            w.tickCount += 200;
            w.setHealth(2);
            mend.run();
            h.assertTrue(ear.count(mio_icif_sounds.WINGMAN_PATCH) == 2, "the next one: " + ear.heard);
        } finally {
            WingmanMeleeGameTests.end(h, owner, List.of(), w);
        }
        h.succeed();
    }

    /** A suit that was shot down is opened, mended and tried in its bay; the whole ones beside it are silent, and so is a full battery. */
    @GameTest(template = "reactor_loop", batch = "wingman_sound_5", timeoutTicks = 900)
    public static void aRepairInTheBayIsHeard(GameTestHelper h) {
        ArmoryHallGameTests.build(h, Direction.NORTH);
        ServerPlayer p = ArmoryHallGameTests.owner(h);
        List<String> work = new ArrayList<>();
        Ear ear = new Ear(h);
        Supplier<List<String>> heard = () -> ear.heard.stream().filter(s -> s.startsWith("mio_icif:wingman.service.")).map(s -> s.substring(25)).toList();
        h.startSequence().thenIdle(25).thenExecute(() -> ArmoryHallGameTests.armory(h, p)).thenIdle(120).thenExecute(() -> {
            h.assertTrue(heard.get().isEmpty(), "a whole suit is worked on: " + heard.get());
            mio_icif_armory armory = h.getBlockEntity(new net.minecraft.core.BlockPos(1, 2, 10));
            call(armory, "startRepair", new Class<?>[] {int.class, int.class}, ArmoryHallGameTests.SET, 500);
        }).thenIdle(640).thenExecute(() -> {
            work.addAll(heard.get());
            ear.close();
            ArmoryHallGameTests.leave(h, p);
            h.assertTrue(work.size() >= 7 && work.subList(0, 3).equals(List.of("clamp", "panel", "extract")) && work.subList(work.size() - 3, work.size()).equals(List.of("fit", "test", "clear"))
                && work.subList(3, work.size() - 3).stream().allMatch("weld"::equals), "the work: " + work);
        }).thenSucceed();
    }

    /** The line of the one that took over names whose guard it was: the client needs the number for the voice. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aReliefNamesWhoseGuardItWas(GameTestHelper h) {
        for (int who = 1; who <= 6; who++) {
            Component name = (Component) call(WingmanCallouts.class, "unit", new Class<?>[] {int.class}, who);
            Line line = new Line(Component.translatable(Kind.RELIEF.key(), "W2", name), false, Kind.RELIEF.ordinal(), 2, 5);
            h.assertTrue(line.other() == (who <= 4 ? who : 0), who + " is read as " + line.other());
        }
        h.assertTrue(new Line(Component.literal("W3"), false, Kind.RELIEF.ordinal(), 2, 5).other() == 0, "a number out of nowhere");
        h.assertTrue(new Line(Component.translatable(Kind.DOWN.key(), "W2", Component.literal("1")), true, Kind.DOWN.ordinal(), 2, 5).other() == 0, "a time is no number");
        h.succeed();
    }
}
