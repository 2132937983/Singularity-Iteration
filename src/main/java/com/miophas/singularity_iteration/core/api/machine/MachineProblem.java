package com.miophas.singularity_iteration.core.api.machine;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import net.minecraft.network.chat.Component;

/**
 * <b>EN:</b> One thing that keeps a machine from working (or from full output), read from its own server state (0.1.11.446). A block
 * entity gives its problems in {@code StatefulBlockEntity#explain}; the machine windows, Jade and the energy terminal show them
 * with the same words. The numbers say what there is and what is necessary.
 * <p><b>ZH:</b> 使机器不能工作（或达不到满输出）的一个原因，取自服务端的真实状态。方块实体在 {@code StatefulBlockEntity#explain}
 * 里给出；机器界面、Jade 与能源终端用同样的话显示它。数值写明现有多少、需要多少。
 * <p><b>JA:</b> 機械が動かない（または全出力に届かない）理由の一つ。サーバー側の実際の状態から求める。ブロックエンティティが
 * {@code StatefulBlockEntity#explain} で返し、機械画面、Jade、エネルギー端末が同じ言葉で表示する。
 *
 * @param about what it is about (the item, the fluid, the missing part, the place), or an empty component
 * @param have what there is, in {@code unit}
 * @param need what is necessary, in {@code unit}; 0 when there are no numbers to give
 * @param slot the inventory slot of the machine to look at, or -1
 */
public record MachineProblem(Cause cause, Component about, double have, double need, Unit unit, int slot, @Nullable BlockPos place) {

    public MachineProblem(Cause cause, Component about, double have, double need, Unit unit, int slot) { this(cause, about, have, need, unit, slot, null); }


    /** How a problem reads. */
    public enum Severity {
        /** Switched off on purpose. */
        OFF,
        /** It stays like this until a player does something. */
        FAULT,
        /** It waits for something that usually comes by itself or with the next load. */
        WAIT,
        /** It works, but not at its best. */
        NOTE
    }

    /** The unit of {@link #have} and {@link #need}. */
    public enum Unit { NONE, ITEMS, MILLIBUCKETS, MILLIBUCKETS_PER_TICK, EU, EU_PER_TICK, HU, HU_PER_TICK, KU, KU_PER_TICK, CELSIUS, PERCENT, BLOCKS, BAR, SECONDS }

    /** The causes, the most urgent first: a window shows the first one that holds. */
    public enum Cause {
        REMOTE_OFF(Severity.OFF),
        REDSTONE_STOP(Severity.OFF),
        /** A redstone inversion upgrade, or a machine that works only with a signal. */
        REDSTONE_WAIT(Severity.OFF),
        /** Switched off in its own window. */
        SWITCHED_OFF(Severity.OFF),

        /** A multiblock that is not complete; about: the block and its place. */
        STRUCTURE(Severity.FAULT),
        /** A protection stopped it (an emergency stop, a trip, an overpressure); about: which. */
        TRIPPED(Severity.FAULT),
        OVERHEATED(Severity.FAULT),
        NO_POWER(Severity.FAULT),
        /** A part that belongs in a slot is missing; about: the part. */
        NO_PART(Severity.FAULT),
        /** The part is not good enough for this work; about: the part. */
        WEAK_PART(Severity.FAULT),
        NO_RECIPE(Severity.FAULT),
        WRONG_FLUID(Severity.FAULT),
        OUTPUT_FULL(Severity.FAULT),
        TANK_FULL(Severity.FAULT),
        /** The place is not good; about: why. */
        PLACE(Severity.FAULT),
        /** Something is not set yet; about: what. */
        SETTING(Severity.FAULT),
        PERMISSION(Severity.FAULT),

        NO_INPUT(Severity.WAIT),
        TOO_FEW(Severity.WAIT),
        NO_FLUID(Severity.WAIT),
        NO_CONTAINER(Severity.WAIT),
        NO_FUEL(Severity.WAIT),
        NO_HEAT(Severity.WAIT),
        NO_KINETIC(Severity.WAIT),
        WARMING(Severity.WAIT),
        CHARGING(Severity.WAIT),
        /** Its natural source gives nothing now (night, no wind); about: which. */
        WEATHER(Severity.WAIT),
        NO_TARGET(Severity.WAIT),
        /** What it makes (heat, kinetic energy, a fluid, items) goes nowhere; about: who should take it. */
        NO_TAKER(Severity.WAIT),
        /** A generator beside no cable and no machine. */
        NOT_CONNECTED(Severity.WAIT),
        /** Its own store is full, because nothing takes the energy. */
        STORE_FULL(Severity.WAIT),
        /** An upgrade or another mod holds the start. */
        HELD(Severity.WAIT),
        DONE(Severity.WAIT),

        /** Less than the full output; about: why. */
        DERATED(Severity.NOTE),
        /** 0.1.11.474: a full generator that burns fuel, while its network uses its storage first. */
        STANDBY(Severity.NOTE),
        /** 0.1.11.474: a storage block that does not charge: nothing touches its input side. */
        UNFED(Severity.NOTE),
        /** 0.1.11.474: a storage block that does not charge: no generator is connected to its input side. */
        NO_SUPPLY(Severity.NOTE),
        /** 0.1.11.474: a storage block that does not charge: the generators at its input side make nothing. */
        SUPPLY_IDLE(Severity.NOTE),
        /** 0.1.11.474: a storage block that does not charge: machines use all that the generators make. */
        NO_SURPLUS(Severity.NOTE),
        /** 0.1.11.475: a reactor burns its fuel at full output, and nobody takes the rest; the numbers: taken of made. */
        SURPLUS(Severity.NOTE),
        /** 0.1.11.475: a reactor on a network in the smart order holds back while nobody needs its full output. */
        FOLLOWING(Severity.NOTE);

        public final Severity severity;
        Cause(Severity severity) { this.severity = severity; }
    }

    public MachineProblem {
        Objects.requireNonNull(cause);
        about = about == null ? Component.empty() : about;
        unit = unit == null ? Unit.NONE : unit;
    }

    public static MachineProblem of(Cause cause) { return new MachineProblem(cause, Component.empty(), 0, 0, Unit.NONE, -1); }

    /** The same problem with what it is about. */
    public MachineProblem about(Component what) { return new MachineProblem(cause, what, have, need, unit, slot, place); }

    /** The same problem with its numbers. */
    public MachineProblem amount(double now, double necessary, Unit in) { return new MachineProblem(cause, about, now, necessary, in, slot, place); }

    /** The same problem with the slot to look at. */
    public MachineProblem at(int inventorySlot) { return new MachineProblem(cause, about, have, need, unit, inventorySlot, place); }

    /** The same problem with the block to look at; the window can mark it in the world. */
    public MachineProblem where(BlockPos block) { return new MachineProblem(cause, about, have, need, unit, slot, block); }

    public Severity severity() { return cause.severity; }

    /** True when it says what it is about. */
    public boolean named() { return !about.getString().isEmpty(); }
}
