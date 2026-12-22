package org.scholarstride.scholarsprout.content.generator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.scholarstride.scholarsprout.content.diagram.Diagrams;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Mcq;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.NumberAnswer;
import org.scholarstride.scholarsprout.content.generator.GeneratedItem.Option;

/**
 * Self-test for the Grade 5 number strand (docs#60): for every skill, grade and difficulty 1,000 items, and for
 * every atom at every difficulty 200 more. Each item is solved again from its stem by solvers written apart from the
 * generators, and checked against the Maths Mela 5 cards (content {@code chapters/maths/NCERT.MM5.C01, C04, C06}):
 * whole numbers to 99,999 written with commas, never negative, and each atom's regrouping and step rules.
 * {@code M.ADDSUB.MISSING}'s Grade 2 limits stay in {@link ChapterGeneratorSelfTest}; {@code M.NUM.EVENODD}'s small
 * Grade 2 version (owner's call, 2026-12-21) is checked here.
 */
class Grade5NumberSelfTest {

    /** The Grade 5 number-strand skills of docs#60. */
    static final Set<String> SKILLS = Set.of("M.NUM.PV10K", "M.NUM.ROUND", "M.ADD.BIG", "M.SUB.BIG",
        "M.ADDSUB.MISSING", "M.NUM.ESTIMATE", "M.NUM.EVENODD", "M.ADDSUB.WORD2");
    /** The skills only this test checks; {@code M.ADDSUB.MISSING} at Grade 2 is checked by the Grade 2 test. */
    static final Set<String> OWN_SKILLS = SKILLS.stream().filter(s -> !s.equals("M.ADDSUB.MISSING"))
        .collect(Collectors.toUnmodifiableSet());

    static final Set<String> CHOICE_ATOMS = Set.of("write-number-name", "compare-5digit", "order-numbers",
        "check-by-adding", "fact-family", "closest-sum", "budget-check", "closest-product", "odd-or-even",
        "even-plus-even", "odd-plus-odd", "odd-plus-even", "odd-even-reasoning");

    /** A whole number as shown, with or without digit grouping. */
    static final Pattern NUMBER = Pattern.compile("\\d{1,3}(?:,\\d{2,3})+|\\d+");
    static final Pattern UNGROUPED = Pattern.compile("(?<![\\d,])\\d{4,}");

    record Case(ChapterGenerator gen, String skill, int grade) {

        @Override
        public String toString() {
            return gen.id() + " " + skill + (grade == 0 ? "" : " grade " + grade);
        }
    }

    /** Every skill of the strand with each grade it has, except Grade 2 of {@code M.ADDSUB.MISSING}. */
    static List<Case> skillCases() {
        List<Case> out = new ArrayList<>();
        for (ChapterGenerator g : GeneratorRegistry.CHAPTER_GENERATORS) {
            for (String s : g.skills()) {
                if (!SKILLS.contains(s)) {
                    continue;
                }
                List<Integer> grades = g.grades(s);
                if (grades.isEmpty()) {
                    out.add(new Case(g, s, 0));
                }
                for (int grade : grades) {
                    if (OWN_SKILLS.contains(s) || grade >= 5) {
                        out.add(new Case(g, s, grade));
                    }
                }
            }
        }
        return out;
    }

