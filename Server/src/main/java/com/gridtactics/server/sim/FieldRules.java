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
    /** Vertical bounds for unit attack targets on the enemy wall. */
    public static final double DEST_MIN_Y = -2.5;
    public static final double DEST_MAX_Y = 2.5;
    public static final double RADIUS = 0.05;
    /** Distance the center travels on each server step. */
    public static final double STEP = 0.05;
    /** Pace for the opening of a turn ({@code paceOpenMs}). */
    public static final double SPEED = 0.6;
    /** Pace after the opening, before the crawl ({@code paceMidMs}). */
    public static final double MID_SPEED = 0.3;
    /** Pace for the rest of the turn hourglass — almost still, so waiting is not free. */
    public static final double CRAWL_SPEED = 0.01;
    /** Pace when the round closes, or when the deck is empty and nobody can play. */
    public static final double FAST_SPEED = 1.8;
    /** Kept in sync with {@code shared/field.json}; unused by the live sweep collider. */
    public static final double CELL = 0.5;
    /** Used by {@link CircleSpawner} motion openings only. */
    public static final int UNITS_PER_PLAYER = 4;
    /** How often the field ticks (250 ms; at {@link #STEP} = 0.05 that is 0.2 per second). */
    public static final long STEP_MS = 250;
    /** Far enough for a unit to walk the full width at one {@link #STEP} per tick. */
    public static final int MAX_STEPS = 800;

    /** Fixed gate Y on each wall. Keep equal to {@code gateY} in field.json. */
    public static final double[] GATE_Y = {-2, 0, 2};
    public static final int GATE_COUNT = GATE_Y.length;
    /** Delay between launch waves when more units than gates. */
    public static final long WAVE_GAP_MS = 250;
    public static final int WAVE_GAP_STEPS = (int) (WAVE_GAP_MS / STEP_MS);

    private FieldRules() {
    }
}
