package com.miophas.singularity_iteration.uipreview;

import com.miophas.singularity_iteration.common.client.suit.nano.NanoClient;
import com.miophas.singularity_iteration.common.client.suit.nano.QuantumClient;
import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.common.suit.SuitModuleType;
import com.miophas.singularity_iteration.common.suit.SuitModules;
import com.miophas.singularity_iteration.common.suit.SuitProfile;
import com.miophas.singularity_iteration.common.suit.SuitSchemes;
import com.miophas.singularity_iteration.common.suit.UnitRef;
import com.miophas.singularity_iteration.common.suit.core.FrameCore;
import com.miophas.singularity_iteration.common.suit.core.FrameCores;
import com.miophas.singularity_iteration.common.suit.nano.NanoPackets;
import com.miophas.singularity_iteration.common.suit.nano.NanoSuit;
import com.miophas.singularity_iteration.common.suit.quantum.QuantumPackets;
import com.miophas.singularity_iteration.common.suit.rule.Scheme;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Suit pieces with every unit that fits them, put in by the code of the game. */
final class Suits {
    private Suits() {}

    static ItemStack piece(EquipmentSlot slot, boolean quantum, int tier) {
        String part = switch (slot) { case HEAD -> "helmet"; case CHEST -> "chestplate"; case LEGS -> "leggings"; default -> "boots"; };
        return fit(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("mio_icif", "armor/item_armor_" + (quantum ? "quantum_" : "nano_") + part))), tier);
    }

    static ItemStack fit(ItemStack piece, int tier) {
        while (SuitModules.densify(piece)) { }
        for (SuitModuleType type : SuitModuleType.VALUES) SuitModules.install(piece, UnitRef.of(type), type.hasMk2() ? tier : 1);
        charge(piece);
        SuitSchemes.arrange(piece, Scheme.COMBAT);
        SuitSchemes.apply(piece, Scheme.COMBAT);
        return piece;
    }

    /** Two thirds full. */
    private static void charge(ItemStack piece) {
        if (piece.getItem() instanceof com.miophas.singularity_iteration.core.prefab.item.AbstractElectricArmor armor) armor.setEnergy(piece, armor.getMaxEnergy(piece) / 3 * 2);
    }

    static List<ItemStack> wear(Player player, boolean quantum, boolean eclipse, int tier) {
        // what the server would have sent: the scheme with its focus in resonance
        SuitProfile profile = SuitProfile.of(player);
        Unsafes.put(profile, "synced", true);
        Unsafes.put(profile, "resonance", 1 << profile.focus(profile.scheme).ordinal());
        List<ItemStack> worn = new ArrayList<>();
        for (EquipmentSlot slot : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = piece(slot, quantum, tier);
            if (eclipse && slot == EquipmentSlot.CHEST) FrameCores.install(piece, FrameCore.GRAVITON);
            player.setItemSlot(slot, piece);
            worn.add(piece);
        }
        return worn;
    }

    /** What the server would say of the cores: a quantum suit half empty with two waits, a nano suit that is warm. */
    static void cores(Player player, boolean quantum) {
        UnitRef first = NanoSuit.effectiveBurst(player, "", "", 0), second = NanoSuit.effectiveBurst(player, "", "", 1);
        String a = first == null ? "" : first.key(), b = second == null ? "" : second.key();
        Unsafes.putStatic(NanoClient.class, "sync", new NanoPackets.CoreSync(quantum ? 0 : 78, 100, false, 0, 0, "", "", a, b, 0, 50, 90, 160, !quantum, 0, 0, 0, 0, 0, 0, 60, quantum, 0, Map.of()));
        Unsafes.putStatic(NanoClient.class, "syncAt", 0);
        Unsafes.putStatic(QuantumClient.class, "sync", quantum
            ? new QuantumPackets.CoreSync(48, 100, 0, 100, true, true, 0, 0, false, 0, 0, 0, 1, 2, 30, 50, 14, 25) : null);
    }
}
