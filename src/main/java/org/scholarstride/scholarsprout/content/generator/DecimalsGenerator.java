package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.generator.Fractions.F;

/**
 * Decimals for Grade 5 (chapter CORDOVA.MME5.C06). Scope: tenths and hundredths only, never thousandths in a question
 * or answer (a wrong option may have them); adding and subtracting, no multiplying or dividing. Always options.
 * <ul>
 *   <li>{@code M.DEC.TENTHS}: {@code fraction-to-decimal} (with a strip at difficulty 1), {@code decimal-to-fraction}
 *       and {@code digit-value}. Tenths at 1, hundredths from 2, hundredths with a zero (0.07) from 3.</li>
 *   <li>{@code M.DEC.COMPARE}: {@code compare-decimals}, {@code equal-decimals} (0.5 and 0.50) and
 *       {@code order-decimals}. Tenths at 1, two places at 2, different lengths (0.7 and 0.65) from 3.</li>
 *   <li>{@code M.DEC.ADDSUB}: {@code add-decimals}, {@code subtract-decimals} and {@code decimal-story}. Tenths
 *       without regrouping at 1 and with it at 2, two places at 3, different lengths from 4.</li>
 * </ul>
 */
final class DecimalsGenerator extends ChapterGenerator {

    static final String TENTHS = "M.DEC.TENTHS";
    static final String COMPARE = "M.DEC.COMPARE";
    static final String ADDSUB = "M.DEC.ADDSUB";
    static final String EQUAL = "They are equal";

