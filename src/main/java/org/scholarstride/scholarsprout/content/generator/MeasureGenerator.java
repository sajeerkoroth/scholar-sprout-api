package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.Tilt;

/**
 * Measuring with non-standard units (chapter NCERT.JM2.C07). Scope from the card: counts up to about 20 (kept to 20
 * here); non-standard units only (steps, handspans, blocks, glasses, cups, spoons), never cm, m, kg, g, l or ml.
 * Weights are compared on a balance or by clues about coloured bags, so no question rests on knowing what really
 * weighs more. Skills and atoms:
 * <ul>
 *   <li>{@code M.MEAS.COMPARE}: {@code longest-path}, {@code heavier-balance} (with a balance),
 *       {@code heaviest-of-three}. Difficulty: 1 the longest path or the heavier bag on a tilted balance; 2 adds a
 *       level balance and lighter or shortest; 3 adds ordering three bags; 4 and 5 four paths.</li>
 *   <li>{@code M.MEAS.NONSTD}: {@code taller-by} (with block stacks), {@code join-lengths}, {@code longer-by},
 *       {@code bigger-unit}. Difficulty: 1 taller-by and joining; 2 adds longer-by; from 3 all, including why a
 *       bigger hand counts fewer handspans.</li>
 *   <li>{@code M.MEAS.CAPNONSTD}: {@code holds-more}, {@code holds-most}, {@code holds-more-by},
 *       {@code bigger-cup}. Difficulty: 1 holds-more; 2 adds bigger-cup; from 3 all.</li>
 * </ul>
 */
final class MeasureGenerator extends ChapterGenerator {

    static final String COMPARE = "M.MEAS.COMPARE";
    static final String NONSTD = "M.MEAS.NONSTD";
    static final String CAPACITY = "M.MEAS.CAPNONSTD";
    static final int LIMIT = 20;

    private static final List<String> COLOURS = List.of("red", "blue", "green", "yellow");
    private static final List<String> ANIMALS = List.of("giraffe", "elephant", "horse", "camel", "dog", "cat",
        "rabbit", "duck");
    private static final List<String> LONG_THINGS = List.of("bed", "table", "door", "rug", "bench", "window");
    private static final List<String> SHORT_THINGS = List.of("mat", "desk", "stool", "chair", "box", "shelf");
    private static final List<String> RIBBONS = List.of("ribbon", "rope", "stick", "scarf");
    private static final List<String> CONTAINERS = List.of("bucket", "pot", "jug", "bottle", "pan", "flask");
    private static final List<String> CHILDREN = List.of("A girl", "A boy");
    private static final List<String> GROWN_UPS = List.of("mother", "father", "big brother", "grandmother");

