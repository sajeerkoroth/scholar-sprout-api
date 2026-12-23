package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.FlatShape;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.Pointing;
import org.scholarstride.scholarsprout.content.diagram.ShapeDiagrams;

/**
 * Patterns for Grade 2 (chapters NCERT.JM2.C03 and NCERT.JM2.C04). Scope from the cards: repeating patterns with
 * units of up to 3 shapes or letters, or 4 for a triangle making quarter turns (C04); rows of shapes that grow by the
 * same number and letter pairs that move one letter on (C04); number patterns adding the same number, up to 50 (C04);
 * counting back by 1, 2, 3, 5 and 10, patterns on the 100-chart with jumps of 3, 5, 7 and 10, and growing block
 * patterns of up to 3 steps, all within 1–100 (C03). Skills and atoms:
 * <ul>
 *   <li>{@code M.ALG.GROW}: {@code add-same} (C04, up to 50), {@code chart-pattern}, {@code decreasing-pattern},
 *       {@code block-pattern} (with a picture of 3 block towers). Difficulty: 1 adding the same and block towers;
 *       2 adds counting back; 3 and up adds the 100-chart and adding up to 10 each time, and from 4 the missing
 *       number can be in the middle.</li>
 *   <li>{@code M.ALG.REPEAT}: {@code shape-pattern} (with a picture), {@code letter-pattern},
 *       {@code growing-shape-pattern} and {@code turning-pattern} (with pictures), {@code letter-sequence} (AB, BC,
 *       CD). Difficulty: 1 units of 2 (circle, square); 2 adds units of 3 with one shape twice, growing rows and
 *       letter pairs; 3 adds units of 3 different shapes and turning; from 4 the missing one can be in the middle.</li>
 * </ul>
 * {@code M.ALG.GROW} also has Grade 5 limits (chapter NCERT.MM5.C04 O5, docs#60): patterns in sums of consecutive
 * numbers, called "numbers that come one after another". Atoms: {@code consecutive-next-sum} (3 + 4 + 5 = 12,
 * 4 + 5 + 6 = 15, what next), {@code consecutive-sum} (3 or 5 numbers, 4 as well at difficulty 5; to 20 at difficulty
 * 1, 50 at 2, 99 at 3, 999 from 4) and {@code consecutive-middle} (the middle number from the total).
 *
 * <p>{@code M.ALG.REPEAT} has Grade 5 limits too (chapter NCERT.MM5.C07 O1, docs#60): weaving designs of two rows that
 * take turns, each with a rule such as 2 over, 1 under. Atoms: {@code weave-rule}, {@code weave-missing} (two hidden
 * squares), {@code weave-row} (the rule of a later row) and {@code weave-count}. Difficulty: 1 and 2 reading a rule and
 * hidden squares; 3 and up all. A request without {@code grade} gets Grade 2's.
 */
final class PatternGenerator extends ChapterGenerator {

    static final String GROW = "M.ALG.GROW";
    static final String REPEAT = "M.ALG.REPEAT";

    private static final List<Integer> CHART_STEPS = List.of(3, 5, 7, 10);
    private static final List<Integer> BACK_STEPS = List.of(1, 2, 3, 5, 10);
    /** Letters for letter patterns; none is a word on its own (A, I), so no hint or question gives one away. */
    private static final List<List<String>> LETTERS = List.of(List.of("P", "Q", "R"), List.of("X", "Y", "Z"),
        List.of("K", "L", "M"), List.of("S", "T", "U"), List.of("D", "E", "F"));
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<String> SHAPE_MAKERS = List.of("{n} stamps shapes in a row on paper.",
        "{n} puts coloured tiles in a row.", "{n} makes a border of shapes for a card.",
        "{n} draws a pattern of shapes on the floor with chalk.");
    private static final List<String> LETTER_MAKERS = List.of("{n} writes a letter pattern.",
        "{n} stamps letters in a row.", "{n} makes a name tag border with letters.");

