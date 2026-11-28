package com.gridtactics.server.sim;

/**
 * Field and step size. Keep these equal to {@code shared/field.json}.
 * Player 1 is at ({@link #MIN_X}, 0). Player 2 is at ({@link #MAX_X}, 0).
 */
public final class FieldRules {

    public static final double MIN_X = 0;
    public static final double MAX_X = 25;
    public static final double MIN_Y = -3;
    public static final double MAX_Y = 3;
    public static final double RADIUS = 0.05;
    /** Distance the center travels on each server step. */
    public static final double STEP = 0.05;
    /** Pace after the first 10 seconds of a turn. */
    public static final double SPEED = 1.25;
    /** Pace during the first 10 seconds of a turn. */
    public static final double SLOW_SPEED = 0.75;
    /** Pace when the round closes, or when the deck is empty and nobody can play. */
    public static final double FAST_SPEED = 3.75;
    /** Squares used to limit collision checks to a cell and its neighbors. */
    public static final double CELL = 0.5;
    public static final int UNITS_PER_PLAYER = 4;
    /** How often the field takes one {@link #STEP}. 500 ms at {@link #STEP} is 0.1 per second. */
    public static final long STEP_MS = 500;
    /** Safety stop so a stuck field cannot tick forever. */
    /** Far enough for a unit to walk the full width at one {@link #STEP} per tick. */
    public static final int MAX_STEPS = 800;

    private FieldRules() {
    }
}
