package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.generator.FractionSumsGenerator.Mixed;
import org.scholarstride.scholarsprout.content.generator.FractionSumsGenerator.Options;
import org.scholarstride.scholarsprout.content.generator.Fractions.F;

/**
 * {@code M.FRAC.DIV}, reciprocals and dividing fractions for Grade 5 (chapter CORDOVA.MME5.C05, docs#117). Scope: as
 * {@link FractionSumsGenerator}, denominators 2–12 in at least half the questions of every level and up to 24 in the
 * rest; answers in simplest form, as a mixed number when above 1 (sums from difficulty 3), and never above 100. Mixed
 * numbers are turned into their reciprocals (from difficulty 3) but not divided. Atoms: {@code reciprocal},
 * {@code whole-by-fraction} (8 ÷ 4/5), {@code fraction-by-whole} (5/6 ÷ 10) and {@code fraction-by-fraction}
 * (3/4 ÷ 9/10). Unit fractions first.
 */
final class FractionDivisionGenerator extends ChapterGenerator {

    static final String SKILL = "M.FRAC.DIV";
    private static final int BIGGEST_ANSWER = 100;
    private static final int BIGGEST_DENOMINATOR = 144;
    private static final String HINT = "Dividing by a number is the same as multiplying by its reciprocal. Turn only the "
        + "second number upside down, then multiply.";

    FractionDivisionGenerator() {
        super("fraction-division", Map.of(SKILL,
            List.of("reciprocal", "whole-by-fraction", "fraction-by-whole", "fraction-by-fraction")),
            Map.of("reciprocal", "finding the reciprocal of a number",
                "whole-by-fraction", "dividing a whole number by a fraction",
                "fraction-by-whole", "dividing a fraction by a whole number",
                "fraction-by-fraction", "dividing a fraction by a fraction"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? atoms(skill).subList(0, 2) : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return atom.equals("reciprocal") ? reciprocal(d, rng) : divide(atom, d, rng);
    }

    private static Question reciprocal(int d, SplittableRandom rng) {
        int top = FractionSumsGenerator.biggest(List.of(10, 12, 15, 20, 24).get(d - 1), rng);
        int kind = rng.nextInt(d <= 2 ? 3 : 5);
        if (kind == 0) {
            int k = between(rng, 2, top);
            return new Options(new F(1, k)).add(k, 1, ErrorTags.FRAC_NOT_INVERTED)
                .add(k - 1, k, ErrorTags.SUBTRACTED_NOT_SHARED)
                .ask("reciprocal", stem(Integer.toString(k)), "Write the number as a fraction with 1 at the bottom. Then turn "
                    + "it upside down.", k + " is the same as " + k + "/1. Turn it upside down: 1/" + k + ".");
        }
        if (kind <= 2) {
            F f = FractionSumsGenerator.proper(between(rng, 2, top), Math.max(d, 2), rng);
            Options o = new Options(new F(f.d(), f.n())).add(f.n(), f.d(), ErrorTags.FRAC_NOT_INVERTED)
                .add(f.d() - f.n(), f.d(), ErrorTags.SUBTRACTED_NOT_SHARED);
            return o.ask("reciprocal", stem(f.text()), "Turn the fraction upside down.",
                "Turn " + f.text() + " upside down: " + (f.n() == 1 ? f.d() + "/1, or " : "") + o.result());
        }
        Mixed m = FractionSumsGenerator.mixed(d, rng);
        F f = m.improper();
        Options o = new Options(new F(f.d(), f.n())).add(f.n(), f.d(), ErrorTags.FRAC_NOT_INVERTED)
            .add(m.whole() * m.part().n() + m.part().d(), m.part().n(), ErrorTags.FRAC_WRONG_PART_INVERTED)
            .add(1, m.whole(), ErrorTags.FRAC_MIXED_FORGOT_PART);
        return o.ask("reciprocal", stem(m.text()), "Change the mixed number to an improper fraction first. Then turn it "
            + "upside down.", m.change() + "Turn it upside down: " + o.result());
    }

    private static String stem(String number) {
        return "What is the reciprocal of " + number + "?";
    }

    /** Whole numbers are kept as k/1, so one rule does all three kinds. */
    private static Question divide(String atom, int d, SplittableRandom rng) {
        int top = FractionSumsGenerator.biggest(List.of(10, 12, 15, 20, 24).get(d - 1), rng);
        F a;
        F b;
        F right;
        do {
            a = atom.equals("whole-by-fraction") ? new F(between(rng, 2, List.of(6, 9, 10, 12, 20).get(d - 1)), 1)
                : FractionSumsGenerator.proper(between(rng, 2, top), d, rng);
            b = atom.equals("fraction-by-whole") ? new F(between(rng, 2, List.of(5, 6, 8, 10, 12).get(d - 1)), 1)
                : FractionSumsGenerator.proper(between(rng, 2, top), d, rng);
            right = new F(a.n() * b.d(), a.d() * b.n());
        } while (!suits(right, d));
        Options o = new Options(right).add(a.n() * b.n(), a.d() * b.d(), ErrorTags.FRAC_NOT_INVERTED)
            .add(right.d(), right.n(), ErrorTags.FRAC_WRONG_PART_INVERTED);
        String first = text(a);
        String second = text(b);
        String over = text(new F(b.d(), b.n()));
        String sum = first + " ÷ " + second;
        String stem = sum + " = ?";
        String working = "The reciprocal of " + second + " is " + over + ", so " + sum + " is the same as " + first + " × "
            + over + ". " + a.n() + " × " + b.d() + " = " + right.n()
            + (right.d() == 1 ? "" : a.d() == 1 || b.n() == 1 ? ", and the denominator is " + right.d()
                : " and " + a.d() + " × " + b.n() + " = " + right.d()) + ", so the answer is " + o.result();
        return o.ask(atom, stem, HINT, working).readAs(Question.spoken(stem.replace(" ÷ ", " divided by ")));
    }

    /** {@code 8} for 8/1, else {@code 4/5}. */
    private static String text(F f) {
        return f.d() == 1 ? Integer.toString(f.n()) : f.text();
    }

    /** Never 1 (nothing to work out); to difficulty 2 a whole number or below 1. */
    private static boolean suits(F right, int d) {
        return right.n() != right.d() && right.d() <= BIGGEST_DENOMINATOR && right.n() <= BIGGEST_ANSWER * right.d()
            && (d >= 3 || right.n() < right.d() || right.n() % right.d() == 0);
    }
}
