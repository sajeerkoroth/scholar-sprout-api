package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.Predicate;

import org.scholarstride.scholarsprout.content.diagram.SymmetryDiagrams;

/**
 * Line and rotational symmetry for Grade 5 (chapter NCERT.MM5.C10, docs#60). Scope from the card: vertical and
 * horizontal lines (diagonal only in squares); quarter, half and three-quarter turns only. Letters and digits are always
 * shown as {@link SymmetryDiagrams} draws them, since a font's letters may not be exactly symmetrical. Atoms:
 * <ul>
 *   <li>{@code M.GEO.SYMMETRY}: {@code vertical-line}, {@code horizontal-line}, {@code two-lines} and
 *       {@code fold-to-cut} (one fold makes one line, two folds make two).</li>
 *   <li>{@code M.GEO.ROTSYM}: {@code half-turn}, {@code quarter-turn}, {@code both-symmetries} (sort by kind of
 *       symmetry), {@code complete-design} (shade one more square) and {@code block-print}.</li>
 * </ul>
 */
final class SymmetryGenerator extends ChapterGenerator {

    static final String LINES = "M.GEO.SYMMETRY";
    static final String ROTATION = "M.GEO.ROTSYM";

    // Letters and digits as drawn. The letter I and the digit 1 look alike and 0 looks like O, so none is used alone.
    private static final List<String> VERTICAL = List.of("A", "M", "T", "U", "V", "W", "Y");
    private static final List<String> HORIZONTAL = List.of("B", "C", "D", "E", "K", "3");
    private static final List<String> TWO_LINES = List.of("H", "O", "X", "8");
    private static final List<String> HALF_TURN = List.of("N", "S", "Z");
    private static final List<String> NEITHER = List.of("F", "J", "L", "P", "R", "4", "7");

    private static final String VERTICAL_ONLY = "only a vertical line";
    private static final String HORIZONTAL_ONLY = "only a horizontal line";
    private static final String BOTH_LINES = "a vertical and a horizontal line";
    private static final String NO_LINE = "no line of symmetry";

    private static final String REFLECTION = "only reflection symmetry";
    private static final String ROTATIONAL = "only rotational symmetry";
    private static final String BOTH_KINDS = "both kinds of symmetry";
    private static final String NO_KIND = "neither kind of symmetry";

    SymmetryGenerator() {
        super("symmetry-grade5", Map.of(
            LINES, List.of("vertical-line", "horizontal-line", "two-lines", "fold-to-cut"),
            ROTATION, List.of("half-turn", "quarter-turn", "both-symmetries", "complete-design", "block-print")),
            Map.of("vertical-line", "vertical lines of symmetry", "horizontal-line", "horizontal lines of symmetry",
                "two-lines", "shapes with two lines of symmetry", "fold-to-cut", "cutting shapes from folded paper",
                "half-turn", "looking the same after a half turn", "quarter-turn", "looking the same after a quarter turn",
                "both-symmetries", "telling the two kinds of symmetry apart", "complete-design",
                "finishing a design with rotational symmetry", "block-print", "turning a printing block"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(LINES)) {
            return pick(rng, d == 1 ? List.of("vertical-line", "horizontal-line") : atoms(LINES));
        }
        return pick(rng, d == 1 ? List.of("half-turn", "block-print")
            : d == 2 ? List.of("half-turn", "quarter-turn", "block-print") : atoms(ROTATION));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "vertical-line", "horizontal-line" -> lineQuestion(atom, d, rng);
            case "two-lines" -> twoLines(d, rng);
            case "fold-to-cut" -> foldToCut(d, rng);
            case "half-turn" -> halfTurn(d, rng);
            case "quarter-turn" -> quarterTurn(d, rng);
            case "both-symmetries" -> sortByKind(d, rng);
            case "complete-design" -> completeDesign(d, rng);
            default -> blockPrint(d, rng);
        };
    }

    // Letters and digits

    /** Wrong letters by the mistake that picks them. */
    private record Wrong(List<String> pool, String tag) {
    }

    private static int options(int d) {
        return d == 1 ? 3 : 4;
    }

