package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * Directions for Grade 2 (chapter NCERT.JM2.C09, outcomes O7 and O8). Scope from the card: left, right, in front and
 * behind; the four main directions only (no north-east, no map scale). Atoms:
 * <ul>
 *   <li>{@code left-right}: what is in front of you after turning right or left (difficulty 1 and 2); from 3 also
 *       what is on your right, left or behind, turning around or turning twice, and two children face to face.</li>
 *   <li>{@code compass-directions}: a plan of a classroom with north at the top: what is just north, south, east or
 *       west of a thing; from 2 also which direction one thing is from another; from 3 also which direction is on
 *       your right, left or behind when you face one (no picture).</li>
 * </ul>
 */
final class DirectionsGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.DIRECTIONS";

    /** Clockwise from straight ahead. */
    static final List<String> SIDES = List.of("in front of you", "on your right", "behind you", "on your left");
    /** Clockwise from the top of a plan. */
    static final List<String> COMPASS = List.of("north", "east", "south", "west");

    private static final List<String> ROOM_THINGS = List.of("the blackboard", "the door", "the window",
        "the cupboard", "the bookshelf", "the clock", "the water filter", "the notice board");
    private static final List<String> PLAN_THINGS = List.of("window", "door", "desk", "shelf", "cupboard", "clock",
        "plant", "board", "bin", "mat", "water pot");
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");

    DirectionsGenerator() {
        super("directions-grade2", Map.of(SKILL, List.of("left-right", "compass-directions")), Map.of(
            "left-right", "left and right", "compass-directions", "north, south, east and west"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(SKILL));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        if (atom.equals("left-right")) {
            return d >= 3 && rng.nextInt(4) == 0 ? faceToFace(rng) : turning(d, rng);
        }
        int form = d == 1 ? 0 : rng.nextInt(d >= 3 ? 3 : 2);
        return switch (form) {
            case 0 -> whatIsThere(rng);
            case 1 -> whichDirection(rng);
            default -> facing(rng);
        };
    }

    // Left and right

    /** A quarter turn to the right is +1, to the left −1, turning around 2. */
    private static Question turning(int d, SplittableRandom rng) {
        List<String> things = new ArrayList<>(ROOM_THINGS);
        MulFacts69Generator.shuffle(things, rng);
        things = things.subList(0, 4);
        int turn;
        String how;
        if (d <= 2) {
            turn = rng.nextBoolean() ? 1 : -1;
            how = turn == 1 ? "You turn to your right." : "You turn to your left.";
        } else {
            turn = pick(rng, List.of(1, -1, 2, 2));
            how = turn == 1 ? "You turn to your right." : turn == -1 ? "You turn to your left."
                : pick(rng, List.of("You turn around to face the other way.",
                "You turn to your right, and then to your right again.",
                "You turn to your left, and then to your left again."));
        }
        int asked = d <= 2 ? 0 : rng.nextInt(4);
        String answer = things.get(Math.floorMod(asked + turn, 4));
        Map<String, String> wrong = new LinkedHashMap<>();
        if (turn != 2) {
            wrong.put(things.get(Math.floorMod(asked - turn, 4)), ErrorTags.LEFT_RIGHT_MIXED);
        }
        for (String t : things) {
            wrong.putIfAbsent(t, ErrorTags.DIRECTION_MIXED);
        }
        String stem = "You stand in your classroom. " + capital(things.get(0)) + " is in front of you, "
            + things.get(1) + " is on your right, " + things.get(2) + " is behind you and " + things.get(3)
            + " is on your left. " + how + " What is " + SIDES.get(asked) + " now?";
        return Question.choice("left-right", stem, answer, wrong,
            "Stand up and turn the same way, pointing at each thing as you go.",
            "After the turn, " + answer + " is " + SIDES.get(asked) + ".");
    }

    private static Question faceToFace(SplittableRandom rng) {
        List<String> names = new ArrayList<>(NAMES);
        MulFacts69Generator.shuffle(names, rng);
        String a = names.get(0);
        String b = names.get(1);
        String hand = rng.nextBoolean() ? "right" : "left";
        String other = hand.equals("right") ? "left" : "right";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("on " + b + "'s " + hand + " side", ErrorTags.LEFT_RIGHT_MIXED);
        wrong.put("behind " + b, ErrorTags.DIRECTION_MIXED);
        return Question.choice("left-right", a + " and " + b + " stand face to face. " + a + " holds a flag in the "
                + hand + " hand. Where is the flag, as " + b + " sees it?", "on " + b + "'s " + other
                + " side", wrong,
            "Two people facing each other have their right hands on opposite sides.",
            "Facing each other, " + a + "'s " + hand + " hand is on " + b + "'s " + other + " side.");
    }

    // North, south, east and west

    /** A plan: 9 squares, row by row from the top; some corner squares may be empty. */
    private static List<String> plan(SplittableRandom rng) {
        List<String> things = new ArrayList<>(PLAN_THINGS);
        MulFacts69Generator.shuffle(things, rng);
        List<String> cells = new ArrayList<>(things.subList(0, 9));
        for (int corner : List.of(0, 2, 6, 8)) {
            if (rng.nextInt(4) == 0) {
                cells.set(corner, null);
            }
        }
        return cells;
    }

    /** The square one step in {@code dir} (0 north, 1 east, 2 south, 3 west) from {@code cell}, or −1 off the plan. */
    static int step(int cell, int dir) {
        int r = cell / 3 + (dir == 0 ? -1 : dir == 2 ? 1 : 0);
        int c = cell % 3 + (dir == 1 ? 1 : dir == 3 ? -1 : 0);
        return r < 0 || r > 2 || c < 0 || c > 2 ? -1 : r * 3 + c;
    }

    /** The tag for answering {@code given} when {@code dir} is right: east and west swapped is a left-right mix-up. */
    private static String dirTag(int dir, int given) {
        return dir % 2 == 1 && given == (dir + 2) % 4 ? ErrorTags.LEFT_RIGHT_MIXED : ErrorTags.DIRECTION_MIXED;
    }

    /** A labelled square and a direction in which the next square is labelled too. */
    private record Pair(int from, int dir, int to) {
    }

    private static Pair pair(List<String> cells, SplittableRandom rng) {
        List<Pair> pairs = new ArrayList<>();
        for (int from = 0; from < 9; from++) {
            for (int dir = 0; dir < 4; dir++) {
                int to = step(from, dir);
                if (cells.get(from) != null && to >= 0 && cells.get(to) != null) {
                    pairs.add(new Pair(from, dir, to));
                }
            }
        }
        return pick(rng, pairs);
    }

    private static Question whatIsThere(SplittableRandom rng) {
        List<String> cells = plan(rng);
        Pair p = pair(cells, rng);
        String answer = "the " + cells.get(p.to());
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int k : List.of(2, 1, 3)) {
            int dir = (p.dir() + k) % 4;
            int cell = step(p.from(), dir);
            if (cell >= 0 && cells.get(cell) != null) {
                wrong.put("the " + cells.get(cell), dirTag(p.dir(), dir));
            }
        }
        for (String c : cells) {
            if (c != null) {
                wrong.putIfAbsent("the " + c, ErrorTags.DIRECTION_MIXED);
            }
        }
        wrong.remove("the " + cells.get(p.from()));
        Question q = Question.choice("compass-directions", "This is a plan of " + pick(rng, NAMES)
                + "'s classroom. What is just " + COMPASS.get(p.dir()) + " of the " + cells.get(p.from()) + "?",
            answer, wrong, "Find the letters N, S, E and W around the plan first.",
            capital(answer) + " is in the square just " + COMPASS.get(p.dir()) + " of the " + cells.get(p.from())
                + ".");
        return q.withDiagram(Diagrams.plan(cells));
    }

    private static Question whichDirection(SplittableRandom rng) {
        List<String> cells = plan(rng);
        Pair p = pair(cells, rng);
        String answer = COMPASS.get(p.dir());
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int k : List.of(2, 1, 3)) {
            int dir = (p.dir() + k) % 4;
            wrong.put(COMPASS.get(dir), dirTag(p.dir(), dir));
        }
        Question q = Question.choice("compass-directions", "This is a plan of " + pick(rng, NAMES)
                + "'s classroom. In which direction is the " + cells.get(p.to()) + " from the "
                + cells.get(p.from()) + "?", answer, wrong, "Find the letters N, S, E and W around the plan first.",
            "The " + cells.get(p.to()) + " is in the next square towards " + answer.substring(0, 1).toUpperCase()
                + ", so it is " + answer + " of the " + cells.get(p.from()) + ".");
        return q.withDiagram(Diagrams.plan(cells));
    }

    private static Question facing(SplittableRandom rng) {
        int faces = rng.nextInt(4);
        int side = pick(rng, List.of(1, 2, 3));
        String name = pick(rng, NAMES);
        String where = switch (side) {
            case 1 -> "on " + name + "'s right";
            case 2 -> "behind " + name;
            default -> "on " + name + "'s left";
        };
        int dir = (faces + side) % 4;
        Map<String, String> wrong = new LinkedHashMap<>();
        if (side != 2) {
            wrong.put(COMPASS.get((faces - side + 4) % 4), ErrorTags.LEFT_RIGHT_MIXED);
        }
        for (int k = 0; k < 4; k++) {
            wrong.putIfAbsent(COMPASS.get(k), ErrorTags.DIRECTION_MIXED);
        }
        return Question.choice("compass-directions", name + " stands facing " + COMPASS.get(faces)
                + ". Which direction is " + where + "?", COMPASS.get(dir), wrong,
            "Stand up, face that way, and point to your right, your left and behind you.",
            "Facing " + COMPASS.get(faces) + ", " + where + " is " + COMPASS.get(dir) + ".");
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
