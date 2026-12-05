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
        int releaseStep) {
}
