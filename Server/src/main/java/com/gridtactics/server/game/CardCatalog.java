package com.gridtactics.server.game;

import com.gridtactics.server.model.Card;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The 36-card deck and its tag assignments. Keep colors, ranks, tags, hand size, losing damage,
 * and turn clock equal to {@code shared/cards.json}. Callers query card/color tags rather than
 * hardcoding ranks or colors.
 */
public final class CardCatalog {

    public static final int HAND_SIZE = 4;
    public static final int LOSING_DAMAGE = 101;
    public static final int TURN_SECONDS = 20;
    public static final long TURN_MS = TURN_SECONDS * 1000L;
    /** Opening of a turn: units move at {@link com.gridtactics.server.sim.FieldRules#SPEED}. */
    public static final long PACE_OPEN_MS = 5_000L;
    /** Next phase after the opening: units move at {@link com.gridtactics.server.sim.FieldRules#MID_SPEED}. */
    public static final long PACE_MID_MS = 5_000L;
    /** Elapsed turn time at which the crawl pace begins. */
    public static final long PACE_CRAWL_AFTER_MS = PACE_OPEN_MS + PACE_MID_MS;
    public static final int BOT_MIN_MS = 3000;
    public static final int BOT_MAX_MS = 7000;

    /** Kept for compatibility with tests and docs; sourced from tag definitions. */
    public static final int OPPONENT_DRAWS = CardTag.AGITATOR.opponentDraws();
    public static final String RED_KING_COLOR = "red";
    public static final String RED_KING_RANK = "king";
    public static final int RED_KING_DRAWS = CardTag.INFILTRATOR.opponentDraws();

    public static final List<String> COLORS = List.of("yellow", "green", "blue", "red");

    /** One row of {@code ranks} in {@code shared/cards.json}. */
    private record RankSpec(String id, int units, Set<CardTag> tags) {
    }

    /** One row of {@code cardTags} in {@code shared/cards.json}. */
    private record CardTagAssignment(String color, String rank, Set<CardTag> tags) {
    }

    private static final Map<String, Set<CardTag>> COLOR_TAGS = Map.of(
            "red", Set.of(CardTag.SWIFT),
            "green", Set.of(CardTag.MEDIC),
            "yellow", Set.of(CardTag.SHIELDED),
            "blue", Set.of(CardTag.EVASIVE));

    private static final List<RankSpec> RANKS = List.of(
            new RankSpec("6", 1, Set.of(CardTag.VANGUARD)),
            new RankSpec("7", 1, Set.of(CardTag.AGITATOR, CardTag.SABOTEUR)),
            new RankSpec("8", 8, Set.of()),
            new RankSpec("9", 9, Set.of()),
            new RankSpec("10", 10, Set.of(CardTag.PEACEFUL)),
            new RankSpec("jack", 2, Set.of(CardTag.BLINK)),
            new RankSpec("queen", 1, Set.of(CardTag.TRENDSETTER, CardTag.SAINT)),
            new RankSpec("king", 4, Set.of(CardTag.RALLY, CardTag.RETINUE)),
            new RankSpec("ace", 1, Set.of(CardTag.SABOTEUR, CardTag.JUGGERNAUT)));

    private static final List<CardTagAssignment> CARD_TAGS = List.of(
            new CardTagAssignment(RED_KING_COLOR, RED_KING_RANK, Set.of(CardTag.INFILTRATOR)));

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

    /** All tags belonging to a color (empty for null / colorless). */
    public static Set<CardTag> colorTags(String color) {
        if (color == null) {
            return Set.of();
        }
        return COLOR_TAGS.getOrDefault(color, Set.of());
    }

    public static boolean hasColorTag(String color, CardTag tag) {
        return colorTags(color).contains(tag);
    }

    /** All tags belonging to a card: color tags + rank tags + card-specific tags. */
    public static Set<CardTag> tags(Card card) {
        if (card == null) {
            return Set.of();
        }
        EnumSet<CardTag> result = EnumSet.noneOf(CardTag.class);
        result.addAll(colorTags(card.color()));
        RankSpec spec = specOf(card);
        if (spec != null) {
            result.addAll(spec.tags());
        }
        for (CardTagAssignment assignment : CARD_TAGS) {
            if (assignment.color().equals(card.color()) && assignment.rank().equals(card.rank())) {
                result.addAll(assignment.tags());
            }
        }
        return Set.copyOf(result);
    }

    public static boolean hasTag(Card card, CardTag tag) {
        return tags(card).contains(tag);
    }

    /** {@link CardTag#VANGUARD}: keeps the turn, must be covered, and buffs the covering card. */
    public static boolean mustCover(Card card) {
        return hasTag(card, CardTag.VANGUARD);
    }

    /** {@link CardTag#SABOTEUR}: makes the opponent skip their next turn. */
    public static boolean skipsOpponent(Card card) {
        return hasTag(card, CardTag.SABOTEUR);
    }

    /** {@link CardTag#TRENDSETTER}: playable on anything and orders the color of the next card. */
    public static boolean ordersColor(Card card) {
        return hasTag(card, CardTag.TRENDSETTER);
    }

    /** {@link CardTag#SAINT}: finishing a round on this card heals the owner instead of damage/color order. */
    public static boolean healsOnFinish(Card card) {
        return hasTag(card, CardTag.SAINT);
    }

    /** {@link CardTag#JUGGERNAUT}: spawns a heavy juggernaut unit. */
    public static boolean isJuggernaut(Card card) {
        return hasTag(card, CardTag.JUGGERNAUT);
    }

    /** {@link CardTag#PEACEFUL}: deals no rebellion damage on truce and half base unit power. */
    public static boolean isPeaceful(Card card) {
        return hasTag(card, CardTag.PEACEFUL);
    }

    /** {@link CardTag#BLINK}: unit leaps 0.5 along its path once when an enemy enters radius 0.25. */
    public static boolean hasBlink(Card card) {
        return hasTag(card, CardTag.BLINK);
    }

    /** {@link CardTag#RALLY}: buffs existing allied units of the same color on the field by +0.5 power. */
    public static boolean ralliesAllies(Card card) {
        return hasTag(card, CardTag.RALLY);
    }

    /** {@link CardTag#RETINUE}: spawns escort units first, then a +1 power commander from the center gate. */
    public static boolean hasRetinue(Card card) {
        return hasTag(card, CardTag.RETINUE);
    }

    /** Total forced opponent draws across all tags on this card (e.g. AGITATOR = 2, INFILTRATOR = 5). */
    public static int opponentDraws(Card card) {
        int total = 0;
        for (CardTag tag : tags(card)) {
            total += tag.opponentDraws();
        }
        return total;
    }

    /** True when the card has the {@link CardTag#INFILTRATOR} tag. */
    public static boolean hasCardEffect(Card card) {
        return hasTag(card, CardTag.INFILTRATOR);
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
