package org.scholarstride.scholarsprout.content.generator;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * {@code M.ADDSUB.WORD1}, one-step addition and subtraction stories (chapters NCERT.JM2.C06 and C10). Scope:
 * numbers within 0–99, one step only; money in whole rupees within ₹100. Contexts come from the cards (festival
 * diyas, cricket runs, a bus, marbles, money at a fair); characters are animals, never children's names. Each story
 * gives its two numbers in order: the first is always the bigger one in take-away and compare stories. Atoms:
 * {@code story-add}, {@code story-sub}, {@code story-compare} (how many more). By difficulty:
 * <ol>
 *   <li>add or take away within 20</li>
 *   <li>add or take away within 50, no regrouping</li>
 *   <li>any of the three within 99, no regrouping</li>
 *   <li>any of the three within 99, with one regrouping</li>
 *   <li>any of the three within 99</li>
 * </ol>
 */
final class AddSubStoryGenerator extends ChapterGenerator {

    static final String SKILL = "M.ADDSUB.WORD1";
    static final List<String> ATOMS = List.of("story-add", "story-sub", "story-compare");

    private static final String FESTIVAL = "NCERT.JM2.C06";
    private static final String FAIR = "NCERT.JM2.C10";

    private static final List<String> ADD = List.of(
        "A shop sold %d diyas in the morning and %d diyas in the evening. How many diyas did it sell in all?",
        "A team scored %d runs and then %d more runs. How many runs did the team score in all?",
        "A bus has %d passengers. %d more get on. How many passengers are on the bus now?",
        "A rabbit has %d marbles and a squirrel gives it %d more. How many marbles does the rabbit have now?",
        "A ride costs ₹%d and a snack costs ₹%d. How much do they cost together?");
    private static final List<String> SUB = List.of(
        "A shop had %d diyas. It sold %d of them. How many diyas are left?",
        "A bus has %d passengers. %d get off. How many passengers are still on the bus?",
        "A jar has %d marbles. %d marbles are taken out. How many marbles are in the jar now?",
        "You have ₹%d. You spend ₹%d at the fair. How much money is left?");
    private static final List<String> COMPARE = List.of(
        "A rabbit has %d carrots and a goat has %d carrots. How many more carrots does the rabbit have?",
        "One team scored %d runs and the other team scored %d runs. How many more runs did the first team score?",
        "A toy costs ₹%d. You have ₹%d. How much more money do you need?");

    AddSubStoryGenerator() {
        super("addsub-story", Map.of(SKILL, ATOMS), Map.of(
            "story-add", "adding stories", "story-sub", "take-away stories",
            "story-compare", "how-many-more stories"));
    }

    /** Both chapters have all three kinds of story; C10's are about money only (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return Map.of(FESTIVAL, ATOMS, FAIR, ATOMS);
    }

    /** The stories the chapters have: C06 has them all, C10 those in rupees. */
    private static List<String> stories(List<String> all, ChapterLimits limits) {
        return limits.allow(FESTIVAL) ? all : all.stream().filter(s -> s.contains("₹")).toList();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        return d <= 2 ? pick(rng, List.of("story-add", "story-sub")) : pick(rng, ATOMS);
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return question(skill, 0, atom, d, ChapterLimits.NONE, rng);
    }

    @Override
    protected Question question(String skill, int grade, String atom, int d, ChapterLimits limits,
                                SplittableRandom rng) {
        int limit = d == 1 ? 20 : d == 2 ? 50 : 99;
        Boolean regroup = d == 1 || d == 5 ? null : d == 4; // null: either
        int a;
        int b;
        if (atom.equals("story-add")) {
            do {
                a = between(rng, 2, limit - 2);
                b = between(rng, 2, limit - a);
            } while (regroup != null && (a % 10 + b % 10 >= 10) != regroup);
            int answer = a + b;
            Mistakes m = new Mistakes(answer, 0, 99).add(Math.abs(a - b), ErrorTags.OPPOSITE_OPERATION);
            if (a % 10 + b % 10 >= 10) {
                m.add(answer - 10, ErrorTags.FORGOT_CARRY);
            }
            return Question.number(atom, String.format(Locale.ROOT, pick(rng, stories(ADD, limits)), a, b), answer, m,
                "The story puts two amounts together, so add them.",
                "Put them together: " + a + " + " + b + " = " + answer + ".");
        }
        do {
            a = between(rng, 3, limit);
            b = between(rng, 2, a - 1);
        } while (regroup != null && (a % 10 < b % 10) != regroup);
        int answer = a - b;
        Mistakes m = new Mistakes(answer, 0, 99).add(a + b, ErrorTags.OPPOSITE_OPERATION);
        if (a % 10 < b % 10) {
            m.add(10 * (a / 10 - b / 10) + (b % 10 - a % 10), ErrorTags.SMALLER_FROM_LARGER)
                .add(answer + 10, ErrorTags.FORGOT_BORROW);
        }
        if (atom.equals("story-sub")) {
            return Question.number(atom, String.format(Locale.ROOT, pick(rng, stories(SUB, limits)), a, b), answer, m,
                "Some are taken away, so subtract.", "Take away: " + a + " − " + b + " = " + answer + ".");
        }
        return Question.number(atom, String.format(Locale.ROOT, pick(rng, stories(COMPARE, limits)), a, b), answer, m,
            "To find how many more, take the smaller number away from the bigger one.",
            "The difference is " + a + " − " + b + " = " + answer + ".");
    }
}
