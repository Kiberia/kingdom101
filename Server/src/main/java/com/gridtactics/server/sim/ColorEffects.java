package com.gridtactics.server.sim;

/**
 * Per-color unit traits. Keep numbers equal to {@code shared/field.json}.
 */
public final class ColorEffects {

    public static final double RED_SPEED = 1.1;
    /** Green heals this much when it reaches home after the enemy wall (no wall damage either way). */
    public static final double GREEN_HEAL = 1.0;
    public static final double YELLOW_EXIT_DAMAGE = 0.5;
    public static final int YELLOW_HITS = 2;
    public static final double BLUE_AMPLITUDE = 0.25;
    public static final double DEFAULT_EXIT_DAMAGE = 1.0;

    private ColorEffects() {
    }

    public static double speedMult(String color) {
        return "red".equals(color) ? RED_SPEED : 1.0;
    }

    public static int startingHits(String color) {
        return "yellow".equals(color) ? YELLOW_HITS : 1;
    }

    public static boolean isBlue(String color) {
        return "blue".equals(color);
    }

    public static boolean isYellow(String color) {
        return "yellow".equals(color);
    }

    public static boolean isGreen(String color) {
        return "green".equals(color);
    }

    /** Damage dealt to the wall owner when this unit leaves the field via exit. */
    public static double exitWallDamage(String color) {
        if (isGreen(color)) {
            return 0.0;
        }
        if (isYellow(color)) {
            return YELLOW_EXIT_DAMAGE;
        }
        return DEFAULT_EXIT_DAMAGE;
    }
}
