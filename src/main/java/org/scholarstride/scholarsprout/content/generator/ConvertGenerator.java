package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.generator.Units.Pair;

/**
 * {@code M.MEAS.CONVERT}, converting and working with mixed units of length, weight and capacity (chapters
 * NCERT.MM5.C05 O2, O3, O5 and C08 O2–O5, O7, O8, docs#60). Scope: mm, cm, m, km; mg, g, kg, quintal, tonne; ml, l;
 * whole numbers only, at most 5 digits (99,999), nothing negative.
 * <ul>
 *   <li>One pair of units each: {@code mm-cm}, {@code cm-m}, {@code m-km}, {@code kg-g}, {@code g-mg},
 *       {@code l-ml} (7 m = ? cm, or 4,000 g = ? kg), and {@code quintal-tonne} (100 kg = 1 quintal,
 *       1,000 kg = 1 tonne, 10 quintals = 1 tonne).</li>
 *   <li>{@code mixed-to-single}: 6 m 34 cm = ? cm, the small part filling all its places.</li>
 *   <li>{@code place-of-zero-error}: 5 kg 50 g = ? g, where a zero must hold a place (not 5,500 g).</li>
 *   <li>{@code single-to-mixed}: write 6,870 m in km and m (always a choice).</li>
 *   <li>{@code compare-mixed}: which of &lt;, = and &gt; is true for 4 m 5 cm and 450 cm (always a choice).</li>
 *   <li>{@code add-mixed}, {@code subtract-mixed}: unit by unit with regrouping every time; the answer in mixed
 *       units (a choice), or from difficulty 4 sometimes in the small unit (a number).</li>
 * </ul>
 */
final class ConvertGenerator extends ChapterGenerator {

    static final String SKILL = "M.MEAS.CONVERT";
    static final List<String> PAIR_ATOMS = Units.MIXED.stream().map(Pair::atom).toList();
    static final List<String> ATOMS = List.of("mm-cm", "cm-m", "m-km", "kg-g", "g-mg", "l-ml", "quintal-tonne",
        "mixed-to-single", "single-to-mixed", "place-of-zero-error", "compare-mixed", "add-mixed", "subtract-mixed");
    static final int MAX = 99_999;
    private static final String LENGTH = "NCERT.MM5.C05";
    private static final String WEIGHT = "NCERT.MM5.C08";
    /** Numbers a conversion never asks for or answers with, because the hint ("1 m = 100 cm") shows them. */
    private static final Set<Integer> IN_HINTS = Set.of(1, 10, 100, 1000);
    /** The pairs whose small part can be too short for its places (a zero must hold a place). */
    private static final List<Pair> WITH_ZEROS = List.of(Units.CM_M, Units.M_KM, Units.KG_G, Units.G_MG, Units.L_ML);

    ConvertGenerator() {
        super("convert-units", Map.of(SKILL, ATOMS), Map.ofEntries(
            Map.entry("mm-cm", "changing between millimetres and centimetres"),
            Map.entry("cm-m", "changing between centimetres and metres"),
            Map.entry("m-km", "changing between metres and kilometres"),
            Map.entry("kg-g", "changing between kilograms and grams"),
            Map.entry("g-mg", "changing between grams and milligrams"),
            Map.entry("l-ml", "changing between litres and millilitres"),
            Map.entry("quintal-tonne", "changing between quintals, tonnes and kilograms"),
            Map.entry("mixed-to-single", "writing mixed units as one unit"),
            Map.entry("single-to-mixed", "writing one unit as mixed units"),
            Map.entry("place-of-zero-error", "keeping the zeros in mixed units"),
            Map.entry("compare-mixed", "comparing amounts in mixed units"),
            Map.entry("add-mixed", "adding amounts in mixed units"),
            Map.entry("subtract-mixed", "taking away amounts in mixed units")));
    }

