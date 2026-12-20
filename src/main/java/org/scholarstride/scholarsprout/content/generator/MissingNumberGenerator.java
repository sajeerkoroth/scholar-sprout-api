package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ADDSUB.MISSING}, Grade 2 limits (chapter NCERT.JM2.C06): a missing number in an addition or
 * subtraction (how many more to reach 20) and addition-subtraction fact families; numbers within 0–99.
 * Grade 5 also maps this skill (NCERT.MM5.C04, complements to 10,000); its wider range is #60's, so this generator
 * keeps the Grade 2 limits until a request can say the grade. Atoms: {@code missing-addend} (8 + ? = 20),
 * {@code missing-subtrahend} (15 − ? = 9), {@code fact-family}. By difficulty:
 * <ol>
 *   <li>missing addend, totals to 10</li>
 *   <li>missing addend to 20, or a fact family to 20</li>
 *   <li>how many more to make 20, or a missing number in a subtraction to 20</li>
 *   <li>missing tens (40 + ? = 70), or a fact family with 2-digit numbers</li>
 *   <li>missing addend or subtrahend with 2-digit numbers, no regrouping</li>
 * </ol>
 */
final class MissingNumberGenerator extends ChapterGenerator {

    static final String SKILL = "M.ADDSUB.MISSING";
    static final List<String> ATOMS = List.of("missing-addend", "missing-subtrahend", "fact-family");

    MissingNumberGenerator() {
        super("addsub-missing", Map.of(SKILL, ATOMS), Map.of(
            "missing-addend", "finding how many more", "missing-subtrahend", "finding how many were taken away",
            "fact-family", "fact families"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> "missing-addend";
            case 2 -> pick(rng, List.of("missing-addend", "fact-family"));
            case 3 -> pick(rng, List.of("missing-addend", "missing-subtrahend"));
            case 4 -> pick(rng, List.of("missing-addend", "fact-family"));
            default -> pick(rng, List.of("missing-addend", "missing-subtrahend"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "missing-addend" -> addend(d, rng);
            case "missing-subtrahend" -> subtrahend(d, rng);
            default -> family(d, rng);
        };
    }

    /** Two parts and their whole, sized for the difficulty: whole to 10, to 20, 20 itself, tens, 2-digit. */
    private static int[] parts(int d, SplittableRandom rng) {
        return switch (d) {
            case 1 -> {
                int whole = between(rng, 3, 10);
                int a = between(rng, 1, whole - 1);
                yield new int[] {a, whole - a, whole};
            }
            case 2 -> {
                int whole = between(rng, 11, 20);
                int a = between(rng, 2, whole - 2);
                yield new int[] {a, whole - a, whole};
            }
            case 3 -> {
                int a = between(rng, 3, 17);
                yield new int[] {a, 20 - a, 20};
            }
            case 4 -> {
                int x = between(rng, 1, 8);
                int y = between(rng, 1, 9 - x);
                yield new int[] {10 * x, 10 * y, 10 * (x + y)};
            }
            default -> {
                int a;
                int b;
                do {
                    a = between(rng, 11, 87);
                    b = between(rng, 11, 87);
                } while (a % 10 + b % 10 > 9 || a + b > 99);
                yield new int[] {a, b, a + b};
            }
        };
    }

    private static Question addend(int d, SplittableRandom rng) {
        int[] p = parts(d, rng);
        int a = p[0];
        int answer = p[1];
        int whole = p[2];
        Mistakes m = new Mistakes(answer, 0, 99).add(a + whole, ErrorTags.OPPOSITE_OPERATION);
        String explanation = whole + " − " + a + " = " + answer + ", so " + a + " + " + answer + " = " + whole + ".";
        if (d == 3) {
            return Question.number("missing-addend", "You have " + a + " beads. How many more beads do you need to make "
                + whole + "?", answer, m, "Count on from the beads you have up to the number you need.", explanation);
        }
        return Question.number("missing-addend", a + " + ? = " + whole, answer, m,
            "Count on from the first number up to the total.", explanation);
    }

    private static Question subtrahend(int d, SplittableRandom rng) {
        int[] p = parts(d <= 3 ? 2 : d, rng); // to 20 up to difficulty 3, then tens, then 2-digit
        int whole = p[2];
        int answer = p[0];
        int left = p[1];
        Mistakes m = new Mistakes(answer, 0, 99).add(whole + left, ErrorTags.OPPOSITE_OPERATION);
        return Question.number("missing-subtrahend", whole + " − ? = " + left, answer, m,
            "How many do you take away to go from the first number down to the answer?",
            whole + " − " + left + " = " + answer + ", so " + whole + " − " + answer + " = " + left + ".");
    }

    private static Question family(int d, SplittableRandom rng) {
        int[] p = parts(d <= 3 ? 2 : 5, rng);
        int a = p[0];
        int b = p[1];
        int c = p[2];
        if (a == b) {
            b = b + 1;
            c = c + 1;
        }
        List<String> family = List.of(b + " + " + a + " = " + c, c + " − " + a + " = " + b, c + " − " + b + " = " + a);
        String answer = pick(rng, family);
        Map<String, String> wrong = new LinkedHashMap<>();
        int big = Math.max(a, b);
        int small = Math.min(a, b);
        wrong.put(big + " − " + small + " = " + (big - small), ErrorTags.FACT_FAMILY_BROKEN);
        if (c + small <= 99) {
            wrong.put(c + " + " + small + " = " + (c + small), ErrorTags.FACT_FAMILY_BROKEN);
        }
        wrong.put(c + " − " + a + " = " + (b + 1), ErrorTags.OFF_BY_ONE);
        return Question.choice("fact-family", a + " + " + b + " = " + c + ". Which fact is in the same family?",
            answer, wrong, "A fact family uses the same three numbers, with adding and taking away.",
            answer + " uses the same three numbers: " + a + ", " + b + " and " + c + ".");
    }
}
