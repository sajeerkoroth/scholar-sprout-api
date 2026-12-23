package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.NUM.LARGE}, numbers in lakhs (chapter CORDOVA.MME5.C01 O3). Scope: whole numbers from 1 lakh, 6 digits to
 * difficulty 3 and 7 digits (to 99,99,999) from 4; no crores. Atoms: {@code indian-commas}, {@code lakhs-to-figures}
 * and {@code lakhs-to-words}, {@code digit-worth-lakhs}, {@code compare-lakhs}, {@code thousands-in-lakhs}, and
 * {@code international-commas} from difficulty 3. Whole 6- and 7-digit answers are options, since the number pad takes
 * 6 digits; only a digit's worth and thousands in lakhs are typed.
 */
final class LargeNumbersGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.LARGE";
    private static final List<String> PLACES = List.of("ones", "tens", "hundreds", "thousands", "ten thousands", "lakhs",
        "ten lakhs");

    LargeNumbersGenerator() {
        super("numbers-lakhs", Map.of(SKILL, List.of("indian-commas", "lakhs-to-figures", "lakhs-to-words",
            "digit-worth-lakhs", "compare-lakhs", "thousands-in-lakhs", "international-commas")), Map.of(
                "indian-commas", "commas in big numbers",
                "lakhs-to-figures", "writing lakhs in figures",
                "lakhs-to-words", "reading lakhs",
                "digit-worth-lakhs", "place value in lakhs",
                "compare-lakhs", "comparing numbers in lakhs",
                "thousands-in-lakhs", "how thousands make lakhs",
                "international-commas", "international commas"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of("indian-commas", "lakhs-to-figures", "thousands-in-lakhs")
            : d == 2 ? atoms(skill).subList(0, 6) : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "indian-commas" -> commas(d, true, rng);
            case "international-commas" -> commas(d, false, rng);
            case "lakhs-to-figures" -> name(d, true, rng);
            case "lakhs-to-words" -> name(d, false, rng);
            case "digit-worth-lakhs" -> worth(d, rng);
            case "compare-lakhs" -> compare(d, rng);
            default -> thousands(d, rng);
        };
    }

    /** 6 different digits other than 0, or 7 from difficulty 4. */
    private static List<Integer> digits(int d, SplittableRandom rng) {
        List<Integer> all = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9));
        MulFacts69Generator.shuffle(all, rng);
        return new ArrayList<>(all.subList(0, d <= 3 ? 6 : 7));
    }

    /** {@code x} with a comma before each group; group sizes from the right. */
    private static String grouped(int x, int... sizes) {
        String rest = Integer.toString(x);
        StringBuilder out = new StringBuilder();
        for (int i = 0; !rest.isEmpty(); i++) {
            int cut = Math.max(0, rest.length() - sizes[Math.min(i, sizes.length - 1)]);
            out.insert(0, rest.substring(cut) + (i == 0 ? "" : ","));
            rest = rest.substring(0, cut);
        }
        return out.toString();
    }

    private static Question commas(int d, boolean indian, SplittableRandom rng) {
        int x = PlaceValue10kGenerator.number(digits(d, rng));
        String home = grouped(x, 3, 2);
        String abroad = grouped(x, 3);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(indian ? abroad : home, ErrorTags.COMMA_SYSTEM_MIXED);
        wrong.put(grouped(x, 2, 3), ErrorTags.COMMA_MISPLACED);
        wrong.put(grouped(x, 2), ErrorTags.COMMA_MISPLACED);
        wrong.remove(indian ? home : abroad);
        return indian
            ? Question.choice("indian-commas", "Which shows " + x + " with commas in the Indian way?", home, wrong,
                "Start from the right. The first comma comes after three digits. After that, one comes after every two.",
                "From the right: three digits first, then two at a time. " + x + " is " + home + ".")
            : Question.choice("international-commas", "Which shows " + home + " with commas in the international way?",
                abroad, wrong, "In the international way every comma comes after three digits, counted from the right.",
                "Counted in threes from the right, " + home + " is " + abroad + ".");
    }

    private static Question name(int d, boolean toFigures, SplittableRandom rng) {
        List<Integer> ds = digits(d, rng);
        int zero = between(rng, 2, ds.size() - 2);
        ds.set(zero, 0);
        int x = PlaceValue10kGenerator.number(ds);
        List<Integer> moved = new ArrayList<>(ds);
        moved.set(zero, ds.get(zero + 1));
        moved.set(zero + 1, 0);
        List<Integer> swapped = new ArrayList<>(ds);
        swapped.set(0, ds.get(1));
        swapped.set(1, ds.get(0));
        List<Integer> dropped = new ArrayList<>(ds);
        dropped.remove(zero);
        Map<Integer, String> slips = new LinkedHashMap<>();
        slips.put(PlaceValue10kGenerator.number(moved), ErrorTags.PLACE_VALUE_SHIFTED);
        slips.put(PlaceValue10kGenerator.number(swapped), ErrorTags.SWAPPED_DIGITS);
        slips.put(PlaceValue10kGenerator.number(dropped), ErrorTags.ZERO_PLACE_DROPPED);
        Map<String, String> wrong = new LinkedHashMap<>();
        slips.forEach((v, tag) -> wrong.put(toFigures ? n(v) : NumberWords.lakhs(v), tag));
        String why = n(x) + " is " + NumberWords.lakhs(x) + ".";
        return toFigures
            ? Question.choice("lakhs-to-figures", "Which number is " + NumberWords.lakhs(x) + "?", n(x), wrong,
                "Write the lakhs first, then two digits for the thousands, then three digits for the rest.", why)
            : Question.choice("lakhs-to-words", "Which is the number name of " + n(x) + "?", NumberWords.lakhs(x), wrong,
                "The digits before the first comma are the lakhs. The next two digits are the thousands.", why);
    }

    private static Question worth(int d, SplittableRandom rng) {
        List<Integer> ds = digits(d, rng);
        int x = PlaceValue10kGenerator.number(ds);
        // Thousands to lakhs: the places this skill adds or leans on. Never ten lakhs, which needs 7 typed digits.
        int place = between(rng, 3, 5);
        int digit = ds.get(ds.size() - 1 - place);
        int answer = digit * (int) Math.pow(10, place);
        Mistakes m = new Mistakes(answer, 1, 9_999_999).add(digit, ErrorTags.FACE_VALUE_FOR_PLACE)
            .add(answer / 10, ErrorTags.PLACE_VALUE_SHIFTED).add(answer * 10, ErrorTags.PLACE_VALUE_SHIFTED);
        return Question.number("digit-worth-lakhs", "In " + n(x) + ", what is the digit " + digit + " worth?", answer, m,
            "Name the places from the right: ones, tens, hundreds, thousands, ten thousands, lakhs.",
            "The " + digit + " is in the " + PLACES.get(place) + " place, so it is worth " + n(answer) + ".");
    }

    private static Question compare(int d, SplittableRandom rng) {
        List<Integer> ds = digits(d, rng);
        int size = ds.size();
        boolean largest = rng.nextBoolean();
        int x = PlaceValue10kGenerator.number(ds);
        // The same lakhs, then a different thousand and a different hundred, and one number a digit shorter or longer.
        List<Integer> list = new ArrayList<>(List.of(x));
        for (int at : new int[] {size - 4, size - 3}) {
            List<Integer> other = new ArrayList<>(ds);
            other.set(at, ds.get(at) == 9 ? between(rng, 1, 8) : ds.get(at) + 1);
            list.add(PlaceValue10kGenerator.number(other));
        }
        int trap = largest ? 9 * (int) Math.pow(10, size - 2) + between(rng, 1000, 9999)
            : (int) Math.pow(10, size) + between(rng, 1000, 9999);
        if (trap > 9_999_999) {
            trap = 9_900_000 + between(rng, 1000, 9999);
        }
        list.add(trap);
        int answer = list.stream().reduce(largest ? Math::max : Math::min).orElseThrow();
        int opposite = list.stream().reduce(largest ? Math::min : Math::max).orElseThrow();
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(n(trap), Integer.toString(trap).length() == size ? ErrorTags.NOT_COMPARED_ALL : ErrorTags.MORE_DIGITS_IGNORED);
        wrong.putIfAbsent(n(opposite), ErrorTags.OPPOSITE_COMPARISON);
        list.forEach(v -> wrong.putIfAbsent(n(v), ErrorTags.NOT_COMPARED_ALL));
        return Question.choice("compare-lakhs", "Which number is the " + (largest ? "largest" : "smallest") + "?", n(answer),
            wrong, "Count the digits first. With the same number of digits, compare from the left.",
            "Compared from the left, " + n(answer) + " is the " + (largest ? "largest" : "smallest") + ".");
    }

    private static Question thousands(int d, SplittableRandom rng) {
        int lakhs = between(rng, 1, d == 1 ? 5 : d <= 3 ? 9 : 50);
        int unit = d == 1 ? 1000 : pick(rng, List.of(1000, 10_000));
        int extra = d >= 3 ? between(rng, 1, 9) * 10_000 : 0;
        int x = lakhs * 100_000 + extra;
        int answer = x / unit;
        String many = unit == 1000 ? "thousands" : "ten thousands";
        Mistakes m = new Mistakes(answer, 1, 99_999).add(answer / 10, ErrorTags.PLACE_VALUE_SHIFTED)
            .add(answer * 10, ErrorTags.PLACE_VALUE_SHIFTED).add(lakhs, ErrorTags.REGROUP_MISSED);
        return Question.number("thousands-in-lakhs", "How many " + many + " make " + n(x) + "?", answer, m,
            unit == 1000 ? "1 lakh is a hundred thousand. Count the thousands in every lakh."
                : "1 lakh is a hundred thousand. How many ten thousands is that?",
            n(answer) + " × " + n(unit) + " = " + n(x) + ", so " + n(answer) + " " + many + " make " + n(x) + ".");
    }
}