    /** C05 converts lengths, C08 weights and capacities; the mixed-unit atoms are in both (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of(LENGTH, List.of("mm-cm", "cm-m", "m-km", "mixed-to-single", "single-to-mixed",
            "place-of-zero-error", "compare-mixed", "add-mixed", "subtract-mixed"),
            WEIGHT, List.of("kg-g", "g-mg", "l-ml", "quintal-tonne", "mixed-to-single", "single-to-mixed",
                "place-of-zero-error", "compare-mixed", "add-mixed", "subtract-mixed"));
    }

    /** The pairs of units the chapters use. */
    private static List<Pair> pairs(List<Pair> all, ChapterLimits limits) {
        return all.stream().filter(p -> limits.allow(p.kind() == Units.Kind.LENGTH ? LENGTH : WEIGHT)).toList();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> pick(rng, PAIR_ATOMS);
            case 2 -> pick(rng, List.of(pick(rng, PAIR_ATOMS), "quintal-tonne", "mixed-to-single"));
            case 3 -> pick(rng, List.of(pick(rng, PAIR_ATOMS), "quintal-tonne", "mixed-to-single",
                "place-of-zero-error", "single-to-mixed", "compare-mixed"));
            case 4 -> pick(rng, List.of("place-of-zero-error", "single-to-mixed", "compare-mixed", "add-mixed",
                "subtract-mixed"));
            default -> pick(rng, List.of("place-of-zero-error", "compare-mixed", "add-mixed", "subtract-mixed"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return question(skill, 0, atom, d, ChapterLimits.NONE, rng);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, ChapterLimits limits,
                                SplittableRandom rng) {
        return switch (atom) {
            case "quintal-tonne" -> quintalTonne(d, rng);
            case "mixed-to-single" -> mixedToSingle(d, limits, rng);
            case "place-of-zero-error" -> placeOfZero(d, limits, rng);
            case "single-to-mixed" -> singleToMixed(d, limits, rng);
            case "compare-mixed" -> compare(d, limits, rng);
            case "add-mixed" -> add(d, limits, rng);
            case "subtract-mixed" -> subtract(d, limits, rng);
            default -> pair(pairOf(atom), d, rng);
        };
    }

    private static Pair pairOf(String atom) {
        return Units.MIXED.stream().filter(p -> p.atom().equals(atom)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("no pair of units for " + atom));
    }

    /** Most big units in a question, by difficulty, so the small amount stays within 5 digits. */
    private static int maxBig(Pair p, int d) {
        int cap = switch (d) {
            case 1 -> 9;
            case 2 -> 20;
            case 3 -> 99;
            default -> 999;
        };
        return Math.min(cap, MAX / p.factor());
    }

    private static String hint(Pair p) {
        return "1 " + p.big() + " = " + n(p.factor()) + " " + p.small() + ".";
    }

    private static Question pair(Pair p, int d, SplittableRandom rng) {
        int pickBig;
        do {
            pickBig = between(rng, 2, maxBig(p, d));
        } while (IN_HINTS.contains(pickBig) || IN_HINTS.contains(pickBig * p.factor()));
        int big = pickBig;
        int small = big * p.factor();
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(small, 1, MAX);
            Units.wrongFactors(p.factor()).forEach(f -> m.add(big * f, ErrorTags.CONVERSION_FACTOR_WRONG));
            return Question.number(p.atom(), n(big) + " " + p.big() + " = ? " + p.small(), small, m, hint(p),
                n(big) + " × " + n(p.factor()) + " = " + n(small) + ", so " + n(big) + " " + p.big() + " = "
                    + n(small) + " " + p.small() + ".");
        }
        Mistakes m = new Mistakes(big, 1, MAX);
        for (int f : Units.wrongFactors(p.factor())) {
            if (small % f == 0) {
                m.add(small / f, ErrorTags.CONVERSION_FACTOR_WRONG);
            }
        }
        return Question.number(p.atom(), n(small) + " " + p.small() + " = ? " + p.big(), big, m, hint(p),
            n(small) + " ÷ " + n(p.factor()) + " = " + n(big) + ", so " + n(small) + " " + p.small() + " = "
                + n(big) + " " + p.big() + ".");
    }

    /** One conversion between quintals, tonnes and kilograms, either way. */
    private record Heavy(String from, String to, int factor, int wrongFactor) {
    }

    private static final List<Heavy> HEAVY = List.of(new Heavy("tonne", "kg", 1000, 100),
        new Heavy("quintal", "kg", 100, 1000), new Heavy("tonne", "quintal", 10, 100));

    private static Question quintalTonne(int d, SplittableRandom rng) {
        Heavy h = pick(rng, HEAVY);
        int big;
        do {
            big = between(rng, 2, Math.min(d == 1 ? 9 : d == 2 ? 20 : 99, MAX / h.factor()));
        } while (IN_HINTS.contains(big) || IN_HINTS.contains(big * h.factor()));
        int small = big * h.factor();
        String hint = "100 kg = 1 quintal, 1,000 kg = 1 tonne, and 10 quintals = 1 tonne.";
        if (rng.nextBoolean()) {
            Mistakes m = new Mistakes(small, 1, MAX).add(big * h.wrongFactor(), ErrorTags.CONVERSION_FACTOR_WRONG);
            return Question.number("quintal-tonne", Units.amount(big, h.from()) + " = ? " + plural(h.to()), small, m,
                hint, Units.amount(big, h.from()) + " = " + n(big) + " × " + n(h.factor()) + " = "
                    + Units.amount(small, h.to()) + ".");
        }
        Mistakes m = new Mistakes(big, 1, MAX);
        if (small % h.wrongFactor() == 0) {
            m.add(small / h.wrongFactor(), ErrorTags.CONVERSION_FACTOR_WRONG);
        }
        return Question.number("quintal-tonne", Units.amount(small, h.to()) + " = ? " + plural(h.from()), big, m,
            hint, n(small) + " ÷ " + n(h.factor()) + " = " + n(big) + ", so " + Units.amount(small, h.to()) + " = "
                + Units.amount(big, h.from()) + ".");
    }

    private static String plural(String unit) {
        return unit.equals("kg") ? "kg" : unit + "s";
    }

    /** A small part that fills all its places: 1–9 mm, 10–99 cm, 100–999 g. */
    private static int fullSmall(Pair p, SplittableRandom rng) {
        return between(rng, p.factor() / 10, p.factor() - 1);
    }

    private static Question mixedToSingle(int d, ChapterLimits limits, SplittableRandom rng) {
        Pair p = pick(rng, pairs(Units.MIXED, limits));
        int big = between(rng, 2, maxBig(p, Math.min(d, 3)) - 1);
        int part = fullSmall(p, rng);
        int total = big * p.factor() + part;
        Mistakes m = new Mistakes(total, 1, MAX).add(big * p.factor(), ErrorTags.PART_LEFT_OUT);
        Units.wrongFactors(p.factor()).forEach(f -> m.add(big * f + part, ErrorTags.CONVERSION_FACTOR_WRONG));
        String shown = Units.mixed(big, p.big(), part, p.small());
        return Question.number("mixed-to-single", shown + " = ? " + p.small(), total, m,
            hint(p) + " Change the " + p.big() + " into " + p.small() + ", then add the " + p.small() + ".",
            n(big) + " " + p.big() + " = " + n(big * p.factor()) + " " + p.small() + ", and " + n(big * p.factor())
                + " + " + n(part) + " = " + n(total) + ", so " + shown + " = " + n(total) + " " + p.small() + ".");
    }

    /** A small part with fewer digits than its places: 1–9 cm in a metre, 1–99 g in a kilogram. */
    private static int shortSmall(Pair p, SplittableRandom rng) {
        return rng.nextBoolean() && p.factor() == 1000 ? 10 * between(rng, 1, 9) : between(rng, 1, p.factor() / 10 - 1);
    }

    /** {@code 5 kg 50 g} misread as 5,500 g: the small part's digits put at the front of its places. */
    static int misplaced(Pair p, int big, int part) {
        int digits = Integer.toString(p.factor()).length() - 1;
        int shift = 1;
        for (int i = Integer.toString(part).length(); i < digits; i++) {
            shift *= 10;
        }
        return big * p.factor() + part * shift;
    }

    private static Question placeOfZero(int d, ChapterLimits limits, SplittableRandom rng) {
        Pair p = pick(rng, pairs(WITH_ZEROS, limits));
        int big = between(rng, 2, maxBig(p, Math.min(d, 3)) - 1);
        int part = shortSmall(p, rng);
        int total = big * p.factor() + part;
        Mistakes m = new Mistakes(total, 1, MAX).add(misplaced(p, big, part), ErrorTags.SMALL_PART_MISPLACED)
            .add(Integer.parseInt(big + "" + part), ErrorTags.ZERO_PLACE_DROPPED)
            .add(big * p.factor(), ErrorTags.PART_LEFT_OUT);
        String shown = Units.mixed(big, p.big(), part, p.small());
        int places = Integer.toString(p.factor()).length() - 1;
        return Question.number("place-of-zero-error", shown + " = ? " + p.small(), total, m,
            hint(p) + " The " + p.small() + " fill the last " + places + " places, so put a zero in any place they "
                + "do not fill.",
            n(big) + " " + p.big() + " = " + n(big * p.factor()) + " " + p.small() + ", and " + n(big * p.factor())
                + " + " + n(part) + " = " + n(total) + ", so " + shown + " = " + n(total) + " " + p.small() + ".");
    }

    private static Question singleToMixed(int d, ChapterLimits limits, SplittableRandom rng) {
        Pair p = pick(rng, pairs(Units.MIXED, limits));
        int big = between(rng, 2, maxBig(p, Math.min(d, 3)) - 1);
        int part = rng.nextBoolean() ? fullSmall(p, rng) : between(rng, 1, p.factor() - 1);
        int total = big * p.factor() + part;
        String answer = p.mixed(total);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (part % 10 == 0) {
            wrong.put(Units.mixed(big, p.big(), part / 10, p.small()), ErrorTags.SMALL_PART_MISPLACED);
        } else if (part * 10 < p.factor()) {
            wrong.put(Units.mixed(big, p.big(), part * 10, p.small()), ErrorTags.SMALL_PART_MISPLACED);
        }
        for (int f : Units.wrongFactors(p.factor())) {
            if (total / f >= 1) {
                wrong.putIfAbsent(Units.mixed(total / f, p.big(), total % f, p.small()),
                    ErrorTags.CONVERSION_FACTOR_WRONG);
            }
        }
        wrong.putIfAbsent(Units.mixed(big + 1, p.big(), part, p.small()), ErrorTags.OFF_BY_ONE);
        wrong.putIfAbsent(Units.mixed(big - 1, p.big(), part, p.small()), ErrorTags.OFF_BY_ONE);
        return Question.choice("single-to-mixed", "Write " + n(total) + " " + p.small() + " in " + p.big() + " and "
                + p.small() + ".", answer, wrong,
            hint(p) + " Find how many whole " + p.big() + " there are, and what is left over.",
            n(total) + " " + p.small() + " = " + n(big * p.factor()) + " " + p.small() + " + " + n(part) + " "
                + p.small() + " = " + answer + ".");
    }

    private static String sign(int a, int b) {
        return a < b ? "<" : a == b ? "=" : ">";
    }

    private static Question compare(int d, ChapterLimits limits, SplittableRandom rng) {
        Pair p = pick(rng, pairs(WITH_ZEROS, limits));
        int big = between(rng, 2, maxBig(p, Math.min(d, 3)) - 1);
        int part = shortSmall(p, rng);
        int left = big * p.factor() + part;
        int misread = misplaced(p, big, part);
        int right = switch (rng.nextInt(3)) {
            case 0 -> left;
            case 1 -> misread;
            default -> {
                int r;
                do {
                    r = left + (rng.nextBoolean() ? 1 : -1) * between(rng, 1, p.factor() / 2);
                } while (r == left || r < 1 || r > MAX);
                yield r;
            }
        };
        String l = Units.mixed(big, p.big(), part, p.small());
        String r = n(right) + " " + p.small();
        String correct = sign(left, right);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String s : List.of("<", "=", ">")) {
            if (s.equals(correct)) {
                continue;
            }
            String tag = s.equals(sign(misread, right)) ? ErrorTags.SMALL_PART_MISPLACED
                : Units.wrongFactors(p.factor()).stream().anyMatch(f -> s.equals(sign(big * f + part, right)))
                ? ErrorTags.CONVERSION_FACTOR_WRONG : ErrorTags.OPPOSITE_COMPARISON;
            wrong.put(l + " " + s + " " + r, tag);
        }
        return Question.choice("compare-mixed", "Compare " + l + " and " + r + ". Which is true?",
            l + " " + correct + " " + r, wrong,
            "Write " + l + " in " + p.small() + " first. " + hint(p),
            l + " = " + n(left) + " " + p.small() + ", so " + l + " " + correct + " " + r + ".");
    }

