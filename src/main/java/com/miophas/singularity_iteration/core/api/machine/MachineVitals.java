package com.miophas.singularity_iteration.core.api.machine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/**
 * <p><b>EN:</b> What a machine does right now, in shares of its own nominal values (0.1.11.448). The server asks a machine near a
 * player twice a second and sends only what changed; the sound of the machine follows from it. Say only what the machine really
 * knows: everything that is not set counts as unknown, and the sound then does without it.
 * <p><b>ZH:</b> 机器此刻在做什么，以自身额定值的比例表示（0.1.11.448）。服务端每半秒询问一次玩家附近的机器，只发送变化；机器的声音由它决定。
 * 只填机器真正知道的量；没有填的都算未知，声音就不使用它。
 * <p><b>JA:</b> 機械が今していることを、自身の定格に対する割合で表す（0.1.11.448）。サーバーはプレイヤー付近の機械に 0.5 秒ごとに尋ね、
 * 変化だけを送る。機械の音はこれで決まる。機械が本当に知っている値だけを書く。書かない値は不明とされ、音はそれを使わない。
 */
public final class MachineVitals {
    // Steps of the values on their way to the client.
    private static final int LOAD_UNKNOWN = 63, UNKNOWN = 31;
    /**
     * <b>EN:</b> So many {@link #cells} a window has at most. <b>ZH:</b> 一个窗口最多有这么多 {@link #cells 格子}。
     * <b>JA:</b> 一つの窓にある{@link #cells マス}の最大数。
     */
    public static final int MAX_CELLS = 9;

    private MachineStatus status;
    private int load, speed, heat, flow, variant, level;
    private @Nullable Item piece, product;
    private @Nullable Fluid fluid;
    private float done;
    private int ticks;
    private boolean last;
    private List<Item> cells = List.of();

    public MachineVitals() { clear(); }

    /**
     * <b>EN:</b> Forgets everything. <b>ZH:</b> 清除全部。<b>JA:</b> すべて消す。
     */
    public MachineVitals clear() {
        status = null;
        load = LOAD_UNKNOWN;
        speed = heat = flow = UNKNOWN;
        variant = level = 0;
        piece = product = null;
        fluid = null;
        done = ticks = 0;
        last = false;
        cells = List.of();
        return this;
    }

    /**
     * <b>EN:</b> Whether it works, and why not. Without it the status lamp or the block state decides.
     * <p><b>ZH:</b> 是否在工作，以及不工作的原因；不填时由状态灯或方块状态决定。
     * <p><b>JA:</b> 動いているか、動かない理由。書かなければステータスランプかブロックステートで決まる。
     */
    public MachineVitals status(MachineStatus status) {
        this.status = status;
        return this;
    }

    /**
     * <b>EN:</b> {@link MachineStatus#RUNNING} or {@link MachineStatus#OFF}.
     * <b>ZH:</b> 运行或停止。<b>JA:</b> 稼働か停止。
     */
    public MachineVitals running(boolean running) { return status(running ? MachineStatus.RUNNING : MachineStatus.OFF); }

    /**
     * <b>EN:</b> Work against the nominal work: 1 is full, more is overclocked (at most 3).
     * <b>ZH:</b> 与额定工作量之比：1 为满载，更大为超频（最多 3）。<b>JA:</b> 定格に対する負荷。1 が全負荷、それ以上はオーバークロック（最大 3）。
     */
    public MachineVitals load(double share) {
        load = Double.isFinite(share) ? (int) Math.round(Math.clamp(share, 0, 3.1) * 20) : LOAD_UNKNOWN;
        return this;
    }

    /**
     * <b>EN:</b> Measured speed of what turns, 0..1. Leave it out when the machine only knows on and off.
     * <b>ZH:</b> 旋转部件的实测转速，0..1；只知道开关时不要填。<b>JA:</b> 回転部の実測速度、0..1。オンとオフしか分からない機械では書かない。
     */
    public MachineVitals speed(double share) { speed = step(share); return this; }

    /**
     * <b>EN:</b> How hot it is, 0 (as the air) to 1. <b>ZH:</b> 温度，0（室温）到 1。<b>JA:</b> 温度、0（室温）から 1。
     */
    public MachineVitals heat(double share) { heat = step(share); return this; }

    /**
     * <b>EN:</b> How much flows through it or blows off, 0..1. <b>ZH:</b> 流过或排放的量，0..1。<b>JA:</b> 流れる量、または放出する量、0..1。
     */
    public MachineVitals flow(double share) { flow = step(share); return this; }

    /**
     * <b>EN:</b> Which kind of work, 0..7: a mode or a kind of material. <b>ZH:</b> 工作种类，0..7：模式或材料种类。
     * <b>JA:</b> 仕事の種類、0..7。モードや材料の種類。
     */
    public MachineVitals variant(int variant) {
        this.variant = Math.clamp(variant, 0, 7);
        return this;
    }

    /**
     * <b>EN:</b> How full it is, 0..1: energy or fluid that the block shows on its outside (0.1.11.456). It is sent for a machine at rest too.
     * <p><b>ZH:</b> 储量，0..1：方块外观上显示的能量或流体（0.1.11.456）。机器静止时也会发送。
     * <p><b>JA:</b> 残量、0..1。ブロックの外側に表示する電力や液体（0.1.11.456）。止まっている機械でも送られる。
     */
    public MachineVitals level(double share) {
        level = Double.isFinite(share) ? 1 + (int) Math.round(Math.clamp(share, 0, 1) * 30) : 0;
        return this;
    }

