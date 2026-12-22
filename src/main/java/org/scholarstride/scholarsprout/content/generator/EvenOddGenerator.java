package org.scholarstride.scholarsprout.content.generator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;

/**
 * {@code M.NUM.EVENODD}, odd and even numbers (docs#60). Only Grade 5 maps it (chapter NCERT.MM5.C04 O6: parity of
 * sums and reasoning with odd and even), but the skill map puts it at Grade 2, so a Grade 2 child gets a small
 * version (owner's call, 2026-12-21): numbers to 99, sums to 20, no reasoning stories. A request without
 * {@code grade} gets the Grade 2 limits. Every item is a choice.
 * <ul>
 *   <li>{@code odd-or-even}: which of these numbers is even (or odd)? Grade 5 numbers have 4 or 5 digits, and the
 *       wrong ones start with a digit of the asked kind, so only the ones digit tells.</li>
 *   <li>{@code even-plus-even}, {@code odd-plus-odd}, {@code odd-plus-even}: without adding, is the sum even or
 *       odd? At Grade 5 difficulty 5 also the rule itself (an odd number plus an odd number is always …).</li>
 *   <li>{@code odd-even-reasoning} (Grade 5 only): a torch switch pressed 23 times, a coin turned over, a door
 *       pushed.</li>
 * </ul>
 */
final class EvenOddGenerator extends ChapterGenerator {

    static final String SKILL = "M.NUM.EVENODD";
    static final List<String> GRADE2_ATOMS = List.of("odd-or-even", "even-plus-even", "odd-plus-odd", "odd-plus-even");
    static final List<String> GRADE5_ATOMS = List.of("odd-or-even", "even-plus-even", "odd-plus-odd", "odd-plus-even",
        "odd-even-reasoning");
    static final String MUST_ADD = "You have to add to know";
    static final String SOMETIMES = "Sometimes even, sometimes odd";
    private static final int MAX = 99_999;

