package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

/**
 * Money to ₹100 (chapter NCERT.JM2.C10). Scope: whole rupees up to ₹100; paise only to make ₹1, never rupees and
 * paise together; adding and taking away within 100, repeated addition for several things at one price. Skills and
 * atoms:
 * <ul>
 *   <li>{@code M.MONEY.COUNT}: {@code count-money} (how much is a ₹10 note, two ₹5 coins and a ₹2 coin?),
 *       {@code paise-to-rupee} (how many 50 paise coins make ₹1?). Naming a coin or note needs pictures, so it is
 *       left to static items. Difficulty: 1 two equal coins to ₹20; 2 two or three coins to ₹30, or paise;
 *       3 three coins and notes to ₹50; 4 three or four to ₹100, or paise; 5 four or five to ₹100.</li>
 *   <li>{@code M.MONEY.BILLS}: {@code total-cost}, {@code money-left}, {@code more-needed}. Difficulty: 1 two
 *       prices to ₹20; 2 two prices or money left to ₹50, no regrouping; 3 several at one price, money left or
 *       more needed, no regrouping; 4 the same with one regrouping; 5 three prices, or any of them.</li>
 * </ul>
 */
final class MoneyGenerator extends ChapterGenerator {

    static final String COUNT = "M.MONEY.COUNT";
    static final String BILLS = "M.MONEY.BILLS";
    private static final List<Integer> COINS = List.of(1, 2, 5, 10, 20);
    private static final List<Integer> NOTES = List.of(10, 20, 50);
    private static final List<String> WORDS = List.of("", "a", "two", "three", "four", "five");
    private static final List<String> THINGS = List.of("balloon", "kite", "toy car", "ball", "spinning top",
        "whistle", "cap", "ride ticket");

    MoneyGenerator() {
        super("money-100", Map.of(
            COUNT, List.of("count-money", "paise-to-rupee"),
            BILLS, List.of("total-cost", "money-left", "more-needed")), Map.of(
            "count-money", "counting money", "paise-to-rupee", "paise in a rupee",
            "total-cost", "adding up prices", "money-left", "money left after shopping",
            "more-needed", "how much more money is needed"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(COUNT)) {
            return d == 2 || d == 4 ? pick(rng, List.of("count-money", "paise-to-rupee")) : "count-money";
        }
        return switch (d) {
            case 1 -> "total-cost";
            case 2 -> pick(rng, List.of("total-cost", "money-left"));
            default -> pick(rng, List.of("total-cost", "money-left", "more-needed"));
        };
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "count-money" -> countMoney(d, rng);
            case "paise-to-rupee" -> paise(rng);
            case "total-cost" -> totalCost(d, rng);
            default -> difference(atom, d, rng);
        };
    }

    private record Piece(int value, boolean note) {
    }

    private static Question countMoney(int d, SplittableRandom rng) {
        List<Piece> pieces;
        int total;
        do {
            pieces = new ArrayList<>();
            if (d == 1) {
                Piece coin = new Piece(pick(rng, List.of(1, 2, 5, 10)), false);
                pieces.add(coin);
                pieces.add(coin);
            } else {
                int n = switch (d) {
                    case 2 -> between(rng, 2, 3);
                    case 3 -> 3;
                    case 4 -> between(rng, 3, 4);
                    default -> between(rng, 4, 5);
                };
                for (int i = 0; i < n; i++) {
                    boolean note = d >= 3 && rng.nextInt(3) == 0;
                    pieces.add(note ? new Piece(pick(rng, NOTES), true)
                        : new Piece(pick(rng, d == 2 ? List.of(1, 2, 5, 10) : COINS), false));
                }
            }
            total = pieces.stream().mapToInt(Piece::value).sum();
        } while (total > (d == 1 ? 20 : d == 2 ? 30 : d == 3 ? 50 : 100));
        int smallest = pieces.stream().mapToInt(Piece::value).min().orElseThrow();
        int largest = pieces.stream().mapToInt(Piece::value).max().orElseThrow();
        Mistakes m = new Mistakes(total, 0, 100).add(pieces.size(), ErrorTags.COUNTED_COINS_NOT_VALUE)
            .add(total - smallest, ErrorTags.MISSED_AN_ITEM).add(total - largest, ErrorTags.MISSED_AN_ITEM);
        return Question.number("count-money", "A purse has " + describe(pieces) + ". How much money is in the purse?",
            total, m, "Add the value of each coin and note, starting with the biggest.",
            "Add the values: " + String.join(" + ", pieces.stream().map(p -> "₹" + p.value()).sorted(Comparator.comparingInt((String v) -> Integer.parseInt(v.substring(1))).reversed()).toList()) + " = ₹" + total
                + ".");
    }

