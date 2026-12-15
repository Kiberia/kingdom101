package com.gridtactics.server.model;

import com.gridtactics.server.game.CardCatalog;
import com.gridtactics.server.game.MatchFlow;
import com.gridtactics.server.sim.FieldRules;
import java.util.ArrayList;
import java.util.List;

public class RoomMessage {

    private String phase;
    private int step;
    private int turn;
    private int you;
    private boolean yourTurn;
    private boolean canPlay;
    private double damage1;
    private double damage2;
    private int losingDamage;
    private List<Card> hand;
    private int deck;
    private int opponentHand;
    private int opponentDeck;
    private Card discard;
    private String orderedColor;
    private String notice;
    private long turnDeadlineMs;
    private int turnSeconds;
    private boolean drew;
    private boolean mustCover;
    private int sixChain;
    private boolean spawning;
    private boolean marching;
    private long marchUntilMs;
    private boolean roundClosed;
    private double minX;
    private double maxX;
    private double minY;
    private double maxY;
    private double cell;
    private double radius;
    private double speed;
    private double fastSpeed;
    private long marchMs;
    private long stepMs;
    private List<Double> gateY;
    private long waveGapMs;
    private List<Circle> units;
    private List<Removal> removed;
    private String winner;
    private String matchResult;
    private String error;

    public static RoomMessage error(String code) {
        RoomMessage message = new RoomMessage();
        message.error = code;
        return message;
    }

    public static RoomMessage state(RoomState room, int playerNumber) {
        RoomMessage message = new RoomMessage();
        message.phase = room.getPhase().name();
        message.step = room.getStep();
        message.turn = room.getTurn();
        message.you = playerNumber;
        message.yourTurn = room.getPhase() == GamePhase.BATTLE && room.getTurn() == playerNumber;
        message.spawning = MatchFlow.isSpawning(room);
        message.marching = MatchFlow.isMarching(room);
        message.marchUntilMs = room.getMarchUntilMs();
        // March runs with the think timer; only spawn waves lock the hand.
        message.canPlay = message.yourTurn && !message.spawning
                && MatchFlow.canPlay(room, playerNumber);
        message.damage1 = room.getDamage1();
        message.damage2 = room.getDamage2();
        message.losingDamage = CardCatalog.LOSING_DAMAGE;
        message.hand = List.copyOf(room.hand(playerNumber));
        message.deck = room.getDeck().size();
        int opponent = playerNumber == 1 ? 2 : 1;
        message.opponentHand = room.hand(opponent).size();
        message.opponentDeck = room.getDeck().size();
        message.discard = room.topDiscard();
        message.orderedColor = room.getOrderedColor();
        message.notice = room.getPhase() == GamePhase.LOADING ? "loading" : room.getNotice();
        // No hourglass until both seats finish loading and battle opens.
        message.turnDeadlineMs =
                room.getPhase() == GamePhase.LOADING ? 0L : room.getTurnDeadlineMs();
        message.turnSeconds = CardCatalog.TURN_SECONDS;
        message.drew = room.isDrewThisTurn();
        message.mustCover = room.isMustCover();
        message.sixChain = room.getSixChain();
        message.roundClosed = room.isRoundClosed();
        message.minX = FieldRules.MIN_X;
        message.maxX = FieldRules.MAX_X;
        message.minY = FieldRules.MIN_Y;
        message.maxY = FieldRules.MAX_Y;
        message.cell = FieldRules.CELL;
        message.radius = FieldRules.RADIUS;
        message.speed = room.getSpeed();
        message.fastSpeed = FieldRules.FAST_SPEED;
        message.marchMs = FieldRules.MARCH_MS;
        message.stepMs = FieldRules.STEP_MS;
        message.gateY = List.of(FieldRules.GATE_Y[0], FieldRules.GATE_Y[1], FieldRules.GATE_Y[2]);
        message.waveGapMs = FieldRules.WAVE_GAP_MS;
        message.units = new ArrayList<>();
        for (Circle circle : room.getUnits()) {
            message.units.add(circle.copy());
        }
        message.removed = List.copyOf(room.getRemoved());
        message.winner = room.getWinner();

        if (room.getPhase() == GamePhase.GAMEOVER) {
            int winnerNumber = MatchOutcome.winnerPlayerNumber(room.getWinner());
            if ("draw".equals(room.getWinner())) {
                message.matchResult = "DRAW";
            } else if (winnerNumber == playerNumber) {
                message.matchResult = "WIN";
            } else if (winnerNumber > 0) {
                message.matchResult = "LOSS";
            }
        }
        return message;
    }

    public String getPhase() {
        return phase;
    }

    public int getStep() {
        return step;
    }

    public double getMinX() {
        return minX;
    }

    public double getMaxX() {
        return maxX;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public double getCell() {
        return cell;
    }

    public double getRadius() {
        return radius;
    }

    public double getSpeed() {
        return speed;
    }

    public double getFastSpeed() {
        return fastSpeed;
    }

    public long getMarchMs() {
        return marchMs;
    }

    public long getStepMs() {
        return stepMs;
    }

    public List<Double> getGateY() {
        return gateY;
    }

    public long getWaveGapMs() {
        return waveGapMs;
    }

    public List<Circle> getUnits() {
        return units;
    }

    public List<Removal> getRemoved() {
        return removed;
    }

    public String getWinner() {
        return winner;
    }

    public String getMatchResult() {
        return matchResult;
    }

    public int getTurn() {
        return turn;
    }

    public int getYou() {
        return you;
    }

    public boolean isYourTurn() {
        return yourTurn;
    }

    public boolean isCanPlay() {
        return canPlay;
    }

    public double getDamage1() {
        return damage1;
    }

    public double getDamage2() {
        return damage2;
    }

    public int getLosingDamage() {
        return losingDamage;
    }

    public List<Card> getHand() {
        return hand;
    }

    public int getDeck() {
        return deck;
    }

    public int getOpponentHand() {
        return opponentHand;
    }

    public int getOpponentDeck() {
        return opponentDeck;
    }

    public Card getDiscard() {
        return discard;
    }

    public String getOrderedColor() {
        return orderedColor;
    }

    public String getNotice() {
        return notice;
    }

    public long getTurnDeadlineMs() {
        return turnDeadlineMs;
    }

    public int getTurnSeconds() {
        return turnSeconds;
    }

    public boolean isDrew() {
        return drew;
    }

    public boolean isMustCover() {
        return mustCover;
    }

    public int getSixChain() {
        return sixChain;
    }

    public boolean isSpawning() {
        return spawning;
    }

    public boolean isMarching() {
        return marching;
    }

    public long getMarchUntilMs() {
        return marchUntilMs;
    }

    public boolean isRoundClosed() {
        return roundClosed;
    }

    public String getError() {
        return error;
    }
}
