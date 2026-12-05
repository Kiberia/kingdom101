package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.GamePhase;
import com.gridtactics.server.model.Removal;
import com.gridtactics.server.model.RoomState;
import com.gridtactics.server.sim.ColorEffects;
import com.gridtactics.server.sim.FieldRules;
import com.gridtactics.server.sim.MotionStep;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Two-player 101. A play must name a card in the player's hand.
 * A seven makes the opponent take two cards from the shared deck, the red king five.
 * An ace skips the opponent's turn. A six must be covered. A queen orders the next color.
 * The deck is one shared pile. Its cards are drawn into a hand, never played from it.
 * Playing a card releases that many units. They walk on their own from then on.
 * A player with no legal card and an empty shared deck passes the turn. That does not move anyone.
 */
public final class MatchFlow {

    public static final String PLAYED = "played";
    public static final String QUEEN = "queen";
    public static final String SIX = "six";
    public static final String SEVEN = "seven";
    public static final String RED_KING = "red_king";
    public static final String ACE = "ace";
    public static final String DREW = "drew";
    public static final String PASSED = "passed";
    public static final String TIMEOUT = "timeout";
    public static final String TRUCE = "truce";
    public static final String RUSH = "rush";
    public static final String ROUND = "round";

    public static final String NOT_YOUR_TURN = "not_your_turn";
    public static final String UNKNOWN_CARD = "unknown_card";
    public static final String MISSING_CARD = "missing_card";
    public static final String ILLEGAL_CARD = "illegal_card";
    public static final String EMPTY_DECK = "empty_deck";
    public static final String ALREADY_DREW = "already_drew";
    public static final String MUST_PLAY = "must_play";
    public static final String CHOOSE_COLOR = "choose_color";
    public static final String ROUND_CLOSED = "round_closed";
    public static final String MATCH_OVER = "match_over";

    private MatchFlow() {
    }

    public static void deal(RoomState room) {
        room.setDamage1(0);
        room.setDamage2(0);
        room.setRound(1);
        room.setNextRoundStarter(1);
        redeal(room);
        room.setRemoved(List.of());
        room.setNotice("");
    }

    /**
     * Shuffle a fresh 36-card deck, deal {@link CardCatalog#HAND_SIZE} to each hand,
     * and leave the rest in the shared deck. Damage is kept, and so is {@code removed}:
     * the last units of the old round may have left the field on this very tick.
     * The player who won the previous round opens; player 1 opens the first round.
     */
    public static void nextRound(RoomState room) {
        room.setRound(room.getRound() + 1);
        redeal(room);
        room.setNotice(ROUND);
    }

    private static void redeal(RoomState room) {
        room.hand(1).clear();
        room.hand(2).clear();
        room.getDeck().clear();
        room.getDiscard().clear();
        room.getUnits().clear();
        room.getPendingSpawns().clear();
        int starter = room.getNextRoundStarter();
        if (starter != 1 && starter != 2) {
            starter = 1;
        }
        room.setTurn(starter);
        room.setRoundStarter(starter);
        room.setDamage1AtRoundStart(room.getDamage1());
        room.setDamage2AtRoundStart(room.getDamage2());
        room.setRoundClosed(false);
        room.setMustCover(false);
        room.setOrderedColor(null);
        room.setBaseSpeed(FieldRules.SPEED);
        room.beginTurn(System.currentTimeMillis());
        room.setTurnDeadlineMs(0);

        List<Card> cards = CardCatalog.deck();
        Collections.shuffle(cards, room.getRandom());
        room.getDeck().addAll(cards);
        for (int i = 0; i < CardCatalog.HAND_SIZE; i++) {
            room.hand(1).add(room.getDeck().remove(0));
            room.hand(2).add(room.getDeck().remove(0));
        }
    }

    public static boolean canPlay(RoomState room, int player) {
        return room.getPhase() == GamePhase.BATTLE && firstLegal(room, player) != null;
    }

