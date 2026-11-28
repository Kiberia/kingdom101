package com.gridtactics.server.service;

import com.gridtactics.server.game.CardCatalog;
import com.gridtactics.server.game.MatchFlow;
import com.gridtactics.server.model.Card;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.RoomMessage;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.model.User;
import com.gridtactics.server.sim.FieldRules;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class RoomService {

    private final SimpMessagingTemplate messaging;
    private final UserService userService;

    private final Map<String, RoomState> rooms = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> tickTimers = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> candles = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> botTurns = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);


    public RoomService(SimpMessagingTemplate messaging, UserService userService) {
        this.messaging = messaging;
        this.userService = userService;
    }

    public RoomState createRoom(String roomId, List<PlayerInfo> players) {
        RoomState room = new RoomState(roomId, players);
        rooms.put(roomId, room);
        return room;
    }

    public synchronized void startRoom(RoomState room) {
        MatchFlow.deal(room);
        room.setPhase(GamePhase.BATTLE);
        room.setStep(0);
        room.setRemoved(List.of());
        room.setTurn(1);
        resolveStuck(room);
        handOff(room);
        pushState(room);
        ScheduledFuture<?> future = scheduler.scheduleAtFixedRate(
                () -> tick(room.getRoomId()),
                FieldRules.STEP_MS,
                FieldRules.STEP_MS,
                TimeUnit.MILLISECONDS);
        tickTimers.put(room.getRoomId(), future);
    }

    private synchronized void tick(String roomId) {
        RoomState room = rooms.get(roomId);
        if (room == null || room.getPhase() != GamePhase.BATTLE) {
            cancelTick(roomId);
            cancelCandle(roomId);
            cancelBot(roomId);
            return;
        }
        MatchFlow.march(room);
        if (room.getPhase() == GamePhase.BATTLE) {
            int round = room.getRound();
            MatchFlow.settle(room);
            if (room.getPhase() == GamePhase.BATTLE && room.getRound() != round) {
                handOff(room);
            }
        }
        pushState(room);
        if (room.getPhase() == GamePhase.GAMEOVER) {
            cancelTick(roomId);
            cancelCandle(roomId);
            cancelBot(roomId);
        }
    }

    private void cancelTick(String roomId) {
        Optional.ofNullable(tickTimers.remove(roomId)).ifPresent(future -> future.cancel(false));
    }

    /**
     * Twenty seconds for a player who can play or still has a deck to draw from.
     * When it burns out they take one card and the turn passes.
     * A play before that cancels this candle.
     */
    private void openCandle(RoomState room) {
        cancelCandle(room.getRoomId());
        boolean canAct = MatchFlow.canPlay(room, room.getTurn()) || canDraw(room);
        if (room.getPhase() != GamePhase.BATTLE || !canAct) {
            room.setTurnDeadlineMs(0);
            return;
        }
        int token = room.nextTurnToken();
        int player = room.getTurn();
        String roomId = room.getRoomId();
        room.setTurnDeadlineMs(System.currentTimeMillis() + CardCatalog.TURN_MS);
        ScheduledFuture<?> future = scheduler.schedule(
                () -> candle(roomId, player, token),
                CardCatalog.TURN_MS,
                TimeUnit.MILLISECONDS);
        candles.put(roomId, future);
    }

    private synchronized void candle(String roomId, int player, int token) {
        RoomState room = rooms.get(roomId);
        if (room == null || room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        if (room.getTurn() != player || room.getTurnToken() != token) {
            return;
        }
        MatchFlow.timeout(room);
        resolveStuck(room);
        handOff(room);
        pushState(room);
        stopIfOver(room);
    }

    /** Human turns get a candle. The bot, when it is to move, plays one legal card. */
    private void handOff(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
            room.setTurnDeadlineMs(0);
            cancelCandle(room.getRoomId());
            cancelBot(room.getRoomId());
            return;
        }
        room.beginTurn(System.currentTimeMillis());
        if (room.isVsBot() && room.getTurn() == room.getBotPlayerNumber()) {
            scheduleBot(room);
            return;
        }
        cancelBot(room.getRoomId());
        openCandle(room);
    }

    private void scheduleBot(RoomState room) {
        cancelCandle(room.getRoomId());
        cancelBot(room.getRoomId());
        if (!MatchFlow.canPlay(room, room.getTurn()) && room.getDeck().isEmpty()) {
            room.setTurnDeadlineMs(0);
            return;
        }
        long wait = CardCatalog.BOT_MIN_MS + room.getRandom().nextInt(CardCatalog.BOT_MAX_MS - CardCatalog.BOT_MIN_MS + 1);
        room.setTurnDeadlineMs(System.currentTimeMillis() + wait);
        int token = room.nextTurnToken();
        int player = room.getTurn();
        String roomId = room.getRoomId();
        ScheduledFuture<?> future = scheduler.schedule(
                () -> botPlay(roomId, player, token),
                wait,
                TimeUnit.MILLISECONDS);
        botTurns.put(roomId, future);
    }

    private synchronized void botPlay(String roomId, int player, int token) {
        RoomState room = rooms.get(roomId);
        if (room == null || room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        if (room.getTurn() != player || room.getTurnToken() != token) {
            return;
        }
        Card card = MatchFlow.randomLegal(room, player);
        if (card == null && room.isMustCover()) {
            MatchFlow.drawUntilPlayable(room, player);
            card = MatchFlow.randomLegal(room, player);
        } else if (card == null && !room.isDrewThisTurn() && !room.getDeck().isEmpty()) {
            MatchFlow.draw(room, player);
            card = MatchFlow.randomLegal(room, player);
        }
        if (card == null) {
            resolveStuck(room);
            handOff(room);
            pushState(room);
            stopIfOver(room);
            return;
        }
        String error = MatchFlow.autoPlay(room, player, card);
        if (error != null) {
            resolveStuck(room);
            handOff(room);
            pushState(room);
            stopIfOver(room);
            return;
        }
        room.setTurnDeadlineMs(0);
        pushState(room);
        resolveStuck(room);
        handOff(room);
        pushState(room);
        stopIfOver(room);
    }

    private void stopIfOver(RoomState room) {
        if (room.getPhase() != GamePhase.GAMEOVER) {
            return;
        }
        cancelTick(room.getRoomId());
        cancelCandle(room.getRoomId());
        cancelBot(room.getRoomId());
    }

    private void cancelBot(String roomId) {
        Optional.ofNullable(botTurns.remove(roomId)).ifPresent(future -> future.cancel(false));
    }

    private void cancelCandle(String roomId) {
        Optional.ofNullable(candles.remove(roomId)).ifPresent(future -> future.cancel(false));
    }

    public synchronized void play(String roomId, String playerId, String streamKey, String color, String rank,
            String orderColor) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        int player = room.authorize(playerId, streamKey);
        if (player < 0) {
            return;
        }
        String error = MatchFlow.play(room, player, color, rank, orderColor);
        if (error != null) {
            sendError(room, player, error);
            return;
        }
        room.setTurnDeadlineMs(0);
        pushState(room);
        resolveStuck(room);
        handOff(room);
        pushState(room);
        stopIfOver(room);
    }

    public synchronized void draw(String roomId, String playerId, String streamKey) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        int player = room.authorize(playerId, streamKey);
        if (player < 0) {
            return;
        }
        long deadline = room.getTurnDeadlineMs();
        String error = MatchFlow.draw(room, player);
        if (error != null) {
            sendError(room, player, error);
            return;
        }
        room.setTurnDeadlineMs(deadline);
        if (!MatchFlow.canPlay(room, player)) {
            resolveStuck(room);
            handOff(room);
        }
        pushState(room);
        stopIfOver(room);
    }

    public synchronized void sync(String roomId, String playerId, String streamKey) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        int player = room.authorize(playerId, streamKey);
        if (player < 0) {
            return;
        }
        sendState(room, player);
    }

    /**
     * A player with no legal card passes the turn. Units are not moved here:
     * anything already on the field keeps walking on the clock.
     * Each player is offered the turn at most once, so two stuck players do not spin.
     */
    private void resolveStuck(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        MatchFlow.truce(room);
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
            return;
        }
        int guard = 0;
        while (room.getPhase() == GamePhase.BATTLE
                && !MatchFlow.canPlay(room, room.getTurn())
                && guard < 2) {
            if (canDraw(room)) {
                break;
            }
            MatchFlow.pass(room);
            pushState(room);
            guard++;
        }
        MatchFlow.settle(room);
    }

    /** One draw per turn, except while covering a six, when the deck is open until a card fits. */
    private static boolean canDraw(RoomState room) {
        return !room.getDeck().isEmpty() && (room.isMustCover() || !room.isDrewThisTurn());
    }

    private void sendError(RoomState room, int player, String code) {
        String key = player == 1 ? room.getPlayer1SecretKey() : room.getPlayer2SecretKey();
        messaging.convertAndSend(topic(room, key), RoomMessage.error(code));
    }

    private void pushState(RoomState room) {
        if (room.getPhase() == GamePhase.GAMEOVER) {
            userService.recordMatchResult(room);
        }
        sendState(room, 1);
        sendState(room, 2);
    }

    private void sendState(RoomState room, int playerNumber) {
        String key = playerNumber == 1 ? room.getPlayer1SecretKey() : room.getPlayer2SecretKey();
        if (key == null) {
            return;
        }
        messaging.convertAndSend(topic(room, key),
                RoomMessage.state(room, playerNumber, statsForPlayer(room, playerNumber)));
    }

    private static String topic(RoomState room, String key) {
        return "/topic/room/" + room.getRoomId() + "/" + key;
    }

    private User statsForPlayer(RoomState room, int playerNumber) {
        if (room.getPhase() != GamePhase.GAMEOVER) {
            return null;
        }
        String username = room.getPlayerByNumber(playerNumber).getName();
        return userService.getStats(username).orElse(null);
    }
}
