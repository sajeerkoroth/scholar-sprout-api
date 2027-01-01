package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.generator.Fractions.F;

/**
 * Subtracting, unlike denominators and multiplying for Grade 5 (chapter CORDOVA.MME5.C05, docs#117). NCERT Grade 5 stops
 * at adding like fractions, so these are skills of their own and {@code fractions} is unchanged. Scope: denominators
 * 2–12 in at least half the questions of every level and up to 24 in the rest, common denominators up to 144; mixed numbers are multiplied, never added or subtracted; no dividing. Fraction
 * answers are options in simplest form, as a mixed number when above 1 (from difficulty 4 for sums, 3 for products).
 * <ul>
 *   <li>{@code M.FRAC.ADDUNLIKE}: {@code subtract-like}, {@code common-denominator}, {@code add-unlike},
 *       {@code subtract-unlike} and {@code unlike-story}. To difficulty 2 one denominator is a multiple of the other
 *       (1/2 and 1/6); from 3 neither is (1/4 and 1/6).</li>
 *   <li>{@code M.FRAC.MUL}: {@code whole-times-fraction}, {@code fraction-times-fraction}, {@code times-story},
 *       {@code part-of-a-part} and, from difficulty 3, {@code whole-times-mixed}, {@code mixed-times-fraction} (two mixed
 *       numbers at 5) and {@code mixed-story}. Unit fractions first.</li>
 * </ul>
 */
final class FractionSumsGenerator extends ChapterGenerator {

    static final String UNLIKE = "M.FRAC.ADDUNLIKE";
    static final String MULTIPLY = "M.FRAC.MUL";
    /** Denominators to 12 are the simple ones. */
    private static final int SIMPLE = 12;
    private static final List<String> PEOPLE = List.of("Meera", "Kabir", "Asha", "Rohan");

