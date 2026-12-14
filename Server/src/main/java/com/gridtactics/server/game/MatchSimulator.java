package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.FieldRules;
import java.util.List;

/**
 * Full card match without Spring: same rules as {@link MatchFlow} + the bot path in
 * {@code RoomService} (random legal card, one draw per turn, cover sixes, pass when stuck).
 * Field ticks use a virtual clock so pace does not depend on wall time.
 */
public final class MatchSimulator {

    /** Hard stop so a broken room cannot spin forever. */
    private static final int MAX_TICKS = 500_000;

    private MatchSimulator() {
    }

    public record Result(
            String winner,
            double damage1,
            double damage2,
            int rounds,
            int steps,
            int plays,
            int ticks) {
    }

    /** One match. Seed comes from {@code roomId} via {@link RoomState}'s random. */
    public static Result run(String roomId) {
        RoomState room = new RoomState(roomId, List.of(
                new PlayerInfo("p1", "sim1", 1),
                new PlayerInfo("p2", "sim2", 2)));
        MatchFlow.deal(room);
        long now = 1_000_000L;
        MatchFlow.openMatch(room);
        if (!room.isRoundClosed() && room.getMarchUntilMs() > 0) {
            room.setMarchUntilMs(now + FieldRules.MARCH_MS);
            room.refreshPace(now);
        }
        if (room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed() && !MatchFlow.isSpawning(room)) {
            room.beginTurn(now);
        }
        int plays = 1;
        int ticks = 0;
        while (room.getPhase() == GamePhase.BATTLE && ticks < MAX_TICKS) {
            if (room.isRoundClosed()) {
                now = fieldTick(room, now);
                ticks++;
                continue;
            }
            if (MatchFlow.isSpawning(room)) {
                now = fieldTick(room, now);
                ticks++;
                if (room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed() && !MatchFlow.isSpawning(room)) {
                    resolveStuck(room);
                    if (room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed()) {
                        room.beginTurn(now);
                    }
                }
                continue;
            }
            int wait = CardCatalog.BOT_MIN_MS
                    + room.getRandom().nextInt(CardCatalog.BOT_MAX_MS - CardCatalog.BOT_MIN_MS + 1);
            int thinkTicks = Math.max(1, wait / (int) FieldRules.STEP_MS);
            for (int i = 0; i < thinkTicks && room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed(); i++) {
                now = fieldTick(room, now);
                ticks++;
            }
            if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
                continue;
            }
            if (act(room)) {
                plays++;
                // play() stamps march with wall clock; retarget it onto the sim clock
                if (!room.isRoundClosed() && room.getMarchUntilMs() > 0) {
                    room.setMarchUntilMs(now + FieldRules.MARCH_MS);
                    room.refreshPace(now);
                }
            }
            resolveStuck(room);
            if (room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed() && !MatchFlow.isSpawning(room)) {
                room.beginTurn(now);
            }
        }
        String winner = room.getWinner();
        if (winner == null || winner.isEmpty()) {
            winner = MatchFlow.stalledWinner(room);
            if (winner == null) {
                winner = "aborted";
            } else {
                MatchFlow.finish(room, winner);
            }
        }
        return new Result(
                winner,
                room.getDamage1(),
                room.getDamage2(),
                room.getRound(),
                room.getStep(),
                plays,
                ticks);
    }

    /**
     * Batch of matches with distinct room ids. Prints a one-line summary and returns counts.
     *
     * @param args optional count (default 1000)
     */
    public static void main(String[] args) {
        int n = 1000;
        if (args.length > 0) {
            n = Integer.parseInt(args[0]);
        }
        int p1 = 0;
        int p2 = 0;
        int draw = 0;
        int aborted = 0;
        double damage1 = 0;
        double damage2 = 0;
        long rounds = 0;
        long steps = 0;
        long plays = 0;
        for (int i = 0; i < n; i++) {
            Result result = run("match-sim-" + i);
            switch (result.winner()) {
                case "1" -> p1++;
                case "2" -> p2++;
                case "draw" -> draw++;
                default -> aborted++;
            }
            damage1 += result.damage1();
            damage2 += result.damage2();
            rounds += result.rounds();
            steps += result.steps();
            plays += result.plays();
        }
        System.out.printf(
                "matches=%d p1=%d (%.1f%%) p2=%d (%.1f%%) draw=%d (%.1f%%) aborted=%d%n",
                n,
                p1,
                100.0 * p1 / n,
                p2,
                100.0 * p2 / n,
                draw,
                100.0 * draw / n,
                aborted);
        System.out.printf(
                "avg damage1=%.1f damage2=%.1f rounds=%.1f steps=%.1f plays=%.1f%n",
                damage1 / (double) n,
                damage2 / (double) n,
                rounds / (double) n,
                steps / (double) n,
                plays / (double) n);
    }

    /** Bot turn: play a random legal card, else draw once, else cover a six, else do nothing. */
    static boolean act(RoomState room) {
        int player = room.getTurn();
        Card card = MatchFlow.randomLegal(room, player);
        if (card == null && room.isMustCover()) {
            MatchFlow.drawUntilPlayable(room, player);
            card = MatchFlow.randomLegal(room, player);
        } else if (card == null && MatchFlow.canDraw(room)) {
            MatchFlow.draw(room, player);
            card = MatchFlow.randomLegal(room, player);
        }
        if (card == null) {
            return false;
        }
        return MatchFlow.autoPlay(room, player, card) == null;
    }

    /** Same stuck / truce / settle path as {@code RoomService.resolveStuck}. */
    static void resolveStuck(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        MatchFlow.truce(room);
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed() || MatchFlow.isSpawning(room)) {
            return;
        }
        int guard = 0;
        while (room.getPhase() == GamePhase.BATTLE
                && !MatchFlow.canPlay(room, room.getTurn())
                && guard < 2) {
            if (MatchFlow.canDraw(room)) {
                break;
            }
            MatchFlow.pass(room);
            guard++;
        }
        MatchFlow.settle(room);
    }

    private static long fieldTick(RoomState room, long now) {
        now += FieldRules.STEP_MS;
        int round = room.getRound();
        MatchFlow.march(room, now);
        if (room.getPhase() == GamePhase.BATTLE) {
            MatchFlow.settle(room);
            if (room.getPhase() == GamePhase.BATTLE && room.getRound() != round) {
                room.beginTurn(now);
            }
        }
        return now;
    }
}
