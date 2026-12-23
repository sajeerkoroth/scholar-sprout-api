package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Solid shapes for Grade 2 (chapter NCERT.JM2.C02, and C04 for which flat shape a face makes). Scope from the cards:
 * cube, cuboid, cylinder, cone and sphere only; the words face, edge and corner, never vertex, prism or pyramid;
 * nets are left out. Solids are not drawn: questions name everyday objects or describe a solid in words. Faces and
 * edges are counted only on a cube or cuboid (6 and 12); corners on a cube, cuboid, cone and cylinder. Atoms:
 * {@code match-object}, {@code name-solid}, {@code face-shape}, {@code odd-one-out}, {@code count-faces},
 * {@code count-edges}, {@code count-corners}. Difficulty: 1 matching objects and the flat shape of a face; 2 adds
 * naming a solid from clues and the odd one out; 3 and up adds counting faces, edges and corners.
 *
 * <p>Grade 5 limits (chapter NCERT.MM5.C07 O8, docs#60): faces, edges and vertices of a cube, cuboid, icosahedron and
 * dodecahedron made from nets, worked out from the faces and never from memory. Atoms: {@code solid-from-net},
 * {@code solid-faces} (from difficulty 3 worked back from the edges), {@code solid-edges} and {@code solid-vertices}.
 * Difficulty: 1 and 2 naming the solid and its faces; 3 and up all. A request without {@code grade} gets Grade 2's.
 */
final class SolidsGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.SHAPES3D";

    static final List<String> SOLIDS = List.of("cube", "cuboid", "cylinder", "cone", "sphere");

    /** Everyday objects shaped like each solid (C02 O1), three or more each for the odd one out. */
    static final Map<String, List<String>> OBJECTS = Map.of(
        "cube", List.of("a dice", "an ice cube", "a cube of paneer", "a sugar cube"),
        "cuboid", List.of("a matchbox", "a brick", "a thick book", "a chalk box"),
        "cylinder", List.of("a drum", "a candle", "a round tin", "a pipe"),
        "cone", List.of("an ice-cream cone", "a birthday cap", "a mehendi cone", "a clown's hat"),
        "sphere", List.of("a ball", "an orange", "a laddoo", "a marble"));

    /** Clues in the chapter's own words (C02 O3, O4). */
    private static final Map<String, List<String>> CLUES = Map.of(
        "cube", List.of("I have 6 flat faces, and every face is a square of the same size."),
        "cuboid", List.of("I have 6 flat faces. Some of my faces are long rectangles, like a brick."),
        "cylinder", List.of("I have 2 flat round faces and one curved face. I have no corners, and I can roll."),
        "cone", List.of("I have one flat round face, one curved face and just 1 corner."),
        "sphere", List.of("I am curved all over. I have no flat faces and no corners, and I roll every way."));

    /** Which solids each wrong name is usually mixed up with, first choices first. */
    private static final Map<String, List<String>> CONFUSED = Map.of(
        "cube", List.of("cuboid", "cylinder", "sphere", "cone"), "cuboid", List.of("cube", "cylinder", "cone", "sphere"),
        "cylinder", List.of("cone", "sphere", "cuboid", "cube"), "cone", List.of("cylinder", "sphere", "cube", "cuboid"),
        "sphere", List.of("cylinder", "cone", "cube", "cuboid"));

    /** The flat face you trace round (C04 O2). */
    private static final Map<String, String> FACE_SHAPE = Map.of("a cube", "square",
        "the long side of a cuboid", "rectangle", "the end of a cylinder", "circle",
        "the flat bottom of a cone", "circle");

    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");

    private static final List<String> ATOMS2 = List.of("match-object", "name-solid", "face-shape", "odd-one-out",
        "count-faces", "count-edges", "count-corners");
    private static final List<String> ATOMS5 = List.of("solid-from-net", "solid-faces", "solid-edges", "solid-vertices");

    /** A solid whose faces all have the same number of sides, with the same number of faces at every vertex. */
    private record Solid(String name, int faces, String face, int faceSides, int edges, int vertices, int atVertex) {

        String a() {
            return (name.startsWith("i") ? "an " : "a ") + name;
        }

        /** The sides of all the faces, counted before folding. */
        int allSides() {
            return faces * faceSides;
        }
    }

    private static final List<Solid> SOLIDS5 = List.of(new Solid("cube", 6, "square", 4, 12, 8, 3),
        new Solid("cuboid", 6, "rectangle", 4, 12, 8, 3), new Solid("icosahedron", 20, "triangle", 3, 30, 12, 5),
        new Solid("dodecahedron", 12, "pentagon", 5, 30, 20, 3));

    SolidsGenerator() {
        super("solids-grade2", Map.of(SKILL, java.util.stream.Stream.of(ATOMS2, ATOMS5).flatMap(List::stream).toList()),
            LABELS);
    }

    private static final Map<String, String> LABELS = Map.ofEntries(
        Map.entry("match-object", "matching objects to solids"), Map.entry("name-solid", "naming solids from clues"),
        Map.entry("face-shape", "the flat faces of solids"), Map.entry("odd-one-out", "spotting the odd shape out"),
        Map.entry("count-faces", "counting faces"), Map.entry("count-edges", "counting edges"),
        Map.entry("count-corners", "counting corners of solids"),
        Map.entry("solid-from-net", "naming a solid from its net"), Map.entry("solid-faces", "the faces of solids"),
        Map.entry("solid-edges", "the edges of solids"), Map.entry("solid-vertices", "the vertices of solids"));

    @Override
    public List<Integer> grades(String skill) {
        return List.of(2, 5);
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return grade >= 5 ? ATOMS5 : ATOMS2;
    }

    /** Grade 2: C04 has only which flat shape a face makes, and C02 leaves that to it (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of("NCERT.JM2.C02", ATOMS2.stream().filter(a -> !a.equals("face-shape")).toList(),
            "NCERT.JM2.C04", List.of("face-shape"));
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        return grade < 5 ? pickAtom(skill, d, rng) : pick(rng, d <= 2 ? ATOMS5.subList(0, 2) : ATOMS5);
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> pick(rng, List.of("match-object", "face-shape"));
            case 2 -> pick(rng, List.of("match-object", "face-shape", "name-solid", "odd-one-out"));
            default -> pick(rng, ATOMS2);
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "match-object" -> matchObject(rng);
            case "name-solid" -> nameSolid(rng);
            case "face-shape" -> faceShape(rng);
            case "odd-one-out" -> oddOneOut(rng);
            case "count-faces" -> countFaces(rng);
            case "count-edges" -> countEdges(rng);
            case "count-corners" -> countCorners(rng);
            case "solid-from-net" -> fromNet(rng);
            case "solid-faces" -> faces(d, rng);
            case "solid-edges" -> edges(rng);
            default -> vertices(rng);
        };
    }

    private static Map<String, String> wrongSolids(String answer) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String s : CONFUSED.get(answer)) {
            wrong.put(s, ErrorTags.SOLID_NAME_MIXED);
        }
        return wrong;
    }

    /** An object shaped like {@code solid} whose name does not give the solid away (not "an ice cube"). */
    private static String objectFor(String solid, SplittableRandom rng) {
        return pick(rng, OBJECTS.get(solid).stream().filter(o -> !o.contains(solid)).toList());
    }

    private static Question matchObject(SplittableRandom rng) {
        String solid = pick(rng, SOLIDS);
        String object = objectFor(solid, rng);
        return Question.choice("match-object", capital(object) + " looks like which solid shape?", solid,
            wrongSolids(solid), "Think about its faces: are they flat or curved, and does it have corners?",
            capital(object) + " is shaped like a " + solid + ".");
    }

    private static Question nameSolid(SplittableRandom rng) {
        String solid = pick(rng, SOLIDS);
        return Question.choice("name-solid", pick(rng, NAMES) + " is thinking of a solid. \""
                + pick(rng, CLUES.get(solid)) + "\" Which solid is it?", solid, wrongSolids(solid),
            "Count the flat faces and the corners in the clue.", "The clues fit a " + solid + ".");
    }

    private static Question faceShape(SplittableRandom rng) {
        List<String> faces = new ArrayList<>(FACE_SHAPE.keySet());
        faces.sort(null);
        String face = pick(rng, faces);
        String answer = FACE_SHAPE.get(face);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String s : List.of("square", "rectangle", "circle", "triangle")) {
            wrong.put(s, ErrorTags.SHAPE_NAME_MIXED);
        }
        return Question.choice("face-shape", pick(rng, NAMES) + " puts " + face + " on paper and traces round it. "
                + "Which flat shape does the drawing make?", answer, wrong,
            "Look at the flat face that touches the paper.",
            "The face that touches the paper is a " + answer + ", so the drawing is a " + answer + ".");
    }

    private static Question oddOneOut(SplittableRandom rng) {
        String same = pick(rng, SOLIDS);
        String other;
        do {
            other = pick(rng, SOLIDS);
        } while (other.equals(same));
        String odd = pick(rng, OBJECTS.get(other));
        Map<String, String> wrong = new LinkedHashMap<>();
        List<String> alike = new ArrayList<>(OBJECTS.get(same));
        MulFacts69Generator.shuffle(alike, rng);
        for (String o : alike.subList(0, 3)) {
            wrong.put(o, ErrorTags.SOLID_NAME_MIXED);
        }
        return Question.choice("odd-one-out", "All but one of these have the same solid shape. Which one has a "
                + "different shape?", odd, wrong, "Say which solid each one looks like.",
            capital(odd) + " is shaped like a " + other + "; the others are shaped like a " + same + ".");
    }

    private static String boxSolid(SplittableRandom rng) {
        return rng.nextBoolean() ? "cube" : "cuboid";
    }

    private static Question countFaces(SplittableRandom rng) {
        String solid = boxSolid(rng);
        Mistakes m = new Mistakes(6, 0, 12).add(8, ErrorTags.FACE_EDGE_CORNER_MIXED)
            .add(12, ErrorTags.FACE_EDGE_CORNER_MIXED).add(3, ErrorTags.MISSED_AN_ITEM);
        String stem = rng.nextBoolean()
            ? pick(rng, NAMES) + " sticks one star on each face of a gift box shaped like a " + solid
                + ". How many stars does the box need?"
            : "How many faces does a " + solid + " have?";
        return Question.number("count-faces", stem, 6, m,
            "Count the top and the bottom, then the faces all the way round.",
            "A " + solid + " has a top, a bottom and 4 faces round the sides: 6 faces.");
    }

    private static Question countEdges(SplittableRandom rng) {
        String solid = boxSolid(rng);
        Mistakes m = new Mistakes(12, 0, 12).add(8, ErrorTags.FACE_EDGE_CORNER_MIXED)
            .add(6, ErrorTags.FACE_EDGE_CORNER_MIXED).add(9, ErrorTags.MISSED_AN_ITEM);
        String stem = rng.nextBoolean()
            ? pick(rng, NAMES) + " puts ribbon along every edge of a box shaped like a " + solid
                + ". How many pieces of ribbon are needed, one for each edge?"
            : "How many edges does a " + solid + " have?";
        return Question.number("count-edges", stem, 12, m,
            "Count the edges round the top, round the bottom, then the ones going up the sides.",
            "A " + solid + " has 4 edges round the top, 4 round the bottom and 4 up the sides: 12 edges.");
    }

    private static Question countCorners(SplittableRandom rng) {
        String solid = pick(rng, List.of("cube", "cuboid", "cone", "cylinder"));
        int answer = switch (solid) {
            case "cone" -> 1;
            case "cylinder" -> 0;
            default -> 8;
        };
        Mistakes m = new Mistakes(answer, 0, 12);
        String explanation;
        if (answer == 8) {
            m.add(6, ErrorTags.FACE_EDGE_CORNER_MIXED).add(12, ErrorTags.FACE_EDGE_CORNER_MIXED)
                .add(4, ErrorTags.MISSED_AN_ITEM);
            explanation = "A " + solid + " has 4 corners on top and 4 at the bottom: 8 corners.";
        } else if (answer == 1) {
            m.add(2, ErrorTags.CURVED_HAS_CORNER).add(0, ErrorTags.OFF_BY_ONE);
            explanation = "A cone has just 1 corner, at its point. Its round edge is curved, not a corner.";
        } else {
            m.add(2, ErrorTags.CURVED_HAS_CORNER).add(3, ErrorTags.FACE_EDGE_CORNER_MIXED);
            explanation = "A cylinder has only round, curved edges, so it has no corners.";
        }
        String object = objectFor(solid, rng);
        String stem = rng.nextBoolean() ? "How many corners does a " + solid + " have?"
            : pick(rng, NAMES) + " has " + object + ", shaped like a " + solid + ". How many corners does it have?";
        return Question.number("count-corners", stem, answer, m,
            "A corner is a point where edges meet. Touch each one as you count.", explanation);
    }

    // Grade 5

    private static Question fromNet(SplittableRandom rng) {
        Solid s = pick(rng, SOLIDS5);
        Map<String, String> wrong = new LinkedHashMap<>();
        SOLIDS5.forEach(o -> wrong.put(o.name(), ErrorTags.SOLID_NAME_MIXED));
        String made = switch (s.name()) {
            case "cube" -> "6 equal squares";
            case "cuboid" -> "6 rectangles, not all the same size,";
            default -> s.faces() + " equal " + s.face() + "s";
        };
        return Question.choice("solid-from-net", pick(rng, NAMES) + pick(rng, List.of(" cuts out a net made of ",
                " folds a paper net made of ", " finds a net made of ")) + made + " and closes it with no gaps. Which name "
                + "fits the solid best?", s.name(), wrong, "Every piece of the net becomes one face of the solid.",
            capital(s.a()) + " has " + s.faces() + " faces, and each one is a " + s.face() + ".");
    }

    private static Question faces(int d, SplittableRandom rng) {
        Solid s = pick(rng, SOLIDS5);
        Mistakes m = new Mistakes(s.faces(), 0, 120).add(s.edges(), ErrorTags.FACE_EDGE_CORNER_MIXED)
            .add(s.vertices(), ErrorTags.FACE_EDGE_CORNER_MIXED);
        String who = pick(rng, NAMES);
        if (d <= 2) {
            return Question.number("solid-faces", who + " folds a net of " + s.faces() + " " + s.face() + "s into " + s.a()
                    + pick(rng, List.of(", then paints every face. How many faces are painted?",
                    " and sticks one star on each face. How many stars are needed?")), s.faces(), m,
                "Each piece of the net becomes one face.", "The net has " + s.faces() + " pieces, so " + s.a() + " has "
                    + s.faces() + " faces.");
        }
        m.add(s.allSides(), ErrorTags.SHARED_EDGES_NOT_HALVED).add(s.edges() / s.faceSides(),
            ErrorTags.SHARED_EDGES_NOT_HALVED);
        return Question.number("solid-faces", who + " makes " + s.a() + " from paper. It has " + s.edges() + " edges, and every "
                + "face is a " + s.face() + ". Two faces meet at each edge. How many faces does it have?", s.faces(), m,
            "First find how many sides all the faces have together. Each edge is made of two of them.",
            s.edges() + " edges × 2 = " + s.allSides() + " sides, and " + s.allSides() + " ÷ " + s.faceSides() + " = "
                + s.faces() + " faces.");
    }

    private static Question edges(SplittableRandom rng) {
        Solid s = pick(rng, SOLIDS5);
        Mistakes m = new Mistakes(s.edges(), 0, 120).add(s.allSides(), ErrorTags.SHARED_EDGES_NOT_HALVED)
            .add(s.vertices(), ErrorTags.FACE_EDGE_CORNER_MIXED).add(s.faces(), ErrorTags.FACE_EDGE_CORNER_MIXED);
        return Question.number("solid-edges", pick(rng, NAMES) + " folds a net of " + s.faces() + " " + s.face() + "s into "
                + s.a() + ". Two sides join to make each edge. How many edges does it have?", s.edges(), m,
            "Count the sides of all the faces. Then remember that every edge uses up two of them.",
            s.faces() + " × " + s.faceSides() + " = " + s.allSides() + " sides, and " + s.allSides() + " ÷ 2 = " + s.edges()
                + " edges.");
    }

    private static Question vertices(SplittableRandom rng) {
        Solid s = pick(rng, SOLIDS5);
        Mistakes m = new Mistakes(s.vertices(), 0, 120).add(s.allSides(), ErrorTags.SHARED_EDGES_NOT_HALVED)
            .add(s.edges(), ErrorTags.FACE_EDGE_CORNER_MIXED).add(s.faces(), ErrorTags.FACE_EDGE_CORNER_MIXED);
        return Question.number("solid-vertices", pick(rng, NAMES) + " folds a net of " + s.faces() + " " + s.face() + "s into "
                + s.a() + ". At every vertex, " + s.atVertex() + " faces meet. How many vertices does it have?",
            s.vertices(), m, "Count the corners of all the faces. Then share them out between the vertices.",
            s.faces() + " × " + s.faceSides() + " = " + s.allSides() + " corners, and " + s.allSides() + " ÷ "
                + s.atVertex() + " = " + s.vertices() + " vertices.");
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
