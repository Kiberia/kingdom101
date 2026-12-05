package com.gridtactics.server.sim;

/**
 * Field and step size. Keep these equal to {@code shared/field.json}.
 * Player 1 is at ({@link #MIN_X}, 0). Player 2 is at ({@link #MAX_X}, 0).
 */
public final class FieldRules {

    public static final double MIN_X = 0;
    public static final double MAX_X = 12;
    public static final double MIN_Y = -3;
    public static final double MAX_Y = 3;
    public static final double RADIUS = 0.05;
    /** Distance the center travels on each server step. */
    public static final double STEP = 0.05;
    /** Pace after the first 10 seconds of a turn. */
    public static final double SPEED = 0.6;
    /** Pace during the first 10 seconds of a turn. */
    public static final double SLOW_SPEED = 0.4;
    /** Pace when the round closes, or when the deck is empty and nobody can play. */
    public static final double FAST_SPEED = 1.8;
    /** Kept in sync with {@code shared/field.json}; unused by the live sweep collider. */
    public static final double CELL = 0.5;
    /** Used by {@link CircleSpawner} motion openings only. */
    public static final int UNITS_PER_PLAYER = 4;
    /** How often the field takes one {@link #STEP}. 500 ms at {@link #STEP} is 0.1 per second. */
    public static final long STEP_MS = 500;
    /** Far enough for a unit to walk the full width at one {@link #STEP} per tick. */
    public static final int MAX_STEPS = 800;

    /** Fixed gate Y on each wall. Keep equal to {@code gateY} in field.json. */
    public static final double[] GATE_Y = {-2, 0, 2};
    public static final int GATE_COUNT = GATE_Y.length;
    /** Delay between launch waves when more units than gates. */
    public static final long WAVE_GAP_MS = 500;
    public static final int WAVE_GAP_STEPS = (int) (WAVE_GAP_MS / STEP_MS);

    public static final String SPAWN_GATES = "gates";
    public static final String SPAWN_WALL = "wall";
    /** Default spawn mode from field.json. */
    public static final String SPAWN_MODE = SPAWN_GATES;

    private FieldRules() {
    }

    public static String normalizeSpawnMode(String raw) {
        if (raw == null) {
            return SPAWN_MODE;
        }
        String mode = raw.trim().toLowerCase();
        if (SPAWN_WALL.equals(mode)) {
            return SPAWN_WALL;
        }
        return SPAWN_GATES;
    }
}
