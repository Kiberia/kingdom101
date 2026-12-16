package com.gridtactics.server.model;

import com.gridtactics.server.sim.ColorEffects;
import com.gridtactics.server.sim.FieldRules;

/**
 * A unit. Non-blue units walk a straight line; blue units follow a sine offset of amplitude
 * {@link ColorEffects#BLUE_AMPLITUDE} across the path. Green units turn around at the enemy wall
 * and run home. Velocity is one {@link FieldRules#STEP} (times the color speed) per motion unit.
 */
public final class Circle {

    private final String id;
    private final int player;
    private final double radius;
    private double x;
    private double y;
    private double vx;
    private double vy;
    private double destX;
    private double destY;
    /** Card color that released this unit, or null when the unit was not spawned by a card. */
    private final String color;
    /** Card rank that released this unit (`6`..`ace`), empty when unknown. */
    private String rank = "";
    private double startX;
    private double startY;
    private double pathLength;
    /** Fixed home rail point (spawn). Green returns here after touching the enemy wall. */
    private final double homeX;
    private final double homeY;
    /** Distance traveled along the centerline (blue), or unused for straight movers. */
    private double traveled;
    /** Hits left before a collision removes this unit. Yellow starts at 2 (ace: 2, yellow ace: 3). */
    private int hits;
    /** Wall damage on enemy exit, or home heal on green return exit. */
    private double power;
    /** Green has bounced off the enemy wall and is heading home. */
    private boolean returning;
    /** One-time blink charge (jack): leaps 0.5 along path when an enemy enters radius 0.25. */
    private boolean blinkReady;
    /** Phase offset (radians) for blue sine wave; blinking shifts it by Math.PI (180 degrees). */
    private double bluePhase;

    public Circle(String id, int player, double radius, double x, double y,
                  double vx, double vy, double destX, double destY) {
        this(id, player, radius, x, y, vx, vy, destX, destY, null, 1, ColorEffects.DEFAULT_EXIT_DAMAGE);
    }

    public Circle(String id, int player, double radius, double x, double y,
                  double vx, double vy, double destX, double destY, String color) {
        this(id, player, radius, x, y, vx, vy, destX, destY, color,
                ColorEffects.startingHits(color), ColorEffects.defaultPower(color));
    }

    public Circle(String id, int player, double radius, double x, double y,
                  double vx, double vy, double destX, double destY, String color, int hits) {
        this(id, player, radius, x, y, vx, vy, destX, destY, color, hits, ColorEffects.defaultPower(color));
    }

    public Circle(String id, int player, double radius, double x, double y,
                  double vx, double vy, double destX, double destY, String color, int hits, double power) {
        this(id, player, radius, x, y, vx, vy, destX, destY, color, hits, power, false);
    }

    public Circle(String id, int player, double radius, double x, double y,
                  double vx, double vy, double destX, double destY, String color, int hits, double power,
                  boolean blinkReady) {
        this(id, player, radius, x, y, vx, vy, destX, destY, color, hits, power,
                x, y, 0, x, y, false, blinkReady, 0.0);
    }

    private Circle(String id, int player, double radius, double x, double y,
                   double vx, double vy, double destX, double destY, String color, int hits, double power,
                   double startX, double startY, double traveled,
                   double homeX, double homeY, boolean returning,
                   boolean blinkReady, double bluePhase) {
        this.id = id;
        this.player = player;
        this.radius = radius;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.destX = destX;
        this.destY = destY;
        this.color = color;
        this.startX = startX;
        this.startY = startY;
        this.pathLength = Math.hypot(destX - startX, destY - startY);
        this.traveled = traveled;
        this.hits = hits;
        this.power = power;
        this.homeX = homeX;
        this.homeY = homeY;
        this.returning = returning;
        this.blinkReady = blinkReady;
        this.bluePhase = bluePhase;
    }

    /** Circle of the standard radius, moving one step at a time from (x, y) toward (destX, destY). */
    public static Circle between(String id, int player, double x, double y, double destX, double destY) {
        return between(id, player, x, y, destX, destY, null);
    }

    public static Circle between(String id, int player, double x, double y, double destX, double destY, String color) {
        return between(id, player, x, y, destX, destY, color,
                ColorEffects.startingHits(color), ColorEffects.defaultPower(color));
    }

    public static Circle between(String id, int player, double x, double y, double destX, double destY,
                                 String color, int hits, double power) {
        return between(id, player, x, y, destX, destY, color, hits, power, false);
    }

    public static Circle between(String id, int player, double x, double y, double destX, double destY,
                                 String color, int hits, double power, boolean blinkReady) {
        double dx = destX - x;
        double dy = destY - y;
        double distance = Math.hypot(dx, dy);
        double speed = FieldRules.STEP * ColorEffects.speedMult(color);
        double vx = 0;
        double vy = 0;
        if (distance > 1e-12) {
            vx = dx / distance * speed;
            vy = dy / distance * speed;
        }
        return new Circle(id, player, FieldRules.RADIUS, x, y, vx, vy, destX, destY, color, hits, power, blinkReady);
    }

    public Circle copy() {
        Circle copy = new Circle(id, player, radius, x, y, vx, vy, destX, destY, color, hits, power,
                startX, startY, traveled, homeX, homeY, returning, blinkReady, bluePhase);
        copy.rank = rank;
        return copy;
    }

    /**
     * Green reached the enemy wall: face home and keep walking.
     *
     * @return false if already returning (caller should remove the unit)
     */
    public boolean beginReturn() {
        if (returning || !ColorEffects.isGreen(color)) {
            return false;
        }
        returning = true;
        retarget(homeX, homeY);
        return true;
    }

