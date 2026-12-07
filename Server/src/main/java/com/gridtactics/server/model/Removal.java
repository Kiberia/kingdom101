package com.gridtactics.server.model;

import com.gridtactics.server.sim.ColorEffects;

public record Removal(String id, int player, String reason, double x, double y, String color, double power) {

    public static final String COLLISION = "collision";
    public static final String EXIT = "exit";
    /** Green reached the enemy wall: turns around and runs home (heals on home exit). */
    public static final String TURN = "turn";
    /** Unit triggered its one-time blink leap (x, y record the jump origin). */
    public static final String BLINK = "blink";

    public Removal(String id, int player, String reason, double x, double y) {
        this(id, player, reason, x, y, null, ColorEffects.DEFAULT_EXIT_DAMAGE);
    }

    public Removal(String id, int player, String reason, double x, double y, String color) {
        this(id, player, reason, x, y, color, ColorEffects.defaultPower(color));
    }
}