    MeasureGenerator() {
        super("measure-nonstd", Map.of(
            COMPARE, List.of("longest-path", "heavier-balance", "heaviest-of-three"),
            NONSTD, List.of("taller-by", "join-lengths", "longer-by", "bigger-unit"),
            CAPACITY, List.of("holds-more", "holds-most", "holds-more-by", "bigger-cup")), Map.ofEntries(
            Map.entry("longest-path", "longest and shortest paths"), Map.entry("heavier-balance", "reading a balance"),
            Map.entry("heaviest-of-three", "heaviest and lightest"),
            Map.entry("taller-by", "comparing heights in blocks"), Map.entry("join-lengths", "joining lengths"),
            Map.entry("longer-by", "how much longer"), Map.entry("bigger-unit", "bigger units give smaller counts"),
            Map.entry("holds-more", "which holds more"), Map.entry("holds-most", "which holds the most"),
            Map.entry("holds-more-by", "how much more it holds"),
            Map.entry("bigger-cup", "bigger cups give smaller counts")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case COMPARE -> d <= 2 ? pick(rng, List.of("longest-path", "heavier-balance")) : pick(rng, atoms(COMPARE));
            case NONSTD -> switch (d) {
                case 1 -> pick(rng, List.of("taller-by", "join-lengths"));
                case 2 -> pick(rng, List.of("taller-by", "join-lengths", "longer-by"));
                default -> pick(rng, atoms(NONSTD));
            };
            default -> switch (d) {
                case 1 -> "holds-more";
                case 2 -> pick(rng, List.of("holds-more", "bigger-cup"));
                default -> pick(rng, atoms(CAPACITY));
            };
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "longest-path" -> longestPath(d, rng);
            case "heavier-balance" -> balance(d, rng);
            case "heaviest-of-three" -> heaviest(d, rng);
            case "taller-by" -> tallerBy(rng);
            case "join-lengths" -> join(d, rng);
            case "longer-by" -> longerBy(rng);
            case "bigger-unit" -> biggerUnit(rng);
            case "holds-more" -> holdsMore(d, rng);
            case "holds-most" -> holdsMost(rng);
            case "holds-more-by" -> holdsMoreBy(rng);
            default -> biggerCup(rng);
        };
    }

    /** {@code count} different numbers from 3 to 20, at least {@code gap} apart. */
    private static List<Integer> distinct(SplittableRandom rng, int count, int gap) {
        List<Integer> values;
        boolean ok;
        do {
            values = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                values.add(between(rng, 3, LIMIT));
            }
            ok = true;
            for (int i = 0; i < count; i++) {
                for (int j = i + 1; j < count; j++) {
                    ok &= Math.abs(values.get(i) - values.get(j)) >= gap;
                }
            }
        } while (!ok);
        return values;
    }

    /** The answer is the largest (or smallest); the other end is the opposite mistake, the rest were not compared. */
    private static Map<String, String> extremes(List<String> names, List<Integer> values, boolean most, int[] pickOut) {
        int best = 0;
        int worst = 0;
        for (int i = 1; i < values.size(); i++) {
            if (most ? values.get(i) > values.get(best) : values.get(i) < values.get(best)) {
                best = i;
            }
            if (most ? values.get(i) < values.get(worst) : values.get(i) > values.get(worst)) {
                worst = i;
            }
        }
        pickOut[0] = best;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(names.get(worst), ErrorTags.OPPOSITE_COMPARISON);
        for (int i = 0; i < names.size(); i++) {
            if (i != best && i != worst) {
                wrong.put(names.get(i), ErrorTags.NOT_COMPARED_ALL);
            }
        }
        return wrong;
    }

    private static String list(List<String> parts) {
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    // M.MEAS.COMPARE

    private static Question longestPath(int d, SplittableRandom rng) {
        int count = d >= 4 ? 4 : 3;
        boolean longest = d == 1 || rng.nextBoolean();
        List<String> colours = new ArrayList<>(COLOURS);
        MulFacts69Generator.shuffle(colours, rng);
        colours = colours.subList(0, count);
        List<Integer> steps = distinct(rng, count, d == 1 ? 3 : 1);
        List<String> names = colours.stream().map(c -> "the " + c + " path").toList();
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            parts.add("the " + colours.get(i) + " path is " + steps.get(i) + " steps");
        }
        int[] best = new int[1];
        Map<String, String> wrong = extremes(names, steps, longest, best);
        String sentence = list(parts);
        return Question.choice("longest-path", (count == 3 ? "Three" : "Four") + " paths go from the well to the "
                + "school. " + Character.toUpperCase(sentence.charAt(0)) + sentence.substring(1) + ". Which path is the "
                + (longest ? "longest" : "shortest") + "?", names.get(best[0]), wrong,
            "Compare the number of steps on every path.",
            Character.toUpperCase(names.get(best[0]).charAt(0)) + names.get(best[0]).substring(1) + " has the "
                + (longest ? "most" : "fewest") + " steps, " + steps.get(best[0]) + ", so it is the "
                + (longest ? "longest" : "shortest") + ".");
    }

