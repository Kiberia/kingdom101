package com.gridtactics.server.model;

public enum GamePhase {
    /** Waiting for both seats to send {@code /app/loadingComplete}. */
    LOADING,
    BATTLE,
    GAMEOVER
}
