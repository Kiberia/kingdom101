package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.PlayerInfo;
import com.gridtactics.server.model.Removal;
import com.gridtactics.server.model.RoomMessage;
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
        cardTagsMatchCatalogRules();
        deckHasEveryCardOnce();
        dealGivesFourAndTwentyEight();
        openMatchPlaysHandZero();
        sixFromHandReleasesOneUnit();
        aceJuggernautStatsByColor();
        sixChainBuffsCoveringCard();
        deckCardCannotBePlayed();
        missingCardIsRejected();
        wrongColorIsRejected();
        drawMovesTopCard();
        passLeavesUnitsWhereTheyAre();
        passOpensMarchWindow();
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
        peacefulCardsDealNoRebellionDamageAndHalfPower();
        jackBlinkSpawnsBlinkReadyUnitsAndDodgesEnemy();
        emptyHandClosesRoundWhileDeckHasCards();
        truceWinnerOpensNextRound();
        bothHandsFullDoNotTruce();
        halfDamageCanEndTheMatch();
        closedRoundWaitsForUnitsThenKeepsDamage();
        closedRoundWaitsForPendingGateWaves();
        sixAsLastCardReshufflesDiscardBeforeTruce();
        playMarchesThenThinkCrawls();
        timeoutDrawsAndPasses();
        timeoutWithEmptyDeckJustPasses();
        botPlaysFirstLegalCard();
        sevenMakesOpponentTakeTwo();
        sevenTakesWhatIsLeft();
        aceSkipsOpponent();
        redKingMakesOpponentTakeFive();
        otherKingsDoNothing();
        kingRallyBuffsExistingSameColorAllies();
        kingRetinueSpawnsThreeEscortsThenCenterCommander();
        sixMustBeCovered();
        sixWithoutCoverDrawsUntilOneFits();
        sixAsLastCardDoesNotCloseTheRound();
        timeoutCoversTheSix();
        sixWithNoCoverAndEmptyDeckPasses();
        queenOrdersTheNextColor();
        queenCoversAQueen();
        queenGoesOnAnything();
        queenFinishHealsOwnerWithoutOpponentRebellion();
        queenFinishAfterSixChainHealsTwentyPlusFivePerSix();
        autoPlayOrdersTheColorItHoldsMost();
        botPrefersSevenOverAce();
        botPrefersAceOverSix();
        botSkipsUncoveredSixWhenOtherLegal();
        botPlaysUncoveredSixWhenOnlyMove();
        botSavesMajorityColorSixForLast();
        botPlaysQueenLast();
        botHoldsPeacefulTenOverHeavyNine();
        botCombosRallyKingWhenAlliesOnField();
        botCoversSixWithHighUnitWave();
        botAvoidsWastingSaintAtZeroDamage();
        queenOrdersRedWhenHoldingRedKing();
        queenOrdersSevenColorWhenHoldingSeven();
        queenOrdersAceColorWhenHoldingAce();
        queenOrdersGreenWhenDamagedHigh();
        gatesSpawnFirstWaveAndQueueRest();
        gateWavesReleaseOnMarch();
        cannotPlayOrDrawWhilePreviousCardIsSpawning();
        pendingTurnAppliesWhenMarchAlreadyExpired();
        System.out.println("ok");
    }

    private static void catalogMatchesFile() throws Exception {
        String json = Files.readString(Path.of("shared", "cards.json"));
        contains(json, "\"yellow\"");
        contains(json, "\"green\"");
        contains(json, "\"blue\"");
        contains(json, "\"red\"");
        contains(json, "\"id\": \"6\", \"units\": 1, \"tags\": [\"vanguard\"]");
        contains(json, "\"id\": \"7\", \"units\": 1, \"tags\": [\"agitator\", \"saboteur\"]");
        contains(json, "\"id\": \"9\", \"units\": 9, \"tags\": []");
        contains(json, "\"id\": \"10\", \"name\": \"peasant\", \"units\": 10, \"tags\": [\"peaceful\"]");
        contains(json, "\"id\": \"jack\", \"units\": 2, \"tags\": [\"blink\"]");
        contains(json, "\"id\": \"queen\", \"units\": 1, \"tags\": [\"trendsetter\", \"saint\"]");
        contains(json, "\"id\": \"king\", \"units\": 4, \"tags\": [\"rally\", \"retinue\"]");
        contains(json, "\"id\": \"ace\", \"units\": 1, \"tags\": [\"saboteur\", \"juggernaut\"]");
        contains(json, "{ \"color\": \"red\", \"rank\": \"king\", \"tags\": [\"infiltrator\"] }");
        contains(json, "\"peaceful\"");
        contains(json, "\"blink\"");
        contains(json, "\"infiltrator\"");
        contains(json, "\"saint\"");
        contains(json, "\"finishHealBase\": 20");
        contains(json, "\"finishHealPerSix\": 5");
        check(CardCatalog.OPPONENT_DRAWS == 2, "agitator draws");
        check(CardCatalog.RED_KING_DRAWS == 5, "infiltrator draws");
        contains(json, "\"handSize\": 4");
        contains(json, "\"losingDamage\": 101");
        contains(json, "\"turnSeconds\": 20");
        check(CardCatalog.TURN_SECONDS == 20, "hourglass");
        check(FieldRules.MARCH_MS == 5000L, "march window");
        check(CardCatalog.card("yellow", "6").units() == 1, "six");
        check(CardCatalog.card("blue", "7").units() == 1, "seven");
        check(CardCatalog.card("red", "ace").units() == 1, "ace");
        check(CardCatalog.card("blue", "jack").units() == 2, "jack");
        check(CardCatalog.card("green", "queen").units() == 1, "queen");
        check(CardCatalog.card("yellow", "king").units() == 4, "king");
        check(CardCatalog.card("purple", "6") == null, "unknown color");
        check(CardCatalog.LOSING_DAMAGE == 101, "damage");
        check(CardCatalog.HAND_SIZE == 4, "hand");
    }

    private static void cardTagsMatchCatalogRules() {
        Card redKing = CardCatalog.card("red", "king");
        check(CardCatalog.hasTag(redKing, CardTag.INFILTRATOR), "red king has infiltrator");
        check(CardCatalog.hasTag(redKing, CardTag.RALLY), "red king has rally");
        check(CardCatalog.hasTag(redKing, CardTag.RETINUE), "red king has retinue");
        check(CardCatalog.hasTag(redKing, CardTag.SWIFT), "red king has swift");
        check(CardCatalog.opponentDraws(redKing) == 5, "infiltrator draws 5");

        Card blueKing = CardCatalog.card("blue", "king");
        check(!CardCatalog.hasTag(blueKing, CardTag.INFILTRATOR), "blue king is not infiltrator");
        check(CardCatalog.hasTag(blueKing, CardTag.RALLY), "blue king has rally");
        check(CardCatalog.hasTag(blueKing, CardTag.RETINUE), "blue king has retinue");
        check(CardCatalog.hasTag(blueKing, CardTag.EVASIVE), "blue king has evasive");
        check(CardCatalog.opponentDraws(blueKing) == 0, "blue king draws 0");

        Card greenSeven = CardCatalog.card("green", "7");
        check(CardCatalog.hasTag(greenSeven, CardTag.AGITATOR), "seven has agitator");
        check(CardCatalog.hasTag(greenSeven, CardTag.SABOTEUR), "seven has saboteur");
        check(CardCatalog.hasTag(greenSeven, CardTag.MEDIC), "green has medic");
        check(CardCatalog.opponentDraws(greenSeven) == 2, "agitator draws 2");
        check(CardCatalog.skipsOpponent(greenSeven), "seven skips opponent");

        Card yellowAce = CardCatalog.card("yellow", "ace");
        check(CardCatalog.hasTag(yellowAce, CardTag.SABOTEUR), "ace has saboteur");
        check(CardCatalog.hasTag(yellowAce, CardTag.JUGGERNAUT), "ace has juggernaut");
        check(CardCatalog.hasTag(yellowAce, CardTag.SHIELDED), "yellow has shielded");

        Card redQueen = CardCatalog.card("red", "queen");
        check(CardCatalog.hasTag(redQueen, CardTag.TRENDSETTER), "queen has trendsetter");
        check(CardCatalog.hasTag(redQueen, CardTag.SAINT), "queen has saint");

        Card blueSix = CardCatalog.card("blue", "6");
        check(CardCatalog.hasTag(blueSix, CardTag.VANGUARD), "six has vanguard");

        Card yellowTen = CardCatalog.card("yellow", "10");
        check(CardCatalog.hasTag(yellowTen, CardTag.PEACEFUL), "ten has peaceful");
        check(CardCatalog.isPeaceful(yellowTen), "isPeaceful for ten");
        check(!CardCatalog.isPeaceful(CardCatalog.card("yellow", "9")), "nine is not peaceful");

        Card blueJack = CardCatalog.card("blue", "jack");
        check(CardCatalog.hasTag(blueJack, CardTag.BLINK), "jack has blink");
        check(CardCatalog.hasBlink(blueJack), "hasBlink for jack");
        check(!CardCatalog.hasBlink(CardCatalog.card("blue", "8")), "eight does not blink");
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

    private static void openMatchPlaysHandZero() {
        RoomState room = room("open-match");
        MatchFlow.deal(room);
        Card opening = room.hand(1).get(0);
        check(MatchFlow.openMatch(room) == null, "openMatch");
        check(room.hand(1).size() == 3, "hand lost opening card");
        check(room.topDiscard() != null, "discard set");
        check(opening.color().equals(room.topDiscard().color())
                && opening.rank().equals(room.topDiscard().rank()), "played hand[0]");
        check(!room.getUnits().isEmpty() || CardCatalog.healsOnFinish(opening), "spawned or saint");
    }

    private static void sixFromHandReleasesOneUnit() {
        RoomState room = room("six");
        room.hand(1).add(CardCatalog.card("yellow", "6"));
        check(MatchFlow.play(room, 1, "yellow", "6") == null, "play");
        check(room.hand(1).isEmpty(), "left the hand");
        check(room.topDiscard().rank().equals("6"), "discard");
        check(room.getUnits().size() == 1, "six releases one unit");
        check(room.getPendingSpawns().isEmpty(), "no second wave for one unit");
        check(room.getTurn() == 1, "a six keeps the turn");
        check(room.getSixChain() == 1, "six chain started");
        Circle circle = room.getUnits().get(0);
        check(circle.getPlayer() == 1, "owner");
        check("yellow".equals(circle.getColor()), "color");
        check(circle.getHits() == 1, "six unit has 1 hit");
        near(circle.getPower(), 1.0, 1e-9);
        near(circle.getX(), FieldRules.MIN_X, 1e-9);
        near(circle.getDestX(), FieldRules.MAX_X, 1e-9);
        check(isGateY(circle.getY()), "start gate " + circle.getY());
        check(circle.getDestY() >= FieldRules.DEST_MIN_Y && circle.getDestY() <= FieldRules.DEST_MAX_Y, "dest y");
    }

    private static void aceJuggernautStatsByColor() {
        RoomState redRoom = room("ace-red");
        redRoom.hand(1).add(CardCatalog.card("red", "ace"));
        check(MatchFlow.play(redRoom, 1, "red", "ace") == null, "play red ace");
        check(redRoom.getUnits().size() == 1 && redRoom.getPendingSpawns().isEmpty(), "one red juggernaut");
        Circle red = redRoom.getUnits().get(0);
        check(red.getHits() == 2, "red ace has 2 hits");
        near(red.getPower(), 3.0, 1e-9);
        red.setX(FieldRules.MAX_X - FieldRules.STEP);
        red.setY(red.getDestY());
        MatchFlow.march(redRoom);
        near(redRoom.getDamage2(), 3.0, 1e-9);

        RoomState yellowRoom = room("ace-yellow");
        yellowRoom.hand(1).add(CardCatalog.card("yellow", "ace"));
        check(MatchFlow.play(yellowRoom, 1, "yellow", "ace") == null, "play yellow ace");
        check(yellowRoom.getUnits().size() == 1, "one yellow juggernaut");
        Circle yellow = yellowRoom.getUnits().get(0);
        check(yellow.getHits() == 3, "yellow ace has 3 hits");
        near(yellow.getPower(), 3.0, 1e-9);
        yellow.setX(FieldRules.MAX_X - FieldRules.STEP);
        yellow.setY(yellow.getDestY());
        MatchFlow.march(yellowRoom);
        near(yellowRoom.getDamage2(), 3.0, 1e-9);

        RoomState greenRoom = room("ace-green");
        greenRoom.setDamage1(10);
        greenRoom.hand(1).add(CardCatalog.card("green", "ace"));
        check(MatchFlow.play(greenRoom, 1, "green", "ace") == null, "play green ace");
        Circle green = greenRoom.getUnits().get(0);
        check(green.getHits() == 2, "green ace has 2 hits");
        near(green.getPower(), 3.0, 1e-9);
        green.setX(FieldRules.MAX_X - FieldRules.STEP);
        green.setY(green.getDestY());
        MatchFlow.march(greenRoom);
        check(green.isReturning(), "green ace turns home");
        near(greenRoom.getDamage2(), 0.0, 1e-9);
        green.setX(FieldRules.MIN_X + FieldRules.STEP);
        green.setY(green.getDestY());
        MatchFlow.march(greenRoom);
        check(greenRoom.getUnits().isEmpty(), "green ace returned home");
        near(greenRoom.getDamage1(), 7.0, 1e-9);
    }

    private static void sixChainBuffsCoveringCard() {
        RoomState room = room("six-chain");
        room.hand(1).add(CardCatalog.card("red", "6"));
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(1).add(CardCatalog.card("blue", "10"));
        room.hand(1).add(CardCatalog.card("green", "8"));
        room.hand(2).add(CardCatalog.card("blue", "9"));

        check(MatchFlow.play(room, 1, "red", "6") == null, "first six");
        check(room.getSixChain() == 1, "chain 1");
        check(room.getUnits().size() == 1 && room.getUnits().get(0).getHits() == 1, "six unit");
        near(room.getUnits().get(0).getPower(), 1.0, 1e-9);

        finishMarch(room);
        check(MatchFlow.play(room, 1, "blue", "6") == null, "second six");
        check(room.getSixChain() == 2, "chain 2");
        check(room.getUnits().size() == 2, "second six adds one plain unit");
        near(room.getUnits().get(1).getPower(), 1.0, 1e-9);

        room.getUnits().clear();
        finishMarch(room);
        check(MatchFlow.play(room, 1, "blue", "10") == null, "cover with ten");
        check(room.getSixChain() == 0, "chain consumed");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave of ten");
        check(room.getPendingSpawns().size() == 7, "seven waiting");
        for (Circle circle : room.getUnits()) {
            near(circle.getPower(), 1.5, 1e-9);
        }
        while (!room.getPendingSpawns().isEmpty()) {
            MatchFlow.march(room);
        }
        check(room.getUnits().size() == 10, "all ten released");
        for (Circle circle : room.getUnits()) {
            near(circle.getPower(), 1.5, 1e-9);
        }

        RoomState single = room("six-single-green");
        single.setDamage1(10);
        single.hand(1).add(CardCatalog.card("green", "6"));
        single.hand(1).add(CardCatalog.card("green", "8"));
        single.hand(2).add(CardCatalog.card("red", "9"));
        check(MatchFlow.play(single, 1, "green", "6") == null, "green six");
        single.getUnits().clear();
        finishMarch(single);
        check(MatchFlow.play(single, 1, "green", "8") == null, "cover with green eight");
        check(single.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        for (Circle circle : single.getUnits()) {
            near(circle.getPower(), 1.5, 1e-9);
        }
        Circle g = single.getUnits().get(0);
        g.setX(FieldRules.MAX_X - FieldRules.STEP);
        g.setY(g.getDestY());
        single.getUnits().clear();
        single.getPendingSpawns().clear();
        single.getUnits().add(g);
        MatchFlow.march(single);
        g.setX(FieldRules.MIN_X + FieldRules.STEP);
        g.setY(g.getDestY());
        MatchFlow.march(single);
        near(single.getDamage1(), 8.5, 1e-9);

        RoomState aceRoom = room("six-ace");
        aceRoom.hand(1).add(CardCatalog.card("yellow", "6"));
        aceRoom.hand(1).add(CardCatalog.card("yellow", "ace"));
        aceRoom.hand(2).add(CardCatalog.card("red", "9"));
        check(MatchFlow.play(aceRoom, 1, "yellow", "6") == null, "yellow six");
        aceRoom.getUnits().clear();
        finishMarch(aceRoom);
        check(MatchFlow.play(aceRoom, 1, "yellow", "ace") == null, "yellow ace covers six");
        check(aceRoom.getUnits().size() == 1 && aceRoom.getSixChain() == 0, "one buffed yellow ace");
        check(aceRoom.getUnits().get(0).getHits() == 3, "yellow ace still 3 hits");
        near(aceRoom.getUnits().get(0).getPower(), 3.5, 1e-9);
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
        check(room.getTurnDeadlineMs() == 12345, "draw does not touch the hourglass");
        check(room.getUnits().isEmpty(), "draw spawns nothing");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.draw(room, 2)), "not their turn");
        room.setDrewThisTurn(false);
        room.getDeck().clear();
        check(MatchFlow.EMPTY_DECK.equals(MatchFlow.draw(room, 1)), "empty deck");
    }

    private static void passLeavesUnitsWhereTheyAre() {
        // pass() itself does not step the field — it opens a march window for the next ticks.
        RoomState room = room("step");
        room.getUnits().add(Circle.between("a", 1, 0, 0, 5, 0));
        room.getUnits().add(Circle.between("b", 2, 5, 1, 0, 1));
        room.setTurn(1);
        MatchFlow.pass(room);
        near(room.getUnits().get(0).getX(), 0, 1e-9);
        near(room.getUnits().get(1).getX(), 5, 1e-9);
        check(room.getTurn() == 2, "turn after pass");
        check(MatchFlow.isMarching(room), "pass opens march window");
    }

    private static void marchMovesBothSides() {
        RoomState room = room("march");
        room.getUnits().add(Circle.between("a", 1, 0, 0, 5, 0));
        room.getUnits().add(Circle.between("b", 2, 5, 1, 0, 1));
        room.setTurn(1);
        openMarch(room);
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
        openMarch(room);
        MatchFlow.march(room);
        check(room.getUnits().isEmpty(), "left the field");
        check(room.getDamage2() == 1, "player 2 wall");
        check(room.getDamage1() == 0, "player 1 untouched");
        check(room.getTurn() == 1, "wall hit is not a turn");
    }

    private static void yellowExitDealsHalfDamage() {
        RoomState room = room("yellow-exit");
        room.getUnits().add(Circle.between("y", 1, 5 - FieldRules.STEP, 0, 5, 0, "yellow"));
        openMarch(room);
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
        openMarch(room);
        MatchFlow.march(room);
        check(room.getUnits().size() == 1, "turns for home");
        check(room.getUnits().get(0).isReturning(), "returning");
        near(room.getDamage2(), 0.0, 1e-9);
        near(room.getDamage1(), 3.0, 1e-9);
        check(Removal.TURN.equals(room.getRemoved().get(0).reason()), "turn notice");
        for (int i = 0; i < 80 && !room.getUnits().isEmpty(); i++) {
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
        openMarch(room);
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
        openMarch(room);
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
        openMarch(room);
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
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.hand(2).add(CardCatalog.card("yellow", "7"));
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
        openMarch(room);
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
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.hand(2).add(CardCatalog.card("yellow", "7"));
        check(MatchFlow.truce(room), "truce");
        check(room.getDamage2() == 5, "half of 10 hits the player who held the cards");
        check(room.getDamage1() == 0, "the empty hand takes none of it");
        check(room.hand(2).isEmpty(), "remaining cards are spent");
        check(room.isRoundClosed(), "the round is closed");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "fast pace");
        check(MatchFlow.ROUND_CLOSED.equals(MatchFlow.play(room, 1, "red", "10")), "no plays");
        check(MatchFlow.TRUCE.equals(room.getNotice()), "notice");
        check(!MatchFlow.truce(room), "both hands are empty now");
    }

    private static void peacefulCardsDealNoRebellionDamageAndHalfPower() {
        RoomState onlyPeaceful = room("truce-peaceful-only");
        onlyPeaceful.hand(2).add(CardCatalog.card("red", "10"));
        onlyPeaceful.hand(2).add(CardCatalog.card("blue", "10"));
        check(MatchFlow.truce(onlyPeaceful), "truce closes even when opponent only holds peaceful cards");
        near(onlyPeaceful.getDamage2(), 0.0, 1e-9);
        near(onlyPeaceful.getDamage1(), 0.0, 1e-9);
        check(onlyPeaceful.hand(2).isEmpty(), "peaceful cards are still discarded");
        check(onlyPeaceful.isRoundClosed(), "round closed");

        RoomState mixed = room("truce-peaceful-mixed");
        mixed.hand(2).add(CardCatalog.card("green", "10"));
        mixed.hand(2).add(CardCatalog.card("red", "9"));
        mixed.hand(2).add(CardCatalog.card("yellow", "7"));
        check(MatchFlow.truce(mixed), "truce with peaceful and non-peaceful");
        near(mixed.getDamage2(), 5.0, 1e-9);
        near(mixed.getDamage1(), 0.0, 1e-9);

        RoomState redPower = room("peaceful-red");
        redPower.hand(1).add(CardCatalog.card("red", "10"));
        redPower.hand(1).add(CardCatalog.card("red", "8"));
        redPower.hand(2).add(CardCatalog.card("blue", "8"));
        check(MatchFlow.play(redPower, 1, "red", "10") == null, "play red peasant");
        for (Circle unit : redPower.getUnits()) {
            near(unit.getPower(), 0.5, 1e-9);
        }

        RoomState yellowPower = room("peaceful-yellow");
        yellowPower.hand(1).add(CardCatalog.card("yellow", "10"));
        yellowPower.hand(1).add(CardCatalog.card("yellow", "8"));
        yellowPower.hand(2).add(CardCatalog.card("blue", "8"));
        check(MatchFlow.play(yellowPower, 1, "yellow", "10") == null, "play yellow peasant");
        for (Circle unit : yellowPower.getUnits()) {
            check(unit.getHits() == 2, "yellow peasant still shielded");
            near(unit.getPower(), 0.25, 1e-9);
        }

        RoomState greenPower = room("peaceful-green");
        greenPower.hand(1).add(CardCatalog.card("green", "10"));
        greenPower.hand(1).add(CardCatalog.card("green", "8"));
        greenPower.hand(2).add(CardCatalog.card("blue", "8"));
        check(MatchFlow.play(greenPower, 1, "green", "10") == null, "play green peasant");
        for (Circle unit : greenPower.getUnits()) {
            near(unit.getPower(), 0.5, 1e-9);
        }
    }

    private static void jackBlinkSpawnsBlinkReadyUnitsAndDodgesEnemy() {
        RoomState room = room("jack-blink");
        room.hand(1).add(CardCatalog.card("blue", "jack"));
        room.hand(1).add(CardCatalog.card("blue", "8"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        check(MatchFlow.play(room, 1, "blue", "jack") == null, "play blue jack");
        check(room.getUnits().size() == 2, "jack spawns 2 units");
        for (Circle unit : room.getUnits()) {
            check(unit.isBlinkReady(), "jack units start blink-ready");
        }
        Circle lone = Circle.between("j1", 1, 2.0, 0, 12, 0, "red", 1, 1.0, true);
        Circle blocker = Circle.between("e1", 2, 2.35, 0, 0, 0, "red");
        room.getUnits().clear();
        room.getUnits().add(lone);
        room.getUnits().add(blocker);
        MatchFlow.march(room);
        check(room.getUnits().size() == 2, "jack blinked over blocker without dying");
        check(!lone.isBlinkReady(), "blink spent after one use");
        check(lone.getX() > blocker.getX(), "jack leaped past enemy");
        check(room.getRemoved().stream().anyMatch(r -> "j1".equals(r.id()) && Removal.BLINK.equals(r.reason())),
                "blink event emitted");
    }

    private static void emptyHandClosesRoundWhileDeckHasCards() {
        RoomState room = room("truce-deck");
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.hand(2).add(CardCatalog.card("yellow", "7"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        room.getDeck().add(CardCatalog.card("blue", "jack"));
        room.setDamage1(5);
        check(MatchFlow.truce(room), "an empty hand closes the round before the deck runs out");
        check(room.getDamage2() == 5, "half of hand; the deck deals nothing");
        check(room.getDamage1() == 5, "the empty hand takes none of it");
        check(room.hand(2).isEmpty(), "the hand is spent");
        check(room.getDeck().isEmpty(), "the shared deck is discarded");
        check(room.isRoundClosed(), "the round is closed");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "fast pace");
        check(room.getTurnDeadlineMs() == 0, "no hourglass");
        room.setTurn(1);
        check(MatchFlow.ROUND_CLOSED.equals(MatchFlow.play(room, 1, "red", "10")), "no plays");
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
        room.hand(1).add(CardCatalog.card("red", "9"));
        room.hand(1).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("blue", "ace"));
        check(MatchFlow.truce(room), "truce");
        check(room.getDamage1() == 104, "half of the two nines in hand");
        check(room.getPhase() == GamePhase.GAMEOVER, "over");
        check("2".equals(room.getWinner()), "the other player wins");
    }

    private static void closedRoundWaitsForUnitsThenKeepsDamage() {
        RoomState room = room("close");
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.hand(2).add(CardCatalog.card("yellow", "7"));
        room.setDamage1(3);
        room.getUnits().add(Circle.between("a", 1, 1, 0, 5, 0));
        MatchFlow.settle(room);
        check(room.getRound() == 1, "units are still walking");
        check(room.getDamage2() == 5, "half damage is already dealt");
        check(room.getDamage1() == 3, "earlier damage stays");
        check(Math.abs(room.getSpeed() - FieldRules.FAST_SPEED) < 1e-9, "pace stays fast");
        room.getUnits().clear();
        MatchFlow.settle(room);
        check(room.getRound() == 2, "new round after the field clears");
        check(room.getDamage1() == 3 && room.getDamage2() == 5, "damage carries");
        check(!room.isRoundClosed(), "the new round is open");
        check(room.getTurn() == 1, "emptier (player 1) opens");
    }

    private static void closedRoundWaitsForPendingGateWaves() {
        RoomState room = room("close-waves");
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        check(MatchFlow.play(room, 1, "yellow", "8") == null, "play eight");
        check(room.getUnits().size() == FieldRules.GATE_COUNT, "first wave");
        check(room.getPendingSpawns().size() == 5, "later waves waiting");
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

    private static void playMarchesThenThinkCrawls() {
        RoomState room = room("pace");
        room.hand(1).add(CardCatalog.card("yellow", "7"));
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.getDeck().add(CardCatalog.card("green", "8"));
        room.getDeck().add(CardCatalog.card("red", "8"));
        room.getDeck().add(CardCatalog.card("blue", "8"));
        check(MatchFlow.play(room, 1, "yellow", "7") == null, "play");
        check(MatchFlow.isMarching(room), "march window open");
        check(room.getTurn() == 1, "saboteur keeps the seat during march");
        check(MatchFlow.draw(room, 1) == null, "draw allowed while marching");
        MatchFlow.march(room);
        check(Math.abs(room.getSpeed() - FieldRules.SPEED) < 1e-9, "march pace");
        check(room.getUnits().get(0).getX() > 0, "units advance during march");

        finishMarch(room);
        check(!MatchFlow.isResolving(room), "resolve done");
        check(room.getTurn() == 1, "saboteur still has the seat");
        long thinkAt = System.currentTimeMillis();
        room.beginTurn(thinkAt);
        double before = room.getUnits().get(0).getX();
        MatchFlow.march(room, thinkAt);
        check(Math.abs(room.getSpeed() - FieldRules.THINK_SPEED) < 1e-9, "think crawl speed");
        // Floor pace still advances — never a hard freeze at 0.
        check(room.getUnits().get(0).getX() > before, "think crawl advances");
    }

    private static void timeoutDrawsAndPasses() {
        RoomState room = room("hourglass");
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
        check(MatchFlow.isMarching(room), "timeout handoff opens march");
    }

    /** Pass / skip also opens a march window so field units keep moving. */
    private static void passOpensMarchWindow() {
        RoomState room = room("pass-march");
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.getUnits().add(Circle.between("u1", 1, 1, 0, 6, 0));
        room.setTurn(1);
        MatchFlow.pass(room);
        check(room.getTurn() == 2, "pass hands seat");
        check(MatchFlow.PASSED.equals(room.getNotice()), "passed notice");
        check(MatchFlow.isMarching(room), "pass opens march");
        double before = room.getUnits().get(0).getX();
        MatchFlow.march(room);
        check(room.getUnits().get(0).getX() > before, "units advance after pass");
    }

    private static void timeoutWithEmptyDeckJustPasses() {
        RoomState room = room("empty-hourglass");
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
        check(room.getUnits().size() == 1, "six releases one unit");
        check(room.getPendingSpawns().isEmpty(), "no extra wave");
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
        room.setDrewThisTurn(true);
        check(MatchFlow.play(room, 1, "blue", "7") == null, "play");
        check(room.getUnits().size() == 1, "seven releases one unit");
        check(room.getPendingSpawns().isEmpty(), "no waiting waves for one unit");
        check(room.getTurn() == 1, "seven is saboteur: opponent skips their turn");
        check(room.hand(2).size() == 3, "opponent took two");
        check("6".equals(room.hand(2).get(1).rank()) && "8".equals(room.hand(2).get(2).rank()), "from the top");
        check(room.getDeck().size() == 1, "two left the deck");
        check(room.hand(1).size() == 1, "the player who played keeps the rest");
        check(MatchFlow.SEVEN.equals(room.getNotice()), "notice");
        check(!room.isDrewThisTurn(), "active player gets a fresh turn and may draw again");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.draw(room, 2)), "opponent is skipped");
        finishMarch(room);
        check(MatchFlow.draw(room, 1) == null, "active player may draw on the extra turn");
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
        check(room.getTurn() == 1, "seven skips opponent");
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
        check(room.getUnits().size() == 3, "three escorts leave in wave 0");
        check(room.getPendingSpawns().size() == 1, "commander waits for wave 1");
        check(room.getTurn() == 1, "turn waits until commander spawns");
        MatchFlow.march(room);
        check(room.getPendingSpawns().isEmpty() && room.getUnits().size() == 4, "commander stepped out");
        finishMarch(room);
        check(room.getTurn() == 2, "turn passes to the opponent once retinue finished spawning");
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
        check(room.getTurn() == 1 && MatchFlow.isSpawning(room), "waiting for commander wave");
        MatchFlow.march(room);
        finishMarch(room);
        check(room.getTurn() == 2, "turn passes once commander spawns");
    }

    private static void kingRallyBuffsExistingSameColorAllies() {
        RoomState room = room("king-rally");
        Circle allyBlue = Circle.between("a-blue", 1, 3, 0, 12, 0, "blue");
        Circle allyRed = Circle.between("a-red", 1, 4, 1, 12, 1, "red");
        Circle enemyBlue = Circle.between("e-blue", 2, 9, -1, 0, -1, "blue");
        room.getUnits().add(allyBlue);
        room.getUnits().add(allyRed);
        room.getUnits().add(enemyBlue);
        room.hand(1).add(CardCatalog.card("blue", "king"));
        room.hand(1).add(CardCatalog.card("blue", "8"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        check(MatchFlow.play(room, 1, "blue", "king") == null, "play blue king");
        near(allyBlue.getPower(), 1.5, 1e-9);
        near(allyRed.getPower(), 1.0, 1e-9);
        near(enemyBlue.getPower(), 1.0, 1e-9);
        Circle kingUnit = room.getUnits().get(room.getUnits().size() - 1);
        near(kingUnit.getPower(), 1.0, 1e-9);

        RoomState greenRoom = room("king-rally-green");
        greenRoom.setDamage1(10);
        Circle greenAlly = Circle.between("g1", 1, 0, 0, 12, 0, "green");
        greenAlly.setX(12);
        greenAlly.beginReturn();
        greenAlly.setX(FieldRules.MIN_X + FieldRules.STEP);
        greenRoom.getUnits().add(greenAlly);
        greenRoom.hand(1).add(CardCatalog.card("green", "king"));
        greenRoom.hand(1).add(CardCatalog.card("green", "8"));
        greenRoom.hand(2).add(CardCatalog.card("red", "9"));
        check(MatchFlow.play(greenRoom, 1, "green", "king") == null, "play green king");
        near(greenAlly.getPower(), 1.5, 1e-9);
        MatchFlow.march(greenRoom);
        near(greenRoom.getDamage1(), 8.5, 1e-9);

        RoomState redRoom = room("king-rally-red");
        Circle redAlly = Circle.between("r1", 1, 3, 0, 12, 0, "red");
        redRoom.getUnits().add(redAlly);
        redRoom.hand(1).add(CardCatalog.card("red", "king"));
        redRoom.hand(1).add(CardCatalog.card("red", "8"));
        redRoom.hand(2).add(CardCatalog.card("green", "9"));
        for (String rank : List.of("6", "7", "8", "9", "10")) {
            redRoom.getDeck().add(CardCatalog.card("yellow", rank));
        }
        check(MatchFlow.play(redRoom, 1, "red", "king") == null, "play red king");
        near(redAlly.getPower(), 1.5, 1e-9);
        check(redRoom.hand(2).size() == 6, "red king still triggers infiltrator +5");
    }

    private static void kingRetinueSpawnsThreeEscortsThenCenterCommander() {
        RoomState blueRoom = room("king-retinue-blue");
        blueRoom.hand(1).add(CardCatalog.card("blue", "king"));
        blueRoom.hand(1).add(CardCatalog.card("blue", "8"));
        blueRoom.hand(2).add(CardCatalog.card("red", "9"));
        check(MatchFlow.play(blueRoom, 1, "blue", "king") == null, "play blue king");
        check(blueRoom.getUnits().size() == 3, "wave 0 spawns 3 escorts");
        check(blueRoom.getPendingSpawns().size() == 1, "wave 1 queues commander");
        for (int i = 0; i < 3; i++) {
            Circle escort = blueRoom.getUnits().get(i);
            check(escort.getHits() == 1, "blue escort 1 HP");
            near(escort.getPower(), 1.0, 1e-9);
            near(escort.getY(), FieldRules.GATE_Y[i], 1e-9);
        }
        MatchFlow.march(blueRoom);
        check(blueRoom.getPendingSpawns().isEmpty(), "commander released");
        check(blueRoom.getUnits().size() == 4, "3 escorts + 1 commander");
        Circle commander = blueRoom.getUnits().get(3);
        check(commander.getHits() == 1, "blue commander keeps color 1 HP");
        near(commander.getPower(), 2.0, 1e-9);
        near(commander.getY(), FieldRules.GATE_Y[1], 1e-9);
        check(commander.getDestY() >= FieldRules.DEST_MIN_Y && commander.getDestY() <= FieldRules.DEST_MAX_Y,
                "commander dest y within [-2.5, 2.5]");
        for (int i = 0; i < 3; i++) {
            Circle escort = blueRoom.getUnits().get(i);
            check(escort.getDestY() >= FieldRules.DEST_MIN_Y && escort.getDestY() <= FieldRules.DEST_MAX_Y,
                    "escort dest y within [-2.5, 2.5]");
            check(Math.abs(escort.getDestY() - commander.getDestY()) <= CardTag.RETINUE_TARGET_SPREAD + 1e-9,
                    "retinue converges on one enemy wall point");
        }
        near(blueRoom.getUnits().get(1).getDestY(), commander.getDestY(), 1e-9);
        finishMarch(blueRoom);
        check(blueRoom.getTurn() == 2, "turn passes after commander spawns");

        RoomState yellowRoom = room("king-retinue-yellow");
        yellowRoom.hand(1).add(CardCatalog.card("yellow", "king"));
        yellowRoom.hand(1).add(CardCatalog.card("yellow", "8"));
        yellowRoom.hand(2).add(CardCatalog.card("red", "9"));
        check(MatchFlow.play(yellowRoom, 1, "yellow", "king") == null, "play yellow king");
        for (Circle escort : yellowRoom.getUnits()) {
            check(escort.getHits() == 2, "yellow escort keeps shielded 2 HP");
            near(escort.getPower(), 0.5, 1e-9);
        }
        MatchFlow.march(yellowRoom);
        Circle yellowCommander = yellowRoom.getUnits().get(3);
        check(yellowCommander.getHits() == 2, "yellow commander keeps shielded 2 HP");
        near(yellowCommander.getPower(), 1.5, 1e-9);
        near(yellowCommander.getY(), FieldRules.GATE_Y[1], 1e-9);

        RoomState sixKing = room("king-retinue-six");
        sixKing.hand(1).add(CardCatalog.card("green", "6"));
        sixKing.hand(1).add(CardCatalog.card("green", "king"));
        sixKing.hand(1).add(CardCatalog.card("red", "9"));
        sixKing.hand(2).add(CardCatalog.card("blue", "9"));
        check(MatchFlow.play(sixKing, 1, "green", "6") == null, "play green six");
        sixKing.getUnits().clear();
        finishMarch(sixKing);
        check(MatchFlow.play(sixKing, 1, "green", "king") == null, "cover six with green king");
        MatchFlow.march(sixKing);
        check(sixKing.getUnits().size() == 4, "all 4 units spawned");
        for (int i = 0; i < 3; i++) {
            check(sixKing.getUnits().get(i).getHits() == 1, "escort 1 HP");
            near(sixKing.getUnits().get(i).getPower(), 1.5, 1e-9);
        }
        check(sixKing.getUnits().get(3).getHits() == 1, "commander 1 HP");
        near(sixKing.getUnits().get(3).getPower(), 2.5, 1e-9);
    }

    private static void aceSkipsOpponent() {
        RoomState room = room("ace-skip");
        room.hand(1).add(CardCatalog.card("red", "ace"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("red", "9"));
        room.getDeck().add(CardCatalog.card("yellow", "6"));
        room.setDrewThisTurn(true);
        check(MatchFlow.play(room, 1, "red", "ace") == null, "play");
        check(room.getUnits().size() == 1, "ace spawns one juggernaut");
        check(room.getPendingSpawns().isEmpty(), "no later waves");
        check(room.getTurn() == 1, "the same player moves again");
        check(!room.isDrewThisTurn(), "a fresh turn may draw again");
        check(MatchFlow.ACE.equals(room.getNotice()), "notice");
        check(room.hand(2).size() == 1, "opponent draws nothing");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.play(room, 2, "red", "9")), "opponent is skipped");
        finishMarch(room);
        check(MatchFlow.play(room, 1, "red", "8") == null, "second move");
        check(room.getTurn() == 1 && MatchFlow.isSpawning(room), "turn stays until red 8 finishes spawning");
        finishMarch(room);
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
        finishMarch(room);
        check(MatchFlow.MUST_PLAY.equals(MatchFlow.draw(room, 1)), "no draw while a cover is in hand");
        check(MatchFlow.ILLEGAL_CARD.equals(MatchFlow.play(room, 1, "red", "8")), "the cover must fit the six");
        check(MatchFlow.play(room, 1, "blue", "9") == null, "cover");
        check(!room.isMustCover(), "covered");
        check(room.getTurn() == 1 && MatchFlow.isSpawning(room), "turn waits for blue 9 waves");
        finishMarch(room);
        check(room.getTurn() == 2, "then the opponent");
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
        finishMarch(room);
        check(MatchFlow.draw(room, 1) == null, "first draw");
        check(MatchFlow.draw(room, 1) == null, "second draw is allowed while covering");
        check(MatchFlow.draw(room, 1) == null, "third draw brings the blue jack");
        check(MatchFlow.MUST_PLAY.equals(MatchFlow.draw(room, 1)), "the jack fits, so it must be played");
        check(room.getDeck().size() == 1, "three cards drawn");
        check(MatchFlow.play(room, 1, "blue", "jack") == null, "cover with the drawn card");
        finishMarch(room);
        check(room.getTurn() == 2 && !room.isMustCover(), "turn passes");
    }

    private static void sixAsLastCardDoesNotCloseTheRound() {
        RoomState room = room("six-last");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        room.getDeck().add(CardCatalog.card("green", "7"));
        room.getDeck().add(CardCatalog.card("blue", "9"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        finishMarch(room);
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
        finishMarch(room);
        MatchFlow.timeout(room);
        check("king".equals(room.topDiscard().rank()), "the drawn king covered the six");
        check(room.hand(1).size() == 1 && "7".equals(room.hand(1).get(0).rank()), "the red seven stays");
        check(room.getDeck().size() == 1, "drew two");
        check(!room.isMustCover(), "six is covered");
        check(room.getTurn() == 1 && MatchFlow.isSpawning(room), "king commander still queued");
        finishMarch(room);
        check(room.getTurn() == 2, "turn passes once king commander spawns");
    }

    private static void sixWithNoCoverAndEmptyDeckPasses() {
        RoomState room = room("six-empty");
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(1).add(CardCatalog.card("red", "8"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        check(MatchFlow.play(room, 1, "blue", "6") == null, "play");
        finishMarch(room);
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
        check(room.getUnits().size() == 1, "queen spawns one unit");
        finishMarch(room);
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
        finishMarch(room);
        check(MatchFlow.play(room, 2, "red", "queen", "blue") == null, "a queen goes on any order");
        check("blue".equals(room.getOrderedColor()), "the new order");
        finishMarch(room);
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
        finishMarch(room);
        check(!room.isMustCover() && room.getTurn() == 2, "covered, turn passes");
        check("green".equals(room.getOrderedColor()), "green ordered");
    }

    private static void queenFinishHealsOwnerWithoutOpponentRebellion() {
        RoomState room = room("queen-finish");
        room.setDamage1(35);
        room.setDamage2(20);
        room.getDiscard().add(CardCatalog.card("blue", "8"));
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(2).add(CardCatalog.card("red", "10"));
        room.hand(2).add(CardCatalog.card("green", "10"));
        check(MatchFlow.play(room, 1, "yellow", "queen") == null, "finishing queen needs no color order");
        check(room.getOrderedColor() == null, "no color ordered when finishing on queen");
        check(room.getUnits().isEmpty(), "finishing queen spawns no unit");
        check(MatchFlow.truce(room), "truce closes round");
        near(room.getDamage1(), 15.0, 1e-9);
        near(room.getDamage2(), 20.0, 1e-9);
        check(room.hand(2).isEmpty(), "opponent hand still cleared");
        check(room.getNextRoundStarter() == 1, "emptier still opens next round");

        RoomState clamped = room("queen-finish-clamp");
        clamped.setDamage1(10);
        clamped.hand(1).add(CardCatalog.card("red", "queen"));
        clamped.hand(2).add(CardCatalog.card("blue", "10"));
        check(MatchFlow.play(clamped, 1, "red", "queen", "green") == null, "extra orderColor ignored");
        check(clamped.getOrderedColor() == null, "order stays null");
        check(MatchFlow.truce(clamped), "truce");
        near(clamped.getDamage1(), 0.0, 1e-9);
        near(clamped.getDamage2(), 0.0, 1e-9);
    }

    private static void queenFinishAfterSixChainHealsTwentyPlusFivePerSix() {
        RoomState room = room("queen-finish-six");
        room.setDamage1(45);
        room.setDamage2(12);
        room.hand(1).add(CardCatalog.card("red", "6"));
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(1).add(CardCatalog.card("green", "queen"));
        room.hand(2).add(CardCatalog.card("yellow", "10"));
        room.hand(2).add(CardCatalog.card("red", "8"));
        check(MatchFlow.play(room, 1, "red", "6") == null, "first six");
        finishMarch(room);
        check(MatchFlow.play(room, 1, "blue", "6") == null, "second six");
        check(room.getSixChain() == 2, "two sixes stacked");
        check(room.getUnits().size() == 2, "two six units on field");
        finishMarch(room);
        check(MatchFlow.play(room, 1, "green", "queen") == null, "finish on queen after two sixes");
        check(room.getUnits().size() == 2, "finishing queen adds no unit");
        check(room.getOrderedColor() == null, "no color order");
        check(MatchFlow.truce(room), "truce");
        near(room.getDamage1(), 15.0, 1e-9);
        near(room.getDamage2(), 12.0, 1e-9);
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

    private static void botHoldsPeacefulTenOverHeavyNine() {
        RoomState room = room("bot-peaceful");
        room.getDiscard().add(CardCatalog.card("blue", "king"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        room.hand(1).add(CardCatalog.card("blue", "10"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "9".equals(pick.rank()), "bot dumps non-peaceful 9 before peaceful 10");
    }

    private static void botCombosRallyKingWhenAlliesOnField() {
        RoomState empty = room("bot-rally-empty");
        empty.getDiscard().add(CardCatalog.card("blue", "8"));
        empty.hand(1).add(CardCatalog.card("blue", "king"));
        empty.hand(1).add(CardCatalog.card("blue", "ace"));
        Card emptyPick = MatchFlow.randomLegal(empty, 1);
        check(emptyPick != null && "ace".equals(emptyPick.rank()), "without allies on field, ace before king");

        RoomState active = room("bot-rally-active");
        active.getDiscard().add(CardCatalog.card("blue", "8"));
        active.getUnits().add(Circle.between("b1", 1, 2, -2, 12, -1, "blue"));
        active.getUnits().add(Circle.between("b2", 1, 2, 0, 12, 0, "blue"));
        active.getUnits().add(Circle.between("b3", 1, 2, 2, 12, 1, "blue"));
        active.hand(1).add(CardCatalog.card("blue", "king"));
        active.hand(1).add(CardCatalog.card("blue", "ace"));
        Card activePick = MatchFlow.randomLegal(active, 1);
        check(activePick != null && "king".equals(activePick.rank()), "with >=3 allied blue units, rally king first");
    }

    private static void botCoversSixWithHighUnitWave() {
        RoomState room = room("bot-six-cover");
        room.getDiscard().add(CardCatalog.card("red", "6"));
        room.setMustCover(true);
        room.setSixChain(1);
        room.hand(1).add(CardCatalog.card("red", "7"));
        room.hand(1).add(CardCatalog.card("red", "10"));
        room.hand(1).add(CardCatalog.card("red", "jack"));
        Card pick = MatchFlow.randomLegal(room, 1);
        check(pick != null && "10".equals(pick.rank()), "covers six with big wave to multiply +0.5 power");
    }

    private static void botAvoidsWastingSaintAtZeroDamage() {
        RoomState healthy = room("bot-saint-healthy");
        healthy.setDamage1(0);
        healthy.getDiscard().add(CardCatalog.card("yellow", "8"));
        healthy.hand(1).add(CardCatalog.card("yellow", "queen"));
        healthy.hand(1).add(CardCatalog.card("yellow", "10"));
        healthy.hand(2).add(CardCatalog.card("red", "10"));
        healthy.hand(2).add(CardCatalog.card("blue", "8"));
        Card healthyPick = MatchFlow.randomLegal(healthy, 1);
        check(healthyPick != null && "queen".equals(healthyPick.rank()),
                "at 0 damage with opponent holding cards, play queen first to finish on 10 for rebellion");

        RoomState hurt = room("bot-saint-hurt");
        hurt.setDamage1(30);
        hurt.getDiscard().add(CardCatalog.card("yellow", "8"));
        hurt.hand(1).add(CardCatalog.card("yellow", "queen"));
        hurt.hand(1).add(CardCatalog.card("yellow", "10"));
        hurt.hand(2).add(CardCatalog.card("red", "10"));
        hurt.hand(2).add(CardCatalog.card("blue", "8"));
        Card hurtPick = MatchFlow.randomLegal(hurt, 1);
        check(hurtPick != null && "10".equals(hurtPick.rank()),
                "when damaged, save saint queen for last card heal");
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

    private static void queenOrdersGreenWhenDamagedHigh() {
        RoomState room = room("queen-medic");
        room.setDamage1(75);
        room.hand(1).add(CardCatalog.card("yellow", "queen"));
        room.hand(1).add(CardCatalog.card("green", "8"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        room.hand(1).add(CardCatalog.card("blue", "10"));
        check("green".equals(MatchFlow.favoriteColor(room, 1, room.hand(1).get(0))),
                "orders green medic at high damage");
    }

    private static void gatesSpawnFirstWaveAndQueueRest() {
        RoomState room = room("gates");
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
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        check(MatchFlow.play(room, 1, "yellow", "8") == null, "play");
        check(room.getPendingSpawns().size() == 5, "queued");
        MatchFlow.march(room);
        check(room.getPendingSpawns().size() == 2, "second wave released");
        MatchFlow.march(room);
        check(room.getPendingSpawns().isEmpty(), "third wave released");
        check(room.getUnits().size() == 8, "all eight on the field");
    }

    private static void cannotPlayOrDrawWhilePreviousCardIsSpawning() {
        RoomState room = room("spawn-lock");
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        room.hand(1).add(CardCatalog.card("blue", "9"));
        room.hand(2).add(CardCatalog.card("yellow", "10"));
        room.hand(2).add(CardCatalog.card("green", "9"));
        room.getDeck().add(CardCatalog.card("red", "6"));
        check(MatchFlow.play(room, 1, "yellow", "8") == null, "play yellow eight");
        check(room.getTurn() == 1, "turn stays with player 1 while waves are spawning");
        check(MatchFlow.isSpawning(room), "waves still queued");
        RoomMessage p1WhileSpawning = RoomMessage.state(room, 1);
        RoomMessage p2WhileSpawning = RoomMessage.state(room, 2);
        check(p1WhileSpawning.isSpawning() && p1WhileSpawning.isYourTurn() && !p1WhileSpawning.isCanPlay(),
                "player 1 sees spawning and cannot play");
        check(p2WhileSpawning.isSpawning() && !p2WhileSpawning.isYourTurn() && !p2WhileSpawning.isCanPlay(),
                "player 2 does not have the turn yet while spawning");
        check(MatchFlow.SPAWNING.equals(MatchFlow.play(room, 1, "blue", "9")), "player 1 blocked while spawning");
        check(MatchFlow.SPAWNING.equals(MatchFlow.draw(room, 1)), "player 1 draw blocked while spawning");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.play(room, 2, "yellow", "10")),
                "player 2 does not have turn yet");
        check(MatchFlow.NOT_YOUR_TURN.equals(MatchFlow.draw(room, 2)), "player 2 draw rejected");
        MatchFlow.timeout(room);
        check(room.getTurn() == 1 && room.hand(1).size() == 1, "timeout ignored while spawning");
        MatchFlow.march(room);
        check(MatchFlow.isSpawning(room) && room.getTurn() == 1, "still spawning after wave 2, turn not passed yet");
        MatchFlow.march(room);
        check(!MatchFlow.isSpawning(room), "spawning cleared on final wave");
        check(MatchFlow.isMarching(room), "march continues after spawn");
        check(room.getTurn() == 2, "turn passes once spawn finishes (march still running)");
        RoomMessage ready = RoomMessage.state(room, 2);
        check(!ready.isSpawning() && ready.isMarching() && ready.isYourTurn() && ready.isCanPlay(),
                "player 2 may play during concurrent march");
        check(MatchFlow.play(room, 2, "yellow", "10") == null, "play succeeds during march");
        check(MatchFlow.isSpawning(room) && room.getTurn() == 2, "turn stays with player 2 while ten spawns");

        RoomState extraTurn = room("spawn-lock-seven-king");
        extraTurn.hand(1).add(CardCatalog.card("blue", "7"));
        extraTurn.hand(1).add(CardCatalog.card("blue", "king"));
        extraTurn.hand(1).add(CardCatalog.card("red", "9"));
        extraTurn.hand(2).add(CardCatalog.card("green", "9"));
        check(MatchFlow.play(extraTurn, 1, "blue", "7") == null, "play blue seven");
        check(extraTurn.getTurn() == 1 && !MatchFlow.isSpawning(extraTurn),
                "seven spawns 1 unit immediately and keeps turn");
        check(extraTurn.getUnits().size() == 1, "one blue unit on field");
        finishMarch(extraTurn);
        check(MatchFlow.play(extraTurn, 1, "blue", "king") == null, "blue king plays on extra turn");
        check(extraTurn.getTurn() == 1 && MatchFlow.isSpawning(extraTurn), "waiting for commander wave");
        finishMarch(extraTurn);
        check(extraTurn.getTurn() == 2, "turn passes once commander spawns");
        near(extraTurn.getUnits().get(0).getPower(), 1.5, 1e-9);
    }

    /**
     * Pending seat unlocks when spawn waves finish — even while the march countdown still runs.
     */
    private static void pendingTurnAppliesWhenMarchAlreadyExpired() {
        RoomState room = room("pending-spawn-unlock");
        room.hand(1).add(CardCatalog.card("yellow", "8"));
        room.hand(1).add(CardCatalog.card("blue", "6"));
        room.hand(2).add(CardCatalog.card("red", "9"));
        check(MatchFlow.play(room, 1, "yellow", "8") == null, "play yellow eight");
        check(room.getPendingNextTurn() == 2, "player 2 seat pending");
        int guard = 0;
        while (MatchFlow.isSpawning(room) && guard++ < 200) {
            MatchFlow.march(room);
        }
        check(!MatchFlow.isSpawning(room), "waves done");
        check(room.getPendingNextTurn() == 0, "pending consumed on spawn unlock");
        check(room.getTurn() == 2, "turn is player 2 during march");
        check(MatchFlow.isMarching(room), "march still open");
    }

    /** Drain spawn waves, end the march window (incl. decelerate), and apply a pending turn handoff. */
    private static void finishMarch(RoomState room) {
        int guard = 0;
        while (MatchFlow.isSpawning(room) && guard++ < 200) {
            MatchFlow.march(room);
        }
        long now = System.currentTimeMillis();
        room.setMarchUntilMs(0);
        // One tick starts the decelerate ramp; a second at DECEL_MS lands on think freeze.
        MatchFlow.march(room, now);
        MatchFlow.march(room, now + FieldRules.DECEL_MS);
    }

    private static RoomState room(String id) {
        return new RoomState("room-" + id, List.of(
                new PlayerInfo("p1", "ada", 1),
                new PlayerInfo("p2", "bob", 2)));
    }

    /** Open a march window so unit-only tests move at field speed. */
    private static void openMarch(RoomState room) {
        MatchFlow.startMarch(room, System.currentTimeMillis());
    }

    private static boolean isGateY(double y) {
        for (double gate : FieldRules.GATE_Y) {
            if (Math.abs(gate - y) < 1e-9) {
                return true;
            }
        }
        return false;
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
