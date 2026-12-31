// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.armory;

import com.miophas.singularity_iteration.common.suit.SuitEnergyPool;
import com.miophas.singularity_iteration.core.api.MioIcifAPI;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.miophas.singularity_iteration.core.api.item.IBatteryItem;
import com.miophas.singularity_iteration.core.api.item.IElectricArmorItem;
import com.miophas.singularity_iteration.core.api.item.IElectricToolItem;
import net.minecraft.world.item.ArmorItem;

/** What a Wingman costs (0.1.11.422, out of WingmanEntity): the EU of its flight, the wear of its gear, a weapon out of charge, and the flight home when any of them runs out. */
public final class WingmanUpkeep {
    private final WingmanEntity self;

    WingmanUpkeep(WingmanEntity self) { this.self = self; }

    /** 0.1.11.41 (Wingman audit W2, decision 1 C): EU of upkeep charged by the Armory at deployment (saved); see {@link #upkeep}. */
    long reserve;
    /** 0.1.11.41: the Armory paid (part of) the last upkeep (not saved). */
    private boolean armoryPaid;
    private int lowPowerSeconds;
    private boolean toldReserveLow;

    /** Fraction of the stored energy of the electric pieces, or -1 without electric pieces. */
    public float energyFraction() {
        var api = MioIcifAPI.instance().getItemAPI();
        long stored = 0, capacity = 0;
        for (ArmoryPiece p : ArmoryPiece.VALUES) {
            ItemStack s = self.getItemBySlot(p.slot);
            if (s.isEmpty() || !api.isElectricArmor(s)) continue;
            stored += Math.max(0, api.getElectricArmorStored(s));
            capacity += Math.max(0, api.getElectricArmorMaxEnergy(s));
        }
        return capacity <= 0 ? -1 : (float) stored / capacity;
    }

    // ------------------------------------------------------------------ wear (0.1.11.42, Wingman audit W3, decision 2 C)
    //
    // A Wingman wears its gear as a player does: a hit on it wears the armor (a quarter of the damage, at least 1, as for a
    // player), a melee hit or a shot wears the weapon by 1. A piece is never worn out: the last point of durability is kept,
    // and when any piece is below WORN_FRACTION the Wingman flies home, where the Armory repairs it. Arrows stay free.
    // Before, a Wingman (a Mob) wore nothing: NeoForge wears the armor of players only.

    /** A piece below this fraction of its durability sends the Wingman home. */
    public static final float WORN_FRACTION = 0.10F;
    /** 0.1.11.312 (P13): a piece below this fraction is called (it will go home soon). */
    public static final float WORN_SOON_FRACTION = 0.20F;

