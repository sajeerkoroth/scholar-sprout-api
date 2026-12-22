package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.NUM.PV100}, tens and ones to 100 (chapters NCERT.JM2.C01 and C03). Scope: whole numbers 0–100, tens
 * and ones only, no hundreds column. Atoms by difficulty:
 * <ol>
 *   <li>{@code tens-ones-to-number}: 4 tens and 3 ones make which number?</li>
 *   <li>{@code number-to-tens-ones}: how many tens (or ones) are in 67?</li>
 *   <li>{@code split-tens-ones}: 52 = 50 + ?</li>
 *   <li>{@code tens-make-100}: 7 tens and how many more tens make 100?</li>
 *   <li>{@code group-tens}: 47 shells in bags of 10: how many full bags, or how many left over?</li>
 * </ol>
 * Numbers whose tens and ones digits differ by at least 2 are used where a tens-ones mix-up must be a wrong option.
 */
final class PlaceValue100Generator extends ChapterGenerator {

    static final String SKILL = "M.NUM.PV100";
    static final List<String> ATOMS = List.of("tens-ones-to-number", "number-to-tens-ones", "split-tens-ones",
        "tens-make-100", "group-tens");
    private static final List<String> THINGS = List.of("shells", "beads", "sticks", "flowers", "balloons");

    PlaceValue100Generator() {
        super("pv-100", Map.of(SKILL, ATOMS), Map.of(
            "tens-ones-to-number", "making numbers from tens and ones",
            "number-to-tens-ones", "finding the tens and ones in a number",
            "split-tens-ones", "splitting a number into tens and ones",
            "tens-make-100", "tens that make 100",
            "group-tens", "grouping things in tens"));
    }

    /** C03 only reads and places numbers on a string of tens and ones; the rest is C01 (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of("NCERT.JM2.C01", ATOMS,
            "NCERT.JM2.C03", List.of("tens-ones-to-number", "number-to-tens-ones"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return ATOMS.get(d - 1);
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "tens-ones-to-number" -> tensOnesToNumber(rng);
            case "number-to-tens-ones" -> numberToTensOnes(rng);
            case "split-tens-ones" -> split(rng);
            case "tens-make-100" -> tensMake100(rng);
            default -> groupTens(rng);
        };
    }

    private static Question tensOnesToNumber(SplittableRandom rng) {
        int t = between(rng, 1, 9);
        int o = between(rng, 1, 9);
        if (o == t) {
            o = o == 9 ? 1 : o + 1;
        }
        int n = 10 * t + o;
        Mistakes m = new Mistakes(n, 0, 100)
            .add(10 * o + t, ErrorTags.SWAPPED_DIGITS)
            .add(t + o, ErrorTags.TENS_ONES_MIXED)
            .add(n + 10, ErrorTags.OFF_BY_TEN)
            .add(n - 10, ErrorTags.OFF_BY_TEN);
        return Question.number("tens-ones-to-number",
            count(t, "ten", "tens") + " and " + count(o, "one", "ones") + " make which number?", n, m,
            "Each ten is ten ones. Write the tens digit first, then the ones digit.",
            count(t, "ten", "tens") + " make " + (10 * t) + ". " + (10 * t) + " and " + o + " more make " + n + ".");
    }

    /** A 2-digit number whose digits differ by at least 2 and whose ones digit is not 0. */
    private static int spreadNumber(SplittableRandom rng) {
        while (true) {
            int t = between(rng, 1, 9);
            int o = between(rng, 1, 9);
            if (Math.abs(t - o) >= 2) {
                return 10 * t + o;
            }
        }
    }

    private static Question numberToTensOnes(SplittableRandom rng) {
        int n = spreadNumber(rng);
        int t = n / 10;
        int o = n % 10;
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(t, 0, 100).add(o, ErrorTags.TENS_ONES_MIXED)
                .add(t + 1, ErrorTags.OFF_BY_ONE).add(t - 1, ErrorTags.OFF_BY_ONE);
            return Question.number("number-to-tens-ones", "How many tens are in " + n + "?", t, m,
                "The left digit tells you the tens.", n + " is " + count(t, "ten", "tens") + " and "
                    + count(o, "one", "ones") + ", so it has " + t + ".");
        }
        Mistakes m = new Mistakes(o, 0, 100).add(t, ErrorTags.TENS_ONES_MIXED)
            .add(o + 1, ErrorTags.OFF_BY_ONE).add(o - 1, ErrorTags.OFF_BY_ONE);
        return Question.number("number-to-tens-ones", "How many ones are in " + n + "?", o, m,
            "The right digit tells you the ones.", n + " is " + count(t, "ten", "tens") + " and "
                + count(o, "one", "ones") + ", so it has " + o + ".");
    }

    private static Question split(SplittableRandom rng) {
        int n = spreadNumber(rng);
        int t = n / 10;
        int o = n % 10;
        String hint = "Split the number into its tens part and its ones part.";
        String explanation = n + " = " + (10 * t) + " + " + o + ".";
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(o, 0, 100).add(t, ErrorTags.TENS_ONES_MIXED).add(n, ErrorTags.TENS_ONES_MIXED);
            return Question.number("split-tens-ones", n + " = " + (10 * t) + " + ?", o, m, hint, explanation);
        }
        Mistakes m = new Mistakes(10 * t, 0, 100).add(t, ErrorTags.TENS_ONES_MIXED)
            .add(10 * o, ErrorTags.TENS_ONES_MIXED);
        return Question.number("split-tens-ones", n + " = ? + " + o, 10 * t, m, hint, explanation);
    }

    private static Question tensMake100(SplittableRandom rng) {
        int t = between(rng, 1, 9);
        int answer = 10 - t;
        Mistakes m = new Mistakes(answer, 0, 100).add(100 - t, ErrorTags.TENS_ONES_MIXED)
            .add(10 * answer, ErrorTags.TENS_ONES_MIXED).add(answer + 1, ErrorTags.OFF_BY_ONE)
            .add(answer - 1, ErrorTags.OFF_BY_ONE);
        return Question.number("tens-make-100", count(t, "ten", "tens") + " and how many more tens make 100?",
            answer, m, "Ten tens make one hundred. Count on in tens until you reach ten tens.",
            count(t, "ten", "tens") + " and " + count(answer, "ten", "tens") + " make 10 tens, which is 100.");
    }

    private static Question groupTens(SplittableRandom rng) {
        int n = spreadNumber(rng);
        int t = n / 10;
        int o = n % 10;
        String things = pick(rng, THINGS);
        String explanation = n + " is " + count(t, "ten", "tens") + " and " + count(o, "one", "ones") + ": "
            + count(t, "full bag", "full bags") + " and " + o + " left over.";
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(t, 0, 100).add(o, ErrorTags.TENS_ONES_MIXED)
                .add(t + 1, ErrorTags.OFF_BY_ONE).add(t - 1, ErrorTags.OFF_BY_ONE);
            return Question.number("group-tens", "There are " + n + " " + things
                + ". How many full bags of 10 can you fill?", t, m, "Each full bag is one ten.", explanation);
        }
        Mistakes m = new Mistakes(o, 0, 100).add(t, ErrorTags.TENS_ONES_MIXED)
            .add(o + 1, ErrorTags.OFF_BY_ONE).add(o - 1, ErrorTags.OFF_BY_ONE);
        return Question.number("group-tens", "There are " + n + " " + things
            + ". You fill bags of 10. How many are left over?", o, m,
            "Fill as many bags of ten as you can. The loose ones are left over.", explanation);
    }
}
