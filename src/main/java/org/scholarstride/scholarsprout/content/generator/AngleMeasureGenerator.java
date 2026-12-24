package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.MeasureDiagrams;

/**
 * {@code M.GEO.ANGLEMEASURE}, angles in degrees for Grade 5 (chapter CORDOVA.MME5.C11 O2). Scope: whole degrees up to a
 * full turn, no angle sum of a triangle and no reflex angles to measure. Atoms: {@code read-protractor} (tens, one
 * scale to difficulty 2, two scales from 3, fives at 5), {@code angle-kind-degrees}, {@code turn-degrees}, and from
 * difficulty 3 {@code angle-parts} (a right angle or straight angle cut in two).
 */
final class AngleMeasureGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.ANGLEMEASURE";
    private static final List<String> KINDS = List.of("acute angle", "right angle", "obtuse angle", "straight angle");

    AngleMeasureGenerator() {
        super("angle-measure", Map.of(SKILL, List.of("read-protractor", "angle-kind-degrees", "turn-degrees", "angle-parts")),
            Map.of("read-protractor", "reading a protractor",
                "angle-kind-degrees", "kinds of angle by their degrees",
                "turn-degrees", "turns in degrees",
                "angle-parts", "finding the other part of an angle"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d <= 2 ? atoms(skill).subList(0, 3) : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "read-protractor" -> protractor(d, rng);
            case "angle-kind-degrees" -> kind(d, rng);
            case "turn-degrees" -> turn(d, rng);
            default -> parts(d, rng);
        };
    }

    private static Question protractor(int d, SplittableRandom rng) {
        boolean fives = d == 5;
        int answer = d == 1 ? 30 * between(rng, 1, 5) : fives ? 5 * between(rng, 2, 34) : 10 * between(rng, 1, 17);
        int step = fives ? 5 : 10;
        int marks = answer / step;
        boolean left = d >= 3 && rng.nextBoolean();
        Mistakes m = new Mistakes(answer, 1, 180).add(180 - answer, ErrorTags.PROTRACTOR_SCALE_MIXED)
            .add(answer - step, ErrorTags.SCALE_MARKS_MISREAD).add(answer + step, ErrorTags.SCALE_MARKS_MISREAD);
        return Question.number("read-protractor", "What is the size of this angle, in degrees?", answer, m,
            "Find the arm on the flat edge and use the numbers that start from 0 there. Count on to the other arm.",
            "The marks are " + step + " degrees apart. The second arm is " + marks
                + (marks == 1 ? " mark" : " marks") + " round from 0: " + marks + " × " + step + " = "
                + answer + ", so the angle is " + answer + "°.")
            .withDiagram(MeasureDiagrams.protractor(answer, left, d >= 3, fives));
    }

    private static int degrees(int kind, int d, SplittableRandom rng) {
        int step = d <= 2 ? 10 : 1;
        return switch (kind) {
            case 0 -> d >= 3 && rng.nextBoolean() ? between(rng, 85, 89) : step * between(rng, 10 / step, 80 / step);
            case 1 -> 90;
            case 2 -> d >= 3 && rng.nextBoolean() ? between(rng, 91, 95) : step * between(rng, 100 / step, 170 / step);
            default -> 180;
        };
    }

    private static Question kind(int d, SplittableRandom rng) {
        int kind = rng.nextInt(4);
        String hint = "A square corner is 90 degrees. A straight line is 180 degrees.";
        String name = KINDS.get(kind);
        String why = switch (kind) {
            case 0 -> "An acute angle is less than 90°.";
            case 1 -> "A right angle is exactly 90°.";
            case 2 -> "An obtuse angle is more than 90° and less than 180°.";
            default -> "A straight angle is exactly 180°.";
        };
        Map<String, String> wrong = new LinkedHashMap<>();
        if (rng.nextBoolean()) {
            int a = degrees(kind, d, rng);
            KINDS.forEach(k -> wrong.put(k, ErrorTags.ANGLE_KIND_MIXED));
            return Question.choice("angle-kind-degrees", "What kind of angle measures " + a + "°?", name, wrong, hint,
                why + " So " + a + "° is " + article(name) + ".");
        }
        List<String> sizes = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            sizes.add(degrees(k, d, rng) + "°");
        }
        sizes.forEach(s -> wrong.put(s, ErrorTags.ANGLE_KIND_MIXED));
        // The hint names no size here, since 90° or 180° may be the answer.
        return Question.choice("angle-kind-degrees", "Which could be the size of " + article(name) + "?", sizes.get(kind), wrong,
            "Compare each size with a square corner and with a straight line.", why + " So the answer is " + sizes.get(kind) + ".");
    }

    private static String article(String name) {
        return ("ao".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
    }

    private record Turn(String name, int quarters) {
    }

    private static final List<Turn> TURNS = List.of(new Turn("a quarter turn", 1), new Turn("a half turn", 2),
        new Turn("a three-quarter turn", 3), new Turn("a full turn", 4));

    private static Question turn(int d, SplittableRandom rng) {
        Turn t = pick(rng, d == 1 ? TURNS.subList(0, 2) : TURNS);
        int answer = 90 * t.quarters();
        Mistakes m = new Mistakes(answer, 1, 360);
        for (Turn o : TURNS) {
            m.add(90 * o.quarters(), ErrorTags.TURN_SIZE_MIXED);
        }
        boolean clock = d >= 3 && rng.nextBoolean();
        int from = between(rng, 1, 12);
        int to = (from + 3 * t.quarters() - 1) % 12 + 1;
        String stem = clock ? "The minute hand of a clock moves from " + from + (from == to ? " all the way round to " : " to ") + to
                + ". How many degrees does it turn?" : "How many degrees are there in " + t.name() + "?";
        return Question.number("turn-degrees", stem, answer, m,
            "A quarter turn makes one square corner. How many square corners are in this turn?",
            (clock ? "From " + from + " to " + to + " is " + t.name() + ". " : "") + t.quarters() + " × 90 = " + answer
                + ", so it is " + answer + "°.");
    }

    private static Question parts(int d, SplittableRandom rng) {
        int whole = d <= 3 ? 90 : pick(rng, List.of(90, 180));
        int step = d <= 3 ? 10 : d == 4 ? 5 : 1;
        int part;
        do {
            part = step * between(rng, 10 / step, (whole - 10) / step);
        } while (2 * part == whole);
        int answer = whole - part;
        Mistakes m = new Mistakes(answer, 1, 360).add(part, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(270 - whole - part, ErrorTags.ANGLE_KIND_MIXED).add(whole + part, ErrorTags.OPPOSITE_OPERATION);
        String name = whole == 90 ? "right angle" : "straight angle";
        return Question.number("angle-parts", "A line cuts a " + name + " into two angles. One of them is " + part
                + "°. How many degrees is the other?", answer, m,
            "How many degrees is the whole " + name + "? The two parts together make it.",
            "A " + name + " is " + whole + "°. " + whole + " − " + part + " = " + answer + ", so the other angle is " + answer + "°.");
    }
}
