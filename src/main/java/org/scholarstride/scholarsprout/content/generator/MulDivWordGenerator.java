package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.MULDIV.WORD}, multiplication and division stories, as five Maths Mela 5 chapters use them (docs#60):
 * travel groups that need vehicles (NCERT.MM5.C01 O8), lengths multiplied, shared and priced (C05 O6, O7),
 * multi-step dairy stories (C06 O10), prices per kg and amounts shared (C08 O6, O9, O10), and remainders and
 * division with another step (C09 O7, O8). Scope, the strictest of those cards: whole numbers, answers and amounts to
 * 5 digits, dividends to 4 digits, multipliers and divisors to 20 (to 10 for kg and litres); every division is exact
 * except in {@code vehicles-needed}, where the remainder needs one more vehicle; nothing negative.
 * <ul>
 *   <li>{@code multiply-length}: cloth for 12 stoles of 175 cm; at difficulty 5 a length in m and cm.</li>
 *   <li>{@code divide-length}: a road laid equally over 6 days, a cable cut into equal pieces.</li>
 *   <li>{@code unit-rate}: 5 m cost ₹100, so 20 m cost …, by way of 1 m (the double number line).</li>
 *   <li>{@code price-per-kg}: ₹46 for 1 kg, so 7 kg cost …; at difficulty 4–5 also half a kilogram.</li>
 *   <li>{@code share-equally}: 6 kg shared among 4 families in grams, or glasses filled from a jug.</li>
 *   <li>{@code vehicles-needed}: 342 students in buses of 41 need 9 buses; for C01 alone (docs#102) the vehicles are
 *       filled exactly.</li>
 *   <li>{@code multi-step}: multiply then take away or add, or divide then multiply.</li>
 * </ul>
 */
final class MulDivWordGenerator extends ChapterGenerator {

    static final String SKILL = "M.MULDIV.WORD";
    static final List<String> ATOMS = List.of("multiply-length", "divide-length", "unit-rate", "price-per-kg",
        "share-equally", "vehicles-needed", "multi-step");
    static final int MAX = 99_999;
    private static final String TRAVEL = "NCERT.MM5.C01";
    private static final String LENGTH = "NCERT.MM5.C05";
    private static final String DAIRY = "NCERT.MM5.C06";
    private static final String WEIGHT = "NCERT.MM5.C08";
    private static final String DIVISION = "NCERT.MM5.C09";

    /** Something to buy by length or weight, its unit, and the most of it a story buys. */
    private record Goods(String what, String unit, int most) {
    }

    private static final List<Goods> GOODS = List.of(new Goods("cloth", "m", 20), new Goods("rope", "m", 20),
        new Goods("ribbon", "m", 20), new Goods("rice", "kg", 10), new Goods("sugar", "kg", 10),
        new Goods("flour", "kg", 10), new Goods("dal", "kg", 10));

    /** Groups and the vehicles that carry them. */
    private record Trip(String people, String vehicle, String verb) {
    }

    private static final List<Trip> TRIPS = List.of(new Trip("students", "bus", "seats"),
        new Trip("tourists", "boat", "carries"), new Trip("players", "jeep", "carries"),
        new Trip("visitors", "cable car", "carries"), new Trip("pilgrims", "train coach", "seats"));

    MulDivWordGenerator() {
        super("muldiv-word", Map.of(SKILL, ATOMS), Map.of(
            "multiply-length", "multiplying lengths",
            "divide-length", "sharing a length equally",
            "unit-rate", "finding the cost of one, then many",
            "price-per-kg", "cost from the price of 1 kg",
            "share-equally", "sharing amounts equally",
            "vehicles-needed", "how many vehicles are needed",
            "multi-step", "stories with two steps"));
    }

    /** What each of the five chapters asks (docs#102); see {@link #question} for the atoms two of them share. */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of(TRAVEL, List.of("vehicles-needed"),
            LENGTH, List.of("multiply-length", "divide-length", "unit-rate"),
            DAIRY, List.of("multi-step"),
            WEIGHT, List.of("unit-rate", "price-per-kg", "share-equally", "multi-step"),
            DIVISION, List.of("vehicles-needed", "multi-step"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> pick(rng, List.of("multiply-length", "price-per-kg"));
            case 2 -> pick(rng, List.of("multiply-length", "divide-length", "price-per-kg", "unit-rate"));
            case 3 -> pick(rng, List.of("divide-length", "unit-rate", "share-equally", "vehicles-needed"));
            case 4 -> pick(rng, List.of("multiply-length", "unit-rate", "share-equally", "vehicles-needed",
                "multi-step"));
            default -> pick(rng, List.of("price-per-kg", "share-equally", "vehicles-needed", "multi-step"));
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
            case "multiply-length" -> multiplyLength(d, rng);
            case "divide-length" -> divideLength(d, rng);
            case "unit-rate" -> unitRate(d, limits, rng);
            case "price-per-kg" -> pricePerKg(d, rng);
            case "share-equally" -> share(d, rng);
            case "vehicles-needed" -> exactVehicles(limits, rng) ? vehiclesFilled(d, rng) : vehicles(d, limits, rng);
            default -> multiStep(d, limits, rng);
        };
    }

    private static int times(int d, SplittableRandom rng) {
        return between(rng, 2, d == 1 ? 5 : d == 2 ? 10 : 20);
    }

    private static Question multiplyLength(int d, SplittableRandom rng) {
        int count = times(d, rng);
        if (d == 5) {
            int metres = between(rng, 1, 4);
            int cm = between(rng, 10, 95);
            int each = metres * 100 + cm;
            int answer = each * count;
            Mistakes m = new Mistakes(answer, 1, MAX).add(metres * 100 * count, ErrorTags.PART_LEFT_OUT)
                .add(each + count, ErrorTags.ADD_NOT_MULTIPLY).add(answer - each, ErrorTags.OFF_BY_ONE_GROUP)
                .add((metres * 10 + cm) * count, ErrorTags.CONVERSION_FACTOR_WRONG);
            return Question.number("multiply-length", "A tailor needs " + metres + " m " + cm + " cm of cloth for "
                    + "each shirt. How many centimetres of cloth are needed for " + count + " shirts?", answer, m,
                "Write the cloth for one shirt in centimetres first: 1 m = 100 cm.",
                metres + " m " + cm + " cm = " + each + " cm, and " + each + " × " + count + " = " + n(answer)
                    + " cm.");
        }
        int each = d == 1 ? between(rng, 11, 49) : between(rng, 12, d == 2 ? 250 : 999);
        int answer = each * count;
        Mistakes m = new Mistakes(answer, 1, MAX).add(each + count, ErrorTags.ADD_NOT_MULTIPLY)
            .add(answer - each, ErrorTags.OFF_BY_ONE_GROUP).add(answer + each, ErrorTags.OFF_BY_ONE_GROUP);
        String stem = rng.nextBoolean()
            ? "A weaver needs " + each + " cm of silk for each stole. How many centimetres of silk are needed for "
                + count + " stoles?"
            : "An electrician cuts " + count + " pieces of cable, each " + each + " m long. How many metres of cable "
                + "is that in all?";
        return Question.number("multiply-length", stem, answer, m,
            "The same length is needed again and again, so multiply.",
            each + " × " + count + " = " + n(answer) + ".");
    }

    private static Question divideLength(int d, SplittableRandom rng) {
        int parts = d <= 2 ? between(rng, 2, 10) : between(rng, 2, 20);
        int each;
        do {
            each = d <= 2 ? between(rng, 11, 99) : between(rng, 25, 999);
        } while (each * parts > 9999);
        int total = each * parts;
        Mistakes m = new Mistakes(each, 1, MAX).add(total - parts, ErrorTags.SUBTRACTED_NOT_SHARED)
            .add(each * 10, ErrorTags.PLACE_VALUE_SHIFTED);
        if (each % 10 == 0) {
            m.add(each / 10, ErrorTags.PLACE_VALUE_SHIFTED);
        }
        String stem = rng.nextBoolean()
            ? "A road " + n(total) + " m long is laid in " + parts + " days, the same length each day. How many "
                + "metres are laid each day?"
            : "A ribbon " + n(total) + " cm long is cut into " + parts + " equal pieces. How long is each piece, in "
                + "centimetres?";
        return Question.number("divide-length", stem, each, m, "Share the whole length equally: divide.",
            n(total) + " ÷ " + parts + " = " + each + ", because " + each + " × " + parts + " = " + n(total) + ".");
    }

    private static Question unitRate(int d, ChapterLimits limits, SplittableRandom rng) {
        Goods g = pick(rng, GOODS.stream().filter(x -> limits.allow(x.unit().equals("m") ? LENGTH : WEIGHT)).toList());
        int rate = between(rng, 5, d <= 2 ? 20 : 90);
        int have;
        int want;
        do {
            have = between(rng, 2, Math.min(g.most(), 10));
            want = between(rng, 2, g.most());
        } while (want == have || (d <= 2 && want % have != 0 && have % want != 0));
        int cost = have * rate;
        int answer = want * rate;
        Mistakes m = new Mistakes(answer, 1, MAX).add(cost + want - have, ErrorTags.RATE_ADDED)
            .add(rate, ErrorTags.STOPPED_AT_UNIT_RATE).add(answer + rate, ErrorTags.OFF_BY_ONE_GROUP)
            .add(answer - rate, ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("unit-rate", have + " " + g.unit() + " of " + g.what() + " cost ₹" + n(cost)
                + ". How many rupees do " + want + " " + g.unit() + " cost?", answer, m,
            "Find the cost of 1 " + g.unit() + " first, then of the amount asked.",
            "₹" + n(cost) + " ÷ " + have + " = ₹" + rate + " for 1 " + g.unit() + ", and " + want + " × " + rate
                + " = ₹" + n(answer) + ".");
    }

    private static Question pricePerKg(int d, SplittableRandom rng) {
        Goods g = pick(rng, GOODS.stream().filter(x -> x.unit().equals("kg")).toList());
        int price = d == 1 ? between(rng, 10, 50) : between(rng, 20, 180);
        int kg = between(rng, 2, d == 1 ? 5 : 10);
        if (d >= 4 && rng.nextBoolean()) {
            price += price % 2;
            int answer = price * kg + price / 2;
            Mistakes m = new Mistakes(answer, 1, MAX).add(price * kg, ErrorTags.PART_LEFT_OUT)
                .add(price * (kg + 1), ErrorTags.OFF_BY_ONE_GROUP).add(price + kg, ErrorTags.ADD_NOT_MULTIPLY);
            return Question.number("price-per-kg", g.what().substring(0, 1).toUpperCase() + g.what().substring(1)
                    + " costs ₹" + price + " for 1 kg. How many rupees do " + kg + " kg 500 g cost?", answer, m,
                "500 g is half a kilogram, so it costs half the price of 1 kg.",
                price + " × " + kg + " = " + n(price * kg) + ", and half of " + price + " is " + price / 2 + ". "
                    + n(price * kg) + " + " + price / 2 + " = ₹" + n(answer) + ".");
        }
        int answer = price * kg;
        Mistakes m = new Mistakes(answer, 1, MAX).add(price + kg, ErrorTags.ADD_NOT_MULTIPLY)
            .add(answer - price, ErrorTags.OFF_BY_ONE_GROUP).add(answer + price, ErrorTags.OFF_BY_ONE_GROUP);
        return Question.number("price-per-kg", g.what().substring(0, 1).toUpperCase() + g.what().substring(1)
                + " costs ₹" + price + " for 1 kg. How many rupees do " + kg + " kg cost?", answer, m,
            "Every kilogram costs the same, so multiply.",
            price + " × " + kg + " = ₹" + n(answer) + ".");
    }

    private static Question share(int d, SplittableRandom rng) {
        if (rng.nextBoolean()) {
            int glass = pick(rng, List.of(100, 125, 200, 250, 500));
            int litres = between(rng, 1, d <= 3 ? 3 : 10);
            int answer = litres * 1000 / glass;
            Mistakes m = new Mistakes(answer, 1, MAX).add(litres * 1000 - glass, ErrorTags.SUBTRACTED_NOT_SHARED);
            if (litres * 100 % glass == 0) {
                m.add(litres * 100 / glass, ErrorTags.CONVERSION_FACTOR_WRONG);
            }
            return Question.number("share-equally", "A juice stall has " + litres + " l of juice. Each glass holds "
                    + glass + " ml. How many glasses can it fill?", answer, m,
                "1 l = 1,000 ml. Write the juice in millilitres, then see how many glasses fit.",
                litres + " l = " + n(litres * 1000) + " ml, and " + n(litres * 1000) + " ÷ " + glass + " = " + answer
                    + " glasses.");
        }
        boolean kg = rng.nextBoolean();
        int people;
        int amount;
        do {
            people = between(rng, 2, 10);
            amount = between(rng, 2, d <= 3 ? 10 : 20);
        } while (amount * 1000 % people != 0 || amount == people);
        int answer = amount * 1000 / people;
        Mistakes m = new Mistakes(answer, 1, MAX).add(amount * 1000 - people, ErrorTags.SUBTRACTED_NOT_SHARED);
        if (amount * 100 % people == 0) {
            m.add(amount * 100 / people, ErrorTags.CONVERSION_FACTOR_WRONG);
        }
        String stem = kg
            ? amount + " kg of rice is shared equally among " + people + " families. How many grams does each family "
                + "get?"
            : amount + " l of oil is poured equally into " + people + " bottles. How many millilitres go into each "
                + "bottle?";
        String unit = kg ? "g" : "ml";
        return Question.number("share-equally", stem, answer, m,
            (kg ? "1 kg = 1,000 g." : "1 l = 1,000 ml.") + " Change to the smaller unit first, then share.",
            amount + (kg ? " kg = " : " l = ") + n(amount * 1000) + " " + unit + ", and " + n(amount * 1000) + " ÷ "
                + people + " = " + n(answer) + " " + unit + ".");
    }

    /** C01's vehicles are filled exactly; C09's leave some people over. Without limits it is always C09's kind. */
    private static boolean exactVehicles(ChapterLimits limits, SplittableRandom rng) {
        return !limits.none() && limits.allow(TRAVEL) && (!limits.allow(DIVISION) || rng.nextBoolean());
    }

    /** C01 O8 (docs#102): groups that fill 2 to 9 vehicles exactly, with the card's friendly sizes. */
    private static Question vehiclesFilled(int d, SplittableRandom rng) {
        int size = pick(rng, switch (d) {
            case 1 -> List.of(2, 3, 4);
            case 2 -> List.of(3, 4, 6, 10);
            case 3 -> List.of(6, 10, 20);
            default -> List.of(20, 25, 180);
        });
        Trip t = size == 180 ? new Trip("travellers", "plane", "carries") : size >= 20
            ? new Trip("students", "bus", "carries") : new Trip("tourists", size <= 4 ? "auto" : "boat", "carries");
        int answer = between(rng, 2, 9);
        int people = size * answer;
        Mistakes m = new Mistakes(answer, 1, MAX).add(people - size, ErrorTags.SUBTRACTED_NOT_SHARED)
            .add(answer + 1, ErrorTags.OFF_BY_ONE_GROUP).add(answer - 1, ErrorTags.OFF_BY_ONE_GROUP);
        String vehicles = t.vehicle() + (t.vehicle().endsWith("s") ? "es" : "s");
        return Question.number("vehicles-needed", n(people) + " " + t.people() + " go on a trip. Each " + t.vehicle()
                + " " + t.verb() + " " + size + " " + t.people() + ", and every " + t.vehicle() + " is full. How many "
                + vehicles + " are needed?", answer, m,
            "Count up in " + size + "s until you reach " + n(people) + ".",
            answer + " × " + size + " = " + n(people) + ", so " + answer + " " + vehicles + " are needed.");
    }

    private static Question vehicles(int d, ChapterLimits limits, SplittableRandom rng) {
        Trip t = pick(rng, TRIPS);
        // C09 divides by 180 only when nothing is left over, so within its limits a vehicle never has 180 seats.
        int size = d <= 2 ? pick(rng, List.of(4, 5, 6, 10, 20, 25))
            : limits.none() ? pick(rng, List.of(between(rng, 12, 60), 180)) : between(rng, 12, 60);
        int people;
        do {
            people = between(rng, size + 1, d == 1 ? 99 : d == 2 ? 999 : 9999);
        } while (people % size == 0 || people / size > 99);
        int answer = people / size + 1;
        Mistakes m = new Mistakes(answer, 1, MAX).add(people / size, ErrorTags.REMAINDER_IGNORED);
        String vehicles = t.vehicle().endsWith("s") || t.vehicle().endsWith("ch") ? t.vehicle() + "es"
            : t.vehicle() + "s";
        return Question.number("vehicles-needed", n(people) + " " + t.people() + " go on a trip. Each " + t.vehicle()
                + " " + t.verb() + " " + size + " " + t.people() + ". How many " + vehicles + " are needed so that "
                + "everyone can go?", answer, m,
            "Divide, then think about the " + t.people() + " left over: they need a " + t.vehicle() + " too.",
            n(people) + " ÷ " + size + " = " + people / size + " remainder " + people % size + ". The " + people % size
                + " left over need one more " + t.vehicle() + ", so " + answer + " " + vehicles + ".");
    }

    private enum Steps { MILK_LEFT, PENS_BOUGHT, SACKS_SHARED }

    /** C06 multiplies, then adds or takes away, and never divides; C08 has the milk story; C09's divides first. */
    private static List<Steps> steps(ChapterLimits limits) {
        return List.of(Steps.values()).stream().filter(s -> switch (s) {
            case MILK_LEFT -> limits.allow(DAIRY, WEIGHT);
            case PENS_BOUGHT -> limits.allow(DAIRY);
            case SACKS_SHARED -> limits.allow(DIVISION);
        }).toList();
    }

    private static Question multiStep(int d, ChapterLimits limits, SplittableRandom rng) {
        switch (pick(rng, steps(limits))) {
            case MILK_LEFT -> {
                // C08 multiplies by 25 at most.
                int cows = between(rng, 6, !limits.allow(DAIRY) ? 25 : d == 5 ? 60 : 30);
                int litres = between(rng, 6, 15);
                int made = cows * litres;
                int sold = between(rng, made / 4, made - 10);
                int answer = made - sold;
                Mistakes m = new Mistakes(answer, 1, MAX).add(made, ErrorTags.MISSED_AN_ITEM)
                    .add(made + sold, ErrorTags.OPPOSITE_OPERATION);
                return Question.number("multi-step", "A dairy farm has " + cows + " cows. Each cow gives " + litres
                        + " l of milk a day. The farm sells " + n(sold) + " l of it. How many litres are left?",
                    answer, m, "First find all the milk in a day, then take away what is sold.",
                    cows + " × " + litres + " = " + n(made) + " l, and " + n(made) + " − " + n(sold) + " = " + n(answer)
                        + " l.");
            }
            case PENS_BOUGHT -> {
                int boxes = between(rng, 5, d == 5 ? 40 : 20);
                int each = between(rng, 12, 48);
                int had = between(rng, 10, 99);
                int answer = boxes * each + had;
                Mistakes m = new Mistakes(answer, 1, MAX).add(boxes * each, ErrorTags.MISSED_AN_ITEM)
                    .add(boxes + each + had, ErrorTags.ADD_NOT_MULTIPLY);
                return Question.number("multi-step", "A shop has " + had + " pens. It buys " + boxes + " boxes with "
                        + each + " pens in each box. How many pens does it have now?", answer, m,
                    "First find the pens in all the boxes, then add the pens the shop had.",
                    boxes + " × " + each + " = " + n(boxes * each) + ", and " + n(boxes * each) + " + " + had + " = "
                        + n(answer) + " pens.");
            }
            default -> { // SACKS_SHARED
                int sacks = between(rng, 3, d == 5 ? 20 : 10);
                int each;
                do {
                    each = between(rng, 12, 400);
                } while (each * sacks > 9999);
                int some = between(rng, 2, sacks - 1);
                int answer = each * some;
                Mistakes m = new Mistakes(answer, 1, MAX).add(each, ErrorTags.STOPPED_AT_UNIT_RATE)
                    .add(each * sacks, ErrorTags.MISSED_AN_ITEM);
                return Question.number("multi-step", n(each * sacks) + " coconuts are packed equally into " + sacks
                        + " sacks. How many coconuts are in " + some + " sacks?", answer, m,
                    "First find how many coconuts are in one sack.",
                    n(each * sacks) + " ÷ " + sacks + " = " + each + " in each sack, and " + each + " × " + some + " = "
                        + n(answer) + ".");
            }
        }
    }
}