    /** {@code a ₹10 note, two ₹5 coins and a ₹2 coin}: biggest first, notes before coins of the same value. */
    private static String describe(List<Piece> pieces) {
        TreeMap<Integer, Integer> counts = new TreeMap<>();
        for (Piece p : pieces) {
            counts.merge(-(p.value() * 2 + (p.note() ? 1 : 0)), 1, Integer::sum);
        }
        List<String> parts = new ArrayList<>();
        counts.forEach((key, n) -> {
            int code = -key;
            String kind = code % 2 == 1 ? "note" : "coin";
            parts.add(WORDS.get(n) + " ₹" + (code / 2) + " " + kind + (n == 1 ? "" : "s"));
        });
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    private static Question paise(SplittableRandom rng) {
        if (rng.nextInt(4) == 0) {
            Mistakes m = new Mistakes(100, 0, 100).add(10, ErrorTags.PAISE_RUPEE_MIXED)
                .add(1, ErrorTags.PAISE_RUPEE_MIXED).add(50, ErrorTags.PAISE_RUPEE_MIXED);
            return Question.number("paise-to-rupee", "How many paise make ₹1?", 100, m,
                "Two 50 paise coins make one rupee.", "100 paise make ₹1.");
        }
        int coin = pick(rng, List.of(50, 25, 20));
        int answer = 100 / coin;
        Mistakes m = new Mistakes(answer, 0, 100).add(coin, ErrorTags.PAISE_RUPEE_MIXED)
            .add(100, ErrorTags.PAISE_RUPEE_MIXED).add(answer + 1, ErrorTags.OFF_BY_ONE)
            .add(answer - 1, ErrorTags.OFF_BY_ONE);
        return Question.number("paise-to-rupee", "How many " + coin + " paise coins make ₹1?", answer, m,
            "100 paise make ₹1. Count on in steps of the coin until you reach 100 paise.",
            answer + " coins of " + coin + " paise make " + (answer * coin) + " paise, which is ₹1.");
    }

    private static Question totalCost(int d, SplittableRandom rng) {
        List<String> things = new ArrayList<>(THINGS);
        MulFacts69Generator.shuffle(things, rng);
        if (d == 3) {
            String thing = things.get(0);
            int n = between(rng, 2, 5);
            int price;
            do {
                price = between(rng, 2, 30);
            } while (price * n > 99);
            int answer = price * n;
            Mistakes m = new Mistakes(answer, 0, 100).add(price * (n - 1), ErrorTags.OFF_BY_ONE_GROUP)
                .add(price * (n + 1), ErrorTags.OFF_BY_ONE_GROUP).add(price + n, ErrorTags.ADD_NOT_MULTIPLY);
            return Question.number("total-cost", "One " + thing + " costs ₹" + price + ". How much do " + n + " "
                    + thing + "s cost?", answer, m, "Add the same price again for each one you buy.",
                String.join(" + ", Collections.nCopies(n, "₹" + price)) + " = ₹" + answer + ".");
        }
        int count = d == 5 ? 3 : 2;
        int limit = d == 1 ? 20 : d == 2 ? 50 : 99;
        List<Integer> prices;
        int total;
        boolean carries;
        do {
            prices = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                prices.add(between(rng, 2, limit / count + 10));
            }
            total = prices.stream().mapToInt(Integer::intValue).sum();
            carries = prices.stream().mapToInt(p -> p % 10).sum() >= 10;
        } while (total > limit || (d == 2 && carries) || (d == 4 && !carries));
        Mistakes m = new Mistakes(total, 0, 100).add(total - prices.get(count - 1), ErrorTags.MISSED_AN_ITEM);
        if (carries) {
            m.add(total - 10, ErrorTags.FORGOT_CARRY);
        }
        if (count == 2) {
            m.add(Math.abs(prices.get(0) - prices.get(1)), ErrorTags.OPPOSITE_OPERATION);
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            parts.add(article(things.get(i)) + " " + things.get(i) + " costs ₹" + prices.get(i));
        }
        String list = count == 2 ? parts.get(0) + " and " + parts.get(1)
            : parts.get(0) + ", " + parts.get(1) + " and " + parts.get(2);
        String sentence = Character.toUpperCase(list.charAt(0)) + list.substring(1);
        return Question.number("total-cost", sentence + ". What is the total cost?", total, m,
            "Add all the prices together.",
            String.join(" + ", prices.stream().map(p -> "₹" + p).toList()) + " = ₹" + total + ".");
    }

    private static Question difference(String atom, int d, SplittableRandom rng) {
        int limit = d <= 2 ? 50 : 99;
        Boolean regroup = d == 5 ? null : d == 4;
        int a;
        int b;
        do {
            a = between(rng, 10, limit);
            b = between(rng, 2, a - 1);
        } while (regroup != null && (a % 10 < b % 10) != regroup);
        int answer = a - b;
        Mistakes m = new Mistakes(answer, 0, 100).add(a + b, ErrorTags.OPPOSITE_OPERATION);
        if (a % 10 < b % 10) {
            m.add(10 * (a / 10 - b / 10) + (b % 10 - a % 10), ErrorTags.SMALLER_FROM_LARGER)
                .add(answer + 10, ErrorTags.FORGOT_BORROW);
        }
        String thing = pick(rng, THINGS);
        if (atom.equals("money-left")) {
            return Question.number(atom, "You have ₹" + a + ". You buy " + article(thing) + " " + thing + " for ₹" + b
                    + ". How much money is left?", answer, m, "Take the price away from the money you have.",
                "₹" + a + " − ₹" + b + " = ₹" + answer + " left.");
        }
        return Question.number(atom, article(thing).substring(0, 1).toUpperCase() + article(thing).substring(1) + " "
                + thing + " costs ₹" + a + ". You have ₹" + b + ". How much more money do you need?", answer, m,
            "Count up from the money you have to the price, or take away.",
            "₹" + a + " − ₹" + b + " = ₹" + answer + " more.");
    }

    private static String article(String thing) {
        return "aeiou".indexOf(thing.charAt(0)) >= 0 ? "an" : "a";
    }
}
