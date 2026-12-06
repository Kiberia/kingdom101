package com.gridtactics.server.model;

public record Removal(String id, int player, String reason, double x, double y, String color) {

    public static final String COLLISION = "collision";
    public static final String EXIT = "exit";
    /** Green reached the enemy wall: turns around and runs home (heals on home exit). */
    public static final String TURN = "turn";

    public Removal(String id, int player, String reason, double x, double y) {
        this(id, player, reason, x, y, null);
    }
}
