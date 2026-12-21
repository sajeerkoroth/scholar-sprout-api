package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Division from Maths Mela 5 chapter 9, Coconut Farm (NCERT.MM5.C09, docs#60). Scope from the card: dividends up to 4
 * digits (5 digits only when dividing by 10, 100 or 1,000); 1- and 2-digit divisors; partial quotients and long
 * division both accepted; no 3-digit divisors, decimal quotients, fractions as remainders or divisibility rules.
 * <ul>
 *   <li>{@code M.DIV.FACTS} (O1–O3): {@code fact-family} (138 ÷ 6 from 23 × 6 = 138; naming dividend, divisor and
 *       quotient), {@code divide-by-10s} (3,300 ÷ 300, 4,000 ÷ 40), {@code divide-by-100s} (45,000 ÷ 100;
 *       "what do you divide 4,500 by to get 45?"), {@code split-dividend} (1,248 = 1,200 + 48) and
 *       {@code repeated-halving} (÷ 4 by halving twice, ÷ 8 three times).</li>
 *   <li>{@code M.DIV.LONG} (O4): {@code quotient-digits} (how many digits the quotient has),
 *       {@code partial-quotients} (3- and 4-digit ÷ 1-digit) and {@code zero-in-quotient} (824 ÷ 4 = 206).</li>
 *   <li>{@code M.DIV.2D} (O5): {@code take-away-chunk} (864 − 24 × 30) and {@code divide-by-2-digit}.</li>
 *   <li>{@code M.DIV.REMAINDER} (O6, O7): {@code find-remainder}, {@code check-ndqr} (dividend = divisor ×
 *       quotient + remainder), {@code round-up-in-story} (bags needed) and {@code full-groups} (bags filled).</li>
 * </ul>
 * Every division is exact except in {@code M.DIV.REMAINDER}, whose remainders are from 1 to one less than the divisor.
 * Not generated (new UI): finding the mistake in a worked division.
 */
final class DivideGenerator extends ChapterGenerator {

    static final String FACTS = "M.DIV.FACTS";
    static final String LONG = "M.DIV.LONG";
    static final String TWO_DIGIT = "M.DIV.2D";
    static final String REMAINDER = "M.DIV.REMAINDER";
    static final int MAX = 99_999;
    static final int MAX_DIVIDEND = 9_999;

    /** Things packed or shared on the farm, the container, and its plural. */
    private record Pack(String things, String box, String boxes) {
    }

    private static final List<Pack> PACKS = List.of(new Pack("coconuts", "sack", "sacks"),
        new Pack("tender coconuts", "basket", "baskets"), new Pack("bottles of coconut oil", "carton", "cartons"),
        new Pack("coir mats", "bundle", "bundles"), new Pack("bananas", "crate", "crates"),
        new Pack("eggs", "tray", "trays"));

    DivideGenerator() {
        super("divide", Map.of(
            FACTS, List.of("fact-family", "divide-by-10s", "divide-by-100s", "split-dividend", "repeated-halving"),
            LONG, List.of("quotient-digits", "partial-quotients", "zero-in-quotient"),
            TWO_DIGIT, List.of("take-away-chunk", "divide-by-2-digit"),
            REMAINDER, List.of("find-remainder", "check-ndqr", "round-up-in-story", "full-groups")), Map.ofEntries(
            Map.entry("fact-family", "division facts from times facts"),
            Map.entry("divide-by-10s", "dividing by tens"),
            Map.entry("divide-by-100s", "dividing by 10, 100 and 1,000"),
            Map.entry("split-dividend", "splitting a number to divide it"),
            Map.entry("repeated-halving", "halving to divide by 4 or 8"),
            Map.entry("quotient-digits", "how many digits a quotient has"),
            Map.entry("partial-quotients", "dividing by a 1-digit number"),
            Map.entry("zero-in-quotient", "zeros in the quotient"),
            Map.entry("take-away-chunk", "taking away groups of the divisor"),
            Map.entry("divide-by-2-digit", "dividing by a 2-digit number"),
            Map.entry("find-remainder", "finding the remainder"),
            Map.entry("check-ndqr", "checking a division"),
            Map.entry("round-up-in-story", "when the leftovers need one more"),
            Map.entry("full-groups", "counting only full groups")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case FACTS -> switch (d) {
                case 1 -> pick(rng, List.of("fact-family", "divide-by-100s"));
                case 2 -> pick(rng, List.of("fact-family", "divide-by-10s", "divide-by-100s", "repeated-halving"));
                default -> pick(rng, List.of("fact-family", "divide-by-10s", "divide-by-100s", "split-dividend",
                    "repeated-halving"));
            };
            case LONG -> d <= 2 ? pick(rng, List.of("quotient-digits", "partial-quotients"))
                : pick(rng, List.of("quotient-digits", "partial-quotients", "zero-in-quotient", "zero-in-quotient"));
            case TWO_DIGIT -> d <= 2 ? pick(rng, List.of("take-away-chunk", "take-away-chunk", "divide-by-2-digit"))
                : pick(rng, List.of("take-away-chunk", "divide-by-2-digit", "divide-by-2-digit"));
            default -> d == 1 ? pick(rng, List.of("find-remainder", "full-groups"))
                : pick(rng, List.of("find-remainder", "check-ndqr", "round-up-in-story", "full-groups"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "fact-family" -> factFamily(d, rng);
            case "divide-by-10s" -> divideByTens(d, rng);
            case "divide-by-100s" -> divideByPower(d, rng);
            case "split-dividend" -> split(d, rng);
            case "repeated-halving" -> halving(d, rng);
            case "quotient-digits" -> quotientDigits(d, rng);
            case "partial-quotients" -> oneDigit(d, rng);
            case "zero-in-quotient" -> zeroInQuotient(d, rng);
            case "take-away-chunk" -> chunk(d, rng);
            case "divide-by-2-digit" -> twoDigit(d, rng);
            case "find-remainder" -> findRemainder(d, rng);
            case "check-ndqr" -> checkNdqr(d, rng);
            case "round-up-in-story" -> roundUp(d, rng);
            default -> fullGroups(d, rng);
        };
    }

    /**
     * The quotient with the zeros inside it left out: 206 → 26, 1,050 → 150; zeros at the end stay (60 stays 60,
     * since leaving those out is a place-value slip, not a missing zero in the quotient).
     */
    static int dropZeros(int q) {
        String s = Integer.toString(q);
        String body = s.replaceAll("0+$", "");
        return Integer.parseInt(body.replace("0", "") + s.substring(body.length()));
    }

    /** Wrong answers every exact division shares: a dropped zero, a place shifted, one group more or less. */
    private static Mistakes quotientMistakes(int q, int divisor, int dividend) {
        Mistakes m = new Mistakes(q, 1, MAX).add(dropZeros(q), ErrorTags.ZERO_IN_QUOTIENT_MISSED)
            .add(q * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(q + 1, ErrorTags.OFF_BY_ONE_GROUP)
            .add(q - 1, ErrorTags.OFF_BY_ONE_GROUP).add(dividend - divisor, ErrorTags.SUBTRACTED_NOT_SHARED);
        if (q % 10 == 0) {
            m.add(q / 10, ErrorTags.PLACE_VALUE_SHIFTED);
        }
        return m;
    }

    // M.DIV.FACTS

    private static Question factFamily(int d, SplittableRandom rng) {
        int a = d <= 2 ? between(rng, 3, 9) : between(rng, 12, d == 3 ? 49 : 99);
        int b;
        do {
            b = between(rng, d <= 2 ? 3 : 2, 9);
        } while (b == a);
        int product = a * b;
        if (d <= 2 && rng.nextInt(3) == 0) {
            String[] names = {"dividend", "divisor", "quotient"};
            int which = rng.nextInt(3);
            int[] parts = {product, b, a};
            Map<String, String> wrong = new LinkedHashMap<>();
            for (int i = 0; i < 3; i++) {
                if (i != which) {
                    wrong.put(Integer.toString(parts[i]), ErrorTags.FACT_FAMILY_BROKEN);
                }
            }
            return Question.choice("fact-family", "In " + product + " ÷ " + b + " = " + a + ", which number is the "
                    + names[which] + "?", Integer.toString(parts[which]), wrong,
                "The dividend is shared, the divisor shares it, and the quotient is the answer.",
                product + " is the dividend, " + b + " is the divisor and " + a + " is the quotient.");
        }
        Mistakes m = new Mistakes(a, 1, MAX).add(b, ErrorTags.FACT_FAMILY_BROKEN)
            .add(product - b, ErrorTags.SUBTRACTED_NOT_SHARED).add(product * b, ErrorTags.OPPOSITE_OPERATION);
        return Question.number("fact-family", a + " × " + b + " = " + product + ". What is " + product + " ÷ " + b
                + "?", a, m, "The same three numbers make the times fact and the division facts.",
            "Because " + a + " × " + b + " = " + product + ", " + product + " ÷ " + b + " = " + a + ".");
    }

    /** {@code 3,300 ÷ 300}, {@code 4,000 ÷ 40}: a divisor like 40 or 300, dividend to 4 digits. */
    private static Question divideByTens(int d, SplittableRandom rng) {
        int divisor;
        int q;
        do {
            divisor = between(rng, 2, 9) * (d <= 2 || rng.nextBoolean() ? 10 : 100);
            q = d <= 2 ? between(rng, 2, 9) : rng.nextBoolean() ? between(rng, 2, 9) * 10 : between(rng, 11, 99);
        } while (divisor * q > MAX_DIVIDEND);
        int dividend = divisor * q;
        Mistakes m = quotientMistakes(q, divisor, dividend);
        return Question.number("divide-by-10s", n(dividend) + " ÷ " + divisor + " = ?", q, m,
            "Cross out the same number of zeros from both numbers first.",
            n(dividend) + " ÷ " + divisor + " is the same as " + n(dividend / (divisor / lead(divisor))) + " ÷ "
                + lead(divisor) + " = " + q + ".");
    }

    private static int lead(int x) {
        while (x % 10 == 0) {
            x /= 10;
        }
        return x;
    }

    /** ÷ 10, 100 or 1,000 (dividends to 5 digits here); from difficulty 4 also the missing divisor. */
    private static Question divideByPower(int d, SplittableRandom rng) {
        int power = d == 1 ? 10 : pick(rng, List.of(10, 100, 1000));
        int q;
        do {
            q = switch (d) {
                case 1 -> between(rng, 2, 99);
                case 2 -> between(rng, 11, 99);
                default -> between(rng, 11, MAX / power);
            };
        } while (q == 10 || q == 100 || q == 1000);
        int dividend = q * power;
        if (d >= 4 && rng.nextBoolean()) {
            Mistakes m = new Mistakes(power, 1, MAX).add(power * 10, ErrorTags.PLACE_VALUE_SHIFTED)
                .add(power / 10, ErrorTags.PLACE_VALUE_SHIFTED).add(dividend - q, ErrorTags.SUBTRACTED_NOT_SHARED);
            return Question.number("divide-by-100s", "What number do you divide " + n(dividend) + " by to get " + n(q)
                    + "?", power, m, "Count how many places each digit moved to the right.",
                n(dividend) + " ÷ " + n(power) + " = " + n(q) + ".");
        }
        Mistakes m = quotientMistakes(q, power, dividend);
        return Question.number("divide-by-100s", n(dividend) + " ÷ " + n(power) + " = ?", q, m,
            "Dividing by " + n(power) + " moves each digit " + (power == 10 ? "one place" : power == 100
                ? "two places" : "three places") + " to the right.",
            n(dividend) + " ÷ " + n(power) + " = " + n(q) + ".");
    }

    /** {@code 1,248 ÷ 4 = 1,200 ÷ 4 + 48 ÷ 4}. */
    private static Question split(int d, SplittableRandom rng) {
        int divisor;
        int big;
        int small;
        do {
            divisor = between(rng, 2, d == 3 ? 6 : 9);
            big = divisor * between(rng, 1, 9) * (d == 3 ? 10 : 100);
            small = divisor * between(rng, 2, 99 / divisor);
        } while (big + small > MAX_DIVIDEND || small >= 100 || big % 100 != 0 && d > 3);
        int dividend = big + small;
        int q = dividend / divisor;
        Mistakes m = new Mistakes(q, 1, MAX).add(big / divisor, ErrorTags.PART_NOT_DIVIDED)
            .add(big / divisor + small, ErrorTags.PART_NOT_DIVIDED).add(dropZeros(q), ErrorTags.ZERO_IN_QUOTIENT_MISSED)
            .add(q + 1, ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("split-dividend", "Split " + n(dividend) + " into " + n(big) + " + " + small
                + " to divide it by " + divisor + ". What is " + n(dividend) + " ÷ " + divisor + "?", q, m,
            "Divide each part by " + divisor + ", then add the two answers.",
            n(big) + " ÷ " + divisor + " = " + n(big / divisor) + " and " + small + " ÷ " + divisor + " = "
                + small / divisor + ", so " + n(dividend) + " ÷ " + divisor + " = " + n(q) + ".");
    }

    private static Question halving(int d, SplittableRandom rng) {
        int divisor = d <= 3 ? 4 : pick(rng, List.of(4, 8));
        int q = d <= 2 ? between(rng, 6, 49) : between(rng, 26, MAX_DIVIDEND / divisor);
        int dividend = q * divisor;
        Mistakes m = new Mistakes(q, 1, MAX).add(dividend / 2, ErrorTags.HALVED_TOO_FEW)
            .add(q + 1, ErrorTags.OFF_BY_ONE_GROUP).add(q - 1, ErrorTags.OFF_BY_ONE_GROUP);
        if (divisor == 8) {
            m.add(dividend / 4, ErrorTags.HALVED_TOO_FEW);
        }
        String times = divisor == 4 ? "twice" : "three times";
        StringBuilder steps = new StringBuilder(n(dividend));
        for (int x = dividend / 2; x >= q; x /= 2) {
            steps.append(" → ").append(n(x));
            if (x == q) {
                break;
            }
        }
        return Question.number("repeated-halving", "Divide " + n(dividend) + " by " + divisor + " by halving it "
                + times + ". What do you get?", q, m,
            "Halving once divides by 2. Halving again divides by 2 again.",
            "Halving " + times + ": " + steps + ", so " + n(dividend) + " ÷ " + divisor + " = " + n(q) + ".");
    }

    // M.DIV.LONG

    private static int[] exact(int d, SplittableRandom rng) {
        int divisor;
        int q;
        do {
            divisor = between(rng, d == 1 ? 2 : 3, d == 1 ? 5 : 9);
            q = d <= 2 ? between(rng, 21, 199) : between(rng, 101, MAX_DIVIDEND / divisor);
        } while (q * divisor < 100 || q * divisor > MAX_DIVIDEND || (d >= 4 && q * divisor < 1000));
        return new int[] {q * divisor, divisor, q};
    }

    private static Question quotientDigits(int d, SplittableRandom rng) {
        int[] e = exact(Math.max(d, 3), rng);
        if (rng.nextBoolean()) {
            // The first digit smaller than the divisor: one digit fewer than the dividend.
            do {
                e = exact(Math.max(d, 3), rng);
            } while (Integer.toString(e[0]).charAt(0) - '0' >= e[1]);
        }
        int digits = Integer.toString(e[2]).length();
        int dividendDigits = Integer.toString(e[0]).length();
        Map<String, String> wrong = new LinkedHashMap<>();
        if (digits != dividendDigits) {
            wrong.put(digitWords(dividendDigits), ErrorTags.PLACE_VALUE_SHIFTED);
        }
        wrong.put(digitWords(digits - 1), ErrorTags.PLACE_VALUE_SHIFTED);
        wrong.put(digitWords(digits + 1), ErrorTags.PLACE_VALUE_SHIFTED);
        if (digits - 2 >= 1) {
            wrong.put(digitWords(digits - 2), ErrorTags.PLACE_VALUE_SHIFTED);
        }
        int first = Integer.toString(e[0]).charAt(0) - '0';
        String start = first >= e[1] ? "The first digit, " + first + ", can be shared by " + e[1]
            : "The first digit, " + first + ", is smaller than " + e[1] + ", so start with the first two digits";
        return Question.choice("quotient-digits", "How many digits will the quotient of " + n(e[0]) + " ÷ " + e[1]
                + " have?", digitWords(digits), wrong,
            "Can the first digit of " + n(e[0]) + " be shared by " + e[1] + "?",
            start + ". " + n(e[0]) + " ÷ " + e[1] + " = " + n(e[2]) + ".");
    }

    private static String digitWords(int digits) {
        return digits == 1 ? "1 digit" : digits + " digits";
    }

    private static Question oneDigit(int d, SplittableRandom rng) {
        int[] e = exact(d, rng);
        Mistakes m = quotientMistakes(e[2], e[1], e[0]);
        return Question.number("partial-quotients", n(e[0]) + " ÷ " + e[1] + " = ?", e[2], m,
            "Take away big groups of " + e[1] + " first (hundreds of groups, then tens), then the rest.",
            partialSteps(e[0], e[1]) + n(e[0]) + " ÷ " + e[1] + " = " + n(e[2]) + ".");
    }

    /** {@code 852 = 800 + 52; 800 ÷ 4 = 200 …}: the partial quotients by hundreds, tens and ones. */
    static String partialSteps(int dividend, int divisor) {
        StringBuilder out = new StringBuilder("Partial quotients: ");
        int left = dividend;
        int total = 0;
        for (int place = 1000; place >= 1; place /= 10) {
            int groups = left / (divisor * place) * place;
            if (groups > 0) {
                out.append(groups == 1 ? "1 group" : n(groups) + " groups").append(" of ").append(divisor).append(" use ")
                    .append(n(groups * divisor)).append(", ");
                left -= groups * divisor;
                total += groups;
            }
        }
        out.append("and ").append(n(total)).append(" groups in all. ");
        return out.toString();
    }

    private static Question zeroInQuotient(int d, SplittableRandom rng) {
        int divisor;
        int q;
        do {
            divisor = between(rng, 2, 9);
            if (d <= 2 || rng.nextBoolean()) {
                q = between(rng, 1, 9) * 100 + between(rng, 1, 9);
            } else {
                // 4 digits, a zero in the hundreds or the tens, never at the end.
                int hundreds = between(rng, 1, 9);
                int tens = between(rng, 1, 9);
                if (rng.nextBoolean()) {
                    hundreds = 0;
                } else {
                    tens = 0;
                }
                q = between(rng, 1, 9) * 1000 + hundreds * 100 + tens * 10 + between(rng, 1, 9);
            }
        } while (q * divisor > MAX_DIVIDEND);
        int dividend = q * divisor;
        // Few wrong answers of its own, so the dropped zero is nearly always an option.
        Mistakes m = new Mistakes(q, 1, MAX).add(dropZeros(q), ErrorTags.ZERO_IN_QUOTIENT_MISSED)
            .add(q * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(q + 1, ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("zero-in-quotient", n(dividend) + " ÷ " + divisor + " = ?", q, m,
            "When a place has too few to share, write 0 in the quotient and move on.",
            partialSteps(dividend, divisor) + n(dividend) + " ÷ " + divisor + " = " + n(q) + ".");
    }

    // M.DIV.2D

    private static int[] exact2(int d, SplittableRandom rng) {
        int divisor;
        int q;
        do {
            divisor = d == 1 ? pick(rng, List.of(11, 12, 15, 20, 25)) : between(rng, 11, 99);
            q = d <= 2 ? between(rng, 11, 40) : between(rng, 12, 999);
        } while (q * divisor > MAX_DIVIDEND || q * divisor < 100 || (d >= 4 && q * divisor < 1000));
        return new int[] {q * divisor, divisor, q};
    }

    private static Question chunk(int d, SplittableRandom rng) {
        int[] e;
        do {
            e = exact2(d, rng);
        } while (e[2] % 10 == 0);
        int tens = e[2] / 10 * 10;
        int used = tens * e[1];
        int left = e[0] - used;
        Mistakes m = new Mistakes(left, 1, MAX).add(e[0] - tens, ErrorTags.SUBTRACTED_NOT_SHARED)
            .add(e[0] - used / 10, ErrorTags.PLACE_ZERO_MISSED).add(left + e[1], ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("take-away-chunk", "To work out " + n(e[0]) + " ÷ " + e[1] + ", Asha first takes away "
                + tens + " groups of " + e[1] + ". How much is left to divide?", left, m,
            "Multiply to find how much those groups use, then take it away.",
            tens + " × " + e[1] + " = " + n(used) + ", and " + n(e[0]) + " − " + n(used) + " = " + n(left) + ".");
    }

    private static Question twoDigit(int d, SplittableRandom rng) {
        int[] e = exact2(d, rng);
        Mistakes m = quotientMistakes(e[2], e[1], e[0]);
        return Question.number("divide-by-2-digit", n(e[0]) + " ÷ " + e[1] + " = ?", e[2], m,
            "Take away tens or hundreds of " + e[1] + "s first, then smaller groups.",
            partialSteps(e[0], e[1]) + n(e[0]) + " ÷ " + e[1] + " = " + n(e[2]) + ".");
    }

    // M.DIV.REMAINDER

    /** {dividend, divisor, quotient, remainder}: remainder from 1 to divisor − 1 and never equal to the quotient. */
    private static int[] withRemainder(int d, SplittableRandom rng) {
        int divisor;
        int q;
        int r;
        do {
            divisor = d <= 3 ? between(rng, 3, 9) : between(rng, 11, 60);
            q = d == 1 ? between(rng, 4, 20) : between(rng, 12, d <= 3 ? 400 : 300);
            r = between(rng, 1, divisor - 1);
        } while (q * divisor + r > MAX_DIVIDEND || r == q || (d >= 2 && q * divisor + r < 100));
        return new int[] {q * divisor + r, divisor, q, r};
    }

    private static Question findRemainder(int d, SplittableRandom rng) {
        int[] e = withRemainder(d, rng);
        Mistakes m = new Mistakes(e[3], 0, MAX).add(e[2], ErrorTags.QUOTIENT_FOR_REMAINDER)
            .add(e[3] + e[1], ErrorTags.REMAINDER_NOT_LESS);
        String stem;
        if (d >= 3 && rng.nextBoolean()) {
            Pack p = pick(rng, PACKS);
            stem = n(e[0]) + " " + p.things() + " are packed " + e[1] + " to a " + p.box() + ". How many "
                + p.things() + " are left over?";
        } else {
            stem = "What is the remainder when " + n(e[0]) + " is divided by " + e[1] + "?";
        }
        return Question.number("find-remainder", stem, e[3], m,
            "Find the biggest multiple of " + e[1] + " that fits, then see what is left.",
            n(e[0]) + " ÷ " + e[1] + " = " + n(e[2]) + " remainder " + e[3] + ", because " + e[1] + " × " + n(e[2])
                + " + " + e[3] + " = " + n(e[0]) + ".");
    }

    private static Question checkNdqr(int d, SplittableRandom rng) {
        int[] e = withRemainder(d, rng);
        Mistakes m = new Mistakes(e[0], 1, MAX).add(e[0] - e[3], ErrorTags.REMAINDER_NOT_ADDED)
            .add(e[0] - 2 * e[3], ErrorTags.WRONG_DIRECTION).add(e[1] + e[2] + e[3], ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("check-ndqr", "A division has divisor " + e[1] + ", quotient " + n(e[2])
                + " and remainder " + e[3] + ". What is the dividend?", e[0], m,
            "Dividend = divisor × quotient + remainder.",
            e[1] + " × " + n(e[2]) + " = " + n(e[0] - e[3]) + ", and " + n(e[0] - e[3]) + " + " + e[3] + " = "
                + n(e[0]) + ".");
    }

    private static Question roundUp(int d, SplittableRandom rng) {
        int[] e = withRemainder(d, rng);
        Pack p = pick(rng, PACKS);
        int answer = e[2] + 1;
        Mistakes m = new Mistakes(answer, 1, MAX).add(e[2], ErrorTags.REMAINDER_IGNORED)
            .add(e[3], ErrorTags.QUOTIENT_FOR_REMAINDER);
        return Question.number("round-up-in-story", "A farm packs " + n(e[0]) + " " + p.things() + ", " + e[1]
                + " in each " + p.box() + ". How many " + p.boxes() + " does it need to pack them all?", answer, m,
            "Divide, then think about the " + p.things() + " left over: they need a " + p.box() + " too.",
            n(e[0]) + " ÷ " + e[1] + " = " + n(e[2]) + " remainder " + e[3] + ". The " + e[3] + " left over need one "
                + "more " + p.box() + ", so " + n(answer) + " " + p.boxes() + ".");
    }

    private static Question fullGroups(int d, SplittableRandom rng) {
        int[] e = withRemainder(d, rng);
        Pack p = pick(rng, PACKS);
        Mistakes m = new Mistakes(e[2], 1, MAX).add(e[2] + 1, ErrorTags.ROUNDED_UP_NOT_NEEDED)
            .add(e[3], ErrorTags.QUOTIENT_FOR_REMAINDER);
        return Question.number("full-groups", "A farm has " + n(e[0]) + " " + p.things() + ". It packs " + e[1]
                + " in each " + p.box() + ". How many " + p.boxes() + " can it fill completely?", e[2], m,
            "Only full " + p.boxes() + " count, so the leftovers do not make another one.",
            n(e[0]) + " ÷ " + e[1] + " = " + n(e[2]) + " remainder " + e[3] + ", so " + n(e[2]) + " full "
                + p.boxes() + ".");
    }
}
