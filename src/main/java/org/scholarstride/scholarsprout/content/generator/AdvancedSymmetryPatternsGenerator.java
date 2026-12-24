package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.SymmetryDiagrams;

/**
 * Advanced questions for Symmetry and Patterns (chapter CORDOVA.MME5.C13, docs#131), the seven kinds the owner approved
 * in specs/131-advanced-level.md. Scope: the chapter's, so upright, flat and corner to corner lines, and turns made of
 * quarter turns. Letters are always drawn, since a font's letters may not be exactly symmetrical. Served only by an
 * advanced practice ({@link GeneratorRegistry#ADVANCED}).
 */
final class AdvancedSymmetryPatternsGenerator extends ChapterGenerator {

    static final String LINES = SymmetryGenerator.LINES;
    static final String ROTATION = SymmetryGenerator.ROTATION;
    static final String GROW = PatternGenerator.GROW;
    static final String REPEAT = PatternGenerator.REPEAT;
    private static final int MAX_ANSWER = 9_999;

    /** Letters by their lines of symmetry, as {@link SymmetryDiagrams} draws them. */
    private static final List<String> UPRIGHT = List.of("A", "M", "T", "U", "V", "W", "Y");
    private static final List<String> FLAT = List.of("B", "C", "D", "E", "K");
    private static final List<String> BOTH = List.of("H", "X");
    private static final List<String> NONE = List.of("F", "J", "L", "N", "P", "R", "S", "Z");

    private static final List<String> CLOCKWISE = List.of("up", "right", "down", "left");
    private static final List<String> SHAPES = List.of("triangle", "square", "pentagon", "hexagon"); // 3 to 6 sides
    private static final List<String> COLOURS = List.of("red", "blue", "green", "yellow", "white");