    PatternGenerator() {
        super("patterns-grade2", Map.of(
            GROW, List.of("add-same", "chart-pattern", "decreasing-pattern", "block-pattern", "consecutive-next-sum",
                "consecutive-sum", "consecutive-middle"),
            REPEAT, List.of("shape-pattern", "letter-pattern", "growing-shape-pattern", "letter-sequence",
                "turning-pattern", "weave-rule", "weave-missing", "weave-row", "weave-count")),
            LABELS);
    }

    private static final Map<String, String> LABELS = Map.ofEntries(
        Map.entry("add-same", "patterns that add the same number"),
        Map.entry("chart-pattern", "patterns on the 100 chart"),
        Map.entry("decreasing-pattern", "patterns that count back"),
        Map.entry("block-pattern", "growing block patterns"), Map.entry("shape-pattern", "shape patterns"),
        Map.entry("letter-pattern", "letter patterns"),
        Map.entry("growing-shape-pattern", "growing shape patterns"),
        Map.entry("letter-sequence", "letter pairs that move on"),
        Map.entry("turning-pattern", "patterns that turn"), Map.entry("consecutive-next-sum", "patterns in sums"),
        Map.entry("consecutive-sum", "adding numbers in a row the quick way"),
        Map.entry("consecutive-middle", "finding the middle number from a total"),
        Map.entry("weave-rule", "weaving rules"), Map.entry("weave-missing", "filling gaps in a weaving design"),
        Map.entry("weave-row", "weaving rows that take turns"), Map.entry("weave-count", "counting overs and unders"));

    private static final List<String> GROW_ATOMS = List.of("add-same", "chart-pattern", "decreasing-pattern",
        "block-pattern");
    private static final List<String> GROW5_ATOMS = List.of("consecutive-next-sum", "consecutive-sum",
        "consecutive-middle");
    /** In the order they open: two at difficulty 1, four at 2, all from 3. */
    private static final List<String> REPEAT_ATOMS = List.of("shape-pattern", "letter-pattern",
        "growing-shape-pattern", "letter-sequence", "turning-pattern");
    private static final List<String> REPEAT5_ATOMS = List.of("weave-rule", "weave-missing", "weave-row", "weave-count");

    @Override
    public List<Integer> grades(String skill) {
        return List.of(2, 5);
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        if (skill.equals(REPEAT)) {
            return grade >= 5 ? REPEAT5_ATOMS : REPEAT_ATOMS;
        }
        return grade >= 5 ? GROW5_ATOMS : GROW_ATOMS;
    }

