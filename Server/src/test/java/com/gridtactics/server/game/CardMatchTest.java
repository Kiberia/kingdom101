package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.Removal;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.FieldRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CardMatchTest {

    public static void main(String[] args) throws Exception {
        catalogMatchesFile();
        deckHasEveryCardOnce();
        dealGivesFourAndTwentyEight();
        sixFromHandReleasesSix();
        deckCardCannotBePlayed();
        missingCardIsRejected();
        wrongColorIsRejected();
        drawMovesTopCard();
        passLeavesUnitsWhereTheyAre();
        marchMovesBothSides();
        arrivalDealsOneDamage();
        yellowExitDealsHalfDamage();
        greenExitHealsOwner();
        damageOf101Loses();
        simultaneous101IsDraw();
        hitting101InOpenRoundClosesRoundAndWaitsForFieldToDraw();
        truceOver101WaitsForRemainingUnitsToDraw();
        returningGreenCanSaveFrom101BeforeFieldClears();
        emptyDeckReshufflesDiscardExceptTop();
        sevenReshufflesDeckMidDraw();
        openRoundWithEmptyDeckReshufflesInsteadOfRushing();
        emptyHandDeclaresTruce();
        emptyHandClosesRoundWhileDeckHasCards();
        truceWinnerOpensNextRound();
        bothHandsFullDoNotTruce();
        halfDamageCanEndTheMatch();
        closedRoundWaitsForUnitsThenKeepsDamage();
        closedRoundWaitsForPendingGateWaves();
        sixAsLastCardReshufflesDiscardBeforeTruce();
        openingOfATurnIsHalfSpeed();
        timeoutDrawsAndPasses();
        timeoutWithEmptyDeckJustPasses();
        botPlaysFirstLegalCard();
        sevenMakesOpponentTakeTwo();
        sevenTakesWhatIsLeft();
        aceSkipsOpponent();
        redKingMakesOpponentTakeFive();
        otherKingsDoNothing();
        sixMustBeCovered();
        sixWithoutCoverDrawsUntilOneFits();
        sixAsLastCardDoesNotCloseTheRound();
        timeoutCoversTheSix();
        sixWithNoCoverAndEmptyDeckPasses();
        queenOrdersTheNextColor();
        queenCoversAQueen();
        queenGoesOnAnything();
        autoPlayOrdersTheColorItHoldsMost();
        botPrefersSevenOverAce();
        botPrefersAceOverSix();
        botSkipsUncoveredSixWhenOtherLegal();
        botPlaysUncoveredSixWhenOnlyMove();
        botSavesMajorityColorSixForLast();
        botPlaysQueenLast();
        queenOrdersRedWhenHoldingRedKing();
        queenOrdersSevenColorWhenHoldingSeven();
        queenOrdersAceColorWhenHoldingAce();
        gatesSpawnFirstWaveAndQueueRest();
        gateWavesReleaseOnMarch();
        wallModeSpawnsAllAtOnce();
        System.out.println("ok");
    }

    private static void catalogMatchesFile() throws Exception {
        String json = Files.readString(Path.of("shared", "cards.json"));
        contains(json, "\"yellow\"");
        contains(json, "\"green\"");
        contains(json, "\"blue\"");
        contains(json, "\"red\"");
        contains(json, "\"id\": \"6\"");
        contains(json, "\"units\": 6");
        contains(json, "\"id\": \"ace\"");
        contains(json, "\"units\": 11");
        contains(json, "\"id\": \"7\", \"units\": 7, \"opponentDraws\": 2");
        contains(json, "\"skipsOpponent\": true");
        check(CardCatalog.OPPONENT_DRAWS == 2, "seven draws");
        contains(json, "{ \"color\": \"red\", \"rank\": \"king\", \"opponentDraws\": 5 }");
        check(CardCatalog.RED_KING_DRAWS == 5, "red king draws");
        contains(json, "\"id\": \"jack\"");
        contains(json, "\"units\": 2");
        contains(json, "\"handSize\": 4");
        contains(json, "\"losingDamage\": 101");
        contains(json, "\"turnSeconds\": 20");
        check(CardCatalog.TURN_SECONDS == 20, "candle");
        check(CardCatalog.card("yellow", "6").units() == 6, "six");
        check(CardCatalog.card("red", "ace").units() == 11, "ace");
        check(CardCatalog.card("blue", "jack").units() == 2, "jack");
        check(CardCatalog.card("green", "queen").units() == 3, "queen");
        check(CardCatalog.card("yellow", "king").units() == 4, "king");
        check(CardCatalog.card("purple", "6") == null, "unknown color");
        check(CardCatalog.LOSING_DAMAGE == 101, "damage");
        check(CardCatalog.HAND_SIZE == 4, "hand");
    }

    private static void deckHasEveryCardOnce() {
        List<Card> cards = CardCatalog.deck();
        check(cards.size() == 36, "deck size " + cards.size());
        Set<String> seen = new HashSet<>();
        for (Card card : cards) {
            check(seen.add(card.color() + ":" + card.rank()), "duplicate " + card);
        }
    }

    private static void dealGivesFourAndTwentyEight() {
        RoomState room = room("deal");
        MatchFlow.deal(room);
        check(room.hand(1).size() == 4 && room.hand(2).size() == 4, "hands");
        check(room.getDeck().size() == 28, "shared deck");
        Set<String> seen = new HashSet<>();
        for (int player = 1; player <= 2; player++) {
            for (Card card : room.hand(player)) {
                check(seen.add(card.color() + ":" + card.rank()), "dealt twice");
            }
        }
        for (Card card : room.getDeck()) {
            check(seen.add(card.color() + ":" + card.rank()), "dealt twice");
        }
        check(seen.size() == 36, "not a full deck");
        check(room.getTurn() == 1, "player 1 starts");
    }

    private static void sixFromHandReleasesSix() {
        RoomState room = room("six");
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "yellow", "6") == null, "play");
        check(room.hand(1).isEmpty(), "left the hand");
        check(room.topDiscard().rank().equals("6"), "discard");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave fills the gates");
        check(room.getPendingSpawns().size() == 3, "second wave waits");
        check(room.getTurn() == 1, "a six keeps the turn");
        for (Circle circle : room.getUnits()) {
            check(circle.getPlayer() == 1, "owner");
            check("yellow".equals(circle.getColor()), "color");
            near(circle.getX(), FieldRules.MIN_X, 1e-9);
            near(circle.getDestX(), FieldRules.MAX_X, 1e-9);
            check(isGateY(circle.getY()), "start gate " + circle.getY());
            check(circle.getDestY() >= FieldRules.MIN_Y && circle.getDestY() < FieldRules.MAX_Y, "dest y");
        }
        assertNoOverlap(room.getUnits());
    }

    private static void deckCardCannotBePlayed() {
        RoomState room = room("ace");
        room.getDeck().add(CardCatalog.card("red", "ace"));
        check(MatchFlow.firstLegal(room, 1) == null, "deck is closed");
        check(MatchFlow.MISSING_CARD.equals(MatchFlow.play(room, 1, "RED", "Ace")), "play from deck");
        check(room.getDeck().size() == 1, "deck stays");
        check(room.getUnits().isEmpty(), "no spawn");
        check(room.getTurn() == 1, "turn stays");
    }

    private static void missingCardIsRejected() {
        RoomState room = room("missing");
        room.hand(2).add(CardCatalog.card("green", "7"));
        check(MatchFlow.MISSING_CARD.equals(MatchFlow.play(room, 1, "green", "7")), "not yours");
        check(room.hand(2).size() == 1, "opponent keeps the card");
        check(room.getUnits().isEmpty(), "no spawn");
        check(room.getTurn() == 1, "turn stays");
    }

    private static void wrongColorIsRejected() {
        RoomState room = room("illegal");
        room.getDiscard().add(CardCatalog.card("yellow", "6"));
        room.hand(1).add(CardCatalog.card("blue", "7"));
        check(MatchFlow.ILLEGAL_CARD.equals(MatchFlow.play(room, 1, "blue", "7")), "mismatch");
        check(room.hand(1).size() == 1, "card stays");
        check(room.getUnits().isEmpty(), "no spawn");
    }

    private static void drawMovesTopCard() {
        RoomState room = room("draw");
        room.getDeck().add(CardCatalog.card("blue", "king"));
        room.getDeck().add(CardCatalog.card("green", "9"));
        check(MatchFlow.draw(room, 1) == null, "draw");
        check(room.hand(1).size() == 1, "hand");
        check("king".equals(room.hand(1).get(0).rank()), "top card");
        check(room.getDeck().size() == 1, "rest stays");
        check(room.getTurn() == 1, "draw keeps the turn");
        check(room.isDrewThisTurn(), "one draw is recorded");
        room.setTurnDeadlineMs(12345);
        check(MatchFlow.ALREADY_DREW.equals(MatchFlow.draw(room, 1)), "second draw");
        check(room.getTurnDeadlineMs() == 12345, "draw does not touch the candle");
        check(room.getUnits().isEmpty(), "draw spawns nothing");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.draw(room, 2)), "not their turn");
        room.setDrewThisTurn(false);
        room.getDeck().clear();
        check(MatchFlow.EMPTY_DECK.equals(MatchFlow.draw(room, 1)), "empty deck");
    }

    private static void passLeavesUnitsWhereTheyAre() {
        RoomState room = room("step");
        room.getUnits().add(Circle.between("a", 1, 0, 0, 5, 0));
        room.getUnits().add(Circle.between("b", 2, 5, 1, 0, 1));
        room.setTurn(1);
        MatchFlow.pass(room);
        near(room.getUnits().get(0).getX(), 0, 1e-9);
        near(room.getUnits().get(1).getX(), 5, 1e-9);
        check(room.getTurn() == 2, "turn after pass");
    }

    private static void marchMovesBothSides() {
        RoomState room = room("march");
        room.getUnits().add(Circle.between("a", 1, 0, 0, 5, 0));
        room.getUnits().add(Circle.between("b", 2, 5, 1, 0, 1));
        room.setTurn(1);
        MatchFlow.march(room);
        double tick = FieldRules.SPEED * (FieldRules.STEP_MS / 1000.0);
        near(room.getUnits().get(0).getX(), tick, 1e-9);
        near(room.getUnits().get(1).getX(), 5 - tick, 1e-6);
        check(room.getTurn() == 1, "march does not take the turn");
        check(Math.abs(room.getSpeed() - FieldRules.SPEED) < 1e-9, "normal pace");
    }

    private static void arrivalDealsOneDamage() {
        RoomState room = room("wall");
        room.getUnits().add(Circle.between("a", 1, 5 - FieldRules.STEP, 0, 5, 0));
        room.setTurn(1);
        MatchFlow.march(room);
        check(room.getUnits().isEmpty(), "left the field");
        check(room.getDamage2() == 1, "player 2 wall");
        check(room.getDamage1() == 0, "player 1 untouched");
        check(room.getTurn() == 1, "wall hit is not a turn");
    }

    private static void yellowExitDealsHalfDamage() {
        RoomState room = room("yellow-exit");
        room.getUnits().add(Circle.between("y", 1, 5 - FieldRules.STEP, 0, 5, 0, "yellow"));
        MatchFlow.march(room);
        check(room.getUnits().isEmpty(), "left");
        near(room.getDamage2(), 0.5, 1e-9);
        check(room.getDamage1() == 0, "no self damage");
    }

    private static void greenExitHealsOwner() {
        RoomState room = room("green-exit");
        room.setDamage1(3);
        room.getUnits().add(Circle.between("g", 1, 0, 0, 5, 0, "green"));
        room.getUnits().get(0).setX(5 - FieldRules.STEP);
        MatchFlow.march(room);
        check(room.getUnits().size() == 1, "turns for home");
        check(room.getUnits().get(0).isReturning(), "returning");
        near(room.getDamage2(), 0.0, 1e-9);
        near(room.getDamage1(), 3.0, 1e-9);
        check(Removal.TURN.equals(room.getRemoved().get(0).reason()), "turn notice");
        for (int i = 0; i < 40 && !room.getUnits().isEmpty(); i++) {
            MatchFlow.march(room);
        }
        check(room.getUnits().isEmpty(), "despawns at home");
        near(room.getDamage2(), 0.0, 1e-9);
        near(room.getDamage1(), 2.0, 1e-9);
    }

    private static void damageOf101Loses() {
        RoomState room = room("lose");
        room.setDamage2(100);
        room.getUnits().add(Circle.between("a", 1, 5 - FieldRules.STEP, 0, 5, 0));
        room.setTurn(1);
        MatchFlow.march(room);
        check(room.getDamage2() == 101, "threshold");
        check("1".equals(room.getWinner()), "player 1 wins");
        check(room.getPhase() == GamePhase.GAMEOVER, "over");
    }

    private static void simultaneous101IsDraw() {
        RoomState room = room("draw-101");
        room.setDamage1(100);
        room.setDamage2(100);
        room.getUnits().add(Circle.between("a", 1, 5 - FieldRules.STEP, 1, 5, 1));
        room.getUnits().add(Circle.between("b", 2, FieldRules.STEP, -1, 0, -1));
        MatchFlow.march(room);
        check(room.getDamage1() == 101 && room.getDamage2() == 101, "both crossed 101");
        check(room.getPhase() == GamePhase.GAMEOVER, "match ended");
        check("draw".equals(room.getWinner()), "simultaneous 101 is draw");
    }

    private static void hitting101InOpenRoundClosesRoundAndWaitsForFieldToDraw() {
        RoomState room = room("resolve-draw");
        room.setDamage1(100);
        room.setDamage2(100);
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("blue", "9"));
        room.getUnits().add(Circle.between("a", 1, 12 - FieldRules.STEP, 1, 12, 1));
        room.getUnits().add(Circle.between("b", 2, 2.0, -1, 0, -1));
        MatchFlow.march(room);
        check(room.getDamage2() == 101 && room.getDamage1() == 100, "player 2 hit 101 first");
        check(room.getPhase() == GamePhase.BATTLE, "waits for remaining unit on field");
        check(room.isRoundClosed(), "round closed immediately");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "fast resolve");
        check(MatchFlow.ROUND_CLOSED.equals(MatchFlow.play(room, 1, "red", "8")), "no plays once closed");
        for (int i = 0; i < 10 && room.getPhase() == GamePhase.BATTLE; i++) {
            MatchFlow.march(room);
        }
        check(room.getUnits().isEmpty(), "field cleared");
        check(room.getDamage1() == 101 && room.getDamage2() == 101, "second unit also scored");
        check(room.getPhase() == GamePhase.GAMEOVER, "ended after field cleared");
        check("draw".equals(room.getWinner()), "draw across round finalization");
    }

    private static void truceOver101WaitsForRemainingUnitsToDraw() {
        RoomState room = room("truce-resolve-draw");
        room.setDamage1(100);
        room.setDamage2(96);
        room.hand(2).add(CardCatalog.card("red", "ace"));
        room.getUnits().add(Circle.between("b", 2, 2.0, 0, 0, 0));
        check(MatchFlow.truce(room), "truce");
        check(room.getDamage2() == 101, "rebellion pushed player 2 to 101");
        check(room.getPhase() == GamePhase.BATTLE, "waits for player 2 unit on field");
        for (int i = 0; i < 10 && room.getPhase() == GamePhase.BATTLE; i++) {
            MatchFlow.march(room);
        }
        check(room.getUnits().isEmpty(), "field cleared");
        check(room.getDamage1() == 101, "player 2 unit scored 101 on player 1");
        check(room.getPhase() == GamePhase.GAMEOVER, "ended after field cleared");
        check("draw".equals(room.getWinner()), "truce + remaining unit draw");
    }

    private static void returningGreenCanSaveFrom101BeforeFieldClears() {
        RoomState room = room("green-save");
        room.setDamage2(100);
        room.getUnits().add(Circle.between("a", 1, 12 - FieldRules.STEP, 1, 12, 1));
        Circle green = Circle.between("g", 2, 12, -1, 0, -1, "green");
        green.setX(0);
        green.beginReturn();
        green.setX(12 - 1.5);
        room.getUnits().add(green);
        MatchFlow.march(room);
        check(room.getDamage2() == 101, "crossed 101");
        check(room.isRoundClosed() && room.getPhase() == GamePhase.BATTLE, "closed, green still running home");
        for (int i = 0; i < 10 && !room.getUnits().isEmpty(); i++) {
            MatchFlow.march(room);
        }
        check(room.getUnits().isEmpty(), "green reached home");
        check(room.getDamage2() == 100, "green healed back under 101");
        check(room.getPhase() == GamePhase.BATTLE, "still alive");
        MatchFlow.settle(room);
        check(room.getRound() == 2, "next round dealt");
    }

    private static void emptyDeckReshufflesDiscardExceptTop() {
        RoomState room = room("reshuffle");
        room.hand(1).add(CardCatalog.card("blue", "7"));
        room.hand(2).add(CardCatalog.card("green", "8"));
        room.getDiscard().add(CardCatalog.card("red", "9"));
        room.getDiscard().add(CardCatalog.card("yellow", "10"));
        room.getDiscard().add(CardCatalog.card("yellow", "6"));
        room.getDeck().add(CardCatalog.card("red", "jack"));
        check(MatchFlow.draw(room, 1) == null, "draw last deck card");
        check(room.hand(1).size() == 2, "player drew the last card");
        check("jack".equals(room.hand(1).get(1).rank()), "drew top of old deck");
        check(room.getDiscard().size() == 1, "only top discard stays on the table");
        check("yellow".equals(room.topDiscard().color()) && "6".equals(room.topDiscard().rank()), "top discard preserved");
        check(room.getDeck().size() == 2, "discard beneath top reshuffled into deck");
        Set<String> ids = new HashSet<>();
        for (Card card : room.getDeck()) {
            ids.add(card.color() + ":" + card.rank());
        }
        check(ids.contains("red:9") && ids.contains("yellow:10"), "recycled exact non-hand non-top cards");
        check(!ids.contains("yellow:6") && !ids.contains("blue:7") && !ids.contains("green:8"),
                "hands and top discard stay out of deck");
    }

    private static void sevenReshufflesDeckMidDraw() {
        RoomState room = room("seven-reshuffle");
        room.hand(1).add(CardCatalog.card("blue", "7"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDiscard().add(CardCatalog.card("yellow", "10"));
        room.getDiscard().add(CardCatalog.card("blue", "king"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "blue", "7") == null, "play seven");
        check(room.hand(2).size() == 3, "opponent drew two across reshuffle");
        check(room.getDeck().size() == 1, "remaining recycled card stays in deck");
        check(room.getDiscard().size() == 1 && "7".equals(room.topDiscard().rank()), "seven stays on top of discard");
    }

    private static void openRoundWithEmptyDeckReshufflesInsteadOfRushing() {
        RoomState room = room("no-rush");
        room.getDiscard().add(CardCatalog.card("red", "9"));
        room.getDiscard().add(CardCatalog.card("green", "10"));
        room.getDiscard().add(CardCatalog.card("yellow", "6"));
        room.hand(1).add(CardCatalog.card("blue", "7"));
        room.hand(2).add(CardCatalog.card("green", "8"));
        room.setDamage2(4);
        room.getUnits().add(Circle.between("a", 1, 1, 0, 5, 0));
        MatchFlow.settle(room);
        check(room.getRound() == 1, "round does not redeal");
        check(!room.isRoundClosed(), "round stays open");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) > 1e-6, "no rush speed");
        check(room.getDeck().size() == 2, "discard beneath top reshuffled into deck");
        check(room.getDiscard().size() == 1 && "6".equals(room.topDiscard().rank()), "top discard stays");
        check(MatchFlow.canDraw(room), "players can draw again");
    }

    private static void emptyHandDeclaresTruce() {
        RoomState room = room("truce");
        room.hand(2).add(CardCatalog.card("red", "ace"));
        room.hand(2).add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.truce(room), "truce");
        check(room.getDamage2() == 8, "half of 17 hits the player who held the cards");
        check(room.getDamage1() == 0, "the empty hand takes none of it");
        check(room.hand(2).isEmpty(), "remaining cards are spent");
        check(room.isRoundClosed(), "the round is closed");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "fast pace");
        check(MatchFlow.ROUND_CLOSED.equals(MatchFlow.play(room, 1, "red", "ace")), "no plays");
        check(MatchFlow.TRUCE.equals(room.getNotice()), "notice");
        check(!MatchFlow.truce(room), "both hands are empty now");
    }

    private static void emptyHandClosesRoundWhileDeckHasCards() {
        RoomState room = room("truce-deck");
        room.hand(2).add(CardCatalog.card("red", "ace"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        room.getDeck().add(CardCatalog.card("blue", "jack"));
        room.setDamage1(5);
        check(MatchFlow.truce(room), "an empty hand closes the round before the deck runs out");
        check(room.getDamage2() == 5, "half of the ace in hand; the deck deals nothing");
        check(room.getDamage1() == 5, "the empty hand takes none of it");
        check(room.hand(2).isEmpty(), "the hand is spent");
        check(room.getDeck().isEmpty(), "the shared deck is discarded");
        check(room.isRoundClosed(), "the round is closed");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "fast pace");
        check(room.getTurnDeadlineMs() == 0, "no candle");
        room.setTurn(1);
        check(MatchFlow.ROUND_CLOSED.equals(MatchFlow.play(room, 1, "red", "ace")), "no plays");
        check(MatchFlow.ROUND_CLOSED.equals(MatchFlow.draw(room, 1)), "no draws");

        room.beginTurn(System.currentTimeMillis());
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "no slow opening once closed");

        MatchFlow.settle(room);
        check(room.getRound() == 2, "the next tick on an empty field deals the next round");
        check(room.getDamage1() == 5 && room.getDamage2() == 5, "damage carries");
        check(room.hand(1).size() == 4 && room.hand(2).size() == 4 && room.getDeck().size() == 28, "fresh deal");
        check(room.getTurn() == 1, "the emptier opens the next round");
    }

    private static void truceWinnerOpensNextRound() {
        RoomState room = room("truce-opener");
        MatchFlow.deal(room);
        check(room.getTurn() == 1, "match opens with player 1");
        room.hand(1).clear();
        room.hand(2).clear();
        room.hand(1).add(CardCatalog.card("red", "ace"));
        room.getDeck().clear();
        check(MatchFlow.truce(room), "player 2 emptied");
        check(room.getNextRoundStarter() == 2, "emptier is remembered");
        MatchFlow.settle(room);
        check(room.getRound() == 2, "redealt");
        check(room.getTurn() == 2, "truce winner opens");
        check(room.getRoundStarter() == 2, "starter tracked");
    }

    private static void bothHandsFullDoNotTruce() {
        RoomState room = room("no-truce");
        room.hand(1).add(CardCatalog.card("red", "ace"));
        room.hand(2).add(CardCatalog.card("yellow", "6"));
        room.getDeck().add(CardCatalog.card("blue", "jack"));
        check(!MatchFlow.truce(room), "both hands still hold cards");
        check(!room.isRoundClosed(), "the round stays open");
        check(room.getDeck().size() == 1, "deck untouched");
    }

    private static void halfDamageCanEndTheMatch() {
        RoomState room = room("truce-lose");
        room.setDamage1(95);
        room.hand(1).add(CardCatalog.card("red", "ace"));
        room.hand(1).add(CardCatalog.card("green", "ace"));
        room.getDeck().add(CardCatalog.card("blue", "ace"));
        check(MatchFlow.truce(room), "truce");
        check(room.getDamage1() == 106, "half of the two aces in hand");
        check(room.getPhase() == GamePhase.GAMEOVER, "over");
        check("2".equals(room.getWinner()), "the other player wins");
    }

    private static void closedRoundWaitsForUnitsThenKeepsDamage() {
        RoomState room = room("close");
        room.hand(2).add(CardCatalog.card("red", "ace"));
        room.hand(2).add(CardCatalog.card("yellow", "6"));
        room.setDamage1(3);
        room.getUnits().add(Circle.between("a", 1, 1, 0, 5, 0));
        MatchFlow.settle(room);
        check(room.getRound() == 1, "units are still walking");
        check(room.getDamage2() == 8, "half damage is already dealt");
        check(room.getDamage1() == 3, "earlier damage stays");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "pace stays fast");
        room.getUnits().clear();
        MatchFlow.settle(room);
        check(room.getRound() == 2, "new round after the field clears");
        check(room.getDamage1() == 3 && room.getDamage2() == 8, "damage carries");
        check(!room.isRoundClosed(), "the new round is open");
        check(room.getTurn() == 1, "emptier (player 1) opens");
    }

    private static void closedRoundWaitsForPendingGateWaves() {
        RoomState room = room("close-waves");
        room.hand(1).add(CardCatalog.card("yellow", "7"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        check(MatchFlow.play(room, 1, "yellow", "7") == null, "play seven");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        check(room.getPendingSpawns().size() == 4, "later waves waiting");
        check(MatchFlow.truce(room), "truce closes round");
        room.getUnits().clear();
        MatchFlow.settle(room);
        check(room.getRound() == 1, "does not redeal while gate waves are still pending");
        room.getPendingSpawns().clear();
        MatchFlow.settle(room);
        check(room.getRound() == 2, "redeals once units and pending waves are empty");
    }

    private static void sixAsLastCardReshufflesDiscardBeforeTruce() {
        RoomState room = room("six-last-reshuffle");
        room.getDiscard().add(CardCatalog.card("blue", "9"));
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play six");
        check(room.getDeck().size() == 1, "old discard recycled into deck");
        check(!MatchFlow.truce(room), "must still cover six from reshuffled deck");
        check(!room.isRoundClosed(), "round stays open");
    }

    private static void openingOfATurnIsHalfSpeed() {
        RoomState room = room("slow");
        room.beginTurn(System.currentTimeMillis());
        room.getUnits().add(Circle.between("a", 1, 0, 0, 5, 0));
        MatchFlow.march(room);
        double slowTick = FieldRules.SLOW_SPEED * (FieldRules.STEP_MS / 1000.0);
        double normalTick = FieldRules.SPEED * (FieldRules.STEP_MS / 1000.0);
        near(room.getUnits().get(0).getX(), slowTick, 1e-6);
        check(Math.abs(room.getSpeed() - FieldRules.SLOW_SPEED) < 1e-9, "slow pace");
        room.beginTurn(System.currentTimeMillis() - CardCatalog.SLOW_MS - 1);
        MatchFlow.march(room);
        near(room.getUnits().get(0).getX(), slowTick + normalTick, 1e-6);
        check(Math.abs(room.getSpeed() - FieldRules.SPEED) < 1e-9, "normal pace");
    }

    private static void timeoutDrawsAndPasses() {
        RoomState room = room("candle");
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        room.getDeck().add(CardCatalog.card("blue", "7"));
        room.getUnits().add(Circle.between("a", 1, 1, 0, 5, 0));
        room.setTurn(1);
        MatchFlow.timeout(room);
        check(room.hand(1).size() == 1, "took a card");
        check("6".equals(room.hand(1).get(0).rank()), "top of the deck");
        check(room.getDeck().size() == 1, "rest stays");
        check(room.getTurn() == 2, "turn passed");
        check(room.getUnits().size() == 1, "no spawn");
        near(room.getUnits().get(0).getX(), 1, 1e-9);
        check(MatchFlow.TIMEOUT.equals(room.getNotice()), "notice");
    }

    private static void timeoutWithEmptyDeckJustPasses() {
        RoomState room = room("empty-candle");
        room.hand(1).add(CardCatalog.card("red", "ace"));
        room.setTurn(1);
        MatchFlow.timeout(room);
        check(room.hand(1).size() == 1, "hand unchanged");
        check(room.getTurn() == 2, "turn passed");
        check(room.getUnits().isEmpty(), "still no units");
    }

    private static void botPlaysFirstLegalCard() {
        RoomState room = room("bot");
        room.getDiscard().add(CardCatalog.card("yellow", "king"));
        room.hand(2).add(CardCatalog.card("blue", "7"));
        room.hand(2).add(CardCatalog.card("yellow", "6"));
        room.setTurn(2);
        Card card = MatchFlow.firstLegal(room, 2);
        check(card != null && "yellow".equals(card.color()) && "6".equals(card.rank()), "skips the blue seven");
        check(MatchFlow.play(room, 2, card.color(), card.rank()) == null, "bot play");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        check(room.getPendingSpawns().size() == 3, "queued");
        check(room.getTurn() == 2, "the bot must cover its six");
    }

    private static void sevenMakesOpponentTakeTwo() {
        RoomState room = room("seven");
        room.hand(1).add(CardCatalog.card("blue", "7"));
        room.hand(1).add(CardCatalog.card("red", "king"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        room.getDeck().add(CardCatalog.card("red", "8"));
        room.getDeck().add(CardCatalog.card("green", "10"));
        check(MatchFlow.play(room, 1, "blue", "7") == null, "play");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        check(room.getPendingSpawns().size() == 4, "rest queued");
        check(room.getTurn() == 2, "turn passes to the opponent");
        check(room.hand(2).size() == 3, "opponent took two");
        check("6".equals(room.hand(2).get(1).rank()) && "8".equals(room.hand(2).get(2).rank()), "from the top");
        check(room.getDeck().size() == 1, "two left the deck");
        check(room.hand(1).size() == 1, "the player who played keeps the rest");
        check(MatchFlow.SEVEN.equals(room.getNotice()), "notice");
        check(!room.isDrewThisTurn(), "forced cards are not the opponent's own draw");
        check(MatchFlow.draw(room, 2) == null, "opponent may still draw once");
    }

    private static void sevenTakesWhatIsLeft() {
        RoomState room = room("seven-short");
        room.hand(1).add(CardCatalog.card("blue", "7"));
        room.hand(1).add(CardCatalog.card("red", "king"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "blue", "7") == null, "play");
        check(room.hand(2).size() == 2, "only one card was left");
        check(room.getDeck().isEmpty(), "deck is empty");
        check(room.getTurn() == 2, "turn passes");
    }

    private static void redKingMakesOpponentTakeFive() {
        RoomState room = room("red-king");
        room.hand(1).add(CardCatalog.card("red", "king"));
        room.hand(1).add(CardCatalog.card("blue", "king"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        for (String rank : List.of("6", "7", "8", "9", "10", "jack")) {
            room.getDeck().add(CardCatalog.card("yellow", rank));
        }
        check(MatchFlow.play(room, 1, "red", "king") == null, "play");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        check(room.getPendingSpawns().size() == 1, "one waiting");
        check(room.getTurn() == 2, "turn passes to the opponent");
        check(room.hand(2).size() == 6, "opponent took five");
        check(room.getDeck().size() == 1, "five left the deck");
        check(MatchFlow.RED_KING.equals(room.getNotice()), "notice");
        check(!room.isDrewThisTurn(), "forced cards are not the opponent's own draw");
    }

    private static void otherKingsDoNothing() {
        RoomState room = room("blue-king");
        room.hand(1).add(CardCatalog.card("blue", "king"));
        room.hand(1).add(CardCatalog.card("red", "6"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "blue", "king") == null, "play");
        check(room.hand(2).size() == 1, "opponent takes nothing");
        check(room.getDeck().size() == 1, "deck untouched");
        check(MatchFlow.PLAYED.equals(room.getNotice()), "plain play");
        check(room.getTurn() == 2, "turn passes");
    }

    private static void aceSkipsOpponent() {
        RoomState room = room("ace-skip");
        room.hand(1).add(CardCatalog.card("red", "ace"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        room.setDrewThisTurn(true);
        check(MatchFlow.play(room, 1, "red", "ace") == null, "play");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        check(room.getPendingSpawns().size() == 8, "later waves");
        check(room.getTurn() == 1, "the same player moves again");
        check(!room.isDrewThisTurn(), "a fresh turn may draw again");
        check(MatchFlow.ACE.equals(room.getNotice()), "notice");
        check(room.hand(2).size() == 1, "opponent draws nothing");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.play(room, 2, "red", "9")), "opponent is skipped");
        check(MatchFlow.play(room, 1, "red", "8") == null, "second move");
        check(room.getTurn() == 2, "then the opponent");
    }

    private static void sixMustBeCovered() {
        RoomState room = room("six-cover");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("yellow", "7"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        check(room.getTurn() == 1, "the same player moves again");
        check(room.isMustCover(), "the six waits for a cover");
        check(MatchFlow.SIX.equals(room.getNotice()), "notice");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.play(room, 2, "green", "9")), "opponent waits");
        check(MatchFlow.MUST_PLAY.equals(MatchFlow.draw(room, 1)), "no draw while a cover is in hand");
        check(MatchFlow.ILLEGAL_CARD.equals(MatchFlow.play(room, 1, "red", "8")), "the cover must fit the six");
        check(MatchFlow.play(room, 1, "blue", "9") == null, "cover");
        check(room.getTurn() == 2, "then the opponent");
        check(!room.isMustCover(), "covered");
    }

    private static void sixWithoutCoverDrawsUntilOneFits() {
        RoomState room = room("six-draw");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("green", "7"));
        room.getDeck().add(CardCatalog.card("yellow", "9"));
        room.getDeck().add(CardCatalog.card("blue", "jack"));
        room.getDeck().add(CardCatalog.card("red", "10"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        check(MatchFlow.draw(room, 1) == null, "first draw");
        check(MatchFlow.draw(room, 1) == null, "second draw is allowed while covering");
        check(MatchFlow.draw(room, 1) == null, "third draw brings the blue jack");
        check(MatchFlow.MUST_PLAY.equals(MatchFlow.draw(room, 1)), "the jack fits, so it must be played");
        check(room.getDeck().size() == 1, "three cards drawn");
        check(MatchFlow.play(room, 1, "blue", "jack") == null, "cover with the drawn card");
        check(room.getTurn() == 2 && !room.isMustCover(), "turn passes");
    }

    private static void sixAsLastCardDoesNotCloseTheRound() {
        RoomState room = room("six-last");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        room.getDeck().add(CardCatalog.card("green", "7"));
        room.getDeck().add(CardCatalog.card("blue", "9"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        check(!MatchFlow.truce(room), "the six still has to be covered");
        check(!room.isRoundClosed(), "round open");
        check(MatchFlow.draw(room, 1) == null && MatchFlow.draw(room, 1) == null, "draws to the blue nine");
        check(MatchFlow.play(room, 1, "blue", "9") == null, "cover");
        check(room.hand(1).size() == 1, "the green seven stays in hand");
    }

    private static void timeoutCoversTheSix() {
        RoomState room = room("six-timeout");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("red", "7"));
        room.getDeck().add(CardCatalog.card("blue", "king"));
        room.getDeck().add(CardCatalog.card("green", "8"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        MatchFlow.timeout(room);
        check("king".equals(room.topDiscard().rank()), "the drawn king covered the six");
        check(room.hand(1).size() == 1 && "7".equals(room.hand(1).get(0).rank()), "the red seven stays");
        check(room.getDeck().size() == 1, "drew two");
        check(room.getTurn() == 2 && !room.isMustCover(), "turn passes");
    }

    private static void sixWithNoCoverAndEmptyDeckPasses() {
        RoomState room = room("six-empty");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        check(MatchFlow.EMPTY_DECK.equals(MatchFlow.draw(room, 1)), "nothing to draw");
        MatchFlow.timeout(room);
        check(room.getTurn() == 2 && !room.isMustCover(), "turn passes");
        check(MatchFlow.PASSED.equals(room.getNotice()), "notice");
    }

    private static void queenOrdersTheNextColor() {
        RoomState room = room("queen");
        room.getDiscard().add(CardCatalog.card("yellow", "8"));
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        room.hand(2).add(CardCatalog.card("yellow", "9"));
        room.hand(2).add(CardCatalog.card("green", "7"));
        check(MatchFlow.CHOOSE_COLOR.equals(MatchFlow.play(room, 1, "yellow", "queen")), "a queen needs a color");
        check(MatchFlow.CHOOSE_COLOR.equals(MatchFlow.play(room, 1, "yellow", "queen", "purple")), "a real color");
        check(room.hand(1).size() == 2 && room.getTurn() == 1, "nothing happened");
        check(MatchFlow.play(room, 1, "yellow", "queen", "Green") == null, "play");
        check("green".equals(room.getOrderedColor()), "green ordered");
        check(MatchFlow.QUEEN.equals(room.getNotice()), "notice");
        check(room.getUnits().size() == 3, "three people");
        check(room.getTurn() == 2, "turn passes");
        check(MatchFlow.ILLEGAL_CARD.equals(MatchFlow.play(room, 2, "yellow", "9")), "the queen's own color is gone");
        check(MatchFlow.play(room, 2, "green", "7") == null, "the ordered color");
        check(room.getOrderedColor() == null, "the order is spent");
    }

    private static void queenCoversAQueen() {
        RoomState room = room("queen-queen");
        room.getDiscard().add(CardCatalog.card("yellow", "8"));
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        room.hand(2).add(CardCatalog.card("red", "queen"));
        room.hand(2).add(CardCatalog.card("blue", "7"));
        check(MatchFlow.play(room, 1, "yellow", "queen", "green") == null, "first queen");
        check(MatchFlow.play(room, 2, "red", "queen", "blue") == null, "a queen goes on any order");
        check("blue".equals(room.getOrderedColor()), "the new order");
        check(MatchFlow.play(room, 1, "blue", "9") == null, "blue now fits");
    }

    private static void queenGoesOnAnything() {
        RoomState room = room("queen-any");
        room.getDiscard().add(CardCatalog.card("blue", "6"));
        room.setMustCover(true);
        room.hand(1).add(CardCatalog.card("red", "queen"));
        room.hand(1).add(CardCatalog.card("red", "9"));
        room.hand(2).add(CardCatalog.card("green", "7"));
        check(MatchFlow.firstLegal(room, 1) != null, "the queen fits a blue six");
        check(MatchFlow.MUST_PLAY.equals(MatchFlow.draw(room, 1)), "so no drawing");
        check(MatchFlow.play(room, 1, "red", "queen", "green") == null, "the queen covers the six");
        check(!room.isMustCover() && room.getTurn() == 2, "covered, turn passes");
        check("green".equals(room.getOrderedColor()), "green ordered");
    }

    private static void autoPlayOrdersTheColorItHoldsMost() {
        RoomState room = room("queen-bot");
        room.hand(2).add(CardCatalog.card("yellow", "queen"));
        room.hand(2).add(CardCatalog.card("blue", "9"));
        room.hand(2).add(CardCatalog.card("blue", "10"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        room.setTurn(2);
        Card queen = room.hand(2).get(0);
        check(MatchFlow.autoPlay(room, 2, queen) == null, "bot plays the queen");
        check("blue".equals(room.getOrderedColor()), "fallback: two blues in hand");
    }

    private static void botPrefersSevenOverAce() {
        RoomState room = room("prio-seven");
        room.getDiscard().add(CardCatalog.card("yellow", "king"));
        room.hand(1).add(CardCatalog.card("yellow", "ace"));
        room.hand(1).add(CardCatalog.card("yellow", "7"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "7".equals(pick.rank()), "seven before ace");
    }

    private static void botPrefersAceOverSix() {
        RoomState room = room("prio-ace");
        room.getDiscard().add(CardCatalog.card("yellow", "king"));
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        room.hand(1).add(CardCatalog.card("yellow", "ace"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "ace".equals(pick.rank()), "ace before six");
    }

    private static void botSkipsUncoveredSixWhenOtherLegal() {
        RoomState room = room("six-skip");
        room.getDiscard().add(CardCatalog.card("yellow", "king"));
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        room.hand(1).add(CardCatalog.card("blue", "king"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "blue".equals(pick.color()) && "king".equals(pick.rank()),
                "other legal over uncovered six");
    }

    private static void botPlaysUncoveredSixWhenOnlyMove() {
        RoomState room = room("six-only");
        room.getDiscard().add(CardCatalog.card("yellow", "king"));
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "6".equals(pick.rank()), "six is the only legal");
    }

    private static void botSavesMajorityColorSixForLast() {
        RoomState room = room("six-majority");
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        room.hand(1).add(CardCatalog.card("blue", "6"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "blue".equals(pick.color()) && "6".equals(pick.rank()),
                "rarer blue six before yellow");
    }

    private static void botPlaysQueenLast() {
        RoomState room = room("prio-queen");
        room.getDiscard().add(CardCatalog.card("yellow", "king"));
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "8".equals(pick.rank()), "plain card before queen");
    }

    private static void queenOrdersRedWhenHoldingRedKing() {
        RoomState room = room("queen-red-king");
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("red", "king"));
        room.hand(1).add(CardCatalog.card("blue", "7"));
        check("red".equals(MatchFlow.favoriteColor(room, 1, room.hand(1).get(0))), "red king suit");
    }

    private static void queenOrdersSevenColorWhenHoldingSeven() {
        RoomState room = room("queen-seven");
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("green", "7"));
        room.hand(1).add(CardCatalog.card("blue", "ace"));
        check("green".equals(MatchFlow.favoriteColor(room, 1, room.hand(1).get(0))), "seven suit");
    }

    private static void queenOrdersAceColorWhenHoldingAce() {
        RoomState room = room("queen-ace");
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("blue", "ace"));
        room.hand(1).add(CardCatalog.card("green", "9"));
        room.hand(1).add(CardCatalog.card("green", "10"));
        check("blue".equals(MatchFlow.favoriteColor(room, 1, room.hand(1).get(0))), "ace suit over count");
    }

    private static void gatesSpawnFirstWaveAndQueueRest() {
        RoomState room = room("gates");
        check(FieldRules.SPAWN_GATES.equals(room.getSpawnMode()), "default gates");
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        check(MatchFlow.play(room, 1, "yellow", "8") == null, "play");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "three leave now");
        check(room.getPendingSpawns().size() == 5, "five wait");
        for (Circle circle : room.getUnits()) {
            check(isGateY(circle.getY()), "gate " + circle.getY());
        }
    }

    private static void gateWavesReleaseOnMarch() {
        RoomState room = room("gates-wave");
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "yellow", "6") == null, "play");
        check(room.getPendingSpawns().size() == 3, "queued");
        MatchFlow.march(room);
        check(room.getPendingSpawns().isEmpty(), "second wave released");
        check(room.getUnits().size() == 6, "all six on the field");
    }

    private static void wallModeSpawnsAllAtOnce() {
        RoomState room = room("wall");
        room.setSpawnMode(FieldRules.SPAWN_WALL);
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "yellow", "6") == null, "play");
        check(room.getUnits().size() == 6, "all at once");
        check(room.getPendingSpawns().isEmpty(), "no waves");
        assertNoOverlap(room.getUnits());
    }

    private static RoomState room(String id) {
        return new RoomState("room-" + id, List.of(
                new PlayerInfo("p1", "ada", 1),
                new PlayerInfo("p2", "bob", 2)));
    }

    private static boolean isGateY(double y) {
        for (double gate : FieldRules.GATE_Y) {
            if (Math.abs(gate - y) < 1e-9) {
                return true;
            }
        }
        return false;
    }

    private static void assertNoOverlap(List<Circle> circles) {
        for (int i = 0; i < circles.size(); i++) {
            for (int j = i + 1; j < circles.size(); j++) {
                Circle a = circles.get(i);
                Circle b = circles.get(j);
                double dx = a.getX() - b.getX();
                double dy = a.getY() - b.getY();
                double reach = a.getRadius() + b.getRadius();
                check(dx * dx + dy * dy > reach * reach, "spawn overlap");
            }
        }
    }

    private static void near(double actual, double expected, double tolerance) {
        check(Math.abs(actual - expected) < tolerance, actual + " != " + expected);
    }

    private static void contains(String json, String needle) {
        check(json.contains(needle), "missing " + needle);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
