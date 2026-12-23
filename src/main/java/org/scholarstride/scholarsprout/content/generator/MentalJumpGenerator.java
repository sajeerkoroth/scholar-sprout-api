package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ADD.MENTAL}, the Grade 2 part only (chapters NCERT.JM2.C03 and C06): 10 more and 10 less on the
 * 100-chart, and jumping tens first, then ones, on a bead string or number line (57 + 34 as 57 + 30 + 4). No
 * doubles or near doubles. Numbers stay within 0–99. Atoms: {@code ten-more}, {@code ten-less}, {@code jump-add},
 * {@code jump-sub}. By difficulty: 1–2 ten more or less; 3 jumps that stay inside a ten; 4–5 jumps whose ones cross
 * a ten.
 */
final class MentalJumpGenerator extends ChapterGenerator {

    static final String SKILL = "M.ADD.MENTAL";
    static final List<String> ATOMS = List.of("ten-more", "ten-less", "jump-add", "jump-sub");

    MentalJumpGenerator() {
        super("mental-jumps", Map.of(SKILL, ATOMS), Map.of(
            "ten-more", "finding 10 more", "ten-less", "finding 10 less",
            "jump-add", "jumping on in tens and ones", "jump-sub", "jumping back in tens and ones"));
    }

    /** C03 has 10 more and 10 less on the chart only; C06 jumps tens, then ones (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of("NCERT.JM2.C03", List.of("ten-more", "ten-less"),
            "NCERT.JM2.C06", List.of("jump-add", "jump-sub"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return d <= 2 ? pick(rng, List.of("ten-more", "ten-less")) : pick(rng, List.of("jump-add", "jump-sub"));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        boolean crossing = d >= 4;
        return switch (atom) {
            case "ten-more" -> {
                int n = between(rng, 1, 89);
                Mistakes m = new Mistakes(n + 10, 0, 99).add(n + 1, ErrorTags.TENS_ONES_MIXED)
                    .add(n - 10, ErrorTags.WRONG_DIRECTION).add(n + 20, ErrorTags.OFF_BY_TEN);
                yield Question.number("ten-more", "What is 10 more than " + n + "?", n + 10, m,
                    "Ten more: the tens digit goes up by one and the ones stay the same.",
                    "10 more than " + n + " is " + (n + 10) + ".");
            }
            case "ten-less" -> {
                int n = between(rng, 11, 99);
                Mistakes m = new Mistakes(n - 10, 0, 99).add(n - 1, ErrorTags.TENS_ONES_MIXED)
                    .add(n + 10, ErrorTags.WRONG_DIRECTION).add(n - 20, ErrorTags.OFF_BY_TEN);
                yield Question.number("ten-less", "What is 10 less than " + n + "?", n - 10, m,
                    "Ten less: the tens digit goes down by one and the ones stay the same.",
                    "10 less than " + n + " is " + (n - 10) + ".");
            }
            case "jump-add" -> jumpAdd(crossing, rng);
            default -> jumpSub(crossing, rng);
        };
    }

    private static Question jumpAdd(boolean crossing, SplittableRandom rng) {
        int a;
        int tens;
        int ones;
        do {
            a = between(rng, 10, 88);
            tens = between(rng, 1, 8);
            ones = between(rng, 1, 9);
        } while (a + 10 * tens + ones > 99 || (a % 10 + ones >= 10) != crossing);
        int answer = a + 10 * tens + ones;
        Mistakes m = new Mistakes(answer, 0, 99).add(a + tens + ones, ErrorTags.TENS_ONES_MIXED);
        if (crossing) {
            m.add(answer - 10, ErrorTags.FORGOT_CARRY);
        }
        return Question.number("jump-add", "Start at " + a + ". Jump on " + count(tens, "ten", "tens") + ", then "
                + count(ones, "one", "ones") + ". Where do you land?", answer, m,
            "Make the jumps of ten first, then count on the ones.",
            a + " + " + (10 * tens) + " = " + (a + 10 * tens) + ", then + " + ones + " = " + answer + ".");
    }

    private static Question jumpSub(boolean crossing, SplittableRandom rng) {
        int a;
        int tens;
        int ones;
        do {
            a = between(rng, 21, 99);
            tens = between(rng, 1, 8);
            ones = between(rng, 1, 9);
        } while (a - 10 * tens - ones < 0 || (a % 10 < ones) != crossing);
        int answer = a - 10 * tens - ones;
        Mistakes m = new Mistakes(answer, 0, 99).add(a - tens - ones, ErrorTags.TENS_ONES_MIXED)
            .add(a + 10 * tens + ones, ErrorTags.WRONG_DIRECTION);
        if (crossing) {
            m.add(answer + 10, ErrorTags.FORGOT_BORROW);
        }
        return Question.number("jump-sub", "Start at " + a + ". Jump back " + count(tens, "ten", "tens")
                + ", then " + count(ones, "one", "ones") + ". Where do you land?", answer, m,
            "Make the jumps back of ten first, then count back the ones.",
            a + " − " + (10 * tens) + " = " + (a - 10 * tens) + ", then − " + ones + " = " + answer + ".");
    }
}
