package org.scholarstride.scholarsprout.content.generator;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import org.scholarstride.scholarsprout.content.diagram.Diagrams;

/**
 * Equal groups, sharing and grouping (chapters NCERT.JM2.C08, and NCERT.JM2.C07 for the measurement stories). Scope
 * from the cards: products and totals up to 50 (54 in a how-many-groups story, 80 when building a table by adding two
 * tables), groups of at most 10; the × sign is used but never ÷ (sharing and
 * grouping are said in words); tables of 2, 3, 5 and 10 built in full, other tables only by adding two tables.
 * C07's stories (balance swaps, a recipe for more glasses) keep counts to 20 and multiply by 2 or 3 only. Skills and
 * atoms:
 * <ul>
 *   <li>{@code M.MUL.CONCEPT}: {@code groups-of}, {@code repeated-addition}, {@code times-sign},
 *       {@code equal-groups-story}, {@code swap-order}, {@code recipe-scale}, {@code build-table},
 *       {@code balance-swap}, opening in that order (two at difficulty 1, four at 2, six at 3, all from 4). Difficulty: 1 groups of 2, 5 or 10, up to 5 groups, totals to 20; 2 adds groups of 3,
 *       totals to 30; 3 and up add groups of 4 and up to 10 groups, totals to 50. Groups of 6, 7 and 8 appear only
 *       in {@code build-table} (from two tables the chapter builds); a group of 9 never does.</li>
 *   <li>{@code M.DIV.CONCEPT}: {@code share-equally}, {@code how-many-groups}; the same sizes, never a
 *       remainder. From difficulty 4 {@code how-many-groups} sometimes asks for 54 in groups of 6.</li>
 * </ul>
 */
final class MulDivConceptGenerator extends ChapterGenerator {

    static final String MUL = "M.MUL.CONCEPT";
    static final String DIV = "M.DIV.CONCEPT";
    static final int LIMIT = 50;
    /** C08's limit when a table is built by adding two tables, such as 10 × 8 from 10 × 3 and 10 × 5. */
    static final int TABLE_LIMIT = 80;
    /** C07's limit for its measurement stories. */
    static final int STORY_LIMIT = 20;

    /** In the order they open: two at difficulty 1, four at 2, six at 3, all from 4. */
    private static final List<String> MUL_ATOMS = List.of("groups-of", "repeated-addition", "times-sign",
        "equal-groups-story", "swap-order", "recipe-scale", "build-table", "balance-swap");

    /** A story with {k} in each group and {n} groups; {@code fixed} is the only k it fits, or 0 for any. */
    private record Story(String text, int fixed) {
    }

    private static final List<Story> STORIES = List.of(
        new Story("A bicycle has {k} wheels. How many wheels do {n} bicycles have?", 2),
        new Story("An autorickshaw has {k} wheels. How many wheels do {n} autorickshaws have?", 3),
        new Story("A car has {k} wheels. How many wheels do {n} cars have?", 4),
        new Story("A hand has {k} fingers. How many fingers do {n} hands have?", 5),
        new Story("Each shirt has {k} buttons. How many buttons are on {n} shirts?", 0),
        new Story("Each plate has {k} sweets. How many sweets are on {n} plates?", 0),
        new Story("Each bunch has {k} flowers. How many flowers are in {n} bunches?", 0),
        new Story("One pencil costs ₹{k}. How much do {n} pencils cost?", 0));

    /** Things on a balance: the heavy one, and the light one as a plural (pan labels stay within 10 characters). */
    private static final List<List<String>> SWAPS = List.of(List.of("coconut", "mangoes"),
        List.of("pumpkin", "apples"), List.of("melon", "lemons"), List.of("cabbage", "potatoes"));
    private static final List<String> RECIPE = List.of("spoons of sugar", "mint leaves", "ice cubes", "lemon slices");

    private static final List<List<String>> SHARES = List.of(List.of("sweets", "children", "child"),
        List.of("bananas", "monkeys", "monkey"), List.of("marbles", "friends", "friend"),
        List.of("pencils", "boxes", "box"));
    private static final List<String> GROUPINGS = List.of(
        "{t} beads are put on bracelets, {k} beads on each bracelet. How many bracelets can be made?",
        "{t} flowers are tied in bunches of {k}. How many bunches are there?",
        "{t} children make teams of {k}. How many teams are there?",
        "{t} eggs are packed in trays of {k}. How many trays are filled?");

    MulDivConceptGenerator() {
        super("muldiv-concept", Map.of(MUL, MUL_ATOMS, DIV, List.of("share-equally", "how-many-groups")), Map.of(
            "groups-of", "equal groups", "repeated-addition", "adding the same number again",
            "times-sign", "writing the times sign", "swap-order", "swapping the numbers in a times fact",
            "build-table", "building a table by adding two tables", "equal-groups-story", "equal groups stories",
            "balance-swap", "balance swaps", "recipe-scale", "a recipe for more glasses",
            "share-equally", "sharing equally", "how-many-groups", "making equal groups"));
    }

