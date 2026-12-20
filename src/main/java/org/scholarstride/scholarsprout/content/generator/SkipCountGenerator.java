package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * {@code M.NUM.SKIP}, skip counting on and back (chapter NCERT.JM2.C03). Scope: numbers 1–100 (0 allowed as a
 * landing point); jumps of 1, 2, 3, 5, 7 and 10; counting on and back only. Atoms: {@code skip-2},
 * {@code skip-3}, {@code skip-5}, {@code skip-7}, {@code skip-10} (what comes next, counting on),
 * {@code count-back} (counting back in 1s, 2s, 3s, 5s or 10s) and {@code will-land} (which number will you land on).
 * By difficulty:
 * <ol>
 *   <li>on in 2s, 5s or 10s from a multiple of the jump</li>
 *   <li>on in 2s, 5s or 10s from any start</li>
 *   <li>on in 3s, or back in 2s, 5s or 10s</li>
 *   <li>back in 1s, 2s, 3s, 5s or 10s, or which number you land on</li>
 *   <li>on in 7s or 3s, or which number you land on in 3s or 7s</li>
 * </ol>
 * At difficulty 1–3 a sequence whose next number falls inside a 20-step number line comes with one, its four
 * numbers marked by dots (docs#61); in practice jumps of 2 and 3. The line never marks or ends at the answer.
 */
final class SkipCountGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.SKIP";
    static final List<String> ATOMS = List.of("skip-2", "skip-3", "skip-5", "skip-7", "skip-10", "count-back",
        "will-land");

    SkipCountGenerator() {
        super("skip-count", Map.of(SKILL, ATOMS), Map.of(
            "skip-2", "counting in 2s", "skip-3", "counting in 3s", "skip-5", "counting in 5s",
            "skip-7", "counting in 7s", "skip-10", "counting in 10s", "count-back", "counting back",
            "will-land", "seeing where the jumps land"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1, 2 -> pick(rng, List.of("skip-2", "skip-5", "skip-10"));
            case 3 -> pick(rng, List.of("skip-3", "count-back"));
            case 4 -> pick(rng, List.of("count-back", "count-back", "will-land"));
            default -> pick(rng, List.of("skip-7", "skip-3", "will-land"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "count-back" -> back(d, rng);
            case "will-land" -> willLand(d, rng);
            default -> on(Integer.parseInt(atom.substring("skip-".length())), d, rng);
        };
    }

    private static Question on(int k, int d, SplittableRandom rng) {
        int s = between(rng, 0, 100 - 4 * k);
        if (d == 1) {
            s -= s % k;
        }
        List<Integer> seq = List.of(s, s + k, s + 2 * k, s + 3 * k);
        int last = s + 3 * k;
        int answer = last + k;
        Mistakes m = new Mistakes(answer, 0, 100).add(last + 1, ErrorTags.WRONG_STEP)
            .add(last - k, ErrorTags.WRONG_DIRECTION).add(answer + k, ErrorTags.WRONG_STEP);
        Question q = Question.number("skip-" + k, "What comes next? " + join(seq) + ", ?", answer, m,
            "Find how much each number grows by, then make the same jump again.",
            "Each jump adds " + k + ". " + last + " + " + k + " = " + answer + ".");
        return d <= 3 ? withLine(q, seq, answer, Math.clamp(s - 2, 0, 80)) : q;
    }

    private static Question back(int d, SplittableRandom rng) {
        int k = d <= 3 ? pick(rng, List.of(2, 5, 10)) : pick(rng, List.of(1, 2, 3, 5, 10));
        int s = between(rng, 4 * k, 100);
        if (d == 1) {
            s -= s % k;
        }
        List<Integer> seq = List.of(s, s - k, s - 2 * k, s - 3 * k);
        int last = s - 3 * k;
        int answer = last - k;
        Mistakes m = new Mistakes(answer, 0, 100).add(last - 1, ErrorTags.WRONG_STEP)
            .add(last + k, ErrorTags.WRONG_DIRECTION).add(answer - k, ErrorTags.WRONG_STEP);
        Question q = Question.number("count-back", "What comes next? " + join(seq) + ", ?", answer, m,
            "Find how much each number goes down by, then jump back the same amount.",
            "Each jump takes away " + k + ". " + last + " − " + k + " = " + answer + ".");
        return d <= 3 ? withLine(q, seq, answer, Math.clamp(s - 18, 0, 80)) : q;
    }

    /**
     * Adds a 20-step number line from {@code from} with the sequence marked by dots, when the answer lies strictly
     * inside it: never at an end, whose label (and alt text) would give it away.
     */
    private static Question withLine(Question q, List<Integer> seq, int answer, int from) {
        int to = from + 20;
        if (answer <= from || answer >= to || seq.stream().anyMatch(n -> n < from || n > to)) {
            return q;
        }
        return q.withDiagram(Diagrams.numberLine(from, to, 1, seq.stream().map(n -> n - from).toList(), null));
    }

    private static Question willLand(int d, SplittableRandom rng) {
        int k = d <= 3 ? pick(rng, List.of(2, 5, 10)) : d == 4 ? pick(rng, List.of(2, 3, 5, 10))
            : pick(rng, List.of(3, 7));
        int s = between(rng, 1, 20);
        int jumps = between(rng, 3, Math.min(8, (99 - s) / k)); // answer + 1 stays within 100
        int answer = s + jumps * k;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(Integer.toString(answer + 1), ErrorTags.OFF_BY_ONE);
        wrong.put(Integer.toString(answer - 1), ErrorTags.OFF_BY_ONE);
        List<Integer> shown = new ArrayList<>(List.of(answer, answer + 1, answer - 1));
        MulFacts69Generator.shuffle(shown, rng);
        return Question.choice("will-land", "Start at " + s + " and jump on " + k
                + " each time. Which of these numbers will you land on: " + join(shown) + "?",
            Integer.toString(answer), wrong, "Keep making the same jump and see which number you reach.",
            "Jumping on " + k + " from " + s + " lands on " + answer + " after " + jumps + " jumps.");
    }

    private static String join(List<Integer> items) {
        return items.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