    /** The first card this player may play. Only the hand counts. */
    public static Card firstLegal(RoomState room, int player) {
        for (Card card : room.hand(player)) {
            if (fits(room, card)) {
                return card;
            }
        }
        return null;
    }

    /**
     * One legal card for the bot / auto-play. Prefers seven and the red king, then ace, then six
     * (only if it can be covered, or a six is the only legal play), then other ranks; queen last.
     * Among several sixes, the color held most in hand is saved for last. Null when none legal.
     */
    public static Card randomLegal(RoomState room, int player) {
        List<Card> legal = new ArrayList<>();
        for (Card card : room.hand(player)) {
            if (fits(room, card)) {
                legal.add(card);
            }
        }
        if (legal.isEmpty()) {
            return null;
        }
        List<Card> candidates = new ArrayList<>();
        for (Card card : legal) {
            if (CardCatalog.mustCover(card) && !canCoverSix(room, player, card)) {
                continue;
            }
            candidates.add(card);
        }
        if (candidates.isEmpty()) {
            candidates.addAll(legal);
        }
        int best = Integer.MAX_VALUE;
        List<Card> tier = new ArrayList<>();
        for (Card card : candidates) {
            int priority = botPriority(card);
            if (priority < best) {
                best = priority;
                tier.clear();
                tier.add(card);
            } else if (priority == best) {
                tier.add(card);
            }
        }
        if (best == 2) {
            return rarestColorSix(room, player, tier);
        }
        return tier.get(room.getRandom().nextInt(tier.size()));
    }

    /**
     * Bot play order (lower is sooner): seven / red king → ace → six → other → queen.
     */
    static int botPriority(Card card) {
        if (CardCatalog.opponentDraws(card) > 0) {
            return 0;
        }
        if (CardCatalog.skipsOpponent(card)) {
            return 1;
        }
        if (CardCatalog.mustCover(card)) {
            return 2;
        }
        if (CardCatalog.ordersColor(card)) {
            return 4;
        }
        return 3;
    }