    /** C07 multiplies only in its measurement stories; those stories are not in C08 (docs#102). */
    @Override
    Map<String, List<String>> chapterAtoms(String skill) {
        return skill.equals(MUL) ? Map.of("NCERT.JM2.C07", List.of("recipe-scale", "balance-swap"),
            "NCERT.JM2.C08", List.of("groups-of", "repeated-addition", "times-sign", "equal-groups-story",
                "swap-order", "build-table")) : Map.of();
    }

    @Override
    protected String pickAtom(String skill, int d, SplittableRandom rng) {
        if (skill.equals(DIV)) {
            return d == 1 ? "share-equally" : pick(rng, List.of("share-equally", "how-many-groups"));
        }
        int open = switch (d) {
            case 1 -> 2;
            case 2 -> 4;
            case 3 -> 6;
            default -> 8;
        };
        return pick(rng, MUL_ATOMS.subList(0, open));
    }

    @Override
    protected Question question(String skill, String atom, int d, SplittableRandom rng) {
        return switch (atom) {
            case "groups-of" -> groupsOf(d, rng);
            case "repeated-addition" -> repeatedAddition(d, rng);
            case "times-sign" -> timesSign(d, rng);
            case "swap-order" -> swapOrder(d, rng);
            case "build-table" -> buildTable(rng);
            case "equal-groups-story" -> story(d, rng);
            case "balance-swap" -> balanceSwap(rng);
            case "recipe-scale" -> recipe(rng);
            case "share-equally" -> share(d, rng);
            default -> grouping(d, rng);
        };
    }

    /** {n groups, k in each}, inside the difficulty's sizes. */
    static int[] groups(int d, SplittableRandom rng) {
        List<Integer> sizes = switch (d) {
            case 1 -> List.of(2, 5, 10);
            case 2 -> List.of(2, 3, 5, 10);
            case 3 -> List.of(2, 3, 4, 5, 10);
            // C08 builds only the 2s, 3s, 5s and 10s in full (and the 4s from two 2s); 6, 7 and 8 come from
            // build-table, and 9 is not in the chapter.
            default -> List.of(2, 3, 4, 5, 10);
        };
        int maxGroups = d <= 2 ? 5 : 10;
        int limit = d == 1 ? 20 : d == 2 ? 30 : LIMIT;
        int n;
        int k;
        do {
            n = between(rng, 2, maxGroups);
            k = pick(rng, sizes);
        } while (n * k > limit);
        return new int[] {n, k};
    }

    private static Mistakes product(int n, int k, int max) {
        return new Mistakes(n * k, 0, max).add(n * k - k, ErrorTags.OFF_BY_ONE_GROUP)
            .add(n * k + k, ErrorTags.OFF_BY_ONE_GROUP).add(n + k, ErrorTags.ADD_NOT_MULTIPLY);
    }

    private static String added(int n, int k) {
        return String.join(" + ", Collections.nCopies(n, Integer.toString(k)));
    }

    private static Question groupsOf(int d, SplittableRandom rng) {
        int[] g = groups(d, rng);
        int n = g[0];
        int k = g[1];
        return Question.number("groups-of", n + " groups of " + k + " make how many?", n * k, product(n, k, LIMIT),
            "Add the same number once for each group.",
            added(n, k) + " = " + n * k + ", so " + n + " groups of " + k + " make " + n * k + ".");
    }

    private static Question repeatedAddition(int d, SplittableRandom rng) {
        int[] g = groups(Math.min(d, 2), rng);
        int n = g[0];
        int k = g[1];
        return Question.number("repeated-addition", added(n, k) + " = ?", n * k, product(n, k, LIMIT),
            "Count on by the same number each time.",
            added(n, k) + " = " + n * k + ". That is " + n + " × " + k + ".");
    }

    private static Question timesSign(int d, SplittableRandom rng) {
        int[] g = groups(Math.min(d, 3), rng);
        int n = g[0];
        int k = g[1];
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(n + " + " + k, ErrorTags.ADD_NOT_MULTIPLY);
        wrong.put((n - 1) + " × " + k, ErrorTags.OFF_BY_ONE_GROUP);
        wrong.put((n + 1) + " × " + k, ErrorTags.OFF_BY_ONE_GROUP);
        // Never k × n: it is just as true (swapping keeps the total), so it cannot be a wrong option.
        wrong.remove(k + " × " + n);
        return Question.choice("times-sign", "Which is the same as " + added(n, k) + "?", n + " × " + k, wrong,
            "Count how many times the same number is added.",
            k + " is added " + n + " times, so it is " + n + " × " + k + " = " + n * k + ".");
    }

    private static Question swapOrder(int d, SplittableRandom rng) {
        int a;
        int b;
        do {
            int[] g = groups(d, rng);
            a = g[0];
            b = g[1];
        } while (a == b);
        Mistakes m = new Mistakes(a, 0, LIMIT).add(b, ErrorTags.ORDER_SWAP_MISSED)
            .add(a * b, ErrorTags.ORDER_SWAP_MISSED);
        return Question.number("swap-order", a + " × " + b + " is the same as " + b + " × what number?", a, m,
            "Swapping the two numbers in a times fact keeps the same total.",
            a + " × " + b + " = " + a * b + " and " + b + " × " + a + " = " + a * b + ", so the missing number is "
                + a + ".");
    }

