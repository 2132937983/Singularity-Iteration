package com.miophas.singularity_iteration.common.blockentity.producer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;

/** 0.1.11.403: a distributor that fills its sides one after the other, in an order the player sets. */
public interface PriorityDistributor {
    /** The sides it gives to, the first one first. */
    List<Direction> getPriority();

    /** The front (it takes things in there) and a side named twice are left out. */
    void setPriority(List<Direction> priorities);

    Direction getFacing();

    /** An order as one number for a menu: an octal digit for each place, 1 + the side. */
    static int code(List<Direction> order) {
        int code = 0;
        for (int i = order.size() - 1; i >= 0; i--) code = code << 3 | 1 + order.get(i).get3DDataValue();
        return code;
    }

    static List<Direction> order(int code) {
        List<Direction> order = new ArrayList<>();
        for (int left = code; left != 0; left >>>= 3) order.add(Direction.from3DDataValue((left & 7) - 1));
        return order;
    }

    /** The order after the key of {@code side} in {@code row} is pressed: the key of its own row takes it out, any other moves it there. */
    static List<Direction> pressed(List<Direction> now, int row, Direction side) {
        List<Direction> next = new ArrayList<>(now);
        int at = next.indexOf(side);
        next.remove(side);
        if (at != row) next.add(Math.min(row, next.size()), side);
        return next;
    }
}
