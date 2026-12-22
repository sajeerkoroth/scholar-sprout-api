package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.Strip;
import org.scholarstride.scholarsprout.content.generator.Fractions.F;

/**
 * Fractions from Maths Mela 5 chapter 2, Fractions (NCERT.MM5.C02) (docs#60). Scope from the card: denominators 2–12
 * in comparison and number-line work, equivalents scaled up to 100; adding the same unit fraction again and again
 * only (no subtraction, no unlike denominators); comparing by same denominator, same numerator, 1 whole or half (never
 * LCM or cross-multiplying); mixed numbers with halves, thirds and quarters, eighths on the number line. Fractions are
 * written {@code 3/4} and mixed numbers {@code 2 1/4} (read aloud as words, see {@link Fractions}).
 * <ul>
 *   <li>{@code M.FRAC.COMPARE}: {@code same-denominator}, {@code same-numerator} (with a fraction wall at
 *       difficulty 1), {@code benchmark-1}, {@code benchmark-half} (which is more or less, from difficulty 3 also
 *       which sign is true; which is more than 1 whole, which equals half) and {@code same-whole-rule} (the same
 *       fraction of a small and a big whole).</li>
 *   <li>{@code M.FRAC.EQUIV}: {@code pieces-in-piece} (how many sixths make a third, with a wall at difficulty 1–2;
 *       one big piece and small pieces making a whole), {@code scale-up} (which fraction equals 2/3),
 *       {@code missing-term} (3/4 = ?/12, 2/5 = 6/?) and {@code check-equivalent} (which pair is equal).</li>
 *   <li>{@code M.FRAC.ADDLIKE}: {@code add-unit-fractions} (1/5 + 1/5 + 1/5; how many sixths make 1 whole) and
 *       {@code unit-fraction-story} (a share each day or for each child, up to 1 whole).</li>
 *   <li>{@code M.FRAC.IMPROPER}: {@code improper-to-mixed}, {@code mixed-to-improper}, {@code number-line} (0 to 3
 *       with a question mark) and {@code repeated-units-story} (ants in a line, chocolate bars shared).</li>
 * </ul>
 * Not generated (new UI): tapping fractions on a number line, choosing all equal fractions.
 */
final class FractionsGenerator extends ChapterGenerator {

    static final String COMPARE = "M.FRAC.COMPARE";
    static final String EQUIV = "M.FRAC.EQUIV";
    static final String ADDLIKE = "M.FRAC.ADDLIKE";
    static final String IMPROPER = "M.FRAC.IMPROPER";
    /** Largest denominator in comparison and number-line work. */
    static final int MAX_DEN = 12;
    /** Largest number in an equivalent fraction. */
    static final int MAX_EQUIV = 100;

