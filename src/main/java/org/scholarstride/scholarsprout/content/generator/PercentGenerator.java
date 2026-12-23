package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.generator.Fractions.F;

/**
 * {@code M.NUM.PERCENT}, percentages for Grade 5 (chapter CORDOVA.MME5.C08). Scope: whole percentages from 1% to 99%
 * and whole-number results; no profit, loss, interest or increase. Atoms: {@code out-of-hundred} (9 of 20 pens as a
 * percentage), {@code percent-to-fraction} (over 100, in simplest form from difficulty 3), {@code percent-to-decimal},
 * {@code percent-of} (25% of 80) and {@code percent-left}. Difficulty: totals of 100 or 10 first, then 50, 20 and 25,
 * then 4 and 5; percentages of a number: 50% and 10%, then 25%, then 20% and 75%, then any step of 5.
 */
final class PercentGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.PERCENT";
    private static final List<String> THINGS = List.of("pens", "balloons", "beads", "marbles", "buttons", "kites");
    private static final List<String> COLOURS = List.of("red", "blue", "green", "yellow");

    PercentGenerator() {
        super("percentages", Map.of(SKILL,
            List.of("out-of-hundred", "percent-to-fraction", "percent-to-decimal", "percent-of", "percent-left")),
            Map.of("out-of-hundred", "writing a part as a percentage",
                "percent-to-fraction", "percentages as fractions",
                "percent-to-decimal", "percentages as decimals",
                "percent-of", "finding a percentage of a number",
                "percent-left", "finding the percentage that is left"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of("out-of-hundred", "percent-to-fraction", "percent-left") : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "out-of-hundred" -> outOf(d, rng);
            case "percent-to-fraction" -> toFraction(d, rng);
            case "percent-to-decimal" -> toDecimal(d, rng);
            case "percent-of" -> percentOf(d, rng);
            default -> left(d, rng);
        };
    }

    private static Question outOf(int d, SplittableRandom rng) {
        int total = pick(rng, switch (d) {
            case 1 -> List.of(100, 10);
            case 2 -> List.of(10, 50);
            case 3 -> List.of(20, 25, 50);
            default -> List.of(4, 5, 20, 25);
        });
        int part = between(rng, 1, total - 1);
        int k = 100 / total;
        int answer = part * k;
        String things = pick(rng, THINGS);
        String colour = pick(rng, COLOURS);
        Mistakes m = new Mistakes(answer, 1, 99).add(part, ErrorTags.PERCENT_NOT_SCALED)
            .add(100 - answer, ErrorTags.PERCENT_REST_GIVEN).add(total - part, ErrorTags.PERCENT_NOT_SCALED);
        return Question.number("out-of-hundred", "There are " + total + " " + things + ". " + part + " of them "
                + (part == 1 ? "is " : "are ") + colour + ". What percentage of the " + things + " is " + colour + "?", answer, m,
            "Per cent means out of 100. How many would be " + colour + " if there were 100 " + things + "?",
            total == 100 ? part + " out of 100 is " + answer + "%."
                : total + " × " + k + " = 100 and " + part + " × " + k + " = " + answer + ", so " + part + " out of " + total
                    + " is " + answer + " out of 100: " + answer + "%.");
    }

    private static F simplest(int percent) {
        int g = Fractions.gcd(percent, 100);
        return new F(percent / g, 100 / g);
    }

    private static Question toFraction(int d, SplittableRandom rng) {
        boolean simple = d >= 3;
        int p = simple ? pick(rng, d == 3 ? List.of(10, 20, 25, 50, 75) : List.of(5, 10, 20, 25, 30, 40, 50, 60, 70, 75, 80, 90))
            : d == 1 ? between(rng, 2, 9) * 10 + pick(rng, List.of(1, 3, 7, 9)) : between(rng, 2, 99);
        F right = simple ? simplest(p) : new F(p, 100);
        Map<String, String> wrong = new LinkedHashMap<>();
        addWrong(wrong, right, new F(1, p), ErrorTags.PERCENT_AS_NUMBER);
        addWrong(wrong, right, new F(p, 10), ErrorTags.DEC_POINT_MISPLACED);
        addWrong(wrong, right, new F(right.d(), right.n()), ErrorTags.FRAC_FLIPPED);
        return Question.choice("percent-to-fraction", "Which fraction is equal to " + p + "%?", right.text(), wrong,
            "Per cent means out of a hundred." + (simple ? " Then divide the top and the bottom by the same number." : ""),
            p + "% is " + p + " out of 100: " + p + "/100."
                + (simple ? " Divide the top and the bottom by " + 100 / right.d() + ": " + right.text() + "." : ""));
    }

    private static void addWrong(Map<String, String> wrong, F right, F w, String tag) {
        if (!w.sameValue(right)) {
            wrong.putIfAbsent(w.text(), tag);
        }
    }

    private static Question toDecimal(int d, SplittableRandom rng) {
        int p = d >= 3 && rng.nextBoolean() ? between(rng, 1, 9)
            : d == 1 ? between(rng, 1, 9) * 10 : between(rng, 1, 9) * 10 + between(rng, 1, 9);
        String answer = Decimals.text(p);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (p < 10) {
            Decimals.wrong(wrong, answer, "0." + p, ErrorTags.DEC_ZERO_MISSED);
        } else {
            Decimals.wrong(wrong, answer, p / 10 + "." + p % 10, ErrorTags.DEC_POINT_MISPLACED);
        }
        Decimals.wrong(wrong, answer, p + ".0", ErrorTags.PERCENT_AS_NUMBER);
        Decimals.wrong(wrong, answer, p < 10 ? "0.00" + p : "0.0" + p, ErrorTags.DEC_POINT_MISPLACED);
        return Question.choice("percent-to-decimal", "Which decimal is equal to " + p + "%?", answer, wrong,
            "Per cent means hundredths. Hundredths fill two places after the point.",
            p + "% is " + p + " out of 100, which is " + Decimals.places2(p)
                + (p % 10 == 0 ? ", the same as " + answer + "." : "."));
    }

    private static Question percentOf(int d, SplittableRandom rng) {
        int p = pick(rng, switch (d) {
            case 1 -> List.of(50, 10);
            case 2 -> List.of(50, 10, 25);
            case 3 -> List.of(10, 20, 25, 75);
            case 4 -> List.of(20, 30, 40, 60, 70, 75, 80, 90);
            default -> List.of(5, 15, 30, 35, 45, 60, 65, 75, 85, 90);
        });
        F f = simplest(p);
        int most = d <= 2 ? 100 : d <= 4 ? 200 : 500;
        int unit = Math.max(1, between(rng, d == 1 ? 1 : 2, most / f.d()));
        int q = unit * f.d();
        int answer = unit * f.n();
        Mistakes m = new Mistakes(answer, 1, 999).add(p, ErrorTags.PERCENT_AS_NUMBER)
            .add(q - answer, ErrorTags.PERCENT_REST_GIVEN).add(q - p, ErrorTags.PERCENT_AS_NUMBER);
        if (f.n() > 1) {
            m.add(unit, ErrorTags.PART_LEFT_OUT);
        }
        return Question.number("percent-of", "What is " + p + "% of " + q + "?", answer, m,
            "Write the percentage as a fraction in its simplest form. Then find that fraction of the number.",
            p + "% is " + p + "/100, which is " + f.text() + ". " + q + " ÷ " + f.d() + " = " + unit
                + (f.n() > 1 ? ", and " + unit + " × " + f.n() + " = " + answer : "") + ".");
    }

    private static Question left(int d, SplittableRandom rng) {
        if (d >= 4) {
            int a = between(rng, 2, 9) * 5;
            int b;
            do {
                b = between(rng, 2, 9) * 5;
            } while (b == a);
            int answer = 100 - a - b;
            Mistakes m = new Mistakes(answer, 1, 99).add(a + b, ErrorTags.PERCENT_REST_GIVEN)
                .add(100 - a, ErrorTags.PART_LEFT_OUT).add(100 - b, ErrorTags.PART_LEFT_OUT);
            String things = pick(rng, THINGS);
            return Question.number("percent-left", "In a box of " + things + ", " + a + "% are red and " + b
                    + "% are blue. The rest are green. What percentage is green?", answer, m,
                "All the " + things + " together are 100%.",
                a + " + " + b + " = " + (a + b) + ", and 100 − " + (a + b) + " = " + answer + ", so " + answer + "% are green.");
        }
        int p = d == 1 ? between(rng, 1, 9) * 10 : d == 2 ? between(rng, 1, 19) * 5 : between(rng, 1, 99);
        int answer = 100 - p;
        Mistakes m = new Mistakes(answer, 1, 99).add(p, ErrorTags.PERCENT_REST_GIVEN);
        if (p % 10 != 0) {
            m.add(answer + 10, ErrorTags.FORGOT_BORROW);
        }
        return Question.number("percent-left", p + "% of a water tank is full. What percentage of the tank is empty?", answer, m,
            "The whole tank is 100%.", "100 − " + p + " = " + answer + ", so " + answer + "% is empty.");
    }
}
