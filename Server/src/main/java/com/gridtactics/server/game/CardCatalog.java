package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The 36-card deck. Keep the colors, ranks, hand size, losing damage, and turn clock
 * equal to {@code shared/cards.json}. Rank flags and {@code cardEffects} are mirrored
 * here. Callers ask about a played card; they do not compare rank names.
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
    public static final int OPPONENT_DRAWS = 2;
    /** The red king, the only {@code cardEffects} entry, makes the opponent take this many cards. */
    public static final String RED_KING_COLOR = "red";
    public static final String RED_KING_RANK = "king";
    public static final int RED_KING_DRAWS = 5;

    public static final List<String> COLORS = List.of("yellow", "green", "blue", "red");

    /**
     * One row of {@code ranks} in {@code shared/cards.json}.
     * {@code opponentDraws} is 0 when that rank does not make the opponent draw.
     */
    private record RankSpec(
            String id,
            int units,
            boolean mustCover,
            int opponentDraws,
            boolean ordersColor,
            boolean skipsOpponent) {
    }

    /** One row of {@code cardEffects} in {@code shared/cards.json}. */
    private record CardEffect(String color, String rank, int opponentDraws) {
    }

    private static final List<RankSpec> RANKS = List.of(
            new RankSpec("6", 6, true, 0, false, false),
            new RankSpec("7", 7, false, OPPONENT_DRAWS, false, false),
            new RankSpec("8", 8, false, 0, false, false),
            new RankSpec("9", 9, false, 0, false, false),
            new RankSpec("10", 10, false, 0, false, false),
            new RankSpec("jack", 2, false, 0, false, false),
            new RankSpec("queen", 3, false, 0, true, false),
            new RankSpec("king", 4, false, 0, false, false),
            new RankSpec("ace", 11, false, 0, false, true));

    private static final List<CardEffect> CARD_EFFECTS = List.of(
            new CardEffect(RED_KING_COLOR, RED_KING_RANK, RED_KING_DRAWS));

    private static final Set<String> COLOR_SET = Set.copyOf(COLORS);

    private CardCatalog() {
    }

    public static List<Card> deck() {
        List<Card> cards = new ArrayList<>();
        for (String color : COLORS) {
            for (RankSpec spec : RANKS) {
                cards.add(new Card(color, spec.id(), spec.units()));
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
        RankSpec spec = rankSpec(normalizedRank);
        if (spec == null || !COLOR_SET.contains(normalizedColor)) {
            return null;
        }
        return new Card(normalizedColor, normalizedRank, spec.units());
    }

    /** The played card keeps the turn and must be covered. */
    public static boolean mustCover(Card card) {
        RankSpec spec = specOf(card);
        return spec != null && spec.mustCover();
    }

    /** The played card makes the opponent skip their next turn. */
    public static boolean skipsOpponent(Card card) {
        RankSpec spec = specOf(card);
        return spec != null && spec.skipsOpponent();
    }

    /** The played card orders the color of the next card. */
    public static boolean ordersColor(Card card) {
        RankSpec spec = specOf(card);
        return spec != null && spec.ordersColor();
    }

    /** How many cards the opponent takes when this card is played. Zero for most cards. */
    public static int opponentDraws(Card card) {
        if (card == null) {
            return 0;
        }
        for (CardEffect effect : CARD_EFFECTS) {
            if (effect.color().equals(card.color()) && effect.rank().equals(card.rank())) {
                return effect.opponentDraws();
            }
        }
        RankSpec spec = specOf(card);
        return spec == null ? 0 : spec.opponentDraws();
    }

    /** True when {@code cardEffects} names this exact color and rank. The red king is the only entry. */
    public static boolean hasCardEffect(Card card) {
        if (card == null) {
            return false;
        }
        for (CardEffect effect : CARD_EFFECTS) {
            if (effect.color().equals(card.color()) && effect.rank().equals(card.rank())) {
                return true;
            }
        }
        return false;
    }

    public static int units(String rank) {
        RankSpec spec = rankSpec(rank);
        return spec == null ? -1 : spec.units();
    }

    private static RankSpec specOf(Card card) {
        return card == null ? null : rankSpec(card.rank());
    }

    private static RankSpec rankSpec(String rank) {
        if (rank == null) {
            return null;
        }
        for (RankSpec spec : RANKS) {
            if (spec.id().equals(rank)) {
                return spec;
            }
        }
        return null;
    }
}
