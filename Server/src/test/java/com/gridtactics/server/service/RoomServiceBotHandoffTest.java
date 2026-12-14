package com.gridtactics.server.service;

import com.gridtactics.server.game.CardCatalog;
import com.gridtactics.server.game.MatchFlow;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.RoomState;
import java.util.List;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.support.ExecutorSubscribableChannel;

/**
 * Live {@link RoomService} tick must open a bot wait after resolve (including march
 * expiring between 250ms ticks).
 */
public final class RoomServiceBotHandoffTest {

    public static void main(String[] args) {
        matchFlowHandsOffToBotAfterResolve();
        botScheduledAfterResolveEnds();
        botScheduledWhenMarchExpiredBetweenTicks();
        System.out.println("ok");
    }

    private static void matchFlowHandsOffToBotAfterResolve() {
        RoomState room = bareRoom("flow-handoff");
        primePlay(room, CardCatalog.card("yellow", "8"));
        MatchFlow.play(room, 1, "yellow", "8");
        check(room.getPendingNextTurn() == 2, "bot seat pending after play");
        fastResolve(room);
        check(room.getTurn() == 2, stateLine(room, "matchflow turn"));
        check(!MatchFlow.isResolving(room), "matchflow think");
    }

    private static RoomState bareRoom(String id) {
        RoomState room = new RoomState(
                "room-" + id,
                List.of(
                        new PlayerInfo("p1", "ada", 1),
                        new PlayerInfo("p2", "bot", 2)));
        MatchFlow.deal(room);
        room.setPhase(GamePhase.BATTLE);
        room.setTurn(1);
        return room;
    }

    /** Put `play` on top of hand without truce (keep a second card). */
    private static void primePlay(RoomState room, com.gridtactics.server.model.Card play) {
        var hand = room.hand(1);
        hand.remove(play);
        hand.add(0, play);
        check(hand.size() >= 2, "need spare card so settle/truce does not fire mid-resolve");
    }

    private static void fastResolve(RoomState room) {
        int guard = 0;
        while (MatchFlow.isResolving(room) && guard++ < 400) {
            if (!MatchFlow.isSpawning(room) && MatchFlow.isMarching(room)) {
                room.setMarchUntilMs(0);
            }
            MatchFlow.march(room);
        }
    }

    private static void botScheduledAfterResolveEnds() {
        RoomService service = newService();
        RoomState room = vsBotRoom(service, "bot-after-resolve");
        primePlay(room, CardCatalog.card("yellow", "8"));
        room.hand(2).clear();
        room.hand(2).add(CardCatalog.card("yellow", "9"));
        MatchFlow.play(room, 1, "yellow", "8");
        check(drainUntilBotThink(room, service), stateLine(room, "bot think opened"));
    }

    private static void botScheduledWhenMarchExpiredBetweenTicks() {
        RoomService service = newService();
        RoomState room = vsBotRoom(service, "bot-spawn-unlock");
        primePlay(room, CardCatalog.card("yellow", "8"));
        room.hand(2).clear();
        room.hand(2).add(CardCatalog.card("yellow", "9"));
        MatchFlow.play(room, 1, "yellow", "8");
        check(room.getPendingNextTurn() == 2, "bot seat pending");
        // Spawn finishes on a MatchFlow.march before the RoomService tick — pending clears,
        // march continues. The next tick must still open the bot wait.
        while (MatchFlow.isSpawning(room)) {
            MatchFlow.march(room);
        }
        check(room.getPendingNextTurn() == 0, "pending cleared on spawn unlock");
        check(room.getTurn() == 2, "turn already bot during march");
        check(MatchFlow.isMarching(room), "march still open");
        check(room.getTurnDeadlineMs() == 0, "bot not scheduled yet");
        service.stepBattleTick(room.getRoomId());
        check(room.getTurnDeadlineMs() > 0, stateLine(room, "bot scheduled after tick"));
    }

    private static RoomService newService() {
        return new RoomService(new SimpMessagingTemplate(new ExecutorSubscribableChannel()));
    }

    private static RoomState vsBotRoom(RoomService service, String id) {
        RoomState room = service.createRoom(
                "room-" + id,
                List.of(
                        new PlayerInfo("p1", "ada", 1),
                        new PlayerInfo("p2", "bot", 2)));
        room.setVsBot(true);
        room.setBotPlayerNumber(2);
        room.setPlayer1SecretKey("k1");
        room.setPlayer2SecretKey("k2");
        synchronized (room) {
            MatchFlow.deal(room);
            room.setPhase(GamePhase.BATTLE);
            room.setStep(0);
            room.setRemoved(List.of());
            room.setTurn(1);
        }
        return room;
    }

    /**
     * Fast-forward resolve and stop as soon as the bot seat has a think timer, before the
     * scheduled botPlay can fire and hand back to the human.
     */
    private static boolean drainUntilBotThink(RoomState room, RoomService service) {
        int guard = 0;
        while (room.getPhase() == GamePhase.BATTLE && guard++ < 400) {
            if (!MatchFlow.isSpawning(room) && MatchFlow.isMarching(room)) {
                room.setMarchUntilMs(0);
            }
            service.stepBattleTick(room.getRoomId());
            if (!MatchFlow.isResolving(room)
                    && room.getTurn() == 2
                    && room.getTurnDeadlineMs() > 0
                    && room.getPendingNextTurn() == 0) {
                return true;
            }
        }
        return false;
    }

    private static String stateLine(RoomState room, String label) {
        return label + " (turn=" + room.getTurn()
                + " pending=" + room.getPendingNextTurn()
                + " resolving=" + MatchFlow.isResolving(room)
                + " deadline=" + room.getTurnDeadlineMs() + ")";
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}