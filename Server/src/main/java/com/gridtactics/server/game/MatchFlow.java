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
 * Playing a card releases that many units, then a fixed march window runs. Pass and timeout
 * open the same march window. While a player thinks after the window, the field crawls at
 * {@link FieldRules#THINK_SPEED} (never hard-stops at 0). A player with no legal card and an
 * empty shared deck passes the turn.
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
    public static final String ROUND = "round";

    public static final String NOT_YOUR_TURN = "not_your_turn";
    public static final String UNKNOWN_CARD = "unknown_card";
    public static final String MISSING_CARD = "missing_card";
    public static final String ILLEGAL_CARD = "illegal_card";
    public static final String EMPTY_DECK = "empty_deck";
    public static final String ALREADY_DREW = "already_drew";
    public static final String MUST_PLAY = "must_play";
    public static final String CHOOSE_COLOR = "choose_color";
    public static final String SPAWNING = "spawning";
    public static final String MARCHING = "marching";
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
     * Match opener only: the starting seat automatically plays {@code hand[0]}.
     * Later rounds still open by a chosen legal card (any card when the discard is empty).
     */
    public static String openMatch(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
            return ROUND_CLOSED;
        }
        int player = room.getTurn();
        List<Card> hand = room.hand(player);
        if (hand.isEmpty()) {
            return MISSING_CARD;
        }
        return autoPlay(room, player, hand.get(0));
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
        room.setPendingNextTurn(0);
        room.setRoundStarter(starter);
        room.setRoundClosed(false);
        room.setMustCover(false);
        room.setSixChain(0);
        room.setQueenFinishHeal(0);
        room.setOrderedColor(null);
        room.setMarchUntilMs(0);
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

    /** True while gate spawn waves from the previously played card are still queued. */
    public static boolean isSpawning(RoomState room) {
        return !room.getPendingSpawns().isEmpty();
    }

    /** True while the post-play march window is still open. */
    public static boolean isMarching(RoomState room) {
        return isMarching(room, System.currentTimeMillis());
    }

    public static boolean isMarching(RoomState room, long now) {
        return !room.isRoundClosed() && now < room.getMarchUntilMs();
    }

    /**
     * Spawn waves and/or the fixed march after a play. Only spawning locks the next seat;
     * marching runs in parallel with that seat's hourglass / bot wait.
     */
    public static boolean isResolving(RoomState room) {
        return isResolving(room, System.currentTimeMillis());
    }

    public static boolean isResolving(RoomState room, long now) {
        return isSpawning(room) || isMarching(room, now);
    }

    /** True while gate waves still block the next play (march alone does not). */
    public static boolean isSpawnLocked(RoomState room) {
        return isSpawning(room);
    }

    /** Start the fixed march window after a play. */
    public static void startMarch(RoomState room, long now) {
        if (room.isRoundClosed()) {
            return;
        }
        room.setBaseSpeed(FieldRules.SPEED);
        room.setMarchUntilMs(now + FieldRules.MARCH_MS);
        room.refreshPace(now);
    }

    /**
     * True when the active player may draw from the shared deck (reshuffling the discard pile
     * beneath the top card if needed). One draw per turn, except while covering a six.
     */
    public static boolean canDraw(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
            return false;
        }
        if (!room.isMustCover() && room.isDrewThisTurn()) {
            return false;
        }
        return !room.getDeck().isEmpty() || room.getDiscard().size() > 1;
    }

    /**
     * When the shared deck is empty during an open round, shuffle every card in the discard
     * pile except the current top card back into the deck.
     *
     * @return true when at least one card was moved back into the deck
     */
    public static boolean replenishDeck(RoomState room) {
        if (room.isRoundClosed() || !room.getDeck().isEmpty()) {
            return false;
        }
        List<Card> discard = room.getDiscard();
        if (discard.size() <= 1) {
            return false;
        }
        Card top = discard.get(discard.size() - 1);
        List<Card> recycled = new ArrayList<>(discard.subList(0, discard.size() - 1));
        discard.clear();
        discard.add(top);
        Collections.shuffle(recycled, room.getRandom());
        room.getDeck().addAll(recycled);
        return true;
    }

    private static Card takeFromDeck(RoomState room) {
        replenishDeck(room);
        List<Card> deck = room.getDeck();
        if (deck.isEmpty()) {
            return null;
        }
        Card card = deck.remove(0);
        replenishDeck(room);
        return card;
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
     * One legal card for the bot / auto-play. Tag-aware priority:
     * <ul>
     *   <li>While covering a six ({@code sixChain > 0}): chain another coverable six, else cash in
     *       on high-unit waves (non-peaceful 9/8 before peaceful 10), then retinue king, then
     *       saboteur, then jack, queen last.</li>
     *   <li>Otherwise: agitator/infiltrator (7 / red king) → active rally king (≥3 same-color
     *       allies on field) → saboteur (ace) → coverable six (rarest color first) → heavy
     *       non-peaceful (9/8) → king → blink (jack) → peaceful (10) → queen last.</li>
     *   <li>With 2 cards left, &lt;5 self damage, and an opponent holding ≥2 cards, plays a
     *       {@code saint} queen second-to-last (ordering the other card's color) so finishing on
     *       the other card still deals truce rebellion damage instead of wasting {@code saint}.</li>
     * </ul>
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
        int opponent = player == 1 ? 2 : 1;
        double myDamage = player == 1 ? room.getDamage1() : room.getDamage2();
        if (!room.isMustCover()
                && room.hand(player).size() == 2
                && myDamage < 5.0
                && room.hand(opponent).size() >= 2) {
            Card saint = null;
            Card other = null;
            for (Card card : room.hand(player)) {
                if (CardCatalog.healsOnFinish(card) && CardCatalog.ordersColor(card)) {
                    saint = card;
                } else {
                    other = card;
                }
            }
            if (saint != null && other != null && !CardCatalog.mustCover(other) && candidates.contains(saint)) {
                return saint;
            }
        }
        int best = Integer.MAX_VALUE;
        List<Card> tier = new ArrayList<>();
        for (Card card : candidates) {
            int priority = botPriority(room, player, card);
            if (priority < best) {
                best = priority;
                tier.clear();
                tier.add(card);
            } else if (priority == best) {
                tier.add(card);
            }
        }
        if (CardCatalog.mustCover(tier.get(0))) {
            return rarestColorSix(room, player, tier);
        }
        return tier.get(room.getRandom().nextInt(tier.size()));
    }

    /**
     * Bot play order (lower is sooner). Context-aware for six-chains, rally targets, and peaceful cards.
     */
    static int botPriority(RoomState room, int player, Card card) {
        if (room.getSixChain() > 0) {
            if (CardCatalog.mustCover(card)) {
                return 0;
            }
            if (card.units() >= 8) {
                return CardCatalog.isPeaceful(card) ? 2 : 1;
            }
            if (CardCatalog.hasRetinue(card)) {
                return 3;
            }
            if (CardCatalog.opponentDraws(card) > 0 || CardCatalog.skipsOpponent(card)) {
                return 4;
            }
            if (CardCatalog.ordersColor(card)) {
                return 6;
            }
            return 5;
        }
        if (CardCatalog.opponentDraws(card) > 0) {
            return 0;
        }
        if (CardCatalog.ralliesAllies(card) && countAlliedColorUnits(room, player, card.color()) >= 3) {
            return 1;
        }
        if (CardCatalog.skipsOpponent(card)) {
            return 2;
        }
        if (CardCatalog.mustCover(card)) {
            return 3;
        }
        if (CardCatalog.ordersColor(card)) {
            return 8;
        }
        if (CardCatalog.isPeaceful(card)) {
            return 7;
        }
        if (card.units() >= 8) {
            return 4;
        }
        if (CardCatalog.hasRetinue(card)) {
            return 5;
        }
        return 6;
    }

    static int countAlliedColorUnits(RoomState room, int player, String color) {
        int count = 0;
        for (Circle unit : room.getUnits()) {
            if (unit.getPlayer() == player && color.equals(unit.getColor())) {
                count++;
            }
        }
        return count;
    }

    /** Another VANGUARD card, a TRENDSETTER wildcard, or a same-color card remains after this six leaves hand. */
    static boolean canCoverSix(RoomState room, int player, Card six) {
        for (Card card : room.hand(player)) {
            if (card == six) {
                continue;
            }
            if (CardCatalog.mustCover(card)
                    || CardCatalog.ordersColor(card)
                    || card.color().equals(six.color())) {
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
     * Color a queen orders for the bot: red if holding an infiltrator; else an agitator's color;
     * else a saboteur's color; else green (medic) when damaged ≥70; else a rally king's color
     * when ≥2 allied units of that color are on the field; else the color held most (ties prefer
     * non-peaceful cards, then catalog order).
     */
    public static String favoriteColor(RoomState room, int player, Card played) {
        String fromKing = null;
        String fromSeven = null;
        String fromAce = null;
        String fromMedic = null;
        String fromRally = null;
        double myDamage = player == 1 ? room.getDamage1() : room.getDamage2();
        for (Card card : room.hand(player)) {
            if (card == played) {
                continue;
            }
            if (fromKing == null && CardCatalog.hasTag(card, CardTag.INFILTRATOR)) {
                fromKing = card.color();
            } else if (fromSeven == null && CardCatalog.hasTag(card, CardTag.AGITATOR)) {
                fromSeven = card.color();
            } else if (fromAce == null && CardCatalog.skipsOpponent(card)) {
                fromAce = card.color();
            }
            if (fromMedic == null && myDamage >= 70.0 && CardCatalog.hasTag(card, CardTag.MEDIC)) {
                fromMedic = card.color();
            }
            if (fromRally == null && CardCatalog.ralliesAllies(card)
                    && countAlliedColorUnits(room, player, card.color()) >= 2) {
                fromRally = card.color();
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
        if (fromMedic != null) {
            return fromMedic;
        }
        if (fromRally != null) {
            return fromRally;
        }
        String best = played.color();
        int bestCount = -1;
        int bestNonPeaceful = -1;
        for (String color : CardCatalog.COLORS) {
            int count = 0;
            int nonPeaceful = 0;
            for (Card card : room.hand(player)) {
                if (card != played && color.equals(card.color())) {
                    count++;
                    if (!CardCatalog.isPeaceful(card)) {
                        nonPeaceful++;
                    }
                }
            }
            if (count > bestCount || (count == bestCount && nonPeaceful > bestNonPeaceful)) {
                best = color;
                bestCount = count;
                bestNonPeaceful = nonPeaceful;
            }
        }
        return best;
    }

    /** Plays one card for a player who does not choose by hand: the bot, or an empty hourglass. */
    public static String autoPlay(RoomState room, int player, Card card) {
        boolean finishingMercy = CardCatalog.healsOnFinish(card) && room.hand(player).size() == 1;
        String order = !finishingMercy && CardCatalog.ordersColor(card)
                ? favoriteColor(room, player, card)
                : null;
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
        boolean finishingWithMercy = CardCatalog.healsOnFinish(taken) && hand.size() == 1;
        String order = orderColor == null ? "" : orderColor.trim().toLowerCase();
        if (orders && !finishingWithMercy && !CardCatalog.COLORS.contains(order)) {
            return CHOOSE_COLOR;
        }
        room.setOrderedColor(orders && !finishingWithMercy ? order : null);
        hand.remove(handIndex);
        room.getDiscard().add(taken);
        boolean isSix = CardCatalog.mustCover(taken);
        int nextSixChain = isSix ? room.getSixChain() + 1 : 0;
        if (finishingWithMercy) {
            int heal = CardTag.SAINT_BASE_HEAL + CardTag.SAINT_SIX_HEAL * room.getSixChain();
            room.setQueenFinishHeal(heal);
            room.setRemoved(List.of());
        } else {
            room.setQueenFinishHeal(0);
            int unitHits;
            double unitPower;
            if (isSix) {
                unitHits = 1;
                unitPower = ColorEffects.DEFAULT_EXIT_DAMAGE;
            } else {
                double bonus = room.getSixChain() * ColorEffects.SIX_DAMAGE_BONUS;
                if (CardCatalog.isJuggernaut(taken)) {
                    unitHits = ColorEffects.aceHits(taken.color());
                    unitPower = ColorEffects.ACE_POWER + bonus;
                } else {
                    unitHits = ColorEffects.startingHits(taken.color());
                    double basePower = ColorEffects.defaultPower(taken.color());
                    if (CardCatalog.isPeaceful(taken)) {
                        basePower *= CardTag.PEACEFUL_POWER_MULT;
                    }
                    unitPower = basePower + bonus;
                }
            }
            if (CardCatalog.ralliesAllies(taken)) {
                for (Circle unit : room.getUnits()) {
                    if (unit.getPlayer() == player && taken.color().equals(unit.getColor())) {
                        unit.addPower(CardTag.RALLY_POWER_BONUS);
                    }
                }
            }
            List<Circle> spawned;
            if (!isSix && CardCatalog.hasRetinue(taken)) {
                double commanderPower = unitPower + CardTag.RETINUE_COMMANDER_EXTRA_POWER;
                spawned = UnitSpawner.spawnRetinue(
                        room,
                        player,
                        taken.units(),
                        taken.color(),
                        unitHits,
                        unitPower,
                        unitHits,
                        commanderPower,
                        taken.rank(),
                        who -> "p" + who + "-" + room.nextUnitSerial());
            } else {
                boolean blink = !isSix && CardCatalog.hasBlink(taken);
                spawned = UnitSpawner.spawn(
                        room,
                        player,
                        taken.units(),
                        taken.color(),
                        unitHits,
                        unitPower,
                        blink,
                        taken.rank(),
                        who -> "p" + who + "-" + room.nextUnitSerial());
            }
            room.getUnits().addAll(spawned);
            room.setRemoved(new ArrayList<>(MotionStep.resolveOverlaps(room.getUnits())));
        }
        int opponent = player == 1 ? 2 : 1;
        int draws = CardCatalog.opponentDraws(taken);
        if (draws > 0) {
            for (int i = 0; i < draws; i++) {
                Card drawn = takeFromDeck(room);
                if (drawn == null) {
                    break;
                }
                room.hand(opponent).add(drawn);
            }
        }
        int nextTurn;
        if (isSix) {
            room.setNotice(SIX);
            nextTurn = player;
        } else if (CardCatalog.skipsOpponent(taken)) {
            room.setNotice(draws > 0 ? SEVEN : ACE);
            nextTurn = player;
        } else if (draws > 0) {
            room.setNotice(CardCatalog.hasTag(taken, CardTag.INFILTRATOR) ? RED_KING : SEVEN);
            nextTurn = opponent;
        } else {
            room.setNotice(orders ? QUEEN : PLAYED);
            nextTurn = opponent;
        }
        long now = System.currentTimeMillis();
        startMarch(room, now);
        // Spawn waves still lock the seat; the march countdown runs with the next think timer.
        if (isSpawning(room)) {
            room.setPendingNextTurn(nextTurn);
            room.setDrewThisTurn(false);
            room.setMustCover(isSix);
            room.setSixChain(isSix ? nextSixChain : 0);
        } else {
            giveTurn(room, nextTurn);
            if (isSix) {
                room.setMustCover(true);
                room.setSixChain(nextSixChain);
            }
        }
        if (!hand.isEmpty() || room.isMustCover()) {
            replenishDeck(room);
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
        if (room.isMustCover()) {
            if (canPlay(room, player)) {
                return MUST_PLAY;
            }
        } else if (room.isDrewThisTurn()) {
            return ALREADY_DREW;
        }
        Card drawn = takeFromDeck(room);
        if (drawn == null) {
            return EMPTY_DECK;
        }
        room.hand(player).add(drawn);
        room.setDrewThisTurn(true);
        room.setRemoved(List.of());
        room.setNotice(DREW);
        return null;
    }

    /**
     * One tick of the field. Distance is {@link FieldRules#STEP_MS} of the current pace.
     * A unit that reaches the far wall deals color-based wall damage (yellow half; green none).
     * Green {@link Removal#TURN}s at the enemy wall with no heal, runs home, then on home
     * {@link Removal#EXIT} heals its owner by its {@code power} (base {@link ColorEffects#GREEN_HEAL}).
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
        if (room.getDamage1() >= CardCatalog.LOSING_DAMAGE || room.getDamage2() >= CardCatalog.LOSING_DAMAGE) {
            if (!room.isRoundClosed()) {
                closeRoundOnDamage(room, now);
            }
        }
        if (!room.isRoundClosed() && !isSpawning(room) && room.getPendingNextTurn() != 0) {
            int next = room.getPendingNextTurn();
            room.setPendingNextTurn(0);
            if (room.isMustCover()) {
                room.setTurn(next);
                room.setDrewThisTurn(false);
            } else {
                giveTurn(room, next);
            }
        }
        if (room.isRoundClosed() && !hasActiveUnits(room)) {
            finishByDamage(room);
        }
        room.setRemoved(removed);
    }

    private static void closeRoundOnDamage(RoomState room, long now) {
        boolean dead1 = room.getDamage1() >= CardCatalog.LOSING_DAMAGE;
        boolean dead2 = room.getDamage2() >= CardCatalog.LOSING_DAMAGE;
        if (dead1 && !dead2) {
            room.setNextRoundStarter(2);
        } else if (dead2 && !dead1) {
            room.setNextRoundStarter(1);
        } else {
            room.setNextRoundStarter(room.getRoundStarter());
        }
        room.setPendingNextTurn(0);
        room.setMarchUntilMs(0);
        room.setRoundClosed(true);
        room.setBaseSpeed(FieldRules.FAST_SPEED);
        room.refreshPace(now);
        room.setTurnDeadlineMs(0);
    }

    private static boolean finishByDamage(RoomState room) {
        boolean dead1 = room.getDamage1() >= CardCatalog.LOSING_DAMAGE;
        boolean dead2 = room.getDamage2() >= CardCatalog.LOSING_DAMAGE;
        if (dead1 && dead2) {
            finish(room, "draw");
            return true;
        }
        if (dead1) {
            finish(room, "2");
            return true;
        }
        if (dead2) {
            finish(room, "1");
            return true;
        }
        return false;
    }

    private static void applyExit(RoomState room, Removal removal) {
        if (ColorEffects.isGreen(removal.color())) {
            room.addDamage(removal.player(), -removal.power());
            return;
        }
        int wallOwner = removal.player() == 1 ? 2 : 1;
        room.addDamage(wallOwner, removal.power());
    }

    /**
     * The hourglass ran out. The player takes the top card of the shared deck, if any,
     * and the turn passes. Nothing is spawned; the handoff still opens a march window.
     */
    public static void timeout(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed() || isSpawning(room)) {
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
        if (!room.isDrewThisTurn()) {
            Card drawn = takeFromDeck(room);
            if (drawn != null) {
                room.hand(player).add(drawn);
            }
        }
        room.setRemoved(List.of());
        room.setNotice(TIMEOUT);
        giveTurn(room, player == 1 ? 2 : 1);
    }

    /**
     * Hands the turn over. Every seat handoff (including pass / skip) opens a march
     * window so units on the field keep moving — same as after a play.
     */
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
        room.setPendingNextTurn(0);
        room.setDrewThisTurn(false);
        room.setMustCover(false);
        room.setSixChain(0);
        // Every turn start — play, pass, timeout, or skip — opens a march window.
        // (play() also calls startMarch before giveTurn; refreshing the window is fine.)
        if (!room.isRoundClosed()) {
            startMarch(room, System.currentTimeMillis());
        }
    }

    public static void finish(RoomState room, String winner) {
        room.setWinner(winner);
        room.setPhase(GamePhase.GAMEOVER);
    }

    /**
     * One hand is empty while the other still holds cards, whatever is left in the shared deck.
     * The round closes: non-peaceful cards left in the other hand deal half of their possible damage
     * (the sum of units, halved) to the player who held them. The shared deck is discarded
     * without damage. Units run at the fast pace, and nobody plays again until the field is clear.
     *
     * @return true when the round was closed
     */
    public static boolean truce(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE || room.isRoundClosed()) {
            return false;
        }
        if (room.isMustCover()) {
            replenishDeck(room);
            if (!room.getDeck().isEmpty()) {
                return false;
            }
        }
        boolean empty1 = room.hand(1).isEmpty();
        boolean empty2 = room.hand(2).isEmpty();
        if (empty1 == empty2) {
            return false;
        }
        int emptier = empty1 ? 1 : 2;
        int holder = emptier == 1 ? 2 : 1;
        int mercyHeal = room.getQueenFinishHeal();
        room.setQueenFinishHeal(0);
        if (mercyHeal > 0) {
            room.hand(holder).clear();
            room.getDeck().clear();
            room.addDamage(emptier, -mercyHeal);
        } else {
            int possible = 0;
            for (Card card : room.hand(holder)) {
                if (!CardCatalog.isPeaceful(card)) {
                    possible += card.units();
                }
            }
            room.hand(holder).clear();
            room.getDeck().clear();
            room.addDamage(holder, possible / 2);
        }
        room.setNextRoundStarter(emptier);
        room.setPendingNextTurn(0);
        room.setMarchUntilMs(0);
        room.setRoundClosed(true);
        room.setBaseSpeed(FieldRules.FAST_SPEED);
        room.refreshPace(System.currentTimeMillis());
        room.setTurnDeadlineMs(0);
        room.setNotice(TRUCE);
        if (!hasActiveUnits(room)) {
            finishByDamage(room);
        }
        return true;
    }

    /**
     * Closes the round on truce (when one hand is empty), keeps the deck replenished from
     * the discard pile while the round is open, and resolves match end or deals the next
     * round once a closed round's field and pending gate spawn waves are empty.
     */
    public static void settle(RoomState room) {
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        boolean folded = truce(room);
        if (room.getPhase() != GamePhase.BATTLE) {
            return;
        }
        if (!room.isRoundClosed()) {
            replenishDeck(room);
            return;
        }
        if (hasActiveUnits(room)) {
            return;
        }
        if (finishByDamage(room)) {
            return;
        }
        if (folded) {
            return;
        }
        nextRound(room);
    }

    private static boolean hasActiveUnits(RoomState room) {
        return !room.getUnits().isEmpty() || !room.getPendingSpawns().isEmpty();
    }

    /**
     * Neither player can play from hand, the deck cannot be replenished, and nobody is left
     * on the field or waiting in gate waves. The side that took more damage loses; equal is a draw.
     * Returns null while units are still walking or somebody can still draw or play.
     */
    public static String stalledWinner(RoomState room) {
        if (hasActiveUnits(room) || canPlay(room, 1) || canPlay(room, 2)) {
            return null;
        }
        if (!room.getDeck().isEmpty() || room.getDiscard().size() > 1) {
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
        if (isSpawning(room)) {
            return SPAWNING;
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