    /** Things that change between two states each time: the starting state, the other state, the action. */
    private record Toggle(String start, String other, String question) {
    }

    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("Off", "On", "A torch is %s. You press its switch %s times. Is the torch on or off now?"),
        new Toggle("On", "Off", "A torch is %s. You press its switch %s times. Is the torch on or off now?"),
        new Toggle("Heads", "Tails", "A coin shows %s. You turn it over %s times. Which side shows now?"),
        new Toggle("Tails", "Heads", "A coin shows %s. You turn it over %s times. Which side shows now?"),
        new Toggle("Closed", "Open", "A door is %s. It is pushed %s times, and each push opens or shuts it. Is "
            + "the door open or closed now?"));

    EvenOddGenerator() {
        super("even-odd", Map.of(SKILL, GRADE5_ATOMS), Map.of(
            "odd-or-even", "telling odd and even numbers apart",
            "even-plus-even", "adding two even numbers",
            "odd-plus-odd", "adding two odd numbers",
            "odd-plus-even", "adding an odd and an even number",
            "odd-even-reasoning", "solving puzzles with odd and even"));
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
            return switch (d) {
                case 1 -> "odd-or-even";
                case 2 -> pick(rng, List.of("odd-or-even", "even-plus-even"));
                case 3 -> pick(rng, List.of("even-plus-even", "odd-plus-odd"));
                case 4 -> pick(rng, List.of("odd-plus-odd", "odd-plus-even"));
                default -> pick(rng, List.of("even-plus-even", "odd-plus-odd", "odd-plus-even"));
            };
        }
        return switch (d) {
            case 1 -> "odd-or-even";
            case 2 -> pick(rng, List.of("even-plus-even", "odd-plus-even"));
            case 3 -> "odd-plus-odd";
            case 4 -> pick(rng, List.of("odd-plus-even", "odd-even-reasoning"));
            default -> pick(rng, GRADE5_ATOMS.subList(1, 5));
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
            case "odd-or-even" -> oddOrEven(g5, rng);
            case "odd-even-reasoning" -> reasoning(d, rng);
            default -> g5 && d == 5 && rng.nextBoolean() ? rule(atom) : sum(atom, g5, rng);
        };
    }

    private static String kind(int x) {
        return x % 2 == 0 ? "even" : "odd";
    }

    /** A number of the asked parity: to 99 (Grade 2), or 4–5 digits starting with a digit of {@code lead} parity. */
    private static int number(boolean g5, boolean even, Boolean leadEven, SplittableRandom rng) {
        while (true) {
            int x = g5 ? between(rng, 1000, MAX) : between(rng, 11, 99);
            String s = Integer.toString(x);
            boolean leadOk = leadEven == null || ((s.charAt(0) - '0') % 2 == 0) == leadEven;
            if ((x % 2 == 0) == even && leadOk) {
                return x;
            }
        }
    }

    private static Question oddOrEven(boolean g5, SplittableRandom rng) {
        boolean even = rng.nextBoolean();
        int answer = number(g5, even, g5 ? !even : null, rng);
        List<Integer> list = new ArrayList<>(List.of(answer));
        while (list.size() < 4) {
            int x = number(g5, !even, g5 ? even : null, rng);
            if (!list.contains(x)) {
                list.add(x);
            }
        }
        MulFacts69Generator.shuffle(list, rng);
        Map<String, String> wrong = new LinkedHashMap<>();
        for (int x : list) {
            wrong.put(n(x), ErrorTags.PARITY_MIXED);
        }
        String shown = list.subList(0, 3).stream().map(ChapterGenerator::n).collect(Collectors.joining("; "))
            + " or " + n(list.get(3));
        return Question.choice("odd-or-even", "Which number is " + kind(answer) + ": " + shown + "?", n(answer), wrong,
            "Look only at the ones digit. A number is even when its ones digit is 0, 2, 4, 6 or 8.",
            n(answer) + " ends in " + answer % 10 + ", so it is " + kind(answer) + ".").offeringAll();
    }

    private static Question sum(String atom, boolean g5, SplittableRandom rng) {
        boolean aEven = !atom.equals("odd-plus-odd");
        boolean bEven = atom.equals("even-plus-even");
        int a;
        int b;
        while (true) {
            a = g5 ? between(rng, 1000, 60_000) : between(rng, 2, 12);
            b = g5 ? between(rng, 1000, 39_999) : between(rng, 2, 12);
            if ((a % 2 == 0) == aEven && (b % 2 == 0) == bEven && a + b <= (g5 ? MAX : 20) && a != b) {
                break;
            }
        }
        if (rng.nextBoolean()) {
            int t = a;
            a = b;
            b = t;
        }
        String answer = (a + b) % 2 == 0 ? "Even" : "Odd";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(answer.equals("Even") ? "Odd" : "Even", ErrorTags.PARITY_MIXED);
        wrong.put(MUST_ADD, ErrorTags.PARITY_RULE_UNKNOWN);
        return Question.choice(atom, "Without adding, is " + n(a) + " + " + n(b) + " even or odd?", answer, wrong,
            "Look at the ones digit of each number, then use the rule for adding those two kinds of number.",
            n(a) + " is " + kind(a) + " and " + n(b) + " is " + kind(b) + ", and " + kind(a) + " + " + kind(b)
                + " is always " + kind(a + b) + ".");
    }

    private static Question rule(String atom) {
        String said = switch (atom) {
            case "even-plus-even" -> "An even number plus an even number";
            case "odd-plus-odd" -> "An odd number plus an odd number";
            default -> "An odd number plus an even number";
        };
        boolean even = !atom.equals("odd-plus-even");
        String answer = even ? "Always even" : "Always odd";
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(even ? "Always odd" : "Always even", ErrorTags.PARITY_MIXED);
        wrong.put(SOMETIMES, ErrorTags.PARITY_RULE_UNKNOWN);
        return Question.choice(atom, said + " is …", answer, wrong,
            "Try it with two small numbers of those kinds, then think about pairs of dots: does one dot stay "
                + "without a partner?",
            said + " is " + answer.toLowerCase() + ". " + switch (atom) {
                case "even-plus-even" -> "Neither number has a dot without a partner.";
                case "odd-plus-odd" -> "Each number has one dot without a partner, and those two pair up.";
                default -> "The odd number's dot without a partner stays alone.";
            });
    }

    private static Question reasoning(int d, SplittableRandom rng) {
        Toggle t = pick(rng, TOGGLES);
        int times = d <= 3 ? between(rng, 11, 99) : between(rng, 100, 999);
        String answer = times % 2 == 0 ? t.start() : t.other();
        Map<String, String> wrong = new LinkedHashMap<>();
        wrong.put(times % 2 == 0 ? t.other() : t.start(), ErrorTags.PARITY_MIXED);
        wrong.put("You can't tell", ErrorTags.PARITY_RULE_UNKNOWN);
        return Question.choice("odd-even-reasoning", String.format(t.question(), t.start().toLowerCase(), n(times)),
            answer, wrong, "Pair up the changes: every two bring it back to how it started. Is one left over?",
            n(times) + " is " + kind(times) + ", so it ends " + (times % 2 == 0 ? "the same as it started: "
                : "the other way: ") + answer.toLowerCase() + ".");
    }
}
