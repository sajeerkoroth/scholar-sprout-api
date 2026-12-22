package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.FlatShape;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.LineKind;

/**
 * Flat shapes and lines for Grade 2 (chapters NCERT.JM2.C04 and C05). Scope from the cards: circle, triangle,
 * square and rectangle only; straight or curved lines, and standing (vertical), sleeping (horizontal) or slanting
 * ones; no angles, parallel or perpendicular lines. Finding every shape or line of one kind in a picture needs a
 * select-all answer the player does not have yet, so a question asks for one. Skills and atoms:
 * <ul>
 *   <li>{@code M.GEO.SHAPES2D}: {@code name-shape} (a picture), {@code face-of-object}, {@code count-corners},
 *       {@code curved-no-corner}. Difficulty: 1 naming the shape in a picture; 2 adds tracing round objects and
 *       the shape with no corners; 3 and up adds counting corners, and from 4 the corners of two shapes together.
 *       </li>
 *   <li>{@code M.GEO.LINES}: {@code straight-vs-curved}, {@code vertical}, {@code horizontal}, {@code slanting}.
 *       A picture of 3 lines (4 from difficulty 2) asks which one is of the kind; from 3 a single line can be
 *       named instead, and from 4 a line in an everyday thing.</li>
 * </ul>
 */
final class FlatShapesGenerator extends ChapterGenerator {

    static final String SHAPES = "M.GEO.SHAPES2D";
    static final String LINES = "M.GEO.LINES";

    /** Everyday things and the shape you get by tracing round them (C04 O2, O3). */
    static final Map<String, FlatShape> TRACED = Map.ofEntries(
        Map.entry("a bottle cap", FlatShape.CIRCLE), Map.entry("a coin", FlatShape.CIRCLE),
        Map.entry("a bangle", FlatShape.CIRCLE), Map.entry("a postcard", FlatShape.RECTANGLE),
        Map.entry("the top of a matchbox", FlatShape.RECTANGLE), Map.entry("a ruler", FlatShape.RECTANGLE),
        Map.entry("a carrom board", FlatShape.SQUARE), Map.entry("a square paper napkin", FlatShape.SQUARE),
        Map.entry("a samosa", FlatShape.TRIANGLE),
        Map.entry("half of a sandwich cut from corner to corner", FlatShape.TRIANGLE));

    /** Everyday straight lines (C05 O3). */
    static final Map<String, LineKind> EVERYDAY = Map.ofEntries(
        Map.entry("a flagpole", LineKind.VERTICAL), Map.entry("a coconut tree that grows straight up", LineKind.VERTICAL),
        Map.entry("the edge of an open door", LineKind.VERTICAL), Map.entry("the floor of a room", LineKind.HORIZONTAL),
        Map.entry("the top of a table", LineKind.HORIZONTAL), Map.entry("a ruled line in a notebook", LineKind.HORIZONTAL),
        Map.entry("a slide in a park", LineKind.SLANTING), Map.entry("a ladder leaning on a wall", LineKind.SLANTING),
        Map.entry("the roof of a tent", LineKind.SLANTING));

    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> DRAWS = List.of("{n} draws lines on dot paper.",
        "{n} draws lines in a notebook.", "{n} makes lines with string on a table.",
        "{n} draws lines with chalk on the floor.");

    FlatShapesGenerator() {
        super("flat-shapes-grade2", Map.of(
            SHAPES, List.of("name-shape", "face-of-object", "count-corners", "curved-no-corner"),
            LINES, List.of("straight-vs-curved", "vertical", "horizontal", "slanting")), Map.of(
            "name-shape", "naming flat shapes", "face-of-object", "shapes you get by tracing",
            "count-corners", "counting corners", "curved-no-corner", "curved shapes with no corners",
            "straight-vs-curved", "straight and curved lines", "vertical", "standing lines",
            "horizontal", "sleeping lines", "slanting", "slanting lines"));
    }

