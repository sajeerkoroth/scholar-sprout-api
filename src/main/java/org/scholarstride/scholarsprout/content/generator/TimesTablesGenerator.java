package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.GeneratorRef;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Times tables below 6-9 (docs#32): {@code M.MUL.FACTS.3-4} and {@code M.MUL.FACTS.2-5-10}, the strong prerequisites
 * the root-cause search and placement probe under {@code M.MUL.FACTS.6-9}. A table factor A comes from the skill's
 * tables and B from 1-10. Same difficulty scale as {@link MulFacts69Generator} (left untouched, so its v1 items
 * never change):
 * <ul>
 *   <li>1: MCQ, 3 options, B 1-5</li>
 *   <li>2: MCQ, 4 options, B 1-10</li>
 *   <li>3: NUMBER (typed), B 1-10</li>
 *   <li>4: NUMBER, harder facts, B 6-10</li>
 *   <li>5: NUMBER, harder facts, factors shown in either order</li>
 * </ul>
 * The atom is the fact as shown ({@code 3x8}; {@code 8x3} is its own atom). Distractors come from the same named
 * mistake rules as 6-9: neighbouring fact, adding instead of multiplying, swapped digits.
 */
public final class TimesTablesGenerator implements ItemGenerator {

    public static final TimesTablesGenerator FACTS_3_4 =
        new TimesTablesGenerator("mul-facts-3-4", "M.MUL.FACTS.3-4", 3, 4);
    public static final TimesTablesGenerator FACTS_2_5_10 =
        new TimesTablesGenerator("mul-facts-2-5-10", "M.MUL.FACTS.2-5-10", 2, 5, 10);

    private final String id;
    private final String skill;
    private final int[] tables;

    private TimesTablesGenerator(String id, String skill, int... tables) {
        this.id = id;
        this.skill = skill;
        this.tables = tables.clone();
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public Set<String> skills() {
        return Set.of(skill);
    }

    /** The table factors this generator practises, e.g. 3 and 4. */
    public boolean isTable(int n) {
        return Arrays.stream(tables).anyMatch(t -> t == n);
    }

    @Override
    public GeneratedItem generate(GenRequest req) {
        if (!skill.equals(req.skill())) {
            throw new IllegalArgumentException(id + " does not serve " + req.skill());
        }
        SplittableRandom rng = new SplittableRandom(req.seed());
        int d = req.difficulty();
        int a;
        int b;
        int left;
        int right;
        String atom = req.params().get("atom");
        if (atom != null) {
            String[] parts = atom.split("x");
            if (parts.length != 2 || !parts[0].matches("\\d{1,2}") || !parts[1].matches("\\d{1,2}")) {
                throw new IllegalArgumentException("atom must be AxB, was " + atom);
            }
            left = Integer.parseInt(parts[0]);
            right = Integer.parseInt(parts[1]);
            if (isTable(left) && right >= 1 && right <= 10) {
                a = left;
                b = right;
            } else if (isTable(right) && left >= 1 && left <= 10) {
                a = right;
                b = left;
            } else {
                throw new IllegalArgumentException("atom " + atom + " is not a fact of " + skill);
            }
        } else {
            a = tables[rng.nextInt(tables.length)];
            b = switch (d) {
                case 1 -> 1 + rng.nextInt(5);
                case 4, 5 -> 6 + rng.nextInt(5);
                default -> 1 + rng.nextInt(10);
            };
            boolean swapOrder = d == 5 && rng.nextBoolean();
            left = swapOrder ? b : a;
            right = swapOrder ? a : b;
        }
        int answer = a * b;

        Map<Integer, String> mistakes = mistakes(a, b, answer);
        String stem = left + " × " + right + " = ?";
        String audio = "tts:" + left + " times " + right;
        String explanation = a + " × " + b + " means " + b + " groups of " + a + ", which makes " + answer + ".";

        GeneratedItem.Body body;
        String type;
        if (d <= 2) {
            int optionCount = d == 1 ? 3 : 4;
            List<Integer> wrong = new ArrayList<>(mistakes.keySet());
            MulFacts69Generator.shuffle(wrong, rng);
            List<Option> options = new ArrayList<>();
            options.add(new Option(Integer.toString(answer), true, null));
            for (int i = 0; i < optionCount - 1; i++) {
                int w = wrong.get(i);
                options.add(new Option(Integer.toString(w), false, mistakes.get(w)));
            }
            MulFacts69Generator.shuffle(options, rng);
            body = new Mcq(List.copyOf(options));
            type = "MCQ";
        } else {
            Map<String, String> tags = new LinkedHashMap<>();
            mistakes.forEach((w, tag) -> tags.put(Integer.toString(w), tag));
            body = new NumberAnswer(answer, Map.copyOf(tags));
            type = "NUMBER";
        }
        return new GeneratedItem(type, skill, d, stem, audio, body, hint(a, b), explanation,
            new GeneratorRef(id, version(), req.seed(), req.params()), left + "x" + right);
    }

    /**
     * Wrong answers with the mistake rule that produces them; first rule wins on a clash. Small squares (2×2, 3×3)
     * have only two neighbouring answers, so a fact two steps away fills the third wrong option of a 4-option MCQ.
     */
    static Map<Integer, String> mistakes(int a, int b, int answer) {
        Map<Integer, String> m = new LinkedHashMap<>();
        for (int w : new int[] {a * (b - 1), a * (b + 1), (a - 1) * b, (a + 1) * b}) {
            put(m, w, answer, ErrorTags.NEIGHBOUR_FACT);
        }
        put(m, a + b, answer, ErrorTags.ADD_NOT_MULTIPLY);
        if (answer >= 10 && answer % 10 != 0) {
            put(m, Integer.parseInt(new StringBuilder(Integer.toString(answer)).reverse().toString()), answer,
                ErrorTags.SWAPPED_DIGITS);
        }
        if (m.size() < 3) {
            put(m, a * (b + 2), answer, ErrorTags.NEIGHBOUR_FACT);
        }
        return m;
    }

    private static void put(Map<Integer, String> m, int wrong, int answer, String tag) {
        if (wrong > 0 && wrong != answer) {
            m.putIfAbsent(wrong, tag);
        }
    }

    private static String hint(int a, int b) {
        if (b == 10) {
            return "To times by 10, write " + a + " and put a 0 after it.";
        }
        if (a == 10 && b > 1) { // 10 × 1: the "times by 10" hint would name the answer
            return "To times by 10, write " + b + " and put a 0 after it.";
        }
        if (b <= 5) {
            return "Count up in " + a + "s, " + b + (b == 1 ? " time." : " times.");
        }
        return "Start from " + a + " × 5 = " + (a * 5) + ", then add " + (b - 5) + " more " + a + (b - 5 == 1 ? "." : "s.");
    }
}