    private static Question balance(int d, SplittableRandom rng) {
        List<String> colours = new ArrayList<>(COLOURS);
        MulFacts69Generator.shuffle(colours, rng);
        String left = colours.get(0) + " bag";
        String right = colours.get(1) + " bag";
        Tilt tilt = d == 1 ? pick(rng, List.of(Tilt.LEFT_DOWN, Tilt.RIGHT_DOWN)) : pick(rng, List.of(Tilt.values()));
        boolean heavier = d == 1 || rng.nextBoolean();
        String same = "they weigh the same";
        String answer = switch (tilt) {
            case LEVEL -> same;
            case LEFT_DOWN -> "the " + (heavier ? left : right);
            case RIGHT_DOWN -> "the " + (heavier ? right : left);
        };
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("the " + left, ErrorTags.BALANCE_MISREAD);
        wrong.put("the " + right, ErrorTags.BALANCE_MISREAD);
        wrong.put(same, ErrorTags.BALANCE_MISREAD);
        String explanation = tilt == Tilt.LEVEL ? "The balance is level, so the bags weigh the same."
            : "The side that goes down is heavier: the " + (tilt == Tilt.LEFT_DOWN ? left : right) + " is heavier and "
                + "the " + (tilt == Tilt.LEFT_DOWN ? right : left) + " is lighter.";
        Question q = Question.choice("heavier-balance", "A " + left + " and a " + right + " are on a balance. Which "
                + "bag is " + (heavier ? "heavier" : "lighter") + "?", answer, wrong,
            "Look at which side of the balance goes down.", explanation);
        return q.withDiagram(Diagrams.balance(left, right, tilt));
    }

    private static Question heaviest(int d, SplittableRandom rng) {
        List<String> order = new ArrayList<>(COLOURS);
        MulFacts69Generator.shuffle(order, rng);
        order = order.subList(0, 3); // heaviest first
        boolean heaviest = rng.nextBoolean();
        boolean lighterClues = d >= 4 && rng.nextBoolean();
        String clue1 = lighterClues ? "The " + order.get(1) + " bag is lighter than the " + order.get(0) + " bag."
            : "The " + order.get(0) + " bag is heavier than the " + order.get(1) + " bag.";
        String clue2 = lighterClues ? "The " + order.get(2) + " bag is lighter than the " + order.get(1) + " bag."
            : "The " + order.get(1) + " bag is heavier than the " + order.get(2) + " bag.";
        String stem = (rng.nextBoolean() ? clue1 + " " + clue2 : clue2 + " " + clue1) + " Which bag is the "
            + (heaviest ? "heaviest" : "lightest") + "?";
        String answer = "the " + order.get(heaviest ? 0 : 2) + " bag";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("the " + order.get(heaviest ? 2 : 0) + " bag", ErrorTags.OPPOSITE_COMPARISON);
        wrong.put("the " + order.get(1) + " bag", ErrorTags.NOT_COMPARED_ALL);
        return Question.choice("heaviest-of-three", stem, answer, wrong,
            "Put the bags in order from heaviest to lightest.",
            "From heaviest to lightest: the " + order.get(0) + ", " + order.get(1) + " and " + order.get(2) + " bags.");
    }

    // M.MEAS.NONSTD

    private static Question tallerBy(SplittableRandom rng) {
        List<String> animals = new ArrayList<>(ANIMALS);
        MulFacts69Generator.shuffle(animals, rng);
        int tall;
        int small;
        int answer;
        do {
            tall = between(rng, 3, 10);
            small = between(rng, 1, tall - 1);
            answer = tall - small;
            // The answer must not be a number the picture's description says aloud (a height, or "2 stacks").
        } while (answer == small || answer == 2);
        String a = animals.get(0);
        String b = animals.get(1);
        boolean tallFirst = rng.nextBoolean();
        Mistakes m = new Mistakes(answer, 0, LIMIT).add(tall + small, ErrorTags.OPPOSITE_OPERATION)
            .add(tall, ErrorTags.WHOLE_NOT_DIFFERENCE).add(small, ErrorTags.WHOLE_NOT_DIFFERENCE);
        Question q = Question.number("taller-by", "The toy " + a + " and the toy " + b + " stand next to towers of "
                + "blocks as tall as they are. How many blocks taller is the " + a + " than the " + b + "?", answer, m,
            "Count the blocks in each tower, then find the difference.",
            "The " + a + " is " + tall + " blocks tall and the " + b + " is " + small + ": " + tall + " − " + small
                + " = " + answer + " blocks taller.");
        return q.withDiagram(Diagrams.blockStack(tallFirst ? List.of(tall, small) : List.of(small, tall),
            tallFirst ? List.of(a, b) : List.of(b, a)));
    }

