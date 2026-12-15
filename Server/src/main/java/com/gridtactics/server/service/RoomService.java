package com.gridtactics.server.service;

import com.gridtactics.server.game.CardCatalog;
import com.gridtactics.server.game.MatchFlow;
import com.gridtactics.server.model.Card;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.RoomMessage;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.FieldRules;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class RoomService {

    private final SimpMessagingTemplate messaging;

    private final Map<String, RoomState> rooms = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> tickTimers = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> hourglasses = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> botTurns = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;

    public RoomService(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
        int threads = Math.max(4, Runtime.getRuntime().availableProcessors());
        AtomicInteger serial = new AtomicInteger(1);
        this.scheduler = Executors.newScheduledThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable, "room-sim-" + serial.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
    }

    public RoomState createRoom(String roomId, List<PlayerInfo> players) {
        RoomState room = new RoomState(roomId, players);
        rooms.put(roomId, room);
        return room;
    }

    /**
     * Room is assigned but battle stays closed until every seat sends
     * {@code /app/loadingComplete}. The bot seat is marked ready immediately.
     * No field tick and no hourglass until then.
     */
    public void startRoom(RoomState room) {
        synchronized (room) {
            room.setPhase(GamePhase.LOADING);
            room.setTurnDeadlineMs(0);
            if (room.isVsBot()) {
                room.markLoadingComplete(room.getBotPlayerNumber());
            }
        }
    }

    /**
     * Client finished warmup (models / field). When both seats are ready, deal and open the match.
     */
    public void loadingComplete(String roomId, String playerId, String streamKey) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        synchronized (room) {
            int player = room.authorize(playerId, streamKey);
            if (player < 0) {
                return;
            }
            if (room.getPhase() != GamePhase.LOADING) {
                // Late or duplicate — resend current state so the client can catch up.
                sendState(room, player);
                return;
            }
            room.markLoadingComplete(player);
            if (!room.allLoadingComplete()) {
                sendState(room, player);
                return;
            }
            beginBattle(room);
        }
    }

    /** One server field tick (package-visible for handoff tests). */
    void stepBattleTick(String roomId) {
        tick(roomId);
    }

    private void beginBattle(RoomState room) {
        if (room.getPhase() != GamePhase.LOADING) {
            return;
        }
        bootstrapBattle(room);
        pushState(room);
        cancelTick(room.getRoomId());
        ScheduledFuture<?> future = scheduler.scheduleAtFixedRate(
                () -> tick(room.getRoomId()),
                FieldRules.STEP_MS,
                FieldRules.STEP_MS,
                TimeUnit.MILLISECONDS);
        tickTimers.put(room.getRoomId(), future);
    }

    private void bootstrapBattle(RoomState room) {
        MatchFlow.deal(room);
        room.setPhase(GamePhase.BATTLE);
        room.setStep(0);
        room.setRemoved(List.of());
        room.setTurn(1);
        MatchFlow.openMatch(room);
        resolveStuck(room);
        handOff(room);
    }

    private void tick(String roomId) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            cancelTick(roomId);
            cancelHourglass(roomId);
            cancelBot(roomId);
            return;
        }
        synchronized (room) {
            if (room.getPhase() != GamePhase.BATTLE) {
                cancelTick(roomId);
                cancelHourglass(roomId);
                cancelBot(roomId);
                return;
            }
            // Spawn lock → think: pendingNextTurn clears when waves finish (march may continue).
            // Catch the edge even if it lands between 250ms ticks.
            boolean spawnLock = MatchFlow.isSpawning(room) || room.getPendingNextTurn() != 0;
            boolean hadFieldActivity = !room.getUnits().isEmpty() || spawnLock
                    || MatchFlow.isMarching(room);
            int prevRound = room.getRound();
            int prevTurn = room.getTurn();
            boolean prevClosed = room.isRoundClosed();
            double prevSpeed = room.getSpeed();
            long prevDeadline = room.getTurnDeadlineMs();

            MatchFlow.march(room);
            if (room.getPhase() == GamePhase.BATTLE) {
                if (room.isRoundClosed()) {
                    cancelHourglass(roomId);
                    cancelBot(roomId);
                }
                int round = room.getRound();
                MatchFlow.settle(room);
                if (room.getPhase() == GamePhase.BATTLE && room.getRound() != round) {
                    afterResolve(room);
                } else if (room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed()
                        && spawnLock
                        && !MatchFlow.isSpawning(room)
                        && room.getPendingNextTurn() == 0) {
                    afterResolve(room);
                }
                ensureThinker(room);
            }
            boolean changed = hadFieldActivity
                    || !room.getUnits().isEmpty()
                    || !room.getRemoved().isEmpty()
                    || MatchFlow.isSpawning(room)
                    || MatchFlow.isMarching(room)
                    || room.getPhase() != GamePhase.BATTLE
                    || room.getRound() != prevRound
                    || room.getTurn() != prevTurn
                    || room.isRoundClosed() != prevClosed
                    || Math.abs(room.getSpeed() - prevSpeed) > 1e-9
                    || room.getTurnDeadlineMs() != prevDeadline;
            if (changed) {
                pushState(room);
            }
            if (room.getPhase() == GamePhase.GAMEOVER) {
                cancelTick(roomId);
                cancelHourglass(roomId);
                cancelBot(roomId);
            }
        }
    }

    private void cancelTick(String roomId) {
        Optional.ofNullable(tickTimers.remove(roomId)).ifPresent(future -> future.cancel(false));
    }

    /**
     * Twenty seconds for a player who can play or still has a deck to draw from.
     * When the sand runs out they take one card and the turn passes.
     * A play before that cancels this hourglass.
     */
    private void openHourglass(RoomState room) {
        cancelHourglass(room.getRoomId());
        boolean canAct = MatchFlow.canPlay(room, room.getTurn()) || MatchFlow.canDraw(room);
        if (room.getPhase() != GamePhase.BATTLE || !canAct) {
            room.setTurnDeadlineMs(0);
            return;
        }
        int token = room.nextTurnToken();
        int player = room.getTurn();
        String roomId = room.getRoomId();
        room.setTurnDeadlineMs(System.currentTimeMillis() + CardCatalog.TURN_MS);
        ScheduledFuture<?> future = scheduler.schedule(
                () -> hourglass(roomId, player, token),
                CardCatalog.TURN_MS,
                TimeUnit.MILLISECONDS);
        hourglasses.put(roomId, future);
    }

    private void hourglass(String roomId, int player, int token) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        synchronized (room) {
            if (room.getPhase() != GamePhase.BATTLE) {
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
    }

    /** Field resolve finished (or a new round dealt): open the thinker for the active seat. */
    private void afterResolve(RoomState room) {
        // Bot draw/play is handled in botPlay(); resolveStuck here can pass the seat back
        // to the human before the bot timer ever fires.
        if (!(room.isVsBot() && room.getTurn() == room.getBotPlayerNumber())) {
            resolveStuck(room);
        }
        handOff(room);
    }

    /**
     * After spawn unlock, make sure the active seat has a think timer (human hourglass or bot wait).
     * March may still be running in parallel. Idempotent for in-flight schedules.
     */
    private void ensureThinker(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed() || MatchFlow.isSpawning(room)) {
            return;
        }
        if (room.getPendingNextTurn() != 0) {
            return;
        }
        if (room.isVsBot() && room.getTurn() == room.getBotPlayerNumber()) {
            ScheduledFuture<?> pending = botTurns.get(room.getRoomId());
            if (pending != null && !pending.isDone()) {
                return;
            }
        } else {
            ScheduledFuture<?> pending = hourglasses.get(room.getRoomId());
            if (pending != null && !pending.isDone()) {
                return;
            }
        }
        handOff(room);
    }

    /** Human turns get an hourglass. The bot, when it is to move, plays one legal card. */
    private void handOff(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed() || MatchFlow.isSpawning(room)) {
            room.setTurnDeadlineMs(0);
            cancelHourglass(room.getRoomId());
            cancelBot(room.getRoomId());
            return;
        }
        room.beginTurn(System.currentTimeMillis());
        if (room.isVsBot() && room.getTurn() == room.getBotPlayerNumber()) {
            scheduleBot(room);
            return;
        }
        cancelBot(room.getRoomId());
        openHourglass(room);
    }

    private void scheduleBot(RoomState room) {
        cancelHourglass(room.getRoomId());
        cancelBot(room.getRoomId());
        if (!MatchFlow.canPlay(room, room.getTurn()) && !MatchFlow.canDraw(room)) {
            room.setTurnDeadlineMs(0);
            MatchFlow.pass(room);
            if (room.getPhase() == GamePhase.BATTLE && !room.isRoundClosed() && !MatchFlow.isSpawning(room)) {
                handOff(room);
            }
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

    private void botPlay(String roomId, int player, int token) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        synchronized (room) {
            if (room.getPhase() != GamePhase.BATTLE) {
                return;
            }
            if (room.getTurn() != player || room.getTurnToken() != token) {
                return;
            }
            Card card = MatchFlow.randomLegal(room, player);
            if (card == null && room.isMustCover()) {
                MatchFlow.drawUntilPlayable(room, player);
                card = MatchFlow.randomLegal(room, player);
            } else if (card == null && MatchFlow.canDraw(room)) {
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
    }

    private void stopIfOver(RoomState room) {
        if (room.getPhase() != GamePhase.GAMEOVER) {
            return;
        }
        cancelTick(room.getRoomId());
        cancelHourglass(room.getRoomId());
        cancelBot(room.getRoomId());
    }

    private void cancelBot(String roomId) {
        Optional.ofNullable(botTurns.remove(roomId)).ifPresent(future -> future.cancel(false));
    }

    private void cancelHourglass(String roomId) {
        Optional.ofNullable(hourglasses.remove(roomId)).ifPresent(future -> future.cancel(false));
    }

    public void play(String roomId, String playerId, String streamKey, String color, String rank,
            String orderColor) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        synchronized (room) {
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
    }

    public void draw(String roomId, String playerId, String streamKey) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        synchronized (room) {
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
                if (room.getTurn() != player || room.isRoundClosed() || room.getPhase() != GamePhase.BATTLE) {
                    handOff(room);
                }
            }
            pushState(room);
            stopIfOver(room);
        }
    }

    public void sync(String roomId, String playerId, String streamKey) {
        RoomState room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        synchronized (room) {
            int player = room.authorize(playerId, streamKey);
            if (player < 0) {
                return;
            }
            sendState(room, player);
        }
    }

    /**
     * A player with no legal card passes the turn. Pass opens a march window
     * (same as a play handoff) so units on the field keep moving.
     * Each player is offered the turn at most once, so two stuck players do not spin.
     */
    private void resolveStuck(RoomState room) {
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
            pushState(room);
            guard++;
        }
        MatchFlow.settle(room);
    }

    private void sendError(RoomState room, int player, String code) {
        String key = player == 1 ? room.getPlayer1SecretKey() : room.getPlayer2SecretKey();
        messaging.convertAndSend(topic(room, key), RoomMessage.error(code));
    }

    private void pushState(RoomState room) {
        sendState(room, 1);
        sendState(room, 2);
    }

    private void sendState(RoomState room, int playerNumber) {
        String key = playerNumber == 1 ? room.getPlayer1SecretKey() : room.getPlayer2SecretKey();
        if (key == null) {
            return;
        }
        messaging.convertAndSend(topic(room, key), RoomMessage.state(room, playerNumber));
    }

    private static String topic(RoomState room, String key) {
        return "/topic/room/" + room.getRoomId() + "/" + key;
    }
}
