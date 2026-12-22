package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams.Tiling;

/**
 * Tiling for Grade 5 (chapter NCERT.MM5.C07 O2, docs#60). Scope from the card: regular triangles, squares and hexagons
 * fit round a point with no gap, regular pentagons and octagons do not; tilings of two shapes; no angle measures.
 * Atoms: {@code tiles-at-point} (how many more tiles close the gap; from difficulty 3 also with two shapes),
 * {@code gap-or-no-gap} and {@code continue-tiling} (the missing tile; from difficulty 3 also how many of one shape meet
 * at a point). All atoms come at every difficulty.
 */
final class TilingGenerator extends ChapterGenerator {

    static final String SKILL = "M.GEO.TILING";

    /** How many of each regular shape fit round a point exactly. */
    private static final Map<Integer, Integer> ROUND = Map.of(3, 6, 4, 4, 6, 3);
    /** Tiles already placed (by sides), then the shape and number that close the gap. */
    private static final List<Mix> MIXES = List.of(
        new Mix(List.of(6), 3, 4, "1 hexagon takes the place of 2 triangles, and 6 − 2 = 4"),
        new Mix(List.of(6, 6), 3, 2, "2 hexagons take the place of 4 triangles, and 6 − 4 = 2"),
        new Mix(List.of(4, 4), 3, 3, "2 squares fill half the way round, and 3 triangles fill the other half"),
        new Mix(List.of(6, 4, 4), 3, 1, "2 squares fill half the way round. A hexagon takes the place of 2 of the 3 "
            + "triangles in the other half, so 3 − 2 = 1"),
        new Mix(List.of(3, 3, 3), 4, 2, "3 triangles fill half the way round, and 2 squares fill the other half"),
        new Mix(List.of(3, 3), 6, 2, "2 triangles take the place of 1 hexagon, and 3 − 1 = 2"),
        new Mix(List.of(3, 6, 3), 6, 1, "2 triangles take the place of 1 hexagon. With the hexagon already there that "
            + "makes 2, and 3 − 2 = 1"));
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> FLOORS = List.of("a kitchen floor", "a courtyard", "a temple floor", "a bathroom wall",
        "a garden path", "a table top");

    private record Mix(List<Integer> placed, int fill, int count, String why) {
    }

    TilingGenerator() {
        super("tiling-grade5", Map.of(SKILL, List.of("tiles-at-point", "gap-or-no-gap", "continue-tiling")), Map.of(
            "tiles-at-point", "fitting tiles round a point", "gap-or-no-gap", "shapes that tile without gaps",
            "continue-tiling", "continuing a tiling"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(SKILL));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "tiles-at-point" -> tilesAtPoint(d, rng);
            case "gap-or-no-gap" -> rng.nextBoolean() ? whichTiles(rng) : gapLeft(rng);
            default -> d >= 3 && rng.nextBoolean() ? meeting(rng) : missingTile(rng);
        };
    }

    private static String regular(int sides) {
        return "regular " + ShapeDiagrams.regularName(sides);
    }

    private static Question tilesAtPoint(int d, SplittableRandom rng) {
        List<Integer> placed;
        int fill;
        int answer;
        String why;
        int whole;
        if (d >= 3 && rng.nextInt(3) > 0) {
            Mix mix = pick(rng, MIXES);
            placed = mix.placed();
            fill = mix.fill();
            answer = mix.count();
            why = mix.why() + ".";
            whole = ROUND.get(fill);
        } else {
            fill = pick(rng, List.of(3, 4, 6));
            whole = ROUND.get(fill);
            int there = between(rng, 1, whole - 1);
            placed = java.util.Collections.nCopies(there, fill);
            answer = whole - there;
            why = whole + " " + regular(fill) + "s fit all the way round a point. " + there
                + (there == 1 ? " is" : " are") + " there, so " + whole + " − " + there + " = " + answer + ".";
        }
        Mistakes m = new Mistakes(answer, 0, 12).add(whole, ErrorTags.TILES_AT_POINT_MISCOUNTED)
            .add(placed.size(), ErrorTags.TILES_AT_POINT_MISCOUNTED)
            .add(whole - placed.size(), ErrorTags.TILES_AT_POINT_MISCOUNTED);
        return Question.number("tiles-at-point", pick(rng, NAMES) + " lays tiles round the dot for " + pick(rng, FLOORS)
                + ". All the sides are equal. How many " + regular(fill) + "s will fill the gap exactly?", answer, m,
            "Imagine turning copies of the tile round the dot until they meet the first one.", why)
            .withDiagram(ShapeDiagrams.aroundPoint(placed, 15 * rng.nextInt(24)));
    }