    private static Question join(int d, SplittableRandom rng) {
        String thing = pick(rng, RIBBONS);
        int a;
        int b;
        do {
            a = between(rng, 2, d == 1 ? 9 : 15);
            b = between(rng, 2, d == 1 ? 9 : 15);
        } while (a + b > (d == 1 ? 10 : LIMIT));
        Mistakes m = new Mistakes(a + b, 0, LIMIT).add(Math.abs(a - b), ErrorTags.OPPOSITE_OPERATION)
            .add(a, ErrorTags.MISSED_AN_ITEM).add(b, ErrorTags.MISSED_AN_ITEM);
        return Question.number("join-lengths", "One " + thing + " is " + a + " handspans long. Another " + thing
                + " is " + b + " handspans long. Laid end to end, how many handspans long are they?", a + b, m,
            "Put the two lengths together and add them.",
            a + " + " + b + " = " + (a + b) + " handspans.");
    }

    private static Question longerBy(SplittableRandom rng) {
        String big = pick(rng, LONG_THINGS);
        String small = pick(rng, SHORT_THINGS);
        int a = between(rng, 6, LIMIT);
        int b = between(rng, 2, a - 1);
        int answer = a - b;
        Mistakes m = new Mistakes(answer, 0, LIMIT).add(a + b, ErrorTags.OPPOSITE_OPERATION)
            .add(a, ErrorTags.WHOLE_NOT_DIFFERENCE).add(b, ErrorTags.WHOLE_NOT_DIFFERENCE);
        return Question.number("longer-by", "The " + big + " is " + a + " handspans long and the " + small + " is " + b
                + " handspans long. How many handspans longer is the " + big + "?", answer, m,
            "Take the shorter length away from the longer one.",
            a + " − " + b + " = " + answer + " handspans longer.");
    }

    private static Question biggerUnit(SplittableRandom rng) {
        String child = pick(rng, CHILDREN);
        String pronoun = child.equals("A girl") ? "her" : "his";
        String grownUp = pronoun + " " + pick(rng, GROWN_UPS);
        boolean feet = rng.nextBoolean();
        String part = feet ? "foot" : "hand";
        String unit = feet ? "footsteps" : "handspans";
        String what = feet ? "the same room" : "the same table";
        boolean askMore = rng.nextBoolean();
        String childName = "the " + child.substring(2);
        // The grown-up's hand or foot is bigger, so the grown-up counts fewer and the child counts more.
        String answer = askMore ? childName : grownUp;
        String same = "they count the same";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(childName, ErrorTags.UNIT_SIZE_IGNORED);
        wrong.put(grownUp, ErrorTags.UNIT_SIZE_IGNORED);
        wrong.put(same, ErrorTags.UNIT_SIZE_IGNORED);
        String stem = child + " and " + grownUp + " measure " + what + " in " + unit + ". " + capital(pronoun) + " "
            + grownUp.substring(pronoun.length() + 1) + "'s " + part + " is bigger. Who counts " + (askMore ? "more"
            : "fewer") + " " + unit + "?";
        return Question.choice("bigger-unit", stem, answer, wrong,
            "Think about how much of the length each " + part + " covers at a time.",
            "A bigger " + part + " covers more each time, so " + grownUp + " counts fewer " + unit + " and "
                + childName + " counts more.");
    }

