package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ADDSUB.MISSING} with each grade's limits (docs#60); a request without {@code grade} gets Grade 2's.
 * <p>Grade 2 (chapter NCERT.JM2.C06): a missing number in an addition or subtraction (how many more to reach 20)
 * and addition-subtraction fact families; numbers within 0–99. Atoms: {@code missing-addend} (8 + ? = 20),
 * {@code missing-subtrahend} (15 − ? = 9), {@code fact-family}. By difficulty:
 * <ol>
 *   <li>missing addend, totals to 10</li>
 *   <li>missing addend to 20, or a fact family to 20</li>
 *   <li>how many more to make 20, or a missing number in a subtraction to 20</li>
 *   <li>missing tens (40 + ? = 70), or a fact family with 2-digit numbers</li>
 *   <li>missing addend or subtrahend with 2-digit numbers, no regrouping</li>
 * </ol>
 * <p>Grade 5 (chapter NCERT.MM5.C04 O3, O4): the same three atoms with 3- to 5-digit numbers (3 digits at difficulty
 * 1–2, 4 at 3, 5 at 4–5; never above 99,999), plus {@code complement} (640 + ? = 1,000: to 100 at difficulty 1, to
 * 1,000 at 2–3, to 10,000 at 4–5) and {@code subtract-9-99} (4,562 − 99 = ?: take 10 or 100 away, add 1 back).
 */
final class MissingNumberGenerator extends ChapterGenerator {

    static final String SKILL = "M.ADDSUB.MISSING";
    static final List<String> ATOMS = List.of("missing-addend", "missing-subtrahend", "fact-family");
    static final List<String> GRADE5_ATOMS = List.of("missing-addend", "missing-subtrahend", "fact-family",
        "complement", "subtract-9-99");
    private static final int MAX5 = 99_999;

    MissingNumberGenerator() {
        super("addsub-missing", Map.of(SKILL, GRADE5_ATOMS), Map.of(
            "missing-addend", "finding how many more", "missing-subtrahend", "finding how many were taken away",
            "fact-family", "fact families", "complement", "making 100, 1,000 or 10,000",
            "subtract-9-99", "taking away 9 or 99 the quick way"));
    }

