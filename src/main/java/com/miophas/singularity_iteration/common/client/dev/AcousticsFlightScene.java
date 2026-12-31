package com.miophas.singularity_iteration.common.client.dev;

import com.miophas.singularity_iteration.common.armory.ArmoryPiece;
import com.miophas.singularity_iteration.common.armory.SquadRadio;
import com.miophas.singularity_iteration.common.armory.WingmanEntity;
import com.miophas.singularity_iteration.common.armory.WingmanMode;
import com.miophas.singularity_iteration.common.armory.WingmanService;
import com.miophas.singularity_iteration.common.armory.mind.Frame;
import com.miophas.singularity_iteration.common.armory.mio_icif_armory;
import com.miophas.singularity_iteration.common.client.acoustics.game.Acoustics;
import com.miophas.singularity_iteration.common.client.suit.flight.LocalFlight;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.core.prefab.item.ArmorFeatures;
import com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scene "acoustics_flight", 0.1.11.451 (development only, not in the JAR): a quantum suit goes up, two Wingmen leave the hangar and
 * follow; one of them loses a thruster, the other one takes over; then the flight fails high up and the pilot is caught. Nothing is
 * faked for the ear: the scene does what happens, and the "[acoustics]" lines of the log tell what was heard and said.
 */
final class AcousticsFlightScene {
    private AcousticsFlightScene() {}

    private static final Logger LOG = LoggerFactory.getLogger("mio_icif/acoustics");
    private static final BlockPos ARMORY = new BlockPos(-6, -60, -6);

    /** The one whose thruster fails. */
    private static WingmanEntity broken;

