package com.gridtactics.server.game;

/**
 * Canonical ability tags assigned to colors, ranks, and specific cards in {@code shared/cards.json}.
 * Game rules inspect tags rather than hardcoding card ranks or colors.
 */
public enum CardTag {

    /** Must be covered; spawns 1 unit (1 HP, 1 power) and adds +0.5 power per stack to the covering card. */
    VANGUARD("vanguard", "Застрельщик", 0),
    /** Forces the opponent to draw 2 cards from the shared deck. */
    AGITATOR("agitator", "Агитатор", 2),
    /** Opponent skips their next turn. */
    SABOTEUR("saboteur", "Диверсант", 0),
    /** Deals no rebellion damage when left in hand on truce, and deals half base unit power. */
    PEACEFUL("peaceful", "Мирный", 0),
    /** Once per unit: when an enemy enters radius 0.25, leaps 0.5 along its path (flips blue sine by 180 deg). */
    BLINK("blink", "Скачок", 0),
    /** Forces the opponent to draw 5 cards from the shared deck. */
    INFILTRATOR("infiltrator", "Инфильтратор", 5),
    /** Buffs existing allied units of the same color on the field by +0.5 power. */
    RALLY("rally", "Знаменосец", 0),
    /** Spawns 3 escort units first, followed by a +1 power commander from the center gate. */
    RETINUE("retinue", "Свита", 0),
    /** Playable on any card and orders the next card's color. */
    TRENDSETTER("trendsetter", "Трендосетер", 0),
    /** Closing a round on this card skips color order, unit spawn, and opponent rebellion damage, healing 20 + 5 * sixChain. */
    SAINT("saint", "Святой", 0),
    /** Spawns 1 juggernaut unit: 2 hits (3 if also SHIELDED) and power 3. */
    JUGGERNAUT("juggernaut", "Джаггернаут", 0),
    /** Moves at 1.5x speed. */
    SWIFT("swift", "Стремительный", 0),
    /** Turns at the enemy wall without wall damage and heals owner on home return. */
    MEDIC("medic", "Медик", 0),
    /** Base 2 hits, 0.5 exit damage, and 2 hits per clash against another SHIELDED unit. */
    SHIELDED("shielded", "Щитоносец", 0),
    /** Moves along a sine wave of amplitude 0.25 across the centerline. */
    EVASIVE("evasive", "Изворотливый", 0);

    public static final int SAINT_BASE_HEAL = 20;
    public static final int SAINT_SIX_HEAL = 5;
    public static final double RALLY_POWER_BONUS = 0.5;
    public static final double RETINUE_COMMANDER_EXTRA_POWER = 1.0;
    public static final int RETINUE_COMMANDER_GATE_INDEX = 1;
    public static final double RETINUE_TARGET_SPREAD = 0.25;
    public static final double BLINK_TRIGGER_RADIUS = 0.25;
    public static final double BLINK_JUMP_DISTANCE = 0.5;
    public static final double PEACEFUL_POWER_MULT = 0.5;

    private final String id;
    private final String displayName;
    private final int opponentDraws;

    CardTag(String id, String displayName, int opponentDraws) {
        this.id = id;
        this.displayName = displayName;
        this.opponentDraws = opponentDraws;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public int opponentDraws() {
        return opponentDraws;
    }
}
