package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmorShowcaseBlockEntity;
import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanStrikes.Action;
import com.miophas.singularity_iteration.common.armory.WingmanTension;
import com.miophas.singularity_iteration.common.item.tools.mio_icif_rocket_entity;
import com.miophas.singularity_iteration.common.registry.mio_icif_sounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.453: what strikes, bursts, or is put on the stand is heard with its own sound, once, and with none of the borrowed ones. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class CombatSoundGameTests {
    private CombatSoundGameTests() {}

    /** Writes down what sounds within the bounds of a test, until it is closed. */
    private static final class Ear implements AutoCloseable {
        final List<String> heard = new ArrayList<>();
        private final Consumer<PlayLevelSoundEvent.AtPosition> listener;

        Ear(GameTestHelper h) {
            AABB here = h.getBounds().inflate(4);
            listener = event -> {
                if (event.getLevel() == h.getLevel() && event.getSound() != null && here.contains(event.getPosition())) heard.add(event.getSound().value().getLocation().toString());
            };
            NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        }

        long count(Supplier<SoundEvent> sound) { return count(sound.get()); }
        long count(SoundEvent sound) { return heard.stream().filter(sound.getLocation().toString()::equals).count(); }
        @Override public void close() { NeoForge.EVENT_BUS.unregister(listener); }
    }

    /** Five notes, each one a sound of its own; a blow that fills several steps sounds the last of them. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void theSquadLinkClimbs(GameTestHelper h) {
        h.assertTrue(mio_icif_sounds.COMBAT_LINK.size() == WingmanTension.LINKS, mio_icif_sounds.COMBAT_LINK.size() + " notes");
        var names = new HashSet<ResourceLocation>();
        for (var note : mio_icif_sounds.COMBAT_LINK) names.add(note.get().getLocation());
        h.assertTrue(names.size() == WingmanTension.LINKS, "the same note twice: " + names);
        List<Integer> steps = new ArrayList<>();
        for (int charge = 0; charge < 100; charge += 4) {   // one combo blow after the other
            int step = WingmanTension.chargeCue(charge, charge + 4);
            if (step > 0) steps.add(step);
        }
        h.assertTrue(steps.equals(List.of(1, 2, 3, 4, 5)), "the steps on the way: " + steps);
        h.assertTrue(WingmanTension.chargeCue(10, 70) == 3 && WingmanTension.chargeCue(100, 60) == 0 && WingmanTension.chargeCue(100, 104) == 0, "jumps and losses");
        h.succeed();
    }

    /** Fist, foot, blade, a heavy blow: which of them sounds how. */
    @GameTest(template = "arena", timeoutTicks = 20, batch = "combat_sound_1")
    public static void everyBlowHasItsSound(GameTestHelper h) throws ReflectiveOperationException {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        w.setNoAi(true);
        Zombie z = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 8.5), 1000, true);
        var part = WingmanEntity.class.getDeclaredField("melee");
        part.setAccessible(true);
        Object melee = part.get(w);
        var blow = melee.getClass().getDeclaredMethod("blowSound", LivingEntity.class, Action.class, boolean.class);
        var draw = melee.getClass().getDeclaredMethod("windUpSound", Action.class);
        blow.setAccessible(true);
        draw.setAccessible(true);
        try (Ear ear = new Ear(h)) {
            record Case(ItemStack held, Action action, int hits, int heavies, int cuts) {}
            var sword = new ItemStack(Items.DIAMOND_SWORD);
            for (Case c : List.of(new Case(ItemStack.EMPTY, Action.MELEE_1, 1, 0, 0), new Case(ItemStack.EMPTY, Action.KICK, 1, 0, 0), new Case(ItemStack.EMPTY, Action.HEAVY, 0, 1, 0),
                new Case(new ItemStack(Items.DIAMOND_AXE), Action.MELEE_2, 0, 1, 0), new Case(sword, Action.KICK, 1, 0, 0), new Case(sword, Action.MELEE_1, 1, 0, 1))) {
                w.setItemInHand(InteractionHand.MAIN_HAND, c.held);
                ear.heard.clear();
                draw.invoke(melee, c.action);
                h.assertTrue(ear.heard.equals(List.of(mio_icif_sounds.COMBAT_SWING.get().getLocation().toString())), c + " draws back with " + ear.heard);
                ear.heard.clear();
                blow.invoke(melee, z, c.action, false);
                h.assertTrue(ear.count(mio_icif_sounds.COMBAT_HIT) == c.hits && ear.count(mio_icif_sounds.COMBAT_HEAVY) == c.heavies && ear.count(SoundEvents.PLAYER_ATTACK_SWEEP) == c.cuts
                    && ear.heard.size() == c.hits + c.heavies + c.cuts, c + " sounds like " + ear.heard);
            }
        } finally {
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
        }
        h.succeed();
    }

    /** A fight as it goes: the arm is heard before each blow, and nothing is left of the trident and the golem. */
    @GameTest(template = "arena", timeoutTicks = 200, batch = "combat_sound_2")
    public static void aFightSoundsLikeMachines(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(12.5, 1, 3.5));
        Zombie z = WingmanMeleeGameTests.husk(h, new Vec3(12.5, 2, 13.5), 1000, true);
        WingmanEntity w = WingmanAttackSlotGameTests.deploy(h, owner, new Vec3(12.5, 4, 4.5));
        Ear ear = new Ear(h);
        h.onEachTick(() -> {
            if (h.getTick() < 180) return;
            if (h.getTick() > 180) return;
            ear.close();
            WingmanMeleeGameTests.end(h, owner, List.of(z), w);
            long swings = ear.count(mio_icif_sounds.COMBAT_SWING), hits = ear.count(mio_icif_sounds.COMBAT_HIT) + ear.count(mio_icif_sounds.COMBAT_HEAVY);
            h.assertTrue(swings >= 3 && hits >= 2, swings + " swings, " + hits + " blows: " + ear.heard);
            for (SoundEvent old : List.of(SoundEvents.TRIDENT_THROW.value(), SoundEvents.IRON_GOLEM_ATTACK, SoundEvents.PLAYER_ATTACK_STRONG, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundEvents.MACE_SMASH_GROUND_HEAVY))
                h.assertTrue(ear.count(old) == 0, "still borrowed: " + old.getLocation());
            h.succeed();
        });
    }

    /** One blast, not two; and it hurts as before. */
    @GameTest(template = "arena", timeoutTicks = 60, batch = "combat_sound_3")
    public static void aRocketBurstsOnce(GameTestHelper h) {
        ServerPlayer owner = WingmanAttackSlotGameTests.owner(h, new Vec3(2.5, 1, 12.5));
        for (int y = 1; y < 5; y++) for (int z = 10; z < 16; z++) h.setBlock(16, y, z, Blocks.OBSIDIAN);
        Zombie near = WingmanMeleeGameTests.husk(h, new Vec3(14.5, 1, 14.5), 1000, true);
        @SuppressWarnings("unchecked")
        var type = (EntityType<mio_icif_rocket_entity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "rocket_entity"));
        var rocket = new mio_icif_rocket_entity(type, owner, h.getLevel());
        Vec3 from = h.absoluteVec(new Vec3(8.5, 2.5, 12.5));
        rocket.setPos(from.x, from.y, from.z);
        rocket.setTerrainDamage(false);
        rocket.setExplosionPower(3);
        rocket.setDeltaMovement(h.absoluteVec(new Vec3(9.5, 2.5, 12.5)).subtract(from));
        Ear ear = new Ear(h);
        h.getLevel().addFreshEntity(rocket);
        h.runAtTickTime(30, () -> {
            ear.close();
            boolean gone = rocket.isRemoved();
            float left = near.getHealth();
            WingmanMeleeGameTests.end(h, owner, List.of(near));
            h.assertTrue(gone, "the rocket is still on its way at " + h.relativeVec(rocket.position()));
            h.assertTrue(ear.count(mio_icif_sounds.COMBAT_BLAST_LARGE) == 1 && ear.count(SoundEvents.GENERIC_EXPLODE.value()) == 0, "it bursts with " + ear.heard);
            h.assertTrue(left < 1000, "it hurts nobody");
            h.succeed();
        });
    }

    /** A piece that is put on the stand, and a set that leaves it in one tick. */
    @GameTest(template = "empty", timeoutTicks = 40, batch = "combat_sound_4")
    public static void theStandSaysWhatItHolds(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "producer/block_armor_showcase")));
        var stand = (ArmorShowcaseBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        try (Ear ear = new Ear(h)) {
            var pieces = List.of(new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS));
            for (ItemStack piece : pieces) h.assertTrue(stand.storePiece(ArmoryPiece.HEAD, piece).isEmpty(), piece + " does not go on");
            h.assertTrue(ear.count(mio_icif_sounds.SHOWCASE_PLACE) == 4 && ear.heard.size() == 4, "put on: " + ear.heard);
            ear.heard.clear();
            int taken = 0;
            for (ArmoryPiece piece : ArmoryPiece.VALUES) if (!stand.takePiece(piece).isEmpty()) taken++;
            h.assertTrue(taken == 4 && ear.count(mio_icif_sounds.SHOWCASE_TAKE) == 1 && ear.heard.size() == 1, taken + " taken: " + ear.heard);
            ear.heard.clear();
            for (ArmoryPiece piece : ArmoryPiece.VALUES) stand.takePiece(piece);
            h.assertTrue(ear.heard.isEmpty(), "an empty stand sounds: " + ear.heard);
        }
        h.succeed();
    }
}
