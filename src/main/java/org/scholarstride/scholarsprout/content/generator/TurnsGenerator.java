package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams.AngleKind;
import org.scholarstride.scholarsprout.content.diagram.TurnDiagrams.Point;
import org.scholarstride.scholarsprout.content.generator.Fractions.F;

/**
 * Turns and angles for Grade 5 (chapter NCERT.MM5.C03, docs#60). Scope from the card: angles as fractions of a turn
 * (halves, quarters, sixths, eighths and twelfths, and sums of two of them); never degrees, a protractor or reflex
 * angles; the four main directions. Atoms:
 * <ul>
 *   <li>{@code M.GEO.TURNS}: {@code name-turn}, {@code fraction-of-turn}, {@code add-turns}, {@code clock-turn} (the
 *       minute hand), {@code clockwise-anticlockwise} and {@code facing-after-turn}.</li>
 *   <li>{@code M.GEO.ANGLES}: {@code right-angle}, {@code acute}, {@code obtuse} and {@code straight}, named from two
 *       straws, a fraction of a turn, the hands of a clock, or the corners of a shape.</li>
 * </ul>
 */
final class TurnsGenerator extends ChapterGenerator {

    static final String TURNS = "M.GEO.TURNS";
    static final String ANGLES = "M.GEO.ANGLES";

    /** Turns by quarters: index 1 to 4. */
    private static final List<String> QUARTERS = List.of("", "quarter turn", "half turn", "three-quarter turn",
        "full turn");
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> COMPASS = DirectionsGenerator.COMPASS;
    private static final List<String> TIMES = List.of("", "one right angle", "two right angles", "three right angles");

    /** Two fractions of a turn with different parts, one kind of part fitting into the other. */
    private static final List<int[]> PART_PAIRS = List.of(new int[] {2, 4}, new int[] {2, 6}, new int[] {2, 8},
        new int[] {2, 12}, new int[] {4, 8}, new int[] {4, 12}, new int[] {6, 12});

    private static final Map<AngleKind, String> ANGLE_NAMES = Map.of(AngleKind.RIGHT, "right angle",
        AngleKind.ACUTE, "acute angle", AngleKind.OBTUSE, "obtuse angle", AngleKind.STRAIGHT, "straight angle");
    private static final Map<AngleKind, String> ANGLE_RULES = Map.of(
        AngleKind.RIGHT, "A quarter turn makes a right angle.",
        AngleKind.ACUTE, "Less than a quarter turn makes an acute angle.",
        AngleKind.OBTUSE, "More than a quarter turn but less than a half turn makes an obtuse angle.",
        AngleKind.STRAIGHT, "A half turn makes a straight angle.");
    private static final Map<AngleKind, List<String>> ANGLE_TURNS = Map.of(
        AngleKind.RIGHT, List.of("1/4", "2/8", "3/12"),
        AngleKind.ACUTE, List.of("1/8", "1/6", "1/12", "2/12"),
        AngleKind.OBTUSE, List.of("3/8", "2/6", "4/12", "5/12"),
        AngleKind.STRAIGHT, List.of("1/2", "2/4", "3/6", "4/8", "6/12"));
    private static final Map<AngleKind, List<Integer>> ANGLE_HOURS = Map.of(
        AngleKind.RIGHT, List.of(3, 9), AngleKind.ACUTE, List.of(1, 2, 10, 11),
        AngleKind.OBTUSE, List.of(4, 5, 7, 8), AngleKind.STRAIGHT, List.of(6));

    /** Shapes whose corners all point outwards and are clearly square, narrower or wider. */
    private static final List<List<Point>> SHAPES = List.of(
        shape(0, 0, 0, 3, 4, 3), shape(0, 3, 3, 3, 7, 0), shape(0, 4, 4, 4, 2, 0),
        shape(0, 0, 5, 0, 5, 3, 0, 3), shape(0, 0, 3, 0, 5, 3, 0, 3), shape(1.5, 0, 5.5, 0, 4, 3, 0, 3),
        shape(2, 0, 4, 2, 2, 8, 0, 2), shape(0, 2, 2, 0.8, 4, 2, 4, 5, 0, 5));