    /**
     * The pairs for adding and taking away: centimetres and metres or millimetres at difficulty 1–2 (any, if the
     * chapters have no lengths), any from 3.
     */
    private static Pair addPair(int d, ChapterLimits limits, SplittableRandom rng) {
        List<Pair> small = pairs(List.of(Units.MM_CM, Units.CM_M), limits);
        return pick(rng, d <= 2 && !small.isEmpty() ? small : pairs(Units.MIXED, limits));
    }

    private static Question add(int d, ChapterLimits limits, SplittableRandom rng) {
        Pair p = addPair(d, limits, rng);
        int cap = Math.min(d <= 2 ? 9 : 49, MAX / p.factor() / 2 - 1);
        int b1 = between(rng, 1, cap);
        int b2 = between(rng, 1, cap);
        int s1;
        int s2;
        do {
            s1 = between(rng, 1, p.factor() - 1);
            s2 = between(rng, 1, p.factor() - 1);
        } while (s1 + s2 <= p.factor());
        int total = (b1 + b2) * p.factor() + s1 + s2;
        String stem = Units.mixed(b1, p.big(), s1, p.small()) + " + " + Units.mixed(b2, p.big(), s2, p.small());
        String hint = "Add the " + p.small() + " first. " + hint(p) + " Turn every " + n(p.factor()) + " "
            + p.small() + " into 1 " + p.big() + ".";
        String explain = n(s1) + " + " + n(s2) + " = " + n(s1 + s2) + " " + p.small() + " = 1 " + p.big() + " "
            + n(s1 + s2 - p.factor()) + " " + p.small() + ". Then " + n(b1) + " + " + n(b2) + " + 1 = " + n(b1 + b2 + 1)
            + " " + p.big() + ". In all: " + p.mixed(total) + ".";
        if (d >= 4 && rng.nextBoolean()) {
            Mistakes m = new Mistakes(total, 1, MAX).add(total - p.factor(), ErrorTags.UNITS_NOT_REGROUPED)
                .add((b1 + b2) * p.factor(), ErrorTags.PART_LEFT_OUT);
            return Question.number("add-mixed", stem + ". How many " + Units.name(p.small()) + " is that in all?",
                total, m, hint, explain + " That is " + n(total) + " " + p.small() + ".");
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        int rest = s1 + s2 - p.factor();
        wrong.put(Units.mixed(b1 + b2, p.big(), rest, p.small()), ErrorTags.UNITS_NOT_REGROUPED);
        wrong.put(Units.mixed(Math.abs(b1 - b2) + 1, p.big(), rest, p.small()), ErrorTags.OPPOSITE_OPERATION);
        wrong.put(Units.mixed(b1 + b2 + 2, p.big(), rest, p.small()), ErrorTags.OFF_BY_ONE);
        return Question.choice("add-mixed", stem + " = ?", p.mixed(total), wrong, hint, explain);
    }

    private static Question subtract(int d, ChapterLimits limits, SplittableRandom rng) {
        Pair p = addPair(d, limits, rng);
        int cap = Math.min(d <= 2 ? 9 : 99, MAX / p.factor() - 1);
        int b1 = between(rng, 2, cap);
        int b2 = between(rng, 1, b1 - 1);
        int s1;
        int s2;
        do {
            s1 = between(rng, 0, p.factor() - 2);
            s2 = between(rng, 1, p.factor() - 1);
        } while (s1 >= s2);
        int a = b1 * p.factor() + s1;
        int b = b2 * p.factor() + s2;
        int diff = a - b;
        int bigLeft = b1 - b2 - 1;
        String stem = Units.mixed(b1, p.big(), s1, p.small()) + " − " + Units.mixed(b2, p.big(), s2, p.small());
        String hint = "There are not enough " + p.small() + " to take away. Open 1 " + p.big() + " into "
            + n(p.factor()) + " " + p.small() + " first.";
        String explain = "Open 1 " + p.big() + ": " + Units.mixed(b1, p.big(), s1, p.small()) + " = "
            + Units.mixed(b1 - 1, p.big(), s1 + p.factor(), p.small()) + ". Then " + n(s1 + p.factor()) + " − " + n(s2)
            + " = " + n(s1 + p.factor() - s2) + " " + p.small() + " and " + n(b1 - 1) + " − " + n(b2) + " = "
            + n(bigLeft) + " " + p.big() + ". The answer is " + p.mixed(diff) + ".";
        if (d >= 4 && rng.nextBoolean()) {
            Mistakes m = new Mistakes(diff, 1, MAX).add(diff + p.factor(), ErrorTags.UNITS_NOT_REGROUPED)
                .add((b1 - b2) * p.factor() + s2 - s1, ErrorTags.SMALLER_FROM_LARGER);
            return Question.number("subtract-mixed", stem + ". How many " + Units.name(p.small()) + " is that?",
                diff, m, hint, explain + " That is " + n(diff) + " " + p.small() + ".");
        }
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(Units.mixed(bigLeft + 1, p.big(), s1 + p.factor() - s2, p.small()), ErrorTags.UNITS_NOT_REGROUPED);
        wrong.putIfAbsent(Units.mixed(b1 - b2, p.big(), s2 - s1, p.small()), ErrorTags.SMALLER_FROM_LARGER);
        wrong.putIfAbsent(p.mixed(a + b), ErrorTags.OPPOSITE_OPERATION);
        if (bigLeft >= 1) {
            wrong.putIfAbsent(Units.mixed(bigLeft - 1, p.big(), s1 + p.factor() - s2, p.small()), ErrorTags.OFF_BY_ONE);
        }
        return Question.choice("subtract-mixed", stem + " = ?", p.mixed(diff), wrong, hint, explain);
    }
}