    FractionSumsGenerator() {
        super("fraction-sums", Map.of(
            UNLIKE, List.of("subtract-like", "common-denominator", "add-unlike", "subtract-unlike", "unlike-story"),
            MULTIPLY, List.of("whole-times-fraction", "fraction-times-fraction", "times-story", "part-of-a-part",
                "whole-times-mixed", "mixed-times-fraction", "mixed-story")),
            Map.ofEntries(Map.entry("subtract-like", "subtracting fractions with the same denominator"),
                Map.entry("common-denominator", "finding a denominator for both fractions"),
                Map.entry("add-unlike", "adding fractions with different denominators"),
                Map.entry("subtract-unlike", "subtracting fractions with different denominators"),
                Map.entry("unlike-story", "fraction stories"),
                Map.entry("whole-times-fraction", "multiplying a fraction by a whole number"),
                Map.entry("fraction-times-fraction", "multiplying two fractions"),
                Map.entry("times-story", "several equal fractions in a story"),
                Map.entry("part-of-a-part", "a fraction of a fraction"),
                Map.entry("whole-times-mixed", "multiplying a mixed number by a whole number"),
                Map.entry("mixed-times-fraction", "multiplying mixed numbers and fractions"),
                Map.entry("mixed-story", "mixed numbers in a story")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(UNLIKE)) {
            return pick(rng, d == 1 ? atoms(skill).subList(0, 3) : d <= 3 ? atoms(skill) : atoms(skill).subList(1, 5));
        }
        return pick(rng, d == 1 ? atoms(skill).subList(0, 2) : d == 2 ? atoms(skill).subList(0, 4) : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "subtract-like" -> subtractLike(d, rng);
            case "common-denominator" -> commonDenominator(d, rng);
            case "add-unlike" -> unlike(atom, d, true, false, rng);
            case "subtract-unlike" -> unlike(atom, d, false, false, rng);
            case "unlike-story" -> unlike(atom, d, rng.nextBoolean(), true, rng);
            case "whole-times-fraction" -> wholeTimes(atom, d, false, rng);
            case "times-story" -> wholeTimes(atom, d, true, rng);
            case "fraction-times-fraction" -> fractionTimes(atom, d, false, rng);
            case "part-of-a-part" -> fractionTimes(atom, d, true, rng);
            case "whole-times-mixed" -> wholeTimesMixed(atom, d, false, rng);
            case "mixed-story" -> wholeTimesMixed(atom, d, true, rng);
            default -> mixedTimes(d, rng);
        };
    }

    /** The biggest denominator to pick: 12 or less half the time at every level, so simple fractions never go away. */
    static int biggest(int top, SplittableRandom rng) {
        return rng.nextBoolean() ? Math.min(top, SIMPLE) : top;
    }

    // Answers and wrong options, kept by value so no two options are worth the same.

    private static F simplest(F f) {
        int g = Fractions.gcd(f.n(), f.d());
        return new F(f.n() / g, f.d() / g);
    }

    /** The options of one question: the answer in simplest form and wrong ones with their tags. */
    static final class Options {

        private final F right;
        private final Map<String, String> wrong = new LinkedHashMap<>();
        private final Map<String, F> values = new LinkedHashMap<>();

        Options(F right) {
            this.right = right;
        }

        String answer() {
            F s = simplest(right);
            return Fractions.asMixed(s.n(), s.d());
        }

        /** Leaves out anything that is not a fraction above 0, or is worth the same as an option already there. */
        Options add(int n, int d, String tag) {
            if (n > 0 && d > 0) {
                F f = new F(n, d);
                if (!f.sameValue(right) && values.values().stream().noneMatch(f::sameValue)) {
                    String text = Fractions.asMixed(n, d);
                    values.put(text, f);
                    wrong.put(text, tag);
                }
            }
            return this;
        }

        Question ask(String atom, String stem, String hint, String explanation) {
            F s = simplest(right);
            add(s.n() + 1, s.d(), ErrorTags.OFF_BY_ONE);
            add(s.n() - 1, s.d(), ErrorTags.OFF_BY_ONE);
            String rewrite = simple() ? ""
                : right.n() > right.d() && right.n() % right.d() != 0 ? " Then write the answer as a mixed number in simplest form."
                : " Then write the answer in simplest form.";
            return Question.choice(atom, stem, answer(), wrong, hint + rewrite, explanation);
        }

        /** Nothing left to rewrite: already in simplest form, or a whole number (kept as 12/1). */
        private boolean simple() {
            return right.d() == 1 || right.text().equals(answer());
        }

        /** {@code 10/12}, then its simplest form when that is written differently. */
        String result() {
            return simple() ? answer() + "." : right.text() + (", which is the same as " + answer() + ".");
        }
    }

    // M.FRAC.ADDUNLIKE

    private static Question subtractLike(int d, SplittableRandom rng) {
        int den = between(rng, 4, biggest(List.of(8, 12, 15, 20, 24).get(d - 1), rng));
        int a = between(rng, 3, den - 1);
        int b = between(rng, 1, a - 1);
        Options o = new Options(new F(a - b, den)).add(a + b, den, ErrorTags.OPPOSITE_OPERATION)
            .add(a - b, 2 * den, ErrorTags.FRAC_ADDED_DENOMINATORS);
        return o.ask("subtract-like", Fractions.text(a, den) + " − " + Fractions.text(b, den) + " = ?",
            "The parts are the same size. Take away the numerators and keep the denominator.",
            a + " − " + b + " = " + (a - b) + ", and the denominator stays " + den + ": " + o.result());
    }

    /** Two denominators, smaller first; to difficulty 2 the bigger one is a multiple of the smaller. */
    private static int[] denominators(int d, SplittableRandom rng) {
        int most = List.of(12, 20, 60, 120, 144).get(d - 1);
        int top = biggest(List.of(12, 20, 15, 20, 24).get(d - 1), rng);
        while (true) {
            int p = between(rng, 2, d == 1 ? 4 : top == SIMPLE || d <= 3 ? 10 : 18);
            int q = between(rng, p + 1, top);
            if ((q % p == 0) == (d <= 2) && FactorsGenerator.firstCommonMultiple(p, q) <= most) {
                return new int[] {p, q};
            }
        }
    }

    /** A fraction below 1 in simplest form; a unit fraction at difficulty 1. */
    static F proper(int den, int d, SplittableRandom rng) {
        int n;
        do {
            n = d == 1 ? 1 : between(rng, 1, den - 1);
        } while (Fractions.gcd(n, den) != 1);
        return new F(n, den);
    }

    private static Question commonDenominator(int d, SplittableRandom rng) {
        int[] p = denominators(d, rng);
        F a = proper(p[0], d, rng);
        F b = proper(p[1], d, rng);
        int answer = FactorsGenerator.firstCommonMultiple(p[0], p[1]);
        Mistakes m = new Mistakes(answer, 1, 999).add(p[0] * p[1], ErrorTags.PRODUCT_NOT_FIRST_COMMON)
            .add(p[0] + p[1], ErrorTags.FRAC_ADDED_DENOMINATORS).add(p[0], ErrorTags.FRAC_DENOMINATORS_DIFFERENT)
            .add(p[1], ErrorTags.FRAC_DENOMINATORS_DIFFERENT);
        return Question.number("common-denominator", "You want to write " + a.text() + " and " + b.text()
                + " with the same denominator. What is the smallest denominator you can use?", answer, m,
            "It must be a multiple of both denominators. Find the first one.",
            "The first number that is a multiple of both " + p[0] + " and " + p[1] + " is " + answer + ": " + same(a, answer)
                + " and " + same(b, answer) + ".");
    }

    /** {@code 1/4 = 3/12}, or {@code 5/12 stays 5/12} when the denominator is already right. */
    private static String same(F f, int den) {
        return f.d() == den ? f.text() + " stays " + f.text()
            : f.text() + " = " + Fractions.text(f.n() * (den / f.d()), den);
    }

    private static Question unlike(String atom, int d, boolean add, boolean story, SplittableRandom rng) {
        F a;
        F b;
        int den;
        int top;
        while (true) {
            int[] p = denominators(d, rng);
            boolean swap = rng.nextBoolean();
            a = proper(p[swap ? 1 : 0], d, rng);
            b = proper(p[swap ? 0 : 1], d, rng);
            if (!add && a.compareTo(b) < 0) {
                F t = a;
                a = b;
                b = t;
            }
            den = FactorsGenerator.firstCommonMultiple(p[0], p[1]);
            top = a.n() * (den / a.d()) + (add ? 1 : -1) * b.n() * (den / b.d());
            if (top > 0 && top != den && (top < den || d >= 4)) {
                break;
            }
        }
        int sign = add ? 1 : -1;
        int plain = a.n() + sign * b.n();
        Options o = new Options(new F(top, den))
            .add(plain, add ? a.d() + b.d() : a.d() - b.d(),
                add ? ErrorTags.FRAC_ADDED_DENOMINATORS : ErrorTags.FRAC_SUBTRACTED_DENOMINATORS)
            .add(plain, den, ErrorTags.FRAC_SCALED_ONE_TERM)
            .add(plain, Math.max(a.d(), b.d()), ErrorTags.FRAC_DENOMINATORS_DIFFERENT)
            .add(a.n() * (den / a.d()) - sign * b.n() * (den / b.d()), den, ErrorTags.OPPOSITE_OPERATION);
        if (!add) {
            o.add(a.n(), a.d(), ErrorTags.WHOLE_NOT_DIFFERENCE).add(b.n(), b.d(), ErrorTags.WHOLE_NOT_DIFFERENCE);
        }
        String who = pick(rng, PEOPLE);
        String op = add ? " + " : " − ";
        String stem = !story ? a.text() + op + b.text() + " = ?"
            : add ? who + " walks " + a.text() + " km to the shop and then " + b.text()
                + " km to the park. How many km is that altogether?"
            : "A ribbon is " + a.text() + " m long. " + who + " cuts off " + b.text() + " m. How many metres are left?";
        String hint = (story ? add ? "Add the two distances. " : "Take away the piece that is cut off. " : "")
            + "Parts of different sizes cannot be " + (add ? "added" : "taken away") + " yet. First give both fractions the "
            + "same denominator.";
        return o.ask(atom, stem, hint, "Use " + den + " as the denominator: " + same(a, den) + " and " + same(b, den) + ". "
            + a.n() * (den / a.d()) + op + b.n() * (den / b.d()) + " = " + top + ", so the answer is " + o.result());
    }

    // M.FRAC.MUL

    private static Question wholeTimes(String atom, int d, boolean story, SplittableRandom rng) {
        F f;
        int k;
        while (true) {
            f = proper(between(rng, 3, biggest(List.of(10, 12, 15, 20, 24).get(d - 1), rng)), d, rng);
            k = between(rng, 2, d <= 3 ? 5 : 9);
            int top = k * f.n();
            if (top % f.d() != 0 && (top < f.d() || d >= 3)) {
                break;
            }
        }
        Options o = new Options(new F(k * f.n(), f.d())).add(k * f.n(), k * f.d(), ErrorTags.FRAC_WHOLE_TIMES_BOTH)
            .add(k + f.n(), f.d(), ErrorTags.ADD_NOT_MULTIPLY).add(f.n(), k * f.d(), ErrorTags.FRAC_TIMES_WRONG_PART);
        String stem = story ? "One glass holds " + f.text() + " l of juice. How many litres do " + k + " full glasses hold?"
            : k + " × " + f.text() + " = ?";
        return o.ask(atom, stem, (story ? "Every glass holds the same amount, so multiply. " : "")
                + "The size of the parts stays the same. How many parts are there now?",
            k + " × " + f.n() + " = " + k * f.n() + ", and the denominator stays " + f.d() + ": " + o.result());
    }

    private static Question fractionTimes(String atom, int d, boolean story, SplittableRandom rng) {
        int top = biggest(List.of(5, 8, 10, 12, 15).get(d - 1), rng);
        F a = proper(between(rng, 2, top), d, rng);
        F b;
        do {
            b = proper(between(rng, 2, top), d, rng);
        } while (d >= 2 && a.n() == 1 && b.n() == 1);
        Options o = new Options(new F(a.n() * b.n(), a.d() * b.d()))
            .add(a.n() + b.n(), a.d() + b.d(), ErrorTags.ADD_NOT_MULTIPLY)
            .add(a.n() * b.n(), Math.max(a.d(), b.d()), ErrorTags.FRAC_DENOMINATOR_NOT_MULTIPLIED)
            .add(a.n() * b.d(), a.d() * b.n(), ErrorTags.FRAC_FLIPPED);
        String stem = story ? b.text() + " of a garden is used for vegetables. " + a.text()
                + " of that part is used for carrots. What fraction of the whole garden is used for carrots?"
            : a.text() + " × " + b.text() + " = ?";
        return o.ask(atom, stem, (story ? "A part of a part means multiply. " : "")
                + "Multiply the numerators, then multiply the denominators.",
            a.n() + " × " + b.n() + " = " + a.n() * b.n() + " and " + a.d() + " × " + b.d() + " = " + a.d() * b.d()
                + ", so the answer is " + o.result());
    }

    // Mixed numbers: change them to improper fractions, then multiply.

    /** A mixed number kept in its two parts. */
    record Mixed(int whole, F part) {

        String text() {
            return Fractions.mixed(whole, part.n(), part.d());
        }

        F improper() {
            return new F(whole * part.d() + part.n(), part.d());
        }

        String change() {
            return text() + " is the same as " + improper().text() + ". ";
        }
    }

    static Mixed mixed(int d, SplittableRandom rng) {
        return new Mixed(between(rng, 1, d <= 3 ? 3 : 5), proper(between(rng, 2, List.of(4, 5, 6, 8, 12).get(d - 1)), d, rng));
    }

    private static Question wholeTimesMixed(String atom, int d, boolean story, SplittableRandom rng) {
        Mixed m;
        int k;
        do {
            m = mixed(d, rng);
            k = between(rng, 2, d <= 3 ? 5 : 9);
        } while (k * m.improper().n() % m.part().d() == 0);
        F f = m.improper();
        int den = f.d();
        Options o = new Options(new F(k * f.n(), den))
            .add(k * m.whole() * den + m.part().n(), den, ErrorTags.FRAC_MIXED_PART_NOT_MULTIPLIED)
            .add(k * m.whole(), 1, ErrorTags.FRAC_MIXED_FORGOT_PART).add(k * den + f.n(), den, ErrorTags.ADD_NOT_MULTIPLY);
        String stem = story ? "One shirt takes " + m.text() + " m of cloth. How many metres do " + k + " shirts take?"
            : k + " × " + m.text() + " = ?";
        return o.ask(atom, stem, (story ? "Every shirt takes the same amount, so multiply. " : "")
                + "Change the mixed number to an improper fraction first.",
            m.change() + k + " × " + f.n() + " = " + k * f.n() + ", and the denominator stays " + den + ": " + o.result());
    }

    private static Question mixedTimes(int d, SplittableRandom rng) {
        boolean two = d == 5 && rng.nextBoolean();
        Mixed m;
        Mixed other;
        F b;
        do {
            m = mixed(d, rng);
            other = two ? mixed(d, rng) : new Mixed(0, proper(between(rng, 2, List.of(4, 5, 6, 8, 12).get(d - 1)), d, rng));
            b = other.improper();
        } while (m.improper().n() * b.n() % (m.improper().d() * b.d()) == 0);
        F a = m.improper();
        int den = a.d() * b.d();
        int parts = m.part().n() * other.part().n();
        // Multiplying the wholes and the parts apart; with one mixed number, keeping its whole as it is.
        int apart = (two ? m.whole() * other.whole() : m.whole()) * den + parts;
        Options o = new Options(new F(a.n() * b.n(), den)).add(apart, den, ErrorTags.FRAC_MIXED_PART_NOT_MULTIPLIED)
            .add(a.n() * b.d() + b.n() * a.d(), den, ErrorTags.ADD_NOT_MULTIPLY)
            .add(parts, den, ErrorTags.PART_LEFT_OUT);
        return o.ask("mixed-times-fraction", m.text() + " × " + (two ? other.text() : b.text()) + " = ?",
            "Change every mixed number to an improper fraction first. Then multiply the numerators and the denominators.",
            m.change() + (two ? other.change() : "") + a.n() + " × " + b.n() + " = " + a.n() * b.n() + " and " + a.d() + " × "
                + b.d() + " = " + den + ", so the answer is " + o.result());
    }
}