    /** Grade 2: C04 adds the same number each time; the other growing patterns are C03 (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return skill.equals(GROW) ? Map.of("NCERT.JM2.C03", List.of("chart-pattern", "decreasing-pattern",
            "block-pattern"), "NCERT.JM2.C04", List.of("add-same")) : Map.of();
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        if (grade < 5) {
            return pickAtom(skill, d, rng);
        }
        if (skill.equals(REPEAT)) {
            return pick(rng, d <= 2 ? REPEAT5_ATOMS.subList(0, 2) : REPEAT5_ATOMS);
        }
        return d <= 2 ? pick(rng, List.of("consecutive-next-sum", "consecutive-sum")) : pick(rng, GROW5_ATOMS);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, SplittableRandom rng) {
        if (grade < 5) {
            return question(skill, atom, d, rng);
        }
        return switch (atom) {
            case "consecutive-next-sum" -> nextSum(d, rng);
            case "consecutive-sum" -> consecutiveSum(d, rng);
            case "consecutive-middle" -> consecutiveMiddle(d, rng);
            case "weave-rule" -> weaveRule(rng);
            case "weave-missing" -> weaveMissing(rng);
            case "weave-row" -> weaveRow(rng);
            default -> weaveCount(d, rng);
        };
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(REPEAT)) {
            return pick(rng, REPEAT_ATOMS.subList(0, d == 1 ? 2 : d == 2 ? 4 : 5));
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("add-same", "block-pattern"));
            case 2 -> pick(rng, List.of("add-same", "block-pattern", "decreasing-pattern"));
            default -> pick(rng, GROW_ATOMS);
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "add-same" -> addSame(d, rng);
            case "chart-pattern" -> chartPattern(d, rng);
            case "decreasing-pattern" -> decreasing(rng);
            case "block-pattern" -> blocks(rng);
            case "shape-pattern" -> shapePattern(d, rng);
            case "growing-shape-pattern" -> growingShapes(rng);
            case "letter-sequence" -> letterSequence(d, rng);
            case "turning-pattern" -> turning(d, rng);
            default -> letterPattern(d, rng);
        };
    }

    // Growing number patterns

    private static String list(List<Integer> terms, int hidden) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < terms.size(); i++) {
            parts.add(i == hidden ? "?" : Integer.toString(terms.get(i)));
        }
        return String.join(", ", parts);
    }

    private static List<Integer> terms(int start, int step, int count) {
        List<Integer> terms = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            terms.add(start + i * step);
        }
        return terms;
    }

    /** A question on {@code terms} with the term at {@code hidden} replaced by a question mark. */
    private static Question numberPattern(String atom, String intro, List<Integer> terms, int hidden, int step,
                                          int max) {
        int answer = terms.get(hidden);
        boolean next = hidden == terms.size() - 1;
        String ask = next ? "What number comes next?" : "Which number is missing?";
        Mistakes m = new Mistakes(answer, 0, max);
        int before = terms.get(hidden - 1);
        m.add(before + Integer.signum(step), ErrorTags.WRONG_STEP).add(answer + step, ErrorTags.WRONG_STEP)
            .add(before - step, ErrorTags.WRONG_DIRECTION).add(before, ErrorTags.WRONG_STEP);
        String jump = step > 0 ? "adds " + step : "takes away " + -step;
        return Question.number(atom, intro + " " + ask + " " + list(terms, hidden), answer, m,
            "Find how much the pattern changes from one number to the next.",
            "Each number " + jump + ", so the missing number is " + before + (step > 0 ? " + " : " − ")
                + Math.abs(step) + " = " + answer + ".");
    }

    /** C04: patterns that add the same number go up to 50. */
    private static final int SAME_LIMIT = 50;

    private static Question addSame(int d, SplittableRandom rng) {
        int step = between(rng, 2, d <= 2 ? 5 : 10);
        int count = 5;
        int start = between(rng, 1, Math.min(9, SAME_LIMIT - (count - 1) * step));
        List<Integer> terms = terms(start, step, count);
        int hidden = d >= 4 && rng.nextBoolean() ? between(rng, 2, count - 2) : count - 1;
        return numberPattern("add-same", pick(rng, NAMES) + " makes a number pattern.", terms, hidden, step,
            SAME_LIMIT);
    }

    private static Question chartPattern(int d, SplittableRandom rng) {
        int step = pick(rng, CHART_STEPS);
        int count = 5;
        int start = between(rng, 1, Math.min(20, 100 - (count - 1) * step));
        List<Integer> terms = terms(start, step, count);
        int hidden = d >= 4 ? between(rng, 1, count - 1) : between(rng, 2, count - 2);
        return numberPattern("chart-pattern", pick(rng, NAMES) + " colours a pattern on the 100-chart.", terms,
            hidden, step, 100);
    }

    private static Question decreasing(SplittableRandom rng) {
        int step = pick(rng, BACK_STEPS);
        int count = 5;
        int start = between(rng, (count - 1) * step + 1, 100);
        List<Integer> terms = terms(start, -step, count);
        return numberPattern("decreasing-pattern", pick(rng, NAMES) + " counts back in a pattern.", terms,
            count - 1, -step, 100);
    }