    static Stream<Arguments> cases() {
        return skillCases().stream().flatMap(c -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, d)));
    }

    static Stream<Arguments> atomCases() {
        return skillCases().stream().flatMap(c -> c.gen().atoms(c.skill(), c.grade()).stream()
            .flatMap(a -> IntStream.rangeClosed(1, 5).mapToObj(d -> Arguments.of(c, a, d))));
    }

    /** The params a served item carries: {@code grade} only above the skill's lowest grade. */
    static Map<String, String> params(Case c, String atom) {
        Map<String, String> p = new java.util.HashMap<>();
        if (c.grade() != 0 && c.grade() != c.gen().grades(c.skill()).get(0)) {
            p.put("grade", Integer.toString(c.grade()));
        }
        if (atom != null) {
            p.put("atom", atom);
        }
        return p;
    }

    @ParameterizedTest(name = "{0} difficulty {1}")
    @MethodSource("cases")
    void thousandItemsAreValidAndInScope(Case c, int difficulty) {
        for (long seed = 0; seed < 1000; seed++) {
            check(c, new GenRequest(seed * 7919 + difficulty, c.skill(), difficulty, params(c, null)));
        }
    }

    @ParameterizedTest(name = "{0} atom {1} difficulty {2}")
    @MethodSource("atomCases")
    void everyAtomWorksAtEveryDifficulty(Case c, String atom, int difficulty) {
        for (long seed = 0; seed < 200; seed++) {
            GeneratedItem item = check(c, new GenRequest(seed * 104729 + difficulty, c.skill(), difficulty,
                params(c, atom)));
            assertThat(item.atom()).isEqualTo(atom);
        }
    }

    private static GeneratedItem check(Case c, GenRequest req) {
        ChapterGenerator gen = c.gen();
        GeneratedItem item = gen.generate(req);
        String skill = req.skill();
        int d = req.difficulty();
        String where = c + " seed " + req.seed() + ": " + item;

        assertThat(item.skill()).as(where).isEqualTo(skill);
        assertThat(item.difficulty()).as(where).isEqualTo(d);
        assertThat(item.stem()).as(where).isNotBlank();
        assertThat(item.hint()).as(where).isNotBlank();
        assertThat(item.explanation()).as(where).isNotBlank();
        assertThat(item.generator().params()).as(where).isEqualTo(req.params());
        assertThat(gen.generate(req)).as("deterministic: " + where).isEqualTo(item);
        assertThat(gen.atoms(skill, c.grade())).as(where).contains(item.atom());

        boolean choice = CHOICE_ATOMS.contains(item.atom()) || item.stem().startsWith("Which number rounds to ");
        List<String> optionTexts = item.body() instanceof Mcq mcq ? mcq.options().stream().map(Option::text).toList()
            : List.of();
        String answer = solve(skill, c.grade(), item, optionTexts);
        assertThat(revealed(item.hint(), answer)).as("hint gives away answer: " + where).isFalse();
        if (item.diagram() != null && !skill.equals("M.NUM.ROUND")) {
            // A rounding line shows both ends, the answer among them, as the chapter's rabbit does.
            assertThat(revealed(item.diagram().alt(), answer)).as("picture gives away answer: " + where).isFalse();
        }

        List<String> shown = new ArrayList<>();
        switch (item.body()) {
            case Mcq mcq -> {
                int expected = d == 1 ? ListedChoicesTest.atDifficulty1(item.atom()) : 4;
                if (choice) {
                    assertThat(mcq.options().size()).as(where).isBetween(3, expected);
                } else {
                    assertThat(mcq.options()).as(where).hasSize(expected);
                }
                assertThat(mcq.options().stream().filter(Option::correct).map(Option::text)).as(where)
                    .containsExactly(answer);
                Set<String> texts = new HashSet<>();
                for (Option o : mcq.options()) {
                    assertThat(texts.add(o.text())).as("distinct options: " + where).isTrue();
                    if (!o.correct()) {
                        assertThat(o.errorTag()).as("distractor tagged: " + where).isIn(ErrorTags.ALL);
                    }
                    shown.add(o.text());
                }
            }
            case NumberAnswer num -> {
                assertThat(choice).as("choice atoms are always MCQ: " + where).isFalse();
                assertThat(d).as(where).isGreaterThanOrEqualTo(3);
                assertThat(Diagrams.grouped(num.answer())).as(where).isEqualTo(answer);
                assertThat(num.errorTags()).as(where).doesNotContainKey(Long.toString(num.answer()));
                assertThat(ErrorTags.ALL).as(where).containsAll(num.errorTags().values());
                shown.add(answer);
                num.errorTags().keySet().forEach(k -> shown.add(Diagrams.grouped(Long.parseLong(k))));
            }
            default -> throw new AssertionError("unexpected body " + where);
        }
        if (!choice) {
            assertThat(item.type()).as(where).isEqualTo(d <= 2 ? "MCQ" : "NUMBER");
        }
        checkScope(c, item, shown, where);
        return item;
    }

    // Scope: the Maths Mela 5 cards' limits (and the small Grade 2 odd and even).

    private static void checkScope(Case c, GeneratedItem item, List<String> shown, String where) {
        String skill = c.skill();
        int max = skill.equals("M.NUM.EVENODD") && c.grade() == 2 ? 99 : 99_999;
        List<String> texts = new ArrayList<>(shown);
        texts.add(item.stem());
        texts.add(item.hint());
        texts.add(item.explanation());
        if (item.diagram() != null) {
            texts.add(item.diagram().alt());
        }
        for (String text : texts) {
            assertThat(text).as("no negative numbers: " + where).doesNotContainPattern("(^|[^\\d\\p{L}])-\\d");
            assertThat(text).as("big numbers with commas: " + where).doesNotContainPattern(UNGROUPED);
            assertThat(text.toLowerCase()).as("no lakhs: " + where).doesNotContain("lakh");
            for (int x : ints(text)) {
                assertThat(x).as("number in range: " + where).isBetween(0, max);
            }
        }
        String s = item.stem();
        String atom = item.atom();
        Matcher m;
        switch (skill) {
            case "M.ADD.BIG" -> {
                m = Pattern.compile("^(\\S+) \\+ (\\S+) = \\?$").matcher(s);
                assertThat(m.matches()).as(where).isTrue();
                int a = num(m.group(1));
                int b = num(m.group(2));
                assertThat(a + b).as(where).isLessThanOrEqualTo(item.difficulty() == 1 ? 9999 : 99_999);
                int carries = carries(a, b);
                switch (atom) {
                    case "carry-once" -> assertThat(carries).as("one regrouping: " + where).isEqualTo(1);
                    case "carry-many" -> assertThat(carries).as("regrouping more than once: " + where)
                        .isGreaterThanOrEqualTo(2);
                    default -> {
                        assertThat(Math.abs(digits(a) - digits(b))).as("places to line up: " + where)
                            .isGreaterThanOrEqualTo(2);
                        assertThat(carries).as(where).isGreaterThanOrEqualTo(1);
                    }
                }
            }
            case "M.SUB.BIG" -> {
                m = Pattern.compile("^(\\S+) − (\\S+) = (\\?|\\S+?)(\\. Which addition checks this answer\\?)?$")
                    .matcher(s);
                assertThat(m.matches()).as(where).isTrue();
                int a = num(m.group(1));
                int b = num(m.group(2));
                assertThat(a).as(where).isGreaterThan(b);
                int[] br = borrows(a, b);
                switch (atom) {
                    case "borrow-once" -> {
                        assertThat(br[0]).as("one borrow: " + where).isEqualTo(1);
                        assertThat(Integer.toString(a)).as("no zeros: " + where).doesNotContain("0");
                    }
                    case "borrow-across-zero" -> assertThat(br[1]).as("borrows through a 0: " + where)
                        .isGreaterThanOrEqualTo(1);
                    default -> assertThat(br[0]).as(where).isGreaterThanOrEqualTo(1);
                }
            }
            case "M.ADDSUB.MISSING" -> {
                if (atom.equals("complement")) {
                    assertThat(ints(s).get(1)).as("makes 100, 1,000 or 10,000: " + where).isIn(100, 1000, 10_000);
                }
                if (atom.equals("subtract-9-99")) {
                    assertThat(ints(s).get(1)).as("takes away 9 or 99: " + where).isIn(9, 99);
                }
                assertThat(ints(s).stream().anyMatch(x -> x >= 100)).as("3- to 5-digit numbers: " + where).isTrue();
            }
            case "M.NUM.EVENODD" -> {
                if (c.grade() == 2) {
                    assertThat(atom).as("no reasoning stories in Grade 2: " + where).isNotEqualTo("odd-even-reasoning");
                    m = Pattern.compile("is (\\d+) \\+ (\\d+) even").matcher(s);
                    if (m.find()) {
                        assertThat(num(m.group(1)) + num(m.group(2))).as("sums to 20: " + where).isLessThanOrEqualTo(20);
                    }
                }
            }
            case "M.ADDSUB.WORD2" -> {
                int units = 0;
                for (String unit : List.of("₹", " km", " kg", " m ", " m.")) {
                    units += s.contains(unit) ? 1 : 0;
                }
                assertThat(units).as("one unit per story: " + where).isEqualTo(s.contains(" m ") && s.contains(" m.")
                    ? 2 : 1);
                assertThat(s).as("adding and taking away only: " + where).doesNotContainPattern("[×÷]");
                if (s.startsWith("A peak is ")) {
                    assertThat(ints(s).get(0)).as("no peak higher than a real mountain: " + where)
                        .isLessThanOrEqualTo(8849);
                }
                int cap = item.difficulty() == 1 ? 999 : item.difficulty() == 2 ? 9999 : 99_999;
                for (String text : texts) {
                    ints(text).forEach(x -> assertThat(x).as("size for the difficulty: " + where)
                        .isLessThanOrEqualTo(cap));
                }
            }
            case "M.NUM.ESTIMATE" -> {
                if (atom.equals("closest-product")) {
                    List<Integer> f = ints(s);
                    assertThat(f.get(0) * f.get(1)).as("products to 5 digits: " + where).isLessThanOrEqualTo(99_999);
                }
            }
            default -> {
            }
        }
    }

    // Independent solvers: each answer worked out from the stem alone (and, for "which of these", the options).

    private static String solve(String skill, int grade, GeneratedItem item, List<String> options) {
        String s = item.stem();
        String atom = item.atom();
        List<Integer> n = ints(s);
        Matcher m;
        return switch (skill) {
            case "M.NUM.PV10K" -> {
                if ((m = Pattern.compile("^Which number has (.+)\\?$").matcher(s)).matches()) {
                    yield g(fromChart(m.group(1)));
                }
                if ((m = Pattern.compile("^Write in figures: ([a-z -]+)\\.$").matcher(s)).matches()) {
                    yield g(fromWords(m.group(1)));
                }
                if ((m = Pattern.compile("^Which is the number name of (\\S+)\\?$").matcher(s)).matches()) {
                    yield words(num(m.group(1)));
                }
                if ((m = Pattern.compile("^Which number is the (largest|smallest): (.+)\\?$").matcher(s)).matches()) {
                    List<Integer> list = ints(m.group(2));
                    assertThat(list).as(s).hasSize(4);
                    yield g(m.group(1).equals("largest") ? list.stream().max(Integer::compare).orElseThrow()
                        : list.stream().min(Integer::compare).orElseThrow());
                }
                if ((m = Pattern.compile("^Which number is between (\\S+) and (\\S+)\\?$").matcher(s)).matches()) {
                    int lo = num(m.group(1));
                    int hi = num(m.group(2));
                    List<String> inside = options.stream().filter(o -> num(o) > lo && num(o) < hi).toList();
                    assertThat(inside).as("exactly one between: " + s).hasSize(1);
                    yield inside.get(0);
                }
                if ((m = Pattern.compile("^Which list puts (.+) in order from (smallest to largest|largest to "
                    + "smallest)\\?$").matcher(s)).matches()) {
                    boolean up = m.group(2).startsWith("smallest");
                    yield ints(m.group(1)).stream().sorted(up ? Comparator.naturalOrder() : Comparator.reverseOrder())
                        .map(Grade5NumberSelfTest::g).collect(Collectors.joining(up ? " < " : " > "));
                }
                if ((m = Pattern.compile("^(\\S+) = (.+)$").matcher(s)).matches() && m.group(2).contains("?")) {
                    if (m.group(2).contains("tens")) {
                        yield g(n.get(0) - 10 * n.get(1));
                    }
                    int others = ints(m.group(2)).stream().mapToInt(Integer::intValue).sum();
                    yield g(num(m.group(1)) - others);
                }
                if ((m = Pattern.compile("^(.+) = \\?$").matcher(s)).matches()) {
                    yield g(ints(m.group(1)).stream().mapToInt(Integer::intValue).sum());
                }
                if ((m = Pattern.compile("^You change ₹(\\S+) into as many ₹(\\S+) notes as you can\\. How many ₹\\S+ "
                    + "notes do you get\\?$").matcher(s)).matches()) {
                    yield g(num(m.group(1)) / num(m.group(2)));
                }
                if ((m = Pattern.compile("^How many hundreds are there in (\\S+) in all\\?$").matcher(s)).matches()) {
                    yield g(num(m.group(1)) / 100);
                }
                if ((m = Pattern.compile("^Swap two digits of (\\S+) to make the (largest|smallest) number you can\\."
                    + "( It must not start with 0\\.)? What is it\\?$").matcher(s)).matches()) {
                    yield g(bestSwap(num(m.group(1)), m.group(2).equals("largest")));
                }
                m = Pattern.compile("^What comes next\\? (.+) → \\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                List<Integer> seq = ints(m.group(1));
                int step = seq.get(1) - seq.get(0);
                assertThat(seq.get(2) - seq.get(1)).as("same step: " + s).isEqualTo(step);
                assertThat(Math.abs(step)).as("steps of 1, 10, 100 or 1,000: " + s).isIn(1, 10, 100, 1000);
                yield g(seq.get(2) + step);
            }
            case "M.NUM.ROUND" -> {
                int place = switch (atom) {
                    case "nearest-10" -> 10;
                    case "nearest-100" -> 100;
                    default -> 1000;
                };
                String name = Map.of(10, "ten", 100, "hundred", 1000, "thousand").get(place);
                if ((m = Pattern.compile("^Round (\\S+) to the nearest (\\w+)\\.$").matcher(s)).matches()) {
                    assertThat(m.group(2)).as("atom names the place: " + s).isEqualTo(name);
                    int x = num(m.group(1));
                    int down = x - x % place;
                    yield g(x - down >= place / 2 ? down + place : down);
                }
                m = Pattern.compile("^Which number rounds to (\\S+) when you round it to the nearest (\\w+)\\?$")
                    .matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                assertThat(m.group(2)).isEqualTo(name);
                int target = num(m.group(1));
                List<String> hits = options.stream().filter(o -> {
                    int x = num(o);
                    int down = x - x % place;
                    return (x - down >= place / 2 ? down + place : down) == target;
                }).toList();
                assertThat(hits).as("exactly one rounds there: " + s).hasSize(1);
                yield hits.get(0);
            }
            case "M.ADD.BIG", "M.SUB.BIG" -> {
                if ((m = Pattern.compile("^(\\S+) − (\\S+) = (\\S+)\\. Which addition checks this answer\\?$")
                    .matcher(s)).matches()) {
                    assertThat(num(m.group(1)) - num(m.group(2))).as("the shown answer is right: " + s)
                        .isEqualTo(num(m.group(3)));
                    yield m.group(3) + " + " + m.group(2) + " = " + m.group(1);
                }
                m = Pattern.compile("^(\\S+) ([+−]) (\\S+) = \\?$").matcher(s);
                assertThat(m.matches()).as(s).isTrue();
                yield g(m.group(2).equals("+") ? num(m.group(1)) + num(m.group(3)) : num(m.group(1)) - num(m.group(3)));
            }
            case "M.ADDSUB.MISSING" -> {
                if (atom.equals("fact-family")) {
                    yield factFamily(s, options);
                }
                if (s.matches("^\\S+ \\+ \\? = \\S+$")) {
                    yield g(n.get(1) - n.get(0));
                }
                if (s.matches("^\\S+ − \\? = \\S+$")) {
                    yield g(n.get(0) - n.get(1));
                }
                assertThat(s).matches("^\\S+ − \\S+ = \\?$");
                yield g(n.get(0) - n.get(1));
            }
            case "M.NUM.ESTIMATE" -> {
                if (atom.equals("budget-check")) {
                    m = Pattern.compile("has ₹(\\S+)\\. It wants to buy (.+)\\. Estimate the total").matcher(s);
                    assertThat(m.find()).as(s).isTrue();
                    int have = num(m.group(1));
                    List<Integer> prices = Pattern.compile("for ₹(\\S+?)(,? |$)").matcher(m.group(2)).results()
                        .map(r -> num(r.group(1))).toList();
                    int estimate = prices.stream().mapToInt(p -> (p + 50) / 100 * 100).sum();
                    int exact = prices.stream().mapToInt(Integer::intValue).sum();
                    assertThat(estimate <= have).as("estimating agrees with the exact total: " + s)
                        .isEqualTo(exact <= have);
                    yield "About ₹" + g(estimate) + ", so " + (estimate <= have ? "yes, it is enough"
                        : "no, it is not enough");
                }
                m = Pattern.compile("closest to (\\S+) ([+−×]) (\\S+)\\?$").matcher(s);
                assertThat(m.find()).as(s).isTrue();
                int a = num(m.group(1));
                int b = num(m.group(3));
                int exact = switch (m.group(2)) {
                    case "+" -> a + b;
                    case "−" -> a - b;
                    default -> a * b;
                };
                List<String> byDistance = options.stream()
                    .sorted(Comparator.comparingInt(o -> Math.abs(num(o) - exact))).toList();
                assertThat(Math.abs(num(byDistance.get(1)) - exact)).as("a clear nearest: " + s)
                    .isGreaterThan(Math.abs(num(byDistance.get(0)) - exact));
                yield byDistance.get(0);
            }
            case "M.NUM.EVENODD" -> {
                if ((m = Pattern.compile("^Which number is (even|odd): (.+)\\?$").matcher(s)).matches()) {
                    int want = m.group(1).equals("even") ? 0 : 1;
                    List<Integer> hits = ints(m.group(2)).stream().filter(x -> x % 2 == want).toList();
                    assertThat(hits).as("exactly one: " + s).hasSize(1);
                    yield g(hits.get(0));
                }
                if ((m = Pattern.compile("^Without adding, is (\\S+) \\+ (\\S+) even or odd\\?$").matcher(s)).matches()) {
                    int a = num(m.group(1)) % 2;
                    int b = num(m.group(2)) % 2;
                    assertThat(atom).as("atom names the kinds: " + s).isEqualTo(a == 0 && b == 0 ? "even-plus-even"
                        : a == 1 && b == 1 ? "odd-plus-odd" : "odd-plus-even");
                    yield (a + b) % 2 == 0 ? "Even" : "Odd";
                }
                if ((m = Pattern.compile("^An (even|odd) number plus an (even|odd) number is …$").matcher(s))
                    .matches()) {
                    yield m.group(1).equals(m.group(2)) ? "Always even" : "Always odd";
                }
                m = Pattern.compile("^A (torch is|coin shows|door is) (\\w+)\\. .*? (\\d+) times").matcher(s);
                assertThat(m.find()).as(s).isTrue();
                Map<String, String> flip = Map.of("off", "On", "on", "Off", "heads", "Tails", "tails", "Heads",
                    "closed", "Open", "open", "Closed");
                String start = m.group(2);
                String same = start.substring(0, 1).toUpperCase() + start.substring(1);
                yield num(m.group(3)) % 2 == 0 ? same : flip.get(start);
            }
            case "M.ADDSUB.WORD2" -> word2(s, atom);
            default -> throw new AssertionError("no solver for " + skill);
        };
    }

    private static String word2(String s, String atom) {
        Matcher m;
        int total;
        int ops;
        if ((m = Pattern.compile("^The school council has ₹(\\S+?)\\.(?: It collects ₹(\\S+) more at a school "
            + "fair\\.)? It spends (.+)\\. How much money is left\\?$").matcher(s)).matches()) {
            total = num(m.group(1)) + (m.group(2) == null ? 0 : num(m.group(2)));
            List<Integer> spent = Pattern.compile("₹(\\S+) on").matcher(m.group(3)).results()
                .map(r -> num(r.group(1))).toList();
            total -= spent.stream().mapToInt(Integer::intValue).sum();
            ops = spent.size() + (m.group(2) == null ? 0 : 1);
        } else if ((m = Pattern.compile("^On a road trip, a family drives (.+)\\. How many kilometres do they drive "
            + "in all\\?$").matcher(s)).matches()) {
            List<Integer> days = Pattern.compile("(\\S+) km on the").matcher(m.group(1)).results()
                .map(r -> num(r.group(1))).toList();
            total = days.stream().mapToInt(Integer::intValue).sum();
            ops = days.size() - 1;
        } else if ((m = Pattern.compile("^A ship leaves with (\\S+) kg of rice\\.(.+) How many kilograms of rice are on "
            + "the ship now\\?$").matcher(s)).matches()) {
            total = num(m.group(1));
            ops = 0;
            Matcher port = Pattern.compile("port it (unloads|loads) (\\S+) kg").matcher(m.group(2));
            while (port.find()) {
                total += (port.group(1).equals("loads") ? 1 : -1) * num(port.group(2));
                ops++;
            }
        } else {
            m = Pattern.compile("^A peak is (\\S+) m high\\. A team sets up camp at (\\S+) m\\. From the camp it climbs "
                + "(.+)\\. How many more metres must it climb to reach the top\\?$").matcher(s);
            assertThat(m.matches()).as(s).isTrue();
            List<Integer> climbs = Pattern.compile("(\\S+) m on the").matcher(m.group(3)).results()
                .map(r -> num(r.group(1))).toList();
            total = num(m.group(1)) - num(m.group(2)) - climbs.stream().mapToInt(Integer::intValue).sum();
            ops = 1 + climbs.size();
        }
        assertThat(ops).as("atom names the steps: " + s).isEqualTo(switch (atom) {
            case "two-step" -> 2;
            case "three-step" -> 3;
            default -> 4;
        });
        assertThat(total).as("never below zero: " + s).isPositive();
        return g(total);
    }

    /** The one option that is a true fact with the same three numbers as the given fact, other than the fact itself. */
    private static String factFamily(String s, List<String> options) {
        Matcher m = Pattern.compile("^(\\S+) \\+ (\\S+) = (\\S+)\\. Which fact is in the same family\\?$").matcher(s);
        assertThat(m.matches()).as(s).isTrue();
        List<Integer> three = List.of(num(m.group(1)), num(m.group(2)), num(m.group(3)));
        assertThat(three.get(0) + three.get(1)).isEqualTo(three.get(2));
        List<String> right = options.stream().filter(o -> {
            Matcher f = Pattern.compile("^(\\S+) ([+−]) (\\S+) = (\\S+)$").matcher(o);
            if (!f.matches()) {
                return false;
            }
            int a = num(f.group(1));
            int b = num(f.group(3));
            int c = num(f.group(4));
            boolean holds = f.group(2).equals("+") ? a + b == c : a - b == c;
            return holds && List.of(a, b, c).stream().sorted().toList().equals(three.stream().sorted().toList());
        }).toList();
        assertThat(right).as("exactly one fact in the family: " + s + " " + options).hasSize(1);
        return right.get(0);
    }

    // The test's own arithmetic.

    static String g(long x) {
        return String.format(java.util.Locale.ROOT, "%,d", x);
    }

    static int num(String text) {
        return Integer.parseInt(text.replace(",", ""));
    }

    static List<Integer> ints(String text) {
        return NUMBER.matcher(text).results().map(r -> num(r.group())).toList();
    }

    static int digits(int x) {
        return Integer.toString(x).length();
    }

    static int carries(int a, int b) {
        int carry = 0;
        int count = 0;
        while (a > 0 || b > 0) {
            carry = a % 10 + b % 10 + carry >= 10 ? 1 : 0;
            count += carry;
            a /= 10;
            b /= 10;
        }
        return count;
    }

    /** {borrows, borrows taken through a 0 of a}. */
    static int[] borrows(int a, int b) {
        int borrow = 0;
        int count = 0;
        int zero = 0;
        while (a > 0 || b > 0) {
            int top = a % 10;
            if (borrow == 1 && top == 0) {
                zero++;
            }
            borrow = top - borrow < b % 10 ? 1 : 0;
            count += borrow;
            a /= 10;
            b /= 10;
        }
        return new int[] {count, zero};
    }

    static int bestSwap(int x, boolean largest) {
        char[] ds = Integer.toString(x).toCharArray();
        int best = x;
        for (int i = 0; i < ds.length; i++) {
            for (int j = i + 1; j < ds.length; j++) {
                char[] t = ds.clone();
                t[i] = ds[j];
                t[j] = ds[i];
                if (t[0] != '0') {
                    int y = Integer.parseInt(new String(t));
                    best = largest ? Math.max(best, y) : Math.min(best, y);
                }
            }
        }
        assertThat(best).as("a swap helps " + x).isNotEqualTo(x);
        return best;
    }

    static final List<String> PLACE_NAMES = List.of("ten thousand", "thousand", "hundred", "ten", "one");
    static final List<Integer> PLACE_VALUES = List.of(10_000, 1000, 100, 10, 1);

    static int fromChart(String chart) {
        Matcher m = Pattern.compile("(\\d) (ten thousand|thousand|hundred|ten|one)s?").matcher(chart);
        int total = 0;
        while (m.find()) {
            total += Integer.parseInt(m.group(1)) * PLACE_VALUES.get(PLACE_NAMES.indexOf(m.group(2)));
        }
        return total;
    }

    static final List<String> SMALL = List.of("zero", "one", "two", "three", "four", "five", "six", "seven", "eight",
        "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen",
        "nineteen");
    static final List<String> TENS = List.of("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy",
        "eighty", "ninety");

    static int fromWords(String words) {
        int total = 0;
        int current = 0;
        for (String w : words.split("[ -]")) {
            if (SMALL.contains(w)) {
                current += SMALL.indexOf(w);
            } else if (TENS.contains(w)) {
                current += 10 * TENS.indexOf(w);
            } else if (w.equals("hundred")) {
                current *= 100;
            } else if (w.equals("thousand")) {
                total += current * 1000;
                current = 0;
            } else {
                throw new AssertionError("not a number word: " + w + " in " + words);
            }
        }
        return total + current;
    }

    static String words(int x) {
        String out = "";
        if (x >= 1000) {
            out = below100(x / 1000) + " thousand";
        }
        if (x % 1000 >= 100) {
            out += (out.isEmpty() ? "" : " ") + SMALL.get(x % 1000 / 100) + " hundred";
        }
        if (x % 100 > 0) {
            out += (out.isEmpty() ? "" : " ") + below100(x % 100);
        }
        assertThat(fromWords(out)).isEqualTo(x);
        return out;
    }

    static String below100(int x) {
        return x < 20 ? SMALL.get(x) : TENS.get(x / 10) + (x % 10 == 0 ? "" : "-" + SMALL.get(x % 10));
    }

    private static boolean revealed(String text, String answer) {
        return Pattern.compile("(^|[^\\p{L}\\p{N},])" + Pattern.quote(answer.toLowerCase()) + "($|[^\\p{L}\\p{N}]|,(?!\\d))")
            .matcher(text.toLowerCase()).find();
    }

    // Grades, wiring and pictures.

    @Test
    void theGradeDecidesTheLimitsOfASharedSkill() {
        MissingNumberGenerator gen = new MissingNumberGenerator();
        String skill = MissingNumberGenerator.SKILL;
        assertThat(gen.usesGrade(skill)).isTrue();
        assertThat(gen.paramsFor(skill, 2)).isEmpty();
        assertThat(gen.paramsFor(skill, 1)).as("below the lowest grade: the lowest grade's limits").isEmpty();
        assertThat(gen.paramsFor(skill, 4)).as("Grade 3–4 children get Grade 2 limits").isEmpty();
        assertThat(gen.paramsFor(skill, 5)).containsExactly(Map.entry("grade", "5"));
        assertThat(gen.paramsFor(skill, 8)).containsExactly(Map.entry("grade", "5"));
        assertThat(new PlaceValue10kGenerator().usesGrade(PlaceValue10kGenerator.SKILL)).isFalse();
        assertThat(new PlaceValue10kGenerator().paramsFor(PlaceValue10kGenerator.SKILL, 5)).isEmpty();
        for (long seed = 0; seed < 100; seed++) {
            GeneratedItem none = gen.generate(new GenRequest(seed, skill, 5));
            GeneratedItem two = gen.generate(new GenRequest(seed, skill, 5, Map.of("grade", "2")));
            assertThat(two.stem()).as("no grade means Grade 2: items served before docs#60 rebuild the same")
                .isEqualTo(none.stem());
            assertThat(two.body()).isEqualTo(none.body());
        }
        assertThatThrownBy(() -> gen.generate(new GenRequest(1, skill, 3, Map.of("grade", "4"))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gen.generate(new GenRequest(1, skill, 3, Map.of("atom", "complement"))))
            .as("Grade 5 atoms are not in Grade 2's limits").isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EvenOddGenerator().generate(new GenRequest(1, EvenOddGenerator.SKILL, 3,
            Map.of("atom", "odd-even-reasoning")))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void registryServesEveryGrade5NumberSkill() {
        GeneratorRegistry registry = new GeneratorRegistry(null, null);
        for (String skill : SKILLS) {
            assertThat(registry.forSkill(skill)).as(skill).isPresent();
        }
    }

    @Test
    void easyRoundingComesWithANumberLine() {
        RoundingGenerator gen = new RoundingGenerator();
        for (long seed = 0; seed < 50; seed++) {
            GeneratedItem item = gen.generate(new GenRequest(seed, RoundingGenerator.SKILL, 1));
            Matcher m = Pattern.compile("^Round (\\S+) to").matcher(item.stem());
            assertThat(m.find()).isTrue();
            assertThat(item.diagram().alt()).startsWith("A number line from ").contains("in steps of 1.")
                .endsWith("A dot is at " + m.group(1) + ".");
        }
        assertThat(gen.generate(new GenRequest(3, RoundingGenerator.SKILL, 3)).diagram()).isNull();
    }

    @Test
    void numberOptionsAreGroupedAndReadAloud() {
        GeneratedItem item = new BigAddSubGenerator().generate(new GenRequest(7, BigAddSubGenerator.ADD, 2));
        assertThat(((Mcq) item.body()).options()).allMatch(o -> o.text().matches("\\d{1,2},\\d{3}|\\d{1,3}"));
        assertThat(item.stemAudio()).contains(" plus ");
        assertThat(Question.spoken("You change ₹7,934 into ₹100 notes, ₹20, then")).isEqualTo(
            "You change 7,934 rupees into 100 rupees notes, 20 rupees, then");
    }

    @Test
    void differentSeedsGiveVariety() {
        for (Case c : skillCases()) {
            Set<String> stems = new HashSet<>();
            for (long s = 0; s < 200; s++) {
                stems.add(c.gen().generate(new GenRequest(s, c.skill(), 3, params(c, null))).stem());
            }
            assertThat(stems).as(c.toString()).hasSizeGreaterThan(20);
        }
    }
}
