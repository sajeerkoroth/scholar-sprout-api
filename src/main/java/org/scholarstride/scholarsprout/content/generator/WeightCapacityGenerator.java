package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.generator.Units.Pair;

/**
 * {@code M.MEAS.WEIGHT} and {@code M.MEAS.CAPACITY} as Maths Mela 5 uses them (chapter NCERT.MM5.C08 O1, O4, O7, O8,
 * docs#60). Scope: mg, g, kg, quintal, tonne; ml and l; whole numbers to 5 digits; converting is
 * {@code M.MEAS.CONVERT}'s and stories with × or ÷ are {@code M.MULDIV.WORD}'s.
 * <ul>
 *   <li>Weight: {@code sensible-weight} (a mango weighs about 250 g, not 250 kg), {@code read-scale} (a scale marked
 *       in kg with equal steps of 100, 200 or 250 g, drawn as a number line), {@code heaviest-mixed} (the heaviest or
 *       lightest of weights in mixed and single units).</li>
 *   <li>Capacity: {@code sensible-capacity}, {@code total-capacity} (bottles and a jug in all, in ml),
 *       {@code capacity-left} (ml left after pouring), {@code holds-more} (the container that holds most or least).</li>
 * </ul>
 */
final class WeightCapacityGenerator extends ChapterGenerator {

    static final String WEIGHT = "M.MEAS.WEIGHT";
    static final String CAPACITY = "M.MEAS.CAPACITY";
    static final int MAX = 99_999;

    /** A thing, about how heavy or how much it holds, and amounts far off. */
    record Sensible(String what, String right, List<String> wrong) {
    }

    static final List<Sensible> WEIGHTS = List.of(
        new Sensible("a mango", "250 g", List.of("250 kg", "2 mg", "25 kg")),
        new Sensible("a school bag", "4 kg", List.of("4 g", "400 kg", "40 mg")),
        new Sensible("a gold ring", "5 g", List.of("5 kg", "500 kg", "50 kg")),
        new Sensible("a pencil", "5 g", List.of("5 kg", "50 kg", "5 tonnes")),
        new Sensible("a grown-up person", "60 kg", List.of("60 g", "6 g", "600 mg")),
        new Sensible("a tablet of medicine", "500 mg", List.of("500 kg", "50 kg", "5 kg")),
        new Sensible("a loaf of bread", "400 g", List.of("400 kg", "40 kg", "4 mg")),
        new Sensible("a watermelon", "3 kg", List.of("3 g", "300 kg", "30 mg")),
        new Sensible("a car", "1 tonne", List.of("1 kg", "10 g", "100 g")),
        new Sensible("a lorry full of sand", "10 tonnes", List.of("10 g", "10 kg", "100 g")),
        new Sensible("a bag of rice for a family", "5 kg", List.of("5 g", "500 kg", "50 mg")),
        new Sensible("a hen's egg", "50 g", List.of("50 kg", "5 kg", "5 tonnes")));

    static final List<Sensible> CAPACITIES = List.of(
        new Sensible("a cup of tea", "150 ml", List.of("150 l", "15 l", "1 ml")),
        new Sensible("a bucket", "15 l", List.of("15 ml", "150 ml", "1,500 l")),
        new Sensible("a spoon", "5 ml", List.of("5 l", "50 l", "500 l")),
        new Sensible("a school water bottle", "1 l", List.of("1 ml", "100 l", "10 ml")),
        new Sensible("a bathtub", "200 l", List.of("200 ml", "20 ml", "2 ml")),
        new Sensible("a car's petrol tank", "40 l", List.of("40 ml", "4 ml", "4,000 l")),
        new Sensible("a carton of milk", "500 ml", List.of("500 l", "50 l", "5 ml")),
        new Sensible("a glass of juice", "200 ml", List.of("200 l", "20 l", "2 ml")),
        new Sensible("a water tank on a roof", "1,000 l", List.of("1,000 ml", "100 ml", "10 ml")),
        new Sensible("a small bottle of ink", "50 ml", List.of("50 l", "500 l", "5 l")));

    static final List<String> CONTAINERS = List.of("jug", "bottle", "bucket", "pot", "can", "flask");

