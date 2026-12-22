package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagram;
import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * Bar graphs, scaled pictographs and questions about data for Grade 5 (chapter NCERT.MM5.C15). Scope from the card:
 * up to 6 categories (5 here, so labels stay readable on a phone) with totals up to 100; one icon stands for 2, 3, 5
 * or 10, with half icons only for an even scale; vertical bars that end on a line, never double bars. Drawing a
 * graph needs an answer the player does not have yet, so making one is asked as numbers of steps or icons.
 * Skills and atoms:
 * <ul>
 *   <li>{@code M.DATA.BAR}: {@code read-bar}, {@code draw-bar} (how many steps high), {@code check-bars} (the bar
 *       that does not match the table), {@code bar-to-pictograph}.</li>
 *   <li>{@code M.DATA.INTERPRET}: {@code most-least}, {@code total}, {@code difference},
 *       {@code calculate-from-graph}, {@code more-or-less-than} (a frequency table), {@code true-statement},
 *       {@code count-features}. The data is a table, a bar graph or a pictograph.</li>
 *   <li>{@code M.DATA.PICTO} at Grade 5, served through {@link DataGenerator}: {@code read-scaled-icon},
 *       {@code half-icon}, {@code choose-scale}, {@code icons-needed}, {@code scaled-difference}.</li>
 * </ul>
 * Difficulty adds categories (3, then 4, then 5 from difficulty 4) and picks the harder atoms.
 */
final class GraphGenerator extends ChapterGenerator {

    static final String BAR = "M.DATA.BAR";
    static final String INTERPRET = "M.DATA.INTERPRET";

    static final List<String> PICTO_ATOMS = List.of("read-scaled-icon", "half-icon", "choose-scale", "icons-needed",
        "scaled-difference");
    static final Map<String, String> PICTO_LABELS = Map.of("read-scaled-icon", "reading a pictograph with a key",
        "half-icon", "reading half icons", "choose-scale", "choosing a key for a pictograph",
        "icons-needed", "working out how many icons to draw", "scaled-difference", "comparing rows using the key");

    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");
    private static final List<Integer> SCALES = List.of(2, 3, 5, 10);

    /** A category: its short label on a graph and the word used in sentences. */
    record Row(String label, String word) {
    }

    /**
     * What a set of data is about. Sentences are built as "How many {noun} {verb} {object}?", with {@code object}
     * and {@code which} holding {w} for the category and {m} for most or fewest.
     */
    record Topic(String intro, String axis, String noun, String verb, String object, String and, String which,
                 String few, String altogether, String calculate, List<Integer> factors, List<Row> rows) {

        String object(Row row) {
            return object.replace("{w}", row.word());
        }

        String did(Row row) {
            return noun + " " + verb + " " + object(row);
        }
    }

    private static List<Row> rows(String... words) {
        List<Row> rows = new ArrayList<>();
        for (String w : words) {
            rows.add(new Row(w, w));
        }
        return List.copyOf(rows);
    }

    private static final List<Row> DAYS = List.of(new Row("Mon", "Monday"), new Row("Tue", "Tuesday"),
        new Row("Wed", "Wednesday"), new Row("Thu", "Thursday"), new Row("Fri", "Friday"), new Row("Sat", "Saturday"));

    private static final Topic FOOD = new Topic("A school canteen weighs the food wasted each day.",
        "Food wasted (kg)", "kg of food", "were wasted", "on {w}", "and", "On which day was the {m} food wasted?",
        "least", "How many kg of food were wasted on all these days?",
        "1 kg of food could feed {k} children. How many children could the food wasted {o} feed?", List.of(2, 3, 4),
        DAYS);