    private static Question blocks(SplittableRandom rng) {
        int step = between(rng, 1, 3);
        int first = between(rng, 1, 10 - 3 * step);
        List<Integer> towers = List.of(first, first + step, first + 2 * step);
        int answer = first + 3 * step;
        Mistakes m = new Mistakes(answer, 0, 20).add(towers.get(2) + 1, ErrorTags.WRONG_STEP)
            .add(answer + step, ErrorTags.WRONG_STEP).add(towers.get(2), ErrorTags.WRONG_STEP);
        String who = pick(rng, NAMES);
        Question q = Question.number("block-pattern", who + " builds block towers that grow in a pattern. How many "
                + "blocks will the next tower have?", answer, m,
            "Count how many blocks each tower adds to the one before it.",
            "Each tower has " + count(step, "block", "blocks") + " more than the one before, so the next has "
                + towers.get(2) + " + " + step + " = " + answer + ".");
        return q.withDiagram(Diagrams.blockStack(towers, null));
    }

    // Sums of consecutive numbers (Grade 5)

    private static final int MAX5 = 99_999;

    /** The first of {@code count} consecutive numbers, the last at most 20, 50, 99 or 999 by difficulty. */
    private static int firstOf(int count, int d, SplittableRandom rng) {
        int[] range = switch (d) {
            case 1 -> new int[] {2, 20};
            case 2 -> new int[] {8, 50};
            case 3 -> new int[] {21, 99};
            default -> new int[] {101, 999};
        };
        return between(rng, range[0], range[1] - count + 1);
    }

    private static int sum(int first, int count) {
        return count * first + count * (count - 1) / 2;
    }

