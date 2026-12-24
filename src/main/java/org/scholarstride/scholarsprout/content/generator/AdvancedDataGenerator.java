package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * Advanced questions for Data Handling (chapter CORDOVA.MME5.C14, docs#131), the six kinds the owner approved in
 * specs/131-advanced-level.md. Scope: the chapter's, so up to 6 categories with totals up to 100 and no pie charts.
 * Served only by an advanced practice ({@link GeneratorRegistry#ADVANCED}).
 */
final class AdvancedDataGenerator extends ChapterGenerator {

    static final String BAR = GraphGenerator.BAR;
    static final String INTERPRET = GraphGenerator.INTERPRET;
    static final String PICTO = DataGenerator.PICTO;
    private static final int MAX_ANSWER = 99_999;
    private static final int MAX_TOTAL = 100;

    private static final List<String> SHORT_DAYS = List.of("Mon", "Tue", "Wed", "Thu");
    private static final List<String> DAYS = List.of("Monday", "Tuesday", "Wednesday", "Thursday");
    private static final List<String> FRUITS = List.of("mango", "banana", "apple", "guava", "orange");
    private static final List<String> SPORTS = List.of("cricket", "football", "tennis", "hockey", "kabaddi");
    private static final List<String> THINGS = List.of("children", "books", "trees", "toys");
    /** Two keys for one pictograph: the second also fits the half circles of the first. */
    private static final List<int[]> KEYS = List.of(new int[] {10, 5}, new int[] {4, 2}, new int[] {6, 3},
        new int[] {8, 4}, new int[] {8, 2});

    AdvancedDataGenerator() {
        super("advanced-data", Map.of(
            BAR, List.of("missing-bar", "steps-to-value"),
            PICTO, List.of("find-the-key", "change-the-key"),
            INTERPRET, List.of("children-change-sport", "ticket-money")), Map.of(
                "missing-bar", "finding a missing bar",
                "steps-to-value", "working out the steps of a graph",
                "find-the-key", "finding the key of a pictograph",
                "change-the-key", "changing the key of a pictograph",
                "children-change-sport", "data that changes",
                "ticket-money", "money from a graph"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "missing-bar" -> missingBar(rng);
            case "steps-to-value" -> steps(rng);
            case "find-the-key" -> findKey(rng);
            case "change-the-key" -> changeKey(rng);
            case "children-change-sport" -> change(rng);
            default -> tickets(rng);
        };
    }

    /** {@code count} different whole numbers of units from {@code from} to {@code to}, at most {@code sum} together. */
    private static List<Integer> units(int count, int from, int to, int sum, SplittableRandom rng) {
        List<Integer> all = new ArrayList<>();
        for (int i = from; i <= to; i++) {
            all.add(i);
        }
        List<Integer> units;
        do {
            MulFacts69Generator.shuffle(all, rng);
            units = List.copyOf(all.subList(0, count));
        } while (units.stream().mapToInt(Integer::intValue).sum() > sum);
        return units;
    }

    private static Question missingBar(SplittableRandom rng) {
        int step = pick(rng, List.of(2, 5));
        List<Integer> values = units(4, 2, step == 2 ? 11 : 8, MAX_TOTAL / step, rng).stream().map(u -> u * step).toList();
        int hidden = rng.nextInt(4);
        List<String> labels = new ArrayList<>(SHORT_DAYS);
        labels.remove(hidden);
        List<Integer> shown = new ArrayList<>(values);
        int answer = shown.remove(hidden);
        int sum = shown.stream().mapToInt(Integer::intValue).sum();
        int total = sum + answer;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(total, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(sum, ErrorTags.PART_LEFT_OUT).add(answer / step, ErrorTags.AXIS_SCALE_IGNORED);
        for (int v : shown) {
            m.add(total - v, ErrorTags.PART_LEFT_OUT);
        }
        int two = shown.get(0) + shown.get(1);
        return Question.number("missing-bar", "A library lent " + total + " books from Monday to Thursday. The bar for "
                + DAYS.get(hidden) + " is missing from the graph. What number should it reach?", answer, m,
            "How many books do the three bars show together?",
            "The three bars show " + shown.get(0) + " + " + shown.get(1) + " = " + two + " and " + two + " + " + shown.get(2)
                + " = " + sum + " books. " + total + " − " + sum + " = " + answer + ".")
            .withDiagram(Diagrams.barGraph("Books lent", labels, shown, step));
    }

    private static Question steps(SplittableRandom rng) {
        int step = pick(rng, List.of(2, 3, 5, 10));
        List<Integer> heights = units(2, 3, 10, 20, rng);
        return ratio("steps-to-value", step, heights.get(0), heights.get(1), "In a bar graph, a bar {a} steps high stands for {v} "
                + "{t}. How many {t} does a bar {b} steps high stand for?", "What does one step stand for?", "One step stands for ",
            ErrorTags.AXIS_SCALE_IGNORED, rng);
    }

    private static Question findKey(SplittableRandom rng) {
        int scale = pick(rng, List.of(2, 3, 5, 10));
        List<Integer> icons = units(2, 3, 10, 20, rng);
        return ratio("find-the-key", scale, icons.get(0), icons.get(1), "In a pictograph, {a} circles stand for {v} {t}. "
                + "How many {t} do {b} circles stand for?", "What does one circle stand for?", "One circle stands for ",
            ErrorTags.ICON_SCALE_IGNORED, rng);
    }

    /** {@code a} parts stand for a number of things; how many do {@code b} parts stand for? */
    private static Question ratio(String atom, int one, int a, int b, String stem, String hint, String unit, String ignored,
                                  SplittableRandom rng) {
        int value = one * a;
        int answer = one * b;
        String things = pick(rng, THINGS);
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(b, ignored).add(value + b - a, ErrorTags.ADD_NOT_MULTIPLY)
            .add(one, ErrorTags.STOPPED_AT_UNIT_RATE);
        return Question.number(atom, stem.replace("{a}", Integer.toString(a)).replace("{b}", Integer.toString(b))
                .replace("{v}", Integer.toString(value)).replace("{t}", things), answer, m, hint,
            unit + value + " ÷ " + a + " = " + one + " " + things + ". " + b + " × " + one + " = " + answer + " " + things + ".");
    }

    private static Question changeKey(SplittableRandom rng) {
        int[] keys = pick(rng, KEYS);
        int before = keys[0];
        int after = keys[1];
        int ratio = before / after;
        List<Integer> halves;
        do { // the row asked about, the first of these, ends in half a circle
            halves = units(3, 3, 2 * Diagrams.MAX_SCALED_ICONS / ratio - 1, 2 * MAX_TOTAL / before, rng);
        } while (halves.getFirst() % 2 == 0);
        int asked = halves.getFirst();
        int whole = asked / 2;
        int value = asked * before / 2;
        int answer = value / after;
        List<String> fruits = new ArrayList<>(FRUITS);
        MulFacts69Generator.shuffle(fruits, rng);
        fruits = fruits.subList(0, 3);
        String fruit = fruits.getFirst();
        int place = rng.nextInt(3); // where the row asked about is drawn
        List<String> labels = new ArrayList<>(fruits.subList(1, 3));
        labels.add(place, fruit);
        List<Integer> rows = new ArrayList<>(halves.subList(1, 3));
        rows.add(place, asked);
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(value, ErrorTags.PART_NOT_DIVIDED)
            .add(whole * ratio, ErrorTags.HALF_ICON_MISCOUNTED).add((whole + 1) * ratio, ErrorTags.HALF_ICON_MISCOUNTED)
            .add(whole, ErrorTags.ICON_SCALE_IGNORED);
        return Question.number("change-the-key", "The pictograph shows the fruit that children chose. It is drawn again with one"
                + " circle for every " + after + " children. How many circles does the " + fruit + " row need now?", answer, m,
            "Use the key to find how many children chose " + fruit + ". Then use the new key.",
            "The " + fruit + " row has " + whole + " and a half circles. " + whole + " × " + before + " = " + whole * before
                + " and half of " + before + " is " + before / 2 + ": " + whole * before + " + " + before / 2 + " = " + value
                + " children. " + value + " ÷ " + after + " = " + answer + " circles.")
            .withDiagram(Diagrams.pictograph(labels, rows, before, "children"));
    }

    private static Question change(SplittableRandom rng) {
        int from;
        int to;
        int moved;
        int answer;
        do {
            from = 2 * between(rng, 6, 11);
            to = 2 * between(rng, 2, from / 2 - 1);
            moved = between(rng, 3, from - 2);
            answer = to + moved - (from - moved);
        } while (answer < 1 || answer == from - to || from - to == to + moved); // each mistake gives its own number
        int third = 2 * between(rng, 2, 11);
        List<String> sports = new ArrayList<>(SPORTS);
        MulFacts69Generator.shuffle(sports, rng);
        String a = sports.get(0);
        String b = sports.get(1);
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(from - to, ErrorTags.DATA_CONDITION_MISSED)
            .add(to + moved, ErrorTags.WHOLE_NOT_DIFFERENCE).add(to + moved - from, ErrorTags.PART_LEFT_OUT)
            .add(from - moved, ErrorTags.WHOLE_NOT_DIFFERENCE);
        return Question.number("children-change-sport", "The graph shows the sport each child chose. Then " + moved
                + " children change from " + a + " to " + b + ". How many more children does " + b + " have than " + a
                + " now?", answer, m,
            "Both bars change. Work out the new number for each sport first.",
            capital(b) + " now has " + to + " + " + moved + " = " + (to + moved) + " and " + a + " has " + from + " − " + moved
                + " = " + (from - moved) + ". " + (to + moved) + " − " + (from - moved) + " = " + answer + ".")
            .withDiagram(Diagrams.barGraph("Number of children", List.of(a, b, sports.get(2)), List.of(from, to, third), 2));
    }

    private static Question tickets(SplittableRandom rng) {
        List<Integer> sold = units(3, 1, 9, MAX_TOTAL / 5, rng).stream().map(u -> 5 * u).toList();
        int price = pick(rng, List.of(10, 15, 20, 25, 30, 50));
        List<String> days = List.of("Friday", "Saturday", "Sunday");
        int x = rng.nextInt(3);
        int y = (x + 1 + rng.nextInt(2)) % 3;
        int high = sold.get(x) > sold.get(y) ? x : y;
        int low = high == x ? y : x;
        int more = sold.get(high) - sold.get(low);
        int answer = more * price;
        Mistakes m = new Mistakes(answer, 1, MAX_ANSWER).add(more, ErrorTags.PART_LEFT_OUT)
            .add(sold.get(high) * price, ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add((sold.get(high) + sold.get(low)) * price, ErrorTags.OPPOSITE_OPERATION);
        return Question.number("ticket-money", "The graph shows the tickets sold for a play. Each ticket costs ₹" + price
                + ". How many more rupees came in on " + days.get(high) + " than on " + days.get(low) + "?", answer, m,
            "How many more tickets were sold on " + days.get(high) + "?",
            sold.get(high) + " − " + sold.get(low) + " = " + more + " more tickets. " + more + " × " + price + " = " + n(answer)
                + " rupees.")
            .withDiagram(Diagrams.barGraph("Tickets sold", List.of("Fri", "Sat", "Sun"), sold, 5));
    }

    private static String capital(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }
}