    /** One letter from {@code good} among letters from the wrong pools (each pool used in turn), in a picture. */
    private static Question pickOne(String atom, String stem, List<String> good, List<Wrong> pools, int d,
                                    String hint, String reason, SplittableRandom rng) {
        String answer = pick(rng, good);
        Map<String, String> wrong = new LinkedHashMap<>();
        int turn = rng.nextInt(pools.size());
        while (wrong.size() < options(d) - 1) {
            Wrong w = pools.get(turn++ % pools.size());
            String letter = pick(rng, w.pool());
            if (!letter.equals(answer)) {
                wrong.putIfAbsent(letter, w.tag());
            }
        }
        List<String> shown = new ArrayList<>(wrong.keySet());
        shown.add(answer);
        Collections.sort(shown);
        return Question.choice(atom, stem, answer, wrong, hint, answer + " " + reason)
            .withDiagram(SymmetryDiagrams.glyphs(shown));
    }

    private static Question lineQuestion(String atom, int d, SplittableRandom rng) {
        boolean vertical = atom.equals("vertical-line");
        int form = d <= 2 ? 0 : rng.nextInt(3);
        String word = vertical ? "vertical" : "horizontal";
        String hint = vertical ? "Imagine an upright fold down the middle. Do the left and right halves match?"
            : "Imagine a flat fold across the middle. Do the top and bottom halves match?";
        if (form == 1) {
            return linesOfOne(atom, pick(rng, vertical ? VERTICAL : HORIZONTAL),
                vertical ? VERTICAL_ONLY : HORIZONTAL_ONLY);
        }
        if (form == 2) {
            Predicate<String> has = p -> p.equals(vertical ? flipAcross(p) : flipDown(p));
            return pickDesign(atom, "Which design has a " + word + " line of symmetry?", 3, options(d), has, List.of(
                new WrongDesign(p -> !has.test(p) && p.equals(vertical ? flipDown(p) : flipAcross(p)),
                    ErrorTags.LINE_DIRECTION_MIXED),
                new WrongDesign(p -> !has.test(p) && p.equals(halfTurned(p)), ErrorTags.ROTATION_REFLECTION_MIXED),
                new WrongDesign(p -> !has.test(p), ErrorTags.SYMMETRY_NOT_CHECKED)), hint,
                "has a " + word + " line of symmetry: its two halves match when folded.", rng);
        }
        List<String> good = new ArrayList<>(vertical ? VERTICAL : HORIZONTAL);
        good.addAll(TWO_LINES);
        return pickOne(atom, "Which one of these has a " + word + " line of symmetry?", good, List.of(
            new Wrong(vertical ? HORIZONTAL : VERTICAL, ErrorTags.LINE_DIRECTION_MIXED),
            new Wrong(HALF_TURN, ErrorTags.ROTATION_REFLECTION_MIXED),
            new Wrong(NEITHER, ErrorTags.SYMMETRY_NOT_CHECKED)), d, hint,
            "has a " + word + " line of symmetry: its two halves match when folded.", rng);
    }

