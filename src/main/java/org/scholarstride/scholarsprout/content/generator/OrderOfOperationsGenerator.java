package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * {@code M.MULDIV.ORDER}, the order of operations for Grade 5 (chapter CORDOVA.MME5.C03, docs#117). Scope: two to four
 * signs, no brackets, whole numbers up to 999 at every step. No sum adds after it subtracts: a child who learnt
 * "divide, multiply, add, subtract" word by word would get 10 − 4 + 3 wrong. Atoms: {@code two-signs} (7 + 6 × 4),
 * {@code three-signs} (30 + 4 × 5 − 8, or 6 × 4 + 10 ÷ 2) and {@code four-signs} (40 + 36 ÷ 4 − 5 × 2).
 */
final class OrderOfOperationsGenerator extends ChapterGenerator {

    static final String SKILL = "M.MULDIV.ORDER";
    private static final int MOST = 999;
    private static final String HINT = "Multiply and divide first. Then add and subtract, from left to right.";

    OrderOfOperationsGenerator() {
        super("order-of-operations", Map.of(SKILL, List.of("two-signs", "three-signs", "four-signs")),
            Map.of("two-signs", "which part of a sum to work out first",
                "three-signs", "the order of working in a sum with three signs",
                "four-signs", "the order of working in a sum with four signs"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, switch (d) {
            case 1 -> atoms(skill).subList(0, 1);
            case 2, 3 -> atoms(skill).subList(0, 2);
            default -> atoms(skill).subList(1, 3);
        });
    }

    /** A plain number ({@code op} is 0), a product or a quotient. */
    private record Term(int a, char op, int b) {

        int value() {
            return op == '×' ? a * b : op == '÷' ? a / b : a;
        }

        String text() {
            return op == 0 ? n(a) : n(a) + " " + op + " " + n(b);
        }
    }

    /** Terms joined by + and −, every + before the first −. */
    private record Sum(List<Term> terms, int pluses) {

        /** The sign before term {@code i}, for i from 1. */
        char sign(int i) {
            return i <= pluses ? '+' : '−';
        }

        int value() {
            return total(terms.size());
        }

        /** The value of the first {@code count} terms. */
        int total(int count) {
            int total = terms.getFirst().value();
            for (int i = 1; i < count; i++) {
                total = apply(total, sign(i), terms.get(i).value()).orElseThrow();
            }
            return total;
        }

        String text() {
            StringBuilder out = new StringBuilder(terms.getFirst().text());
            for (int i = 1; i < terms.size(); i++) {
                out.append(' ').append(sign(i)).append(' ').append(terms.get(i).text());
            }
            return out.toString();
        }

        /** Mistake: every sign in turn from left to right. Empty when a step does not come out whole or goes below 0. */
        OptionalInt leftToRight() {
            OptionalInt total = OptionalInt.of(terms.getFirst().value());
            for (int i = 1; i < terms.size() && total.isPresent(); i++) {
                Term t = terms.get(i);
                total = apply(total.getAsInt(), sign(i), t.a());
                if (t.op() != 0 && total.isPresent()) {
                    total = apply(total.getAsInt(), t.op(), t.b());
                }
            }
            return total;
        }

        /** Mistake: adding and subtracting before multiplying and dividing. Empty as for {@link #leftToRight}. */
        OptionalInt addingFirst() {
            // The numbers between two × or ÷ signs are joined first: 7 + 6 × 4 − 1 becomes 13 × 3.
            List<Integer> groups = new ArrayList<>();
            List<Character> between = new ArrayList<>();
            OptionalInt group = OptionalInt.of(terms.getFirst().a());
            for (int i = 0; i < terms.size(); i++) {
                Term t = terms.get(i);
                if (i > 0) {
                    group = apply(group.getAsInt(), sign(i), t.a());
                }
                if (group.isEmpty()) {
                    return group;
                }
                if (t.op() != 0) {
                    groups.add(group.getAsInt());
                    between.add(t.op());
                    group = OptionalInt.of(t.b());
                }
            }
            groups.add(group.getAsInt());
            OptionalInt total = OptionalInt.of(groups.getFirst());
            for (int i = 0; i < between.size() && total.isPresent(); i++) {
                total = apply(total.getAsInt(), between.get(i), groups.get(i + 1));
            }
            return total;
        }
    }

    private static OptionalInt apply(int a, char op, int b) {
        return switch (op) {
            case '+' -> OptionalInt.of(a + b);
            case '−' -> a < b ? OptionalInt.empty() : OptionalInt.of(a - b);
            case '×' -> OptionalInt.of(a * b);
            default -> b == 0 || a % b != 0 ? OptionalInt.empty() : OptionalInt.of(a / b);
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        // Now and then working from left to right is right too (6 × 4 + 7), so that a child looks at the signs.
        boolean anyOrder = rng.nextInt(5) == 0;
        while (true) {
            Sum sum = sum(atom, d, rng);
            if (!inRange(sum)) {
                continue;
            }
            int answer = sum.value();
            OptionalInt left = sum.leftToRight();
            if (!anyOrder && left.isPresent() && left.getAsInt() == answer) {
                continue;
            }
            return ask(atom, sum, answer, d);
        }
    }

    private static Sum sum(String atom, int d, SplittableRandom rng) {
        int count = switch (atom) {
            case "two-signs" -> 2;
            case "three-signs" -> between(rng, 2, 3);
            default -> 3;
        };
        // Signs: count − 1 between the terms, the others inside them.
        int inside = switch (atom) {
            case "two-signs" -> 1;
            case "three-signs" -> 4 - count;
            default -> 2;
        };
        List<Boolean> joined = new ArrayList<>(IntStream.range(0, count).mapToObj(i -> i < inside).toList());
        MulFacts69Generator.shuffle(joined, rng);
        return new Sum(joined.stream().map(j -> j ? joined(d, rng) : new Term(between(rng, 2,
            List.of(20, 40, 60, 100, 200).get(d - 1)), (char) 0, 0)).toList(), rng.nextInt(count));
    }

    /** A product or an exact quotient. */
    private static Term joined(int d, SplittableRandom rng) {
        int a = between(rng, 2, List.of(6, 10, 12, 20, 25).get(d - 1));
        int b = between(rng, 2, List.of(6, 9, 9, 10, 12).get(d - 1));
        return rng.nextBoolean() ? new Term(a, '×', b) : new Term(a * b, '÷', b);
    }

    /** Every step stays from 0 to 999, and the answer is 2 or more. */
    private static boolean inRange(Sum sum) {
        int total = sum.terms().getFirst().value();
        for (int i = 1; i < sum.terms().size(); i++) {
            OptionalInt next = apply(total, sum.sign(i), sum.terms().get(i).value());
            if (next.isEmpty() || next.getAsInt() > MOST) {
                return false;
            }
            total = next.getAsInt();
        }
        return total >= 2;
    }

    private static Question ask(String atom, Sum sum, int answer, int d) {
        Mistakes m = new Mistakes(answer, 1, 9_999);
        sum.leftToRight().ifPresent(x -> m.add(x, ErrorTags.ORDER_NOT_FOLLOWED));
        sum.addingFirst().ifPresent(x -> m.add(x, ErrorTags.ORDER_NOT_FOLLOWED));
        // With options to choose from, the mistakes above must not lose their place to the ones below.
        int enough = d == 1 ? 2 : d == 2 ? 3 : Integer.MAX_VALUE;
        int last = sum.terms().size() - 1;
        int before = sum.total(last);
        if (m.specificCount() < enough) {
            apply(before, sum.sign(last) == '+' ? '−' : '+', sum.terms().get(last).value())
                .ifPresent(x -> m.add(x, ErrorTags.OPPOSITE_OPERATION));
        }
        if (m.specificCount() < enough) {
            m.add(before, ErrorTags.PART_LEFT_OUT);
        }
        String stem = sum.text() + " = ?";
        return Question.number(atom, stem, answer, m, HINT, working(sum))
            .readAs(Question.spoken(stem.replace(" ÷ ", " divided by ")));
    }

    /** {@code Multiply and divide first: 36 ÷ 4 = 9 and 5 × 2 = 10. That leaves 40 + 9 − 10. 40 + 9 = 49. 49 − 10 = 39.} */
    private static String working(Sum sum) {
        List<Term> joined = sum.terms().stream().filter(t -> t.op() != 0).toList();
        boolean times = joined.stream().anyMatch(t -> t.op() == '×');
        boolean divide = joined.stream().anyMatch(t -> t.op() == '÷');
        Sum left = new Sum(sum.terms().stream().map(t -> new Term(t.value(), (char) 0, 0)).toList(), sum.pluses());
        StringBuilder out = new StringBuilder(times && divide ? "Multiply and divide" : times ? "Multiply" : "Divide")
            .append(" first: ").append(joined.stream().map(t -> t.text() + " = " + n(t.value()))
                .collect(Collectors.joining(" and "))).append(". That leaves ").append(left.text()).append('.');
        for (int i = 1; i < left.terms().size(); i++) {
            out.append(' ').append(n(left.total(i))).append(' ').append(left.sign(i)).append(' ')
                .append(left.terms().get(i).text()).append(" = ").append(n(left.total(i + 1))).append('.');
        }
        return out.toString();
    }
}
