package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The 36-card deck. Keep the colors, ranks, hand size, losing damage, and turn clock
 * equal to {@code shared/cards.json}.
 */
public final class CardCatalog {

    public static final int HAND_SIZE = 4;
    public static final int LOSING_DAMAGE = 101;
    public static final int TURN_SECONDS = 20;
    public static final long TURN_MS = TURN_SECONDS * 1000L;
    /** Opening of a turn, during which units move at {@link com.gridtactics.server.sim.FieldRules#SLOW_SPEED}. */
    public static final long SLOW_MS = 10_000L;
    public static final int BOT_MIN_MS = 3000;
    public static final int BOT_MAX_MS = 7000;

    /** A seven makes the opponent take this many cards from the shared deck. */
    public static final String DRAW_RANK = "7";
    public static final int OPPONENT_DRAWS = 2;
    /** The red king makes the opponent take this many cards. Other kings do nothing. */
    public static final String RED_KING_COLOR = "red";
    public static final String RED_KING_RANK = "king";
    public static final int RED_KING_DRAWS = 5;
    /** A six keeps the turn: the player must cover it with another card. */
    public static final String COVER_RANK = "6";
    /** A queen orders the color of the next card. */
    public static final String ORDER_RANK = "queen";
    /** An ace makes the opponent skip their next turn. */
    public static final String SKIP_RANK = "ace";

    public static final List<String> COLORS = List.of("yellow", "green", "blue", "red");

    private static final Map<String, Integer> UNITS = Map.of(
            "6", 6,
            "7", 7,
            "8", 8,
            "9", 9,
            "10", 10,
            "jack", 2,
            "queen", 3,
            "king", 4,
            "ace", 11);

    private static final Set<String> COLOR_SET = Set.copyOf(COLORS);

    private CardCatalog() {
    }

    public static List<Card> deck() {
        List<Card> cards = new ArrayList<>();
        for (String color : COLORS) {
            for (String rank : UNITS.keySet()) {
                cards.add(new Card(color, rank, UNITS.get(rank)));
            }
        }
        return cards;
    }

    /** Null when the color or rank is not in the deck. */
    public static Card card(String color, String rank) {
        if (color == null || rank == null) {
            return null;
        }
        String normalizedColor = color.trim().toLowerCase();
        String normalizedRank = rank.trim().toLowerCase();
        Integer units = UNITS.get(normalizedRank);
        if (units == null || !COLOR_SET.contains(normalizedColor)) {
            return null;
        }
        return new Card(normalizedColor, normalizedRank, units);
    }

    public static boolean isRedKing(Card card) {
        return RED_KING_COLOR.equals(card.color()) && RED_KING_RANK.equals(card.rank());
    }

    /** How many cards the opponent takes when this card is played. Zero for most cards. */
    public static int opponentDraws(Card card) {
        if (isRedKing(card)) {
            return RED_KING_DRAWS;
        }
        if (DRAW_RANK.equals(card.rank())) {
            return OPPONENT_DRAWS;
        }
        return 0;
    }

    public static int units(String rank) {
        Integer count = UNITS.get(rank);
        return count == null ? -1 : count;
    }
}
