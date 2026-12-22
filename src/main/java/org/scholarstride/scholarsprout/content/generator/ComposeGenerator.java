package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.Joined;

/**
 * Shapes made of pieces (docs#60). The skill starts at Grade 2 in the skill map but only chapter NCERT.MM5.C07 (O5) maps
 * it, so it has two sets of limits:
 * <ul>
 *   <li>Grade 2 (owner's call, a small version): only squares, rectangles and triangles, up to 12 pieces. Atoms
 *       {@code join-two}, {@code cut-shape}, {@code count-pieces}.</li>
 *   <li>Grade 5: triangle and tangram pieces making 3-, 4- and 5-sided shapes. Atoms {@code name-joined},
 *       {@code joined-sides}, {@code tangram-pieces} (in small triangles) and {@code pieces-to-fill} (cut lines shown up
 *       to difficulty 2, only marks along the sides from 3).</li>
 * </ul>
 * A request without {@code grade} gets Grade 2's.
 */
final class ComposeGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.COMPOSE";

    private static final List<String> ATOMS2 = List.of("join-two", "cut-shape", "count-pieces");
    private static final List<String> ATOMS5 = List.of("name-joined", "joined-sides", "tangram-pieces", "pieces-to-fill");
    private static final List<Joined> JOINED2 = List.of(Joined.SQUARE_FROM_TWO, Joined.TRIANGLE_FROM_TWO, Joined.RECTANGLE,
        Joined.RECTANGLE_FROM_SQUARES, Joined.SQUARE_FROM_RECTANGLES);
    private static final List<Joined> TRIANGLES_ONLY = List.of(Joined.RHOMBUS, Joined.THREE_STRIP,
        Joined.PARALLELOGRAM_FROM_FOUR, Joined.BIG_TRIANGLE, Joined.PENTAGON, Joined.SQUARE_FROM_TWO,
        Joined.TRIANGLE_FROM_TWO, Joined.PARALLELOGRAM_FROM_TWO, Joined.RECTANGLE, Joined.KITE, Joined.RHOMBUS_FROM_FOUR,
        Joined.SQUARE_FROM_FOUR, Joined.HOUSE);
    private static final List<Joined> NAMED = TRIANGLES_ONLY.stream().filter(j -> j.word != null).toList();
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> JOINS = List.of("{n} cuts these pieces from paper.", "{n} has these felt pieces.",
        "{n} finds these pieces in a puzzle box.", "{n} makes these pieces from card.");

    /** Cutting stories for Grade 2: what is cut, and what comes out. */
    private static final List<List<String>> CUTS = List.of(
        List.of("cuts a square of paper from one corner to the opposite corner", "2 triangles"),
        List.of("cuts a rectangle of cloth from one corner to the opposite corner", "2 triangles"),
        List.of("folds a square of paper so that two opposite sides meet, then cuts along the fold", "2 rectangles"),
        List.of("cuts a square slice of bread straight down the middle, from the top side to the bottom side",
            "2 rectangles"),
        List.of("has a strip of paper just as long as two equal squares side by side, and cuts it across the middle",
            "2 squares"));

    /** Tangram pieces and how many small triangles cover each. */
    private record Piece(String name, int small) {
    }

    private static final List<Piece> PIECES = List.of(new Piece("the square", 2), new Piece("the parallelogram", 2),
        new Piece("the medium triangle", 2), new Piece("one large triangle", 4));

    ComposeGenerator() {
        super("compose-shapes", Map.of(SKILL, List.of("join-two", "cut-shape", "count-pieces", "name-joined",
            "joined-sides", "tangram-pieces", "pieces-to-fill")), Map.of(
            "join-two", "joining two shapes", "cut-shape", "cutting shapes", "count-pieces", "counting the pieces in a shape",
            "name-joined", "naming shapes made of pieces", "joined-sides", "the sides of joined shapes",
            "tangram-pieces", "comparing tangram pieces", "pieces-to-fill", "filling a shape with triangles"));
    }

    @Override
    public List<Integer> grades(String skill) {
        return List.of(2, 5);
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return grade >= 5 ? ATOMS5 : ATOMS2;
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, ATOMS2);
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        return pick(rng, atoms(skill, grade));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "join-two" -> joinTwo(rng);
            case "cut-shape" -> cutShape(rng);
            case "count-pieces" -> countPieces(d, rng);
            case "name-joined" -> nameJoined(rng);
            case "joined-sides" -> joinedSides(rng);
            case "tangram-pieces" -> tangram(d, rng);
            default -> fill(d, rng);
        };
    }

    private static Map<String, String> wrong(List<String> names, String answer) {
        Map<String, String> wrong = new LinkedHashMap<>();
        names.forEach(w -> wrong.put(w, ClassifyShapesGenerator.alsoTrue(answer, w) ? ErrorTags.GENERAL_NAME_CHOSEN
            : ErrorTags.JOINED_SHAPE_MIXED));
        return wrong;
    }

    private static String story(SplittableRandom rng) {
        return pick(rng, JOINS).replace("{n}", pick(rng, NAMES));
    }

    // Grade 2

    private static Question joinTwo(SplittableRandom rng) {
        Joined j = pick(rng, JOINED2);
        return Question.choice("join-two", story(rng) + " Slide the two pieces together without turning them. Which "
                + "name fits the new shape best?", j.word,
            wrong(List.of("square", "rectangle", "triangle", "circle"), j.word),
            "Trace round the outside with your finger. Count the corners and look at how long the sides are.",
            "Together the pieces make a " + j.word + ".")
            .withDiagram(ShapeDiagrams.pieces(j, true, 90 * rng.nextInt(4)));
    }

    private static Question cutShape(SplittableRandom rng) {
        List<String> cut = pick(rng, CUTS);
        return Question.choice("cut-shape", pick(rng, NAMES) + " " + cut.get(0) + ". Which name fits the two pieces best?",
            cut.get(1), wrong(List.of("2 triangles", "2 rectangles", "2 squares", "2 circles"), cut.get(1)),
            "Draw it on paper, then draw the cut. Look at one piece.", "The cut makes " + cut.get(1) + ".");
    }

    private static Question countPieces(int d, SplittableRandom rng) {
        boolean corners = rng.nextBoolean();
        int rows = d == 1 ? 1 : between(rng, 1, corners ? 2 : 3);
        int most = (corners ? 6 : 12) / rows;
        int cols = between(rng, rows == 1 && !corners ? 2 : 1, Math.min(6, d == 1 ? 4 : most));
        int squares = rows * cols;
        int answer = corners ? 2 * squares : squares;
        String piece = corners ? "triangle" : "square";
        Mistakes m = new Mistakes(answer, 0, 20).add(squares, ErrorTags.MISSED_AN_ITEM).add(answer - 1, ErrorTags.MISSED_AN_ITEM).add(answer - 2, ErrorTags.MISSED_AN_ITEM);
        String why = corners
            ? "There " + (squares == 1 ? "is 1 square" : "are " + squares + " squares") + " with 2 triangles in "
                + (squares == 1 ? "it" : "each") + ": " + answer + " triangles."
            : "Count every small square once: " + answer + " squares.";
        return Question.number("count-pieces", pick(rng, NAMES) + " makes a big shape from small " + piece + "s. How many small "
                + piece + "s are in the picture?", answer, m, "Touch each small piece once as you count, row by row.", why)
            .withDiagram(ShapeDiagrams.cutRectangle(cols, rows, corners));
    }

    // Grade 5

    private static Question nameJoined(SplittableRandom rng) {
        Joined j = pick(rng, NAMED);
        return Question.choice("name-joined", story(rng) + " Slide the pieces together without turning them. Which name "
                + "fits the new shape best?", j.word, wrong(List.of("square", "rectangle", "rhombus", "parallelogram", "kite",
                "triangle"), j.word),
            "Trace round the outside. Which sides are equal, and are there right angles?",
            "The outside of the joined pieces is a " + j.word + ".")
            .withDiagram(ShapeDiagrams.pieces(j, true, 15 * rng.nextInt(24)));
    }

    private static Question joinedSides(SplittableRandom rng) {
        Joined j = pick(rng, TRIANGLES_ONLY);
        int all = 3 * j.pieceCount();
        Mistakes m = new Mistakes(j.sides, 0, 30).add(all, ErrorTags.PIECE_SIDES_COUNTED)
            .add(j.pieceCount(), ErrorTags.PIECE_SIDES_COUNTED).add(j.sides + 1, ErrorTags.OFF_BY_ONE);
        return Question.number("joined-sides", pick(rng, NAMES) + " joins " + j.pieceCount() + " triangle pieces like this. "
                + "How many sides does the whole shape have?", j.sides, m,
            "Trace round the outside only. Two edges in one straight line are one side.",
            "Going round the outside, there are " + j.sides + " straight sides. Lines inside do not count.")
            .withDiagram(ShapeDiagrams.pieces(j, false, 15 * rng.nextInt(24)));
    }

    private static Question tangram(int d, SplittableRandom rng) {
        List<Piece> pool = new java.util.ArrayList<>(PIECES);
        MulFacts69Generator.shuffle(pool, rng);
        List<Piece> chosen = pool.subList(0, d == 1 ? 1 : d <= 3 ? 2 : between(rng, 2, 4));
        int answer = chosen.stream().mapToInt(Piece::small).sum();
        String names = join(chosen.stream().map(Piece::name).toList());
        Mistakes m = new Mistakes(answer, 0, 16).add(chosen.size(), ErrorTags.TANGRAM_SIZE_IGNORED)
            .add(2 * chosen.size(), ErrorTags.TANGRAM_SIZE_IGNORED)
            .add(answer - chosen.get(0).small(), ErrorTags.TANGRAM_SIZE_IGNORED)
            .add(answer + 2, ErrorTags.TANGRAM_SIZE_IGNORED);
        String why = chosen.stream().map(p -> p.name() + " takes " + p.small()).collect(
            java.util.stream.Collectors.joining(", "));
        return Question.number("tangram-pieces", pick(rng, NAMES) + " has a tangram and a pile of extra small triangles, the "
                + "same size as its smallest pieces. How many small triangles are needed to cover " + names + " exactly?",
            answer, m, "Imagine laying small triangles on each piece without gaps.",
            "In small triangles, " + why + (chosen.size() == 1 ? "." : ": " + chosen.stream()
                .map(p -> Integer.toString(p.small())).collect(java.util.stream.Collectors.joining(" + ")) + " = "
                + answer + "."))
            .withDiagram(ShapeDiagrams.tangram(rng.nextInt(4)));
    }

    private static String join(List<String> names) {
        return names.size() == 1 ? names.get(0) : String.join(", ", names.subList(0, names.size() - 1)) + " and "
            + names.get(names.size() - 1);
    }

    private static Question fill(int d, SplittableRandom rng) {
        boolean triangle = rng.nextBoolean();
        boolean cuts = d <= 2;
        int across = between(rng, 2, d == 1 ? 3 : d <= 3 ? 4 : 5);
        int up = triangle ? across : between(rng, 1, d == 1 ? 2 : 3);
        int answer = triangle ? across * across : 2 * across * up;
        Mistakes m = new Mistakes(answer, 0, 60).add(across * up, ErrorTags.MISSED_AN_ITEM)
            .add(triangle ? across * (across + 1) / 2 : across * up + across, ErrorTags.MISSED_AN_ITEM)
            .add(answer - 2, ErrorTags.MISSED_AN_ITEM);
        String why;
        if (triangle) {
            StringBuilder rows = new StringBuilder();
            for (int r = 1; r <= across; r++) {
                rows.append(r == 1 ? "" : " + ").append(2 * r - 1);
            }
            why = "Count row by row from the top: " + rows + " = " + answer + ".";
        } else {
            why = "Each row has " + 2 * across + " triangles, and there " + (up == 1 ? "is 1 row" : "are " + up + " rows")
                + ": " + 2 * across + " × " + up + " = " + answer + ".";
        }
        return Question.number("pieces-to-fill", pick(rng, NAMES) + " fills the large shape with triangles the size of the "
                + "small one. How many small triangles fill it exactly?", answer, m,
            "Work in rows, and remember the triangles that point down.", why)
            .withDiagram(triangle ? ShapeDiagrams.bigTriangle(across, cuts)
                : ShapeDiagrams.bigParallelogram(across, up, cuts));
    }
}
