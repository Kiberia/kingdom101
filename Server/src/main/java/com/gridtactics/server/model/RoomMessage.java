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
    private int damage1;
    private int damage2;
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
    private boolean roundClosed;
    private double minX;
    private double maxX;
    private double minY;
    private double maxY;
    private double cell;
    private double radius;
    private double speed;
    private double slowSpeed;
    private double fastSpeed;
    private long stepMs;
    private List<Circle> units;
    private List<Removal> removed;
    private String winner;
    private Integer wins;
    private Integer losses;
    private Integer elo;
    private String matchResult;
    private String error;

    public static RoomMessage error(String code) {
        RoomMessage message = new RoomMessage();
        message.error = code;
        return message;
    }

    public static RoomMessage state(RoomState room, int playerNumber, User playerStats) {
        RoomMessage message = new RoomMessage();
        message.phase = room.getPhase().name();
        message.step = room.getStep();
        message.turn = room.getTurn();
        message.you = playerNumber;
        message.yourTurn = room.getPhase() == GamePhase.BATTLE && room.getTurn() == playerNumber;
        message.canPlay = message.yourTurn && MatchFlow.canPlay(room, playerNumber);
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
        message.notice = room.getNotice();
        message.turnDeadlineMs = room.getTurnDeadlineMs();
        message.turnSeconds = CardCatalog.TURN_SECONDS;
        message.drew = room.isDrewThisTurn();
        message.mustCover = room.isMustCover();
        message.roundClosed = room.isRoundClosed();
        message.minX = FieldRules.MIN_X;
        message.maxX = FieldRules.MAX_X;
        message.minY = FieldRules.MIN_Y;
        message.maxY = FieldRules.MAX_Y;
        message.cell = FieldRules.CELL;
        message.radius = FieldRules.RADIUS;
        message.speed = room.getSpeed();
        message.slowSpeed = FieldRules.SLOW_SPEED;
        message.fastSpeed = FieldRules.FAST_SPEED;
        message.stepMs = FieldRules.STEP_MS;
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
            if (playerStats != null) {
                message.wins = playerStats.getWins();
                message.losses = playerStats.getLosses();
                message.elo = playerStats.getElo();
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

    public double getSlowSpeed() {
        return slowSpeed;
    }

    public double getFastSpeed() {
        return fastSpeed;
    }

    public long getStepMs() {
        return stepMs;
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

    public Integer getWins() {
        return wins;
    }

    public Integer getLosses() {
        return losses;
    }

    public Integer getElo() {
        return elo;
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

    public int getDamage1() {
        return damage1;
    }

    public int getDamage2() {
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

    public boolean isRoundClosed() {
        return roundClosed;
    }

    public String getError() {
        return error;
    }
}
