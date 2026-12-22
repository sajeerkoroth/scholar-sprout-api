package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

/**
 * {@code M.NUM.COMPARE100}, comparing and ordering numbers to 100 (chapters NCERT.JM2.C01 and C03). Scope: whole
 * numbers 0–100; tens first, then ones; before, after and between. Atoms by difficulty:
 * <ol>
 *   <li>{@code compare-tens}: largest or smallest of three numbers with different tens</li>
 *   <li>{@code compare-ones}: largest or smallest of four, two of them with the same tens</li>
 *   <li>{@code before-after-between}: the number just after, just before or between</li>
 *   <li>{@code largest-from-digits}: the largest or smallest 2-digit number from two digits</li>
 *   <li>{@code order-descending}: which list goes from largest to smallest</li>
 * </ol>
 * In compare items one number always has the biggest (or smallest) ones digit without being the answer, so
 * comparing ones first picks a wrong option.
 */
final class Compare100Generator extends ChapterGenerator {

    static final String SKILL = "M.NUM.COMPARE100";
    static final List<String> ATOMS = List.of("compare-tens", "compare-ones", "before-after-between",
        "largest-from-digits", "order-descending");

    Compare100Generator() {
        super("compare-100", Map.of(SKILL, ATOMS), Map.of(
            "compare-tens", "comparing numbers by their tens",
            "compare-ones", "comparing ones when the tens match",
            "before-after-between", "numbers before, after and between",
            "largest-from-digits", "making the largest and smallest numbers",
            "order-descending", "putting numbers in order"));
    }

    /** C01 compares and orders; C03 finds the number before, after or between (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of("NCERT.JM2.C01", List.of("compare-tens", "compare-ones", "largest-from-digits",
            "order-descending"), "NCERT.JM2.C03", List.of("before-after-between"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return ATOMS.get(d - 1);
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "compare-tens" -> compare(rng, false);
            case "compare-ones" -> compare(rng, true);
            case "before-after-between" -> beforeAfter(rng);
            case "largest-from-digits" -> fromDigits(rng);
            default -> order(rng);
        };
    }

    /**
     * Largest: answer {@code t·10+o2}; {@code (t−1)·10+9} has the bigger ones digit; the smallest has fewer tens
     * still. With {@code sameTens}, {@code t·10+o1} (o1 &lt; o2) is there too. Smallest mirrors it.
     */
    private static Question compare(SplittableRandom rng, boolean sameTens) {
        boolean largest = rng.nextBoolean();
        Map<String, String> wrong = new LinkedHashMap<>();
        int answer;
        if (largest) {
            int t = between(rng, 3, 9);
            int o2 = between(rng, 2, 8);
            answer = 10 * t + o2;
            wrong.put(Integer.toString(10 * (t - 1) + 9), ErrorTags.COMPARED_ONES_FIRST);
            wrong.put(Integer.toString(10 * between(rng, 1, t - 2) + between(rng, 0, 8)), ErrorTags.WRONG_DIRECTION);
            if (sameTens) {
                wrong.put(Integer.toString(10 * t + between(rng, 0, o2 - 1)), ErrorTags.COMPARED_TENS_ONLY);
            }
        } else {
            int t = between(rng, 1, 7);
            int o1 = between(rng, 1, 7);
            answer = 10 * t + o1;
            wrong.put(Integer.toString(10 * (t + 1)), ErrorTags.COMPARED_ONES_FIRST);
            wrong.put(Integer.toString(10 * between(rng, t + 2, 9) + between(rng, 1, 9)), ErrorTags.WRONG_DIRECTION);
            if (sameTens) {
                wrong.put(Integer.toString(10 * t + between(rng, o1 + 1, 9)), ErrorTags.COMPARED_TENS_ONLY);
            }
        }
        List<String> shown = new ArrayList<>(wrong.keySet());
        shown.add(Integer.toString(answer));
        MulFacts69Generator.shuffle(shown, rng);
        String word = largest ? "largest" : "smallest";
        return Question.choice(sameTens ? "compare-ones" : "compare-tens",
            "Which number is the " + word + ": " + join(shown) + "?", Integer.toString(answer), wrong,
            "Look at the tens first. If the tens are the same, look at the ones.",
            answer + " is the " + word + ": compare the tens first, then the ones.").offeringAll();
    }