    /** C04 tells straight edges from curved ones; naming a line's direction is C05 (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return skill.equals(LINES) ? Map.of("NCERT.JM2.C04", List.of("straight-vs-curved"),
            "NCERT.JM2.C05", atoms(LINES)) : Map.of();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(LINES)) {
            return d == 1 ? pick(rng, List.of("straight-vs-curved", "vertical", "horizontal"))
                : pick(rng, atoms(LINES));
        }
        return switch (d) {
            case 1 -> "name-shape";
            case 2 -> pick(rng, List.of("name-shape", "face-of-object", "curved-no-corner"));
            default -> pick(rng, atoms(SHAPES));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "name-shape" -> nameShape(rng);
            case "face-of-object" -> faceOfObject(rng);
            case "count-corners" -> countCorners(d, rng);
            case "curved-no-corner" -> curvedNoCorner(rng);
            case "straight-vs-curved" -> whichLine("straight-vs-curved",
                rng.nextBoolean() ? LineKind.CURVED : null, d, rng);
            default -> lineOfKind(atom, d, rng);
        };
    }

    // Flat shapes

    private static Map<String, String> wrongShapes(FlatShape answer) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (FlatShape s : FlatShape.values()) {
            wrong.put(s.word(), ErrorTags.SHAPE_NAME_MIXED);
        }
        // Square and rectangle are the usual mix-up, so it comes first when there is room for only some.
        if (answer == FlatShape.SQUARE || answer == FlatShape.RECTANGLE) {
            Map<String, String> first = new LinkedHashMap<>();
            first.put((answer == FlatShape.SQUARE ? FlatShape.RECTANGLE : FlatShape.SQUARE).word(),
                ErrorTags.SHAPE_NAME_MIXED);
            first.putAll(wrong);
            return first;
        }
        return wrong;
    }

    private static Question nameShape(SplittableRandom rng) {
        FlatShape shape = pick(rng, List.of(FlatShape.values()));
        String stem = pick(rng, List.of("{n} cuts this shape out of paper. What is it called?",
            "{n} sees this shadow on the wall. What shape is it?", "What is the name of this shape?",
            "{n} finds this shape in a carpet design. What is it called?")).replace("{n}", pick(rng, NAMES));
        Question q = Question.choice("name-shape", stem, shape.word(), wrongShapes(shape),
            "Look at its sides and count its corners.", explainShape(shape));
        return q.withDiagram(Diagrams.flatShape(shape));
    }

    private static String explainShape(FlatShape shape) {
        return switch (shape) {
            case CIRCLE -> "It is a circle: one curved edge and no corners.";
            case TRIANGLE -> "It is a triangle: 3 straight sides and 3 corners.";
            case SQUARE -> "It is a square: 4 sides all the same length, and 4 corners.";
            case RECTANGLE -> "It is a rectangle: 4 sides, 2 long and 2 short, and 4 corners.";
        };
    }

    private static Question faceOfObject(SplittableRandom rng) {
        List<String> things = new ArrayList<>(TRACED.keySet());
        things.sort(null);
        String thing = pick(rng, things);
        FlatShape answer = TRACED.get(thing);
        return Question.choice("face-of-object", pick(rng, NAMES) + " traces round " + thing + " on paper. Which "
                + "shape does the drawing make?", answer.word(), wrongShapes(answer),
            "Picture the outline the pencil makes as it goes all the way round.",
            "Tracing round " + thing + " makes a " + answer.word() + ".");
    }

    private static int corners(FlatShape s) {
        return switch (s) {
            case CIRCLE -> 0;
            case TRIANGLE -> 3;
            default -> 4;
        };
    }

    private static Question countCorners(int d, SplittableRandom rng) {
        List<FlatShape> cornered = List.of(FlatShape.TRIANGLE, FlatShape.SQUARE, FlatShape.RECTANGLE);
        if (d >= 4 && rng.nextBoolean()) {
            FlatShape a = pick(rng, cornered);
            FlatShape b = pick(rng, List.of(FlatShape.values()));
            int answer = corners(a) + corners(b);
            Mistakes m = new Mistakes(answer, 0, 12).add(corners(a), ErrorTags.MISSED_AN_ITEM)
                .add(2 * answer, ErrorTags.FACE_EDGE_CORNER_MIXED);
            if (b == FlatShape.CIRCLE) {
                m.add(answer + 1, ErrorTags.CURVED_HAS_CORNER);
            } else {
                m.add(corners(b), ErrorTags.MISSED_AN_ITEM);
            }
            String both = a == b ? "2 " + a.word() + "s" : "a " + a.word() + " and a " + b.word();
            return Question.number("count-corners", pick(rng, NAMES) + " draws " + both + ". How many corners are "
                    + "there in all?", answer, m, "Count the corners of each shape, then add them.",
                (a == b ? "Each " + a.word() + " has " + corners(a) : "The " + a.word() + " has " + corners(a)
                    + " and the " + b.word() + " has " + corners(b)) + " corners, so there are " + answer
                    + " in all.");
        }
        FlatShape shape = pick(rng, cornered);
        int answer = corners(shape);
        Mistakes m = new Mistakes(answer, 0, 12).add(answer == 3 ? 4 : 3, ErrorTags.SHAPE_NAME_MIXED)
            .add(2 * answer, ErrorTags.FACE_EDGE_CORNER_MIXED);
        return Question.number("count-corners", "How many corners does a " + shape.word() + " have?", answer, m,
            "A corner is where two straight sides meet. Touch each one as you count.",
            "A " + shape.word() + " has " + answer + " corners.");
    }

    private static Question curvedNoCorner(SplittableRandom rng) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (FlatShape s : List.of(FlatShape.TRIANGLE, FlatShape.SQUARE, FlatShape.RECTANGLE)) {
            wrong.put(s.word(), ErrorTags.CURVED_HAS_CORNER);
        }
        String stem = pick(rng, List.of("Which shape has one curved edge and no corners?",
            "{n} runs round a shape drawn on the ground and never turns a corner. Which shape is it?",
            "Which shape has no straight sides at all?", "{n} traces a shape with no corners. Which shape is it?"))
            .replace("{n}", pick(rng, NAMES));
        return Question.choice("curved-no-corner", stem, "circle", wrong,
            "A corner is where two straight sides meet.",
            "A circle has one curved edge and no corners; the other shapes have straight sides and corners.");
    }

    // Lines

    private static String kindWord(LineKind kind) {
        return switch (kind) {
            case VERTICAL -> "standing (vertical)";
            case HORIZONTAL -> "sleeping (horizontal)";
            case SLANTING -> "slanting";
            case CURVED -> "curved";
        };
    }

    private static LineKind kindOf(String atom) {
        return switch (atom) {
            case "vertical" -> LineKind.VERTICAL;
            case "horizontal" -> LineKind.HORIZONTAL;
            default -> LineKind.SLANTING;
        };
    }

    private static Question lineOfKind(String atom, int d, SplittableRandom rng) {
        LineKind kind = kindOf(atom);
        int form = d >= 4 ? rng.nextInt(3) : d == 3 ? rng.nextInt(2) : 0;
        if (form == 0) {
            return whichLine(atom, kind, d, rng);
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        for (LineKind k : LineKind.values()) {
            wrong.put(kindWord(k), k == LineKind.CURVED ? ErrorTags.STRAIGHT_CURVED_MIXED : ErrorTags.LINE_KIND_MIXED);
        }
        if (form == 1) {
            Question q = Question.choice(atom, "What kind of line is this?", kindWord(kind), wrong,
                "A standing line goes up like a tree; a sleeping line lies flat like the ground.",
                "It is a " + kindWord(kind) + " line.");
            return q.withDiagram(Diagrams.lines(List.of(kind)));
        }
        List<String> things = EVERYDAY.entrySet().stream().filter(e -> e.getValue() == kind).map(Map.Entry::getKey)
            .sorted().toList();
        String thing = pick(rng, things);
        return Question.choice(atom, "What kind of line does " + thing + " make?", kindWord(kind), wrong,
            "A standing line goes up like a tree; a sleeping line lies flat like the ground.",
            capital(thing) + " makes a " + kindWord(kind) + " line.");
    }

    /**
     * A picture of 3 lines (4 from difficulty 2), labelled A to D, with exactly one of {@code kind}; a null
     * {@code kind} asks for the one straight line among curved ones.
     */
    private static Question whichLine(String atom, LineKind kind, int d, SplittableRandom rng) {
        int n = d == 1 ? 3 : 4;
        int at = rng.nextInt(n);
        List<LineKind> others = new ArrayList<>();
        for (LineKind k : LineKind.values()) {
            if (kind == null ? k == LineKind.CURVED : k != kind) {
                others.add(k);
            }
        }
        List<LineKind> lines = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            lines.add(i == at ? (kind == null ? pick(rng, List.of(LineKind.VERTICAL, LineKind.HORIZONTAL,
                LineKind.SLANTING)) : kind) : pick(rng, others));
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            if (i != at) {
                boolean curveMix = (kind == null) || (lines.get(i) == LineKind.CURVED) != (kind == LineKind.CURVED);
                wrong.put("Line " + (char) ('A' + i), curveMix ? ErrorTags.STRAIGHT_CURVED_MIXED
                    : ErrorTags.LINE_KIND_MIXED);
            }
        }
        String asked = kind == null ? "straight" : kindWord(kind);
        String answer = "Line " + (char) ('A' + at);
        Question q = Question.choice(atom, pick(rng, DRAWS).replace("{n}", pick(rng, NAMES)) + " Which line is "
                + asked + "?", answer, wrong,
            kind == null || kind == LineKind.CURVED ? "A straight line does not bend anywhere."
                : "A standing line goes up like a tree; a sleeping line lies flat like the ground.",
            answer + " is the " + asked + " line.");
        return q.withDiagram(Diagrams.lines(lines));
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
