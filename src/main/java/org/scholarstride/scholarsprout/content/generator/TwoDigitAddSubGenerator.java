package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Written 2-digit addition and subtraction (chapter NCERT.JM2.C06). Scope from the card: starting numbers up to
 * 99, answers never below 0, one regrouping; sums past 100 (up to 110) only where the tens also make a hundred.
 * Skills and atoms:
 * <ul>
 *   <li>{@code M.ADD.2D}, no regrouping, sums to 99: {@code add-tens} (30 + 40), {@code 2d+1d}, {@code 2d+2d}.
 *       Difficulty 1 tens or 2d+1d, 2 2d+1d, 3 2d+2d to 60, 4–5 2d+2d to 99.</li>
 *   <li>{@code M.ADD.2D.CARRY}, one regrouping: {@code carry-2d+1d}, {@code carry-2d+2d} (sum to 99),
 *       {@code carry-past-100} (sum 100–110). Difficulty 1–2 carry-2d+1d, 3–4 carry-2d+2d, 5 either 2d+2d atom.</li>
 *   <li>{@code M.SUB.2D}, no regrouping: {@code 2d-1d}, {@code 2d-2d}, {@code minus-zero} (n − 0),
 *       {@code n-minus-n}. Difficulty 1 2d-1d, 2 2d-1d or a zero rule, 3–4 2d-2d, 5 2d-2d or a zero rule.</li>
 *   <li>{@code M.SUB.2D.BORROW}, open one ten: {@code open-ten-2d-1d}, {@code open-ten-2d-2d}. Difficulty 1–2 the
 *       first, 3–5 the second.</li>
 * </ul>
 */
final class TwoDigitAddSubGenerator extends ChapterGenerator {

    static final String ADD = "M.ADD.2D";
    static final String CARRY = "M.ADD.2D.CARRY";
    static final String SUB = "M.SUB.2D";
    static final String BORROW = "M.SUB.2D.BORROW";

    TwoDigitAddSubGenerator() {
        super("add-sub-2d", Map.of(
            ADD, List.of("add-tens", "2d+1d", "2d+2d"),
            CARRY, List.of("carry-2d+1d", "carry-2d+2d", "carry-past-100"),
            SUB, List.of("2d-1d", "2d-2d", "minus-zero", "n-minus-n"),
            BORROW, List.of("open-ten-2d-1d", "open-ten-2d-2d")), Map.ofEntries(
            Map.entry("add-tens", "adding tens"),
            Map.entry("2d+1d", "adding ones to a 2-digit number"),
            Map.entry("2d+2d", "adding two 2-digit numbers"),
            Map.entry("carry-2d+1d", "carrying a ten"),
            Map.entry("carry-2d+2d", "carrying a ten when adding 2-digit numbers"),
            Map.entry("carry-past-100", "sums that go past 100"),
            Map.entry("2d-1d", "taking ones from a 2-digit number"),
            Map.entry("2d-2d", "taking away 2-digit numbers"),
            Map.entry("minus-zero", "taking away 0"),
            Map.entry("n-minus-n", "taking a number from itself"),
            Map.entry("open-ten-2d-1d", "opening a ten"),
            Map.entry("open-ten-2d-2d", "opening a ten when taking away 2-digit numbers")));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return switch (skill) {
            case ADD -> d == 1 ? pick(rng, List.of("add-tens", "2d+1d")) : d == 2 ? "2d+1d" : "2d+2d";
            case CARRY -> d <= 2 ? "carry-2d+1d" : d <= 4 ? "carry-2d+2d"
                : pick(rng, List.of("carry-2d+2d", "carry-past-100"));
            case SUB -> switch (d) {
                case 1 -> "2d-1d";
                case 2 -> pick(rng, List.of("2d-1d", "2d-1d", "minus-zero", "n-minus-n"));
                case 3, 4 -> "2d-2d";
                default -> pick(rng, List.of("2d-2d", "2d-2d", "minus-zero", "n-minus-n"));
            };
            default -> d <= 2 ? "open-ten-2d-1d" : "open-ten-2d-2d";
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "add-tens" -> {
                int x = between(rng, 1, 8);
                int y = between(rng, 1, 9 - x);
                yield add(atom, 10 * x, 10 * y, 99);
            }
            case "2d+1d" -> {
                int a;
                int b;
                do {
                    a = between(rng, 10, 88); // sum to 89, so ten more is still an option within 99
                    b = between(rng, 1, 9);
                } while (a % 10 + b > 9);
                yield add(atom, a, b, 99);
            }
            case "2d+2d" -> {
                int limit = d <= 3 ? 60 : 99;
                int a;
                int b;
                do {
                    a = between(rng, 10, 89);
                    b = between(rng, 10, 89);
                } while (a % 10 + b % 10 > 9 || a + b > limit || (d >= 4 && a + b < 40));
                yield add(atom, a, b, 99);
            }
            case "carry-2d+1d" -> {
                int a;
                int b;
                do {
                    a = between(rng, 11, 89);
                    b = between(rng, 2, 9);
                } while (a % 10 + b < 10 || a + b > 99);
                yield add(atom, a, b, 99);
            }
            case "carry-2d+2d" -> {
                int a;
                int b;
                do {
                    a = between(rng, 11, 88);
                    b = between(rng, 11, 88);
                } while (a % 10 + b % 10 < 10 || a + b > 99);
                yield add(atom, a, b, 99);
            }
            case "carry-past-100" -> {
                int a;
                int b;
                do {
                    a = between(rng, 11, 99);
                    b = between(rng, 11, 99);
                } while (a % 10 + b % 10 < 10 || a + b < 100 || a + b > 110);
                yield add(atom, a, b, 110);
            }
            case "2d-1d" -> {
                int a;
                int b;
                do {
                    a = between(rng, 11, 99);
                    b = between(rng, 1, 9);
                } while (b > a % 10);
                yield sub(atom, a, b);
            }
            case "2d-2d" -> {
                int a;
                int b;
                do {
                    a = between(rng, 21, 99);
                    b = between(rng, 10, 98);
                } while (b >= a || b % 10 > a % 10);
                yield sub(atom, a, b);
            }
            case "minus-zero" -> {
                int n = between(rng, 2, 99);
                Mistakes m = new Mistakes(n, 0, 99).add(0, ErrorTags.ZERO_RULE_MIXED);
                yield Question.number(atom, n + " − 0 = ?", n, m, "Taking away nothing leaves the number as it is.",
                    "Taking away 0 leaves " + n + ".");
            }
            case "n-minus-n" -> {
                int n = between(rng, 2, 49);
                Mistakes m = new Mistakes(0, 0, 99).add(n, ErrorTags.ZERO_RULE_MIXED)
                    .add(2 * n, ErrorTags.OPPOSITE_OPERATION);
                yield Question.number(atom, n + " − " + n + " = ?", 0, m,
                    "Taking a number away from itself leaves nothing.", n + " − " + n + " = 0: nothing is left.");
            }
            case "open-ten-2d-1d" -> {
                int a;
                int b;
                do {
                    a = between(rng, 10, 98);
                    b = between(rng, 2, 9);
                } while (a % 10 >= b);
                yield borrow(atom, a, b);
            }
            default -> {
                int a;
                int b;
                do {
                    a = between(rng, 20, 98);
                    b = between(rng, 11, 89);
                } while (a % 10 >= b % 10 || b / 10 >= a / 10);
                yield borrow(atom, a, b);
            }
        };
    }