    private static Question beforeAfter(SplittableRandom rng) {
        // Half the time the answer crosses a ten (59 → 60, 70 → 69), where children slip most.
        boolean crossing = rng.nextBoolean();
        String hint = "Count on or back by one, and watch the tens change.";
        return switch (rng.nextInt(3)) {
            case 0 -> {
                int n = crossing ? 10 * between(rng, 1, 9) + 9 : between(rng, 10, 98);
                n = Math.min(n, 98);
                Mistakes m = new Mistakes(n + 1, 0, 100).add(n - 1, ErrorTags.WRONG_DIRECTION)
                    .add(n + 2, ErrorTags.OFF_BY_ONE).add(n + 11, ErrorTags.OFF_BY_TEN);
                yield Question.number("before-after-between", "Which number comes just after " + n + "?", n + 1,
                    m, hint, (n + 1) + " comes just after " + n + ".");
            }
            case 1 -> {
                int n = crossing ? 10 * between(rng, 2, 9) : between(rng, 11, 99);
                Mistakes m = new Mistakes(n - 1, 0, 100).add(n + 1, ErrorTags.WRONG_DIRECTION)
                    .add(n - 2, ErrorTags.OFF_BY_ONE).add(n - 11, ErrorTags.OFF_BY_TEN);
                yield Question.number("before-after-between", "Which number comes just before " + n + "?", n - 1,
                    m, hint, (n - 1) + " comes just before " + n + ".");
            }
            default -> {
                int n = crossing ? 10 * between(rng, 1, 9) - 1 : between(rng, 10, 97);
                Mistakes m = new Mistakes(n + 1, 0, 100).add(n + 3, ErrorTags.OFF_BY_ONE)
                    .add(n - 1, ErrorTags.OFF_BY_ONE).add(n + 11, ErrorTags.OFF_BY_TEN);
                yield Question.number("before-after-between", "Which number comes between " + n + " and "
                    + (n + 2) + "?", n + 1, m, hint, (n + 1) + " comes between " + n + " and " + (n + 2) + ".");
            }
        };
    }

    private static Question fromDigits(SplittableRandom rng) {
        int a = between(rng, 1, 9);
        int b = between(rng, 1, 8);
        if (b >= a) {
            b++;
        }
        int hi = Math.max(a, b);
        int lo = Math.min(a, b);
        boolean largest = rng.nextBoolean();
        int answer = largest ? 10 * hi + lo : 10 * lo + hi;
        int other = largest ? 10 * lo + hi : 10 * hi + lo;
        Mistakes m = new Mistakes(answer, 0, 100).add(other, ErrorTags.WRONG_DIRECTION)
            .add(a + b, ErrorTags.TENS_ONES_MIXED);
        String word = largest ? "largest" : "smallest";
        return Question.number("largest-from-digits", "Use the digits " + a + " and " + b
                + " once each. What is the " + word + " 2-digit number you can make?", answer, m,
            largest ? "Put the bigger digit in the tens place." : "Put the smaller digit in the tens place.",
            "The tens digit matters most, so the " + word + " number is " + answer + ".");
    }

    private static Question order(SplittableRandom rng) {
        List<Integer> nums;
        List<Integer> desc;
        List<Integer> byOnes;
        do {
            nums = new ArrayList<>();
            List<Integer> tens = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9));
            List<Integer> ones = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9));
            MulFacts69Generator.shuffle(tens, rng);
            MulFacts69Generator.shuffle(ones, rng);
            for (int i = 0; i < 4; i++) {
                nums.add(10 * tens.get(i) + ones.get(i));
            }
            desc = nums.stream().sorted(Comparator.reverseOrder()).toList();
            byOnes = nums.stream().sorted(Comparator.comparingInt((Integer n) -> n % 10).reversed()).toList();
        } while (byOnes.equals(desc) || byOnes.equals(desc.reversed()));
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(join(desc.reversed()), ErrorTags.WRONG_DIRECTION);
        wrong.put(join(byOnes), ErrorTags.COMPARED_ONES_FIRST);
        return Question.choice("order-descending", "Put " + join(nums)
                + " in order from largest to smallest. Which list is right?", join(desc), wrong,
            "Find the number with the most tens first.", "From largest to smallest: " + join(desc) + ".");
    }

    private static String join(List<?> items) {
        return items.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