    /**
     * True for a piece that wears: damageable, and not an electric item (an electric item spends charge instead, and
     * some show their charge as durability: an empty one would count as worn).
     */
    static boolean wears(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem() || stack.getMaxDamage() <= 0) return false;
        var item = stack.getItem();
        return !(item instanceof IBatteryItem
            || item instanceof IElectricArmorItem
            || item instanceof IElectricToolItem);
    }

    /** Wears {@code stack} (in {@code slot}) by {@code amount}, keeping its last point of durability. */
    void wear(ItemStack stack, EquipmentSlot slot, int amount) {
        if (amount <= 0 || !wears(stack) || self.level().isClientSide) return;
        int left = stack.getMaxDamage() - stack.getDamageValue();
        int dmg = Math.min(amount, left - 1);
        if (dmg > 0) stack.hurtAndBreak(dmg, self, slot);
        // 0.1.11.58 (P6): a badly damaged piece is called
        float max = stack.getMaxDamage();
        // 0.1.11.244: by what it really lost (Unbreaking, or a collab blade with EU)
        int now = stack.isEmpty() ? 0 : stack.getMaxDamage() - stack.getDamageValue();
        // 0.1.11.312 (P13): at a fifth it says it will go home soon (at WORN_FRACTION)
        if (left >= max * WORN_SOON_FRACTION && now < max * WORN_SOON_FRACTION)
            WingmanCallouts.say(self, WingmanCallouts.Kind.WORN_SOON, stack.getHoverName());
        checkWorn();
    }

    /** The first worn piece (below {@link #WORN_FRACTION}), or empty. */
    public static ItemStack wornPiece(Iterable<ItemStack> pieces) {
        for (ItemStack s : pieces) {
            if (!wears(s)) continue;
            if ((s.getMaxDamage() - s.getDamageValue()) < s.getMaxDamage() * WORN_FRACTION) return s;
        }
        return ItemStack.EMPTY;
    }

    /** A worn piece sends the Wingman home for repairs (once). */
    private void checkWorn() {
        if (self.state() == WingmanEntity.RETURNING) return;
        ItemStack worn = wornPiece(self.items());
        if (!worn.isEmpty() && !departingSet) {
            WingmanCallouts.say(self, WingmanCallouts.Kind.REPAIR, worn.getHoverName());
            leaveAfterFight(WingmanReason.WORN, Component.translatable("message.mio_icif.wingman.worn", worn.getHoverName()));
        }
    }

    /** Seconds without an enemy after which a Wingman with a part that failed, and that nothing on it mends, goes home. */
    private static final int BROKEN_FOR = 20;
    private int broken;

    /** 0.1.11.450: once a second. A Wingman that flies on one thruster is no help to anybody; it says so and has itself put right. */
    void checkBroken() {
        if (!self.frame.spent()) { broken = 0; return; }
        if (self.target != null || self.tow.carries() || self.state() != WingmanEntity.ACTIVE || departingSet || self.duty.order != WingmanOrder.NONE) return;
        if (++broken < BROKEN_FOR) return;
        broken = 0;
        self.homeward.startReturn(WingmanReason.BROKEN, null);
        // it does not leave without a word: a radio that has just said the same leaves it to the line on the screen
        ServerPlayer player = self.ownerPlayer();
        if (!WingmanCallouts.breaksOff(self, () -> self.state() == WingmanEntity.RETURNING) && player != null)
            player.displayClientMessage(Component.translatable("message.mio_icif.wingman.broken", self.label(), Component.translatable(WingmanCallouts.partKey(self.frame.parts().worst()))), true);
    }

    void wearArmor(DamageSource source, float damage, EquipmentSlot... slots) {
        if (damage <= 0) return;
        int amount = (int) Math.max(1.0F, damage / 4.0F);
        for (EquipmentSlot slot : slots) {
            ItemStack piece = self.getItemBySlot(slot);
            if (piece.getItem() instanceof ArmorItem && piece.canBeHurtBy(source)) wear(piece, slot, amount);
        }
    }

    // ---- an energy weapon out of charge (0.1.11.42, decision 2 C)
    /** Tick until which a ranged Wingman whose energy weapon could not fire fights in melee. */
    int dryUntil = -1;
    /** The owner was told about the empty weapon (once per empty spell). */
    boolean toldEmpty;

    /** Tells the owner once that the weapon of this Wingman is out of charge. */
    void tellEmpty(ItemStack weapon) {
        if (toldEmpty || !(self.level() instanceof ServerLevel) || self.owner == null) return;
        // 0.1.11.321: a callout with the Wingman's label, so the owner knows which one (tried again while the line is held back)
        WingmanCallouts.say(self, WingmanCallouts.Kind.NO_CHARGE, () -> !self.isRemoved(), () -> toldEmpty = true, weapon.getHoverName());
    }
    /** 0.1.11.50: EU of escort speed flown since the last upkeep; true while it could not be paid (cruise speed only). */
    double speedDue;
    boolean speedStarved;

    /** 0.1.11.50: true while the escort speed above cruise could not be paid. */
    public boolean speedStarved() { return speedStarved; }

    void upkeep(ServerLevel world, @Nullable ServerPlayer player) {
        // 0.1.10.5: count the nominal EU that is covered. Energy Saving makes a piece pay less EU
        // for the same share; before, the saved EU counted as unpaid (the Armory paid it again, or
        // the Wingman flew home for low power).
        long base = Math.round(WingmanConfig.upkeepEuPerSecond() * self.modules.upkeep() * self.frame.parts().thirst());   // 0.1.11.312 (P6); 0.1.11.450: a worn core uses more
        // Landed standby mode: thrusters off, only 25% base upkeep and zero speed cost
        if (self.landed() && base > 0) base = Math.max(1, base / 4);
        // 0.1.11.50 (decision three B): the escort speed above cruise flown since the last upkeep is paid with it
        long speed = self.landed() ? 0 : (long) Math.ceil(speedDue);
        speedDue = 0;
        double now = Math.min(base + speed, 8.0 * Math.max(1, base));
        spent = spent < 0 ? now : spent + (now - spent) * 0.15;
        if (base <= 0) { lowPowerSeconds = 0; speedStarved = false; return; }
        long due = base + speed;
        var api = MioIcifAPI.instance().getItemAPI();
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = self.getItemBySlot(s);
            if (piece.isEmpty() || !api.isElectricArmor(piece) || SuitEnergyPool.available(self, piece) <= 0) continue;
            due -= SuitEnergyPool.payPart(self, piece, due);
            if (due <= 0) break;
        }
        // 0.1.11.41 (decision 1 C): the reserve charged at deployment pays next, so a Wingman flies on away from a loaded Armory
        if (due > 0 && reserve > 0) {
            long take = Math.min(reserve, due);
            reserve -= take;
            due -= take;
        }
        armoryPaid = false;
        if (due > 0) {
            mio_icif_armory home = self.loadedArmory(world);
            var payment = home == null ? null : home.reserveEnergy(due);
            if (payment != null) { payment.commit(); due = 0; armoryPaid = true; }
            else if (home != null && due > speed) {
                // 0.1.11.50: the Armory cannot pay the escort speed too: it pays the upkeep alone (the Wingman slows to cruise)
                var upkeepOnly = home.reserveEnergy(due - speed);
                if (upkeepOnly != null) { upkeepOnly.commit(); due = speed; armoryPaid = true; }
            }
        }
        boolean starvedBefore = speedStarved;
        speedStarved = due > 0;   // what is left unpaid: no escort speed above cruise until a full payment
        if (speedStarved && !starvedBefore && speed > 0) WingmanCallouts.say(self, WingmanCallouts.Kind.SPEED_STARVED);
        // 0.1.11.58 (P6): the reserve is down to its last minute (once until it is refilled)
        if (reserve > 0 && reserve < base * 60) {
            if (!toldReserveLow) WingmanCallouts.say(self, WingmanCallouts.Kind.RESERVE_LOW, () -> !self.isRemoved(), () -> toldReserveLow = true);
        } else if (reserve >= base * 60) toldReserveLow = false;
        warnEndurance();   // 0.1.11.312 (P13)
        if (due <= speed) { lowPowerSeconds = 0; return; }   // only the speed went unpaid: the upkeep itself is covered
        if (++lowPowerSeconds >= WingmanConfig.lowPowerSeconds() && !departingSet) {
            WingmanCallouts.say(self, WingmanCallouts.Kind.LOW_POWER);
            leaveAfterFight(WingmanReason.POWER, player == null ? null : Component.translatable("message.mio_icif.wingman.low_power", self.label()));
        }
    }

    // ---- 0.1.11.312 (Wingman audit P13): warned before it goes, and it finishes its fight first

    /** Seconds of flight left at which it says so (once each until it has more again). */
    public static final int POWER_WARN = 60, POWER_LAST = 15, POWER_RESET = 90;
    /** Health it needs to finish its fight before it goes home, and the longest it stays for it (ticks). */
    public static final float FINISH_HEALTH = 0.5F;
    public static final int FINISH_TICKS = 300;

    private boolean toldPower60, toldPower15;
    /** The message of a return put off until the fight is over, or null; the tick it goes anyway. */
    @Nullable private Component departing;
    boolean departingSet;
    private int departBy;

    /** Once a second (upkeep): the flight time left is called at a minute and at 15 seconds. */
    private void warnEndurance() {
        int e = enduranceSeconds();
        if (e < 0) return;
        if (e > POWER_RESET) { toldPower60 = false; toldPower15 = false; return; }
        if (e <= POWER_LAST && !toldPower15) {
            WingmanCallouts.say(self, WingmanCallouts.Kind.POWER_15, () -> about(e), () -> toldPower15 = toldPower60 = true, e);
        } else if (e <= POWER_WARN && !toldPower60) {
            WingmanCallouts.say(self, WingmanCallouts.Kind.POWER_60, () -> about(e), () -> toldPower60 = true, e);
        }
    }

    /** That many seconds of flight are about right still. */
    private boolean about(int seconds) { return !self.isRemoved() && Math.abs(enduranceSeconds() - seconds) <= 3; }

    /** Goes home now, or (healthy, in a fight) after this fight: at most {@link #FINISH_TICKS} ticks later. */
    private void leaveAfterFight(WingmanReason why, @Nullable Component message) {
        if (self.state() != WingmanEntity.ACTIVE) return;
        self.homeward.why = why;
        if (self.target != null && self.target.isAlive() && self.getHealth() >= self.getMaxHealth() * FINISH_HEALTH && self.duty.order == WingmanOrder.NONE) {
            departing = message;
            departingSet = true;
            departBy = self.tickCount + FINISH_TICKS;
            var last = self.target;
            WingmanCallouts.say(self, WingmanCallouts.Kind.FINISHING, () -> departingSet && last.isAlive(), last.getName());
            return;
        }
        self.homeward.startReturn(why, message);
    }

    /** Every tick while a return is put off: it goes when the fight is over, it is hurt, or the time is up. */
    void tickDeparture() {
        if (!departingSet) return;
        if (self.state() != WingmanEntity.ACTIVE) { departingSet = false; departing = null; return; }
        if (self.target == null || !self.target.isAlive() || self.getHealth() < self.getMaxHealth() * FINISH_HEALTH || self.tickCount >= departBy) {
            Component m = departing;
            departingSet = false;
            departing = null;
            self.homeward.startReturn(self.homeward.why, m);
        }
    }

    /** True while it finishes a fight before going home. */
    public boolean departing() { return departingSet; }

    /** 0.1.11.41: EU of the upkeep reserve left. */
    public long reserve() { return reserve; }

    /** 0.1.11.41: sets the upkeep reserve (deployment, tests). */
    void setReserve(long eu) { reserve = Math.max(0, eu); }

    /** EU stored in the electric pieces of the suit (0 without). */
    long suitStored() {
        var api = MioIcifAPI.instance().getItemAPI();
        long stored = 0;
        for (EquipmentSlot s : SuitEnergyPool.ARMOR_SLOTS) {
            ItemStack piece = self.getItemBySlot(s);
            if (!piece.isEmpty() && api.isElectricArmor(piece)) stored += Math.max(0, api.getElectricArmorStored(piece));
        }
        return stored;
    }

    /** {@link #enduranceSeconds()}: no upkeep (free flight). */
    public static final int ENDURANCE_FREE = -1;
    /** {@link #enduranceSeconds()}: suit and reserve are empty and the Armory pays (it flies as long as the Armory has energy). */
    public static final int ENDURANCE_ARMORY = -2;

    /** EU a second it has been using lately: standing it takes a quarter, flying fast many times as much. Below 0: not known yet. */
    private double spent = -1;

    /**
     * 0.1.11.41: seconds of flight the suit charge and the reserve pay for (Energy Saving makes it a little longer), or
     * {@link #ENDURANCE_FREE} / {@link #ENDURANCE_ARMORY}. 0.1.11.445: at what it has been using lately, landed or at speed (it was
     * told at the hover rate, so a Wingman that flew fast went home long before its time was up).
     */
    public int enduranceSeconds() {
        if (WingmanConfig.upkeepEuPerSecond() <= 0) return ENDURANCE_FREE;
        long upkeep = Math.max(1, Math.round(WingmanConfig.upkeepEuPerSecond() * self.modules.upkeep()));
        long own = suitStored() + reserve;
        if (own < upkeep && armoryPaid) return ENDURANCE_ARMORY;
        return (int) Math.min(Integer.MAX_VALUE, own / Math.max(1, spent <= 0 ? upkeep : spent));
    }
}
