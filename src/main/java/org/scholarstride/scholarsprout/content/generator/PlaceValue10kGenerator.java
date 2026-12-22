package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

/**
 * {@code M.NUM.PV10K}, numbers to 99,999 (chapter NCERT.MM5.C01, docs#60). Scope: whole numbers up to 99,999 with
 * Indian commas, place-value chart to ten thousands, no lakhs. Difficulty 1–2 use 4-digit numbers, 3–5 use 5-digit
 * numbers. Atoms, with the difficulties that pick them by default:
 * <ul>
 *   <li>{@code read-5digit} (1, 3): a place-value chart or a number name to figures</li>
 *   <li>{@code expanded-form} (1, 4): 45,078 = 40,000 + 5,000 + ? + 8, or the parts back to the number</li>
 *   <li>{@code compare-5digit} (2, 5): largest or smallest, where more digits beats a bigger first digit
 *       (9,990 &lt; 49,014); at 5, also a number between two others</li>
 *   <li>{@code count-by-step} (2, 4): sequences going up or down by 1, 10, 100 or 1,000</li>
 *   <li>{@code write-number-name} (3): which name is the number's</li>
 *   <li>{@code regroup-place-value} (3, 5): ₹100 notes in ₹7,934; 983 = 90 tens + ? ones</li>
 *   <li>{@code order-numbers} (4): which list is in order</li>
 *   <li>{@code digit-swap} (5): swap two digits to make the largest or smallest number</li>
 * </ul>
 */