    TurnsGenerator() {
        super("turns-angles-grade5", Map.of(
            TURNS, List.of("name-turn", "fraction-of-turn", "add-turns", "clock-turn", "clockwise-anticlockwise",
                "facing-after-turn"),
            ANGLES, List.of("right-angle", "acute", "obtuse", "straight")), Map.of(
            "name-turn", "quarter, half and full turns", "fraction-of-turn", "fractions of a turn",
            "add-turns", "adding turns", "clock-turn", "turns of the minute hand",
            "clockwise-anticlockwise", "clockwise and anti-clockwise", "facing-after-turn", "where you face after a turn",
            "right-angle", "right angles", "acute", "acute angles", "obtuse", "obtuse angles",
            "straight", "straight angles"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(ANGLES)) {
            return pick(rng, atoms(ANGLES));
        }
        return pick(rng, d == 1 ? List.of("name-turn", "fraction-of-turn", "clock-turn", "facing-after-turn")
            : d == 2 ? atoms(TURNS)
            : List.of("fraction-of-turn", "add-turns", "clock-turn", "clockwise-anticlockwise", "facing-after-turn"));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "name-turn" -> d >= 2 && rng.nextBoolean() ? turnsTogether(rng) : nameTurn(rng);
            case "fraction-of-turn" -> fractionOfTurn(d, rng);
            case "add-turns" -> addTurns(d, rng);
            case "clock-turn" -> switch (rng.nextInt(d == 1 ? 2 : 3)) {
                case 0 -> clockTurnName(d, rng);
                case 1 -> clockMinutes(d, rng);
                default -> clockLands(d, rng);
            };
            case "clockwise-anticlockwise" -> rng.nextBoolean() ? whichWay(rng) : clockNumber(d, rng);
            case "facing-after-turn" -> facing(d, rng);
            case "right-angle" -> angle(atom, AngleKind.RIGHT, d, rng);
            case "acute" -> angle(atom, AngleKind.ACUTE, d, rng);
            case "obtuse" -> angle(atom, AngleKind.OBTUSE, d, rng);
            default -> angle(atom, AngleKind.STRAIGHT, d, rng);
        };
    }

    // Turns

