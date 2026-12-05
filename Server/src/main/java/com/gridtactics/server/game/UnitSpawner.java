package com.gridtactics.server.game;

import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.PendingSpawn;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.FieldRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * People released by one card.
 * {@link FieldRules#SPAWN_GATES}: leave the three fixed gates in waves.
 * {@link FieldRules#SPAWN_WALL}: all appear at once anywhere on the home wall.
 */
public final class UnitSpawner {

    private UnitSpawner() {
    }

    /**
     * Spawns units for a played card. Gate mode may enqueue later waves on {@code room}.
     *
     * @return units placed on the field immediately
     */
    public static List<Circle> spawn(RoomState room, int player, int count, String color, UnitIds ids) {
        if (FieldRules.SPAWN_WALL.equals(room.getSpawnMode())) {
            return spawnWall(player, count, color, room.getUnits(), room.getRandom(), ids);
        }
        return spawnGates(room, player, count, color, ids);
    }

    /** Wall mode: every unit of the card appears now on a free y of the home wall. */
    public static List<Circle> spawnWall(int player, int count, String color, List<Circle> existing, Random random,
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
        Collections.sort(from);
        Collections.sort(to);
        for (int i = 0; i < count; i++) {
            created.add(Circle.between(ids.next(player), player, startX, from.get(i), destX, to.get(i), color));
        }
        return created;
    }

    /**
     * Gates mode: at most one unit per gate leaves now; the rest wait
     * {@link FieldRules#WAVE_GAP_STEPS} between waves.
     */
    public static List<Circle> spawnGates(RoomState room, int player, int count, String color, UnitIds ids) {
        List<Circle> created = new ArrayList<>();
        if (count <= 0) {
            return created;
        }
        double startX = player == 1 ? FieldRules.MIN_X : FieldRules.MAX_X;
        double destX = player == 1 ? FieldRules.MAX_X : FieldRules.MIN_X;
        List<Double> from = new ArrayList<>();
        List<Double> to = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            from.add(FieldRules.GATE_Y[i % FieldRules.GATE_COUNT]);
            to.add(rangeY(room.getRandom()));
        }
        Collections.sort(to);
        int gap = Math.max(1, FieldRules.WAVE_GAP_STEPS);
        for (int i = 0; i < count; i++) {
            String id = ids.next(player);
            int wave = i / FieldRules.GATE_COUNT;
            if (wave == 0) {
                created.add(Circle.between(id, player, startX, from.get(i), destX, to.get(i), color));
            } else {
                room.getPendingSpawns().add(new PendingSpawn(
                        id, player, from.get(i), to.get(i), color, room.getStep() + wave * gap));
            }
        }
        return created;
    }

    /**
     * Places every pending unit whose release step has arrived.
     *
     * @return units added this call
     */
    public static List<Circle> releaseDue(RoomState room) {
        List<Circle> created = new ArrayList<>();
        Iterator<PendingSpawn> it = room.getPendingSpawns().iterator();
        while (it.hasNext()) {
            PendingSpawn pending = it.next();
            if (pending.releaseStep() > room.getStep()) {
                continue;
            }
            it.remove();
            double startX = pending.player() == 1 ? FieldRules.MIN_X : FieldRules.MAX_X;
            double destX = pending.player() == 1 ? FieldRules.MAX_X : FieldRules.MIN_X;
            created.add(Circle.between(
                    pending.id(),
                    pending.player(),
                    startX,
                    pending.fromY(),
                    destX,
                    pending.destY(),
                    pending.color()));
        }
        room.getUnits().addAll(created);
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