    private static String capital(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // M.MEAS.CAPNONSTD

    private static Question holdsMore(int d, SplittableRandom rng) {
        List<String> things = new ArrayList<>(CONTAINERS);
        MulFacts69Generator.shuffle(things, rng);
        String a = things.get(0);
        String b = things.get(1);
        int x = between(rng, 3, LIMIT);
        int y;
        boolean equal = d >= 2 && rng.nextInt(4) == 0;
        if (equal) {
            y = x;
        } else {
            do {
                y = between(rng, 3, LIMIT);
            } while (Math.abs(x - y) < (d == 1 ? 3 : 1));
        }
        boolean more = d == 1 || rng.nextBoolean();
        String same = "they hold the same";
        String answer = equal ? same : (x > y) == more ? "the " + a : "the " + b;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put("the " + a, equal ? ErrorTags.NOT_COMPARED_ALL : ErrorTags.OPPOSITE_COMPARISON);
        wrong.put("the " + b, equal ? ErrorTags.NOT_COMPARED_ALL : ErrorTags.OPPOSITE_COMPARISON);
        wrong.put(same, ErrorTags.NOT_COMPARED_ALL);
        return Question.choice("holds-more", "A " + a + " fills " + x + " glasses with water. A " + b + " fills " + y
                + " glasses. Which holds " + (more ? "more" : "less") + "?", answer, wrong,
            "Compare how many glasses each one fills.",
            equal ? "Both fill " + x + " glasses, so they hold the same."
                : "The " + (x > y ? a : b) + " fills more glasses, so it holds more and the " + (x > y ? b : a)
                    + " holds less.");
    }

    private static Question holdsMost(SplittableRandom rng) {
        List<String> things = new ArrayList<>(CONTAINERS);
        MulFacts69Generator.shuffle(things, rng);
        things = things.subList(0, 3);
        List<Integer> glasses = distinct(rng, 3, 1);
        boolean most = rng.nextBoolean();
        List<String> names = things.stream().map(t -> "the " + t).toList();
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            parts.add("a " + things.get(i) + " fills " + glasses.get(i) + " cups");
        }
        int[] best = new int[1];
        Map<String, String> wrong = extremes(names, glasses, most, best);
        String sentence = list(parts);
        return Question.choice("holds-most", capital(sentence) + ". Which holds the " + (most ? "most" : "least")
                + "?", names.get(best[0]), wrong, "Compare the number of cups for all three.",
            capital(names.get(best[0])) + " fills " + glasses.get(best[0]) + " cups, the " + (most ? "most"
                : "fewest") + ".");
    }

    private static Question holdsMoreBy(SplittableRandom rng) {
        List<String> things = new ArrayList<>(CONTAINERS);
        MulFacts69Generator.shuffle(things, rng);
        int a = between(rng, 6, LIMIT);
        int b = between(rng, 2, a - 1);
        int answer = a - b;
        Mistakes m = new Mistakes(answer, 0, LIMIT).add(a + b, ErrorTags.OPPOSITE_OPERATION)
            .add(a, ErrorTags.WHOLE_NOT_DIFFERENCE).add(b, ErrorTags.WHOLE_NOT_DIFFERENCE);
        return Question.number("holds-more-by", "A " + things.get(0) + " fills " + a + " mugs and a " + things.get(1)
                + " fills " + b + " mugs. How many more mugs does the " + things.get(0) + " fill?", answer, m,
            "Take the smaller number of mugs away from the bigger one.",
            a + " − " + b + " = " + answer + " more mugs.");
    }

    private static Question biggerCup(SplittableRandom rng) {
        String container = pick(rng, CONTAINERS);
        String small = pick(rng, List.of("spoons", "small cups"));
        String big = pick(rng, List.of("big glasses", "big mugs"));
        boolean askMore = rng.nextBoolean();
        String answer = askMore ? small : big;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(small, ErrorTags.UNIT_SIZE_IGNORED);
        wrong.put(big, ErrorTags.UNIT_SIZE_IGNORED);
        wrong.put("the same number of each", ErrorTags.UNIT_SIZE_IGNORED);
        return Question.choice("bigger-cup", "The water in a " + container + " is measured once with " + small
                + " and once with " + big + ". Which do you need " + (askMore ? "more" : "fewer") + " of?", answer,
            wrong, "Think about how much water each one takes at a time.",
            "Each of the " + big + " takes more water, so you need fewer " + big + " and more " + small + ".");
    }
}