    private static Question linesOfOne(String atom, String letter, String answer) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String o : List.of(VERTICAL_ONLY, HORIZONTAL_ONLY, BOTH_LINES, NO_LINE)) {
            if (!o.equals(answer)) {
                boolean swapped = List.of(VERTICAL_ONLY, HORIZONTAL_ONLY).containsAll(List.of(o, answer));
                wrong.put(o, swapped ? ErrorTags.LINE_DIRECTION_MIXED : ErrorTags.SYMMETRY_LINES_MISCOUNTED);
            }
        }
        return Question.choice(atom, "Look at the " + (Character.isDigit(letter.charAt(0)) ? "digit " : "letter ")
                + letter + " in the picture. Which lines of symmetry does it have?", answer, wrong,
            "Try an upright fold down the middle, and then a flat fold across the middle.",
            letter + " has " + answer + (answer.equals(NO_LINE) ? "." : " of symmetry."))
            .withDiagram(SymmetryDiagrams.glyphs(List.of(letter)));
    }

    private static Question twoLines(int d, SplittableRandom rng) {
        int form = d == 1 ? 0 : rng.nextInt(3);
        if (form == 1) {
            return linesOfOne("two-lines", pick(rng, TWO_LINES), BOTH_LINES);
        }
        if (form == 2) {
            boolean square = rng.nextBoolean();
            String thing = pick(rng, square ? List.of("square tile", "square handkerchief", "square sheet of paper")
                : List.of("rectangular door mat", "rectangular sheet of paper", "rectangular table top"));
            int answer = square ? 4 : 2;
            Mistakes wrong = new Mistakes(answer, 0, 8).add(square ? 2 : 4, ErrorTags.SYMMETRY_LINES_MISCOUNTED)
                .add(1, ErrorTags.SYMMETRY_LINES_MISCOUNTED).add(0, ErrorTags.SYMMETRY_LINES_MISCOUNTED);
            return Question.number("two-lines", "How many lines of symmetry does a plain " + thing + " have?",
                answer, wrong,
                "Fold a sheet that shape in every way you can. Do the halves match when you fold corner to corner?",
                square ? "A square has 4 lines of symmetry: one vertical, one horizontal and two from corner to corner."
                    : "A rectangle has 2 lines of symmetry: one vertical and one horizontal. Folded corner to corner, "
                        + "its halves do not match.");
        }
        return pickOne("two-lines", "Which one of these has both a vertical and a horizontal line of symmetry?",
            TWO_LINES, List.of(new Wrong(VERTICAL, ErrorTags.SYMMETRY_LINES_MISCOUNTED),
                new Wrong(HORIZONTAL, ErrorTags.SYMMETRY_LINES_MISCOUNTED),
                new Wrong(HALF_TURN, ErrorTags.ROTATION_REFLECTION_MIXED)), d,
            "Try an upright fold first, and then a flat fold. Both must work.",
            "matches on both sides of a vertical line and of a horizontal line.", rng);
    }

    private static Question foldToCut(int d, SplittableRandom rng) {
        String name = pick(rng, List.of("Asha", "Ravi", "Meena", "Kabir", "Zoya"));
        int form = rng.nextInt(d == 1 ? 2 : 3);
        if (form == 2) {
            return pickOne("fold-to-cut", name + " folds a sheet of paper in half, and in half again the other way. "
                    + name + " cuts a shape out at the folded corner, so both folds are lines of symmetry. Which one "
                    + "could it be when the paper is opened?", TWO_LINES,
                List.of(new Wrong(VERTICAL, ErrorTags.SYMMETRY_LINES_MISCOUNTED),
                    new Wrong(HORIZONTAL, ErrorTags.SYMMETRY_LINES_MISCOUNTED),
                    new Wrong(HALF_TURN, ErrorTags.ROTATION_REFLECTION_MIXED)), d,
                "Two folds make two lines of symmetry, one upright and one flat.",
                "has a vertical and a horizontal line of symmetry, one for each fold.", rng);
        }
        boolean upright = form == 0;
        List<String> good = upright ? VERTICAL : HORIZONTAL;
        return pickOne("fold-to-cut", name + " folds a sheet of paper once, so that the fold is "
                + (upright ? "upright" : "flat, from left to right") + ". " + name + " cuts a shape out along the fold, "
                + "so the fold is a line of symmetry. Which one could it be when the paper is opened?", good,
            List.of(new Wrong(upright ? HORIZONTAL : VERTICAL, ErrorTags.LINE_DIRECTION_MIXED),
                new Wrong(HALF_TURN, ErrorTags.ROTATION_REFLECTION_MIXED),
                new Wrong(NEITHER, ErrorTags.SYMMETRY_NOT_CHECKED)), d,
            upright ? "The left half and the right half are cut together, so they must match."
                : "The top half and the bottom half are cut together, so they must match.",
            "has a " + (upright ? "vertical" : "horizontal") + " line of symmetry, where the fold was.", rng);
    }

    private static Question halfTurn(int d, SplittableRandom rng) {
        int form = d == 1 ? 0 : rng.nextInt(3);
        String hint = "Turn your screen or your head upside down in your mind. Does it still look the same?";
        if (form == 1) {
            return halfTurnNumber(d, hint, rng);
        }
        if (form == 2) {
            Predicate<String> has = p -> p.equals(halfTurned(p));
            return pickDesign("half-turn", "Which design looks the same after a half turn?", d <= 3 ? 3 : 4, options(d),
                has, List.of(new WrongDesign(p -> !has.test(p) && reflects(p), ErrorTags.ROTATION_REFLECTION_MIXED),
                    new WrongDesign(p -> !has.test(p), ErrorTags.SYMMETRY_NOT_CHECKED)), hint,
                "looks the same after a half turn: every shaded square lands on a shaded square.", rng);
        }
        List<String> good = new ArrayList<>(HALF_TURN);
        good.addAll(TWO_LINES);
        return pickOne("half-turn", "Which one of these looks the same after a half turn?", good, List.of(
            new Wrong(VERTICAL, ErrorTags.ROTATION_REFLECTION_MIXED),
            new Wrong(HORIZONTAL, ErrorTags.ROTATION_REFLECTION_MIXED),
            new Wrong(NEITHER, ErrorTags.SYMMETRY_NOT_CHECKED)), d, hint, "looks the same after a half turn.", rng);
    }

    /** A number turned upside down, for numbers of 0, 1, 6, 8 and 9 only: 6 and 9 change places. */
    static String numberTurned(String number) {
        StringBuilder out = new StringBuilder();
        for (char c : number.toCharArray()) {
            out.insert(0, c == '6' ? '9' : c == '9' ? '6' : c);
        }
        return out.toString();
    }

    private static Question halfTurnNumber(int d, String hint, SplittableRandom rng) {
        int digits = d <= 3 ? 2 : 3;
        String answer = null;
        Map<String, String> wrong = new LinkedHashMap<>();
        while (answer == null || wrong.size() < options(d) - 1) {
            StringBuilder b = new StringBuilder(pick(rng, List.of("1", "6", "8", "9")));
            while (b.length() < digits) {
                b.append(pick(rng, List.of("0", "1", "6", "8", "9")));
            }
            String n = b.toString();
            if (numberTurned(n).equals(n)) {
                answer = answer == null ? n : answer;
            } else if (wrong.size() < options(d) - 1) {
                // Reading the same backwards (66, 868) is the usual trap.
                wrong.putIfAbsent(n, b.reverse().toString().equals(n) ? ErrorTags.ROTATION_REFLECTION_MIXED
                    : ErrorTags.SYMMETRY_NOT_CHECKED);
            }
        }
        List<String> shown = new ArrayList<>(wrong.keySet());
        shown.add(answer);
        Collections.sort(shown);
        return Question.choice("half-turn", "Which number, written as in the picture, reads the same after a half turn?",
            answer, wrong, "After a half turn, a 6 looks like a 9 and the digits come in the opposite order.",
            "After a half turn " + answer + " still reads " + answer + ".")
            .withDiagram(SymmetryDiagrams.glyphs(shown));
    }

    // Designs: squares row by row from the top, 1 shaded and 0 white (3 by 3 or 4 by 4).

    private static int side(String p) {
        return p.length() == 9 ? 3 : 4;
    }

    static String quarterTurned(String p) {
        int n = side(p);
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                out.append(p.charAt((n - 1 - c) * n + r));
            }
        }
        return out.toString();
    }

    static String halfTurned(String p) {
        return new StringBuilder(p).reverse().toString();
    }

    /** The left and right halves change places. */
    static String flipAcross(String p) {
        int n = side(p);
        StringBuilder out = new StringBuilder();
        for (int r = 0; r < n; r++) {
            out.append(new StringBuilder(p.substring(r * n, r * n + n)).reverse());
        }
        return out.toString();
    }

    /** The top and bottom halves change places. */
    static String flipDown(String p) {
        return halfTurned(flipAcross(p));
    }

    /** Whether any line, upright, flat or corner to corner, is a line of symmetry. */
    static boolean reflects(String p) {
        return p.equals(flipAcross(p)) || p.equals(flipDown(p)) || p.equals(flipAcross(quarterTurned(p)))
            || p.equals(flipDown(quarterTurned(p)));
    }

    /**
     * A random design that passes {@code test}. Half of the tries are made symmetrical on purpose (a design laid over
     * its own flips or turns), so even rare kinds come up quickly.
     */
    private static String design(int n, Predicate<String> test, SplittableRandom rng) {
        for (int tries = 0; tries < 20_000; tries++) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < n * n; i++) {
                b.append(rng.nextInt(10) < 3 ? '1' : '0');
            }
            String p = b.toString();
            p = switch (rng.nextInt(8)) {
                case 0 -> over(p, halfTurned(p));
                case 1 -> over(over(p, halfTurned(p)), over(quarterTurned(p), halfTurned(quarterTurned(p))));
                case 2 -> over(p, flipAcross(p));
                case 3 -> over(p, flipDown(p));
                default -> p;
            };
            long shaded = p.chars().filter(c -> c == '1').count();
            if (shaded >= 3 && shaded <= n * n - 3 && test.test(p)) {
                return p;
            }
        }
        throw new IllegalStateException("no design found");
    }

    private static String over(String a, String b) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < a.length(); i++) {
            out.append(a.charAt(i) == '1' || b.charAt(i) == '1' ? '1' : '0');
        }
        return out.toString();
    }

    private record WrongDesign(Predicate<String> test, String tag) {
    }

    /** Designs A to C or D, one of which passes {@code good}; the kinds of wrong design are used in order. */
    private static Question pickDesign(String atom, String stem, int n, int options, Predicate<String> good,
                                       List<WrongDesign> kinds, String hint, String reason, SplittableRandom rng) {
        Map<String, String> tags = new LinkedHashMap<>();
        String right = design(n, good, rng);
        tags.put(right, "");
        for (int i = 0; tags.size() < options; i++) {
            WrongDesign w = kinds.get(i % kinds.size());
            tags.putIfAbsent(design(n, w.test(), rng), w.tag());
        }
        return lettered(atom, stem, right, tags, null, hint, reason, rng);
    }

    /** The question over shuffled, lettered designs, with a block's first print on top when there is one. */
    private static Question lettered(String atom, String stem, String right, Map<String, String> tags, String block,
                                     String hint, String reason, SplittableRandom rng) {
        List<String> designs = new ArrayList<>(tags.keySet());
        MulFacts69Generator.shuffle(designs, rng);
        List<String> labels = new ArrayList<>();
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 0; i < designs.size(); i++) {
            String letter = String.valueOf((char) ('A' + i));
            labels.add(letter);
            if (!designs.get(i).equals(right)) {
                wrong.put("design " + letter, tags.get(designs.get(i)));
            }
        }
        String letter = labels.get(designs.indexOf(right));
        if (block != null) {
            labels.add(0, "1st print");
            designs.add(0, block);
        }
        return Question.choice(atom, stem, "design " + letter, wrong, hint, "Design " + letter + " " + reason)
            .withDiagram(SymmetryDiagrams.designs(labels, designs));
    }

    private static Question quarterTurn(int d, SplittableRandom rng) {
        Predicate<String> has = p -> p.equals(quarterTurned(p));
        int n = d <= 2 ? 3 : 4;
        String turn = d >= 3 && rng.nextInt(3) == 0 ? "three-quarter turn" : "quarter turn";
        return pickDesign("quarter-turn", "Which design looks the same after a " + turn + "?", n, options(d), has, List.of(
            new WrongDesign(p -> !has.test(p) && p.equals(halfTurned(p)), ErrorTags.HALF_FOR_QUARTER_TURN),
            new WrongDesign(p -> !p.equals(halfTurned(p)) && reflects(p), ErrorTags.ROTATION_REFLECTION_MIXED),
            new WrongDesign(p -> !p.equals(halfTurned(p)), ErrorTags.SYMMETRY_NOT_CHECKED)),
            "Follow one shaded corner or edge square as it turns. Does it land on a shaded square?",
            "looks the same after a " + turn + ": every shaded square lands on a shaded square.", rng);
    }

    private static Question sortByKind(int d, SplittableRandom rng) {
        String answer = pick(rng, List.of(REFLECTION, ROTATIONAL, BOTH_KINDS, NO_KIND));
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String o : List.of(REFLECTION, ROTATIONAL, BOTH_KINDS, NO_KIND)) {
            if (!o.equals(answer)) {
                wrong.put(o, answer.equals(NO_KIND) || o.equals(NO_KIND) ? ErrorTags.SYMMETRY_NOT_CHECKED
                    : ErrorTags.ROTATION_REFLECTION_MIXED);
            }
        }
        String hint = "Try every fold, corner to corner too: do the halves match? Then try turning it by a half turn or less.";
        String why = switch (answer) {
            case REFLECTION -> "Its halves match when folded, but it looks different after every part turn.";
            case ROTATIONAL -> "It looks the same after a part turn, but no fold makes its halves match.";
            case BOTH_KINDS -> "Its halves match when folded, and it looks the same after a part turn.";
            default -> "No fold makes its halves match, and it looks different after every part turn.";
        };
        if (d <= 2 || rng.nextBoolean()) {
            String letter = pick(rng, switch (answer) {
                case REFLECTION -> rng.nextBoolean() ? VERTICAL : HORIZONTAL;
                case ROTATIONAL -> HALF_TURN;
                case BOTH_KINDS -> TWO_LINES;
                default -> NEITHER;
            });
            return Question.choice("both-symmetries", "Look at the "
                    + (Character.isDigit(letter.charAt(0)) ? "digit " : "letter ") + letter
                    + " in the picture. Which kind of symmetry does it have?", answer, wrong, hint,
                why + " So it has " + answer + ".").withDiagram(SymmetryDiagrams.glyphs(List.of(letter)));
        }
        boolean fold = answer.equals(REFLECTION) || answer.equals(BOTH_KINDS);
        boolean turn = answer.equals(ROTATIONAL) || answer.equals(BOTH_KINDS);
        String p = design(rng.nextBoolean() ? 3 : 4,
            x -> reflects(x) == fold && x.equals(halfTurned(x)) == turn, rng);
        return Question.choice("both-symmetries", "Look at the design in the picture. Which kind of symmetry does it have?",
            answer, wrong, hint, why + " So it has " + answer + ".")
            .withDiagram(SymmetryDiagrams.designs(null, List.of(p)));
    }

    /** One shaded square of a symmetrical design is left white; only that square puts the symmetry back. */
    private static Question completeDesign(int d, SplittableRandom rng) {
        boolean quarter = d >= 3 && rng.nextBoolean();
        int n = d <= 2 ? 3 : 4;
        Predicate<String> has = quarter ? p -> p.equals(quarterTurned(p)) : p -> p.equals(halfTurned(p));
        String full = design(n, has, rng);
        List<Integer> shaded = new ArrayList<>();
        List<Integer> white = new ArrayList<>();
        for (int i = 0; i < full.length(); i++) {
            // The middle square of a 3 by 3 design turns onto itself, so it never needs shading.
            if (full.charAt(i) == '0') {
                white.add(i);
            } else if (i != full.length() - 1 - i) {
                shaded.add(i);
            }
        }
        int missing = pick(rng, shaded);
        MulFacts69Generator.shuffle(white, rng);
        List<Integer> marked = new ArrayList<>(white.subList(0, options(d) - 1));
        marked.add(missing);
        Collections.sort(marked);
        StringBuilder shown = new StringBuilder(full);
        Map<String, String> wrong = new LinkedHashMap<>();
        String answer = null;
        int opposite = full.length() - 1 - missing;
        int across = opposite / n * n + (n - 1 - opposite % n);
        int down = (n - 1 - opposite / n) * n + opposite % n;
        for (int i = 0; i < marked.size(); i++) {
            char letter = (char) ('A' + i);
            int at = marked.get(i);
            shown.setCharAt(at, letter);
            if (at == missing) {
                answer = "square " + letter;
            } else {
                wrong.put("square " + letter, at == across || at == down ? ErrorTags.ROTATION_REFLECTION_MIXED
                    : ErrorTags.SYMMETRY_NOT_CHECKED);
            }
        }
        String turn = quarter ? "quarter turn" : "half turn";
        return Question.choice("complete-design", "Shade one more square so that the design looks the same after a " + turn
                + ". Which square should you shade?", answer, wrong,
            "Turn the design in your mind. Which shaded square lands on a white one?",
            "With " + answer + " shaded, every shaded square lands on a shaded square after a " + turn + ".")
            .withDiagram(SymmetryDiagrams.designs(null, List.of(shown.toString())));
    }

    /** A block with no symmetry, so its four prints all look different. */
    private static Question blockPrint(int d, SplittableRandom rng) {
        String block = design(3, p -> !p.equals(halfTurned(p)) && !reflects(p), rng);
        String quarter = quarterTurned(block);
        String half = halfTurned(block);
        String back = halfTurned(quarter);
        int k = d <= 2 ? between(rng, 1, 2) : between(rng, 1, 3);
        String right = List.of(quarter, half, back).get(k - 1);
        String turn = switch (k) {
            case 1 -> "a quarter turn clockwise";
            case 2 -> "a half turn";
            default -> "a quarter turn anti-clockwise";
        };
        Map<String, String> tags = new LinkedHashMap<>();
        tags.put(right, "");
        if (k != 2) {
            tags.put(k == 1 ? back : quarter, ErrorTags.CLOCKWISE_MIXED);
        }
        tags.putIfAbsent(flipAcross(block), ErrorTags.ROTATION_REFLECTION_MIXED);
        if (options(d) > 3 || k == 2) {
            tags.putIfAbsent(k == 2 ? quarter : half, ErrorTags.TURN_SIZE_MIXED);
        }
        if (tags.size() < options(d)) {
            tags.putIfAbsent(block, ErrorTags.TURN_SIZE_MIXED);
        }
        return lettered("block-print", "The design at the top is the first print from a block. Then the block is given " + turn
                + " and stamped again. Which design is the second print?", right, tags, block,
            "Pick one shaded square of the first print and follow where it goes as the block turns.",
            "is the first print after " + turn + ".", rng);
    }
}
