package com.miophas.singularity_iteration.common.armory;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 0.1.11.307 (wingman audit S1, S2, S8; decision one): who a Wingman must not hurt, whatever hit (blade, arrow, trident,
 * rocket or plasma blast), and who may hurt a Wingman. Players follow the server's pvp setting and teams, as if the
 * Wingman's owner struck them.
 */
public final class WingmanFriendly {
    private WingmanFriendly() {}

    /** True when the Wingmen of {@code owner} must not hurt {@code e}. */
    public static boolean spares(@Nullable UUID owner, LivingEntity e) {
        if (owner == null) return false;
        if (owner.equals(e.getUUID())) return true;
        MinecraftServer server = e.level().getServer();
        boolean pvp = server == null || server.isPvpAllowed();
        if (e instanceof WingmanEntity w) return owner.equals(w.owner()) || !pvp;
        if (e instanceof Player p) {
            ServerPlayer o = server == null ? null : server.getPlayerList().getPlayer(owner);
            return o != null ? !o.canHarmPlayer(p) : !pvp;
        }
        if (e instanceof OwnableEntity own && own.getOwnerUUID() != null) return owner.equals(own.getOwnerUUID()) || !pvp;
        return e instanceof AbstractVillager;
    }

    /**
     * 0.1.11.445: somebody to be protected when {@code owner} points the squad at them, not attacked: another player, a pet or tamed
     * mount (whoever's), a villager, a golem that has nothing against the owner. The client asks the same to name the order.
     */
    public static boolean friend(Player owner, LivingEntity e) {
        if (e == owner || e instanceof WingmanEntity || e instanceof Enemy || !e.isAlive()) return false;
        if (e instanceof Player p) return !p.isSpectator();
        if (e instanceof Mob m && m.getTarget() == owner) return false;
        return e instanceof TamableAnimal t && t.isTame() || e instanceof AbstractHorse h && h.isTamed() || e instanceof AbstractVillager || e instanceof AbstractGolem
            || owner.isAlliedTo(e);
    }

    /** True when {@code attacker} (a player or another owner's Wingman) may hurt Wingman {@code w}. */
    public static boolean mayHurt(@Nullable Entity attacker, WingmanEntity w) {
        UUID by = attacker instanceof Player p ? p.getUUID() : attacker instanceof WingmanEntity o ? o.owner() : null;
        if (by == null || w.owner() == null) return true;
        if (by.equals(w.owner())) return false;
        MinecraftServer server = w.level().getServer();
        if (server == null) return true;
        ServerPlayer a = server.getPlayerList().getPlayer(by), o = server.getPlayerList().getPlayer(w.owner());
        if (a != null && o != null) return a.canHarmPlayer(o);
        return server.isPvpAllowed();
    }
}