    private static Question add(String atom, int a, int b, int max) {
        int answer = a + b;
        boolean carries = a % 10 + b % 10 >= 10;
        Mistakes m = new Mistakes(answer, 0, max);
        if (carries) {
            m.add(answer - 10, ErrorTags.FORGOT_CARRY);
        }
        if (b < 10) {
            m.add(a + 10 * b, ErrorTags.TENS_ONES_MIXED);
        }
        m.add(Math.abs(a - b), ErrorTags.OPPOSITE_OPERATION);
        String hint = carries ? "Add the ones first. Ten ones make one ten: carry it to the tens."
            : "Add the ones first, then the tens.";
        int ones = a % 10 + b % 10;
        String explanation = ones == 0 && b >= 10
            ? (a / 10) + " tens and " + (b / 10) + " tens make " + (answer / 10) + " tens, so " + a + " + " + b + " = "
                + answer + "."
            : carries
            ? "Ones: " + (a % 10) + " + " + (b % 10) + " = " + ones + ", so write " + (ones % 10)
                + " and carry 1 ten. Then add the tens. " + a + " + " + b + " = " + answer + "."
            : "Ones: " + (a % 10) + " + " + (b % 10) + " = " + ones + ". Then add the tens. " + a + " + " + b + " = "
                + answer + ".";
        return Question.number(atom, a + " + " + b + " = ?", answer, m, hint, explanation);
    }

    private static Question sub(String atom, int a, int b) {
        int answer = a - b;
        Mistakes m = new Mistakes(answer, 0, 99).add(a + b, ErrorTags.OPPOSITE_OPERATION);
        return Question.number(atom, a + " − " + b + " = ?", answer, m, "Take away the ones first, then the tens.",
            "Ones: " + (a % 10) + " − " + (b % 10) + " = " + (a % 10 - b % 10) + ". Then take away the tens. " + a
                + " − " + b + " = " + answer + ".");
    }

    private static Question borrow(String atom, int a, int b) {
        int answer = a - b;
        int smallerFromLarger = 10 * (a / 10 - b / 10) + (b % 10 - a % 10);
        Mistakes m = new Mistakes(answer, 0, 99).add(smallerFromLarger, ErrorTags.SMALLER_FROM_LARGER)
            .add(answer + 10, ErrorTags.FORGOT_BORROW).add(a + b, ErrorTags.OPPOSITE_OPERATION);
        return Question.number(atom, a + " − " + b + " = ?", answer, m,
            "There are not enough ones. Open one ten into ten ones first.",
            "Open a ten: " + (a % 10 + 10) + " − " + (b % 10) + " = " + (a % 10 + 10 - b % 10)
                + " ones. Then take away the tens from the tens left. " + a + " − " + b + " = " + answer + ".");
    }
}
