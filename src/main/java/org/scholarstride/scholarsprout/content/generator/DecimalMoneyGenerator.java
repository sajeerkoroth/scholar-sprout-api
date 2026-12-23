package org.scholarstride.scholarsprout.content.generator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.MONEY.DEC}, rupees and paise as decimals for Grade 5 (chapter CORDOVA.MME5.C07). Scope: amounts below
 * ₹1,000, whole paise, prices in steps of 5 paise; totals, change and several things at one price (2 to 6), no
 * dividing. Atoms: {@code paise-to-rupees}, {@code rupees-to-paise} (a whole number, so typed from difficulty 3),
 * {@code bill-total}, {@code change-back}, {@code price-times}. Difficulty: 1 half rupees to ₹10; 2 quarter rupees to
 * ₹20; 3 steps of 5 paise to ₹50; 4 to ₹100; 5 to ₹300.
 */
final class DecimalMoneyGenerator extends ChapterGenerator {

    static final String SKILL = "M.MONEY.DEC";
    private static final List<String> THINGS = List.of("pen", "notebook", "ball", "kite", "toy", "bun", "ruler", "cap");
    private static final List<Integer> NOTES = List.of(10, 20, 50, 100, 200, 500);

    DecimalMoneyGenerator() {
        super("money-decimal", Map.of(SKILL,
            List.of("paise-to-rupees", "rupees-to-paise", "bill-total", "change-back", "price-times")),
            Map.of("paise-to-rupees", "writing paise as rupees",
                "rupees-to-paise", "changing rupees to paise",
                "bill-total", "adding up a bill",
                "change-back", "working out change",
                "price-times", "the price of several things"));
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return pick(rng, d == 1 ? List.of("paise-to-rupees", "rupees-to-paise", "bill-total") : atoms(skill));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "paise-to-rupees" -> toRupees(d, rng);
            case "rupees-to-paise" -> toPaise(d, rng);
            case "bill-total" -> total(d, rng);
            case "change-back" -> change(d, rng);
            default -> times(d, rng);
        };
    }

    /** A price in paise, never whole rupees. */
    private static int price(int d, SplittableRandom rng) {
        int step = d == 1 ? 50 : d == 2 ? 25 : 5;
        int most = List.of(10, 20, 50, 100, 300).get(d - 1);
        return between(rng, 1, most - 1) * 100 + between(rng, 1, 100 / step - 1) * step;
    }

    private static void slips(Map<String, String> wrong, String answer, int paise) {
        Decimals.wrong(wrong, answer, Decimals.rupees(paise + 100), ErrorTags.DEC_PLACE_SLIP);
        Decimals.wrong(wrong, answer, Decimals.rupees(paise + 10), ErrorTags.DEC_PLACE_SLIP);
    }

    private static Question toRupees(int d, SplittableRandom rng) {
        int p = price(d, rng);
        if (d >= 3 && rng.nextBoolean()) {
            p = p / 100 * 100 + 5; // a zero to keep: 1,205 paise
        }
        String answer = Decimals.rupees(p);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (p % 100 < 10) {
            Decimals.wrong(wrong, answer, Decimals.rupees(p / 100 * 100 + p % 100 * 10), ErrorTags.DEC_ZERO_MISSED);
        }
        Decimals.wrong(wrong, answer, "₹" + n(p), ErrorTags.PAISE_RUPEE_MIXED);
        Decimals.wrong(wrong, answer, Decimals.rupees(p * 10), ErrorTags.DEC_POINT_MISPLACED);
        slips(wrong, answer, p);
        return Question.choice("paise-to-rupees", "Which is the same as " + n(p) + " paise?", answer, wrong,
            "Every 100 paise make ₹1. The paise left over go in the two places after the point.",
            n(p) + " paise is " + n(p / 100 * 100) + " paise and " + p % 100 + " paise. That is " + p / 100 + " whole "
                + (p / 100 == 1 ? "rupee" : "rupees") + " and " + p % 100 + " paise: " + answer + ".");
    }

    private static Question toPaise(int d, SplittableRandom rng) {
        int p = price(d, rng);
        Mistakes m = new Mistakes(p, 1, 999_999).add(p * 10, ErrorTags.DEC_POINT_MISPLACED)
            .add(p / 100 + p % 100, ErrorTags.PAISE_RUPEE_MIXED).add(p / 100 * 100, ErrorTags.PART_LEFT_OUT);
        return Question.number("rupees-to-paise", "How many paise make " + Decimals.rupees(p) + "?", p, m,
            "₹1 is the same as 100 paise. Change the rupees first, then add the paise after the point.",
            p / 100 + " × 100 = " + n(p / 100 * 100) + " paise, and " + p % 100 + " more paise make " + n(p) + " paise.");
    }

    private static Question total(int d, SplittableRandom rng) {
        int a = price(d, rng);
        int b;
        do {
            b = price(d, rng);
        } while (b == a);
        String x = pick(rng, THINGS);
        String y;
        do {
            y = pick(rng, THINGS);
        } while (y.equals(x));
        String answer = Decimals.rupees(a + b);
        Map<String, String> wrong = new LinkedHashMap<>();
        if (a % 100 + b % 100 >= 100) {
            Decimals.wrong(wrong, answer, Decimals.rupees(a + b - 100), ErrorTags.FORGOT_CARRY);
        }
        Decimals.wrong(wrong, answer, Decimals.rupees((a / 100 + b / 100) * 100), ErrorTags.PART_LEFT_OUT);
        Decimals.wrong(wrong, answer, Decimals.rupees(Math.abs(a - b)), ErrorTags.OPPOSITE_OPERATION);
        slips(wrong, answer, a + b);
        return Question.choice("bill-total", "A " + x + " costs " + Decimals.rupees(a) + " and a " + y + " costs "
                + Decimals.rupees(b) + ". How much do they cost together?", answer, wrong,
            "Add the paise first. When they reach 100 paise, they make one more rupee.",
            Decimals.rupees(a) + " + " + Decimals.rupees(b) + " = " + answer + ".");
    }

    private static Question change(int d, SplittableRandom rng) {
        int price = price(d, rng);
        List<Integer> enough = NOTES.stream().filter(note -> note * 100 > price).toList();
        int note = d >= 4 && enough.size() > 1 && rng.nextBoolean() ? enough.get(1) : enough.get(0);
        int back = note * 100 - price;
        String answer = Decimals.rupees(back);
        Map<String, String> wrong = new LinkedHashMap<>();
        Decimals.wrong(wrong, answer, Decimals.rupees(back + 100), ErrorTags.FORGOT_BORROW);
        Decimals.wrong(wrong, answer, Decimals.rupees((note - price / 100) * 100), ErrorTags.PART_LEFT_OUT);
        Decimals.wrong(wrong, answer, Decimals.rupees(note * 100 + price), ErrorTags.OPPOSITE_OPERATION);
        slips(wrong, answer, back);
        int next = price / 100 + 1;
        String steps = next == note ? "" : ", and " + "₹" + (note - next) + " more makes ₹" + note;
        return Question.choice("change-back", "You buy a " + pick(rng, THINGS) + " for " + Decimals.rupees(price)
                + " and pay with a ₹" + note + " note. How much change do you get?", answer, wrong,
            "Count up from the price to the next whole rupee, then up to the note.",
            "From " + Decimals.rupees(price) + ", " + (100 - price % 100) + " paise makes ₹" + next + steps
                + ". The change is " + answer + ".");
    }

    private static Question times(int d, SplittableRandom rng) {
        int each = price(Math.min(d, 4), rng);
        int k = between(rng, 2, d <= 2 ? 3 : 6);
        int all = each * k;
        String answer = Decimals.rupees(all);
        Map<String, String> wrong = new LinkedHashMap<>();
        Decimals.wrong(wrong, answer, Decimals.rupees(each / 100 * k * 100 + each % 100), ErrorTags.PART_LEFT_OUT);
        Decimals.wrong(wrong, answer, Decimals.rupees(each + k * 100), ErrorTags.ADD_NOT_MULTIPLY);
        Decimals.wrong(wrong, answer, Decimals.rupees(all - each), ErrorTags.OFF_BY_ONE_GROUP);
        slips(wrong, answer, all);
        return Question.choice("price-times", "One " + pick(rng, THINGS) + " costs " + Decimals.rupees(each) + ". How much do "
                + k + " of them cost?", answer, wrong,
            "Multiply the rupees and the paise. Then change every 100 paise to one more rupee.",
            k + " × ₹" + each / 100 + " = ₹" + n(each / 100 * k) + ", and " + k + " × " + each % 100 + " paise = "
                + n(each % 100 * k) + " paise. Together that is " + answer + ".");
    }
}