    /**
     * <b>EN:</b> What lies in its window while it works (0.1.11.456): the piece, what it becomes, how much of this piece is done (0..1),
     * how many ticks one piece takes, and whether it is the last one. The client shows the real goods with it and counts on by itself. Not part of {@link #pack}.
     * <p><b>ZH:</b> 工作时窗口里的东西（0.1.11.456）：正在加工的物品、它会变成什么、这一件完成了多少（0..1）、做一件需要多少刻、是不是最后一件。
     * 客户端据此显示真实的物料，并自行推算进度。不包含在 {@link #pack} 里。
     * <p><b>JA:</b> 稼働中に窓の中にあるもの（0.1.11.456）：加工中のアイテム、できあがる物、この一つの進み具合（0..1）、一つに掛かる tick 数、
     * 最後の一つかどうか。クライアントは実際の品物を表示し、進み具合を自分で数える。{@link #pack} には含まれない。
     */
    public MachineVitals work(ItemStack piece, ItemStack product, double done, double ticks, boolean last) {
        this.piece = piece.isEmpty() ? null : piece.getItem();
        this.product = product.isEmpty() ? null : product.getItem();
        this.done = Double.isFinite(done) ? (float) Math.clamp(done, 0, 1) : 0;
        this.ticks = Double.isFinite(ticks) ? (int) Math.clamp(Math.round(ticks), 0, 1 << 24) : 0;
        this.last = last;
        return this;
    }

    /**
     * <b>EN:</b> The fluid that is seen behind its glass while it works (0.1.11.456). Not part of {@link #pack}.
     * <b>ZH:</b> 工作时玻璃后面看得到的流体（0.1.11.456），不包含在 {@link #pack} 里。
     * <b>JA:</b> 稼働中にガラスの奥に見える液体（0.1.11.456）。{@link #pack} には含まれない。
     */
    public MachineVitals fluid(FluidStack fluid) {
        this.fluid = fluid.isEmpty() ? null : fluid.getFluid();
        return this;
    }

    /**
     * <b>EN:</b> What lies in the cells of its window, one kind in each, at most {@link #MAX_CELLS} (0.1.11.457); an empty stack leaves its cell
     * empty. With a {@link #level} it is shown while the machine rests too. Not part of {@link #pack}.
     * <p><b>ZH:</b> 窗口里各个格子中的东西，每格一种，最多 {@link #MAX_CELLS} 格（0.1.11.457）；空物品表示该格为空。
     * 同时填写了 {@link #level} 时，机器静止也会显示。不包含在 {@link #pack} 里。
     * <p><b>JA:</b> 窓の中の各マスにある物。一マスに一種類、最大 {@link #MAX_CELLS} マス（0.1.11.457）。空のスタックはそのマスが空であることを示す。
     * {@link #level} も書けば、機械が止まっていても表示される。{@link #pack} には含まれない。
     */
    public MachineVitals cells(List<ItemStack> goods) {
        List<Item> out = new ArrayList<>(MAX_CELLS);
        boolean any = false;
        for (int i = 0; i < Math.min(goods.size(), MAX_CELLS); i++) {
            out.add(goods.get(i).getItem());   // air for an empty one
            any |= !goods.get(i).isEmpty();
        }
        cells = any ? List.copyOf(out) : List.of();
        return this;
    }

    private static int step(double share) { return Double.isFinite(share) ? (int) Math.round(Math.clamp(share, 0, 1) * 30) : UNKNOWN; }

    /**
     * <b>EN:</b> Null until somebody decided. <b>ZH:</b> 尚未决定时为 null。<b>JA:</b> 決まるまで null。
     */
    public MachineStatus status() { return status; }

    /**
     * <b>EN:</b> A negative number when unknown; the same for the three below. <b>ZH:</b> 未知时为负数，下面三个相同。
     * <b>JA:</b> 不明なら負の数。以下の三つも同じ。
     */
    public float load() { return load == LOAD_UNKNOWN ? -1 : load / 20f; }
    public float speed() { return share(speed); }
    public float heat() { return share(heat); }
    public float flow() { return share(flow); }
    public int variant() { return variant; }
    public float level() { return level == 0 ? -1 : (level - 1) / 30f; }

    /**
     * <b>EN:</b> Null when nothing was said; the same for the two below. <b>ZH:</b> 没有填写时为 null，下面两个相同。
     * <b>JA:</b> 書かれていなければ null。以下の二つも同じ。
     */
    public @Nullable Item piece() { return piece; }
    public @Nullable Item product() { return product; }
    public @Nullable Fluid fluid() { return fluid; }
    public float done() { return done; }
    public int ticks() { return ticks; }
    public boolean last() { return last; }

    /**
     * <b>EN:</b> Empty when no cell has anything in it; air stands for an empty cell. <b>ZH:</b> 所有格子都空时为空列表；空格子用空气表示。
     * <b>JA:</b> どのマスも空なら空のリスト。空のマスは空気で表す。
     */
    public List<Item> cells() { return cells; }

    private static float share(int step) { return step == UNKNOWN ? -1 : step / 30f; }

    /**
     * <b>EN:</b> All values in one number, as it is sent. <b>ZH:</b> 全部数值合成一个数，用于发送。<b>JA:</b> 送信用に全値を一つの数にする。
     */
    public int pack() {
        return (status == null ? 0 : status.ordinal()) | variant << 2 | load << 5 | speed << 11 | heat << 16 | flow << 21 | level << 26;
    }

    /**
     * <b>EN:</b> The reverse of {@link #pack}. <b>ZH:</b> {@link #pack} 的逆运算。<b>JA:</b> {@link #pack} の逆。
     */
    public MachineVitals unpack(int packed) {
        status = MachineStatus.byId(packed & 3);
        variant = packed >>> 2 & 7;
        load = packed >>> 5 & 63;
        speed = packed >>> 11 & 31;
        heat = packed >>> 16 & 31;
        flow = packed >>> 21 & 31;
        level = packed >>> 26 & 31;
        return this;
    }
}