    static final String EQUAL = "They are equal";
    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Zoya", "Kabir", "Tara",
        "Imran");
    /** Things cut into equal parts in the chapter's contexts. */
    private static final List<String> WHOLES = List.of("pizza", "roti", "cake", "chocolate bar");

    FractionsGenerator() {
        super("fractions", Map.of(
            COMPARE, List.of("same-denominator", "same-numerator", "benchmark-1", "benchmark-half", "same-whole-rule"),
            EQUIV, List.of("pieces-in-piece", "scale-up", "missing-term", "check-equivalent"),
            ADDLIKE, List.of("add-unit-fractions", "unit-fraction-story"),
            IMPROPER, List.of("improper-to-mixed", "mixed-to-improper", "number-line", "repeated-units-story")),
            Map.ofEntries(
                Map.entry("same-denominator", "comparing pieces of the same size"),
                Map.entry("same-numerator", "comparing the same number of pieces"),
                Map.entry("benchmark-1", "comparing with 1 whole"),
                Map.entry("benchmark-half", "comparing with half"),
                Map.entry("same-whole-rule", "comparing parts of the same whole"),
                Map.entry("pieces-in-piece", "small pieces that make a bigger piece"),
                Map.entry("scale-up", "making equal fractions"),
                Map.entry("missing-term", "finding the missing number in equal fractions"),
                Map.entry("check-equivalent", "spotting equal fractions"),
                Map.entry("add-unit-fractions", "adding the same fraction again and again"),
                Map.entry("unit-fraction-story", "fraction stories"),
                Map.entry("improper-to-mixed", "writing fractions as wholes and parts"),
                Map.entry("mixed-to-improper", "turning wholes and parts into a fraction"),
                Map.entry("number-line", "fractions on a number line"),
                Map.entry("repeated-units-story", "adding many small parts")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case COMPARE -> switch (d) {
                case 1 -> pick(rng, List.of("same-denominator", "same-numerator", "same-whole-rule"));
                case 2 -> pick(rng, List.of("same-denominator", "same-numerator", "same-whole-rule", "benchmark-1"));
                default -> pick(rng, atoms(skill));
            };
            case EQUIV -> d == 1 ? pick(rng, List.of("pieces-in-piece", "scale-up")) : pick(rng, atoms(skill));
            case ADDLIKE -> d == 1 ? "add-unit-fractions" : pick(rng, atoms(skill));
            default -> d == 1 ? pick(rng, List.of("improper-to-mixed", "number-line")) : pick(rng, atoms(skill));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "same-denominator" -> sameDenominator(d, rng);
            case "same-numerator" -> sameNumerator(d, rng);
            case "benchmark-1" -> benchmarkOne(d, rng);
            case "benchmark-half" -> benchmarkHalf(d, rng);
            case "same-whole-rule" -> sameWhole(d, rng);
            case "pieces-in-piece" -> piecesInPiece(d, rng);
            case "scale-up" -> scaleUp(d, rng);
            case "missing-term" -> missingTerm(d, rng);
            case "check-equivalent" -> checkEquivalent(d, rng);
            case "add-unit-fractions" -> addUnits(d, rng);
            case "unit-fraction-story" -> unitStory(d, rng);
            case "improper-to-mixed" -> improperToMixed(d, rng);
            case "mixed-to-improper" -> mixedToImproper(d, rng);
            case "number-line" -> numberLine(d, rng);
            default -> unitsStoryAboveOne(d, rng);
        };
    }

    // M.FRAC.COMPARE: which is more or less, or which sign is true.

    /**
     * Which of {@code a} and {@code b} (never equal) is more, or less from difficulty 2; from difficulty 3 half the
     * time which of {@code >}, {@code <}, {@code =} makes a true sentence. Picking the other fraction is tagged
     * {@code wrongTag}; saying they are equal {@code FRAC_EQUAL_MIXUP}.
     */
    private static Question which(String atom, F a, F b, String wrongTag, int d, SplittableRandom rng, String hint,
                                  String why) {
        F big = a.compareTo(b) > 0 ? a : b;
        F small = big == a ? b : a;
        if (d >= 3 && rng.nextBoolean()) {
            String l = a.text();
            String r = b.text();
            String right = a == big ? " > " : " < ";
            String other = a == big ? " < " : " > ";
            Map<String, String> wrong = new LinkedHashMap<>();
            wrong.put(l + other + r, wrongTag);
            wrong.put(l + " = " + r, ErrorTags.FRAC_EQUAL_MIXUP);
            return Question.choice(atom, "Which is true?", l + right + r, wrong, hint,
                why + " So " + big.text() + " > " + small.text() + ".");
        }
        boolean more = d == 1 || rng.nextBoolean();
        F answer = more ? big : small;
        F other = more ? small : big;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(other.text(), wrongTag);
        wrong.put(EQUAL, ErrorTags.FRAC_EQUAL_MIXUP);
        return Question.choice(atom, "Which is " + (more ? "more" : "less") + ", " + a.text() + " or " + b.text()
            + "?", answer.text(), wrong, hint, why + " So " + answer.text() + " is " + (more ? "more" : "less") + ".");
    }

    private static Question sameDenominator(int d, SplittableRandom rng) {
        int den = between(rng, 3, d == 1 ? 8 : MAX_DEN);
        int x = between(rng, 1, den - 1);
        int y;
        do {
            y = between(rng, 1, den - 1);
        } while (y == x);
        F a = new F(x, den);
        F b = new F(y, den);
        F big = x > y ? a : b;
        F small = big == a ? b : a;
        Question q = which("same-denominator", a, b, ErrorTags.FRAC_PICKED_SMALLER, d, rng,
            "Both are cut into pieces of the same size. Which has more pieces?",
            "The pieces are the same size (" + Fractions.name(den, true) + "), and " + big.n() + " pieces are more than "
                + small.n() + ".");
        return d == 1 ? q.withDiagram(Diagrams.fractionWall(List.of(new Strip(den, x), new Strip(den, y)))) : q;
    }

    private static Question sameNumerator(int d, SplittableRandom rng) {
        int p = between(rng, 2, d == 1 ? 8 : MAX_DEN);
        int r;
        do {
            r = between(rng, 2, d == 1 ? 8 : MAX_DEN);
        } while (r == p);
        int n = between(rng, 1, Math.min(p, r) - 1);
        F a = new F(n, p);
        F b = new F(n, r);
        F big = p < r ? a : b;
        F small = big == a ? b : a;
        Question q = which("same-numerator", a, b, ErrorTags.FRAC_BIGGER_DENOMINATOR, d, rng,
            "Both have the same number of pieces. Which pieces are bigger?",
            "Both have " + count(n, "piece", "pieces") + ". A whole cut into " + big.d() + " parts has bigger parts than "
                + "a whole cut into " + small.d() + " parts.");
        return d == 1 ? q.withDiagram(Diagrams.fractionWall(List.of(new Strip(p, n), new Strip(r, n)))) : q;
    }

    /** A fraction below 1 with bigger numbers than a fraction above 1, so only 1 whole compares them. */
    private static Question benchmarkOne(int d, SplittableRandom rng) {
        int dp = between(rng, 6, MAX_DEN);
        int np = between(rng, Math.max(4, (dp + 1) / 2), dp - 1);
        int di;
        int ni;
        do {
            di = between(rng, 2, np - 2);
            ni = between(rng, di + 1, Math.min(np - 1, 3 * di));
        } while (ni % di == 0);
        F below = new F(np, dp);
        F above = new F(ni, di);
        if (d >= 3 && rng.nextBoolean()) {
            Map<String, String> wrong = new LinkedHashMap<>();
            wrong.put(below.text(), ErrorTags.FRAC_BIGGER_NUMBERS);
            wrong.put(Fractions.text(dp, dp), ErrorTags.FRAC_EQUAL_MIXUP);
            wrong.put(Fractions.text(between(rng, 1, di - 1), di), ErrorTags.FRAC_PICKED_SMALLER);
            return Question.choice("benchmark-1", "Which fraction is more than 1 whole?", above.text(), wrong,
                "1 whole is all the parts. Which fraction has more parts than the whole is cut into?",
                above.text() + " has " + ni + " parts of a whole cut into " + di + ", so it is more than 1 whole. "
                    + Fractions.text(dp, dp) + " is exactly 1 whole.");
        }
        boolean first = rng.nextBoolean();
        return which("benchmark-1", first ? below : above, first ? above : below, ErrorTags.FRAC_BIGGER_NUMBERS, d,
            rng, "Is each fraction more or less than 1 whole?",
            below.text() + " is less than 1 whole, since " + np + " is less than " + dp + ". " + above.text()
                + " is more than 1 whole, since " + ni + " is more than " + di + ".");
    }

    /** One fraction below half and one above, with different numerators and denominators. */
    private static Question benchmarkHalf(int d, SplittableRandom rng) {
        if (d >= 3 && rng.nextBoolean()) {
            int k = between(rng, 2, 5);
            Map<String, String> wrong = new LinkedHashMap<>();
            wrong.put(Fractions.text(k, 2 * k + 1), ErrorTags.FRAC_HALF_MISJUDGED);
            wrong.put(Fractions.text(k + 1, 2 * k), ErrorTags.FRAC_HALF_MISJUDGED);
            wrong.put(Fractions.text(k - 1, 2 * k), ErrorTags.FRAC_HALF_MISJUDGED);
            return Question.choice("benchmark-half", "Which fraction is equal to half?", Fractions.text(k, 2 * k),
                wrong, "A fraction is half when its numerator added to itself makes its denominator.",
                k + " + " + k + " = " + 2 * k + ", so " + Fractions.text(k, 2 * k) + " is exactly half.");
        }
        int dl;
        int nl;
        int dm;
        int nm;
        do {
            dl = between(rng, 3, MAX_DEN);
            nl = between(rng, 1, (dl - 1) / 2);
            dm = between(rng, 3, MAX_DEN);
            nm = between(rng, dm / 2 + 1, dm - 1);
        } while (dl == dm || nl == nm);
        F less = new F(nl, dl);
        F more = new F(nm, dm);
        boolean first = rng.nextBoolean();
        return which("benchmark-half", first ? less : more, first ? more : less, ErrorTags.FRAC_HALF_MISJUDGED, d, rng,
            "Is each fraction more or less than half?",
            nl + " + " + nl + " = " + 2 * nl + " is less than " + dl + ", so " + less.text() + " is less than half. "
                + nm + " + " + nm + " = " + 2 * nm + " is more than " + dm + ", so " + more.text()
                + " is more than half.");
    }

    /** The same fraction of a small and a big whole: the big whole's share is more. */
    private static Question sameWhole(int d, SplittableRandom rng) {
        String thing = pick(rng, WHOLES);
        String a = pick(rng, NAMES);
        String b;
        do {
            b = pick(rng, NAMES);
        } while (b.equals(a));
        int den = between(rng, 2, d == 1 ? 4 : 8);
        int n = between(rng, 1, den - 1);
        F f = new F(n, den);
        boolean firstBig = rng.nextBoolean();
        String big = firstBig ? a : b;
        String small = firstBig ? b : a;
        String stem = a + " ate " + f.text() + " of a " + (firstBig ? "big" : "small") + " " + thing + ". " + b
            + " ate " + f.text() + " of a " + (firstBig ? "small" : "big") + " " + thing + ". Who ate more?";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(small, ErrorTags.FRAC_PICKED_SMALLER);
        wrong.put("They ate the same amount", ErrorTags.FRAC_DIFFERENT_WHOLES);
        return Question.choice("same-whole-rule", stem, big, wrong, "Are the two wholes the same size?",
            "Both ate " + f.text() + ", but of different wholes. " + f.text() + " of a big " + thing + " is more than "
                + f.text() + " of a small one, so " + big + " ate more.");
    }

    // M.FRAC.EQUIV

    private static Question piecesInPiece(int d, SplittableRandom rng) {
        int a = pick(rng, d == 1 ? List.of(2, 3, 4) : List.of(2, 3, 4, 5, 6));
        int k = between(rng, 2, MAX_DEN / a);
        int b = a * k;
        if (d >= 2 && rng.nextBoolean()) {
            int answer = b - k;
            Mistakes m = new Mistakes(answer, 1, MAX_DEN).add(b, ErrorTags.FRAC_PIECES_IN_WHOLE)
                .add(b - 1, ErrorTags.FRAC_PIECE_SIZE_IGNORED);
            return Question.number("pieces-in-piece", "One 1/" + a + " piece and some 1/" + b
                    + " pieces make 1 whole together. How many 1/" + b + " pieces are there?", answer, m,
                "First find how many 1/" + b + " pieces are the same as the 1/" + a + " piece.",
                b + " pieces of 1/" + b + " make 1 whole. The 1/" + a + " piece is the same as " + k + " of them, so "
                    + b + " − " + k + " = " + answer + " pieces of 1/" + b + " are left to fill the whole.");
        }
        Mistakes m = new Mistakes(k, 1, MAX_DEN).add(b, ErrorTags.FRAC_PIECES_IN_WHOLE)
            .add(1, ErrorTags.FRAC_PIECE_SIZE_IGNORED);
        Question q = Question.number("pieces-in-piece", "How many 1/" + b + " pieces make 1/" + a + "?", k, m,
            "Lay 1/" + b + " pieces along one 1/" + a + " piece. Think how many of each make 1 whole.",
            b + " pieces of 1/" + b + " make 1 whole, and " + a + " pieces of 1/" + a + " make 1 whole. " + b + " is "
                + k + " times " + a + ", so " + k + " pieces of 1/" + b + " make 1/" + a + ".");
        return d <= 2 ? q.withDiagram(Diagrams.fractionWall(List.of(new Strip(a, 1), new Strip(b, 0)))) : q;
    }

    /** A fraction below 1 in its simplest form with a denominator from 2 to 12. */
    private static F simplest(SplittableRandom rng, int maxDen) {
        int den = between(rng, 2, maxDen);
        int n;
        do {
            n = between(rng, 1, den - 1);
        } while (Fractions.gcd(n, den) != 1);
        return new F(n, den);
    }

    /** What to multiply by: 2 at difficulty 1, up to 5 at 2, then as far as the numbers stay within 100. */
    private static int multiplier(F f, int d, SplittableRandom rng) {
        int most = d == 1 ? 2 : d == 2 ? 5 : Math.min(10, MAX_EQUIV / f.d());
        return between(rng, 2, Math.max(2, most));
    }

    private static Question scaleUp(int d, SplittableRandom rng) {
        F f = simplest(rng, d == 1 ? 6 : MAX_DEN);
        int k = multiplier(f, d, rng);
        F answer = new F(f.n() * k, f.d() * k);
        Map<String, String> wrong = new LinkedHashMap<>();
        addWrong(wrong, f, new F(f.n() + k, f.d() + k), ErrorTags.FRAC_ADDED_SAME);
        addWrong(wrong, f, new F(f.n() * k, f.d()), ErrorTags.FRAC_SCALED_ONE_TERM);
        addWrong(wrong, f, new F(f.n(), f.d() * k), ErrorTags.FRAC_SCALED_ONE_TERM);
        addWrong(wrong, f, new F(f.d() * k, f.n() * k), ErrorTags.FRAC_FLIPPED);
        return Question.choice("scale-up", "Which fraction is equal to " + f.text() + "?", answer.text(), wrong,
            "Split every part into the same number of smaller parts: the top and the bottom are multiplied by the same "
                + "number.", f.n() + " × " + k + " = " + answer.n() + " and " + f.d() + " × " + k + " = " + answer.d()
                + ", so " + f.text() + " = " + answer.text() + ".");
    }

    /** Adds a wrong fraction when it is not equal to {@code f} and its numbers stay within 100. */
    private static void addWrong(Map<String, String> wrong, F f, F w, String tag) {
        if (!w.sameValue(f) && w.n() >= 1 && w.n() <= MAX_EQUIV && w.d() <= MAX_EQUIV) {
            wrong.putIfAbsent(w.text(), tag);
        }
    }

    private static Question missingTerm(int d, SplittableRandom rng) {
        F f = simplest(rng, MAX_DEN);
        int k = multiplier(f, d, rng);
        int top = f.n() * k;
        int bottom = f.d() * k;
        String why = f.n() + " × " + k + " = " + top + " and " + f.d() + " × " + k + " = " + bottom + ", so "
            + f.text() + " = " + Fractions.text(top, bottom) + ".";
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(top, 1, MAX_EQUIV).add(f.n() + bottom - f.d(), ErrorTags.FRAC_ADDED_SAME)
                .add(f.n(), ErrorTags.FRAC_SCALED_ONE_TERM).add(k, ErrorTags.FRAC_MULTIPLIER_GIVEN);
            return Question.number("missing-term", f.text() + " = ?/" + bottom + ". What is the missing number?", top, m,
                "Find what the bottom was multiplied by. Multiply the top by the same number.", why);
        }
        Mistakes m = new Mistakes(bottom, 1, MAX_EQUIV).add(f.d() + top - f.n(), ErrorTags.FRAC_ADDED_SAME)
            .add(f.d(), ErrorTags.FRAC_SCALED_ONE_TERM).add(k, ErrorTags.FRAC_MULTIPLIER_GIVEN);
        return Question.number("missing-term", f.text() + " = " + top + "/?. What is the missing number?", bottom, m,
            "Find what the top was multiplied by. Multiply the bottom by the same number.", why);
    }

    private static Question checkEquivalent(int d, SplittableRandom rng) {
        int maxDen = d <= 2 ? 6 : MAX_DEN;
        F f = simplest(rng, maxDen);
        int k = multiplier(f, d, rng);
        String answer = f.text() + " and " + Fractions.text(f.n() * k, f.d() * k);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int tries = 0; wrong.size() < 3 && tries < 50; tries++) {
            F g = simplest(rng, maxDen);
            int j = multiplier(g, d, rng);
            switch (wrong.size()) {
                case 0 -> pair(wrong, g, new F(g.n() + j, g.d() + j), ErrorTags.FRAC_ADDED_SAME);
                case 1 -> pair(wrong, g, new F(g.n() * j, g.d()), ErrorTags.FRAC_SCALED_ONE_TERM);
                default -> pair(wrong, g, new F(g.n(), g.d() * j), ErrorTags.FRAC_SCALED_ONE_TERM);
            }
            wrong.remove(answer);
        }
        return Question.choice("check-equivalent", "Which two fractions are equal?", answer, wrong,
            "Two fractions are equal when the top and the bottom of one are both multiplied by the same number.",
            f.n() + " × " + k + " = " + f.n() * k + " and " + f.d() + " × " + k + " = " + f.d() * k + ", so "
                + f.text() + " = " + Fractions.text(f.n() * k, f.d() * k) + ".");
    }

    private static void pair(Map<String, String> wrong, F g, F w, String tag) {
        if (!w.sameValue(g) && w.n() <= MAX_EQUIV && w.d() <= MAX_EQUIV) {
            wrong.putIfAbsent(g.text() + " and " + w.text(), tag);
        }
    }

    // M.FRAC.ADDLIKE: the same unit fraction again and again, up to 1 whole.

    /** {@code 1/d + 1/d + …} written out, {@code times} terms. */
    private static String sum(int times, int den) {
        List<String> terms = new ArrayList<>();
        for (int i = 0; i < times; i++) {
            terms.add("1/" + den);
        }
        return String.join(" + ", terms);
    }

    private static Question addUnits(int d, SplittableRandom rng) {
        int den = between(rng, 3, d == 1 ? 8 : MAX_DEN);
        int times = between(rng, 2, Math.min(den, d <= 2 ? 4 : 6));
        int form = d >= 2 ? rng.nextInt(3) : rng.nextInt(2);
        if (form == 2) {
            Mistakes m = new Mistakes(den, 1, MAX_DEN).add(1, ErrorTags.FRAC_NUMERATORS_NOT_ADDED);
            return Question.number("add-unit-fractions", "How many 1/" + den + " pieces make 1 whole?", den, m,
                "1 whole is all the equal parts put together.",
                "A whole cut into " + den + " equal parts has " + den + " pieces of 1/" + den + ".");
        }
        String expr = sum(times, den);
        String why = "Adding " + count(times, "piece", "pieces") + " of 1/" + den + " makes " + times + "/" + den
            + ". The pieces stay the same size, so the denominator stays " + den + ".";
        if (form == 1) {
            Mistakes m = new Mistakes(times, 1, MAX_DEN).add(1, ErrorTags.FRAC_NUMERATORS_NOT_ADDED);
            return Question.number("add-unit-fractions", expr + " = ?/" + den + ". What is the missing number?", times,
                m, "Count the pieces of 1/" + den + ".", why);
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        if (times * den <= MAX_EQUIV) {
            wrong.put(Fractions.text(times, times * den), ErrorTags.FRAC_ADDED_DENOMINATORS);
            wrong.put(Fractions.text(1, times * den), ErrorTags.FRAC_ADDED_DENOMINATORS);
        }
        wrong.put(Fractions.text(times + 1, den), ErrorTags.OFF_BY_ONE);
        wrong.put(Fractions.text(times - 1, den), ErrorTags.OFF_BY_ONE);
        wrong.put(Fractions.text(1, den), ErrorTags.FRAC_NUMERATORS_NOT_ADDED);
        return Question.choice("add-unit-fractions", expr + " = ?", Fractions.text(times, den), wrong,
            "Count the pieces. Are the pieces still the same size?", why);
    }

    private static Question unitStory(int d, SplittableRandom rng) {
        String who = pick(rng, NAMES);
        String thing = pick(rng, WHOLES);
        int den = between(rng, 3, MAX_DEN);
        int times = between(rng, 2, Math.min(den, 7));
        String why = count(times, "piece", "pieces") + " of 1/" + den + " make " + times + "/" + den + ".";
        if (d >= 3 && rng.nextBoolean()) {
            Mistakes m = new Mistakes(times, 1, MAX_DEN).add(den, ErrorTags.FRAC_PIECES_IN_WHOLE)
                .add(1, ErrorTags.FRAC_NUMERATORS_NOT_ADDED);
            return Question.number("unit-fraction-story", "A " + thing + " is cut into " + den + " equal pieces. "
                    + who + " eats " + times + "/" + den + " of it. How many pieces does " + who + " eat?", times, m,
                "Each piece is 1/" + den + " of the " + thing + ".", why);
        }
        boolean days = rng.nextBoolean();
        String stem = days
            ? who + " eats 1/" + den + " of a " + thing + " every day for " + count(times, "day", "days")
                + ". What part of the " + thing + " has " + who + " eaten?"
            : times + " children each get 1/" + den + " of a " + thing + ". What part of the " + thing
                + " do they get in all?";
        Map<String, String> wrong = new LinkedHashMap<>();
        if (times * den <= MAX_EQUIV) {
            wrong.put(Fractions.text(times, times * den), ErrorTags.FRAC_ADDED_DENOMINATORS);
        }
        wrong.put(Fractions.text(1, den), ErrorTags.FRAC_NUMERATORS_NOT_ADDED);
        wrong.put(Fractions.text(times + 1, den), ErrorTags.OFF_BY_ONE);
        wrong.put(Fractions.text(times - 1, den), ErrorTags.OFF_BY_ONE);
        return Question.choice("unit-fraction-story", stem, Fractions.text(times, den), wrong,
            "Add 1/" + den + " once for each " + (days ? "day" : "child") + ".", why);
    }

    // M.FRAC.IMPROPER: halves, thirds and quarters as mixed numbers; eighths on the number line.

    /** A mixed number's wrong forms, each only when it is a proper mixed number not equal to {@code wholes r/den}. */
    private static void mixedWrong(Map<String, String> wrong, int wholes, int r, int den, int w, int part, String tag) {
        if (w >= 1 && part >= 1 && part < den && (w * den + part != wholes * den + r)) {
            wrong.putIfAbsent(Fractions.mixed(w, part, den), tag);
        }
    }

    private static Map<String, String> mixedWrongs(int wholes, int r, int den) {
        Map<String, String> wrong = new LinkedHashMap<>();
        mixedWrong(wrong, wholes, r, den, r, wholes, ErrorTags.FRAC_MIXED_SWAPPED);
        mixedWrong(wrong, wholes, r, den, wholes * den + r, r, ErrorTags.FRAC_NUMERATOR_AS_WHOLES);
        mixedWrong(wrong, wholes, r, den, wholes + 1, r, ErrorTags.OFF_BY_ONE);
        mixedWrong(wrong, wholes, r, den, wholes - 1, r, ErrorTags.OFF_BY_ONE);
        mixedWrong(wrong, wholes, r, den, wholes, r + 1, ErrorTags.OFF_BY_ONE);
        mixedWrong(wrong, wholes, r, den, wholes, r - 1, ErrorTags.OFF_BY_ONE);
        return wrong;
    }

    private static Question improperToMixed(int d, SplittableRandom rng) {
        int den = pick(rng, List.of(2, 3, 4));
        int wholes = between(rng, 1, d == 1 ? 2 : d == 2 ? 3 : 5);
        int r = between(rng, 1, den - 1);
        int n = wholes * den + r;
        F f = new F(n, den);
        String why = den + " " + Fractions.name(den, true) + " make 1 whole. " + n + " = " + wholes + " × " + den
            + " + " + r + ", so " + f.text() + " = " + Fractions.mixed(wholes, r, den) + ".";
        if (d >= 2 && rng.nextBoolean()) {
            if (rng.nextBoolean()) {
                Mistakes m = new Mistakes(r, 1, MAX_EQUIV).add(wholes, ErrorTags.FRAC_MIXED_SWAPPED)
                    .add(n, ErrorTags.FRAC_NUMERATOR_AS_WHOLES);
                return Question.number("improper-to-mixed", f.text() + " = " + wholes + " ?/" + den
                        + ". What is the missing number?", r, m,
                    "Take away the " + Fractions.name(den, true) + " that make the whole ones. How many are left?", why);
            }
            Mistakes m = new Mistakes(wholes, 1, MAX_EQUIV).add(n, ErrorTags.FRAC_NUMERATOR_AS_WHOLES)
                .add(r, ErrorTags.FRAC_MIXED_SWAPPED);
            return Question.number("improper-to-mixed", "How many whole ones are there in " + f.text() + "?", wholes,
                m, "Each whole one is all its " + Fractions.name(den, true) + ". How many whole ones can you make?", why);
        }
        return Question.choice("improper-to-mixed", "Which mixed number is the same as " + f.text() + "?",
            Fractions.mixed(wholes, r, den), mixedWrongs(wholes, r, den),
            "How many whole ones can you make from " + Fractions.name(den, true) + "? What is left over?", why);
    }

    private static Question mixedToImproper(int d, SplittableRandom rng) {
        int den = pick(rng, List.of(2, 3, 4));
        int wholes = between(rng, 1, d <= 2 ? 3 : 5);
        int r = between(rng, 1, den - 1);
        int n = wholes * den + r;
        String mixed = Fractions.mixed(wholes, r, den);
        String why = "Each whole is " + den + " " + Fractions.name(den, true) + ", so " + wholes + " × " + den + " = "
            + wholes * den + ", and " + wholes * den + " + " + r + " = " + n + ". So " + mixed + " = "
            + Fractions.text(n, den) + ".";
        if (rng.nextBoolean()) {
            Map<String, String> wrong = new LinkedHashMap<>();
            wrong.put(Fractions.text(wholes * den, den), ErrorTags.FRAC_MIXED_FORGOT_PART);
            wrong.put(Fractions.text(wholes + r, den), ErrorTags.FRAC_MIXED_ADDED);
            wrong.putIfAbsent(Fractions.text(n + 1, den), ErrorTags.OFF_BY_ONE);
            wrong.putIfAbsent(Fractions.text(n - 1, den), ErrorTags.OFF_BY_ONE);
            return Question.choice("mixed-to-improper", "Which fraction is the same as " + mixed + "?",
                Fractions.text(n, den), wrong, "How many " + Fractions.name(den, true) + " are there in each whole?",
                why);
        }
        Mistakes m = new Mistakes(n, 1, MAX_EQUIV).add(wholes * den, ErrorTags.FRAC_MIXED_FORGOT_PART)
            .add(wholes + r, ErrorTags.FRAC_MIXED_ADDED);
        return Question.number("mixed-to-improper", mixed + " = ?/" + den + ". What is the missing number?", n, m,
            "How many " + Fractions.name(den, true) + " are there in each whole? Then add the extra part.", why);
    }

    /** A question mark on a number line from 0 to 1, 2 or 3 cut into halves, thirds, quarters or eighths. */
    private static Question numberLine(int d, SplittableRandom rng) {
        int den = pick(rng, d <= 2 ? List.of(2, 3, 4) : List.of(2, 3, 4, 8));
        int wholes = den == 8 ? 2 : between(rng, 2, 3);
        int steps = wholes * den;
        int at;
        do {
            at = between(rng, d == 1 ? 1 : den + 1, steps - 1);
        } while (at % den == 0);
        F answer = new F(at, den);
        boolean mixed = d >= 4 && at > den && rng.nextBoolean();
        Map<String, String> wrong = new LinkedHashMap<>();
        if (mixed) {
            wrong.putAll(mixedWrongs(at / den, at % den, den));
            wrong.remove(Fractions.mixed(at / den, at % den, den));
            if (den + 1 <= MAX_DEN) {
                wrong.putIfAbsent(Fractions.mixed(at / den, at % den, den + 1), ErrorTags.FRAC_COUNTED_MARKS);
            }
        } else {
            lineWrong(wrong, answer, new F(at, den + 1), ErrorTags.FRAC_COUNTED_MARKS);
            lineWrong(wrong, answer, new F(at, steps), ErrorTags.FRAC_LINE_AS_WHOLE);
            lineWrong(wrong, answer, new F(at + 1, den), ErrorTags.OFF_BY_ONE);
            lineWrong(wrong, answer, new F(at - 1, den), ErrorTags.OFF_BY_ONE);
        }
        String text = mixed ? Fractions.asMixed(at, den) : answer.text();
        String why = "Each whole is cut into " + den + " equal steps, so each step is 1/" + den + ". The question mark is "
            + count(at, "step", "steps") + " from 0, so it is at " + answer.text()
            + (at > den ? ", which is " + Fractions.asMixed(at, den) : "") + ".";
        return Question.choice("number-line", mixed
                ? "Which mixed number is at the question mark on the number line?"
                : "What fraction is at the question mark on the number line?", text, wrong,
            "Count the equal steps between 0 and 1. Then count the steps from 0 to the question mark.", why)
            .withDiagram(Diagrams.numberLine(0, wholes, den, List.of(), at));
    }

    private static void lineWrong(Map<String, String> wrong, F answer, F w, String tag) {
        if (w.n() >= 1 && w.d() <= MAX_DEN && !w.sameValue(answer)) {
            wrong.putIfAbsent(w.text(), tag);
        }
    }

    /** Many equal unit-fraction parts making more than 1 whole: ants in a line, chocolate bars shared. */
    private static Question unitsStoryAboveOne(int d, SplittableRandom rng) {
        int den = pick(rng, List.of(2, 3, 4));
        int times;
        do {
            times = between(rng, den + 1, d <= 2 ? 2 * den + 1 : 4 * den - 1);
        } while (times % den == 0);
        int wholes = times / den;
        int r = times % den;
        boolean ants = rng.nextBoolean();
        String unit = ants ? " cm" : " chocolate bars";
        String stem = ants
            ? "Each ant is 1/" + den + " cm long. " + times + " ants walk in a line, one just behind another. "
                + "How long is the line?"
            : "A teacher gives each of " + times + " children 1/" + den + " of a chocolate bar. How many chocolate "
                + "bars does she give in all?";
        Map<String, String> wrong = new LinkedHashMap<>();
        mixedWrongs(wholes, r, den).forEach((k, tag) -> wrong.put(k + unit, tag));
        if (times * den <= MAX_EQUIV) {
            wrong.put(Fractions.text(times, times * den) + (ants ? " cm" : " of a chocolate bar"),
                ErrorTags.FRAC_ADDED_DENOMINATORS);
        }
        return Question.choice("repeated-units-story", stem, Fractions.mixed(wholes, r, den) + unit, wrong,
            "Add 1/" + den + " once for each " + (ants ? "ant" : "child") + ", then make whole ones.",
            times + " pieces of 1/" + den + " make " + Fractions.text(times, den) + ". " + den + " "
                + Fractions.name(den, true) + " make 1 whole, so " + Fractions.text(times, den) + " = "
                + Fractions.mixed(wholes, r, den) + ".");
    }
}
