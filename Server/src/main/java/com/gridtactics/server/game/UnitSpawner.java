package com.gridtactics.server.game;

import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.PendingSpawn;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.ColorEffects;
import com.gridtactics.server.sim.FieldRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * People released by one card from the three fixed gates in waves.
 */
public final class UnitSpawner {

    private UnitSpawner() {
    }

    /**
     * Spawns units for a played card. At most one unit per gate leaves now; further units wait
     * {@link FieldRules#WAVE_GAP_STEPS} between waves.
     *
     * @return units placed on the field immediately
     */
    public static List<Circle> spawn(RoomState room, int player, int count, String color, UnitIds ids) {
        return spawn(room, player, count, color,
                ColorEffects.startingHits(color), ColorEffects.defaultPower(color), ids);
    }

    public static List<Circle> spawn(RoomState room, int player, int count, String color,
            int hits, double power, UnitIds ids) {
        return spawnGates(room, player, count, color, hits, power, false, ids);
    }

    public static List<Circle> spawn(RoomState room, int player, int count, String color,
            int hits, double power, boolean blink, UnitIds ids) {
        return spawn(room, player, count, color, hits, power, blink, "", ids);
    }

    public static List<Circle> spawn(RoomState room, int player, int count, String color,
            int hits, double power, boolean blink, String rank, UnitIds ids) {
        return spawnGates(room, player, count, color, hits, power, blink, rank, ids);
    }

    /**
     * Spawns a retinue formation: {@code count - 1} escort units leave the gates first, followed by
     * a commander unit from the center gate on the next wave.
     */
    public static List<Circle> spawnRetinue(RoomState room, int player, int count, String color,
            int escortHits, double escortPower, int commanderHits, double commanderPower, UnitIds ids) {
        if (count <= 0) {
            return new ArrayList<>();
        }
        return spawnRetinue(room, player, count, color, escortHits, escortPower,
                commanderHits, commanderPower, "", ids);
    }

    public static List<Circle> spawnRetinue(RoomState room, int player, int count, String color,
            int escortHits, double escortPower, int commanderHits, double commanderPower,
            String rank, UnitIds ids) {
        if (count <= 0) {
            return new ArrayList<>();
        }
        return spawnRetinueGates(room, player, count, color, escortHits, escortPower,
                commanderHits, commanderPower, rank, ids);
    }

    private static List<Circle> spawnRetinueGates(RoomState room, int player, int count, String color,
            int escortHits, double escortPower, int commanderHits, double commanderPower,
            String rank, UnitIds ids) {
        List<Circle> created = new ArrayList<>();
        double startX = player == 1 ? FieldRules.MIN_X : FieldRules.MAX_X;
        double destX = player == 1 ? FieldRules.MAX_X : FieldRules.MIN_X;
        int escorts = Math.max(0, count - 1);
        int gap = Math.max(1, FieldRules.WAVE_GAP_STEPS);
        double spread = CardTag.RETINUE_TARGET_SPREAD;
        double minFocal = FieldRules.DEST_MIN_Y + spread;
        double maxFocal = FieldRules.DEST_MAX_Y - spread;
        double focalY = minFocal + room.getRandom().nextDouble() * (maxFocal - minFocal);
        for (int i = 0; i < escorts; i++) {
            String id = ids.next(player);
            int gateIndex = i % FieldRules.GATE_COUNT;
            double fromY = FieldRules.GATE_Y[gateIndex];
            double offset = (gateIndex - CardTag.RETINUE_COMMANDER_GATE_INDEX) * spread;
            double destY = clampDestY(focalY + offset);
            int wave = i / FieldRules.GATE_COUNT;
            if (wave == 0) {
                created.add(ranked(Circle.between(id, player, startX, fromY, destX, destY,
                        color, escortHits, escortPower), rank));
            } else {
                room.getPendingSpawns().add(new PendingSpawn(
                        id, player, fromY, destY, color, escortHits, escortPower,
                        room.getStep() + wave * gap, false, rank));
            }
        }
        double centerGateY = FieldRules.GATE_Y[CardTag.RETINUE_COMMANDER_GATE_INDEX];
        String commanderId = ids.next(player);
        if (escorts == 0) {
            created.add(ranked(Circle.between(commanderId, player, startX, centerGateY, destX, focalY,
                    color, commanderHits, commanderPower), rank));
        } else {
            int commanderWave = (escorts + FieldRules.GATE_COUNT - 1) / FieldRules.GATE_COUNT;
            room.getPendingSpawns().add(new PendingSpawn(
                    commanderId, player, centerGateY, focalY, color, commanderHits, commanderPower,
                    room.getStep() + commanderWave * gap, false, rank));
        }
        return created;
    }

    /**
     * At most one unit per gate leaves now; the rest wait {@link FieldRules#WAVE_GAP_STEPS}
     * between waves.
     */
    public static List<Circle> spawnGates(RoomState room, int player, int count, String color, UnitIds ids) {
        return spawnGates(room, player, count, color,
                ColorEffects.startingHits(color), ColorEffects.defaultPower(color), ids);
    }

    public static List<Circle> spawnGates(RoomState room, int player, int count, String color,
            int hits, double power, UnitIds ids) {
        return spawnGates(room, player, count, color, hits, power, false, ids);
    }

    public static List<Circle> spawnGates(RoomState room, int player, int count, String color,
            int hits, double power, boolean blink, UnitIds ids) {
        return spawnGates(room, player, count, color, hits, power, blink, "", ids);
    }

    public static List<Circle> spawnGates(RoomState room, int player, int count, String color,
            int hits, double power, boolean blink, String rank, UnitIds ids) {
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
                created.add(ranked(Circle.between(id, player, startX, from.get(i), destX, to.get(i),
                        color, hits, power, blink), rank));
            } else {
                room.getPendingSpawns().add(new PendingSpawn(
                        id, player, from.get(i), to.get(i), color, hits, power,
                        room.getStep() + wave * gap, blink, rank));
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
            created.add(ranked(Circle.between(
                    pending.id(),
                    pending.player(),
                    startX,
                    pending.fromY(),
                    destX,
                    pending.destY(),
                    pending.color(),
                    pending.hits(),
                    pending.power(),
                    pending.blink()), pending.rank()));
        }
        room.getUnits().addAll(created);
        return created;
    }

    public interface UnitIds {
        String next(int player);
    }

    private static Circle ranked(Circle circle, String rank) {
        circle.setRank(rank);
        return circle;
    }

    private static double rangeY(Random random) {
        return FieldRules.DEST_MIN_Y + random.nextDouble() * (FieldRules.DEST_MAX_Y - FieldRules.DEST_MIN_Y);
    }

    private static double clampDestY(double y) {
        return Math.max(FieldRules.DEST_MIN_Y, Math.min(FieldRules.DEST_MAX_Y, y));
    }
}