    private static Question whichTiles(SplittableRandom rng) {
        List<Integer> good = List.of(3, 4, 6);
        List<Integer> bad = List.of(5, 8);
        boolean gaps = rng.nextBoolean();
        int answer = pick(rng, gaps ? bad : good);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int s : gaps ? good : bad) {
            wrong.put(regular(s) + "s", ErrorTags.TILE_GAP_MISJUDGED);
        }
        String start = pick(rng, NAMES) + " wants to cover " + pick(rng, FLOORS) + " with tiles of one shape and size. ";
        return Question.choice("gap-or-no-gap", start + (gaps ? "Which tiles would leave gaps?"
                : "Which tiles would cover it with no gaps?"), regular(answer) + "s", wrong,
            "Think of fitting the tiles round one point. Do the last one and the first one meet?",
            gaps ? (answer == 5 ? "3 regular pentagons round a point leave a gap that is too small for another one."
                : "2 regular octagons round a point leave a gap that is too small for another one.")
                : ROUND.get(answer) + " " + regular(answer) + "s fit exactly round a point, so there are no gaps.");
    }

    private static Question gapLeft(SplittableRandom rng) {
        int shape = pick(rng, List.of(3, 4, 5, 6, 8));
        String name = ShapeDiagrams.regularName(shape);
        String none = "No, the gap is too small";
        String one = "Yes, one more fits exactly";
        String two = "Yes, two more fit exactly";
        int more = shape == 5 || shape == 8 ? 0 : between(rng, 1, 2);
        int there = shape == 5 ? 3 : shape == 8 ? 2 : ROUND.get(shape) - more;
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String o : List.of(none, one, two)) {
            wrong.put(o, ErrorTags.TILE_GAP_MISJUDGED);
        }
        String answer = more == 0 ? none : more == 1 ? one : two;
        return Question.choice("gap-or-no-gap", pick(rng, NAMES) + " puts regular " + name + "s round the dot for "
                + pick(rng, FLOORS) + ". Can the gap be filled with more of these " + name + "s?", answer, wrong,
            "Compare the gap with the corner of one tile.",
            more == 0 ? answer + " for another " + name + ". Regular " + name + "s cannot cover a floor without gaps."
                : answer + ": " + there + " + " + more + " = " + (there + more) + " regular " + name
                    + "s go all the way round.")
            .withDiagram(ShapeDiagrams.aroundPoint(java.util.Collections.nCopies(there, shape), 15 * rng.nextInt(24)));
    }

    private static Question missingTile(SplittableRandom rng) {
        Tiling tiling = pick(rng, List.of(Tiling.values()));
        int answer = rng.nextBoolean() ? tiling.big : tiling.small;
        int other = answer == tiling.big ? tiling.small : tiling.big;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(regular(other), ErrorTags.TILING_SHAPE_MIXED);
        for (int s : List.of(3, 4, 5, 6, 8)) {
            if (s != answer) {
                wrong.putIfAbsent(regular(s), ErrorTags.TILE_GAP_MISJUDGED);
            }
        }
        return Question.choice("continue-tiling", pick(rng, NAMES) + " covers " + pick(rng, FLOORS) + " with two shapes. "
                + "The same tiles meet at every point. Which tile goes where the question mark is?", regular(answer),
            wrong, "Look at the tiles round another point, then at the tiles round the dot. Which one is missing?",
            "The dot needs the same tiles as every other point, so a " + regular(answer) + " is missing.")
            .withDiagram(ShapeDiagrams.tiling(tiling, answer, rng.nextInt(12)));
    }

    private static Question meeting(SplittableRandom rng) {
        Tiling tiling = pick(rng, List.of(Tiling.values()));
        boolean big = rng.nextBoolean();
        int[] at = switch (tiling) {
            case OCTAGONS_SQUARES -> new int[] {2, 1};
            case HEXAGONS_TRIANGLES -> new int[] {2, 2};
            case SQUARES_TRIANGLES -> new int[] {2, 3};
        };
        int answer = at[big ? 0 : 1];
        Mistakes m = new Mistakes(answer, 0, 12).add(at[0] + at[1], ErrorTags.TILES_AT_POINT_MISCOUNTED)
            .add(at[big ? 1 : 0], ErrorTags.TILING_SHAPE_MIXED);
        String word = regular(big ? tiling.big : tiling.small);
        return Question.number("continue-tiling", pick(rng, NAMES) + " covers " + pick(rng, FLOORS) + " with two shapes. "
                + "How many " + word + "s meet at the dot?", answer, m,
            "Go once round the dot and count only the shape you are asked about.",
            "Going once round the dot, you pass " + count(answer, word, word + "s") + ".")
            .withDiagram(ShapeDiagrams.tiling(tiling, 0, rng.nextInt(12)));
    }
}