    private void retarget(double newDestX, double newDestY) {
        startX = x;
        startY = y;
        destX = newDestX;
        destY = newDestY;
        pathLength = Math.hypot(destX - startX, destY - startY);
        traveled = 0;
        double speed = FieldRules.STEP * ColorEffects.speedMult(color);
        if (pathLength > 1e-12) {
            vx = (destX - startX) / pathLength * speed;
            vy = (destY - startY) / pathLength * speed;
        } else {
            vx = 0;
            vy = 0;
        }
    }

    /** Advance by {@code dt} motion units (1 = one {@link FieldRules#STEP} along the path for normal speed). */
    public void advanceMotion(double dt) {
        if (dt <= 1e-12) {
            return;
        }
        if (ColorEffects.isBlue(color) && pathLength > 1e-12) {
            double rate = FieldRules.STEP * ColorEffects.speedMult(color);
            traveled = Math.min(pathLength, traveled + rate * dt);
            placeOnBluePath();
            return;
        }
        double nextX = x + vx * dt;
        double nextY = y + vy * dt;
        double dx = destX - x;
        double dy = destY - y;
        double along = (nextX - x) * dx + (nextY - y) * dy;
        if (along >= dx * dx + dy * dy - 1e-12) {
            x = destX;
            y = destY;
        } else {
            x = nextX;
            y = nextY;
        }
    }

    /**
     * One-time blink leap along the unit's path. For blue (evasive) units, also shifts the sine
     * wave angle by 180 degrees ({@link Math#PI}).
     *
     * @return true when blink fired
     */
    public boolean blink(double distance) {
        if (!blinkReady) {
            return false;
        }
        blinkReady = false;
        if (ColorEffects.isBlue(color) && pathLength > 1e-12) {
            traveled = Math.min(pathLength, traveled + distance);
            bluePhase += Math.PI;
            placeOnBluePath();
            return true;
        }
        double dx = destX - x;
        double dy = destY - y;
        double remaining = Math.hypot(dx, dy);
        if (remaining <= distance + 1e-12) {
            x = destX;
            y = destY;
        } else {
            x += dx / remaining * distance;
            y += dy / remaining * distance;
        }
        return true;
    }

    private void placeOnBluePath() {
        double u = traveled / pathLength;
        double baseX = startX + (destX - startX) * u;
        double baseY = startY + (destY - startY) * u;
        double px = -(destY - startY) / pathLength;
        double py = (destX - startX) / pathLength;
        double wave = ColorEffects.BLUE_AMPLITUDE * Math.sin(2 * Math.PI * u + bluePhase);
        x = baseX + px * wave;
        y = baseY + py * wave;
        if (u >= 1 - 1e-12) {
            x = destX;
            y = destY;
            traveled = pathLength;
        }
    }

    /** Motion units until the destination along the path. */
    public double arrivalTime() {
        if (ColorEffects.isBlue(color)) {
            if (pathLength - traveled <= 1e-12) {
                return 0;
            }
            double rate = FieldRules.STEP * ColorEffects.speedMult(color);
            return (pathLength - traveled) / rate;
        }
        double dx = destX - x;
        double dy = destY - y;
        double distance = Math.hypot(dx, dy);
        if (distance <= 1e-12) {
            return 0;
        }
        double speed = Math.hypot(vx, vy);
        if (speed <= 1e-12) {
            return Double.POSITIVE_INFINITY;
        }
        return distance / speed;
    }

    /** Instantaneous velocity used for sweep collision estimates. */
    public void velocity(double[] out) {
        if (!ColorEffects.isBlue(color) || pathLength <= 1e-12) {
            out[0] = vx;
            out[1] = vy;
            return;
        }
        double u = Math.min(1, traveled / pathLength);
        double rate = FieldRules.STEP * ColorEffects.speedMult(color);
        double dx = (destX - startX) / pathLength;
        double dy = (destY - startY) / pathLength;
        double px = -dy;
        double py = dx;
        double dWave = ColorEffects.BLUE_AMPLITUDE * 2 * Math.PI * Math.cos(2 * Math.PI * u + bluePhase);
        out[0] = (dx + px * dWave / pathLength) * rate;
        out[1] = (dy + py * dWave / pathLength) * rate;
    }

    /** @return true when this unit is destroyed by the hit */
    public boolean takeHit() {
        return takeHits(1);
    }

    /** @return true when this unit is destroyed by taking {@code amount} hits */
    public boolean takeHits(int amount) {
        if (hits <= amount) {
            hits = 0;
            return true;
        }
        hits -= amount;
        return false;
    }

    public String getId() {
        return id;
    }

    public int getPlayer() {
        return player;
    }

    public double getRadius() {
        return radius;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public double getVx() {
        return vx;
    }

    public double getVy() {
        return vy;
    }

    public double getDestX() {
        return destX;
    }

    public double getDestY() {
        return destY;
    }

    public String getColor() {
        return color;
    }

    public String getRank() {
        return rank;
    }

    public void setRank(String rank) {
        this.rank = rank == null ? "" : rank;
    }

    public int getHits() {
        return hits;
    }

    public void setHits(int hits) {
        this.hits = hits;
    }

    public double getPower() {
        return power;
    }

    public void addPower(double delta) {
        this.power += delta;
    }

    public boolean isReturning() {
        return returning;
    }

    public boolean isBlinkReady() {
        return blinkReady;
    }

    public double getBluePhase() {
        return bluePhase;
    }
}
