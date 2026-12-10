package com.gridtactics.server.service;

/**
 * Matchmaking edges that used to leave two waiters unpaired.
 * Run: {@code java -cp "Server/target/classes;Server/target/test-classes" com.gridtactics.server.service.LobbyMatchTest}
 */
public final class LobbyMatchTest {

    public static void main(String[] args) {
        eligibilitySurvivesOnePingPeriod();
        System.out.println("ok");
    }

    private static void eligibilitySurvivesOnePingPeriod() {
        LobbyService.PlayerEntry entry = new LobbyService.PlayerEntry("p1", "ada");
        long joined = 1_000_000L;
        entry.setLastPingAtMs(joined);
        check(!entry.hasMissedHeartbeat(joined + LobbyService.PING_INTERVAL_MS, LobbyService.ELIGIBLE_AFTER_MS),
                "still eligible at one ping period");
        check(!entry.hasMissedHeartbeat(joined + LobbyService.ELIGIBLE_AFTER_MS, LobbyService.ELIGIBLE_AFTER_MS),
                "eligible at the grace boundary");
        check(entry.hasMissedHeartbeat(joined + LobbyService.ELIGIBLE_AFTER_MS + 1, LobbyService.ELIGIBLE_AFTER_MS),
                "ineligible after the grace window");
    }

    private static void check(boolean ok, String label) {
        if (!ok) {
            throw new AssertionError(label);
        }
    }
}