    WeightCapacityGenerator() {
        super("weight-capacity", Map.of(
            WEIGHT, List.of("sensible-weight", "read-scale", "heaviest-mixed"),
            CAPACITY, List.of("sensible-capacity", "total-capacity", "capacity-left", "holds-more")), Map.of(
            "sensible-weight", "choosing a sensible weight",
            "read-scale", "reading a weighing scale",
            "heaviest-mixed", "finding the heaviest or lightest",
            "sensible-capacity", "choosing a sensible capacity",
            "total-capacity", "adding up capacities",
            "capacity-left", "finding how much is left",
            "holds-more", "finding which holds more"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(WEIGHT)) {
            return switch (d) {
                case 1 -> "sensible-weight";
                case 2 -> pick(rng, List.of("sensible-weight", "read-scale"));
                case 3 -> pick(rng, List.of("read-scale", "heaviest-mixed"));
                default -> pick(rng, List.of("sensible-weight", "read-scale", "heaviest-mixed"));
            };
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("sensible-capacity", "total-capacity"));
            case 2 -> pick(rng, List.of("sensible-capacity", "total-capacity", "capacity-left"));
            case 3 -> pick(rng, List.of("total-capacity", "capacity-left", "holds-more"));
            default -> pick(rng, List.of("sensible-capacity", "total-capacity", "capacity-left", "holds-more"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "sensible-weight" -> sensible(atom, "About how heavy is %s?", WEIGHTS,
                "Think of something you have lifted. Grams are for light things, kilograms for heavier ones, tonnes "
                    + "for very heavy ones, and milligrams for tiny amounts.", rng);
            case "sensible-capacity" -> sensible(atom, "About how much does %s hold?", CAPACITIES,
                "A spoon holds a few millilitres and a big bottle holds about a litre.", rng);
            case "read-scale" -> readScale(d, rng);
            case "heaviest-mixed" -> extreme(atom, Units.KG_G, d, rng);
            case "holds-more" -> extreme(atom, Units.L_ML, d, rng);
            case "total-capacity" -> total(d, rng);
            default -> left(d, rng);
        };
    }

    private static Question sensible(String atom, String stem, List<Sensible> list, String hint,
                                     SplittableRandom rng) {
        Sensible s = pick(rng, list);
        Map<String, String> wrong = new LinkedHashMap<>();
        s.wrong().forEach(w -> wrong.put(w, ErrorTags.UNIT_NOT_SENSIBLE));
        return Question.choice(atom, String.format(java.util.Locale.ROOT, stem, s.what()), s.right(), wrong, hint,
            "About " + s.right() + ".");
    }

    private static Question readScale(int d, SplittableRandom rng) {
        int perKg = d <= 2 ? 10 : d == 3 ? 5 : 4;
        int kg = d <= 2 ? between(rng, 1, 2) : between(rng, 2, 20 / perKg);
        int step = 1000 / perKg;
        int at;
        do {
            at = between(rng, 1, kg * perKg - 1);
        } while (at % perKg == 0);
        int grams = at * step;
        Mistakes m = new Mistakes(grams, 1, kg * 1000).add(at * 10, ErrorTags.CONVERSION_FACTOR_WRONG)
            .add(at / perKg * 1000, ErrorTags.PART_LEFT_OUT).add(at * 100, ErrorTags.CONVERSION_FACTOR_WRONG);
        return Question.number("read-scale", "This weighing scale is marked in kilograms, and each kilogram is cut "
                + "into " + perKg + " equal steps. The dot shows how heavy a bag of flour is. How many grams does "
                + "the bag weigh?", grams, m,
            "1 kg = 1,000 g. Find how many grams one small step is, then count the steps from 0.",
            "Each step is 1,000 ÷ " + perKg + " = " + step + " g. The dot is " + at + " steps from 0: " + at + " × "
                + step + " = " + n(grams) + " g.")
            .withDiagram(Diagrams.numberLine(0, kg, perKg, List.of(at), null));
    }

    /** One amount shown as the child sees it, and its size in the small unit. */
    private record Shown(String text, int value) {
    }

    /**
     * The heaviest or lightest weight, or the container that holds most or least. One amount is written mixed with
     * a short small part (1 kg 50 g); another is the same digits misread (1,500 g), so reading the small part in the
     * wrong places picks the wrong one.
     */
    private static Question extreme(String atom, Pair p, int d, SplittableRandom rng) {
        boolean weight = p == Units.KG_G;
        int big = between(rng, 1, d <= 3 ? 5 : 20);
        int part = 10 * between(rng, 1, 9);
        int value = big * p.factor() + part;
        int misread = ConvertGenerator.misplaced(p, big, part);
        List<Shown> shown = new ArrayList<>();
        shown.add(new Shown(Units.mixed(big, p.big(), part, p.small()), value));
        shown.add(new Shown(n(misread) + " " + p.small(), misread));
        int count = d == 1 ? 3 : 4;
        while (shown.size() < count) {
            int v = big * p.factor() + between(rng, 1, p.factor() - 1) + (rng.nextBoolean() ? 0 : p.factor());
            boolean taken = shown.stream().anyMatch(s -> Math.abs(s.value() - v) < 5);
            if (!taken) {
                shown.add(rng.nextBoolean() ? new Shown(p.mixed(v), v) : new Shown(n(v) + " " + p.small(), v));
            }
        }
        boolean most = rng.nextBoolean();
        Shown answer = shown.get(0);
        Shown opposite = shown.get(0);
        for (Shown s : shown) {
            if (most ? s.value() > answer.value() : s.value() < answer.value()) {
                answer = s;
            }
            if (most ? s.value() < opposite.value() : s.value() > opposite.value()) {
                opposite = s;
            }
        }
        // Read as its misread digits, the mixed amount ties the biggest (its misread twin): choosing it is the
        // place-value slip.
        Shown first = shown.get(0);
        Shown twin = shown.get(1);
        boolean misreadWins = most && shown.stream().allMatch(s -> s == first || s == twin || s.value() < misread);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (Shown s : shown) {
            if (s == answer) {
                continue;
            }
            wrong.put(s.text(), s == first && misreadWins ? ErrorTags.SMALL_PART_MISPLACED
                : s == opposite ? ErrorTags.OPPOSITE_COMPARISON : ErrorTags.NOT_COMPARED_ALL);
        }
        List<String> texts = new ArrayList<>(shown.stream().map(Shown::text).toList());
        MulFacts69Generator.shuffle(texts, rng);
        String listed = String.join(", ", texts.subList(0, texts.size() - 1));
        String last = texts.get(texts.size() - 1);
        String stem = weight ? "Which is the " + (most ? "heaviest" : "lightest") + ": " + listed + " or " + last + "?"
            : (count == 3 ? "Three " : "Four ") + pick(rng, CONTAINERS) + "s hold " + listed + " and " + last
                + ". Which amount is the " + (most ? "most" : "least") + "?";
        StringBuilder explain = new StringBuilder("In " + Units.name(p.small()) + ": ");
        List<String> parts = new ArrayList<>();
        shown.forEach(s -> parts.add(s.text() + " = " + n(s.value()) + " " + p.small()));
        explain.append(String.join(", ", parts)).append(". The ").append(weight ? (most ? "heaviest" : "lightest")
            : (most ? "most" : "least")).append(" is ").append(answer.text()).append('.');
        return Question.choice(atom, stem, answer.text(), wrong,
            "Write every amount in " + Units.name(p.small()) + " first. 1 " + p.big() + " = " + n(p.factor()) + " "
                + p.small() + ".", explain.toString());
    }

    private static Question total(int d, SplittableRandom rng) {
        int bottles = d == 1 ? between(rng, 1, 2) : d == 2 ? between(rng, 2, 4) : between(rng, 2, 9);
        int each = pick(rng, List.of(200, 250, 300, 500, 750));
        int jugL = between(rng, 1, d <= 2 ? 5 : 20);
        int jugMl = d <= 2 ? 0 : d == 3 ? 100 * between(rng, 1, 9) : between(rng, 101, 999);
        int jug = jugL * 1000 + jugMl;
        int answer = bottles * each + jug;
        String jugText = Units.mixed(jugL, "l", jugMl, "ml");
        Mistakes m = new Mistakes(answer, 1, MAX).add(bottles * each + jugL * 100 + jugMl,
                ErrorTags.CONVERSION_FACTOR_WRONG)
            .add(jugMl > 0 ? bottles * each + jugL * 1000 : bottles * each, ErrorTags.PART_LEFT_OUT)
            .add(each + jug, ErrorTags.STOPPED_AT_UNIT_RATE);
        String bottleText = bottles == 1 ? "a bottle of " + each + " ml"
            : bottles + " bottles of " + each + " ml each";
        return Question.number("total-capacity", "A juice stall fills " + bottleText + " and a jug of " + jugText
                + ". How many millilitres of juice is that in all?", answer, m,
            "1 l = 1,000 ml. Write the jug in millilitres, then add the bottles.",
            (bottles == 1 ? "" : bottles + " × " + each + " = " + n(bottles * each) + " ml. ") + jugText + " = "
                + n(jug) + " ml. " + n(bottles * each) + " + " + n(jug) + " = " + n(answer) + " ml.");
    }

    private static Question left(int d, SplittableRandom rng) {
        int full;
        int pourL;
        int pourMl;
        if (d <= 2) {
            full = between(rng, 1, 2);
            pourL = 0;
            pourMl = d == 1 ? 50 * between(rng, 1, 19) : between(rng, 101, 999);
        } else {
            full = between(rng, 3, 20);
            pourL = between(rng, 1, full - 1);
            pourMl = d == 3 ? 50 * between(rng, 1, 19) : between(rng, 101, 999);
        }
        int pour = pourL * 1000 + pourMl;
        int answer = full * 1000 - pour;
        Mistakes m = new Mistakes(answer, 1, MAX).add((full - pourL) * 1000 + pourMl, ErrorTags.UNITS_NOT_REGROUPED)
            .add(full * 1000 + pour, ErrorTags.OPPOSITE_OPERATION);
        if (pourL > 0) {
            m.add((full - pourL) * 1000, ErrorTags.PART_LEFT_OUT);
        }
        String pourText = Units.mixed(pourL, "l", pourMl, "ml");
        String container = pick(rng, CONTAINERS);
        return Question.number("capacity-left", "A " + container + " holds " + full + " l of milk. " + pourText
                + " is poured out. How many millilitres of milk are left?", answer, m,
            "1 l = 1,000 ml. Write both amounts in millilitres, then take away.",
            full + " l = " + n(full * 1000) + " ml" + (pourL > 0 ? " and " + pourText + " = " + n(pour) + " ml" : "")
                + ". " + n(full * 1000)
                + " − " + n(pour) + " = " + n(answer) + " ml.");
    }
}
