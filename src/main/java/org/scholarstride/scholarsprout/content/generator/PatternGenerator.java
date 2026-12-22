package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.FlatShape;

/**
 * Patterns for Grade 2 (chapters NCERT.JM2.C03 and NCERT.JM2.C04). Scope from the cards: repeating patterns with
 * units of up to 3 shapes or letters (C04); number patterns adding the same number each time, up to 30 (C04);
 * counting back by 1, 2, 3, 5 and 10, patterns on the 100-chart with jumps of 3, 5, 7 and 10, and growing block
 * patterns of up to 3 steps, all within 1–100 (C03). Skills and atoms:
 * <ul>
 *   <li>{@code M.ALG.GROW}: {@code add-same} (C04, up to 30), {@code chart-pattern}, {@code decreasing-pattern},
 *       {@code block-pattern} (with a picture of 3 block towers). Difficulty: 1 adding the same and block towers;
 *       2 adds counting back; 3 and up adds the 100-chart, and from 4 the missing number can be in the middle.</li>
 *   <li>{@code M.ALG.REPEAT}: {@code shape-pattern} (with a picture), {@code letter-pattern}. Difficulty: 1 units
 *       of 2 (circle, square); 2 adds units of 3 with one shape twice; 3 adds units of 3 different shapes; from 4
 *       the missing one can be in the middle.</li>
 * </ul>
 * {@code M.ALG.GROW} also has Grade 5 limits (chapter NCERT.MM5.C04 O5, docs#60): patterns in sums of consecutive
 * numbers, called "numbers that come one after another". Atoms: {@code consecutive-next-sum} (3 + 4 + 5 = 12,
 * 4 + 5 + 6 = 15, what next), {@code consecutive-sum} (3 or 5 numbers, 4 as well at difficulty 5; to 20 at difficulty
 * 1, 50 at 2, 99 at 3, 999 from 4) and {@code consecutive-middle} (the middle number from the total). A request
 * without {@code grade} gets Grade 2's.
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
            REPEAT, List.of("shape-pattern", "letter-pattern")), Map.of(
            "add-same", "patterns that add the same number", "chart-pattern", "patterns on the 100 chart",
            "decreasing-pattern", "patterns that count back", "block-pattern", "growing block patterns",
            "shape-pattern", "shape patterns", "letter-pattern", "letter patterns",
            "consecutive-next-sum", "patterns in sums", "consecutive-sum", "adding numbers in a row the quick way",
            "consecutive-middle", "finding the middle number from a total"));
    }

    private static final List<String> GROW_ATOMS = List.of("add-same", "chart-pattern", "decreasing-pattern",
        "block-pattern");
    private static final List<String> GROW5_ATOMS = List.of("consecutive-next-sum", "consecutive-sum",
        "consecutive-middle");

    @Override
    public List<Integer> grades(String skill) {
        return skill.equals(GROW) ? List.of(2, 5) : List.of();
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return !skill.equals(GROW) ? atoms(skill) : grade >= 5 ? GROW5_ATOMS : GROW_ATOMS;
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        if (grade < 5) {
            return pickAtom(skill, d, rng);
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
            default -> consecutiveMiddle(d, rng);
        };
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(REPEAT)) {
            return pick(rng, atoms(REPEAT));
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

    private static Question addSame(int d, SplittableRandom rng) {
        int step = between(rng, 2, 5);
        int count = 5;
        int start = between(rng, 1, Math.min(9, 30 - (count - 1) * step));
        List<Integer> terms = terms(start, step, count);
        int hidden = d >= 4 && rng.nextBoolean() ? between(rng, 2, count - 2) : count - 1;
        return numberPattern("add-same", pick(rng, NAMES) + " makes a number pattern.", terms, hidden, step, 30);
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
}