    static void run() {
        CaptureDirector.client(1, () -> {
            var options = Minecraft.getInstance().options;
            options.pauseOnLostFocus = false;
            options.showSubtitles().set(true);
            options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.002);
        });
        CaptureDirector.server(40, sp -> {
            ServerLevel level = sp.serverLevel();
            var server = level.getServer();
            level.setDayTime(6000);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            server.setDifficulty(Difficulty.NORMAL, true);
            sp.setGameMode(GameType.SURVIVAL);
            sp.getAbilities().invulnerable = true;
            sp.onUpdateAbilities();
            sp.teleportTo(level, 0.5, -60, -2.5, 0, 0);
            suit(sp);
            level.setBlock(ARMORY, BuiltInRegistries.BLOCK.get(id("producer/block_armory")).defaultBlockState(), 3);
        });
        report(40, "in the suit, on the ground");
        CaptureDirector.server(1, sp -> {
            if (!(sp.serverLevel().getBlockEntity(ARMORY) instanceof mio_icif_armory armory)) return;
            armory.getEnergyStorageInternal().setStored(900_000);
            armory.tryBind(sp);
            String[] kinds = {"quantum", "nano"};
            for (int s = 0; s < 2; s++) {
                String[] parts = {"helmet", "chestplate", "leggings", "boots"};
                for (int c = 0; c < 4; c++) armory.getItemHandler().insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[c]), charged("armor/item_armor_" + kinds[s] + "_" + parts[c]), false);
                armory.getItemHandler().insertItem(mio_icif_armory.slotOf(s, ArmoryPiece.COLUMNS[4]), new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD), false);
                LOG.info("[acoustics] {} leaves the hangar: {}", kinds[s], WingmanService.deploy(sp, armory, s, WingmanMode.AUTO));
            }
        });
        for (int i = 0; i < 4; i++) report(12, "the Wingmen come out");
        fly(true);
        CaptureDirector.client(6, () -> Minecraft.getInstance().options.keyUp.setDown(true));
        for (int i = 0; i < 3; i++) report(10, "going up");
        CaptureDirector.client(1, () -> Minecraft.getInstance().options.keySprint.setDown(true));
        for (int i = 0; i < 4; i++) report(20, "with thrust");
        CaptureDirector.client(1, () -> Minecraft.getInstance().options.keySprint.setDown(false));
        CaptureDirector.client(2, () -> Minecraft.getInstance().options.keySprint.setDown(true));
        CaptureDirector.client(2, () -> Minecraft.getInstance().options.keySprint.setDown(false));
        CaptureDirector.client(2, () -> Minecraft.getInstance().options.keySprint.setDown(true));
        for (int i = 0; i < 6; i++) report(10, "slipstream");
        CaptureDirector.client(1, () -> {
            Minecraft.getInstance().options.keyUp.setDown(false);
            Minecraft.getInstance().options.keySprint.setDown(false);
            Minecraft.getInstance().options.keyDown.setDown(true);
        });
        for (int i = 0; i < 5; i++) report(8, "braking");
        CaptureDirector.client(1, () -> Minecraft.getInstance().options.keyDown.setDown(false));
        // moved far off in one tick: the squad has to come along; then one of them loses a thruster
        CaptureDirector.server(60, sp -> {
            sp.teleportTo(sp.serverLevel(), 0.5, -20, 0.5, 0, 0);
            LOG.info("[acoustics] squad: {}", WingmanService.of(sp).stream().map(w -> w.label().getString() + " " + (int) w.distanceTo(sp) + " m").toList());
        });
        report(60, "the squad is there");
        CaptureDirector.server(1, sp -> {
            var squad = WingmanService.of(sp);
            // at its health a suit that mends itself patches this within seconds, and stays: it goes on being hit
            if (!squad.isEmpty()) broken = squad.getLast();
        });
        for (int i = 0; i < 8; i++) {
            for (int k = 0; k < 3; k++) CaptureDirector.server(15, sp -> { if (broken != null) broken.frame.parts().worn(Frame.Part.LEFT, 1); });
            report(15, "one has lost a thruster");
        }
        broken = null;
        // the flight fails
        CaptureDirector.server(1, sp -> {
            sp.teleportTo(sp.serverLevel(), 0.5, 40, 0.5, 0, 0);
            LOG.info("[acoustics] squad: {}", WingmanService.of(sp).stream().map(w -> w.label().getString() + " " + (int) w.distanceTo(sp) + " m, " + w.activity()).toList());
        });
        report(40, "high up");
        CaptureDirector.server(1, sp -> {
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) sp.setItemSlot(slot, ItemStack.EMPTY);
            sp.getAbilities().mayfly = sp.getAbilities().flying = sp.getAbilities().invulnerable = false;
            sp.onUpdateAbilities();
        });
        for (int i = 0; i < 9; i++) report(9, "falling");
        for (int i = 0; i < 3; i++) report(60, "after the fall");
        CaptureDirector.client(5, () -> Minecraft.getInstance().stop());
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mio_icif", path); }

    private static ItemStack charged(String path) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id(path)));
        if (stack.getItem() instanceof AbstractElectricArmor a) a.setEnergy(stack, a.getMaxEnergy(stack));
        return stack;
    }

    private static void suit(ServerPlayer sp) {
        sp.setItemSlot(EquipmentSlot.HEAD, charged("armor/item_armor_quantum_helmet"));
        ItemStack chest = charged("armor/item_armor_quantum_chestplate");
        FrameCores.install(chest, FrameCore.PROPULSION);
        sp.setItemSlot(EquipmentSlot.CHEST, chest);
        sp.setItemSlot(EquipmentSlot.LEGS, charged("armor/item_armor_quantum_leggings"));
        sp.setItemSlot(EquipmentSlot.FEET, charged("armor/item_armor_quantum_boots"));
    }

    private static void fly(boolean on) {
        CaptureDirector.server(1, sp -> {
            ArmorFeatures.setEnabled(sp.getItemBySlot(EquipmentSlot.CHEST), "special_maneuver", on);
            sp.teleportTo(sp.serverLevel(), sp.getX(), sp.getY() + 1, sp.getZ(), 0, -25);
            sp.getAbilities().mayfly = sp.getAbilities().flying = on;
            sp.onUpdateAbilities();
        });
    }

    private static void report(int wait, String when) {
        CaptureDirector.client(wait, () -> {
            var me = Minecraft.getInstance().player;
            LOG.info("[acoustics] {} (at {}, falls {}, maneuver {}, {} m/s)", when, me.blockPosition().toShortString(), Math.round(me.getDeltaMovement().y * 20), LocalFlight.isFlying(), Math.round(LocalFlight.speed() * 20));
            for (String line : Acoustics.describe(4)) LOG.info("[acoustics]    {}", line);
            LOG.info("[acoustics]    seen: {}", me.level().getEntitiesOfClass(WingmanEntity.class, me.getBoundingBox().inflate(200)).stream().map(w -> (int) w.distanceTo(me) + " m, tick " + w.tickCount).toList());
        });
        CaptureDirector.server(0, sp -> {
            StringBuilder said = new StringBuilder();
            for (var word : SquadRadio.said(sp)) said.append(word.line().text().getString()).append(" | ");
            LOG.info("[acoustics]    radio: {}", said);
            LOG.info("[acoustics]    squad: {}", WingmanService.of(sp).stream().map(w -> w.label().getString() + " " + (int) w.distanceTo(sp) + " m, tick " + w.tickCount + ", state " + w.state() + ", left thruster " + Math.round(w.frame.parts().wear(Frame.Part.LEFT) * 100) + "% worn" + (w.landed() ? ", landed" : "")).toList());
        });
    }
}
