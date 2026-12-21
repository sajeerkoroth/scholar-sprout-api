package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ADD.BIG} and {@code M.SUB.BIG}, column addition and subtraction to 5 digits (chapter NCERT.MM5.C04 O1,
 * O2, docs#60). Scope: whole numbers to 99,999, answers never negative, regrouping including across zeros.
 * Sizes by difficulty: 1 four-digit numbers (sums to 9,999), 2 four-digit numbers, 3 a 5-digit and a 4-digit
 * number, 4–5 two 5-digit numbers (sums to 99,999).
 * <ul>
 *   <li>Addition atoms: {@code carry-once} (exactly one regrouping), {@code carry-many} (two or more),
 *       {@code align-digits} (a 2-digit number at difficulty 1–2, then one with 2 or 3 fewer digits, so the places
 *       must be lined up).</li>
 *   <li>Subtraction atoms: {@code borrow-once} (exactly one, no zeros), {@code borrow-across-zero} (52,004 −
 *       3,718), {@code check-by-adding} (which addition checks a subtraction).</li>
 * </ul>
 */
final class BigAddSubGenerator extends ChapterGenerator {

    static final String ADD = "M.ADD.BIG";
    static final String SUB = "M.SUB.BIG";
    static final List<String> ADD_ATOMS = List.of("carry-once", "carry-many", "align-digits");
    static final List<String> SUB_ATOMS = List.of("borrow-once", "borrow-across-zero", "check-by-adding");
    private static final int MAX = 99_999;

    BigAddSubGenerator() {
        super("addsub-big", Map.of(ADD, ADD_ATOMS, SUB, SUB_ATOMS), Map.of(
            "carry-once", "carrying in big sums",
            "carry-many", "carrying more than once",
            "align-digits", "lining up the places",
            "borrow-once", "borrowing in big subtractions",
            "borrow-across-zero", "borrowing across a zero",
            "check-by-adding", "checking a subtraction by adding"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(ADD)) {
            return switch (d) {
                case 1 -> "carry-once";
                case 2 -> pick(rng, List.of("carry-once", "align-digits"));
                default -> pick(rng, ADD_ATOMS);
            };
        }
        return switch (d) {
            case 1 -> "borrow-once";
            case 2 -> pick(rng, List.of("borrow-once", "check-by-adding"));
            default -> pick(rng, SUB_ATOMS);
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "carry-once", "carry-many", "align-digits" -> add(atom, d, rng);
            default -> subtract(atom, d, rng);
        };
    }

    // Column arithmetic, digit by digit.

    private static int digit(int x, int place) {
        return x / pow(place) % 10;
    }

    static int pow(int place) {
        int p = 1;
        for (int i = 0; i < place; i++) {
            p *= 10;
        }
        return p;
    }

    /** How many columns carry when adding {@code a} and {@code b}. */
    static int carries(int a, int b) {
        int carry = 0;
        int count = 0;
        for (int i = 0; i < 5; i++) {
            int s = digit(a, i) + digit(b, i) + carry;
            carry = s >= 10 ? 1 : 0;
            count += carry;
        }
        return count;
    }

    /** Each column added on its own, carries dropped: 4,567 + 2,785 → 6,242. */
    private static int noCarry(int a, int b) {
        int out = 0;
        for (int i = 0; i < 5; i++) {
            out += (digit(a, i) + digit(b, i)) % 10 * pow(i);
        }
        return out;
    }

    /** The places that borrow in {@code a − b}, and how many of those borrows pass through a 0 of {@code a}. */
    static int[] borrows(int a, int b) {
        int borrow = 0;
        int count = 0;
        int throughZero = 0;
        for (int i = 0; i < 5; i++) {
            int top = digit(a, i) - borrow;
            if (borrow == 1 && digit(a, i) == 0) {
                throughZero++;
            }
            borrow = top < digit(b, i) ? 1 : 0;
            count += borrow;
        }
        return new int[] {count, throughZero};
    }

    /** Smaller digit taken from the larger in each column: 5,204 − 3,718 → 2,514. */
    private static int smallerFromLarger(int a, int b) {
        int out = 0;
        for (int i = 0; i < 5; i++) {
            out += Math.abs(digit(a, i) - digit(b, i)) * pow(i);
        }
        return out;
    }

    /** Borrowed ten added in each column, but the next column not made one less. */
    private static int forgotBorrow(int a, int b) {
        int out = 0;
        for (int i = 0; i < 5; i++) {
            int top = digit(a, i);
            out += (top < digit(b, i) ? top + 10 - digit(b, i) : top - digit(b, i)) * pow(i);
        }
        return out;
    }

    /** Borrowing across a zero that is left as 10 instead of becoming 9: one too many in each such place. */
    private static int zeroLeftAsTen(int a, int b) {
        int out = a - b;
        int borrow = 0;
        for (int i = 0; i < 5; i++) {
            if (borrow == 1 && digit(a, i) == 0) {
                out += pow(i);
            }
            int top = digit(a, i) - borrow;
            borrow = top < digit(b, i) ? 1 : 0;
        }
        return out;
    }

    private static int random(int digits, SplittableRandom rng) {
        return between(rng, pow(digits - 1), pow(digits) - 1);
    }

    /** Digits of the two numbers for a difficulty: {4, 4}, {4, 4}, {5, 4}, {5, 5}, {5, 5}. */
    private static int[] sizes(int d) {
        return switch (d) {
            case 1, 2 -> new int[] {4, 4};
            case 3 -> new int[] {5, 4};
            default -> new int[] {5, 5};
        };
    }

    private static Question add(String atom, int d, SplittableRandom rng) {
        int[] size = sizes(d);
        int cap = d == 1 ? 9999 : MAX;
        int a;
        int b;
        while (true) {
            if (atom.equals("align-digits")) {
                a = random(size[0], rng);
                b = random(d <= 2 ? 2 : size[0] - between(rng, 2, 3), rng);
            } else {
                a = random(size[0], rng);
                b = random(size[1], rng);
            }
            if (a + b > cap) {
                continue;
            }
            int c = carries(a, b);
            boolean ok = switch (atom) {
                case "carry-once" -> c == 1;
                case "carry-many" -> c >= (d >= 4 ? 3 : 2);
                default -> c >= 1;
            };
            if (ok) {
                break;
            }
        }
        if (rng.nextBoolean() && !atom.equals("align-digits")) {
            int t = a;
            a = b;
            b = t;
        }
        int answer = a + b;
        Mistakes m = new Mistakes(answer, 0, MAX).add(noCarry(a, b), ErrorTags.FORGOT_CARRY);
        if (atom.equals("align-digits")) {
            int shift = pow(Integer.toString(a).length() - Integer.toString(b).length());
            m.add(a + b * shift, ErrorTags.DIGITS_NOT_ALIGNED);
        }
        return Question.number(atom, n(a) + " + " + n(b) + " = ?", answer, m,
            "Line up the ones under the ones. Add from the ones, and carry a ten to the next place when a column "
                + "makes 10 or more.",
            n(a) + " + " + n(b) + " = " + n(answer) + ". You can check by taking " + n(b) + " away from "
                + n(answer) + ".");
    }

    private static Question subtract(String atom, int d, SplittableRandom rng) {
        int[] size = sizes(d);
        int a;
        int b;
        while (true) {
            a = random(size[0], rng);
            b = random(size[1], rng);
            if (atom.equals("borrow-across-zero")) {
                // Put a 0 in a's tens, hundreds or thousands, so a borrow from the left must pass through it.
                int place = between(rng, 1, Math.min(3, size[0] - 2));
                a -= digit(a, place) * pow(place);
            }
            if (a <= b) {
                continue;
            }
            int[] br = borrows(a, b);
            boolean ok = switch (atom) {
                case "borrow-once" -> br[0] == 1 && !Integer.toString(a).contains("0");
                case "borrow-across-zero" -> br[1] >= 1;
                default -> br[0] >= 1;
            };
            if (ok) {
                break;
            }
        }
        int answer = a - b;
        String sum = n(a) + " − " + n(b);
        if (atom.equals("check-by-adding")) {
            Map<String, String> wrong = new LinkedHashMap<>();
            if (a + b <= MAX) {
                wrong.put(n(a) + " + " + n(b) + " = " + n(a + b), ErrorTags.OPPOSITE_OPERATION);
            }
            if (answer >= b) {
                wrong.put(n(answer) + " − " + n(b) + " = " + n(answer - b), ErrorTags.OPPOSITE_OPERATION);
            }
            if (a + 10 <= MAX) {
                wrong.put(n(answer) + " + " + n(b) + " = " + n(a + 10), ErrorTags.OFF_BY_TEN);
            }
            wrong.put(n(answer) + " + " + n(b) + " = " + n(a - 1), ErrorTags.OFF_BY_ONE);
            String right = n(answer) + " + " + n(b) + " = " + n(a);
            return Question.choice(atom, sum + " = " + n(answer) + ". Which addition checks this answer?", right,
                wrong, "Add the answer to the number you took away. You should get back the number you started with.",
                "Adding back gives " + right + ", so the answer is right.");
        }
        Mistakes m = new Mistakes(answer, 0, MAX).add(smallerFromLarger(a, b), ErrorTags.SMALLER_FROM_LARGER)
            .add(zeroLeftAsTen(a, b), ErrorTags.BORROW_ACROSS_ZERO).add(forgotBorrow(a, b), ErrorTags.FORGOT_BORROW);
        return Question.number(atom, sum + " = ?", answer, m,
            "Subtract from the ones. When the top digit is smaller, borrow 1 from the next place; a 0 you borrow "
                + "through becomes 9.",
            sum + " = " + n(answer) + ". Check: " + n(answer) + " + " + n(b) + " = " + n(a) + ".");
    }
}
