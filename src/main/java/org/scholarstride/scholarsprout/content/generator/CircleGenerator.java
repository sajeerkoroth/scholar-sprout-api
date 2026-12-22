package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.CircleLine;

/**
 * Diameters of a circle for Grade 5 (chapter NCERT.MM5.C07 O6, docs#60): two diameters with their ends joined make a
 * rectangle, or a square when they cross at right angles. Scope from the card: diameters and circles with numbered
 * points; the word radius and any measuring are left out. Atoms: {@code find-diameter}, {@code opposite-point} (8 points
 * at difficulty 1, 8 or 12 from 2), {@code join-diameters} and {@code square-diameter}. Difficulty: 1 finding diameters
 * and opposite points; 2 adds joining their ends; 3 and up adds the diameter that makes a square.
 */
final class CircleGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.CIRCLE";

    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");

    CircleGenerator() {
        super("circle-grade5", Map.of(SKILL, List.of("find-diameter", "opposite-point", "join-diameters",
            "square-diameter")), Map.of("find-diameter", "finding a diameter", "opposite-point",
            "the two ends of a diameter", "join-diameters", "joining the ends of diameters", "square-diameter",
            "diameters that make a square"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of("find-diameter", "opposite-point") : d == 2
            ? List.of("find-diameter", "opposite-point", "join-diameters") : atoms(SKILL));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        int points = d == 1 || rng.nextInt(3) == 0 ? 8 : 12;
        return switch (atom) {
            case "find-diameter" -> find(d, rng);
            case "opposite-point" -> opposite(points, rng);
            case "join-diameters" -> join(points, d, rng);
            default -> square(points, rng);
        };
    }

    private static Question find(int d, SplittableRandom rng) {
        List<CircleLine> lines = new ArrayList<>(List.of(CircleLine.values()));
        if (d == 1) {
            lines.remove(CircleLine.SHORT_SIDE);
        }
        MulFacts69Generator.shuffle(lines, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        String answer = "";
        for (int i = 0; i < lines.size(); i++) {
            String line = "line " + (char) ('A' + i);
            if (lines.get(i) == CircleLine.ACROSS) {
                answer = line;
            } else {
                wrong.put(line, ErrorTags.DIAMETER_MISSED_CENTRE);
            }
        }
        return Question.choice("find-diameter", pick(rng, NAMES) + " draws lines in a circle. The dot is the centre. Which "
                + "line is a diameter?", answer, wrong,
            "Look for the line that starts and ends on the circle and passes through its centre.",
            "It is " + answer + ": it goes from edge to edge through the centre.")
            .withDiagram(ShapeDiagrams.circleLines(lines, 15 * rng.nextInt(24)));
    }

    private static int across(int point, int points) {
        return (point - 1 + points / 2) % points + 1;
    }

    private static Question opposite(int points, SplittableRandom rng) {
        int from = between(rng, 1, points);
        int answer = across(from, points);
        Mistakes m = new Mistakes(answer, 1, points).add(answer % points + 1, ErrorTags.DIAMETER_MISSED_CENTRE)
            .add((answer + points - 2) % points + 1, ErrorTags.DIAMETER_MISSED_CENTRE)
            .add((from - 1 + points / 4) % points + 1, ErrorTags.DIAMETER_MISSED_CENTRE);
        return Question.number("opposite-point", pick(rng, NAMES) + " makes a string design on a circle. A thread starts at "
                + "point " + from + " and is a diameter. At which point does it end?", answer, m,
            "Go straight through the centre to the other side, or count half of the points round.",
            "Half of " + points + " points is " + points / 2 + ". Moving " + points / 2 + " points round from " + from
                + " brings you to " + answer + ".")
            .withDiagram(ShapeDiagrams.circlePoints(points, List.of()));
    }

    private static List<Integer> diameter(int from, int points) {
        int to = across(from, points);
        return List.of(Math.min(from, to), Math.max(from, to));
    }

    private static Question join(int points, int d, SplittableRandom rng) {
        int from = between(rng, 1, points / 2);
        int quarter = points / 4;
        int step = rng.nextBoolean() ? quarter : pick(rng, java.util.stream.IntStream.range(1, points / 2)
            .filter(k -> k != quarter).boxed().toList());
        String answer = step == quarter ? "square" : "rectangle";
        List<Integer> one = diameter(from, points);
        List<Integer> two = diameter((from - 1 + step) % points + 1, points);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("square", ErrorTags.DIAMETER_CROSSING_IGNORED);
        wrong.put("rectangle", ErrorTags.DIAMETER_CROSSING_IGNORED);
        wrong.put("kite", ErrorTags.QUADRILATERAL_MIXED);
        wrong.put("triangle", ErrorTags.QUADRILATERAL_MIXED);
        String start = pick(rng, NAMES) + " draws two diameters in a circle";
        boolean picture = d <= 3 || rng.nextBoolean();
        String stem = (picture ? start + ", from " + one.get(0) + " to " + one.get(1) + " and from " + two.get(0) + " to "
            + two.get(1) + ". Then the four ends are joined in order round the circle."
            : start + ". They " + (step == quarter ? "cross at right angles." : "do not cross at right angles.")
                + " Then the four ends are joined in order round the circle.") + " Which name fits the new shape best?";
        String why = step == quarter ? "The diameters cross at right angles, so all 4 sides are equal: a square."
            : "The ends of two diameters always make 4 right angles. These do not cross at right angles, so the sides are "
                + "not all equal: a rectangle.";
        Question q = Question.choice("join-diameters", stem, answer, wrong,
            "Look at how the diameters cross. Then sketch the four sides and compare them.", why);
        return picture ? q.withDiagram(ShapeDiagrams.circlePoints(points, List.of(one, two))) : q;
    }

    private static String fromTo(List<Integer> line) {
        return "from " + line.get(0) + " to " + line.get(1);
    }

    private static Question square(int points, SplittableRandom rng) {
        int from = between(rng, 1, points / 2);
        List<Integer> one = diameter(from, points);
        String answer = "";
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int step = 1; step < points / 2; step++) {
            String line = fromTo(diameter((from - 1 + step) % points + 1, points));
            if (step == points / 4) {
                answer = line;
            } else {
                wrong.put(line, ErrorTags.DIAMETER_CROSSING_IGNORED);
            }
        }
        return Question.choice("square-diameter", pick(rng, NAMES) + " draws one diameter, " + fromTo(one) + ". Which other "
                + "diameter makes a square when the four ends are joined in order?", answer, wrong,
            "The two diameters must cross at right angles.", "The diameter " + answer
                + " crosses the first one at right angles, so the four sides are equal.")
            .withDiagram(ShapeDiagrams.circlePoints(points, List.of(one)));
    }
}