    AdvancedSymmetryPatternsGenerator() {
        super("advanced-symmetry-patterns", Map.of(
            LINES, List.of("holes-in-folded-paper", "more-lines"),
            ROTATION, List.of("fewest-squares", "many-quarter-turns"),
            GROW, List.of("sticks-in-a-row", "consecutive-ends"),
            REPEAT, List.of("beads-of-one-colour")), Map.of(
                "holes-in-folded-paper", "holes in folded paper",
                "more-lines", "comparing lines of symmetry",
                "fewest-squares", "finishing a design with the fewest squares",
                "many-quarter-turns", "many quarter turns",
                "sticks-in-a-row", "shapes made of sticks",
                "consecutive-ends", "numbers that come one after another",
                "beads-of-one-colour", "counting beads in a pattern"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "holes-in-folded-paper" -> holes(rng);
            case "more-lines" -> moreLines(rng);
            case "fewest-squares" -> fewest(rng);
            case "many-quarter-turns" -> turns(rng);
            case "sticks-in-a-row" -> sticks(rng);
            case "consecutive-ends" -> consecutive(rng);
            default -> beads(rng);
        };
    }

    private static Question holes(SplittableRandom rng) {
        boolean twice = rng.nextBoolean();
        int layers = twice ? 4 : 8;
        int holes = between(rng, 2, 9);
        int answer = layers * holes;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(holes, ErrorTags.LAYERS_IGNORED)
            .add(2 * holes, ErrorTags.SYMMETRY_LINES_MISCOUNTED).add((twice ? 2 : 3) * holes, ErrorTags.SYMMETRY_LINES_MISCOUNTED)
            .add(6 * holes, ErrorTags.SYMMETRY_LINES_MISCOUNTED).add(layers + holes, ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("holes-in-folded-paper", "A sheet of paper is folded in half " + (twice ? "twice" : "3 times")
                + ". Then " + holes + " holes are punched through all the layers, away from the folds."
                + " How many holes does the sheet have when it is opened?", answer, m,
            "How many layers of paper are there after each fold?",
            "Each fold doubles the layers: 2 × 2 = 4" + (twice ? "" : ", then 4 × 2 = 8") + ". Every layer gets " + holes
                + " holes: " + layers + " × " + holes + " = " + answer + ".");
    }

    private static Question moreLines(SplittableRandom rng) {
        boolean square = rng.nextBoolean();
        int first = square ? 4 : 2;
        String firstWhy = square ? "A square has 4 lines of symmetry: upright, flat and two from corner to corner. "
            : "A rectangle that is not a square has 2 lines of symmetry: upright and flat, but none from corner to corner. ";
        String stem = "How many more lines of symmetry does a " + (square ? "square" : "rectangle that is not a square")
            + " have than ";
        String hint = "Think of folding each shape so that both halves match: upright, flat and from corner to corner.";
        if (square && rng.nextInt(3) == 0) {
            return linesQuestion(stem + "a rectangle that is not a square?", hint, first, 2,
                firstWhy + "A rectangle that is not a square has 2: folded from corner to corner, its halves do not match. ");
        }
        // A letter with two lines would leave no difference to a rectangle.
        List<List<String>> kinds = square ? List.of(UPRIGHT, FLAT, BOTH, NONE) : List.of(UPRIGHT, FLAT, NONE);
        List<String> kind = pick(rng, kinds);
        String letter = pick(rng, kind);
        int second = kind == BOTH ? 2 : kind == NONE ? 0 : 1;
        String why = "This letter " + letter + (kind == BOTH ? " has 2: upright and flat. " : kind == NONE ? " has none. "
            : kind == UPRIGHT ? " has 1: upright. " : " has 1: flat. ");
        return linesQuestion(stem + "the letter " + letter + " drawn here?", hint, first, second, firstWhy + why)
            .withDiagram(SymmetryDiagrams.glyphs(List.of(letter)));
    }

    private static Question linesQuestion(String stem, String hint, int first, int second, String why) {
        int answer = first - second;
        int miscounted = first == 4 ? 2 : 4; // a square's corner lines missed, or a rectangle given them
        Mistakes m = new Mistakes(answer, 0, 20).add(first + second, ErrorTags.OPPOSITE_OPERATION)
            .add(first, ErrorTags.WHOLE_NOT_DIFFERENCE).add(miscounted - second, ErrorTags.SYMMETRY_LINES_MISCOUNTED);
        if (second == 0) {
            m.add(first - 1, ErrorTags.SYMMETRY_NOT_CHECKED);
        }
        return Question.number("more-lines", stem, answer, m, hint, why + first + " − " + second + " = " + answer + ".");
    }

    private static Question fewest(SplittableRandom rng) {
        int side = between(rng, 3, 4);
        String design;
        int shaded;
        int answer;
        int mirrored;
        do {
            shaded = between(rng, side - 1, side + 1);
            List<Integer> cells = new ArrayList<>();
            for (int i = 0; i < side * side; i++) {
                cells.add(i);
            }
            MulFacts69Generator.shuffle(cells, rng);
            StringBuilder b = new StringBuilder("0".repeat(side * side));
            cells.subList(0, shaded).forEach(i -> b.setCharAt(i, '1'));
            design = b.toString();
            answer = missing(design, SymmetryGenerator.halfTurned(design));
            mirrored = missing(design, SymmetryGenerator.flipAcross(design));
        } while (answer == 0 || answer == shaded && answer == mirrored); // then no mistake would show
        boolean middle = side == 3 && design.charAt(4) == '1';
        Mistakes m = new Mistakes(answer, 0, side * side).add(shaded + answer, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(shaded, ErrorTags.SYMMETRY_NOT_CHECKED).add(mirrored, ErrorTags.ROTATION_REFLECTION_MIXED);
        return Question.number("fewest-squares", "You want this design to look the same after a half turn."
                + " What is the smallest number of white squares you must shade?", answer, m,
            "Where does each shaded square land after a half turn? Is that square shaded already?",
            "After a half turn each shaded square lands straight across the middle"
                + (middle ? ", and the middle square stays where it is" : "") + ". "
                + (answer == 1 ? "1 shaded square lands" : answer + " shaded squares land") + " on white, so shade "
                + (answer == 1 ? "that square" : "those " + answer + " squares") + ". The design then has " + shaded + " + "
                + answer + " = " + (shaded + answer) + " shaded squares.")
            .withDiagram(SymmetryDiagrams.designs(null, List.of(design)));
    }

    /** How many squares are shaded in {@code moved} but white in {@code design}. */
    private static int missing(String design, String moved) {
        int count = 0;
        for (int i = 0; i < design.length(); i++) {
            count += moved.charAt(i) == '1' && design.charAt(i) == '0' ? 1 : 0;
        }
        return count;
    }

    private static Question turns(SplittableRandom rng) {
        int start = rng.nextInt(4);
        boolean clockwise = rng.nextBoolean();
        int turns = between(rng, 9, 39);
        int rest = turns % 4;
        int full = turns / 4;
        String answer = CLOCKWISE.get(turned(start, clockwise ? rest : -rest));
        String otherWay = CLOCKWISE.get(turned(start, clockwise ? -rest : rest));
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String way : CLOCKWISE) {
            wrong.put(way, way.equals(otherWay) ? ErrorTags.CLOCKWISE_MIXED
                : way.equals(CLOCKWISE.get(start)) ? ErrorTags.REMAINDER_IGNORED : ErrorTags.TURN_PARTS_MISCOUNTED);
        }
        List<String> steps = new ArrayList<>();
        for (int i = 1; i <= rest; i++) {
            steps.add(CLOCKWISE.get(turned(start, clockwise ? i : -i)));
        }
        String way = clockwise ? "clockwise" : "anticlockwise";
        String end = rest == 0 ? "No turns are left over, so it points " + answer + " again."
            : turns + " − " + 4 * full + " = " + rest + ", so turn " + rest + " more " + (rest == 1 ? "time " : "times ") + way
                + " from " + CLOCKWISE.get(start) + ": " + String.join(", ", steps) + ".";
        return Question.choice("many-quarter-turns", "An arrow points " + CLOCKWISE.get(start) + ". It makes " + turns
                + " quarter turns " + way + ". Which way does it point now?", answer, wrong,
            "After a full turn the arrow is back where it started. How many quarter turns make a full turn?",
            "4 quarter turns bring the arrow back to the start. " + full + " × 4 = " + 4 * full + ". " + end);
    }

    private static int turned(int from, int quarterTurns) {
        return Math.floorMod(from + quarterTurns, 4);
    }

    private static Question sticks(SplittableRandom rng) {
        int sides = between(rng, 3, 6);
        String shape = SHAPES.get(sides - 3);
        int count = between(rng, 8, 20);
        int each = sides - 1;
        int more = (count - 1) * each;
        int answer = sides + more;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(count * sides, ErrorTags.SHARED_EDGES_NOT_HALVED)
            .add(count * each, ErrorTags.MISSED_AN_ITEM).add(sides + count * each, ErrorTags.OFF_BY_ONE_GROUP)
            .add(sides + 3 * each, ErrorTags.WRONG_STEP);
        return Question.number("sticks-in-a-row", "Sticks make " + shape + "s in a row. Each " + shape
                + " shares one stick with the next. 1 " + shape + " takes " + sides + " sticks, 2 take " + (sides + each)
                + " and 3 take " + (sides + 2 * each) + ". How many sticks do " + count + " " + shape + "s take?", answer, m,
            "How many new sticks does each " + shape + " after the first one need?",
            "The first " + shape + " takes " + sides + " sticks and each one after it adds " + each + ". " + (count - 1)
                + " more " + shape + "s add " + (count - 1) + " × " + each + " = " + more + ". " + sides + " + " + more + " = "
                + answer + " sticks.");
    }

    private static Question consecutive(SplittableRandom rng) {
        int count = rng.nextBoolean() ? 3 : 5;
        int middle = between(rng, 8, 60);
        boolean largest = rng.nextBoolean();
        int away = count / 2;
        int sum = count * middle;
        int answer = largest ? middle + away : middle - away;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(middle, ErrorTags.CONSECUTIVE_END_USED)
            .add(largest ? middle - away : middle + away, ErrorTags.OPPOSITE_COMPARISON)
            .add(largest ? middle + count - 1 : middle - count + 1, ErrorTags.WRONG_STEP);
        String which = largest ? "largest" : "smallest";
        return Question.number("consecutive-ends", count + " numbers that come one after another add up to " + sum
                + ". What is the " + which + " of them?", answer, m,
            "Share the total equally first. Which of the numbers does that give you?",
            sum + " ÷ " + count + " = " + middle + " is the middle number. The " + which + " is " + middle
                + (largest ? " + " : " − ") + away + " = " + answer + ".");
    }

    private static Question beads(SplittableRandom rng) {
        List<String> colours = new ArrayList<>(COLOURS);
        MulFacts69Generator.shuffle(colours, rng);
        String asked = colours.getFirst();
        int length = between(rng, 3, 5);
        List<String> unit = new ArrayList<>(List.of(asked, asked)); // the colour asked for comes twice
        unit.addAll(colours.subList(1, length - 1));
        int full = between(rng, 5, 12);
        int rest;
        int extra;
        do {
            MulFacts69Generator.shuffle(unit, rng);
            rest = between(rng, 1, length - 1);
            extra = (int) unit.subList(0, rest).stream().filter(asked::equals).count();
        } while (extra == 0); // so that the beads left over count
        int beads = full * length + rest;
        int answer = 2 * full + extra;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(2 * full, ErrorTags.REMAINDER_IGNORED)
            .add(full, ErrorTags.PART_LEFT_OUT).add(full + extra, ErrorTags.PART_LEFT_OUT)
            .add(2 * full + 2, ErrorTags.PATTERN_UNIT_BROKEN);
        return Question.number("beads-of-one-colour", "The beads on a string repeat this pattern: " + String.join(", ", unit)
                + ". How many of the first " + beads + " beads are " + asked + "?", answer, m,
            "How many full patterns fit? Then look at the beads that are left over.",
            "One pattern has " + length + " beads, 2 of them " + asked + ". " + full + " × " + length + " = " + full * length
                + ", so there are " + full + " full patterns and " + rest + (rest == 1 ? " more bead" : " more beads")
                + ". The full patterns have " + full + " × 2 = " + 2 * full + " " + asked + " beads and the rest have " + extra + ": " + 2 * full + " + "
                + extra + " = " + answer + ".");
    }
}
