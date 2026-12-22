package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ALG.MISSING}, number sentences with a calculation on both sides (docs#60, chapter NCERT.MM5.C09 O9). One
 * calculation and its answer (8 + ? = 20) belongs to {@link MissingNumberGenerator}, so it is never asked here. Only
 * Grade 5 maps the skill, but the skill map puts it at Grades 2 to 4, so those children get a small Grade 2 version,
 * as {@link EvenOddGenerator} does: + and − only and numbers to 20 (Grade 2 has no ÷ sign, and this skill does not
 * need multiplying first). A request without {@code grade} gets the Grade 2 limits. Every number is a whole number,
 * to 20 (Grade 2) or 100 (Grade 5); there is one missing number, never below 1; divisions are exact.
 * <ul>
 *   <li>{@code true-sentence}: is 8 + 4 = 10 + 3 true, and if not, which side is more? From difficulty 2 also: which
 *       of these sentences is true?</li>
 *   <li>{@code balance-add}, {@code balance-subtract}, {@code balance-multiply}, {@code balance-divide} (the last two
 *       Grade 5 only): the missing number that makes both sides equal, 7 × 6 = ? + 17.</li>
 *   <li>{@code always-sometimes-never} (Grade 5 only): is a statement about the numbers 0, 1, 2, 3 and so on always,
 *       sometimes or never true?</li>
 * </ul>
 */
final class NumberSentenceGenerator extends ChapterGenerator {

    static final String SKILL = "M.ALG.MISSING";
    static final List<String> GRADE2_ATOMS = List.of("true-sentence", "balance-add", "balance-subtract");
    static final List<String> GRADE5_ATOMS = List.of("true-sentence", "balance-add", "balance-subtract",
        "balance-multiply", "balance-divide", "always-sometimes-never");
    static final String TRUE = "True";
    static final String LEFT_MORE = "Not true: the left side is more";
    static final String RIGHT_MORE = "Not true: the right side is more";
    static final String ALWAYS = "Always true";
    static final String SOMETIMES = "Sometimes true";
    static final String NEVER = "Never true";

    /** One side of a number sentence, {@code a op b}; the signs are the ones children see. */
    private record Side(int a, char op, int b) {

        int value() {
            return switch (op) {
                case '+' -> a + b;
                case '−' -> a - b;
                case '×' -> a * b;
                default -> a / b;
            };
        }

        /** The same calculation, or the same two numbers added or multiplied in the other order. */
        boolean sameNumbers(Side o) {
            return op == o.op && (a == o.a && b == o.b || (op == '+' || op == '×') && a == o.b && b == o.a);
        }

        @Override
        public String toString() {
            return a + " " + op + " " + b;
        }
    }

    NumberSentenceGenerator() {
        super("number-sentences", Map.of(SKILL, GRADE5_ATOMS), Map.of(
            "true-sentence", "telling if a number sentence is true",
            "balance-add", "making both sides equal with adding",
            "balance-subtract", "making both sides equal with taking away",
            "balance-multiply", "making both sides equal with multiplying",
            "balance-divide", "making both sides equal with dividing",
            "always-sometimes-never", "deciding if something is always, sometimes or never true"));
    }

    @Override
    public List<Integer> grades(String skill) {
        return List.of(2, 5);
    }

    @Override
    public List<String> atoms(String skill, int grade) {
        return grade >= 5 ? GRADE5_ATOMS : GRADE2_ATOMS;
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pickAtom(skill, 2, d, rng);
    }

    @Override
    protected String pickAtom(String skill, int grade, int d, SplittableRandom rng) {
        if (grade < 5) {
            return d <= 2 ? pick(rng, List.of("true-sentence", "balance-add")) : pick(rng, GRADE2_ATOMS);
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("true-sentence", "balance-add"));
            case 2 -> pick(rng, List.of("balance-add", "balance-subtract", "always-sometimes-never"));
            case 3 -> pick(rng, List.of("true-sentence", "balance-subtract", "balance-multiply",
                "always-sometimes-never"));
            default -> pick(rng, List.of("true-sentence", "balance-multiply", "balance-divide",
                "always-sometimes-never"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return question(skill, 2, atom, d, rng);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, SplittableRandom rng) {
        boolean g5 = grade >= 5;
        return switch (atom) {
            case "true-sentence" -> d >= 2 && rng.nextBoolean() ? whichIsTrue(g5, d, rng) : isItTrue(g5, d, rng);
            case "always-sometimes-never" -> statement(d, rng);
            default -> balance(atom, g5, d, rng);
        };
    }

    private static int max(boolean g5) {
        return g5 ? 100 : 20;
    }

    /** What both sides come to: to 10, 15, then 20 in Grade 2; to 50, then 100 in Grade 5. */
    private static int value(boolean g5, int d, SplittableRandom rng) {
        return g5 ? between(rng, 2, d <= 2 ? 50 : 100) : between(rng, 4, d == 1 ? 10 : d == 2 ? 15 : 20);
    }

    /** A calculation with this sign that comes to {@code v}, or null when there is none within the limits. */
    private static Side side(char op, int v, boolean g5, SplittableRandom rng) {
        switch (op) {
            case '+' -> {
                if (v < 2) {
                    return null;
                }
                int a = between(rng, 1, v - 1);
                return new Side(a, op, v - a);
            }
            case '−' -> {
                int most = Math.min(max(g5) - v, g5 ? 40 : 10);
                if (most < 1) {
                    return null;
                }
                int b = between(rng, 1, most);
                return new Side(v + b, op, b);
            }
            case '×' -> {
                List<Side> facts = new ArrayList<>();
                for (int a = 2; a <= 10; a++) {
                    if (v % a == 0 && v / a >= 2 && v / a <= 10) {
                        facts.add(new Side(a, op, v / a));
                    }
                }
                return facts.isEmpty() ? null : pick(rng, facts);
            }
            default -> {
                if (v < 2 || v > 10) {
                    return null;
                }
                int b = between(rng, 2, 10);
                return new Side(v * b, op, b);
            }
        }
    }

    // Is it true?

    /** Two sides, equal or not; {@code trap}: the second side starts with the first side's answer (8 + 4 = 12 + 3). */
    private record Sentence(Side left, Side right, boolean trap) {

        boolean isTrue() {
            return left.value() == right.value();
        }

        String wrongTag() {
            return trap ? ErrorTags.EQUALS_AS_ANSWER : ErrorTags.SIDES_NOT_EQUAL;
        }

        String worked() {
            return left + " = " + left.value() + " and " + right + " = " + right.value();
        }

        @Override
        public String toString() {
            return left + " = " + right;
        }
    }

    /** The signs of the two sides, by difficulty. */
    private static String judgedSigns(boolean g5, int d, SplittableRandom rng) {
        if (!g5) {
            return d <= 2 ? "++" : pick(rng, List.of("++", "+−", "−−"));
        }
        return switch (d) {
            case 1 -> pick(rng, List.of("++", "+−"));
            case 2, 3 -> pick(rng, List.of("×+", "×−", "+−"));
            default -> pick(rng, List.of("×+", "×−", "××", "÷+", "÷−", "÷×"));
        };
    }

    private static Sentence sentence(boolean isTrue, boolean g5, int d, SplittableRandom rng) {
        while (true) {
            String signs = judgedSigns(g5, d, rng);
            int v = value(g5, d, rng);
            Side first = side(signs.charAt(0), v, g5, rng);
            if (first == null) {
                continue;
            }
            char op = signs.charAt(1);
            Side second;
            boolean trap = !isTrue && (op == '+' || op == '−') && rng.nextInt(3) == 0;
            if (trap) {
                second = new Side(v, op, between(rng, 1, g5 ? 20 : 9));
            } else {
                int gap = isTrue ? 0 : (rng.nextBoolean() ? 1 : -1) * pick(rng, g5 ? List.of(1, 2, 3, 10)
                    : List.of(1, 2, 3));
                if (v + gap < 1 || v + gap > max(g5)) {
                    continue;
                }
                second = side(op, v + gap, g5, rng);
            }
            if (second == null || second.value() < 1 || second.value() > max(g5) || first.equals(second)) {
                continue;
            }
            return !trap && rng.nextBoolean() ? new Sentence(second, first, false) : new Sentence(first, second, trap);
        }
    }

    private static Question isItTrue(boolean g5, int d, SplittableRandom rng) {
        Sentence s = sentence(rng.nextInt(5) < 2, g5, d, rng);
        int left = s.left().value();
        int right = s.right().value();
        String answer = left == right ? TRUE : left > right ? LEFT_MORE : RIGHT_MORE;
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(TRUE, s.wrongTag());
        wrong.put(LEFT_MORE, s.isTrue() ? ErrorTags.SIDES_NOT_EQUAL : ErrorTags.OPPOSITE_COMPARISON);
        wrong.put(RIGHT_MORE, s.isTrue() ? ErrorTags.SIDES_NOT_EQUAL : ErrorTags.OPPOSITE_COMPARISON);
        String stem = "Is this number sentence true? " + s;
        return Question.choice("true-sentence", stem, answer, wrong,
            "Work out each side on its own, then compare the two answers.",
            s.worked() + (s.isTrue() ? ", so both sides are equal." : ", so the " + (left > right ? "left" : "right")
                + " side is more.")).readAs(spoken(stem));
    }

    private static Question whichIsTrue(boolean g5, int d, SplittableRandom rng) {
        Sentence right = sentence(true, g5, d, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        while (wrong.size() < 3) {
            Sentence s = sentence(false, g5, d, rng);
            wrong.putIfAbsent(s.toString(), s.wrongTag());
        }
        return Question.choice("true-sentence", "Which number sentence is true?", right.toString(), wrong,
            "Work out the two sides of each sentence. In a true one, both sides come to the same number.",
            right.worked() + ", so both sides are equal.");
    }

    // The missing number

    /** The sign of the side worked out first, then the sign of the side with the missing number. */
    private static String balanceSigns(String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "balance-add" -> "++";
            case "balance-subtract" -> pick(rng, d <= 2 ? List.of("+−", "−+") : List.of("+−", "−+", "−−"));
            case "balance-multiply" -> pick(rng, d <= 2 ? List.of("×+") : d == 3 ? List.of("×+", "×−")
                : d == 4 ? List.of("×−", "××") : List.of("+×", "−×", "××"));
            default -> pick(rng, d <= 2 ? List.of("÷+") : d == 3 ? List.of("÷+", "÷−")
                : d == 4 ? List.of("÷−", "÷×", "+÷") : List.of("+÷", "−÷", "÷÷"));
        };
    }

    private static Question balance(String atom, boolean g5, int d, SplittableRandom rng) {
        Side known;
        Side open;
        int v;
        do {
            String signs = balanceSigns(atom, d, rng);
            v = value(g5, d, rng);
            known = side(signs.charAt(0), v, g5, rng);
            open = side(signs.charAt(1), v, g5, rng);
        } while (known == null || open == null || known.sameNumbers(open));
        boolean first = rng.nextBoolean(); // the missing number is the first or the second of its side
        int answer = first ? open.a() : open.b();
        int c = first ? open.b() : open.a();
        Mistakes m = new Mistakes(answer, 0, max(g5)).add(v, ErrorTags.EQUALS_AS_ANSWER);
        String step = switch (open.op()) {
            case '+' -> {
                m.add(v + c, ErrorTags.OPPOSITE_OPERATION);
                yield v + " − " + c;
            }
            case '−' -> {
                m.add(first ? v - c : v + c, ErrorTags.OPPOSITE_OPERATION);
                yield first ? v + " + " + c : c + " − " + v;
            }
            case '×' -> {
                m.add(v - c, ErrorTags.SUBTRACTED_NOT_SHARED);
                yield v + " ÷ " + c;
            }
            default -> {
                m.add(first ? v + c : c - v, first ? ErrorTags.ADD_NOT_MULTIPLY : ErrorTags.SUBTRACTED_NOT_SHARED);
                yield first ? v + " × " + c : c + " ÷ " + v;
            }
        };
        String gap = first ? "? " + open.op() + " " + c : c + " " + open.op() + " ?";
        String sentence = d >= 3 && rng.nextBoolean() ? gap + " = " + known : known + " = " + gap;
        String stem = "Make both sides equal: " + sentence;
        return Question.number(atom, stem, answer, m,
            "First work out the side with no missing number. The other side must come to the same number.",
            known + " = " + v + ", so the other side must make " + v + " too. " + step + " = " + answer
                + ", so the missing number is " + answer + ".").readAs(spoken(stem));
    }

    /** The stem read aloud: every sign as a word and the missing number as "what number". */
    private static String spoken(String stem) {
        return stem.replace(" ? ", " what number ").replaceAll(" \\?$", " what number").replace(" + ", " plus ")
            .replace(" − ", " minus ").replace(" × ", " times ").replace(" ÷ ", " divided by ")
            .replace(" = ", " equals ");
    }

    // Always, sometimes or never true

    /** A statement about any whole number, 0 and 1 included, and why it is always, sometimes or never true. */
    private record Statement(int level, String answer, String text, String why) {
    }

    /**
     * Statements of three levels: small sums; multiplying, order and odd or even; and the ones where only 0 or 1
     * breaks the pattern. None needs a number below 0, a remainder or a division by 0.
     */
    private static List<Statement> statements(SplittableRandom rng) {
        int k = between(rng, 2, 20);
        int f = between(rng, 2, 10);
        int even = 2 * between(rng, 1, 5);
        int odd = 2 * between(rng, 1, 4) + 1;
        int times = between(rng, 2, 10);
        int over = between(rng, k, 50);
        int under = between(rng, 0, k - 1);
        String add = "When you add " + k + " to a number, the answer is ";
        String multiply = "When you multiply a number by ";
        String start = "the number you started with.";
        int makesEven = k % 2 == 0 ? 2 : 1;
        int makesOdd = 3 - makesEven;
        return List.of(
            new Statement(1, ALWAYS, add + "bigger than " + start,
                "Adding " + k + " makes any number bigger by " + k + ", even 0: 0 + " + k + " = " + k + "."),
            new Statement(1, ALWAYS, "When you add " + k + " to a number and then take " + k + " away, you get back "
                + start, "Taking " + k + " away undoes adding " + k + ", whatever number you start with."),
            new Statement(1, ALWAYS, multiply + "1, the answer is " + start,
                "1 group of any number is just that number: 7 × 1 = 7 and 0 × 1 = 0."),
            new Statement(1, SOMETIMES, add + "more than " + over + ".",
                over + " + " + k + " = " + (over + k) + " is more than " + over + ", but 0 + " + k + " = " + k
                    + " is not."),
            new Statement(1, SOMETIMES, multiply + f + ", the answer is " + f * times + ".",
                "It works for " + times + ", because " + times + " × " + f + " = " + f * times
                    + ", but not for 1, because 1 × " + f + " = " + f + "."),
            new Statement(1, NEVER, add + "smaller than " + start,
                "Adding " + k + " makes any number bigger by " + k + ", so it can't get smaller."),
            new Statement(1, NEVER, add + under + ".",
                "The smallest answer comes from 0: 0 + " + k + " = " + k + ", and that is already more than " + under
                    + "."),
            new Statement(2, ALWAYS, "When you take a number away from itself, the answer is 0.",
                "Taking all of it away leaves nothing: 7 − 7 = 0 and 0 − 0 = 0."),
            new Statement(2, ALWAYS, "When you add two numbers in the other order, the answer stays the same.",
                "Both ways join the same two numbers: 3 + 5 = 8 and 5 + 3 = 8."),
            new Statement(2, ALWAYS, "When you multiply two numbers in the other order, the answer stays the same.",
                "Turn 3 rows of 5 and you see 5 rows of 3: 3 × 5 = 15 and 5 × 3 = 15."),
            new Statement(2, SOMETIMES, add + "an even number.",
                makesEven + " + " + k + " = " + (makesEven + k) + " is even, but " + makesOdd + " + " + k + " = "
                    + (makesOdd + k) + " is odd."),
            new Statement(2, SOMETIMES, multiply + odd + ", the answer is an even number.",
                "2 × " + odd + " = " + 2 * odd + " is even, but 1 × " + odd + " = " + odd + " is odd."),
            new Statement(2, NEVER, multiply + even + ", the answer is an odd number.",
                even + " is even, so any number of groups of " + even + " can be put in pairs with none left over."),
            new Statement(2, NEVER, multiply + "10, the answer ends in 5.",
                "Every answer is a number of tens, so it ends in 0: 1 × 10 = 10, 2 × 10 = 20, 3 × 10 = 30."),
            new Statement(3, ALWAYS, multiply + even + ", the answer is an even number.",
                even + " is even, so groups of " + even + " always make pairs with none left over. 0 × " + even
                    + " = 0 is even too."),
            new Statement(3, ALWAYS, multiply + "0, the answer is 0.",
                "Groups of nothing make nothing: 7 × 0 = 0 and 0 × 0 = 0."),
            new Statement(3, ALWAYS, "When you divide a number by 1, the answer is " + start,
                "Sharing with 1 person gives that person all of it: 7 ÷ 1 = 7 and 0 ÷ 1 = 0."),
            new Statement(3, SOMETIMES, multiply + f + ", the answer is bigger than " + start,
                "3 × " + f + " = " + 3 * f + " is bigger than 3, but 0 × " + f + " = 0 is not bigger than 0."),
            new Statement(3, SOMETIMES, "When you multiply two numbers, the answer is bigger than both of them.",
                "3 × 4 = 12 is bigger than both numbers, but 1 × 4 = 4 is not bigger than 4."),
            new Statement(3, SOMETIMES, "When you add two numbers, the answer is bigger than both of them.",
                "3 + 4 = 7 is bigger than both numbers, but 0 + 4 = 4 is not bigger than 4."),
            new Statement(3, SOMETIMES, "When you multiply a number by itself, the answer is " + start,
                "It works for 0 and 1, because 1 × 1 = 1, but not for 2, because 2 × 2 = 4."),
            new Statement(3, NEVER, "When you divide a number by 1, the answer is smaller than " + start,
                "Sharing with 1 person gives that person all of it: 7 ÷ 1 = 7. It never gets smaller."),
            new Statement(3, NEVER, "When you add " + k + " to a number and then take " + k
                + " away, the answer is bigger than " + start,
                "Taking " + k + " away undoes adding " + k + ", so you are back where you started."));
    }

    private static Question statement(int d, SplittableRandom rng) {
        String answer = pick(rng, List.of(ALWAYS, SOMETIMES, NEVER));
        int low = d <= 3 ? 1 : 2;
        int high = d <= 2 ? 1 : d == 3 ? 2 : 3;
        Statement s = pick(rng, statements(rng).stream()
            .filter(x -> x.answer().equals(answer) && x.level() >= low && x.level() <= high).toList());
        Map<String, String> wrong = new LinkedHashMap<>();
        for (String o : List.of(ALWAYS, SOMETIMES, NEVER)) {
            wrong.put(o, answer.equals(SOMETIMES) ? ErrorTags.ONE_CASE_AS_RULE
                : o.equals(SOMETIMES) ? ErrorTags.RULE_SEEN_AS_SOMETIMES : ErrorTags.STATEMENT_REVERSED);
        }
        return Question.choice("always-sometimes-never", "Numbers here are 0, 1, 2, 3 and so on. Is this always, "
                + "sometimes or never true? " + s.text(), answer, wrong,
            "Try it with 0, with 1 and with some bigger numbers. Does it work every time, only for some, or not at "
                + "all?", s.why()).offeringAll();
    }
}
