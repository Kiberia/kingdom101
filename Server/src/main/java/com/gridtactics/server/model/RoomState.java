package com.gridtactics.server.model;

import com.gridtactics.server.game.CardCatalog;
import com.gridtactics.server.sim.FieldRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class RoomState {

    private final String roomId;
    private final List<PlayerInfo> players;
    private final List<Circle> units = new ArrayList<>();
    private final List<PendingSpawn> pendingSpawns = new ArrayList<>();
    private List<Removal> removed = List.of();

    /** Default {@link GamePhase#BATTLE} keeps unit tests that deal without {@code RoomService}. */
    private GamePhase phase = GamePhase.BATTLE;
    private int step;
    private String winner;

    private String player1SecretKey;
    private String player2SecretKey;
    private boolean vsBot;
    private int botPlayerNumber;
    /** Seat 1 finished client warmup ({@code /app/loadingComplete}). */
    private boolean loadingComplete1;
    /** Seat 2 finished client warmup ({@code /app/loadingComplete}). */
    private boolean loadingComplete2;

    private final List<Card> hand1 = new ArrayList<>();
    private final List<Card> hand2 = new ArrayList<>();
    private final List<Card> deck = new ArrayList<>();
    private final List<Card> discard = new ArrayList<>();
    private final Random random;
    private int turn = 1;
    /** Deferred next turn while gate waves of the previous card finish spawning (0 = none). */
    private int pendingNextTurn;
    private int round = 1;
    /** Who opens the current round. Match starts with player 1. */
    private int roundStarter = 1;
    /** Who opens the next deal: round winner, or player 1 at match start. */
    private int nextRoundStarter = 1;
    private double baseSpeed = FieldRules.SPEED;
    private double speed = FieldRules.THINK_SPEED;
    private long turnStartedMs;
    /** Wall clock until which units keep running after a play (0 = not marching). */
    private long marchUntilMs;
    /** When the last march/spawn window ended; used to ease speed down over {@link FieldRules#DECEL_MS}. */
    private long decelFromMs;
    /** True while the previous refresh was at march pace — detects the freeze cut. */
    private boolean wasMarching;
    private double damage1;
    private double damage2;
    private int nextUnitSerial = 1;
    private String notice = "";
    private int turnToken;
    private long turnDeadlineMs;
    /** The player to move has already taken a card during this turn. */
    private boolean drewThisTurn;
    /** One player is out of cards. Nobody plays until the field clears and the next round starts. */
    private boolean roundClosed;
    /** The player to move has played a six and must cover it before the turn passes. */
    private boolean mustCover;
    /** Consecutive sixes played in the current cover chain (+0.5 power each to the covering card). */
    private int sixChain;
    /** Pending heal when closing a round on a SAINT card (replaces opponent truce rebellion damage). */
    private int queenFinishHeal;
    /** The color a queen on top of the discard ordered. Null when the top card is not a queen. */
    private String orderedColor;

    public RoomState(String roomId, List<PlayerInfo> players) {
        this.roomId = roomId;
        this.players = players;
        this.random = new Random(roomId.hashCode());
    }

    public String getRoomId() {
        return roomId;
    }

    public List<PlayerInfo> getPlayers() {
        return players;
    }

    public List<Circle> getUnits() {
        return units;
    }

    public List<PendingSpawn> getPendingSpawns() {
        return pendingSpawns;
    }

    public List<Removal> getRemoved() {
        return removed;
    }

    public void setRemoved(List<Removal> removed) {
        this.removed = removed;
    }

    public GamePhase getPhase() {
        return phase;
    }

    public void setPhase(GamePhase phase) {
        this.phase = phase;
    }

    public boolean isLoadingComplete(int player) {
        return player == 1 ? loadingComplete1 : player == 2 && loadingComplete2;
    }

    public void markLoadingComplete(int player) {
        if (player == 1) {
            loadingComplete1 = true;
        } else if (player == 2) {
            loadingComplete2 = true;
        }
    }

    /** Both human seats ready; the bot seat counts as ready immediately. */
    public boolean allLoadingComplete() {
        if (vsBot) {
            int human = botPlayerNumber == 1 ? 2 : 1;
            return isLoadingComplete(human);
        }
        return loadingComplete1 && loadingComplete2;
    }

    public int getStep() {
        return step;
    }

    public void setStep(int step) {
        this.step = step;
    }

    public String getWinner() {
        return winner;
    }

    public void setWinner(String winner) {
        this.winner = winner;
    }

    public String getPlayer1SecretKey() {
        return player1SecretKey;
    }

    public void setPlayer1SecretKey(String player1SecretKey) {
        this.player1SecretKey = player1SecretKey;
    }

    public String getPlayer2SecretKey() {
        return player2SecretKey;
    }

    public void setPlayer2SecretKey(String player2SecretKey) {
        this.player2SecretKey = player2SecretKey;
    }

    public boolean isVsBot() {
        return vsBot;
    }

    public void setVsBot(boolean vsBot) {
        this.vsBot = vsBot;
    }

    public int getBotPlayerNumber() {
        return botPlayerNumber;
    }

    public void setBotPlayerNumber(int botPlayerNumber) {
        this.botPlayerNumber = botPlayerNumber;
    }

    public PlayerInfo getPlayerByNumber(int number) {
        for (PlayerInfo player : players) {
            if (player.getPlayerNumber() == number) {
                return player;
            }
        }
        throw new IllegalArgumentException("No player " + number + " in " + roomId);
    }

    public List<Card> hand(int player) {
        if (player == 1) {
            return hand1;
        }
        if (player == 2) {
            return hand2;
        }
        throw new IllegalArgumentException("No player " + player + " in " + roomId);
    }

    public List<Card> getDeck() {
        return deck;
    }

    public List<Card> getDiscard() {
        return discard;
    }

    public Card topDiscard() {
        if (discard.isEmpty()) {
            return null;
        }
        return discard.get(discard.size() - 1);
    }

    public Random getRandom() {
        return random;
    }

    public int getTurn() {
        return turn;
    }

    public void setTurn(int turn) {
        this.turn = turn;
    }

    public int getPendingNextTurn() {
        return pendingNextTurn;
    }

    public void setPendingNextTurn(int pendingNextTurn) {
        this.pendingNextTurn = pendingNextTurn;
    }

    public int getRound() {
        return round;
    }

    public void setRound(int round) {
        this.round = round;
    }

    public int getRoundStarter() {
        return roundStarter;
    }

    public void setRoundStarter(int roundStarter) {
        this.roundStarter = roundStarter;
    }

    public int getNextRoundStarter() {
        return nextRoundStarter;
    }

    public void setNextRoundStarter(int nextRoundStarter) {
        this.nextRoundStarter = nextRoundStarter;
    }

    public double getSpeed() {
        return speed;
    }

    public double getBaseSpeed() {
        return baseSpeed;
    }

    public void setBaseSpeed(double baseSpeed) {
        this.baseSpeed = baseSpeed;
    }

    public long getTurnStartedMs() {
        return turnStartedMs;
    }

    public long getMarchUntilMs() {
        return marchUntilMs;
    }

    public void setMarchUntilMs(long marchUntilMs) {
        this.marchUntilMs = marchUntilMs;
    }

    /**
     * Think phase for the active seat. Does not clear {@code marchUntilMs}: units keep
     * running for the concurrent march countdown while the hourglass / bot wait ticks.
     */
    public void beginTurn(long now) {
        turnStartedMs = now;
        drewThisTurn = false;
        if (!roundClosed && baseSpeed != FieldRules.FAST_SPEED) {
            baseSpeed = FieldRules.SPEED;
        }
        refreshPace(now);
    }

    public boolean isDrewThisTurn() {
        return drewThisTurn;
    }

    public void setDrewThisTurn(boolean drewThisTurn) {
        this.drewThisTurn = drewThisTurn;
    }

    public String getOrderedColor() {
        return orderedColor;
    }

    public void setOrderedColor(String orderedColor) {
        this.orderedColor = orderedColor;
    }

    public boolean isMustCover() {
        return mustCover;
    }

    public void setMustCover(boolean mustCover) {
        this.mustCover = mustCover;
    }

    public int getSixChain() {
        return sixChain;
    }

    public void setSixChain(int sixChain) {
        this.sixChain = sixChain;
    }

    public int getQueenFinishHeal() {
        return queenFinishHeal;
    }

    public void setQueenFinishHeal(int queenFinishHeal) {
        this.queenFinishHeal = queenFinishHeal;
    }

    public boolean isRoundClosed() {
        return roundClosed;
    }

    public void setRoundClosed(boolean roundClosed) {
        this.roundClosed = roundClosed;
    }

    /**
     * March while {@code now < marchUntilMs} or gate waves are still queued;
     * otherwise ease from {@link FieldRules#SPEED} down to {@link FieldRules#THINK_SPEED}
     * over {@link FieldRules#DECEL_MS}. Fast resolve ignores that.
     */
    public void refreshPace(long now) {
        if (roundClosed || baseSpeed == FieldRules.FAST_SPEED) {
            speed = baseSpeed;
            wasMarching = false;
            decelFromMs = 0;
            return;
        }
        boolean marching = now < marchUntilMs || !pendingSpawns.isEmpty();
        if (marching) {
            speed = FieldRules.SPEED;
            wasMarching = true;
            decelFromMs = 0;
            return;
        }
        if (wasMarching) {
            wasMarching = false;
            decelFromMs = now;
        }
        if (decelFromMs > 0) {
            long elapsed = now - decelFromMs;
            if (elapsed < FieldRules.DECEL_MS) {
                double t = elapsed / (double) FieldRules.DECEL_MS;
                // Ease toward the crawl floor — never hard-stop at 0.
                speed = Math.max(FieldRules.THINK_SPEED, FieldRules.SPEED * (1.0 - t));
                return;
            }
            decelFromMs = 0;
        }
        speed = FieldRules.THINK_SPEED;
    }

    public double getDamage1() {
        return damage1;
    }

    public double getDamage2() {
        return damage2;
    }

    public void setDamage1(double damage1) {
        this.damage1 = damage1;
    }

    public void setDamage2(double damage2) {
        this.damage2 = damage2;
    }

    public void addDamage(int player, double amount) {
        if (player == 1) {
            damage1 = Math.max(0, damage1 + amount);
        } else if (player == 2) {
            damage2 = Math.max(0, damage2 + amount);
        } else {
            throw new IllegalArgumentException("No player " + player + " in " + roomId);
        }
    }

    public int nextUnitSerial() {
        return nextUnitSerial++;
    }

    public String getNotice() {
        return notice;
    }

    public void setNotice(String notice) {
        this.notice = notice;
    }

    public int getTurnToken() {
        return turnToken;
    }

    public int nextTurnToken() {
        return ++turnToken;
    }

    public long getTurnDeadlineMs() {
        return turnDeadlineMs;
    }

    public void setTurnDeadlineMs(long turnDeadlineMs) {
        this.turnDeadlineMs = turnDeadlineMs;
    }

    public int authorize(String playerId, String streamKey) {
        if (playerId == null || streamKey == null || streamKey.isEmpty()) {
            return -1;
        }
        for (PlayerInfo info : players) {
            String key = info.getPlayerNumber() == 1 ? player1SecretKey : player2SecretKey;
            if (info.getPlayerId().equals(playerId) && streamKey.equals(key)) {
                return info.getPlayerNumber();
            }
        }
        return -1;
    }
}
