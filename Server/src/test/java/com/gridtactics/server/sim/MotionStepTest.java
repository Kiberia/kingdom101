package com.gridtactics.server.sim;

import com.gridtactics.server.model.Circle;
import com.gridtactics.server.model.Removal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class MotionStepTest {

    public static void main(String[] args) throws Exception {
        straightLine();
        reachesDestination();
        headOnBothDisappear();
        neighborCellsStillCollide();
        parallelMissExits();
        laterCircleSurvives();
        sameSidePassesThrough();
        yellowSurvivesFirstHit();
        yellowVsYellowBothDie();
        yellowAceTakesTwoHitsFromYellowAndSurvives();
        yellowAceVsYellowAceBothDie();
        juggernautSurvivesOneNormalHit();
        yellowAceBeatsRedAceWithOneHitLeft();
        redMovesFaster();
        blueWavesOffCenterline();
        returningGreenCollidesWithRed();
        returningGreenCollidesWithOncomingGreen();
        blinkJumpsForwardWhenEnemyEntersRadius();
        blinkTriggersOnlyOnce();
        blueBlinkJumpsAndFlipsSinePhase180();
        mutualBlinkBothPassSymmetrically();
        blinkNearWallClampsAndExits();
        greenBlinkWorksOnReturnTrip();
        fieldFileMatchesRules();
        openingsFinish();
        System.out.println("ok");
    }

    private static void straightLine() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 0, 0, 5, 0));
        MotionStep.advance(circles);
        Circle circle = circles.get(0);
        near(circle.getX(), 0.05, 1e-9);
        near(circle.getY(), 0, 1e-9);
        near(circle.getVx(), 0.05, 1e-9);
        near(circle.getVy(), 0, 1e-9);
        for (int i = 0; i < 9; i++) {
            MotionStep.advance(circles);
        }
        near(circles.get(0).getX(), 0.5, 1e-6);
        near(circles.get(0).getY(), 0, 1e-6);
    }

    private static void reachesDestination() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 0, 1, 5, 1));
        List<Removal> removed = List.of();
        int steps = 0;
        while (!circles.isEmpty() && steps < 120) {
            removed = MotionStep.advance(circles);
            steps++;
        }
        check(circles.isEmpty(), "should arrive");
        check(steps >= 99 && steps <= 101, "steps " + steps);
        check(removed.size() == 1, "one exit");
        check(Removal.EXIT.equals(removed.get(0).reason()), removed.get(0).reason());
        near(removed.get(0).x(), 5, 1e-6);
        near(removed.get(0).y(), 1, 1e-6);
    }

    private static void headOnBothDisappear() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 2.0, 0, 5, 0));
        circles.add(Circle.between("b", 2, 2.15, 0, 0, 0));
        List<Removal> removed = MotionStep.advance(circles);
        check(circles.isEmpty(), "both circles should be gone");
        check(removed.size() == 2, "two removals");
        for (Removal removal : removed) {
            check(Removal.COLLISION.equals(removal.reason()), removal.id());
            near(removal.y(), 0, 1e-4);
            if ("a".equals(removal.id())) {
                near(removal.x(), 2.025, 1e-4);
            }
            if ("b".equals(removal.id())) {
                near(removal.x(), 2.125, 1e-4);
            }
        }
    }

    private static void neighborCellsStillCollide() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 0.49, 0, 5, 0));
        circles.add(Circle.between("b", 2, 0.55, 0, 0, 0));
        check(MotionStep.cell(0.49) + 1 == MotionStep.cell(0.55), "squares should touch");
        List<Removal> removed = MotionStep.advance(circles);
        check(circles.isEmpty(), "neighbors that overlap must both disappear");
        check(removed.size() == 2, "two collision removals");
    }

    private static void parallelMissExits() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 0, 0, 5, 0));
        circles.add(Circle.between("b", 2, 0, 0.4, 5, 0.4));
        List<Removal> removed = new ArrayList<>();
        for (int i = 0; i < FieldRules.MAX_STEPS && !circles.isEmpty(); i++) {
            removed.addAll(MotionStep.advance(circles));
        }
        check(circles.isEmpty(), "both should reach B");
        check(removed.size() == 2, "two exits");
        for (Removal removal : removed) {
            check(Removal.EXIT.equals(removal.reason()), removal.id() + " " + removal.reason());
        }
    }

    private static void laterCircleSurvives() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 2.0, 0, 5, 0));
        circles.add(Circle.between("b", 2, 2.15, 0, 0, 0));
        circles.add(Circle.between("c", 2, 3.0, 0, 0, 0));
        check(Math.abs(MotionStep.cell(2.0) - MotionStep.cell(3.0)) > 1, "c starts outside the neighbor squares");
        List<Removal> removed = MotionStep.advance(circles);
        check(circles.size() == 1 && "c".equals(circles.get(0).getId()), "only the later circle remains");
        check(removed.size() == 2, "the head-on pair is removed");
    }

    private static void sameSidePassesThrough() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a", 1, 2.0, 0, 5, 0));
        circles.add(Circle.between("b", 1, 2.15, 0, 0, 0));
        List<Removal> removed = MotionStep.advance(circles);
        check(circles.size() == 2, "same side does not collide");
        check(removed.isEmpty(), "no removal");
    }

    private static void yellowSurvivesFirstHit() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("y", 1, 2.0, 0, 5, 0, "yellow"));
        circles.add(Circle.between("e", 2, 2.1, 0, 0, 0, "red"));
        check(circles.get(0).getHits() == 2, "yellow starts with two hits");
        List<Removal> removed = MotionStep.advance(circles);
        check(circles.size() == 1 && "y".equals(circles.get(0).getId()), "yellow remains");
        check(circles.get(0).getHits() == 1, "one hit left");
        check(removed.size() == 1 && "e".equals(removed.get(0).id()), "enemy removed");
    }

    private static void yellowVsYellowBothDie() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("y1", 1, 2.0, 0, 5, 0, "yellow"));
        circles.add(Circle.between("y2", 2, 2.1, 0, 0, 0, "yellow"));
        List<Removal> removed = MotionStep.advance(circles);
        check(circles.isEmpty(), "both yellows gone");
        check(removed.size() == 2, "two collision removals");
    }

    private static void redMovesFaster() {
        List<Circle> red = new ArrayList<>();
        List<Circle> plain = new ArrayList<>();
        red.add(Circle.between("r", 1, 0, 0, 12, 0, "red"));
        plain.add(Circle.between("p", 1, 0, 0, 12, 0, "green"));
        MotionStep.advance(red, 1);
        MotionStep.advance(plain, 1);
        check(red.get(0).getX() > plain.get(0).getX() + 1e-6, "red outruns green");
        near(red.get(0).getX(), FieldRules.STEP * ColorEffects.RED_SPEED, 1e-9);
    }

    private static void blueWavesOffCenterline() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("b", 1, 0, 0, 12, 0, "blue"));
        MotionStep.advance(circles, 60);
        Circle blue = circles.get(0);
        check(Math.abs(blue.getY()) > 0.05, "blue leaves the centerline");
        check(Math.abs(blue.getY()) <= ColorEffects.BLUE_AMPLITUDE + 1e-6, "within amplitude");
    }

    private static void returningGreenCollidesWithRed() {
        List<Circle> circles = new ArrayList<>();
        Circle green = Circle.between("g", 1, 6, 0, 12, 0, "green");
        check(green.beginReturn(), "headed home");
        circles.add(green);
        circles.add(Circle.between("r", 2, 5.9, 0, 0, 0, "red"));
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.isEmpty(), "both die on contact");
        check(removed.stream().anyMatch(r -> "g".equals(r.id()) && Removal.COLLISION.equals(r.reason())),
                "green collision");
        check(removed.stream().anyMatch(r -> "r".equals(r.id()) && Removal.COLLISION.equals(r.reason())),
                "red collision");
    }

    private static void returningGreenCollidesWithOncomingGreen() {
        List<Circle> circles = new ArrayList<>();
        Circle homebound = Circle.between("home", 1, 6, 0, 12, 0, "green");
        check(homebound.beginReturn(), "returning");
        circles.add(homebound);
        circles.add(Circle.between("out", 2, 5.9, 0, 0, 0, "green"));
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.isEmpty(), "head-on greens wipe");
        check(removed.size() >= 2, "both removed");
        for (Removal removal : removed) {
            check(Removal.COLLISION.equals(removal.reason()), removal.id());
        }
    }

    private static void yellowAceTakesTwoHitsFromYellowAndSurvives() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("ace", 1, 0, 0, 12, 0, "yellow", ColorEffects.YELLOW_ACE_HITS, ColorEffects.ACE_POWER));
        circles.add(Circle.between("plain", 2, 0.25, 0, 0, 0, "yellow"));
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.size() == 1 && "ace".equals(circles.get(0).getId()), "yellow ace survives normal yellow");
        check(circles.get(0).getHits() == 1, "normal yellow deals 2 hits leaving 1");
        check(removed.size() == 1 && "plain".equals(removed.get(0).id()), "normal yellow dies");
    }

    private static void yellowAceVsYellowAceBothDie() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("a1", 1, 0, 0, 12, 0, "yellow", ColorEffects.YELLOW_ACE_HITS, ColorEffects.ACE_POWER));
        circles.add(Circle.between("a2", 2, 0.25, 0, 0, 0, "yellow", ColorEffects.YELLOW_ACE_HITS, ColorEffects.ACE_POWER));
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.isEmpty(), "two yellow aces kill each other");
        check(removed.size() == 2, "both removed");
    }

    private static void juggernautSurvivesOneNormalHit() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("ace", 1, 0, 0, 12, 0, "red", ColorEffects.ACE_HITS, ColorEffects.ACE_POWER));
        circles.add(Circle.between("plain", 2, 0.25, 0, 0, 0, "red"));
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.size() == 1 && "ace".equals(circles.get(0).getId()), "red ace survives one hit");
        check(circles.get(0).getHits() == 1, "one hit remaining");
        check(removed.size() == 1 && "plain".equals(removed.get(0).id()), "normal red dies");
    }

    private static void yellowAceBeatsRedAceWithOneHitLeft() {
        List<Circle> circles = new ArrayList<>();
        circles.add(Circle.between("y", 1, 0, 0, 12, 0, "yellow", ColorEffects.YELLOW_ACE_HITS, ColorEffects.ACE_POWER));
        circles.add(Circle.between("r", 2, 0.25, 0, 0, 0, "red", ColorEffects.ACE_HITS, ColorEffects.ACE_POWER));
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.size() == 1 && "y".equals(circles.get(0).getId()), "yellow ace outlasts red ace");
        check(circles.get(0).getHits() == 1, "3 vs 2 leaves 1 hit");
        check(removed.size() == 1 && "r".equals(removed.get(0).id()), "red ace dies");
    }

    private static void blinkJumpsForwardWhenEnemyEntersRadius() {
        List<Circle> circles = new ArrayList<>();
        Circle jumper = Circle.between("j", 1, 4.0, 0, 12, 0, "red", 1, 1.0, true);
        Circle enemy = Circle.between("e", 2, 4.45, 0, 0, 0, "red");
        circles.add(jumper);
        circles.add(enemy);
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.size() == 2, "jumper dodged collision");
        check(!jumper.isBlinkReady(), "blink consumed");
        check(jumper.getX() > enemy.getX() + 0.2, "jumper leaped 0.5 past enemy");
        check(removed.size() == 1 && Removal.BLINK.equals(removed.get(0).reason())
                && "j".equals(removed.get(0).id()), "single blink removal event");
    }

    private static void blinkTriggersOnlyOnce() {
        List<Circle> circles = new ArrayList<>();
        Circle jumper = Circle.between("j", 1, 4.0, 0, 12, 0, "red", 1, 1.0, true);
        Circle first = Circle.between("e1", 2, 4.25, 0, 0, 0, "red");
        Circle second = Circle.between("e2", 2, 5.2, 0, 0, 0, "red");
        circles.add(jumper);
        circles.add(first);
        circles.add(second);
        List<Removal> removed = MotionStep.advance(circles, 12);
        check(removed.stream().filter(r -> Removal.BLINK.equals(r.reason())).count() == 1,
                "blink fired only once");
        check(removed.stream().anyMatch(r -> "j".equals(r.id()) && Removal.COLLISION.equals(r.reason())),
                "second enemy kills jumper normally");
        check(removed.stream().anyMatch(r -> "e2".equals(r.id()) && Removal.COLLISION.equals(r.reason())),
                "second enemy dies in clash");
        check(circles.size() == 1 && "e1".equals(circles.get(0).getId()), "first enemy survived untouched");
    }

    private static void blueBlinkJumpsAndFlipsSinePhase180() {
        List<Circle> circles = new ArrayList<>();
        Circle blue = Circle.between("b", 1, 0, 0, 12, 0, "blue", 1, 1.0, true);
        // Move to u = 0.25 (traveled = 3.0), where sin(2*pi*0.25) = +1 -> y = +0.25
        MotionStep.advance(List.of(blue), 60);
        near(blue.getX(), 3.0, 1e-6);
        near(blue.getY(), ColorEffects.BLUE_AMPLITUDE, 1e-6);
        check(blue.isBlinkReady(), "still blink-ready before enemy appears");

        // Place an enemy right inside 0.25 radius at (3.2, 0.25)
        Circle enemy = Circle.between("e", 2, 3.2, ColorEffects.BLUE_AMPLITUDE, 0, ColorEffects.BLUE_AMPLITUDE, "red");
        circles.add(blue);
        circles.add(enemy);
        List<Removal> removed = MotionStep.advance(circles, 0.01);
        check(!blue.isBlinkReady(), "blue blink fired");
        near(blue.getBluePhase(), Math.PI, 1e-9);
        // Traveled jumped by ~0.5 (from 3.0 to ~3.5), sine inverted to negative y!
        check(blue.getX() >= 3.49 && blue.getX() <= 3.55, "blue jumped ~0.5 along path: " + blue.getX());
        double expectedY = ColorEffects.BLUE_AMPLITUDE * Math.sin(2 * Math.PI * (blue.getX() / 12.0) + Math.PI);
        near(blue.getY(), expectedY, 1e-3);
        check(blue.getY() < -0.2, "blue sine inverted to opposite side: " + blue.getY());
        check(removed.stream().anyMatch(r -> "b".equals(r.id()) && Removal.BLINK.equals(r.reason())),
                "blink event for blue");

        // Continue blue alone to destination and verify it reaches (12, 0) cleanly
        List<Circle> solo = new ArrayList<>(List.of(blue));
        List<Removal> finish = MotionStep.advance(solo, 200);
        check(solo.isEmpty(), "blue exited cleanly");
        check(finish.size() == 1 && Removal.EXIT.equals(finish.get(0).reason()), "blue exit");
        near(finish.get(0).x(), 12.0, 1e-6);
        near(finish.get(0).y(), 0.0, 1e-6);
    }

    private static void mutualBlinkBothPassSymmetrically() {
        List<Circle> circles = new ArrayList<>();
        Circle a = Circle.between("a", 1, 5.0, 0, 12, 0, "red", 1, 1.0, true);
        Circle b = Circle.between("b", 2, 5.4, 0, 0, 0, "red", 1, 1.0, true);
        circles.add(a);
        circles.add(b);
        List<Removal> removed = MotionStep.advance(circles, 4);
        check(circles.size() == 2, "both jacks survive mutual blink");
        check(!a.isBlinkReady() && !b.isBlinkReady(), "both blinks spent");
        check(a.getX() > 5.4 && b.getX() < 5.0, "both passed cleanly");
        check(removed.stream().filter(r -> Removal.BLINK.equals(r.reason())).count() == 2,
                "both emitted blink");
    }

    private static void blinkNearWallClampsAndExits() {
        List<Circle> circles = new ArrayList<>();
        Circle jumper = Circle.between("j", 1, 11.65, 0, 12, 0, "red", 1, 1.0, true);
        Circle enemy = Circle.between("e", 2, 11.80, 0, 0, 0, "red");
        circles.add(jumper);
        circles.add(enemy);
        List<Removal> removed = MotionStep.advance(circles, 1);
        check(removed.stream().anyMatch(r -> "j".equals(r.id()) && Removal.BLINK.equals(r.reason())),
                "blink triggered near wall");
        check(removed.stream().anyMatch(r -> "j".equals(r.id()) && Removal.EXIT.equals(r.reason())),
                "clamped to destination and exited");
        check(circles.size() == 1 && "e".equals(circles.get(0).getId()), "enemy untouched");
    }

    private static void greenBlinkWorksOnReturnTrip() {
        Circle outbound = Circle.between("g", 1, 0, 0, 12, 0, "green", 1, 1.0, true);
        List<Circle> solo = new ArrayList<>(List.of(outbound));
        MotionStep.advance(solo, 240);
        check(outbound.isReturning() && outbound.isBlinkReady(), "reached enemy wall with blink unused");
        Circle interceptor = Circle.between("e", 2, 11.8, 0, 0, 0, "red");
        List<Circle> circles = new ArrayList<>(List.of(outbound, interceptor));
        List<Removal> removed = MotionStep.advance(circles, 1);
        check(!outbound.isBlinkReady(), "green blinked on return trip");
        check(outbound.getX() < 11.6, "green leaped 0.5 toward home: " + outbound.getX());
        check(removed.stream().anyMatch(r -> "g".equals(r.id()) && Removal.BLINK.equals(r.reason())),
                "green return blink event");
    }

    private static void fieldFileMatchesRules() throws Exception {
        String json = Files.readString(Path.of("shared", "field.json"));
        contains(json, "\"minX\": 0");
        contains(json, "\"maxX\": 12");
        contains(json, "\"minY\": -3");
        contains(json, "\"maxY\": 3");
        contains(json, "\"destMinY\": -2.5");
        contains(json, "\"destMaxY\": 2.5");
        contains(json, "\"radius\": 0.05");
        contains(json, "\"step\": 0.05");
        contains(json, "\"speed\": 0.4");
        contains(json, "\"fastSpeed\": 1.8");
        contains(json, "\"marchMs\": 5000");
        contains(json, "\"decelMs\": 3000");
        contains(json, "\"cell\": 0.5");
        contains(json, "\"unitsPerPlayer\": 4");
        contains(json, "\"stepMs\": 250");
        contains(json, "\"gateY\": [-2, 0, 2]");
        contains(json, "\"waveGapMs\": 250");
        contains(json, "\"redSpeed\": 1.5");
        contains(json, "\"greenHeal\": 1");
        contains(json, "\"yellowExitDamage\": 0.5");
        contains(json, "\"yellowHits\": 2");
        contains(json, "\"yellowVsYellowHits\": 2");
        contains(json, "\"aceHits\": 2");
        contains(json, "\"yellowAceHits\": 3");
        contains(json, "\"acePower\": 3");
        contains(json, "\"sixBonusDamage\": 0.5");
        contains(json, "\"blueAmplitude\": 0.25");
        check(FieldRules.MIN_X == 0 && FieldRules.MAX_X == 12, "x");
        check(ColorEffects.RED_SPEED == 1.5, "red");
        check(ColorEffects.GREEN_HEAL == 1.0, "green");
        check(ColorEffects.YELLOW_EXIT_DAMAGE == 0.5 && ColorEffects.YELLOW_HITS == 2, "yellow");
        check(ColorEffects.YELLOW_VS_YELLOW_HITS == 2, "yellow vs yellow");
        check(ColorEffects.ACE_HITS == 2 && ColorEffects.YELLOW_ACE_HITS == 3 && ColorEffects.ACE_POWER == 3.0, "ace");
        check(ColorEffects.SIX_DAMAGE_BONUS == 0.5, "six bonus");
        check(ColorEffects.BLUE_AMPLITUDE == 0.25, "blue");
        check(FieldRules.MIN_Y == -3 && FieldRules.MAX_Y == 3, "y");
        check(FieldRules.DEST_MIN_Y == -2.5 && FieldRules.DEST_MAX_Y == 2.5, "dest y");
        check(FieldRules.RADIUS == 0.05, "radius");
        check(FieldRules.STEP == 0.05, "step");
        check(FieldRules.SPEED == 0.4, "speed");
        check(FieldRules.THINK_SPEED == 0.01, "think crawl");
        check(FieldRules.FAST_SPEED == 1.8, "fast");
        check(FieldRules.MARCH_MS == 5000L, "march ms");
        check(FieldRules.STEP_MS == 250, "step ms");
        check(Math.abs(FieldRules.STEP / (FieldRules.STEP_MS / 1000.0) - 0.2) < 1e-9, "one step per tick");
        check(FieldRules.CELL == 0.5, "cell");
        check(FieldRules.UNITS_PER_PLAYER == 4, "count");
        check(FieldRules.GATE_COUNT == 3, "gates");
        check(FieldRules.WAVE_GAP_MS == 250 && FieldRules.WAVE_GAP_STEPS == 1, "wave");
    }

    private static void openingsFinish() {
        int player1 = 0;
        int player2 = 0;
        int draws = 0;
        int collisions = 0;
        for (int n = 0; n < 300; n++) {
            List<Circle> circles = new ArrayList<>();
            CircleSpawner.spawn("room-" + n, circles);
            check(circles.size() == 8, "eight circles");
            assertOpening(circles);
            int removed = 0;
            String winner = null;
            for (int step = 1; step <= FieldRules.MAX_STEPS; step++) {
                List<Removal> gone = MotionStep.advance(circles);
                removed += gone.size();
                for (Removal removal : gone) {
                    if (Removal.COLLISION.equals(removal.reason())) {
                        collisions++;
                    }
                }
                winner = MatchEnd.winner(circles);
                if (winner != null) {
                    break;
                }
            }
            check(winner != null, "match did not finish: room-" + n);
            check(removed + circles.size() == 8, "lost a circle");
            if ("1".equals(winner)) {
                player1++;
            } else if ("2".equals(winner)) {
                player2++;
            } else {
                draws++;
            }
        }
        System.out.println("openings p1=" + player1 + " p2=" + player2 + " draw=" + draws
                + " collisions=" + collisions);
        check(collisions > 0, "expected collisions");
        check(player1 > 0 && player2 > 0, "both sides should be able to win");
    }

    private static void assertOpening(List<Circle> circles) {
        for (Circle circle : circles) {
            check(circle.getRadius() == FieldRules.RADIUS, "radius");
            check(circle.getY() >= FieldRules.MIN_Y && circle.getY() < FieldRules.MAX_Y, "start y");
            check(circle.getDestY() >= FieldRules.MIN_Y && circle.getDestY() < FieldRules.MAX_Y, "dest y");
            double speed = Math.hypot(circle.getVx(), circle.getVy());
            near(speed, FieldRules.STEP, 1e-9);
            if (circle.getPlayer() == 1) {
                near(circle.getX(), FieldRules.MIN_X, 1e-9);
                near(circle.getDestX(), FieldRules.MAX_X, 1e-9);
                check(circle.getVx() > 0, "player 1 faces player 2");
            } else {
                near(circle.getX(), FieldRules.MAX_X, 1e-9);
                near(circle.getDestX(), FieldRules.MIN_X, 1e-9);
                check(circle.getVx() < 0, "player 2 faces player 1");
            }
        }
        for (int i = 0; i < circles.size(); i++) {
            for (int j = i + 1; j < circles.size(); j++) {
                Circle a = circles.get(i);
                Circle b = circles.get(j);
                double dx = a.getX() - b.getX();
                double dy = a.getY() - b.getY();
                double reach = a.getRadius() + b.getRadius();
                check(dx * dx + dy * dy > reach * reach, "spawn overlap");
            }
        }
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
