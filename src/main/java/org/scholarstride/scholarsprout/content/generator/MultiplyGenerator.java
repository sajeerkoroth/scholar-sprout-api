package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Multiplication from Maths Mela 5 chapter 6, The Dairy Farm (NCERT.MM5.C06, docs#60). Scope from the card: products
 * up to 5 digits (to 99,999 here, also for its few 3-digit × 3-digit cases); grid, partial products and the column
 * method are all accepted; no division, decimals or exponents.
 * <ul>
 *   <li>{@code M.MUL.BY10-100} (O1, O2): {@code times-10}, {@code times-100}, {@code times-1000} (also "what number
 *       times 100 makes 4,500?" from difficulty 4), {@code multiples-of-ten} (30 × 20, 80 × 900) and
 *       {@code order-and-zero} (7 × 46 from 46 × 7; a number times 0).</li>
 *   <li>{@code M.MUL.2D1D} (O3–O5): {@code halve-double} (16 × 25 = 8 × 50), {@code nearest-multiple}
 *       (4 × 19 = 4 × 20 − 4; 14 × 21 = 14 × 20 + 14) and {@code carry-in-column} (2- and 3-digit × 1-digit).</li>
 *   <li>{@code M.MUL.2D2D} (O6, O8): {@code grid-method} (the four boxes of 34 × 26 added up, or one box),
 *       {@code place-zero} (34 × 20 after 34 × 6), {@code partial-products} (the whole product) and
 *       {@code predict-product} (17 × 23 = 391, so 17 × 24 = 391 + 17).</li>
 * </ul>
 * Not generated (new UI): finding the mistake in a worked multiplication (O7) and filling in a grid model.
 */
final class MultiplyGenerator extends ChapterGenerator {

    static final String BY10 = "M.MUL.BY10-100";
    static final String BY1D = "M.MUL.2D1D";
    static final String BY2D = "M.MUL.2D2D";
    static final int MAX = 99_999;

    MultiplyGenerator() {
        super("multiply", Map.of(
            BY10, List.of("times-10", "times-100", "times-1000", "multiples-of-ten", "order-and-zero"),
            BY1D, List.of("halve-double", "nearest-multiple", "carry-in-column"),
            BY2D, List.of("grid-method", "place-zero", "partial-products", "predict-product")), Map.ofEntries(
            Map.entry("times-10", "multiplying by 10"),
            Map.entry("times-100", "multiplying by 100"),
            Map.entry("times-1000", "multiplying by 1,000"),
            Map.entry("multiples-of-ten", "multiplying tens and hundreds"),
            Map.entry("order-and-zero", "order in multiplying, and times 0"),
            Map.entry("halve-double", "halving and doubling"),
            Map.entry("nearest-multiple", "using a nearby friendly number"),
            Map.entry("carry-in-column", "carrying when multiplying"),
            Map.entry("grid-method", "the grid method"),
            Map.entry("place-zero", "the zero for the tens"),
            Map.entry("partial-products", "multiplying two 2-digit numbers"),
            Map.entry("predict-product", "a new product from a known one")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case BY10 -> switch (d) {
                case 1 -> pick(rng, List.of("times-10", "order-and-zero"));
                case 2 -> pick(rng, List.of("times-10", "times-100", "order-and-zero"));
                case 3 -> pick(rng, List.of("times-100", "times-1000", "multiples-of-ten"));
                default -> pick(rng, List.of("times-100", "times-1000", "multiples-of-ten", "multiples-of-ten"));
            };
            case BY1D -> d <= 2 ? pick(rng, List.of("halve-double", "carry-in-column"))
                : pick(rng, List.of("halve-double", "nearest-multiple", "carry-in-column"));
            default -> switch (d) {
                case 1, 2 -> pick(rng, List.of("grid-method", "place-zero", "predict-product"));
                default -> pick(rng, List.of("grid-method", "place-zero", "partial-products", "predict-product"));
            };
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "times-10" -> timesPower(atom, 10, d, rng);
            case "times-100" -> timesPower(atom, 100, d, rng);
            case "times-1000" -> timesPower(atom, 1000, d, rng);
            case "multiples-of-ten" -> multiplesOfTen(d, rng);
            case "order-and-zero" -> orderAndZero(d, rng);
            case "halve-double" -> halveDouble(d, rng);
            case "nearest-multiple" -> nearestMultiple(d, rng);
            case "carry-in-column" -> column(d, rng);
            case "grid-method" -> grid(d, rng);
            case "place-zero" -> placeZero(d, rng);
            case "partial-products" -> partialProducts(d, rng);
            default -> predict(d, rng);
        };
    }

    // M.MUL.BY10-100

    private static Question timesPower(String atom, int power, int d, SplittableRandom rng) {
        int most = MAX / power;
        int a = switch (d) {
            case 1 -> between(rng, 2, Math.min(99, most));
            case 2 -> between(rng, 11, Math.min(999, most));
            default -> between(rng, power == 1000 ? 11 : 101, Math.min(9999, most));
        };
        int product = a * power;
        String zeros = power == 10 ? "one zero" : power == 100 ? "two zeros" : "three zeros";
        if (d >= 4 && rng.nextBoolean()) {
            Mistakes m = new Mistakes(a, 1, MAX).add(a * 10, ErrorTags.PLACE_VALUE_SHIFTED)
                .add(product - power, ErrorTags.SUBTRACTED_NOT_SHARED);
            if (a % 10 == 0) {
                m.add(a / 10, ErrorTags.PLACE_VALUE_SHIFTED);
            }
            return Question.number(atom, "What number times " + n(power) + " makes " + n(product) + "?", a, m,
                "Multiplying by " + n(power) + " moves every digit " + zeros.replace("zeros", "places")
                    .replace("zero", "place") + " to the left.",
                n(a) + " × " + n(power) + " = " + n(product) + ", so the number is " + n(a) + ".");
        }
        Mistakes m = new Mistakes(product, 1, MAX).add(product / 10, ErrorTags.PLACE_VALUE_SHIFTED)
            .add(product * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(a + power, ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number(atom, n(a) + " × " + n(power) + " = ?", product, m,
            "Each digit moves " + zeros.replace("zeros", "places").replace("zero", "place") + " to the left, so "
                + zeros + (power == 10 ? " fills the empty place." : " fill the empty places."),
            n(a) + " × " + n(power) + " = " + n(product) + ".");
    }

    /** {@code 30 × 20}, {@code 80 × 900}: a digit and its zeros times a digit and its zeros, product to 99,999. */
    private static Question multiplesOfTen(int d, SplittableRandom rng) {
        int a;
        int b;
        do {
            int za = d <= 3 ? 1 : between(rng, 1, 2);
            int zb = d <= 3 ? between(rng, 0, 1) : between(rng, 1, 3 - za);
            a = between(rng, 2, 9) * (int) Math.pow(10, za);
            b = between(rng, 2, 9) * (int) Math.pow(10, zb);
        } while (a * b > MAX || (d >= 3 && a * b < 100));
        int product = a * b;
        int digits = (a / lead(a)) * (b / lead(b));
        Mistakes m = new Mistakes(product, 1, MAX).add(product / 10, ErrorTags.PLACE_VALUE_SHIFTED)
            .add(product * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(a + b, ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("multiples-of-ten", n(a) + " × " + n(b) + " = ?", product, m,
            "Multiply the digits that are not zero, then write all the zeros of both numbers.",
            lead(a) + " × " + lead(b) + " = " + lead(a) * lead(b) + ", and " + zeroWords(digits)
                + " makes " + n(product) + ".");
    }

    private static int lead(int x) {
        while (x % 10 == 0) {
            x /= 10;
        }
        return x;
    }

    private static String zeroWords(int power) {
        int zeros = Integer.toString(power).length() - 1;
        return "writing " + (zeros == 1 ? "1 zero" : zeros + " zeros") + " after it";
    }

    private static Question orderAndZero(int d, SplittableRandom rng) {
        int a = d == 1 ? between(rng, 11, 49) : between(rng, 12, 999);
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(0, 0, MAX).add(a, ErrorTags.TIMES_ZERO_WRONG).add(1, ErrorTags.TIMES_ZERO_WRONG);
            String stem = rng.nextBoolean() ? n(a) + " × 0 = ?" : "0 × " + n(a) + " = ?";
            return Question.number("order-and-zero", stem, 0, m,
                "Think of " + n(a) + " groups with nothing in each, or no groups at all.",
                "Any number times 0 is 0.");
        }
        int b = between(rng, 3, 9);
        int product = a * b;
        Mistakes m = new Mistakes(product, 1, MAX).add(product + a, ErrorTags.ORDER_SWAP_MISSED)
            .add(product - a, ErrorTags.ORDER_SWAP_MISSED).add(product + b, ErrorTags.ORDER_SWAP_MISSED)
            .add(product - b, ErrorTags.ORDER_SWAP_MISSED);
        return Question.number("order-and-zero", n(a) + " × " + b + " = " + n(product) + ". What is " + b + " × "
                + n(a) + "?", product, m, "Does the order of the two numbers change a product?",
            "Swapping the numbers keeps the product the same: " + b + " × " + n(a) + " = " + n(product) + ".");
    }

    // M.MUL.2D1D

    /** {@code 16 × 25 = 8 × 50}: halve the even number, double the 5, 25 or 50. */
    private static Question halveDouble(int d, SplittableRandom rng) {
        int b = d <= 2 ? 5 : pick(rng, List.of(5, 25, 50));
        int a = 2 * between(rng, d == 1 ? 6 : 7, d <= 2 ? 24 : 49);
        int product = a * b;
        Mistakes m = new Mistakes(product, 1, MAX).add(product * 4, ErrorTags.HALVED_BOTH);
        if (product % 4 == 0) {
            m.add(product / 4, ErrorTags.HALVED_BOTH);
        }
        m.add(product - b, ErrorTags.OFF_BY_ONE_GROUP).add(product + b, ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("halve-double", "Use halving and doubling to work out " + a + " × " + b + ".", product,
            m, "Halve one number and double the other: the product stays the same.",
            "Halve " + a + " to get " + a / 2 + " and double " + b + " to get " + 2 * b + ": " + a / 2 + " × " + 2 * b
                + " = " + n(product) + ".");
    }

    /** {@code 4 × 19 = 4 × 20 − 4}; from difficulty 4 also 2-digit numbers ({@code 14 × 21 = 14 × 20 + 14}). */
    private static Question nearestMultiple(int d, SplittableRandom rng) {
        int friendly = d <= 3 ? pick(rng, List.of(10, 20, 30, 50)) : pick(rng, List.of(20, 30, 40, 50, 100));
        int step = rng.nextBoolean() ? 1 : -1;
        int b = friendly + step;
        int a = d <= 3 ? between(rng, 3, 9) : between(rng, 11, 25);
        int product = a * b;
        int round = a * friendly;
        Mistakes m = new Mistakes(product, 1, MAX).add(round, ErrorTags.FRIENDLY_NOT_ADJUSTED)
            .add(round - step * a, ErrorTags.ADJUSTED_WRONG_WAY).add(round + step, ErrorTags.ADJUSTED_WRONG_WAY);
        String sign = step > 0 ? " + " : " − ";
        return Question.number("nearest-multiple", "Use " + a + " × " + friendly + " = " + n(round) + " to work out "
                + a + " × " + b + ".", product, m,
            b + " is " + (step > 0 ? "one more" : "one less") + " than " + friendly + ". How many " + a + "s is that?",
            a + " × " + b + " = " + a + " × " + friendly + sign + a + " = " + n(round) + sign + a + " = " + n(product)
                + ".");
    }

    private static Question column(int d, SplittableRandom rng) {
        int a;
        int b;
        do {
            a = d <= 2 ? between(rng, 12, 99) : between(rng, 102, 999);
            b = between(rng, d == 1 ? 2 : 3, d == 1 ? 5 : 9);
        } while (noCarry(a, b) == a * b);
        int product = a * b;
        Mistakes m = new Mistakes(product, 1, MAX).add(noCarry(a, b), ErrorTags.FORGOT_CARRY)
            .add(product - a, ErrorTags.OFF_BY_ONE_GROUP).add(product + a, ErrorTags.OFF_BY_ONE_GROUP)
            .add(a + b, ErrorTags.ADD_NOT_MULTIPLY);
        StringBuilder parts = new StringBuilder();
        StringBuilder sum = new StringBuilder();
        int place = 1;
        for (int x = a; x > 0; x /= 10, place *= 10) {
            int part = x % 10 * place;
            if (part == 0) {
                continue;
            }
            parts.insert(0, n(part) + " × " + b + " = " + n(part * b) + "; ");
            sum.insert(0, (sum.length() == 0 ? "" : " + ") ).insert(0, n(part * b));
        }
        return Question.number("carry-in-column", n(a) + " × " + b + " = ?", product, m,
            "Multiply the ones first. When a product is 10 or more, carry the tens to the next place.",
            parts + "and " + sum + " = " + n(product) + ".");
    }

    /**
     * The product written place by place without carrying: each digit times b keeps only its ones, and the first
     * digit's product is written whole (47 × 6 written as 24 and 2, so 242).
     */
    static int noCarry(int a, int b) {
        int out = 0;
        int place = 1;
        for (int x = a; x > 0; x /= 10, place *= 10) {
            out += (x >= 10 ? x % 10 * b % 10 : x * b) * place;
        }
        return out;
    }

    // M.MUL.2D2D

    /** Two factors for a 2-digit × 2-digit (from difficulty 4 also 3-digit × 2-digit) product up to 99,999. */
    private static int[] factors(int d, SplittableRandom rng) {
        int a;
        int b;
        do {
            a = switch (d) {
                case 1 -> between(rng, 11, 29);
                case 2, 3 -> between(rng, 12, 99);
                default -> rng.nextBoolean() ? between(rng, 23, 99) : between(rng, 102, 999);
            };
            b = d == 1 ? between(rng, 11, 19) : between(rng, 12, 99);
        } while (a * b > MAX || a % 10 == 0 || b % 10 == 0);
        return new int[] {a, b};
    }

    private static Question grid(int d, SplittableRandom rng) {
        int[] f = factors(Math.min(d, 3), rng);
        int a = f[0];
        int b = f[1];
        int at = a / 10 * 10;
        int ao = a % 10;
        int bt = b / 10 * 10;
        int bo = b % 10;
        String split = "In a grid, " + a + " × " + b + " is split into " + at + " × " + bt + ", " + at + " × " + bo
            + ", " + ao + " × " + bt + " and " + ao + " × " + bo + ".";
        if (d <= 2) {
            int[][] boxes = {{at, bt}, {at, bo}, {ao, bt}};
            int[] pair = boxes[rng.nextInt(boxes.length)];
            int x = pair[0];
            int y = pair[1];
            int box = x * y;
            Mistakes m = new Mistakes(box, 1, MAX).add(box / 10, ErrorTags.PLACE_ZERO_MISSED)
                .add(box * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(x + y, ErrorTags.ADD_NOT_MULTIPLY);
            return Question.number("grid-method", split + " What goes in the " + x + " × " + y + " box?", box, m,
                "Multiply the digits that are not zero, then write the zeros.",
                x + " × " + y + " = " + n(box) + ".");
        }
        int product = a * b;
        Mistakes m = new Mistakes(product, 1, MAX).add(at * bt + ao * bo, ErrorTags.CROSS_PRODUCTS_MISSED)
            .add(a * bo + a * (b / 10), ErrorTags.PLACE_ZERO_MISSED)
            .add(product - at * bo, ErrorTags.MISSED_AN_ITEM);
        return Question.number("grid-method", split + " What is " + a + " × " + b + "?", product, m,
            "Work out all four boxes, then add them.",
            n(at * bt) + " + " + n(at * bo) + " + " + n(ao * bt) + " + " + ao * bo + " = " + n(product) + ".");
    }

    private static Question placeZero(int d, SplittableRandom rng) {
        int[] f = factors(d, rng);
        int a = f[0];
        int b = f[1];
        int ones = a * (b % 10);
        int tens = a * (b / 10 * 10);
        Mistakes m = new Mistakes(tens, 1, MAX).add(tens / 10, ErrorTags.PLACE_ZERO_MISSED)
            .add(tens * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(a + b / 10 * 10, ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("place-zero", "To work out " + n(a) + " × " + b + ", Meena first finds " + n(a) + " × "
                + b % 10 + " = " + n(ones) + ". What is " + n(a) + " × " + b / 10 * 10 + "?", tens, m,
            "Multiplying by " + b / 10 * 10 + " is multiplying by " + b / 10 + " and then by 10.",
            n(a) + " × " + b / 10 + " = " + n(a * (b / 10)) + ", and times 10 is " + n(tens) + ".");
    }

    private static Question partialProducts(int d, SplittableRandom rng) {
        int[] f = factors(d, rng);
        int a = f[0];
        int b = f[1];
        int product = a * b;
        int ones = a * (b % 10);
        int tens = a * (b / 10 * 10);
        Mistakes m = new Mistakes(product, 1, MAX).add(ones + tens / 10, ErrorTags.PLACE_ZERO_MISSED)
            .add(product - a, ErrorTags.OFF_BY_ONE_GROUP).add(product + a, ErrorTags.OFF_BY_ONE_GROUP);
        if (a < 100) {
            m.add(a / 10 * 10 * (b / 10 * 10) + a % 10 * (b % 10), ErrorTags.CROSS_PRODUCTS_MISSED);
        }
        return Question.number("partial-products", n(a) + " × " + b + " = ?", product, m,
            "Multiply by the ones, then by the tens, and add the two partial products.",
            n(a) + " × " + b % 10 + " = " + n(ones) + " and " + n(a) + " × " + b / 10 * 10 + " = " + n(tens) + ", so "
                + n(ones) + " + " + n(tens) + " = " + n(product) + ".");
    }

    /** {@code 17 × 23 = 391}, so {@code 17 × 24 = 391 + 17}; from difficulty 3 one less, from 4 the other factor. */
    private static Question predict(int d, SplittableRandom rng) {
        int[] f = factors(Math.min(d, 3), rng);
        int a = f[0];
        int b = f[1];
        int known = a * b;
        boolean more = d <= 2 || rng.nextBoolean();
        boolean changeA = d >= 4 && rng.nextBoolean();
        int step = more ? 1 : -1;
        int na = changeA ? a + step : a;
        int nb = changeA ? b : b + step;
        int answer = na * nb;
        int by = changeA ? b : a;
        int other = changeA ? a : b;
        Mistakes m = new Mistakes(answer, 1, MAX).add(known + step * other, ErrorTags.ADDED_WRONG_FACTOR)
            .add(known + step, ErrorTags.ADDED_WRONG_FACTOR).add(known - step * by, ErrorTags.WRONG_DIRECTION);
        String sign = more ? " + " : " − ";
        return Question.number("predict-product", a + " × " + b + " = " + n(known) + ". What is " + na + " × " + nb
                + "?", answer, m,
            "Only one number changed, by 1. How many " + by + "s does that add or take away?",
            na + " × " + nb + " is " + (more ? "one more " : "one less ") + by + " than " + a + " × " + b + ", so "
                + n(known) + sign + by + " = " + n(answer) + ".");
    }
}