    DecimalsGenerator() {
        super("decimals", Map.of(
            TENTHS, List.of("fraction-to-decimal", "decimal-to-fraction", "digit-value"),
            COMPARE, List.of("compare-decimals", "equal-decimals", "order-decimals"),
            ADDSUB, List.of("add-decimals", "subtract-decimals", "decimal-story")),
            Map.of(
                "fraction-to-decimal", "writing fractions as decimals",
                "decimal-to-fraction", "writing decimals as fractions",
                "digit-value", "what each digit of a decimal is worth",
                "compare-decimals", "comparing decimals",
                "equal-decimals", "spotting equal decimals",
                "order-decimals", "putting decimals in order",
                "add-decimals", "adding decimals",
                "subtract-decimals", "subtracting decimals",
                "decimal-story", "decimal stories"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (d == 1) {
            return switch (skill) {
                case TENTHS -> pick(rng, List.of("fraction-to-decimal", "decimal-to-fraction"));
                case COMPARE -> pick(rng, List.of("compare-decimals", "order-decimals"));
                default -> pick(rng, List.of("add-decimals", "subtract-decimals"));
            };
        }
        return pick(rng, atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "fraction-to-decimal" -> fractionToDecimal(d, rng);
            case "decimal-to-fraction" -> decimalToFraction(d, rng);
            case "digit-value" -> digitValue(d, rng);
            case "compare-decimals" -> compare(d, rng);
            case "equal-decimals" -> equal(d, rng);
            case "order-decimals" -> order(d, rng);
            case "add-decimals" -> sum(atom, d, true, false, rng);
            case "subtract-decimals" -> sum(atom, d, false, false, rng);
            default -> sum(atom, d, rng.nextBoolean(), true, rng);
        };
    }

    // M.DEC.TENTHS

    /** 2 to 9 tenths, or 2 to 99 hundredths that are not whole tenths, as a fraction. */
    private static F part(int d, SplittableRandom rng) {
        if (d == 1 || d == 2 && rng.nextBoolean()) {
            return new F(between(rng, 2, 9), 10);
        }
        if (d >= 3 && rng.nextBoolean()) {
            return new F(between(rng, 2, 9), 100);
        }
        return new F(between(rng, 1, 9) * 10 + between(rng, 1, 9), 100);
    }

    private static String decimal(F f) {
        return f.d() == 10 ? "0." + f.n() : Decimals.places2(f.n());
    }

    private static String partName(F f) {
        return f.n() + " " + Fractions.name(f.d(), true);
    }

    private static Question fractionToDecimal(int d, SplittableRandom rng) {
        F f = part(d, rng);
        int n = f.n();
        String answer = decimal(f);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (f.d() == 10) {
            Decimals.wrong(wrong, answer, "0.0" + n, ErrorTags.DEC_POINT_MISPLACED);
            Decimals.wrong(wrong, answer, n + ".10", ErrorTags.DEC_DIGITS_COPIED);
            Decimals.wrong(wrong, answer, "10." + n, ErrorTags.DEC_DIGITS_COPIED);
        } else if (n < 10) {
            Decimals.wrong(wrong, answer, "0." + n, ErrorTags.DEC_ZERO_MISSED);
            Decimals.wrong(wrong, answer, "0.00" + n, ErrorTags.DEC_POINT_MISPLACED);
            Decimals.wrong(wrong, answer, n + ".100", ErrorTags.DEC_DIGITS_COPIED);
        } else {
            Decimals.wrong(wrong, answer, n / 10 + "." + n % 10, ErrorTags.DEC_POINT_MISPLACED);
            Decimals.wrong(wrong, answer, "0.0" + n, ErrorTags.DEC_POINT_MISPLACED);
            Decimals.wrong(wrong, answer, n + ".100", ErrorTags.DEC_DIGITS_COPIED);
            Decimals.wrong(wrong, answer, "0." + n % 10 + n / 10, ErrorTags.SWAPPED_DIGITS);
        }
        Question q = Question.choice("fraction-to-decimal", "Which decimal is equal to " + f.text() + "?", answer, wrong,
            "The first place after the point is for tenths. The second is for hundredths.",
            f.text() + " is " + partName(f) + ". " + why(f, answer));
        return d == 1 ? q.withDiagram(Diagrams.fractionStrip(10, n)) : q;
    }

    private static String why(F f, String decimal) {
        return f.d() == 10 ? "Tenths go in the first place after the point: " + decimal + "."
            : f.n() < 10 ? "There are no tenths, so a 0 holds that place and the hundredths come after it: " + decimal + "."
            : "Hundredths fill two places after the point: " + decimal + ".";
    }

    private static Question decimalToFraction(int d, SplittableRandom rng) {
        F f = part(d, rng);
        int n = f.n();
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(Fractions.text(n, f.d() == 10 ? 100 : 10), ErrorTags.DEC_POINT_MISPLACED);
        wrong.put(Fractions.text(1, n), ErrorTags.DEC_DIGITS_COPIED);
        wrong.put(Fractions.text(f.d(), n), ErrorTags.FRAC_FLIPPED);
        return Question.choice("decimal-to-fraction", "Which fraction is equal to " + decimal(f) + "?", f.text(), wrong,
            "Count the places after the point. One place means tenths and two places mean hundredths.",
            decimal(f) + " has " + (f.d() == 10 ? "one place" : "two places") + " after the point, so it is " + partName(f)
                + ": " + f.text() + ".");
    }

    private static Question digitValue(int d, SplittableRandom rng) {
        List<Integer> digits = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9));
        MulFacts69Generator.shuffle(digits, rng);
        boolean tens = d >= 3;
        String number = (tens ? "" + digits.get(0) : "") + digits.get(1) + "." + digits.get(2) + digits.get(3);
        List<String[]> places = List.of(new String[] {"ten", "tens"}, new String[] {"one", "ones"},
            new String[] {"tenth", "tenths"}, new String[] {"hundredth", "hundredths"});
        int at = d == 1 ? 2 : between(rng, tens ? 0 : 1, 3);
        int digit = digits.get(at);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int i = 0; i < 4; i++) {
            if (i != at) {
                wrong.put(count(digit, places.get(i)[0], places.get(i)[1]), ErrorTags.PLACE_VALUE_SHIFTED);
            }
        }
        String answer = count(digit, places.get(at)[0], places.get(at)[1]);
        return Question.choice("digit-value", "In " + number + ", what is the digit " + digit + " worth?", answer, wrong,
            "After the point come tenths, then hundredths. Before the point are the ones, and before them the tens.",
            "In " + number + ", the " + digit + " is in the " + places.get(at)[1] + " place, so it is worth " + answer + ".");
    }

    // M.DEC.COMPARE

    /** {@code count} different decimals with the same whole part, as written; from difficulty 3 of different lengths. */
    private static List<String> close(int count, int d, SplittableRandom rng) {
        int whole = d <= 2 ? 0 : between(rng, 0, d == 3 ? 1 : 20);
        List<String> out = new ArrayList<>();
        while (out.size() < count) {
            boolean one = d == 1 || d >= 3 && out.size() % 2 == 0;
            String s = whole + "." + (one ? "" + between(rng, 1, 9) : "" + between(rng, d == 2 ? 1 : 0, 9) + between(rng, 1, 9));
            if (out.stream().noneMatch(o -> cents(o) == cents(s))) {
                out.add(s);
            }
        }
        Collections.swap(out, 0, rng.nextInt(count));
        return out;
    }

    private static int cents(String decimal) {
        return Decimals.value(decimal).movePointRight(2).intValueExact();
    }

    /** The digits after the point read as a whole number: the mistake behind "0.65 is more than 0.7". */
    private static int asWhole(String decimal) {
        return Integer.parseInt(decimal.substring(decimal.indexOf('.') + 1));
    }

    private static Question compare(int d, SplittableRandom rng) {
        List<String> two = close(2, d, rng);
        String a = two.get(0);
        String b = two.get(1);
        String big = cents(a) > cents(b) ? a : b;
        String small = big.equals(a) ? b : a;
        boolean more = d == 1 || rng.nextBoolean();
        String answer = more ? big : small;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(more ? small : big, asWhole(small) > asWhole(big) ? ErrorTags.DEC_LONGER_IS_BIGGER
            : ErrorTags.OPPOSITE_COMPARISON);
        wrong.put(EQUAL, ErrorTags.NOT_COMPARED_ALL);
        String same = a.length() == b.length() ? ""
            : "With two places each, they are " + Decimals.places2(cents(a)) + " and " + Decimals.places2(cents(b)) + ". ";
        return Question.choice("compare-decimals", "Which is " + (more ? "more" : "less") + ", " + a + " or " + b + "?",
            answer, wrong, "Compare the tenths first. Only if they are the same, compare the hundredths.",
            same + (cents(a) / 10 != cents(b) / 10
                ? big + " has " + count(cents(big) / 10 % 10, "tenth", "tenths") + " and " + small + " has "
                    + count(cents(small) / 10 % 10, "tenth", "tenths")
                : "The tenths are the same. " + big + " has " + count(cents(big) % 10, "hundredth", "hundredths") + " and "
                    + small + " has " + count(cents(small) % 10, "hundredth", "hundredths"))
                + ", so " + answer + " is " + (more ? "more" : "less") + ".");
    }

    private static Question equal(int d, SplittableRandom rng) {
        int whole = d <= 2 ? 0 : between(rng, 1, 20);
        int t = between(rng, 1, 9);
        String one = whole + "." + t;
        String two = one + "0";
        boolean toTwo = d <= 2 || rng.nextBoolean();
        String shown = toTwo ? one : two;
        String answer = toTwo ? two : one;
        String end = toTwo ? "0" : "";
        Map<String, String> wrong = new LinkedHashMap<>();
        Decimals.wrong(wrong, answer, whole + ".0" + t, ErrorTags.DEC_ZERO_MISSED);
        Decimals.wrong(wrong, answer, (whole * 10 + t) + ".0" + end, ErrorTags.DEC_POINT_MISPLACED);
        Decimals.wrong(wrong, answer, whole + "." + t + t, ErrorTags.DEC_PLACE_SLIP);
        return Question.choice("equal-decimals", "Which decimal is equal to " + shown + "?", answer, wrong,
            "Look for the same number of tenths and no extra hundredths.",
            one + " is " + count(t, "tenth", "tenths") + (whole > 0 ? " and " + whole + " whole" : "") + ". " + two
                + " has the same tenths and 0 hundredths, so " + shown + " = " + answer + ".");
    }

    private static Question order(int d, SplittableRandom rng) {
        List<String> given = close(3, d, rng);
        boolean up = d <= 2 || rng.nextBoolean();
        Comparator<String> byValue = Comparator.comparingInt(DecimalsGenerator::cents);
        List<String> right = given.stream().sorted(up ? byValue : byValue.reversed()).toList();
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(String.join(", ", right.reversed()), ErrorTags.WRONG_DIRECTION);
        Comparator<String> digits = Comparator.comparingInt(DecimalsGenerator::asWhole);
        wrong.putIfAbsent(String.join(", ", given.stream().sorted(up ? digits : digits.reversed()).toList()),
            ErrorTags.DEC_LONGER_IS_BIGGER);
        wrong.putIfAbsent(String.join(", ", right.get(1), right.get(0), right.get(2)), ErrorTags.NOT_COMPARED_ALL);
        wrong.putIfAbsent(String.join(", ", right.get(0), right.get(2), right.get(1)), ErrorTags.NOT_COMPARED_ALL);
        return Question.choice("order-decimals", "Which list goes from the " + (up ? "smallest to the largest"
                : "largest to the smallest") + "?", String.join(", ", right), wrong,
            "Give every decimal two places. Then compare the tenths, and after them the hundredths.",
            "With two places they are " + String.join(", ", right.stream().map(s -> Decimals.places2(cents(s))).toList())
                + ", from the " + (up ? "smallest to the largest" : "largest to the smallest") + ".");
    }

    // M.DEC.ADDSUB

    private static boolean carries(int a, int b) {
        return a % 10 + b % 10 >= 10 || a / 10 % 10 + b / 10 % 10 + (a % 10 + b % 10) / 10 >= 10;
    }

    private static boolean borrows(int a, int b) {
        return a % 100 < b % 100 || a % 10 < b % 10;
    }

    /** Hundredths of one number of a sum: tenths to difficulty 2, two places at 3, one of each length from 4. */
    private static int term(int d, boolean first, SplittableRandom rng) {
        int whole = between(rng, 1, d <= 3 ? 9 : 40);
        if (d <= 2) {
            return whole * 100 + between(rng, 1, 9) * 10;
        }
        if (d >= 4 && first) {
            return whole * 100 + between(rng, 0, 9) * 10;
        }
        return whole * 100 + between(rng, 0, 9) * 10 + between(rng, 1, 9);
    }

    private static Question sum(String atom, int d, boolean add, boolean story, SplittableRandom rng) {
        int a;
        int b;
        boolean ok;
        do {
            boolean first = rng.nextBoolean();
            a = term(d, first, rng);
            b = term(d, !first, rng);
            if (!add && a < b) {
                int swap = a;
                a = b;
                b = swap;
            }
            boolean regroups = add ? carries(a, b) : borrows(a, b);
            ok = (add || a - b >= 10) && (d == 1 ? !regroups : d > 2 || regroups);
        } while (!ok);
        int result = add ? a + b : a - b;
        String l = Decimals.text(a);
        String r = Decimals.text(b);
        String unit = "";
        String stem = l + (add ? " + " : " − ") + r + " = ?";
        if (story) {
            int kind = rng.nextInt(3);
            unit = List.of(" m", " kg", " litres").get(kind);
            String x = l + unit;
            String y = r + unit;
            stem = switch (kind) {
                case 0 -> add ? "One ribbon is " + x + " long. Another is " + y + " long. How long are they together?"
                    : "A rope is " + x + " long. A piece of " + y + " is cut off. How much rope is left?";
                case 1 -> add ? "A bag has " + x + " of rice and " + y + " of beans. How much is that altogether?"
                    : "A shop has " + x + " of sugar and sells " + y + ". How much sugar is left?";
                default -> add ? "A bucket has " + x + " of water. Another " + y + " is poured in. How much water is there now?"
                    : "A tank has " + x + " of water and " + y + " is used. How much water is left?";
            };
        }
        String answer = Decimals.text(result) + unit;
        Map<String, String> wrong = new LinkedHashMap<>();
        if (Decimals.text(a).length() - l.indexOf('.') != Decimals.text(b).length() - r.indexOf('.') || !l.contains(".")
            || !r.contains(".")) {
            int x = Integer.parseInt(l.replace(".", ""));
            int y = Integer.parseInt(r.replace(".", ""));
            Decimals.wrong(wrong, answer, Decimals.text(add ? x + y : Math.abs(x - y)) + unit, ErrorTags.DIGITS_NOT_ALIGNED);
        }
        Decimals.wrong(wrong, answer, Decimals.text(add ? withoutCarrying(a, b) : smallerFromLarger(a, b)) + unit,
            add ? ErrorTags.FORGOT_CARRY : ErrorTags.SMALLER_FROM_LARGER);
        Decimals.wrong(wrong, answer, Decimals.text(add ? Math.abs(a - b) : a + b) + unit, ErrorTags.OPPOSITE_OPERATION);
        Decimals.wrong(wrong, answer, Decimals.text(result * 10) + unit, ErrorTags.DEC_POINT_MISPLACED);
        Decimals.wrong(wrong, answer, Decimals.text(result + 10) + unit, ErrorTags.DEC_PLACE_SLIP);
        String how = Decimals.places2(a) + (add ? " + " : " − ") + Decimals.places2(b) + " = " + Decimals.places2(result);
        return Question.choice(atom, stem, answer, wrong,
            "Write one number under the other with the points in line. An empty place counts as 0.",
            "With the points in line: " + how + (Decimals.places2(result).equals(Decimals.text(result)) ? "."
                : ", which is " + Decimals.text(result) + "."));
    }

    /** Every carry after the point is forgotten; the whole numbers are added right: 7.56 + 3.95 as 10.41. */
    private static int withoutCarrying(int a, int b) {
        return (a / 100 + b / 100) * 100 + (a / 10 % 10 + b / 10 % 10) % 10 * 10 + (a % 10 + b % 10) % 10;
    }

    private static int smallerFromLarger(int a, int b) {
        int out = 0;
        for (int place = 1; place <= Math.max(a, b); place *= 10) {
            out += Math.abs(a / place % 10 - b / place % 10) * place;
        }
        return out;
    }
}
