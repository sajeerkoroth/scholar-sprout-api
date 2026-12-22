package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.diagram.Diagrams.FlatShape;

/**
 * Data handling for Grade 2 (chapter NCERT.JM2.C11). Scope from the card: up to 5 categories and about 15 things in
 * each; pictographs where one symbol stands for one thing (no scaled keys). Drawing a pictograph and filling a table
 * need answers the player does not have yet, so they are asked as a choice of tables, not drawn. Skills and atoms:
 * <ul>
 *   <li>{@code M.DATA.SORT}: {@code count-in-list}, {@code count-in-picture} (a picture of shapes),
 *       {@code which-table}. Difficulty: 1 two groups; 2 three; from 3 three or four, more things in each.</li>
 *   <li>{@code M.DATA.PICTO}: {@code read-count}, {@code read-most}, {@code read-least}, {@code compare-two},
 *       {@code how-many-more}, each with a pictograph of 3 rows (4 from difficulty 2, 5 from 4); rows hold up to 8
 *       circles at difficulty 1 and up to 15 from 2.</li>
 * </ul>
 * {@code M.DATA.PICTO} also has Grade 5 limits (chapter NCERT.MM5.C15, docs#60): keys of 2, 3, 5 and 10 and half
 * icons, made by {@link GraphGenerator}. A request without {@code grade} gets Grade 2's.
 */
final class DataGenerator extends ChapterGenerator {

    static final String SORT = "M.DATA.SORT";
    static final String PICTO = "M.DATA.PICTO";

    /** What the children chose, and the choices (pictograph labels, 10 characters at most). */
    record Topic(String intro, List<String> choices) {
    }

    static final List<Topic> TOPICS = List.of(
        new Topic("Children in a class chose their favourite fruit.",
            List.of("mango", "banana", "apple", "guava", "orange", "grapes")),
        new Topic("Children chose how they like to come to school.",
            List.of("walking", "bus", "cycle", "car", "auto")),
        new Topic("Children chose a game to play at break time.",
            List.of("kho-kho", "cricket", "kabaddi", "football", "hopscotch")),
        new Topic("Children chose their favourite colour.", List.of("red", "blue", "green", "yellow", "pink")));

    private static final List<String> NAMES = List.of("Asha", "Ravi", "Meena", "Arjun", "Priya", "Kabir", "Zoya",
        "Tenzin");

    private static final List<String> PICTO_ATOMS = List.of("read-count", "read-most", "read-least", "compare-two",
        "how-many-more");

    DataGenerator() {
        super("data-grade2", Map.of(
            SORT, List.of("count-in-list", "count-in-picture", "which-table"),
            PICTO, both(PICTO_ATOMS, GraphGenerator.PICTO_ATOMS)), labels());
    }

    private static Map<String, String> labels() {
        Map<String, String> labels = new LinkedHashMap<>(Map.of(
            "count-in-list", "counting one group in a list", "count-in-picture", "counting shapes in a picture",
            "which-table", "making a table", "read-count", "reading a pictograph", "read-most", "finding the most",
            "read-least", "finding the least", "compare-two", "comparing two rows", "how-many-more",
            "how many more"));
        labels.putAll(GraphGenerator.PICTO_LABELS);
        return labels;
    }

    private static List<String> both(List<String> a, List<String> b) {
        List<String> all = new ArrayList<>(a);
        all.addAll(b);
        return List.copyOf(all);
    }