final class PlaceValue10kGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.PV10K";
    static final List<String> ATOMS = List.of("read-5digit", "write-number-name", "compare-5digit", "order-numbers",
        "expanded-form", "regroup-place-value", "digit-swap", "count-by-step");
    private static final List<String> PLACES = List.of("ten thousand", "thousand", "hundred", "ten", "one");
    private static final int MAX = 99_999;

    PlaceValue10kGenerator() {
        super("pv-10k", Map.of(SKILL, ATOMS), Map.of(
            "read-5digit", "reading big numbers",
            "write-number-name", "number names",
            "compare-5digit", "comparing big numbers",
            "order-numbers", "putting big numbers in order",
            "expanded-form", "expanded form",
            "regroup-place-value", "counting the hundreds and tens in a number",
            "digit-swap", "swapping digits",
            "count-by-step", "counting on in big steps"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> pick(rng, List.of("read-5digit", "expanded-form"));
            case 2 -> pick(rng, List.of("compare-5digit", "count-by-step"));
            case 3 -> pick(rng, List.of("write-number-name", "read-5digit", "regroup-place-value"));
            case 4 -> pick(rng, List.of("order-numbers", "count-by-step", "expanded-form"));
            default -> pick(rng, List.of("digit-swap", "regroup-place-value", "compare-5digit"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "read-5digit" -> read(d, rng);
            case "write-number-name" -> name(d, rng);
            case "compare-5digit" -> d == 5 && rng.nextBoolean() ? inBetween(rng) : compare(d, rng);
            case "order-numbers" -> order(d, rng);
            case "expanded-form" -> expanded(d, rng);
            case "regroup-place-value" -> regroup(d, rng);
            case "digit-swap" -> swap(d, rng);
            default -> countByStep(d, rng);
        };
    }

    // Numbers

    static List<Integer> digits(int n) {
        return Integer.toString(n).chars().map(c -> c - '0').boxed().toList();
    }

    static int number(List<Integer> digits) {
        int n = 0;
        for (int d : digits) {
            n = 10 * n + d;
        }
        return n;
    }

    /** 4 digits at difficulty 1–2, 5 from 3. */
    private static int length(int d) {
        return d <= 2 ? 4 : 5;
    }

    /**
     * A number of {@code len} digits with exactly one 0, not first, and two neighbouring digits that differ and are
     * not 0 (so a zero mistake and a swap mistake both give a different number).
     */
    private static int withZero(int len, SplittableRandom rng) {
        while (true) {
            List<Integer> ds = new ArrayList<>();
            ds.add(between(rng, 1, 9));
            for (int i = 1; i < len; i++) {
                ds.add(between(rng, 1, 9));
            }
            ds.set(between(rng, 1, len - 1), 0);
            if (swapNeighbours(number(ds)) > 0) {
                return number(ds);
            }
        }
    }

    /** The number with its zeros left out: 45,078 → 4,578. */
    static int dropZeros(int n) {
        return number(digits(n).stream().filter(x -> x != 0).toList());
    }

    /** The first two neighbouring non-zero digits that differ, swapped; -1 when there are none. */
    private static int swapNeighbours(int n) {
        List<Integer> ds = new ArrayList<>(digits(n));
        for (int i = 0; i + 1 < ds.size(); i++) {
            if (ds.get(i) != 0 && ds.get(i + 1) != 0 && !ds.get(i).equals(ds.get(i + 1))) {
                int t = ds.get(i);
                ds.set(i, ds.get(i + 1));
                ds.set(i + 1, t);
                return number(ds);
            }
        }
        return -1;
    }

    /** The same digits with the 0 moved one place right (or left when it is last). */
    private static int moveZero(int n) {
        List<Integer> ds = new ArrayList<>(digits(n));
        int z = ds.indexOf(0);
        int to = z + 1 < ds.size() ? z + 1 : z - 1;
        ds.set(z, ds.get(to));
        ds.set(to, 0);
        return number(ds);
    }

    /** {@code 4 ten thousands, 5 thousands, 0 hundreds, 7 tens and 8 ones}. */
    private static String chart(int n) {
        List<Integer> ds = digits(n);
        List<String> parts = new ArrayList<>();
        int offset = PLACES.size() - ds.size();
        for (int i = 0; i < ds.size(); i++) {
            String place = PLACES.get(offset + i);
            parts.add(ds.get(i) + " " + place + (ds.get(i) == 1 ? "" : "s"));
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    /** The non-zero place values of {@code n}, largest first: 45,078 → [40000, 5000, 70, 8]. */
    private static List<Integer> parts(int n) {
        List<Integer> ds = digits(n);
        List<Integer> parts = new ArrayList<>();
        for (int i = 0; i < ds.size(); i++) {
            if (ds.get(i) != 0) {
                parts.add(ds.get(i) * (int) Math.pow(10, ds.size() - 1 - i));
            }
        }
        return parts;
    }

    private static String sum(List<Integer> parts) {
        return parts.stream().map(ChapterGenerator::n).collect(Collectors.joining(" + "));
    }

    // Atoms

    private static Question read(int d, SplittableRandom rng) {
        int x = withZero(length(d), rng);
        Mistakes m = new Mistakes(x, 0, MAX).add(dropZeros(x), ErrorTags.ZERO_PLACE_DROPPED)
            .add(moveZero(x), ErrorTags.PLACE_VALUE_SHIFTED).add(swapNeighbours(x), ErrorTags.SWAPPED_DIGITS);
        if (rng.nextBoolean()) {
            return Question.number("read-5digit", "Which number has " + chart(x) + "?", x, m,
                "Write one digit for each place, starting with the biggest place. A 0 keeps an empty place.",
                chart(x) + " make " + n(x) + ".");
        }
        return Question.number("read-5digit", "Write in figures: " + NumberWords.of(x) + ".", x, m,
            "Write the thousands first, then the hundreds, tens and ones. Write 0 for a place that is not named.",
            NumberWords.of(x) + " is " + n(x) + ".");
    }

    private static Question name(int d, SplittableRandom rng) {
        int x = withZero(length(d), rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(NumberWords.of(dropZeros(x)), ErrorTags.ZERO_PLACE_DROPPED);
        wrong.put(NumberWords.of(moveZero(x)), ErrorTags.PLACE_VALUE_SHIFTED);
        wrong.put(NumberWords.of(swapNeighbours(x)), ErrorTags.SWAPPED_DIGITS);
        return Question.choice("write-number-name", "Which is the number name of " + n(x) + "?", NumberWords.of(x),
            wrong, "Read the number before the comma as thousands, then read the hundreds, tens and ones.",
            n(x) + " is " + chart(x) + ".");
    }

    /**
     * Largest or smallest of 4 numbers. From difficulty 3 one is a 4-digit number starting with 9 and one a 5-digit
     * number starting with 1, so comparing first digits alone picks the wrong one.
     */
    private static Question compare(int d, SplittableRandom rng) {
        List<Integer> list = new ArrayList<>();
        Integer trapForLargest = null;
        Integer trapForSmallest = null;
        if (d <= 2) {
            int th = between(rng, 1, 9);
            while (list.size() < 4) {
                int x = 1000 * th + between(rng, 100, 999);
                if (!list.contains(x)) {
                    list.add(x);
                }
            }
        } else {
            int lead = between(rng, 2, 8);
            trapForLargest = between(rng, 9100, 9999);
            trapForSmallest = between(rng, 10_000, 19_999);
            list.add(trapForLargest);
            list.add(trapForSmallest);
            while (list.size() < 4) {
                int x = 10_000 * lead + between(rng, 0, 9999);
                if (!list.contains(x)) {
                    list.add(x);
                }
            }
            MulFacts69Generator.shuffle(list, rng);
        }
        boolean largest = rng.nextBoolean();
        int answer = largest ? list.stream().max(Integer::compare).orElseThrow()
            : list.stream().min(Integer::compare).orElseThrow();
        int opposite = largest ? list.stream().min(Integer::compare).orElseThrow()
            : list.stream().max(Integer::compare).orElseThrow();
        Integer trap = largest ? trapForLargest : trapForSmallest;
        Map<String, String> wrong = new LinkedHashMap<>();
        if (trap != null) {
            wrong.put(n(trap), ErrorTags.MORE_DIGITS_IGNORED);
        }
        wrong.putIfAbsent(n(opposite), ErrorTags.OPPOSITE_COMPARISON);
        for (int x : list) {
            wrong.putIfAbsent(n(x), ErrorTags.NOT_COMPARED_ALL);
        }
        String shown = list.subList(0, 3).stream().map(ChapterGenerator::n).collect(Collectors.joining("; "))
            + " or " + n(list.get(3));
        return Question.choice("compare-5digit", "Which number is the " + (largest ? "largest" : "smallest") + ": "
                + shown + "?", n(answer), wrong,
            "First count the digits: a number with more digits is bigger. With the same number of digits, compare "
                + "from the left.", n(answer) + " is the " + (largest ? "largest" : "smallest") + ".")
            .offeringAll();
    }

    /** A number between two 5-digit numbers 100 apart (outcome O7). */
    private static Question inBetween(SplittableRandom rng) {
        int lo = 100 * between(rng, 100, 998);
        int hi = lo + 100;
        int answer = lo + between(rng, 1, 99);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(n(lo - between(rng, 1, 99)), ErrorTags.NOT_COMPARED_ALL);
        wrong.put(n(hi + between(rng, 1, 99)), ErrorTags.NOT_COMPARED_ALL);
        int otherThousand = answer + (answer + 1000 <= MAX ? 1000 : -1000); // right last digits, wrong thousands
        wrong.put(n(otherThousand), ErrorTags.NOT_COMPARED_ALL);
        return Question.choice("compare-5digit", "Which number is between " + n(lo) + " and " + n(hi) + "?",
            n(answer), wrong, "Compare each number with both ends, starting from the left digit.",
            n(lo) + " < " + n(answer) + " < " + n(hi) + ".");
    }

    private static Question order(int d, SplittableRandom rng) {
        List<Integer> list = new ArrayList<>();
        if (d <= 2) {
            int th = between(rng, 1, 9);
            while (list.size() < 4) {
                int x = 1000 * th + between(rng, 100, 999);
                if (!list.contains(x)) {
                    list.add(x);
                }
            }
        } else {
            // One 4-digit number whose digits start like the 5-digit ones, so ordering by first digits alone fails.
            int lead = between(rng, 2, 8);
            list.add(1000 * lead + between(rng, 500, 999));
            while (list.size() < 4) {
                int x = 10_000 * lead + between(rng, 0, 9999);
                if (!list.contains(x)) {
                    list.add(x);
                }
            }
        }
        MulFacts69Generator.shuffle(list, rng);
        boolean up = rng.nextBoolean();
        Comparator<Integer> by = up ? Comparator.naturalOrder() : Comparator.reverseOrder();
        String sign = up ? " < " : " > ";
        List<Integer> right = list.stream().sorted(by).toList();
        List<Integer> reversed = list.stream().sorted(by.reversed()).toList();
        Comparator<Integer> byDigits = Comparator.comparing(Object::toString);
        List<Integer> asText = list.stream().sorted(up ? byDigits : byDigits.reversed()).toList();
        List<Integer> neighbours = new ArrayList<>(right);
        neighbours.set(1, right.get(2));
        neighbours.set(2, right.get(1));
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(join(asText, sign), ErrorTags.MORE_DIGITS_IGNORED);
        wrong.putIfAbsent(join(reversed, sign), ErrorTags.OPPOSITE_COMPARISON);
        wrong.putIfAbsent(join(neighbours, sign), ErrorTags.NOT_COMPARED_ALL);
        String shown = list.subList(0, 3).stream().map(ChapterGenerator::n).collect(Collectors.joining("; "))
            + " and " + n(list.get(3));
        return Question.choice("order-numbers", "Which list puts " + shown + " in order from "
                + (up ? "smallest to largest" : "largest to smallest") + "?", join(right, sign), wrong,
            "Count the digits first, then compare the numbers place by place from the left.",
            "In order: " + join(right, sign) + ".");
    }

    private static String join(List<Integer> list, String sign) {
        return list.stream().map(ChapterGenerator::n).collect(Collectors.joining(sign));
    }

    private static Question expanded(int d, SplittableRandom rng) {
        int x = withZero(length(d), rng);
        List<Integer> parts = parts(x);
        if (rng.nextBoolean()) {
            int k = between(rng, 0, parts.size() - 1);
            int part = parts.get(k);
            int digit = Integer.parseInt(Integer.toString(part).substring(0, 1));
            Mistakes m = new Mistakes(part, 0, MAX).add(digit, ErrorTags.FACE_VALUE_FOR_PLACE)
                .add(part * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(part / 10, ErrorTags.PLACE_VALUE_SHIFTED);
            List<String> shown = new ArrayList<>(parts.stream().map(ChapterGenerator::n).toList());
            shown.set(k, "?");
            return Question.number("expanded-form", n(x) + " = " + String.join(" + ", shown), part, m,
                "Each digit stands for its place value: a digit in the hundreds place stands for that many hundreds.",
                n(x) + " = " + sum(parts) + ".");
        }
        List<Integer> shown = new ArrayList<>(parts);
        if (d >= 4) {
            MulFacts69Generator.shuffle(shown, rng);
        }
        Mistakes m = new Mistakes(x, 0, MAX).add(dropZeros(x), ErrorTags.ZERO_PLACE_DROPPED)
            .add(moveZero(x), ErrorTags.PLACE_VALUE_SHIFTED);
        return Question.number("expanded-form", sum(shown) + " = ?", x, m,
            "Put each part in its place. Write 0 for a place with no part.", sum(shown) + " = " + n(x) + ".");
    }

    private static Question regroup(int d, SplittableRandom rng) {
        int len = length(d);
        int x = between(rng, (int) Math.pow(10, len - 1), (int) Math.pow(10, len) - 1);
        int form = rng.nextInt(3);
        if (form == 0) {
            int note = len == 5 && rng.nextBoolean() ? 1000 : 100;
            int answer = x / note;
            int digit = answer % 10;
            Mistakes m = new Mistakes(answer, 0, MAX).add(digit, ErrorTags.REGROUP_MISSED)
                .add(x / (note / 10), ErrorTags.PLACE_VALUE_SHIFTED).add(x / (note * 10), ErrorTags.PLACE_VALUE_SHIFTED);
            return Question.number("regroup-place-value", "You change ₹" + n(x) + " into as many ₹" + n(note)
                    + " notes as you can. How many ₹" + n(note) + " notes do you get?", answer, m,
                "Count how many of those notes fit in the whole amount, not just the digit in that place.",
                "₹" + n(x) + " has " + n(answer) + " notes of ₹" + n(note) + " and ₹" + n(x % note) + " left over.");
        }
        if (form == 1) {
            int answer = x / 100;
            Mistakes m = new Mistakes(answer, 0, MAX).add(answer % 10, ErrorTags.REGROUP_MISSED)
                .add(x / 10, ErrorTags.PLACE_VALUE_SHIFTED).add(x / 1000, ErrorTags.PLACE_VALUE_SHIFTED);
            return Question.number("regroup-place-value", "How many hundreds are there in " + n(x) + " in all?",
                answer, m, "Every thousand is ten hundreds. Count all the hundreds, not just the hundreds digit.",
                n(x) + " = " + n(answer) + " hundreds and " + (x % 100) + " more.");
        }
        int k = between(rng, 1, 9);
        int tens = x / 10 - k;
        int answer = x - 10 * tens;
        Mistakes m = new Mistakes(answer, 0, MAX).add(x % 10, ErrorTags.REGROUP_MISSED)
            .add(10 * k, ErrorTags.REGROUP_MISSED);
        return Question.number("regroup-place-value", n(x) + " = " + n(tens) + " tens + ? ones", answer, m,
            "Work out how much the tens make, then find what is left to reach the number.",
            n(tens) + " tens make " + n(10 * tens) + ", and " + n(x) + " − " + n(10 * tens) + " = " + answer + ".");
    }

    /** The largest (or smallest, never starting with 0) number made by swapping two digits of {@code x}. */
    static int bestSwap(int x, boolean largest) {
        List<Integer> ds = digits(x);
        int best = x;
        for (int i = 0; i < ds.size(); i++) {
            for (int j = i + 1; j < ds.size(); j++) {
                List<Integer> t = new ArrayList<>(ds);
                t.set(i, ds.get(j));
                t.set(j, ds.get(i));
                if (t.get(0) == 0) {
                    continue;
                }
                int y = number(t);
                if (largest ? y > best : y < best) {
                    best = y;
                }
            }
        }
        return best;
    }

    private static Question swap(int d, SplittableRandom rng) {
        int len = length(d);
        boolean largest = rng.nextBoolean();
        int x;
        List<Integer> sorted;
        do {
            List<Integer> ds = new ArrayList<>();
            for (int i = 0; i < len; i++) {
                ds.add(between(rng, i == 0 ? 1 : 0, 9));
            }
            x = number(ds);
            sorted = new ArrayList<>(ds);
        } while (bestSwap(x, largest) == x || digits(x).stream().distinct().count() < len - 1);
        int answer = bestSwap(x, largest);
        // Sorting all the digits needs more than one swap; when it does not, the wrong answer drops out.
        sorted.sort(largest ? Comparator.reverseOrder() : Comparator.naturalOrder());
        if (!largest && sorted.get(0) == 0) {
            int first = sorted.stream().filter(v -> v != 0).findFirst().orElseThrow();
            sorted.remove(Integer.valueOf(first));
            sorted.add(0, first);
        }
        Mistakes m = new Mistakes(answer, 1000, MAX).add(number(sorted), ErrorTags.MORE_THAN_ONE_SWAP)
            .add(swapNeighbours(x), ErrorTags.SWAPPED_DIGITS);
        String what = largest ? "largest" : "smallest";
        return Question.number("digit-swap", "Swap two digits of " + n(x) + " to make the " + what
                + " number you can." + (largest ? "" : " It must not start with 0.") + " What is it?", answer, m,
            largest ? "Find the first place from the left that could hold a bigger digit, and bring the biggest "
                + "digit there." : "Find the first place from the left that could hold a smaller digit, and bring the "
                + "smallest digit there.",
            "Swapping two digits of " + n(x) + " gives " + n(answer) + " as the " + what + ".");
    }

    private static Question countByStep(int d, SplittableRandom rng) {
        List<Integer> steps = switch (d) {
            case 1 -> List.of(1000);
            case 2 -> List.of(100, 1000);
            case 3 -> List.of(10, 100);
            default -> List.of(1, 10, 100, 1000);
        };
        int step = pick(rng, steps);
        boolean down = d >= 3 && rng.nextBoolean();
        int len = length(d);
        int lo = (int) Math.pow(10, len - 1);
        int hi = (int) Math.pow(10, len) - 1;
        int start;
        if (d == 5) {
            // Cross a bigger place: 45,980 → 45,990 → 46,000 → ?
            int big = step * 10;
            int edge = big * between(rng, lo / big + 1, hi / big - 1);
            start = down ? edge + step * between(rng, 0, 2) : edge - step * between(rng, 1, 2);
        } else {
            start = between(rng, lo + 4 * step, hi - 4 * step);
        }
        int dir = down ? -1 : 1;
        List<Integer> seq = List.of(start, start + dir * step, start + 2 * dir * step);
        int answer = start + 3 * dir * step;
        int last = seq.get(2);
        Mistakes m = new Mistakes(answer, 0, MAX).add(last - dir * step, ErrorTags.WRONG_DIRECTION)
            .add(last + dir * step * 10, ErrorTags.WRONG_STEP).add(last + dir * Math.max(1, step / 10),
                ErrorTags.WRONG_STEP);
        return Question.number("count-by-step", "What comes next? " + seq.stream().map(ChapterGenerator::n)
                .collect(Collectors.joining(" → ")) + " → ?", answer, m,
            "Find how much each number goes " + (down ? "down" : "up") + " by, then do it once more.",
            "Each number is " + n(step) + (down ? " less" : " more") + ", so " + n(last) + (down ? " − " : " + ")
                + n(step) + " = " + n(answer) + ".");
    }
}
