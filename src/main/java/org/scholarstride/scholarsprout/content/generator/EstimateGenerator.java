package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.NUM.ESTIMATE}, estimating before calculating (chapters NCERT.MM5.C04 O7 and C06 O9, docs#60). Numbers to
 * 99,999. Every item is a choice; the right option is the one rounding gives, and it is also the nearest to the
 * exact answer, by a clear margin, so working it out exactly never disagrees.
 * <ul>
 *   <li>{@code closest-sum}: which is closest to 3,890 + 5,120 (nearest hundred at difficulty 1–2, nearest thousand
 *       from 3; subtraction from 2)</li>
 *   <li>{@code budget-check} (C04): is ₹5,000 enough for these things? (2 things at 1–2, 3 from 3)</li>
 *   <li>{@code closest-product} (C06): which is closest to 48 × 21 (2-digit × 1-digit at 1–2, 2-digit × 2-digit at
 *       3–4, 3-digit × 2-digit at 5)</li>
 * </ul>
 */
final class EstimateGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.ESTIMATE";
    static final List<String> ATOMS = List.of("closest-sum", "budget-check", "closest-product");
    private static final int MAX = 99_999;
    private static final List<String> THINGS = List.of("a banner", "paint", "plants", "a football", "books",
        "a water filter", "chairs", "a first-aid box");

    EstimateGenerator() {
        super("estimate", Map.of(SKILL, ATOMS), Map.of(
            "closest-sum", "estimating sums and differences",
            "budget-check", "checking a budget by estimating",
            "closest-product", "estimating products"));
    }

    /** C04 adds and subtracts only; C06 estimates products (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of("NCERT.MM5.C04", List.of("closest-sum", "budget-check"),
            "NCERT.MM5.C06", List.of("closest-product"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> "closest-sum";
            case 2 -> pick(rng, List.of("closest-sum", "closest-product"));
            case 3 -> pick(rng, List.of("budget-check", "closest-product"));
            default -> pick(rng, ATOMS);
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "closest-sum" -> closestSum(d, rng);
            case "budget-check" -> budget(d, rng);
            default -> closestProduct(d, rng);
        };
    }

    private static Question closestSum(int d, SplittableRandom rng) {
        int place = d <= 2 ? 100 : 1000;
        boolean minus = d >= 2 && rng.nextBoolean();
        int a;
        int b;
        int estimate;
        int exact;
        while (true) {
            a = d <= 2 ? between(rng, 1000, 9999) : between(rng, 10_000, 89_999);
            b = d <= 2 ? between(rng, 300, 4999) : between(rng, 1000, 39_999);
            if (minus && a <= b) {
                continue;
            }
            estimate = minus ? RoundingGenerator.round(a, place) - RoundingGenerator.round(b, place)
                : RoundingGenerator.round(a, place) + RoundingGenerator.round(b, place);
            exact = minus ? a - b : a + b;
            if (a % place != 0 && b % place != 0 && estimate - place > 0 && estimate + place <= MAX && Math.abs(exact - estimate) * 10 < place * 4) {
                break;
            }
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(n(estimate - place), ErrorTags.ROUNDED_WRONG_WAY);
        wrong.put(n(estimate + place), ErrorTags.ROUNDED_WRONG_WAY);
        if (estimate * 10 <= MAX) {
            wrong.put(n(estimate * 10), ErrorTags.PLACE_VALUE_SHIFTED);
        } else {
            wrong.put(n(estimate / 10), ErrorTags.PLACE_VALUE_SHIFTED);
        }
        String sign = minus ? " − " : " + ";
        String name = RoundingGenerator.placeName(place);
        return Question.choice("closest-sum", "Without working it out exactly, which is closest to " + n(a) + sign
                + n(b) + "?", n(estimate), wrong,
            "Round each number to the nearest " + name + " first, then " + (minus ? "subtract" : "add") + ".",
            "Rounded: " + n(RoundingGenerator.round(a, place)) + sign + n(RoundingGenerator.round(b, place)) + " = "
                + n(estimate) + ". The exact answer is " + n(exact) + ".");
    }

    private static Question budget(int d, SplittableRandom rng) {
        int count = d <= 2 ? 2 : 3;
        List<Integer> prices = new ArrayList<>();
        int estimate;
        int exact;
        int have;
        while (true) {
            prices.clear();
            for (int i = 0; i < count; i++) {
                prices.add(between(rng, 120, d <= 2 ? 2999 : 9999));
            }
            estimate = prices.stream().mapToInt(p -> RoundingGenerator.round(p, 100)).sum();
            exact = prices.stream().mapToInt(Integer::intValue).sum();
            have = 100 * Math.max(1, (estimate + (rng.nextBoolean() ? 1 : -1) * between(rng, 3, 12) * 100) / 100);
            boolean enough = estimate <= have;
            if (prices.stream().noneMatch(p -> p % 100 == 0) && Math.abs(have - estimate) >= 300
                && enough == (exact <= have) && estimate > 1000 && estimate + 1000 <= MAX) {
                break;
            }
        }
        List<String> things = new ArrayList<>(THINGS);
        MulFacts69Generator.shuffle(things, rng);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            parts.add(things.get(i) + " for ₹" + n(prices.get(i)));
        }
        String list = String.join(", ", parts.subList(0, count - 1)) + " and " + parts.get(count - 1);
        String right = verdict(estimate, have);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("About ₹" + n(estimate) + ", so " + (estimate <= have ? "no, it is not enough"
            : "yes, it is enough"), ErrorTags.OPPOSITE_COMPARISON);
        wrong.put(verdict(estimate + 1000, have), ErrorTags.ESTIMATE_OFF);
        wrong.put(verdict(estimate - 1000, have), ErrorTags.ESTIMATE_OFF);
        return Question.choice("budget-check", "The school council has ₹" + n(have) + ". It wants to buy " + list
                + ". Estimate the total: is ₹" + n(have) + " enough?", right, wrong,
            "Round each price to the nearest hundred, add the rounded prices, then compare with the money there is.",
            "Rounded prices add up to about ₹" + n(estimate) + " (exactly ₹" + n(exact) + "), and the council has ₹"
                + n(have) + ".");
    }

    private static String verdict(int estimate, int have) {
        return "About ₹" + n(estimate) + ", so " + (estimate <= have ? "yes, it is enough" : "no, it is not enough");
    }

    private static Question closestProduct(int d, SplittableRandom rng) {
        int a;
        int b;
        int ra;
        int rb;
        int estimate;
        int exact;
        List<Integer> options;
        while (true) {
            if (d <= 2) {
                a = between(rng, 21, 98);
                b = between(rng, 3, 9);
                ra = RoundingGenerator.round(a, 10);
                rb = b;
            } else if (d <= 4) {
                a = between(rng, 21, 98);
                b = between(rng, 21, 98);
                ra = RoundingGenerator.round(a, 10);
                rb = RoundingGenerator.round(b, 10);
            } else {
                a = between(rng, 120, 980);
                b = between(rng, 11, 99);
                ra = RoundingGenerator.round(a, 100);
                rb = RoundingGenerator.round(b, 10);
            }
            if (a % 10 == 0 || (d > 2 && b % 10 == 0)) {
                continue;
            }
            estimate = ra * rb;
            exact = a * b;
            int shifted = estimate * 10 <= MAX ? estimate * 10 : estimate / 10;
            int down = (a - a % (d == 5 ? 100 : 10)) * (d <= 2 ? b : b - b % 10);
            int up = (a - a % (d == 5 ? 100 : 10) + (d == 5 ? 100 : 10)) * (d <= 2 ? b : b - b % 10 + 10);
            int other = down == estimate ? up : down;
            options = List.of(estimate, shifted, other, ra + rb);
            if (exact > MAX || estimate > MAX || other > MAX || options.stream().distinct().count() < 4) {
                continue;
            }
            int e = exact;
            int est = estimate;
            int nearest = options.stream().min((x, y) -> Integer.compare(Math.abs(x - e), Math.abs(y - e)))
                .orElseThrow();
            int runnerUp = options.stream().filter(x -> x != est)
                .mapToInt(x -> Math.abs(x - e)).min().orElseThrow();
            if (nearest == estimate && runnerUp - Math.abs(estimate - exact) >= Math.max(10, estimate / 20)) {
                break;
            }
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(n(options.get(1)), ErrorTags.PLACE_VALUE_SHIFTED);
        wrong.put(n(options.get(2)), ErrorTags.ROUNDED_WRONG_WAY);
        wrong.put(n(options.get(3)), ErrorTags.ADD_NOT_MULTIPLY);
        String rounded = d <= 2 ? n(ra) + " × " + b : n(ra) + " × " + n(rb);
        return Question.choice("closest-product", "Without working it out exactly, which is closest to " + n(a)
                + " × " + n(b) + "?", n(estimate), wrong,
            d <= 2 ? "Round the bigger number to the nearest ten, then multiply." : "Round each number first, then "
                + "multiply the rounded numbers.",
            "Rounded: " + rounded + " = " + n(estimate) + ". The exact answer is " + n(exact) + ".");
    }
}