    @Override
    public List<Integer> grades(String skill) {
        return skill.equals(PICTO) ? List.of(2, 5) : List.of();
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return !skill.equals(PICTO) ? atoms(skill) : grade >= 5 ? GraphGenerator.PICTO_ATOMS : PICTO_ATOMS;
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        return grade >= 5 ? GraphGenerator.pickPictoAtom(d, rng) : pickAtom(skill, d, rng);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, SplittableRandom rng) {
        return grade >= 5 ? GraphGenerator.pictoQuestion(atom, d, rng) : question(skill, atom, d, rng);
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(SORT)) {
            return d == 1 ? pick(rng, List.of("count-in-list", "count-in-picture")) : pick(rng, atoms(SORT));
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("read-count", "read-most", "read-least"));
            case 2 -> pick(rng, List.of("read-count", "read-most", "read-least", "compare-two"));
            default -> pick(rng, PICTO_ATOMS);
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "count-in-list" -> countInList(d, rng);
            case "count-in-picture" -> countInPicture(d, rng);
            case "which-table" -> whichTable(d, rng);
            default -> pictograph(atom, d, rng);
        };
    }

    // Sorting and tables

    private static int groups(int d, SplittableRandom rng) {
        return d == 1 ? 2 : d == 2 ? 3 : between(rng, 3, 4);
    }

    /** {@code n} different counts from 1 to {@code most}, so no two groups tie. */
    private static List<Integer> distinctCounts(int n, int most, SplittableRandom rng) {
        List<Integer> all = new ArrayList<>();
        for (int i = 1; i <= most; i++) {
            all.add(i);
        }
        MulFacts69Generator.shuffle(all, rng);
        return new ArrayList<>(all.subList(0, n));
    }

    private static List<String> choices(Topic topic, int n, SplittableRandom rng) {
        List<String> all = new ArrayList<>(topic.choices());
        MulFacts69Generator.shuffle(all, rng);
        return new ArrayList<>(all.subList(0, n));
    }

    /** Each choice said as many times as its count, in a shuffled order. */
    private static List<String> said(List<String> choices, List<Integer> counts, SplittableRandom rng) {
        List<String> words = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++) {
            for (int k = 0; k < counts.get(i); k++) {
                words.add(choices.get(i));
            }
        }
        MulFacts69Generator.shuffle(words, rng);
        return words;
    }

    private static int sum(List<Integer> counts) {
        return counts.stream().mapToInt(Integer::intValue).sum();
    }

    private static Question countInList(int d, SplittableRandom rng) {
        Topic topic = pick(rng, TOPICS);
        int n = groups(d, rng);
        List<String> choices = choices(topic, n, rng);
        List<Integer> counts = distinctCounts(n, d == 1 ? 4 : 5, rng);
        int asked = rng.nextInt(n);
        int answer = counts.get(asked);
        Mistakes m = new Mistakes(answer, 0, 15).add(sum(counts), ErrorTags.COUNTED_ALL);
        for (int i = 0; i < n; i++) {
            m.add(counts.get(i), ErrorTags.WRONG_CATEGORY);
        }
        String stem = topic.intro() + " This is what each child said: " + String.join(", ", said(choices, counts, rng))
            + ". How many children chose " + choices.get(asked) + "?";
        return Question.number("count-in-list", stem, answer, m,
            "Touch each word as you read it, and count only the ones asked about.",
            "The word " + choices.get(asked) + " comes " + answer + (answer == 1 ? " time." : " times."));
    }

    private static String plural(FlatShape s) {
        return s.word() + "s";
    }

    private static Question countInPicture(int d, SplittableRandom rng) {
        int n = groups(d, rng);
        List<FlatShape> kinds = new ArrayList<>(List.of(FlatShape.values()));
        MulFacts69Generator.shuffle(kinds, rng);
        kinds = kinds.subList(0, n);
        List<Integer> counts = distinctCounts(n, n == 4 ? 4 : 5, rng);
        List<FlatShape> shapes = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < counts.get(i); k++) {
                shapes.add(kinds.get(i));
            }
        }
        MulFacts69Generator.shuffle(shapes, rng);
        int asked = rng.nextInt(n);
        FlatShape shape = kinds.get(asked);
        int answer = counts.get(asked);
        Mistakes m = new Mistakes(answer, 0, 15).add(shapes.size(), ErrorTags.COUNTED_ALL);
        for (int i = 0; i < n; i++) {
            boolean lookAlike = (shape == FlatShape.SQUARE && kinds.get(i) == FlatShape.RECTANGLE)
                || (shape == FlatShape.RECTANGLE && kinds.get(i) == FlatShape.SQUARE);
            m.add(counts.get(i), lookAlike ? ErrorTags.SHAPE_NAME_MIXED : ErrorTags.WRONG_CATEGORY);
            if (lookAlike) {
                m.add(answer + counts.get(i), ErrorTags.SHAPE_NAME_MIXED);
            }
        }
        Question q = Question.number("count-in-picture", pick(rng, NAMES) + " sorts the shapes in this picture. "
                + "How many " + plural(shape) + " are there?", answer, m,
            "Touch each shape of that kind as you count, and skip the others.",
            "There " + (answer == 1 ? "is 1 " + shape.word() : "are " + answer + " " + plural(shape)) + ".");
        return q.withDiagram(Diagrams.shapeRow(shapes));
    }

    private static String table(List<String> choices, List<Integer> counts) {
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++) {
            rows.add(choices.get(i) + ": " + counts.get(i));
        }
        // Rows apart with a bar: the list of what children said already uses commas.
        return String.join(" | ", rows);
    }

    private static List<Integer> with(List<Integer> counts, int i, int value) {
        List<Integer> copy = new ArrayList<>(counts);
        copy.set(i, value);
        return copy;
    }

    private static Question whichTable(int d, SplittableRandom rng) {
        Topic topic = pick(rng, TOPICS);
        int n = d <= 2 ? 2 : 3;
        List<String> choices = choices(topic, n, rng);
        List<Integer> counts = distinctCounts(n, 5, rng);
        String answer = table(choices, counts);
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(table(choices, with(with(counts, 0, counts.get(1)), 1, counts.get(0))), ErrorTags.WRONG_CATEGORY);
        // One left out of the biggest group, which always has 2 or more.
        int top = counts.indexOf(counts.stream().max(Integer::compare).orElseThrow());
        wrong.put(table(choices, with(counts, top, counts.get(top) - 1)), ErrorTags.MISSED_AN_ITEM);
        int last = n - 1;
        wrong.put(table(choices, with(counts, last, counts.get(last) + 1)), ErrorTags.OFF_BY_ONE);
        if (n == 3) {
            wrong.put(table(choices, with(with(counts, 1, counts.get(2)), 2, counts.get(1))), ErrorTags.WRONG_CATEGORY);
        }
        String stem = topic.intro() + " This is what each child said: " + String.join(", ", said(choices, counts, rng))
            + ". Which table is right?";
        return Question.choice("which-table", stem, answer, wrong,
            "Count one choice at a time, ticking off each word as you count it.",
            "Counting each choice gives " + answer + ".");
    }

    // Pictographs

    private static Question pictograph(String atom, int d, SplittableRandom rng) {
        Topic topic = pick(rng, TOPICS);
        int n = d == 1 ? 3 : d <= 3 ? 4 : 5;
        int most = d == 1 ? 8 : Diagrams.MAX_ICONS;
        List<String> choices = choices(topic, n, rng);
        List<Integer> counts = distinctCounts(n, most, rng);
        int a = rng.nextInt(n);
        int b = (a + 1 + rng.nextInt(n - 1)) % n;
        String intro = topic.intro() + " The pictograph shows their choices. ";
        Question q = switch (atom) {
            case "read-count" -> {
                int answer = counts.get(a);
                Mistakes m = new Mistakes(answer, 0, 15);
                // The rows next to it first: reading the wrong row is the likely slip.
                for (int i : List.of(a - 1, a + 1)) {
                    if (i >= 0 && i < n) {
                        m.add(counts.get(i), ErrorTags.WRONG_CATEGORY);
                    }
                }
                for (int i = 0; i < n; i++) {
                    m.add(counts.get(i), ErrorTags.WRONG_CATEGORY);
                }
                yield Question.number(atom, intro + "How many children chose " + choices.get(a) + "?", answer, m,
                    "Find the row, then count its circles. Each circle is one child.",
                    "The " + choices.get(a) + " row has " + answer + (answer == 1 ? " circle." : " circles."));
            }
            case "read-most", "read-least" -> {
                boolean mostAsked = atom.equals("read-most");
                int best = 0;
                int worst = 0;
                for (int i = 1; i < n; i++) {
                    best = counts.get(i) > counts.get(best) ? i : best;
                    worst = counts.get(i) < counts.get(worst) ? i : worst;
                }
                String answer = choices.get(mostAsked ? best : worst);
                Map<String, String> wrong = new LinkedHashMap<>();
                wrong.put(choices.get(mostAsked ? worst : best), ErrorTags.OPPOSITE_COMPARISON);
                for (String c : choices) {
                    wrong.putIfAbsent(c, ErrorTags.NOT_COMPARED_ALL);
                }
                yield Question.choice(atom, intro + "Which did the " + (mostAsked ? "most" : "fewest")
                        + " children choose?", answer, wrong,
                    "Compare the lengths of all the rows of circles.",
                    "The " + answer + " row has the " + (mostAsked ? "most" : "fewest") + " circles.");
            }
            case "compare-two" -> {
                if (rng.nextInt(4) == 0) {
                    counts.set(b, counts.get(a));
                }
                String answer = counts.get(a).equals(counts.get(b)) ? "the same number"
                    : choices.get(counts.get(a) > counts.get(b) ? a : b);
                Map<String, String> wrong = new LinkedHashMap<>();
                for (String w : List.of(choices.get(a), choices.get(b), "the same number")) {
                    wrong.put(w, ErrorTags.OPPOSITE_COMPARISON);
                }
                yield Question.choice(atom, intro + "Did more children choose " + choices.get(a) + " or "
                        + choices.get(b) + ", or the same number?", answer, wrong,
                    "Line up the two rows and see which one is longer.",
                    "The " + choices.get(a) + " row has " + counts.get(a) + " and the " + choices.get(b) + " row has "
                        + counts.get(b) + ".");
            }
            default -> {
                int big = counts.get(a) > counts.get(b) ? a : b;
                int small = big == a ? b : a;
                int answer = counts.get(big) - counts.get(small);
                Mistakes m = new Mistakes(answer, 0, 30).add(counts.get(big), ErrorTags.WHOLE_NOT_DIFFERENCE)
                    .add(counts.get(small), ErrorTags.WHOLE_NOT_DIFFERENCE)
                    .add(counts.get(big) + counts.get(small), ErrorTags.OPPOSITE_OPERATION);
                yield Question.number(atom, intro + "How many more children chose " + choices.get(big) + " than "
                        + choices.get(small) + "?", answer, m,
                    "Count the circles in each row, then find the difference.",
                    "The " + choices.get(big) + " row has " + counts.get(big) + " and the " + choices.get(small)
                        + " row has " + counts.get(small) + ": " + counts.get(big) + " − " + counts.get(small) + " = "
                        + answer + ".");
            }
        };
        return q.withDiagram(Diagrams.pictograph(choices, counts));
    }
}
