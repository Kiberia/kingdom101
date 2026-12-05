package com.gridtactics.server.game;

/**
 * Serverless full-match checks. Run from repo root after {@code mvnw test-compile}:
 * {@code java -cp "Server\target\classes;Server\target\test-classes" com.gridtactics.server.game.MatchSimulatorTest}
 */
public final class MatchSimulatorTest {

    public static void main(String[] args) {
        sameSeedIsDeterministic();
        oneMatchEndsWithWinner();
        hundredMatchesFinish();
        System.out.println("MatchSimulatorTest ok");
    }

    private static void sameSeedIsDeterministic() {
        MatchSimulator.Result a = MatchSimulator.run("sim-deterministic");
        MatchSimulator.Result b = MatchSimulator.run("sim-deterministic");
        check(a.winner().equals(b.winner()), "winner");
        check(a.damage1() == b.damage1() && a.damage2() == b.damage2(), "damage");
        check(a.rounds() == b.rounds() && a.steps() == b.steps(), "length");
        check(a.plays() == b.plays() && a.ticks() == b.ticks(), "plays");
    }

    private static void oneMatchEndsWithWinner() {
        MatchSimulator.Result result = MatchSimulator.run("sim-one");
        check(!"aborted".equals(result.winner()), "finished " + result);
        check("1".equals(result.winner()) || "2".equals(result.winner()) || "draw".equals(result.winner()),
                "winner code " + result.winner());
        check(result.plays() > 0, "someone played");
        check(result.steps() > 0, "field moved");
    }

    private static void hundredMatchesFinish() {
        int p1 = 0;
        int p2 = 0;
        int draw = 0;
        for (int i = 0; i < 100; i++) {
            MatchSimulator.Result result = MatchSimulator.run("sim-batch-" + i);
            check(!"aborted".equals(result.winner()), "aborted " + i + " " + result);
            switch (result.winner()) {
                case "1" -> p1++;
                case "2" -> p2++;
                case "draw" -> draw++;
                default -> check(false, "bad winner " + result.winner());
            }
            check(result.damage1() >= 0 && result.damage2() >= 0, "damage signs");
        }
        check(p1 + p2 + draw == 100, "count");
        System.out.printf("100 matches: p1=%d p2=%d draw=%d%n", p1, p2, draw);
    }

    private static void check(boolean ok, String label) {
        if (!ok) {
            throw new AssertionError(label);
        }
    }
}
