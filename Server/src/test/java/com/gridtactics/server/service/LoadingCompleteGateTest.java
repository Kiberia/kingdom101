package com.gridtactics.server.service;

import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.RoomState;
import java.util.List;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.support.ExecutorSubscribableChannel;

/** Match and hourglass stay closed until every seat sends {@code loadingComplete}. */
public final class LoadingCompleteGateTest {

    public static void main(String[] args) {
        vsBotWaitsForHumanThenOpensBattle();
        pvpNeedsBothSeats();
        hourglassZeroWhileLoading();
        System.out.println("ok");
    }

    private static void vsBotWaitsForHumanThenOpensBattle() {
        RoomService service = newService();
        RoomState room = service.createRoom(
                "room-bot-load",
                List.of(new PlayerInfo("p1", "ada", 1), new PlayerInfo("p2", "bot", 2)));
        room.setVsBot(true);
        room.setBotPlayerNumber(2);
        room.setPlayer1SecretKey("k1");
        room.setPlayer2SecretKey("k2");
        service.startRoom(room);
        check(room.getPhase() == GamePhase.LOADING, "vsBot starts LOADING");
        check(room.getTurnDeadlineMs() == 0, "no hourglass before ready");
        check(room.isLoadingComplete(2), "bot seat pre-marked");
        check(!room.allLoadingComplete(), "human not ready yet");
        check(room.getDeck().isEmpty(), "not dealt yet");

        service.loadingComplete("room-bot-load", "p1", "k1");
        check(room.getPhase() == GamePhase.BATTLE, "battle after human loadingComplete");
        check(room.allLoadingComplete(), "all ready");
        check(!room.getDeck().isEmpty() || room.hand(1).size() + room.hand(2).size() > 0, "dealt");
        check(room.topDiscard() != null, "openMatch played");
        // Opening card may still be spawning — hourglass waits until waves finish.
        check(
                room.getTurnDeadlineMs() > 0
                        || room.getTurn() == 2
                        || !room.getPendingSpawns().isEmpty()
                        || !room.getUnits().isEmpty(),
                "openMatch advanced the field");
    }

    private static void pvpNeedsBothSeats() {
        RoomService service = newService();
        RoomState room = service.createRoom(
                "room-pvp-load",
                List.of(new PlayerInfo("p1", "ada", 1), new PlayerInfo("p2", "bob", 2)));
        room.setPlayer1SecretKey("k1");
        room.setPlayer2SecretKey("k2");
        service.startRoom(room);
        check(room.getPhase() == GamePhase.LOADING, "pvp LOADING");
        service.loadingComplete("room-pvp-load", "p1", "k1");
        check(room.getPhase() == GamePhase.LOADING, "still loading after one seat");
        check(room.getTurnDeadlineMs() == 0, "still no hourglass");
        service.loadingComplete("room-pvp-load", "p2", "k2");
        check(room.getPhase() == GamePhase.BATTLE, "battle after both");
    }

    private static void hourglassZeroWhileLoading() {
        RoomService service = newService();
        RoomState room = service.createRoom(
                "room-load-deadline",
                List.of(new PlayerInfo("p1", "ada", 1), new PlayerInfo("p2", "bot", 2)));
        room.setVsBot(true);
        room.setBotPlayerNumber(2);
        room.setPlayer1SecretKey("k1");
        room.setPlayer2SecretKey("k2");
        service.startRoom(room);
        check(room.getTurnDeadlineMs() == 0, "deadline cleared on startRoom");
        // Duplicate loadingComplete after battle must not break.
        service.loadingComplete("room-load-deadline", "p1", "k1");
        long deadline = room.getTurnDeadlineMs();
        service.loadingComplete("room-load-deadline", "p1", "k1");
        check(room.getPhase() == GamePhase.BATTLE, "stays BATTLE");
        check(room.getTurnDeadlineMs() == deadline, "duplicate does not reset deadline");
    }

    private static RoomService newService() {
        return new RoomService(new SimpMessagingTemplate(new ExecutorSubscribableChannel()));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