    static final List<Topic> TOPICS = List.of(
        new Topic("A toy shop counts the toys on its shelves.", "Number of toys", "toys", "are", "on the {w} shelf",
            "and", "Which shelf has the {m} toys?", "fewest", "How many toys are on all these shelves?",
            "Each toy {o} costs ₹{k}. How many rupees do all the toys {o} cost?", List.of(5, 10, 20),
            rows("car", "doll", "ball", "kite", "puzzle", "robot")),
        new Topic("Children count the two-wheelers that pass their school each day.", "Number of two-wheelers",
            "two-wheelers", "passed", "on {w}", "and", "On which day did the {m} two-wheelers pass?", "fewest",
            "How many two-wheelers passed on all these days?",
            "Each two-wheeler has {k} wheels. How many wheels do the two-wheelers that passed {o} have?", List.of(2),
            DAYS),
        new Topic("Each class plants trees near the school.", "Number of trees", "trees", "were planted", "by {w}",
            "and", "Which class planted the {m} trees?", "fewest", "How many trees were planted by all these classes?",
            "Each tree gets {k} litres of water. How many litres do the trees planted {o} get?", List.of(3, 4, 5),
            rows("Class 1", "Class 2", "Class 3", "Class 4", "Class 5")),
        new Topic("Each child in a school chose one favourite fruit.", "Number of children", "children", "chose",
            "{w}", "or", "Which fruit did the {m} children choose?", "fewest",
            "How many children chose a fruit in all?",
            "Each child who chose {o} gets {k} pieces of fruit. How many pieces do they get in all?", List.of(2, 3, 4),
            rows("mango", "banana", "apple", "guava", "orange")),
        FOOD);

    /** Categories with their values, each a whole number of {@code unit}s and no two the same. */
    record Data(Topic topic, List<Row> rows, List<Integer> values, int unit) {

        List<String> labels() {
            return rows.stream().map(Row::label).toList();
        }

        int total() {
            return values.stream().mapToInt(Integer::intValue).sum();
        }

        String table() {
            List<String> parts = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                parts.add(rows.get(i).word() + ": " + values.get(i));
            }
            return String.join(" | ", parts);
        }

        Diagram barGraph() {
            return Diagrams.barGraph(topic.axis(), labels(), values, unit);
        }

