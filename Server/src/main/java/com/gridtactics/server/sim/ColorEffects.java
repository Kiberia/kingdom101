package com.gridtactics.server.sim;

import com.gridtactics.server.game.CardCatalog;
import com.gridtactics.server.game.CardTag;

/**
 * Unit traits driven by {@link CardTag} assignments. Keep numbers equal to {@code shared/field.json}
 * and {@code shared/cards.json}.
 */
public final class ColorEffects {

    public static final double RED_SPEED = 1.5;
    /** Green heals this much when it reaches home after the enemy wall (no wall damage either way). */
    public static final double GREEN_HEAL = 1.0;
    public static final double YELLOW_EXIT_DAMAGE = 0.5;
    public static final int YELLOW_HITS = 2;
    /** Hits dealt per clash in a yellow vs yellow collision. */
    public static final int YELLOW_VS_YELLOW_HITS = 2;
    /** Juggernaut (ace) hits: +1 over normal (2), or +2 for yellow (3). */
    public static final int ACE_HITS = 2;
    public static final int YELLOW_ACE_HITS = 3;
    /** Juggernaut (ace) exit wall damage (or home heal for green). */
    public static final double ACE_POWER = 3.0;
    /** Bonus exit power per six played in the current cover chain. */
    public static final double SIX_DAMAGE_BONUS = 0.5;
    public static final double BLUE_AMPLITUDE = 0.25;
    public static final double DEFAULT_EXIT_DAMAGE = 1.0;

    private ColorEffects() {
    }

    public static double speedMult(String color) {
        return CardCatalog.hasColorTag(color, CardTag.SWIFT) ? RED_SPEED : 1.0;
    }

    public static int startingHits(String color) {
        return CardCatalog.hasColorTag(color, CardTag.SHIELDED) ? YELLOW_HITS : 1;
    }

    public static int aceHits(String color) {
        return CardCatalog.hasColorTag(color, CardTag.SHIELDED) ? YELLOW_ACE_HITS : ACE_HITS;
    }

    public static int collisionHits(String colorA, String colorB) {
        return CardCatalog.hasColorTag(colorA, CardTag.SHIELDED)
                && CardCatalog.hasColorTag(colorB, CardTag.SHIELDED)
                ? YELLOW_VS_YELLOW_HITS
                : 1;
    }

    public static boolean isBlue(String color) {
        return CardCatalog.hasColorTag(color, CardTag.EVASIVE);
    }

    public static boolean isYellow(String color) {
        return CardCatalog.hasColorTag(color, CardTag.SHIELDED);
    }

    public static boolean isGreen(String color) {
        return CardCatalog.hasColorTag(color, CardTag.MEDIC);
    }

    /** Base exit power (wall damage for red/blue/yellow, home heal for green). */
    public static double defaultPower(String color) {
        if (isGreen(color)) {
            return GREEN_HEAL;
        }
        if (isYellow(color)) {
            return YELLOW_EXIT_DAMAGE;
        }
        return DEFAULT_EXIT_DAMAGE;
    }

    /** Damage dealt to the wall owner when this unit leaves the field via exit. */
    public static double exitWallDamage(String color) {
        if (isGreen(color)) {
            return 0.0;
        }
        if (isYellow(color)) {
            return YELLOW_EXIT_DAMAGE;
        }
        return DEFAULT_EXIT_DAMAGE;
    }
}
