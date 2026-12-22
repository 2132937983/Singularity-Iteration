package sitest.content;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.WingmanAttackSlots;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** 0.1.11.425 (Wingman attack slots): at most two melee Wingmen go in on one mob at a time; the others wait round it and take turns. */
@GameTestHolder(ContentTestMod.ID)
@PrefixGameTestTemplate(false)
public final class WingmanAttackSlotGameTests {
    private WingmanAttackSlotGameTests() {}

    static WingmanEntity deploy(GameTestHelper h, ServerPlayer owner, Vec3 at) {
        try {
            Method create = WingmanEntity.class.getDeclaredMethod("create", ServerLevel.class, ServerPlayer.class, GlobalPos.class, int.class,
                WingmanMode.class, ItemStack[].class, Vec3.class);
            create.setAccessible(true);
            ItemStack[] items = new ItemStack[ArmoryPiece.VALUES.length];
            Arrays.fill(items, ItemStack.EMPTY);
            GlobalPos armory = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(0, 1, 0)));
            WingmanEntity w = (WingmanEntity) create.invoke(null, h.getLevel(), owner, armory, 0, WingmanMode.AUTO, items, h.absoluteVec(at));
            w.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            // no Armory here: without a reserve it flies home after 5 s
            var upkeep = WingmanEntity.class.getDeclaredField("upkeep");
            upkeep.setAccessible(true);
            var reserve = upkeep.getType().getDeclaredField("reserve");
            reserve.setAccessible(true);
            reserve.setLong(upkeep.get(w), 100_000);
            h.getLevel().addFreshEntity(w);
            return w;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("deploy", e);
        }
    }

    /** A survival player in the player list (the Wingmen look their owner up there). */
    static ServerPlayer owner(GameTestHelper h, Vec3 rel) {
        var level = h.getLevel();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "si-slots-" + (System.nanoTime() % 100000));
        ServerPlayer p = new ServerPlayer(level.getServer(), level, profile, net.minecraft.server.level.ClientInformation.createDefault());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, p, net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false));
        p.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(rel);
        p.teleportTo(level, at.x, at.y, at.z, 0, 0);
        p.getAbilities().invulnerable = true;
        return p;
    }

    /** A zombie that stands still and does not die in the test. */
    static Zombie dummy(GameTestHelper h, Vec3 rel) {
        Zombie z = EntityType.ZOMBIE.create(h.getLevel());
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        z.setHealth(1000);
        z.setNoAi(true);
        z.setPersistenceRequired();
        Vec3 at = h.absoluteVec(rel);
        z.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    /** Four sword Wingmen on one zombie: never more than two strike, the rest wait away from it, and the turns go round. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void twoStrikeTheRestWaitTheirTurn(GameTestHelper h) {
        ServerPlayer owner = owner(h, new Vec3(12.5, 1, 3.5));
        Zombie z = dummy(h, new Vec3(12.5, 2, 14.5));
        WingmanEntity[] w = new WingmanEntity[4];
        for (int i = 0; i < 4; i++) w[i] = deploy(h, owner, new Vec3(8.5 + i * 2.5, 4, 4.5));
        boolean[] hurt = {false};
        Set<Integer> struck = new HashSet<>();
        java.util.Map<Integer, Integer> waiting = new java.util.HashMap<>();   // 0.1.11.426: ticks each has waited (one that has just given up its slot is still peeling off)
        int[] tick = {0}, waitedFar = {0}, waitSamples = {0};
        h.onEachTick(() -> {
            tick[0]++;
            if (tick[0] > 1 && z.getHealth() < 99) hurt[0] = true;
            common(z);
            int striking = 0;
            for (WingmanEntity x : w) {
                if (x.slots.striking()) { striking++; struck.add(x.getId()); }
                int waited = x.slots.waiting() ? waiting.merge(x.getId(), 1, Integer::sum) : 0;
                if (waited == 0) waiting.remove(x.getId());
                if (waited > 20 && tick[0] > 80) {
                    waitSamples[0]++;
                    if (Math.hypot(x.getX() - z.getX(), x.getZ() - z.getZ()) > 2.4) waitedFar[0]++;
                }
            }
            if (striking > WingmanAttackSlots.STRIKERS_ON_A_MOB) h.fail(striking + " Wingmen strike one zombie at tick " + tick[0] + " ring " + Arrays.toString(WingmanAttackSlots.count(z, h.getLevel().getGameTime())) + " " + Arrays.stream(w).map(x -> x.getId() + ":" + x.activity() + "/" + (x.slots.ringOn() == z) + "/" + x.slots.striking() + "/" + x.position().distanceTo(z.position()) + "/" + x.position().distanceTo(owner.position())).toList());
            if (tick[0] == 340) {
                h.assertTrue(struck.size() >= 3, "only " + struck.size() + " Wingmen got a turn; owner " + owner.isAlive() + owner.isRemoved() + " " + Arrays.stream(w).map(x -> x.activity() + "/" + x.slots.ringOn() + "/" + x.position()).toList());
                h.assertTrue(waitSamples[0] > 0 && waitedFar[0] * 10 >= waitSamples[0] * 8,
                    "waiting Wingmen near the zombie: " + waitedFar[0] + " of " + waitSamples[0] + " samples away");
                h.assertTrue(hurt[0], "nobody hit the zombie");
                for (WingmanEntity x : w) x.discard();
                h.getLevel().getServer().getPlayerList().remove(owner);
                h.succeed();
            }
        });
    }

    /** 0.1.11.432: a mob under 100 health that does not fall: one of more is fought as a boss. */
    static void common(Zombie z) {
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(99);
        z.setHealth(99);
    }

    /** A zombie by the owner that goes for the owner is fought by all of them: no waiting while the owner is hit. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMobOnTheOwnerIsNotKeptWaiting(GameTestHelper h) {
        ServerPlayer owner = owner(h, new Vec3(2.5, 2, 0.5));
        Zombie z = dummy(h, new Vec3(2.5, 2, 2.5));
        z.setTarget(owner);
        WingmanEntity[] w = new WingmanEntity[4];
        for (int i = 0; i < 4; i++) w[i] = deploy(h, owner, new Vec3(-1.5 + i * 2.5, 4, 1.5));
        int[] most = {0}, tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            int s = 0;
            for (WingmanEntity x : w) if (x.slots.striking()) s++;
            most[0] = Math.max(most[0], s);
            if (tick[0] == 150) {
                for (WingmanEntity x : w) x.discard();
                h.getLevel().getServer().getPlayerList().remove(owner);
                h.assertTrue(most[0] >= 3, "at most " + most[0] + " Wingmen went for the mob on the owner");
                h.succeed();
            }
        });
    }

    /** A big mob or a boss takes three strikers, a zombie two (whatever its health). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void bigMobsTakeThree(GameTestHelper h) {
        h.assertTrue(WingmanAttackSlots.cap(EntityType.ZOMBIE.create(h.getLevel())) == 2, "zombie");
        h.assertTrue(WingmanAttackSlots.cap(EntityType.RAVAGER.create(h.getLevel())) == 3, "ravager");
        h.assertTrue(WingmanAttackSlots.cap(EntityType.IRON_GOLEM.create(h.getLevel())) == 3, "iron golem");
        h.assertTrue(WingmanAttackSlots.cap(EntityType.WITHER.create(h.getLevel())) == 3, "wither");
        h.assertTrue(WingmanAttackSlots.cap(dummy(h, new Vec3(2.5, 2, 2.5))) == 2, "a zombie with 1000 health is still a zombie");
        h.succeed();
    }
}