        /** With {@code unit} things for each circle. */
        Diagram pictograph() {
            return Diagrams.pictograph(labels(), values.stream().map(v -> 2 * v / unit).toList(), unit, topic.noun());
        }
    }

    enum Source { TABLE, BAR, PICTO }

    GraphGenerator() {
        super("graphs-grade5", Map.of(
            BAR, List.of("read-bar", "draw-bar", "check-bars", "bar-to-pictograph"),
            INTERPRET, List.of("most-least", "total", "difference", "calculate-from-graph", "more-or-less-than",
                "true-statement", "count-features")), Map.ofEntries(
            Map.entry("read-bar", "reading a bar graph"),
            Map.entry("draw-bar", "working out how high a bar is"),
            Map.entry("check-bars", "checking a bar graph against a table"),
            Map.entry("bar-to-pictograph", "turning a bar graph into a pictograph"),
            Map.entry("most-least", "finding the most and the least"),
            Map.entry("total", "adding up data"),
            Map.entry("difference", "finding how many more from data"),
            Map.entry("calculate-from-graph", "using numbers from a graph"),
            Map.entry("more-or-less-than", "counting more than or less than in a table"),
            Map.entry("true-statement", "checking what data tells us"),
            Map.entry("count-features", "counting who matches a description")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(BAR)) {
            return switch (d) {
                case 1 -> "read-bar";
                case 2 -> pick(rng, List.of("read-bar", "draw-bar", "check-bars"));
                default -> pick(rng, atoms(BAR));
            };
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("most-least", "total", "count-features"));
            case 2 -> pick(rng, List.of("most-least", "total", "difference", "count-features"));
            case 3 -> pick(rng, List.of("total", "difference", "more-or-less-than", "true-statement",
                "count-features"));
            default -> pick(rng, List.of("total", "difference", "calculate-from-graph", "more-or-less-than",
                "true-statement", "count-features"));
        };
    }

    static String pickPictoAtom(int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> "read-scaled-icon";
            case 2 -> pick(rng, List.of("read-scaled-icon", "icons-needed", "choose-scale"));
            case 3 -> pick(rng, List.of("read-scaled-icon", "half-icon", "icons-needed", "choose-scale"));
            default -> pick(rng, List.of("half-icon", "choose-scale", "icons-needed", "scaled-difference"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "read-bar" -> readBar(d, rng);
            case "draw-bar" -> drawBar(d, rng);
            case "check-bars" -> checkBars(d, rng);
            case "bar-to-pictograph" -> barToPictograph(d, rng);
            case "most-least" -> mostLeast(d, rng);
            case "total" -> total(d, rng);
            case "difference" -> difference("difference", data(d, rng), source(rng), rng);
            case "calculate-from-graph" -> calculate(d, rng);
            case "more-or-less-than" -> moreOrLess(d, rng);
            case "true-statement" -> trueStatement(d, rng);
            default -> countFeatures(d, rng);
        };
    }

    static Question pictoQuestion(String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "read-scaled-icon" -> readIcons(d, rng);
            case "half-icon" -> halfIcon(d, rng);
            case "choose-scale" -> chooseScale(d, rng);
            case "icons-needed" -> iconsNeeded(d, rng);
            default -> difference("scaled-difference", data(d, rng), Source.PICTO, rng);
        };
    }

    // Data

    private static int categories(int d) {
        return d == 1 ? 3 : d <= 3 ? 4 : 5;
    }

    private static Data data(int d, SplittableRandom rng) {
        int n = categories(d);
        // Tens fit three categories only: more would pass a total of 100.
        return data(pick(rng, TOPICS), n, pick(rng, n == 3 ? SCALES : List.of(2, 3, 5)), 10, rng);
    }

    /** {@code n} categories, each a different whole number (1 to {@code most}) of units, totalling 100 at most. */
    private static Data data(Topic topic, int n, int unit, int most, SplittableRandom rng) {
        List<Row> rows = topic.rows() == DAYS ? new ArrayList<>(DAYS.subList(0, n)) : new ArrayList<>(topic.rows());
        if (topic.rows() != DAYS && !topic.rows().get(0).word().startsWith("Class")) {
            MulFacts69Generator.shuffle(rows, rng);
        }
        rows = List.copyOf(rows.subList(0, n));
        return new Data(topic, rows, units(n, most, 100 / unit, rng).stream().map(u -> u * unit).toList(), unit);
    }

    /** {@code n} different whole numbers from 1 to {@code most} that add up to {@code sum} or less. */
    private static List<Integer> units(int n, int most, int sum, SplittableRandom rng) {
        List<Integer> all = new ArrayList<>();
        for (int i = 1; i <= most; i++) {
            all.add(i);
        }
        while (true) {
            MulFacts69Generator.shuffle(all, rng);
            List<Integer> some = all.subList(0, n);
            if (some.stream().mapToInt(Integer::intValue).sum() <= sum) {
                return List.copyOf(some);
            }
        }
    }

    private static Source source(SplittableRandom rng) {
        return pick(rng, List.of(Source.values()));
    }

    private static String shown(Data data, Source source) {
        return data.topic().intro() + switch (source) {
            case TABLE -> " The table shows " + data.table() + ". ";
            case BAR -> " The bar graph shows what they found. ";
            case PICTO -> " The pictograph shows what they found. ";
        };
    }

    private static Question picture(Question q, Data data, Source source) {
        return switch (source) {
            case TABLE -> q;
            case BAR -> q.withDiagram(data.barGraph());
            case PICTO -> q.withDiagram(data.pictograph());
        };
    }

    private static String readHint(Source source) {
        return switch (source) {
            case TABLE -> "Find the right places in the table first.";
            case BAR -> "Go across from the top of each bar to the numbers on the axis.";
            case PICTO -> "Look at the key to see how many each circle stands for.";
        };
    }

    /** The slip of counting icons, or steps on the axis, as one each. */
    private static void addUnscaled(Mistakes m, Source source, int units) {
        if (source != Source.TABLE) {
            m.add(units, source == Source.BAR ? ErrorTags.AXIS_SCALE_IGNORED : ErrorTags.ICON_SCALE_IGNORED);
        }
    }

    /** The other categories' values, the ones next to {@code i} first. */
    private static void addOtherRows(Mistakes m, List<Integer> values, int i) {
        for (int j : List.of(i - 1, i + 1)) {
            if (j >= 0 && j < values.size()) {
                m.add(values.get(j), ErrorTags.WRONG_CATEGORY);
            }
        }
    }

    // Bar graphs

    private static Data barData(int d, SplittableRandom rng) {
        int n = categories(d);
        List<Integer> steps = n == 3 ? List.of(1, 2, 5, 10) : List.of(2, 5);
        return data(pick(rng, TOPICS), n, pick(rng, steps), 10, rng);
    }

    private static Question readBar(int d, SplittableRandom rng) {
        Data data = barData(d, rng);
        int a = rng.nextInt(data.rows().size());
        int answer = data.values().get(a);
        Mistakes m = new Mistakes(answer, 0, 100);
        if (data.unit() > 1) {
            addUnscaled(m, Source.BAR, answer / data.unit());
        }
        addOtherRows(m, data.values(), a);
        return picture(Question.number("read-bar", shown(data, Source.BAR) + "How many "
                + data.topic().did(data.rows().get(a)) + "?", answer, m, readHint(Source.BAR),
            "The top of the " + data.rows().get(a).word() + " bar is level with " + answer + "."), data, Source.BAR);
    }

    private static Question drawBar(int d, SplittableRandom rng) {
        Topic topic = pick(rng, TOPICS);
        int step = pick(rng, d <= 2 ? List.of(2, 5, 10) : List.of(2, 3, 4, 5, 10));
        int answer = between(rng, 3, 10);
        int value = answer * step;
        Mistakes m = new Mistakes(answer, 0, 100).add(value, ErrorTags.AXIS_SCALE_IGNORED)
            .add(value - step, ErrorTags.SUBTRACTED_NOT_SHARED);
        String who = pick(rng, NAMES);
        return Question.number("draw-bar", who + " draws a bar graph. The axis goes up in steps of " + step
                + ". How many steps high should the bar for " + value + " " + topic.noun() + " be?", answer, m,
            "Count up the axis one step at a time until you reach the number.",
            answer + " steps of " + step + " make " + value + ", because " + answer + " × " + step + " = " + value + ".");
    }

    private static Question checkBars(int d, SplittableRandom rng) {
        Data right = barData(d, rng);
        int a = rng.nextInt(right.rows().size());
        // One step too high or too low, never down to an empty bar.
        int value = right.values().get(a);
        int drawn = value > right.unit() && rng.nextBoolean() ? value - right.unit() : value + right.unit();
        List<Integer> bars = new ArrayList<>(right.values());
        bars.set(a, drawn);
        Data graph = new Data(right.topic(), right.rows(), List.copyOf(bars), right.unit());
        String answer = right.rows().get(a).word();
        Map<String, String> wrong = new LinkedHashMap<>();
        for (Row r : right.rows()) {
            wrong.put(r.word(), ErrorTags.NOT_COMPARED_ALL);
        }
        return Question.choice("check-bars", shown(right, Source.TABLE) + pick(rng, NAMES)
                + " draws a bar graph of the table, but one bar is wrong. Which one?", answer, wrong,
            "Check each bar against its number in the table.",
            "The table says " + answer + " is " + value + ", but its bar shows " + drawn + ".")
            .withDiagram(graph.barGraph());
    }

    private static Question barToPictograph(int d, SplittableRandom rng) {
        int n = d <= 3 ? 3 : 4;
        int scale = pick(rng, n == 3 ? List.of(2, 5, 10) : List.of(2, 5));
        Data byScale = data(pick(rng, TOPICS), n, scale, scale == 10 ? 10 : scale == 5 ? 9 : 5, rng);
        // Bars in steps of 1 for a scale of 2, else of 5: the key and the axis are often different.
        int step = scale == 2 ? 1 : 5;
        if (byScale.values().stream().anyMatch(v -> v / step >= Diagrams.MAX_BAR_STEPS)) {
            byScale = data(byScale.topic(), n, scale, 5, rng);
        }
        Data data = new Data(byScale.topic(), byScale.rows(), byScale.values(), step);
        int a = rng.nextInt(n);
        int value = data.values().get(a);
        int answer = value / scale;
        Mistakes m = new Mistakes(answer, 0, 100).add(value, ErrorTags.ICON_SCALE_IGNORED);
        addOtherRows(m, data.values().stream().map(v -> v / scale).toList(), a);
        String word = data.rows().get(a).word();
        return picture(Question.number("bar-to-pictograph", shown(data, Source.BAR) + pick(rng, NAMES)
                + " makes a pictograph of the same data, with 1 icon for " + scale + " " + data.topic().noun()
                + ". How many icons does the " + word + " row need?", answer, m,
            "Read the bar first, then see how many icons make that number.",
            "The " + word + " bar shows " + value + ", and " + value + " ÷ " + scale + " = " + answer + "."),
            data, Source.BAR);
    }

    // Questions from data

    private static Question mostLeast(int d, SplittableRandom rng) {
        Data data = data(d, rng);
        Source source = source(rng);
        boolean most = rng.nextBoolean();
        List<Integer> v = data.values();
        int best = v.indexOf(Collections.max(v));
        int worst = v.indexOf(Collections.min(v));
        String answer = data.rows().get(most ? best : worst).word();
        String word = most ? "most" : data.topic().few();
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(data.rows().get(most ? worst : best).word(), ErrorTags.OPPOSITE_COMPARISON);
        for (Row r : data.rows()) {
            wrong.putIfAbsent(r.word(), ErrorTags.NOT_COMPARED_ALL);
        }
        return picture(Question.choice("most-least", shown(data, source) + data.topic().which().replace("{m}", word),
            answer, wrong, "Compare all of them before you choose.",
            capital(answer) + " has the " + word + ": " + v.get(most ? best : worst) + "."), data, source);
    }

    private static Question total(int d, SplittableRandom rng) {
        Data data = data(d, rng);
        Source source = source(rng);
        Topic t = data.topic();
        List<Integer> v = data.values();
        if (d <= 2) {
            int a = rng.nextInt(v.size());
            int b = (a + 1 + rng.nextInt(v.size() - 1)) % v.size();
            int answer = v.get(a) + v.get(b);
            Mistakes m = new Mistakes(answer, 0, 100).add(Math.abs(v.get(a) - v.get(b)), ErrorTags.OPPOSITE_OPERATION)
                .add(data.total(), ErrorTags.COUNTED_ALL).add(Math.max(v.get(a), v.get(b)), ErrorTags.MISSED_AN_ITEM);
            addUnscaled(m, source, answer / data.unit());
            return picture(Question.number("total", shown(data, source) + "How many " + t.did(data.rows().get(a)) + " "
                    + t.and() + " " + t.object(data.rows().get(b)) + " in all?", answer, m, readHint(source),
                v.get(a) + " + " + v.get(b) + " = " + answer + "."), data, source);
        }
        int answer = data.total();
        Mistakes m = new Mistakes(answer, 0, 100).add(answer - v.get(v.size() - 1), ErrorTags.MISSED_AN_ITEM)
            .add(answer - v.get(0), ErrorTags.MISSED_AN_ITEM).add(Collections.max(v), ErrorTags.MISSED_AN_ITEM);
        addUnscaled(m, source, answer / data.unit());
        return picture(Question.number("total", shown(data, source) + t.altogether(), answer, m, readHint(source),
            String.join(" + ", v.stream().map(String::valueOf).toList()) + " = " + answer + "."), data, source);
    }

    private static Question difference(String atom, Data data, Source source, SplittableRandom rng) {
        List<Integer> v = data.values();
        int a = rng.nextInt(v.size());
        int b = (a + 1 + rng.nextInt(v.size() - 1)) % v.size();
        int big = v.get(a) > v.get(b) ? a : b;
        int small = big == a ? b : a;
        int answer = v.get(big) - v.get(small);
        Mistakes m = new Mistakes(answer, 0, 100).add(v.get(big), ErrorTags.WHOLE_NOT_DIFFERENCE)
            .add(v.get(big) + v.get(small), ErrorTags.OPPOSITE_OPERATION);
        addUnscaled(m, source, answer / data.unit());
        return picture(Question.number(atom, shown(data, source) + "How many more " + data.topic().did(data.rows().get(big))
                + " than " + data.topic().object(data.rows().get(small)) + "?", answer, m, readHint(source),
            v.get(big) + " − " + v.get(small) + " = " + answer + "."), data, source);
    }

    private static Question calculate(int d, SplittableRandom rng) {
        Data data = data(d, rng);
        Source source = rng.nextBoolean() ? Source.BAR : Source.PICTO;
        int a = rng.nextInt(data.rows().size());
        int value = data.values().get(a);
        int k = pick(rng, data.topic().factors());
        int answer = value * k;
        Mistakes m = new Mistakes(answer, 0, 99_999).add(value + k, ErrorTags.RATE_ADDED);
        addUnscaled(m, source, value / data.unit() * k);
        for (int j : List.of(a - 1, a + 1)) {
            if (j >= 0 && j < data.rows().size()) {
                m.add(data.values().get(j) * k, ErrorTags.WRONG_CATEGORY);
            }
        }
        return picture(Question.number("calculate-from-graph", shown(data, source) + data.topic().calculate()
                .replace("{k}", Integer.toString(k)).replace("{o}", data.topic().object(data.rows().get(a))), answer, m,
            readHint(source) + " Then multiply.",
            "The graph shows " + value + " for " + data.rows().get(a).word() + ", and " + value + " × " + k + " = "
                + n(answer) + "."), data, source);
    }

    /** A frequency table of whole hours or books, asked with more than or less than (the boundary never counts). */
    private static Question moreOrLess(int d, SplittableRandom rng) {
        boolean tv = rng.nextBoolean();
        int n = d <= 2 ? 4 : 5;
        List<Integer> counts = units(n, 12, 40, rng);
        boolean more = rng.nextBoolean();
        // At least two groups fit and at least one falls on the other side of the boundary.
        int cut = more ? between(rng, 1, n - 3) : between(rng, 2, n - 2);
        int answer = 0;
        List<String> parts = new ArrayList<>();
        List<String> added = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            parts.add(count(i, tv ? "hour" : "book", tv ? "hours" : "books") + ": " + counts.get(i));
            if (more ? i > cut : i < cut) {
                answer += counts.get(i);
                added.add(Integer.toString(counts.get(i)));
            }
        }
        int all = counts.stream().mapToInt(Integer::intValue).sum();
        Mistakes m = new Mistakes(answer, 0, 100).add(answer + counts.get(cut), ErrorTags.DATA_CONDITION_MISSED)
            .add(all - answer - counts.get(cut), ErrorTags.OPPOSITE_COMPARISON)
            .add(counts.get(more ? cut + 1 : cut - 1), ErrorTags.MISSED_AN_ITEM).add(all, ErrorTags.COUNTED_ALL);
        String unit = tv ? cut == 1 ? "hour" : "hours" : cut == 1 ? "book" : "books";
        return Question.number("more-or-less-than", (tv ? "A class writes down how long each child watched TV on Sunday."
                : "A class writes down how many books each child read in a month.")
                + " The table shows the number of children: " + String.join(" | ", parts) + ". How many children "
                + (tv ? "watched TV for " : "read ") + (more ? "more" : tv ? "less" : "fewer") + " than " + cut + " " + unit
                + "?", answer, m,
            "Pick out the groups that fit. The number in the question itself does not fit.",
            String.join(" + ", added) + " = " + answer + ".");
    }

    private static Question trueStatement(int d, SplittableRandom rng) {
        List<Topic> topics = TOPICS.stream().filter(t -> t != FOOD).toList();
        int n = categories(d);
        Data data = data(pick(rng, topics), n, pick(rng, n == 3 ? SCALES : List.of(2, 3, 5)), 10, rng);
        Source source = source(rng);
        Topic t = data.topic();
        List<Integer> v = data.values();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            order.add(i);
        }
        MulFacts69Generator.shuffle(order, rng);
        int x = order.get(0);
        int y = order.get(1);
        int z = order.get(2);
        int big = v.get(x) > v.get(y) ? x : y;
        int small = big == x ? y : x;
        int gap = v.get(big) - v.get(small);
        String compare = "More " + t.did(data.rows().get(big)) + " than " + t.object(data.rows().get(small));
        String compareWrong = "More " + t.did(data.rows().get(small)) + " than " + t.object(data.rows().get(big));
        String value = v.get(z) + " " + t.did(data.rows().get(z));
        String valueWrong = v.get(x) + " " + t.did(data.rows().get(z));
        String more = " more " + t.did(data.rows().get(big)) + " than " + t.object(data.rows().get(small));
        String answer = pick(rng, List.of(compare, value, gap + more));
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(compareWrong, ErrorTags.OPPOSITE_COMPARISON);
        wrong.put(valueWrong, ErrorTags.WRONG_CATEGORY);
        wrong.put(v.get(big) + more, ErrorTags.WHOLE_NOT_DIFFERENCE);
        return picture(Question.choice("true-statement", shown(data, source) + "Which of these is true?", answer, wrong,
            "Check each sentence against the data, one at a time.",
            answer + ". The data shows " + data.table() + "."), data, source);
    }

    private static final List<String> FEATURES = List.of("a cap", "glasses", "a book");

    /** Six children described in words, as in the chapter's picture of children with caps, glasses and books. */
    private static Question countFeatures(int d, SplittableRandom rng) {
        List<String> names = new ArrayList<>(NAMES);
        MulFacts69Generator.shuffle(names, rng);
        List<String> features = new ArrayList<>(FEATURES);
        MulFacts69Generator.shuffle(features, rng);
        String first = features.get(0);
        String second = features.get(1);
        int kind = d == 1 ? 0 : d <= 3 ? 1 : 2; // has one; has both; has the first but not the second
        int children = 6;
        List<List<String>> has = new ArrayList<>();
        int answer;
        do {
            has.clear();
            for (int i = 0; i < children; i++) {
                has.add(FEATURES.stream().filter(f -> rng.nextBoolean()).toList());
            }
            answer = matching(has, first, second, kind);
        } while (answer < 1 || answer > 4);
        List<String> lines = new ArrayList<>();
        List<String> found = new ArrayList<>();
        for (int i = 0; i < children; i++) {
            lines.add(names.get(i) + " has " + (has.get(i).isEmpty() ? "none of these" : and(has.get(i))) + ".");
            if (matching(List.of(has.get(i)), first, second, kind) == 1) {
                found.add(names.get(i));
            }
        }
        Mistakes m = new Mistakes(answer, 0, children);
        if (kind == 0) {
            m.add(matching(has, second, first, 0), ErrorTags.WRONG_CATEGORY);
        } else {
            m.add(matching(has, first, second, 0), ErrorTags.DATA_CONDITION_MISSED)
                .add(matching(has, first, second, 3 - kind), ErrorTags.DATA_CONDITION_MISSED);
        }
        m.add(children, ErrorTags.COUNTED_ALL);
        String ask = switch (kind) {
            case 0 -> first;
            case 1 -> "both " + first + " and " + second;
            default -> first + " but not " + second;
        };
        return Question.number("count-features", "Some children may have a cap, glasses or a book. "
                + String.join(" ", lines) + " How many children have " + ask + "?", answer, m,
            "Check the children one by one, and count only those who fit all of the question.",
            and(found) + (found.size() == 1 ? " fits" : " fit") + ", so the answer is " + answer + ".");
    }

    private static int matching(List<List<String>> has, String first, String second, int kind) {
        return (int) has.stream().filter(h -> h.contains(first)
            && (kind == 0 || h.contains(second) == (kind == 1))).count();
    }

    // Scaled pictographs (M.DATA.PICTO at Grade 5)

    private static Question readIcons(int d, SplittableRandom rng) {
        Data data = data(d, rng);
        int a = rng.nextInt(data.rows().size());
        int answer = data.values().get(a);
        int icons = answer / data.unit();
        Mistakes m = new Mistakes(answer, 0, 100);
        addUnscaled(m, Source.PICTO, icons);
        addOtherRows(m, data.values(), a);
        return picture(Question.number("read-scaled-icon", shown(data, Source.PICTO) + "How many "
                + data.topic().did(data.rows().get(a)) + "?", answer, m, readHint(Source.PICTO),
            "The " + data.rows().get(a).word() + " row has " + count(icons, "circle", "circles") + ", and " + icons + " × "
                + data.unit() + " = " + answer + "."), data, Source.PICTO);
    }

    private static Question halfIcon(int d, SplittableRandom rng) {
        int scale = pick(rng, List.of(2, 10));
        int n = scale == 10 || d <= 2 ? 3 : 4;
        // Counted in halves: the row asked about ends in a half circle, the others may.
        List<Integer> halves;
        int a = rng.nextInt(n);
        do {
            halves = units(n, 13, 200 / scale, rng);
        } while (halves.get(a) % 2 == 0 || halves.get(a) < 3);
        Data shape = data(pick(rng, TOPICS), n, scale, 4, rng);
        int whole = halves.get(a) / 2;
        int answer = halves.get(a) * scale / 2;
        Mistakes m = new Mistakes(answer, 0, 100).add((whole + 1) * scale, ErrorTags.HALF_ICON_MISCOUNTED)
            .add(whole * scale, ErrorTags.HALF_ICON_MISCOUNTED).add(whole, ErrorTags.ICON_SCALE_IGNORED)
            .add(whole + 1, ErrorTags.ICON_SCALE_IGNORED);
        Row row = shape.rows().get(a);
        return Question.number("half-icon", shown(shape, Source.PICTO) + "How many " + shape.topic().did(row) + "?",
            answer, m, "Look at the key, then think what half a circle stands for.",
            "The " + row.word() + " row has " + whole + " and a half circles: " + whole + " × " + scale + " = "
                + whole * scale + ", and half a circle is " + scale / 2 + " more, so " + answer + ".")
            .withDiagram(Diagrams.pictograph(shape.labels(), halves, scale, shape.topic().noun()));
    }

    /** The largest key that divides every number: the one with whole icons only and the fewest of them. */
    private static int bestScale(List<Integer> values) {
        int best = 0;
        for (int s : SCALES) {
            if (values.stream().allMatch(v -> v % s == 0)) {
                best = s;
            }
        }
        return best;
    }

    private static Question chooseScale(int d, SplittableRandom rng) {
        int n = d <= 2 ? 3 : 4;
        int scale = pick(rng, n == 3 ? SCALES : List.of(2, 3, 5));
        Data data;
        do {
            data = data(pick(rng, TOPICS), n, scale, 10, rng);
        } while (bestScale(data.values()) != scale);
        String noun = data.topic().noun();
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int s : SCALES) {
            wrong.put("1 icon for " + s + " " + noun, ErrorTags.SCALE_NOT_FITTING);
        }
        String answer = "1 icon for " + scale + " " + noun;
        List<String> icons = data.values().stream().map(v -> Integer.toString(v / scale)).toList();
        return Question.choice("choose-scale", shown(data, Source.TABLE) + pick(rng, NAMES)
                + " wants a pictograph with only whole icons, and as few icons as possible. Which key is best?",
            answer, wrong, "Try each key: can every number be made with whole icons?",
            answer + " works for every number, with " + and(icons) + " icons. No bigger key fits them all.");
    }

    private static Question iconsNeeded(int d, SplittableRandom rng) {
        Topic topic = pick(rng, TOPICS);
        int scale = pick(rng, d <= 2 ? List.of(2, 5, 10) : SCALES);
        int answer = between(rng, 3, 10);
        int value = answer * scale;
        Mistakes m = new Mistakes(answer, 0, 100).add(value, ErrorTags.ICON_SCALE_IGNORED)
            .add(value - scale, ErrorTags.SUBTRACTED_NOT_SHARED);
        return Question.number("icons-needed", pick(rng, NAMES) + " makes a pictograph with 1 icon for " + scale + " "
                + topic.noun() + ". How many icons show " + value + " " + topic.noun() + "?", answer, m,
            "Count up by the number in the key until you reach the total.",
            value + " ÷ " + scale + " = " + answer + ", so " + answer + " icons are needed.");
    }

    // Words

    private static String and(List<String> parts) {
        return parts.size() == 1 ? parts.get(0)
            : String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    private static String capital(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