    /** Another six or a same-color card remains after this six would leave the hand. */
    static boolean canCoverSix(RoomState room, int player, Card six) {
        for (Card card : room.hand(player)) {
            if (card == six) {
                continue;
            }
            if ("6".equals(card.rank()) || card.color().equals(six.color())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Among already-legal coverable sixes, play the color held least first so the majority
     * color is saved for later (only when that later six is itself a legal play).
     */
    private static Card rarestColorSix(RoomState room, int player, List<Card> sixes) {
        int bestCount = Integer.MAX_VALUE;
        List<Card> rarest = new ArrayList<>();
        for (Card six : sixes) {
            int count = 0;
            for (Card card : room.hand(player)) {
                if (six.color().equals(card.color())) {
                    count++;
                }
            }
            if (count < bestCount) {
                bestCount = count;
                rarest.clear();
                rarest.add(six);
            } else if (count == bestCount) {
                rarest.add(six);
            }
        }
        return rarest.get(room.getRandom().nextInt(rarest.size()));
    }

    /**
     * Color a queen orders for the bot: red if the hand holds the red king; else a seven's color;
     * else an ace's color; else the color held most (ties go to catalog order).
     */
    public static String favoriteColor(RoomState room, int player, Card played) {
        String fromKing = null;
        String fromSeven = null;
        String fromAce = null;
        for (Card card : room.hand(player)) {
            if (card == played) {
                continue;
            }
            if (fromKing == null && CardCatalog.hasCardEffect(card)) {
                fromKing = card.color();
            } else if (fromSeven == null && "7".equals(card.rank())) {
                fromSeven = card.color();
            } else if (fromAce == null && CardCatalog.skipsOpponent(card)) {
                fromAce = card.color();
            }
        }
        if (fromKing != null) {
            return fromKing;
        }
        if (fromSeven != null) {
            return fromSeven;
        }
        if (fromAce != null) {
            return fromAce;
        }
        String best = played.color();
        int bestCount = -1;
        for (String color : CardCatalog.COLORS) {
            int count = 0;
            for (Card card : room.hand(player)) {
                if (card != played && color.equals(card.color())) {
                    count++;
                }
            }
            if (count > bestCount) {
                best = color;
                bestCount = count;
            }
        }
        return best;
    }

    /** Plays one card for a player who does not choose by hand: the bot, or a burnt-out candle. */
    public static String autoPlay(RoomState room, int player, Card card) {
        String order = CardCatalog.ordersColor(card) ? favoriteColor(room, player, card) : null;
        return play(room, player, card.color(), card.rank(), order);
    }

    /**
     * @return an error code, or null when the card was played
     */
    public static String play(RoomState room, int player, String color, String rank) {
        return play(room, player, color, rank, null);
    }

    /**
     * @param orderColor the color a queen orders. Ignored for other cards.
     * @return an error code, or null when the card was played
     */
    public static String play(RoomState room, int player, String color, String rank, String orderColor) {
        String blocked = turnCheck(room, player);
        if (blocked != null) {
            return blocked;
        }
        Card named = CardCatalog.card(color, rank);
        if (named == null) {
            return UNKNOWN_CARD;
        }
        List<Card> hand = room.hand(player);
        int handIndex = indexOf(hand, named);
        if (handIndex < 0) {
            return MISSING_CARD;
        }
        Card taken = hand.get(handIndex);
        if (!fits(room, taken)) {
            return ILLEGAL_CARD;
        }
        boolean orders = CardCatalog.ordersColor(taken);
        String order = orderColor == null ? "" : orderColor.trim().toLowerCase();
        if (orders && !CardCatalog.COLORS.contains(order)) {
            return CHOOSE_COLOR;
        }
        room.setOrderedColor(orders ? order : null);
        hand.remove(handIndex);
        room.getDiscard().add(taken);
        List<Circle> spawned = UnitSpawner.spawn(
                room,
                player,
                taken.units(),
                taken.color(),
                who -> "p" + who + "-" + room.nextUnitSerial());
        room.getUnits().addAll(spawned);
        room.setRemoved(new ArrayList<>(MotionStep.resolveOverlaps(room.getUnits())));
        int opponent = player == 1 ? 2 : 1;
        int draws = CardCatalog.opponentDraws(taken);
        if (CardCatalog.mustCover(taken)) {
            room.setNotice(SIX);
            giveTurn(room, player);
            room.setMustCover(true);
        } else if (CardCatalog.skipsOpponent(taken)) {
            room.setNotice(ACE);
            giveTurn(room, player);
        } else if (draws > 0) {
            room.setNotice(CardCatalog.hasCardEffect(taken) ? RED_KING : SEVEN);
            giveTurn(room, opponent);
            List<Card> deck = room.getDeck();
            for (int i = 0; i < draws && !deck.isEmpty(); i++) {
                room.hand(opponent).add(deck.remove(0));
            }
        } else {
            room.setNotice(orders ? QUEEN : PLAYED);
            giveTurn(room, opponent);
        }
        return null;
    }

    /**
     * @return an error code, or null when a card moved from the deck into the hand
     */
    public static String draw(RoomState room, int player) {
        String blocked = turnCheck(room, player);
        if (blocked != null) {
            return blocked;
        }
        List<Card> deck = room.getDeck();
        if (room.isMustCover()) {
            if (canPlay(room, player)) {
                return MUST_PLAY;
            }
        } else if (room.isDrewThisTurn()) {
            return ALREADY_DREW;
        }
        if (deck.isEmpty()) {
            return EMPTY_DECK;
        }
        room.hand(player).add(deck.remove(0));
        room.setDrewThisTurn(true);
        room.setRemoved(List.of());
        room.setNotice(DREW);
        return null;
    }

    /**
     * One tick of the field. Distance is half a second of the current pace.
     * One {@link com.gridtactics.server.sim.FieldRules#STEP} every tick is 0.1 per second.
     * A unit that reaches the far wall deals color-based wall damage (yellow half; green none).
     * Green {@link Removal#TURN}s at the enemy wall with no heal, runs home, then on home
     * {@link Removal#EXIT} heals its owner by {@link ColorEffects#GREEN_HEAL}.
     */
    public static void march(RoomState room) {
        march(room, System.currentTimeMillis());
    }

    /** Same as {@link #march(RoomState)} with a clock (live wall time or a sim clock). */
    public static void march(RoomState room, long now) {
        room.refreshPace(now);
        double stepPerSecond = FieldRules.STEP / (FieldRules.STEP_MS / 1000.0);
        double steps = room.getSpeed() / stepPerSecond;
        List<Removal> removed = new ArrayList<>(MotionStep.advance(room.getUnits(), steps));
        for (Removal removal : removed) {
            if (Removal.EXIT.equals(removal.reason())) {
                applyExit(room, removal);
            }
        }
        room.setStep(room.getStep() + 1);
        if (!UnitSpawner.releaseDue(room).isEmpty()) {
            removed.addAll(MotionStep.resolveOverlaps(room.getUnits()));
        }
        if (room.getDamage1() >= CardCatalog.LOSING_DAMAGE) {
            finish(room, "2");
        } else if (room.getDamage2() >= CardCatalog.LOSING_DAMAGE) {
            finish(room, "1");
        }
        room.setRemoved(removed);
    }

    private static void applyExit(RoomState room, Removal removal) {
        if (ColorEffects.isGreen(removal.color())) {
            room.addDamage(removal.player(), -ColorEffects.GREEN_HEAL);
            return;
        }
        int wallOwner = removal.player() == 1 ? 2 : 1;
        room.addDamage(wallOwner, ColorEffects.exitWallDamage(removal.color()));
    }

    /**
     * The candle burned out. The player takes the top card of the shared deck, if any,
     * and the turn passes. Nothing is spawned and units are not moved.
     */
    public static void timeout(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        int player = room.getTurn();
        if (room.isMustCover()) {
            drawUntilPlayable(room, player);
            Card cover = randomLegal(room, player);
            if (cover != null) {
                autoPlay(room, player, cover);
            } else {
                pass(room);
            }
            return;
        }
        List<Card> deck = room.getDeck();
        if (!deck.isEmpty() && !room.isDrewThisTurn()) {
            room.hand(player).add(deck.remove(0));
        }
        room.setRemoved(List.of());
        room.setNotice(TIMEOUT);
        giveTurn(room, player == 1 ? 2 : 1);
    }

    /** Hands the turn over. Units already on the field keep the pace they had. */
    public static void pass(RoomState room) {
        room.setRemoved(List.of());
        room.setNotice(PASSED);
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        giveTurn(room, room.getTurn() == 1 ? 2 : 1);
    }

    /**
     * While covering a six: take cards from the shared deck one by one until one fits
     * or the deck is empty. Nothing is drawn when the hand already has a legal card.
     */
    public static void drawUntilPlayable(RoomState room, int player) {
        while (room.isMustCover() && firstLegal(room, player) == null) {
            if (draw(room, player) != null) {
                return;
            }
        }
    }

    private static void giveTurn(RoomState room, int player) {
        room.setTurn(player);
        room.setDrewThisTurn(false);
        room.setMustCover(false);
    }

    public static void finish(RoomState room, String winner) {
        room.setWinner(winner);
        room.setPhase(GamePhase.GAMEOVER);
    }

    /**
     * One hand is empty while the other still holds cards, whatever is left in the shared deck.
     * The round closes: the cards left in the other hand deal half of their possible damage
     * (the sum of units, halved) to the player who held them. The shared deck is discarded
     * without damage. Units run at the fast pace, and nobody plays again until the field is clear.
     *
     * @return true when the round was closed
     */
    public static boolean truce(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
            return false;
        }
        if (room.isMustCover() && !room.getDeck().isEmpty()) {
            return false;
        }
        boolean empty1 = room.hand(1).isEmpty();
        boolean empty2 = room.hand(2).isEmpty();
        if (empty1 == empty2) {
            return false;
        }
        int emptier = empty1 ? 1 : 2;
        int holder = emptier == 1 ? 2 : 1;
        int possible = 0;
        for (Card card : room.hand(holder)) {
            possible += card.units();
        }
        room.hand(holder).clear();
        room.getDeck().clear();
        room.addDamage(holder, possible / 2);
        room.setNextRoundStarter(emptier);
        room.setRoundClosed(true);
        room.setBaseSpeed(FieldRules.FAST_SPEED);
        room.refreshPace(System.currentTimeMillis());
        room.setTurnDeadlineMs(0);
        room.setNotice(TRUCE);
        double taken = holder == 1 ? room.getDamage1() : room.getDamage2();
        if (taken >= CardCatalog.LOSING_DAMAGE) {
            finish(room, holder == 1 ? "2" : "1");
        }
        return true;
    }

    /**
     * When the deck is empty and neither hand has a legal card, units rush the walls.
     * Once the field is clear, a new round is dealt and the damage carries over.
     */
    public static void settle(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        boolean folded = truce(room);
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        if (!room.getDeck().isEmpty() || canPlay(room, 1) || canPlay(room, 2)) {
            return;
        }
        if (!room.getUnits().isEmpty()) {
            if (!room.isRoundClosed()) {
                room.setBaseSpeed(FieldRules.FAST_SPEED);
                room.refreshPace(System.currentTimeMillis());
                if (!TRUCE.equals(room.getNotice())) {
                    room.setNotice(RUSH);
                }
            }
            return;
        }
        if (folded) {
            return;
        }
        if (!room.isRoundClosed()) {
            noteRushRoundWinner(room);
        }
        nextRound(room);
    }

    /**
     * No truce: the side that took less damage this round opens the next.
     * Equal damage keeps the same opener.
     */
    private static void noteRushRoundWinner(RoomState room) {
        double gained1 = room.getDamage1() - room.getDamage1AtRoundStart();
        double gained2 = room.getDamage2() - room.getDamage2AtRoundStart();
        if (gained1 < gained2 - 1e-9) {
            room.setNextRoundStarter(1);
        } else if (gained2 < gained1 - 1e-9) {
            room.setNextRoundStarter(2);
        } else {
            room.setNextRoundStarter(room.getRoundStarter());
        }
    }

    /**
     * Neither player can play from hand, the deck is empty, and nobody is left on the field.
     * The side that took more damage loses. Equal damage is a draw.
     * Returns null while units are still walking or somebody can still draw or play.
     */
    public static String stalledWinner(RoomState room) {
        if (!room.getUnits().isEmpty() || canPlay(room, 1) || canPlay(room, 2)) {
            return null;
        }
        if (!room.getDeck().isEmpty()) {
            return null;
        }
        return winnerByDamage(room);
    }

    public static String winnerByDamage(RoomState room) {
        if (room.getDamage1() > room.getDamage2()) {
            return "2";
        }
        if (room.getDamage2() > room.getDamage1()) {
            return "1";
        }
        return "draw";
    }

    private static String turnCheck(RoomState room, int player) {
        if (room.getPhase() != GamePhase.BATTLE) {
            return MATCH_OVER;
        }
        if (room.isRoundClosed()) {
            return ROUND_CLOSED;
        }
        if (room.getTurn() != player) {
            return NOT_YOUR_TURN;
        }
        return null;
    }

    /**
     * A queen goes on anything. Other cards match the top discard's rank, or its color.
     * After a queen the ordered color replaces the queen's own.
     */
    private static boolean fits(RoomState room, Card card) {
        Card top = room.topDiscard();
        if (top == null || CardCatalog.ordersColor(card)) {
            return true;
        }
        String color = room.getOrderedColor() != null ? room.getOrderedColor() : top.color();
        return card.color().equals(color) || card.rank().equals(top.rank());
    }

    private static int indexOf(List<Card> cards, Card named) {
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            if (card.color().equals(named.color()) && card.rank().equals(named.rank())) {
                return i;
            }
        }
        return -1;
    }
}