    /** O4: a new table by adding two tables, such as the 7s from the 3s and the 4s. */
    private static Question buildTable(SplittableRandom rng) {
        int n;
        int a;
        int b;
        do {
            n = between(rng, 2, 10);
            a = pick(rng, List.of(2, 3, 5));
            b = pick(rng, List.of(2, 3, 4, 5));
        } while (a + b == 9 || a + b > 10 || n * (a + b) > TABLE_LIMIT);
        int c = a + b;
        int answer = n * c;
        Mistakes m = new Mistakes(answer, 0, TABLE_LIMIT).add(Math.abs(n * a - n * b), ErrorTags.OPPOSITE_OPERATION)
            .add(answer - n, ErrorTags.OFF_BY_ONE_GROUP).add(answer + n, ErrorTags.OFF_BY_ONE_GROUP)
            .add(n + c, ErrorTags.ADD_NOT_MULTIPLY);
        return Question.number("build-table", n + " × " + a + " = " + n * a + " and " + n + " × " + b + " = " + n * b
                + ". What is " + n + " × " + c + "?", answer, m,
            "Add the two answers you already know.",
            n + " × " + c + " = " + n * a + " + " + n * b + " = " + answer + ".");
    }

    private static Question story(int d, SplittableRandom rng) {
        int[] g = groups(d, rng);
        int n = g[0];
        int k = g[1];
        List<Story> fits = STORIES.stream().filter(s -> s.fixed() == 0 || s.fixed() == k).toList();
        Story s = pick(rng, fits);
        String stem = s.text().replace("{k}", Integer.toString(k)).replace("{n}", Integer.toString(n));
        return Question.number("equal-groups-story", stem, n * k, product(n, k, LIMIT),
            "Add the number in one group once for every group.",
            added(n, k) + " = " + n * k + ", that is " + n + " × " + k + " = " + n * k + ".");
    }

    private static Question balanceSwap(SplittableRandom rng) {
        List<String> pair = pick(rng, SWAPS);
        int k = between(rng, 2, 3);
        int n = between(rng, 2, STORY_LIMIT / k);
        String heavy = pair.get(0);
        String light = pair.get(1);
        Question q = Question.number("balance-swap", "1 " + heavy + " weighs as much as " + k + " " + light
                + ". How many " + light + " weigh as much as " + n + " " + heavy + "s?", n * k,
            product(n, k, STORY_LIMIT),
            "Each " + heavy + " can be swapped for the same number of " + light + ".",
            n + " " + heavy + "s weigh as much as " + added(n, k) + " = " + n * k + " " + light + ".");
        return q.withDiagram(Diagrams.balance("1 " + heavy, k + " " + light, Diagrams.Tilt.LEVEL));
    }

    private static Question recipe(SplittableRandom rng) {
        String what = pick(rng, RECIPE);
        int k = between(rng, 2, 6);
        int n = between(rng, 2, 3);
        return Question.number("recipe-scale", "For 1 glass of lemonade you need " + k + " " + what
                + ". How many " + what + " do you need for " + n + " glasses?", n * k, product(n, k, STORY_LIMIT),
            "Add the amount for one glass once for each glass.",
            added(n, k) + " = " + n * k + " " + what + ".");
    }

    private static Question share(int d, SplittableRandom rng) {
        int[] g = groups(d, rng);
        int n = g[0];
        int k = g[1];
        int total = n * k;
        List<String> words = pick(rng, SHARES);
        Mistakes m = new Mistakes(k, 0, LIMIT).add(n, ErrorTags.GROUPS_FOR_SIZE)
            .add(total - n, ErrorTags.SUBTRACTED_NOT_SHARED);
        return Question.number("share-equally", total + " " + words.get(0) + " are shared equally between " + n + " "
                + words.get(1) + ". How many " + words.get(0) + " does each " + words.get(2) + " get?", k, m,
            "Give one to each in turn until none are left, then count one share.",
            n + " groups of " + k + " make " + total + ", so each " + words.get(2) + " gets " + k + ".");
    }

    private static Question grouping(int d, SplittableRandom rng) {
        // The one story past 50 the chapter has: 54, in groups of 6 (a table it builds from two others).
        int[] g = d >= 4 && rng.nextInt(8) == 0 ? new int[] {9, 6} : groups(d, rng);
        int n = g[0];
        int k = g[1];
        int total = n * k;
        Mistakes m = new Mistakes(n, 0, LIMIT).add(k, ErrorTags.GROUPS_FOR_SIZE)
            .add(total - k, ErrorTags.SUBTRACTED_NOT_SHARED);
        String stem = pick(rng, GROUPINGS).replace("{t}", Integer.toString(total)).replace("{k}", Integer.toString(k));
        return Question.number("how-many-groups", stem, n, m,
            "Make one group at a time and count the groups.",
            n + " groups of " + k + " make " + total + ", so there are " + n + ".");
    }
}
