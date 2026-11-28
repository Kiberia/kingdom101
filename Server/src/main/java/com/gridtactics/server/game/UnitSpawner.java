package com.gridtactics.server.game;

import com.gridtactics.server.model.Circle;
import com.gridtactics.server.sim.FieldRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * People released by one card. Player 1 runs from x = 0 to x = 5.
 * Player 2 runs from x = 5 to x = 0. Each person has their own start y and destination y.
 */
public final class UnitSpawner {

    private UnitSpawner() {
    }

    public static List<Circle> spawn(int player, int count, String color, List<Circle> existing, Random random,
                                      UnitIds ids) {
        List<Circle> created = new ArrayList<>();
        if (count <= 0) {
            return created;
        }
        double startX = player == 1 ? FieldRules.MIN_X : FieldRules.MAX_X;
        double destX = player == 1 ? FieldRules.MAX_X : FieldRules.MIN_X;
        List<Double> taken = railYs(existing, startX);
        List<Double> from = new ArrayList<>();
        List<Double> to = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double fromY = openY(random, taken);
            taken.add(fromY);
            from.add(fromY);
            to.add(rangeY(random));
        }
        // Same order on both rails, so one card's people do not cross and erase each other.
        Collections.sort(from);
        Collections.sort(to);
        for (int i = 0; i < count; i++) {
            created.add(Circle.between(ids.next(player), player, startX, from.get(i), destX, to.get(i), color));
        }
        return created;
    }

    public interface UnitIds {
        String next(int player);
    }

    private static List<Double> railYs(List<Circle> existing, double startX) {
        List<Double> taken = new ArrayList<>();
        double near = FieldRules.RADIUS * 2;
        for (Circle circle : existing) {
            if (Math.abs(circle.getX() - startX) <= near) {
                taken.add(circle.getY());
            }
        }
        return taken;
    }

    private static double rangeY(Random random) {
        return FieldRules.MIN_Y + random.nextDouble() * (FieldRules.MAX_Y - FieldRules.MIN_Y);
    }

    private static double openY(Random random, List<Double> taken) {
        double gap = FieldRules.RADIUS * 2 + 1e-3;
        for (int attempt = 0; attempt < 40; attempt++) {
            double y = rangeY(random);
            if (clear(y, taken, gap)) {
                return y;
            }
        }
        double span = FieldRules.MAX_Y - FieldRules.MIN_Y;
        return FieldRules.MIN_Y + ((taken.size() + 0.5) % Math.max(1, span / gap)) * gap;
    }

    private static boolean clear(double y, List<Double> taken, double gap) {
        for (double other : taken) {
            if (Math.abs(other - y) < gap) {
                return false;
            }
        }
        return true;
    }
}