    private static String addition(int first, int count) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            parts.add(n(first + i));
        }
        return String.join(" + ", parts);
    }

    private static Question nextSum(int d, SplittableRandom rng) {
        int count = d <= 2 ? 3 : between(rng, 3, 4);
        int first = firstOf(count + 2, d, rng);
        int answer = sum(first + 2, count);
        Mistakes m = new Mistakes(answer, 0, MAX5).add(answer - count + 1, ErrorTags.WRONG_STEP)
            .add(answer + count, ErrorTags.WRONG_STEP).add(answer - 2 * count, ErrorTags.WRONG_DIRECTION);
        return Question.number("consecutive-next-sum", pick(rng, NAMES) + " sees a pattern in these sums: "
                + addition(first, count) + " = " + n(sum(first, count)) + ", " + addition(first + 1, count) + " = "
                + n(sum(first + 1, count)) + ". What is the next one? " + addition(first + 2, count) + " = ?", answer, m,
            "Every number in the sum grows by one each time. What does that do to the total?",
            "Each of the " + count + " numbers is 1 more, so the total goes up by " + count + ": "
                + n(sum(first + 1, count)) + " + " + count + " = " + n(answer) + ".");
    }

    private static Question consecutiveSum(int d, SplittableRandom rng) {
        int count = d == 1 ? 3 : d == 5 ? between(rng, 3, 5) : pick(rng, List.of(3, 5));
        int first = firstOf(count, d, rng);
        int answer = sum(first, count);
        int last = first + count - 1;
        Mistakes m = new Mistakes(answer, 0, MAX5).add(count * first, ErrorTags.CONSECUTIVE_END_USED)
            .add(count * last, ErrorTags.CONSECUTIVE_END_USED);
        String stem = "Find a quick way to add these numbers. " + addition(first, count) + " = ?";
        if (count == 4) {
            int pair = first + last;
            return Question.number("consecutive-sum", stem, answer, m.add(pair, ErrorTags.OFF_BY_ONE_GROUP),
                "Pair the first number with the last, and the two in the middle.",
                n(first) + " + " + n(last) + " = " + n(pair) + ", and the two middle numbers make " + n(pair)
                    + " too: 2 × " + n(pair) + " = " + n(answer) + ".");
        }
        int middle = first + count / 2;
        m.add((count - 1) * middle, ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("consecutive-sum", stem, answer, m,
            "Look at the middle number. The numbers on its two sides balance each other.",
            "The numbers balance around the middle one, " + n(middle) + ", so the total is " + count + " × " + n(middle)
                + " = " + n(answer) + ".");
    }

    private static Question consecutiveMiddle(int d, SplittableRandom rng) {
        int count = d <= 3 ? 3 : pick(rng, List.of(3, 5));
        int first = firstOf(count, Math.min(d, 3), rng);
        int answer = first + count / 2;
        int total = sum(first, count);
        Mistakes m = new Mistakes(answer, 0, MAX5).add(first, ErrorTags.CONSECUTIVE_END_USED)
            .add(first + count - 1, ErrorTags.CONSECUTIVE_END_USED)
            .add(total - count, ErrorTags.SUBTRACTED_NOT_SHARED);
        return Question.number("consecutive-middle", pick(rng, NAMES) + " adds " + (count == 3 ? "three" : "five")
                + " numbers that come one after another. The total is " + n(total) + ". What is the middle number?",
            answer, m, "The numbers on the two sides of the middle one balance each other, so the total is the middle "
                + "number taken a few times.",
            n(total) + " ÷ " + count + " = " + n(answer) + ". Check: " + addition(first, count) + " = " + n(total) + ".");
    }

    // Repeating patterns

    /** A repeating unit of 2 or 3 positions over {@code kinds} different things, as indexes 0, 1, 2. */
    private static List<Integer> unit(int d, SplittableRandom rng) {
        List<List<Integer>> units = new ArrayList<>();
        units.add(List.of(0, 1));
        if (d >= 2) {
            units.add(List.of(0, 0, 1));
            units.add(List.of(0, 1, 1));
        }
        if (d >= 3) {
            units.add(List.of(0, 1, 2));
        }
        return pick(rng, units);
    }

    /**
     * The pattern as unit positions: two full units and part of a third, then one more place; the hidden place is
     * the last, or from difficulty 4 sometimes one after the first full unit, so a whole unit is always shown.
     */
    private record Layout(List<Integer> sequence, int hidden) {
    }

    private static Layout layout(List<Integer> unit, int d, SplittableRandom rng) {
        int length = 2 * unit.size() + rng.nextInt(unit.size()) + 1;
        List<Integer> sequence = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            sequence.add(unit.get(i % unit.size()));
        }
        int hidden = d >= 4 && rng.nextBoolean() ? between(rng, unit.size(), length - 2) : length - 1;
        return new Layout(sequence, hidden);
    }

    private static <T> Map<String, String> wrongFromPattern(List<T> used, List<T> all, T answer,
                                                           java.util.function.Function<T, String> word) {
        Map<String, String> wrong = new LinkedHashMap<>();
        for (T t : used) {
            if (!t.equals(answer)) {
                wrong.put(word.apply(t), ErrorTags.PATTERN_UNIT_BROKEN);
            }
        }
        for (T t : all) {
            if (!t.equals(answer)) {
                wrong.putIfAbsent(word.apply(t), ErrorTags.PATTERN_UNIT_BROKEN);
            }
        }
        return wrong;
    }

    private static Question shapePattern(int d, SplittableRandom rng) {
        List<Integer> unit = unit(d, rng);
        List<FlatShape> shapes = new ArrayList<>(List.of(FlatShape.values()));
        MulFacts69Generator.shuffle(shapes, rng);
        Layout layout = layout(unit, d, rng);
        List<FlatShape> row = new ArrayList<>();
        for (int i = 0; i < layout.sequence().size(); i++) {
            row.add(i == layout.hidden() ? null : shapes.get(layout.sequence().get(i)));
        }
        FlatShape answer = shapes.get(layout.sequence().get(layout.hidden()));
        List<FlatShape> used = unit.stream().distinct().map(shapes::get).toList();
        String stem = pick(rng, SHAPE_MAKERS).replace("{n}", pick(rng, NAMES))
            + " Which shape goes where the question mark is?";
        String unitWords = unit.stream().map(i -> shapes.get(i).word()).collect(Collectors.joining(", "));
        Question q = Question.choice("shape-pattern", stem, answer.word(),
            wrongFromPattern(used, List.of(FlatShape.values()), answer, FlatShape::word),
            "Find the part that repeats, then say the pattern out loud.",
            "The part that repeats is " + unitWords + ", so a " + answer.word() + " goes there.");
        return q.withDiagram(Diagrams.shapeRow(row));
    }

    private static Question letterPattern(int d, SplittableRandom rng) {
        List<Integer> unit = unit(d, rng);
        List<String> letters = new ArrayList<>(pick(rng, LETTERS));
        MulFacts69Generator.shuffle(letters, rng);
        Layout layout = layout(unit, d, rng);
        List<String> shown = new ArrayList<>();
        for (int i = 0; i < layout.sequence().size(); i++) {
            shown.add(i == layout.hidden() ? "?" : letters.get(layout.sequence().get(i)));
        }
        String answer = letters.get(layout.sequence().get(layout.hidden()));
        List<String> used = unit.stream().distinct().map(letters::get).toList();
        String unitWords = unit.stream().map(letters::get).collect(Collectors.joining(", "));
        String stem = pick(rng, LETTER_MAKERS).replace("{n}", pick(rng, NAMES)) + " Which letter goes where the "
            + "question mark is? " + String.join(", ", shown);
        return Question.choice("letter-pattern", stem, answer, wrongFromPattern(used, letters, answer, s -> s),
            "Find the part that repeats, then say the pattern out loud.",
            "The part that repeats is " + unitWords + ", so the missing letter is " + answer + ".");
    }

    /** Three rows of one shape, each longer than the last by the same number; the child finds the next row. */
    private static Question growingShapes(SplittableRandom rng) {
        int step = between(rng, 1, 3);
        int first = between(rng, 1, Diagrams.MAX_ROW_SHAPES - 2 * step);
        List<Integer> rows = List.of(first, first + step, first + 2 * step);
        int last = rows.get(2);
        int answer = last + step;
        FlatShape shape = pick(rng, List.of(FlatShape.values()));
        Mistakes m = new Mistakes(answer, 0, 20).add(last + 1, ErrorTags.WRONG_STEP)
            .add(answer + step, ErrorTags.WRONG_STEP).add(last, ErrorTags.WRONG_STEP)
            .add(rows.get(0) + rows.get(1) + last, ErrorTags.COUNTED_ALL);
        Question q = Question.number("growing-shape-pattern", pick(rng, NAMES) + " stamps rows of " + shape.word()
                + "s. The rows grow in a pattern. How many " + shape.word() + "s will the next row have?", answer, m,
            "Count how many each row adds to the one above it.",
            "Each row has " + step + " more than the one above, so the next has " + last + " + " + step + " = " + answer
                + ".");
        return q.withDiagram(Diagrams.shapeSteps(shape, rows));
    }

    /** Pairs of neighbouring letters, each pair one letter on: AB, BC, CD. */
    private static Question letterSequence(int d, SplittableRandom rng) {
        int count = between(rng, 4, 5);
        int start;
        do {
            // Leaves room for the wrong answer one pair too far.
            start = between(rng, 0, 24 - count);
        } while (hasPair(start, count, 'H') || hasPair(start, count, 'N'));
        int hidden = d >= 4 && rng.nextBoolean() ? between(rng, 1, count - 2) : count - 1;
        List<String> shown = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            shown.add(i == hidden ? "?" : letters(start + i, start + i + 1));
        }
        int at = start + hidden;
        String answer = letters(at, at + 1);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(letters(at - 1, at), ErrorTags.WRONG_STEP);
        wrong.put(letters(at + 1, at + 2), ErrorTags.WRONG_STEP);
        wrong.put(letters(at, at + 2), ErrorTags.WRONG_STEP);
        wrong.put(letters(at + 1, at), ErrorTags.WRONG_DIRECTION);
        return Question.choice("letter-sequence", pick(rng, LETTER_MAKERS).replace("{n}", pick(rng, NAMES))
                + " Which letters go where the question mark is? " + String.join(", ", shown), answer, wrong,
            "Look at the first letter of each pair. Say the alphabet to see how it moves.",
            "Each pair moves one letter on, so after " + letters(at - 1, at) + " comes " + answer + ".");
    }

    /** Whether the pairs include the one starting with {@code letter}: HI and NO would be read aloud as words. */
    private static boolean hasPair(int start, int count, char letter) {
        int at = letter - 'A';
        return at >= start && at < start + count;
    }

    private static String letters(int first, int second) {
        return "" + (char) ('A' + first) + (char) ('A' + second);
    }

    /** A triangle making a quarter turn each time, either way round, so it repeats after four. */
    private static Question turning(int d, SplittableRandom rng) {
        List<Pointing> ways = List.of(Pointing.values());
        int first = rng.nextInt(4);
        int turn = rng.nextBoolean() ? 1 : 3;
        int length = between(rng, 6, 8);
        int hidden = d >= 4 && rng.nextBoolean() ? between(rng, 4, length - 2) : length - 1;
        List<Pointing> full = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            full.add(ways.get((first + i * turn) % 4));
        }
        List<Pointing> row = new ArrayList<>(full);
        row.set(hidden, null);
        Pointing answer = full.get(hidden);
        String unit = full.subList(0, 4).stream().map(Pointing::word).collect(Collectors.joining(", "));
        return Question.choice("turning-pattern", pick(rng, NAMES) + " stamps a triangle again and again, turning it the "
                + "same way each time. Which way does the triangle point where the question mark is?", answer.word(),
            wrongFromPattern(ways, ways, answer, Pointing::word),
            "Follow the tip of the triangle and see how it turns each time.",
            "The triangle points " + unit + ", and then starts again. After " + full.get(hidden - 1).word() + " it points "
                + answer.word() + ".")
            .withDiagram(Diagrams.turningRow(row));
    }

    // Weaving (Grade 5)

    /** A row's rule: the strip goes over some, then under some, again and again. */
    private record Weave(int over, int under) {

        String words() {
            return over + " over, " + under + " under";
        }

        String row(int cols) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < cols; c++) {
                row.append(c % (over + under) < over ? '1' : '0');
            }
            return row.toString();
        }
    }

    private static final List<Weave> WEAVES = List.of(new Weave(1, 1), new Weave(2, 1), new Weave(1, 2), new Weave(2, 2),
        new Weave(3, 1), new Weave(1, 3));
    private static final List<String> WEAVERS = List.of("{n} weaves a mat from paper strips.", "{n} weaves a basket.",
        "{n} plans a mat on squared paper.", "{n} weaves a palm-leaf fan.");

    /** Two different rules for the two rows that take turns. */
    private static List<Weave> twoRules(SplittableRandom rng) {
        List<Weave> rules = new ArrayList<>(WEAVES);
        MulFacts69Generator.shuffle(rules, rng);
        return rules.subList(0, 2);
    }

    private static String weaver(SplittableRandom rng) {
        return pick(rng, WEAVERS).replace("{n}", pick(rng, NAMES));
    }

    private static Map<String, String> wrongRules(Weave right, Weave otherRow) {
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(new Weave(right.under(), right.over()).words(), ErrorTags.WEAVE_RULE_REVERSED);
        wrong.putIfAbsent(otherRow.words(), ErrorTags.WEAVE_ROW_MIXED);
        for (Weave w : WEAVES) {
            wrong.putIfAbsent(w.words(), ErrorTags.PATTERN_UNIT_BROKEN);
        }
        return wrong;
    }

    private static Question weaveRule(SplittableRandom rng) {
        List<Weave> two = twoRules(rng);
        int cols = between(rng, 9, 11);
        int row = between(rng, 1, 2);
        Weave right = two.get(row - 1);
        return Question.choice("weave-rule", weaver(rng) + " Shaded squares go over and white squares go under. Which rule "
                + "does row " + row + " repeat?", right.words(), wrongRules(right, two.get(2 - row)),
            "Start at the left. Count the shaded squares together, then the white ones.",
            "From the left, row " + row + " goes " + right.words() + ", again and again.")
            .withDiagram(ShapeDiagrams.weave(List.of(two.get(0).row(cols), two.get(1).row(cols))));
    }

    private static Question weaveMissing(SplittableRandom rng) {
        List<Weave> two = twoRules(rng);
        int cols = between(rng, 9, 11);
        int row = between(rng, 3, 4);
        int at = between(rng, 3, cols - 2);
        List<String> rows = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            rows.add(two.get(r % 2).row(cols));
        }
        String full = rows.get(row - 1);
        String other = rows.get(row - 2);
        rows.set(row - 1, full.substring(0, at) + "??" + full.substring(at + 2));
        String answer = squares(full, at);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String o : List.of("over, over", "over, under", "under, over", "under, under")) {
            wrong.put(o, o.equals(squares(other, at)) ? ErrorTags.WEAVE_ROW_MIXED : ErrorTags.PATTERN_UNIT_BROKEN);
        }
        return Question.choice("weave-missing", weaver(rng) + " Rows 1 and 2 take turns all the way down. Shaded squares go "
                + "over and white squares go under. What goes in the two squares with question marks, from left to right?",
            answer, wrong,
            "Find the row above with the same rule and look at the same places.",
            "Row " + row + " is the same as row " + (row - 2) + ", so the squares are " + answer + ".")
            .withDiagram(ShapeDiagrams.weave(rows));
    }

    private static String squares(String row, int at) {
        return (row.charAt(at) == '1' ? "over" : "under") + ", " + (row.charAt(at + 1) == '1' ? "over" : "under");
    }

    private static Question weaveRow(SplittableRandom rng) {
        List<Weave> two = twoRules(rng);
        int row = between(rng, 5, 20);
        Weave right = two.get((row - 1) % 2);
        return Question.choice("weave-row", weaver(rng) + " Row 1 is " + two.get(0).words() + ". Row 2 is "
                + two.get(1).words() + ". These two rows take turns. What is the rule for row " + row + "?", right.words(),
            wrongRules(right, two.get(row % 2)), "Is the row number odd or even? Which of the first two rows is like it?",
            "Row " + row + " is " + (row % 2 == 1 ? "an odd row, like row 1" : "an even row, like row 2") + ": "
                + right.words() + ".");
    }

    private static Question weaveCount(int d, SplittableRandom rng) {
        Weave w = pick(rng, WEAVES.subList(1, WEAVES.size()));
        int times = between(rng, 3, d <= 2 ? 5 : 9);
        boolean over = rng.nextBoolean();
        int each = over ? w.over() : w.under();
        int other = over ? w.under() : w.over();
        int all = times * (w.over() + w.under());
        int answer = times * each;
        Mistakes m = new Mistakes(answer, 0, 60).add(times * other, ErrorTags.WEAVE_RULE_REVERSED)
            .add(all, ErrorTags.COUNTED_ALL).add(times, ErrorTags.PATTERN_UNIT_BROKEN);
        String word = over ? "over" : "under";
        return Question.number("weave-count", weaver(rng) + " One strip follows the rule " + w.words() + ", again and again, "
                + "and crosses " + all + " strips. How many strips does it go " + word + "?", answer, m,
            "How many strips does the rule use up each time it is repeated?",
            "The rule uses " + (w.over() + w.under()) + " strips, so it repeats " + times + " times: " + times + " × " + each
                + " = " + answer + " " + word + ".");
    }
}
