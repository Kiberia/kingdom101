package com.gridtactics.server.service;

import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.FieldRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import one.util.streamex.StreamEx;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * In-memory matchmaking.
 * Pushes room-assign to /topic/room-assign/{playerId} then hands off to RoomService.
 *
 * Waiters must send /app/queue/ping every {@link #PING_INTERVAL_MS} ms.
 * A player with a missed heartbeat is not eligible for matching, but stays in the
 * queue until {@link #MAX_MISSED_PINGS} intervals pass, then is removed.
 *
 * Eligible waiters are paired in queue order.
 *
 * room-assign payload:
 * { roomId, players, minX, maxX, minY, maxY, cell, radius, speed, midSpeed, crawlSpeed, fastSpeed, stepMs,
 *   gateY, waveGapMs, streamKey, vsBot }
 */
@Service
public class LobbyService {

    static final long PING_INTERVAL_MS = 5_000L;
    static final int MAX_MISSED_PINGS = 3;
    static final long STALE_AFTER_MS = PING_INTERVAL_MS * MAX_MISSED_PINGS;
    /** Keep waiters eligible across one missed/late ping; ping period equals the old window. */
    static final long ELIGIBLE_AFTER_MS = PING_INTERVAL_MS * 2;
    static final long MATCH_SWEEP_MS = 1_000L;
    static final long ASSIGN_DELAY_MS = 100L;

    private final SimpMessagingTemplate messaging;
    private final RoomService roomService;

    private final Queue<PlayerEntry> waitingQueue = new ConcurrentLinkedQueue<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    public LobbyService(SimpMessagingTemplate messaging,
                        RoomService roomService) {
        this.messaging = messaging;
        this.roomService = roomService;
        scheduler.scheduleAtFixedRate(
                this::pruneStaleEntries,
                PING_INTERVAL_MS,
                PING_INTERVAL_MS,
                TimeUnit.MILLISECONDS);
        scheduler.scheduleAtFixedRate(
                this::tryMatch,
                MATCH_SWEEP_MS,
                MATCH_SWEEP_MS,
                TimeUnit.MILLISECONDS);
    }

    public synchronized void joinQueue(String playerId, String name) {
        PlayerEntry existing = StreamEx.of(waitingQueue)
                .filter(p -> p.playerId.equals(playerId))
                .findFirst()
                .orElse(null);
        if (existing != null) {
            // Re-join after a dropped socket: refresh the seat instead of ignoring the player.
            existing.refresh(name);
            tryMatch();
            return;
        }

        waitingQueue.add(new PlayerEntry(playerId, name));
        tryMatch();
    }

    public synchronized void queuePing(String playerId) {
        PlayerEntry entry = StreamEx.of(waitingQueue)
                .filter(p -> p.playerId.equals(playerId))
                .findFirst()
                .orElse(null);
        if (entry == null) {
            return;
        }
        entry.touch();
        tryMatch();
    }

    public synchronized void joinVsBot(String playerId, String name) {
        waitingQueue.removeIf(p -> p.playerId.equals(playerId));
        PlayerEntry human = new PlayerEntry(playerId, name);
        PlayerEntry bot = new PlayerEntry(
                "bot_" + UUID.randomUUID().toString().substring(0, 8),
                "CPU");
        createRoom(human, bot, true);
    }

    public synchronized void pruneStaleEntries() {
        pruneStaleEntries(System.currentTimeMillis());
    }

    synchronized void pruneStaleEntries(long nowMs) {
        waitingQueue.removeIf(p -> p.isStale(nowMs, STALE_AFTER_MS));
    }

    synchronized int waitingCount() {
        return waitingCount(System.currentTimeMillis());
    }

    synchronized int waitingCount(long nowMs) {
        pruneStaleEntries(nowMs);
        return waitingQueue.size();
    }

    synchronized void setLastPingAtMs(String playerId, long lastPingAtMs) {
        StreamEx.of(waitingQueue)
                .filter(p -> p.playerId.equals(playerId))
                .findFirst()
                .ifPresent(p -> p.setLastPingAtMs(lastPingAtMs));
    }

    synchronized void setJoinedAtMs(String playerId, long joinedAtMs) {
        StreamEx.of(waitingQueue)
                .filter(p -> p.playerId.equals(playerId))
                .findFirst()
                .ifPresent(p -> p.setJoinedAtMs(joinedAtMs));
    }

    synchronized void tryMatch(long nowMs) {
        pruneStaleEntries(nowMs);

        List<PlayerEntry> eligible = new ArrayList<>();
        for (PlayerEntry entry : waitingQueue) {
            if (entry.hasMissedHeartbeat(nowMs, ELIGIBLE_AFTER_MS)) {
                continue;
            }
            eligible.add(entry);
        }
        if (eligible.size() < 2) {
            return;
        }

        PlayerEntry e1 = eligible.get(0);
        PlayerEntry e2 = eligible.get(1);
        waitingQueue.remove(e1);
        waitingQueue.remove(e2);
        createRoom(e1, e2, false);
    }

    private void tryMatch() {
        tryMatch(System.currentTimeMillis());
    }

    private void createRoom(PlayerEntry e1, PlayerEntry e2, boolean vsBot) {
        String roomId = "room_" + UUID.randomUUID().toString().substring(0, 8);

        PlayerInfo p1 = new PlayerInfo(e1.playerId, e1.name, 1);
        PlayerInfo p2 = new PlayerInfo(e2.playerId, e2.name, 2);
        List<PlayerInfo> players = List.of(p1, p2);

        RoomState room = roomService.createRoom(roomId, players);
        if (vsBot) {
            room.setVsBot(true);
            room.setBotPlayerNumber(2);
        }

        room.setPlayer1SecretKey(UUID.randomUUID().toString());
        room.setPlayer2SecretKey(UUID.randomUUID().toString());

        List<Map<String, Object>> playerPayload = List.of(
            Map.of("playerId", p1.getPlayerId(), "name", p1.getName(), "playerNumber", p1.getPlayerNumber()),
            Map.of("playerId", p2.getPlayerId(), "name", p2.getName(), "playerNumber", p2.getPlayerNumber())
        );

        Map<String, Object> p1Msg = new HashMap<>();
        p1Msg.put("roomId", roomId);
        p1Msg.put("players", playerPayload);
        putField(p1Msg);
        p1Msg.put("streamKey", room.getPlayer1SecretKey());
        p1Msg.put("vsBot", vsBot);

        Map<String, Object> p2Msg = null;
        if (!vsBot) {
            p2Msg = new HashMap<>();
            p2Msg.put("roomId", roomId);
            p2Msg.put("players", playerPayload);
            putField(p2Msg);
            p2Msg.put("streamKey", room.getPlayer2SecretKey());
            p2Msg.put("vsBot", false);
        }

        // Start the room first, then delay assign so SUBSCRIBE from /app/join is registered.
        roomService.startRoom(room);
        Map<String, Object> assign2 = p2Msg;
        scheduler.schedule(() -> {
            messaging.convertAndSend("/topic/room-assign/" + p1.getPlayerId(), p1Msg);
            if (assign2 != null) {
                messaging.convertAndSend("/topic/room-assign/" + p2.getPlayerId(), assign2);
            }
        }, ASSIGN_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    /** Field numbers from {@link FieldRules}. The client draws from these, not from its own constants. */
    private static void putField(Map<String, Object> msg) {
        msg.put("minX", FieldRules.MIN_X);
        msg.put("maxX", FieldRules.MAX_X);
        msg.put("minY", FieldRules.MIN_Y);
        msg.put("maxY", FieldRules.MAX_Y);
        msg.put("cell", FieldRules.CELL);
        msg.put("radius", FieldRules.RADIUS);
        msg.put("speed", FieldRules.SPEED);
        msg.put("midSpeed", FieldRules.MID_SPEED);
        msg.put("crawlSpeed", FieldRules.CRAWL_SPEED);
        msg.put("fastSpeed", FieldRules.FAST_SPEED);
        msg.put("stepMs", FieldRules.STEP_MS);
        msg.put("gateY", List.of(FieldRules.GATE_Y[0], FieldRules.GATE_Y[1], FieldRules.GATE_Y[2]));
        msg.put("waveGapMs", FieldRules.WAVE_GAP_MS);
    }

    static final class PlayerEntry {
        final String playerId;
        private String name;
        private long joinedAtMs;
        private long lastPingAtMs;

        PlayerEntry(String playerId, String name) {
            this.playerId = playerId;
            this.name = name;
            long now = System.currentTimeMillis();
            this.joinedAtMs = now;
            this.lastPingAtMs = now;
        }

        void touch() {
            this.lastPingAtMs = System.currentTimeMillis();
        }

        void refresh(String name) {
            this.name = name;
            long now = System.currentTimeMillis();
            this.joinedAtMs = now;
            this.lastPingAtMs = now;
        }

        void setLastPingAtMs(long lastPingAtMs) {
            this.lastPingAtMs = lastPingAtMs;
        }

        void setJoinedAtMs(long joinedAtMs) {
            this.joinedAtMs = joinedAtMs;
        }

        boolean hasMissedHeartbeat(long nowMs, long intervalMs) {
            return nowMs - lastPingAtMs > intervalMs;
        }

        boolean isStale(long nowMs, long ttlMs) {
            return nowMs - lastPingAtMs > ttlMs;
        }
    }
}
