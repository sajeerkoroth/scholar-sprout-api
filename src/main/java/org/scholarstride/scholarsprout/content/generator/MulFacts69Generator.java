package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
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
 * Times tables 6, 7, 8 and 9 ({@code M.MUL.FACTS.6-9}). A fact atom is {@code AxB} with A in 6-9 and B in 1-10.
 * <ul>
 *   <li>1: MCQ, 3 options, B 1-5</li>
 *   <li>2: MCQ, 4 options, B 1-10</li>
 *   <li>3: NUMBER (typed), B 1-10</li>
 *   <li>4: NUMBER, harder facts, B 6-10</li>
 *   <li>5: NUMBER, harder facts, factors shown in either order</li>
 * </ul>
 * Distractors come from named mistake rules: neighbouring fact, adding instead of multiplying, swapped digits.
 */
public final class MulFacts69Generator implements ItemGenerator {

    public static final String ID = "mul-facts-6-9";
    public static final String SKILL = "M.MUL.FACTS.6-9";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public Set<String> skills() {
        return Set.of(SKILL);
    }

    @Override
    public GeneratedItem generate(GenRequest req) {
        if (!SKILL.equals(req.skill())) {
            throw new IllegalArgumentException(ID + " does not serve " + req.skill());
        }
        SplittableRandom rng = new SplittableRandom(req.seed());
        int d = req.difficulty();
        int a;
        int b;
        String atom = req.params().get("atom");
        if (atom != null) {
            String[] parts = atom.split("x");
            a = Integer.parseInt(parts[0]);
            b = Integer.parseInt(parts[1]);
            if (a < 6 || a > 9 || b < 1 || b > 10) {
                throw new IllegalArgumentException("atom must be AxB with A 6-9 and B 1-10, was " + atom);
            }
        } else {
            a = 6 + rng.nextInt(4);
            b = switch (d) {
                case 1 -> 1 + rng.nextInt(5);
                case 4, 5 -> 6 + rng.nextInt(5);
                default -> 1 + rng.nextInt(10);
            };
        }
        int answer = a * b;
        boolean swapOrder = d == 5 && rng.nextBoolean();
        int left = swapOrder ? b : a;
        int right = swapOrder ? a : b;

        Map<Integer, String> mistakes = mistakes(a, b, answer);
        String stem = left + " × " + right + " = ?";
        String audio = "tts:" + left + " times " + right;
        String hint = hint(a, b);
        String explanation = a + " × " + b + " means " + b + " groups of " + a + ", which makes " + answer + ".";

        GeneratedItem.Body body;
        String type;
        if (d <= 2) {
            int optionCount = d == 1 ? 3 : 4;
            List<Integer> wrong = new ArrayList<>(mistakes.keySet());
            shuffle(wrong, rng);
            List<Option> options = new ArrayList<>();
            options.add(new Option(Integer.toString(answer), true, null));
            for (int i = 0; i < optionCount - 1; i++) {
                int w = wrong.get(i);
                options.add(new Option(Integer.toString(w), false, mistakes.get(w)));
            }
            shuffle(options, rng);
            body = new Mcq(List.copyOf(options));
            type = "MCQ";
        } else {
            Map<String, String> tags = new LinkedHashMap<>();
            mistakes.forEach((w, tag) -> tags.put(Integer.toString(w), tag));
            body = new NumberAnswer(answer, Map.copyOf(tags));
            type = "NUMBER";
        }
        return new GeneratedItem(type, SKILL, d, stem, audio, body, hint, explanation,
            new GeneratorRef(ID, version(), req.seed(), req.params()), left + "x" + right);
    }

    /** Wrong answers with the mistake rule that produces them. First rule wins on a clash. */
    static Map<Integer, String> mistakes(int a, int b, int answer) {
        Map<Integer, String> m = new LinkedHashMap<>();
        for (int w : new int[] {a * (b - 1), a * (b + 1), (a - 1) * b, (a + 1) * b}) {
            put(m, w, answer, ErrorTags.NEIGHBOUR_FACT);
        }
        put(m, a + b, answer, ErrorTags.ADD_NOT_MULTIPLY);
        if (answer >= 10) {
            put(m, Integer.parseInt(new StringBuilder(Integer.toString(answer)).reverse().toString()), answer,
                ErrorTags.SWAPPED_DIGITS);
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
        if (b <= 5) {
            return "Count up in " + a + "s, " + b + (b == 1 ? " time." : " times.");
        }
        return "Start from " + a + " × 5 = " + (a * 5) + ", then add " + (b - 5) + " more " + a + (b - 5 == 1 ? "." : "s.");
    }

    static <T> void shuffle(List<T> list, SplittableRandom rng) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            T t = list.get(i);
            list.set(i, list.get(j));
            list.set(j, t);
        }
    }
}
