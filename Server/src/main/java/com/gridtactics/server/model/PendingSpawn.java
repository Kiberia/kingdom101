package com.gridtactics.server.model;

/**
 * A unit waiting for a later gate wave. Released when {@link RoomState#getStep()} reaches
 * {@link #releaseStep()}.
 */
public record PendingSpawn(
        String id,
        int player,
        double fromY,
        double destY,
        String color,
        int hits,
        double power,
        int releaseStep,
        boolean blink,
        String rank) {

    public PendingSpawn(
            String id,
            int player,
            double fromY,
            double destY,
            String color,
            int hits,
            double power,
            int releaseStep,
            boolean blink) {
        this(id, player, fromY, destY, color, hits, power, releaseStep, blink, "");
    }

    public PendingSpawn(
            String id,
            int player,
            double fromY,
            double destY,
            String color,
            int hits,
            double power,
            int releaseStep) {
        this(id, player, fromY, destY, color, hits, power, releaseStep, false, "");
    }
}