    @Override
    public List<Integer> grades(String skill) {
        return List.of(2, 5);
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return grade >= 5 ? GRADE5_ATOMS : ATOMS;
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        if (grade < 5) {
            return pickAtom(skill, d, rng);
        }
        return switch (d) {
            case 1 -> "complement";
            case 2 -> pick(rng, List.of("fact-family", "complement"));
            case 3 -> pick(rng, List.of("missing-addend", "subtract-9-99"));
            case 4 -> pick(rng, List.of("missing-subtrahend", "complement"));
            default -> pick(rng, List.of("missing-addend", "missing-subtrahend", "subtract-9-99"));
        };
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, SplittableRandom rng) {
        if (grade < 5) {
            return question(skill, atom, d, rng);
        }
        return switch (atom) {
            case "missing-addend" -> addend5(d, rng);
            case "missing-subtrahend" -> subtrahend5(d, rng);
            case "fact-family" -> family5(d, rng);
            case "complement" -> complement(d, rng);
            default -> nearTen(d, rng);
        };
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

    // Grade 5 (NCERT.MM5.C04)

    /** 3 digits at difficulty 1–2, 4 at 3, 5 at 4–5. */
    private static int digits5(int d) {
        return d <= 2 ? 3 : d == 3 ? 4 : 5;
    }

    private static int random5(int digits, SplittableRandom rng) {
        int lo = BigAddSubGenerator.pow(digits - 1);
        return between(rng, lo, Math.min(MAX5, 10 * lo - 1));
    }

    /** A whole of the difficulty's size (3-digit wholes from 500) and two parts of at least a fifth of it. */
    private static int[] parts5(int d, SplittableRandom rng) {
        int whole = digits5(d) == 3 ? between(rng, 500, 999) : random5(digits5(d), rng);
        int a = between(rng, whole / 5, whole * 4 / 5);
        return new int[] {a, whole - a, whole};
    }

    private static Question addend5(int d, SplittableRandom rng) {
        int[] p = parts5(d, rng);
        Mistakes m = new Mistakes(p[1], 0, MAX5).add(p[0] + p[2], ErrorTags.OPPOSITE_OPERATION);
        return Question.number("missing-addend", n(p[0]) + " + ? = " + n(p[2]), p[1], m,
            "Take the number you have away from the total.",
            n(p[2]) + " − " + n(p[0]) + " = " + n(p[1]) + ", so " + n(p[0]) + " + " + n(p[1]) + " = " + n(p[2]) + ".");
    }

    private static Question subtrahend5(int d, SplittableRandom rng) {
        int[] p = parts5(d, rng);
        Mistakes m = new Mistakes(p[0], 0, MAX5).add(p[2] + p[1], ErrorTags.OPPOSITE_OPERATION);
        return Question.number("missing-subtrahend", n(p[2]) + " − ? = " + n(p[1]), p[0], m,
            "How much do you take away to go from the first number down to the answer?",
            n(p[2]) + " − " + n(p[1]) + " = " + n(p[0]) + ", so " + n(p[2]) + " − " + n(p[0]) + " = " + n(p[1]) + ".");
    }

    private static Question family5(int d, SplittableRandom rng) {
        int a;
        int b;
        do {
            int[] p = parts5(d, rng);
            a = p[0];
            b = p[1];
        } while (a == b);
        int c = a + b;
        List<String> family = List.of(n(b) + " + " + n(a) + " = " + n(c), n(c) + " − " + n(a) + " = " + n(b),
            n(c) + " − " + n(b) + " = " + n(a));
        String answer = pick(rng, family);
        Map<String, String> wrong = new LinkedHashMap<>();
        int big = Math.max(a, b);
        int small = Math.min(a, b);
        wrong.put(n(big) + " − " + n(small) + " = " + n(big - small), ErrorTags.FACT_FAMILY_BROKEN);
        if (c + small <= MAX5) {
            wrong.put(n(c) + " + " + n(small) + " = " + n(c + small), ErrorTags.FACT_FAMILY_BROKEN);
        }
        wrong.put(n(c) + " − " + n(a) + " = " + n(b + 1), ErrorTags.OFF_BY_ONE);
        wrong.put(n(c) + " − " + n(b) + " = " + n(a + 10), ErrorTags.OFF_BY_TEN);
        return Question.choice("fact-family", n(a) + " + " + n(b) + " = " + n(c)
                + ". Which fact is in the same family?", answer, wrong,
            "A fact family uses the same three numbers, with adding and taking away.",
            answer + " uses the same three numbers: " + n(a) + ", " + n(b) + " and " + n(c) + ".");
    }

    /** Make 100, 1,000 or 10,000 (O4). */
    private static Question complement(int d, SplittableRandom rng) {
        int whole = d == 1 ? 100 : d <= 3 ? 1000 : 10_000;
        int a;
        do {
            a = between(rng, whole / 10 + 1, whole - whole / 10 - 1);
            if (d == 2 || d == 4) {
                a -= a % 10;
            }
        } while (a % (whole / 10) == 0);
        int answer = whole - a;
        Mistakes m = new Mistakes(answer, 0, MAX5).add(whole - 1 - a, ErrorTags.OFF_BY_ONE)
            .add(whole + a, ErrorTags.OPPOSITE_OPERATION);
        return Question.number("complement", n(a) + " + ? = " + n(whole), answer, m,
            "Count on to the next ten, then to the next hundred, and keep going to the total.",
            n(whole) + " − " + n(a) + " = " + n(answer) + ", so " + n(a) + " + " + n(answer) + " = " + n(whole) + ".");
    }

    /** Take away 9 or 99 by taking away 10 or 100 and adding 1 back (O4). */
    private static Question nearTen(int d, SplittableRandom rng) {
        int near = d <= 3 ? 9 : d == 4 ? 99 : pick(rng, List.of(9, 99));
        int a = random5(digits5(d), rng);
        int answer = a - near;
        Mistakes m = new Mistakes(answer, 0, MAX5).add(a - near - 1, ErrorTags.COMPENSATION_MISSED)
            .add(a - near - 2, ErrorTags.COMPENSATION_WRONG_WAY);
        String round = near == 9 ? "10" : "100";
        return Question.number("subtract-9-99", n(a) + " − " + near + " = ?", answer, m,
            "Taking away " + near + " is the same as taking away " + round + " and adding 1 back.",
            n(a) + " − " + round + " = " + n(a - near - 1) + ", and adding 1 back gives " + n(answer) + ".");
    }
}