    private static Map<String, String> otherTurns(int k) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 1; i <= 4; i++) {
            if (i != k) {
                wrong.put("a " + QUARTERS.get(i), ErrorTags.TURN_SIZE_MIXED);
            }
        }
        return wrong;
    }

    private static Question nameTurn(SplittableRandom rng) {
        int k = between(rng, 1, 4);
        String thing = pick(rng, List.of("a giant wheel", "a toy windmill", "a game spinner", "a tap handle"));
        return Question.choice("name-turn", "The arrow on " + thing + " started at the top. The curved arrow shows how it "
                + "moved. What turn did it make?", "a " + QUARTERS.get(k), otherTurns(k),
            "The circle has 4 equal parts. Count how many of them the arrow went through.",
            "It went through " + k + " of the 4 equal parts. That is a " + QUARTERS.get(k) + ".")
            .withDiagram(TurnDiagrams.turn(4, k, rng.nextBoolean()));
    }

    /** Two or more turns the same way, never past a full turn. */
    private static Question turnsTogether(SplittableRandom rng) {
        List<Integer> parts = pick(rng, List.of(List.of(1, 1), List.of(1, 1, 1), List.of(1, 2), List.of(2, 1),
            List.of(2, 2), List.of(3, 1), List.of(1, 3), List.of(1, 1, 2)));
        int total = parts.stream().mapToInt(Integer::intValue).sum();
        String name = pick(rng, NAMES);
        List<String> said = parts.stream().map(p -> "a " + QUARTERS.get(p)).toList();
        return Question.choice("name-turn", name + " spins in a statue game: " + String.join(", then ", said)
                + ", always the same way. What single turn is that altogether?", "a " + QUARTERS.get(total),
            otherTurns(total), "Stand up and make the turns one after another. Where do you face at the end?",
            "Together they make a " + QUARTERS.get(total) + ".");
    }

    private static Question fractionOfTurn(int d, SplittableRandom rng) {
        int parts = pick(rng, d == 1 ? List.of(6, 8) : List.of(6, 8, 12));
        int k = between(rng, 1, parts - 1);
        F right = new F(k, parts);
        Map<String, String> wrong = new LinkedHashMap<>();
        addFraction(wrong, right, parts - k, parts, ErrorTags.TURN_PARTS_MISCOUNTED);
        addFraction(wrong, right, k + 1, parts, ErrorTags.TURN_PARTS_MISCOUNTED);
        addFraction(wrong, right, k - 1, parts, ErrorTags.TURN_PARTS_MISCOUNTED);
        addFraction(wrong, right, k, parts == 6 ? 8 : parts == 8 ? 12 : 8, ErrorTags.FRAC_PIECE_SIZE_IGNORED);
        return Question.choice("fraction-of-turn", "A paper circle is folded into " + parts + " equal parts. The arrow "
                + "started at the top and turned as the curved arrow shows. What fraction of a full turn did it make?",
            right.text(), wrong,
            "Count the parts the arrow went through, following the curved arrow. All the parts together are 1 full turn.",
            "It went through " + k + " of the " + parts + " equal parts, so it made " + right.text() + " of a turn.")
            .withDiagram(TurnDiagrams.turn(parts, k, d <= 2 || rng.nextBoolean()));
    }

    private static Question addTurns(int d, SplittableRandom rng) {
        int x;
        int y;
        int a;
        int b;
        if (d <= 2) {
            x = pick(rng, List.of(6, 8, 12));
            y = x;
            a = between(rng, 1, x - 2);
            b = between(rng, 1, x - 1 - a);
        } else {
            do {
                int[] pair = pick(rng, PART_PAIRS);
                x = pair[0];
                y = pair[1];
                a = between(rng, 1, x - 1);
                b = between(rng, 1, y - 1);
            } while (a * (y / x) + b >= y);
        }
        int same = a * (y / x);
        F right = new F(same + b, y);
        Map<String, String> wrong = new LinkedHashMap<>();
        addFraction(wrong, right, a + b, x + y, ErrorTags.FRAC_ADDED_DENOMINATORS);
        if (x != y) {
            addFraction(wrong, right, a + b, y, ErrorTags.FRAC_PIECE_SIZE_IGNORED);
        }
        addFraction(wrong, right, same + b + 1, y, ErrorTags.OFF_BY_ONE);
        addFraction(wrong, right, same + b - 1, y, ErrorTags.OFF_BY_ONE);
        String first = Fractions.text(a, x);
        String second = Fractions.text(b, y);
        if (rng.nextBoolean()) {
            String swap = first;
            first = second;
            second = swap;
        }
        String explanation = x == y ? first + " + " + second + " = " + right.text() + " of a turn."
            : Fractions.text(a, x) + " of a turn is the same as " + Fractions.text(same, y) + " of a turn, and "
                + Fractions.text(same, y) + " + " + Fractions.text(b, y) + " = " + right.text() + ".";
        String thing = pick(rng, List.of("wheel", "windmill", "spinner", "fan blade", "giant wheel"));
        return Question.choice("add-turns", "A " + thing + " makes " + first + " of a turn, and then " + second
                + " of a turn more the same way. How much of a turn is that altogether?", right.text(), wrong,
            x == y ? "The parts are all the same size, so count how many there are."
                : "First write both turns with parts of the same size.", explanation);
    }

    /** Adds n/d as a wrong answer unless it is 0, more than 1, or worth the same as the right one. */
    private static void addFraction(Map<String, String> wrong, F right, int n, int d, String tag) {
        if (n >= 1 && n <= d && !new F(n, d).sameValue(right)) {
            wrong.putIfAbsent(Fractions.text(n, d), tag);
        }
    }

    // The minute hand: a turn is a number of steps of 5 minutes, 12 to a full turn.

    private static String clockWords(int steps) {
        return switch (steps) {
            case 1 -> "1/12 of a turn";
            case 2 -> "1/6 of a turn";
            default -> "a " + QUARTERS.get(steps / 3);
        };
    }

    private static int clockSteps(int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of(3, 6, 12) : d == 2 ? List.of(1, 3, 6, 9, 12) : List.of(1, 2, 3, 6, 9, 12));
    }

    private static int landing(int from, int steps) {
        return Math.floorMod(from + steps - 1, 12) + 1;
    }

    private static Question clockTurnName(int d, SplittableRandom rng) {
        int steps = clockSteps(d, rng);
        int from = d == 1 ? 12 : between(rng, 1, 12);
        int to = landing(from, steps);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int s : List.of(1, 3, 6, 9, 12)) {
            if (s != steps) {
                wrong.put(clockWords(s), ErrorTags.TURN_SIZE_MIXED);
            }
        }
        return Question.choice("clock-turn", "The minute hand moves from " + from
                + (steps == 12 ? " all the way round to " + to + " again" : " to " + to)
                + ". What turn does it make?", clockWords(steps), wrong,
            "There are 12 equal steps around a clock face. Count the steps the hand moves.",
            "It moves " + count(steps, "step", "steps") + " out of 12. That is " + clockWords(steps) + ".")
            .withDiagram(TurnDiagrams.clockTurn(from, to));
    }

    private static Question clockMinutes(int d, SplittableRandom rng) {
        int steps = clockSteps(d, rng);
        int minutes = steps * 5;
        Mistakes wrong = new Mistakes(minutes, 1, 60);
        wrong.add(steps, ErrorTags.CLOCK_NUMBER_AS_MINUTES);
        for (int s : List.of(3, 6, 9, 12, 1)) {
            wrong.add(s * 5, ErrorTags.TURN_SIZE_MIXED);
        }
        String thing = pick(rng, List.of("a kitchen clock", "the school clock", "a station clock", "a wall clock"));
        return Question.number("clock-turn", "The minute hand of " + thing + " makes " + clockWords(steps)
                + ". How many minutes pass?", minutes, wrong,
            "Count in fives, one jump for each number the hand passes.",
            "The hand moves past " + count(steps, "number", "numbers") + ", and " + steps + " × 5 = " + minutes
                + " minutes.");
    }

    private static Question clockLands(int d, SplittableRandom rng) {
        int steps = pick(rng, d <= 2 ? List.of(3, 6) : List.of(1, 2, 3, 6, 9));
        int from = between(rng, 1, 12);
        int to = landing(from, steps);
        Mistakes wrong = new Mistakes(to, 1, 12).add(landing(from, -steps), ErrorTags.CLOCKWISE_MIXED);
        for (int s : List.of(3, 6, 9)) {
            wrong.add(landing(from, s), ErrorTags.TURN_SIZE_MIXED);
        }
        return Question.number("clock-turn", "The minute hand points to " + from + ". It moves on by "
                + clockWords(steps) + ". Which number does it point to now?", to, wrong,
            "How many numbers does the hand pass in a full turn? How many does it pass in this turn?",
            "The turn passes " + count(steps, "number", "numbers") + ". From " + from + " the hand gets to " + to + ".");
    }

    // Clockwise and anti-clockwise

    private static String way(boolean clockwise) {
        return clockwise ? "clockwise" : "anti-clockwise";
    }

    private static Question whichWay(SplittableRandom rng) {
        int k = between(rng, 1, 3);
        boolean cw = rng.nextBoolean();
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 1; i <= 3; i++) {
            for (boolean w : new boolean[] {true, false}) {
                if (i != k || w != cw) {
                    wrong.put("a " + QUARTERS.get(i) + " " + way(w),
                        i == k ? ErrorTags.CLOCKWISE_MIXED : ErrorTags.TURN_SIZE_MIXED);
                }
            }
        }
        String answer = "a " + QUARTERS.get(k) + " " + way(cw);
        String thing = pick(rng, List.of("jar lid", "tap", "door key", "nut", "game spinner"));
        return Question.choice("clockwise-anticlockwise", "The arrow on a " + thing + " started at the top. The curved arrow "
                + "shows how it moved. Which turn did it make?", answer, wrong,
            "Think of the way the hands of a clock move from the top. Did the arrow go that way or the other way?",
            "It went through " + k + " of the 4 equal parts, " + (cw ? "the same way as" : "the opposite way to")
                + " the hands of a clock. That is " + answer + ".")
            .withDiagram(TurnDiagrams.turn(4, k, cw));
    }

    private static Question clockNumber(int d, SplittableRandom rng) {
        int k = d <= 2 ? 1 : pick(rng, List.of(1, 3));
        boolean cw = rng.nextInt(3) == 0;
        int from = d <= 2 ? pick(rng, List.of(3, 6, 9, 12)) : between(rng, 1, 12);
        int to = landing(from, cw ? 3 * k : -3 * k);
        Mistakes wrong = new Mistakes(to, 1, 12).add(landing(from, cw ? -3 * k : 3 * k), ErrorTags.CLOCKWISE_MIXED)
            .add(landing(from, 6), ErrorTags.TURN_SIZE_MIXED).add(from, ErrorTags.TURN_SIZE_MIXED);
        return Question.number("clockwise-anticlockwise", "The hand of a toy clock points to " + from + ". "
                + pick(rng, NAMES) + " moves it a " + QUARTERS.get(k) + " " + way(cw)
                + ". Which number does it point to now?", to, wrong,
            "Cut the clock face into quarters in your mind. Clock hands move clockwise.",
            "The hand passes " + 3 * k + " numbers, " + (cw ? "going forward" : "going back") + ". From " + from
                + " it gets to " + to + ".");
    }

    private static Question facing(int d, SplittableRandom rng) {
        String name = pick(rng, NAMES);
        int start = rng.nextInt(4);
        int turns = d >= 4 ? 2 : 1;
        int right = 0;
        List<String> said = new ArrayList<>();
        for (int i = 0; i < turns; i++) {
            int n = between(rng, 1, d <= 2 ? 2 : 3);
            boolean cw = rng.nextBoolean();
            right += cw ? n : -n;
            boolean clockWords = d >= 2 && rng.nextBoolean();
            said.add("turns " + (clockWords ? way(cw) : cw ? "to the right" : "to the left") + " through "
                + TIMES.get(n));
        }
        int end = Math.floorMod(start + right, 4);
        Map<String, String> wrong = new LinkedHashMap<>();
        int mirrored = Math.floorMod(start - right, 4);
        if (mirrored != end) {
            wrong.put(COMPASS.get(mirrored), ErrorTags.CLOCKWISE_MIXED);
        }
        for (int i = 0; i < 4; i++) {
            if (i != end) {
                wrong.putIfAbsent(COMPASS.get(i), ErrorTags.DIRECTION_MIXED);
            }
        }
        return Question.choice("facing-after-turn", name + " faces " + COMPASS.get(start) + " and "
                + String.join(", then ", said) + ". Which direction does " + name + " face now?", COMPASS.get(end), wrong,
            "Stand up and make the turn yourself. One right angle is a quarter turn, and a turn to the right is clockwise.",
            "After turning, " + name + " faces " + COMPASS.get(end) + ".");
    }

    // Angles

    private static Question angle(String atom, AngleKind kind, int d, SplittableRandom rng) {
        List<List<Point>> one = SHAPES.stream().filter(s -> countOf(s, kind) == 1).toList();
        int form = kind == AngleKind.STRAIGHT ? rng.nextInt(d == 1 ? 1 : 3) : rng.nextInt(d == 1 ? 2 : 5);
        return switch (form) {
            case 0 -> nameAngle(atom, kind, "Two straws are joined at one end. What kind of angle do they make?",
                "").withDiagram(TurnDiagrams.angle(switch (kind) {
                    case ACUTE -> 5 * between(rng, 5, 14);
                    case RIGHT -> 90;
                    case OBTUSE -> 5 * between(rng, 22, 31);
                    case STRAIGHT -> 180;
                }, 15 * rng.nextInt(24)));
            case 3 -> whichCorner(atom, kind, pick(rng, one), rng);
            case 4 -> countCorners(atom, kind, pick(rng, SHAPES), rng);
            default -> {
                if (form == 1) {
                    int hour = pick(rng, ANGLE_HOURS.get(kind));
                    yield nameAngle(atom, kind, "It is " + hour + " o'clock. What kind of angle do the two hands make?"
                        + (kind == AngleKind.STRAIGHT ? "" : " Use the smaller opening."), "").withDiagram(Diagrams.clock(hour));
                }
                String turn = pick(rng, ANGLE_TURNS.get(kind));
                String thing = pick(rng, List.of("One straw", "A door", "One blade of a pair of scissors",
                    "The lid of a box"));
                yield nameAngle(atom, kind, thing + " opens through " + turn + " of a turn. What kind of angle does it "
                    + "make?", turn.equals("1/4") || turn.equals("1/2") ? "" : comparison(kind, turn));
            }
        };
    }

    /** Where a fraction of a turn sits against a quarter and a half, before the rule. */
    private static String comparison(AngleKind kind, String turn) {
        return turn + " of a turn is " + switch (kind) {
            case RIGHT -> "the same as 1/4 of a turn. ";
            case ACUTE -> "less than 1/4 of a turn. ";
            case OBTUSE -> "more than 1/4 but less than 1/2 of a turn. ";
            case STRAIGHT -> "the same as 1/2 of a turn. ";
        };
    }

    private static Question nameAngle(String atom, AngleKind kind, String stem, String lead) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (AngleKind k : AngleKind.values()) {
            if (k != kind) {
                wrong.put(ANGLE_NAMES.get(k), ErrorTags.ANGLE_KIND_MIXED);
            }
        }
        return Question.choice(atom, stem, ANGLE_NAMES.get(kind), wrong,
            "Hold the corner of a sheet of paper against it. A paper corner is a quarter turn.",
            lead + ANGLE_RULES.get(kind));
    }

    private static Question whichCorner(String atom, AngleKind kind, List<Point> plain, SplittableRandom rng) {
        List<Point> shape = turned(plain, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        String answer = null;
        for (int i = 0; i < shape.size(); i++) {
            String corner = "corner " + (char) ('A' + i);
            if (TurnDiagrams.kindAt(shape, i) == kind) {
                answer = corner;
            } else {
                wrong.put(corner, ErrorTags.ANGLE_KIND_MIXED);
            }
        }
        return Question.choice(atom, "Which corner of this shape has " + article(kind) + "?", answer, wrong,
            "Hold the corner of a sheet of paper against each corner of the shape.",
            capital(answer) + " has " + article(kind) + ". " + ANGLE_RULES.get(kind))
            .withDiagram(TurnDiagrams.cornerShape(shape));
    }

    private static Question countCorners(String atom, AngleKind kind, List<Point> plain, SplittableRandom rng) {
        List<Point> shape = turned(plain, rng);
        int answer = countOf(shape, kind);
        Mistakes wrong = new Mistakes(answer, 0, shape.size());
        for (AngleKind k : List.of(AngleKind.RIGHT, AngleKind.ACUTE, AngleKind.OBTUSE)) {
            wrong.add(countOf(shape, k), ErrorTags.ANGLE_KIND_MIXED);
        }
        for (int i = 0; i <= shape.size(); i++) {
            wrong.add(i, ErrorTags.ANGLE_KIND_MIXED);
        }
        String name = ANGLE_NAMES.get(kind);
        return Question.number(atom, "How many " + name + "s are there inside this shape?", answer, wrong,
            "Hold the corner of a sheet of paper against each corner of the shape.",
            "The shape has " + count(answer, name, name + "s") + ". " + ANGLE_RULES.get(kind))
            .withDiagram(TurnDiagrams.cornerShape(shape));
    }

    /** The same shape flipped at random, with its letters starting at a random corner. */
    private static List<Point> turned(List<Point> shape, SplittableRandom rng) {
        int first = rng.nextInt(shape.size());
        double fx = rng.nextBoolean() ? 1 : -1;
        double fy = rng.nextBoolean() ? 1 : -1;
        List<Point> out = new ArrayList<>();
        for (int i = 0; i < shape.size(); i++) {
            Point p = shape.get((first + i) % shape.size());
            out.add(new Point(fx * p.x(), fy * p.y()));
        }
        return out;
    }

    private static int countOf(List<Point> shape, AngleKind kind) {
        int n = 0;
        for (int i = 0; i < shape.size(); i++) {
            n += TurnDiagrams.kindAt(shape, i) == kind ? 1 : 0;
        }
        return n;
    }

    private static List<Point> shape(double... xy) {
        List<Point> out = new ArrayList<>();
        for (int i = 0; i < xy.length; i += 2) {
            out.add(new Point(xy[i], xy[i + 1]));
        }
        return List.copyOf(out);
    }

    private static String article(AngleKind kind) {
        return (kind == AngleKind.ACUTE || kind == AngleKind.OBTUSE ? "an " : "a ") + ANGLE_NAMES.get(kind);
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
