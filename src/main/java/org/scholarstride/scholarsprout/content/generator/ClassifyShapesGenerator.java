package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.Quad;

/**
 * Kinds of triangles and quadrilaterals for Grade 5 (chapter NCERT.MM5.C07 O3 and O4, docs#60). Scope from the card:
 * equilateral, isosceles and scalene by sides, equal sides go with equal angles; kite, parallelogram, rectangle,
 * rhombus and square by sides and right angles; no angle measures. A square is also a rectangle and a rhombus, so every
 * naming question asks for the best name, and a name that is true but not the best is tagged as such. Atoms:
 * {@code triangle-by-sides}, {@code equal-angles}, one for each quadrilateral, and {@code shape-from-clues}.
 * Difficulty: 1 triangles by sides, rectangles and squares; 2 adds rhombuses and parallelograms; 3 and up adds kites,
 * equal angles and clues.
 */
final class ClassifyShapesGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.CLASSIFY2D";

    private static final List<String> QUADS = List.of("kite", "parallelogram", "rectangle", "rhombus", "square");
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> TRIANGLE_THINGS = List.of("bends a wire into a triangle", "makes a triangle from "
        + "three sticks", "cuts a triangle from card", "draws a triangle", "makes a triangle from three straws");

    /** Clues that fit the shape and no more special one; the last word on equal sides decides between pairs. */
    private static final Map<String, List<String>> CLUES = Map.of(
        "kite", List.of("I have 4 sides. Two sides next to each other are equal, and the other two sides are equal too, "
            + "but longer.", "Two short equal sides meet at my top corner. Two long equal sides meet at my bottom corner."),
        "parallelogram", List.of("My opposite sides are equal, but adjacent sides are not. None of my corners is a right "
            + "angle.", "I have 2 long sides facing each other and 2 short sides facing each other. I lean over, so I have "
            + "no right angles."),
        "rectangle", List.of("I have 4 right angles. My opposite sides are equal, but adjacent sides are not.",
            "All 4 of my corners are right angles. I am longer than I am wide."),
        "rhombus", List.of("All 4 of my sides are equal, but none of my corners is a right angle.",
            "I have 4 equal sides. I lean over, so I have no right angles."),
        "square", List.of("All 4 of my sides are equal, and all 4 of my corners are right angles.",
            "I have 4 right angles, and I am just as long as I am wide."),
        "equilateral triangle", List.of("I have 3 sides, and they are all equal.", "I have 3 corners, and all my angles are "
            + "equal."),
        "isosceles triangle", List.of("I have 3 sides. Just 2 of them are equal.", "I have 3 corners. Just 2 of my angles "
            + "are equal."),
        "scalene triangle", List.of("I have 3 sides, and all of them have different lengths."));

    private static final Map<String, String> WHY = Map.of(
        "kite", "Two pairs of equal sides, with the equal sides next to each other",
        "parallelogram", "Equal opposite sides and no right angles",
        "rectangle", "Equal opposite sides, unequal adjacent sides and 4 right angles",
        "rhombus", "4 equal sides and no right angles",
        "square", "4 equal sides and 4 right angles");

    ClassifyShapesGenerator() {
        super("classify-shapes-grade5", Map.of(SKILL, List.of("triangle-by-sides", "equal-angles", "kite",
            "parallelogram", "rectangle", "rhombus", "square", "shape-from-clues")), Map.of(
            "triangle-by-sides", "kinds of triangles", "equal-angles", "equal sides and equal angles",
            "kite", "spotting kites", "parallelogram", "spotting parallelograms", "rectangle", "spotting rectangles",
            "rhombus", "spotting rhombuses", "square", "spotting squares", "shape-from-clues",
            "finding a shape from clues"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> pick(rng, List.of("triangle-by-sides", "triangle-by-sides", "rectangle", "square"));
            case 2 -> pick(rng, List.of("triangle-by-sides", "rectangle", "square", "rhombus", "parallelogram"));
            default -> pick(rng, atoms(SKILL));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "triangle-by-sides" -> triangle(d, rng);
            case "equal-angles" -> equalAngles(rng);
            case "shape-from-clues" -> clues(rng);
            default -> quadrilateral(atom, rng);
        };
    }

    /** Sides PQ, QR and RP of a triangle with {@code equal} (3, 2 or 0) equal sides, clear enough to draw. */
    private static int[] sides(int equal, SplittableRandom rng) {
        while (true) {
            int a = between(rng, 3, 12);
            int b = equal == 3 ? a : between(rng, 3, 12);
            int c = equal >= 2 ? a : between(rng, 3, 12);
            boolean kind = equal == 3 || a != b && (equal == 2 || b != c && a != c);
            int longest = Math.max(a, Math.max(b, c));
            int shortest = Math.min(a, Math.min(b, c));
            if (kind && longest <= 2 * shortest && longest <= 0.9 * (a + b + c - longest)) {
                int[] s = {a, b, c};
                int shift = rng.nextInt(3);
                return new int[] {s[shift], s[(shift + 1) % 3], s[(shift + 2) % 3]};
            }
        }
    }

    private static Question triangle(int d, SplittableRandom rng) {
        int equal = pick(rng, List.of(3, 2, 0));
        int[] s = sides(equal, rng);
        String answer = equal == 3 ? "equilateral" : equal == 2 ? "isosceles" : "scalene";
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String k : List.of("equilateral", "isosceles", "scalene")) {
            wrong.put(k, equal == 3 && k.equals("isosceles") ? ErrorTags.GENERAL_NAME_CHOSEN
                : ErrorTags.TRIANGLE_KIND_MIXED);
        }
        String who = pick(rng, NAMES) + " " + pick(rng, TRIANGLE_THINGS);
        boolean picture = d <= 2 || rng.nextBoolean();
        String stem = picture ? who + ". Look at the lengths of its sides. Which name fits this triangle best?"
            : who + " with sides of " + s[0] + " cm, " + s[1] + " cm and " + s[2]
                + " cm. Which name fits this triangle best?";
        String why = equal == 3 ? "All 3 sides are equal" : equal == 2 ? "Just 2 sides are equal"
            : "All 3 sides have different lengths";
        Question q = Question.choice("triangle-by-sides", stem, answer, wrong,
            "Compare the lengths. How many sides are the same?", why + ", so the triangle is " + answer + ".");
        return picture ? q.withDiagram(ShapeDiagrams.triangle(s[0], s[1], s[2], false, 15 * rng.nextInt(24))) : q;
    }

    private static Question equalAngles(SplittableRandom rng) {
        int equal = pick(rng, List.of(3, 2, 2, 2, 0));
        int[] s = sides(equal, rng);
        // Equal sides PQ and QR meet at Q, so the angles at the other two corners, R and P, are equal.
        String answer = equal == 3 ? "all three angles" : equal == 0 ? "no two angles"
            : s[0] == s[1] ? "the angles at P and R" : s[1] == s[2] ? "the angles at P and Q" : "the angles at Q and R";
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String pair : List.of("the angles at P and R", "the angles at P and Q", "the angles at Q and R")) {
            wrong.put(pair, equal == 2 ? ErrorTags.EQUAL_ANGLE_MISPLACED : ErrorTags.TRIANGLE_KIND_MIXED);
        }
        wrong.put("all three angles", ErrorTags.TRIANGLE_KIND_MIXED);
        wrong.put("no two angles", ErrorTags.TRIANGLE_KIND_MIXED);
        String why = switch (equal) {
            case 3 -> "All 3 sides are equal, so all three angles are equal.";
            case 0 -> "The sides are all different, so no two angles are equal.";
            default -> "The two equal sides are " + s[pairStart(s)] + " cm long. The angles facing them are equal: "
                + answer + ".";
        };
        return Question.choice("equal-angles", pick(rng, NAMES) + " folds triangle PQR to compare its angles. Which "
                + "answer names all the angles that are equal?", answer, wrong,
            "Find any equal sides first. Equal sides have equal angles facing them.", why)
            .withDiagram(ShapeDiagrams.triangle(s[0], s[1], s[2], true, 15 * rng.nextInt(24)));
    }

    private static int pairStart(int[] s) {
        return s[0] == s[1] || s[0] == s[2] ? 0 : 1;
    }

    /** Whether every shape called {@code name} is also a {@code other}: true of it, but not its best name. */
    static boolean alsoTrue(String name, String other) {
        return switch (name) {
            case "square" -> QUADS.contains(other);
            case "rhombus" -> other.equals("parallelogram") || other.equals("kite");
            case "rectangle" -> other.equals("parallelogram");
            default -> false;
        };
    }

    /** The other names, tagged; for a square, rectangle and rhombus are true but not the best. */
    private static Map<String, String> wrongQuads(String answer) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String q : QUADS) {
            wrong.put(q, alsoTrue(answer, q) ? ErrorTags.GENERAL_NAME_CHOSEN : ErrorTags.QUADRILATERAL_MIXED);
        }
        return wrong;
    }

    private static Question quadrilateral(String name, SplittableRandom rng) {
        String thing = pick(rng, List.of("draws this shape", "cuts this shape from paper", "sees this shape in a floor "
            + "design", "finds this shape on a rug", "makes this shape with sticks"));
        return Question.choice(name, pick(rng, NAMES) + " " + thing + ". Sides with the same number of small lines are "
                + "equal, and a small box marks a right angle. Which name fits the shape best?", name, wrongQuads(name),
            "Check which sides are equal, then look for right angles.", WHY.get(name) + " make it a " + name + ".")
            .withDiagram(ShapeDiagrams.quadrilateral(Quad.valueOf(name.toUpperCase(Locale.ROOT)), rng.nextInt(3),
                15 * rng.nextInt(24)));
    }

    private static Question clues(SplittableRandom rng) {
        List<String> shapes = new ArrayList<>(CLUES.keySet());
        shapes.sort(null);
        String answer = pick(rng, shapes);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (answer.endsWith("triangle")) {
            for (String t : shapes) {
                if (t.endsWith("triangle")) {
                    wrong.put(t, answer.startsWith("equilateral") && t.startsWith("isosceles")
                        ? ErrorTags.GENERAL_NAME_CHOSEN : ErrorTags.TRIANGLE_KIND_MIXED);
                }
            }
        } else {
            wrong.putAll(wrongQuads(answer));
        }
        return Question.choice("shape-from-clues", pick(rng, NAMES) + " reads a shape riddle: \""
                + pick(rng, CLUES.get(answer)) + "\" Which name fits best?", answer, wrong,
            "Draw a quick picture that fits every clue.", "Every clue fits " + (answer.matches("[aeiou].*") ? "an " : "a ")
                + answer + ".");
    }
}
