package com.gridtactics.server.sim;

import com.gridtactics.server.game.CardTag;
import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.Removal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Moves every circle along its path and resolves contacts inside that motion.
 * Two circles from opposite players collide when their centers are one diameter apart.
 * Units with an unused {@link CardTag#BLINK} leap forward along their path when an enemy enters
 * {@link CardTag#BLINK_TRIGGER_RADIUS}.
 * Yellow absorbs one hit from a non-yellow; yellow vs yellow both die. Same-player pairs pass.
 * The list must be mutable. Circles that reach their destination are removed too.
 */
public final class MotionStep {

    private static final double EPS = 1e-9;

    private MotionStep() {
    }

    public static List<Removal> advance(List<Circle> circles) {
        return advance(circles, 1);
    }

    /** @param steps how many {@link FieldRules#STEP} lengths to travel at normal speed. */
    public static List<Removal> advance(List<Circle> circles, double steps) {
        List<Removal> removed = new ArrayList<>();
        if (circles.isEmpty() || steps <= EPS) {
            return removed;
        }

        double remaining = steps;
        double[] av = new double[2];
        double[] bv = new double[2];
        int guardLimit = 64 + (int) Math.ceil(steps) * 8;
        for (int guard = 0; guard < guardLimit && remaining > EPS && !circles.isEmpty(); guard++) {
            double hit = earliestCollision(circles, av, bv);
            double leave = earliestArrival(circles);
            double blink = earliestBlink(circles, av, bv);
            double event = Math.min(Math.min(hit, leave), blink);
            if (event > remaining) {
                translate(circles, remaining);
                break;
            }

            Set<String> arriving = new HashSet<>();
            if (leave <= event + 1e-7) {
                for (Circle circle : circles) {
                    if (circle.arrivalTime() <= event + 1e-7) {
                        arriving.add(circle.getId());
                    }
                }
            }

            double step = Math.max(0, event);
            translate(circles, step);
            remaining -= step;
            int before = circles.size();
            boolean blinked = false;
            if (blink <= event + 1e-7) {
                blinked = triggerBlinks(circles, removed);
            }
            if (hit <= event + 1e-7 || blinked) {
                removeCollisions(circles, removed);
            }
            if (blinked) {
                for (Circle circle : circles) {
                    if (circle.arrivalTime() <= 1e-7) {
                        arriving.add(circle.getId());
                    }
                }
            }
            resolveArrivals(circles, arriving, removed);
            if (!blinked && circles.size() == before && arriving.isEmpty()) {
                if (step <= EPS) {
                    translate(circles, remaining);
                    break;
                }
            }
        }
        triggerBlinks(circles, removed);
        removeCollisions(circles, removed);
        removeArrivals(circles, removed);
        return removed;
    }

    /**
     * Green that is not yet returning turns for home ({@link Removal#TURN}); others leave as
     * {@link Removal#EXIT}. Returning green that reaches home also exits (no wall damage).
     */
    private static void resolveArrivals(List<Circle> circles, Set<String> arriving, List<Removal> removed) {
        if (arriving.isEmpty()) {
            return;
        }
        Set<String> leaving = new HashSet<>();
        for (Circle circle : circles) {
            if (!arriving.contains(circle.getId())) {
                continue;
            }
            if (ColorEffects.isGreen(circle.getColor()) && !circle.isReturning()) {
                circle.beginReturn();
                removed.add(new Removal(circle.getId(), circle.getPlayer(), Removal.TURN,
                        circle.getX(), circle.getY(), circle.getColor(), circle.getPower()));
            } else {
                leaving.add(circle.getId());
            }
        }
        removeIds(circles, leaving, removed, Removal.EXIT);
    }

    private static void translate(List<Circle> circles, double dt) {
        if (dt <= EPS) {
            return;
        }
        for (Circle circle : circles) {
            circle.advanceMotion(dt);
        }
    }

    private static double earliestBlink(List<Circle> circles, double[] av, double[] bv) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < circles.size(); i++) {
            Circle circle = circles.get(i);
            for (int j = i + 1; j < circles.size(); j++) {
                Circle other = circles.get(j);
                if (circle.getPlayer() == other.getPlayer()) {
                    continue;
                }
                if (!circle.isBlinkReady() && !other.isBlinkReady()) {
                    continue;
                }
                circle.velocity(av);
                other.velocity(bv);
                best = Math.min(best, contactTime(circle, other, av[0], av[1], bv[0], bv[1],
                        CardTag.BLINK_TRIGGER_RADIUS));
            }
        }
        return best;
    }

    private static double earliestCollision(List<Circle> circles, double[] av, double[] bv) {
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < circles.size(); i++) {
            Circle circle = circles.get(i);
            for (int j = i + 1; j < circles.size(); j++) {
                Circle other = circles.get(j);
                if (circle.getPlayer() == other.getPlayer()) {
                    continue;
                }
                circle.velocity(av);
                other.velocity(bv);
                best = Math.min(best, collisionTime(circle, other, av[0], av[1], bv[0], bv[1]));
            }
        }
        return best;
    }

    static double collisionTime(Circle a, Circle b) {
        double[] av = new double[2];
        double[] bv = new double[2];
        a.velocity(av);
        b.velocity(bv);
        return collisionTime(a, b, av[0], av[1], bv[0], bv[1]);
    }

    private static double collisionTime(Circle a, Circle b, double avx, double avy, double bvx, double bvy) {
        return contactTime(a, b, avx, avy, bvx, bvy, a.getRadius() + b.getRadius());
    }

    private static double contactTime(Circle a, Circle b, double avx, double avy,
            double bvx, double bvy, double radius) {
        double dx = b.getX() - a.getX();
        double dy = b.getY() - a.getY();
        double dvx = bvx - avx;
        double dvy = bvy - avy;
        double c = dx * dx + dy * dy - radius * radius;
        double bb = 2 * (dx * dvx + dy * dvy);
        double aa = dvx * dvx + dvy * dvy;
        if (c <= EPS) {
            return 0;
        }
        if (aa <= EPS) {
            return Double.POSITIVE_INFINITY;
        }
        double disc = bb * bb - 4 * aa * c;
        if (disc < 0) {
            return Double.POSITIVE_INFINITY;
        }
        double t = (-bb - Math.sqrt(disc)) / (2 * aa);
        if (t < -EPS) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0, t);
    }

    /**
     * Triggers one-time blinks simultaneously for all blink-ready units with an enemy inside
     * {@link CardTag#BLINK_TRIGGER_RADIUS}.
     */
    private static boolean triggerBlinks(List<Circle> circles, List<Removal> removed) {
        List<Circle> toBlink = null;
        double reach = CardTag.BLINK_TRIGGER_RADIUS + 1e-4;
        double reachSq = reach * reach;
        for (int i = 0; i < circles.size(); i++) {
            Circle circle = circles.get(i);
            if (!circle.isBlinkReady() || circle.getHits() <= 0) {
                continue;
            }
            for (int j = 0; j < circles.size(); j++) {
                Circle other = circles.get(j);
                if (circle.getPlayer() == other.getPlayer() || other.getHits() <= 0) {
                    continue;
                }
                double dx = circle.getX() - other.getX();
                double dy = circle.getY() - other.getY();
                if (dx * dx + dy * dy <= reachSq) {
                    if (toBlink == null) {
                        toBlink = new ArrayList<>();
                    }
                    toBlink.add(circle);
                    break;
                }
            }
        }
        if (toBlink == null) {
            return false;
        }
        for (Circle circle : toBlink) {
            double fromX = circle.getX();
            double fromY = circle.getY();
            if (circle.blink(CardTag.BLINK_JUMP_DISTANCE)) {
                removed.add(new Removal(circle.getId(), circle.getPlayer(), Removal.BLINK,
                        fromX, fromY, circle.getColor(), circle.getPower()));
            }
        }
        return true;
    }

    private static double earliestArrival(List<Circle> circles) {
        double best = Double.POSITIVE_INFINITY;
        for (Circle circle : circles) {
            best = Math.min(best, circle.arrivalTime());
        }
        return best;
    }

    static double arrivalTime(Circle circle) {
        return circle.arrivalTime();
    }

    static int cell(double position) {
        return (int) Math.floor(position / FieldRules.CELL);
    }

    private static void removeCollisions(List<Circle> circles, List<Removal> removed) {
        Set<String> doomed = new HashSet<>();
        for (int i = 0; i < circles.size(); i++) {
            Circle circle = circles.get(i);
            if (circle.getHits() <= 0) {
                continue;
            }
            for (int j = i + 1; j < circles.size(); j++) {
                Circle other = circles.get(j);
                if (other.getHits() <= 0 || !overlaps(circle, other)) {
                    continue;
                }
                int hitDamage = ColorEffects.collisionHits(circle.getColor(), other.getColor());
                while (circle.getHits() > 0 && other.getHits() > 0) {
                    if (circle.takeHits(hitDamage)) {
                        doomed.add(circle.getId());
                    }
                    if (other.takeHits(hitDamage)) {
                        doomed.add(other.getId());
                    }
                }
                if (circle.getHits() <= 0) {
                    break;
                }
            }
        }
        if (doomed.isEmpty()) {
            return;
        }
        circles.removeIf(circle -> {
            if (!doomed.contains(circle.getId())) {
                return false;
            }
            removed.add(new Removal(circle.getId(), circle.getPlayer(), Removal.COLLISION,
                    circle.getX(), circle.getY(), circle.getColor(), circle.getPower()));
            return true;
        });
    }

    private static boolean overlaps(Circle a, Circle b) {
        if (a.getPlayer() == b.getPlayer()) {
            return false;
        }
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double reach = a.getRadius() + b.getRadius() + 1e-4;
        return dx * dx + dy * dy <= reach * reach;
    }

    private static void removeArrivals(List<Circle> circles, List<Removal> removed) {
        Set<String> arriving = new HashSet<>();
        for (Circle circle : circles) {
            double dx = circle.getDestX() - circle.getX();
            double dy = circle.getDestY() - circle.getY();
            if (dx * dx + dy * dy <= 1e-12) {
                arriving.add(circle.getId());
            }
        }
        resolveArrivals(circles, arriving, removed);
    }

    /** Removes circles that already overlap. Used when a card releases people onto an occupied rail. */
    public static List<Removal> resolveOverlaps(List<Circle> circles) {
        List<Removal> removed = new ArrayList<>();
        triggerBlinks(circles, removed);
        removeCollisions(circles, removed);
        return removed;
    }

    private static void removeIds(List<Circle> circles, Set<String> ids, List<Removal> removed, String reason) {
        if (ids.isEmpty()) {
            return;
        }
        circles.removeIf(circle -> {
            if (!ids.contains(circle.getId())) {
                return false;
            }
            removed.add(new Removal(circle.getId(), circle.getPlayer(), reason,
                    circle.getX(), circle.getY(), circle.getColor(), circle.getPower()));
            return true;
        });
    }
}
